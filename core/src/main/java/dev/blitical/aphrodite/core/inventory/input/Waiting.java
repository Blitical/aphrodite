package dev.blitical.aphrodite.core.inventory.input;

import io.papermc.paper.math.BlockPosition;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;

/// A question waiting for the viewer's answer. **Any thread**: the answer callbacks hand over to the viewer's own.
sealed interface Waiting permits Waiting.Sign, Waiting.Chat {

    /// Waits for the sign at `at` to be edited.
    record Sign(@NotNull BlockPosition at, @NotNull Consumer<List<Component>> answer) implements Waiting {

        public Sign {
            Objects.requireNonNull(at, "at");
            Objects.requireNonNull(answer, "answer");
        }

        boolean isAt(@NotNull BlockPosition edited) {
            return at.blockX() == edited.blockX() && at.blockY() == edited.blockY() && at.blockZ() == edited.blockZ();
        }
    }

    /// Waits for the next chat message.
    record Chat(@NotNull Consumer<Component> answer) implements Waiting {

        public Chat {
            Objects.requireNonNull(answer, "answer");
        }
    }
}
