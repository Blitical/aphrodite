package dev.blitical.aphrodite.inventory.click;

import dev.blitical.aphrodite.element.Modifier;
import dev.blitical.aphrodite.event.Propagation;
import dev.blitical.aphrodite.inventory.InventoryClick;
import dev.blitical.aphrodite.inventory.ItemCell;
import java.util.Objects;
import java.util.function.Predicate;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/// **Sounds** that tell players their click did something. Only the viewer hears them.
///
/// ```java
/// Item.of(buyIcon)
///         .with(Item.onClick(click -> shop.buy(click.viewer())))
///         .with(Feedback.sound(Feedback.CLICK));
/// ```
public final class Feedback {

    /// The vanilla button click.
    public static final @NotNull Sound CLICK = ui("ui.button.click", 1F);
    /// A short, bright chime for something that worked.
    public static final @NotNull Sound SUCCESS = ui("entity.experience_orb.pickup", 1.2F);
    /// A low note for something that didn't.
    public static final @NotNull Sound FAILURE = ui("block.note_block.bass", 0.6F);
    /// A page turning, for paging and tab buttons.
    public static final @NotNull Sound PAGE = ui("item.book.page_turn", 1F);

    private Feedback() {
    }

    /// Plays `sound` to `viewer` only, at their position.
    public static void play(@NotNull Player viewer, @NotNull Sound sound) {
        Objects.requireNonNull(sound, "sound");
        Objects.requireNonNull(viewer, "viewer").playSound(sound, Sound.Emitter.self());
    }

    /// A modifier that plays `sound` **whenever the element it wraps is clicked**, then lets the click travel on.
    ///
    /// **Add it last**, so it is the outermost modifier and hears the click before a handler consumes it.
    public static @NotNull Modifier<ItemCell> sound(@NotNull Sound sound) {
        return sound(Clicks.any(), sound);
    }

    /// Like [#sound(Sound)], only for the clicks `filter` accepts.
    public static @NotNull Modifier<ItemCell> sound(@NotNull Predicate<? super InventoryClick> filter,
            @NotNull Sound sound) {
        Objects.requireNonNull(filter, "filter");
        Objects.requireNonNull(sound, "sound");
        return Modifier.on(InventoryClick.class, click -> {
            if (filter.test(click)) {
                play(click.viewer(), sound);
            }
            return Propagation.PASS;
        });
    }

    private static @NotNull Sound ui(@NotNull String key, float pitch) {
        return Sound.sound(Key.key(key), Sound.Source.MASTER, 1F, pitch);
    }
}
