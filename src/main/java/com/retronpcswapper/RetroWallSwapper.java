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

import com.retronpcswapper.compatibility.RendererChain;
import com.retronpcswapper.inject.RetroAssetBundle;
import com.retronpcswapper.inject.RetroDecals;
import com.retronpcswapper.inject.RetroLighter;
import com.retronpcswapper.inject.RetroMesh;
import com.retronpcswapper.inject.RetroModel;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.Value;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Client;
import net.runelite.api.Constants;
import net.runelite.api.GameObject;
import net.runelite.api.GameState;
import net.runelite.api.Model;
import net.runelite.api.ModelData;
import net.runelite.api.Perspective;
import net.runelite.api.Point;
import net.runelite.api.Scene;
import net.runelite.api.Tile;
import net.runelite.api.TileObject;
import net.runelite.api.WallObject;
import net.runelite.api.WorldView;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.hooks.DrawCallbacks;
import net.runelite.client.callback.RenderCallback;

/**
 * Draws the Varrock stone walls and buttresses {@link RetroWall} lists in the 2005 brick texture, on their live
 * shapes and placements. The same hide-and-stand-in approach as {@link RetroScenerySwapper}: the
 * wall is left out of the renderer's zone geometry through {@link #drawObject}, and a stand-in
 * carrying a client model takes its place, the repainted geometry swapped onto it at
 * {@code drawTemp}.
 * <p>
 * Nothing is tracked while switched off. Everything but {@link #drawObject} runs on the client
 * thread.
 */
@Slf4j
@Singleton
public class RetroWallSwapper implements RenderCallback
{
	/** The unscaled size, as the client's resize reads it. */
	private static final int UNSCALED = 128;

	@Inject
	private Client client;

	/** The families asked for by config, with a renderer attached. */
	private Set<RetroWall.Family> wanted = Collections.emptySet();

	/**
	 * The families drawn repainted: those wanted, once the meshes are to hand. Replaced whole;
	 * volatile for {@link #drawObject}.
	 */
	private volatile Set<RetroWall.Family> active = Collections.emptySet();

	/** Whether walls with a 2005 window wear it, in place of their own repainted. */
	private boolean windows;
	private boolean activeWindows;

	/** Repainted meshes by {@link RetroWall#meshKey} and {@link RetroWall#windowKey}. Replaced whole; volatile for {@link #drawObject}. */
	private volatile Map<Integer, RetroMesh> meshes = Collections.emptyMap();

	/** Every listed wall in the loaded scene, with the stand-ins drawn in its place. */
	private final Map<TileObject, List<RetroWallController>> placed = new HashMap<>();

	/** The pieces walls that follow no ground share, by how they were built. */
	private final Map<Long, Piece> pieces = new HashMap<>();

	/** What each carrier stands for, recognized at draw time by identity alone. */
	private final Map<Model, RetroModel> carried = new IdentityHashMap<>();

	/** Varrock's wall-top walkways, painted while its walls are, and the zones they are in. */
	private final RetroWalkwayPainter walkways = new RetroWalkwayPainter();
	private final Set<Integer> walkwayZones = new HashSet<>();

	/** The planks drawn over the walkways' half tiles. */
	private final List<RetroWallController> walkwayStandIns = new ArrayList<>();

	/** The live model a half tile's stand-in carries, squashed to a tile, for the client to cull by. */
	private static final int WALKWAY_CARRIER = 2064;
	private static final int HALF_TILE = 64;

	/** How far the extended tiles reach past the scene proper. */
	private static final int SCENE_OFFSET = (Constants.EXTENDED_SCENE_SIZE - Constants.SCENE_SIZE) / 2;

	/** The switch came while zones could not be rebuilt: they are, once the scene has loaded. */
	private boolean stale;

	/** Whether a scene has loaded yet, and so whether the renderer may hold zones to reuse. */
	private boolean sceneSeen;

	/** One part of a placed wall: its type, the live model, the quarter turns it is drawn at, and whether mirrored. */
	@Value
	static class Part
	{
		int type;
		int model;
		int quarterTurns;
		boolean mirrored;
	}

	/**
	 * A wall part turned, mirrored, scaled and lit for one definition: the client model its
	 * stand-ins carry, the repainted model swapped in for it, and the mesh and lit colours a
	 * contoured copy is made from.
	 */
	@Value
	private static class Piece
	{
		Model carrier;
		RetroModel model;
		RetroMesh mesh;
		int[][] colors;
	}

	@Override
	public boolean drawObject(Scene scene, TileObject object)
	{
		return !shouldHide(scene, object, active, meshes);
	}

	/** Whether the renderer leaves a scene object out: a listed wall this can draw, of an active family. */
	static boolean shouldHide(Scene scene, TileObject object, Set<RetroWall.Family> active, Map<Integer, RetroMesh> meshes)
	{
		if (active.isEmpty())
		{
			return false;
		}
		RetroWall wall = RetroWall.forObject(object.getId());
		return wall != null && active.contains(wall.getFamily()) && material(wall, object, scene) != RetroRoofMaterials.NONE
			&& canDraw(wall, parts(object, wall), meshes);
	}

	/**
	 * The texture a roof's shingle is swapped for, {@link RetroRoofMaterials#NONE} where 2005 had no
	 * roof near and the live one stays. A wall's own texture otherwise.
	 * <p>
	 * The tile is read off the scene the object is in, which while a scene loads is not yet the
	 * one the client's world locations are worked out from.
	 */
	static int material(RetroWall wall, TileObject object, Scene scene)
	{
		if (wall.getFamily() != RetroWall.Family.VARROCK_ROOF)
		{
			return wall.getFamily().texture();
		}
		if (scene == null)
		{
			return RetroRoofMaterials.NONE;
		}
		return RetroRoofMaterials.at(scene.getBaseX() + (object.getX() >> Perspective.LOCAL_COORD_BITS),
			scene.getBaseY() + (object.getY() >> Perspective.LOCAL_COORD_BITS));
	}

	/**
	 * The parts the client draws for a placed wall, as its scene loader builds them: one per
	 * straight wall, post or corner post; an L corner as two, the first mirrored; a diagonal wall,
	 * placed as a game object, as one; scenery standing on its tile as one per model; a roof piece as
	 * one. Empty for anything else.
	 */
	static List<Part> parts(TileObject object, RetroWall wall)
	{
		int config;
		if (object instanceof WallObject)
		{
			config = ((WallObject) object).getConfig();
		}
		else if (object instanceof GameObject)
		{
			config = ((GameObject) object).getConfig();
		}
		else
		{
			return Collections.emptyList();
		}
		return parts(ObjectPlacement.type(config), ObjectPlacement.orientation(config), object instanceof WallObject, wall);
	}

	static List<Part> parts(int type, int orientation, boolean wallObject, RetroWall wall)
	{
		if (!wallObject)
		{
			if (type == RetroWall.TYPE_DIAGONAL || type >= RetroWall.FIRST_ROOF && type <= RetroWall.LAST_ROOF)
			{
				return Collections.singletonList(new Part(type, wall.modelFor(type), orientation, false));
			}
			if (type != RetroWall.TYPE_CENTREPIECE)
			{
				return Collections.emptyList();
			}
			List<Part> parts = new ArrayList<>();
			for (int model : wall.getCentrepiece())
			{
				parts.add(new Part(type, model, orientation, false));
			}
			return parts;
		}
		switch (type)
		{
			case 0:
			case 1:
			case 3:
				return Collections.singletonList(new Part(type, wall.modelFor(type), orientation, false));
			case RetroWall.TYPE_CORNER:
				// The client asks for orientation + 4, which mirrors the model, then the next quarter round
				return Arrays.asList(new Part(type, wall.modelFor(type), orientation, true),
					new Part(type, wall.modelFor(type), orientation + 1 & 3, false));
			default:
				return Collections.emptyList();
		}
	}

	static boolean canDraw(RetroWall wall, List<Part> parts, Map<Integer, RetroMesh> meshes)
	{
		if (parts.isEmpty())
		{
			return false;
		}
		for (Part part : parts)
		{
			if (part.getModel() == -1 || !meshes.containsKey(wall.meshKey(part.getModel())))
			{
				return false;
			}
		}
		return true;
	}

	/** Takes the repainted meshes from a freshly loaded bundle, rebuilding any walls already drawn. */
	public void setBundle(RetroAssetBundle bundle)
	{
		apply(Collections.emptySet());

		Map<Integer, RetroMesh> loaded = new HashMap<>();
		for (int key : RetroWall.meshKeys())
		{
			RetroMesh mesh = bundle.getMesh(RetroAssetBundle.REPAINTED_WALL_KEY_BASE + key);
			if (mesh != null)
			{
				loaded.put(key, mesh);
			}
		}
		Set<Integer> others = new HashSet<>(RetroWall.windowKeys().keySet());
		others.addAll(RetroWall.variantKeys());
		for (int key : others)
		{
			RetroMesh mesh = bundle.getMesh(RetroAssetBundle.REPAINTED_WALL_KEY_BASE + key);
			if (mesh != null)
			{
				loaded.put(key, mesh);
			}
		}
		if (loaded.size() < RetroWall.meshKeys().size() + others.size())
		{
			log.debug("Bundle has {} of {} repainted wall meshes", loaded.size(),
				RetroWall.meshKeys().size() + others.size());
		}
		pieces.clear();
		carried.clear();
		meshes = Collections.unmodifiableMap(loaded);

		apply(wanted);
	}

	/**
	 * Brings the walls in line with what is wanted.
	 *
	 * @param wanted the families to draw repainted - which needs a renderer attached, or the live
	 *               walls would simply vanish
	 * @param windows whether walls with a 2005 window wear it
	 */
	public void refresh(Set<RetroWall.Family> wanted, boolean windows)
	{
		this.windows = windows;
		this.wanted = Collections.unmodifiableSet(wanted.isEmpty()
			? EnumSet.noneOf(RetroWall.Family.class) : EnumSet.copyOf(wanted));
		apply(this.wanted);
	}

	/**
	 * Switches families on or off. Every wall is placed again, which a toggle can afford, and every
	 * zone that held one before or after is rebuilt.
	 */
	private void apply(Set<RetroWall.Family> wanted)
	{
		Set<RetroWall.Family> next = meshes.isEmpty() ? Collections.emptySet() : wanted;
		if (next.equals(active) && (windows == activeWindows || next.isEmpty()))
		{
			return;
		}

		Set<Integer> zones = zonesOfPlaced();
		removeAll();
		walkways.restore();
		removeWalkwayStandIns();
		zones.addAll(walkwayZones);
		walkwayZones.clear();
		if (windows != activeWindows)
		{
			// Pieces are keyed by the live model, whichever mesh they were built from
			pieces.clear();
			carried.clear();
			activeWindows = windows;
		}
		active = next;
		scanLoadedScene();
		zones.addAll(zonesOfPlaced());
		zones.addAll(paintWalkways());
		if (!invalidate(zones) && (sceneSeen || client.getGameState() == GameState.LOADING))
		{
			// Before the first scene there are no zones, and those built for it leave these walls out
			stale = true;
		}
	}

	public void onSpawned(TileObject object)
	{
		if (active.isEmpty() || placed.containsKey(object))
		{
			return;
		}
		RetroWall wall = RetroWall.forObject(object.getId());
		if (wall == null || !active.contains(wall.getFamily()))
		{
			return;
		}

		WorldView worldView = object.getWorldView();
		Scene scene = worldView == null ? null : worldView.getScene();
		int material = material(wall, object, scene);
		List<Part> parts = parts(object, wall);
		if (material == RetroRoofMaterials.NONE || !canDraw(wall, parts, meshes))
		{
			return;
		}
		if (activeWindows && wall.isGone())
		{
			// Hidden, with nothing in its place
			placed.put(object, Collections.emptyList());
			return;
		}

		List<RetroWallController> standIns = new ArrayList<>(parts.size());
		for (Part part : parts)
		{
			int variant = variant(wall, part, object, scene);
			Model carrier = wall.contoured ? contoured(wall, part, object, material, variant) : shared(wall, part, material, variant);
			if (carrier == null)
			{
				log.debug("No carrier for wall {} at {}; the live wall is hidden without a stand-in",
					object.getId(), object.getWorldLocation());
				continue;
			}
			standIns.add(new RetroWallController(object, carrier, wall.contoured && carrier != shared(wall, part, material, variant)));
		}

		placed.put(object, standIns);
		for (RetroWallController standIn : standIns)
		{
			client.registerRuneLiteObject(standIn);
		}
	}

	/**
	 * Which of a part's meshes a placement draws: the 2005 tent wall with its pole, or a wall with
	 * the arrow slits 2005 hung on its faces there. A slit gives way to anything live hangs on the
	 * same tile.
	 */
	private int variant(RetroWall wall, Part part, TileObject object, Scene scene)
	{
		boolean tent = wall.getFamily() == RetroWall.Family.VARROCK_TENT;
		if (scene == null || !tent && !wall.isSlitted())
		{
			return 0;
		}
		int x = scene.getBaseX() + (object.getX() >> Perspective.LOCAL_COORD_BITS);
		int y = scene.getBaseY() + (object.getY() >> Perspective.LOCAL_COORD_BITS);
		if (tent)
		{
			return activeWindows && part.getType() == 0 && wall.retroFor(part.getModel()) != -1 && RetroWall.hasTentPole(x, y)
				? RetroWall.TENT_POLE_VARIANT : 0;
		}
		if (part.isMirrored() ^ wall.mirrored && part.getType() != 0)
		{
			return 0;
		}

		int plane = object.getPlane();
		int turns = part.getQuarterTurns();
		int faces = RetroArrowSlits.get().faces(part.getType(), turns, x, y, plane);
		if ((faces & RetroWall.SLIT_FRONT) != 0 && isDecorated(scene, x, y, plane))
		{
			faces &= ~RetroWall.SLIT_FRONT;
		}
		boolean straight = part.getType() == 0;
		if ((faces & RetroWall.SLIT_BACK) != 0 && isDecorated(scene,
			straight ? RetroArrowSlits.backX(turns, x) : x, straight ? RetroArrowSlits.backY(turns, y) : y, plane))
		{
			faces &= ~RetroWall.SLIT_BACK;
		}
		return RetroWall.slitsOn(part.getModel(), faces);
	}

	private static boolean isDecorated(Scene scene, int worldX, int worldY, int plane)
	{
		Tile[][][] tiles = scene.getExtendedTiles();
		int x = worldX - scene.getBaseX() + SCENE_OFFSET;
		int y = worldY - scene.getBaseY() + SCENE_OFFSET;
		if (plane < 0 || plane >= tiles.length || x < 0 || y < 0 || x >= tiles[plane].length || y >= tiles[plane][x].length)
		{
			return false;
		}
		Tile tile = tiles[plane][x][y];
		return tile != null && tile.getDecorativeObject() != null;
	}

	public void onDespawned(TileObject object)
	{
		List<RetroWallController> standIns = placed.remove(object);
		if (standIns != null)
		{
			remove(standIns);
		}
	}

	/** A new scene is loading; its walls arrive as spawns of their own. */
	public void onLoading()
	{
		removeAll();
		walkways.forget();
		removeWalkwayStandIns();
		walkwayZones.clear();
	}

	/**
	 * A scene has loaded. Picks up the walls that did not arrive as spawns - the ring beyond the
	 * scene proper - and has their zones rebuilt, since the renderer may have reused zones built
	 * before they had stand-ins.
	 */
	public void onLoaded()
	{
		sceneSeen = true;
		if (active.isEmpty())
		{
			return;
		}
		long started = System.nanoTime();
		scanLoadedScene();
		// The zones were built with these walls already left out, so only a switch that could not
		// rebuild them leaves any to do. A rebuilt zone is not reused by the next scene, either
		Set<Integer> zones = new HashSet<>();
		if (stale)
		{
			zones.addAll(zonesOfPlaced());
			zones.addAll(walkwayZones);
		}
		zones.addAll(paintWalkways());
		stale = !invalidate(zones);
		log.debug("Walls loaded: {} placed, {} zones invalidated, {} ms",
			placed.size(), zones.size(), (System.nanoTime() - started) / 1_000_000);
	}

	/** Paints the loaded scene's walkways while Varrock's walls are drawn, returning the zones newly painted. */
	private Set<Integer> paintWalkways()
	{
		WorldView worldView = client.getTopLevelWorldView();
		Scene scene = worldView == null ? null : worldView.getScene();
		if (scene == null || client.getGameState() != GameState.LOGGED_IN || !active.contains(RetroWall.Family.VARROCK))
		{
			return Collections.emptySet();
		}
		if (!paintsFloors(client.getDrawCallbacks()))
		{
			// A renderer that lays its own floors has taken over: give it the live floor back whole
			log.debug("Walkways left to the renderer {}", RendererChain.base(client.getDrawCallbacks()));
			walkways.restore();
			removeWalkwayStandIns();
			Set<Integer> restored = new HashSet<>(walkwayZones);
			walkwayZones.clear();
			return restored;
		}
		Set<Integer> zones = walkways.paint(scene,
			client.getTextureProvider().getDefaultColor(RetroWalkwayPainter.PLANKS), this::placeWalkway);
		walkwayZones.addAll(zones);
		log.debug("{} walkway half tiles have stand-ins", walkwayStandIns.size());
		return zones;
	}

	/** Draws a half tile's planks on a stand-in of its own. */
	private boolean placeWalkway(Tile tile, int height, RetroMesh mesh, int[][] lights)
	{
		ModelData data = client.loadModelData(WALKWAY_CARRIER);
		if (data == null)
		{
			return false;
		}
		Model carrier = flatten(data.cloneVertices()).light();
		RetroModel model = new RetroModel();
		model.bind(mesh, lights[0], lights[1], lights[2]);
		carried.put(carrier, model);

		RetroWallController standIn = new RetroWallController(tile.getLocalLocation(), tile.getPlane(), height, carrier);
		walkwayStandIns.add(standIn);
		client.registerRuneLiteObject(standIn);
		return true;
	}

	/** Squashes a model onto one tile's floor, so it is culled as that floor would be. */
	private static ModelData flatten(ModelData data)
	{
		float[] x = data.getVerticesX();
		float[] y = data.getVerticesY();
		float[] z = data.getVerticesZ();
		int count = data.getVerticesCount();
		spread(x, count, -HALF_TILE, HALF_TILE);
		spread(y, count, -8, 0);
		spread(z, count, -HALF_TILE, HALF_TILE);
		return data;
	}

	/** Stretches values to fill a range. */
	static void spread(float[] values, int count, float from, float to)
	{
		float min = Float.MAX_VALUE;
		float max = -Float.MAX_VALUE;
		for (int v = 0; v < count; v++)
		{
			min = Math.min(min, values[v]);
			max = Math.max(max, values[v]);
		}
		float span = Math.max(1, max - min);
		for (int v = 0; v < count; v++)
		{
			values[v] = from + (values[v] - min) * (to - from) / span;
		}
	}

	private void removeWalkwayStandIns()
	{
		remove(walkwayStandIns);
		walkwayStandIns.clear();
	}

	public void shutDown()
	{
		refresh(Collections.emptySet(), false);
		removeAll();
		pieces.clear();
		carried.clear();
		meshes = Collections.emptyMap();
	}

	/** The repainted model for a stand-in's carrier, or null for anything else. */
	public Model substitute(Model vanilla)
	{
		return vanilla == null || active.isEmpty() ? null : carried.get(vanilla);
	}

	/**
	 * Whether a stand-in being drawn sits where the renderer is hiding scenery this frame. Anything
	 * that is not a wall stand-in is left to the client.
	 */
	public boolean isHidden(Scene scene, GameObject gameObject, Model model, RetroDrawCallbacks.SceneLevels levels)
	{
		return model != null && !active.isEmpty() && carried.containsKey(model)
			&& RetroScenerySwapper.isHiddenAt(scene, gameObject, levels);
	}

	/** Whether the renderer draws floors from the scene's own paint. 117 HD lays materials of its own. */
	static boolean paintsFloors(DrawCallbacks callbacks)
	{
		// The renderer itself, under this plugin's decorator and any partner's stacked on it
		DrawCallbacks host = RendererChain.base(callbacks);
		return host != null && !host.getClass().getName().startsWith("rs117.hd.");
	}

	private void scanLoadedScene()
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
		// walls out there never arrive as spawns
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
					WallObject wall = tile.getWallObject();
					if (wall != null)
					{
						onSpawned(wall);
					}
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

	private void removeAll()
	{
		for (List<RetroWallController> standIns : placed.values())
		{
			remove(standIns);
		}
		placed.clear();
	}

	private void remove(List<RetroWallController> standIns)
	{
		for (RetroWallController standIn : standIns)
		{
			client.removeRuneLiteObject(standIn);
			if (standIn.isOwnCarrier())
			{
				carried.remove(standIn.getModel());
			}
		}
	}

	/** The carrier walls of one definition share for a part. */
	private Model shared(RetroWall wall, Part part, int material, int variant)
	{
		Piece piece = piece(wall, part, material, variant);
		return piece == null ? null : piece.getCarrier();
	}

	/**
	 * A carrier of the stand-in's own for a wall that follows the ground, with the repainted model
	 * contoured to the tiles under this placement. Lit before it is contoured, as the client lights
	 * the model and then bends it.
	 */
	private Model contoured(RetroWall wall, Part part, TileObject object, int material, int variant)
	{
		Piece piece = piece(wall, part, material, variant);
		if (piece == null)
		{
			return null;
		}

		RetroMesh mesh = piece.getMesh();
		float[] y = mesh.getVerticesY().clone();
		contour(mesh.getVerticesX(), y, mesh.getVerticesZ(), mesh.getVerticesCount(), object);
		if (Arrays.equals(y, mesh.getVerticesY()))
		{
			// On flat ground the bend changes nothing, and the wall can share its piece like any other
			carried.put(piece.getCarrier(), piece.getModel());
			return piece.getCarrier();
		}
		Model carrier = carrier(wall, part);
		if (carrier == null)
		{
			return null;
		}
		RetroMesh bent = new RetroMesh(mesh.getId(), mesh.getPriority(), mesh.getVerticesX(), y, mesh.getVerticesZ(),
			mesh.getFaceIndices1(), mesh.getFaceIndices2(), mesh.getFaceIndices3(),
			mesh.getFaceColors(), mesh.getFaceRenderTypes(), mesh.getFaceTransparencies(),
			mesh.getFaceRenderPriorities(), mesh.getFaceTextures(),
			mesh.getTextureCoords(), mesh.getTexIndices1(), mesh.getTexIndices2(), mesh.getTexIndices3(),
			mesh.getVertexGroups());

		RetroModel model = new RetroModel();
		int[][] colors = piece.getColors();
		model.bind(bent, colors[0], colors[1], colors[2]);
		RetroDecals.biasByPriority(model);
		carried.put(carrier, model);
		return carrier;
	}

	/** Lifts each vertex by how far the ground under it sits above the ground under the wall. */
	private void contour(float[] x, float[] y, float[] z, int count, TileObject object)
	{
		WorldView worldView = object.getWorldView();
		if (worldView == null)
		{
			return;
		}
		int plane = object.getPlane();
		int base = object.getZ();
		for (int v = 0; v < count; v++)
		{
			LocalPoint point = new LocalPoint(object.getX() + Math.round(x[v]), object.getY() + Math.round(z[v]), worldView);
			// Past the scene's edge the height reads as zero, which would drop the vertex to the floor
			if (point.getSceneX() < 0 || point.getSceneY() < 0
				|| point.getSceneX() >= worldView.getSizeX() || point.getSceneY() >= worldView.getSizeY())
			{
				continue;
			}
			y[v] += Perspective.getTileHeight(client, point, plane) - base;
		}
	}

	private Piece piece(RetroWall wall, Part part, int material, int variant)
	{
		// A model id fits 18 bits, a texture id 6, an object id 18
		long key = (long) variant << 50 | (long) wall.objectId << 32 | (long) material << 26 | (long) part.getModel() << 8
			| part.getType() << 3 | part.getQuarterTurns() << 1 | (part.isMirrored() ? 1 : 0);
		Piece piece = pieces.get(key);
		if (piece != null)
		{
			return piece;
		}

		// The wall as repainted where the bundle has no window or 2005 model for it
		boolean retro = false;
		RetroMesh mesh = null;
		if (activeWindows && wall.hasAlternate(part.getModel()))
		{
			mesh = variantOf(wall.windowKey(part.getModel()), variant);
			retro = mesh != null && wall.retroFor(part.getModel()) != -1;
		}
		if (mesh == null)
		{
			mesh = variantOf(wall.meshKey(part.getModel()), variant);
		}
		Model carrier = mesh == null ? null : carrier(wall, part);
		if (carrier == null)
		{
			return null;
		}

		RetroMesh placedMesh = place(mesh, wall, part.getQuarterTurns(), part.isMirrored() ^ wall.mirrored);
		if (wall.getFamily() == RetroWall.Family.VARROCK_ROOF)
		{
			placedMesh = retextured(placedMesh, RetroWall.SHINGLE_TEXTURE, material);
		}
		// A 2005 model is lit as 2005 lit it, with nothing on top of the base
		int[][] colors = retro ? light(placedMesh, 0, 0) : light(placedMesh, wall.ambient, wall.drawnContrast);
		RetroModel model = new RetroModel();
		model.bind(placedMesh, colors[0], colors[1], colors[2]);
		RetroDecals.biasByPriority(model);

		piece = new Piece(carrier, model, placedMesh, colors);
		pieces.put(key, piece);
		if (!wall.contoured)
		{
			carried.put(carrier, model);
		}
		return piece;
	}

	/** A variant of a mesh, or the mesh itself where the bundle has none. */
	private RetroMesh variantOf(int key, int variant)
	{
		RetroMesh mesh = variant == 0 ? null : meshes.get(key + variant * RetroWall.VARIANT_KEY_STEP);
		return mesh != null ? mesh : meshes.get(key);
	}

	/**
	 * The live model a stand-in carries, built the way the client builds the wall it replaces, so
	 * the client culls the stand-in by the same bounds. Lit afresh, so the instance is this one
	 * part's alone.
	 */
	private Model carrier(RetroWall wall, Part part)
	{
		ModelData data = client.loadModelData(part.getModel());
		if (data == null)
		{
			return null;
		}

		ModelData copy = data.cloneVertices();
		if (part.isMirrored() ^ wall.mirrored)
		{
			float[] z = copy.getVerticesZ();
			for (int v = 0; v < copy.getVerticesCount(); v++)
			{
				z[v] = -z[v];
			}
		}
		ObjectPlacement.turn(copy.getVerticesX(), copy.getVerticesZ(), copy.getVerticesCount(), part.getQuarterTurns());
		if (wall.scaleX != UNSCALED || wall.scaleY != UNSCALED || wall.scaleZ != UNSCALED)
		{
			copy.scale(wall.scaleX, wall.scaleY, wall.scaleZ);
		}
		if (wall.offsetX != 0 || wall.offsetY != 0 || wall.offsetZ != 0)
		{
			copy.translate(wall.offsetX, wall.offsetY, wall.offsetZ);
		}
		return copy.light();
	}

	/**
	 * A repainted mesh placed as the client places a wall model: mirrored, turned by quarter turns,
	 * recoloured, scaled and offset, in that order. Shares everything it does not change.
	 */
	static RetroMesh place(RetroMesh mesh, RetroWall wall, int quarterTurns, boolean mirrored)
	{
		int count = mesh.getVerticesCount();
		float[] x = Arrays.copyOf(mesh.getVerticesX(), count);
		float[] y = Arrays.copyOf(mesh.getVerticesY(), count);
		float[] z = Arrays.copyOf(mesh.getVerticesZ(), count);
		int[] faces1 = mesh.getFaceIndices1();
		int[] faces3 = mesh.getFaceIndices3();

		if (mirrored)
		{
			for (int v = 0; v < count; v++)
			{
				z[v] = -z[v];
			}
			// Mirroring turns every face inside out; swapping two corners turns it back
			faces1 = mesh.getFaceIndices3();
			faces3 = mesh.getFaceIndices1();
		}

		ObjectPlacement.turn(x, z, count, quarterTurns);

		for (int v = 0; v < count; v++)
		{
			x[v] = (int) x[v] * wall.scaleX / UNSCALED + wall.offsetX;
			y[v] = (int) y[v] * wall.scaleY / UNSCALED + wall.offsetY;
			z[v] = (int) z[v] * wall.scaleZ / UNSCALED + wall.offsetZ;
		}

		RetroMesh placed = new RetroMesh(mesh.getId(), mesh.getPriority(), x, y, z,
			faces1, mesh.getFaceIndices2(), faces3,
			mesh.getFaceColors(), mesh.getFaceRenderTypes(), mesh.getFaceTransparencies(),
			mesh.getFaceRenderPriorities(), mesh.getFaceTextures(),
			mesh.getTextureCoords(), mesh.getTexIndices1(), mesh.getTexIndices2(), mesh.getTexIndices3(),
			mesh.getVertexGroups());
		return RetroScenerySwapper.recolor(placed, wall.recolorFind, wall.recolorReplace);
	}

	/** A mesh with one texture swapped for another. Shares everything else. */
	static RetroMesh retextured(RetroMesh mesh, int from, int to)
	{
		short[] textures = mesh.getFaceTextures();
		if (textures == null)
		{
			return mesh;
		}
		textures = textures.clone();
		for (int f = 0; f < textures.length; f++)
		{
			if (textures[f] == from)
			{
				textures[f] = (short) to;
			}
		}
		return new RetroMesh(mesh.getId(), mesh.getPriority(), mesh.getVerticesX(), mesh.getVerticesY(), mesh.getVerticesZ(),
			mesh.getFaceIndices1(), mesh.getFaceIndices2(), mesh.getFaceIndices3(),
			mesh.getFaceColors(), mesh.getFaceRenderTypes(), mesh.getFaceTransparencies(),
			mesh.getFaceRenderPriorities(), textures,
			mesh.getTextureCoords(), mesh.getTexIndices1(), mesh.getTexIndices2(), mesh.getTexIndices3(),
			mesh.getVertexGroups());
	}

	/**
	 * Lit as the live definition lights the wall, not with 2005's base: the shape and the plaster
	 * kept on it are live, and so are the walls beside it that have no stone to repaint.
	 */
	private static int[][] light(RetroMesh mesh, int ambient, int contrast)
	{
		int faceCount = mesh.getFaceCount();
		int[] colors1 = new int[faceCount];
		int[] colors2 = new int[faceCount];
		int[] colors3 = new int[faceCount];
		RetroLighter.light(
			mesh.getVerticesCount(), mesh.getVerticesX(), mesh.getVerticesY(), mesh.getVerticesZ(),
			faceCount, mesh.getFaceIndices1(), mesh.getFaceIndices2(), mesh.getFaceIndices3(),
			mesh.getFaceColors(), mesh.getFaceRenderTypes(), mesh.getFaceTextures(),
			ModelData.DEFAULT_AMBIENT + ambient, ModelData.DEFAULT_CONTRAST + contrast,
			ModelData.DEFAULT_X, ModelData.DEFAULT_Y, ModelData.DEFAULT_Z,
			colors1, colors2, colors3);
		return new int[][]{colors1, colors2, colors3};
	}

	private Set<Integer> zonesOfPlaced()
	{
		Set<Integer> zones = new HashSet<>();
		for (TileObject object : placed.keySet())
		{
			zones.addAll(zonesOf(object));
		}
		return zones;
	}

	private static Set<Integer> zonesOf(TileObject object)
	{
		if (object instanceof GameObject)
		{
			GameObject gameObject = (GameObject) object;
			Point min = gameObject.getSceneMinLocation();
			Point max = gameObject.getSceneMaxLocation();
			return RetroScenerySwapper.zones(min.getX(), min.getY(), max.getX(), max.getY());
		}
		LocalPoint location = object.getLocalLocation();
		return RetroScenerySwapper.zones(location.getSceneX(), location.getSceneY(),
			location.getSceneX(), location.getSceneY());
	}

	/**
	 * Has the renderer rebuild the zones holding the walls switched, so the live geometry it already
	 * uploaded is dropped or put back. Only the top-level scene: the walls are part of no boat.
	 */
	private boolean invalidate(Set<Integer> zones)
	{
		DrawCallbacks drawCallbacks = client.getDrawCallbacks();
		WorldView worldView = client.getTopLevelWorldView();
		Scene scene = worldView == null ? null : worldView.getScene();
		if (drawCallbacks == null || scene == null || client.getGameState() != GameState.LOGGED_IN)
		{
			return false;
		}
		for (int zone : zones)
		{
			drawCallbacks.invalidateZone(scene, zone >>> 16, zone & 0xFFFF);
		}
		return true;
	}
}
