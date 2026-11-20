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

import com.retronpcswapper.inject.RetroClip;
import com.retronpcswapper.inject.RetroMesh;
import com.retronpcswapper.inject.RetroMeshMerger;
import com.retronpcswapper.inject.RetroRig;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import net.runelite.api.gameval.AnimationID;
import net.runelite.cache.IndexType;
import net.runelite.cache.definitions.FrameDefinition;
import net.runelite.cache.definitions.FramemapDefinition;
import net.runelite.cache.definitions.ModelDefinition;
import net.runelite.cache.definitions.SequenceDefinition;
import net.runelite.cache.definitions.loaders.FrameLoader;
import net.runelite.cache.definitions.loaders.FramemapLoader;
import net.runelite.cache.fs.Archive;
import net.runelite.cache.fs.FSFile;
import net.runelite.cache.fs.Store;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.junit.Assume.assumeTrue;

/** Chompy bird (Feb-2005) and Jubbly bird (Dec-2006) clip measurements. */
public class ChompyBirdClipsTest
{
	private static final File FEB_DIR = new File("retrocache/2005cache");
	private static final int NO_BONE = 255;
	private static final int CHOMPY_MESH = 3445;
	private static final int JUBBLY_MESH = 13435;
	/** Index 2 archive 12 of the 2006 cache. */
	private static final int SEQ_ARCHIVE = 12;
	private static final int CHOMPY_RIG = 100_228;
	/** The same skeleton in the 2006 and live caches. */
	private static final int BIRD_FRAMEMAP = 382;

	// seq, rig, frames, ops, coverage % on merged 3445
	private static final int[][] CHOMPY_TABLE = {
		{1005, 100_233, 1, 2, 2}, {1006, 100_233, 1, 2, 2},
		{1007, CHOMPY_RIG, 8, 220, 59}, {1008, CHOMPY_RIG, 5, 114, 56},
		{1009, CHOMPY_RIG, 14, 314, 56}, {1010, CHOMPY_RIG, 1, 9, 13},
		{1011, CHOMPY_RIG, 9, 248, 59}, {1012, CHOMPY_RIG, 4, 109, 59},
		{1013, CHOMPY_RIG, 2, 18, 13}, {1014, CHOMPY_RIG, 13, 391, 59},
		{1015, CHOMPY_RIG, 12, 275, 51}};

	@Test
	public void testChompy2005ClipRoles()
	{
		RetroCacheReader retro = openFeb();
		try
		{
			RetroFrameIndex frames = RetroFrameDecoder.decodeAll(retro);
			Map<Integer, RetroSeqDefinition> seqs = RetroAssetGenerator.decodeRetroSequences(retro);
			RetroMesh mesh = mergedMesh(CHOMPY_MESH, RetroAssetGenerator.decodeRetroModel(retro, CHOMPY_MESH));
			Set<Integer> meshGroups = groupsUsedBy(mesh);
			assertEquals("3445 groups, 255 included", 37, meshGroups.size());
			RetroFrameDefinition corpse = frameOf(frames, seqs.get(1010), 0);

			for (int[] row : CHOMPY_TABLE)
			{
				RetroSeqDefinition seq = seqs.get(row[0]);
				int[] ids = seq.getFrameIds();
				int ops = 0;
				int landed = 0;
				Set<Integer> moved = new HashSet<>();
				for (int frameId : ids)
				{
					RetroFramemapDefinition rig = frames.getFramemapForFrame(frameId);
					assertEquals("seq " + row[0] + " rig", row[1], rig.getId());
					for (int t : frames.getFrame(frameId).getIndexFrameIds())
					{
						ops++;
						int hit = firstHit(rig.getGroups()[t], meshGroups);
						if (hit >= 0)
						{
							landed++;
							moved.add(hit);
						}
					}
				}
				boolean endsOnCorpse = samePose(frameOf(frames, seq, ids.length - 1), corpse);
				System.out.println("seq " + row[0] + ": rig " + row[1] + " frames " + ids.length + " ops " + ops
					+ " reach " + landed * 100 / ops + "% coverage " + moved.size() * 100 / meshGroups.size()
					+ "% (" + moved.size() + "/" + meshGroups.size() + ") endsOn1010 " + endsOnCorpse
					+ " lengths " + Arrays.toString(seq.getFrameLengths()));
				assertEquals("seq " + row[0] + " frames", row[2], ids.length);
				assertEquals("seq " + row[0] + " ops", row[3], ops);
				assertEquals("seq " + row[0] + " reach", ops, landed);
				assertEquals("seq " + row[0] + " coverage", row[4], moved.size() * 100 / meshGroups.size());
				assertEquals("seq " + row[0] + " ends on the corpse",
					row[0] == 1009 || row[0] == 1010 || row[0] == 1013, endsOnCorpse);
			}

			// Death: 13 distinct frames into the corpse, then the dead stance's own hold
			RetroSeqDefinition death = seqs.get(1009);
			for (int i = 1; i < death.getFrameIds().length; i++)
			{
				assertFalse("1009 frame " + i, samePose(frameOf(frames, death, i - 1), frameOf(frames, death, i)));
			}
			assertEquals(14464, death.getFrameLengths()[13]);
			assertEquals(14464, seqs.get(1010).getFrameLengths()[0]);

			// 1013 is the corpse twice: a hold, not a fall
			assertTrue(samePose(frameOf(frames, seqs.get(1013), 0), corpse));
			assertTrue(samePose(frameOf(frames, seqs.get(1013), 1), corpse));

			// Defend recoils out of the ready pose
			assertTrue(samePose(frameOf(frames, seqs.get(1012), 0), frameOf(frames, seqs.get(1008), 0)));

			// Fly down lands in the ready cycle; fly up climbs and holds
			assertArrayEquals(new int[]{-298, -260, -223, -185, -148, -110, -73, -35, 2, 15, 8, 2, 0},
				rootDy(frames, seqs.get(1014)));
			assertTrue(samePose(frameOf(frames, seqs.get(1014), 11), frameOf(frames, seqs.get(1008), 3)));
			assertTrue(samePose(frameOf(frames, seqs.get(1014), 12), frameOf(frames, seqs.get(1008), 4)));
			assertArrayEquals(new int[]{0, 4, 8, 4, 0, -13, -25, -37, -61, -109, -157, -206},
				rootDy(frames, seqs.get(1015)));
			assertEquals(20000, seqs.get(1015).getFrameLengths()[11]);
		}
		finally
		{
			retro.close();
		}
	}

	/** 1009 keyed under the modern death plays its 14 frames once, then holds the corpse. */
	@Test
	public void testChompyDeathPlaysOnceAndHolds() throws Exception
	{
		File liveDir = RetroAssetGenerator.resolveLiveCacheDir();
		assumeTrue("live cache not found", liveDir != null);
		RetroCacheReader retro = openFeb();
		try (Store store = new Store(liveDir))
		{
			store.load();
			RetroFrameIndex frames = RetroFrameDecoder.decodeAll(retro);
			Map<Integer, RetroSeqDefinition> seqs = RetroAssetGenerator.decodeRetroSequences(retro);
			RetroClip clip = RetroAssetGenerator.buildRetroClip(store, AnimationID.CHOMPY_UPDATE_DEATH, 1009,
				frames, seqs, new LinkedHashMap<>());
			assertNotNull(clip);
			assertEquals(16, clip.getFrameCount());
			for (int i = 1; i < 14; i++)
			{
				assertFalse("frame " + i, samePose(clip, i - 1, i));
			}
			for (int i = 14; i < clip.getFrameCount(); i++)
			{
				assertTrue("frame " + i + " holds", samePose(clip, 13, i));
			}
		}
		finally
		{
			retro.close();
		}
	}

	/** Both meshes keep three vertices on 255, a face island under the body: nothing to bind. */
	@Test
	public void testNoBoneVerticesAreAStaticIsland()
	{
		RetroCacheReader retro = openFeb();
		Retro2006CacheReader reader = open2006();
		try
		{
			ModelDefinition chompy = RetroAssetGenerator.decodeRetroModel(retro, CHOMPY_MESH);
			ModelDefinition jubbly = reader.model(JUBBLY_MESH);
			assertNoBoneIsland(chompy, new int[]{159, 160, 161});
			assertNoBoneIsland(jubbly, new int[]{190, 191, 192});

			// Same rig ids on both birds
			chompy.computeAnimationTables();
			jubbly.computeAnimationTables();
			assertEquals(groupsUsedBy(chompy.getVertexGroups()), groupsUsedBy(jubbly.getVertexGroups()));
		}
		finally
		{
			retro.close();
			reader.close();
		}
	}

	/** Chompy and Jubbly share 382 in 2006; live keeps 1011 and 3463-3466 on it, frame for frame. */
	@Test
	public void testJubblyClipsAreLiveAndIdenticalTo2006() throws Exception
	{
		File liveDir = RetroAssetGenerator.resolveLiveCacheDir();
		assumeTrue("live cache not found", liveDir != null);
		File dir2006 = Retro2006CacheReader.resolveDir();
		assumeTrue("2006 cache not present at " + dir2006, dir2006.isDirectory());
		try (Store live = new Store(liveDir); Store old = new Store(dir2006))
		{
			live.load();
			old.load();
			Map<Integer, byte[]> oldSeqs = seqFiles(old);

			// Every 2006 seq on the bird framemap
			Map<Integer, Integer> groupRig = new HashMap<>();
			Set<Integer> onRig = new TreeSet<>();
			for (Map.Entry<Integer, byte[]> e : oldSeqs.entrySet())
			{
				int[][] parsed = Retro2006CacheReader.parseSequence(e.getValue());
				if (parsed != null && parsed[0].length > 0 && framemapOf(old, parsed[0][0], groupRig) == BIRD_FRAMEMAP)
				{
					onRig.add(e.getKey());
				}
			}
			assertEquals(new TreeSet<>(Arrays.asList(1007, 1008, 1009, 1010, 1011, 1012, 1013, 1014, 1015,
				3463, 3464, 3465, 3466, 3467, 3468)), onRig);

			// seq, 2006 frames, live frames, live framemap, frame-identical
			int[][] rows = {
				{1011, 9, 9, BIRD_FRAMEMAP, 1},
				{AnimationID._100_JUBBLY_READY, 42, 42, BIRD_FRAMEMAP, 1},
				{AnimationID._100_JUBBLY_WALK, 12, 12, BIRD_FRAMEMAP, 1},
				{AnimationID._100_JUBBLY_DEFEND, 6, 6, BIRD_FRAMEMAP, 1},
				{AnimationID._100_JUBBLY_DEATH, 18, 18, BIRD_FRAMEMAP, 1},
				{AnimationID.SEAGULL_ATTACK, 1, 11, 1539, 0},
				{AnimationID.DUCK_REWORK_DEATH, 41, 31, 1539, 0}};
			for (int[] row : rows)
			{
				FrameDefinition[] then = loadFrames(old, Retro2006CacheReader.parseSequence(oldSeqs.get(row[0]))[0]);
				FrameDefinition[] now = loadFrames(live, RetroAssetGenerator.loadSequence(live, row[0]).frameIDs);
				assertEquals("2006 " + row[0], row[1], then.length);
				assertEquals("live " + row[0], row[2], now.length);
				assertEquals("live " + row[0] + " framemap", row[3], now[0].framemap.id);
				if (row[4] == 1)
				{
					for (int i = 0; i < then.length; i++)
					{
						assertTrue(row[0] + " frame " + i, sameFrame(then[i], now[i]));
					}
					assertArrayEquals(Retro2006CacheReader.parseSequence(oldSeqs.get(row[0]))[1],
						RetroAssetGenerator.loadSequence(live, row[0]).frameLengths);
				}
			}

			// The 2006 dead stance is the death's last frame, but live 3466 does not hold it
			FrameDefinition corpse = loadFrames(old,
				Retro2006CacheReader.parseSequence(oldSeqs.get(AnimationID.SEAGULL_ATTACK))[0])[0];
			SequenceDefinition death = RetroAssetGenerator.loadSequence(live, AnimationID._100_JUBBLY_DEATH);
			FrameDefinition[] deathFrames = loadFrames(live, death.frameIDs);
			assertTrue(sameFrame(deathFrames[17], corpse));
			for (int i = 0; i < 17; i++)
			{
				assertFalse("3466 frame " + i, sameFrame(deathFrames[i], corpse));
			}
			assertEquals(7, death.frameLengths[17]);
			assertEquals(-1, death.frameStep);
			System.out.println("live 3466 frameStep " + death.frameStep + " maxLoops " + death.maxLoops
				+ " replyMode " + death.replyMode);

			// 3466 opens on the chompy death's first five frames
			FrameDefinition[] chompyDeath = loadFrames(old, Retro2006CacheReader.parseSequence(oldSeqs.get(1009))[0]);
			for (int i = 0; i < 5; i++)
			{
				assertTrue("3466 frame " + i, sameFrame(deathFrames[i], chompyDeath[i]));
			}
			assertFalse(sameFrame(deathFrames[5], chompyDeath[5]));
		}
	}

	// live key, 2006 seq
	private static final int[][] JUBBLY_CLIPS = {
		{AnimationID.JUBBLY_UPDATE_READY_AND_EXTRA, 3463}, {AnimationID.JUBBLY_UPDATE_WALK, 3464},
		{AnimationID.JUBBLY_UPDATE_DEFEND, 3465}, {AnimationID.JUBBLY_UPDATE_DEATH, 3466},
		{AnimationID.JUBBLY_UPDATE_ATTACK, 1011}, {AnimationID.JUBBLY_UPDATE_PERMADEATH, 3467},
		{AnimationID.JUBBLY_UPDATE_FLY_DOWN, 1014}, {AnimationID.JUBBLY_UPDATE_FLY_UP, 1015}};

	/** Which 2006 frame fills each live slot, parallel to {@link #JUBBLY_CLIPS}. */
	private static final int[][] JUBBLY_RESAMPLE = {
		{0, 1, 2, 2, 3, 4, 5, 6, 6, 7, 8, 9, 10, 10, 11, 12, 13, 14, 14, 15, 16, 17, 18, 18, 19, 20,
			21, 22, 23, 24, 25, 26, 28, 30, 32, 33, 35, 37, 39, 41},
		{0, 1, 1, 2, 3, 4, 4, 5, 6, 7, 7, 8, 9, 10, 10, 11},
		{0, 1, 1, 2, 3, 3, 3, 4, 4, 5},
		// The live death holds its last slot, so the corpse takes it
		{0, 1, 3, 5, 5, 6, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17},
		{0, 1, 2, 3, 4, 4, 5, 5, 5, 7, 7, 7, 8},
		{0, 0},
		{0, 1, 1, 2, 2, 3, 3, 4, 4, 5, 5, 5, 6, 6, 6, 7, 7, 7, 7, 8, 8, 8, 9, 9, 9, 9, 9, 10, 10, 10, 10, 11,
			11, 12, 12, 12, 12, 12, 12, 12, 12},
		{0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 11, 11, 11, 11, 11, 11, 11, 11, 11, 11, 11, 11, 11, 11, 11,
			11, 11, 11, 11, 11, 11, 11, 11, 11, 11, 11, 11, 11, 11, 11, 11}};

	/** The 2006 clip path: modern loaders, rig 300382, and the resample onto the live jubbly ids. */
	@Test
	public void testJubblyClipsComeThroughThe2006Path() throws Exception
	{
		File liveDir = RetroAssetGenerator.resolveLiveCacheDir();
		assumeTrue("live cache not found", liveDir != null);
		Retro2006CacheReader reader = open2006();
		try (Store live = new Store(liveDir))
		{
			live.load();
			Map<Integer, RetroSeqDefinition> seqs = reader.sequences();
			List<RetroSeqDefinition> wanted = new ArrayList<>();
			for (int[] row : JUBBLY_CLIPS)
			{
				wanted.add(seqs.get(row[1]));
			}
			RetroFrameIndex frames = reader.frames(wanted);

			// One framemap, the live 382 under its own id
			assertEquals(1, frames.getGroups().size());
			RetroFramemapDefinition rig = frames.getGroups().iterator().next().getFramemap();
			assertEquals(RetroFrameDecoder.RETRO_2006_RIG_ID_BASE + BIRD_FRAMEMAP, rig.getId());
			Map<Integer, RetroRig> liveRigs = new LinkedHashMap<>();
			RetroClip oracle = RetroAssetGenerator.buildClip(live, 1011, liveRigs);
			RetroRig liveRig = liveRigs.get(BIRD_FRAMEMAP);
			for (int t = 0; t < rig.getLength(); t++)
			{
				assertEquals(liveRig.getType(t), rig.getTypes()[t]);
				assertArrayEquals(liveRig.getGroups(t), rig.getGroups()[t]);
			}
			assertEquals(liveRig.getTransformCount(), rig.getLength());

			// Live-intact clips decode op for op like the live path
			for (int seq : new int[]{1011, AnimationID._100_JUBBLY_READY, AnimationID._100_JUBBLY_WALK,
				AnimationID._100_JUBBLY_DEFEND, AnimationID._100_JUBBLY_DEATH})
			{
				oracle = RetroAssetGenerator.buildClip(live, seq, liveRigs);
				int[] ids = seqs.get(seq).getFrameIds();
				assertEquals(oracle.getFrameCount(), ids.length);
				for (int f = 0; f < ids.length; f++)
				{
					RetroFrameDefinition frame = frames.getFrame(ids[f]);
					assertEquals(seq + " frame " + f, oracle.getOpCount(f), frame.getIndexFrameIds().length);
					for (int op = 0; op < oracle.getOpCount(f); op++)
					{
						assertEquals(oracle.getTransform(f, op), frame.getIndexFrameIds()[op]);
						assertEquals(oracle.getDx(f, op), frame.getTranslatorX()[op]);
						assertEquals(oracle.getDy(f, op), frame.getTranslatorY()[op]);
						assertEquals(oracle.getDz(f, op), frame.getTranslatorZ()[op]);
					}
				}
			}

			for (int i = 0; i < JUBBLY_CLIPS.length; i++)
			{
				int[] row = JUBBLY_CLIPS[i];
				RetroSeqDefinition old = seqs.get(row[1]);
				SequenceDefinition now = RetroAssetGenerator.loadSequence(live, row[0]);
				int[] map = RetroAssetGenerator.resample(now.frameLengths, old.getFrameLengths(),
					now.frameIDs.length, old.getFrameIds().length);
				System.out.println(row[0] + " <- 2006 " + row[1] + " lengths " + Arrays.toString(old.getFrameLengths())
					+ " live " + Arrays.toString(now.frameLengths) + " map " + Arrays.toString(map));
				assertArrayEquals("clip " + row[0], JUBBLY_RESAMPLE[i], map);

				RetroClip clip = RetroAssetGenerator.buildRetroClip(live, row[0], row[1], frames, seqs,
					new LinkedHashMap<>());
				assertEquals(rig.getId(), clip.getRigId());
				assertEquals(now.frameIDs.length, clip.getFrameCount());
			}
		}
		finally
		{
			reader.close();
		}
	}

	/** Live 1011 and 3463-3466 on 13435, with the 2006 rig's reach. */
	@Test
	public void testJubblyClipsReachTheJubblyMesh() throws Exception
	{
		File liveDir = RetroAssetGenerator.resolveLiveCacheDir();
		assumeTrue("live cache not found", liveDir != null);
		Retro2006CacheReader reader = open2006();
		try (Store live = new Store(liveDir))
		{
			live.load();
			RetroMesh mesh = mergedMesh(JUBBLY_MESH, reader.model(JUBBLY_MESH));
			Set<Integer> meshGroups = groupsUsedBy(mesh);
			assertEquals("13435 groups, 255 included", 37, meshGroups.size());

			// seq, coverage %
			int[][] rows = {{1011, 59}, {AnimationID._100_JUBBLY_READY, 56}, {AnimationID._100_JUBBLY_WALK, 56},
				{AnimationID._100_JUBBLY_DEFEND, 54}, {AnimationID._100_JUBBLY_DEATH, 56}};
			Map<Integer, RetroRig> rigs = new LinkedHashMap<>();
			for (int[] row : rows)
			{
				RetroClip clip = RetroAssetGenerator.buildClip(live, row[0], rigs);
				RetroRig rig = rigs.get(clip.getRigId());
				assertEquals(BIRD_FRAMEMAP, rig.getId());
				int ops = 0;
				int landed = 0;
				Set<Integer> moved = new HashSet<>();
				for (int f = 0; f < clip.getFrameCount(); f++)
				{
					for (int op = 0; op < clip.getOpCount(f); op++)
					{
						ops++;
						int hit = firstHit(rig.getGroups(clip.getTransform(f, op)), meshGroups);
						if (hit >= 0)
						{
							landed++;
							moved.add(hit);
						}
					}
				}
				System.out.println("live " + row[0] + " on " + JUBBLY_MESH + ": ops " + ops + " reach "
					+ landed * 100 / ops + "% coverage " + moved.size() * 100 / meshGroups.size()
					+ "% (" + moved.size() + "/" + meshGroups.size() + ")");
				assertEquals("seq " + row[0] + " reach", ops, landed);
				assertEquals("seq " + row[0] + " coverage", row[1], moved.size() * 100 / meshGroups.size());
			}
		}
		finally
		{
			reader.close();
		}
	}

	private static void assertNoBoneIsland(ModelDefinition model, int[] expected)
	{
		model.computeAnimationTables();
		int[][] groups = model.getVertexGroups();
		assertArrayEquals("mesh " + model.id + " on 255", expected, groups[NO_BONE]);
		Set<Integer> stray = new HashSet<>();
		for (int v : expected)
		{
			stray.add(v);
		}
		int island = 0;
		for (int f = 0; f < model.faceCount; f++)
		{
			int n = (stray.contains(model.faceIndices1[f]) ? 1 : 0) + (stray.contains(model.faceIndices2[f]) ? 1 : 0)
				+ (stray.contains(model.faceIndices3[f]) ? 1 : 0);
			assertTrue("mesh " + model.id + " face " + f + " mixes 255 with a bone", n == 0 || n == 3);
			island += n == 3 ? 1 : 0;
		}
		assertEquals("mesh " + model.id + " island faces", 1, island);
		assertSame(groups, RetroAssetGenerator.bindStrayVertices(model.id, groups,
			model.faceIndices1, model.faceIndices2, model.faceIndices3));
	}

	private static RetroCacheReader openFeb()
	{
		assumeTrue("2005 cache not present at " + FEB_DIR, FEB_DIR.exists());
		RetroCacheReader retro = new RetroCacheReader(FEB_DIR);
		assertTrue("could not open the 2005 cache", retro.init());
		return retro;
	}

	private static Retro2006CacheReader open2006()
	{
		File dir = Retro2006CacheReader.resolveDir();
		assumeTrue("2006 cache not present at " + dir, dir.isDirectory());
		Retro2006CacheReader reader = Retro2006CacheReader.open(dir);
		assertNotNull("could not open the 2006 cache at " + dir, reader);
		return reader;
	}

	private static RetroMesh mergedMesh(int id, ModelDefinition model)
	{
		List<RetroMesh> parts = new ArrayList<>(Collections.singletonList(RetroAssetGenerator.toMeshForTest(id, model)));
		return RetroMeshMerger.merge(id, parts);
	}

	private static int firstHit(int[] transformGroups, Set<Integer> meshGroups)
	{
		for (int g : transformGroups)
		{
			if (meshGroups.contains(g))
			{
				return g;
			}
		}
		return -1;
	}

	private static Set<Integer> groupsUsedBy(RetroMesh mesh)
	{
		return groupsUsedBy(mesh.getVertexGroups());
	}

	private static Set<Integer> groupsUsedBy(int[][] groups)
	{
		Set<Integer> used = new TreeSet<>();
		for (int g = 0; groups != null && g < groups.length; g++)
		{
			if (groups[g] != null && groups[g].length > 0)
			{
				used.add(g);
			}
		}
		return used;
	}

	private static RetroFrameDefinition frameOf(RetroFrameIndex frames, RetroSeqDefinition seq, int index)
	{
		return frames.getFrame(seq.getFrameIds()[index]);
	}

	/** Translation y of transform 1, the root. */
	private static int[] rootDy(RetroFrameIndex frames, RetroSeqDefinition seq)
	{
		int[] dy = new int[seq.getFrameIds().length];
		for (int i = 0; i < dy.length; i++)
		{
			RetroFrameDefinition f = frameOf(frames, seq, i);
			for (int op = 0; op < f.getIndexFrameIds().length; op++)
			{
				if (f.getIndexFrameIds()[op] == 1)
				{
					dy[i] = f.getTranslatorY()[op];
				}
			}
		}
		return dy;
	}

	private static boolean samePose(RetroFrameDefinition a, RetroFrameDefinition b)
	{
		return Arrays.equals(a.getIndexFrameIds(), b.getIndexFrameIds())
			&& Arrays.equals(a.getTranslatorX(), b.getTranslatorX())
			&& Arrays.equals(a.getTranslatorY(), b.getTranslatorY())
			&& Arrays.equals(a.getTranslatorZ(), b.getTranslatorZ());
	}

	private static boolean samePose(RetroClip clip, int a, int b)
	{
		if (clip.getOpCount(a) != clip.getOpCount(b))
		{
			return false;
		}
		for (int op = 0; op < clip.getOpCount(a); op++)
		{
			if (clip.getTransform(a, op) != clip.getTransform(b, op) || clip.getDx(a, op) != clip.getDx(b, op)
				|| clip.getDy(a, op) != clip.getDy(b, op) || clip.getDz(a, op) != clip.getDz(b, op))
			{
				return false;
			}
		}
		return true;
	}

	private static boolean sameFrame(FrameDefinition a, FrameDefinition b)
	{
		return Arrays.equals(a.framemap.types, b.framemap.types)
			&& Arrays.deepEquals(a.framemap.frameMaps, b.framemap.frameMaps)
			&& Arrays.equals(a.indexFrameIds, b.indexFrameIds)
			&& Arrays.equals(a.translator_x, b.translator_x)
			&& Arrays.equals(a.translator_y, b.translator_y)
			&& Arrays.equals(a.translator_z, b.translator_z);
	}

	private static Map<Integer, byte[]> seqFiles(Store store) throws IOException
	{
		Map<Integer, byte[]> files = new HashMap<>();
		Archive archive = store.getIndex(IndexType.CONFIGS).getArchive(SEQ_ARCHIVE);
		for (FSFile file : archive.getFiles(store.getStorage().loadArchive(archive)).getFiles())
		{
			files.put(file.getFileId(), file.getContents());
		}
		return files;
	}

	private static int framemapOf(Store store, int packed, Map<Integer, Integer> groupRig) throws IOException
	{
		int group = packed >> 16;
		Integer cached = groupRig.get(group);
		if (cached == null)
		{
			byte[] data = RetroAssetGenerator.loadFile(store, IndexType.ANIMATIONS, group, packed & 0xFFFF);
			cached = data == null || data.length < 2 ? -1 : ((data[0] & 0xFF) << 8) | (data[1] & 0xFF);
			groupRig.put(group, cached);
		}
		return cached;
	}

	private static FrameDefinition[] loadFrames(Store store, int[] packed) throws IOException
	{
		FrameDefinition[] out = new FrameDefinition[packed.length];
		for (int i = 0; i < packed.length; i++)
		{
			byte[] data = RetroAssetGenerator.loadFile(store, IndexType.ANIMATIONS, packed[i] >> 16, packed[i] & 0xFFFF);
			int id = ((data[0] & 0xFF) << 8) | (data[1] & 0xFF);
			FramemapDefinition framemap = new FramemapLoader().load(id,
				RetroAssetGenerator.loadFile(store, IndexType.SKELETONS, id, 0));
			out[i] = new FrameLoader().load(framemap, packed[i] & 0xFFFF, data);
		}
		return out;
	}
}
