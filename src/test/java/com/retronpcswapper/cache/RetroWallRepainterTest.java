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

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;
import com.retronpcswapper.RetroWall;
import com.retronpcswapper.inject.RetroLighter;
import java.io.File;
import net.runelite.api.ModelData;
import net.runelite.api.gameval.ObjectID;
import net.runelite.cache.IndexType;
import net.runelite.cache.ObjectManager;
import net.runelite.cache.definitions.ModelDefinition;
import net.runelite.cache.definitions.ObjectDefinition;
import net.runelite.cache.definitions.loaders.ModelLoader;
import net.runelite.cache.fs.Archive;
import net.runelite.cache.fs.Store;
import org.junit.Test;

public class RetroWallRepainterTest
{
	private static ModelDefinition live(Store store, int modelId) throws Exception
	{
		Archive archive = store.getIndex(IndexType.MODELS).getArchive(modelId);
		return new ModelLoader().load(modelId, archive.decompress(store.getStorage().loadArchive(archive)));
	}

	/**
	 * A repaint keeps the wall's shape: relief is pulled forward onto the face it stands proud of,
	 * never past it, so the wall never grows past the bounds the roofs and doors meet. A wall with
	 * no back - a facade of blocks over mortar - loses its mortar and shrinks by the relief at most.
	 */
	@Test
	public void testRepaintKeepsEveryWallsBounds() throws Exception
	{
		File liveDir = RetroAssetGenerator.resolveLiveCacheDir();
		assumeTrue("live cache not present", liveDir != null);

		try (Store store = new Store(liveDir))
		{
			store.load();
			for (int key : RetroWall.meshKeys())
			{
				int modelId = RetroWall.modelOfKey(key);
				int[] before = bounds(live(store, modelId));
				int[] after = bounds(RetroWallRepainter.repaint(live(store, modelId), RetroWall.familyOfKey(key)::isStone));
				for (int i = 0; i < before.length; i++)
				{
					// Even entries are minimums, odd ones maximums; inward is positive
					int inward = i % 2 == 0 ? after[i] - before[i] : before[i] - after[i];
					String label = "model " + modelId + " bound " + i + " " + before[i] + " -> " + after[i];
					assertTrue(label, inward >= -1);
					assertTrue(label, inward <= RetroWallRepainter.DEFAULT_RELIEF + 1);
				}
			}
		}
	}

	/**
	 * No kept face lies over brick in the same plane at the same render priority. Priority becomes
	 * depth bias on the stand-in, so a tie left there flickers - as the Rising Sun Inn's skirting did.
	 */
	@Test
	public void testKeptFacesNeverTieWithBrick() throws Exception
	{
		File liveDir = RetroAssetGenerator.resolveLiveCacheDir();
		assumeTrue("live cache not present", liveDir != null);

		try (Store store = new Store(liveDir))
		{
			store.load();
			for (int key : RetroWall.meshKeys())
			{
				int modelId = RetroWall.modelOfKey(key);
				if (RetroWall.isKept(modelId))
				{
					continue;
				}
				ModelDefinition m = RetroWallRepainter.repaint(live(store, modelId), RetroWall.familyOfKey(key)::isStone);
				ModelDefinition lifted = RetroWallRepainter.liftTies(m);
				for (int f = 0; f < lifted.faceCount; f++)
				{
					if (lifted.faceTextures[f] != -1 || lifted.faceColors[f] == RetroWallRepainter.CAP_COLOR)
					{
						continue;
					}
					assertTrue("model " + modelId + " face " + f + " ties with brick",
						RetroWallRepainter.tieArea(lifted, f) < 8);
				}
			}
		}
	}

	/**
	 * Kept faces keep their own textures. The roof edges' slate trim once lost its texture and drew
	 * its placeholder colour, 127, as a white line along every Falador roof.
	 */
	@Test
	public void testKeptFacesKeepTheirTextures() throws Exception
	{
		File liveDir = RetroAssetGenerator.resolveLiveCacheDir();
		assumeTrue("live cache not present", liveDir != null);

		try (Store store = new Store(liveDir))
		{
			store.load();
			for (int key : RetroWall.meshKeys())
			{
				int modelId = RetroWall.modelOfKey(key);
				ModelDefinition before = live(store, modelId);
				if (before.faceTextures == null || RetroWall.isKept(modelId))
				{
					continue;
				}
				ModelDefinition after = RetroWallRepainter.repaint(live(store, modelId), RetroWall.familyOfKey(key)::isStone);
				for (int f = 0; f < before.faceCount; f++)
				{
					int texture = before.faceTextures[f];
					if (texture == -1 || texture == RetroWallRepainter.BRICK_TEXTURE)
					{
						continue;
					}
					boolean kept = false;
					for (int g = 0; g < after.faceCount && !kept; g++)
					{
						kept = after.faceTextures[g] == texture && (after.textureCoords[g] & 0xFF) != 0xFF;
					}
					assertTrue("model " + modelId + " lost texture " + texture, kept);
				}
			}
		}
	}

	/**
	 * A diagonal wall still reaches the tile corners where it meets the next one, at every height.
	 * Flattening once slid its ends along the tile edge, opening a slit at every seam.
	 */
	@Test
	public void testDiagonalWallsStillReachTheirSeams() throws Exception
	{
		File liveDir = RetroAssetGenerator.resolveLiveCacheDir();
		assumeTrue("live cache not present", liveDir != null);

		try (Store store = new Store(liveDir))
		{
			store.load();
			for (RetroWall wall : RetroWall.all())
			{
				int modelId = wall.modelFor(9);
				if (modelId == -1)
				{
					continue;
				}
				ModelDefinition before = live(store, modelId);
				ModelDefinition after = RetroWallRepainter.repaint(live(store, modelId), wall.getFamily()::isStone);
				for (int y = -280; y < 0; y += 8)
				{
					double[] was = reach(before, y);
					double[] is = reach(after, y);
					if (was == null)
					{
						continue;
					}
					String label = "model " + modelId + " at y " + y;
					assertTrue(label + " lost its whole row", is != null);
					// Only along the wall: across it, flattening the relief is the point
					int along = was[1] - was[0] >= was[3] - was[2] ? 0 : 2;
					assertEquals(label + " near end", was[along], is[along], 1.5);
					// The poor quarter's terminating diagonal ends ragged past the seam line: a free end, no neighbour
					if (modelId != 24772)
					{
						assertEquals(label + " far end", was[along + 1], is[along + 1], 1.5);
					}
				}
			}
		}
	}

	/**
	 * How far a model's faces reach along both diagonals at one height, as {min, max} of x + z and
	 * then of x - z, or null where it has none.
	 */
	private static double[] reach(ModelDefinition m, int y)
	{
		double[] r = {Double.MAX_VALUE, -Double.MAX_VALUE, Double.MAX_VALUE, -Double.MAX_VALUE};
		for (int f = 0; f < m.faceCount; f++)
		{
			int[] corners = {m.faceIndices1[f], m.faceIndices2[f], m.faceIndices3[f]};
			for (int i = 0; i < 3; i++)
			{
				int a = corners[i];
				int b = corners[(i + 1) % 3];
				double ya = m.vertexY[a];
				double yb = m.vertexY[b];
				if ((ya - y) * (yb - y) > 0 || ya == yb)
				{
					continue;
				}
				double k = (y - ya) / (yb - ya);
				double x = m.vertexX[a] + k * (m.vertexX[b] - m.vertexX[a]);
				double z = m.vertexZ[a] + k * (m.vertexZ[b] - m.vertexZ[a]);
				r[0] = Math.min(r[0], x + z);
				r[1] = Math.max(r[1], x + z);
				r[2] = Math.min(r[2], x - z);
				r[3] = Math.max(r[3], x - z);
			}
		}
		return r[0] == Double.MAX_VALUE ? null : r;
	}

	/**
	 * The GPU clamps texture coordinates rather than repeating, so every textured face has to sit
	 * inside one repeat of its triangle. And a face can name 254 triangles at most.
	 */
	@Test
	public void testEveryTexturedFaceStaysInsideOneRepeat() throws Exception
	{
		File liveDir = RetroAssetGenerator.resolveLiveCacheDir();
		assumeTrue("live cache not present", liveDir != null);

		try (Store store = new Store(liveDir))
		{
			store.load();
			for (int key : RetroWall.meshKeys())
			{
				int modelId = RetroWall.modelOfKey(key);
				ModelDefinition before = live(store, modelId);
				ModelDefinition m = RetroWallRepainter.repaint(live(store, modelId), RetroWall.familyOfKey(key)::isStone);
				java.util.Set<String> carried = carriedTriangles(before);
				assertTexturePlanesHoldTheirFaces(modelId, m, carried);
				assertTrue("model " + modelId + " has " + m.numTextureFaces + " texture triangles",
					m.numTextureFaces < 0xFF);
				for (int f = 0; f < m.faceCount; f++)
				{
					// Brick the repaint laid only: a kept face keeps its live texture and mapping
					int t = m.textureCoords[f] & 0xFF;
					if (m.faceTextures[f] != RetroWallRepainter.BRICK_TEXTURE || isCarried(m, t, carried))
					{
						continue;
					}
					assertTrue("model " + modelId + " face " + f + " has no texture triangle", t >= 0);
					for (int corner : new int[]{m.faceIndices1[f], m.faceIndices2[f], m.faceIndices3[f]})
					{
						double[] uv = uv(m, t, corner);
						for (double c : uv)
						{
							assertTrue("model " + modelId + " face " + f + " uv " + c, c > -0.01 && c < 1.01);
						}
					}
				}
			}
		}
	}

	/** A roof slope's shingle is mapped as 2005 model 617 mapped its tiles: from the ridge, down the slope. */
	@Test
	public void testARoofIsMappedAs2005MappedIt() throws Exception
	{
		File cache = new File(System.getProperty("user.home"), ".runelite/jagexcache/oldschool/LIVE");
		assumeTrue(cache.isDirectory());
		try (Store store = new Store(cache))
		{
			store.load();
			ModelDefinition roof = RetroWallRepainter.repaint(live(store, 15211), RetroWall.Family.VARROCK_ROOF);
			assertEquals(2, roof.faceCount);
			for (int f = 0; f < roof.faceCount; f++)
			{
				assertEquals(RetroWall.SHINGLE_TEXTURE, roof.faceTextures[f]);
				int coord = roof.textureCoords[f] & 0xFF;
				assertArrayEquals(new int[]{-64, -136, -64}, corner(roof, roof.texIndices1[coord]));
				assertArrayEquals(new int[]{64, -40, -64}, corner(roof, roof.texIndices2[coord]));
				assertArrayEquals(new int[]{-64, -136, 64}, corner(roof, roof.texIndices3[coord]));
			}
		}
	}

	private static int[] corner(ModelDefinition m, int vertex)
	{
		return new int[]{m.vertexX[vertex], m.vertexY[vertex], m.vertexZ[vertex]};
	}

	/** {@link RetroWall} carries what ObjectComposition does not expose; it must match the cache. */
	@Test
	public void testTheWallTableMatchesTheLiveDefinitions() throws Exception
	{
		File liveDir = RetroAssetGenerator.resolveLiveCacheDir();
		assumeTrue("live cache not present", liveDir != null);

		try (Store store = new Store(liveDir))
		{
			store.load();
			ObjectManager objects = new ObjectManager(store);
			objects.load();

			for (RetroWall wall : RetroWall.all())
			{
				ObjectDefinition def = objects.getObject(wall.getObjectId());
				String label = "object " + wall.getObjectId();
				if (def.getObjectTypes() == null)
				{
					// Standing on its tile, every model drawn together
					assertArrayEquals(label + " models", def.getObjectModels(), wall.getCentrepiece());
				}
				else
				{
					for (int type : RetroWall.TYPES)
					{
						assertEquals(label + " type " + type, firstModel(def, type), wall.modelFor(type));
					}
					for (int type = RetroWall.FIRST_ROOF; type <= RetroWall.LAST_ROOF; type++)
					{
						assertEquals(label + " roof " + type, firstModel(def, type), wall.modelFor(type));
					}
				}
				assertEquals(label + " mirror", def.isRotated(), wall.isMirrored());
				assertEquals(label + " contour", def.getContouredGround() == 0, wall.isContoured());
				assertEquals(label + " contour kind", true, def.getContouredGround() <= 0);
				assertEquals(label + " ambient", def.getAmbient(), wall.getAmbient());
				assertEquals(label + " contrast", def.getContrast(), wall.getContrast());
				assertEquals(label + " scale x", def.getModelSizeX(), wall.getScaleX());
				assertEquals(label + " scale y", def.getModelSizeHeight(), wall.getScaleY());
				assertEquals(label + " scale z", def.getModelSizeY(), wall.getScaleZ());
				assertEquals(label + " offset x", (int) (short) def.getOffsetX(), wall.getOffsetX());
				assertEquals(label + " offset y", (int) (short) def.getOffsetHeight(), wall.getOffsetY());
				assertEquals(label + " offset z", (int) (short) def.getOffsetY(), wall.getOffsetZ());
				short[] find = def.getRecolorToFind() == null ? new short[0] : def.getRecolorToFind();
				short[] replace = def.getRecolorToReplace() == null ? new short[0] : def.getRecolorToReplace();
				assertArrayEquals(label + " recolour", find, wall.getRecolorFind());
				assertArrayEquals(label + " recolour to", replace, wall.getRecolorReplace());
			}
		}
	}

	/**
	 * Every textured corner lies on its texture triangle's plane, to within the integer rounding of
	 * the triangle's corners. Off it, the GPU moves the corner onto the plane along the camera ray,
	 * and a face far from its plane streaks as the camera turns.
	 */
	/** Where the live model's texture triangles start - kept faces carry them over unmoved. */
	private static java.util.Set<String> carriedTriangles(ModelDefinition live)
	{
		java.util.Set<String> starts = new java.util.HashSet<>();
		for (int t = 0; t < live.numTextureFaces; t++)
		{
			int p = live.texIndices1[t] & 0xFFFF;
			starts.add(live.vertexX[p] + "," + live.vertexY[p] + "," + live.vertexZ[p]);
		}
		return starts;
	}

	private static boolean isCarried(ModelDefinition m, int triangle, java.util.Set<String> carried)
	{
		int p = m.texIndices1[triangle] & 0xFFFF;
		return carried.contains(m.vertexX[p] + "," + m.vertexY[p] + "," + m.vertexZ[p]);
	}

	private static void assertTexturePlanesHoldTheirFaces(int modelId, ModelDefinition m, java.util.Set<String> carried)
	{
		for (int f = 0; f < m.faceCount; f++)
		{
			// Brick the repaint laid only: a kept face keeps its live texture and mapping
			int t = m.textureCoords[f] & 0xFF;
			if (m.faceTextures[f] != RetroWallRepainter.BRICK_TEXTURE || isCarried(m, t, carried))
			{
				continue;
			}
			int p = m.texIndices1[t] & 0xFFFF;
			int q = m.texIndices2[t] & 0xFFFF;
			int r = m.texIndices3[t] & 0xFFFF;
			double[] u = {m.vertexX[q] - m.vertexX[p], m.vertexY[q] - m.vertexY[p], m.vertexZ[q] - m.vertexZ[p]};
			double[] v = {m.vertexX[r] - m.vertexX[p], m.vertexY[r] - m.vertexY[p], m.vertexZ[r] - m.vertexZ[p]};
			double[] n = {u[1] * v[2] - u[2] * v[1], u[2] * v[0] - u[0] * v[2], u[0] * v[1] - u[1] * v[0]};
			double length = Math.sqrt(dot(n, n));
			for (int corner : new int[]{m.faceIndices1[f], m.faceIndices2[f], m.faceIndices3[f]})
			{
				double[] d = {m.vertexX[corner] - m.vertexX[p], m.vertexY[corner] - m.vertexY[p], m.vertexZ[corner] - m.vertexZ[p]};
				double distance = Math.abs(dot(d, n)) / length;
				assertTrue("model " + modelId + " face " + f + " sits " + distance + " off its texture plane", distance < 1.5);
			}
		}
	}

	private static int firstModel(ObjectDefinition def, int type)
	{
		int[] types = def.getObjectTypes();
		for (int i = 0; types != null && i < types.length; i++)
		{
			if (types[i] == type)
			{
				return def.getObjectModels()[i];
			}
		}
		return -1;
	}

	private static int[] bounds(ModelDefinition m)
	{
		int[] b = {Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MAX_VALUE, Integer.MIN_VALUE};
		for (int f = 0; f < m.faceCount; f++)
		{
			for (int v : new int[]{m.faceIndices1[f], m.faceIndices2[f], m.faceIndices3[f]})
			{
				b[0] = Math.min(b[0], m.vertexX[v]);
				b[1] = Math.max(b[1], m.vertexX[v]);
				b[2] = Math.min(b[2], m.vertexY[v]);
				b[3] = Math.max(b[3], m.vertexY[v]);
				b[4] = Math.min(b[4], m.vertexZ[v]);
				b[5] = Math.max(b[5], m.vertexZ[v]);
			}
		}
		return b;
	}

	/** A corner's coordinates in its texture triangle's basis, as the GPU projects them. */
	private static double[] uv(ModelDefinition m, int triangle, int vertex)
	{
		int p = m.texIndices1[triangle] & 0xFFFF;
		int q = m.texIndices2[triangle] & 0xFFFF;
		int r = m.texIndices3[triangle] & 0xFFFF;
		double[] origin = {m.vertexX[p], m.vertexY[p], m.vertexZ[p]};
		double[] u = {m.vertexX[q] - origin[0], m.vertexY[q] - origin[1], m.vertexZ[q] - origin[2]};
		double[] v = {m.vertexX[r] - origin[0], m.vertexY[r] - origin[1], m.vertexZ[r] - origin[2]};
		double[] d = {m.vertexX[vertex] - origin[0], m.vertexY[vertex] - origin[1], m.vertexZ[vertex] - origin[2]};
		double uu = dot(u, u), uv = dot(u, v), vv = dot(v, v), du = dot(d, u), dv = dot(d, v);
		double det = uu * vv - uv * uv;
		return new double[]{(du * vv - dv * uv) / det, (dv * uu - du * uv) / det};
	}

	private static double dot(double[] a, double[] b)
	{
		return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
	}

	/**
	 * The castle arches' brick is no darker than the castle wall's beside it. Their definitions carry
	 * no contrast, and lit with that their shadowed side came out at half the wall's brightness.
	 */
	@Test
	public void testArchBrickIsLitLikeTheWallBesideIt() throws Exception
	{
		File liveDir = RetroAssetGenerator.resolveLiveCacheDir();
		assumeTrue("live cache not present", liveDir != null);

		try (Store store = new Store(liveDir))
		{
			store.load();
			int beside = darkestBrick(store, row(ObjectID.FAI_VARROCK_CASTLEWALL));
			for (int id : new int[]{ObjectID.FAI_VARROCK_CASTLE_ARCH_L, ObjectID.FAI_VARROCK_CASTLE_ARCH_R, ObjectID.FAI_VARROCK_CASTLE_ARCH_TOP})
			{
				assertEquals("object " + id + " darkest brick", beside, darkestBrick(store, row(id)), 4);
			}
		}
	}

	private static RetroWall row(int objectId)
	{
		return RetroWall.all().stream().filter(w -> w.getObjectId() == objectId).findFirst().get();
	}

	/** The lowest lit lightness on a straight wall's brick, lit as the stand-in is. */
	private static int darkestBrick(Store store, RetroWall wall) throws Exception
	{
		ModelDefinition m = RetroWallRepainter.repaint(live(store, wall.modelFor(0)), wall.getFamily());
		float[] x = new float[m.vertexCount];
		float[] y = new float[m.vertexCount];
		float[] z = new float[m.vertexCount];
		for (int v = 0; v < m.vertexCount; v++)
		{
			x[v] = m.vertexX[v];
			y[v] = m.vertexY[v];
			z[v] = m.vertexZ[v];
		}
		int[] c1 = new int[m.faceCount];
		int[] c2 = new int[m.faceCount];
		int[] c3 = new int[m.faceCount];
		RetroLighter.light(m.vertexCount, x, y, z, m.faceCount, m.faceIndices1, m.faceIndices2, m.faceIndices3,
			m.faceColors, m.faceRenderTypes, m.faceTextures,
			ModelData.DEFAULT_AMBIENT + wall.getAmbient(), ModelData.DEFAULT_CONTRAST + wall.getDrawnContrast(),
			ModelData.DEFAULT_X, ModelData.DEFAULT_Y, ModelData.DEFAULT_Z, c1, c2, c3);
		int darkest = 127;
		for (int f = 0; f < m.faceCount; f++)
		{
			if (m.faceTextures[f] == -1 || c3[f] == RetroLighter.HIDDEN)
			{
				continue;
			}
			darkest = Math.min(darkest, c1[f] & 127);
			if (c3[f] != RetroLighter.FLAT_SHADED)
			{
				darkest = Math.min(darkest, Math.min(c2[f] & 127, c3[f] & 127));
			}
		}
		return darkest;
	}

	/**
	 * A hung window stands off both faces of its wall: none of it inside the stone, where it would
	 * not show, and some of it on each side.
	 */
	@Test
	public void testWindowsHangOnBothFacesOfTheirWalls() throws Exception
	{
		File liveDir = RetroAssetGenerator.resolveLiveCacheDir();
		File retroDir = new File("retrocache/2005cache");
		assumeTrue("live cache not present", liveDir != null);
		assumeTrue("2005 cache not present", retroDir.exists());

		RetroCacheReader retro = new RetroCacheReader(retroDir);
		assertTrue(retro.init());
		try (Store store = new Store(liveDir))
		{
			store.load();
			java.util.Map<Integer, RetroLocDefinition> locs = RetroLocDecoder.decodeDefinitions(retro);
			for (java.util.Map.Entry<Integer, RetroWall> window : RetroWall.windowKeys().entrySet())
			{
				RetroWall wall = window.getValue();
				int modelId = window.getKey() - RetroWall.WINDOW_KEY_OFFSET - wall.getFamily().keyOffset();
				ModelDefinition plain = RetroWallRepainter.repaint(live(store, wall.plainFor(modelId)), wall.getFamily());
				ModelDefinition hung = RetroAssetGenerator.windowed(store, retro, locs, window.getKey(), modelId);
				assertNotNull("window " + modelId, hung);

				// The wall is thin along the way it faces
				double[][] ways = {{1, 0}, {0, 1}, {0.7071, 0.7071}, {0.7071, -0.7071}};
				double[] thin = null;
				double from = 0;
				double to = 0;
				for (double[] way : ways)
				{
					double min = Double.MAX_VALUE;
					double max = -Double.MAX_VALUE;
					// By its faces: the texture triangles' corners are vertices too, out at the tile's edges
					for (int f = 0; f < plain.faceCount; f++)
					{
						for (int v : new int[]{plain.faceIndices1[f], plain.faceIndices2[f], plain.faceIndices3[f]})
						{
							double at = plain.vertexX[v] * way[0] + plain.vertexZ[v] * way[1];
							min = Math.min(min, at);
							max = Math.max(max, at);
						}
					}
					if (thin == null || max - min < to - from)
					{
						thin = way;
						from = min;
						to = max;
					}
				}

				int near = 0;
				int far = 0;
				for (int v = plain.vertexCount; v < hung.vertexCount; v++)
				{
					double at = hung.vertexX[v] * thin[0] + hung.vertexZ[v] * thin[1];
					// Skirting and trim stand a few units proud of the face the window hangs on
					assertTrue("window " + modelId + " vertex at " + at + " inside wall " + from + ".." + to,
						at <= from + 4 || at >= to - 4);
					near += at < (from + to) / 2 ? 1 : 0;
					far += at > (from + to) / 2 ? 1 : 0;
				}
				assertTrue("window " + modelId + " hangs on one face only", near > 0 && far > 0);
				assertEquals(plain.numTextureFaces, hung.numTextureFaces);
				for (int f = plain.faceCount; f < hung.faceCount; f++)
				{
					assertEquals(-1, hung.faceTextures[f]);
				}
			}
		}
		finally
		{
			retro.close();
		}
	}

	/**
	 * An arrow slit stands off the face its key names and no other: the front is the face a straight
	 * wall turns east and a diagonal one south-east, which is how {@code RetroArrowSlits} tells them.
	 */
	@Test
	public void testSlitsHangOnTheFacesTheirKeysName() throws Exception
	{
		File liveDir = RetroAssetGenerator.resolveLiveCacheDir();
		File retroDir = new File("retrocache/2005cache");
		assumeTrue("live cache not present", liveDir != null);
		assumeTrue("2005 cache not present", retroDir.exists());

		RetroCacheReader retro = new RetroCacheReader(retroDir);
		assertTrue(retro.init());
		try (Store store = new Store(liveDir))
		{
			store.load();
			java.util.Map<Integer, RetroLocDefinition> locs = RetroLocDecoder.decodeDefinitions(retro);
			for (int key : RetroWall.slitKeys())
			{
				int faces = key / RetroWall.VARIANT_KEY_STEP;
				int modelId = key % RetroWall.VARIANT_KEY_STEP;
				ModelDefinition plain = RetroWallRepainter.repaint(live(store, modelId), RetroWall.Family.VARROCK);
				ModelDefinition hung = RetroAssetGenerator.slitted(store, retro, locs, key, modelId);
				assertNotNull("slit " + key, hung);

				// East or south-east, whichever the wall is thin along
				double[][] ways = {{1, 0}, {0.7071, -0.7071}};
				double[] thin = null;
				double from = 0;
				double to = 0;
				for (double[] way : ways)
				{
					double min = Double.MAX_VALUE;
					double max = -Double.MAX_VALUE;
					for (int f = 0; f < plain.faceCount; f++)
					{
						for (int v : new int[]{plain.faceIndices1[f], plain.faceIndices2[f], plain.faceIndices3[f]})
						{
							double at = plain.vertexX[v] * way[0] + plain.vertexZ[v] * way[1];
							min = Math.min(min, at);
							max = Math.max(max, at);
						}
					}
					if (thin == null || max - min < to - from)
					{
						thin = way;
						from = min;
						to = max;
					}
				}

				int front = 0;
				int back = 0;
				for (int v = plain.vertexCount; v < hung.vertexCount; v++)
				{
					double at = hung.vertexX[v] * thin[0] + hung.vertexZ[v] * thin[1];
					assertTrue("slit " + key + " vertex at " + at + " inside wall " + from + ".." + to,
						at <= from + 4 || at >= to - 4);
					// A slit is a dozen units deep: some of it stands well clear of the face it hangs on
					front += at > to + 2 ? 1 : 0;
					back += at < from - 2 ? 1 : 0;
				}
				assertEquals("slit " + key + " front", (faces & RetroWall.SLIT_FRONT) != 0, front > 0);
				assertEquals("slit " + key + " back", (faces & RetroWall.SLIT_BACK) != 0, back > 0);
				assertEquals(plain.numTextureFaces, hung.numTextureFaces);
			}
		}
		finally
		{
			retro.close();
		}
	}

	/** The baked map is the 2005 map's: every slit in Varrock, by the placement kinds the 2005 client knew. */
	@Test
	public void testTheShippedSlitMapIsThe2005Maps() throws Exception
	{
		File retroDir = new File("retrocache/2005cache");
		assumeTrue("2005 cache not present", retroDir.exists());

		RetroCacheReader retro = new RetroCacheReader(retroDir);
		assertTrue(retro.init());
		try
		{
			java.io.ByteArrayOutputStream built = new java.io.ByteArrayOutputStream();
			RetroSlitMapGenerator.build(retro).write(built);
			assertArrayEquals(java.nio.file.Files.readAllBytes(RetroSlitMapGenerator.OUTPUT_PATH), built.toByteArray());
		}
		finally
		{
			retro.close();
		}
		assertEquals(com.retronpcswapper.RetroArrowSlits.edge(1), RetroSlitMapGenerator.bits(5, 1));
		assertEquals(com.retronpcswapper.RetroArrowSlits.diagonal(3), RetroSlitMapGenerator.bits(7, 1));
		assertEquals(com.retronpcswapper.RetroArrowSlits.diagonal(0) | com.retronpcswapper.RetroArrowSlits.diagonal(2),
			RetroSlitMapGenerator.bits(8, 2));
		assertEquals(0, RetroSlitMapGenerator.bits(0, 1));
	}
}
