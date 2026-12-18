package dev.blitical.aphrodite.testkit.defaults.menus;

import dev.blitical.aphrodite.inventory.InventoryScreen;
import java.util.Objects;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

/// One window to try from the [MenusScenario] picker.
///
/// @param name what the picker calls it
/// @param icon the picker's icon
/// @param screen the screen it opens
record MenuDemo(@NotNull String name, @NotNull Material icon, @NotNull InventoryScreen screen) {

    MenuDemo {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(icon, "icon");
        Objects.requireNonNull(screen, "screen");
    }

    static @NotNull ItemStack named(@NotNull Material material, @NotNull String name) {
        ItemStack item = ItemStack.of(material);
        item.editMeta(meta -> meta.displayName(Component.text(name, NamedTextColor.GOLD)));
        return item;
    }
}
