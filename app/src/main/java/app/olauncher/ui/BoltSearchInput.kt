package app.olauncher.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.util.AttributeSet
import android.view.KeyEvent
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputConnectionWrapper
import androidx.appcompat.widget.AppCompatEditText
import androidx.core.graphics.ColorUtils

/**
 * Search input with a theme-aware, permanently visible caret rendered by Bolt.
 * The same static caret is used in regular search, Thunder mode and Search in Apps.
 */
class BoltSearchInput @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : AppCompatEditText(context, attrs) {

    private val cursorWidth = (2f * resources.displayMetrics.density).coerceAtLeast(1f)
    private val cursorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }
    private var appliedCursorColor: Int? = null

    init {
        // Hide the platform caret on every Android version. Bolt draws one
        // consistent static caret itself so it cannot blink or vary by API/theme.
        isCursorVisible = false
        applyCursorColor(resolveCursorColor(Color.BLACK))
    }

    var onEditingStateChanged: (() -> Unit)? = null
    var onImeCommit: (() -> Unit)? = null
    var onEmptyBackspace: (() -> Boolean)? = null

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (keyCode == KeyEvent.KEYCODE_DEL && consumeEmptyBackspace()) return true
        return super.onKeyDown(keyCode, event)
    }

    private fun consumeEmptyBackspace(): Boolean =
        text.isNullOrEmpty() && onEmptyBackspace?.invoke() == true

    override fun onCreateInputConnection(outAttrs: EditorInfo): InputConnection? {
        val connection = super.onCreateInputConnection(outAttrs) ?: return null
        return object : InputConnectionWrapper(connection, false) {
            override fun deleteSurroundingText(beforeLength: Int, afterLength: Int): Boolean =
                (beforeLength > 0 && afterLength == 0 && consumeEmptyBackspace()) ||
                    super.deleteSurroundingText(beforeLength, afterLength)

            override fun deleteSurroundingTextInCodePoints(beforeLength: Int, afterLength: Int): Boolean =
                (beforeLength > 0 && afterLength == 0 && consumeEmptyBackspace()) ||
                    super.deleteSurroundingTextInCodePoints(beforeLength, afterLength)

            override fun setComposingText(text: CharSequence?, newCursorPosition: Int): Boolean =
                super.setComposingText(text, newCursorPosition).also { onEditingStateChanged?.invoke() }

            override fun setComposingRegion(start: Int, end: Int): Boolean =
                super.setComposingRegion(start, end).also { onEditingStateChanged?.invoke() }

            override fun endBatchEdit(): Boolean =
                super.endBatchEdit().also { onEditingStateChanged?.invoke() }

            override fun finishComposingText(): Boolean =
                super.finishComposingText().also { if (it) onImeCommit?.invoke() }

            override fun commitText(text: CharSequence?, newCursorPosition: Int): Boolean =
                super.commitText(text, newCursorPosition).also { if (it) onImeCommit?.invoke() }
        }
    }

    fun updateDockCursor(thunder: Boolean, dockColor: Int) {
        applyCursorColor(resolveCursorColor(dockColor))
    }

    /** White on dark search bars; black on light search bars. */
    private fun resolveCursorColor(dockColor: Int): Int {
        val opaqueDock = ColorUtils.setAlphaComponent(dockColor, 255)
        return if (ColorUtils.calculateLuminance(opaqueDock) > 0.179) {
            Color.BLACK
        } else {
            Color.WHITE
        }
    }

    private fun applyCursorColor(color: Int) {
        if (appliedCursorColor == color) return
        appliedCursorColor = color
        cursorPaint.color = color
        isCursorVisible = false
        invalidate()
    }

    private fun refreshCaret() = invalidate()

    override fun onTextChanged(text: CharSequence?, start: Int, lengthBefore: Int, lengthAfter: Int) {
        super.onTextChanged(text, start, lengthBefore, lengthAfter)
        refreshCaret()
    }

    override fun onScrollChanged(left: Int, top: Int, oldLeft: Int, oldTop: Int) {
        super.onScrollChanged(left, top, oldLeft, oldTop)
        // TextView can scroll after the selection callback, especially during IME batches.
        // Redraw the entire caret layer using the new viewport.
        refreshCaret()
    }

    override fun onSizeChanged(width: Int, height: Int, oldWidth: Int, oldHeight: Int) {
        super.onSizeChanged(width, height, oldWidth, oldHeight)
        refreshCaret()
    }

    override fun onSelectionChanged(start: Int, end: Int) {
        super.onSelectionChanged(start, end)
        refreshCaret()
        onEditingStateChanged?.invoke()
    }

    override fun onFocusChanged(
        focused: Boolean,
        direction: Int,
        previouslyFocusedRect: Rect?
    ) {
        super.onFocusChanged(focused, direction, previouslyFocusedRect)
        refreshCaret()
        onEditingStateChanged?.invoke()
    }

    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)
        refreshCaret()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        refreshCaret()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        // No caret while the field is unfocused, selection is active, or window hidden.
        if (!isFocused || !hasWindowFocus() || selectionStart < 0 || selectionStart != selectionEnd
        ) return

        val textLayout = layout ?: return
        val offset = selectionStart.coerceIn(0, textLayout.text.length)
        val line = textLayout.getLineForOffset(offset)

        // View's drawing canvas already includes its scroll translation. Keep
        // the caret in text-layout coordinates, just as TextView draws its text.
        // Only the clipping bounds move with the scrolled viewport.
        val clipLeft = (scrollX + compoundPaddingLeft).toFloat()
        val clipRight = (scrollX + width - compoundPaddingRight).toFloat()
        if (clipRight - clipLeft < cursorWidth) return

        val horizontal = compoundPaddingLeft + textLayout.getPrimaryHorizontal(offset)
        if (horizontal < clipLeft - cursorWidth || horizontal > clipRight + cursorWidth) return
        // Keep the full caret visible when the insertion point reaches the edge.
        val x = horizontal.coerceIn(clipLeft, clipRight - cursorWidth)

        val originY = baseline - textLayout.getLineBaseline(0)
        val top = (originY + textLayout.getLineTop(line)).toFloat()
        val bottom = (originY + textLayout.getLineBottom(line)).toFloat()
        val save = canvas.save()
        canvas.clipRect(clipLeft, (scrollY + extendedPaddingTop).toFloat(), clipRight,
            (scrollY + height - extendedPaddingBottom).toFloat())
        canvas.drawRect(x, top, x + cursorWidth, bottom, cursorPaint)
        canvas.restoreToCount(save)

    }
}
