package dev.blitical.aphrodite.inventory;

import java.util.Objects;
import java.util.function.UnaryOperator;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

/// What one element draws into **one inventory slot**.
///
/// - [#pass()]: draws nothing, so **the layer below shows through**.
/// - [#empty()]: draws air and **hides the layers below**.
/// - [#item(ItemStack)]: draws an item.
///
/// Clicks are handled with events and modifiers, never stored in the cell.
public sealed interface ItemCell permits ItemCell.Pass, ItemCell.Empty, ItemCell.Filled {

    static @NotNull ItemCell pass() {
        return Pass.INSTANCE;
    }

    static @NotNull ItemCell empty() {
        return Empty.INSTANCE;
    }

    /// A cell showing **a copy of** `item`. An empty stack (like air) gives [#empty()].
    ///
    /// Changing `item` afterwards doesn't change the cell.
    static @NotNull ItemCell item(@NotNull ItemStack item) {
        Objects.requireNonNull(item, "item");
        return item.isEmpty() ? Empty.INSTANCE : new Filled(item);
    }

    /// Changes the item, if this cell has one. [#pass()] and [#empty()] stay as they are.
    ///
    /// `mapper` gets **a copy** of the item, so it may edit and return it directly.
    ///
    /// ```java
    /// cell.mapItem(item -> {
    ///     item.lore(List.of(Component.text("Not enough coins", NamedTextColor.RED)));
    ///     return item;
    /// });
    /// ```
    @NotNull ItemCell mapItem(@NotNull UnaryOperator<ItemStack> mapper);

    record Pass() implements ItemCell {

        private static final @NotNull Pass INSTANCE = new Pass();

        @Override
        public @NotNull ItemCell mapItem(@NotNull UnaryOperator<ItemStack> mapper) {
            Objects.requireNonNull(mapper, "mapper");
            return this;
        }
    }

    record Empty() implements ItemCell {

        private static final @NotNull Empty INSTANCE = new Empty();

        @Override
        public @NotNull ItemCell mapItem(@NotNull UnaryOperator<ItemStack> mapper) {
            Objects.requireNonNull(mapper, "mapper");
            return this;
        }
    }

    /// A cell showing an item. It keeps **its own copy**, and hands out copies, so nobody can change it later.
    record Filled(@NotNull ItemStack item) implements ItemCell {

        public Filled {
            item = Objects.requireNonNull(item, "item").clone();
        }

        /// A copy of the item, free to change.
        @Override
        public @NotNull ItemStack item() {
            return item.clone();
        }

        @Override
        public @NotNull ItemCell mapItem(@NotNull UnaryOperator<ItemStack> mapper) {
            Objects.requireNonNull(mapper, "mapper");
            return ItemCell.item(Objects.requireNonNull(mapper.apply(item.clone()), "The item mapper returned null"));
        }
    }
}
