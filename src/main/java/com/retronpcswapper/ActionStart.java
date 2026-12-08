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

/** Whether an NPC's action is still on its opening frame, where a delayed action waits unseen in the client. */
final class ActionStart
{
	private int lastAnimation = Integer.MIN_VALUE;
	private int lastFrame = Integer.MIN_VALUE;
	private boolean looped;

	boolean hidden(int animation, int frame, int frameCount)
	{
		if (animation != lastAnimation)
		{
			looped = false;
		}
		else if (frame != lastFrame)
		{
			// Only a step off the last frame is a loop; any other return to 0 is a restart
			looped = frame == 0 && lastFrame == frameCount - 1;
		}
		lastAnimation = animation;
		lastFrame = frame;
		return frame == 0 && frameCount > 1 && !looped;
	}

	void reset()
	{
		lastAnimation = Integer.MIN_VALUE;
		lastFrame = Integer.MIN_VALUE;
		looped = false;
	}
}
