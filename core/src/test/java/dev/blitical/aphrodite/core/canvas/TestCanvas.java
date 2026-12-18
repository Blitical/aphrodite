package dev.blitical.aphrodite.core.canvas;

import dev.blitical.aphrodite.core.event.Dispatch;
import dev.blitical.aphrodite.core.event.EventInterest;
import dev.blitical.aphrodite.core.layout.Transparency;
import dev.blitical.aphrodite.core.reactive.ManualDomain;
import dev.blitical.aphrodite.core.reactive.ReactiveScope;
import dev.blitical.aphrodite.element.Element;
import dev.blitical.aphrodite.event.TargetedEvent;
import dev.blitical.aphrodite.reactive.Scope;
import dev.blitical.aphrodite.reactive.Signal;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/// A string canvas on a [ManualDomain], for testing layout and routing **without a server**.
///
/// - `""` passes. Any other string is opaque.
/// - [#shown()] reads every cell through effects, like a real screen does.
public final class TestCanvas {

    public static final @NotNull String PASS = "";
    public static final @NotNull Transparency<String> STRINGS = new Transparency<>() {
        @Override
        public @NotNull String pass() {
            return PASS;
        }

        @Override
        public boolean isPass(@NotNull String cell) {
            return cell.isEmpty();
        }
    };

    public final @NotNull ManualDomain domain = new ManualDomain();
    public final @NotNull Scope scope = ReactiveScope.root(domain);
    public final @NotNull CanvasSession<String> session;
    private final @NotNull List<String> shown = new ArrayList<>();
    private final int @NotNull [] cellRuns;

    public TestCanvas(int width, int height) {
        this(width, height, EventInterest.NONE);
    }

    public TestCanvas(int width, int height, @NotNull EventInterest interest) {
        session = new CanvasSession<>(scope, viewer(), STRINGS, interest, width, height);
        cellRuns = new int[width * height];
    }

    /// Subscribes every cell, recording what it shows and how often it changed.
    public @NotNull TestCanvas watch() {
        for (int index = 0; index < session.size(); index++) {
            int cell = index;
            shown.add(PASS);
            scope.effect(() -> {
                shown.set(cell, session.cell(cell).get());
                cellRuns[cell]++;
            });
        }
        return this;
    }

    /// Delivers `event` like a screen does: targeted events at `cell` (`-1` for none), the rest to every listener.
    ///
    /// @return whether a handler consumed it
    public boolean deliver(@NotNull Object event, int cell) {
        return deliver(session, event, cell);
    }

    public static boolean deliver(@NotNull CanvasSession<?> session, @NotNull Object event, int cell) {
        Dispatch dispatch = Dispatch.direct(event, viewer());
        return event instanceof TargetedEvent ? session.dispatch(dispatch, cell) : session.broadcast(dispatch);
    }

    public @NotNull CanvasContext<String> canvas() {
        return session.canvas();
    }

    public @NotNull List<String> shown() {
        domain.drain();
        return List.copyOf(shown);
    }

    public int runs(int cell) {
        return cellRuns[cell];
    }

    public static @NotNull Element<String> text(@NotNull String text) {
        Signal<String> constant = Signal.constant(text);
        return context -> constant;
    }

    /// A player stand-in. Only identity methods work; anything else returns `null`.
    public static @NotNull Player viewer() {
        return (Player) Proxy.newProxyInstance(Player.class.getClassLoader(), new Class<?>[] {Player.class},
                (proxy, method, arguments) -> switch (method.getName()) {
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "equals" -> proxy == arguments[0];
                    case "toString" -> "TestViewer";
                    default -> null;
                });
    }
}
