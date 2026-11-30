package com.thordeck

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View

class GameButton(
    ctx: Context, private val label: String, private val key: Int, private val round: Boolean = true
) : View(ctx) {
    private val bg = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tx = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textAlign = Paint.Align.CENTER }
    private var down = false

    override fun onDraw(c: Canvas) {
        bg.color = if (down) 0xFF5C7CFA.toInt() else 0xFF2B2B33.toInt()
        val w = width.toFloat(); val h = height.toFloat()
        if (round) c.drawCircle(w / 2, h / 2, minOf(w, h) / 2 - 2, bg)
        else c.drawRoundRect(RectF(2f, 2f, w - 2, h - 2), h / 3, h / 3, bg)
        tx.textSize = h * 0.40f
        c.drawText(label, w / 2, h / 2 - (tx.descent() + tx.ascent()) / 2, tx)
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                down = true; InputInjector.key(key, true)
                performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> if (down) {
                down = false; InputInjector.key(key, false)
            }
        }
        invalidate()
        return true
    }
}

class StickView(ctx: Context, private val right: Boolean) : View(ctx) {
    private val base = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF1E1E26.toInt() }
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF3A3A45.toInt(); style = Paint.Style.STROKE; strokeWidth = 4f
    }
    private val knob = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF5C7CFA.toInt() }
    private var nx = 0f
    private var ny = 0f

    override fun onDraw(c: Canvas) {
        val cx = width / 2f; val cy = height / 2f; val r = minOf(cx, cy) - 4
        c.drawCircle(cx, cy, r, base); c.drawCircle(cx, cy, r, ring)
        c.drawCircle(cx + nx * r * 0.6f, cy + ny * r * 0.6f, r * 0.4f, knob)
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        val cx = width / 2f; val cy = height / 2f; val r = minOf(cx, cy) * 0.6f
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                var dx = (e.x - cx) / r; var dy = (e.y - cy) / r
                val len = Math.hypot(dx.toDouble(), dy.toDouble()).toFloat()
                if (len > 1f) { dx /= len; dy /= len }
                nx = dx; ny = dy
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { nx = 0f; ny = 0f }
        }
        InputInjector.stick(right, nx, ny)
        invalidate()
        return true
    }
}
