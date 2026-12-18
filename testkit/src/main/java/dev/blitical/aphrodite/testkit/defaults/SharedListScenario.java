package dev.blitical.aphrodite.testkit.defaults;

import dev.blitical.aphrodite.AphroditeProvider;
import dev.blitical.aphrodite.inventory.InventoryScreen;
import dev.blitical.aphrodite.inventory.Item;
import dev.blitical.aphrodite.layout.Area;
import dev.blitical.aphrodite.layout.Position;
import dev.blitical.aphrodite.layout.pane.ListPane;
import dev.blitical.aphrodite.reactive.MutableSignal;
import dev.blitical.aphrodite.testkit.Scenario;
import dev.blitical.aphrodite.testkit.ScenarioContext;
import dev.blitical.aphrodite.testkit.ScenarioInfo;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// Every viewer sees **the same list**: it lives in the global domain, outside the screen setup.
@ScenarioInfo(id = "shared-list", description = "A list shared by every viewer; click to remove", icon = Material.CHEST)
public final class SharedListScenario implements Scenario {

    private static final @NotNull List<String> FRUITS =
            List.of("Apple", "Banana", "Cherry", "Grape", "Lemon", "Mango", "Melon", "Orange", "Peach", "Pear");

    private @Nullable InventoryScreen screen;

    @Override
    public synchronized void run(@NotNull ScenarioContext context) {
        InventoryScreen shared = screen;
        if (shared == null) {
            shared = createScreen();
            screen = shared;
        }
        shared.open(context.player());
    }

    private static @NotNull InventoryScreen createScreen() {
        MutableSignal<List<String>> fruits = AphroditeProvider.get().shared().signal(FRUITS);

        return InventoryScreen.chest(3, Component.text("Shared fruit list"), ui -> {
            ui.pane(ListPane.ofItems(fruits, fruit -> fruit, fruit -> Item.of(named(Material.APPLE, fruit))
                    .with(Item.onClick(click -> {
                        fruits.update(current -> current.stream().filter(other -> !other.equals(fruit)).toList());
                    }))), Position.ORIGIN, Area.of(9, 2));
            ui.slot(22, Item.of(named(Material.WATER_BUCKET, "Refill")).with(Item.onClick(click -> {
                fruits.set(FRUITS);
            })));
        });
    }

    private static @NotNull ItemStack named(@NotNull Material material, @NotNull String name) {
        ItemStack item = ItemStack.of(material);
        item.editMeta(meta -> meta.displayName(Component.text(name, NamedTextColor.GOLD)));
        return item;
    }
}
