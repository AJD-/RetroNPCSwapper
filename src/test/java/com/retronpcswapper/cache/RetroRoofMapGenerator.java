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

import com.retronpcswapper.RetroRoofMaterials;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.GZIPInputStream;

/**
 * Builds {@link RetroRoofMaterials} from the 2005 map: the texture of the roof 2005 had over each
 * Varrock tile, spread to the tiles around it, since live roofs reach a little past the 2005 ones.
 */
final class RetroRoofMapGenerator
{
	static final Path OUTPUT_PATH = Paths.get("src/main/resources/com/retronpcswapper/varrock-roofs.dat");

	/** Varrock and the houses at its gates, its edges in gaps between 2005 roofs. */
	static final int X = 3132;
	static final int Y = 3366;
	static final int WIDTH = 164;
	static final int HEIGHT = 154;

	/** How far a tile looks for a 2005 roof, in tiles. */
	private static final int REACH = 8;

	/** The 2005 roof kits' tiles, which their definitions recolour into the other materials. */
	private static final int TILES_TEXTURE = 6;
	private static final int[] KIT_MODELS = {577, 578, 579, 580, 617, 618, 619, 620, 621, 622};

	private RetroRoofMapGenerator()
	{
	}

	static RetroRoofMaterials build(RetroCacheReader retro, Map<Integer, RetroLocDefinition> defs) throws IOException
	{
		// The texture 2005 had on each tile, over a margin the spread can draw on
		int margin = REACH;
		int width = WIDTH + 2 * margin;
		int height = HEIGHT + 2 * margin;
		int[][] roofed = new int[width][height];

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
			if (baseX + 64 <= X - margin || baseX >= X + WIDTH + margin || baseY + 64 <= Y - margin || baseY >= Y + HEIGHT + margin)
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
					int type = (locs.get() & 0xFF) >> 2;
					int column = baseX + (position >> 6 & 63) - (X - margin);
					int row = baseY + (position & 63) - (Y - margin);
					int texture = type >= 12 && type <= 21 ? texture(defs.get(id)) : 0;
					if (texture != 0 && column >= 0 && row >= 0 && column < width && row < height)
					{
						roofed[column][row] = texture;
					}
				}
			}
		}

		byte[] textures = new byte[WIDTH * HEIGHT];
		for (int column = 0; column < WIDTH; column++)
		{
			for (int row = 0; row < HEIGHT; row++)
			{
				textures[column * HEIGHT + row] = (byte) nearest(roofed, column + margin, row + margin);
			}
		}
		return new RetroRoofMaterials(X, Y, WIDTH, HEIGHT, textures);
	}

	/** The texture a 2005 roof definition wears, 0 for anything but the roof kits. */
	static int texture(RetroLocDefinition def)
	{
		if (def == null || def.getModels() == null)
		{
			return 0;
		}
		for (int model : def.getModels())
		{
			if (Arrays.binarySearch(KIT_MODELS, model) < 0)
			{
				return 0;
			}
		}
		short[] find = def.getOriginalColors();
		for (int i = 0; find != null && i < find.length; i++)
		{
			if (find[i] == TILES_TEXTURE)
			{
				return def.getReplacementColors()[i];
			}
		}
		return TILES_TEXTURE;
	}

	/** The texture most common on the nearest ring of tiles holding a roof. */
	private static int nearest(int[][] roofed, int column, int row)
	{
		for (int distance = 0; distance <= REACH; distance++)
		{
			Map<Integer, Integer> counts = new HashMap<>();
			for (int dx = -distance; dx <= distance; dx++)
			{
				for (int dy = -distance; dy <= distance; dy++)
				{
					if (Math.max(Math.abs(dx), Math.abs(dy)) == distance && roofed[column + dx][row + dy] != 0)
					{
						counts.merge(roofed[column + dx][row + dy], 1, Integer::sum);
					}
				}
			}
			int best = 0;
			for (Map.Entry<Integer, Integer> count : counts.entrySet())
			{
				// The lower texture id on a tie, so the map does not depend on hash order
				if (best == 0 || count.getValue() > counts.get(best)
					|| count.getValue().equals(counts.get(best)) && count.getKey() < best)
				{
					best = count.getKey();
				}
			}
			if (best != 0)
			{
				return best;
			}
		}
		return RetroRoofMaterials.NONE;
	}

	static void write(RetroRoofMaterials materials) throws IOException
	{
		Files.createDirectories(OUTPUT_PATH.getParent());
		try (OutputStream out = Files.newOutputStream(OUTPUT_PATH))
		{
			materials.write(out);
		}
		System.out.println("Wrote " + OUTPUT_PATH.toAbsolutePath() + "  (" + Files.size(OUTPUT_PATH) / 1024 + " KB)");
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
