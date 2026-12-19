package dev.blitical.aphrodite.inventory;

import dev.blitical.aphrodite.element.Await;
import dev.blitical.aphrodite.element.Element;
import dev.blitical.aphrodite.element.Modifier;
import dev.blitical.aphrodite.event.EventHandler;
import dev.blitical.aphrodite.event.Propagation;
import dev.blitical.aphrodite.hotbar.HotbarUse;
import dev.blitical.aphrodite.layout.reveal.Reveal;
import dev.blitical.aphrodite.reactive.MutableSignal;
import dev.blitical.aphrodite.reactive.Resource;
import dev.blitical.aphrodite.reactive.Signal;
import dev.blitical.aphrodite.reactive.time.Flash;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.kyori.adventure.text.Component;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

/// Ready-made elements and modifiers for **inventory items**.
///
/// ```java
/// ui.slot(13, Item.of(icon).with(Item.onClick(click -> clicks.update(count -> count + 1))));
/// ```
public final class Item {

    private Item() {
    }

    /// An element that always shows `item`.
    ///
    /// **Don't change `item` afterwards**, for the reason given on [ItemCell#item(ItemStack)].
    public static @NotNull Element<ItemCell> of(@NotNull ItemStack item) {
        Signal<ItemCell> cell = Signal.constant(ItemCell.item(item));
        return context -> cell;
    }

    /// An element that shows whatever `item` currently holds.
    public static @NotNull Element<ItemCell> of(@NotNull Signal<ItemStack> item) {
        Objects.requireNonNull(item, "item");
        return context -> context.computed(() -> ItemCell.item(item.get()));
    }

    /// An element that shows `loading` until `resource` is ready, then the element `ready` makes for the value.
    ///
    /// - `failed` makes the element shown if loading fails.
    /// - Each of them is a real element, with its own state and clicks, so a loading spinner can animate.
    ///
    /// ```java
    /// Signal<Resource<Profile>> profile = ui.resource(() -> database.loadProfile(playerId));
    /// ui.slot(13, Item.await(profile, Item.of(hourglass), loaded -> Item.of(card(loaded)),
    ///         error -> Item.of(barrier)), 1);
    /// ```
    ///
    /// @see Await
    public static <T> @NotNull Element<ItemCell> await(@NotNull Signal<Resource<T>> resource,
            @NotNull Element<ItemCell> loading, @NotNull Function<? super T, ? extends Element<ItemCell>> ready,
            @NotNull Function<? super Throwable, ? extends Element<ItemCell>> failed) {
        return Await.of(resource, loading, ready, failed);
    }

    /// Like [#await(Signal, Element, Function, Function)], loading with `loader` **each time the element appears**,
    /// for example on every page of a list.
    public static <T> @NotNull Element<ItemCell> await(@NotNull Supplier<CompletableFuture<T>> loader,
            @NotNull Element<ItemCell> loading, @NotNull Function<? super T, ? extends Element<ItemCell>> ready,
            @NotNull Function<? super Throwable, ? extends Element<ItemCell>> failed) {
        return Await.load(loader, loading, ready, failed);
    }

    /// A [Reveal] showing one wave every `ticks` ticks, where covered cells **swallow clicks**.
    ///
    /// ```java
    /// ui.pane(shop.reveal(Item.reveal(2).order(RevealOrder.columns())), Position.ORIGIN, Area.of(9, 5));
    /// ```
    ///
    /// @throws IllegalArgumentException if `ticks` is less than 1
    public static @NotNull Reveal<ItemCell> reveal(long ticks) {
        return Reveal.<ItemCell>every(ticks).guard(InventoryClick.class);
    }

    /// A modifier that runs `action` when the element it wraps is clicked, then **consumes the click**.
    ///
    /// - This is what most buttons want. Need to let the click travel on? Use [#handleClick(EventHandler)].
    /// - The click is **cancelled for vanilla** unless `action` calls [InventoryClick#allowVanilla()].
    ///
    /// ```java
    /// Item.of(arrow).with(Item.onClick(click -> page.update(current -> current + 1)));
    /// ```
    public static @NotNull Modifier<ItemCell> onClick(@NotNull Consumer<? super InventoryClick> action) {
        Objects.requireNonNull(action, "action");
        return Modifier.on(InventoryClick.class, click -> {
            action.accept(click);
            return Propagation.CONSUME;
        });
    }

    /// Like [#onClick(Consumer)], only for the clicks `filter` accepts. **Other clicks travel on** to the layers below.
    ///
    /// ```java
    /// Item.of(sword).with(Item.onClick(Clicks.right(), click -> inspect(sword)));
    /// ```
    ///
    /// @see dev.blitical.aphrodite.inventory.click.Clicks
    public static @NotNull Modifier<ItemCell> onClick(@NotNull Predicate<? super InventoryClick> filter,
            @NotNull Consumer<? super InventoryClick> action) {
        Objects.requireNonNull(filter, "filter");
        Objects.requireNonNull(action, "action");
        return Modifier.on(InventoryClick.class, click -> {
            if (!filter.test(click)) {
                return Propagation.PASS;
            }
            action.accept(click);
            return Propagation.CONSUME;
        });
    }

    /// A modifier that runs `action` when the player **uses the hotbar slot** showing the element it wraps, in a
    /// [dev.blitical.aphrodite.hotbar.HotbarScreen]. The use stops here.
    ///
    /// ```java
    /// Item.of(compass).with(Item.onUse(use -> SERVERS.open(use.viewer())));
    /// ```
    public static @NotNull Modifier<ItemCell> onUse(@NotNull Consumer<? super HotbarUse> action) {
        Objects.requireNonNull(action, "action");
        return Modifier.on(HotbarUse.class, use -> {
            action.accept(use);
            return Propagation.CONSUME;
        });
    }

    /// A modifier that calls `handler` when the element it wraps is clicked, and **lets it decide** whether the
    /// click travels on to the layers below.
    ///
    /// The click is **cancelled for vanilla** unless the handler calls [InventoryClick#allowVanilla()].
    public static @NotNull Modifier<ItemCell> handleClick(@NotNull EventHandler<? super InventoryClick> handler) {
        return Modifier.on(InventoryClick.class, handler);
    }

    /// A modifier that adds `line` to the lore **while `source` holds a value**, like a [Flash] error message.
    ///
    /// ```java
    /// Flash<String> error = ui.flash(Flash.monostable(60));
    /// Item.of(diamond).with(Item.loreWhen(error, message -> Component.text(message, NamedTextColor.RED)));
    /// ```
    public static <T> @NotNull Modifier<ItemCell> loreWhen(@NotNull Signal<Optional<T>> source,
            @NotNull Function<? super T, ? extends Component> line) {
        Objects.requireNonNull(line, "line");
        return Modifier.whenPresent(source, (cell, shown) -> cell.mapItem(item -> {
            List<Component> lore = new ArrayList<>(Objects.requireNonNullElse(item.lore(), List.of()));
            lore.add(Objects.requireNonNull(line.apply(shown), "The lore line function returned null"));
            item.lore(lore);
            return item;
        }));
    }

    /// Like [#loreWhen(Signal, Function)], for a source that **already holds the lore line**.
    ///
    /// ```java
    /// Signal<Optional<Component>> prompt = ui.computed(() -> armed.get().map(ready -> Component.text("Confirm?")));
    /// Item.of(diamond).with(Item.loreWhen(prompt));
    /// ```
    public static @NotNull Modifier<ItemCell> loreWhen(@NotNull Signal<Optional<Component>> source) {
        return loreWhen(source, Function.identity());
    }

    /// A modifier that only lets a click through once the element has been **still for `ticks` ticks**.
    ///
    /// "Still" means two things:
    ///
    /// - **Its item hasn't changed**, so nobody buys at a price they never saw.
    /// - **It hasn't accepted another click**, so a double-click doesn't buy twice.
    ///
    /// More facts:
    ///
    /// - It also counts from when the element appears, so a click landing as the screen opens is ignored.
    /// - Blocked clicks are consumed and stay cancelled for vanilla.
    /// - **Add it last**, so it is the outermost modifier and runs before your click handler.
    ///
    /// ```java
    /// Item.of(priceIcon)
    ///         .with(Item.onClick(click -> shop.buy(click.viewer())))
    ///         .with(Item.debounce(10)); // half a second
    /// ```
    ///
    /// @throws IllegalArgumentException if `ticks` is less than 1
    public static @NotNull Modifier<ItemCell> debounce(long ticks) {
        return Debounce.modifier(ticks);
    }

    /// An element that shows `on` or `off` and **flips `state` when clicked**.
    public static @NotNull Element<ItemCell> toggle(@NotNull MutableSignal<Boolean> state, @NotNull ItemStack on,
            @NotNull ItemStack off) {
        Objects.requireNonNull(state, "state");
        ItemCell onCell = ItemCell.item(on);
        ItemCell offCell = ItemCell.item(off);
        return context -> {
            context.on(InventoryClick.class, click -> {
                state.update(enabled -> !enabled);
                return Propagation.CONSUME;
            });
            return context.computed(() -> state.get() ? onCell : offCell);
        };
    }

    /// An element that steps `state` through `options` when clicked: **left click goes forward, right click goes
    /// back**, wrapping around at either end.
    ///
    /// A `state` that isn't one of `options` steps to the first option.
    ///
    /// @throws IllegalArgumentException if `options` is empty
    public static <T> @NotNull Element<ItemCell> cycle(@NotNull MutableSignal<T> state, @NotNull List<T> options,
            @NotNull Function<? super T, ItemStack> icon) {
        Objects.requireNonNull(state, "state");
        Objects.requireNonNull(icon, "icon");
        List<T> choices = List.copyOf(options);
        if (choices.isEmpty()) {
            throw new IllegalArgumentException("A cycle needs at least one option");
        }
        return context -> {
            context.on(InventoryClick.class, click -> {
                int step = click.type().isRightClick() ? -1 : 1;
                state.update(current -> {
                    int index = choices.indexOf(current);
                    return index < 0 ? choices.getFirst() : choices.get(Math.floorMod(index + step, choices.size()));
                });
                return Propagation.CONSUME;
            });
            return context.computed(() -> ItemCell.item(icon.apply(state.get())));
        };
    }
}
