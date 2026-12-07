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

import com.google.inject.Guice;
import com.retronpcswapper.chathead.RetroHead;
import com.retronpcswapper.inject.RetroAssetBundle;
import com.retronpcswapper.inject.RetroLighter;
import com.retronpcswapper.inject.RetroClip;
import com.retronpcswapper.inject.RetroMesh;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import net.runelite.api.Client;
import net.runelite.api.Model;
import net.runelite.api.ModelData;
import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class RetroModelCacheTest
{
	private static final int NPC_ID = 3;
	private static final int MODEL_ID = 2951;
	private static final int HEAD_ID = 142;

	private Client client;
	private RetroModelCache cache;
	private RetroNpcData data;

	@Before
	public void setUp()
	{
		client = mock(Client.class);
		ModelData part = mock(ModelData.class);
		when(part.light()).thenAnswer(invocation -> mock(Model.class));
		when(client.loadModelData(MODEL_ID)).thenReturn(part);
		cache = Guice.createInjector(binder -> binder.bind(Client.class).toInstance(client))
			.getInstance(RetroModelCache.class);
		data = RetroNpcData.builder()
			.category(RetroNpcCategory.GOBLINS)
			.retroModelIds(new int[]{MODEL_ID})
			.chathead(HEAD_ID)
			.build();
		RetroMesh head = new RetroMesh(HEAD_ID, 0,
			new float[]{-64f, 64f, 0f}, new float[]{64f, 64f, -64f}, new float[]{0f, 0f, 0f},
			new int[]{0}, new int[]{1}, new int[]{2},
			new short[]{(short) 0x3A05}, null, null, null, null,
			null, null, null, null,
			null);
		cache.setBundle(new RetroAssetBundle(Collections.singletonMap(HEAD_ID, head),
			Collections.emptyMap(), Collections.emptyMap()));
	}

	@Test
	public void testChangingTheGoblinEraRebuildsBuiltModels()
	{
		assertTrue(cache.ensureBuilt(NPC_ID, data));
		assertTrue(cache.ensureBuilt(NPC_ID, data));
		verify(client, times(1)).loadModelData(MODEL_ID);

		cache.setGoblinEra(GoblinEra.RETRO_2006);
		assertTrue(cache.ensureBuilt(NPC_ID, data));
		verify(client, times(2)).loadModelData(MODEL_ID);
	}

	@Test
	public void testSettingTheSameGoblinEraKeepsBuiltModels()
	{
		cache.setGoblinEra(GoblinEra.RETRO_2005);
		assertTrue(cache.ensureBuilt(NPC_ID, data));

		cache.setGoblinEra(GoblinEra.RETRO_2005);
		assertTrue(cache.ensureBuilt(NPC_ID, data));
		verify(client, times(1)).loadModelData(MODEL_ID);
	}

	@Test
	public void testChangingTheGoblinEraRebuildsChatheads()
	{
		RetroHead head = cache.headFor(NPC_ID, data);
		assertNotNull(head);
		assertSame(head, cache.headFor(NPC_ID, data));

		cache.setGoblinEra(GoblinEra.RETRO_2006);
		assertNotSame(head, cache.headFor(NPC_ID, data));
	}

	/** Only an NPC actually built from the bundle draws a clip the bundle holds. */
	@Test
	public void testOnlyAnInjectedNpcDrawsABundledClip()
	{
		int clipId = 5559;
		int stanceId = 1928;
		int foreignId = 2303;
		RetroNpcData mummy = RetroNpcData.builder()
			.category(RetroNpcCategory.MUMMIES)
			.retroModelIds(new int[]{MODEL_ID})
			.build();
		RetroMesh body = new RetroMesh(MODEL_ID, 0,
			new float[]{-64f, 64f, 0f}, new float[]{64f, 64f, -64f}, new float[]{0f, 0f, 0f},
			new int[]{0}, new int[]{1}, new int[]{2},
			new short[]{(short) 0x3A05}, null, null, null, null,
			null, null, null, null,
			null);
		Map<Integer, RetroClip> clips = new HashMap<>();
		clips.put(clipId, emptyClip(clipId, 469));
		clips.put(stanceId, emptyClip(stanceId, 469));
		clips.put(foreignId, emptyClip(foreignId, 282));
		cache.setBundle(new RetroAssetBundle(Collections.singletonMap(MODEL_ID, body),
			Collections.emptyMap(), clips));

		// Cache-backed with the converted assets off, whatever the bundle holds
		assertTrue(cache.ensureBuilt(NPC_ID, mummy));
		assertFalse(cache.injectsClip(NPC_ID, clipId, stanceId));

		cache.setUseInjectionPipeline(true);
		assertTrue(cache.ensureBuilt(NPC_ID, mummy));
		assertTrue(cache.injectsClip(NPC_ID, clipId, stanceId));
		assertFalse(cache.injectsClip(NPC_ID, clipId + 1, stanceId));
		assertFalse(cache.injectsClip(NPC_ID + 1, clipId, stanceId));

		// Another NPC's clip, keyed where this one's modern-only animation happens to sit
		assertFalse(cache.injectsClip(NPC_ID, foreignId, stanceId));
		assertFalse(cache.injectsClip(NPC_ID, clipId, stanceId + 1));
	}

	private static RetroClip emptyClip(int id, int rigId)
	{
		return new RetroClip(id, rigId, new int[1][0], new int[1][0], new int[1][0], new int[1][0]);
	}

	@Test
	public void testSettingTheSameGoblinEraKeepsChatheads()
	{
		cache.setGoblinEra(GoblinEra.RETRO_2005);
		RetroHead head = cache.headFor(NPC_ID, data);

		cache.setGoblinEra(GoblinEra.RETRO_2005);
		assertSame(head, cache.headFor(NPC_ID, data));
	}

	@Test
	public void testHiddenColorsMatchBeforeRecolouring()
	{
		int[] colors3 = {10, 20, 30, 40};
		RetroModelCache.hideColors(new short[]{127, 66, 127, 86}, new short[]{127}, colors3);
		assertArrayEquals(new int[]{RetroLighter.HIDDEN, 20, RetroLighter.HIDDEN, 40}, colors3);

		int[] untouched = {10, 20};
		RetroModelCache.hideColors(new short[]{127, 66}, new short[0], untouched);
		assertArrayEquals(new int[]{10, 20}, untouched);
	}
}
