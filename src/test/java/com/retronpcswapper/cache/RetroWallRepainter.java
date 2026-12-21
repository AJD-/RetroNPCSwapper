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
package com.retronpcswapper.cache;

import java.awt.geom.Area;
import java.awt.geom.Path2D;
import java.awt.geom.PathIterator;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.function.IntPredicate;
import net.runelite.cache.definitions.ModelDefinition;

/**
 * Repaints a live Varrock wall in the 2005 brick texture: relief flattened, grey stone faces merged
 * per plane and mapped the way model 634 maps texture 2. Other faces are kept as they are.
 */
final class RetroWallRepainter
{
	/** Texture 2, small stone bricks. */
	static final short BRICK_TEXTURE = 2;

	/** Model 634's untextured cap colour. */
	static final short CAP_COLOR = 24;

	/** One texture repeat up the wall, from model 634. */
	static final int REPEAT_HEIGHT = 240;

	/** Half a tile: model 634's texture spans the tile edge to edge. */
	private static final int HALF_TILE = 64;

	/** Default relief depth snapped flat, in model units. */
	static final int DEFAULT_RELIEF = 4;

	/** The directions a wall face can face: the axes and both diagonals. */
	private static final int[][] DIRECTIONS = {{1, 0}, {0, 1}, {1, 1}, {1, -1}};

	private static final double FACING = 0.95;

	/** A direction is flattened along when this much of the wall area faces it. */
	private static final double DOMINANT_SHARE = 0.2;

	/**
	 * Faces steeper than this take the texture - walls, and the sloped stone of buttress steps and
	 * chamfers. Only the near-flat tops are caps, in model 634's cap colour.
	 */
	private static final double WALL_NY = 0.9;

	private RetroWallRepainter()
	{
	}

	/** Varrock's stone: the unsaturated greys. */
	static final IntPredicate GREY_STONE = color -> (color >> 7 & 7) == 0;

	static ModelDefinition repaint(ModelDefinition live)
	{
		return repaint(live, GREY_STONE);
	}

	/** Repainted as a family's stone, in that family's texture and cap colour. */
	static ModelDefinition repaint(ModelDefinition live, com.retronpcswapper.RetroWall.Family family)
	{
		if (family == com.retronpcswapper.RetroWall.Family.VARROCK_ROOF)
		{
			return reroof(live);
		}
		if (family == com.retronpcswapper.RetroWall.Family.VARROCK_TENT)
		{
			// Canvas and trim only: there is no stone on a tent
			for (int f = 0; f < live.faceCount; f++)
			{
				live.faceColors[f] = (short) family.repainted(live.faceColors[f]);
			}
			return live;
		}
		ModelDefinition m = repaint(live, family::isStone);
		for (int f = 0; f < m.faceCount; f++)
		{
			if (m.faceTextures != null && m.faceTextures[f] == BRICK_TEXTURE)
			{
				m.faceTextures[f] = (short) family.texture();
			}
			else if (m.faceColors[f] == CAP_COLOR)
			{
				m.faceColors[f] = (short) family.capColor();
			}
		}
		return m;
	}

	/** How far a hung window's back stands off the wall, and each of its layers off the one behind. */
	static final int WINDOW_GAP = 1;

	/** How much further a slit stands off a diagonal wall. */
	static final int DIAGONAL_SLIT_GAP = 2;

	/**
	 * A repainted wall with a 2005 window hung on each face: wall decorations, flat against the
	 * tile's west edge and facing east, turned onto the wall's two faces. Inside is the face left
	 * unpainted, plaster; on a wall that is stone both sides, the west or south one, as live builds
	 * its rooms.
	 * <p>
	 * A decoration layers its lattice over its glass in one plane by render priority, which here
	 * becomes depth: each priority step stands a unit further out, and the whole window draws at
	 * the wall's highest priority, so no stone is biased over it.
	 */
	static ModelDefinition hang(ModelDefinition wall, ModelDefinition outside, ModelDefinition inside)
	{
		Faces faces = facesOf(wall);
		if (!faces.present[0] || !faces.present[1])
		{
			throw new IllegalStateException("Wall " + wall.id + " has no face to hang a window on");
		}
		int insideSide = faces.textured[0] == faces.textured[1] ? 1 : faces.textured[0] ? 1 : 0;
		ModelDefinition hung = wall;
		for (int side = 0; side < 2; side++)
		{
			double sign = side == 0 ? 1 : -1;
			hung = append(hung, side == insideSide ? inside : outside, sign * faces.ax, sign * faces.az, faces.offset[side], faces.priority);
		}
		return hung;
	}

	/**
	 * A repainted wall with a 2005 arrow slit on the faces asked for: its front, the face a straight
	 * wall turns east and a diagonal one south-east before it is placed, its back, or both.
	 */
	static ModelDefinition slit(ModelDefinition wall, ModelDefinition slit, int faces)
	{
		Faces found = facesOf(wall);
		// East, or south-east: the two ways a wall model faces before it is turned
		boolean flipped = found.ax < -1e-6 || Math.abs(found.ax) < 1e-6 || found.az > 1e-6;
		if (flipped)
		{
			throw new IllegalStateException("Wall " + wall.id + " faces neither east nor south-east");
		}
		ModelDefinition hung = wall;
		for (int side = 0; side < 2; side++)
		{
			int face = side == 0 ? com.retronpcswapper.RetroWall.SLIT_FRONT : com.retronpcswapper.RetroWall.SLIT_BACK;
			if ((faces & face) == 0)
			{
				continue;
			}
			if (!found.present[side])
			{
				throw new IllegalStateException("Wall " + wall.id + " has no face " + face + " to hang a slit on");
			}
			double sign = side == 0 ? 1 : -1;
			// Whole-unit vertices stray up to 0.7 off a diagonal plane
			double clear = Math.abs(found.az) > 1e-6 ? DIAGONAL_SLIT_GAP : 0;
			hung = append(hung, slit, sign * found.ax, sign * found.az, found.offset[side] + clear, found.priority);
		}
		return hung;
	}

	/** A wall with another model set on its tile, turned by quarter turns: nothing shared, nothing moved. */
	static ModelDefinition with(ModelDefinition wall, ModelDefinition other, int quarterTurns)
	{
		ModelDefinition m = new ModelDefinition();
		m.id = wall.id;
		m.priority = wall.priority;
		m.vertexCount = wall.vertexCount + other.vertexCount;
		m.vertexX = Arrays.copyOf(wall.vertexX, m.vertexCount);
		m.vertexY = Arrays.copyOf(wall.vertexY, m.vertexCount);
		m.vertexZ = Arrays.copyOf(wall.vertexZ, m.vertexCount);
		for (int v = 0; v < other.vertexCount; v++)
		{
			int x = other.vertexX[v];
			int z = other.vertexZ[v];
			for (int turn = 0; turn < (quarterTurns & 3); turn++)
			{
				int was = x;
				x = z;
				z = -was;
			}
			m.vertexX[wall.vertexCount + v] = x;
			m.vertexY[wall.vertexCount + v] = other.vertexY[v];
			m.vertexZ[wall.vertexCount + v] = z;
		}
		m.faceCount = wall.faceCount + other.faceCount;
		m.faceIndices1 = Arrays.copyOf(wall.faceIndices1, m.faceCount);
		m.faceIndices2 = Arrays.copyOf(wall.faceIndices2, m.faceCount);
		m.faceIndices3 = Arrays.copyOf(wall.faceIndices3, m.faceCount);
		m.faceColors = Arrays.copyOf(wall.faceColors, m.faceCount);
		for (int f = 0; f < other.faceCount; f++)
		{
			int face = wall.faceCount + f;
			m.faceIndices1[face] = wall.vertexCount + other.faceIndices1[f];
			m.faceIndices2[face] = wall.vertexCount + other.faceIndices2[f];
			m.faceIndices3[face] = wall.vertexCount + other.faceIndices3[f];
			m.faceColors[face] = other.faceColors[f];
		}
		for (ModelDefinition part : new ModelDefinition[]{wall, other})
		{
			for (int f = 0; part.faceTextures != null && f < part.faceCount; f++)
			{
				if (part.faceTextures[f] != -1)
				{
					throw new IllegalStateException("Model " + part.id + " is textured");
				}
			}
		}
		m.faceRenderTypes = joined(wall.faceRenderTypes, wall.faceCount, other.faceRenderTypes, other.faceCount, (byte) 0, (byte) 0);
		m.faceTransparencies = joined(wall.faceTransparencies, wall.faceCount, other.faceTransparencies, other.faceCount, (byte) 0, (byte) 0);
		m.faceRenderPriorities = joined(wall.faceRenderPriorities, wall.faceCount, other.faceRenderPriorities, other.faceCount,
			wall.priority, other.priority);
		return m;
	}

	/** Two models' per-face values end to end, null where neither carries any. */
	private static byte[] joined(byte[] first, int firstCount, byte[] second, int secondCount, byte firstDefault, byte secondDefault)
	{
		if (first == null && second == null)
		{
			return null;
		}
		byte[] joined = new byte[firstCount + secondCount];
		for (int f = 0; f < firstCount; f++)
		{
			joined[f] = first == null ? firstDefault : first[f];
		}
		for (int f = 0; f < secondCount; f++)
		{
			joined[firstCount + f] = second == null ? secondDefault : second[f];
		}
		return joined;
	}

	/** The two faces of a wall: the way they look, where each stands along it, and what it wears. */
	private static final class Faces
	{
		double ax;
		double az;
		final double[] offset = new double[2];
		final boolean[] textured = new boolean[2];
		final boolean[] present = new boolean[2];
		byte priority;
	}

	private static Faces facesOf(ModelDefinition wall)
	{
		// The axis the wall faces along, by area
		double[] area = new double[DIRECTIONS.length];
		for (int f = 0; f < wall.faceCount; f++)
		{
			double[] n = faceNormal(wall, f);
			double size = length(n);
			for (int d = 0; size > 1e-6 && d < DIRECTIONS.length; d++)
			{
				double along = (n[0] * DIRECTIONS[d][0] + n[2] * DIRECTIONS[d][1]) / (size * Math.hypot(DIRECTIONS[d][0], DIRECTIONS[d][1]));
				if (Math.abs(along) > FACING)
				{
					area[d] += size;
				}
			}
		}
		int axis = 0;
		for (int d = 1; d < DIRECTIONS.length; d++)
		{
			axis = area[d] > area[axis] ? d : axis;
		}
		double scale = Math.hypot(DIRECTIONS[axis][0], DIRECTIONS[axis][1]);
		double ax = DIRECTIONS[axis][0] / scale;
		double az = DIRECTIONS[axis][1] / scale;

		// Each side's face: the plane holding the most of it
		Faces faces = new Faces();
		faces.ax = ax;
		faces.az = az;
		for (int side = 0; side < 2; side++)
		{
			double sign = side == 0 ? 1 : -1;
			Map<Long, double[]> planes = new HashMap<>();
			for (int f = 0; f < wall.faceCount; f++)
			{
				double[] n = faceNormal(wall, f);
				double size = length(n);
				if (size < 1e-6 || sign * (n[0] * ax + n[2] * az) / size < FACING)
				{
					continue;
				}
				int v = wall.faceIndices1[f];
				double at = sign * (wall.vertexX[v] * ax + wall.vertexZ[v] * az);
				double[] plane = planes.computeIfAbsent(Math.round(at), k -> new double[3]);
				plane[0] += size;
				plane[1] = at;
				plane[2] += wall.faceTextures != null && wall.faceTextures[f] != -1 ? size : -size;
			}
			double[] widest = null;
			for (double[] plane : planes.values())
			{
				widest = widest == null || plane[0] > widest[0] ? plane : widest;
			}
			if (widest == null)
			{
				continue;
			}
			faces.present[side] = true;
			faces.offset[side] = widest[1];
			faces.textured[side] = widest[2] > 0;
		}

		faces.priority = wall.priority;
		for (int f = 0; wall.faceRenderPriorities != null && f < wall.faceCount; f++)
		{
			faces.priority = (byte) Math.max(faces.priority, wall.faceRenderPriorities[f]);
		}
		return faces;
	}

	/** A wall with a decoration added, its back on the plane facing (nx, nz) at an offset. */
	private static ModelDefinition append(ModelDefinition wall, ModelDefinition decoration, double nx, double nz,
		double offset, byte priority)
	{
		if (decoration.faceTextures != null)
		{
			for (short texture : decoration.faceTextures)
			{
				if (texture != -1)
				{
					throw new IllegalStateException("Window " + decoration.id + " is textured");
				}
			}
		}
		int lowest = Integer.MAX_VALUE;
		for (int f = 0; f < decoration.faceCount; f++)
		{
			lowest = Math.min(lowest, decoration.faceRenderPriorities == null ? 0 : decoration.faceRenderPriorities[f]);
		}

		int vertices = wall.vertexCount;
		int faces = wall.faceCount;
		int added = decoration.faceCount;
		ModelDefinition m = new ModelDefinition();
		m.id = wall.id;
		m.priority = wall.priority;
		m.vertexCount = vertices + 3 * added;
		m.vertexX = Arrays.copyOf(wall.vertexX, m.vertexCount);
		m.vertexY = Arrays.copyOf(wall.vertexY, m.vertexCount);
		m.vertexZ = Arrays.copyOf(wall.vertexZ, m.vertexCount);
		m.faceCount = faces + added;
		m.faceIndices1 = Arrays.copyOf(wall.faceIndices1, m.faceCount);
		m.faceIndices2 = Arrays.copyOf(wall.faceIndices2, m.faceCount);
		m.faceIndices3 = Arrays.copyOf(wall.faceIndices3, m.faceCount);
		m.faceColors = Arrays.copyOf(wall.faceColors, m.faceCount);
		m.faceTextures = Arrays.copyOf(wall.faceTextures, m.faceCount);
		m.textureCoords = Arrays.copyOf(wall.textureCoords, m.faceCount);
		m.faceRenderTypes = Arrays.copyOf(wall.faceRenderTypes, m.faceCount);
		m.faceTransparencies = Arrays.copyOf(wall.faceTransparencies, m.faceCount);
		m.faceRenderPriorities = Arrays.copyOf(wall.faceRenderPriorities, m.faceCount);
		m.numTextureFaces = wall.numTextureFaces;
		m.texIndices1 = wall.texIndices1;
		m.texIndices2 = wall.texIndices2;
		m.texIndices3 = wall.texIndices3;
		m.textureRenderTypes = wall.textureRenderTypes;

		for (int f = 0; f < added; f++)
		{
			int layer = (decoration.faceRenderPriorities == null ? 0 : decoration.faceRenderPriorities[f]) - lowest;
			int[] corners = {decoration.faceIndices1[f], decoration.faceIndices2[f], decoration.faceIndices3[f]};
			for (int c = 0; c < 3; c++)
			{
				int v = vertices + 3 * f + c;
				// Out from the wall by how far the vertex stands off the tile edge it was made against
				double out = offset + decoration.vertexX[corners[c]] + HALF_TILE + WINDOW_GAP * (1 + layer);
				double across = decoration.vertexZ[corners[c]];
				m.vertexX[v] = (int) Math.round(nx * out - nz * across);
				m.vertexY[v] = decoration.vertexY[corners[c]];
				m.vertexZ[v] = (int) Math.round(nz * out + nx * across);
			}
			int face = faces + f;
			m.faceIndices1[face] = vertices + 3 * f;
			m.faceIndices2[face] = vertices + 3 * f + 1;
			m.faceIndices3[face] = vertices + 3 * f + 2;
			m.faceColors[face] = decoration.faceColors[f];
			m.faceTextures[face] = -1;
			m.textureCoords[face] = -1;
			m.faceRenderTypes[face] = 0;
			m.faceTransparencies[face] = decoration.faceTransparencies == null ? 0 : decoration.faceTransparencies[f];
			m.faceRenderPriorities[face] = priority;
		}
		return m;
	}

	private static double[] faceNormal(ModelDefinition m, int f)
	{
		int a = m.faceIndices1[f];
		int b = m.faceIndices2[f];
		int c = m.faceIndices3[f];
		return normal(m.vertexX[a], m.vertexY[a], m.vertexZ[a], m.vertexX[b], m.vertexY[b], m.vertexZ[b],
			m.vertexX[c], m.vertexY[c], m.vertexZ[c]);
	}

	/**
	 * A roof with its shingle mapped as 2005 mapped its tiles, the texture's width running down the
	 * slope where live runs it along the eaves. Nothing else changes. In place.
	 */
	static ModelDefinition reroof(ModelDefinition live)
	{
		if (live.faceTextures == null || live.textureCoords == null)
		{
			return live;
		}
		java.util.Set<Integer> turned = new java.util.TreeSet<>();
		for (int f = 0; f < live.faceCount; f++)
		{
			if (live.faceTextures[f] != com.retronpcswapper.RetroWall.SHINGLE_TEXTURE)
			{
				continue;
			}
			if (live.textureCoords[f] == -1)
			{
				throw new IllegalStateException("Model " + live.id + " maps a shingle face by its own corners");
			}
			turned.add(live.textureCoords[f] & 0xFF);
		}
		for (int coord : turned)
		{
			int p = live.texIndices1[coord];
			int m = live.texIndices2[coord];
			int n = live.texIndices3[coord];
			int corner = vertex(live, live.vertexX[m] + live.vertexX[n] - live.vertexX[p],
				live.vertexY[m] + live.vertexY[n] - live.vertexY[p],
				live.vertexZ[m] + live.vertexZ[n] - live.vertexZ[p]);
			live.texIndices1[coord] = (short) m;
			live.texIndices2[coord] = (short) corner;
			live.texIndices3[coord] = (short) p;
		}
		return live;
	}

	/** The vertex at a point, added when the model has none there. */
	private static int vertex(ModelDefinition m, int x, int y, int z)
	{
		for (int v = 0; v < m.vertexCount; v++)
		{
			if (m.vertexX[v] == x && m.vertexY[v] == y && m.vertexZ[v] == z)
			{
				return v;
			}
		}
		int v = m.vertexCount++;
		m.vertexX = Arrays.copyOf(m.vertexX, v + 1);
		m.vertexY = Arrays.copyOf(m.vertexY, v + 1);
		m.vertexZ = Arrays.copyOf(m.vertexZ, v + 1);
		m.vertexX[v] = x;
		m.vertexY[v] = y;
		m.vertexZ[v] = z;
		if (m.packedVertexGroups != null)
		{
			m.packedVertexGroups = Arrays.copyOf(m.packedVertexGroups, v + 1);
		}
		return v;
	}

	static ModelDefinition repaint(ModelDefinition live, IntPredicate stoneColor)
	{
		return repaint(live, stoneColor, DEFAULT_RELIEF);
	}

	/**
	 * @param stoneColor which unlit face colours are the wall's stone - the rest is kept as it is
	 */
	static ModelDefinition repaint(ModelDefinition live, IntPredicate stoneColor, int relief)
	{
		double[] x = new double[live.vertexCount];
		double[] y = new double[live.vertexCount];
		double[] z = new double[live.vertexCount];
		for (int v = 0; v < live.vertexCount; v++)
		{
			x[v] = live.vertexX[v];
			y[v] = live.vertexY[v];
			z[v] = live.vertexZ[v];
		}
		for (int[] direction : dominantDirections(live, x, y, z))
		{
			snap(live, x, y, z, direction, relief, stoneColor);
		}

		Builder out = new Builder(live.priority);
		Map<String, Group> groups = new LinkedHashMap<>();

		for (int f = 0; f < live.faceCount; f++)
		{
			int a = live.faceIndices1[f];
			int b = live.faceIndices2[f];
			int c = live.faceIndices3[f];
			double[] n = normal(x[a], y[a], z[a], x[b], y[b], z[b], x[c], y[c], z[c]);
			double length = length(n);
			if (length < 1e-6)
			{
				continue;
			}

			if (!isStone(live, f, stoneColor))
			{
				out.copyFace(live, f, x, y, z);
				continue;
			}

			n[0] /= length;
			n[1] /= length;
			n[2] /= length;
			boolean wall = Math.abs(n[1]) < WALL_NY;
			double offset = n[0] * x[a] + n[1] * y[a] + n[2] * z[a];
			// Kept apart by render priority too: where a model lays one face over another in the same
			// plane, the priority is what decides the winner, and the stand-in carries it as depth bias
			byte priority = live.faceRenderPriorities == null ? live.priority : live.faceRenderPriorities[f];
			String key = (wall ? "w" : "c") + Math.round(n[0] * 100) + "," + Math.round(n[1] * 100) + ","
				+ Math.round(n[2] * 100) + "@" + Math.round(offset * 2) + "p" + priority;
			Group group = groups.computeIfAbsent(key, k -> new Group(n, offset, wall, priority));
			group.add(x[a], y[a], z[a], x[b], y[b], z[b], x[c], y[c], z[c]);
		}

		for (Group group : groups.values())
		{
			group.emit(out);
		}
		return liftTies(out.build(live.id));
	}

	/**
	 * The directions the wall itself runs across, by area. Chamfers on a block face the diagonals
	 * too, and flattening along those would pull the block off the face it was just snapped to.
	 */
	private static List<int[]> dominantDirections(ModelDefinition m, double[] x, double[] y, double[] z)
	{
		double[] area = new double[DIRECTIONS.length];
		double total = 0;
		for (int f = 0; f < m.faceCount; f++)
		{
			int a = m.faceIndices1[f];
			int b = m.faceIndices2[f];
			int c = m.faceIndices3[f];
			double[] n = normal(x[a], y[a], z[a], x[b], y[b], z[b], x[c], y[c], z[c]);
			double length = length(n);
			if (length < 1e-6 || Math.abs(n[1]) / length > 1 - FACING)
			{
				continue;
			}
			total += length;
			for (int d = 0; d < DIRECTIONS.length; d++)
			{
				double dx = DIRECTIONS[d][0];
				double dz = DIRECTIONS[d][1];
				if (Math.abs(n[0] * dx + n[2] * dz) / (length * Math.sqrt(dx * dx + dz * dz)) > FACING)
				{
					area[d] += length;
				}
			}
		}

		List<int[]> dominant = new ArrayList<>();
		for (int d = 0; d < DIRECTIONS.length; d++)
		{
			if (total > 0 && area[d] / total >= DOMINANT_SHARE)
			{
				dominant.add(DIRECTIONS[d]);
			}
		}
		return dominant;
	}

	/**
	 * Raises a kept face one render priority where it lies over repainted stone in the same plane at
	 * the same priority. The live model won that tie by drawing order on identical depths; the
	 * repaint rebuilds the stone, so the depths differ, and only the bias the priority becomes can
	 * settle it. Kept faces are the overlays - frames, rails, glazing bars - so they win.
	 */
	static ModelDefinition liftTies(ModelDefinition m)
	{
		double[][] normals = new double[m.faceCount][];
		double[] offsets = new double[m.faceCount];
		for (int f = 0; f < m.faceCount; f++)
		{
			int a = m.faceIndices1[f];
			int b = m.faceIndices2[f];
			int c = m.faceIndices3[f];
			double[] n = normal(m.vertexX[a], m.vertexY[a], m.vertexZ[a], m.vertexX[b], m.vertexY[b], m.vertexZ[b],
				m.vertexX[c], m.vertexY[c], m.vertexZ[c]);
			double length = length(n);
			normals[f] = new double[]{n[0] / length, n[1] / length, n[2] / length};
			offsets[f] = dot(normals[f], m.vertexX[a], m.vertexY[a], m.vertexZ[a]);
		}

		for (int kept = 0; kept < m.faceCount; kept++)
		{
			if (m.faceTextures[kept] != -1 || m.faceColors[kept] == CAP_COLOR)
			{
				continue;
			}
			for (int brick = 0; brick < m.faceCount; brick++)
			{
				if (m.faceTextures[brick] == -1 || m.faceRenderPriorities[brick] != m.faceRenderPriorities[kept])
				{
					continue;
				}
				double[] n = normals[brick];
				double[] k = normals[kept];
				if (n[0] * k[0] + n[1] * k[1] + n[2] * k[2] < 0.99 || Math.abs(offsets[brick] - offsets[kept]) > 0.75)
				{
					continue;
				}
				if (overlap(m, brick, kept, n) > 2)
				{
					m.faceRenderPriorities[kept]++;
					break;
				}
			}
		}
		return m;
	}

	/** How much of a kept face lies over brick in its plane at its own priority. */
	static double tieArea(ModelDefinition m, int kept)
	{
		double total = 0;
		int a = m.faceIndices1[kept];
		int b = m.faceIndices2[kept];
		int c = m.faceIndices3[kept];
		double[] k = normal(m.vertexX[a], m.vertexY[a], m.vertexZ[a], m.vertexX[b], m.vertexY[b], m.vertexZ[b],
			m.vertexX[c], m.vertexY[c], m.vertexZ[c]);
		double kl = length(k);
		k = new double[]{k[0] / kl, k[1] / kl, k[2] / kl};
		double ko = dot(k, m.vertexX[a], m.vertexY[a], m.vertexZ[a]);
		for (int f = 0; f < m.faceCount; f++)
		{
			if (m.faceTextures[f] == -1 || m.faceRenderPriorities[f] != m.faceRenderPriorities[kept])
			{
				continue;
			}
			int fa = m.faceIndices1[f];
			int fb = m.faceIndices2[f];
			int fc = m.faceIndices3[f];
			double[] n = normal(m.vertexX[fa], m.vertexY[fa], m.vertexZ[fa], m.vertexX[fb], m.vertexY[fb], m.vertexZ[fb],
				m.vertexX[fc], m.vertexY[fc], m.vertexZ[fc]);
			double nl2 = length(n);
			n = new double[]{n[0] / nl2, n[1] / nl2, n[2] / nl2};
			if (n[0] * k[0] + n[1] * k[1] + n[2] * k[2] < 0.99
				|| Math.abs(dot(n, m.vertexX[fa], m.vertexY[fa], m.vertexZ[fa]) - ko) > 0.75)
			{
				continue;
			}
			total += overlap(m, f, kept, n);
		}
		return total;
	}

	/** The area two faces share, seen along a normal. */
	private static double overlap(ModelDefinition m, int f, int g, double[] n)
	{
		double[] up = Math.abs(n[1]) < 0.9 ? new double[]{0, 1, 0} : new double[]{1, 0, 0};
		double[] s = {up[1] * n[2] - up[2] * n[1], up[2] * n[0] - up[0] * n[2], up[0] * n[1] - up[1] * n[0]};
		double sl = length(s);
		s = new double[]{s[0] / sl, s[1] / sl, s[2] / sl};
		double[] t = {n[1] * s[2] - n[2] * s[1], n[2] * s[0] - n[0] * s[2], n[0] * s[1] - n[1] * s[0]};
		Area area = flat(m, f, s, t);
		area.intersect(flat(m, g, s, t));
		double sum = 0;
		for (List<double[]> loop : Triangulator.loopsOf(area))
		{
			sum += Math.abs(Triangulator.signedArea(loop));
		}
		return sum;
	}

	private static Area flat(ModelDefinition m, int f, double[] s, double[] t)
	{
		Path2D.Double path = new Path2D.Double();
		int[] corners = {m.faceIndices1[f], m.faceIndices2[f], m.faceIndices3[f]};
		for (int i = 0; i < 3; i++)
		{
			int v = corners[i];
			double u = dot(s, m.vertexX[v], m.vertexY[v], m.vertexZ[v]);
			double w = dot(t, m.vertexX[v], m.vertexY[v], m.vertexZ[v]);
			if (i == 0)
			{
				path.moveTo(u, w);
			}
			else
			{
				path.lineTo(u, w);
			}
		}
		path.closePath();
		return new Area(path);
	}

	/**
	 * Flattens relief facing along one horizontal direction: every vertex lying within
	 * {@code relief} behind a face plane facing that way - mortar grooves, block chamfers - moves
	 * forward onto it, along the direction, so the outline across it is kept.
	 */
	private static void snap(ModelDefinition m, double[] x, double[] y, double[] z, int[] direction, int relief,
		IntPredicate stoneColor)
	{
		double dx = direction[0];
		double dz = direction[1];
		double scale = Math.sqrt(dx * dx + dz * dz);
		double reach = relief * scale + 1e-6;
		double[] bounds = {Double.MAX_VALUE, -Double.MAX_VALUE, Double.MAX_VALUE, -Double.MAX_VALUE};
		for (int v = 0; v < x.length; v++)
		{
			bounds[0] = Math.min(bounds[0], x[v]);
			bounds[1] = Math.max(bounds[1], x[v]);
			bounds[2] = Math.min(bounds[2], z[v]);
			bounds[3] = Math.max(bounds[3], z[v]);
		}

		// Only stone is flattened, and only where it touches nothing kept: a corner a plaster panel
		// shares with the skirting moved, and the panel would lean into the skirting and fight it
		boolean[] stone = new boolean[x.length];
		boolean[] kept = new boolean[x.length];
		for (int f = 0; f < m.faceCount; f++)
		{
			boolean[] mark = isStone(m, f, stoneColor) ? stone : kept;
			mark[m.faceIndices1[f]] = true;
			mark[m.faceIndices2[f]] = true;
			mark[m.faceIndices3[f]] = true;
		}
		for (int v = 0; v < x.length; v++)
		{
			stone[v] &= !kept[v];
		}

		for (int sign = 1; sign >= -1; sign -= 2)
		{
			// Signed so that larger is further out
			TreeSet<Double> planes = new TreeSet<>();
			for (int f = 0; f < m.faceCount; f++)
			{
				int a = m.faceIndices1[f];
				int b = m.faceIndices2[f];
				int c = m.faceIndices3[f];
				double[] n = normal(x[a], y[a], z[a], x[b], y[b], z[b], x[c], y[c], z[c]);
				double length = length(n);
				// Stone planes only: a skirting board stands proud of the wall, and stone pulled onto its
				// face would fight it for depth
				if (length > 1e-6 && isStone(m, f, stoneColor) && sign * (n[0] * dx + n[2] * dz) / (length * scale) > FACING)
				{
					planes.add(Math.rint(sign * (x[a] * dx + z[a] * dz) * 2) / 2);
				}
			}

			// Outermost first, so a plane recessed behind another is itself pulled forward
			double[] targets = new double[x.length];
			java.util.Arrays.fill(targets, Double.NaN);
			for (double plane : planes.descendingSet())
			{
				for (int v = 0; v < x.length; v++)
				{
					double coordinate = sign * (x[v] * dx + z[v] * dz);
					if (stone[v] && Double.isNaN(targets[v]) && coordinate < plane + 0.5 && coordinate > plane - reach)
					{
						targets[v] = plane;
					}
				}
			}
			for (int v = 0; v < x.length; v++)
			{
				if (Double.isNaN(targets[v]))
				{
					continue;
				}
				double target = sign * targets[v];
				if (dx == 0 || dz == 0)
				{
					double step = (target - (x[v] * dx + z[v] * dz)) / (scale * scale);
					x[v] += step * dx;
					z[v] += step * dz;
					continue;
				}

				// Along a diagonal, a vertex on the tile's edge stays put: that is where the wall meets the
				// next one, and sliding it along the edge opens a slit at the seam. One the move would
				// carry past the model's bounds stops at them, still on the target plane
				if (x[v] == bounds[0] || x[v] == bounds[1] || z[v] == bounds[2] || z[v] == bounds[3])
				{
					continue;
				}
				// A move of an odd number of units would leave the vertex on half units, which the merged
				// stone and the kept faces round apart; the nearest whole point on the plane instead
				double change = target - (x[v] * dx + z[v] * dz);
				double nx = x[v] + Math.floor(change / 2) * dx;
				double nz = z[v] + (change - Math.floor(change / 2)) * dz;
				if (nx < bounds[0] || nx > bounds[1])
				{
					nx = clamp(nx, bounds[0], bounds[1]);
					nz = (target - nx * dx) / dz;
				}
				if (nz < bounds[2] || nz > bounds[3])
				{
					nz = clamp(nz, bounds[2], bounds[3]);
					nx = clamp((target - nz * dz) / dx, bounds[0], bounds[1]);
				}
				x[v] = nx;
				z[v] = nz;
			}
		}
	}

	private static double clamp(double value, double min, double max)
	{
		return Math.max(min, Math.min(max, value));
	}

	/** Untextured, opaque and in Varrock's greys. */
	static boolean isStone(ModelDefinition m, int face)
	{
		return isStone(m, face, GREY_STONE);
	}

	/** Untextured, opaque and in the stone's colours. */
	static boolean isStone(ModelDefinition m, int face, IntPredicate stoneColor)
	{
		if (m.faceTextures != null && m.faceTextures[face] != -1)
		{
			return false;
		}
		if (m.faceTransparencies != null && m.faceTransparencies[face] != 0)
		{
			return false;
		}
		return stoneColor.test(m.faceColors[face] & 0xFFFF);
	}

	private static double[] normal(double ax, double ay, double az, double bx, double by, double bz,
		double cx, double cy, double cz)
	{
		double ux = bx - ax, uy = by - ay, uz = bz - az;
		double vx = cx - ax, vy = cy - ay, vz = cz - az;
		return new double[]{uy * vz - uz * vy, uz * vx - ux * vz, ux * vy - uy * vx};
	}

	private static double length(double[] n)
	{
		return Math.sqrt(n[0] * n[0] + n[1] * n[1] + n[2] * n[2]);
	}

	/** Coplanar stone faces of one material, merged in the plane's own 2D basis. */
	private static final class Group
	{
		final double[] n;
		final double offset;
		final boolean wall;
		/** In-plane axes: s across, t along y on a wall. */
		final double[] s;
		final double[] t;
		final double[] origin;
		final Area area = new Area();

		/** Where the texture repeats start, set as the group is emitted: see {@link #emit}. */
		private double rise;
		private double lift;
		private double anchorS;
		private double spanS;

		/** The render priority the group's faces had. */
		final byte priority;

		Group(double[] n, double offset, boolean wall, byte priority)
		{
			this.priority = priority;
			this.n = n;
			this.offset = offset;
			this.wall = wall;
			double[] up = wall ? new double[]{0, 1, 0} : new double[]{0, 0, 1};
			double dot = up[0] * n[0] + up[1] * n[1] + up[2] * n[2];
			double[] along = {up[0] - dot * n[0], up[1] - dot * n[1], up[2] - dot * n[2]};
			double length = length(along);
			if (length < 1e-6)
			{
				along = new double[]{1, 0, 0};
				length = 1;
			}
			t = new double[]{along[0] / length, along[1] / length, along[2] / length};
			s = new double[]{
				t[1] * n[2] - t[2] * n[1],
				t[2] * n[0] - t[0] * n[2],
				t[0] * n[1] - t[1] * n[0]};
			origin = new double[]{n[0] * offset, n[1] * offset, n[2] * offset};
		}

		void add(double ax, double ay, double az, double bx, double by, double bz, double cx, double cy, double cz)
		{
			Path2D.Double path = new Path2D.Double();
			path.moveTo(dot(s, ax, ay, az), dot(t, ax, ay, az));
			path.lineTo(dot(s, bx, by, bz), dot(t, bx, by, bz));
			path.lineTo(dot(s, cx, cy, cz), dot(t, cx, cy, cz));
			path.closePath();
			area.add(new Area(path));
		}

		/**
		 * Triangulates the merged region, cut at each texture repeat on a wall: the GPU clamps the
		 * texture rather than repeating it, so each repeat needs a triangle of its own.
		 */
		void emit(Builder out)
		{
			if (area.isEmpty())
			{
				return;
			}

			Rectangle2D bounds = area.getBounds2D();
			if (!wall)
			{
				emitRegion(out, area, -1, 0);
				return;
			}

			// Up the wall, model y (negative upward) is linear in t: band k spans y in [-(k+1)*240, -k*240]
			rise = Math.sqrt(1 - n[1] * n[1]);
			lift = n[1] * offset;
			int first = (int) Math.floor(-(bounds.getMaxY() * rise + lift) / REPEAT_HEIGHT + 1e-6);
			int last = (int) Math.floor(-(bounds.getMinY() * rise + lift) / REPEAT_HEIGHT - 1e-6);

			// Across it, s is horizontal: repeat r spans the tile from its anchor edge, r tiles along
			double[] anchor = Builder.anchor(n, origin);
			anchorS = s[0] * anchor[0] + s[2] * anchor[1];
			spanS = s[0] * anchor[2] + s[2] * anchor[3];
			double fromS = (bounds.getMinX() - anchorS) / spanS;
			double toS = (bounds.getMaxX() - anchorS) / spanS;
			int firstRepeat = (int) Math.floor(Math.min(fromS, toS) + 1e-6);
			int lastRepeat = (int) Math.ceil(Math.max(fromS, toS) - 1e-6) - 1;

			for (int band = first; band <= last; band++)
			{
				double top = (-(band + 1.0) * REPEAT_HEIGHT - lift) / rise;
				double bottom = (-band * (double) REPEAT_HEIGHT - lift) / rise;
				for (int repeat = firstRepeat; repeat <= lastRepeat; repeat++)
				{
					double s0 = anchorS + repeat * spanS;
					double s1 = s0 + spanS;
					Area piece = new Area(new Rectangle2D.Double(Math.min(s0, s1), top,
						Math.abs(spanS), bottom - top));
					piece.intersect(area);
					if (!piece.isEmpty())
					{
						emitRegion(out, piece, band, repeat);
					}
				}
			}
		}

		/**
		 * The texture triangle for one repeat, laid out as model 634's - up the wall one repeat from the
		 * band's foot, across from the tile edge - and on this face's own plane. Off the plane, the GPU
		 * projects each corner onto it along the camera ray, which a sloped face turns into streaks.
		 */
		private int textureTriangle(Builder out, int band, int repeat)
		{
			double foot = -band * (double) REPEAT_HEIGHT;
			double across = anchorS + repeat * spanS;
			double[] p = point(across, (foot - lift) / rise);
			double[] up = point(across, (foot - REPEAT_HEIGHT - lift) / rise);
			double[] next = point(across + spanS, (foot - lift) / rise);
			return out.textureTriangle(this, band, repeat, p, up, next);
		}

		private double[] point(double sCoord, double tCoord)
		{
			return new double[]{
				origin[0] + s[0] * sCoord + t[0] * tCoord,
				origin[1] + s[1] * sCoord + t[1] * tCoord,
				origin[2] + s[2] * sCoord + t[2] * tCoord};
		}

		private void emitRegion(Builder out, Area region, int band, int repeat)
		{
			int triangle = band < 0 ? -1 : textureTriangle(out, band, repeat);
			short color = band < 0 ? CAP_COLOR : 127;
			short texture = band < 0 ? -1 : BRICK_TEXTURE;

			for (double[][] polygon : Triangulator.triangulate(region))
			{
				int[] corners = new int[3];
				for (int i = 0; i < 3; i++)
				{
					double[] p = polygon[i];
					corners[i] = out.vertex(
						origin[0] + s[0] * p[0] + t[0] * p[1],
						origin[1] + s[1] * p[0] + t[1] * p[1],
						origin[2] + s[2] * p[0] + t[2] * p[1]);
				}
				out.face(corners[0], corners[1], corners[2], n, color, texture, triangle, priority);
			}
		}
	}

	private static double dot(double[] axis, double x, double y, double z)
	{
		return axis[0] * x + axis[1] * y + axis[2] * z;
	}

	/** Ear clipping over an area's outlines, holes bridged into the outline that holds them. */
	static final class Triangulator
	{
		private static final double EPSILON = 1e-6;

		private Triangulator()
		{
		}

		static List<double[][]> triangulate(Area area)
		{
			List<List<double[]>> loops = loops(area);
			List<List<double[]>> outers = new ArrayList<>();
			List<List<double[]>> holes = new ArrayList<>();
			for (List<double[]> loop : loops)
			{
				// Counter-clockwise outlines are the region; clockwise ones are holes in it
				if (signedArea(loop) > 0)
				{
					outers.add(loop);
				}
				else
				{
					holes.add(loop);
				}
			}

			List<double[][]> triangles = new ArrayList<>();
			for (List<double[]> outer : outers)
			{
				List<List<double[]>> mine = new ArrayList<>();
				for (List<double[]> hole : holes)
				{
					if (contains(outer, hole.get(0)))
					{
						mine.add(hole);
					}
				}
				List<double[]> polygon = new ArrayList<>(outer);
				mine.sort((a, b) -> Double.compare(maxX(b), maxX(a)));
				for (List<double[]> hole : mine)
				{
					polygon = bridge(polygon, hole);
				}
				clip(polygon, triangles);
			}
			return triangles;
		}

		static List<List<double[]>> loopsOf(Area area)
		{
			return loops(area);
		}

		/** The area's closed outlines, counter-clockwise for the region, duplicates and collinear points dropped. */
		private static List<List<double[]>> loops(Area area)
		{
			List<List<double[]>> loops = new ArrayList<>();
			List<double[]> current = new ArrayList<>();
			double[] coords = new double[6];
			for (PathIterator it = area.getPathIterator(null); !it.isDone(); it.next())
			{
				int type = it.currentSegment(coords);
				if (type == PathIterator.SEG_MOVETO)
				{
					current = new ArrayList<>();
					current.add(new double[]{round(coords[0]), round(coords[1])});
				}
				else if (type == PathIterator.SEG_LINETO)
				{
					current.add(new double[]{round(coords[0]), round(coords[1])});
				}
				else if (type == PathIterator.SEG_CLOSE)
				{
					List<double[]> clean = clean(current);
					if (clean.size() >= 3 && Math.abs(signedArea(clean)) > EPSILON)
					{
						loops.add(clean);
					}
				}
			}

			// Area's winding is not documented; orient so the largest loop counts as the region
			double largest = 0;
			for (List<double[]> loop : loops)
			{
				if (Math.abs(signedArea(loop)) > Math.abs(largest))
				{
					largest = signedArea(loop);
				}
			}
			if (largest < 0)
			{
				for (List<double[]> loop : loops)
				{
					java.util.Collections.reverse(loop);
				}
			}
			return loops;
		}

		private static double round(double value)
		{
			return Math.round(value * 1000) / 1000.0;
		}

		private static List<double[]> clean(List<double[]> points)
		{
			List<double[]> out = new ArrayList<>();
			for (double[] p : points)
			{
				if (out.isEmpty() || !same(out.get(out.size() - 1), p))
				{
					out.add(p);
				}
			}
			while (out.size() > 1 && same(out.get(0), out.get(out.size() - 1)))
			{
				out.remove(out.size() - 1);
			}

			boolean changed = true;
			while (changed && out.size() >= 3)
			{
				changed = false;
				for (int i = 0; i < out.size(); i++)
				{
					double[] a = out.get((i + out.size() - 1) % out.size());
					double[] b = out.get(i);
					double[] c = out.get((i + 1) % out.size());
					if (Math.abs(cross(a, b, c)) < 1e-3)
					{
						out.remove(i);
						changed = true;
						break;
					}
				}
			}
			return out;
		}

		private static boolean same(double[] a, double[] b)
		{
			return Math.abs(a[0] - b[0]) < 1e-3 && Math.abs(a[1] - b[1]) < 1e-3;
		}

		static double signedArea(List<double[]> loop)
		{
			double sum = 0;
			for (int i = 0; i < loop.size(); i++)
			{
				double[] a = loop.get(i);
				double[] b = loop.get((i + 1) % loop.size());
				sum += a[0] * b[1] - b[0] * a[1];
			}
			return sum / 2;
		}

		private static double cross(double[] a, double[] b, double[] c)
		{
			return (b[0] - a[0]) * (c[1] - a[1]) - (b[1] - a[1]) * (c[0] - a[0]);
		}

		private static double maxX(List<double[]> loop)
		{
			double max = Double.NEGATIVE_INFINITY;
			for (double[] p : loop)
			{
				max = Math.max(max, p[0]);
			}
			return max;
		}

		private static boolean contains(List<double[]> loop, double[] p)
		{
			boolean inside = false;
			for (int i = 0, j = loop.size() - 1; i < loop.size(); j = i++)
			{
				double[] a = loop.get(i);
				double[] b = loop.get(j);
				if ((a[1] > p[1]) != (b[1] > p[1])
					&& p[0] < (b[0] - a[0]) * (p[1] - a[1]) / (b[1] - a[1]) + a[0])
				{
					inside = !inside;
				}
			}
			return inside;
		}

		/**
		 * Joins a hole into the polygon around it along a segment from the hole's rightmost vertex to
		 * the nearest polygon vertex that sees it, walking the hole the other way round.
		 */
		private static List<double[]> bridge(List<double[]> polygon, List<double[]> hole)
		{
			int h = 0;
			for (int i = 1; i < hole.size(); i++)
			{
				if (hole.get(i)[0] > hole.get(h)[0])
				{
					h = i;
				}
			}
			double[] from = hole.get(h);

			int best = -1;
			double bestDistance = Double.MAX_VALUE;
			for (int i = 0; i < polygon.size(); i++)
			{
				double[] to = polygon.get(i);
				double distance = (to[0] - from[0]) * (to[0] - from[0]) + (to[1] - from[1]) * (to[1] - from[1]);
				if (distance < bestDistance && visible(from, to, polygon, hole))
				{
					best = i;
					bestDistance = distance;
				}
			}
			if (best < 0)
			{
				return polygon;
			}

			List<double[]> joined = new ArrayList<>();
			for (int i = 0; i <= best; i++)
			{
				joined.add(polygon.get(i));
			}
			for (int i = 0; i <= hole.size(); i++)
			{
				joined.add(hole.get((h + i) % hole.size()));
			}
			for (int i = best; i < polygon.size(); i++)
			{
				joined.add(polygon.get(i));
			}
			return joined;
		}

		private static boolean visible(double[] from, double[] to, List<double[]> polygon, List<double[]> hole)
		{
			for (List<double[]> loop : java.util.Arrays.asList(polygon, hole))
			{
				for (int i = 0; i < loop.size(); i++)
				{
					double[] a = loop.get(i);
					double[] b = loop.get((i + 1) % loop.size());
					if (same(a, from) || same(b, from) || same(a, to) || same(b, to))
					{
						continue;
					}
					if (intersects(from, to, a, b))
					{
						return false;
					}
				}
			}
			return true;
		}

		private static boolean intersects(double[] p1, double[] p2, double[] q1, double[] q2)
		{
			double d1 = cross(q1, q2, p1);
			double d2 = cross(q1, q2, p2);
			double d3 = cross(p1, p2, q1);
			double d4 = cross(p1, p2, q2);
			return ((d1 > EPSILON && d2 < -EPSILON) || (d1 < -EPSILON && d2 > EPSILON))
				&& ((d3 > EPSILON && d4 < -EPSILON) || (d3 < -EPSILON && d4 > EPSILON));
		}

		/** Ear clipping of a counter-clockwise polygon, possibly with bridge seams. */
		private static void clip(List<double[]> polygon, List<double[][]> out)
		{
			List<double[]> remaining = new ArrayList<>(polygon);
			int guard = remaining.size() * remaining.size() + 10;
			while (remaining.size() > 3 && guard-- > 0)
			{
				boolean clipped = false;
				for (int i = 0; i < remaining.size(); i++)
				{
					double[] a = remaining.get((i + remaining.size() - 1) % remaining.size());
					double[] b = remaining.get(i);
					double[] c = remaining.get((i + 1) % remaining.size());
					double turn = cross(a, b, c);
					if (Math.abs(turn) < EPSILON)
					{
						// Collinear, or a bridge seam folding back on itself: no area to keep
						remaining.remove(i);
						clipped = true;
						break;
					}
					if (turn < 0 || containsAny(a, b, c, remaining))
					{
						continue;
					}
					out.add(new double[][]{a, b, c});
					remaining.remove(i);
					clipped = true;
					break;
				}
				if (!clipped)
				{
					break;
				}
			}
			if (remaining.size() == 3 && cross(remaining.get(0), remaining.get(1), remaining.get(2)) > EPSILON)
			{
				out.add(new double[][]{remaining.get(0), remaining.get(1), remaining.get(2)});
			}
		}

		private static boolean containsAny(double[] a, double[] b, double[] c, List<double[]> points)
		{
			for (double[] p : points)
			{
				if (p == a || p == b || p == c || same(p, a) || same(p, b) || same(p, c))
				{
					continue;
				}
				if (cross(a, b, p) >= -EPSILON && cross(b, c, p) >= -EPSILON && cross(c, a, p) >= -EPSILON)
				{
					return true;
				}
			}
			return false;
		}
	}

	/** Accumulates the repainted model, welding vertices by position. */
	private static final class Builder
	{
		final byte priority;
		final List<int[]> vertices = new ArrayList<>();
		final Map<Long, Integer> byPosition = new HashMap<>();
		final List<int[]> faces = new ArrayList<>();
		final List<Short> colors = new ArrayList<>();
		final List<Short> textures = new ArrayList<>();
		final List<Byte> coords = new ArrayList<>();
		final List<Byte> renderTypes = new ArrayList<>();
		final List<Byte> transparencies = new ArrayList<>();
		final List<Byte> priorities = new ArrayList<>();
		final List<int[]> triangles = new ArrayList<>();
		final Map<List<Object>, Integer> triangleKeys = new HashMap<>();

		Builder(byte priority)
		{
			this.priority = priority;
		}

		int vertex(double x, double y, double z)
		{
			int ix = (int) Math.round(x);
			int iy = (int) Math.round(y);
			int iz = (int) Math.round(z);
			long key = ((long) (ix & 0x1FFFFF) << 42) | ((long) (iy & 0x1FFFFF) << 21) | (iz & 0x1FFFFF);
			Integer index = byPosition.get(key);
			if (index == null)
			{
				index = vertices.size();
				vertices.add(new int[]{ix, iy, iz});
				byPosition.put(key, index);
			}
			return index;
		}

		void copyFace(ModelDefinition m, int f, double[] x, double[] y, double[] z)
		{
			int a = vertex(x[m.faceIndices1[f]], y[m.faceIndices1[f]], z[m.faceIndices1[f]]);
			int b = vertex(x[m.faceIndices2[f]], y[m.faceIndices2[f]], z[m.faceIndices2[f]]);
			int c = vertex(x[m.faceIndices3[f]], y[m.faceIndices3[f]], z[m.faceIndices3[f]]);
			if (a == b || b == c || a == c)
			{
				return;
			}
			faces.add(new int[]{a, b, c});
			colors.add(m.faceColors[f]);
			// A kept face keeps its texture and the texture triangle that maps it - a roof's slate
			// trim drawn without one shows its placeholder colour, 127, as a white line
			short texture = m.faceTextures == null ? -1 : m.faceTextures[f];
			textures.add(texture);
			coords.add(texture == -1 ? -1 : (byte) liveTriangle(m, f, x, y, z));
			renderTypes.add(m.faceRenderTypes == null ? 0 : m.faceRenderTypes[f]);
			transparencies.add(m.faceTransparencies == null ? 0 : m.faceTransparencies[f]);
			priorities.add(m.faceRenderPriorities == null ? priority : m.faceRenderPriorities[f]);
		}

		/** A live texture triangle carried over, onto this model's vertices, or -1 for none. */
		private int liveTriangle(ModelDefinition m, int f, double[] x, double[] y, double[] z)
		{
			if (m.textureCoords == null || m.textureCoords[f] == -1)
			{
				return -1;
			}
			int t = m.textureCoords[f] & 0xFF;
			List<Object> key = java.util.Arrays.asList("live", t);
			Integer index = triangleKeys.get(key);
			if (index == null)
			{
				int p = m.texIndices1[t] & 0xFFFF;
				int q = m.texIndices2[t] & 0xFFFF;
				int r = m.texIndices3[t] & 0xFFFF;
				index = triangles.size();
				triangles.add(new int[]{vertex(x[p], y[p], z[p]), vertex(x[q], y[q], z[q]), vertex(x[r], y[r], z[r])});
				triangleKeys.put(key, index);
			}
			return index;
		}

		void face(int a, int b, int c, double[] n, short color, short texture, int triangle, byte facePriority)
		{
			if (a == b || b == c || a == c)
			{
				return;
			}
			int[] va = vertices.get(a), vb = vertices.get(b), vc = vertices.get(c);
			double[] fn = normal(va[0], va[1], va[2], vb[0], vb[1], vb[2], vc[0], vc[1], vc[2]);
			if (length(fn) < 1e-6)
			{
				return;
			}
			if (fn[0] * n[0] + fn[1] * n[1] + fn[2] * n[2] < 0)
			{
				int swap = b;
				b = c;
				c = swap;
			}
			faces.add(new int[]{a, b, c});
			colors.add(color);
			textures.add(texture);
			coords.add((byte) triangle);
			renderTypes.add((byte) 0);
			transparencies.add((byte) 0);
			priorities.add(facePriority);
		}

		/**
		 * Where a wall plane's texture starts and which way it runs across, laid out as model 634's:
		 * from the tile's +64 edge, or the +x end of a diagonal, to the opposite edge. As
		 * {x, z} of that start and {x, z} of one repeat across.
		 */
		static double[] anchor(double[] n, double[] origin)
		{
			double hx = n[0];
			double hz = n[2];
			double h = Math.sqrt(hx * hx + hz * hz);
			hx /= h;
			hz /= h;
			double offset = hx * origin[0] + hz * origin[2];

			// Along the wall, pointing +x (or +z on an x-facing wall), stretched to reach the tile edge
			double ax = -hz;
			double az = hx;
			if (ax < -1e-6 || (Math.abs(ax) < 1e-6 && az < 0))
			{
				ax = -ax;
				az = -az;
			}
			double reach = HALF_TILE / Math.max(Math.abs(ax), Math.abs(az));
			ax *= reach;
			az *= reach;
			return new double[]{hx * offset + ax, hz * offset + az, -2 * ax, -2 * az};
		}

		/** One texture triangle per group, band and repeat, its corners given. */
		int textureTriangle(Object group, int band, int repeat, double[] p, double[] up, double[] next)
		{
			// Groups compare by identity, so each plane keeps triangles of its own
			List<Object> key = java.util.Arrays.asList(group, band, repeat);
			Integer index = triangleKeys.get(key);
			if (index != null)
			{
				return index;
			}
			index = triangles.size();
			triangles.add(new int[]{vertex(p[0], p[1], p[2]), vertex(up[0], up[1], up[2]), vertex(next[0], next[1], next[2])});
			triangleKeys.put(key, index);
			return index;
		}

		ModelDefinition build(int id)
		{
			ModelDefinition m = new ModelDefinition();
			m.id = id;
			m.priority = priority;
			m.vertexCount = vertices.size();
			m.vertexX = new int[m.vertexCount];
			m.vertexY = new int[m.vertexCount];
			m.vertexZ = new int[m.vertexCount];
			for (int v = 0; v < m.vertexCount; v++)
			{
				m.vertexX[v] = vertices.get(v)[0];
				m.vertexY[v] = vertices.get(v)[1];
				m.vertexZ[v] = vertices.get(v)[2];
			}

			m.faceCount = faces.size();
			m.faceIndices1 = new int[m.faceCount];
			m.faceIndices2 = new int[m.faceCount];
			m.faceIndices3 = new int[m.faceCount];
			m.faceColors = new short[m.faceCount];
			m.faceTextures = new short[m.faceCount];
			m.textureCoords = new byte[m.faceCount];
			m.faceRenderTypes = new byte[m.faceCount];
			m.faceTransparencies = new byte[m.faceCount];
			m.faceRenderPriorities = new byte[m.faceCount];
			for (int f = 0; f < m.faceCount; f++)
			{
				m.faceIndices1[f] = faces.get(f)[0];
				m.faceIndices2[f] = faces.get(f)[1];
				m.faceIndices3[f] = faces.get(f)[2];
				m.faceColors[f] = colors.get(f);
				m.faceTextures[f] = textures.get(f);
				m.textureCoords[f] = coords.get(f);
				m.faceRenderTypes[f] = renderTypes.get(f);
				m.faceTransparencies[f] = transparencies.get(f);
				m.faceRenderPriorities[f] = priorities.get(f);
			}

			m.numTextureFaces = triangles.size();
			m.texIndices1 = new short[m.numTextureFaces];
			m.texIndices2 = new short[m.numTextureFaces];
			m.texIndices3 = new short[m.numTextureFaces];
			m.textureRenderTypes = new byte[m.numTextureFaces];
			for (int t = 0; t < m.numTextureFaces; t++)
			{
				m.texIndices1[t] = (short) triangles.get(t)[0];
				m.texIndices2[t] = (short) triangles.get(t)[1];
				m.texIndices3[t] = (short) triangles.get(t)[2];
			}
			return m;
		}
	}
}
