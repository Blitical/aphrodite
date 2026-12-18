package dev.blitical.aphrodite.testkit.defaults;

import dev.blitical.aphrodite.element.Element;
import dev.blitical.aphrodite.inventory.InventoryCanvas;
import dev.blitical.aphrodite.inventory.InventoryScreen;
import dev.blitical.aphrodite.inventory.Item;
import dev.blitical.aphrodite.inventory.ItemCell;
import dev.blitical.aphrodite.inventory.Slider;
import dev.blitical.aphrodite.layout.Area;
import dev.blitical.aphrodite.layout.Pane;
import dev.blitical.aphrodite.layout.Position;
import dev.blitical.aphrodite.layout.Rotation;
import dev.blitical.aphrodite.layout.pane.AnimatedPane;
import dev.blitical.aphrodite.layout.pane.Flow;
import dev.blitical.aphrodite.layout.pane.FlowPane;
import dev.blitical.aphrodite.layout.pane.PatternPane;
import dev.blitical.aphrodite.reactive.MutableSignal;
import dev.blitical.aphrodite.reactive.time.Flash;
import dev.blitical.aphrodite.testkit.Scenario;
import dev.blitical.aphrodite.testkit.ScenarioContext;
import dev.blitical.aphrodite.testkit.ScenarioInfo;
import java.util.List;
import java.util.stream.IntStream;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

/// A tour of the panes and controls: an animated banner, a centered flow with gaps, a rotated pattern, a slider,
/// a toggle, a cycle button and a debounced buy button with a blinking warning.
@ScenarioInfo(id = "panes", description = "Animated, flow, rotated and pattern panes plus controls",
        icon = Material.PAINTING)
public final class PanesScenario implements Scenario {

    private static final @NotNull List<Material> TOOLS =
            List.of(Material.IRON_SWORD, Material.BOW, Material.IRON_AXE, Material.IRON_PICKAXE);
    private static final @NotNull List<String> MODES = List.of("Easy", "Normal", "Hard");

    private static final @NotNull InventoryScreen SCREEN = InventoryScreen.chest(6, Component.text("Panes"),
            PanesScenario::setup);

    @Override
    public void run(@NotNull ScenarioContext context) {
        SCREEN.open(context.player());
    }

    private static void setup(@NotNull InventoryCanvas ui) {
        ui.pane(Pane.filled(Item.of(named(Material.GRAY_STAINED_GLASS_PANE, " ", NamedTextColor.GRAY))));
        ui.pane(banner(), Position.ORIGIN, Area.of(9, 1));

        List<Element<ItemCell>> tools = TOOLS.stream()
                .map(tool -> Item.of(named(tool, tool.name(), NamedTextColor.WHITE)))
                .toList();
        ui.pane(FlowPane.of(tools).flow(Flow.rows().gap(1).align(Flow.Alignment.CENTER)), Position.of(0, 1),
                Area.of(7, 3));

        Pane<ItemCell> colors = PatternPane.<ItemCell>of("RGB")
                .bind('R', Item.of(named(Material.RED_WOOL, "Red", NamedTextColor.RED)))
                .bind('G', Item.of(named(Material.GREEN_WOOL, "Green", NamedTextColor.GREEN)))
                .bind('B', Item.of(named(Material.BLUE_WOOL, "Blue", NamedTextColor.BLUE)))
                .rotate(Rotation.CLOCKWISE_90);
        ui.pane(colors, Position.of(8, 1));

        MutableSignal<Boolean> locked = ui.signal(false);
        MutableSignal<String> mode = ui.signal(MODES.getFirst());
        MutableSignal<Integer> volume = ui.signal(3);
        ui.slot(36, Item.toggle(locked, named(Material.IRON_BARS, "Shop locked", NamedTextColor.RED),
                named(Material.OAK_DOOR, "Shop open", NamedTextColor.GREEN)));
        ui.pane(Slider.of(volume, Item.of(named(Material.LIME_STAINED_GLASS_PANE, "Volume", NamedTextColor.GREEN)),
                Item.of(named(Material.BLACK_STAINED_GLASS_PANE, "Volume", NamedTextColor.DARK_GRAY))),
                Position.of(1, 4), Area.of(7, 1));
        ui.slot(44, Item.cycle(mode, MODES, choice -> named(Material.COMPARATOR, "Mode: " + choice,
                NamedTextColor.YELLOW)));
        ui.slot(49, buyButton(ui, locked));
    }

    private static @NotNull Pane<ItemCell> banner() {
        List<Pane<ItemCell>> frames = IntStream.range(0, 3)
                .mapToObj(PanesScenario::bannerFrame)
                .toList();
        return AnimatedPane.of(10, frames);
    }

    private static @NotNull Pane<ItemCell> bannerFrame(int frame) {
        Element<ItemCell> lit = Item.of(named(Material.YELLOW_STAINED_GLASS_PANE, "Aphrodite", NamedTextColor.GOLD));
        return canvas -> {
            for (int x = frame; x < canvas.width(); x += 3) {
                canvas.set(x, 0, lit);
            }
        };
    }

    private static @NotNull Element<ItemCell> buyButton(@NotNull InventoryCanvas ui,
            @NotNull MutableSignal<Boolean> locked) {
        MutableSignal<Integer> purchases = ui.signal(0);
        Flash<String> warning = ui.flash(Flash.astable(5, 5).times(3));

        Element<ItemCell> icon = context -> context.computed(() -> ItemCell.item(named(Material.EMERALD,
                "Buy (bought " + purchases.get() + ")", NamedTextColor.GREEN)));
        return icon
                .with(Item.loreWhen(warning, message -> Component.text(message, NamedTextColor.RED)))
                .with(Item.onClick(click -> {
                    if (locked.peek()) {
                        warning.show("The shop is locked");
                    } else {
                        purchases.update(count -> count + 1);
                    }
                }))
                .with(Item.debounce(10));
    }

    private static @NotNull ItemStack named(@NotNull Material material, @NotNull String name,
            @NotNull NamedTextColor color) {
        ItemStack item = ItemStack.of(material);
        item.editMeta(meta -> meta.displayName(Component.text(name, color)));
        return item;
    }
}
