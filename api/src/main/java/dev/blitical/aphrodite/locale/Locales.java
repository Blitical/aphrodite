package dev.blitical.aphrodite.locale;

import dev.blitical.aphrodite.element.RenderContext;
import dev.blitical.aphrodite.event.Propagation;
import dev.blitical.aphrodite.event.lifecycle.ScreenResumeEvent;
import dev.blitical.aphrodite.reactive.ContextKey;
import dev.blitical.aphrodite.reactive.MutableSignal;
import dev.blitical.aphrodite.reactive.Signal;
import java.util.Locale;
import java.util.Objects;
import org.bukkit.event.player.PlayerLocaleChangeEvent;
import org.jetbrains.annotations.NotNull;

/// The **language a viewer plays in**, as a signal.
///
/// - It follows the client's language setting, so changing it in the game's options updates the screen. A screen
///   that was paused meanwhile catches up when it shows again.
/// - Create it **once per screen** and share it, see [#of(RenderContext)].
public final class Locales {

    /// Where [#of(RenderContext)] keeps the signal, so everything inside a context shares one.
    public static final @NotNull ContextKey<Signal<Locale>> KEY = signalKey();

    private Locales() {
    }

    /// The viewer's language, following their settings.
    ///
    /// - The first call in a context creates it there, and **everything inside that context reuses it**.
    /// - Call it on the screen itself, like `Locales.of(ui)`, so every element below shares one listener.
    public static @NotNull Signal<Locale> of(@NotNull RenderContext context) {
        Objects.requireNonNull(context, "context");
        Signal<Locale> shared = context.find(KEY);
        if (shared != null) {
            return shared;
        }

        MutableSignal<Locale> locale = context.signal(context.viewer().locale());
        context.on(PlayerLocaleChangeEvent.class, change -> {
            locale.set(change.locale());
            return Propagation.PASS;
        });
        // A paused screen doesn't hear the change, so it catches up when it shows again.
        context.on(ScreenResumeEvent.class, resume -> {
            locale.set(context.viewer().locale());
            return Propagation.PASS;
        });
        context.provide(KEY, locale);
        return locale;
    }

    // A class literal can't carry the Locale type argument. Every value stored under the key is a Signal<Locale>.
    @SuppressWarnings("unchecked")
    private static @NotNull ContextKey<Signal<Locale>> signalKey() {
        return (ContextKey<Signal<Locale>>) (ContextKey<?>) ContextKey.of("aphrodite:locale", Signal.class);
    }
}
