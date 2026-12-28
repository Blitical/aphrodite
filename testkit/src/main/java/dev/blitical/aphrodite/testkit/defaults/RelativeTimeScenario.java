package dev.blitical.aphrodite.testkit.defaults;

import dev.blitical.aphrodite.inventory.InventoryScreen;
import dev.blitical.aphrodite.inventory.Item;
import dev.blitical.aphrodite.reactive.MutableSignal;
import dev.blitical.aphrodite.reactive.Signal;
import dev.blitical.aphrodite.reactive.time.RelativeTimeFormat;
import dev.blitical.aphrodite.reactive.time.RelativeUnit;
import dev.blitical.aphrodite.testkit.Scenario;
import dev.blitical.aphrodite.testkit.ScenarioContext;
import dev.blitical.aphrodite.testkit.ScenarioInfo;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

@ScenarioInfo(
        id = "relative-time",
        description = "Live relative timestamps, countdowns, and polled state",
        icon = Material.CLOCK)
public final class RelativeTimeScenario implements Scenario {

    private static final @NotNull RelativeTimeFormat COUNTDOWN_FORMAT = RelativeTimeFormat.longEnglish()
            .clampToNow(true)
            .justNowLabel("Ready!");

    private static final @NotNull InventoryScreen SCREEN = InventoryScreen.chest(3, Component.text("Relative Time"),
            ui -> {
                Instant openedAt = Instant.now();
                Signal<String> openedAgo = ui.relativeTime(openedAt);

                MutableSignal<Instant> cooldownEnd = ui.signal(openedAt.plusSeconds(15));
                Signal<Component> cooldownText = ui.relativeTime(cooldownEnd, COUNTDOWN_FORMAT.format(rt -> {
                    String text = COUNTDOWN_FORMAT.format(rt);
                    NamedTextColor color = rt.isNow()
                            ? NamedTextColor.GREEN
                            : rt.unit() == RelativeUnit.SECOND && rt.amount() <= 5
                                    ? NamedTextColor.RED
                                    : NamedTextColor.YELLOW;
                    return Component.text(text, color);
                }));

                Signal<Integer> ping = ui.poll(20, () -> ui.viewer().getPing());

                ui.slot(11, Item.of(ui.computed(() -> clockItem("Opened", Component.text(openedAgo.get(),
                        NamedTextColor.GRAY)))));

                ui.slot(13, Item.of(ui.computed(() -> clockItem("Cooldown (click to reset)", cooldownText.get())))
                        .with(Item.onClick(click -> cooldownEnd.set(Instant.now().plus(Duration.ofSeconds(15))))));

                ui.slot(15, Item.of(ui.computed(() -> clockItem("Live Ping",
                        Component.text(ping.get() + " ms", NamedTextColor.AQUA)))));
            });

    @Override
    public void run(@NotNull ScenarioContext context) {
        SCREEN.open(context.player());
    }

    private static @NotNull ItemStack clockItem(@NotNull String title, @NotNull Component status) {
        ItemStack item = ItemStack.of(Material.CLOCK);
        item.editMeta(meta -> {
            meta.displayName(Component.text(title, NamedTextColor.WHITE));
            meta.lore(List.of(status));
        });
        return item;
    }
}
