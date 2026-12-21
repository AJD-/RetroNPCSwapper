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

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import com.retronpcswapper.inject.RetroAssetBundle;
import com.retronpcswapper.inject.RetroAssetCodec;
import com.retronpcswapper.inject.RetroMesh;
import java.io.InputStream;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.runelite.api.DecorativeObject;
import net.runelite.api.GameObject;
import net.runelite.api.Scene;
import net.runelite.api.WallObject;
import net.runelite.api.gameval.ObjectID;
import org.junit.Test;

public class RetroWallSwapperTest
{
	private static final Set<RetroWall.Family> ALL = EnumSet.allOf(RetroWall.Family.class);
	private static final Set<RetroWall.Family> NONE = Collections.emptySet();
	private static final Scene SCENE = mock(Scene.class);

	private static int config(int type, int orientation)
	{
		return orientation << 6 | type;
	}

	private static WallObject wallObject(int id, int config)
	{
		WallObject wall = mock(WallObject.class);
		when(wall.getId()).thenReturn(id);
		when(wall.getConfig()).thenReturn(config);
		return wall;
	}

	private static GameObject gameObject(int id, int config)
	{
		GameObject object = mock(GameObject.class);
		when(object.getId()).thenReturn(id);
		when(object.getConfig()).thenReturn(config);
		return object;
	}

	/** A stand-in mesh for every model a wall could ask for. */
	private static Map<Integer, RetroMesh> allMeshes()
	{
		RetroMesh mesh = quad();
		Map<Integer, RetroMesh> meshes = new HashMap<>();
		for (int key : RetroWall.meshKeys())
		{
			meshes.put(key, mesh);
		}
		return meshes;
	}

	/** One face, corners (0,0,10) (10,0,10) (0,-10,10), wound so its normal points one way. */
	private static RetroMesh quad()
	{
		return new RetroMesh(1, 0,
			new float[]{0, 10, 0}, new float[]{0, 0, -10}, new float[]{10, 10, 10},
			new int[]{0}, new int[]{1}, new int[]{2},
			new short[]{100}, null, null, null, null, null, null, null, null, new int[0][]);
	}

	private static final RetroWall CASTLEWALL = RetroWall.forObject(ObjectID.FAI_VARROCK_CASTLEWALL);

	@Test
	public void testStraightPostAndCornerPostAreOnePartEach()
	{
		for (int type : new int[]{0, 1, 3})
		{
			assertEquals(Collections.singletonList(new RetroWallSwapper.Part(type, CASTLEWALL.modelFor(type), 2, false)),
				RetroWallSwapper.parts(type, 2, true, CASTLEWALL));
		}
	}

	/**
	 * The client builds an L corner from the same model twice: at the orientation plus four, which
	 * mirrors it, and unmirrored a quarter turn further round.
	 */
	@Test
	public void testAnLCornerIsTwoPartsTheFirstMirrored()
	{
		int corner = CASTLEWALL.modelFor(2);
		assertEquals(Arrays.asList(new RetroWallSwapper.Part(2, corner, 3, true), new RetroWallSwapper.Part(2, corner, 0, false)),
			RetroWallSwapper.parts(2, 3, true, CASTLEWALL));
	}

	@Test
	public void testADiagonalWallIsAGameObject()
	{
		assertEquals(Collections.singletonList(new RetroWallSwapper.Part(9, CASTLEWALL.modelFor(9), 1, false)),
			RetroWallSwapper.parts(9, 1, false, CASTLEWALL));
		assertTrue(RetroWallSwapper.parts(10, 1, false, CASTLEWALL).isEmpty());
		assertTrue(RetroWallSwapper.parts(9, 1, true, CASTLEWALL).isEmpty());
	}

	/** A buttress is scenery on its tile: one part per model, the tuft at its foot included. */
	@Test
	public void testAButtressIsOnePartPerModel()
	{
		RetroWall buttress = RetroWall.forObject(ObjectID.FAI_VARROCK_BUTRESS);
		assertEquals(Arrays.asList(new RetroWallSwapper.Part(10, 24642, 3, false), new RetroWallSwapper.Part(10, 24643, 3, false)),
			RetroWallSwapper.parts(10, 3, false, buttress));
		assertTrue(RetroWallSwapper.shouldHide(SCENE, gameObject(ObjectID.FAI_VARROCK_BUTRESS, config(10, 3)), ALL, allMeshes()));
		assertFalse(RetroWallSwapper.shouldHide(SCENE, gameObject(ObjectID.FAI_VARROCK_BUTRESS, config(11, 3)), ALL, allMeshes()));
	}

	/** The tuft is grey until the definition recolours it green, so it is bundled as it is. */
	@Test
	public void testTheButtressTuftIsKeptAsItIs()
	{
		assertTrue(RetroWall.isKept(24643));
		assertFalse(RetroWall.isKept(24642));
		assertTrue(RetroWall.modelIds().contains(24643));
	}

	@Test
	public void testAListedWallIsHiddenOnlyWhileActive()
	{
		WallObject wall = wallObject(ObjectID.FAI_VARROCK_CASTLE_INTERIOR, config(0, 1));
		assertTrue(RetroWallSwapper.shouldHide(SCENE, wall, ALL, allMeshes()));
		assertFalse(RetroWallSwapper.shouldHide(SCENE, wall, NONE, allMeshes()));
	}

	/** Without its mesh a wall would vanish with nothing in its place. */
	@Test
	public void testAWallWithoutItsMeshIsNotHidden()
	{
		WallObject wall = wallObject(ObjectID.FAI_VARROCK_CASTLE_INTERIOR, config(0, 1));
		assertFalse(RetroWallSwapper.shouldHide(SCENE, wall, ALL, Collections.emptyMap()));
	}

	/** CASTLE_INTERIOR_TERM has no corner model, so a corner of it is left as it is. */
	@Test
	public void testATypeTheDefinitionLacksIsNotHidden()
	{
		WallObject corner = wallObject(ObjectID.FAI_VARROCK_CASTLE_INTERIOR_TERM, config(2, 0));
		assertFalse(RetroWallSwapper.shouldHide(SCENE, corner, ALL, allMeshes()));
	}

	@Test
	public void testUnlistedObjectsAreLeftAlone()
	{
		assertFalse(RetroWallSwapper.shouldHide(SCENE, wallObject(ObjectID.FAI_VARROCK_FENCE, config(0, 0)), ALL, allMeshes()));
		assertFalse(RetroWallSwapper.shouldHide(SCENE, wallObject(ObjectID.FAI_VARROCK_CASTLE_DOOR, config(0, 0)), ALL, allMeshes()));
		assertFalse(RetroWallSwapper.shouldHide(SCENE, wallObject(ObjectID.FAI_VARROCK_BLACKSMITHS_SMALL_WALL, config(0, 0)), ALL, allMeshes()));
	}

	@Test
	public void testDiagonalWallsAndNothingElseAreHiddenAsGameObjects()
	{
		assertTrue(RetroWallSwapper.shouldHide(SCENE, gameObject(ObjectID.FAI_VARROCK_CASTLE_INTERIOR, config(9, 0)), ALL, allMeshes()));
		assertFalse(RetroWallSwapper.shouldHide(SCENE, gameObject(ObjectID.FAI_VARROCK_CASTLE_INTERIOR, config(10, 0)), ALL, allMeshes()));
		DecorativeObject decoration = mock(DecorativeObject.class);
		when(decoration.getId()).thenReturn(ObjectID.FAI_VARROCK_CASTLE_INTERIOR);
		assertFalse(RetroWallSwapper.shouldHide(SCENE, decoration, ALL, allMeshes()));
	}

	/** Mirroring flips z and swaps two corners, so the face still faces the way it did, reflected. */
	@Test
	public void testMirroringKeepsFacesTheRightWayOut()
	{
		RetroWall plain = RetroWall.forObject(ObjectID.FAI_VARROCK_CASTLE_INTERIOR_TERM);
		RetroMesh mirrored = RetroWallSwapper.place(quad(), plain, 0, true);

		assertArrayEquals(new float[]{-10, -10, -10}, mirrored.getVerticesZ(), 0);
		assertArrayEquals(new int[]{2}, mirrored.getFaceIndices1());
		assertArrayEquals(new int[]{0}, mirrored.getFaceIndices3());
		assertEquals(normalZ(quad()), -normalZ(mirrored), 0);
	}

	/** Scale and offset are applied after the turn, in the placement's own axes, as the client does. */
	@Test
	public void testScaleAndOffsetFollowTheTurn()
	{
		RetroWall raised = RetroWall.forObject(ObjectID.FAI_VARROCK_CASTLE_INTERIOR_RESIZE);
		assertEquals(130, raised.scaleY);
		assertEquals(2, raised.offsetY);

		RetroMesh placed = RetroWallSwapper.place(quad(), raised, 1, false);
		// A quarter turn maps (x, z) to (z, -x)
		assertArrayEquals(new float[]{10, 10, 10}, placed.getVerticesX(), 0);
		assertArrayEquals(new float[]{0, -10, 0}, placed.getVerticesZ(), 0);
		// -10 * 130 / 128 truncates to -10, then the offset of 2
		assertArrayEquals(new float[]{2, 2, -8}, placed.getVerticesY(), 0);
	}

	@Test
	public void testTheOffsetVariantSitsLower()
	{
		assertEquals(-56, RetroWall.forObject(ObjectID.FAI_VARROCK_CASTLE_INTERIOR_OFFSET).offsetY);
	}

	/** The recolours the definitions carry touch the kept plaster and wood, never the repainted stone. */
	@Test
	public void testRecoloursApplyToTheKeptFaces()
	{
		RetroWall black = RetroWall.forObject(ObjectID.FAI_VARROCK_INTERIORWALL_BLACK);
		RetroMesh plaster = new RetroMesh(1, 0,
			new float[]{0, 10, 0}, new float[]{0, 0, -10}, new float[]{10, 10, 10},
			new int[]{0}, new int[]{1}, new int[]{2},
			new short[]{8377}, null, null, null, null, null, null, null, null, new int[0][]);
		assertEquals(0, RetroWallSwapper.place(plaster, black, 0, false).getFaceColors()[0]);
	}

	@Test
	public void testTheShippedBundleCarriesEveryWallMesh() throws Exception
	{
		RetroAssetBundle bundle;
		try (InputStream in = RetroNpcSwapperPlugin.class.getResourceAsStream("retro-assets.dat"))
		{
			bundle = RetroAssetCodec.read(in);
		}

		for (int key : RetroWall.meshKeys())
		{
			int model = RetroWall.modelOfKey(key);
			RetroMesh mesh = bundle.getMesh(RetroAssetBundle.REPAINTED_WALL_KEY_BASE + key);
			assertNotNull("repainted wall mesh " + model, mesh);
			assertTrue("mesh " + model + " carries no texture", RetroWall.isKept(model)
				|| RetroWall.familyOfKey(key) == RetroWall.Family.VARROCK_TENT || hasTexture(mesh, RetroWall.familyOfKey(key).texture()));
		}
	}

	/** Each windowed wall is there, its plain wall with more on it, and the plain wall is one the bundle repaints. */
	@Test
	public void testTheShippedBundleCarriesEveryWindow() throws Exception
	{
		RetroAssetBundle bundle;
		try (InputStream in = RetroNpcSwapperPlugin.class.getResourceAsStream("retro-assets.dat"))
		{
			bundle = RetroAssetCodec.read(in);
		}

		assertEquals(13, RetroWall.windowKeys().size());
		for (Map.Entry<Integer, RetroWall> window : RetroWall.windowKeys().entrySet())
		{
			RetroWall wall = window.getValue();
			int model = window.getKey() - RetroWall.WINDOW_KEY_OFFSET - wall.getFamily().keyOffset();
			RetroMesh windowed = bundle.getMesh(RetroAssetBundle.REPAINTED_WALL_KEY_BASE + window.getKey());
			RetroMesh plain = bundle.getMesh(RetroAssetBundle.REPAINTED_WALL_KEY_BASE + wall.meshKey(wall.plainFor(model)));
			assertNotNull("windowed wall " + model, windowed);
			assertNotNull("plain wall of " + model, plain);
			assertTrue("window " + model + " adds nothing", windowed.getFaceCount() > plain.getFaceCount() + 100);
			assertTrue("window " + model + " carries no texture", hasTexture(windowed, wall.getFamily().texture()));
			assertEquals("window " + model, plain.getTextureTriangleCount(), windowed.getTextureTriangleCount());
		}
	}

	/** Each slitted wall is there: its repaint, with a slit's faces more per face slit. */
	@Test
	public void testTheShippedBundleCarriesEverySlittedWall() throws Exception
	{
		RetroAssetBundle bundle;
		try (InputStream in = RetroNpcSwapperPlugin.class.getResourceAsStream("retro-assets.dat"))
		{
			bundle = RetroAssetCodec.read(in);
		}

		assertEquals(34, RetroWall.slitKeys().size());
		for (int key : RetroWall.slitKeys())
		{
			int faces = key / RetroWall.VARIANT_KEY_STEP;
			int model = key % RetroWall.VARIANT_KEY_STEP;
			RetroMesh slitted = bundle.getMesh(RetroAssetBundle.REPAINTED_WALL_KEY_BASE + key);
			RetroMesh plain = bundle.getMesh(RetroAssetBundle.REPAINTED_WALL_KEY_BASE + model);
			assertNotNull("slitted wall " + key, slitted);
			assertNotNull("plain wall " + model, plain);
			assertEquals("slitted wall " + key, plain.getFaceCount() + 59 * Integer.bitCount(faces), slitted.getFaceCount());
			assertEquals("slitted wall " + key, plain.getTextureTriangleCount(), slitted.getTextureTriangleCount());
		}
	}

	/** The tent in its 2005 colours on the live pieces, and the 2005 pieces under the live ones' keys. */
	@Test
	public void testTheShippedBundleCarriesBothTents() throws Exception
	{
		RetroAssetBundle bundle;
		try (InputStream in = RetroNpcSwapperPlugin.class.getResourceAsStream("retro-assets.dat"))
		{
			bundle = RetroAssetCodec.read(in);
		}

		int pieces = 0;
		for (RetroWall wall : RetroWall.all())
		{
			if (wall.getFamily() != RetroWall.Family.VARROCK_TENT)
			{
				continue;
			}
			pieces++;
			for (int type = 0; type <= RetroWall.LAST_ROOF; type++)
			{
				int model = wall.modelFor(type);
				if (model == -1)
				{
					continue;
				}
				RetroMesh recoloured = bundle.getMesh(RetroAssetBundle.REPAINTED_WALL_KEY_BASE + wall.meshKey(model));
				assertNotNull("tent piece " + model, recoloured);
				for (short color : recoloured.getFaceColors())
				{
					assertEquals("tent piece " + model + " keeps a live colour", color, (short) RetroWall.Family.VARROCK_TENT.repainted(color));
				}
				assertEquals("tent piece " + model, wall.isGone(), wall.retroFor(model) == -1);
				if (!wall.isGone())
				{
					RetroMesh retro = bundle.getMesh(RetroAssetBundle.REPAINTED_WALL_KEY_BASE + wall.windowKey(model));
					assertNotNull("2005 tent piece for " + model, retro);
					for (short color : retro.getFaceColors())
					{
						assertTrue("2005 tent piece for " + model, color == RetroWall.TENT_CANVAS || color == RetroWall.TENT_STRIPE);
					}
				}
			}
		}
		assertEquals(7, pieces);

		RetroWall tentWall = RetroWall.forObject(ObjectID.FAI_VARROCK_TENTWALL);
		RetroMesh wall = bundle.getMesh(RetroAssetBundle.REPAINTED_WALL_KEY_BASE + tentWall.windowKey(24637));
		RetroMesh poled = bundle.getMesh(RetroAssetBundle.REPAINTED_WALL_KEY_BASE + RetroWall.tentPoleKey());
		assertNotNull(poled);
		assertEquals(wall.getFaceCount() + 16, poled.getFaceCount());
	}

	/** Eight poles: two to a side, none at its middle, where the door is on the east. */
	@Test
	public void testTheTentsPolesLeanOnEveryStraightWallButTheMiddleOnes()
	{
		assertTrue(RetroWall.hasTentPole(3200, 3423));
		assertTrue(RetroWall.hasTentPole(3204, 3427));
		assertFalse(RetroWall.hasTentPole(3200, 3424));
		assertFalse(RetroWall.hasTentPole(3203, 3421));
		assertFalse("the door", RetroWall.hasTentPole(3206, 3424));
	}

	@Test
	public void testEveryListedWallDrawsSomething()
	{
		for (RetroWall wall : RetroWall.all())
		{
			boolean any = wall.getCentrepiece().length > 0;
			for (int type : RetroWall.TYPES)
			{
				any |= wall.modelFor(type) != -1;
			}
			for (int type = RetroWall.FIRST_ROOF; type <= RetroWall.LAST_ROOF; type++)
			{
				any |= wall.modelFor(type) != -1;
			}
			assertTrue("wall " + wall.objectId + " lists no model", any);
		}
	}

	private static boolean hasTexture(RetroMesh mesh, int wanted)
	{
		short[] textures = mesh.getFaceTextures();
		if (textures == null)
		{
			return false;
		}
		for (short texture : textures)
		{
			if (texture == wanted)
			{
				return true;
			}
		}
		return false;
	}

	private static float normalZ(RetroMesh mesh)
	{
		List<float[]> v = Arrays.asList(
			new float[]{mesh.getVerticesX()[mesh.getFaceIndices1()[0]], mesh.getVerticesY()[mesh.getFaceIndices1()[0]]},
			new float[]{mesh.getVerticesX()[mesh.getFaceIndices2()[0]], mesh.getVerticesY()[mesh.getFaceIndices2()[0]]},
			new float[]{mesh.getVerticesX()[mesh.getFaceIndices3()[0]], mesh.getVerticesY()[mesh.getFaceIndices3()[0]]});
		return (v.get(1)[0] - v.get(0)[0]) * (v.get(2)[1] - v.get(0)[1]) - (v.get(1)[1] - v.get(0)[1]) * (v.get(2)[0] - v.get(0)[0]);
	}

	/** Each town's walls follow their own toggle. */
	@Test
	public void testEachTownFollowsItsOwnToggle()
	{
		WallObject varrock = wallObject(ObjectID.FAI_VARROCK_CASTLE_INTERIOR, config(0, 1));
		WallObject falador = wallObject(ObjectID.FAI_FALADOR_WALLS, config(0, 1));
		Set<RetroWall.Family> faladorOnly = EnumSet.of(RetroWall.Family.FALADOR);
		assertTrue(RetroWallSwapper.shouldHide(SCENE, falador, faladorOnly, allMeshes()));
		assertFalse(RetroWallSwapper.shouldHide(SCENE, varrock, faladorOnly, allMeshes()));
	}

	/**
	 * Falador's stone is a warm white, not a grey; Varrock's interior plaster, h8 s1 l57, is
	 * close to it, so each town keeps its own rule.
	 */
	@Test
	public void testEachTownKnowsItsOwnStone()
	{
		int faladorWhite = 8 << 10 | 1 << 7 | 86;
		int varrockGrey = 10 << 10 | 30;
		int woodenFrame = 6 << 10 | 3 << 7 | 22;
		int blueGlass = 38 << 10 | 7 << 7 | 88;
		assertTrue(RetroWall.Family.FALADOR.isStone(faladorWhite));
		assertFalse(RetroWall.Family.VARROCK.isStone(faladorWhite));
		assertTrue(RetroWall.Family.VARROCK.isStone(varrockGrey));
		assertFalse(RetroWall.Family.FALADOR.isStone(varrockGrey));
		assertFalse(RetroWall.Family.FALADOR.isStone(woodenFrame));
		assertFalse(RetroWall.Family.FALADOR.isStone(blueGlass));
		assertFalse(RetroWall.Family.VARROCK.isStone(8377));
		// The poor quarter: tinted greys and the room side's plaster too, not its skirting or frames
		assertFalse(RetroWall.Family.VARROCK.isStone(10401));
		assertTrue(RetroWall.Family.VARROCK_POOR.isStone(varrockGrey));
		assertTrue(RetroWall.Family.VARROCK_POOR.isStone(10401));
		assertTrue(RetroWall.Family.VARROCK_POOR.isStone(10407));
		assertTrue(RetroWall.Family.VARROCK_POOR.isStone(8377));
		assertFalse(RetroWall.Family.VARROCK_POOR.isStone(8078));
		assertFalse(RetroWall.Family.VARROCK_POOR.isStone(10638));
		assertFalse(RetroWall.Family.VARROCK_POOR.isStone(woodenFrame));
		// Falador's room plaster and skirting
		assertFalse(RetroWall.Family.FALADOR.isStone(42 << 10 | 115));
		assertFalse(RetroWall.Family.FALADOR.isStone(5 << 10 | 1 << 7 | 61));
		assertTrue(RetroWall.Family.FALADOR.isStone(5 << 10 | 1 << 7 | 66));
	}

	@Test
	public void testEveryModelBelongsToOneTown()
	{
		for (int key : RetroWall.meshKeys())
		{
			assertNotNull("mesh " + key, RetroWall.familyOfKey(key));
		}
	}

	/** A gable end under Falador's slates is a roof piece, placed as a game object of its roof type. */
	@Test
	public void testARoofPieceIsOnePart()
	{
		RetroWall edge = RetroWall.forObject(ObjectID.FAI_FALADOR_ROOF_EDGE);
		assertEquals(Collections.singletonList(new RetroWallSwapper.Part(18, edge.modelFor(18), 2, false)),
			RetroWallSwapper.parts(18, 2, false, edge));
		assertTrue(RetroWallSwapper.shouldHide(SCENE, gameObject(ObjectID.FAI_FALADOR_ROOF_EDGE, config(18, 2)), ALL, allMeshes()));
		assertFalse(RetroWallSwapper.shouldHide(SCENE, gameObject(ObjectID.FAI_FALADOR_ROOF_EDGE, config(12, 2)), ALL, allMeshes()));
	}
	/** A Varrock roof is swapped only where 2005 roofed the tile, in that roof's texture. */
	@Test
	public void testARoofTakesItsTilesMaterial()
	{
		RetroRoofMaterials.set(new RetroRoofMaterials(3200, 3400, 2, 1, new byte[]{16, 0}));
		try
		{
			RetroWall roof = RetroWall.forObject(ObjectID.FAI_VARROCK_ROOFKIT_SLATE);
			Scene scene = mock(Scene.class);
			when(scene.getBaseX()).thenReturn(3190);
			when(scene.getBaseY()).thenReturn(3390);
			GameObject roofed = roofAt(10, 10);
			GameObject bare = roofAt(11, 10);
			// Out in the ring beyond the scene, where local coordinates run negative
			GameObject elsewhere = roofAt(-3, 10);

			assertEquals(16, RetroWallSwapper.material(roof, roofed, scene));
			assertTrue(RetroWallSwapper.shouldHide(scene, roofed, ALL, allMeshes()));
			assertFalse(RetroWallSwapper.shouldHide(scene, bare, ALL, allMeshes()));
			assertFalse(RetroWallSwapper.shouldHide(scene, elsewhere, ALL, allMeshes()));
			assertFalse(RetroWallSwapper.shouldHide(null, roofed, ALL, allMeshes()));
		}
		finally
		{
			RetroRoofMaterials.set(null);
		}
	}

	/** A roof piece in the middle of a scene tile. */
	private static GameObject roofAt(int sceneX, int sceneY)
	{
		GameObject roof = gameObject(ObjectID.FAI_VARROCK_ROOFKIT_SLATE, config(12, 0));
		when(roof.getX()).thenReturn(sceneX * 128 + 64);
		when(roof.getY()).thenReturn(sceneY * 128 + 64);
		return roof;
	}

	@Test
	public void testRetexturingSwapsOneTextureOnly()
	{
		RetroMesh mesh = new RetroMesh(1, 0,
			new float[]{0, 10, 0}, new float[]{0, 0, -10}, new float[]{10, 10, 10},
			new int[]{0, 0}, new int[]{1, 1}, new int[]{2, 2},
			new short[]{100, 100}, null, null, null, new short[]{45, 2}, null, null, null, null, new int[0][]);
		RetroMesh tiled = RetroWallSwapper.retextured(mesh, RetroWall.SHINGLE_TEXTURE, 6);
		assertArrayEquals(new short[]{6, 2}, tiled.getFaceTextures());
		assertArrayEquals(new short[]{45, 2}, mesh.getFaceTextures());
	}
}
