# Tab Wheel drag-to-reorder

Rows can be dragged from their label, icon, or open space. The panel shows a move cursor and an orange insertion line. Escape and releases outside the visible list cancel the drag. The keyboard-accessible arrows and drag drops share the existing order-setting path. Moving a row preserves its tick state, and dropping it in place writes nothing.

Added unit tests for order movement and headless Swing tests for the marker, cursor, config writes, cancellation, and checkbox and arrow behavior. Updated the README.

The requested offline Gradle command stopped before compiling because the sandbox blocks the socket Gradle uses for cache locking. Compiled for Java 11 with the specified JDK and cached dependencies, ran all 112 JUnit tests headlessly, and built `build/libs/tab-wheel-1.0.0.jar` with the JDK's `jar` tool. `git diff --check` passed.

The worktree's Git metadata is read-only in the sandbox. The commit was made on `feat/drag-order` in a local copy with the repository identity and requested trailer, and is available in `build/feat-drag-order.bundle`.
