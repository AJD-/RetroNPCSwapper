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

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

public class ActionStartTest
{
	@Test
	public void testFirstFrameIsHidden()
	{
		assertTrue(new ActionStart().hidden(5, 0, 4));
	}

	@Test
	public void testFirstFrameStaysHiddenWhileHeld()
	{
		ActionStart start = new ActionStart();
		start.hidden(5, 0, 4);
		assertTrue(start.hidden(5, 0, 4));
	}

	@Test
	public void testLaterFramesShow()
	{
		ActionStart start = new ActionStart();
		start.hidden(5, 0, 4);
		assertFalse(start.hidden(5, 1, 4));
	}

	@Test
	public void testSingleFrameActionShows()
	{
		assertFalse(new ActionStart().hidden(5, 0, 1));
	}

	@Test
	public void testLoopBackToTheFirstFrameShows()
	{
		ActionStart start = new ActionStart();
		start.hidden(5, 2, 4);
		start.hidden(5, 3, 4);
		assertFalse(start.hidden(5, 0, 4));
		assertFalse(start.hidden(5, 0, 4));
	}

	@Test
	public void testRestartMidPlayIsHidden()
	{
		ActionStart start = new ActionStart();
		start.hidden(5, 2, 4);
		assertTrue(start.hidden(5, 0, 4));
	}

	@Test
	public void testNewAnimationIsHidden()
	{
		ActionStart start = new ActionStart();
		start.hidden(5, 3, 4);
		assertTrue(start.hidden(6, 0, 4));
	}

	@Test
	public void testResetForgetsTheLastFrame()
	{
		// The same block played again after it ended is a fresh start, not a loop
		ActionStart start = new ActionStart();
		start.hidden(5, 3, 4);
		start.reset();
		assertTrue(start.hidden(5, 0, 4));
	}
}
