package dev.blitical.aphrodite.event.bridge;

import org.jetbrains.annotations.NotNull;

/// Connects **an event platform** to Aphrodite screens, like PacketEvents or another plugin's own event bus.
///
/// - [#bind(BridgeBinder)] runs once, when the bridge is registered, and declares which events the platform
///   delivers. Nothing is subscribed yet.
/// - Aphrodite subscribes to the platform **only while some screen listens** to one of its events, and lets go a
///   moment after the last listener is gone.
/// - Each event class goes to the bridge with the **most specific** base type that matches it.
/// - Bukkit events are bridged already.
/// - Events from another thread reach handlers **later**, on the viewer's thread. If the platform recycles its
///   events, like PacketEvents does with packets, decode them into your own record before handing them over.
///
/// ```java
/// record BundleSelect(Player viewer, int slot, int selected) {}
///
/// Registration bundles = aphrodite.events().bridge(binder -> binder.catchAll(BundleSelect.class, sink -> {
///     PacketListenerCommon listener = PacketEvents.getAPI().getEventManager().registerListener(
///             new PacketListenerAbstract() {
///                 @Override
///                 public void onPacketReceive(PacketReceiveEvent event) {
///                     if (event.getPacketType() == PacketType.Play.Client.SELECT_BUNDLE_ITEM
///                             && event.getPlayer() instanceof Player viewer) {
///                         var packet = new WrapperPlayClientSelectBundleItem(event);
///                         sink.accept(new BundleSelect(viewer, packet.getSlotId(), packet.getSelectedItemIndex()));
///                     }
///                 }
///             });
///     return () -> PacketEvents.getAPI().getEventManager().unregisterListener(listener);
/// }));
/// ```
@FunctionalInterface
public interface EventBridge {

    void bind(@NotNull BridgeBinder binder);
}
