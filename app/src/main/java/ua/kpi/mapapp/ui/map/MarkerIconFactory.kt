package ua.kpi.mapapp.ui.map

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import org.maplibre.android.annotations.Icon
import org.maplibre.android.annotations.IconFactory
import ua.kpi.mapapp.data.models.AlertType
import ua.kpi.mapapp.data.models.PoiType

// Кешуємо значки за категорією POI або типом дорожнього попередження.
class MarkerIconFactory(context: Context) {

    private val appContext = context.applicationContext
    private val density = appContext.resources.displayMetrics.density
    private val cache = HashMap<String, Icon>()

    fun forPoi(type: PoiType): Icon =
        cache.getOrPut("poi_${type.name}") {
            val color = when (type) {
                PoiType.CAFE -> Color.parseColor("#D97706")
                PoiType.GAS_STATION -> Color.parseColor("#0284C7")
                PoiType.PARKING -> Color.parseColor("#2563EB")
                PoiType.ATM -> Color.parseColor("#0D9488")
                PoiType.SHOP -> Color.parseColor("#7C3AED")
                PoiType.TRANSPORT -> Color.parseColor("#0369A1")
                PoiType.PARK -> Color.parseColor("#16A34A")
                PoiType.OTHER -> Color.parseColor("#475569")
            }
            val bitmap = createPinBitmap(color = color, scale = 1f) { canvas, cx, cy, r ->
                drawPoiGlyph(canvas, type, cx, cy, r)
            }
            IconFactory.getInstance(appContext).fromBitmap(bitmap)
        }

    fun forAlert(type: AlertType): Icon =
        cache.getOrPut("alert_${type.name}") {
            val bitmap = if (type == AlertType.ROAD_CLOSED) {
                createRoadClosedBitmap()
            } else {
                val color = when (type) {
                    AlertType.ACCIDENT -> Color.parseColor("#DC2626")
                    AlertType.TRAFFIC_JAM -> Color.parseColor("#EA580C")
                    AlertType.ROADWORK -> Color.parseColor("#D97706")
                    AlertType.HAZARD -> Color.parseColor("#F59E0B")
                    AlertType.ROAD_CLOSED -> Color.parseColor("#B91C1C")
                }
                createWarningTriangleBitmap(color) { canvas, cx, cy, size ->
                    drawAlertGlyph(canvas, type, cx, cy, size)
                }
            }
            IconFactory.getInstance(appContext).fromBitmap(bitmap)
        }

    fun forSelectedPlace(): Icon =
        cache.getOrPut("selected_place") {
            val bitmap = createPinBitmap(color = Color.parseColor("#E11D48"), scale = 1.15f) { canvas, cx, cy, r ->
                val white = fillPaint(Color.WHITE)
                canvas.drawCircle(cx, cy, r * 0.42f, white)
            }
            IconFactory.getInstance(appContext).fromBitmap(bitmap)
        }

    // Після зміни стилю карти або знищення View MapLibre має завантажити текстури заново.
    fun clear() {
        cache.clear()
    }

    private fun createPinBitmap(
        color: Int,
        scale: Float,
        drawGlyph: (Canvas, Float, Float, Float) -> Unit
    ): Bitmap {
        val w = (34f * scale * density).toInt().coerceAtLeast(1)
        val h = (44f * scale * density).toInt().coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val cx = w / 2f
        val r = w * 0.41f
        val cy = r + 2.5f * density
        val tipY = h - 2.5f * density

        val pinPath = Path().apply {
            addCircle(cx, cy, r, Path.Direction.CW)
            moveTo(cx - r * 0.78f, cy + r * 0.45f)
            lineTo(cx, tipY)
            lineTo(cx + r * 0.78f, cy + r * 0.45f)
            close()
        }

        // Білий контур робить маркер помітним на темній карті.
        canvas.drawPath(pinPath, fillPaint(color))
        canvas.drawPath(pinPath, strokePaint(Color.WHITE, 2f * density))
        canvas.drawCircle(cx, cy, r - 0.8f * density, fillPaint(color))

        drawGlyph(canvas, cx, cy, r)
        return bitmap
    }

    private fun createWarningTriangleBitmap(
        color: Int,
        drawGlyph: (Canvas, Float, Float, Float) -> Unit
    ): Bitmap {
        val size = (38f * density).toInt().coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val pad = 3f * density
        val cx = size / 2f
        val path = Path().apply {
            moveTo(cx, pad)
            lineTo(size - pad, size - pad * 1.4f)
            lineTo(pad, size - pad * 1.4f)
            close()
        }

        val fill = fillPaint(color).apply {
            strokeJoin = Paint.Join.ROUND
        }
        val border = strokePaint(Color.WHITE, 2.5f * density).apply {
            strokeJoin = Paint.Join.ROUND
        }

        canvas.drawPath(path, fill)
        canvas.drawPath(path, border)

        drawGlyph(canvas, cx, size * 0.62f, size.toFloat())
        return bitmap
    }

    private fun createRoadClosedBitmap(): Bitmap {
        val size = (34f * density).toInt().coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val cx = size / 2f
        val r = size * 0.42f
        canvas.drawCircle(cx, cx, r, fillPaint(Color.parseColor("#B91C1C")))
        canvas.drawCircle(cx, cx, r, strokePaint(Color.WHITE, 2.2f * density))

        val barW = r * 1.15f
        val barH = r * 0.34f
        val rect = RectF(cx - barW / 2f, cx - barH / 2f, cx + barW / 2f, cx + barH / 2f)
        canvas.drawRoundRect(rect, 2f * density, 2f * density, fillPaint(Color.WHITE))
        return bitmap
    }

    private fun drawPoiGlyph(canvas: Canvas, type: PoiType, cx: Float, cy: Float, r: Float) {
        val whiteFill = fillPaint(Color.WHITE)
        val whiteStroke = strokePaint(Color.WHITE, 1.7f * density)

        when (type) {
            PoiType.CAFE -> {
                val cup = RectF(cx - r * 0.42f, cy - r * 0.28f, cx + r * 0.24f, cy + r * 0.32f)
                canvas.drawRoundRect(cup, 2f * density, 2f * density, whiteFill)
                val handle = RectF(cx + r * 0.16f, cy - r * 0.18f, cx + r * 0.46f, cy + r * 0.14f)
                canvas.drawArc(handle, -90f, 180f, false, whiteStroke)
                canvas.drawLine(cx - r * 0.46f, cy + r * 0.42f, cx + r * 0.36f, cy + r * 0.42f, whiteStroke)
            }
            PoiType.GAS_STATION -> {
                val body = RectF(cx - r * 0.36f, cy - r * 0.42f, cx + r * 0.18f, cy + r * 0.42f)
                canvas.drawRoundRect(body, 2f * density, 2f * density, whiteFill)
                val hose = Path().apply {
                    moveTo(cx + r * 0.18f, cy - r * 0.12f)
                    lineTo(cx + r * 0.42f, cy - r * 0.12f)
                    lineTo(cx + r * 0.42f, cy + r * 0.28f)
                }
                canvas.drawPath(hose, whiteStroke)
            }
            PoiType.PARKING -> {
                drawCenteredText(canvas, "P", cx, cy, r * 1.15f)
            }
            PoiType.ATM -> {
                drawCenteredText(canvas, "₴", cx, cy, r * 1.1f)
            }
            PoiType.SHOP -> {
                val bag = RectF(cx - r * 0.38f, cy - r * 0.16f, cx + r * 0.38f, cy + r * 0.42f)
                canvas.drawRoundRect(bag, 2f * density, 2f * density, whiteFill)
                val handle = RectF(cx - r * 0.20f, cy - r * 0.44f, cx + r * 0.20f, cy + r * 0.02f)
                canvas.drawArc(handle, 180f, 180f, false, whiteStroke)
            }
            PoiType.TRANSPORT -> {
                val bus = RectF(cx - r * 0.36f, cy - r * 0.38f, cx + r * 0.36f, cy + r * 0.26f)
                canvas.drawRoundRect(bus, 2.5f * density, 2.5f * density, whiteFill)
                canvas.drawCircle(cx - r * 0.20f, cy + r * 0.36f, r * 0.11f, whiteFill)
                canvas.drawCircle(cx + r * 0.20f, cy + r * 0.36f, r * 0.11f, whiteFill)
            }
            PoiType.PARK -> {
                canvas.drawCircle(cx, cy - r * 0.14f, r * 0.34f, whiteFill)
                canvas.drawRect(
                    cx - r * 0.09f,
                    cy + r * 0.10f,
                    cx + r * 0.09f,
                    cy + r * 0.46f,
                    whiteFill
                )
            }
            PoiType.OTHER -> {
                canvas.drawCircle(cx, cy, r * 0.28f, whiteFill)
            }
        }
    }

    private fun drawAlertGlyph(canvas: Canvas, type: AlertType, cx: Float, cy: Float, size: Float) {
        val whiteStroke = strokePaint(Color.WHITE, 2.2f * density)
        val whiteFill = fillPaint(Color.WHITE)

        when (type) {
            AlertType.ACCIDENT -> {
                val d = size * 0.13f
                canvas.drawLine(cx - d, cy - d, cx + d, cy + d, whiteStroke)
                canvas.drawLine(cx + d, cy - d, cx - d, cy + d, whiteStroke)
            }
            AlertType.TRAFFIC_JAM -> {
                val half = size * 0.16f
                val step = size * 0.09f
                canvas.drawLine(cx - half, cy - step, cx + half, cy - step, whiteStroke)
                canvas.drawLine(cx - half, cy, cx + half, cy, whiteStroke)
                canvas.drawLine(cx - half, cy + step, cx + half, cy + step, whiteStroke)
            }
            AlertType.ROADWORK -> {
                val cone = Path().apply {
                    moveTo(cx, cy - size * 0.16f)
                    lineTo(cx + size * 0.14f, cy + size * 0.14f)
                    lineTo(cx - size * 0.14f, cy + size * 0.14f)
                    close()
                }
                canvas.drawPath(cone, whiteFill)
                canvas.drawLine(
                    cx - size * 0.18f,
                    cy + size * 0.17f,
                    cx + size * 0.18f,
                    cy + size * 0.17f,
                    whiteStroke
                )
            }
            AlertType.HAZARD, AlertType.ROAD_CLOSED -> {
                canvas.drawLine(cx, cy - size * 0.17f, cx, cy + size * 0.04f, whiteStroke)
                canvas.drawCircle(cx, cy + size * 0.14f, 1.8f * density, whiteFill)
            }
        }
    }

    private fun drawCenteredText(canvas: Canvas, text: String, cx: Float, cy: Float, textSizePx: Float) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = textSizePx
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        val baseline = cy - (paint.descent() + paint.ascent()) / 2f
        canvas.drawText(text, cx, baseline, paint)
    }

    private fun fillPaint(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        style = Paint.Style.FILL
    }

    private fun strokePaint(color: Int, widthPx: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        style = Paint.Style.STROKE
        strokeWidth = widthPx
        strokeCap = Paint.Cap.ROUND
    }
}