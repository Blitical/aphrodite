package dev.blitical.aphrodite.testkit.defaults.menus;

import dev.blitical.aphrodite.inventory.InventoryScreen;
import dev.blitical.aphrodite.inventory.Item;
import dev.blitical.aphrodite.testkit.Scenario;
import dev.blitical.aphrodite.testkit.ScenarioContext;
import dev.blitical.aphrodite.testkit.ScenarioInfo;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.jetbrains.annotations.NotNull;

/// A picker for **every kind of window**: click one to open its demo.
@ScenarioInfo(id = "menus", description = "Try every kind of window", icon = Material.CRAFTING_TABLE)
public final class MenusScenario implements Scenario {

    private final @NotNull InventoryScreen picker = createPicker();

    @Override
    public void run(@NotNull ScenarioContext context) {
        picker.open(context.player());
    }

    private static @NotNull InventoryScreen createPicker() {
        List<MenuDemo> demos = new ArrayList<>(WorkstationDemos.all());
        demos.addAll(InteractiveDemos.all());
        return InventoryScreen.chest(3, Component.text("Pick a window"), ui -> {
            for (int slot = 0; slot < demos.size(); slot++) {
                MenuDemo demo = demos.get(slot);
                ui.slot(slot, Item.of(MenuDemo.named(demo.icon(), demo.name()))
                        .with(Item.onClick(click -> demo.screen().open(ui.viewer()))));
            }
        });
    }
}
