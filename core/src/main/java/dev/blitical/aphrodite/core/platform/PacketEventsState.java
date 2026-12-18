package dev.blitical.aphrodite.core.platform;

import dev.blitical.aphrodite.core.AphroditeBuildConstants;
import java.util.Objects;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// What Aphrodite found out about PacketEvents.
///
/// @param version the installed version, or null if it is unknown
public record PacketEventsState(@NotNull PacketEventsStatus status, @Nullable String version) {

    public PacketEventsState {
        Objects.requireNonNull(status, "status");
    }

    public boolean isUsable() {
        return status == PacketEventsStatus.ENABLED;
    }

    /// A short explanation, like `Unsupported Version (v2.11.2, needs v2.14.0+)`.
    public @NotNull String describe() {
        String required = "v" + AphroditeBuildConstants.PACKETEVENTS_VERSION + "+";
        return switch (status) {
            case ENABLED -> "Enabled" + (version == null ? "" : " (v" + version + ")");
            case NOT_DETECTED -> "Not Detected";
            case NOT_ENABLED -> "Installed, Not Enabled";
            case UNSUPPORTED_VERSION -> "Unsupported Version (" + (version == null ? "" : "v" + version + ", ")
                    + "needs " + required + ")";
            case UNSUPPORTED_SERVER -> "Unsupported Server Version" + (version == null ? "" : " (v" + version + ")");
        };
    }
}
