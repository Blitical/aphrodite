package dev.blitical.aphrodite.inventory.menu;

import dev.blitical.aphrodite.inventory.menu.interactive.AnvilMenu;
import dev.blitical.aphrodite.inventory.menu.interactive.BeaconMenu;
import dev.blitical.aphrodite.inventory.menu.interactive.EnchantingMenu;
import dev.blitical.aphrodite.inventory.menu.interactive.LecternMenu;
import dev.blitical.aphrodite.inventory.menu.interactive.MerchantMenu;
import java.util.List;
import java.util.Objects;
import java.util.stream.IntStream;
import org.jetbrains.annotations.NotNull;

/// Which window an [dev.blitical.aphrodite.inventory.InventoryScreen] opens: **a chest, a furnace, an anvil and so
/// on**.
///
/// - The screen's canvas is `columns` by `rows` cells. Grids like chests and droppers are laid out like the window.
///   Windows with fixed slots, like a furnace, are **one row** in slot order. [MenuSlots] names their slots.
/// - `M` is the type of its extra controls, or [Void] when it has none.
///
/// Windows that fill a result slot by themselves, like the crafting table or the anvil, **always show the result
/// your screen renders** instead.
///
/// @param <M> the type of its controls
public final class MenuKind<M> {

    public static final int MAX_CHEST_ROWS = 6;

    private static final @NotNull List<MenuKind<Void>> CHESTS = IntStream.rangeClosed(1, MAX_CHEST_ROWS)
            .mapToObj(rows -> new MenuKind<Void>(rows + " row chest", 9, rows))
            .toList();

    /// A 9 by 3 shulker box.
    public static final @NotNull MenuKind<Void> SHULKER_BOX = new MenuKind<>("shulker box", 9, 3);

    /// A 3 by 3 dropper.
    public static final @NotNull MenuKind<Void> DROPPER = new MenuKind<>("dropper", 3, 3);

    /// A 3 by 3 dispenser. **The game draws it exactly like a dropper**, so this is the same kind.
    public static final @NotNull MenuKind<Void> DISPENSER = DROPPER;

    /// A 5 by 1 hopper.
    public static final @NotNull MenuKind<Void> HOPPER = new MenuKind<>("hopper", 5, 1);

    /// A crafting table: a result slot and a 3 by 3 grid, see [MenuSlots.Crafting].
    public static final @NotNull MenuKind<Void> CRAFTING_TABLE = new MenuKind<>("crafting table", 10, 1);

    /// A crafter: a 3 by 3 grid whose slots can look **disabled**, and a result slot, see [MenuSlots.Crafter].
    public static final @NotNull MenuKind<CrafterMenu> CRAFTER = new MenuKind<>("crafter", 10, 1);

    /// A furnace with a **progress arrow and a fuel flame**, see [MenuSlots.Furnace].
    public static final @NotNull MenuKind<FurnaceMenu> FURNACE = new MenuKind<>("furnace", 3, 1);

    /// A blast furnace, laid out and controlled like [#FURNACE].
    public static final @NotNull MenuKind<FurnaceMenu> BLAST_FURNACE = new MenuKind<>("blast furnace", 3, 1);

    /// A smoker, laid out and controlled like [#FURNACE].
    public static final @NotNull MenuKind<FurnaceMenu> SMOKER = new MenuKind<>("smoker", 3, 1);

    /// A brewing stand with a **brewing bar and a fuel bar**, see [MenuSlots.Brewing].
    public static final @NotNull MenuKind<BrewingMenu> BREWING_STAND = new MenuKind<>("brewing stand", 5, 1);

    /// A grindstone, see [MenuSlots.Grindstone].
    public static final @NotNull MenuKind<Void> GRINDSTONE = new MenuKind<>("grindstone", 3, 1);

    /// A smithing table, see [MenuSlots.Smithing].
    public static final @NotNull MenuKind<Void> SMITHING_TABLE = new MenuKind<>("smithing table", 4, 1);

    /// A cartography table, see [MenuSlots.Cartography].
    public static final @NotNull MenuKind<Void> CARTOGRAPHY_TABLE = new MenuKind<>("cartography table", 3, 1);

    /// A stonecutter whose recipe list **comes from the game**, see [StonecutterMenu].
    public static final @NotNull MenuKind<StonecutterMenu> STONECUTTER = new MenuKind<>("stonecutter", 2, 1);

    /// A loom whose pattern list **comes from the game**, see [LoomMenu].
    public static final @NotNull MenuKind<LoomMenu> LOOM = new MenuKind<>("loom", 4, 1);

    /// An anvil with a **text field**, see [AnvilMenu].
    public static final @NotNull MenuKind<AnvilMenu> ANVIL = new MenuKind<>("anvil", 3, 1);

    /// An enchanting table showing **3 offers to click**, see [EnchantingMenu].
    public static final @NotNull MenuKind<EnchantingMenu> ENCHANTING_TABLE = new MenuKind<>("enchanting table", 2, 1);

    /// A villager trading window with **a list of trades to pick from**, see [MerchantMenu].
    public static final @NotNull MenuKind<MerchantMenu> MERCHANT = new MenuKind<>("merchant", 3, 1);

    /// A lectern showing **a book with pages to turn**, see [LecternMenu].
    public static final @NotNull MenuKind<LecternMenu> LECTERN = new MenuKind<>("lectern", 1, 1);

    /// A beacon whose effect buttons pick upgrades, see [BeaconMenu].
    public static final @NotNull MenuKind<BeaconMenu> BEACON = new MenuKind<>("beacon", 1, 1);

    private final @NotNull String name;
    private final int columns;
    private final int rows;

    private MenuKind(@NotNull String name, int columns, int rows) {
        this.name = Objects.requireNonNull(name, "name");
        this.columns = columns;
        this.rows = rows;
    }

    /// A chest with `rows` rows of 9 slots.
    ///
    /// @throws IllegalArgumentException if `rows` is not between 1 and 6
    public static @NotNull MenuKind<Void> chest(int rows) {
        if (rows < 1 || rows > MAX_CHEST_ROWS) {
            throw new IllegalArgumentException("A chest has 1 to " + MAX_CHEST_ROWS + " rows, got " + rows);
        }
        return CHESTS.get(rows - 1);
    }

    /// A readable name, like `"furnace"`.
    public @NotNull String name() {
        return name;
    }

    /// The canvas width.
    public int columns() {
        return columns;
    }

    /// The canvas height.
    public int rows() {
        return rows;
    }

    /// The number of slots.
    public int size() {
        return columns * rows;
    }

    @Override
    public @NotNull String toString() {
        return "MenuKind[" + name + "]";
    }
}
