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

/**
 * The texture 2005 roofed each Varrock tile in: tiles, planks, thatch or slate, by building. Live
 * roofs every one in a single shingle, so the 2005 map says which a roof piece takes. Immutable.
 */
public final class RetroRoofMaterials
{
	/** No 2005 roof near the tile: the live roof is left as it is. */
	public static final int NONE = 0;

	private static final String RESOURCE = "/com/retronpcswapper/varrock-roofs.dat";

	private static final RetroRoofMaterials EMPTY = new RetroRoofMaterials(0, 0, 0, 0, new byte[0]);

	/** Replaced whole; read from the renderer's threads. */
	private static volatile RetroRoofMaterials loaded = EMPTY;

	private final int x;
	private final int y;
	private final int width;
	private final int height;
	/** A texture id per tile, by column. */
	private final byte[] textures;

	public RetroRoofMaterials(int x, int y, int width, int height, byte[] textures)
	{
		if (textures.length != width * height)
		{
			throw new IllegalArgumentException(textures.length + " tiles for " + width + "x" + height);
		}
		this.x = x;
		this.y = y;
		this.width = width;
		this.height = height;
		this.textures = textures.clone();
	}

	/** Reads the map shipped in the jar. Disk IO: not for the client thread. */
	public static void load() throws IOException
	{
		try (InputStream in = RetroRoofMaterials.class.getResourceAsStream(RESOURCE))
		{
			loaded = in == null ? EMPTY : read(in);
		}
	}

	static void set(RetroRoofMaterials materials)
	{
		loaded = materials == null ? EMPTY : materials;
	}

	/** The 2005 roof texture over a world tile, or {@link #NONE}. */
	public static int at(int worldX, int worldY)
	{
		return loaded.textureAt(worldX, worldY);
	}

	public int textureAt(int worldX, int worldY)
	{
		int column = worldX - x;
		int row = worldY - y;
		if (column < 0 || row < 0 || column >= width || row >= height)
		{
			return NONE;
		}
		return textures[column * height + row] & 0xFF;
	}

	public static RetroRoofMaterials read(InputStream in) throws IOException
	{
		DataInputStream data = new DataInputStream(in);
		int x = data.readInt();
		int y = data.readInt();
		int width = data.readUnsignedShort();
		int height = data.readUnsignedShort();
		byte[] textures = new byte[width * height];
		data.readFully(textures);
		return new RetroRoofMaterials(x, y, width, height, textures);
	}

	public void write(OutputStream out) throws IOException
	{
		DataOutputStream data = new DataOutputStream(out);
		data.writeInt(x);
		data.writeInt(y);
		data.writeShort(width);
		data.writeShort(height);
		data.write(textures);
		data.flush();
	}
}
