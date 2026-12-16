package dev.blitical.aphrodite.plugin;

import dev.blitical.aphrodite.core.AphroditeRuntime;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.Nullable;

public final class AphroditePlugin extends JavaPlugin {

    private @Nullable AphroditeRuntime runtime;

    @Override
    public void onEnable() {
        runtime = AphroditeRuntime.start(this);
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
