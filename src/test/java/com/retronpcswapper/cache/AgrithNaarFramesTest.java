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

import java.io.File;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.runelite.cache.definitions.ModelDefinition;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.junit.Assume.assumeTrue;

/**
 * Agrith Naar's Nov-2005 mesh 9990 on the Feb-2005 demon clips 63-69: Nov's copies of those
 * sequences are frame-identical, so the shipped Feb clips fit it.
 */
public class AgrithNaarFramesTest
{
	private static final File FEB_CACHE_DIR = new File("retrocache/2005cache");
	private static final File NOV_CACHE_DIR = new File("retrocache/nov2005cache");

	private static final int[] DEMON_SEQUENCES = {63, 64, 65, 66, 67, 68, 69};
	private static final int AGRITH_MESH = 9990;
	private static final int GREATER_DEMON_MESH = 2942;
	private static final int NO_BONE = 255;

	@Test
	public void testNovDemonClipsAreTheFebOnes() throws Exception
	{
		assumeTrue("2005 cache not present at " + FEB_CACHE_DIR, FEB_CACHE_DIR.exists());
		assumeTrue("Nov-2005 cache not present at " + NOV_CACHE_DIR, NOV_CACHE_DIR.exists());

		RetroCacheReader feb = new RetroCacheReader(FEB_CACHE_DIR);
		assertTrue("could not open the 2005 cache", feb.init());
		RetroCacheReader nov = new RetroCacheReader(NOV_CACHE_DIR);
		assertTrue("could not open the Nov-2005 cache", nov.init());
		try
		{
			RetroFrameIndex febFrames = RetroFrameDecoder.decodeAll(feb);
			RetroFrameIndex novFrames = RetroFrameDecoder.decodeAll(nov, RetroFrameDecoder.RETRO_NOV_RIG_ID_BASE);
			Map<Integer, RetroSeqDefinition> febSeqs = RetroFrameDecoderTest.decode2005Sequences(feb);
			Map<Integer, RetroSeqDefinition> novSeqs = RetroFrameDecoderTest.decode2005Sequences(nov);

			for (int seqId : DEMON_SEQUENCES)
			{
				RetroSeqDefinition febSeq = febSeqs.get(seqId);
				RetroSeqDefinition novSeq = novSeqs.get(seqId);
				assertNotNull("Feb sequence " + seqId, febSeq);
				assertNotNull("Nov sequence " + seqId, novSeq);
				String seq = "sequence " + seqId;
				assertEquals(seq + " frame count", febSeq.getFrameCount(), novSeq.getFrameCount());
				assertArrayEquals(seq + " durations", febSeq.getFrameLengths(), novSeq.getFrameLengths());
				assertEquals(seq + " loop offset", febSeq.getLoopOffset(), novSeq.getLoopOffset());
				assertArrayEquals(seq + " interleave", febSeq.getInterleaveOrder(), novSeq.getInterleaveOrder());

				for (int i = 0; i < febSeq.getFrameCount(); i++)
				{
					String where = seq + " frame " + i;
					int febId = febSeq.getFrameIds()[i];
					int novId = novSeq.getFrameIds()[i];
					RetroFrameDefinition febFrame = febFrames.getFrame(febId);
					RetroFrameDefinition novFrame = novFrames.getFrame(novId);
					assertNotNull(where + " Feb frame " + febId, febFrame);
					assertNotNull(where + " Nov frame " + novId, novFrame);

					RetroFramemapDefinition febMap = febFrames.getFramemapForFrame(febId);
					RetroFramemapDefinition novMap = novFrames.getFramemapForFrame(novId);
					assertArrayEquals(where + " framemap types", febMap.getTypes(), novMap.getTypes());
					assertEquals(where + " framemap length", febMap.getGroups().length, novMap.getGroups().length);
					for (int t = 0; t < febMap.getGroups().length; t++)
					{
						assertArrayEquals(where + " framemap transform " + t + " groups",
							febMap.getGroups()[t], novMap.getGroups()[t]);
					}

					assertArrayEquals(where + " ops", febFrame.getIndexFrameIds(), novFrame.getIndexFrameIds());
					assertArrayEquals(where + " x", febFrame.getTranslatorX(), novFrame.getTranslatorX());
					assertArrayEquals(where + " y", febFrame.getTranslatorY(), novFrame.getTranslatorY());
					assertArrayEquals(where + " z", febFrame.getTranslatorZ(), novFrame.getTranslatorZ());
				}
			}
		}
		finally
		{
			feb.close();
			nov.close();
		}
	}

	@Test
	public void testTheMeshIsPlainAndFullyRigged() throws Exception
	{
		assumeTrue("2005 cache not present at " + FEB_CACHE_DIR, FEB_CACHE_DIR.exists());
		assumeTrue("Nov-2005 cache not present at " + NOV_CACHE_DIR, NOV_CACHE_DIR.exists());

		RetroCacheReader feb = new RetroCacheReader(FEB_CACHE_DIR);
		assertTrue("could not open the 2005 cache", feb.init());
		RetroCacheReader nov = new RetroCacheReader(NOV_CACHE_DIR);
		assertTrue("could not open the Nov-2005 cache", nov.init());
		try
		{
			ModelDefinition mesh = RetroAssetGenerator.decodeRetroModel(nov, AGRITH_MESH);
			assertNotNull("Nov-2005 model " + AGRITH_MESH, mesh);
			mesh.computeAnimationTables();

			int textured = 0;
			for (int f = 0; f < mesh.faceCount; f++)
			{
				boolean byType = mesh.faceRenderTypes != null && (mesh.faceRenderTypes[f] & 2) != 0;
				boolean byId = mesh.faceTextures != null && mesh.faceTextures[f] != -1;
				if (byType || byId)
				{
					textured++;
				}
			}
			int alpha = 0;
			for (int f = 0; mesh.faceTransparencies != null && f < mesh.faceCount; f++)
			{
				if (mesh.faceTransparencies[f] != 0)
				{
					alpha++;
				}
			}

			int[][] groups = mesh.getVertexGroups();
			Set<Integer> meshGroups = groupsOf(mesh);
			int noBone = groups != null && groups.length > NO_BONE && groups[NO_BONE] != null ? groups[NO_BONE].length : 0;

			System.out.println("mesh " + AGRITH_MESH + ": verts=" + mesh.vertexCount + " faces=" + mesh.faceCount
				+ " groups=" + meshGroups.size() + " textured=" + textured + " alpha=" + alpha
				+ " noBone=" + noBone);

			assertEquals(372, mesh.vertexCount);
			assertEquals(690, mesh.faceCount);
			assertEquals("textured faces", 0, textured);
			assertEquals("alpha faces", 0, alpha);
			assertEquals("vertices on the no-bone group", 0, noBone);

			// Reach and coverage of the Feb clips, as RetroClipReachTest measures them, beside the greater demon's
			RetroFrameIndex febFrames = RetroFrameDecoder.decodeAll(feb);
			Map<Integer, RetroSeqDefinition> febSeqs = RetroFrameDecoderTest.decode2005Sequences(feb);
			Set<Integer> addressed = reach(febFrames, febSeqs, AGRITH_MESH, meshGroups);
			ModelDefinition greater = RetroAssetGenerator.decodeRetroModel(feb, GREATER_DEMON_MESH);
			greater.computeAnimationTables();
			reach(febFrames, febSeqs, GREATER_DEMON_MESH, groupsOf(greater));

			Set<Integer> orphans = new HashSet<>(meshGroups);
			orphans.removeAll(addressed);
			assertTrue("groups the demon rig never moves: " + orphans, orphans.isEmpty());
		}
		finally
		{
			feb.close();
			nov.close();
		}
	}

	/** Prints each clip's reach and coverage on a mesh; returns every group the clips' rigs address. */
	private static Set<Integer> reach(RetroFrameIndex frames, Map<Integer, RetroSeqDefinition> seqs, int meshId,
		Set<Integer> meshGroups)
	{
		Set<Integer> addressed = new HashSet<>();
		for (int seqId : DEMON_SEQUENCES)
		{
			int total = 0;
			int landed = 0;
			Set<Integer> moved = new HashSet<>();
			for (int frameId : seqs.get(seqId).getFrameIds())
			{
				RetroFrameDefinition frame = frames.getFrame(frameId);
				RetroFramemapDefinition map = frames.getFramemapForFrame(frameId);
				for (int[] transformGroups : map.getGroups())
				{
					for (int group : transformGroups)
					{
						addressed.add(group);
					}
				}
				for (int transform : frame.getIndexFrameIds())
				{
					total++;
					for (int group : map.getGroups()[transform])
					{
						if (meshGroups.contains(group))
						{
							landed++;
							moved.add(group);
							break;
						}
					}
				}
			}
			System.out.println("clip " + seqId + " on " + meshId + ": reach=" + (landed * 100 / total)
				+ "% (" + landed + "/" + total + ") coverage=" + (moved.size() * 100 / meshGroups.size())
				+ "% (" + moved.size() + "/" + meshGroups.size() + ")");
		}
		return addressed;
	}

	/** Bound groups, the no-bone group aside. */
	private static Set<Integer> groupsOf(ModelDefinition mesh)
	{
		Set<Integer> used = new HashSet<>();
		int[][] groups = mesh.getVertexGroups();
		for (int g = 0; groups != null && g < groups.length; g++)
		{
			if (g != NO_BONE && groups[g] != null && groups[g].length > 0)
			{
				used.add(g);
			}
		}
		return used;
	}
}
