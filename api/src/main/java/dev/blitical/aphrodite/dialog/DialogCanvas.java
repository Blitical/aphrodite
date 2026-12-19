package dev.blitical.aphrodite.dialog;

import dev.blitical.aphrodite.element.Element;
import dev.blitical.aphrodite.element.RenderContext;
import dev.blitical.aphrodite.flow.ScreenNavigator;
import dev.blitical.aphrodite.reactive.Signal;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;

/// What a [DialogScreen]'s setup fills: **the body, the fields and the buttons**, each shown in the order added.
///
/// - The body comes first, then the fields, then the buttons. Parts that draw a pass are left out.
/// - Buttons added with [#action(Element)] sit in a grid. The [exit button](#exit(Element)) sits below them, and
///   pressing Escape clicks it.
/// - With no buttons at all, the dialog shows one exit button labelled "Done".
/// - It is also a [ScreenNavigator], so a dialog can push inventory screens or other dialogs, and finish with a
///   result.
/// - Everything here runs on the viewer's own thread.
///
/// ```java
/// DialogScreen rename = DialogScreen.of(Component.text("Rename"), ui -> {
///     MutableSignal<String> name = ui.signal(pet.name());
///     ui.body(Body.text(ui.computed(() -> Component.text("Preview: " + name.get()))));
///     ui.input(DialogInput.text(name, Component.text("Name")).maxLength(16));
///     ui.action(Button.of(Component.text("Save")).with(Button.onClick(click -> {
///         pet.rename(name.get());
///         ui.close();
///     })));
///     ui.exit(Button.of(Component.text("Cancel")));
/// });
/// ```
public interface DialogCanvas extends RenderContext, ScreenNavigator {

    /// Adds a part of the body, below the ones added before.
    ///
    /// @throws IllegalStateException if called from another thread
    void body(@NotNull Element<BodyCell> element);

    /// Adds a paragraph of `text` to the body.
    ///
    /// @throws IllegalStateException if called from another thread
    default void body(@NotNull Component text) {
        body(Body.text(text));
    }

    /// Adds a field, below the ones added before.
    ///
    /// @throws IllegalStateException if called from another thread
    void input(@NotNull DialogInput<?> input);

    /// Adds a button to the grid, after the ones added before.
    ///
    /// @throws IllegalStateException if called from another thread
    void action(@NotNull Element<ButtonCell> button);

    /// Sets the exit button, which pressing Escape clicks too, replacing the one set before.
    ///
    /// - With exactly one [action](#action(Element)), the two sit side by side, like "Yes" and "No".
    /// - Clicking it closes the dialog once its handlers ran, unless they navigated or the dialog is
    ///   [locked](#closable(Signal)). Handlers that want to go back instead call [#back()].
    /// - **Its handlers run even while the dialog is locked**, so one that navigates, like a "Back" button, still
    ///   works. Only the closing that follows when nothing navigated is held back.
    ///
    /// @throws IllegalStateException if called from another thread
    void exit(@NotNull Element<ButtonCell> button);

    /// How many buttons sit side by side in the grid. 2 unless you change it.
    ///
    /// @throws IllegalArgumentException if `columns` is below 1
    /// @throws IllegalStateException if called from another thread
    void columns(int columns);

    /// Runs `fallback` for events of `type` that **no handler consumed**. See
    /// [dev.blitical.aphrodite.inventory.InventoryCanvas#onUnhandled(Class, Consumer)].
    ///
    /// @throws IllegalStateException if called from another thread
    <E> void onUnhandled(@NotNull Class<E> type, @NotNull Consumer<? super E> fallback);

    /// Makes the title **follow `title`**, replacing the screen's fixed title.
    ///
    /// @throws IllegalStateException if called from another thread
    void title(@NotNull Signal<Component> title);

    /// Whether the player may close the dialog themselves, with Escape or the exit button. While it is `false`,
    /// Escape does nothing, and the exit button only runs its handlers.
    ///
    /// @throws IllegalStateException if called from another thread
    void closable(@NotNull Signal<Boolean> closable);

    default void closable(boolean closable) {
        closable(Signal.constant(closable));
    }

    /// Closes the dialog as soon as `condition` is `true`.
    ///
    /// @throws IllegalStateException if called from another thread
    void closeWhen(@NotNull Signal<Boolean> condition);

    /// Closes the dialog, and the screens below it.
    ///
    /// @throws IllegalStateException if called from another thread
    void close();
}
