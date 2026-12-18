package dev.blitical.aphrodite.testkit.defaults.menus;

import static dev.blitical.aphrodite.testkit.defaults.menus.MenuDemo.named;
import static dev.blitical.aphrodite.testkit.defaults.menus.WorkstationDemos.tell;

import dev.blitical.aphrodite.inventory.InventoryScreen;
import dev.blitical.aphrodite.inventory.Item;
import dev.blitical.aphrodite.inventory.menu.MenuKind;
import dev.blitical.aphrodite.inventory.menu.MenuSlots;
import dev.blitical.aphrodite.inventory.menu.interactive.BeaconChoice;
import dev.blitical.aphrodite.inventory.menu.interactive.Trade;
import dev.blitical.aphrodite.reactive.MutableSignal;
import dev.blitical.aphrodite.reactive.Signal;
import java.util.List;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.enchantments.EnchantmentOffer;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BookMeta;
import org.bukkit.potion.PotionEffectType;
import org.jetbrains.annotations.NotNull;

/// Demos of the windows the player types in, picks from or reads.
final class InteractiveDemos {

    private static final @NotNull List<Trade> TRADES = List.of(
            Trade.of(named(Material.DIAMOND_SWORD, "Sword"), ItemStack.of(Material.EMERALD, 5)),
            Trade.of(named(Material.BOW, "Bow"), ItemStack.of(Material.EMERALD, 3)).and(ItemStack.of(Material.STRING)),
            Trade.of(named(Material.ELYTRA, "Elytra"), ItemStack.of(Material.EMERALD, 64)).soldOut());

    private InteractiveDemos() {
    }

    static @NotNull List<MenuDemo> all() {
        return List.of(
                new MenuDemo("Anvil", Material.ANVIL, anvil()),
                new MenuDemo("Enchanting table", Material.ENCHANTING_TABLE, enchantingTable()),
                new MenuDemo("Merchant", Material.EMERALD, merchant()),
                new MenuDemo("Lectern", Material.LECTERN, lectern()),
                new MenuDemo("Beacon", Material.BEACON, beacon()),
                new MenuDemo("Beacon levels", Material.BEACON, beaconLevels()));
    }

    private static @NotNull InventoryScreen anvil() {
        return InventoryScreen.of(MenuKind.ANVIL, Component.text("Name your pet"), (ui, anvil) -> {
            anvil.cost(ui.computed(() -> anvil.text().get().length()));
            ui.slot(MenuSlots.Anvil.FIRST, Item.of(named(Material.NAME_TAG, "Pet")));
            ui.slot(MenuSlots.Anvil.RESULT, Item.of(ui.computed(() -> named(Material.NAME_TAG, anvil.text().get())))
                    .with(Item.onClick(click -> tell(ui, "Named it " + anvil.text().peek()))));
        });
    }

    private static @NotNull InventoryScreen enchantingTable() {
        return InventoryScreen.of(MenuKind.ENCHANTING_TABLE, Component.text("Enchanting table"), (ui, table) -> {
            table.offers(Signal.constant(List.of(new EnchantmentOffer(Enchantment.SHARPNESS, 1, 1),
                    new EnchantmentOffer(Enchantment.UNBREAKING, 2, 5),
                    new EnchantmentOffer(Enchantment.MENDING, 1, 30))));
            table.onSelect(offer -> tell(ui, "Picked offer " + offer));
            ui.slot(MenuSlots.Enchanting.ITEM, Item.of(named(Material.DIAMOND_SWORD, "Sword")));
            ui.slot(MenuSlots.Enchanting.LAPIS, Item.of(ItemStack.of(Material.LAPIS_LAZULI, 3)));
        });
    }

    private static @NotNull InventoryScreen merchant() {
        return InventoryScreen.of(MenuKind.MERCHANT, Component.text("Shop"), (ui, shop) -> {
            MutableSignal<Integer> picked = ui.signal(0);
            shop.trades(Signal.constant(TRADES));
            shop.onSelect(index -> {
                picked.set(index);
                tell(ui, "Picked trade " + index);
            });
            ui.slot(MenuSlots.Merchant.RESULT, Item.of(ui.computed(() -> TRADES.get(picked.get()).result()))
                    .with(Item.onClick(click -> tell(ui, "Bought trade " + picked.peek()))));
        });
    }

    private static @NotNull InventoryScreen lectern() {
        return InventoryScreen.of(MenuKind.LECTERN, Component.text("Rules"), (ui, lectern) -> {
            MutableSignal<Integer> page = ui.signal(0);
            lectern.page(page);
            lectern.onTakeBook(() -> {
                tell(ui, "You accepted the rules on page " + (page.peek() + 1));
                ui.close();
            });
            ui.effect(() -> tell(ui, "Page " + (page.get() + 1)));
            ui.slot(MenuSlots.Lectern.BOOK, Item.of(rulesBook()));
        });
    }

    private static @NotNull InventoryScreen beacon() {
        return InventoryScreen.of(MenuKind.BEACON, Component.text("Pick an upgrade"), (ui, beacon) -> {
            MutableSignal<BeaconChoice> owned = ui.signal(BeaconChoice.NONE);
            beacon.levels(Signal.constant(4));
            beacon.selected(owned);
            beacon.onConfirm(choice -> {
                owned.set(choice);
                tell(ui, "Upgraded to " + choice.primary().map(InteractiveDemos::effectName).orElse("nothing") + " and "
                        + choice.secondary().map(InteractiveDemos::effectName).orElse("nothing"));
            });
            ui.slot(MenuSlots.Beacon.PAYMENT, Item.of(named(Material.NETHERITE_INGOT, "Payment")));
        });
    }

    private static @NotNull InventoryScreen beaconLevels() {
        return InventoryScreen.of(MenuKind.BEACON, Component.text("Beacon levels"), (ui, beacon) -> {
            MutableSignal<Integer> levels = ui.signal(0);
            beacon.levels(levels);
            beacon.onConfirm(choice -> tell(ui, "Level " + levels.peek() + ": picked "
                    + choice.primary().map(InteractiveDemos::effectName).orElse("nothing") + " and "
                    + choice.secondary().map(InteractiveDemos::effectName).orElse("nothing")));
            ui.slot(MenuSlots.Beacon.PAYMENT, Item.of(ui.computed(() -> levelsItem(levels.get())))
                    .with(Item.onClick(click -> levels.update(current -> (current + 1) % 5))));
        });
    }

    private static @NotNull ItemStack levelsItem(int levels) {
        ItemStack item = named(Material.NETHERITE_INGOT, "Levels: " + levels + " (click for more)");
        item.setAmount(Math.max(1, levels));
        return item;
    }

    private static @NotNull String effectName(@NotNull PotionEffectType effect) {
        return effect.getKey().getKey().replace('_', ' ');
    }

    private static @NotNull ItemStack rulesBook() {
        ItemStack book = ItemStack.of(Material.WRITTEN_BOOK);
        book.editMeta(BookMeta.class, meta -> {
            meta.setTitle("Rules");
            meta.setAuthor("Aphrodite");
            meta.addPages(Component.text("1. Be nice."), Component.text("2. No griefing."),
                    Component.text("3. Have fun!"));
        });
        return book;
    }
}
