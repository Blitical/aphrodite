package dev.blitical.aphrodite.testkit.defaults.showcase;

import dev.blitical.aphrodite.element.Modifier;
import dev.blitical.aphrodite.event.Propagation;
import dev.blitical.aphrodite.inventory.ClickArea;
import dev.blitical.aphrodite.inventory.InventoryClick;
import dev.blitical.aphrodite.inventory.InventoryScreen;
import dev.blitical.aphrodite.inventory.Item;
import dev.blitical.aphrodite.inventory.click.Feedback;
import dev.blitical.aphrodite.inventory.click.InventoryDrag;
import dev.blitical.aphrodite.inventory.input.ChatPrompt;
import dev.blitical.aphrodite.inventory.input.SignPrompt;
import dev.blitical.aphrodite.inventory.input.TextInput;
import dev.blitical.aphrodite.item.ItemBuilder;
import dev.blitical.aphrodite.layout.Pane;
import dev.blitical.aphrodite.reactive.MutableSignal;
import dev.blitical.aphrodite.testkit.Scenario;
import dev.blitical.aphrodite.testkit.ScenarioContext;
import dev.blitical.aphrodite.testkit.ScenarioInfo;
import java.util.Set;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

@ScenarioInfo(id = "text-input", description = "Typing on signs and in chat, and drags across the screen",
        icon = Material.OAK_SIGN)
public final class TextInputScenario implements Scenario {

    private static final int DROP_ZONE_START = 23;
    private static final int DROP_ZONE_END = 26;

    private static final @NotNull InventoryScreen SCREEN = InventoryScreen.chest(3, Component.text("Text input"),
            ui -> {
                TextInput input = TextInput.of(ui);
                MutableSignal<String> name = ui.signal("Unnamed");
                MutableSignal<Integer> amount = ui.signal(1);
                MutableSignal<Integer> drags = ui.signal(0);
                ui.pane(Pane.filled(ItemBuilder.of(Material.GRAY_STAINED_GLASS_PANE).hideTooltip().element()));

                ui.slot(11, Item.of(ui.computed(() -> nameIcon(name.get())))
                        .with(Item.onClick(click -> input.chat(ChatPrompt.of(Component.text(
                                        "Type a new name, or 'cancel'", NamedTextColor.YELLOW)).timeout(20 * 30))
                                .thenAccept(name::set)))
                        .with(Feedback.sound(Feedback.CLICK)), 1);
                ui.slot(13, Item.of(ui.computed(() -> amountIcon(amount.get())))
                        .with(Item.onClick(click -> input.sign(SignPrompt.of("", "^^^^^^^^", "Enter an amount", ""))
                                .thenAccept(lines -> amount.set(parseAmount(lines.getFirst(), amount.peek())))))
                        .with(Feedback.sound(Feedback.CLICK)), 1);
                ui.slot(15, Item.of(ui.computed(() -> dragIcon(drags.get()))), 1);
                // Clients only drag over empty slots or ones holding the same item, so the drop zone is empty.
                for (int slot = DROP_ZONE_START; slot < DROP_ZONE_END; slot++) {
                    int zoneSlot = slot;
                    ui.slot(slot, Item.of(ItemStack.empty()).with(Modifier.on(InventoryDrag.class, drag -> {
                        // Each slot hears the drag, so only the first one in the zone counts it.
                        if (zoneSlot == firstInDropZone(drag.rawSlots())) {
                            drags.update(count -> count + 1);
                        }
                        return Propagation.CONSUME;
                    })), 1);
                }
                // Lets players pick up their own stacks, so they have something to drag.
                ui.onUnhandled(InventoryClick.class, click -> {
                    if (click.area() == ClickArea.PLAYER) {
                        click.allowVanilla();
                    }
                });
            });

    private static int firstInDropZone(@NotNull Set<Integer> rawSlots) {
        int first = DROP_ZONE_END;
        for (int rawSlot : rawSlots) {
            if (rawSlot >= DROP_ZONE_START && rawSlot < first) {
                first = rawSlot;
            }
        }
        return first;
    }

    @Override
    public void run(@NotNull ScenarioContext context) {
        SCREEN.open(context.player());
    }

    private static int parseAmount(@NotNull String typed, int fallback) {
        try {
            return Math.clamp(Integer.parseInt(typed.strip()), 1, 64);
        } catch (NumberFormatException exception) {
            return fallback;
        }
    }

    private static @NotNull ItemStack nameIcon(@NotNull String name) {
        return ItemBuilder.of(Material.NAME_TAG)
                .name(Component.text(name, NamedTextColor.AQUA))
                .lore(Component.text("Click to rename in chat", NamedTextColor.GRAY))
                .build();
    }

    private static @NotNull ItemStack amountIcon(int amount) {
        return ItemBuilder.of(Material.GOLD_NUGGET)
                .amount(amount)
                .name(Component.text("Amount: " + amount, NamedTextColor.GOLD))
                .lore(Component.text("Click to type a number on a sign", NamedTextColor.GRAY))
                .build();
    }

    private static @NotNull ItemStack dragIcon(int drags) {
        return ItemBuilder.of(Material.HOPPER)
                .name(Component.text("Dragged across " + drags + " times", NamedTextColor.GREEN))
                .lore(Component.text("Drag a stack across the empty slots below", NamedTextColor.GRAY))
                .build();
    }
}
