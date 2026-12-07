package com.retronpcswapper;

import com.google.gson.Gson;
import com.google.inject.Guice;
import com.retronpcswapper.chathead.ChatheadOverlay;
import com.retronpcswapper.chathead.ChatheadSwapper;
import com.retronpcswapper.compatibility.InteractHighlightCompat;
import com.retronpcswapper.compatibility.InteractTargetTracker;
import com.retronpcswapper.compatibility.PartnerClaims;
import com.retronpcswapper.compatibility.PartnerOutlines;
import com.retronpcswapper.compatibility.RetroInteractHighlightOverlay;
import com.retronpcswapper.compatibility.RetroNpcOutliner;
import com.retronpcswapper.compatibility.RetroSceneryOutliner;
import java.util.ArrayDeque;
import java.util.Queue;
import java.util.concurrent.ScheduledExecutorService;
import net.runelite.api.Client;
import net.runelite.api.NPC;
import net.runelite.api.events.AnimationChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.NpcSpawned;
import net.runelite.api.gameval.AnimationID;
import net.runelite.api.gameval.NpcID;
import net.runelite.api.hooks.DrawCallbacks;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.callback.RenderCallbackManager;
import net.runelite.client.chat.ChatMessageManager;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.EventBus;
import net.runelite.client.plugins.PluginManager;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.http.api.RuneLiteAPI;
import org.junit.Before;
import org.junit.Test;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Which action animations the plugin swaps on a substituted NPC, and when. */
public class RetroActionAnimationTest
{
	private static final int MUMMY = NpcID.NTK_MUMMY_1;

	private final Client client = mock(Client.class);
	private final ClientThread clientThread = mock(ClientThread.class);
	private final RetroNpcConfig config = mock(RetroNpcConfig.class);
	private final RetroModelCache modelCache = mock(RetroModelCache.class);
	private final RetroNpcSwapperPlugin plugin = new RetroNpcSwapperPlugin();
	private final Queue<Runnable> clientTasks = new ArrayDeque<>();

	@Before
	public void setUp() throws Exception
	{
		Guice.createInjector(binder ->
		{
			binder.bind(Client.class).toInstance(client);
			binder.bind(ClientThread.class).toInstance(clientThread);
			binder.bind(RetroNpcConfig.class).toInstance(config);
			binder.bind(ConfigManager.class).toInstance(mock(ConfigManager.class));
			binder.bind(Gson.class).toInstance(RuneLiteAPI.GSON);
			binder.bind(PluginManager.class).toInstance(mock(PluginManager.class));
			binder.bind(RetroModelCache.class).toInstance(modelCache);
			binder.bind(ScheduledExecutorService.class).toInstance(mock(ScheduledExecutorService.class));
			binder.bind(OverlayManager.class).toInstance(mock(OverlayManager.class));
			binder.bind(InteractHighlightCompat.class).toInstance(mock(InteractHighlightCompat.class));
			binder.bind(RetroInteractHighlightOverlay.class).toInstance(mock(RetroInteractHighlightOverlay.class));
			binder.bind(InteractTargetTracker.class).toInstance(mock(InteractTargetTracker.class));
			binder.bind(RetroNpcOutliner.class).toInstance(mock(RetroNpcOutliner.class));
			binder.bind(EventBus.class).toInstance(mock(EventBus.class));
			binder.bind(PartnerOutlines.class).toInstance(mock(PartnerOutlines.class));
			binder.bind(RetroSceneryOutliner.class).toInstance(mock(RetroSceneryOutliner.class));
			binder.bind(RetroShieldSwapper.class).toInstance(mock(RetroShieldSwapper.class));
			binder.bind(RetroScenerySwapper.class).toInstance(mock(RetroScenerySwapper.class));
			binder.bind(RenderCallbackManager.class).toInstance(mock(RenderCallbackManager.class));
			binder.bind(ChatheadSwapper.class).toInstance(mock(ChatheadSwapper.class));
			binder.bind(ChatheadOverlay.class).toInstance(mock(ChatheadOverlay.class));
			binder.bind(PartnerClaims.class).toInstance(mock(PartnerClaims.class));
			binder.bind(ChatMessageManager.class).toInstance(mock(ChatMessageManager.class));
		}).injectMembers(plugin);
		doAnswer(call ->
		{
			clientTasks.add(call.getArgument(0));
			return null;
		})
			.when(clientThread).invoke(any(Runnable.class));
		when(config.swapMummies()).thenReturn(true);
		plugin.startUp();
		drainClientTasks();
	}

	private void drainClientTasks()
	{
		while (!clientTasks.isEmpty())
		{
			clientTasks.remove().run();
		}
	}

	private static NPC mummyPlaying(int animation)
	{
		NPC npc = mock(NPC.class);
		when(npc.getId()).thenReturn(MUMMY);
		when(npc.getName()).thenReturn("Mummy");
		when(npc.getAnimation()).thenReturn(animation);
		return npc;
	}

	private void animationChanged(NPC npc)
	{
		AnimationChanged event = new AnimationChanged();
		event.setActor(npc);
		plugin.onAnimationChanged(event);
	}

	/** A mummy spawns already climbing out, before anything has marked it substituted. */
	@Test
	public void testAnActionAlreadyPlayingIsSwappedWhenTheSwapGoesLive()
	{
		when(client.getDrawCallbacks()).thenReturn(new RetroDrawCallbacks(mock(DrawCallbacks.class),
			(renderable, model) -> null, (renderable, model) -> null, (scene, object, model, levels) -> false));
		plugin.onGameTick(new GameTick());
		drainClientTasks();
		when(modelCache.ensureBuilt(eq(MUMMY), any())).thenReturn(true);

		NPC attacking = mummyPlaying(AnimationID.MUMMY_UPDATE_SWORD_ATTACK);
		plugin.onNpcSpawned(new NpcSpawned(attacking));
		verify(attacking).setAnimation(AnimationID.DESERTTREASURE_MUMMY_ATTACK);

		NPC emerging = mummyPlaying(AnimationID.MUMMY_UPDATE_EMERGE_NORTH);
		plugin.onNpcSpawned(new NpcSpawned(emerging));
		verify(emerging).setAnimation(AnimationID.DESERTTREASURE_MUMMY_READY);

		NPC idle = mummyPlaying(-1);
		plugin.onNpcSpawned(new NpcSpawned(idle));
		verify(idle, never()).setAnimation(anyInt());
	}

	/** The live cache has no 2006 emerge, so a cache-drawn mummy stands instead. */
	@Test
	public void testAnEmergeTheCacheCannotPlayFallsToTheStance()
	{
		when(modelCache.isSubstituted(MUMMY)).thenReturn(true);

		for (int emerge : RetroNpcMapping.MUMMY_MODERN_EMERGES)
		{
			NPC npc = mummyPlaying(emerge);
			animationChanged(npc);
			verify(npc).setAnimation(AnimationID.DESERTTREASURE_MUMMY_READY);
		}
	}

	/** The bundle holds the 2006 frames under the modern id, so the id is left to play. */
	@Test
	public void testAnEmergeTheBundleDrawsIsLeftPlaying()
	{
		when(modelCache.isSubstituted(MUMMY)).thenReturn(true);
		when(modelCache.injectsClip(eq(MUMMY), anyInt(), eq(AnimationID.DESERTTREASURE_MUMMY_READY)))
			.thenReturn(true);

		NPC emerging = mummyPlaying(AnimationID.MUMMY_UPDATE_EMERGE_NORTH);
		animationChanged(emerging);
		verify(emerging, never()).setAnimation(anyInt());

		// Its combat clips are still swapped: only a modern-only animation waits on the bundle
		NPC attacking = mummyPlaying(AnimationID.MUMMY_UPDATE_SWORD_ATTACK);
		animationChanged(attacking);
		verify(attacking).setAnimation(AnimationID.DESERTTREASURE_MUMMY_ATTACK);
	}

	/** An NPC whose model was never substituted keeps its modern animations. */
	@Test
	public void testAnUnsubstitutedNpcIsLeftAlone()
	{
		NPC npc = mummyPlaying(AnimationID.MUMMY_UPDATE_SWORD_ATTACK);
		animationChanged(npc);
		verify(npc, never()).setAnimation(anyInt());
	}
}
