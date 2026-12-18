package dev.blitical.aphrodite.testkit.defaults;

import dev.blitical.aphrodite.event.Propagation;
import dev.blitical.aphrodite.event.lifecycle.ScreenCloseEvent;
import dev.blitical.aphrodite.inventory.InventoryScreen;
import dev.blitical.aphrodite.inventory.Item;
import dev.blitical.aphrodite.inventory.click.Clicks;
import dev.blitical.aphrodite.inventory.click.Feedback;
import dev.blitical.aphrodite.item.Heads;
import dev.blitical.aphrodite.item.ItemBuilder;
import dev.blitical.aphrodite.layout.Pane;
import dev.blitical.aphrodite.reactive.MutableSignal;
import dev.blitical.aphrodite.testkit.Scenario;
import dev.blitical.aphrodite.testkit.ScenarioContext;
import dev.blitical.aphrodite.testkit.ScenarioInfo;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

@ScenarioInfo(id = "item-helpers", description = "Item builders, heads, click filters, sounds and close reasons",
        icon = Material.PLAYER_HEAD)
public final class ItemHelpersScenario implements Scenario {

    private static final @NotNull UUID NOTCH = UUID.fromString("069a79f4-44e9-4726-a5be-fca90e38aaf5");

    private static final @NotNull InventoryScreen SCREEN = InventoryScreen.chest(3, Component.text("Item helpers"),
            ui -> {
                MutableSignal<Integer> score = ui.signal(0);
                ui.pane(Pane.filled(ItemBuilder.of(Material.GRAY_STAINED_GLASS_PANE).hideTooltip().element()));

                ui.slot(10, Heads.of(ui.viewer()).name(Component.text("You", NamedTextColor.AQUA)).element(), 1);
                ui.slot(11, Heads.of(NOTCH).name(Component.text("Looked up by the client")).element(), 1);
                ui.slot(13, Item.of(ui.computed(() -> scoreIcon(score.get())))
                        .with(Item.onClick(Clicks.plainLeft(), click -> score.update(current -> current + 1)))
                        .with(Item.onClick(Clicks.plainRight(), click -> score.update(current -> current - 1)))
                        .with(Item.onClick(Clicks.shift(), click -> score.set(0)))
                        .with(Feedback.sound(Clicks.shift(), Feedback.FAILURE))
                        .with(Feedback.sound(Clicks.shift().negate(), Feedback.CLICK)), 1);
                ui.slot(15, ItemBuilder.of(Material.LEATHER_CHESTPLATE)
                        .name(Component.text("Dyed and unbreakable", NamedTextColor.RED))
                        .color(Color.RED)
                        .unbreakable()
                        .glint(true)
                        .element(), 1);

                ui.on(ScreenCloseEvent.class, close -> {
                    close.viewer().sendMessage(Component.text("Closed because: " + close.reason(),
                            NamedTextColor.GRAY));
                    return Propagation.PASS;
                });
            });

    @Override
    public void run(@NotNull ScenarioContext context) {
        SCREEN.open(context.player());
    }

    private static @NotNull ItemStack scoreIcon(int score) {
        return ItemBuilder.of(Material.EMERALD)
                .amount(Math.clamp(score, 1, 64))
                .name(Component.text("Score: " + score, NamedTextColor.GREEN))
                .lore(Component.text("Left: +1, right: -1", NamedTextColor.GRAY),
                        Component.text("Shift: reset", NamedTextColor.GRAY))
                .build();
    }
}
