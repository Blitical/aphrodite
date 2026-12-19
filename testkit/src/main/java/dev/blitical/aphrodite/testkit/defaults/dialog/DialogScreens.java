package dev.blitical.aphrodite.testkit.defaults.dialog;

import dev.blitical.aphrodite.dialog.Body;
import dev.blitical.aphrodite.dialog.Button;
import dev.blitical.aphrodite.dialog.DialogInput;
import dev.blitical.aphrodite.dialog.DialogScreen;
import dev.blitical.aphrodite.event.Propagation;
import dev.blitical.aphrodite.event.lifecycle.ScreenCloseBlockedEvent;
import dev.blitical.aphrodite.inventory.InventoryScreen;
import dev.blitical.aphrodite.inventory.Item;
import dev.blitical.aphrodite.item.ItemBuilder;
import dev.blitical.aphrodite.reactive.MutableSignal;
import java.util.List;
import java.util.Locale;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

/// The screens of the dialog demo.
///
/// - The showcase has every kind of field, a live body and buttons that push other screens.
/// - The confirmation hands a result back, whether it was pushed by the showcase or by the chest.
/// - The countdown shows itself again every second, and goes back on its own.
final class DialogScreens {

    static final @NotNull DialogScreen CONFIRM = DialogScreen.of(Component.text("Are you sure?"), ui -> {
        ui.body(Component.text("Pick one. Escape counts as no."));
        ui.action(Button.of(Component.text("Yes", NamedTextColor.GREEN))
                .with(Button.onClick(click -> ui.finish(true))));
        ui.exit(Button.of(Component.text("No", NamedTextColor.RED))
                .with(Button.onClick(click -> ui.finish(false))));
    });

    static final @NotNull DialogScreen COUNTDOWN = DialogScreen.of(Component.text("Countdown"), ui -> {
        MutableSignal<Integer> left = ui.signal(5);
        ui.interval(20, () -> {
            if (left.peek() <= 1) {
                ui.back();
            } else {
                left.update(seconds -> seconds - 1);
            }
        });
        ui.body(Body.text(ui.computed(() -> Component.text("Going back in " + left.get() + "s"))));
        ui.exit(Button.of(Component.text("Back now")).with(Button.onClick(click -> ui.back())));
    });

    static final @NotNull InventoryScreen CHEST = InventoryScreen.chest(1, Component.text("Under a dialog"), ui -> {
        ui.slot(3, Item.of(icon(Material.ARROW, "Back to the dialog")).with(Item.onClick(click -> ui.back())));
        ui.slot(5, Item.of(icon(Material.PAPER, "Ask with a dialog")).with(Item.onClick(click ->
                ui.push(CONFIRM, Boolean.class, yes -> click.viewer().sendMessage(answer(yes))))));
    });

    static final @NotNull DialogScreen SHOWCASE = DialogScreen.of(Component.text("Dialog showcase"), ui -> {
        MutableSignal<Integer> clicks = ui.signal(0);
        MutableSignal<String> name = ui.signal("Steve");
        MutableSignal<Boolean> loud = ui.signal(false);
        MutableSignal<NamedTextColor> color = ui.signal(NamedTextColor.AQUA);
        MutableSignal<Float> volume = ui.signal(50f);
        MutableSignal<Boolean> locked = ui.signal(false);

        ui.body(Body.item(ItemStack.of(Material.DIAMOND)));
        ui.body(Body.text(ui.computed(() -> Component.text("Clicked " + clicks.get() + " times"))));
        ui.body(Body.text(ui.computed(() -> {
            String greeting = "Hello " + name.get() + (loud.get() ? "!" : ".");
            Component text = Component.text(loud.get() ? greeting.toUpperCase(Locale.ROOT) : greeting, color.get());
            return text.append(Component.text(" Volume " + Math.round(volume.get()) + "%", NamedTextColor.GRAY));
        })));

        ui.input(DialogInput.text(name, Component.text("Name")).maxLength(16));
        ui.input(DialogInput.toggle(loud, Component.text("Shout")));
        ui.input(DialogInput.choice(color, Component.text("Colour"), List.of(
                new DialogInput.Option<>(NamedTextColor.AQUA, Component.text("Aqua", NamedTextColor.AQUA)),
                new DialogInput.Option<>(NamedTextColor.GOLD, Component.text("Gold", NamedTextColor.GOLD)),
                new DialogInput.Option<>(NamedTextColor.RED, Component.text("Red", NamedTextColor.RED)))));
        ui.input(DialogInput.range(volume, Component.text("Volume"), 0, 100).step(5));

        ui.action(Button.of(Component.text("Count"))
                .with(Button.onClick(click -> clicks.update(count -> count + 1))));
        ui.action(Button.of(Component.text("Ask")).with(Button.onClick(click ->
                ui.push(CONFIRM, Boolean.class, yes -> click.viewer().sendMessage(answer(yes))))));
        ui.action(Button.of(Component.text("Open a chest")).with(Button.onClick(click -> ui.push(CHEST))));
        ui.action(Button.of(Component.text("Countdown")).with(Button.onClick(click -> ui.push(COUNTDOWN))));
        ui.action(Button.of(ui.computed(() -> Component.text(locked.get() ? "Unlock Escape" : "Lock Escape")))
                .with(Button.onClick(click -> locked.update(lock -> !lock))));
        ui.closable(ui.computed(() -> !locked.get()));
        ui.on(ScreenCloseBlockedEvent.class, blocked -> {
            blocked.viewer().sendActionBar(Component.text("Unlock it first!", NamedTextColor.RED));
            return Propagation.PASS;
        });
        ui.exit(Button.of(Component.text("Close")).with(Button.tooltip(Component.text("Escape clicks this too"))));
    });

    private DialogScreens() {
    }

    private static @NotNull Component answer(boolean yes) {
        return yes ? Component.text("You said yes", NamedTextColor.GREEN) : Component.text("You said no",
                NamedTextColor.RED);
    }

    private static @NotNull ItemStack icon(@NotNull Material material, @NotNull String name) {
        return ItemBuilder.of(material).name(Component.text(name, NamedTextColor.YELLOW)).build();
    }
}
