package com.example.sicnorp

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.telecom.Call
import android.telecom.CallAudioState
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Всплывающее окно сверху экрана с тремя кнопками. Показывается, когда полноэкранное окно звонка
 * не открылось (или было свёрнуто), и нужно разрешение «Поверх других приложений».
 * Нажатие на имя открывает окно звонка на весь экран.
 */
object CallOverlay {
    private var view: LinearLayout? = null
    private var wm: WindowManager? = null
    private var ctx: Context? = null
    private var shownCall: Call? = null
    private val handler = Handler(Looper.getMainLooper())

    private val callCb = object : Call.Callback() {
        override fun onStateChanged(call: Call, state: Int) = render()
    }
    private val audioCb: () -> Unit = { handler.post { render() } }

    fun show(context: Context) {
        val app = context.applicationContext
        val call = CallHolder.call
        if (call == null || call.state == Call.STATE_DISCONNECTED) { hide(); return }
        if (CallHolder.activityVisible) return
        if (!Settings.canDrawOverlays(app)) return
        ctx = app
        if (view != null) { render(); return }

        val manager = app.getSystemService(WindowManager::class.java)
        val root = LinearLayout(app)
        root.orientation = LinearLayout.VERTICAL
        val lp = WindowManager.LayoutParams(
            MATCH, WRAP,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )
        lp.gravity = Gravity.TOP
        lp.y = statusBarHeight(app) + app.dp(4)
        try {
            manager.addView(root, lp)
        } catch (e: Exception) {
            return
        }
        wm = manager
        view = root
        shownCall = call
        call.registerCallback(callCb)
        CallHolder.audioListeners.add(audioCb)

        // раз показали своё окно — системное уведомление о входящем больше не нужно
        if (call.state == Call.STATE_RINGING) {
            app.getSystemService(NotificationManager::class.java).cancel(1)
        }
        render()
    }

    fun hide() {
        val v = view
        if (v != null) {
            try {
                wm?.removeView(v)
            } catch (e: Exception) {
                // окна уже нет
            }
        }
        view = null
        wm = null
        shownCall?.unregisterCallback(callCb)
        shownCall = null
        CallHolder.audioListeners.remove(audioCb)
    }

    private fun statusBarHeight(c: Context): Int {
        val id = c.resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (id > 0) c.resources.getDimensionPixelSize(id) else c.dp(24)
    }

    private fun render() {
        val root = view ?: return
        val app = ctx ?: return
        val call = CallHolder.call
        if (call == null || call.state == Call.STATE_DISCONNECTED) { hide(); return }

        root.removeAllViews()
        root.setPadding(app.dp(8), 0, app.dp(8), 0)

        val card = LinearLayout(app)
        card.orientation = LinearLayout.VERTICAL
        card.setPadding(app.dp(14), app.dp(10), app.dp(14), app.dp(12))
        card.background = Space.card(app, Color.parseColor("#F2160B3A"), 26)

        // заголовок: НЛО + имя + статус. Тап — открыть окно звонка на весь экран
        val header = LinearLayout(app)
        header.orientation = LinearLayout.HORIZONTAL
        header.gravity = Gravity.CENTER_VERTICAL
        header.setOnClickListener { openFullScreen(app) }

        val ufo = TextView(app)
        ufo.text = "🛸"
        ufo.textSize = 26f

        val number = call.details.handle?.schemeSpecificPart
        val name = CallHolder.contactName(app, call) ?: number ?: "Скрытый номер"
        val titles = LinearLayout(app)
        titles.orientation = LinearLayout.VERTICAL
        titles.setPadding(app.dp(10), 0, 0, 0)
        val nameTv = TextView(app)
        nameTv.text = name
        nameTv.textSize = 18f
        nameTv.typeface = Typeface.DEFAULT_BOLD
        nameTv.setTextColor(Color.WHITE)
        nameTv.maxLines = 1
        val statusTv = TextView(app)
        statusTv.text = CallActions.statusText(call)
        statusTv.textSize = 13f
        statusTv.setTextColor(if (call.state == Call.STATE_ACTIVE) Space.GREEN else Space.TEXT_DIM)
        titles.addView(nameTv)
        titles.addView(statusTv)

        header.addView(ufo)
        header.addView(titles, LinearLayout.LayoutParams(0, WRAP, 1f))
        card.addView(header)

        // три кнопки
        val row = LinearLayout(app)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_HORIZONTAL or Gravity.TOP
        val rowLp = LinearLayout.LayoutParams(MATCH, WRAP)
        rowLp.topMargin = app.dp(10)

        if (call.state == Call.STATE_RINGING) {
            row.addView(Space.funButton(app, "🙅", "Отбой", Space.ORANGE, Space.ORANGE_DARK,
                sizeDp = 56, radiusDp = 20, tilt = -4f) { CallActions.decline(call) })
            row.addView(Space.funButton(app, "👽", "Принять", Space.GREEN, Space.GREEN_DARK,
                sizeDp = 56, radiusDp = 20, tilt = 3f) { CallActions.answer(call) })
            row.addView(Space.funButton(app, "🛸", "Sicnorp", Space.PURPLE, Space.PURPLE_DARK,
                sizeDp = 56, radiusDp = 20, tilt = -3f) { CallActions.sicnorp(app, call) })
        } else {
            val route = CallHolder.service?.callAudioState?.route ?: 0
            val speaker = route == CallAudioState.ROUTE_SPEAKER
            val ear = route == CallAudioState.ROUTE_EARPIECE || route == CallAudioState.ROUTE_WIRED_HEADSET
            row.addView(Space.funButton(app, "📢", "Громкая",
                if (speaker) Space.GREEN else Space.GREY, if (speaker) Space.GREEN_DARK else Space.GREY_DARK,
                sizeDp = 56, radiusDp = 20, tilt = -3f) { CallActions.speaker() })
            row.addView(Space.funButton(app, "📞", "Верхний динамик",
                if (ear) Space.GREEN else Space.GREY, if (ear) Space.GREEN_DARK else Space.GREY_DARK,
                sizeDp = 56, radiusDp = 20, tilt = 2f) { CallActions.earpiece() })
            row.addView(Space.funButton(app, "☄️", "Завершить", Space.ORANGE, Space.ORANGE_DARK,
                sizeDp = 56, radiusDp = 20, tilt = -2f) { CallActions.hangup(call) })
        }
        card.addView(row, rowLp)
        root.addView(card, LinearLayout.LayoutParams(MATCH, WRAP))
    }

    private fun openFullScreen(app: Context) {
        try {
            app.startActivity(Intent(app, CallActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) {
            // не открылось — остаёмся во всплывающем окне
        }
    }
}
