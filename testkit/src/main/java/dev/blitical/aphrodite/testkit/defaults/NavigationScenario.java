package dev.blitical.aphrodite.testkit.defaults;

import dev.blitical.aphrodite.element.Element;
import dev.blitical.aphrodite.inventory.InventoryScreen;
import dev.blitical.aphrodite.inventory.Item;
import dev.blitical.aphrodite.inventory.ItemCell;
import dev.blitical.aphrodite.inventory.navigation.NavButtons;
import dev.blitical.aphrodite.item.ItemBuilder;
import dev.blitical.aphrodite.layout.Area;
import dev.blitical.aphrodite.layout.Pane;
import dev.blitical.aphrodite.layout.Position;
import dev.blitical.aphrodite.layout.navigation.PageState;
import dev.blitical.aphrodite.layout.navigation.PagedList;
import dev.blitical.aphrodite.layout.navigation.ScrollDirection;
import dev.blitical.aphrodite.layout.navigation.ScrollState;
import dev.blitical.aphrodite.layout.navigation.TabPane;
import dev.blitical.aphrodite.layout.navigation.TabState;
import dev.blitical.aphrodite.layout.pane.PatternPane;
import dev.blitical.aphrodite.layout.pane.ScrollPane;
import dev.blitical.aphrodite.reactive.MutableSignal;
import dev.blitical.aphrodite.reactive.Signal;
import dev.blitical.aphrodite.testkit.Scenario;
import dev.blitical.aphrodite.testkit.ScenarioContext;
import dev.blitical.aphrodite.testkit.ScenarioInfo;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

@ScenarioInfo(id = "navigation", description = "Tabs kept alive, a paged pattern region and a scrolled map",
        icon = Material.COMPASS)
public final class NavigationScenario implements Scenario {

    private static final @NotNull Signal<List<Integer>> NUMBERS =
            Signal.constant(IntStream.rangeClosed(1, 60).boxed().toList());

    private static final @NotNull InventoryScreen SCREEN = InventoryScreen.chest(6, Component.text("Navigation"),
            ui -> {
                TabState<Tab> tabs = TabState.of(ui, Tab.PAGES);
                ui.pane(Pane.filled(ItemBuilder.of(Material.BLACK_STAINED_GLASS_PANE).hideTooltip().element()));
                ui.slot(2, NavButtons.tab(tabs, Tab.PAGES, item(Material.BOOK, "Paged region")), 1);
                ui.slot(4, NavButtons.tab(tabs, Tab.SCROLL, item(Material.MAP, "Scrolled map")), 1);
                ui.slot(6, NavButtons.tab(tabs, Tab.COUNTER, item(Material.EMERALD, "Kept alive")), 1);
                ui.pane(TabPane.<Tab, ItemCell>from(tabs, NavigationScenario::content).keepAlive(), Position.of(0, 1),
                        Area.of(9, 5), 1);
            });

    @Override
    public void run(@NotNull ScenarioContext context) {
        SCREEN.open(context.player());
    }

    private static @NotNull Pane<ItemCell> content(@NotNull Tab tab) {
        return switch (tab) {
            case PAGES -> pagesTab();
            case SCROLL -> scrollTab();
            case COUNTER -> counterTab();
        };
    }

    /// The numbers flow around a centre item, so each page holds as many as there are `x` cells.
    private static @NotNull Pane<ItemCell> pagesTab() {
        return canvas -> {
            PageState pages = PageState.of(canvas, NUMBERS);
            ItemStack arrow = ItemBuilder.of(Material.ARROW)
                    .name(Component.text("Page {page} of {pages}", NamedTextColor.YELLOW))
                    .lore(Component.text("Shift-click to jump to the end", NamedTextColor.GRAY))
                    .build();
            canvas.pane(PatternPane.<ItemCell>of(
                            " xxxxxxx ",
                            " xxx#xxx ",
                            " xxxxxxx ",
                            "         ",
                            "<       >")
                    .bind('#', icon(Material.NETHER_STAR, "Centre"))
                    .bind('<', NavButtons.previous(pages, arrow))
                    .bind('>', NavButtons.next(pages, arrow))
                    .region('x', PagedList.of(pages, NUMBERS, number -> number, NavigationScenario::numbered)),
                    Position.ORIGIN);
        };
    }

    private static @NotNull Pane<ItemCell> scrollTab() {
        return canvas -> {
            ScrollState scroll = ScrollState.of(canvas, Area.of(20, 12));
            Pane<ItemCell> map = grid -> {
                for (int y = 0; y < 12; y++) {
                    for (int x = 0; x < 20; x++) {
                        Material wool = (x + y) % 2 == 0 ? Material.WHITE_WOOL : Material.LIGHT_BLUE_WOOL;
                        grid.set(x, y, icon(wool, x + ", " + y));
                    }
                }
            };
            canvas.pane(ScrollPane.of(map, scroll), Position.ORIGIN, Area.of(8, 5));
            canvas.set(8, 0, NavButtons.scroll(scroll, ScrollDirection.UP, ItemStack.of(Material.LIME_DYE)), 1);
            canvas.set(8, 1, NavButtons.scroll(scroll, ScrollDirection.LEFT, ItemStack.of(Material.YELLOW_DYE)), 1);
            canvas.set(8, 3, NavButtons.scroll(scroll, ScrollDirection.RIGHT, ItemStack.of(Material.ORANGE_DYE)), 1);
            canvas.set(8, 4, NavButtons.scroll(scroll, ScrollDirection.DOWN, ItemStack.of(Material.RED_DYE)), 1);
        };
    }

    /// Its count survives switching tabs, because the tab pane keeps it alive.
    private static @NotNull Pane<ItemCell> counterTab() {
        return canvas -> {
            MutableSignal<Integer> clicks = canvas.signal(0);
            canvas.set(4, 2, Item.of(canvas.computed(() -> ItemBuilder.of(Material.EMERALD)
                            .amount(Math.clamp(clicks.get(), 1, 64))
                            .name(Component.text("Clicked " + clicks.get() + " times", NamedTextColor.GREEN))
                            .build()))
                    .with(Item.onClick(click -> clicks.update(count -> count + 1))));
        };
    }

    private static @NotNull Element<ItemCell> icon(@NotNull Material material, @NotNull String name) {
        return Item.of(item(material, name));
    }

    private static @NotNull ItemStack item(@NotNull Material material, @NotNull String name) {
        return ItemBuilder.of(material).name(Component.text(name, NamedTextColor.WHITE)).build();
    }

    private static @NotNull Element<ItemCell> numbered(int number) {
        return ItemBuilder.of(Material.PAPER)
                .amount(Math.min(number, 64))
                .name(Component.text("Item #" + number, NamedTextColor.WHITE))
                .element();
    }

    private enum Tab {
        PAGES,
        SCROLL,
        COUNTER
    }
}
