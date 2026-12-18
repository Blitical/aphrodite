package dev.blitical.aphrodite.reactive.time;

/// A task waiting to run after a number of ticks.
///
/// - Create one with [dev.blitical.aphrodite.reactive.Scope#timeout(long, Runnable)] or
///   [dev.blitical.aphrodite.reactive.Scope#interval(long, Runnable)].
/// - **Timers from a scope stop by themselves** when that scope closes.
/// - Closing twice, or after the task already ran, is fine.
@FunctionalInterface
public interface Timer extends AutoCloseable {

    /// Cancels the task if it hasn't run yet. **Any thread.**
    @Override
    void close();
}
