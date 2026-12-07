# Tab Wheel drag-to-reorder

Rows can be dragged from their label, icon, or open space. The panel shows a move cursor and an orange insertion line. Escape and releases outside the visible list cancel the drag. The keyboard-accessible arrows and drag drops share the existing order-setting path. Moving a row preserves its tick state, and dropping it in place writes nothing.

Added unit tests for order movement and headless Swing tests for the marker, cursor, config writes, cancellation, and checkbox and arrow behavior. Updated the README.

The requested offline Gradle command stopped before compiling because the sandbox blocks the socket Gradle uses for cache locking. Compiled for Java 11 with the specified JDK and cached dependencies, ran all 112 JUnit tests headlessly, and built `build/libs/tab-wheel-1.0.0.jar` with the JDK's `jar` tool. `git diff --check` passed.

The worktree's Git metadata is read-only in the sandbox. The commit was made on `feat/drag-order` in a local copy with the repository identity and requested trailer, and is available in `build/feat-drag-order.bundle`.

## Fold chat buttons

Added an opt-in setting under **Chat buttons**. A small button at the lower left folds the native chat filters and Report, and the plugin remembers that choice. The open row uses the gaps between filters to make room for the fold button wherever the row fills the chatbox width. Disabling the setting or stopping the plugin restores the current widgets it changed.

Mock-widget and plugin lifecycle tests cover fixed and both resizable layouts, rebuilding and relogging, the saved setting, restoration, and mouse events inside and outside the button. The requested offline Gradle command stopped during cache-lock initialization because the sandbox blocks socket creation. Compiled for Java 11 with the requested JDK and cached dependencies, ran all 123 JUnit tests headlessly, and built `build/libs/tab-wheel-1.0.0.jar`.

Committed on `feat/drag-order` in a local copy after the drag-to-reorder commit. Both commits are in `build/feat-drag-order-chat-fold.bundle` because the linked worktree's Git metadata is read-only. No changes were pushed and no RuneLite session was started.
