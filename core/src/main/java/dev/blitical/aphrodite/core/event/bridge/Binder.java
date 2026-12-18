package dev.blitical.aphrodite.core.event.bridge;

import dev.blitical.aphrodite.event.bridge.BridgeBinder;
import dev.blitical.aphrodite.event.bridge.CatchAllBinding;
import dev.blitical.aphrodite.event.bridge.PerEventBinding;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

/// Collects what one bridge declares. **Only usable while the bridge binds.**
final class Binder implements BridgeBinder {

    private final @NotNull Plugin plugin;
    private final @NotNull List<Declaration> declared = new ArrayList<>(1);
    private boolean done;

    Binder(@NotNull Plugin plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
    }

    @Override
    public <B> void perEvent(@NotNull Class<B> baseType, @NotNull PerEventBinding<B> binding) {
        add(new PerEventDeclaration<>(baseType, binding));
    }

    @Override
    public <B> void catchAll(@NotNull Class<B> baseType, @NotNull CatchAllBinding<B> binding) {
        add(new CatchAllDeclaration<>(baseType, binding));
    }

    @Override
    public @NotNull Plugin plugin() {
        return plugin;
    }

    /// Ends the binding and returns what was declared.
    @NotNull List<Declaration> finish() {
        done = true;
        return List.copyOf(declared);
    }

    private void add(@NotNull Declaration declaration) {
        if (done) {
            throw new IllegalStateException("A bridge can only declare its events while it binds");
        }
        for (Declaration other : declared) {
            if (other.baseType() == declaration.baseType()) {
                throw new IllegalArgumentException("The bridge declared " + declaration.baseType().getName()
                        + " twice");
            }
        }
        declared.add(declaration);
    }
}
