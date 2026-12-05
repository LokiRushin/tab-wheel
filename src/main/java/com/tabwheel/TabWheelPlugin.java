package com.tabwheel;

import com.google.inject.Provides;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;
import javax.inject.Inject;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.events.BeforeRender;
import net.runelite.api.events.ClientTick;
import net.runelite.api.events.FocusChanged;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.widgets.Widget;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.chat.ChatMessageManager;
import net.runelite.client.chat.QueuedMessage;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.config.RuneLiteConfig;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.game.SpriteManager;
import net.runelite.client.input.KeyManager;
import net.runelite.client.input.MouseManager;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.overlay.OverlayManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@PluginDescriptor(
	name = "Tab Wheel",
	description = "Hold a key or mouse button and flick to switch side-panel tabs",
	tags = {"tab", "wheel", "radial", "hotkey", "mouse", "interface"}
)
public class TabWheelPlugin extends Plugin
{
	private static final Logger log = LoggerFactory.getLogger(TabWheelPlugin.class);

	static final String SIDE_BUTTON_HINT =
		"Tab Wheel: to use a side mouse button, switch off \"Block extra mouse buttons\" in RuneLite's settings.";

	@Inject
	private Client client;

	@Inject
	private ClientThread clientThread;

	@Inject
	private TabWheelConfig config;

	@Inject
	private RuneLiteConfig runeLiteConfig;

	@Inject
	private MouseManager mouseManager;

	@Inject
	private KeyManager keyManager;

	@Inject
	private OverlayManager overlayManager;

	@Inject
	private SpriteManager spriteManager;

	@Inject
	private ChatMessageManager chatMessageManager;

	GameTabs gameTabs;
	WheelController controller;
	WheelInput input;
	TabHider hider;
	private WheelOverlay overlay;
	private volatile boolean running;
	private boolean hintShown;
	/** sprite id -> trimmed sprite; client thread only. */
	private final Map<Integer, BufferedImage> sprites = new HashMap<>();

	@Override
	protected void startUp()
	{
		gameTabs = new GameTabs(client);
		controller = new WheelController(client, clientThread, config, gameTabs, new TabHistory(), System::currentTimeMillis);
		input = new WheelInput(controller);
		hider = new TabHider(gameTabs);
		overlay = new WheelOverlay(controller, config, this::icon, FontManager::getRunescapeBoldFont);
		hintShown = false;
		running = true;
		mouseManager.registerMouseListener(input);
		keyManager.registerKeyListener(input);
		overlayManager.add(overlay);
		log.info("Tab Wheel started");
	}

	@Override
	protected void shutDown()
	{
		running = false;
		mouseManager.unregisterMouseListener(input);
		keyManager.unregisterKeyListener(input);
		overlayManager.remove(overlay);
		input.cancel();
		controller.cancel();
		clientThread.invoke(this::teardown);
	}

	/** Drops any hold and shows the tab buttons again (client thread). */
	void teardown()
	{
		input.cancel();
		controller.cancel();
		hider.restore();
		sprites.clear();
	}

	@Subscribe
	public void onClientTick(ClientTick e)
	{
		if (running)
		{
			controller.onClientTick();
		}
	}

	@Subscribe
	public void onBeforeRender(BeforeRender e)
	{
		if (running)
		{
			hider.apply(config.hideTabButtons());
			controller.setHiddenByUs(hider.hidden());
		}
	}

	@Subscribe
	public void onFocusChanged(FocusChanged e)
	{
		if (!e.isFocused())
		{
			input.cancel();
			controller.cancel();
		}
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged e)
	{
		GameState s = e.getGameState();
		if (s != GameState.LOGGED_IN)
		{
			input.cancel();
			controller.cancel();
			if (s == GameState.LOGIN_SCREEN || s == GameState.HOPPING)
			{
				hintShown = false;
			}
			return;
		}
		sideButtonHint();
	}

	@Subscribe
	public void onConfigChanged(ConfigChanged e)
	{
		if (TabWheelConfig.GROUP.equals(e.getGroup()))
		{
			controller.reload();
			if ("mouseButton".equals(e.getKey()))
			{
				input.cancel();
				controller.cancel();
				hintShown = false;
				clientThread.invoke(this::sideButtonHint);
			}
			else if ("shortcutKey".equals(e.getKey()))
			{
				input.cancel();
				controller.cancel();
			}
		}
		else if (RuneLiteConfig.GROUP_NAME.equals(e.getGroup()) && "blockExtraMouseButtons".equals(e.getKey()))
		{
			hintShown = false;
			clientThread.invoke(this::sideButtonHint);
		}
	}

	/** Once per login: a side button is the shortcut but RuneLite blocks side buttons before plugins see them. */
	private void sideButtonHint()
	{
		if (hintShown || !running || client.getGameState() != GameState.LOGGED_IN)
		{
			return;
		}
		MouseButton b = config.mouseButton();
		if ((b == MouseButton.BACK || b == MouseButton.FORWARD) && runeLiteConfig.blockExtraMouseButtons())
		{
			hintShown = true;
			chatMessageManager.queue(QueuedMessage.builder()
				.type(ChatMessageType.CONSOLE)
				.runeLiteFormattedMessage(SIDE_BUTTON_HINT)
				.build());
			log.debug("Tab Wheel: side-button hint shown");
		}
	}

	/** The game's own icon for a tab in the current layout (client thread), cached per sprite. */
	private BufferedImage icon(Tab t)
	{
		Widget w = gameTabs.icon(t);
		int id = w == null ? -1 : w.getSpriteId();
		if (id <= 0)
		{
			return null;
		}
		BufferedImage b = sprites.get(id);
		if (b == null)
		{
			BufferedImage raw = spriteManager.getSprite(id, 0);
			if (raw == null)
			{
				return null; // not loaded yet: try again next frame
			}
			b = WheelPainter.trim(raw);
			sprites.put(id, b);
		}
		return b;
	}

	@Provides
	TabWheelConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(TabWheelConfig.class);
	}
}
