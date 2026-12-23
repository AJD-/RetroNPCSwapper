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
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import org.junit.Test;

public class RetroRoofMaterialsTest
{
	/** One roof of each 2005 material, by a tile it stood on, and a tile far from any. */
	@Test
	public void testTheShippedMapHoldsEachMaterial() throws Exception
	{
		RetroRoofMaterials shipped;
		try (InputStream in = RetroRoofMaterials.class.getResourceAsStream("/com/retronpcswapper/varrock-roofs.dat"))
		{
			shipped = RetroRoofMaterials.read(in);
		}
		assertEquals("tiles", 6, shipped.textureAt(3204, 3394));
		assertEquals("planks", 16, shipped.textureAt(3235, 3411));
		assertEquals("thatch", 18, shipped.textureAt(3275, 3486));
		assertEquals("slate", 44, shipped.textureAt(3213, 3412));
		assertEquals("outside the west wall", RetroRoofMaterials.NONE, shipped.textureAt(3132, 3400));
		assertEquals("Falador", RetroRoofMaterials.NONE, shipped.textureAt(2965, 3380));
	}

	@Test
	public void testAMapSurvivesWriting() throws Exception
	{
		RetroRoofMaterials map = new RetroRoofMaterials(10, 20, 2, 3, new byte[]{6, 16, 18, 44, 0, 6});
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		map.write(out);
		RetroRoofMaterials read = RetroRoofMaterials.read(new ByteArrayInputStream(out.toByteArray()));

		assertEquals(18, read.textureAt(10, 22));
		assertEquals(44, read.textureAt(11, 20));
		assertEquals(RetroRoofMaterials.NONE, read.textureAt(11, 21));
		assertEquals(RetroRoofMaterials.NONE, read.textureAt(12, 20));
		assertEquals(RetroRoofMaterials.NONE, read.textureAt(10, 23));
		assertEquals(RetroRoofMaterials.NONE, read.textureAt(9, 20));
	}
}
