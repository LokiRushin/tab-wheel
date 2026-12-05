package com.tabwheel;

import static org.junit.Assert.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import net.runelite.client.config.ConfigManager;
import org.junit.Before;
import org.junit.Test;

public class TabWheelPanelTest
{
	private ConfigManager cm;
	private TabWheelPanel panel;

	@Before
	public void setUp()
	{
		cm = mock(ConfigManager.class);
		panel = new TabWheelPanel(cm, t -> null);
		panel.reload(WheelOrder.DEFAULT);
	}

	@Test
	public void toggleWritesOrder()
	{
		panel.toggle(Tab.INVENTORY);
		verify(cm).setConfiguration("tabwheel", "order", WheelOrder.DEFAULT.replace("inventory", "-inventory"));
		assertEquals(new WheelOrder.Entry(Tab.INVENTORY, false), panel.entries().get(3));
	}

	@Test
	public void moveUpAtTopIsNoop()
	{
		panel.moveUp(Tab.COMBAT);
		verify(cm, never()).setConfiguration(anyString(), anyString(), anyString());
		assertEquals(Tab.COMBAT, panel.entries().get(0).tab);
	}

	@Test
	public void moveDownAtBottomIsNoop()
	{
		panel.moveDown(Tab.MUSIC);
		verify(cm, never()).setConfiguration(anyString(), anyString(), anyString());
	}

	@Test
	public void moveDownSwaps()
	{
		panel.moveDown(Tab.COMBAT);
		assertEquals(Tab.SKILLS, panel.entries().get(0).tab);
		assertEquals(Tab.COMBAT, panel.entries().get(1).tab);
		verify(cm).setConfiguration("tabwheel", "order", WheelOrder.DEFAULT.replace("combat,skills", "skills,combat"));
	}

	@Test
	public void moveUpSwaps()
	{
		panel.moveUp(Tab.MUSIC);
		assertEquals(Tab.MUSIC, panel.entries().get(12).tab);
		assertEquals(Tab.EMOTES, panel.entries().get(13).tab);
	}

	@Test
	public void resetRestoresDefault()
	{
		panel.reload("music,-combat");
		panel.reset();
		verify(cm).setConfiguration("tabwheel", "order", WheelOrder.DEFAULT);
		assertEquals(WheelOrder.parse(null), panel.entries());
	}

	@Test
	public void reloadReflectsExternalChange()
	{
		String s = "combat,skills,quests,clan,account,friends,logout,settings,emotes,music,-inventory,-equipment,-prayer,-magic";
		panel.reload(s);
		assertEquals(WheelOrder.parse(s), panel.entries());
		verify(cm, never()).setConfiguration(anyString(), anyString(), anyString());
	}
}
