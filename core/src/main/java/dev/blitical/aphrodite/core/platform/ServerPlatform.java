package dev.blitical.aphrodite.core.platform;

import org.bukkit.Server;
import org.jetbrains.annotations.NotNull;

/// What server software Aphrodite runs on.
public final class ServerPlatform {

    private static final boolean FOLIA = hasClass("io.papermc.paper.threadedregions.RegionizedServer");

    private ServerPlatform() {
    }

    /// Whether the server runs regions on separate threads, like Folia.
    public static boolean isFolia() {
        return FOLIA;
    }

    /// The server's name and Minecraft version, like `Paper 26.2`.
    public static @NotNull String describe(@NotNull Server server) {
        return server.getName() + " " + server.getMinecraftVersion();
    }

    private static boolean hasClass(@NotNull String name) {
        try {
            Class.forName(name, false, ServerPlatform.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException absent) {
            return false;
        }
    }
}
