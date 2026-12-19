package dev.blitical.aphrodite.core.inventory;

import dev.blitical.aphrodite.core.event.EventInterest;
import dev.blitical.aphrodite.core.flow.ScreenStarters;
import dev.blitical.aphrodite.core.inventory.input.PendingInputs;
import dev.blitical.aphrodite.core.inventory.window.MapIds;
import dev.blitical.aphrodite.core.packet.PacketFeatures;
import dev.blitical.aphrodite.reactive.Reactive;
import java.util.Objects;
import java.util.function.LongSupplier;
import java.util.logging.Logger;
import org.jetbrains.annotations.NotNull;

/// Everything a session needs to open itself, **and the screens it pushes**.
///
/// @param clock elapsed render ticks
record SessionEnvironment(@NotNull Reactive reactive, @NotNull EventInterest interest, @NotNull PacketFeatures packets,
        @NotNull LongSupplier clock, @NotNull ScreenGuard<InventorySession> guard, @NotNull SessionIndex index,
        @NotNull PendingInputs inputs, @NotNull MapIds mapIds, @NotNull ScreenStarters starters,
        @NotNull Logger logger) {

    SessionEnvironment {
        Objects.requireNonNull(reactive, "reactive");
        Objects.requireNonNull(interest, "interest");
        Objects.requireNonNull(packets, "packets");
        Objects.requireNonNull(clock, "clock");
        Objects.requireNonNull(guard, "guard");
        Objects.requireNonNull(index, "index");
        Objects.requireNonNull(inputs, "inputs");
        Objects.requireNonNull(mapIds, "mapIds");
        Objects.requireNonNull(starters, "starters");
        Objects.requireNonNull(logger, "logger");
    }
}
