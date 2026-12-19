package com.retronpcswapper.cache;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.retronpcswapper.RetroNpcMapping;
import com.retronpcswapper.inject.*;
import net.runelite.api.gameval.AnimationID;
import net.runelite.cache.IndexType;
import net.runelite.cache.definitions.ModelDefinition;
import net.runelite.cache.definitions.SequenceDefinition;
import net.runelite.cache.definitions.loaders.ModelLoader;
import net.runelite.cache.fs.Archive;
import net.runelite.cache.fs.Store;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.junit.Assume.assumeTrue;

/**
 * Tests the clip-building half of the generator, which the decoder oracles in
 * {@link RetroFrameDecoderTest} do not reach.
 *
 * <p>{@link RetroClipReachTest} shows that a clip's ops land on groups the mesh has, but it is
 * indifferent to <em>which</em> frame ends up in <em>which</em> row - so a resample or row-ordering
 * bug would score 100% there and still animate wrongly in game, looking exactly like a decode
 * failure. The skeleton closes that gap: it is the one subject present in both caches with equal
 * frame counts, so the two build paths must agree row for row.
 */
public class RetroAssetGeneratorTest
{
	private static final File RETRO_CACHE_DIR = new File("retrocache/2005cache");
	private static final File NOV_CACHE_DIR = new File("retrocache/nov2005cache");

	/** Skeleton ready and walk - 2 and 8 frames in both caches. */
	private static final int[] SKELETON_SEQUENCES = {262, 259};

	/** BEAR_WALK through BEAR_DEATH - every 2005 bear sequence, with equal frame counts in both caches. */
	private static final int[] BEAR_SEQUENCES = {37, 38, 39, 40, 41, 42, 43, 44};

	/** FIREBIRD_* 114-118 and BIRD_* 341-345, left behind by the bird rework. */
	private static final int[] MISC_BIRD_SEQUENCES = {114, 115, 116, 117, 118, 341, 342, 343, 344, 345};

	/** CROW_WALK and the three crow idles, Nov-2005 only. */
	private static final int[] CROW_SEQUENCES = {1722, 1723, 1724, 1725};
	/** DOG_WALK through DOG_DEATH. */
	private static final int[] DOG_SEQUENCES = {74, 75, 76, 77, 78};

	private static final int WEREWOLF_MESH = 3557;
	private static final int[] WEREWOLF_SEQUENCES = {1079, 1080, 1081, 1082, 1083};

	/** BAT_WALK, BAT_ATTACK, BAT_PARRY, BAT_READY and BAT_DEATH. */
	private static final int[] BAT_SEQUENCES = {29, 30, 31, 35, 36};

	private static final int PENGUIN_MESH = 3003;

	private static final int SKAVID_MESH = 2999;
	/** SKAVID_WALK through SKAVID_DEATH. */
	private static final int[] SKAVID_SEQUENCES = {254, 255, 256, 257, 258};

	private static final int[] GOAT_KIT = {3783, 3785, 3787};
	/** SHEEP_WALK through SHEEP_DEATH. */
	private static final int[] SHEEP_SEQUENCES = {249, 250, 251, 252, 253};

	/** TERRORBIRD_WALK through TERRORBIRD_DEATH. */
	private static final int[] TERRORBIRD_SEQUENCES = {321, 322, 323, 324, 325};

	/** TERRORBIRD_MOUNTED_WALK through TERRORBIRD_MOUNTED_DEATH. */
	private static final int[] MOUNTED_TERRORBIRD_SEQUENCES = {326, 327, 328, 329, 330, 331};

	/**
	 * Checks the runtime merge against the generator's own, over real cache geometry.
	 * <p>
	 * The merge used to run here, storing the result under the first part's model id. That could
	 * not express an NPC family sharing a body mesh, so the bundle now stores parts individually and
	 * {@link RetroMeshMerger} joins them at spawn.
	 * <p>
	 * The two are no longer identical: the old merge concatenated the parts, and the
	 * runtime one welds coincident vertices the way the client does, so seams stretch rather than
	 * part. The concatenation stays as the reference the weld is checked against: the same faces
	 * with the same attributes, every corner at the same position, and exactly one vertex per
	 * distinct position the faces reach.
	 */
	@Test
	public void testTheRuntimeMergeMatchesTheGeneratorsOwn() throws Exception
	{
		assumeTrue("2005 cache not present at " + RETRO_CACHE_DIR, RETRO_CACHE_DIR.exists());

		RetroCacheReader retro = new RetroCacheReader(RETRO_CACHE_DIR);
		assertTrue("could not open the 2005 cache", retro.init());

		try
		{
			// The adult dragon, which shipped pre-merged, and the four-part fire giant, which is the
			// first NPC with more parts than the old path ever had to join
			assertMergesAgree(retro, 2853, 2854);
			assertMergesAgree(retro, 2870, 2864, 4991, 4990);
			// The metal dragon, whose third part carries no rig binding of its own
			assertMergesAgree(retro, 4986, 5022, 4987);
			// The King Black Dragon, which shares its body with the chromatic pair
			assertMergesAgree(retro, 2853, 2855);
		}
		finally
		{
			retro.close();
		}
	}

	private static void assertMergesAgree(RetroCacheReader retro, int... modelIds) throws Exception
	{
		List<ModelDefinition> definitions = new ArrayList<>();
		List<RetroMesh> parts = new ArrayList<>();
		for (int modelId : modelIds)
		{
			ModelDefinition definition = RetroAssetGenerator.decodeRetroModel(retro, modelId);
			assertNotNull("2005 model " + modelId, definition);
			definitions.add(definition);
			parts.add(RetroAssetGenerator.toMeshForTest(modelId, definition));
		}

		RetroMesh expected = RetroAssetGenerator.legacyToMesh(modelIds[0], definitions);
		RetroMesh actual = RetroMeshMerger.merge(modelIds[0], parts);

		String where = "merge of " + Arrays.toString(modelIds);
		assertEquals(where + " face count", expected.getFaceCount(), actual.getFaceCount());
		assertEquals(where + " priority", expected.getPriority(), actual.getPriority());

		assertArrayEquals(where + " colors", expected.getFaceColors(), actual.getFaceColors());
		assertArrayEquals(where + " render types",
			expected.getFaceRenderTypes(), actual.getFaceRenderTypes());
		assertArrayEquals(where + " transparencies",
			expected.getFaceTransparencies(), actual.getFaceTransparencies());
		assertArrayEquals(where + " priorities",
			expected.getFaceRenderPriorities(), actual.getFaceRenderPriorities());
		assertArrayEquals(where + " textures", expected.getFaceTextures(), actual.getFaceTextures());

		// Every corner of every face has to land where the concatenation put it, whichever merged
		// vertex now carries that position. And the vertex there has to carry the bone of the corner
		// that reached the position first - the body's, at a seam - which is the whole reason for
		// welding: a limb's faces stretch back to the body instead of parting from it.
		int[] expectedGroupOf = groupOfVertex(expected);
		int[] actualGroupOf = groupOfVertex(actual);
		Map<List<Float>, Integer> firstGroupAt = new HashMap<>();
		Set<List<Float>> positions = new HashSet<>();
		for (int face = 0; face < expected.getFaceCount(); face++)
		{
			int[][] corners = {
				{expected.getFaceIndices1()[face], actual.getFaceIndices1()[face]},
				{expected.getFaceIndices2()[face], actual.getFaceIndices2()[face]},
				{expected.getFaceIndices3()[face], actual.getFaceIndices3()[face]},
			};
			for (int corner = 0; corner < corners.length; corner++)
			{
				List<Float> want = position(expected, corners[corner][0]);
				assertEquals(where + " face " + face + " corner " + (corner + 1),
					want, position(actual, corners[corner][1]));
				positions.add(want);

				firstGroupAt.putIfAbsent(want, expectedGroupOf[corners[corner][0]]);
				assertEquals(where + " face " + face + " corner " + (corner + 1) + " group",
					(int) firstGroupAt.get(want), actualGroupOf[corners[corner][1]]);
			}
		}

		// One vertex per distinct position: nothing left unwelded, and nothing kept that no face uses
		assertEquals(where + " welded vertex count", positions.size(), actual.getVerticesCount());
		assertTrue(where + " should weld at least one seam",
			actual.getVerticesCount() < expected.getVerticesCount());
		assertEquals(where + " group count",
			expected.getVertexGroups().length, actual.getVertexGroups().length);
	}

	/** Per vertex, the group it is bound to, or -1 for none. */
	private static int[] groupOfVertex(RetroMesh mesh)
	{
		int[] groupOf = new int[mesh.getVerticesCount()];
		Arrays.fill(groupOf, -1);
		int[][] groups = mesh.getVertexGroups();
		for (int group = 0; group < groups.length; group++)
		{
			for (int vertex : groups[group])
			{
				groupOf[vertex] = group;
			}
		}
		return groupOf;
	}

	private static List<Float> position(RetroMesh mesh, int vertex)
	{
		return Arrays.asList(mesh.getVerticesX()[vertex], mesh.getVerticesY()[vertex],
			mesh.getVerticesZ()[vertex]);
	}

	/**
	 * A 2005 death sequence declares no duration for the frames that do the dying and an enormous
	 * hold on the corpse. Weighting by duration over that maps every live frame to the final 2005
	 * frame, so the NPC snaps straight to a corpse instead of falling - which is what shipped, for
	 * every death animation in the bundle, until the guards made it obvious.
	 */
	@Test
	public void testADeathSequenceDoesNotCollapseOntoItsFinalFrame()
	{
		int[] liveLengths = {8, 4, 4, 4, 14, 4, 3, 3, 3, 20000};
		int[] retroLengths = {0, 0, 0, 0, 0, 0, 0, 0, 0, 20000};

		int[] mapping = RetroAssetGenerator.resample(liveLengths, retroLengths, 10, 10);

		assertArrayEquals("equal frame counts must map straight through",
			new int[]{0, 1, 2, 3, 4, 5, 6, 7, 8, 9}, mapping);
	}

	/**
	 * A death plays once and then leaves a corpse, so a 2005 clip shorter than the modern animation
	 * it replaces should run at its own pace and hold - not stretch. The baby dragon is the case
	 * that showed it: nine 2005 frames spread over thirty-six live ones held every pose about
	 * sixteen ticks, against the five of the guard death that looks right.
	 */
	@Test
	public void testAShortDeathPlaysOnceAndThenHolds()
	{
		int[] liveLengths = new int[36];
		Arrays.fill(liveLengths, 4);
		liveLengths[35] = 200;
		int[] retroLengths = new int[9];
		retroLengths[8] = 20000;

		int[] mapping = RetroAssetGenerator.resample(liveLengths, retroLengths, 36, 9);

		assertArrayEquals("the 2005 frames must run a frame at a time",
			new int[]{0, 1, 2, 3, 4, 5, 6, 7, 8}, Arrays.copyOf(mapping, 9));

		for (int i = 9; i < mapping.length; i++)
		{
			assertEquals("and then hold the corpse", 8, mapping[i]);
		}
	}

	/** Equal frame counts are unaffected by the rule above, which is why guard death already worked. */
	@Test
	public void testADeathOfEqualLengthStillMapsStraightThrough()
	{
		int[] retroLengths = new int[10];
		retroLengths[9] = 20000;

		int[] mapping = RetroAssetGenerator.resample(
			new int[]{8, 4, 4, 4, 14, 4, 3, 3, 3, 20000}, retroLengths, 10, 10);

		assertArrayEquals(new int[]{0, 1, 2, 3, 4, 5, 6, 7, 8, 9}, mapping);
	}

	/** A cycle has no terminal hold, so it still stretches to cover the live sequence. */
	@Test
	public void testACycleStillStretches()
	{
		int[] mapping = RetroAssetGenerator.resample(
			new int[]{4, 4, 4, 4, 4, 4, 4, 4}, new int[]{0, 0}, 8, 2);

		assertArrayEquals(new int[]{0, 0, 0, 0, 1, 1, 1, 1}, mapping);
	}

	/** Real durations on both sides still weight by duration rather than by index. */
	@Test
	public void testCompleteDurationsStillWeightByDuration()
	{
		// The first 2005 frame is held three times as long as the second, so it should claim three
		// of the four live frames. Mapping by index would split them evenly instead.
		int[] mapping = RetroAssetGenerator.resample(
			new int[]{1, 1, 1, 1}, new int[]{3, 1}, 4, 2);

		assertArrayEquals(new int[]{0, 0, 0, 1}, mapping);
	}

	/**
	 * The 2006 mummy emerge, eight frames of three ticks, under a rework sequence of twenty frames of
	 * six: it keeps its own half second, shows the pose due as each live frame starts, and ends on
	 * its last pose instead of holding it for the two seconds left.
	 */
	@Test
	public void testAnOrphanedClipPlaysOnceInRealTimeAndEnds()
	{
		int[] liveLengths = new int[20];
		Arrays.fill(liveLengths, 6);
		int[] sourceLengths = new int[8];
		Arrays.fill(sourceLengths, 3);

		assertArrayEquals(new int[]{0, 2, 4, 6, 7}, RetroAssetGenerator.playOnce(liveLengths, sourceLengths));
	}

	/** Frames of equal length map straight through, with no pose added or dropped. */
	@Test
	public void testAnOrphanedClipOfEqualPaceMapsStraightThrough()
	{
		int[] liveLengths = new int[20];
		Arrays.fill(liveLengths, 6);
		int[] sourceLengths = new int[8];
		Arrays.fill(sourceLengths, 6);

		assertArrayEquals(new int[]{0, 1, 2, 3, 4, 5, 6, 7},
			RetroAssetGenerator.playOnce(liveLengths, sourceLengths));
	}

	@Test
	public void testRetroAndLiveClipPathsAgreeOnTheSkeleton() throws Exception
	{
		assertClipPathsAgree(SKELETON_SEQUENCES);
	}

	/**
	 * The fact the Bears category rests on: the live bears moved to the BEAR_REWORK family, but the
	 * 2005 sequences they left behind still hold the 2005 frames on the 2005 rig, so the cache path can
	 * play them on mesh 2966.
	 */
	@Test
	public void testRetroAndLiveClipPathsAgreeOnTheBear() throws Exception
	{
		assertClipPathsAgree(BEAR_SEQUENCES);
	}

	/** Misc Birds rests on these: the firebird and flying bird clips survive on their 2005 rigs. */
	@Test
	public void testRetroAndLiveClipPathsAgreeOnTheMiscBirds() throws Exception
	{
		assertClipPathsAgree(MISC_BIRD_SEQUENCES);
	}

	@Test
	public void testRetroAndLiveClipPathsAgreeOnTheNovCrows() throws Exception
	{
		assertClipPathsAgree(NOV_CACHE_DIR, CROW_SEQUENCES);
	}

	/** The land duck hides colour 127, which must be the flat water ripples and nothing else. */
	@Test
	public void testTheDuckRipplesAreItsOnlyWhiteFaces() throws Exception
	{
		assumeTrue("2005 cache not present at " + RETRO_CACHE_DIR, RETRO_CACHE_DIR.exists());
		RetroCacheReader retro = new RetroCacheReader(RETRO_CACHE_DIR);
		assertTrue(retro.init());
		try
		{
			ModelDefinition duck = RetroAssetGenerator.decodeRetroModel(retro, 2847);
			int ripples = 0;
			for (int f = 0; f < duck.faceCount; f++)
			{
				if (duck.faceColors[f] != 127)
				{
					continue;
				}
				ripples++;
				assertEquals("face " + f, 0, duck.vertexY[duck.faceIndices1[f]]);
				assertEquals("face " + f, 0, duck.vertexY[duck.faceIndices2[f]]);
				assertEquals("face " + f, 0, duck.vertexY[duck.faceIndices3[f]]);
			}
			assertEquals(30, ripples);
		}
		finally
		{
			retro.close();
		}
	}

	/** What Dark Beasts falls back on with the bundle off: live still plays the Temple guardian's 2005 frames. */
	@Test
	public void testRetroAndLiveClipPathsAgreeOnTheTempleGuardian() throws Exception
	{
		assertClipPathsAgree(NOV_CACHE_DIR, new int[]{16, 17, 18, 19, 20});
	}

	/** Every Misc Birds mesh but the duck is its 2005 self in live; {cache, mesh}. */
	@Test
	public void testTheCacheBackedBirdMeshesAreIdenticalInLive() throws Exception
	{
		File liveDir = RetroAssetGenerator.resolveLiveCacheDir();
		assumeTrue("live cache not present", liveDir != null);
		assumeTrue("2005 cache not present at " + RETRO_CACHE_DIR, RETRO_CACHE_DIR.exists());
		assumeTrue("Nov-2005 cache not present at " + NOV_CACHE_DIR, NOV_CACHE_DIR.exists());

		Object[][] meshes = {{RETRO_CACHE_DIR, 2850}, {RETRO_CACHE_DIR, 2861}, {RETRO_CACHE_DIR, 4836},
			{NOV_CACHE_DIR, 5443}, {NOV_CACHE_DIR, 6205}, {NOV_CACHE_DIR, 9462},
			// The Temple guardian, which the Dark Beast wears
			{NOV_CACHE_DIR, 2934}};
		try (Store store = new Store(liveDir))
		{
			store.load();
			for (Object[] row : meshes)
			{
				RetroCacheReader retro = new RetroCacheReader((File) row[0]);
				assertTrue("could not open " + row[0], retro.init());
				try
				{
					int id = (int) row[1];
					ModelDefinition old = RetroAssetGenerator.decodeRetroModel(retro, id);
					ModelDefinition live = loadLiveModel(store, id);
					assertEquals("vertices " + id, old.vertexCount, live.vertexCount);
					assertEquals("faces " + id, old.faceCount, live.faceCount);
					assertArrayEquals("x " + id, old.vertexX, live.vertexX);
					assertArrayEquals("y " + id, old.vertexY, live.vertexY);
					assertArrayEquals("z " + id, old.vertexZ, live.vertexZ);
					assertArrayEquals("colours " + id, old.faceColors, live.faceColors);
					assertArrayEquals("rig " + id, old.getVertexGroups(), live.getVertexGroups());
				}
				finally
				{
					retro.close();
				}
			}

			// The duck is not, which is why it is bundled
			RetroCacheReader feb = new RetroCacheReader(RETRO_CACHE_DIR);
			assertTrue(feb.init());
			try
			{
				assertNotEquals(RetroAssetGenerator.decodeRetroModel(feb, 2847).vertexCount,
					loadLiveModel(store, 2847).vertexCount);
			}
			finally
			{
				feb.close();
			}
		}
	}

	private static ModelDefinition loadLiveModel(Store store, int id) throws Exception
	{
		Archive archive = store.getIndex(IndexType.MODELS).getArchive(id);
		assertNotNull("live archive " + id, archive);
		return new ModelLoader().load(id, archive.decompress(store.getStorage().loadArchive(archive)));
	}

	/**
	 * Duck seqs 7-9 are keyed under carriers chosen by frame count: the 8-frame walk takes seq 7 frame
	 * for frame (24 cycles against 2005's 32, the closest carrier), 1014 takes seq 8 likewise, and
	 * 3468 plays seq 9 once and holds.
	 */
	@Test
	public void testDuckClipsMapOntoTheirCarriers() throws Exception
	{
		File liveDir = RetroAssetGenerator.resolveLiveCacheDir();
		assumeTrue("live cache not present", liveDir != null);
		assumeTrue("2005 cache not present at " + RETRO_CACHE_DIR, RETRO_CACHE_DIR.exists());

		RetroCacheReader retro = new RetroCacheReader(RETRO_CACHE_DIR);
		assertTrue("could not open the 2005 cache", retro.init());
		try (Store store = new Store(liveDir))
		{
			store.load();
			Map<Integer, RetroSeqDefinition> sequences = RetroAssetGenerator.decodeRetroSequences(retro);

			int[] straight = {0, 1, 2, 3, 4, 5, 6, 7};
			assertArrayEquals(straight, duckMapping(store, sequences, AnimationID.DUCK_REWORK_WALK, 7));
			assertArrayEquals(new int[]{0, 1, 2, 3, 4, 5, 6, 7, 8, 9},
				duckMapping(store, sequences, AnimationID.SEAGULL_DEFEND, 8));
			assertArrayEquals(new int[]{0, 0, 1, 2, 3, 4, 5, 6, 7, 8, 9},
				duckMapping(store, sequences, AnimationID.SEAGULL_ATTACK, 8));

			int[] death = duckMapping(store, sequences, AnimationID.DUCK_REWORK_DEATH, 9);
			assertArrayEquals(straight, Arrays.copyOf(death, 8));
			for (int i = 8; i < death.length; i++)
			{
				assertEquals("and then hold the corpse", 7, death[i]);
			}
		}
		finally
		{
			retro.close();
		}
	}

	private static int[] duckMapping(Store store, Map<Integer, RetroSeqDefinition> sequences, int liveId, int retroId)
		throws Exception
	{
		SequenceDefinition live = RetroAssetGenerator.loadSequence(store, liveId);
		RetroSeqDefinition old = sequences.get(retroId);
		return RetroAssetGenerator.resample(live.frameLengths, old.getFrameLengths(), live.frameIDs.length,
			old.getFrameCount());
	}

	/**
	 * The Kalphite deaths are 2005 clips keyed under longer modern sequences - 5 frames over 40, 13
	 * over 20, 7 over 34. Each must run through its own frames once and then hold the corpse, not
	 * collapse onto it or stretch.
	 */
	@Test
	public void testKalphiteDeathsPlayOnceAndHold() throws Exception
	{
		File liveDir = RetroAssetGenerator.resolveLiveCacheDir();
		assumeTrue("live cache not present", liveDir != null);
		assumeTrue("2005 cache not present at " + RETRO_CACHE_DIR, RETRO_CACHE_DIR.exists());

		RetroCacheReader retro = new RetroCacheReader(RETRO_CACHE_DIR);
		assertTrue("could not open the 2005 cache", retro.init());

		// modern id, 2005 sequence, 2005 frame count
		int[][] deaths = {
			{AnimationID.KALPHITE_UPDATE_DEATH, 1190, 5},
			{AnimationID.KALPHITE_UPDATE_QUEEN_DEATH, 1187, 13},
			{AnimationID.KALPHITE_UPDATE_FLYING_QUEEN_DEATH, 1182, 7}
		};

		try (Store store = new Store(liveDir))
		{
			store.load();

			RetroFrameIndex frames = RetroFrameDecoder.decodeAll(retro);
			Map<Integer, RetroSeqDefinition> sequences = RetroAssetGenerator.decodeRetroSequences(retro);
			Map<Integer, RetroRig> rigs = new LinkedHashMap<>();

			for (int[] death : deaths)
			{
				RetroClip clip = RetroAssetGenerator.buildRetroClip(
					store, death[0], death[1], frames, sequences, rigs);
				assertNotNull("clip " + death[0], clip);

				int retroCount = death[2];
				assertTrue("clip " + death[0] + " should be longer than its 2005 source",
					clip.getFrameCount() > retroCount);

				for (int frame = 1; frame < retroCount; frame++)
				{
					assertFalse("clip " + death[0] + " frame " + frame + " repeats the one before it",
						samePose(clip, frame - 1, frame));
				}
				for (int frame = retroCount; frame < clip.getFrameCount(); frame++)
				{
					assertTrue("clip " + death[0] + " frame " + frame + " must hold the corpse",
						samePose(clip, retroCount - 1, frame));
				}
			}
		}
		finally
		{
			retro.close();
		}
	}

	private static boolean samePose(RetroClip clip, int a, int b)
	{
		if (clip.getOpCount(a) != clip.getOpCount(b))
		{
			return false;
		}
		for (int op = 0; op < clip.getOpCount(a); op++)
		{
			if (clip.getTransform(a, op) != clip.getTransform(b, op)
				|| clip.getDx(a, op) != clip.getDx(b, op)
				|| clip.getDy(a, op) != clip.getDy(b, op)
				|| clip.getDz(a, op) != clip.getDz(b, op))
			{
				return false;
			}
		}
		return true;
	}

	/**
	 * What the Terrorbirds category rests on: nothing live plays 321-331 any more, but they still
	 * hold the 2005 frames. Live framemap 345 appends five transforms the bird clips never use.
	 */
	@Test
	public void testRetroAndLiveClipPathsAgreeOnTheTerrorbirds() throws Exception
	{
		assertClipPathsAgree(TERRORBIRD_SEQUENCES, true);
		assertClipPathsAgree(MOUNTED_TERRORBIRD_SEQUENCES, false);
	}

	/** What the Bats category rests on: the raids bats still play these, on the 2005 frames. */
	@Test
	public void testRetroAndLiveClipPathsAgreeOnTheBats() throws Exception
	{
		assertClipPathsAgree(BAT_SEQUENCES);
	}

	/** The giant bat and Death wing are their 2005 selves in live; the small bat is not, so it is bundled. */
	@Test
	public void testTheGiantBatMeshesAreIdenticalInLive() throws Exception
	{
		File liveDir = RetroAssetGenerator.resolveLiveCacheDir();
		assumeTrue("live cache not present", liveDir != null);
		assumeTrue("2005 cache not present at " + RETRO_CACHE_DIR, RETRO_CACHE_DIR.exists());

		RetroCacheReader retro = new RetroCacheReader(RETRO_CACHE_DIR);
		assertTrue(retro.init());
		try (Store store = new Store(liveDir))
		{
			store.load();
			for (int id : new int[]{2941, 2940})
			{
				ModelDefinition old = RetroAssetGenerator.decodeRetroModel(retro, id);
				ModelDefinition live = loadLiveModel(store, id);
				assertArrayEquals("x " + id, old.vertexX, live.vertexX);
				assertArrayEquals("y " + id, old.vertexY, live.vertexY);
				assertArrayEquals("z " + id, old.vertexZ, live.vertexZ);
				assertArrayEquals("colours " + id, old.faceColors, live.faceColors);
				assertArrayEquals("alpha " + id, old.faceTransparencies, live.faceTransparencies);
				assertArrayEquals("rig " + id, old.getVertexGroups(), live.getVertexGroups());
			}

			// Live 3782 lost the three pivot vertices and gained a 20-vertex shadow
			ModelDefinition bat = RetroAssetGenerator.decodeRetroModel(retro, 3782);
			assertEquals(237, bat.vertexCount);
			assertEquals(254, loadLiveModel(store, 3782).vertexCount);

			// Death wing's pairs chain: the reds go to black, then every black to grey
			short[] colors = RetroAssetGenerator.decodeRetroModel(retro, 2940).faceColors.clone();
			short[] find = RetroNpcMapping.DEATH_WING.getOriginalColors();
			short[] replace = RetroNpcMapping.DEATH_WING.getReplacementColors();
			for (int pair = 0; pair < find.length; pair++)
			{
				for (int face = 0; face < colors.length; face++)
				{
					if (colors[face] == find[pair])
					{
						colors[face] = replace[pair];
					}
				}
			}
			int grey = 0;
			int white = 0;
			for (short color : colors)
			{
				grey += color == 20 ? 1 : 0;
				white += color == 127 ? 1 : 0;
			}
			assertEquals(472, grey);
			assertEquals(6, white);
			assertEquals(478, colors.length);
		}
		finally
		{
			retro.close();
		}
	}

	/** What the Wolves category rests on: nothing live plays 74-78 any more, but they hold the 2005 frames. */
	@Test
	public void testRetroAndLiveClipPathsAgreeOnTheWolves() throws Exception
	{
		assertClipPathsAgree(DOG_SEQUENCES);
	}

	/**
	 * What the Werewolves category rests on. Live renumbered mesh 3557's vertex groups and moved its
	 * clips to a rig of their own, so the paths cannot be compared op for op; the poses can.
	 */
	@Test
	public void testLiveWerewolfClipsPoseTheMeshAsIn2005() throws Exception
	{
		assertEquals(Collections.emptyList(), liveClipsPosingTheMeshUnlike2005(WEREWOLF_MESH, WEREWOLF_SEQUENCES));
	}

	/**
	 * Why the penguin prefers the bundle: live still poses mesh 3003 as 2005 did on the walk, ready
	 * and attack, but by Sep-2006 the death had gained a whole-body move (transforms 21 and 22) and
	 * the rig's lean (4 and 6) had taken in groups 10 and 11, which changes the block.
	 */
	@Test
	public void testThePenguinDeathAndBlockWereEditedAfter2005() throws Exception
	{
		assertEquals(Collections.emptyList(),
			liveClipsPosingTheMeshUnlike2005(PENGUIN_MESH, new int[]{234, 235, 237}));
		assertEquals(Arrays.asList(236, 238), liveClipsPosingTheMeshUnlike2005(PENGUIN_MESH, new int[]{236, 238}));
	}

	/**
	 * Why the skavids need the bundle: the Dec-2006 skavid kept 254-258 and took them to its own rig,
	 * so every one poses mesh 2999 a few units out.
	 */
	@Test
	public void testLiveSkavidClipsNoLongerFitThe2005Mesh() throws Exception
	{
		assertEquals(Arrays.asList(254, 255, 256, 257, 258),
			liveClipsPosingTheMeshUnlike2005(SKAVID_MESH, SKAVID_SEQUENCES));
	}

	/** The sequences that pose the mesh differently in live, on any frame. */
	private static List<Integer> liveClipsPosingTheMeshUnlike2005(int meshId, int[] sequenceIds) throws Exception
	{
		File liveDir = RetroAssetGenerator.resolveLiveCacheDir();
		assumeTrue("live cache not present", liveDir != null);
		assumeTrue("2005 cache not present at " + RETRO_CACHE_DIR, RETRO_CACHE_DIR.exists());

		RetroCacheReader retro = new RetroCacheReader(RETRO_CACHE_DIR);
		assertTrue("could not open the 2005 cache", retro.init());

		try (Store store = new Store(liveDir))
		{
			store.load();

			RetroMesh retroMesh = RetroAssetGenerator.toMeshForTest(meshId,
				RetroAssetGenerator.decodeRetroModel(retro, meshId));
			RetroMesh liveMesh = RetroAssetGenerator.toMeshForTest(meshId,
				loadLiveModel(store, meshId));
			int count = retroMesh.getVerticesCount();
			assertEquals("vertex count", count, liveMesh.getVerticesCount());
			assertArrayEquals("rest x", retroMesh.getVerticesX(), liveMesh.getVerticesX(), 0f);
			assertArrayEquals("rest y", retroMesh.getVerticesY(), liveMesh.getVerticesY(), 0f);
			assertArrayEquals("rest z", retroMesh.getVerticesZ(), liveMesh.getVerticesZ(), 0f);

			RetroFrameIndex frames = RetroFrameDecoder.decodeAll(retro);
			Map<Integer, RetroSeqDefinition> sequences = RetroAssetGenerator.decodeRetroSequences(retro);
			Map<Integer, RetroRig> rigs = new LinkedHashMap<>();
			RetroSkinner skinner = new RetroSkinner();
			float[][] was = new float[3][count];
			float[][] now = new float[3][count];
			List<Integer> differing = new ArrayList<>();

			for (int sequenceId : sequenceIds)
			{
				boolean same = true;
				RetroClip live = RetroAssetGenerator.buildClip(store, sequenceId, rigs);
				RetroClip retroClip =
					RetroAssetGenerator.buildRetroClip(store, sequenceId, frames, sequences, rigs);
				assertNotNull("live clip " + sequenceId, live);
				assertNotNull("2005 clip " + sequenceId, retroClip);
				assertEquals("sequence " + sequenceId + " frame count",
					live.getFrameCount(), retroClip.getFrameCount());

				for (int frame = 0; frame < live.getFrameCount(); frame++)
				{
					String where = "sequence " + sequenceId + " frame " + frame;
					assertTrue(where + " 2005 pose", skinner.pose(retroMesh, rigs.get(retroClip.getRigId()),
						retroClip, frame, was[0], was[1], was[2]));
					assertTrue(where + " live pose", skinner.pose(liveMesh, rigs.get(live.getRigId()),
						live, frame, now[0], now[1], now[2]));
					for (int axis = 0; axis < 3; axis++)
					{
						same &= Arrays.equals(was[axis], now[axis]);
					}
				}
				if (!same)
				{
					differing.add(sequenceId);
				}
			}
			return differing;
		}
		finally
		{
			retro.close();
		}
	}

	/**
	 * What the Goats category rests on. Nov-2005 renumbered the sheep rig and rebound the kit to it;
	 * live holds those clips and meshes as Nov left them, so the Feb copies no longer match.
	 */
	@Test
	public void testLiveSheepClipsAndGoatKitAreTheirNov2005Selves() throws Exception
	{
		assertClipPathsAgree(NOV_CACHE_DIR, SHEEP_SEQUENCES);

		File liveDir = RetroAssetGenerator.resolveLiveCacheDir();
		RetroCacheReader nov = new RetroCacheReader(NOV_CACHE_DIR);
		assertTrue(nov.init());
		try (Store store = new Store(liveDir))
		{
			store.load();
			for (int id : GOAT_KIT)
			{
				ModelDefinition old = RetroAssetGenerator.decodeRetroModel(nov, id);
				ModelDefinition live = loadLiveModel(store, id);
				assertArrayEquals("x " + id, old.vertexX, live.vertexX);
				assertArrayEquals("y " + id, old.vertexY, live.vertexY);
				assertArrayEquals("z " + id, old.vertexZ, live.vertexZ);
				assertArrayEquals("colours " + id, old.faceColors, live.faceColors);
				assertArrayEquals("alpha " + id, old.faceTransparencies, live.faceTransparencies);
				assertArrayEquals("rig " + id, old.getVertexGroups(), live.getVertexGroups());
			}
		}
		finally
		{
			nov.close();
		}

		assertEquals(Arrays.asList(249, 250, 251, 252, 253),
			liveClipsPosingTheMeshUnlike2005(GOAT_KIT[0], SHEEP_SEQUENCES));
	}

	/** Penguin 3003 and skavid 2999 are their 2005 selves in live. */
	@Test
	public void testThePenguinAndSkavidMeshesAreIdenticalInLive() throws Exception
	{
		File liveDir = RetroAssetGenerator.resolveLiveCacheDir();
		assumeTrue("live cache not present", liveDir != null);
		assumeTrue("2005 cache not present at " + RETRO_CACHE_DIR, RETRO_CACHE_DIR.exists());

		RetroCacheReader retro = new RetroCacheReader(RETRO_CACHE_DIR);
		assertTrue(retro.init());
		try (Store store = new Store(liveDir))
		{
			store.load();
			for (int id : new int[]{PENGUIN_MESH, SKAVID_MESH})
			{
				ModelDefinition old = RetroAssetGenerator.decodeRetroModel(retro, id);
				ModelDefinition live = loadLiveModel(store, id);
				assertArrayEquals("x " + id, old.vertexX, live.vertexX);
				assertArrayEquals("y " + id, old.vertexY, live.vertexY);
				assertArrayEquals("z " + id, old.vertexZ, live.vertexZ);
				assertArrayEquals("colours " + id, old.faceColors, live.faceColors);
				assertArrayEquals("alpha " + id, old.faceTransparencies, live.faceTransparencies);
				assertArrayEquals("rig " + id, old.getVertexGroups(), live.getVertexGroups());
			}
		}
		finally
		{
			retro.close();
		}
	}

	private static void assertClipPathsAgree(int[] sequenceIds) throws Exception
	{
		assertClipPathsAgree(RETRO_CACHE_DIR, sequenceIds, false);
	}

	private static void assertClipPathsAgree(File cacheDir, int[] sequenceIds) throws Exception
	{
		assertClipPathsAgree(cacheDir, sequenceIds, false);
	}

	private static void assertClipPathsAgree(int[] sequenceIds, boolean liveRigMayAppend) throws Exception
	{
		assertClipPathsAgree(RETRO_CACHE_DIR, sequenceIds, liveRigMayAppend);
	}

	/** @param liveRigMayAppend the live rig may carry transforms past the end of the 2005 one */
	private static void assertClipPathsAgree(File cacheDir, int[] sequenceIds, boolean liveRigMayAppend)
		throws Exception
	{
		File liveDir = RetroAssetGenerator.resolveLiveCacheDir();
		assumeTrue("live cache not present", liveDir != null);
		assumeTrue("2005 cache not present at " + cacheDir, cacheDir.exists());

		RetroCacheReader retro = new RetroCacheReader(cacheDir);
		assertTrue("could not open the 2005 cache", retro.init());

		try (Store store = new Store(liveDir))
		{
			store.load();

			RetroFrameIndex frames = RetroFrameDecoder.decodeAll(retro);
			Map<Integer, RetroSeqDefinition> sequences = RetroAssetGenerator.decodeRetroSequences(retro);
			Map<Integer, RetroRig> rigs = new LinkedHashMap<>();

			for (int sequenceId : sequenceIds)
			{
				RetroClip live = RetroAssetGenerator.buildClip(store, sequenceId, rigs);
				RetroClip retroClip =
					RetroAssetGenerator.buildRetroClip(store, sequenceId, frames, sequences, rigs);

				assertNotNull("live clip " + sequenceId, live);
				assertNotNull("2005 clip " + sequenceId, retroClip);

				// The rig ids differ by construction - an embedded 2005 framemap has no id, so it
				// gets a synthetic one - but the transforms they address are the same rig
				RetroRig liveRig = rigs.get(live.getRigId());
				RetroRig retroRig = rigs.get(retroClip.getRigId());
				if (liveRigMayAppend)
				{
					assertTrue("sequence " + sequenceId + " transform count",
						liveRig.getTransformCount() >= retroRig.getTransformCount());
				}
				else
				{
					assertEquals("sequence " + sequenceId + " transform count",
						liveRig.getTransformCount(), retroRig.getTransformCount());
				}
				for (int t = 0; t < retroRig.getTransformCount(); t++)
				{
					assertEquals("sequence " + sequenceId + " transform " + t + " type",
						liveRig.getType(t), retroRig.getType(t));
					assertArrayEquals("sequence " + sequenceId + " transform " + t + " groups",
						liveRig.getGroups(t), retroRig.getGroups(t));
				}

				assertEquals("sequence " + sequenceId + " frame count",
					live.getFrameCount(), retroClip.getFrameCount());

				for (int frame = 0; frame < live.getFrameCount(); frame++)
				{
					String where = "sequence " + sequenceId + " frame " + frame;
					assertEquals(where + " op count",
						live.getOpCount(frame), retroClip.getOpCount(frame));

					for (int op = 0; op < live.getOpCount(frame); op++)
					{
						assertEquals(where + " op " + op + " transform",
							live.getTransform(frame, op), retroClip.getTransform(frame, op));
						assertEquals(where + " op " + op + " dx",
							live.getDx(frame, op), retroClip.getDx(frame, op));
						assertEquals(where + " op " + op + " dy",
							live.getDy(frame, op), retroClip.getDy(frame, op));
						assertEquals(where + " op " + op + " dz",
							live.getDz(frame, op), retroClip.getDz(frame, op));
					}
				}

				System.out.println("sequence " + sequenceId + ": 2005 and live clip paths agree over "
					+ live.getFrameCount() + " frames");
			}
		}
		finally
		{
			retro.close();
		}
	}

	@Test
	public void testAKeyedSpecTakesMeshesAndClipsFromOneRetroCache()
	{
		int base = RetroAssetBundle.NOV_HUMAN_KEY_BASE;
		RetroAssetGenerator.Spec.keyed("ok", base, RetroAssetGenerator.Source.RETRO_NOV,
			RetroAssetGenerator.Source.RETRO_NOV, new int[]{4014}, new int[]{808});

		// A Nov mesh on a clip from any other cache is the rig mismatch the namespace keeps out
		assertRejects(IllegalArgumentException.class, () -> RetroAssetGenerator.Spec.keyed("mixed", base,
			RetroAssetGenerator.Source.RETRO_NOV, RetroAssetGenerator.Source.RETRO,
			new int[]{4014}, new int[]{808}));
		assertRejects(IllegalArgumentException.class, () -> RetroAssetGenerator.Spec.keyed("live", base,
			RetroAssetGenerator.Source.LIVE, RetroAssetGenerator.Source.LIVE,
			new int[]{4014}, new int[]{808}));
		// An id past the base would land in the next range up
		assertRejects(IllegalArgumentException.class, () -> RetroAssetGenerator.Spec.keyed("overflow", base,
			RetroAssetGenerator.Source.RETRO_NOV, RetroAssetGenerator.Source.RETRO_NOV,
			new int[]{base + 1}, new int[]{808}));
	}

	@Test
	public void testTwoDifferentRigsCannotShareAnId() throws Exception
	{
		Map<Integer, RetroRig> rigs = new HashMap<>();
		RetroRig feb = new RetroRig(100_083, new int[]{0, 1}, new int[][]{{0}, {1, 2}});
		RetroAssetGenerator.registerRig(rigs, feb);

		// The same skeleton again is harmless - two files can hold it
		RetroAssetGenerator.registerRig(rigs, new RetroRig(100_083, new int[]{0, 1}, new int[][]{{0}, {1, 2}}));
		assertSame(feb, rigs.get(100_083));

		// A re-authored one at the same id is what a silent first-wins used to hide
		assertRejects(java.io.IOException.class, () -> RetroAssetGenerator.registerRig(rigs,
			new RetroRig(100_083, new int[]{0, 1}, new int[][]{{0}, {1, 7}})));
	}

	private interface Attempt
	{
		void run() throws Exception;
	}

	private static void assertRejects(Class<? extends Exception> expected, Attempt attempt)
	{
		try
		{
			attempt.run();
		}
		catch (Exception e)
		{
			assertTrue("expected " + expected.getSimpleName() + ", got " + e, expected.isInstance(e));
			return;
		}
		fail("expected " + expected.getSimpleName());
	}

	@Test
	public void testResampleIsIdentityWhenTheCountsMatch()
	{
		int[] lengths = {4, 2, 2, 6};
		assertArrayEquals(new int[]{0, 1, 2, 3},
			RetroAssetGenerator.resample(lengths, lengths, 4, 4));
	}

	@Test
	public void testResampleStretchesAShortClipOverALongSequence()
	{
		int[] live = {1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1};
		int[] retro = {1, 1, 1, 1, 1, 1, 1, 1};

		assertArrayEquals(new int[]{0, 0, 1, 1, 2, 2, 3, 3, 4, 4, 5, 5, 6, 6, 7, 7},
			RetroAssetGenerator.resample(live, retro, 16, 8));
	}

	@Test
	public void testResampleFollowsDurationsRatherThanIndices()
	{
		// The 2005 clip spends three quarters of its cycle on frame 0, so most live frames should
		// land there - which an index-proportional mapping would not do
		int[] live = {1, 1, 1, 1};
		int[] retro = {3, 1};

		assertArrayEquals(new int[]{0, 0, 0, 1},
			RetroAssetGenerator.resample(live, retro, 4, 2));
	}

	@Test
	public void testResampleFallsBackToIndicesWithoutDurations()
	{
		assertArrayEquals(new int[]{0, 0, 1, 1, 2, 2},
			RetroAssetGenerator.resample(null, null, 6, 3));
	}
}
