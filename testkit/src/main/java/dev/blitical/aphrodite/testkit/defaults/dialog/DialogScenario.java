package dev.blitical.aphrodite.testkit.defaults.dialog;

import dev.blitical.aphrodite.testkit.Scenario;
import dev.blitical.aphrodite.testkit.ScenarioContext;
import dev.blitical.aphrodite.testkit.ScenarioInfo;
import org.bukkit.Material;
import org.jetbrains.annotations.NotNull;

@ScenarioInfo(id = "dialogs", description = "Dialog fields, live text, locks and stacking with chests",
        icon = Material.WRITABLE_BOOK)
public final class DialogScenario implements Scenario {

    @Override
    public void run(@NotNull ScenarioContext context) {
        DialogScreens.SHOWCASE.open(context.player());
    }
}
