package dev.blitical.aphrodite.core.inventory;

import dev.blitical.aphrodite.core.layout.Transparency;
import dev.blitical.aphrodite.inventory.ItemCell;
import org.jetbrains.annotations.NotNull;

enum ItemCellTransparency implements Transparency<ItemCell> {
    INSTANCE;

    @Override
    public @NotNull ItemCell pass() {
        return ItemCell.pass();
    }

    @Override
    public boolean isPass(@NotNull ItemCell cell) {
        return cell instanceof ItemCell.Pass;
    }
}
