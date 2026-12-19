package es.almudevar.ntrip

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View

/** Pequeña gráfica de la velocidad de datos de los últimos 2 minutos. */
class SparklineView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {

    private val dp = resources.displayMetrics.density
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f * dp
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
        color = 0xFF7EDB8F.toInt()
    }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val grid = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF2E362F.toInt(); strokeWidth = 1f * dp
    }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF8C968B.toInt(); textSize = 10f * dp
    }
    private val path = Path()
    private val area = Path()
    private val values = LongArray(120)

    fun update() {
        val h = AppState.rateHead
        val src = AppState.rateHistory
        for (i in values.indices) values[i] = src[(h + i) % src.size]
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        fill.shader = LinearGradient(0f, 0f, 0f, h.toFloat(), 0x557EDB8F, 0x007EDB8F, Shader.TileMode.CLAMP)
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val top = 12f * dp
        canvas.drawLine(0f, h - 1, w, h - 1, grid)
        var max = values.maxOrNull() ?: 0L
        if (max < 100) max = 100
        canvas.drawText(tr(R.string.max_fmt, fmt(max)), 0f, 10f * dp, text)
        val step = w / (values.size - 1)
        path.reset(); area.reset()
        for (i in values.indices) {
            val x = i * step
            val y = h - 2 - (values[i].toFloat() / max) * (h - top - 2)
            if (i == 0) { path.moveTo(x, y); area.moveTo(x, h) ; area.lineTo(x, y) }
            else { path.lineTo(x, y); area.lineTo(x, y) }
        }
        area.lineTo(w, h); area.close()
        canvas.drawPath(area, fill)
        canvas.drawPath(path, line)
    }

    private fun fmt(b: Long) = if (b >= 1024) String.format("%.1f KB/s", b / 1024.0) else "$b B/s"
}
