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
import com.retronpcswapper.inject.RetroBlend;
import com.retronpcswapper.inject.RetroClip;
import com.retronpcswapper.inject.RetroDecals;
import com.retronpcswapper.inject.RetroLighter;
import com.retronpcswapper.inject.RetroMesh;
import com.retronpcswapper.inject.RetroMeshMerger;
import com.retronpcswapper.inject.RetroModel;
import com.retronpcswapper.inject.RetroRig;
import com.retronpcswapper.inject.RetroSkinner;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.Value;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Animation;
import net.runelite.api.Client;
import net.runelite.api.Constants;
import net.runelite.api.DecorativeObject;
import net.runelite.api.GameObject;
import net.runelite.api.GameState;
import net.runelite.api.Model;
import net.runelite.api.ModelData;
import net.runelite.api.Perspective;
import net.runelite.api.Point;
import net.runelite.api.RuneLiteObjectController;
import net.runelite.api.Scene;
import net.runelite.api.Tile;
import net.runelite.api.TileObject;
import net.runelite.api.WorldView;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.hooks.DrawCallbacks;
import net.runelite.client.callback.RenderCallback;

/**
 * Puts 2005 scenery back: the pre-2006 pentagram on the Mystical wall charts, the old well, and
 * whatever else {@link RetroScenery} lists.
 * <p>
 * The live objects and their model ids mostly survive, but the 2005 meshes behind those ids were
 * overwritten and are nowhere else in the live cache, so the 2005 geometry comes from the bundle.
 * <p>
 * Scenery is static, uploaded into the renderer's zone geometry when the scene loads, so there
 * is no per-frame draw to substitute into the way there is for an NPC. Instead:
 * <ul>
 *   <li>The live object is left out of the upload through {@link RenderCallback#drawObject},
 *       which the GPU plugin and 117 HD both consult as they build each zone. Only the drawing is
 *       skipped - the object, its clickbox and its menu are untouched.</li>
 *   <li>A stand-in takes its place carrying a client model - a {@link RetroDecorController} on a
 *       wall, a {@link RetroGameObjectController} on the ground - and the draw callback swaps the
 *       2005 geometry onto it at {@code drawTemp}.</li>
 * </ul>
 * <p>
 * An animated object - the dairy cow - is drawn every frame rather than uploaded, but the client
 * asks {@link #drawObject} about it each time, so it is hidden the same way. Its stand-in keeps
 * its own place in the 2005 animation, and the 2005 geometry is posed for that frame as it is
 * swapped on.
 * <p>
 * Everything but {@link #drawObject} runs on the client thread.
 */
@Slf4j
@Singleton
public class RetroScenerySwapper implements RenderCallback
{
	/** Scene tiles per renderer zone - {@link Constants#CHUNK_SIZE} - as a shift. */
	private static final int ZONE_SHIFT = 3;

	/** Tiles between the extended scene's edge and the scene's first tile. */
	private static final int SCENE_OFFSET = (Constants.EXTENDED_SCENE_SIZE - Constants.SCENE_SIZE) / 2;

	/** Zone index of the scene's first tile - zones are counted from the extended scene's edge. */
	private static final int ZONE_OFFSET = SCENE_OFFSET >> ZONE_SHIFT;

	/** The quarter turns a scenery object can be placed at. */
	private static final int QUARTER_TURNS = 4;

	/** The 2005 client's contrast step: each unit of a definition's opcode 39 is five of the client's. */
	private static final int CONTRAST_STEP = 5;

	@Inject
	private Client client;

	@Inject
	private RetroAnimationSmoothing smoothing;

	/** Scratch blend, reused per draw. */
	private final RetroBlend blend = new RetroBlend();

	/**
	 * The scenery being hidden and drawn as 2005. Replaced whole, never modified in place.
	 * <p>
	 * Volatile because {@link #drawObject} reads it on the map loader thread.
	 */
	private volatile Set<RetroScenery> active = Collections.emptySet();

	/** Every restored object in the loaded scene, with the stand-ins placed for it. */
	private final Map<TileObject, Placed> placed = new HashMap<>();

	/**
	 * The scenery an object is restored as, and its stand-ins - two for a wall chart on both faces
	 * of a wall.
	 */
	@Value
	private static class Placed
	{
		RetroScenery scenery;
		List<RuneLiteObjectController> standIns;
	}

	/**
	 * The 2005 models, lit and bound, for each scenery the bundle brought - one for each quarter turn
	 * an object can be placed at, indexed by it.
	 *
	 * <p>One per turn because the client turns a scenery model to its placement before it lights it,
	 * so the light falls the same way on every copy whichever way it faces. Lighting the model once
	 * and turning the stand-in instead turns the shading with it: an object placed half a turn round
	 * is lit from behind, and a face the light should reach goes black.
	 */
	private final Map<RetroScenery, RetroModel[]> replacements = new EnumMap<>(RetroScenery.class);

	/** The client models each scenery's stand-ins carry, one per quarter turn, loaded as needed. */
	private final Map<RetroScenery, Model[]> carriers = new EnumMap<>(RetroScenery.class);

	/**
	 * The same carriers the other way round, recognized at draw time by identity alone - and each
	 * animated stand-in's own carrier, which is how a draw finds the frame that stand-in is on.
	 */
	private final Map<Model, Carried> carried = new IdentityHashMap<>();

	/**
	 * Which scenery, at which quarter turn, a carrier stands for, and for an animated one, the
	 * stand-in's place in its animation.
	 */
	@Value
	private static class Carried
	{
		RetroScenery scenery;
		int quarterTurns;
		SequenceClock animation;
	}

	/**
	 * What an animated scenery is posed from: its 2005 mesh unturned, since a clip's ops are in the
	 * mesh's own space, and the clip and rig that move it.
	 */
	@Value
	static class Posable
	{
		RetroMesh mesh;
		RetroRig rig;
		RetroClip clip;
	}

	private final Map<RetroScenery, Posable> posables = new EnumMap<>(RetroScenery.class);

	private final RetroSkinner skinner = new RetroSkinner();

	/**
	 * Whether a scene object is one this hides: a restored object, placed the way its stand-in
	 * reproduces, while its scenery is active.
	 */
	static boolean shouldHide(TileObject object, Set<RetroScenery> active)
	{
		if (active.isEmpty())
		{
			return false;
		}
		RetroScenery scenery = RetroScenery.forObject(object);
		return scenery != null && active.contains(scenery);
	}

	@Override
	public boolean drawObject(Scene scene, TileObject object)
	{
		return !shouldHide(object, active);
	}

	/**
	 * Takes the 2005 meshes from a freshly loaded bundle.
	 */
	public void setBundle(RetroAssetBundle bundle)
	{
		replacements.clear();
		posables.clear();
		for (RetroScenery scenery : RetroScenery.values())
		{
			if (scenery.source != RetroScenery.Source.BUNDLE)
			{
				continue;
			}

			RetroMesh mesh = mesh(bundle, scenery);
			if (mesh == null)
			{
				continue;
			}

			if (scenery.isAnimated())
			{
				RetroClip clip = bundle.getClip(scenery.animationId);
				RetroRig rig = clip == null ? null : bundle.getRig(clip.getRigId());
				if (rig == null)
				{
					log.debug("Bundle has no clip {} to animate {}; it stays as it is", scenery.animationId, scenery);
					continue;
				}
				posables.put(scenery, new Posable(mesh, rig, clip));
			}

			RetroModel[] turned = new RetroModel[QUARTER_TURNS];
			for (int quarters = 0; quarters < QUARTER_TURNS; quarters++)
			{
				turned[quarters] = light(rotate(mesh, quarters), scenery);
			}
			replacements.put(scenery, turned);
		}
	}

	/**
	 * Brings the swap in line with what is wanted, doing nothing for scenery already in the state
	 * asked for.
	 *
	 * @param wanted the scenery that should show as 2005 - which also needs a renderer attached to
	 *               draw it, or the live objects would simply vanish
	 */
	public void refresh(Set<RetroScenery> wanted)
	{
		Set<RetroScenery> next = EnumSet.noneOf(RetroScenery.class);
		for (RetroScenery scenery : wanted)
		{
			if (isReady(scenery) && canCarry(scenery))
			{
				next.add(scenery);
			}
		}

		if (next.equals(active))
		{
			return;
		}

		// What is switching either way
		Set<RetroScenery> changed = EnumSet.noneOf(RetroScenery.class);
		changed.addAll(next);
		changed.addAll(active);
		changed.removeIf(scenery -> next.contains(scenery) && active.contains(scenery));

		if (!next.isEmpty())
		{
			// An object that spawned while its carrier could not be loaded went untracked, and would
			// now be hidden with nothing in its place - so pick up any the spawns missed first
			scanLoadedScene();
		}

		active = Collections.unmodifiableSet(next);
		for (Placed object : placed.values())
		{
			if (!changed.contains(object.getScenery()))
			{
				continue;
			}

			for (RuneLiteObjectController controller : object.getStandIns())
			{
				if (next.contains(object.getScenery()))
				{
					client.registerRuneLiteObject(controller);
				}
				else
				{
					client.removeRuneLiteObject(controller);
				}
			}
		}

		// The live objects already uploaded have to be uploaded again for the change to show
		invalidateZones(changed);
	}

	public void onSpawned(TileObject object)
	{
		RetroScenery scenery = RetroScenery.forObject(object);
		if (scenery == null)
		{
			if (RetroScenery.forObject(object.getId()) != null)
			{
				log.debug("Object {} at {} is placed with config {}; leaving it alone",
					object.getId(), object.getWorldLocation(), configOf(object));
			}
			return;
		}

		if (placed.containsKey(object))
		{
			return;
		}

		List<RuneLiteObjectController> controllers = new ArrayList<>(2);
		if (object instanceof DecorativeObject)
		{
			DecorativeObject decoration = (DecorativeObject) object;
			int config = decoration.getConfig();
			int type = ObjectPlacement.type(config);
			RetroScenery drawn = scenery == RetroScenery.VARROCK_HANGING_BANNER
				? RetroScenery.wallHanging(hasSameDecoration(decoration, 1), hasSameDecoration(decoration, -1))
				: scenery;
			for (boolean second : RetroDecorController.isDrawnTwice(type) ? new boolean[]{false, true} : new boolean[]{false})
			{
				Model model = carrier(drawn,
					RetroDecorController.quarterTurns(type, ObjectPlacement.orientation(config), second));
				if (model == null)
				{
					return;
				}
				controllers.add(new RetroDecorController(decoration, model, second));
			}
		}
		else
		{
			GameObject gameObject = (GameObject) object;
			int quarterTurns = (ObjectPlacement.orientation(gameObject.getConfig()) + scenery.turn.quarters()) % QUARTER_TURNS;
			if (scenery.isHideOnly())
			{
				// Tracked with no stand-ins, so its zone is still rebuilt as it switches
			}
			else if (scenery.isAnimated())
			{
				RetroGameObjectController controller = animatedStandIn(scenery, quarterTurns, gameObject);
				if (controller == null)
				{
					return;
				}
				controllers.add(controller);
			}
			else
			{
				Model model = carrier(scenery, quarterTurns);
				if (model == null)
				{
					return;
				}
				controllers.add(new RetroGameObjectController(gameObject, model, null));
			}
		}

		placed.put(object, new Placed(scenery, controllers));
		if (active.contains(scenery))
		{
			for (RuneLiteObjectController controller : controllers)
			{
				client.registerRuneLiteObject(controller);
			}
		}
	}

	/** Whether the tile a step east or north (or west or south) holds the same decoration, placed the same way. */
	private boolean hasSameDecoration(DecorativeObject decoration, int step)
	{
		WorldView worldView = client.getTopLevelWorldView();
		Scene scene = worldView == null ? null : worldView.getScene();
		if (scene == null)
		{
			return false;
		}
		Tile[][] plane = scene.getExtendedTiles()[decoration.getPlane()];
		int offset = (plane.length - Constants.SCENE_SIZE) / 2;
		LocalPoint location = decoration.getLocalLocation();
		int x = location.getSceneX() + offset;
		int y = location.getSceneY() + offset;
		return isSameDecoration(decoration, tileAt(plane, x + step, y))
			|| isSameDecoration(decoration, tileAt(plane, x, y + step));
	}

	private static Tile tileAt(Tile[][] plane, int x, int y)
	{
		return x < 0 || y < 0 || x >= plane.length || y >= plane[x].length ? null : plane[x][y];
	}

	private static boolean isSameDecoration(DecorativeObject decoration, Tile tile)
	{
		DecorativeObject other = tile == null ? null : tile.getDecorativeObject();
		return other != null && other.getId() == decoration.getId() && other.getConfig() == decoration.getConfig();
	}

	public void onDespawned(TileObject object)
	{
		Placed removed = placed.remove(object);
		if (removed != null)
		{
			remove(removed);
		}
	}

	/**
	 * A new scene is loading. Its objects arrive as spawns of their own, and the old ones are not
	 * guaranteed a despawn, so the stand-ins go now.
	 */
	public void onLoading()
	{
		removeAll();
	}

	/**
	 * A scene has loaded. Picks up the restored objects that did not arrive as spawns - the ring
	 * beyond the scene proper - and has the zones of those being drawn as 2005 rebuilt, since the
	 * renderer may have reused zones built before they had stand-ins.
	 */
	public void onLoaded()
	{
		Set<TileObject> before = new HashSet<>(placed.keySet());
		scanLoadedScene();

		List<TileObject> added = new ArrayList<>();
		for (Map.Entry<TileObject, Placed> entry : placed.entrySet())
		{
			if (!before.contains(entry.getKey()) && active.contains(entry.getValue().getScenery()))
			{
				added.add(entry.getKey());
			}
		}
		invalidate(added);
	}

	/**
	 * Picks up the restored objects in a scene that loaded before they could be tracked - at
	 * startup, and as scenery is switched on. From then on the spawn events keep track.
	 */
	public void scanLoadedScene()
	{
		if (client.getGameState() != GameState.LOGGED_IN)
		{
			return;
		}

		WorldView worldView = client.getTopLevelWorldView();
		Scene scene = worldView == null ? null : worldView.getScene();
		if (scene == null)
		{
			return;
		}

		// The extended tiles: the GPU plugin draws a wider ring of the map than the scene proper, and
		// objects out there never arrive as spawns
		for (Tile[][] plane : scene.getExtendedTiles())
		{
			for (Tile[] column : plane)
			{
				for (Tile tile : column)
				{
					if (tile == null)
					{
						continue;
					}

					DecorativeObject decoration = tile.getDecorativeObject();
					if (decoration != null)
					{
						onSpawned(decoration);
					}

					// An object bigger than a tile is on every tile it covers; onSpawned skips the repeats
					for (GameObject gameObject : tile.getGameObjects())
					{
						if (gameObject != null)
						{
							onSpawned(gameObject);
						}
					}
				}
			}
		}
	}

	/**
	 * Swaps the 2005 geometry onto a stand-in's carrier as it is drawn, or returns null for
	 * anything else.
	 * <p>
	 * Recognized by the model alone. Asking the renderable for its model instead would pose an
	 * NPC or player all over again, into the shared buffer the model being drawn sits in.
	 */
	public Model substitute(Model vanilla)
	{
		Carried carrier = vanilla == null ? null : carried.get(vanilla);
		if (carrier == null || !active.contains(carrier.getScenery()))
		{
			return null;
		}

		RetroModel[] turned = replacements.get(carrier.getScenery());
		if (turned == null)
		{
			return null;
		}

		RetroModel model = turned[carrier.getQuarterTurns()];
		Posable posable = posables.get(carrier.getScenery());
		SequenceClock clock = carrier.getAnimation();
		if (posable != null && clock != null)
		{
			int frame = clock.getFrame();
			int quarterTurns = carrier.getQuarterTurns();
			// The clock loops, so the blend does too
			if (smoothing.blends(clock.getAnimationId())
				&& blend.compute(posable.getClip(), frame, clock.getElapsed(), clock.getLengths(), clock.getFrameStep(), true))
			{
				pose(posable, frame, blend.next, blend.t, blend.interval, quarterTurns, model);
			}
			else
			{
				pose(posable, frame, quarterTurns, model);
			}
		}
		return model;
	}

	/**
	 * Poses an animated scenery's 2005 mesh at one frame of its clip into a model of the same mesh,
	 * then turns it to its placement. In that order: the clip moves the mesh in its own space, so
	 * posing it already turned would send every translation and turn the wrong way.
	 *
	 * <p>Every stand-in of a scenery at one quarter turn shares the model it is posed into, which is
	 * safe for the reason the NPCs' shared model is: each draw is uploaded before the next is posed.
	 * The colours stay as lit at rest, as an NPC's do.
	 */
	void pose(Posable posable, int frame, int quarterTurns, RetroModel into)
	{
		pose(posable, frame, -1, 0, 0, quarterTurns, into);
	}

	/** As above, blended {@code t} cycles of {@code interval} of the way from the frame to {@code next}. */
	void pose(Posable posable, int frame, int next, float t, int interval, int quarterTurns, RetroModel into)
	{
		RetroMesh mesh = posable.getMesh();
		float[] x = into.getVerticesX();
		float[] z = into.getVerticesZ();
		skinner.pose(mesh, posable.getRig(), posable.getClip(), frame, next, t, interval, x, into.getVerticesY(), z);
		ObjectPlacement.turn(x, z, mesh.getVerticesCount(), quarterTurns);
		into.calculateBoundsCylinder();
	}

	/**
	 * The stand-ins drawn in an object's place, or an empty list when the object is drawn as it is.
	 * For outlining: anything outlining the object itself traces the live model the renderer no
	 * longer draws.
	 */
	public List<RuneLiteObjectController> getStandIns(TileObject object)
	{
		Placed standing = placed.get(object);
		return standing != null && active.contains(standing.getScenery())
			? standing.getStandIns() : Collections.emptyList();
	}

	/**
	 * The model a stand-in shows: the 2005 geometry swapped onto its carrier, or the carrier itself.
	 */
	public Model getDrawnModel(RuneLiteObjectController standIn)
	{
		Model carrier = standIn.getModel();
		Model replacement = substitute(carrier);
		return replacement != null ? replacement : carrier;
	}

	/**
	 * Whether a stand-in being drawn sits where the renderer is hiding the scenery this frame - an
	 * upper floor, under a roof the client has taken off. The object it stands in for is hidden
	 * there, so the stand-in must be too. Anything that is not a stand-in is left to the client.
	 */
	public boolean isHidden(Scene scene, GameObject gameObject, Model model, RetroDrawCallbacks.SceneLevels levels)
	{
		return model != null && carried.containsKey(model) && isHiddenAt(scene, gameObject, levels);
	}

	/** Whether the renderer hides scenery on a stand-in's tile this frame. */
	static boolean isHiddenAt(Scene scene, GameObject gameObject, RetroDrawCallbacks.SceneLevels levels)
	{
		int offset = scene.getWorldViewId() == WorldView.TOPLEVEL ? SCENE_OFFSET : 0;
		int x = (gameObject.getX() >> Perspective.LOCAL_COORD_BITS) + offset;
		int y = (gameObject.getY() >> Perspective.LOCAL_COORD_BITS) + offset;
		int level = gameObject.getPlane();

		byte[][][] settings = scene.getExtendedTileSettings();
		int[][][] roofs = scene.getRoofs();
		if (settings == null || roofs == null || x < 0 || y < 0
			|| x >= settings[0].length || y >= settings[0][0].length)
		{
			return false;
		}

		return isHidden(drawnLevel(settings, level, x, y), roofId(settings, roofs, level, x, y), levels);
	}

	/** The level the renderer draws a tile with: the ground floor's for one meant to be seen from below. */
	static int drawnLevel(byte[][][] settings, int level, int x, int y)
	{
		int mapLevel = level;
		if ((settings[1][x][y] & Constants.TILE_FLAG_BRIDGE) != 0)
		{
			mapLevel++;
		}
		boolean visibleBelow = mapLevel < Constants.MAX_Z && (settings[mapLevel][x][y] & Constants.TILE_FLAG_VIS_BELOW) != 0;
		return visibleBelow ? 0 : level;
	}

	/**
	 * The renderer's rule for which scenery it draws: the levels from the lowest to the highest
	 * asked for, except that above the player's own level, tiles under a roof the client has taken
	 * off are left out.
	 */
	static boolean isHidden(int level, int roofId, RetroDrawCallbacks.SceneLevels levels)
	{
		if (level < levels.getMinLevel() || level > levels.getMaxLevel())
		{
			return true;
		}
		return level > levels.getLevel() && roofId > 0 && levels.getHideRoofIds().contains(roofId);
	}

	/**
	 * The roof a tile is drawn under, as the renderer works it out when it builds the tile into a
	 * zone: the roof of the level beneath, counting a bridge as a level higher, and none for a tile
	 * that is meant to be seen from below.
	 */
	static int roofId(byte[][][] settings, int[][][] roofs, int level, int x, int y)
	{
		int mapLevel = level;
		if ((settings[1][x][y] & Constants.TILE_FLAG_BRIDGE) != 0)
		{
			mapLevel++;
		}

		boolean visibleBelow = mapLevel < Constants.MAX_Z && (settings[mapLevel][x][y] & Constants.TILE_FLAG_VIS_BELOW) != 0;
		if (visibleBelow || mapLevel == 0)
		{
			return 0;
		}
		return roofs[mapLevel - 1][x][y];
	}

	/**
	 * The renderer zones a footprint covers, from its south-west to its north-east scene tile, each
	 * packed as {@code zoneX << 16 | zoneZ}. An object bigger than a tile can straddle a zone edge;
	 * rebuilding every zone it touches is the safe side of which one the renderer filed it under.
	 */
	static Set<Integer> zones(int minSceneX, int minSceneY, int maxSceneX, int maxSceneY)
	{
		Set<Integer> zones = new HashSet<>();
		for (int zoneX = minSceneX >> ZONE_SHIFT; zoneX <= maxSceneX >> ZONE_SHIFT; zoneX++)
		{
			for (int zoneZ = minSceneY >> ZONE_SHIFT; zoneZ <= maxSceneY >> ZONE_SHIFT; zoneZ++)
			{
				zones.add((zoneX + ZONE_OFFSET) << 16 | (zoneZ + ZONE_OFFSET));
			}
		}
		return zones;
	}

	/**
	 * Puts the live scenery back. Called as the plugin stops.
	 */
	public void shutDown()
	{
		refresh(Collections.emptySet());
		removeAll();
		replacements.clear();
		posables.clear();
		carriers.clear();
		carried.clear();
	}

	private void removeAll()
	{
		for (Placed object : placed.values())
		{
			remove(object);
		}
		placed.clear();
	}

	/**
	 * Takes an object's stand-ins out of the scene, and forgets an animated one's carrier, which no
	 * other stand-in shares.
	 */
	private void remove(Placed object)
	{
		for (RuneLiteObjectController controller : object.getStandIns())
		{
			client.removeRuneLiteObject(controller);
			if (object.getScenery().isAnimated())
			{
				carried.remove(controller.getModel());
			}
		}
	}

	/**
	 * Has the renderer rebuild every zone holding an object of the given scenery. Only those: a zone
	 * the renderer has not built yet is not safe to invalidate, and one holding a placed object was
	 * built for it.
	 */
	private void invalidateZones(Set<RetroScenery> scenery)
	{
		List<TileObject> objects = new ArrayList<>();
		for (Map.Entry<TileObject, Placed> entry : placed.entrySet())
		{
			if (scenery.contains(entry.getValue().getScenery()))
			{
				objects.add(entry.getKey());
			}
		}
		invalidate(objects);
	}

	/** Has the renderer rebuild every zone holding one of the given objects. */
	private void invalidate(List<TileObject> objects)
	{
		DrawCallbacks drawCallbacks = client.getDrawCallbacks();
		if (drawCallbacks == null || client.getGameState() != GameState.LOGGED_IN || objects.isEmpty())
		{
			return;
		}

		Map<Scene, Set<Integer>> invalidated = new HashMap<>();
		for (TileObject object : objects)
		{
			WorldView worldView = object.getWorldView();
			Scene scene = worldView == null ? null : worldView.getScene();
			if (scene == null)
			{
				continue;
			}

			Set<Integer> done = invalidated.computeIfAbsent(scene, s -> new HashSet<>());
			for (int zone : zonesOf(object))
			{
				if (done.add(zone))
				{
					drawCallbacks.invalidateZone(scene, zone >>> 16, zone & 0xFFFF);
				}
			}
		}
	}

	private static Set<Integer> zonesOf(TileObject object)
	{
		if (object instanceof GameObject)
		{
			GameObject gameObject = (GameObject) object;
			Point min = gameObject.getSceneMinLocation();
			Point max = gameObject.getSceneMaxLocation();
			return zones(min.getX(), min.getY(), max.getX(), max.getY());
		}

		LocalPoint location = object.getLocalLocation();
		return zones(location.getSceneX(), location.getSceneY(), location.getSceneX(), location.getSceneY());
	}

	private static int configOf(TileObject object)
	{
		if (object instanceof DecorativeObject)
		{
			return ((DecorativeObject) object).getConfig();
		}
		return object instanceof GameObject ? ((GameObject) object).getConfig() : -1;
	}

	/**
	 * Whether a scenery's 2005 model is to hand: from the bundle once it has loaded, or from the live
	 * cache, where the carrier is the 2005 model itself.
	 */
	private boolean isReady(RetroScenery scenery)
	{
		return scenery.source != RetroScenery.Source.BUNDLE || replacements.containsKey(scenery);
	}

	/**
	 * Whether a scenery's stand-ins will have a carrier. Asked of the model directly for an animated
	 * one: each of its stand-ins loads its own, and a shared one made here would go unused.
	 */
	private boolean canCarry(RetroScenery scenery)
	{
		if (scenery.isHideOnly())
		{
			return true;
		}
		return scenery.isAnimated()
			? client.loadModelData(scenery.meshId) != null
			: carrier(scenery, 0) != null;
	}

	/**
	 * A stand-in for one animated object, with a carrier of its own, so that drawing it finds this
	 * object's frame. It starts at a random frame, as the client starts an animated object placed in
	 * the map whose sequence loops - neighbouring cows do not chew in step.
	 */
	private RetroGameObjectController animatedStandIn(RetroScenery scenery, int quarterTurns, GameObject object)
	{
		ModelData data = client.loadModelData(scenery.meshId);
		Animation sequence = client.loadAnimation(scenery.animationId);
		if (data == null || sequence == null)
		{
			return null;
		}

		SequenceClock animation = new SequenceClock(scenery.animationId, sequence.getFrameLengths(), sequence.getFrameStep());
		if (sequence.getFrameStep() != -1 && sequence.getNumFrames() > 0)
		{
			animation.setFrame(ThreadLocalRandom.current().nextInt(sequence.getNumFrames()));
		}

		Model carrier = data.light();
		carried.put(carrier, new Carried(scenery, quarterTurns, animation));
		return new RetroGameObjectController(object, carrier, animation);
	}

	/**
	 * A scenery's 2005 mesh: its one part, or its parts merged the way the client merges a
	 * definition's models, recolored as its definition asks. Null when the bundle lacks a part.
	 */
	private static RetroMesh mesh(RetroAssetBundle bundle, RetroScenery scenery)
	{
		List<RetroMesh> parts = new ArrayList<>();
		for (int meshId : scenery.getMeshIds())
		{
			RetroMesh part = bundle.getMesh(meshId);
			if (part == null)
			{
				log.debug("Bundle has no mesh {}; {} stays as it is", meshId, scenery);
				return null;
			}
			parts.add(part);
		}
		return recolor(RetroMeshMerger.merge(scenery.meshId, parts),
			scenery.getRecolorFind(), scenery.getRecolorReplace());
	}

	/** A mesh with its face colours replaced pair by pair, sharing everything else with the original. */
	static RetroMesh recolor(RetroMesh mesh, short[] find, short[] replace)
	{
		if (find.length == 0)
		{
			return mesh;
		}

		short[] colors = mesh.getFaceColors().clone();
		for (int face = 0; face < colors.length; face++)
		{
			for (int pair = 0; pair < find.length; pair++)
			{
				if (colors[face] == find[pair])
				{
					colors[face] = replace[pair];
					break;
				}
			}
		}

		return new RetroMesh(mesh.getId(), mesh.getPriority(), mesh.getVerticesX(), mesh.getVerticesY(),
			mesh.getVerticesZ(), mesh.getFaceIndices1(), mesh.getFaceIndices2(), mesh.getFaceIndices3(),
			colors, mesh.getFaceRenderTypes(), mesh.getFaceTransparencies(),
			mesh.getFaceRenderPriorities(), mesh.getFaceTextures(),
			mesh.getTextureCoords(), mesh.getTexIndices1(), mesh.getTexIndices2(), mesh.getTexIndices3(),
			mesh.getVertexGroups());
	}

	/**
	 * The live model a scenery's stand-ins at one quarter turn carry - lit afresh, so the instance is
	 * that scenery's at that turn alone and is told apart at draw time from every other model, its
	 * own live copy included.
	 *
	 * <p>For a mesh the live cache still holds, this is the 2005 model, turned to the quarter turns
	 * and then lit the way the 2005 definition lit it, as the client would. Nothing is swapped onto
	 * it at draw time; it only needs recognizing.
	 */
	private Model carrier(RetroScenery scenery, int quarterTurns)
	{
		Model[] turned = carriers.computeIfAbsent(scenery, s -> new Model[QUARTER_TURNS]);
		if (turned[quarterTurns] == null)
		{
			ModelData data = client.loadModelData(scenery.meshId);
			Model carrier;
			if (data == null)
			{
				carrier = null;
			}
			else if (scenery.source == RetroScenery.Source.LIVE_CACHE)
			{
				carrier = rotate(recolor(data.cloneVertices(), scenery), quarterTurns).light(
					ModelData.DEFAULT_AMBIENT + scenery.ambient,
					ModelData.DEFAULT_CONTRAST + scenery.contrast * CONTRAST_STEP,
					ModelData.DEFAULT_X, ModelData.DEFAULT_Y, ModelData.DEFAULT_Z);
			}
			else
			{
				carrier = data.light();
			}
			if (carrier != null)
			{
				turned[quarterTurns] = carrier;
				carried.put(carrier, new Carried(scenery, quarterTurns, null));
			}
		}
		return turned[quarterTurns];
	}

	/**
	 * A mesh turned by whole quarter turns about its vertical axis, the way the client turns a
	 * scenery model to its placement before lighting it. Shares everything but the turned vertex
	 * positions with the mesh it came from.
	 */
	static RetroMesh rotate(RetroMesh mesh, int quarterTurns)
	{
		if (quarterTurns == 0)
		{
			return mesh;
		}

		int count = mesh.getVerticesCount();
		float[] x = Arrays.copyOf(mesh.getVerticesX(), count);
		float[] z = Arrays.copyOf(mesh.getVerticesZ(), count);
		ObjectPlacement.turn(x, z, count, quarterTurns);

		return new RetroMesh(mesh.getId(), mesh.getPriority(), x, mesh.getVerticesY(), z,
			mesh.getFaceIndices1(), mesh.getFaceIndices2(), mesh.getFaceIndices3(),
			mesh.getFaceColors(), mesh.getFaceRenderTypes(), mesh.getFaceTransparencies(),
			mesh.getFaceRenderPriorities(), mesh.getFaceTextures(),
			mesh.getTextureCoords(), mesh.getTexIndices1(), mesh.getTexIndices2(), mesh.getTexIndices3(),
			mesh.getVertexGroups());
	}

	/** Recolours a live model as the 2005 definition asks. The caller hands over a copy. */
	private static ModelData recolor(ModelData data, RetroScenery scenery)
	{
		short[] find = scenery.getRecolorFind();
		short[] replace = scenery.getRecolorReplace();
		if (find.length > 0)
		{
			data.cloneColors();
			for (int pair = 0; pair < find.length; pair++)
			{
				data.recolor(find[pair], replace[pair]);
			}
		}
		return data;
	}

	/**
	 * Turns a live model's vertices in place by whole quarter turns, as {@link #rotate(RetroMesh, int)}
	 * turns a bundled one. The caller hands over a copy with its own vertices.
	 */
	private static ModelData rotate(ModelData data, int quarterTurns)
	{
		ObjectPlacement.turn(data.getVerticesX(), data.getVerticesZ(), data.getVerticesCount(), quarterTurns);
		return data;
	}

	/**
	 * Lights a 2005 mesh the way the 2005 client lit scenery: the client's base ambient and
	 * contrast plus the definition's own adjustments. Then, for a mesh that paints detail on by
	 * priority, brings that detail to the front, where the 2005 client drew it and a
	 * depth-buffered renderer does not - see {@link RetroScenery#hasPaintedDetail}.
	 */
	static RetroModel light(RetroMesh mesh, RetroScenery scenery)
	{
		int faceCount = mesh.getFaceCount();
		int[] colors1 = new int[faceCount];
		int[] colors2 = new int[faceCount];
		int[] colors3 = new int[faceCount];

		RetroLighter.light(
			mesh.getVerticesCount(), mesh.getVerticesX(), mesh.getVerticesY(), mesh.getVerticesZ(),
			faceCount, mesh.getFaceIndices1(), mesh.getFaceIndices2(), mesh.getFaceIndices3(),
			mesh.getFaceColors(), mesh.getFaceRenderTypes(), mesh.getFaceTextures(),
			ModelData.DEFAULT_AMBIENT + scenery.ambient,
			ModelData.DEFAULT_CONTRAST + scenery.contrast * CONTRAST_STEP,
			ModelData.DEFAULT_X, ModelData.DEFAULT_Y, ModelData.DEFAULT_Z,
			colors1, colors2, colors3);

		RetroModel model = new RetroModel();
		model.bind(mesh, colors1, colors2, colors3);
		if (scenery.hasPaintedDetail())
		{
			// Moves the model's own copy of the vertices; the mesh is shared by every quarter turn
			RetroDecals.lift(model, 0);
		}
		return model;
	}
}
