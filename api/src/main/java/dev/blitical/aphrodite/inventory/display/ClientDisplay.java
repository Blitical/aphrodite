package dev.blitical.aphrodite.inventory.display;

import dev.blitical.aphrodite.reactive.ContextKey;
import dev.blitical.aphrodite.reactive.Scope;
import org.jetbrains.annotations.NotNull;

/// Things **only the viewer's client sees**, sent straight to it. **Needs PacketEvents.**
///
/// - Get it inside an inventory screen with [#of(Scope)].
/// - Nothing here changes the server: the viewer's items, recipes and maps stay as they are.
/// - Viewer's thread only.
public interface ClientDisplay {

    @NotNull ContextKey<ClientDisplay> KEY = ContextKey.of("aphrodite:client-display", ClientDisplay.class);

    /// The display of the screen `scope` belongs to.
    ///
    /// @throws IllegalStateException if `scope` isn't inside an inventory screen
    static @NotNull ClientDisplay of(@NotNull Scope scope) {
        return scope.use(KEY);
    }

    /// A map id **no real map uses**, for showing a [MapPicture] on a filled map item. [MapPictureItem] takes care of
    /// this for you.
    ///
    /// - Aphrodite counts these ids down from the largest int. Other plugins faking maps should stay clear of them.
    /// - Release the id once nothing shows it any more, so the viewer's client gets it back for the next picture.
    int reserveMapId();

    /// Gives back an id from [#reserveMapId()] that nothing shows any more.
    void releaseMapId(int mapId);

    /// Shows `picture` on every map item with id `mapId` the viewer sees.
    ///
    /// **Inventory slots always show the plain filled map icon.** The picture shows where the game draws maps: held in
    /// a hand, or in an item frame.
    ///
    /// @throws IllegalStateException if PacketEvents is missing
    void showMap(int mapId, @NotNull MapPicture picture);

    /// Shows the ghost of `recipe` in the crafting grid of the screen, **like the recipe book does**. It only shows
    /// in windows with a crafting grid, like a crafting table. Shown during setup, it appears once the window opens,
    /// and again whenever the screen shows again.
    ///
    /// @throws IllegalStateException if PacketEvents is missing
    void showGhostRecipe(@NotNull GhostRecipe recipe);
}
