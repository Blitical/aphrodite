package dev.blitical.aphrodite.event.lifecycle;

/// **Why a screen closed**, as told by [ScreenCloseEvent#reason()].
public enum CloseReason {
    /// The player closed it themselves, like with Escape.
    PLAYER,
    /// The screen closed itself, with `close()`.
    SCREEN,
    /// Another plugin closed the window.
    PLUGIN,
    /// Another window opened over it.
    OPENED_OTHER,
    /// The player left the server.
    DISCONNECT,
    /// The player died.
    DEATH,
    /// The player teleported away.
    TELEPORT,
    /// The window can't be used anymore, like when the block behind it was unloaded.
    UNUSABLE,
    /// Aphrodite, or the plugin running it, shut down.
    SHUTDOWN,
    /// Paper gave no reason.
    UNKNOWN
}
