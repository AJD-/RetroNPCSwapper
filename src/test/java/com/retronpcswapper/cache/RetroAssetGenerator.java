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

import com.retronpcswapper.RetroWall;
import com.retronpcswapper.inject.*;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPInputStream;
import net.runelite.api.gameval.AnimationID;
import net.runelite.cache.ConfigType;
import net.runelite.cache.IndexType;
import net.runelite.cache.definitions.FrameDefinition;
import net.runelite.cache.definitions.FramemapDefinition;
import net.runelite.cache.definitions.ModelDefinition;
import net.runelite.cache.definitions.SequenceDefinition;
import net.runelite.cache.definitions.loaders.FrameLoader;
import net.runelite.cache.definitions.loaders.FramemapLoader;
import net.runelite.cache.definitions.loaders.ModelLoader;
import net.runelite.cache.definitions.loaders.SequenceLoader;
import net.runelite.cache.fs.Archive;
import net.runelite.cache.fs.ArchiveFiles;
import net.runelite.cache.fs.FSFile;
import net.runelite.cache.fs.Store;

/**
 * Builds the shipped asset bundle: geometry the plugin injects, plus the rigs and clips that
 * animate it.
 *
 * <p>Meshes come from whichever cache still has them - the 2005 one for assets the live cache
 * overwrote, the live one otherwise. Clips are sourced the same way, and for the same reason: the
 * live sequences the dragons and demons name survived by id but had their frames re-authored for
 * the modern rigs, so only the 2005 frames fit those meshes. The skeleton stays on live clips
 * deliberately - it exists in both caches, which is what lets {@code RetroModelCache.verifySkinning}
 * check the skinner against the client's own {@code applyTransformations}.
 *
 * <p>The frame index the plugin is handed at draw time is an index into the <em>live</em> sequence,
 * because the client plays live sequence N even when the plugin sets it as a retro id. A 2005 clip
 * has its own, usually smaller, frame count, so {@link #resample} maps one onto the other here
 * rather than at runtime - which is why nothing in {@code src/main} has to know where a clip came
 * from.
 *
 * <p>Run with {@code ./gradlew generateRetroAssets}. Dev tooling: reads caches outside
 * {@code .runelite} and prints to the console, neither of which the shipped plugin does.
 */
public class RetroAssetGenerator
{
	private static final String CACHE_DIR_PROPERTY = "retronpcswapper.cacheDir";
	private static final String RETRO_DIR_PROPERTY = "retronpcswapper.retroDir";
	private static final String RETRO_CACHE_DIR = "retrocache/2005cache";

	/**
	 * The November 2005 cache (build 346), for what February 2005 never had. Only specs asking for
	 * {@link Source#RETRO_NOV} read it: that build re-authored the human and cow rigs, so pointing
	 * the whole run at it would change every other entry.
	 */
	private static final String RETRO_NOV_DIR_PROPERTY = "retronpcswapper.retroNovDir";
	private static final String RETRO_NOV_CACHE_DIR = "retrocache/nov2005cache";

	/** Index 1 of the RS2 cache holds models. */
	private static final int RETRO_MODEL_INDEX = 1;

	private static final Path OUTPUT_PATH =
		Paths.get("src/main/resources/com/retronpcswapper/retro-assets.dat");

	/**
	 * The dialogue emotes a human chathead plays, keyed as the client sends them to the head widget.
	 * Ids 554-617 less the four in that run that are not emotes (566, 579, 604, 609), the goblin set
	 * 580-583, which belongs to a different head rig, and the skull set 558-561: its rig (100167)
	 * moves only groups 0-2, a talking skull's jaw, so on a human head it would tear the 19-47 faces
	 * that join the jaw to the rest of the face. They were the same ids in 2005, so each clip's frames
	 * come from the sequence of the same id in the spec's own cache.
	 */
	static final int[] HUMAN_CHAT_EMOTES = {
		AnimationID.CHATQUIZ1, AnimationID.CHATQUIZ2, AnimationID.CHATQUIZ3, AnimationID.CHATQUIZ4,
		AnimationID.CHATBORED1, AnimationID.CHATBORED2, AnimationID.CHATBORED3, AnimationID.CHATBORED4,
		AnimationID.CHATHAP1, AnimationID.CHATHAP2, AnimationID.CHATHAP3, AnimationID.CHATHAP4,
		AnimationID.CHATSHOCK1, AnimationID.CHATSHOCK2, AnimationID.CHATSHOCK3, AnimationID.CHATSHOCK4,
		AnimationID.CHATCON1, AnimationID.CHATCON2, AnimationID.CHATCON3, AnimationID.CHATCON4,
		AnimationID.CHATENT1, AnimationID.CHATENT2, AnimationID.CHATENT3, AnimationID.CHATENT4,
		AnimationID.CHATNEU1, AnimationID.CHATNEU2, AnimationID.CHATNEU3, AnimationID.CHATNEU4,
		AnimationID.CHATSHIFTY1, AnimationID.CHATSHIFTY2, AnimationID.CHATSHIFTY3, AnimationID.CHATSHIFTY4,
		AnimationID.CHATSCARED1, AnimationID.CHATSCARED2, AnimationID.CHATSCARED3, AnimationID.CHATSCARED4,
		AnimationID.CHATDRUNK1, AnimationID.CHATDRUNK2, AnimationID.CHATDRUNK3, AnimationID.CHATDRUNK4,
		AnimationID.CHATLAUGH1, AnimationID.CHATLAUGH2, AnimationID.CHATLAUGH3, AnimationID.CHATLAUGH4,
		AnimationID.CHATSAD1, AnimationID.CHATSAD2, AnimationID.CHATSAD3, AnimationID.CHATSAD4,
		AnimationID.CHATANG1, AnimationID.CHATANG2, AnimationID.CHATANG3, AnimationID.CHATANG4};

	/** The goblin chathead's own four emotes. */
	static final int[] GOBLIN_CHAT_EMOTES = {
		AnimationID.CHATGOBLIN1, AnimationID.CHATGOBLIN2, AnimationID.CHATGOBLIN3, AnimationID.CHATGOBLIN4};

	private static final int[] MUMMY_CLIPS = {
		AnimationID.DESERTTREASURE_MUMMY_WALK, AnimationID.DESERTTREASURE_MUMMY_ATTACK,
		AnimationID.DESERTTREASURE_MUMMY_BLOCK, AnimationID.DESERTTREASURE_MUMMY_READY,
		AnimationID.DESERTTREASURE_MUMMY_DEATH};

	/**
	 * What to bundle. Each model id becomes its own bundle mesh; an NPC built from parts has them
	 * merged at runtime. A body mesh named by several specs is decoded and stored once.
	 */
	private static final List<Spec> SPECS = Arrays.asList(
		// Not shipped for its own sake - the skeleton exists in both caches and the client can
		// animate it, which makes it the only mesh the skinner can be checked against in game.
		// Its clips stay live for the same reason.
		new Spec("Skeleton", Source.LIVE, Source.LIVE, new int[]{2944}, new int[]{262, 259}),
		// The four firebreath clips 81-84 are bundled alongside the melee set. They are full-body
		// animations on the same rig - coverage 55% of the merged mesh, the same band as the melee
		// attack and the death - so replacing the movement pose with them outright, which is all
		// poseInjected can do until interleaving exists, is correct. DRAGON_FIREBREATH_ATTACK 86 is
		// deliberately absent: it decodes, but onto its own rig 100050 as 97 ops over 3 groups, which
		// is an upper-body overlay meant to be layered onto a movement pose. Playing it outright
		// would lock the whole dragon rigid and animate three groups, which is worse than the
		// rest-pose fallback a missing clip already gives.
		new Spec("Adult dragons", Source.RETRO, Source.RETRO,
			new int[]{2853, 2854}, new int[]{79, 80, 81, 82, 83, 84, 89, 90, 91, 92}),
		// The metal dragons are a second 2005 dragon mesh set - a body, a head and a small static
		// part - on the same rig 100049 and the same sequences, reaching 100% on the melee set just
		// as the chromatic pair does. Bronze, iron and steel are one mesh told apart by three
		// opcode 40 pairs each, so they need categoryUsesRecolors the same way the chromatics do.
		// The 2005 art left 26 body vertices (back ridge, hips) and 4 jaw vertices on the no-bone
		// group 255, so the head attack and fire breath tore them away from the animated faces
		// around them - bindStrayVertices gives them their neighbours' groups. The 20-vertex 4987
		// is the ground shadow, all on 255 by design, and stays static.
		new Spec("Metal dragons", Source.RETRO, Source.RETRO,
			new int[]{4986, 5022, 4987}, new int[]{79, 80, 81, 82, 83, 84, 89, 90, 91, 92}),
		// The King Black Dragon is the chromatic dragon body 2853 wearing a three-headed head 2855
		// in place of the single head 2854, so only the head is new geometry - 2853 is decoded once
		// and shared with the Adult dragons spec above. Its 2005 definition asks for 160/160 rather
		// than the 128 every other dragon asks for, and carries five opcode 40 pairs rather than
		// one, both of which ride in on the generated row with no code here.
		new Spec("King Black Dragon", Source.RETRO, Source.RETRO,
			new int[]{2853, 2855}, new int[]{79, 80, 81, 82, 83, 84, 89, 90, 91, 92}),
		new Spec("Lesser demons", Source.RETRO, Source.RETRO, new int[]{2943}, new int[]{63, 64, 65, 66, 67, 69}),
		new Spec("Greater and black demons", Source.RETRO, Source.RETRO, new int[]{2942}, new int[]{63, 64, 65, 66, 67, 68, 69}),
		// Nov-2005 mesh, gone from live; Nov's 63-69 are the Feb clips
		new Spec("Agrith Naar", Source.RETRO_NOV, Source.RETRO, new int[]{9990}, new int[]{63, 64, 65, 66, 67, 68, 69}),
		// The imp mesh survived the 2006 update untouched - only its frames were re-authored. The
		// geometry still comes from 2005, because identical geometry is no guarantee of an identical
		// rig, and it is the vertex groups that have to match the 2005 framemap.
		new Spec("Imps", Source.RETRO, Source.RETRO, new int[]{2887}, new int[]{168, 169, 170, 171, 172}),
		// Mesh 2998 drifted rather than being replaced - 250 verts became 252 - so compareRetroModels
		// calls it REPLACED on a magnitude it should not. The 2005 copy is taken anyway, and it also
		// drops the live-only color indices 53 and 70, which no 2005 recolor pair names and which
		// would otherwise stay grey on the body.
		new Spec("Baby dragons", Source.RETRO, Source.RETRO, new int[]{2998}, new int[]{21, 25, 26, 27, 28}),
		// The giant family is one 2005 body plus a variant head, so 2870 is decoded once and shared.
		// Clips stay LIVE: sequences 127-131 all resolve to framemap 302 and reach 100/100/100/83/95%
		// against the merged mesh, nowhere near the 47-68% that marks a re-authored rig - and 2005 and
		// live 2870 report the same 31 vertex groups over the same [0..34] range.
		new Spec("Hill giants", Source.RETRO, Source.LIVE, new int[]{2870, 2862}, new int[]{127, 128, 129, 130, 131}),
		new Spec("Fire giants", Source.RETRO, Source.LIVE, new int[]{2870, 2864, 4991, 4990}, new int[]{127, 128, 129, 130, 131}),
		new Spec("Ice giants", Source.RETRO, Source.LIVE, new int[]{2870, 2868}, new int[]{127, 128, 129, 130, 131}),
		new Spec("Moss giants", Source.RETRO, Source.LIVE, new int[]{2870, 2865, 4990}, new int[]{127, 128, 129, 130, 131}),
		new Spec("Cyclopes", Source.RETRO, Source.LIVE, new int[]{2870, 2867}, new int[]{127, 128, 129, 130, 131}),
		new Spec("Cows", Source.RETRO, Source.RETRO, new int[]{3341, 3342}, new int[]{58, 59, 60, 61, 62}),
		// The undead cow carries the metal dragons' flaw too. Of its 17 vertices on 255, the 7 inside
		// animated faces are bound to their neighbours; the other 10 are a detached 8-face cluster on
		// top of the head, joined to nothing that moves, so they stay static and cannot tear.
		new Spec("Undead cows", Source.RETRO, Source.RETRO, new int[]{5237}, new int[]{58, 59, 60, 61, 62}),
		// Sheep are the cow case: 3783, 3784 and 3787 survive in live with renumbered groups, and
		// head 3786 was redrawn
		new Spec("Sheep", Source.RETRO, Source.RETRO, new int[]{3783, 3784, 3786, 3787},
			new int[]{249, 250, 251, 252, 253}),
		// The unicorn was remodelled and re-rigged in place by Dec-2006, clips 288-292 with it
		new Spec("Unicorns", Source.RETRO, Source.RETRO, new int[]{2933},
			new int[]{288, 289, 290, 291, 292}),
		// Duck mesh 2847 is gone from live and seqs 7-9 were reused, so the frames are keyed under
		// modern ids chosen by frame count (8-frame 6819 takes seq 7 1:1)
		new Spec("Ducks", Source.RETRO, Source.RETRO, new int[]{2847},
			new int[]{AnimationID.DUCK_REWORK_WALK, AnimationID.SEAGULL_ATTACK, AnimationID.SEAGULL_DEFEND,
				AnimationID.DUCK_REWORK_DEATH},
			new int[]{7, 8, 8, 9}),
		// The small bat. Live 3782 gained a ground shadow and lost its pivot; the clips are unchanged
		new Spec("Bats", Source.RETRO, Source.LIVE, new int[]{3782}, new int[]{29, 30, 31, 35, 36}),
		// Live keeps mesh 3003, but the death and block were edited by Sep-2006
		new Spec("Penguins", Source.RETRO, Source.RETRO, new int[]{3003}, new int[]{234, 235, 236, 237, 238}),
		// Live keeps mesh 2999 but moved its clips to the Dec-2006 skavid's rig
		new Spec("Skavids", Source.RETRO, Source.RETRO, new int[]{2999}, new int[]{254, 255, 256, 257, 258}),
		// The dog family. Live keeps every mesh and clip as 2005 had them; bundled only so the one
		// no-bone vertex each dog mesh carries is bound, which the death otherwise tears. 6503 is the
		// Nov-2005 jackal and 14106 the Dec-2006 house-dog collar, both unchanged in live
		new Spec("Dogs", Source.LIVE, Source.LIVE, new int[]{2935, 2936, 4397, 4983, 4984, 6503, 14106},
			new int[]{74, 75, 76, 77, 78}),
		// The Lost Tribe cave goblins. Live keeps every mesh but re-bound two neck vertices that
		// live framemap 33 no longer moves with the body, so meshes and clips are both Nov-2005
		Spec.keyed("Cave goblins", RetroAssetBundle.NOV_HUMAN_KEY_BASE, Source.RETRO_NOV, Source.RETRO_NOV,
			new int[]{5781, 5782, 5783, 5784, 6933, 6934, 6935, 6936, 6937, 6938, 6939, 6940, 6941, 6942, 6943},
			new int[]{1783, 1784, 1785, 1786, 1787, 2118, 2119, 2120, 2121, 2123, 2124}),
		// The Thing's Dec-2006 kit; live replaced both meshes at the same ids. Clips stay LIVE:
		// their frames are the 2006 ones, and live framemap 347 only adds groups the kit lacks
		new Spec("The Thing", Source.RETRO_2006, Source.LIVE, new int[]{14084, 14085},
			new int[]{AnimationID.THE_THING_WALK, AnimationID.THE_THING_READY, AnimationID.THE_THING_SHEAR}),
		// The Dec-2006 mummies. Live still holds the bodies and these clips as 2006 left them (6279
		// with its loose vertices rebound), so they are bundled only to play ORPHAN_CLIPS' emerge.
		// One spec a body: each is a whole NPC with 58-64 texture triangles of its own
		new Spec("Mummy 1", Source.LIVE, Source.LIVE, new int[]{6277}, MUMMY_CLIPS),
		new Spec("Mummy 2", Source.LIVE, Source.LIVE, new int[]{6278}, MUMMY_CLIPS),
		new Spec("Mummy 3", Source.LIVE, Source.LIVE, new int[]{6279}, MUMMY_CLIPS),
		new Spec("Mummy 4", Source.LIVE, Source.LIVE, new int[]{6280}, MUMMY_CLIPS),
		new Spec("Mummy 5", Source.LIVE, Source.LIVE, new int[]{6281}, MUMMY_CLIPS),
		// Guards are the first subject needing 2005 clips for a reason other than re-authored frames:
		// the human meshes are byte-identical in both caches but their vertex groups were RENUMBERED.
		// 2005 bindings all sit in [0..34]; live framemap 0 is a 218-group rig. Live clips would drive
		// the right geometry off the wrong bones.
		new Spec("Guards", Source.RETRO, Source.RETRO,
			// 550 is the battleaxe the Falador axe guard carries in place of sword 519.
			//
			// 225, 301, 162, 179, 274 and 502 are the Ardougne guard - a second costume rather than
			// a recolor of the first, sharing only the boots (185). It rides on this spec's clips
			// because both costumes are 2005 human kit bound into the same range: 2005 definition
			// 32 names the same 808/819 stance and walk, and its parts bind into [0..36] the way
			// the town guard's bind into [0..34].
			new int[]{233, 246, 294, 151, 176, 254, 185, 519, 541, 550,
				225, 301, 162, 179, 274, 502},
			// A guard's combat sequences follow what it is holding, not what kind of guard it is,
			// so every weapon any registered guard carries brings its whole family. Surveyed across
			// all 40 of them, the live weapon meshes reduce to three melee classes plus a bow:
			//
			//   sword     519, 518, 23178, 46758   25 verts, 38 faces, colors 61/11200
			//   battleaxe 550                      38 verts, 56 faces, colors 61/7073
			//   mace      502, 46755               35 verts, 62 faces, colors 61/8722
			//   shield    541, 23179               36 verts, 62 faces
			//   bow       563, 23177               only on FAI_FALADOR_GUARD4_F, which takes the
			//                                      cache path and is animated by the client
			//
			// so the families below are the complete set a guard can play, and each is whole:
			//
			//   386-392  sword. 386 stab, 390 slash and 1156 shield block are what the town guard
			//            was seen playing; 387/388/391/392 complete the family for the guards that
			//            carry a sword and no shield. 1156 was once left out as undecodable, which
			//            was a truncated seq.dat rather than anything about the sequence.
			//   393-399  axe, for Falador's battleaxe guard. Seen in game: 395 and 397.
			//   400-404  blunt, for Ardougne's mace. Seen in game: 401.
			//   422-424  unarmed, for the Carnillean guards and FAI_FALADOR_GUARD3_F, who carries
			//            a shield and no weapon at all.
			new int[]{808, 819, 836, 1156,
				386, 387, 388, 389, 390, 391, 392,
				393, 394, 395, 396, 397, 398, 399,
				400, 401, 402, 403, 404,
				422, 423, 424}),
		new Spec("Skeleton mages", Source.RETRO, Source.RETRO,
			new int[]{209, 251, 292, 170, 256, 325},
			new int[]{808, 819, 836, 711, 422, 423, 424,
				422, 423, 424}),
		// Elves are 2005 human kit, the same case as the guards: ten of the seventeen parts survive in
		// the live cache vertex for vertex but were re-bound (4014: [1..33] -> [17..28]), and 4020,
		// 4022, 4023, 4027, 4028, 4030 and 4031 were edited in live as well. Everything here comes
		// from the Feb-2005 cache; the Lletya elves Feb never had follow in their own spec below.
		new Spec("Elves", Source.RETRO, Source.RETRO,
			// Definitions 1183 (bow) and 1184 (pike) share the first four; 1202
			// Arianwyn, 1679 Eluned and 1680 Islwyn make up the rest. 4044 is the bow, bound to the
			// one hand group 33; 4033 is the pike, bound to 34 like the guard's sword. 4027 is
			// Arianwyn's cloak, not a held item - it spans eight groups out to 88.
			new int[]{4014, 4015, 4018, 4020, 4021, 4022, 4023, 4024, 4025, 4027,
				4028, 4029, 4030, 4031, 4032, 4033, 4044},
			// Both 2005 warriors stand in 813. Whatever the server sends in combat plays straight
			// through, so each weapon brings its whole family:
			//
			//   426      bow
			//   428-431  spear spike, lunge, block, defense - the pike
			//   435-440  scythe block, defense, slash, lunge, spin, sweep - the halberd family the
			//            live polearm elves are built around
			//   424-425  unarmed block, for everyone who is not holding a pike
			new int[]{808, 813, 819, 836, 424, 425,
				426,
				428, 429, 430, 431,
				435, 436, 437, 438, 439, 440}),
		// The Lletya elves - townsfolk, bankers, shopkeepers, children and the Mourning's End elf
		// warriors 2359-2362 - exist only in the Nov-2005 cache. That build re-authored the human
		// rig
		// Parts are the union of Nov definitions 1777 Ilfeen, 2352-2357 (Eudav, Oronwen, the two
		// bankers, Dalldav, Gethin), 2359-2362 (the warriors) and 2363-2369 (Goreu, Ysgawyn, Arvel,
		// Mawrth, Kelyn, Eoin, Iona). Every one of them stands in 808 and walks in 819; 813 is
		// absent because no Nov elf stands in it. The combat families are the Feb elves' own.
		Spec.keyed("Elves (Nov 2005)", RetroAssetBundle.NOV_HUMAN_KEY_BASE,
			Source.RETRO_NOV, Source.RETRO_NOV,
			new int[]{480, 3194, 4016, 4020, 4021, 4023, 4025, 4028, 4029, 4030, 4031, 4032, 4033, 4044,
				6975, 6976, 6977, 6978, 6979, 6980, 6981,
				8263, 8264, 8266, 8267, 8268, 8269, 8270, 8357},
			new int[]{808, 819, 836, 424, 425,
				426,
				428, 429, 430, 431,
				435, 436, 437, 438, 439, 440}),
		// Elena is plain Feb-2005 human kit: definition 335 and 715
		new Spec("Elena", Source.RETRO, Source.RETRO,
			new int[]{390, 456, 332, 353, 440, 445, 474, 347, 438, 358},
			new int[]{808, 819, 836}),
		// Arthur's court, Feb-2005 human kit: definitions 251 Arthur, 239-247 the knights, 211/212
		// Percival, 218 Galahad, 249 Merlin, 248 Morgan, 250 the Lady of the Lake and 606 the squire.
		// 210, 513, 540, 555, 292, 170, 265, 202, 323, 162, 284, 297, 254, 163 and most of the female
		// kit were overwritten in live, so they are injection-only like the guards
		new Spec("Round Table", Source.RETRO, Source.RETRO,
			new int[]{306, 164, 179, 268, 185, 318,
				206, 210, 215, 218, 219, 225, 232, 233,
				501, 526, 252, 201, 502, 246, 521, 540, 249, 490, 486, 542, 517, 251, 518, 248, 541,
				555, 513, 240, 192, 323,
				223, 295, 162, 176, 265, 284,
				214, 292, 170, 183, 250, 553, 567, 202, 324,
				390, 472, 348, 353, 421, 358, 534, 414, 456, 332, 417,
				217, 253, 297, 254, 163, 181, 191},
			// Mordred fights with sword 513 and shield 541
			new int[]{808, 813, 819, 836, 390, 1156}),
		// Varrock, Feb-2005 human kit: definitions 882 Gypsy, 639 Romeo, 883 Sir Prysin, 648 King
		// Roald, 175 Mugger, 641 Tramp and 546 Zaff. The muggers and Surok's Roald fight unarmed;
		// Zaff casts on the dark wizards' 711
		new Spec("Varrock", Source.RETRO, Source.RETRO,
			new int[]{378, 471, 348, 353, 431, 358,
				217, 246, 292, 170, 176, 254, 181, 201,
				218, 306, 156, 185,
				215, 192, 323, 326,
				230, 310, 167, 275, 243,
				214, 249, 151,
				251, 265, 553},
			new int[]{808, 813, 819, 836, 422, 423, 424}),
		// The jail mugger is Nov-2005 definition 2697, whose angry stance 2701 Feb does not have
		Spec.keyed("Jail mugger (Nov 2005)", RetroAssetBundle.NOV_HUMAN_KEY_BASE,
			Source.RETRO_NOV, Source.RETRO_NOV,
			new int[]{230, 243, 246, 310, 167, 176, 275, 185},
			new int[]{2701, 819, 836, 422, 423, 424}),
		// Barbarian Village, Feb-2005 human kit: definitions 12 Barbarian, 17 Barbarian woman, 199
		// Gunthor and 538 Peksa. The men carry battleaxe 550 (Gunthor shield 523 too), the women
		// spear 540, so each brings its family: 393-399 axe, 428-431 spear, 1156 shield block.
		// 315 is the bare torso Atlas wears
		new Spec("Barbarians", Source.RETRO, Source.RETRO,
			new int[]{219, 252, 311, 173, 176, 274, 242, 185, 550,
				390, 469, 332, 353, 443, 361, 376, 540, 414,
				251, 299, 523,
				244,
				315},
			new int[]{808, 813, 819, 836, 1156,
				393, 394, 395, 396, 397, 398, 399,
				428, 429, 430, 431}),
		// Canifis in human form, Feb-2005 human kit: definitions 1024-1026 Man and 1027-1029 Woman.
		// 1078 is the transform they play as they turn
		new Spec("Canifis citizens", Source.RETRO, Source.RETRO,
			new int[]{217, 246, 292, 151, 176, 254, 181, 170, 267,
				235, 248,
				390, 456, 332, 353, 421, 358,
				378, 471, 431,
				393, 351, 356, 435, 414},
			new int[]{808, 819, 836, 422, 424, 1078}),
		// Dark wizards, Feb-2005 human kit: definitions 172 and 174, beard 251 or chin 246 under
		// hood 208. 711 and 716-718 are the strike, confuse, weaken and curse casts
		new Spec("Dark wizards", Source.RETRO, Source.RETRO,
			new int[]{208, 181, 251, 246, 292, 170, 176, 265},
			new int[]{808, 819, 836, 711, 716, 717, 718, 425}),
		// The large scorpion's 2005 mesh 2967 is gone from the live cache (0% vertex overlap). Its
		// 2005 sequences 244-248 (frame file 44) have been overwritten as well
		new Spec("Scorpions", Source.RETRO, Source.RETRO, new int[]{2967},
			// ready, walk, attack, defend, death - the keys the plugin sets and the client plays
			new int[]{AnimationID.SCORPION_UPDATE_READY, AnimationID.SCORPION_UPDATE_WALK,
				AnimationID.SCORPION_UPDATE_ATTACK_TAIL, AnimationID.SCORPION_UPDATE_DEFEND,
				AnimationID.SCORPION_UPDATE_DEATH},
			// the 2005 sequences whose frames fill them
			new int[]{245, 244, 246, 247, 248}),
		// Every 2005 Kalphite mesh (3849-3854) is gone from the live cache, replaced by 16-vertex
		// placeholders, and the 2005 sequences were reused (1176-1182, 1187) or re-rigged (1170, 1178,
		// 1185, 1188, 1250). So, as with the scorpion, the archetypes play the modern
		// KALPHITE_UPDATE ids and the 2005 frames are keyed under them.
		//
		// Guardian 3849, crawling queen 3850, soldier 3851 and worker/larva 3852 all ride 2005 rig
		// file 282, which addresses every group they bind
		new Spec("Kalphites", Source.RETRO, Source.RETRO, new int[]{3849, 3850, 3851, 3852},
			new int[]{
				AnimationID.KALPHITE_UPDATE_READY, AnimationID.KALPHITE_UPDATE_LORD_READY,
				AnimationID.KALPHITE_UPDATE_WALK, AnimationID.KALPHITE_UPDATE_LARVAE_WALK,
				AnimationID.KALPHITE_UPDATE_LORD_WALK,
				AnimationID.KALPHITE_UPDATE_JAWS_ATTACK, AnimationID.KALPHITE_UPDATE_LARVAE_JAWS_ATTACK,
				AnimationID.KALPHITE_UPDATE_CLAW_ATTACK, AnimationID.KALPHITE_UPDATE_CLAW_LORD_ATTACK,
				AnimationID.KALPHITE_UPDATE_RANGED_ATTACK,
				AnimationID.KALPHITE_UPDATE_DEFEND,
				AnimationID.KALPHITE_UPDATE_DEATH, AnimationID.KALPHITE_UPDATE_LARVAE_DEATH,
				AnimationID.KALPHITE_UPDATE_LORD_DEATH,
				AnimationID.KALPHITE_UPDATE_QUEEN_READY, AnimationID.KALPHITE_UPDATE_QUEEN_WALK,
				AnimationID.KALPHITE_UPDATE_QUEEN_JAWS_ATTACK, AnimationID.KALPHITE_UPDATE_QUEEN_RANGED_ATTACK,
				AnimationID.KALPHITE_UPDATE_QUEEN_DEFEND, AnimationID.KALPHITE_UPDATE_QUEEN_DEATH,
				// Old ids live re-rigged onto the modern ground framemap 1422 rather than retiring,
				// so the server may still send them
				AnimationID.KALPHITE_LIGHTNING, AnimationID.KALPHITE_LIGHTNING_DUPE,
				AnimationID.KALPHITE_ATTACK_CLAWS, AnimationID.KALPHITE_HATCHING},
			// KALPHITE_READY 1183, WALK 1189, ATTACK_MANDIBLES 1184, ATTACK_CLAWS 1185, RANGED_ATTACK
			// 1251, BLOCK 1186, DEATH 1190. The crawling queen shares the kit, and takes 1187 as her
			// death - the only other clip on the rig that ends on a corpse hold. 1188 HATCHING is a
			// larva leaving its egg, not a death
			new int[]{
				1183, 1183,
				1189, 1189,
				1189,
				1184, 1184,
				1185, 1185,
				1251,
				1186,
				1190, 1190,
				1190,
				1183, 1189,
				1184, 1251,
				1186, 1187,
				1172, 1172,
				1185, 1188}),
		// The airborne queen 3854 is the only mesh on rig file 284, the same family live
		// FLYING_QUEEN ids sit on (framemap 1425) - so they take only its clips
		new Spec("Kalphite Queen (airborne)", Source.RETRO, Source.RETRO, new int[]{3854},
			new int[]{
				AnimationID.KALPHITE_UPDATE_FLYING_QUEEN_READY_WALK,
				AnimationID.KALPHITE_UPDATE_FLYING_QUEEN_STINGER_ATTACK,
				AnimationID.KALPHITE_UPDATE_FLYING_QUEEN_RANGED_ATTACK,
				AnimationID.KALPHITE_UPDATE_FLYING_QUEEN_DEFEND,
				AnimationID.KALPHITE_UPDATE_FLYING_QUEEN_DEATH,
				AnimationID.KALPHITE_UPDATE_FLYING_QUEEN_EMERGING,
				// The same for the airborne framemap 1425
				AnimationID.KALPHITE_QUEEN_LIGHTNING, AnimationID.KALPHITE_QUEEN_ATTACK_CLAWS,
				AnimationID.KALPHITE_QUEEN_RANGED_ATTACK, AnimationID.KALPHITE_QUEEN_RANGED_ATTACK_DUPE},
			// 1176 is the 2005 def's own stand and walk, 1178 KALPHITE_QUEEN_ATTACK_CLAWS, 1250
			// KALPHITE_QUEEN_RANGED_ATTACK and 1182 the death (corpse hold). 1179 carries no attack
			// priority, so it is the block. 1181 unfolds from the single held pose of 1180, which is
			// the emerge
			new int[]{1176, 1178, 1250, 1179, 1182, 1181,
				1170, 1178,
				1250, 1250}),
		// The Feb-2005 chompy bird; its 2005 clips were re-rigged, so they are keyed under CHOMPY_UPDATE
		new Spec("Chompy birds", Source.RETRO, Source.RETRO, new int[]{3445},
			new int[]{AnimationID.CHOMPY_UPDATE_READY_AND_EXTRA, AnimationID.CHOMPY_UPDATE_WALK,
				AnimationID.CHOMPY_UPDATE_ATTACK, AnimationID.CHOMPY_UPDATE_DEFEND,
				AnimationID.CHOMPY_UPDATE_DEATH, AnimationID.CHOMPY_UPDATE_PERMADEATH,
				AnimationID.CHOMPY_UPDATE_FLY_DOWN, AnimationID.CHOMPY_UPDATE_FLY_UP},
			new int[]{1008, 1007,
				1011, 1012,
				1009, 1010,
				1014, 1015}),
		// Nov-2005 def 1832. Mesh 5780, its rig and sequences 1774-1778 are all gone from live
		Spec.keyed("Cave bugs", RetroAssetBundle.NOV_HUMAN_KEY_BASE, Source.RETRO_NOV, new int[]{5780},
			new int[]{AnimationID.MONALISK_CAVE_BUG_READY, AnimationID.MONALISK_CAVE_BUG_WALK,
				AnimationID.MONALISK_CAVE_BUG_ATTACK, AnimationID.MONALISK_CAVE_BUG_DEFEND,
				AnimationID.MONALISK_MINI_CAVE_BUG_DEATH},
			new int[]{1776, 1774, 1777, 1775, 1778}),
		// Nov-2005 def 2783, on the Temple guardian mesh live still holds. Its clips are cuts of the
		// guardian's 16-20, which the cache path plays, so they are keyed there: live 2729-2733 are
		// the modern beast's
		Spec.keyed("Dark beasts", RetroAssetBundle.NOV_HUMAN_KEY_BASE, Source.RETRO_NOV, new int[]{2934},
			new int[]{AnimationID.DM_READY, AnimationID.DM_WALK, AnimationID.DM_ATTACK,
				AnimationID.DM_BLOCK, AnimationID.DM_DEATH},
			// ready, walk, attack, block, death
			new int[]{2729, 2731, 2733, 2730, 2732}),
		// The Dec-2006 Jubbly bird under its own ids; only clips live lost are keyed onto JUBBLY_UPDATE
		new Spec("Jubbly birds", Source.RETRO_2006, Source.RETRO_2006, new int[]{13435},
			new int[]{AnimationID._100_JUBBLY_READY, AnimationID._100_JUBBLY_WALK,
				AnimationID._100_JUBBLY_DEFEND, AnimationID._100_JUBBLY_DEATH, AnimationID.CHOMPY_ATTACK,
				AnimationID.JUBBLY_UPDATE_PERMADEATH,
				AnimationID.JUBBLY_UPDATE_FLY_DOWN, AnimationID.JUBBLY_UPDATE_FLY_UP},
			new int[]{3463, 3464, 3465, 3466, 1011,
				3467,
				1014, 1015}),
		// Scenery, not an NPC: the pentagram on the Mystical wall chart, object 908. The object id
		// survives as today's Magical symbol and so does model id 2086, but the mesh behind it was
		// overwritten in 2006 and is nowhere else in the live cache. Static - no rig, no clips -
		// and flat colored, so there is no texture to carry either.
		new Spec("Mystical wall chart", Source.RETRO, Source.RETRO, new int[]{2086}, new int[]{}),
		// Scenery: the well, object 884. Model id 1410 now holds a rebuilt 265-vertex well with no
		// textures; the 2005 one (132 vertices, textures 2 and 22, both unchanged live) is nowhere
		// else in the live cache. Static, like the wall chart
		new Spec("Well", Source.RETRO, Source.RETRO, new int[]{1410}, new int[]{}),
		// Scenery: the Draynor Manor wardrobe closed (388), open (389) and open with the skeleton
		// (390). All three ids now hold rebuilt wardrobes (0-3% vertex overlap) and the 2005 meshes
		// are nowhere else in the live cache. Their texture 26 is unchanged live
		new Spec("Wardrobes", Source.RETRO, Source.RETRO, new int[]{1951, 1953, 1949}, new int[]{}),
		// Scenery: the oak, object 10820. Live 1571 is the 2005 oak touched up (61% vertex overlap,
		// 114 faces against 122), and the exact copy at 8288 is shrunk to 80/128. Texture 8 is
		// unchanged live. The magic tree needs no spec: its 2005 mesh 1693 is intact in the live cache
		new Spec("Oak tree", Source.RETRO, Source.RETRO, new int[]{1571}, new int[]{}),
		// Scenery: the picnic bench, object 611. Model id 1453 now holds a rebuilt 160-vertex bench
		// (4% vertex overlap); the 2005 one is nowhere else in the live cache. Texture 22 is unchanged
		new Spec("Picnic bench", Source.RETRO, Source.RETRO, new int[]{1453}, new int[]{}),
		// Scenery, and the first entry from the November 2005 cache: February 2005 has no dairy cow -
		// its cows were milked as NPCs. Object 8689 there is the body 8237, gone from the live cache,
		// and the stool and bucket 8239, unchanged live but taken from the same cache anyway, chewing
		// on sequence 2303. The live 2303 is that clip: DairyCowFramesTest finds every frame's values
		// identical, and the only part of the 2005 mesh the live rig moves differently is three body
		// vertices it lifts by one unit
		new Spec("Dairy cow", Source.RETRO_NOV, Source.LIVE, new int[]{8237, 8239},
			new int[]{AnimationID.COW_CHEWS_GRASS}),
		// The dialogue heads, npc.dat opcode 60, of every swapped NPC whose 2005 definition had one:
		// the Feb elves 1680 Islwyn (4011), 1202 Arianwyn (4012) and 1679 Eluned (4013), Elena (113),
		// the Carnillean guard 887 (60), and the ghosts - 491 the plain Ghost (10), the Restless
		// ghost (28, 78), the Gardener ghost (5179) and the Port Phasmatys townsfolk (5202-5205) -
		// and Arthur's court, whose heads follow, then the Gypsy's 103 and the barbarians' 75 and 101,
		// Canifis' 67, 115 and 131 with the 3483/3484 hair they add, the werewolf guard's 5188 and
		// the skavids' unrigged 146.
		// Drawn by the chathead overlay, posed by the human emotes from the same cache
		new Spec("Chatheads", Source.RETRO, Source.RETRO,
			new int[]{4011, 4012, 4013, 113, 60, 10, 28, 78, 5179, 5202, 5203, 5204, 5205,
				46, 49, 81, 53, 84, 43, 56, 65, 83, 66, 80, 57, 52, 82, 44, 35, 59, 55, 85, 34,
				103, 75, 101,
				67, 115, 131, 3483, 3484, 5188, 146},
			HUMAN_CHAT_EMOTES),
		// The Lletya elves' heads. Nov re-authored the human rig, heads included, so these and their
		// emotes sit in the Nov namespace beside the bodies. 41 is Gethin's chef's hat, the second
		// part of his head. 5798 and 6954-6957 are the cave goblins', which bind the human head's
		// groups rather than the goblin's
		Spec.keyed("Chatheads (Nov 2005)", RetroAssetBundle.NOV_HUMAN_KEY_BASE,
			Source.RETRO_NOV, Source.RETRO_NOV,
			new int[]{4011, 4012, 4013, 8257, 8258, 8259, 8260, 8261, 41, 5798, 6954, 6955, 6956, 6957},
			HUMAN_CHAT_EMOTES),
		// The armoured goblins' heads, 298 green (142) and 299 red (144), which the Goblin guard 489
		// shares, and General Bentnoze's 145. Their own rig and emotes, so a namespace of their own
		Spec.keyed("Goblin chatheads", RetroAssetBundle.GOBLIN_CHATHEAD_KEY_BASE,
			Source.RETRO, Source.RETRO, new int[]{142, 144, 145}, GOBLIN_CHAT_EMOTES),
		// The 2006 goblins' extra head parts, on the same head rig, so posed by the Feb emotes above
		Spec.keyed("Goblin chatheads (2006)", RetroAssetBundle.GOBLIN_CHATHEAD_KEY_BASE,
			Source.RETRO_2006, Source.RETRO_2006, new int[]{15550, 15551, 15552}, new int[]{}),
		// The Guardian mummy's 2006 head. It binds group 33, which only the re-authored Nov human
		// head rig moves, so it sits with the Nov heads and is posed by their emotes
		Spec.keyed("Mummy chathead", RetroAssetBundle.NOV_HUMAN_KEY_BASE,
			Source.RETRO_2006, Source.RETRO_2006, new int[]{16347}, new int[]{}),
		// Scenery: Varrock's stone walls, the live meshes repainted in the 2005 brick texture. The
		// 2007 rework placed new objects rather than changing the 2005 ones, so there is no 2005
		// mesh to restore on today's layout; the live shapes keep their windows, battlements and ends
		Spec.keyed("Varrock walls", RetroAssetBundle.REPAINTED_WALL_KEY_BASE,
				Source.LIVE_REPAINTED, Source.LIVE_REPAINTED,
				wallModels(RetroWall.Family.VARROCK, RetroWall.Family.FALADOR, RetroWall.Family.VARROCK_ROOF), new int[]{}),
		// The same live shapes again where the poor quarter shares one: its own stone and texture
		Spec.keyed("Varrock poor walls", RetroAssetBundle.REPAINTED_WALL_KEY_BASE + RetroWall.Family.VARROCK_POOR.keyOffset(),
				Source.LIVE_REPAINTED, Source.LIVE_REPAINTED,
				wallModels(RetroWall.Family.VARROCK_POOR), new int[]{}),
		// The live window walls again, as the plain wall of their kit with the 2005 window hung on it
		Spec.keyed("Varrock windows", RetroAssetBundle.REPAINTED_WALL_KEY_BASE + RetroWall.WINDOW_KEY_OFFSET,
				Source.LIVE_WINDOWED, Source.LIVE_WINDOWED,
				windowModels(RetroWall.Family.VARROCK), new int[]{}),
		Spec.keyed("Varrock poor windows", RetroAssetBundle.REPAINTED_WALL_KEY_BASE + RetroWall.WINDOW_KEY_OFFSET
				+ RetroWall.Family.VARROCK_POOR.keyOffset(),
				Source.LIVE_WINDOWED, Source.LIVE_WINDOWED,
				windowModels(RetroWall.Family.VARROCK_POOR), new int[]{}),
		// The plain castle and city walls again with the 2005 arrow slit on a face, the other, or both
		Spec.keyed("Varrock arrow slits (front)", RetroAssetBundle.REPAINTED_WALL_KEY_BASE + RetroWall.SLIT_FRONT * RetroWall.VARIANT_KEY_STEP,
				Source.LIVE_SLITTED, Source.LIVE_SLITTED, slitModels(RetroWall.SLIT_FRONT), new int[]{}),
		Spec.keyed("Varrock arrow slits (back)", RetroAssetBundle.REPAINTED_WALL_KEY_BASE + RetroWall.SLIT_BACK * RetroWall.VARIANT_KEY_STEP,
				Source.LIVE_SLITTED, Source.LIVE_SLITTED, slitModels(RetroWall.SLIT_BACK), new int[]{}),
		Spec.keyed("Varrock arrow slits (both)",
				RetroAssetBundle.REPAINTED_WALL_KEY_BASE + (RetroWall.SLIT_FRONT | RetroWall.SLIT_BACK) * RetroWall.VARIANT_KEY_STEP,
				Source.LIVE_SLITTED, Source.LIVE_SLITTED, slitModels(RetroWall.SLIT_FRONT | RetroWall.SLIT_BACK), new int[]{}),
		// Gypsy Aris' tent: the live pieces in the 2005 tent's colours, the 2005 pieces under the
		// live ones they replace, and the 2005 wall once more with its pole
		Spec.keyed("Varrock tent", RetroAssetBundle.REPAINTED_WALL_KEY_BASE + RetroWall.Family.VARROCK_TENT.keyOffset(),
				Source.LIVE_REPAINTED, Source.LIVE_REPAINTED,
				wallModels(RetroWall.Family.VARROCK_TENT), new int[]{}),
		Spec.keyed("Varrock tent (2005)", RetroAssetBundle.REPAINTED_WALL_KEY_BASE + RetroWall.Family.VARROCK_TENT.keyOffset()
				+ RetroWall.WINDOW_KEY_OFFSET,
				Source.LIVE_RETRO, Source.LIVE_RETRO, retroModels(0), new int[]{}),
		Spec.keyed("Varrock tent pole", RetroAssetBundle.REPAINTED_WALL_KEY_BASE + RetroWall.Family.VARROCK_TENT.keyOffset()
				+ RetroWall.WINDOW_KEY_OFFSET + RetroWall.TENT_POLE_VARIANT * RetroWall.VARIANT_KEY_STEP,
				Source.LIVE_RETRO, Source.LIVE_RETRO, retroModels(RetroWall.TENT_POLE_VARIANT), new int[]{})
	);

	/**
	 * Clips whose frames survive in the live cache under no sequence. The 2006 mummy emerge: live
	 * reworked sequences 1930-1933 in place and left the old frame groups behind. Keyed by both
	 * modern sets, one of which the client plays.
	 */
	static final List<OrphanClip> ORPHAN_CLIPS = Arrays.asList(
		new OrphanClip(AnimationID.MUMMY_UPDATE_EMERGE_NORTH, 7241, 3),
		new OrphanClip(AnimationID.DESERTTREASURE_MUMMY_EMERGE, 7241, 3),
		new OrphanClip(AnimationID.MUMMY_UPDATE_EMERGE_EAST, 7244, 3),
		new OrphanClip(AnimationID.DESERTTREASURE_MUMMY_EMERGE_EAST, 7244, 3),
		new OrphanClip(AnimationID.MUMMY_UPDATE_EMERGE_SOUTH, 7249, 3),
		new OrphanClip(AnimationID.DESERTTREASURE_MUMMY_EMERGE_SOUTH, 7249, 3),
		new OrphanClip(AnimationID.MUMMY_UPDATE_EMERGE_WEST, 7242, 3),
		new OrphanClip(AnimationID.DESERTTREASURE_MUMMY_EMERGE_WEST, 7242, 3)
	);

	enum Source
	{
		LIVE,
		RETRO,
		/**
		 * The November 2005 cache. Its clips are decoded onto rig ids of their own, see
		 * {@link RetroFrameDecoder#RETRO_NOV_RIG_ID_BASE}.
		 */
		RETRO_NOV,
		/**
		 * The Dec-2006 cache. Its clips are read with the modern loaders onto rig ids of their own, see
		 * {@link RetroFrameDecoder#RETRO_2006_RIG_ID_BASE}.
		 */
		RETRO_2006,
		/** The live cache, repainted by {@link RetroWallRepainter}. Meshes only. */
		LIVE_REPAINTED,
		/** A live wall repainted, with a 2005 window hung on it. Meshes only. */
		LIVE_WINDOWED,
		/** A live wall repainted, with 2005 arrow slits on the faces its key names. Meshes only. */
		LIVE_SLITTED,
		/** The 2005 model drawn in a live one's place, under the live one's id. Meshes only. */
		LIVE_RETRO
	}

	/** The live models that carry a slit variant. */
	private static int[] slitModels(int faces)
	{
		return RetroWall.slitKeys().stream()
			.filter(key -> key / RetroWall.VARIANT_KEY_STEP == faces)
			.mapToInt(key -> key % RetroWall.VARIANT_KEY_STEP)
			.toArray();
	}

	/** The tent's live models that a 2005 one replaces, or the one that carries a variant. */
	private static int[] retroModels(int variant)
	{
		int offset = RetroWall.Family.VARROCK_TENT.keyOffset() + RetroWall.WINDOW_KEY_OFFSET;
		if (variant != 0)
		{
			return new int[]{RetroWall.tentPoleKey() - variant * RetroWall.VARIANT_KEY_STEP - offset};
		}
		return RetroWall.retroKeys().keySet().stream().mapToInt(key -> key - offset).toArray();
	}

	/** A plain wall repainted, with the 2005 arrow slit on the faces its key's variant names. */
	static ModelDefinition slitted(Store store, RetroCacheReader retro, Map<Integer, RetroLocDefinition> locs, int key, int modelId)
	{
		ModelDefinition plain = decodeLiveModel(store, modelId);
		ModelDefinition slit = decoration(retro, locs.get(RetroWall.ARROW_SLIT));
		if (plain == null || slit == null)
		{
			return null;
		}
		ModelDefinition hung = RetroWallRepainter.slit(RetroWallRepainter.repaint(plain, RetroWall.Family.VARROCK), slit,
			key / RetroWall.VARIANT_KEY_STEP);
		hung.id = modelId;
		return hung;
	}

	/** The 2005 model a key stands for; the tent wall with its pole, where the key names that variant. */
	static ModelDefinition retroPart(RetroCacheReader retro, int key, int modelId)
	{
		Integer retroModel = RetroWall.retroKeys().get(key % RetroWall.VARIANT_KEY_STEP);
		ModelDefinition part = retroModel == null ? null : decodeRetroModel(retro, retroModel);
		if (part != null && key / RetroWall.VARIANT_KEY_STEP == RetroWall.TENT_POLE_VARIANT)
		{
			ModelDefinition pole = decodeRetroModel(retro, RetroWall.TENT_POLE);
			part = pole == null ? null : RetroWallRepainter.with(part, pole, RetroWall.TENT_POLE_TURNS);
		}
		if (part != null)
		{
			part.id = modelId;
		}
		return part;
	}

	/** The live window models a family's walls draw with a 2005 window. */
	private static int[] windowModels(RetroWall.Family family)
	{
		return RetroWall.windowKeys().entrySet().stream()
			.filter(entry -> entry.getValue().getFamily() == family)
			.mapToInt(entry -> entry.getKey() - RetroWall.WINDOW_KEY_OFFSET - family.keyOffset())
			.toArray();
	}

	/** The wall a windowed key stands for, as its plain sibling repainted with the 2005 window on both faces. */
	static ModelDefinition windowed(Store store, RetroCacheReader retro, Map<Integer, RetroLocDefinition> locs,
		int windowKey, int modelId)
	{
		RetroWall wall = RetroWall.windowKeys().get(windowKey);
		ModelDefinition plain = decodeLiveModel(store, wall.plainFor(modelId));
		ModelDefinition outside = decoration(retro, locs.get(wall.getWindow().getOutside()));
		ModelDefinition inside = decoration(retro, locs.get(wall.getWindow().getInside()));
		if (plain == null || outside == null || inside == null)
		{
			return null;
		}
		ModelDefinition hung = RetroWallRepainter.hang(RetroWallRepainter.repaint(plain, wall.getFamily()), outside, inside);
		hung.id = modelId;
		return hung;
	}

	/** A 2005 wall decoration's model, in its definition's colours. */
	private static ModelDefinition decoration(RetroCacheReader retro, RetroLocDefinition def)
	{
		ModelDefinition model = def == null || def.getModels() == null ? null : decodeRetroModel(retro, def.getModels()[0]);
		short[] find = def == null ? null : def.getOriginalColors();
		for (int i = 0; model != null && find != null && i < find.length; i++)
		{
			for (int f = 0; f < model.faceCount; f++)
			{
				if (model.faceColors[f] == find[i])
				{
					model.faceColors[f] = def.getReplacementColors()[i];
				}
			}
		}
		return model;
	}

	/** The live models the families' walls draw. */
	private static int[] wallModels(RetroWall.Family... families)
	{
		List<RetroWall.Family> wanted = Arrays.asList(families);
		return RetroWall.meshKeys().stream()
			.filter(key -> wanted.contains(RetroWall.familyOfKey(key)))
			.mapToInt(RetroWall::modelOfKey)
			.toArray();
	}

	public static void main(String[] args) throws IOException
	{
		File liveDir = resolveLiveCacheDir();
		if (liveDir == null)
		{
			System.err.println("Could not find the live OSRS cache; pass one with -PcacheDir=<path>");
			System.exit(1);
			return;
		}

		File retroDir = resolveRetroCacheDir();
		RetroCacheReader retro = new RetroCacheReader(retroDir);
		if (!retro.init())
		{
			System.err.println("Could not read the 2005 cache at " + retroDir.getAbsolutePath()
				+ " - it is untracked, so copy it in before running this.");
			System.exit(1);
			return;
		}

		File retroNovDir = resolveRetroNovCacheDir();
		RetroCacheReader retroNov = new RetroCacheReader(retroNovDir);
		if (!retroNov.init())
		{
			retro.close();
			System.err.println("Could not read the November 2005 cache at " + retroNovDir.getAbsolutePath()
				+ " - extract the cache/ folder of the b346 OpenRS2 zip there, or pass one with -PretroNovDir=<path>.");
			System.exit(1);
			return;
		}

		Retro2006CacheReader retro2006 = null;
		if (SPECS.stream().anyMatch(spec -> spec.source == Source.RETRO_2006 || spec.clipSource == Source.RETRO_2006))
		{
			File retro2006Dir = Retro2006CacheReader.resolveDir();
			retro2006 = Retro2006CacheReader.open(retro2006Dir);
			if (retro2006 == null)
			{
				retro.close();
				retroNov.close();
				System.err.println("Could not read the December 2006 cache at " + retro2006Dir.getAbsolutePath()
					+ " - extract the OpenRS2 233 disk.zip there flat (main_file_cache.dat2 and the idx files directly"
					+ " inside), or pass one with -Pretro2006Dir=<path>.");
				System.exit(1);
				return;
			}
		}

		try (Store store = new Store(liveDir))
		{
			store.load();

			RetroAssetBundle bundle = build(store, retro, retroNov, retro2006);
			write(bundle);
			RetroRoofMapGenerator.write(RetroRoofMapGenerator.build(retro, RetroLocDecoder.decodeDefinitions(retroDir)));
			RetroSlitMapGenerator.write(RetroSlitMapGenerator.build(retro));
		}
		finally
		{
			retro.close();
			retroNov.close();
			if (retro2006 != null)
			{
				retro2006.close();
			}
		}
	}

	static RetroAssetBundle build(Store store, RetroCacheReader retro, RetroCacheReader retroNov,
		Retro2006CacheReader retro2006) throws IOException
	{
		Map<Integer, RetroMesh> meshes = new LinkedHashMap<>();
		Map<Integer, RetroRig> rigs = new LinkedHashMap<>();
		Map<Integer, RetroClip> clips = new LinkedHashMap<>();

		RetroFrameIndex retroFrames = null;
		Map<Integer, RetroSeqDefinition> retroSequences = null;
		if (SPECS.stream().anyMatch(spec -> spec.clipSource == Source.RETRO && spec.sequenceIds.length > 0))
		{
			retroFrames = RetroFrameDecoder.decodeAll(retro);
			retroSequences = decodeRetroSequences(retro);
			System.out.println("2005 animations: " + retroFrames.getFrameCount() + " frames in "
				+ retroFrames.getGroups().size() + " groups, " + retroSequences.size() + " sequences");
		}

		RetroFrameIndex novFrames = null;
		Map<Integer, RetroSeqDefinition> novSequences = null;
		if (SPECS.stream().anyMatch(spec -> spec.clipSource == Source.RETRO_NOV && spec.sequenceIds.length > 0))
		{
			novFrames = RetroFrameDecoder.decodeAll(retroNov, RetroFrameDecoder.RETRO_NOV_RIG_ID_BASE);
			novSequences = decodeRetroSequences(retroNov);
			System.out.println("Nov-2005 animations: " + novFrames.getFrameCount() + " frames in "
				+ novFrames.getGroups().size() + " groups, " + novSequences.size() + " sequences");
		}

		RetroFrameIndex frames2006 = null;
		Map<Integer, RetroSeqDefinition> sequences2006 = null;
		if (SPECS.stream().anyMatch(spec -> spec.clipSource == Source.RETRO_2006 && spec.sequenceIds.length > 0))
		{
			sequences2006 = retro2006.sequences();
			List<RetroSeqDefinition> wanted = new ArrayList<>();
			for (Spec spec : SPECS)
			{
				for (int seq = 0; spec.clipSource == Source.RETRO_2006 && seq < spec.sequenceIds.length; seq++)
				{
					RetroSeqDefinition def = sequences2006.get(spec.retroSequenceIds[seq]);
					if (def != null)
					{
						wanted.add(def);
					}
				}
			}
			frames2006 = retro2006.frames(wanted);
			System.out.println("Dec-2006 animations: " + frames2006.getFrameCount() + " frames on "
				+ frames2006.getGroups().size() + " framemaps, " + sequences2006.size() + " sequences");
		}

		// Which spec first claimed a shared id, so a second spec asking for it from the other cache
		// is caught here rather than silently taking whichever was written last
		Map<Integer, Spec> meshOwners = new LinkedHashMap<>();
		Map<Integer, RetroLocDefinition> retroLocs = RetroLocDecoder.decodeDefinitions(retro);
		Map<Integer, Spec> clipOwners = new LinkedHashMap<>();
		boolean complete = true;

		for (Spec spec : SPECS)
		{
			System.out.println(spec.label);

			for (int modelId : spec.modelIds)
			{
				// The bundle key; the cache is still read at the model id itself
				int key = spec.keyBase + modelId;
				Spec owner = meshOwners.get(key);
				if (owner != null)
				{
					if (owner.source != spec.source)
					{
						System.err.println("  model " + key + " is claimed by " + owner.label
							+ " from the " + owner.source + " cache and by " + spec.label
							+ " from the " + spec.source + " cache");
						complete = false;
					}
					System.out.println("  mesh " + key + "  (shared with " + owner.label + ")");
					continue;
				}

				ModelDefinition part;
				switch (spec.source)
				{
					case RETRO:
						part = decodeRetroModel(retro, modelId);
						break;
					case RETRO_NOV:
						part = decodeRetroModel(retroNov, modelId);
						break;
					case RETRO_2006:
						part = retro2006.model(modelId);
						break;
					case LIVE_REPAINTED:
						part = decodeLiveModel(store, modelId);
						part = part == null || RetroWall.isKept(modelId) ? part
							: RetroWallRepainter.repaint(part, RetroWall.familyOfKey(key - RetroAssetBundle.REPAINTED_WALL_KEY_BASE));
						break;
					case LIVE_WINDOWED:
						part = windowed(store, retro, retroLocs, key - RetroAssetBundle.REPAINTED_WALL_KEY_BASE, modelId);
						break;
					case LIVE_SLITTED:
						part = slitted(store, retro, retroLocs, key - RetroAssetBundle.REPAINTED_WALL_KEY_BASE, modelId);
						break;
					case LIVE_RETRO:
						part = retroPart(retro, key - RetroAssetBundle.REPAINTED_WALL_KEY_BASE, modelId);
						break;
					default:
						part = decodeLiveModel(store, modelId);
				}

				if (part == null)
				{
					System.err.println("  " + spec.label + ": model " + modelId + " could not be decoded");
					complete = false;
					continue;
				}

				RetroMesh mesh = toMesh(key, part);
				meshes.put(key, mesh);
				meshOwners.put(key, spec);

				System.out.println("  mesh " + key
					+ "  verts=" + mesh.getVerticesCount()
					+ " faces=" + mesh.getFaceCount()
					+ " rigged=" + mesh.isRigged());
			}

			// The renderer addresses a face's texture triangle as a byte, and 255 is the value that
			// means "no triangle", so a merged NPC can carry 254 of them at most. Checked here
			// rather than at the merge, which runs per spawn on the client thread and could only
			// degrade the mapping it was asked to preserve.
			// Repainted walls are drawn one mesh at a time, never merged, so for them the limit is per mesh
			int triangles = 0;
			for (int modelId : spec.modelIds)
			{
				RetroMesh mesh = meshes.get(spec.keyBase + modelId);
				int count = mesh == null ? 0 : mesh.getTextureTriangleCount();
				triangles = spec.source == Source.LIVE_REPAINTED || spec.source == Source.LIVE_WINDOWED
					|| spec.source == Source.LIVE_SLITTED || spec.source == Source.LIVE_RETRO
					? Math.max(triangles, count) : triangles + count;
			}
			if (triangles >= 0xFF)
			{
				System.err.println("  " + spec.label + " merges to " + triangles
					+ " texture triangles, past the 254 a face index can name");
				complete = false;
			}
			if (triangles > 0)
			{
				System.out.println("  texture triangles: " + triangles);
			}

			for (int seq = 0; seq < spec.sequenceIds.length; seq++)
			{
				int sequenceId = spec.sequenceIds[seq];
				int retroSequenceId = spec.retroSequenceIds[seq];
				int key = spec.keyBase + sequenceId;
				Spec owner = clipOwners.get(key);
				if (owner != null)
				{
					if (owner.clipSource != spec.clipSource)
					{
						System.err.println("  sequence " + key + " is claimed by " + owner.label
							+ " from the " + owner.clipSource + " cache and by " + spec.label
							+ " from the " + spec.clipSource + " cache");
						complete = false;
					}
					else if (owner.retroSequenceFor(sequenceId) != retroSequenceId)
					{
						// The same cache, but different frames under one key - one spec would silently
						// play the other's animation
						System.err.println("  sequence " + key + " is claimed by " + owner.label
							+ " from sequence " + owner.retroSequenceFor(sequenceId) + " and by " + spec.label
							+ " from sequence " + retroSequenceId);
						complete = false;
					}
					continue;
				}

				// Spelled out per source: a Nov clip that quietly took the live path would animate the
				// Nov mesh off the live rig, which is exactly the mismatch the Nov spec exists to avoid
				Map<Integer, RetroSeqDefinition> sourceSequences;
				RetroClip clip;
				switch (spec.clipSource)
				{
					case RETRO:
						sourceSequences = retroSequences;
						clip = buildRetroClip(store, sequenceId, retroSequenceId, key,
							retroFrames, retroSequences, rigs);
						break;
					case RETRO_NOV:
						sourceSequences = novSequences;
						clip = buildRetroClip(store, sequenceId, retroSequenceId, key,
							novFrames, novSequences, rigs);
						break;
					case RETRO_2006:
						sourceSequences = sequences2006;
						clip = buildRetroClip(store, sequenceId, retroSequenceId, key,
							frames2006, sequences2006, rigs);
						break;
					case LIVE:
						sourceSequences = null;
						clip = buildClip(store, sequenceId, rigs);
						break;
					default:
						throw new IllegalStateException(spec.label + ": no clip path for " + spec.clipSource);
				}

				if (clip == null)
				{
					System.err.println("  sequence " + key + " could not be decoded");
					complete = false;
					continue;
				}

				clips.put(key, clip);
				clipOwners.put(key, spec);
				System.out.println("  clip " + key + "  frames=" + clip.getFrameCount()
					+ " rig=" + clip.getRigId()
					+ (sourceSequences != null
						? "  (" + spec.clipSource
							+ (retroSequenceId != sequenceId ? " sequence " + retroSequenceId : "")
							+ ", from " + sourceSequences.get(retroSequenceId).getFrameIds().length
							+ " source frames)"
						: ""));
			}
		}

		System.out.println("Orphaned clips");
		for (OrphanClip orphan : ORPHAN_CLIPS)
		{
			RetroClip clip = clips.containsKey(orphan.sequenceId)
				? null
				: buildOrphanClip(store, orphan.sequenceId, orphan.frameGroup, orphan.frameLength, rigs);
			if (clip == null)
			{
				System.err.println("  sequence " + orphan.sequenceId + " is already claimed, or frame group "
					+ orphan.frameGroup + " could not be decoded");
				complete = false;
				continue;
			}

			clips.put(orphan.sequenceId, clip);
			System.out.println("  clip " + orphan.sequenceId + "  frames=" + clip.getFrameCount()
				+ " rig=" + clip.getRigId() + "  (live frame group " + orphan.frameGroup + ")");
		}

		// buildInjected refuses a partial part set rather than drawing a headless NPC, so a bundle
		// missing one head would silently disable a whole category at runtime. Catch it here.
		if (!complete)
		{
			throw new IOException("The bundle is incomplete; see the errors above");
		}

		return new RetroAssetBundle(meshes, rigs, clips);
	}

	/** Opens {@link #toMesh} to RetroAssetGeneratorTest, which checks it against legacyToMesh. */
	static RetroMesh toMeshForTest(int meshId, ModelDefinition part)
	{
		return toMesh(meshId, part);
	}

	/**
	 * Converts one decoded model into the bundle mesh form.
	 *
	 * <p>Parts are stored individually, under their own model ids, and merged at runtime by
	 * {@link com.retronpcswapper.inject.RetroMeshMerger}. Merging here instead would have to store
	 * the result under one part id, which cannot express an NPC family that shares a body mesh and
	 * differs only by head - every variant would collide on the same key.
	 */
	private static RetroMesh toMesh(int meshId, ModelDefinition part)
	{
		part.computeAnimationTables();

		float[] vx = new float[part.vertexCount];
		float[] vy = new float[part.vertexCount];
		float[] vz = new float[part.vertexCount];
		for (int v = 0; v < part.vertexCount; v++)
		{
			vx[v] = part.vertexX[v];
			vy[v] = part.vertexY[v];
			vz[v] = part.vertexZ[v];
		}

		int[][] partGroups = part.getVertexGroups();
		int[][] vertexGroups = new int[partGroups == null ? 0 : partGroups.length][];
		for (int group = 0; group < vertexGroups.length; group++)
		{
			int[] members = partGroups[group];
			vertexGroups[group] = members == null ? new int[0] : members.clone();
		}
		vertexGroups = bindStrayVertices(meshId, vertexGroups,
			part.faceIndices1, part.faceIndices2, part.faceIndices3);

		checkTextureMapping(meshId, part);

		return new RetroMesh(meshId, part.priority, vx, vy, vz,
			part.faceIndices1.clone(), part.faceIndices2.clone(), part.faceIndices3.clone(),
			part.faceColors.clone(),
			part.faceRenderTypes == null ? null : part.faceRenderTypes.clone(),
			part.faceTransparencies == null ? null : part.faceTransparencies.clone(),
			part.faceRenderPriorities == null ? null : part.faceRenderPriorities.clone(),
			part.faceTextures == null ? null : part.faceTextures.clone(),
			part.textureCoords == null ? null : part.textureCoords.clone(),
			vertexIndices(part.texIndices1), vertexIndices(part.texIndices2),
			vertexIndices(part.texIndices3),
			vertexGroups);
	}

	/**
	 * Texture triangle corners as vertex indices. The cache reads them with
	 * {@code readUnsignedShort} into a {@code short[]}, so anything past 32767 comes back negative
	 * and has to be unmasked - the loader's own comparisons do the same.
	 */
	private static int[] vertexIndices(short[] corners)
	{
		if (corners == null)
		{
			return null;
		}

		int[] indices = new int[corners.length];
		for (int i = 0; i < corners.length; i++)
		{
			indices[i] = corners[i] & 0xFFFF;
		}
		return indices;
	}

	/**
	 * Refuses geometry whose texture mapping the injected path cannot reproduce.
	 *
	 * <p>{@link RetroModel} carries the per-face triangle index and the triangles, which is what
	 * simple projection needs and all the 2005 format ever produces - {@code decodeOldFormat} sets
	 * every render type to 0. A live-sourced mesh can name the later types, and drawing one of
	 * those as if it were simple projection is the same silent wrongness this whole change is
	 * fixing, so it stops the build instead.
	 */
	private static void checkTextureMapping(int meshId, ModelDefinition part)
	{
		if (part.textureRenderTypes == null)
		{
			return;
		}

		for (int triangle = 0; triangle < part.textureRenderTypes.length; triangle++)
		{
			if (part.textureRenderTypes[triangle] != 0)
			{
				throw new IllegalStateException("Model " + meshId + " texture triangle " + triangle
					+ " uses render type " + part.textureRenderTypes[triangle]
					+ "; only simple projection (0) can be injected");
			}
		}
	}

	/**
	 * The old model format's "no bone" group. No 2005 rig names it, so a vertex bound here holds its
	 * rest position whatever clip plays.
	 */
	private static final int NO_BONE = 255;

	/**
	 * Binds each vertex a 2005 mesh left on {@link #NO_BONE} to the group most of its face-neighbours
	 * use, wherever it shares a face with a vertex that animates.
	 *
	 * <p>A vertex on 255 never moves, so a face joining it to animated vertices tears as soon as they
	 * swing. The metal dragon's back ridge, hips and jaw did exactly that on the head attack and fire
	 * breath, and the undead cow carries the same flaw. The 2005 client drew them the same way - no
	 * rig of that era names 255 - so this corrects the art rather than restoring what shipped.
	 *
	 * <p>A part made only of 255 vertices, such as the metal dragon's ground shadow 4987, shares no
	 * face with an animated vertex and is returned untouched. Stray vertices chained to each other
	 * resolve over repeated passes; each pass decides every vertex before applying any, and a tie goes
	 * to the lower group, so the result does not depend on vertex order.
	 */
	static int[][] bindStrayVertices(int meshId, int[][] groups, int[] faces1, int[] faces2, int[] faces3)
	{
		if (groups == null || groups.length <= NO_BONE
			|| groups[NO_BONE] == null || groups[NO_BONE].length == 0)
		{
			return groups;
		}

		int vertexCount = 0;
		for (int[] members : groups)
		{
			for (int vertex : members == null ? new int[0] : members)
			{
				vertexCount = Math.max(vertexCount, vertex + 1);
			}
		}
		for (int face = 0; face < faces1.length; face++)
		{
			vertexCount = Math.max(vertexCount,
				Math.max(faces1[face], Math.max(faces2[face], faces3[face])) + 1);
		}

		int[] owner = new int[vertexCount];
		Arrays.fill(owner, -1);
		for (int group = 0; group < groups.length; group++)
		{
			for (int vertex : groups[group] == null ? new int[0] : groups[group])
			{
				owner[vertex] = group;
			}
		}

		List<Integer> reboundVertices = new ArrayList<>();
		boolean changed = true;
		while (changed)
		{
			int[][] tally = new int[vertexCount][];
			for (int face = 0; face < faces1.length; face++)
			{
				int[] corners = {faces1[face], faces2[face], faces3[face]};
				for (int corner : corners)
				{
					if (owner[corner] != NO_BONE)
					{
						continue;
					}
					for (int neighbour : corners)
					{
						int group = owner[neighbour];
						if (group >= 0 && group != NO_BONE)
						{
							if (tally[corner] == null)
							{
								tally[corner] = new int[groups.length];
							}
							tally[corner][group]++;
						}
					}
				}
			}

			changed = false;
			for (int vertex = 0; vertex < vertexCount; vertex++)
			{
				if (tally[vertex] == null)
				{
					continue;
				}
				int best = 0;
				for (int group = 1; group < tally[vertex].length; group++)
				{
					if (tally[vertex][group] > tally[vertex][best])
					{
						best = group;
					}
				}
				owner[vertex] = best;
				reboundVertices.add(vertex);
				changed = true;
			}
		}

		if (reboundVertices.isEmpty())
		{
			return groups;
		}

		// Keep every untouched group's member order, so meshes without strays encode identically
		int[][] rebound = new int[groups.length][];
		for (int group = 0; group < groups.length; group++)
		{
			List<Integer> members = new ArrayList<>();
			for (int vertex : groups[group] == null ? new int[0] : groups[group])
			{
				if (owner[vertex] == group)
				{
					members.add(vertex);
				}
			}
			for (int vertex : reboundVertices)
			{
				if (owner[vertex] == group)
				{
					members.add(vertex);
				}
			}
			rebound[group] = members.stream().mapToInt(Integer::intValue).toArray();
		}

		System.out.println("  mesh " + meshId + ": bound " + reboundVertices.size()
			+ " vertices off the no-bone group 255, " + rebound[NO_BONE].length + " stay static");
		return rebound;
	}

	/**
	 * The merge as it stood before it moved to {@code RetroMeshMerger}: a plain concatenation, each
	 * part keeping its own vertices. Kept as the reference {@code RetroAssetGeneratorTest} checks
	 * the runtime weld against over real cache geometry - same faces, same positions, fewer vertices.
	 */
	static RetroMesh legacyToMesh(int meshId, List<ModelDefinition> parts)
	{
		int totalVertices = 0;
		int totalFaces = 0;
		int groupCount = 0;
		boolean anyRenderTypes = false;
		boolean anyTransparencies = false;
		boolean anyPriorities = false;
		boolean anyTextures = false;

		for (ModelDefinition part : parts)
		{
			part.computeAnimationTables();
			totalVertices += part.vertexCount;
			totalFaces += part.faceCount;
			int[][] groups = part.getVertexGroups();
			if (groups != null)
			{
				groupCount = Math.max(groupCount, groups.length);
			}
			anyRenderTypes |= part.faceRenderTypes != null;
			anyTransparencies |= part.faceTransparencies != null;
			anyPriorities |= part.faceRenderPriorities != null;
			anyTextures |= part.faceTextures != null;
		}

		float[] vx = new float[totalVertices];
		float[] vy = new float[totalVertices];
		float[] vz = new float[totalVertices];
		int[] i1 = new int[totalFaces];
		int[] i2 = new int[totalFaces];
		int[] i3 = new int[totalFaces];
		short[] colors = new short[totalFaces];
		byte[] renderTypes = anyRenderTypes ? new byte[totalFaces] : null;
		byte[] transparencies = anyTransparencies ? new byte[totalFaces] : null;
		byte[] priorities = anyPriorities ? new byte[totalFaces] : null;
		short[] textures = anyTextures ? new short[totalFaces] : null;

		List<List<Integer>> groups = new ArrayList<>();
		for (int i = 0; i < groupCount; i++)
		{
			groups.add(new ArrayList<>());
		}

		int vertexBase = 0;
		int faceBase = 0;
		for (ModelDefinition part : parts)
		{
			for (int v = 0; v < part.vertexCount; v++)
			{
				vx[vertexBase + v] = part.vertexX[v];
				vy[vertexBase + v] = part.vertexY[v];
				vz[vertexBase + v] = part.vertexZ[v];
			}

			for (int f = 0; f < part.faceCount; f++)
			{
				int face = faceBase + f;
				i1[face] = part.faceIndices1[f] + vertexBase;
				i2[face] = part.faceIndices2[f] + vertexBase;
				i3[face] = part.faceIndices3[f] + vertexBase;
				colors[face] = part.faceColors[f];

				if (renderTypes != null)
				{
					renderTypes[face] = part.faceRenderTypes == null ? 0 : part.faceRenderTypes[f];
				}
				if (transparencies != null)
				{
					transparencies[face] = part.faceTransparencies == null ? 0 : part.faceTransparencies[f];
				}
				if (priorities != null)
				{
					priorities[face] = part.faceRenderPriorities == null
						? part.priority : part.faceRenderPriorities[f];
				}
				if (textures != null)
				{
					textures[face] = part.faceTextures == null ? -1 : part.faceTextures[f];
				}
			}

			int[][] partGroups = bindStrayVertices(part.getId(), part.getVertexGroups(),
				part.faceIndices1, part.faceIndices2, part.faceIndices3);
			if (partGroups != null)
			{
				for (int group = 0; group < partGroups.length; group++)
				{
					if (partGroups[group] == null)
					{
						continue;
					}
					for (int vertex : partGroups[group])
					{
						groups.get(group).add(vertex + vertexBase);
					}
				}
			}

			vertexBase += part.vertexCount;
			faceBase += part.faceCount;
		}

		int[][] vertexGroups = new int[groupCount][];
		for (int group = 0; group < groupCount; group++)
		{
			List<Integer> members = groups.get(group);
			int[] packed = new int[members.size()];
			for (int i = 0; i < packed.length; i++)
			{
				packed[i] = members.get(i);
			}
			vertexGroups[group] = packed;
		}

		// Frozen as it was: this exists only to prove the move to RetroMeshMerger was faithful, and
		// it predates the texture triangles, so it declines them rather than growing a second
		// implementation of the offsetting to check the first against
		return new RetroMesh(meshId, parts.get(0).priority, vx, vy, vz, i1, i2, i3,
			colors, renderTypes, transparencies, priorities, textures,
			null, null, null, null, vertexGroups);
	}

	/**
	 * Decodes one sequence into a clip, registering the rig it references.
	 *
	 * <p>A frame names its own framemap in its first two bytes, which is why the framemap has to be
	 * loaded before the frame can be.
	 */
	static RetroClip buildClip(Store store, int sequenceId, Map<Integer, RetroRig> rigs)
		throws IOException
	{
		SequenceDefinition sequence = loadSequence(store, sequenceId);
		if (sequence == null || sequence.frameIDs == null || sequence.frameIDs.length == 0)
		{
			return null;
		}

		int frameCount = sequence.frameIDs.length;
		int[][] transforms = new int[frameCount][];
		int[][] dx = new int[frameCount][];
		int[][] dy = new int[frameCount][];
		int[][] dz = new int[frameCount][];

		int rigId = -1;
		for (int i = 0; i < frameCount; i++)
		{
			int packed = sequence.frameIDs[i];
			byte[] frameData = loadFile(store, IndexType.ANIMATIONS, packed >> 16, packed & 0xFFFF);
			if (frameData == null || frameData.length < 2)
			{
				transforms[i] = new int[0];
				dx[i] = new int[0];
				dy[i] = new int[0];
				dz[i] = new int[0];
				continue;
			}

			int framemapId = ((frameData[0] & 0xFF) << 8) | (frameData[1] & 0xFF);
			FramemapDefinition framemap = loadFramemap(store, framemapId, rigs);
			if (framemap == null)
			{
				return null;
			}

			if (rigId == -1)
			{
				rigId = framemapId;
			}
			else if (rigId != framemapId)
			{
				// Every clip this bundle carries uses one rig throughout. A sequence that switched
				// rigs mid-animation would need a per-frame rig id, so fail loudly rather than
				// silently animate against the wrong skeleton.
				throw new IOException("Sequence " + sequenceId + " mixes framemaps "
					+ rigId + " and " + framemapId + "; the clip format assumes one per clip");
			}

			FrameDefinition frame = new FrameLoader().load(framemap, packed & 0xFFFF, frameData);
			transforms[i] = frame.indexFrameIds;
			dx[i] = frame.translator_x;
			dy[i] = frame.translator_y;
			dz[i] = frame.translator_z;
		}

		return rigId == -1 ? null : new RetroClip(sequenceId, rigId, transforms, dx, dy, dz);
	}

	/**
	 * Builds a clip from every frame of one live frame group, in file order, keyed by live sequence
	 * {@code sequenceId} and played once at {@code frameLength} ticks a frame - see {@link #playOnce}.
	 */
	static RetroClip buildOrphanClip(Store store, int sequenceId, int frameGroup, int frameLength,
		Map<Integer, RetroRig> rigs) throws IOException
	{
		SequenceDefinition liveSequence = loadSequence(store, sequenceId);
		Archive archive = store.getIndex(IndexType.ANIMATIONS).getArchive(frameGroup);
		if (liveSequence == null || liveSequence.frameLengths == null || archive == null)
		{
			return null;
		}

		List<FSFile> files = new ArrayList<>(archive.getFiles(store.getStorage().loadArchive(archive)).getFiles());
		files.sort(Comparator.comparingInt(FSFile::getFileId));
		List<FrameDefinition> frames = new ArrayList<>(files.size());
		int rigId = -1;
		for (FSFile file : files)
		{
			byte[] frameData = file.getContents();
			if (frameData == null || frameData.length < 2)
			{
				return null;
			}

			int framemapId = ((frameData[0] & 0xFF) << 8) | (frameData[1] & 0xFF);
			FramemapDefinition framemap = loadFramemap(store, framemapId, rigs);
			if (framemap == null)
			{
				return null;
			}
			if (rigId != -1 && rigId != framemapId)
			{
				throw new IOException("Frame group " + frameGroup + " mixes framemaps "
					+ rigId + " and " + framemapId + "; the clip format assumes one per clip");
			}
			rigId = framemapId;

			frames.add(new FrameLoader().load(framemap, file.getFileId(), frameData));
		}

		if (frames.isEmpty())
		{
			return null;
		}

		int[] sourceLengths = new int[frames.size()];
		Arrays.fill(sourceLengths, frameLength);
		int[] mapping = playOnce(liveSequence.frameLengths, sourceLengths);

		int[][] transforms = new int[mapping.length][];
		int[][] dx = new int[mapping.length][];
		int[][] dy = new int[mapping.length][];
		int[][] dz = new int[mapping.length][];
		for (int i = 0; i < mapping.length; i++)
		{
			FrameDefinition frame = frames.get(mapping[i]);
			transforms[i] = frame.indexFrameIds;
			dx[i] = frame.translator_x;
			dy[i] = frame.translator_y;
			dz[i] = frame.translator_z;
		}

		return new RetroClip(sequenceId, rigId, transforms, dx, dy, dz);
	}

	/**
	 * Maps live frames onto a source clip in real time: each live frame shows the source pose due
	 * when it starts. The mapping ends with the source's last pose rather than holding it, so the
	 * clip runs out and the NPC returns to its stance or walk for the rest of the live sequence.
	 */
	static int[] playOnce(int[] liveLengths, int[] sourceLengths)
	{
		long sourceTotal = total(sourceLengths, sourceLengths.length);
		List<Integer> mapping = new ArrayList<>();

		long elapsed = 0;
		for (int liveLength : liveLengths)
		{
			if (elapsed >= sourceTotal)
			{
				break;
			}

			long sourceElapsed = 0;
			for (int j = 0; j < sourceLengths.length; j++)
			{
				sourceElapsed += sourceLengths[j];
				if (elapsed < sourceElapsed)
				{
					mapping.add(j);
					break;
				}
			}
			elapsed += liveLength;
		}

		int last = sourceLengths.length - 1;
		if (mapping.isEmpty() || mapping.get(mapping.size() - 1) != last)
		{
			mapping.add(last);
		}

		return mapping.stream().mapToInt(Integer::intValue).toArray();
	}

	/**
	 * Builds a clip from the 2005 frames, resampled onto the live sequence's frame count.
	 *
	 * <p>A 2005 sequence names its frames by a flat id that says nothing about where they live, so
	 * the file - which is also what owns the rig - comes from {@link RetroFrameIndex}.
	 */
	static RetroClip buildRetroClip(Store store, int sequenceId, RetroFrameIndex frames,
		Map<Integer, RetroSeqDefinition> sequences, Map<Integer, RetroRig> rigs) throws IOException
	{
		return buildRetroClip(store, sequenceId, sequenceId, frames, sequences, rigs);
	}

	/**
	 * Builds a clip from 2005 sequence {@code retroSequenceId}, resampled onto live sequence
	 * {@code sequenceId} and keyed by it. The two ids are the same everywhere except where the live
	 * id was reused for something else - see the Scorpions spec.
	 */
	static RetroClip buildRetroClip(Store store, int sequenceId, int retroSequenceId,
		RetroFrameIndex frames, Map<Integer, RetroSeqDefinition> sequences, Map<Integer, RetroRig> rigs)
		throws IOException
	{
		return buildRetroClip(store, sequenceId, retroSequenceId, sequenceId, frames, sequences, rigs);
	}

	/**
	 * As above, but stored under {@code clipKey} rather than the live id. The resample still reads
	 * live sequence {@code sequenceId} - that is what the client plays - while the key puts the clip
	 * in a namespace of its own, see {@link RetroAssetBundle#NOV_HUMAN_KEY_BASE}.
	 */
	static RetroClip buildRetroClip(Store store, int sequenceId, int retroSequenceId, int clipKey,
		RetroFrameIndex frames, Map<Integer, RetroSeqDefinition> sequences, Map<Integer, RetroRig> rigs)
		throws IOException
	{
		RetroSeqDefinition retroSeq = sequences.get(retroSequenceId);
		if (retroSeq == null || retroSeq.getFrameIds() == null || retroSeq.getFrameIds().length == 0)
		{
			return null;
		}

		int[] retroFrameIds = retroSeq.getFrameIds();

		// The client plays the live sequence at this id, so its frame count is what the plugin will
		// be handed at draw time. Without one there is nothing to resample onto.
		SequenceDefinition liveSequence = loadSequence(store, sequenceId);
		int liveCount = liveSequence == null || liveSequence.frameIDs == null
			? retroFrameIds.length
			: liveSequence.frameIDs.length;

		int rigId = -1;
		RetroFramemapDefinition rig = null;
		for (int retroFrameId : retroFrameIds)
		{
			RetroFramemapDefinition framemap = frames.getFramemapForFrame(retroFrameId);
			if (framemap == null)
			{
				System.err.println("  sequence " + sequenceId + ": 2005 frame " + retroFrameId
					+ " is in no index 2 file");
				return null;
			}

			if (rigId == -1)
			{
				rigId = framemap.getId();
				rig = framemap;
			}
			else if (rigId != framemap.getId() && !sameRig(rig, framemap))
			{
				// Every clip this bundle carries uses one rig throughout. Two files can hold the
				// same skeleton, which is harmless; genuinely different ones are not.
				throw new IOException("2005 sequence " + retroSequenceId + " mixes framemaps "
					+ rigId + " and " + framemap.getId() + "; the clip format assumes one per clip");
			}
		}

		registerRig(rigs, new RetroRig(rigId, rig.getTypes(), rig.getGroups()));

		int[] mapping = resample(
			liveSequence == null ? null : liveSequence.frameLengths,
			retroSeq.getFrameLengths(),
			liveCount,
			retroFrameIds.length);

		int[][] transforms = new int[liveCount][];
		int[][] dx = new int[liveCount][];
		int[][] dy = new int[liveCount][];
		int[][] dz = new int[liveCount][];

		for (int i = 0; i < liveCount; i++)
		{
			RetroFrameDefinition frame = frames.getFrame(retroFrameIds[mapping[i]]);
			transforms[i] = frame.getIndexFrameIds();
			dx[i] = frame.getTranslatorX();
			dy[i] = frame.getTranslatorY();
			dz[i] = frame.getTranslatorZ();
		}

		return new RetroClip(clipKey, rigId, transforms, dx, dy, dz);
	}

	/**
	 * Adds a rig, refusing a different one already registered at the same id. Two caches can number
	 * their framemaps the same way, and a silent first-wins here would bind a clip to the other
	 * cache's skeleton - which is what keeps the Nov-2005 rigs off 100_000 + file id.
	 */
	static void registerRig(Map<Integer, RetroRig> rigs, RetroRig rig) throws IOException
	{
		RetroRig existing = rigs.get(rig.getId());
		if (existing == null)
		{
			rigs.put(rig.getId(), rig);
			return;
		}

		if (!sameRig(existing, rig))
		{
			throw new IOException("Two different rigs claim id " + rig.getId());
		}
	}

	private static boolean sameRig(RetroRig a, RetroRig b)
	{
		if (a.getTransformCount() != b.getTransformCount())
		{
			return false;
		}

		for (int transform = 0; transform < a.getTransformCount(); transform++)
		{
			if (a.getType(transform) != b.getType(transform)
				|| !Arrays.equals(a.getGroups(transform), b.getGroups(transform)))
			{
				return false;
			}
		}
		return true;
	}

	private static boolean sameRig(RetroFramemapDefinition a, RetroFramemapDefinition b)
	{
		if (!Arrays.equals(a.getTypes(), b.getTypes()))
		{
			return false;
		}

		return Arrays.deepEquals(a.getGroups(), b.getGroups());
	}

	/**
	 * Maps each live frame onto the 2005 frame at the same point in the cycle, so a 2005 clip plays
	 * over the live sequence's duration however many frames it actually has.
	 *
	 * <p>Three cases, in the order they are tried. A clip that ends on a hold - see
	 * {@link #endsOnAHold}, which is where the death animations land - plays once, a frame at a
	 * time, and holds its last pose for whatever is left. Otherwise it is weighted by duration when
	 * <em>every</em> frame on both sides declares one, and proportional by index when any does not,
	 * which is the same answer when frames are uniform.
	 *
	 * <p>Requiring every frame rather than a positive total is load-bearing: partial duration data
	 * is absent data, and one non-zero entry among zeros would otherwise take the weighted path
	 * over a timeline where most frames occupy no time at all.
	 */
	static int[] resample(int[] liveLengths, int[] retroLengths, int liveCount, int retroCount)
	{
		int[] mapping = new int[liveCount];

		if (endsOnAHold(retroLengths, retroCount))
		{
			// A play-once clip: run it a frame at a time and hold the last pose for whatever is
			// left. Spreading it over the whole live sequence instead makes every pose linger,
			// because the modern animation takes far longer than the 2005 one it replaced - a
			// baby dragon's death is 9 retro frames against 36 live ones, so each 2005 pose would
			// be held about 16 ticks where the guard's correct-looking death holds each for 5.
			for (int i = 0; i < liveCount; i++)
			{
				mapping[i] = Math.min(i, retroCount - 1);
			}
			return mapping;
		}

		long liveTotal = total(liveLengths, liveCount);
		long retroTotal = total(retroLengths, retroCount);

		if (liveTotal <= 0 || retroTotal <= 0
			|| !everyFrameHasADuration(liveLengths, liveCount)
			|| !everyFrameHasADuration(retroLengths, retroCount))
		{
			for (int i = 0; i < liveCount; i++)
			{
				mapping[i] = (int) ((long) i * retroCount / liveCount);
			}
			return mapping;
		}

		long elapsed = 0;
		for (int i = 0; i < liveCount; i++)
		{
			// The midpoint of the live frame, so a frame is matched to the pose it spends most of
			// its time nearest rather than to whatever happens to start at its leading edge
			long midpoint = 2 * elapsed + liveLengths[i];
			long target = midpoint * retroTotal / (2 * liveTotal);

			long retroElapsed = 0;
			int chosen = retroCount - 1;
			for (int j = 0; j < retroCount; j++)
			{
				retroElapsed += retroLengths[j];
				if (target < retroElapsed)
				{
					chosen = j;
					break;
				}
			}

			mapping[i] = chosen;
			elapsed += liveLengths[i];
		}

		return mapping;
	}

	/**
	 * Whether a clip ends by holding its last frame far longer than any other - the shape of a
	 * death, which plays once and then leaves a corpse.
	 *
	 * <p>2005 death sequences declare it unmistakably, as no duration at all for the frames that do
	 * the dying and then something like 20000 on the last. That terminal hold is the only marker in
	 * the data that separates a play-once animation from a cycle, and it is the same field that,
	 * read as an ordinary duration, once collapsed every death onto its final frame.
	 */
	private static boolean endsOnAHold(int[] lengths, int count)
	{
		if (lengths == null || lengths.length < count || count < 2)
		{
			return false;
		}

		int last = lengths[count - 1];
		if (last <= 0)
		{
			return false;
		}

		int longestOther = 0;
		for (int i = 0; i < count - 1; i++)
		{
			longestOther = Math.max(longestOther, lengths[i]);
		}

		// Ten times the longest frame that actually animates. A clip whose frames are all of a
		// similar length is a cycle, however long its last frame happens to be.
		return last >= 10L * Math.max(longestOther, 1);
	}

	/**
	 * Whether every frame declares a duration, which is what makes weighting by duration meaningful.
	 * A single zero means the timeline has frames that occupy no time, and any weighted mapping
	 * skips straight past them.
	 */
	private static boolean everyFrameHasADuration(int[] lengths, int count)
	{
		if (lengths == null || lengths.length < count)
		{
			return false;
		}

		for (int i = 0; i < count; i++)
		{
			if (lengths[i] <= 0)
			{
				return false;
			}
		}
		return true;
	}

	private static long total(int[] lengths, int count)
	{
		if (lengths == null || lengths.length < count)
		{
			return 0;
		}

		long sum = 0;
		for (int i = 0; i < count; i++)
		{
			if (lengths[i] < 0)
			{
				return 0;
			}
			sum += lengths[i];
		}
		return sum;
	}

	static Map<Integer, RetroSeqDefinition> decodeRetroSequences(RetroCacheReader retro)
	{
		Map<String, byte[]> config = retro.readArchive(retro.readFile(0, 2));
		byte[] seqDat = config.get(String.valueOf(RetroCacheReader.hashFileName("seq.dat")));
		byte[] seqIdx = config.get(String.valueOf(RetroCacheReader.hashFileName("seq.idx")));
		return RetroSeqDecoder.decodeAll(seqDat, seqIdx);
	}

	private static FramemapDefinition loadFramemap(Store store, int framemapId, Map<Integer, RetroRig> rigs)
		throws IOException
	{
		byte[] data = loadFile(store, IndexType.SKELETONS, framemapId, 0);
		if (data == null)
		{
			return null;
		}

		FramemapDefinition framemap = new FramemapLoader().load(framemapId, data);
		rigs.putIfAbsent(framemapId, new RetroRig(framemapId, framemap.types, framemap.frameMaps));
		return framemap;
	}

	static SequenceDefinition loadSequence(Store store, int sequenceId) throws IOException
	{
		byte[] data = loadFile(store, IndexType.CONFIGS, ConfigType.SEQUENCE.getId(), sequenceId);
		if (data == null)
		{
			return null;
		}

		return new SequenceLoader()
			.configureForRevision(store.getIndex(IndexType.CONFIGS).getRevision())
			.load(sequenceId, data);
	}

	static byte[] loadFile(Store store, IndexType indexType, int archiveId, int fileId)
		throws IOException
	{
		Archive archive = store.getIndex(indexType).getArchive(archiveId);
		if (archive == null)
		{
			return null;
		}

		byte[] container = store.getStorage().loadArchive(archive);
		if (container == null)
		{
			return null;
		}

		if (archive.getFileData() != null && archive.getFileData().length == 1)
		{
			return archive.decompress(container);
		}

		ArchiveFiles files = archive.getFiles(container);
		FSFile file = files.findFile(fileId);
		return file == null ? null : file.getContents();
	}

	private static ModelDefinition decodeLiveModel(Store store, int modelId)
	{
		try
		{
			Archive archive = store.getIndex(IndexType.MODELS).getArchive(modelId);
			if (archive == null)
			{
				return null;
			}
			byte[] data = archive.decompress(store.getStorage().loadArchive(archive));
			return data == null ? null : new ModelLoader().load(modelId, data);
		}
		catch (IOException | RuntimeException e)
		{
			return null;
		}
	}

	static ModelDefinition decodeRetroModel(RetroCacheReader retro, int modelId)
	{
		try
		{
			byte[] data = gunzipIfNeeded(retro.readFile(RETRO_MODEL_INDEX, modelId));
			return data == null ? null : new ModelLoader().load(modelId, data);
		}
		catch (RuntimeException e)
		{
			return null;
		}
	}

	/** Some RS2 index entries are gzip wrapped and some are stored raw, so sniff rather than guess. */
	private static byte[] gunzipIfNeeded(byte[] data)
	{
		if (data == null || data.length < 2 || (data[0] & 0xFF) != 0x1F || (data[1] & 0xFF) != 0x8B)
		{
			return data;
		}

		try (GZIPInputStream in = new GZIPInputStream(new ByteArrayInputStream(data)))
		{
			ByteArrayOutputStream out = new ByteArrayOutputStream();
			byte[] buffer = new byte[8192];
			int read;
			while ((read = in.read(buffer)) > 0)
			{
				out.write(buffer, 0, read);
			}
			return out.toByteArray();
		}
		catch (IOException e)
		{
			return data;
		}
	}

	private static void write(RetroAssetBundle bundle) throws IOException
	{
		Files.createDirectories(OUTPUT_PATH.getParent());
		try (OutputStream out = Files.newOutputStream(OUTPUT_PATH))
		{
			RetroAssetCodec.write(bundle, out);
		}

		System.out.println();
		System.out.println("Wrote " + OUTPUT_PATH.toAbsolutePath()
			+ "  (" + Files.size(OUTPUT_PATH) / 1024 + " KB, " + bundle + ")");
	}

	private static File resolveRetroCacheDir()
	{
		String configured = System.getProperty(RETRO_DIR_PROPERTY);
		return configured == null || configured.isEmpty()
			? new File(RETRO_CACHE_DIR)
			: new File(configured);
	}

	private static File resolveRetroNovCacheDir()
	{
		String configured = System.getProperty(RETRO_NOV_DIR_PROPERTY);
		return configured == null || configured.isEmpty()
			? new File(RETRO_NOV_CACHE_DIR)
			: new File(configured);
	}

	static File resolveLiveCacheDir()
	{
		String configured = System.getProperty(CACHE_DIR_PROPERTY);
		if (configured != null && !configured.isEmpty())
		{
			File dir = new File(configured);
			return dir.isDirectory() ? dir : null;
		}

		File dir = new File(System.getProperty("user.home"), ".runelite/jagexcache/oldschool/LIVE");
		return dir.isDirectory() ? dir : null;
	}

	/** One bundled entry: where its geometry comes from, and which sequences drive it. */
	static final class Spec
	{
		private final String label;
		private final Source source;
		private final Source clipSource;
		private final int[] modelIds;
		/** The live sequences the clips are keyed by: what the plugin sets and the client plays. */
		private final int[] sequenceIds;

		/** Where each clip's 2005 frames come from, parallel to {@link #sequenceIds}. */
		private final int[] retroSequenceIds;

		/**
		 * Added to every model and sequence id to make its bundle key. Zero except for kit that
		 * shares ids with another cache's copy, see {@link RetroAssetBundle#NOV_HUMAN_KEY_BASE}.
		 */
		private final int keyBase;

		Spec(String label, Source source, Source clipSource, int[] modelIds, int[] sequenceIds)
		{
			this(label, source, clipSource, modelIds, sequenceIds, sequenceIds);
		}

		Spec(String label, Source source, Source clipSource, int[] modelIds, int[] sequenceIds,
			int[] retroSequenceIds)
		{
			this(label, 0, source, clipSource, modelIds, sequenceIds, retroSequenceIds);
		}

		private Spec(String label, int keyBase, Source source, Source clipSource, int[] modelIds,
			int[] sequenceIds, int[] retroSequenceIds)
		{
			if (sequenceIds.length != retroSequenceIds.length)
			{
				throw new IllegalArgumentException(label + ": " + sequenceIds.length + " live keys for "
					+ retroSequenceIds.length + " 2005 sequences");
			}

			if (keyBase != 0)
			{
				// A namespaced NPC never looks outside its range, so meshes and clips have to come
				// from the same retro cache - a Nov mesh on a clip from anywhere else is the rig
				// mismatch the namespace exists to keep out
				if (source != clipSource || clipSource == Source.LIVE)
				{
					throw new IllegalArgumentException(label + ": a keyed spec takes meshes and clips "
						+ "from one retro cache, not " + source + " and " + clipSource);
				}

				for (int id : concat(modelIds, sequenceIds))
				{
					if (id < 0 || id >= keyBase)
					{
						throw new IllegalArgumentException(label + ": id " + id
							+ " would leave the range keyed at " + keyBase);
					}
				}
			}

			this.keyBase = keyBase;
			this.label = label;
			this.source = source;
			this.clipSource = clipSource;
			this.modelIds = modelIds;
			this.sequenceIds = sequenceIds;
			this.retroSequenceIds = retroSequenceIds;
		}

		/** A spec whose meshes and clips are stored at {@code keyBase} plus their cache id. */
		static Spec keyed(String label, int keyBase, Source source, Source clipSource, int[] modelIds,
			int[] sequenceIds)
		{
			return new Spec(label, keyBase, source, clipSource, modelIds, sequenceIds, sequenceIds);
		}

		/** A keyed spec whose clips take their frames from other sequences of the same retro cache. */
		static Spec keyed(String label, int keyBase, Source source, int[] modelIds, int[] sequenceIds,
			int[] retroSequenceIds)
		{
			return new Spec(label, keyBase, source, source, modelIds, sequenceIds, retroSequenceIds);
		}

		/** The source sequence whose frames fill the clip keyed by this live sequence. */
		int retroSequenceFor(int sequenceId)
		{
			for (int seq = 0; seq < sequenceIds.length; seq++)
			{
				if (sequenceIds[seq] == sequenceId)
				{
					return retroSequenceIds[seq];
				}
			}
			throw new IllegalArgumentException(label + " has no sequence " + sequenceId);
		}

		private static int[] concat(int[] a, int[] b)
		{
			int[] both = Arrays.copyOf(a, a.length + b.length);
			System.arraycopy(b, 0, both, a.length, b.length);
			return both;
		}
	}

	/** A clip built from a live frame group no sequence names, see {@link #buildOrphanClip}. */
	static final class OrphanClip
	{
		/** The live sequence the clip is keyed by: what the client plays. */
		final int sequenceId;
		final int frameGroup;
		/** Ticks per frame, as the sequence that once owned the frames declared. */
		final int frameLength;

		OrphanClip(int sequenceId, int frameGroup, int frameLength)
		{
			this.sequenceId = sequenceId;
			this.frameGroup = frameGroup;
			this.frameLength = frameLength;
		}
	}
}
