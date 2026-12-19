package dev.blitical.aphrodite.core.dialog;

import dev.blitical.aphrodite.core.layout.Transparency;
import java.util.Objects;
import org.jetbrains.annotations.NotNull;

/// Tells a cell that **leaves a dialog part out**, for cell types with one shared pass value.
///
/// @param pass the shared pass value
record PassTransparency<C>(@NotNull C pass) implements Transparency<C> {

    PassTransparency {
        Objects.requireNonNull(pass, "pass");
    }

    @Override
    public boolean isPass(@NotNull C cell) {
        return cell == pass;
    }
}
