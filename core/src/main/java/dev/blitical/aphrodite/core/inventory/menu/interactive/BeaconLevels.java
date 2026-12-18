package dev.blitical.aphrodite.core.inventory.menu.interactive;

import dev.blitical.aphrodite.inventory.menu.interactive.BeaconChoice;
import org.bukkit.potion.PotionEffectType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// Which beacon effects each pyramid level allows, **matching the server's own check**.
///
/// - **Primary:** speed and haste need 1 level, resistance and jump boost 2, strength 3.
/// - **Secondary:** needs 4 levels, and is regeneration or the primary effect again.
final class BeaconLevels {

    static final int MAX = 4;

    private static final int UNKNOWN = Integer.MAX_VALUE;

    private BeaconLevels() {
    }

    static boolean allows(int levels, @NotNull BeaconChoice choice) {
        PotionEffectType secondaryEffect = choice.secondaryEffect();
        if (secondaryEffect == null) {
            int primary = required(choice.primaryEffect());
            return primary <= levels && primary < MAX;
        }

        int primary = required(choice.primaryEffect());
        int secondary = required(secondaryEffect);
        if (levels < MAX || primary >= MAX || secondary > levels) {
            return false;
        }
        return secondary == MAX || secondaryEffect.equals(choice.primaryEffect());
    }

    /// The biggest part of `choice` that `levels` allows: all of it, only the primary effect, or nothing.
    static @NotNull BeaconChoice allowedPart(int levels, @NotNull BeaconChoice choice) {
        if (allows(levels, choice)) {
            return choice;
        }
        BeaconChoice primaryOnly = new BeaconChoice(choice.primaryEffect(), null);
        return allows(levels, primaryOnly) ? primaryOnly : BeaconChoice.NONE;
    }

    private static int required(@Nullable PotionEffectType effect) {
        if (effect == null) {
            return 0;
        }
        if (effect.equals(PotionEffectType.SPEED) || effect.equals(PotionEffectType.HASTE)) {
            return 1;
        }
        if (effect.equals(PotionEffectType.RESISTANCE) || effect.equals(PotionEffectType.JUMP_BOOST)) {
            return 2;
        }
        if (effect.equals(PotionEffectType.STRENGTH)) {
            return 3;
        }
        return effect.equals(PotionEffectType.REGENERATION) ? MAX : UNKNOWN;
    }
}
