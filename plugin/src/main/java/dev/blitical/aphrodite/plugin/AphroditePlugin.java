package dev.blitical.aphrodite.plugin;

import dev.blitical.aphrodite.core.AphroditeRuntime;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.Nullable;

public final class AphroditePlugin extends JavaPlugin {

    private @Nullable AphroditeRuntime runtime;

    @Override
    public void onEnable() {
        AphroditeRuntime started = AphroditeRuntime.start(this);
        runtime = started;
        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> event.registrar()
                .register(AphroditeCommand.create(this, started), AphroditeCommand.DESCRIPTION));
    }

    @Override
    public void onDisable() {
        AphroditeRuntime activeRuntime = runtime;
        if (activeRuntime != null) {
            activeRuntime.close();
            runtime = null;
        }
    }
}
