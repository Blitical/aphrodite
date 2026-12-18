package dev.blitical.aphrodite.core.inventory.menu;

import dev.blitical.aphrodite.core.inventory.menu.interactive.PaperAnvilMenu;
import dev.blitical.aphrodite.core.inventory.menu.interactive.PaperBeaconMenu;
import dev.blitical.aphrodite.core.inventory.menu.interactive.PaperEnchantingMenu;
import dev.blitical.aphrodite.core.inventory.menu.interactive.PaperLecternMenu;
import dev.blitical.aphrodite.core.inventory.menu.interactive.PaperMerchantMenu;
import dev.blitical.aphrodite.inventory.menu.MenuKind;
import dev.blitical.aphrodite.inventory.menu.MenuSlots;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.bukkit.inventory.MenuType;
import org.jetbrains.annotations.NotNull;

/// The [MenuSupport] of every [MenuKind]. Built on first use, because Paper's window types need a running server.
public final class MenuSupports {

    private MenuSupports() {
    }

    /// @throws IllegalArgumentException if `kind` is unknown, which only happens if a kind was added without support
    public static @NotNull MenuSupport of(@NotNull MenuKind<?> kind) {
        Objects.requireNonNull(kind, "kind");
        MenuSupport support = Table.SUPPORTS.get(kind);
        if (support == null) {
            throw new IllegalArgumentException("Aphrodite can't open " + kind + " yet");
        }
        return support;
    }

    private static final class Table {

        private static final @NotNull Map<MenuKind<?>, MenuSupport> SUPPORTS = create();

        private static @NotNull Map<MenuKind<?>, MenuSupport> create() {
            Map<MenuKind<?>, MenuSupport> supports = new IdentityHashMap<>();
            List<MenuType.Typed<?, ?>> chests = List.of(MenuType.GENERIC_9X1, MenuType.GENERIC_9X2,
                    MenuType.GENERIC_9X3, MenuType.GENERIC_9X4, MenuType.GENERIC_9X5, MenuType.GENERIC_9X6);
            for (int rows = 1; rows <= MenuKind.MAX_CHEST_ROWS; rows++) {
                supports.put(MenuKind.chest(rows), MenuSupport.plain(chests.get(rows - 1)));
            }

            supports.put(MenuKind.SHULKER_BOX, MenuSupport.plain(MenuType.SHULKER_BOX));
            supports.put(MenuKind.DROPPER, MenuSupport.plain(MenuType.GENERIC_3X3));
            supports.put(MenuKind.HOPPER, MenuSupport.plain(MenuType.HOPPER));
            supports.put(MenuKind.CRAFTING_TABLE, MenuSupport.withResult(MenuType.CRAFTING,
                    MenuSlots.Crafting.RESULT));
            supports.put(MenuKind.CRAFTER, MenuSupport.controlled(MenuType.CRAFTER_3X3,
                    MenuSlots.Crafter.RESULT, PaperCrafterMenu::new));
            supports.put(MenuKind.FURNACE, furnace(MenuType.FURNACE));
            supports.put(MenuKind.BLAST_FURNACE, furnace(MenuType.BLAST_FURNACE));
            supports.put(MenuKind.SMOKER, furnace(MenuType.SMOKER));
            supports.put(MenuKind.BREWING_STAND, MenuSupport.controlled(MenuType.BREWING_STAND,
                    MenuSupport.NO_RESULT, PaperBrewingMenu::new));
            supports.put(MenuKind.GRINDSTONE, MenuSupport.withResult(MenuType.GRINDSTONE,
                    MenuSlots.Grindstone.RESULT));
            supports.put(MenuKind.SMITHING_TABLE, MenuSupport.withResult(MenuType.SMITHING,
                    MenuSlots.Smithing.RESULT));
            supports.put(MenuKind.CARTOGRAPHY_TABLE, MenuSupport.withResult(MenuType.CARTOGRAPHY_TABLE,
                    MenuSlots.Cartography.RESULT));
            supports.put(MenuKind.STONECUTTER, MenuSupport.controlled(MenuType.STONECUTTER,
                    MenuSlots.Stonecutter.RESULT, PaperStonecutterMenu::new));
            supports.put(MenuKind.LOOM, MenuSupport.controlled(MenuType.LOOM, MenuSlots.Loom.RESULT,
                    PaperLoomMenu::new));
            supports.put(MenuKind.ANVIL, MenuSupport.controlled(MenuType.ANVIL, MenuSlots.Anvil.RESULT,
                    PaperAnvilMenu::new));
            supports.put(MenuKind.ENCHANTING_TABLE, MenuSupport.controlled(MenuType.ENCHANTMENT,
                    MenuSupport.NO_RESULT, PaperEnchantingMenu::new));
            supports.put(MenuKind.MERCHANT, MenuSupport.controlled(MenuType.MERCHANT, MenuSlots.Merchant.RESULT,
                    PaperMerchantMenu::new));
            supports.put(MenuKind.LECTERN, MenuSupport.controlled(MenuType.LECTERN, MenuSupport.NO_RESULT,
                    PaperLecternMenu::new));
            supports.put(MenuKind.BEACON, MenuSupport.controlled(MenuType.BEACON, MenuSupport.NO_RESULT,
                    PaperBeaconMenu::new));
            return supports;
        }

        private static @NotNull MenuSupport furnace(@NotNull MenuType.Typed<?, ?> type) {
            return MenuSupport.controlled(type, MenuSupport.NO_RESULT, PaperFurnaceMenu::new);
        }
    }
}
