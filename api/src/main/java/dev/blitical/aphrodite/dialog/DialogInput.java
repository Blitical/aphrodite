package dev.blitical.aphrodite.dialog;

import dev.blitical.aphrodite.reactive.MutableSignal;
import java.util.List;
import java.util.Objects;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// A field the player **fills in on a dialog**, bound to a signal both ways.
///
/// - The dialog shows the signal's value, and shows it again when it changes.
/// - Whatever the player entered is written into the signal **when they click a button**, before the click's
///   handlers run. The game sends nothing while they type.
/// - Pass an [dev.blitical.aphrodite.element.InputState] to know whether the player changed anything.
/// - Bind fields to signals **of the viewer's own screen**, like ones made in the setup. A signal another domain owns
///   takes the entered value a moment later, after the click's handlers ran.
///
/// ```java
/// MutableSignal<String> name = ui.signal(pet.name());
/// ui.input(DialogInput.text(name, Component.text("Name")).maxLength(16));
/// ```
///
/// @param <T> what the field holds
public sealed interface DialogInput<T> permits DialogInput.Text, DialogInput.Toggle, DialogInput.Choice,
        DialogInput.Range {

    /// The width of a field, in pixels, unless you give one.
    int DEFAULT_WIDTH = 200;

    @NotNull MutableSignal<T> value();

    @NotNull Component label();

    /// A text box, one line long and holding at most 32 characters unless you change that.
    static @NotNull Text text(@NotNull MutableSignal<String> value, @NotNull Component label) {
        return new Text(value, label, DEFAULT_WIDTH, true, Text.DEFAULT_MAX_LENGTH, 0, 0);
    }

    /// A checkbox.
    static @NotNull Toggle toggle(@NotNull MutableSignal<Boolean> value, @NotNull Component label) {
        return new Toggle(value, label);
    }

    /// A button that cycles through `options` when clicked. A value that isn't one of them shows the first.
    ///
    /// @throws IllegalArgumentException if `options` is empty
    static <T> @NotNull Choice<T> choice(@NotNull MutableSignal<T> value, @NotNull Component label,
            @NotNull List<Option<T>> options) {
        return new Choice<>(value, label, options, DEFAULT_WIDTH, true);
    }

    /// A slider from `start` to `end`, in any steps. Values outside show at the nearest end.
    static @NotNull Range range(@NotNull MutableSignal<Float> value, @NotNull Component label, float start,
            float end) {
        return new Range(value, label, start, end, null, Range.DEFAULT_FORMAT, DEFAULT_WIDTH);
    }

    /// One option of a [Choice].
    ///
    /// @param display what the player sees
    record Option<T>(@NotNull T value, @NotNull Component display) {

        public Option {
            Objects.requireNonNull(value, "value");
            Objects.requireNonNull(display, "display");
        }
    }

    /// @param width from 1 to 1024 pixels
    /// @param maxLength the most characters the player can type
    /// @param maxLines the most lines of a multiline box, 0 for one line only
    /// @param height the height of a multiline box in pixels, from 1 to 512, or 0 to fit its lines
    record Text(@NotNull MutableSignal<String> value, @NotNull Component label, int width, boolean labelVisible,
            int maxLength, int maxLines, int height) implements DialogInput<String> {

        public static final int DEFAULT_MAX_LENGTH = 32;

        public Text {
            Objects.requireNonNull(value, "value");
            Objects.requireNonNull(label, "label");
            checkWidth(width);
            if (maxLength < 1) {
                throw new IllegalArgumentException("A text box holds at least 1 character, got " + maxLength);
            }
            if (maxLines < 0) {
                throw new IllegalArgumentException("A text box has at least 0 extra lines, got " + maxLines);
            }
            if (height < 0 || height > 512) {
                throw new IllegalArgumentException("A text box's height goes from 0 to 512, got " + height);
            }
        }

        public @NotNull Text width(int pixels) {
            return new Text(value, label, pixels, labelVisible, maxLength, maxLines, height);
        }

        public @NotNull Text hideLabel() {
            return new Text(value, label, width, false, maxLength, maxLines, height);
        }

        public @NotNull Text maxLength(int characters) {
            return new Text(value, label, width, labelVisible, characters, maxLines, height);
        }

        /// Lets the player type up to `lines` lines, in a box `pixels` tall, or 0 to fit them.
        public @NotNull Text multiline(int lines, int pixels) {
            if (lines < 1) {
                throw new IllegalArgumentException("A multiline box has at least 1 line, got " + lines);
            }
            return new Text(value, label, width, labelVisible, maxLength, lines, pixels);
        }

        public boolean isMultiline() {
            return maxLines > 0;
        }
    }

    record Toggle(@NotNull MutableSignal<Boolean> value, @NotNull Component label) implements DialogInput<Boolean> {

        public Toggle {
            Objects.requireNonNull(value, "value");
            Objects.requireNonNull(label, "label");
        }
    }

    /// @param width from 1 to 1024 pixels
    record Choice<T>(@NotNull MutableSignal<T> value, @NotNull Component label, @NotNull List<Option<T>> options,
            int width, boolean labelVisible) implements DialogInput<T> {

        public Choice {
            Objects.requireNonNull(value, "value");
            Objects.requireNonNull(label, "label");
            options = List.copyOf(options);
            if (options.isEmpty()) {
                throw new IllegalArgumentException("A choice needs at least one option");
            }
            checkWidth(width);
        }

        public @NotNull Choice<T> width(int pixels) {
            return new Choice<>(value, label, options, pixels, labelVisible);
        }

        public @NotNull Choice<T> hideLabel() {
            return new Choice<>(value, label, options, width, false);
        }

        /// The position of `chosen` among the options, or 0 if it isn't one of them.
        public int indexOf(@NotNull T chosen) {
            for (int index = 0; index < options.size(); index++) {
                if (options.get(index).value().equals(chosen)) {
                    return index;
                }
            }
            return 0;
        }
    }

    /// @param step the size of one step, or null for any value
    /// @param format how the label shows the value: a translation key or text with `%1$s` for the label and `%2$s`
    ///     for the value
    /// @param width from 1 to 1024 pixels
    record Range(@NotNull MutableSignal<Float> value, @NotNull Component label, float start, float end,
            @Nullable Float step, @NotNull String format, int width) implements DialogInput<Float> {

        public static final @NotNull String DEFAULT_FORMAT = "options.generic_value";

        public Range {
            Objects.requireNonNull(value, "value");
            Objects.requireNonNull(label, "label");
            Objects.requireNonNull(format, "format");
            if (!Float.isFinite(start) || !Float.isFinite(end)) {
                throw new IllegalArgumentException("A range goes between finite numbers, got " + start + " to "
                        + end);
            }
            if (step != null && !(step > 0)) {
                throw new IllegalArgumentException("A range's step is above 0, got " + step);
            }
            checkWidth(width);
        }

        public @NotNull Range step(float size) {
            return new Range(value, label, start, end, size, format, width);
        }

        public @NotNull Range format(@NotNull String shown) {
            return new Range(value, label, start, end, step, shown, width);
        }

        public @NotNull Range width(int pixels) {
            return new Range(value, label, start, end, step, format, pixels);
        }

        /// `number` moved into the range, so the slider can show it.
        public float clamp(float number) {
            float low = Math.min(start, end);
            float high = Math.max(start, end);
            return Float.isNaN(number) ? low : Math.clamp(number, low, high);
        }

        /// `number` moved into the range and **onto the nearest step**, like the slider can pick it.
        public float snap(float number) {
            float clamped = clamp(number);
            if (step == null) {
                return clamped;
            }
            float steps = Math.round((clamped - start) / step);
            return clamp(start + steps * step);
        }
    }

    private static void checkWidth(int width) {
        if (width < 1 || width > 1024) {
            throw new IllegalArgumentException("A field's width goes from 1 to 1024, got " + width);
        }
    }
}
