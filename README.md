# Tab Wheel

Hold a key or mouse button, flick toward a side-panel tab on a radial wheel, let go: that tab opens.
The wheel shows at the pointer or over the minimap. A quick tap jumps back to the tab you had open before.
Choose which tabs are on the wheel and their order in the plugin's side panel.

## How to use

- **Hold** the shortcut (default: the Back side mouse button). After a moment the wheel appears.
- **Flick** toward a tab and **let go** to open it. A fast flick works even before the wheel shows.
- Pick the tab that is **already open** to close the side panel.
- **Tap** the shortcut without moving to switch to the tab you were on before (like Alt+Tab, over all tabs,
  including ones opened with their own keys).
- Let go in the middle after a longer hold to do nothing.
- Tabs the game hides right now (cutscenes, minigames, Tutorial Island) are greyed and never pressed.

## Settings

- **Shortcut key**: any key, with or without modifiers. Plain letter keys only work while chat is not taking your
  typing (Key Remapping on); F-keys and Ctrl/Alt combinations always work.
- **Mouse button**: None, Middle, Back (side) or Forward (side).
- **Block unused side buttons**: swallows the other side button so it never reaches the game as a click.
- **Placement**: at the pointer, or drawn over the minimap (you still flick from the pointer).
- **Hide tab buttons**: hides the game's tab buttons (fixed layout: only the icons can be hidden).
- **Wheel size**, **Opacity**, **Highlight colour**.
- **Show side-panel button**: open the Tab Wheel panel to tick tabs on or off. Reorder them by dragging a row to the
  orange line or by using the up and down buttons. Press Escape or release outside the list to cancel a drag.
  The live wheel preview below **Copy bug report** shows the order as you edit and briefly highlights the tab you moved.
- **Tabs on the wheel**: one tick box per tab, the same choice as the side panel's tick boxes (they stay in step).
  A tab ticked back on keeps its old place. The order itself is set in the side panel.

### Chat buttons

Turn on **Fold chat buttons** to add a small button at the bottom left of the chatbox. Click it to hide or bring
back the chat filters and Report button. Tab Wheel remembers whether the row was folded.

### Side mouse buttons

RuneLite's **Block extra mouse buttons** setting (on by default) stops side buttons before any plugin sees them.
To use a side button, switch it off in RuneLite's settings. Tab Wheel then blocks the unused side button itself
(see "Block unused side buttons"), so nothing reaches the game as a click. The plugin reminds you once per login
if a side button is chosen while the block is still on.

## How it works

Tabs are opened and closed exactly the way a click on the tab button does it: the tab button's own action is run,
one action per release of the shortcut. Nothing is clicked or moved for you, and no menu entries are added.

## Credits

Ideas and patterns borrowed from these Plugin Hub plugins:
[Mouse Tab Switcher](https://github.com/JD-Michelena/MouseTabSwitcher) (JD-Michelena) for opening tabs through the tab button's own
action and the per-layout widget ids, [Ring Menu](https://github.com/mepatrick73/ring-menu-plugin) (mepatrick73) for the radial
overlay and the "don't eat keys while typing" key listener, Custom Game Tabs (FrederickCampbell) for hiding tab
buttons, and [Emote Wheel](https://github.com/Zezi-cmd/emote-wheel) (Zezi-cmd).

## Licence

BSD 2-Clause, see [LICENSE](LICENSE).
