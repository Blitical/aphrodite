package dev.blitical.aphrodite.event;

import org.jetbrains.annotations.NotNull;

/// A [ViewerEvent] aimed at **one cell** of the viewer's screen, like a click.
///
/// It travels exactly like a click:
///
/// - First through the element shown at the target, outermost modifier first.
/// - Then down through the layers below it, highest `z` first.
/// - It stops at the first handler that returns [Propagation#CONSUME].
/// - If nobody consumes it, the screen's fallback for its type runs.
///
/// **Elements never need to check whether an event is "for them":** they only ever see events for their own cell.
///
/// An [Target.ItemId] whose item was replaced a moment ago (a retired id) still reaches the slot it was last shown in.
/// An id the screen never issued, or forgot, reaches no element and goes straight to the fallback.
public interface TargetedEvent extends ViewerEvent {

    @NotNull Target target();
}
