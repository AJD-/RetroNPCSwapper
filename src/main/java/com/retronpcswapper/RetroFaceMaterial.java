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

import java.util.Arrays;
import lombok.Getter;

/**
 * A texture or transparency for some faces of one injected part.
 */
@Getter
public final class RetroFaceMaterial
{
	public static final int UNSET = -1;

	private final int partId;
	/** Unrecoloured face colours to match; empty matches any. */
	private final short[] colors;
	/** Transform groups all three corners must sit in; empty matches any. */
	private final int[] groups;
	private final int texture;
	private final int transparency;

	private RetroFaceMaterial(int partId, short[] colors, int[] groups, int texture, int transparency)
	{
		this.partId = partId;
		this.colors = colors;
		this.groups = groups;
		this.texture = texture;
		this.transparency = transparency;
	}

	/** Every face of a part. */
	public static RetroFaceMaterial part(int partId)
	{
		return new RetroFaceMaterial(partId, new short[0], new int[0], UNSET, UNSET);
	}

	public RetroFaceMaterial colors(int... colors)
	{
		short[] packed = new short[colors.length];
		for (int i = 0; i < colors.length; i++)
		{
			packed[i] = (short) colors[i];
		}
		return new RetroFaceMaterial(partId, packed, groups, texture, transparency);
	}

	public RetroFaceMaterial groups(int... groups)
	{
		return new RetroFaceMaterial(partId, colors, groups.clone(), texture, transparency);
	}

	public RetroFaceMaterial texture(int texture)
	{
		return new RetroFaceMaterial(partId, colors, groups, texture, transparency);
	}

	/** 0 is opaque, 255 invisible. */
	public RetroFaceMaterial transparency(int transparency)
	{
		return new RetroFaceMaterial(partId, colors, groups, texture, transparency);
	}

	@Override
	public boolean equals(Object o)
	{
		if (this == o)
		{
			return true;
		}
		if (!(o instanceof RetroFaceMaterial))
		{
			return false;
		}
		RetroFaceMaterial that = (RetroFaceMaterial) o;
		return partId == that.partId && texture == that.texture && transparency == that.transparency
			&& Arrays.equals(colors, that.colors) && Arrays.equals(groups, that.groups);
	}

	@Override
	public int hashCode()
	{
		int result = partId;
		result = 31 * result + Arrays.hashCode(colors);
		result = 31 * result + Arrays.hashCode(groups);
		result = 31 * result + texture;
		result = 31 * result + transparency;
		return result;
	}
}
