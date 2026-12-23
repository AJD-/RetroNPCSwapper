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
import java.util.Map;
import java.util.TreeMap;
import org.junit.Test;

public class RetroArrowSlitsTest
{
	private static final int BOTH = RetroWall.SLIT_FRONT | RetroWall.SLIT_BACK;

	private static RetroArrowSlits shipped() throws Exception
	{
		try (InputStream in = RetroArrowSlits.class.getResourceAsStream("/com/retronpcswapper/varrock-slits.dat"))
		{
			return RetroArrowSlits.read(in);
		}
	}

	/** The castle's west range: a slit stood off the wall on its own tile, and one flat on the edge behind it. */
	@Test
	public void testAStraightWallTakesTheSlitsOnBothItsFaces() throws Exception
	{
		RetroArrowSlits slits = shipped();
		assertEquals(197, slits.size());
		// The wall on the east edge of 3200,3477
		assertEquals(BOTH, slits.faces(0, 2, 3200, 3477, 0));
		// The city's south wall, slit from within only
		assertEquals(RetroWall.SLIT_FRONT, slits.faces(0, 1, 3215, 3380, 0));
		// The same edges, were the wall placed on the tile across them
		assertEquals(BOTH, slits.faces(0, 0, 3201, 3477, 0));
		assertEquals(RetroWall.SLIT_BACK, slits.faces(0, 3, 3215, 3381, 0));
		assertEquals("a wall on another edge", 0, slits.faces(0, 1, 3200, 3477, 0));
		assertEquals("upstairs", 0, slits.faces(0, 2, 3200, 3477, 1));
	}

	/** Placed on one face at 3201,3445; on both at the castle's corner towers. */
	@Test
	public void testADiagonalWallIsToldByItsTurn() throws Exception
	{
		RetroArrowSlits slits = shipped();
		assertEquals(RetroWall.SLIT_FRONT, slits.faces(RetroWall.TYPE_DIAGONAL, 1, 3201, 3445, 0));
		assertEquals(RetroWall.SLIT_BACK, slits.faces(RetroWall.TYPE_DIAGONAL, 3, 3201, 3445, 0));
		assertEquals(0, slits.faces(RetroWall.TYPE_DIAGONAL, 0, 3201, 3445, 0));
		assertEquals(BOTH, slits.faces(RetroWall.TYPE_DIAGONAL, 3, 3200, 3470, 0));
		assertEquals(BOTH, slits.faces(RetroWall.TYPE_DIAGONAL, 1, 3200, 3470, 1));
		assertEquals("a corner post", 0, slits.faces(1, 3, 3200, 3470, 0));
	}

	@Test
	public void testAMapSurvivesWriting() throws Exception
	{
		Map<Integer, Integer> tiles = new TreeMap<>();
		tiles.put(RetroArrowSlits.tile(3200, 3477, 0), RetroArrowSlits.edge(2));
		tiles.put(RetroArrowSlits.tile(3201, 3445, 2), RetroArrowSlits.diagonal(1) | RetroArrowSlits.diagonal(3));
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		new RetroArrowSlits(tiles).write(out);
		RetroArrowSlits read = RetroArrowSlits.read(new ByteArrayInputStream(out.toByteArray()));

		assertEquals(2, read.size());
		assertEquals(RetroArrowSlits.edge(2), read.at(3200, 3477, 0));
		assertEquals(BOTH, read.faces(RetroWall.TYPE_DIAGONAL, 1, 3201, 3445, 2));
		assertEquals(0, read.at(3200, 3477, 1));
	}

	/** A wall with no back face takes its front slit and no more. */
	@Test
	public void testABacklessWallIsSlitOnItsFrontOnly()
	{
		assertEquals(RetroWall.SLIT_FRONT, RetroWall.slitsOn(24671, BOTH));
		assertEquals(0, RetroWall.slitsOn(24671, RetroWall.SLIT_BACK));
		assertEquals(BOTH, RetroWall.slitsOn(15235, BOTH));
	}
}
