package com.tabwheel;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import net.runelite.api.GameState;
import org.junit.Test;

public class BugReportTest
{
	private static final TabWheelConfig DEFAULTS = new TabWheelConfig() {};

	private static BugReport.Environment env()
	{
		return new BugReport.Environment("1.13.9", "Linux 7.3", "17.0.21", "resizable modern", false,
			1920, 1080, GameState.LOGGED_IN, false, true, true, "folded");
	}

	@Test
	public void reportedVersionIsTheBuildVersion() throws Exception
	{
		// gradle runs tests from the project directory
		String gradle = new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("build.gradle")),
			java.nio.charset.StandardCharsets.UTF_8);
		java.util.regex.Matcher m = java.util.regex.Pattern.compile("(?m)^version\\s*=\\s*'([^']+)'").matcher(gradle);
		assertTrue("build.gradle has a version line", m.find());
		assertEquals(m.group(1), TabWheelPlugin.VERSION);
	}

	@Test
	public void reportCarriesTheDiagnosticsAndNothingElse()
	{
		String r = BugReport.build(env(), DEFAULTS, Arrays.asList("Tab Wheel", "Compact Orbs", "GPU", "Bank Tags", "Key Remapping"),
			new int[]{6, 7}, Collections.singletonList(ReportHistory.Event.RELEASE_LOST));
		assertTrue(r.startsWith("Tab Wheel bug report\n"));
		assertTrue(r.contains("AWT side button presses seen=[6, 7]"));
		assertTrue(r.contains("RuneLite blockExtraMouseButtons=false"));
		assertTrue(r.contains("Chat fold state=folded"));
		assertTrue(r.contains("Relevant enabled plugins=Compact Orbs, Key Remapping"));
		assertTrue(r.contains("GPU=on"));
		assertFalse(r.contains("Bank Tags"));
		assertTrue(r.contains("- Mouse release lost; wheel closed"));
		assertTrue(r.split("\n").length < 60);
	}

	@Test
	public void controlCharactersCannotAddLines()
	{
		String r = BugReport.build(env(), DEFAULTS, Collections.singletonList("Evil\nOrbs"), new int[0], Collections.emptyList());
		assertTrue(r.contains("Evil Orbs"));
		assertTrue(r.contains("AWT side button presses seen=none"));
	}

	@Test
	public void historyKeepsOnlyTheNewestTwenty()
	{
		ReportHistory h = new ReportHistory();
		for (int i = 0; i < 25; i++)
		{
			h.record(i < 5 ? ReportHistory.Event.NO_TAB : ReportHistory.Event.TAB_UNAVAILABLE);
		}
		List<ReportHistory.Event> s = h.snapshot();
		assertEquals(ReportHistory.CAPACITY, s.size());
		assertFalse(new ArrayList<>(s).contains(ReportHistory.Event.NO_TAB));
	}
}
