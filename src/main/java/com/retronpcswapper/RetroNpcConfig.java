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

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;

@ConfigGroup(RetroNpcConfig.GROUP)
public interface RetroNpcConfig extends Config
{
	String GROUP = "retronpcswapper";

	/**
	 * Retired in favor of {@link #swapGiants()}, which covers the whole family rather than one
	 * member of it. Kept only so a saved value can be carried across; nothing reads it as a setting.
	 */
	String LEGACY_HILL_GIANTS = "swapHillGiants";

	String GOBLIN_ERA = "goblinEra";

	/**
	 * Retired in favor of {@link #goblinEra()}; kept only so a saved value can be carried across.
	 */
	String LEGACY_SWAP_GOBLINS = "swapGoblins";

	String VARROCK_MODE = "varrockMode";

	/** Retired when the toggle was split into {@link #swapSmallSpiders()} and {@link #swapGiantSpiders()}. */
	String LEGACY_SWAP_SPIDERS = "swapSpiders";

	/**
	 * {@link #SWAP_GIANTS} is written by the migration as well as the user; the other two are named
	 * alongside it for consistency.
	 */
	String SWAP_DRAGONS = "swapDragons";
	String SWAP_DEMONS = "swapDemons";
	String SWAP_GIANTS = "swapGiants";

	/** Written by the migration as well as the user. */
	String SWAP_SMALL_SPIDERS = "swapSmallSpiders";
	String SWAP_GIANT_SPIDERS = "swapGiantSpiders";

	/** Also written programmatically, so the key is named rather than repeated as a literal. */
	String OVERRIDE_INTERACT_HIGHLIGHT = "overrideInteractHighlight";

	String USE_INJECTION_PIPELINE = "useInjectionPipeline";

	String INCREASE_CHICKEN_SIZE = "increaseChickenSize";
	String SMOOTH_RETRO_ANIMATIONS = "smoothRetroAnimations";

	String SHOW_UPDATE_NOTES = "showUpdateNotes";

	/**
	 * Read-only notice for users, not a setting.
	 */
	@ConfigItem(
		keyName = "gpuRequiredNotice",
		name = "<html><body style='width:170px'>This plugin requires the <b>GPU</b>, <b>GPU (experimental)</b>, <b>117 HD</b>"
			+ " or <b>Region Locker GPU</b> plugin to be enabled. Models are swapped as the scene is"
			+ " drawn, so nothing changes while none of them is rendering, or while 117 HD's"
			+ " <b>Legacy renderer</b> option is on.</body></html>",
		description = "Retro models are substituted while the GPU, GPU (experimental), 117 HD or Region Locker GPU plugin renders the scene, so one must be enabled.",
		position = 0
	)
	default void gpuRequiredNotice()
	{
	}

	@ConfigItem(
		keyName = USE_INJECTION_PIPELINE,
		name = "Use Converted 2005 Assets",
		description = "<html><body style='width:170px'>Draw swapped NPCs through geometry this "
			+ "plugin owns rather than handing the client's own model to the renderer.<br><br>"
			+ "This is what restores meshes and animation that no longer exist anywhere in the live "
			+ "game cache. Turn it off and only Chickens, Goblins (not cave goblins), Skeletons, Zombies, Hill Giants, "
			+ "Ghosts, Hellhounds, Giant Rats, Spiders, Bears, Mummies, Terrorbirds, Wolves, Werewolves, Dark Beasts, Bats, Oomlie Birds, Penguins, Goats, Rams, Fishing Spots, "
			+ "and small Scorpions will swap to their retro assets. "
            + "Hill Giants will wear a Jogre head.</body></html>",
		position = 1
	)
	default boolean useInjectionPipeline()
	{
		return true;
	}

	@ConfigSection(
		name = "NPC Toggles",
		description = "Retro models and animations, one toggle per NPC family",
		position = 2,
		closedByDefault = false
	)
	String npcTogglesSection = "npcTogglesSection";

	@ConfigItem(
		keyName = "swapChickens",
		name = "Chickens",
		description = "Swap modern Chicken models and animations to their 2004/2005 retro variants, "
			+ "and the Swordchick to its early 2007 model.",
		section = npcTogglesSection,
		position = 1
	)
	default boolean swapChickens()
	{
		return true;
	}

	@ConfigItem(
		keyName = GOBLIN_ERA,
		name = "Goblins",
		description = "Modern: leave goblins alone. 2004/05: the single 2005 goblin model. 2006: the variant goblins added in 2006. Covers the Goblin Village generals and Grubfoot. "
			+ "The Lost Tribe cave goblins take their 2005 look in both eras, and need Use Converted 2005 Assets.",
		section = npcTogglesSection,
		position = 2
	)
	default GoblinEra goblinEra()
	{
		return GoblinEra.RETRO_2005;
	}

	@ConfigItem(
		keyName = "swapSkeletons",
		name = "Skeletons",
		description = "Swap modern Skeleton models and animations to their 2004/2005 retro variants. Skeleton mages also require the injection pipeline.",
		section = npcTogglesSection,
		position = 3
	)
	default boolean swapSkeletons()
	{
		return true;
	}

	@ConfigItem(
		keyName = "swapZombies",
		name = "Zombies",
		description = "Swap modern Zombie models and animations to their 2004/2005 retro variants.",
		section = npcTogglesSection,
		position = 4
	)
	default boolean swapZombies()
	{
		return true;
	}

	@ConfigItem(
		keyName = SWAP_GIANTS,
		name = "Giants",
		description = "<html><body style='width:170px'>Swap modern Hill, Fire, Ice and Moss Giant "
			+ "models and animations to their 2004/2005 retro variants.<br><br>Note: Fire, Ice, "
			+ "and Moss Giants need <b>Use Converted 2005 Assets</b>, which is on by default."
			+ "</body></html>",
		section = npcTogglesSection,
		position = 5
	)
	default boolean swapGiants()
	{
		return true;
	}

	@ConfigItem(
		keyName = "swapGhosts",
		name = "Ghosts",
		description = "Swap modern Ghost models and animations to their 2004/2005 retro variants.",
		section = npcTogglesSection,
		position = 6
	)
	default boolean swapGhosts()
	{
		return true;
	}

	@ConfigItem(
		keyName = SWAP_DRAGONS,
		name = "Dragons",
		description = "<html><body style='width:170px'>Swap modern Dragon models and animations - "
			+ "adult and baby - to their 2004/2005 retro variants.<br><br>Needs <b>Use Converted "
			+ "2005 Assets</b>, which is on by default.</body></html>",
		section = npcTogglesSection,
		position = 7
	)
	default boolean swapDragons()
	{
		return true;
	}

	@ConfigItem(
		keyName = SWAP_DEMONS,
		name = "Demons",
		description = "<html><body style='width:170px'>Swap modern Lesser, Greater and Black Demon, "
			+ "Jungle Demon and Agrith Naar models and animations to their 2004/2005 retro variants."
			+ "<br><br>Needs <b>Use "
			+ "Converted 2005 Assets</b>, which is on by default.</body></html>",
		section = npcTogglesSection,
		position = 8
	)
	default boolean swapDemons()
	{
		return true;
	}

	@ConfigItem(
		keyName = "swapImps",
		name = "Imps",
		description = "<html><body style='width:170px'>Swap modern Imp models and animations to "
			+ "their 2004/2005 retro variants.<br><br>Needs <b>Use Converted 2005 Assets</b>, "
			+ "which is on by default.</body></html>",
		section = npcTogglesSection,
		position = 9
	)
	default boolean swapImps()
	{
		return true;
	}

	@ConfigItem(
		keyName = "swapCyclops",
		name = "Cyclopes",
		description = "<html><body style='width:170px'>Swap modern cyclopes with their 2005 retro variant."
			+ "<br><br>Needs <b>Use Converted 2005 Assets</b>, which is on by default.</body></html>",
		section = npcTogglesSection,
		position = 10
	)
	default boolean swapCyclops()
	{
		return true;
	}

	@ConfigItem(
		keyName = "swapGuards",
		name = "Guards",
		description = "<html><body style='width:170px'>Swap modern Guards with their 2004/2005 retro "
			+ "variants. <br><br>Needs <b>Use Converted 2005 Assets</b>, which is on by default."
			+ "</body></html>",
		section = npcTogglesSection,
		position = 11
	)
	default boolean swapGuards()
	{
		return true;
	}

	@ConfigItem(
		keyName = "swapCows",
		name = "Cows",
		description = "<html><body style='width:170px'>Swap modern Cow models and animations to "
			+ "their 2004/2005 retro variants, and the Unicow to its early 2007 model.<br><br>Cows need "
			+ "<b>Use Converted 2005 Assets</b>, which is on by default.</body></html>",
		section = npcTogglesSection,
		position = 12
	)
	default boolean swapCows()
	{
		return true;
	}

	@ConfigItem(
		keyName = "swapHellhounds",
		name = "Hellhounds",
		description = "Swap modern Hellhound models and animations to their 2004/2005 retro variants.",
		section = npcTogglesSection,
		position = 13
	)
	default boolean swapHellhounds()
	{
		return true;
	}

	@ConfigItem(
		keyName = "swapGiantRats",
		name = "Giant Rats",
		description = "Swap modern Giant Rat models and animations to their 2004/2005 retro variants.",
		section = npcTogglesSection,
		position = 14
	)
	default boolean swapGiantRats()
	{
		return true;
	}

	@ConfigItem(
		keyName = "swapScorpions",
		name = "Scorpions",
		description = "<html><body style='width:170px'>Swap modern Scorpion models and animations to "
			+ "their 2004/2005 retro variants.<br><br>The large scorpions need <b>Use Converted 2005 " +
				"Assets</b>, which is on by default. Pit Scorpions swap either way.</body></html>",
		section = npcTogglesSection,
		position = 15
	)
	default boolean swapScorpions()
	{
		return true;
	}

	@ConfigItem(
		keyName = SWAP_GIANT_SPIDERS,
		name = "Giant Spiders",
		description = "<html><body style='width:170px'>Swap modern Giant, Shadow, Blessed, Deadly red, "
			+ "Jungle, Ice, Poison and Giant crypt spider models and animations to their 2004/2005 "
			+ "retro variants.</body></html>",
		section = npcTogglesSection,
		position = 16
	)
	default boolean swapGiantSpiders()
	{
		return true;
	}

	@ConfigItem(
		keyName = SWAP_SMALL_SPIDERS,
		name = "Small Spiders",
		description = "Swap modern small Spider and Crypt spider models and animations to their "
			+ "2004/2005 retro variants.",
		section = npcTogglesSection,
		position = 17
	)
	default boolean swapSmallSpiders()
	{
		return true;
	}

	@ConfigItem(
		keyName = "swapElves",
		name = "Elves",
		description = "<html><body style='width:170px'>Swap modern Elf models and animations to their "
			+ "2004/2005 retro variants.<br><br>Needs <b>Use Converted 2005 Assets</b>, which is on by "
			+ "default. </body></html>",
		section = npcTogglesSection,
		position = 18
	)
	default boolean swapElves()
	{
		return true;
	}

	@ConfigItem(
		keyName = "swapBears",
		name = "Bears",
		description = "Swap modern Bear models and animations to their 2004/2005 retro variants.",
		section = npcTogglesSection,
		position = 19
	)
	default boolean swapBears()
	{
		return true;
	}

	@ConfigItem(
		keyName = "swapKalphites",
		name = "Kalphites",
		description = "<html><body style='width:170px'>Swap the modern Kalphite Queen, Guardians, "
			+ "Soldiers, Workers and Larvae to their 2004/2005 retro models and animations.<br><br>Needs "
			+ "<b>Use Converted 2005 Assets</b>, which is on by default.</body></html>",
		section = npcTogglesSection,
		position = 20
	)
	default boolean swapKalphites()
	{
		return true;
	}

	@ConfigItem(
		keyName = "swapRoundTable",
		name = "Knights of the Round Table",
		description = "<html><body style='width:170px'>Swap King Arthur and his knights, Merlin, Morgan "
			+ "Le Faye, and other Camelot-related NPCs to their 2004/2005 retro models and animations."
			+  "<br><br>Needs <b>Use Converted 2005 Assets</b>, which is on by default.</body></html>",
		section = npcTogglesSection,
		position = 21
	)
	default boolean swapRoundTable()
	{
		return true;
	}

	@ConfigItem(
		keyName = "swapVarrockNpcs",
		name = "Varrock NPCs",
		description = "<html><body style='width:170px'>Swap Gypsy Aris, Romeo, Sir Prysin, King Roald, "
			+ "the muggers, the tramps and Zaff to their 2004/2005 retro models and animations.<br><br>Needs "
			+ "<b>Use Converted 2005 Assets</b>, which is on by default.</body></html>",
		section = npcTogglesSection,
		position = 22
	)
	default boolean swapVarrockNpcs()
	{
		return true;
	}

	@ConfigItem(
		keyName = "swapBarbarians",
		name = "Barbarians",
		description = "<html><body style='width:170px'>Swap Barbarian Village's barbarians, and the Blue "
			+ "Moon Inn's barbarian to their 2004/2005 retro models and animations.<br><br>Needs <b>Use "
			+ "Converted 2005 Assets</b>, which is on by default.</body></html>",
		section = npcTogglesSection,
		position = 22
	)
	default boolean swapBarbarians()
	{
		return true;
	}

	@ConfigItem(
		keyName = "swapSheep",
		name = "Sheep",
		description = "<html><body style='width:170px'>Swap sheep, golden sheep and the dyed and plague "
			+ "sheep to their 2004/2005 retro models and animations, and rams and The Thing to their 2006 models.<br><br>"
			+ "Needs <b>Use Converted 2005 Assets</b>, which is on by default.</body></html>",
		section = npcTogglesSection,
		position = 23
	)
	default boolean swapSheep()
	{
		return true;
	}

	@ConfigItem(
		keyName = "swapUnicorns",
		name = "Unicorns",
		description = "<html><body style='width:170px'>Swap unicorns, black unicorns and their foals to "
			+ "their 2004/2005 retro models and animations.<br><br>"
			+ "Needs <b>Use Converted 2005 Assets</b>, which is on by default.</body></html>",
		section = npcTogglesSection,
		position = 24
	)
	default boolean swapUnicorns()
	{
		return true;
	}

	@ConfigItem(
		keyName = "swapMiscBirds",
		name = "Misc Birds",
		description = "<html><body style='width:170px'>Swap the Entrana firebird, Desert Phoenix, ducks, "
			+ "gulls, seagulls, crows and jungle birds to their 2004/2005 retro models and animations, and "
			+ "the Hunter birds to their 2006 ones.<br><br>"
			+ "Ducks need <b>Use Converted 2005 Assets</b>, which is on by default.</body></html>",
		section = npcTogglesSection,
		position = 25
	)
	default boolean swapMiscBirds()
	{
		return true;
	}

	@ConfigItem(
		keyName = "swapTerrorbirds",
		name = "Terrorbirds",
		description = "<html><body style='width:170px'>Swap terrorbirds and mounted terrorbird gnomes "
			+ "to their 2004/2005 retro models and animations</body></html>",
		section = npcTogglesSection,
		position = 26
	)
	default boolean swapTerrorbirds()
	{
		return true;
	}

	@ConfigItem(
		keyName = "swapWolves",
		name = "Wolves",
		description = "<html><body style='width:170px'>Swap wolves, dogs, jackals and foxes "
			+ "to their 2004/2005 retro models and animations</body></html>",
		section = npcTogglesSection,
		position = 27
	)
	default boolean swapWolves()
	{
		return true;
	}

	@ConfigItem(
		keyName = "werewolfMode",
		name = "Werewolves",
		description = "<html><body style='width:170px'>Swap Canifis' werewolves to the 2004/2005 "
			+ "Wolfman and Wolfwoman, and with <b>All</b> its citizens to their 2004/2005 human "
			+ "forms as well</body></html>",
		section = npcTogglesSection,
		position = 28
	)
	default WerewolfMode werewolfMode()
	{
		return WerewolfMode.ALL;
	}

	@ConfigItem(
		keyName = "frostDragons",
		name = "Frost Dragons",
		description = "<html><body style='width:170px'>Draw Frost dragons as a 2005 metal dragon made of "
			+ "ice.<br><br>Variant 1: the blue ice of the Ice Queen's guard. Variant 2: the pale ice of "
			+ "the Ice warrior. Modern: leave them alone.<br><br>Needs <b>Use Converted 2005 Assets</b>, "
			+ "which is on by default.</body></html>",
		section = npcTogglesSection,
		position = 29
	)
	default FrostDragonLook frostDragons()
	{
		return FrostDragonLook.VARIANT_1;
	}

	@ConfigItem(
		keyName = "swapLavaDragons",
		name = "Lava Dragons",
		description = "<html><body style='width:170px'>Draw Lava dragons as a 2005 black dragon with lava "
			+ "under its wings and on its claws and horns.<br><br>They live in the Wilderness, so this only shows with <b>Disable "
			+ "in Wilderness</b> unticked. Needs <b>Use Converted 2005 Assets</b>, which is on by "
			+ "default.</body></html>",
		section = npcTogglesSection,
		position = 30
	)
	default boolean swapLavaDragons()
	{
		return true;
	}

	@ConfigItem(
			keyName = "swapMummies",
			name = "Mummies",
			description = "<html><body style='width:170px'>Swap the Desert Treasure, Icthlarin's Little Helper "
					+ "and Pyramid Plunder mummies, burning mummies, mummy ashes and the Guardian mummy to their "
					+ "2006 models and animations.<br><br>A mummy climbing out of its sarcophagus needs <b>Use "
					+ "Converted 2005 Assets</b>, which is on by default.</body></html>",
			section = npcTogglesSection,
			position = 31
	)
	default boolean swapMummies()
	{
		return true;
	}

	@ConfigItem(
		keyName = "swapChompyBirds",
		name = "Chompy Birds",
		description = "<html><body style='width:170px'>Swap chompy birds and their chicks to their 2005 "
			+ "retro models and animations, jubbly birds to their December 2006 model, and the Jubster to "
			+ "its early 2007 model.<br><br>"
			+ "Chompy and jubbly birds need <b>Use Converted 2005 Assets</b>, which is on by default.</body></html>",
		section = npcTogglesSection,
		position = 32
	)
	default boolean swapChompyBirds()
	{
		return true;
	}

	@ConfigItem(
		keyName = "swapDarkWizards",
		name = "Dark Wizards",
		description = "<html><body style='width:170px'>Swap dark wizards, Invrigar the Necromancer and "
			+ "Melzar the Mad to their 2004/2005 retro models and animations.<br><br>Needs <b>Use "
			+ "Converted 2005 Assets</b>, which is on by default.</body></html>",
		section = npcTogglesSection,
		position = 33
	)
	default boolean swapDarkWizards()
	{
		return true;
	}

	@ConfigItem(
		keyName = "swapCaveBugs",
		name = "Cave Bugs",
		description = "<html><body style='width:170px'>Swap cave bugs to their 2005 retro model and "
			+ "animations.<br><br>Needs <b>Use Converted 2005 Assets</b>, which is on by default.</body></html>",
		section = npcTogglesSection,
		position = 34
	)
	default boolean swapCaveBugs()
	{
		return true;
	}

	@ConfigItem(
		keyName = "swapDarkBeasts",
		name = "Dark Beasts",
		description = "<html><body style='width:170px'>Swap Dark Beasts to their 2005 retro model and "
			+ "animations. Night Beasts and the Crystalline and Corrupted Dark Beasts are drawn as "
			+ "recolored 2005 Dark Beasts</body></html>",
		section = npcTogglesSection,
		position = 35
	)
	default boolean swapDarkBeasts()
	{
		return true;
	}

	@ConfigItem(
		keyName = "swapBats",
		name = "Bats",
		description = "<html><body style='width:170px'>Swap Bats, Giant Bats, and Death Wings to their "
			+ "2004/2005 retro models and animations, the Albino Bat to its 2006 model, and the Gauntlet's "
			+ "bats to a recolored giant bat</body></html>",
		section = npcTogglesSection,
		position = 36
	)
	default boolean swapBats()
	{
		return true;
	}

	@ConfigItem(
		keyName = "swapOomlieBirds",
		name = "Oomlie Bird",
		description = "<html><body style='width:170px'>Swap the Oomlie bird "
			+ "to its 2004/2005 retro model and animations</body></html>",
		section = npcTogglesSection,
		position = 37
	)
	default boolean swapOomlieBirds()
	{
		return true;
	}

	@ConfigItem(
		keyName = "swapPenguins",
		name = "Penguins",
		description = "<html><body style='width:170px'>Swap the Penguin to its 2004/2005 retro model "
			+ "and animations, and the Macaroni Penguin to its 2006 model</body></html>",
		section = npcTogglesSection,
		position = 38
	)
	default boolean swapPenguins()
	{
		return true;
	}

	@ConfigItem(
		keyName = "swapSkavids",
		name = "Skavids",
		description = "<html><body style='width:170px'>Swap the Skavids of the Skavid caves "
			+ "to their 2004/2005 retro model and animations.<br><br>Needs <b>Use Converted 2005 Assets</b>, "
			+ "which is on by default.</body></html>",
		section = npcTogglesSection,
		position = 39
	)
	default boolean swapSkavids()
	{
		return true;
	}

	@ConfigItem(
		keyName = "swapGoats",
		name = "Goats",
		description = "<html><body style='width:170px'>Swap Mountain Goats to their 2005 retro model "
			+ "and animations, and the Wyrmscraig Goat to a recolored 2005 goat</body></html>",
		section = npcTogglesSection,
		position = 40
	)
	default boolean swapGoats()
	{
		return true;
	}

	@ConfigItem(
			keyName = "swapChatheads",
			name = "Chatheads",
			description = "<html><body style='width:170px'>Show a swapped NPC's 2004/2005 dialogue head in "
					+ "place of its modern one, where its 2005 definition had one: Elves, Elena, the Knights "
					+ "of the Round Table, Varrock NPCs, barbarians, Goblin Village goblins, cave goblins, guards, and "
					+ "others.<br><br>Follows each NPC's own toggle, and needs <b>Use Converted 2005 Assets</b>, "
					+ "which is on by default.</body></html>",
			section = npcTogglesSection,
			position = 41
	)
	default boolean swapChatheads()
	{
		return true;
	}

	@ConfigSection(
		name = "Safety",
		description = "Safety settings to disable NPC swapping in dangerous areas or worlds",
		position = 3,
		closedByDefault = true
	)
	String safetySection = "safetySection";

	@ConfigItem(
		keyName = "disablePvpWorld",
		name = "Disable on PvP worlds",
		description = "Disable retro NPC, item and scenery swapping when on a PvP world.",
		section = safetySection,
		position = 1
	)
	default boolean disablePvpWorld()
	{
		return true;
	}

	@ConfigItem(
		keyName = "disableWilderness",
		name = "Disable in Wilderness",
		description = "Disable retro NPC, item and scenery swapping while in the Wilderness.",
		section = safetySection,
		position = 2
	)
	default boolean disableWilderness()
	{
		return true;
	}

	@ConfigSection(
		name = "Compatibility",
		description = "Settings for working alongside other plugins and accessibility",
		position = 4,
		closedByDefault = true
	)
	String compatibilitySection = "compatibilitySection";

	@ConfigItem(
		keyName = OVERRIDE_INTERACT_HIGHLIGHT,
		name = "Fix Interact Highlight outlines",
		description = "<html><body style='width:170px'>Draw the Interact Highlight plugin's NPC "
			+ "and object outlines around the retro model instead of the modern one.<br><br>While "
			+ "this is on and models are being swapped, Interact Highlight's own <b>Show on hover</b> "
			+ "and <b>Show on interact</b> for NPCs and objects are turned off and this plugin draws "
			+ "those outlines in their place, using that plugin's own colors and border settings. "
			+ "They are turned back on when this plugin stops.</body></html>",
		section = compatibilitySection,
		position = 1
	)
	default boolean overrideInteractHighlight()
	{
		return false;
	}

	@ConfigItem(
		keyName = INCREASE_CHICKEN_SIZE,
		name = "Increase Chicken Size",
		description = "<html><body style='width:170px'>Enlarge the retro chickens to match the size "
			+ "of the modern ones.<br><br>Turn this off to draw chickens, roosters and oomlie birds at their "
			+ "original 2005 size, which is noticeably smaller.</body></html>",
		section = compatibilitySection,
		position = 2
	)
	default boolean increaseChickenSize()
	{
		return true;
	}

	@ConfigItem(
		keyName = SMOOTH_RETRO_ANIMATIONS,
		name = "Smooth retro animations",
		description = "<html><body style='width:170px'>Blend retro models between animation frames, as "
			+ "the <b>Animation Smoothing</b> plugin does for everything else.<br><br>Only has an effect "
			+ "while that plugin is on.</body></html>",
		section = compatibilitySection,
		position = 3
	)
	default boolean smoothRetroAnimations()
	{
		return true;
	}

	@ConfigSection(
		name = "Items",
		description = "Retro item models",
		position = 5,
		closedByDefault = false
	)
	String itemsSection = "itemsSection";

	@ConfigItem(
		keyName = "swapAntiDragonShield",
		name = "Anti-dragon shield",
		description = "<html><body style='width:170px'>Restore the 2004-2007 anti-dragon shield: its "
			+ "inventory icon, the model on the ground, and the shield worn by players.<br><br>The "
			+ "icon swaps on any renderer. The worn shield needs the <b>GPU</b>, <b>GPU (experimental)</b>, <b>117 HD</b> "
			+ "or <b>Region Locker GPU</b> plugin.</body></html>",
		section = itemsSection,
		position = 1
	)
	default boolean swapAntiDragonShield()
	{
		return true;
	}

	@ConfigSection(
		name = "Scenery",
		description = "Retro scenery models",
		position = 6,
		closedByDefault = false
	)
	String scenerySection = "scenerySection";

	@ConfigItem(
		keyName = "swapMysticalWallCharts",
		name = "Mystical wall charts",
		description = "Restore the pre-2006 pentagram wall charts in place of Magical symbols.",
		section = scenerySection,
		position = 1
	)
	default boolean swapMysticalWallCharts()
	{
		return true;
	}

	@ConfigItem(
		keyName = "swapWells",
		name = "Wells",
		description = "Restore the 2005 wells.",
		section = scenerySection,
		position = 2
	)
	default boolean swapWells()
	{
		return true;
	}

	@ConfigItem(
		keyName = "swapWardrobes",
		name = "Wardrobes",
		description = "Restore the 2005 Draynor Manor wardrobes.",
		section = scenerySection,
		position = 3
	)
	default boolean swapWardrobes()
	{
		return true;
	}

	@ConfigItem(
		keyName = "swapTrees",
		name = "Trees",
		description = "Restore the 2005 oak and magic trees.",
		section = scenerySection,
		position = 4
	)
	default boolean swapTrees()
	{
		return true;
	}

	@ConfigItem(
		keyName = "swapPicnicBenches",
		name = "Picnic benches",
		description = "Restore the 2005 picnic bench.",
		section = scenerySection,
		position = 5
	)
	default boolean swapPicnicBenches()
	{
		return true;
	}

	@ConfigItem(
		keyName = "swapDairyCows",
		name = "Dairy cows",
		description = "Restore the 2005 dairy cow.",
		section = scenerySection,
		position = 6
	)
	default boolean swapDairyCows()
	{
		return true;
	}

	@ConfigItem(
		keyName = "swapFishingSpots",
		name = "Fishing Spots",
		description = "Restore the 2004/2005 fishing spot ripple in place of the Sailing-era fishing spots.",
		section = scenerySection,
		position = 7
	)
	default boolean swapFishingSpots()
	{
		return true;
	}

	@ConfigItem(
		keyName = "swapStoneCircle",
		name = "Stone circle",
		description = "Restore the 2005 stone circle south of Varrock.",
		section = scenerySection,
		position = 8
	)
	default boolean swapStoneCircle()
	{
		return true;
	}

	@ConfigItem(
		keyName = VARROCK_MODE,
		name = "Varrock",
		description = "<html><body style='width:170px'>Draw Varrock with the 2005 brick textures, "
			+ "arrow slits, walkways, shields, banners, roof materials and Gypsy Aris' tent colours, "
			+ "and with <b>All</b> its 2005 windows and the 2005 tent as well. Redraws every wall in the city; may lower frame rate on slower PCs or at high "
			+ "draw distance.</body></html>",
		section = scenerySection,
		position = 9
	)
	default VarrockMode varrockMode()
	{
		return VarrockMode.MODERN;
	}

	@ConfigItem(
		keyName = "swapFaladorWalls",
		name = "Falador walls",
		description = "EXPERIMENTAL: Draw Falador's walls in the 2005 brick texture. "
			+ "Redraws every wall in the city; may lower frame rate on slower PCs or at high draw distance.",
		section = scenerySection,
		position = 10
	)
	default boolean swapFaladorWalls()
	{
		return false;
	}

	@ConfigSection(
			name = "Misc",
			description = "Plugin-meta settings",
			position = 7,
			closedByDefault = true
	)
	String miscSection = "miscSection";

	@ConfigItem(
			keyName = SHOW_UPDATE_NOTES,
			name = "Show update notes",
			description = "Print a one-line summary in chat the first time you log in after the plugin updates.",
			section = miscSection,
			position = 1
	)
	default boolean showUpdateNotes()
	{
		return true;
	}
}
