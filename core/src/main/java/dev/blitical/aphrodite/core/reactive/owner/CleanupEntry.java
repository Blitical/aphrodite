package dev.blitical.aphrodite.core.reactive.owner;

import java.util.Objects;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class CleanupEntry extends Owned {

    private @Nullable Runnable cleanup;

    public CleanupEntry(@NotNull Runnable cleanup) {
        this.cleanup = Objects.requireNonNull(cleanup, "cleanup");
    }

    @Override
    protected void release() {
        Runnable pending = cleanup;
        if (pending != null) {
            cleanup = null;
            pending.run();
        }
    }
}
