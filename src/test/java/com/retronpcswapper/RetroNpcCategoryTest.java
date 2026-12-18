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

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.retronpcswapper.inject.RetroAssetBundle;
import com.retronpcswapper.inject.RetroAssetCodec;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import net.runelite.api.gameval.AnimationID;
import net.runelite.api.gameval.NpcID;
import net.runelite.api.gameval.VarbitID;
import org.junit.BeforeClass;
import org.junit.Test;
import static org.junit.Assert.*;

public class RetroNpcCategoryTest
{
	@BeforeClass
	public static void setUp() throws Exception
	{
		// Load mappings from the bundled JSON resource, exactly as the plugin does
		// at startup - no local 2005 cache needed to run this suite.
		RetroNpcMapping.load(loadCommittedEntries());
	}

	/**
	 * Reads the shipped resource the way the plugin does at startup.
	 */
	private static List<RetroNpcMappingEntry> loadCommittedEntries() throws Exception
	{
		try (InputStream in = RetroNpcSwapperPlugin.class.getResourceAsStream("npc-mappings.json"))
		{
			assertNotNull("npc-mappings.json resource missing - run ./gradlew generateNpcMappings", in);
			return new Gson().fromJson(
				new InputStreamReader(in, StandardCharsets.UTF_8),
				new TypeToken<List<RetroNpcMappingEntry>>() {}.getType());
		}
	}

	/**
	 * Lesser demons need injected geometry, and not for the reason the code used to give. The
	 * 2005 sequences survive under DEMON_* gameval names; it is the mesh that is gone. Model 2943
	 * resolves in the live cache but holds a 1000-vertex asset where the 2005 lesser demon is 428,
	 * and a scan of all 61874 live models finds the retro mesh at no id - the 29 August 2006
	 * graphical update replaced it, before the snapshot OSRS descends from. The mapping is still
	 * asserted here because it resolves by name and must stay internally correct.
	 */
	@Test
	public void testLesserDemonsCategory()
	{
		RetroNpcData lesserDemon = RetroNpcMapping.get(NpcID.LESSER_DEMON, "Lesser demon");
		assertNotNull("Lesser demon mapping must exist", lesserDemon);
		assertEquals(RetroNpcCategory.LESSER_DEMONS, lesserDemon.getCategory());
		assertArrayEquals(new int[]{2943}, lesserDemon.getRetroModelIds());
		assertEquals(AnimationID.DEMON_READY, lesserDemon.getIdleAnimationId());
		assertEquals(AnimationID.DEMON_WALK, lesserDemon.getWalkAnimationId());
		assertEquals(AnimationID.DEMON_ATTACK, lesserDemon.getAttackAnimationId());
		assertEquals(AnimationID.DEMON_BLOCK, lesserDemon.getDefendAnimationId());
		assertEquals(AnimationID.DEMON_DEATH, lesserDemon.getDeathAnimationId());

		int[] lesserIds = {
			NpcID.LESSER_DEMON, NpcID.LESSER_DEMON2, NpcID.LESSER_DEMON3, NpcID.LESSER_DEMON4, NpcID.LESSER_DEMON5,
			NpcID.DRAGONSLAYER_DEMON, NpcID.KOUREND_LESSER_DEMON1, NpcID.KOUREND_LESSER_DEMON2,
			NpcID.LESSER_DEMON_SLAYERCAVE_1, NpcID.LESSER_DEMON_SLAYERCAVE_2, NpcID.LESSER_DEMON_SLAYERCAVE_3,
			NpcID.WILD_CAVE_LESSER_DEMON, NpcID.WILD_CAVE_LESSER_DEMON2, NpcID.WILD_CAVE_LESSER_DEMON3,
			NpcID.DT2_SCAR_MAZE_MAGE_DEMON_NORMAL, NpcID.DT2_SCAR_MAZE_MELEE_DEMON_NORMAL,
			NpcID.DT2_SCAR_MAZE_RANGED_DEMON_NORMAL, NpcID.DT2_SCAR_LESSER_DEMON_1};
		for (int id : lesserIds)
		{
			RetroNpcData mapped = RetroNpcMapping.get(id, "Lesser demon");
			assertNotNull("Lesser demon ID " + id + " must be mapped", mapped);
			assertEquals(RetroNpcCategory.LESSER_DEMONS, mapped.getCategory());
		}

		// Only the DEMON_UPDATE_* rig and the DEMONS_* set are modern. The plain Lesser demon
		// definitions (2005-2008, 2018) still carry standingAnim 66 / walkingAnim 63, so the
		// 2005 sequences are what the live game already plays; the update rig belongs to the
		// Lesser Demon Champion and its kin.
		assertTrue(lesserDemon.isAttackAnimation(1528));
		assertTrue(lesserDemon.isAttackAnimation(4644));
		assertTrue(lesserDemon.isAttackAnimation(4678));
		assertTrue(lesserDemon.isAttackAnimation(4679));
		assertTrue(lesserDemon.isAttackAnimation(4680));
		assertTrue(lesserDemon.isDefendAnimation(4676));
		assertTrue(lesserDemon.isDeathAnimation(AnimationID.DEMON_UPDATE_DEATH));
		assertTrue(lesserDemon.isDeathAnimation(1530));

		// The DT2_SCAR_MAZE mage and ranged demons register to this archetype, so their cast
		// and swipe must be intercepted too
		assertTrue(lesserDemon.isAttackAnimation(AnimationID.DEMON_UPDATE_SWIPE));
		assertTrue(lesserDemon.isAttackAnimation(AnimationID.DEMON_UPDATE_FIREBALL_CAST));

		// The retro sequences are the swap targets, never anims to intercept. Listing them made
		// the plugin re-swap its own output - the bug the ghost sets carried before PR #3.
		assertFalse(lesserDemon.isAttackAnimation(AnimationID.DEMON_ATTACK));
		assertFalse(lesserDemon.isDefendAnimation(AnimationID.DEMON_BLOCK));
		assertFalse(lesserDemon.isDeathAnimation(AnimationID.DEMON_DEATH));
		assertFalse(lesserDemon.isDeathAnimation(AnimationID.DEMON_DEATH_GREATER));

		// Walk/ready/casting sequences (63, 66, 69, 1526, 1527) must not be
		// intercepted, and skeleton-update anims (5485/5489/5491) no longer
		// bleed into the demon sets after the gameval re-curation
		assertFalse(lesserDemon.isAttackAnimation(63));
		assertFalse(lesserDemon.isAttackAnimation(66));
		assertFalse(lesserDemon.isAttackAnimation(69));
		assertFalse(lesserDemon.isAttackAnimation(1527));
		assertFalse(lesserDemon.isDefendAnimation(1526));
		assertFalse(lesserDemon.isAttackAnimation(5485));
		assertFalse(lesserDemon.isDefendAnimation(5489));
		assertFalse(lesserDemon.isDeathAnimation(5491));
		assertFalse(lesserDemon.isAttackAnimation(99999));
	}

	@Test
	public void testGreaterDemonsCategory()
	{
		RetroNpcData greaterDemon = RetroNpcMapping.get(NpcID.GREATER_DEMON, "Greater demon");
		assertNotNull("Greater demon mapping must exist", greaterDemon);
		assertEquals(RetroNpcCategory.GREATER_DEMONS, greaterDemon.getCategory());
		assertArrayEquals(new int[]{2942}, greaterDemon.getRetroModelIds());
		assertEquals(AnimationID.DEMON_READY, greaterDemon.getIdleAnimationId());
		assertEquals(AnimationID.DEMON_WALK, greaterDemon.getWalkAnimationId());
		assertEquals(AnimationID.DEMON_ATTACK, greaterDemon.getAttackAnimationId());
		assertEquals(AnimationID.DEMON_BLOCK, greaterDemon.getDefendAnimationId());
		assertEquals(AnimationID.DEMON_DEATH, greaterDemon.getDeathAnimationId());

		int[] greaterIds = {
			NpcID.GREATER_DEMON, NpcID.GREATER_DEMON2, NpcID.GREATER_DEMON3, NpcID.GREATER_DEMON4, NpcID.GREATER_DEMON5,
			NpcID.GREATER_DEMON_STRONGHOLDCAVE_1, NpcID.GREATER_DEMON_STRONGHOLDCAVE_2, NpcID.GREATER_DEMON_STRONGHOLDCAVE_3,
			NpcID.KOUREND_GREATER_DEMON1, NpcID.KOUREND_GREATER_DEMON2, NpcID.KOUREND_GREATER_DEMON3,
			NpcID.WILD_CAVE_GREATER_DEMON, NpcID.WILD_CAVE_GREATER_DEMON2, NpcID.WILD_CAVE_GREATER_DEMON3,
			NpcID.DT2_SCAR_GREATER_DEMON_1};
		for (int id : greaterIds)
		{
			RetroNpcData mapped = RetroNpcMapping.get(id, "Greater demon");
			assertNotNull("Greater demon ID " + id + " must be mapped", mapped);
			assertEquals(RetroNpcCategory.GREATER_DEMONS, mapped.getCategory());
		}

		assertTrue(greaterDemon.isAttackAnimation(4679));
		assertTrue(greaterDemon.isDefendAnimation(4676));
		assertTrue(greaterDemon.isDeathAnimation(AnimationID.DEMON_UPDATE_DEATH));
		// 68 is DEMON_DEATH_GREATER, a surviving 2005 sequence, not a modern one
		assertFalse(greaterDemon.isDeathAnimation(AnimationID.DEMON_DEATH_GREATER));
	}

	@Test
	public void testBlackDemonsCategory()
	{
		RetroNpcData blackDemon = RetroNpcMapping.get(NpcID.BLACK_DEMON, "Black demon");
		assertNotNull("Black demon mapping must exist", blackDemon);
		assertEquals(RetroNpcCategory.BLACK_DEMONS, blackDemon.getCategory());
		assertArrayEquals(new int[]{2942}, blackDemon.getRetroModelIds());
		assertEquals(AnimationID.DEMON_READY, blackDemon.getIdleAnimationId());
		assertEquals(AnimationID.DEMON_WALK, blackDemon.getWalkAnimationId());
		assertEquals(AnimationID.DEMON_ATTACK, blackDemon.getAttackAnimationId());
		assertEquals(AnimationID.DEMON_BLOCK, blackDemon.getDefendAnimationId());
		assertEquals(AnimationID.DEMON_DEATH, blackDemon.getDeathAnimationId());

		int[] blackIds = {
			NpcID.BLACK_DEMON, NpcID.BLACK_DEMON2, NpcID.BLACK_DEMON3, NpcID.BLACK_DEMON4, NpcID.BLACK_DEMON5,
			NpcID.BLACK_DEMON_STRONGHOLDCAVE_1, NpcID.BLACK_DEMON_STRONGHOLDCAVE_2, NpcID.BLACK_DEMON_STRONGHOLDCAVE_3,
			NpcID.BLACK_DEMON_STRONGHOLDCAVE_4, NpcID.BLACK_DEMON_STRONGHOLDCAVE_5,
			NpcID.GRANDTREE_BLACKDEMON, NpcID.NZONE_GRANDTREE_BLACKDEMON_HARD, NpcID.NZONE_GRANDTREE_BLACKDEMON_NORMAL,
			NpcID.KOUREND_BLACK_DEMON_1, NpcID.KOUREND_BLACK_DEMON_2,
			NpcID.WILD_CAVE_BLACK_DEMON, NpcID.WILD_CAVE_BLACK_DEMON2, NpcID.WILD_CAVE_BLACK_DEMON3,
			NpcID.DT2_SCAR_BLACK_DEMON_1};
		for (int id : blackIds)
		{
			RetroNpcData mapped = RetroNpcMapping.get(id, "Black demon");
			assertNotNull("Black demon ID " + id + " must be mapped", mapped);
			assertEquals(RetroNpcCategory.BLACK_DEMONS, mapped.getCategory());
		}

		assertTrue(blackDemon.isAttackAnimation(4678));
		assertTrue(blackDemon.isDefendAnimation(AnimationID.DEMON_UPDATE_DEFEND));
		assertTrue(blackDemon.isDeathAnimation(AnimationID.DEMON_UPDATE_DEATH));
		assertFalse(blackDemon.isDefendAnimation(AnimationID.DEMON_BLOCK));
		assertFalse(blackDemon.isDeathAnimation(AnimationID.DEMON_DEATH));
	}

	/** Feb-2005 def 1472: the greater demon mesh, resized and recolored. */
	@Test
	public void testJungleDemon()
	{
		for (int id : new int[]{NpcID.MM_DEMON, NpcID.NZONE_MM_DEMON_HARD, NpcID.NZONE_MM_DEMON_NORMAL})
		{
			RetroNpcData demon = RetroNpcMapping.get(id, "Jungle Demon");
			assertSame("Jungle Demon ID " + id, RetroNpcMapping.JUNGLE_DEMON, demon);
			assertSame(RetroNpcMapping.JUNGLE_DEMON, RetroNpcMapping.get(id, null));
		}

		RetroNpcData demon = RetroNpcMapping.JUNGLE_DEMON;
		assertEquals(RetroNpcCategory.GREATER_DEMONS, demon.getCategory());
		assertArrayEquals(new int[]{2942}, demon.getRetroModelIds());
		assertArrayEquals(new int[]{2942}, demon.getInjectedModelIds());
		assertEquals(150, demon.getScaleXZ());
		assertEquals(140, demon.getScaleY());
		assertArrayEquals(new short[]{918, 115, 898, 929, 900, 0}, demon.getOriginalColors());
		assertArrayEquals(new short[]{14746, 9034, 9034, 14622, 9034, 555}, demon.getReplacementColors());
		assertFalse(demon.hasChathead());
		assertDemonAnimations(demon);

		// Not reachable by name
		assertNull(RetroNpcMapping.get(99995, "Jungle Demon"));
		assertGreaterDemonUnchanged();
	}

	/** Nov-2005 def 2919: its own mesh 9990 on the demon clips. */
	@Test
	public void testAgrithNaar()
	{
		for (int id : new int[]{NpcID.AGRITH_NAAR, NpcID.NZONE_AGRITH_NAAR_HARD, NpcID.NZONE_AGRITH_NAAR_NORMAL})
		{
			RetroNpcData agrith = RetroNpcMapping.get(id, "Agrith Naar");
			assertSame("Agrith Naar ID " + id, RetroNpcMapping.AGRITH_NAAR, agrith);
			assertSame(RetroNpcMapping.AGRITH_NAAR, RetroNpcMapping.get(id, null));
		}

		RetroNpcData agrith = RetroNpcMapping.AGRITH_NAAR;
		assertEquals(RetroNpcCategory.GREATER_DEMONS, agrith.getCategory());
		assertArrayEquals(new int[]{9990}, agrith.getRetroModelIds());
		assertArrayEquals(new int[]{9990}, agrith.getInjectedModelIds());
		assertEquals(0, agrith.getAssetKeyBase());
		assertEquals(190, agrith.getScaleXZ());
		assertEquals(190, agrith.getScaleY());
		assertFalse(agrith.hasRecolors());
		assertFalse(agrith.hasChathead());
		assertDemonAnimations(agrith);

		// Live stands and walks on the update rig; the 2005 idle and walk replace them outright
		assertNotEquals(AnimationID.DEMON_UPDATE_READY, agrith.getIdleAnimationId());
		assertNotEquals(AnimationID.DEMON_UPDATE_WALK, agrith.getWalkAnimationId());

		assertNull(RetroNpcMapping.get(99995, "Agrith Naar"));
		assertGreaterDemonUnchanged();
	}

	private static void assertDemonAnimations(RetroNpcData demon)
	{
		assertEquals(AnimationID.DEMON_READY, demon.getIdleAnimationId());
		assertEquals(AnimationID.DEMON_WALK, demon.getWalkAnimationId());
		assertEquals(AnimationID.DEMON_ATTACK, demon.getAttackAnimationId());
		assertEquals(AnimationID.DEMON_BLOCK, demon.getDefendAnimationId());
		assertEquals(AnimationID.DEMON_DEATH, demon.getDeathAnimationId());
		for (int anim : RetroNpcMapping.DEMON_MODERN_ATTACKS)
		{
			assertTrue("attack " + anim, demon.isAttackAnimation(anim));
		}
		for (int anim : RetroNpcMapping.DEMON_MODERN_DEFENDS)
		{
			assertTrue("defend " + anim, demon.isDefendAnimation(anim));
		}
		for (int anim : RetroNpcMapping.DEMON_MODERN_DEATHS)
		{
			assertTrue("death " + anim, demon.isDeathAnimation(anim));
		}
		assertFalse(demon.isAttackAnimation(AnimationID.DEMON_ATTACK));
		assertFalse(demon.isDefendAnimation(AnimationID.DEMON_BLOCK));
		assertFalse(demon.isDeathAnimation(AnimationID.DEMON_DEATH));
	}

	/** The plain greater demon keeps its name row's 110 scale and no recolours. */
	private static void assertGreaterDemonUnchanged()
	{
		RetroNpcData greater = RetroNpcMapping.get(NpcID.GREATER_DEMON, "Greater demon");
		assertNotNull(greater);
		assertNotSame(RetroNpcMapping.JUNGLE_DEMON, greater);
		assertNotSame(RetroNpcMapping.AGRITH_NAAR, greater);
		assertEquals(RetroNpcCategory.GREATER_DEMONS, greater.getCategory());
		assertArrayEquals(new int[]{2942}, greater.getRetroModelIds());
		assertEquals(110, greater.getScaleXZ());
		assertEquals(110, greater.getScaleY());
		assertFalse(greater.hasRecolors());
	}

	@Test
	public void testDragonsCategory()
	{
		RetroNpcData blueDragon = RetroNpcMapping.get(55, "Blue dragon");
		assertNotNull("Blue dragon mapping must exist", blueDragon);
		assertEquals(RetroNpcCategory.ADULT_DRAGONS, blueDragon.getCategory());
		assertTrue("Blue dragon should have models", blueDragon.getRetroModelIds().length > 0);

		// The ranged attack (1990) is the one post-2005 sequence, so it is the only one swapped,
		// and it swaps to the 2005 melee attack (80)
		assertTrue(blueDragon.isAttackAnimation(1990));
		assertEquals(AnimationID.DRAGON_ATTACK, blueDragon.getAttackAnimationId());

		// Dragons kept their 2005 sequences, so these must play through untouched. Rewriting them
		// turned every melee and firebreath attack into a head attack.
		assertFalse("melee attack is already the retro sequence", blueDragon.isAttackAnimation(80));
		assertFalse("head attack is already the retro sequence", blueDragon.isAttackAnimation(91));
		assertFalse(blueDragon.isAttackAnimation(81));
		assertFalse(blueDragon.isAttackAnimation(82));
		assertFalse(blueDragon.isAttackAnimation(83));

		// Death needs no swap at all, so that slot is -1 and short-circuits
		assertEquals(-1, blueDragon.getDeathAnimationId());
		assertFalse(blueDragon.isDeathAnimation(92));

		// The defend slot is filled for KBD's sake - it is the one adult dragon
		// with a post-2005 block, DRAGON_BLOCK_KBD 4638. A chromatic dragon carries the slot but
		// never reaches the override, because it only fires on an id in DRAGON_MODERN_DEFENDS and
		// an ordinary dragon already blocks on the 2005 sequence.
		assertEquals(AnimationID.DRAGON_BLOCK, blueDragon.getDefendAnimationId());
		assertFalse("block 89 is already the retro sequence", blueDragon.isDefendAnimation(89));
		assertTrue(blueDragon.isDefendAnimation(AnimationID.DRAGON_BLOCK_KBD));

		// Walk (79) and ready (90) are pose sequences, never combat anims
		assertFalse(blueDragon.isAttackAnimation(79));
		assertFalse(blueDragon.isDefendAnimation(90));
		assertFalse(blueDragon.isAttackAnimation(99999));
	}

	/**
	 * The metal dragons are the same category on a different 2005 mesh set: three parts rather
	 * than two, and three opcode 40 pairs rather than one, because every metal is one greyscale
	 * mesh told apart entirely by colour. They resolve by name like the chromatics - ADULT_DRAGONS
	 * is not an id-only category. Bronze, iron and steel come off their generated rows; mithril,
	 * adamant and rune postdate the 2005 cache, so they are static archetypes on the same mesh, slots
	 * and sequences, with colours taken from the live dragons.
	 */
	@Test
	public void testMetalDragonsCategory()
	{
		int[] ids = {NpcID.BRONZE_DRAGON, NpcID.IRON_DRAGON, NpcID.STEEL_DRAGON,
			NpcID.BRUT_MITHRIL_DRAGON, NpcID.ADAMANT_DRAGON, NpcID.RUNE_DRAGON};
		String[] names = {"Bronze dragon", "Iron dragon", "Steel dragon",
			"Mithril dragon", "Adamant dragon", "Rune dragon"};

		Set<List<Short>> palettes = new HashSet<>();
		for (int i = 0; i < ids.length; i++)
		{
			RetroNpcData dragon = RetroNpcMapping.get(ids[i], names[i]);
			assertNotNull(names[i] + " mapping must exist", dragon);
			assertEquals(RetroNpcCategory.ADULT_DRAGONS, dragon.getCategory());

			assertArrayEquals(names[i] + " is a three part 2005 mesh",
				new int[]{4986, 5022, 4987}, dragon.getInjectedModelIds());

			// Without the pairs all three render as the same grey lump, so this is structural
			assertTrue(names[i] + " must carry its 2005 recolors", dragon.hasRecolors());
			assertArrayEquals(new short[]{61, 33, 41}, dragon.getOriginalColors());
			assertEquals(3, dragon.getReplacementColors().length);

			List<Short> palette = new ArrayList<>();
			for (short color : dragon.getReplacementColors())
			{
				palette.add(color);
			}
			assertTrue(names[i] + " must not share a palette with another metal",
				palettes.add(palette));

			// Same policy as the chromatics: only the post-2005 ranged attack is intercepted, and
			// the retro-native sequences - firebreath included - pass straight through
			assertEquals(AnimationID.DRAGON_READY, dragon.getIdleAnimationId());
			assertEquals(AnimationID.DRAGON_WALK, dragon.getWalkAnimationId());
			assertEquals(AnimationID.DRAGON_ATTACK, dragon.getAttackAnimationId());
			assertTrue(dragon.isAttackAnimation(AnimationID.DRAGON_RANGED_ATTACKS));
			for (int retroNative : new int[]{80, 81, 82, 83, 84, 91})
			{
				assertFalse("sequence " + retroNative + " is already the retro one",
					dragon.isAttackAnimation(retroNative));
			}
			// The defend slot is category-wide, filled for the King Black Dragon's post-2005
			// block; a metal dragon carries it but never sends 4638, so it never fires
			assertEquals(AnimationID.DRAGON_BLOCK, dragon.getDefendAnimationId());
			assertFalse(names[i] + " blocks on the retro sequence already",
				dragon.isDefendAnimation(AnimationID.DRAGON_BLOCK));
			assertEquals(-1, dragon.getDeathAnimationId());
		}
	}

	/**
	 * The live mithril dragon is bronze's mesh family at widthScale 110; the live adamant and rune
	 * meshes span the same extent as bronze and steel, so they keep full size despite their
	 * 5-tile footprint.
	 */
	@Test
	public void testLaterMetalDragonsScaleAndVariants()
	{
		RetroNpcData mithril = RetroNpcMapping.get(NpcID.BRUT_MITHRIL_DRAGON, "Mithril dragon");
		assertEquals(110, mithril.getScaleXZ());
		assertEquals(110, mithril.getScaleY());

		// Its magic and ranged attacks are the brutal dragons' cast, a post-2005 sequence, and play
		// the fire breath adamant and rune use for theirs
		assertTrue(mithril.isAttackAnimation(AnimationID.BRUT_DRAGON_CASTING));
		assertEquals(AnimationID.DRAGON_FIREBREATH_ALL_ATTACK,
			mithril.getAttackAnimationFor(AnimationID.BRUT_DRAGON_CASTING));
		// The fire breath itself is 2005-native and still plays through, as does the melee attack
		assertFalse(mithril.isAttackAnimation(AnimationID.DRAGON_FIREBREATH_ALL_ATTACK));
		assertEquals(AnimationID.DRAGON_ATTACK, mithril.getAttackAnimationFor(AnimationID.DRAGON_RANGED_ATTACKS));

		for (String name : new String[]{"Adamant dragon", "Rune dragon"})
		{
			RetroNpcData dragon = RetroNpcMapping.get(-1, name);
			assertEquals(name + " keeps full size", 128, dragon.getScaleXZ());
			assertEquals(name + " keeps full size", 128, dragon.getScaleY());
		}

		// The Dragon Slayer II and Lithkren variants share the names, so they take the same data
		assertSame(mithril, RetroNpcMapping.get(NpcID.DS2_MITHRIL_DRAGON, "Mithril dragon"));
		assertSame(RetroNpcMapping.get(NpcID.ADAMANT_DRAGON, "Adamant dragon"),
			RetroNpcMapping.get(NpcID.DS2_ADAMANT_DRAGON, "Adamant dragon"));
		assertSame(RetroNpcMapping.get(NpcID.RUNE_DRAGON, "Rune dragon"),
			RetroNpcMapping.get(NpcID.DS2_RUNE_DRAGON, "Rune dragon"));

		// The rune dragon's electrovortex is a separate, unnamed NPC on a different mesh
		assertNull(RetroNpcMapping.get(NpcID.RUNE_DRAGON_ELECTOVORTEX, null));
	}

	/**
	 * Brutal dragons postdate the 2005 cache, so each wears the chromatic mesh of its colour, told
	 * apart from the plain dragon by saturation - or, for black, by a saturated accent.
	 */
	@Test
	public void testBrutalDragonsCategory()
	{
		String[] colors = {"green", "blue", "red", "black"};
		int[][] ids = {
			{NpcID.BRUT_GREEN_DRAGON, NpcID.DS2_BRUT_GREEN_DRAGON},
			{NpcID.KOUREND_BLUE_DRAGON, NpcID.BRUTAL_BLUE_DRAGON_TAPOYAUIK},
			{NpcID.KOUREND_RED_DRAGON, NpcID.DS2_BRUT_RED_DRAGON},
			{NpcID.KOUREND_BLACK_DRAGON, NpcID.DS2_BRUT_BLACK_DRAGON_CUTSCENE, NpcID.DS2_BRUT_BLACK_DRAGON},
		};

		Set<List<Short>> palettes = new HashSet<>();
		for (int i = 0; i < colors.length; i++)
		{
			String name = "Brutal " + colors[i] + " dragon";
			RetroNpcData brutal = RetroNpcMapping.get(ids[i][0], name);
			assertNotNull(name + " mapping must exist", brutal);
			assertEquals(RetroNpcCategory.ADULT_DRAGONS, brutal.getCategory());
			assertArrayEquals(name + " wears the chromatic mesh",
				new int[]{2853, 2854}, brutal.getInjectedModelIds());
			assertEquals(128, brutal.getScaleXZ());
			assertEquals(128, brutal.getScaleY());

			for (int id : ids[i])
			{
				assertSame(name + " variant " + id, brutal, RetroNpcMapping.get(id, name));
			}

			assertEquals(AnimationID.DRAGON_READY, brutal.getIdleAnimationId());
			assertEquals(AnimationID.DRAGON_WALK, brutal.getWalkAnimationId());
			assertEquals(AnimationID.DRAGON_ATTACK, brutal.getAttackAnimationId());
			assertEquals(AnimationID.DRAGON_FIREBREATH_ALL_ATTACK,
				brutal.getAttackAnimationFor(AnimationID.BRUT_DRAGON_CASTING));
			assertEquals(AnimationID.DRAGON_ATTACK,
				brutal.getAttackAnimationFor(AnimationID.DRAGON_RANGED_ATTACKS));
			for (int retroNative : new int[]{80, 81, 82, 83, 84, 91})
			{
				assertFalse("sequence " + retroNative + " is already the retro one",
					brutal.isAttackAnimation(retroNative));
			}
			assertEquals(AnimationID.DRAGON_BLOCK, brutal.getDefendAnimationId());
			assertEquals(-1, brutal.getDeathAnimationId());

			String plainName = Character.toUpperCase(colors[i].charAt(0)) + colors[i].substring(1) + " dragon";
			RetroNpcData plain = RetroNpcMapping.get(-1, plainName);
			assertNotNull(plainName + " mapping must exist", plain);
			assertArrayEquals(new short[]{61}, plain.getOriginalColors());
			short plainBody = plain.getReplacementColors()[0];

			assertEquals(61, brutal.getOriginalColors()[0]);
			short body = brutal.getReplacementColors()[0];
			if (colors[i].equals("black"))
			{
				// Black has no hue to saturate, so the body is shared and the accent carries it
				assertEquals(plainBody, body);
				assertArrayEquals(new short[]{61, 41, 127}, brutal.getOriginalColors());
				assertTrue("the wing accent must be saturated", saturation(brutal.getReplacementColors()[1]) > 0);
				assertTrue("the trim accent must be saturated", saturation(brutal.getReplacementColors()[2]) > 0);
			}
			else
			{
				assertEquals(name + " keeps its counterpart's hue", hue(plainBody), hue(body));
				assertEquals(name + " keeps its counterpart's lightness", lightness(plainBody), lightness(body));
				assertTrue(name + " must be more saturated than " + plainName,
					saturation(body) > saturation(plainBody));
			}

			assertTrue(name + " must not share a palette", palettes.add(palette(brutal)));
			assertTrue(plainName + " must not share a palette", palettes.add(palette(plain)));
		}

		// Named BRUT_ in gameval, but a mithril dragon
		assertSame(RetroNpcMapping.MITHRIL_DRAGON,
			RetroNpcMapping.get(NpcID.BRUT_MITHRIL_DRAGON, "Mithril dragon"));
	}

	private static List<Short> palette(RetroNpcData data)
	{
		List<Short> palette = new ArrayList<>();
		for (short color : data.getReplacementColors())
		{
			palette.add(color);
		}
		return palette;
	}

	private static int hue(short hsl)
	{
		return (hsl >> 10) & 63;
	}

	private static int saturation(short hsl)
	{
		return (hsl >> 7) & 7;
	}

	private static int lightness(short hsl)
	{
		return hsl & 127;
	}

	/**
	 * The King Black Dragon reaches the category the same way every other adult dragon does -
	 * by name, off the generated row, with no id registration anywhere.
	 */
	@Test
	public void testKingBlackDragonCategory()
	{
		for (int id : new int[]{
			NpcID.KING_DRAGON, NpcID.CLANCUP_KING_DRAGON,
			NpcID.TWOCATS_KBD_CUTSCENE, NpcID.DEADMAN_BREACH_KING_BLACK_DRAGON})
		{
			RetroNpcData kbd = RetroNpcMapping.get(id, "King Black Dragon");
			assertNotNull("King Black Dragon mapping must exist for id " + id, kbd);
			assertEquals(RetroNpcCategory.ADULT_DRAGONS, kbd.getCategory());

			// The chromatic body wearing the three-headed head, in place of the single head 2854
			assertArrayEquals(new int[]{2853, 2855}, kbd.getInjectedModelIds());

			// The one dragon whose 2005 definition asks to be resized, and the one carrying five
			// opcode 40 pairs rather than a single body tint
			assertEquals(160, kbd.getScaleXZ());
			assertEquals(160, kbd.getScaleY());
			assertTrue(kbd.hasRecolors());
			assertArrayEquals(new short[]{61, 41, 0, 115, 127}, kbd.getOriginalColors());
			assertEquals(5, kbd.getReplacementColors().length);

			assertEquals(AnimationID.DRAGON_READY, kbd.getIdleAnimationId());
			assertEquals(AnimationID.DRAGON_WALK, kbd.getWalkAnimationId());

			// Its block is the one post-2005 sequence in the whole category
			assertTrue(kbd.isDefendAnimation(AnimationID.DRAGON_BLOCK_KBD));
			assertEquals(AnimationID.DRAGON_BLOCK, kbd.getDefendAnimationId());

			// Everything else it plays is retro-native and passes straight through
			for (int retroNative : new int[]{80, 81, 82, 83, 84, 91})
			{
				assertFalse("sequence " + retroNative + " is already the retro one",
					kbd.isAttackAnimation(retroNative));
			}
			assertTrue(kbd.isAttackAnimation(AnimationID.DRAGON_RANGED_ATTACKS));
		}

		// The wall trophies and the pet share the theme but not the name, so nothing extra is
		// needed to keep them out - "Left head" and "Prince Black Dragon" simply never match
		assertNull(RetroNpcMapping.get(NpcID.POH_MOUNTED_KBD_LEFT, "Left head"));
		assertNull(RetroNpcMapping.get(NpcID.KBD_PET, "Prince Black Dragon"));
	}

	@Test
	public void testGoblinsCategory()
	{
		RetroNpcData goblin = RetroNpcMapping.get(0, "Goblin");
		assertNotNull("Goblin mapping must exist", goblin);
		assertEquals(RetroNpcCategory.GOBLINS, goblin.getCategory());
		assertEquals(311, goblin.getIdleAnimationId());
		assertEquals(308, goblin.getWalkAnimationId());
		assertEquals(309, goblin.getAttackAnimationId());
		assertEquals(312, goblin.getDefendAnimationId());
		assertEquals(313, goblin.getDeathAnimationId());

		// Verify modern goblin attack animations (6154 is the sergeant attack)
		assertTrue(goblin.isAttackAnimation(6184));
		assertTrue(goblin.isAttackAnimation(6185));
		assertTrue(goblin.isAttackAnimation(6188));
		assertTrue(goblin.isAttackAnimation(6154));
		assertTrue(goblin.isAttackAnimation(309));
		assertTrue(goblin.isAttackAnimation(310));

		// Verify modern goblin defend animations (6189 spear defend, 6155 sergeant defend)
		assertTrue(goblin.isDefendAnimation(6183));
		assertTrue(goblin.isDefendAnimation(6189));
		assertTrue(goblin.isDefendAnimation(6155));
		assertTrue(goblin.isDefendAnimation(312));

		// Verify modern goblin death animations (6190/6191 are spear/arrow death
		// sequences, 6156 the sergeant death)
		assertTrue(goblin.isDeathAnimation(6182));
		assertTrue(goblin.isDeathAnimation(313));
		assertTrue(goblin.isDeathAnimation(6190));
		assertTrue(goblin.isDeathAnimation(6191));
		assertTrue(goblin.isDeathAnimation(6156));

		// 6186/6153 are ready stances and death sequences must never register as
		// attacks or flinches
		assertFalse(goblin.isAttackAnimation(6186));
		assertFalse(goblin.isAttackAnimation(6153));
		assertFalse(goblin.isAttackAnimation(6190));
		assertFalse(goblin.isAttackAnimation(6191));
		assertFalse(goblin.isAttackAnimation(6156));
		assertFalse(goblin.isDefendAnimation(6156));
	}

	@Test
	public void testGuardsCategory()
	{
		// By id, not by name: "Guard" alone no longer resolves, see ID_ONLY_CATEGORIES
		RetroNpcData guard = RetroNpcMapping.get(NpcID.GUARD1, "Guard");
		assertNotNull("the registered town guard must resolve", guard);
		assertEquals(RetroNpcCategory.GUARDS, guard.getCategory());

		// Nine parts of 2005 human kit. Head 294, arms 151 and hands 254 no longer resolve to their
		// 2005 geometry in the live cache, which is what makes this category injection-only.
		assertArrayEquals(new int[]{233, 246, 294, 151, 176, 254, 185, 519, 541},
			guard.getRetroModelIds());
		assertArrayEquals(guard.getRetroModelIds(), guard.getInjectedModelIds());

		assertEquals(808, guard.getIdleAnimationId());
		assertEquals(819, guard.getWalkAnimationId());
		assertEquals(422, guard.getAttackAnimationId());
		assertEquals(424, guard.getDefendAnimationId());
		assertEquals(836, guard.getDeathAnimationId());

		// Verify Varrock/Falador Guard explicit ID mappings. Ardougne is a different costume and
		// has its own test - see testArdougneGuards.
		int[] guardIds = {
			NpcID.BIM_FAI_VARROCK_GUARD02, NpcID.BIM_FAI_VARROCK_GUARD02_F, NpcID.FAI_VARROCK_GUARD02,
			NpcID.GUARD1_VARIANT01,
			NpcID.FAI_FALADOR_GUARD1_VARIANT01, NpcID.FAI_FALADOR_GUARD3_F,
			// The base row of each family. The list above enumerates the _F and _VARIANT
			// derivatives of exactly these NPCs and used to skip the NPCs themselves.
			NpcID.GUARD1,
			NpcID.FAI_FALADOR_GUARD1, NpcID.FAI_FALADOR_GUARD3};
		for (int id : guardIds)
		{
			RetroNpcData guardById = RetroNpcMapping.get(id, "Guard");
			assertNotNull("Guard ID " + id + " must map to data", guardById);
			assertEquals(RetroNpcCategory.GUARDS, guardById.getCategory());
		}

		// Verify modern guard animations
		assertTrue(guard.isAttackAnimation(422));
		assertTrue(guard.isAttackAnimation(423));
		assertTrue(guard.isDefendAnimation(424));
		assertTrue(guard.isDeathAnimation(836));
		// A guard fights with a sword and shield, so it blocks with HUMAN_SHIELD_DEFENCE. That is
		// shipped as its own 2005 clip now and must pass straight through: intercepting it onto
		// the unarmed block 424 is what left a guard blocking with no shield raise, and nothing
		// used to fail if the interception came back.
		assertFalse("1156 ships as a 2005 clip and must not be rewritten onto the unarmed block",
			guard.isDefendAnimation(1156));

		// Falador's bow and crossbow guards are called "Guard" too, so the name table would hand
		// them the sword-and-shield kit and take the bow away. The tell is the weapon model, not
		// the stance - 3272, 3273 and 3274 carry bow 563 in the ordinary 808 idle.
		for (int excluded : new int[]{
			NpcID.FAI_FALADOR_GUARD2, NpcID.FAI_FALADOR_GUARD2_F, NpcID.FAI_FALADOR_GUARD4,
			NpcID.FAI_FALADOR_GUARD5, NpcID.FAI_FALADOR_GUARD6,
			NpcID.FAI_VARROCK_GUARD})
		{
			assertNull("guard " + excluded + " must not be swapped by id",
				RetroNpcMapping.get(excluded, null));
			assertNull("guard " + excluded + " must not be swapped by name either",
				RetroNpcMapping.get(excluded, "Guard"));
		}

		// The guards either side of them in the same family are untouched
		assertNotNull(RetroNpcMapping.get(NpcID.FAI_FALADOR_GUARD1, "Guard"));
		assertNotNull(RetroNpcMapping.get(NpcID.FAI_FALADOR_GUARD3, "Guard"));
		assertNotNull("the melee female guards carry 23179, not a bow",
			RetroNpcMapping.get(NpcID.FAI_FALADOR_GUARD3_F, "Guard"));

		// Falador's axe guard is the same character carrying different equipment, so it wears the
		// guard kit with 2005 battleaxe 550 where the rest carry sword 519. Derived after the
		// recolor graft, so losing the 2005 colors here is the thing to watch.
		RetroNpcData axeGuard = RetroNpcMapping.get(NpcID.FAI_FALADOR_GUARD3, "Guard");
		assertNotNull(axeGuard);
		assertArrayEquals(new int[]{233, 246, 294, 151, 176, 254, 185, 550, 541},
			axeGuard.getRetroModelIds());
		assertArrayEquals(axeGuard.getRetroModelIds(), axeGuard.getInjectedModelIds());
		assertEquals(RetroNpcCategory.GUARDS, axeGuard.getCategory());
		assertTrue("the axe guard must inherit the guard recolors", axeGuard.hasRecolors());
		assertEquals(guard.getDefendAnimationId(), axeGuard.getDefendAnimationId());

		// Female guards are recent content with no 2005 counterpart, so they wear the male kit -
		// and the female of the axe guard gets the axe, not the sword
		assertArrayEquals(new int[]{233, 246, 294, 151, 176, 254, 185, 550, 541},
			Objects.requireNonNull(RetroNpcMapping.get(NpcID.FAI_FALADOR_GUARD3_F, "Guard")).getRetroModelIds());
		assertArrayEquals(new int[]{233, 246, 294, 151, 176, 254, 185, 519, 541},
			Objects.requireNonNull(RetroNpcMapping.get(NpcID.FAI_FALADOR_GUARD1_F, "Guard")).getRetroModelIds());

		// The female bow guard is replaced by the male one, taken from the live cache: the archer
		// guard is 2006 content unchanged since, and head 9458 and arms 9450 have no 2005 original.
		// These are NPC 3272's own parts, so she must take the cache-backed path - the bundle's
		// 2005 clips would drive live-rigged meshes off the wrong joints.
		RetroNpcData bowGuard = RetroNpcMapping.get(NpcID.FAI_FALADOR_GUARD4_F, "Guard");
		assertNotNull("the female bow guard is swapped, not excluded", bowGuard);
		assertArrayEquals(new int[]{233, 250, 9458, 9450, 176, 28285, 185, 563, 215},
			bowGuard.getRetroModelIds());
		assertTrue("she must be built from the live cache, not the bundle",
			RetroNpcMapping.usesLiveGeometry(NpcID.FAI_FALADOR_GUARD4_F));
		assertFalse("the 2005 recolors belong to the 2005 meshes, not these",
			bowGuard.hasRecolors());
		assertFalse("no other guard takes the live path",
			RetroNpcMapping.usesLiveGeometry(NpcID.FAI_FALADOR_GUARD1));

		// and the sword guards keep the sword
		assertArrayEquals(new int[]{233, 246, 294, 151, 176, 254, 185, 519, 541},
			Objects.requireNonNull(RetroNpcMapping.get(NpcID.FAI_FALADOR_GUARD1, "Guard")).getRetroModelIds());

		// "Guard" is a job rather than a costume: 184 NPCs carry the name and only the town guard
		// wears this kit, so the category resolves by registered id and the name alone buys
		// nothing. Trolls, dwarves, elves, goblins and archers were all being swapped before.
		int[] notTownGuards = {
			NpcID.TROLL_SGUARD1, NpcID.DWARF_CITY_BLACK_GUARD1,
			NpcID.DORGESH_GUARD1, NpcID.LATHASTRAINER2, NpcID.DEADMAN_GUARD_FALADOR_RANGE_VIS};
		for (int id : notTownGuards)
		{
			assertNull("NPC " + id + " is named Guard but is not a town guard",
				RetroNpcMapping.get(id, "Guard"));
		}
		// Prifddinas's guards are elves, and swap as elves
		assertEquals(RetroNpcCategory.ELVES,
			Objects.requireNonNull(RetroNpcMapping.get(NpcID.PRIF_GUARD1, "Guard")).getCategory());

		// The Ratcatchers guards do wear the kit and were only ever reached by name, so they are
		// registered by id now rather than lost
		assertEquals(RetroNpcCategory.GUARDS,
			Objects.requireNonNull(RetroNpcMapping.get(NpcID.RATCATCHER_CHIEFGUARD, "Guard")).getCategory());
		assertEquals(RetroNpcCategory.GUARDS,
			Objects.requireNonNull(RetroNpcMapping.get(NpcID.RATCATCHER_GUARD_LEFT_INSIDE, "Guard")).getCategory());
		// 451 (chathead), 7041 (crawl), 7043 (run) and 7044 (turn) are not combat sequences
		assertFalse(guard.isAttackAnimation(451));
		assertFalse(guard.isAttackAnimation(7041));
		assertFalse(guard.isDefendAnimation(7043));
		assertFalse(guard.isDeathAnimation(7044));
	}

	/**
	 * Asserts every id in {@code ids} resolves to the same elf archetype, with its 2005 parts.
	 */
	private static void assertElves(String name, int[] parts, int... ids)
	{
		for (int id : ids)
		{
			RetroNpcData elf = RetroNpcMapping.get(id, name);
			assertNotNull(name + " " + id + " must be swapped", elf);
			assertEquals(RetroNpcCategory.ELVES, elf.getCategory());
			assertArrayEquals(name + " " + id + " wears the wrong kit", parts, elf.getRetroModelIds());
			assertArrayEquals(elf.getRetroModelIds(), elf.getInjectedModelIds());
		}
	}

	/**
	 * A Lletya elf, pinned to its Nov-2005 definition: parts, opcode 40 pairs and resize as they
	 * appear there, every lookup in the Nov key range, and the 808/819 the definition stands in.
	 */
	private static void assertNovElf(String name, int novDef, int[] parts, short[] find, short[] replace,
		int scaleXZ, int scaleY, int... ids)
	{
		assertElves(name, parts, ids);
		for (int id : ids)
		{
			RetroNpcData elf = Objects.requireNonNull(RetroNpcMapping.get(id, name));
			String label = name + " " + id + " (Nov definition " + novDef + ")";
			assertEquals(label, RetroAssetBundle.NOV_HUMAN_KEY_BASE, elf.getAssetKeyBase());
			assertArrayEquals(label, find, elf.getOriginalColors());
			assertArrayEquals(label, replace, elf.getReplacementColors());
			assertEquals(label, scaleXZ, elf.getScaleXZ());
			assertEquals(label, scaleY, elf.getScaleY());
			assertEquals(label, AnimationID.HUMAN_READY, elf.getIdleAnimationId());
			assertEquals(label, AnimationID.HUMAN_WALK_F, elf.getWalkAnimationId());
			assertEquals(label, AnimationID.HUMAN_DEATH, elf.getDeathAnimationId());
		}
	}

	@Test
	public void testElvesCategory()
	{
		// Definition 1183 (bow) and 1184 (pike), the Regicide elves
		int[] archerParts = {4014, 4018, 4022, 4024, 4044};
		int[] warriorParts = {4014, 4018, 4022, 4024, 4033};
		assertElves("Iorwerth Archer", archerParts,
			NpcID.REGICIDE_DARKELF, NpcID.REGICIDE_DARKELF4,
			NpcID.SOTE_CAVE_WARRIOR_2, NpcID.SOTE_IORWERTH_WARRIOR_1, NpcID.SOTE_IORWERTH_WARRIOR_2,
			NpcID.SOTE_UPASS_IORWERTH_WARRIOR_1, NpcID.SOTE_UPASS_IORWERTH_WARRIOR_2,
			NpcID.SOTE_IORWERTH_WARRIOR_CUTSCENE_2, NpcID.SOTE_IORWERTH_WARRIOR_CUTSCENE_4,
			NpcID.SOTE_IORWERTH_WARRIOR_CUTSCENE_9, NpcID.SOTE_IORWERTH_WARRIOR_CUTSCENE_10);
		assertElves("Iorwerth Warrior", warriorParts,
			NpcID.REGICIDE_DARKELF2, NpcID.REGICIDE_DARKELF3,
			NpcID.SOTE_CAVE_WARRIOR_1, NpcID.SOTE_IORWERTH_WARRIOR_3, NpcID.SOTE_IORWERTH_WARRIOR_4,
			NpcID.SOTE_UPASS_IORWERTH_WARRIOR_3, NpcID.SOTE_UPASS_IORWERTH_WARRIOR_4,
			NpcID.PRIF_DARKELF2, NpcID.PRIF_DARKELF3,
			NpcID.SOTE_IORWERTH_WARRIOR_CUTSCENE_1, NpcID.SOTE_IORWERTH_WARRIOR_CUTSCENE_3,
			NpcID.SOTE_IORWERTH_WARRIOR_CUTSCENE_5, NpcID.SOTE_IORWERTH_WARRIOR_CUTSCENE_6,
			NpcID.SOTE_IORWERTH_WARRIOR_CUTSCENE_7, NpcID.SOTE_IORWERTH_WARRIOR_CUTSCENE_8);

		// The named elves, each with a Song of the Elves bow form carrying 4044
		assertElves("Arianwyn", new int[]{4015, 4021, 4023, 4025, 4027},
			NpcID.REGICIDE_GOOD_ELF3, NpcID.SOTE_ARIANWYN_CUTSCENE, NpcID.SOTE_ARIANWYN_CUTSCENE_NOMOVE,
			NpcID.MOURNING_ARIANWYN_VIS);
		assertElves("Arianwyn", new int[]{4015, 4021, 4023, 4025, 4027, 4044},
			NpcID.SOTE_ARIANWYN_COMBAT, NpcID.NZONE_SOTE_ARIANWYN_NORMAL, NpcID.SOTE_ARIANWYN_CUTSCENE_BOW);
		assertElves("Islwyn", new int[]{4015, 4020, 4023, 4025},
			NpcID.ROVING_ISLWYN_1OP, NpcID.ROVING_ISLWYN_2OPS, NpcID.SOTE_ISLWYN_VIS,
			NpcID.SOTE_ISLWYN_CUTSCENE, NpcID.ISLWYN_PRIF);
		assertElves("Islwyn", new int[]{4015, 4020, 4023, 4025, 4044},
			NpcID.SOTE_ISLWYN_UPASS, NpcID.SOTE_ISLWYN_CUTSCENE_BOW, NpcID.SOTE_ISLWYN_BATTLE);
		int[] elunedParts = {4030, 4032, 4028, 4031, 4029};
		assertElves("Eluned", elunedParts,
			NpcID.ROVING_FEMALE_WOODELF_TEMP_1, NpcID.ROVING_FEMALE_WOODELF_1OP,
			NpcID.ROVING_FEMALE_WOODELF_2OP, NpcID.SOTE_ELUNED_UPASS, NpcID.SOTE_ELUNED_CUTSCENE,
			NpcID.ELUNED_PRIF);

		// Lletya, from the Nov-2005 cache: each definition's own parts, pairs and resize, all in
		// the Nov key range. The Mourning's End warriors pair with definitions 2359-2362 in id order.
		assertNovElf("Elf Warrior", 2359, new int[]{4020, 4025, 4016, 4033, 4023},
			new short[]{9152, 6449, 25886}, new short[]{8912, 7646, 7646}, 127, 120, NpcID.MOURNING_GUARD_MELEE);
		assertNovElf("Elf Warrior", 2360, new int[]{8266, 4025, 4016, 4033, 4023},
			new short[]{9137, 6449, 4550}, new short[]{9112, 7646, 6829}, 127, 120, NpcID.MOURNING_GUARD_MELEE2);
		assertNovElf("Elf Archer", 2361, new int[]{8266, 4025, 4016, 4044, 4023},
			new short[]{9152, 9137, 25886}, new short[]{8910, 5429, 7646}, 127, 120, NpcID.MOURNING_GUARD_RANGE);
		assertNovElf("Elf Archer", 2362, new int[]{8263, 4025, 4016, 4044, 4023},
			new short[]{9152, 9137, 4550}, new short[]{8910, 5429, 6699}, 128, 125, NpcID.MOURNING_GUARD_RANGE2);
		assertNovElf("Ilfeen", 1777, new int[]{4029, 4030, 4032, 3194, 4028, 4031},
			new short[]{17864, 14517, 9327}, new short[]{7845, 8753, 6478}, 128, 128,
			NpcID.ROVING_ILFEEN_1OP, NpcID.ROVING_ILFEEN_2OPS, NpcID.SOTE_ILFEEN_VIS, NpcID.SOTE_ILFEEN_CUTSCENE);
		assertNovElf("Eudav", 2352, new int[]{8264, 8268, 6975, 8267},
			new short[]{7595, 8792}, new short[]{6587, 7634}, 127, 120, NpcID.MOURNING_STORES_MAN);
		assertNovElf("Oronwen", 2353, new int[]{4030, 6981, 480, 6978, 8270},
			new short[]{7595, 8792}, new short[]{6587, 16706}, 128, 129, NpcID.MOURNING_SEAMSTRESS);
		assertNovElf("Banker", 2354, new int[]{8266, 8269, 6975, 6976},
			new short[]{107, 7595, 8792, 8652}, new short[]{7390, 7376, 7479, 5400}, 128, 128,
			NpcID.MOURNING_ELF_BANKERM);
		assertNovElf("Banker", 2355, new int[]{4030, 6980, 480, 6978, 6979},
			new short[]{107, 7595, 8792, 9137, 14517, 8652}, new short[]{7390, 7376, 7479, 4502, 7479, 6439},
			135, 130, NpcID.MOURNING_ELF_BANKERF);
		assertNovElf("Dalldav", 2356, new int[]{4021, 6977, 6975, 8267},
			new short[]{8792, 7595, 8741}, new short[]{7634, 13867, 13867}, 127, 120, NpcID.MOURNING_BOW_SELLER);
		assertNovElf("Gethin", 2357, new int[]{8357, 8263, 8268, 6975, 6976},
			new short[]{107, 7595, 8792}, new short[]{7390, 6480, 6583}, 128, 128, NpcID.MOURNING_ELVEN_COOK);
		assertNovElf("Goreu", 2363, new int[]{8266, 6977, 6975, 4023},
			new short[]{16701, 9137, 25886}, new short[]{7613, 5429, 7646}, 127, 113, NpcID.MOURNING_TOWN_ELF_1);
		assertNovElf("Ysgawyn", 2364, new int[]{4020, 8269, 6975, 8267},
			new short[]{16701, 9137, 25886, 8792, 9152}, new short[]{7613, 5429, 7646, 13762, 8101}, 132, 131,
			NpcID.SOTE_YSGAWYN_VIS);
		assertNovElf("Arvel", 2365, new int[]{4030, 6981, 480, 6978, 6979},
			new short[]{16701, 9137, 25886, 8792, 8652, 14517}, new short[]{7613, 8109, 7646, 13762, 7595, 7595},
			128, 128, NpcID.MOURNING_TOWN_ELF_3);
		assertNovElf("Mawrth", 2366, new int[]{4030, 6980, 480, 6978, 6979},
			new short[]{14517}, new short[]{7595}, 123, 110,
			NpcID.MOURNING_TOWN_ELF_4, NpcID.SOTE_MAWRTH, NpcID.SOTE_MAWRTH_CUTSCENE);
		assertNovElf("Kelyn", 2367, new int[]{4030, 6981, 6978, 6979},
			new short[]{16701, 9137, 25886}, new short[]{7613, 5429, 7646}, 128, 128,
			NpcID.MOURNING_TOWN_ELF_5_VIS, NpcID.SOTE_LADY_ITHELL_NORMAL);
		assertNovElf("Eoin", 2368, new int[]{8264, 8269, 6975, 6976},
			new short[]{9137, 8792}, new short[]{8117, 11592}, 100, 79,
			NpcID.MOURNING_ELF_KID_1, NpcID.SOTE_EOIN, NpcID.SOTE_EOIN_CUTSCENE);
		assertNovElf("Iona", 2369, new int[]{4021, 6977, 6975, 8267},
			new short[]{9137, 8792}, new short[]{8117, 11592}, 106, 87,
			NpcID.MOURNING_ELF_KID_2, NpcID.SOTE_IONA);

		// The Nov warriors fight like their Feb counterparts, but stand where their definitions do
		RetroNpcData novWarrior = Objects.requireNonNull(RetroNpcMapping.get(NpcID.MOURNING_GUARD_MELEE, "Elf Warrior"));
		assertEquals(AnimationID.HUMAN_SCYTHE_SWEEP, novWarrior.getAttackAnimationId());
		assertEquals(AnimationID.HUMAN_SPEAR_BLOCK, novWarrior.getDefendAnimationId());
		RetroNpcData novArcher = Objects.requireNonNull(RetroNpcMapping.get(NpcID.MOURNING_GUARD_RANGE, "Elf Archer"));
		assertEquals(AnimationID.HUMAN_BOW, novArcher.getAttackAnimationId());
		assertEquals(AnimationID.HUMAN_UNARMEDBLOCK, novArcher.getDefendAnimationId());

		// Elena, Feb-2005 human kit at no key base: 335 the prisoner, 715 everywhere else. Several
		// colors are past 32767 and stored as the signed shorts the palette uses
		RetroNpcData prisoner = Objects.requireNonNull(RetroNpcMapping.get(NpcID.SOTE_ELENA_PRISON, "Elena"));
		assertEquals(RetroNpcCategory.ELVES, prisoner.getCategory());
		assertArrayEquals(new int[]{390, 456, 332, 353, 440, 445}, prisoner.getRetroModelIds());
		assertArrayEquals(new short[]{8741, 25238, 6798, (short) 43072, 41}, prisoner.getOriginalColors());
		assertArrayEquals(new short[]{(short) 32962, 21838, 4502, 4550, (short) 59350},
			prisoner.getReplacementColors());
		assertEquals(0, prisoner.getAssetKeyBase());
		for (int id : new int[]{NpcID.ELENA2_VIS, NpcID.ELENAP_VIS, NpcID.SOTE_ELENA, NpcID.SOTE_ELENA_CUTSCENE,
			NpcID.SOTE_ELENA_CUTSCENE_NOMOVE, NpcID.SOTE_ELENA_CUTSCENE_RUN, NpcID.SOTE_RESISTANCE_ELENA,
			NpcID.ELENA_PRIF})
		{
			RetroNpcData elena = RetroNpcMapping.get(id, "Elena");
			assertNotNull("Elena " + id + " must be swapped", elena);
			assertArrayEquals(new int[]{390, 474, 347, 353, 438, 358}, elena.getRetroModelIds());
			assertArrayEquals(new short[]{8741, 25238, 6798, (short) 43072}, elena.getOriginalColors());
			assertArrayEquals(new short[]{(short) 32962, 21838, 4502, 4550}, elena.getReplacementColors());
			assertEquals(AnimationID.HUMAN_READY, elena.getIdleAnimationId());
			assertEquals(AnimationID.HUMAN_WALK_F, elena.getWalkAnimationId());
			assertEquals(0, elena.getAssetKeyBase());
		}
		// The wounded Elena stands in a modern pose 808 would overwrite
		assertNull(RetroNpcMapping.get(NpcID.SOTE_ELENA_HURT, "Elena"));
		assertNull(RetroNpcMapping.get(NpcID.SOTE_ELENA_CUTSCENE_HURT, "Elena"));
		// Ysgawyn's cutscene forms carry a bow his definition has no part for
		assertNull(RetroNpcMapping.get(NpcID.SOTE_YSGAWYN_CUTSCENE, "Ysgawyn"));
		assertNull(RetroNpcMapping.get(NpcID.SOTE_YSGAWYN_CUTSCENE_RUN, "Ysgawyn"));

		// Song of the Elves rebels wear the Mourning's End warriors' Nov definitions, pair for pair
		// by their live colors; the bow-carrying second body takes the bow warrior's kit
		assertSame(RetroNpcMapping.NOV_ELF_ARCHER, RetroNpcMapping.get(NpcID.SOTE_ELF_REBEL_1, "Rebel Archer"));
		assertSame(RetroNpcMapping.NOV_ELF_ARCHER, RetroNpcMapping.get(NpcID.SOTE_ELF_REBEL_CUTSCENE_3, "Rebel Archer"));
		assertSame(RetroNpcMapping.NOV_ELF_ARCHER2, RetroNpcMapping.get(NpcID.SOTE_UPASS_REBEL_WARRIOR_2, "Rebel Archer"));
		assertSame(RetroNpcMapping.NOV_ELF_WARRIOR, RetroNpcMapping.get(NpcID.SOTE_ELF_REBEL_3_UPASS, "Rebel Warrior"));
		assertSame(RetroNpcMapping.NOV_ELF_WARRIOR2, RetroNpcMapping.get(NpcID.SOTE_ELF_REBEL_CUTSCENE_5, "Rebel Warrior"));

		// Both Feb-2005 warriors stand in 813, the bow elf included, and use the plain keys
		RetroNpcData archer = Objects.requireNonNull(RetroNpcMapping.get(NpcID.REGICIDE_DARKELF, "Iorwerth Archer"));
		assertEquals(0, archer.getAssetKeyBase());
		assertEquals(AnimationID.HUMAN_STAFFREADY, archer.getIdleAnimationId());
		assertEquals(AnimationID.HUMAN_WALK_F, archer.getWalkAnimationId());
		assertEquals(AnimationID.HUMAN_BOW, archer.getAttackAnimationId());
		assertEquals(AnimationID.HUMAN_UNARMEDBLOCK, archer.getDefendAnimationId());
		assertEquals(AnimationID.HUMAN_DEATH, archer.getDeathAnimationId());

		// The live polearm elves walk on the halberd walk 1205; the pose slot is replaced, so the
		// 2005 walk is what plays and 1205 never needs a clip
		RetroNpcData warrior = Objects.requireNonNull(RetroNpcMapping.get(NpcID.REGICIDE_DARKELF2, "Iorwerth Warrior"));
		assertEquals(AnimationID.HUMAN_STAFFREADY, warrior.getIdleAnimationId());
		assertEquals(AnimationID.HUMAN_WALK_F, warrior.getWalkAnimationId());
		assertEquals(AnimationID.HUMAN_SCYTHE_SWEEP, warrior.getAttackAnimationId());
		assertEquals(AnimationID.HUMAN_SPEAR_BLOCK, warrior.getDefendAnimationId());

		RetroNpcData eluned = Objects.requireNonNull(RetroNpcMapping.get(NpcID.ROVING_FEMALE_WOODELF_TEMP_1, "Eluned"));
		assertEquals(AnimationID.HUMAN_READY, eluned.getIdleAnimationId());
		assertEquals(-1, eluned.getAttackAnimationId());

		RetroNpcData bowArianwyn = Objects.requireNonNull(RetroNpcMapping.get(NpcID.NZONE_SOTE_ARIANWYN_NORMAL, "Arianwyn"));
		assertEquals(AnimationID.HUMAN_READY, bowArianwyn.getIdleAnimationId());
		assertEquals(AnimationID.HUMAN_BOW, bowArianwyn.getAttackAnimationId());

		// Every combat id an elf is expected to play predates Feb 2005 and ships as a clip under its
		// own id, so it must pass straight through - the same rule as the guards' 1156
		for (RetroNpcData elf : new RetroNpcData[]{archer, warrior, novArcher, novWarrior})
		{
			for (int anim : new int[]{AnimationID.HUMAN_BOW, AnimationID.HUMAN_SPEAR_SPIKE,
				AnimationID.HUMAN_SPEAR_BLOCK, AnimationID.HUMAN_SCYTHE_SWEEP,
				AnimationID.HUMAN_UNARMEDBLOCK, AnimationID.HUMAN_DEATH})
			{
				assertFalse(anim + " ships as a 2005 clip and must not be intercepted",
					elf.isAttackAnimation(anim) || elf.isDefendAnimation(anim) || elf.isDeathAnimation(anim));
			}
		}

		// The 2005 opcode 40 pairs, held inline since elves have no name row to graft them from
		RetroNpcData islwyn = Objects.requireNonNull(RetroNpcMapping.get(NpcID.ROVING_ISLWYN_1OP, "Islwyn"));
		assertArrayEquals(new short[]{16701, 9152}, islwyn.getOriginalColors());
		assertArrayEquals(new short[]{16945, 111}, islwyn.getReplacementColors());
		RetroNpcData bowIslwyn = Objects.requireNonNull(RetroNpcMapping.get(NpcID.SOTE_ISLWYN_BATTLE, "Islwyn"));
		assertArrayEquals(islwyn.getReplacementColors(), bowIslwyn.getReplacementColors());
		assertArrayEquals(new short[]{16701, 9137, 4550}, eluned.getOriginalColors());
		assertArrayEquals(new short[]{25145, 8, 7062}, eluned.getReplacementColors());
		assertFalse(archer.hasRecolors());
		assertFalse(warrior.hasRecolors());
		assertFalse(bowArianwyn.hasRecolors());

		// Human kit whose parts were edited or re-bound in live, so only the bundle can draw it
		assertTrue(RetroNpcMapping.requiresInjectedGeometry(RetroNpcCategory.ELVES));
		assertTrue(RetroNpcMapping.usesInjectedGeometry(RetroNpcCategory.ELVES));
		assertFalse(RetroNpcMapping.usesLiveGeometry(NpcID.REGICIDE_DARKELF));

		// By registered id only: the names alone buy nothing
		assertNull(RetroNpcMapping.get(0, "Arianwyn"));
		assertNull(RetroNpcMapping.get(0, "Elf Warrior"));
		assertNull(RetroNpcMapping.get(0, "Iorwerth Archer"));
		assertNull(RetroNpcMapping.get(0, "Eluned"));

		// The unnamed multiloc parents stay unregistered - the client reports the named child -
		// and 890's default child is the Elven Scout. Lady Kelyn Ithell is Kelyn after Song of the
		// Elves, and the hard Arianwyn shares a registered elf's model but not the name.
		for (int id : new int[]{
			NpcID.ROVING_BOWYER, NpcID.MOURNING_TOWN_ELF_5, NpcID.SOTE_LADY_ITHELL_VILLAGE,
			NpcID.MOURNING_ARIANWYN, NpcID.SOTE_ISLWYN, NpcID.SOTE_ISLWYN_LLETYA,
			NpcID.SOTE_ISLWYN_UPASS_PRE, NpcID.SOTE_ELUNED_LLETYA, NpcID.SOTE_ARIANWYN_WATERFALL,
			NpcID.SOTE_ARIANWYN_WATERFALL_BAXTORIAN, NpcID.ROVING_FEMALE_WOODELF,
			NpcID.ROVING_FEMALE_WOODELF_TEMP,
			NpcID.MOURNING_TOWN_ELF_2, NpcID.SOTE_YSGAWYN, NpcID.SOTE_YSGAWYN_FOREST, NpcID.SOTE_ILFEEN,
			NpcID.SOTE_ILFEEN_LLETYA, NpcID.SOTE_ILFEEN_UPASS, NpcID.ILFEEN_PRIF,
			NpcID.SOTE_LADY_ITHELL_UPASS_PRE, NpcID.ELENA_PRISON, NpcID.ELENA_BASEMENT, NpcID.ELENA2,
			NpcID.ELENA_LLETYA, NpcID.ELENA_LLETYA_HQ, NpcID.ELENAP, NpcID.SOTE_ELENA_UPASS})
		{
			assertNull("multiloc parent " + id + " must not be swapped", RetroNpcMapping.get(id, null));
		}
		// Lady Kelyn Ithell is Kelyn - live draws both from one model - so she wears Kelyn's definition
		for (int id : new int[]{NpcID.SOTE_LADY_ITHELL_VIS, NpcID.SOTE_LADY_ITHELL_UPASS, NpcID.LADY_ITHELL})
		{
			assertSame(RetroNpcMapping.KELYN, RetroNpcMapping.get(id, "Lady Kelyn Ithell"));
		}
		// 8770 is Ilfeen's id family but named "Elven Scout"
		assertNull(RetroNpcMapping.get(NpcID.ROVING_ILFEEN_SCOUT, "Elven Scout"));
		assertNull(RetroNpcMapping.get(NpcID.NZONE_SOTE_ARIANWYN_HARD, "Arianwyn (hard)"));
	}

	@Test
	public void testRoundTableCategory()
	{
		Object[][] registered = {
			{RetroNpcMapping.KING_ARTHUR, new int[]{NpcID.KING_ARTHUR}},
			{RetroNpcMapping.SIR_LANCELOT, new int[]{NpcID.SIR_LANCELOT}},
			{RetroNpcMapping.SIR_GAWAIN, new int[]{NpcID.SIR_GAWAIN}},
			{RetroNpcMapping.SIR_KAY, new int[]{NpcID.SIR_KAY}},
			{RetroNpcMapping.SIR_BEDIVERE, new int[]{NpcID.SIR_BEDIVERE}},
			{RetroNpcMapping.SIR_TRISTRAM, new int[]{NpcID.SIR_TRISTRAM}},
			{RetroNpcMapping.SIR_PELLEAS, new int[]{NpcID.SIR_PELLEAS}},
			{RetroNpcMapping.SIR_LUCAN, new int[]{NpcID.SIR_LUCAN}},
			{RetroNpcMapping.SIR_PALOMEDES, new int[]{NpcID.SIR_PALOMEDES}},
			{RetroNpcMapping.SIR_MORDRED, new int[]{NpcID.SIR_MORDRED}},
			{RetroNpcMapping.RENEGADE_KNIGHT, new int[]{NpcID.RENEGADE_KNIGHT, NpcID.KR_KEEP_KNIGHT}},
			{RetroNpcMapping.SIR_PERCIVAL, new int[]{NpcID.SIR_PERCIVAL}},
			{RetroNpcMapping.KING_PERCIVAL, new int[]{NpcID.KING_PERCIVAL}},
			{RetroNpcMapping.BROTHER_GALAHAD, new int[]{NpcID.BROTHER_GALAHAD}},
			{RetroNpcMapping.MERLIN, new int[]{NpcID.MERLIN, NpcID.MERLIN2}},
			{RetroNpcMapping.MORGAN_LE_FAYE, new int[]{NpcID.MORGAN_LE_FAYE, NpcID.KR_MORGAN_CUTSCENE}},
			{RetroNpcMapping.LADY_OF_THE_LAKE, new int[]{NpcID.LADYOFTHELAKE}},
			{RetroNpcMapping.SQUIRE, new int[]{NpcID.SQUIRE, NpcID.KR_SQUIRE}}};
		for (Object[] row : registered)
		{
			RetroNpcData data = (RetroNpcData) row[0];
			assertEquals(RetroNpcCategory.ROUND_TABLE, data.getCategory());
			assertTrue(data.hasChathead());
			assertEquals(0, data.getAssetKeyBase());
			for (int id : (int[]) row[1])
			{
				assertSame("npc " + id, data, RetroNpcMapping.get(id, null));
			}
		}

		assertTrue(RetroNpcMapping.requiresInjectedGeometry(RetroNpcCategory.ROUND_TABLE));
		assertTrue(RetroNpcMapping.usesInjectedGeometry(RetroNpcCategory.ROUND_TABLE));

		// By registered id only
		assertNull(RetroNpcMapping.get(0, "King Arthur"));
		assertNull(RetroNpcMapping.get(0, "Sir Kay"));
		assertNull(RetroNpcMapping.get(0, "Merlin"));
		assertNull(RetroNpcMapping.get(0, "Squire"));

		// Knight Waves, partial models, other costumes and the multiloc parents stay vanilla
		for (int id : new int[]{
			NpcID.KR_CAM_LUCAN, NpcID.KR_CAM_PALOMEDES, NpcID.KR_CAM_LANCELOT, NpcID.KR_CAM_BEDIVERE,
			NpcID.KR_CAM_TRISTRAM, NpcID.KR_CAM_PELLEAS, NpcID.KR_CAM_GAWAIN, NpcID.KR_CAM_KAY,
			NpcID.KR_KNIGHT1, NpcID.KR_KNIGHT2, NpcID.KR_KNIGHT3, NpcID.KR_KNIGHT4, NpcID.KR_KNIGHT5,
			NpcID.KR_KNIGHT6, NpcID.KR_KNIGHT7, NpcID.KR_KNIGHT8,
			NpcID.KR_CAM_PELLEAS_JAIL, NpcID.KR_CAM_GAWAIN_JAIL, NpcID.KR_CAM_KAY_JAIL,
			NpcID.DS2_MEETING_KING_ARTHUR, NpcID.KR_ARTHUR_RESTORATION, NpcID.KR_ARTHUR_DISGUISE,
			NpcID.KR_MULTI_KING_ARTHUR, NpcID.KR_MULTI_MERLIN_JAIL, NpcID.MORGAN_PRE, NpcID.MORGAN_POST,
			NpcID.WHITE_KNIGHT_CRYPT_SQUIRE})
		{
			assertNull("npc " + id + " must not be swapped", RetroNpcMapping.get(id, null));
		}

		// Mordred fights with sword and shield, in place of the Varrock guard's set he uses live
		RetroNpcData mordred = RetroNpcMapping.SIR_MORDRED;
		assertEquals(AnimationID.HUMAN_SWORD_SLASH, mordred.getAttackAnimationFor(AnimationID.FAI_VARROCK_GUARD_ATTACK));
		assertTrue(mordred.isDefendAnimation(AnimationID.FAI_VARROCK_GUARD_DEFEND));
		assertEquals(AnimationID.HUMAN_SHIELD_DEFENCE, mordred.getDefendAnimationId());
		assertTrue(mordred.isDeathAnimation(AnimationID.FAI_VARROCK_GUARD_DEATH));
		assertEquals(AnimationID.HUMAN_DEATH, mordred.getDeathAnimationId());

		// The renegade knights carry a sword and no shield. Live they attack and die in the Varrock
		// guard's set (logged in a fight) and block in the Keep Le Faye guard's
		RetroNpcData renegade = RetroNpcMapping.RENEGADE_KNIGHT;
		assertEquals(AnimationID.HUMAN_SWORD_SLASH, renegade.getAttackAnimationFor(AnimationID.FAI_VARROCK_GUARD_ATTACK));
		assertTrue(renegade.isDefendAnimation(AnimationID.KR_KEEP_LE_FAYE_GUARD_DEFEND));
		assertEquals(AnimationID.HUMAN_SWORD_BLOCK, renegade.getDefendAnimationId());
		assertTrue(renegade.isDeathAnimation(AnimationID.FAI_VARROCK_GUARD_DEATH));
		assertEquals(AnimationID.HUMAN_DEATH, renegade.getDeathAnimationId());
	}

	@Test
	public void testVarrockCategory()
	{
		Object[][] registered = {
			{RetroNpcMapping.GYPSY_ARIS, new int[]{NpcID.ARIS, NpcID.HUNDRED_ARIS_BASE, NpcID.HUNDRED_ARIS_CUTSCENE}},
			{RetroNpcMapping.ROMEO, new int[]{NpcID.ROMEO}},
			{RetroNpcMapping.SIR_PRYSIN, new int[]{NpcID.SIR_PRYSIN, NpcID.SIR_PRYSIN_SILVERLIGHT, NpcID.DOV_PRYSIN}},
			{RetroNpcMapping.KING_ROALD, new int[]{NpcID.KING_ROALD, NpcID.KING_ROALD_CUTSCENE,
				NpcID.DS2_MEETING_KING_ROALD, NpcID.AKD_KING_ROALD_CUTSCENE, NpcID.DOV_ROALD, NpcID.SUROK_KING,
				NpcID.NZONE_SUROK_KING_HARD, NpcID.NZONE_SUROK_KING_NORMAL}},
			{RetroNpcMapping.MUGGER, new int[]{NpcID.MUGGER, NpcID.ZEAH_MUGGER}},
			{RetroNpcMapping.JAIL_MUGGER, new int[]{NpcID.JAIL_MUGGER}},
			{RetroNpcMapping.TRAMP, new int[]{NpcID.TRAMP, NpcID.TRAMPPG}},
			{RetroNpcMapping.ZAFF, new int[]{NpcID.ZAFF, NpcID.SUROK_ZAFF}}};
		for (Object[] row : registered)
		{
			RetroNpcData data = (RetroNpcData) row[0];
			assertEquals(RetroNpcCategory.VARROCK, data.getCategory());
			for (int id : (int[]) row[1])
			{
				assertSame("npc " + id, data, RetroNpcMapping.get(id, null));
			}
		}

		assertTrue(RetroNpcMapping.requiresInjectedGeometry(RetroNpcCategory.VARROCK));
		assertTrue(RetroNpcMapping.usesInjectedGeometry(RetroNpcCategory.VARROCK));

		// The muggers never talked; everyone else has their 2005 head
		assertFalse(RetroNpcMapping.MUGGER.hasChathead());
		assertFalse(RetroNpcMapping.JAIL_MUGGER.hasChathead());
		assertTrue(RetroNpcMapping.KING_ROALD.hasChathead());

		// Only the jail mugger is Nov kit
		assertEquals(RetroAssetBundle.NOV_HUMAN_KEY_BASE, RetroNpcMapping.JAIL_MUGGER.getAssetKeyBase());
		assertEquals(AnimationID.PRISONER_READY_ANGRY, RetroNpcMapping.JAIL_MUGGER.getIdleAnimationId());
		assertEquals(0, RetroNpcMapping.MUGGER.getAssetKeyBase());

		// By registered id only
		assertNull(RetroNpcMapping.get(0, "King Roald"));
		assertNull(RetroNpcMapping.get(0, "Mugger"));
		assertNull(RetroNpcMapping.get(0, "Tramp"));
		assertNull(RetroNpcMapping.get(0, "Aris"));
		assertNull(RetroNpcMapping.get(0, "Zaff"));

		// Zaff's cast on Surok
		assertEquals(AnimationID.HUMAN_CASTSTRIKE,
			RetroNpcMapping.ZAFF.getAttackAnimationFor(AnimationID.SUROK_ZAFF_SPELL_CASTING));

		for (int id : new int[]{
			NpcID.HUNDRED_ARIS, NpcID.HUNDRED_ARIS2, NpcID.VMQ1_KING_ROALD_CUTSCENE, NpcID.JAIL_MUGGER_NOOP,
			NpcID.VARLAMORE_MUGGER})
		{
			assertNull("npc " + id + " must not be swapped", RetroNpcMapping.get(id, null));
		}

		// Surok's Roald fights unarmed, in place of his own live set
		RetroNpcData roald = RetroNpcMapping.KING_ROALD;
		assertEquals(AnimationID.HUMAN_UNARMEDPUNCH, roald.getAttackAnimationFor(AnimationID.SUROK_KING_ROALD_ATTACK));
		assertEquals(AnimationID.HUMAN_UNARMEDPUNCH,
			roald.getAttackAnimationFor(AnimationID.SUROK_KING_ROALD_ATTACK_WALKMERGE));
		assertTrue(roald.isDefendAnimation(AnimationID.SUROK_KING_ROALD_IMPACT));
		assertEquals(AnimationID.HUMAN_UNARMEDBLOCK, roald.getDefendAnimationId());
		assertTrue(roald.isDeathAnimation(AnimationID.SUROK_KING_ROALD_COLLAPSE));
		assertTrue(roald.isDeathAnimation(AnimationID.SUROK_KING_ROALD_NEW_COLLAPSE));

		assertEquals(AnimationID.HUMAN_UNARMEDPUNCH, RetroNpcMapping.MUGGER.getAttackAnimationId());
		assertEquals(AnimationID.HUMAN_UNARMEDBLOCK, RetroNpcMapping.JAIL_MUGGER.getDefendAnimationId());
	}

	@Test
	public void testDarkWizardsCategory()
	{
		Object[][] registered = {
			{RetroNpcMapping.DARK_WIZARD_BEARDED, new int[]{NpcID.BEARDED_DARK_WIZARD,
				NpcID.INVRIGAR_THE_NECROMANCER, NpcID.MELZAR_THE_MAD, NpcID.FAI_DARK_WIZARD_OLD_1,
				NpcID.FAI_DARK_WIZARD_OLD_2, NpcID.QIP_DS_YOUNG_DARK_WIZARD3, NpcID.QIP_DS_YOUNG_DARK_WIZARD4}},
			{RetroNpcMapping.DARK_WIZARD_YOUNG, new int[]{NpcID.YOUNG_DARK_WIZARD,
				NpcID.FAI_DARK_WIZARD_YOUNG_1, NpcID.FAI_DARK_WIZARD_YOUNG_2, NpcID.QIP_DS_YOUNG_DARK_WIZARD1,
				NpcID.QIP_DS_YOUNG_DARK_WIZARD2}}};
		for (Object[] row : registered)
		{
			RetroNpcData data = (RetroNpcData) row[0];
			assertEquals(RetroNpcCategory.DARK_WIZARDS, data.getCategory());
			assertEquals(0, data.getAssetKeyBase());
			// Neither 2005 definition could be talked to
			assertFalse(data.hasChathead());
			for (int id : (int[]) row[1])
			{
				assertSame("npc " + id, data, RetroNpcMapping.get(id, null));
			}
		}

		assertTrue(RetroNpcMapping.requiresInjectedGeometry(RetroNpcCategory.DARK_WIZARDS));

		// By registered id only: the Kourend wizards share the name
		assertNull(RetroNpcMapping.get(0, "Dark wizard"));
		for (int id : new int[]{NpcID.ZEAH_DOCK_DARK_WIZARD, NpcID.ARCEUUS_DARKWIZARD_READING,
			NpcID.ARCEUUS_DARKWIZARD_READING_NOTALK, NpcID.QIP_DS_DARK_WIZARD_DENATH, NpcID.NECROMANCER,
			NpcID.DORGESH_DARK_WIZARD, NpcID.SANCTUARY_DARK_WIZARD})
		{
			assertNull("npc " + id + " must not be swapped", RetroNpcMapping.get(id, "Dark wizard"));
		}

		// The two differ by one part: beard 251 or chin 246
		int[] young = RetroNpcMapping.DARK_WIZARD_BEARDED.getInjectedModelIds();
		young[2] = 246;
		assertArrayEquals(young, RetroNpcMapping.DARK_WIZARD_YOUNG.getInjectedModelIds());

		// Live casts on the walk-merge copies, each to its own 2005 spell
		RetroNpcData wizard = RetroNpcMapping.DARK_WIZARD_BEARDED;
		assertEquals(AnimationID.HUMAN_READY, wizard.getIdleAnimationId());
		assertEquals(AnimationID.HUMAN_WALK_F, wizard.getWalkAnimationId());
		assertEquals(AnimationID.HUMAN_CASTSTRIKE, wizard.getAttackAnimationId());
		assertEquals(AnimationID.HUMAN_CASTSTRIKE,
			wizard.getAttackAnimationFor(AnimationID.HUMAN_CASTSTRIKE_WALKMERGE));
		assertEquals(AnimationID.HUMAN_CASTCONFUSE,
			wizard.getAttackAnimationFor(AnimationID.HUMAN_CASTCONFUSE_WALKMERGE));
		assertEquals(AnimationID.HUMAN_CASTWEAKEN,
			wizard.getAttackAnimationFor(AnimationID.HUMAN_CASTWEAKEN_WALKMERGE));
		assertEquals(AnimationID.HUMAN_CASTCURSE,
			wizard.getAttackAnimationFor(AnimationID.HUMAN_CASTCURSE_WALKMERGE));
		assertTrue(wizard.isRetroAttackAnimation(AnimationID.HUMAN_CASTWEAKEN));
		assertEquals(AnimationID.HUMAN_UNARMED_DEF, wizard.getDefendAnimationId());
		assertEquals(AnimationID.HUMAN_DEATH, wizard.getDeathAnimationId());
	}

	@Test
	public void testBarbariansCategory()
	{
		Object[][] registered = {
			{RetroNpcMapping.BARBARIAN, new int[]{NpcID.FAI_BARBARIAN_1, NpcID.FAI_BARBARIAN_2,
				NpcID.FAI_BARBARIAN_3, NpcID.FAI_BARBARIAN_4, NpcID.FAI_BARBARIAN_5, NpcID.FAI_BARBARIAN_6,
				NpcID.FAI_BARBARIAN_7, NpcID.FAI_BARBARIAN_8, NpcID.FAI_BARBARIAN_9, NpcID.FAI_BARBARIAN_10,
				NpcID.FAI_BARBARIAN_11, NpcID.FAI_BARBARIAN_12, NpcID.FAI_BARBARIAN_13, NpcID.BARBARIAN}},
			{RetroNpcMapping.BARBARIAN_WOMAN, new int[]{NpcID.FAI_BARBARIAN_FEMALE_1,
				NpcID.FAI_BARBARIAN_FEMALE_2, NpcID.FAI_BARBARIAN_FEMALE_3, NpcID.FAI_BARBARIAN_FEMALE_4,
				NpcID.BARBARIANWOMAN_VARROCK, NpcID.SOS_BARB_VISIBLE}},
			{RetroNpcMapping.GUNTHOR, new int[]{NpcID.GUNTHOR_THE_BRAVE}},
			{RetroNpcMapping.PEKSA, new int[]{NpcID.PEKSA}},
			{RetroNpcMapping.ATLAS, new int[]{NpcID.BIM_ATLAS}}};
		for (Object[] row : registered)
		{
			RetroNpcData data = (RetroNpcData) row[0];
			assertEquals(RetroNpcCategory.BARBARIANS, data.getCategory());
			assertEquals(0, data.getAssetKeyBase());
			assertTrue(data.hasChathead());
			for (int id : (int[]) row[1])
			{
				assertSame("npc " + id, data, RetroNpcMapping.get(id, null));
			}
		}

		assertTrue(RetroNpcMapping.requiresInjectedGeometry(RetroNpcCategory.BARBARIANS));
		assertTrue(RetroNpcMapping.usesInjectedGeometry(RetroNpcCategory.BARBARIANS));

		// By registered id only: Barbarian Assault and the Brut barbarians share the name
		assertNull(RetroNpcMapping.get(0, "Barbarian"));
		assertNull(RetroNpcMapping.get(0, "Gunthor the brave"));
		assertNull(RetroNpcMapping.get(0, "Peksa"));

		// Aitan, the archer, keeps his bow
		assertNull(RetroNpcMapping.get(NpcID.FAI_BARBARIAN_14, "Barbarian"));
		for (int id : new int[]{NpcID.BARBARIAN_GUARD, NpcID.SOS_BARB, NpcID.BIM_CUTSCENE_ATLAS,
			NpcID.BIM_CHECKAL, NpcID.CANOEING_SIGURD, NpcID.FAVOUR_TASSIE_SLIPCAST, NpcID.BRUT_BARBARIAN1})
		{
			assertNull("npc " + id + " must not be swapped", RetroNpcMapping.get(id, null));
		}

		// Atlas is Peksa with a bare torso and white hair
		RetroNpcData peksa = RetroNpcMapping.PEKSA;
		RetroNpcData atlas = RetroNpcMapping.ATLAS;
		int[] atlasParts = peksa.getInjectedModelIds();
		atlasParts[2] = 315;
		assertArrayEquals(atlasParts, atlas.getInjectedModelIds());
		short[] atlasColors = peksa.getReplacementColors();
		atlasColors[2] = 7289;
		assertArrayEquals(peksa.getOriginalColors(), atlas.getOriginalColors());
		assertArrayEquals(atlasColors, atlas.getReplacementColors());
		assertEquals(peksa.getIdleAnimationId(), atlas.getIdleAnimationId());

		// Each fights with what it holds: battleaxe, spear, battleaxe and shield
		RetroNpcData man = RetroNpcMapping.BARBARIAN;
		assertEquals(AnimationID.HUMAN_READY, man.getIdleAnimationId());
		assertEquals(AnimationID.HUMAN_AXE_HACK, man.getAttackAnimationFor(AnimationID.BARROW_DHAROK_SLASH));
		assertEquals(AnimationID.HUMAN_AXE_HACK, man.getAttackAnimationFor(AnimationID.HUMAN_DHSWORD_CHOP));
		assertTrue(man.isDefendAnimation(AnimationID.BARBARIAN_BLUNT_BLOCK));
		assertEquals(AnimationID.HUMAN_AXE_BLOCK, man.getDefendAnimationId());

		RetroNpcData woman = RetroNpcMapping.BARBARIAN_WOMAN;
		assertEquals(AnimationID.HUMAN_STAFFREADY, woman.getIdleAnimationId());
		assertEquals(AnimationID.HUMAN_WALK_F, woman.getWalkAnimationId());
		assertEquals(AnimationID.HUMAN_SPEAR_LUNGE, woman.getAttackAnimationFor(AnimationID.HUMAN_SCYTHE_SWEEP));
		assertTrue(woman.isDefendAnimation(AnimationID.BARBARIAN_UNARMEDBLOCK));
		assertEquals(AnimationID.HUMAN_SPEAR_BLOCK, woman.getDefendAnimationId());

		RetroNpcData gunthor = RetroNpcMapping.GUNTHOR;
		assertEquals(AnimationID.HUMAN_AXE_HACK, gunthor.getAttackAnimationFor(AnimationID.BARROW_DHAROK_CRUSH));
		assertEquals(AnimationID.HUMAN_SHIELD_DEFENCE, gunthor.getDefendAnimationId());

		for (RetroNpcData data : new RetroNpcData[]{man, woman, gunthor, peksa, atlas})
		{
			assertEquals(AnimationID.HUMAN_DEATH, data.getDeathAnimationId());
		}
	}

	@Test
	public void testSheepCategory()
	{
		int[] shorn = {3783, 3786, 3787};
		int[] woolly = {3786, 3784, 3787};
		short blue = (short) 43069;

		// archetype, kit, find, replace, scale, live ids
		Object[][] rows = {
			{RetroNpcMapping.SHEEP_SHORN_BLACK, shorn, new short[]{10297}, new short[]{20}, 128,
				new int[]{1178, 1301, 1304, 5845}},
			{RetroNpcMapping.SHEEP_WOOLLY_BLACK, woolly, new short[]{10297}, new short[]{20}, 128,
				new int[]{2693, 2696, 2699, 5843}},
			{RetroNpcMapping.SHEEP_SHORN_GREY, shorn, new short[]{10297}, new short[]{10275}, 128,
				new int[]{1299, 1302, 1308}},
			{RetroNpcMapping.SHEEP_WOOLLY_GREY, woolly, new short[]{10297}, new short[]{10275}, 128,
				new int[]{2694, 2697, 2786}},
			{RetroNpcMapping.SHEEP_SHORN, shorn, new short[0], new short[0], 128,
				new int[]{1300, 1303, 1309, 5846, 2691, 2692}},
			{RetroNpcMapping.SHEEP_WOOLLY, woolly, new short[0], new short[0], 128,
				new int[]{2695, 2698, 2787, 5844, 2788, 2789}},
			{RetroNpcMapping.SHEEP_CASTLE_WARS, woolly, new short[]{10297}, new short[]{20}, 108,
				new int[]{5726}},
			{RetroNpcMapping.GOLDEN_SHEEP_SHORN, shorn, new short[]{7283, 10297}, new short[]{8666, 10698}, 128,
				new int[]{804, 805}},
			{RetroNpcMapping.GOLDEN_SHEEP_WOOLLY, woolly, new short[]{10351, 10297}, new short[]{8666, 10698}, 128,
				new int[]{806, 807}},
			{RetroNpcMapping.PLAGUE_SHEEP_RED, woolly, new short[]{10297, 10351}, new short[]{194, 11489}, 128,
				new int[]{3986}},
			{RetroNpcMapping.PLAGUE_SHEEP_GREEN, woolly, new short[]{10297, 10351}, new short[]{21704, 11489}, 128,
				new int[]{3987}},
			{RetroNpcMapping.PLAGUE_SHEEP_BLUE, woolly, new short[]{10297, 10351}, new short[]{blue, 11489}, 128,
				new int[]{3988}},
			{RetroNpcMapping.PLAGUE_SHEEP_YELLOW, woolly, new short[]{10297, 10351}, new short[]{11179, 11489}, 128,
				new int[]{3989}},
			{RetroNpcMapping.DYED_SHEEP_RED, woolly, new short[]{10297, 10351}, new short[]{194, 2512}, 128,
				new int[]{5305}},
			{RetroNpcMapping.DYED_SHEEP_GREEN, woolly, new short[]{10351, 10297}, new short[]{19656, 21704}, 128,
				new int[]{5306}},
			{RetroNpcMapping.DYED_SHEEP_BLUE, woolly, new short[]{10351, 10297}, new short[]{29881, blue}, 128,
				new int[]{5307}},
			{RetroNpcMapping.DYED_SHEEP_YELLOW, woolly, new short[]{10351, 10297}, new short[]{10809, 11179}, 128,
				new int[]{5308}}};

		int registered = 0;
		for (Object[] row : rows)
		{
			RetroNpcData data = (RetroNpcData) row[0];
			assertEquals(RetroNpcCategory.SHEEP, data.getCategory());
			assertArrayEquals((int[]) row[1], data.getInjectedModelIds());
			assertArrayEquals((short[]) row[2], data.getOriginalColors());
			assertArrayEquals((short[]) row[3], data.getReplacementColors());
			assertEquals((int) row[4], data.getScaleXZ());
			assertEquals((int) row[4], data.getScaleY());

			assertEquals(252, data.getIdleAnimationId());
			assertEquals(249, data.getWalkAnimationId());
			assertEquals(250, data.getAttackAnimationFor(AnimationID.SHEEP_UPDATE_ATTACK));
			assertEquals(250, data.getAttackAnimationFor(AnimationID.GOAT_UPDATE_ATTACK));
			assertEquals(251, data.getDefendAnimationId());
			assertTrue(data.isDefendAnimation(AnimationID.SHEEP_UPDATE_DEFEND));
			assertTrue(data.isDefendAnimation(AnimationID.GOAT_UPDATE_DEFEND));
			assertTrue(data.isDefendAnimation(AnimationID.SHEEP_UPDATE_SHAGGY_DEFEND));
			assertEquals(253, data.getDeathAnimationId());
			assertTrue(data.isDeathAnimation(AnimationID.SHEEP_UPDATE_DEATH));
			assertTrue(data.isDeathAnimation(AnimationID.GOAT_UPDATE_DEATH));

			// The 2005 clips themselves are left to play
			for (int retro = 249; retro <= 253; retro++)
			{
				assertFalse(data.isAttackAnimation(retro));
				assertFalse(data.isDefendAnimation(retro));
				assertFalse(data.isDeathAnimation(retro));
				assertFalse(data.isMiscAnimation(retro));
			}

			for (int id : (int[]) row[5])
			{
				assertSame("npc " + id, data, RetroNpcMapping.get(id, "Sheep"));
				registered++;
			}
		}
		assertEquals(39, registered);

		// The Thing wears its Dec-2006 model, def 3579
		RetroNpcData thing = RetroNpcMapping.THE_THING;
		assertSame(thing, RetroNpcMapping.get(731, "Sheep"));
		assertEquals(RetroNpcCategory.SHEEP, thing.getCategory());
		assertArrayEquals(new int[]{14084, 14085}, thing.getInjectedModelIds());
		assertFalse(thing.hasRecolors());
		assertEquals(128, thing.getScaleXZ());
		assertEquals(AnimationID.THE_THING_READY, thing.getIdleAnimationId());
		assertEquals(AnimationID.THE_THING_WALK, thing.getWalkAnimationId());
		assertFalse(thing.isMiscAnimation(AnimationID.THE_THING_SHEAR));

		assertTrue(RetroNpcMapping.requiresInjectedGeometry(RetroNpcCategory.SHEEP));
		assertTrue(RetroNpcMapping.usesInjectedGeometry(RetroNpcCategory.SHEEP));

		// By registered id only
		assertNull(RetroNpcMapping.get(0, "Sheep"));
		assertNull(RetroNpcMapping.get(0, "Golden sheep"));

		// Lambs and the monkey's sheep have no 2005 counterpart
		for (int id : new int[]{1176, 1177, 10594})
		{
			assertNull("npc " + id + " must not be swapped", RetroNpcMapping.get(id, null));
		}
		assertNull(RetroNpcMapping.get(10594, "Sheep"));
	}

	/** The Sep-2006 rams, on meshes and clips the live cache still holds. */
	@Test
	public void testRams()
	{
		// archetype, parts, live ids
		Object[][] rows = {
			{RetroNpcMapping.RAM_SHEARED, new int[]{14322}, new int[]{NpcID.RAMSHEERED}},
			{RetroNpcMapping.RAM_WOOLLY, new int[]{14322, 3784}, new int[]{NpcID.RAMUNSHEERED,
				NpcID.RAMUNSHEERED2, NpcID.RAMUNSHEERED3, NpcID.RAMUNSHEEREDSHAGGY}}};

		int[] modern = {AnimationID.SHEEP_UPDATE_ATTACK, AnimationID.SHEEP_UPDATE_DEFEND,
			AnimationID.SHEEP_UPDATE_DEATH, AnimationID.GOAT_UPDATE_ATTACK, AnimationID.GOAT_UPDATE_DEFEND,
			AnimationID.GOAT_UPDATE_DEATH, AnimationID.SHEEP_UPDATE_SHAGGY_DEFEND};

		int registered = 0;
		for (Object[] row : rows)
		{
			RetroNpcData data = (RetroNpcData) row[0];
			assertEquals(RetroNpcCategory.RAMS, data.getCategory());
			assertArrayEquals((int[]) row[1], data.getRetroModelIds());
			assertFalse(data.hasRecolors());
			assertEquals(128, data.getScaleXZ());
			assertEquals(128, data.getScaleY());
			assertFalse(data.hasChathead());

			assertEquals(AnimationID.SHEEP_READY, data.getIdleAnimationId());
			assertEquals(AnimationID.SHEEP_WALK, data.getWalkAnimationId());
			assertEquals(AnimationID.RAM_HEAD_ATTACK, data.getAttackAnimationId());
			assertEquals(AnimationID.RAM_HEAD_DEFEND, data.getDefendAnimationId());
			assertEquals(AnimationID.SHEEP_DEATH, data.getDeathAnimationId());

			for (int clip : modern)
			{
				int claims = (data.isAttackAnimation(clip) ? 1 : 0) + (data.isDefendAnimation(clip) ? 1 : 0)
					+ (data.isDeathAnimation(clip) ? 1 : 0);
				assertEquals("modern " + clip, 1, claims);
			}
			for (int retro : new int[]{AnimationID.SHEEP_WALK, AnimationID.SHEEP_READY, AnimationID.SHEEP_DEATH,
				AnimationID.RAM_HEAD_ATTACK, AnimationID.RAM_HEAD_DEFEND})
			{
				assertFalse(data.isAttackAnimation(retro));
				assertFalse(data.isDefendAnimation(retro));
				assertFalse(data.isDeathAnimation(retro));
			}

			for (int id : (int[]) row[2])
			{
				assertSame("npc " + id, data, RetroNpcMapping.get(id, "Ram"));
				registered++;
			}
		}
		assertEquals(5, registered);

		// Cache path, unlike the sheep
		assertFalse(RetroNpcMapping.requiresInjectedGeometry(RetroNpcCategory.RAMS));
		assertFalse(RetroNpcMapping.usesInjectedGeometry(RetroNpcCategory.RAMS));
		assertNull(RetroNpcMapping.get(0, "Ram"));
	}

	/** One toggle, two categories: the giant bat meshes survive in live, the small bat's does not. */
	@Test
	public void testBats()
	{
		short[] slots = {24, 2337, 2225};
		// archetype, category, mesh, recolour find, recolour replace, live ids, live name
		Object[][] rows = {
			{RetroNpcMapping.BAT, RetroNpcCategory.SMALL_BATS, 3782, null, null,
				new int[]{2827, 10888, 14042}, "Bat"},
			{RetroNpcMapping.BAT, RetroNpcCategory.SMALL_BATS, 3782, null, null, new int[]{7063}, "Cob"},
			{RetroNpcMapping.GIANT_BAT, RetroNpcCategory.BATS, 2941, null, null,
				new int[]{4504, 4562, 2834, 5791, 6824}, "Giant bat"},
			{RetroNpcMapping.DEATH_WING, RetroNpcCategory.BATS, 2940,
				new short[]{931, 935, 0, 914}, new short[]{0, 0, 20, 20}, new int[]{509}, "Death wing"},
			{RetroNpcMapping.ALBINO_BAT, RetroNpcCategory.BATS, 2941,
				new short[]{2225, 24, 2337, 127}, new short[]{103, 78, 2262, 935}, new int[]{1039}, "Albino bat"},
			{RetroNpcMapping.CRYSTALLINE_BAT, RetroNpcCategory.BATS, 2941,
				slots, new short[]{31271, 31393, 29526}, new int[]{9028}, "Crystalline Bat"},
			{RetroNpcMapping.CORRUPTED_BAT, RetroNpcCategory.BATS, 2941,
				slots, new short[]{576, 697, 960}, new int[]{9042}, "Corrupted Bat"}};

		int[] modern = {AnimationID.BAT_REWORK_ATTACK, AnimationID.BAT_REWORK_DEFEND, AnimationID.BAT_REWORK_DEATH,
			AnimationID.BAT_REWORK_DEATH_SMALL, AnimationID.FIREBAT_ATTACK, AnimationID.FIREBAT_DEFEND,
			AnimationID.FIREBAT_DEATH};

		int registered = 0;
		for (Object[] row : rows)
		{
			RetroNpcData data = (RetroNpcData) row[0];
			assertEquals(row[1], data.getCategory());
			assertArrayEquals(new int[]{(int) row[2]}, data.getRetroModelIds());
			assertEquals(row[3] != null, data.hasRecolors());
			if (row[3] != null)
			{
				assertArrayEquals((short[]) row[3], data.getOriginalColors());
				assertArrayEquals((short[]) row[4], data.getReplacementColors());
			}
			assertEquals(128, data.getScaleXZ());
			assertEquals(128, data.getScaleY());
			assertFalse(data.hasChathead());

			assertEquals(AnimationID.BAT_READY, data.getIdleAnimationId());
			assertEquals(AnimationID.BAT_WALK, data.getWalkAnimationId());
			assertEquals(AnimationID.BAT_ATTACK, data.getAttackAnimationId());
			assertEquals(AnimationID.BAT_PARRY, data.getDefendAnimationId());
			assertEquals(AnimationID.BAT_DEATH, data.getDeathAnimationId());

			for (int clip : modern)
			{
				int claims = (data.isAttackAnimation(clip) ? 1 : 0) + (data.isDefendAnimation(clip) ? 1 : 0)
					+ (data.isDeathAnimation(clip) ? 1 : 0) + (data.isMiscAnimation(clip) ? 1 : 0);
				assertEquals("modern " + clip, 1, claims);
			}
			// The retro clips are left to play: the raids bats still use them
			for (int retro = AnimationID.BAT_WALK; retro <= AnimationID.BAT_DEATH; retro++)
			{
				assertFalse(data.isAttackAnimation(retro));
				assertFalse(data.isDefendAnimation(retro));
				assertFalse(data.isDeathAnimation(retro));
				assertFalse(data.isMiscAnimation(retro));
			}

			for (int id : (int[]) row[5])
			{
				assertSame("npc " + id, data, RetroNpcMapping.get(id, (String) row[6]));
				registered++;
			}
		}
		assertEquals(13, registered);

		assertEquals(2827, NpcID.SMALL_BAT);
		assertEquals(7063, NpcID.COB_THE_BAT);
		assertEquals(4504, NpcID.OLAF2_GIANT_BAT);
		assertEquals(9028, NpcID.CRYSTAL_BAT);
		assertEquals(9042, NpcID.CRYSTAL_BAT_HM);

		// The giant bat meshes take the cache path; the small bat prefers the bundle's 2005 copy
		assertFalse(RetroNpcMapping.requiresInjectedGeometry(RetroNpcCategory.BATS));
		assertFalse(RetroNpcMapping.usesInjectedGeometry(RetroNpcCategory.BATS));
		assertFalse(RetroNpcMapping.requiresInjectedGeometry(RetroNpcCategory.SMALL_BATS));
		assertTrue(RetroNpcMapping.usesInjectedGeometry(RetroNpcCategory.SMALL_BATS));

		// By registered id only
		for (String name : new String[]{"Bat", "Giant bat", "Death wing", "Albino bat", "Cob"})
		{
			assertNull(name, RetroNpcMapping.get(0, name));
		}

		// Batt Mellamy, the raids bats (already on 3782), the Sepulchre, fruit and dire bats
		for (int id : new int[]{7061, 7587, 7588, 7589, 7590, 7591, 7592, 7593, 9641, 9642, 15428, 15757})
		{
			assertNull("npc " + id + " must not be swapped", RetroNpcMapping.get(id, null));
		}
	}

	/** Def 48: the chicken mesh in its own colours, by id only. */
	@Test
	public void testOomlieBird()
	{
		RetroNpcData data = RetroNpcMapping.OOMLIE_BIRD;
		assertEquals(RetroNpcCategory.OOMLIE_BIRDS, data.getCategory());
		assertArrayEquals(new int[]{2849}, data.getRetroModelIds());
		assertEquals(287, data.getScaleXZ());
		assertEquals(287, data.getScaleY());
		assertArrayEquals(new short[]{127, 926, 61, 8394}, data.getOriginalColors());
		assertArrayEquals(new short[]{2332, 947, 926, 926}, data.getReplacementColors());
		assertFalse(data.hasChathead());

		assertEquals(AnimationID.CHICKEN_WALK, data.getWalkAnimationId());
		assertEquals(AnimationID.CHICKEN_READY, data.getIdleAnimationId());
		assertEquals(AnimationID.CHICKEN_ATTACK, data.getAttackAnimationId());
		assertEquals(AnimationID.CHICKEN_BLOCK, data.getDefendAnimationId());
		assertEquals(AnimationID.CHICKEN_DEATH, data.getDeathAnimationId());

		assertTrue(data.isAttackAnimation(AnimationID.LORE_CHICKEN_ATTACK));
		assertTrue(data.isDefendAnimation(AnimationID.LORE_CHICKEN_DEFEND));
		assertTrue(data.isDeathAnimation(AnimationID.LORE_CHICKEN_DEATH));

		assertSame(data, RetroNpcMapping.get(NpcID.OOMLIE_BIRD, "Oomlie bird"));
		assertNull(RetroNpcMapping.get(0, "Oomlie bird"));

		assertFalse(RetroNpcMapping.requiresInjectedGeometry(RetroNpcCategory.OOMLIE_BIRDS));
	}

	/** The Nov-2005 Mountain Goats by scale and colour, and the Wyrmscraig Goat in its live colours. */
	@Test
	public void testGoats()
	{
		// archetype, skin, coat, scale, live ids, live name
		Object[][] rows = {
			{RetroNpcMapping.MOUNTAIN_GOAT, 10322, 10312, 128, new int[]{4117}, "Mountain goat"},
			{RetroNpcMapping.TROLL_GOAT_LARGE, 7498, 8530, 138, new int[]{4145}, "Mountain goat"},
			{RetroNpcMapping.TROLL_GOAT, 7498, 8530, 128, new int[]{4146}, "Mountain goat"},
			{RetroNpcMapping.TROLL_GOAT_SMALL, 7498, 8530, 118, new int[]{4147}, "Mountain goat"},
			{RetroNpcMapping.CAMP_GOAT_UNDERFED, 8406, 7504, 100, new int[]{1384}, "Mountain Goat"},
			{RetroNpcMapping.CAMP_GOAT, 8406, 7504, 128, new int[]{1385}, "Mountain Goat"},
			{RetroNpcMapping.CAMP_GOAT_YOUNG, 8406, 7504, 110, new int[]{1386, 1387}, "Mountain Goat"},
			{RetroNpcMapping.WYRMSCRAIG_GOAT, 5018, 3982, 128, new int[]{16298, 16300, 16301, 16302, 16303},
				"Wyrmscraig Goat"}};

		int registered = 0;
		for (Object[] row : rows)
		{
			RetroNpcData data = (RetroNpcData) row[0];
			boolean wyrmscraig = data == RetroNpcMapping.WYRMSCRAIG_GOAT;
			assertEquals(RetroNpcCategory.GOATS, data.getCategory());
			assertArrayEquals(new int[]{3783, 3785, 3787}, data.getRetroModelIds());
			short skin = (short) (int) row[1];
			short coat = (short) (int) row[2];
			assertArrayEquals(wyrmscraig ? new short[]{10297, 7283, 7240} : new short[]{10297, 7283},
				data.getOriginalColors());
			assertArrayEquals(wyrmscraig ? new short[]{skin, coat, 8481} : new short[]{skin, coat},
				data.getReplacementColors());
			assertEquals((int) row[3], data.getScaleXZ());
			assertEquals((int) row[3], data.getScaleY());
			assertFalse(data.hasChathead());

			assertEquals(AnimationID.SHEEP_READY, data.getIdleAnimationId());
			assertEquals(AnimationID.SHEEP_WALK, data.getWalkAnimationId());
			assertEquals(AnimationID.SHEEP_ATTACK, data.getAttackAnimationFor(AnimationID.GOAT_UPDATE_ATTACK));
			assertEquals(AnimationID.SHEEP_BLOCK, data.getDefendAnimationId());
			assertTrue(data.isDefendAnimation(AnimationID.GOAT_UPDATE_DEFEND));
			assertEquals(AnimationID.SHEEP_DEATH, data.getDeathAnimationId());
			assertTrue(data.isDeathAnimation(AnimationID.GOAT_UPDATE_DEATH));
			assertTrue(data.isDeathAnimation(AnimationID.GOAT_HUNTING_JUMP_DEATH));
			assertTrue(data.isDeathAnimation(AnimationID.GOAT_HUNTING_TELEGRAB_DEATH));
			assertEquals(AnimationID.SHEEP_READY, data.getMiscAnimationId());
			assertTrue(data.isMiscAnimation(AnimationID.GOAT_HUNTING_TELEGRAB_END));

			// The 2005 clips themselves are left to play
			for (int retro = AnimationID.SHEEP_WALK; retro <= AnimationID.SHEEP_DEATH; retro++)
			{
				assertFalse(data.isAttackAnimation(retro));
				assertFalse(data.isDefendAnimation(retro));
				assertFalse(data.isDeathAnimation(retro));
				assertFalse(data.isMiscAnimation(retro));
			}

			for (int id : (int[]) row[4])
			{
				assertSame("npc " + id, data, RetroNpcMapping.get(id, (String) row[5]));
				registered++;
			}
		}
		assertEquals(13, registered);

		// Cache path: live holds the Nov-2005 kit and clips
		assertFalse(RetroNpcMapping.requiresInjectedGeometry(RetroNpcCategory.GOATS));
		assertFalse(RetroNpcMapping.usesInjectedGeometry(RetroNpcCategory.GOATS));

		// By registered id only
		assertNull(RetroNpcMapping.get(0, "Mountain Goat"));
		assertNull(RetroNpcMapping.get(0, "Wyrmscraig Goat"));

		// The desert, Death Plateau and Varlamore goats, the pit's helper and its pet
		for (int id : new int[]{1792, 1793, 1794, 1795, 1796, 1797, 4116, 13760, 13761, 16299, 16316, 16333})
		{
			assertNull("npc " + id + " must not be swapped", RetroNpcMapping.get(id, "Goat"));
		}
	}

	/** Def 131 for the Penguin, Sep-2006 def 4252 for the Macaroni Penguin, by id only. */
	@Test
	public void testPenguins()
	{
		RetroNpcData data = RetroNpcMapping.PENGUIN;
		assertEquals(RetroNpcCategory.PENGUINS, data.getCategory());
		assertArrayEquals(new int[]{3003}, data.getRetroModelIds());
		assertEquals(128, data.getScaleXZ());
		assertEquals(128, data.getScaleY());
		assertFalse(data.hasRecolors());
		assertFalse(data.hasChathead());

		assertEquals(AnimationID.PENGUIN_WALK, data.getWalkAnimationId());
		assertEquals(AnimationID.PENGUIN_READY, data.getIdleAnimationId());
		assertEquals(AnimationID.PENGUIN_ATTACK, data.getAttackAnimationId());
		assertEquals(AnimationID.PENGUIN_BLOCK, data.getDefendAnimationId());
		assertEquals(AnimationID.PENGUIN_DEATH, data.getDeathAnimationId());

		assertTrue(data.isAttackAnimation(AnimationID.PENG_GENTOO_ATTACK));
		assertTrue(data.isDefendAnimation(AnimationID.PENG_GENTOO_DEFEND));
		assertTrue(data.isDeathAnimation(AnimationID.PENG_GENTOO_DEATH));

		RetroNpcData macaroni = RetroNpcMapping.MACARONI_PENGUIN;
		assertEquals(RetroNpcCategory.MACARONI_PENGUINS, macaroni.getCategory());
		assertArrayEquals(new int[]{15292}, macaroni.getRetroModelIds());
		assertEquals(128, macaroni.getScaleXZ());
		assertEquals(128, macaroni.getScaleY());
		assertFalse(macaroni.hasRecolors());
		assertFalse(macaroni.hasChathead());
		assertEquals(AnimationID.MACARONI_PENGUIN_WALK, macaroni.getWalkAnimationId());
		assertEquals(AnimationID.MACARONI_PENGUIN_READY, macaroni.getIdleAnimationId());

		assertEquals(2063, NpcID.PENGUIN);
		assertEquals(233, NpcID.MACARONI_PENGUIN);
		assertSame(data, RetroNpcMapping.get(NpcID.PENGUIN, "Penguin"));
		assertSame(macaroni, RetroNpcMapping.get(NpcID.MACARONI_PENGUIN, "Macaroni Penguin"));
		assertNull(RetroNpcMapping.get(0, "Penguin"));
		assertNull(RetroNpcMapping.get(0, "Macaroni Penguin"));

		// The Cold War penguins, the penguin suits and the museum display
		for (int id : new int[]{830, 831, 832, 845, 846, 849, 850, 851, 6012, 9257})
		{
			assertNull("npc " + id + " must not be swapped", RetroNpcMapping.get(id, "Penguin"));
		}

		// The penguin prefers the bundle's 2005 clips; the macaroni penguin takes the cache path
		assertFalse(RetroNpcMapping.requiresInjectedGeometry(RetroNpcCategory.PENGUINS));
		assertTrue(RetroNpcMapping.usesInjectedGeometry(RetroNpcCategory.PENGUINS));
		assertFalse(RetroNpcMapping.usesInjectedGeometry(RetroNpcCategory.MACARONI_PENGUINS));
	}

	/** Defs 863-869: one mesh and head, the Mad skavid recoloured, by id only. */
	@Test
	public void testSkavids()
	{
		// archetype, recoloured, live ids, live name
		Object[][] rows = {
			{RetroNpcMapping.SKAVID, false, new int[]{4374}, "Scared skavid"},
			{RetroNpcMapping.SKAVID, false, new int[]{4376, 4377, 4378, 4379, 4380}, "Skavid"},
			{RetroNpcMapping.MAD_SKAVID, true, new int[]{4375}, "Mad skavid"}};

		for (Object[] row : rows)
		{
			RetroNpcData data = (RetroNpcData) row[0];
			assertEquals(RetroNpcCategory.SKAVIDS, data.getCategory());
			assertArrayEquals(new int[]{2999}, data.getRetroModelIds());
			assertArrayEquals(new int[]{146}, data.getChatheadModelIds());
			assertEquals(128, data.getScaleXZ());
			assertEquals(128, data.getScaleY());
			assertEquals(row[1], data.hasRecolors());

			assertEquals(AnimationID.SKAVID_WALK, data.getWalkAnimationId());
			assertEquals(AnimationID.SKAVID_READY, data.getIdleAnimationId());
			assertEquals(AnimationID.SKAVID_ATTACK, data.getAttackAnimationId());
			assertEquals(AnimationID.SKAVID_BLOCK, data.getDefendAnimationId());
			assertEquals(AnimationID.SKAVID_DEATH, data.getDeathAnimationId());

			for (int id : (int[]) row[2])
			{
				assertSame("npc " + id, data, RetroNpcMapping.get(id, (String) row[3]));
			}
			assertNull((String) row[3], RetroNpcMapping.get(0, (String) row[3]));
		}

		assertArrayEquals(new short[]{9647}, RetroNpcMapping.MAD_SKAVID.getOriginalColors());
		assertArrayEquals(new short[]{11154}, RetroNpcMapping.MAD_SKAVID.getReplacementColors());

		assertEquals(4374, NpcID.SCARED_SKAVID);
		assertEquals(4375, NpcID.MAD_SKAVID);
		assertEquals(4376, NpcID.SKAVIDTALKER1);
		assertEquals(4380, NpcID.SKAVIDTALKER5);

		// The attackable Skavid was not asked for
		assertNull(RetroNpcMapping.get(NpcID.SKAVID, "Skavid"));

		// Live 254-258 no longer fit the mesh, so there is no cache fallback
		assertTrue(RetroNpcMapping.requiresInjectedGeometry(RetroNpcCategory.SKAVIDS));
	}

	/** Mar-2007 def 5595: its own mesh on the chicken clips, by id. */
	@Test
	public void testSwordchick()
	{
		RetroNpcData data = RetroNpcMapping.SWORDCHICK;
		assertEquals(RetroNpcCategory.CHICKENS, data.getCategory());
		assertArrayEquals(new int[]{22628}, data.getRetroModelIds());
		assertEquals(306, data.getScaleXZ());
		assertEquals(306, data.getScaleY());
		assertEquals(192, RetroNpcMapping.at2005Size(data).getScaleXZ());
		assertEquals(192, RetroNpcMapping.at2005Size(data).getScaleY());

		assertEquals(AnimationID.TOL_SWORDCHICK_WALK01, data.getWalkAnimationId());
		assertEquals(AnimationID.CHICKEN_READY, data.getIdleAnimationId());
		assertEquals(AnimationID.CHICKEN_ATTACK, data.getAttackAnimationId());
		assertEquals(AnimationID.CHICKEN_BLOCK, data.getDefendAnimationId());
		assertEquals(AnimationID.CHICKEN_DEATH, data.getDeathAnimationId());

		assertTrue(data.isAttackAnimation(AnimationID.LORE_CHICKEN_ATTACK));
		assertTrue(data.isDefendAnimation(AnimationID.LORE_CHICKEN_DEFEND));
		assertTrue(data.isDeathAnimation(AnimationID.LORE_CHICKEN_DEATH));

		assertSame(data, RetroNpcMapping.get(NpcID.TOL_SWORDCHICK, "Swordchick"));
		assertNull(RetroNpcMapping.get(0, "Swordchick"));
	}

	/** Mar-2007 def 5603: cache-backed beside the bundle-only cows. */
	@Test
	public void testUnicow()
	{
		RetroNpcData data = RetroNpcMapping.UNICOW;
		assertEquals(RetroNpcCategory.UNICOWS, data.getCategory());
		assertArrayEquals(new int[]{22629}, data.getRetroModelIds());

		assertEquals(AnimationID.COW_JUST_READY, data.getIdleAnimationId());
		assertEquals(AnimationID.COW_WALK, data.getWalkAnimationId());
		assertEquals(AnimationID.COW_ATTACK, data.getAttackAnimationId());
		assertEquals(AnimationID.COW_BLOCK, data.getDefendAnimationId());
		assertEquals(AnimationID.COW_DEATH, data.getDeathAnimationId());

		assertTrue(data.isAttackAnimation(AnimationID.COW_UPDATE_ATTACK));
		assertTrue(data.isDefendAnimation(AnimationID.COW_UPDATE_DEFEND));
		assertTrue(data.isDeathAnimation(AnimationID.COW_UPDATE_DEATH));

		assertSame(data, RetroNpcMapping.get(NpcID.TOL_UNICOW, "Unicow"));
		assertNull(RetroNpcMapping.get(0, "Unicow"));

		assertFalse(RetroNpcMapping.usesInjectedGeometry(RetroNpcCategory.UNICOWS));
	}

	/** Mar-2007 def 5596: cache-backed on the Jubbly's clips. */
	@Test
	public void testJubster()
	{
		RetroNpcData data = RetroNpcMapping.JUBSTER;
		assertEquals(RetroNpcCategory.JUBSTERS, data.getCategory());
		assertArrayEquals(new int[]{22632}, data.getRetroModelIds());

		assertEquals(AnimationID._100_JUBBLY_READY, data.getIdleAnimationId());
		assertEquals(AnimationID._100_JUBBLY_WALK, data.getWalkAnimationId());
		assertEquals(AnimationID.CHOMPY_ATTACK, data.getAttackAnimationId());
		assertEquals(AnimationID._100_JUBBLY_DEFEND, data.getDefendAnimationId());
		assertEquals(AnimationID._100_JUBBLY_DEATH, data.getDeathAnimationId());

		assertTrue(data.isAttackAnimation(AnimationID.JUBBLY_UPDATE_ATTACK));
		assertTrue(data.isDefendAnimation(AnimationID.JUBBLY_UPDATE_DEFEND));
		assertTrue(data.isDeathAnimation(AnimationID.JUBBLY_UPDATE_DEATH));
		assertTrue(data.isDeathAnimation(AnimationID.JUBSTER_UPDATE_DEATH));
		assertFalse(RetroNpcMapping.JUBBLY_BIRD.isDeathAnimation(AnimationID.JUBSTER_UPDATE_DEATH));

		assertSame(data, RetroNpcMapping.get(NpcID.TOL_JUBSTER, "Jubster"));
		assertNull(RetroNpcMapping.get(0, "Jubster"));

		assertFalse(RetroNpcMapping.usesInjectedGeometry(RetroNpcCategory.JUBSTERS));
	}

	@Test
	public void testUnicorns()
	{
		short[] blackFind = {7289, 8666, 6241, 115};
		short[] blackReplace = {8, 652, 138, 26};

		// archetype, category, kit, find, replace, scale, live ids, live name
		Object[][] rows = {
			{RetroNpcMapping.UNICORN, RetroNpcCategory.UNICORNS, new int[]{2933}, new short[0], new short[0], 128,
				new int[]{NpcID.UNICORN, NpcID.UNICORN_LOWWANDER, NpcID.UNICORN_UPASS_VIS}, "Unicorn"},
			{RetroNpcMapping.UNICORN_FOAL, RetroNpcCategory.UNICORNS, new int[]{2933},
				new short[]{7289, 8666, 115}, new short[]{9445, 8906, 86}, 96,
				new int[]{NpcID.UNICORN_FOAL_1}, "Unicorn Foal"},
			{RetroNpcMapping.BLACK_UNICORN, RetroNpcCategory.UNICORNS, new int[]{2933}, blackFind, blackReplace, 128,
				new int[]{NpcID.BLACK_UNICORN}, "Black unicorn"},
			{RetroNpcMapping.BLACK_UNICORN_FOAL, RetroNpcCategory.UNICORNS, new int[]{2933}, blackFind, blackReplace,
				96, new int[]{NpcID.BLACK_UNICORN_FOAL}, "Black unicorn Foal"},
			// Dec-2006 defs 3646 and 3661
			{RetroNpcMapping.ANGRY_UNICORN, RetroNpcCategory.ANGRY_UNICORNS, new int[]{2933, 14288},
				new short[]{7289, 6241, 115, 7244, 0}, new short[]{728, 1730, 11740, 970, 127}, 128,
				new int[]{NpcID.SOULBANE_ANGER_UNICORN, NpcID.SOULBANE_UNICORN}, "Angry unicorn"}};

		int registered = 0;
		for (Object[] row : rows)
		{
			RetroNpcData data = (RetroNpcData) row[0];
			assertEquals(row[1], data.getCategory());
			assertArrayEquals((int[]) row[2], data.getRetroModelIds());
			assertArrayEquals((short[]) row[3], data.getOriginalColors());
			assertArrayEquals((short[]) row[4], data.getReplacementColors());
			assertEquals((int) row[5], data.getScaleXZ());
			assertEquals((int) row[5], data.getScaleY());

			assertEquals(AnimationID.UNICORN_READY, data.getIdleAnimationId());
			assertEquals(AnimationID.UNICORN_WALK, data.getWalkAnimationId());
			assertEquals(AnimationID.UNICORN_ATTACK, data.getAttackAnimationFor(AnimationID.UNICORN_REWORK_ATTACK));
			assertEquals(AnimationID.UNICORN_BLOCK, data.getDefendAnimationId());
			assertTrue(data.isDefendAnimation(AnimationID.UNICORN_REWORK_DEFEND));
			assertEquals(AnimationID.UNICORN_DEATH, data.getDeathAnimationId());
			assertTrue(data.isDeathAnimation(AnimationID.UNICORN_REWORK_DEATH));

			// The retro clips themselves are left to play
			for (int retro = AnimationID.UNICORN_WALK; retro <= AnimationID.UNICORN_DEATH; retro++)
			{
				assertFalse(data.isAttackAnimation(retro));
				assertFalse(data.isDefendAnimation(retro));
				assertFalse(data.isDeathAnimation(retro));
				assertFalse(data.isMiscAnimation(retro));
			}

			for (int id : (int[]) row[6])
			{
				assertSame("npc " + id, data, RetroNpcMapping.get(id, (String) row[7]));
				registered++;
			}
		}
		assertEquals(8, registered);

		// The 2005 mesh is only in the bundle; the Angry unicorn's 2006 mesh is what live 2933 holds
		assertTrue(RetroNpcMapping.requiresInjectedGeometry(RetroNpcCategory.UNICORNS));
		assertFalse(RetroNpcMapping.requiresInjectedGeometry(RetroNpcCategory.ANGRY_UNICORNS));
		assertFalse(RetroNpcMapping.usesInjectedGeometry(RetroNpcCategory.ANGRY_UNICORNS));

		// By registered id only
		assertNull(RetroNpcMapping.get(0, "Unicorn"));
		assertNull(RetroNpcMapping.get(0, "Black unicorn"));
		assertNull(RetroNpcMapping.get(0, "Angry unicorn"));

		// Unlisted unicorns keep their modern look
		assertNull(RetroNpcMapping.get(NpcID.ARCEUUS_REANIMATED_UNICORN, "Reanimated unicorn"));
		assertNull(RetroNpcMapping.get(NpcID.GODWARS_SARADOMIN_UNICORN, "Starlight"));
		assertNull(RetroNpcMapping.get(NpcID.OSB8_UNICORN, "Monkey on unicorn"));
		assertNull(RetroNpcMapping.get(NpcID.CRYSTAL_UNICORN, "Crystalline Unicorn"));
		assertNull(RetroNpcMapping.get(NpcID.UNICORN_UPASS, null));
	}

	@Test
	public void testCaveBugs()
	{
		// archetype, scale, live id
		Object[][] rows = {
			{RetroNpcMapping.CAVE_BUG, 128, NpcID.SWAMP_CAVE_BUG},
			{RetroNpcMapping.GIANT_CAVE_BUG, 250, NpcID.MOLANISK_GIANT_CAVE_BUG}};

		// Every live sequence on framemap 1393, the modern cave bug rig, and the giant's explosion
		int[] modern = {6077, 6078, 6079, 6080, 6081, 6082, AnimationID.MONALISK_GIANT_CAVE_BUG_EXPLODE};

		for (Object[] row : rows)
		{
			RetroNpcData data = (RetroNpcData) row[0];
			assertEquals(RetroNpcCategory.CAVE_BUGS, data.getCategory());
			assertArrayEquals(new int[]{5780}, data.getRetroModelIds());
			assertArrayEquals(new short[]{1585, 431, 551, 8088}, data.getOriginalColors());
			assertArrayEquals(new short[]{1699, 4766, 545, 7062}, data.getReplacementColors());
			assertEquals((int) row[1], data.getScaleXZ());
			assertEquals((int) row[1], data.getScaleY());
			assertFalse(data.hasChathead());

			// The modern ids, which the bundle fills with Nov-2005 frames
			assertEquals(AnimationID.MONALISK_CAVE_BUG_READY, data.getIdleAnimationId());
			assertEquals(AnimationID.MONALISK_CAVE_BUG_WALK, data.getWalkAnimationId());
			assertEquals(AnimationID.MONALISK_CAVE_BUG_ATTACK, data.getAttackAnimationId());
			assertEquals(AnimationID.MONALISK_CAVE_BUG_DEFEND, data.getDefendAnimationId());
			assertEquals(AnimationID.MONALISK_MINI_CAVE_BUG_DEATH, data.getDeathAnimationId());

			for (int clip : modern)
			{
				int claims = (data.isAttackAnimation(clip) ? 1 : 0) + (data.isDefendAnimation(clip) ? 1 : 0)
					+ (data.isDeathAnimation(clip) ? 1 : 0) + (data.isMiscAnimation(clip) ? 1 : 0);
				boolean stance = clip == AnimationID.MONALISK_CAVE_BUG_READY
					|| clip == AnimationID.MONALISK_CAVE_BUG_WALK;
				assertEquals("modern " + clip, stance ? 0 : 1, claims);
			}

			assertSame(data, RetroNpcMapping.get((int) row[2], "Cave bug"));
		}

		// The giant's two ways of dying both play the one 2005 death
		assertTrue(RetroNpcMapping.GIANT_CAVE_BUG.isDeathAnimation(AnimationID.MONALISK_GIANT_CAVE_BUG_DEATH));
		assertTrue(RetroNpcMapping.GIANT_CAVE_BUG.isDeathAnimation(AnimationID.MONALISK_GIANT_CAVE_BUG_EXPLODE));

		assertTrue(RetroNpcMapping.requiresInjectedGeometry(RetroNpcCategory.CAVE_BUGS));

		// By registered id only, and the larva is still its 2005 self
		assertNull(RetroNpcMapping.get(0, "Cave bug"));
		assertNull(RetroNpcMapping.get(NpcID.CAVE_LITTLEBUG, "Cave bug larva"));
	}

	@Test
	public void testDarkBeasts()
	{
		// archetype, replacement colours, scale, live ids, live name
		Object[][] rows = {
			{RetroNpcMapping.DARK_BEAST, new short[]{7062, 5392, 5392, 939}, 165,
				new int[]{NpcID.MOURNING_DARK_BEAST, NpcID.KOUREND_DARK_BEAST}, "Dark beast"},
			{RetroNpcMapping.CRYSTALLINE_DARK_BEAST, new short[]{31393, 32200, 29526, 29526}, 185,
				new int[]{NpcID.CRYSTAL_DARK_BEAST}, "Crystalline Dark Beast"},
			{RetroNpcMapping.CORRUPTED_DARK_BEAST, new short[]{274, 712, 945, 945}, 185,
				new int[]{NpcID.CRYSTAL_DARK_BEAST_HM}, "Corrupted Dark Beast"},
			{RetroNpcMapping.NIGHT_BEAST, new short[]{-22386, -32463, 31661, 31661}, 240,
				new int[]{NpcID.SUPERIOR_DARK_BEAST, NpcID.DEADMAN_BREACH_SUPERIOR_DARK_BEAST,
					NpcID.LEAGUE_SUPERIOR_DARK_BEAST}, "Night beast"}};

		// Every live sequence on framemap 1503, the modern dark beast rig
		int[] modern = {2729, 2730, 2731, 2732, 2733};

		int registered = 0;
		for (Object[] row : rows)
		{
			RetroNpcData data = (RetroNpcData) row[0];
			assertEquals(RetroNpcCategory.DARK_BEASTS, data.getCategory());
			assertArrayEquals(new int[]{2934}, data.getRetroModelIds());
			// Each variant repaints the bare mesh, not the 2005 beast
			assertArrayEquals(new short[]{7070, 10363, 127, 912}, data.getOriginalColors());
			assertArrayEquals((short[]) row[1], data.getReplacementColors());
			assertEquals((int) row[2], data.getScaleXZ());
			assertEquals((int) row[2], data.getScaleY());
			assertFalse(data.hasChathead());

			// The Temple guardian's ids, where the bundle keys the 2005 beast's own cuts
			assertEquals(AnimationID.DM_READY, data.getIdleAnimationId());
			assertEquals(AnimationID.DM_WALK, data.getWalkAnimationId());
			assertEquals(AnimationID.DM_ATTACK, data.getAttackAnimationId());
			assertEquals(AnimationID.DM_BLOCK, data.getDefendAnimationId());
			assertEquals(AnimationID.DM_DEATH, data.getDeathAnimationId());

			for (int clip : modern)
			{
				int claims = (data.isAttackAnimation(clip) ? 1 : 0) + (data.isDefendAnimation(clip) ? 1 : 0)
					+ (data.isDeathAnimation(clip) ? 1 : 0) + (data.isMiscAnimation(clip) ? 1 : 0);
				boolean stance = clip == AnimationID.DARK_BEAST_UPDATE_READY
					|| clip == AnimationID.DARK_BEAST_UPDATE_WALK;
				assertEquals("modern " + clip, stance ? 0 : 1, claims);
			}

			for (int id : (int[]) row[3])
			{
				assertSame("npc " + id, data, RetroNpcMapping.get(id, (String) row[4]));
				registered++;
			}
		}
		assertEquals(7, registered);

		// Mesh 2934 stands 145 tall; live models 26395, 38577 and 32933 stand 188, 210 and 272
		assertEquals(188, 145 * RetroNpcMapping.DARK_BEAST.getScaleY() / 128, 2);
		assertEquals(210, 145 * RetroNpcMapping.CRYSTALLINE_DARK_BEAST.getScaleY() / 128, 2);
		assertEquals(272, 145 * RetroNpcMapping.NIGHT_BEAST.getScaleY() / 128, 2);

		// Live moved the roles between ids: 2731 was the 2005 walk and is the modern attack
		RetroNpcData beast = RetroNpcMapping.DARK_BEAST;
		assertEquals(AnimationID.DM_ATTACK, beast.getAttackAnimationFor(AnimationID.DARK_BEAST_UPDATE_ATTACK));
		assertTrue(beast.isDefendAnimation(AnimationID.DARK_BEAST_UPDATE_DEFEND));
		assertTrue(beast.isDeathAnimation(AnimationID.DARK_BEAST_UPDATE_DEATH));
		assertEquals(16, AnimationID.DM_WALK);
		assertEquals(20, AnimationID.DM_DEATH);

		// Bundle when the pipeline is on, cache otherwise
		assertFalse(RetroNpcMapping.requiresInjectedGeometry(RetroNpcCategory.DARK_BEASTS));
		assertTrue(RetroNpcMapping.usesInjectedGeometry(RetroNpcCategory.DARK_BEASTS));

		// By registered id only; the revenant and its Deadman copy keep their modern look
		assertNull(RetroNpcMapping.get(0, "Dark beast"));
		assertNull(RetroNpcMapping.get(0, "Night beast"));
		assertNull(RetroNpcMapping.get(NpcID.WILD_CAVE_DARKBEAST, "Revenant dark beast"));
		assertNull(RetroNpcMapping.get(NpcID.WILD_CAVE_DARKBEAST_DEADMAN, "Revenant dark beast"));
	}

	@Test
	public void testChompyBirds()
	{
		// archetype, kit, scale, live id, live name
		Object[][] rows = {
			{RetroNpcMapping.CHOMPY_BIRD, 3445, 180, NpcID.CHOMPYBIRD, "Chompy bird"},
			{RetroNpcMapping.CHOMPY_BIRD_DEAD, 3445, 180, NpcID.CHOMPYBIRD_DEAD, "Chompy bird"},
			{RetroNpcMapping.CHOMPY_CHICK_POH, 3445, 117, NpcID.POH_CHOMPYBIRD_PET, "Chompy chick"},
			{RetroNpcMapping.CHOMPY_CHICK_PET, 3445, 134, NpcID.CHOMPY_BIRD_PET, "Chompy chick"},
			{RetroNpcMapping.JUBBLY_BIRD, 13435, 128, NpcID._100_JUBBLY_BIRD, "Jubbly bird"},
			{RetroNpcMapping.JUBBLY_BIRD_DEAD, 13435, 128, NpcID._100_JUBBLY_BIRD_DEAD, "Jubbly bird"},
			{RetroNpcMapping.JUBBLY_JIVE_BIRD, 13435, 64, NpcID.SAILING_BT_JUBBLY_JIVE_BIRD, "Jubbly bird"}};

		int registered = 0;
		for (Object[] row : rows)
		{
			RetroNpcData data = (RetroNpcData) row[0];
			boolean chompy = (int) row[1] == 3445;
			boolean dead = data == RetroNpcMapping.CHOMPY_BIRD_DEAD || data == RetroNpcMapping.JUBBLY_BIRD_DEAD;
			assertEquals(RetroNpcCategory.CHOMPY_BIRDS, data.getCategory());
			assertArrayEquals(new int[]{(int) row[1]}, data.getRetroModelIds());
			assertFalse(data.hasRecolors());
			assertEquals((int) row[2], data.getScaleXZ());
			assertEquals((int) row[2], data.getScaleY());

			// The retro clips themselves are left to play
			int[] retroClips = chompy ? new int[]{1005, 1006, 1007, 1008, 1009, 1010, 1011, 1012, 1013, 1014, 1015}
				: new int[]{3463, 3464, 3465, 3466, 3467, 3468, 1011};
			for (int retro : retroClips)
			{
				assertFalse(data.isAttackAnimation(retro));
				assertFalse(data.isDefendAnimation(retro));
				assertFalse(data.isDeathAnimation(retro));
				assertFalse(data.isMiscAnimation(retro));
			}

			// The fly clips and the dead stance are bundled clips, not intercepted
			int[] bundled = chompy
				? new int[]{AnimationID.CHOMPY_UPDATE_FLY_DOWN, AnimationID.CHOMPY_UPDATE_FLY_UP,
					AnimationID.CHOMPY_UPDATE_PERMADEATH}
				: new int[]{AnimationID.JUBBLY_UPDATE_FLY_DOWN, AnimationID.JUBBLY_UPDATE_FLY_UP,
					AnimationID.JUBBLY_UPDATE_PERMADEATH};
			for (int anim : bundled)
			{
				assertFalse(data.isAttackAnimation(anim));
				assertFalse(data.isDefendAnimation(anim));
				assertFalse(data.isDeathAnimation(anim));
				assertFalse(data.isMiscAnimation(anim));
			}

			if (chompy)
			{
				assertEquals(dead ? AnimationID.CHOMPY_UPDATE_PERMADEATH : AnimationID.CHOMPY_UPDATE_READY_AND_EXTRA,
					data.getIdleAnimationId());
				assertEquals(dead ? AnimationID.CHOMPY_UPDATE_PERMADEATH : AnimationID.CHOMPY_UPDATE_WALK,
					data.getWalkAnimationId());
				assertEquals(AnimationID.CHOMPY_UPDATE_ATTACK,
					data.getAttackAnimationFor(AnimationID.CHOMPY_UPDATE_ATTACK));
				assertEquals(AnimationID.CHOMPY_UPDATE_DEFEND, data.getDefendAnimationId());
				assertTrue(data.isDefendAnimation(AnimationID.CHOMPY_UPDATE_DEFEND));
				assertEquals(AnimationID.CHOMPY_UPDATE_DEATH, data.getDeathAnimationId());
				assertTrue(data.isDeathAnimation(AnimationID.CHOMPY_UPDATE_DEATH));

				// As testScorpions: the targets are in the intercept sets themselves, and
				// onAnimationChanged's early return (anim == target) makes each id map to itself
				assertTrue(data.isAttackAnimation(AnimationID.CHOMPY_UPDATE_ATTACK));
			}
			else
			{
				assertEquals(dead ? AnimationID.JUBBLY_UPDATE_PERMADEATH : AnimationID._100_JUBBLY_READY,
					data.getIdleAnimationId());
				assertEquals(dead ? AnimationID.JUBBLY_UPDATE_PERMADEATH : AnimationID._100_JUBBLY_WALK,
					data.getWalkAnimationId());
				assertEquals(AnimationID.CHOMPY_ATTACK, data.getAttackAnimationFor(AnimationID.JUBBLY_UPDATE_ATTACK));
				assertEquals(AnimationID._100_JUBBLY_DEFEND, data.getDefendAnimationId());
				assertTrue(data.isDefendAnimation(AnimationID.JUBBLY_UPDATE_DEFEND));
				assertEquals(AnimationID._100_JUBBLY_DEATH, data.getDeathAnimationId());
				assertTrue(data.isDeathAnimation(AnimationID.JUBBLY_UPDATE_DEATH));
				assertTrue(data.isAttackAnimation(AnimationID.JUBBLY_UPDATE_ATTACK));
				assertFalse(data.isAttackAnimation(AnimationID.CHOMPY_ATTACK));
			}

			assertSame("npc " + row[3], data, RetroNpcMapping.get((int) row[3], (String) row[4]));
			registered++;
		}
		assertEquals(7, registered);

		// The 2005 mesh is only in the bundle
		assertTrue(RetroNpcMapping.requiresInjectedGeometry(RetroNpcCategory.CHOMPY_BIRDS));

		// By registered id only
		assertNull(RetroNpcMapping.get(0, "Chompy bird"));
		assertNull(RetroNpcMapping.get(0, "Chompy chick"));
		assertNull(RetroNpcMapping.get(0, "Jubbly bird"));
	}

	@Test
	public void testMiscBirds()
	{
		RetroNpcCategory birds = RetroNpcCategory.MISC_BIRDS;
		short[] duckFind = {17694, 66, 86};

		// archetype, category, mesh, find, replace, scale, idle, walk, live ids, live name
		Object[][] rows = {
			{RetroNpcMapping.ENTRANA_FIREBIRD, birds, 2861, new short[0], new short[0], 128,
				AnimationID.FIREBIRD_READY, AnimationID.FIREBIRD_WALK, new int[]{NpcID.FIRE_BIRD}, "Entrana firebird"},
			{RetroNpcMapping.DESERT_PHOENIX, birds, 6205, new short[]{926, 941, 953}, new short[]{4750, 6057, 7112},
				128, AnimationID.FIREBIRD_READY, AnimationID.FIREBIRD_WALK, new int[]{NpcID.GOLEM_PHOENIX},
				"Desert Phoenix"},
			{RetroNpcMapping.SEAGULL, birds, 9462, new short[0], new short[0], 128,
				AnimationID.CHICKEN_READY, AnimationID.CHICKEN_WALK,
				new int[]{NpcID.SARIM_SEAGULL_PIER, NpcID.AKD_SEAGULL_NOOP}, "Seagull"},
			{RetroNpcMapping.SEAGULL_BIG, birds, 9462, new short[0], new short[0], 170,
				AnimationID.CHICKEN_READY, AnimationID.CHICKEN_WALK, new int[]{NpcID.SARIM_SEAGULL_PIER_BIG,
				NpcID.SARIM_SEAGULL_PIER_BIG_OUTDOORS, NpcID.IG_SEAGULL}, "Seagull"},
			{RetroNpcMapping.CROW, birds, 5443, new short[0], new short[0], 128,
				AnimationID.CROW_READY, AnimationID.CROW_WALK, new int[]{NpcID.CROW, NpcID.CROW4,
				NpcID.CROW_LUMB_PATROL, NpcID.CROW_LUMB_PATROL4, NpcID.HW24_CROW}, "Crow"},
			{RetroNpcMapping.CROW_2, birds, 5443, new short[0], new short[0], 128,
				AnimationID.CROW_READY2, AnimationID.CROW_WALK, new int[]{NpcID.CROW2, NpcID.CROW5,
				NpcID.CROW_LUMB_PATROL2, NpcID.CROW_LUMB_PATROL5}, "Crow"},
			{RetroNpcMapping.CROW_3, birds, 5443, new short[0], new short[0], 128,
				AnimationID.CROW_READY3, AnimationID.CROW_WALK, new int[]{NpcID.CROW3, NpcID.CROW6,
				NpcID.CROW_LUMB_PATROL3, NpcID.CROW_LUMB_PATROL6}, "Crow"},
			{RetroNpcMapping.JUNGLE_BIRD_GREEN, birds, 4836, new short[]{7070, 9123}, new short[]{18107, 6845}, 64,
				AnimationID.BIRD_WALK, AnimationID.BIRD_WALK, new int[]{NpcID.MM_JUNGLE_BIRD_GREEN}, "Bird"},
			{RetroNpcMapping.JUNGLE_BIRD_BLUE, birds, 4836, new short[]{7070, 9123}, new short[]{-25770, 9166}, 64,
				AnimationID.BIRD_WALK, AnimationID.BIRD_WALK,
				new int[]{NpcID.MM_JUNGLE_BIRD_BLUE, NpcID.SW_BIRD_BLUE}, "Bird"},
			{RetroNpcMapping.GULL, birds, 2850, new short[0], new short[0], 128,
				AnimationID.BIRD_READY, AnimationID.BIRD_WALK,
				new int[]{NpcID.SEABIRD1, NpcID.GULL2, NpcID.NAUGHTYSEABIRD}, "Gull"},
			{RetroNpcMapping.GULL_DARK, birds, 2850, new short[]{7070, 11200}, new short[]{82, -30175}, 128,
				AnimationID.BIRD_READY, AnimationID.BIRD_WALK, new int[]{NpcID.GULL1, NpcID.TRAWLER_GULL}, "Gull"},
			{RetroNpcMapping.GULL_BROWN, birds, 2850, new short[]{7070, 9123, 11200},
				new short[]{10361, 14433, 7101}, 128, AnimationID.BIRD_READY, AnimationID.BIRD_WALK,
				new int[]{NpcID.FEVER_SEAGULL, NpcID.SEAGULL}, "Gull"},
			{RetroNpcMapping.CRIMSON_SWIFT, birds, 2850, new short[]{7070, 9123}, new short[]{929, 960}, 128,
				AnimationID.BIRD_READY, AnimationID.BIRD_WALK, new int[]{NpcID.HUNTING_BIRD_JUNGLE}, "Crimson swift"},
			{RetroNpcMapping.GOLDEN_WARBLER, birds, 2850, new short[]{7070, 9123}, new short[]{5056, 127}, 128,
				AnimationID.BIRD_READY, AnimationID.BIRD_WALK, new int[]{NpcID.HUNTING_BIRD_DESERT}, "Golden warbler"},
			{RetroNpcMapping.COPPER_LONGTAIL, birds, 2850, new short[0], new short[0], 128,
				AnimationID.BIRD_READY, AnimationID.BIRD_WALK, new int[]{NpcID.HUNTING_BIRD_WOODLAND},
				"Copper longtail"},
			{RetroNpcMapping.DUCK, RetroNpcCategory.MISC_BIRD_DUCKS, 2847, new short[0], new short[0], 128,
				AnimationID.DUCK_REWORK_WALK, AnimationID.DUCK_REWORK_WALK,
				new int[]{NpcID.DUCK, NpcID.KW_DUCK_GUY, NpcID.DUCK_NOOP}, "Duck"},
			{RetroNpcMapping.DUCK_FEMALE, RetroNpcCategory.MISC_BIRD_DUCKS, 2847, duckFind,
				new short[]{5667, 5660, 5910}, 128, AnimationID.DUCK_REWORK_WALK, AnimationID.DUCK_REWORK_WALK,
				new int[]{NpcID.DUCK_FEMALE, NpcID.DUCK_FEMALE_NOOP}, "Duck"},
			{RetroNpcMapping.DUCK_ON_LAND, RetroNpcCategory.MISC_BIRD_DUCKS, 2847, duckFind,
				new short[]{5667, 5660, 5910}, 128, AnimationID.DUCK_REWORK_WALK, AnimationID.DUCK_REWORK_WALK,
				new int[]{NpcID.DUCK_UPDATE_ON_LAND_DUCK}, "Duck"},
			{RetroNpcMapping.DUCKLING, RetroNpcCategory.MISC_BIRD_DUCKS, 2847, duckFind,
				new short[]{5838, 5838, 5910}, 64, AnimationID.DUCK_REWORK_WALK, AnimationID.DUCK_REWORK_WALK,
				new int[]{NpcID.DUCKLING, NpcID.DUCK_UPDATE_DUCKLINGS}, "Duckling"}};

		int registered = 0;
		for (Object[] row : rows)
		{
			RetroNpcData data = (RetroNpcData) row[0];
			assertEquals(row[1], data.getCategory());
			assertArrayEquals(new int[]{(int) row[2]}, data.getRetroModelIds());
			assertArrayEquals((short[]) row[3], data.getOriginalColors());
			assertArrayEquals((short[]) row[4], data.getReplacementColors());
			assertEquals((int) row[5], data.getScaleXZ());
			assertEquals((int) row[5], data.getScaleY());
			assertEquals((int) row[6], data.getIdleAnimationId());
			assertEquals((int) row[7], data.getWalkAnimationId());

			for (int id : (int[]) row[8])
			{
				assertSame("npc " + id, data, RetroNpcMapping.get(id, (String) row[9]));
				registered++;
			}
		}
		assertEquals(41, registered);

		// Only the land duck drops the water ripples
		assertArrayEquals(new short[]{127}, RetroNpcMapping.DUCK_ON_LAND.getHiddenColors());
		assertArrayEquals(new short[0], RetroNpcMapping.DUCK_FEMALE.getHiddenColors());
		assertArrayEquals(new short[0], RetroNpcMapping.DUCK.getHiddenColors());
		assertArrayEquals(new short[0], RetroNpcMapping.DUCKLING.getHiddenColors());

		RetroNpcData firebird = RetroNpcMapping.ENTRANA_FIREBIRD;
		assertEquals(AnimationID.FIREBIRD_ATTACK, firebird.getAttackAnimationFor(AnimationID.FIREBIRD_UPDATE_ATTACK));
		assertTrue(firebird.isDefendAnimation(AnimationID.FIREBIRD_UPDATE_DEFEND));
		assertEquals(AnimationID.FIREBIRD_BLOCK, firebird.getDefendAnimationId());
		assertTrue(firebird.isDeathAnimation(AnimationID.FIREBIRD_UPDATE_DEATH));
		assertEquals(AnimationID.FIREBIRD_DEATH, firebird.getDeathAnimationId());

		RetroNpcData seagull = RetroNpcMapping.SEAGULL;
		assertEquals(AnimationID.CHICKEN_ATTACK, seagull.getAttackAnimationFor(AnimationID.SEAGULL_ATTACK));
		assertTrue(seagull.isDefendAnimation(AnimationID.SEAGULL_DEFEND));
		assertEquals(AnimationID.CHICKEN_BLOCK, seagull.getDefendAnimationId());
		assertTrue(seagull.isDeathAnimation(AnimationID.SEAGULL_DEATH));
		assertEquals(AnimationID.CHICKEN_DEATH, seagull.getDeathAnimationId());
		assertTrue(seagull.isMiscAnimation(AnimationID.SEAGULL_READY_AND_FLY_TEST));

		RetroNpcData gull = RetroNpcMapping.GULL;
		assertEquals(AnimationID.BIRD_ATTACK, gull.getAttackAnimationFor(AnimationID.BIRD_FLYING_UPDATE_ATTACK));
		assertEquals(AnimationID.BIRD_ATTACK, gull.getAttackAnimationFor(AnimationID.BIRD_FLYING_UPDATE_ATTACK_MERGE));
		assertTrue(gull.isDefendAnimation(AnimationID.BIRD_FLYING_UPDATE_DEFEND));
		assertEquals(AnimationID.BIRD_BLOCK, gull.getDefendAnimationId());
		for (int death : new int[]{AnimationID.BIRD_FLYING_UPDATE_DEATH, AnimationID.BIRD_FLYING_UPDATE_DEATH_LARGE_BIRD,
			AnimationID.BIRD_FLYING_UPDATE_DEATH_MEDIUM_BIRD})
		{
			assertTrue(gull.isDeathAnimation(death));
		}
		assertEquals(AnimationID.BIRD_DEATH, gull.getDeathAnimationId());

		// Snare landings fall back to the idle
		RetroNpcData swift = RetroNpcMapping.CRIMSON_SWIFT;
		for (int trap : new int[]{AnimationID.BIRD_LANDONTRAP, AnimationID.BIRD_LEAVETRAP,
			AnimationID.BIRD_LANDS_ON_TRAP, AnimationID.BIRD_LANDS_ON_TRAP_AND_FLIES_OFF})
		{
			assertTrue(swift.isMiscAnimation(trap));
		}
		assertEquals(AnimationID.BIRD_READY, swift.getMiscAnimationId());
		assertEquals(AnimationID.BIRD_WALK, RetroNpcMapping.JUNGLE_BIRD_GREEN.getMiscAnimationId());
		assertEquals(AnimationID.CROW_READY2, RetroNpcMapping.CROW_2.getMiscAnimationId());

		// The duck plays bundle clips keyed under the modern ids it intercepts
		RetroNpcData duck = RetroNpcMapping.DUCK;
		assertEquals(AnimationID.SEAGULL_ATTACK, duck.getAttackAnimationFor(AnimationID.SEAGULL_ATTACK));
		assertEquals(AnimationID.SEAGULL_DEFEND, duck.getDefendAnimationId());
		assertEquals(AnimationID.DUCK_REWORK_DEATH, duck.getDeathAnimationId());
		assertTrue(duck.isDeathAnimation(AnimationID.SEAGULL_DEATH));
		assertEquals(AnimationID.DUCK_REWORK_WALK, duck.getMiscAnimationId());
		assertTrue(duck.isMiscAnimation(AnimationID.DUCK_REWORK_READY));
		assertTrue(duck.isMiscAnimation(AnimationID.DUCK_REWORK_UNDERWATER_READY_AND_EXTRA));
		assertFalse(duck.isMiscAnimation(AnimationID.DUCK_REWORK_WALK));

		assertFalse(RetroNpcMapping.requiresInjectedGeometry(birds));
		assertFalse(RetroNpcMapping.usesInjectedGeometry(birds));
		assertTrue(RetroNpcMapping.requiresInjectedGeometry(RetroNpcCategory.MISC_BIRD_DUCKS));

		// By registered id only
		for (String name : new String[]{"Duck", "Duckling", "Ducklings", "Gull", "Seagull", "Crow", "Bird",
			"Phoenix", "Desert Phoenix", "Entrana firebird", "Crimson swift"})
		{
			assertNull(name, RetroNpcMapping.get(0, name));
		}

		// Unlisted families keep their modern look
		assertNull(RetroNpcMapping.get(NpcID.POH_PHOENIX_PET_GREEN, "Phoenix"));
		assertNull(RetroNpcMapping.get(NpcID.POH_PHOENIX_PET, "Phoenix"));
		assertNull(RetroNpcMapping.get(NpcID.GRYPHONBOSS_PET, "Gull"));
		assertNull(RetroNpcMapping.get(NpcID.CURRENT_DUCK_ON_LAND, "Duck"));
		assertNull(RetroNpcMapping.get(NpcID.SAILING_CHARTING_CURRENT_DUCK_MOVING, "Current duck"));
		assertNull(RetroNpcMapping.get(NpcID.CASTLE_DRAKAN_CROW, "Webbed-winged Crow"));
		assertNull(RetroNpcMapping.get(NpcID.SAILING_FRIGATEBIRD, "Frigatebird"));
	}

	/** Canifis: each live id on the shirt chosen for it, the wolf from the cache and the human from the bundle. */
	@Test
	public void testWerewolves()
	{
		// werewolf, its ids, human form, its ids
		Object[][] rows = {
			{RetroNpcMapping.WOLFMAN_RED, new int[]{2593, 2596, 2597, 2600},
				RetroNpcMapping.CANIFIS_MAN_RED, new int[]{2613, 2616, 2617, 2620}},
			{RetroNpcMapping.WOLFMAN_BLUE, new int[]{2594, 2599},
				RetroNpcMapping.CANIFIS_MAN_BLUE, new int[]{2614, 2619}},
			{RetroNpcMapping.WOLFMAN_GREEN, new int[]{2595, 2598},
				RetroNpcMapping.CANIFIS_MAN_GREEN, new int[]{2615, 2618}},
			{RetroNpcMapping.WOLFWOMAN_PURPLE, new int[]{2603, 2604, 2612},
				RetroNpcMapping.CANIFIS_WOMAN_PURPLE, new int[]{2623, 2624, 2632}},
			{RetroNpcMapping.WOLFWOMAN_YELLOW, new int[]{2602, 2605, 2608, 2609},
				RetroNpcMapping.CANIFIS_WOMAN_YELLOW, new int[]{2622, 2625, 2628, 2629}},
			{RetroNpcMapping.WOLFWOMAN_RED, new int[]{2601, 2606, 2607, 2610, 2611},
				RetroNpcMapping.CANIFIS_WOMAN_RED, new int[]{2621, 2626, 2627, 2630, 2631}},
			{RetroNpcMapping.WOLFMAN_GREEN_GODWARS, new int[]{NpcID.GODWARS_ANCIENT_WEREWOLF1}, null, new int[]{}},
			{RetroNpcMapping.WOLFMAN_BLUE_GODWARS, new int[]{NpcID.GODWARS_ANCIENT_WEREWOLF2}, null, new int[]{}},
			{RetroNpcMapping.WEREWOLF_GUARD, new int[]{NpcID.WAA_WEREWOLF_GUARD}, null, new int[]{}}};

		// Every live sequence named for the modern werewolf, bar its chathead
		int[] modern = {6536, 6537, 6538, 6539, 6540, 6541, 6542, 6543, 6544, 6545, 6546, 6547, 6548, 6549, 6554};

		int wolves = 0;
		int citizens = 0;
		for (Object[] row : rows)
		{
			RetroNpcData wolf = (RetroNpcData) row[0];
			assertEquals(RetroNpcCategory.WEREWOLVES, wolf.getCategory());
			assertArrayEquals(new int[]{3557}, wolf.getRetroModelIds());
			assertEquals(AnimationID.WEREWOLF_READY, wolf.getIdleAnimationId());
			assertEquals(AnimationID.WEREWOLF_WALK, wolf.getWalkAnimationId());
			assertEquals(AnimationID.WEREWOLF_ATTACK, wolf.getAttackAnimationFor(AnimationID.WEREWOLF_UPDATE_ATTACK));
			assertEquals(AnimationID.WEREWOLF_BLOCK, wolf.getDefendAnimationId());
			assertEquals(AnimationID.WEREWOLF_DEATH, wolf.getDeathAnimationId());
			assertEquals(AnimationID.WEREWOLF_READY, wolf.getMiscAnimationId());
			for (int clip : modern)
			{
				int claims = (wolf.isAttackAnimation(clip) ? 1 : 0) + (wolf.isDefendAnimation(clip) ? 1 : 0)
					+ (wolf.isDeathAnimation(clip) ? 1 : 0) + (wolf.isMiscAnimation(clip) ? 1 : 0);
				assertEquals("modern " + clip, 1, claims);
			}
			for (int retro = AnimationID.WEREWOLF_WALK; retro <= AnimationID.WEREWOLF_READY; retro++)
			{
				assertFalse(wolf.isAttackAnimation(retro));
				assertFalse(wolf.isDefendAnimation(retro));
				assertFalse(wolf.isDeathAnimation(retro));
				assertFalse(wolf.isMiscAnimation(retro));
			}
			for (int id : (int[]) row[1])
			{
				assertSame("npc " + id, wolf, RetroNpcMapping.get(id, "Werewolf"));
				wolves++;
			}

			RetroNpcData human = (RetroNpcData) row[2];
			for (int id : (int[]) row[3])
			{
				assertSame("npc " + id, human, RetroNpcMapping.get(id, "Boris"));
				citizens++;
			}
			if (human == null)
			{
				continue;
			}
			assertEquals(RetroNpcCategory.CANIFIS_CITIZENS, human.getCategory());
			assertEquals(0, human.getAssetKeyBase());
			assertTrue(human.hasChathead());
			assertFalse(wolf.hasChathead());
			assertEquals(AnimationID.HUMAN_READY, human.getIdleAnimationId());
			assertEquals(AnimationID.HUMAN_WALK_F, human.getWalkAnimationId());
			assertEquals(AnimationID.HUMAN_UNARMEDPUNCH, human.getAttackAnimationId());
			assertEquals(AnimationID.HUMAN_UNARMEDBLOCK, human.getDefendAnimationId());
			assertEquals(AnimationID.HUMAN_DEATH, human.getDeathAnimationId());
			assertEquals(AnimationID.HUMAN_TRANSFORM, human.getMiscAnimationId());
			assertTrue(human.isMiscAnimation(AnimationID.WEREWOLF_UPDATE_TRANSFORM_WEREWOLF));

			// A werewolf keeps its human form's shirt, and its fur is that human's hair
			short shirt = replacement(human, (short) 8741);
			assertEquals(shirt, replacement(wolf, (short) 8741));
			assertEquals(replacement(human, (short) 6798), replacement(wolf, (short) 4634));
		}
		assertEquals(23, wolves);
		assertEquals(20, citizens);

		// The gameval names pair a werewolf with the citizen twenty ids above it
		assertEquals(NpcID.CANAFIS_MAN1, NpcID.CANAFIS_WEREWOLF_MAN1 + 20);
		assertEquals(NpcID.CANAFIS_WOMAN12, NpcID.CANAFIS_WEREWOLF_WOMAN12 + 20);

		assertEquals(150, RetroNpcMapping.WOLFMAN_GREEN_GODWARS.getScaleXZ());
		assertEquals(150, RetroNpcMapping.WOLFMAN_BLUE_GODWARS.getScaleY());
		assertEquals(128, RetroNpcMapping.WOLFMAN_GREEN.getScaleXZ());
		assertArrayEquals(new int[]{5188}, RetroNpcMapping.WEREWOLF_GUARD.getChatheadModelIds());

		// By id alone: the name is shared by the agility course's werewolves and later quests'
		assertNull(RetroNpcMapping.get(NpcID.WEREWOLF_TRAINER_1, "Agility Trainer"));
		assertNull(RetroNpcMapping.get(9744, "Werewolf"));
		assertNull(RetroNpcMapping.get(-1, "Werewolf"));

		assertFalse(RetroNpcMapping.requiresInjectedGeometry(RetroNpcCategory.WEREWOLVES));
		assertTrue(RetroNpcMapping.requiresInjectedGeometry(RetroNpcCategory.CANIFIS_CITIZENS));
	}

	private static short replacement(RetroNpcData data, short find)
	{
		short[] finds = data.getOriginalColors();
		for (int i = 0; i < finds.length; i++)
		{
			if (finds[i] == find)
			{
				return data.getReplacementColors()[i];
			}
		}
		throw new AssertionError("no pair for " + find);
	}

	@Test
	public void testWolves()
	{
		short[] none = {};
		short[] fur = {61};
		short[] coat = {61, 90};
		// archetype, parts, find, replace, scaleXZ, scaleY, live ids, live name
		Object[][] rows = {
			{RetroNpcMapping.WOLF, new int[]{2937}, none, none, 128, 128,
				new int[]{NpcID.WOLF, NpcID.SOS_WAR_WOLF, NpcID.SOS_WAR_WOLF2}, "Wolf"},
			{RetroNpcMapping.WOLF_WHITE, new int[]{2937}, fur, new short[]{127}, 128, 128,
				new int[]{NpcID.PACK_WOLF_WHITER, NpcID.PACK_WOLF, NpcID.PACK_WOLF2, NpcID.PACK_WOLF3}, "Wolf"},
			{RetroNpcMapping.WOLF_WHITE, new int[]{2937}, fur, new short[]{127}, 128, 128,
				new int[]{NpcID.WHITEWOLF_SENTRY, NpcID.WHITEWOLF}, "White wolf"},
			{RetroNpcMapping.WOLF_FREMENNIK, new int[]{2937}, coat, new short[]{3239, 3247}, 128, 128,
				new int[]{NpcID.VIKING_WOLF}, "Wolf"},
			{RetroNpcMapping.BIG_WOLF, new int[]{2937}, fur, new short[]{127}, 170, 170,
				new int[]{NpcID.WOLFPACK_LEADER_WHITER, NpcID.WOLFPACK_LEADER}, "Big Wolf"},
			{RetroNpcMapping.BIG_WOLF, new int[]{2937}, fur, new short[]{127}, 170, 170,
				new int[]{NpcID.GWENITH_WHITE_WOLF}, "Dire Wolf"},
			{RetroNpcMapping.JUNGLE_WOLF, new int[]{2937}, coat, new short[]{10145, 8751}, 128, 128,
				new int[]{NpcID.JUNGLE_WOLF}, "Jungle Wolf"},
			{RetroNpcMapping.DESERT_WOLF, new int[]{2937}, coat, new short[]{8633, 8633}, 128, 128,
				new int[]{NpcID.DESERT_WOLF, NpcID.DESERT_WOLF2, NpcID.DESERT_WOLF3}, "Desert Wolf"},
			{RetroNpcMapping.DIRE_WOLF, new int[]{2937}, coat, new short[]{16, 28}, 170, 130,
				new int[]{NpcID.DIREWOLF}, "Dire Wolf"},
			{RetroNpcMapping.DIRE_WOLF_MINION, new int[]{2937}, coat, new short[]{16, 28}, 150, 110,
				new int[]{NpcID.MAG_DIREWOLF_MINION}, "Dire Wolf"},
			{RetroNpcMapping.DIRE_WOLF_ALPHA, new int[]{2937}, coat, new short[]{16, 28}, 200, 152,
				new int[]{NpcID.MAG_DIREWOLF}, "Dire Wolf Alpha"},
			{RetroNpcMapping.ICE_WOLF, new int[]{2937}, coat, new short[]{90, 111}, 128, 128,
				new int[]{NpcID.TROLLROMANCE_ICE_WOLF_1, NpcID.TROLLROMANCE_ICE_WOLF_1B}, "Ice wolf"},
			{RetroNpcMapping.ICE_WOLF_SMALL, new int[]{2937}, coat, new short[]{90, 111}, 110, 110,
				new int[]{NpcID.TROLLROMANCE_ICE_WOLF_2, NpcID.ICE_WOLF_2}, "Ice wolf"},
			{RetroNpcMapping.ICE_WOLF_PALE, new int[]{2937}, coat, new short[]{90, 82}, 128, 128,
				new int[]{NpcID.ICE_WOLF_1}, "Ice wolf"},
			{RetroNpcMapping.ICE_WOLF_PALE_LARGE, new int[]{2937}, coat, new short[]{90, 82}, 150, 150,
				new int[]{NpcID.ICE_WOLF_3}, "Ice wolf"},
			{RetroNpcMapping.ICE_WOLF_LARGE, new int[]{2937}, coat, new short[]{90, 111}, 160, 160,
				new int[]{NpcID.ICE_WOLF_4}, "Ice wolf"},
			{RetroNpcMapping.ICE_WOLF_LONG, new int[]{2937}, coat, new short[]{90, 111}, 145, 140,
				new int[]{NpcID.ICE_WOLF_5, NpcID.ICE_WOLF_6}, "Ice wolf"},
			{RetroNpcMapping.DOG, new int[]{2935}, none, none, 128, 128,
				new int[]{NpcID.DOG}, "Dog"},
			{RetroNpcMapping.GUARD_DOG, new int[]{2936}, none, none, 128, 128,
				new int[]{NpcID.GUARDDOG, NpcID.HOSIDIUS_GUARDDOG, NpcID.VMQ4_JANUS_GUARD_DOG_VISIBLE,
					NpcID.VMQ4_JANUS_GUARD_DOG_CS}, "Guard dog"},
			{RetroNpcMapping.GUARD_DOG, new int[]{2936}, none, none, 128, 128,
				new int[]{NpcID.MURDER_MYSTERY_GUARDDOG}, "Sinclair Guard dog"},
			// Dec-2006 def 3582
			{RetroNpcMapping.GUARD_DOG_POH, new int[]{2936, 14106}, new short[]{45, 16, 8, 9137},
				new short[]{5272, 5392, 3594, 5272}, 128, 128, new int[]{NpcID.POH_GUARDDOG}, "Guard dog"},
			{RetroNpcMapping.WILD_DOG, new int[]{4983}, new short[]{5547, 6461}, new short[]{28, 28}, 128, 128,
				new int[]{NpcID.DOG_WILD}, "Wild dog"},
			{RetroNpcMapping.WILD_DOG_SPIKED, new int[]{4984}, new short[]{5547, 6461}, new short[]{7704, 7465},
				128, 128, new int[]{NpcID.DOG_WILD_2}, "Wild dog"},
			{RetroNpcMapping.SHADOW_HOUND, new int[]{4983}, new short[]{5547, 6461, 127},
				new short[]{8070, 268, 9408}, 128, 128, new int[]{NpcID.SHADOW_DOG_WILD}, "Shadow Hound"},
			{RetroNpcMapping.JACKAL, new int[]{6503}, none, none, 128, 128,
				new int[]{NpcID.ICS_LITTLE_JACKAL, NpcID.ICS_LITTLE_JACKAL_ALT}, "Jackal"},
			{RetroNpcMapping.FOX, new int[]{4397}, none, none, 100, 100,
				new int[]{NpcID.VIKING_FOX}, "Fox"}};

		// Every live sequence on framemap 1491, the modern dog rig
		int[] modern = {6556, 6557, 6558, 6559, 6560, 6561, 6562, 6563, 6564, 6565, 6566, 6567, 6568, 6569,
			6570, 6571, 6572, 6573, 6574, 6576, 6577, 6578, 6579, 6580, 6581, 6582, 6583, 7269, 7270, 7280,
			7858, 8335, 10109, 10783, 10784, 10785, 10935, 11753, 11754, 11755, 11756, 12515, 12516, 14498,
			14499};
		assertEquals(45, modern.length);

		int registered = 0;
		for (Object[] row : rows)
		{
			RetroNpcData data = (RetroNpcData) row[0];
			// The dog meshes go through the bundle, which binds their stray vertex
			assertEquals(((int[]) row[1])[0] == 2937 ? RetroNpcCategory.WOLVES : RetroNpcCategory.DOGS,
				data.getCategory());
			assertArrayEquals((int[]) row[1], data.getRetroModelIds());
			assertArrayEquals((short[]) row[2], data.getOriginalColors());
			assertArrayEquals((short[]) row[3], data.getReplacementColors());
			assertEquals((int) row[4], data.getScaleXZ());
			assertEquals((int) row[5], data.getScaleY());
			assertFalse(data.hasChathead());

			assertEquals(AnimationID.DOG_READY, data.getIdleAnimationId());
			assertEquals(AnimationID.DOG_READY, data.getMiscAnimationId());
			assertEquals(AnimationID.DOG_WALK, data.getWalkAnimationId());
			assertEquals(AnimationID.DOG_ATTACK, data.getAttackAnimationId());
			assertEquals(AnimationID.DOG_BLOCK, data.getDefendAnimationId());
			assertEquals(AnimationID.DOG_DEATH, data.getDeathAnimationId());

			for (int clip : modern)
			{
				int claims = (data.isAttackAnimation(clip) ? 1 : 0) + (data.isDefendAnimation(clip) ? 1 : 0)
					+ (data.isDeathAnimation(clip) ? 1 : 0) + (data.isMiscAnimation(clip) ? 1 : 0);
				assertEquals("modern " + clip, 1, claims);
			}

			// The retro clips themselves are left to play
			for (int retro = AnimationID.DOG_WALK; retro <= AnimationID.DOG_DEATH; retro++)
			{
				assertFalse(data.isAttackAnimation(retro));
				assertFalse(data.isDefendAnimation(retro));
				assertFalse(data.isDeathAnimation(retro));
				assertFalse(data.isMiscAnimation(retro));
			}

			for (int id : (int[]) row[6])
			{
				assertSame("npc " + id, data, RetroNpcMapping.get(id, (String) row[7]));
				registered++;
			}
		}
		assertEquals(42, registered);

		RetroNpcData wolf = RetroNpcMapping.WOLF;
		assertEquals(AnimationID.DOG_ATTACK, wolf.getAttackAnimationFor(AnimationID.DOG_UPDATE_WOLF_ATTACK));
		assertTrue(wolf.isDefendAnimation(AnimationID.DOG_UPDATE_FOX_DEFEND));
		assertTrue(wolf.isDeathAnimation(AnimationID.DOG_UPDATE_WOLF_DEATH_QUICK));
		assertTrue(wolf.isMiscAnimation(AnimationID.DOG_UPDATE_WOLF_WALK_SLOW));
		assertEquals(74, AnimationID.DOG_WALK);
		assertEquals(78, AnimationID.DOG_DEATH);

		// Cache path: meshes and clips both survive
		assertFalse(RetroNpcMapping.requiresInjectedGeometry(RetroNpcCategory.WOLVES));
		assertFalse(RetroNpcMapping.usesInjectedGeometry(RetroNpcCategory.WOLVES));
		// Bundle when the pipeline is on, cache otherwise
		assertFalse(RetroNpcMapping.requiresInjectedGeometry(RetroNpcCategory.DOGS));
		assertTrue(RetroNpcMapping.usesInjectedGeometry(RetroNpcCategory.DOGS));

		// By registered id only
		for (String name : new String[]{"Wolf", "Big Wolf", "Dire Wolf", "Ice wolf", "Dog", "Guard dog",
			"Wild dog", "Jackal", "Fox", "Shadow Hound"})
		{
			assertNull(name, RetroNpcMapping.get(0, name));
		}

		// Unlisted lookalikes keep their modern look
		assertNull(RetroNpcMapping.get(3238, "Vampyric hound"));
		assertNull(RetroNpcMapping.get(16495, "Guard dog"));
		assertNull(RetroNpcMapping.get(12548, "Fox"));

		// Hellhounds stay on their own rows
		assertEquals(RetroNpcCategory.HELLHOUNDS, RetroNpcMapping.get(0, "Hellhound").getCategory());
	}

	@Test
	public void testTerrorbirds()
	{
		// archetype, parts, walk, attack, defend, death, live ids, live name
		Object[][] rows = {
			{RetroNpcMapping.TERRORBIRD, new int[]{3011}, AnimationID.TERRORBIRD_WALK,
				AnimationID.TERRORBIRD_ATTACK, AnimationID.TERRORBIRD_BLOCK, AnimationID.TERRORBIRD_DEATH,
				new int[]{NpcID.TERRORBIRD, NpcID.TERRORBIRD2, NpcID.TERRORBIRD3}, "Terrorbird"},
			{RetroNpcMapping.TERRORBIRD_MOUNTED, new int[]{3012}, AnimationID.TERRORBIRD_MOUNTED_WALK,
				AnimationID.TERRORBIRD_MOUNTED_ATTACK, AnimationID.TERRORBIRD_MOUNTED_BLOCK,
				AnimationID.TERRORBIRD_MOUNTED_DEATH,
				new int[]{NpcID.TERRORBIRD_MOUNTED}, "Mounted terrorbird gnome"},
			{RetroNpcMapping.TERRORBIRD_MOUNTED_SPEAR, new int[]{3013}, AnimationID.TERRORBIRD_MOUNTED_WALK,
				AnimationID.TERRORBIRD_MOUNTED_ATTACK_SPEAR, AnimationID.TERRORBIRD_MOUNTED_BLOCK,
				AnimationID.TERRORBIRD_MOUNTED_DEATH,
				new int[]{NpcID.TERRORBIRD_MOUNTEDSPEAR, NpcID.BATTLEFIELD_TERRORBIRD_MOUNTEDSPEAR,
					NpcID.BATTLEFIELD_TERRORBIRD_MOUNTEDSPEAR2, NpcID.BATTLEFIELD_TERRORBIRD_MOUNTEDSPEAR3},
				"Mounted terrorbird gnome"},
			// Dec-2006 def 4570
			{RetroNpcMapping.TERRORCHICK_MOUNTED, new int[]{17161, 17160}, AnimationID.TERRORBIRD_MOUNTED_WALK,
				AnimationID.TERRORBIRD_MOUNTED_ATTACK, AnimationID.TERRORBIRD_MOUNTED_BLOCK,
				AnimationID.TERRORBIRD_MOUNTED_DEATH,
				new int[]{NpcID.ALUFT_DELIVERY_MOUNTED_TERRORCHIC}, "Mounted terrorchick gnome"}};

		int[] modernBird = {AnimationID.POG_TERROR_BIRD_WALK, AnimationID.POG_TERROR_BIRD_READY,
			AnimationID.POG_TERROR_BIRD_READY_EXTRA, AnimationID.POG_TERROR_BIRD_ATTACK,
			AnimationID.POG_TERROR_BIRD_DEFEND, AnimationID.POG_TERROR_BIRD_DEATH,
			AnimationID.TERROR_BIRD_READY_EXTRA};
		int[] modernMounted = {AnimationID.MOUNTED_TERRORBIRD_GNOME_HANDS_OVER_FOOD,
			AnimationID.TERRORCHICK_FOOD_DELIVERY, 6790, 6791, 6792, 6793, 6794, 6795, 6796, 6797, 6798, 6799};

		int registered = 0;
		for (Object[] row : rows)
		{
			RetroNpcData data = (RetroNpcData) row[0];
			boolean mounted = (int) row[2] == AnimationID.TERRORBIRD_MOUNTED_WALK;
			int ready = mounted ? AnimationID.TERRORBIRD_MOUNTED_READY : AnimationID.TERRORBIRD_READY;

			assertEquals(RetroNpcCategory.TERRORBIRDS, data.getCategory());
			assertArrayEquals((int[]) row[1], data.getRetroModelIds());
			assertFalse(data.hasRecolors());
			assertEquals(128, data.getScaleXZ());
			assertEquals(128, data.getScaleY());
			assertFalse(data.hasChathead());

			assertEquals(ready, data.getIdleAnimationId());
			assertEquals(ready, data.getMiscAnimationId());
			assertEquals((int) row[2], data.getWalkAnimationId());
			assertEquals((int) row[3], data.getAttackAnimationId());
			assertEquals((int) row[4], data.getDefendAnimationId());
			assertEquals((int) row[5], data.getDeathAnimationId());

			// Every modern clip the NPC can be sent is taken off the modern rig
			for (int modern : mounted ? modernMounted : modernBird)
			{
				assertTrue("modern " + modern, data.isAttackAnimation(modern) || data.isDefendAnimation(modern)
					|| data.isDeathAnimation(modern) || data.isMiscAnimation(modern));
			}

			// The retro clips themselves are left to play
			for (int retro = AnimationID.TERRORBIRD_WALK; retro <= AnimationID.TERRORBIRD_MOUNTED_DEATH; retro++)
			{
				assertFalse(data.isAttackAnimation(retro));
				assertFalse(data.isDefendAnimation(retro));
				assertFalse(data.isDeathAnimation(retro));
				assertFalse(data.isMiscAnimation(retro));
			}

			for (int id : (int[]) row[6])
			{
				assertSame("npc " + id, data, RetroNpcMapping.get(id, (String) row[7]));
				registered++;
			}
		}
		assertEquals(9, registered);

		RetroNpcData bird = RetroNpcMapping.TERRORBIRD;
		assertEquals(AnimationID.TERRORBIRD_ATTACK, bird.getAttackAnimationFor(AnimationID.POG_TERROR_BIRD_ATTACK));
		assertTrue(bird.isDefendAnimation(AnimationID.POG_TERROR_BIRD_DEFEND));
		assertTrue(bird.isDeathAnimation(AnimationID.POG_TERROR_BIRD_DEATH));
		RetroNpcData spear = RetroNpcMapping.TERRORBIRD_MOUNTED_SPEAR;
		assertEquals(AnimationID.TERRORBIRD_MOUNTED_ATTACK_SPEAR,
			spear.getAttackAnimationFor(AnimationID.MOUNTED_TERRORBIRD_ATTACK));
		assertTrue(spear.isDefendAnimation(AnimationID.MOUNTED_TERRORBIRD_DEFEND));
		assertTrue(spear.isDeathAnimation(AnimationID.MOUNTED_TERRORBIRD_DEATH));

		// The 2005 Chompy's ids, which the modern terrorbird clips now sit on
		assertEquals(1007, AnimationID.POG_TERROR_BIRD_WALK);
		assertEquals(321, AnimationID.TERRORBIRD_WALK);

		// Cache path: meshes and clips both survive
		assertFalse(RetroNpcMapping.requiresInjectedGeometry(RetroNpcCategory.TERRORBIRDS));
		assertFalse(RetroNpcMapping.usesInjectedGeometry(RetroNpcCategory.TERRORBIRDS));

		// By registered id only
		assertNull(RetroNpcMapping.get(0, "Terrorbird"));
		assertNull(RetroNpcMapping.get(0, "Mounted terrorbird gnome"));
		assertNull(RetroNpcMapping.get(0, "Mounted terrorchick gnome"));
		assertNull(RetroNpcMapping.get(0, "Terrorbird display"));

		// Unlisted terrorbirds keep their modern look
		assertNull(RetroNpcMapping.get(NpcID.ALUFT_TERRORCHIC, "Terrorchick gnome"));
		assertNull(RetroNpcMapping.get(NpcID.VM_NATURAL_HISTORY_DISPLAY_CASE_TERROR_BIRD, "Terrorbird display"));
		assertNull(RetroNpcMapping.get(12464, "Mutated Terrorbird"));
		for (int id = 12480; id <= 12485; id++)
		{
			assertNull(RetroNpcMapping.get(id, "Terrorbird Guard"));
		}
		for (int id = 12491; id <= 12504; id++)
		{
			assertNull(RetroNpcMapping.get(id, "Warped Terrorbird"));
		}
	}

	@Test
	public void testMummies()
	{
		short[] find = {10304, 7269, 10353, 0};
		short[] replace = {6439, 6466, 4416, 7054};
		short[] find7273 = {10304, 7269, 10353, 0, 7273};
		short[] replace7273 = {6439, 6466, 4416, 7054, 4416};
		short[] find5231 = {10304, 7269, 10353, 0, 5231};
		short[] replace5231 = {6439, 6466, 4416, 7054, 5598};

		// archetype, body, find, replace, plain live ids, burning archetype, burning live id
		Object[][] rows = {
			{RetroNpcMapping.MUMMY_1, 6277, find, replace,
				new int[]{NpcID.DESERTTREASURE_MUMMY_1, NpcID.ICS_LITTLE_MUMMY_1, NpcID.NTK_MUMMY_1},
				RetroNpcMapping.BURNING_MUMMY_1, NpcID.DESERTTREASURE_MUMMY_1_ON_FIRE},
			{RetroNpcMapping.MUMMY_2, 6278, find7273, replace7273,
				new int[]{NpcID.DESERTTREASURE_MUMMY_2, NpcID.ICS_LITTLE_MUMMY_2, NpcID.NTK_MUMMY_2},
				RetroNpcMapping.BURNING_MUMMY_2, NpcID.DESERTTREASURE_MUMMY_2_ON_FIRE},
			{RetroNpcMapping.MUMMY_3, 6279, find7273, replace7273,
				new int[]{NpcID.DESERTTREASURE_MUMMY_3, NpcID.ICS_LITTLE_MUMMY_3, NpcID.NTK_MUMMY_3},
				RetroNpcMapping.BURNING_MUMMY_3, NpcID.DESERTTREASURE_MUMMY_3_ON_FIRE},
			{RetroNpcMapping.MUMMY_4, 6280, find7273, replace7273,
				new int[]{NpcID.DESERTTREASURE_MUMMY_4, NpcID.ICS_LITTLE_MUMMY_4, NpcID.NTK_MUMMY_4},
				RetroNpcMapping.BURNING_MUMMY_4, NpcID.DESERTTREASURE_MUMMY_4_ON_FIRE},
			{RetroNpcMapping.MUMMY_5, 6281, find5231, replace5231,
				new int[]{NpcID.DESERTTREASURE_MUMMY_5, NpcID.ICS_LITTLE_MUMMY_5, NpcID.NTK_MUMMY_5},
				RetroNpcMapping.BURNING_MUMMY_5, NpcID.DESERTTREASURE_MUMMY_5_ON_FIRE}};

		int[] emerges = {AnimationID.MUMMY_UPDATE_EMERGE_NORTH, AnimationID.MUMMY_UPDATE_EMERGE_SOUTH,
			AnimationID.MUMMY_UPDATE_EMERGE_EAST, AnimationID.MUMMY_UPDATE_EMERGE_WEST,
			AnimationID.DESERTTREASURE_MUMMY_EMERGE, AnimationID.DESERTTREASURE_MUMMY_EMERGE_EAST,
			AnimationID.DESERTTREASURE_MUMMY_EMERGE_SOUTH, AnimationID.DESERTTREASURE_MUMMY_EMERGE_WEST};

		for (Object[] row : rows)
		{
			RetroNpcData plain = (RetroNpcData) row[0];
			RetroNpcData burning = (RetroNpcData) row[5];
			int body = (int) row[1];

			assertEquals(RetroNpcCategory.MUMMIES, plain.getCategory());
			assertArrayEquals(new int[]{body}, plain.getRetroModelIds());
			assertArrayEquals(new int[]{body}, plain.getInjectedModelIds());
			assertEquals(AnimationID.DESERTTREASURE_MUMMY_READY, plain.getIdleAnimationId());
			assertEquals(AnimationID.DESERTTREASURE_MUMMY_WALK, plain.getWalkAnimationId());

			// The same mummy alight: its flames, and one clip standing or walking
			assertEquals(RetroNpcCategory.OTHER_MUMMIES, burning.getCategory());
			assertArrayEquals(new int[]{body, 6283}, burning.getRetroModelIds());
			assertEquals(AnimationID.DESERTTREASURE_MUMMY_WALK_ON_FIRE, burning.getIdleAnimationId());
			assertEquals(AnimationID.DESERTTREASURE_MUMMY_WALK_ON_FIRE, burning.getWalkAnimationId());

			for (RetroNpcData data : new RetroNpcData[]{plain, burning})
			{
				assertArrayEquals((short[]) row[2], data.getOriginalColors());
				assertArrayEquals((short[]) row[3], data.getReplacementColors());
				assertEquals(128, data.getScaleXZ());
				assertEquals(128, data.getScaleY());
				assertFalse(data.hasChathead());

				// Both the unarmed and the sword set of the rework
				assertEquals(AnimationID.DESERTTREASURE_MUMMY_ATTACK,
					data.getAttackAnimationFor(AnimationID.MUMMY_UPDATE_CIVILLIAN_ATTACK));
				assertEquals(AnimationID.DESERTTREASURE_MUMMY_ATTACK,
					data.getAttackAnimationFor(AnimationID.MUMMY_UPDATE_SWORD_ATTACK));
				assertEquals(AnimationID.DESERTTREASURE_MUMMY_BLOCK, data.getDefendAnimationId());
				assertTrue(data.isDefendAnimation(AnimationID.MUMMY_UPDATE_CIVILLIAN_DEFEND));
				assertTrue(data.isDefendAnimation(AnimationID.MUMMY_UPDATE_DEFEND));
				assertEquals(AnimationID.DESERTTREASURE_MUMMY_DEATH, data.getDeathAnimationId());
				assertTrue(data.isDeathAnimation(AnimationID.MUMMY_UPDATE_DEATH));

				// Live reworked 1930-1933 in place, so both emerge sets fall to the stance
				assertEquals(data.getIdleAnimationId(), data.getMiscAnimationId());
				for (int emerge : emerges)
				{
					assertTrue("emerge " + emerge, data.isMiscAnimation(emerge));
				}

				// The retro clips themselves are left to play
				for (int retro : new int[]{AnimationID.DESERTTREASURE_MUMMY_WALK,
					AnimationID.DESERTTREASURE_MUMMY_ATTACK, AnimationID.DESERTTREASURE_MUMMY_BLOCK,
					AnimationID.DESERTTREASURE_MUMMY_READY, AnimationID.DESERTTREASURE_MUMMY_DEATH,
					AnimationID.DESERTTREASURE_MUMMY_WALK_ON_FIRE, AnimationID.DESERTTREASURE_MUMMY_TURN_TO_ASH})
				{
					assertFalse(data.isAttackAnimation(retro));
					assertFalse(data.isDefendAnimation(retro));
					assertFalse(data.isDeathAnimation(retro));
					assertFalse(data.isMiscAnimation(retro));
				}
			}

			for (int id : (int[]) row[4])
			{
				assertSame("npc " + id, plain, RetroNpcMapping.get(id, "Mummy"));
			}
			assertSame(burning, RetroNpcMapping.get((int) row[6], "Mummy"));
		}

		RetroNpcData ashes = RetroNpcMapping.MUMMY_ASHES;
		assertEquals(RetroNpcCategory.OTHER_MUMMIES, ashes.getCategory());
		assertArrayEquals(new int[]{6284}, ashes.getRetroModelIds());
		assertFalse(ashes.hasRecolors());
		assertEquals(AnimationID.DESERTTREASURE_MUMMY_TURN_TO_ASH, ashes.getIdleAnimationId());
		assertEquals(AnimationID.DESERTTREASURE_MUMMY_TURN_TO_ASH, ashes.getWalkAnimationId());
		// The rework's stance, should it also be sent as an action, and its break-up
		assertTrue(ashes.isMiscAnimation(AnimationID.MUMMY_UPDATE_TURN_TO_ASH));
		assertTrue(ashes.isMiscAnimation(AnimationID.MUMMY_UPDATE_ASH_BREAKUP));
		assertEquals(AnimationID.DESERTTREASURE_MUMMY_TURN_TO_ASH, ashes.getMiscAnimationId());
		assertSame(ashes, RetroNpcMapping.get(NpcID.MUMMY_TURN_TO_ASH, "Mummy ashes"));
		assertSame(ashes, RetroNpcMapping.get(NpcID.MUMMY_F_TURN_TO_ASH, "Mummy ashes"));

		RetroNpcData guardian = RetroNpcMapping.GUARDIAN_MUMMY;
		assertEquals(RetroNpcCategory.OTHER_MUMMIES, guardian.getCategory());
		assertArrayEquals(new int[]{16423}, guardian.getRetroModelIds());
		assertFalse(guardian.hasRecolors());
		assertEquals(140, guardian.getScaleXZ());
		assertEquals(138, guardian.getScaleY());
		assertEquals(AnimationID.DESERTTREASURE_MUMMY_READY, guardian.getIdleAnimationId());
		assertEquals(AnimationID.DESERTTREASURE_MUMMY_WALK, guardian.getWalkAnimationId());
		assertArrayEquals(new int[]{16347}, guardian.getChatheadModelIds());
		assertEquals(RetroAssetBundle.NOV_HUMAN_KEY_BASE, guardian.getChatheadKeyBase());
		assertSame(guardian, RetroNpcMapping.get(NpcID.NTK_MUMMY_GUARDIAN, "Guardian mummy"));
		assertSame(guardian, RetroNpcMapping.get(NpcID.NTK_MUMMY_GUARDIAN_DUMMY, "Annoyed guardian mummy"));

		// The plain mummies are drawn from the bundle when it is there, for the emerge only it holds;
		// the rest never are
		assertFalse(RetroNpcMapping.requiresInjectedGeometry(RetroNpcCategory.MUMMIES));
		assertTrue(RetroNpcMapping.usesInjectedGeometry(RetroNpcCategory.MUMMIES));
		assertFalse(RetroNpcMapping.requiresInjectedGeometry(RetroNpcCategory.OTHER_MUMMIES));
		assertFalse(RetroNpcMapping.usesInjectedGeometry(RetroNpcCategory.OTHER_MUMMIES));

		// By registered id only, which is what keeps the Surprise Exam's desk mummy modern
		assertNull(RetroNpcMapping.get(0, "Mummy"));
		assertNull(RetroNpcMapping.get(0, "Mummy ashes"));
		assertNull(RetroNpcMapping.get(0, "Guardian mummy"));
		assertNull(RetroNpcMapping.get(NpcID.PATTERN_MUMMY_DESK, "Mummy"));
	}

	@Test
	public void testTheAngryGoblinWearsIts2006ModelInBothEras()
	{
		// Dec-2006 defs 3648 and 3663
		RetroNpcData angry = RetroNpcMapping.ANGRY_GOBLIN;
		assertEquals(RetroNpcCategory.GOBLINS, angry.getCategory());
		assertArrayEquals(new int[]{5535, 5542, 5544, 5554, 5547, 5541}, angry.getRetroModelIds());
		assertArrayEquals(new short[]{41, 14238, 8086, -22237, 935}, angry.getOriginalColors());
		assertArrayEquals(new short[]{4824, 1730, 3024, 970, 127}, angry.getReplacementColors());
		assertEquals(128, angry.getScaleXZ());
		assertEquals(128, angry.getScaleY());
		assertEquals(AnimationID.GOBLIN_READY, angry.getIdleAnimationId());
		assertEquals(AnimationID.GOBLIN_WALK, angry.getWalkAnimationId());
		assertFalse(angry.hasChathead());

		for (int id : new int[]{NpcID.SOULBANE_ANGER_GOBLIN, NpcID.SOULBANE_GOBLIN})
		{
			assertSame(angry, RetroNpcMapping.get(id, "Angry goblin", GoblinEra.RETRO_2005));
			assertSame(angry, RetroNpcMapping.get(id, "Angry goblin", GoblinEra.RETRO_2006));
			assertNull(RetroNpcMapping.get(id, "Angry goblin", GoblinEra.MODERN));
		}
		assertNull(RetroNpcMapping.get(0, "Angry goblin", GoblinEra.RETRO_2005));
		assertNull(RetroNpcMapping.get(0, "Angry goblin", GoblinEra.RETRO_2006));
	}

	@Test
	public void testTheGeneralsWearDefs296And297In2005()
	{
		RetroNpcData bentnoze = RetroNpcMapping.GENERAL_BENTNOZE;
		assertEquals(RetroNpcCategory.GOBLINS, bentnoze.getCategory());
		assertArrayEquals(new int[]{2952, 2953, 2955, 2956}, bentnoze.getRetroModelIds());
		assertArrayEquals(new short[]{916, 61, 14238}, bentnoze.getOriginalColors());
		assertArrayEquals(new short[]{933, 933, 11158}, bentnoze.getReplacementColors());
		assertEquals(128, bentnoze.getScaleXZ());
		assertEquals(AnimationID.GOBLIN_READY, bentnoze.getIdleAnimationId());
		assertEquals(AnimationID.GOBLIN_WALK, bentnoze.getWalkAnimationId());

		RetroNpcData wartface = RetroNpcMapping.GENERAL_WARTFACE;
		assertArrayEquals(new int[]{2951, 2953, 2955, 2956}, wartface.getRetroModelIds());
		assertArrayEquals(new short[]{916, 61}, wartface.getOriginalColors());
		assertArrayEquals(new short[]{22443, 22443}, wartface.getReplacementColors());

		for (int id : new int[]{NpcID.GENERAL_BENTNOZE_RED, NpcID.SLICE_CUTSCENE_BENTNOZE,
			NpcID.GENERAL_BENTNOZE_RED_NOOP})
		{
			assertSame(bentnoze, RetroNpcMapping.get(id, "General Bentnoze", GoblinEra.RETRO_2005));
			assertNotSame(bentnoze, RetroNpcMapping.get(id, "General Bentnoze", GoblinEra.RETRO_2006));
			assertNull(RetroNpcMapping.get(id, "General Bentnoze", GoblinEra.MODERN));
		}
		for (int id : new int[]{NpcID.GENERAL_WARTFACE_GREEN, NpcID.SLICE_CUTSCENE_WARTFACE,
			NpcID.GENERAL_WARTFACE_GREEN_NOOP})
		{
			assertSame(wartface, RetroNpcMapping.get(id, "General Wartface", GoblinEra.RETRO_2005));
			assertNull(RetroNpcMapping.get(id, "General Wartface", GoblinEra.MODERN));
		}
		// Id-only, and the two live still draws from defs 296 and 297 are left alone
		assertNull(RetroNpcMapping.get(0, "General Bentnoze", GoblinEra.RETRO_2005));
		assertNull(RetroNpcMapping.get(NpcID.GENERAL_BENTNOZE, "General Bentnoze", GoblinEra.RETRO_2005));
		assertNull(RetroNpcMapping.get(NpcID.GENERAL_WARTFACE, "General Wartface", GoblinEra.RETRO_2005));
	}

	@Test
	public void testRecipeForDisasterGeneralsKeepTheirPoseIn2005()
	{
		int[][] rows = {
			{NpcID._100_GENERAL_BENTNOZE, AnimationID._100_GOB_SIT, 2952},
			{NpcID.HUNDRED_GOBLIN_2, AnimationID._100_GOBTWO_SIT, 2952},
			{NpcID.HUNDRED_GOBLIN_2_FROZEN_BASE, AnimationID._100_GOBTWO_FROZE, 2952},
			{NpcID._100_GENERAL_WARTFACE, AnimationID._100_GOBTWO_SIT, 2951},
			{NpcID.HUNDRED_GOBLIN_1, AnimationID._100_GOB_SIT, 2951},
			{NpcID.HUNDRED_GOBLIN_1_FROZEN_BASE, AnimationID._100_GOB_FROZE, 2951}};
		for (int[] row : rows)
		{
			RetroNpcData d = RetroNpcMapping.get(row[0], "General", GoblinEra.RETRO_2005);
			assertNotNull("npc " + row[0], d);
			assertEquals("npc " + row[0], row[1], d.getIdleAnimationId());
			assertEquals("npc " + row[0], row[1], d.getWalkAnimationId());
			assertArrayEquals(new int[]{row[2], 2953, 2955, 2956}, d.getRetroModelIds());
			assertNull(RetroNpcMapping.get(row[0], "General", GoblinEra.MODERN));
		}
	}

	@Test
	public void testGrubfootWearsHis2006ModelInBothEras()
	{
		// Dec-2006 defs 4496-4498
		RetroNpcData brown = RetroNpcMapping.GRUBFOOT_BROWN;
		assertEquals(RetroNpcCategory.GOBLINS, brown.getCategory());
		assertArrayEquals(new int[]{2951, 2953, 2955, 5548, 5538, 5541}, brown.getRetroModelIds());
		assertArrayEquals(new short[]{916}, brown.getOriginalColors());
		assertArrayEquals(new short[]{6798}, brown.getReplacementColors());
		assertArrayEquals(new short[]{4932}, RetroNpcMapping.GRUBFOOT_ORANGE.getReplacementColors());
		assertArrayEquals(new short[]{-21604}, RetroNpcMapping.GRUBFOOT_BLUE.getReplacementColors());
		assertEquals(108, brown.getScaleXZ());
		assertEquals(108, brown.getScaleY());

		Object[][] rows = {
			{brown, new int[]{NpcID.CATWALK_GOBLIN_BROWN, NpcID.CATWALK_GOBLIN_BROWN_NOOP,
				NpcID.SLICE_CUTSCENE_GRUBFOOT, NpcID.LOTG_GRUBFOOT, NpcID.LOTG_GRUBFOOT_FOLLOWER}},
			{RetroNpcMapping.GRUBFOOT_ORANGE,
				new int[]{NpcID.CATWALK_GOBLIN_ORANGE, NpcID.CATWALK_GOBLIN_ORANGE_NOOP}},
			{RetroNpcMapping.GRUBFOOT_BLUE,
				new int[]{NpcID.CATWALK_GOBLIN_BLUE, NpcID.CATWALK_GOBLIN_BLUE_NOOP}}};
		for (Object[] row : rows)
		{
			for (int id : (int[]) row[1])
			{
				assertSame(row[0], RetroNpcMapping.get(id, "Grubfoot", GoblinEra.RETRO_2005));
				assertSame(row[0], RetroNpcMapping.get(id, "Grubfoot", GoblinEra.RETRO_2006));
				assertNull(RetroNpcMapping.get(id, "Grubfoot", GoblinEra.MODERN));
			}
		}
		assertNull(RetroNpcMapping.get(0, "Grubfoot", GoblinEra.RETRO_2005));
	}

	@Test
	public void testLostTribeCaveGoblinsResolveInBothEras()
	{
		Object[][] rows = {
			{NpcID.CAVE_GOBLIN, RetroNpcMapping.CAVE_GOBLINS.get(0)},
			{NpcID.CAVE_GOBLIN4, RetroNpcMapping.CAVE_GOBLINS.get(3)},
			{NpcID.CAVE_GOBLIN_MINER2, RetroNpcMapping.CAVE_GOBLIN_MINERS.get(1)},
			{NpcID.CAVE_GOBLIN_MINER3_MINING, RetroNpcMapping.CAVE_GOBLIN_MINERS_MINING.get(2)},
			{NpcID.CAVE_GOBLIN_GUARD1, RetroNpcMapping.CAVE_GOBLIN_GUARD_SPEAR},
			{NpcID.CAVE_GOBLIN_GUARD2, RetroNpcMapping.CAVE_GOBLIN_GUARD_CLUB},
			{NpcID.LOST_TRIBE_GUIDE_2OPS, RetroNpcMapping.CAVE_GOBLIN_GUARD_SPEAR},
			{NpcID.LOST_TRIBE_GUIDE_3OPS, RetroNpcMapping.CAVE_GOBLIN_GUARD_SPEAR},
			{NpcID.LOST_TRIBE_MISTAG_1OP, RetroNpcMapping.MISTAG},
			{NpcID.LOST_TRIBE_MISTAG_2OPS, RetroNpcMapping.MISTAG},
			{NpcID.LOST_TRIBE_MISTAG_3OPS, RetroNpcMapping.MISTAG},
			{NpcID.LOST_TRIBE_CUTSCENE_MISTAG, RetroNpcMapping.MISTAG_CUTSCENE},
			{NpcID.LOST_TRIBE_CUTSCENE_URTAG, RetroNpcMapping.UR_TAG}};
		for (Object[] row : rows)
		{
			int id = (int) row[0];
			RetroNpcData data = (RetroNpcData) row[1];
			assertEquals(RetroNpcCategory.CAVE_GOBLINS, data.getCategory());
			// One Nov-2005 row for both eras; the Modern era is the category's toggle, not the lookup's
			assertSame("npc " + id, data, RetroNpcMapping.get(id, "Cave goblin", GoblinEra.RETRO_2005));
			assertSame("npc " + id, data, RetroNpcMapping.get(id, "Cave goblin", GoblinEra.RETRO_2006));
		}

		RetroNpcData spear = RetroNpcMapping.CAVE_GOBLIN_GUARD_SPEAR;
		assertEquals(AnimationID.CAVE_GOBLIN_BONE_SPEAR_READY, spear.getIdleAnimationId());
		assertEquals(AnimationID.CAVE_GOBLIN_BONE_SPEAR_WALK, spear.getWalkAnimationId());
		assertEquals(AnimationID.CAVE_GOBLIN_BONE_SPEAR_ATTACK, spear.getAttackAnimationId());
		assertEquals(AnimationID.CAVE_GOBLIN_BONE_SPEAR_BLOCK, spear.getDefendAnimationId());
		assertEquals(AnimationID.CAVE_GOBLIN_BONE_CLUB_ATTACK,
			RetroNpcMapping.CAVE_GOBLIN_GUARD_CLUB.getAttackAnimationId());
		assertEquals(AnimationID.CAVE_GOBLIN_MINING,
			RetroNpcMapping.CAVE_GOBLIN_MINERS_MINING.get(0).getIdleAnimationId());
		assertEquals(AnimationID.CAVE_GOBLIN_DEATH, RetroNpcMapping.CAVE_GOBLINS.get(0).getDeathAnimationId());
	}

	/** No cache defines Dorgesh-Kaan's cave goblins, so nothing by that name resolves. */
	@Test
	public void testDorgeshKaanStaysModern()
	{
		int[] ids = {
			NpcID.DORGESH_MALE_1, NpcID.DORGESH_MALE_9, NpcID.DORGESH_FEMALE_1, NpcID.DORGESH_FEMALE_9,
			NpcID.DORGESH_FEMALE_PATROL1, NpcID.DORGESH_MALE_PATROL2,
			NpcID.SLICE_CAVE_GOBLIN1, NpcID.SLICE_CAVE_GOBLIN6,
			NpcID.WGS_CAVE_GOBLIN_1_VIS, NpcID.WGS_CAVE_GOBLIN_2_VIS,
			NpcID.DORGESH_URTAQ, NpcID.SLICE_URTAG_CUTSCENE, NpcID.DORGESH_ZANIK_THERE,
			// The transform parents: their children are what resolves
			NpcID.LOST_TRIBE_MISTAG, NpcID.LOST_TRIBE_GUIDE};
		for (GoblinEra era : new GoblinEra[]{GoblinEra.RETRO_2005, GoblinEra.RETRO_2006})
		{
			for (int id : ids)
			{
				assertNull("npc " + id, RetroNpcMapping.get(id, "Cave goblin", era));
				assertNull("npc " + id, RetroNpcMapping.get(id, "Ur-tag", era));
			}
			assertNull(RetroNpcMapping.get(0, "Cave goblin", era));
			assertNull(RetroNpcMapping.get(0, "Cave goblin miner", era));
			assertNull(RetroNpcMapping.get(0, "Cave goblin guard", era));
			assertNull(RetroNpcMapping.get(0, "Mistag", era));
		}
	}

	@Test
	public void testPrifddinasCitizensWearTheirClanColors()
	{
		short[] find = {9137, 9152, 8792, 16701, 8652, 7595, 8741};
		int[] maleHeads = {8266, 4020, 8264, 4021};

		// Every citizen and spectator is swapped, onto a Lletya outfit for its body, in the Nov range
		for (int id = NpcID.PRIF_CITIZEN_AMROD; id <= NpcID.PRIF_CITIZEN_ARANWE; id++)
		{
			RetroNpcData citizen = RetroNpcMapping.get(id, null);
			assertNotNull("citizen " + id + " must be swapped", citizen);
			assertEquals(RetroNpcCategory.ELVES, citizen.getCategory());
			assertEquals(RetroAssetBundle.NOV_HUMAN_KEY_BASE, citizen.getAssetKeyBase());
			assertArrayEquals(find, citizen.getOriginalColors());
			assertEquals(AnimationID.HUMAN_READY, citizen.getIdleAnimationId());
			int head = citizen.getRetroModelIds()[0];
			assertTrue("citizen " + id + " wears head " + head,
				head == 4030 || Arrays.stream(maleHeads).anyMatch(h -> h == head));
		}

		// One citizen per clan, carrying that clan's clothing onto the main garment, the secondary
		// cloth and the trim
		assertClan(NpcID.PRIF_CITIZEN_AMROD, false, 3738, 796, 920, 918);           // Hefin, crimson
		// Amrod wears the hooded Dalldav kit: chathead 4012 paints the hood 8741 where the body
		// paints it 7595, so both must land on the trim shade
		RetroNpcData amrod = Objects.requireNonNull(RetroNpcMapping.get(NpcID.PRIF_CITIZEN_AMROD, null));
		assertEquals(4021, amrod.getRetroModelIds()[0]);
		assertEquals(4012, amrod.getChatheadModelIds()[0]);
		assertEquals((short) 918, amrod.getReplacementColors()[6]);
		assertClan(NpcID.PRIF_CITIZEN_TATIE, true, 12, -27116, -26864, -26740);     // Amlodd, navy
		assertClan(NpcID.PRIF_CITIZEN_GELMIR, false, 3881, -27558, -32686, -32700); // Ithell, white
		assertClan(NpcID.PRIF_CITIZEN_ELENWE, true, 138, -32750, -32626, -32630);   // Iorwerth, near-black
		assertClan(NpcID.PRIF_CITIZEN_VAIRE, true, 8394, -14014, -14019, -14023);   // Trahaearn, pink
		assertClan(NpcID.PRIF_CITIZEN_ANAIRE, true, 3738, 13854, 13978, 14102);     // Cadarn, olive
		assertClan(NpcID.PRIF_CITIZEN_FINGON, false, 536, 9127, 9125, 9121);        // Crwys, yellow
		assertClan(NpcID.PRIF_CITIZEN_SALGANT, false, -26428, 32185, 32307, 32429); // Meilyr, teal
	}

	@Test
	public void testPrifddinasShopsBanksLordsAndGuards()
	{
		short[] find = {9137, 9152, 8792, 16701, 8652, 7595, 8741};

		// Shopkeepers and instructors are citizens like any other; a character with two ids keeps
		// one outfit across both
		assertClan(NpcID.PRIF_ARMOURSTORE, false, 3881, -32750, -32626, -32630); // Aneirin, Iorwerth
		assertClan(NpcID.PRIF_GARDENER, false, 4750, 9127, 9125, 9121);          // Oswallt, Crwys
		assertClan(NpcID.PRIF_SINGER1, true, 138, -14014, -14019, -14023);       // Reese, Trahaearn
		assertClan(NpcID.ZALCANO_INSTRUCTOR, true, 3881, -14014, -14019, -14023); // Rhiannon
		assertClan(NpcID.GAUNTLET_INSTRUCTOR, false, 5667, -27116, -26864, -26740); // Bryn
		assertSame(RetroNpcMapping.get(NpcID.PRIF_SINGER1, "Reese"),
			RetroNpcMapping.get(NpcID.PRIF_SINGER1_LEARNT, "Reese"));
		assertSame(RetroNpcMapping.get(NpcID.PRIF_ACORN_TRADER_NOT_SPOKEN, "Pennant"),
			RetroNpcMapping.get(NpcID.PRIF_ACORN_TRADER_SPOKEN, "Pennant"));
		assertSame(RetroNpcMapping.get(NpcID.PRIF_SINGER2, "Conwenna"),
			RetroNpcMapping.get(NpcID.PRIF_SINGER2_LEARNT, "Conwenna"));
		assertClan(NpcID.PRIF_LLIANN, true, 3738, -27558, -32686, -32700);       // Lliann, Ithell
		assertClan(NpcID.PRIF_SAWMILL_OPERATOR, false, 7467, 9127, 9125, 9121);  // Crwys
		assertClan(NpcID.PRIF_GEM, true, 8394, 32185, 32307, 32429);              // Glenda, Meilyr
		// The Gwenith villagers; Gwerin Hapus draws the hooded kit
		assertClan(NpcID.GWENITH_ELF_4, false, 28, 10520, 10644, 10768);        // Gwerin Hapus
		assertClan(NpcID.GWENITH_ELF_5, true, 28, 10520, 10644, 10768);         // Preswylwyr Dall
		assertClan(NpcID.GWENITH_ELF_6, true, 28, 10520, 10644, 10768);         // Marwolaeth Dawnsio
		assertEquals(4021, Objects.requireNonNull(RetroNpcMapping.get(NpcID.GWENITH_ELF_4, null)).getRetroModelIds()[0]);
		// The arena's gladiators are the city guard again
		assertArrayEquals(new int[]{4020, 4025, 4016, 4033, 4023},
			Objects.requireNonNull(RetroNpcMapping.get(NpcID.PRIF_GLADIATOR1, "Gladiator")).getRetroModelIds());

		// The bankers wear the Lletya bankers' own outfits, in the bank's grey
		RetroNpcData bankerM = Objects.requireNonNull(RetroNpcMapping.get(NpcID.PRIF_BANKERM1, "Banker"));
		assertArrayEquals(RetroNpcMapping.LLETYA_BANKER_MALE.getRetroModelIds(), bankerM.getRetroModelIds());
		assertArrayEquals(find, bankerM.getOriginalColors());
		RetroNpcData bankerF = Objects.requireNonNull(RetroNpcMapping.get(NpcID.PRIF_BANKERF2, "Banker"));
		assertArrayEquals(RetroNpcMapping.LLETYA_BANKER_FEMALE.getRetroModelIds(), bankerF.getRetroModelIds());
		assertEquals(135, bankerF.getScaleXZ());

		// Lords and ladies: one outfit per character across every form, in the clan's clothing
		for (int[] lord : new int[][]{
			{NpcID.SOTE_LORD_AMLODD_VIS, NpcID.SOTE_LORD_AMLODD_UPASS, NpcID.LORD_AMLODD, -27116},
			{NpcID.SOTE_LORD_CRWYS_VIS, NpcID.SOTE_LORD_CRWYS_UPASS, NpcID.LORD_CRWYS, 9127},
			{NpcID.LORD_IORWERTH_NEW, NpcID.LORD_IORWERTH_NEW, NpcID.LORD_IORWERTH_NEW, -32750},
			{NpcID.SOTE_LADY_MEILYR_VIS, NpcID.SOTE_LADY_MEILYR_UPASS, NpcID.LADY_MEILYR, 32185},
			{NpcID.SOTE_LADY_HEFIN_VIS, NpcID.SOTE_LADY_HEFIN_UPASS, NpcID.LADY_HEFIN, 796},
			{NpcID.SOTE_LADY_TRAHAEARN_VIS, NpcID.SOTE_LADY_TRAHAEARN_UPASS, NpcID.LADY_TRAHAEARN, -14014}})
		{
			RetroNpcData first = Objects.requireNonNull(RetroNpcMapping.get(lord[0], null));
			assertEquals(RetroAssetBundle.NOV_HUMAN_KEY_BASE, first.getAssetKeyBase());
			assertEquals((short) lord[3], first.getReplacementColors()[2]);
			assertSame(first, RetroNpcMapping.get(lord[1], null));
			assertSame(first, RetroNpcMapping.get(lord[2], null));
		}
		// Lord Baxtorian Cadarn is Baxtorian of the Waterfall Quest, and was not asked for
		assertNull(RetroNpcMapping.get(NpcID.LORD_CADARN, "Lord Baxtorian Cadarn"));

		// The city guards: the pike warrior's kit, the women on the Lletya women's head, in
		// the live crystal armor and brown boots rather than tan leathers that read as skin,
		// and the pike's colors kept; the corrupted guard is the warrior unchanged
		RetroNpcData guard = Objects.requireNonNull(RetroNpcMapping.get(NpcID.PRIF_GUARD0, "Guard"));
		assertArrayEquals(new int[]{4020, 4025, 4016, 4033, 4023}, guard.getRetroModelIds());
		assertArrayEquals(new short[]{9137, 9152, 16701, 7595, 12469, 6449, 25886}, guard.getOriginalColors());
		assertArrayEquals(new short[]{-22250, -22250, 32200, 3604, -30054, 7646, 7646}, guard.getReplacementColors());
		assertEquals(AnimationID.HUMAN_SCYTHE_SWEEP, guard.getAttackAnimationId());
		assertEquals(RetroAssetBundle.NOV_HUMAN_KEY_BASE, guard.getAssetKeyBase());
		for (int id = NpcID.PRIF_GUARD4; id <= NpcID.PRIF_CITY_GUARD; id++)
		{
			RetroNpcData female = Objects.requireNonNull(RetroNpcMapping.get(id, "Guard"));
			assertArrayEquals(new int[]{4030, 4025, 4016, 4033, 4023}, female.getRetroModelIds());
		}
		assertSame(RetroNpcMapping.NOV_ELF_WARRIOR, RetroNpcMapping.get(NpcID.PRIF_CITY_GUARD_EVIL, "Guard"));
		assertNull(RetroNpcMapping.get(NpcID.PRIF_CITY_GUARD_MULTI, null));
	}

	/**
	 * Every live NPC carrying the citizens' six recolors - three hair shades, three clothing - found by
	 * sweeping the whole live cache on 2026-10-16. All of them are Prifddinas or Lletya elves, so all
	 * of them must swap, the Gwenith villagers (9178-9180) included. The exceptions are the Deadman
	 * Prifddinas guards (6595, 11211), left out with every other Deadman guard.
	 */
	private static final int[] CITIZEN_RECOLOR_WEARERS = {
			1479, 1480, 9020, 9052, 9053, 9054, 9055, 9056, 9057, 9058, 9059, 9060, 9061, 9062, 9063, 9064,
			9065, 9066, 9067, 9068, 9069, 9070, 9071, 9072, 9073, 9074, 9075, 9076, 9077, 9078, 9079, 9080,
			9081, 9082, 9083, 9084, 9085, 9086, 9087, 9088, 9089, 9090, 9091, 9092, 9093, 9094, 9095, 9096,
			9097, 9098, 9099, 9100, 9101, 9102, 9103, 9104, 9105, 9106, 9107, 9108, 9109, 9110, 9111, 9112,
			9113, 9114, 9115, 9116, 9117, 9127, 9128, 9129, 9130, 9131, 9132, 9133, 9134, 9135, 9136, 9137,
			9138, 9139, 9140, 9141, 9142, 9143, 9144, 9150, 9151, 9152, 9153, 9154, 9155, 9156, 9157, 9158,
			9159, 9160, 9161, 9162, 9163, 9164, 9165, 9166, 9167, 9168, 9169, 9170, 9182, 9183, 9184, 9185,
			9178, 9179, 9180, 9186, 9187, 9188, 9189, 9190
	};

	@Test
	public void testEveryElfInTheCitizensColorsIsSwapped()
	{
		for (int id : CITIZEN_RECOLOR_WEARERS)
		{
			RetroNpcData elf = RetroNpcMapping.get(id, null);
			assertNotNull("NPC " + id + " wears the citizens' colors but is not swapped", elf);
			assertEquals(RetroNpcCategory.ELVES, elf.getCategory());
		}
		for (int id : new int[]{NpcID.DEADMAN_GUARD_PRIF_VIS, NpcID.DEADMAN_GUARD_PRIF_RANGE_VIS})
		{
			assertNull("NPC " + id + " must stay live", RetroNpcMapping.get(id, null));
		}
	}

	private static void assertClan(int id, boolean female, int hair, int cloth, int clothShade, int clothDark)
	{
		RetroNpcData citizen = Objects.requireNonNull(RetroNpcMapping.get(id, null));
		assertArrayEquals("citizen " + id, new short[]{(short) hair, (short) hair, (short) cloth, (short) cloth,
			(short) clothShade, (short) clothDark, (short) clothDark}, citizen.getReplacementColors());
		assertEquals("citizen " + id + " wears the wrong body", female, citizen.getRetroModelIds()[0] == 4030);
	}

	@Test
	public void testArdougneGuards()
	{
		// Ardougne's guards were registered against GUARD_DEFAULT, which put every one of them in
		// a Varrock uniform. They are a different 2005 costume, not a recolor: definition 32's
		// seven parts against definition 9's nine, sharing only the boots.
		RetroNpcData ardougne = RetroNpcMapping.get(NpcID.ARDOUGNE_GUARD, "Guard");
		assertNotNull("the Ardougne guard must resolve by id", ardougne);
		assertEquals(RetroNpcCategory.GUARDS, ardougne.getCategory());
		assertArrayEquals(new int[]{225, 301, 162, 179, 274, 185, 502}, ardougne.getRetroModelIds());
		assertArrayEquals(ardougne.getRetroModelIds(), ardougne.getInjectedModelIds());

		// Live ARDOUGNE_GUARD carries these same pairs, byte for byte, 20 years on - they are what
		// separates the two towns' kit. Held inline on the archetype rather than grafted: the one
		// "guard" name key belongs to the town guard, and applyCacheDefinitions only reaches
		// archetypes that hold one.
		assertTrue("the Ardougne colors must survive load()", ardougne.hasRecolors());
		assertArrayEquals(new short[]{25238, 8741}, ardougne.getOriginalColors());
		assertArrayEquals(new short[]{811, -21597}, ardougne.getReplacementColors());

		// Same 2005 human rig and the same clips - definition 32 names the same stance and walk
		assertEquals(808, ardougne.getIdleAnimationId());
		assertEquals(819, ardougne.getWalkAnimationId());
		assertEquals(422, ardougne.getAttackAnimationId());
		assertEquals(424, ardougne.getDefendAnimationId());
		assertEquals(836, ardougne.getDeathAnimationId());

		// The variant and both females. Female guards are recent content with no 2005 counterpart,
		// so they take the male kit, as Varrock's and Falador's do.
		for (int id : new int[]{NpcID.ARDOUGNE_GUARD_VARIANT01, NpcID.ARDOUGNE_GUARD_F,
			NpcID.ARDOUGNE_GUARD_F_VARIANT01})
		{
			RetroNpcData variant = RetroNpcMapping.get(id, "Guard");
			assertNotNull("Ardougne guard " + id + " must map to data", variant);
			assertArrayEquals("Ardougne guard " + id + " must wear the Ardougne kit",
				new int[]{225, 301, 162, 179, 274, 185, 502}, variant.getRetroModelIds());
		}

		// The Carnillean mansion guards are the town's guards posted indoors: the same kit with the
		// weapon slot dropped, matching 2005 definition 887 exactly.
		for (int id : new int[]{NpcID.SOTN_GUARD_CARNILLEAN_UPSTAIRS, NpcID.GUARD_CARNILLEAN_VIS,
			NpcID.GUARD_CARNILLEAN_CUTSCENE})
		{
			RetroNpcData carnillean = RetroNpcMapping.get(id, "Guard");
			assertNotNull("Carnillean guard " + id + " must map to data", carnillean);
			assertArrayEquals(new int[]{225, 301, 162, 179, 274, 185}, carnillean.getRetroModelIds());
			assertTrue(carnillean.hasRecolors());
		}

		// The regression this whole change exists to prevent, in both directions: Varrock and
		// Falador keep definition 9's kit and its colors, and Ardougne never acquires them.
		RetroNpcData townGuard = RetroNpcMapping.get(NpcID.GUARD1, "Guard");
		assertNotNull(townGuard);
		assertArrayEquals(new int[]{233, 246, 294, 151, 176, 254, 185, 519, 541},
			townGuard.getRetroModelIds());
		assertArrayEquals("the town guard keeps its own 2005 colors",
			new short[]{25238, 8741, 61}, townGuard.getOriginalColors());
		assertArrayEquals(new short[]{10508, 6930, 5652}, townGuard.getReplacementColors());
		assertArrayEquals(new int[]{233, 246, 294, 151, 176, 254, 185, 519, 541},
			Objects.requireNonNull(RetroNpcMapping.get(NpcID.FAI_VARROCK_GUARD02, "Guard")).getRetroModelIds());

		// Deadman guards wear this kit too and are registered for no town at all - level 1337 with
		// no stance animation. Unreachable rather than excluded, the category resolving by id.
		assertNull(RetroNpcMapping.get(NpcID.DEADMAN_GUARD_ARDOUGNE_VIS, "Guard"));
		assertNull(RetroNpcMapping.get(NpcID.DEADMAN_GUARD_ARDOUGNE_RANGE_VIS, "Guard"));
	}

	@Test
	public void testImpsCategory()
	{
		RetroNpcData imp = RetroNpcMapping.get(NpcID.IMP, "Imp");
		assertNotNull("Imp mapping must exist", imp);
		assertEquals(RetroNpcCategory.IMPS, imp.getCategory());
		assertArrayEquals(new int[]{2887}, imp.getRetroModelIds());
		assertEquals(171, imp.getIdleAnimationId());
		assertEquals(168, imp.getWalkAnimationId());
		assertEquals(169, imp.getAttackAnimationId());
		assertEquals(170, imp.getDefendAnimationId());
		assertEquals(172, imp.getDeathAnimationId());

		int[] impIds = {NpcID.IMP, NpcID.GODWARS_ANCIENT_IMP, NpcID.CASTLEWARS_IMP};
		for (int id : impIds)
		{
			RetroNpcData impById = RetroNpcMapping.get(id, "Imp");
			assertNotNull("Imp ID " + id + " must be mapped", impById);
			assertEquals(RetroNpcCategory.IMPS, impById.getCategory());
		}

		// The gameval re-curation trimmed the imp sets to the actual imp
		// sequences - human/skeleton/chicken anims no longer belong to them
		assertTrue(imp.isAttackAnimation(169));
		assertTrue(imp.isDefendAnimation(170));
		assertTrue(imp.isDeathAnimation(172));

		assertFalse(imp.isAttackAnimation(422));
		assertFalse(imp.isAttackAnimation(5485));
		assertFalse(imp.isDefendAnimation(424));
		assertFalse(imp.isDefendAnimation(5388));
		assertFalse(imp.isDeathAnimation(836));
		assertFalse(imp.isDeathAnimation(5389));
		assertFalse(imp.isAttackAnimation(99999));
	}

	/**
	 * All four baby dragon colors share retro mesh 2998, whose palette is a greyscale ramp, so the
	 * recolor pair is the only thing separating them. A variant that lost its pair would render as
	 * a gray lump rather than fail, which is why the colors are asserted individually.
	 */
	@Test
	public void testBabyDragonsCategory()
	{
		int[][] variants = {
			{NpcID.BABYBLUEDRAGON, -25049},
			{NpcID.BABYREDDRAGON, 687},
			{NpcID.BABYGREENDRAGON1, 22051},
			{NpcID.CHICKENQUEST_BABY_BLACK_DRAGON, 16},
		};

		for (int[] variant : variants)
		{
			RetroNpcData baby = RetroNpcMapping.get(variant[0], "Baby dragon");
			assertNotNull("baby dragon " + variant[0] + " must be mapped", baby);
			assertEquals(RetroNpcCategory.BABY_DRAGONS, baby.getCategory());
			assertArrayEquals(new int[]{2998}, baby.getRetroModelIds());

			assertEquals(AnimationID.BDRAG_READY, baby.getIdleAnimationId());
			assertEquals(AnimationID.BDRAG_WALK, baby.getWalkAnimationId());

			// The cache cannot say what a modern baby dragon plays in a fight, so these stay unset
			// rather than being guessed at - see the branch in createMappingData
			assertEquals(-1, baby.getAttackAnimationId());
			assertEquals(-1, baby.getDefendAnimationId());
			assertEquals(-1, baby.getDeathAnimationId());

			assertTrue("baby dragon " + variant[0] + " must carry a recolor", baby.hasRecolors());
			assertArrayEquals("every 2005 dragon recolors the same body index",
				new short[]{61}, baby.getOriginalColors());
			assertArrayEquals(new short[]{(short) variant[1]}, baby.getReplacementColors());
		}

		// Resolving by name matters as much as by id: a color added or renamed upstream falls back
		// to the name, and the four must not collapse onto one shared instance
		assertEquals((short) -25049,
			Objects.requireNonNull(RetroNpcMapping.get(-1, "Baby blue dragon")).getReplacementColors()[0]);
		assertEquals((short) 687,
			Objects.requireNonNull(RetroNpcMapping.get(-1, "Baby red dragon")).getReplacementColors()[0]);
		assertEquals((short) 22051,
			Objects.requireNonNull(RetroNpcMapping.get(-1, "Baby green dragon")).getReplacementColors()[0]);
		assertEquals((short) 16,
			Objects.requireNonNull(RetroNpcMapping.get(-1, "Baby black dragon")).getReplacementColors()[0]);
	}

	/**
	 * The 2005 giant skeleton is def 93 - "Skeleton", level 45, the armed kit at scale 170. Live
	 * GIANTSKELETON shares that name, so without its id it resolved to the normal-size unarmed row.
	 */
	@Test
	public void testGiantSkeletons()
	{
		int[] giantIds = {
			NpcID.GIANTSKELETON, NpcID.GIANTSKELETON2,
			NpcID.SWORD_SKELETON_3, NpcID.SWORD_SKELETON_3B, NpcID.LOTR_GIANT_SKELETON
		};
		for (int id : giantIds)
		{
			for (String name : new String[]{"Skeleton", "Giant skeleton"})
			{
				RetroNpcData giant = RetroNpcMapping.get(id, name);
				assertNotNull("Giant skeleton ID " + id + " as '" + name + "' must be mapped", giant);
				assertEquals(RetroNpcCategory.SKELETONS, giant.getCategory());
				assertArrayEquals(new int[]{2944, 2946}, giant.getRetroModelIds());
				assertEquals(170, giant.getScaleXZ());
				assertEquals(170, giant.getScaleY());
				assertEquals(262, giant.getIdleAnimationId());
				assertEquals(259, giant.getWalkAnimationId());
				assertEquals(260, giant.getAttackAnimationId());
				assertEquals(261, giant.getDefendAnimationId());
				assertEquals(263, giant.getDeathAnimationId());
			}
		}

		// An unregistered "Giant skeleton" still reaches the giant by name
		RetroNpcData byName = RetroNpcMapping.get(99996, "Giant skeleton");
		assertNotNull(byName);
		assertEquals(170, byName.getScaleXZ());

		// The giant's own combat sequences are intercepted
		assertTrue(byName.isAttackAnimation(AnimationID.SKELETON_UPDATE_GIANT_ATTACK));
		assertTrue(byName.isDefendAnimation(AnimationID.SKELETON_UPDATE_GIANT_DEFEND));
		assertTrue(byName.isDeathAnimation(AnimationID.SKELETON_UPDATE_GIANT_DEATH));

		// Regular skeletons keep their size
		assertEquals(128, RetroNpcMapping.get(NpcID.SKELETON_UNARMED, "Skeleton").getScaleXZ());
		assertEquals(128, RetroNpcMapping.get(NpcID.SKELETON_ARMED, "Skeleton").getScaleXZ());
	}

	@Test
	public void testSkeletonsCategory()
	{
		// Unarmed skeleton
		RetroNpcData unarmed = RetroNpcMapping.get(NpcID.SKELETON_UNARMED, "Skeleton");
		assertNotNull("Unarmed skeleton must exist", unarmed);
		assertEquals(RetroNpcCategory.SKELETONS, unarmed.getCategory());
		assertArrayEquals(new int[]{2944}, unarmed.getRetroModelIds());
		assertEquals(262, unarmed.getIdleAnimationId());
		assertEquals(259, unarmed.getWalkAnimationId());
		assertEquals(260, unarmed.getAttackAnimationId());
		assertEquals(261, unarmed.getDefendAnimationId());
		assertEquals(263, unarmed.getDeathAnimationId());

		RetroNpcData armed = RetroNpcMapping.get(NpcID.SKELETON_ARMED, "Skeleton");
		assertNotNull("Armed skeleton must exist", armed);
		assertEquals(RetroNpcCategory.SKELETONS, armed.getCategory());
		assertArrayEquals(new int[]{2944, 2946}, armed.getRetroModelIds());

		int[] unarmedIds = {
				NpcID.SKELETON_UNARMED, NpcID.SKELETON_UNARMED2, NpcID.SKELETON_UNARMED3,
				NpcID.SKELETON_UNARMED4, NpcID.SKELETON_UNAGRESSIVE
		};
		for (int id : unarmedIds)
		{
			RetroNpcData skel = RetroNpcMapping.get(id, "Skeleton");
			assertNotNull("Skeleton ID " + id + " must be mapped", skel);
			assertEquals(RetroNpcCategory.SKELETONS, skel.getCategory());
			assertEquals(1, skel.getRetroModelIds().length);
		}

		int[] armedIds = {
				NpcID.SKELETON_ARMED, NpcID.SKELETON_ARMED2, NpcID.SKELETON_ARMED3,
				NpcID.SKELETON_ARMED4, NpcID.SKELETON_ARMED5,
				NpcID.SKELETON_UNAGRESSIVE2, NpcID.SKELETON_UNAGRESSIVE3
		};
		for (int id : armedIds)
		{
			RetroNpcData skel = RetroNpcMapping.get(id, "Skeleton");
			assertNotNull("Armed skeleton ID " + id + " must be mapped", skel);
			assertEquals(RetroNpcCategory.SKELETONS, skel.getCategory());
			assertEquals(2, skel.getRetroModelIds().length);
		}

		// Verify modern attack animations (unarmed, weapon slash, stab, crush, modern variants)
		int[] skeletonAttacks = {260, 422, 423, 412, 390, 400, 401, 414, 426, 428, 440, 5485, 5486, 5487, 5488, 5507, 5512};
		for (int anim : skeletonAttacks)
		{
			assertTrue("Skeleton should match attack anim " + anim, unarmed.isAttackAnimation(anim));
			assertTrue("Armed skeleton should match attack anim " + anim, armed.isAttackAnimation(anim));
		}

		// Verify modern defend / flinch animations (block, flinch, hit, shield)
		int[] skeletonDefends = {261, 424, 425, 1156, 5489, 5490, 5508};
		for (int anim : skeletonDefends)
		{
			assertTrue("Skeleton should match defend anim " + anim, unarmed.isDefendAnimation(anim));
			assertTrue("Armed skeleton should match defend anim " + anim, armed.isDefendAnimation(anim));
		}

		// Verify modern death animations (collapse, generic humanoid death, skeleton-update deaths)
		int[] skeletonDeaths = {263, 836, 5491, 5492, 5509, 7042};
		for (int anim : skeletonDeaths)
		{
			assertTrue("Skeleton should match death anim " + anim, unarmed.isDeathAnimation(anim));
			assertTrue("Armed skeleton should match death anim " + anim, armed.isDeathAnimation(anim));
		}

		// Non-combat sequences (chathead 451, crawl 7041, run 7043, turn 7044, ready 5493)
		// must not be intercepted
		assertFalse(unarmed.isAttackAnimation(451));
		assertFalse(unarmed.isAttackAnimation(7041));
		assertFalse(unarmed.isDefendAnimation(7043));
		assertFalse(unarmed.isDeathAnimation(7044));
		assertFalse(unarmed.isDeathAnimation(5493));
		// Goblin/zombie anims (310, 300, 312, 302, 313) and the spider death 8005
		// were dropped from the skeleton sets in the gameval re-curation
		assertFalse(unarmed.isAttackAnimation(310));
		assertFalse(unarmed.isDefendAnimation(300));
		assertFalse(unarmed.isDefendAnimation(312));
		assertFalse(unarmed.isDeathAnimation(302));
		assertFalse(unarmed.isDeathAnimation(313));
		assertFalse(unarmed.isDeathAnimation(8005));

		// Verify name fallback for unmapped Skeleton ID
		RetroNpcData unmappedSkel = RetroNpcMapping.get(4491, "Skeleton");
		assertNotNull(unmappedSkel);
		assertEquals(RetroNpcCategory.SKELETONS, unmappedSkel.getCategory());
		assertEquals(260, unmappedSkel.getAttackAnimationId());
		assertEquals(261, unmappedSkel.getDefendAnimationId());
		assertEquals(263, unmappedSkel.getDeathAnimationId());
		assertTrue(unmappedSkel.isAttackAnimation(422));
		assertTrue(unmappedSkel.isDefendAnimation(424));
		assertTrue(unmappedSkel.isDeathAnimation(836));
	}

	@Test
	public void testZombiesCategory()
	{
		// Default / unarmed zombie (e.g. Level 13 Zombie IDs 38, 39, 40)
		RetroNpcData zombie = RetroNpcMapping.get(0, "Zombie");
		assertNotNull("Zombie mapping must exist", zombie);
		assertEquals(RetroNpcCategory.ZOMBIES, zombie.getCategory());
		assertArrayEquals(new int[]{2931}, zombie.getRetroModelIds());
		assertEquals(301, zombie.getIdleAnimationId());
		assertEquals(298, zombie.getWalkAnimationId());
		assertEquals(299, zombie.getAttackAnimationId());
		assertEquals(300, zombie.getDefendAnimationId());
		assertEquals(302, zombie.getDeathAnimationId());

		// Armed zombie with axe (e.g. Level 24 Zombie IDs 55, 56)
		RetroNpcData armedZombie = RetroNpcMapping.get(NpcID.ZOMBIE_ARMED_SEWER1, "Zombie");
		assertNotNull("Armed zombie mapping must exist", armedZombie);
		assertEquals(RetroNpcCategory.ZOMBIES, armedZombie.getCategory());
		assertArrayEquals(new int[]{2931, 2932}, armedZombie.getRetroModelIds());
		assertEquals(301, armedZombie.getIdleAnimationId());
		assertEquals(298, armedZombie.getWalkAnimationId());
		assertEquals(299, armedZombie.getAttackAnimationId());
		assertEquals(300, armedZombie.getDefendAnimationId());
		assertEquals(302, armedZombie.getDeathAnimationId());

		// Verify unarmed zombie explicit IDs (including Level 13 sewer zombies)
		int[] unarmedIds = {
			NpcID.ZOMBIE_UNARMED, NpcID.ZOMBIE_UNARMED2, NpcID.ZOMBIE_UNARMED3, NpcID.ZOMBIE_UNARMED4,
			NpcID.ZOMBIE_UNARMED5, NpcID.ZOMBIE_UNARMED6, NpcID.ZOMBIE_UNARMED_CITY1, NpcID.ZOMBIE_UNARMED_CITY3,
			NpcID.ZOMBIE_UNARMED_CITY6, NpcID.ZOMBIE_UNARMED_SEWER1, NpcID.ZOMBIE_UNARMED_SEWER2,
			NpcID.ZOMBIE_UNARMED_SEWER3, NpcID.ZOMBIE_UNARMED_SEWER4,
			NpcID.ZOMBIE2, NpcID.ZOMBIE2_B, NpcID.ZOMBIE2_C};
		for (int id : unarmedIds)
		{
			RetroNpcData data = RetroNpcMapping.get(id, "Zombie");
			assertNotNull("Unarmed zombie ID " + id + " must be mapped", data);
			assertEquals(RetroNpcCategory.ZOMBIES, data.getCategory());
			assertEquals(1, data.getRetroModelIds().length);
			assertEquals(2931, data.getRetroModelIds()[0]);
			assertEquals(300, data.getDefendAnimationId());
		}

		// Verify armed zombie explicit IDs (including Level 24 sewer zombies)
		int[] armedIds = {
			NpcID.ZOMBIE_ARMED, NpcID.ZOMBIE_ARMED2, NpcID.ZOMBIE_ARMED3, NpcID.ZOMBIE_ARMED_CITY1,
			NpcID.ZOMBIE_ARMED_CITY3, NpcID.ZOMBIE_ARMED_SEWER1, NpcID.ZOMBIE_ARMED_SEWER2,
			NpcID.ZOMBIE_ARMED_SEWER3, NpcID.ZOMBIE_ARMED_SEWER4};
		for (int id : armedIds)
		{
			RetroNpcData data = RetroNpcMapping.get(id, "Zombie");
			assertNotNull("Armed zombie ID " + id + " must be mapped", data);
			assertEquals(RetroNpcCategory.ZOMBIES, data.getCategory());
			assertEquals(2, data.getRetroModelIds().length);
			assertArrayEquals(new int[]{2931, 2932}, data.getRetroModelIds());
			assertEquals(300, data.getDefendAnimationId());
		}

		// Test various modern zombie attack animations (unarmed punches, axe chops, weapon slashes)
		int[] attackAnims = {5568, 5571, 5578, 5581, 5512, 422, 423, 412, 299};
		for (int anim : attackAnims)
		{
			assertTrue("Zombie should match attack anim " + anim, zombie.isAttackAnimation(anim));
			assertTrue("Armed zombie should match attack anim " + anim, armedZombie.isAttackAnimation(anim));
			assertFalse("Attack anim " + anim + " must not be defend", zombie.isDefendAnimation(anim));
			assertFalse("Attack anim " + anim + " must not be death", zombie.isDeathAnimation(anim));
		}

		// Test various modern zombie defend animations (flinches, blocks)
		int[] defendAnims = {5567, 5574, 5579, 424, 425, 1156, 300};
		for (int anim : defendAnims)
		{
			assertTrue("Zombie should match defend anim " + anim, zombie.isDefendAnimation(anim));
			assertTrue("Armed zombie should match defend anim " + anim, armedZombie.isDefendAnimation(anim));
			assertFalse("Defend anim " + anim + " must not be death", zombie.isDeathAnimation(anim));
		}

		// Verify idle (301) and mammoth walk (303) are not defend animations
		assertFalse(zombie.isDefendAnimation(301));
		assertFalse(zombie.isDefendAnimation(303));
		assertFalse(armedZombie.isDefendAnimation(301));
		assertFalse(armedZombie.isDefendAnimation(303));

		// Test various modern zombie death animations
		int[] deathAnims = {5569, 5575, 5580, 5587, 836, 302};
		for (int anim : deathAnims)
		{
			assertTrue("Zombie should match death anim " + anim, zombie.isDeathAnimation(anim));
			assertTrue("Armed zombie should match death anim " + anim, armedZombie.isDeathAnimation(anim));
			assertFalse("Death anim " + anim + " must not be defend", zombie.isDefendAnimation(anim));
		}

		// Ready/walk sequences (5572, 5594, 5595) are not deaths and must not be
		// intercepted; the Tarn's Lair anims (log swing 5588, pickaxe 5590-5592)
		// no longer belong to the zombie sets
		assertFalse(zombie.isDeathAnimation(5572));
		assertFalse(zombie.isDeathAnimation(5594));
		assertFalse(zombie.isDeathAnimation(5595));
		assertFalse(zombie.isAttackAnimation(5588));
		assertFalse(zombie.isDefendAnimation(5590));
		assertFalse(zombie.isAttackAnimation(5591));
		assertFalse(zombie.isDeathAnimation(5592));

		// Verify name fallback for unmapped Zombie ID
		RetroNpcData unmappedZombie = RetroNpcMapping.get(99998, "Zombie");
		assertNotNull(unmappedZombie);
		assertEquals(RetroNpcCategory.ZOMBIES, unmappedZombie.getCategory());
		assertEquals(299, unmappedZombie.getAttackAnimationId());
		assertEquals(300, unmappedZombie.getDefendAnimationId());
		assertEquals(302, unmappedZombie.getDeathAnimationId());
		assertTrue(unmappedZombie.isAttackAnimation(5568));
		assertTrue(unmappedZombie.isDefendAnimation(300));
		assertTrue(unmappedZombie.isDeathAnimation(5575));
		assertTrue(unmappedZombie.isDeathAnimation(5569));
		assertTrue(unmappedZombie.isDeathAnimation(5587));
	}

	@Test
	public void testGhostsCategory()
	{
		// The 2005 ghost sequences survive in the modern cache at their original IDs,
		// under gameval GHOST_* names (READY=125, WALK=119, ATTACK=123, BLOCK=124, DEATH=126)
		RetroNpcData ghost = RetroNpcMapping.get(0, "Ghost");
		assertNotNull("Ghost mapping must exist", ghost);
		assertEquals(RetroNpcCategory.GHOSTS, ghost.getCategory());
		assertArrayEquals(new int[]{2961, 2964, 2965}, ghost.getRetroModelIds());
		assertEquals(AnimationID.GHOST_READY, ghost.getIdleAnimationId());
		assertEquals(AnimationID.GHOST_WALK, ghost.getWalkAnimationId());
		assertEquals(AnimationID.GHOST_ATTACK, ghost.getAttackAnimationId());
		assertEquals(AnimationID.GHOST_BLOCK, ghost.getDefendAnimationId());
		assertEquals(AnimationID.GHOST_DEATH, ghost.getDeathAnimationId());

		// Modern ghost combat anims are intercepted and swapped to the retro sequences
		assertTrue(ghost.isAttackAnimation(AnimationID.GHOST_UPDATE_NORMAL_ATTACK));
		assertTrue(ghost.isAttackAnimation(AnimationID.BOSSGHOST_ATTACK));
		assertTrue(ghost.isDefendAnimation(AnimationID.GHOST_UPDATE_NORMAL_DEFEND));
		assertTrue(ghost.isDeathAnimation(AnimationID.GHOST_UPDATE_NORMAL_DEATH));
		assertTrue(ghost.isDeathAnimation(AnimationID.BOSSGHOST_DEATH));
		// The tendril ghosts (model 21154: the wilderness Ghost 85 among them) have their own family
		assertTrue(ghost.isAttackAnimation(AnimationID.GHOST_UPDATE_TENDRILL_ATTACK));
		assertTrue(ghost.isDefendAnimation(AnimationID.GHOST_UPDATE_TENDRILL_DEFEND));
		assertTrue(ghost.isDeathAnimation(AnimationID.GHOST_UPDATE_TENDRILL_DEATH));

		// The retro sequences themselves are targets, not modern anims to intercept
		assertFalse(ghost.isAttackAnimation(AnimationID.GHOST_ATTACK));
		assertFalse(ghost.isDefendAnimation(AnimationID.GHOST_BLOCK));
		assertFalse(ghost.isDeathAnimation(AnimationID.GHOST_DEATH));

		// The Restless ghost is non-combat: model + idle/walk (GHOSTHUMAN poses) only,
		// combat anims stay -1 so combat interception short-circuits
		RetroNpcData restless = RetroNpcMapping.get(0, "Restless ghost");
		assertNotNull("Restless ghost mapping must exist", restless);
		assertEquals(RetroNpcCategory.GHOSTS, restless.getCategory());
		assertEquals(AnimationID.GHOSTHUMAN_READY, restless.getIdleAnimationId());
		assertEquals(AnimationID.GHOSTHUMAN_WALK_FORWARD, restless.getWalkAnimationId());
		assertEquals(-1, restless.getAttackAnimationId());
		assertEquals(-1, restless.getDefendAnimationId());
		assertEquals(-1, restless.getDeathAnimationId());
		assertFalse(restless.isAttackAnimation(AnimationID.GHOST_UPDATE_NORMAL_ATTACK));
	}

	/**
	 * Black and greater demons are the same mesh (2942) and differ only by the 2005 opcode 40
	 * pairs, so a black demon without them renders in greater demon colors. The pairs reach it
	 * through a static archetype, which normally shadows the generated JSON row entirely.
	 */
	@Test
	public void testBlackDemonInheritsItsRecolorsFromTheCache()
	{
		RetroNpcData blackDemon = RetroNpcMapping.get(0, "Black demon");

		assertNotNull(blackDemon);
		assertTrue("the black demon archetype must pick up the JSON row's recolor pairs",
			blackDemon.hasRecolors());
		assertEquals("pairs must stay parallel",
			blackDemon.getOriginalColors().length, blackDemon.getReplacementColors().length);
	}

	/**
	 * The bundle carries mesh 2944 so the skinner can be checked against the client's own animation
	 * of it, and only its idle and walk clips - drawing a skeleton from the bundle would cost it
	 * every combat animation it has. Which path a category takes is therefore a decision the
	 * mapping makes, not one read off the bundle's contents.
	 */
	@Test
	public void testTheSkeletonIsNotDrawnFromTheBundle()
	{
		assertFalse("the skeleton is bundled to be measured, not to be drawn",
			RetroNpcMapping.usesInjectedGeometry(RetroNpcCategory.SKELETONS));
		assertTrue("hill giants have a cache-backed render, but a better head in the bundle",
			RetroNpcMapping.usesInjectedGeometry(RetroNpcCategory.HILL_GIANTS));
		assertFalse("and only the bundle can supply that head",
			RetroNpcMapping.requiresInjectedGeometry(RetroNpcCategory.HILL_GIANTS));
	}

	/**
	 * An equipment variant replaces the cache-backed parts only. Guards keep one list for both
	 * paths, so for them the new weapon reaches both - but a mapping that declares a distinct
	 * injected list has that list for a reason, and collapsing the two would inject a hill giant
	 * wearing the Jogre head that stands in for its missing one on the cache path alone.
	 */
	@Test
	public void testAnEquipmentVariantKeepsItsInjectedParts()
	{
		RetroNpcData variant = RetroNpcMapping.HILL_GIANT_DEFAULT.withModelIds(new int[]{2870, 2866, 4990});

		assertArrayEquals(new int[]{2870, 2866, 4990}, variant.getRetroModelIds());
		assertArrayEquals("the injected parts are not the cache-backed ones",
			new int[]{2870, 2862}, variant.getInjectedModelIds());
	}

	/**
	 * The resize is grafted the same way and for the same reason: 2005 asked for a greater demon at
	 * 110/128ths, that number lives only in the generated row, and the archetype that shadows the
	 * row is built before any of it is read. Without the graft the injected path scales by 128/128,
	 * which is no resize at all.
	 */
	@Test
	public void testGreaterDemonInheritsItsResizeFromTheCache()
	{
		RetroNpcData greaterDemon = RetroNpcMapping.get(NpcID.GREATER_DEMON, "Greater demon");

		assertNotNull(greaterDemon);
		assertEquals("the greater demon archetype must pick up the JSON row's resize",
			110, greaterDemon.getScaleXZ());
		assertEquals(110, greaterDemon.getScaleY());
	}

	/**
	 * A hand-corrected size is the archetype's own opinion and must survive the graft. The chicken
	 * is the case: 2005 asked for no resize, the modern composition shrinks its model, and 204 is
	 * the value that was measured against neither.
	 */
	@Test
	public void testAHandCorrectedResizeIsNotOverwritten()
	{
		RetroNpcData chicken = RetroNpcMapping.get(0, "Chicken");

		assertNotNull(chicken);
		assertEquals(204, chicken.getScaleXZ());
		assertEquals(204, chicken.getScaleY());
	}

	/**
	 * With "Increase Chicken Size" off, each bird takes the size the 2005 definition asked for -
	 * 128 for the hen and the undead chicken, 172 for def 1018's rooster - and nothing but the size
	 * changes. 274 does not divide back to 172 evenly, so this also pins the rounding.
	 */
	@Test
	public void testChickensAt2005SizeUseTheirDefinitionScale()
	{
		RetroNpcData hen = RetroNpcMapping.at2005Size(RetroNpcMapping.get(0, "Chicken"));
		assertEquals(128, hen.getScaleXZ());
		assertEquals(128, hen.getScaleY());

		RetroNpcData undead = RetroNpcMapping.at2005Size(
			RetroNpcMapping.get(NpcID.AHOY_UNDEAD_CHICKEN, "Undead chicken"));
		assertEquals(128, undead.getScaleXZ());
		assertEquals(128, undead.getScaleY());

		RetroNpcData enlarged = RetroNpcMapping.get(NpcID.FARM_ROOSTER, "Rooster");
		RetroNpcData rooster = RetroNpcMapping.at2005Size(enlarged);
		assertEquals(172, rooster.getScaleXZ());
		assertEquals(172, rooster.getScaleY());
		assertEquals("only the size may change",
			enlarged.withScale(172, 172), rooster);

		RetroNpcData oomlie = RetroNpcMapping.at2005Size(RetroNpcMapping.OOMLIE_BIRD);
		assertEquals(180, oomlie.getScaleXZ());
		assertEquals(180, oomlie.getScaleY());

		RetroNpcData greaterDemon = RetroNpcMapping.get(NpcID.GREATER_DEMON, "Greater demon");
		assertSame("anything but a chicken is left alone",
			greaterDemon, RetroNpcMapping.at2005Size(greaterDemon));
	}

	/**
	 * The same graft must reach every NPC id registered against the archetype, not just the name
	 * lookup - both maps hold the same instance, so replacing one and not the other would leave
	 * most black demons uncolored.
	 */
	@Test
	public void testBlackDemonRecolorsReachTheIdMappingsToo()
	{
		RetroNpcData byId = RetroNpcMapping.get(NpcID.BLACK_DEMON, "Black demon");

		assertNotNull(byId);
		assertTrue("id-resolved black demons must carry the recolors as well", byId.hasRecolors());
	}

	@Test
	public void testNoCategoryForwardsRecolorsByDefault()
	{
		assertFalse(Objects.requireNonNull(RetroNpcMapping.get(0, "Goblin")).hasRecolors());
		assertFalse(Objects.requireNonNull(RetroNpcMapping.get(0, "Restless ghost")).hasRecolors());
	}

	/**
	 * The 2005 Skeleton Mage is human kit tinted bone, not the skeleton mesh. Half its parts are
	 * gone from the live cache, so it has to be its own injected category rather than a SKELETONS
	 * row - and it needs the recolors, which are the only thing that make the kit a skeleton.
	 */
	@Test
	public void testSkeletonMageIsTheInjected2005Kit()
	{
		int[] mageIds = {
			NpcID.SKELETONMAGE, NpcID.UNATTACKABLE_SKELETON_MAGE,
			NpcID.SWAN_SKELETON_BATTLE, NpcID.SWAN_SKELETON_UNATTACKABLE, NpcID.SWAN_SKELETON_TRAINING,
			NpcID.LOTR_MAGE_SKELETON, NpcID.DS2_SKELETON_MAGIC
		};

		List<RetroNpcData> lookups = new ArrayList<>();
		lookups.add(RetroNpcMapping.get(0, "Skeleton Mage"));
		for (int id : mageIds)
		{
			lookups.add(RetroNpcMapping.get(id, "Skeleton Mage"));
			lookups.add(RetroNpcMapping.get(id, null));
		}

		for (RetroNpcData mage : lookups)
		{
			assertNotNull(mage);
			assertEquals(RetroNpcCategory.SKELETON_MAGES, mage.getCategory());
			assertArrayEquals(new int[]{209, 251, 292, 170, 256, 325}, mage.getRetroModelIds());
			assertEquals(AnimationID.HUMAN_READY, mage.getIdleAnimationId());
			assertEquals(AnimationID.HUMAN_WALK_F, mage.getWalkAnimationId());
			assertEquals(AnimationID.HUMAN_UNARMEDPUNCH, mage.getAttackAnimationId());

			// Two attack styles, each with its own 2005 sequence: melee swings punch, spells cast
			for (int melee : new int[]{AnimationID.SKELETON_UPDATE_ATTACK_WEAPON,
				AnimationID.SKELETON_UPDATE_ATTACK_SWORD, AnimationID.SKELETON_ATTACK})
			{
				assertEquals(AnimationID.HUMAN_UNARMEDPUNCH, mage.getAttackAnimationFor(melee));
			}
			for (int cast : new int[]{AnimationID.SKELETON_UPDATE_MAGE_CASTING,
				AnimationID.SKELETON_STRIKE_CASTING, AnimationID.SKELETON_UPDATE_MAGE_CASTING_SWANSONG})
			{
				assertTrue(mage.isAttackAnimation(cast));
				assertEquals(AnimationID.HUMAN_CASTSTRIKE, mage.getAttackAnimationFor(cast));
			}

			// Both 2005 attacks are recognised as the swap landing, so neither is re-intercepted
			assertTrue(mage.isRetroAttackAnimation(AnimationID.HUMAN_UNARMEDPUNCH));
			assertTrue(mage.isRetroAttackAnimation(AnimationID.HUMAN_CASTSTRIKE));
			assertEquals(-1, mage.getAttackAnimationFor(AnimationID.HUMAN_READY));
			assertEquals(AnimationID.HUMAN_UNARMEDBLOCK, mage.getDefendAnimationId());
			assertEquals(AnimationID.HUMAN_DEATH, mage.getDeathAnimationId());
			assertArrayEquals(new short[]{25238, 8741, 6798}, mage.getOriginalColors());
			assertArrayEquals(new short[]{10508, 10508, 10508}, mage.getReplacementColors());
		}

		assertTrue(RetroNpcMapping.requiresInjectedGeometry(RetroNpcCategory.SKELETON_MAGES));

		// The overrides must survive the recolor graft, which rebuilds the archetype
		RetroNpcData byId = RetroNpcMapping.get(NpcID.SKELETONMAGE, "Skeleton Mage");
		assertNotNull(byId);
		assertTrue(byId.hasRecolors());
		assertEquals(AnimationID.HUMAN_CASTSTRIKE,
			byId.getAttackAnimationFor(AnimationID.SKELETON_UPDATE_MAGE_CASTING));

		// The plain skeleton must stay on the cache path, with its own clips
		RetroNpcData skeleton = RetroNpcMapping.get(NpcID.SKELETON_UNARMED, "Skeleton");
		assertNotNull(skeleton);
		assertEquals(RetroNpcCategory.SKELETONS, skeleton.getCategory());
		assertFalse(RetroNpcMapping.requiresInjectedGeometry(RetroNpcCategory.SKELETONS));
	}

	/**
	 * The Tarn's Lair mage is named plain "Skeleton", so the name row used to hand it the normal
	 * skeleton kit. Only its id says it is a mage, and a cross-category id loses to the name row
	 * everywhere else - NAME_OVERRIDDEN_IDS is what lets this one win.
	 */
	@Test
	public void testTarnsLairMageResolvesByIdDespiteItsName()
	{
		// The lookup the plugin actually makes for it, and the only one NAME_OVERRIDDEN_IDS affects
		RetroNpcData tarnMage = RetroNpcMapping.get(NpcID.LOTR_MAGE_SKELETON, "Skeleton");
		assertNotNull(tarnMage);
		assertEquals(RetroNpcCategory.SKELETON_MAGES, tarnMage.getCategory());
		assertArrayEquals(new int[]{209, 251, 292, 170, 256, 325}, tarnMage.getRetroModelIds());
		assertEquals(AnimationID.HUMAN_CASTSTRIKE,
			tarnMage.getAttackAnimationFor(AnimationID.SKELETON_UPDATE_MAGE_CASTING));

		// The opcode 40 pairs are the only thing making generic human kit read as bone, and the graft
		// repoints ID_MAPPINGS after registerMapping runs - so they have to survive on this path too
		assertTrue(tarnMage.hasRecolors());

		// Its melee neighbours in the same dungeon must not follow it
		for (int melee : new int[]{NpcID.LOTR_SKELETON_LVL_77, NpcID.LOTR_SKELETON_LVL_45,
			NpcID.LOTR_SKELETON_LVL_25, NpcID.LOTR_SKELETON_LVL_13})
		{
			RetroNpcData plain = RetroNpcMapping.get(melee, "Skeleton");
			assertNotNull(plain);
			assertEquals(RetroNpcCategory.SKELETONS, plain.getCategory());
		}

		// And the giant sharing the name still wins its own id row
		RetroNpcData giant = RetroNpcMapping.get(NpcID.LOTR_GIANT_SKELETON, "Skeleton");
		assertNotNull(giant);
		assertEquals(RetroNpcCategory.SKELETONS, giant.getCategory());
		assertEquals(170, giant.getScaleXZ());
	}

	/**
	 * The Dragon Slayer II mage skeleton is the same shape as the Tarn's Lair one: named plain
	 * "Skeleton" while carrying mesh 21193, the mage kit. Its melee and ranged siblings carry
	 * ordinary skeleton kit, so only 8072 leaves the name row.
	 */
	@Test
	public void testDs2MageSkeletonResolvesByIdDespiteItsName()
	{
		RetroNpcData ds2Mage = RetroNpcMapping.get(NpcID.DS2_SKELETON_MAGIC, "Skeleton");
		assertNotNull(ds2Mage);
		assertEquals(RetroNpcCategory.SKELETON_MAGES, ds2Mage.getCategory());
		assertArrayEquals(new int[]{209, 251, 292, 170, 256, 325}, ds2Mage.getRetroModelIds());
		assertTrue(ds2Mage.hasRecolors());
		assertEquals(AnimationID.HUMAN_CASTSTRIKE,
			ds2Mage.getAttackAnimationFor(AnimationID.SKELETON_UPDATE_MAGE_CASTING));

		// The melee and ranged skeletons it fights beside must not follow it
		for (int plainId : new int[]{NpcID.DS2_SKELETON_MELEE, NpcID.DS2_SKELETON_RANGED})
		{
			RetroNpcData plain = RetroNpcMapping.get(plainId, "Skeleton");
			assertNotNull(plain);
			assertEquals(RetroNpcCategory.SKELETONS, plain.getCategory());
		}

		// The Ape Atoll monkey skeleton is named "Skeleton" too, but it is mesh 21190 on the gorilla
		// rig and has no 2005 counterpart at all
		assertNull(RetroNpcMapping.get(NpcID.MM_SKELETON, "Skeleton"));
	}

	/**
	 * The recolors have to reach the <em>id</em> lookup, not just the name one. Both maps hold the
	 * same instance and the graft replaces it, so checking only get(0, name) would pass while every
	 * guard resolved by id rendered in the base kit's colors.
	 */
	@Test
	public void testGuardRecolorsReachTheIdMappingsToo()
	{
		RetroNpcData byId = RetroNpcMapping.get(NpcID.GUARD1, "Guard");
		assertNotNull(byId);
		assertTrue("id-resolved guards must carry the recolors as well", byId.hasRecolors());
		assertArrayEquals(new short[]{25238, 8741, 61}, byId.getOriginalColors());
		assertArrayEquals(new short[]{10508, 6930, 5652}, byId.getReplacementColors());
	}

	@Test
	public void testGuardsDoCarryTheirRecolors()
	{
		// Guards are the exception to the rule above, and deliberately so. Their parts are generic
		// 2005 human kit shared with every other NPC that wears it, so without the opcode 40 pairs
		// a guard renders in a townsperson's colors. The pairs and the parts come from the same
		// definition, which is what makes this safe where forwarding a goblin variant's would not.
		RetroNpcData guard = RetroNpcMapping.get(NpcID.GUARD1, "Guard");
		assertNotNull(guard);
		assertTrue("guards must carry their 2005 recolors", guard.hasRecolors());
		assertEquals("recolor arrays must stay parallel",
			guard.getOriginalColors().length, guard.getReplacementColors().length);
	}

	/**
	 * The generator must still carry the pairs through to the JSON even though no category consumes
	 * them - otherwise the opt-in above would have nothing to opt into.
	 */
	@Test
	public void testGeneratedMappingsCarryRecolorPairs() throws Exception
	{
		List<RetroNpcMappingEntry> entries = loadCommittedEntries();

		RetroNpcMappingEntry blueDragon = entries.stream()
			.filter(e -> "blue dragon".equals(e.getName()))
			.findFirst()
			.orElse(null);

		assertNotNull("blue dragon row missing from npc-mappings.json", blueDragon);
		assertNotNull("blue dragon must carry its opcode 40 pairs", blueDragon.getOriginalColors());
		assertNotNull(blueDragon.getReplacementColors());
		assertEquals("recolor arrays must stay parallel",
			blueDragon.getOriginalColors().length, blueDragon.getReplacementColors().length);
	}

	@Test
	public void testGiantsCategory()
	{
		RetroNpcData hillGiant = RetroNpcMapping.get(0, "Hill giant");
		assertNotNull("Hill giant mapping must exist", hillGiant);
		assertEquals(RetroNpcCategory.HILL_GIANTS, hillGiant.getCategory());
		// The two paths take different heads on purpose: the real 2005 head 2862 no longer resolves
		// in the live cache, so only the bundle can supply it and the cache path wears a Jogre head
		assertArrayEquals(new int[]{2870, 2866}, hillGiant.getRetroModelIds());
		assertArrayEquals(new int[]{2870, 2862}, hillGiant.getInjectedModelIds());
		assertEquals(130, hillGiant.getIdleAnimationId());
		assertEquals(127, hillGiant.getWalkAnimationId());
		assertEquals(128, hillGiant.getAttackAnimationId());
		assertEquals(129, hillGiant.getDefendAnimationId());
		assertEquals(131, hillGiant.getDeathAnimationId());

		int[] hillGiantIds = {
			NpcID.GIANT, NpcID.GIANT2, NpcID.GIANT3, NpcID.GIANT4, NpcID.GIANT5, NpcID.GIANT6,
			NpcID.KOUREND_HILLGIANT};
		for (int id : hillGiantIds)
		{
			RetroNpcData giantById = RetroNpcMapping.get(id, "Hill giant");
			assertNotNull("Hill giant ID " + id + " must exist", giantById);
			assertEquals(RetroNpcCategory.HILL_GIANTS, giantById.getCategory());
		}

		// Test modern giant animations
		assertTrue(hillGiant.isAttackAnimation(4652));
		assertTrue(hillGiant.isAttackAnimation(4658));
		assertTrue(hillGiant.isAttackAnimation(4666));
		assertTrue(hillGiant.isAttackAnimation(4667));
		assertTrue(hillGiant.isDefendAnimation(4651));
		assertTrue(hillGiant.isDefendAnimation(4657));
		assertTrue(hillGiant.isDefendAnimation(4665));
		assertTrue(hillGiant.isDeathAnimation(4653));
		assertTrue(hillGiant.isDeathAnimation(4659));
		assertTrue(hillGiant.isDeathAnimation(4668));
		// Unrelated sequences (hydra idle 7002, snowdrops 7001, godsword 7004) are not giant anims
		assertFalse(hillGiant.isAttackAnimation(7002));
		assertFalse(hillGiant.isDefendAnimation(7001));
		assertFalse(hillGiant.isDeathAnimation(7004));
		// 4667 is the fire giant sword ATTACK and must never register as a death
		assertFalse(hillGiant.isDeathAnimation(4667));
	}

	@Test
	public void testChickensCategory()
	{
		RetroNpcData chicken = RetroNpcMapping.get(0, "Chicken");
		assertNotNull("Chicken mapping must exist", chicken);
		assertEquals(RetroNpcCategory.CHICKENS, chicken.getCategory());
		assertArrayEquals(new int[]{2849}, chicken.getRetroModelIds());
		assertEquals(54, chicken.getIdleAnimationId());
		assertEquals(53, chicken.getWalkAnimationId());
		assertEquals(55, chicken.getAttackAnimationId());
		assertEquals(56, chicken.getDefendAnimationId());
		assertEquals(57, chicken.getDeathAnimationId());

		assertTrue(chicken.isAttackAnimation(55));
		assertTrue(chicken.isAttackAnimation(5387));
		assertTrue(chicken.isDefendAnimation(56));
		assertTrue(chicken.isDefendAnimation(5388));
		assertTrue(chicken.isDeathAnimation(57));
		assertTrue(chicken.isDeathAnimation(5389));
		// 5385 is the chicken walk and 5390 an unrelated sequence - neither is combat
		assertFalse(chicken.isAttackAnimation(5385));
		assertFalse(chicken.isDeathAnimation(5390));
	}

	/**
	 * Both chickens are mesh 2849; the 2005 client told the undead one apart with opcode 40 alone.
	 * Chickens are the only recoloring category that builds from the live cache, so this is also
	 * the check that the pairs survive the graft for a cache-backed category - and that turning
	 * them on for the category did not repaint the ordinary bird, which carries no pairs at all.
	 */
	@Test
	public void testUndeadChickenKeepsIts2005Palette()
	{
		RetroNpcData undead = RetroNpcMapping.get(NpcID.AHOY_UNDEAD_CHICKEN, "Undead chicken");
		assertNotNull("Undead chicken mapping must exist", undead);
		assertEquals(RetroNpcCategory.CHICKENS, undead.getCategory());
		assertArrayEquals(new int[]{2849}, undead.getRetroModelIds());
		assertTrue("the undead chicken is only undead by its palette", undead.hasRecolors());
		assertArrayEquals(new short[]{127, 11200, 8394, 926, 6080}, undead.getOriginalColors());
		assertArrayEquals(new short[]{12480, 10566, 12475, 4771, 8101}, undead.getReplacementColors());

		assertFalse("the living chicken must stay the mesh's own colors",
			Objects.requireNonNull(RetroNpcMapping.get(0, "Chicken")).hasRecolors());
	}

	/**
	 * No evil chicken is swapped, and that is the point of this test. Live mesh 7728 is already the
	 * model it wore in August 2005, so there is nothing retro to restore; February 2005 - the cache
	 * this plugin is built from - has no evil chicken at all, so there is nothing to copy either.
	 * Every variant has to stay unmapped, including the two the name row would otherwise catch.
	 */
	@Test
	public void testEvilChickensAreLeftAlone()
	{
		for (int id : new int[]{
			NpcID.CHICKENQUEST_EVIL_CHICKEN,
			NpcID.NZONE_CHICKENQUEST_EVIL_CHICKEN_NORMAL,
			NpcID.EVIL_CHICKEN})
		{
			assertNull("evil chicken " + id + " must keep its own model",
				RetroNpcMapping.get(id, "Evil Chicken"));
		}

		assertNull(RetroNpcMapping.get(
			NpcID.NZONE_CHICKENQUEST_EVIL_CHICKEN_HARD, "Evil Chicken (hard)"));
		assertNull(RetroNpcMapping.get(NpcID.DEADMAN_BREACH_EVIL_CHICKEN, "Big Evil Chicken"));

		// and no name row may creep back in and catch a variant added later
		assertNull(RetroNpcMapping.get(0, "Evil Chicken"));
	}

	/**
	 * The Ape Atoll Monkey Zombies already wear 2005 meshes 4817/4824 in the 2005 palette, so the
	 * "monkey zombie" row could only strip the palette and hand them the human zombie's anims.
	 */
	@Test
	public void testMonkeyZombiesAreLeftAlone()
	{
		for (int id : new int[]{
			NpcID.MM_ZOMBIE_MONKEY_LARGE,
			NpcID.MM_ZOMBIE_MONKEY_LARGE_GUARD,
			NpcID.MM_ZOMBIE_MONKEY_SMALL})
		{
			assertNull("monkey zombie " + id + " must keep its own model",
				RetroNpcMapping.get(id, "Monkey Zombie"));
		}
	}

	/**
	 * The rooster is the bird the 2005 palette belongs to, and nothing reached it before: the
	 * generator only categorizes names containing "chicken", so no rooster row exists for the name
	 * lookup to find. All three live variants have to resolve through the archetype - including
	 * Ernest's, which wears the same live mesh as the evil chicken but, unlike it, has a February
	 * 2005 definition of its own to go back to.
	 */
	@Test
	public void testRoosterResolvesForEveryLiveVariant()
	{
		for (int id : new int[]{NpcID.ROOSTER, NpcID.FARM_ROOSTER, NpcID.MISC_ROOSTER})
		{
			assertRooster("rooster " + id, RetroNpcMapping.get(id, "Rooster"));
		}
		assertRooster("the name row", RetroNpcMapping.get(0, "Rooster"));
	}

	/**
	 * Ernest's rooster fights on the rooster sequences, not the chicken ones. Uncaught they would
	 * play a modern clip on 2005 geometry, so each has to land in its own slot and in no other -
	 * the mistake {@code testZombieDeathVsFlinchAnimations} exists to catch.
	 */
	@Test
	public void testRoosterInterceptsItsOwnSequences()
	{
		RetroNpcData rooster = RetroNpcMapping.get(NpcID.FARM_ROOSTER, "Rooster");
		assertNotNull(rooster);

		assertTrue("ROOSTERATTACK must become the retro peck", rooster.isAttackAnimation(2299));
		assertTrue("ROOSTERPARRY must become the retro block", rooster.isDefendAnimation(2300));
		assertTrue("ROOSTERDEATH must become the retro death", rooster.isDeathAnimation(2301));

		// No sequence may register as more than one state
		assertFalse(rooster.isDeathAnimation(2299));
		assertFalse(rooster.isDefendAnimation(2299));
		assertFalse(rooster.isAttackAnimation(2301));
		assertFalse(rooster.isDefendAnimation(2301));
		assertFalse(rooster.isAttackAnimation(2300));
		assertFalse(rooster.isDeathAnimation(2300));

		// ROOSTERWALK and ROOSTERREADY are poses, replaced outright rather than intercepted; 5385 is
		// the modern chicken walk; ROOSTERMAGIC belongs to no mapped bird - none of the four is combat
		assertFalse(rooster.isAttackAnimation(2297));
		assertFalse(rooster.isAttackAnimation(2298));
		assertFalse(rooster.isAttackAnimation(5385));
		assertFalse(rooster.isAttackAnimation(2302));
	}

	/**
	 * A 2005 rooster: the chicken mesh on the chicken sequences, wearing def 1018's palette, which
	 * is the whole of what separates it from the hen, at the size that definition asked for.
	 */
	private static void assertRooster(String name, RetroNpcData data)
	{
		assertNotNull(name + " must resolve", data);
		assertEquals(name, RetroNpcCategory.CHICKENS, data.getCategory());
		assertArrayEquals(name, new int[]{2849}, data.getRetroModelIds());
		assertEquals(name, 54, data.getIdleAnimationId());
		assertEquals(name, 53, data.getWalkAnimationId());
		assertEquals(name, 55, data.getAttackAnimationId());
		assertEquals(name, 56, data.getDefendAnimationId());
		assertEquals(name, 57, data.getDeathAnimationId());

		assertTrue(name + " is only a rooster by its palette", data.hasRecolors());
		assertArrayEquals(name, new short[]{127, 11200, 8394, 61}, data.getOriginalColors());
		assertArrayEquals(name, new short[]{3998, 6720, 1942, 1942}, data.getReplacementColors());

		// 204 * 172/128 - the ratio def 1018 asked for against the hen
		assertEquals(name, 274, data.getScaleXZ());
		assertEquals(name, 274, data.getScaleY());
	}

	/**
	 * Cows resolve two different ways and both have to end up with the same six slots. Every cow
	 * but the undead one is an id-registered archetype built by {@code cow(...)}; the undead cow is
	 * the only one that reaches {@code createMappingData}. Asserting one path would pass while the
	 * other silently carried -1 for attack, defend, death and misc.
	 */
	@Test
	public void testCowsCategory()
	{
		RetroNpcData cow = RetroNpcMapping.get(NpcID.COW, "Cow");
		assertNotNull("Cow mapping must exist", cow);
		assertEquals(RetroNpcCategory.COWS, cow.getCategory());
		assertArrayEquals(new int[]{3341, 3342}, cow.getRetroModelIds());
		assertCowAnimations(cow);

		// The undead cow is its own 2005 mesh, and the only cow built from the generated row
		RetroNpcData undead = RetroNpcMapping.get(NpcID.AHOY_UNDEAD_COW, "Undead cow");
		assertNotNull("Undead cow mapping must exist", undead);
		assertEquals(RetroNpcCategory.COWS, undead.getCategory());
		assertArrayEquals(new int[]{5237}, undead.getRetroModelIds());
		assertCowAnimations(undead);
	}

	private static void assertCowAnimations(RetroNpcData cow)
	{
		assertEquals(61, cow.getIdleAnimationId());
		assertEquals(58, cow.getWalkAnimationId());
		assertEquals(59, cow.getAttackAnimationId());
		assertEquals(60, cow.getDefendAnimationId());
		assertEquals(62, cow.getDeathAnimationId());
		assertEquals(61, cow.getMiscAnimationId());

		assertTrue(cow.isAttackAnimation(59));
		assertTrue(cow.isAttackAnimation(5849));
		assertTrue(cow.isDefendAnimation(60));
		assertTrue(cow.isDefendAnimation(5850));
		assertTrue(cow.isDeathAnimation(62));
		assertTrue(cow.isDeathAnimation(5851));

		// The modern-only animations: no 2005 counterpart, and keyed to a framemap the retro mesh
		// is not rigged to, so they are redirected to the retro idle rather than left to bend it
		assertTrue(cow.isMiscAnimation(1735));
		assertTrue(cow.isMiscAnimation(5853));
		assertTrue(cow.isMiscAnimation(5854));
		assertTrue(cow.isMiscAnimation(5855));

		// 2162, 2303 and 2312 are legacy cow animations on framemap 282 - they fit the retro mesh
		// and must keep playing
		assertFalse(cow.isMiscAnimation(2162));
		assertFalse(cow.isMiscAnimation(2303));
		assertFalse(cow.isMiscAnimation(2312));
		assertFalse(cow.isAttackAnimation(5848));
	}

	/**
	 * The three 2005 cows are one mesh in three palettes, so each live variant has to come back
	 * with its own pairs - and every one of them has to start with the drift correction, without
	 * which the 2005 pairs miss the repainted hide and the cow renders white.
	 */
	@Test
	public void testCowVariantsCarryTheirOwnPalettes()
	{
		RetroNpcData white = RetroNpcMapping.get(NpcID.COW, "Cow");
		RetroNpcData brown = RetroNpcMapping.get(NpcID.COW2, "Cow");
		RetroNpcData grey = RetroNpcMapping.get(NpcID.COW3, "Cow");

		assertNotNull(white);
		assertNotNull(brown);
		assertNotNull(grey);
		assertTrue(white.hasRecolors());
		assertTrue(brown.hasRecolors());
		assertTrue(grey.hasRecolors());

		assertNotEquals("the 2005 cow variants differ only by palette", white, brown);
		assertNotEquals("the 2005 cow variants differ only by palette", brown, grey);

		// The 2005 definition's pairs verbatim. No palette-drift correction: the bundle carries the
		// 2005 meshes, so the indices the 2005 client recolored are the ones that are there - unlike
		// the live copies, whose hide was repainted 10363 -> 10365 across 135 faces
		assertArrayEquals(new short[]{26, 10363, 30}, white.getOriginalColors());
		assertArrayEquals(new short[]{10365, 5784, 10365}, white.getReplacementColors());

		// 2005 asked for this one slightly smaller; the hand-set size must survive the graft
		assertEquals(115, brown.getScaleXZ());
		assertEquals(115, brown.getScaleY());
	}

	/**
	 * February 2005 has no calf, so it is the cow mesh scaled down - which means it must still be
	 * the cow mesh, and must still be smaller than the cow.
	 */
	@Test
	public void testCowCalvesAreTheCowMeshScaledDown()
	{
		for (int calfId : new int[]{NpcID.COW2_CALF, NpcID.COW3_CALF, NpcID.CALF})
		{
			RetroNpcData calf = RetroNpcMapping.get(calfId, "Cow calf");
			assertNotNull("calf " + calfId + " must resolve", calf);
			assertEquals(RetroNpcCategory.COWS, calf.getCategory());
			assertArrayEquals(new int[]{3341, 3342}, calf.getRetroModelIds());
			assertEquals(68, calf.getScaleXZ());
			assertEquals(68, calf.getScaleY());
			assertCowAnimations(calf);
		}
	}

	/**
	 * Cows render from the bundle, not the live cache: both 2005 meshes are still at their own ids
	 * but their vertex groups were renumbered onto another rig, so the cache-backed path would
	 * animate the right geometry off the wrong joints. requiresInjectedGeometry is what stops it
	 * falling back to that path when the bundle is missing.
	 */
	@Test
	public void testCowsAreBundleOnly()
	{
		assertTrue("cows must not fall back to live geometry",
			RetroNpcMapping.requiresInjectedGeometry(RetroNpcCategory.COWS));
		assertTrue(RetroNpcMapping.usesInjectedGeometry(RetroNpcCategory.COWS));
	}

	/**
	 * "Cow" is a name the plugin matches on, so anything else wearing it has to be kept out by id.
	 * 10598 is a mount on animations 180/229, not a cow.
	 */
	@Test
	public void testNonCowsNamedCowDoNotSwap()
	{
		assertNull(RetroNpcMapping.get(NpcID.OSB8_COW, "Cow"));
	}

	/**
	 * The Zanaris and Nightmare Zone cows share the ordinary cow's look, and "Cow (hard)" does not
	 * match the name row at all - it reaches the mapping only through its registered id.
	 */
	@Test
	public void testCowVariantsOutsideLumbridgeResolve()
	{
		assertNotNull(RetroNpcMapping.get(NpcID.FAIRY_COW, "Cow"));
		assertNotNull(RetroNpcMapping.get(NpcID.NZONE_COW_NORMAL, "Cow"));
		assertNotNull(RetroNpcMapping.get(NpcID.NZONE_COW_HARD, "Cow (hard)"));
		assertNotNull(RetroNpcMapping.get(NpcID.ANMA_COW_CUTSCENE, "Undead cow"));
	}

	/**
	 * The 2005 goblin family is six definitions under one name, so every variety has to come back
	 * with its own part list and palette while still agreeing with {@code createMappingData} on all
	 * five animation slots - the archetypes supersede the generated row for "goblin", and a slot
	 * the factory forgot would read as -1 rather than fail loudly.
	 */
	@Test
	public void testGoblinVarietiesResolveByIdAndShareTheAnimations()
	{
		RetroNpcData green = RetroNpcMapping.get(NpcID.GOBLIN_GREENARMOUR, "Goblin");
		RetroNpcData red = RetroNpcMapping.get(NpcID.GOBLIN_REDARMOUR, "Goblin");
		RetroNpcData armed = RetroNpcMapping.get(NpcID.GOBLIN_ARMED, "Goblin");
		RetroNpcData strong = RetroNpcMapping.get(NpcID.GOBLIN_HELMET, "Goblin");
		RetroNpcData plain = RetroNpcMapping.get(NpcID.GOBLIN, "Goblin");

		for (RetroNpcData variety : new RetroNpcData[]{green, red, armed, strong, plain})
		{
			assertNotNull("every goblin variety must resolve", variety);
			// One category for the whole family, or get() would stop preferring the id over the
			// name row and every variety would collapse back into the default
			assertEquals(RetroNpcCategory.GOBLINS, variety.getCategory());
			assertGoblinAnimations(variety);
		}

		// Def 100 - the plain goblin is the four-part kit with no weapon
		assertArrayEquals(new int[]{2951, 2953, 2955, 2956}, plain.getRetroModelIds());
		// Def 101 - level 5, the same kit carrying 2957
		assertArrayEquals(new int[]{2951, 2953, 2955, 2956, 2957}, armed.getRetroModelIds());
		// Def 102 - "grown strong": the only variety that swaps the body mesh rather than a color
		assertArrayEquals(new int[]{2952, 2953, 2955, 2956}, strong.getRetroModelIds());
	}

	/**
	 * Green and red are the whole of the 2005 goblin's opcode 40 data, and the live cache is what
	 * pins each one down: GOBLIN_GREENARMOUR and GOBLIN_REDARMOUR still carry defs 298 and 299's
	 * pairs verbatim over the 2005 meshes themselves.
	 */
	@Test
	public void testGoblinVariantsCarryTheirOwnPalettes()
	{
		RetroNpcData green = RetroNpcMapping.get(NpcID.GOBLIN_GREENARMOUR, "Goblin");
		RetroNpcData red = RetroNpcMapping.get(NpcID.GOBLIN_REDARMOUR, "Goblin");
		RetroNpcData plain = RetroNpcMapping.get(NpcID.GOBLIN, "Goblin");

		assertTrue(green.hasRecolors());
		assertTrue(red.hasRecolors());
		assertNotEquals("the two colored goblins differ only by palette", green, red);

		// Def 298 and def 299's pairs, each followed by the live-to-2005 correction that gives the
		// weapon mesh 2957 its 2005 colors back
		assertArrayEquals(new short[]{916, 70, 8084}, green.getOriginalColors());
		assertArrayEquals(new short[]{22443, -22417, 528}, green.getReplacementColors());
		assertArrayEquals(new short[]{916, 70, 8084}, red.getOriginalColors());
		assertArrayEquals(new short[]{933, -22417, 528}, red.getReplacementColors());

		// The plain goblin carries no weapon, so it gets no correction and no pairs at all - its
		// armour is the mesh's own 916
		assertFalse(plain.hasRecolors());
	}

	/**
	 * 147 live NPCs are called exactly "Goblin" and only a handful are listed by id, so the name
	 * row carrying the rest is not a fallback of last resort - it is the main path. This is why
	 * GOBLINS stays out of ID_ONLY_CATEGORIES.
	 */
	@Test
	public void testUnlistedGoblinsFallBackToTheNameRow()
	{
		for (int npcId : new int[]{
			NpcID.CHAMPIONS_GOBLIN, NpcID.GOBLIN_UNARMED_MELEE_1,
			NpcID.GOBLIN_ARMED_MELEE_2, NpcID.GOBLIN_UNARMED_MELEE_IN_1})
		{
			RetroNpcData data = RetroNpcMapping.get(npcId, "Goblin");
			assertNotNull("goblin " + npcId + " must still swap by name", data);
			assertEquals(RetroNpcCategory.GOBLINS, data.getCategory());
			assertArrayEquals(new int[]{2951, 2953, 2955, 2956}, data.getRetroModelIds());
		}
	}

	/**
	 * The shield-and-spear goblins are a pose family of their own: GOBLIN_RED_SOLDIER_5 and
	 * GOBLIN_GREEN_SOLDIER_4 stand on 6200 and walk on 6201, where every other live goblin uses
	 * 6181 or 6186. Their attack, 6199, was the one goblin combat animation not intercepted, so
	 * both swung a modern animation on the retro mesh while everything else about them swapped.
	 */
	@Test
	public void testShieldSpearGoblinsAttackIsIntercepted()
	{
		for (int npcId : new int[]{NpcID.GOBLIN_RED_SOLDIER_5, NpcID.GOBLIN_GREEN_SOLDIER_4})
		{
			RetroNpcData goblin = RetroNpcMapping.get(npcId, "Goblin");
			assertNotNull(goblin);
			assertTrue("the shield-and-spear attack must be rewritten to the 2005 attack",
				goblin.isAttackAnimation(AnimationID.SLICE_SURFACE_GOBLIN_SQUAT_SPEAR_ATTACK_SHIELD));
			// Its ready and walk poses are replaced outright rather than intercepted, so they must
			// not also register as combat
			assertFalse(goblin.isAttackAnimation(AnimationID.SLICE_SURFACE_GOBLIN_SQUAT_SHIELD_SPEAR_READY));
			assertFalse(goblin.isDefendAnimation(AnimationID.SLICE_SURFACE_GOBLIN_SQUAT_WALK_SHIELD_ARMED));
		}
	}

	/**
	 * Armed is read off the live kit, not off the name: 12 of the goblin family's part meshes only
	 * ever appear in slot 6 or later and 66 only ever appear before it, with nothing in both. The
	 * names disagree with that in both directions, and the kit is what the player sees.
	 */
	@Test
	public void testArmedGoblinsAreChosenByKitNotByName()
	{
		// Named unarmed, holds a weapon
		for (int npcId : new int[]{NpcID.GOBLIN_UNARMED_MELEE_6, NpcID.GOBLIN_UNARMED_MELEE_IN_7})
		{
			RetroNpcData goblin = RetroNpcMapping.get(npcId, "Goblin");
			assertNotNull(goblin);
			assertArrayEquals("a goblin holding a weapon must carry 2957",
				new int[]{2951, 2953, 2955, 2956, 2957}, goblin.getRetroModelIds());
		}

		// Named armed, holds nothing
		for (int npcId : new int[]{NpcID.GOBLIN_ARMED_MELEE_2, NpcID.GOBLIN_ARMED_MELEE_4})
		{
			RetroNpcData goblin = RetroNpcMapping.get(npcId, "Goblin");
			assertNotNull(goblin);
			assertArrayEquals("a goblin holding nothing must not be handed a weapon",
				new int[]{2951, 2953, 2955, 2956}, goblin.getRetroModelIds());
		}
	}

	/**
	 * The two cutscene goblins are registered by id and are named after how each one dies, so their
	 * scripted deaths have to be intercepted like any other.
	 */
	@Test
	public void testCutsceneGoblinDeathsAreIntercepted()
	{
		RetroNpcData arrow = RetroNpcMapping.get(NpcID.SLICE_CUTSCENE_ARROW_GOBLIN, "Goblin");
		RetroNpcData firebolt = RetroNpcMapping.get(NpcID.SLICE_CUTSCENE_FIREBOLT_GOBLIN, "Goblin");
		assertNotNull(arrow);
		assertNotNull(firebolt);
		assertTrue(arrow.isDeathAnimation(AnimationID.SLICE_SURFACE_GOBLIN_DEATH_BY_ARROW));
		assertTrue(firebolt.isDeathAnimation(AnimationID.SLICE_SURFACE_GOBLIN_DEATH_BY_FIREBOLT));
		// Wormbrain is not called "Goblin" and reaches no mapping, so its death stays out
		assertFalse(arrow.isDeathAnimation(AnimationID.SURFACE_GOBLIN_WORMBRAIN_DEATH));
	}

	/**
	 * Every NPC in Mr. Mordaut's Surprise Exam classroom is seated at a desk, and a 2005 standing
	 * kit would replace it.
	 *
	 * <p>"Goblin" and "Zombie" are names the plugin matches on, so those three are kept out by id
	 * - the desk goblins are one merged mesh, size 2, and never walk. The other four carry the
	 * names the live cache gives them (Giant, Mummy, Mr. Mordaut, Dunce), none of which is a name
	 * row, and this test keeps it that way if a row such as a bare "giant" is ever added.
	 */
	@Test
	public void testSurpriseExamClassroomDoesNotSwap()
	{
		assertNull(RetroNpcMapping.get(NpcID.PATTERN_ZOMBIE_DESK, "Zombie"));
		assertNull(RetroNpcMapping.get(NpcID.PATTERN_GOBLIN1_DESK, "Goblin"));
		assertNull(RetroNpcMapping.get(NpcID.PATTERN_GOBLIN2_DESK, "Goblin"));
		assertNull(RetroNpcMapping.get(NpcID.PATTERN_GIANT_DESK, "Giant"));
		assertNull(RetroNpcMapping.get(NpcID.PATTERN_MUMMY_DESK, "Mummy"));
		assertNull(RetroNpcMapping.get(NpcID.PATTERN_TEACHER, "Mr. Mordaut"));
		assertNull(RetroNpcMapping.get(NpcID.PATTERN_IMP_DUNCE, "Dunce"));

		// Scoped to the desk ids: an ordinary zombie still swaps by name
		assertNotNull(RetroNpcMapping.get(0, "Zombie"));
	}

	/**
	 * The goblin guard and the hobgoblin share the goblin's category but not its archetype: the
	 * guard is the armed kit, and the hobgoblin is its own mesh on its own poses, still coming from
	 * the generated row. Proves the goblin archetypes did not swallow the sibling names.
	 */
	@Test
	public void testGoblinGuardAndHobgoblinKeepTheirOwnKit()
	{
		RetroNpcData guard = RetroNpcMapping.get(NpcID.GOBLIN_GUARD, "Goblin guard");
		assertNotNull(guard);
		assertEquals(RetroNpcCategory.GOBLINS, guard.getCategory());
		assertArrayEquals(new int[]{2951, 2953, 2955, 2956, 2957}, guard.getRetroModelIds());
		assertGoblinAnimations(guard);

		RetroNpcData hobgoblin = RetroNpcMapping.get(0, "Hobgoblin");
		assertNotNull(hobgoblin);
		assertEquals(RetroNpcCategory.GOBLINS, hobgoblin.getCategory());
		assertArrayEquals(new int[]{2994}, hobgoblin.getRetroModelIds());
		// Its own 2005 poses, not the goblin's
		assertEquals(AnimationID.HOBGOBLIN_READY, hobgoblin.getIdleAnimationId());
		assertEquals(AnimationID.HOBGOBLIN_WALK, hobgoblin.getWalkAnimationId());
	}

	/**
	 * Every goblin, however it resolved, plays the same 2005 sequences - the archetypes and
	 * createMappingData have to agree slot for slot.
	 */
	private static void assertGoblinAnimations(RetroNpcData goblin)
	{
		assertEquals(AnimationID.GOBLIN_READY, goblin.getIdleAnimationId());
		assertEquals(AnimationID.GOBLIN_WALK, goblin.getWalkAnimationId());
		assertEquals(AnimationID.GOBLIN_ATTACK_UNARMED, goblin.getAttackAnimationId());
		assertEquals(AnimationID.GOBLIN_BLOCK, goblin.getDefendAnimationId());
		assertEquals(AnimationID.GOBLIN_DEATH, goblin.getDeathAnimationId());

		assertTrue(goblin.isAttackAnimation(6184));
		assertTrue(goblin.isAttackAnimation(6154));
		assertTrue(goblin.isDefendAnimation(6183));
		assertTrue(goblin.isDeathAnimation(6182));
		assertFalse(goblin.isAttackAnimation(6186));
	}

	@Test
	public void testTheRestOfTheGiantFamily()
	{
		// One shared 2005 body with a variant head - the arrangement that made a bundle keyed by the
		// first model id unworkable, since all five collided on 2870
		assertGiant("Fire giant", RetroNpcCategory.FIRE_GIANTS, new int[]{2870, 2864, 4991, 4990});
		assertGiant("Ice giant", RetroNpcCategory.ICE_GIANTS, new int[]{2870, 2868});
		assertGiant("Moss giant", RetroNpcCategory.MOSS_GIANTS, new int[]{2870, 2865, 4990});
		assertGiant("Cyclops", RetroNpcCategory.CYCLOPS, new int[]{2870, 2867});

		int[][] idsByName = {
			{NpcID.FIREGIANT, NpcID.FIREGIANT_BIG, NpcID.FIREGIANT_STRONGHOLDCAVE_1, NpcID.KOUREND_FIREGIANT1},
			{NpcID.ICEGIANT, NpcID.ICEGIANT_LOW_WANDERRANGE, NpcID.WILD_CAVE_ICEGIANT},
			{NpcID.MOSSGIANT, NpcID.ROVING_MOSSGIANT, NpcID.PRIF_MOSSGIANT, NpcID.GB_MOSSGIANT},
			{NpcID.CYCLOPS, NpcID.WARGUILD_CYCLOPS1, NpcID.WARGUILD_CYCLOPS6_HIGH, NpcID.KOUREND_CYCLOPS2}};
		RetroNpcCategory[] categories = {
			RetroNpcCategory.FIRE_GIANTS, RetroNpcCategory.ICE_GIANTS,
			RetroNpcCategory.MOSS_GIANTS, RetroNpcCategory.CYCLOPS};

		for (int i = 0; i < idsByName.length; i++)
		{
			for (int id : idsByName[i])
			{
				RetroNpcData byId = RetroNpcMapping.get(id, "unused");
				assertNotNull("NPC id " + id + " must map", byId);
				assertEquals(categories[i], byId.getCategory());
			}
		}
	}

	private static void assertGiant(String name, RetroNpcCategory category, int[] models)
	{
		RetroNpcData data = RetroNpcMapping.get(0, name);
		assertNotNull(name + " mapping must exist", data);
		assertEquals(category, data.getCategory());
		assertArrayEquals(name + " parts", models, data.getRetroModelIds());

		// Nothing but the hill giant needs a per-path split, so both lists agree
		assertArrayEquals(name + " injected parts", models, data.getInjectedModelIds());

		// The whole family animates off the same five sequences, which is why they all resolve to
		// framemap 302
		assertEquals(130, data.getIdleAnimationId());
		assertEquals(127, data.getWalkAnimationId());
		assertEquals(128, data.getAttackAnimationId());
		assertEquals(129, data.getDefendAnimationId());
		assertEquals(131, data.getDeathAnimationId());

		// The whole family reuses GIANT_MODERN_*, so the post-2006 rework animations are intercepted
		assertTrue(name + " must intercept the reworked attacks", data.isAttackAnimation(4652));
		assertTrue(name + " must intercept the reworked defends", data.isDefendAnimation(4651));
		assertTrue(name + " must intercept the reworked deaths", data.isDeathAnimation(4653));

		// Unrelated sequences are left alone
		assertFalse(name + " must not intercept an unrelated attack", data.isAttackAnimation(5385));
	}

	@Test
	public void testFireIceAndMossGiantsCarryTheir2005Recolors()
	{
		// These three are the same body mesh as the hill giant, told apart only by opcode 40. Without
		// the pairs they would all render in hill giant colors.
		for (String name : new String[]{"Fire giant", "Ice giant", "Moss giant"})
		{
			RetroNpcData data = RetroNpcMapping.get(0, name);
			assertNotNull(name, data);
			assertTrue(name + " must carry 2005 recolors", data.hasRecolors());
			assertEquals(name + " recolor arrays must stay parallel",
				data.getOriginalColors().length, data.getReplacementColors().length);
		}

		// The recolors have to reach the id lookup too - ID_MAPPINGS and NAME_MAPPINGS hold the
		// same instance, so a graft that updated only one would leave most fire giants uncolored
		RetroNpcData byId = RetroNpcMapping.get(NpcID.FIREGIANT, "Fire giant");
		assertNotNull(byId);
		assertTrue("recolors must reach the id mapping", byId.hasRecolors());
	}

	@Test
	public void testCategoryMatchingExclusions()
	{
		// A bare "giant" substring would sweep all of these into the giant family. The giant rat and
		// giant spider are mapped, but to their own categories
		assertEquals(RetroNpcCategory.GIANT_RATS, RetroNpcMapping.get(0, "Giant rat").getCategory());
		assertEquals(RetroNpcCategory.GIANT_SPIDERS, RetroNpcMapping.get(0, "Giant spider").getCategory());
		assertNull(RetroNpcMapping.get(0, "Giant frog"));
		assertNull(RetroNpcMapping.get(0, "Giant bat"));

		assertNull(RetroNpcMapping.get(0, "Guard dog"));
		assertNull(RetroNpcMapping.get(0, "Ogre guard"));
		assertNull(RetroNpcMapping.get(0, "Khazard Guard"));
		assertNull(RetroNpcMapping.get(0, "Border Guard"));
		assertNull(RetroNpcMapping.get(0, "Baby impling"));
		assertNull(RetroNpcMapping.get(0, "Dragon impling"));
		assertNull(RetroNpcMapping.get(0, "Lucky impling"));
		assertNull(RetroNpcMapping.get(0, "Impaler deer"));
	}

	@Test
	public void testZombieDeathVsFlinchAnimations()
	{
		// Level 13 Zombies (IDs 38, 39, 40) - Unarmed variant
		int[] level13Ids = {38, 39, 40};
		for (int id : level13Ids)
		{
			RetroNpcData z = RetroNpcMapping.get(id, "Zombie");
			assertNotNull("Zombie ID " + id + " must be mapped", z);
			assertEquals(RetroNpcCategory.ZOMBIES, z.getCategory());
			assertArrayEquals("Level 13 Zombie " + id + " must use unarmed zombie model [2931]", new int[]{2931}, z.getRetroModelIds());
			assertEquals("Flinch animation must be sequence 300", 300, z.getDefendAnimationId());
			assertEquals("Death animation must be sequence 302", 302, z.getDeathAnimationId());
		}

		// Level 24 Zombies (IDs 55, 56) - Armed axe variant
		int[] level24Ids = {55, 56};
		for (int id : level24Ids)
		{
			RetroNpcData z = RetroNpcMapping.get(id, "Zombie");
			assertNotNull("Zombie ID " + id + " must be mapped", z);
			assertEquals(RetroNpcCategory.ZOMBIES, z.getCategory());
			assertArrayEquals("Level 24 Zombie " + id + " must use armed zombie models [2931, 2932]", new int[]{2931, 2932}, z.getRetroModelIds());
			assertEquals("Flinch animation must be sequence 300", 300, z.getDefendAnimationId());
			assertEquals("Death animation must be sequence 302", 302, z.getDeathAnimationId());
		}

		RetroNpcData sampleZombie = RetroNpcMapping.get(38, "Zombie");

		// Modern variant death animations MUST match isDeathAnimation and MUST NEVER match isDefendAnimation (which caused the flinch-on-death bug)
		int[] deathAnims = {5569, 5575, 5580, 5587, 836, 302};
		for (int death : deathAnims)
		{
			assertTrue("Sequence " + death + " must match isDeathAnimation", Objects.requireNonNull(sampleZombie).isDeathAnimation(death));
			assertFalse("Sequence " + death + " must NOT match isDefendAnimation (prevents flinch-on-death regression)", sampleZombie.isDefendAnimation(death));
			assertFalse("Sequence " + death + " must NOT match isAttackAnimation", sampleZombie.isAttackAnimation(death));
		}

		// Modern variant defend animations MUST match isDefendAnimation and MUST NEVER match isDeathAnimation
		int[] defendAnims = {5567, 5574, 5579, 424, 425, 1156, 300};
		for (int defend : defendAnims)
		{
			assertTrue("Sequence " + defend + " must match isDefendAnimation", sampleZombie.isDefendAnimation(defend));
			assertFalse("Sequence " + defend + " must NOT match isDeathAnimation", sampleZombie.isDeathAnimation(defend));
			assertFalse("Sequence " + defend + " must NOT match isAttackAnimation", sampleZombie.isAttackAnimation(defend));
		}

		// Modern variant attack animations MUST match isAttackAnimation and MUST NEVER match isDefendAnimation or isDeathAnimation
		int[] attackAnims = {5568, 5571, 5578, 5581, 5512, 422, 423, 412, 299};
		for (int attack : attackAnims)
		{
			assertTrue("Sequence " + attack + " must match isAttackAnimation", sampleZombie.isAttackAnimation(attack));
			assertFalse("Sequence " + attack + " must NOT match isDefendAnimation", sampleZombie.isDefendAnimation(attack));
			assertFalse("Sequence " + attack + " must NOT match isDeathAnimation", sampleZombie.isDeathAnimation(attack));
		}

		// Idle (301) and mammoth walk (303) MUST NOT match any combat state
		assertFalse(sampleZombie.isAttackAnimation(301));
		assertFalse(sampleZombie.isDefendAnimation(301));
		assertFalse(sampleZombie.isDeathAnimation(301));
		assertFalse(sampleZombie.isAttackAnimation(303));
		assertFalse(sampleZombie.isDefendAnimation(303));
		assertFalse(sampleZombie.isDeathAnimation(303));
	}

	@Test
	public void testCategoryIntegrityAcrossSharedIds()
	{
		// ID 55 is a modern Zombie ID, but also Blue Dragon in 2005 cache
		RetroNpcData dragon = RetroNpcMapping.get(55, "Blue dragon");
		assertNotNull(dragon);
		assertEquals(RetroNpcCategory.ADULT_DRAGONS, dragon.getCategory());

		RetroNpcData zombie = RetroNpcMapping.get(55, "Zombie");
		assertNotNull(zombie);
		assertEquals(RetroNpcCategory.ZOMBIES, zombie.getCategory());

		// ID 77 is a modern Skeleton ID
		RetroNpcData skel = RetroNpcMapping.get(77, "Skeleton");
		assertNotNull(skel);
		assertEquals(RetroNpcCategory.SKELETONS, skel.getCategory());

		// An explicitly registered ID swaps even when the modern name no longer
		// matches a 2005 name (the ID fallback in RetroNpcMapping.get)
		RetroNpcData byIdOnly = RetroNpcMapping.get(55, "Guard dog");
		assertNotNull(byIdOnly);
		assertEquals(RetroNpcCategory.ZOMBIES, byIdOnly.getCategory());

		// Unregistered IDs with non-matching names still return nothing
		assertNull(RetroNpcMapping.get(99997, "Guard dog"));
		assertNull(RetroNpcMapping.get(99997, "Ogre guard"));
	}

	@Test
	public void testBuilderAndEquals()
	{
		RetroNpcData data1 = RetroNpcData.builder()
			.category(RetroNpcCategory.GOBLINS)
			.retroModelIds(new int[]{100, 101})
			.idleAnimationId(311)
			.walkAnimationId(308)
			.attackAnimationId(309)
			.defendAnimationId(312)
			.deathAnimationId(313)
			.modernAttackAnims(6184, 6185)
			.modernDefendAnims(6183)
			.modernDeathAnims(6182)
			.build();

		RetroNpcData data2 = RetroNpcData.builder()
			.category(RetroNpcCategory.GOBLINS)
			.retroModelIds(new int[]{100, 101})
			.idleAnimationId(311)
			.walkAnimationId(308)
			.attackAnimationId(309)
			.defendAnimationId(312)
			.deathAnimationId(313)
			.modernAttackAnims(6184, 6185)
			.modernDefendAnims(6183)
			.modernDeathAnims(6182)
			.build();

		assertEquals(data1, data2);
		assertEquals(data1.hashCode(), data2.hashCode());
		assertTrue(data1.isAttackAnimation(6184));
		assertTrue(data1.isAttackAnimation(6185));
		assertTrue(data1.isDefendAnimation(6183));
		assertTrue(data1.isDeathAnimation(6182));
		assertFalse(data1.isAttackAnimation(999));
	}

	@Test
	public void testConfigDefaults()
	{
		RetroNpcConfig config = new RetroNpcConfig() {};

		// Safety toggles must default to on
		assertTrue("disablePvpWorld must default to true", config.disablePvpWorld());
		assertTrue("disableWilderness must default to true", config.disableWilderness());

		// Every category that renders without the bundle defaults to on
		assertTrue("swapChickens must default to true", config.swapChickens());
		assertEquals("goblinEra must default to 2004/05", GoblinEra.RETRO_2005, config.goblinEra());
		assertTrue("swapSkeletons must default to true", config.swapSkeletons());
		assertTrue("swapZombies must default to true", config.swapZombies());
		assertTrue("swapGiants must default to true", config.swapGiants());
		assertTrue("swapGhosts must default to true", config.swapGhosts());
		assertTrue("swapHellhounds must default to true", config.swapHellhounds());
		assertTrue("swapGiantRats must default to true", config.swapGiantRats());
		assertTrue("swapScorpions must default to true", config.swapScorpions());
		assertTrue("swapSmallSpiders must default to true", config.swapSmallSpiders());
		assertTrue("swapGiantSpiders must default to true", config.swapGiantSpiders());
		assertTrue("swapBears must default to true", config.swapBears());
		assertTrue("swapMummies must default to true", config.swapMummies());
		assertTrue("swapFishingSpots must default to true", config.swapFishingSpots());

		// The pipeline toggle carries the bundle-only categories, so its default decides whether
		// they can render at all - see isCategoryEnabled
		assertTrue("useInjectionPipeline must default to true", config.useInjectionPipeline());

		// The bundle-only categories ship on as well. They are not individually opt-in: what the
		// plugin distributes is gated once, by useInjectionPipeline above, and turning that off
		// leaves every one of these unable to render whatever its own toggle says.
		assertTrue("swapDragons must default to true", config.swapDragons());
		assertTrue("swapDemons must default to true", config.swapDemons());
		assertTrue("swapImps must default to true", config.swapImps());
		assertTrue("swapCyclops must default to true", config.swapCyclops());
		assertTrue("swapGuards must default to true", config.swapGuards());
		assertTrue("swapElves must default to true", config.swapElves());
		assertTrue("swapKalphites must default to true", config.swapKalphites());
		assertTrue("swapRoundTable must default to true", config.swapRoundTable());
		assertTrue("swapVarrockNpcs must default to true", config.swapVarrockNpcs());
		assertTrue("swapBarbarians must default to true", config.swapBarbarians());
		assertTrue("swapSheep must default to true", config.swapSheep());
		assertTrue("swapUnicorns must default to true", config.swapUnicorns());
		assertTrue("swapTerrorbirds must default to true", config.swapTerrorbirds());
		assertTrue("swapWolves must default to true", config.swapWolves());
		assertTrue("swapBats must default to true", config.swapBats());
		assertTrue("swapOomlieBirds must default to true", config.swapOomlieBirds());
		assertTrue("swapPenguins must default to true", config.swapPenguins());
		assertTrue("swapSkavids must default to true", config.swapSkavids());
		assertEquals("werewolfMode must default to All", WerewolfMode.ALL, config.werewolfMode());
		assertEquals("frostDragons must default to Variant 1", FrostDragonLook.VARIANT_1, config.frostDragons());
		assertTrue("swapLavaDragons must default to true", config.swapLavaDragons());
		assertTrue("swapDarkWizards must default to true", config.swapDarkWizards());
		assertTrue("swapCaveBugs must default to true", config.swapCaveBugs());
		assertTrue("swapDarkBeasts must default to true", config.swapDarkBeasts());

		assertFalse("overrideInteractHighlight must default to false",
			config.overrideInteractHighlight());
	}

	/**
	 * The 2005 hellhound is def 49, mesh 2997 on sequences 157-161, all of which survive in the live
	 * cache - so it is a cache-path category, and none of the retro sequences may be intercepted.
	 */
	@Test
	public void testHellhounds()
	{
		int[] ids = {
			NpcID.HELLHOUND, NpcID.HELLHOUND_STRONGHOLDCAVE, NpcID.POH_HELLHOUND,
			NpcID.KOUREND_HELLHOUND, NpcID.WILD_CAVE_HELL_HOUND, NpcID.GODWARS_ANCIENT_HELLHOUND
		};
		for (int id : ids)
		{
			RetroNpcData hound = RetroNpcMapping.get(id, "Hellhound");
			assertNotNull("Hellhound ID " + id + " must be mapped", hound);
			assertEquals(RetroNpcCategory.HELLHOUNDS, hound.getCategory());
			assertArrayEquals(new int[]{2997}, hound.getRetroModelIds());
			assertEquals(160, hound.getIdleAnimationId());
			assertEquals(157, hound.getWalkAnimationId());
			assertEquals(158, hound.getAttackAnimationId());
			assertEquals(159, hound.getDefendAnimationId());
			assertEquals(161, hound.getDeathAnimationId());
			assertEquals(160, hound.getMiscAnimationId());

			int scale = id == NpcID.GODWARS_ANCIENT_HELLHOUND ? 90 : 128;
			assertEquals(scale, hound.getScaleXZ());
			assertEquals(scale, hound.getScaleY());
		}

		// An unregistered hellhound still reaches the archetype by name
		RetroNpcData byName = RetroNpcMapping.get(99995, "Hellhound");
		assertNotNull(byName);
		assertEquals(RetroNpcCategory.HELLHOUNDS, byName.getCategory());

		// The modern dog-rig sequences are intercepted
		assertTrue(byName.isAttackAnimation(AnimationID.DOG_UPDATE_MEDIUM_DOG_ATTACK));
		assertTrue(byName.isAttackAnimation(AnimationID.DOG_UPDATE_HELLHOUND_GODWARS_ATTACK));
		assertTrue(byName.isDefendAnimation(AnimationID.DOG_UPDATE_MEDIUM_DOG_DEFEND));
		assertTrue(byName.isDeathAnimation(AnimationID.DOG_UPDATE_MEDIUM_DOG_DEATH));
		assertTrue(byName.isMiscAnimation(AnimationID.DOG_UPDATE_HELLHOUND_GODWARS_DEATH_REVERSE));

		// The surviving 2005 sequences are the targets, never things to intercept, and the torch is
		// not on the dog rig
		for (int retro : new int[]{157, 158, 159, 160, 161})
		{
			assertFalse(byName.isAttackAnimation(retro));
			assertFalse(byName.isDefendAnimation(retro));
			assertFalse(byName.isDeathAnimation(retro));
			assertFalse(byName.isMiscAnimation(retro));
		}
		assertFalse(byName.isMiscAnimation(AnimationID.HELLHOUND_TORCH));

		// Cache path: the mesh and rig both survive
		assertFalse(RetroNpcMapping.requiresInjectedGeometry(RetroNpcCategory.HELLHOUNDS));
		assertFalse(RetroNpcMapping.usesInjectedGeometry(RetroNpcCategory.HELLHOUNDS));

		// Other hounds are left where they were
		assertNull(RetroNpcMapping.get(NpcID.WILD_CAVE_HELLHOUND, "Revenant hellhound"));
		assertNull(RetroNpcMapping.get(NpcID.ARCEUUS_REANIMATED_HELLHOUND, "Reanimated hellhound"));
	}

	/**
	 * The skeleton hellhound is 2005 def 1575 - mesh 4974 on sequences 1493-1497, both preserved -
	 * and belongs to the Hellhounds toggle, not the generated SKELETONS row it used to fall into.
	 */
	@Test
	public void testSkeletonHellhounds()
	{
		Object[][] cases = {
			{NpcID.SKELETON_HELLHOUND, "Skeleton Hellhound"},
			{NpcID.NZONE_SKELETON_HELLHOUND_NORMAL, "Skeleton Hellhound"},
			{NpcID.NZONE_SKELETON_HELLHOUND_HARD, "Skeleton Hellhound (hard)"},
			{99994, "Skeleton Hellhound"}
		};
		for (Object[] c : cases)
		{
			RetroNpcData hound = RetroNpcMapping.get((Integer) c[0], (String) c[1]);
			assertNotNull("Skeleton hellhound " + c[0] + " must be mapped", hound);
			assertEquals(RetroNpcCategory.HELLHOUNDS, hound.getCategory());
			assertArrayEquals(new int[]{4974}, hound.getRetroModelIds());
			assertEquals(1494, hound.getIdleAnimationId());
			assertEquals(1493, hound.getWalkAnimationId());
			assertEquals(1495, hound.getAttackAnimationId());
			assertEquals(1496, hound.getDefendAnimationId());
			assertEquals(1497, hound.getDeathAnimationId());
			assertEquals(256, hound.getScaleXZ());
			assertEquals(256, hound.getScaleY());
			assertArrayEquals(new short[]{10318}, hound.getOriginalColors());
			assertArrayEquals(new short[]{11714}, hound.getReplacementColors());

			assertTrue(hound.isAttackAnimation(AnimationID.DOG_UPDATE_SKELETON_HELLHOUND_ATTACK));
			assertTrue(hound.isDefendAnimation(AnimationID.DOG_UPDATE_SKELETON_HELLHOUND_DEFEND));
			assertTrue(hound.isDeathAnimation(AnimationID.DOG_UPDATE_MEDIUM_DOG_DEATH));
			for (int retro : new int[]{1493, 1494, 1495, 1496, 1497})
			{
				assertFalse(hound.isAttackAnimation(retro));
				assertFalse(hound.isDefendAnimation(retro));
				assertFalse(hound.isDeathAnimation(retro));
			}
		}

		// Vet'ion's summons share the name and are deliberately left alone
		assertNull(RetroNpcMapping.get(NpcID.VETION_HELLHOUND_JNR, "Skeleton Hellhound"));
		assertNull(RetroNpcMapping.get(NpcID.VETION_HELLHOUND_JNR_SINGLES, "Skeleton Hellhound"));
		assertNull(RetroNpcMapping.get(NpcID.VETION_HELLHOUND_SNR, "Greater Skeleton Hellhound"));
	}

	/**
	 * The large 2005 scorpion is mesh 2967, gone from the live cache, so it is injection-only. Its
	 * 2005 frames are bundled under the modern SCORPION_UPDATE sequences, because live 244-248 now
	 * belong to the chainmace - so the archetype plays the modern ids.
	 */
	@Test
	public void testScorpions()
	{
		Object[][] cases = {
			{NpcID.SCORPION, "Scorpion", 128},
			{NpcID.SOS_PEST_SCORPION, "Scorpion", 128},
			{NpcID.SOS_PEST_SCORPION2, "Scorpion", 128},
			{NpcID.VARLAMORE_SCORPION_SAVANNAH, "Scorpion", 128},
			{99993, "Scorpion", 128},
			{NpcID.POISON_SCORPION, "Poison Scorpion", 128},
			{NpcID.KINGSCORPION, "King Scorpion", 180},
			{NpcID.ARENA_SCORPION, "Khazard Scorpion", 128},
			{NpcID.ARENA_SCORPION_VIS, "Khazard Scorpion", 128},
			{NpcID.ARENA_SCORPION_CUTSCENE, "Khazard Scorpion", 128},
			{NpcID.MM_JUNGLE_SCORPION, "Scorpion", 32}
		};
		for (Object[] c : cases)
		{
			RetroNpcData scorpion = RetroNpcMapping.get((Integer) c[0], (String) c[1]);
			assertNotNull("Scorpion " + c[0] + " must be mapped", scorpion);
			assertEquals(RetroNpcCategory.SCORPIONS, scorpion.getCategory());
			assertArrayEquals(new int[]{2967}, scorpion.getRetroModelIds());
			assertEquals(AnimationID.SCORPION_UPDATE_READY, scorpion.getIdleAnimationId());
			assertEquals(AnimationID.SCORPION_UPDATE_WALK, scorpion.getWalkAnimationId());
			assertEquals(AnimationID.SCORPION_UPDATE_ATTACK_TAIL, scorpion.getAttackAnimationId());
			assertEquals(AnimationID.SCORPION_UPDATE_DEFEND, scorpion.getDefendAnimationId());
			assertEquals(AnimationID.SCORPION_UPDATE_DEATH, scorpion.getDeathAnimationId());
			assertEquals(c[2], scorpion.getScaleXZ());
			assertEquals(c[2], scorpion.getScaleY());

			// The small family's combat sequences are intercepted too, for the jungle scorpion
			assertTrue(scorpion.isAttackAnimation(AnimationID.SMALL_SCORPION_UPDATE_ATTACK));
			assertTrue(scorpion.isDefendAnimation(AnimationID.SMALL_SCORPION_UPDATE_DEFEND));
			assertTrue(scorpion.isDeathAnimation(AnimationID.SMALL_SCORPION_UPDATE_DEATH));

			// Unlike every other category, the targets are in the intercept sets themselves: the
			// bundle keys the 2005 frames under the modern ids. onAnimationChanged returns early when
			// the animation already equals the target, so this maps each id to itself. Don't drop
			// them to match the other categories, or a jungle scorpion would lose its large-family ids.
			assertTrue(scorpion.isAttackAnimation(AnimationID.SCORPION_UPDATE_ATTACK_TAIL));
			assertTrue(scorpion.isDefendAnimation(AnimationID.SCORPION_UPDATE_DEFEND));
			assertTrue(scorpion.isDeathAnimation(AnimationID.SCORPION_UPDATE_DEATH));
		}

		assertFalse(RetroNpcMapping.get(NpcID.SCORPION, "Scorpion").hasRecolors());
		assertArrayEquals(new short[]{3627, 3738},
			RetroNpcMapping.get(NpcID.ARENA_SCORPION, "Khazard Scorpion").getOriginalColors());
		assertArrayEquals(new short[]{41, 24},
			RetroNpcMapping.get(NpcID.ARENA_SCORPION, "Khazard Scorpion").getReplacementColors());
		assertArrayEquals(new short[]{268, 272},
			RetroNpcMapping.get(NpcID.MM_JUNGLE_SCORPION, "Scorpion").getReplacementColors());

		// Only the bundle holds the 2005 mesh
		assertTrue(RetroNpcMapping.requiresInjectedGeometry(RetroNpcCategory.SCORPIONS));
		assertTrue(RetroNpcMapping.usesInjectedGeometry(RetroNpcCategory.SCORPIONS));

		// Named "Scorpion", but not the 2005 scorpion
		assertNull(RetroNpcMapping.get(NpcID.WANDERING_DOOMSCORPION, "Scorpion"));

		// Named "Scorpion" too, but it carries mesh 24612 - the small scorpion, not the large one it
		// would get from the name row. It used to be excluded outright; NAME_OVERRIDDEN_IDS maps it
		RetroNpcData tiny = RetroNpcMapping.get(NpcID.TINYSCORPION, "Scorpion");
		assertNotNull(tiny);
		assertEquals(RetroNpcCategory.SMALL_SCORPIONS, tiny.getCategory());
		assertNull(RetroNpcMapping.get(NpcID.COLOSSEUM_DOOM_SCORPION, "Doom Scorpion"));
		assertNull(RetroNpcMapping.get(NpcID.ARCEUUS_REANIMATED_SCORPION, "Reanimated scorpion"));
		assertNull(RetroNpcMapping.get(NpcID.ENT_TOTEMS_ANIMAL_E, "Scorpion spirit"));
	}

	/**
	 * The small 2005 scorpion - mesh 2968 on sequences 269-273 - survives whole in the live cache,
	 * so it is a cache-path category and none of its retro sequences may be intercepted.
	 */
	@Test
	public void testSmallScorpions()
	{
		Object[][] cases = {
			{NpcID.SMALLSCORPION, "Pit Scorpion"},
			{NpcID.QUESTSCORPIONA, "Kharid Scorpion"},
			{NpcID.QUESTSCORPIONB, "Kharid Scorpion"},
			{NpcID.QUESTSCORPIONC, "Kharid Scorpion"},
			{NpcID.GRAVE_SCORPION, "Grave scorpion"},
			{99992, "Grave scorpion"}
		};
		for (Object[] c : cases)
		{
			RetroNpcData scorpion = RetroNpcMapping.get((Integer) c[0], (String) c[1]);
			assertNotNull("Small scorpion " + c[0] + " must be mapped", scorpion);
			assertEquals(RetroNpcCategory.SMALL_SCORPIONS, scorpion.getCategory());
			assertArrayEquals(new int[]{2968}, scorpion.getRetroModelIds());
			assertEquals(272, scorpion.getIdleAnimationId());
			assertEquals(269, scorpion.getWalkAnimationId());
			assertEquals(270, scorpion.getAttackAnimationId());
			assertEquals(271, scorpion.getDefendAnimationId());
			assertEquals(273, scorpion.getDeathAnimationId());
			assertEquals(128, scorpion.getScaleXZ());
			assertFalse(scorpion.hasRecolors());

			assertTrue(scorpion.isAttackAnimation(AnimationID.SMALL_SCORPION_UPDATE_ATTACK));
			assertTrue(scorpion.isDefendAnimation(AnimationID.SMALL_SCORPION_UPDATE_DEFEND));
			assertTrue(scorpion.isDeathAnimation(AnimationID.SMALL_SCORPION_UPDATE_DEATH));
			for (int retro : new int[]{269, 270, 271, 272, 273})
			{
				assertFalse(scorpion.isAttackAnimation(retro));
				assertFalse(scorpion.isDefendAnimation(retro));
				assertFalse(scorpion.isDeathAnimation(retro));
			}
		}

		assertFalse(RetroNpcMapping.requiresInjectedGeometry(RetroNpcCategory.SMALL_SCORPIONS));
		assertFalse(RetroNpcMapping.usesInjectedGeometry(RetroNpcCategory.SMALL_SCORPIONS));
	}

	/**
	 * The 2005 giant rat is mesh 2959 on sequences 137-141, both preserved - a cache-path category.
	 * The Lumbridge greys are the same mesh with its base blue recolored to grey.
	 */
	@Test
	public void testGiantRats()
	{
		Object[][] cases = {
			{NpcID.GIANTRAT, "Giant rat"}, {NpcID.GIANTRAT2, "Giant rat"}, {NpcID.GIANTRAT3, "Giant rat"},
			{NpcID.GIANTRAT1, "Giant rat"}, {NpcID.GIANTRAT1_2, "Giant rat"}, {NpcID.GIANTRAT1_3, "Giant rat"},
			{NpcID.NEWBIEGIANTRAT, "Giant rat"}, {NpcID.NEWBIEGIANTRAT2, "Giant rat"},
			{NpcID.NEWBIEGIANTRAT3, "Giant rat"},
			{NpcID.SOS_FAM_GIANTRAT, "Giant rat"}, {NpcID.SOS_FAM_GIANTRAT2, "Giant rat"},
			{NpcID.SOS_FAM_GIANTRAT3, "Giant rat"},
			{NpcID.TUT2_GIANTRAT, "Giant rat"}, {NpcID.RAT_BOSS_GIANT_RAT, "Giant rat"},
			{NpcID.BLESSED_GIANTRAT, "Blessed giant rat"}, {NpcID.BLESSED_GIANTRAT2, "Blessed giant rat"},
			{99993, "Giant rat"},
			{NpcID.GIANTRAT_GREY, "Giant rat"}, {NpcID.GIANTRAT_GREY2, "Giant rat"},
			{NpcID.GIANTRAT_GREY3, "Giant rat"}
		};
		Set<Integer> greys = Set.of(NpcID.GIANTRAT_GREY, NpcID.GIANTRAT_GREY2, NpcID.GIANTRAT_GREY3);
		for (Object[] c : cases)
		{
			int id = (Integer) c[0];
			RetroNpcData rat = RetroNpcMapping.get(id, (String) c[1]);
			assertNotNull("Giant rat " + id + " must be mapped", rat);
			assertEquals(RetroNpcCategory.GIANT_RATS, rat.getCategory());
			assertArrayEquals(new int[]{2959}, rat.getRetroModelIds());
			assertEquals(140, rat.getIdleAnimationId());
			assertEquals(137, rat.getWalkAnimationId());
			assertEquals(138, rat.getAttackAnimationId());
			assertEquals(139, rat.getDefendAnimationId());
			assertEquals(141, rat.getDeathAnimationId());
			assertEquals(128, rat.getScaleXZ());
			assertEquals(128, rat.getScaleY());

			if (greys.contains(id))
			{
				assertTrue("Lumbridge rat " + id + " must be recolored grey", rat.hasRecolors());
				assertArrayEquals(new short[]{-22237}, rat.getOriginalColors());
				assertArrayEquals(new short[]{70}, rat.getReplacementColors());
			}
			else
			{
				assertFalse("Giant rat " + id + " must keep 2959's own blue", rat.hasRecolors());
			}

			// The modern rig is intercepted, the surviving 2005 sequences never are
			assertTrue(rat.isAttackAnimation(AnimationID.GIANT_RAT_UPDATE_ATTACK));
			assertTrue(rat.isDefendAnimation(AnimationID.GIANT_RAT_UPDATE_DEFEND));
			assertTrue(rat.isDeathAnimation(AnimationID.GIANT_RAT_UPDATE_DEATH));
			assertTrue(rat.isDeathAnimation(AnimationID.GIANT_RAT_UPDATE_DEATH_FAST));
			for (int retro : new int[]{137, 138, 139, 140, 141})
			{
				assertFalse(rat.isAttackAnimation(retro));
				assertFalse(rat.isDefendAnimation(retro));
				assertFalse(rat.isDeathAnimation(retro));
			}
		}

		// Cache path: the mesh and rig both survive
		assertFalse(RetroNpcMapping.requiresInjectedGeometry(RetroNpcCategory.GIANT_RATS));
		assertFalse(RetroNpcMapping.usesInjectedGeometry(RetroNpcCategory.GIANT_RATS));

		// The Gauntlet rats and scorpions: the 2005 mesh in the live models' colours
		Object[][] gauntlet = {
			{RetroNpcMapping.CRYSTALLINE_RAT, 9026, "Crystalline Rat", RetroNpcMapping.GIANT_RAT_DEFAULT,
				new short[]{-22237, 189, 61}, new short[]{31271, 31192, 31151}},
			{RetroNpcMapping.CORRUPTED_RAT, 9040, "Corrupted Rat", RetroNpcMapping.GIANT_RAT_DEFAULT,
				new short[]{-22237, 189, 61}, new short[]{274, 582, 286}},
			{RetroNpcMapping.CRYSTALLINE_SCORPION, 9030, "Crystalline Scorpion", RetroNpcMapping.SCORPION_DEFAULT,
				new short[]{3627, 3738}, new short[]{31271, 29518}},
			{RetroNpcMapping.CORRUPTED_SCORPION, 9044, "Corrupted Scorpion", RetroNpcMapping.SCORPION_DEFAULT,
				new short[]{3627, 3738}, new short[]{720, 406}}};
		for (Object[] row : gauntlet)
		{
			RetroNpcData data = (RetroNpcData) row[0];
			RetroNpcData plain = (RetroNpcData) row[3];
			assertSame((String) row[2], data, RetroNpcMapping.get((int) row[1], (String) row[2]));
			assertEquals(plain.getCategory(), data.getCategory());
			assertArrayEquals(plain.getRetroModelIds(), data.getRetroModelIds());
			assertArrayEquals((short[]) row[4], data.getOriginalColors());
			assertArrayEquals((short[]) row[5], data.getReplacementColors());
			assertEquals(128, data.getScaleXZ());
			assertEquals(plain.getIdleAnimationId(), data.getIdleAnimationId());
			assertEquals(plain.getWalkAnimationId(), data.getWalkAnimationId());
			assertEquals(plain.getAttackAnimationId(), data.getAttackAnimationId());
			assertEquals(plain.getDefendAnimationId(), data.getDefendAnimationId());
			assertEquals(plain.getDeathAnimationId(), data.getDeathAnimationId());
		}
		assertEquals(9026, NpcID.CRYSTAL_RAT);
		assertEquals(9040, NpcID.CRYSTAL_RAT_HM);
		assertEquals(9030, NpcID.CRYSTAL_SCORPION);
		assertEquals(9044, NpcID.CRYSTAL_SCORPION_HM);

		// Sep-2006 defs 3647 and 3662
		RetroNpcData angry = RetroNpcMapping.ANGRY_GIANT_RAT;
		assertEquals(RetroNpcCategory.GIANT_RATS, angry.getCategory());
		assertArrayEquals(new int[]{2959, 14288}, angry.getRetroModelIds());
		assertArrayEquals(new short[]{189, 187, 61, -22237, 935}, angry.getOriginalColors());
		assertArrayEquals(new short[]{4824, 1730, 3024, 970, 127}, angry.getReplacementColors());
		assertEquals(128, angry.getScaleXZ());
		assertEquals(RetroNpcMapping.GIANT_RAT_DEFAULT.getAttackAnimationId(), angry.getAttackAnimationId());
		for (int id : new int[]{NpcID.SOULBANE_ANGER_RAT, NpcID.SOULBANE_RAT, NpcID.SOULBANE_RAT2})
		{
			assertSame("npc " + id, angry, RetroNpcMapping.get(id, "Angry giant rat"));
		}
	}

	/**
	 * The 2005 spiders are meshes 2883-2885 on sequences 142-146 and the small spider 2996 on
	 * 279-282, all preserved - two cache-path categories. The variants differ only by recolour and size.
	 */
	@Test
	public void testSpiders()
	{
		// {id, name, mesh, find, replace, scale}
		Object[][] large = {
			{NpcID.GIANTSPIDER1, "Giant spider", 2884, new short[]{10258}, new short[]{8084}, 128},
			{NpcID.GIANTSPIDER2, "Giant spider", 2884, new short[]{10258}, new short[]{8084}, 128},
			{NpcID.SOS_PEST_GIANTSPIDER1, "Giant spider", 2884, new short[]{10258}, new short[]{8084}, 128},
			{99994, "Giant spider", 2884, new short[]{10258}, new short[]{8084}, 128},
			{NpcID.SHADOW_SPIDER, "Shadow spider", 2884, null, null, 128},
			{NpcID.BLESSED_SPIDER, "Blessed spider", 2884, null, null, 128},
			{NpcID.BLESSED_SPIDER_KALRAG, "Blessed spider", 2884, null, null, 128},
			{NpcID.DEADLY_RED_SPIDER, "Deadly red spider", 2884, new short[]{10258}, new short[]{-1122}, 128},
			{NpcID.JUNGLE_SPIDER, "Jungle spider", 2884, new short[]{10258}, new short[]{16945}, 128},
			{NpcID.TBWCU_JUNGLE_SPIDER, "Jungle spider", 2884, new short[]{10258}, new short[]{16945}, 128},
			{NpcID.TBWCU_SPIDER_APPEAR, "Jungle spider", 2884, new short[]{10258}, new short[]{16945}, 128},
			{NpcID.MM_JUNGLE_SPIDER, "Jungle spider", 2884,
				new short[]{8128, 10258}, new short[]{1835, 12589}, 100},
			{NpcID.BARROWS_GIANTSPIDER, "Giant crypt spider", 2884,
				new short[]{10258, 8128, 127}, new short[]{17930, 13074, 16846}, 128},
			{NpcID.ICE_SPIDER, "Ice spider", 2885, null, null, 128},
			{NpcID.ICE_SPIDER_SHORTRANGE, "Ice spider", 2885, null, null, 128},
			{NpcID.TAPO_ICE_SPIDER_SHORTRANGE, "Ice spider", 2885, null, null, 128},
			{NpcID.POISONSPIDER, "Poison spider", 2883, null, null, 128},
			{NpcID.DUNGEONSPIDER, "Poison spider", 2883, null, null, 128},
			{NpcID.WBR_CAVE_POISONSPIDER, "Poison spider", 2883, null, null, 128},
			{NpcID.WBR_POISONSPIDER, "Poison spider", 2883, null, null, 128}
		};
		for (Object[] c : large)
		{
			int id = (Integer) c[0];
			RetroNpcData spider = RetroNpcMapping.get(id, (String) c[1]);
			assertSpider(id, spider, RetroNpcCategory.GIANT_SPIDERS, (Integer) c[2], (short[]) c[3],
				(short[]) c[4], (Integer) c[5]);
			assertFalse(spider.hasStaticIdle());
			assertEquals(AnimationID.GIANTSPIDER_READY, spider.getIdleAnimationId());
			assertEquals(AnimationID.GIANTSPIDER_ATTACK, spider.getAttackAnimationId());
			assertEquals(AnimationID.GIANTSPIDER_BLOCK, spider.getDefendAnimationId());
			assertEquals(AnimationID.GIANTSPIDER_DEATH, spider.getDeathAnimationId());
			assertEquals(AnimationID.GIANTSPIDER_READY, spider.getMiscAnimationId());
			assertTrue(spider.isMiscAnimation(AnimationID.SPIDER_UPDATE_CASTING));
			assertTrue(spider.isMiscAnimation(AnimationID.SPIDER_UPDATE_TELEPORT));
			assertTrue(spider.isMiscAnimation(AnimationID.SPIDER_UPDATE_TELEPORT_REVERSE));

			if (id == NpcID.TBWCU_SPIDER_APPEAR)
			{
				// The bush spider keeps its 2005 surprise walk, and the modern one maps onto it
				assertEquals(AnimationID.TBW_CLEANUP_SPIDER_SURPRISE_ATTACK, spider.getWalkAnimationId());
				assertEquals(AnimationID.TBW_CLEANUP_SPIDER_SURPRISE_ATTACK,
					spider.getAttackAnimationFor(AnimationID.SPIDER_UPDATE_TBW_BUSH_ATTACK));
				assertTrue(spider.isRetroAttackAnimation(AnimationID.TBW_CLEANUP_SPIDER_SURPRISE_ATTACK));
			}
			else
			{
				assertEquals(AnimationID.GIANTSPIDER_WALK, spider.getWalkAnimationId());
			}
		}

		// {id, name, replace, scale}. Every pair keys on 2996's live base 7591
		Object[][] small = {
			{NpcID.SPIDER, "Spider", 61, 128},
			{NpcID.SOS_PEST_SPIDER, "Spider", 61, 128},
			{NpcID.SPIDER_NONCOMBAT, "Spider", 61, 128},
			{NpcID.SPIDER_THAT_SPAWNS_VAMPYRES, "Spider", 61, 128},
			{NpcID.SPIDER_NOCOMBAT2, "Spider", 61, 128},
			{NpcID.AKD_SPIDER_NOOP, "Spider", 61, 128},
			{99995, "Spider", 61, 128},
			{NpcID.UPASS_LITTLE_SPIDER, "Spider", 10258, 128},
			{NpcID.MM_WAREHOUSE_SPIDER, "Spider", 20, 64},
			{NpcID.MM_CUTSCENE_SPIDER, "Spider", 20, 64},
			{NpcID.LABORATORY_SPIDER, "Spider", 900, 128},
			{NpcID.LABORATORY_SPIDER_AGGRESSIVE, "Spider", 900, 128},
			{NpcID.BARROWS_SPIDER, "Crypt spider", 12574, 128}
		};
		for (Object[] c : small)
		{
			int id = (Integer) c[0];
			RetroNpcData spider = RetroNpcMapping.get(id, (String) c[1]);
			assertSpider(id, spider, RetroNpcCategory.SMALL_SPIDERS, 2996, new short[]{7591},
				new short[]{(short) (int) (Integer) c[2]}, (Integer) c[3]);

			// No 2005 stand sequence exists, so the modern idle is cleared rather than kept
			assertTrue("Small spider " + id + " must stand still", spider.hasStaticIdle());
			assertEquals(-1, spider.getIdleAnimationId());
			assertEquals(AnimationID.SPIDER_WALK, spider.getWalkAnimationId());
			assertEquals(AnimationID.SPIDER_ATTACK, spider.getAttackAnimationId());
			assertEquals(AnimationID.SPIDER_BLOCK, spider.getDefendAnimationId());
			assertEquals(AnimationID.SPIDER_DEATH, spider.getDeathAnimationId());
		}

		// Cache path: the meshes and rigs all survive
		assertFalse(RetroNpcMapping.requiresInjectedGeometry(RetroNpcCategory.SMALL_SPIDERS));
		assertFalse(RetroNpcMapping.usesInjectedGeometry(RetroNpcCategory.SMALL_SPIDERS));
		assertFalse(RetroNpcMapping.requiresInjectedGeometry(RetroNpcCategory.GIANT_SPIDERS));
		assertFalse(RetroNpcMapping.usesInjectedGeometry(RetroNpcCategory.GIANT_SPIDERS));

		// The Hallowed Sepulchre spiders are excluded, and the families outside the list are left alone
		assertNull(RetroNpcMapping.get(NpcID.HALLOWED_SPIDER_01, "Spider"));
		assertNull(RetroNpcMapping.get(NpcID.HALLOWED_SPIDER_02, "Spider"));
		assertNull(RetroNpcMapping.get(NpcID.POH_GIANTSPIDER, "Huge spider"));
		assertNull(RetroNpcMapping.get(NpcID.DEAL_FEVER_SPIDERS1, "Fever spider"));
		assertNull(RetroNpcMapping.get(NpcID.HOSDUN_SPIDER, "Temple Spider"));
		assertNull(RetroNpcMapping.get(NpcID.VENENATIS_SPIDERLING, "Venenatis spiderling"));
	}

	private static void assertSpider(int id, RetroNpcData spider, RetroNpcCategory category, int mesh,
		short[] find, short[] replace, int scale)
	{
		assertNotNull("Spider " + id + " must be mapped", spider);
		assertEquals(category, spider.getCategory());
		assertArrayEquals(new int[]{mesh}, spider.getRetroModelIds());
		assertEquals(scale, spider.getScaleXZ());
		assertEquals(scale, spider.getScaleY());
		if (find == null)
		{
			assertFalse("Spider " + id + " must keep its mesh's own palette", spider.hasRecolors());
		}
		else
		{
			assertArrayEquals("Spider " + id + " recolour", find, spider.getOriginalColors());
			assertArrayEquals("Spider " + id + " recolour", replace, spider.getReplacementColors());
		}

		// The modern rigs are intercepted, the surviving 2005 sequences never are
		assertTrue(spider.isAttackAnimation(AnimationID.SPIDER_UPDATE_ATTACK));
		assertTrue(spider.isAttackAnimation(AnimationID.SMALL_SPIDER_UPDATE_ATTACK));
		assertTrue(spider.isAttackAnimation(AnimationID.SMALL_SPIDER_UPDATE_ATTACK_SOUND));
		assertTrue(spider.isDefendAnimation(AnimationID.SPIDER_UPDATE_DEFEND));
		assertTrue(spider.isDefendAnimation(AnimationID.SMALL_SPIDER_UPDATE_DEFEND));
		assertTrue(spider.isDefendAnimation(AnimationID.SMALL_SPIDER_UPDATE_DEFEND_SOUND));
		assertTrue(spider.isDeathAnimation(AnimationID.SPIDER_UPDATE_DEATH));
		assertTrue(spider.isDeathAnimation(AnimationID.SMALL_SPIDER_UPDATE_DEATH));
		for (int retro : new int[]{142, 143, 144, 145, 146, 279, 280, 281, 282, 2391})
		{
			assertFalse(spider.isAttackAnimation(retro));
			assertFalse(spider.isDefendAnimation(retro));
			assertFalse(spider.isDeathAnimation(retro));
			assertFalse(spider.isMiscAnimation(retro));
		}
	}

	/**
	 * Every 2005 bear is mesh 2966 on sequences 37-44, all preserved - a cache-path category. The
	 * variants differ only by recolour and size.
	 */
	@Test
	public void testBears()
	{
		short[] base = {3491};
		short[] cubBase = {3491, 3377};
		short[] cubReplace = {3486, 3373};

		// {id, name, find, replace, scale}
		Object[][] bears = {
			{NpcID.BROWNBEAR, "Grizzly bear", null, null, 128},
			{NpcID.WBR_BEAR, "Grizzly bear", null, null, 128},
			{99993, "Grizzly bear", null, null, 128},
			{NpcID.DARKBEAR, "Black bear", base, new short[]{12}, 128},
			{NpcID.REGICIDE_DARKBEAR, "Grizzly bear", base, new short[]{520}, 128},
			{NpcID.REGICIDE_DARKBEAR_CUB1, "Grizzly bear cub", base, new short[]{520}, 70},
			{NpcID.REGICIDE_DARKBEAR_CUB2, "Grizzly bear cub", base, new short[]{520}, 80},
			{NpcID.BROWNBEAR_CUB_1, "Bear Cub", cubBase, cubReplace, 96},
			{NpcID.PRIF_GEE, "Bear Cub", cubBase, cubReplace, 96},
			{NpcID.BROWNBEAR_CUB_2, "Bear Cub", cubBase, cubReplace, 64}
		};
		for (Object[] c : bears)
		{
			int id = (Integer) c[0];
			RetroNpcData bear = RetroNpcMapping.get(id, (String) c[1]);
			assertNotNull("Bear " + id + " must be mapped", bear);
			assertEquals(RetroNpcCategory.BEARS, bear.getCategory());
			assertArrayEquals(new int[]{2966}, bear.getRetroModelIds());
			assertEquals(c[4], bear.getScaleXZ());
			assertEquals(c[4], bear.getScaleY());
			if (c[2] == null)
			{
				assertFalse("Bear " + id + " must keep its mesh's own palette", bear.hasRecolors());
			}
			else
			{
				assertArrayEquals("Bear " + id + " recolour", (short[]) c[2], bear.getOriginalColors());
				assertArrayEquals("Bear " + id + " recolour", (short[]) c[3], bear.getReplacementColors());
			}

			assertFalse(bear.hasStaticIdle());
			assertEquals(AnimationID.BEAR_READY, bear.getIdleAnimationId());
			assertEquals(AnimationID.BEAR_WALK, bear.getWalkAnimationId());
			assertEquals(AnimationID.BEAR_ATTACK, bear.getAttackAnimationId());
			assertEquals(AnimationID.BEAR_BLOCK, bear.getDefendAnimationId());
			assertEquals(AnimationID.BEAR_DEATH, bear.getDeathAnimationId());
			assertEquals(AnimationID.BEAR_READY, bear.getMiscAnimationId());

			// The modern rig is intercepted, the surviving 2005 sequences never are
			assertTrue(bear.isAttackAnimation(AnimationID.BEAR_REWORK_ATTACK));
			assertTrue(bear.isAttackAnimation(AnimationID.BEAR_REWORK_CUB_ATTACK));
			assertTrue(bear.isDefendAnimation(AnimationID.BEAR_REWORK_DEFEND));
			assertTrue(bear.isDefendAnimation(AnimationID.BEAR_REWORK_CUB_DEFEND));
			assertTrue(bear.isDeathAnimation(AnimationID.BEAR_REWORK_DEATH));
			assertTrue(bear.isDeathAnimation(AnimationID.BEAR_REWORK_CUB_DEATH));
			assertTrue(bear.isMiscAnimation(AnimationID.BEAR_REWORK_READY_GRIZZLY));
			assertTrue(bear.isMiscAnimation(AnimationID.BEAR_REWORK_READY_CUB_GRIZZLY));
			for (int retro = AnimationID.BEAR_WALK; retro <= AnimationID.BEAR_DEATH; retro++)
			{
				assertFalse(bear.isAttackAnimation(retro));
				assertFalse(bear.isDefendAnimation(retro));
				assertFalse(bear.isDeathAnimation(retro));
				assertFalse(bear.isMiscAnimation(retro));
			}
		}

		// Cache path: the mesh and rig both survive
		assertFalse(RetroNpcMapping.requiresInjectedGeometry(RetroNpcCategory.BEARS));
		assertFalse(RetroNpcMapping.usesInjectedGeometry(RetroNpcCategory.BEARS));

		// Sep-2006 defs 3645 and 3664
		RetroNpcData angry = RetroNpcMapping.ANGRY_BEAR;
		assertEquals(RetroNpcCategory.BEARS, angry.getCategory());
		assertArrayEquals(new int[]{2966, 14288}, angry.getRetroModelIds());
		assertArrayEquals(new short[]{3346, 3491, 3377, -22498, 0}, angry.getOriginalColors());
		assertArrayEquals(new short[]{6084, 4032, 1984, 960, 11200}, angry.getReplacementColors());
		assertEquals(128, angry.getScaleXZ());
		assertEquals(RetroNpcMapping.BEAR_BROWN.getAttackAnimationId(), angry.getAttackAnimationId());
		assertSame(angry, RetroNpcMapping.get(NpcID.SOULBANE_ANGER_BEAR, "Angry bear"));
		assertSame(angry, RetroNpcMapping.get(NpcID.SOULBANE_BEAR, "Angry bear"));

		// The bears outside the list are left alone
		assertNull(RetroNpcMapping.get(NpcID.ARCEUUS_REANIMATED_BEAR, "Reanimated bear"));
	}

	@Test
	public void testFishingSpots()
	{
		Object[][] spots = {
			{NpcID._0_37_53_FRESHFISH, "Rod Fishing spot"},
			{NpcID._0_50_49_SALTFISH, "Fishing spot"},
			{NpcID._0_48_48_NEWBIEFISHING, "Fishing spot"},
			{NpcID.SWAN_FISHINGSPOT, "Fishing spot"},
			{NpcID.ALDARIN_SPECIAL_FISHING, "Fishing spot"},
			{NpcID._0_44_53_RAREFISH, "Fishing spot"},
			{99993, "Fishing spot"}
		};
		for (Object[] c : spots)
		{
			int id = (Integer) c[0];
			RetroNpcData spot = RetroNpcMapping.get(id, (String) c[1]);
			assertNotNull("Fishing spot " + id + " must be mapped", spot);
			assertEquals(RetroNpcCategory.FISHING_SPOTS, spot.getCategory());
			assertArrayEquals(new int[]{1491}, spot.getRetroModelIds());
			assertEquals(128, spot.getScaleXZ());
			assertEquals(128, spot.getScaleY());
			assertFalse(spot.hasRecolors());
			assertFalse(spot.hasStaticIdle());
			assertEquals(AnimationID.FISHINGSPOT_READY, spot.getIdleAnimationId());
			assertEquals(AnimationID.FISHINGSPOT_WALK, spot.getWalkAnimationId());
			assertEquals(-1, spot.getAttackAnimationId());
			assertEquals(-1, spot.getDefendAnimationId());
			assertEquals(-1, spot.getDeathAnimationId());
			assertEquals(-1, spot.getMiscAnimationId());
			assertFalse(spot.isAttackAnimation(AnimationID.MINNOW_FISHING_SPOT_LOCATION));
			assertFalse(spot.isDefendAnimation(AnimationID.MINNOW_FISHING_SPOT_LOCATION));
			assertFalse(spot.isDeathAnimation(AnimationID.MINNOW_FISHING_SPOT_LOCATION));
			assertFalse(spot.isMiscAnimation(AnimationID.MINNOW_FISHING_SPOT_LOCATION));
		}

		// Cache path: the mesh and both sequences survive
		assertFalse(RetroNpcMapping.requiresInjectedGeometry(RetroNpcCategory.FISHING_SPOTS));
		assertFalse(RetroNpcMapping.usesInjectedGeometry(RetroNpcCategory.FISHING_SPOTS));

		// Spots on their own meshes, and the Sailing boat spots, stay modern
		int[] excluded = {
			NpcID._0_49_149_CAVEFISH, NpcID._0_50_149_CAVEFISH, NpcID._0_42_81_CAVEFISH_EAST,
			NpcID._0_42_81_CAVEFISH_WEST, NpcID.SNAKEBOSS_FISHINGSPOT, NpcID._0_45_90_CAVEFISH,
			NpcID._0_45_152_LAVAFISH, NpcID._0_42_138_LAVAFISH, NpcID._0_40_134_LAVAFISH,
			NpcID._0_47_59_LAVAFISH,
			NpcID.MINNOW_FISHINGSPOT1, NpcID.MINNOW_FISHINGSPOT2, NpcID.MINNOW_FISHINGSPOT3,
			NpcID.MINNOW_FISHINGSPOT4,
			NpcID.FISHING_SPOT_AERIAL,
			NpcID.TEMPOROSS_HARPOONFISH_FISHINGSPOT_NORTH, NpcID.TEMPOROSS_HARPOONFISH_FISHINGSPOT_SOUTH,
			NpcID.TEMPOROSS_HARPOONFISH_FISHINGSPOT_SPECIAL,
			NpcID.CAMDOZAAL_FISHINGSPOT_1, NpcID.CAMDOZAAL_FISHINGSPOT_2, NpcID.CAMDOZAAL_FISHINGSPOT_3,
			NpcID.FISHING_BOAT_SALTFISH, NpcID.FISHING_BOAT_MEMBERFISH, NpcID.FISHING_BOAT_RAREFISH,
			NpcID.FISHING_BOAT_KARAMBWANFISH, NpcID.FISHING_BOAT_PISCARILIUSFISH,
			NpcID.FISHING_BOAT_MONKFISH
		};
		for (int id : excluded)
		{
			assertNull("Fishing spot " + id + " must stay modern", RetroNpcMapping.get(id, "Fishing spot"));
		}
		assertNull(RetroNpcMapping.get(NpcID.MORULREK_EELS_FISHINGSPOT, "Rod Fishing spot"));
		assertNull(RetroNpcMapping.get(NpcID.INACTIVE_FISHING_SPOT, null));

		// The lookup is whole-name, not substring
		assertNull(RetroNpcMapping.get(99994, "Frenzied fishing spot"));
	}

	/**
	 * Every 2005 Kalphite mesh (3849-3854) is gone from the live cache, so the family is bundle-only.
	 * Its 2005 frames are keyed under the modern KALPHITE_UPDATE ids, which the archetypes play.
	 */
	@Test
	public void testKalphites()
	{
		short shell = 10659;
		short underside = 22412;
		short[] workerReplace = {20364, 11160};
		short[] soldierReplace = {26506, 10894};
		int[] worker = {
			AnimationID.KALPHITE_UPDATE_READY, AnimationID.KALPHITE_UPDATE_WALK,
			AnimationID.KALPHITE_UPDATE_JAWS_ATTACK, AnimationID.KALPHITE_UPDATE_DEFEND,
			AnimationID.KALPHITE_UPDATE_DEATH};
		int[] guardian = {
			AnimationID.KALPHITE_UPDATE_LORD_READY, AnimationID.KALPHITE_UPDATE_LORD_WALK,
			AnimationID.KALPHITE_UPDATE_CLAW_LORD_ATTACK, AnimationID.KALPHITE_UPDATE_DEFEND,
			AnimationID.KALPHITE_UPDATE_LORD_DEATH};
		int[] larva = {
			AnimationID.KALPHITE_UPDATE_READY, AnimationID.KALPHITE_UPDATE_LARVAE_WALK,
			AnimationID.KALPHITE_UPDATE_LARVAE_JAWS_ATTACK, AnimationID.KALPHITE_UPDATE_DEFEND,
			AnimationID.KALPHITE_UPDATE_LARVAE_DEATH};
		int[] crawling = {
			AnimationID.KALPHITE_UPDATE_QUEEN_READY, AnimationID.KALPHITE_UPDATE_QUEEN_WALK,
			AnimationID.KALPHITE_UPDATE_QUEEN_JAWS_ATTACK, AnimationID.KALPHITE_UPDATE_QUEEN_DEFEND,
			AnimationID.KALPHITE_UPDATE_QUEEN_DEATH};
		int[] airborne = {
			AnimationID.KALPHITE_UPDATE_FLYING_QUEEN_READY_WALK, AnimationID.KALPHITE_UPDATE_FLYING_QUEEN_READY_WALK,
			AnimationID.KALPHITE_UPDATE_FLYING_QUEEN_STINGER_ATTACK, AnimationID.KALPHITE_UPDATE_FLYING_QUEEN_DEFEND,
			AnimationID.KALPHITE_UPDATE_FLYING_QUEEN_DEATH};

		Object[][] kalphites = {
			// id, name, mesh, scale, recolour find, recolour replace, idle/walk/attack/defend/death
			{NpcID.KALPHITE_WORKER, "Kalphite Worker", 3852, 128,
				new short[]{shell, underside}, workerReplace, worker},
			{NpcID.KALPHITE_WORKER_STRONGHOLDCAVE, "Kalphite Worker", 3852, 128,
				new short[]{shell, underside}, workerReplace, worker},
			{NpcID.KALPHITE_WORKER_CHAMBER, "Kalphite Worker", 3852, 128,
				new short[]{shell, underside}, workerReplace, worker},
			{NpcID.KALPHITE_SOLDIER, "Kalphite Soldier", 3851, 172,
				new short[]{shell, underside}, soldierReplace, worker},
			{NpcID.KALPHITE_SOLDIER_STRONGHOLDCAVE, "Kalphite Soldier", 3851, 172,
				new short[]{shell, underside}, soldierReplace, worker},
			// The POH composition draws the lair Soldier's mesh at 172, a third bigger than the lair
			{NpcID.POH_KALPHITE_SOLDIER, "Kalphite Soldier", 3851, 231,
				new short[]{shell, underside}, soldierReplace, worker},
			{NpcID.KALPHITE_LORD, "Kalphite Guardian", 3849, 256,
				new short[]{shell}, new short[]{27528}, guardian},
			{NpcID.KALPHITE_LORD_STRONGHOLDCAVE, "Kalphite Guardian", 3849, 256,
				new short[]{shell}, new short[]{27528}, guardian},
			{NpcID.KALPHITE_LORD_CHAMBER, "Kalphite Guardian", 3849, 256,
				new short[]{shell}, new short[]{27528}, guardian},
			{NpcID.KALPHITE_LARVA, "Kalphite Larva", 3852, 32,
				new short[]{shell, underside}, new short[]{11596, 17102}, larva},
			{NpcID.KALPHITE_QUEEN, "Kalphite Queen", 3850, 128, null, null, crawling},
			{NpcID.SWAN_KALPHITE_1, "Kalphite Queen", 3850, 128, null, null, crawling},
			{NpcID.KALPHITE_FLYINGQUEEN, "Kalphite Queen", 3854, 256, null, null, airborne},
			{NpcID.SWAN_KALPHITE_2, "Kalphite Queen", 3854, 256, null, null, airborne}
		};

		for (Object[] c : kalphites)
		{
			int id = (Integer) c[0];
			RetroNpcData kalphite = RetroNpcMapping.get(id, (String) c[1]);
			assertNotNull("Kalphite " + id + " must be mapped", kalphite);
			assertEquals(RetroNpcCategory.KALPHITES, kalphite.getCategory());
			assertArrayEquals(new int[]{(Integer) c[2]}, kalphite.getRetroModelIds());
			assertEquals(c[3], kalphite.getScaleXZ());
			assertEquals(c[3], kalphite.getScaleY());
			if (c[4] == null)
			{
				assertFalse("Kalphite " + id + " must keep its mesh's own palette", kalphite.hasRecolors());
			}
			else
			{
				assertArrayEquals("Kalphite " + id + " recolour", (short[]) c[4], kalphite.getOriginalColors());
				assertArrayEquals("Kalphite " + id + " recolour", (short[]) c[5], kalphite.getReplacementColors());
			}

			int[] anims = (int[]) c[6];
			assertEquals(anims[0], kalphite.getIdleAnimationId());
			assertEquals(anims[1], kalphite.getWalkAnimationId());
			assertEquals(anims[2], kalphite.getAttackAnimationId());
			assertEquals(anims[3], kalphite.getDefendAnimationId());
			assertEquals(anims[4], kalphite.getDeathAnimationId());
			assertEquals(anims[0], kalphite.getMiscAnimationId());

			// Only the lair Soldier's live model stands off its footprint's centre
			boolean lairSoldier = id == NpcID.KALPHITE_SOLDIER || id == NpcID.KALPHITE_SOLDIER_STRONGHOLDCAVE;
			assertEquals("Kalphite " + id + " Z offset", lairSoldier ? -71 : 0, kalphite.getOffsetZ());
		}

		// Each attack plays its own clip. Collapsing two onto one would change what a boss shows
		int[] groundAttacks = {
			AnimationID.KALPHITE_UPDATE_JAWS_ATTACK, AnimationID.KALPHITE_UPDATE_LARVAE_JAWS_ATTACK,
			AnimationID.KALPHITE_UPDATE_CLAW_ATTACK, AnimationID.KALPHITE_UPDATE_CLAW_LORD_ATTACK,
			AnimationID.KALPHITE_UPDATE_RANGED_ATTACK,
			AnimationID.KALPHITE_UPDATE_QUEEN_JAWS_ATTACK, AnimationID.KALPHITE_UPDATE_QUEEN_RANGED_ATTACK,
			// Old ids live re-rigged onto the modern ground framemap rather than retiring
			AnimationID.KALPHITE_ATTACK_CLAWS, AnimationID.KALPHITE_LIGHTNING, AnimationID.KALPHITE_LIGHTNING_DUPE
		};
		for (RetroNpcData ground : new RetroNpcData[]{RetroNpcMapping.KALPHITE_WORKER,
			RetroNpcMapping.KALPHITE_SOLDIER, RetroNpcMapping.KALPHITE_SOLDIER_POH,
			RetroNpcMapping.KALPHITE_GUARDIAN,
			RetroNpcMapping.KALPHITE_LARVA, RetroNpcMapping.KALPHITE_QUEEN_CRAWLING})
		{
			for (int attack : groundAttacks)
			{
				assertEquals(attack, ground.getAttackAnimationFor(attack));
				// So onAnimationChanged takes it as the swap having already landed
				assertTrue(ground.isRetroAttackAnimation(attack));
			}

			// The airborne queen's clips ride another 2005 rig and must never reach a ground mesh
			assertFalse(ground.isAttackAnimation(AnimationID.KALPHITE_UPDATE_FLYING_QUEEN_STINGER_ATTACK));
			assertFalse(ground.isDefendAnimation(AnimationID.KALPHITE_UPDATE_FLYING_QUEEN_DEFEND));
			assertFalse(ground.isDeathAnimation(AnimationID.KALPHITE_UPDATE_FLYING_QUEEN_DEATH));
		}

		RetroNpcData flying = RetroNpcMapping.KALPHITE_QUEEN_AIRBORNE;
		for (int attack : new int[]{AnimationID.KALPHITE_UPDATE_FLYING_QUEEN_STINGER_ATTACK,
			AnimationID.KALPHITE_UPDATE_FLYING_QUEEN_RANGED_ATTACK,
			AnimationID.KALPHITE_QUEEN_ATTACK_CLAWS, AnimationID.KALPHITE_QUEEN_LIGHTNING,
			AnimationID.KALPHITE_QUEEN_RANGED_ATTACK, AnimationID.KALPHITE_QUEEN_RANGED_ATTACK_DUPE})
		{
			assertEquals(attack, flying.getAttackAnimationFor(attack));
			assertTrue(flying.isRetroAttackAnimation(attack));
		}
		for (int attack : groundAttacks)
		{
			assertFalse(flying.isAttackAnimation(attack));
		}
		assertFalse(flying.isDeathAnimation(AnimationID.KALPHITE_UPDATE_QUEEN_DEATH));

		// A guardian sent the plain death still lands on a clip of its own family
		assertTrue(RetroNpcMapping.KALPHITE_GUARDIAN.isDeathAnimation(AnimationID.KALPHITE_UPDATE_DEATH));

		// Only the bundle holds the 2005 meshes
		assertTrue(RetroNpcMapping.requiresInjectedGeometry(RetroNpcCategory.KALPHITES));
		assertTrue(RetroNpcMapping.usesInjectedGeometry(RetroNpcCategory.KALPHITES));

		// Id-only: the Kalphites outside the list are left alone, whatever they are called
		assertNull(RetroNpcMapping.get(NpcID.CLANCUP_KALPHITE_QUEEN, "Kalphite Queen"));
		assertNull(RetroNpcMapping.get(NpcID.CLANCUP_KALPHITE_FLYINGQUEEN, "Kalphite Queen"));
		assertNull(RetroNpcMapping.get(NpcID.KQ_PET_FLYING, "Kalphite Princess"));
		assertNull(RetroNpcMapping.get(NpcID.KQ_PET_WALKING, "Kalphite Princess"));
		assertNull(RetroNpcMapping.get(NpcID.POH_MOUNTED_KQ, "Kalphite Queen"));
	}

	/**
	 * A static idle has to survive every copy the mapping makes - applyCacheDefinitions and the
	 * weapon variants both rebuild archetypes - or a small spider would quietly keep its modern idle.
	 */
	@Test
	public void testStaticIdleSurvivesCopies()
	{
		RetroNpcData spider = RetroNpcMapping.SPIDER_DEFAULT;
		assertTrue(spider.hasStaticIdle());
		assertTrue(spider.withRecolors(new short[]{1}, new short[]{2}).hasStaticIdle());
		assertTrue(spider.withScale(64, 64).hasStaticIdle());
		assertTrue(spider.withModelIds(new int[]{2996}).hasStaticIdle());
		assertFalse(RetroNpcMapping.GIANT_SPIDER.hasStaticIdle());
	}

	@Test
	public void testSafetyPvpAndWildernessDetection()
	{
		// Verify WorldType.isPvpWorld detection for various world types
		assertTrue(net.runelite.api.WorldType.isPvpWorld(java.util.EnumSet.of(net.runelite.api.WorldType.PVP)));
		assertTrue(net.runelite.api.WorldType.isPvpWorld(java.util.EnumSet.of(net.runelite.api.WorldType.DEADMAN)));
		assertFalse(net.runelite.api.WorldType.isPvpWorld(java.util.EnumSet.of(net.runelite.api.WorldType.MEMBERS)));
		assertFalse(net.runelite.api.WorldType.isPvpWorld(java.util.EnumSet.noneOf(net.runelite.api.WorldType.class)));

		// Verify Wilderness Varbit constant
		assertEquals(5963, VarbitID.INSIDE_WILDERNESS);
	}

	/**
	 * Dialogue heads resolve through the same lookup the body does: a named elf by id, a Nov elf in
	 * the Nov namespace, a citizen or Prifddinas guard by the kit it wears, a goblin in the goblin
	 * range, and a ghost row by name. A definition 2005 could not talk with keeps the modern head.
	 */
	@Test
	public void testChatheadsResolveWithTheirNpc()
	{
		assertChathead(NpcID.MOURNING_ARIANWYN_VIS, null, 0, 4012);
		assertChathead(NpcID.ELENA2_VIS, null, 0, 113);
		assertChathead(NpcID.SOTE_ELENA_PRISON, null, 0, 113);

		// Amrod wears the kit his id picks, so he talks with that kit's head
		RetroNpcData amrod = RetroNpcMapping.get(NpcID.PRIF_CITIZEN_AMROD, null);
		assertNotNull(amrod);
		assertEquals(RetroAssetBundle.NOV_HUMAN_KEY_BASE, amrod.getChatheadKeyBase());
		RetroNpcData kit = Arrays.asList(RetroNpcMapping.GOREU, RetroNpcMapping.YSGAWYN, RetroNpcMapping.EUDAV,
				RetroNpcMapping.DALLDAV, RetroNpcMapping.LLETYA_BANKER_MALE)
			.get(NpcID.PRIF_CITIZEN_AMROD % 5);
		assertArrayEquals(kit.getChatheadModelIds(), amrod.getChatheadModelIds());

		assertChathead(NpcID.PRIF_GUARD0, null, RetroAssetBundle.NOV_HUMAN_KEY_BASE, 4011);
		assertChathead(NpcID.PRIF_GUARD4, null, RetroAssetBundle.NOV_HUMAN_KEY_BASE, 4013);

		assertChathead(NpcID.GOBLIN_GREENARMOUR, null, RetroAssetBundle.GOBLIN_CHATHEAD_KEY_BASE, 142);
		assertChathead(NpcID.GOBLIN_REDARMOUR, null, RetroAssetBundle.GOBLIN_CHATHEAD_KEY_BASE, 144);
		assertChathead(NpcID.GOBLIN_GUARD, null, RetroAssetBundle.GOBLIN_CHATHEAD_KEY_BASE, 142);
		assertChathead(NpcID.GENERAL_BENTNOZE_RED, null, RetroAssetBundle.GOBLIN_CHATHEAD_KEY_BASE, 145);
		assertChathead(NpcID.GENERAL_WARTFACE_GREEN, null, RetroAssetBundle.GOBLIN_CHATHEAD_KEY_BASE, 144);
		assertChathead(NpcID.CATWALK_GOBLIN_BROWN, null, RetroAssetBundle.GOBLIN_CHATHEAD_KEY_BASE, 142, 15552);
		assertChathead(NpcID.CAVE_GOBLIN, null, RetroAssetBundle.NOV_HUMAN_KEY_BASE, 5798);
		assertChathead(NpcID.CAVE_GOBLIN_MINER, null, RetroAssetBundle.NOV_HUMAN_KEY_BASE, 6957);
		assertChathead(NpcID.CAVE_GOBLIN_GUARD1, null, RetroAssetBundle.NOV_HUMAN_KEY_BASE, 6955);
		assertChathead(NpcID.LOST_TRIBE_MISTAG_1OP, null, RetroAssetBundle.NOV_HUMAN_KEY_BASE, 6954);
		assertChathead(NpcID.LOST_TRIBE_CUTSCENE_URTAG, null, RetroAssetBundle.NOV_HUMAN_KEY_BASE, 6956);
		assertChathead(NpcID.GUARD_CARNILLEAN_VIS, null, 0, 60);
		assertChathead(NpcID.KING_ARTHUR, null, 0, 53, 84, 43);
		assertChathead(NpcID.KR_KEEP_KNIGHT, null, 0, 65);
		assertChathead(NpcID.MERLIN2, null, 0, 52, 82, 44);
		assertChathead(NpcID.LADYOFTHELAKE, null, 0, 113);
		assertChathead(NpcID.SQUIRE, null, 0, 55, 85, 34);
		assertChathead(NpcID.ARIS, null, 0, 103);
		assertChathead(NpcID.ROMEO, null, 0, 53, 43);
		assertChathead(NpcID.SIR_PRYSIN, null, 0, 56);
		assertChathead(NpcID.KING_ROALD, null, 0, 53, 35);
		assertChathead(NpcID.TRAMPPG, null, 0, 52, 81);
		assertChathead(NpcID.SUROK_ZAFF, null, 0, 53, 83);
		assertChathead(NpcID.FAI_BARBARIAN_9, null, 0, 57, 84, 75);
		assertChathead(NpcID.FAI_BARBARIAN_FEMALE_1, null, 0, 113, 101);
		assertChathead(NpcID.GUNTHOR_THE_BRAVE, null, 0, 57, 83, 75);
		assertChathead(NpcID.PEKSA, null, 0, 57, 84);
		assertChathead(NpcID.BIM_ATLAS, null, 0, 57, 84);

		// Ghost rows by name, from the generated JSON: the plain Ghost takes def 491's head, the
		// Port Phasmatys townsfolk their own
		assertChathead(-1, "Ghost", 0, 10);
		assertChathead(-1, "Ghost villager", 0, 5203);
		assertChathead(-1, "Ghost farmer", 0, 5203, 5202);
		assertChathead(-1, "Restless ghost", 0, 28, 78);

		// No 2005 head: the warriors, the cows (the Zanaris cow among them) and the town guard
		assertFalse(RetroNpcMapping.get(NpcID.REGICIDE_DARKELF2, null).hasChathead());
		assertFalse(RetroNpcMapping.get(NpcID.FAIRY_COW, null).hasChathead());
		assertFalse(RetroNpcMapping.GUARD_DEFAULT.hasChathead());
		assertFalse(RetroNpcMapping.get(-1, "Goblin").hasChathead());
	}

	/**
	 * Every head a mapping names is in the shipped bundle at its key, or that NPC silently keeps its
	 * modern head - RetroModelCache refuses a partial set, as it does for a body.
	 */
	@Test
	public void testEveryChatheadIsInTheBundle() throws Exception
	{
		RetroAssetBundle bundle;
		try (InputStream in = RetroNpcSwapperPlugin.class.getResourceAsStream("retro-assets.dat"))
		{
			assertNotNull("retro-assets.dat is missing - run ./gradlew generateRetroAssets", in);
			bundle = RetroAssetCodec.read(in);
		}

		List<RetroNpcData> mappings = new ArrayList<>();
		for (int npcId = 0; npcId < 20000; npcId++)
		{
			mappings.add(RetroNpcMapping.get(npcId, null));
		}
		for (RetroNpcMappingEntry entry : loadCommittedEntries())
		{
			// The transmogrified monkey zombies are internal names no live NPC carries
			if (!entry.getName().startsWith("mm_"))
			{
				mappings.add(RetroNpcMapping.get(-1, entry.getName()));
			}
		}

		int heads = 0;
		for (RetroNpcData data : mappings)
		{
			if (data == null || !data.hasChathead())
			{
				continue;
			}
			heads++;
			for (int part : data.getChatheadModelIds())
			{
				int key = data.getChatheadKeyBase() + part;
				assertNotNull("chathead part " + key + " is missing from the bundle", bundle.getMesh(key));
			}
			assertNotNull("the neutral emote for heads keyed at " + data.getChatheadKeyBase() + " is missing",
				bundle.getClip(data.getChatheadKeyBase() + (data.getCategory() == RetroNpcCategory.GOBLINS
					? AnimationID.CHATGOBLIN1 : AnimationID.CHATNEU1)));
		}
		assertTrue("no mapping names a head", heads > 0);
	}

	private static void assertChathead(int npcId, String name, int keyBase, int... parts)
	{
		RetroNpcData data = RetroNpcMapping.get(npcId, name);
		assertNotNull("no mapping for " + npcId + " / " + name, data);
		assertArrayEquals("chathead of " + npcId + " / " + name, parts, data.getChatheadModelIds());
		assertEquals("chathead key base of " + npcId + " / " + name, keyBase, data.getChatheadKeyBase());
	}

	@Test
	public void testModernEraHidesEveryGoblinRow()
	{
		assertNull(RetroNpcMapping.get(NpcID.GOBLIN, "Goblin", GoblinEra.MODERN));
		assertNull(RetroNpcMapping.get(NpcID.GOBLIN_GREENARMOUR, "Goblin", GoblinEra.MODERN));
		// a non-goblin row is untouched by the era
		assertNotNull(RetroNpcMapping.get(0, "Chicken", GoblinEra.MODERN));
	}

	@Test
	public void test2005EraIsTheTwoArgLookup()
	{
		assertSame(RetroNpcMapping.get(NpcID.GOBLIN, "Goblin"),
			RetroNpcMapping.get(NpcID.GOBLIN, "Goblin", GoblinEra.RETRO_2005));
	}

	@Test
	public void test2006EraNeverFallsBackToA2005GoblinRow()
	{
		RetroNpcData d = RetroNpcMapping.get(NpcID.GOBLIN, "Goblin", GoblinEra.RETRO_2006);
		assertNotSame(RetroNpcMapping.GOBLIN_DEFAULT, d);
		assertArrayEquals(new int[]{5536, 5539, 5544, 5547}, d.getRetroModelIds());
	}

	@Test
	public void testHobgoblinIsDef122InEveryRetroEra()
	{
		RetroNpcData d = RetroNpcMapping.get(0, "Hobgoblin", GoblinEra.RETRO_2006);
		assertNotNull(d);
		assertEquals(RetroNpcCategory.GOBLINS, d.getCategory());
		assertArrayEquals(new int[]{2994}, d.getRetroModelIds());
		assertEquals(128, d.getScaleXZ());
		assertEquals(AnimationID.HOBGOBLIN_READY, d.getIdleAnimationId());
		assertEquals(AnimationID.HOBGOBLIN_WALK, d.getWalkAnimationId());
		assertFalse(d.hasChathead());

		RetroNpcData d2005 = RetroNpcMapping.get(0, "Hobgoblin", GoblinEra.RETRO_2005);
		assertNotNull(d2005);
		assertEquals(RetroNpcCategory.GOBLINS, d2005.getCategory());
		assertArrayEquals(new int[]{2994}, d2005.getRetroModelIds());
		assertEquals(d2005.getAttackAnimationId(), d.getAttackAnimationId());
		assertEquals(d2005.getDefendAnimationId(), d.getDefendAnimationId());
		assertEquals(d2005.getDeathAnimationId(), d.getDeathAnimationId());
		for (int anim : RetroNpcMapping.GOBLIN_MODERN_ATTACKS)
		{
			assertEquals("attack " + anim, d2005.isAttackAnimation(anim), d.isAttackAnimation(anim));
		}
		for (int anim : RetroNpcMapping.GOBLIN_MODERN_DEFENDS)
		{
			assertEquals("defend " + anim, d2005.isDefendAnimation(anim), d.isDefendAnimation(anim));
		}
		for (int anim : RetroNpcMapping.GOBLIN_MODERN_DEATHS)
		{
			assertEquals("death " + anim, d2005.isDeathAnimation(anim), d.isDeathAnimation(anim));
		}

		assertNull(RetroNpcMapping.get(0, "Hobgoblin", GoblinEra.MODERN));
	}
}
