package dev.blitical.aphrodite.item;

import dev.blitical.aphrodite.element.Element;
import dev.blitical.aphrodite.inventory.Item;
import dev.blitical.aphrodite.inventory.ItemCell;
import io.papermc.paper.datacomponent.DataComponentBuilder;
import io.papermc.paper.datacomponent.DataComponentType;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.CustomModelData;
import io.papermc.paper.datacomponent.item.DyedItemColor;
import io.papermc.paper.datacomponent.item.ItemLore;
import io.papermc.paper.datacomponent.item.TooltipDisplay;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.ComponentLike;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.Style;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.jetbrains.annotations.NotNull;

/// Builds an [ItemStack] **in one readable chain**.
///
/// - Names and lore are **white and not italic** unless you style them, unlike Minecraft's purple italic default.
///   Pass `false` first, like `name(false, text)`, to keep Minecraft's default instead.
/// - Each call edits the same builder; [#build()] hands out **a fresh copy** every time, so one builder can make many
///   items.
/// - Not thread-safe: build on one thread, then share the built items.
///
/// ```java
/// ItemStack sword = ItemBuilder.of(Material.DIAMOND_SWORD)
///         .name(Component.text("Excalibur", NamedTextColor.GOLD))
///         .lore(Component.text("Legendary"), Component.text("Click to equip", NamedTextColor.GRAY))
///         .glint(true)
///         .build();
/// ```
public final class ItemBuilder {

    private static final @NotNull Style PLAIN = Style.style(NamedTextColor.WHITE,
            TextDecoration.ITALIC.withState(false));

    private @NotNull ItemStack item;

    private ItemBuilder(@NotNull ItemStack item) {
        this.item = item;
    }

    /// A builder for one item of `material`.
    ///
    /// @throws IllegalArgumentException if `material` isn't an item, like a wall sign block
    public static @NotNull ItemBuilder of(@NotNull Material material) {
        Objects.requireNonNull(material, "material");
        if (!material.isItem()) {
            throw new IllegalArgumentException(material + " is not an item");
        }
        return new ItemBuilder(ItemStack.of(material));
    }

    /// A builder starting from **a copy of** `item`.
    public static @NotNull ItemBuilder from(@NotNull ItemStack item) {
        return new ItemBuilder(Objects.requireNonNull(item, "item").clone());
    }

    /// A builder taking over `item` itself, for items nobody else holds.
    static @NotNull ItemBuilder adopt(@NotNull ItemStack item) {
        return new ItemBuilder(item);
    }

    /// Replaces the name. **White and not italic** unless `name` says otherwise.
    public @NotNull ItemBuilder name(@NotNull ComponentLike name) {
        return name(true, name);
    }

    /// Replaces the name.
    ///
    /// @param plain whether it is white and not italic unless `name` says otherwise, instead of purple and italic
    public @NotNull ItemBuilder name(boolean plain, @NotNull ComponentLike name) {
        item.setData(DataComponentTypes.CUSTOM_NAME, text(plain, name));
        return this;
    }

    /// Replaces the lore with `lines`. **White and not italic** unless a line says otherwise.
    public @NotNull ItemBuilder lore(@NotNull ComponentLike @NotNull ... lines) {
        return lore(true, Arrays.asList(lines));
    }

    /// Replaces the lore with `lines`.
    ///
    /// @param plain whether lines are white and not italic unless they say otherwise, instead of purple and italic
    public @NotNull ItemBuilder lore(boolean plain, @NotNull ComponentLike @NotNull ... lines) {
        return lore(plain, Arrays.asList(lines));
    }

    /// Replaces the lore with `lines`. **White and not italic** unless a line says otherwise.
    public @NotNull ItemBuilder lore(@NotNull List<? extends ComponentLike> lines) {
        return lore(true, lines);
    }

    /// Replaces the lore with `lines`.
    ///
    /// @param plain whether lines are white and not italic unless they say otherwise, instead of purple and italic
    public @NotNull ItemBuilder lore(boolean plain, @NotNull List<? extends ComponentLike> lines) {
        List<Component> shown = new ArrayList<>(lines.size());
        for (ComponentLike line : lines) {
            shown.add(text(plain, line));
        }
        item.setData(DataComponentTypes.LORE, ItemLore.lore(shown));
        return this;
    }

    /// Adds `lines` below the current lore. **White and not italic** unless a line says otherwise.
    public @NotNull ItemBuilder addLore(@NotNull ComponentLike @NotNull ... lines) {
        return addLore(true, lines);
    }

    /// Adds `lines` below the current lore.
    ///
    /// @param plain whether lines are white and not italic unless they say otherwise, instead of purple and italic
    public @NotNull ItemBuilder addLore(boolean plain, @NotNull ComponentLike @NotNull ... lines) {
        ItemLore current = item.getData(DataComponentTypes.LORE);
        List<Component> extended = new ArrayList<>(current == null ? List.of() : current.lines());
        for (ComponentLike line : lines) {
            extended.add(text(plain, line));
        }
        item.setData(DataComponentTypes.LORE, ItemLore.lore(extended));
        return this;
    }

    /// Items that don't stack, like tools, get a bigger stack size, **except items that can be damaged**: the game
    /// refuses stacks of those.
    ///
    /// @throws IllegalArgumentException if `amount` is not between 1 and 99, or more than a damageable item stacks to
    public @NotNull ItemBuilder amount(int amount) {
        if (amount < 1 || amount > 99) {
            throw new IllegalArgumentException("An item amount goes from 1 to 99, got " + amount);
        }
        boolean damageable = item.getData(DataComponentTypes.MAX_DAMAGE) != null;
        if (damageable && amount > item.getMaxStackSize()) {
            throw new IllegalArgumentException(item.getType() + " can be damaged, so it can't stack to " + amount);
        }
        if (amount > item.getMaxStackSize()) {
            item.setData(DataComponentTypes.MAX_STACK_SIZE, amount);
        }
        item.setAmount(amount);
        return this;
    }

    /// Forces the enchantment shimmer on (`true`) or off (`false`), whatever the enchantments say.
    public @NotNull ItemBuilder glint(boolean shown) {
        item.setData(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, shown);
        return this;
    }

    /// Draws the item with the resource pack model `model`, like `myplugin:coin`.
    public @NotNull ItemBuilder model(@NotNull Key model) {
        item.setData(DataComponentTypes.ITEM_MODEL, Objects.requireNonNull(model, "model"));
        return this;
    }

    /// Sets the numbers a resource pack's model can switch on.
    public @NotNull ItemBuilder modelData(float @NotNull ... numbers) {
        CustomModelData.Builder data = CustomModelData.customModelData();
        for (float number : numbers) {
            data.addFloat(number);
        }
        item.setData(DataComponentTypes.CUSTOM_MODEL_DATA, data);
        return this;
    }

    /// Colours dyeable items, like leather armour.
    public @NotNull ItemBuilder color(@NotNull Color color) {
        Objects.requireNonNull(color, "color");
        item.setData(DataComponentTypes.DYED_COLOR, DyedItemColor.dyedItemColor(color));
        return this;
    }

    public @NotNull ItemBuilder unbreakable() {
        item.setData(DataComponentTypes.UNBREAKABLE);
        return this;
    }

    /// Hides the whole tooltip, so hovering shows nothing. Good for background panes.
    public @NotNull ItemBuilder hideTooltip() {
        item.setData(DataComponentTypes.TOOLTIP_DISPLAY, TooltipDisplay.tooltipDisplay().hideTooltip(true));
        return this;
    }

    /// Hides the tooltip lines of `components`, like [DataComponentTypes#ATTRIBUTE_MODIFIERS].
    public @NotNull ItemBuilder hide(@NotNull DataComponentType @NotNull ... components) {
        TooltipDisplay current = item.getData(DataComponentTypes.TOOLTIP_DISPLAY);
        TooltipDisplay.Builder display = TooltipDisplay.tooltipDisplay().addHiddenComponents(components);
        if (current != null) {
            display.hideTooltip(current.hideTooltip());
            current.hiddenComponents().forEach(display::addHiddenComponents);
        }
        item.setData(DataComponentTypes.TOOLTIP_DISPLAY, display);
        return this;
    }

    /// Sets the data component `type` to `data`, for anything this builder has no method of its own for.
    ///
    /// ```java
    /// builder.data(DataComponentTypes.MAX_DAMAGE, 50);
    /// ```
    public <T> @NotNull ItemBuilder data(DataComponentType.@NotNull Valued<T> type, @NotNull T data) {
        item.setData(Objects.requireNonNull(type, "type"), Objects.requireNonNull(data, "data"));
        return this;
    }

    /// Sets the data component `type` to what `data` builds, like [ItemLore#lore()].
    public <T> @NotNull ItemBuilder data(DataComponentType.@NotNull Valued<T> type,
            @NotNull DataComponentBuilder<T> data) {
        item.setData(Objects.requireNonNull(type, "type"), Objects.requireNonNull(data, "data"));
        return this;
    }

    /// Adds the data component `type`, which carries no value, like [DataComponentTypes#GLIDER].
    public @NotNull ItemBuilder data(DataComponentType.@NotNull NonValued type) {
        item.setData(Objects.requireNonNull(type, "type"));
        return this;
    }

    /// Changes the item in ways this builder doesn't cover. `editor` gets **a copy**, which the builder takes over
    /// once `editor` returns, so keeping it changes nothing later.
    public @NotNull ItemBuilder editItem(@NotNull Consumer<? super ItemStack> editor) {
        Objects.requireNonNull(editor, "editor");
        ItemStack working = item.clone();
        editor.accept(working);
        item = working.clone();
        return this;
    }

    /// Changes the item's meta, which is saved back once `editor` returns.
    public @NotNull ItemBuilder editMeta(@NotNull Consumer<? super ItemMeta> editor) {
        item.editMeta(Objects.requireNonNull(editor, "editor"));
        return this;
    }

    /// Changes the item's meta as `type`, like [org.bukkit.inventory.meta.SkullMeta] for heads. It is saved back
    /// once `editor` returns.
    ///
    /// @throws IllegalArgumentException if the item's meta isn't a `type`
    public <M extends ItemMeta> @NotNull ItemBuilder editMeta(@NotNull Class<M> type,
            @NotNull Consumer<? super M> editor) {
        Objects.requireNonNull(type, "type");
        if (!item.editMeta(type, Objects.requireNonNull(editor, "editor"))) {
            throw new IllegalArgumentException(item.getType() + " has no " + type.getSimpleName());
        }
        return this;
    }

    /// Changes the data plugins store on the item, like an id to recognise it by later.
    ///
    /// ```java
    /// builder.editPersistentData(data -> data.set(key, PersistentDataType.STRING, "coin"));
    /// ```
    public @NotNull ItemBuilder editPersistentData(@NotNull Consumer<? super PersistentDataContainer> editor) {
        Objects.requireNonNull(editor, "editor");
        item.editPersistentDataContainer(editor::accept);
        return this;
    }

    /// A new copy of the item.
    public @NotNull ItemStack build() {
        return item.clone();
    }

    /// The item as a cell.
    public @NotNull ItemCell cell() {
        return ItemCell.item(item);
    }

    /// An element always showing the item, like [Item#of(ItemStack)].
    public @NotNull Element<ItemCell> element() {
        return Item.of(item);
    }

    private static @NotNull Component text(boolean plain, @NotNull ComponentLike text) {
        Component shown = Objects.requireNonNull(text, "text").asComponent();
        return plain ? plain(shown) : shown;
    }

    /// Wraps `text` in a white, upright parent, which its own colours and decorations still override.
    private static @NotNull Component plain(@NotNull Component text) {
        return Component.text().style(PLAIN).append(text).build();
    }
}
