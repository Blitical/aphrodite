package dev.blitical.aphrodite.core.platform;

import dev.blitical.aphrodite.core.AphroditeBuildConstants;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

/// The message Aphrodite logs once it started: version, how it is installed, and what it found on the server.
public final class BootBanner {

    private static final @NotNull String STANDALONE_NAME = "Aphrodite";
    private static final @NotNull String GITHUB = "https://github.com/Blitical/aphrodite/";
    private static final @NotNull List<String> ART = List.of(
            "    __      ",
            " .:--.'.    ",
            "/ |   \\ |   ",
            "`\" __ | |   ",
            " .'.''| |   ",
            "/ /   | |_  ",
            "\\ \\._,\\ '/  ",
            " `--'  `\"   ");
    private static final @NotNull TextColor ART_COLOR = TextColor.color(0xF7A8D8);
    private static final @NotNull String CHECK = "✔ ";
    private static final @NotNull String WARNING = "⚠ ";
    private static final @NotNull String INFO = "ℹ ";

    private BootBanner() {
    }

    public static void print(@NotNull Plugin host, long loadMillis, @NotNull PacketEventsState packetEvents) {
        List<Component> text = List.of(
                Component.empty(),
                Component.text("Aphrodite v" + AphroditeBuildConstants.VERSION, ART_COLOR, TextDecoration.BOLD)
                        .append(gray(" (Commit: " + AphroditeBuildConstants.COMMIT + ")")),
                gray(loaded(host, loadMillis)),
                gray("GitHub: ").append(Component.text(GITHUB, NamedTextColor.AQUA)),
                Component.empty(),
                gray("PacketEvents: ").append(packetEvents(packetEvents)),
                gray("Folia: ").append(folia(host)),
                Component.empty());

        for (int line = 0; line < ART.size(); line++) {
            host.getComponentLogger().info(Component.text(ART.get(line), ART_COLOR).append(text.get(line)));
        }
    }

    private static @NotNull String loaded(@NotNull Plugin host, long loadMillis) {
        String loaded = "Loaded in " + loadMillis + "ms";
        return host.getName().equals(STANDALONE_NAME) ? loaded : "Shaded by " + host.getName() + " (" + loaded + ")";
    }

    private static @NotNull Component packetEvents(@NotNull PacketEventsState state) {
        return state.isUsable()
                ? Component.text(CHECK + state.describe(), NamedTextColor.GREEN)
                : Component.text(WARNING + state.describe(), NamedTextColor.YELLOW);
    }

    private static @NotNull Component folia(@NotNull Plugin host) {
        return ServerPlatform.isFolia()
                ? Component.text(CHECK + "Enabled", NamedTextColor.GREEN)
                : Component.text(INFO + "Using " + ServerPlatform.describe(host.getServer()), NamedTextColor.AQUA);
    }

    private static @NotNull TextComponent gray(@NotNull String text) {
        return Component.text(text, NamedTextColor.GRAY);
    }
}
