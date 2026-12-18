package dev.blitical.aphrodite.inventory.display;

import dev.blitical.aphrodite.element.Element;
import dev.blitical.aphrodite.element.RenderContext;
import dev.blitical.aphrodite.inventory.ItemCell;
import dev.blitical.aphrodite.reactive.Signal;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.MapId;
import java.util.Objects;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

/// A filled map **showing a picture**, which follows its signal. **Needs PacketEvents.**
///
/// - **Inventory slots show the plain filled map icon.** The picture shows where the game draws maps, like in the
///   viewer's hand, for example on a hotbar.
/// - Each viewer gets their own map id, so pictures never mix between screens or players. The id is given back once
///   the element is gone.
/// - The picture only exists on the viewer's client. No real map is made or changed.
///
/// ```java
/// ui.slot(13, MapPictureItem.of(picture).look(ItemBuilder.of(Material.FILLED_MAP).name(title).build()));
/// ```
///
/// @param picture what the map shows
/// @param look    the item that shows it, which becomes a filled map
public record MapPictureItem(@NotNull Signal<MapPicture> picture, @NotNull ItemStack look)
        implements Element<ItemCell> {

    public MapPictureItem {
        Objects.requireNonNull(picture, "picture");
        look = Objects.requireNonNull(look, "look").withType(Material.FILLED_MAP);
    }

    /// A plain filled map showing `picture`.
    public static @NotNull MapPictureItem of(@NotNull Signal<MapPicture> picture) {
        return new MapPictureItem(picture, ItemStack.of(Material.FILLED_MAP));
    }

    /// A plain filled map showing `picture`.
    public static @NotNull MapPictureItem of(@NotNull MapPicture picture) {
        return of(Signal.constant(Objects.requireNonNull(picture, "picture")));
    }

    /// This map, looking like `item`, like with a name and lore. Its type becomes a filled map.
    public @NotNull MapPictureItem look(@NotNull ItemStack item) {
        return new MapPictureItem(picture, item);
    }

    @Override
    public @NotNull Signal<ItemCell> render(@NotNull RenderContext context) {
        ClientDisplay display = ClientDisplay.of(context);
        int mapId = display.reserveMapId();
        context.onCleanup(() -> display.releaseMapId(mapId));
        context.effect(() -> display.showMap(mapId, picture.get()));
        ItemStack shown = look.clone();
        shown.setData(DataComponentTypes.MAP_ID, MapId.mapId(mapId));
        return Signal.constant(ItemCell.item(shown));
    }
}
