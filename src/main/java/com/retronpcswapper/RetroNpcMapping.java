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

import com.retronpcswapper.inject.RetroAssetBundle;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.runelite.api.gameval.AnimationID;
import net.runelite.api.gameval.NpcID;

/**
 * Registry class that maps Modern NPC IDs and Names to Retro (2004/2005) model & animation data,
 * with Category-Scoped modern animation sets.
 */
public class RetroNpcMapping
{
	private static final Map<Integer, RetroNpcData> ID_MAPPINGS = new HashMap<>();
	private static final Map<String, RetroNpcData> NAME_MAPPINGS = new HashMap<>();

	/**
	 * NPCs that must never be swapped, whatever the name and id tables say.
	 * <p>
	 * Matching is mostly by name, which is what lets a 2005 name keep working across every
	 * modern variant of an NPC - but a name is not always a costume. Several NPCs called "Guard"
	 * carry a bow, and handing them the 2005 sword-and-shield kit takes the bow away.
	 */
	private static final Set<Integer> EXCLUDED_IDS = Set.of(
		// Exclude specific Falador guards/Varrock guards
		NpcID.FAI_FALADOR_GUARD2, NpcID.FAI_FALADOR_GUARD2_F,
		NpcID.FAI_FALADOR_GUARD4, NpcID.FAI_FALADOR_GUARD5, NpcID.FAI_FALADOR_GUARD6,
		NpcID.FAI_VARROCK_GUARD,
		// Named "Cow" so the name row reaches it, but it is model 14102 on anims 180/229 - a mount,
		// not a cow, and it would be handed the retro cow mesh
		NpcID.OSB8_COW,
		// Exclude goblins/zombies from the Surprise Exam random event
		NpcID.PATTERN_GOBLIN1_DESK, NpcID.PATTERN_GOBLIN2_DESK, NpcID.PATTERN_ZOMBIE_DESK,
		// Exclude Vetion summons
		NpcID.VETION_HELLHOUND_JNR, NpcID.VETION_HELLHOUND_JNR_SINGLES,
		// Exclude Colosseum scorpion
		NpcID.WANDERING_DOOMSCORPION,
		// Exclude the gorilla skeleton
		NpcID.MM_SKELETON,
		// The Monkey Zombies still wear 2005 meshes 4817/4824 in the 2005 palette; the "monkey zombie"
		// row would drop the palette and hand them the human zombie's anims
		NpcID.MM_ZOMBIE_MONKEY_LARGE, NpcID.MM_ZOMBIE_MONKEY_LARGE_GUARD, NpcID.MM_ZOMBIE_MONKEY_SMALL,
		// Arianwyn's model in NMZ
		NpcID.NZONE_SOTE_ARIANWYN_HARD,
		// Exclude the Hallowed Sepulchre spiders
		NpcID.HALLOWED_SPIDER_01, NpcID.HALLOWED_SPIDER_02,
		// Fishing spots on their own meshes - cave/lava eels 6568/2331/8785, minnows 33186, aerial 36386,
		// Tempoross and Camdozaal 41967
		NpcID._0_49_149_CAVEFISH, NpcID._0_50_149_CAVEFISH, NpcID._0_42_81_CAVEFISH_EAST,
		NpcID._0_42_81_CAVEFISH_WEST, NpcID.SNAKEBOSS_FISHINGSPOT, NpcID._0_45_90_CAVEFISH,
		NpcID._0_45_152_LAVAFISH, NpcID.MORULREK_EELS_FISHINGSPOT, NpcID._0_42_138_LAVAFISH,
		NpcID._0_40_134_LAVAFISH, NpcID._0_47_59_LAVAFISH,
		NpcID.MINNOW_FISHINGSPOT1, NpcID.MINNOW_FISHINGSPOT2, NpcID.MINNOW_FISHINGSPOT3,
		NpcID.MINNOW_FISHINGSPOT4,
		NpcID.FISHING_SPOT_AERIAL,
		NpcID.TEMPOROSS_HARPOONFISH_FISHINGSPOT_NORTH, NpcID.TEMPOROSS_HARPOONFISH_FISHINGSPOT_SOUTH,
		NpcID.TEMPOROSS_HARPOONFISH_FISHINGSPOT_SPECIAL,
		NpcID.CAMDOZAAL_FISHINGSPOT_1, NpcID.CAMDOZAAL_FISHINGSPOT_2, NpcID.CAMDOZAAL_FISHINGSPOT_3,
		// Sailing's 5x5 boat spots never had a pre-Sailing form
		NpcID.FISHING_BOAT_SALTFISH, NpcID.FISHING_BOAT_MEMBERFISH, NpcID.FISHING_BOAT_RAREFISH,
		NpcID.FISHING_BOAT_KARAMBWANFISH, NpcID.FISHING_BOAT_PISCARILIUSFISH,
		NpcID.FISHING_BOAT_MONKFISH,
		// Barbarian archers
		NpcID.FAI_BARBARIAN_14, NpcID.AKD_BARBARIAN_3
	);

	/**
	 * Ids whose registered row beats the name row even when the two disagree about the category.
	 *
	 * <p>For NPCs whose display name lies about what they are. {@link #get} otherwise lets the name
	 * win a cross-category tie, because an id registered under a different category is almost always
	 * a mistake - but the Tarn's Lair and Dragon Slayer II mages are named plain "Skeleton" and the
	 * tiny scorpion plain "Scorpion", so without this their registrations would be dead code.
	 *
	 * <p>The tell in both families is the mesh: 21193 is the mage kit rather than skeleton kit, and
	 * 24612 is the small scorpion rather than the large one.
	 */
	private static final Set<Integer> NAME_OVERRIDDEN_IDS = Set.of(
		NpcID.LOTR_MAGE_SKELETON, NpcID.DS2_SKELETON_MAGIC, NpcID.TINYSCORPION);

	// Category-Scoped Modern Animation Sets. Values are gameval AnimationID constants where the
	// modern cache has them; retro 2005 sequence IDs used elsewhere in this class stay numeric
	// where no gameval name exists

	public static final Set<Integer> DEMON_MODERN_ATTACKS = Set.of(
		AnimationID.DEMON_ATTACK_GREATER,
		AnimationID.DEMON_UPDATE_ATTACK, AnimationID.DEMON_UPDATE_ATTACK_GREATER,
		AnimationID.DEMON_UPDATE_ATTACK_LESSER, AnimationID.DEMONS_ATTACK,
		// The DT2_SCAR_MAZE mage and ranged demons are registered to LESSER_DEMON_DEFAULT, so
		// their cast and swipe belong here too, or they would play un-intercepted
		AnimationID.DEMON_UPDATE_SWIPE, AnimationID.DEMON_UPDATE_FIREBALL_CAST
	);
	public static final Set<Integer> DEMON_MODERN_DEFENDS = Set.of(
		AnimationID.DEMON_UPDATE_DEFEND
	);
	public static final Set<Integer> DEMON_MODERN_DEATHS = Set.of(
		AnimationID.DEMON_UPDATE_DEATH, AnimationID.DEMONS_DEATH
	);

	// Dragons kept their 2005 sequences: DRAGON_WALK/ATTACK/BLOCK/READY/HEAD_ATTACK/DEATH are
	// 79/80/89/90/91/92, the very IDs the 2005 cache uses, and there is no DRAGON_UPDATE_* rework
	// family of the kind skeletons, zombies and giants got. Confirmed against the live cache: every
	// adult dragon definition still has standingAnim 90 and walkingAnim 79.
	public static final Set<Integer> DRAGON_MODERN_ATTACKS = Set.of(
		AnimationID.DRAGON_RANGED_ATTACKS
	);
	// The King Black Dragon is the one adult dragon with a post-2005 sequence of its own: it blocks
	// on DRAGON_BLOCK_KBD 4638 rather than the 2005 DRAGON_BLOCK 89.
	public static final Set<Integer> DRAGON_MODERN_DEFENDS = Set.of(
		AnimationID.DRAGON_BLOCK_KBD
	);
	public static final Set<Integer> DRAGON_MODERN_DEATHS = Set.of();

	public static final Set<Integer> GOBLIN_MODERN_ATTACKS = Set.of(
		AnimationID.SLICE_SURFACE_GOBLIN_SQUAT_UNARMED_ATTACK, AnimationID.SLICE_SURFACE_GOBLIN_ARMED_ATTACK,
			AnimationID.SLICE_SURFACE_GOBLIN_SQUAT_ATTACK_SPEAR, AnimationID.SLICE_SURFACE_GOBLIN_SERGENT_ATTACK,
			AnimationID.GOBLIN_ATTACK_UNARMED, AnimationID.GOBLIN_ATTACK_ARMED,
			// The shield-and-spear goblin is its own pose family - GOBLIN_RED_SOLDIER_5 and
			// GOBLIN_GREEN_SOLDIER_4 stand on 6200 and walk on 6201 where every other goblin uses
			// 6181/6186 - and its attack was the one left un-intercepted, so those two swung a
			// modern animation on a retro mesh
			AnimationID.SLICE_SURFACE_GOBLIN_SQUAT_SPEAR_ATTACK_SHIELD
	);
	public static final Set<Integer> GOBLIN_MODERN_DEFENDS = Set.of(
		AnimationID.SLICE_SURFACE_GOBLIN_DEFEND, AnimationID.GOBLIN_BLOCK,
			AnimationID.SLICE_SURFACE_GOBLIN_DEFEND_SPEAR, AnimationID.SLICE_SURFACE_GOBLIN_SERGENT_DEFEND
	);
	public static final Set<Integer> GOBLIN_MODERN_DEATHS = Set.of(
		AnimationID.SLICE_SURFACE_GOBLIN_DEATH, AnimationID.SLICE_SURFACE_GOBLIN_DEATH_SPEAR,
			AnimationID.SLICE_ARROW_DEATH, AnimationID.GOBLIN_DEATH, AnimationID.SLICE_SURFACE_GOBLIN_SERGENT_DEATH,
			AnimationID.SLICE_SURFACE_GOBLIN_DEATH_BY_ARROW, AnimationID.SLICE_SURFACE_GOBLIN_DEATH_BY_FIREBOLT
	);

	public static final Set<Integer> GUARD_MODERN_ATTACKS = Set.of(
		AnimationID.HUMAN_UNARMEDPUNCH, AnimationID.HUMAN_UNARMEDKICK
	);
	public static final Set<Integer> GUARD_MODERN_DEFENDS = Set.of(
		AnimationID.HUMAN_UNARMEDBLOCK
	);
	public static final Set<Integer> GUARD_MODERN_DEATHS = Set.of(
		AnimationID.HUMAN_DEATH
	);

	// Empty on purpose. Everything an elf is expected to play - bow 426, the spear and scythe
	// families, the blocks and death 836 - predates Feb 2005 and ships as a clip under its own id, so
	// it should pass straight through.
	public static final Set<Integer> ELF_MODERN_ATTACKS = Set.of();
	public static final Set<Integer> ELF_MODERN_DEFENDS = Set.of();
	public static final Set<Integer> ELF_MODERN_DEATHS = Set.of();

	public static final Set<Integer> IMP_MODERN_ATTACKS = Set.of(
		AnimationID.IMP_ATTACK
	);
	public static final Set<Integer> IMP_MODERN_DEFENDS = Set.of(
		AnimationID.IMP_BLOCK
	);
	public static final Set<Integer> IMP_MODERN_DEATHS = Set.of(
		AnimationID.IMP_DEATH
	);

	public static final Set<Integer> SKELETON_MODERN_ATTACKS = Set.of(
		AnimationID.SKELETON_ATTACK, AnimationID.HUMAN_SWORD_SLASH, AnimationID.HUMAN_BLUNT_SPIKE,
		AnimationID.HUMAN_BLUNT_POUND, AnimationID.HUMAN_STAFF_SPIKE, AnimationID.HUMAN_STAFF_PUMMEL,
		AnimationID.HUMAN_UNARMEDPUNCH, AnimationID.HUMAN_UNARMEDKICK, AnimationID.HUMAN_BOW,
		AnimationID.HUMAN_SPEAR_SPIKE, AnimationID.HUMAN_SCYTHE_SWEEP,
		AnimationID.SKELETON_UPDATE_ATTACK_WEAPON, AnimationID.SKELETON_UPDATE_ATTACK_WEAPON_TRANSPARENT,
		AnimationID.SKELETON_UPDATE_ATTACK_SWORD, AnimationID.SKELETON_UPDATE_ATTACK_SWORD_TRANSPARENT,
		AnimationID.SKELETON_UPDATE_GIANT_ATTACK, AnimationID.SKELETON_UPDATE_GIANT_ATTACK_TRANSPARENT,
		AnimationID.SKELETON_UPDATE_GIANT_VARY3_ATTACK, AnimationID.SKELETON_UPDATE_CHAMPION_ATTACK
	);
	public static final Set<Integer> SKELETON_MODERN_DEFENDS = Set.of(
		AnimationID.SKELETON_BLOCK,
		AnimationID.HUMAN_UNARMEDBLOCK, AnimationID.HUMAN_UNARMED_DEF, AnimationID.HUMAN_SHIELD_DEFENCE,
		AnimationID.SKELETON_UPDATE_DEFEND, AnimationID.SKELETON_UPDATE_DEFEND_TRANSPARENT,
		AnimationID.SKELETON_UPDATE_GIANT_DEFEND, AnimationID.SKELETON_UPDATE_GIANT_DEFEND_TRANSPARENT,
		AnimationID.SKELETON_UPDATE_GIANT_VARY3_DEFEND
	);
	public static final Set<Integer> SKELETON_MODERN_DEATHS = Set.of(
		 AnimationID.SKELETON_DEATH, AnimationID.HUMAN_DEATH,
		AnimationID.SKELETON_UPDATE_DEATH, AnimationID.SKELETON_UPDATE_DEATH_TRANSPARENT,
		AnimationID.SKELETON_UPDATE_GIANT_DEATH, AnimationID.SKELETON_UPDATE_GIANT_DEATH_TRANSPARENT,
		AnimationID.SKELETON_UPDATE_GIANT_VARY3_DEATH,
		AnimationID.GODWARS_GOBLIN_UPDATE_BANNER_DEATH
	);

	public static final Set<Integer> ZOMBIE_MODERN_ATTACKS = Set.of(
		AnimationID.ZOMBIE_UPDATE_ATTACK_NORMAL, AnimationID.ZOMBIE_UPDATE_ATTACK_WEAPON,
		AnimationID.ZOMBIE_UPDATE_ATTACK_DRAGGING, AnimationID.ZOMBIE_UPDATE_ATTACK_CHAMPION,
		AnimationID.HUMAN_UNARMEDPUNCH, AnimationID.HUMAN_UNARMEDKICK, AnimationID.HUMAN_STAFF_SPIKE,
		AnimationID.SKELETON_UPDATE_CHAMPION_ATTACK, AnimationID.ZOMBIE_ATTACK
	);
	public static final Set<Integer> ZOMBIE_MODERN_DEFENDS = Set.of(
		AnimationID.ZOMBIE_UPDATE_DEFEND_NORMAL, AnimationID.ZOMBIE_UPDATE_DEFEND_WEAPON,
		AnimationID.ZOMBIE_UPDATE_DEFEND_DRAGGING,
		AnimationID.HUMAN_UNARMEDBLOCK, AnimationID.HUMAN_UNARMED_DEF, AnimationID.HUMAN_SHIELD_DEFENCE,
		AnimationID.ZOMBIE_BLOCK
	);
	public static final Set<Integer> ZOMBIE_MODERN_DEATHS = Set.of(
		AnimationID.ZOMBIE_UPDATE_DEATH_NORMAL, AnimationID.ZOMBIE_UPDATE_DEATH_WEAPON,
		AnimationID.ZOMBIE_UPDATE_DEATH_DRAGGING, AnimationID.ZOMBIE_UPDATE_DESPAWN,
		AnimationID.HUMAN_DEATH, AnimationID.ZOMBIE_DEATH
	);

	// GHOST_ATTACK/GHOST_BLOCK/GHOST_DEATH (123/124/126) are deliberately absent here: they are
	// the surviving 2005 sequences themselves - the retro targets, not modern anims to intercept.
	// The TENDRILL family is the second live ghost rig (model 21154: the wilderness Ghost 85, 93,
	// 2527, 3625, 3975, 5370, 9194, 10538), which idles in 5538 where the others idle in 5530
	public static final Set<Integer> GHOST_MODERN_ATTACKS = Set.of(
		AnimationID.GHOST_UPDATE_NORMAL_ATTACK, AnimationID.GHOST_UPDATE_TENDRILL_ATTACK,
		AnimationID.BOSSGHOST_ATTACK
	);
	public static final Set<Integer> GHOST_MODERN_DEFENDS = Set.of(
		AnimationID.GHOST_UPDATE_NORMAL_DEFEND, AnimationID.GHOST_UPDATE_TENDRILL_DEFEND,
		AnimationID.BOSSGHOST_FADE_OUT
	);
	public static final Set<Integer> GHOST_MODERN_DEATHS = Set.of(
		AnimationID.GHOST_UPDATE_NORMAL_DEATH, AnimationID.GHOST_UPDATE_TENDRILL_DEATH,
		AnimationID.BOSSGHOST_DEATH
	);

	public static final Set<Integer> GIANT_MODERN_ATTACKS = Set.of(
		AnimationID.GIANT_UPDATE_BASIC_ATTACK, AnimationID.GIANT_UPDATE_MOSS_ATTACK,
		AnimationID.GIANT_UPDATE_FIRE_ATTACK, AnimationID.GIANT_UPDATE_FIRE_SWORD_ATTACK,
		AnimationID.GIANT_UPDATE_ICE_ATTACK, AnimationID.GIANT_ATTACK
	);
	public static final Set<Integer> GIANT_MODERN_DEFENDS = Set.of(
		AnimationID.GIANT_UPDATE_BASIC_DEFEND, AnimationID.GIANT_UPDATE_MOSS_DEFEND,
		AnimationID.GIANT_UPDATE_FIRE_SWORD_DEFEND, AnimationID.GIANT_UPDATE_ICE_DEFEND,
		AnimationID.GIANT_BLOCK
	);
	public static final Set<Integer> GIANT_MODERN_DEATHS = Set.of(
		AnimationID.GIANT_UPDATE_BASIC_DEATH, AnimationID.GIANT_UPDATE_MOSS_DEATH,
		AnimationID.GIANT_UPDATE_FIRE_DEATH, AnimationID.GIANT_UPDATE_ICE_DEATH,
		AnimationID.GIANT_DEATH
	);

	// Ernest's rooster is on the rooster sequences rather than the chicken ones, so those ids
	// belong here too - left out they would drive the 2005 mesh off a modern framemap. Its stand
	// and walk (ROOSTERREADY, ROOSTERWALK) are deliberately absent: applyRetroSwap replaces the
	// pose slots outright rather than intercepting them. ROOSTERMAGIC is absent too - no rooster
	// casts anything, and nothing that does is mapped to this category.
	public static final Set<Integer> CHICKEN_MODERN_ATTACKS = Set.of(
		AnimationID.LORE_CHICKEN_ATTACK, AnimationID.CHICKEN_ATTACK, AnimationID.ROOSTERATTACK
	);
	public static final Set<Integer> CHICKEN_MODERN_DEFENDS = Set.of(
		AnimationID.LORE_CHICKEN_DEFEND, AnimationID.CHICKEN_BLOCK, AnimationID.ROOSTERPARRY
	);
	public static final Set<Integer> CHICKEN_MODERN_DEATHS = Set.of(
		AnimationID.LORE_CHICKEN_DEATH, AnimationID.CHICKEN_DEATH, AnimationID.ROOSTERDEATH
	);

	public static final Set<Integer> COW_MODERN_ATTACKS = Set.of(
		AnimationID.COW_UPDATE_ATTACK, AnimationID.COW_ATTACK
	);
	public static final Set<Integer> COW_MODERN_DEFENDS = Set.of(
		AnimationID.COW_UPDATE_DEFEND, AnimationID.COW_BLOCK
	);
	public static final Set<Integer> COW_MODERN_DEATHS = Set.of(
		AnimationID.COW_UPDATE_DEATH, AnimationID.COW_DEATH
	);

	/**
	 * Modern cow animations with no 2005 counterpart, redirected to the retro idle.
	 *
	 * <p>Every one of these is keyed to framemap 1338, the modern cow rig, and reaches only 54-60%
	 * of the retro mesh's vertex groups - they visibly bend it. The legacy cow animations 2162,
	 * 2303 and 2312 animate the retro mesh correctly and are left to play.
	 */
	public static final Set<Integer> COW_MODERN_MISC = Set.of(
		AnimationID.COW_GRAZE, AnimationID.COW_UPDATE_READY,
		AnimationID.COW_UPDATE_GRAZE, AnimationID.COW_UPDATE_DAIRY
	);

	// HELL_ATTACK/HELL_BLOCK/HELL_DEATH (158/159/161) are the surviving
	// 2005 sequences - the retro targets, not modern anims to intercept.
	//
	// Combat sequences are not part of a definition, so which of these a live hellhound plays cannot
	// be read from the cache. What was measured is that every live hellhound pose and every candidate
	// here resolves to framemap 1491, the modern dog rig, and any 1491 sequence bends mesh 2997. So
	// the whole DOG_UPDATE combat family is listed rather than a guessed subset; the sets are scoped
	// to this category, so the extra ids only ever apply to hellhounds.
	public static final Set<Integer> HELLHOUND_MODERN_ATTACKS = Set.of(
		AnimationID.DOG_UPDATE_SMALL_DOG_ATTACK, AnimationID.DOG_UPDATE_MEDIUM_DOG_ATTACK,
		AnimationID.DOG_UPDATE_WOLF_ATTACK, AnimationID.DOG_UPDATE_JACKAL_ATTACK,
		AnimationID.DOG_UPDATE_FIGHT_ARENA_ATTACK, AnimationID.DOG_UPDATE_HELLHOUND_GODWARS_ATTACK
	);
	public static final Set<Integer> HELLHOUND_MODERN_DEFENDS = Set.of(
		AnimationID.DOG_UPDATE_MEDIUM_DOG_DEFEND, AnimationID.DOG_UPDATE_WOLF_DEFEND,
		AnimationID.DOG_UPDATE_JACKAL_DEFEND, AnimationID.DOG_UPDATE_FOX_DEFEND,
		AnimationID.DOG_UPDATE_FIGHT_ARENA_DEFEND, AnimationID.DOG_UPDATE_GODWARS_DEFEND
	);
	public static final Set<Integer> HELLHOUND_MODERN_DEATHS = Set.of(
		AnimationID.DOG_UPDATE_MEDIUM_DOG_DEATH, AnimationID.DOG_UPDATE_WOLF_DEATH,
		AnimationID.DOG_UPDATE_JACKAL_DEATH, AnimationID.DOG_UPDATE_FOX_DEATH,
		AnimationID.DOG_UPDATE_HELLHOUND_GODWARS_DEATH
	);

	/**
	 * The God Wars hellhound's respawn, redirected to the retro idle. It is the death played in
	 * reverse, on framemap 1491 like the rest, and reaches only 65% of mesh 2997.
	 */
	public static final Set<Integer> HELLHOUND_MODERN_MISC = Set.of(
		AnimationID.DOG_UPDATE_HELLHOUND_GODWARS_DEATH_REVERSE
	);

	// The skeleton hellhound is on the same modern dog rig (framemap 1491, 36-45% reach on 4974),
	// with an attack and defend of its own on top of the family. SKELETON_HOUND_ATTACK/BLOCK/DEATH
	// (1495/1496/1497) are its surviving 2005 sequences and deliberately absent.
	public static final Set<Integer> SKELETON_HELLHOUND_MODERN_ATTACKS = Set.of(
		AnimationID.DOG_UPDATE_SKELETON_HELLHOUND_ATTACK,
		AnimationID.DOG_UPDATE_SMALL_DOG_ATTACK, AnimationID.DOG_UPDATE_MEDIUM_DOG_ATTACK,
		AnimationID.DOG_UPDATE_WOLF_ATTACK, AnimationID.DOG_UPDATE_JACKAL_ATTACK,
		AnimationID.DOG_UPDATE_FIGHT_ARENA_ATTACK, AnimationID.DOG_UPDATE_HELLHOUND_GODWARS_ATTACK
	);
	public static final Set<Integer> SKELETON_HELLHOUND_MODERN_DEFENDS = Set.of(
		AnimationID.DOG_UPDATE_SKELETON_HELLHOUND_DEFEND,
		AnimationID.DOG_UPDATE_MEDIUM_DOG_DEFEND, AnimationID.DOG_UPDATE_WOLF_DEFEND,
		AnimationID.DOG_UPDATE_JACKAL_DEFEND, AnimationID.DOG_UPDATE_FOX_DEFEND,
		AnimationID.DOG_UPDATE_FIGHT_ARENA_DEFEND, AnimationID.DOG_UPDATE_GODWARS_DEFEND
	);

	// The large and small scorpions were reworked together (SCORPION_UPDATE_* and
	// SMALL_SCORPION_UPDATE_*), and the jungle scorpion already mixes the large idle with the small
	// walk, so each set lists both families. Scoped to the scorpion categories, so the extra ids only
	// ever apply to scorpions.
	public static final Set<Integer> SCORPION_MODERN_ATTACKS = Set.of(
			AnimationID.SCORPION_UPDATE_ATTACK_TAIL, AnimationID.SMALL_SCORPION_UPDATE_ATTACK
	);
	public static final Set<Integer> SCORPION_MODERN_DEFENDS = Set.of(
			AnimationID.SCORPION_UPDATE_DEFEND, AnimationID.SMALL_SCORPION_UPDATE_DEFEND
	);
	public static final Set<Integer> SCORPION_MODERN_DEATHS = Set.of(
			AnimationID.SCORPION_UPDATE_DEATH, AnimationID.SMALL_SCORPION_UPDATE_DEATH
	);

	// GIANTRAT_ATTACK/BLOCK/DEATH (138/139/141) are the surviving 2005 seqs
	public static final Set<Integer> GIANT_RAT_MODERN_ATTACKS = Set.of(
		AnimationID.GIANT_RAT_UPDATE_ATTACK
	);
	public static final Set<Integer> GIANT_RAT_MODERN_DEFENDS = Set.of(
		AnimationID.GIANT_RAT_UPDATE_DEFEND
	);
	public static final Set<Integer> GIANT_RAT_MODERN_DEATHS = Set.of(
		AnimationID.GIANT_RAT_UPDATE_DEATH, AnimationID.GIANT_RAT_UPDATE_DEATH_FAST
	);

	// GIANTSPIDER_* (142-149) and SPIDER_* (279-282) are the surviving 2005 seqs
	public static final Set<Integer> SPIDER_MODERN_ATTACKS = Set.of(
		AnimationID.SPIDER_UPDATE_ATTACK, AnimationID.SPIDER_UPDATE_ATTACK_LARGE,
		AnimationID.SPIDER_UPDATE_TBW_BUSH_ATTACK,
		AnimationID.SMALL_SPIDER_UPDATE_ATTACK, AnimationID.SMALL_SPIDER_UPDATE_ATTACK_SOUND
	);
	public static final Set<Integer> SPIDER_MODERN_DEFENDS = Set.of(
		AnimationID.SPIDER_UPDATE_DEFEND, AnimationID.SPIDER_UPDATE_DEFEND_LARGE,
		AnimationID.SMALL_SPIDER_UPDATE_DEFEND, AnimationID.SMALL_SPIDER_UPDATE_DEFEND_SOUND
	);
	public static final Set<Integer> SPIDER_MODERN_DEATHS = Set.of(
		AnimationID.SPIDER_UPDATE_DEATH, AnimationID.SPIDER_UPDATE_DEATH_LARGE,
		AnimationID.SMALL_SPIDER_UPDATE_DEATH
	);
	// GIANTSPIDER_CASTING/TELEPORT (147-149) survive too, but the misc slot is many-to-one, so
	// these fall back to standing still like the hellhound's
	public static final Set<Integer> SPIDER_MODERN_MISC = Set.of(
		AnimationID.SPIDER_UPDATE_CASTING, AnimationID.SPIDER_UPDATE_TELEPORT,
		AnimationID.SPIDER_UPDATE_TELEPORT_REVERSE
	);

	// BEAR_* (37-44) are the surviving 2005 seqs
	public static final Set<Integer> BEAR_MODERN_ATTACKS = Set.of(
		AnimationID.BEAR_REWORK_ATTACK, AnimationID.BEAR_REWORK_CUB_ATTACK
	);
	public static final Set<Integer> BEAR_MODERN_DEFENDS = Set.of(
		AnimationID.BEAR_REWORK_DEFEND, AnimationID.BEAR_REWORK_CUB_DEFEND
	);
	public static final Set<Integer> BEAR_MODERN_DEATHS = Set.of(
		AnimationID.BEAR_REWORK_DEATH, AnimationID.BEAR_REWORK_CUB_DEATH
	);
	public static final Set<Integer> BEAR_MODERN_MISC = Set.of(
		AnimationID.BEAR_REWORK_READY_GRIZZLY, AnimationID.BEAR_REWORK_READY_CUB_GRIZZLY
	);

	// BAT_* (29-36) are the surviving 2005 seqs. OLAF2_GIANT_BAT plays the firebat set
	public static final Set<Integer> BAT_MODERN_ATTACKS = Set.of(
		AnimationID.BAT_REWORK_ATTACK, AnimationID.FIREBAT_ATTACK
	);
	public static final Set<Integer> BAT_MODERN_DEFENDS = Set.of(
		AnimationID.BAT_REWORK_DEFEND, AnimationID.FIREBAT_DEFEND
	);
	public static final Set<Integer> BAT_MODERN_DEATHS = Set.of(
		AnimationID.BAT_REWORK_DEATH, AnimationID.BAT_REWORK_DEATH_SMALL, AnimationID.FIREBAT_DEATH
	);

	// PENGUIN_* (234-238) are the surviving 2005 seqs; the live penguin plays the Cold War set
	public static final Set<Integer> PENGUIN_MODERN_ATTACKS = Set.of(AnimationID.PENG_GENTOO_ATTACK);
	public static final Set<Integer> PENGUIN_MODERN_DEFENDS = Set.of(AnimationID.PENG_GENTOO_DEFEND);
	public static final Set<Integer> PENGUIN_MODERN_DEATHS = Set.of(AnimationID.PENG_GENTOO_DEATH);

	// Every modern terrorbird clip is on framemap 1533, which none of the retro rigs fit
	public static final Set<Integer> TERRORBIRD_MODERN_ATTACKS = Set.of(AnimationID.POG_TERROR_BIRD_ATTACK);
	public static final Set<Integer> TERRORBIRD_MODERN_DEFENDS = Set.of(AnimationID.POG_TERROR_BIRD_DEFEND);
	public static final Set<Integer> TERRORBIRD_MODERN_DEATHS = Set.of(AnimationID.POG_TERROR_BIRD_DEATH);
	public static final Set<Integer> TERRORBIRD_MODERN_MISC = Set.of(
		AnimationID.POG_TERROR_BIRD_READY, AnimationID.POG_TERROR_BIRD_WALK,
		AnimationID.POG_TERROR_BIRD_READY_EXTRA, AnimationID.TERROR_BIRD_READY_EXTRA
	);
	public static final Set<Integer> MOUNTED_TERRORBIRD_MODERN_ATTACKS = Set.of(AnimationID.MOUNTED_TERRORBIRD_ATTACK);
	public static final Set<Integer> MOUNTED_TERRORBIRD_MODERN_DEFENDS = Set.of(AnimationID.MOUNTED_TERRORBIRD_DEFEND);
	public static final Set<Integer> MOUNTED_TERRORBIRD_MODERN_DEATHS = Set.of(AnimationID.MOUNTED_TERRORBIRD_DEATH);
	public static final Set<Integer> MOUNTED_TERRORBIRD_MODERN_MISC = Set.of(
		AnimationID.MOUNTED_TERRORBIRD_READY, AnimationID.MOUNTED_TERRORBIRD_READY_EXTRA,
		AnimationID.MOUNTED_TERRORBIRD_READY_TIMER, AnimationID.MOUNTED_TERRORBIRD_WALK,
		AnimationID.MOUNTED_TERRORBIRD_READY_TIMER_1X1, AnimationID.MOUNTED_TERRORBIRD_READY_1X1,
		AnimationID.MOUNTED_TERRORBIRD_WALK_1X1, AnimationID.MOUNTED_TERRORBIRD_GNOME_HANDS_OVER_FOOD,
		AnimationID.TERRORCHICK_FOOD_DELIVERY
	);

	// DOG_* (74-78) are the surviving 2005 seqs. Every live clip on the modern dog rig is listed
	public static final Set<Integer> WOLF_MODERN_ATTACKS = Set.of(
		AnimationID.DOG_UPDATE_WOLF_ATTACK, AnimationID.DOG_UPDATE_SMALL_DOG_ATTACK,
		AnimationID.DOG_UPDATE_MEDIUM_DOG_ATTACK, AnimationID.DOG_UPDATE_JACKAL_ATTACK,
		AnimationID.DOG_UPDATE_FIGHT_ARENA_ATTACK, AnimationID.DOG_UPDATE_HELLHOUND_GODWARS_ATTACK,
		AnimationID.DOG_UPDATE_SKELETON_HELLHOUND_ATTACK, AnimationID.WBR_VENTION_HELLHOUND_ATTACK
	);
	public static final Set<Integer> WOLF_MODERN_DEFENDS = Set.of(
		AnimationID.DOG_UPDATE_WOLF_DEFEND, AnimationID.DOG_UPDATE_MEDIUM_DOG_DEFEND,
		AnimationID.DOG_UPDATE_JACKAL_DEFEND, AnimationID.DOG_UPDATE_FOX_DEFEND,
		AnimationID.DOG_UPDATE_FIGHT_ARENA_DEFEND, AnimationID.DOG_UPDATE_GODWARS_DEFEND,
		AnimationID.DOG_UPDATE_SKELETON_HELLHOUND_DEFEND, AnimationID.WBR_VENTION_HELLHOUND_DEFEND
	);
	public static final Set<Integer> WOLF_MODERN_DEATHS = Set.of(
		AnimationID.DOG_UPDATE_WOLF_DEATH, AnimationID.DOG_UPDATE_WOLF_DEATH_QUICK,
		AnimationID.DOG_UPDATE_MEDIUM_DOG_DEATH, AnimationID.DOG_UPDATE_JACKAL_DEATH,
		AnimationID.DOG_UPDATE_FOX_DEATH, AnimationID.DOG_UPDATE_HELLHOUND_GODWARS_DEATH,
		AnimationID.WBR_VENTION_HELLHOUND_DEATH
	);
	public static final Set<Integer> WOLF_MODERN_MISC = Set.of(
		AnimationID.DOG_UPDATE_WOLF_READY, AnimationID.DOG_UPDATE_WOLF_WALK,
		AnimationID.DOG_UPDATE_WOLF_WALK_SLOW, AnimationID.DOG_UPDATE_SMALL_DOG_READY,
		AnimationID.DOG_UPDATE_SMALL_DOG_READY_SIMPLE, AnimationID.DOG_UPDATE_WALK,
		AnimationID.DOG_UPDATE_MEDIUM_DOG_WALK, AnimationID.DOG_UPDATE_FENNECFOX_WALK,
		AnimationID.DOG_UPDATE_SKELETON_HELLHOUND_WALK, AnimationID.DOG_UPDATE_HELLHOUND_WALK,
		AnimationID.DOG_UPDATE_HELLHOUND_GODWARS_WALK, AnimationID.DOG_UPDATE_HELLHOUND_GODWARS_DEATH_REVERSE,
		AnimationID.DOG_UPDATE_DIG, AnimationID.DOG_UPDATE_DIG_SMALL,
		AnimationID.LORE_DOG_READY, AnimationID.LORE_WOLF_READYEXTRA, AnimationID.BLOODHOUND_WALK,
		AnimationID.HUNTINGFOX_APPROACH, AnimationID.HUNTINGFOX_BACKOFF, AnimationID.HUNTINGFOX_MISSINGLOC,
		AnimationID.NPC_NATURE_SPIRIT_WOLF_SPAWN, AnimationID.NPC_NATURE_SPIRIT_WOLF_DESPAWN
	);

	// Cave bugs play their modern ids, which the bundle fills with Nov-2005 frames
	public static final Set<Integer> CAVE_BUG_MODERN_ATTACKS = Set.of(AnimationID.MONALISK_CAVE_BUG_ATTACK);
	public static final Set<Integer> CAVE_BUG_MODERN_DEFENDS = Set.of(AnimationID.MONALISK_CAVE_BUG_DEFEND);
	public static final Set<Integer> CAVE_BUG_MODERN_DEATHS = Set.of(
		AnimationID.MONALISK_MINI_CAVE_BUG_DEATH, AnimationID.MONALISK_GIANT_CAVE_BUG_DEATH,
		AnimationID.MONALISK_GIANT_CAVE_BUG_EXPLODE
	);

	public static final Set<Integer> DARK_BEAST_MODERN_ATTACKS = Set.of(AnimationID.DARK_BEAST_UPDATE_ATTACK);
	public static final Set<Integer> DARK_BEAST_MODERN_DEFENDS = Set.of(AnimationID.DARK_BEAST_UPDATE_DEFEND);
	public static final Set<Integer> DARK_BEAST_MODERN_DEATHS = Set.of(AnimationID.DARK_BEAST_UPDATE_DEATH);

	// Kalphites play their modern ids, which the bundle fills with 2005 frames. The ground family
	// (workers, soldiers, guardians, larvae, crawling queen) and the airborne queen ride different
	// 2005 rigs, so each set only names ids whose clips fit that family's meshes. That includes the
	// old ids live re-rigged onto each family's modern framemap rather than retiring
	public static final Set<Integer> KALPHITE_MODERN_ATTACKS = Set.of(
		AnimationID.KALPHITE_UPDATE_JAWS_ATTACK, AnimationID.KALPHITE_UPDATE_LARVAE_JAWS_ATTACK,
		AnimationID.KALPHITE_UPDATE_CLAW_ATTACK, AnimationID.KALPHITE_UPDATE_CLAW_LORD_ATTACK,
		AnimationID.KALPHITE_UPDATE_RANGED_ATTACK,
		AnimationID.KALPHITE_UPDATE_QUEEN_JAWS_ATTACK, AnimationID.KALPHITE_UPDATE_QUEEN_RANGED_ATTACK,
		AnimationID.KALPHITE_ATTACK_CLAWS, AnimationID.KALPHITE_LIGHTNING, AnimationID.KALPHITE_LIGHTNING_DUPE
	);
	public static final Set<Integer> KALPHITE_MODERN_DEFENDS = Set.of(
		AnimationID.KALPHITE_UPDATE_DEFEND, AnimationID.KALPHITE_UPDATE_QUEEN_DEFEND
	);
	public static final Set<Integer> KALPHITE_MODERN_DEATHS = Set.of(
		AnimationID.KALPHITE_UPDATE_DEATH, AnimationID.KALPHITE_UPDATE_LARVAE_DEATH,
		AnimationID.KALPHITE_UPDATE_LORD_DEATH, AnimationID.KALPHITE_UPDATE_QUEEN_DEATH
	);
	public static final Set<Integer> KALPHITE_FLYING_QUEEN_MODERN_ATTACKS = Set.of(
		AnimationID.KALPHITE_UPDATE_FLYING_QUEEN_STINGER_ATTACK,
		AnimationID.KALPHITE_UPDATE_FLYING_QUEEN_RANGED_ATTACK,
		AnimationID.KALPHITE_QUEEN_ATTACK_CLAWS, AnimationID.KALPHITE_QUEEN_LIGHTNING,
		AnimationID.KALPHITE_QUEEN_RANGED_ATTACK, AnimationID.KALPHITE_QUEEN_RANGED_ATTACK_DUPE
	);
	public static final Set<Integer> KALPHITE_FLYING_QUEEN_MODERN_DEFENDS = Set.of(
		AnimationID.KALPHITE_UPDATE_FLYING_QUEEN_DEFEND
	);
	public static final Set<Integer> KALPHITE_FLYING_QUEEN_MODERN_DEATHS = Set.of(
		AnimationID.KALPHITE_UPDATE_FLYING_QUEEN_DEATH
	);

	// Pre-instantiated archetypes for 2005 cache-backed assets
	public static final RetroNpcData LESSER_DEMON_DEFAULT = RetroNpcData.builder()
		.category(RetroNpcCategory.LESSER_DEMONS)
		.retroModelIds(new int[]{2943})
		.idleAnimationId(AnimationID.DEMON_READY)
		.walkAnimationId(AnimationID.DEMON_WALK)
		.attackAnimationId(AnimationID.DEMON_ATTACK)
		.defendAnimationId(AnimationID.DEMON_BLOCK)
		.deathAnimationId(AnimationID.DEMON_DEATH)
		.modernAttackAnims(DEMON_MODERN_ATTACKS)
		.modernDefendAnims(DEMON_MODERN_DEFENDS)
		.modernDeathAnims(DEMON_MODERN_DEATHS)
		.build();

	public static final RetroNpcData GREATER_DEMON_DEFAULT = RetroNpcData.builder()
		.category(RetroNpcCategory.GREATER_DEMONS)
		.retroModelIds(new int[]{2942})
		.idleAnimationId(AnimationID.DEMON_READY)
		.walkAnimationId(AnimationID.DEMON_WALK)
		.attackAnimationId(AnimationID.DEMON_ATTACK)
		.defendAnimationId(AnimationID.DEMON_BLOCK)
		.deathAnimationId(AnimationID.DEMON_DEATH)
		.modernAttackAnims(DEMON_MODERN_ATTACKS)
		.modernDefendAnims(DEMON_MODERN_DEFENDS)
		.modernDeathAnims(DEMON_MODERN_DEATHS)
		.build();

	// Black demons share mesh 2942 with greater demons and differ only by the 2005 opcode 40 pairs
	// (918 -> 4, 929 -> 4, 0 -> 931), which applyCacheDefinitions grafts on from the JSON row.
	public static final RetroNpcData BLACK_DEMON_DEFAULT = RetroNpcData.builder()
		.category(RetroNpcCategory.BLACK_DEMONS)
		.retroModelIds(new int[]{2942})
		.idleAnimationId(AnimationID.DEMON_READY)
		.walkAnimationId(AnimationID.DEMON_WALK)
		.attackAnimationId(AnimationID.DEMON_ATTACK)
		.defendAnimationId(AnimationID.DEMON_BLOCK)
		.deathAnimationId(AnimationID.DEMON_DEATH)
		.modernAttackAnims(DEMON_MODERN_ATTACKS)
		.modernDefendAnims(DEMON_MODERN_DEFENDS)
		.modernDeathAnims(DEMON_MODERN_DEATHS)
		.build();

	// Feb-2005 def 1472
	private static final short[] JUNGLE_DEMON_FIND = {918, 115, 898, 929, 900, 0};
	private static final short[] JUNGLE_DEMON_REPLACE = {14746, 9034, 9034, 14622, 9034, 555};

	public static final RetroNpcData JUNGLE_DEMON = RetroNpcData.builder()
		.category(RetroNpcCategory.GREATER_DEMONS)
		.retroModelIds(new int[]{2942})
		.idleAnimationId(AnimationID.DEMON_READY)
		.walkAnimationId(AnimationID.DEMON_WALK)
		.attackAnimationId(AnimationID.DEMON_ATTACK)
		.defendAnimationId(AnimationID.DEMON_BLOCK)
		.deathAnimationId(AnimationID.DEMON_DEATH)
		.scaleXZ(150)
		.scaleY(140)
		.recolors(JUNGLE_DEMON_FIND, JUNGLE_DEMON_REPLACE)
		.modernAttackAnims(DEMON_MODERN_ATTACKS)
		.modernDefendAnims(DEMON_MODERN_DEFENDS)
		.modernDeathAnims(DEMON_MODERN_DEATHS)
		.build();

	// Nov-2005 def 2919; mesh 9990 is bundle-only, on the Feb demon clips
	public static final RetroNpcData AGRITH_NAAR = RetroNpcData.builder()
		.category(RetroNpcCategory.GREATER_DEMONS)
		.retroModelIds(new int[]{9990})
		.idleAnimationId(AnimationID.DEMON_READY)
		.walkAnimationId(AnimationID.DEMON_WALK)
		.attackAnimationId(AnimationID.DEMON_ATTACK)
		.defendAnimationId(AnimationID.DEMON_BLOCK)
		.deathAnimationId(AnimationID.DEMON_DEATH)
		.scaleXZ(190)
		.scaleY(190)
		.modernAttackAnims(DEMON_MODERN_ATTACKS)
		.modernDefendAnims(DEMON_MODERN_DEFENDS)
		.modernDeathAnims(DEMON_MODERN_DEATHS)
		.build();

	// Retro mesh 2998 carries no color of its own - its whole palette (0, 41, 61, 127) is
	// saturation 0, a greyscale ramp - so the 2005 client gave each dragon its color by
	// recoloring one index. Index 61 is 57% of the mesh; the rest is black, shadow and highlight
	// detail that stayed gray in 2005 too.
	private static final int DRAGON_BODY_GREY = 61;

	// Colors as the 2005 cache specified them. Baby blue comes from the 2005 "Baby blue dragon"
	// (def 52) and is the same value the adult "Blue dragon" (def 55) uses - which is what makes
	// the other three trustworthy: every 2005 dragon recolors DRAGON_BODY_GREY to its own color,
	// so the adult defs supply the colors for the baby variants that postdate the cache.
	private static final int DRAGON_BLUE = -25049;
	private static final int DRAGON_RED = 687;     // 2005 "Red dragon", def 53
	private static final int DRAGON_GREEN = 22051; // 2005 "Green dragon", def 941
	private static final int DRAGON_BLACK = 16;    // 2005 "Black dragon", def 54

	private static RetroNpcData babyDragon(int bodyColor)
	{
		return RetroNpcData.builder()
			.category(RetroNpcCategory.BABY_DRAGONS)
			.retroModelIds(new int[]{2998})
			.idleAnimationId(AnimationID.BDRAG_READY)
			.walkAnimationId(AnimationID.BDRAG_WALK)
			.recolor(DRAGON_BODY_GREY, bodyColor)
			.build();
	}

	// Only the blue variant existed in February 2005, so the other three are registered here
	// rather than coming from the generated JSON. Combat slots stay -1 for the same reason as the
	// BABY_DRAGONS branch in createMappingData.
	public static final RetroNpcData BABY_BLUE_DRAGON = babyDragon(DRAGON_BLUE);
	public static final RetroNpcData BABY_RED_DRAGON = babyDragon(DRAGON_RED);
	public static final RetroNpcData BABY_GREEN_DRAGON = babyDragon(DRAGON_GREEN);
	public static final RetroNpcData BABY_BLACK_DRAGON = babyDragon(DRAGON_BLACK);

	// Mithril, adamant and rune dragons postdate the 2005 cache, so they have no definition and no
	// generated row. They wear the bronze/iron/steel mesh set, which is one greyscale ramp told apart
	// by three opcode 40 pairs on these slots - the same slots every 2005 metal dragon recolors.
	private static final short[] METAL_DRAGON_COLOR_SLOTS = {61, 33, 41};

	// The colors follow the live dragons, since 2005 has none to give. Each takes the face-weighted
	// dominant hue and saturation of its live mesh with its recolors applied, and the brightness
	// ladder of the 2005 metal whose live palette is nearest in brightness:
	//   mithril  live hue 42 sat 2, brightness 16-53 -> iron's 43/30/35
	//   adamant  live hue 24 sat 1, brightness 16-76 -> bronze's 43/39/45
	//   rune     live hue 38 sat 1, brightness 30-80 -> steel's 51/39/43
	private static final short[] MITHRIL_DRAGON_COLORS = {-22229, -22242, -22237};
	private static final short[] ADAMANT_DRAGON_COLORS = {24747, 24743, 24749};
	private static final short[] RUNE_DRAGON_COLORS = {-26445, -26457, -26453};

	// Mirrors the ADULT_DRAGONS branch of createMappingData, which is what the bronze, iron and steel
	// rows go through, so all six metals play the same sequences
	private static RetroNpcData metalDragon(short[] colors, int scale)
	{
		return RetroNpcData.builder()
			.category(RetroNpcCategory.ADULT_DRAGONS)
			.retroModelIds(new int[]{4986, 5022, 4987})
			.idleAnimationId(AnimationID.DRAGON_READY)
			.walkAnimationId(AnimationID.DRAGON_WALK)
			.attackAnimationId(AnimationID.DRAGON_ATTACK)
			.defendAnimationId(AnimationID.DRAGON_BLOCK)
			.scaleXZ(scale)
			.scaleY(scale)
			.recolors(METAL_DRAGON_COLOR_SLOTS, colors)
			.modernAttackAnims(DRAGON_MODERN_ATTACKS)
			.modernDefendAnims(DRAGON_MODERN_DEFENDS)
			.modernDeathAnims(DRAGON_MODERN_DEATHS)
			.attackAnimationOverride(AnimationID.DRAGON_FIREBREATH_ALL_ATTACK, AnimationID.BRUT_DRAGON_CASTING)
			.build();
	}

	// Mith dragons are a bit smaller than Addy/Rune Dragons
	public static final RetroNpcData MITHRIL_DRAGON = metalDragon(MITHRIL_DRAGON_COLORS, 110);
	public static final RetroNpcData ADAMANT_DRAGON = metalDragon(ADAMANT_DRAGON_COLORS, 128);
	public static final RetroNpcData RUNE_DRAGON = metalDragon(RUNE_DRAGON_COLORS, 128);

	// Brutal dragons postdate the 2005 cache: the chromatic mesh of their color, body at full saturation
	private static final int FULL_SATURATION = 0x380;

	// Black has no hue to saturate, so it keeps the body and takes the live brutal's red as an accent
	// 41 is the wing undersides, 127 the lighter body trim
	private static final short[] BRUTAL_BLACK_SLOTS = {DRAGON_BODY_GREY, 41, 127};
	private static final short[] BRUTAL_BLACK_COLORS = {DRAGON_BLACK, 920, 920};

	private static RetroNpcData brutalDragon(int bodyColor)
	{
		return brutalDragon(new short[]{DRAGON_BODY_GREY}, new short[]{(short) (bodyColor | FULL_SATURATION)});
	}

	private static RetroNpcData brutalDragon(short[] slots, short[] colors)
	{
		return RetroNpcData.builder()
			.category(RetroNpcCategory.ADULT_DRAGONS)
			.retroModelIds(new int[]{2853, 2854})
			.idleAnimationId(AnimationID.DRAGON_READY)
			.walkAnimationId(AnimationID.DRAGON_WALK)
			.attackAnimationId(AnimationID.DRAGON_ATTACK)
			.defendAnimationId(AnimationID.DRAGON_BLOCK)
			.recolors(slots, colors)
			.modernAttackAnims(DRAGON_MODERN_ATTACKS)
			.modernDefendAnims(DRAGON_MODERN_DEFENDS)
			.modernDeathAnims(DRAGON_MODERN_DEATHS)
			.attackAnimationOverride(AnimationID.DRAGON_FIREBREATH_ALL_ATTACK, AnimationID.BRUT_DRAGON_CASTING)
			.build();
	}

	public static final RetroNpcData BRUTAL_GREEN_DRAGON = brutalDragon(DRAGON_GREEN);
	public static final RetroNpcData BRUTAL_BLUE_DRAGON = brutalDragon(DRAGON_BLUE);
	public static final RetroNpcData BRUTAL_RED_DRAGON = brutalDragon(DRAGON_RED);
	public static final RetroNpcData BRUTAL_BLACK_DRAGON = brutalDragon(BRUTAL_BLACK_SLOTS, BRUTAL_BLACK_COLORS);

	// Frost dragons postdate the 2005 cache: the metal mesh in an Ice warrior's colours, with the
	// live Frost dragon's own transparency on the body and head (4987 is the ground shadow)
	private static final short[] FROST_ICE_WARRIOR_COLORS = {-29744, -29744, -29744};
	private static final short[] FROST_ICE_QUEEN_GUARD_COLORS = {-22052, -23327, -26150};
	private static final int FROST_TRANSPARENCY = 60;

	private static RetroNpcData frostDragon(short[] colors)
	{
		return RetroNpcData.builder()
			.category(RetroNpcCategory.FROST_DRAGONS)
			.retroModelIds(new int[]{4986, 5022, 4987})
			.idleAnimationId(AnimationID.DRAGON_READY)
			.walkAnimationId(AnimationID.DRAGON_WALK)
			.attackAnimationId(AnimationID.DRAGON_ATTACK)
			.defendAnimationId(AnimationID.DRAGON_BLOCK)
			// The live def's scale, as with mithril
			.scaleXZ(110)
			.scaleY(110)
			.recolors(METAL_DRAGON_COLOR_SLOTS, colors)
			.faceMaterial(RetroFaceMaterial.part(4986).transparency(FROST_TRANSPARENCY))
			.faceMaterial(RetroFaceMaterial.part(5022).transparency(FROST_TRANSPARENCY))
			.modernAttackAnims(DRAGON_MODERN_ATTACKS)
			.modernDefendAnims(DRAGON_MODERN_DEFENDS)
			.modernDeathAnims(DRAGON_MODERN_DEATHS)
			.attackAnimationOverride(AnimationID.DRAGON_FIREBREATH_ALL_ATTACK, AnimationID.BRUT_DRAGON_CASTING)
			.build();
	}

	public static final RetroNpcData FROST_DRAGON_VARIANT_1 = frostDragon(FROST_ICE_QUEEN_GUARD_COLORS);
	public static final RetroNpcData FROST_DRAGON_VARIANT_2 = frostDragon(FROST_ICE_WARRIOR_COLORS);

	// Lava dragons postdate the 2005 cache: the 2005 Black dragon, with the live dragon's lava
	// texture under the wings (41 within their transform groups), on the claws (127 on the body)
	// and on the horns (115 on the head)
	private static final int LAVA_TEXTURE = 31;
	private static final int[] DRAGON_WING_GROUPS = {64, 66, 67, 68, 69, 70, 71, 72};
	private static final int DRAGON_HORN_GREY = 115;
	private static final int DRAGON_WING_UNDERSIDE_GREY = 41;
	private static final int DRAGON_CLAW_GREY = 127;

	public static final RetroNpcData LAVA_DRAGON = RetroNpcData.builder()
		.category(RetroNpcCategory.LAVA_DRAGONS)
		.retroModelIds(new int[]{2853, 2854})
		.idleAnimationId(AnimationID.DRAGON_READY)
		.walkAnimationId(AnimationID.DRAGON_WALK)
		.attackAnimationId(AnimationID.DRAGON_ATTACK)
		.defendAnimationId(AnimationID.DRAGON_BLOCK)
		.recolor(DRAGON_BODY_GREY, DRAGON_BLACK)
		.faceMaterial(RetroFaceMaterial.part(2853).groups(DRAGON_WING_GROUPS).colors(DRAGON_WING_UNDERSIDE_GREY)
			.texture(LAVA_TEXTURE))
		.faceMaterial(RetroFaceMaterial.part(2853).colors(DRAGON_CLAW_GREY).texture(LAVA_TEXTURE))
		.faceMaterial(RetroFaceMaterial.part(2854).colors(DRAGON_HORN_GREY).texture(LAVA_TEXTURE))
		.modernAttackAnims(DRAGON_MODERN_ATTACKS)
		.modernDefendAnims(DRAGON_MODERN_DEFENDS)
		.modernDeathAnims(DRAGON_MODERN_DEATHS)
		.attackAnimationOverride(AnimationID.DRAGON_FIREBREATH_ALL_ATTACK, AnimationID.BRUT_DRAGON_CASTING)
		.build();

	public static final RetroNpcData IMP_DEFAULT = RetroNpcData.builder()
		.category(RetroNpcCategory.IMPS)
		.retroModelIds(new int[]{2887})
		.idleAnimationId(171)
		.walkAnimationId(168)
		.attackAnimationId(169)
		.defendAnimationId(170)
		.deathAnimationId(172)
		.modernAttackAnims(IMP_MODERN_ATTACKS)
		.modernDefendAnims(IMP_MODERN_DEFENDS)
		.modernDeathAnims(IMP_MODERN_DEATHS)
		.build();

	public static final RetroNpcData SKELETON_UNARMED = RetroNpcData.builder()
		.category(RetroNpcCategory.SKELETONS)
		.retroModelIds(new int[]{2944})
		.idleAnimationId(262)
		.walkAnimationId(259)
		.attackAnimationId(260)
		.defendAnimationId(261)
		.deathAnimationId(263)
		.modernAttackAnims(SKELETON_MODERN_ATTACKS)
		.modernDefendAnims(SKELETON_MODERN_DEFENDS)
		.modernDeathAnims(SKELETON_MODERN_DEATHS)
		.build();

	public static final RetroNpcData SKELETON_ARMED = RetroNpcData.builder()
		.category(RetroNpcCategory.SKELETONS)
		.retroModelIds(new int[]{2944, 2946})
		.idleAnimationId(262)
		.walkAnimationId(259)
		.attackAnimationId(260)
		.defendAnimationId(261)
		.deathAnimationId(263)
		.modernAttackAnims(SKELETON_MODERN_ATTACKS)
		.modernDefendAnims(SKELETON_MODERN_DEFENDS)
		.modernDeathAnims(SKELETON_MODERN_DEATHS)
		.build();

	// The 2005 giant skeleton is def 93: named plain "Skeleton", level 45, and nothing but the armed
	// kit scaled up - the same name and level live GIANTSKELETON still carries. The generator keeps
	// only the lowest id per name, which is why npc-mappings.json never showed it.
	private static final int GIANT_SKELETON_SCALE = 170;

	public static final RetroNpcData SKELETON_GIANT = RetroNpcData.builder()
		.category(RetroNpcCategory.SKELETONS)
		.retroModelIds(new int[]{2944, 2946})
		.idleAnimationId(262)
		.walkAnimationId(259)
		.attackAnimationId(260)
		.defendAnimationId(261)
		.deathAnimationId(263)
		.scaleXZ(GIANT_SKELETON_SCALE)
		.scaleY(GIANT_SKELETON_SCALE)
		.modernAttackAnims(SKELETON_MODERN_ATTACKS)
		.modernDefendAnims(SKELETON_MODERN_DEFENDS)
		.modernDeathAnims(SKELETON_MODERN_DEATHS)
		.build();

	/**
	 * The six parts of 2005 definition 94, the only Skeleton Mage in that cache. It is not the
	 * skeleton mesh at all but generic human kit, tinted bone by its opcode 40 pairs - the same failure
	 * the guards had. 292, 170 and 256 had their ids reused (the missing torso), and 209, 251 and 325
	 * survive but were re-bound to the live human rig, so both geometry and clips come from the bundle.
	 */
	private static final int[] SKELETON_MAGE_PARTS = {209, 251, 292, 170, 256, 325};

	// The live mage plays the skeleton rig's SKELETON_UPDATE_* family, so the skeleton modern sets are
	// what detect its combat actions; the 2005 human sequences below are what gets played. It fights
	// in two styles: its melee swings are the skeleton's and take the 2005 unarmed punch, while its
	// spells have casts of their own and take the 2005 cast.
	public static final RetroNpcData SKELETON_MAGE = RetroNpcData.builder()
		.category(RetroNpcCategory.SKELETON_MAGES)
		.retroModelIds(SKELETON_MAGE_PARTS)
		.idleAnimationId(AnimationID.HUMAN_READY)
		.walkAnimationId(AnimationID.HUMAN_WALK_F)
		.attackAnimationId(AnimationID.HUMAN_UNARMEDPUNCH)
		.attackAnimationOverride(AnimationID.HUMAN_CASTSTRIKE,
			AnimationID.SKELETON_UPDATE_MAGE_CASTING, AnimationID.SKELETON_STRIKE_CASTING,
			AnimationID.SKELETON_UPDATE_MAGE_CASTING_SWANSONG)
		.defendAnimationId(AnimationID.HUMAN_UNARMEDBLOCK)
		.deathAnimationId(AnimationID.HUMAN_DEATH)
		.modernAttackAnims(SKELETON_MODERN_ATTACKS)
		.modernDefendAnims(SKELETON_MODERN_DEFENDS)
		.modernDeathAnims(SKELETON_MODERN_DEATHS)
		.build();

	public static final RetroNpcData ZOMBIE_UNARMED = RetroNpcData.builder()
		.category(RetroNpcCategory.ZOMBIES)
		.retroModelIds(new int[]{2931})
		.idleAnimationId(301)
		.walkAnimationId(298)
		.attackAnimationId(299)
		.defendAnimationId(300)
		.deathAnimationId(302)
		.modernAttackAnims(ZOMBIE_MODERN_ATTACKS)
		.modernDefendAnims(ZOMBIE_MODERN_DEFENDS)
		.modernDeathAnims(ZOMBIE_MODERN_DEATHS)
		.build();

	public static final RetroNpcData ZOMBIE_ARMED = RetroNpcData.builder()
		.category(RetroNpcCategory.ZOMBIES)
		.retroModelIds(new int[]{2931, 2932})
		.idleAnimationId(301)
		.walkAnimationId(298)
		.attackAnimationId(299)
		.defendAnimationId(300)
		.deathAnimationId(302)
		.modernAttackAnims(ZOMBIE_MODERN_ATTACKS)
		.modernDefendAnims(ZOMBIE_MODERN_DEFENDS)
		.modernDeathAnims(ZOMBIE_MODERN_DEATHS)
		.build();

	/**
	 * The nine 2005 parts of a guard's kit, in the order the definition lists them: torso, a strap,
	 * the head, arms, legs, hands, boots, and the two held items.
	 */
	private static final int[] GUARD_PARTS = {233, 246, 294, 151, 176, 254, 185, 519, 541};

	/**
	 * The same kit with the battleaxe in place of the sword, for Falador's axe guard.
	 */
	private static final int[] GUARD_AXE_PARTS = {233, 246, 294, 151, 176, 254, 185, 550, 541};

	/**
	 * The seven 2005 parts of an Ardougne guard, in the order the definition lists them. Six of
	 * body and kit plus one held weapon - no shield, and the live NPC carries none either.
	 */
	private static final int[] ARDOUGNE_GUARD_PARTS = {225, 301, 162, 179, 274, 185, 502};

	/**
	 * The same kit with no weapon, for the guards posted inside the Carnillean mansion.
	 */
	private static final int[] ARDOUGNE_CARNILLEAN_PARTS = {225, 301, 162, 179, 274, 185};

	/**
	 * The 2005 Ardougne guard's opcode 40 pairs, from definition 32.
	 */
	private static final short[] ARDOUGNE_RECOLOR_FIND = {25238, 8741};
	private static final short[] ARDOUGNE_RECOLOR_REPLACE = {811, -21597};

	/**
	 * The male bow guard from the live cache
	 */
	private static final int[] BOW_GUARD_LIVE_PARTS =
		{233, 250, 9458, 9450, 176, 28285, 185, 563, 215};

	/**
	 * NPCs in an injection-only category that are built from the live cache
	 */
	private static final Set<Integer> LIVE_GEOMETRY_IDS = Set.of(NpcID.FAI_FALADOR_GUARD4_F);

	/**
	 * Whether this NPC is built from the live cache even though its category is injection-only.
	 */
	public static boolean usesLiveGeometry(int npcId)
	{
		return LIVE_GEOMETRY_IDS.contains(npcId);
	}

	public static final RetroNpcData GUARD_DEFAULT = RetroNpcData.builder()
		.category(RetroNpcCategory.GUARDS)
		.retroModelIds(GUARD_PARTS)
		.idleAnimationId(808)
		.walkAnimationId(819)
		.attackAnimationId(422)
		.defendAnimationId(424)
		.deathAnimationId(836)
		.modernAttackAnims(GUARD_MODERN_ATTACKS)
		.modernDefendAnims(GUARD_MODERN_DEFENDS)
		.modernDeathAnims(GUARD_MODERN_DEATHS)
		.build();

	/**
	 * Builds an Ardougne guard. The town's own 2005 costume, not the Varrock kit in other colors:
	 * seven different meshes, of which only the boots (185) are shared with the town guard
	 */
	private static RetroNpcData ardougneGuard(int[] models)
	{
		return RetroNpcData.builder()
			.category(RetroNpcCategory.GUARDS)
			.retroModelIds(models)
			.idleAnimationId(808)
			.walkAnimationId(819)
			.attackAnimationId(422)
			.defendAnimationId(424)
			.deathAnimationId(836)
			.modernAttackAnims(GUARD_MODERN_ATTACKS)
			.modernDefendAnims(GUARD_MODERN_DEFENDS)
			.modernDeathAnims(GUARD_MODERN_DEATHS)
			.recolors(ARDOUGNE_RECOLOR_FIND, ARDOUGNE_RECOLOR_REPLACE)
			.build();
	}

	public static final RetroNpcData ARDOUGNE_GUARD_DEFAULT = ardougneGuard(ARDOUGNE_GUARD_PARTS);

	// 2005 def 887 is the one guard of the costume who talks, with head 60
	public static final RetroNpcData CARNILLEAN_GUARD_DEFAULT = ardougneGuard(ARDOUGNE_CARNILLEAN_PARTS)
		.withChathead(new int[]{60});

	/**
	 * 2005 definition 1183, 4044 is the bow.
	 */
	private static final int[] ELF_ARCHER_PARTS = {4014, 4018, 4022, 4024, 4044};

	/**
	 * 2005 definition 1184, Elf with the pike
	 */
	private static final int[] ELF_WARRIOR_PARTS = {4014, 4018, 4022, 4024, 4033};

	private static final int[] ARIANWYN_PARTS = {4015, 4021, 4023, 4025, 4027};

	// 4027 is Arianwyn's cloak, not a held item, so her bow is added rather than swapped in
	private static final int[] ARIANWYN_BOW_PARTS = {4015, 4021, 4023, 4025, 4027, 4044};

	private static final int[] ISLWYN_PARTS = {4015, 4020, 4023, 4025};

	private static final int[] ISLWYN_BOW_PARTS = {4015, 4020, 4023, 4025, 4044};

	/**
	 * 2005 definition 1679.
	 */
	private static final int[] ELUNED_PARTS = {4030, 4032, 4028, 4031, 4029};

	private static final short[] ISLWYN_RECOLOR_FIND = {16701, 9152};
	private static final short[] ISLWYN_RECOLOR_REPLACE = {16945, 111};

	private static final short[] ELUNED_RECOLOR_FIND = {16701, 9137, 4550};
	private static final short[] ELUNED_RECOLOR_REPLACE = {25145, 8, 7062};

	/**
	 * An elf in 2005 human kit. Only the pose is set here: combat ids pass straight through to the
	 * bundle's 2005 clips, the same way the guards' weapon families do.
	 * <p>
	 * Each named elf carries its definition's opcode 60 head: 4011 for Islwyn, 4012 for Arianwyn,
	 * 4013 for Eluned. The warriors 1183 and 1184 had none - they could not be talked to - so they
	 * keep the modern chathead.
	 */
	private static RetroNpcData.Builder elf(int[] parts, int idle)
	{
		return RetroNpcData.builder()
			.category(RetroNpcCategory.ELVES)
			.retroModelIds(parts)
			.idleAnimationId(idle)
			.walkAnimationId(AnimationID.HUMAN_WALK_F)
			.deathAnimationId(AnimationID.HUMAN_DEATH)
			.modernAttackAnims(ELF_MODERN_ATTACKS)
			.modernDefendAnims(ELF_MODERN_DEFENDS)
			.modernDeathAnims(ELF_MODERN_DEATHS);
	}

	private static RetroNpcData.Builder bowElf(int[] parts, int idle)
	{
		return elf(parts, idle)
			.attackAnimationId(AnimationID.HUMAN_BOW)
			.defendAnimationId(AnimationID.HUMAN_UNARMEDBLOCK);
	}

	public static final RetroNpcData ELF_ARCHER = bowElf(ELF_ARCHER_PARTS, AnimationID.HUMAN_STAFFREADY).build();

	public static final RetroNpcData ELF_WARRIOR = elf(ELF_WARRIOR_PARTS, AnimationID.HUMAN_STAFFREADY)
		.attackAnimationId(AnimationID.HUMAN_SCYTHE_SWEEP)
		.defendAnimationId(AnimationID.HUMAN_SPEAR_BLOCK)
		.build();

	public static final RetroNpcData ARIANWYN_DEFAULT = elf(ARIANWYN_PARTS, AnimationID.HUMAN_READY)
		.chathead(4012)
		.build();

	public static final RetroNpcData ARIANWYN_BOW = bowElf(ARIANWYN_BOW_PARTS, AnimationID.HUMAN_READY)
		.chathead(4012)
		.build();

	public static final RetroNpcData ISLWYN_DEFAULT = elf(ISLWYN_PARTS, AnimationID.HUMAN_READY)
		.recolors(ISLWYN_RECOLOR_FIND, ISLWYN_RECOLOR_REPLACE)
		.chathead(4011)
		.build();

	public static final RetroNpcData ISLWYN_BOW = bowElf(ISLWYN_BOW_PARTS, AnimationID.HUMAN_READY)
		.recolors(ISLWYN_RECOLOR_FIND, ISLWYN_RECOLOR_REPLACE)
		.chathead(4011)
		.build();

	public static final RetroNpcData ELUNED_DEFAULT = elf(ELUNED_PARTS, AnimationID.HUMAN_READY)
		.recolors(ELUNED_RECOLOR_FIND, ELUNED_RECOLOR_REPLACE)
		.chathead(4013)
		.build();

	/**
	 * A Lletya elf from the Nov-2005 cache. That build re-authored the human rig, so these meshes and
	 * the clips that animate them are stored apart from the Feb-2005 kit above, at
	 * {@link RetroAssetBundle#NOV_HUMAN_KEY_BASE}. Every Nov elf stands in 808 and walks in 819 - the
	 * warriors included, where their Feb counterparts stood in 813 - and like the Feb elves, combat
	 * ids pass straight through to the clips the bundle carries under that base.
	 * <p>
	 * Parts, recolor pairs and resize are each definition's own, in npc.dat order, and so is the
	 * dialogue head, on the Nov head rig in the same namespace. 2360 and 2362 had no head.
	 */
	private static RetroNpcData.Builder novElf(int[] parts, short[] find, short[] replace, int scaleXZ,
		int scaleY)
	{
		return elf(parts, AnimationID.HUMAN_READY)
			.assetKeyBase(RetroAssetBundle.NOV_HUMAN_KEY_BASE)
			.recolors(find, replace)
			.scaleXZ(scaleXZ)
			.scaleY(scaleY);
	}

	/** Nov-2005 definition 2359, the Elf warrior with the pike and the old Iorwerth head 4020. */
	public static final RetroNpcData NOV_ELF_WARRIOR = novElf(new int[]{4020, 4025, 4016, 4033, 4023},
		new short[]{9152, 6449, 25886}, new short[]{8912, 7646, 7646}, 127, 120)
		.attackAnimationId(AnimationID.HUMAN_SCYTHE_SWEEP)
		.defendAnimationId(AnimationID.HUMAN_SPEAR_BLOCK)
		.chathead(4011)
		.build();

	/** Nov-2005 definition 2360, the second pike warrior, on the Lletya head 8266. */
	public static final RetroNpcData NOV_ELF_WARRIOR2 = novElf(new int[]{8266, 4025, 4016, 4033, 4023},
		new short[]{9137, 6449, 4550}, new short[]{9112, 7646, 6829}, 127, 120)
		.attackAnimationId(AnimationID.HUMAN_SCYTHE_SWEEP)
		.defendAnimationId(AnimationID.HUMAN_SPEAR_BLOCK)
		.build();

	/** Nov-2005 definition 2361, the Elf warrior with the bow. */
	public static final RetroNpcData NOV_ELF_ARCHER = novElf(new int[]{8266, 4025, 4016, 4044, 4023},
		new short[]{9152, 9137, 25886}, new short[]{8910, 5429, 7646}, 127, 120)
		.attackAnimationId(AnimationID.HUMAN_BOW)
		.defendAnimationId(AnimationID.HUMAN_UNARMEDBLOCK)
		.chathead(8261)
		.build();

	/** Nov-2005 definition 2362, the second bow warrior, on the head 8263. */
	public static final RetroNpcData NOV_ELF_ARCHER2 = novElf(new int[]{8263, 4025, 4016, 4044, 4023},
		new short[]{9152, 9137, 4550}, new short[]{8910, 5429, 6699}, 128, 125)
		.attackAnimationId(AnimationID.HUMAN_BOW)
		.defendAnimationId(AnimationID.HUMAN_UNARMEDBLOCK)
		.build();

	/** Nov-2005 definition 1777. */
	public static final RetroNpcData ILFEEN = novElf(new int[]{4029, 4030, 4032, 3194, 4028, 4031},
		new short[]{17864, 14517, 9327}, new short[]{7845, 8753, 6478}, 128, 128).chathead(4013).build();

	/** Nov-2005 definition 2352, the general store. */
	public static final RetroNpcData EUDAV = novElf(new int[]{8264, 8268, 6975, 8267},
		new short[]{7595, 8792}, new short[]{6587, 7634}, 127, 120).chathead(8258).build();

	/** Nov-2005 definition 2353, the seamstress. */
	public static final RetroNpcData ORONWEN = novElf(new int[]{4030, 6981, 480, 6978, 8270},
		new short[]{7595, 8792}, new short[]{6587, 16706}, 128, 129).chathead(4013).build();

	/** Nov-2005 definition 2354. */
	public static final RetroNpcData LLETYA_BANKER_MALE = novElf(new int[]{8266, 8269, 6975, 6976},
		new short[]{107, 7595, 8792, 8652}, new short[]{7390, 7376, 7479, 5400}, 128, 128).chathead(8261).build();

	/** Nov-2005 definition 2355. */
	public static final RetroNpcData LLETYA_BANKER_FEMALE = novElf(new int[]{4030, 6980, 480, 6978, 6979},
		new short[]{107, 7595, 8792, 9137, 14517, 8652}, new short[]{7390, 7376, 7479, 4502, 7479, 6439},
		135, 130).chathead(4013).build();

	/** Nov-2005 definition 2356, the bow seller. */
	public static final RetroNpcData DALLDAV = novElf(new int[]{4021, 6977, 6975, 8267},
		new short[]{8792, 7595, 8741}, new short[]{7634, 13867, 13867}, 127, 120).chathead(4012).build();

	/** Nov-2005 definition 2357, the cook. */
	public static final RetroNpcData GETHIN = novElf(new int[]{8357, 8263, 8268, 6975, 6976},
		new short[]{107, 7595, 8792}, new short[]{7390, 6480, 6583}, 128, 128).chathead(8257, 41).build();

	/** Nov-2005 definition 2363. */
	public static final RetroNpcData GOREU = novElf(new int[]{8266, 6977, 6975, 4023},
		new short[]{16701, 9137, 25886}, new short[]{7613, 5429, 7646}, 127, 113).chathead(8261).build();

	/** Nov-2005 definition 2364. */
	public static final RetroNpcData YSGAWYN = novElf(new int[]{4020, 8269, 6975, 8267},
		new short[]{16701, 9137, 25886, 8792, 9152}, new short[]{7613, 5429, 7646, 13762, 8101},
		132, 131).chathead(4011).build();

	/** Nov-2005 definition 2365. */
	public static final RetroNpcData ARVEL = novElf(new int[]{4030, 6981, 480, 6978, 6979},
		new short[]{16701, 9137, 25886, 8792, 8652, 14517}, new short[]{7613, 8109, 7646, 13762, 7595, 7595},
		128, 128).chathead(4013).build();

	/** Nov-2005 definition 2366. */
	public static final RetroNpcData MAWRTH = novElf(new int[]{4030, 6980, 480, 6978, 6979},
		new short[]{14517}, new short[]{7595}, 123, 110).chathead(4013).build();

	/** Nov-2005 definition 2367. */
	public static final RetroNpcData KELYN = novElf(new int[]{4030, 6981, 6978, 6979},
		new short[]{16701, 9137, 25886}, new short[]{7613, 5429, 7646}, 128, 128).chathead(4013).build();

	/** Nov-2005 definition 2368, an elven child. */
	public static final RetroNpcData EOIN = novElf(new int[]{8264, 8269, 6975, 6976},
		new short[]{9137, 8792}, new short[]{8117, 11592}, 100, 79).chathead(8259).build();

	/** Nov-2005 definition 2369, an elven child. */
	public static final RetroNpcData IONA = novElf(new int[]{4021, 6977, 6975, 8267},
		new short[]{9137, 8792}, new short[]{8117, 11592}, 106, 87).chathead(8260).build();

	/*
	 * The colors painted on the Nov Lletya kits' meshes, by what they cover - measured on the meshes
	 * themselves, so these are the slots a recolor aims at, not colors anyone sees. Packed HSL, like
	 * every color here.
	 */
	/** Hair on the Lletya heads. */
	private static final short KIT_HAIR = 9137;
	/** Hair on the old Iorwerth head 4020. */
	private static final short KIT_HAIR_OLD_HEAD = 9152;
	/** The main garment. */
	private static final short KIT_GARMENT = 8792;
	/** The tunic on the older parts, the warriors' included. */
	private static final short KIT_TUNIC = 16701;
	/** The secondary cloth. */
	private static final short KIT_SECONDARY = 8652;
	/** Trim, belts and boots. */
	private static final short KIT_TRIM = 7595;
	/** The hood on chathead 4012, which the body part 4021 paints KIT_TRIM. */
	private static final short KIT_HOOD = 8741;
	/** The low band on the warrior's body 4016. */
	private static final short KIT_WARRIOR_BAND = 12469;
	/** The two colors of the pike 4033 that definition 2359 paints wood. */
	private static final short KIT_PIKE_SHAFT = 6449;
	private static final short KIT_PIKE_BAND = 25886;
	/** The wood definition 2359 paints the pike. */
	private static final short PIKE_WOOD = 7646;

	/** The hair and cloth slots of the Nov Lletya kits, which a Prifddinas citizen's own colors replace. */
	private static final short[] CITIZEN_RECOLOR_FIND = {
		KIT_HAIR, KIT_HAIR_OLD_HEAD, KIT_GARMENT, KIT_TUNIC, KIT_SECONDARY, KIT_TRIM, KIT_HOOD};

	/**
	 * The Lletya outfits a citizen can wear, by body. Gethin's chef's hat and the children are left
	 * out, and the female banker is Mawrth's outfit at another size. Each keeps its own resize.
	 */
	private static final RetroNpcData[] CITIZEN_MALE_KITS = {GOREU, YSGAWYN, EUDAV, DALLDAV, LLETYA_BANKER_MALE};

	private static final RetroNpcData[] CITIZEN_FEMALE_KITS = {ARVEL, MAWRTH, KELYN, ORONWEN};

	/**
	 * A Prifddinas citizen, who has no 2005 definition: a Lletya outfit for the same body, chosen by
	 * id so a crowd is not all one elf, worn in the citizen's own live colors. Every citizen recolors
	 * the same six live indices - three shades of hair, then three of clothing - and the clothing is
	 * what tells the eight clans apart, so carrying the live values over is what makes a Hefin
	 * citizen crimson and an Iorwerth one near-black, the odd mixed outfit included.
	 * <p>
	 * The lightest hair shade goes to the head, and the clothing shades go lightest to darkest onto
	 * the main garment, the secondary cloth and the trim.
	 */
	static RetroNpcData citizen(int npcId, boolean female, int hair, int cloth, int clothShade, int clothDark)
	{
		RetroNpcData[] kits = female ? CITIZEN_FEMALE_KITS : CITIZEN_MALE_KITS;
		return dressed(kits[npcId % kits.length], hair, cloth, clothShade, clothDark);
	}

	/** A Lletya outfit chosen by hand, in the given hair and clothing colors. */
	static RetroNpcData dressed(RetroNpcData kit, int hair, int cloth, int clothShade, int clothDark)
	{
		return kit.withRecolors(CITIZEN_RECOLOR_FIND, new short[]{
			(short) hair, (short) hair, (short) cloth, (short) cloth, (short) clothShade, (short) clothDark,
			(short) clothDark});
	}

	/**
	 * Registers a citizen under its own id and any others that are the same character, which share
	 * the outfit the first id picks rather than each picking their own.
	 */
	private static void registerCitizen(int npcId, boolean female, int hair, PrifClothing clothing,
		int... sameNpcIds)
	{
		registerCitizen(npcId, female, hair, clothing.cloth, clothing.clothShade, clothing.clothDark, sameNpcIds);
	}

	/** A citizen whose live clothing mixes shades from more than one set. */
	private static void registerCitizen(int npcId, boolean female, int hair, int cloth, int clothShade,
		int clothDark, int... sameNpcIds)
	{
		RetroNpcData data = citizen(npcId, female, hair, cloth, clothShade, clothDark);
		registerMapping(data, npcId);
		registerMapping(data, sameNpcIds);
	}

	private static void registerDressed(RetroNpcData kit, int hair, PrifClothing clothing, int... npcIds)
	{
		registerMapping(dressed(kit, hair, clothing.cloth, clothing.clothShade, clothing.clothDark), npcIds);
	}

	/**
	 * Prifddinas's halberd guards, who are the Mourning's End warriors again: the pike warrior's
	 * kit from definition 2359, keeping its pike colors.
	 */
	private static final int[] PRIF_GUARD_PARTS = {4020, 4025, 4016, 4033, 4023};

	private static final int[] PRIF_GUARD_FEMALE_PARTS = {4030, 4025, 4016, 4033, 4023};

	private static final int[] PRIF_GUARD_FEMALE_CHATHEAD = {4013};

	private static final short[] PRIF_GUARD_RECOLOR_FIND = {
		KIT_HAIR, KIT_HAIR_OLD_HEAD, KIT_TUNIC, KIT_TRIM, KIT_WARRIOR_BAND, KIT_PIKE_SHAFT, KIT_PIKE_BAND};

	/**
	 * Prif Crystal armor & undersuit/boot colors
	 */
	private static final short PRIF_CRYSTAL = 32200;

	private static final short PRIF_UNDERSUIT = -30054;

	private static final short PRIF_BOOTS = 3604;

	static RetroNpcData prifGuard(boolean female, int hair)
	{
		// The women's head 4030 is the one the Lletya women wear, and every one of them talks with
		// head 4013
		return NOV_ELF_WARRIOR.withModelIds(female ? PRIF_GUARD_FEMALE_PARTS : PRIF_GUARD_PARTS)
		    .withChathead(female ? PRIF_GUARD_FEMALE_CHATHEAD : NOV_ELF_WARRIOR.getChatheadModelIds())
			.withRecolors(PRIF_GUARD_RECOLOR_FIND, new short[]{(short) hair, (short) hair, PRIF_CRYSTAL,
				PRIF_BOOTS, PRIF_UNDERSUIT, PIKE_WOOD, PIKE_WOOD});
	}

	private static void registerPrifGuard(int npcId, boolean female, int hair)
	{
		registerMapping(prifGuard(female, hair), npcId);
	}

	/**
	 * Elena is a human, but her story runs through the elves' - Plague City to Lletya to
	 * Prifddinas - so she rides the Elves toggle. Plain Feb-2005 human kit on the guards' rig and
	 * clips, so no key base. Several of her colors are past 32767 and are stored as the signed shorts
	 * the palette uses.
	 */
	private static RetroNpcData.Builder elena(int[] parts, short[] find, short[] replace)
	{
		return RetroNpcData.builder()
			.category(RetroNpcCategory.ELVES)
			.retroModelIds(parts)
			.idleAnimationId(AnimationID.HUMAN_READY)
			.walkAnimationId(AnimationID.HUMAN_WALK_F)
			.deathAnimationId(AnimationID.HUMAN_DEATH)
			.recolors(find, replace);
	}

	/**
	 * Feb-2005 definition 335, "She looks concerned.", in the Plague City block of definitions -
	 * the prisoner.
	 */
	public static final RetroNpcData ELENA_PRISONER = elena(new int[]{390, 456, 332, 353, 440, 445},
		new short[]{8741, 25238, 6798, (short) 43072, 41},
		new short[]{(short) 32962, 21838, 4502, 4550, (short) 59350}).chathead(113).build();

	/**
	 * Feb-2005 definition 715, "She doesn't look too happy.", in the Biohazard block - Elena once
	 * she is free, which is every later appearance.
	 */
	public static final RetroNpcData ELENA_DEFAULT = elena(new int[]{390, 474, 347, 353, 438, 358},
		new short[]{8741, 25238, 6798, (short) 43072},
		new short[]{(short) 32962, 21838, 4502, 4550}).chathead(113).build();

	/**
	 * Arthur's court: plain Feb-2005 human kit on the guards' rig and clips, no key base. Each
	 * archetype is its own 2005 definition.
	 */
	private static RetroNpcData.Builder roundTable(int[] parts, int idle, short[] find, short[] replace)
	{
		return RetroNpcData.builder()
			.category(RetroNpcCategory.ROUND_TABLE)
			.retroModelIds(parts)
			.idleAnimationId(idle)
			.walkAnimationId(AnimationID.HUMAN_WALK_F)
			.deathAnimationId(AnimationID.HUMAN_DEATH)
			.recolors(find, replace);
	}

	private static final short[] KNIGHT_RECOLOR_FIND = {10128, 6798, 61, 22430, 4626, 57};

	/** A Round Table knight: the shared plate body, whose pairs differ only in what 6798 becomes. */
	private static RetroNpcData.Builder knight(int idle, int color, int[] parts)
	{
		return roundTable(parts, idle, KNIGHT_RECOLOR_FIND, new short[]{70, (short) color, 107, 960, 70, 107});
	}

	/** Feb-2005 definition 251. */
	public static final RetroNpcData KING_ARTHUR = roundTable(
		new int[]{215, 306, 164, 179, 268, 185, 501, 526, 252, 318, 201}, AnimationID.HUMAN_READY,
		new short[]{22430, 57, 61, 5056, 4626, 10128},
		new short[]{-21568, 107, 107, 107, 70, 70}).chathead(53, 84, 43).build();

	/** Feb-2005 definitions 239-246, 211 and 212, in that order. */
	public static final RetroNpcData SIR_LANCELOT = knight(AnimationID.HUMAN_READY, 5807,
		new int[]{206, 306, 164, 179, 268, 185, 518, 486, 246, 318}).chathead(46).build();
	public static final RetroNpcData SIR_GAWAIN = knight(AnimationID.HUMAN_STAFFREADY, 5807,
		new int[]{232, 306, 164, 179, 268, 185, 555, 248, 318}).chathead(65, 80).build();
	public static final RetroNpcData SIR_KAY = knight(AnimationID.HUMAN_STAFFREADY, 8,
		new int[]{225, 306, 164, 179, 268, 185, 502, 246, 318, 521}).chathead(60).build();
	public static final RetroNpcData SIR_BEDIVERE = knight(AnimationID.HUMAN_READY, 4626,
		new int[]{210, 306, 164, 179, 268, 185, 540, 249, 318}).chathead(49, 81).build();
	public static final RetroNpcData SIR_TRISTRAM = knight(AnimationID.HUMAN_READY, 5807,
		new int[]{218, 306, 164, 179, 268, 185, 490, 486, 318}).chathead(56).build();
	public static final RetroNpcData SIR_PELLEAS = knight(AnimationID.HUMAN_READY, 11222,
		new int[]{232, 306, 164, 179, 268, 185, 542, 517, 251, 318}).chathead(65, 83).build();
	public static final RetroNpcData SIR_LUCAN = knight(AnimationID.HUMAN_READY, 0,
		new int[]{233, 306, 164, 179, 268, 185, 518, 521, 248, 318}).chathead(66, 80).build();
	public static final RetroNpcData SIR_PALOMEDES = knight(AnimationID.HUMAN_READY, 7070,
		new int[]{219, 306, 164, 179, 268, 185, 490, 541, 248, 318}).chathead(57, 80).build();
	public static final RetroNpcData SIR_PERCIVAL = knight(AnimationID.HUMAN_READY, 8,
		new int[]{232, 306, 164, 179, 268, 185, 246, 318}).chathead(65).build();
	public static final RetroNpcData KING_PERCIVAL = knight(AnimationID.HUMAN_READY, 8,
		new int[]{232, 306, 164, 179, 268, 185, 246, 318, 192, 323}).chathead(65, 35).build();

	// Mordred stands in the Varrock guard's animation set live, so he fights in it too
	public static final Set<Integer> MORDRED_MODERN_ATTACKS = Set.of(AnimationID.FAI_VARROCK_GUARD_ATTACK);
	public static final Set<Integer> MORDRED_MODERN_DEFENDS = Set.of(AnimationID.FAI_VARROCK_GUARD_DEFEND);
	public static final Set<Integer> MORDRED_MODERN_DEATHS = Set.of(AnimationID.FAI_VARROCK_GUARD_DEATH);

	/** Feb-2005 definition 247. Sword 513 and shield 541. */
	public static final RetroNpcData SIR_MORDRED = roundTable(
		new int[]{225, 306, 164, 179, 268, 185, 513, 246, 541, 240}, AnimationID.HUMAN_READY,
		new short[]{61, 41, 57, 4626, 11218, -18368},
		new short[]{0, 8, 0, 0, -10348, 20})
		.attackAnimationId(AnimationID.HUMAN_SWORD_SLASH)
		.defendAnimationId(AnimationID.HUMAN_SHIELD_DEFENCE)
		.modernAttackAnims(MORDRED_MODERN_ATTACKS)
		.modernDefendAnims(MORDRED_MODERN_DEFENDS)
		.modernDeathAnims(MORDRED_MODERN_DEATHS)
		.chathead(60).build();

	// Live, the Keep Le Faye guard uses the varrock guard's death animation
	public static final Set<Integer> RENEGADE_KNIGHT_MODERN_ATTACKS = Set.of(AnimationID.FAI_VARROCK_GUARD_ATTACK);
	public static final Set<Integer> RENEGADE_KNIGHT_MODERN_DEFENDS = Set.of(AnimationID.KR_KEEP_LE_FAYE_GUARD_DEFEND);
	public static final Set<Integer> RENEGADE_KNIGHT_MODERN_DEATHS = Set.of(AnimationID.FAI_VARROCK_GUARD_DEATH);

	/** Feb-2005 definition 237. Sword 518, no shield. */
	public static final RetroNpcData RENEGADE_KNIGHT = roundTable(
		new int[]{232, 306, 164, 179, 268, 185, 518, 246}, AnimationID.HUMAN_READY,
		new short[]{6798, 10128, 41, 61, 57},
		new short[]{926, 10508, 10508, 24, 24})
		.attackAnimationId(AnimationID.HUMAN_SWORD_SLASH)
		.defendAnimationId(AnimationID.HUMAN_SWORD_BLOCK)
		.modernAttackAnims(RENEGADE_KNIGHT_MODERN_ATTACKS)
		.modernDefendAnims(RENEGADE_KNIGHT_MODERN_DEFENDS)
		.modernDeathAnims(RENEGADE_KNIGHT_MODERN_DEATHS)
		.chathead(65).build();

	/** Feb-2005 definition 218, "Galahad". */
	public static final RetroNpcData BROTHER_GALAHAD = roundTable(
		new int[]{223, 295, 162, 176, 265, 185, 284, 249}, AnimationID.HUMAN_READY,
		new short[]{8090, 25238, 6798, 8741, 8090},
		new short[]{7070, 7070, 6057, 7070, 7070}).chathead(59, 81).build();

	/** Feb-2005 definition 249; 213 is identical. Hat 202 over his hair, panel 324 over his robe. */
	public static final RetroNpcData MERLIN = roundTable(
		new int[]{214, 292, 170, 176, 265, 183, 250, 553, 567, 202, 324}, AnimationID.HUMAN_STAFFREADY,
		new short[]{6798, 8090, 25238, 4626, -22464, 8741},
		new short[]{103, -26722, -26722, -26722, 4550, -26722}).chathead(52, 82, 44)
		.paintedOver(214, 202).paintedOver(292, 324).build();

	/** Feb-2005 definition 248. */
	public static final RetroNpcData MORGAN_LE_FAYE = roundTable(
		new int[]{390, 472, 348, 353, 421, 358, 534, 414}, AnimationID.HUMAN_STAFFREADY,
		new short[]{6798, 7056, 8741, 25238, 4626},
		new short[]{0, 20, 20, 20, 0}).chathead(113).build();

	/** Feb-2005 definition 250. */
	public static final RetroNpcData LADY_OF_THE_LAKE = roundTable(
		new int[]{390, 456, 332, 353, 421, 358, 417}, AnimationID.HUMAN_READY,
		new short[]{6798, 7056, 8741, 25238, 4626},
		new short[]{103, 127, 127, 127, 127}).chathead(113).build();

	/** Feb-2005 definition 606, Squire Asrol. */
	public static final RetroNpcData SQUIRE = roundTable(
		new int[]{217, 253, 297, 254, 163, 181, 179, 191, 534}, AnimationID.HUMAN_STAFFREADY,
		new short[]{8741, 9756, 9137, 10297, 4626, 10128},
		new short[]{86, 99, 99, 86, 86, 86}).chathead(55, 85, 34).build();

	/** Varrock's quest NPCs: plain Feb-2005 human kit, each its own 2005 definition. */
	private static RetroNpcData.Builder varrock(int[] parts, int idle, short[] find, short[] replace)
	{
		return RetroNpcData.builder()
			.category(RetroNpcCategory.VARROCK)
			.retroModelIds(parts)
			.idleAnimationId(idle)
			.walkAnimationId(AnimationID.HUMAN_WALK_F)
			.deathAnimationId(AnimationID.HUMAN_DEATH)
			.recolors(find, replace);
	}

	/** Feb-2005 definition 882, "Gypsy". */
	public static final RetroNpcData GYPSY_ARIS = varrock(
		new int[]{378, 471, 348, 353, 431, 358}, AnimationID.HUMAN_READY,
		new short[]{25238, 8741, 6798, 8741},
		new short[]{19383, -30281, 45, -30281}).chathead(103).build();

	/** Feb-2005 definition 639. */
	public static final RetroNpcData ROMEO = varrock(
		new int[]{217, 246, 292, 170, 176, 254, 181, 201}, AnimationID.HUMAN_READY,
		new short[]{25238, 8741, 6798},
		new short[]{-28747, -21948, 6854}).chathead(53, 43).build();

	/** Feb-2005 definition 883. It has no stance, so he stands in 808 as he does live. */
	public static final RetroNpcData SIR_PRYSIN = varrock(
		new int[]{218, 306, 156, 176, 254, 185}, AnimationID.HUMAN_READY,
		new short[]{8741, 6798},
		new short[]{5652, 926}).chathead(56).build();

	// Surok's disguise fights in its own set
	public static final Set<Integer> KING_ROALD_MODERN_ATTACKS =
		Set.of(AnimationID.SUROK_KING_ROALD_ATTACK, AnimationID.SUROK_KING_ROALD_ATTACK_WALKMERGE);
	public static final Set<Integer> KING_ROALD_MODERN_DEFENDS = Set.of(AnimationID.SUROK_KING_ROALD_IMPACT);
	public static final Set<Integer> KING_ROALD_MODERN_DEATHS =
		Set.of(AnimationID.SUROK_KING_ROALD_COLLAPSE, AnimationID.SUROK_KING_ROALD_NEW_COLLAPSE);

	/** Feb-2005 definition 648. */
	public static final RetroNpcData KING_ROALD = varrock(
		new int[]{215, 246, 292, 170, 176, 254, 181, 192, 323, 326}, AnimationID.HUMAN_READY,
		new short[]{25238, 8741, 12224},
		new short[]{107, 561, 6990})
		.attackAnimationId(AnimationID.HUMAN_UNARMEDPUNCH)
		.defendAnimationId(AnimationID.HUMAN_UNARMEDBLOCK)
		.modernAttackAnims(KING_ROALD_MODERN_ATTACKS)
		.modernDefendAnims(KING_ROALD_MODERN_DEFENDS)
		.modernDeathAnims(KING_ROALD_MODERN_DEATHS)
		.chathead(53, 35).build();

	// Empty until a fight logs the muggers' live combat ids
	public static final Set<Integer> MUGGER_MODERN_ATTACKS = Set.of();
	public static final Set<Integer> MUGGER_MODERN_DEFENDS = Set.of();
	public static final Set<Integer> MUGGER_MODERN_DEATHS = Set.of();

	/** Mask 243 over head 230. */
	private static RetroNpcData.Builder mugger(int idle, short[] replace, int[] parts)
	{
		return varrock(parts, idle, new short[]{25238, 8741, 6798, -22464}, replace)
			.attackAnimationId(AnimationID.HUMAN_UNARMEDPUNCH)
			.defendAnimationId(AnimationID.HUMAN_UNARMEDBLOCK)
			.modernAttackAnims(MUGGER_MODERN_ATTACKS)
			.modernDefendAnims(MUGGER_MODERN_DEFENDS)
			.modernDeathAnims(MUGGER_MODERN_DEATHS)
			.paintedOver(230, 243);
	}

	/** Feb-2005 definition 175. */
	public static final RetroNpcData MUGGER = mugger(AnimationID.HUMAN_READY,
		new short[]{10508, 1569, 5921, 1569},
		new int[]{230, 246, 310, 167, 176, 275, 185, 243}).build();

	/** Nov-2005 definition 2697, in the angry prisoner stance only that build has. */
	public static final RetroNpcData JAIL_MUGGER = mugger(AnimationID.PRISONER_READY_ANGRY,
		new short[]{6674, 1569, 5921, 4550},
		new int[]{230, 243, 246, 310, 167, 176, 275, 185})
		.assetKeyBase(RetroAssetBundle.NOV_HUMAN_KEY_BASE).build();

	/** Feb-2005 definition 641, the tramp who talks. */
	public static final RetroNpcData TRAMP = varrock(
		new int[]{214, 249, 310, 151, 176, 275, 181}, AnimationID.HUMAN_READY,
		new short[]{25238, 6798},
		new short[]{5652, 4913}).chathead(52, 81).build();

	// What Lies Below: his cast on Surok
	public static final Set<Integer> ZAFF_MODERN_ATTACKS = Set.of(AnimationID.SUROK_ZAFF_SPELL_CASTING);

	/** Feb-2005 definition 546. */
	public static final RetroNpcData ZAFF = varrock(
		new int[]{215, 181, 251, 292, 170, 176, 265, 553}, AnimationID.HUMAN_STAFFREADY,
		new short[]{25238, 8741, 6798, 4550},
		new short[]{-26684, -26684, 10508, 6806})
		.attackAnimationId(AnimationID.HUMAN_CASTSTRIKE)
		.modernAttackAnims(ZAFF_MODERN_ATTACKS)
		.chathead(53, 83).build();

	// Seeded from gameval names around the live stances
	public static final Set<Integer> BARBARIAN_MODERN_ATTACKS = Set.of(
		AnimationID.BARROW_DHAROK_SLASH, AnimationID.BARROW_DHAROK_CRUSH,
		AnimationID.HUMAN_DHSWORD_STAB, AnimationID.HUMAN_DHSWORD_CHOP, AnimationID.HUMAN_DHSWORD_SLASH,
		AnimationID.HUMAN_DHSWORD_LUNGE, AnimationID.HUMAN_2H_AXE_ATTACK,
		AnimationID.HUMAN_BLUNT_SPIKE, AnimationID.HUMAN_BLUNT_POUND, AnimationID.HUMAN_BLUNT_PUMMEL);
	public static final Set<Integer> BARBARIAN_MODERN_DEFENDS = Set.of(
		AnimationID.BARBARIAN_UNARMEDBLOCK, AnimationID.BARBARIAN_SWORD_BLOCK, AnimationID.BARBARIAN_BLUNT_BLOCK,
		AnimationID.HUMAN_DHSWORD_BLOCK, AnimationID.HUMAN_2H_AXE_DEFEND, AnimationID.HUMAN_BLUNT_BLOCK);
	public static final Set<Integer> BARBARIAN_WOMAN_MODERN_ATTACKS = Set.of(
		AnimationID.HUMAN_SCYTHE_SLASH, AnimationID.HUMAN_SCYTHE_LUNGE, AnimationID.HUMAN_SCYTHE_SPIN,
		AnimationID.HUMAN_SCYTHE_SWEEP, AnimationID.BARROWS_WAR_SPEAR_STAB, AnimationID.BARROWS_WAR_SPEAR_SLASH,
		AnimationID.BARROWS_WAR_SPEAR_CRUSH);
	public static final Set<Integer> BARBARIAN_WOMAN_MODERN_DEFENDS = Set.of(
		AnimationID.BARBARIAN_UNARMEDBLOCK, AnimationID.BARBARIAN_SWORD_BLOCK, AnimationID.BARBARIAN_BLUNT_BLOCK,
		AnimationID.HUMAN_SCYTHE_BLOCK);

	/** Barbarian Village: plain Feb-2005 human kit, each its own 2005 definition. */
	private static RetroNpcData.Builder barbarian(int[] parts, int idle, short[] find, short[] replace)
	{
		return RetroNpcData.builder()
			.category(RetroNpcCategory.BARBARIANS)
			.retroModelIds(parts)
			.idleAnimationId(idle)
			.walkAnimationId(AnimationID.HUMAN_WALK_F)
			.deathAnimationId(AnimationID.HUMAN_DEATH)
			.recolors(find, replace);
	}

	/** Battleaxe 550. */
	private static RetroNpcData.Builder axeBarbarian(int[] parts, short[] replace)
	{
		return barbarian(parts, AnimationID.HUMAN_READY, new short[]{25238, 926, 6798, 8741}, replace)
			.attackAnimationId(AnimationID.HUMAN_AXE_HACK)
			.defendAnimationId(AnimationID.HUMAN_AXE_BLOCK)
			.modernAttackAnims(BARBARIAN_MODERN_ATTACKS)
			.modernDefendAnims(BARBARIAN_MODERN_DEFENDS);
	}

	/** Feb-2005 definition 12, the one male barbarian. */
	public static final RetroNpcData BARBARIAN = axeBarbarian(
		new int[]{219, 252, 311, 173, 176, 274, 242, 185, 550},
		new short[]{5652, 61, 6854, 4769}).chathead(57, 84, 75).build();

	/** Feb-2005 definition 17. Spear 540. */
	public static final RetroNpcData BARBARIAN_WOMAN = barbarian(
		new int[]{390, 469, 332, 353, 443, 361, 376, 540, 414}, AnimationID.HUMAN_STAFFREADY,
		new short[]{926, 8741, 6798},
		new short[]{8078, 8078, 6854})
		.attackAnimationId(AnimationID.HUMAN_SPEAR_LUNGE)
		.defendAnimationId(AnimationID.HUMAN_SPEAR_BLOCK)
		.modernAttackAnims(BARBARIAN_WOMAN_MODERN_ATTACKS)
		.modernDefendAnims(BARBARIAN_WOMAN_MODERN_DEFENDS)
		.chathead(113, 101).build();

	/** Feb-2005 definition 199. Battleaxe 550 and shield 523. */
	public static final RetroNpcData GUNTHOR = axeBarbarian(
		new int[]{219, 251, 299, 173, 176, 274, 242, 185, 550, 523},
		new short[]{5652, 61, 6854, 4913})
		.defendAnimationId(AnimationID.HUMAN_SHIELD_DEFENCE)
		.chathead(57, 83, 75).build();

	/** Feb-2005 definition 538. */
	public static final RetroNpcData PEKSA = barbarian(
		new int[]{219, 252, 299, 173, 176, 274, 244, 185}, AnimationID.HUMAN_READY,
		new short[]{25238, 61, 6798, 8741, -22464},
		new short[]{10508, 8741, 6854, 10508, 4550}).chathead(57, 84).build();

	// No 2005 definition: Peksa's kit on bare torso 315, hair in live Atlas's white
	public static final RetroNpcData ATLAS = barbarian(
		new int[]{219, 252, 315, 173, 176, 274, 244, 185}, AnimationID.HUMAN_READY,
		new short[]{25238, 61, 6798, 8741, -22464},
		new short[]{10508, 8741, 7289, 10508, 4550}).chathead(57, 84).build();

	// Live casts on the walk-merge copies; block 425 and death 836 are the 2005 ids already
	public static final Set<Integer> DARK_WIZARD_MODERN_ATTACKS = Set.of(AnimationID.HUMAN_CASTSTRIKE_WALKMERGE);

	/** Plain Feb-2005 human kit under hood 208. */
	private static RetroNpcData darkWizard(int... parts)
	{
		return RetroNpcData.builder()
			.category(RetroNpcCategory.DARK_WIZARDS)
			.retroModelIds(parts)
			.idleAnimationId(AnimationID.HUMAN_READY)
			.walkAnimationId(AnimationID.HUMAN_WALK_F)
			.attackAnimationId(AnimationID.HUMAN_CASTSTRIKE)
			.attackAnimationOverride(AnimationID.HUMAN_CASTCONFUSE, AnimationID.HUMAN_CASTCONFUSE_WALKMERGE)
			.attackAnimationOverride(AnimationID.HUMAN_CASTWEAKEN, AnimationID.HUMAN_CASTWEAKEN_WALKMERGE)
			.attackAnimationOverride(AnimationID.HUMAN_CASTCURSE, AnimationID.HUMAN_CASTCURSE_WALKMERGE)
			.defendAnimationId(AnimationID.HUMAN_UNARMED_DEF)
			.deathAnimationId(AnimationID.HUMAN_DEATH)
			.modernAttackAnims(DARK_WIZARD_MODERN_ATTACKS)
			.recolors(new short[]{25238, 8741, 6798}, new short[]{10508, 10508, 10508})
			.build();
	}

	/** Feb-2005 definition 172, level 20. Invrigar 173 and Melzar 753 wear the same kit. */
	public static final RetroNpcData DARK_WIZARD_BEARDED = darkWizard(208, 181, 251, 292, 170, 176, 265);

	/** Feb-2005 definition 174, level 7. */
	public static final RetroNpcData DARK_WIZARD_YOUNG = darkWizard(208, 181, 246, 292, 170, 176, 265);

	// Live shorn sheep stand on the goat set
	public static final Set<Integer> SHEEP_MODERN_ATTACKS = Set.of(
		AnimationID.SHEEP_UPDATE_ATTACK, AnimationID.GOAT_UPDATE_ATTACK);
	public static final Set<Integer> SHEEP_MODERN_DEFENDS = Set.of(
		AnimationID.SHEEP_UPDATE_DEFEND, AnimationID.GOAT_UPDATE_DEFEND, AnimationID.SHEEP_UPDATE_SHAGGY_DEFEND);
	public static final Set<Integer> SHEEP_MODERN_DEATHS = Set.of(
		AnimationID.SHEEP_UPDATE_DEATH, AnimationID.GOAT_UPDATE_DEATH);

	// Feb-2005 kits: 3786 head, 3787 legs, 3783 shorn body or 3784 fleece
	private static final int[] SHEEP_SHORN_KIT = {3783, 3786, 3787};
	private static final int[] SHEEP_WOOLLY_KIT = {3786, 3784, 3787};
	private static final short SHEEP_SKIN = 10297;
	private static final short SHEEP_FLEECE = 10351;
	private static final short SHEEP_SHORN_BODY = 7283;

	private static RetroNpcData.Builder sheep(int[] kit)
	{
		return RetroNpcData.builder()
			.category(RetroNpcCategory.SHEEP)
			.retroModelIds(kit)
			.idleAnimationId(AnimationID.SHEEP_READY)
			.walkAnimationId(AnimationID.SHEEP_WALK)
			.attackAnimationId(AnimationID.SHEEP_ATTACK)
			.defendAnimationId(AnimationID.SHEEP_BLOCK)
			.deathAnimationId(AnimationID.SHEEP_DEATH)
			.modernAttackAnims(SHEEP_MODERN_ATTACKS)
			.modernDefendAnims(SHEEP_MODERN_DEFENDS)
			.modernDeathAnims(SHEEP_MODERN_DEATHS);
	}

	/** Feb-2005 definitions 42 and 43, the light face. */
	public static final RetroNpcData SHEEP_SHORN = sheep(SHEEP_SHORN_KIT).build();
	public static final RetroNpcData SHEEP_WOOLLY = sheep(SHEEP_WOOLLY_KIT).build();

	/** Nov-2005 definitions 1762 and 1763, the black face. */
	public static final RetroNpcData SHEEP_SHORN_BLACK = sheep(SHEEP_SHORN_KIT).recolor(SHEEP_SKIN, 20).build();
	public static final RetroNpcData SHEEP_WOOLLY_BLACK = sheep(SHEEP_WOOLLY_KIT).recolor(SHEEP_SKIN, 20).build();

	/** Nov-2005 definitions 1764 and 1765, the dark grey face. */
	public static final RetroNpcData SHEEP_SHORN_GREY = sheep(SHEEP_SHORN_KIT).recolor(SHEEP_SKIN, 10275).build();
	public static final RetroNpcData SHEEP_WOOLLY_GREY = sheep(SHEEP_WOOLLY_KIT).recolor(SHEEP_SKIN, 10275).build();

	/** Feb-2005 definition 1529. */
	public static final RetroNpcData SHEEP_CASTLE_WARS = sheep(SHEEP_WOOLLY_KIT)
		.recolor(SHEEP_SKIN, 20).scaleXZ(108).scaleY(108).build();

	/** Feb-2005 definitions 1271 and 1272. */
	public static final RetroNpcData GOLDEN_SHEEP_SHORN = sheep(SHEEP_SHORN_KIT)
		.recolors(new short[]{SHEEP_SHORN_BODY, SHEEP_SKIN}, new short[]{8666, 10698}).build();
	public static final RetroNpcData GOLDEN_SHEEP_WOOLLY = sheep(SHEEP_WOOLLY_KIT)
		.recolors(new short[]{SHEEP_FLEECE, SHEEP_SKIN}, new short[]{8666, 10698}).build();

	/** Sheep Herder: tinted skin under a sickly fleece. */
	private static RetroNpcData plagueSheep(int skin)
	{
		return sheep(SHEEP_WOOLLY_KIT)
			.recolors(new short[]{SHEEP_SKIN, SHEEP_FLEECE}, new short[]{(short) skin, 11489}).build();
	}

	/** Feb-2005 definitions 292-295. */
	public static final RetroNpcData PLAGUE_SHEEP_RED = plagueSheep(194);
	public static final RetroNpcData PLAGUE_SHEEP_GREEN = plagueSheep(21704);
	public static final RetroNpcData PLAGUE_SHEEP_BLUE = plagueSheep(43069);
	public static final RetroNpcData PLAGUE_SHEEP_YELLOW = plagueSheep(11179);

	/** Mourning's End Part I, Nov-2005 definitions 2377-2380: the fleece is dyed as well. */
	public static final RetroNpcData DYED_SHEEP_RED = sheep(SHEEP_WOOLLY_KIT)
		.recolors(new short[]{SHEEP_SKIN, SHEEP_FLEECE}, new short[]{194, 2512}).build();
	public static final RetroNpcData DYED_SHEEP_GREEN = sheep(SHEEP_WOOLLY_KIT)
		.recolors(new short[]{SHEEP_FLEECE, SHEEP_SKIN}, new short[]{19656, 21704}).build();
	public static final RetroNpcData DYED_SHEEP_BLUE = sheep(SHEEP_WOOLLY_KIT)
		.recolors(new short[]{SHEEP_FLEECE, SHEEP_SKIN}, new short[]{29881, (short) 43069}).build();
	public static final RetroNpcData DYED_SHEEP_YELLOW = sheep(SHEEP_WOOLLY_KIT)
		.recolors(new short[]{SHEEP_FLEECE, SHEEP_SKIN}, new short[]{10809, 11179}).build();

	// Sep-2006 ram 14322 and its fleece 3784 survive in live, with the head-butt clips
	private static RetroNpcData.Builder ram(int... kit)
	{
		return RetroNpcData.builder()
			.category(RetroNpcCategory.RAMS)
			.retroModelIds(kit)
			.idleAnimationId(AnimationID.SHEEP_READY)
			.walkAnimationId(AnimationID.SHEEP_WALK)
			.attackAnimationId(AnimationID.RAM_HEAD_ATTACK)
			.defendAnimationId(AnimationID.RAM_HEAD_DEFEND)
			.deathAnimationId(AnimationID.SHEEP_DEATH)
			.modernAttackAnims(SHEEP_MODERN_ATTACKS)
			.modernDefendAnims(SHEEP_MODERN_DEFENDS)
			.modernDeathAnims(SHEEP_MODERN_DEATHS);
	}

	// Sep-2006 def 3672
	public static final RetroNpcData RAM_SHEARED = ram(14322).build();

	// Sep-2006 def 3673
	public static final RetroNpcData RAM_WOOLLY = ram(14322, 3784).build();

	// The hunted Wyrmscraig goat dies on clips of its own
	public static final Set<Integer> GOAT_MODERN_DEATHS = Set.of(AnimationID.GOAT_UPDATE_DEATH,
		AnimationID.GOAT_HUNTING_JUMP_DEATH, AnimationID.GOAT_HUNTING_TELEGRAB_DEATH);

	private static final short GOAT_HORN = 7240;

	// Body 3783 and legs 3787 are the shorn sheep's, under horned head 3785. Nov-2005 kit and clips,
	// which live still holds
	private static RetroNpcData.Builder goat(int skin, int coat)
	{
		return RetroNpcData.builder()
			.category(RetroNpcCategory.GOATS)
			.retroModelIds(new int[]{3783, 3785, 3787})
			.idleAnimationId(AnimationID.SHEEP_READY)
			.walkAnimationId(AnimationID.SHEEP_WALK)
			.attackAnimationId(AnimationID.SHEEP_ATTACK)
			.defendAnimationId(AnimationID.SHEEP_BLOCK)
			.deathAnimationId(AnimationID.SHEEP_DEATH)
			.miscAnimationId(AnimationID.SHEEP_READY)
			.modernAttackAnims(AnimationID.GOAT_UPDATE_ATTACK)
			.modernDefendAnims(AnimationID.GOAT_UPDATE_DEFEND)
			.modernDeathAnims(GOAT_MODERN_DEATHS)
			.modernMiscAnims(AnimationID.GOAT_HUNTING_TELEGRAB_END)
			.recolors(new short[]{SHEEP_SKIN, SHEEP_SHORN_BODY}, new short[]{(short) skin, (short) coat});
	}

	private static RetroNpcData.Builder goat(int skin, int coat, int scale)
	{
		return goat(skin, coat).scaleXZ(scale).scaleY(scale);
	}

	/** Definition 1094. */
	public static final RetroNpcData MOUNTAIN_GOAT = goat(10322, 10312).build();

	/** Definitions 1140 and 1141, Trollheim's. No 2005 goat wears these colours at 128. */
	public static final RetroNpcData TROLL_GOAT_LARGE = goat(7498, 8530, 138).build();
	public static final RetroNpcData TROLL_GOAT = goat(7498, 8530).build();
	public static final RetroNpcData TROLL_GOAT_SMALL = goat(7498, 8530, 118).build();

	/** Nov-2005 definitions 1819 and 1820, the Mountain Camp's. Live adds a pair at 110. */
	public static final RetroNpcData CAMP_GOAT_UNDERFED = goat(8406, 7504, 100).build();
	public static final RetroNpcData CAMP_GOAT = goat(8406, 7504).build();
	public static final RetroNpcData CAMP_GOAT_YOUNG = goat(8406, 7504, 110).build();

	// No 2005 definition: the kit in the live goat's coat 3982, markings 5018 and horn 8481
	public static final RetroNpcData WYRMSCRAIG_GOAT = goat(5018, 3982)
		.recolors(new short[]{SHEEP_SKIN, SHEEP_SHORN_BODY, GOAT_HORN}, new short[]{5018, 3982, 8481}).build();

	/** Dec-2006 definition 3579. Live replaced both meshes at the same ids; its clips survive. */
	public static final RetroNpcData THE_THING = RetroNpcData.builder()
		.category(RetroNpcCategory.SHEEP)
		.retroModelIds(new int[]{14084, 14085})
		.idleAnimationId(AnimationID.THE_THING_READY)
		.walkAnimationId(AnimationID.THE_THING_WALK)
		.build();

	public static final Set<Integer> UNICORN_MODERN_ATTACKS = Set.of(AnimationID.UNICORN_REWORK_ATTACK);
	public static final Set<Integer> UNICORN_MODERN_DEFENDS = Set.of(AnimationID.UNICORN_REWORK_DEFEND);
	public static final Set<Integer> UNICORN_MODERN_DEATHS = Set.of(AnimationID.UNICORN_REWORK_DEATH);

	// Remodelled in place by Dec-2006: the bundle holds the Feb-2005 mesh, the live cache the 2006 one
	private static final int UNICORN_BODY = 2933;
	private static final int ANGER_AURA = 14288;
	private static final short[] BLACK_UNICORN_FIND = {7289, 8666, 6241, 115};
	private static final short[] BLACK_UNICORN_REPLACE = {8, 652, 138, 26};

	private static RetroNpcData.Builder unicorn(RetroNpcCategory category, int... kit)
	{
		return RetroNpcData.builder()
			.category(category)
			.retroModelIds(kit)
			.idleAnimationId(AnimationID.UNICORN_READY)
			.walkAnimationId(AnimationID.UNICORN_WALK)
			.attackAnimationId(AnimationID.UNICORN_ATTACK)
			.defendAnimationId(AnimationID.UNICORN_BLOCK)
			.deathAnimationId(AnimationID.UNICORN_DEATH)
			.modernAttackAnims(UNICORN_MODERN_ATTACKS)
			.modernDefendAnims(UNICORN_MODERN_DEFENDS)
			.modernDeathAnims(UNICORN_MODERN_DEATHS);
	}

	/** Feb-2005 definitions 89 and 987. */
	public static final RetroNpcData UNICORN = unicorn(RetroNpcCategory.UNICORNS, UNICORN_BODY).build();

	/** Feb-2005 definition 1328. */
	public static final RetroNpcData UNICORN_FOAL = unicorn(RetroNpcCategory.UNICORNS, UNICORN_BODY)
		.recolors(new short[]{7289, 8666, 115}, new short[]{9445, 8906, 86})
		.scaleXZ(96).scaleY(96).build();

	/** Feb-2005 definition 133. */
	public static final RetroNpcData BLACK_UNICORN = unicorn(RetroNpcCategory.UNICORNS, UNICORN_BODY)
		.recolors(BLACK_UNICORN_FIND, BLACK_UNICORN_REPLACE).build();

	/** Feb-2005 definition 1329. */
	public static final RetroNpcData BLACK_UNICORN_FOAL = unicorn(RetroNpcCategory.UNICORNS, UNICORN_BODY)
		.recolors(BLACK_UNICORN_FIND, BLACK_UNICORN_REPLACE)
		.scaleXZ(96).scaleY(96).build();

	/** Dec-2006 definitions 3646 and 3661, on the 2006 mesh. */
	public static final RetroNpcData ANGRY_UNICORN = unicorn(RetroNpcCategory.ANGRY_UNICORNS,
		UNICORN_BODY, ANGER_AURA)
		.recolors(new short[]{7289, 6241, 115, 7244, 0}, new short[]{728, 1730, 11740, 970, 127})
		.build();

	// Misc Birds. Every 2005 mesh but the duck survives in live, with its clips frame-identical

	public static final Set<Integer> FIREBIRD_MODERN_ATTACKS = Set.of(AnimationID.FIREBIRD_UPDATE_ATTACK);
	public static final Set<Integer> FIREBIRD_MODERN_DEFENDS = Set.of(AnimationID.FIREBIRD_UPDATE_DEFEND);
	public static final Set<Integer> FIREBIRD_MODERN_DEATHS = Set.of(AnimationID.FIREBIRD_UPDATE_DEATH);

	private static RetroNpcData.Builder firebird(int mesh)
	{
		return RetroNpcData.builder()
			.category(RetroNpcCategory.MISC_BIRDS)
			.retroModelIds(new int[]{mesh})
			.idleAnimationId(AnimationID.FIREBIRD_READY)
			.walkAnimationId(AnimationID.FIREBIRD_WALK)
			.attackAnimationId(AnimationID.FIREBIRD_ATTACK)
			.defendAnimationId(AnimationID.FIREBIRD_BLOCK)
			.deathAnimationId(AnimationID.FIREBIRD_DEATH)
			.modernAttackAnims(FIREBIRD_MODERN_ATTACKS)
			.modernDefendAnims(FIREBIRD_MODERN_DEFENDS)
			.modernDeathAnims(FIREBIRD_MODERN_DEATHS);
	}

	/** Feb-2005 definition 139. */
	public static final RetroNpcData ENTRANA_FIREBIRD = firebird(2861).build();

	/** Nov-2005 definition 1911. */
	public static final RetroNpcData DESERT_PHOENIX = firebird(6205)
		.recolors(new short[]{926, 941, 953}, new short[]{4750, 6057, 7112}).build();

	// The duck and seagull reworks share one rig
	public static final Set<Integer> SEAGULL_MODERN_ATTACKS = Set.of(AnimationID.SEAGULL_ATTACK);
	public static final Set<Integer> SEAGULL_MODERN_DEFENDS = Set.of(AnimationID.SEAGULL_DEFEND);
	public static final Set<Integer> SEAGULL_MODERN_DEATHS = Set.of(
		AnimationID.SEAGULL_DEATH, AnimationID.DUCK_REWORK_DEATH);
	public static final Set<Integer> SEAGULL_MODERN_MISC = Set.of(
		AnimationID.SEAGULL_READY_AND_FLY_TEST, AnimationID.DUCK_REWORK_LAND_READY_EXTRA,
		AnimationID.DUCK_REWORK_LAND_READY_AND_EXTRA);

	// Nov-2005 Port Sarim seagull: mesh 9462 on the chicken rig. Combat on 55-57 is inferred
	private static RetroNpcData seagull(int scale)
	{
		return RetroNpcData.builder()
			.category(RetroNpcCategory.MISC_BIRDS)
			.retroModelIds(new int[]{9462})
			.idleAnimationId(AnimationID.CHICKEN_READY)
			.walkAnimationId(AnimationID.CHICKEN_WALK)
			.attackAnimationId(AnimationID.CHICKEN_ATTACK)
			.defendAnimationId(AnimationID.CHICKEN_BLOCK)
			.deathAnimationId(AnimationID.CHICKEN_DEATH)
			.miscAnimationId(AnimationID.CHICKEN_READY)
			.modernAttackAnims(SEAGULL_MODERN_ATTACKS)
			.modernDefendAnims(SEAGULL_MODERN_DEFENDS)
			.modernDeathAnims(SEAGULL_MODERN_DEATHS)
			.modernMiscAnims(SEAGULL_MODERN_MISC)
			.scaleXZ(scale)
			.scaleY(scale)
			.build();
	}

	/** Nov-2005 definitions 2693 and 2694. */
	public static final RetroNpcData SEAGULL = seagull(128);
	public static final RetroNpcData SEAGULL_BIG = seagull(170);

	public static final Set<Integer> CROW_MODERN_MISC = Set.of(
		AnimationID.HW24_CROW_IDLE, AnimationID.HW24_CROW_LAUNCH);

	private static RetroNpcData crow(int idle)
	{
		return RetroNpcData.builder()
			.category(RetroNpcCategory.MISC_BIRDS)
			.retroModelIds(new int[]{5443})
			.idleAnimationId(idle)
			.walkAnimationId(AnimationID.CROW_WALK)
			.miscAnimationId(idle)
			.modernMiscAnims(CROW_MODERN_MISC)
			.build();
	}

	/** Nov-2005 definitions 1751-1753, one per idle. */
	public static final RetroNpcData CROW = crow(AnimationID.CROW_READY);
	public static final RetroNpcData CROW_2 = crow(AnimationID.CROW_READY2);
	public static final RetroNpcData CROW_3 = crow(AnimationID.CROW_READY3);

	public static final Set<Integer> FLYING_BIRD_MODERN_ATTACKS = Set.of(
		AnimationID.BIRD_FLYING_UPDATE_ATTACK, AnimationID.BIRD_FLYING_UPDATE_ATTACK_MERGE);
	public static final Set<Integer> FLYING_BIRD_MODERN_DEFENDS = Set.of(AnimationID.BIRD_FLYING_UPDATE_DEFEND);
	public static final Set<Integer> FLYING_BIRD_MODERN_DEATHS = Set.of(
		AnimationID.BIRD_FLYING_UPDATE_DEATH, AnimationID.BIRD_FLYING_UPDATE_DEATH_LARGE_BIRD,
		AnimationID.BIRD_FLYING_UPDATE_DEATH_MEDIUM_BIRD);
	// Snare landings have no 2005 clip; the caught states are locs
	public static final Set<Integer> FLYING_BIRD_MODERN_MISC = Set.of(
		AnimationID.BIRD_FLYING_UPDATE_READY_AND_EXTRA,
		AnimationID.BIRD_FLYING_UPDATE_READY_AND_EXTRA_TOUCAN_AND_CORMARANT,
		AnimationID.BIRD_LANDONTRAP, AnimationID.BIRD_LEAVETRAP,
		AnimationID.BIRD_LANDS_ON_TRAP, AnimationID.BIRD_GETS_CAUGHT_IN_TRAP,
		AnimationID.BIRD_CAUGHT_IN_TRAP_READY, AnimationID.BIRD_LANDS_ON_TRAP_AND_FLIES_OFF);

	private static RetroNpcData.Builder flyingBird(int mesh, int idle)
	{
		return RetroNpcData.builder()
			.category(RetroNpcCategory.MISC_BIRDS)
			.retroModelIds(new int[]{mesh})
			.idleAnimationId(idle)
			.walkAnimationId(AnimationID.BIRD_WALK)
			.attackAnimationId(AnimationID.BIRD_ATTACK)
			.defendAnimationId(AnimationID.BIRD_BLOCK)
			.deathAnimationId(AnimationID.BIRD_DEATH)
			.miscAnimationId(idle)
			.modernAttackAnims(FLYING_BIRD_MODERN_ATTACKS)
			.modernDefendAnims(FLYING_BIRD_MODERN_DEFENDS)
			.modernDeathAnims(FLYING_BIRD_MODERN_DEATHS)
			.modernMiscAnims(FLYING_BIRD_MODERN_MISC);
	}

	private static final int GULL_BODY = 2850;
	private static final int JUNGLE_BIRD_BODY = 4836;

	/** Feb-2005 definition 146. */
	public static final RetroNpcData GULL = flyingBird(GULL_BODY, AnimationID.BIRD_READY).build();

	/** Feb-2005 definition 149. */
	public static final RetroNpcData GULL_DARK = flyingBird(GULL_BODY, AnimationID.BIRD_READY)
		.recolors(new short[]{7070, 11200}, new short[]{82, -30175}).build();

	/** Nov-2005 definition 2726; every 2005 size-1 gull is this brown. */
	public static final RetroNpcData GULL_BROWN = flyingBird(GULL_BODY, AnimationID.BIRD_READY)
		.recolors(new short[]{7070, 9123, 11200}, new short[]{10361, 14433, 7101}).build();

	/** Definitions 1475 and 1476, with Nov's flapping idle. */
	public static final RetroNpcData JUNGLE_BIRD_GREEN = flyingBird(JUNGLE_BIRD_BODY, AnimationID.BIRD_WALK)
		.recolors(new short[]{7070, 9123}, new short[]{18107, 6845}).scaleXZ(64).scaleY(64).build();
	public static final RetroNpcData JUNGLE_BIRD_BLUE = flyingBird(JUNGLE_BIRD_BODY, AnimationID.BIRD_WALK)
		.recolors(new short[]{7070, 9123}, new short[]{-25770, 9166}).scaleXZ(64).scaleY(64).build();

	/** Dec-2006 definitions 5073, 5075 and 5076. */
	public static final RetroNpcData CRIMSON_SWIFT = flyingBird(GULL_BODY, AnimationID.BIRD_READY)
		.recolors(new short[]{7070, 9123}, new short[]{929, 960}).build();
	public static final RetroNpcData GOLDEN_WARBLER = flyingBird(GULL_BODY, AnimationID.BIRD_READY)
		.recolors(new short[]{7070, 9123}, new short[]{5056, 127}).build();
	public static final RetroNpcData COPPER_LONGTAIL = flyingBird(GULL_BODY, AnimationID.BIRD_READY).build();

	// 2005 seqs 7-9 were reused, so the bundle keys their frames under these modern ids
	public static final Set<Integer> DUCK_MODERN_ATTACKS = Set.of(AnimationID.SEAGULL_ATTACK);
	public static final Set<Integer> DUCK_MODERN_DEFENDS = Set.of(AnimationID.SEAGULL_DEFEND);
	public static final Set<Integer> DUCK_MODERN_DEATHS = Set.of(
		AnimationID.DUCK_REWORK_DEATH, AnimationID.SEAGULL_DEATH);
	public static final Set<Integer> DUCK_MODERN_MISC = Set.of(
		AnimationID.DUCK_REWORK_READY, AnimationID.DUCK_REWORK_LAND_READY, AnimationID.DUCK_REWORK_LAND_READY_EXTRA,
		AnimationID.DUCK_REWORK_LAND_READY_AND_EXTRA, AnimationID.DUCK_REWORK_READY_EXTRA,
		AnimationID.DUCK_REWORK_SWIM, AnimationID.DUCK_REWORK_UNDERWATER_READY_AND_EXTRA,
		AnimationID.DUCKLING_REWORK_SWIM, AnimationID.DUCKLINGS_REWORK_READY,
		AnimationID.DUCKLINGS_REWORK_SWIM);

	private static final short[] DUCK_FIND = {17694, 66, 86};

	// Seq 7 was both stand and walk, as here. Seq 8 serves attack and block (inferred)
	private static RetroNpcData.Builder duck()
	{
		return RetroNpcData.builder()
			.category(RetroNpcCategory.MISC_BIRD_DUCKS)
			.retroModelIds(new int[]{2847})
			.idleAnimationId(AnimationID.DUCK_REWORK_WALK)
			.walkAnimationId(AnimationID.DUCK_REWORK_WALK)
			.attackAnimationId(AnimationID.SEAGULL_ATTACK)
			.defendAnimationId(AnimationID.SEAGULL_DEFEND)
			.deathAnimationId(AnimationID.DUCK_REWORK_DEATH)
			.miscAnimationId(AnimationID.DUCK_REWORK_WALK)
			.modernAttackAnims(DUCK_MODERN_ATTACKS)
			.modernDefendAnims(DUCK_MODERN_DEFENDS)
			.modernDeathAnims(DUCK_MODERN_DEATHS)
			.modernMiscAnims(DUCK_MODERN_MISC);
	}

	/** Feb-2005 definitions 44, 45 and 46. */
	public static final RetroNpcData DUCK = duck().build();
	public static final RetroNpcData DUCK_FEMALE = duck()
		.recolors(DUCK_FIND, new short[]{5667, 5660, 5910}).build();
	// Without the white ripple faces
	public static final RetroNpcData DUCK_ON_LAND = duck()
		.recolors(DUCK_FIND, new short[]{5667, 5660, 5910}).hideColor(127).build();
	public static final RetroNpcData DUCKLING = duck()
		.recolors(DUCK_FIND, new short[]{5838, 5838, 5910}).scaleXZ(64).scaleY(64).build();

	public static final Set<Integer> MUMMY_MODERN_ATTACKS = Set.of(
		AnimationID.MUMMY_UPDATE_CIVILLIAN_ATTACK, AnimationID.MUMMY_UPDATE_SWORD_ATTACK);
	public static final Set<Integer> MUMMY_MODERN_DEFENDS = Set.of(
		AnimationID.MUMMY_UPDATE_CIVILLIAN_DEFEND, AnimationID.MUMMY_UPDATE_DEFEND);
	public static final Set<Integer> MUMMY_MODERN_DEATHS = Set.of(AnimationID.MUMMY_UPDATE_DEATH);
	// Live reworked 1930-1933 in place, so both sets are modern. The 2006 frames are bundle-only
	public static final Set<Integer> MUMMY_MODERN_EMERGES = Set.of(
		AnimationID.DESERTTREASURE_MUMMY_EMERGE, AnimationID.DESERTTREASURE_MUMMY_EMERGE_EAST,
		AnimationID.DESERTTREASURE_MUMMY_EMERGE_SOUTH, AnimationID.DESERTTREASURE_MUMMY_EMERGE_WEST,
		AnimationID.MUMMY_UPDATE_EMERGE_NORTH, AnimationID.MUMMY_UPDATE_EMERGE_SOUTH,
		AnimationID.MUMMY_UPDATE_EMERGE_EAST, AnimationID.MUMMY_UPDATE_EMERGE_WEST);

	private static final int MUMMY_FLAMES = 6283;
	private static final short[] MUMMY_FIND = {10304, 7269, 10353, 0};
	private static final short[] MUMMY_REPLACE = {6439, 6466, 4416, 7054};
	private static final short[] MUMMY_FIND_7273 = {10304, 7269, 10353, 0, 7273};
	private static final short[] MUMMY_REPLACE_7273 = {6439, 6466, 4416, 7054, 4416};
	private static final short[] MUMMY_FIND_5231 = {10304, 7269, 10353, 0, 5231};
	private static final short[] MUMMY_REPLACE_5231 = {6439, 6466, 4416, 7054, 5598};

	/** A mummy standing and walking on one clip pair; an emerge it cannot play falls to the stance. */
	private static RetroNpcData.Builder mummy(RetroNpcCategory category, int stance, int walk, int... parts)
	{
		return RetroNpcData.builder()
			.category(category)
			.retroModelIds(parts)
			.idleAnimationId(stance)
			.walkAnimationId(walk)
			.attackAnimationId(AnimationID.DESERTTREASURE_MUMMY_ATTACK)
			.defendAnimationId(AnimationID.DESERTTREASURE_MUMMY_BLOCK)
			.deathAnimationId(AnimationID.DESERTTREASURE_MUMMY_DEATH)
			.miscAnimationId(stance)
			.modernAttackAnims(MUMMY_MODERN_ATTACKS)
			.modernDefendAnims(MUMMY_MODERN_DEFENDS)
			.modernDeathAnims(MUMMY_MODERN_DEATHS)
			.modernMiscAnims(MUMMY_MODERN_EMERGES);
	}

	private static RetroNpcData.Builder plainMummy(int body)
	{
		return mummy(RetroNpcCategory.MUMMIES, AnimationID.DESERTTREASURE_MUMMY_READY,
			AnimationID.DESERTTREASURE_MUMMY_WALK, body);
	}

	private static RetroNpcData.Builder burningMummy(int body)
	{
		return mummy(RetroNpcCategory.OTHER_MUMMIES, AnimationID.DESERTTREASURE_MUMMY_WALK_ON_FIRE,
			AnimationID.DESERTTREASURE_MUMMY_WALK_ON_FIRE, body, MUMMY_FLAMES);
	}

	/** Dec-2006 definitions 1958 and 2015. */
	public static final RetroNpcData MUMMY_1 = plainMummy(6277)
		.recolors(MUMMY_FIND, MUMMY_REPLACE).build();
	/** Dec-2006 definitions 1961 and 2016. */
	public static final RetroNpcData MUMMY_2 = plainMummy(6278)
		.recolors(MUMMY_FIND_7273, MUMMY_REPLACE_7273).build();
	/** Dec-2006 definitions 1962 and 2017. Live rebound 6279's nine loose vertices and dropped nine faces. */
	public static final RetroNpcData MUMMY_3 = plainMummy(6279)
		.recolors(MUMMY_FIND_7273, MUMMY_REPLACE_7273).build();
	/** Dec-2006 definitions 1963 and 2018. */
	public static final RetroNpcData MUMMY_4 = plainMummy(6280)
		.recolors(MUMMY_FIND_7273, MUMMY_REPLACE_7273).build();
	/** Dec-2006 definitions 1964 and 2019. */
	public static final RetroNpcData MUMMY_5 = plainMummy(6281)
		.recolors(MUMMY_FIND_5231, MUMMY_REPLACE_5231).build();

	/** Dec-2006 definition 1959. */
	public static final RetroNpcData BURNING_MUMMY_1 = burningMummy(6277)
		.recolors(MUMMY_FIND, MUMMY_REPLACE).build();
	/** Dec-2006 definition 1965. */
	public static final RetroNpcData BURNING_MUMMY_2 = burningMummy(6278)
		.recolors(MUMMY_FIND_7273, MUMMY_REPLACE_7273).build();
	/** Dec-2006 definition 1966. */
	public static final RetroNpcData BURNING_MUMMY_3 = burningMummy(6279)
		.recolors(MUMMY_FIND_7273, MUMMY_REPLACE_7273).build();
	/** Dec-2006 definition 1967. */
	public static final RetroNpcData BURNING_MUMMY_4 = burningMummy(6280)
		.recolors(MUMMY_FIND_7273, MUMMY_REPLACE_7273).build();
	/** Dec-2006 definition 1968. */
	public static final RetroNpcData BURNING_MUMMY_5 = burningMummy(6281)
		.recolors(MUMMY_FIND_5231, MUMMY_REPLACE_5231).build();

	/** Dec-2006 definition 1960. */
	public static final RetroNpcData MUMMY_ASHES = RetroNpcData.builder()
		.category(RetroNpcCategory.OTHER_MUMMIES)
		.retroModelIds(new int[]{6284})
		.idleAnimationId(AnimationID.DESERTTREASURE_MUMMY_TURN_TO_ASH)
		.walkAnimationId(AnimationID.DESERTTREASURE_MUMMY_TURN_TO_ASH)
		.miscAnimationId(AnimationID.DESERTTREASURE_MUMMY_TURN_TO_ASH)
		.modernMiscAnims(AnimationID.MUMMY_UPDATE_TURN_TO_ASH, AnimationID.MUMMY_UPDATE_ASH_BREAKUP)
		.build();

	/** Dec-2006 definitions 4476 and 4477. The head binds the Nov human head rig's groups. */
	public static final RetroNpcData GUARDIAN_MUMMY = RetroNpcData.builder()
		.category(RetroNpcCategory.OTHER_MUMMIES)
		.retroModelIds(new int[]{16423})
		.idleAnimationId(AnimationID.DESERTTREASURE_MUMMY_READY)
		.walkAnimationId(AnimationID.DESERTTREASURE_MUMMY_WALK)
		.scaleXZ(140).scaleY(138)
		.chathead(16347)
		.chatheadKeyBase(RetroAssetBundle.NOV_HUMAN_KEY_BASE)
		.build();

	// Chompy plays 2005 frames bundled under its live ids. The targets sit in their own sets, which
	// onAnimationChanged's early return makes safe; fly 6766/6767 are bundled clips, not intercepted.
	public static final Set<Integer> CHOMPY_MODERN_ATTACKS = Set.of(AnimationID.CHOMPY_UPDATE_ATTACK);
	public static final Set<Integer> CHOMPY_MODERN_DEFENDS = Set.of(AnimationID.CHOMPY_UPDATE_DEFEND);
	public static final Set<Integer> CHOMPY_MODERN_DEATHS = Set.of(AnimationID.CHOMPY_UPDATE_DEATH);

	private static final int CHOMPY_BODY = 3445;

	private static RetroNpcData.Builder chompy(int scale)
	{
		return RetroNpcData.builder()
			.category(RetroNpcCategory.CHOMPY_BIRDS)
			.retroModelIds(new int[]{CHOMPY_BODY})
			.idleAnimationId(AnimationID.CHOMPY_UPDATE_READY_AND_EXTRA)
			.walkAnimationId(AnimationID.CHOMPY_UPDATE_WALK)
			.attackAnimationId(AnimationID.CHOMPY_UPDATE_ATTACK)
			.defendAnimationId(AnimationID.CHOMPY_UPDATE_DEFEND)
			.deathAnimationId(AnimationID.CHOMPY_UPDATE_DEATH)
			.scaleXZ(scale)
			.scaleY(scale)
			.modernAttackAnims(CHOMPY_MODERN_ATTACKS)
			.modernDefendAnims(CHOMPY_MODERN_DEFENDS)
			.modernDeathAnims(CHOMPY_MODERN_DEATHS);
	}

	/** Feb-2005 definition 1015. */
	public static final RetroNpcData CHOMPY_BIRD = chompy(180).build();

	/** Feb-2005 definition 1016. */
	public static final RetroNpcData CHOMPY_BIRD_DEAD = chompy(180)
		.idleAnimationId(AnimationID.CHOMPY_UPDATE_PERMADEATH)
		.walkAnimationId(AnimationID.CHOMPY_UPDATE_PERMADEATH).build();

	// No 2005 chick def: 180 x live scale / live adult scale
	public static final RetroNpcData CHOMPY_CHICK_POH = chompy(117).build();
	public static final RetroNpcData CHOMPY_CHICK_PET = chompy(134).build();

	public static final Set<Integer> JUBBLY_MODERN_ATTACKS = Set.of(AnimationID.JUBBLY_UPDATE_ATTACK);
	public static final Set<Integer> JUBBLY_MODERN_DEFENDS = Set.of(AnimationID.JUBBLY_UPDATE_DEFEND);
	public static final Set<Integer> JUBBLY_MODERN_DEATHS = Set.of(AnimationID.JUBBLY_UPDATE_DEATH);

	private static final int JUBBLY_BODY = 13435;

	private static RetroNpcData.Builder jubbly(int scale)
	{
		return RetroNpcData.builder()
			.category(RetroNpcCategory.CHOMPY_BIRDS)
			.retroModelIds(new int[]{JUBBLY_BODY})
			.idleAnimationId(AnimationID._100_JUBBLY_READY)
			.walkAnimationId(AnimationID._100_JUBBLY_WALK)
			.attackAnimationId(AnimationID.CHOMPY_ATTACK) // 2006 attack is the shared 1011
			.defendAnimationId(AnimationID._100_JUBBLY_DEFEND)
			.deathAnimationId(AnimationID._100_JUBBLY_DEATH)
			.scaleXZ(scale)
			.scaleY(scale)
			.modernAttackAnims(JUBBLY_MODERN_ATTACKS)
			.modernDefendAnims(JUBBLY_MODERN_DEFENDS)
			.modernDeathAnims(JUBBLY_MODERN_DEATHS);
	}

	/** Dec-2006 definition 3476. */
	public static final RetroNpcData JUBBLY_BIRD = jubbly(128).build();

	/** Dec-2006 definition 3477. */
	public static final RetroNpcData JUBBLY_BIRD_DEAD = jubbly(128)
		.idleAnimationId(AnimationID.JUBBLY_UPDATE_PERMADEATH)
		.walkAnimationId(AnimationID.JUBBLY_UPDATE_PERMADEATH).build();

	// No 2006 def: 128 x 64 / 128
	public static final RetroNpcData JUBBLY_JIVE_BIRD = jubbly(64).build();

	public static final Set<Integer> JUBSTER_MODERN_DEATHS =
		Set.of(AnimationID.JUBBLY_UPDATE_DEATH, AnimationID.JUBSTER_UPDATE_DEATH);

	// Mar-2007 def 5596, on the Jubbly's clips
	public static final RetroNpcData JUBSTER = jubbly(128)
		.category(RetroNpcCategory.JUBSTERS)
		.retroModelIds(new int[]{22632})
		.modernDeathAnims(JUBSTER_MODERN_DEATHS).build();

	/**
	 * The 2005 body every giant and the cyclops is built on. Preserved in the live cache - 177
	 * vertices in both, 355 faces against 347 - so the cache-backed path can still load it.
	 */
	private static final int GIANT_BODY = 2870;

	/**
	 * The Jogre head the cache path wears. The real 2005 hill giant head is 2862, but that id now
	 * holds unrelated 466-vertex geometry, so only the bundle can supply the right one.
	 */
	private static final int JOGRE_HEAD = 2866;

	/**
	 * Builds one member of the giant family. They differ only in their parts and their 2005 recolor
	 * pairs; the animations are shared, which is why every variant resolves to framemap 302.
	 */
	private static RetroNpcData giant(RetroNpcCategory category, int[] models, int[] injectedModels)
	{
		return RetroNpcData.builder()
			.category(category)
			.retroModelIds(models)
			.injectedModelIds(injectedModels)
			.idleAnimationId(AnimationID.GIANT_READY)
			.walkAnimationId(AnimationID.GIANT_WALK)
			.attackAnimationId(AnimationID.GIANT_ATTACK)
			.defendAnimationId(AnimationID.GIANT_BLOCK)
			.deathAnimationId(AnimationID.GIANT_DEATH)
			.modernAttackAnims(GIANT_MODERN_ATTACKS)
			.modernDefendAnims(GIANT_MODERN_DEFENDS)
			.modernDeathAnims(GIANT_MODERN_DEATHS)
			.build();
	}

	/**
	 * The one member of the family that works without injection: its body survives, and the Jogre
	 * head stands in for the head that does not. The injected path takes the real 2862 head instead.
	 */
	public static final RetroNpcData HILL_GIANT_DEFAULT =
		giant(RetroNpcCategory.HILL_GIANTS, new int[]{GIANT_BODY, JOGRE_HEAD}, new int[]{GIANT_BODY, 2862});

	// The remaining variants have no live counterpart for their heads at all, so their model ids are
	// bundle ids on both fields - the cache path would load unrelated geometry and is gated off.
	public static final RetroNpcData FIRE_GIANT_DEFAULT =
		giant(RetroNpcCategory.FIRE_GIANTS, new int[]{GIANT_BODY, 2864, 4991, 4990}, null);

	public static final RetroNpcData ICE_GIANT_DEFAULT =
		giant(RetroNpcCategory.ICE_GIANTS, new int[]{GIANT_BODY, 2868}, null);

	public static final RetroNpcData MOSS_GIANT_DEFAULT =
		giant(RetroNpcCategory.MOSS_GIANTS, new int[]{GIANT_BODY, 2865, 4990}, null);

	public static final RetroNpcData CYCLOPS_DEFAULT =
		giant(RetroNpcCategory.CYCLOPS, new int[]{GIANT_BODY, 2867}, null);

	// Every 2005 bird in this family is mesh 2849 - the plain chicken, the brown one, the rooster
	// and the undead chicken all differ by opcode 40 alone, which allows us to use the live cache
	private static final int CHICKEN_BODY = 2849;

	// Hand-matched. The 2005 definition asked for no resize at all (128) and the modern Chicken
	// composition's own scale is 80, so neither source gets us to a bird the size of the live one.
	private static final int CHICKEN_SCALE = 204;

	// What the 2005 chicken definition itself asked for
	private static final int CHICKEN_2005_SCALE = 128;

	/**
	 * The chicken family at the size it was in 2005.
	 * <p>
	 * Every scale in the family is the definition's own times {@link #CHICKEN_SCALE}/128 - see
	 * chicken(...) - so dividing that factor back out recovers the definition: 128 for the hen and
	 * the undead chicken, 172 for the rooster. Rounded, because 274 does not divide back evenly.
	 */
	public static RetroNpcData at2005Size(RetroNpcData data)
	{
		if (data == null || (data.getCategory() != RetroNpcCategory.CHICKENS
			&& data.getCategory() != RetroNpcCategory.OOMLIE_BIRDS))
		{
			return data;
		}

		return data.withScale(
			Math.round(data.getScaleXZ() * (float) CHICKEN_2005_SCALE / CHICKEN_SCALE),
			Math.round(data.getScaleY() * (float) CHICKEN_2005_SCALE / CHICKEN_SCALE));
	}

	/**
	 * A 2005 chicken variant: the shared mesh, the 2005 chicken sequences, and the opcode 40 pairs
	 * that are the only thing telling one bird from another.
	 * <p>
	 * Scale is a parameter rather than a constant because this family spans two sizes.
	 * {@link #CHICKEN_SCALE} is the only one that was measured against the live game; every other is
	 * that number times the ratio the definitions themselves ask for (and seem to be correct)
	 */
	private static RetroNpcData chicken(short[] find, short[] replace, int scale)
	{
		return chicken(RetroNpcCategory.CHICKENS, find, replace, scale);
	}

	private static RetroNpcData chicken(RetroNpcCategory category, short[] find, short[] replace, int scale)
	{
		return RetroNpcData.builder()
			.category(category)
			.retroModelIds(new int[]{CHICKEN_BODY})
			.idleAnimationId(AnimationID.CHICKEN_READY)
			.walkAnimationId(AnimationID.CHICKEN_WALK)
			.attackAnimationId(AnimationID.CHICKEN_ATTACK)
			.defendAnimationId(AnimationID.CHICKEN_BLOCK)
			.deathAnimationId(AnimationID.CHICKEN_DEATH)
			.scaleXZ(scale)
			.scaleY(scale)
			.recolors(find, replace)
			.modernAttackAnims(CHICKEN_MODERN_ATTACKS)
			.modernDefendAnims(CHICKEN_MODERN_DEFENDS)
			.modernDeathAnims(CHICKEN_MODERN_DEATHS)
			.build();
	}

	// 2005 def 1018 "Rooster" - mesh 2849 in a dark red-brown
	private static final short[] ROOSTER_FIND = {127, 11200, 8394, 61};
	private static final short[] ROOSTER_REPLACE = {3998, 6720, 1942, 1942};

	// Def 1018 asked for 172 against the chicken's 128, so 204 * 172/128 is the rooster.
	public static final RetroNpcData ROOSTER = chicken(ROOSTER_FIND, ROOSTER_REPLACE, 274);

	// Def 48
	private static final short[] OOMLIE_BIRD_FIND = {127, 926, 61, 8394};
	private static final short[] OOMLIE_BIRD_REPLACE = {2332, 947, 926, 926};
	public static final RetroNpcData OOMLIE_BIRD =
		chicken(RetroNpcCategory.OOMLIE_BIRDS, OOMLIE_BIRD_FIND, OOMLIE_BIRD_REPLACE, 287);

	// Mar-2007 def 5595, scale 192 x 204/128
	public static final RetroNpcData SWORDCHICK = RetroNpcData.builder()
		.category(RetroNpcCategory.CHICKENS)
		.retroModelIds(new int[]{22628})
		.idleAnimationId(AnimationID.CHICKEN_READY)
		.walkAnimationId(AnimationID.TOL_SWORDCHICK_WALK01)
		.attackAnimationId(AnimationID.CHICKEN_ATTACK)
		.defendAnimationId(AnimationID.CHICKEN_BLOCK)
		.deathAnimationId(AnimationID.CHICKEN_DEATH)
		.scaleXZ(306)
		.scaleY(306)
		.modernAttackAnims(CHICKEN_MODERN_ATTACKS)
		.modernDefendAnims(CHICKEN_MODERN_DEFENDS)
		.modernDeathAnims(CHICKEN_MODERN_DEATHS)
		.build();

	// Cows are the guard case: both 2005 meshes are still at their own ids and 98% intact, but their
	// vertex groups were renumbered onto a different rig, so the live copies animate off the wrong
	// joints. Mesh, rig and clips all come from the bundle
	private static final int COW_BODY = 3341;
	private static final int COW_UDDER = 3342;

	/**
	 * A 2005 cow variant: the shared mesh, the legacy cow sequences, and the opcode 40 pairs that
	 * are the only thing telling one cow from another.
	 */
	private static RetroNpcData cow(short[] find, short[] replace, int scale)
	{
		return RetroNpcData.builder()
			.category(RetroNpcCategory.COWS)
			.retroModelIds(new int[]{COW_BODY, COW_UDDER})
			.idleAnimationId(AnimationID.COW_READY)
			.walkAnimationId(AnimationID.COW_WALK)
			.attackAnimationId(AnimationID.COW_ATTACK)
			.defendAnimationId(AnimationID.COW_BLOCK)
			.deathAnimationId(AnimationID.COW_DEATH)
			.miscAnimationId(AnimationID.COW_READY)
			.scaleXZ(scale)
			.scaleY(scale)
			.recolors(find, replace)
			.modernAttackAnims(COW_MODERN_ATTACKS)
			.modernDefendAnims(COW_MODERN_DEFENDS)
			.modernDeathAnims(COW_MODERN_DEATHS)
			.modernMiscAnims(COW_MODERN_MISC)
			.build();
	}

	// The three 2005 cow definitions, by their def ids in the February 2005 cache. Modern OSRS
	// baked its cow variants into separate meshes instead, so which live cow wears which 2005
	// palette is a choice rather than a lookup; they are paired in id order.
	//
	// Def 81 - white hide with dark brown patches
	public static final RetroNpcData COW_DEFAULT = cow(
		new short[]{26, 10363, 30}, new short[]{10365, 5784, 10365}, 128);

	// Def 397 - brown all over
	public static final RetroNpcData COW_BROWN = cow(
		new short[]{10363, 26, 30}, new short[]{5784, 5784, 5784}, 115);

	// Def 955 - brown hide keeping its dark markings, with the beige patch turned grey-brown.
	public static final RetroNpcData COW_GREY = cow(
		new short[]{10363, 26, 4446}, new short[]{5784, 5784, 5289}, 128);

	// February 2005 has no calf: the modern one is a separate mesh Jagex added later. The honest
	// stand-in is the 2005 cow scaled down by what the modern calf's own composition asks for -
	// 68 against the cow's 128.
	public static final RetroNpcData COW_CALF = cow(
		new short[]{26, 10363, 30}, new short[]{10365, 5784, 10365}, 68);

	// Mar-2007 def 5603, on the live cow clips
	public static final RetroNpcData UNICOW = RetroNpcData.builder()
		.category(RetroNpcCategory.UNICOWS)
		.retroModelIds(new int[]{22629})
		.idleAnimationId(AnimationID.COW_JUST_READY)
		.walkAnimationId(AnimationID.COW_WALK)
		.attackAnimationId(AnimationID.COW_ATTACK)
		.defendAnimationId(AnimationID.COW_BLOCK)
		.deathAnimationId(AnimationID.COW_DEATH)
		.miscAnimationId(AnimationID.COW_JUST_READY)
		.modernAttackAnims(COW_MODERN_ATTACKS)
		.modernDefendAnims(COW_MODERN_DEFENDS)
		.modernDeathAnims(COW_MODERN_DEATHS)
		.modernMiscAnims(COW_MODERN_MISC)
		.build();

	// The 2005 goblin is a four-part kit - 2951 body, 2953 torso, 2955 legs, 2956 arms - with two
	// substitutions on top, and that is the whole of the family. 2957 is the weapon an armed goblin
	// holds, and 2952 replaces the body on the one definition that describes its goblins as having
	// "grown strong".
	private static final int GOBLIN_BODY = 2951;
	private static final int GOBLIN_STRONG_BODY = 2952;
	private static final int[] GOBLIN_PARTS = {GOBLIN_BODY, 2953, 2955, 2956};
	private static final int[] GOBLIN_ARMED_PARTS = {GOBLIN_BODY, 2953, 2955, 2956, 2957};
	private static final int[] GOBLIN_STRONG_PARTS = {GOBLIN_STRONG_BODY, 2953, 2955, 2956};

	/**
	 * Restores the 2005 colors of the weapon mesh 2957, which the live cache repainted whole.
	 */
	private static final short[] GOBLIN_WEAPON_DRIFT_FIND = {70, 8084};
	private static final short[] GOBLIN_WEAPON_DRIFT_REPLACE = {-22417, 528};

	/**
	 * A 2005 goblin variant: a part list, and the opcode 40 pairs that are the only thing telling
	 * one colored goblin from another.
	 */
	private static RetroNpcData goblin(int[] models, short[] find, short[] replace, int... chathead)
	{
		return goblinBase()
			.retroModelIds(models)
			.chathead(chathead)
			.chatheadKeyBase(RetroAssetBundle.GOBLIN_CHATHEAD_KEY_BASE)
			.idleAnimationId(AnimationID.GOBLIN_READY)
			.walkAnimationId(AnimationID.GOBLIN_WALK)
			.recolors(find, replace)
			.build();
	}

	/** A goblin row with its own scale and stance. */
	private static RetroNpcData goblinPosed(int[] models, short[] find, short[] replace, int scale,
		int stance, int walk, int... chathead)
	{
		return goblinBase()
			.retroModelIds(models)
			.scaleXZ(scale)
			.scaleY(scale)
			.chathead(chathead)
			.chatheadKeyBase(RetroAssetBundle.GOBLIN_CHATHEAD_KEY_BASE)
			.idleAnimationId(stance)
			.walkAnimationId(walk)
			.recolors(find, replace)
			.build();
	}

	/** What a goblin row has in every era: the category and the combat animations. */
	static RetroNpcData.Builder goblinBase()
	{
		return RetroNpcData.builder()
			.category(RetroNpcCategory.GOBLINS)
			.attackAnimationId(AnimationID.GOBLIN_ATTACK_UNARMED)
			.defendAnimationId(AnimationID.GOBLIN_BLOCK)
			.deathAnimationId(AnimationID.GOBLIN_DEATH)
			.modernAttackAnims(GOBLIN_MODERN_ATTACKS)
			.modernDefendAnims(GOBLIN_MODERN_DEFENDS)
			.modernDeathAnims(GOBLIN_MODERN_DEATHS);
	}

	// The six 2005 goblin definitions
	public static final RetroNpcData GOBLIN_DEFAULT = goblin(GOBLIN_PARTS, null, null);

	// Def 101 - the same goblin at level 5, carrying 2957, so it needs the weapon correction and
	// nothing else.
	public static final RetroNpcData GOBLIN_ARMED_DEFAULT = goblin(
		GOBLIN_ARMED_PARTS, GOBLIN_WEAPON_DRIFT_FIND, GOBLIN_WEAPON_DRIFT_REPLACE);

	// Def 102 - "These goblins have grown strong": level 13, and the only definition that swaps the
	// body mesh rather than a color. Unarmed, and the modern level 13 goblin is unarmed too.
	public static final RetroNpcData GOBLIN_STRONG = goblin(GOBLIN_STRONG_PARTS, null, null);

	// Def 298 - green armor, 916 -> 22443. Live GOBLIN_GREENARMOUR still carries this pair
	// verbatim over the 2005 meshes themselves, which is what pins green to this definition.
	public static final RetroNpcData GOBLIN_GREEN = goblin(GOBLIN_ARMED_PARTS,
		new short[]{916, 70, 8084}, new short[]{22443, -22417, 528}, 142);

	// Def 299 - red armor, 916 -> 933, and live GOBLIN_REDARMOUR carries that pair verbatim too.
	public static final RetroNpcData GOBLIN_RED = goblin(GOBLIN_ARMED_PARTS,
		new short[]{916, 70, 8084}, new short[]{933, -22417, 528}, 144);

	// Def 489 - the Goblin guard. The same armed kit as def 101 in the plain colors, and the green
	// goblin's head 142
	public static final RetroNpcData GOBLIN_GUARD_DEFAULT = goblin(
		GOBLIN_ARMED_PARTS, GOBLIN_WEAPON_DRIFT_FIND, GOBLIN_WEAPON_DRIFT_REPLACE, 142);

	/** Dec-2006 definitions 3648 and 3663. No 2005 goblin was angry, so this row serves both eras. */
	public static final RetroNpcData ANGRY_GOBLIN = goblin(
		new int[]{5535, 5542, 5544, 5554, 5547, 5541},
		new short[]{41, 14238, 8086, -22237, 935}, new short[]{4824, 1730, 3024, 970, 127});

	// Defs 296 and 297, the generals. Bentnoze's skin pair also catches the 12 faces of live 2953
	// that drifted to 14238
	private static final short[] BENTNOZE_FIND = {916, 61, 14238};
	private static final short[] BENTNOZE_REPLACE = {933, 933, 11158};
	private static final short[] WARTFACE_FIND = {916, 61};
	private static final short[] WARTFACE_REPLACE = {22443, 22443};

	public static final RetroNpcData GENERAL_BENTNOZE = bentnoze(AnimationID.GOBLIN_READY, AnimationID.GOBLIN_WALK);
	public static final RetroNpcData GENERAL_WARTFACE = wartface(AnimationID.GOBLIN_READY, AnimationID.GOBLIN_WALK);

	private static RetroNpcData bentnoze(int stance, int walk)
	{
		return goblinPosed(GOBLIN_STRONG_PARTS, BENTNOZE_FIND, BENTNOZE_REPLACE, 128, stance, walk, 145);
	}

	private static RetroNpcData wartface(int stance, int walk)
	{
		return goblinPosed(GOBLIN_PARTS, WARTFACE_FIND, WARTFACE_REPLACE, 128, stance, walk, 144);
	}

	// Dec-2006 defs 4496-4498. No 2005 cache has a Grubfoot, so these rows serve both eras
	private static final int[] GRUBFOOT_PARTS = {2951, 2953, 2955, 5548, 5538, 5541};
	public static final RetroNpcData GRUBFOOT_BROWN = grubfoot(6798);
	public static final RetroNpcData GRUBFOOT_ORANGE = grubfoot(4932);
	public static final RetroNpcData GRUBFOOT_BLUE = grubfoot(-21604);

	private static RetroNpcData grubfoot(int armour)
	{
		return goblinPosed(GRUBFOOT_PARTS, new short[]{916}, new short[]{(short) armour}, 108,
			AnimationID.GOBLIN_READY, AnimationID.GOBLIN_WALK, 142, 15552);
	}

	// Live cave goblins are expected to fight on the Dorgesh-Kaan set; the 2005 ids are listed too
	public static final Set<Integer> CAVE_GOBLIN_MODERN_ATTACKS = Set.of(
		AnimationID.DORGESH_GOBLIN_UNARMED_ATTACK, AnimationID.DORGESH_GOBLIN_CLUB_ATTACK,
		AnimationID.CAVE_GOBLIN_ATTACK, AnimationID.CAVE_GOBLIN_BONE_SPEAR_ATTACK,
		AnimationID.CAVE_GOBLIN_BONE_CLUB_ATTACK);
	public static final Set<Integer> CAVE_GOBLIN_MODERN_DEFENDS = Set.of(
		AnimationID.DORGESH_GOBLIN_UNARMED_DEFEND, AnimationID.DORGESH_GOBLIN_SPEAR_BLOCK,
		AnimationID.CAVE_GOBLIN_DEFEND, AnimationID.CAVE_GOBLIN_BONE_SPEAR_BLOCK);
	public static final Set<Integer> CAVE_GOBLIN_MODERN_DEATHS = Set.of(
		AnimationID.DORGESH_GOBLIN_DEATH, AnimationID.CAVE_GOBLIN_DEATH);

	// Nov-2005 kits: 5781 head, 5782 torso, 5783 legs, 5784 arms; 6942 pickaxe, 6943 spear, 6941 club
	private static final int[] CAVE_GOBLIN_KIT = {5781, 5782, 5783, 5784};
	private static final int[] CAVE_GOBLIN_MINER_KIT = {6936, 5782, 5783, 5784, 6942};
	// The four colourways defs 1822-1825, 2069-2072 and 2075-2078 each repeat
	private static final short[][] CAVE_GOBLIN_FIND = {
		{10894, 14990}, {10894, 14990, 12942}, {10894, 14990, 12942, 8976},
		{10894, 14990, 12942, 8976, 8609}};
	private static final short[][] CAVE_GOBLIN_REPLACE = {
		{8976, 12942}, {8976, 12467, 12463}, {12480, 12467, 12463, 12484},
		{12480, 12467, 12463, 12484, 12488}};

	private static RetroNpcData.Builder caveGoblin(int[] kit, int head, int colourway, int stance, int walk)
	{
		return RetroNpcData.builder()
			.category(RetroNpcCategory.CAVE_GOBLINS)
			.retroModelIds(kit)
			.assetKeyBase(RetroAssetBundle.NOV_HUMAN_KEY_BASE)
			.chathead(head)
			.recolors(CAVE_GOBLIN_FIND[colourway], CAVE_GOBLIN_REPLACE[colourway])
			.idleAnimationId(stance)
			.walkAnimationId(walk)
			.attackAnimationId(AnimationID.CAVE_GOBLIN_ATTACK)
			.defendAnimationId(AnimationID.CAVE_GOBLIN_DEFEND)
			.deathAnimationId(AnimationID.CAVE_GOBLIN_DEATH)
			.modernAttackAnims(CAVE_GOBLIN_MODERN_ATTACKS)
			.modernDefendAnims(CAVE_GOBLIN_MODERN_DEFENDS)
			.modernDeathAnims(CAVE_GOBLIN_MODERN_DEATHS);
	}

	private static List<RetroNpcData> caveGoblins(int[] kit, int head, int stance)
	{
		List<RetroNpcData> rows = new ArrayList<>();
		for (int colourway = 0; colourway < CAVE_GOBLIN_FIND.length; colourway++)
		{
			rows.add(caveGoblin(kit, head, colourway, stance, AnimationID.CAVE_GOBLIN_WALK).build());
		}
		return Collections.unmodifiableList(rows);
	}

	/** Nov-2005 definitions 1822-1825. */
	public static final List<RetroNpcData> CAVE_GOBLINS = caveGoblins(CAVE_GOBLIN_KIT, 5798,
		AnimationID.CAVE_GOBLIN_READY);

	/** Nov-2005 definitions 2069-2072, and 2075-2078 at work. */
	public static final List<RetroNpcData> CAVE_GOBLIN_MINERS =
		caveGoblins(CAVE_GOBLIN_MINER_KIT, 6957, AnimationID.CAVE_GOBLIN_READY);
	public static final List<RetroNpcData> CAVE_GOBLIN_MINERS_MINING =
		caveGoblins(CAVE_GOBLIN_MINER_KIT, 6957, AnimationID.CAVE_GOBLIN_MINING);

	private static RetroNpcData caveGoblinGuard(int weapon, int attack)
	{
		return caveGoblin(new int[]{6934, 6937, 5783, 5784, weapon}, 6955, 0,
			AnimationID.CAVE_GOBLIN_BONE_SPEAR_READY, AnimationID.CAVE_GOBLIN_BONE_SPEAR_WALK)
			.attackAnimationId(attack)
			.defendAnimationId(AnimationID.CAVE_GOBLIN_BONE_SPEAR_BLOCK)
			.build();
	}

	/** Nov-2005 definition 2073, level 26, which Kazgar (2086) repeats. */
	public static final RetroNpcData CAVE_GOBLIN_GUARD_SPEAR =
		caveGoblinGuard(6943, AnimationID.CAVE_GOBLIN_BONE_SPEAR_ATTACK);

	/** Nov-2005 definition 2074, level 24. */
	public static final RetroNpcData CAVE_GOBLIN_GUARD_CLUB =
		caveGoblinGuard(6941, AnimationID.CAVE_GOBLIN_BONE_CLUB_ATTACK);

	/** Nov-2005 definitions 2084, and 2089 in the cutscene. */
	public static final RetroNpcData MISTAG = caveGoblin(new int[]{6933, 6938, 6940, 5784}, 6954, 0,
		AnimationID.CAVE_GOBLIN_READY, AnimationID.CAVE_GOBLIN_WALK).build();
	public static final RetroNpcData MISTAG_CUTSCENE = caveGoblin(new int[]{5781, 6938, 6940, 5784}, 5798, 0,
		AnimationID.CAVE_GOBLIN_READY, AnimationID.CAVE_GOBLIN_WALK).build();

	/** Nov-2005 definition 2087. */
	public static final RetroNpcData UR_TAG = caveGoblin(new int[]{6935, 6939, 5784}, 6956, 0,
		AnimationID.CAVE_GOBLIN_READY, AnimationID.CAVE_GOBLIN_WALK).build();

	// The 2005 hellhound is def 49: mesh 2997, no opcode 40 data, no resize. Found in the live cache.
	private static final int HELLHOUND_BODY = 2997;

	// Both the 2005 definition and the live composition ask for 128, which says nothing about
	// whether the two meshes are the same size on screen - the chicken needed 204. Hand-tune here.
	private static final int HELLHOUND_SCALE = 128;

	private static RetroNpcData hellhound(int scale)
	{
		return RetroNpcData.builder()
			.category(RetroNpcCategory.HELLHOUNDS)
			.retroModelIds(new int[]{HELLHOUND_BODY})
			.idleAnimationId(AnimationID.HELL_READY)
			.walkAnimationId(AnimationID.HELL_WALK)
			.attackAnimationId(AnimationID.HELL_ATTACK)
			.defendAnimationId(AnimationID.HELL_BLOCK)
			.deathAnimationId(AnimationID.HELL_DEATH)
			.miscAnimationId(AnimationID.HELL_READY)
			.scaleXZ(scale)
			.scaleY(scale)
			.modernAttackAnims(HELLHOUND_MODERN_ATTACKS)
			.modernDefendAnims(HELLHOUND_MODERN_DEFENDS)
			.modernDeathAnims(HELLHOUND_MODERN_DEATHS)
			.modernMiscAnims(HELLHOUND_MODERN_MISC)
			.build();
	}

	public static final RetroNpcData HELLHOUND_DEFAULT = hellhound(HELLHOUND_SCALE);

	// 2005 def 233: mesh 1491, no opcode 40 data, no resize. Group-less, so 447/448 are inert -
	// the motion is texture 17 scrolling on its six textured faces
	private static final int FISHING_SPOT_RIPPLE = 1491;

	public static final RetroNpcData FISHING_SPOT_DEFAULT = RetroNpcData.builder()
		.category(RetroNpcCategory.FISHING_SPOTS)
		.retroModelIds(new int[]{FISHING_SPOT_RIPPLE})
		.idleAnimationId(AnimationID.FISHINGSPOT_READY)
		.walkAnimationId(AnimationID.FISHINGSPOT_WALK)
		.build();

	// February 2005 has no God Wars. The live ancient hellhound's composition asks for 90 against the
	// ordinary hound's 128, so it is the 2005 hound scaled by the same ratio - the calf's reasoning.
	public static final RetroNpcData HELLHOUND_GODWARS = hellhound(HELLHOUND_SCALE * 90 / 128);

	// The 2005 skeleton hellhound is def 1575: mesh 4974 on sequences 1493-1497, both preserved in
	// the live cache
	private static final int SKELETON_HELLHOUND_SCALE = 256;

	public static final RetroNpcData SKELETON_HELLHOUND = RetroNpcData.builder()
		.category(RetroNpcCategory.HELLHOUNDS)
		.retroModelIds(new int[]{4974})
		.idleAnimationId(AnimationID.SKELETON_HOUND_READY)
		.walkAnimationId(AnimationID.SKELETON_HOUND_WALK)
		.attackAnimationId(AnimationID.SKELETON_HOUND_ATTACK)
		.defendAnimationId(AnimationID.SKELETON_HOUND_BLOCK)
		.deathAnimationId(AnimationID.SKELETON_HOUND_DEATH)
		.scaleXZ(SKELETON_HELLHOUND_SCALE)
		.scaleY(SKELETON_HELLHOUND_SCALE)
		// Def 1575's opcode 40 pair. 10318 is still on the live copy of 4974, so it lands
		.recolors(new short[]{10318}, new short[]{11714})
		.modernAttackAnims(SKELETON_HELLHOUND_MODERN_ATTACKS)
		.modernDefendAnims(SKELETON_HELLHOUND_MODERN_DEFENDS)
		.modernDeathAnims(HELLHOUND_MODERN_DEATHS)
		.build();

	// The large 2005 scorpion is mesh 2967 in the 2005 cache (re-assigned in modern OSRS)
	// Its animation ids are the modern scorpion sequences, not the 2005 ones.
	private static final int SCORPION_BODY = 2967;

	private static RetroNpcData scorpion(short[] find, short[] replace, int scale)
	{
		return RetroNpcData.builder()
			.category(RetroNpcCategory.SCORPIONS)
			.retroModelIds(new int[]{SCORPION_BODY})
			.idleAnimationId(AnimationID.SCORPION_UPDATE_READY)
			.walkAnimationId(AnimationID.SCORPION_UPDATE_WALK)
			.attackAnimationId(AnimationID.SCORPION_UPDATE_ATTACK_TAIL)
			.defendAnimationId(AnimationID.SCORPION_UPDATE_DEFEND)
			.deathAnimationId(AnimationID.SCORPION_UPDATE_DEATH)
			.miscAnimationId(AnimationID.SCORPION_UPDATE_READY)
			.scaleXZ(scale)
			.scaleY(scale)
			.recolors(find, replace)
			.modernAttackAnims(SCORPION_MODERN_ATTACKS)
			.modernDefendAnims(SCORPION_MODERN_DEFENDS)
			.modernDeathAnims(SCORPION_MODERN_DEATHS)
			.build();
	}

	// Defs 107 "Scorpion" and 108 "Poison Scorpion": the same mesh, with no opcode 40 data and no resize
	public static final RetroNpcData SCORPION_DEFAULT = scorpion(null, null, 128);

	// Def 144 asks for 180
	public static final RetroNpcData KING_SCORPION = scorpion(null, null, 180);

	// The opcode 40 pairs below live only here. npc-mappings.json has no scorpion row, so
	// applyCacheDefinitions has nothing to graft, and SCORPIONS stays out of categoryUsesRecolors.
	//
	// Def 271, the Fight Arena scorpion
	public static final RetroNpcData KHAZARD_SCORPION = scorpion(
		new short[]{3627, 3738}, new short[]{41, 24}, 128);

	// Def 1477, the Monkey Madness jungle scorpion. Its scale of 32 matches the 32 the live
	// composition still asks for
	public static final RetroNpcData JUNGLE_SCORPION = scorpion(
		new short[]{3627, 3738}, new short[]{268, 272}, 32);

	// No 2005 defs: the scorpion in the live Gauntlet models' main colours
	public static final RetroNpcData CRYSTALLINE_SCORPION = scorpion(
		new short[]{3627, 3738}, new short[]{31271, 29518}, 128);
	public static final RetroNpcData CORRUPTED_SCORPION = scorpion(
		new short[]{3627, 3738}, new short[]{720, 406}, 128);

	// The small 2005 scorpions (defs 109 Pit, 385-387 Kharid, 493 Grave) survive in the modern cache
	public static final RetroNpcData SMALL_SCORPION = RetroNpcData.builder()
		.category(RetroNpcCategory.SMALL_SCORPIONS)
		.retroModelIds(new int[]{2968})
		.idleAnimationId(AnimationID.SMALLSCORPION_READY)
		.walkAnimationId(AnimationID.SMALLSCORPION_WALK)
		.attackAnimationId(AnimationID.SMALLSCORPION_ATTACK)
		.defendAnimationId(AnimationID.SMALLSCORPION_BLOCK)
		.deathAnimationId(AnimationID.SMALLSCORPION_DEATH)
		.miscAnimationId(AnimationID.SMALLSCORPION_READY)
		.scaleXZ(128)
		.scaleY(128)
		.modernAttackAnims(SCORPION_MODERN_ATTACKS)
		.modernDefendAnims(SCORPION_MODERN_DEFENDS)
		.modernDeathAnims(SCORPION_MODERN_DEATHS)
		.build();

	// The 2005 giant rat is mesh 2959 on sequences 137-141, and every Feb-2005 "Giant rat" def (86,
	// 87, 748, 950, and "Blessed Giant rat" 978) is that pair. Both survive in the live cache
	private static final int GIANT_RAT_BODY = 2959;

	// Set default mesh scale
	private static final int GIANT_RAT_SCALE = 128;

	private static RetroNpcData.Builder giantRat()
	{
		return RetroNpcData.builder()
			.category(RetroNpcCategory.GIANT_RATS)
			.retroModelIds(new int[]{GIANT_RAT_BODY})
			.idleAnimationId(AnimationID.GIANTRAT_READY)
			.walkAnimationId(AnimationID.GIANTRAT_WALK)
			.attackAnimationId(AnimationID.GIANTRAT_ATTACK)
			.defendAnimationId(AnimationID.GIANTRAT_BLOCK)
			.deathAnimationId(AnimationID.GIANTRAT_DEATH)
			.scaleXZ(GIANT_RAT_SCALE)
			.scaleY(GIANT_RAT_SCALE)
			.modernAttackAnims(GIANT_RAT_MODERN_ATTACKS)
			.modernDefendAnims(GIANT_RAT_MODERN_DEFENDS)
			.modernDeathAnims(GIANT_RAT_MODERN_DEATHS);
	}

	// 2959's own palette: the dark blue rat
	public static final RetroNpcData GIANT_RAT_DEFAULT = giantRat().build();

	// Light gray Lumbridge rat - just a recolor of the base rat
	public static final RetroNpcData GIANT_RAT_GRAY = giantRat()
		.recolors(new short[]{-22237}, new short[]{70})
		.build();

	// No 2005 defs: the giant rat in the live Gauntlet models' main colours
	private static final short[] GIANT_RAT_COLOR_SLOTS = {-22237, 189, 61};
	public static final RetroNpcData CRYSTALLINE_RAT = giantRat()
		.recolors(GIANT_RAT_COLOR_SLOTS, new short[]{31271, 31192, 31151})
		.build();
	public static final RetroNpcData CORRUPTED_RAT = giantRat()
		.recolors(GIANT_RAT_COLOR_SLOTS, new short[]{274, 582, 286})
		.build();

	// Sep-2006 defs 3647 and 3662
	public static final RetroNpcData ANGRY_GIANT_RAT = giantRat()
		.retroModelIds(new int[]{GIANT_RAT_BODY, ANGER_AURA})
		.recolors(new short[]{189, 187, 61, -22237, 935}, new short[]{4824, 1730, 3024, 970, 127})
		.build();

	// The 2005 spiders are four meshes on two rigs, all of which exist in the live cache.
	// The opcode 40 pairs below live only here. npc-mappings.json has no spider row, so
	// applyCacheDefinitions has nothing to graft, and the spider categories stay out of
	// categoryUsesRecolors.
	private static final int POISON_SPIDER_BODY = 2883;
	private static final int GIANT_SPIDER_BODY = 2884;
	private static final int ICE_SPIDER_BODY = 2885;
	private static final int SMALL_SPIDER_BODY = 2996;
	private static final int SMALL_SPIDER_LIVE_BASE = 7591;

	private static RetroNpcData.Builder largeSpider(int mesh)
	{
		return RetroNpcData.builder()
			.category(RetroNpcCategory.GIANT_SPIDERS)
			.retroModelIds(new int[]{mesh})
			.idleAnimationId(AnimationID.GIANTSPIDER_READY)
			.walkAnimationId(AnimationID.GIANTSPIDER_WALK)
			.attackAnimationId(AnimationID.GIANTSPIDER_ATTACK)
			.defendAnimationId(AnimationID.GIANTSPIDER_BLOCK)
			.deathAnimationId(AnimationID.GIANTSPIDER_DEATH)
			.miscAnimationId(AnimationID.GIANTSPIDER_READY)
			.modernAttackAnims(SPIDER_MODERN_ATTACKS)
			.modernDefendAnims(SPIDER_MODERN_DEFENDS)
			.modernDeathAnims(SPIDER_MODERN_DEATHS)
			.modernMiscAnims(SPIDER_MODERN_MISC);
	}

	// Every 2005 small spider has standingAnim -1, and there is no SPIDER_READY animation
	private static RetroNpcData.Builder smallSpider(int bodyColor)
	{
		return RetroNpcData.builder()
			.category(RetroNpcCategory.SMALL_SPIDERS)
			.retroModelIds(new int[]{SMALL_SPIDER_BODY})
			.staticIdle()
			.walkAnimationId(AnimationID.SPIDER_WALK)
			.attackAnimationId(AnimationID.SPIDER_ATTACK)
			.defendAnimationId(AnimationID.SPIDER_BLOCK)
			.deathAnimationId(AnimationID.SPIDER_DEATH)
			.recolor(SMALL_SPIDER_LIVE_BASE, bodyColor)
			.modernAttackAnims(SPIDER_MODERN_ATTACKS)
			.modernDefendAnims(SPIDER_MODERN_DEFENDS)
			.modernDeathAnims(SPIDER_MODERN_DEATHS);
	}

	// Def 61, the Feb-2005 grey. It has no pair of its own; this one undoes the repaint
	public static final RetroNpcData SPIDER_DEFAULT = smallSpider(61).build();

	// Def 1004, the Underground Pass spider (61 -> 10258)
	public static final RetroNpcData SPIDER_UPASS = smallSpider(10258).build();

	// Defs 1473 and 1474, the Monkey Madness warehouse spiders (61 -> 20, resized to 64)
	public static final RetroNpcData SPIDER_MM = smallSpider(20)
		.scaleXZ(64)
		.scaleY(64)
		.build();

	// Def 1221 (61 -> 900), a non-combat spider
	public static final RetroNpcData SPIDER_RED = smallSpider(900).build();

	// Def 2034 exists only in the Nov-2005 cache, since Barrows postdates the February one. Its pair
	// already names 7591, so no correction is needed
	public static final RetroNpcData CRYPT_SPIDER = smallSpider(12574).build();

	// Defs 59 and 60
	public static final RetroNpcData GIANT_SPIDER = largeSpider(GIANT_SPIDER_BODY)
		.recolors(new short[]{10258}, new short[]{8084})
		.build();

	// Def 58: 2884's own palette
	public static final RetroNpcData SHADOW_SPIDER = largeSpider(GIANT_SPIDER_BODY).build();

	// Def 977: 2884's own palette
	public static final RetroNpcData BLESSED_SPIDER = largeSpider(GIANT_SPIDER_BODY).build();

	// Def 63
	public static final RetroNpcData DEADLY_RED_SPIDER = largeSpider(GIANT_SPIDER_BODY)
		.recolors(new short[]{10258}, new short[]{-1122})
		.build();

	// Def 62 (and the Nov-2005 Tai Bwo Wannai def 2491)
	public static final RetroNpcData JUNGLE_SPIDER = largeSpider(GIANT_SPIDER_BODY)
		.recolors(new short[]{10258}, new short[]{16945})
		.build();

	// Nov-2005 def 2492, the Tai Bwo Wannai spider that springs out of a bush.
	public static final RetroNpcData JUNGLE_SPIDER_BUSH = largeSpider(GIANT_SPIDER_BODY)
		.walkAnimationId(AnimationID.TBW_CLEANUP_SPIDER_SURPRISE_ATTACK)
		.attackAnimationOverride(AnimationID.TBW_CLEANUP_SPIDER_SURPRISE_ATTACK,
			AnimationID.SPIDER_UPDATE_TBW_BUSH_ATTACK)
		.recolors(new short[]{10258}, new short[]{16945})
		.build();

	// Def 1478, the Monkey Madness jungle spider
	public static final RetroNpcData MM_JUNGLE_SPIDER = largeSpider(GIANT_SPIDER_BODY)
		.recolors(new short[]{8128, 10258}, new short[]{1835, 12589})
		.scaleXZ(100)
		.scaleY(100)
		.build();

	// Def 2035, Nov-2005 only, like the crypt spider. 2884 kept every face color
	public static final RetroNpcData GIANT_CRYPT_SPIDER = largeSpider(GIANT_SPIDER_BODY)
		.recolors(new short[]{10258, 8128, 127}, new short[]{17930, 13074, 16846})
		.build();

	// Def 64: 2885's own palette
	public static final RetroNpcData ICE_SPIDER = largeSpider(ICE_SPIDER_BODY).build();

	// Defs 134 and 1009: 2883's own palette
	public static final RetroNpcData POISON_SPIDER = largeSpider(POISON_SPIDER_BODY).build();

	// Every 2005 bear is mesh 2966, and it survives in the live cache with every face color.
	// The live framemap 275 and the frames behind 37-44 are identical to 2005's. The opcode 40 pairs
	// are defined here rather than in npc-mappings.json
	private static final int BEAR_BODY = 2966;
	private static final short BEAR_BASE = 3491;

	private static RetroNpcData.Builder bear()
	{
		return RetroNpcData.builder()
			.category(RetroNpcCategory.BEARS)
			.retroModelIds(new int[]{BEAR_BODY})
			.idleAnimationId(AnimationID.BEAR_READY)
			.walkAnimationId(AnimationID.BEAR_WALK)
			.attackAnimationId(AnimationID.BEAR_ATTACK)
			.defendAnimationId(AnimationID.BEAR_BLOCK)
			.deathAnimationId(AnimationID.BEAR_DEATH)
			.miscAnimationId(AnimationID.BEAR_READY)
			.modernAttackAnims(BEAR_MODERN_ATTACKS)
			.modernDefendAnims(BEAR_MODERN_DEFENDS)
			.modernDeathAnims(BEAR_MODERN_DEATHS)
			.modernMiscAnims(BEAR_MODERN_MISC);
	}

	// Def 105, the plain brown "Bear". Live BROWNBEAR is its descendant, renamed Grizzly bear
	public static final RetroNpcData BEAR_BROWN = bear().build();

	// Def 106
	public static final RetroNpcData BEAR_BLACK = bear()
		.recolors(new short[]{BEAR_BASE}, new short[]{12})
		.build();

	// Def 1195, the Regicide grizzly
	public static final RetroNpcData GRIZZLY_BEAR = bear()
		.recolors(new short[]{BEAR_BASE}, new short[]{520})
		.build();

	// Defs 1196 and 1197, paired with the two live cubs by id order
	public static final RetroNpcData GRIZZLY_BEAR_CUB_1 = bear()
		.recolors(new short[]{BEAR_BASE}, new short[]{520})
		.scaleXZ(70)
		.scaleY(70)
		.build();
	public static final RetroNpcData GRIZZLY_BEAR_CUB_2 = bear()
		.recolors(new short[]{BEAR_BASE}, new short[]{520})
		.scaleXZ(80)
		.scaleY(80)
		.build();

	// Defs 1326 and 1327
	public static final RetroNpcData BEAR_CUB_1 = bear()
		.recolors(new short[]{BEAR_BASE, 3377}, new short[]{3486, 3373})
		.scaleXZ(96)
		.scaleY(96)
		.build();
	public static final RetroNpcData BEAR_CUB_2 = bear()
		.recolors(new short[]{BEAR_BASE, 3377}, new short[]{3486, 3373})
		.scaleXZ(64)
		.scaleY(64)
		.build();

	// Sep-2006 defs 3645 and 3664
	public static final RetroNpcData ANGRY_BEAR = bear()
		.retroModelIds(new int[]{BEAR_BODY, ANGER_AURA})
		.recolors(new short[]{3346, BEAR_BASE, 3377, -22498, 0}, new short[]{6084, 4032, 1984, 960, 11200})
		.build();

	// Giant bat 2941 and Death wing 2940 survive in live with clips 29-36. Live 3782, the small
	// bat, was edited, so the bundle holds the 2005 copy
	private static final int BAT_BODY = 3782;
	private static final int GIANT_BAT_BODY = 2941;
	private static final short[] BAT_COLOR_SLOTS = {24, 2337, 2225};

	private static RetroNpcData.Builder bat(RetroNpcCategory category, int mesh)
	{
		return RetroNpcData.builder()
			.category(category)
			.retroModelIds(new int[]{mesh})
			.idleAnimationId(AnimationID.BAT_READY)
			.walkAnimationId(AnimationID.BAT_WALK)
			.attackAnimationId(AnimationID.BAT_ATTACK)
			.defendAnimationId(AnimationID.BAT_PARRY)
			.deathAnimationId(AnimationID.BAT_DEATH)
			.modernAttackAnims(BAT_MODERN_ATTACKS)
			.modernDefendAnims(BAT_MODERN_DEFENDS)
			.modernDeathAnims(BAT_MODERN_DEATHS);
	}

	// Def 412. Cob has no 2005 def
	public static final RetroNpcData BAT = bat(RetroNpcCategory.SMALL_BATS, BAT_BODY).build();

	// Defs 78 and 1005
	public static final RetroNpcData GIANT_BAT = bat(RetroNpcCategory.BATS, GIANT_BAT_BODY).build();

	// Def 79. The pairs chain: the reds go to black, then every black to grey
	public static final RetroNpcData DEATH_WING = bat(RetroNpcCategory.BATS, 2940)
		.recolors(new short[]{931, 935, 0, 914}, new short[]{0, 0, 20, 20})
		.build();

	// Sep-2006 def 4345
	public static final RetroNpcData ALBINO_BAT = bat(RetroNpcCategory.BATS, GIANT_BAT_BODY)
		.recolors(new short[]{2225, 24, 2337, 127}, new short[]{103, 78, 2262, 935})
		.build();

	// No 2005 defs: the giant bat in the live models' main colours
	public static final RetroNpcData CRYSTALLINE_BAT = bat(RetroNpcCategory.BATS, GIANT_BAT_BODY)
		.recolors(BAT_COLOR_SLOTS, new short[]{31271, 31393, 29526})
		.build();
	public static final RetroNpcData CORRUPTED_BAT = bat(RetroNpcCategory.BATS, GIANT_BAT_BODY)
		.recolors(BAT_COLOR_SLOTS, new short[]{576, 697, 960})
		.build();

	// Def 131. Mesh 3003 survives in live, but death 236 and block 238 were edited by Sep-2006, so
	// the bundle holds the 2005 clips
	public static final RetroNpcData PENGUIN = RetroNpcData.builder()
		.category(RetroNpcCategory.PENGUINS)
		.retroModelIds(new int[]{3003})
		.idleAnimationId(AnimationID.PENGUIN_READY)
		.walkAnimationId(AnimationID.PENGUIN_WALK)
		.attackAnimationId(AnimationID.PENGUIN_ATTACK)
		.defendAnimationId(AnimationID.PENGUIN_BLOCK)
		.deathAnimationId(AnimationID.PENGUIN_DEATH)
		.modernAttackAnims(PENGUIN_MODERN_ATTACKS)
		.modernDefendAnims(PENGUIN_MODERN_DEFENDS)
		.modernDeathAnims(PENGUIN_MODERN_DEATHS)
		.build();

	// Sep-2006 def 4252; there is no macaroni penguin in either 2005 cache
	public static final RetroNpcData MACARONI_PENGUIN = RetroNpcData.builder()
		.category(RetroNpcCategory.MACARONI_PENGUINS)
		.retroModelIds(new int[]{15292})
		.idleAnimationId(AnimationID.MACARONI_PENGUIN_READY)
		.walkAnimationId(AnimationID.MACARONI_PENGUIN_WALK)
		.build();

	// Defs 863 and 865-869. Mesh 2999 survives in live, but 254-258 moved to the Dec-2006 skavid's
	// rig and pose it a few units out, so the clips come from the bundle
	private static RetroNpcData.Builder skavid()
	{
		return RetroNpcData.builder()
			.category(RetroNpcCategory.SKAVIDS)
			.retroModelIds(new int[]{2999})
			.chathead(146)
			.idleAnimationId(AnimationID.SKAVID_READY)
			.walkAnimationId(AnimationID.SKAVID_WALK)
			.attackAnimationId(AnimationID.SKAVID_ATTACK)
			.defendAnimationId(AnimationID.SKAVID_BLOCK)
			.deathAnimationId(AnimationID.SKAVID_DEATH);
	}

	public static final RetroNpcData SKAVID = skavid().build();

	// Def 864
	public static final RetroNpcData MAD_SKAVID = skavid()
		.recolors(new short[]{9647}, new short[]{11154})
		.build();

	// Meshes 3011-3013 and clips 321-331 survive in the live cache unchanged, unused by any live NPC.
	// No 2005 def has recolours or a resize, so the live colour and size variants all take one look
	private static final int TERRORBIRD_BODY = 3011;

	private static RetroNpcData.Builder terrorbird()
	{
		return RetroNpcData.builder()
			.category(RetroNpcCategory.TERRORBIRDS)
			.idleAnimationId(AnimationID.TERRORBIRD_READY)
			.miscAnimationId(AnimationID.TERRORBIRD_READY);
	}

	// Def 136
	public static final RetroNpcData TERRORBIRD = terrorbird()
		.retroModelIds(new int[]{TERRORBIRD_BODY})
		.walkAnimationId(AnimationID.TERRORBIRD_WALK)
		.attackAnimationId(AnimationID.TERRORBIRD_ATTACK)
		.defendAnimationId(AnimationID.TERRORBIRD_BLOCK)
		.deathAnimationId(AnimationID.TERRORBIRD_DEATH)
		.modernAttackAnims(TERRORBIRD_MODERN_ATTACKS)
		.modernDefendAnims(TERRORBIRD_MODERN_DEFENDS)
		.modernDeathAnims(TERRORBIRD_MODERN_DEATHS)
		.modernMiscAnims(TERRORBIRD_MODERN_MISC)
		.build();

	private static RetroNpcData.Builder mountedTerrorbird(int attack, int... parts)
	{
		return RetroNpcData.builder()
			.category(RetroNpcCategory.TERRORBIRDS)
			.retroModelIds(parts)
			.idleAnimationId(AnimationID.TERRORBIRD_MOUNTED_READY)
			.walkAnimationId(AnimationID.TERRORBIRD_MOUNTED_WALK)
			.attackAnimationId(attack)
			.defendAnimationId(AnimationID.TERRORBIRD_MOUNTED_BLOCK)
			.deathAnimationId(AnimationID.TERRORBIRD_MOUNTED_DEATH)
			.miscAnimationId(AnimationID.TERRORBIRD_MOUNTED_READY)
			.modernAttackAnims(MOUNTED_TERRORBIRD_MODERN_ATTACKS)
			.modernDefendAnims(MOUNTED_TERRORBIRD_MODERN_DEFENDS)
			.modernDeathAnims(MOUNTED_TERRORBIRD_MODERN_DEATHS)
			.modernMiscAnims(MOUNTED_TERRORBIRD_MODERN_MISC);
	}

	// Def 137
	public static final RetroNpcData TERRORBIRD_MOUNTED =
		mountedTerrorbird(AnimationID.TERRORBIRD_MOUNTED_ATTACK, 3012).build();

	// Def 138, the spear
	public static final RetroNpcData TERRORBIRD_MOUNTED_SPEAR =
		mountedTerrorbird(AnimationID.TERRORBIRD_MOUNTED_ATTACK_SPEAR, 3013).build();

	// Dec-2006 def 4570, its first form: chick 17161 and rider 17160 on the 2005 mounted clips
	public static final RetroNpcData TERRORCHICK_MOUNTED =
		mountedTerrorbird(AnimationID.TERRORBIRD_MOUNTED_ATTACK, 17161, 17160).build();

	// Every 2005 werewolf is mesh 3557 on clips 1079-1083, and the live cache still poses it the
	// same; nothing live wears it. The live werewolves play the WEREWOLF_UPDATE_* set
	private static final int WEREWOLF_BODY = 3557;
	public static final Set<Integer> WEREWOLF_MODERN_ATTACKS = Set.of(AnimationID.WEREWOLF_UPDATE_ATTACK);
	public static final Set<Integer> WEREWOLF_MODERN_DEFENDS = Set.of(AnimationID.WEREWOLF_UPDATE_DEFEND);
	public static final Set<Integer> WEREWOLF_MODERN_DEATHS = Set.of(AnimationID.WEREWOLF_UPDATE_DEATH);
	public static final Set<Integer> WEREWOLF_MODERN_MISC = Set.of(
		AnimationID.WEREWOLF_UPDATE_READY, AnimationID.WEREWOLF_UPDATE_READY_EXTRA,
		AnimationID.WEREWOLF_UPDATE_WALK, AnimationID.WEREWOLF_UPDATE_ON_THRONE,
		AnimationID.WEREWOLF_UPDATE_TRANSFORM_WEREWOLF, AnimationID.WEREWOLF_UPDATE_WALK_WITH_HUMAN,
		AnimationID.WEREWOLF_UPDATE_READY_WITH_HUMAN, AnimationID.WEREWOLF_UPDATE_READY_WITH_STICK,
		AnimationID.WEREWOLF_UPDATE_THROW_STICK, AnimationID.WEREWOLF_UPDATE_WALK_WITH_STICK,
		AnimationID.WEREWOLF_UPDATE_READY_TRAINER_EXTRA, AnimationID.WEREWOLF_UPDATE_TRANSFORM_HUMAN
	);

	private static RetroNpcData.Builder werewolf(short[] find, short[] replace)
	{
		return RetroNpcData.builder()
			.category(RetroNpcCategory.WEREWOLVES)
			.retroModelIds(new int[]{WEREWOLF_BODY})
			.idleAnimationId(AnimationID.WEREWOLF_READY)
			.walkAnimationId(AnimationID.WEREWOLF_WALK)
			.attackAnimationId(AnimationID.WEREWOLF_ATTACK)
			.defendAnimationId(AnimationID.WEREWOLF_BLOCK)
			.deathAnimationId(AnimationID.WEREWOLF_DEATH)
			.miscAnimationId(AnimationID.WEREWOLF_READY)
			.modernAttackAnims(WEREWOLF_MODERN_ATTACKS)
			.modernDefendAnims(WEREWOLF_MODERN_DEFENDS)
			.modernDeathAnims(WEREWOLF_MODERN_DEATHS)
			.modernMiscAnims(WEREWOLF_MODERN_MISC)
			.recolors(find, replace);
	}

	// Defs 1030-1035, named by the shirt (8741): three Wolfmen, then three Wolfwomen
	public static final RetroNpcData WOLFMAN_RED = werewolf(
		new short[]{25238, 8741, 6798, 4634},
		new short[]{41, 916, 280, 280}).build();
	public static final RetroNpcData WOLFMAN_BLUE = werewolf(
		new short[]{25238, 8741, 6798, 4634},
		new short[]{-22328, -31858, 10153, 10153}).build();
	public static final RetroNpcData WOLFMAN_GREEN = werewolf(
		new short[]{25238, 8741, -22464, 4634},
		new short[]{5921, 16704, 4550, 6798}).build();
	public static final RetroNpcData WOLFWOMAN_PURPLE = werewolf(
		new short[]{25238, 8741, -22464, 6798, 4634},
		new short[]{10508, -10342, 4550, -5354, 20}).build();
	public static final RetroNpcData WOLFWOMAN_YELLOW = werewolf(
		new short[]{25238, 8741, -22464, 6798, 4634},
		new short[]{553, 8125, 4550, 5921, 5921}).build();
	public static final RetroNpcData WOLFWOMAN_RED = werewolf(
		new short[]{8741, 6024, 10138, 5532, -22464, 4634},
		new short[]{920, 8, 8, 8, 8, 6852}).build();

	// The God Wars Dungeon pair post-date 2005, so they keep their live size
	public static final RetroNpcData WOLFMAN_GREEN_GODWARS = WOLFMAN_GREEN.withScale(150, 150);
	public static final RetroNpcData WOLFMAN_BLUE_GODWARS = WOLFMAN_BLUE.withScale(150, 150);

	// Def 1665, the guard on the agility course trapdoor
	public static final RetroNpcData WEREWOLF_GUARD = werewolf(
		new short[]{4634, 25238, 8741, 4550, 908},
		new short[]{7704, 12818, 12574, 7469, 13194}).chathead(5188).build();

	// In case a citizen plays the live transform before it changes id
	public static final Set<Integer> CANIFIS_MODERN_MISC = Set.of(
		AnimationID.WEREWOLF_UPDATE_TRANSFORM_WEREWOLF, AnimationID.WEREWOLF_UPDATE_TRANSFORM_HUMAN);

	/** The human forms in Canifis: Feb-2005 kit, the Man and Woman six ids below each wolf. */
	private static RetroNpcData.Builder canifisCitizen(int[] parts, short[] find, short[] replace)
	{
		return RetroNpcData.builder()
			.category(RetroNpcCategory.CANIFIS_CITIZENS)
			.retroModelIds(parts)
			.idleAnimationId(AnimationID.HUMAN_READY)
			.walkAnimationId(AnimationID.HUMAN_WALK_F)
			.attackAnimationId(AnimationID.HUMAN_UNARMEDPUNCH)
			.defendAnimationId(AnimationID.HUMAN_UNARMEDBLOCK)
			.deathAnimationId(AnimationID.HUMAN_DEATH)
			.miscAnimationId(AnimationID.HUMAN_TRANSFORM)
			.modernMiscAnims(CANIFIS_MODERN_MISC)
			.recolors(find, replace);
	}

	// Defs 1024-1029
	public static final RetroNpcData CANIFIS_MAN_RED = canifisCitizen(
		new int[]{217, 246, 292, 151, 176, 254, 181},
		new short[]{25238, 8741, 6798},
		new short[]{41, 916, 280}).chathead(55, 3483).build();
	public static final RetroNpcData CANIFIS_MAN_BLUE = canifisCitizen(
		new int[]{217, 246, 292, 170, 176, 267, 181},
		new short[]{25238, 8741, 6798},
		new short[]{-22328, -31858, 10153}).chathead(55, 3483).build();
	public static final RetroNpcData CANIFIS_MAN_GREEN = canifisCitizen(
		new int[]{235, 248, 292, 151, 176, 254, 181},
		new short[]{25238, 8741, -22464, 6798},
		new short[]{5921, 16704, 4550, 6798}).chathead(67, 3483).build();
	public static final RetroNpcData CANIFIS_WOMAN_PURPLE = canifisCitizen(
		new int[]{390, 456, 332, 353, 421, 358},
		new short[]{25238, 8741, -22464, 6798},
		new short[]{10508, -10342, 4550, 20}).chathead(113, 3484).build();
	public static final RetroNpcData CANIFIS_WOMAN_YELLOW = canifisCitizen(
		new int[]{378, 471, 332, 353, 431, 358},
		new short[]{25238, 8741, -22464, 6798},
		new short[]{553, 8125, 4550, 5921}).chathead(103, 3484).build();
	public static final RetroNpcData CANIFIS_WOMAN_RED = canifisCitizen(
		new int[]{393, 456, 351, 356, 435, 414},
		new short[]{8741, 6024, 10138, 5532, -22464, 6798},
		new short[]{920, 8, 8, 8, 8, 6852}).chathead(115, 131, 3484).build();

	// Every 2005 wolf is mesh 2937, and the dogs, fox and jackal share its rig. The meshes and
	// clips 74-78 survive in the live cache unchanged. Recolours and scales are the old defs
	private static final int WOLF_BODY = 2937;
	private static final int GUARD_DOG_BODY = 2936;
	private static final int WILD_DOG_BODY = 4983;
	private static final short WOLF_FUR = 61;
	private static final short WOLF_SHADE = 90;

	private static RetroNpcData.Builder canine(RetroNpcCategory category, int... parts)
	{
		return RetroNpcData.builder()
			.category(category)
			.retroModelIds(parts)
			.idleAnimationId(AnimationID.DOG_READY)
			.walkAnimationId(AnimationID.DOG_WALK)
			.attackAnimationId(AnimationID.DOG_ATTACK)
			.defendAnimationId(AnimationID.DOG_BLOCK)
			.deathAnimationId(AnimationID.DOG_DEATH)
			.miscAnimationId(AnimationID.DOG_READY)
			.modernAttackAnims(WOLF_MODERN_ATTACKS)
			.modernDefendAnims(WOLF_MODERN_DEFENDS)
			.modernDeathAnims(WOLF_MODERN_DEATHS)
			.modernMiscAnims(WOLF_MODERN_MISC);
	}

	private static RetroNpcData.Builder wolf(int fur, int shade)
	{
		return canine(RetroNpcCategory.WOLVES, WOLF_BODY)
			.recolors(new short[]{WOLF_FUR, WOLF_SHADE}, new short[]{(short) fur, (short) shade});
	}

	// The 2005 defs list 61 to 127 twice and leave 90 alone
	private static RetroNpcData.Builder whiteWolf()
	{
		return canine(RetroNpcCategory.WOLVES, WOLF_BODY).recolors(new short[]{WOLF_FUR}, new short[]{127});
	}

	// Def 95. Dec-2006 defs 4413 and 4414, the Stronghold wolves, are the same look
	public static final RetroNpcData WOLF = canine(RetroNpcCategory.WOLVES, WOLF_BODY).build();

	// Def 142, the level 25 pack wolf; the White wolves, defs 96 and 97, are the same look
	public static final RetroNpcData WOLF_WHITE = whiteWolf().build();

	// Def 1330
	public static final RetroNpcData WOLF_FREMENNIK = wolf(3239, 3247).build();

	// Def 141. Live draws the white Dire Wolf of Gwenith as the Big Wolf too
	public static final RetroNpcData BIG_WOLF = whiteWolf().scaleXZ(170).scaleY(170).build();

	// Def 143
	public static final RetroNpcData JUNGLE_WOLF = wolf(10145, 8751).build();

	// Def 839
	public static final RetroNpcData DESERT_WOLF = wolf(8633, 8633).build();

	// Def 1198
	public static final RetroNpcData DIRE_WOLF = wolf(16, 28).scaleXZ(170).scaleY(130).build();

	// No 2005 defs: def 1198 at the live sizes
	public static final RetroNpcData DIRE_WOLF_MINION = wolf(16, 28).scaleXZ(150).scaleY(110).build();
	public static final RetroNpcData DIRE_WOLF_ALPHA = wolf(16, 28).scaleXZ(200).scaleY(152).build();

	// Def 1558
	public static final RetroNpcData ICE_WOLF = wolf(90, 111).build();

	// Def 1559, and Nov-2005 def 1952
	public static final RetroNpcData ICE_WOLF_SMALL = wolf(90, 111).scaleXZ(110).scaleY(110).build();

	// Nov-2005 defs 1951 and 1953-1956, paired with the live pack by id order
	public static final RetroNpcData ICE_WOLF_PALE = wolf(90, 82).build();
	public static final RetroNpcData ICE_WOLF_PALE_LARGE = wolf(90, 82).scaleXZ(150).scaleY(150).build();
	public static final RetroNpcData ICE_WOLF_LARGE = wolf(90, 111).scaleXZ(160).scaleY(160).build();
	public static final RetroNpcData ICE_WOLF_LONG = wolf(90, 111).scaleXZ(145).scaleY(140).build();

	private static RetroNpcData.Builder caveBug(int scale)
	{
		return RetroNpcData.builder()
			.category(RetroNpcCategory.CAVE_BUGS)
			.assetKeyBase(RetroAssetBundle.NOV_HUMAN_KEY_BASE)
			.retroModelIds(new int[]{5780})
			.idleAnimationId(AnimationID.MONALISK_CAVE_BUG_READY)
			.walkAnimationId(AnimationID.MONALISK_CAVE_BUG_WALK)
			.attackAnimationId(AnimationID.MONALISK_CAVE_BUG_ATTACK)
			.defendAnimationId(AnimationID.MONALISK_CAVE_BUG_DEFEND)
			.deathAnimationId(AnimationID.MONALISK_MINI_CAVE_BUG_DEATH)
			.miscAnimationId(AnimationID.MONALISK_CAVE_BUG_READY)
			.scaleXZ(scale)
			.scaleY(scale)
			.recolors(new short[]{1585, 431, 551, 8088}, new short[]{1699, 4766, 545, 7062})
			.modernAttackAnims(CAVE_BUG_MODERN_ATTACKS)
			.modernDefendAnims(CAVE_BUG_MODERN_DEFENDS)
			.modernDeathAnims(CAVE_BUG_MODERN_DEATHS);
	}

	// Nov-2005 def 1832
	public static final RetroNpcData CAVE_BUG = caveBug(128).build();

	// No 2005 def: def 1832 at the live giant's size
	public static final RetroNpcData GIANT_CAVE_BUG = caveBug(250).build();

	// Body, claws, eyes and head accent of the Temple guardian mesh
	private static final short[] DARK_BEAST_COLOR_SLOTS = {7070, 10363, 127, 912};

	private static RetroNpcData.Builder darkBeast(short[] colors, int scale)
	{
		return RetroNpcData.builder()
			.category(RetroNpcCategory.DARK_BEASTS)
			.assetKeyBase(RetroAssetBundle.NOV_HUMAN_KEY_BASE)
			.retroModelIds(new int[]{2934})
			.idleAnimationId(AnimationID.DM_READY)
			.walkAnimationId(AnimationID.DM_WALK)
			.attackAnimationId(AnimationID.DM_ATTACK)
			.defendAnimationId(AnimationID.DM_BLOCK)
			.deathAnimationId(AnimationID.DM_DEATH)
			.miscAnimationId(AnimationID.DM_READY)
			.scaleXZ(scale)
			.scaleY(scale)
			.recolors(DARK_BEAST_COLOR_SLOTS, colors)
			.modernAttackAnims(DARK_BEAST_MODERN_ATTACKS)
			.modernDefendAnims(DARK_BEAST_MODERN_DEFENDS)
			.modernDeathAnims(DARK_BEAST_MODERN_DEATHS);
	}

	// Nov-2005 def 2783
	public static final RetroNpcData DARK_BEAST = darkBeast(new short[]{7062, 5392, 5392, 939}, 165).build();

	// No 2005 defs: def 2783 in the live colours, at the live models' heights
	public static final RetroNpcData CRYSTALLINE_DARK_BEAST =
		darkBeast(new short[]{31393, 32200, 29526, 29526}, 185).build();
	public static final RetroNpcData CORRUPTED_DARK_BEAST = darkBeast(new short[]{274, 712, 945, 945}, 185).build();
	public static final RetroNpcData NIGHT_BEAST =
		darkBeast(new short[]{-22386, -32463, 31661, 31661}, 240).build();

	// Def 98
	public static final RetroNpcData DOG = canine(RetroNpcCategory.DOGS, 2935).build();

	// Defs 99 and 821
	public static final RetroNpcData GUARD_DOG = canine(RetroNpcCategory.DOGS, GUARD_DOG_BODY).build();

	// Dec-2006 def 3582: the guard dog repainted, with collar 14106
	public static final RetroNpcData GUARD_DOG_POH = canine(RetroNpcCategory.DOGS, GUARD_DOG_BODY, 14106)
		.recolors(new short[]{45, 16, 8, 9137}, new short[]{5272, 5392, 3594, 5272})
		.build();

	// Def 1593
	public static final RetroNpcData WILD_DOG = canine(RetroNpcCategory.DOGS, WILD_DOG_BODY)
		.recolors(new short[]{5547, 6461}, new short[]{28, 28})
		.build();

	// Def 1594
	public static final RetroNpcData WILD_DOG_SPIKED = canine(RetroNpcCategory.DOGS, 4984)
		.recolors(new short[]{5547, 6461}, new short[]{7704, 7465})
		.build();

	// Nov-2005 def 1976
	public static final RetroNpcData SHADOW_HOUND = canine(RetroNpcCategory.DOGS, WILD_DOG_BODY)
		.recolors(new short[]{5547, 6461, 127}, new short[]{8070, 268, 9408})
		.build();

	// Nov-2005 def 1994
	public static final RetroNpcData JACKAL = canine(RetroNpcCategory.DOGS, 6503).build();

	// Def 1319
	public static final RetroNpcData FOX = canine(RetroNpcCategory.DOGS, 4397).scaleXZ(100).scaleY(100).build();

	// Every 2005 Kalphite mesh is gone from the live cache, so the whole family is bundle-only. The
	// opcode 40 pairs and the scales are the 2005 definitions; npc-mappings.json has no Kalphite
	// row to graft from
	private static final short KALPHITE_SHELL = 10659;
	private static final short KALPHITE_UNDERSIDE = 22412;

	private static RetroNpcData.Builder kalphite(int mesh, int scale, int idle, int walk,
		int attack, int defend, int death, Set<Integer> attacks, Set<Integer> defends, Set<Integer> deaths)
	{
		RetroNpcData.Builder builder = RetroNpcData.builder()
			.category(RetroNpcCategory.KALPHITES)
			.retroModelIds(new int[]{mesh})
			.idleAnimationId(idle)
			.walkAnimationId(walk)
			.attackAnimationId(attack)
			.defendAnimationId(defend)
			.deathAnimationId(death)
			.miscAnimationId(idle)
			.scaleXZ(scale)
			.scaleY(scale)
			.modernDefendAnims(defends)
			.modernDeathAnims(deaths);

		// Each attack keeps its own clip rather than collapsing onto attackAnimationId. The Queen is
		// a boss, so the swap stays one to one and tells apart exactly the attacks live does
		for (int modern : attacks)
		{
			builder.attackAnimationOverride(modern, modern);
		}
		return builder;
	}

	private static RetroNpcData.Builder groundKalphite(int mesh, int scale, int idle, int walk,
		int attack, int defend, int death)
	{
		return kalphite(mesh, scale, idle, walk, attack, defend, death,
			KALPHITE_MODERN_ATTACKS, KALPHITE_MODERN_DEFENDS, KALPHITE_MODERN_DEATHS);
	}

	// Def 1153
	public static final RetroNpcData KALPHITE_WORKER = groundKalphite(3852, 128,
		AnimationID.KALPHITE_UPDATE_READY, AnimationID.KALPHITE_UPDATE_WALK,
		AnimationID.KALPHITE_UPDATE_JAWS_ATTACK, AnimationID.KALPHITE_UPDATE_DEFEND,
		AnimationID.KALPHITE_UPDATE_DEATH)
		.recolors(new short[]{KALPHITE_SHELL, KALPHITE_UNDERSIDE}, new short[]{20364, 11160})
		.build();

	// Def 1154. The live lair Soldier's model 24595 is the POH Soldier's 24593 moved 71 back, so
	// it stands half a tile off its footprint's centre; the 2005 mesh is centred and follows it
	public static final RetroNpcData KALPHITE_SOLDIER = groundKalphite(3851, 172,
		AnimationID.KALPHITE_UPDATE_READY, AnimationID.KALPHITE_UPDATE_WALK,
		AnimationID.KALPHITE_UPDATE_JAWS_ATTACK, AnimationID.KALPHITE_UPDATE_DEFEND,
		AnimationID.KALPHITE_UPDATE_DEATH)
		.recolors(new short[]{KALPHITE_SHELL, KALPHITE_UNDERSIDE}, new short[]{26506, 10894})
		.offsetZ(-71)
		.build();

	// The POH composition draws the centred 24593 at 172, a third bigger than the lair Soldier, so
	// the 2005 mesh takes that 172 on top of its own: 172 * 172 / 128
	public static final RetroNpcData KALPHITE_SOLDIER_POH = groundKalphite(3851, 231,
		AnimationID.KALPHITE_UPDATE_READY, AnimationID.KALPHITE_UPDATE_WALK,
		AnimationID.KALPHITE_UPDATE_JAWS_ATTACK, AnimationID.KALPHITE_UPDATE_DEFEND,
		AnimationID.KALPHITE_UPDATE_DEATH)
		.recolors(new short[]{KALPHITE_SHELL, KALPHITE_UNDERSIDE}, new short[]{26506, 10894})
		.build();

	// Def 1155. The live gamevals call it a lord
	public static final RetroNpcData KALPHITE_GUARDIAN = groundKalphite(3849, 256,
		AnimationID.KALPHITE_UPDATE_LORD_READY, AnimationID.KALPHITE_UPDATE_LORD_WALK,
		AnimationID.KALPHITE_UPDATE_CLAW_LORD_ATTACK, AnimationID.KALPHITE_UPDATE_DEFEND,
		AnimationID.KALPHITE_UPDATE_LORD_DEATH)
		.recolors(new short[]{KALPHITE_SHELL}, new short[]{27528})
		.build();

	// Def 1161: the worker's mesh at a quarter size
	public static final RetroNpcData KALPHITE_LARVA = groundKalphite(3852, 32,
		AnimationID.KALPHITE_UPDATE_READY, AnimationID.KALPHITE_UPDATE_LARVAE_WALK,
		AnimationID.KALPHITE_UPDATE_LARVAE_JAWS_ATTACK, AnimationID.KALPHITE_UPDATE_DEFEND,
		AnimationID.KALPHITE_UPDATE_LARVAE_DEATH)
		.recolors(new short[]{KALPHITE_SHELL, KALPHITE_UNDERSIDE}, new short[]{11596, 17102})
		.build();

	// Def 1158. Mesh 3850 rides the same 2005 rig as the rest of the ground family
	public static final RetroNpcData KALPHITE_QUEEN_CRAWLING = groundKalphite(3850, 128,
		AnimationID.KALPHITE_UPDATE_QUEEN_READY, AnimationID.KALPHITE_UPDATE_QUEEN_WALK,
		AnimationID.KALPHITE_UPDATE_QUEEN_JAWS_ATTACK, AnimationID.KALPHITE_UPDATE_QUEEN_DEFEND,
		AnimationID.KALPHITE_UPDATE_QUEEN_DEATH)
		.build();

	// Def 1160, on a 2005 rig of its own. The transform from the crawling form arrives as an
	// NpcChanged, which processNpc rebuilds onto this
	public static final RetroNpcData KALPHITE_QUEEN_AIRBORNE = kalphite(3854, 256,
		AnimationID.KALPHITE_UPDATE_FLYING_QUEEN_READY_WALK, AnimationID.KALPHITE_UPDATE_FLYING_QUEEN_READY_WALK,
		AnimationID.KALPHITE_UPDATE_FLYING_QUEEN_STINGER_ATTACK, AnimationID.KALPHITE_UPDATE_FLYING_QUEEN_DEFEND,
		AnimationID.KALPHITE_UPDATE_FLYING_QUEEN_DEATH,
		KALPHITE_FLYING_QUEEN_MODERN_ATTACKS, KALPHITE_FLYING_QUEEN_MODERN_DEFENDS,
		KALPHITE_FLYING_QUEEN_MODERN_DEATHS)
		.build();

	/**
	 * Populates mappings from the bundled npc-mappings.json entries (generated
	 * from the 2005 cache by the dev-only NpcMappingGenerator tool), while
	 * preserving explicit static archetype overrides and modern OSRS ID mappings.
	 */
	public static void load(List<RetroNpcMappingEntry> entries)
	{
		ID_MAPPINGS.clear();
		NAME_MAPPINGS.clear();

		// 1. Register base static archetype overrides and modern OSRS ID mappings
		registerStaticOverrides();

		if (entries == null)
		{
			return;
		}

		// 2. Populate mappings from the generated 2005 cache entries
		Map<String, RetroNpcMappingEntry> byName = new HashMap<>();
		for (RetroNpcMappingEntry entry : entries)
		{
			if (entry == null || entry.getName() == null || entry.getName().isEmpty()
				|| entry.getCategory() == null
				|| entry.getModelIds() == null || entry.getModelIds().length == 0)
			{
				continue;
			}

			String nameLower = entry.getName().toLowerCase(Locale.ROOT).trim();
			byName.put(nameLower, entry);
			NAME_MAPPINGS.putIfAbsent(nameLower, createMappingData(entry));
		}

		// 3. Hand the static archetypes the recolor pairs and resize from their JSON rows
		applyCacheDefinitions(byName);

		// 4. Derive the equipment variants, after the recolors so they inherit them
		applyWeaponVariants();
	}

	/**
	 * Re-points the guards who carry something other than the sword at a kit that shows it.
	 *
	 * <p>Runs last, and derives from whatever is registered rather than from the archetype
	 * constant, because {@link #applyCacheDefinitions} has by then replaced that instance with a
	 * recolored copy. Deriving from the constant instead would hand the axe guard the kit in
	 * a townsperson's colors.
	 */
	private static void applyWeaponVariants()
	{
		for (int axeGuard : new int[]{NpcID.FAI_FALADOR_GUARD3, NpcID.FAI_FALADOR_GUARD3_F})
		{
			RetroNpcData guard = ID_MAPPINGS.get(axeGuard);
			if (guard != null)
			{
				ID_MAPPINGS.put(axeGuard, guard.withModelIds(GUARD_AXE_PARTS));
			}
		}
		ID_MAPPINGS.put(NpcID.FAI_FALADOR_GUARD4_F,
			GUARD_DEFAULT.withModelIds(BOW_GUARD_LIVE_PARTS));
	}

	/**
	 * Grafts what only the 2005 definition knows - the recolor pairs, the resize and the dialogue
	 * head - onto the static archetypes.
	 *
	 * <p>An archetype wins over the generated JSON row for a name, which is what keeps hand-checked
	 * combat animations and model ids in place. But the row is the only source of these two, and the
	 * archetypes are constructed before any cache is read, so the two are recombined here instead.
	 * Without the pairs a black demon renders in greater demon colors - both are mesh 2942, and the
	 * pairs are the only thing that separates them. Without the resize a greater demon renders at
	 * full size where 2005 asked for 110/128ths of it.
	 *
	 * <p>The recolors are scoped by {@link #categoryUsesRecolors}, for the same reason
	 * {@code createMappingData} scopes them: guards, goblins all carry opcode
	 * 40 data too, and the generator keeps only the lowest-id row per name, so forwarding wholesale
	 * would repaint a whole category in one arbitrary variant's colors. The resize needs no such
	 * scoping - it is one number per row rather than a palette - but it is only taken where the
	 * archetype asked for no resize at all, so a hand-corrected size is never overwritten.
	 */
	private static void applyCacheDefinitions(Map<String, RetroNpcMappingEntry> byName)
	{
		for (Map.Entry<String, RetroNpcData> mapping : new ArrayList<>(NAME_MAPPINGS.entrySet()))
		{
			RetroNpcData data = mapping.getValue();
			RetroNpcMappingEntry entry = data == null ? null : byName.get(mapping.getKey());
			if (entry == null)
			{
				continue;
			}

			RetroNpcData updated = data;

			if (categoryUsesRecolors(data.getCategory()) && !data.hasRecolors()
				&& entry.getOriginalColors() != null && entry.getReplacementColors() != null)
			{
				updated = updated.withRecolors(entry.getOriginalColors(), entry.getReplacementColors());
			}

			if (data.getScaleXZ() == 128 && data.getScaleY() == 128
				&& (entry.getScaleXZ() != 128 || entry.getScaleY() != 128))
			{
				updated = updated.withScale(entry.getScaleXZ(), entry.getScaleY());
			}

			// The head is the definition's own, like the resize, and only fills a gap: an archetype
			// that names a head keeps it
			if (!data.hasChathead() && entry.getChatheadModelIds() != null)
			{
				updated = updated.withChathead(entry.getChatheadModelIds());
			}

			if (updated == data)
			{
				continue;
			}

			NAME_MAPPINGS.put(mapping.getKey(), updated);

			// Both maps hold the same instance, so every id registered against the archetype has to
			// be pointed at the replacement too
			for (Map.Entry<Integer, RetroNpcData> idMapping : ID_MAPPINGS.entrySet())
			{
				if (idMapping.getValue() == data)
				{
					idMapping.setValue(updated);
				}
			}
		}
	}

	/**
	 * Whether a category can only be drawn from injected geometry.
	 *
	 * <p>These are the categories with no usable 2005 asset left at their model ids: the ids still
	 * resolve, but to unrelated geometry - statues and skulls for the dragons and demons, and for
	 * the giant family a head and two props that belong to something else entirely. So the
	 * cache-backed path must not run for them even as a fallback. Without this a bundle that failed
	 * to load would not disable them, it would draw them wrong.
	 *
	 * <p>Hill giants are deliberately absent: their body survives, and the Jogre head stands in for
	 * the head that does not, so they have a real cache-backed render to fall back to.
	 */
	public static boolean requiresInjectedGeometry(RetroNpcCategory category)
	{
		return category != null && category.requiresInjectedGeometry();
	}

	/**
	 * Whether a category is drawn from injected geometry when the pipeline is on.
	 *
	 * <p>Wider than {@link #requiresInjectedGeometry} by exactly one category: hill giants have a
	 * cache-backed render to fall back to, but the bundle carries their real 2005 head, so they are
	 * better injected when it is available.
	 *
	 * <p>The point of asking the category rather than asking the bundle what it holds is the
	 * skeleton. Mesh 2944 is bundled as the skinner's test subject, so "is this mesh in the bundle"
	 * would answer yes for it and route unarmed skeletons through the injected path - where the
	 * bundle carries only its idle and walk clips, leaving it standing in its idle while it attacks
	 * and while it dies. Nothing that is bundled to be measured should be drawn from the bundle.
	 */
	public static boolean usesInjectedGeometry(RetroNpcCategory category)
	{
		return category != null && category.usesInjectedGeometry();
	}

	/**
	 * Whether a category's retro mesh needs the 2005 recolor pairs to look right.
	 *
	 * <p>What these have in common is that one mesh has to serve several NPCs, so the palette is
	 * the only thing telling them apart - the dragons are a greyscale ramp, black and greater
	 * demons are the same mesh, and the chicken and the undead chicken are both 2849. Recoloring is
	 * structural for them rather than cosmetic. Every other category is left alone on purpose.
	 */
	private static boolean categoryUsesRecolors(RetroNpcCategory category)
	{
		return category != null && category.usesDefinitionRecolors();
	}

	private static void registerMapping(RetroNpcData data, int... npcIds)
	{
		for (int id : npcIds)
		{
			ID_MAPPINGS.put(id, data);
		}
	}

	private static void registerStaticOverrides()
	{
		// Lesser Demons
		NAME_MAPPINGS.put("lesser demon", LESSER_DEMON_DEFAULT);
		registerMapping(LESSER_DEMON_DEFAULT,
			NpcID.LESSER_DEMON, NpcID.LESSER_DEMON2, NpcID.LESSER_DEMON3, NpcID.LESSER_DEMON4, NpcID.LESSER_DEMON5,
			NpcID.DRAGONSLAYER_DEMON, NpcID.KOUREND_LESSER_DEMON1, NpcID.KOUREND_LESSER_DEMON2,
			NpcID.LESSER_DEMON_SLAYERCAVE_1, NpcID.LESSER_DEMON_SLAYERCAVE_2, NpcID.LESSER_DEMON_SLAYERCAVE_3,
			NpcID.WILD_CAVE_LESSER_DEMON, NpcID.WILD_CAVE_LESSER_DEMON2, NpcID.WILD_CAVE_LESSER_DEMON3,
			NpcID.DT2_SCAR_MAZE_MAGE_DEMON_NORMAL, NpcID.DT2_SCAR_MAZE_MELEE_DEMON_NORMAL,
			NpcID.DT2_SCAR_MAZE_RANGED_DEMON_NORMAL, NpcID.DT2_SCAR_LESSER_DEMON_1
		);

		// Greater Demons
		NAME_MAPPINGS.put("greater demon", GREATER_DEMON_DEFAULT);
		registerMapping(GREATER_DEMON_DEFAULT,
			NpcID.GREATER_DEMON, NpcID.GREATER_DEMON2, NpcID.GREATER_DEMON3, NpcID.GREATER_DEMON4, NpcID.GREATER_DEMON5,
			NpcID.GREATER_DEMON_STRONGHOLDCAVE_1, NpcID.GREATER_DEMON_STRONGHOLDCAVE_2, NpcID.GREATER_DEMON_STRONGHOLDCAVE_3,
			NpcID.KOUREND_GREATER_DEMON1, NpcID.KOUREND_GREATER_DEMON2, NpcID.KOUREND_GREATER_DEMON3,
			NpcID.WILD_CAVE_GREATER_DEMON, NpcID.WILD_CAVE_GREATER_DEMON2, NpcID.WILD_CAVE_GREATER_DEMON3,
			NpcID.DT2_SCAR_GREATER_DEMON_1
		);

		// Black Demons
		NAME_MAPPINGS.put("black demon", BLACK_DEMON_DEFAULT);
		registerMapping(BLACK_DEMON_DEFAULT,
			NpcID.BLACK_DEMON, NpcID.BLACK_DEMON2, NpcID.BLACK_DEMON3, NpcID.BLACK_DEMON4, NpcID.BLACK_DEMON5,
			NpcID.BLACK_DEMON_STRONGHOLDCAVE_1, NpcID.BLACK_DEMON_STRONGHOLDCAVE_2, NpcID.BLACK_DEMON_STRONGHOLDCAVE_3,
			NpcID.BLACK_DEMON_STRONGHOLDCAVE_4, NpcID.BLACK_DEMON_STRONGHOLDCAVE_5,
			NpcID.GRANDTREE_BLACKDEMON, NpcID.NZONE_GRANDTREE_BLACKDEMON_HARD, NpcID.NZONE_GRANDTREE_BLACKDEMON_NORMAL,
			NpcID.KOUREND_BLACK_DEMON_1, NpcID.KOUREND_BLACK_DEMON_2,
			NpcID.WILD_CAVE_BLACK_DEMON, NpcID.WILD_CAVE_BLACK_DEMON2, NpcID.WILD_CAVE_BLACK_DEMON3,
			NpcID.DT2_SCAR_BLACK_DEMON_1
		);

		// Jungle Demon and Agrith Naar, by id only
		registerMapping(JUNGLE_DEMON, NpcID.MM_DEMON, NpcID.NZONE_MM_DEMON_HARD, NpcID.NZONE_MM_DEMON_NORMAL);
		registerMapping(AGRITH_NAAR, NpcID.AGRITH_NAAR, NpcID.NZONE_AGRITH_NAAR_HARD, NpcID.NZONE_AGRITH_NAAR_NORMAL);

		// Imps
		NAME_MAPPINGS.put("imp", IMP_DEFAULT);
		registerMapping(IMP_DEFAULT, NpcID.IMP, NpcID.GODWARS_ANCIENT_IMP, NpcID.CASTLEWARS_IMP);

		// Baby Dragons. All four modern colors share retro mesh 2998 and differ only by recolor.
		// Registered by id as well as name so a renamed or newly added variant still resolves.
		NAME_MAPPINGS.put("baby blue dragon", BABY_BLUE_DRAGON);
		registerMapping(BABY_BLUE_DRAGON,
			NpcID.BABYBLUEDRAGON, NpcID.BABYBLUEDRAGON2, NpcID.BABYBLUEDRAGON3,
			NpcID.BABY_BLUE_DRAGON_TAPOYAUIK_1, NpcID.BABY_BLUE_DRAGON_TAPOYAUIK_2
		);

		NAME_MAPPINGS.put("baby red dragon", BABY_RED_DRAGON);
		registerMapping(BABY_RED_DRAGON,
			NpcID.POH_BABYREDDRAGON,
			NpcID.BABYREDDRAGON, NpcID.BABYREDDRAGON2, NpcID.BABYREDDRAGON3
		);

		NAME_MAPPINGS.put("baby green dragon", BABY_GREEN_DRAGON);
		registerMapping(BABY_GREEN_DRAGON,
			NpcID.BABYGREENDRAGON1, NpcID.BABYGREENDRAGON2, NpcID.BABYGREENDRAGON3
		);

		NAME_MAPPINGS.put("baby black dragon", BABY_BLACK_DRAGON);
		registerMapping(BABY_BLACK_DRAGON,
			NpcID.CHICKENQUEST_BABY_BLACK_DRAGON, NpcID.BABY_BLACK_DRAGON_STRONGHOLDCAVE,
			NpcID.BABY_BLACK_DRAGON_NOHUNT
		);

		// The metallic dragons past steel, by name
		NAME_MAPPINGS.put("mithril dragon", MITHRIL_DRAGON);
		NAME_MAPPINGS.put("adamant dragon", ADAMANT_DRAGON);
		NAME_MAPPINGS.put("rune dragon", RUNE_DRAGON);

		// Brutal dragons, by name like the metallic ones
		NAME_MAPPINGS.put("brutal green dragon", BRUTAL_GREEN_DRAGON);
		NAME_MAPPINGS.put("brutal blue dragon", BRUTAL_BLUE_DRAGON);
		NAME_MAPPINGS.put("brutal red dragon", BRUTAL_RED_DRAGON);
		NAME_MAPPINGS.put("brutal black dragon", BRUTAL_BLACK_DRAGON);

		// The look is chosen in get(...)
		registerMapping(FROST_DRAGON_VARIANT_1, NpcID.FROST_DRAGON);
		registerMapping(LAVA_DRAGON, NpcID.LAVA_DRAGON, NpcID.LAVA_DRAGON2, NpcID.LAVA_DRAGON3);

		NAME_MAPPINGS.put("skeleton", SKELETON_UNARMED);
		registerMapping(SKELETON_UNARMED,
			NpcID.SKELETON_UNARMED, NpcID.SKELETON_UNARMED2, NpcID.SKELETON_UNARMED3,
				NpcID.SKELETON_UNARMED4, NpcID.SKELETON_UNAGRESSIVE
		);
		registerMapping(SKELETON_ARMED,
				NpcID.SKELETON_ARMED, NpcID.SKELETON_ARMED2, NpcID.SKELETON_ARMED3,
				NpcID.SKELETON_ARMED4, NpcID.SKELETON_ARMED5,
				NpcID.SKELETON_UNAGRESSIVE2, NpcID.SKELETON_UNAGRESSIVE3
		);

		// Giant skeletons. GIANTSKELETON and GIANTSKELETON2 are named plain "Skeleton", so without
		// their ids the name row handed them the normal-size unarmed kit. The ones actually named
		// "Giant skeleton" are later content with no 2005 definition, and take the same giant.
		NAME_MAPPINGS.put("giant skeleton", SKELETON_GIANT);
		registerMapping(SKELETON_GIANT,
			NpcID.GIANTSKELETON, NpcID.GIANTSKELETON2,
			NpcID.SWORD_SKELETON_3, NpcID.SWORD_SKELETON_3B,
			NpcID.LOTR_GIANT_SKELETON
		);

		// Skeleton mages. LOTR_MAGE_SKELETON (Tarn's Lair) and DS2_SKELETON_MAGIC are both named plain
		// "Skeleton" while carrying mesh 21193, the mage kit, so their ids only reach this row through
		// NAME_OVERRIDDEN_IDS - see get(). The DS2 melee and ranged skeletons beside 8072 wear ordinary
		// skeleton kit and stay on the name row. Left out: WGS_UNDEAD_MAGE ("Undead Mage") has no 2005
		// counterpart.
		NAME_MAPPINGS.put("skeleton mage", SKELETON_MAGE);
		registerMapping(SKELETON_MAGE,
			NpcID.SKELETONMAGE, NpcID.UNATTACKABLE_SKELETON_MAGE,
			NpcID.SWAN_SKELETON_BATTLE, NpcID.SWAN_SKELETON_UNATTACKABLE, NpcID.SWAN_SKELETON_TRAINING,
			NpcID.LOTR_MAGE_SKELETON, NpcID.DS2_SKELETON_MAGIC
		);

		// Zombies
		NAME_MAPPINGS.put("zombie", ZOMBIE_UNARMED);
		registerMapping(ZOMBIE_UNARMED,
			NpcID.ZOMBIE_UNARMED, NpcID.ZOMBIE_UNARMED2, NpcID.ZOMBIE_UNARMED3, NpcID.ZOMBIE_UNARMED4,
			NpcID.ZOMBIE_UNARMED5, NpcID.ZOMBIE_UNARMED6, NpcID.ZOMBIE_UNARMED_CITY1, NpcID.ZOMBIE_UNARMED_CITY3,
			NpcID.ZOMBIE_UNARMED_CITY6, NpcID.ZOMBIE_UNARMED_SEWER1, NpcID.ZOMBIE_UNARMED_SEWER2,
			NpcID.ZOMBIE_UNARMED_SEWER3, NpcID.ZOMBIE_UNARMED_SEWER4,
			NpcID.ZOMBIE2, NpcID.ZOMBIE2_B, NpcID.ZOMBIE2_C
		);
		registerMapping(ZOMBIE_ARMED,
			NpcID.ZOMBIE_ARMED, NpcID.ZOMBIE_ARMED2, NpcID.ZOMBIE_ARMED3, NpcID.ZOMBIE_ARMED_CITY1,
			NpcID.ZOMBIE_ARMED_CITY3, NpcID.ZOMBIE_ARMED_SEWER1, NpcID.ZOMBIE_ARMED_SEWER2,
			NpcID.ZOMBIE_ARMED_SEWER3, NpcID.ZOMBIE_ARMED_SEWER4
		);

		// Guards
		NAME_MAPPINGS.put("guard", GUARD_DEFAULT);
		registerMapping(GUARD_DEFAULT,
			// The base rows of each family. GUARDS is id-only, so the name no longer
			// resolves and every guard has to be named here - including the _F and _VARIANT
			// derivatives below, which the name lookup used to cover.
			NpcID.GUARD1,
			// Only the melee half of the Falador family. GUARD2, GUARD4, GUARD5 and GUARD6 carry
			// a bow or crossbow - see EXCLUDED_IDS.
			NpcID.FAI_FALADOR_GUARD1, NpcID.FAI_FALADOR_GUARD3,
			NpcID.BIM_FAI_VARROCK_GUARD02, NpcID.BIM_FAI_VARROCK_GUARD02_F, NpcID.BIM_FAI_VARROCK_GUARD02_VARIANT02,
			NpcID.FAI_VARROCK_GUARD02, NpcID.FAI_VARROCK_GUARD02_VARIANT01, NpcID.FAI_VARROCK_GUARD02_VARIANT02,
			NpcID.FAI_VARROCK_GUARD02_F, NpcID.FAI_VARROCK_GUARD02_F_VARIANT01, NpcID.FAI_VARROCK_GUARD02_F_VARIANT02,
			NpcID.FAI_VARROCK_GUARD_CAPTAIN02,
			NpcID.GUARD1_VARIANT01, NpcID.GUARD1_F, NpcID.GUARD1_F_VARIANT01,
			NpcID.FAI_FALADOR_GUARD1_VARIANT01, NpcID.FAI_FALADOR_GUARD1_F, NpcID.FAI_FALADOR_GUARD1_VARIANT02,
			NpcID.FAI_FALADOR_GUARD3_F, NpcID.FAI_FALADOR_GUARD4_F,
			// Ratcatcher guards
			NpcID.RATCATCHER_STATICGUARD, NpcID.RATCATCHER_CHIEFGUARD,
			NpcID.RATCATCHER_GUARD_LEFT_FRONT, NpcID.RATCATCHER_GUARD_LEFT_MID,
			NpcID.RATCATCHER_GUARD_LEFT_BACK, NpcID.RATCATCHER_GUARD_LEFT_FULLBACK,
			NpcID.RATCATCHER_GUARD_RIGHT_FRONT, NpcID.RATCATCHER_GUARD_RIGHT_MID,
			NpcID.RATCATCHER_GUARD_RIGHT_BACK, NpcID.RATCATCHER_GUARD_RIGHT_FULLBACK,
			NpcID.RATCATCHER_GUARD_LEFT_INSIDE, NpcID.RATCATCHER_GUARD_RIGHT_INSIDE
		);

		// Register ardougne guards separately
		registerMapping(ARDOUGNE_GUARD_DEFAULT,
			NpcID.ARDOUGNE_GUARD, NpcID.ARDOUGNE_GUARD_VARIANT01,
			NpcID.ARDOUGNE_GUARD_F, NpcID.ARDOUGNE_GUARD_F_VARIANT01
		);

		// The Carnillean mansion guards are the town's guards posted indoors - same kit, no weapon,
		// matching 2005 definition 887 exactly. Reached by id like every other guard.
		registerMapping(CARNILLEAN_GUARD_DEFAULT,
			NpcID.SOTN_GUARD_CARNILLEAN_UPSTAIRS, NpcID.GUARD_CARNILLEAN_VIS,
			NpcID.GUARD_CARNILLEAN_CUTSCENE
		);

		// Deliberately left out: DEADMAN_GUARD_ARDOUGNE_VIS, DEADMAN_GUARD_YANILLE_VIS and their
		// _RANGE_VIS siblings

		// Elves, by id only. Every live id carrying one of the names, including the Song of the
		// Elves and Prifddinas copies. Only named multiloc children are registered - the client
		// reports the transformed id, so a parent never reaches a lookup.
		registerMapping(ELF_ARCHER,
			NpcID.REGICIDE_DARKELF, NpcID.REGICIDE_DARKELF4,
			NpcID.SOTE_CAVE_WARRIOR_2, NpcID.SOTE_IORWERTH_WARRIOR_1, NpcID.SOTE_IORWERTH_WARRIOR_2,
			NpcID.SOTE_UPASS_IORWERTH_WARRIOR_1, NpcID.SOTE_UPASS_IORWERTH_WARRIOR_2,
			NpcID.SOTE_IORWERTH_WARRIOR_CUTSCENE_2, NpcID.SOTE_IORWERTH_WARRIOR_CUTSCENE_4,
			NpcID.SOTE_IORWERTH_WARRIOR_CUTSCENE_9, NpcID.SOTE_IORWERTH_WARRIOR_CUTSCENE_10
		);
		registerMapping(ELF_WARRIOR,
			NpcID.REGICIDE_DARKELF2, NpcID.REGICIDE_DARKELF3,
			NpcID.SOTE_CAVE_WARRIOR_1, NpcID.SOTE_IORWERTH_WARRIOR_3, NpcID.SOTE_IORWERTH_WARRIOR_4,
			NpcID.SOTE_UPASS_IORWERTH_WARRIOR_3, NpcID.SOTE_UPASS_IORWERTH_WARRIOR_4,
			NpcID.PRIF_DARKELF2, NpcID.PRIF_DARKELF3,
			NpcID.SOTE_IORWERTH_WARRIOR_CUTSCENE_1, NpcID.SOTE_IORWERTH_WARRIOR_CUTSCENE_3,
			NpcID.SOTE_IORWERTH_WARRIOR_CUTSCENE_5, NpcID.SOTE_IORWERTH_WARRIOR_CUTSCENE_6,
			NpcID.SOTE_IORWERTH_WARRIOR_CUTSCENE_7, NpcID.SOTE_IORWERTH_WARRIOR_CUTSCENE_8
		);
		registerMapping(ARIANWYN_DEFAULT,
			NpcID.REGICIDE_GOOD_ELF3, NpcID.SOTE_ARIANWYN_CUTSCENE, NpcID.SOTE_ARIANWYN_CUTSCENE_NOMOVE,
			NpcID.MOURNING_ARIANWYN_VIS
		);
		registerMapping(ARIANWYN_BOW,
			NpcID.SOTE_ARIANWYN_COMBAT, NpcID.NZONE_SOTE_ARIANWYN_NORMAL, NpcID.SOTE_ARIANWYN_CUTSCENE_BOW
		);
		registerMapping(ISLWYN_DEFAULT,
			NpcID.ROVING_ISLWYN_1OP, NpcID.ROVING_ISLWYN_2OPS, NpcID.SOTE_ISLWYN_VIS,
			NpcID.SOTE_ISLWYN_CUTSCENE, NpcID.ISLWYN_PRIF
		);
		registerMapping(ISLWYN_BOW,
			NpcID.SOTE_ISLWYN_UPASS, NpcID.SOTE_ISLWYN_CUTSCENE_BOW, NpcID.SOTE_ISLWYN_BATTLE
		);
		registerMapping(ELUNED_DEFAULT,
			NpcID.ROVING_FEMALE_WOODELF_TEMP_1, NpcID.ROVING_FEMALE_WOODELF_1OP,
			NpcID.ROVING_FEMALE_WOODELF_2OP, NpcID.SOTE_ELUNED_UPASS, NpcID.SOTE_ELUNED_CUTSCENE,
			NpcID.ELUNED_PRIF
		);

		// Lletya, from the Nov-2005 cache, which has every one of them as a definition of its own.
		//
		// The Mourning's End warriors are two live pairs, since remodelled as a man and a woman, and
		// two Nov pairs that differ by head and color. Neither side carries anything that ties one
		// to the other, so they pair in id order.
		registerMapping(NOV_ELF_WARRIOR, NpcID.MOURNING_GUARD_MELEE);
		registerMapping(NOV_ELF_WARRIOR2, NpcID.MOURNING_GUARD_MELEE2);
		registerMapping(NOV_ELF_ARCHER, NpcID.MOURNING_GUARD_RANGE);
		registerMapping(NOV_ELF_ARCHER2, NpcID.MOURNING_GUARD_RANGE2);
		registerMapping(ILFEEN,
			NpcID.ROVING_ILFEEN_1OP, NpcID.ROVING_ILFEEN_2OPS, NpcID.SOTE_ILFEEN_VIS,
			NpcID.SOTE_ILFEEN_CUTSCENE
		);
		registerMapping(EUDAV, NpcID.MOURNING_STORES_MAN);
		registerMapping(ORONWEN, NpcID.MOURNING_SEAMSTRESS);
		registerMapping(LLETYA_BANKER_MALE, NpcID.MOURNING_ELF_BANKERM);
		registerMapping(LLETYA_BANKER_FEMALE, NpcID.MOURNING_ELF_BANKERF);
		registerMapping(DALLDAV, NpcID.MOURNING_BOW_SELLER);
		registerMapping(GETHIN, NpcID.MOURNING_ELVEN_COOK);
		registerMapping(GOREU, NpcID.MOURNING_TOWN_ELF_1);
		registerMapping(ARVEL, NpcID.MOURNING_TOWN_ELF_3);
		registerMapping(MAWRTH, NpcID.MOURNING_TOWN_ELF_4, NpcID.SOTE_MAWRTH, NpcID.SOTE_MAWRTH_CUTSCENE);
		// Kelyn; as Lady Kelyn Ithell she is registered with the other clan lords and ladies below
		registerMapping(KELYN, NpcID.MOURNING_TOWN_ELF_5_VIS, NpcID.SOTE_LADY_ITHELL_NORMAL);
		registerMapping(EOIN, NpcID.MOURNING_ELF_KID_1, NpcID.SOTE_EOIN, NpcID.SOTE_EOIN_CUTSCENE);
		registerMapping(IONA, NpcID.MOURNING_ELF_KID_2, NpcID.SOTE_IONA);
		// SOTE_YSGAWYN_CUTSCENE and _CUTSCENE_RUN carry a bow the Nov definition has no part for
		registerMapping(YSGAWYN, NpcID.SOTE_YSGAWYN_VIS);

		// Song of the Elves rebels are the Mourning's End warriors again - the same live models and
		// the same colors, pair for pair - so they wear the same Nov definitions. The one exception
		// is SOTE_ELF_REBEL_CUTSCENE_3, the second warrior's body carrying a bow, which takes the bow
		// warrior's whole kit rather than an outfit no 2005 definition had
		registerMapping(NOV_ELF_ARCHER,
			NpcID.SOTE_ELF_REBEL_CUTSCENE_1, NpcID.SOTE_ELF_REBEL_1, NpcID.SOTE_ELF_REBEL_1_UPASS,
			NpcID.SOTE_UPASS_REBEL_WARRIOR_1, NpcID.SOTE_ELF_REBEL_CUTSCENE_3
		);
		registerMapping(NOV_ELF_ARCHER2,
			NpcID.SOTE_ELF_REBEL_CUTSCENE_2, NpcID.SOTE_ELF_REBEL_2, NpcID.SOTE_ELF_REBEL_2_UPASS,
			NpcID.SOTE_UPASS_REBEL_WARRIOR_2
		);
		registerMapping(NOV_ELF_WARRIOR,
			NpcID.SOTE_ELF_REBEL_CUTSCENE_4, NpcID.SOTE_ELF_REBEL_3, NpcID.SOTE_ELF_REBEL_3_UPASS,
			NpcID.SOTE_UPASS_REBEL_WARRIOR_3
		);
		registerMapping(NOV_ELF_WARRIOR2,
			NpcID.SOTE_ELF_REBEL_CUTSCENE_5, NpcID.SOTE_ELF_REBEL_4, NpcID.SOTE_ELF_REBEL_4_UPASS,
			NpcID.SOTE_UPASS_REBEL_WARRIOR_4
		);

		// Prifddinas citizens and the arena spectators, generated from their live definitions: body,
		// then the lightest hair shade and the clan's clothing. The odd citizen whose live clothing
		// mixes sets keeps its three shades as they are
		registerCitizen(NpcID.PRIF_CITIZEN_AMROD, false, 3738, PrifClothing.HEFIN); // Amrod
		registerCitizen(NpcID.PRIF_CITIZEN_MIRIEL, true, 8394, PrifClothing.HEFIN); // Miriel
		registerCitizen(NpcID.PRIF_CITIZEN_CURUFIN, false, 28, PrifClothing.HEFIN); // Curufin
		registerCitizen(NpcID.PRIF_CITIZEN_ENERDHIL, false, 12, PrifClothing.AMLODD); // Enerdhil
		registerCitizen(NpcID.PRIF_CITIZEN_TATIE, true, 12, PrifClothing.AMLODD); // Tatie
		registerCitizen(NpcID.PRIF_CITIZEN_FINDUILAS, true, 10341, PrifClothing.AMLODD); // Finduilas
		registerCitizen(NpcID.PRIF_CITIZEN_GELMIR, false, 3881, PrifClothing.ITHELL); // Gelmir
		registerCitizen(NpcID.PRIF_CITIZEN_MITHRELLAS, true, -22250, PrifClothing.ITHELL); // Mithrellas
		registerCitizen(NpcID.PRIF_CITIZEN_ERESTOR, false, 7467, PrifClothing.ITHELL); // Erestor
		registerCitizen(NpcID.PRIF_CITIZEN_LINDIR, false, -26428, PrifClothing.ITHELL); // Lindir
		registerCitizen(NpcID.PRIF_CITIZEN_IDRIL, true, 4750, PrifClothing.ITHELL); // Idril
		registerCitizen(NpcID.PRIF_CITIZEN_INGWION, false, 28, PrifClothing.IORWERTH); // Ingwion
		registerCitizen(NpcID.PRIF_CITIZEN_THINGOL, false, 8394, PrifClothing.IORWERTH); // Thingol
		registerCitizen(NpcID.PRIF_CITIZEN_ELENWE, true, 138, PrifClothing.IORWERTH); // Elenwe
		registerCitizen(NpcID.PRIF_CITIZEN_OROPHIN, false, 5667, PrifClothing.IORWERTH); // Orophin
		registerCitizen(NpcID.PRIF_CITIZEN_VAIRE, true, 8394, PrifClothing.TRAHAEARN); // Vaire
		registerCitizen(NpcID.PRIF_CITIZEN_ELLADAN, false, 8394, PrifClothing.TRAHAEARN); // Elladan
		registerCitizen(NpcID.PRIF_CITIZEN_GUILIN, false, 12, PrifClothing.TRAHAEARN); // Guilin
		registerCitizen(NpcID.PRIF_CITIZEN_INGWE, false, 536, PrifClothing.TRAHAEARN); // Ingwe
		registerCitizen(NpcID.PRIF_CITIZEN_CIRDAN, false, -22250, PrifClothing.TRAHAEARN); // Cirdan
		registerCitizen(NpcID.PRIF_CITIZEN_GLORFINDEL, false, 536, PrifClothing.TRAHAEARN); // Glorfindel
		registerCitizen(NpcID.PRIF_CITIZEN_AREDHEL, true, 3881, -14014, -24384, -14023); // Aredhel, Trahaearn
		registerCitizen(NpcID.PRIF_CITIZEN_CELEGORM, false, 3881, PrifClothing.CADARN); // Celegorm
		registerCitizen(NpcID.PRIF_CITIZEN_ANAIRE, true, 3738, PrifClothing.CADARN); // Anaire
		registerCitizen(NpcID.PRIF_CITIZEN_MAEGLIN, false, 5667, PrifClothing.CADARN); // Maeglin
		registerCitizen(NpcID.PRIF_CITIZEN_EDRAHIL, false, 536, PrifClothing.CRWYS); // Edrahil
		registerCitizen(NpcID.PRIF_CITIZEN_FINGON, false, 536, PrifClothing.CRWYS); // Fingon
		registerCitizen(NpcID.PRIF_CITIZEN_SALGANT, false, -26428, PrifClothing.MEILYR); // Salgant
		registerCitizen(NpcID.PRIF_CITIZEN_CELEBRIAN, true, 7467, PrifClothing.MEILYR); // Celebrian
		registerCitizen(NpcID.PRIF_CITIZEN_IMIN, false, 3881, PrifClothing.MEILYR); // Imin
		registerCitizen(NpcID.PRIF_CITIZEN_OROPHER, false, -22250, PrifClothing.MEILYR); // Oropher
		registerCitizen(NpcID.PRIF_CITIZEN_FINGOLFIN, false, 12, PrifClothing.HEFIN); // Fingolfin
		registerCitizen(NpcID.PRIF_CITIZEN_MAHTAN, false, 8394, -27558, -32686, 914); // Mahtan, Ithell
		registerCitizen(NpcID.PRIF_CITIZEN_INDIS, true, 4750, PrifClothing.CADARN); // Indis
		registerCitizen(NpcID.PRIF_CITIZEN_IMINYE, true, 138, PrifClothing.ITHELL); // Iminye
		registerCitizen(NpcID.PRIF_CITIZEN_FEANOR, false, 3738, PrifClothing.AMLODD); // Feanor
		registerCitizen(NpcID.PRIF_CITIZEN_SAEROS, false, 138, PrifClothing.HEFIN); // Saeros
		registerCitizen(NpcID.PRIF_CITIZEN_NELLAS, true, 138, PrifClothing.TRAHAEARN); // Nellas
		registerCitizen(NpcID.PRIF_SPECTATOR1, false, 7467, PrifClothing.CADARN); // Rhyfel
		registerCitizen(NpcID.PRIF_SPECTATOR2, false, 138, PrifClothing.ITHELL); // Gwyl
		registerCitizen(NpcID.PRIF_SPECTATOR3, true, 138, PrifClothing.AMLODD); // Enilly
		registerCitizen(NpcID.PRIF_SPECTATOR4, true, 28, PrifClothing.HEFIN); // Ffoni
		registerCitizen(NpcID.PRIF_SPECTATOR5, false, 7467, PrifClothing.IORWERTH); // Ymladd
		registerCitizen(NpcID.PRIF_SPECTATOR6, false, -26428, PrifClothing.IORWERTH); // Sadwrn
		registerCitizen(NpcID.PRIF_SPECTATOR7, true, 5667, PrifClothing.IORWERTH); // Diol
		registerCitizen(NpcID.PRIF_SPECTATOR8, true, 3881, PrifClothing.IORWERTH); // Ysbeid
		registerCitizen(NpcID.PRIF_SPECTATOR9, false, 138, PrifClothing.IORWERTH); // Cleddyf
		registerCitizen(NpcID.PRIF_SPECTATOR10, true, 28, PrifClothing.IORWERTH); // Saeth
		registerCitizen(NpcID.PRIF_CITIZEN_NIMRODEL, true, 28, PrifClothing.CRWYS); // Nimrodel
		registerCitizen(NpcID.PRIF_CITIZEN_MAEDHROS, false, -22493, PrifClothing.AMLODD); // Maedhros
		registerCitizen(NpcID.PRIF_CITIZEN_FINARFIN, false, -26428, PrifClothing.HEFIN); // Finarfin
		registerCitizen(NpcID.PRIF_CITIZEN_GWINDOR, false, 4750, PrifClothing.HEFIN); // Gwindor
		registerCitizen(NpcID.PRIF_CITIZEN_ELDALOTE, true, 5667, PrifClothing.ITHELL); // Eldalote
		registerCitizen(NpcID.PRIF_CITIZEN_ENELYE, true, 3738, PrifClothing.ITHELL); // Enelye
		registerCitizen(NpcID.PRIF_CITIZEN_NERDANEL, true, 138, PrifClothing.IORWERTH); // Nerdanel
		registerCitizen(NpcID.PRIF_CITIZEN_NIMLOTH, true, 4750, PrifClothing.MEILYR); // Nimloth
		registerCitizen(NpcID.PRIF_CITIZEN_FINDIS, true, 5667, PrifClothing.AMLODD); // Findis
		registerCitizen(NpcID.PRIF_CITIZEN_EARWEN, true, 3881, -24380, -24384, -24389); // Earwen, Trahaearn (slate)
		registerCitizen(NpcID.PRIF_CITIZEN_CARANTHIR, false, 28, PrifClothing.CADARN); // Caranthir
		registerCitizen(NpcID.PRIF_CITIZEN_ENEL, false, 7467, PrifClothing.CRWYS); // Enel
		registerCitizen(NpcID.PRIF_CITIZEN_HENDOR, false, 10341, PrifClothing.HEFIN); // Hendor
		registerCitizen(NpcID.PRIF_CITIZEN_GALATHIL, false, -26428, PrifClothing.HEFIN); // Galathil
		registerCitizen(NpcID.PRIF_CITIZEN_TURGON, false, 10341, PrifClothing.ITHELL); // Turgon
		registerCitizen(NpcID.PRIF_CITIZEN_LENWE, false, 7467, PrifClothing.AMLODD); // Lenwe
		registerCitizen(NpcID.PRIF_CITIZEN_ARANWE, false, 4750, PrifClothing.CADARN); // Aranwe

		// The city's shopkeepers and instructors, the same way - every NPC in the cache wearing the
		// citizens' six live recolors, bar the Deadman guards. Oswallt's trowel, Elgan's staff and
		// Iwan's mace have no part in any Lletya outfit and are left behind
		registerCitizen(NpcID.PRIF_ARMOURSTORE, false, 3881, PrifClothing.IORWERTH); // Aneirin
		registerCitizen(NpcID.PRIF_WEAPONSTORE, false, 28, PrifClothing.IORWERTH); // Celyn
		registerCitizen(NpcID.PRIF_FARMINGSTORE, true, 12, PrifClothing.CRWYS); // Branwen
		registerCitizen(NpcID.PRIF_GARDENER, false, 4750, PrifClothing.CRWYS); // Oswallt
		registerCitizen(NpcID.PRIF_HERBSTORE, true, 138, PrifClothing.MEILYR); // Llio
		registerCitizen(NpcID.PRIF_ACORN_TRADER_NOT_SPOKEN, false, 536, PrifClothing.CRWYS, NpcID.PRIF_ACORN_TRADER_SPOKEN); // Pennant
		registerCitizen(NpcID.PRIF_AGILITY, true, 3881, PrifClothing.HEFIN); // Ystwyth
		registerCitizen(NpcID.PRIF_BARTENDER, true, 28, PrifClothing.HEFIN); // Eira
		registerCitizen(NpcID.PRIF_RUNESTORE, true, 7467, PrifClothing.AMLODD); // Efa
		registerCitizen(NpcID.GAUNTLET_INSTRUCTOR, false, 5667, PrifClothing.AMLODD); // Bryn
		registerCitizen(NpcID.PRIF_STAFFSTORE, false, 10341, PrifClothing.AMLODD); // Elgan
		registerCitizen(NpcID.PRIF_SEAMSTRESS, true, 3738, PrifClothing.ITHELL); // Nia
		registerCitizen(NpcID.PRIF_ESTATE_AGENT, false, 7467, PrifClothing.ITHELL); // Alwyn
		registerCitizen(NpcID.PRIF_DYESTORE, true, 3738, PrifClothing.ITHELL); // Guinevere
		registerCitizen(NpcID.PRIF_MININGSTORE, false, -22250, PrifClothing.TRAHAEARN); // Gwyn
		registerCitizen(NpcID.PRIF_SINGER1, true, 138, PrifClothing.TRAHAEARN, NpcID.PRIF_SINGER1_LEARNT); // Reese
		registerCitizen(NpcID.ZALCANO_INSTRUCTOR, true, 3881, PrifClothing.TRAHAEARN); // Rhiannon
		registerCitizen(NpcID.PRIF_LLIANN, true, 3738, PrifClothing.ITHELL); // Lliann
		registerCitizen(NpcID.PRIF_SINGER2, true, 5667, PrifClothing.ITHELL, NpcID.PRIF_SINGER2_LEARNT); // Conwenna
		registerCitizen(NpcID.PRIF_GENERALSTORE, false, 7467, PrifClothing.CADARN); // Gwallter
		registerCitizen(NpcID.PRIF_RANGESTORE, true, 8394, PrifClothing.CADARN); // Sian
		registerCitizen(NpcID.PRIF_SAWMILL_OPERATOR, false, 7467, PrifClothing.CRWYS); // Sawmill Operator
		registerCitizen(NpcID.PRIF_MACESTORE, false, 28, PrifClothing.HEFIN); // Iwan
		registerCitizen(NpcID.PRIF_LIBRARIAN, true, 5667, PrifClothing.BANK_GREY); // Lilifang
		registerCitizen(NpcID.PRIF_PRIEST, false, 28, PrifClothing.HEFIN); // Crefydd
		registerCitizen(NpcID.PRIF_FOODSTORE, false, 3738, PrifClothing.MEILYR); // Derwen
		registerCitizen(NpcID.PRIF_SILVER, false, 10341, PrifClothing.MEILYR); // Osian
		registerCitizen(NpcID.PRIF_SPICE, false, 10341, PrifClothing.MEILYR); // Caerwyn
		registerCitizen(NpcID.PRIF_SILK, true, 8394, PrifClothing.MEILYR); // Anwen
		registerCitizen(NpcID.PRIF_GEM, true, 8394, PrifClothing.MEILYR); // Glenda

		// The Gwenith villagers
		registerCitizen(NpcID.GWENITH_ELF_4, false, 28, 10520, 10644, 10768); // Gwerin Hapus
		registerCitizen(NpcID.GWENITH_ELF_5, true, 28, 10520, 10644, 10768); // Preswylwyr Dall
		registerCitizen(NpcID.GWENITH_ELF_6, true, 28, 10520, 10644, 10768); // Marwolaeth Dawnsio

		// The bankers wear the Lletya bankers' own outfits, in the Prifddinas bank's grey
		registerDressed(LLETYA_BANKER_MALE, 5667, PrifClothing.BANK_GREY,
			NpcID.PRIF_BANKERM1, NpcID.PRIF_BANKERM2, NpcID.PRIF_BANKERM3, NpcID.PRIF_BANKERM4);
		registerDressed(LLETYA_BANKER_FEMALE, 5667, PrifClothing.BANK_GREY,
			NpcID.PRIF_BANKERF1, NpcID.PRIF_BANKERF2);

		// The clan lords and ladies: one outfit each, chosen by hand so every form of a character
		// matches, in the clan's colors and the hair measured off the top of their live model. Lady
		// Kelyn Ithell is Kelyn - live draws both from the same model - so she wears Kelyn's own
		// definition. Lord Baxtorian Cadarn is Baxtorian of the Waterfall Quest and is not here
		registerDressed(EUDAV, 6348, PrifClothing.AMLODD,
			NpcID.SOTE_LORD_AMLODD_VIS, NpcID.SOTE_LORD_AMLODD_UPASS, NpcID.LORD_AMLODD);
		registerDressed(DALLDAV, 156, PrifClothing.CRWYS,
			NpcID.SOTE_LORD_CRWYS_VIS, NpcID.SOTE_LORD_CRWYS_UPASS, NpcID.LORD_CRWYS);
		registerDressed(YSGAWYN, -22248, PrifClothing.IORWERTH, NpcID.LORD_IORWERTH_NEW);
		registerDressed(ARVEL, 103, PrifClothing.MEILYR,
			NpcID.SOTE_LADY_MEILYR_VIS, NpcID.SOTE_LADY_MEILYR_UPASS, NpcID.LADY_MEILYR);
		registerDressed(MAWRTH, 2357, PrifClothing.HEFIN,
			NpcID.SOTE_LADY_HEFIN_VIS, NpcID.SOTE_LADY_HEFIN_UPASS, NpcID.LADY_HEFIN);
		registerDressed(ORONWEN, 92, PrifClothing.TRAHAEARN,
			NpcID.SOTE_LADY_TRAHAEARN_VIS, NpcID.SOTE_LADY_TRAHAEARN_UPASS, NpcID.LADY_TRAHAEARN);
		registerMapping(KELYN, NpcID.SOTE_LADY_ITHELL_VIS, NpcID.SOTE_LADY_ITHELL_UPASS, NpcID.LADY_ITHELL);

		// The city guards, in crystal armor, brown boots, and unique hair colors.
		registerPrifGuard(NpcID.PRIF_GUARD0, false, -22250);
		registerPrifGuard(NpcID.PRIF_GUARD1, false, -26428);
		registerPrifGuard(NpcID.PRIF_GUARD2, false, 12);
		registerPrifGuard(NpcID.PRIF_GUARD3, false, 7467);
		registerPrifGuard(NpcID.PRIF_GUARD4, true, -26428);
		registerPrifGuard(NpcID.PRIF_GUARD5, true, 3881);
		registerPrifGuard(NpcID.PRIF_GUARD6, true, 12);
		registerPrifGuard(NpcID.PRIF_GUARD7, true, -26428);
		registerPrifGuard(NpcID.PRIF_CITY_GUARD, true, -26428);
		registerMapping(NOV_ELF_WARRIOR, NpcID.PRIF_CITY_GUARD_EVIL);
		// The arena's gladiators are the city guard in the arena: the same model, armor and halberd
		registerPrifGuard(NpcID.PRIF_GLADIATOR1, false, -22493);
		registerPrifGuard(NpcID.PRIF_GLADIATOR2, false, -22493);
		// Deliberately left out: DEADMAN_GUARD_PRIF_VIS and DEADMAN_GUARD_PRIF_RANGE_VIS, like the other
		// Deadman guards

		// Elena. The prisoner model live keeps for her captivity in both Plague City and Song of the
		// Elves is SOTE_ELENA_PRISON, which the ELENA_PRISON parent resolves to as well. Deliberately
		// left out: SOTE_ELENA_HURT and SOTE_ELENA_CUTSCENE_HURT, which stand in a modern wounded pose
		// 808 would overwrite
		registerMapping(ELENA_PRISONER, NpcID.SOTE_ELENA_PRISON);
		registerMapping(ELENA_DEFAULT,
			NpcID.ELENA2_VIS, NpcID.ELENAP_VIS, NpcID.SOTE_ELENA, NpcID.SOTE_ELENA_CUTSCENE,
			NpcID.SOTE_ELENA_CUTSCENE_NOMOVE, NpcID.SOTE_ELENA_CUTSCENE_RUN, NpcID.SOTE_RESISTANCE_ELENA,
			NpcID.ELENA_PRIF
		);

		// Arthur's court. Deliberately left out: the Knight Waves knights (KR_CAM_* and KR_KNIGHT1-8),
		// the jail copies, DS2_MEETING_KING_ARTHUR and KR_ARTHUR_RESTORATION (partial models),
		// KR_ARTHUR_DISGUISE (a different costume), the KR_MULTI_* parents, the other Morgan
		// (MORGAN_PRE/POST)
		registerMapping(KING_ARTHUR, NpcID.KING_ARTHUR);
		registerMapping(SIR_LANCELOT, NpcID.SIR_LANCELOT);
		registerMapping(SIR_GAWAIN, NpcID.SIR_GAWAIN);
		registerMapping(SIR_KAY, NpcID.SIR_KAY);
		registerMapping(SIR_BEDIVERE, NpcID.SIR_BEDIVERE);
		registerMapping(SIR_TRISTRAM, NpcID.SIR_TRISTRAM);
		registerMapping(SIR_PELLEAS, NpcID.SIR_PELLEAS);
		registerMapping(SIR_LUCAN, NpcID.SIR_LUCAN);
		registerMapping(SIR_PALOMEDES, NpcID.SIR_PALOMEDES);
		registerMapping(SIR_MORDRED, NpcID.SIR_MORDRED);
		// Keep Le Faye's, and King's Ransom's copy of them on the same model
		registerMapping(RENEGADE_KNIGHT, NpcID.RENEGADE_KNIGHT, NpcID.KR_KEEP_KNIGHT);
		registerMapping(SIR_PERCIVAL, NpcID.SIR_PERCIVAL);
		registerMapping(KING_PERCIVAL, NpcID.KING_PERCIVAL);
		registerMapping(BROTHER_GALAHAD, NpcID.BROTHER_GALAHAD);
		registerMapping(MERLIN, NpcID.MERLIN, NpcID.MERLIN2);
		registerMapping(MORGAN_LE_FAYE, NpcID.MORGAN_LE_FAYE, NpcID.KR_MORGAN_CUTSCENE);
		registerMapping(LADY_OF_THE_LAKE, NpcID.LADYOFTHELAKE);
		// SQUIRE is the Falador squire; King's Ransom's squire wears the same model
		registerMapping(SQUIRE, NpcID.SQUIRE, NpcID.KR_SQUIRE);

		// Varrock. Deliberately left out: the HUNDRED_ARIS parents, VMQ1_KING_ROALD_CUTSCENE,
		// JAIL_MUGGER_NOOP and VARLAMORE_MUGGER
		registerMapping(GYPSY_ARIS, NpcID.ARIS, NpcID.HUNDRED_ARIS_BASE, NpcID.HUNDRED_ARIS_CUTSCENE);
		registerMapping(ROMEO, NpcID.ROMEO);
		registerMapping(SIR_PRYSIN, NpcID.SIR_PRYSIN, NpcID.SIR_PRYSIN_SILVERLIGHT, NpcID.DOV_PRYSIN);
		// Surok's disguise (What Lies Below and Nightmare Zone) wears the king's live model
		registerMapping(KING_ROALD, NpcID.KING_ROALD, NpcID.KING_ROALD_CUTSCENE, NpcID.DS2_MEETING_KING_ROALD,
			NpcID.AKD_KING_ROALD_CUTSCENE, NpcID.DOV_ROALD, NpcID.SUROK_KING, NpcID.NZONE_SUROK_KING_HARD,
			NpcID.NZONE_SUROK_KING_NORMAL);
		registerMapping(MUGGER, NpcID.MUGGER, NpcID.ZEAH_MUGGER);
		registerMapping(JAIL_MUGGER, NpcID.JAIL_MUGGER);
		registerMapping(TRAMP, NpcID.TRAMP, NpcID.TRAMPPG);
		registerMapping(ZAFF, NpcID.ZAFF, NpcID.SUROK_ZAFF);

		// Barbarian Village. 2005 had one male and one female barbarian, so the crowd is uniform.
		registerMapping(BARBARIAN, NpcID.FAI_BARBARIAN_1, NpcID.FAI_BARBARIAN_2, NpcID.FAI_BARBARIAN_3,
			NpcID.FAI_BARBARIAN_4, NpcID.FAI_BARBARIAN_5, NpcID.FAI_BARBARIAN_6, NpcID.FAI_BARBARIAN_7,
			NpcID.FAI_BARBARIAN_8, NpcID.FAI_BARBARIAN_9, NpcID.FAI_BARBARIAN_10, NpcID.FAI_BARBARIAN_11,
			NpcID.FAI_BARBARIAN_12, NpcID.FAI_BARBARIAN_13, NpcID.BARBARIAN, NpcID.AKD_BARBARIAN_1,
			NpcID.AKD_BARBARIAN_2, NpcID.AKD_BARBARIAN_WARLORD);
		// BARBARIANWOMAN_VARROCK is in Blue Moon Inn
		registerMapping(BARBARIAN_WOMAN, NpcID.FAI_BARBARIAN_FEMALE_1, NpcID.FAI_BARBARIAN_FEMALE_2,
			NpcID.FAI_BARBARIAN_FEMALE_3, NpcID.FAI_BARBARIAN_FEMALE_4, NpcID.BARBARIANWOMAN_VARROCK,
			NpcID.SOS_BARB_VISIBLE, NpcID.AKD_BARBARIAN_4, NpcID.AKD_BARBARIAN_5);
		registerMapping(GUNTHOR, NpcID.GUNTHOR_THE_BRAVE);
		registerMapping(PEKSA, NpcID.PEKSA);
		registerMapping(ATLAS, NpcID.BIM_ATLAS);

		// Dark wizards: the level 20 and up take the bearded definition, the rest the young one.
		// QIP_DS_YOUNG_DARK_WIZARD3 and 4 are level 20. The Kourend ones are left alone
		registerMapping(DARK_WIZARD_BEARDED, NpcID.BEARDED_DARK_WIZARD, NpcID.INVRIGAR_THE_NECROMANCER,
			NpcID.MELZAR_THE_MAD, NpcID.FAI_DARK_WIZARD_OLD_1, NpcID.FAI_DARK_WIZARD_OLD_2,
			NpcID.QIP_DS_YOUNG_DARK_WIZARD3, NpcID.QIP_DS_YOUNG_DARK_WIZARD4);
		registerMapping(DARK_WIZARD_YOUNG, NpcID.YOUNG_DARK_WIZARD, NpcID.FAI_DARK_WIZARD_YOUNG_1,
			NpcID.FAI_DARK_WIZARD_YOUNG_2, NpcID.QIP_DS_YOUNG_DARK_WIZARD1, NpcID.QIP_DS_YOUNG_DARK_WIZARD2);

		// Sheep, by face: live's black, grey (G) and light (W). The shaggy ones have no 2005 look.
		registerMapping(SHEEP_SHORN_BLACK, NpcID.SHEEPSHEERED, NpcID.SHEEPSHEERED2, NpcID.SHEEPSHEERED3,
			NpcID.FAIRY_SHEEPSHEERED);
		registerMapping(SHEEP_WOOLLY_BLACK, NpcID.SHEEPUNSHEERED, NpcID.SHEEPUNSHEERED2, NpcID.SHEEPUNSHEERED3,
			NpcID.FAIRY_SHEEP);
		registerMapping(SHEEP_SHORN_GREY, NpcID.SHEEPSHEEREDG, NpcID.SHEEPSHEERED2G, NpcID.SHEEPSHEERED3G);
		registerMapping(SHEEP_WOOLLY_GREY, NpcID.SHEEPUNSHEEREDG, NpcID.SHEEPUNSHEERED2G, NpcID.SHEEPUNSHEERED3G);
		registerMapping(SHEEP_SHORN, NpcID.SHEEPSHEEREDW, NpcID.SHEEPSHEERED2W, NpcID.SHEEPSHEERED3W,
			NpcID.FAIRY_SHEEPSHEERED2, NpcID.SHEEPSHEEREDSHAGGY, NpcID.SHEEPSHEEREDSHAGGY2);
		registerMapping(SHEEP_WOOLLY, NpcID.SHEEPUNSHEEREDW, NpcID.SHEEPUNSHEERED2W, NpcID.SHEEPUNSHEERED3W,
			NpcID.FAIRY_SHEEP2, NpcID.SHEEPUNSHEEREDSHAGGY, NpcID.SHEEPUNSHEEREDSHAGGY2);
		registerMapping(SHEEP_CASTLE_WARS, NpcID.CASTLEWARS_SHEEP);
		registerMapping(GOLDEN_SHEEP_SHORN, NpcID.VIKING_GOLDEN_SHEEPSHEERED, NpcID.VIKING_GOLDEN_SHEEPSHEERED2);
		registerMapping(GOLDEN_SHEEP_WOOLLY, NpcID.VIKING_GOLDEN_SHEEPUNSHEERED,
			NpcID.VIKING_GOLDEN_SHEEPUNSHEERED2);
		registerMapping(PLAGUE_SHEEP_RED, NpcID.HERDER_PLAGUESHEEP_1);
		registerMapping(PLAGUE_SHEEP_GREEN, NpcID.HERDER_PLAGUESHEEP_2);
		registerMapping(PLAGUE_SHEEP_BLUE, NpcID.HERDER_PLAGUESHEEP_3);
		registerMapping(PLAGUE_SHEEP_YELLOW, NpcID.HERDER_PLAGUESHEEP_4);
		registerMapping(DYED_SHEEP_RED, NpcID.MOURNING_PLAGUESHEEP_1);
		registerMapping(DYED_SHEEP_GREEN, NpcID.MOURNING_PLAGUESHEEP_2);
		registerMapping(DYED_SHEEP_BLUE, NpcID.MOURNING_PLAGUESHEEP_3);
		registerMapping(DYED_SHEEP_YELLOW, NpcID.MOURNING_PLAGUESHEEP_4);
		registerMapping(THE_THING, NpcID.SHEEP_SHEARER_THE_THING);
		// The rams, by fleece. Sep-2006 has no colored or shaggy ram
		registerMapping(RAM_SHEARED, NpcID.RAMSHEERED);
		registerMapping(RAM_WOOLLY, NpcID.RAMUNSHEERED, NpcID.RAMUNSHEERED2, NpcID.RAMUNSHEERED3,
			NpcID.RAMUNSHEEREDSHAGGY);

		// Goats, by id only. The desert, Varlamore and Death Plateau goats have no 2005 counterpart
		registerMapping(MOUNTAIN_GOAT, NpcID.MOUNTAIN_GOAT2);
		registerMapping(TROLL_GOAT_LARGE, NpcID.TROLL_MOUNTAIN_GOAT);
		registerMapping(TROLL_GOAT, NpcID.TROLL_MOUNTAIN_GOAT2);
		registerMapping(TROLL_GOAT_SMALL, NpcID.TROLL_MOUNTAIN_GOAT_SMALLER);
		registerMapping(CAMP_GOAT_UNDERFED, NpcID.MDAUGHTER_GOAT);
		registerMapping(CAMP_GOAT, NpcID.MDAUGHTER_GOAT2);
		registerMapping(CAMP_GOAT_YOUNG, NpcID.MDAUGHTER_GOAT3, NpcID.MDAUGHTER_GOAT4);
		registerMapping(WYRMSCRAIG_GOAT, NpcID.GOAT_PIT_GOAT, NpcID.GOAT_PIT_GOAT_SHIP,
			NpcID.GOAT_PIT_GOAT_SHIP_MULTI, NpcID.GOAT_PIT_GOAT_RETIRED, NpcID.GOAT_PIT_GOAT_RETIRED_MULTI);

		// Unicorns
		registerMapping(UNICORN, NpcID.UNICORN, NpcID.UNICORN_LOWWANDER, NpcID.UNICORN_UPASS_VIS);
		registerMapping(UNICORN_FOAL, NpcID.UNICORN_FOAL_1);
		registerMapping(BLACK_UNICORN, NpcID.BLACK_UNICORN);
		registerMapping(BLACK_UNICORN_FOAL, NpcID.BLACK_UNICORN_FOAL);
		registerMapping(ANGRY_UNICORN, NpcID.SOULBANE_ANGER_UNICORN, NpcID.SOULBANE_UNICORN);

		// Misc Birds
		registerMapping(ENTRANA_FIREBIRD, NpcID.FIRE_BIRD);
		registerMapping(DESERT_PHOENIX, NpcID.GOLEM_PHOENIX);
		registerMapping(SEAGULL, NpcID.SARIM_SEAGULL_PIER, NpcID.AKD_SEAGULL_NOOP);
		registerMapping(SEAGULL_BIG, NpcID.SARIM_SEAGULL_PIER_BIG, NpcID.SARIM_SEAGULL_PIER_BIG_OUTDOORS,
			NpcID.IG_SEAGULL);
		registerMapping(CROW, NpcID.CROW, NpcID.CROW4, NpcID.CROW_LUMB_PATROL, NpcID.CROW_LUMB_PATROL4,
			NpcID.HW24_CROW);
		registerMapping(CROW_2, NpcID.CROW2, NpcID.CROW5, NpcID.CROW_LUMB_PATROL2, NpcID.CROW_LUMB_PATROL5);
		registerMapping(CROW_3, NpcID.CROW3, NpcID.CROW6, NpcID.CROW_LUMB_PATROL3, NpcID.CROW_LUMB_PATROL6);
		registerMapping(JUNGLE_BIRD_GREEN, NpcID.MM_JUNGLE_BIRD_GREEN);
		registerMapping(JUNGLE_BIRD_BLUE, NpcID.MM_JUNGLE_BIRD_BLUE, NpcID.SW_BIRD_BLUE);
		registerMapping(GULL, NpcID.SEABIRD1, NpcID.GULL2, NpcID.NAUGHTYSEABIRD);
		registerMapping(GULL_DARK, NpcID.GULL1, NpcID.TRAWLER_GULL);
		registerMapping(GULL_BROWN, NpcID.FEVER_SEAGULL, NpcID.SEAGULL);
		registerMapping(CRIMSON_SWIFT, NpcID.HUNTING_BIRD_JUNGLE);
		registerMapping(GOLDEN_WARBLER, NpcID.HUNTING_BIRD_DESERT);
		registerMapping(COPPER_LONGTAIL, NpcID.HUNTING_BIRD_WOODLAND);
		registerMapping(DUCK, NpcID.DUCK, NpcID.KW_DUCK_GUY, NpcID.DUCK_NOOP);
		registerMapping(DUCK_FEMALE, NpcID.DUCK_FEMALE, NpcID.DUCK_FEMALE_NOOP);
		registerMapping(DUCK_ON_LAND, NpcID.DUCK_UPDATE_ON_LAND_DUCK);
		registerMapping(DUCKLING, NpcID.DUCKLING, NpcID.DUCK_UPDATE_DUCKLINGS);

		// Mummies, paired with their Dec-2006 definitions by ordinal.
		registerMapping(MUMMY_1, NpcID.DESERTTREASURE_MUMMY_1, NpcID.ICS_LITTLE_MUMMY_1, NpcID.NTK_MUMMY_1);
		registerMapping(MUMMY_2, NpcID.DESERTTREASURE_MUMMY_2, NpcID.ICS_LITTLE_MUMMY_2, NpcID.NTK_MUMMY_2);
		registerMapping(MUMMY_3, NpcID.DESERTTREASURE_MUMMY_3, NpcID.ICS_LITTLE_MUMMY_3, NpcID.NTK_MUMMY_3);
		registerMapping(MUMMY_4, NpcID.DESERTTREASURE_MUMMY_4, NpcID.ICS_LITTLE_MUMMY_4, NpcID.NTK_MUMMY_4);
		registerMapping(MUMMY_5, NpcID.DESERTTREASURE_MUMMY_5, NpcID.ICS_LITTLE_MUMMY_5, NpcID.NTK_MUMMY_5);
		registerMapping(BURNING_MUMMY_1, NpcID.DESERTTREASURE_MUMMY_1_ON_FIRE);
		registerMapping(BURNING_MUMMY_2, NpcID.DESERTTREASURE_MUMMY_2_ON_FIRE);
		registerMapping(BURNING_MUMMY_3, NpcID.DESERTTREASURE_MUMMY_3_ON_FIRE);
		registerMapping(BURNING_MUMMY_4, NpcID.DESERTTREASURE_MUMMY_4_ON_FIRE);
		registerMapping(BURNING_MUMMY_5, NpcID.DESERTTREASURE_MUMMY_5_ON_FIRE);
		registerMapping(MUMMY_ASHES, NpcID.MUMMY_TURN_TO_ASH, NpcID.MUMMY_F_TURN_TO_ASH);
		registerMapping(GUARDIAN_MUMMY, NpcID.NTK_MUMMY_GUARDIAN, NpcID.NTK_MUMMY_GUARDIAN_DUMMY);

		// Cave bugs and dark beasts, by id only. The larva is still its 2005 self
		registerMapping(CAVE_BUG, NpcID.SWAMP_CAVE_BUG);
		registerMapping(GIANT_CAVE_BUG, NpcID.MOLANISK_GIANT_CAVE_BUG);
		registerMapping(DARK_BEAST, NpcID.MOURNING_DARK_BEAST, NpcID.KOUREND_DARK_BEAST);
		registerMapping(CRYSTALLINE_DARK_BEAST, NpcID.CRYSTAL_DARK_BEAST);
		registerMapping(CORRUPTED_DARK_BEAST, NpcID.CRYSTAL_DARK_BEAST_HM);
		registerMapping(NIGHT_BEAST, NpcID.SUPERIOR_DARK_BEAST, NpcID.DEADMAN_BREACH_SUPERIOR_DARK_BEAST,
			NpcID.LEAGUE_SUPERIOR_DARK_BEAST);

		// Chompy birds
		registerMapping(CHOMPY_BIRD, NpcID.CHOMPYBIRD);
		registerMapping(CHOMPY_BIRD_DEAD, NpcID.CHOMPYBIRD_DEAD);
		registerMapping(CHOMPY_CHICK_POH, NpcID.POH_CHOMPYBIRD_PET);
		registerMapping(CHOMPY_CHICK_PET, NpcID.CHOMPY_BIRD_PET);
		registerMapping(JUBBLY_BIRD, NpcID._100_JUBBLY_BIRD);
		registerMapping(JUBBLY_BIRD_DEAD, NpcID._100_JUBBLY_BIRD_DEAD);
		registerMapping(JUBBLY_JIVE_BIRD, NpcID.SAILING_BT_JUBBLY_JIVE_BIRD);
		registerMapping(JUBSTER, NpcID.TOL_JUBSTER);

		// The giant family. All five are the same 2005 body with a variant head, so they share the
		// animations and differ only in their parts and their 2005 recolor pairs.
		NAME_MAPPINGS.put("hill giant", HILL_GIANT_DEFAULT);
		registerMapping(HILL_GIANT_DEFAULT,
			NpcID.GIANT, NpcID.GIANT2, NpcID.GIANT3, NpcID.GIANT4, NpcID.GIANT5, NpcID.GIANT6,
			NpcID.KOUREND_HILLGIANT
		);

		NAME_MAPPINGS.put("fire giant", FIRE_GIANT_DEFAULT);
		registerMapping(FIRE_GIANT_DEFAULT,
			NpcID.FIREGIANT, NpcID.FIREGIANT2, NpcID.FIREGIANT3,
			NpcID.FIREGIANT_BIG, NpcID.FIREGIANT_BIG2, NpcID.FIREGIANT_BIG3,
			NpcID.FIREGIANT_STRONGHOLDCAVE_1, NpcID.FIREGIANT_STRONGHOLDCAVE_2,
			NpcID.FIREGIANT_STRONGHOLDCAVE_3, NpcID.FIREGIANT_STRONGHOLDCAVE_4,
			NpcID.KOUREND_FIREGIANT1, NpcID.KOUREND_FIREGIANT2
		);

		NAME_MAPPINGS.put("ice giant", ICE_GIANT_DEFAULT);
		registerMapping(ICE_GIANT_DEFAULT,
			NpcID.ICEGIANT, NpcID.ICEGIANT2, NpcID.ICEGIANT3,
			NpcID.ICEGIANT_LOW_WANDERRANGE, NpcID.ICEGIANT_LOW_WANDERRANGE2,
			NpcID.WILD_CAVE_ICEGIANT, NpcID.WILD_CAVE_ICEGIANT2, NpcID.WILD_CAVE_ICEGIANT3
		);

		NAME_MAPPINGS.put("moss giant", MOSS_GIANT_DEFAULT);
		registerMapping(MOSS_GIANT_DEFAULT,
			NpcID.MOSSGIANT, NpcID.MOSSGIANT2, NpcID.MOSSGIANT3, NpcID.MOSSGIANT4,
			NpcID.ROVING_MOSSGIANT, NpcID.LUNAR_MOSSGIANT, NpcID.LUNAR_MOSSGIANT2,
			NpcID.KOUREND_MOSSGIANT, NpcID.PRIF_MOSSGIANT, NpcID.GB_MOSSGIANT
		);

		// WARGUILD_CYCLOPS_PET is left out - it is a pet, not the NPC
		NAME_MAPPINGS.put("cyclops", CYCLOPS_DEFAULT);
		registerMapping(CYCLOPS_DEFAULT,
			NpcID.CYCLOPS,
			NpcID.WARGUILD_CYCLOPS1, NpcID.WARGUILD_CYCLOPS2, NpcID.WARGUILD_CYCLOPS3,
			NpcID.WARGUILD_CYCLOPS4, NpcID.WARGUILD_CYCLOPS5, NpcID.WARGUILD_CYCLOPS6,
			NpcID.WARGUILD_CYCLOPS1_HIGH, NpcID.WARGUILD_CYCLOPS2_HIGH, NpcID.WARGUILD_CYCLOPS3_HIGH,
			NpcID.WARGUILD_CYCLOPS4_HIGH, NpcID.WARGUILD_CYCLOPS5_HIGH, NpcID.WARGUILD_CYCLOPS6_HIGH,
			NpcID.KOUREND_CYCLOPS1, NpcID.KOUREND_CYCLOPS2
		);

		// Cows resolve by id rather than by name alone, because the three 2005 variants are the
		// same mesh in different colors while the modern ones are separate meshes - one name row
		// cannot carry three palettes. The name row stays as the fallback for any cow not listed
		// here. "Cow (hard)" and the calves do not match the row by name at all.
		NAME_MAPPINGS.put("cow", COW_DEFAULT);
		registerMapping(COW_DEFAULT,
			NpcID.COW, NpcID.COW_BEEF, NpcID.FAIRY_COW,
			NpcID.NZONE_COW_NORMAL, NpcID.NZONE_COW_HARD
		);
		registerMapping(COW_BROWN, NpcID.COW2);
		registerMapping(COW_GREY, NpcID.COW3);
		registerMapping(COW_CALF, NpcID.COW2_CALF, NpcID.COW3_CALF, NpcID.CALF);
		registerMapping(UNICOW, NpcID.TOL_UNICOW);

		// Roosters
		NAME_MAPPINGS.put("rooster", ROOSTER);
		registerMapping(ROOSTER,
			NpcID.ROOSTER,       // Fred's farm
			NpcID.FARM_ROOSTER,  // Ernest the Chicken - the live mesh the evil chicken shares
			NpcID.MISC_ROOSTER   // Miscellania
		);

		// Oomlie bird, by id only
		registerMapping(OOMLIE_BIRD, NpcID.OOMLIE_BIRD);
		registerMapping(SWORDCHICK, NpcID.TOL_SWORDCHICK);

		// Goblins resolve by id where the color matters and by name everywhere else. The 2005
		// family is six definitions over one name, so the generated row can only ever carry one of
		// them - the same problem the cows had.
		NAME_MAPPINGS.put("goblin", GOBLIN_DEFAULT);

		// The spear-armed goblin
		registerMapping(GOBLIN_ARMED_DEFAULT,
			// Lumbridge
			NpcID.GOBLIN_ARMED, NpcID.GOBLIN_ARMED_MELEE_1,
			NpcID.GOBLIN_UNARMED_MELEE_6, NpcID.GOBLIN_UNARMED_MELEE_7,
			NpcID.GOBLIN_UNARMED_MELEE_IN_6, NpcID.GOBLIN_UNARMED_MELEE_IN_7,
			// Barbarian village and the Dwarf Cannon mine
			NpcID.FAI_BARBARIAN_GOBLIN_ARMED_1, NpcID.FAI_BARBARIAN_GOBLIN_ARMED_2,
			NpcID.FAI_BARBARIAN_GOBLIN_ARMED_3, NpcID.FAI_BARBARIAN_GOBLIN_ARMED_4,
			NpcID.MCANNON_GOBLIN_GUARD,
			NpcID.GOBLIN_ARMED_MCANNON_1, NpcID.GOBLIN_ARMED_MCANNON_2, NpcID.GOBLIN_ARMED_MCANNON_3,
			NpcID.GOBLIN_ARMED_MCANNON_4, NpcID.GOBLIN_ARMED_MCANNON_5,
			// The Eye of Glouphrie soldiers, and the Shield of Arrav war goblins
			NpcID.EYEGLO_GOBLIN_SOLDIER_1, NpcID.EYEGLO_GOBLIN_SOLDIER_2, NpcID.EYEGLO_GOBLIN_SOLDIER_3,
			NpcID.EYEGLO_GOBLIN_SOLDIER_4, NpcID.EYEGLO_GOBLIN_SOLDIER_5,
			NpcID.SOS_WAR_GOBLIN_ARMED, NpcID.SOS_WAR_GOBLIN_ARMED2,
			NpcID.SOS_WAR_GOBLIN_HELMET, NpcID.SOS_WAR_GOBLIN_HELMET2,
			NpcID.SOS_WAR_GOBLIN_GREEN_SOLDIER_1, NpcID.SOS_WAR_GOBLIN_GREEN_SOLDIER_2,
			// God Wars
			NpcID.GODWARS_GOBLIN1, NpcID.GODWARS_GOBLIN2, NpcID.GODWARS_GOBLIN3,
			NpcID.GODWARS_GOBLIN4, NpcID.GODWARS_GOBLIN5
		);

		// Live GOBLIN_HELMET is the level 13 goblin, and 2005 def 102 is the only level 13 goblin
		// in that cache. Both are unarmed; only the body mesh changes.
		registerMapping(GOBLIN_STRONG, NpcID.GOBLIN_HELMET);

		// Goblin Village goblins
		registerMapping(GOBLIN_GREEN,
			NpcID.GOBLIN_GREEN_SOLDIER_1, NpcID.GOBLIN_GREEN_SOLDIER_2, NpcID.GOBLIN_GREEN_SOLDIER_3,
			NpcID.GOBLIN_GREEN_SOLDIER_4, NpcID.GOBLIN_GREEN_SOLDIER_5, NpcID.GOBLIN_GREEN_SOLDIER_6,
			NpcID.GOBLIN_GREEN_SOLDIER_7, NpcID.GOBLIN_GREEN_SOLDIER_8,
			NpcID.GOBLIN_GREENARMOUR, NpcID.XMAS20_GOBLIN_GREEN,
			NpcID.SLICE_CUTSCENE_FIREBOLT_GOBLIN, NpcID.SLICE_CUTSCENE_ARROW_GOBLIN
		);
		registerMapping(GOBLIN_RED,
			NpcID.GOBLIN_RED_SOLDIER_1, NpcID.GOBLIN_RED_SOLDIER_2, NpcID.GOBLIN_RED_SOLDIER_3,
			NpcID.GOBLIN_RED_SOLDIER_4, NpcID.GOBLIN_RED_SOLDIER_5, NpcID.GOBLIN_RED_SOLDIER_6,
			NpcID.GOBLIN_RED_SOLDIER_7, NpcID.GOBLIN_RED_SOLDIER_8,
			NpcID.GOBLIN_RED_SOLDIER_UNDERGROUND, NpcID.GOBLIN_REDARMOUR, NpcID.XMAS20_GOBLIN_RED,
			NpcID.SLICE_CUTSCENE_SCARED_GOBLIN_1
		);

		// "Goblin guard" is its own 2005 name, so the row would cover it; the archetype exists only
		// to hand it the same weapon correction every other armed goblin gets.
		NAME_MAPPINGS.put("goblin guard", GOBLIN_GUARD_DEFAULT);
		registerMapping(GOBLIN_GUARD_DEFAULT, NpcID.GOBLIN_GUARD);

		// A Soul's Bane
		registerMapping(ANGRY_GOBLIN, NpcID.SOULBANE_ANGER_GOBLIN, NpcID.SOULBANE_GOBLIN);

		// The generals. Deliberately left out: GENERAL_BENTNOZE and GENERAL_WARTFACE, which live
		// still draws from defs 296 and 297
		registerMapping(GENERAL_BENTNOZE, NpcID.GENERAL_BENTNOZE_RED, NpcID.SLICE_CUTSCENE_BENTNOZE,
			NpcID.GENERAL_BENTNOZE_RED_NOOP);
		registerMapping(GENERAL_WARTFACE, NpcID.GENERAL_WARTFACE_GREEN, NpcID.SLICE_CUTSCENE_WARTFACE,
			NpcID.GENERAL_WARTFACE_GREEN_NOOP);
		// Recipe for Disaster keeps each general's seated or frozen pose
		registerMapping(bentnoze(AnimationID._100_GOB_SIT, AnimationID._100_GOB_SIT),
			NpcID._100_GENERAL_BENTNOZE);
		registerMapping(bentnoze(AnimationID._100_GOBTWO_SIT, AnimationID._100_GOBTWO_SIT),
			NpcID.HUNDRED_GOBLIN_2);
		registerMapping(bentnoze(AnimationID._100_GOBTWO_FROZE, AnimationID._100_GOBTWO_FROZE),
			NpcID.HUNDRED_GOBLIN_2_FROZEN_BASE);
		registerMapping(wartface(AnimationID._100_GOBTWO_SIT, AnimationID._100_GOBTWO_SIT),
			NpcID._100_GENERAL_WARTFACE);
		registerMapping(wartface(AnimationID._100_GOB_SIT, AnimationID._100_GOB_SIT),
			NpcID.HUNDRED_GOBLIN_1);
		registerMapping(wartface(AnimationID._100_GOB_FROZE, AnimationID._100_GOB_FROZE),
			NpcID.HUNDRED_GOBLIN_1_FROZEN_BASE);

		// Grubfoot, by armour colour
		registerMapping(GRUBFOOT_BROWN, NpcID.CATWALK_GOBLIN_BROWN, NpcID.CATWALK_GOBLIN_BROWN_NOOP,
			NpcID.SLICE_CUTSCENE_GRUBFOOT, NpcID.LOTG_GRUBFOOT, NpcID.LOTG_GRUBFOOT_FOLLOWER);
		registerMapping(GRUBFOOT_ORANGE, NpcID.CATWALK_GOBLIN_ORANGE, NpcID.CATWALK_GOBLIN_ORANGE_NOOP);
		registerMapping(GRUBFOOT_BLUE, NpcID.CATWALK_GOBLIN_BLUE, NpcID.CATWALK_GOBLIN_BLUE_NOOP);

		// The Lost Tribe cave goblins, in id order over each def run; guards by combat level.
		// Deliberately left out: Dorgesh-Kaan and its citizens, which no 2005 or 2006 cache defines
		int[] caveGoblins = {NpcID.CAVE_GOBLIN, NpcID.CAVE_GOBLIN2, NpcID.CAVE_GOBLIN3, NpcID.CAVE_GOBLIN4};
		int[] miners = {NpcID.CAVE_GOBLIN_MINER, NpcID.CAVE_GOBLIN_MINER2, NpcID.CAVE_GOBLIN_MINER3,
			NpcID.CAVE_GOBLIN_MINER4};
		int[] mining = {NpcID.CAVE_GOBLIN_MINER_MINING, NpcID.CAVE_GOBLIN_MINER2_MINING,
			NpcID.CAVE_GOBLIN_MINER3_MINING, NpcID.CAVE_GOBLIN_MINER4_MINING};
		for (int i = 0; i < caveGoblins.length; i++)
		{
			registerMapping(CAVE_GOBLINS.get(i), caveGoblins[i]);
			registerMapping(CAVE_GOBLIN_MINERS.get(i), miners[i]);
			registerMapping(CAVE_GOBLIN_MINERS_MINING.get(i), mining[i]);
		}
		registerMapping(CAVE_GOBLIN_GUARD_SPEAR, NpcID.CAVE_GOBLIN_GUARD1,
			NpcID.LOST_TRIBE_GUIDE_2OPS, NpcID.LOST_TRIBE_GUIDE_3OPS);
		registerMapping(CAVE_GOBLIN_GUARD_CLUB, NpcID.CAVE_GOBLIN_GUARD2);
		registerMapping(MISTAG, NpcID.LOST_TRIBE_MISTAG_1OP, NpcID.LOST_TRIBE_MISTAG_2OPS,
			NpcID.LOST_TRIBE_MISTAG_3OPS);
		registerMapping(MISTAG_CUTSCENE, NpcID.LOST_TRIBE_CUTSCENE_MISTAG);
		registerMapping(UR_TAG, NpcID.LOST_TRIBE_CUTSCENE_URTAG);

		// Hellhounds
		// Deliberately not registered:
		// revenant hellhounds, the reanimated hellhound, the scarred hellhounds (DT2, their own mesh),
		// and Cerberus/cerb pet
		NAME_MAPPINGS.put("hellhound", HELLHOUND_DEFAULT);
		registerMapping(HELLHOUND_DEFAULT,
			NpcID.HELLHOUND, NpcID.HELLHOUND_STRONGHOLDCAVE, NpcID.POH_HELLHOUND,
			NpcID.KOUREND_HELLHOUND, NpcID.WILD_CAVE_HELL_HOUND
		);
		registerMapping(HELLHOUND_GODWARS, NpcID.GODWARS_ANCIENT_HELLHOUND);

		// Skeleton hellhounds
		NAME_MAPPINGS.put("skeleton hellhound", SKELETON_HELLHOUND);
		registerMapping(SKELETON_HELLHOUND,
			NpcID.SKELETON_HELLHOUND,
			// Nightmare Zone. The hard one is named "Skeleton Hellhound (hard)", so only its id reaches it
			NpcID.NZONE_SKELETON_HELLHOUND_NORMAL, NpcID.NZONE_SKELETON_HELLHOUND_HARD
		);

		// Large scorpions
		NAME_MAPPINGS.put("scorpion", SCORPION_DEFAULT);
		registerMapping(SCORPION_DEFAULT,
			NpcID.SCORPION, NpcID.SOS_PEST_SCORPION, NpcID.SOS_PEST_SCORPION2
		);
		NAME_MAPPINGS.put("poison scorpion", SCORPION_DEFAULT);
		registerMapping(SCORPION_DEFAULT, NpcID.POISON_SCORPION);
		NAME_MAPPINGS.put("king scorpion", KING_SCORPION);
		registerMapping(KING_SCORPION, NpcID.KINGSCORPION);
		NAME_MAPPINGS.put("khazard scorpion", KHAZARD_SCORPION);
		registerMapping(KHAZARD_SCORPION,
			NpcID.ARENA_SCORPION, NpcID.ARENA_SCORPION_VIS, NpcID.ARENA_SCORPION_CUTSCENE
		);
		// Named plain "Scorpion", so only its id reaches the jungle variant
		registerMapping(JUNGLE_SCORPION, NpcID.MM_JUNGLE_SCORPION);
		registerMapping(CRYSTALLINE_SCORPION, NpcID.CRYSTAL_SCORPION);
		registerMapping(CORRUPTED_SCORPION, NpcID.CRYSTAL_SCORPION_HM);

		// Small scorpions
		NAME_MAPPINGS.put("pit scorpion", SMALL_SCORPION);
		NAME_MAPPINGS.put("kharid scorpion", SMALL_SCORPION);
		NAME_MAPPINGS.put("grave scorpion", SMALL_SCORPION);
		registerMapping(SMALL_SCORPION,
			NpcID.SMALLSCORPION, NpcID.GRAVE_SCORPION,
			NpcID.QUESTSCORPIONA, NpcID.QUESTSCORPIONB, NpcID.QUESTSCORPIONC,
			NpcID.TINYSCORPION
		);

		// Giant rats. The three Lumbridge gray variants need the ids registered for the recolor.
		NAME_MAPPINGS.put("giant rat", GIANT_RAT_DEFAULT);
		registerMapping(ANGRY_GIANT_RAT, NpcID.SOULBANE_ANGER_RAT, NpcID.SOULBANE_RAT, NpcID.SOULBANE_RAT2);
		registerMapping(CRYSTALLINE_RAT, NpcID.CRYSTAL_RAT);
		registerMapping(CORRUPTED_RAT, NpcID.CRYSTAL_RAT_HM);
		registerMapping(GIANT_RAT_DEFAULT,
			NpcID.GIANTRAT, NpcID.GIANTRAT2, NpcID.GIANTRAT3,
			NpcID.GIANTRAT1, NpcID.GIANTRAT1_2, NpcID.GIANTRAT1_3,
			NpcID.NEWBIEGIANTRAT, NpcID.NEWBIEGIANTRAT2, NpcID.NEWBIEGIANTRAT3,
			NpcID.SOS_FAM_GIANTRAT, NpcID.SOS_FAM_GIANTRAT2, NpcID.SOS_FAM_GIANTRAT3,
			NpcID.TUT2_GIANTRAT, NpcID.RAT_BOSS_GIANT_RAT
		);
		registerMapping(GIANT_RAT_GRAY, NpcID.GIANTRAT_GREY, NpcID.GIANTRAT_GREY2, NpcID.GIANTRAT_GREY3);

		// Underground Pass "Blessed Giant rat" NPCs
		NAME_MAPPINGS.put("blessed giant rat", GIANT_RAT_DEFAULT);
		registerMapping(GIANT_RAT_DEFAULT, NpcID.BLESSED_GIANTRAT, NpcID.BLESSED_GIANTRAT2);

		// Small spiders. The post-2005 NPCs named plain "Spider" swap too, apart from the Hallowed
		// Sepulchre ones in EXCLUDED_IDS. The variants are all named plain "Spider", so only their
		// ids reach them
		NAME_MAPPINGS.put("spider", SPIDER_DEFAULT);
		registerMapping(SPIDER_DEFAULT,
			NpcID.SPIDER, NpcID.SOS_PEST_SPIDER,
			NpcID.SPIDER_NONCOMBAT, NpcID.SPIDER_THAT_SPAWNS_VAMPYRES, NpcID.SPIDER_NOCOMBAT2,
			NpcID.AKD_SPIDER_NOOP
		);
		registerMapping(SPIDER_UPASS, NpcID.UPASS_LITTLE_SPIDER);
		registerMapping(SPIDER_MM, NpcID.MM_WAREHOUSE_SPIDER, NpcID.MM_CUTSCENE_SPIDER);
		registerMapping(SPIDER_RED, NpcID.LABORATORY_SPIDER, NpcID.LABORATORY_SPIDER_AGGRESSIVE);
		NAME_MAPPINGS.put("crypt spider", CRYPT_SPIDER);
		registerMapping(CRYPT_SPIDER, NpcID.BARROWS_SPIDER);

		// Large spiders
		NAME_MAPPINGS.put("giant spider", GIANT_SPIDER);
		registerMapping(GIANT_SPIDER,
			NpcID.GIANTSPIDER1, NpcID.GIANTSPIDER2, NpcID.SOS_PEST_GIANTSPIDER1
		);
		NAME_MAPPINGS.put("shadow spider", SHADOW_SPIDER);
		registerMapping(SHADOW_SPIDER, NpcID.SHADOW_SPIDER);
		NAME_MAPPINGS.put("blessed spider", BLESSED_SPIDER);
		registerMapping(BLESSED_SPIDER, NpcID.BLESSED_SPIDER, NpcID.BLESSED_SPIDER_KALRAG);
		NAME_MAPPINGS.put("deadly red spider", DEADLY_RED_SPIDER);
		registerMapping(DEADLY_RED_SPIDER, NpcID.DEADLY_RED_SPIDER);
		NAME_MAPPINGS.put("jungle spider", JUNGLE_SPIDER);
		registerMapping(JUNGLE_SPIDER, NpcID.JUNGLE_SPIDER, NpcID.TBWCU_JUNGLE_SPIDER);
		registerMapping(JUNGLE_SPIDER_BUSH, NpcID.TBWCU_SPIDER_APPEAR);
		registerMapping(MM_JUNGLE_SPIDER, NpcID.MM_JUNGLE_SPIDER);
		NAME_MAPPINGS.put("giant crypt spider", GIANT_CRYPT_SPIDER);
		registerMapping(GIANT_CRYPT_SPIDER, NpcID.BARROWS_GIANTSPIDER);
		NAME_MAPPINGS.put("ice spider", ICE_SPIDER);
		registerMapping(ICE_SPIDER,
			NpcID.ICE_SPIDER, NpcID.ICE_SPIDER_SHORTRANGE, NpcID.TAPO_ICE_SPIDER_SHORTRANGE
		);
		NAME_MAPPINGS.put("poison spider", POISON_SPIDER);
		registerMapping(POISON_SPIDER,
			NpcID.POISONSPIDER, NpcID.DUNGEONSPIDER, NpcID.WBR_CAVE_POISONSPIDER, NpcID.WBR_POISONSPIDER
		);

		// Bears
		NAME_MAPPINGS.put("grizzly bear", BEAR_BROWN);
		registerMapping(BEAR_BROWN, NpcID.BROWNBEAR, NpcID.WBR_BEAR);
		NAME_MAPPINGS.put("black bear", BEAR_BLACK);
		registerMapping(BEAR_BLACK, NpcID.DARKBEAR);
		registerMapping(GRIZZLY_BEAR, NpcID.REGICIDE_DARKBEAR);
		NAME_MAPPINGS.put("grizzly bear cub", GRIZZLY_BEAR_CUB_1);
		registerMapping(GRIZZLY_BEAR_CUB_1, NpcID.REGICIDE_DARKBEAR_CUB1);
		registerMapping(GRIZZLY_BEAR_CUB_2, NpcID.REGICIDE_DARKBEAR_CUB2);
		NAME_MAPPINGS.put("bear cub", BEAR_CUB_1);
		registerMapping(BEAR_CUB_1, NpcID.BROWNBEAR_CUB_1, NpcID.PRIF_GEE);
		registerMapping(BEAR_CUB_2, NpcID.BROWNBEAR_CUB_2);
		registerMapping(ANGRY_BEAR, NpcID.SOULBANE_ANGER_BEAR, NpcID.SOULBANE_BEAR);

		// Bats, by id only. The names are shared by the raids, Sepulchre and pet bats
		registerMapping(BAT, NpcID.SMALL_BAT, NpcID.SMALL_BAT_OUTDOORS, NpcID.SMALL_BAT_OUTDOORS_LOWWANDER,
			NpcID.COB_THE_BAT);
		registerMapping(GIANT_BAT, NpcID.BAT, NpcID.NON_COMBAT_BAT, NpcID.AGILITYARENA_NON_COMBAT_BAT,
			NpcID.BAT_UNAGGRESSIVE, NpcID.OLAF2_GIANT_BAT);
		registerMapping(DEATH_WING, NpcID.DEATHWING);
		registerMapping(ALBINO_BAT, NpcID.HARMLESS_ISLAND_ALBINO_BAT);
		registerMapping(CRYSTALLINE_BAT, NpcID.CRYSTAL_BAT);
		registerMapping(CORRUPTED_BAT, NpcID.CRYSTAL_BAT_HM);

		// Penguins, by id only. Every other live penguin is a Cold War one
		registerMapping(PENGUIN, NpcID.PENGUIN);
		registerMapping(MACARONI_PENGUIN, NpcID.MACARONI_PENGUIN);

		// The Skavid caves, by id only
		registerMapping(SKAVID, NpcID.SCARED_SKAVID, NpcID.SKAVIDTALKER1, NpcID.SKAVIDTALKER2,
			NpcID.SKAVIDTALKER3, NpcID.SKAVIDTALKER4, NpcID.SKAVIDTALKER5);
		registerMapping(MAD_SKAVID, NpcID.MAD_SKAVID);

		// Terrorbirds, by id only. The name would also take the Terrorbird Guards and the Mutated and
		// Warped Terrorbirds
		registerMapping(TERRORBIRD, NpcID.TERRORBIRD, NpcID.TERRORBIRD2, NpcID.TERRORBIRD3);
		registerMapping(TERRORBIRD_MOUNTED, NpcID.TERRORBIRD_MOUNTED);
		registerMapping(TERRORBIRD_MOUNTED_SPEAR,
			NpcID.TERRORBIRD_MOUNTEDSPEAR, NpcID.BATTLEFIELD_TERRORBIRD_MOUNTEDSPEAR,
			NpcID.BATTLEFIELD_TERRORBIRD_MOUNTEDSPEAR2, NpcID.BATTLEFIELD_TERRORBIRD_MOUNTEDSPEAR3
		);
		registerMapping(TERRORCHICK_MOUNTED, NpcID.ALUFT_DELIVERY_MOUNTED_TERRORCHIC);

		// Wolves and dogs, by id only. The names are shared by pets, cutscene copies and later NPCs
		registerMapping(WOLF, NpcID.WOLF, NpcID.SOS_WAR_WOLF, NpcID.SOS_WAR_WOLF2);
		registerMapping(WOLF_WHITE, NpcID.PACK_WOLF_WHITER, NpcID.WHITEWOLF_SENTRY, NpcID.WHITEWOLF,
			NpcID.PACK_WOLF, NpcID.PACK_WOLF2, NpcID.PACK_WOLF3);
		registerMapping(WOLF_FREMENNIK, NpcID.VIKING_WOLF);
		registerMapping(BIG_WOLF, NpcID.WOLFPACK_LEADER_WHITER, NpcID.WOLFPACK_LEADER, NpcID.GWENITH_WHITE_WOLF);
		registerMapping(JUNGLE_WOLF, NpcID.JUNGLE_WOLF);
		registerMapping(DESERT_WOLF, NpcID.DESERT_WOLF, NpcID.DESERT_WOLF2, NpcID.DESERT_WOLF3);
		registerMapping(DIRE_WOLF, NpcID.DIREWOLF);
		registerMapping(DIRE_WOLF_MINION, NpcID.MAG_DIREWOLF_MINION);
		registerMapping(DIRE_WOLF_ALPHA, NpcID.MAG_DIREWOLF);
		registerMapping(ICE_WOLF, NpcID.TROLLROMANCE_ICE_WOLF_1, NpcID.TROLLROMANCE_ICE_WOLF_1B);
		registerMapping(ICE_WOLF_SMALL, NpcID.TROLLROMANCE_ICE_WOLF_2, NpcID.ICE_WOLF_2);
		registerMapping(ICE_WOLF_PALE, NpcID.ICE_WOLF_1);
		registerMapping(ICE_WOLF_PALE_LARGE, NpcID.ICE_WOLF_3);
		registerMapping(ICE_WOLF_LARGE, NpcID.ICE_WOLF_4);
		registerMapping(ICE_WOLF_LONG, NpcID.ICE_WOLF_5, NpcID.ICE_WOLF_6);
		registerMapping(DOG, NpcID.DOG);
		registerMapping(GUARD_DOG,
			NpcID.GUARDDOG, NpcID.HOSIDIUS_GUARDDOG, NpcID.MURDER_MYSTERY_GUARDDOG,
			NpcID.VMQ4_JANUS_GUARD_DOG_VISIBLE, NpcID.VMQ4_JANUS_GUARD_DOG_CS
		);
		registerMapping(GUARD_DOG_POH, NpcID.POH_GUARDDOG);
		registerMapping(WILD_DOG, NpcID.DOG_WILD);
		registerMapping(WILD_DOG_SPIKED, NpcID.DOG_WILD_2);
		registerMapping(SHADOW_HOUND, NpcID.SHADOW_DOG_WILD);
		registerMapping(JACKAL, NpcID.ICS_LITTLE_JACKAL, NpcID.ICS_LITTLE_JACKAL_ALT);
		registerMapping(FOX, NpcID.VIKING_FOX);

		// Canifis, by id only: each werewolf and its human form in the same shirt
		registerMapping(WOLFMAN_RED, NpcID.CANAFIS_WEREWOLF_MAN1, NpcID.CANAFIS_WEREWOLF_MAN4,
			NpcID.CANAFIS_WEREWOLF_MAN5, NpcID.CANAFIS_WEREWOLF_MAN8);
		registerMapping(WOLFMAN_BLUE, NpcID.CANAFIS_WEREWOLF_MAN2, NpcID.CANAFIS_WEREWOLF_MAN7);
		registerMapping(WOLFMAN_GREEN, NpcID.CANAFIS_WEREWOLF_MAN3, NpcID.CANAFIS_WEREWOLF_MAN6);
		registerMapping(WOLFWOMAN_PURPLE, NpcID.CANAFIS_WEREWOLF_WOMAN3, NpcID.CANAFIS_WEREWOLF_WOMAN4,
			NpcID.CANAFIS_WEREWOLF_WOMAN12);
		registerMapping(WOLFWOMAN_YELLOW, NpcID.CANAFIS_WEREWOLF_WOMAN2, NpcID.CANAFIS_WEREWOLF_WOMAN5,
			NpcID.CANAFIS_WEREWOLF_WOMAN8, NpcID.CANAFIS_WEREWOLF_WOMAN9);
		registerMapping(WOLFWOMAN_RED, NpcID.CANAFIS_WEREWOLF_WOMAN1, NpcID.CANAFIS_WEREWOLF_WOMAN6,
			NpcID.CANAFIS_WEREWOLF_WOMAN7, NpcID.CANAFIS_WEREWOLF_WOMAN10, NpcID.CANAFIS_WEREWOLF_WOMAN11);
		registerMapping(WOLFMAN_GREEN_GODWARS, NpcID.GODWARS_ANCIENT_WEREWOLF1);
		registerMapping(WOLFMAN_BLUE_GODWARS, NpcID.GODWARS_ANCIENT_WEREWOLF2);
		registerMapping(WEREWOLF_GUARD, NpcID.WAA_WEREWOLF_GUARD);
		registerMapping(CANIFIS_MAN_RED, NpcID.CANAFIS_MAN1, NpcID.CANAFIS_MAN4, NpcID.CANAFIS_MAN5,
			NpcID.CANAFIS_MAN8);
		registerMapping(CANIFIS_MAN_BLUE, NpcID.CANAFIS_MAN2, NpcID.CANAFIS_MAN7);
		registerMapping(CANIFIS_MAN_GREEN, NpcID.CANAFIS_MAN3, NpcID.CANAFIS_MAN6);
		registerMapping(CANIFIS_WOMAN_PURPLE, NpcID.CANAFIS_WOMAN3, NpcID.CANAFIS_WOMAN4, NpcID.CANAFIS_WOMAN12);
		registerMapping(CANIFIS_WOMAN_YELLOW, NpcID.CANAFIS_WOMAN2, NpcID.CANAFIS_WOMAN5, NpcID.CANAFIS_WOMAN8,
			NpcID.CANAFIS_WOMAN9);
		registerMapping(CANIFIS_WOMAN_RED, NpcID.CANAFIS_WOMAN1, NpcID.CANAFIS_WOMAN6, NpcID.CANAFIS_WOMAN7,
			NpcID.CANAFIS_WOMAN10, NpcID.CANAFIS_WOMAN11);

		// Fishing spots. Since Sailing every shoreline spot draws 41238 on the minnow clip; the 2005
		// ripple 1491 and clips 447/448 all survive, so the cache path draws it. 2005 only knew
		// "Fishing spot" - the rod spots were renamed in 2018
		NAME_MAPPINGS.put("fishing spot", FISHING_SPOT_DEFAULT);
		NAME_MAPPINGS.put("rod fishing spot", FISHING_SPOT_DEFAULT);

		// Kalphites, by id only. A name row would also take the Clan Cup queens and anything else
		// that shares the names
		registerMapping(KALPHITE_WORKER,
			NpcID.KALPHITE_WORKER, NpcID.KALPHITE_WORKER_STRONGHOLDCAVE, NpcID.KALPHITE_WORKER_CHAMBER);
		registerMapping(KALPHITE_SOLDIER, NpcID.KALPHITE_SOLDIER, NpcID.KALPHITE_SOLDIER_STRONGHOLDCAVE);
		registerMapping(KALPHITE_SOLDIER_POH, NpcID.POH_KALPHITE_SOLDIER);
		registerMapping(KALPHITE_GUARDIAN,
			NpcID.KALPHITE_LORD, NpcID.KALPHITE_LORD_STRONGHOLDCAVE, NpcID.KALPHITE_LORD_CHAMBER);
		registerMapping(KALPHITE_LARVA, NpcID.KALPHITE_LARVA);
		registerMapping(KALPHITE_QUEEN_CRAWLING, NpcID.KALPHITE_QUEEN, NpcID.SWAN_KALPHITE_1);
		registerMapping(KALPHITE_QUEEN_AIRBORNE, NpcID.KALPHITE_FLYINGQUEEN, NpcID.SWAN_KALPHITE_2);
	}

	private static RetroNpcData createMappingData(RetroNpcMappingEntry entry)
	{
		RetroNpcCategory category = entry.getCategory();
		int attackAnim = -1;
		int defendAnim = -1;
		int deathAnim = -1;
		int miscAnim = -1;
		int[] models = entry.getModelIds();
		int stanceAnim = entry.getIdleAnim();
		int walkAnim = entry.getWalkAnim();
		// Seeded from the 2005 definition; categories below correct it where the retro and
		// modern meshes are different sizes
		int scaleXZ = entry.getScaleXZ();
		int scaleY = entry.getScaleY();

		// Scoped rather than seeded from every entry: plenty of 2005 definitions carry opcode 40
		// recolors - goblins and guards among them - and buildEntries keeps only the lowest-id row
		// per name, so forwarding wholesale would repaint a live category with one arbitrary
		// variant's colors. See categoryUsesRecolors for why these categories are the exception.
		short[] recolorFind = categoryUsesRecolors(category) ? entry.getOriginalColors() : null;
		short[] recolorReplace = categoryUsesRecolors(category) ? entry.getReplacementColors() : null;

		Set<Integer> modernAttacks = Collections.emptySet();
		Set<Integer> modernDefends = Collections.emptySet();
		Set<Integer> modernDeaths = Collections.emptySet();
		Set<Integer> modernMisc = Collections.emptySet();

		if (category == RetroNpcCategory.LESSER_DEMONS
			|| category == RetroNpcCategory.GREATER_DEMONS
			|| category == RetroNpcCategory.BLACK_DEMONS)
		{
			stanceAnim = stanceAnim != -1 ? stanceAnim : AnimationID.DEMON_READY;
			walkAnim = walkAnim != -1 ? walkAnim : AnimationID.DEMON_WALK;
			attackAnim = AnimationID.DEMON_ATTACK;
			defendAnim = AnimationID.DEMON_BLOCK;
			deathAnim = AnimationID.DEMON_DEATH;
			modernAttacks = DEMON_MODERN_ATTACKS;
			modernDefends = DEMON_MODERN_DEFENDS;
			modernDeaths = DEMON_MODERN_DEATHS;

		}
		else if (category == RetroNpcCategory.ADULT_DRAGONS)
		{
			attackAnim = AnimationID.DRAGON_ATTACK;
			// Filled for the King Black Dragon's sake - isDefendAnimation short-circuits while the
			// slot is -1, so this enables the 'defend' category
			defendAnim = AnimationID.DRAGON_BLOCK;
			modernAttacks = DRAGON_MODERN_ATTACKS;
			modernDefends = DRAGON_MODERN_DEFENDS;
			modernDeaths = DRAGON_MODERN_DEATHS;

		}
		else if (category == RetroNpcCategory.BABY_DRAGONS)
		{
			stanceAnim = stanceAnim != -1 ? stanceAnim : AnimationID.BDRAG_READY;
			walkAnim = walkAnim != -1 ? walkAnim : AnimationID.BDRAG_WALK;
		}
		else if (category == RetroNpcCategory.GOBLINS)
		{
			stanceAnim = stanceAnim != -1 ? stanceAnim : AnimationID.GOBLIN_READY;
			walkAnim = walkAnim != -1 ? walkAnim : AnimationID.GOBLIN_WALK;
			attackAnim = AnimationID.GOBLIN_ATTACK_UNARMED;
			defendAnim = AnimationID.GOBLIN_BLOCK;
			deathAnim = AnimationID.GOBLIN_DEATH;
			modernAttacks = GOBLIN_MODERN_ATTACKS;
			modernDefends = GOBLIN_MODERN_DEFENDS;
			modernDeaths = GOBLIN_MODERN_DEATHS;
		}
		else if (category == RetroNpcCategory.ZOMBIES)
		{
			stanceAnim = stanceAnim != -1 ? stanceAnim : 301;
			walkAnim = walkAnim != -1 ? walkAnim : 298;
			attackAnim = 299;
			defendAnim = 300;
			deathAnim = 302;
			modernAttacks = ZOMBIE_MODERN_ATTACKS;
			modernDefends = ZOMBIE_MODERN_DEFENDS;
			modernDeaths = ZOMBIE_MODERN_DEATHS;
		}
		else if (category == RetroNpcCategory.CHICKENS)
		{
			// The plain chicken and the undead chicken reach here; the rooster is an id-registered
			// archetype instead, because it needs a resize of its own and this branch would overwrite
			// it with the hen's. The two paths have to agree on every other slot, so both read the
			// same constants - see chicken(...).
			scaleXZ = CHICKEN_SCALE;
			scaleY = CHICKEN_SCALE;
			models = new int[]{CHICKEN_BODY};
			stanceAnim = AnimationID.CHICKEN_READY;
			walkAnim = AnimationID.CHICKEN_WALK;
			attackAnim = AnimationID.CHICKEN_ATTACK;
			defendAnim = AnimationID.CHICKEN_BLOCK;
			deathAnim = AnimationID.CHICKEN_DEATH;
			modernAttacks = CHICKEN_MODERN_ATTACKS;
			modernDefends = CHICKEN_MODERN_DEFENDS;
			modernDeaths = CHICKEN_MODERN_DEATHS;
		}
		else if (category == RetroNpcCategory.COWS)
		{
			// Only the undead cow reaches here. Every other cow is an id-registered archetype that
			// declares all six slots itself, because the three 2005 variants need three different
			// palettes and the generator keeps only the lowest-id row per name.
			attackAnim = AnimationID.COW_ATTACK;
			defendAnim = AnimationID.COW_BLOCK;
			deathAnim = AnimationID.COW_DEATH;
			miscAnim = AnimationID.COW_READY;
			modernAttacks = COW_MODERN_ATTACKS;
			modernDefends = COW_MODERN_DEFENDS;
			modernDeaths = COW_MODERN_DEATHS;
			modernMisc = COW_MODERN_MISC;
		}
		else if (category == RetroNpcCategory.HILL_GIANTS
			|| category == RetroNpcCategory.FIRE_GIANTS
			|| category == RetroNpcCategory.ICE_GIANTS
			|| category == RetroNpcCategory.MOSS_GIANTS
			|| category == RetroNpcCategory.CYCLOPS)
		{
			// The generated row already carries this family's parts. Hill giants are the exception:
			// their 2005 head 2862 is gone from the live cache, so I set the head to a Jogre head
			// (it fits the 2005 body)
			if (category == RetroNpcCategory.HILL_GIANTS)
			{
				models = new int[]{GIANT_BODY, JOGRE_HEAD};
			}
			stanceAnim = stanceAnim != -1 ? stanceAnim : AnimationID.GIANT_READY;
			walkAnim = walkAnim != -1 ? walkAnim : AnimationID.GIANT_WALK;
			attackAnim = AnimationID.GIANT_ATTACK;
			defendAnim = AnimationID.GIANT_BLOCK;
			deathAnim = AnimationID.GIANT_DEATH;
			modernAttacks = GIANT_MODERN_ATTACKS;
			modernDefends = GIANT_MODERN_DEFENDS;
			modernDeaths = GIANT_MODERN_DEATHS;
		}
		else if (category == RetroNpcCategory.GUARDS)
		{
			models = GUARD_PARTS;
			stanceAnim = 808;
			walkAnim = 819;
			attackAnim = 422;
			defendAnim = 424;
			deathAnim = 836;
			modernAttacks = GUARD_MODERN_ATTACKS;
			modernDefends = GUARD_MODERN_DEFENDS;
			modernDeaths = GUARD_MODERN_DEATHS;
		}
		else if (category == RetroNpcCategory.IMPS)
		{
			// The 2005 sequences survive at these ids; it is the animation frames behind them that were
			// re-authored for the modern rig, which is why imps need the injected data
			stanceAnim = stanceAnim != -1 ? stanceAnim : 171;
			walkAnim = walkAnim != -1 ? walkAnim : 168;
			attackAnim = 169;
			defendAnim = 170;
			deathAnim = 172;
			modernAttacks = IMP_MODERN_ATTACKS;
			modernDefends = IMP_MODERN_DEFENDS;
			modernDeaths = IMP_MODERN_DEATHS;
		}
		else if (category == RetroNpcCategory.SKELETONS)
		{
			stanceAnim = stanceAnim != -1 ? stanceAnim : 262;
			walkAnim = walkAnim != -1 ? walkAnim : 259;
			attackAnim = 260;
			defendAnim = 261;
			deathAnim = 263;
			modernAttacks = SKELETON_MODERN_ATTACKS;
			modernDefends = SKELETON_MODERN_DEFENDS;
			modernDeaths = SKELETON_MODERN_DEATHS;
		}
		else if (category == RetroNpcCategory.GHOSTS)
		{
			// Avoid putting the kibosh on the restless ghost
			if (!"restless ghost".equalsIgnoreCase(entry.getName()))
			{
				stanceAnim = stanceAnim != -1 ? stanceAnim : AnimationID.GHOST_READY;
				walkAnim = walkAnim != -1 ? walkAnim : AnimationID.GHOST_WALK;
				attackAnim = AnimationID.GHOST_ATTACK;
				defendAnim = AnimationID.GHOST_BLOCK;
				deathAnim = AnimationID.GHOST_DEATH;
			}
			modernAttacks = GHOST_MODERN_ATTACKS;
			modernDefends = GHOST_MODERN_DEFENDS;
			modernDeaths = GHOST_MODERN_DEATHS;
		}

		return RetroNpcData.builder()
			.category(category)
			.retroModelIds(models)
			.idleAnimationId(stanceAnim)
			.walkAnimationId(walkAnim)
			.attackAnimationId(attackAnim)
			.defendAnimationId(defendAnim)
			.deathAnimationId(deathAnim)
			.miscAnimationId(miscAnim)
			.scaleXZ(scaleXZ)
			.scaleY(scaleY)
			.recolors(recolorFind, recolorReplace)
			.modernAttackAnims(modernAttacks)
			.modernDefendAnims(modernDefends)
			.modernDeathAnims(modernDeaths)
			.modernMiscAnims(modernMisc)
			.chathead(entry.getChatheadModelIds())
			.chatheadKeyBase(category == RetroNpcCategory.GOBLINS ? RetroAssetBundle.GOBLIN_CHATHEAD_KEY_BASE : 0)
			.build();
	}

	public static RetroNpcData get(int npcId, String npcName)
	{
		return get(npcId, npcName, GoblinEra.RETRO_2005);
	}

	public static RetroNpcData get(int npcId, String npcName, GoblinEra era)
	{
		// Ahead of both tables: an excluded NPC must not be reachable by name either
		if (EXCLUDED_IDS.contains(npcId))
		{
			return null;
		}

		String nameLower = npcName == null ? null : npcName.toLowerCase(Locale.ROOT).trim();
		if (era == GoblinEra.RETRO_2006)
		{
			RetroNpcData goblin2006 = RetroGoblinMapping2006.get(npcId, nameLower);
			if (goblin2006 != null)
			{
				return goblin2006;
			}
		}

		RetroNpcData resolved = resolve(npcId, nameLower);
		// Eras never mix: a goblin with no row in the chosen era stays modern
		if (resolved != null && resolved.getCategory() == RetroNpcCategory.GOBLINS
			&& era != GoblinEra.RETRO_2005)
		{
			return null;
		}
		return resolved;
	}

	/** As {@link #get(int, String, GoblinEra)}, with the Frost dragon in the look asked for. */
	public static RetroNpcData get(int npcId, String npcName, GoblinEra era, FrostDragonLook frost)
	{
		RetroNpcData data = get(npcId, npcName, era);
		if (data != null && data.getCategory() == RetroNpcCategory.FROST_DRAGONS
			&& frost == FrostDragonLook.VARIANT_2)
		{
			return FROST_DRAGON_VARIANT_2;
		}
		return data;
	}

	private static RetroNpcData resolve(int npcId, String nameLower)
	{
		if (nameLower == null)
		{
			return ID_MAPPINGS.get(npcId);
		}

		RetroNpcData byName = NAME_MAPPINGS.get(nameLower);
		RetroNpcData byId = ID_MAPPINGS.get(npcId);

		if (byName != null && byName.getCategory() != null && byName.getCategory().isIdOnly())
		{
			// Sharing a name with the town guard is not enough to be one. Suppressed here rather
			// than by dropping the name row, which applyCacheDefinitions walks for the recolors
			byName = null;
		}

		if (byId != null && NAME_OVERRIDDEN_IDS.contains(npcId))
		{
			// The name alone doesn't correctly map the NPC, so the id it was registered under wins
			// outright - including over a name row in another category
			return byId;
		}

		if (byName == null)
		{
			// Modern NPCs whose names no longer match a 2005 name are still
			// swappable when their ID was explicitly registered.
			return byId;
		}

		if (byId != null && byId.getCategory() == byName.getCategory())
		{
			return byId;
		}

		return byName;
	}
}
