package dev.blitical.aphrodite.core.dialog;

import dev.blitical.aphrodite.core.dialog.DialogView.InputView;
import dev.blitical.aphrodite.dialog.DialogInput;
import io.papermc.paper.dialog.DialogResponseView;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// Turns fields into **what the game shows**, and what the player entered **back into their signals**.
///
/// The client can send anything, so entered values are checked like the game would: text is cut to its lines and
/// length, sliders kept in range and on their steps, and unknown choices ignored.
final class DialogInputs {

    private DialogInputs() {
    }

    /// The name of field `index` in the dialog sent to the game and in its responses.
    static @NotNull String key(int index) {
        return "i" + index;
    }

    /// What field `index` shows right now. **Tracked**, so a dialog follows its value.
    static @NotNull InputView view(int index, @NotNull DialogInput<?> input) {
        Object shown = switch (input) {
            case DialogInput.Text text -> cut(text.value().get(), text.maxLength());
            case DialogInput.Toggle toggle -> toggle.value().get();
            case DialogInput.Choice<?> choice -> indexOf(choice);
            case DialogInput.Range range -> range.clamp(range.value().get());
        };
        return new InputView(index, input, shown);
    }

    /// Writes what the player entered into field `index`'s signal. Fields missing from `response` keep their value.
    static void apply(int index, @NotNull DialogInput<?> input, @NotNull DialogResponseView response) {
        String key = key(index);
        switch (input) {
            case DialogInput.Text text -> {
                String typed = response.getText(key);
                if (typed != null) {
                    text.value().set(cut(limitLines(typed, text.maxLines()), text.maxLength()));
                }
            }
            case DialogInput.Toggle toggle -> {
                Boolean checked = response.getBoolean(key);
                if (checked != null) {
                    toggle.value().set(checked);
                }
            }
            case DialogInput.Choice<?> choice -> choose(choice, response.getText(key));
            case DialogInput.Range range -> {
                Float picked = response.getFloat(key);
                if (picked != null && Float.isFinite(picked)) {
                    range.value().set(range.snap(picked));
                }
            }
        }
    }

    private static <T> int indexOf(@NotNull DialogInput.Choice<T> choice) {
        return choice.indexOf(choice.value().get());
    }

    private static <T> void choose(@NotNull DialogInput.Choice<T> choice, @Nullable String id) {
        if (id == null) {
            return;
        }
        int picked;
        try {
            picked = Integer.parseInt(id);
        } catch (NumberFormatException exception) {
            return;
        }
        if (picked >= 0 && picked < choice.options().size()) {
            choice.value().set(choice.options().get(picked).value());
        }
    }

    /// `text` with at most `maxLines` lines, or on one line if it is 0, like the box the player typed in.
    private static @NotNull String limitLines(@NotNull String text, int maxLines) {
        if (maxLines == 0) {
            return text.indexOf('\n') < 0 && text.indexOf('\r') < 0 ? text : text.replaceAll("[\r\n]+", " ");
        }
        int end = -1;
        for (int line = 0; line < maxLines; line++) {
            end = text.indexOf('\n', end + 1);
            if (end < 0) {
                return text;
            }
        }
        return text.substring(0, end);
    }

    /// `text` cut to `length` characters, never splitting a character made of two halves.
    private static @NotNull String cut(@NotNull String text, int length) {
        if (text.length() <= length) {
            return text;
        }
        int end = Character.isHighSurrogate(text.charAt(length - 1)) ? length - 1 : length;
        return text.substring(0, end);
    }
}
