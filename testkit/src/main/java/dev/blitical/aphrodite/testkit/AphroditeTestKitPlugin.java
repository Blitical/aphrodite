package dev.blitical.aphrodite.testkit;

import dev.blitical.aphrodite.testkit.command.TestKitCommand;
import dev.blitical.aphrodite.testkit.registry.ScenarioDiscovery;
import dev.blitical.aphrodite.testkit.registry.ScenarioRegistry;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import org.bukkit.plugin.java.JavaPlugin;

public final class AphroditeTestKitPlugin extends JavaPlugin {

    @Override
    public void onEnable() {
        ScenarioDiscovery discovery = new ScenarioDiscovery(getFile().toPath(), getClassLoader(), getLogger());
        ScenarioRegistry registry = new ScenarioRegistry(discovery.discover());
        getLogger().info("Registered " + registry.size() + " scenario(s)");

        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> {
            event.registrar().register(TestKitCommand.create(this, registry), "Opens Aphrodite's test scenarios");
        });
    }
}
