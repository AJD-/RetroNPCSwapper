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

import com.retronpcswapper.RetroNpcData;
import com.retronpcswapper.RetroNpcMapping;
import java.io.File;
import java.util.Arrays;
import java.util.Map;
import net.runelite.cache.IndexType;
import net.runelite.cache.definitions.FrameDefinition;
import net.runelite.cache.definitions.ModelDefinition;
import net.runelite.cache.definitions.SequenceDefinition;
import net.runelite.cache.definitions.loaders.ModelLoader;
import net.runelite.cache.fs.Archive;
import net.runelite.cache.fs.Store;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.junit.Assume.assumeTrue;

/** The September 2006 cache (build 427): the looks that were gone again by December. */
public class RetroSep2006CacheTest
{
	private static final File SEP_2006_DIR = new File("retrocache/sep2006cache");

	// def, name, archetype
	private static final Object[][] DEFINITIONS = {
		{4345, "Albino bat", RetroNpcMapping.ALBINO_BAT},
		{3672, "Ram", RetroNpcMapping.RAM_SHEARED},
		{3673, "Ram", RetroNpcMapping.RAM_WOOLLY},
		{3645, "Angry bear", RetroNpcMapping.ANGRY_BEAR},
		{3664, "Angry bear", RetroNpcMapping.ANGRY_BEAR},
		{3647, "Angry giant rat", RetroNpcMapping.ANGRY_GIANT_RAT},
		{3662, "Angry giant rat", RetroNpcMapping.ANGRY_GIANT_RAT},
		{4252, "Macaroni Penguin", RetroNpcMapping.MACARONI_PENGUIN}};

	private static final int[] MESHES = {2941, 14322, 3784, 2966, 2959, 14288, 15292};

	private Retro2006CacheReader reader;

	@Before
	public void open()
	{
		assumeTrue("Sep-2006 cache not present at " + SEP_2006_DIR, SEP_2006_DIR.isDirectory());
		reader = Retro2006CacheReader.open(SEP_2006_DIR);
		assertNotNull("could not open the Sep-2006 cache at " + SEP_2006_DIR, reader);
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
	public void testArchetypesAreTheirSep2006Definitions()
	{
		Map<Integer, RetroNpcDefinition> defs = reader.npcDefinitions();
		assertEquals(4863, defs.size());

		for (Object[] row : DEFINITIONS)
		{
			RetroNpcDefinition def = defs.get((int) row[0]);
			RetroNpcData data = (RetroNpcData) row[2];
			String label = def.getId() + " " + def.getName();
			assertEquals(row[1], def.getName());
			assertArrayEquals(label, def.getModels(), data.getRetroModelIds());
			assertArrayEquals(label, orEmpty(def.getOriginalColors()), data.getOriginalColors());
			assertArrayEquals(label, orEmpty(def.getReplacementColors()), data.getReplacementColors());
			assertEquals(label, def.getStanceAnimation(), data.getIdleAnimationId());
			assertEquals(label, def.getWalkAnimation(), data.getWalkAnimationId());
			assertEquals(label, def.getScaleXZ(), data.getScaleXZ());
			assertEquals(label, def.getScaleY(), data.getScaleY());
		}
	}

	/** Every mesh those definitions name is still in the live cache, which is why none is bundled. */
	@Test
	public void testTheMeshesAreIdenticalInLive() throws Exception
	{
		File liveDir = RetroAssetGenerator.resolveLiveCacheDir();
		assumeTrue("live cache not found", liveDir != null);

		try (Store store = new Store(liveDir))
		{
			store.load();
			for (int id : MESHES)
			{
				Archive archive = store.getIndex(IndexType.MODELS).getArchive(id);
				assertNotNull("live archive " + id, archive);
				ModelDefinition live =
					new ModelLoader().load(id, archive.decompress(store.getStorage().loadArchive(archive)));
				ModelDefinition retro = reader.model(id);
				assertNotNull("Sep-2006 model " + id, retro);
				assertArrayEquals("x " + id, retro.vertexX, live.vertexX);
				assertArrayEquals("y " + id, retro.vertexY, live.vertexY);
				assertArrayEquals("z " + id, retro.vertexZ, live.vertexZ);
				assertArrayEquals("face a " + id, retro.faceIndices1, live.faceIndices1);
				assertArrayEquals("face b " + id, retro.faceIndices2, live.faceIndices2);
				assertArrayEquals("face c " + id, retro.faceIndices3, live.faceIndices3);
				assertArrayEquals("colours " + id, retro.faceColors, live.faceColors);
				assertArrayEquals("rig " + id, retro.getVertexGroups(), live.getVertexGroups());
			}
		}
	}

	/** MACARONI_PENGUIN_WALK and _READY: nothing live plays them, but they hold the 2006 frames. */
	@Test
	public void testTheMacaroniPenguinClipsAreIdenticalInLive() throws Exception
	{
		File liveDir = RetroAssetGenerator.resolveLiveCacheDir();
		assumeTrue("live cache not found", liveDir != null);

		try (Store live = new Store(liveDir); Store old = new Store(SEP_2006_DIR))
		{
			live.load();
			old.load();
			Map<Integer, byte[]> oldSeqs = ChompyBirdClipsTest.seqFiles(old);
			for (int seq : new int[]{4137, 4138})
			{
				int[][] parsed = Retro2006CacheReader.parseSequence(oldSeqs.get(seq));
				SequenceDefinition now = RetroAssetGenerator.loadSequence(live, seq);
				FrameDefinition[] thenFrames = ChompyBirdClipsTest.loadFrames(old, parsed[0]);
				FrameDefinition[] nowFrames = ChompyBirdClipsTest.loadFrames(live, now.frameIDs);
				assertEquals("frames " + seq, thenFrames.length, nowFrames.length);
				for (int i = 0; i < thenFrames.length; i++)
				{
					assertTrue(seq + " frame " + i, ChompyBirdClipsTest.sameFrame(thenFrames[i], nowFrames[i]));
				}
				assertArrayEquals("lengths " + seq, parsed[1], now.frameLengths);
			}
		}
	}

	private static short[] orEmpty(short[] colors)
	{
		return colors == null ? new short[0] : Arrays.copyOf(colors, colors.length);
	}
}
