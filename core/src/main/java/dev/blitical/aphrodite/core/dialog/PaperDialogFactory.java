package dev.blitical.aphrodite.core.dialog;

import dev.blitical.aphrodite.core.dialog.DialogView.ButtonView;
import dev.blitical.aphrodite.core.dialog.DialogView.InputView;
import dev.blitical.aphrodite.dialog.BodyCell;
import dev.blitical.aphrodite.dialog.ButtonCell;
import dev.blitical.aphrodite.dialog.DialogInput;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.SingleOptionDialogInput;
import io.papermc.paper.registry.data.dialog.input.TextDialogInput;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// Builds the game's dialog from a [DialogView], and names its buttons so clicks find their way back.
///
/// - Every button sends `aphrodite:dialog/<session>/<version>/<button>`, where the button is its position among the
///   buttons added, or `exit`.
/// - Only three of the game's dialog types are used: a notice for just an exit button, a confirmation for one button
///   and an exit button, and a grid of buttons otherwise.
final class PaperDialogFactory {

    static final @NotNull String NAMESPACE = "aphrodite";
    static final @NotNull String EXIT = "exit";

    private static final @NotNull String PREFIX = "dialog/";
    private static final @NotNull Component DEFAULT_EXIT = Component.translatable("gui.done");

    private PaperDialogFactory() {
    }

    /// @param waits whether the game shows "waiting for response" after a click, until the next showing
    static @NotNull Dialog create(@NotNull DialogView view, long session, int version, boolean waits) {
        List<DialogBody> body = new ArrayList<>(view.body().size());
        for (BodyCell cell : view.body()) {
            body.add(body(cell));
        }
        List<io.papermc.paper.registry.data.dialog.input.DialogInput> inputs = new ArrayList<>(view.inputs().size());
        for (InputView input : view.inputs()) {
            inputs.add(input(input));
        }
        DialogBase base = DialogBase.builder(view.title())
                .canCloseWithEscape(view.closable())
                .pause(false)
                .afterAction(waits ? DialogBase.DialogAfterAction.WAIT_FOR_RESPONSE : DialogBase.DialogAfterAction.NONE)
                .body(body)
                .inputs(inputs)
                .build();
        DialogType type = type(view, session, version);
        return Dialog.create(factory -> factory.empty().base(base).type(type));
    }

    /// The key every button of a showing sends.
    static @NotNull Key key(long session, int version, @NotNull String button) {
        return Key.key(NAMESPACE, PREFIX + session + "/" + version + "/" + button);
    }

    /// The click `key` names, or null if it isn't a dialog button's.
    static @Nullable ButtonKey parse(@NotNull Key key) {
        String value = key.value();
        if (!key.namespace().equals(NAMESPACE) || !value.startsWith(PREFIX)) {
            return null;
        }
        String[] parts = value.substring(PREFIX.length()).split("/", -1);
        if (parts.length != 3) {
            return null;
        }
        try {
            return new ButtonKey(Long.parseLong(parts[0]), Integer.parseInt(parts[1]), parts[2]);
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private static @NotNull DialogType type(@NotNull DialogView view, long session, int version) {
        ButtonCell.Shown exitCell = view.exit();
        ActionButton exit = button(exitCell != null ? exitCell : ButtonCell.of(DEFAULT_EXIT), key(session, version,
                EXIT));
        List<ButtonView> actions = view.actions();
        if (actions.isEmpty()) {
            return DialogType.notice(exit);
        }
        if (actions.size() == 1 && exitCell != null) {
            return DialogType.confirmation(action(actions.getFirst(), session, version), exit);
        }
        List<ActionButton> buttons = new ArrayList<>(actions.size());
        for (ButtonView action : actions) {
            buttons.add(action(action, session, version));
        }
        return DialogType.multiAction(buttons).exitAction(exit).columns(view.columns()).build();
    }

    private static @NotNull ActionButton action(@NotNull ButtonView action, long session, int version) {
        return button(action.cell(), key(session, version, Integer.toString(action.index())));
    }

    private static @NotNull ActionButton button(ButtonCell.@NotNull Shown cell, @NotNull Key key) {
        return ActionButton.builder(cell.label())
                .tooltip(cell.tooltip())
                .width(cell.width())
                .action(DialogAction.customClick(key, null))
                .build();
    }

    private static @NotNull DialogBody body(@NotNull BodyCell cell) {
        return switch (cell) {
            case BodyCell.Text text -> DialogBody.plainMessage(text.text(), text.width());
            case BodyCell.Item item -> {
                Component description = item.description();
                yield DialogBody.item(item.item())
                        .description(description == null ? null : DialogBody.plainMessage(description))
                        .showDecorations(item.decorations())
                        .showTooltip(item.tooltip())
                        .width(item.width())
                        .height(item.height())
                        .build();
            }
            case BodyCell.Pass pass -> throw new IllegalArgumentException("Left out parts aren't shown");
        };
    }

    private static io.papermc.paper.registry.data.dialog.input.@NotNull DialogInput input(@NotNull InputView view) {
        String key = DialogInputs.key(view.index());
        return switch (view.input()) {
            case DialogInput.Text text -> {
                TextDialogInput.Builder builder = io.papermc.paper.registry.data.dialog.input.DialogInput
                        .text(key, text.label())
                        .width(text.width())
                        .labelVisible(text.labelVisible())
                        .initial((String) view.shown())
                        .maxLength(text.maxLength());
                if (text.isMultiline()) {
                    builder.multiline(TextDialogInput.MultilineOptions.create(text.maxLines(),
                            text.height() == 0 ? null : text.height()));
                }
                yield builder.build();
            }
            case DialogInput.Toggle toggle -> io.papermc.paper.registry.data.dialog.input.DialogInput
                    .bool(key, toggle.label())
                    .initial((Boolean) view.shown())
                    .build();
            case DialogInput.Choice<?> choice -> {
                int chosen = (Integer) view.shown();
                List<SingleOptionDialogInput.OptionEntry> entries = new ArrayList<>(choice.options().size());
                for (int index = 0; index < choice.options().size(); index++) {
                    entries.add(SingleOptionDialogInput.OptionEntry.create(Integer.toString(index),
                            choice.options().get(index).display(), index == chosen));
                }
                yield io.papermc.paper.registry.data.dialog.input.DialogInput
                        .singleOption(key, choice.label(), entries)
                        .width(choice.width())
                        .labelVisible(choice.labelVisible())
                        .build();
            }
            case DialogInput.Range range -> io.papermc.paper.registry.data.dialog.input.DialogInput
                    .numberRange(key, range.label(), range.start(), range.end())
                    .width(range.width())
                    .labelFormat(range.format())
                    .initial((Float) view.shown())
                    .step(range.step())
                    .build();
        };
    }

    /// Which button of which showing a click came from.
    ///
    /// @param button its position among the buttons added, or [#EXIT]
    record ButtonKey(long session, int version, @NotNull String button) {

        boolean isExit() {
            return EXIT.equals(button);
        }
    }
}
