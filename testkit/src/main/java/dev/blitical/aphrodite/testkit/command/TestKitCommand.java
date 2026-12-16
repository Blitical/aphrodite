package dev.blitical.aphrodite.testkit.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.tree.LiteralCommandNode;
import dev.blitical.aphrodite.testkit.registry.RegisteredScenario;
import dev.blitical.aphrodite.testkit.registry.ScenarioRegistry;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

/// The `/testkit` command.
///
/// - `/testkit` opens the scenario menu.
/// - `/testkit <id>` launches a scenario directly.
public final class TestKitCommand {

    public static final String PERMISSION = "aphrodite.testkit";
    private static final String SCENARIO_ARGUMENT = "scenario";

    private TestKitCommand() {
    }

    public static @NotNull LiteralCommandNode<CommandSourceStack>
    create(@NotNull Plugin plugin, @NotNull ScenarioRegistry registry) {
        return Commands.literal("testkit")
            .requires(source -> source.getSender().hasPermission(PERMISSION))
            .executes(context -> openMenu(context, registry))
            .then(Commands.argument(SCENARIO_ARGUMENT, StringArgumentType.word())
                .suggests((context, builder) -> {
                    String typed = builder.getRemainingLowerCase();
                    registry.all().stream()
                        .map(RegisteredScenario::id)
                        .filter(id -> id.startsWith(typed))
                        .forEach(builder::suggest);
                    return builder.buildFuture();
                })
                .executes(context -> launch(context, plugin, registry)))
            .build();
    }

    private static int openMenu(
        @NotNull CommandContext<CommandSourceStack> context,
        @NotNull ScenarioRegistry registry
    ) {
        // TODO: Show inventory
        listScenarios(context.getSource(), registry);
        return Command.SINGLE_SUCCESS;
    }

    private static int launch(
        @NotNull CommandContext<CommandSourceStack> context,
        @NotNull Plugin plugin,
        @NotNull ScenarioRegistry registry
    ) {
        CommandSourceStack source = context.getSource();
        String id = StringArgumentType.getString(context, SCENARIO_ARGUMENT);
        RegisteredScenario scenario = registry.find(id).orElse(null);
        if (scenario == null) {
            source.getSender().sendMessage(Component.text("Unknown scenario '" + id + "'", NamedTextColor.RED));
            return 0;
        }
        if (!(source.getExecutor() instanceof Player player)) {
            source.getSender().sendMessage(Component.text("Scenarios must be run by a player", NamedTextColor.RED));
            return 0;
        }

        scenario.launch(plugin, player);
        return Command.SINGLE_SUCCESS;
    }

    private static void listScenarios(@NotNull CommandSourceStack source, @NotNull ScenarioRegistry registry) {
        source.getSender().sendMessage(Component.text(registry.size() + " scenario(s):", NamedTextColor.GRAY));
        for (RegisteredScenario scenario : registry.all()) {
            source.getSender().sendMessage(
                Component.text(" - " + scenario.id() + " [" + scenario.source() + "] " + scenario.description(), NamedTextColor.GRAY)
            );
        }
    }
}
