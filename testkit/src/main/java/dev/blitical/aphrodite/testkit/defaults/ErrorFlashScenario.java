package dev.blitical.aphrodite.testkit.defaults;

import dev.blitical.aphrodite.inventory.InventoryScreen;
import dev.blitical.aphrodite.inventory.Item;
import dev.blitical.aphrodite.reactive.time.Flash;
import dev.blitical.aphrodite.testkit.Scenario;
import dev.blitical.aphrodite.testkit.ScenarioContext;
import dev.blitical.aphrodite.testkit.ScenarioInfo;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

@ScenarioInfo(id = "error-flash", description = "An error shown in the lore for 3 seconds", icon = Material.BARRIER)
public final class ErrorFlashScenario implements Scenario {

    private static final long THREE_SECONDS = 60;

    private static final @NotNull InventoryScreen SCREEN = InventoryScreen.chest(3, Component.text("Shop"), ui -> {
        Flash<String> error = ui.flash(THREE_SECONDS);
        ui.slot(13, Item.of(diamond())
                .with(Item.loreWhen(error, message -> Component.text(message, NamedTextColor.RED)))
                .with(Item.onClick(click -> error.show("Not enough coins!"))));
    });

    @Override
    public void run(@NotNull ScenarioContext context) {
        SCREEN.open(context.player());
    }

    private static @NotNull ItemStack diamond() {
        ItemStack item = ItemStack.of(Material.DIAMOND);
        item.editMeta(meta -> meta.displayName(Component.text("Buy a diamond (1000 coins)", NamedTextColor.AQUA)));
        return item;
    }
}
