package dev.blitical.aphrodite.plugin;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.tree.LiteralCommandNode;
import dev.blitical.aphrodite.core.AphroditeRuntime;
import dev.blitical.aphrodite.dialog.DialogScreen;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

/// The `/aphrodite` command: shows the [AboutDialog] to players, and the same lines in chat to everyone else.
final class AphroditeCommand {

    static final @NotNull String DESCRIPTION = "Shows what Aphrodite is and how it runs";

    private AphroditeCommand() {
    }

    static @NotNull LiteralCommandNode<CommandSourceStack> create(@NotNull Plugin host,
            @NotNull AphroditeRuntime runtime) {
        DialogScreen about = AboutDialog.create(host, runtime);
        return Commands.literal("aphrodite")
                .executes(context -> {
                    CommandSourceStack source = context.getSource();
                    if (source.getExecutor() instanceof Player player) {
                        about.open(player);
                    } else {
                        CommandSender sender = source.getSender();
                        AboutDialog.lines(sender, host, runtime).forEach(sender::sendMessage);
                    }
                    return Command.SINGLE_SUCCESS;
                })
                .build();
    }
}
