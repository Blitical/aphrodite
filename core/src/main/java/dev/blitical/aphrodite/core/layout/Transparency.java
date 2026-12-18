package dev.blitical.aphrodite.core.layout;

import org.jetbrains.annotations.NotNull;

/// Tells the compositor which cell value **lets the layer below show through**.
public interface Transparency<C> {

    @NotNull C pass();

    boolean isPass(@NotNull C cell);
}
