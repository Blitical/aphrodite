package dev.blitical.aphrodite.core.reactive.graph;

import org.jetbrains.annotations.NotNull;

/// Thrown when a cross-domain read is **still waiting for its first value**.
///
/// - **Free to throw:** it is one preallocated singleton with no stack trace.
/// - Computeds cache it like any failure, which passes it on to their readers.
/// - Effects swallow it, keep the dependency they tracked before it was thrown, and re-run once the value arrives.
/// - It never reaches error reporting.
/// - **User code catching `Throwable` inside a computed or effect can intercept it and must rethrow it**, as documented
///   on `Scope`.
public final class PendingValue extends RuntimeException {

    static final @NotNull PendingValue INSTANCE = new PendingValue();

    private PendingValue() {
        super("Waiting for a value from another domain", null, false, false);
    }
}
