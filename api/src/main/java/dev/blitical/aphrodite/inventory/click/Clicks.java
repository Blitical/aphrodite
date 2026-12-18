package dev.blitical.aphrodite.inventory.click;

import dev.blitical.aphrodite.inventory.InventoryClick;
import java.util.function.Predicate;
import org.bukkit.event.inventory.ClickType;
import org.jetbrains.annotations.NotNull;

/// **Which clicks** a handler wants, for `Item.onClick(filter, action)`.
///
/// Combine them like any [Predicate]:
///
/// ```java
/// Item.of(sword).with(Item.onClick(Clicks.left().or(Clicks.number(0)), click -> equip()));
/// Item.of(sword).with(Item.onClick(Clicks.shift(), click -> equipAll()));
/// ```
public final class Clicks {

    private static final @NotNull Predicate<InventoryClick> ANY = click -> true;
    private static final @NotNull Predicate<InventoryClick> LEFT =
            click -> click.type() == ClickType.LEFT || click.type() == ClickType.SHIFT_LEFT;
    private static final @NotNull Predicate<InventoryClick> RIGHT =
            click -> click.type() == ClickType.RIGHT || click.type() == ClickType.SHIFT_RIGHT;
    private static final @NotNull Predicate<InventoryClick> SHIFT = click -> click.type().isShiftClick();
    private static final @NotNull Predicate<InventoryClick> MIDDLE = click -> click.type() == ClickType.MIDDLE;
    private static final @NotNull Predicate<InventoryClick> DOUBLE = click -> click.type() == ClickType.DOUBLE_CLICK;
    private static final @NotNull Predicate<InventoryClick> DROP =
            click -> click.type() == ClickType.DROP || click.type() == ClickType.CONTROL_DROP;
    private static final @NotNull Predicate<InventoryClick> NUMBER = click -> click.type() == ClickType.NUMBER_KEY;
    private static final @NotNull Predicate<InventoryClick> OFFHAND = click -> click.type() == ClickType.SWAP_OFFHAND;

    private Clicks() {
    }

    public static @NotNull Predicate<InventoryClick> any() {
        return ANY;
    }

    /// Left clicks, **shift-left included**. Double clicks and creative clicks aren't, unlike Paper's `isLeftClick`.
    public static @NotNull Predicate<InventoryClick> left() {
        return LEFT;
    }

    /// Right clicks, **shift-right included**.
    public static @NotNull Predicate<InventoryClick> right() {
        return RIGHT;
    }

    /// Shift-left and shift-right clicks.
    public static @NotNull Predicate<InventoryClick> shift() {
        return SHIFT;
    }

    /// Left clicks **without** shift.
    public static @NotNull Predicate<InventoryClick> plainLeft() {
        return click -> click.type() == ClickType.LEFT;
    }

    /// Right clicks **without** shift.
    public static @NotNull Predicate<InventoryClick> plainRight() {
        return click -> click.type() == ClickType.RIGHT;
    }

    /// The middle mouse button, usually only sent by players in creative mode.
    public static @NotNull Predicate<InventoryClick> middle() {
        return MIDDLE;
    }

    public static @NotNull Predicate<InventoryClick> doubleClick() {
        return DOUBLE;
    }

    /// The drop key, with or without Ctrl.
    public static @NotNull Predicate<InventoryClick> drop() {
        return DROP;
    }

    /// Any number key, from 1 to 9.
    public static @NotNull Predicate<InventoryClick> number() {
        return NUMBER;
    }

    /// The number key for hotbar slot `slot`, from 0 (key "1") to 8 (key "9").
    ///
    /// @throws IllegalArgumentException if `slot` is not between 0 and 8
    public static @NotNull Predicate<InventoryClick> number(int slot) {
        if (slot < 0 || slot > 8) {
            throw new IllegalArgumentException("Hotbar slots go from 0 to 8, got " + slot);
        }
        return click -> click.type() == ClickType.NUMBER_KEY && click.hotbarButton() == slot;
    }

    /// The "swap with off hand" key.
    public static @NotNull Predicate<InventoryClick> offhandSwap() {
        return OFFHAND;
    }
}
