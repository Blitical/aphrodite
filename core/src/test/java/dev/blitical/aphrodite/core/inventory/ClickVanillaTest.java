package dev.blitical.aphrodite.core.inventory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.blitical.aphrodite.core.canvas.TestCanvas;
import dev.blitical.aphrodite.element.Modifier;
import dev.blitical.aphrodite.event.EventHandler;
import dev.blitical.aphrodite.event.Propagation;
import dev.blitical.aphrodite.event.Target;
import dev.blitical.aphrodite.inventory.ClickArea;
import dev.blitical.aphrodite.inventory.InventoryClick;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(5)
final class ClickVanillaTest {

    private final TestCanvas test = new TestCanvas(1, 1);
    private final List<String> log = new ArrayList<>();

    @Test
    void consumingWithoutAllowingKeepsVanillaCancelled() {
        button(click -> Propagation.CONSUME);

        Click click = click(ClickArea.TOP, InventoryAction.PICKUP_ALL);
        test.session.dispatch(click, 0);

        assertTrue(click.cancelsVanilla());
    }

    @Test
    void allowingVanillaDoesNotStopTheEvent() {
        button(click -> {
            click.allowVanilla();
            return Propagation.PASS;
        });
        test.session.fallbacks().set(InventoryClick.class, click -> log.add("fallback"));

        Click click = click(ClickArea.TOP, InventoryAction.PICKUP_ALL);
        test.session.dispatch(click, 0);

        assertTrue(click.isVanillaAllowed());
        assertEquals(List.of("fallback"), log);
    }

    @Test
    void allowedClicksOnTheScreenStayCancelled() {
        button(click -> {
            click.allowVanilla();
            return Propagation.CONSUME;
        });

        Click pickup = click(ClickArea.TOP, InventoryAction.PICKUP_ALL);
        test.session.dispatch(pickup, 0);
        Click swap = click(ClickArea.TOP, InventoryAction.HOTBAR_SWAP);
        test.session.dispatch(swap, 0);

        assertTrue(pickup.cancelsVanilla());
        assertTrue(swap.cancelsVanilla());
    }

    @Test
    void unhandledClicksAreCancelledAndClicksMovingItemsIntoTheScreenStayCancelled() {
        Click ignored = click(ClickArea.PLAYER, InventoryAction.PICKUP_ALL);
        test.session.dispatch(ignored, -1);
        assertTrue(ignored.cancelsVanilla());

        test.session.fallbacks().set(InventoryClick.class, InventoryClick::allowVanilla);
        Click shiftIntoScreen = click(ClickArea.PLAYER, InventoryAction.MOVE_TO_OTHER_INVENTORY);
        test.session.dispatch(shiftIntoScreen, -1);
        Click collect = click(ClickArea.PLAYER, InventoryAction.COLLECT_TO_CURSOR);
        test.session.dispatch(collect, -1);
        Click ownInventory = click(ClickArea.PLAYER, InventoryAction.PICKUP_ALL);
        test.session.dispatch(ownInventory, -1);

        assertTrue(shiftIntoScreen.cancelsVanilla());
        assertTrue(collect.cancelsVanilla());
        assertFalse(ownInventory.cancelsVanilla());
    }

    private void button(@NotNull EventHandler<InventoryClick> handler) {
        test.canvas().set(0, 0, TestCanvas.text("button").with(Modifier.on(InventoryClick.class, handler)));
    }

    private @NotNull Click click(@NotNull ClickArea area, @NotNull InventoryAction action) {
        int rawSlot = area == ClickArea.TOP ? 0 : 30;
        return new Click(TestCanvas.viewer(), Target.slot(rawSlot), rawSlot, area, ClickType.LEFT, action, -1, 0,
                false);
    }
}
