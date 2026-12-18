package dev.blitical.aphrodite.core.canvas;

import dev.blitical.aphrodite.core.layout.Placement;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// Whether a mounted layer **and every layer around it** are visible, so a hidden layer's whole-screen handlers stay
/// quiet, like its cells already are. Owning thread only.
public final class LayerActivity {

    /// The screen root, which is always active.
    public static final @NotNull LayerActivity ROOT = new LayerActivity(null);

    private final @Nullable LayerActivity parent;
    private @Nullable Placement<?> placement;

    private LayerActivity(@Nullable LayerActivity parent) {
        this.parent = parent;
    }

    /// The activity of a layer about to be placed inside this one. It counts as visible until [#placed(Placement)].
    @NotNull LayerActivity child() {
        return new LayerActivity(this);
    }

    void placed(@NotNull Placement<?> placed) {
        placement = placed;
    }

    public boolean isActive() {
        for (LayerActivity layer = this; layer != null; layer = layer.parent) {
            Placement<?> placed = layer.placement;
            if (placed != null && !placed.isVisible()) {
                return false;
            }
        }
        return true;
    }
}
