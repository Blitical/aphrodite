package dev.blitical.aphrodite.core.render;

import org.jetbrains.annotations.Nullable;

/// What is known about one issued item id: **where and when it was shown**, and whether it was replaced since.
public final class RenderRecord {

    private static final long LIVE = Long.MIN_VALUE;

    private final long id;
    private final int slot;
    private final @Nullable Object owner;
    private final long renderTick;
    private long retiredAt = LIVE;

    RenderRecord(long id, int slot, @Nullable Object owner, long renderTick) {
        this.id = id;
        this.slot = slot;
        this.owner = owner;
        this.renderTick = renderTick;
    }

    public long id() {
        return id;
    }

    public int slot() {
        return slot;
    }

    /// The element layer that drew the item when it was committed, or `null` if unknown.
    public @Nullable Object owner() {
        return owner;
    }

    public long renderTick() {
        return renderTick;
    }

    public boolean isRetired() {
        return retiredAt != LIVE;
    }

    long retiredAt() {
        return retiredAt;
    }

    void retire(long tick) {
        retiredAt = tick;
    }
}
