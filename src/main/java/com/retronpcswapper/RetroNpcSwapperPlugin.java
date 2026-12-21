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
import com.google.inject.Provides;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Future;
import java.util.concurrent.ScheduledExecutorService;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Function;
import javax.inject.Inject;

import com.retronpcswapper.chathead.ChatheadOverlay;
import com.retronpcswapper.chathead.ChatheadSwapper;
import com.retronpcswapper.chathead.RetroHead;
import com.retronpcswapper.inject.ClasspathAssetSource;
import com.retronpcswapper.inject.RetroAssetBundle;
import com.retronpcswapper.inject.RetroAssetSource;
import com.retronpcswapper.compatibility.InteractHighlightCompat;
import com.retronpcswapper.compatibility.InteractTargetTracker;
import com.retronpcswapper.compatibility.ModelSwapProtocol;
import com.retronpcswapper.compatibility.PartnerClaims;
import com.retronpcswapper.compatibility.PartnerOutlines;
import com.retronpcswapper.compatibility.RendererChain;
import com.retronpcswapper.compatibility.RetroInteractHighlightOverlay;
import com.retronpcswapper.compatibility.RetroNpcOutliner;
import com.retronpcswapper.compatibility.RetroSceneryOutliner;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.gameval.AnimationID;
import net.runelite.api.gameval.SpotanimID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.Actor;
import net.runelite.api.ActorSpotAnim;
import net.runelite.api.Animation;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.GameObject;
import net.runelite.api.GameState;
import net.runelite.api.Model;
import net.runelite.api.NPC;
import net.runelite.api.NPCComposition;
import net.runelite.api.Player;
import net.runelite.api.Renderable;
import net.runelite.api.RuneLiteObjectController;
import net.runelite.api.Scene;
import net.runelite.api.TileItem;
import net.runelite.api.TileObject;
import net.runelite.api.WorldType;
import net.runelite.api.WorldEntity;
import net.runelite.api.WorldView;
import net.runelite.api.events.AnimationChanged;
import net.runelite.api.events.BeforeRender;
import net.runelite.api.events.ClientTick;
import net.runelite.api.events.DecorativeObjectDespawned;
import net.runelite.api.events.DecorativeObjectSpawned;
import net.runelite.api.events.GameObjectDespawned;
import net.runelite.api.events.GameObjectSpawned;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.GraphicChanged;
import net.runelite.api.events.GraphicsObjectCreated;
import net.runelite.api.events.InteractingChanged;
import net.runelite.api.events.MenuOptionClicked;
import net.runelite.api.events.NpcChanged;
import net.runelite.api.events.NpcDespawned;
import net.runelite.api.events.NpcSpawned;
import net.runelite.api.events.PlayerDespawned;
import net.runelite.api.events.PostItemComposition;
import net.runelite.api.events.VarbitChanged;
import net.runelite.api.events.WallObjectDespawned;
import net.runelite.api.events.WallObjectSpawned;
import net.runelite.api.events.WorldChanged;
import net.runelite.api.events.WorldViewUnloaded;
import net.runelite.api.hooks.DrawCallbacks;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.callback.RenderCallbackManager;
import net.runelite.client.chat.ChatColorType;
import net.runelite.client.chat.ChatMessageBuilder;
import net.runelite.client.chat.ChatMessageManager;
import net.runelite.client.chat.QueuedMessage;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.EventBus;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.events.PluginChanged;
import net.runelite.client.events.PluginMessage;
import net.runelite.client.events.ProfileChanged;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.PluginManager;
import net.runelite.client.plugins.gpu.GpuPlugin;
import net.runelite.client.ui.overlay.OverlayManager;

@Slf4j
@PluginDescriptor(
	name = "Retro NPC Swapper",
	description = "Swaps modern NPC models and animations to their 2004/2005 retro variants, using the live cache where those assets survive and a bundled 2005 set where they do not.",
	tags = {"npc", "retro", "swapper", "model", "animation", "cache"}
)
public class RetroNpcSwapperPlugin extends Plugin
{
	@Inject
	private Client client;

	@Inject
	private ClientThread clientThread;

	@Inject
	private RetroNpcConfig config;

	@Inject
	private ConfigManager configManager;

	@Inject
	private Gson gson;

	@Inject
	private PluginManager pluginManager;

	@Inject
	private RetroModelCache modelCache;

	@Inject
	private ScheduledExecutorService executor;

	/** Where injected geometry comes from. Swappable so the delivery mechanism can change later. */
	private final RetroAssetSource assetSource = new ClasspathAssetSource();

	@Inject
	private OverlayManager overlayManager;

	@Inject
	private InteractHighlightCompat interactHighlight;

	@Inject
	private RetroInteractHighlightOverlay interactHighlightOverlay;

	@Inject
	private InteractTargetTracker targetTracker;

	@Inject
	private RetroNpcOutliner outliner;

	@Inject
	private EventBus eventBus;

	@Inject
	private PartnerOutlines partnerOutlines;

	@Inject
	private RetroSceneryOutliner sceneryOutliner;

	@Inject
	private RetroShieldSwapper shieldSwapper;

	@Inject
	private RetroScenerySwapper scenerySwapper;

	@Inject
	private RetroWallSwapper wallSwapper;

	@Inject
	private RenderCallbackManager renderCallbackManager;

	@Inject
	private ChatheadSwapper chatheadSwapper;

	@Inject
	private ChatheadOverlay chatheadOverlay;

	@Inject
	private RetroAnimationSmoothing smoothing;

	// Original pose/movement animations per swapped NPC, keyed by NPC index
	private final Map<Integer, OriginalNpcState> originalNpcState = new HashMap<>();

	// Client cycle the modern death would have ended on, per dying NPC index
	private final Map<Integer, Integer> deathHolds = new HashMap<>();

	// The NPCs standing in a retro row, whichever world view they are in
	private final Map<NPC, RetroNpcData> swappedNpcs = new IdentityHashMap<>();

	// Those of them whose stance the game puts back, checked every client tick
	private final Map<NPC, RetroNpcData> poseWatched = new IdentityHashMap<>();

	/**
	 * NPC ids a partner plugin - Custom NPC Models or Custom Servants - is drawing, kept per source,
	 * which this plugin leaves alone entirely: their clips are keyed to the live sequences, so retro
	 * animations would break them as surely as a retro model.
	 * <p>
	 * Thread safe because a partner posts from its shutDown as well as from the client thread.
	 * Shared with the outliner, which must not pose a claimed NPC from the memo either.
	 */
	@Inject
	private PartnerClaims partnerClaims;

	/** The renderer 117 HD registers by default; its legacy renderer lives in a sibling package. */
	private static final String HD_ZONE_RENDERER_PACKAGE = "rs117.hd.renderer.zone.";

	private static final String HD_PLUGIN_CLASS = "rs117.hd.HdPlugin";

	/** Region Locker's copy of the GPU plugin, as it sits in the slot. */
	private static final String REGION_LOCKER_RENDERER_CLASS = "com.gpu.RegionLockerGpuPlugin$GpuPluginWrapper";

	private static final String REGION_LOCKER_GPU_PLUGIN_CLASS = "com.gpu.RegionLockerGpuPlugin";

	/** GPU (experimental) plugin */
	private static final String GPU_EXPERIMENTAL_CLASS = "info.sigterm.plugins.gpu.GpuPlugin";

	/** Another Hub plugin, so recognized by class name alone like 117 HD. */
	private static final String CUSTOM_PLUGIN_CLASS = "com.customnpcmodels.CustomNpcModelsPlugin";

	/** Likewise another Hub plugin; it claims NPCs and takes part in the outlines handshake too. */
	private static final String SERVANTS_PLUGIN_CLASS = "com.customservants.CustomServantsPlugin";

	// Our decorator, while it owns the client's draw callbacks slot
	private RetroDrawCallbacks wrapper;

	// Class of the last renderer attach() declined, so the decline is logged once rather than per tick
	private String declinedHost;

	// Resolved once - the plugin list does not change identity, and attach() is polled per tick
	private Plugin gpuPlugin;

	// Whether we are currently drawing Interact Highlight's NPC outlines in its place
	private boolean outlineTakeover;

	// What the partner plugins were last told about outlineTakeover, or null when they have been
	// told nothing this start
	private Boolean postedOutlines;

	// Handed to the partner plugins, which call it on the client thread while they draw the
	// outlines. The active check keeps a stopped plugin from posing for them before they hear the
	// poser was withdrawn. A servant Custom Servants claims is relayed to its poser, so Custom NPC
	// Models can outline it too: only this plugin relays, and Custom Servants' poser never asks the
	// partners, so the chain stops after two hops. An NPC any other partner claims gets null here -
	// routed by claimant, never by the union, so a Custom NPC Models claim is never sent back into
	// Custom Servants' poser - and that plugin poses its own.
	private final Function<NPC, Model> outlinePoser =
		npc -> !this.active ? null
			: partnerClaims.isClaimedBy(ModelSwapProtocol.SOURCE_CUSTOM_SERVANTS, npc.getId())
				? partnerOutlines.pose(ModelSwapProtocol.SOURCE_CUSTOM_SERVANTS, npc)
				: partnerClaims.isClaimed(npc.getId()) ? null : modelCache.pose(npc);

	// The player as drawn, for capture consumers: null unless the equipped anti-dragon shield is swapped. Composing
	// writes the buffer the draw hands to the renderer, so never off the client thread.
	private final BiFunction<Player, Model, Model> playerModel =
		(player, vanilla) -> this.active && wrapper != null && player != null && vanilla != null
			&& client.isClientThread() ? shieldSwapper.substitute(player, vanilla) : null;

	// Handed to capture consumers with outlinePoser. The active check keeps a stopped plugin from
	// answering before they hear the providers were withdrawn; the swapper's own active set is
	// already empty while no renderer is wrapped.
	private final Function<TileObject, List<RuneLiteObjectController>> sceneryStandIns =
		object -> !this.active ? Collections.emptyList()
			: Collections.unmodifiableList(scenerySwapper.getStandIns(object));

	// A consumer may still hold a controller this plugin has since removed
	private final Function<RuneLiteObjectController, Model> sceneryModel =
		standIn -> this.active && client.isRuneLiteObjectRegistered(standIn)
			? scenerySwapper.getDrawnModel(standIn) : null;

	/**
	 * The in-flight bundle read, so shutDown can cancel it.
	 *
	 * <p>Volatile because startUp and shutDown are not guaranteed to be the same thread.
	 */
	private volatile Future<?> bundleLoad;

	/**
	 * Whether this plugin is still running, read by anything coming back from another thread.
	 *
	 * <p>Volatile for real here rather than defensively: this is written in shutDown and read on
	 * the executor's thread. Cancelling a task cannot stop one already past its own read, nor a
	 * {@code clientThread} runnable it has already queued, so the flag is what actually closes the
	 * window - cancel only keeps a task that never started from starting.
	 */
	private volatile boolean active;

	/** Ticks to wait after login, so the note lands below the welcome message. */
	private static final int CHANGELOG_DELAY_TICKS = 5;

	@Inject
	private ChatMessageManager chatMessageManager;

	private final RetroChangelog changelog = new RetroChangelog();
	private int changelogDelayTicks;

	@Override
	protected void startUp() throws Exception
	{
		log.info("Retro NPC Swapper started");
		active = true;
		RetroConfigMigrations.run(configManager);
		loadMappings();
		loadAssetBundle();
		renderCallbackManager.register(scenerySwapper);
		renderCallbackManager.register(wallSwapper);
		chatheadSwapper.start(this::chatheadFor);
		overlayManager.add(chatheadOverlay);
		clientThread.invoke(() ->
		{
			requestChangelogCheck();
			scenerySwapper.scanLoadedScene();
			recheckLoadedNpcs();
			attach();
		});

		// A partner plugin may have started first; ask which NPCs it is drawing
		eventBus.post(ModelSwapProtocol.synMessage(ModelSwapProtocol.SOURCE_RETRO_NPC_SWAPPER));
	}

	@Override
	protected void shutDown() throws Exception
	{
		log.info("Retro NPC Swapper stopped");
		active = false;

		// The executor is RuneLite's own and is not ours to shut down, but the read we put on it is.
		// Cancelling does not interrupt one already in progress - hence the active flag it also
		// checks - it only keeps a queued one from ever starting.
		Future<?> load = bundleLoad;
		if (load != null)
		{
			load.cancel(false);
			bundleLoad = null;
		}

		// Asked for again by the hello on the next start
		partnerClaims.clear();

		// Here rather than in the invoke below, mirroring startUp's register. Deferred, a quick
		// off-and-on would let this run after the next startUp registered, and unregister that.
		// Once it is gone nothing hides the symbols, so the zone rebuild below puts them back.
		renderCallbackManager.unregister(scenerySwapper);
		renderCallbackManager.unregister(wallSwapper);
		overlayManager.remove(chatheadOverlay);

		clientThread.invoke(() ->
		{
			// detach() stands the Interact Highlight takeover down as part of dropping the wrapper
			// Ahead of detach, so the zones it rebuilds are rebuilt by whichever renderer is drawing
			scenerySwapper.shutDown();
			wallSwapper.shutDown();
			detach();
			withdrawOutlines();
			withdrawModels();
			resetAllModifiedNpcs();
			shieldSwapper.shutDown();
			// Ahead of the clear, so the dialogue head is put back before the heads it drew go
			chatheadSwapper.stop();
			modelCache.clear();
		});
	}

	private void loadMappings() throws IOException
	{
		try (InputStream in = RetroNpcSwapperPlugin.class.getResourceAsStream("npc-mappings.json"))
		{
			// The resource is bundled with the plugin, so a miss is a build defect;
			// fail startup loudly rather than silently swapping nothing.
			if (in == null)
			{
				throw new IOException("npc-mappings.json resource is missing");
			}

			List<RetroNpcMappingEntry> entries = gson.fromJson(
				new InputStreamReader(in, StandardCharsets.UTF_8),
				new TypeToken<List<RetroNpcMappingEntry>>() {}.getType());
			if (entries == null || entries.isEmpty())
			{
				throw new IOException("npc-mappings.json resource is empty or malformed");
			}

			RetroNpcMapping.load(entries);
			log.info("Loaded {} retro NPC mappings", entries.size());
		}
	}

	@Provides
	RetroNpcConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(RetroNpcConfig.class);
	}

	@Subscribe
	public void onConfigChanged(ConfigChanged event)
	{
		if (interactHighlight.isUserOverride(event))
		{
			// The user turned Interact Highlight's NPC outlines back on themselves. Hand them back
			// rather than fighting over the setting.
			log.debug("Interact Highlight NPC outlines re-enabled by the user; turning the fix off");
			// Deferred rather than done here: standing down writes config, and doing that from
			// inside a ConfigChanged dispatch would post a nested one
			final String changedKey = event.getKey();
			clientThread.invoke(() ->
			{
				// First, so a partner plugin turns its fix off before we post that we have let go
				eventBus.post(ModelSwapProtocol.optOutMessage(ModelSwapProtocol.SOURCE_RETRO_NPC_SWAPPER));

				// optOut() has to clear the suppression before the write below, or
				// the ConfigChanged it posts comes back through syncInteractHighlight() into
				// restore(), which would put the stash back over the value the user just chose.
				interactHighlight.optOut(changedKey);

				// Untick the compatibility checkbox when user wants `Interact Highlight` plugin settings re-enabled
				configManager.setConfiguration(RetroNpcConfig.GROUP,
					RetroNpcConfig.OVERRIDE_INTERACT_HIGHLIGHT, false);
				syncInteractHighlight();
			});
			return;
		}

		if (!RetroNpcConfig.GROUP.equals(event.getGroup()) || InteractHighlightCompat.isStashKey(event.getKey()))
		{
			// Stash keys are our own bookkeeping, not a setting the user changed
			return;
		}

		if (RetroChangelog.LAST_SEEN_VERSION_KEY.equals(event.getKey())
			|| RetroNpcConfig.SHOW_UPDATE_NOTES.equals(event.getKey()))
		{
			// Neither changes what is drawn
			return;
		}

		// Refresh active NPC visual overrides when configuration options change
		clientThread.invoke(() ->
		{
			recheckLoadedNpcs();
			syncInteractHighlight();
		});
	}

	@Subscribe
	public void onPluginMessage(PluginMessage event)
	{
		if (ModelSwapProtocol.modelsRequestSource(event) != null)
		{
			clientThread.invoke(this::publishModels);
			return;
		}
		if (ModelSwapProtocol.partnerSource(event, ModelSwapProtocol.SYN) != null)
		{
			// A partner plugin has just started and knows nothing of our outlines state yet
			clientThread.invoke(() -> publishOutlines(true));
			return;
		}

		String outlinesSource = ModelSwapProtocol.partnerSource(event, ModelSwapProtocol.OUTLINES);
		if (outlinesSource != null)
		{
			ModelSwapProtocol.Outlines outlines = ModelSwapProtocol.readOutlines(event, outlinesSource);
			if (outlines != null)
			{
				// Recorded straight away, so a decision made after this sees it; acted on later
				partnerOutlines.accept(outlinesSource, outlines);
				clientThread.invokeLater(this::onPartnerOutlinesChanged);
			}
			return;
		}

		if (ModelSwapProtocol.partnerSource(event, ModelSwapProtocol.OUTLINES_OPT_OUT) != null)
		{
			// A partner plugin was drawing the outlines and the user turned Interact Highlight's back
			// on. Written straight away, so the fix is off here before it posts that it has let go
			// and this plugin would otherwise take the outlines over again.
			if (config.overrideInteractHighlight())
			{
				log.debug("Interact Highlight NPC outlines re-enabled by the user; turning the fix off");
				configManager.setConfiguration(RetroNpcConfig.GROUP,
					RetroNpcConfig.OVERRIDE_INTERACT_HIGHLIGHT, false);
			}
			return;
		}

		String source = ModelSwapProtocol.claimsSource(event);
		Set<Integer> claims = source == null ? null : ModelSwapProtocol.readClaims(event, source);
		if (claims == null || !active || !partnerClaims.put(source, claims))
		{
			return;
		}

		log.debug("{} claims {} NPC id(s); {} excluded from retro swap in all", source, claims.size(),
			partnerClaims.claimed().size());

		// Hand back NPCs no longer claimed, and let go of the ones now claimed. Deferred because a
		// partner plugin can post this from its shutDown, off the client thread.
		clientThread.invoke(this::recheckLoadedNpcs);
	}

	@Subscribe
	public void onBeforeRender(BeforeRender event)
	{
		chatheadSwapper.onBeforeRender();
	}

	@Subscribe
	public void onNpcSpawned(NpcSpawned event)
	{
		processNpc(event.getNpc());
	}

	@Subscribe
	public void onNpcChanged(NpcChanged event)
	{
		// A transform gives the NPC a different id, which the spawn-time build never saw.
		// Without reprocessing here the substitution silently stops for that NPC.
		NPC npc = event.getNpc();
		deathHolds.remove(npc.getIndex());

		// The client gives a transformed NPC its new definition's pose, so what was saved for the
		// old id would restore the wrong animations
		NPCComposition old = event.getOld();
		if (old != null && OriginalNpcState.poseReplaced(npc, mappingFor(old.getId(), old.getName())))
		{
			originalNpcState.remove(npc.getIndex());
		}
		processNpc(npc);
	}

	@Subscribe
	public void onClientTick(ClientTick event)
	{
		// A Telekinetic Grab puts a Wyrmscraig Goat back on its definition's stance without an
		// event, and those clips do not fit the retro mesh
		if (client.getGameState() != GameState.LOGGED_IN)
		{
			return;
		}

		for (Map.Entry<NPC, RetroNpcData> swapped : poseWatched.entrySet())
		{
			NPC npc = swapped.getKey();
			if (OriginalNpcState.poseReplaced(npc, swapped.getValue()))
			{
				log.debug("Pose of NPC '{}' (ID: {}) was replaced; re-applying the retro one", npc.getName(), npc.getId());
				applyRetroSwap(npc, swapped.getValue());
			}
		}
	}

	@Subscribe
	public void onGameTick(GameTick event)
	{
		targetTracker.onGameTick();
		checkChangelog();

		// Cheap guard: the GPU plugin and 117 HD set and clear the draw callbacks slot
		// unconditionally, so re-take it whenever we have lost it. Covers orderings PluginChanged
		// misses - including 117 HD restarting itself on a settings change, which installs a new
		// renderer without posting any plugin event. A partner plugin stacking on top leaves us
		// beneath it rather than out, which is why this looks through the chain.
		if (wrapper == null || !RendererChain.contains(client.getDrawCallbacks(), wrapper))
		{
			attach();
		}
	}

	@Subscribe
	public void onPluginChanged(PluginChanged event)
	{
		if (event.getPlugin() == this && event.isLoaded())
		{
			// Posted from here as well as startUp, which runs before the event bus has registered
			// us, so the partner plugins' answers are heard. The outlines handshake is finished behind
			// the partner plugins' answers on the client thread queue, so the takeover decision never
			// races them.
			eventBus.post(ModelSwapProtocol.synMessage(ModelSwapProtocol.SOURCE_RETRO_NPC_SWAPPER));
			clientThread.invokeLater(this::finishHandshake);
		}
		else if (isCustomPlugin(event.getPlugin()))
		{
			if (event.isLoaded())
			{
				// Its sync request goes out before it is listening, so the answer is sent from here too
				clientThread.invoke(() -> publishOutlines(true));
			}
			else
			{
				forgetClaims(ModelSwapProtocol.SOURCE_CUSTOM_NPC_MODELS);

				// Queued rather than done here: Custom NPC Models hands the outlines back on the
				// client thread after its shutDown, and a sync already queued that saw it gone first
				// would stash its false values
				clientThread.invokeLater(() ->
				{
					partnerOutlines.forget(ModelSwapProtocol.SOURCE_CUSTOM_NPC_MODELS);
					onPartnerOutlinesChanged();
				});
			}
		}
		else if (isServantsPlugin(event.getPlugin()))
		{
			if (event.isLoaded())
			{
				// It posts its claims itself, but its sync request goes out before it is listening,
				// so the outlines answer is sent from here too
				clientThread.invoke(() -> publishOutlines(true));
			}
			else
			{
				forgetClaims(ModelSwapProtocol.SOURCE_CUSTOM_SERVANTS);

				// Queued for the same reason as Custom NPC Models': Custom Servants hands the outlines
				// back on the client thread after its shutDown
				clientThread.invokeLater(() ->
				{
					partnerOutlines.forget(ModelSwapProtocol.SOURCE_CUSTOM_SERVANTS);
					onPartnerOutlinesChanged();
				});
			}
		}
		else if (event.getPlugin() instanceof GpuPlugin || isHdPlugin(event.getPlugin())
			|| isRegionLockerGpuPlugin(event.getPlugin()) || isGpuExperimentalPlugin(event.getPlugin()))
		{
			// attach() declines on its own when no supported renderer is holding the slot. 117 HD
			// installs its renderer asynchronously once GL is up, so the per-tick guard is what
			// usually catches it; this just avoids waiting a tick when it is already there.
			clientThread.invoke(this::attach);
		}
		else if (interactHighlight.isInteractHighlightPlugin(event.getPlugin()))
		{
			// Its startUp re-registers its overlay, so the suppression has to be re-applied
			clientThread.invoke(this::syncInteractHighlight);
		}
	}

	private void requestChangelogCheck()
	{
		changelog.requestCheck();
		changelogDelayTicks = CHANGELOG_DELAY_TICKS;
	}

	private void checkChangelog()
	{
		if (!changelog.isPending() || client.getGameState() != GameState.LOGGED_IN || changelogDelayTicks-- > 0)
		{
			return;
		}

		changelog.check(config.showUpdateNotes(),
			() -> configManager.getConfiguration(RetroNpcConfig.GROUP, RetroChangelog.LAST_SEEN_VERSION_KEY),
			message -> chatMessageManager.queue(QueuedMessage.builder()
				.type(ChatMessageType.CONSOLE)
				.runeLiteFormattedMessage(new ChatMessageBuilder()
					.append(ChatColorType.HIGHLIGHT)
					.append(message)
					.build())
				.build()),
			version -> configManager.setConfiguration(RetroNpcConfig.GROUP,
				RetroChangelog.LAST_SEEN_VERSION_KEY, version));
	}

	@Subscribe
	public void onProfileChanged(ProfileChanged event)
	{
		// Config is per profile, so the new profile has its own Interact Highlight settings and
		// none of the stash written under the old one. Drop the takeover outright rather than
		// letting syncInteractHighlight see no change and leave the new profile unsuppressed -
		// that would put its outlines back while ours were still drawing.
		clientThread.invoke(() ->
		{
			// Each profile keeps its own last seen version
			requestChangelogCheck();

			interactHighlight.forget();
			overlayManager.remove(interactHighlightOverlay);
			outliner.clear();
			sceneryOutliner.clear();
			outlineTakeover = false;

			restoreStaleStashIfIdle();
			syncInteractHighlight();
			// syncInteractHighlight() sees no change when the new profile is not taken over either,
			// but a partner plugin may still think we draw the outlines
			publishOutlines(false);
		});
	}

	@Subscribe
	public void onMenuOptionClicked(MenuOptionClicked event)
	{
		targetTracker.onMenuOptionClicked(event);
	}

	@Subscribe
	public void onInteractingChanged(InteractingChanged event)
	{
		targetTracker.onInteractingChanged(event);
	}

	@Subscribe
	public void onPlayerDespawned(PlayerDespawned event)
	{
		targetTracker.onActorDespawned(event.getPlayer());
	}

	@Subscribe
	public void onDecorativeObjectSpawned(DecorativeObjectSpawned event)
	{
		scenerySwapper.onSpawned(event.getDecorativeObject());
	}

	@Subscribe
	public void onDecorativeObjectDespawned(DecorativeObjectDespawned event)
	{
		scenerySwapper.onDespawned(event.getDecorativeObject());
	}

	@Subscribe
	public void onGameObjectSpawned(GameObjectSpawned event)
	{
		scenerySwapper.onSpawned(event.getGameObject());
		wallSwapper.onSpawned(event.getGameObject());
	}

	@Subscribe
	public void onGameObjectDespawned(GameObjectDespawned event)
	{
		scenerySwapper.onDespawned(event.getGameObject());
		wallSwapper.onDespawned(event.getGameObject());
	}

	@Subscribe
	public void onWallObjectSpawned(WallObjectSpawned event)
	{
		wallSwapper.onSpawned(event.getWallObject());
	}

	@Subscribe
	public void onWallObjectDespawned(WallObjectDespawned event)
	{
		wallSwapper.onDespawned(event.getWallObject());
	}

	@Subscribe
	public void onPostItemComposition(PostItemComposition event)
	{
		shieldSwapper.onPostItemComposition(event.getItemComposition());
	}

	@Subscribe
	public void onNpcDespawned(NpcDespawned event)
	{
		NPC npc = event.getNpc();
		targetTracker.onActorDespawned(npc);
		if (npc != null)
		{
			// Only per-NPC bookkeeping is dropped. The cache's substitution memo is keyed by NPC
			// id, not index, and is shared by every instance of that type, so it is left alone.
			originalNpcState.remove(npc.getIndex());
			deathHolds.remove(npc.getIndex());
			swappedNpcs.remove(npc);
			poseWatched.remove(npc);
			modelCache.forget(npc);
		}
	}

	/**
	 * A live transform draws the modern form over the NPC as a spotanim: the werewolf over a
	 * citizen, the phase transition for KQ and the giant cave bug breaking apart.
	 */
	@Subscribe
	public void onGraphicChanged(GraphicChanged event)
	{
		Actor actor = event.getActor();
		if (!(actor instanceof NPC))
		{
			return;
		}

		NPC npc = (NPC) actor;
		boolean werewolves = werewolvesSwapped();
		RetroNpcData data = mappingFor(npc.getId(), npc.getName());
		boolean queen = data != null && data.getCategory() == RetroNpcCategory.KALPHITES && isSwapLive(data);
		boolean caveBug = data != null && data.getCategory() == RetroNpcCategory.CAVE_BUGS && isSwapLive(data);
		if (!werewolves && !queen && !caveBug)
		{
			return;
		}

		List<Integer> keys = new ArrayList<>();
		for (ActorSpotAnim spotAnim : actor.getSpotAnims())
		{
			if (werewolves && isWerewolfTransform(spotAnim.getId())
				|| queen && isKalphiteQueenTransform(spotAnim.getId())
				|| caveBug && isCaveBugExplosion(spotAnim.getId()))
			{
				keys.add((int) spotAnim.getHash());
			}
		}
		for (int key : keys)
		{
			actor.removeSpotAnim(key);
		}
	}

	/** The same graphic, should the game place it on the tile instead. */
	@Subscribe
	public void onGraphicsObjectCreated(GraphicsObjectCreated event)
	{
		int id = event.getGraphicsObject().getId();
		if (isWerewolfTransform(id) && werewolvesSwapped()
			|| isKalphiteQueenTransform(id) && categorySwapped(RetroNpcCategory.KALPHITES)
			|| isCaveBugExplosion(id) && categorySwapped(RetroNpcCategory.CAVE_BUGS))
		{
			event.getGraphicsObject().setFinished(true);
		}
	}

	static boolean isWerewolfTransform(int spotanimId)
	{
		return spotanimId >= SpotanimID.WEREWOLF_TRANSFORM_SPOTANIM_WEREWOLF_MAN1
			&& spotanimId <= SpotanimID.WEREWOLF_TRANSFORM_SPOTANIM_WEREWOLF_WOMAN12;
	}

	static boolean isKalphiteQueenTransform(int spotanimId)
	{
		return spotanimId == SpotanimID.KALPHITE_UPDATE_FLYING_QUEEN_EMERGE_SPOTANIM;
	}

	static boolean isCaveBugExplosion(int spotanimId)
	{
		return spotanimId == SpotanimID.MOLANISK_GIANT_CAVE_BUG_EXPLODE_SPOTANIM;
	}

	private boolean werewolvesSwapped()
	{
		return categorySwapped(RetroNpcCategory.WEREWOLVES);
	}

	private boolean categorySwapped(RetroNpcCategory category)
	{
		return wrapper != null && !isSafetyDisabled() && isCategoryEnabled(category, config);
	}

	@Subscribe
	public void onAnimationChanged(AnimationChanged event)
	{
		Actor actor = event.getActor();
		if (!(actor instanceof NPC))
		{
			return;
		}

		NPC npc = (NPC) actor;

		// Under Werewolf Only a citizen is modern, and its live transform hides it for the graphic
		// that is no longer drawn. The 2005 transform, which live keeps on the human rig, shows it
		if (npc.getAnimation() == AnimationID.WEREWOLF_UPDATE_TRANSFORM_HUMAN && werewolvesSwapped()
			&& !modelCache.isSubstituted(npc.getId()) && !partnerClaims.isClaimed(npc.getId()))
		{
			RetroNpcData citizen = mappingFor(npc.getId(), npc.getName());
			if (citizen != null && citizen.getCategory() == RetroNpcCategory.CANIFIS_CITIZENS)
			{
				npc.setAnimation(AnimationID.HUMAN_TRANSFORM);
			}
			return;
		}

		// Eligibility (wrapper attached, safety settings, category toggles) is decided in
		// processNpc, which maintains the cache's memo. Gating on the same memo keeps animation
		// overrides tied to the model actually being substituted - a vanilla model playing a
		// 2005 sequence renders distorted, since those sequences are keyed to 2005 framemaps.
		if (!modelCache.isSubstituted(npc.getId()) || partnerClaims.isClaimed(npc.getId()))
		{
			return;
		}

		RetroNpcData data = mappingFor(npc.getId(), npc.getName());
		if (data == null)
		{
			return;
		}

		if (npc.getAnimation() == -1)
		{
			if (holdDeath(npc, data))
			{
				return;
			}
			// Animation finished - re-enforce retro pose animations (idle / walk)
			applyRetroSwap(npc, data);
			return;
		}

		swapActionAnimation(npc, data);
	}

	/**
	 * Swaps the modern action animation an NPC is playing for its retro one. Also run when the swap
	 * goes live, for an action already under way - a mummy spawns climbing out.
	 */
	private void swapActionAnimation(NPC npc, RetroNpcData data)
	{
		int anim = npc.getAnimation();
		if (anim == -1)
		{
			return;
		}

		// Guard against re-triggering if current animation is already the retro target animation
		if (data.isRetroAttackAnimation(anim) || anim == data.getDefendAnimationId()
			|| anim == data.getDeathAnimationId() || anim == data.getMiscAnimationId())
		{
			return;
		}

		deathHolds.remove(npc.getIndex());

		// Match modern combat animations using Category-Scoped Data Sets
		if (data.isDeathAnimation(anim))
		{
			log.debug("SWAPPING DEATH ANIMATION for NPC '{}' (ID: {}): {} -> {}", npc.getName(), npc.getId(), anim, data.getDeathAnimationId());
			npc.setAnimation(data.getDeathAnimationId());
			deathHolds.put(npc.getIndex(), client.getGameCycle() + durationOf(anim));
		}
		else if (data.isDefendAnimation(anim))
		{
			log.debug("SWAPPING DEFEND ANIMATION for NPC '{}' (ID: {}): {} -> {}", npc.getName(), npc.getId(), anim, data.getDefendAnimationId());
			npc.setAnimation(data.getDefendAnimationId());
		}
		else if (data.isAttackAnimation(anim))
		{
			// Per animation rather than per NPC: one that fights in several styles has a 2005 attack
			// for each
			int retroAttack = data.getAttackAnimationFor(anim);
			log.debug("SWAPPING ATTACK ANIMATION for NPC '{}' (ID: {}): {} -> {}", npc.getName(), npc.getId(), anim, retroAttack);
			npc.setAnimation(retroAttack);
		}
		else if (data.isMiscAnimation(anim))
		{
			if (modelCache.injectsClip(npc.getId(), anim, data.getIdleAnimationId()))
			{
				// The bundle holds retro frames under this modern id and draws them itself
				return;
			}

			// An animation the NPC did not have in 2005 at all, so there is nothing to swap it for
			// and it cannot be left alone either - it is keyed to the modern framemap, which does
			// not fit the retro mesh. Standing still is what 2005 looked like.
			log.debug("SWAPPING MODERN-ONLY ANIMATION for NPC '{}' (ID: {}): {} -> {}", npc.getName(), npc.getId(), anim, data.getMiscAnimationId());
			npc.setAnimation(data.getMiscAnimationId());
		}
		else
		{
			log.debug("UNMAPPED ANIMATION for NPC '{}' (ID: {}): {}", npc.getName(), npc.getId(), anim);
		}
	}

	/**
	 * Keeps a 2005 death that ended early on its last frame until the modern death it replaced
	 * would have ended, so the corpse does not stand back up before it despawns.
	 */
	private boolean holdDeath(NPC npc, RetroNpcData data)
	{
		Integer until = deathHolds.get(npc.getIndex());
		if (until == null)
		{
			return false;
		}

		Animation death = client.loadAnimation(data.getDeathAnimationId());
		if (death == null || death.getNumFrames() == 0 || client.getGameCycle() >= until)
		{
			deathHolds.remove(npc.getIndex());
			return false;
		}

		npc.setAnimation(data.getDeathAnimationId());
		npc.setAnimationFrame(death.getNumFrames() - 1);
		return true;
	}

	/** Length of a sequence in client cycles, or 0 when it cannot be loaded. */
	private int durationOf(int animationId)
	{
		Animation animation = client.loadAnimation(animationId);
		if (animation == null)
		{
			return 0;
		}
		if (animation.isMayaAnim())
		{
			return animation.getDuration();
		}

		int[] lengths = animation.getFrameLengths();
		int total = 0;
		if (lengths != null)
		{
			for (int length : lengths)
			{
				total += length;
			}
		}
		return total;
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged gameStateChanged)
	{
		if (gameStateChanged.getGameState() == GameState.LOGGING_IN
			|| gameStateChanged.getGameState() == GameState.HOPPING)
		{
			originalNpcState.clear();
			deathHolds.clear();
			swappedNpcs.clear();
			poseWatched.clear();
			modelCache.clearClocks();
			targetTracker.reset();
		}

		if (gameStateChanged.getGameState() == GameState.LOADING
			|| gameStateChanged.getGameState() == GameState.LOGGING_IN
			|| gameStateChanged.getGameState() == GameState.HOPPING)
		{
			// Ahead of the scene: the tick guard first runs once it has loaded, and walls switched on
			// then have every zone they stand in built a second time
			if (wrapper == null || !RendererChain.contains(client.getDrawCallbacks(), wrapper))
			{
				attach();
			}
			scenerySwapper.onLoading();
			wallSwapper.onLoading();
			targetTracker.onLoading();
		}
		else if (gameStateChanged.getGameState() == GameState.LOGGED_IN)
		{
			clientThread.invoke(this::recheckLoadedNpcs);
			clientThread.invoke(scenerySwapper::onLoaded);
			clientThread.invoke(wallSwapper::onLoaded);
		}
	}

	@Subscribe
	public void onVarbitChanged(VarbitChanged event)
	{
		if (event.getVarbitId() == VarbitID.INSIDE_WILDERNESS)
		{
			clientThread.invoke(this::recheckLoadedNpcs);
		}
	}

	@Subscribe
	public void onWorldViewUnloaded(WorldViewUnloaded event)
	{
		// A boat that leaves takes its NPCs with it
		swappedNpcs.keySet().removeIf(npc -> npc.getWorldView() == event.getWorldView());
		poseWatched.keySet().removeIf(npc -> npc.getWorldView() == event.getWorldView());
	}

	@Subscribe
	public void onWorldChanged(WorldChanged event)
	{
		clientThread.invoke(this::recheckLoadedNpcs);
	}

	/**
	 * Checks if retro NPC swapping should be disabled due to safety settings
	 * (e.g. on a PvP world or inside the Wilderness).
	 */
	private boolean isSafetyDisabled()
	{
		if (config.disablePvpWorld() && client.getWorldType() != null && WorldType.isPvpWorld(client.getWorldType()))
		{
			return true;
		}
		if (config.disableWilderness() && client.getVarbitValue(VarbitID.INSIDE_WILDERNESS) == 1)
		{
			return true;
		}
		return false;
	}

	/**
	 * Evaluates an NPC to check if it should be swapped to its retro variant.
	 */
	private void processNpc(NPC npc)
	{
		if (npc == null)
		{
			return;
		}

		RetroNpcData data = mappingFor(npc.getId(), npc.getName());

		// Animation overrides are gated on substitution being live. Without the wrapper the
		// model stays vanilla, and a modern-rigged model playing a 2005 sequence - which is
		// keyed to 2005 framemaps - renders distorted rather than retro.
		//
		// An NPC a partner plugin is drawing is left to it wholesale, animations included - its
		// model is keyed to the live sequences, which a retro one would replace.
		if (!isSwapLive(data) || partnerClaims.isClaimed(npc.getId()))
		{
			modelCache.clearSubstituted(npc.getId());
			resetNpc(npc);
			return;
		}

		// Build the replacement geometry here, on the client thread, so the draw callback
		// only ever does a map lookup. Nothing else happens if that fails: an NPC left on its
		// vanilla model must keep its vanilla animations too, for the reason above. The bundle
		// loads off-thread, so this is not a rare path - every giant, guard, dragon and demon
		// already on screen when the plugin starts comes through here before it lands, and
		// recheckLoadedNpcs picks them up once it does.
		if (!modelCache.ensureBuilt(npc.getId(), data))
		{
			modelCache.clearSubstituted(npc.getId());
			resetNpc(npc);
			return;
		}

		modelCache.setSubstituted(npc.getId());
		swappedNpcs.put(npc, data);
		if (data.getCategory().resetsPose())
		{
			poseWatched.put(npc, data);
		}
		else
		{
			poseWatched.remove(npc);
		}
		applyRetroSwap(npc, data);
		swapActionAnimation(npc, data);
	}

	/** The retro row for an NPC under the goblin era the config asks for. */
	private RetroNpcData mappingFor(int npcId, String name)
	{
		return RetroNpcMapping.get(npcId, name, config.goblinEra(), config.frostDragons());
	}

	/**
	 * Whether an NPC with this mapping is drawn retro right now: the wrapper attached, no safety
	 * setting stepping in, and its category toggled on.
	 */
	private boolean isSwapLive(RetroNpcData data)
	{
		return wrapper != null && !isSafetyDisabled() && data != null && isCategoryEnabled(data.getCategory(), config);
	}

	/**
	 * The 2005 chathead to draw in dialogue for an NPC id, or null to leave its modern one.
	 * <p>
	 * Only for an NPC whose body is swapped too, so a 2005 head never talks for a modern body - with
	 * no GPU or 117 HD renderer wrapped, a toggle off, or a safety setting stepping in. The heads are
	 * converted 2005 assets for every category, the cache-backed goblins and ghosts included, so the
	 * assets toggle gates them as well. Client thread only: called by the swapper every frame a
	 * dialogue head shows. An NPC a partner plugin claims keeps its modern head, as it keeps its body.
	 */
	private RetroHead chatheadFor(int npcId)
	{
		if (!active || !config.swapChatheads() || !injectionEnabled() || partnerClaims.isClaimed(npcId))
		{
			return null;
		}

		NPCComposition composition = client.getNpcDefinition(npcId);
		RetroNpcData data = mappingFor(npcId, composition == null ? null : composition.getName());
		if (!isSwapLive(data) || !data.hasChathead())
		{
			return null;
		}
		return modelCache.headFor(npcId, data);
	}

	/**
	 * Applies retro animation overrides to the given NPC.
	 *
	 * <p>Geometry is substituted per NPC at draw time by {@link RetroDrawCallbacks}
	 */
	private void applyRetroSwap(NPC npc, RetroNpcData data)
	{
		// Save original animation states before overriding
		originalNpcState.computeIfAbsent(npc.getIndex(), idx -> OriginalNpcState.capture(npc));

		log.debug("INTERCEPTED NPC: name='{}', id={}, index={}, category={}",
			npc.getName(), npc.getId(), npc.getIndex(), data.getCategory());

		// Apply idle animation override from 2005 cache definition. A static idle clears the modern
		// one outright, since it is keyed to a framemap the retro mesh is not rigged to
		if (data.getIdleAnimationId() != -1 || data.hasStaticIdle())
		{
			log.debug("SWAPPING IDLE ANIMATION for NPC '{}': orig={} -> retro={}",
				npc.getName(), npc.getIdlePoseAnimation(), data.getIdleAnimationId());
			npc.setIdlePoseAnimation(data.getIdleAnimationId());
			npc.setPoseAnimation(data.getIdleAnimationId());
			// The frame the old pose was on may not exist in this one
			npc.setPoseAnimationFrame(0);
			npc.setIdleRotateLeft(data.getIdleAnimationId());
			npc.setIdleRotateRight(data.getIdleAnimationId());
		}

		// Apply walking animation override from 2005 cache definition
		if (data.getWalkAnimationId() != -1)
		{
			log.debug("SWAPPING WALK ANIMATION for NPC '{}': orig={} -> retro={}",
				npc.getName(), npc.getWalkAnimation(), data.getWalkAnimationId());
			npc.setWalkAnimation(data.getWalkAnimationId());
			npc.setWalkRotate180(data.getWalkAnimationId());
			npc.setWalkRotateLeft(data.getWalkAnimationId());
			npc.setWalkRotateRight(data.getWalkAnimationId());
			npc.setRunAnimation(data.getWalkAnimationId());
		}
	}

	/**
	 * Resets an NPC back to its original visual state.
	 */
	private void resetNpc(NPC npc)
	{
		deathHolds.remove(npc.getIndex());
		swappedNpcs.remove(npc);
		poseWatched.remove(npc);
		OriginalNpcState state = originalNpcState.remove(npc.getIndex());
		if (state == null)
		{
			return;
		}

		log.debug("Resetting NPC visuals for: {} (ID: {})", npc.getName(), npc.getId());

		// Only animations need restoring - the composition was never modified, and dropping the
		// NPC id from the cache's memo is what reverts its models on the next frame drawn.
		state.restore(npc);
	}

	/**
	 * Checks if a specific NPC category toggle is enabled in config.
	 */
	static boolean isCategoryEnabled(RetroNpcCategory category, RetroNpcConfig config)
	{
		return category != null && category.isEnabled(config);
	}

	/** Whether the converted 2005 assets are on. Categories ask the config themselves; this gates the chatheads. */
	private boolean injectionEnabled()
	{
		return config.useInjectionPipeline();
	}

	/**
	 * Reads the injected asset bundle off the client thread and publishes it back onto it.
	 *
	 * <p>Decompressing the bundle is quick, but it is still disk IO, and startUp must not block on
	 * it - so this is fire-and-forget. Everything downstream treats an absent bundle as "no
	 * injected assets", which is why nothing has to wait for this to finish.
	 */
	private void loadAssetBundle()
	{
		bundleLoad = executor.submit(() ->
		{
			if (!active)
			{
				return;
			}

			RetroAssetBundle bundle;
			try
			{
				RetroRoofMaterials.load();
				RetroArrowSlits.load();
				bundle = assetSource.load();
			}
			catch (IOException ex)
			{
				// A bundle that exists but will not read is worth saying out loud, unlike one that
				// is simply absent - it means a stale or truncated resource, not a build without
				// injected assets
				log.warn("Could not read the retro asset bundle; injected geometry is unavailable", ex);
				return;
			}

			if (bundle.isEmpty())
			{
				log.debug("No retro asset bundle present");
				return;
			}

			clientThread.invoke(() ->
			{
				// A read that finishes after shutDown must not put the bundle back into a cache
				// that was just cleared, nor sweep the scene on behalf of a plugin that is no
				// longer running
				if (!active)
				{
					log.debug("Retro asset bundle finished reading after shutdown; dropping it");
					return;
				}

				modelCache.setBundle(bundle);
				scenerySwapper.setBundle(bundle);
				wallSwapper.setBundle(bundle);

				// The load is off-thread, so NPCs are usually already on screen by the time it
				// lands - and setBundle only drops what was built, it does not rebuild. Without
				// this they stay vanilla until they happen to respawn, which for the guards
				// standing where you log in could be a long time.
				recheckLoadedNpcs();
			});
		});
	}

	/**
	 * Re-evaluates all currently loaded scene NPCs against active configuration toggles.
	 */
	private void recheckLoadedNpcs()
	{
		// Cheap and idempotent, and this runs on every path that could have changed the setting -
		// startup, config change, world change, a landed bundle, and attach
		modelCache.setUseInjectionPipeline(config.useInjectionPipeline());
		modelCache.setGoblinEra(config.goblinEra());
		modelCache.setFrostDragonLook(config.frostDragons());
		modelCache.setIncreaseChickenSize(config.increaseChickenSize());
		smoothing.setEnabled(config.smoothRetroAnimations());

		// Ahead of the login check: the icon is drawn on the login-free paths too, and the same
		// triggers - config, safety, attach - decide these swaps as decide the NPCs
		refreshItemAndScenerySwaps();

		if (client.getGameState() != GameState.LOGGED_IN)
		{
			return;
		}

		forEachNpc(client.getTopLevelWorldView(), this::processNpc);
	}

	/** Every NPC in a world view and in the ones nested in it, such as a boat's. */
	static void forEachNpc(WorldView worldView, Consumer<NPC> action)
	{
		if (worldView == null)
		{
			return;
		}

		for (NPC npc : worldView.npcs())
		{
			if (npc != null)
			{
				action.accept(npc);
			}
		}
		for (WorldEntity entity : worldView.worldEntities())
		{
			forEachNpc(entity.getWorldView(), action);
		}
	}

	/**
	 * Brings the item and scenery swaps in line with config, safety and whether a renderer is
	 * attached. Each swapper does nothing for a state it is already in.
	 */
	private void refreshItemAndScenerySwaps()
	{
		boolean allowed = !isSafetyDisabled();
		boolean shield = config.swapAntiDragonShield() && allowed;
		// Without the wrapper there is no draw to swap the worn shield in at, and nothing to undo
		shieldSwapper.refresh(shield, shield);
		// Likewise the scenery
		scenerySwapper.refresh(allowed && wrapper != null ? wantedScenery(config) : EnumSet.noneOf(RetroScenery.class));
		wallSwapper.refresh(allowed && wrapper != null ? wantedWalls(config) : EnumSet.noneOf(RetroWall.Family.class),
			config.varrockMode() == VarrockMode.ALL);
		publishModels();
	}

	/** The towns whose walls the config asks to see repainted. */
	static Set<RetroWall.Family> wantedWalls(RetroNpcConfig config)
	{
		Set<RetroWall.Family> wanted = EnumSet.noneOf(RetroWall.Family.class);
		if (config.varrockMode() != VarrockMode.MODERN)
		{
			wanted.add(RetroWall.Family.VARROCK);
			wanted.add(RetroWall.Family.VARROCK_POOR);
			wanted.add(RetroWall.Family.VARROCK_ROOF);
			wanted.add(RetroWall.Family.VARROCK_TENT);
		}
		if (config.swapFaladorWalls())
		{
			wanted.add(RetroWall.Family.FALADOR);
		}
		return wanted;
	}

	/**
	 * The scenery the config asks to see as 2005.
	 */
	static Set<RetroScenery> wantedScenery(RetroNpcConfig config)
	{
		Set<RetroScenery> wanted = EnumSet.noneOf(RetroScenery.class);
		if (config.swapMysticalWallCharts())
		{
			wanted.add(RetroScenery.MYSTICAL_WALL_CHART);
		}
		if (config.swapWells())
		{
			wanted.add(RetroScenery.WELL);
		}
		if (config.swapWardrobes())
		{
			wanted.add(RetroScenery.WARDROBE);
			wanted.add(RetroScenery.WARDROBE_OPEN);
			wanted.add(RetroScenery.WARDROBE_OPEN_SKELETON);
		}
		if (config.swapTrees())
		{
			wanted.add(RetroScenery.OAK_TREE);
			wanted.add(RetroScenery.MAGIC_TREE);
		}
		if (config.swapPicnicBenches())
		{
			wanted.add(RetroScenery.PICNIC_BENCH);
		}
		if (config.swapDairyCows())
		{
			wanted.add(RetroScenery.DAIRY_COW);
			wanted.add(RetroScenery.FAIRY_DAIRY_COW);
		}
		if (config.swapStoneCircle())
		{
			wanted.add(RetroScenery.STONE_CIRCLE_HENGE);
			wanted.add(RetroScenery.STONE_CIRCLE_CORNER_HENGE);
			wanted.add(RetroScenery.STONE_CIRCLE_DOLMEN);
			wanted.add(RetroScenery.STONE_CIRCLE_UPPER);
		}
		if (config.varrockMode() != VarrockMode.MODERN)
		{
			wanted.add(RetroScenery.VARROCK_WALL_SHIELD);
			wanted.add(RetroScenery.VARROCK_STANDARD);
			wanted.add(RetroScenery.VARROCK_HANGING_BANNER);
			wanted.add(RetroScenery.VARROCK_HANGING_BANNER_END);
		}
		// Disables the modern KQ legs from appearing when Kalphites are enabled
		if (isCategoryEnabled(RetroNpcCategory.KALPHITES, config))
		{
			wanted.add(RetroScenery.KALPHITE_QUEEN_LEGS);
		}
		return wanted;
	}

	/**
	 * Resets all modified NPCs in the scene back to default visuals upon plugin shutdown.
	 */
	private void resetAllModifiedNpcs()
	{
		for (NPC npc : new ArrayList<>(swappedNpcs.keySet()))
		{
			resetNpc(npc);
		}

		swappedNpcs.clear();
		poseWatched.clear();
		originalNpcState.clear();
		deathHolds.clear();
	}

	/**
	 * Takes over the client's draw callbacks slot by wrapping whichever supported renderer holds it:
	 * the GPU plugin, GPU (experimental), Region Locker GPU, or 117 HD's zone renderer - directly, or
	 * beneath the decorators of Custom NPC Models and Custom Servants.
	 *
	 * <p>Declines for anything else - no renderer at all, an unknown one, a decorator it cannot see
	 * through, or 117 HD's legacy renderer. Which of the plugins stacks on top does not matter: this
	 * one leaves the NPCs its partners claim alone, so each NPC is only ever swapped by one of them.
	 * Must be called on the client thread.
	 */
	private void attach()
	{
		DrawCallbacks current = client.getDrawCallbacks();
		if (RendererChain.contains(current, wrapper))
		{
			return;
		}

		// We are not in the chain anymore; drop the stale reference before deciding whether we can
		// retake the slot
		boolean wasAttached = wrapper != null;
		wrapper = null;

		// Left beneath a partner plugin by an earlier detach, which could not unlink it from under
		// another plugin's decorator. Picking it back up keeps a second one from stacking on top.
		RetroDrawCallbacks buried = RendererChain.find(current, RetroDrawCallbacks.class);
		if (buried != null)
		{
			wrapper = buried;
			declinedHost = null;
			log.debug("Re-adopted retro draw callbacks beneath {}", current.getClass().getName());
		}
		else if (isSupportedHost(current, findGpuPlugin()))
		{
			RetroDrawCallbacks callbacks = new RetroDrawCallbacks(current, this::substitute,
				shieldSwapper::substituteGroundItem, this::isStandInHidden);
			client.setDrawCallbacks(callbacks);
			wrapper = callbacks;
			declinedHost = null;
			log.debug("Attached retro draw callbacks over {}", current.getClass().getName());
		}
		else if (current != null && !current.getClass().getName().equals(declinedHost))
		{
			// Polled every tick while detached, so only said once per renderer
			declinedHost = current.getClass().getName();
			log.debug("Draw callbacks held by unsupported renderer {}; skipping model swap", declinedHost);
		}

		// Only on a real transition - the per-tick guard calls this repeatedly while detached,
		// and re-processing the whole scene every tick would be wasteful
		if (wasAttached == (wrapper == null))
		{
			recheckLoadedNpcs();
			syncInteractHighlight();
		}
	}

	/**
	 * Hands the draw callbacks slot back to the GPU plugin. Must be called on the client thread.
	 */
	private void detach()
	{
		if (wrapper != null && client.getDrawCallbacks() == wrapper)
		{
			// Restore the delegate, never null - nulling the slot would leave the GPU plugin
			// running with no callbacks registered
			client.setDrawCallbacks(wrapper.getDelegate());
			log.debug("Detached retro draw callbacks");
		}
		else if (wrapper != null)
		{
			// Something else holds the slot. If it wrapped our wrapper - a partner plugin does -
			// that decorator stays in its chain, harmless once the cache's memo is cleared (every
			// substitution then falls through to the vanilla model), and the next attach() picks
			// it back up.
			log.debug("Draw callbacks slot no longer ours at detach; leaving it untouched");
		}
		wrapper = null;

		// Nothing is being swapped anymore, so Interact Highlight's own outlines are correct again
		syncInteractHighlight();
	}

	/**
	 * Whether {@code current} is a renderer {@link RetroDrawCallbacks} can substitute models through,
	 * either itself or beneath a partner plugin's decorator.
	 *
	 * <p>117 HD is a Plugin Hub plugin loaded in its own classloader, so it is recognized by class
	 * name alone - there is no compile or runtime dependency on it, and with it absent nothing here
	 * matches. The zone renderer package is allowlisted rather than the legacy one denylisted, so a
	 * renderer 117 HD adds or renames later is declined instead of wrapped blind. Region Locker's
	 * GPU renderer and the Hub's GPU (experimental) are matched by exact class name for the same
	 * reason.
	 */
	static boolean isSupportedHost(DrawCallbacks current, Plugin gpu)
	{
		DrawCallbacks renderer = RendererChain.base(current);
		if (renderer == null)
		{
			return false;
		}
		String name = renderer.getClass().getName();
		return renderer == gpu || isHdZoneRenderer(name) || isRegionLockerRenderer(name)
			|| isGpuExperimentalRenderer(name);
	}

	static boolean isHdZoneRenderer(String className)
	{
		return className.startsWith(HD_ZONE_RENDERER_PACKAGE);
	}

	static boolean isRegionLockerRenderer(String className)
	{
		return REGION_LOCKER_RENDERER_CLASS.equals(className);
	}

	static boolean isGpuExperimentalRenderer(String className)
	{
		return GPU_EXPERIMENTAL_CLASS.equals(className);
	}

	private static boolean isHdPlugin(Plugin plugin)
	{
		return plugin != null && HD_PLUGIN_CLASS.equals(plugin.getClass().getName());
	}

	private static boolean isRegionLockerGpuPlugin(Plugin plugin)
	{
		return plugin != null && REGION_LOCKER_GPU_PLUGIN_CLASS.equals(plugin.getClass().getName());
	}

	private static boolean isGpuExperimentalPlugin(Plugin plugin)
	{
		return plugin != null && isGpuExperimentalRenderer(plugin.getClass().getName());
	}

	private static boolean isCustomPlugin(Plugin plugin)
	{
		return plugin != null && CUSTOM_PLUGIN_CLASS.equals(plugin.getClass().getName());
	}

	private static boolean isServantsPlugin(Plugin plugin)
	{
		return plugin != null && SERVANTS_PLUGIN_CLASS.equals(plugin.getClass().getName());
	}

	/**
	 * Drops what a partner plugin claimed as it stops, rather than relying on it posting an empty set
	 * on the way out, and hands those NPCs back to the retro swap.
	 */
	private void forgetClaims(String source)
	{
		if (partnerClaims.remove(source))
		{
			log.debug("{} stopped; its claimed NPCs are swapped again", source);
			clientThread.invoke(this::recheckLoadedNpcs);
		}
	}

	private Plugin findGpuPlugin()
	{
		if (gpuPlugin == null)
		{
			for (Plugin plugin : pluginManager.getPlugins())
			{
				if (plugin instanceof GpuPlugin)
				{
					gpuPlugin = plugin;
					break;
				}
			}
		}
		return gpuPlugin;
	}

	/**
	 * Takes over Interact Highlight's NPC outlines, or hands them back.
	 *
	 * <p>Only worth doing while geometry is actually being substituted - with no wrapper attached
	 * the vanilla model is what gets drawn, and that plugin's own outline already fits it. Must be
	 * called on the client thread.
	 */
	private void syncInteractHighlight()
	{
		boolean takeOver = shouldTakeOver(
			config.overrideInteractHighlight() && wrapper != null && interactHighlight.isInteractHighlightActive(),
			outlineTakeover, partnerOutlines.isHandshakeDone(), partnerOutlines.isAnyOwning());

		if (takeOver == outlineTakeover)
		{
			return;
		}

		if (takeOver)
		{
			interactHighlight.suppress();
			overlayManager.add(interactHighlightOverlay);
		}
		else
		{
			interactHighlight.restore();
			overlayManager.remove(interactHighlightOverlay);
			outliner.clear();
			sceneryOutliner.clear();
		}

		// Last, so a failure to write config does not leave us recorded as having taken over
		outlineTakeover = takeOver;
		publishOutlines(false);
	}

	/**
	 * Whether to draw the outlines, given whether they are {@code wanted} here at all.
	 *
	 * <p>Only one of this plugin and a partner plugin may: both would turn Interact Highlight's
	 * settings off and stash the other's false as the user's choice. Whichever took them first
	 * keeps them until it lets go, and neither takes them before its handshake, when it cannot yet
	 * know whether the other already has.
	 */
	static boolean shouldTakeOver(boolean wanted, boolean takenOver, boolean handshakeDone, boolean partnerOwning)
	{
		return wanted && handshakeDone && (takenOver || !partnerOwning);
	}

	/**
	 * Tells the partner plugins whether we draw the outlines, and how to pose our NPCs. Posted only
	 * when that changes, unless {@code always}. Must be called on the client thread.
	 */
	private void publishOutlines(boolean always)
	{
		if (!always && postedOutlines != null && postedOutlines == outlineTakeover)
		{
			return;
		}

		postedOutlines = outlineTakeover;
		eventBus.post(ModelSwapProtocol.outlinesMessage(ModelSwapProtocol.SOURCE_RETRO_NPC_SWAPPER,
			outlineTakeover, outlinePoser));
	}

	/**
	 * Tells the partner plugins we have let go of the outlines and the poser, as the plugin stops.
	 * Called after detach() has handed the outlines back, so a partner plugin stashes Interact
	 * Highlight's restored settings rather than our false ones if it takes them over.
	 */
	private void withdrawOutlines()
	{
		postedOutlines = null;
		eventBus.post(ModelSwapProtocol.outlinesMessage(ModelSwapProtocol.SOURCE_RETRO_NPC_SWAPPER, false, null));
		partnerOutlines.reset();
	}

	/**
	 * Finishes the handshake: each partner plugin has answered the sync request by now if it is
	 * running, so deciding whether to take the outlines over can no longer race their answers.
	 */
	private void finishHandshake()
	{
		log.debug("Handshake done; a partner plugin {} the outlines",
			partnerOutlines.isAnyOwning() ? "draws" : "does not draw");
		partnerOutlines.setHandshakeDone();
		restoreStaleStashIfIdle();
		publishOutlines(true);
		syncInteractHighlight();
	}

	private void onPartnerOutlinesChanged()
	{
		// The carrier may still hold a model a partner plugin posed
		outliner.clear();
		restoreStaleStashIfIdle();
		syncInteractHighlight();
	}

	/**
	 * Whether a stash left by a session that died while suppressing can be put back: not while this
	 * plugin or a partner has the outlines, when the suppression is live and a restore would undo it
	 * - and look to the partner like the user re-enabling Interact Highlight's outlines.
	 */
	static boolean shouldRestoreStaleStash(boolean takenOver, boolean partnerOwning)
	{
		return !takenOver && !partnerOwning;
	}

	/**
	 * Puts a stale stash back once the handshake says nobody has the outlines, ahead of the sync
	 * that decides whether to suppress again. Must be called on the client thread.
	 */
	private void restoreStaleStashIfIdle()
	{
		if (partnerOutlines.isHandshakeDone() && shouldRestoreStaleStash(outlineTakeover, partnerOutlines.isAnyOwning()))
		{
			interactHighlight.restoreStaleStash();
		}
	}

	/**
	 * Tells the capture consumers how to pose our NPCs and players and find our scenery stand-ins.
	 * The providers read live state, so this is posted once at startup and on request; it is posted
	 * again when the scenery swaps are refreshed because 2DScape rescans the stand-ins on each.
	 */
	private void publishModels()
	{
		eventBus.post(ModelSwapProtocol.modelsMessage(ModelSwapProtocol.SOURCE_RETRO_NPC_SWAPPER,
			outlinePoser, playerModel, sceneryStandIns, sceneryModel));
	}

	/** Tells the capture consumers the providers are gone, as the plugin stops. */
	private void withdrawModels()
	{
		eventBus.post(ModelSwapProtocol.modelsMessage(ModelSwapProtocol.SOURCE_RETRO_NPC_SWAPPER,
			null, null, null, null));
	}

	/**
	 * Supplies retro geometry for a temporary entity being drawn, or null to let the vanilla model
	 * through.
	 *
	 * <p>Runs per entity per frame, so it does map lookups only - eligibility is decided ahead of
	 * time ({@link #processNpc} for NPCs, the swappers for the rest) and the geometry is built then.
	 */
	private Model substitute(Renderable renderable, Model vanilla)
	{
		// The posed models are shared and only valid until the next applyTransformations call. They
		// are handed straight to the delegate and uploaded before anything else can run, which is
		// what makes that safe here.
		//
		// A claimed NPC is let through untouched even before the recheck the claim triggered has
		// cleared it from the memo, so the partner plugin claiming it wins whichever is stacked on top.
		if (renderable instanceof NPC)
		{
			NPC npc = (NPC) renderable;
			if (partnerClaims.isClaimed(npc.getId()))
			{
				return null;
			}
			return modelCache.pose(npc);
		}
		if (renderable instanceof Player)
		{
			return shieldSwapper.substitute((Player) renderable, vanilla);
		}
		if (renderable instanceof TileItem)
		{
			return shieldSwapper.substituteGroundItem(renderable, vanilla);
		}
		// Walls first: switched on, they are most of what is drawn
		Model wall = wallSwapper.substitute(vanilla);
		return wall != null ? wall : scenerySwapper.substitute(vanilla);
	}

	/** Whether a scenery or wall stand-in sits where the renderer hides scenery this frame. */
	private boolean isStandInHidden(Scene scene, GameObject gameObject, Model model, RetroDrawCallbacks.SceneLevels levels)
	{
		return wallSwapper.isHidden(scene, gameObject, model, levels)
			|| scenerySwapper.isHidden(scene, gameObject, model, levels);
	}
}
