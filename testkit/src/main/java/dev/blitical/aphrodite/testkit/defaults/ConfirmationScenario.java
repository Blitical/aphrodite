package dev.blitical.aphrodite.testkit.defaults;

import dev.blitical.aphrodite.inventory.InventoryScreen;
import dev.blitical.aphrodite.inventory.Item;
import dev.blitical.aphrodite.reactive.Signal;
import dev.blitical.aphrodite.reactive.time.Flash;
import dev.blitical.aphrodite.testkit.Scenario;
import dev.blitical.aphrodite.testkit.ScenarioContext;
import dev.blitical.aphrodite.testkit.ScenarioInfo;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;

@ScenarioInfo(id = "confirmation", description = "Confirmation with 3 second countdown", icon = Material.GREEN_CONCRETE)
public final class ConfirmationScenario implements Scenario {

    private static final long WAIT_TICKS = 3 * 20;
    private static final long ARMED_TICKS = 15 * 20;

    private static final long FRESH_PROMPT_TICKS = 10;

    private static final @NotNull InventoryScreen SCREEN = InventoryScreen.chest(3,
            Component.text("Destructive Action"), ui -> {
        Flash<Boolean> wait = ui.flash(WAIT_TICKS);
        Flash<Boolean> armed = ui.flash(ARMED_TICKS);
        wait.onFinish(() -> armed.show(true));

        Signal<Long> seconds = ui.computed(() -> (wait.remaining().get() + 19) / 20);
        Signal<Optional<Component>> prompt = ui.computed(() -> {
            if (wait.get().isPresent()) {
                TextComponent output = Component.text()
                        .append(Component.text("Please wait ", NamedTextColor.RED))
                        .append(Component.text(seconds.get(), NamedTextColor.GRAY))
                        .append(Component.text(" seconds"))
                        .build();
                return Optional.of(output);
            }
            return armed.get().map(_ -> Component.text("Click to confirm", NamedTextColor.GRAY));
        });

        // The debounce ignores clicks until the "Click to confirm" prompt has been on screen for a moment, so a
        // click sent before the player saw it can't confirm.
        ui.slot(13, Item.of(confirmButton())
                .with(Item.loreWhen(prompt))
                .with(Item.onClick(click -> {
                    if (armed.isRunning()) {
                        armed.stop();
                        click.viewer().sendMessage("Deleted!");
                    } else if (!wait.isRunning()) {
                        wait.show(true);
                    }
                }))
                .with(Item.debounce(FRESH_PROMPT_TICKS)));
    });

    @Override
    public void run(@NotNull ScenarioContext context) {
        SCREEN.open(context.player());
    }

    private static @NotNull ItemStack confirmButton() {
        ItemStack item = ItemStack.of(Material.GREEN_CONCRETE);
        item.editMeta(meta -> meta.displayName(Component.text("Confirm Deletion", NamedTextColor.RED)));
        return item;
    }
}
