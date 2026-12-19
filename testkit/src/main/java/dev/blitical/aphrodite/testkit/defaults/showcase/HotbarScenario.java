package dev.blitical.aphrodite.testkit.defaults.showcase;

import dev.blitical.aphrodite.AphroditeProvider;
import dev.blitical.aphrodite.hotbar.HotbarScreen;
import dev.blitical.aphrodite.hotbar.HotbarUse;
import dev.blitical.aphrodite.inventory.InventoryScreen;
import dev.blitical.aphrodite.inventory.Item;
import dev.blitical.aphrodite.inventory.display.MapPicture;
import dev.blitical.aphrodite.inventory.display.MapPictureItem;
import dev.blitical.aphrodite.item.ItemBuilder;
import dev.blitical.aphrodite.reactive.MutableSignal;
import dev.blitical.aphrodite.testkit.Scenario;
import dev.blitical.aphrodite.testkit.ScenarioContext;
import dev.blitical.aphrodite.testkit.ScenarioInfo;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.jetbrains.annotations.NotNull;

@ScenarioInfo(id = "hotbar", description = "A hotbar drawn over your own, with a live map in hand",
        icon = Material.COMPASS)
public final class HotbarScenario implements Scenario {

    /// Map colour ids cycled through by the picture, one per second.
    private static final byte @NotNull [] COLORS = {18, 30, 50, 74, 102};

    private static final @NotNull InventoryScreen MENU = InventoryScreen.hopper(Component.text("Hidden hotbar"),
            ui -> ui.slot(2, Item.of(ItemBuilder.of(Material.LIME_DYE)
                    .name(Component.text("The hotbar comes back when this closes", NamedTextColor.GREEN))
                    .build())
                    .with(Item.onClick(click -> ui.close()))));

    private static final @NotNull HotbarScreen HOTBAR = HotbarScreen.of(ui -> {
        MutableSignal<Integer> uses = ui.signal(0);
        MutableSignal<Integer> seconds = ui.signal(0);
        ui.interval(20, () -> seconds.update(count -> count + 1));

        ui.slot(0, Item.of(ItemBuilder.of(Material.CHEST)
                .name(Component.text("Open a window", NamedTextColor.GOLD))
                .lore(Component.text("Right-click: the hotbar hides while it is open", NamedTextColor.GRAY))
                .build())
                .with(Item.onUse(use -> MENU.open(use.viewer()))));

        ui.slot(2, Item.of(ui.computed(() -> ItemBuilder.of(Material.CLOCK)
                .name(Component.text("Used " + uses.get() + " times", NamedTextColor.YELLOW))
                .lore(Component.text("Right-click, left-click, drop or swap hands", NamedTextColor.GRAY))
                .build()))
                .with(Item.onUse(use -> {
                    uses.update(count -> count + 1);
                    describe(use);
                })));

        ui.slot(4, MapPictureItem.of(ui.computed(() -> MapPicture.filled(COLORS[seconds.get() % COLORS.length])))
                .look(ItemBuilder.of(Material.FILLED_MAP)
                        .name(Component.text("Hold me: a picture only you can see", NamedTextColor.AQUA))
                        .build()));

        ui.slot(6, Item.of(ui.computed(() -> ItemBuilder.of(Material.SPYGLASS)
                .name(Component.text("You hold slot " + ui.heldSlot().get(), NamedTextColor.LIGHT_PURPLE))
                .build())));

        ui.slot(8, Item.of(ItemBuilder.of(Material.BARRIER)
                .name(Component.text("Give my hotbar back", NamedTextColor.RED))
                .build())
                .with(Item.onUse(use -> ui.close())));
    });

    @Override
    public void run(@NotNull ScenarioContext context) {
        if (!AphroditeProvider.get().hasPacketEvents()) {
            context.player().sendMessage(Component.text("This demo needs PacketEvents", NamedTextColor.RED));
            return;
        }
        HOTBAR.open(context.player());
    }

    private static void describe(@NotNull HotbarUse use) {
        use.viewer().sendActionBar(Component.text(use.action() + " on slot " + use.slot(), NamedTextColor.YELLOW));
    }
}
