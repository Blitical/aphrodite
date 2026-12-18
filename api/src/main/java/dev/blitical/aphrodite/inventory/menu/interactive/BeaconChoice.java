package dev.blitical.aphrodite.inventory.menu.interactive;

import java.util.Optional;
import org.bukkit.potion.PotionEffectType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// The effects picked in a beacon window. Either can be missing.
///
/// - **Primary:** speed, haste, resistance, jump boost or strength.
/// - **Secondary:** regeneration, or the primary effect again, which the game shows as "level II".
public record BeaconChoice(@Nullable PotionEffectType primaryEffect, @Nullable PotionEffectType secondaryEffect) {

    public static final @NotNull BeaconChoice NONE = new BeaconChoice(null, null);

    public @NotNull Optional<PotionEffectType> primary() {
        return Optional.ofNullable(primaryEffect);
    }

    public @NotNull Optional<PotionEffectType> secondary() {
        return Optional.ofNullable(secondaryEffect);
    }
}
