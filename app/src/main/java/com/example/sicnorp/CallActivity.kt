package com.example.sicnorp

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.telecom.Call
import android.telecom.CallAudioState
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

class CallActivity : Activity() {

    private lateinit var call: Call
    private lateinit var info: LinearLayout
    private lateinit var controls: LinearLayout

    private val callback = object : Call.Callback() {
        override fun onStateChanged(c: Call, state: Int) = render()
    }
    private val audioCb: () -> Unit = { runOnUiThread { render() } }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Space.BG_TOP
        window.navigationBarColor = Space.BG_TOP
        call = CallHolder.call ?: run { finish(); return }

        info = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }
        controls = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }

        val infoLp = LinearLayout.LayoutParams(MATCH, WRAP)
        infoLp.topMargin = dp(8)
        infoLp.bottomMargin = dp(36)

        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(24), dp(12), dp(24))
            addView(UfoView(this@CallActivity), LinearLayout.LayoutParams(dp(200), dp(140)))
            addView(info, infoLp)
            addView(controls, LinearLayout.LayoutParams(MATCH, WRAP))
        }

        val frame = FrameLayout(this).apply {
            addView(StarfieldView(this@CallActivity), FrameLayout.LayoutParams(MATCH, MATCH))
            addView(column, FrameLayout.LayoutParams(MATCH, MATCH))
        }
        setContentView(frame)

        call.registerCallback(callback)
        CallHolder.audioListeners.add(audioCb)
        render()
    }

    override fun onStart() {
        super.onStart()
        CallHolder.activityVisible = true
        CallOverlay.hide()
    }

    override fun onStop() {
        CallHolder.activityVisible = false
        // окно свернули (Домой, другое приложение) — даём управлять звонком из всплывающего окна
        if (!isFinishing) CallOverlay.show(applicationContext)
        super.onStop()
    }

    override fun onDestroy() {
        CallHolder.audioListeners.remove(audioCb)
        if (::call.isInitialized) call.unregisterCallback(callback)
        super.onDestroy()
    }

    private fun render() {
        if (call.state == Call.STATE_DISCONNECTED) { finish(); return }
        info.removeAllViews()
        controls.removeAllViews()

        val number = call.details.handle?.schemeSpecificPart
        val name = CallHolder.contactName(this, call)
        val active = call.state == Call.STATE_ACTIVE

        info.addView(label(name ?: number ?: "Скрытый номер", 28f, Color.WHITE, 0, true))
        if (name != null && number != null) info.addView(label(number, 16f, Space.TEXT_DIM, 4, false))
        info.addView(label(CallActions.statusText(call), 16f, if (active) Space.GREEN else Space.TEXT_DIM, 6, false))

        if (call.state == Call.STATE_RINGING) {
            controls.addView(row(
                Space.funButton(this, "🙅", "Отбой", Space.ORANGE, Space.ORANGE_DARK, tilt = -4f) {
                    CallActions.decline(call)
                },
                Space.funButton(this, "👽", "Принять", Space.GREEN, Space.GREEN_DARK, tilt = 3f) {
                    CallActions.answer(call)
                },
                Space.funButton(this, "🛸", "Sicnorp", Space.PURPLE, Space.PURPLE_DARK, tilt = -3f) {
                    CallActions.sicnorp(this, call)
                }
            ))
        } else {
            val st = CallHolder.service?.callAudioState
            val muted = st?.isMuted == true
            val route = st?.route ?: 0
            val speaker = route == CallAudioState.ROUTE_SPEAKER
            val ear = route == CallAudioState.ROUTE_EARPIECE || route == CallAudioState.ROUTE_WIRED_HEADSET

            controls.addView(row(
                Space.funButton(
                    this, if (muted) "🔇" else "🎤", if (muted) "Без звука" else "Микрофон",
                    if (muted) Space.PURPLE else Space.GREY, if (muted) Space.PURPLE_DARK else Space.GREY_DARK,
                    tilt = -3f
                ) { CallActions.toggleMute() },
                Space.funButton(
                    this, "📢", "Громкая",
                    if (speaker) Space.GREEN else Space.GREY, if (speaker) Space.GREEN_DARK else Space.GREY_DARK,
                    tilt = 2f
                ) { CallActions.speaker() },
                Space.funButton(
                    this, "📞", "Верхний динамик",
                    if (ear) Space.GREEN else Space.GREY, if (ear) Space.GREEN_DARK else Space.GREY_DARK,
                    tilt = -2f
                ) { CallActions.earpiece() }
            ))

            val endRow = row(
                Space.funButton(this, "☄️", "Завершить", Space.ORANGE, Space.ORANGE_DARK, sizeDp = 88, radiusDp = 34) {
                    CallActions.hangup(call)
                }
            )
            controls.addView(endRow, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(28) })
        }
    }

    private fun row(vararg views: View): LinearLayout {
        val r = LinearLayout(this)
        r.orientation = LinearLayout.HORIZONTAL
        r.gravity = Gravity.CENTER_HORIZONTAL or Gravity.TOP
        views.forEach { r.addView(it) }
        return r
    }

    private fun label(t: String, size: Float, color: Int, topDp: Int, bold: Boolean): TextView {
        val tv = TextView(this)
        tv.text = t
        tv.textSize = size
        tv.setTextColor(color)
        tv.gravity = Gravity.CENTER
        tv.setPadding(0, dp(topDp), 0, 0)
        if (bold) tv.typeface = Typeface.DEFAULT_BOLD
        tv.setShadowLayer(6f, 0f, 2f, Space.INK)
        return tv
    }
}
