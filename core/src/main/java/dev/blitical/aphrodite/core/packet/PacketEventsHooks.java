package dev.blitical.aphrodite.core.packet;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketListenerCommon;
import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.event.UserDisconnectEvent;
import com.github.retrooper.packetevents.protocol.item.type.ItemType;
import com.github.retrooper.packetevents.protocol.mapper.MappedEntitySet;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.player.User;
import com.github.retrooper.packetevents.protocol.recipe.RecipePropertySet;
import com.github.retrooper.packetevents.protocol.recipe.SingleInputOptionDisplay;
import com.github.retrooper.packetevents.protocol.recipe.display.ShapedCraftingRecipeDisplay;
import com.github.retrooper.packetevents.protocol.recipe.display.slot.EmptySlotDisplay;
import com.github.retrooper.packetevents.protocol.recipe.display.slot.ItemStackSlotDisplay;
import com.github.retrooper.packetevents.protocol.recipe.display.slot.SlotDisplay;
import com.github.retrooper.packetevents.resources.ResourceLocation;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientClickWindowButton;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerCraftRecipeResponse;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerDeclareRecipes;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerMapData;
import io.github.retrooper.packetevents.util.SpigotConversionUtil;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// [PacketHooks] on PacketEvents. **Only load it once PacketEvents is usable.**
///
/// - The recipes the server sends each player are **remembered**, so a replaced stonecutter list can be put back.
///   Players already online when this starts get their recipes resent once, so they are remembered too.
/// - Packets Aphrodite sends itself skip every listener, so they are never remembered as the real ones.
/// - Each player's **open window** is tracked by [WindowPackets], so a button clicked in a window that was already
///   replaced is left to the server, which ignores it.
final class PacketEventsHooks implements PacketHooks, AutoCloseable {

    private static final int MAP_SIZE = 128;

    private final @NotNull Plugin host;
    private final @NotNull Map<UUID, Recipes> recipes = new ConcurrentHashMap<>();
    private final @NotNull Map<UUID, IntConsumer> buttons = new ConcurrentHashMap<>();
    private final @NotNull WindowPackets windows;
    private final @NotNull PacketListenerCommon listener;

    PacketEventsHooks(@NotNull Plugin host) {
        this.host = Objects.requireNonNull(host, "host");
        this.windows = new WindowPackets(host);
        this.listener = PacketEvents.getAPI().getEventManager().registerListener(new Listener());
        if (!host.getServer().getOnlinePlayers().isEmpty()) {
            host.getServer().getGlobalRegionScheduler().execute(host, () -> host.getServer().updateRecipes());
        }
    }

    @Override
    public boolean showStonecutterOptions(@NotNull Player viewer, @NotNull Material input,
            @NotNull List<ItemStack> options) {
        User user = PacketEvents.getAPI().getPlayerManager().getUser(viewer);
        Recipes real = recipes.get(viewer.getUniqueId());
        if (user == null) {
            return false;
        }
        if (real == null) {
            host.getLogger().warning("Can't show stonecutter options to " + viewer.getName()
                    + ": their real recipes are unknown, so they couldn't be put back");
            return false;
        }

        MappedEntitySet<ItemType> ingredient = new MappedEntitySet<>(
                List.of(SpigotConversionUtil.fromBukkitItemMaterial(input)));
        List<SingleInputOptionDisplay> shown = new ArrayList<>(options.size());
        for (ItemStack option : options) {
            shown.add(new SingleInputOptionDisplay(ingredient,
                    new ItemStackSlotDisplay(SpigotConversionUtil.fromBukkitItemStack(option))));
        }
        user.sendPacketSilently(new WrapperPlayServerDeclareRecipes(real.itemSets(), shown));
        return true;
    }

    @Override
    public void restoreStonecutterRecipes(@NotNull Player viewer) {
        Recipes real = recipes.get(viewer.getUniqueId());
        User user = PacketEvents.getAPI().getPlayerManager().getUser(viewer);
        if (real != null && user != null) {
            user.sendPacketSilently(new WrapperPlayServerDeclareRecipes(real.itemSets(), real.stonecutter()));
        }
    }

    @Override
    public @NotNull Hook onMenuButton(@NotNull Player viewer, @NotNull IntConsumer action) {
        UUID id = viewer.getUniqueId();
        IntConsumer registered = action::accept;
        buttons.put(id, registered);
        return () -> buttons.remove(id, registered);
    }

    @Override
    public boolean retitle(@NotNull Player viewer, @NotNull Component title) {
        User user = PacketEvents.getAPI().getPlayerManager().getUser(viewer);
        return user != null && windows.retitle(user, viewer.getUniqueId(), title);
    }

    @Override
    public boolean clickedStale(@NotNull Player viewer, int rawSlot) {
        return windows.clickedStale(viewer.getUniqueId(), rawSlot);
    }

    @Override
    public @NotNull Hook holdClose(@NotNull Player viewer, @NotNull BooleanSupplier holding, @NotNull Runnable held) {
        return windows.holdClose(viewer.getUniqueId(), holding, held);
    }

    @Override
    public @NotNull Overlay overlay(@NotNull Player viewer, int firstRawSlot) {
        User user = PacketEvents.getAPI().getPlayerManager().getUser(viewer);
        if (user == null) {
            throw new IllegalStateException(viewer.getName() + " has no PacketEvents connection");
        }
        return windows.overlay(user, viewer, firstRawSlot);
    }

    @Override
    public void showMap(@NotNull Player viewer, int mapId, byte @NotNull [] colors) {
        if (colors.length != MAP_SIZE * MAP_SIZE) {
            throw new IllegalArgumentException("A map picture has " + MAP_SIZE * MAP_SIZE + " pixels, got "
                    + colors.length);
        }
        User user = PacketEvents.getAPI().getPlayerManager().getUser(viewer);
        if (user != null) {
            user.sendPacketSilently(new WrapperPlayServerMapData(mapId, (byte) 0, false, true, List.of(), MAP_SIZE,
                    MAP_SIZE, 0, 0, colors));
        }
    }

    @Override
    public void showGhostRecipe(@NotNull Player viewer, int width, int height,
            @NotNull List<@Nullable ItemStack> ingredients, @NotNull ItemStack result) {
        if (ingredients.size() != width * height) {
            throw new IllegalArgumentException("A " + width + " × " + height + " recipe has " + width * height
                    + " ingredients, got " + ingredients.size());
        }
        User user = PacketEvents.getAPI().getPlayerManager().getUser(viewer);
        if (user == null) {
            return;
        }
        List<SlotDisplay<?>> grid = new ArrayList<>(ingredients.size());
        for (ItemStack ingredient : ingredients) {
            grid.add(display(ingredient));
        }
        ShapedCraftingRecipeDisplay recipe = new ShapedCraftingRecipeDisplay(width, height, grid, display(result),
                EmptySlotDisplay.INSTANCE);
        windows.withWindow(user, viewer.getUniqueId(),
                window -> user.sendPacketSilently(new WrapperPlayServerCraftRecipeResponse(window.containerId(),
                        recipe)));
    }

    @Override
    public void close() {
        PacketEvents.getAPI().getEventManager().unregisterListener(listener);
    }

    private static @NotNull SlotDisplay<?> display(@Nullable ItemStack item) {
        return item == null || item.isEmpty() ? EmptySlotDisplay.INSTANCE
                : new ItemStackSlotDisplay(SpigotConversionUtil.fromBukkitItemStack(item));
    }

    private record Recipes(@NotNull Map<ResourceLocation, RecipePropertySet> itemSets,
            @NotNull List<SingleInputOptionDisplay> stonecutter) {
    }

    private final class Listener extends PacketListenerAbstract {

        @Override
        public void onPacketSend(@NotNull PacketSendEvent event) {
            UUID id = event.getUser().getUUID();
            if (id == null) {
                return;
            }
            windows.onSend(event, id);
            if (event.getPacketType() == PacketType.Play.Server.DECLARE_RECIPES) {
                WrapperPlayServerDeclareRecipes packet = new WrapperPlayServerDeclareRecipes(event);
                recipes.put(id, new Recipes(copy(packet.getItemSets()), copy(packet.getStonecutterRecipes())));
            }
        }

        @Override
        public void onPacketReceive(@NotNull PacketReceiveEvent event) {
            UUID id = event.getUser().getUUID();
            if (id == null) {
                return;
            }
            windows.onReceive(event, id);
            if (event.getPacketType() != PacketType.Play.Client.CLICK_WINDOW_BUTTON) {
                return;
            }
            IntConsumer action = buttons.get(id);
            if (action == null) {
                return;
            }
            WrapperPlayClientClickWindowButton packet = new WrapperPlayClientClickWindowButton(event);
            TrackedWindow open = windows.window(id);
            if (open == null || open.containerId() == packet.getWindowId()) {
                event.setCancelled(true);
                action.accept(packet.getButtonId());
            }
        }

        @Override
        public void onUserDisconnect(@NotNull UserDisconnectEvent event) {
            UUID id = event.getUser().getUUID();
            if (id != null) {
                recipes.remove(id);
                buttons.remove(id);
                windows.forget(id);
            }
        }

        private static <K, V> @NotNull Map<K, V> copy(@Nullable Map<K, V> map) {
            return map == null ? Map.of() : new LinkedHashMap<>(map);
        }

        private static <T> @NotNull List<T> copy(@Nullable List<T> list) {
            return list == null ? List.of() : new ArrayList<>(list);
        }
    }
}
