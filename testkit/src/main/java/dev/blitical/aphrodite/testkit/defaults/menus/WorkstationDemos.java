package dev.blitical.aphrodite.testkit.defaults.menus;

import static dev.blitical.aphrodite.testkit.defaults.menus.MenuDemo.named;

import dev.blitical.aphrodite.inventory.InventoryCanvas;
import dev.blitical.aphrodite.inventory.InventoryScreen;
import dev.blitical.aphrodite.inventory.Item;
import dev.blitical.aphrodite.inventory.menu.FurnaceMenu;
import dev.blitical.aphrodite.inventory.menu.MenuKind;
import dev.blitical.aphrodite.inventory.menu.MenuSlots;
import dev.blitical.aphrodite.reactive.MutableSignal;
import dev.blitical.aphrodite.reactive.Signal;
import java.util.List;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

/// Demos of the windows with fixed slots and progress bars.
final class WorkstationDemos {

    private static final double STEP = 0.02;

    private WorkstationDemos() {
    }

    static @NotNull List<MenuDemo> all() {
        return List.of(
                new MenuDemo("Shulker box", Material.SHULKER_BOX, shulkerBox()),
                new MenuDemo("Hopper", Material.HOPPER, hopper()),
                new MenuDemo("Crafting table", Material.CRAFTING_TABLE, craftingTable()),
                new MenuDemo("Crafter", Material.CRAFTER, crafter()),
                new MenuDemo("Furnace", Material.FURNACE, furnace(MenuKind.FURNACE, "Furnace")),
                new MenuDemo("Blast furnace", Material.BLAST_FURNACE,
                        furnace(MenuKind.BLAST_FURNACE, "Blast furnace")),
                new MenuDemo("Smoker", Material.SMOKER, furnace(MenuKind.SMOKER, "Smoker")),
                new MenuDemo("Brewing stand", Material.BREWING_STAND, brewingStand()),
                new MenuDemo("Grindstone", Material.GRINDSTONE, grindstone()),
                new MenuDemo("Smithing table", Material.SMITHING_TABLE, smithingTable()),
                new MenuDemo("Cartography table", Material.CARTOGRAPHY_TABLE, cartographyTable()),
                new MenuDemo("Stonecutter", Material.STONECUTTER, stonecutter()),
                new MenuDemo("Custom stonecutter (PacketEvents)", Material.STONECUTTER, customStonecutter()),
                new MenuDemo("Stonecutter shop (PacketEvents)", Material.STONECUTTER, stonecutterShop()),
                new MenuDemo("Loom", Material.LOOM, loom()));
    }

    private static @NotNull InventoryScreen shulkerBox() {
        return InventoryScreen.of(MenuKind.SHULKER_BOX, Component.text("Shulker box"), ui -> {
            for (int slot = 0; slot < MenuKind.SHULKER_BOX.size(); slot += 2) {
                ui.slot(slot, Item.of(named(Material.PURPLE_STAINED_GLASS_PANE, "Slot " + slot)));
            }
        });
    }

    private static @NotNull InventoryScreen hopper() {
        return InventoryScreen.hopper(Component.text("Hopper"), ui -> {
            for (int slot = 0; slot < MenuKind.HOPPER.size(); slot++) {
                ui.slot(slot, Item.of(named(Material.IRON_INGOT, "Slot " + slot)));
            }
        });
    }

    private static @NotNull InventoryScreen craftingTable() {
        return InventoryScreen.of(MenuKind.CRAFTING_TABLE, Component.text("Crafting table"), ui -> {
            for (int y = 0; y < 3; y++) {
                for (int x = 0; x < 3; x++) {
                    ui.slot(MenuSlots.Crafting.grid(x, y), Item.of(named(Material.DIAMOND, "Diamond")));
                }
            }
            ui.slot(MenuSlots.Crafting.RESULT, Item.of(named(Material.EMERALD_BLOCK, "Not a diamond block"))
                    .with(Item.onClick(click -> tell(ui, "The result is whatever the screen renders"))));
        });
    }

    private static @NotNull InventoryScreen crafter() {
        return InventoryScreen.of(MenuKind.CRAFTER, Component.text("Crafter: click to toggle"), (ui, crafter) -> {
            for (int slot = 0; slot < MenuSlots.Crafter.RESULT; slot++) {
                MutableSignal<Boolean> off = ui.signal(slot % 2 == 0);
                crafter.disabled(slot, off);
                ui.slot(slot, Item.of(named(Material.LEVER, "Toggle"))
                        .with(Item.onClick(click -> off.update(state -> !state))));
            }
            ui.slot(MenuSlots.Crafter.RESULT, Item.of(named(Material.REDSTONE, "Result"))
                    .with(Item.onClick(click -> tell(ui, "Clicked the result"))));
        });
    }

    private static @NotNull InventoryScreen furnace(@NotNull MenuKind<FurnaceMenu> kind, @NotNull String title) {
        return InventoryScreen.of(kind, Component.text(title), (ui, furnace) -> {
            MutableSignal<Double> progress = looping(ui);
            furnace.cooking(progress);
            furnace.burning(ui.computed(() -> 1.0 - progress.get()));
            ui.slot(MenuSlots.Furnace.INPUT, Item.of(named(Material.RAW_IRON, "Input")));
            ui.slot(MenuSlots.Furnace.FUEL, Item.of(named(Material.COAL, "Fuel")));
            ui.slot(MenuSlots.Furnace.RESULT, Item.of(named(Material.IRON_INGOT, "Result")));
        });
    }

    private static @NotNull InventoryScreen brewingStand() {
        return InventoryScreen.of(MenuKind.BREWING_STAND, Component.text("Brewing stand"), (ui, brewing) -> {
            MutableSignal<Double> progress = looping(ui);
            brewing.brewing(progress);
            brewing.fuel(ui.computed(() -> 1.0 - progress.get()));
            ui.slot(MenuSlots.Brewing.LEFT_BOTTLE, Item.of(named(Material.POTION, "Left")));
            ui.slot(MenuSlots.Brewing.MIDDLE_BOTTLE, Item.of(named(Material.POTION, "Middle")));
            ui.slot(MenuSlots.Brewing.RIGHT_BOTTLE, Item.of(named(Material.POTION, "Right")));
            ui.slot(MenuSlots.Brewing.INGREDIENT, Item.of(named(Material.NETHER_WART, "Ingredient")));
            ui.slot(MenuSlots.Brewing.FUEL, Item.of(named(Material.BLAZE_POWDER, "Fuel")));
        });
    }

    private static @NotNull InventoryScreen grindstone() {
        return InventoryScreen.of(MenuKind.GRINDSTONE, Component.text("Grindstone"), ui -> {
            ui.slot(MenuSlots.Grindstone.TOP, Item.of(named(Material.DIAMOND_SWORD, "Top")));
            ui.slot(MenuSlots.Grindstone.BOTTOM, Item.of(named(Material.DIAMOND_SWORD, "Bottom")));
            ui.slot(MenuSlots.Grindstone.RESULT, Item.of(named(Material.STICK, "Salvage"))
                    .with(Item.onClick(click -> tell(ui, "Salvaged"))));
        });
    }

    private static @NotNull InventoryScreen smithingTable() {
        return InventoryScreen.of(MenuKind.SMITHING_TABLE, Component.text("Smithing table"), ui -> {
            ui.slot(MenuSlots.Smithing.TEMPLATE,
                    Item.of(named(Material.NETHERITE_UPGRADE_SMITHING_TEMPLATE, "Template")));
            ui.slot(MenuSlots.Smithing.BASE, Item.of(named(Material.DIAMOND_PICKAXE, "Base")));
            ui.slot(MenuSlots.Smithing.ADDITION, Item.of(named(Material.NETHERITE_INGOT, "Addition")));
            ui.slot(MenuSlots.Smithing.RESULT, Item.of(named(Material.NETHERITE_PICKAXE, "Upgrade"))
                    .with(Item.onClick(click -> tell(ui, "Upgraded"))));
        });
    }

    private static @NotNull InventoryScreen cartographyTable() {
        return InventoryScreen.of(MenuKind.CARTOGRAPHY_TABLE, Component.text("Cartography table"), ui -> {
            ui.slot(MenuSlots.Cartography.MAP, Item.of(named(Material.MAP, "Map")));
            ui.slot(MenuSlots.Cartography.MATERIAL, Item.of(named(Material.PAPER, "Paper")));
            ui.slot(MenuSlots.Cartography.RESULT, Item.of(named(Material.FILLED_MAP, "Result")));
        });
    }

    private static @NotNull InventoryScreen stonecutter() {
        return InventoryScreen.of(MenuKind.STONECUTTER, Component.text("Stonecutter"), (ui, stonecutter) -> {
            ui.slot(MenuSlots.Stonecutter.INPUT, Item.of(named(Material.STONE, "Stone")));
            ui.slot(MenuSlots.Stonecutter.RESULT, Item.of(named(Material.CHISELED_STONE_BRICKS, "Result")));
            stonecutter.onSelect(recipe -> tell(ui, "Picked " + recipe.getKey()));
        });
    }

    private static @NotNull InventoryScreen customStonecutter() {
        List<ItemStack> upgrades = List.of(named(Material.IRON_SWORD, "Sharper blade"),
                named(Material.IRON_PICKAXE, "Faster pickaxe"), named(Material.IRON_CHESTPLATE, "Tougher armor"),
                named(Material.FEATHER, "Lighter boots"));
        return InventoryScreen.of(MenuKind.STONECUTTER, Component.text("Pick an upgrade"), (ui, stonecutter) -> {
            MutableSignal<Integer> picked = ui.signal(-1);
            stonecutter.options(Signal.constant(upgrades));
            stonecutter.onPick(picked::set);
            ui.slot(MenuSlots.Stonecutter.INPUT, Item.of(named(Material.EMERALD, "Upgrade token")));
            ui.slot(MenuSlots.Stonecutter.RESULT, Item.of(ui.computed(() -> picked.get() < 0
                    ? named(Material.GRAY_DYE, "Pick an upgrade")
                    : upgrades.get(picked.get())))
                    .with(Item.onClick(click -> tell(ui, "Bought option " + picked.peek()))));
        });
    }

    private static @NotNull InventoryScreen stonecutterShop() {
        List<ItemStack> tokens = List.of(named(Material.EMERALD, "Weapon token (click to switch)"),
                named(Material.DIAMOND, "Armor token (click to switch)"),
                named(Material.GOLD_INGOT, "Tool token (click to switch)"));
        List<List<ItemStack>> shelves = List.of(
                List.of(named(Material.IRON_SWORD, "Iron sword"), named(Material.DIAMOND_SWORD, "Diamond sword"),
                        named(Material.BOW, "Bow"), named(Material.CROSSBOW, "Crossbow"),
                        named(Material.TRIDENT, "Trident")),
                List.of(named(Material.IRON_HELMET, "Helmet"), named(Material.IRON_CHESTPLATE, "Chestplate"),
                        named(Material.IRON_LEGGINGS, "Leggings"), named(Material.IRON_BOOTS, "Boots"),
                        named(Material.SHIELD, "Shield"), named(Material.ELYTRA, "Elytra")),
                List.of(named(Material.IRON_PICKAXE, "Pickaxe"), named(Material.IRON_AXE, "Axe"),
                        named(Material.IRON_SHOVEL, "Shovel")));
        return InventoryScreen.of(MenuKind.STONECUTTER, Component.text("Stonecutter shop"), (ui, stonecutter) -> {
            MutableSignal<Integer> shelf = ui.signal(0);
            MutableSignal<Integer> picked = ui.signal(-1);
            stonecutter.options(ui.computed(() -> shelves.get(shelf.get())));
            stonecutter.onPick(picked::set);
            ui.slot(MenuSlots.Stonecutter.INPUT, Item.of(ui.computed(() -> tokens.get(shelf.get())))
                    .with(Item.onClick(click -> {
                        picked.set(-1);
                        shelf.update(current -> (current + 1) % shelves.size());
                    })));
            ui.slot(MenuSlots.Stonecutter.RESULT, Item.of(ui.computed(() -> picked.get() < 0
                    ? named(Material.GRAY_DYE, "Pick something")
                    : shelves.get(shelf.get()).get(picked.get())))
                    .with(Item.onClick(click -> tell(ui, "Bought option " + picked.peek()))));
        });
    }

    private static @NotNull InventoryScreen loom() {
        return InventoryScreen.of(MenuKind.LOOM, Component.text("Loom"), (ui, loom) -> {
            ui.slot(MenuSlots.Loom.BANNER, Item.of(named(Material.WHITE_BANNER, "Banner")));
            ui.slot(MenuSlots.Loom.DYE, Item.of(named(Material.RED_DYE, "Dye")));
            ui.slot(MenuSlots.Loom.RESULT, Item.of(named(Material.RED_BANNER, "Result")));
            loom.onSelect(pattern -> tell(ui, "Picked a pattern"));
        });
    }

    private static @NotNull MutableSignal<Double> looping(@NotNull InventoryCanvas ui) {
        MutableSignal<Double> progress = ui.signal(0.0);
        ui.interval(2, () -> progress.update(current -> current >= 1.0 ? 0.0 : current + STEP));
        return progress;
    }

    static void tell(@NotNull InventoryCanvas ui, @NotNull String message) {
        ui.viewer().sendMessage(Component.text(message));
    }
}
