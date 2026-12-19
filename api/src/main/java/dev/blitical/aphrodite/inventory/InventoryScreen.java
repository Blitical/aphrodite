package dev.blitical.aphrodite.inventory;

import dev.blitical.aphrodite.AphroditeProvider;
import dev.blitical.aphrodite.Screen;
import dev.blitical.aphrodite.flow.ScreenOptions;
import dev.blitical.aphrodite.inventory.menu.MenuControls;
import dev.blitical.aphrodite.inventory.menu.MenuKind;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/// A reusable inventory [Screen]. **Create it once, open it for as many players as you like.**
///
/// - Each [#open(Player)] gives that viewer their own inventory and runs `setup` for them.
/// - The screen closes, and everything created for it stops, when the viewer closes it, opens something else or logs
///   out. [Pushing](dev.blitical.aphrodite.flow.ScreenNavigator#push(Screen)) a screen over it only pauses it.
///
/// ```java
/// InventoryScreen counter = InventoryScreen.chest(3, Component.text("Counter"), ui -> {
///     MutableSignal<Integer> clicks = ui.signal(0);
///     ui.slot(13, Item.of(ui.computed(() -> counterIcon(clicks.get())))
///             .with(Item.onClick(click -> clicks.update(count -> count + 1))));
/// });
/// counter.open(player);
/// ```
///
/// Need it to stay put until the player picks something, or to freeze while a screen is pushed over it? Use
/// [#builder(MenuKind)], or change a screen with [#options(ScreenOptions)].
///
/// @param kind which window it opens
/// @param title the window title, until the setup sets a live one with `InventoryCanvas.title`
/// @param setup fills the screen, once per viewer
/// @param options how it behaves around closing and pausing
public record InventoryScreen(@NotNull MenuKind<?> kind, @NotNull Component title,
        @NotNull Consumer<? super InventoryCanvas> setup, @NotNull ScreenOptions options) implements Screen {

    public InventoryScreen {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(title, "title");
        Objects.requireNonNull(setup, "setup");
        Objects.requireNonNull(options, "options");
    }

    /// A screen with the [default options](ScreenOptions#DEFAULT).
    public InventoryScreen(@NotNull MenuKind<?> kind, @NotNull Component title,
            @NotNull Consumer<? super InventoryCanvas> setup) {
        this(kind, title, setup, ScreenOptions.DEFAULT);
    }

    /// Builds a screen of `kind` step by step, options included.
    ///
    /// ```java
    /// InventoryScreen rules = InventoryScreen.builder(MenuKind.chest(3))
    ///         .title(Component.text("Accept the rules"))
    ///         .closable(false)
    ///         .setup(ui -> ui.slot(13, Item.of(accept).with(Item.onClick(click -> ui.close()))))
    ///         .build();
    /// ```
    public static @NotNull Builder builder(@NotNull MenuKind<?> kind) {
        return new Builder(kind);
    }

    /// A chest-style screen with `rows` rows of 9 slots.
    ///
    /// @throws IllegalArgumentException if `rows` is not between 1 and 6
    public static @NotNull InventoryScreen chest(int rows, @NotNull Component title,
            @NotNull Consumer<? super InventoryCanvas> setup) {
        return new InventoryScreen(MenuKind.chest(rows), title, setup);
    }

    /// A 3 by 3 dropper screen.
    public static @NotNull InventoryScreen dropper(@NotNull Component title,
            @NotNull Consumer<? super InventoryCanvas> setup) {
        return new InventoryScreen(MenuKind.DROPPER, title, setup);
    }

    /// A 5 by 1 hopper screen.
    public static @NotNull InventoryScreen hopper(@NotNull Component title,
            @NotNull Consumer<? super InventoryCanvas> setup) {
        return new InventoryScreen(MenuKind.HOPPER, title, setup);
    }

    /// A screen opening any `kind` of window, when you don't need its controls.
    ///
    /// ```java
    /// InventoryScreen.of(MenuKind.GRINDSTONE, Component.text("Salvage"), ui -> {
    ///     ui.slot(MenuSlots.Grindstone.TOP, Item.of(sword));
    ///     ui.slot(MenuSlots.Grindstone.RESULT, Item.of(scrap));
    /// });
    /// ```
    public static @NotNull InventoryScreen of(@NotNull MenuKind<?> kind, @NotNull Component title,
            @NotNull Consumer<? super InventoryCanvas> setup) {
        return new InventoryScreen(kind, title, setup);
    }

    /// A screen opening `kind`, whose setup also gets **the window's controls**.
    ///
    /// ```java
    /// InventoryScreen.of(MenuKind.FURNACE, Component.text("Upgrading..."), (ui, furnace) -> {
    ///     furnace.cooking(progress);
    /// });
    /// ```
    public static <M extends MenuControls> @NotNull InventoryScreen of(@NotNull MenuKind<M> kind,
            @NotNull Component title, @NotNull BiConsumer<? super InventoryCanvas, ? super M> setup) {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(setup, "setup");
        return new InventoryScreen(kind, title, ui -> setup.accept(ui, ui.controls(kind)));
    }

    /// This screen with `changed` options.
    public @NotNull InventoryScreen options(@NotNull ScreenOptions changed) {
        return new InventoryScreen(kind, title, setup, changed);
    }

    /// A builder starting from this screen.
    public @NotNull Builder toBuilder() {
        Builder builder = new Builder(kind).title(title).setup(setup);
        builder.options = options;
        return builder;
    }

    @Override
    public void open(@NotNull Player viewer) {
        AphroditeProvider.get().screens().open(this, viewer);
    }

    /// Builds an [InventoryScreen]. Not thread-safe; the built screen is.
    public static final class Builder {

        private final @NotNull MenuKind<?> kind;
        private @NotNull Component title = Component.empty();
        private @NotNull Consumer<? super InventoryCanvas> setup = ui -> {
        };
        private @NotNull ScreenOptions options = ScreenOptions.DEFAULT;

        private Builder(@NotNull MenuKind<?> kind) {
            this.kind = Objects.requireNonNull(kind, "kind");
        }

        public @NotNull Builder title(@NotNull Component title) {
            this.title = Objects.requireNonNull(title, "title");
            return this;
        }

        /// What fills the screen, once per viewer.
        public @NotNull Builder setup(@NotNull Consumer<? super InventoryCanvas> setup) {
            this.setup = Objects.requireNonNull(setup, "setup");
            return this;
        }

        /// What fills the screen, once per viewer, with **the window's controls**.
        ///
        /// @throws IllegalArgumentException if `controls` is not this builder's kind
        public <M extends MenuControls> @NotNull Builder setup(@NotNull MenuKind<M> controls,
                @NotNull BiConsumer<? super InventoryCanvas, ? super M> setup) {
            Objects.requireNonNull(controls, "controls");
            Objects.requireNonNull(setup, "setup");
            if (controls != kind) {
                throw new IllegalArgumentException("This builder makes a " + kind.name() + ", not a "
                        + controls.name());
            }
            this.setup = ui -> setup.accept(ui, ui.controls(controls));
            return this;
        }

        /// Holds the screen's effects back while another screen is pushed over it. **By default they keep running.**
        public @NotNull Builder freezeWhilePaused() {
            options = options.freezeWhilePaused();
            return this;
        }

        /// Whether the player can close the screen themselves at first. Buttons and signals can still close it.
        public @NotNull Builder closable(boolean playerCanClose) {
            options = options.closable(playerCanClose);
            return this;
        }

        /// Makes a lock also hold when another plugin closes the screen or opens something else over it.
        public @NotNull Builder strictLock() {
            options = options.strict();
            return this;
        }

        public @NotNull InventoryScreen build() {
            return new InventoryScreen(kind, title, setup, options);
        }
    }
}
