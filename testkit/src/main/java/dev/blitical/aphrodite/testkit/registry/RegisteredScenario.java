package dev.blitical.aphrodite.testkit.registry;

import dev.blitical.aphrodite.testkit.Scenario;
import dev.blitical.aphrodite.testkit.ScenarioContext;
import java.util.Objects;
import java.util.logging.Level;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

public record RegisteredScenario(@NotNull String id, @NotNull String description, @NotNull Material icon,
        @NotNull ScenarioSource source, @NotNull Scenario scenario) {

    public RegisteredScenario {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(description, "description");
        Objects.requireNonNull(icon, "icon");
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(scenario, "scenario");
    }

    /// Runs the scenario on **the player's own scheduler**.
    ///
    /// Failures are reported to the player, not just the console.
    public void launch(@NotNull Plugin plugin, @NotNull Player player) {
        player.getScheduler().run(plugin, task -> runReportingFailures(plugin, player), null);
    }

    private void runReportingFailures(@NotNull Plugin plugin, @NotNull Player player) {
        try {
            scenario.run(new ScenarioContext(plugin, player));
        } catch (RuntimeException exception) {
            plugin.getLogger().log(Level.SEVERE, "Scenario '" + id + "' failed", exception);
            player.sendMessage(Component.text("Scenario '" + id + "' failed: " + exception, NamedTextColor.RED));
        }
    }
}
