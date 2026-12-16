package dev.blitical.aphrodite;

import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

/**
 * Entry point of the Aphrodite API. Obtain it through {@link AphroditeProvider}.
 */
public interface Aphrodite {

    @NotNull String version();

    /**
     * The plugin running this instance: the Aphrodite plugin when installed, or the shading plugin otherwise.
     */
    @NotNull Plugin host();
}
