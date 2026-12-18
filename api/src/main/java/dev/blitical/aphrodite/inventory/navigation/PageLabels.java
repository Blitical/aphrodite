package dev.blitical.aphrodite.inventory.navigation;

import dev.blitical.aphrodite.layout.navigation.PageState;
import io.papermc.paper.datacomponent.DataComponentType;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.ItemLore;
import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;
import java.util.regex.Pattern;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextReplacementConfig;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// Fills `{page}` and `{pages}` in an item's name and lore with **the page shown and the page count**, from 1.
final class PageLabels {

    private static final @NotNull Pattern PLACEHOLDER = Pattern.compile("\\{pages?}");

    private PageLabels() {
    }

    /// Labels for `icon`, or nothing to do if it has no placeholder, so plain icons cost nothing.
    static @NotNull UnaryOperator<ItemStack> of(@NotNull PageState pages, @NotNull ItemStack icon) {
        if (!hasPlaceholder(icon)) {
            return UnaryOperator.identity();
        }
        return item -> {
            String page = Integer.toString(pages.current().get() + 1);
            String count = Integer.toString(pages.count().get());
            TextReplacementConfig replacement = TextReplacementConfig.builder()
                    .match(PLACEHOLDER)
                    .replacement((match, builder) -> builder.content(match.group().equals("{page}") ? page : count))
                    .build();
            replace(item, DataComponentTypes.CUSTOM_NAME, replacement);
            replace(item, DataComponentTypes.ITEM_NAME, replacement);
            ItemLore lore = item.getData(DataComponentTypes.LORE);
            if (lore != null) {
                List<Component> lines = new ArrayList<>(lore.lines().size());
                lore.lines().forEach(line -> lines.add(line.replaceText(replacement)));
                item.setData(DataComponentTypes.LORE, ItemLore.lore(lines));
            }
            return item;
        };
    }

    private static void replace(@NotNull ItemStack item, @NotNull DataComponentType.Valued<Component> type,
            @NotNull TextReplacementConfig replacement) {
        Component text = item.getData(type);
        if (text != null) {
            item.setData(type, text.replaceText(replacement));
        }
    }

    private static boolean hasPlaceholder(@NotNull ItemStack icon) {
        if (hasPlaceholder(icon.getData(DataComponentTypes.CUSTOM_NAME))
                || hasPlaceholder(icon.getData(DataComponentTypes.ITEM_NAME))) {
            return true;
        }
        ItemLore lore = icon.getData(DataComponentTypes.LORE);
        return lore != null && lore.lines().stream().anyMatch(PageLabels::hasPlaceholder);
    }

    private static boolean hasPlaceholder(@Nullable Component text) {
        return text != null && PLACEHOLDER.matcher(PlainTextComponentSerializer.plainText().serialize(text)).find();
    }
}
