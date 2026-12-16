package dev.blitical.aphrodite.testkit;

import java.util.Objects;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

public record ScenarioContext(@NotNull Plugin plugin, @NotNull Player player) {

    public ScenarioContext {
        Objects.requireNonNull(plugin, "plugin");
        Objects.requireNonNull(player, "player");
    }
}
