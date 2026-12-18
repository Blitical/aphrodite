package dev.blitical.aphrodite.testkit.defaults.showcase;

import dev.blitical.aphrodite.AphroditeProvider;
import dev.blitical.aphrodite.inventory.InventoryScreen;
import dev.blitical.aphrodite.inventory.Item;
import dev.blitical.aphrodite.inventory.ItemCell;
import dev.blitical.aphrodite.inventory.display.MapPicture;
import dev.blitical.aphrodite.inventory.display.MapPictureItem;
import dev.blitical.aphrodite.item.ItemBuilder;
import dev.blitical.aphrodite.layout.Canvas;
import dev.blitical.aphrodite.layout.Pane;
import dev.blitical.aphrodite.reactive.MutableSignal;
import dev.blitical.aphrodite.testkit.Scenario;
import dev.blitical.aphrodite.testkit.ScenarioContext;
import dev.blitical.aphrodite.testkit.ScenarioInfo;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

@ScenarioInfo(id = "packets", description = "A live title, a moving map picture, a lock and a drawn-over inventory",
        icon = Material.FILLED_MAP)
public final class PacketScenario implements Scenario {

    private static final byte BACKGROUND = 4 * 29 + 2;
    private static final byte STRIPE = 4 * 18 + 2;
    private static final int STRIPE_WIDTH = 16;

    private static final @NotNull InventoryScreen SCREEN = InventoryScreen.chest(3, Component.text("Packets"),
            ui -> {
                MutableSignal<Integer> seconds = ui.signal(0);
                MutableSignal<Boolean> unlocked = ui.signal(false);
                ui.interval(20, () -> seconds.update(count -> count + 1));

                // Changes every second without reopening, so the cursor stays where it is.
                ui.title(ui.computed(() -> Component.text("Open for " + seconds.get() + "s")));
                ui.closable(unlocked);

                ui.pane(Pane.filled(ItemBuilder.of(Material.GRAY_STAINED_GLASS_PANE).hideTooltip().element()));
                ui.slot(11, MapPictureItem.of(ui.computed(() -> stripe(seconds.get())))
                        .look(ItemBuilder.of(Material.FILLED_MAP)
                                .name(Component.text("Moving picture", NamedTextColor.AQUA))
                                .build()), 1);
                ui.slot(15, Item.of(ui.computed(() -> lockItem(unlocked.get())))
                        .with(Item.onClick(click -> unlocked.update(open -> !open))), 1);

                Canvas<ItemCell> below = ui.lowerInventory();
                below.pane(Pane.filled(ItemBuilder.of(Material.BLACK_STAINED_GLASS_PANE).hideTooltip().element()));
                below.set(4, 3, Item.of(ItemBuilder.of(Material.BARRIER)
                        .name(Component.text("Close", NamedTextColor.RED))
                        .lore(Component.text("Your items come back afterwards", NamedTextColor.GRAY))
                        .build())
                        .with(Item.onClick(click -> {
                            unlocked.set(true);
                            ui.close();
                        })), 1);
            });

    @Override
    public void run(@NotNull ScenarioContext context) {
        if (!AphroditeProvider.get().hasPacketEvents()) {
            context.player().sendMessage(Component.text("This demo needs PacketEvents", NamedTextColor.RED));
            return;
        }
        SCREEN.open(context.player());
    }

    private static @NotNull MapPicture stripe(int seconds) {
        byte[] colors = new byte[MapPicture.SIZE * MapPicture.SIZE];
        int start = seconds * STRIPE_WIDTH % MapPicture.SIZE;
        for (int y = 0; y < MapPicture.SIZE; y++) {
            for (int x = 0; x < MapPicture.SIZE; x++) {
                boolean inStripe = Math.floorMod(x - start, MapPicture.SIZE) < STRIPE_WIDTH;
                colors[y * MapPicture.SIZE + x] = inStripe ? STRIPE : BACKGROUND;
            }
        }
        return MapPicture.of(colors);
    }

    private static @NotNull ItemStack lockItem(boolean unlocked) {
        return ItemBuilder.of(unlocked ? Material.LIME_DYE : Material.RED_DYE)
                .name(Component.text(unlocked ? "Unlocked: Escape closes" : "Locked: Escape does nothing",
                        unlocked ? NamedTextColor.GREEN : NamedTextColor.RED))
                .lore(Component.text("Click to toggle", NamedTextColor.GRAY))
                .build();
    }
}
