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
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import lombok.extern.slf4j.Slf4j;
import net.runelite.cache.IndexType;
import net.runelite.cache.definitions.FrameDefinition;
import net.runelite.cache.definitions.FramemapDefinition;
import net.runelite.cache.definitions.ModelDefinition;
import net.runelite.cache.definitions.loaders.FrameLoader;
import net.runelite.cache.definitions.loaders.FramemapLoader;
import net.runelite.cache.definitions.loaders.ModelLoader;
import net.runelite.cache.fs.Archive;
import net.runelite.cache.fs.FSFile;
import net.runelite.cache.fs.Store;

/**
 * The Dec-2006 cache (build 443, OpenRS2 233). JS5 like the live cache, so RuneLite's Store reads
 * it; NPC definitions keep the 2005 opcodes.
 */
@Slf4j
public class Retro2006CacheReader
{
	static final String DEFAULT_DIR = "retrocache/dec2006cache";
	private static final String DIR_PROPERTY = "retronpcswapper.retro2006Dir";

	/** Index 2 archive 9, file id = npc id. */
	private static final int NPC_ARCHIVE = 9;

	/** Index 2 archive 12, file id = seq id. */
	private static final int SEQ_ARCHIVE = 12;

	private final Store store;

	private Retro2006CacheReader(Store store)
	{
		this.store = store;
	}

	/**
	 * Null when the cache does not load.
	 */
	static Retro2006CacheReader open(File dir)
	{
		Store store = null;
		try
		{
			store = new Store(dir);
			store.load();
			return new Retro2006CacheReader(store);
		}
		catch (IOException | RuntimeException e)
		{
			log.warn("Could not load the 2006 cache at {}", dir, e);
			if (store != null)
			{
				try
				{
					store.close();
				}
				catch (IOException ignored)
				{
				}
			}
			return null;
		}
	}

	void close()
	{
		try
		{
			store.close();
		}
		catch (IOException e)
		{
			log.debug("Closing the 2006 cache", e);
		}
	}

	/**
	 * -Dretronpcswapper.retro2006Dir, else {@link #DEFAULT_DIR}.
	 */
	static File resolveDir()
	{
		String configured = System.getProperty(DIR_PROPERTY);
		return new File(configured == null || configured.isEmpty() ? DEFAULT_DIR : configured);
	}

	/**
	 * Every definition by npc id. The ids have gaps, so this walks the archive's own file ids.
	 */
	Map<Integer, RetroNpcDefinition> npcDefinitions()
	{
		Map<Integer, RetroNpcDefinition> defs = new HashMap<>();
		Archive archive = store.getIndex(IndexType.CONFIGS).getArchive(NPC_ARCHIVE);
		if (archive == null)
		{
			return defs;
		}

		int failed = 0;
		try
		{
			for (FSFile file : archive.getFiles(store.getStorage().loadArchive(archive)).getFiles())
			{
				RetroNpcDefinition def = RetroNpcDecoder.decodeNpc(file.getFileId(), file.getContents());
				if (def == null)
				{
					failed++;
				}
				else
				{
					defs.put(file.getFileId(), def);
				}
			}
		}
		catch (IOException e)
		{
			throw new IllegalStateException("2006 NPC archive did not load", e);
		}

		if (failed > 0)
		{
			log.warn("{} 2006 NPC definitions did not decode and were dropped", failed);
		}
		return defs;
	}

	/**
	 * Every sequence that parses, by id. Frame ids are packed {@code group << 16 | file}.
	 */
	Map<Integer, RetroSeqDefinition> sequences()
	{
		Map<Integer, RetroSeqDefinition> seqs = new HashMap<>();
		Archive archive = store.getIndex(IndexType.CONFIGS).getArchive(SEQ_ARCHIVE);
		try
		{
			for (FSFile file : archive.getFiles(store.getStorage().loadArchive(archive)).getFiles())
			{
				int[][] parsed = parseSequence(file.getContents());
				if (parsed != null)
				{
					RetroSeqDefinition seq = new RetroSeqDefinition();
					seq.setId(file.getFileId());
					seq.setFrameIds(parsed[0]);
					seq.setFrameLengths(parsed[1]);
					seqs.put(file.getFileId(), seq);
				}
				else
				{
					log.debug("2006 sequence {} did not parse and was dropped", file.getFileId());
				}
			}
		}
		catch (IOException e)
		{
			throw new IllegalStateException("2006 sequence archive did not load", e);
		}
		return seqs;
	}

	/**
	 * The frames of these sequences, read with the modern loaders. Rigs sit at
	 * {@link RetroFrameDecoder#RETRO_2006_RIG_ID_BASE} plus the framemap id.
	 */
	RetroFrameIndex frames(Collection<RetroSeqDefinition> seqs) throws IOException
	{
		Map<Integer, FramemapDefinition> framemaps = new HashMap<>();
		Map<Integer, List<RetroFrameDefinition>> byFramemap = new TreeMap<>();
		Map<Integer, Integer> frameToFramemap = new HashMap<>();
		for (RetroSeqDefinition seq : seqs)
		{
			for (int packed : seq.getFrameIds())
			{
				if (frameToFramemap.containsKey(packed))
				{
					continue;
				}
				byte[] data = RetroAssetGenerator.loadFile(store, IndexType.ANIMATIONS, packed >> 16, packed & 0xFFFF);
				if (data == null || data.length < 2)
				{
					throw new IOException("2006 sequence " + seq.getId() + ": frame " + packed + " is missing");
				}
				int framemapId = ((data[0] & 0xFF) << 8) | (data[1] & 0xFF);
				FramemapDefinition framemap = framemaps.get(framemapId);
				if (framemap == null)
				{
					byte[] skeleton = RetroAssetGenerator.loadFile(store, IndexType.SKELETONS, framemapId, 0);
					if (skeleton == null)
					{
						throw new IOException("2006 framemap " + framemapId + " is missing");
					}
					framemap = new FramemapLoader().load(framemapId, skeleton);
					framemaps.put(framemapId, framemap);
				}
				FrameDefinition frame = new FrameLoader().load(framemap, packed & 0xFFFF, data);
				byFramemap.computeIfAbsent(framemapId, id -> new ArrayList<>()).add(new RetroFrameDefinition(packed,
					frame.indexFrameIds, frame.translator_x, frame.translator_y, frame.translator_z));
				frameToFramemap.put(packed, framemapId);
			}
		}

		Map<Integer, RetroFrameGroup> groups = new LinkedHashMap<>();
		for (Map.Entry<Integer, List<RetroFrameDefinition>> e : byFramemap.entrySet())
		{
			FramemapDefinition framemap = framemaps.get(e.getKey());
			groups.put(e.getKey(), new RetroFrameGroup(e.getKey(), new RetroFramemapDefinition(
				RetroFrameDecoder.RETRO_2006_RIG_ID_BASE + e.getKey(), framemap.types, framemap.frameMaps),
				e.getValue()));
		}
		return new RetroFrameIndex(groups, frameToFramemap);
	}

	/** Build-443 seq as {packed frames, lengths}; opcode 1 has a u8 count. Null if it does not parse. */
	static int[][] parseSequence(byte[] b)
	{
		if (b == null)
		{
			return null;
		}
		int[] frames = new int[0];
		int[] lengths = new int[0];
		int p = 0;
		try
		{
			while (p < b.length)
			{
				int op = b[p++] & 0xFF;
				if (op == 0)
				{
					return p == b.length ? new int[][]{frames, lengths} : null;
				}
				if (op == 1)
				{
					int n = b[p++] & 0xFF;
					lengths = new int[n];
					frames = new int[n];
					for (int i = 0; i < n; i++, p += 2)
					{
						lengths[i] = u16(b, p);
					}
					for (int i = 0; i < n; i++, p += 2)
					{
						frames[i] = u16(b, p);
					}
					for (int i = 0; i < n; i++, p += 2)
					{
						frames[i] |= u16(b, p) << 16;
					}
				}
				else if (op == 2 || op == 6 || op == 7)
				{
					p += 2;
				}
				else if (op == 3)
				{
					p += 1 + (b[p] & 0xFF);
				}
				else if (op == 5 || (op >= 8 && op <= 11))
				{
					p++;
				}
				else if (op == 12)
				{
					p += 1 + 4 * (b[p] & 0xFF);
				}
				else if (op == 13)
				{
					p += 1 + 3 * (b[p] & 0xFF);
				}
				else if (op != 4)
				{
					return null;
				}
			}
		}
		catch (ArrayIndexOutOfBoundsException e)
		{
			return null;
		}
		return null;
	}

	private static int u16(byte[] b, int p)
	{
		return ((b[p] & 0xFF) << 8) | (b[p + 1] & 0xFF);
	}

	/**
	 * Null when the id has no archive.
	 */
	ModelDefinition model(int id)
	{
		byte[] data = modelData(id);
		return data == null ? null : new ModelLoader().load(id, data);
	}

	/**
	 * One frame of a frame group on its framemap, null when either is absent. Frames and framemaps
	 * are in the modern layout.
	 */
	FrameDefinition frame(int group, int file)
	{
		try
		{
			byte[] data = RetroAssetGenerator.loadFile(store, IndexType.ANIMATIONS, group, file);
			if (data == null || data.length < 2)
			{
				return null;
			}

			int framemapId = ((data[0] & 0xFF) << 8) | (data[1] & 0xFF);
			byte[] framemapData = RetroAssetGenerator.loadFile(store, IndexType.SKELETONS, framemapId, 0);
			if (framemapData == null)
			{
				return null;
			}

			FramemapDefinition framemap = new FramemapLoader().load(framemapId, framemapData);
			return new FrameLoader().load(framemap, file, data);
		}
		catch (IOException e)
		{
			throw new IllegalStateException("2006 frame " + group + "/" + file + " did not load", e);
		}
	}

	/**
	 * The unwrapped model bytes, null when the id has no archive.
	 */
	byte[] modelData(int id)
	{
		Archive archive = store.getIndex(IndexType.MODELS).getArchive(id);
		if (archive == null)
		{
			return null;
		}

		try
		{
			return archive.decompress(store.getStorage().loadArchive(archive));
		}
		catch (IOException e)
		{
			throw new IllegalStateException("2006 model " + id + " did not load", e);
		}
	}
}
