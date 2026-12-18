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

import java.util.Arrays;
import java.util.EnumSet;
import java.util.Set;
import java.util.function.Predicate;

/**
 * NPC classification category for Retro NPC Swapper config toggles. Each names the toggle that
 * owns it, where its 2005 geometry comes from, and any {@link Trait}s.
 */
public enum RetroNpcCategory
{
	LESSER_DEMONS(RetroNpcConfig::swapDemons, Geometry.BUNDLE_ONLY, Trait.DEFINITION_RECOLORS),
	GREATER_DEMONS(RetroNpcConfig::swapDemons, Geometry.BUNDLE_ONLY, Trait.DEFINITION_RECOLORS),
	BLACK_DEMONS(RetroNpcConfig::swapDemons, Geometry.BUNDLE_ONLY, Trait.DEFINITION_RECOLORS),
	ADULT_DRAGONS(RetroNpcConfig::swapDragons, Geometry.BUNDLE_ONLY, Trait.DEFINITION_RECOLORS),
	BABY_DRAGONS(RetroNpcConfig::swapDragons, Geometry.BUNDLE_ONLY, Trait.DEFINITION_RECOLORS),
	GOBLINS(config -> config.goblinEra() != GoblinEra.MODERN, Geometry.CACHE),
	// Shares the Goblins dropdown; the same rows in both eras
	CAVE_GOBLINS(config -> config.goblinEra() != GoblinEra.MODERN, Geometry.BUNDLE_ONLY, Trait.ID_ONLY),
	GUARDS(RetroNpcConfig::swapGuards, Geometry.BUNDLE_ONLY, Trait.DEFINITION_RECOLORS, Trait.ID_ONLY),
	IMPS(RetroNpcConfig::swapImps, Geometry.BUNDLE_ONLY),
	SKELETONS(RetroNpcConfig::swapSkeletons, Geometry.CACHE),
	// Shares the Skeletons toggle
	SKELETON_MAGES(RetroNpcConfig::swapSkeletons, Geometry.BUNDLE_ONLY, Trait.DEFINITION_RECOLORS),
	ZOMBIES(RetroNpcConfig::swapZombies, Geometry.CACHE),
	GHOSTS(RetroNpcConfig::swapGhosts, Geometry.CACHE),
	HILL_GIANTS(RetroNpcConfig::swapGiants, Geometry.BUNDLE_PREFERRED),
	FIRE_GIANTS(RetroNpcConfig::swapGiants, Geometry.BUNDLE_ONLY, Trait.DEFINITION_RECOLORS),
	ICE_GIANTS(RetroNpcConfig::swapGiants, Geometry.BUNDLE_ONLY, Trait.DEFINITION_RECOLORS),
	MOSS_GIANTS(RetroNpcConfig::swapGiants, Geometry.BUNDLE_ONLY, Trait.DEFINITION_RECOLORS),
	CYCLOPS(RetroNpcConfig::swapCyclops, Geometry.BUNDLE_ONLY),
	CHICKENS(RetroNpcConfig::swapChickens, Geometry.CACHE, Trait.DEFINITION_RECOLORS),
	COWS(RetroNpcConfig::swapCows, Geometry.BUNDLE_ONLY),
	// Shares the Cows toggle; the Mar-2007 Unicow survives in live on the later cow rig
	UNICOWS(RetroNpcConfig::swapCows, Geometry.CACHE, Trait.ID_ONLY),
	HELLHOUNDS(RetroNpcConfig::swapHellhounds, Geometry.CACHE),
	GIANT_RATS(RetroNpcConfig::swapGiantRats, Geometry.CACHE),
	SCORPIONS(RetroNpcConfig::swapScorpions, Geometry.BUNDLE_ONLY),
	// Shares the Scorpions toggle
	SMALL_SCORPIONS(RetroNpcConfig::swapScorpions, Geometry.CACHE),
	ELVES(RetroNpcConfig::swapElves, Geometry.BUNDLE_ONLY, Trait.ID_ONLY),
	SMALL_SPIDERS(RetroNpcConfig::swapSmallSpiders, Geometry.CACHE),
	GIANT_SPIDERS(RetroNpcConfig::swapGiantSpiders, Geometry.CACHE),
	BEARS(RetroNpcConfig::swapBears, Geometry.CACHE),
	KALPHITES(RetroNpcConfig::swapKalphites, Geometry.BUNDLE_ONLY),
	ROUND_TABLE(RetroNpcConfig::swapRoundTable, Geometry.BUNDLE_ONLY, Trait.ID_ONLY),
	VARROCK(RetroNpcConfig::swapVarrockNpcs, Geometry.BUNDLE_ONLY, Trait.ID_ONLY),
	BARBARIANS(RetroNpcConfig::swapBarbarians, Geometry.BUNDLE_ONLY, Trait.ID_ONLY),
	SHEEP(RetroNpcConfig::swapSheep, Geometry.BUNDLE_ONLY, Trait.ID_ONLY),
	// Shares the Sheep toggle; the Sep-2006 ram survives in live
	RAMS(RetroNpcConfig::swapSheep, Geometry.CACHE, Trait.ID_ONLY),
	UNICORNS(RetroNpcConfig::swapUnicorns, Geometry.BUNDLE_ONLY, Trait.ID_ONLY),
	// Shares the Unicorns toggle
	ANGRY_UNICORNS(RetroNpcConfig::swapUnicorns, Geometry.CACHE, Trait.ID_ONLY),
	MISC_BIRDS(RetroNpcConfig::swapMiscBirds, Geometry.CACHE, Trait.ID_ONLY),
	// Shares the Misc Birds toggle
	MISC_BIRD_DUCKS(RetroNpcConfig::swapMiscBirds, Geometry.BUNDLE_ONLY, Trait.ID_ONLY),
	CHOMPY_BIRDS(RetroNpcConfig::swapChompyBirds, Geometry.BUNDLE_ONLY, Trait.ID_ONLY),
	// Shares the Chompy Birds toggle; the Mar-2007 Jubster survives in live
	JUBSTERS(RetroNpcConfig::swapChompyBirds, Geometry.CACHE, Trait.ID_ONLY),
	FISHING_SPOTS(RetroNpcConfig::swapFishingSpots, Geometry.CACHE),
	TERRORBIRDS(RetroNpcConfig::swapTerrorbirds, Geometry.CACHE, Trait.ID_ONLY),
	WOLVES(RetroNpcConfig::swapWolves, Geometry.CACHE, Trait.ID_ONLY),
	// Shares the Wolves toggle; the bundle binds the dog mesh as the death animation was off by one vertex
	DOGS(RetroNpcConfig::swapWolves, Geometry.BUNDLE_PREFERRED, Trait.ID_ONLY),
	WEREWOLVES(config -> config.werewolfMode() != WerewolfMode.MODERN, Geometry.CACHE, Trait.ID_ONLY),
	// Shares the Werewolves dropdown; the human forms, under All alone
	CANIFIS_CITIZENS(config -> config.werewolfMode() == WerewolfMode.ALL, Geometry.BUNDLE_ONLY, Trait.ID_ONLY),
	FROST_DRAGONS(config -> config.frostDragons() != FrostDragonLook.MODERN, Geometry.BUNDLE_ONLY, Trait.ID_ONLY),
	LAVA_DRAGONS(RetroNpcConfig::swapLavaDragons, Geometry.BUNDLE_ONLY, Trait.ID_ONLY),
	// The plain mummies: only the bundle holds their 2006 emerge
	MUMMIES(RetroNpcConfig::swapMummies, Geometry.BUNDLE_PREFERRED, Trait.ID_ONLY),
	// Shares the Mummies toggle: on fire, ashes and the Guardian
	OTHER_MUMMIES(RetroNpcConfig::swapMummies, Geometry.CACHE, Trait.ID_ONLY),
	DARK_WIZARDS(RetroNpcConfig::swapDarkWizards, Geometry.BUNDLE_ONLY, Trait.ID_ONLY),
	CAVE_BUGS(RetroNpcConfig::swapCaveBugs, Geometry.BUNDLE_ONLY, Trait.ID_ONLY),
	// The bundle holds the 2005 cuts of the Temple guardian clips the cache path plays whole
	DARK_BEASTS(RetroNpcConfig::swapDarkBeasts, Geometry.BUNDLE_PREFERRED, Trait.ID_ONLY),
	BATS(RetroNpcConfig::swapBats, Geometry.CACHE, Trait.ID_ONLY),
	// Shares the Bats toggle; live 3782 gained a shadow and lost its pivot
	SMALL_BATS(RetroNpcConfig::swapBats, Geometry.BUNDLE_PREFERRED, Trait.ID_ONLY),
	OOMLIE_BIRDS(RetroNpcConfig::swapOomlieBirds, Geometry.CACHE, Trait.ID_ONLY),
	// The death and block clips were edited by Sep-2006
	PENGUINS(RetroNpcConfig::swapPenguins, Geometry.BUNDLE_PREFERRED, Trait.ID_ONLY),
	// Shares the Penguins toggle; the Sep-2006 Macaroni Penguin survives in live
	MACARONI_PENGUINS(RetroNpcConfig::swapPenguins, Geometry.CACHE, Trait.ID_ONLY),
	// Live moved the clips to the Dec-2006 skavid's rig
	SKAVIDS(RetroNpcConfig::swapSkavids, Geometry.BUNDLE_ONLY, Trait.ID_ONLY),
	// Live holds the kit and the sheep clips as Nov-2005 left them
	GOATS(RetroNpcConfig::swapGoats, Geometry.CACHE, Trait.ID_ONLY, Trait.POSE_RESET);

	/** Where a category's 2005 geometry and clips come from. */
	enum Geometry
	{
		/** The live cache still holds them. */
		CACHE,
		/** The live cache can draw it, the bundle draws it better. */
		BUNDLE_PREFERRED,
		/** Only the bundle: the live ids hold unrelated or re-rigged assets. */
		BUNDLE_ONLY
	}

	enum Trait
	{
		/** One mesh serves several NPCs, told apart by their 2005 definition's recolor pairs. */
		DEFINITION_RECOLORS,
		/** Matched by registered id only, never by name. */
		ID_ONLY,
		/** The game puts its stance back on the modern clips without an event. */
		POSE_RESET
	}

	private final Predicate<RetroNpcConfig> toggle;
	private final Geometry geometry;
	private final Set<Trait> traits;

	RetroNpcCategory(Predicate<RetroNpcConfig> toggle, Geometry geometry, Trait... traits)
	{
		this.toggle = toggle;
		this.geometry = geometry;
		this.traits = traits.length == 0 ? EnumSet.noneOf(Trait.class) : EnumSet.copyOf(Arrays.asList(traits));
	}

	/** Whether the config asks for this category, and has the converted assets on if it needs them. */
	public boolean isEnabled(RetroNpcConfig config)
	{
		return toggle.test(config) && (!requiresInjectedGeometry() || config.useInjectionPipeline());
	}

	/** Whether only the bundle can draw it, so there is no cache-backed fallback. */
	public boolean requiresInjectedGeometry()
	{
		return geometry == Geometry.BUNDLE_ONLY;
	}

	/** Whether it is drawn from the bundle when the pipeline is on. */
	public boolean usesInjectedGeometry()
	{
		return geometry != Geometry.CACHE;
	}

	public boolean usesDefinitionRecolors()
	{
		return traits.contains(Trait.DEFINITION_RECOLORS);
	}

	public boolean isIdOnly()
	{
		return traits.contains(Trait.ID_ONLY);
	}

	public boolean resetsPose()
	{
		return traits.contains(Trait.POSE_RESET);
	}
}
