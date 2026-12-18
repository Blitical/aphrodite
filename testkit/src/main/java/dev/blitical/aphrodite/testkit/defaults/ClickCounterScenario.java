package dev.blitical.aphrodite.testkit.defaults;

import dev.blitical.aphrodite.inventory.InventoryScreen;
import dev.blitical.aphrodite.inventory.Item;
import dev.blitical.aphrodite.reactive.MutableSignal;
import dev.blitical.aphrodite.testkit.Scenario;
import dev.blitical.aphrodite.testkit.ScenarioContext;
import dev.blitical.aphrodite.testkit.ScenarioInfo;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

@ScenarioInfo(id = "click-counter", description = "One slot that counts its clicks", icon = Material.LEVER)
public final class ClickCounterScenario implements Scenario {

    private static final @NotNull InventoryScreen SCREEN = InventoryScreen.chest(3, Component.text("Click counter"),
            ui -> {
                MutableSignal<Integer> clicks = ui.signal(0);
                ui.slot(13, Item.of(ui.computed(() -> counter(clicks.get())))
                        .with(Item.onClick(click -> clicks.update(count -> count + 1))));
            });

    @Override
    public void run(@NotNull ScenarioContext context) {
        SCREEN.open(context.player());
    }

    private static @NotNull ItemStack counter(int clicks) {
        ItemStack item = ItemStack.of(Material.EMERALD, Math.clamp(clicks, 1, 64));
        item.editMeta(meta -> meta.displayName(Component.text("Clicked " + clicks + " times", NamedTextColor.GREEN)));
        return item;
    }
}
