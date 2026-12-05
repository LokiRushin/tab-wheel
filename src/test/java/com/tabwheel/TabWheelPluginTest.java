package com.tabwheel;

import net.runelite.client.RuneLite;
import net.runelite.client.externalplugins.ExternalPluginManager;

/** Starts a RuneLite client with the plugin loaded (example-plugin template; not a unit test). */
public class TabWheelPluginTest
{
	public static void main(String[] args) throws Exception
	{
		ExternalPluginManager.loadBuiltin(TabWheelPlugin.class);
		RuneLite.main(args);
	}
}
