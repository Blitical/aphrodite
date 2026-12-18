package dev.blitical.aphrodite.core.inventory;

import dev.blitical.aphrodite.core.inventory.menu.MenuSupport;
import dev.blitical.aphrodite.inventory.menu.MenuKind;
import dev.blitical.aphrodite.reactive.MutableSignal;
import dev.blitical.aphrodite.reactive.Scope;
import dev.blitical.aphrodite.reactive.Signal;
import java.util.Objects;
import java.util.Optional;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Merchant;
import org.bukkit.inventory.view.builder.InventoryViewBuilder;
import org.bukkit.inventory.view.builder.LocationInventoryViewBuilder;
import org.bukkit.inventory.view.builder.MerchantInventoryViewBuilder;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// The Paper window a session shows, built with Paper's menu types so **every window works like the real block**.
///
/// - It remembers what the screen rendered in each slot, so a window that fills its result slot by itself, like an
///   anvil, can be overridden, and a new window can be filled the same way.
/// - **Windows like the crafting table give their items back to the player when they close.** [#clear()] empties
///   the window first, so rendered items never end up in the player's inventory.
/// - **Windows backed by a block sit one block below the world.** Paper gives them a fake block entity, and some of
///   those change the block at their position, like a lectern taking a book. Below the world the game refuses every
///   block change, so no block is placed. It is still the viewer's own chunk, which Folia requires.
/// - **That is not full isolation.** A lectern still emits game events and updates its neighbours from there, so
///   listeners for block or game events near the viewer may see them.
/// - Viewer's thread only.
final class MenuWindow {

    private final @NotNull Player viewer;
    private final @NotNull MenuKind<?> kind;
    private final @NotNull MenuSupport support;
    private final @NotNull MutableSignal<Optional<InventoryView>> view;
    private final @Nullable ItemStack @NotNull [] rendered;
    private @Nullable Merchant merchant;
    private @Nullable InventoryView replacement;
    private boolean detached;

    MenuWindow(@NotNull Player viewer, @NotNull Scope scope, @NotNull MenuKind<?> kind,
            @NotNull MenuSupport support) {
        this.viewer = Objects.requireNonNull(viewer, "viewer");
        this.kind = Objects.requireNonNull(kind, "kind");
        this.support = Objects.requireNonNull(support, "support");
        this.view = scope.signal(Optional.empty());
        this.rendered = new ItemStack[kind.size()];
    }

    @NotNull Signal<Optional<InventoryView>> view() {
        return view;
    }

    void useMerchant(@NotNull Merchant used) {
        merchant = Objects.requireNonNull(used, "used");
    }

    /// Builds the first window. It is opened separately, with [#current()].
    void create(@NotNull Component title) {
        view.set(Optional.of(build(title)));
    }

    /// The window, once [#create(Component)] ran.
    ///
    /// @throws IllegalStateException before that
    @NotNull InventoryView current() {
        return view.peek().orElseThrow(() -> new IllegalStateException("The window is not built yet"));
    }

    boolean isReopening() {
        return replacement != null;
    }

    /// Whether `other` is this screen's window, or the window replacing it right now.
    boolean owns(@NotNull InventoryView other) {
        Inventory top = other.getTopInventory();
        InventoryView next = replacement;
        if (next != null && next.getTopInventory().equals(top)) {
            return true;
        }
        return view.peek().map(own -> own.getTopInventory().equals(top)).orElse(false);
    }

    /// Whether the viewer is looking at this window.
    boolean isShowing() {
        return owns(viewer.getOpenInventory());
    }

    /// Stops writing into the window until [#reopen(Component)] shows a new one. **For a window that is closing**,
    /// whose items the game may still hand to the player.
    void detach() {
        detached = true;
    }

    /// Shows `item` in `slot`, then puts the rendered result back in case the window just computed its own.
    ///
    /// - While the window is being replaced, the new one gets it.
    /// - While detached, it is only remembered, for the next window.
    void write(int slot, @Nullable ItemStack item) {
        rendered[slot] = item;
        InventoryView next = replacement;
        if (next == null && detached) {
            return;
        }
        Inventory top = (next != null ? next : current()).getTopInventory();
        top.setItem(slot, item);
        int result = support.resultSlot();
        if (result != MenuSupport.NO_RESULT && slot != result) {
            top.setItem(result, rendered[result]);
        }
    }

    /// A copy of what the window holds in `slot` right now, or null if it is empty or not built yet.
    @Nullable ItemStack held(int slot) {
        InventoryView shown = view.peek().orElse(null);
        ItemStack item = shown == null ? null : shown.getTopInventory().getItem(slot);
        return item == null || item.isEmpty() ? null : item.clone();
    }

    /// Writes the rendered item into `slot` again and **resends the window**, undoing whatever the game or the
    /// client changed about it.
    void refresh(int slot) {
        InventoryView shown = view.peek().orElse(null);
        if (shown == null || detached) {
            return;
        }
        shown.getTopInventory().setItem(slot, rendered[slot]);
        if (isShowing()) {
            viewer.updateInventory();
        }
    }

    /// Puts the rendered result back if the window replaced it with its own, for windows that recompute it outside
    /// any event.
    void restoreResult() {
        int result = support.resultSlot();
        InventoryView shown = view.peek().orElse(null);
        if (result == MenuSupport.NO_RESULT || shown == null || detached) {
            return;
        }
        Inventory top = shown.getTopInventory();
        if (!Objects.equals(top.getItem(result), rendered[result])) {
            top.setItem(result, rendered[result]);
        }
    }

    /// What the screen renders in the window's result slot, or null if it has none or renders nothing there.
    @Nullable ItemStack renderedResult() {
        int result = support.resultSlot();
        return result == MenuSupport.NO_RESULT ? null : rendered[result];
    }

    /// Opens a new window titled `title` with the same items. **Opening it straight over the old one keeps the mouse
    /// where it is.**
    ///
    /// @return whether the viewer now looks at the new window
    boolean reopen(@NotNull Component title) {
        InventoryView next = build(title);
        Inventory top = next.getTopInventory();
        int result = support.resultSlot();
        for (int slot = 0; slot < rendered.length; slot++) {
            if (slot != result) {
                top.setItem(slot, rendered[slot]);
            }
        }
        // Filling the inputs makes windows like the crafting table compute a result, so the rendered one goes last.
        if (result != MenuSupport.NO_RESULT) {
            top.setItem(result, rendered[result]);
        }

        // Detached first: clearing a crafting grid lets other plugins react, and nothing may write it back.
        detached = true;
        replacement = next;
        clear();
        try {
            viewer.openInventory(next);
        } finally {
            replacement = null;
            view.set(Optional.of(next));
            detached = false;
        }
        return isShowing();
    }

    /// Whether a result computed for `other` may be replaced with the rendered one: only for the window being
    /// swapped in, or for the shown window while it isn't detached.
    boolean isWritable(@NotNull InventoryView other) {
        Inventory top = other.getTopInventory();
        InventoryView next = replacement;
        if (next != null) {
            return next.getTopInventory().equals(top);
        }
        return !detached && view.peek().map(own -> own.getTopInventory().equals(top)).orElse(false);
    }

    /// Empties the window, so closing it gives nothing back to the player.
    void clear() {
        view.peek().ifPresent(shown -> shown.getTopInventory().clear());
    }

    /// The window's slot for raw slot `rawSlot` of `shown`, or -1 if it is outside the window.
    int windowSlot(@NotNull InventoryView shown, int rawSlot) {
        if (rawSlot < 0 || rawSlot >= shown.countSlots()) {
            return -1;
        }
        Inventory clicked = shown.getInventory(rawSlot);
        return clicked != null && clicked.equals(shown.getTopInventory()) ? shown.convertSlot(rawSlot) : -1;
    }

    private @NotNull Location belowWorld() {
        World world = viewer.getWorld();
        Location at = viewer.getLocation();
        return new Location(world, at.getBlockX(), world.getMinHeight() - 1, at.getBlockZ());
    }

    private @NotNull InventoryView build(@NotNull Component title) {
        InventoryViewBuilder<?> builder = support.type().builder();
        if (builder instanceof LocationInventoryViewBuilder<?> located) {
            builder = located.checkReachable(false).location(belowWorld());
        }
        if (builder instanceof MerchantInventoryViewBuilder<?> trading) {
            builder = trading.checkReachable(false);
            Merchant shown = merchant;
            if (shown != null) {
                builder = trading.merchant(shown);
            }
        }

        InventoryView built = builder.title(title).build(viewer);
        int slots = built.getTopInventory().getSize();
        if (slots != kind.size()) {
            throw new IllegalStateException("Paper opened " + kind + " with " + slots + " slots instead of "
                    + kind.size());
        }
        return built;
    }
}
