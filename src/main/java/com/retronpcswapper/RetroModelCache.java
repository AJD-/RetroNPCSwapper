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

import com.retronpcswapper.chathead.RetroHead;
import com.retronpcswapper.inject.RetroAssetBundle;
import com.retronpcswapper.inject.RetroBlend;
import com.retronpcswapper.inject.RetroClip;
import com.retronpcswapper.inject.RetroDecals;
import com.retronpcswapper.inject.RetroFrameTiming;
import com.retronpcswapper.inject.RetroLighter;
import com.retronpcswapper.inject.RetroMesh;
import com.retronpcswapper.inject.RetroMeshMerger;
import com.retronpcswapper.inject.RetroModel;
import com.retronpcswapper.inject.RetroRig;
import com.retronpcswapper.inject.RetroSkinner;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Animation;
import net.runelite.api.Client;
import net.runelite.api.Model;
import net.runelite.api.ModelData;
import net.runelite.api.NPC;

/**
 * Holds the retro replacement geometry, built once per NPC id and reused every frame.
 * <p>
 * The draw callback runs per entity per frame, so it must do a map lookup and nothing else.
 * Everything expensive - decoding model data, merging and lighting - happens here, driven from
 * NPC spawn and transform events rather than from the render path.
 */
@Singleton
@Slf4j
public class RetroModelCache
{
	@Inject
	private Client client;

	@Inject
	private RetroAnimationSmoothing smoothing;

	/** Per-NPC frame clocks for smoothing, keyed by instance: same-id NPCs sit on different frames. */
	private final Map<NPC, NpcClocks> clocks = new IdentityHashMap<>();

	/** Unposed, lit retro models keyed by NPC id. */
	private final Map<Integer, Model> baseModels = new HashMap<>();

	/** Animations keyed by sequence id - loadAnimation per NPC per frame would be wasteful. */
	private final Map<Integer, Animation> animations = new HashMap<>();

	/** NPC ids whose retro models could not be built, so spawns stop retrying them. */
	private final Set<Integer> unbuildable = new HashSet<>();

	/** NPC id and animation pairs already reported by {@link #reportAction}, so each is said once. */
	private final Set<Long> reportedActions = new HashSet<>();

	/**
	 * Scratch geometry this plugin owns, used when the injection pipeline is on. One instance,
	 * reused every frame and every NPC, because it is consumed before anything else can run - the
	 * same contract {@link #pose(NPC)} already documents for the client's own shared model.
	 */
	private final RetroModel injected = new RetroModel();

	/**
	 * Whether to build and draw NPCs from the bundle rather than from the live cache.
	 * <p>
	 * Load-bearing rather than diagnostic. {@link #ensureBuilt} consults this before taking the
	 * injected path at all, so the categories with no usable asset left at their live model ids -
	 * see {@link RetroNpcMapping#requiresInjectedGeometry} - do not render with it off.
	 * That is what the user-facing "Use Converted 2005 Assets" toggle drives.
	 * <p>
	 * It also routes cache-backed geometry through {@link RetroModel} on the way to the
	 * renderer, which is a faithful copy and so a no-op on screen. That half started as the
	 * diagnostic that separated "can the renderer accept geometry we own" from "is our geometry
	 * correct"; it is kept because the copy is what proves the first of those still holds.
	 */
	private boolean useInjectionPipeline;

	private GoblinEra goblinEra = GoblinEra.RETRO_2005;

	private FrostDragonLook frostDragonLook = FrostDragonLook.VARIANT_1;

	/**
	 * Whether chickens are enlarged to match modern OSRS model/hitbox. Off draws them at the size
	 * their 2005 definitions asked for - see {@link RetroNpcMapping#at2005Size}.
	 */
	private boolean increaseChickenSize = true;

	/** One-shot guard for the lighting comparison; it only needs to run over one mesh. */
	private boolean lightingVerified;

	/** Injected geometry, rigs and clips. Empty until the bundle finishes loading, or if there is none. */
	private RetroAssetBundle bundle = RetroAssetBundle.empty();

	/** The bundle mesh id backing each substituted NPC id, when one exists. */
	private final Map<Integer, Integer> meshIds = new HashMap<>();

	/** Fully prepared injected geometry per NPC id, for NPCs the live cache can no longer supply. */
	private final Map<Integer, InjectedModel> injectedModels = new HashMap<>();

	/** Built 2005 chatheads per NPC id. */
	private final Map<Integer, RetroHead> heads = new HashMap<>();

	/** NPC ids whose chathead could not be built from the bundle, so dialogue stops retrying them. */
	private final Set<Integer> headless = new HashSet<>();

	private final RetroSkinner skinner = new RetroSkinner();

	/** Scratch blend for the injected path, reused per draw. */
	private final RetroBlend blend = new RetroBlend();

	/** Scratch pose buffers for the skinner comparison, grown to whatever mesh needs them. */
	private float[] skinnedX = new float[0];
	private float[] skinnedY = new float[0];
	private float[] skinnedZ = new float[0];

	/** One-shot guard for the skinner comparison. */
	private boolean skinningVerified;

	/**
	 * NPC ids currently eligible for substitution. The eligibility decision itself stays in the
	 * plugin, which weighs mappings, config toggles and safety settings; this is only the memo of
	 * it, so the render path is a lookup and nothing more.
	 */
	private final Set<Integer> substituted = new HashSet<>();

	/**
	 * Marks an NPC id as being substituted, so {@link #pose(NPC)} will supply geometry for it.
	 */
	public void setSubstituted(int npcId)
	{
		substituted.add(npcId);
	}

	public void clearSubstituted(int npcId)
	{
		substituted.remove(npcId);
	}

	public boolean isSubstituted(int npcId)
	{
		return substituted.contains(npcId);
	}

	/**
	 * Whether this NPC id is drawn from the bundle, and the bundle has a clip for this animation on
	 * the rig its stance uses. A clip keyed there for some other NPC is on another rig, and is not
	 * one this NPC can play.
	 */
	public boolean injectsClip(int npcId, int animation, int stanceAnimation)
	{
		InjectedModel injectedModel = injectedModels.get(npcId);
		if (injectedModel == null)
		{
			return false;
		}

		RetroClip clip = bundle.getClip(injectedModel.keyBase + animation);
		RetroClip stance = bundle.getClip(injectedModel.keyBase + stanceAnimation);
		return clip != null && stance != null && clip.getRigId() == stance.getRigId();
	}

	/**
	 * Returns the cached retro model for an NPC id, or null if none has been built.
	 * Safe to call from the render path.
	 */
	public Model get(int npcId)
	{
		return baseModels.get(npcId);
	}

	/**
	 * Builds and caches the retro model for an NPC id if it is not already present.
	 * Must be called on the client thread.
	 *
	 * @return whether geometry is available for this id, either just built or already cached.
	 *     A false is the caller's signal to leave the NPC alone entirely: the retro animation
	 *     overrides are only safe on top of a retro model, so an NPC with no geometry must not be
	 *     marked substituted either.
	 */
	public boolean ensureBuilt(int npcId, RetroNpcData data)
	{
		if (data == null || unbuildable.contains(npcId))
		{
			return false;
		}

		if (baseModels.containsKey(npcId) || injectedModels.containsKey(npcId))
		{
			return true;
		}

		// Ahead of both paths, since each reads the resize from the data it is handed
		if (!increaseChickenSize)
		{
			data = RetroNpcMapping.at2005Size(data);
		}

		// Injected geometry first, when the pipeline is on: for the categories this exists for, the
		// live cache no longer holds the mesh at all, so the cache-backed path has nothing to load.
		// Which categories those are is asked of the mapping rather than of the bundle, because the
		// bundle also carries meshes it ships to be measured against - route the skeleton through
		// here on the strength of mesh 2944 being present and it loses every clip the bundle does
		// not carry for it, which is all of them but idle and walk.
		// A live-geometry NPC skips the bundle even when the pipeline is on: its parts are live
		// meshes on the live rig, and the bundle's clips would drive them off the wrong joints
		boolean liveGeometry = RetroNpcMapping.usesLiveGeometry(npcId);
		boolean injectable = RetroNpcMapping.usesInjectedGeometry(data.getCategory());
		InjectedModel injectedModel =
			useInjectionPipeline && injectable && !liveGeometry ? buildInjected(data) : null;
		if (injectedModel != null)
		{
			injectedModels.put(npcId, injectedModel);
			log.debug("Built injected model for NPC id {} from mesh {} ({} verts, {} faces)",
				npcId, injectedModel.mesh.getId(),
				injectedModel.mesh.getVerticesCount(), injectedModel.mesh.getFaceCount());
			return true;
		}

		if (!liveGeometry && RetroNpcMapping.requiresInjectedGeometry(data.getCategory()))
		{
			// The bundle is the only source for these, so there is no cache-backed fallback to try:
			// their model ids resolve in the live cache, but to unrelated geometry. Reaching here
			// means the bundle is absent or incomplete, and drawing nothing is the correct outcome.
			unbuildable.add(npcId);
			log.debug("No injected geometry for NPC id {} ({}), and it has no cache-backed fallback",
				npcId, data.getCategory());
			return false;
		}

		Model model = build(data);
		if (model == null)
		{
			// Remember the failure so every subsequent spawn does not repeat the work
			unbuildable.add(npcId);
			log.debug("Could not build retro model for NPC id {}", npcId);
			return false;
		}

		baseModels.put(npcId, model);

		// Remember which bundle mesh backs this NPC, so the skinning check can reach it with a lookup.
		// Only a single-part NPC qualifies: the memo holds one mesh, so for a multi-part NPC it would
		// be the body alone against the client's fully merged model, and the comparison could never
		// do anything but skip - once a frame, forever, now that giants share a bundled body.
		int[] modelIds = data.getRetroModelIds();
		RetroMesh bundleMesh = modelIds.length > 0 ? bundle.getMesh(modelIds[0]) : null;
		if (bundleMesh != null && bundleMesh.getVerticesCount() == model.getVerticesCount())
		{
			meshIds.put(npcId, modelIds[0]);
		}

		log.debug("Built retro model for NPC id {} from {} model ids", npcId, modelIds.length);
		return true;
	}

	/**
	 * Publishes the injected asset bundle. Client thread only; the load itself happens off it.
	 */
	public void setBundle(RetroAssetBundle bundle)
	{
		this.bundle = bundle == null ? RetroAssetBundle.empty() : bundle;

		// The bundle arrives off-thread and can land after NPCs have already been built, whose
		// mesh lookups would then have been recorded against an empty bundle. Dropping the built
		// models makes them pick it up on the next spawn check; it costs one rebuild, once.
		flushBuilt();

		log.debug("Retro asset bundle loaded: {}", this.bundle);
	}

	/**
	 * Resolves an animation id, caching the result. Returns null for -1 or an unknown id.
	 */
	public Animation animation(int animationId)
	{
		if (animationId == -1)
		{
			return null;
		}

		// computeIfAbsent is avoided so a null from loadAnimation is not retried every frame
		if (animations.containsKey(animationId))
		{
			return animations.get(animationId);
		}

		Animation animation = client.loadAnimation(animationId);
		animations.put(animationId, animation);
		return animation;
	}

	/**
	 * Poses the cached retro model for an NPC, or null when nothing has been built for its id.
	 *
	 * <p>The returned model is shared and is invalidated by the next applyTransformations call,
	 * including the client's own, so it has to be consumed before anything else runs. Both callers
	 * do: the draw callback hands it straight to the renderer, and the outline renderer projects
	 * and rasterizes it before returning. Must be called on the client thread.
	 */
	public Model pose(NPC npc)
	{
		int npcId = npc.getId();
		if (!substituted.contains(npcId))
		{
			return null;
		}

		InjectedModel injectedModel = injectedModels.get(npcId);
		if (injectedModel != null)
		{
			return poseInjected(npc, injectedModel);
		}

		Model base = baseModels.get(npcId);
		if (base == null)
		{
			return null;
		}

		Animation action = animation(npc.getAnimation());
		Animation pose = animation(npc.getPoseAnimation());
		int actionFrame = npc.getAnimationFrame();
		int poseFrame = npc.getPoseAnimationFrame();
		if (actionStartHidden(npc, npc.getAnimation(), actionFrame, action == null ? 0 : action.getNumFrames()))
		{
			action = null;
		}
		boolean acting = acting(action, actionFrame);
		Animation single = acting ? action : pose;
		int frame = acting ? actionFrame : poseFrame;
		// The client keeps a non-idle pose under an action, interleaved and never blended
		boolean layered = acting && npc.getPoseAnimation() != npc.getIdlePoseAnimation();

		Model posed;
		if (!layered && smoothing.blends(single) && frame >= 0 && frame < single.getFrameLengths().length)
		{
			if (skinningCheckWanted(npc))
			{
				// The one-shot comparison needs the client's plain frame, which the blend never shows
				verifySkinning(npc, client.applyTransformations(base, single, frame, null, 0));
			}
			// One animation only: the client does not blend when handed two
			FrameClock clock = acting ? clocks(npc).action : clocks(npc).pose;
			int elapsed = clock.elapsed(single.getId(), frame, client.getGameCycle(), single.getFrameLengths()[frame]);
			posed = client.applyTransformations(base, single, RetroFrameTiming.pack(frame, elapsed, !acting), null, 0);
		}
		else
		{
			posed = client.applyTransformations(base, action, actionFrame, pose, poseFrame);
			verifySkinning(npc, posed);
		}

		if (posed == null || !useInjectionPipeline)
		{
			return posed;
		}

		// Copy into geometry we own. applyTransformations is the last point this is allowed - the
		// returned model is only valid until the next call, so the copy has to happen here rather
		// than at the consumer.
		injected.copyFrom(posed);
		return injected;
	}

	/** True while a multi-frame action sits on frame 0; the client may be holding it back on a delay. */
	private boolean actionStartHidden(NPC npc, int animation, int frame, int frameCount)
	{
		ActionStart start = clocks(npc).start;
		if (animation == -1 || frame < 0 || frame >= frameCount)
		{
			start.reset();
			return false;
		}
		return start.hidden(animation, frame, frameCount);
	}

	private NpcClocks clocks(NPC npc)
	{
		return clocks.computeIfAbsent(npc, k -> new NpcClocks());
	}

	/** Drops a despawned NPC's frame clocks. */
	public void forget(NPC npc)
	{
		clocks.remove(npc);
	}

	public void clearClocks()
	{
		clocks.clear();
	}

	/** Whether the action channel is showing, as the client decides it. */
	static boolean acting(Animation action, int frame)
	{
		return action != null && frame >= 0 && frame < action.getNumFrames();
	}

	/**
	 * Prepares injected geometry for an NPC, or null when the bundle has nothing for it.
	 * <p>
	 * This is the path for meshes the live cache no longer holds. Everything the cache-backed
	 * build gets from the client - merging, recoloring, scaling, lighting - happens here instead,
	 * once, at spawn.
	 */
	private InjectedModel buildInjected(RetroNpcData data)
	{
		int[] modelIds = data.getInjectedModelIds();
		if (modelIds == null || modelIds.length == 0)
		{
			return null;
		}

		// Zero for everything but Nov-2005 kit, whose meshes sit in their own key range - see
		// RetroAssetBundle.NOV_HUMAN_KEY_BASE
		int keyBase = data.getAssetKeyBase();

		List<RetroMesh> parts = new ArrayList<>(modelIds.length);
		for (int modelId : modelIds)
		{
			RetroMesh part = bundle.getMesh(keyBase + modelId);
			if (part != null)
			{
				parts.add(part);
			}
		}

		if (parts.isEmpty())
		{
			// Not a bundled category at all - the cache-backed path owns this one
			return null;
		}

		if (parts.size() < modelIds.length)
		{
			// Unlike the cache path, which draws whatever parts it managed to load, a partial set is
			// never drawn here: the bundle is generated from a fixed spec list, so a missing part is
			// a generator bug rather than a degraded asset, and a headless giant is worse than
			// falling back to the cache path. This is also what keeps armed skeletons whole - mesh
			// 2944 is bundled as the skinner test subject but 2946, its weapon, is not.
			log.debug("Bundle has {} of {} parts for model ids {}; refusing a partial merge",
				parts.size(), modelIds.length, Arrays.toString(modelIds));
			return null;
		}

		RetroMesh mesh = RetroMeshMerger.merge(keyBase + modelIds[0], parts);

		// Recolor before lighting, not after: lit colors are baked once and never recomputed, so
		// a recolor applied afterward would have nothing left to bite on. Retro dragon meshes are
		// greyscale ramps, so this is what separates a red dragon from a black one.
		short[] baseColors = mesh.getFaceColors();
		short[] colors = recolored(baseColors, data);

		mesh = scaled(mesh, colors, data.getScaleXZ(), data.getScaleY(), data.getOffsetZ());

		// Before lighting, which reads the moved vertices
		int[] paintedOver = data.getPaintedOver();
		int[] faceStarts = faceStarts(parts);
		if (paintedOver.length > 0)
		{
			mesh = paintedOver(mesh, modelIds, faceStarts, paintedOver);
		}

		// Before lighting, which shades a textured face from grey rather than its colour
		mesh = withMaterials(mesh, baseColors, modelIds, faceStarts, data.getFaceMaterials());

		int faceCount = mesh.getFaceCount();
		int[] colors1 = new int[faceCount];
		int[] colors2 = new int[faceCount];
		int[] colors3 = new int[faceCount];

		RetroLighter.light(
			mesh.getVerticesCount(), mesh.getVerticesX(), mesh.getVerticesY(), mesh.getVerticesZ(),
			faceCount, mesh.getFaceIndices1(), mesh.getFaceIndices2(), mesh.getFaceIndices3(),
			mesh.getFaceColors(), mesh.getFaceRenderTypes(), mesh.getFaceTextures(),
			ModelData.DEFAULT_AMBIENT, ModelData.DEFAULT_CONTRAST,
			ModelData.DEFAULT_X, ModelData.DEFAULT_Y, ModelData.DEFAULT_Z,
			colors1, colors2, colors3);
		hideColors(baseColors, data.getHiddenColors(), colors3);

		InjectedModel injectedModel = new InjectedModel(mesh, keyBase);
		injectedModel.model.bind(mesh, colors1, colors2, colors3);
		for (int pair = 0; pair < paintedOver.length; pair += 2)
		{
			int upper = indexOf(modelIds, paintedOver[pair + 1]);
			if (upper != -1)
			{
				RetroDecals.biasOver(injectedModel.model, faceStarts[upper], faceStarts[upper + 1]);
			}
		}
		return injectedModel;
	}

	/** Hides each face whose unrecolored colour is one of {@code hidden}. */
	static void hideColors(short[] baseColors, short[] hidden, int[] colors3)
	{
		for (int face = 0; face < colors3.length; face++)
		{
			for (short color : hidden)
			{
				if (baseColors[face] == color)
				{
					colors3[face] = RetroLighter.HIDDEN;
					break;
				}
			}
		}
	}

	private static final short TEXTURED_FACE_COLOR = 127;

	/** A copy with each material's texture and transparency on the faces it selects. */
	static RetroMesh withMaterials(RetroMesh mesh, short[] baseColors, int[] modelIds, int[] faceStarts,
		RetroFaceMaterial[] materials)
	{
		if (materials.length == 0)
		{
			return mesh;
		}

		// Null columns stay null unless a material fills them: null is the opaque, untextured path
		byte[] transparencies = mesh.getFaceTransparencies();
		short[] textures = mesh.getFaceTextures();
		byte[] textureCoords = mesh.getTextureCoords();
		short[] colors = mesh.getFaceColors();
		boolean ownTransparencies = false;
		boolean ownTextures = false;

		int[] i1 = mesh.getFaceIndices1();
		int[] i2 = mesh.getFaceIndices2();
		int[] i3 = mesh.getFaceIndices3();

		for (RetroFaceMaterial material : materials)
		{
			int part = indexOf(modelIds, material.getPartId());
			if (part == -1)
			{
				log.debug("Face material part {} is not among parts {}", material.getPartId(),
					Arrays.toString(modelIds));
				continue;
			}

			boolean[] inGroups = null;
			if (material.getGroups().length > 0)
			{
				inGroups = new boolean[mesh.getVerticesCount()];
				for (int group : material.getGroups())
				{
					for (int vertex : mesh.getVertexGroup(group))
					{
						inGroups[vertex] = true;
					}
				}
			}

			for (int face = faceStarts[part]; face < faceStarts[part + 1]; face++)
			{
				if (!matches(material.getColors(), baseColors[face]))
				{
					continue;
				}
				if (inGroups != null && !(inGroups[i1[face]] && inGroups[i2[face]] && inGroups[i3[face]]))
				{
					continue;
				}

				if (material.getTexture() != RetroFaceMaterial.UNSET)
				{
					if (!ownTextures)
					{
						if (textures == null)
						{
							textures = new short[mesh.getFaceCount()];
							Arrays.fill(textures, (short) -1);
							if (textureCoords == null)
							{
								// No texture triangle: the renderer maps the image to the face itself
								textureCoords = new byte[mesh.getFaceCount()];
								Arrays.fill(textureCoords, (byte) -1);
							}
						}
						else
						{
							textures = textures.clone();
						}
						colors = colors.clone();
						ownTextures = true;
					}
					textures[face] = (short) material.getTexture();
					// What the cache's own textured faces carry
					colors[face] = TEXTURED_FACE_COLOR;
				}
				if (material.getTransparency() != RetroFaceMaterial.UNSET)
				{
					if (!ownTransparencies)
					{
						transparencies = transparencies == null
							? new byte[mesh.getFaceCount()] : transparencies.clone();
						ownTransparencies = true;
					}
					transparencies[face] = (byte) material.getTransparency();
				}
			}
		}

		if (!ownTextures && !ownTransparencies)
		{
			return mesh;
		}

		return new RetroMesh(mesh.getId(), mesh.getPriority(),
			mesh.getVerticesX(), mesh.getVerticesY(), mesh.getVerticesZ(),
			i1, i2, i3,
			colors, mesh.getFaceRenderTypes(), transparencies,
			mesh.getFaceRenderPriorities(), textures,
			textureCoords, mesh.getTexIndices1(), mesh.getTexIndices2(),
			mesh.getTexIndices3(), mesh.getVertexGroups());
	}

	private static boolean matches(short[] colors, short color)
	{
		if (colors.length == 0)
		{
			return true;
		}
		for (short candidate : colors)
		{
			if (candidate == color)
			{
				return true;
			}
		}
		return false;
	}

	/** Where each part's faces begin in the merged mesh, which keeps them in part order. */
	static int[] faceStarts(List<RetroMesh> parts)
	{
		int[] starts = new int[parts.size() + 1];
		for (int i = 0; i < parts.size(); i++)
		{
			starts[i + 1] = starts[i] + parts.get(i).getFaceCount();
		}
		return starts;
	}

	/** A copy with each painted-over pair settled, see {@link RetroDecals#paintOver}. */
	static RetroMesh paintedOver(RetroMesh mesh, int[] modelIds, int[] faceStarts, int[] pairs)
	{
		// Copied: scaled() hands back the bundle's own arrays when it did not resize
		float[] vx = mesh.getVerticesX().clone();
		float[] vy = mesh.getVerticesY().clone();
		float[] vz = mesh.getVerticesZ().clone();
		for (int pair = 0; pair < pairs.length; pair += 2)
		{
			int lower = indexOf(modelIds, pairs[pair]);
			int upper = indexOf(modelIds, pairs[pair + 1]);
			if (lower == -1 || upper == -1)
			{
				log.debug("Painted-over pair {}/{} is not among parts {}", pairs[pair], pairs[pair + 1],
					Arrays.toString(modelIds));
				continue;
			}
			RetroDecals.paintOver(vx, vy, vz,
				mesh.getFaceIndices1(), mesh.getFaceIndices2(), mesh.getFaceIndices3(),
				faceStarts[lower], faceStarts[lower + 1], faceStarts[upper], faceStarts[upper + 1]);
		}
		return new RetroMesh(mesh.getId(), mesh.getPriority(), vx, vy, vz,
			mesh.getFaceIndices1(), mesh.getFaceIndices2(), mesh.getFaceIndices3(),
			mesh.getFaceColors(), mesh.getFaceRenderTypes(), mesh.getFaceTransparencies(),
			mesh.getFaceRenderPriorities(), mesh.getFaceTextures(),
			mesh.getTextureCoords(), mesh.getTexIndices1(), mesh.getTexIndices2(),
			mesh.getTexIndices3(), mesh.getVertexGroups());
	}

	private static int indexOf(int[] ids, int id)
	{
		for (int i = 0; i < ids.length; i++)
		{
			if (ids[i] == id)
			{
				return i;
			}
		}
		return -1;
	}

	/** A copy of the face colors with the NPC's recolor pairs applied, first match winning. */
	private static short[] recolored(short[] faceColors, RetroNpcData data)
	{
		short[] colors = faceColors.clone();
		if (data.hasRecolors())
		{
			short[] find = data.getOriginalColors();
			short[] replace = data.getReplacementColors();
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
		}
		return colors;
	}

	/**
	 * The 2005 chathead for an NPC id, built from the bundle on first use, or null when its mapping
	 * names none or the bundle cannot supply it. Client thread only.
	 */
	public RetroHead headFor(int npcId, RetroNpcData data)
	{
		RetroHead head = heads.get(npcId);
		if (head != null || headless.contains(npcId))
		{
			return head;
		}

		head = buildHead(data);
		if (head == null)
		{
			headless.add(npcId);
		}
		else
		{
			heads.put(npcId, head);
		}
		return head;
	}

	/**
	 * Merges, recolors and lights a chathead the way the 2005 client built one: the definition's own
	 * recolor pairs, as for the body, but no resize, since that client never resized a head. Lit
	 * with the interface model lighting, which is {@link ModelData}'s defaults rather than an NPC's.
	 * A partial set of parts is refused, as {@link #buildInjected} refuses one.
	 */
	private RetroHead buildHead(RetroNpcData data)
	{
		int[] modelIds = data.getChatheadModelIds();
		if (modelIds == null)
		{
			return null;
		}

		int keyBase = data.getChatheadKeyBase();
		List<RetroMesh> parts = new ArrayList<>(modelIds.length);
		for (int modelId : modelIds)
		{
			RetroMesh part = bundle.getMesh(keyBase + modelId);
			if (part == null)
			{
				log.debug("Bundle has no chathead part {} for chathead {}; leaving the modern head",
					keyBase + modelId, Arrays.toString(modelIds));
				return null;
			}
			parts.add(part);
		}

		RetroMesh mesh = RetroMeshMerger.merge(keyBase + modelIds[0], parts);
		int faceCount = mesh.getFaceCount();
		int[] colors1 = new int[faceCount];
		int[] colors2 = new int[faceCount];
		int[] colors3 = new int[faceCount];

		RetroLighter.light(
			mesh.getVerticesCount(), mesh.getVerticesX(), mesh.getVerticesY(), mesh.getVerticesZ(),
			faceCount, mesh.getFaceIndices1(), mesh.getFaceIndices2(), mesh.getFaceIndices3(),
			recolored(mesh.getFaceColors(), data), mesh.getFaceRenderTypes(), mesh.getFaceTextures(),
			ModelData.DEFAULT_AMBIENT, ModelData.DEFAULT_CONTRAST,
			ModelData.DEFAULT_X, ModelData.DEFAULT_Y, ModelData.DEFAULT_Z,
			colors1, colors2, colors3);

		return new RetroHead(mesh, keyBase, bundle, colors1, colors2, colors3);
	}

	/**
	 * Returns the mesh with the recolored palette, resized when the retro mesh is not the size the
	 * modern NPC expects and shifted when the live model stands off its footprint's center.
	 * <p>
	 * Substituted geometry gets no resize from the client, so it has to be applied here - the
	 * same reason the cache-backed path scales its {@code ModelData}. The shift comes after the
	 * resize because it is measured in live model units, not in the retro mesh's own.
	 */
	static RetroMesh scaled(RetroMesh mesh, short[] colors, int scaleXZ, int scaleY, int offsetZ)
	{
		boolean resize = scaleXZ != 128 || scaleY != 128;
		boolean shift = offsetZ != 0;

		float[] vx = mesh.getVerticesX();
		float[] vy = mesh.getVerticesY();
		float[] vz = mesh.getVerticesZ();

		if (resize || shift)
		{
			vx = vx.clone();
			vy = vy.clone();
			vz = vz.clone();
			for (int v = 0; v < vx.length; v++)
			{
				vx[v] = vx[v] * scaleXZ / 128f;
				vy[v] = vy[v] * scaleY / 128f;
				vz[v] = vz[v] * scaleXZ / 128f + offsetZ;
			}
		}

		// Faces, texture mapping and rigging are shared with the bundle mesh - only vertices and
		// colors differ per NPC, and neither the bundle nor any other NPC sees these copies. The
		// texture triangles survive a resize untouched because they name vertices rather than
		// positions, and the scale moves every vertex alike.
		return new RetroMesh(mesh.getId(), mesh.getPriority(), vx, vy, vz,
			mesh.getFaceIndices1(), mesh.getFaceIndices2(), mesh.getFaceIndices3(),
			colors, mesh.getFaceRenderTypes(), mesh.getFaceTransparencies(),
			mesh.getFaceRenderPriorities(), mesh.getFaceTextures(),
			mesh.getTextureCoords(), mesh.getTexIndices1(), mesh.getTexIndices2(),
			mesh.getTexIndices3(), mesh.getVertexGroups());
	}

	/**
	 * Poses injected geometry for the frame the client is currently showing.
	 *
	 * <p>An action animation wins over the movement pose when the bundle carries it. The client
	 * layers the two using the sequence's interleave mask; until the skinner implements that, the
	 * action replacing the pose outright is the closer of the two approximations, because an action
	 * is what the whole body is doing.
	 */
	private Model poseInjected(NPC npc, InjectedModel injectedModel)
	{
		RetroMesh mesh = injectedModel.mesh;
		RetroModel model = injectedModel.model;

		// Both lookups stay inside the NPC's own key range. A Nov-2005 elf must never fall through to
		// the Feb clip stored under the plain id: that clip is bound to a different rig, and would
		// drive the right vertices off the wrong bones. Missing there, it drops to the rest pose.
		int keyBase = injectedModel.keyBase;

		int action = npc.getAnimation();
		RetroClip clip = action == -1 ? null : bundle.getClip(keyBase + action);
		int frame = npc.getAnimationFrame();

		if (action != -1)
		{
			reportAction(npc.getId(), action, frame, clip);
		}

		boolean acting = true;
		if (actionStartHidden(npc, action, frame, clip == null ? 0 : clip.getFrameCount()))
		{
			clip = null;
		}
		if (clip == null || !clip.hasFrame(frame))
		{
			int pose = npc.getPoseAnimation();
			clip = pose == -1 ? null : bundle.getClip(keyBase + pose);
			frame = npc.getPoseAnimationFrame();
			acting = false;
		}

		RetroRig rig = clip == null ? null : bundle.getRig(clip.getRigId());

		// Clocks follow the live animation id, not the bundle key; the id gate keeps smoothing-off free
		int liveId = acting ? action : npc.getPoseAnimation();
		Animation live = clip != null && rig != null && smoothing.blends(liveId) ? animation(liveId) : null;
		int[] lengths = live == null ? null : live.getFrameLengths();
		boolean blended = false;
		if (lengths != null && frame >= 0 && frame < lengths.length && !live.isMayaAnim())
		{
			FrameClock clock = acting ? clocks(npc).action : clocks(npc).pose;
			int elapsed = clock.elapsed(liveId, frame, client.getGameCycle(), lengths[frame]);
			blended = blend.compute(clip, frame, elapsed, lengths, live.getFrameStep(), !acting);
		}

		// A missing clip is not a failure - it leaves the mesh in its rest pose, which is far better
		// than not drawing the NPC at all
		if (blended)
		{
			skinner.pose(mesh, rig, clip, frame, blend.next, blend.t, blend.interval,
				model.getVerticesX(), model.getVerticesY(), model.getVerticesZ());
		}
		else
		{
			skinner.pose(mesh, rig, clip, frame,
				model.getVerticesX(), model.getVerticesY(), model.getVerticesZ());
		}
		model.calculateBoundsCylinder();

		return model;
	}

	/**
	 * Says once, per NPC id and animation, what the injected path did with an action animation.
	 *
	 * <p>An action that finds no clip just leaves the NPC holding its movement pose rather than
	 * breaking the model - this logs the swaps.
	 *
	 * <p>Bounded by construction: one line per id and animation, not per frame.
	 */
	private void reportAction(int npcId, int action, int frame, RetroClip clip)
	{
		if (!log.isDebugEnabled() || !reportedActions.add(((long) npcId << 32) | (action & 0xFFFFFFFFL)))
		{
			return;
		}

		if (clip == null)
		{
			log.debug("NPC {} plays animation {}, which the bundle has no clip for - it will hold "
				+ "its movement pose", npcId, action);
		}
		else if (!clip.hasFrame(frame))
		{
			log.debug("NPC {} plays animation {} at frame {}, past the {} frames of its clip",
				npcId, action, frame, clip.getFrameCount());
		}
		else
		{
			log.debug("NPC {} plays animation {}, entering its clip at frame {} of {}",
				npcId, action, frame, clip.getFrameCount());
		}
	}

	/** Injected geometry for one NPC id: the mesh it was built from, and the model handed out. */
	private static final class InjectedModel
	{
		private final RetroMesh mesh;

		/**
		 * Reused across every NPC of this id and every frame. Safe for the same reason the client's
		 * own posed model is: it is consumed by the renderer before anything else can pose again.
		 * Two dragons on different frames are posed and drawn one after the other, not at once.
		 */
		private final RetroModel model = new RetroModel();

		/** What every mesh and clip lookup for this NPC is offset by; see RetroNpcData.getAssetKeyBase. */
		private final int keyBase;

		private InjectedModel(RetroMesh mesh, int keyBase)
		{
			this.mesh = mesh;
			this.keyBase = keyBase;
		}
	}

	/** One NPC's action and pose frame clocks. */
	private static final class NpcClocks
	{
		final FrameClock action = new FrameClock();
		final FrameClock pose = new FrameClock();
		final ActionStart start = new ActionStart();
	}

	/**
	 * Checks {@link RetroSkinner} against the client's own animation for the same mesh and frame.
	 * <p>
	 * The skeleton is the only mesh that can settle this: it exists in the live cache, so the
	 * client will animate it, and it is also in the bundle, so we can animate it ourselves. Meshes
	 * that only exist in the bundle - which is the point of the exercise - have nothing to compare
	 * against by definition.
	 * <p>
	 * Only runs while no action animation is playing. The client layers a pose and an action
	 * using the sequence's interleave mask to decide which wins per transform, and the skinner does
	 * not implement that yet, so comparing mid-attack would measure the gap rather than the port.
	 */
	private void verifySkinning(NPC npc, Model posed)
	{
		// Re-asked so the plain two-animation caller needs no gate of its own
		if (posed == null || !skinningCheckWanted(npc))
		{
			return;
		}

		RetroMesh mesh = bundle.getMesh(meshIds.get(npc.getId()));
		RetroClip clip = bundle.getClip(npc.getPoseAnimation());
		RetroRig rig = bundle.getRig(clip.getRigId());
		int frame = npc.getPoseAnimationFrame();

		try
		{
			// Only spend the one shot on a comparison that actually ran. A multi-part NPC memoizes
			// its first part, so the client's merged model has more vertices than the bundle mesh
			// and the comparison bails - if that burned the flag, a hill giant walking past would
			// deny the skeleton, the one subject that can settle this, its turn.
			skinningVerified = compareSkinning(mesh, rig, clip, frame, posed);
		}
		catch (RuntimeException ex)
		{
			// A check must never be why a frame fails to draw
			skinningVerified = true;
			log.debug("Skinning comparison failed", ex);
		}
	}

	/**
	 * Whether {@link #verifySkinning} has a comparison to make for this NPC.
	 * <p>
	 * Nothing but a debug line comes of it, and it is asked per NPC per frame, so it is off unless
	 * someone is reading. Tested before the one-shot flag, so enabling debug mid-session still gets
	 * a comparison rather than finding the shot already spent.
	 */
	private boolean skinningCheckWanted(NPC npc)
	{
		if (!log.isDebugEnabled() || skinningVerified || npc.getAnimation() != -1)
		{
			return false;
		}

		Integer meshId = meshIds.get(npc.getId());
		if (meshId == null)
		{
			return false;
		}

		RetroMesh mesh = bundle.getMesh(meshId);
		RetroClip clip = bundle.getClip(npc.getPoseAnimation());
		if (mesh == null || clip == null)
		{
			return false;
		}

		return bundle.getRig(clip.getRigId()) != null && clip.hasFrame(npc.getPoseAnimationFrame());
	}

	/** Returns whether the comparison actually ran, so a skip does not consume the one shot. */
	private boolean compareSkinning(RetroMesh mesh, RetroRig rig, RetroClip clip, int frame, Model posed)
	{
		int count = mesh.getVerticesCount();
		if (posed.getVerticesCount() != count)
		{
			log.debug("Skinning comparison skipped: bundle mesh has {} vertices, the client's has {}",
				count, posed.getVerticesCount());
			return false;
		}

		if (skinnedX.length < count)
		{
			skinnedX = new float[count];
			skinnedY = new float[count];
			skinnedZ = new float[count];
		}

		if (!skinner.pose(mesh, rig, clip, frame, skinnedX, skinnedY, skinnedZ))
		{
			log.debug("Skinning comparison skipped: frame {} of clip {} could not be applied",
				frame, clip.getSequenceId());
			return false;
		}

		float[] theirX = posed.getVerticesX();
		float[] theirY = posed.getVerticesY();
		float[] theirZ = posed.getVerticesZ();

		float maxDelta = 0f;
		int worstVertex = -1;
		for (int v = 0; v < count; v++)
		{
			float delta = Math.max(Math.abs(skinnedX[v] - theirX[v]),
				Math.max(Math.abs(skinnedY[v] - theirY[v]), Math.abs(skinnedZ[v] - theirZ[v])));
			if (delta > maxDelta)
			{
				maxDelta = delta;
				worstVertex = v;
			}
		}

		// Exact agreement is not expected: the reference this was ported from works in integer
		// vertices where the client works in floats, so sub-unit drift is the port being right
		// rather than wrong. A tile is 128 units, so anything under 1 is invisible.
		if (maxDelta < 1f)
		{
			log.debug("RetroSkinner matches the client on clip {} frame {} over {} vertices "
				+ "(max delta {})", clip.getSequenceId(), frame, count, maxDelta);
			return true;
		}

		log.debug("RetroSkinner differs from the client on clip {} frame {}: max delta {} at vertex "
				+ "{} - ours [{}, {}, {}] theirs [{}, {}, {}]",
			clip.getSequenceId(), frame, maxDelta, worstVertex,
			skinnedX[worstVertex], skinnedY[worstVertex], skinnedZ[worstVertex],
			theirX[worstVertex], theirY[worstVertex], theirZ[worstVertex]);
		return true;
	}

	/**
	 * Turns the injection pipeline on or off. Client thread only.
	 */
	public void setUseInjectionPipeline(boolean useInjectionPipeline)
	{
		if (this.useInjectionPipeline == useInjectionPipeline)
		{
			return;
		}

		this.useInjectionPipeline = useInjectionPipeline;
		log.debug("Retro injection pipeline {}", useInjectionPipeline ? "enabled" : "disabled");

		// Which path a model was built down is decided at build time, so already-built models have
		// to go for the toggle to take effect on NPCs that are already on screen
		flushBuiltModels();
	}

	/**
	 * Switches the goblin era. Client thread only.
	 */
	public void setGoblinEra(GoblinEra goblinEra)
	{
		if (this.goblinEra == goblinEra)
		{
			return;
		}

		this.goblinEra = goblinEra;
		log.debug("Goblin era {}", goblinEra);

		// Goblin ids resolve to different rows per era, so built models and heads are stale
		flushBuilt();
	}

	/**
	 * Switches the Frost dragon's look. Client thread only.
	 */
	public void setFrostDragonLook(FrostDragonLook frostDragonLook)
	{
		if (this.frostDragonLook == frostDragonLook)
		{
			return;
		}

		this.frostDragonLook = frostDragonLook;
		log.debug("Frost dragon look {}", frostDragonLook);

		// The id resolves to a different row per look, so what was built for it is stale
		flushBuiltModels();
	}

	/**
	 * Turns the chicken enlargement on or off. Client thread only.
	 */
	public void setIncreaseChickenSize(boolean increaseChickenSize)
	{
		if (this.increaseChickenSize == increaseChickenSize)
		{
			return;
		}

		this.increaseChickenSize = increaseChickenSize;
		log.debug("Retro chicken enlargement {}", increaseChickenSize ? "enabled" : "disabled");

		// The resize is baked in at build time, as with the injection toggle, so chickens already on
		// screen keep their old size until what was built for them goes
		flushBuiltModels();
	}

	private void flushBuiltModels()
	{
		baseModels.clear();
		injectedModels.clear();
		meshIds.clear();
		unbuildable.clear();
	}

	private void flushBuilt()
	{
		flushBuiltModels();
		heads.clear();
		headless.clear();
	}

	public void clear()
	{
		// The bundle goes with everything else. This is a singleton that outlives the plugin, so
		// keeping the decoded geometry here would hold it until the next start for nothing - and a
		// restart reads it again anyway, which is what makes dropping it free.
		bundle = RetroAssetBundle.empty();

		substituted.clear();
		reportedActions.clear();
		baseModels.clear();
		meshIds.clear();
		injectedModels.clear();
		animations.clear();
		unbuildable.clear();
		heads.clear();
		headless.clear();
		clocks.clear();
	}

	private Model build(RetroNpcData data)
	{
		int[] modelIds = data.getRetroModelIds();
		if (modelIds == null || modelIds.length == 0)
		{
			return null;
		}

		ModelData[] parts = new ModelData[modelIds.length];
		int found = 0;
		for (int modelId : modelIds)
		{
			ModelData part = client.loadModelData(modelId);
			if (part != null)
			{
				parts[found++] = part;
			}
		}

		if (found == 0)
		{
			return null;
		}

		ModelData merged = found == 1 ? parts[0] : client.mergeModels(parts, found);
		if (merged == null)
		{
			return null;
		}

		if (data.hasRecolors())
		{
			// cloneColors first, for the same reason as cloneVertices below - loadModelData hands
			// back the client's shared arrays, and recoloring in place would repaint the cached
			// model for everything else using it
			short[] originalColors = data.getOriginalColors();
			short[] replacementColors = data.getReplacementColors();
			merged = merged.cloneColors();
			for (int i = 0; i < originalColors.length; i++)
			{
				merged.recolor(originalColors[i], replacementColors[i]);
			}
		}

		int scaleXZ = data.getScaleXZ();
		int scaleY = data.getScaleY();
		if (scaleXZ != 128 || scaleY != 128)
		{
			// cloneVertices first - loadModelData hands back the client's shared arrays, and
			// scaling in place would resize the cached model for everything else using it
			merged = merged.cloneVertices().scale(scaleXZ, scaleY, scaleXZ);
		}

		int offsetZ = data.getOffsetZ();
		if (offsetZ != 0)
		{
			// After the resize, as the injected path does - the shift is in live model units. The
			// clone is the same guard as above, and a resized model is already a copy of its own
			merged = (scaleXZ != 128 || scaleY != 128 ? merged : merged.cloneVertices())
				.translate(0, 0, offsetZ);
		}

		Model lit = merged.light();
		verifyLighting(merged, lit);
		return lit;
	}

	/**
	 * Checks {@link RetroLighter} against the client's own {@code light()} for the same mesh.
	 *
	 * <p>Injected geometry cannot be lit by the client - {@code ModelData} only exists for models it
	 * decoded itself - so the lighting has to be reimplemented, and the only trustworthy way to know
	 * it is right is to run both over geometry the client <em>can</em> light and compare. Purely a
	 * check: the model returned to the renderer is still the client's.
	 *
	 * <p>Runs once per session rather than per model, since a mismatch is a property of the
	 * algorithm, not of any one mesh.
	 */
	private void verifyLighting(ModelData source, Model lit)
	{
		// As verifySkinning: a debug line is the whole output, so it is not worth the three face
		// arrays compareLighting allocates unless someone is reading
		if (!log.isDebugEnabled() || lightingVerified || lit == null)
		{
			return;
		}
		lightingVerified = true;

		try
		{
			compareLighting(source, lit);
		}
		catch (RuntimeException ex)
		{
			// This is a check, not a feature - it must never be the reason a model fails to build
			log.debug("Lighting comparison failed", ex);
		}
	}

	private void compareLighting(ModelData source, Model lit)
	{
		int faceCount = source.getFaceCount();
		int[] ours1 = new int[faceCount];
		int[] ours2 = new int[faceCount];
		int[] ours3 = new int[faceCount];

		RetroLighter.light(
			source.getVerticesCount(), source.getVerticesX(), source.getVerticesY(), source.getVerticesZ(),
			faceCount, source.getFaceIndices1(), source.getFaceIndices2(), source.getFaceIndices3(),
			source.getFaceColors(), null, source.getFaceTextures(),
			ModelData.DEFAULT_AMBIENT, ModelData.DEFAULT_CONTRAST,
			ModelData.DEFAULT_X, ModelData.DEFAULT_Y, ModelData.DEFAULT_Z,
			ours1, ours2, ours3);

		int[] theirs1 = lit.getFaceColors1();
		int[] theirs2 = lit.getFaceColors2();
		int[] theirs3 = lit.getFaceColors3();

		int mismatches = 0;
		int firstMismatch = -1;
		for (int face = 0; face < faceCount; face++)
		{
			if (ours1[face] != theirs1[face] || ours2[face] != theirs2[face] || ours3[face] != theirs3[face])
			{
				if (firstMismatch == -1)
				{
					firstMismatch = face;
				}
				mismatches++;
			}
		}

		if (mismatches == 0)
		{
			log.debug("RetroLighter matches the client exactly over {} faces", faceCount);
			return;
		}

		log.debug("RetroLighter differs from the client on {} of {} faces; first at {} - "
				+ "ours [{}, {}, {}] theirs [{}, {}, {}]",
			mismatches, faceCount, firstMismatch,
			ours1[firstMismatch], ours2[firstMismatch], ours3[firstMismatch],
			theirs1[firstMismatch], theirs2[firstMismatch], theirs3[firstMismatch]);
	}
}
