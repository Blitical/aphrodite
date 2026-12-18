package dev.blitical.aphrodite.inventory.navigation;

import dev.blitical.aphrodite.element.Element;
import dev.blitical.aphrodite.element.RenderContext;
import dev.blitical.aphrodite.event.Propagation;
import dev.blitical.aphrodite.inventory.InventoryClick;
import dev.blitical.aphrodite.inventory.ItemCell;
import dev.blitical.aphrodite.inventory.click.Clicks;
import dev.blitical.aphrodite.inventory.click.Feedback;
import dev.blitical.aphrodite.reactive.Signal;
import java.util.Objects;
import java.util.function.UnaryOperator;
import net.kyori.adventure.sound.Sound;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// A button that **moves through something**, like the next page or a tab. Made by [NavButtons].
///
/// - **While it can't act**, it is hidden by default, so the layer below shows through and clicks pass to it.
///   [#disabled(ItemStack)] shows another item instead, and [#alwaysShown()] keeps its own item.
/// - **Shift-click jumps to the end**, for buttons that have an end, like the last page.
/// - It plays a sound when it acts. [#sound(Sound)] changes it, `null` makes it silent.
///
/// ```java
/// ui.slot(53, NavButtons.next(pages, arrow).disabled(greyArrow).sound(Feedback.CLICK));
/// ```
///
/// @param usable whether the button can act right now
/// @param step what a click does
/// @param jump what a shift-click does, or `null` to do the same as a click
/// @param icon the item it shows, passed through `decorate` first
/// @param decorate changes the item while it is shown, reading signals, like filling in the page number
/// @param disabledIcon what it shows while it can't act, or `null` for its own item
/// @param hidesWhenUnusable whether it passes while it can't act, instead of showing anything
/// @param sound what it plays when it acts, or `null` for silence
public record NavButton(@NotNull Signal<Boolean> usable, @NotNull Runnable step, @Nullable Runnable jump,
        @NotNull ItemStack icon, @NotNull UnaryOperator<ItemStack> decorate, @Nullable ItemStack disabledIcon,
        boolean hidesWhenUnusable, @Nullable Sound sound) implements Element<ItemCell> {

    public NavButton {
        Objects.requireNonNull(usable, "usable");
        Objects.requireNonNull(step, "step");
        icon = Objects.requireNonNull(icon, "icon").clone();
        Objects.requireNonNull(decorate, "decorate");
        disabledIcon = disabledIcon == null ? null : disabledIcon.clone();
    }

    /// A copy of what it shows while it can't act, or `null`.
    @Override
    public @Nullable ItemStack disabledIcon() {
        return disabledIcon == null ? null : disabledIcon.clone();
    }

    /// A copy of the item it shows.
    @Override
    public @NotNull ItemStack icon() {
        return icon.clone();
    }

    /// This button, showing `item` while it can't act.
    public @NotNull NavButton disabled(@NotNull ItemStack item) {
        return new NavButton(usable, step, jump, icon, decorate, Objects.requireNonNull(item, "item"), false, sound);
    }

    /// This button, showing its own item even while it can't act. Clicks then do nothing.
    public @NotNull NavButton alwaysShown() {
        return new NavButton(usable, step, jump, icon, decorate, null, false, sound);
    }

    /// This button, playing `played` when it acts, or nothing if `null`.
    public @NotNull NavButton sound(@Nullable Sound played) {
        return new NavButton(usable, step, jump, icon, decorate, disabledIcon, hidesWhenUnusable, played);
    }

    @Override
    public @NotNull Signal<ItemCell> render(@NotNull RenderContext context) {
        context.on(InventoryClick.class, click -> {
            if (usable.peek()) {
                Runnable action = jump != null && Clicks.shift().test(click) ? jump : step;
                action.run();
                if (sound != null) {
                    Feedback.play(click.viewer(), sound);
                }
            }
            return Propagation.CONSUME;
        });
        ItemCell disabled = disabledIcon == null ? null : ItemCell.item(disabledIcon);
        return context.computed(() -> {
            if (usable.get() || !hidesWhenUnusable && disabled == null) {
                return ItemCell.item(decorate.apply(icon.clone()));
            }
            return disabled == null ? ItemCell.pass() : disabled;
        });
    }
}
