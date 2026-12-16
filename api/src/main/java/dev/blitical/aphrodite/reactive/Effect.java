package dev.blitical.aphrodite.reactive;

/// Code that **re-runs whenever a signal it read changes**.
///
/// - Create one with [Scope#effect(Runnable)].
/// - It stops when you close it, or when its [Scope] closes.
/// - Closing it twice is fine.
public interface Effect extends AutoCloseable {

    @Override
    void close();
}
