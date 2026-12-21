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

import com.retronpcswapper.RetroArrowSlits;
import com.retronpcswapper.RetroWall;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.GZIPInputStream;

/**
 * Builds {@link RetroArrowSlits} from the 2005 map: every arrow slit hung on a wall in Varrock, by
 * the tile it was placed on and the way it faced.
 */
final class RetroSlitMapGenerator
{
	static final Path OUTPUT_PATH = Paths.get("src/main/resources/com/retronpcswapper/varrock-slits.dat");

	/** The west city wall south of its gate, and how far south its slits are moved. */
	static final int WEST_WALL_X = 3173;
	static final int WEST_WALL_FROM = 3400;
	static final int WEST_WALL_TO = 3424;
	static final int WEST_WALL_SHIFT = 2;

	private RetroSlitMapGenerator()
	{
	}

	static RetroArrowSlits build(RetroCacheReader retro) throws IOException
	{
		Map<Integer, Integer> slits = new TreeMap<>();
		int minX = RetroRoofMapGenerator.X;
		int minY = RetroRoofMapGenerator.Y;
		int maxX = minX + RetroRoofMapGenerator.WIDTH;
		int maxY = minY + RetroRoofMapGenerator.HEIGHT;

		Map<String, byte[]> versions = retro.readArchive(retro.readFile(0, 5));
		ByteBuffer index = ByteBuffer.wrap(versions.get(String.valueOf(RetroCacheReader.hashFileName("map_index"))));
		while (index.remaining() >= 7)
		{
			int region = index.getShort() & 0xFFFF;
			index.getShort();
			int locFile = index.getShort() & 0xFFFF;
			index.get();
			int baseX = (region >> 8) * 64;
			int baseY = (region & 0xFF) * 64;
			if (baseX + 64 <= minX || baseX >= maxX || baseY + 64 <= minY || baseY >= maxY)
			{
				continue;
			}
			byte[] packed = retro.readFile(4, locFile);
			if (packed == null)
			{
				continue;
			}
			ByteBuffer locs = ByteBuffer.wrap(gunzip(packed));
			int id = -1;
			for (int step = smart(locs); step != 0; step = smart(locs))
			{
				id += step;
				int position = 0;
				for (int move = smart(locs); move != 0; move = smart(locs))
				{
					position += move - 1;
					int placement = locs.get() & 0xFF;
					int x = baseX + (position >> 6 & 63);
					int y = baseY + (position & 63);
					int bits = id == RetroWall.ARROW_SLIT ? bits(placement >> 2, placement & 3) : 0;
					if (bits != 0 && x >= minX && y >= minY && x < maxX && y < maxY)
					{
						slits.merge(RetroArrowSlits.tile(x, y, position >> 12 & 3), bits, (a, b) -> a | b);
					}
				}
			}
		}

		// Not 2005: the west wall's slits moved south to sit between the live wall's buttresses
		int east = RetroArrowSlits.edge(2);
		for (int y = WEST_WALL_FROM; y <= WEST_WALL_TO; y++)
		{
			int from = RetroArrowSlits.tile(WEST_WALL_X, y, 0);
			int held = slits.getOrDefault(from, 0);
			if ((held & east) == 0)
			{
				continue;
			}
			if (held == east)
			{
				slits.remove(from);
			}
			else
			{
				slits.put(from, held & ~east);
			}
			slits.merge(RetroArrowSlits.tile(WEST_WALL_X, y - WEST_WALL_SHIFT, 0), east, (x, z) -> x | z);
		}
		return new RetroArrowSlits(slits);
	}

	/**
	 * A wall decoration's faces, as the 2005 client placed its five kinds: 4 flat on an edge of its
	 * tile and 5 stood off the wall on that edge, both facing in; 6 on the face of a diagonal wall
	 * that looks south-east turned by the placement's quarter turns, 7 on the other, 8 on both.
	 */
	static int bits(int type, int orientation)
	{
		switch (type)
		{
			case 4:
			case 5:
				return RetroArrowSlits.edge(orientation);
			case 6:
				return RetroArrowSlits.diagonal(orientation);
			case 7:
				return RetroArrowSlits.diagonal(orientation + 2);
			case 8:
				return RetroArrowSlits.diagonal(orientation) | RetroArrowSlits.diagonal(orientation + 2);
			default:
				return 0;
		}
	}

	static void write(RetroArrowSlits slits) throws IOException
	{
		Files.createDirectories(OUTPUT_PATH.getParent());
		try (OutputStream out = Files.newOutputStream(OUTPUT_PATH))
		{
			slits.write(out);
		}
		System.out.println("Wrote " + OUTPUT_PATH.toAbsolutePath() + "  (" + slits.size() + " tiles)");
	}

	private static int smart(ByteBuffer buffer)
	{
		int peek = buffer.get(buffer.position()) & 0xFF;
		return peek < 128 ? buffer.get() & 0xFF : (buffer.getShort() & 0xFFFF) - 32768;
	}

	private static byte[] gunzip(byte[] packed) throws IOException
	{
		try (GZIPInputStream in = new GZIPInputStream(new ByteArrayInputStream(packed)))
		{
			return in.readAllBytes();
		}
	}
}
