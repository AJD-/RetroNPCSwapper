/*
 * Copyright (c) 2026, AJD
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are met:
 *
 * 1. Redistributions of source code must retain the above copyright notice, this
 *    list of conditions and the following disclaimer.
 * 2. Redistributions in binary form must reproduce the above copyright notice,
 *    this list of conditions and the following disclaimer in the documentation
 *    and/or other materials provided with the distribution.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS" AND
 * ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE IMPLIED
 * WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE
 * DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT OWNER OR CONTRIBUTORS BE LIABLE FOR
 * ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL DAMAGES
 * (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES;
 * LOSS OF USE, DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND
 * ON ANY THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT
 * (INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS
 * SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */
package com.retronpcswapper;

import com.retronpcswapper.inject.RetroMesh;
import java.util.Arrays;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Constants;
import net.runelite.api.GameObject;
import net.runelite.api.Scene;
import net.runelite.api.SceneTileModel;
import net.runelite.api.SceneTilePaint;
import net.runelite.api.Tile;
import net.runelite.api.WallObject;
import net.runelite.api.gameval.ObjectID;

/**
 * Paints the walkway along the top of Varrock's walls in the 2005 wooden floor. The walkway is
 * terrain: the live flat floor between two rows of battlements, which 2005 laid in texture 3.
 * The half tiles along a diagonal wall have nowhere to hold a texture, so their floor is hidden
 * and a textured stand-in drawn over it - or, failing that, they take the planks' colour.
 */
@Slf4j
class RetroWalkwayPainter
{
	/** The live walkway floor as the map stores it: overlay definition 170, plus one. */
	static final int LIVE_FLOOR = 171;

	/** The 2005 wooden floor's texture. */
	static final int PLANKS = 3;

	/** The level the walkways are on. Higher floors of the same overlay are the castle's own. */
	private static final int LEVEL = 1;

	static final int WEST = 1;
	static final int NORTH = 2;
	static final int EAST = 4;
	static final int SOUTH = 8;

	/** A diagonal battlement, which closes whichever edge it is beside. */
	static final int DIAGONAL = 16;

	/**
	 * The live floor's own lightness, #787060. A flat corner holds it scaled by the tile's light out
	 * of 128; a textured corner holds the light alone, within what the client allows.
	 */
	private static final int LIVE_FLOOR_LIGHTNESS = 54;
	private static final int HALF_TILE = 64;
	private static final int MIN_LIGHT = 2;
	private static final int MAX_LIGHT = 126;

	/** The colour of a triangle the client does not draw. */
	private static final int HIDDEN = 12345678;

	/** A colour's hue and saturation, which lighting leaves alone. */
	private static final int HUE = 0xFF80;

	/** Draws a half tile's planks in place of its floor. */
	interface StandIns
	{
		/**
		 * @param height the scene height the mesh is drawn at
		 * @param mesh   the floor's triangles about the tile's centre
		 * @param lights the light at each triangle's three corners
		 * @return false when it cannot be drawn
		 */
		boolean place(Tile tile, int height, RetroMesh mesh, int[][] lights);
	}

	/** Every painted tile's texture and corner colours as they were. */
	private final Map<SceneTilePaint, int[]> painted = new IdentityHashMap<>();

	/** Every recoloured half tile's three triangle colour arrays as they were. */
	private final Map<SceneTileModel, int[][]> recolored = new IdentityHashMap<>();

	/** The live floor's hue as the painted tiles held it, or -1 before any is painted. */
	private int floorHue = -1;

	/**
	 * Paints a loaded scene's walkways, returning the renderer zones to rebuild.
	 *
	 * @param plankColor the planks' own colour, for a half tile with no stand-in
	 */
	Set<Integer> paint(Scene scene, int plankColor, StandIns standIns)
	{
		Set<Integer> zones = new HashSet<>();
		Tile[][][] tiles = scene.getExtendedTiles();
		short[][][] overlays = scene.getOverlayIds();
		int level = LEVEL;
		{
			Tile[][] plane = tiles[level];
			int size = plane.length;
			int offset = (size - Constants.SCENE_SIZE) / 2;
			int overlayOffset = (overlays[level].length - Constants.SCENE_SIZE) / 2 - offset;

			boolean[][] floor = new boolean[size][size];
			boolean[][] half = new boolean[size][size];
			int[][] battlements = new int[size][size];
			int[][] walls = new int[size][size];
			for (int x = 0; x < size; x++)
			{
				for (int y = 0; y < size; y++)
				{
					Tile tile = plane[x][y];
					if (tile == null)
					{
						continue;
					}
					battlements[x][y] = battlementSides(tile);
					walls[x][y] = battlements[x][y] | wallSides(tile);
					boolean open = overlay(overlays, level, x + overlayOffset, y + overlayOffset) == LIVE_FLOOR
						&& overlay(overlays, level + 1, x + overlayOffset, y + overlayOffset) == 0;
					floor[x][y] = open && tile.getSceneTilePaint() != null;
					half[x][y] = open && tile.getSceneTilePaint() == null && tile.getSceneTileModel() != null;
				}
			}

			boolean[][] walkway = walkway(floor, battlements, walls);
			int floors = 0;
			int before = painted.size();
			for (int x = 0; x < size; x++)
			{
				for (int y = 0; y < size; y++)
				{
					floors += floor[x][y] ? 1 : 0;
					if (walkway[x][y] && paint(plane[x][y].getSceneTilePaint()))
					{
						zones.addAll(RetroScenerySwapper.zones(x - offset, y - offset, x - offset, y - offset));
					}
				}
			}
			log.debug("Painted {} of {} walkway floor tiles", painted.size() - before, floors);

			int halves = 0;
			int textured = 0;
			before = recolored.size();
			for (int x = 0; x < size; x++)
			{
				for (int y = 0; y < size; y++)
				{
					if (!half[x][y] || !(is(walkway, x - 1, y) || is(walkway, x + 1, y)
						|| is(walkway, x, y - 1) || is(walkway, x, y + 1)))
					{
						continue;
					}
					SceneTileModel model = plane[x][y].getSceneTileModel();
					halves++;
					textured += model.getTriangleTextureId() != null ? 1 : 0;
					if (recolor(plane[x][y], model, plankColor, standIns))
					{
						zones.addAll(RetroScenerySwapper.zones(x - offset, y - offset, x - offset, y - offset));
					}
				}
			}
			log.debug("Recoloured {} of {} walkway half tiles, {} with a texture slot",
				recolored.size() - before, halves, textured);
		}
		return zones;
	}

	/** Puts every painted tile back as it was. The zones are the caller's to rebuild. */
	void restore()
	{
		for (Map.Entry<SceneTilePaint, int[]> entry : painted.entrySet())
		{
			SceneTilePaint paint = entry.getKey();
			int[] was = entry.getValue();
			paint.setTexture(was[0]);
			paint.setSwColor(was[1]);
			paint.setSeColor(was[2]);
			paint.setNwColor(was[3]);
			paint.setNeColor(was[4]);
		}
		painted.clear();
		for (Map.Entry<SceneTileModel, int[][]> entry : recolored.entrySet())
		{
			SceneTileModel model = entry.getKey();
			int[][] was = entry.getValue();
			System.arraycopy(was[0], 0, model.getTriangleColorA(), 0, was[0].length);
			System.arraycopy(was[1], 0, model.getTriangleColorB(), 0, was[1].length);
			System.arraycopy(was[2], 0, model.getTriangleColorC(), 0, was[2].length);
		}
		recolored.clear();
		floorHue = -1;
	}

	/** Drops what was painted without restoring it: its scene is gone. */
	void forget()
	{
		painted.clear();
		recolored.clear();
		floorHue = -1;
	}

	/**
	 * Hides a half tile's live floor triangles under a stand-in, or gives them the planks' colour,
	 * each corner keeping its light.
	 */
	private boolean recolor(Tile tile, SceneTileModel model, int plankColor, StandIns standIns)
	{
		if (floorHue == -1 || recolored.containsKey(model))
		{
			return false;
		}
		int[] a = model.getTriangleColorA();
		int[] b = model.getTriangleColorB();
		int[] c = model.getTriangleColorC();
		int[][] was = {a.clone(), b.clone(), c.clone()};
		int count = 0;
		int[] faces = new int[a.length];
		for (int i = 0; i < a.length; i++)
		{
			if (isFloor(a[i]) && isFloor(b[i]) && isFloor(c[i]))
			{
				faces[count++] = i;
			}
		}
		if (count == 0)
		{
			return false;
		}
		faces = Arrays.copyOf(faces, count);

		int[][] lights = new int[3][count];
		for (int f = 0; f < count; f++)
		{
			lights[0][f] = light(a[faces[f]]);
			lights[1][f] = light(b[faces[f]]);
			lights[2][f] = light(c[faces[f]]);
		}
		int height = model.getVertexY()[model.getFaceX()[faces[0]]];
		boolean stoodIn = standIns.place(tile, height, mesh(model, faces, height, plankColor), lights);
		for (int i : faces)
		{
			a[i] = stoodIn ? HIDDEN : planks(a[i], plankColor);
			b[i] = stoodIn ? b[i] : planks(b[i], plankColor);
			c[i] = stoodIn ? c[i] : planks(c[i], plankColor);
		}
		recolored.put(model, was);
		return true;
	}

	/**
	 * A half tile's floor triangles as a mesh about the tile's centre, textured as a whole tile is:
	 * the texture laid from the south-west corner, east and north.
	 */
	static RetroMesh mesh(SceneTileModel model, int[] faces, int height, int plankColor)
	{
		int[] vx = model.getVertexX();
		int[] vy = model.getVertexY();
		int[] vz = model.getVertexZ();
		int[][] corners = {model.getFaceX(), model.getFaceY(), model.getFaceZ()};
		int west = Integer.MAX_VALUE;
		int south = Integer.MAX_VALUE;
		for (int v = 0; v < vx.length; v++)
		{
			west = Math.min(west, vx[v]);
			south = Math.min(south, vz[v]);
		}

		int count = faces.length;
		int vertices = count * 3 + 3;
		float[] x = new float[vertices];
		float[] y = new float[vertices];
		float[] z = new float[vertices];
		int[][] indices = new int[3][count];
		for (int f = 0; f < count; f++)
		{
			for (int corner = 0; corner < 3; corner++)
			{
				int v = corners[corner][faces[f]];
				int at = f * 3 + corner;
				x[at] = vx[v] - west - HALF_TILE;
				y[at] = vy[v] - height;
				z[at] = vz[v] - south - HALF_TILE;
				indices[corner][f] = at;
			}
		}
		// The texture's corner, then one tile along each of its axes
		int origin = count * 3;
		x[origin] = -HALF_TILE;
		z[origin] = -HALF_TILE;
		x[origin + 1] = HALF_TILE;
		z[origin + 1] = -HALF_TILE;
		x[origin + 2] = -HALF_TILE;
		z[origin + 2] = HALF_TILE;

		short[] colors = new short[count];
		short[] textures = new short[count];
		Arrays.fill(colors, (short) plankColor);
		Arrays.fill(textures, (short) PLANKS);
		return new RetroMesh(-1, 0, x, y, z, indices[0], indices[1], indices[2],
			colors, new byte[count], new byte[count], new byte[count], textures,
			new byte[count], new int[]{origin}, new int[]{origin + 1}, new int[]{origin + 2}, new int[0][]);
	}

	private boolean isFloor(int hsl)
	{
		return hsl != HIDDEN && (hsl & HUE) == floorHue;
	}

	/** The planks' colour under the light a corner of the live floor was given. */
	static int planks(int hsl, int plankColor)
	{
		int lightness = ((hsl & 0x7F) * (plankColor & 0x7F) + LIVE_FLOOR_LIGHTNESS / 2) / LIVE_FLOOR_LIGHTNESS;
		return plankColor & HUE | Math.max(MIN_LIGHT, Math.min(MAX_LIGHT, lightness));
	}

	private boolean paint(SceneTilePaint paint)
	{
		if (painted.containsKey(paint) || paint.getTexture() != -1)
		{
			return false;
		}
		painted.put(paint, new int[]{paint.getTexture(), paint.getSwColor(), paint.getSeColor(),
			paint.getNwColor(), paint.getNeColor()});
		floorHue = paint.getSwColor() & HUE;
		if (painted.size() == 1)
		{
			log.debug("First walkway corner was {} and is lit {}", paint.getSwColor(), light(paint.getSwColor()));
		}
		paint.setTexture(PLANKS);
		paint.setSwColor(light(paint.getSwColor()));
		paint.setSeColor(light(paint.getSeColor()));
		paint.setNwColor(light(paint.getNwColor()));
		paint.setNeColor(light(paint.getNeColor()));
		return true;
	}

	/** The light a lit corner of the live floor was given, which is all a textured corner carries. */
	static int light(int hsl)
	{
		int light = ((hsl & 0x7F) * 128 + LIVE_FLOOR_LIGHTNESS / 2) / LIVE_FLOOR_LIGHTNESS;
		return Math.max(MIN_LIGHT, Math.min(MAX_LIGHT, light));
	}

	private static int overlay(short[][][] overlays, int level, int x, int y)
	{
		if (level >= overlays.length || x < 0 || y < 0 || x >= overlays[level].length || y >= overlays[level][x].length)
		{
			return 0;
		}
		return overlays[level][x][y] & 0xFFFF;
	}

	/** The tile edges a battlement stands on, {@link #DIAGONAL} for a diagonal one, or none. */
	private static int battlementSides(Tile tile)
	{
		WallObject wall = tile.getWallObject();
		if (wall != null && isBattlement(wall.getId()))
		{
			return (wall.getOrientationA() | wall.getOrientationB()) & (WEST | NORTH | EAST | SOUTH);
		}
		for (GameObject object : tile.getGameObjects())
		{
			if (object != null && isBattlement(object.getId())
				&& ObjectPlacement.type(object.getConfig()) == RetroWall.TYPE_DIAGONAL)
			{
				return DIAGONAL;
			}
		}
		return 0;
	}

	/** The tile edges any wall stands on. */
	private static int wallSides(Tile tile)
	{
		WallObject wall = tile.getWallObject();
		return wall == null ? 0 : (wall.getOrientationA() | wall.getOrientationB()) & (WEST | NORTH | EAST | SOUTH);
	}

	private static boolean isBattlement(int id)
	{
		switch (id)
		{
			case ObjectID.FAI_VARROCK_CASTLE_BATTLEMENT:
			case ObjectID.FAI_VARROCK_CASTLE_BATTLEMENT_CAPPED:
			case ObjectID.FAI_VARROCK_CASTLE_BATTLEMENT_HILLSKEW:
			case ObjectID.FAI_VARROCK_CASTLE_BATTLEMENT_HILLSKEW_SHARELIGHT:
				return true;
			default:
				return false;
		}
	}

	/** How wide a walkway between a battlement and a building's wall runs, and a tower's top. */
	private static final int WIDEST_BESIDE_WALL = 2;
	private static final int WIDEST_TOWER = 4;

	/**
	 * The walkway tiles. Floor one tile wide with a battlement closing it on both sides - on its
	 * own edge, or on the facing edge of the tile beside it - and, for the corners where two such
	 * walkways meet, floor with walkway beside it on both axes. Then floor up to two wide between
	 * a battlement and any wall, where the walkway runs along a building; a tower's top, floor
	 * with battlements within four tiles on all four sides; and their corners, beside a battlement.
	 *
	 * @param floor       whether each tile is the live walkway floor, flat, with nothing built over it
	 * @param battlements the edges of each tile a battlement stands on
	 * @param walls       the edges of each tile any wall stands on, battlements among them
	 */
	static boolean[][] walkway(boolean[][] floor, int[][] battlements, int[][] walls)
	{
		int size = floor.length;
		boolean[][] walkway = new boolean[size][size];
		for (int x = 0; x < size; x++)
		{
			for (int y = 0; y < floor[x].length; y++)
			{
				walkway[x][y] = floor[x][y]
					&& (closed(battlements, x, y, 1, 0, EAST, WEST) && closed(battlements, x, y, -1, 0, WEST, EAST)
					|| closed(battlements, x, y, 0, 1, NORTH, SOUTH) && closed(battlements, x, y, 0, -1, SOUTH, NORTH));
			}
		}

		boolean grew = true;
		while (grew)
		{
			grew = false;
			for (int x = 0; x < size; x++)
			{
				for (int y = 0; y < floor[x].length; y++)
				{
					if (floor[x][y] && !walkway[x][y]
						&& (is(walkway, x - 1, y) || is(walkway, x + 1, y))
						&& (is(walkway, x, y - 1) || is(walkway, x, y + 1)))
					{
						walkway[x][y] = true;
						grew = true;
					}
				}
			}
		}

		boolean[][] wider = new boolean[size][size];
		for (int x = 0; x < size; x++)
		{
			for (int y = 0; y < floor[x].length; y++)
			{
				wider[x][y] = floor[x][y] && !walkway[x][y]
					&& (besideWall(floor, battlements, walls, x, y, 1, 0, EAST, WEST)
					|| besideWall(floor, battlements, walls, x, y, 0, 1, NORTH, SOUTH)
					|| reach(floor, battlements, x, y, 1, 0, EAST, WEST, WIDEST_TOWER) >= 0
					&& reach(floor, battlements, x, y, -1, 0, WEST, EAST, WIDEST_TOWER) >= 0
					&& reach(floor, battlements, x, y, 0, 1, NORTH, SOUTH, WIDEST_TOWER) >= 0
					&& reach(floor, battlements, x, y, 0, -1, SOUTH, NORTH, WIDEST_TOWER) >= 0);
			}
		}
		for (int x = 0; x < size; x++)
		{
			for (int y = 0; y < floor[x].length; y++)
			{
				walkway[x][y] |= wider[x][y];
			}
		}
		grew = true;
		while (grew)
		{
			grew = false;
			for (int x = 0; x < size; x++)
			{
				for (int y = 0; y < floor[x].length; y++)
				{
					if (floor[x][y] && !walkway[x][y] && besideBattlement(battlements, x, y)
						&& (is(walkway, x - 1, y) || is(walkway, x + 1, y))
						&& (is(walkway, x, y - 1) || is(walkway, x, y + 1)))
					{
						walkway[x][y] = true;
						grew = true;
					}
				}
			}
		}
		return walkway;
	}

	/** Whether floor runs between a wall on each side of one axis, at least one of them a battlement. */
	private static boolean besideWall(boolean[][] floor, int[][] battlements, int[][] walls,
		int x, int y, int dx, int dy, int side, int facing)
	{
		int ahead = reach(floor, walls, x, y, dx, dy, side, facing, WIDEST_BESIDE_WALL);
		int behind = reach(floor, walls, x, y, -dx, -dy, facing, side, WIDEST_BESIDE_WALL);
		return ahead >= 0 && behind >= 0 && ahead + behind < WIDEST_BESIDE_WALL
			&& (closed(battlements, x + dx * ahead, y + dy * ahead, dx, dy, side, facing)
			|| closed(battlements, x - dx * behind, y - dy * behind, -dx, -dy, facing, side));
	}

	/** How many floor tiles lie between a tile and the wall closing it on one side, or -1 for none in reach. */
	private static int reach(boolean[][] floor, int[][] walls, int x, int y, int dx, int dy, int side, int facing, int widest)
	{
		for (int step = 0; step < widest; step++)
		{
			int tx = x + dx * step;
			int ty = y + dy * step;
			if (!is(floor, tx, ty))
			{
				return -1;
			}
			if (closed(walls, tx, ty, dx, dy, side, facing))
			{
				return step;
			}
		}
		return -1;
	}

	private static boolean besideBattlement(int[][] battlements, int x, int y)
	{
		return closed(battlements, x, y, 1, 0, EAST, WEST) || closed(battlements, x, y, -1, 0, WEST, EAST)
			|| closed(battlements, x, y, 0, 1, NORTH, SOUTH) || closed(battlements, x, y, 0, -1, SOUTH, NORTH);
	}

	private static boolean closed(int[][] battlements, int x, int y, int dx, int dy, int side, int facing)
	{
		if ((battlements[x][y] & side) != 0)
		{
			return true;
		}
		int nx = x + dx;
		int ny = y + dy;
		return nx >= 0 && ny >= 0 && nx < battlements.length && ny < battlements[nx].length
			&& (battlements[nx][ny] & (facing | DIAGONAL)) != 0;
	}

	private static boolean is(boolean[][] grid, int x, int y)
	{
		return x >= 0 && y >= 0 && x < grid.length && y < grid[x].length && grid[x][y];
	}
}
