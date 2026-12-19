package dev.blitical.aphrodite.dialog;

import dev.blitical.aphrodite.element.Element;
import dev.blitical.aphrodite.element.Modifier;
import dev.blitical.aphrodite.event.Propagation;
import dev.blitical.aphrodite.reactive.Signal;
import java.util.Objects;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;

/// Ready-made elements and modifiers for **a dialog's buttons**.
///
/// ```java
/// ui.action(Button.of(Component.text("Save")).with(Button.onClick(click -> save())));
/// ui.exit(Button.of(Component.text("Cancel")));
/// ```
public final class Button {

    private Button() {
    }

    /// A button that always shows `label`.
    public static @NotNull Element<ButtonCell> of(@NotNull Component label) {
        Signal<ButtonCell> shown = Signal.constant(ButtonCell.of(label));
        return context -> shown;
    }

    /// A button that shows whatever `label` currently holds.
    public static @NotNull Element<ButtonCell> of(@NotNull Signal<Component> label) {
        Objects.requireNonNull(label, "label");
        return context -> context.computed(() -> ButtonCell.of(label.get()));
    }

    /// Runs `action` when the button is clicked, and **consumes** the click.
    public static @NotNull Modifier<ButtonCell> onClick(@NotNull Consumer<? super DialogClick> action) {
        Objects.requireNonNull(action, "action");
        return Modifier.on(DialogClick.class, click -> {
            action.accept(click);
            return Propagation.CONSUME;
        });
    }

    /// Shows `tooltip` when the button is hovered.
    public static @NotNull Modifier<ButtonCell> tooltip(@NotNull Component tooltip) {
        Objects.requireNonNull(tooltip, "tooltip");
        return Modifier.mapping(cell -> cell instanceof ButtonCell.Shown shown ? shown.withTooltip(tooltip) : cell);
    }

    /// Leaves the button out of the dialog **while `visible` is `false`**.
    public static @NotNull Modifier<ButtonCell> visibleWhen(@NotNull Signal<Boolean> visible) {
        Objects.requireNonNull(visible, "visible");
        return Modifier.mapping(cell -> visible.get() ? cell : ButtonCell.pass());
    }
}
