package dev.blitical.aphrodite.testkit.defaults.stack;

import dev.blitical.aphrodite.element.Element;
import dev.blitical.aphrodite.event.Propagation;
import dev.blitical.aphrodite.event.lifecycle.ScreenCloseBlockedEvent;
import dev.blitical.aphrodite.inventory.InventoryCanvas;
import dev.blitical.aphrodite.inventory.InventoryClick;
import dev.blitical.aphrodite.inventory.InventoryScreen;
import dev.blitical.aphrodite.inventory.Item;
import dev.blitical.aphrodite.inventory.ItemCell;
import dev.blitical.aphrodite.inventory.click.Feedback;
import dev.blitical.aphrodite.inventory.menu.MenuKind;
import dev.blitical.aphrodite.inventory.navigation.NavButtons;
import dev.blitical.aphrodite.item.ItemBuilder;
import dev.blitical.aphrodite.layout.Pane;
import dev.blitical.aphrodite.reactive.MutableSignal;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

/// The screens of the stack demo.
///
/// - The hub's clock **keeps updating while a screen is pushed over it**. The frozen screen's clock item stops
///   updating, then catches up on the time its timer kept counting once the screen shows again.
/// - The confirm screen hands a result back to the hub.
/// - The rules screen can't be closed for five seconds.
final class StackScreens {

    static final @NotNull InventoryScreen CONFIRM = InventoryScreen.chest(3, Component.text("Are you sure?"), ui -> {
        background(ui, Material.GRAY_STAINED_GLASS_PANE);
        ui.slot(11, button(Material.LIME_WOOL, "Yes", NamedTextColor.GREEN, click -> ui.finish(true)), 1);
        ui.slot(15, button(Material.RED_WOOL, "No", NamedTextColor.RED, click -> ui.finish(false)), 1);
    });

    static final @NotNull InventoryScreen RULES = InventoryScreen.builder(MenuKind.chest(3))
            .title(Component.text("Read the rules"))
            .closable(false)
            .setup(ui -> {
                background(ui, Material.BLACK_STAINED_GLASS_PANE);
                MutableSignal<Integer> waited = ui.signal(0);
                ui.interval(20, () -> waited.update(seconds -> seconds + 1));
                ui.closable(ui.computed(() -> waited.get() >= 5));
                ui.slot(13, Item.of(ui.computed(() -> rulesIcon(waited.get())))
                        .with(Item.onClick(click -> ui.back())), 1);
                ui.on(ScreenCloseBlockedEvent.class, blocked -> {
                    blocked.viewer().sendActionBar(Component.text("Read the rules first!", NamedTextColor.RED));
                    Feedback.play(blocked.viewer(), Feedback.FAILURE);
                    return Propagation.PASS;
                });
            })
            .build();

    static final @NotNull InventoryScreen FROZEN = InventoryScreen.builder(MenuKind.chest(3))
            .title(Component.text("Frozen while covered"))
            .freezeWhilePaused()
            .setup(ui -> {
                background(ui, Material.LIGHT_BLUE_STAINED_GLASS_PANE);
                clock(ui, 11);
                ui.slot(15, button(Material.LADDER, "Push a level", NamedTextColor.AQUA,
                        click -> ui.push(level(1))), 1);
                ui.slot(18, NavButtons.back(arrow("Back")), 1);
            })
            .build();

    static final @NotNull InventoryScreen HUB = InventoryScreen.chest(3, Component.text("Screen stack"), ui -> {
        background(ui, Material.GRAY_STAINED_GLASS_PANE);
        MutableSignal<Integer> bought = ui.signal(0);
        clock(ui, 10);
        ui.slot(12, Item.of(ui.computed(() -> ItemBuilder.of(Material.DIAMOND)
                        .amount(Math.clamp(bought.get(), 1, 64))
                        .name(Component.text("Buy a diamond (" + bought.get() + " bought)", NamedTextColor.AQUA))
                        .build()))
                .with(Item.onClick(click -> ui.push(CONFIRM, Boolean.class, confirmed -> {
                    if (confirmed) {
                        bought.update(count -> count + 1);
                    }
                }))), 1);
        ui.slot(13, button(Material.LADDER, "Push a level", NamedTextColor.WHITE, click -> ui.push(level(1))), 1);
        ui.slot(14, button(Material.ICE, "Open a frozen screen", NamedTextColor.AQUA, click -> ui.push(FROZEN)), 1);
        ui.slot(16, button(Material.WRITABLE_BOOK, "Read the rules (locked)", NamedTextColor.GOLD,
                click -> ui.push(RULES)), 1);
    });

    private StackScreens() {
    }

    private static @NotNull InventoryScreen level(int depth) {
        return InventoryScreen.chest(3, Component.text("Level " + depth), ui -> {
            background(ui, Material.WHITE_STAINED_GLASS_PANE);
            ui.slot(11, button(Material.LADDER, "Deeper", NamedTextColor.WHITE,
                    click -> ui.push(level(depth + 1))), 1);
            ui.slot(13, button(Material.COMPASS, "Home", NamedTextColor.YELLOW, click -> ui.home()), 1);
            ui.slot(15, button(Material.ENDER_PEARL, "Replace with a sibling", NamedTextColor.LIGHT_PURPLE,
                    click -> ui.replace(level(depth))), 1);
            ui.slot(18, NavButtons.back(arrow("Back")), 1);
        });
    }

    private static void clock(@NotNull InventoryCanvas ui, int slot) {
        MutableSignal<Integer> seconds = ui.signal(0);
        ui.interval(20, () -> seconds.update(count -> count + 1));
        ui.slot(slot, Item.of(ui.computed(() -> ItemBuilder.of(Material.CLOCK)
                .name(Component.text("Open for " + seconds.get() + "s", NamedTextColor.YELLOW))
                .build())), 1);
    }

    private static void background(@NotNull InventoryCanvas ui, @NotNull Material pane) {
        ui.pane(Pane.filled(ItemBuilder.of(pane).hideTooltip().element()));
    }

    private static @NotNull Element<ItemCell> button(@NotNull Material material, @NotNull String name,
            @NotNull NamedTextColor color, @NotNull Consumer<? super InventoryClick> action) {
        return ItemBuilder.of(material).name(Component.text(name, color)).element()
                .with(Item.onClick(action))
                .with(Feedback.sound(Feedback.CLICK));
    }

    private static @NotNull ItemStack arrow(@NotNull String name) {
        return ItemBuilder.of(Material.ARROW).name(Component.text(name, NamedTextColor.YELLOW)).build();
    }

    private static @NotNull ItemStack rulesIcon(int waited) {
        boolean done = waited >= 5;
        return ItemBuilder.of(done ? Material.LIME_DYE : Material.GRAY_DYE)
                .name(Component.text(done ? "Accept" : "Wait " + (5 - waited) + "s", done
                        ? NamedTextColor.GREEN : NamedTextColor.GRAY))
                .lore(Component.text("Escape doesn't work until then", NamedTextColor.DARK_GRAY))
                .build();
    }

}
