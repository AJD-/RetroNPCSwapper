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

/** One animation channel of one NPC: cycles spent on the current frame. */
final class FrameClock
{
	/** Cycles without a poll before a frame counts as newly seen. */
	static final int STALE_GAP = 25;

	private int lastAnimation = Integer.MIN_VALUE;
	private int lastFrame = Integer.MIN_VALUE;
	private int start;
	private int lastPoll;

	int elapsed(int animation, int frame, int gameCycle, int length)
	{
		// A frame the client holds past its length stays clamped; only an unpolled gap restarts it
		if (animation != lastAnimation || frame != lastFrame || gameCycle < start || gameCycle - lastPoll > STALE_GAP)
		{
			lastAnimation = animation;
			lastFrame = frame;
			start = gameCycle;
		}
		lastPoll = gameCycle;
		return length <= 0 ? 0 : Math.min(gameCycle - start, length - 1);
	}

	void reset()
	{
		lastAnimation = Integer.MIN_VALUE;
		lastFrame = Integer.MIN_VALUE;
		start = 0;
		lastPoll = 0;
	}
}
