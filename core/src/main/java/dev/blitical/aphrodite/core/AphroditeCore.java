package dev.blitical.aphrodite.core;

import dev.blitical.aphrodite.Aphrodite;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;

record AphroditeCore(@NotNull String version, @NotNull Plugin host) implements Aphrodite {

    AphroditeCore {
        Objects.requireNonNull(version, "version");
        Objects.requireNonNull(host, "host");
    }
}
