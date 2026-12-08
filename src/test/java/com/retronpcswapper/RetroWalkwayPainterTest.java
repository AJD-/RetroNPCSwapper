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

import static com.retronpcswapper.RetroWalkwayPainter.DIAGONAL;
import static com.retronpcswapper.RetroWalkwayPainter.EAST;
import static com.retronpcswapper.RetroWalkwayPainter.NORTH;
import static com.retronpcswapper.RetroWalkwayPainter.SOUTH;
import static com.retronpcswapper.RetroWalkwayPainter.WEST;
import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import com.retronpcswapper.inject.RetroMesh;
import com.retronpcswapper.inject.RetroModel;
import net.runelite.api.Constants;
import net.runelite.api.GameObject;
import net.runelite.api.Scene;
import net.runelite.api.SceneTileModel;
import net.runelite.api.SceneTilePaint;
import net.runelite.api.Tile;
import net.runelite.api.WallObject;
import net.runelite.api.gameval.ObjectID;
import net.runelite.api.hooks.DrawCallbacks;
import org.junit.Test;

public class RetroWalkwayPainterTest
{
	private static final int SIZE = 8;
	private static final int PLANK_COLOR = 7 << 10 | 3 << 7 | 27;
	private static final int FLOOR = 10 << 10 | 40;
	private static final RetroWalkwayPainter.StandIns NONE = (tile, height, mesh, lights) -> false;

	private final boolean[][] floor = new boolean[SIZE][SIZE];
	private final int[][] battlements = new int[SIZE][SIZE];
	private final int[][] houseWalls = new int[SIZE][SIZE];

	private boolean[][] walkway()
	{
		int[][] walls = new int[SIZE][SIZE];
		for (int x = 0; x < SIZE; x++)
		{
			for (int y = 0; y < SIZE; y++)
			{
				walls[x][y] = battlements[x][y] | houseWalls[x][y];
			}
		}
		return RetroWalkwayPainter.walkway(floor, battlements, walls);
	}

	/** As at 3229-3236,3381: the battlement on one side, a house's wall on the tile's own far edge. */
	@Test
	public void testFloorBetweenABattlementAndAHouseWallIsWalkway()
	{
		floor[3][3] = true;
		battlements[3][2] = NORTH;
		houseWalls[3][3] = NORTH;
		// Inside the house, between two of its own walls
		floor[3][5] = true;
		houseWalls[3][5] = NORTH | SOUTH;
		boolean[][] walkway = walkway();
		assertTrue(walkway[3][3]);
		assertFalse(walkway[3][5]);
	}

	/** As at 3237,3381: a corner whose walkway neighbours are both found later in the same pass. */
	@Test
	public void testACornerBesideWiderWalkwayIsWalkway()
	{
		// A walkway beside a house wall runs east to the corner at 3,3; a two-wide strip runs north from it
		floor[2][3] = true;
		battlements[2][2] = NORTH;
		houseWalls[2][3] = NORTH;
		for (int y = 4; y < SIZE; y++)
		{
			floor[3][y] = true;
			floor[4][y] = true;
			houseWalls[3][y] = WEST;
			battlements[5][y] = WEST;
		}
		floor[3][3] = true;
		battlements[3][2] = NORTH;
		boolean[][] walkway = walkway();
		assertTrue(walkway[2][3]);
		assertTrue(walkway[3][5]);
		assertTrue(walkway[3][3]);
	}

	/** As at 3203-3206,3378-3381: four by four, battlements all round. */
	@Test
	public void testATowersTopIsWalkway()
	{
		for (int i = 2; i <= 5; i++)
		{
			for (int j = 2; j <= 5; j++)
			{
				floor[i][j] = true;
			}
			battlements[1][i] = EAST;
			battlements[6][i] = WEST;
			battlements[i][1] = NORTH;
			battlements[i][6] = SOUTH;
		}
		boolean[][] walkway = walkway();
		assertTrue(walkway[2][2]);
		assertTrue(walkway[4][3]);
	}

	/** As measured at 3273,3415: the battlements stand on the tiles either side, facing in. */
	@Test
	public void testFloorBetweenTwoBattlementRowsIsWalkway()
	{
		for (int y = 0; y < SIZE; y++)
		{
			floor[3][y] = true;
			battlements[2][y] = EAST;
			battlements[4][y] = WEST;
		}
		boolean[][] walkway = walkway();
		assertTrue(walkway[3][4]);
		assertFalse(walkway[2][4]);
	}

	@Test
	public void testABattlementOnTheTilesOwnEdgeCloses()
	{
		floor[3][3] = true;
		battlements[3][3] = NORTH | SOUTH;
		assertTrue(walkway()[3][3]);
	}

	@Test
	public void testADiagonalBattlementBesideCloses()
	{
		floor[3][3] = true;
		battlements[2][3] = DIAGONAL;
		battlements[4][3] = WEST;
		assertTrue(walkway()[3][3]);
	}

	@Test
	public void testFloorBesideOneRowIsLeftAlone()
	{
		floor[3][3] = true;
		battlements[2][3] = EAST;
		assertFalse(walkway()[3][3]);
	}

	/** A battlement facing away from the floor is another wall's. */
	@Test
	public void testABattlementFacingAwayDoesNotClose()
	{
		floor[3][3] = true;
		battlements[2][3] = WEST;
		battlements[4][3] = WEST;
		assertFalse(walkway()[3][3]);
	}

	/** Tower tops are wider, and 2005 left them bare. */
	@Test
	public void testWiderFloorIsLeftAlone()
	{
		for (int x = 2; x <= 4; x++)
		{
			floor[x][3] = true;
		}
		battlements[1][3] = EAST;
		battlements[5][3] = WEST;
		boolean[][] walkway = walkway();
		assertFalse(walkway[2][3]);
		assertFalse(walkway[3][3]);
		assertFalse(walkway[4][3]);
	}

	@Test
	public void testTheCornerWhereTwoWalkwaysMeetIsWalkway()
	{
		// One running east from the corner at 3,3, one running north
		for (int i = 4; i < SIZE; i++)
		{
			floor[i][3] = true;
			battlements[i][2] = NORTH;
			battlements[i][4] = SOUTH;
			floor[3][i] = true;
			battlements[2][i] = EAST;
			battlements[4][i] = battlements[4][i] | WEST;
		}
		floor[3][3] = true;
		boolean[][] walkway = walkway();
		assertTrue(walkway[5][3]);
		assertTrue(walkway[3][5]);
		assertTrue(walkway[3][3]);
	}

	@Test
	public void testPaintingLaysPlanksAndRestoringPutsTheFloorBack()
	{
		int size = Constants.SCENE_SIZE;
		Tile[][][] tiles = new Tile[4][size][size];
		short[][][] overlays = new short[4][size][size];
		SceneTilePaint paint = new FakePaint();
		tiles[1][10][10] = tile(paint, null);
		tiles[1][9][10] = tile(null, battlement(RetroWalkwayPainter.EAST));
		tiles[1][11][10] = tile(null, battlement(RetroWalkwayPainter.WEST));
		overlays[1][10][10] = RetroWalkwayPainter.LIVE_FLOOR;
		// The same floor with no battlements, and a walkway under a roofed storey
		SceneTilePaint interior = new FakePaint();
		tiles[1][30][30] = tile(interior, null);
		overlays[1][30][30] = RetroWalkwayPainter.LIVE_FLOOR;

		Scene scene = mock(Scene.class);
		when(scene.getExtendedTiles()).thenReturn(tiles);
		when(scene.getOverlayIds()).thenReturn(overlays);

		RetroWalkwayPainter painter = new RetroWalkwayPainter();
		assertEquals(RetroScenerySwapper.zones(10, 10, 10, 10), painter.paint(scene, PLANK_COLOR, NONE));
		assertEquals(RetroWalkwayPainter.PLANKS, paint.getTexture());
		assertEquals(95, paint.getSwColor());
		assertEquals(-1, interior.getTexture());
		assertTrue(painter.paint(scene, PLANK_COLOR, NONE).isEmpty());

		painter.restore();
		assertEquals(-1, paint.getTexture());
		assertEquals(10 << 10 | 40, paint.getSwColor());
		assertEquals(10 << 10 | 40, paint.getNeColor());
	}

	/** A diagonal wall's half tiles: the floor's triangles take the planks' colour, the rest stay. */
	@Test
	public void testAHalfTileBesideAWalkwayTakesThePlanksColour()
	{
		int size = Constants.SCENE_SIZE;
		Tile[][][] tiles = new Tile[4][size][size];
		short[][][] overlays = new short[4][size][size];
		tiles[1][10][10] = tile(new FakePaint(), null);
		tiles[1][9][10] = tile(null, battlement(RetroWalkwayPainter.EAST));
		tiles[1][11][10] = tile(null, battlement(RetroWalkwayPainter.WEST));
		overlays[1][10][10] = RetroWalkwayPainter.LIVE_FLOOR;

		int[][] beside = {{FLOOR, 12345678, 5 << 10 | 40}, {FLOOR, 12345678, 5 << 10 | 40}, {FLOOR, 12345678, 5 << 10 | 40}};
		tiles[1][10][11] = half(beside);
		overlays[1][10][11] = RetroWalkwayPainter.LIVE_FLOOR;
		// The same half tile with no walkway beside it
		int[][] apart = {{FLOOR}, {FLOOR}, {FLOOR}};
		tiles[1][30][30] = half(apart);
		overlays[1][30][30] = RetroWalkwayPainter.LIVE_FLOOR;

		Scene scene = mock(Scene.class);
		when(scene.getExtendedTiles()).thenReturn(tiles);
		when(scene.getOverlayIds()).thenReturn(overlays);

		RetroWalkwayPainter painter = new RetroWalkwayPainter();
		painter.paint(scene, PLANK_COLOR, NONE);
		// Lightness 40 of the floor's 54 is 20 of the planks' 27
		assertEquals(7 << 10 | 3 << 7 | 20, beside[0][0]);
		assertEquals(7 << 10 | 3 << 7 | 20, beside[2][0]);
		assertEquals(12345678, beside[0][1]);
		assertEquals(5 << 10 | 40, beside[1][2]);
		assertEquals(FLOOR, apart[0][0]);

		painter.restore();
		assertEquals(FLOOR, beside[0][0]);
		assertEquals(FLOOR, beside[2][0]);
	}

	/** With a stand-in the floor's triangle is hidden, and the stand-in is that triangle in planks. */
	@Test
	public void testAHalfTileWithAStandInIsHiddenUnderIt()
	{
		int size = Constants.SCENE_SIZE;
		Tile[][][] tiles = new Tile[4][size][size];
		short[][][] overlays = new short[4][size][size];
		tiles[1][10][10] = tile(new FakePaint(), null);
		tiles[1][9][10] = tile(null, battlement(RetroWalkwayPainter.EAST));
		tiles[1][11][10] = tile(null, battlement(RetroWalkwayPainter.WEST));
		overlays[1][10][10] = RetroWalkwayPainter.LIVE_FLOOR;
		int[][] colors = {{12345678, FLOOR}, {12345678, FLOOR}, {12345678, FLOOR}};
		tiles[1][10][11] = half(colors);
		overlays[1][10][11] = RetroWalkwayPainter.LIVE_FLOOR;

		Scene scene = mock(Scene.class);
		when(scene.getExtendedTiles()).thenReturn(tiles);
		when(scene.getOverlayIds()).thenReturn(overlays);

		RetroMesh[] drawn = new RetroMesh[1];
		int[][][] lit = new int[1][][];
		RetroWalkwayPainter painter = new RetroWalkwayPainter();
		painter.paint(scene, PLANK_COLOR, (tile, height, mesh, lights) ->
		{
			assertEquals(-240, height);
			drawn[0] = mesh;
			lit[0] = lights;
			return true;
		});
		assertEquals(12345678, colors[0][1]);

		// The south-east half of the tile at 1280,1408: its corners about the centre, at the floor's height
		RetroMesh mesh = drawn[0];
		assertEquals(1, mesh.getFaceCount());
		assertArrayEquals(new float[]{-64, 64, 64, -64, 64, -64}, mesh.getVerticesX(), 0);
		assertArrayEquals(new float[]{-64, -64, 64, -64, -64, 64}, mesh.getVerticesZ(), 0);
		assertArrayEquals(new float[6], mesh.getVerticesY(), 0);
		assertEquals(RetroWalkwayPainter.PLANKS, mesh.getFaceTextures()[0]);
		assertEquals(3, mesh.getTexIndices1()[0]);
		assertEquals(95, lit[0][0][0]);

		// It binds as any mesh does, flat as it is
		RetroModel model = new RetroModel();
		model.bind(mesh, lit[0][0], lit[0][1], lit[0][2]);
		assertEquals(1, model.getFaceCount());
		assertTrue(model.getRadius() >= 64 && model.getRadius() < 128);

		float[] spread = {3, 5, 4};
		RetroWallSwapper.spread(spread, 3, -64, 64);
		assertArrayEquals(new float[]{-64, 64, 0}, spread, 0);

		painter.restore();
		assertEquals(FLOOR, colors[0][1]);
	}

	private static Tile half(int[][] colors)
	{
		SceneTileModel model = mock(SceneTileModel.class);
		// Two triangles split along the diagonal; the second is the south-east half
		when(model.getVertexX()).thenReturn(new int[]{1280, 1408, 1408, 1280});
		when(model.getVertexY()).thenReturn(new int[]{-240, -240, -240, -240});
		when(model.getVertexZ()).thenReturn(new int[]{1408, 1408, 1536, 1536});
		when(model.getFaceX()).thenReturn(new int[]{0, 0, 0});
		when(model.getFaceY()).thenReturn(new int[]{2, 1, 1});
		when(model.getFaceZ()).thenReturn(new int[]{3, 2, 2});
		when(model.getTriangleColorA()).thenReturn(colors[0]);
		when(model.getTriangleColorB()).thenReturn(colors[1]);
		when(model.getTriangleColorC()).thenReturn(colors[2]);
		Tile tile = tile(null, null);
		when(tile.getSceneTileModel()).thenReturn(model);
		return tile;
	}

	@Test
	public void testAFloorUnderAnotherStoreyIsLeftAlone()
	{
		int size = Constants.SCENE_SIZE;
		Tile[][][] tiles = new Tile[4][size][size];
		short[][][] overlays = new short[4][size][size];
		SceneTilePaint paint = new FakePaint();
		tiles[1][10][10] = tile(paint, battlement(RetroWalkwayPainter.EAST | RetroWalkwayPainter.WEST));
		overlays[1][10][10] = RetroWalkwayPainter.LIVE_FLOOR;
		overlays[2][10][10] = 5;

		Scene scene = mock(Scene.class);
		when(scene.getExtendedTiles()).thenReturn(tiles);
		when(scene.getOverlayIds()).thenReturn(overlays);

		assertTrue(new RetroWalkwayPainter().paint(scene, PLANK_COLOR, NONE).isEmpty());
		assertEquals(-1, paint.getTexture());
	}

	@Test
	public void test117HdLaysItsOwnFloors()
	{
		assertTrue(RetroWallSwapper.paintsFloors(mock(DrawCallbacks.class)));
		assertFalse(RetroWallSwapper.paintsFloors(null));
	}

	private static Tile tile(SceneTilePaint paint, WallObject wall)
	{
		Tile tile = mock(Tile.class);
		when(tile.getSceneTilePaint()).thenReturn(paint);
		when(tile.getWallObject()).thenReturn(wall);
		when(tile.getGameObjects()).thenReturn(new GameObject[0]);
		return tile;
	}

	private static WallObject battlement(int sides)
	{
		WallObject wall = mock(WallObject.class);
		when(wall.getId()).thenReturn(ObjectID.FAI_VARROCK_CASTLE_BATTLEMENT);
		when(wall.getOrientationA()).thenReturn(sides);
		return wall;
	}

	/** A flat tile of the live floor, every corner lightness 40. */
	private static class FakePaint implements SceneTilePaint
	{
		private int texture = -1;
		private int sw = 10 << 10 | 40;
		private int se = sw;
		private int nw = sw;
		private int ne = sw;

		@Override public int getRBG() { return 0; }
		@Override public int getSwColor() { return sw; }
		@Override public void setSwColor(int color) { sw = color; }
		@Override public int getSeColor() { return se; }
		@Override public void setSeColor(int color) { se = color; }
		@Override public int getNwColor() { return nw; }
		@Override public void setNwColor(int color) { nw = color; }
		@Override public int getNeColor() { return ne; }
		@Override public void setNeColor(int color) { ne = color; }
		@Override public int getTexture() { return texture; }
		@Override public void setTexture(int texture) { this.texture = texture; }
		@Override public boolean isFlat() { return true; }
		@Override public int getBufferOffset() { return 0; }
		@Override public void setBufferOffset(int bufferOffset) { }
		@Override public int getUvBufferOffset() { return 0; }
		@Override public void setUvBufferOffset(int bufferOffset) { }
		@Override public int getBufferLen() { return 0; }
		@Override public void setBufferLen(int bufferLen) { }
	}

	@Test
	public void testATexturedCornerCarriesItsLightAlone()
	{
		// The live floor, lightness 54, under a light of 96 out of 128 holds 40
		assertEquals(95, RetroWalkwayPainter.light(10 << 10 | 40));
		assertEquals(2, RetroWalkwayPainter.light(0));
		assertEquals(126, RetroWalkwayPainter.light(127));
	}
}
