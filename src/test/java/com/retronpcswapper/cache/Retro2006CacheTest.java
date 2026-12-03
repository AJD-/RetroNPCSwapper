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

import com.retronpcswapper.GoblinEra;
import com.retronpcswapper.RetroGoblinMapping2006;
import com.retronpcswapper.RetroNpcData;
import com.retronpcswapper.RetroNpcMapping;
import com.retronpcswapper.inject.RetroClip;
import com.retronpcswapper.inject.RetroRig;
import java.io.File;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import net.runelite.api.gameval.AnimationID;
import net.runelite.api.gameval.NpcID;
import net.runelite.cache.IndexType;
import net.runelite.cache.NpcManager;
import net.runelite.cache.definitions.FrameDefinition;
import net.runelite.cache.definitions.ModelDefinition;
import net.runelite.cache.definitions.NpcDefinition;
import net.runelite.cache.definitions.loaders.ModelLoader;
import net.runelite.cache.fs.Archive;
import net.runelite.cache.fs.Store;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.junit.Assume.assumeTrue;

public class Retro2006CacheTest
{
	private Retro2006CacheReader reader;

	@Before
	public void open()
	{
		File dir = Retro2006CacheReader.resolveDir();
		assumeTrue("2006 cache not present at " + dir, dir.isDirectory());
		reader = Retro2006CacheReader.open(dir);
		assertNotNull("could not open the 2006 cache at " + dir, reader);
	}

	@After
	public void close()
	{
		if (reader != null)
		{
			reader.close();
		}
	}

	@Test
	public void testNpcDefinitionsDecode()
	{
		Map<Integer, RetroNpcDefinition> defs = reader.npcDefinitions();
		assertEquals(5193, defs.size());
		// The 5026-5045 gap is real, not a shift
		assertFalse(defs.containsKey(5030));

		RetroNpcDefinition goblin = defs.get(2274);
		assertEquals("Goblin", goblin.getName());
		assertArrayEquals(new int[]{5536, 5539, 5544, 5547}, goblin.getModels());
		assertArrayEquals(new int[]{15551}, goblin.getAdditionalModels());
		assertEquals(311, goblin.getStanceAnimation());
		assertEquals(308, goblin.getWalkAnimation());
		assertEquals(125, goblin.getScaleXZ());
		assertEquals(125, goblin.getScaleY());

		// 14238->10782 and 2974->916, in def order
		RetroNpcDefinition red = defs.get(4479);
		assertArrayEquals(new short[]{14238, 2974}, red.getOriginalColors());
		assertArrayEquals(new short[]{10782, 916}, red.getReplacementColors());
	}

	@Test
	public void testModelsDecodeInTheOldFormat()
	{
		ModelDefinition m = reader.model(2951);
		assertEquals(60, m.vertexCount);
		assertEquals(111, m.faceCount);
		// One past the last archive in index 7
		assertNull(reader.model(20506));
	}

	/** The live cache still holds every 2006 goblin mesh. */
	@Test
	public void testEvery2006GoblinMeshIsIdenticalInLive() throws Exception
	{
		File liveDir = RetroAssetGenerator.resolveLiveCacheDir();
		assumeTrue("live cache not found", liveDir != null);

		Set<Integer> ids = RetroGoblinMapping2006.modelIds();
		assertEquals(36, ids.size());
		try (Store store = new Store(liveDir))
		{
			store.load();
			for (int id : ids)
			{
				assertIdenticalInLive(store, id);
			}
		}
	}

	/** By December the rams are the kits live 1261-1265 still draw; the swap is September's. */
	@Test
	public void testRamsAreAlreadyTheir2006Models() throws Exception
	{
		Map<Integer, RetroNpcDefinition> defs = reader.npcDefinitions();
		int[][] kits = {{20283, 20289, 20287}, {20292, 20295, 20294}, {20292, 20295, 20294},
			{20292, 20295, 20294}, {20282, 20288, 20286}};
		int[] ids = {3672, 3673, 5168, 5169, 5170};
		Set<Integer> meshes = new TreeSet<>();
		for (int i = 0; i < ids.length; i++)
		{
			RetroNpcDefinition ram = defs.get(ids[i]);
			assertEquals("Ram", ram.getName());
			assertArrayEquals(kits[i], ram.getModels());
			for (int mesh : kits[i])
			{
				meshes.add(mesh);
			}
		}
		assertEquals(9, meshes.size());

		File liveDir = RetroAssetGenerator.resolveLiveCacheDir();
		assumeTrue("live cache not found", liveDir != null);
		try (Store store = new Store(liveDir))
		{
			store.load();
			for (int id : meshes)
			{
				assertIdenticalInLive(store, id);
			}
		}
	}

	/** Jubbly bird, defs 3476 and 3477: 13435 is the 2006 mesh, still intact in live. */
	@Test
	public void testJubblyBirdDefinitions() throws Exception
	{
		Map<Integer, RetroNpcDefinition> defs = reader.npcDefinitions();
		Object[][] rows = {
			{3476, 3463, 3464, RetroNpcMapping.JUBBLY_BIRD}, {3477, 3467, 3467, RetroNpcMapping.JUBBLY_BIRD_DEAD}};
		for (Object[] row : rows)
		{
			RetroNpcDefinition def = defs.get((int) row[0]);
			RetroNpcData data = (RetroNpcData) row[3];
			String label = "def " + row[0];
			assertEquals(label, "Jubbly bird", def.getName());
			assertArrayEquals(label, new int[]{13435}, def.getModels());
			assertEquals(label, 128, def.getScaleXZ());
			assertEquals(label, 128, def.getScaleY());
			assertEquals(label, 3, def.getSize());
			assertEquals(label, (int) row[1], def.getStanceAnimation());
			assertEquals(label, (int) row[2], def.getWalkAnimation());
			assertArrayEquals(label, data.getRetroModelIds(), def.getModels());
		}

		File liveDir = RetroAssetGenerator.resolveLiveCacheDir();
		assumeTrue("live cache not found", liveDir != null);
		try (Store store = new Store(liveDir))
		{
			store.load();
			assertIdenticalInLive(store, 13435);
		}
	}

	/** The Thing, def 3579: the kit live replaced at the same ids. */
	@Test
	public void testTheThingDefinition() throws Exception
	{
		RetroNpcDefinition thing = reader.npcDefinitions().get(3579);
		assertEquals("Sheep", thing.getName());
		assertArrayEquals(new int[]{14084, 14085}, thing.getModels());
		assertEquals(3569, thing.getStanceAnimation());
		assertEquals(3568, thing.getWalkAnimation());
		assertEquals(128, thing.getScaleXZ());
		assertEquals(128, thing.getScaleY());
		assertEquals(0, thing.getOriginalColors() == null ? 0 : thing.getOriginalColors().length);

		assertEquals(242, reader.model(14084).vertexCount);
		assertEquals(109, reader.model(14085).vertexCount);

		File liveDir = RetroAssetGenerator.resolveLiveCacheDir();
		assumeTrue("live cache not found", liveDir != null);
		try (Store store = new Store(liveDir))
		{
			store.load();
			for (int id : new int[]{14084, 14085})
			{
				Archive archive = store.getIndex(IndexType.MODELS).getArchive(id);
				ModelDefinition live = new ModelLoader().load(id, archive.decompress(store.getStorage().loadArchive(archive)));
				assertNotEquals("live " + id + " is a later model", reader.model(id).vertexCount, live.vertexCount);
			}
		}
	}

	/** A Soul's Bane: the goblin and unicorn kits live replaced, on meshes it still holds. */
	@Test
	public void testAngryGoblinAndUnicornDefinitions() throws Exception
	{
		Map<Integer, RetroNpcDefinition> defs = reader.npcDefinitions();
		Object[][] rows = {
			{3648, "Angry goblin", RetroNpcMapping.ANGRY_GOBLIN},
			{3663, "Angry goblin", RetroNpcMapping.ANGRY_GOBLIN},
			{3646, "Angry unicorn", RetroNpcMapping.ANGRY_UNICORN},
			{3661, "Angry unicorn", RetroNpcMapping.ANGRY_UNICORN}};
		for (Object[] row : rows)
		{
			RetroNpcDefinition def = defs.get((int) row[0]);
			RetroNpcData data = (RetroNpcData) row[2];
			String label = "def " + row[0];
			assertEquals(label, row[1], def.getName());
			assertArrayEquals(label, data.getRetroModelIds(), def.getModels());
			assertArrayEquals(label, data.getOriginalColors(), def.getOriginalColors());
			assertArrayEquals(label, data.getReplacementColors(), def.getReplacementColors());
			assertEquals(label, data.getIdleAnimationId(), def.getStanceAnimation());
			assertEquals(label, data.getWalkAnimationId(), def.getWalkAnimation());
			assertEquals(label, data.getScaleXZ(), def.getScaleXZ());
			assertEquals(label, data.getScaleY(), def.getScaleY());
		}

		File liveDir = RetroAssetGenerator.resolveLiveCacheDir();
		assumeTrue("live cache not found", liveDir != null);
		try (Store store = new Store(liveDir))
		{
			store.load();
			// The goblin parts are covered by the 2006 goblin set
			for (int id : RetroNpcMapping.ANGRY_UNICORN.getRetroModelIds())
			{
				assertIdenticalInLive(store, id);
			}
		}
	}

	/** The Hunter birds arrived in Nov-2006 as recolours of the 2005 gull, which live still holds. */
	@Test
	public void testHunterBirdDefinitions() throws Exception
	{
		Map<Integer, RetroNpcDefinition> defs = reader.npcDefinitions();
		Object[][] rows = {
			{5073, "Crimson swift", RetroNpcMapping.CRIMSON_SWIFT},
			{5075, "Golden warbler", RetroNpcMapping.GOLDEN_WARBLER},
			{5076, "Copper longtail", RetroNpcMapping.COPPER_LONGTAIL}};
		for (Object[] row : rows)
		{
			RetroNpcDefinition def = defs.get((int) row[0]);
			RetroNpcData data = (RetroNpcData) row[2];
			String label = "def " + row[0];
			assertEquals(label, row[1], def.getName());
			assertArrayEquals(label, data.getRetroModelIds(), def.getModels());
			assertArrayEquals(label, data.getOriginalColors(),
				def.getOriginalColors() == null ? new short[0] : def.getOriginalColors());
			assertArrayEquals(label, data.getReplacementColors(),
				def.getReplacementColors() == null ? new short[0] : def.getReplacementColors());
			assertEquals(label, data.getIdleAnimationId(), def.getStanceAnimation());
			assertEquals(label, data.getWalkAnimationId(), def.getWalkAnimation());
			assertEquals(label, data.getScaleXZ(), def.getScaleXZ());
		}

		File liveDir = RetroAssetGenerator.resolveLiveCacheDir();
		assumeTrue("live cache not found", liveDir != null);
		try (Store store = new Store(liveDir))
		{
			store.load();
			assertIdenticalInLive(store, 2850);
		}
	}

	/**
	 * The mounted terrorchick gnome first appears here, on meshes live still holds; the 2005
	 * terrorbird meshes it shares clips with are pinned alongside.
	 */
	@Test
	public void testTerrorchickDefinitionAndTerrorbirdMeshes() throws Exception
	{
		Map<Integer, RetroNpcDefinition> defs = reader.npcDefinitions();
		RetroNpcDefinition def = defs.get(4570);
		RetroNpcData data = RetroNpcMapping.TERRORCHICK_MOUNTED;
		assertEquals("Mounted terrorchick gnome", def.getName());
		assertArrayEquals(data.getRetroModelIds(), def.getModels());
		assertNull(def.getOriginalColors());
		assertFalse(data.hasRecolors());
		assertEquals(data.getIdleAnimationId(), def.getStanceAnimation());
		assertEquals(data.getWalkAnimationId(), def.getWalkAnimation());
		assertEquals(data.getScaleXZ(), def.getScaleXZ());
		assertEquals(data.getScaleY(), def.getScaleY());
		assertArrayEquals(new int[]{16970}, def.getAdditionalModels());

		File liveDir = RetroAssetGenerator.resolveLiveCacheDir();
		assumeTrue("live cache not found", liveDir != null);
		try (Store store = new Store(liveDir))
		{
			store.load();
			NpcManager npcs = new NpcManager(store);
			npcs.load();
			// Live already talks with the 2006 head, so the row carries none
			assertArrayEquals(def.getAdditionalModels(), npcs.get(NpcID.ALUFT_DELIVERY_MOUNTED_TERRORCHIC).chatheadModels);
			assertFalse(data.hasChathead());

			for (int id : new int[]{17161, 17160, 3011, 3012, 3013})
			{
				assertIdenticalInLive(store, id);
			}
		}
	}

	/** The house guard dog first appears here; the wolf and dog meshes are pinned alongside. */
	@Test
	public void testHouseGuardDogDefinitionAndWolfMeshes() throws Exception
	{
		Map<Integer, RetroNpcDefinition> defs = reader.npcDefinitions();
		RetroNpcDefinition def = defs.get(3582);
		RetroNpcData data = RetroNpcMapping.GUARD_DOG_POH;
		assertEquals("Guard dog", def.getName());
		assertArrayEquals(data.getRetroModelIds(), def.getModels());
		assertArrayEquals(data.getOriginalColors(), def.getOriginalColors());
		assertArrayEquals(data.getReplacementColors(), def.getReplacementColors());
		assertEquals(data.getIdleAnimationId(), def.getStanceAnimation());
		assertEquals(data.getWalkAnimationId(), def.getWalkAnimation());
		assertEquals(data.getScaleXZ(), def.getScaleXZ());
		assertEquals(data.getScaleY(), def.getScaleY());

		// The Stronghold wolves are the plain 2005 wolf
		for (int id : new int[]{4413, 4414})
		{
			RetroNpcDefinition wolf = defs.get(id);
			assertEquals("Wolf", wolf.getName());
			assertArrayEquals(RetroNpcMapping.WOLF.getRetroModelIds(), wolf.getModels());
			assertNull(wolf.getOriginalColors());
		}

		File liveDir = RetroAssetGenerator.resolveLiveCacheDir();
		assumeTrue("live cache not found", liveDir != null);
		try (Store store = new Store(liveDir))
		{
			store.load();
			for (int id : new int[]{2935, 2936, 2937, 4397, 4983, 6503, 14106})
			{
				assertIdenticalInLive(store, id);
			}
		}
	}

	/** The generals and Grubfoot, by the live id each def is paired with. */
	@Test
	public void testGeneralAndGrubfootDefinitions()
	{
		Map<Integer, RetroNpcDefinition> defs = reader.npcDefinitions();
		Object[][] rows = {
			{4493, "General Bentnoze", NpcID.GENERAL_BENTNOZE_RED, new int[]{15551}},
			{4494, "General Wartface", NpcID.GENERAL_WARTFACE_GREEN, new int[]{144}},
			{3392, "General Bentnoze", NpcID._100_GENERAL_BENTNOZE, new int[]{15551}},
			{3391, "General Wartface", NpcID._100_GENERAL_WARTFACE, new int[]{144}},
			{4496, "Grubfoot", NpcID.CATWALK_GOBLIN_BROWN, new int[]{142, 15552}},
			{4497, "Grubfoot", NpcID.CATWALK_GOBLIN_ORANGE, new int[]{142, 15552}},
			{4498, "Grubfoot", NpcID.CATWALK_GOBLIN_BLUE, new int[]{142, 15552}}};
		for (Object[] row : rows)
		{
			RetroNpcDefinition def = defs.get((int) row[0]);
			RetroNpcData data = RetroNpcMapping.get((int) row[2], (String) row[1], GoblinEra.RETRO_2006);
			String label = "def " + row[0];
			assertNotNull(label, data);
			assertEquals(label, row[1], def.getName());
			assertArrayEquals(label, data.getRetroModelIds(), def.getModels());
			assertArrayEquals(label, data.getOriginalColors(), def.getOriginalColors());
			assertArrayEquals(label, data.getReplacementColors(), def.getReplacementColors());
			assertEquals(label, data.getIdleAnimationId(), def.getStanceAnimation());
			assertEquals(label, data.getWalkAnimationId(), def.getWalkAnimation());
			assertEquals(label, data.getScaleXZ(), def.getScaleXZ());
			assertEquals(label, data.getScaleY(), def.getScaleY());
			assertArrayEquals(label, (int[]) row[3], def.getAdditionalModels());
			assertArrayEquals(label, (int[]) row[3], data.getChatheadModelIds());
		}
	}

	/** Live still draws the Recipe for Disaster generals from defs 3407-3412, so 2006 has nothing to swap. */
	@Test
	public void testRecipeForDisasterGeneralsAreAlreadyTheir2006Definitions() throws Exception
	{
		File liveDir = RetroAssetGenerator.resolveLiveCacheDir();
		assumeTrue("live cache not found", liveDir != null);

		Map<Integer, RetroNpcDefinition> defs = reader.npcDefinitions();
		int[][] pairs = {
			{NpcID.HUNDRED_GOBLIN_1, 3407}, {NpcID.HUNDRED_GOBLIN_2, 3408},
			{NpcID.HUNDRED_GOBLIN_1_FROZEN_BASE, 3410}, {NpcID.HUNDRED_GOBLIN_2_FROZEN_BASE, 3412}};
		try (Store store = new Store(liveDir))
		{
			store.load();
			NpcManager npcs = new NpcManager(store);
			npcs.load();
			for (int[] pair : pairs)
			{
				NpcDefinition live = npcs.get(pair[0]);
				RetroNpcDefinition def = defs.get(pair[1]);
				String label = "live " + pair[0] + " / def " + pair[1];
				assertEquals(label, def.getName(), live.name);
				assertArrayEquals(label, def.getModels(), live.models);
				assertArrayEquals(label, def.getOriginalColors(), live.recolorToFind);
				assertArrayEquals(label, def.getReplacementColors(), live.recolorToReplace);
				assertEquals(label, def.getStanceAnimation(), live.standingAnimation);
				assertEquals(label, def.getScaleXZ(), live.widthScale);
				assertEquals(label, def.getScaleY(), live.heightScale);
			}
		}
	}

	/** By December the angry bears and giant rats are the kits live still draws; the swap is September's. */
	@Test
	public void testAngryBearsAndRatsAreAlreadyTheir2006Models() throws Exception
	{
		Map<Integer, RetroNpcDefinition> defs = reader.npcDefinitions();
		int[] bear = {18882, 14288};
		int[] rat = {18891, 18889, 18894, 18887};
		int[] rat2 = {18892, 18890, 18895, 18887};
		// def, name, kit; live 1060, 4692, 1062, 4689, 4690 in order
		Object[][] rows = {
			{3645, "Angry bear", bear}, {3664, "Angry bear", bear},
			{3647, "Angry giant rat", rat}, {3662, "Angry giant rat", rat}, {4940, "Angry giant rat", rat2}};
		Set<Integer> meshes = new TreeSet<>();
		for (Object[] row : rows)
		{
			RetroNpcDefinition def = defs.get((int) row[0]);
			assertEquals(row[1], def.getName());
			assertArrayEquals((int[]) row[2], def.getModels());
			for (int mesh : (int[]) row[2])
			{
				meshes.add(mesh);
			}
		}
		assertEquals(9, meshes.size());

		File liveDir = RetroAssetGenerator.resolveLiveCacheDir();
		assumeTrue("live cache not found", liveDir != null);
		try (Store store = new Store(liveDir))
		{
			store.load();
			for (int id : meshes)
			{
				assertIdenticalInLive(store, id);
			}
		}
	}

	/** The mummies live reworked, on meshes it still holds. */
	@Test
	public void testMummyDefinitions() throws Exception
	{
		Map<Integer, RetroNpcDefinition> defs = reader.npcDefinitions();
		// def, row; 1958-1968 are Desert Treasure's, 2015-2019 Icthlarin's Little Helper's
		Object[][] rows = {
			{1958, RetroNpcMapping.MUMMY_1}, {2015, RetroNpcMapping.MUMMY_1},
			{1961, RetroNpcMapping.MUMMY_2}, {2016, RetroNpcMapping.MUMMY_2},
			{1962, RetroNpcMapping.MUMMY_3}, {2017, RetroNpcMapping.MUMMY_3},
			{1963, RetroNpcMapping.MUMMY_4}, {2018, RetroNpcMapping.MUMMY_4},
			{1964, RetroNpcMapping.MUMMY_5}, {2019, RetroNpcMapping.MUMMY_5},
			{1959, RetroNpcMapping.BURNING_MUMMY_1}, {1965, RetroNpcMapping.BURNING_MUMMY_2},
			{1966, RetroNpcMapping.BURNING_MUMMY_3}, {1967, RetroNpcMapping.BURNING_MUMMY_4},
			{1968, RetroNpcMapping.BURNING_MUMMY_5}, {1960, RetroNpcMapping.MUMMY_ASHES},
			{4476, RetroNpcMapping.GUARDIAN_MUMMY}, {4477, RetroNpcMapping.GUARDIAN_MUMMY}};
		Set<Integer> meshes = new TreeSet<>();
		for (Object[] row : rows)
		{
			RetroNpcDefinition def = defs.get((int) row[0]);
			RetroNpcData data = (RetroNpcData) row[1];
			String label = "def " + row[0];
			assertTrue(label, def.getName().endsWith("Mummy"));
			assertArrayEquals(label, data.getRetroModelIds(), def.getModels());
			assertArrayEquals(label, data.getOriginalColors(), orEmpty(def.getOriginalColors()));
			assertArrayEquals(label, data.getReplacementColors(), orEmpty(def.getReplacementColors()));
			assertEquals(label, data.getIdleAnimationId(), def.getStanceAnimation());
			assertEquals(label, data.getWalkAnimationId(), def.getWalkAnimation());
			assertEquals(label, data.getScaleXZ(), def.getScaleXZ());
			assertEquals(label, data.getScaleY(), def.getScaleY());
			int[] head = def.getAdditionalModels();
			assertArrayEquals(label, data.getChatheadModelIds(), head == null || head.length == 0 ? null : head);
			for (int mesh : def.getModels())
			{
				meshes.add(mesh);
			}
		}
		assertEquals(Set.of(6277, 6278, 6279, 6280, 6281, 6283, 6284, 16423), meshes);

		// Loose on the no-bone group in 2006, which is what tears a face
		ModelDefinition loose = reader.model(6279);
		assertEquals(382, loose.faceCount);

		File liveDir = RetroAssetGenerator.resolveLiveCacheDir();
		assumeTrue("live cache not found", liveDir != null);
		try (Store store = new Store(liveDir))
		{
			store.load();
			for (int id : meshes)
			{
				if (id != 6279)
				{
					assertIdenticalInLive(store, id);
				}
			}

			// Live rebound 6279's nine loose vertices, dropped nine faces and reordered the rest;
			// no vertex moved
			Archive archive = store.getIndex(IndexType.MODELS).getArchive(6279);
			ModelDefinition live = new ModelLoader().load(6279, archive.decompress(store.getStorage().loadArchive(archive)));
			assertEquals(373, live.faceCount);
			assertArrayEquals(sortedPositions(loose), sortedPositions(live));
		}
	}

	/** Every vertex position packed into a long, in sorted order. */
	private static long[] sortedPositions(ModelDefinition model)
	{
		long[] positions = new long[model.vertexCount];
		for (int v = 0; v < model.vertexCount; v++)
		{
			positions[v] = ((long) (model.vertexX[v] & 0xFFFF) << 32)
				| ((long) (model.vertexY[v] & 0xFFFF) << 16)
				| (model.vertexZ[v] & 0xFFFF);
		}
		Arrays.sort(positions);
		return positions;
	}

	/**
	 * Live reworked the emerge sequences 1930-1933 in place, but kept their 2006 frames in groups
	 * no sequence names - which is where the bundle takes them from.
	 */
	@Test
	public void testTheMummyEmergeFramesAreOrphanedInLive() throws Exception
	{
		// Dec-2006 group 582: sequence 1930's files, then east 1931, south 1932, west 1933
		int[][] retroFiles = {
			{18, 19, 20, 21, 22, 23, 24, 25}, {0, 26, 27, 28, 29, 30, 31, 32},
			{33, 34, 35, 36, 37, 38, 39, 40}, {41, 42, 43, 44, 45, 46, 47, 48}};
		int[] liveGroups = {7241, 7244, 7249, 7242};

		File liveDir = RetroAssetGenerator.resolveLiveCacheDir();
		assumeTrue("live cache not found", liveDir != null);
		try (Store store = new Store(liveDir))
		{
			store.load();
			Map<Integer, RetroRig> rigs = new HashMap<>();
			for (int clip = 0; clip < liveGroups.length; clip++)
			{
				// A frame length that maps the eight frames straight through
				RetroClip live = RetroAssetGenerator.buildOrphanClip(store,
					AnimationID.MUMMY_UPDATE_EMERGE_NORTH, liveGroups[clip], 6, rigs);
				assertNotNull("live group " + liveGroups[clip], live);
				assertEquals(8, live.getFrameCount());
				assertEquals(469, live.getRigId());

				for (int frame = 0; frame < 8; frame++)
				{
					String where = "group " + liveGroups[clip] + " frame " + frame;
					FrameDefinition retro = reader.frame(582, retroFiles[clip][frame]);
					assertNotNull(where, retro);
					assertEquals(where, 469, retro.framemap.id);
					assertEquals(where, retro.indexFrameIds.length, live.getOpCount(frame));
					for (int op = 0; op < retro.indexFrameIds.length; op++)
					{
						assertEquals(where, retro.indexFrameIds[op], live.getTransform(frame, op));
						assertEquals(where, retro.translator_x[op], live.getDx(frame, op));
						assertEquals(where, retro.translator_y[op], live.getDy(frame, op));
						assertEquals(where, retro.translator_z[op], live.getDz(frame, op));
					}
				}
			}

			// And nothing plays them: the live sequences at both sets of ids are the rework's
			for (int sequenceId : new int[]{
				AnimationID.DESERTTREASURE_MUMMY_EMERGE, AnimationID.DESERTTREASURE_MUMMY_EMERGE_EAST,
				AnimationID.DESERTTREASURE_MUMMY_EMERGE_SOUTH, AnimationID.DESERTTREASURE_MUMMY_EMERGE_WEST,
				AnimationID.MUMMY_UPDATE_EMERGE_NORTH, AnimationID.MUMMY_UPDATE_EMERGE_SOUTH,
				AnimationID.MUMMY_UPDATE_EMERGE_EAST, AnimationID.MUMMY_UPDATE_EMERGE_WEST})
			{
				RetroClip rework = RetroAssetGenerator.buildClip(store, sequenceId, rigs);
				assertEquals("sequence " + sequenceId, 20, rework.getFrameCount());
				assertEquals("sequence " + sequenceId, 1286, rework.getRigId());
			}
		}
	}

	private static short[] orEmpty(short[] colors)
	{
		return colors == null ? new short[0] : colors;
	}

	private void assertIdenticalInLive(Store store, int id) throws Exception
	{
		Archive archive = store.getIndex(IndexType.MODELS).getArchive(id);
		assertNotNull("live archive " + id, archive);
		ModelDefinition live = new ModelLoader().load(id, archive.decompress(store.getStorage().loadArchive(archive)));
		ModelDefinition retro = reader.model(id);
		assertNotNull("2006 model " + id, retro);
		assertEquals("vertices " + id, retro.vertexCount, live.vertexCount);
		assertEquals("faces " + id, retro.faceCount, live.faceCount);
		assertArrayEquals("colours " + id, sorted(retro.faceColors), sorted(live.faceColors));
		assertArrayEquals("x " + id, retro.vertexX, live.vertexX);
		assertArrayEquals("y " + id, retro.vertexY, live.vertexY);
		assertArrayEquals("z " + id, retro.vertexZ, live.vertexZ);
		assertArrayEquals("face a " + id, retro.faceIndices1, live.faceIndices1);
		assertArrayEquals("face b " + id, retro.faceIndices2, live.faceIndices2);
		assertArrayEquals("face c " + id, retro.faceIndices3, live.faceIndices3);
		// load() nulls packedVertexGroups, so the rig is read unpacked
		assertNotNull("rig " + id, retro.getVertexGroups());
		assertArrayEquals("rig " + id, retro.getVertexGroups(), live.getVertexGroups());
	}

	private static short[] sorted(short[] colors)
	{
		short[] copy = colors.clone();
		Arrays.sort(copy);
		return copy;
	}
}
