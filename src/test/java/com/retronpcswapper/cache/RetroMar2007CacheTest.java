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
import net.runelite.cache.definitions.ModelDefinition;
import net.runelite.cache.definitions.loaders.ModelLoader;
import net.runelite.cache.fs.Archive;
import net.runelite.cache.fs.Store;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.junit.Assume.assumeTrue;

/** The March 2007 cache (build 451): the Tower of Life creatures before their rework. */
public class RetroMar2007CacheTest
{
	private static final File MAR_2007_DIR = new File("retrocache/mar2007cache");

	// def, name, archetype
	private static final Object[][] DEFINITIONS = {
		{5595, "Swordchick", RetroNpcMapping.at2005Size(RetroNpcMapping.SWORDCHICK)},
		{5596, "Jubster", RetroNpcMapping.JUBSTER},
		{5603, "Unicow", RetroNpcMapping.UNICOW}};

	private static final int[] MESHES = {22628, 22629, 22632};

	private Retro2006CacheReader reader;

	@Before
	public void open()
	{
		assumeTrue("Mar-2007 cache not present at " + MAR_2007_DIR, MAR_2007_DIR.isDirectory());
		reader = Retro2006CacheReader.open(MAR_2007_DIR);
		assertNotNull("could not open the Mar-2007 cache at " + MAR_2007_DIR, reader);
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
	public void testArchetypesAreTheirMar2007Definitions()
	{
		Map<Integer, RetroNpcDefinition> defs = reader.npcDefinitions();
		assertEquals(5640, defs.size());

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
				assertNotNull("Mar-2007 model " + id, retro);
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

	private static short[] orEmpty(short[] colors)
	{
		return colors == null ? new short[0] : Arrays.copyOf(colors, colors.length);
	}
}
