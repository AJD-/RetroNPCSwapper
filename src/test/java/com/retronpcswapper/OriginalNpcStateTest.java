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

import net.runelite.api.NPC;
import net.runelite.api.gameval.AnimationID;
import net.runelite.api.gameval.NpcID;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * A transformed NPC keeps its index, so the pose saved for its old id is only worth keeping while
 * the client has left the swap's pose alone.
 */
public class OriginalNpcStateTest
{
	private static NPC standing(int idle, int walk)
	{
		NPC npc = mock(NPC.class);
		when(npc.getIdlePoseAnimation()).thenReturn(idle);
		when(npc.getWalkAnimation()).thenReturn(walk);
		return npc;
	}

	@Test
	public void testACitizenTurnedWerewolfHasANewPose()
	{
		NPC werewolf = standing(AnimationID.WEREWOLF_UPDATE_READY, AnimationID.WEREWOLF_UPDATE_WALK);
		assertTrue(OriginalNpcState.poseReplaced(werewolf, RetroNpcMapping.CANIFIS_MAN_RED));
	}

	@Test
	public void testAPoseTheClientLeftAloneIsKept()
	{
		NPC citizen = standing(AnimationID.HUMAN_READY, AnimationID.HUMAN_WALK_F);
		assertFalse(OriginalNpcState.poseReplaced(citizen, RetroNpcMapping.CANIFIS_MAN_RED));

		// The Kalphite Queen's two forms stand in different retro clips
		RetroNpcData crawling = RetroNpcMapping.get(NpcID.KALPHITE_QUEEN, "Kalphite Queen");
		assertNotNull(crawling);
		NPC queen = standing(crawling.getIdleAnimationId(), crawling.getWalkAnimationId());
		assertFalse(OriginalNpcState.poseReplaced(queen, crawling));
		assertTrue(OriginalNpcState.poseReplaced(standing(-2, -2), crawling));
	}

	@Test
	public void testAGoatPutBackOnItsDefinitionStanceIsReplaced()
	{
		// What a Telekinetic Grab leaves the Wyrmscraig Goat in, with no event
		NPC moved = standing(AnimationID.GOAT_UPDATE_READY, AnimationID.GOAT_UPDATE_WALK_MERGE);
		assertTrue(OriginalNpcState.poseReplaced(moved, RetroNpcMapping.WYRMSCRAIG_GOAT));
		assertFalse(OriginalNpcState.poseReplaced(standing(AnimationID.SHEEP_READY, AnimationID.SHEEP_WALK),
			RetroNpcMapping.WYRMSCRAIG_GOAT));
	}

	@Test
	public void testOnlyTheTransformGraphicsAreTheWerewolfTransform()
	{
		assertTrue(RetroNpcSwapperPlugin.isWerewolfTransform(1079));
		assertTrue(RetroNpcSwapperPlugin.isWerewolfTransform(1098));
		assertFalse(RetroNpcSwapperPlugin.isWerewolfTransform(1078));
		assertFalse(RetroNpcSwapperPlugin.isWerewolfTransform(1099));
		assertFalse(RetroNpcSwapperPlugin.isWerewolfTransform(-1));

		assertTrue(RetroNpcSwapperPlugin.isKalphiteQueenTransform(1055));
		assertFalse(RetroNpcSwapperPlugin.isKalphiteQueenTransform(1054));
		assertFalse(RetroNpcSwapperPlugin.isWerewolfTransform(1055));

		assertTrue(RetroNpcSwapperPlugin.isCaveBugExplosion(1029));
		assertFalse(RetroNpcSwapperPlugin.isCaveBugExplosion(1030));
	}

	@Test
	public void testNothingAppliedMeansNothingToKeep()
	{
		assertTrue(OriginalNpcState.poseReplaced(standing(808, 819), null));
	}
}
