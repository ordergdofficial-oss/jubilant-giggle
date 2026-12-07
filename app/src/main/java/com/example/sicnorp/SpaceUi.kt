package com.example.sicnorp

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.StateListDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.LinearInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.LinearLayout
import android.widget.TextView
import java.util.Random
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

/** Космическая тема: цвета и «мультяшные» кнопки с круглыми краями. */
object Space {
    val BG_TOP = Color.parseColor("#0B0620")
    val BG_BOTTOM = Color.parseColor("#2A1066")
    val GREEN = Color.parseColor("#5CE65C")
    val GREEN_DARK = Color.parseColor("#1E8F3A")
    val PURPLE = Color.parseColor("#8A4DFF")
    val PURPLE_DARK = Color.parseColor("#3B1A8C")
    val ORANGE = Color.parseColor("#FF6B3D")
    val ORANGE_DARK = Color.parseColor("#B02E10")
    val GREY = Color.parseColor("#5B4B8A")
    val GREY_DARK = Color.parseColor("#2E2358")
    val INK = Color.parseColor("#120A2E")
    val TEXT_DIM = Color.parseColor("#B9AEEB")
    val CARD = Color.parseColor("#CC1C1046")
    val CARD_PRESSED = Color.parseColor("#CC3A2490")
    val CARD_STROKE = Color.parseColor("#665CE65C")

    fun rounded(fill: Int, radiusPx: Float, strokeColor: Int = INK, strokePx: Int = 0): GradientDrawable {
        val d = GradientDrawable()
        d.shape = GradientDrawable.RECTANGLE
        d.cornerRadius = radiusPx
        d.setColor(fill)
        if (strokePx > 0) d.setStroke(strokePx, strokeColor)
        return d
    }

    /** Толстая кнопка с тёмным контуром и «бортиком» снизу, как в мультиках. */
    fun chunky(ctx: Context, face: Int, lip: Int, radiusDp: Int): Drawable {
        val r = ctx.dp(radiusDp).toFloat()
        val s = ctx.dp(3)
        val layers = arrayOf<Drawable>(rounded(lip, r, INK, s), rounded(face, r, INK, s))
        val ld = LayerDrawable(layers)
        ld.setLayerInset(1, 0, 0, 0, ctx.dp(6))
        return ld
    }

    fun card(ctx: Context, fill: Int = CARD, radiusDp: Int = 20): Drawable =
        rounded(fill, ctx.dp(radiusDp).toFloat(), CARD_STROKE, ctx.dp(2))

    fun cardWithPress(ctx: Context): Drawable {
        val sl = StateListDrawable()
        sl.addState(intArrayOf(android.R.attr.state_pressed), card(ctx, CARD_PRESSED))
        sl.addState(intArrayOf(), card(ctx))
        return sl
    }

    /** Лёгкая «пружинка» при нажатии. Клик при этом не перехватывается. */
    fun pressable(v: View) {
        v.setOnTouchListener { view, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    view.animate().cancel()
                    view.animate().scaleX(0.9f).scaleY(0.9f).setDuration(80).start()
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    view.animate().scaleX(1f).scaleY(1f).setDuration(220)
                        .setInterpolator(OvershootInterpolator(3f)).start()
                }
            }
            false
        }
    }

    /** Круглая кнопка с эмодзи и подписью. colWidthDp = 0 — колонка делит ширину поровну. */
    fun funButton(
        ctx: Context,
        emoji: String,
        label: String,
        face: Int,
        lip: Int,
        sizeDp: Int = 80,
        radiusDp: Int = 30,
        tilt: Float = 0f,
        colWidthDp: Int = 0,
        onClick: () -> Unit
    ): View {
        val col = LinearLayout(ctx)
        col.orientation = LinearLayout.VERTICAL
        col.gravity = Gravity.CENTER_HORIZONTAL
        col.layoutParams = if (colWidthDp > 0) {
            LinearLayout.LayoutParams(ctx.dp(colWidthDp), WRAP)
        } else {
            LinearLayout.LayoutParams(0, WRAP, 1f)
        }

        val btn = TextView(ctx)
        btn.text = emoji
        btn.textSize = sizeDp * 0.4f
        btn.gravity = Gravity.CENTER
        btn.setPadding(0, 0, 0, ctx.dp(6))
        btn.background = chunky(ctx, face, lip, radiusDp)
        btn.rotation = tilt
        btn.layoutParams = LinearLayout.LayoutParams(ctx.dp(sizeDp), ctx.dp(sizeDp))
        btn.setOnClickListener { onClick() }
        pressable(btn)

        val tv = TextView(ctx)
        tv.text = label
        tv.textSize = if (sizeDp >= 70) 13f else 11f
        tv.typeface = Typeface.DEFAULT_BOLD
        tv.setTextColor(Color.WHITE)
        tv.gravity = Gravity.CENTER
        tv.maxLines = 2
        tv.setShadowLayer(4f, 0f, 2f, INK)
        tv.setPadding(0, ctx.dp(8), 0, 0)

        col.addView(btn)
        col.addView(tv)
        return col
    }

    /** Широкая кнопка-«таблетка». */
    fun funPill(
        ctx: Context,
        text: String,
        face: Int,
        lip: Int,
        textColor: Int = INK,
        onClick: () -> Unit
    ): TextView {
        val tv = TextView(ctx)
        tv.text = text
        tv.textSize = 17f
        tv.typeface = Typeface.DEFAULT_BOLD
        tv.setTextColor(textColor)
        tv.gravity = Gravity.CENTER
        tv.setPadding(ctx.dp(20), ctx.dp(14), ctx.dp(20), ctx.dp(20))
        tv.background = chunky(ctx, face, lip, 26)
        tv.setOnClickListener { onClick() }
        pressable(tv)
        return tv
    }
}

/** Фон: звёздное небо с мерцанием и планетой с кольцом. */
class StarfieldView(ctx: Context) : View(ctx) {
    private val count = 90
    private val rnd = Random(7)
    private val sx = FloatArray(count) { rnd.nextFloat() }
    private val sy = FloatArray(count) { rnd.nextFloat() }
    private val sr = FloatArray(count) { 0.6f + rnd.nextFloat() * 1.8f }
    private val sp = FloatArray(count) { rnd.nextFloat() * 6.28f }
    private val green = BooleanArray(count) { rnd.nextInt(6) == 0 }

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ring = RectF()
    private var bg: LinearGradient? = null
    private var phase = 0f

    private val ringColor = Color.parseColor("#AA9B7BFF")
    private val planetColor = Color.parseColor("#FF7B3FE4")
    private val glowColor = Color.parseColor("#55FFFFFF")

    private val anim = ValueAnimator.ofFloat(0f, (2 * PI).toFloat())

    init {
        anim.duration = 3500
        anim.repeatCount = ValueAnimator.INFINITE
        anim.interpolator = LinearInterpolator()
        anim.addUpdateListener {
            phase = it.animatedValue as Float
            invalidate()
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        anim.start()
    }

    override fun onDetachedFromWindow() {
        anim.cancel()
        super.onDetachedFromWindow()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        bg = LinearGradient(0f, 0f, 0f, h.toFloat(), Space.BG_TOP, Space.BG_BOTTOM, Shader.TileMode.CLAMP)
    }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val density = resources.displayMetrics.density

        paint.style = Paint.Style.FILL
        paint.shader = bg
        c.drawRect(0f, 0f, w, h, paint)
        paint.shader = null

        // планета с кольцом
        val pr = min(w, h) * 0.10f
        val px = w * 0.84f
        val py = h * 0.13f
        c.save()
        c.rotate(-20f, px, py)
        ring.set(px - pr * 1.9f, py - pr * 0.55f, px + pr * 1.9f, py + pr * 0.55f)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = pr * 0.18f
        paint.color = ringColor
        c.drawOval(ring, paint)
        paint.style = Paint.Style.FILL
        paint.color = planetColor
        c.drawCircle(px, py, pr, paint)
        paint.color = glowColor
        c.drawCircle(px - pr * 0.3f, py - pr * 0.3f, pr * 0.45f, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = pr * 0.18f
        paint.color = ringColor
        c.drawArc(ring, 0f, 180f, false, paint)
        c.restore()

        // звёзды
        paint.style = Paint.Style.FILL
        for (i in 0 until count) {
            val a = (0.55f + 0.45f * sin(phase + sp[i])).coerceIn(0f, 1f)
            paint.color = if (green[i]) Space.GREEN else Color.WHITE
            paint.alpha = (a * 255).toInt()
            c.drawCircle(sx[i] * w, sy[i] * h, sr[i] * density, paint)
        }
        paint.alpha = 255
    }
}

/** НЛО с зелёным пришельцем в кабине. Покачивается вверх-вниз. */
class UfoView(ctx: Context) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private val path = Path()
    private var blink = 0f

    private val beam = LinearGradient(
        0f, 98f, 0f, 138f,
        Color.parseColor("#885CE65C"), Color.parseColor("#005CE65C"), Shader.TileMode.CLAMP
    )
    private val hull = LinearGradient(
        0f, 72f, 0f, 106f,
        Color.parseColor("#D9D2FF"), Color.parseColor("#7466C8"), Shader.TileMode.CLAMP
    )
    private val glass = Color.parseColor("#4DBDF3FF")
    private val glassEdge = Color.parseColor("#99FFFFFF")
    private val lamp = Color.parseColor("#FFE14D")
    private val belly = Color.parseColor("#5B4FA8")

    private val blinkAnim = ValueAnimator.ofFloat(0f, 1f)
    private var bob: ObjectAnimator? = null

    init {
        blinkAnim.duration = 700
        blinkAnim.repeatCount = ValueAnimator.INFINITE
        blinkAnim.repeatMode = ValueAnimator.REVERSE
        blinkAnim.addUpdateListener {
            blink = it.animatedValue as Float
            invalidate()
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        blinkAnim.start()
        val d = context.dp(6).toFloat()
        val a = ObjectAnimator.ofFloat(this, View.TRANSLATION_Y, -d, d)
        a.duration = 1500
        a.repeatCount = ValueAnimator.INFINITE
        a.repeatMode = ValueAnimator.REVERSE
        a.start()
        bob = a
    }

    override fun onDetachedFromWindow() {
        blinkAnim.cancel()
        bob?.cancel()
        bob = null
        super.onDetachedFromWindow()
    }

    override fun onDraw(c: Canvas) {
        val sc = min(width / 200f, height / 140f)
        c.save()
        c.translate((width - 200f * sc) / 2f, (height - 140f * sc) / 2f)
        c.scale(sc, sc)

        // луч
        path.reset()
        path.moveTo(70f, 98f)
        path.lineTo(130f, 98f)
        path.lineTo(178f, 138f)
        path.lineTo(22f, 138f)
        path.close()
        p.style = Paint.Style.FILL
        p.shader = beam
        c.drawPath(path, p)
        p.shader = null

        // пришелец
        rect.set(82f, 30f, 118f, 76f)
        p.color = Space.GREEN
        c.drawOval(rect, p)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 2.5f
        p.color = Space.GREEN_DARK
        c.drawOval(rect, p)

        p.style = Paint.Style.FILL
        p.color = Space.INK
        c.save()
        c.rotate(-28f, 91f, 54f)
        rect.set(84f, 44f, 98f, 64f)
        c.drawOval(rect, p)
        c.restore()
        c.save()
        c.rotate(28f, 109f, 54f)
        rect.set(102f, 44f, 116f, 64f)
        c.drawOval(rect, p)
        c.restore()
        p.color = Color.WHITE
        c.drawCircle(89f, 49f, 2.2f, p)
        c.drawCircle(107f, 49f, 2.2f, p)

        p.style = Paint.Style.STROKE
        p.strokeWidth = 2f
        p.color = Space.INK
        rect.set(93f, 59f, 107f, 70f)
        c.drawArc(rect, 20f, 140f, false, p)

        // стеклянный купол
        rect.set(64f, 20f, 136f, 92f)
        p.style = Paint.Style.FILL
        p.color = glass
        c.drawOval(rect, p)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 2.5f
        p.color = glassEdge
        c.drawOval(rect, p)

        // нижний бугор и корпус
        rect.set(78f, 100f, 122f, 114f)
        p.style = Paint.Style.FILL
        p.color = belly
        c.drawOval(rect, p)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 3f
        p.color = Space.INK
        c.drawOval(rect, p)

        rect.set(28f, 72f, 172f, 106f)
        p.style = Paint.Style.FILL
        p.shader = hull
        c.drawOval(rect, p)
        p.shader = null
        p.style = Paint.Style.STROKE
        p.strokeWidth = 3f
        p.color = Space.INK
        c.drawOval(rect, p)

        // мигающие огоньки
        p.style = Paint.Style.FILL
        val xs = floatArrayOf(52f, 76f, 100f, 124f, 148f)
        for (i in xs.indices) {
            val k = if (i % 2 == 0) blink else 1f - blink
            p.color = if (i % 2 == 0) lamp else Space.GREEN
            p.alpha = (255 * (0.4f + 0.6f * k)).toInt()
            c.drawCircle(xs[i], 90f, 5.5f, p)
        }
        p.alpha = 255

        c.restore()
    }
}
