package com.retronpcswapper.cache;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import com.retronpcswapper.RetroNpcData;
import com.retronpcswapper.RetroNpcMapping;
import com.retronpcswapper.RetroNpcMappingEntry;
import com.retronpcswapper.RetroNpcSwapperPlugin;
import net.runelite.api.gameval.AnimationID;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.junit.Assume.assumeTrue;

public class RetroCacheTest
{
	private static final File CACHE_DIR = new File("retrocache/2005cache");

	private static final File NOV_CACHE_DIR = new File("retrocache/nov2005cache");

	/**
	 * Every sequence the 2005 {@code seq.idx} declares, and the guard's shield block among them.
	 *
	 * <p>This is the tripwire for a truncated payload. {@code seq.dat} is a two-block bzip2
	 * stream, and while only its first block was being decoded the table stopped at id 1124 and
	 * everything past it either vanished or decoded out of the re-emitted tail - which is how
	 * 1156 came to be written off as an opcode this decoder could not read. The count is the
	 * cheap half; sequence 1156 is the half that says the frames are actually right.
	 */
	@Test
	public void testEvery2005SequenceDecodes() throws Exception
	{
		assumeTrue("2005 cache not present at " + CACHE_DIR, CACHE_DIR.exists());

		RetroCacheReader reader = new RetroCacheReader(CACHE_DIR);
		assertTrue("could not open the 2005 cache", reader.init());
		Map<String, byte[]> config = reader.readArchive(reader.readFile(0, 2));
		byte[] seqDat = config.get(String.valueOf(RetroCacheReader.hashFileName("seq.dat")));
		byte[] seqIdx = config.get(String.valueOf(RetroCacheReader.hashFileName("seq.idx")));

		assertEquals("seq.dat is truncated", 141873, seqDat.length);

		Map<Integer, RetroSeqDefinition> seqs = RetroSeqDecoder.decodeAll(seqDat, seqIdx);
		assertEquals("every declared 2005 sequence should decode", 1670, seqs.size());

		for (int id : new int[]{1155, 1156, 1157})
		{
			assertNotNull("2005 sequence " + id + " is missing", seqs.get(id));
		}

		// HUMAN_SHIELD_DEFENCE: raise, hold, lower - the frame list runs out and back
		assertArrayEquals(new int[]{
				4192, 4193, 4194, 4195, 4196, 4197, 4198, 4199, 4200,
				4199, 4198, 4197, 4196, 4195, 4194, 4193, 4192},
			seqs.get(1156).getFrameIds());
	}

	@Test
	public void test317NpcDecoder() throws Exception
	{
		assumeTrue("2005 cache not present at " + CACHE_DIR, CACHE_DIR.exists());

		Map<Integer, RetroNpcDefinition> defs = NpcMappingGenerator.decodeDefinitions(CACHE_DIR);
		assertTrue(defs.size() > 1000);

		RetroNpcDefinition lesserDemon = defs.get(82);
		assertNotNull(lesserDemon);
		assertEquals("Lesser demon", lesserDemon.getName());
		assertEquals(82, lesserDemon.getCombatLevel());
		assertNotNull(lesserDemon.getModels());
		assertTrue(lesserDemon.getModels().length > 0);

		RetroNpcDefinition blueDragon = defs.get(55);
		assertNotNull(blueDragon);
		assertEquals("Blue dragon", blueDragon.getName());
		assertEquals(111, blueDragon.getCombatLevel());
		assertNotNull(blueDragon.getModels());
		assertTrue(blueDragon.getModels().length > 0);

		RetroNpcDefinition imp708 = defs.get(708);
		assertNotNull(imp708);
		assertEquals("Imp", imp708.getName());
		assertEquals(171, imp708.getStanceAnimation());
		assertEquals(168, imp708.getWalkAnimation());
	}

	/**
	 * Regenerates the mapping entries from the local 2005 cache and verifies they
	 * match the committed npc-mappings.json resource, catching a stale resource
	 * after decoder or category-matching changes. Skipped when no local cache is
	 * present (the cache is intentionally not committed).
	 */
	@Test
	public void testCommittedMappingsMatchGenerator() throws Exception
	{
		assumeTrue("2005 cache not present at " + CACHE_DIR, CACHE_DIR.exists());

		List<RetroNpcMappingEntry> generated =
			NpcMappingGenerator.buildEntries(NpcMappingGenerator.decodeDefinitions(CACHE_DIR));

		List<RetroNpcMappingEntry> committed;
		try (InputStream in = RetroNpcSwapperPlugin.class.getResourceAsStream("npc-mappings.json"))
		{
			assertNotNull("npc-mappings.json resource missing - run ./gradlew generateNpcMappings", in);
			committed = new Gson().fromJson(
				new InputStreamReader(in, StandardCharsets.UTF_8),
				new TypeToken<List<RetroNpcMappingEntry>>() {}.getType());
		}

		Gson gson = new Gson();
		assertEquals("Committed npc-mappings.json is stale - run ./gradlew generateNpcMappings",
			gson.toJson(generated), gson.toJson(committed));
	}

	/**
	 * Every archetype's dialogue head is the opcode 60 list of the 2005 definition it was built from,
	 * and a definition that had none leaves its archetype headless - which is what keeps the modern
	 * chathead for an NPC 2005 could not talk to, rather than one guessed from its kit.
	 */
	@Test
	public void testArchetypeChatheadsAreTheir2005Definitions() throws Exception
	{
		assumeTrue("2005 cache not present at " + CACHE_DIR, CACHE_DIR.exists());
		assumeTrue("Nov-2005 cache not present at " + NOV_CACHE_DIR, NOV_CACHE_DIR.exists());

		Map<Integer, RetroNpcDefinition> feb = NpcMappingGenerator.decodeDefinitions(CACHE_DIR);
		assertChathead(feb, 1183, RetroNpcMapping.ELF_ARCHER);
		assertChathead(feb, 1184, RetroNpcMapping.ELF_WARRIOR);
		assertChathead(feb, 1202, RetroNpcMapping.ARIANWYN_DEFAULT);
		assertChathead(feb, 1202, RetroNpcMapping.ARIANWYN_BOW);
		assertChathead(feb, 1680, RetroNpcMapping.ISLWYN_DEFAULT);
		assertChathead(feb, 1680, RetroNpcMapping.ISLWYN_BOW);
		assertChathead(feb, 1679, RetroNpcMapping.ELUNED_DEFAULT);
		assertChathead(feb, 335, RetroNpcMapping.ELENA_PRISONER);
		assertChathead(feb, 715, RetroNpcMapping.ELENA_DEFAULT);
		assertChathead(feb, 298, RetroNpcMapping.GOBLIN_GREEN);
		assertChathead(feb, 299, RetroNpcMapping.GOBLIN_RED);
		assertChathead(feb, 489, RetroNpcMapping.GOBLIN_GUARD_DEFAULT);
		assertChathead(feb, 100, RetroNpcMapping.GOBLIN_DEFAULT);
		assertChathead(feb, 296, RetroNpcMapping.GENERAL_BENTNOZE);
		assertChathead(feb, 297, RetroNpcMapping.GENERAL_WARTFACE);
		assertChathead(feb, 887, RetroNpcMapping.CARNILLEAN_GUARD_DEFAULT);
		for (Object[] row : ROUND_TABLE_DEFINITIONS)
		{
			assertChathead(feb, (int) row[0], (RetroNpcData) row[1]);
		}
		for (Object[] row : VARROCK_DEFINITIONS)
		{
			assertChathead(feb, (int) row[0], (RetroNpcData) row[1]);
		}
		for (Object[] row : BARBARIAN_DEFINITIONS)
		{
			assertChathead(feb, (int) row[0], (RetroNpcData) row[1]);
		}
		for (Object[] row : DARK_WIZARD_DEFINITIONS)
		{
			assertChathead(feb, (int) row[0], (RetroNpcData) row[1]);
		}
		assertChathead(feb, 9, RetroNpcMapping.GUARD_DEFAULT);

		Map<Integer, RetroNpcDefinition> nov = NpcMappingGenerator.decodeDefinitions(NOV_CACHE_DIR);
		assertChathead(nov, 2359, RetroNpcMapping.NOV_ELF_WARRIOR);
		assertChathead(nov, 2360, RetroNpcMapping.NOV_ELF_WARRIOR2);
		assertChathead(nov, 2361, RetroNpcMapping.NOV_ELF_ARCHER);
		assertChathead(nov, 2362, RetroNpcMapping.NOV_ELF_ARCHER2);
		assertChathead(nov, 1777, RetroNpcMapping.ILFEEN);
		assertChathead(nov, 2352, RetroNpcMapping.EUDAV);
		assertChathead(nov, 2353, RetroNpcMapping.ORONWEN);
		assertChathead(nov, 2354, RetroNpcMapping.LLETYA_BANKER_MALE);
		assertChathead(nov, 2355, RetroNpcMapping.LLETYA_BANKER_FEMALE);
		assertChathead(nov, 2356, RetroNpcMapping.DALLDAV);
		assertChathead(nov, 2357, RetroNpcMapping.GETHIN);
		assertChathead(nov, 2363, RetroNpcMapping.GOREU);
		assertChathead(nov, 2364, RetroNpcMapping.YSGAWYN);
		assertChathead(nov, 2365, RetroNpcMapping.ARVEL);
		assertChathead(nov, 2366, RetroNpcMapping.MAWRTH);
		assertChathead(nov, 2367, RetroNpcMapping.KELYN);
		assertChathead(nov, 2368, RetroNpcMapping.EOIN);
		assertChathead(nov, 2369, RetroNpcMapping.IONA);
		assertChathead(nov, 2697, RetroNpcMapping.JAIL_MUGGER);
	}

	private static final Object[][] ROUND_TABLE_DEFINITIONS = {
		{251, RetroNpcMapping.KING_ARTHUR}, {239, RetroNpcMapping.SIR_LANCELOT}, {240, RetroNpcMapping.SIR_GAWAIN},
		{241, RetroNpcMapping.SIR_KAY}, {242, RetroNpcMapping.SIR_BEDIVERE}, {243, RetroNpcMapping.SIR_TRISTRAM},
		{244, RetroNpcMapping.SIR_PELLEAS}, {245, RetroNpcMapping.SIR_LUCAN}, {246, RetroNpcMapping.SIR_PALOMEDES},
		{247, RetroNpcMapping.SIR_MORDRED}, {237, RetroNpcMapping.RENEGADE_KNIGHT}, {211, RetroNpcMapping.SIR_PERCIVAL}, {212, RetroNpcMapping.KING_PERCIVAL},
		{218, RetroNpcMapping.BROTHER_GALAHAD}, {249, RetroNpcMapping.MERLIN}, {248, RetroNpcMapping.MORGAN_LE_FAYE},
		{250, RetroNpcMapping.LADY_OF_THE_LAKE}, {606, RetroNpcMapping.SQUIRE}};

	/** Arthur's court is each character's own 2005 definition: parts, colors and stance. */
	@Test
	public void testRoundTableArchetypesAreTheir2005Definitions() throws Exception
	{
		assumeTrue("2005 cache not present at " + CACHE_DIR, CACHE_DIR.exists());

		Map<Integer, RetroNpcDefinition> feb = NpcMappingGenerator.decodeDefinitions(CACHE_DIR);
		for (Object[] row : ROUND_TABLE_DEFINITIONS)
		{
			RetroNpcDefinition def = feb.get((int) row[0]);
			RetroNpcData data = (RetroNpcData) row[1];
			String label = def.getId() + " " + def.getName();
			assertArrayEquals(label, def.getModels(), data.getRetroModelIds());
			assertArrayEquals(label, def.getOriginalColors(), data.getOriginalColors());
			assertArrayEquals(label, def.getReplacementColors(), data.getReplacementColors());
			assertEquals(label, def.getStanceAnimation(), data.getIdleAnimationId());
			assertEquals(label, def.getWalkAnimation(), data.getWalkAnimationId());
		}
	}

	private static final Object[][] VARROCK_DEFINITIONS = {
		{882, RetroNpcMapping.GYPSY_ARIS}, {639, RetroNpcMapping.ROMEO}, {883, RetroNpcMapping.SIR_PRYSIN},
		{648, RetroNpcMapping.KING_ROALD}, {175, RetroNpcMapping.MUGGER}, {641, RetroNpcMapping.TRAMP},
		{546, RetroNpcMapping.ZAFF}};

	/** Varrock's NPCs are each their own 2005 definition; the jail mugger's is Nov's 2697. */
	@Test
	public void testVarrockArchetypesAreTheir2005Definitions() throws Exception
	{
		assumeTrue("2005 cache not present at " + CACHE_DIR, CACHE_DIR.exists());
		assumeTrue("Nov-2005 cache not present at " + NOV_CACHE_DIR, NOV_CACHE_DIR.exists());

		Map<Integer, RetroNpcDefinition> feb = NpcMappingGenerator.decodeDefinitions(CACHE_DIR);
		for (Object[] row : VARROCK_DEFINITIONS)
		{
			assertDefinition(feb.get((int) row[0]), (RetroNpcData) row[1]);
		}

		Map<Integer, RetroNpcDefinition> nov = NpcMappingGenerator.decodeDefinitions(NOV_CACHE_DIR);
		assertDefinition(nov.get(2697), RetroNpcMapping.JAIL_MUGGER);
	}

	private static final Object[][] CANIFIS_DEFINITIONS = {
		{1024, RetroNpcMapping.CANIFIS_MAN_RED}, {1025, RetroNpcMapping.CANIFIS_MAN_BLUE},
		{1026, RetroNpcMapping.CANIFIS_MAN_GREEN}, {1027, RetroNpcMapping.CANIFIS_WOMAN_PURPLE},
		{1028, RetroNpcMapping.CANIFIS_WOMAN_YELLOW}, {1029, RetroNpcMapping.CANIFIS_WOMAN_RED},
		{1030, RetroNpcMapping.WOLFMAN_RED}, {1031, RetroNpcMapping.WOLFMAN_BLUE},
		{1032, RetroNpcMapping.WOLFMAN_GREEN}, {1033, RetroNpcMapping.WOLFWOMAN_PURPLE},
		{1034, RetroNpcMapping.WOLFWOMAN_YELLOW}, {1035, RetroNpcMapping.WOLFWOMAN_RED},
		{1665, RetroNpcMapping.WEREWOLF_GUARD}};

	/** Canifis: Man and Woman 1024-1029, the Wolfman and Wolfwoman six ids on, and the trapdoor guard. */
	@Test
	public void testCanifisArchetypesAreTheir2005Definitions() throws Exception
	{
		assumeTrue("2005 cache not present at " + CACHE_DIR, CACHE_DIR.exists());
		assumeTrue("Nov-2005 cache not present at " + NOV_CACHE_DIR, NOV_CACHE_DIR.exists());

		Map<Integer, RetroNpcDefinition> feb = NpcMappingGenerator.decodeDefinitions(CACHE_DIR);
		Map<Integer, RetroNpcDefinition> nov = NpcMappingGenerator.decodeDefinitions(NOV_CACHE_DIR);
		for (Object[] row : CANIFIS_DEFINITIONS)
		{
			RetroNpcData data = (RetroNpcData) row[1];
			assertDefinition(feb.get((int) row[0]), data);
			assertDefinition(nov.get((int) row[0]), data);
			assertChathead(feb, (int) row[0], data);
		}
	}

	private static final Object[][] BARBARIAN_DEFINITIONS = {
		{12, RetroNpcMapping.BARBARIAN}, {17, RetroNpcMapping.BARBARIAN_WOMAN}, {199, RetroNpcMapping.GUNTHOR},
		{538, RetroNpcMapping.PEKSA}};

	/** Barbarian Village is one Feb-2005 definition per costume; Nov's are identical. */
	@Test
	public void testBarbarianArchetypesAreTheir2005Definitions() throws Exception
	{
		assumeTrue("2005 cache not present at " + CACHE_DIR, CACHE_DIR.exists());
		assumeTrue("Nov-2005 cache not present at " + NOV_CACHE_DIR, NOV_CACHE_DIR.exists());

		Map<Integer, RetroNpcDefinition> feb = NpcMappingGenerator.decodeDefinitions(CACHE_DIR);
		Map<Integer, RetroNpcDefinition> nov = NpcMappingGenerator.decodeDefinitions(NOV_CACHE_DIR);
		for (Object[] row : BARBARIAN_DEFINITIONS)
		{
			assertDefinition(feb.get((int) row[0]), (RetroNpcData) row[1]);
			assertDefinition(nov.get((int) row[0]), (RetroNpcData) row[1]);
		}
	}

	// 173 Invrigar and 753 Melzar wear the bearded kit
	private static final Object[][] DARK_WIZARD_DEFINITIONS = {
		{172, RetroNpcMapping.DARK_WIZARD_BEARDED}, {173, RetroNpcMapping.DARK_WIZARD_BEARDED},
		{753, RetroNpcMapping.DARK_WIZARD_BEARDED}, {174, RetroNpcMapping.DARK_WIZARD_YOUNG}};

	/** The dark wizards are Feb-2005 definitions 172 and 174; Nov's are identical. */
	@Test
	public void testDarkWizardArchetypesAreTheir2005Definitions() throws Exception
	{
		assumeTrue("2005 cache not present at " + CACHE_DIR, CACHE_DIR.exists());
		assumeTrue("Nov-2005 cache not present at " + NOV_CACHE_DIR, NOV_CACHE_DIR.exists());

		Map<Integer, RetroNpcDefinition> feb = NpcMappingGenerator.decodeDefinitions(CACHE_DIR);
		Map<Integer, RetroNpcDefinition> nov = NpcMappingGenerator.decodeDefinitions(NOV_CACHE_DIR);
		for (Object[] row : DARK_WIZARD_DEFINITIONS)
		{
			assertDefinition(feb.get((int) row[0]), (RetroNpcData) row[1]);
			assertDefinition(nov.get((int) row[0]), (RetroNpcData) row[1]);
		}
	}

	private static final Object[][] SHEEP_FEB_DEFINITIONS = {
		{42, RetroNpcMapping.SHEEP_SHORN}, {43, RetroNpcMapping.SHEEP_WOOLLY},
		{1529, RetroNpcMapping.SHEEP_CASTLE_WARS},
		{1271, RetroNpcMapping.GOLDEN_SHEEP_SHORN}, {1272, RetroNpcMapping.GOLDEN_SHEEP_WOOLLY},
		{292, RetroNpcMapping.PLAGUE_SHEEP_RED}, {293, RetroNpcMapping.PLAGUE_SHEEP_GREEN},
		{294, RetroNpcMapping.PLAGUE_SHEEP_BLUE}, {295, RetroNpcMapping.PLAGUE_SHEEP_YELLOW}};

	private static final Object[][] SHEEP_NOV_DEFINITIONS = {
		{1762, RetroNpcMapping.SHEEP_SHORN_BLACK}, {1763, RetroNpcMapping.SHEEP_WOOLLY_BLACK},
		{1764, RetroNpcMapping.SHEEP_SHORN_GREY}, {1765, RetroNpcMapping.SHEEP_WOOLLY_GREY},
		{2377, RetroNpcMapping.DYED_SHEEP_RED}, {2378, RetroNpcMapping.DYED_SHEEP_GREEN},
		{2379, RetroNpcMapping.DYED_SHEEP_BLUE}, {2380, RetroNpcMapping.DYED_SHEEP_YELLOW}};

	/** Bat 412, Giant bat 78 and 1005, Death wing 79. */
	@Test
	public void testBatArchetypesAreTheir2005Definitions() throws Exception
	{
		assumeTrue("2005 cache not present at " + CACHE_DIR, CACHE_DIR.exists());

		Map<Integer, RetroNpcDefinition> feb = NpcMappingGenerator.decodeDefinitions(CACHE_DIR);
		Object[][] rows = {{412, "Bat", RetroNpcMapping.BAT}, {78, "Giant bat", RetroNpcMapping.GIANT_BAT},
			{1005, "Giant bat", RetroNpcMapping.GIANT_BAT}, {79, "Death wing", RetroNpcMapping.DEATH_WING}};
		for (Object[] row : rows)
		{
			assertEquals(row[1], feb.get((int) row[0]).getName());
			assertSheepDefinition(feb.get((int) row[0]), (RetroNpcData) row[2]);
		}

		// No albino bat until 2006
		for (RetroNpcDefinition def : feb.values())
		{
			assertFalse("Albino bat".equalsIgnoreCase(def.getName()));
		}
	}

	/** Every sheep is its own 2005 definition; the face shades and the dyed sheep are Nov's. */
	@Test
	public void testSheepArchetypesAreTheir2005Definitions() throws Exception
	{
		assumeTrue("2005 cache not present at " + CACHE_DIR, CACHE_DIR.exists());
		assumeTrue("Nov-2005 cache not present at " + NOV_CACHE_DIR, NOV_CACHE_DIR.exists());

		Map<Integer, RetroNpcDefinition> feb = NpcMappingGenerator.decodeDefinitions(CACHE_DIR);
		for (Object[] row : SHEEP_FEB_DEFINITIONS)
		{
			assertSheepDefinition(feb.get((int) row[0]), (RetroNpcData) row[1]);
		}

		Map<Integer, RetroNpcDefinition> nov = NpcMappingGenerator.decodeDefinitions(NOV_CACHE_DIR);
		for (Object[] row : SHEEP_NOV_DEFINITIONS)
		{
			assertSheepDefinition(nov.get((int) row[0]), (RetroNpcData) row[1]);
		}
	}

	private static final Object[][] GOAT_NOV_DEFINITIONS = {
		{1094, RetroNpcMapping.MOUNTAIN_GOAT},
		{1140, RetroNpcMapping.TROLL_GOAT_LARGE}, {1141, RetroNpcMapping.TROLL_GOAT_SMALL},
		{1819, RetroNpcMapping.CAMP_GOAT_UNDERFED}, {1820, RetroNpcMapping.CAMP_GOAT}};

	/** Every Nov-2005 Mountain Goat; Feb has the first three, and no other goat exists. */
	@Test
	public void testGoatArchetypesAreTheirNov2005Definitions() throws Exception
	{
		assumeTrue("2005 cache not present at " + CACHE_DIR, CACHE_DIR.exists());
		assumeTrue("Nov-2005 cache not present at " + NOV_CACHE_DIR, NOV_CACHE_DIR.exists());

		Map<Integer, RetroNpcDefinition> nov = NpcMappingGenerator.decodeDefinitions(NOV_CACHE_DIR);
		for (Object[] row : GOAT_NOV_DEFINITIONS)
		{
			assertEquals("Mountain Goat", nov.get((int) row[0]).getName());
			assertSheepDefinition(nov.get((int) row[0]), (RetroNpcData) row[1]);
		}

		int goats = 0;
		for (RetroNpcDefinition def : nov.values())
		{
			if (def.getName() != null && def.getName().toLowerCase().contains("goat"))
			{
				goats++;
			}
		}
		assertEquals(GOAT_NOV_DEFINITIONS.length, goats);

		Map<Integer, RetroNpcDefinition> feb = NpcMappingGenerator.decodeDefinitions(CACHE_DIR);
		for (Object[] row : Arrays.copyOf(GOAT_NOV_DEFINITIONS, 3))
		{
			assertSheepDefinition(feb.get((int) row[0]), (RetroNpcData) row[1]);
		}
	}

	private static final Object[][] UNICORN_FEB_DEFINITIONS = {
		{89, RetroNpcMapping.UNICORN}, {987, RetroNpcMapping.UNICORN},
		{133, RetroNpcMapping.BLACK_UNICORN},
		{1328, RetroNpcMapping.UNICORN_FOAL}, {1329, RetroNpcMapping.BLACK_UNICORN_FOAL}};

	/** Every plain unicorn is its own Feb-2005 definition; 987 is the caged one. */
	@Test
	public void testUnicornArchetypesAreTheir2005Definitions() throws Exception
	{
		assumeTrue("2005 cache not present at " + CACHE_DIR, CACHE_DIR.exists());

		Map<Integer, RetroNpcDefinition> feb = NpcMappingGenerator.decodeDefinitions(CACHE_DIR);
		for (Object[] row : UNICORN_FEB_DEFINITIONS)
		{
			assertSheepDefinition(feb.get((int) row[0]), (RetroNpcData) row[1]);
		}
	}

	private static final Object[][] MISC_BIRD_FEB_DEFINITIONS = {
		{139, RetroNpcMapping.ENTRANA_FIREBIRD}, {146, RetroNpcMapping.GULL}, {149, RetroNpcMapping.GULL_DARK}};

	// The jungle birds are Nov's rows: Feb's 1475/1476 have no stance
	private static final Object[][] MISC_BIRD_NOV_DEFINITIONS = {
		{1911, RetroNpcMapping.DESERT_PHOENIX},
		{2693, RetroNpcMapping.SEAGULL}, {2694, RetroNpcMapping.SEAGULL_BIG},
		{1751, RetroNpcMapping.CROW}, {1752, RetroNpcMapping.CROW_2}, {1753, RetroNpcMapping.CROW_3},
		{2726, RetroNpcMapping.GULL_BROWN},
		{1475, RetroNpcMapping.JUNGLE_BIRD_GREEN}, {1476, RetroNpcMapping.JUNGLE_BIRD_BLUE}};

	private static final Object[][] DUCK_FEB_DEFINITIONS = {
		{44, RetroNpcMapping.DUCK}, {45, RetroNpcMapping.DUCK_FEMALE}, {45, RetroNpcMapping.DUCK_ON_LAND},
		{46, RetroNpcMapping.DUCKLING}};

	@Test
	public void testMiscBirdArchetypesAreTheir2005Definitions() throws Exception
	{
		assumeTrue("2005 cache not present at " + CACHE_DIR, CACHE_DIR.exists());
		assumeTrue("Nov-2005 cache not present at " + NOV_CACHE_DIR, NOV_CACHE_DIR.exists());

		Map<Integer, RetroNpcDefinition> feb = NpcMappingGenerator.decodeDefinitions(CACHE_DIR);
		for (Object[] row : MISC_BIRD_FEB_DEFINITIONS)
		{
			assertSheepDefinition(feb.get((int) row[0]), (RetroNpcData) row[1]);
		}

		Map<Integer, RetroNpcDefinition> nov = NpcMappingGenerator.decodeDefinitions(NOV_CACHE_DIR);
		for (Object[] row : MISC_BIRD_NOV_DEFINITIONS)
		{
			assertSheepDefinition(nov.get((int) row[0]), (RetroNpcData) row[1]);
		}

		// The ducks stand and walk on seq 7, whose frames the bundle keys under the modern ids
		for (Object[] row : DUCK_FEB_DEFINITIONS)
		{
			RetroNpcDefinition def = feb.get((int) row[0]);
			RetroNpcData data = (RetroNpcData) row[1];
			String label = def.getId() + " " + def.getName();
			assertArrayEquals(label, def.getModels(), data.getRetroModelIds());
			assertArrayEquals(label, def.getOriginalColors() == null ? new short[0] : def.getOriginalColors(),
				data.getOriginalColors());
			assertArrayEquals(label, def.getReplacementColors() == null ? new short[0] : def.getReplacementColors(),
				data.getReplacementColors());
			assertEquals(label, def.getScaleXZ(), data.getScaleXZ());
			assertEquals(label, 7, def.getStanceAnimation());
			assertEquals(label, 7, def.getWalkAnimation());
		}
	}

	/** Defs 136-138: no recolours, no resize, one fused mesh each. */
	@Test
	public void testTerrorbirdArchetypesAreTheir2005Definitions() throws Exception
	{
		assumeTrue("2005 cache not present at " + CACHE_DIR, CACHE_DIR.exists());

		Map<Integer, RetroNpcDefinition> feb = NpcMappingGenerator.decodeDefinitions(CACHE_DIR);
		Object[][] rows = {
			{136, "Terrorbird", 28, RetroNpcMapping.TERRORBIRD},
			{137, "Mounted terrorbird gnome", 31, RetroNpcMapping.TERRORBIRD_MOUNTED},
			{138, "Mounted terrorbird gnome", 49, RetroNpcMapping.TERRORBIRD_MOUNTED_SPEAR}};
		for (Object[] row : rows)
		{
			RetroNpcDefinition def = feb.get((int) row[0]);
			assertEquals(row[1], def.getName());
			assertEquals((int) row[2], def.getCombatLevel());
			assertSheepDefinition(def, (RetroNpcData) row[3]);
		}

		// The terrorchick is a 2006 addition
		for (RetroNpcDefinition def : feb.values())
		{
			String name = def.getName() == null ? "" : def.getName().toLowerCase();
			assertFalse(name, name.contains("terrorchick"));
		}
	}

	/** Def 48: the chicken mesh at 180, in its own colours. */
	@Test
	public void testOomlieBirdArchetypeIsTheir2005Definition() throws Exception
	{
		assumeTrue("2005 cache not present at " + CACHE_DIR, CACHE_DIR.exists());

		RetroNpcDefinition def = NpcMappingGenerator.decodeDefinitions(CACHE_DIR).get(48);
		assertEquals("Oomlie Bird", def.getName());
		assertArrayEquals(new int[]{2849}, def.getModels());
		assertEquals(180, def.getScaleXZ());
		assertEquals(180, def.getScaleY());
		assertEquals(54, def.getStanceAnimation());
		assertEquals(53, def.getWalkAnimation());
		assertArrayEquals(new short[]{127, 926, 61, 8394}, def.getOriginalColors());
		assertArrayEquals(new short[]{2332, 947, 926, 926}, def.getReplacementColors());

		// The row is the definition at the chicken family's size
		RetroNpcData data = RetroNpcMapping.OOMLIE_BIRD;
		assertArrayEquals(def.getModels(), data.getRetroModelIds());
		assertArrayEquals(def.getOriginalColors(), data.getOriginalColors());
		assertArrayEquals(def.getReplacementColors(), data.getReplacementColors());
		assertEquals(def.getStanceAnimation(), data.getIdleAnimationId());
		assertEquals(def.getWalkAnimation(), data.getWalkAnimationId());
		assertEquals(def.getScaleXZ(), RetroNpcMapping.at2005Size(data).getScaleXZ());
		assertEquals(def.getScaleY(), RetroNpcMapping.at2005Size(data).getScaleY());
	}

	private static final Object[][] WOLF_FEB_DEFINITIONS = {
		{95, RetroNpcMapping.WOLF}, {98, RetroNpcMapping.DOG}, {99, RetroNpcMapping.GUARD_DOG},
		{821, RetroNpcMapping.GUARD_DOG}, {143, RetroNpcMapping.JUNGLE_WOLF},
		{839, RetroNpcMapping.DESERT_WOLF}, {1198, RetroNpcMapping.DIRE_WOLF}, {1319, RetroNpcMapping.FOX},
		{1330, RetroNpcMapping.WOLF_FREMENNIK}, {1558, RetroNpcMapping.ICE_WOLF},
		{1559, RetroNpcMapping.ICE_WOLF_SMALL}, {1593, RetroNpcMapping.WILD_DOG},
		{1594, RetroNpcMapping.WILD_DOG_SPIKED}};

	private static final Object[][] WOLF_NOV_DEFINITIONS = {
		{1951, RetroNpcMapping.ICE_WOLF_PALE}, {1952, RetroNpcMapping.ICE_WOLF_SMALL},
		{1953, RetroNpcMapping.ICE_WOLF_PALE_LARGE}, {1954, RetroNpcMapping.ICE_WOLF_LARGE},
		{1955, RetroNpcMapping.ICE_WOLF_LONG}, {1956, RetroNpcMapping.ICE_WOLF_LONG},
		{1976, RetroNpcMapping.SHADOW_HOUND}, {1994, RetroNpcMapping.JACKAL}};

	/** The Shadow Hound, the jackal and the ice wolf pack are Nov's; the white wolves list 61 twice. */
	@Test
	public void testWolfArchetypesAreTheir2005Definitions() throws Exception
	{
		assumeTrue("2005 cache not present at " + CACHE_DIR, CACHE_DIR.exists());
		assumeTrue("Nov-2005 cache not present at " + NOV_CACHE_DIR, NOV_CACHE_DIR.exists());

		Map<Integer, RetroNpcDefinition> feb = NpcMappingGenerator.decodeDefinitions(CACHE_DIR);
		for (Object[] row : WOLF_FEB_DEFINITIONS)
		{
			assertSheepDefinition(feb.get((int) row[0]), (RetroNpcData) row[1]);
		}

		Object[][] white = {{142, RetroNpcMapping.WOLF_WHITE}, {96, RetroNpcMapping.WOLF_WHITE},
			{97, RetroNpcMapping.WOLF_WHITE}, {141, RetroNpcMapping.BIG_WOLF}};
		for (Object[] row : white)
		{
			RetroNpcDefinition def = feb.get((int) row[0]);
			RetroNpcData data = (RetroNpcData) row[1];
			assertArrayEquals(def.getModels(), data.getRetroModelIds());
			assertArrayEquals(new short[]{61, 61}, def.getOriginalColors());
			assertArrayEquals(new short[]{127, 127}, def.getReplacementColors());
			assertArrayEquals(new short[]{61}, data.getOriginalColors());
			assertArrayEquals(new short[]{127}, data.getReplacementColors());
			assertEquals(def.getStanceAnimation(), data.getIdleAnimationId());
			assertEquals(def.getWalkAnimation(), data.getWalkAnimationId());
			assertEquals(def.getScaleXZ(), data.getScaleXZ());
			assertEquals(def.getScaleY(), data.getScaleY());
		}

		Map<Integer, RetroNpcDefinition> nov = NpcMappingGenerator.decodeDefinitions(NOV_CACHE_DIR);
		for (Object[] row : WOLF_NOV_DEFINITIONS)
		{
			assertSheepDefinition(nov.get((int) row[0]), (RetroNpcData) row[1]);
		}
		assertNull(feb.get(1976));
		assertNull(feb.get(1994));
	}

	/** The chompy bird and its dead stance are Feb-2005 definitions 1015 and 1016. */
	@Test
	public void testChompyBirdArchetypesAreTheir2005Definitions() throws Exception
	{
		assumeTrue("2005 cache not present at " + CACHE_DIR, CACHE_DIR.exists());

		Map<Integer, RetroNpcDefinition> feb = NpcMappingGenerator.decodeDefinitions(CACHE_DIR);
		// The mapping plays these on the modern chompy ids, so only kit and scale compare directly
		for (int id : new int[]{1015, 1016})
		{
			assertArrayEquals("def " + id, RetroNpcMapping.CHOMPY_BIRD.getRetroModelIds(), feb.get(id).getModels());
			assertEquals("def " + id, RetroNpcMapping.CHOMPY_BIRD.getScaleXZ(), feb.get(id).getScaleXZ());
			assertEquals("def " + id, 180, feb.get(id).getScaleY());
		}
		assertEquals(1008, feb.get(1015).getStanceAnimation());
		assertEquals(1007, feb.get(1015).getWalkAnimation());
		assertEquals(1010, feb.get(1016).getStanceAnimation());
		assertEquals(1010, feb.get(1016).getWalkAnimation());
	}

	/** Neither is in Feb-2005; the Dark Beast is the Temple guardian mesh at 165. */
	@Test
	public void testCaveBugAndDarkBeastArchetypesAreTheirNov2005Definitions() throws Exception
	{
		assumeTrue("2005 cache not present at " + CACHE_DIR, CACHE_DIR.exists());
		assumeTrue("Nov-2005 cache not present at " + NOV_CACHE_DIR, NOV_CACHE_DIR.exists());

		Map<Integer, RetroNpcDefinition> feb = NpcMappingGenerator.decodeDefinitions(CACHE_DIR);
		for (RetroNpcDefinition def : feb.values())
		{
			String name = def.getName() == null ? "" : def.getName().toLowerCase();
			assertFalse(def.getId() + " " + name, name.equals("cave bug") || name.equals("dark beast"));
		}

		Map<Integer, RetroNpcDefinition> nov = NpcMappingGenerator.decodeDefinitions(NOV_CACHE_DIR);
		// Both play under other ids, so only kit, colours and scale compare directly
		RetroNpcDefinition bug = nov.get(1832);
		assertEquals("Cave Bug", bug.getName());
		assertArrayEquals(bug.getModels(), RetroNpcMapping.CAVE_BUG.getRetroModelIds());
		assertArrayEquals(bug.getOriginalColors(), RetroNpcMapping.CAVE_BUG.getOriginalColors());
		assertArrayEquals(bug.getReplacementColors(), RetroNpcMapping.CAVE_BUG.getReplacementColors());
		assertEquals(bug.getScaleXZ(), RetroNpcMapping.CAVE_BUG.getScaleXZ());
		assertEquals(bug.getScaleY(), RetroNpcMapping.CAVE_BUG.getScaleY());
		assertEquals(1776, bug.getStanceAnimation());
		assertEquals(1774, bug.getWalkAnimation());

		RetroNpcDefinition beast = nov.get(2783);
		assertEquals("Dark Beast", beast.getName());
		assertArrayEquals(beast.getModels(), RetroNpcMapping.DARK_BEAST.getRetroModelIds());
		assertEquals(165, beast.getScaleXZ());
		assertEquals(beast.getScaleXZ(), RetroNpcMapping.DARK_BEAST.getScaleXZ());
		assertEquals(beast.getScaleY(), RetroNpcMapping.DARK_BEAST.getScaleY());
		assertEquals(2729, beast.getStanceAnimation());
		assertEquals(2731, beast.getWalkAnimation());
		// The def lists its pairs in another order than the mapping's slots
		short[] find = beast.getOriginalColors();
		short[] replace = beast.getReplacementColors();
		short[] slots = RetroNpcMapping.DARK_BEAST.getOriginalColors();
		assertEquals(slots.length, find.length);
		for (int pair = 0; pair < find.length; pair++)
		{
			int slot = -1;
			for (int i = 0; i < slots.length; i++)
			{
				slot = slots[i] == find[pair] ? i : slot;
			}
			assertTrue("colour " + find[pair], slot >= 0);
			assertEquals("colour " + find[pair], replace[pair],
				RetroNpcMapping.DARK_BEAST.getReplacementColors()[slot]);
		}
	}

	/** Jungle Demon is def 1472 in both 2005 caches; Agrith Naar is Nov's 2919 alone. */
	@Test
	public void testJungleDemonAndAgrithNaarAreTheir2005Definitions() throws Exception
	{
		assumeTrue("2005 cache not present at " + CACHE_DIR, CACHE_DIR.exists());
		assumeTrue("Nov-2005 cache not present at " + NOV_CACHE_DIR, NOV_CACHE_DIR.exists());

		Map<Integer, RetroNpcDefinition> feb = NpcMappingGenerator.decodeDefinitions(CACHE_DIR);
		Map<Integer, RetroNpcDefinition> nov = NpcMappingGenerator.decodeDefinitions(NOV_CACHE_DIR);

		for (Map<Integer, RetroNpcDefinition> defs : Arrays.asList(feb, nov))
		{
			RetroNpcDefinition jungle = defs.get(1472);
			assertEquals("Jungle Demon", jungle.getName());
			assertSheepDefinition(jungle, RetroNpcMapping.JUNGLE_DEMON);
		}

		RetroNpcDefinition agrith = nov.get(2919);
		assertEquals("Agrith Naar", agrith.getName());
		assertSheepDefinition(agrith, RetroNpcMapping.AGRITH_NAAR);
		// Its opcode 60 head, deliberately not carried
		assertArrayEquals(new int[]{9978}, agrith.getAdditionalModels());

		for (RetroNpcDefinition def : feb.values())
		{
			String name = def.getName() == null ? "" : def.getName().toLowerCase();
			assertFalse(name, name.contains("agrith"));
		}
	}

	private static final Object[][] CAVE_GOBLIN_NOV_DEFINITIONS = {
		{1822, RetroNpcMapping.CAVE_GOBLINS.get(0)}, {1823, RetroNpcMapping.CAVE_GOBLINS.get(1)},
		{1824, RetroNpcMapping.CAVE_GOBLINS.get(2)}, {1825, RetroNpcMapping.CAVE_GOBLINS.get(3)},
		{2069, RetroNpcMapping.CAVE_GOBLIN_MINERS.get(0)}, {2070, RetroNpcMapping.CAVE_GOBLIN_MINERS.get(1)},
		{2071, RetroNpcMapping.CAVE_GOBLIN_MINERS.get(2)}, {2072, RetroNpcMapping.CAVE_GOBLIN_MINERS.get(3)},
		{2075, RetroNpcMapping.CAVE_GOBLIN_MINERS_MINING.get(0)},
		{2076, RetroNpcMapping.CAVE_GOBLIN_MINERS_MINING.get(1)},
		{2077, RetroNpcMapping.CAVE_GOBLIN_MINERS_MINING.get(2)},
		{2078, RetroNpcMapping.CAVE_GOBLIN_MINERS_MINING.get(3)},
		{2073, RetroNpcMapping.CAVE_GOBLIN_GUARD_SPEAR}, {2074, RetroNpcMapping.CAVE_GOBLIN_GUARD_CLUB},
		{2086, RetroNpcMapping.CAVE_GOBLIN_GUARD_SPEAR},
		{2084, RetroNpcMapping.MISTAG}, {2089, RetroNpcMapping.MISTAG_CUTSCENE},
		{2087, RetroNpcMapping.UR_TAG}};

	/** The cave goblins first appear in Nov-2005; the guards pair with live by combat level. */
	@Test
	public void testCaveGoblinArchetypesAreTheirNov2005Definitions() throws Exception
	{
		assumeTrue("2005 cache not present at " + CACHE_DIR, CACHE_DIR.exists());
		assumeTrue("Nov-2005 cache not present at " + NOV_CACHE_DIR, NOV_CACHE_DIR.exists());

		Map<Integer, RetroNpcDefinition> nov = NpcMappingGenerator.decodeDefinitions(NOV_CACHE_DIR);
		for (Object[] row : CAVE_GOBLIN_NOV_DEFINITIONS)
		{
			assertSheepDefinition(nov.get((int) row[0]), (RetroNpcData) row[1]);
			assertChathead(nov, (int) row[0], (RetroNpcData) row[1]);
		}
		assertEquals(26, nov.get(2073).getCombatLevel());
		assertEquals(24, nov.get(2074).getCombatLevel());

		// February has none of them
		for (RetroNpcDefinition def : NpcMappingGenerator.decodeDefinitions(CACHE_DIR).values())
		{
			String name = def.getName() == null ? "" : def.getName().toLowerCase();
			assertFalse(name, name.contains("cave goblin") || name.equals("mistag") || name.equals("ur-tag"));
		}
	}

	private static void assertSheepDefinition(RetroNpcDefinition def, RetroNpcData data)
	{
		String label = def.getId() + " " + def.getName();
		short[] find = def.getOriginalColors() == null ? new short[0] : def.getOriginalColors();
		short[] replace = def.getReplacementColors() == null ? new short[0] : def.getReplacementColors();
		assertArrayEquals(label, def.getModels(), data.getRetroModelIds());
		assertArrayEquals(label, find, data.getOriginalColors());
		assertArrayEquals(label, replace, data.getReplacementColors());
		assertEquals(label, def.getStanceAnimation(), data.getIdleAnimationId());
		assertEquals(label, def.getWalkAnimation(), data.getWalkAnimationId());
		assertEquals(label, def.getScaleXZ(), data.getScaleXZ());
		assertEquals(label, def.getScaleY(), data.getScaleY());
	}

	private static void assertDefinition(RetroNpcDefinition def, RetroNpcData data)
	{
		String label = def.getId() + " " + def.getName();
		assertArrayEquals(label, def.getModels(), data.getRetroModelIds());
		assertArrayEquals(label, def.getOriginalColors(), data.getOriginalColors());
		assertArrayEquals(label, def.getReplacementColors(), data.getReplacementColors());
		// Sir Prysin's definition has no stance, so he keeps the 808 he stands in live
		int stance = def.getId() == 883 ? AnimationID.HUMAN_READY : def.getStanceAnimation();
		assertEquals(label, stance, data.getIdleAnimationId());
		assertEquals(label, def.getWalkAnimation(), data.getWalkAnimationId());
	}

	private static void assertChathead(Map<Integer, RetroNpcDefinition> defs, int defId, RetroNpcData data)
	{
		RetroNpcDefinition def = defs.get(defId);
		assertNotNull("2005 definition " + defId + " is missing", def);
		int[] expected = def.getAdditionalModels() == null || def.getAdditionalModels().length == 0
			? null : def.getAdditionalModels();
		assertArrayEquals("chathead of the archetype built from definition " + defId + " (" + def.getName() + ")",
			expected, data.getChatheadModelIds());
	}
}
