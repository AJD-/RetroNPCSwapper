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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import net.runelite.api.IndexedObjectSet;
import net.runelite.api.NPC;
import net.runelite.api.WorldEntity;
import net.runelite.api.WorldView;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;

public class WorldViewNpcsTest
{
	@SafeVarargs
	private static <T> IndexedObjectSet<T> setOf(T... items)
	{
		List<T> list = Arrays.asList(items);
		return new IndexedObjectSet<T>()
		{
			@Override
			public T byIndex(int index)
			{
				return list.get(index);
			}

			@Override
			public Iterator<T> iterator()
			{
				return list.iterator();
			}
		};
	}

	private static WorldView view(IndexedObjectSet<NPC> npcs, WorldEntity... entities)
	{
		WorldView view = mock(WorldView.class);
		doReturn(npcs).when(view).npcs();
		doReturn(setOf(entities)).when(view).worldEntities();
		return view;
	}

	@Test
	public void testNpcsAboardABoatAreReached()
	{
		NPC ashore = mock(NPC.class);
		NPC aboard = mock(NPC.class);
		WorldEntity boat = mock(WorldEntity.class);
		doReturn(view(setOf(aboard, null))).when(boat).getWorldView();
		WorldEntity unloaded = mock(WorldEntity.class);

		List<NPC> seen = new ArrayList<>();
		RetroNpcSwapperPlugin.forEachNpc(view(setOf(ashore), boat, unloaded), seen::add);
		assertEquals(Arrays.asList(ashore, aboard), seen);

		RetroNpcSwapperPlugin.forEachNpc(null, seen::add);
		assertEquals(2, seen.size());
	}
}
