package dev.blitical.aphrodite.core.render;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayDeque;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.LongSupplier;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// One session's item ids: the id shown in each slot, and **recently replaced ids** kept as retired.
///
/// - Ids come from one global counter, so they are unique across every session and never 0.
/// - [#commit(int, Object, boolean, Object)] only issues an id when **the unstamped content changed**. An equal
///   re-render costs no id and sends nothing.
/// - A replaced id stays findable as retired for `retireWindow` ticks, so an outdated copy of an item (on the cursor,
///   or in a custom event) can be detected as stale. After that it is forgotten.
/// - Ticks come from the clock given to the constructor, so their unit is whatever that clock counts.
/// - Owning thread only.
public final class RenderRegistry {

    /// Returned by `commit` when the slot already shows that content.
    public static final long UNCHANGED = -1;
    public static final long NO_ID = 0;

    private static final @NotNull AtomicLong IDS = new AtomicLong();

    private final @NotNull Long2ObjectOpenHashMap<RenderRecord> records = new Long2ObjectOpenHashMap<>();
    private final @NotNull ArrayDeque<RenderRecord> retired = new ArrayDeque<>();
    private final long @NotNull [] currentIds;
    private final @Nullable Object @NotNull [] committed;
    private final @NotNull LongSupplier clock;
    private final long retireWindow;

    public RenderRegistry(int slots, @NotNull LongSupplier clock, long retireWindow) {
        this.currentIds = new long[slots];
        this.committed = new Object[slots];
        this.clock = Objects.requireNonNull(clock, "clock");
        this.retireWindow = retireWindow;
    }

    /// Whether `slot` already shows `content`, so committing it would change nothing.
    public boolean isCurrent(int slot, @NotNull Object content) {
        return content.equals(committed[slot]);
    }

    /// Records `content` as what `slot` shows now.
    ///
    /// @param stamped whether the content needs an id (items do, air doesn't)
    /// @param owner the element layer that drew it, kept in the record
    /// @return [#UNCHANGED] if the slot already showed `content`, otherwise the new id, or [#NO_ID] when not stamped
    public long commit(int slot, @NotNull Object content, boolean stamped, @Nullable Object owner) {
        Objects.requireNonNull(content, "content");
        if (isCurrent(slot, content)) {
            return UNCHANGED;
        }

        long now = clock.getAsLong();
        forgetExpired(now);
        RenderRecord previous = records.get(currentIds[slot]);
        if (previous != null) {
            previous.retire(now);
            retired.addLast(previous);
        }

        committed[slot] = content;
        long id = stamped ? IDS.incrementAndGet() : NO_ID;
        currentIds[slot] = id;
        if (stamped) {
            records.put(id, new RenderRecord(id, slot, owner, now));
        }
        return id;
    }

    /// The record of `id`, live or retired, or `null` if this session never issued it or forgot it.
    public @Nullable RenderRecord find(long id) {
        forgetExpired(clock.getAsLong());
        return records.get(id);
    }

    private void forgetExpired(long now) {
        RenderRecord oldest = retired.peekFirst();
        while (oldest != null && now - oldest.retiredAt() > retireWindow) {
            retired.pollFirst();
            records.remove(oldest.id());
            oldest = retired.peekFirst();
        }
    }
}
