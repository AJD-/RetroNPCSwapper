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

import net.runelite.client.config.ConfigManager;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * Covers the config-key migrations.
 *
 * <p>Worth testing precisely because the failure is silent: renaming a key without carrying its
 * value across does not error, it just resets whatever the user had chosen back to the default, and
 * a toggle that defaults to on would look like nothing happened at all.
 */
public class RetroConfigMigrationTest
{
	private static final String GROUP = RetroNpcConfig.GROUP;

	@Test
	public void testASavedValueReachesTheKeyThatReplacedIt()
	{
		ConfigManager configManager = mock(ConfigManager.class);
		when(configManager.getConfiguration(GROUP, RetroNpcConfig.LEGACY_HILL_GIANTS))
			.thenReturn("false");
		when(configManager.getConfiguration(GROUP, RetroNpcConfig.SWAP_GIANTS)).thenReturn(null);

		RetroConfigMigrations.migrateLegacyToggle(configManager,
			RetroNpcConfig.LEGACY_HILL_GIANTS, true, RetroNpcConfig.SWAP_GIANTS);

		// A user who had turned hill giants off must not find giants back on
		verify(configManager).setConfiguration(GROUP, RetroNpcConfig.SWAP_GIANTS, false);
		verify(configManager).unsetConfiguration(GROUP, RetroNpcConfig.LEGACY_HILL_GIANTS);
	}

	@Test
	public void testOneLegacyKeyCanFeedSeveralNewOnes()
	{
		// Stand-in key names, so the helper is covered apart from any one live migration
		ConfigManager configManager = mock(ConfigManager.class);
		when(configManager.getConfiguration(GROUP, "legacyThing")).thenReturn("true");
		when(configManager.getConfiguration(GROUP, "newA")).thenReturn(null);
		when(configManager.getConfiguration(GROUP, "newB")).thenReturn(null);

		RetroConfigMigrations.migrateLegacyToggle(configManager, "legacyThing", true, "newA", "newB");

		verify(configManager).setConfiguration(GROUP, "newA", true);
		verify(configManager).setConfiguration(GROUP, "newB", true);
		verify(configManager).unsetConfiguration(GROUP, "legacyThing");
	}

	@Test
	public void testTheSavedDefaultDoesNotBlockTheMigration()
	{
		// RuneLite saves swapGiants' default before startUp, so it is set but was never chosen
		ConfigManager configManager = mock(ConfigManager.class);
		when(configManager.getConfiguration(GROUP, RetroNpcConfig.LEGACY_HILL_GIANTS))
			.thenReturn("false");
		when(configManager.getConfiguration(GROUP, RetroNpcConfig.SWAP_GIANTS)).thenReturn("true");

		RetroConfigMigrations.migrateLegacyToggle(configManager,
			RetroNpcConfig.LEGACY_HILL_GIANTS, true, RetroNpcConfig.SWAP_GIANTS);

		verify(configManager).setConfiguration(GROUP, RetroNpcConfig.SWAP_GIANTS, false);
		verify(configManager).unsetConfiguration(GROUP, RetroNpcConfig.LEGACY_HILL_GIANTS);
	}

	@Test
	public void testAChoiceAlreadyMadeOnTheNewKeyIsNotOverwritten()
	{
		ConfigManager configManager = mock(ConfigManager.class);
		when(configManager.getConfiguration(GROUP, RetroNpcConfig.LEGACY_HILL_GIANTS))
			.thenReturn("true");
		// The user has since set the new toggle themselves; "true" would be the saved default
		when(configManager.getConfiguration(GROUP, RetroNpcConfig.SWAP_GIANTS)).thenReturn("false");

		RetroConfigMigrations.migrateLegacyToggle(configManager,
			RetroNpcConfig.LEGACY_HILL_GIANTS, true, RetroNpcConfig.SWAP_GIANTS);

		verify(configManager, never()).setConfiguration(anyString(), anyString(), any());

		// The orphan still goes, so the migration does not keep reconsidering it
		verify(configManager).unsetConfiguration(GROUP, RetroNpcConfig.LEGACY_HILL_GIANTS);
	}

	@Test
	public void testNothingHappensWithoutASavedLegacyValue()
	{
		ConfigManager configManager = mock(ConfigManager.class);
		when(configManager.getConfiguration(GROUP, RetroNpcConfig.LEGACY_HILL_GIANTS))
			.thenReturn(null);

		RetroConfigMigrations.migrateLegacyToggle(configManager,
			RetroNpcConfig.LEGACY_HILL_GIANTS, true, RetroNpcConfig.SWAP_GIANTS);

		// This runs on every start, so the ordinary case has to be inert - it must not write a
		// default over a key the user has never touched, nor unset anything
		verify(configManager).getConfiguration(GROUP, RetroNpcConfig.LEGACY_HILL_GIANTS);
		verifyNoMoreInteractions(configManager);
	}

	@Test
	public void testSpidersOffReachesBothSpiderToggles()
	{
		// Both new keys already hold the default RuneLite saved before startUp
		ConfigManager configManager = mock(ConfigManager.class);
		when(configManager.getConfiguration(GROUP, RetroNpcConfig.LEGACY_SWAP_SPIDERS))
			.thenReturn("false");
		when(configManager.getConfiguration(GROUP, RetroNpcConfig.SWAP_SMALL_SPIDERS)).thenReturn("true");
		when(configManager.getConfiguration(GROUP, RetroNpcConfig.SWAP_GIANT_SPIDERS)).thenReturn("true");

		RetroConfigMigrations.migrateLegacyToggle(configManager, RetroNpcConfig.LEGACY_SWAP_SPIDERS,
			true, RetroNpcConfig.SWAP_SMALL_SPIDERS, RetroNpcConfig.SWAP_GIANT_SPIDERS);

		verify(configManager).setConfiguration(GROUP, RetroNpcConfig.SWAP_SMALL_SPIDERS, false);
		verify(configManager).setConfiguration(GROUP, RetroNpcConfig.SWAP_GIANT_SPIDERS, false);
		verify(configManager).unsetConfiguration(GROUP, RetroNpcConfig.LEGACY_SWAP_SPIDERS);
	}

	@Test
	public void testRunningTwiceIsHarmless()
	{
		ConfigManager configManager = mock(ConfigManager.class);
		when(configManager.getConfiguration(GROUP, RetroNpcConfig.LEGACY_HILL_GIANTS))
			.thenReturn("false", (String) null);
		when(configManager.getConfiguration(GROUP, RetroNpcConfig.SWAP_GIANTS))
			.thenReturn(null, "false");

		RetroConfigMigrations.migrateLegacyToggle(configManager,
			RetroNpcConfig.LEGACY_HILL_GIANTS, true, RetroNpcConfig.SWAP_GIANTS);
		RetroConfigMigrations.migrateLegacyToggle(configManager,
			RetroNpcConfig.LEGACY_HILL_GIANTS, true, RetroNpcConfig.SWAP_GIANTS);

		// The second start finds the legacy key gone and does nothing, so the value written by the
		// first is never disturbed
		verify(configManager).setConfiguration(GROUP, RetroNpcConfig.SWAP_GIANTS, false);
		verify(configManager).unsetConfiguration(eq(GROUP), eq(RetroNpcConfig.LEGACY_HILL_GIANTS));
	}

	private static ConfigManager goblinManager(String legacy, String chosen)
	{
		ConfigManager configManager = mock(ConfigManager.class);
		when(configManager.getConfiguration(GROUP, RetroNpcConfig.LEGACY_SWAP_GOBLINS)).thenReturn(legacy);
		when(configManager.getConfiguration(GROUP, RetroNpcConfig.GOBLIN_ERA)).thenReturn(chosen);
		return configManager;
	}

	private static void migrateGoblins(ConfigManager configManager)
	{
		RetroConfigMigrations.migrateLegacyToggleToChoice(configManager, RetroNpcConfig.LEGACY_SWAP_GOBLINS,
			RetroNpcConfig.GOBLIN_ERA, GoblinEra.RETRO_2005.name(), GoblinEra.MODERN.name(), GoblinEra.RETRO_2005.name());
	}

	@Test
	public void testSwapGoblinsOffBecomesModern()
	{
		ConfigManager configManager = goblinManager("false", null);
		migrateGoblins(configManager);
		verify(configManager).setConfiguration(GROUP, RetroNpcConfig.GOBLIN_ERA, GoblinEra.MODERN.name());
		verify(configManager).unsetConfiguration(GROUP, RetroNpcConfig.LEGACY_SWAP_GOBLINS);
	}

	@Test
	public void testSwapGoblinsOnBecomes2005()
	{
		ConfigManager configManager = goblinManager("true", null);
		migrateGoblins(configManager);
		verify(configManager).setConfiguration(GROUP, RetroNpcConfig.GOBLIN_ERA, GoblinEra.RETRO_2005.name());
		verify(configManager).unsetConfiguration(GROUP, RetroNpcConfig.LEGACY_SWAP_GOBLINS);
	}

	@Test
	public void testTheSavedDefaultEraDoesNotBlockTheMigration()
	{
		// RuneLite saves goblinEra's default before startUp, so it is set but was never chosen
		ConfigManager configManager = goblinManager("false", GoblinEra.RETRO_2005.name());
		migrateGoblins(configManager);
		verify(configManager).setConfiguration(GROUP, RetroNpcConfig.GOBLIN_ERA, GoblinEra.MODERN.name());
		verify(configManager).unsetConfiguration(GROUP, RetroNpcConfig.LEGACY_SWAP_GOBLINS);
	}

	@Test
	public void testAnAlreadyChosenEraIsNotOverwritten()
	{
		ConfigManager configManager = goblinManager("false", GoblinEra.RETRO_2006.name());
		migrateGoblins(configManager);
		verify(configManager, never()).setConfiguration(anyString(), anyString(), anyString());
		verify(configManager).unsetConfiguration(GROUP, RetroNpcConfig.LEGACY_SWAP_GOBLINS);
	}

	@Test
	public void testNoLegacyGoblinKeyDoesNothing()
	{
		ConfigManager configManager = goblinManager(null, null);
		migrateGoblins(configManager);
		verify(configManager).getConfiguration(GROUP, RetroNpcConfig.LEGACY_SWAP_GOBLINS);
		verifyNoMoreInteractions(configManager);
	}

	private static ConfigManager varrockManager(String legacy, String chosen)
	{
		ConfigManager configManager = mock(ConfigManager.class);
		when(configManager.getConfiguration(GROUP, RetroNpcConfig.VARROCK_MODE)).thenReturn(chosen);
		return configManager;
	}

	@Test
	public void testTheVarrockCheckboxTickedBecomesTexturesOnly()
	{
		// varrockMode holds the default RuneLite saved before startUp, which is not the ticked value
		ConfigManager configManager = varrockManager("true", VarrockMode.MODERN.name());
		RetroConfigMigrations.run(configManager);
		verify(configManager).setConfiguration(GROUP, RetroNpcConfig.VARROCK_MODE, VarrockMode.TEXTURES_ONLY.name());
	}

	@Test
	public void testTheVarrockCheckboxUntickedStaysModern()
	{
		ConfigManager configManager = varrockManager("false", VarrockMode.MODERN.name());
		RetroConfigMigrations.run(configManager);
		verify(configManager).setConfiguration(GROUP, RetroNpcConfig.VARROCK_MODE, VarrockMode.MODERN.name());
	}

	@Test
	public void testAChosenVarrockModeIsNotOverwritten()
	{
		ConfigManager configManager = varrockManager("true", VarrockMode.ALL.name());
		RetroConfigMigrations.run(configManager);
		verify(configManager, never()).setConfiguration(GROUP, RetroNpcConfig.VARROCK_MODE, VarrockMode.TEXTURES_ONLY.name());
	}

	@Test
	public void testVarrockIsModernUntilChosen()
	{
		assertEquals(VarrockMode.MODERN, new RetroNpcConfig()
		{
		}.varrockMode());
	}

	@Test
	public void testRunCarriesEveryRetiredKeyAcross()
	{
		ConfigManager configManager = mock(ConfigManager.class);
		when(configManager.getConfiguration(GROUP, RetroNpcConfig.LEGACY_HILL_GIANTS)).thenReturn("false");
		when(configManager.getConfiguration(GROUP, RetroNpcConfig.LEGACY_SWAP_GOBLINS)).thenReturn("false");
		when(configManager.getConfiguration(GROUP, RetroNpcConfig.LEGACY_SWAP_SPIDERS)).thenReturn("false");
		// The new keys hold the defaults RuneLite saved before startUp, as they always do in the client
		when(configManager.getConfiguration(GROUP, RetroNpcConfig.SWAP_GIANTS)).thenReturn("true");
		when(configManager.getConfiguration(GROUP, RetroNpcConfig.GOBLIN_ERA)).thenReturn(GoblinEra.RETRO_2005.name());
		when(configManager.getConfiguration(GROUP, RetroNpcConfig.SWAP_SMALL_SPIDERS)).thenReturn("true");
		when(configManager.getConfiguration(GROUP, RetroNpcConfig.SWAP_GIANT_SPIDERS)).thenReturn("true");

		RetroConfigMigrations.run(configManager);

		verify(configManager).setConfiguration(GROUP, RetroNpcConfig.SWAP_GIANTS, false);
		verify(configManager).setConfiguration(GROUP, RetroNpcConfig.GOBLIN_ERA, GoblinEra.MODERN.name());
		verify(configManager).setConfiguration(GROUP, RetroNpcConfig.SWAP_SMALL_SPIDERS, false);
		verify(configManager).setConfiguration(GROUP, RetroNpcConfig.SWAP_GIANT_SPIDERS, false);
		verify(configManager).unsetConfiguration(GROUP, RetroNpcConfig.LEGACY_HILL_GIANTS);
		verify(configManager).unsetConfiguration(GROUP, RetroNpcConfig.LEGACY_SWAP_GOBLINS);
		verify(configManager).unsetConfiguration(GROUP, RetroNpcConfig.LEGACY_SWAP_SPIDERS);
	}
}
