package dev.blitical.aphrodite.core.inventory;

import dev.blitical.aphrodite.event.Target;
import dev.blitical.aphrodite.inventory.click.InventoryDrag;
import java.util.Objects;
import java.util.Set;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.DragType;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// An [InventoryDrag] for one slot, built from a Bukkit drag before routing.
final class Drag implements InventoryDrag {

    private final @NotNull Player viewer;
    private final @NotNull Target target;
    private final int rawSlot;
    private final @NotNull Set<Integer> rawSlots;
    private final @NotNull DragType type;
    private final @Nullable ItemStack placed;
    private final @Nullable ItemStack cursor;
    private final boolean denied;

    Drag(@NotNull Player viewer, @NotNull Target target, int rawSlot, @NotNull Set<Integer> rawSlots,
            @NotNull DragType type, @Nullable ItemStack placed, @Nullable ItemStack cursor, boolean denied) {
        this.viewer = Objects.requireNonNull(viewer, "viewer");
        this.target = Objects.requireNonNull(target, "target");
        this.rawSlot = rawSlot;
        this.rawSlots = Set.copyOf(rawSlots);
        this.type = Objects.requireNonNull(type, "type");
        this.placed = copyOf(placed);
        this.cursor = copyOf(cursor);
        this.denied = denied;
    }

    @Override
    public @NotNull Player viewer() {
        return viewer;
    }

    @Override
    public @NotNull Target target() {
        return target;
    }

    @Override
    public int rawSlot() {
        return rawSlot;
    }

    @Override
    public @NotNull Set<Integer> rawSlots() {
        return rawSlots;
    }

    @Override
    public @NotNull DragType type() {
        return type;
    }

    @Override
    public @Nullable ItemStack placed() {
        return copyOf(placed);
    }

    @Override
    public @Nullable ItemStack cursor() {
        return copyOf(cursor);
    }

    @Override
    public boolean denied() {
        return denied;
    }

    private static @Nullable ItemStack copyOf(@Nullable ItemStack item) {
        return item == null || item.isEmpty() ? null : item.clone();
    }
}
