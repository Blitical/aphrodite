package dev.blitical.aphrodite.core.inventory.input;

import io.papermc.paper.math.BlockPosition;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import org.bukkit.block.sign.Side;
import org.jetbrains.annotations.NotNull;

/// A question waiting for the viewer's answer. **Any thread**: the answer callbacks hand over to the viewer's own.
sealed interface Waiting permits Waiting.Sign, Waiting.Chat {

    /// Waits for the front of the sign at `at` in world `world` to be edited. `spot` is which of the viewer's sign
    /// spots it took.
    record Sign(@NotNull UUID world, @NotNull BlockPosition at, int spot, @NotNull Consumer<List<Component>> answer)
            implements Waiting {

        public Sign {
            Objects.requireNonNull(world, "world");
            Objects.requireNonNull(at, "at");
            Objects.requireNonNull(answer, "answer");
        }

        boolean isAt(@NotNull UUID editedWorld, @NotNull BlockPosition edited, @NotNull Side side) {
            return side == Side.FRONT && world.equals(editedWorld) && at.blockX() == edited.blockX()
                    && at.blockY() == edited.blockY() && at.blockZ() == edited.blockZ();
        }
    }

    /// Waits for the next chat message.
    record Chat(@NotNull Consumer<Component> answer) implements Waiting {

        public Chat {
            Objects.requireNonNull(answer, "answer");
        }
    }
}
