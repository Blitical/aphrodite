package dev.blitical.aphrodite.kotlin

import dev.blitical.aphrodite.dialog.Button
import dev.blitical.aphrodite.dialog.ButtonCell
import dev.blitical.aphrodite.dialog.DialogCanvas
import dev.blitical.aphrodite.dialog.DialogClick
import dev.blitical.aphrodite.dialog.DialogScreen
import dev.blitical.aphrodite.element.Element
import dev.blitical.aphrodite.reactive.Signal
import net.kyori.adventure.text.Component

/**
 * How a dialog behaves, set inside [dialog].
 *
 * - **closable**: whether the player can close it with Escape or its exit button. `true` unless set.
 * - **freezeWhilePaused**: whether its effects stop while a pushed screen covers it. `false` unless set.
 * - **refreshOnChange**: whether it shows again as soon as what it shows changes, which wipes what the player typed
 *   since their last click. `true` unless set; `false` shows it again only after clicks.
 */
@AphroditeDsl
public class DialogOptionsScope @PublishedApi internal constructor() {

    public var closable: Boolean = true
    public var freezeWhilePaused: Boolean = false
    public var refreshOnChange: Boolean = true

    @PublishedApi
    internal fun applyTo(builder: DialogScreen.Builder): DialogScreen.Builder {
        builder.closable(closable)
        if (freezeWhilePaused) {
            builder.freezeWhilePaused()
        }
        if (!refreshOnChange) {
            builder.refreshOnlyAfterClicks()
        }
        return builder
    }
}

/**
 * A dialog titled `title`. `setup` runs **once per viewer**, with the dialog's canvas as `this`.
 *
 * ```kotlin
 * val rename = dialog(text("Rename")) {
 *     val name = signal("Steve")
 *     input(DialogInput.text(name, text("Name")))
 *     action(button(text("Save")).onClick { save(name.peek()); close() })
 *     exit(button(text("Cancel")))
 * }
 * ```
 */
public inline fun dialog(
    title: Component,
    options: DialogOptionsScope.() -> Unit = {},
    noinline setup: @AphroditeDsl DialogCanvas.() -> Unit,
): DialogScreen {
    val builder = DialogScreen.builder(title).setup(setup)
    return DialogOptionsScope().apply(options).applyTo(builder).build()
}

/** A dialog button that always shows `label`. */
public fun button(label: Component): Element<ButtonCell> = Button.of(label)

/** A dialog button that shows whatever `label` holds. */
public fun button(label: Signal<Component>): Element<ButtonCell> = Button.of(label)

/** This button, running `action` when clicked and consuming the click. */
@JvmName("onDialogClick")
public fun Element<ButtonCell>.onClick(action: (DialogClick) -> Unit): Element<ButtonCell> =
    with(Button.onClick(action))

/** Runs `fallback` for events of type `E` nobody in the dialog consumed. */
public inline fun <reified E : Any> DialogCanvas.onUnhandled(noinline fallback: (E) -> Unit) {
    onUnhandled(E::class.java, fallback)
}
