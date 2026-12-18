package dev.blitical.aphrodite.core.platform;

/// Whether Aphrodite can use PacketEvents right now.
public enum PacketEventsStatus {
    ENABLED,
    NOT_DETECTED,
    NOT_ENABLED,
    UNSUPPORTED_VERSION,
    UNSUPPORTED_SERVER
}
