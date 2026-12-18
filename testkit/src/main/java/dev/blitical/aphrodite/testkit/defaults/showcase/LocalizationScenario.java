package dev.blitical.aphrodite.testkit.defaults.showcase;

import dev.blitical.aphrodite.inventory.InventoryScreen;
import dev.blitical.aphrodite.inventory.Item;
import dev.blitical.aphrodite.item.ItemBuilder;
import dev.blitical.aphrodite.locale.Locales;
import dev.blitical.aphrodite.locale.Localize;
import dev.blitical.aphrodite.reactive.Signal;
import dev.blitical.aphrodite.testkit.Scenario;
import dev.blitical.aphrodite.testkit.ScenarioContext;
import dev.blitical.aphrodite.testkit.ScenarioInfo;
import java.util.Locale;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.translation.MiniMessageTranslationStore;
import net.kyori.adventure.translation.GlobalTranslator;
import org.bukkit.Material;
import org.jetbrains.annotations.NotNull;

@ScenarioInfo(id = "localization", description = "Titles and items in the viewer's language (English or German)",
        icon = Material.WRITABLE_BOOK)
public final class LocalizationScenario implements Scenario {

    static {
        MiniMessageTranslationStore store = MiniMessageTranslationStore.create(Key.key("aphrodite", "testkit"));
        store.defaultLocale(Locale.US);
        store.register("testkit.locale.title", Locale.US, "<dark_purple>Your language");
        store.register("testkit.locale.title", Locale.GERMANY, "<dark_purple>Deine Sprache");
        store.register("testkit.locale.hello", Locale.US, "<green>Hello, <arg:0>!");
        store.register("testkit.locale.hello", Locale.GERMANY, "<green>Hallo, <arg:0>!");
        store.register("testkit.locale.hint", Locale.US, "<gray>Switch your game language to German");
        store.register("testkit.locale.hint", Locale.GERMANY, "<gray>Stell dein Spiel auf Englisch um");
        GlobalTranslator.translator().addSource(store);
    }

    private static final @NotNull InventoryScreen SCREEN = InventoryScreen.chest(3, Component.text("Language"),
            ui -> {
                Signal<Locale> locale = Locales.of(ui);
                Localize.title(ui, Component.translatable("testkit.locale.title"));
                ui.slot(13, ItemBuilder.of(Material.OAK_SIGN)
                        .name(Component.translatable("testkit.locale.hello", Component.text(ui.viewer().getName())))
                        .lore(Component.translatable("testkit.locale.hint"))
                        .element()
                        .with(Localize.item(locale)), 1);
                ui.slot(15, Item.of(ui.computed(() -> ItemBuilder.of(Material.GLOBE_BANNER_PATTERN)
                        .name(Component.text(locale.get().getDisplayName(locale.get())))
                        .build())), 1);
            });

    @Override
    public void run(@NotNull ScenarioContext context) {
        SCREEN.open(context.player());
    }
}
