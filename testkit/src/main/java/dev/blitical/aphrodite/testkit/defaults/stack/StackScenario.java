package dev.blitical.aphrodite.testkit.defaults.stack;

import dev.blitical.aphrodite.testkit.Scenario;
import dev.blitical.aphrodite.testkit.ScenarioContext;
import dev.blitical.aphrodite.testkit.ScenarioInfo;
import org.bukkit.Material;
import org.jetbrains.annotations.NotNull;

@ScenarioInfo(id = "screen-stack", description = "Push, back, results, home, replace, frozen and locked screens",
        icon = Material.LADDER)
public final class StackScenario implements Scenario {

    @Override
    public void run(@NotNull ScenarioContext context) {
        StackScreens.HUB.open(context.player());
    }
}
