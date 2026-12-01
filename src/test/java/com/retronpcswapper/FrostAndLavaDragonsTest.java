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

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.retronpcswapper.inject.ClasspathAssetSource;
import com.retronpcswapper.inject.RetroAssetBundle;
import com.retronpcswapper.inject.RetroMesh;
import com.retronpcswapper.inject.RetroMeshMerger;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import net.runelite.api.gameval.NpcID;
import org.junit.BeforeClass;
import org.junit.Test;
import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

/**
 * Frost and Lava dragons: the rows their ids resolve to, and the faces their materials reach on the
 * bundled 2005 dragon meshes.
 */
public class FrostAndLavaDragonsTest
{
	private static RetroAssetBundle bundle;

	@BeforeClass
	public static void setUp() throws Exception
	{
		try (InputStream in = RetroNpcSwapperPlugin.class.getResourceAsStream("npc-mappings.json"))
		{
			assertNotNull(in);
			List<RetroNpcMappingEntry> entries = new Gson().fromJson(
				new InputStreamReader(in, StandardCharsets.UTF_8),
				new TypeToken<List<RetroNpcMappingEntry>>() {}.getType());
			RetroNpcMapping.load(entries);
		}
		bundle = new ClasspathAssetSource().load();
	}

	@Test
	public void testFrostDragonFollowsTheLookAskedFor()
	{
		int id = NpcID.FROST_DRAGON;
		assertSame(RetroNpcMapping.FROST_DRAGON_VARIANT_1,
			RetroNpcMapping.get(id, "Frost dragon", GoblinEra.RETRO_2005, FrostDragonLook.VARIANT_1));
		assertSame(RetroNpcMapping.FROST_DRAGON_VARIANT_2,
			RetroNpcMapping.get(id, "Frost dragon", GoblinEra.RETRO_2005, FrostDragonLook.VARIANT_2));
		// Modern is the category's toggle, not a missing row
		assertSame(RetroNpcMapping.FROST_DRAGON_VARIANT_1,
			RetroNpcMapping.get(id, "Frost dragon", GoblinEra.RETRO_2005, FrostDragonLook.MODERN));

		for (RetroNpcData frost : new RetroNpcData[]{
			RetroNpcMapping.FROST_DRAGON_VARIANT_1, RetroNpcMapping.FROST_DRAGON_VARIANT_2})
		{
			assertEquals(RetroNpcCategory.FROST_DRAGONS, frost.getCategory());
			assertArrayEquals(new int[]{4986, 5022, 4987}, frost.getInjectedModelIds());
			assertArrayEquals(new short[]{61, 33, 41}, frost.getOriginalColors());
			assertEquals(110, frost.getScaleXZ());
			assertEquals(110, frost.getScaleY());
		}
		// The 2005 Ice Queen's guard and Ice warrior, defs 145 and 125
		assertArrayEquals(new short[]{-22052, -23327, -26150},
			RetroNpcMapping.FROST_DRAGON_VARIANT_1.getReplacementColors());
		assertArrayEquals(new short[]{-29744, -29744, -29744},
			RetroNpcMapping.FROST_DRAGON_VARIANT_2.getReplacementColors());
	}

	@Test
	public void testLavaDragonsShareTheBlackDragonRow()
	{
		for (int id : new int[]{NpcID.LAVA_DRAGON, NpcID.LAVA_DRAGON2, NpcID.LAVA_DRAGON3})
		{
			assertSame(RetroNpcMapping.LAVA_DRAGON, RetroNpcMapping.get(id, "Lava dragon"));
			assertSame(RetroNpcMapping.LAVA_DRAGON,
				RetroNpcMapping.get(id, "Lava dragon", GoblinEra.RETRO_2005, FrostDragonLook.VARIANT_2));
		}

		RetroNpcData lava = RetroNpcMapping.LAVA_DRAGON;
		assertEquals(RetroNpcCategory.LAVA_DRAGONS, lava.getCategory());
		assertArrayEquals(new int[]{2853, 2854}, lava.getInjectedModelIds());
		RetroNpcData black = RetroNpcMapping.get(-1, "Black dragon");
		assertArrayEquals(black.getOriginalColors(), lava.getOriginalColors());
		assertArrayEquals(black.getReplacementColors(), lava.getReplacementColors());
	}

	@Test
	public void testTheNamesAloneMatchNothing()
	{
		assertNull(RetroNpcMapping.get(-1, "Frost dragon"));
		assertNull(RetroNpcMapping.get(-1, "Lava dragon"));
	}

	@Test
	public void testFrostIceReachesTheBodyAndHeadButNotTheShadow()
	{
		RetroNpcData frost = RetroNpcMapping.FROST_DRAGON_VARIANT_1;
		List<RetroMesh> parts = parts(frost);
		RetroMesh merged = RetroMeshMerger.merge(4986, parts);
		int[] starts = RetroModelCache.faceStarts(parts);

		RetroMesh iced = RetroModelCache.withMaterials(merged, merged.getFaceColors(),
			frost.getInjectedModelIds(), starts, frost.getFaceMaterials());

		byte[] before = merged.getFaceTransparencies();
		byte[] after = iced.getFaceTransparencies();
		assertNotNull("the shadow already puts the merged mesh on the translucent path", before);
		for (int face = 0; face < starts[2]; face++)
		{
			assertEquals("face " + face, 60, after[face] & 0xff);
		}
		for (int face = starts[2]; face < starts[3]; face++)
		{
			assertEquals("shadow face " + face, before[face], after[face]);
		}
		assertSame("no texture is added", merged.getFaceTextures(), iced.getFaceTextures());
		assertEquals("the bundle's own column is left alone", 0, before[0]);
	}

	@Test
	public void testLavaReachesTheWingUndersidesClawsAndHornsOnly()
	{
		RetroNpcData lava = RetroNpcMapping.LAVA_DRAGON;
		List<RetroMesh> parts = parts(lava);
		RetroMesh merged = RetroMeshMerger.merge(2853, parts);
		int[] starts = RetroModelCache.faceStarts(parts);
		short[] base = merged.getFaceColors();
		assertNull(merged.getFaceTextures());

		RetroMesh textured = RetroModelCache.withMaterials(merged, base,
			lava.getInjectedModelIds(), starts, lava.getFaceMaterials());

		short[] textures = textured.getFaceTextures();
		int claws = 0;
		int wingUndersides = 0;
		int horns = 0;
		for (int face = 0; face < textures.length; face++)
		{
			if (textures[face] == -1)
			{
				continue;
			}
			assertEquals(31, textures[face]);
			assertEquals("no texture triangle", -1, textured.getTextureCoords()[face]);
			assertEquals("a textured face is grey underneath", 127, textured.getFaceColors()[face]);
			if (face >= starts[1])
			{
				assertEquals(115, base[face]);
				horns++;
			}
			else if (base[face] == 41)
			{
				wingUndersides++;
			}
			else
			{
				assertEquals("the tops of the wings stay black with the body", 127, base[face]);
				claws++;
			}
		}
		// Every face in either colour on the body
		assertEquals(50, wingUndersides);
		assertEquals(88, claws);
		assertEquals(24, horns);
		assertNull("the lava dragon stays opaque", textured.getFaceTransparencies());
	}

	@Test
	public void testNoMaterialsLeavesTheMeshAlone()
	{
		List<RetroMesh> parts = parts(RetroNpcMapping.LAVA_DRAGON);
		RetroMesh merged = RetroMeshMerger.merge(2853, parts);
		assertSame(merged, RetroModelCache.withMaterials(merged, merged.getFaceColors(),
			new int[]{2853, 2854}, RetroModelCache.faceStarts(parts), new RetroFaceMaterial[0]));
	}

	private static List<RetroMesh> parts(RetroNpcData data)
	{
		List<RetroMesh> parts = new ArrayList<>();
		for (int id : data.getInjectedModelIds())
		{
			RetroMesh part = bundle.getMesh(id);
			assertNotNull("bundle mesh " + id, part);
			parts.add(part);
		}
		return parts;
	}
}
