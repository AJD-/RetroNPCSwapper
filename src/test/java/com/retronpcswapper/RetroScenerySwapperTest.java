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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import com.google.inject.Guice;
import java.io.InputStream;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.runelite.api.Animation;
import net.runelite.api.Client;
import net.runelite.api.Constants;
import net.runelite.api.DecorativeObject;
import com.retronpcswapper.inject.RetroAssetBundle;
import com.retronpcswapper.inject.RetroAssetCodec;
import com.retronpcswapper.inject.RetroClip;
import com.retronpcswapper.inject.RetroLighter;
import com.retronpcswapper.inject.RetroMesh;
import com.retronpcswapper.inject.RetroMeshMerger;
import com.retronpcswapper.inject.RetroModel;
import com.retronpcswapper.inject.RetroRig;
import com.retronpcswapper.inject.RetroSkinner;
import net.runelite.api.GameObject;
import net.runelite.api.Model;
import net.runelite.api.ModelData;
import net.runelite.api.RuneLiteObjectController;
import net.runelite.api.WorldView;
import net.runelite.api.gameval.ObjectID;
import net.runelite.api.GameState;
import net.runelite.api.Point;
import net.runelite.api.Scene;
import net.runelite.api.Tile;
import net.runelite.api.hooks.DrawCallbacks;
import org.junit.Test;

public class RetroScenerySwapperTest
{
	private static final Set<RetroScenery> ALL = EnumSet.allOf(RetroScenery.class);
	private static final Set<RetroScenery> NONE = Collections.emptySet();

	/** Config bits as the client packs them: placement type in the low five, orientation at six. */
	private static int config(int type, int orientation)
	{
		return orientation << 6 | type;
	}

	private static DecorativeObject decoration(int id, int config)
	{
		DecorativeObject decoration = mock(DecorativeObject.class);
		when(decoration.getId()).thenReturn(id);
		when(decoration.getConfig()).thenReturn(config);
		return decoration;
	}

	@Test
	public void testTheWallChartIsHiddenWhileActive()
	{
		assertTrue(RetroScenerySwapper.shouldHide(decoration(ObjectID.WITCHESWALLCHART, config(4, 1)), ALL));
		assertTrue(RetroScenerySwapper.shouldHide(decoration(ObjectID.WITCHESWALLCHART, config(5, 3)), ALL));
	}

	@Test
	public void testNothingIsHiddenWhileInactive()
	{
		assertFalse(RetroScenerySwapper.shouldHide(decoration(ObjectID.WITCHESWALLCHART, config(4, 0)), NONE));
	}

	@Test
	public void testOtherDecorationsAreLeftAlone()
	{
		assertFalse(RetroScenerySwapper.shouldHide(decoration(ObjectID.WITCHESWALLCHART + 1, config(4, 0)), ALL));
	}

	/** Every wall decoration placement is handled now, the diagonal ones included. */
	@Test
	public void testDiagonalPlacementsAreHidden()
	{
		assertTrue(RetroScenerySwapper.shouldHide(decoration(ObjectID.WITCHESWALLCHART, config(6, 0)), ALL));
		assertTrue(RetroScenerySwapper.shouldHide(decoration(ObjectID.WITCHESWALLCHART, config(7, 2)), ALL));
		assertTrue(RetroScenerySwapper.shouldHide(decoration(ObjectID.WITCHESWALLCHART, config(8, 0)), ALL));
	}

	/**
	 * Anything that is not a wall decoration placement gets no stand-in, so it must not be hidden
	 * either - or it would simply vanish.
	 */
	@Test
	public void testNonWallDecorationPlacementsAreLeftAlone()
	{
		assertFalse(RetroScenerySwapper.shouldHide(decoration(ObjectID.WITCHESWALLCHART, config(3, 0)), ALL));
		assertFalse(RetroScenerySwapper.shouldHide(decoration(ObjectID.WITCHESWALLCHART, config(10, 0)), ALL));
	}

	/**
	 * The Wizards' Guild charts are type 7 - on a diagonal wall, with no offset - which the client
	 * draws on the far face, half a turn round from the orientation it was given.
	 */
	@Test
	public void testDiagonalQuarterTurns()
	{
		assertEquals(1, RetroDecorController.quarterTurns(4, 1, false));
		assertEquals(3, RetroDecorController.quarterTurns(6, 3, false));
		assertEquals(0, RetroDecorController.quarterTurns(7, 2, false));
		assertEquals(3, RetroDecorController.quarterTurns(7, 1, false));

		// Drawn on both faces: once as given, once half a turn round
		assertEquals(1, RetroDecorController.quarterTurns(8, 1, false));
		assertEquals(3, RetroDecorController.quarterTurns(8, 1, true));
		assertTrue(RetroDecorController.isDrawnTwice(8));
		assertFalse(RetroDecorController.isDrawnTwice(7));
	}

	/**
	 * Quarter turns must match the renderer's own rotation,
	 * {@code x' = z sin + x cos, z' = z cos - x sin}, or a diagonal shift lands off the wall and a
	 * turned model faces the wrong way.
	 */
	@Test
	public void testTurnMatchesTheRenderer()
	{
		float[] x0 = {45, 30};
		float[] z0 = {-45, -70};
		for (int quarters = 0; quarters < 4; quarters++)
		{
			double angle = quarters * Math.PI / 2;
			long sin = Math.round(Math.sin(angle));
			long cos = Math.round(Math.cos(angle));
			float[] x = x0.clone();
			float[] z = z0.clone();
			ObjectPlacement.turn(x, z, 2, quarters);
			for (int v = 0; v < 2; v++)
			{
				assertEquals(z0[v] * sin + x0[v] * cos, x[v], 0);
				assertEquals(z0[v] * cos - x0[v] * sin, z[v], 0);
			}
		}
	}

	/**
	 * The callback is asked about temporary entities too, the stand-ins among them. A stand-in has
	 * no id of its own to tell it apart, so the type check is the only thing keeping it visible.
	 */
	@Test
	public void testNonDecorationsAreNeverHidden()
	{
		GameObject gameObject = mock(GameObject.class);
		when(gameObject.getId()).thenReturn(ObjectID.WITCHESWALLCHART);

		assertFalse(RetroScenerySwapper.shouldHide(gameObject, ALL));
	}

	private static GameObject gameObject(int id, int config)
	{
		GameObject gameObject = mock(GameObject.class);
		when(gameObject.getId()).thenReturn(id);
		when(gameObject.getConfig()).thenReturn(config);
		return gameObject;
	}

	@Test
	public void testTheWellIsHiddenWhileActive()
	{
		Set<RetroScenery> wells = EnumSet.of(RetroScenery.WELL);
		assertTrue(RetroScenerySwapper.shouldHide(gameObject(ObjectID.WELL, config(10, 0)), wells));
		assertTrue(RetroScenerySwapper.shouldHide(gameObject(ObjectID.WELL, config(10, 3)), wells));
		assertTrue(RetroScenerySwapper.shouldHide(gameObject(ObjectID.WELL, config(11, 1)), wells));
	}

	/** Varrock's wells are their own object since the 2007 rework, and take the 2005 well too. */
	@Test
	public void testTheVarrockWellIsHiddenWhileActive()
	{
		Set<RetroScenery> wells = EnumSet.of(RetroScenery.WELL);
		assertTrue(RetroScenerySwapper.shouldHide(gameObject(ObjectID.FAI_VARROCK_WELL, config(10, 0)), wells));
	}

	/** Each toggle hides only its own scenery. */
	@Test
	public void testTheWellIsLeftAloneWhileOnlyTheChartsAreActive()
	{
		Set<RetroScenery> charts = EnumSet.of(RetroScenery.MYSTICAL_WALL_CHART);
		assertFalse(RetroScenerySwapper.shouldHide(gameObject(ObjectID.WELL, config(10, 0)), charts));
		assertTrue(RetroScenerySwapper.shouldHide(decoration(ObjectID.WITCHESWALLCHART, config(4, 0)), charts));
	}

	/**
	 * A stand-in is a temporary game object of its own, asked about like any other. Whatever id it
	 * reports, it carries no centrepiece placement, and that is what keeps it from hiding itself.
	 */
	@Test
	public void testAStandInIsNeverHidden()
	{
		assertFalse(RetroScenerySwapper.shouldHide(gameObject(ObjectID.WELL, 0), ALL));
	}

	/** Placed as anything but a centrepiece, the well gets no stand-in, so it must stay drawn. */
	@Test
	public void testNonCentrepieceGameObjectsAreLeftAlone()
	{
		assertFalse(RetroScenerySwapper.shouldHide(gameObject(ObjectID.WELL, config(22, 0)), ALL));
		assertFalse(RetroScenerySwapper.shouldHide(gameObject(ObjectID.WELL, config(12, 0)), ALL));
		assertFalse(RetroScenerySwapper.shouldHide(decoration(ObjectID.WELL, config(4, 0)), ALL));
	}

	/**
	 * The Draynor Manor wardrobes, Fenkenstrain's broom cupboard - the same meshes in 2005 - and
	 * their untinted copies all take a stand-in.
	 */
	@Test
	public void testTheWardrobesAreHiddenWhileActive()
	{
		for (int id : new int[]{ObjectID.SPOOKYWARDROBE, ObjectID.SPOOKYWARDROBE_OPEN,
			ObjectID.SPOOKYWARDROBE_OPEN_SKELETON, ObjectID.DRAGONSLAYER_SPOOKYWARDROBE,
			ObjectID.DRAGONSLAYER_SPOOKYWARDROBE_OPEN, ObjectID.FENK_BROOMCUPBOARD,
			ObjectID.FENK_BROOMCUPBOARD_OPEN, ObjectID.DEAL_BROOMCUPBOARD, ObjectID.DEAL_BROOMCUPBOARD_OPEN})
		{
			assertTrue("object " + id, RetroScenerySwapper.shouldHide(gameObject(id, config(10, 0)), ALL));
		}
	}

	/** The recolored wardrobes on the same live meshes are left alone, like the later wells. */
	@Test
	public void testRecoloredWardrobesAreLeftAlone()
	{
		for (int id : new int[]{ObjectID.DRAYNOR_WARDROBE, ObjectID.DRAYNOR_WARDROBE_OPEN,
			ObjectID.DRAYNOR_WARDROBE_OPEN_SKELETON, ObjectID.SITHIKS_WARDROBE,
			ObjectID.GRIM_WITCH_HOUSE_SPOOKYWARDROBE, ObjectID.KR_CAM_SPOOKYWARDROBE,
			ObjectID.MISTMYST_BOSS_WARDROBE})
		{
			assertFalse("object " + id, RetroScenerySwapper.shouldHide(gameObject(id, config(10, 0)), ALL));
		}
	}

	@Test
	public void testTheTreesAreHiddenWhileActive()
	{
		for (int id : new int[]{ObjectID.OAKTREE, ObjectID.NEWBIEOAKTREE, ObjectID.TUT2_OAK,
			ObjectID.TUT2_OAK_NOOP, ObjectID.TREE_OAK_DEFAULT01, ObjectID.OAKTREE_NOOP, ObjectID.GIM_OAKTREE,
			ObjectID.MAGICTREE, ObjectID.CRAB_MAGICTREE, ObjectID.CRAB_MAGICTREE_NOOP})
		{
			assertTrue("object " + id, RetroScenerySwapper.shouldHide(gameObject(id, config(10, 0)), ALL));
		}
	}

	/**
	 * The rescaled and snowy oaks are left alone, and so is the farming patch's magic tree, whose
	 * live mesh only one growth stage shares. Stumps keep their live model.
	 */
	@Test
	public void testOtherTreesAreLeftAlone()
	{
		for (int id : new int[]{ObjectID.AVIUM_OAK_1, ObjectID.XMAS24_OAKTREE01_SNOW01, ObjectID.MAGIC_TREE_9,
			ObjectID.OAKTREE_STUMP, ObjectID.MAGIC_TREE_STUMP})
		{
			assertFalse("object " + id, RetroScenerySwapper.shouldHide(gameObject(id, config(10, 0)), ALL));
		}
	}

	@Test
	public void testThePicnicBenchesAreHiddenWhileActive()
	{
		assertTrue(RetroScenerySwapper.shouldHide(gameObject(ObjectID.PICNICBENCH, config(10, 0)), ALL));
		assertTrue(RetroScenerySwapper.shouldHide(gameObject(ObjectID.SARIM_PICNICBENCH, config(10, 0)), ALL));
	}

	/** The recolored benches on the same live mesh are left alone, like the later wells. */
	@Test
	public void testRecoloredPicnicBenchesAreLeftAlone()
	{
		for (int id : new int[]{ObjectID.GARDEN_PICNICBENCH, ObjectID.PIRATETREASURE_PICNICBENCH,
			ObjectID.FAI_FALADOR_PICNICBENCH, ObjectID.CLANWARS_TOURNAMENT_TABLE_SUPPLIES})
		{
			assertFalse("object " + id, RetroScenerySwapper.shouldHide(gameObject(id, config(10, 0)), ALL));
		}
	}

	@Test
	public void testTheDairyCowsAreHiddenWhileActive()
	{
		Set<RetroScenery> cows = EnumSet.of(RetroScenery.DAIRY_COW);
		assertTrue(RetroScenerySwapper.shouldHide(gameObject(ObjectID.FAT_COW, config(10, 0)), cows));
		assertTrue(RetroScenerySwapper.shouldHide(gameObject(ObjectID.FAT_COW, config(10, 3)), cows));
		assertTrue(RetroScenerySwapper.shouldHide(gameObject(ObjectID.FAT_COW_FAWEST, config(10, 1)), cows));
	}

	/** Zanaris's cow is a toggle of its own scenery, so it goes with the dairy cows only when asked. */
	@Test
	public void testTheFairyDairyCowIsHiddenWhileActive()
	{
		assertTrue(RetroScenerySwapper.shouldHide(gameObject(ObjectID.FAIRY_FAT_COW, config(10, 0)),
			EnumSet.of(RetroScenery.FAIRY_DAIRY_COW)));
		assertFalse(RetroScenerySwapper.shouldHide(gameObject(ObjectID.FAIRY_FAT_COW, config(10, 0)),
			EnumSet.of(RetroScenery.DAIRY_COW)));
	}

	/**
	 * A clip moves a mesh in its own space, so an animated stand-in is posed and then turned to its
	 * placement. Turned first, the chewing head would swing about the wrong axes.
	 */
	@Test
	public void testAnAnimatedStandInIsPosedThenTurned() throws Exception
	{
		RetroAssetBundle bundle = shippedBundle();
		RetroMesh cow = dairyCow(bundle);
		RetroClip clip = bundle.getClip(RetroScenery.DAIRY_COW.animationId);
		RetroRig rig = bundle.getRig(clip.getRigId());
		RetroScenerySwapper.Posable posable = new RetroScenerySwapper.Posable(cow, rig, clip);

		int quarterTurns = 1;
		int frame = clip.getFrameCount() / 2;
		RetroModel posed = RetroScenerySwapper.light(RetroScenerySwapper.rotate(cow, quarterTurns), RetroScenery.DAIRY_COW);
		new RetroScenerySwapper().pose(posable, frame, quarterTurns, posed);

		int n = cow.getVerticesCount();
		float[] x = new float[n];
		float[] y = new float[n];
		float[] z = new float[n];
		assertTrue(new RetroSkinner().pose(cow, rig, clip, frame, x, y, z));
		ObjectPlacement.turn(x, z, n, quarterTurns);

		RetroMesh turned = RetroScenerySwapper.rotate(cow, quarterTurns);
		float[] wrongX = new float[n];
		float[] wrongY = new float[n];
		float[] wrongZ = new float[n];
		new RetroSkinner().pose(turned, rig, clip, frame, wrongX, wrongY, wrongZ);

		float fromRest = 0;
		float fromWrong = 0;
		for (int v = 0; v < n; v++)
		{
			assertEquals("x of vertex " + v, x[v], posed.getVerticesX()[v], 0.001f);
			assertEquals("y of vertex " + v, y[v], posed.getVerticesY()[v], 0.001f);
			assertEquals("z of vertex " + v, z[v], posed.getVerticesZ()[v], 0.001f);
			fromRest = Math.max(fromRest, Math.abs(posed.getVerticesY()[v] - turned.getVerticesY()[v]));
			fromWrong = Math.max(fromWrong, Math.abs(posed.getVerticesX()[v] - wrongX[v])
				+ Math.abs(posed.getVerticesZ()[v] - wrongZ[v]));
		}
		assertTrue("frame " + frame + " moves nothing", fromRest > 1);
		assertTrue("turning before posing made no difference", fromWrong > 1);
	}

	/**
	 * Each dairy cow carries a model of its own, so that drawing it finds its own frame, and the
	 * swapper forgets it once the cow is gone.
	 */
	@Test
	public void testEachDairyCowHasItsOwnCarrier() throws Exception
	{
		Client client = mock(Client.class);
		ModelData data = mock(ModelData.class);
		when(data.light()).thenAnswer(invocation -> mock(Model.class));
		when(client.loadModelData(RetroScenery.DAIRY_COW.meshId)).thenReturn(data);
		Animation chewing = mock(Animation.class);
		when(chewing.getNumFrames()).thenReturn(61);
		when(chewing.getFrameStep()).thenReturn(61);
		when(client.loadAnimation(RetroScenery.DAIRY_COW.animationId)).thenReturn(chewing);

		RetroScenerySwapper swapper = Guice.createInjector(binder -> binder.bind(Client.class).toInstance(client))
			.getInstance(RetroScenerySwapper.class);
		swapper.setBundle(shippedBundle());
		swapper.refresh(EnumSet.of(RetroScenery.DAIRY_COW));

		WorldView worldView = mock(WorldView.class);
		GameObject first = gameObject(ObjectID.FAT_COW, config(10, 0));
		GameObject second = gameObject(ObjectID.FAT_COW, config(10, 0));
		when(first.getWorldView()).thenReturn(worldView);
		when(second.getWorldView()).thenReturn(worldView);
		swapper.onSpawned(first);
		swapper.onSpawned(second);

		List<RuneLiteObjectController> firstStandIns = swapper.getStandIns(first);
		List<RuneLiteObjectController> secondStandIns = swapper.getStandIns(second);
		assertEquals(1, firstStandIns.size());
		assertEquals(1, secondStandIns.size());
		Model firstCarrier = firstStandIns.get(0).getModel();
		Model secondCarrier = secondStandIns.get(0).getModel();
		assertNotSame(firstCarrier, secondCarrier);

		// Both draw the 2005 cow, posed into the one model their quarter turn shares
		Model drawn = swapper.substitute(firstCarrier);
		assertNotNull(drawn);
		assertSame(drawn, swapper.substitute(secondCarrier));

		swapper.onDespawned(first);
		assertNull(swapper.substitute(firstCarrier));
		assertNotNull(swapper.substitute(secondCarrier));
	}

	/** Mid-frame, with Animation Smoothing on, a cow is drawn between its frames, not on the earlier one. */
	@Test
	public void testAnAnimatedStandInBlendsMidFrame() throws Exception
	{
		RetroAssetBundle bundle = shippedBundle();
		int frames = bundle.getClip(RetroScenery.DAIRY_COW.animationId).getFrameCount();
		int[] lengths = new int[frames];
		Arrays.fill(lengths, 4);

		Client client = mock(Client.class);
		when(client.getAnimationInterpolationFilter()).thenReturn(id -> true);
		ModelData data = mock(ModelData.class);
		when(data.light()).thenAnswer(invocation -> mock(Model.class));
		when(client.loadModelData(RetroScenery.DAIRY_COW.meshId)).thenReturn(data);
		Animation chewing = mock(Animation.class);
		when(chewing.getNumFrames()).thenReturn(frames);
		when(chewing.getFrameStep()).thenReturn(-1);
		when(chewing.getFrameLengths()).thenReturn(lengths);
		when(client.loadAnimation(RetroScenery.DAIRY_COW.animationId)).thenReturn(chewing);

		RetroAnimationSmoothing smoothing = new RetroAnimationSmoothing(client);
		RetroScenerySwapper swapper = Guice.createInjector(binder ->
		{
			binder.bind(Client.class).toInstance(client);
			binder.bind(RetroAnimationSmoothing.class).toInstance(smoothing);
		}).getInstance(RetroScenerySwapper.class);
		swapper.setBundle(bundle);
		swapper.refresh(EnumSet.of(RetroScenery.DAIRY_COW));

		GameObject cow = gameObject(ObjectID.FAT_COW, config(10, 0));
		when(cow.getWorldView()).thenReturn(mock(WorldView.class));
		swapper.onSpawned(cow);
		RuneLiteObjectController standIn = swapper.getStandIns(cow).get(0);

		// Frame 0, two cycles in
		standIn.tick(3);
		smoothing.setEnabled(false);
		RetroModel model = (RetroModel) swapper.substitute(standIn.getModel());
		float[] plain = model.getVerticesY().clone();
		smoothing.setEnabled(true);
		model = (RetroModel) swapper.substitute(standIn.getModel());

		assertFalse(Arrays.equals(plain, model.getVerticesY()));
	}

	@Test
	public void testTheStoneCircleIsHiddenWhileActive()
	{
		for (int id : new int[]{ObjectID.QIP_DS_STONE_WALL_SMALL, ObjectID.QIP_DS_STONE_WALL_LARGE,
			ObjectID.QIP_DS_STONE_TABLE, ObjectID.QIP_DS_STONE_TABLE_INTACT, ObjectID.QIP_DS_STONE_TABLE_EXPLOSION,
			ObjectID.QIP_DS_STONE_TABLE_SUMMONING, ObjectID.QIP_DS_STONE_TABLE_DESTROYED,
			ObjectID.QIP_DS_STONE_WALL_LARGE_TOP, ObjectID.QIP_DS_STONE_WALL_TOP_DOME,
			ObjectID.QIP_DS_STONE_WALL_LARGE_TOP_DOME2, ObjectID.QIP_DS_STONE_WALL_SMALL_TOP,
			ObjectID.QIP_DS_STONE_WALL_SMALL_TOP_DOME})
		{
			assertTrue("object " + id, RetroScenerySwapper.shouldHide(gameObject(id, config(10, 0)), ALL));
		}
	}

	@Test
	public void testVarrocksWallDecorationsAreHiddenWhileActive()
	{
		assertTrue(RetroScenerySwapper.shouldHide(decoration(ObjectID.FAI_VARROCK_WALLSHIELD, config(4, 0)), ALL));
		assertTrue(RetroScenerySwapper.shouldHide(decoration(ObjectID.FAI_VARROCK_WALLSHIELD, config(5, 2)), ALL));
		assertTrue(RetroScenerySwapper.shouldHide(decoration(ObjectID.FAI_VARROCK_PALACE_WALLHANGING, config(5, 0)), ALL));
		assertTrue(RetroScenerySwapper.shouldHide(gameObject(ObjectID.VARROCK_CASTLE_BANNER, config(10, 1)), ALL));
		assertFalse(RetroScenerySwapper.shouldHide(decoration(ObjectID.FAI_VARROCK_WALLSHIELD, config(4, 0)),
			EnumSet.of(RetroScenery.WELL)));
	}

	/** The 2005 shield and standard objects, still placed live, are already the old look. */
	@Test
	public void testVarrocks2005DecorationsAreLeftAlone()
	{
		assertNull(RetroScenery.forObject(ObjectID.WALLSHIELD_VARROCK));
		assertNull(RetroScenery.forObject(ObjectID.STANDARD1_VARROCK));
		assertNull(RetroWall.forObject(ObjectID.FAI_VARROCK_WALLSHIELD));
		assertNull(RetroWall.forObject(ObjectID.FAI_VARROCK_PALACE_WALLHANGING));
		assertNull(RetroWall.forObject(ObjectID.VARROCK_CASTLE_BANNER));
	}

	@Test
	public void testAPairedStandardIsABannerAndALoneOneAShield()
	{
		assertEquals(RetroScenery.VARROCK_HANGING_BANNER, RetroScenery.wallHanging(true, false));
		assertEquals(RetroScenery.VARROCK_HANGING_BANNER_END, RetroScenery.wallHanging(false, true));
		assertEquals(RetroScenery.VARROCK_WALL_SHIELD, RetroScenery.wallHanging(false, false));
	}

	/** The ground decoration stays live. */
	@Test
	public void testTheStoneCircleFloorIsLeftAlone()
	{
		for (int id : new int[]{ObjectID.QIP_DS_STONE_FLOOR1, ObjectID.QIP_DS_STONE_FLOOR2,
			ObjectID.QIP_DS_STONE_FLOOR_EDGE1, ObjectID.QIP_DS_STONE_FLOOR_EDGE2})
		{
			assertNull("object " + id, RetroScenery.forObject(id));
		}
	}

	/** Map orientations: 2005 Henge 407 is the live wall + 1, Henge 408 + 2, Dolmen 413 + 3. */
	@Test
	public void testAStoneCircleStandInIsTurnedToIts2005Orientation()
	{
		Client client = mock(Client.class);
		for (int mesh : new int[]{1416, 1422, 1470})
		{
			ModelData data = mock(ModelData.class);
			ModelData copy = mock(ModelData.class);
			when(data.cloneVertices()).thenReturn(copy);
			when(copy.getVerticesX()).thenReturn(new float[0]);
			when(copy.getVerticesZ()).thenReturn(new float[0]);
			when(copy.light(anyInt(), anyInt(), anyInt(), anyInt(), anyInt())).thenAnswer(invocation -> mock(Model.class));
			when(client.loadModelData(mesh)).thenReturn(data);
		}

		RetroScenerySwapper swapper = Guice.createInjector(binder -> binder.bind(Client.class).toInstance(client))
			.getInstance(RetroScenerySwapper.class);
		swapper.refresh(ALL);

		int[] ids = {ObjectID.QIP_DS_STONE_WALL_SMALL, ObjectID.QIP_DS_STONE_WALL_LARGE, ObjectID.QIP_DS_STONE_TABLE};
		int[] offsets = {1, 2, 3};
		WorldView worldView = mock(WorldView.class);
		for (int kind = 0; kind < ids.length; kind++)
		{
			// Carriers are made in order of first use, one per 2005 quarter turn
			Model[] byLiveOrientation = new Model[4];
			for (int orientation = 0; orientation < 4; orientation++)
			{
				GameObject object = gameObject(ids[kind], config(10, orientation));
				when(object.getWorldView()).thenReturn(worldView);
				swapper.onSpawned(object);
				assertEquals(1, swapper.getStandIns(object).size());
				byLiveOrientation[orientation] = swapper.getStandIns(object).get(0).getModel();
			}
			assertEquals(4, new HashSet<>(Arrays.asList(byLiveOrientation)).size());

			// A wall placed a full turn on from the offset is the one placed unturned in 2005
			GameObject again = gameObject(ids[kind], config(10, (4 - offsets[kind]) % 4));
			when(again.getWorldView()).thenReturn(worldView);
			swapper.onSpawned(again);
			assertSame(byLiveOrientation[(4 - offsets[kind]) % 4], swapper.getStandIns(again).get(0).getModel());
		}

		assertEquals(1, RetroScenery.STONE_CIRCLE_HENGE.turn.quarters());
		assertEquals(2, RetroScenery.STONE_CIRCLE_CORNER_HENGE.turn.quarters());
		assertEquals(3, RetroScenery.STONE_CIRCLE_DOLMEN.turn.quarters());
	}

	/** The upper storey is tracked, hidden, and has nothing drawn for it. */
	@Test
	public void testTheStoneCircleUpperStoreyHasNoStandIn()
	{
		Client client = mock(Client.class);
		RetroScenerySwapper swapper = Guice.createInjector(binder -> binder.bind(Client.class).toInstance(client))
			.getInstance(RetroScenerySwapper.class);
		swapper.refresh(EnumSet.of(RetroScenery.STONE_CIRCLE_UPPER));

		GameObject top = gameObject(ObjectID.QIP_DS_STONE_WALL_SMALL_TOP, config(10, 1));
		swapper.onSpawned(top);

		assertTrue(RetroScenery.STONE_CIRCLE_UPPER.isHideOnly());
		assertFalse(swapper.drawObject(mock(Scene.class), top));
		assertTrue(swapper.getStandIns(top).isEmpty());
	}

	private static RetroAssetBundle shippedBundle() throws Exception
	{
		try (InputStream in = RetroNpcSwapperPlugin.class.getResourceAsStream("retro-assets.dat"))
		{
			return RetroAssetCodec.read(in);
		}
	}

	private static RetroMesh dairyCow(RetroAssetBundle bundle)
	{
		return RetroScenerySwapper.recolor(
			RetroMeshMerger.merge(8237, Arrays.asList(bundle.getMesh(8237), bundle.getMesh(8239))),
			RetroScenery.DAIRY_COW.getRecolorFind(), RetroScenery.DAIRY_COW.getRecolorReplace());
	}

	/** The later wells on the same live mesh never had a 2005 look and are not restored. */
	@Test
	public void testLaterWellsAreLeftAlone()
	{
		for (int id : new int[]{ObjectID.DWARF_KELDAGRIM_WELL, ObjectID.RELLEKKA_WELL,
			ObjectID.FAI_FALADOR_WELL, ObjectID.GNOME_WELL})
		{
			assertFalse(RetroScenerySwapper.shouldHide(gameObject(id, config(10, 0)), ALL));
		}
	}

	/** The quarter turns are in the model; the renderer is left only a diagonal's eighth. */
	@Test
	public void testCentrepieceOrientation()
	{
		assertEquals(0, RetroGameObjectController.orientation(config(10, 0)));
		assertEquals(0, RetroGameObjectController.orientation(config(10, 1)));
		assertEquals(0, RetroGameObjectController.orientation(config(10, 3)));
		assertEquals(256, RetroGameObjectController.orientation(config(11, 0)));
		assertEquals(256, RetroGameObjectController.orientation(config(11, 2)));
	}

	/**
	 * The bookcase's books face +x, away from the client's light. Lit where it stands, a bookcase
	 * turned half round must be lit as the client lights it - turned first, so the books face the
	 * light - not lit facing away and then turned, which leaves them black.
	 */
	@Test
	public void testAHalfTurnedModelIsLitAfterTurning()
	{
		// One square facing +x, in the yz plane, wound as the bookcase's books are
		RetroMesh facingX = new RetroMesh(1, 0,
			new float[]{0, 0, 0, 0}, new float[]{0, -100, -100, 0}, new float[]{0, 0, -100, -100},
			new int[]{0, 0}, new int[]{1, 2}, new int[]{2, 3},
			new short[]{127, 127}, new byte[]{1, 1}, null, null, null, null, null, null, null, null);

		int facingAway = litLightness(facingX);
		int turnedFirst = litLightness(RetroScenerySwapper.rotate(facingX, 2));

		assertTrue("facing away from the light, it is dark: " + facingAway, facingAway < 20);
		assertTrue("turned to face the light first, it is lit: " + turnedFirst, turnedFirst > 100);
	}

	private static int litLightness(RetroMesh mesh)
	{
		int[] colors = new int[mesh.getFaceCount()];
		RetroLighter.light(mesh.getVerticesCount(), mesh.getVerticesX(), mesh.getVerticesY(), mesh.getVerticesZ(),
			mesh.getFaceCount(), mesh.getFaceIndices1(), mesh.getFaceIndices2(), mesh.getFaceIndices3(),
			mesh.getFaceColors(), mesh.getFaceRenderTypes(), mesh.getFaceTextures(),
			ModelData.DEFAULT_AMBIENT, ModelData.DEFAULT_CONTRAST,
			ModelData.DEFAULT_X, ModelData.DEFAULT_Y, ModelData.DEFAULT_Z,
			colors, new int[colors.length], new int[colors.length]);
		return colors[0] & 127;
	}

	/** The default radius for one tile, and as far again for each tile more. */
	@Test
	public void testStandInRadiusCoversTheFootprint()
	{
		assertEquals(60, RetroGameObjectController.radius(1, 1));
		assertEquals(124, RetroGameObjectController.radius(2, 2));
		assertEquals(188, RetroGameObjectController.radius(3, 3));
		assertEquals(124, RetroGameObjectController.radius(1, 2));
	}

	private static int zone(int sceneZoneX, int sceneZoneZ)
	{
		int offset = (Constants.EXTENDED_SCENE_SIZE - Constants.SCENE_SIZE) / 2 >> 3;
		return (sceneZoneX + offset) << 16 | (sceneZoneZ + offset);
	}

	@Test
	public void testAFootprintInsideOneZoneInvalidatesOnlyIt()
	{
		assertEquals(Collections.singleton(zone(1, 2)), RetroScenerySwapper.zones(8, 16, 9, 17));
	}

	/** A 2x2 well on tiles 7-8 sits across a zone edge, so both zones it touches are rebuilt. */
	@Test
	public void testAFootprintAcrossAZoneEdgeInvalidatesEveryZoneItTouches()
	{
		assertEquals(new HashSet<>(Arrays.asList(zone(0, 0), zone(1, 0), zone(0, 1), zone(1, 1))),
			RetroScenerySwapper.zones(7, 7, 8, 8));
	}

	private static RetroDrawCallbacks.SceneLevels levels(int level, Integer... hiddenRoofs)
	{
		return new RetroDrawCallbacks.SceneLevels(0, level, 3, new HashSet<>(Arrays.asList(hiddenRoofs)));
	}

	/**
	 * The Wizards' Guild: charts on the first and second floors, a roof over them, the player on
	 * the ground floor with that roof taken off. The symbols are hidden there, so the stand-ins
	 * must be too.
	 */
	@Test
	public void testAStandInUnderAHiddenRoofAboveThePlayerIsHidden()
	{
		assertTrue(RetroScenerySwapper.isHidden(1, 7, levels(0, 7)));
		assertTrue(RetroScenerySwapper.isHidden(2, 7, levels(0, 7)));
	}

	@Test
	public void testAStandInOnThePlayersOwnLevelOrBelowIsDrawn()
	{
		assertFalse(RetroScenerySwapper.isHidden(1, 7, levels(1, 7)));
		assertFalse(RetroScenerySwapper.isHidden(0, 7, levels(1, 7)));
	}

	/** Outside, nothing is taken off, so the upper floors are drawn - and their stand-ins with them. */
	@Test
	public void testAStandInUnderARoofThatIsStillOnIsDrawn()
	{
		assertFalse(RetroScenerySwapper.isHidden(1, 7, levels(0)));
		assertFalse(RetroScenerySwapper.isHidden(1, 7, levels(0, 8)));
		assertFalse(RetroScenerySwapper.isHidden(1, 0, levels(0, 7)));
	}

	@Test
	public void testAStandInOutsideTheDrawnLevelsIsHidden()
	{
		RetroDrawCallbacks.SceneLevels upToFirst = new RetroDrawCallbacks.SceneLevels(0, 0, 1, new HashSet<>());
		assertTrue(RetroScenerySwapper.isHidden(2, 0, upToFirst));
	}

	@Test
	public void testRoofIdComesFromTheLevelBelow()
	{
		byte[][][] settings = new byte[4][2][2];
		int[][][] roofs = new int[4][2][2];
		roofs[0][1][1] = 7;
		roofs[1][1][1] = 9;

		assertEquals(0, RetroScenerySwapper.roofId(settings, roofs, 0, 1, 1));
		assertEquals(7, RetroScenerySwapper.roofId(settings, roofs, 1, 1, 1));

		// A bridge counts as a level higher
		settings[1][1][1] = Constants.TILE_FLAG_BRIDGE;
		assertEquals(9, RetroScenerySwapper.roofId(settings, roofs, 1, 1, 1));

		// And a tile meant to be seen from below is under no roof at all
		settings[1][1][1] = Constants.TILE_FLAG_VIS_BELOW;
		assertEquals(0, RetroScenerySwapper.roofId(settings, roofs, 1, 1, 1));
	}

	/**
	 * The Clan Hall's parapets: upper-floor tiles meant to be seen from below, which the renderer
	 * draws with the ground floor - roofs off or not.
	 */
	@Test
	public void testATileSeenFromBelowIsDrawnWithTheGroundFloor()
	{
		byte[][][] settings = new byte[4][2][2];
		settings[1][1][1] = Constants.TILE_FLAG_VIS_BELOW;
		settings[2][1][1] = Constants.TILE_FLAG_VIS_BELOW;

		assertEquals(0, RetroScenerySwapper.drawnLevel(settings, 0, 1, 1));
		assertEquals(0, RetroScenerySwapper.drawnLevel(settings, 1, 1, 1));
		assertEquals(0, RetroScenerySwapper.drawnLevel(settings, 2, 1, 1));
		assertEquals(3, RetroScenerySwapper.drawnLevel(settings, 3, 1, 1));
		assertEquals(1, RetroScenerySwapper.drawnLevel(settings, 1, 0, 0));

		// A bridge is judged by the level above
		settings[1][1][1] = Constants.TILE_FLAG_BRIDGE;
		assertEquals(0, RetroScenerySwapper.drawnLevel(settings, 1, 1, 1));
		assertEquals(2, RetroScenerySwapper.drawnLevel(settings, 2, 1, 1));

		RetroDrawCallbacks.SceneLevels groundOnly = new RetroDrawCallbacks.SceneLevels(0, 0, 0, new HashSet<>());
		assertFalse(RetroScenerySwapper.isHidden(0, 0, groundOnly));
		assertTrue(RetroScenerySwapper.isHidden(1, 0, groundOnly));
	}

	@Test
	public void testConfigBitsUnpack()
	{
		int config = config(5, 3) | 1 << 5;     // bit 5 sits between the two fields and belongs to neither

		assertEquals(5, ObjectPlacement.type(config));
		assertEquals(3, ObjectPlacement.orientation(config));
	}
	/**
	 * The GPU plugin draws a wider ring of the map than the scene proper. Objects out there never
	 * arrive as spawns, so once a scene has loaded they are found in the extended tiles, and the
	 * zones the renderer may have reused from before are rebuilt.
	 */
	@Test
	public void testSceneryBeyondTheSceneProperIsPickedUpOnceLoaded() throws Exception
	{
		Client client = mock(Client.class);
		when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
		ModelData data = mock(ModelData.class);
		when(data.light()).thenAnswer(invocation -> mock(Model.class));
		when(client.loadModelData(RetroScenery.WELL.meshId)).thenReturn(data);
		DrawCallbacks drawCallbacks = mock(DrawCallbacks.class);
		when(client.getDrawCallbacks()).thenReturn(drawCallbacks);

		WorldView worldView = mock(WorldView.class);
		Scene scene = mock(Scene.class);
		when(client.getTopLevelWorldView()).thenReturn(worldView);
		when(worldView.getScene()).thenReturn(scene);
		Tile tile = mock(Tile.class);
		when(scene.getExtendedTiles()).thenReturn(new Tile[][][]{{{tile}}});
		when(tile.getGameObjects()).thenReturn(new GameObject[0]);

		RetroScenerySwapper swapper = Guice.createInjector(binder -> binder.bind(Client.class).toInstance(client))
			.getInstance(RetroScenerySwapper.class);
		swapper.setBundle(shippedBundle());
		swapper.refresh(EnumSet.of(RetroScenery.WELL));

		// A well 30 tiles beyond the scene's south-west corner, in the ring only the GPU plugin draws
		GameObject well = gameObject(ObjectID.WELL, config(10, 0));
		when(well.getWorldView()).thenReturn(worldView);
		when(well.getSceneMinLocation()).thenReturn(new Point(-30, -30));
		when(well.getSceneMaxLocation()).thenReturn(new Point(-30, -30));
		when(tile.getGameObjects()).thenReturn(new GameObject[]{well});

		swapper.onLoaded();

		assertEquals(1, swapper.getStandIns(well).size());
		verify(client).registerRuneLiteObject(swapper.getStandIns(well).get(0));
		// Scene tile -30 is zone -4, which is extended zone 1 once the ring is counted in
		verify(drawCallbacks).invalidateZone(scene, 1, 1);
	}
}
