package dev.blitical.aphrodite.event.bridge;

/// Undoes a registration, like a bridge or a resolver. **Close it when your plugin disables.**
///
/// Closing twice does nothing.
@FunctionalInterface
public interface Registration extends AutoCloseable {

    @Override
    void close();
}
