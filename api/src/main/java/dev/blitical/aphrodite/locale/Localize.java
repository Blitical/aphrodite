package dev.blitical.aphrodite.locale;

import dev.blitical.aphrodite.element.Bind;
import dev.blitical.aphrodite.element.Modifier;
import dev.blitical.aphrodite.inventory.InventoryCanvas;
import dev.blitical.aphrodite.inventory.ItemCell;
import dev.blitical.aphrodite.reactive.Signal;
import io.papermc.paper.datacomponent.DataComponentType;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.ItemLore;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.translation.GlobalTranslator;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

/// Shows **translatable text in each viewer's own language**.
///
/// - Use [Component#translatable(String)] for your text, and register the translations with Adventure's
///   [GlobalTranslator] once, when your plugin enables.
/// - Keys nobody registered are left for the client, so vanilla keys like `block.minecraft.stone` still work.
///
/// ```java
/// MiniMessageTranslationStore store = MiniMessageTranslationStore.create(Key.key("shop", "messages"));
/// store.register("shop.title", Locale.US, "<gold>Shop");
/// store.register("shop.title", Locale.GERMANY, "<gold>Laden");
/// GlobalTranslator.translator().addSource(store);
///
/// Signal<Locale> locale = Locales.of(ui);
/// Localize.title(ui, Component.translatable("shop.title"));
/// ui.slot(13, Item.of(buyIcon).with(Localize.item(locale)), 1);
/// ```
public final class Localize {

    private Localize() {
    }

    /// `text` translated for `locale`.
    public static @NotNull Component text(@NotNull Component text, @NotNull Locale locale) {
        return GlobalTranslator.render(Objects.requireNonNull(text, "text"), Objects.requireNonNull(locale, "locale"));
    }

    /// `item` with its name and lore translated for `locale`. The item itself isn't changed.
    public static @NotNull ItemStack item(@NotNull ItemStack item, @NotNull Locale locale) {
        ItemStack translated = Objects.requireNonNull(item, "item").clone();
        Objects.requireNonNull(locale, "locale");
        translateName(translated, DataComponentTypes.CUSTOM_NAME, locale);
        translateName(translated, DataComponentTypes.ITEM_NAME, locale);
        ItemLore lore = translated.getData(DataComponentTypes.LORE);
        if (lore != null) {
            List<Component> lines = lore.lines().stream().map(line -> text(line, locale)).toList();
            translated.setData(DataComponentTypes.LORE, ItemLore.lore(lines));
        }
        return translated;
    }

    /// A modifier translating the name and lore of the item it wraps, **following `locale`**.
    public static @NotNull Modifier<ItemCell> item(@NotNull Signal<Locale> locale) {
        return Bind.to(Objects.requireNonNull(locale, "locale"),
                (cell, language) -> cell.mapItem(item -> item(item, language)));
    }

    /// A modifier translating the name and lore of the item it wraps for the viewer, see [Locales#of].
    public static @NotNull Modifier<ItemCell> item() {
        return element -> context -> item(Locales.of(context)).modify(element).render(context);
    }

    /// Makes the window title `title`, translated for the viewer and **following their language**.
    public static void title(@NotNull InventoryCanvas ui, @NotNull Component title) {
        Objects.requireNonNull(title, "title");
        Signal<Locale> locale = Locales.of(ui);
        ui.title(ui.computed(() -> text(title, locale.get())));
    }

    private static void translateName(@NotNull ItemStack item, DataComponentType.@NotNull Valued<Component> type,
            @NotNull Locale locale) {
        Component name = item.getData(type);
        if (name != null) {
            item.setData(type, text(name, locale));
        }
    }
}
