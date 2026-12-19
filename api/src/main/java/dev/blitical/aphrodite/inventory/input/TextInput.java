package dev.blitical.aphrodite.inventory.input;

import dev.blitical.aphrodite.reactive.ContextKey;
import dev.blitical.aphrodite.reactive.Scope;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import org.jetbrains.annotations.NotNull;

/// Asks the viewer to **type some text**, on a sign or in chat, then brings the screen back.
///
/// - While they type, the screen **pauses**, just like when another screen is pushed over it. Its state stays.
/// - The future completes **on the viewer's own thread**, so its callbacks can change the screen's signals.
/// - It is **cancelled** when the input times out, is cancelled, or the screen ends meanwhile. It also ends when the
///   viewer dies, changes world, or another window or a dialog opens.
/// - **Cancelling it yourself**, or letting a timeout you added to it fire, takes the question back and shows the
///   screen again.
/// - Only the screen on top can ask, one question at a time. Asking from a paused screen cancels right away.
/// - Inside an event handler of the screen, like a click handler, the prompt opens on the next tick.
/// - Owning thread only.
///
/// ```java
/// TextInput input = TextInput.of(ui);
/// ui.slot(13, Item.of(renameIcon).with(Item.onClick(click -> input.chat(ChatPrompt.of(Component.text("New name?")))
///         .thenAccept(name::set))), 1);
/// ```
public interface TextInput {

    /// Where elements find the text input of the screen they are in, with [#of(Scope)].
    @NotNull ContextKey<TextInput> KEY = ContextKey.of("aphrodite:text-input", TextInput.class);

    /// The text input of the screen `scope` belongs to, like an element's render context.
    ///
    /// @throws java.util.NoSuchElementException if `scope` isn't part of an inventory screen
    static @NotNull TextInput of(@NotNull Scope scope) {
        return scope.use(KEY);
    }

    /// Opens a sign editor showing `prompt`, and completes with **all four lines** once the player clicks done.
    ///
    /// - **Escape, or walking too far away, submits too**, with whatever was typed. The game sends the same answer.
    /// - The sign is only shown to the viewer, close to them, and the real block comes back right after.
    /// - Formatting is stripped, so the lines are plain text.
    /// - It is cancelled after the prompt's timeout.
    @NotNull CompletableFuture<List<String>> sign(@NotNull SignPrompt prompt);

    /// Sends `prompt` in chat, and completes with **the next message the viewer sends**.
    ///
    /// - That message is hidden from everyone else. Plugins still listening to the deprecated `AsyncPlayerChatEvent`
    ///   may see it first, because Paper fires that event earlier.
    /// - It is cancelled if the viewer sends the prompt's cancel word, or after its timeout.
    @NotNull CompletableFuture<String> chat(@NotNull ChatPrompt prompt);
}
