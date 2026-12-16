package dev.blitical.aphrodite.testkit.defaults;

import dev.blitical.aphrodite.Aphrodite;
import dev.blitical.aphrodite.AphroditeProvider;
import dev.blitical.aphrodite.testkit.Scenario;
import dev.blitical.aphrodite.testkit.ScenarioContext;
import dev.blitical.aphrodite.testkit.ScenarioInfo;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

@ScenarioInfo(id = "test", description = "Shows stats about Aphrodite", icon = Material.NETHER_STAR)
public final class AphroditeStatusScenario implements Scenario {

    @Override
    public void run(@NotNull ScenarioContext context) {
        Player player = context.player();
        Aphrodite aphrodite = AphroditeProvider.find().orElse(null);
        if (aphrodite == null) {
            player.sendMessage(Component.text("Aphrodite is not running", NamedTextColor.RED));
            return;
        }

        Aphrodite service = context.plugin().getServer().getServicesManager().load(Aphrodite.class);
        player.sendMessage(Component.text("Aphrodite " + aphrodite.version(), NamedTextColor.AQUA));
        player.sendMessage(Component.text("Host: " + aphrodite.host().getName(), NamedTextColor.GRAY));
        player.sendMessage(Component.text("Service registered: " + (service == aphrodite), NamedTextColor.GRAY));
    }
}
