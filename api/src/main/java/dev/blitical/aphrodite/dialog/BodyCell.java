package dev.blitical.aphrodite.dialog;

import java.util.Objects;
import net.kyori.adventure.text.Component;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// What one element draws into **one part of a dialog's body**, top to bottom.
///
/// - [#pass()]: draws nothing, so the part is **left out** of the dialog.
/// - [#text(Component)]: a paragraph of text.
/// - [#item(ItemStack)]: an item, with an optional description beside it.
public sealed interface BodyCell permits BodyCell.Pass, BodyCell.Text, BodyCell.Item {

    /// The width of text, in pixels, unless you give one.
    int DEFAULT_WIDTH = 200;

    static @NotNull BodyCell pass() {
        return Pass.INSTANCE;
    }

    static @NotNull Text text(@NotNull Component text) {
        return new Text(text, DEFAULT_WIDTH);
    }

    /// @param width how wide the paragraph may get before it wraps, from 1 to 1024 pixels
    static @NotNull Text text(@NotNull Component text, int width) {
        return new Text(text, width);
    }

    /// An item drawn **from a copy of** `item`, 16 × 16 pixels, with its count and tooltip.
    static @NotNull Item item(@NotNull ItemStack item) {
        return new Item(item, null, true, true, Item.DEFAULT_SIZE, Item.DEFAULT_SIZE);
    }

    record Pass() implements BodyCell {

        private static final @NotNull Pass INSTANCE = new Pass();
    }

    /// @param width how wide the paragraph may get before it wraps, from 1 to 1024 pixels
    record Text(@NotNull Component text, int width) implements BodyCell {

        public Text {
            Objects.requireNonNull(text, "text");
            if (width < 1 || width > 1024) {
                throw new IllegalArgumentException("A text's width goes from 1 to 1024, got " + width);
            }
        }
    }

    /// @param description text beside the item, or null
    /// @param decorations whether its count and durability bar show
    /// @param tooltip whether hovering it shows its tooltip
    /// @param width the space it takes, from 1 to 256 pixels
    /// @param height the space it takes, from 1 to 256 pixels
    record Item(@NotNull ItemStack item, @Nullable Component description, boolean decorations, boolean tooltip,
            int width, int height) implements BodyCell {

        public static final int DEFAULT_SIZE = 16;

        public Item {
            item = Objects.requireNonNull(item, "item").clone();
            if (item.isEmpty()) {
                throw new IllegalArgumentException("A dialog can't show an empty item");
            }
            checkSize(width, "width");
            checkSize(height, "height");
        }

        /// **A copy of** the item, so changing it changes nothing here.
        @Override
        public @NotNull ItemStack item() {
            return item.clone();
        }

        public @NotNull Item described(@Nullable Component text) {
            return new Item(item, text, decorations, tooltip, width, height);
        }

        public @NotNull Item withoutDecorations() {
            return new Item(item, description, false, tooltip, width, height);
        }

        public @NotNull Item withoutTooltip() {
            return new Item(item, description, decorations, false, width, height);
        }

        public @NotNull Item sized(int newWidth, int newHeight) {
            return new Item(item, description, decorations, tooltip, newWidth, newHeight);
        }

        private static void checkSize(int size, @NotNull String name) {
            if (size < 1 || size > 256) {
                throw new IllegalArgumentException("An item's " + name + " goes from 1 to 256, got " + size);
            }
        }
    }
}
