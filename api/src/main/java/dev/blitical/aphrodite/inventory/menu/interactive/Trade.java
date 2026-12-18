package dev.blitical.aphrodite.inventory.menu.interactive;

import java.util.Objects;
import java.util.Optional;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

/// One row in a [MerchantMenu]'s trade list: **what it costs and what it gives**.
///
/// ```java
/// Trade.of(diamondSword, emeralds).and(stick).soldOut();
/// ```
///
/// @param result what the trade gives
/// @param cost the first cost
/// @param secondCost the second cost, if any
/// @param outOfStock whether it shows as sold out, with a red cross
public record Trade(@NotNull ItemStack result, @NotNull ItemStack cost, @NotNull Optional<ItemStack> secondCost,
        boolean outOfStock) {

    public Trade {
        result = Objects.requireNonNull(result, "result").clone();
        cost = Objects.requireNonNull(cost, "cost").clone();
        secondCost = Objects.requireNonNull(secondCost, "secondCost").map(ItemStack::clone);
    }

    /// A trade giving `result` for `cost`.
    public static @NotNull Trade of(@NotNull ItemStack result, @NotNull ItemStack cost) {
        return new Trade(result, cost, Optional.empty(), false);
    }

    /// This trade, also costing `second`.
    public @NotNull Trade and(@NotNull ItemStack second) {
        return new Trade(result, cost, Optional.of(Objects.requireNonNull(second, "second")), outOfStock);
    }

    /// This trade, shown as sold out.
    public @NotNull Trade soldOut() {
        return new Trade(result, cost, secondCost, true);
    }

    @Override
    public @NotNull ItemStack result() {
        return result.clone();
    }

    @Override
    public @NotNull ItemStack cost() {
        return cost.clone();
    }

    @Override
    public @NotNull Optional<ItemStack> secondCost() {
        return secondCost.map(ItemStack::clone);
    }
}
