package dev.blitical.aphrodite.inventory.navigation;

import dev.blitical.aphrodite.element.Element;
import dev.blitical.aphrodite.inventory.ItemCell;
import dev.blitical.aphrodite.inventory.click.Feedback;
import dev.blitical.aphrodite.inventory.flow.ScreenNavigator;
import dev.blitical.aphrodite.layout.navigation.PageState;
import dev.blitical.aphrodite.layout.navigation.ScrollDirection;
import dev.blitical.aphrodite.layout.navigation.ScrollState;
import dev.blitical.aphrodite.layout.navigation.TabState;
import dev.blitical.aphrodite.reactive.Signal;
import io.papermc.paper.datacomponent.DataComponentTypes;
import java.util.Objects;
import java.util.function.UnaryOperator;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// Ready-made **page, scroll and tab buttons**. Each one is a [NavButton] you can adjust.
///
/// - Page buttons fill `{page}` and `{pages}` in their item's name and lore, counting from 1.
/// - Buttons hide while they can't act, so the background shows. See [NavButton] to change that.
///
/// ```java
/// PageState pages = PageState.of(ui, products);
/// ui.slot(45, NavButtons.previous(pages, ItemBuilder.of(Material.ARROW).name(text("Page {page}/{pages}")).build()));
/// ui.slot(53, NavButtons.next(pages, arrow));
/// ```
public final class NavButtons {

    private NavButtons() {
    }

    /// Goes to the next page. **Shift-click goes to the last page.**
    public static @NotNull NavButton next(@NotNull PageState pages, @NotNull ItemStack icon) {
        Objects.requireNonNull(pages, "pages");
        return paging(pages, pages.hasNext(), pages::next, pages::last, icon);
    }

    /// Goes to the previous page. **Shift-click goes to the first page.**
    public static @NotNull NavButton previous(@NotNull PageState pages, @NotNull ItemStack icon) {
        Objects.requireNonNull(pages, "pages");
        return paging(pages, pages.hasPrevious(), pages::previous, pages::first, icon);
    }

    /// Goes to the first page. Hidden while it shows.
    public static @NotNull NavButton first(@NotNull PageState pages, @NotNull ItemStack icon) {
        Objects.requireNonNull(pages, "pages");
        return paging(pages, pages.hasEarlier(), pages::first, null, icon);
    }

    /// Goes to the last page. Hidden while it shows.
    public static @NotNull NavButton last(@NotNull PageState pages, @NotNull ItemStack icon) {
        Objects.requireNonNull(pages, "pages");
        return paging(pages, pages.hasLater(), pages::last, null, icon);
    }

    /// Scrolls one step `direction`. **Shift-click scrolls all the way.**
    public static @NotNull NavButton scroll(@NotNull ScrollState scroll, @NotNull ScrollDirection direction,
            @NotNull ItemStack icon) {
        Objects.requireNonNull(scroll, "scroll");
        Objects.requireNonNull(direction, "direction");
        return new NavButton(scroll.canScroll(direction), () -> scroll.scroll(direction),
                () -> scroll.scrollToEnd(direction), icon, UnaryOperator.identity(), null, true, Feedback.CLICK);
    }

    /// Selects `tab`. While `tab` is selected, `icon` **shimmers**.
    public static <K> @NotNull NavButton tab(@NotNull TabState<K> tabs, @NotNull K tab, @NotNull ItemStack icon) {
        Objects.requireNonNull(tabs, "tabs");
        Objects.requireNonNull(tab, "tab");
        return new NavButton(Signal.constant(true), () -> tabs.select(tab), null, icon, item -> {
            if (tabs.isSelected(tab)) {
                item.setData(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);
            }
            return item;
        }, null, true, Feedback.PAGE);
    }

    /// Selects `tab`, showing `selected` while it is selected and `unselected` otherwise.
    public static <K> @NotNull NavButton tab(@NotNull TabState<K> tabs, @NotNull K tab, @NotNull ItemStack selected,
            @NotNull ItemStack unselected) {
        Objects.requireNonNull(tabs, "tabs");
        Objects.requireNonNull(tab, "tab");
        ItemStack chosen = selected.clone();
        return new NavButton(Signal.constant(true), () -> tabs.select(tab), null, unselected,
                item -> tabs.isSelected(tab) ? chosen.clone() : item, null, true, Feedback.PAGE);
    }

    /// Goes back to the screen below, with [ScreenNavigator#back()]. **Hidden on a screen opened on its own.**
    public static @NotNull Element<ItemCell> back(@NotNull ItemStack icon) {
        Objects.requireNonNull(icon, "icon");
        ItemStack shown = icon.clone();
        return context -> {
            ScreenNavigator navigator = ScreenNavigator.of(context);
            return new NavButton(Signal.constant(navigator.canGoBack()), navigator::back, null, shown,
                    UnaryOperator.identity(), null, true, Feedback.PAGE).render(context);
        };
    }

    /// A button running `action` while `usable` is `true`, for moving through anything else.
    public static @NotNull NavButton action(@NotNull Signal<Boolean> usable, @NotNull Runnable action,
            @NotNull ItemStack icon) {
        return new NavButton(usable, action, null, icon, UnaryOperator.identity(), null, true, Feedback.CLICK);
    }

    private static @NotNull NavButton paging(@NotNull PageState pages, @NotNull Signal<Boolean> usable,
            @NotNull Runnable step, @Nullable Runnable jump, @NotNull ItemStack icon) {
        return new NavButton(usable, step, jump, icon, PageLabels.of(pages, icon), null, true, Feedback.PAGE);
    }
}
