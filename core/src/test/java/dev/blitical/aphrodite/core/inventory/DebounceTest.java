package dev.blitical.aphrodite.core.inventory;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.blitical.aphrodite.core.canvas.CanvasSession;
import dev.blitical.aphrodite.core.canvas.TestCanvas;
import dev.blitical.aphrodite.core.event.EventInterest;
import dev.blitical.aphrodite.core.reactive.ManualDomain;
import dev.blitical.aphrodite.core.reactive.ReactiveScope;
import dev.blitical.aphrodite.element.Element;
import dev.blitical.aphrodite.event.Target;
import dev.blitical.aphrodite.inventory.ClickArea;
import dev.blitical.aphrodite.inventory.Item;
import dev.blitical.aphrodite.inventory.ItemCell;
import dev.blitical.aphrodite.reactive.Scope;
import dev.blitical.aphrodite.reactive.Signal;
import java.util.concurrent.atomic.AtomicInteger;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(5)
final class DebounceTest {

    private final ManualDomain domain = new ManualDomain();
    private final Scope scope = ReactiveScope.root(domain);
    private final CanvasSession<ItemCell> session =
            new CanvasSession<>(scope, TestCanvas.viewer(), ItemCellTransparency.INSTANCE, EventInterest.NONE, 1, 1);
    private final AtomicInteger purchases = new AtomicInteger();

    @Test
    void clicksCountOnlyOnceTheElementHasBeenStill() {
        Signal<ItemCell> shown = Signal.constant(ItemCell.empty());
        Element<ItemCell> button = context -> shown;
        session.canvas().set(0, 0, button
                .with(Item.onClick(click -> purchases.incrementAndGet()))
                .with(Item.debounce(10)));

        click();
        assertEquals(0, purchases.get(), "a click as the button appears is ignored");

        domain.advance(10);
        click();
        click();
        assertEquals(1, purchases.get(), "a double-click counts once");

        domain.advance(9);
        click();
        domain.advance(1);
        click();
        assertEquals(2, purchases.get(), "blocked clicks don't extend the wait");
    }

    private void click() {
        TestCanvas.deliver(session, new Click(TestCanvas.viewer(), Target.slot(0), 0, ClickArea.TOP, ClickType.LEFT,
                InventoryAction.PICKUP_ALL, -1, 0, false, false), 0);
    }
}
