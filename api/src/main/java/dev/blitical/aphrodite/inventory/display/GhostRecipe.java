package dev.blitical.aphrodite.inventory.display;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// A shaped recipe to show **as a ghost in a crafting grid**, like the recipe book shows one. Only the viewer sees it,
/// and it moves no items.
///
/// ```java
/// GhostRecipe.of(3, 1, List.of(stick, stick, stick), ladder);
/// ```
///
/// @param width       how many columns the recipe uses, 1 to 3
/// @param height      how many rows the recipe uses, 1 to 3
/// @param ingredients `width` × `height` items, row by row. Null leaves a cell empty.
/// @param result      what it makes
public record GhostRecipe(int width, int height, @NotNull List<@Nullable ItemStack> ingredients,
        @NotNull ItemStack result) {

    private static final int MAX_SIDE = 3;

    /// @throws IllegalArgumentException if a side isn't 1 to 3, or there aren't `width` × `height` ingredients
    public GhostRecipe {
        if (width < 1 || width > MAX_SIDE || height < 1 || height > MAX_SIDE) {
            throw new IllegalArgumentException("A crafting recipe is 1 to 3 wide and tall, got " + width + " × "
                    + height);
        }
        if (ingredients.size() != width * height) {
            throw new IllegalArgumentException("A " + width + " × " + height + " recipe has " + width * height
                    + " ingredients, got " + ingredients.size());
        }
        List<ItemStack> copied = new ArrayList<>(ingredients.size());
        for (ItemStack ingredient : ingredients) {
            copied.add(ingredient == null ? null : ingredient.clone());
        }
        ingredients = Collections.unmodifiableList(copied);
        result = Objects.requireNonNull(result, "result").clone();
    }

    public static @NotNull GhostRecipe of(int width, int height, @NotNull List<@Nullable ItemStack> ingredients,
            @NotNull ItemStack result) {
        return new GhostRecipe(width, height, ingredients, result);
    }
}
