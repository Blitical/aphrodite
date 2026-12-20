package dev.blitical.aphrodite.plugin;

import dev.blitical.aphrodite.core.AphroditeRuntime;
import dev.blitical.aphrodite.core.platform.BootBanner;
import dev.blitical.aphrodite.dialog.Body;
import dev.blitical.aphrodite.dialog.BodyCell;
import dev.blitical.aphrodite.dialog.Button;
import dev.blitical.aphrodite.dialog.DialogScreen;
import dev.blitical.aphrodite.element.Element;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.permissions.Permissible;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

/// What `/aphrodite` shows: **what Aphrodite is**, and for those with [#DETAILS_PERMISSION], **how it runs here**,
/// like the banner in the console.
final class AboutDialog {

    /// Shows the version, load time and server status, which tell outsiders more than they need.
    static final @NotNull String DETAILS_PERMISSION = "aphrodite.info";

    private static final @NotNull Component TITLE = Component.text("Aphrodite", BootBanner.COLOR, TextDecoration.BOLD);
    private static final @NotNull Component TAGLINE =
        Component.text("A reactive GUI framework for Paper and Folia.", NamedTextColor.GRAY);
    private static final int WIDTH = 300;

    private AboutDialog() {
    }

    static @NotNull DialogScreen create(@NotNull Plugin host, @NotNull AphroditeRuntime runtime) {
        return DialogScreen.of(TITLE, ui -> {
            List<TextComponent> art = BootBanner.ART
                .stream()
                .map(s -> Component.text(s, BootBanner.COLOR))
                .toList();
            ui.body(paragraph(Component.join(JoinConfiguration.newlines(), art)));

            ui.body(paragraph(TAGLINE));
            ui.body(paragraph(BootBanner.github()));
            if (ui.viewer().hasPermission(DETAILS_PERMISSION)) {
                ui.body(paragraph(Component.join(JoinConfiguration.newlines(), details(host, runtime))));
            }
            ui.exit(Button.of(Component.translatable("gui.done")));
        });
    }

    /// The same facts as lines of chat, for senders that can't see a dialog, like the console.
    static @NotNull List<Component> lines(@NotNull Permissible sender, @NotNull Plugin host,
                                          @NotNull AphroditeRuntime runtime) {
        List<Component> lines = new ArrayList<>(List.of(TITLE, TAGLINE, BootBanner.github()));
        if (sender.hasPermission(DETAILS_PERMISSION)) {
            lines.addAll(details(host, runtime));
        }
        return lines;
    }

    /// Checked again each time, since PacketEvents can be enabled or reloaded after Aphrodite started.
    private static @NotNull List<Component> details(@NotNull Plugin host, @NotNull AphroditeRuntime runtime) {
        return List.of(
            BootBanner.version(),
            BootBanner.loaded(host, runtime.loadMillis()),
            Component.empty(),
            BootBanner.packetEvents(runtime.packetEvents()),
            BootBanner.folia(host)
        );
    }

    private static @NotNull Element<BodyCell> paragraph(@NotNull Component text) {
        return Body.of(BodyCell.text(text, WIDTH));
    }
}
