package dev.blitical.aphrodite.inventory.click;

import java.util.Objects;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/// The viewer **clicked a recipe in their recipe book** while the screen showed, sent to the whole screen.
///
/// - The game never moves items for it: the screen owns its slots.
/// - Show what the recipe needs with [dev.blitical.aphrodite.inventory.display.ClientDisplay#showGhostRecipe].
///
/// ```java
/// ui.on(RecipeBookClick.class, click -> {
///     display.showGhostRecipe(recipes.ghostOf(click.recipe()));
///     return Propagation.CONSUME;
/// });
/// ```
///
/// @param viewer  who clicked
/// @param recipe  the recipe's key
/// @param makeAll whether they shift-clicked it, asking for as many as possible
public record RecipeBookClick(@NotNull Player viewer, @NotNull NamespacedKey recipe, boolean makeAll) {

    public RecipeBookClick {
        Objects.requireNonNull(viewer, "viewer");
        Objects.requireNonNull(recipe, "recipe");
    }
}
