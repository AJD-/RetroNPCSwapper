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

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Arrays;
import java.util.Map;
import java.util.TreeMap;

/**
 * Where 2005 hung arrow slits on Varrock's walls: per tile, the edges that had one facing into the
 * tile, and the ways one faced off a diagonal wall. Baked from the 2005 map by the asset generator.
 */
public final class RetroArrowSlits
{
	private static final String RESOURCE = "/com/retronpcswapper/varrock-slits.dat";
	private static final RetroArrowSlits EMPTY = new RetroArrowSlits(new TreeMap<>());

	/** The diagonal ways sit above the four edges in a tile's bits. */
	private static final int DIAGONAL_SHIFT = 4;

	/** The neighbour across each edge: west, north, east, south, as a wall's orientation counts them. */
	private static final int[] EDGE_X = {-1, 0, 1, 0};
	private static final int[] EDGE_Y = {0, 1, 0, -1};

	/** Replaced whole; read on the client thread. */
	private static volatile RetroArrowSlits loaded = EMPTY;

	/** Tiles, packed and in order, and each one's bits. */
	private final int[] tiles;
	private final byte[] bits;

	public RetroArrowSlits(Map<Integer, Integer> slits)
	{
		TreeMap<Integer, Integer> sorted = new TreeMap<>(slits);
		tiles = new int[sorted.size()];
		bits = new byte[sorted.size()];
		int i = 0;
		for (Map.Entry<Integer, Integer> slit : sorted.entrySet())
		{
			tiles[i] = slit.getKey();
			bits[i++] = slit.getValue().byteValue();
		}
	}

	public static int tile(int worldX, int worldY, int plane)
	{
		return plane << 28 | worldX << 14 | worldY;
	}

	/** The bit of a slit on an edge of its tile, facing in. */
	public static int edge(int orientation)
	{
		return 1 << (orientation & 3);
	}

	/** The bit of a slit on a diagonal wall, facing south-east turned clockwise by quarter turns. */
	public static int diagonal(int quarterTurns)
	{
		return 1 << DIAGONAL_SHIFT + (quarterTurns & 3);
	}

	/** Reads the map shipped in the jar. Disk IO: not for the client thread. */
	public static void load() throws IOException
	{
		try (InputStream in = RetroArrowSlits.class.getResourceAsStream(RESOURCE))
		{
			loaded = in == null ? EMPTY : read(in);
		}
	}

	static void set(RetroArrowSlits slits)
	{
		loaded = slits == null ? EMPTY : slits;
	}

	public static RetroArrowSlits get()
	{
		return loaded;
	}

	public int size()
	{
		return tiles.length;
	}

	public int at(int worldX, int worldY, int plane)
	{
		int index = Arrays.binarySearch(tiles, tile(worldX, worldY, plane));
		return index < 0 ? 0 : bits[index] & 0xFF;
	}

	/**
	 * The faces of a wall that had a slit, {@link RetroWall#SLIT_FRONT} and {@link RetroWall#SLIT_BACK}.
	 * A straight wall's front faces into its own tile, where the slit was placed on the wall's edge;
	 * its back shows from the tile across that edge. A diagonal wall's faces are told by the way the
	 * wall is turned.
	 */
	public int faces(int type, int orientation, int worldX, int worldY, int plane)
	{
		int faces = 0;
		if (type == 0)
		{
			if ((at(worldX, worldY, plane) & edge(orientation)) != 0)
			{
				faces |= RetroWall.SLIT_FRONT;
			}
			if ((at(worldX + EDGE_X[orientation & 3], worldY + EDGE_Y[orientation & 3], plane) & edge(orientation + 2)) != 0)
			{
				faces |= RetroWall.SLIT_BACK;
			}
		}
		else if (type == RetroWall.TYPE_DIAGONAL)
		{
			int here = at(worldX, worldY, plane);
			if ((here & diagonal(orientation)) != 0)
			{
				faces |= RetroWall.SLIT_FRONT;
			}
			if ((here & diagonal(orientation + 2)) != 0)
			{
				faces |= RetroWall.SLIT_BACK;
			}
		}
		return faces;
	}

	/** The tile a straight wall's back shows from. */
	public static int backX(int orientation, int worldX)
	{
		return worldX + EDGE_X[orientation & 3];
	}

	public static int backY(int orientation, int worldY)
	{
		return worldY + EDGE_Y[orientation & 3];
	}

	public static RetroArrowSlits read(InputStream in) throws IOException
	{
		DataInputStream data = new DataInputStream(in);
		int count = data.readUnsignedShort();
		Map<Integer, Integer> slits = new TreeMap<>();
		for (int i = 0; i < count; i++)
		{
			int tile = data.readInt();
			slits.put(tile, data.readUnsignedByte());
		}
		return new RetroArrowSlits(slits);
	}

	public void write(OutputStream out) throws IOException
	{
		DataOutputStream data = new DataOutputStream(out);
		data.writeShort(tiles.length);
		for (int i = 0; i < tiles.length; i++)
		{
			data.writeInt(tiles[i]);
			data.writeByte(bits[i]);
		}
		data.flush();
	}
}
