package dev.blitical.aphrodite.testkit.defaults;

import dev.blitical.aphrodite.element.Element;
import dev.blitical.aphrodite.inventory.InventoryScreen;
import dev.blitical.aphrodite.inventory.Item;
import dev.blitical.aphrodite.inventory.ItemCell;
import dev.blitical.aphrodite.layout.Area;
import dev.blitical.aphrodite.layout.Pane;
import dev.blitical.aphrodite.layout.Position;
import dev.blitical.aphrodite.layout.pane.Pages;
import dev.blitical.aphrodite.reactive.MutableSignal;
import dev.blitical.aphrodite.reactive.Signal;
import dev.blitical.aphrodite.testkit.Scenario;
import dev.blitical.aphrodite.testkit.ScenarioContext;
import dev.blitical.aphrodite.testkit.ScenarioInfo;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.stream.IntStream;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

@ScenarioInfo(id = "pages", description = "100 items over pages, arrows hide at the ends", icon = Material.BOOK)
public final class PagesScenario implements Scenario {

    private static final int PER_PAGE = 28;
    private static final @NotNull Signal<List<Integer>> NUMBERS =
            Signal.constant(IntStream.rangeClosed(1, 100).boxed().toList());

    private static final @NotNull InventoryScreen SCREEN = InventoryScreen.chest(6, Component.text("Pages"), ui -> {
        MutableSignal<Integer> page = ui.signal(0);
        int lastPage = Pages.pageCount(NUMBERS.peek().size(), PER_PAGE) - 1;

        ui.pane(Pane.filled(Item.of(ItemStack.of(Material.GRAY_STAINED_GLASS_PANE))));
        ui.pane(Pages.split(page, NUMBERS, PER_PAGE, number -> number, PagesScenario::numbered), Position.of(1, 1),
                Area.of(7, 4), 1);
        ui.slot(45, arrow("Previous page", page, -1, () -> page.get() > 0), 1);
        ui.slot(53, arrow("Next page", page, 1, () -> page.get() < lastPage), 1);
    });

    @Override
    public void run(@NotNull ScenarioContext context) {
        SCREEN.open(context.player());
    }

    /// An arrow that **passes while it can't be used**, so the background shows instead and clicks don't reach it.
    private static @NotNull Element<ItemCell> arrow(@NotNull String name, @NotNull MutableSignal<Integer> page,
            int step, @NotNull BooleanSupplier usable) {
        ItemStack icon = ItemStack.of(Material.ARROW);
        icon.editMeta(meta -> meta.displayName(Component.text(name, NamedTextColor.YELLOW)));
        ItemCell shown = ItemCell.item(icon);

        Element<ItemCell> arrow = context -> context.computed(() -> usable.getAsBoolean() ? shown : ItemCell.pass());
        return arrow.with(Item.onClick(click -> page.update(current -> current + step)));
    }

    private static @NotNull Element<ItemCell> numbered(int number) {
        ItemStack item = ItemStack.of(Material.PAPER, Math.min(number, 64));
        item.editMeta(meta -> meta.displayName(Component.text("Item #" + number, NamedTextColor.WHITE)));
        return Item.of(item);
    }
}
