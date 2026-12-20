package dev.blitical.aphrodite.core.platform;

import dev.blitical.aphrodite.core.AphroditeBuildConstants;

import java.util.List;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

/// The message Aphrodite logs once it started: version, how it is installed, and what it found on the server.
///
/// Each line is also available on its own, so `/aphrodite` can show the same facts in game.
public final class BootBanner {

    /// The pink of Aphrodite's name and logo.
    public static final @NotNull TextColor COLOR = TextColor.color(0xF7A8D8);
    public static final @NotNull List<String> ART = List.of(
        "    __      ",
        " .:--.'.    ",
        "/ |   \\ |   ",
        "`\" __ | |   ",
        " .'.''| |   ",
        "/ /   | |_  ",
        "\\ \\._,\\ '/  ",
        " `--'  `\"   "
    );

    private static final @NotNull String STANDALONE_NAME = "Aphrodite";
    private static final @NotNull String GITHUB = "https://github.com/Blitical/aphrodite/";
    private static final @NotNull String CHECK = "✔ ";
    private static final @NotNull String WARNING = "⚠ ";
    private static final @NotNull String INFO = "ℹ ";

    private BootBanner() {
    }

    public static void print(@NotNull Plugin host, long loadMillis, @NotNull PacketEventsState packetEvents) {
        List<Component> text = List.of(
            Component.empty(),
            Component.text("Aphrodite v" + AphroditeBuildConstants.VERSION, COLOR, TextDecoration.BOLD)
                .append(gray(" (Commit: " + AphroditeBuildConstants.COMMIT + ")")),
            loaded(host, loadMillis),
            github(),
            Component.empty(),
            packetEvents(packetEvents),
            folia(host),
            Component.empty());

        for (int line = 0; line < ART.size(); line++) {
            host.getComponentLogger().info(Component.text(ART.get(line), COLOR).append(text.get(line)));
        }
    }

    /// `Version: v1.0.0 (Commit: abc1234)`.
    public static @NotNull Component version() {
        return gray("Version: ").append(Component.text("v" + AphroditeBuildConstants.VERSION, COLOR))
            .append(gray(" (Commit: " + AphroditeBuildConstants.COMMIT + ")"));
    }

    /// `Loaded in 12ms`, or who shaded Aphrodite when it isn't the standalone plugin.
    public static @NotNull Component loaded(@NotNull Plugin host, long loadMillis) {
        String loaded = "Loaded in " + loadMillis + "ms";
        return gray(host.getName().equals(STANDALONE_NAME) ? loaded
            : "Shaded by " + host.getName() + " (" + loaded + ")");
    }

    /// The GitHub link, which opens when clicked.
    public static @NotNull Component github() {
        Component link = Component.text(GITHUB, NamedTextColor.AQUA).clickEvent(ClickEvent.openUrl(GITHUB));
        return gray("GitHub: ").append(link);
    }

    /// Whether PacketEvents is usable, and why not.
    public static @NotNull Component packetEvents(@NotNull PacketEventsState state) {
        Component status = state.isUsable()
            ? Component.text(CHECK + state.describe(), NamedTextColor.GREEN)
            : Component.text(WARNING + state.describe(), NamedTextColor.YELLOW);
        return gray("PacketEvents: ").append(status);
    }

    /// Whether the server runs Folia, or which server it is otherwise.
    public static @NotNull Component folia(@NotNull Plugin host) {
        Component status = ServerPlatform.isFolia()
            ? Component.text(CHECK + "Enabled", NamedTextColor.GREEN)
            : Component.text(INFO + "Using " + ServerPlatform.describe(host.getServer()), NamedTextColor.AQUA);
        return gray("Folia: ").append(status);
    }

    private static @NotNull TextComponent gray(@NotNull String text) {
        return Component.text(text, NamedTextColor.GRAY);
    }
}
