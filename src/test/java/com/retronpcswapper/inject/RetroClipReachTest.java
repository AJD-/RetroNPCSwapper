package com.retronpcswapper.inject;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import com.retronpcswapper.RetroNpcData;
import com.retronpcswapper.RetroNpcMapping;
import com.retronpcswapper.RetroNpcSwapperPlugin;
import org.junit.Test;
import static org.junit.Assert.*;

/**
 * Measures the shipped bundle rather than the caches it was built from: for every clip, the share
 * of its transform ops that land on a vertex group the mesh actually has.
 *
 * <p>This is the metric that caught the problem in the first place. Live rig 1080 scored 47-54% on
 * the 2005 dragon mesh and live 1078 scored 57-68% on the demons, against 96-97% for the skeleton
 * on its own rig - the frames behind those surviving sequence ids had been re-authored for the
 * modern skeletons. With the 2005 frames the dragons and demons should now score like the skeleton.
 *
 * <p>Two traps this deliberately does not fall into. Reach alone is trivially 100% for a clip on a
 * small framemap, since its few low-numbered groups exist in any mesh - so coverage, the share of
 * the mesh's own groups the clip ever moves, is measured too. And group ids carry no semantics, so
 * neither number can prove a rig is <em>right</em>; they only rule out gross mismatch. The in-game
 * look is still the only pass.
 */
public class RetroClipReachTest
{
	/**
	 * Well below the skeleton's 96-97% so honest variation between clips does not fail the build,
	 * and far above the 47-68% a re-authored rig scored.
	 */
	private static final int MINIMUM_PERCENT = 85;

	/** The old model format's "no bone" group, which no 2005 rig names. */
	private static final int NO_BONE = 255;

	/**
	 * Clips the default floor does not fit, and why. Each of these is a structural property of the
	 * subject rather than a weak result, so the number is a regression tripwire - it says "this got
	 * worse" - and never a validation.
	 *
	 * <p>Giant sequence 130 is four frames and twelve ops in total, so two ops landing elsewhere
	 * reads as 83%. That is noise on a tiny sample, not the 47-68% signature of a rig mismatch.
	 *
	 * <p>The guard sequences are the harder case. Their rig is the 2005 <em>player</em> rig, which
	 * addresses every equipment slot a player can wear - hair, beard, cape, weapon, shield - while a
	 * guard wears seven or nine parts using about 35 groups. A large share of the ops in any player animation
	 * therefore targets slots this NPC simply does not have, and no correct pairing of a partial kit
	 * with a full player animation can approach the skeleton's 96%. Measured against the modern rig
	 * these same meshes score 48-63%, against the 2005 rig 65-80%, so the 2005 clips are the better
	 * fit on every sequence - but reach cannot prove the pairing is right here, only an in-game look
	 * can. Walk (819) has the thinnest margin, 65% against 60%.
	 *
	 * <p>All twenty-six measured. Pose and death: 808 79%, 819 65%, 836 70%. Shield block 1156 70%.
	 * Sword 386 75%, 387 74%, 388 75%, 389 76%, 390 70%, 391 71%, 392 75%. Axe 393 77%, 394 79%,
	 * 395 78%, 396 75%, 397 80%, 398 80%, 399 81%. Blunt 400 75%, 401 77%, 402 75%, 403 80%,
	 * 404 75%. Unarmed 422 80%, 423 70%, 424 76%. All four weapon sets sit in the same band, which
	 * is the result wanted, and 819 is still the thinnest margin of the lot. The Ardougne kit scores
	 * identically to the town guard on every clip they share, despite sharing only one mesh with it
	 * - both are 2005 human kit covering the same joints, which is why one floor serves all of them.
	 *
	 * <p>The skeleton mage is the same kit again and lands in the same band: 808 74%, 819 71%,
	 * 836 71%, 422 74%, 423 73%, 424 76%, and its own cast 711 70% on framemap 100072.
	 *
	 * <p>The elves are six more kits of it, and land in the band too. Bow elf: 813 75%, 426 76%.
	 * Pike elf: 813 78%, spear 428-431 68-73%, scythe 435-440 72-77%. Walk 819 is again the
	 * thinnest, 61-77% across the kits, with Eluned's kit the lowest. Bow 426 is not an overlay despite
	 * its interleave list: it rides the shared 100082 rig and covers 60-67% of each kit's groups, level
	 * with the stance and the blocks. Arianwyn's cloak 4027 and Eluned's 4031 bind groups out to 88
	 * and 90, well past the guards' [0..36], and the player rig still addresses every one of them.
	 *
	 * <p>Elena is two more Feb kits on the guards' clips: 808 79-88%, 819 65-79%, 836 70-82%.
	 *
	 * <p>The Lletya elves are the Nov-2005 kit on the Nov human rig, 200082/200083, which that build
	 * re-authored: 808 72-78%, 836 64-73%, the combat families 66-75%, all in the same band as the
	 * Feb kits on the Feb rig. Walk 819 is again the thinnest, 59-74%, and lowest on the female kits
	 * built around head 4030 - Oronwen, Arvel, Kelyn, Mawrth and the female banker - which is where
	 * Eluned's Feb kit sits on the Feb walk too.
	 */
	private static final Map<Integer, Integer> CLIP_FLOORS = new HashMap<>();

	/** Where the Nov-2005 human kit sits in the bundle, see {@link RetroAssetBundle#NOV_HUMAN_KEY_BASE}. */
	private static final int NOV = RetroAssetBundle.NOV_HUMAN_KEY_BASE;

	static
	{
		CLIP_FLOORS.put(130, 80);
		// Kalphite hatching on the worker mesh the larva shares, 84%. The worker's smaller body has
		// no slice for some of rig 100282's groups, and its every clip sits at 88-92% for the same
		// reason; this one simply moves more of them. The same clip reaches 90-100% on the bigger
		// ground meshes
		CLIP_FLOORS.put(1188, 80);
		for (int humanClip : new int[]{808, 819, 836, 1156,
			386, 387, 388, 389, 390, 391, 392,
			393, 394, 395, 396, 397, 398, 399,
			400, 401, 402, 403, 404,
			422, 423, 424, 711, 716, 717, 718, 1078,
			813, 425, 426, 428, 429, 430, 431, 435, 436, 437, 438, 439, 440})
		{
			CLIP_FLOORS.put(humanClip, 60);
		}
		// The Nov-2005 copies of the human clips the Lletya elves and the jail mugger play, held to the same floor. The
		// walk alone gets 55: on the female kits built around head 4030 it lands at 59%, the same
		// thin margin Eluned's Feb kit has on the Feb walk
		for (int humanClip : new int[]{808, 819, 836, 422, 423, 424, 425, 426, 428, 429, 430, 431,
			435, 436, 437, 438, 439, 440, 2701})
		{
			CLIP_FLOORS.put(NOV + humanClip, 60);
		}
		CLIP_FLOORS.put(NOV + 819, 55);
		// The cave goblin stance and walk. Every legged kit reaches 100%; Mistag and Ur-tag wear a robe
		// with no legs mesh, so the leg ops land on nothing: Mistag 83% and 87%, Ur-tag 66% and 74%
		CLIP_FLOORS.put(NOV + 1783, 65);
		CLIP_FLOORS.put(NOV + 1784, 70);
	}

	/**
	 * Which mesh each clip animates. A clip is only meaningful against the mesh it was built for,
	 * and for a multi-part NPC that means the merged mesh - measuring a head clip against a
	 * body-only part would report a mismatch that is really just the missing half.
	 */
	private static final int[][] CLIP_MESHES = {
		{262, 2944}, {259, 2944},
		{79, 2853, 2854}, {80, 2853, 2854}, {89, 2853, 2854},
		{90, 2853, 2854}, {91, 2853, 2854}, {92, 2853, 2854},
		// The firebreath set. 81 lands at 100%, 82/83/84 at 90-91% - some of their ops address
		// groups a one-headed dragon does not have. That used to be a guess off the
		// ALL/LEFT/RIGHT/MIDDLE naming; the King Black Dragon rows below measure it, since the same
		// three clips reach 100% on the three-headed mesh and their coverage rises from 38 groups
		// to 44. Either way it is nowhere near the 47-68% signature of a rig mismatch, and the
		// coverage matches the melee clips, which is what says these are full-body animations
		// rather than overlays.
		{81, 2853, 2854}, {82, 2853, 2854}, {83, 2853, 2854}, {84, 2853, 2854},
		// The metal dragons - one merged mesh for bronze, iron and steel - on the same rig and the
		// same clips as the chromatic pair, and scoring the same.
		{79, 4986, 5022, 4987}, {80, 4986, 5022, 4987}, {89, 4986, 5022, 4987},
		{90, 4986, 5022, 4987}, {91, 4986, 5022, 4987}, {92, 4986, 5022, 4987},
		{81, 4986, 5022, 4987}, {82, 4986, 5022, 4987}, {83, 4986, 5022, 4987},
		{84, 4986, 5022, 4987},
		// The King Black Dragon: the same body 2853 as the chromatics wearing the three-headed head
		// 2855. The six extra groups that head brings are what 82/83/84 were missing above - here
		// all four firebreath clips reach 100%.
		{79, 2853, 2855}, {80, 2853, 2855}, {89, 2853, 2855},
		{90, 2853, 2855}, {91, 2853, 2855}, {92, 2853, 2855},
		{81, 2853, 2855}, {82, 2853, 2855}, {83, 2853, 2855}, {84, 2853, 2855},
		{63, 2943}, {64, 2943}, {65, 2943}, {66, 2943}, {67, 2943}, {69, 2943},
		{68, 2942},
		// Agrith Naar's Nov mesh on the Feb demon clips
		{63, 9990}, {64, 9990}, {65, 9990}, {66, 9990}, {67, 9990}, {68, 9990}, {69, 9990},
		{168, 2887}, {169, 2887}, {170, 2887}, {171, 2887}, {172, 2887},
		{21, 2998}, {25, 2998}, {26, 2998}, {27, 2998}, {28, 2998},
		// The giant family: one shared body, a variant head, and props on the fire and moss giants
		{127, 2870, 2862}, {128, 2870, 2862}, {129, 2870, 2862},
		{130, 2870, 2862}, {131, 2870, 2862},
		// The cow body and its 11-face companion, and the undead cow, which is one mesh on the same
		// 2005 cow rig and shares all five clips.
		//
		// The two-part cow reached 100% on all five until the merge started welding, and now reaches
		// 58 97%, 59 96%, 60 96%, 61 96%, 62 96%. The missing ops are all transform 0, the root
		// pivot, whose only group 0 is three vertices at (6, 0, 4) that no face names. The client's
		// merge drops unreferenced vertices, so the pivot falls back to the op's own offset - a
		// shift of a few units against a 128-unit tile.
		{58, 3341, 3342}, {59, 3341, 3342}, {60, 3341, 3342},
		{61, 3341, 3342}, {62, 3341, 3342},
		// Sheep: shorn kit, then woolly
		{249, 3783, 3786, 3787}, {250, 3783, 3786, 3787}, {251, 3783, 3786, 3787},
		{252, 3783, 3786, 3787}, {253, 3783, 3786, 3787},
		{249, 3786, 3784, 3787}, {250, 3786, 3784, 3787}, {251, 3786, 3784, 3787},
		{252, 3786, 3784, 3787}, {253, 3786, 3784, 3787},
		// The Feb-2005 unicorn
		{288, 2933}, {289, 2933}, {290, 2933}, {291, 2933}, {292, 2933},
		// The dog family, and the house guard dog with its collar
		{74, 2935}, {75, 2935}, {76, 2935}, {77, 2935}, {78, 2935},
		{74, 2936}, {75, 2936}, {76, 2936}, {77, 2936}, {78, 2936},
		{74, 4397}, {75, 4397}, {76, 4397}, {77, 4397}, {78, 4397},
		{74, 4983}, {75, 4983}, {76, 4983}, {77, 4983}, {78, 4983},
		{74, 4984}, {75, 4984}, {76, 4984}, {77, 4984}, {78, 4984},
		{74, 6503}, {75, 6503}, {76, 6503}, {77, 6503}, {78, 6503},
		{74, 2936, 14106}, {75, 2936, 14106}, {76, 2936, 14106}, {77, 2936, 14106}, {78, 2936, 14106},
		// The small bat
		{29, 3782}, {30, 3782}, {31, 3782}, {35, 3782}, {36, 3782},
		// The Lost Tribe cave goblins, Nov-2005, a kit at a time
		// cave goblin
		{NOV + 1783, NOV + 5781, NOV + 5782, NOV + 5783, NOV + 5784},
		{NOV + 1784, NOV + 5781, NOV + 5782, NOV + 5783, NOV + 5784},
		{NOV + 1785, NOV + 5781, NOV + 5782, NOV + 5783, NOV + 5784},
		{NOV + 1786, NOV + 5781, NOV + 5782, NOV + 5783, NOV + 5784},
		{NOV + 1787, NOV + 5781, NOV + 5782, NOV + 5783, NOV + 5784},
		// miner
		{NOV + 1783, NOV + 6936, NOV + 5782, NOV + 5783, NOV + 5784, NOV + 6942},
		{NOV + 1784, NOV + 6936, NOV + 5782, NOV + 5783, NOV + 5784, NOV + 6942},
		{NOV + 1785, NOV + 6936, NOV + 5782, NOV + 5783, NOV + 5784, NOV + 6942},
		{NOV + 1786, NOV + 6936, NOV + 5782, NOV + 5783, NOV + 5784, NOV + 6942},
		{NOV + 1787, NOV + 6936, NOV + 5782, NOV + 5783, NOV + 5784, NOV + 6942},
		{NOV + 2118, NOV + 6936, NOV + 5782, NOV + 5783, NOV + 5784, NOV + 6942},
		// spear guard and Kazgar
		{NOV + 2124, NOV + 6934, NOV + 6937, NOV + 5783, NOV + 5784, NOV + 6943},
		{NOV + 2119, NOV + 6934, NOV + 6937, NOV + 5783, NOV + 5784, NOV + 6943},
		{NOV + 2120, NOV + 6934, NOV + 6937, NOV + 5783, NOV + 5784, NOV + 6943},
		{NOV + 2121, NOV + 6934, NOV + 6937, NOV + 5783, NOV + 5784, NOV + 6943},
		{NOV + 1787, NOV + 6934, NOV + 6937, NOV + 5783, NOV + 5784, NOV + 6943},
		// club guard
		{NOV + 2124, NOV + 6934, NOV + 6937, NOV + 5783, NOV + 5784, NOV + 6941},
		{NOV + 2119, NOV + 6934, NOV + 6937, NOV + 5783, NOV + 5784, NOV + 6941},
		{NOV + 2123, NOV + 6934, NOV + 6937, NOV + 5783, NOV + 5784, NOV + 6941},
		{NOV + 2121, NOV + 6934, NOV + 6937, NOV + 5783, NOV + 5784, NOV + 6941},
		{NOV + 1787, NOV + 6934, NOV + 6937, NOV + 5783, NOV + 5784, NOV + 6941},
		// Mistag
		{NOV + 1783, NOV + 6933, NOV + 6938, NOV + 6940, NOV + 5784},
		{NOV + 1784, NOV + 6933, NOV + 6938, NOV + 6940, NOV + 5784},
		// Mistag in the cutscene
		{NOV + 1783, NOV + 5781, NOV + 6938, NOV + 6940, NOV + 5784},
		{NOV + 1784, NOV + 5781, NOV + 6938, NOV + 6940, NOV + 5784},
		// Ur-tag
		{NOV + 1783, NOV + 6935, NOV + 6939, NOV + 5784},
		{NOV + 1784, NOV + 6935, NOV + 6939, NOV + 5784},
		// The Thing, Dec-2006
		{3568, 14084, 14085}, {3569, 14084, 14085}, {3570, 14084, 14085},
		// The Dec-2006 mummies, a body at a time: their own clips, then the 2006 emerge under both
		// sets of modern ids
		{1925, 6277}, {1926, 6277}, {1927, 6277}, {1928, 6277}, {1929, 6277},
		{5559, 6277}, {5560, 6277}, {5561, 6277}, {5562, 6277},
		{1930, 6277}, {1931, 6277}, {1932, 6277}, {1933, 6277},
		{1925, 6278}, {1926, 6278}, {1927, 6278}, {1928, 6278}, {1929, 6278},
		{5559, 6278}, {5560, 6278}, {5561, 6278}, {5562, 6278},
		{1930, 6278}, {1931, 6278}, {1932, 6278}, {1933, 6278},
		{1925, 6279}, {1926, 6279}, {1927, 6279}, {1928, 6279}, {1929, 6279},
		{5559, 6279}, {5560, 6279}, {5561, 6279}, {5562, 6279},
		{1930, 6279}, {1931, 6279}, {1932, 6279}, {1933, 6279},
		{1925, 6280}, {1926, 6280}, {1927, 6280}, {1928, 6280}, {1929, 6280},
		{5559, 6280}, {5560, 6280}, {5561, 6280}, {5562, 6280},
		{1930, 6280}, {1931, 6280}, {1932, 6280}, {1933, 6280},
		{1925, 6281}, {1926, 6281}, {1927, 6281}, {1928, 6281}, {1929, 6281},
		{5559, 6281}, {5560, 6281}, {5561, 6281}, {5562, 6281},
		{1930, 6281}, {1931, 6281}, {1932, 6281}, {1933, 6281},
		{58, 5237}, {59, 5237}, {60, 5237}, {61, 5237}, {62, 5237},
		// The November 2005 dairy cow, body and stool, on the live chewing clip that is still its
		// own (DairyCowFramesTest). It reaches 95%: the 90 ops that miss are the ones the live rig
		// added after 2005, on groups 41-44, which the 2005 mesh never had
		{2303, 8237, 8239},
		// The large scorpion, keyed by the modern SCORPION_UPDATE sequences its 2005 frames
		// (244-248) were bundled under
		{6252, 2967}, {6253, 2967}, {6254, 2967}, {6255, 2967}, {6256, 2967},
		// The Feb-2005 duck, keyed by the modern ids its seqs 7-9 were bundled under
		{6819, 2847}, {3467, 2847}, {1014, 2847}, {3468, 2847},
		// The Kalphites, keyed by the modern KALPHITE_UPDATE sequences their 2005 frames fill. The
		// ground family rides 2005 rig 100282 at 100% on the soldier, guardian and crawling queen.
		// The worker lands at 88-92% - its smaller body has no slice for a few of the rig's ops,
		// which is the same mesh the larva shares
		{6218, 3852}, {6220, 3852}, {6221, 3852}, {6223, 3852}, {6224, 3852},
		{6227, 3852}, {6228, 3852}, {6229, 3852},
		{6218, 3851}, {6220, 3851}, {6223, 3851}, {6225, 3851}, {6227, 3851}, {6228, 3851},
		{6219, 3849}, {6222, 3849}, {6225, 3849}, {6226, 3849}, {6227, 3849}, {6228, 3849},
		{6230, 3849},
		{6239, 3850}, {6238, 3850}, {6241, 3850}, {6240, 3850}, {6232, 3850}, {6242, 3850},
		// Old ids live re-rigged onto the modern ground framemap, filled from their own 2005 frames
		{1172, 3850}, {11814, 3850}, {1185, 3849}, {1185, 3851}, {1188, 3852},
		// The airborne queen alone rides 2005 rig 100284, which reaches none of the ground meshes
		// fully - 63-90%, with groups left orphaned - and all of hers
		{6236, 3854}, {6235, 3854}, {6234, 3854}, {6237, 3854}, {6233, 3854}, {6270, 3854},
		{1170, 3854}, {1178, 3854}, {1250, 3854}, {11813, 3854},
		// The chompy bird, keyed by the modern CHOMPY_UPDATE sequences its 2005 frames fill
		{6764, 3445}, {6765, 3445}, {6761, 3445}, {6763, 3445},
		{6762, 3445}, {6768, 3445}, {6766, 3445}, {6767, 3445},
		// The Nov-2005 cave bug, keyed by the modern MONALISK sequences
		{NOV + 6078, NOV + 5780}, {NOV + 6077, NOV + 5780}, {NOV + 6079, NOV + 5780}, {NOV + 6080, NOV + 5780},
		{NOV + 6082, NOV + 5780},
		// The Nov-2005 Dark Beast, keyed by the Temple guardian sequences its clips are cut from
		{NOV + 17, NOV + 2934}, {NOV + 16, NOV + 2934}, {NOV + 18, NOV + 2934}, {NOV + 19, NOV + 2934},
		{NOV + 20, NOV + 2934},
		// The Dec-2006 Jubbly bird: its own ids, and JUBBLY_UPDATE for the clips live lost
		{3463, 13435}, {3464, 13435}, {3465, 13435}, {3466, 13435},
		{1011, 13435}, {6807, 13435}, {6805, 13435}, {6806, 13435},
		// A full 2005 guard kit against the 2005 human rig. Measured against the LIVE rig these
		// score 60-63%, which looks like a mismatch but is not: framemap 0 addresses 218 groups for
		// every equipment slot, and a nine-part kit only ever uses the ~35 named in the javadoc.
		{808, 233, 246, 294, 151, 176, 254, 185, 519, 541},
		{819, 233, 246, 294, 151, 176, 254, 185, 519, 541},
		{422, 233, 246, 294, 151, 176, 254, 185, 519, 541},
		{423, 233, 246, 294, 151, 176, 254, 185, 519, 541},
		{424, 233, 246, 294, 151, 176, 254, 185, 519, 541},
		{836, 233, 246, 294, 151, 176, 254, 185, 519, 541},
		// The sword and shield set a guard actually fights with; 1156 is the shield block.
		{386, 233, 246, 294, 151, 176, 254, 185, 519, 541},
		{389, 233, 246, 294, 151, 176, 254, 185, 519, 541},
		{390, 233, 246, 294, 151, 176, 254, 185, 519, 541},
		{1156, 233, 246, 294, 151, 176, 254, 185, 519, 541},
		// The rest of the sword family. 386, 390 and 1156 are what the town guard was seen playing;
		// these complete it for a sword guard with no shield to block behind.
		{387, 233, 246, 294, 151, 176, 254, 185, 519, 541},
		{388, 233, 246, 294, 151, 176, 254, 185, 519, 541},
		{391, 233, 246, 294, 151, 176, 254, 185, 519, 541},
		{392, 233, 246, 294, 151, 176, 254, 185, 519, 541},
		// The Ardougne guard rides on the same clips: a second 2005 costume on the same human rig,
		// sharing only the boots (185) with the kit above. Measured separately because a merge of
		// seven different meshes uses a different set of groups, and a floor that only ever saw
		// the town guard would not notice this one drifting.
		{808, 225, 301, 162, 179, 274, 185, 502},
		{819, 225, 301, 162, 179, 274, 185, 502},
		{422, 225, 301, 162, 179, 274, 185, 502},
		{423, 225, 301, 162, 179, 274, 185, 502},
		{424, 225, 301, 162, 179, 274, 185, 502},
		{836, 225, 301, 162, 179, 274, 185, 502},
		{386, 225, 301, 162, 179, 274, 185, 502},
		{389, 225, 301, 162, 179, 274, 185, 502},
		{390, 225, 301, 162, 179, 274, 185, 502},
		{1156, 225, 301, 162, 179, 274, 185, 502},
		// Weapon 502 is a mace, so this guard fights blunt where the town guard stabs. 401 is the
		// one seen in game; its family ships with it. 401 and 403 resolve to framemap 100082 rather
		// than 100083 - a clip carries its own rig id, and these are the only guard clips that use
		// the second one, so they are the reason to measure the family rather than just 401.
		{400, 225, 301, 162, 179, 274, 185, 502},
		{401, 225, 301, 162, 179, 274, 185, 502},
		{402, 225, 301, 162, 179, 274, 185, 502},
		{403, 225, 301, 162, 179, 274, 185, 502},
		{404, 225, 301, 162, 179, 274, 185, 502},
		// The axe family, against the Falador axe guard's own kit - battleaxe 550 where the rest
		// carry sword 519, which is also the only row that measures 550 at all. 395 and 397 are the
		// two seen in game. Between them, 393/395/397/398 use framemap 100082 and 394/399 use
		// 100075, so the guards now span three rigs rather than one.
		{393, 233, 246, 294, 151, 176, 254, 185, 550, 541},
		{394, 233, 246, 294, 151, 176, 254, 185, 550, 541},
		{395, 233, 246, 294, 151, 176, 254, 185, 550, 541},
		{396, 233, 246, 294, 151, 176, 254, 185, 550, 541},
		{397, 233, 246, 294, 151, 176, 254, 185, 550, 541},
		{398, 233, 246, 294, 151, 176, 254, 185, 550, 541},
		{399, 233, 246, 294, 151, 176, 254, 185, 550, 541},
		// The skeleton mage: six parts of the same 2005 human kit, tinted bone. It borrows the guards'
		// human clips and brings one of its own, the unarmed cast 711, which resolves to framemap
		// 100072 rather than the 100083 the rest share.
		{808, 209, 251, 292, 170, 256, 325},
		{819, 209, 251, 292, 170, 256, 325},
		{836, 209, 251, 292, 170, 256, 325},
		{422, 209, 251, 292, 170, 256, 325},
		{423, 209, 251, 292, 170, 256, 325},
		{424, 209, 251, 292, 170, 256, 325},
		{711, 209, 251, 292, 170, 256, 325},
		// The elves: the same 2005 human kit again, in five kits. Definition 1183's bow elf, which the
		// Iorwerth and Mourning's End archers wear, with its bow 426.
		{813, 4014, 4018, 4022, 4024, 4044},
		{819, 4014, 4018, 4022, 4024, 4044},
		{836, 4014, 4018, 4022, 4024, 4044},
		{424, 4014, 4018, 4022, 4024, 4044},
		{425, 4014, 4018, 4022, 4024, 4044},
		{426, 4014, 4018, 4022, 4024, 4044},
		// Definition 1184's pike elf and both polearm families it could be sent.
		{813, 4014, 4018, 4022, 4024, 4033},
		{819, 4014, 4018, 4022, 4024, 4033},
		{836, 4014, 4018, 4022, 4024, 4033},
		{424, 4014, 4018, 4022, 4024, 4033},
		{425, 4014, 4018, 4022, 4024, 4033},
		{428, 4014, 4018, 4022, 4024, 4033},
		{429, 4014, 4018, 4022, 4024, 4033},
		{430, 4014, 4018, 4022, 4024, 4033},
		{431, 4014, 4018, 4022, 4024, 4033},
		{435, 4014, 4018, 4022, 4024, 4033},
		{436, 4014, 4018, 4022, 4024, 4033},
		{437, 4014, 4018, 4022, 4024, 4033},
		{438, 4014, 4018, 4022, 4024, 4033},
		{439, 4014, 4018, 4022, 4024, 4033},
		{440, 4014, 4018, 4022, 4024, 4033},
		// Arianwyn and Islwyn in their Song of the Elves bow forms. Their plain forms are the same kits
		// minus the bow.
		{808, 4015, 4021, 4023, 4025, 4027, 4044},
		{819, 4015, 4021, 4023, 4025, 4027, 4044},
		{836, 4015, 4021, 4023, 4025, 4027, 4044},
		{424, 4015, 4021, 4023, 4025, 4027, 4044},
		{425, 4015, 4021, 4023, 4025, 4027, 4044},
		{426, 4015, 4021, 4023, 4025, 4027, 4044},
		{808, 4015, 4020, 4023, 4025, 4044},
		{819, 4015, 4020, 4023, 4025, 4044},
		{836, 4015, 4020, 4023, 4025, 4044},
		{424, 4015, 4020, 4023, 4025, 4044},
		{425, 4015, 4020, 4023, 4025, 4044},
		{426, 4015, 4020, 4023, 4025, 4044},
		// Eluned's kit.
		{808, 4030, 4032, 4028, 4031, 4029},
		{819, 4030, 4032, 4028, 4031, 4029},
		{836, 4030, 4032, 4028, 4031, 4029},
		{424, 4030, 4032, 4028, 4031, 4029},
		// Elena: two Feb-2005 kits of the same human rig, on the guards' own clips
		{808, 390, 456, 332, 353, 440, 445},
		{819, 390, 456, 332, 353, 440, 445},
		{836, 390, 456, 332, 353, 440, 445},
		{808, 390, 474, 347, 353, 438, 358},
		{819, 390, 474, 347, 353, 438, 358},
		{836, 390, 474, 347, 353, 438, 358},
		// Arthur's court, Feb-2005 kit on the same clips: Arthur, Kay (813), Bedivere, Mordred with
		// his sword and shield, a renegade knight with his sword, Galahad, Merlin (813), Morgan (813),
		// the Lady of the Lake and the squire
		{808, 215, 306, 164, 179, 268, 185, 501, 526, 252, 318, 201},
		{819, 215, 306, 164, 179, 268, 185, 501, 526, 252, 318, 201},
		{836, 215, 306, 164, 179, 268, 185, 501, 526, 252, 318, 201},
		{813, 225, 306, 164, 179, 268, 185, 502, 246, 318, 521},
		{808, 210, 306, 164, 179, 268, 185, 540, 249, 318},
		{808, 225, 306, 164, 179, 268, 185, 513, 246, 541, 240},
		{390, 225, 306, 164, 179, 268, 185, 513, 246, 541, 240},
		{1156, 225, 306, 164, 179, 268, 185, 513, 246, 541, 240},
		{808, 232, 306, 164, 179, 268, 185, 518, 246},
		{390, 232, 306, 164, 179, 268, 185, 518, 246},
		{387, 232, 306, 164, 179, 268, 185, 518, 246},
		{808, 223, 295, 162, 176, 265, 185, 284, 249},
		{813, 214, 292, 170, 176, 265, 183, 250, 553, 567, 202, 324},
		{819, 214, 292, 170, 176, 265, 183, 250, 553, 567, 202, 324},
		{813, 390, 472, 348, 353, 421, 358, 534, 414},
		{819, 390, 472, 348, 353, 421, 358, 534, 414},
		{808, 390, 456, 332, 353, 421, 358, 417},
		{813, 217, 253, 297, 254, 163, 181, 179, 191, 534},
		{819, 217, 253, 297, 254, 163, 181, 179, 191, 534},
		// Varrock, Feb-2005 kit on the same clips: the Gypsy, Romeo, Sir Prysin, King Roald and the
		// Mugger, who fight unarmed, and the tramp
		{808, 378, 471, 348, 353, 431, 358},
		{819, 378, 471, 348, 353, 431, 358},
		{808, 217, 246, 292, 170, 176, 254, 181, 201},
		{808, 218, 306, 156, 176, 254, 185},
		{819, 218, 306, 156, 176, 254, 185},
		{808, 215, 246, 292, 170, 176, 254, 181, 192, 323, 326},
		{422, 215, 246, 292, 170, 176, 254, 181, 192, 323, 326},
		{424, 215, 246, 292, 170, 176, 254, 181, 192, 323, 326},
		{836, 215, 246, 292, 170, 176, 254, 181, 192, 323, 326},
		{808, 230, 246, 310, 167, 176, 275, 185, 243},
		{819, 230, 246, 310, 167, 176, 275, 185, 243},
		{422, 230, 246, 310, 167, 176, 275, 185, 243},
		{423, 230, 246, 310, 167, 176, 275, 185, 243},
		{424, 230, 246, 310, 167, 176, 275, 185, 243},
		{836, 230, 246, 310, 167, 176, 275, 185, 243},
		{808, 214, 249, 310, 151, 176, 275, 181},
		{819, 214, 249, 310, 151, 176, 275, 181},
		// Zaff, on the staff stance and the cast
		{813, 215, 181, 251, 292, 170, 176, 265, 553},
		{819, 215, 181, 251, 292, 170, 176, 265, 553},
		{711, 215, 181, 251, 292, 170, 176, 265, 553},
		// Barbarian Village, Feb-2005 kit: the barbarian and Gunthor on the axe family, Gunthor's
		// shield block, the barbarian woman on the spear family, Peksa, and Atlas on bare torso 315
		{808, 219, 252, 311, 173, 176, 274, 242, 185, 550},
		{819, 219, 252, 311, 173, 176, 274, 242, 185, 550},
		{836, 219, 252, 311, 173, 176, 274, 242, 185, 550},
		{395, 219, 252, 311, 173, 176, 274, 242, 185, 550},
		{397, 219, 252, 311, 173, 176, 274, 242, 185, 550},
		{395, 219, 251, 299, 173, 176, 274, 242, 185, 550, 523},
		{1156, 219, 251, 299, 173, 176, 274, 242, 185, 550, 523},
		{813, 390, 469, 332, 353, 443, 361, 376, 540, 414},
		{819, 390, 469, 332, 353, 443, 361, 376, 540, 414},
		{836, 390, 469, 332, 353, 443, 361, 376, 540, 414},
		{429, 390, 469, 332, 353, 443, 361, 376, 540, 414},
		{430, 390, 469, 332, 353, 443, 361, 376, 540, 414},
		{808, 219, 252, 299, 173, 176, 274, 244, 185},
		{819, 219, 252, 299, 173, 176, 274, 244, 185},
		{808, 219, 252, 315, 173, 176, 274, 244, 185},
		{819, 219, 252, 315, 173, 176, 274, 244, 185},
		// Dark wizards, Feb-2005 definitions 172 and 174, on the four casts
		{808, 208, 181, 251, 292, 170, 176, 265},
		{819, 208, 181, 251, 292, 170, 176, 265},
		{836, 208, 181, 251, 292, 170, 176, 265},
		{425, 208, 181, 251, 292, 170, 176, 265},
		{711, 208, 181, 251, 292, 170, 176, 265},
		{716, 208, 181, 251, 292, 170, 176, 265},
		{717, 208, 181, 251, 292, 170, 176, 265},
		{718, 208, 181, 251, 292, 170, 176, 265},
		{808, 208, 181, 246, 292, 170, 176, 265},
		{819, 208, 181, 246, 292, 170, 176, 265},
		{836, 208, 181, 246, 292, 170, 176, 265},
		{711, 208, 181, 246, 292, 170, 176, 265},
		// Canifis in human form, Feb-2005 definitions 1024-1029, with the transform 1078
		{808, 217, 246, 292, 151, 176, 254, 181},
		{819, 217, 246, 292, 151, 176, 254, 181},
		{836, 217, 246, 292, 151, 176, 254, 181},
		{422, 217, 246, 292, 151, 176, 254, 181},
		{424, 217, 246, 292, 151, 176, 254, 181},
		{1078, 217, 246, 292, 151, 176, 254, 181},
		{808, 217, 246, 292, 170, 176, 267, 181},
		{819, 217, 246, 292, 170, 176, 267, 181},
		{836, 217, 246, 292, 170, 176, 267, 181},
		{422, 217, 246, 292, 170, 176, 267, 181},
		{424, 217, 246, 292, 170, 176, 267, 181},
		{1078, 217, 246, 292, 170, 176, 267, 181},
		{808, 235, 248, 292, 151, 176, 254, 181},
		{819, 235, 248, 292, 151, 176, 254, 181},
		{836, 235, 248, 292, 151, 176, 254, 181},
		{422, 235, 248, 292, 151, 176, 254, 181},
		{424, 235, 248, 292, 151, 176, 254, 181},
		{1078, 235, 248, 292, 151, 176, 254, 181},
		{808, 390, 456, 332, 353, 421, 358},
		{819, 390, 456, 332, 353, 421, 358},
		{836, 390, 456, 332, 353, 421, 358},
		{422, 390, 456, 332, 353, 421, 358},
		{424, 390, 456, 332, 353, 421, 358},
		{1078, 390, 456, 332, 353, 421, 358},
		{808, 378, 471, 332, 353, 431, 358},
		{819, 378, 471, 332, 353, 431, 358},
		{836, 378, 471, 332, 353, 431, 358},
		{422, 378, 471, 332, 353, 431, 358},
		{424, 378, 471, 332, 353, 431, 358},
		{1078, 378, 471, 332, 353, 431, 358},
		{808, 393, 456, 351, 356, 435, 414},
		{819, 393, 456, 351, 356, 435, 414},
		{836, 393, 456, 351, 356, 435, 414},
		{422, 393, 456, 351, 356, 435, 414},
		{424, 393, 456, 351, 356, 435, 414},
		{1078, 393, 456, 351, 356, 435, 414},
		// The jail mugger, Nov-2005 definition 2697, in the angry stance only that build has
		{NOV + 2701, NOV + 230, NOV + 243, NOV + 246, NOV + 310, NOV + 167, NOV + 176, NOV + 275, NOV + 185},
		{NOV + 819, NOV + 230, NOV + 243, NOV + 246, NOV + 310, NOV + 167, NOV + 176, NOV + 275, NOV + 185},
		{NOV + 836, NOV + 230, NOV + 243, NOV + 246, NOV + 310, NOV + 167, NOV + 176, NOV + 275, NOV + 185},
		{NOV + 422, NOV + 230, NOV + 243, NOV + 246, NOV + 310, NOV + 167, NOV + 176, NOV + 275, NOV + 185},
		{NOV + 423, NOV + 230, NOV + 243, NOV + 246, NOV + 310, NOV + 167, NOV + 176, NOV + 275, NOV + 185},
		{NOV + 424, NOV + 230, NOV + 243, NOV + 246, NOV + 310, NOV + 167, NOV + 176, NOV + 275, NOV + 185},
		// The Lletya elves: Nov-2005 kit, every mesh and clip read at the Nov key base. These are
		// the only rows on the re-authored Nov human rig, 200082/200083, so they are what would
		// notice a Feb clip or rig leaking into the namespace.
		// Definition 2359, the pike warrior, with both polearm families it could be sent
		{NOV + 808, NOV + 4020, NOV + 4025, NOV + 4016, NOV + 4033, NOV + 4023},
		{NOV + 819, NOV + 4020, NOV + 4025, NOV + 4016, NOV + 4033, NOV + 4023},
		{NOV + 836, NOV + 4020, NOV + 4025, NOV + 4016, NOV + 4033, NOV + 4023},
		{NOV + 424, NOV + 4020, NOV + 4025, NOV + 4016, NOV + 4033, NOV + 4023},
		{NOV + 425, NOV + 4020, NOV + 4025, NOV + 4016, NOV + 4033, NOV + 4023},
		{NOV + 428, NOV + 4020, NOV + 4025, NOV + 4016, NOV + 4033, NOV + 4023},
		{NOV + 429, NOV + 4020, NOV + 4025, NOV + 4016, NOV + 4033, NOV + 4023},
		{NOV + 430, NOV + 4020, NOV + 4025, NOV + 4016, NOV + 4033, NOV + 4023},
		{NOV + 431, NOV + 4020, NOV + 4025, NOV + 4016, NOV + 4033, NOV + 4023},
		{NOV + 435, NOV + 4020, NOV + 4025, NOV + 4016, NOV + 4033, NOV + 4023},
		{NOV + 436, NOV + 4020, NOV + 4025, NOV + 4016, NOV + 4033, NOV + 4023},
		{NOV + 437, NOV + 4020, NOV + 4025, NOV + 4016, NOV + 4033, NOV + 4023},
		{NOV + 438, NOV + 4020, NOV + 4025, NOV + 4016, NOV + 4033, NOV + 4023},
		{NOV + 439, NOV + 4020, NOV + 4025, NOV + 4016, NOV + 4033, NOV + 4023},
		{NOV + 440, NOV + 4020, NOV + 4025, NOV + 4016, NOV + 4033, NOV + 4023},
		// Prifddinas's women guards: the pike warrior's body under the Lletya women's head 4030
		{NOV + 808, NOV + 4030, NOV + 4025, NOV + 4016, NOV + 4033, NOV + 4023},
		{NOV + 819, NOV + 4030, NOV + 4025, NOV + 4016, NOV + 4033, NOV + 4023},
		{NOV + 836, NOV + 4030, NOV + 4025, NOV + 4016, NOV + 4033, NOV + 4023},
		{NOV + 430, NOV + 4030, NOV + 4025, NOV + 4016, NOV + 4033, NOV + 4023},
		{NOV + 440, NOV + 4030, NOV + 4025, NOV + 4016, NOV + 4033, NOV + 4023},
		// 2360, the second pike warrior on the Lletya head
		{NOV + 808, NOV + 8266, NOV + 4025, NOV + 4016, NOV + 4033, NOV + 4023},
		{NOV + 819, NOV + 8266, NOV + 4025, NOV + 4016, NOV + 4033, NOV + 4023},
		{NOV + 836, NOV + 8266, NOV + 4025, NOV + 4016, NOV + 4033, NOV + 4023},
		{NOV + 430, NOV + 8266, NOV + 4025, NOV + 4016, NOV + 4033, NOV + 4023},
		{NOV + 440, NOV + 8266, NOV + 4025, NOV + 4016, NOV + 4033, NOV + 4023},
		// 2361, the bow warrior
		{NOV + 808, NOV + 8266, NOV + 4025, NOV + 4016, NOV + 4044, NOV + 4023},
		{NOV + 819, NOV + 8266, NOV + 4025, NOV + 4016, NOV + 4044, NOV + 4023},
		{NOV + 836, NOV + 8266, NOV + 4025, NOV + 4016, NOV + 4044, NOV + 4023},
		{NOV + 424, NOV + 8266, NOV + 4025, NOV + 4016, NOV + 4044, NOV + 4023},
		{NOV + 425, NOV + 8266, NOV + 4025, NOV + 4016, NOV + 4044, NOV + 4023},
		{NOV + 426, NOV + 8266, NOV + 4025, NOV + 4016, NOV + 4044, NOV + 4023},
		// 2362, the second bow warrior
		{NOV + 808, NOV + 8263, NOV + 4025, NOV + 4016, NOV + 4044, NOV + 4023},
		{NOV + 819, NOV + 8263, NOV + 4025, NOV + 4016, NOV + 4044, NOV + 4023},
		{NOV + 836, NOV + 8263, NOV + 4025, NOV + 4016, NOV + 4044, NOV + 4023},
		{NOV + 426, NOV + 8263, NOV + 4025, NOV + 4016, NOV + 4044, NOV + 4023},
		// 1777 Ilfeen
		{NOV + 808, NOV + 4029, NOV + 4030, NOV + 4032, NOV + 3194, NOV + 4028, NOV + 4031},
		{NOV + 819, NOV + 4029, NOV + 4030, NOV + 4032, NOV + 3194, NOV + 4028, NOV + 4031},
		{NOV + 836, NOV + 4029, NOV + 4030, NOV + 4032, NOV + 3194, NOV + 4028, NOV + 4031},
		// 2352 Eudav
		{NOV + 808, NOV + 8264, NOV + 8268, NOV + 6975, NOV + 8267},
		{NOV + 819, NOV + 8264, NOV + 8268, NOV + 6975, NOV + 8267},
		{NOV + 836, NOV + 8264, NOV + 8268, NOV + 6975, NOV + 8267},
		// 2353 Oronwen
		{NOV + 808, NOV + 4030, NOV + 6981, NOV + 480, NOV + 6978, NOV + 8270},
		{NOV + 819, NOV + 4030, NOV + 6981, NOV + 480, NOV + 6978, NOV + 8270},
		{NOV + 836, NOV + 4030, NOV + 6981, NOV + 480, NOV + 6978, NOV + 8270},
		// 2354 the banker; 2355 the female banker is Mawrth's kit, below
		{NOV + 808, NOV + 8266, NOV + 8269, NOV + 6975, NOV + 6976},
		{NOV + 819, NOV + 8266, NOV + 8269, NOV + 6975, NOV + 6976},
		{NOV + 836, NOV + 8266, NOV + 8269, NOV + 6975, NOV + 6976},
		// 2356 Dalldav, whose kit Iona shares
		{NOV + 808, NOV + 4021, NOV + 6977, NOV + 6975, NOV + 8267},
		{NOV + 819, NOV + 4021, NOV + 6977, NOV + 6975, NOV + 8267},
		{NOV + 836, NOV + 4021, NOV + 6977, NOV + 6975, NOV + 8267},
		// 2357 Gethin
		{NOV + 808, NOV + 8357, NOV + 8263, NOV + 8268, NOV + 6975, NOV + 6976},
		{NOV + 819, NOV + 8357, NOV + 8263, NOV + 8268, NOV + 6975, NOV + 6976},
		{NOV + 836, NOV + 8357, NOV + 8263, NOV + 8268, NOV + 6975, NOV + 6976},
		// 2363 Goreu
		{NOV + 808, NOV + 8266, NOV + 6977, NOV + 6975, NOV + 4023},
		{NOV + 819, NOV + 8266, NOV + 6977, NOV + 6975, NOV + 4023},
		{NOV + 836, NOV + 8266, NOV + 6977, NOV + 6975, NOV + 4023},
		// 2364 Ysgawyn
		{NOV + 808, NOV + 4020, NOV + 8269, NOV + 6975, NOV + 8267},
		{NOV + 819, NOV + 4020, NOV + 8269, NOV + 6975, NOV + 8267},
		{NOV + 836, NOV + 4020, NOV + 8269, NOV + 6975, NOV + 8267},
		// 2365 Arvel
		{NOV + 808, NOV + 4030, NOV + 6981, NOV + 480, NOV + 6978, NOV + 6979},
		{NOV + 819, NOV + 4030, NOV + 6981, NOV + 480, NOV + 6978, NOV + 6979},
		{NOV + 836, NOV + 4030, NOV + 6981, NOV + 480, NOV + 6978, NOV + 6979},
		// 2366 Mawrth and 2355 the female banker
		{NOV + 808, NOV + 4030, NOV + 6980, NOV + 480, NOV + 6978, NOV + 6979},
		{NOV + 819, NOV + 4030, NOV + 6980, NOV + 480, NOV + 6978, NOV + 6979},
		{NOV + 836, NOV + 4030, NOV + 6980, NOV + 480, NOV + 6978, NOV + 6979},
		// 2367 Kelyn, the thinnest kit at four parts
		{NOV + 808, NOV + 4030, NOV + 6981, NOV + 6978, NOV + 6979},
		{NOV + 819, NOV + 4030, NOV + 6981, NOV + 6978, NOV + 6979},
		{NOV + 836, NOV + 4030, NOV + 6981, NOV + 6978, NOV + 6979},
		// 2368 Eoin
		{NOV + 808, NOV + 8264, NOV + 8269, NOV + 6975, NOV + 6976},
		{NOV + 819, NOV + 8264, NOV + 8269, NOV + 6975, NOV + 6976},
		{NOV + 836, NOV + 8264, NOV + 8269, NOV + 6975, NOV + 6976}
	};

	@Test
	public void testEveryShippedClipReachesItsMesh() throws Exception
	{
		RetroAssetBundle bundle = loadBundle();

		for (int[] pair : CLIP_MESHES)
		{
			int sequenceId = pair[0];
			int meshId = pair[1];

			RetroClip clip = bundle.getClip(sequenceId);
			assertNotNull("clip " + sequenceId + " is missing from the bundle", clip);

			List<RetroMesh> parts = new ArrayList<>();
			for (int part = 1; part < pair.length; part++)
			{
				RetroMesh partMesh = bundle.getMesh(pair[part]);
				assertNotNull("mesh " + pair[part] + " is missing from the bundle", partMesh);
				parts.add(partMesh);
			}
			RetroMesh mesh = RetroMeshMerger.merge(meshId, parts);

			RetroRig rig = bundle.getRig(clip.getRigId());
			assertNotNull("rig " + clip.getRigId() + " is missing from the bundle", rig);

			Set<Integer> meshGroups = groupsUsedBy(mesh);
			assertFalse("mesh " + meshId + " carries no rig data", meshGroups.isEmpty());

			int totalOps = 0;
			int landedOps = 0;
			Set<Integer> moved = new HashSet<>();

			for (int frame = 0; frame < clip.getFrameCount(); frame++)
			{
				for (int op = 0; op < clip.getOpCount(frame); op++)
				{
					int transform = clip.getTransform(frame, op);
					if (transform < 0 || transform >= rig.getTransformCount())
					{
						fail("clip " + sequenceId + " addresses transform " + transform
							+ " of a " + rig.getTransformCount() + " transform rig");
					}

					totalOps++;
					for (int group : rig.getGroups(transform))
					{
						if (meshGroups.contains(group))
						{
							landedOps++;
							moved.add(group);
							break;
						}
					}
				}
			}

			assertTrue("clip " + sequenceId + " has no ops", totalOps > 0);

			int reach = landedOps * 100 / totalOps;
			int coverage = moved.size() * 100 / meshGroups.size();
			System.out.println("clip " + sequenceId + " on mesh " + meshId + " (rig " + rig.getId()
				+ "): reach=" + reach + "% (" + landedOps + "/" + totalOps + " ops)"
				+ " coverage=" + coverage + "% (" + moved.size() + "/" + meshGroups.size() + " groups)");

			int floor = CLIP_FLOORS.getOrDefault(sequenceId, MINIMUM_PERCENT);
			assertTrue("clip " + sequenceId + " reaches only " + reach + "% of mesh " + meshId
				+ ", below its " + floor + "% floor", reach >= floor);
		}
	}

	/**
	 * Every group a mesh binds must be reachable by some transform of the rig that animates it.
	 *
	 * <p>Reach cannot see this. It counts ops that land, and an op lands on the first group of its
	 * transform that the mesh has - so a group no transform names at all costs nothing and shows up
	 * nowhere, while in game that slice of the mesh holds its rest pose while the body around it
	 * moves. The Ardougne guard is what made it worth asserting: its hands (274) bind up to group
	 * 36, past the [0..34] the town guard's kit had established.
	 *
	 * <p>The one exemption is the old format's no-bone group 255, which a part may use to stay static
	 * on purpose - the metal dragon's ground shadow does. {@link #testNoFaceJoinsAStaticVertexToAMovingOne}
	 * is what stops that exemption hiding a tear.
	 */
	@Test
	public void testNoMeshGroupIsUnaddressedByItsRig() throws Exception
	{
		RetroAssetBundle bundle = loadBundle();

		for (int[] pair : CLIP_MESHES)
		{
			RetroClip clip = bundle.getClip(pair[0]);
			assertNotNull("clip " + pair[0] + " is missing from the bundle", clip);
			RetroRig rig = bundle.getRig(clip.getRigId());
			assertNotNull("rig " + clip.getRigId() + " is missing from the bundle", rig);

			List<RetroMesh> parts = new ArrayList<>();
			for (int part = 1; part < pair.length; part++)
			{
				parts.add(bundle.getMesh(pair[part]));
			}
			RetroMesh mesh = RetroMeshMerger.merge(pair[1], parts);

			Set<Integer> addressed = new HashSet<>();
			for (int transform = 0; transform < rig.getTransformCount(); transform++)
			{
				for (int group : rig.getGroups(transform))
				{
					addressed.add(group);
				}
			}

			Set<Integer> orphans = new HashSet<>(groupsUsedBy(mesh));
			orphans.removeAll(addressed);
			orphans.remove(NO_BONE);
			assertTrue("mesh " + pair[1] + " binds groups " + orphans + " that rig " + rig.getId()
				+ " never addresses, so they would never move", orphans.isEmpty());
		}
	}

	/**
	 * No face may join a vertex its rig never moves to one it does.
	 *
	 * <p>A static part is fine - it holds its rest pose as a whole. A static vertex inside animated
	 * geometry is not: the face stretches back to rest every time its other corners swing. That is how
	 * the metal dragon's back ridge, hips and jaw tore on the head attack and fire breath while walk and
	 * idle looked nearly right, and neither reach nor the orphan-group check could see it, because the
	 * vertices sat on the no-bone group that check exempts. Every offender is collected before
	 * asserting, so one mesh cannot hide another.
	 */
	@Test
	public void testNoFaceJoinsAStaticVertexToAMovingOne() throws Exception
	{
		RetroAssetBundle bundle = loadBundle();
		List<String> tears = new ArrayList<>();

		for (int[] pair : CLIP_MESHES)
		{
			RetroClip clip = bundle.getClip(pair[0]);
			assertNotNull("clip " + pair[0] + " is missing from the bundle", clip);
			RetroRig rig = bundle.getRig(clip.getRigId());
			assertNotNull("rig " + clip.getRigId() + " is missing from the bundle", rig);

			List<RetroMesh> parts = new ArrayList<>();
			for (int part = 1; part < pair.length; part++)
			{
				parts.add(bundle.getMesh(pair[part]));
			}
			RetroMesh mesh = RetroMeshMerger.merge(pair[1], parts);

			Set<Integer> addressed = new HashSet<>();
			for (int transform = 0; transform < rig.getTransformCount(); transform++)
			{
				for (int group : rig.getGroups(transform))
				{
					addressed.add(group);
				}
			}

			boolean[] moves = new boolean[mesh.getVerticesCount()];
			int[][] vertexGroups = mesh.getVertexGroups();
			for (int group = 0; vertexGroups != null && group < vertexGroups.length; group++)
			{
				if (vertexGroups[group] != null && addressed.contains(group))
				{
					for (int vertex : vertexGroups[group])
					{
						moves[vertex] = true;
					}
				}
			}

			int torn = 0;
			int[] f1 = mesh.getFaceIndices1();
			int[] f2 = mesh.getFaceIndices2();
			int[] f3 = mesh.getFaceIndices3();
			for (int face = 0; face < f1.length; face++)
			{
				int moving = (moves[f1[face]] ? 1 : 0) + (moves[f2[face]] ? 1 : 0) + (moves[f3[face]] ? 1 : 0);
				if (moving != 0 && moving != 3)
				{
					torn++;
				}
			}
			if (torn > 0)
			{
				tears.add("mesh " + pair[1] + " under clip " + pair[0] + ": " + torn + " faces");
			}
		}

		assertTrue("faces join a vertex rig never moves to one it does, so they tear when animated: "
			+ tears, tears.isEmpty());
	}

	private static Set<Integer> groupsUsedBy(RetroMesh mesh)
	{
		Set<Integer> used = new HashSet<>();
		int[][] vertexGroups = mesh.getVertexGroups();
		if (vertexGroups == null)
		{
			return used;
		}

		// An empty slot is a group nothing is bound to, so it is not a group the mesh has
		for (int group = 0; group < vertexGroups.length; group++)
		{
			if (vertexGroups[group] != null && vertexGroups[group].length > 0)
			{
				used.add(group);
			}
		}
		return used;
	}

	/**
	 * The two copies of the human kit must never meet. A Nov-2005 elf looks up only keys at
	 * {@link RetroAssetBundle#NOV_HUMAN_KEY_BASE}, so every clip there has to be bound to a Nov rig, and
	 * every clip outside it to anything else - a Nov clip on a Feb rig, or the reverse, is the right
	 * vertices driven off the wrong bones, and reach alone would not say so. The goblin chathead range
	 * above it holds Feb clips.
	 */
	@Test
	public void testNovKitStaysInItsNamespace() throws Exception
	{
		RetroAssetBundle bundle = loadBundle();
		for (Map.Entry<Integer, RetroClip> entry : bundle.getClips().entrySet())
		{
			int key = entry.getKey();
			int rigId = entry.getValue().getRigId();
			boolean novKey = key >= NOV && key < RetroAssetBundle.GOBLIN_CHATHEAD_KEY_BASE;
			assertEquals("clip " + key + " is keyed apart from the rig it is bound to (" + rigId + ")",
				novKey, isNovRig(rigId));
		}

		// Every mesh and the idle, walk and death clip of every Nov elf resolve inside the namespace,
		// and every Feb elf and Elena outside it
		RetroNpcData[] novElves = {
			RetroNpcMapping.NOV_ELF_WARRIOR, RetroNpcMapping.NOV_ELF_WARRIOR2,
			RetroNpcMapping.NOV_ELF_ARCHER, RetroNpcMapping.NOV_ELF_ARCHER2,
			RetroNpcMapping.ILFEEN, RetroNpcMapping.EUDAV, RetroNpcMapping.ORONWEN,
			RetroNpcMapping.LLETYA_BANKER_MALE, RetroNpcMapping.LLETYA_BANKER_FEMALE,
			RetroNpcMapping.DALLDAV, RetroNpcMapping.GETHIN, RetroNpcMapping.GOREU,
			RetroNpcMapping.YSGAWYN, RetroNpcMapping.ARVEL, RetroNpcMapping.MAWRTH,
			RetroNpcMapping.KELYN, RetroNpcMapping.EOIN, RetroNpcMapping.IONA};
		RetroNpcData[] febKit = {
			RetroNpcMapping.ELF_ARCHER, RetroNpcMapping.ELF_WARRIOR, RetroNpcMapping.ARIANWYN_DEFAULT,
			RetroNpcMapping.ARIANWYN_BOW, RetroNpcMapping.ISLWYN_DEFAULT, RetroNpcMapping.ISLWYN_BOW,
			RetroNpcMapping.ELUNED_DEFAULT, RetroNpcMapping.ELENA_PRISONER, RetroNpcMapping.ELENA_DEFAULT,
			RetroNpcMapping.KING_ARTHUR, RetroNpcMapping.SIR_KAY, RetroNpcMapping.SIR_MORDRED,
			RetroNpcMapping.BROTHER_GALAHAD, RetroNpcMapping.MERLIN, RetroNpcMapping.MORGAN_LE_FAYE,
			RetroNpcMapping.LADY_OF_THE_LAKE, RetroNpcMapping.SQUIRE, RetroNpcMapping.SIR_LANCELOT,
			RetroNpcMapping.SIR_GAWAIN, RetroNpcMapping.SIR_BEDIVERE, RetroNpcMapping.SIR_TRISTRAM,
			RetroNpcMapping.SIR_PELLEAS, RetroNpcMapping.SIR_LUCAN, RetroNpcMapping.SIR_PALOMEDES,
			RetroNpcMapping.SIR_PERCIVAL, RetroNpcMapping.KING_PERCIVAL, RetroNpcMapping.RENEGADE_KNIGHT,
			RetroNpcMapping.GYPSY_ARIS, RetroNpcMapping.ROMEO, RetroNpcMapping.SIR_PRYSIN,
			RetroNpcMapping.KING_ROALD, RetroNpcMapping.MUGGER, RetroNpcMapping.TRAMP, RetroNpcMapping.ZAFF,
			RetroNpcMapping.BARBARIAN, RetroNpcMapping.BARBARIAN_WOMAN, RetroNpcMapping.GUNTHOR,
			RetroNpcMapping.PEKSA, RetroNpcMapping.ATLAS,
			RetroNpcMapping.DARK_WIZARD_BEARDED, RetroNpcMapping.DARK_WIZARD_YOUNG};

		assertEquals(NOV, RetroNpcMapping.JAIL_MUGGER.getAssetKeyBase());
		assertResolves(bundle, RetroNpcMapping.JAIL_MUGGER, true);
		for (RetroNpcData elf : novElves)
		{
			assertEquals(NOV, elf.getAssetKeyBase());
			assertResolves(bundle, elf, true);
		}
		for (RetroNpcData elf : febKit)
		{
			assertEquals(0, elf.getAssetKeyBase());
			assertResolves(bundle, elf, false);
		}
	}

	/** Every cave bug and dark beast row resolves its five roles to bundled clips on its Nov-2005 rig. */
	@Test
	public void testCaveBugAndDarkBeastRowsResolve() throws Exception
	{
		RetroAssetBundle bundle = loadBundle();
		RetroNpcData[] bugs = {RetroNpcMapping.CAVE_BUG, RetroNpcMapping.GIANT_CAVE_BUG};
		RetroNpcData[] beasts = {RetroNpcMapping.DARK_BEAST, RetroNpcMapping.CRYSTALLINE_DARK_BEAST,
			RetroNpcMapping.CORRUPTED_DARK_BEAST, RetroNpcMapping.NIGHT_BEAST};
		for (RetroNpcData[] rows : new RetroNpcData[][]{bugs, beasts})
		{
			int rig = rows == bugs ? 200454 : 200070;
			for (RetroNpcData row : rows)
			{
				assertEquals(NOV, row.getAssetKeyBase());
				assertResolves(bundle, row, true);
				for (int anim : new int[]{row.getIdleAnimationId(), row.getWalkAnimationId(),
					row.getAttackAnimationId(), row.getDefendAnimationId(), row.getDeathAnimationId()})
				{
					RetroClip clip = bundle.getClip(NOV + anim);
					assertNotNull("clip " + anim + " is missing from the bundle", clip);
					assertEquals("clip " + anim + " rig", rig, clip.getRigId());
				}
			}
		}
	}

	/** Every chompy and jubbly row resolves its five roles to bundled clips on the bird rig. */
	@Test
	public void testChompyBirdRowsResolve() throws Exception
	{
		RetroAssetBundle bundle = loadBundle();
		RetroNpcData[] chompy = {RetroNpcMapping.CHOMPY_BIRD, RetroNpcMapping.CHOMPY_BIRD_DEAD,
			RetroNpcMapping.CHOMPY_CHICK_POH, RetroNpcMapping.CHOMPY_CHICK_PET};
		RetroNpcData[] jubbly = {RetroNpcMapping.JUBBLY_BIRD, RetroNpcMapping.JUBBLY_BIRD_DEAD,
			RetroNpcMapping.JUBBLY_JIVE_BIRD};
		for (RetroNpcData[] rows : new RetroNpcData[][]{chompy, jubbly})
		{
			int rig = rows == chompy ? 100228 : 300382;
			for (RetroNpcData row : rows)
			{
				assertResolves(bundle, row, false);
				for (int anim : new int[]{row.getIdleAnimationId(), row.getWalkAnimationId(),
					row.getAttackAnimationId(), row.getDefendAnimationId(), row.getDeathAnimationId()})
				{
					RetroClip clip = bundle.getClip(row.getAssetKeyBase() + anim);
					assertNotNull("clip " + anim + " is missing from the bundle", clip);
					assertEquals("clip " + anim + " rig", rig, clip.getRigId());
				}
			}
		}
	}

	/** Nine Feb-2005 frames under a 17-frame live sequence: the death plays once, then holds. */
	@Test
	public void testTheUnicornDeathPlaysOnceAndHolds() throws Exception
	{
		RetroClip death = loadBundle().getClip(292);
		assertNotNull(death);
		assertEquals(17, death.getFrameCount());
		for (int frame = 0; frame < 8; frame++)
		{
			assertFalse("frame " + frame + " repeats", sameFrame(death, frame, frame + 1));
		}
		for (int frame = 9; frame < 17; frame++)
		{
			assertTrue("frame " + frame + " leaves the corpse", sameFrame(death, frame, 8));
		}
	}

	/**
	 * The 2006 mummy emerge sits under the modern ids on the stance's own rig, five poses long, which
	 * is what lets the plugin leave those ids playing on a bundle-drawn mummy. No other family has a
	 * clip keyed under one of its modern-only animations.
	 */
	@Test
	public void testOnlyTheMummyEmergeIsBundledUnderModernOnlyIds() throws Exception
	{
		RetroAssetBundle bundle = loadBundle();
		RetroClip stance = bundle.getClip(RetroNpcMapping.MUMMY_1.getIdleAnimationId());
		assertNotNull(stance);
		for (int emerge : RetroNpcMapping.MUMMY_MODERN_EMERGES)
		{
			RetroClip clip = bundle.getClip(emerge);
			assertNotNull("emerge " + emerge, clip);
			assertEquals("emerge " + emerge, stance.getRigId(), clip.getRigId());
			assertEquals("emerge " + emerge, 5, clip.getFrameCount());
		}

		Set<Integer> others = new HashSet<>(RetroNpcMapping.COW_MODERN_MISC);
		others.addAll(RetroNpcMapping.HELLHOUND_MODERN_MISC);
		others.addAll(RetroNpcMapping.SPIDER_MODERN_MISC);
		others.addAll(RetroNpcMapping.BEAR_MODERN_MISC);
		for (int misc : others)
		{
			assertNull("clip " + misc, bundle.getClip(misc));
		}
	}

	/** The shipped cave bug and Dark Beast deaths play every Nov-2005 frame once; the bug then holds. */
	@Test
	public void testTheCaveBugAndDarkBeastDeathsPlayOnce() throws Exception
	{
		RetroAssetBundle bundle = loadBundle();
		RetroClip bug = bundle.getClip(NOV + 6082);
		assertEquals(23, bug.getFrameCount());
		for (int frame = 0; frame < 10; frame++)
		{
			assertFalse("frame " + frame + " repeats", sameFrame(bug, frame, frame + 1));
		}
		for (int frame = 11; frame < 23; frame++)
		{
			assertTrue("frame " + frame + " leaves the corpse", sameFrame(bug, frame, 10));
		}

		// Nine frames under the Temple guardian's nine, whose last already holds
		RetroClip beast = bundle.getClip(NOV + 20);
		assertEquals(9, beast.getFrameCount());
		for (int frame = 0; frame < 8; frame++)
		{
			assertFalse("frame " + frame + " repeats", sameFrame(beast, frame, frame + 1));
		}
	}

	/** The shipped chompy death: 14 Feb-2005 frames under 16 live ones, then the corpse. */
	@Test
	public void testTheChompyDeathPlaysOnceAndHolds() throws Exception
	{
		RetroClip death = loadBundle().getClip(6762);
		assertNotNull(death);
		assertEquals(16, death.getFrameCount());
		for (int frame = 0; frame < 13; frame++)
		{
			assertFalse("frame " + frame + " repeats", sameFrame(death, frame, frame + 1));
		}
		for (int frame = 14; frame < 16; frame++)
		{
			assertTrue("frame " + frame + " leaves the corpse", sameFrame(death, frame, 13));
		}
	}

	/** The shipped jubbly death, 2006 3466 under its own id, ends on the 2006 corpse 3467 (keyed 6807). */
	@Test
	public void testTheJubblyDeathEndsOnTheCorpse() throws Exception
	{
		RetroAssetBundle bundle = loadBundle();
		RetroClip death = bundle.getClip(3466);
		RetroClip corpse = bundle.getClip(6807);
		assertNotNull(death);
		assertNotNull(corpse);
		assertEquals(18, death.getFrameCount());
		assertEquals(2, corpse.getFrameCount());
		assertEquals(300_382, death.getRigId());
		assertEquals(300_382, corpse.getRigId());
		assertTrue(sameFrame(corpse, 0, corpse, 1));
		assertTrue("the death ends on the corpse", sameFrame(death, 17, corpse, 0));
		for (int frame = 0; frame < 17; frame++)
		{
			assertFalse("frame " + frame + " is the corpse", sameFrame(death, frame, corpse, 0));
		}

		// The 2006 rig is the Feb chompy rig under its own id
		RetroRig rig2006 = bundle.getRig(300_382);
		RetroRig feb = bundle.getRig(100_228);
		assertEquals(feb.getTransformCount(), rig2006.getTransformCount());
		for (int t = 0; t < feb.getTransformCount(); t++)
		{
			assertEquals(feb.getType(t), rig2006.getType(t));
			assertArrayEquals(feb.getGroups(t), rig2006.getGroups(t));
		}
	}

	private static boolean sameFrame(RetroClip clip, int a, int b)
	{
		return sameFrame(clip, a, clip, b);
	}

	private static boolean sameFrame(RetroClip clip, int a, RetroClip other, int b)
	{
		if (clip.getOpCount(a) != other.getOpCount(b))
		{
			return false;
		}
		for (int op = 0; op < clip.getOpCount(a); op++)
		{
			if (clip.getTransform(a, op) != other.getTransform(b, op)
				|| clip.getDx(a, op) != other.getDx(b, op)
				|| clip.getDy(a, op) != other.getDy(b, op)
				|| clip.getDz(a, op) != other.getDz(b, op))
			{
				return false;
			}
		}
		return true;
	}

	private static void assertResolves(RetroAssetBundle bundle, RetroNpcData data, boolean nov)
	{
		int base = data.getAssetKeyBase();
		for (int part : data.getInjectedModelIds())
		{
			assertNotNull("mesh " + (base + part) + " is missing from the bundle", bundle.getMesh(base + part));
		}

		for (int anim : new int[]{data.getIdleAnimationId(), data.getWalkAnimationId(), data.getDeathAnimationId()})
		{
			RetroClip clip = bundle.getClip(base + anim);
			assertNotNull("clip " + (base + anim) + " is missing from the bundle", clip);
			assertEquals("clip " + (base + anim) + " is on rig " + clip.getRigId(),
				nov, isNovRig(clip.getRigId()));
		}
	}

	/** Nov-2005 rigs sit at 200000; Dec-2006 rigs at 300000 are not Nov. */
	private static boolean isNovRig(int rigId)
	{
		return rigId >= 200_000 && rigId < 300_000;
	}

	private static RetroAssetBundle loadBundle() throws Exception
	{
		try (InputStream in = RetroNpcSwapperPlugin.class.getResourceAsStream("retro-assets.dat"))
		{
			assertNotNull("retro-assets.dat is missing - run ./gradlew generateRetroAssets", in);
			RetroAssetBundle bundle = RetroAssetCodec.read(in);

			Map<Integer, RetroClip> clips = bundle.getClips();
			assertFalse("bundle carries no clips", clips.isEmpty());
			return bundle;
		}
	}
}
