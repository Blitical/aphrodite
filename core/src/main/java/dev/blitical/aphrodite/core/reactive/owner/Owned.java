package dev.blitical.aphrodite.core.reactive.owner;

import org.jetbrains.annotations.Nullable;

/// Something an [OwnedList] disposes.
///
/// - The links are **intrusive**: each item stores its own list pointers.
/// - So an item disposed before its owner unlinks itself in constant time, without allocating list entries.
public abstract class Owned {

    @Nullable Owned previous;
    @Nullable Owned next;
    @Nullable OwnedList owner;

    public final void dispose() {
        OwnedList currentOwner = owner;
        if (currentOwner != null) {
            currentOwner.unlink(this);
        }
        release();
    }

    /// Frees this item's resources. **Must be safe to call twice.**
    protected abstract void release();
}
