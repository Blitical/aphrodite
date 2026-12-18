package dev.blitical.aphrodite.testkit.defaults.showcase;

import dev.blitical.aphrodite.inventory.InventoryScreen;
import dev.blitical.aphrodite.inventory.Item;
import dev.blitical.aphrodite.inventory.ItemCell;
import dev.blitical.aphrodite.inventory.click.Feedback;
import dev.blitical.aphrodite.item.ItemBuilder;
import dev.blitical.aphrodite.layout.Area;
import dev.blitical.aphrodite.layout.Pane;
import dev.blitical.aphrodite.layout.Position;
import dev.blitical.aphrodite.layout.pane.SwitchPane;
import dev.blitical.aphrodite.layout.reveal.RevealOrder;
import dev.blitical.aphrodite.reactive.MutableSignal;
import dev.blitical.aphrodite.testkit.Scenario;
import dev.blitical.aphrodite.testkit.ScenarioContext;
import dev.blitical.aphrodite.testkit.ScenarioInfo;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

@ScenarioInfo(id = "reveal", description = "Reveal animations and items that load in the background",
        icon = Material.SPYGLASS)
public final class RevealScenario implements Scenario {

    private static final @NotNull List<RevealOrder> ORDERS = List.of(RevealOrder.cells(), RevealOrder.columns(),
            RevealOrder.diagonal(), RevealOrder.fromCenter());
    private static final @NotNull List<String> ORDER_NAMES = List.of("Cells", "Columns", "Diagonal", "From centre");

    private static final @NotNull InventoryScreen SCREEN = InventoryScreen.chest(6, Component.text("Reveal"), ui -> {
        MutableSignal<Integer> order = ui.signal(0);
        ui.pane(SwitchPane.of(order, (index, context) -> grid()
                        .reveal(Item.reveal(2)
                                .order(ORDERS.get(index))
                                .placeholder(ItemCell.item(cover()))
                                .blocking())),
                Position.ORIGIN, Area.of(9, 5));

        ui.slot(49, Item.of(ui.computed(() -> orderIcon(order.get())))
                .with(Item.onClick(click -> order.update(index -> (index + 1) % ORDERS.size())))
                .with(Feedback.sound(Feedback.PAGE)), 1);
    });

    @Override
    public void run(@NotNull ScenarioContext context) {
        SCREEN.open(context.player());
    }

    /// Every cell loads its own price, taking up to two seconds.
    private static @NotNull Pane<ItemCell> grid() {
        return canvas -> {
            for (int y = 0; y < canvas.height(); y++) {
                for (int x = 0; x < canvas.width(); x++) {
                    canvas.set(x, y, Item.await(RevealScenario::loadPrice, Item.of(loading()),
                            price -> Item.of(priced(price)), error -> Item.of(new ItemStack(Material.BARRIER))));
                }
            }
        };
    }

    private static @NotNull CompletableFuture<Integer> loadPrice() {
        long delay = ThreadLocalRandom.current().nextLong(Duration.ofSeconds(2).toMillis());
        return CompletableFuture.supplyAsync(() -> ThreadLocalRandom.current().nextInt(1, 100),
                CompletableFuture.delayedExecutor(delay, TimeUnit.MILLISECONDS));
    }

    private static @NotNull ItemStack cover() {
        return ItemBuilder.of(Material.BLACK_STAINED_GLASS_PANE).hideTooltip().build();
    }

    private static @NotNull ItemStack loading() {
        return ItemBuilder.of(Material.CLOCK).name(Component.text("Loading...", NamedTextColor.GRAY)).build();
    }

    private static @NotNull ItemStack priced(int price) {
        return ItemBuilder.of(Material.EMERALD)
                .amount(Math.min(price, 64))
                .name(Component.text(price + " emeralds", NamedTextColor.GREEN))
                .build();
    }

    private static @NotNull ItemStack orderIcon(int index) {
        return ItemBuilder.of(Material.COMPASS)
                .name(Component.text("Order: " + ORDER_NAMES.get(index), NamedTextColor.YELLOW))
                .lore(Component.text("Click to replay with the next order", NamedTextColor.GRAY))
                .build();
    }
}
