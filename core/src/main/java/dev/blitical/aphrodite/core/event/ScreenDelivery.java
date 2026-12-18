package dev.blitical.aphrodite.core.event;

import dev.blitical.aphrodite.event.Delivery;
import dev.blitical.aphrodite.event.Target;
import dev.blitical.aphrodite.inventory.LiveSlot;
import dev.blitical.aphrodite.layout.Position;
import java.util.Objects;
import java.util.Optional;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

record ScreenDelivery(@NotNull Player viewer, @Nullable Target aim, boolean late, @Nullable LiveSlot live,
        @Nullable Position at) implements Delivery {

    ScreenDelivery {
        Objects.requireNonNull(viewer, "viewer");
    }

    @Override
    public @NotNull Optional<Target> target() {
        return Optional.ofNullable(aim);
    }

    @Override
    public @NotNull Optional<Position> cell() {
        return Optional.ofNullable(at);
    }

    @Override
    public @NotNull Delivery atCell(@NotNull Position cell) {
        return new ScreenDelivery(viewer, aim, late, live, Objects.requireNonNull(cell, "cell"));
    }

    @Override
    public @NotNull Optional<LiveSlot> slot() {
        return Optional.ofNullable(live);
    }
}
