package dev.blitical.aphrodite.inventory.menu;

import org.jetbrains.annotations.Contract;

/// **Slot numbers** of the windows with fixed slots, for
/// [dev.blitical.aphrodite.inventory.InventoryCanvas#slot(int, dev.blitical.aphrodite.element.Element)].
///
/// ```java
/// InventoryScreen.of(MenuKind.FURNACE, Component.text("Smelter"), (ui, furnace) -> {
///     ui.slot(MenuSlots.Furnace.INPUT, Item.of(ore));
///     ui.slot(MenuSlots.Furnace.RESULT, Item.of(ingot));
/// });
/// ```
public final class MenuSlots {

    private MenuSlots() {
    }

    /// [MenuKind#CRAFTING_TABLE].
    public static final class Crafting {

        public static final int RESULT = 0;

        private Crafting() {
        }

        /// The grid slot at column `x` and row `y`, both from 0 to 2.
        ///
        /// @throws IllegalArgumentException if `x` or `y` is outside the grid
        @Contract(pure = true)
        public static int grid(int x, int y) {
            return 1 + Crafter.grid(x, y);
        }
    }

    /// [MenuKind#CRAFTER].
    public static final class Crafter {

        public static final int RESULT = 9;

        private Crafter() {
        }

        /// The grid slot at column `x` and row `y`, both from 0 to 2.
        ///
        /// @throws IllegalArgumentException if `x` or `y` is outside the grid
        @Contract(pure = true)
        public static int grid(int x, int y) {
            if (x < 0 || x > 2 || y < 0 || y > 2) {
                throw new IllegalArgumentException("(" + x + ", " + y + ") is outside the 3 by 3 grid");
            }
            return x + y * 3;
        }
    }

    /// [MenuKind#FURNACE], [MenuKind#BLAST_FURNACE] and [MenuKind#SMOKER].
    public static final class Furnace {

        public static final int INPUT = 0;
        public static final int FUEL = 1;
        public static final int RESULT = 2;

        private Furnace() {
        }
    }

    /// [MenuKind#BREWING_STAND].
    public static final class Brewing {

        public static final int LEFT_BOTTLE = 0;
        public static final int MIDDLE_BOTTLE = 1;
        public static final int RIGHT_BOTTLE = 2;
        public static final int INGREDIENT = 3;
        public static final int FUEL = 4;

        private Brewing() {
        }
    }

    /// [MenuKind#GRINDSTONE].
    public static final class Grindstone {

        public static final int TOP = 0;
        public static final int BOTTOM = 1;
        public static final int RESULT = 2;

        private Grindstone() {
        }
    }

    /// [MenuKind#SMITHING_TABLE].
    public static final class Smithing {

        public static final int TEMPLATE = 0;
        public static final int BASE = 1;
        public static final int ADDITION = 2;
        public static final int RESULT = 3;

        private Smithing() {
        }
    }

    /// [MenuKind#CARTOGRAPHY_TABLE].
    public static final class Cartography {

        public static final int MAP = 0;
        public static final int MATERIAL = 1;
        public static final int RESULT = 2;

        private Cartography() {
        }
    }

    /// [MenuKind#STONECUTTER].
    public static final class Stonecutter {

        public static final int INPUT = 0;
        public static final int RESULT = 1;

        private Stonecutter() {
        }
    }

    /// [MenuKind#LOOM].
    public static final class Loom {

        public static final int BANNER = 0;
        public static final int DYE = 1;
        public static final int PATTERN = 2;
        public static final int RESULT = 3;

        private Loom() {
        }
    }

    /// [MenuKind#ANVIL].
    public static final class Anvil {

        public static final int FIRST = 0;
        public static final int SECOND = 1;
        public static final int RESULT = 2;

        private Anvil() {
        }
    }

    /// [MenuKind#ENCHANTING_TABLE].
    public static final class Enchanting {

        public static final int ITEM = 0;
        public static final int LAPIS = 1;

        private Enchanting() {
        }
    }

    /// [MenuKind#MERCHANT].
    public static final class Merchant {

        public static final int FIRST_COST = 0;
        public static final int SECOND_COST = 1;
        public static final int RESULT = 2;

        private Merchant() {
        }
    }

    /// [MenuKind#LECTERN]. The player never sees this slot as a slot: **its item is the book they read**.
    public static final class Lectern {

        public static final int BOOK = 0;

        private Lectern() {
        }
    }

    /// [MenuKind#BEACON].
    public static final class Beacon {

        public static final int PAYMENT = 0;

        private Beacon() {
        }
    }
}
