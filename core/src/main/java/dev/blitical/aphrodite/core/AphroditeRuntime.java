package dev.blitical.aphrodite.core;

import dev.blitical.aphrodite.Aphrodite;
import dev.blitical.aphrodite.AphroditeProvider;
import dev.blitical.aphrodite.core.dialog.PaperDialogs;
import dev.blitical.aphrodite.core.event.bridge.EventHub;
import dev.blitical.aphrodite.core.flow.CloseLock;
import dev.blitical.aphrodite.core.flow.ScreenStarters;
import dev.blitical.aphrodite.core.hotbar.PaperHotbars;
import dev.blitical.aphrodite.core.inventory.PaperScreens;
import dev.blitical.aphrodite.core.packet.PacketFeatures;
import dev.blitical.aphrodite.core.platform.BootBanner;
import dev.blitical.aphrodite.core.platform.PacketEventsProbe;
import dev.blitical.aphrodite.core.platform.PacketEventsState;
import dev.blitical.aphrodite.core.reactive.paper.PaperReactive;
import org.bukkit.event.HandlerList;
import org.bukkit.event.inventory.InventoryEvent;
import org.bukkit.permissions.Permission;
import org.bukkit.permissions.PermissionDefault;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.ServicePriority;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;

/// Starts and stops Aphrodite **inside your own plugin** (the shaded setup).
///
/// - Call [#start(Plugin)] in `onEnable` and [#close()] in `onDisable`.
/// - The standalone Aphrodite plugin uses this exact class too.
/// - Closing it **closes every open Aphrodite screen**. Screens that can't close right away keep having their clicks
///   denied until they do, so no viewer is left with an unguarded screen.
public final class AphroditeRuntime implements AutoCloseable {

    private final @NotNull Aphrodite aphrodite;
    private final @NotNull PaperReactive reactive;
    private final @NotNull PaperScreens screens;
    private final @NotNull PaperHotbars hotbars;
    private final @NotNull PaperDialogs dialogs;
    private final @NotNull EventHub events;
    private final @NotNull PacketFeatures packets;
    private final long loadMillis;
    private final @NotNull AtomicBoolean closed = new AtomicBoolean();

    private AphroditeRuntime(@NotNull Aphrodite aphrodite, @NotNull PaperReactive reactive,
                             @NotNull PaperScreens screens, @NotNull PaperHotbars hotbars, @NotNull PaperDialogs dialogs,
                             @NotNull EventHub events, @NotNull PacketFeatures packets, long loadMillis) {
        this.aphrodite = Objects.requireNonNull(aphrodite, "aphrodite");
        this.reactive = Objects.requireNonNull(reactive, "reactive");
        this.screens = Objects.requireNonNull(screens, "screens");
        this.hotbars = Objects.requireNonNull(hotbars, "hotbars");
        this.dialogs = Objects.requireNonNull(dialogs, "dialogs");
        this.events = Objects.requireNonNull(events, "events");
        this.packets = Objects.requireNonNull(packets, "packets");
        this.loadMillis = loadMillis;
    }

    public static @NotNull AphroditeRuntime start(@NotNull Plugin host) {
        Objects.requireNonNull(host, "host");
        long started = System.nanoTime();
        PaperReactive reactive = new PaperReactive(host);
        EventHub events = new EventHub(host);
        PacketEventsProbe packetEvents = new PacketEventsProbe(host);
        PacketFeatures packets = new PacketFeatures(host, packetEvents);
        ScreenStarters starters = new ScreenStarters();
        PaperScreens screens = new PaperScreens(host, reactive, events, packets, starters);
        PaperHotbars hotbars = new PaperHotbars(host, reactive, packets, screens.mapIds());
        PaperDialogs dialogs = new PaperDialogs(host, reactive, events, starters, screens);
        // A dialog the viewer sees hears their events, except window events, which always name a window.
        events.routeTo((viewer, event, target, channel) -> {
            if (event instanceof InventoryEvent || !dialogs.route(viewer, event, target, channel)) {
                screens.route(viewer, event, target, channel);
            }
        });
        Aphrodite aphrodite = new AphroditeCore(AphroditeBuildConstants.VERSION, host, reactive, events, screens,
            hotbars, dialogs, packets);

        AphroditeProvider.register(aphrodite);
        host.getServer().getServicesManager().register(Aphrodite.class, aphrodite, host, ServicePriority.Normal);
        host.getServer().getPluginManager().registerEvents(screens.listener(), host);
        host.getServer().getPluginManager().registerEvents(hotbars.listener(), host);
        host.getServer().getPluginManager().registerEvents(dialogs.listener(), host);
        registerPermissions(host.getServer().getPluginManager());
        long loadMillis = (System.nanoTime() - started) / 1_000_000;
        BootBanner.print(host, loadMillis, packetEvents.state());
        return new AphroditeRuntime(aphrodite, reactive, screens, hotbars, dialogs, events, packets, loadMillis);
    }

    /// Declares Aphrodite's permissions **as off for everyone, operators included**, unless a plugin declared them.
    private static void registerPermissions(@NotNull PluginManager plugins) {
        if (plugins.getPermission(CloseLock.BYPASS_PERMISSION) == null) {
            plugins.addPermission(new Permission(CloseLock.BYPASS_PERMISSION,
                "Lets players close Aphrodite screens that are locked", PermissionDefault.FALSE));
        }
    }

    public @NotNull Aphrodite aphrodite() {
        return aphrodite;
    }

    /// How long [#start(Plugin)] took, in milliseconds.
    public long loadMillis() {
        return loadMillis;
    }

    /// What Aphrodite finds out about PacketEvents **right now**, which may differ from what it found at startup.
    public @NotNull PacketEventsState packetEvents() {
        return packets.probe().state();
    }

    @Override
    public void close() {
        if (!closed.compareAndSet(false, true)) {
            return;
        }

        hotbars.shutdown(() -> HandlerList.unregisterAll(hotbars.listener()));
        // Dialogs go first, so the screens below them end with them instead of on their own.
        dialogs.shutdown();
        HandlerList.unregisterAll(dialogs.listener());
        // The listener keeps denying clicks on screens that couldn't close yet, so it leaves only after the last one.
        screens.shutdown(() -> HandlerList.unregisterAll(screens.listener()));
        aphrodite.host().getServer().getServicesManager().unregister(Aphrodite.class, aphrodite);
        AphroditeProvider.unregister(aphrodite);
        events.close();
        packets.close();
        reactive.close();
    }
}
