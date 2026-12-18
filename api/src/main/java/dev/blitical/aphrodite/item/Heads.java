package dev.blitical.aphrodite.item;

import com.destroystokyo.paper.profile.ProfileProperty;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.ResolvableProfile;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

/// **Player heads** with a skin, ready to keep building.
///
/// - Skins given as texture data are applied right away, with **no lookup**, so they are safe anywhere.
/// - Heads of a player by id are looked up **by the client**, so the server never waits for Mojang.
/// - **Any thread.** The last few hundred texture profiles are cached, so building the same head again is cheap.
///
/// ```java
/// ItemStack globe = Heads.texture(GLOBE_TEXTURE).name(Component.text("Servers")).build();
/// ItemStack face = Heads.of(player).build();
/// ```
public final class Heads {

    private static final @NotNull String TEXTURE_HOST = "http://textures.minecraft.net/texture/";
    private static final int CACHED_TEXTURES = 256;
    private static final @NotNull Map<String, ResolvableProfile> TEXTURES = new LinkedHashMap<>(64, 0.75F, true) {

        @Override
        protected boolean removeEldestEntry(Map.Entry<String, ResolvableProfile> eldest) {
            return size() > CACHED_TEXTURES;
        }
    };

    private Heads() {
    }

    /// A head with the skin in `texture`: the Base64 value of a `textures` property, as head databases give it.
    public static @NotNull ItemBuilder texture(@NotNull String texture) {
        Objects.requireNonNull(texture, "texture");
        ResolvableProfile profile;
        synchronized (TEXTURES) {
            profile = TEXTURES.computeIfAbsent(texture, data -> ResolvableProfile.resolvableProfile()
                    .addProperty(new ProfileProperty("textures", data))
                    .build());
        }
        return ItemBuilder.adopt(withProfile(profile));
    }

    /// A head with the skin at `textureId`, the part after `textures.minecraft.net/texture/`, or that whole URL.
    public static @NotNull ItemBuilder textureUrl(@NotNull String textureId) {
        Objects.requireNonNull(textureId, "textureId");
        String url = textureId.startsWith("http") ? textureId : TEXTURE_HOST + textureId;
        String json = "{\"textures\":{\"SKIN\":{\"url\":\"" + url + "\"}}}";
        return texture(Base64.getEncoder().encodeToString(json.getBytes(StandardCharsets.UTF_8)));
    }

    /// The head of `player`, with the skin they have right now.
    public static @NotNull ItemBuilder of(@NotNull Player player) {
        return ItemBuilder.adopt(withProfile(ResolvableProfile.resolvableProfile(
                Objects.requireNonNull(player, "player").getPlayerProfile())));
    }

    /// The head of the player with id `id`. **The client looks the skin up**, so it may show a default skin first.
    public static @NotNull ItemBuilder of(@NotNull UUID id) {
        return ItemBuilder.adopt(withProfile(ResolvableProfile.resolvableProfile()
                .uuid(Objects.requireNonNull(id, "id"))
                .build()));
    }

    private static @NotNull ItemStack withProfile(@NotNull ResolvableProfile profile) {
        ItemStack head = ItemStack.of(Material.PLAYER_HEAD);
        head.setData(DataComponentTypes.PROFILE, profile);
        return head;
    }
}
