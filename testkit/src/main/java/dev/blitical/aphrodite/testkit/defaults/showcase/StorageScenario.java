package dev.blitical.aphrodite.testkit.defaults.showcase;

import dev.blitical.aphrodite.AphroditeProvider;
import dev.blitical.aphrodite.inventory.ClickArea;
import dev.blitical.aphrodite.inventory.InventoryClick;
import dev.blitical.aphrodite.inventory.InventoryScreen;
import dev.blitical.aphrodite.inventory.Item;
import dev.blitical.aphrodite.inventory.storage.InputSlot;
import dev.blitical.aphrodite.inventory.storage.SlotRule;
import dev.blitical.aphrodite.inventory.storage.Storage;
import dev.blitical.aphrodite.inventory.storage.TransferRules;
import dev.blitical.aphrodite.item.ItemBuilder;
import dev.blitical.aphrodite.layout.Area;
import dev.blitical.aphrodite.layout.Pane;
import dev.blitical.aphrodite.layout.Position;
import dev.blitical.aphrodite.testkit.Scenario;
import dev.blitical.aphrodite.testkit.ScenarioContext;
import dev.blitical.aphrodite.testkit.ScenarioInfo;
import java.util.Objects;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

@ScenarioInfo(id = "storage", description = "A backpack every player shares, plus a fuel slot that takes 16 at most",
        icon = Material.CHEST)
public final class StorageScenario implements Scenario {

    private static final int COLUMNS = 9;
    private static final int ROWS = 3;

    private static @Nullable Storage backpack;
    private static @Nullable Storage fuel;

    private static final @NotNull InventoryScreen SCREEN = InventoryScreen.chest(5, Component.text("Shared backpack"),
            ui -> {
                Storage shared = backpack();
                Storage fuelSlot = fuel();
                ui.pane(Pane.filled(ItemBuilder.of(Material.GRAY_STAINED_GLASS_PANE).hideTooltip().element()));
                ui.pane(canvas -> {
                    for (int slot = 0; slot < shared.size(); slot++) {
                        canvas.set(slot % COLUMNS, slot / COLUMNS, InputSlot.of(shared, slot));
                    }
                }, Position.ORIGIN, Area.of(COLUMNS, ROWS), 1);

                ui.slot(39, Item.of(label()), 1);
                ui.slot(40, InputSlot.of(fuelSlot, 0), 1);

                ui.on(InventoryClick.class, TransferRules.into(fuelSlot));
                ui.on(InventoryClick.class, TransferRules.into(shared));
                // Lets players pick up and split their own stacks, so they can place them above by hand.
                ui.onUnhandled(InventoryClick.class, click -> {
                    if (click.area() == ClickArea.PLAYER) {
                        click.allowVanilla();
                    }
                });
            });

    @Override
    public void run(@NotNull ScenarioContext context) {
        SCREEN.open(context.player());
    }

    /// Created once, in the scope every viewer shares, so everyone sees the same items.
    private static synchronized @NotNull Storage backpack() {
        if (backpack == null) {
            backpack = Storage.create(AphroditeProvider.get().reactive().shared(), COLUMNS * ROWS);
        }
        return Objects.requireNonNull(backpack);
    }

    private static synchronized @NotNull Storage fuel() {
        if (fuel == null) {
            Storage created = Storage.create(AphroditeProvider.get().reactive().shared(), 1);
            created.rule(SlotRule.ANY.accepts(item -> item.getType().isFuel()).limit(16));
            fuel = created;
        }
        return Objects.requireNonNull(fuel);
    }

    private static @NotNull ItemStack label() {
        return ItemBuilder.of(Material.FURNACE)
                .name(Component.text("Fuel only, up to 16", NamedTextColor.GOLD))
                .lore(Component.text("Shift-click fuel from your inventory", NamedTextColor.GRAY))
                .build();
    }
}
