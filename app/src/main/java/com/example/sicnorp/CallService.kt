package com.example.sicnorp

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.InCallService

object CallHolder {
    var call: Call? = null
    var service: CallService? = null

    /** true, пока полноэкранное окно звонка видно на экране. */
    var activityVisible = false

    /** Подписчики на смену маршрута звука (экран звонка и всплывающее окно). */
    val audioListeners = mutableSetOf<() -> Unit>()

    private var nameFor: Call? = null
    private var nameValue: String? = null

    fun contactName(ctx: Context, call: Call): String? {
        if (nameFor !== call) {
            nameFor = call
            nameValue = call.details.handle?.schemeSpecificPart?.let { lookupName(ctx, it) }
        }
        return nameValue
    }

    fun clearName() {
        nameFor = null
        nameValue = null
    }
}

class CallService : InCallService() {

    private val handler = Handler(Looper.getMainLooper())

    /** Если спустя полторы секунды окно звонка не показалось — выводим всплывающее окно сверху. */
    private val overlayCheck = Runnable {
        if (CallHolder.call != null && !CallHolder.activityVisible) CallOverlay.show(this)
    }

    override fun onCreate() {
        super.onCreate()
        CallHolder.service = this
    }

    override fun onDestroy() {
        handler.removeCallbacks(overlayCheck)
        CallOverlay.hide()
        CallHolder.service = null
        super.onDestroy()
    }

    override fun onCallAudioStateChanged(audioState: CallAudioState?) {
        super.onCallAudioStateChanged(audioState)
        CallHolder.audioListeners.toList().forEach { it() }
    }

    override fun onCallAdded(call: Call) {
        super.onCallAdded(call)
        CallHolder.call = call
        val intent = Intent(this, CallActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        if (call.state == Call.STATE_RINGING) {
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(
                NotificationChannel("calls", "Звонки", NotificationManager.IMPORTANCE_HIGH)
            )
            val pi = PendingIntent.getActivity(
                this, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            val n = Notification.Builder(this, "calls")
                .setSmallIcon(android.R.drawable.sym_action_call)
                .setContentTitle("Входящий звонок")
                .setContentText(call.details.handle?.schemeSpecificPart ?: "Скрытый номер")
                .setCategory(Notification.CATEGORY_CALL)
                .setFullScreenIntent(pi, true)
                .setContentIntent(pi)
                .setOngoing(true)
                .build()
            nm.notify(1, n)
        } else {
            try {
                startActivity(intent)
            } catch (e: Exception) {
                // система не дала открыть окно — ниже покажем всплывающее
            }
        }

        handler.removeCallbacks(overlayCheck)
        handler.postDelayed(overlayCheck, 1500)
    }

    override fun onCallRemoved(call: Call) {
        super.onCallRemoved(call)
        if (CallHolder.call == call) CallHolder.call = null
        CallHolder.clearName()
        handler.removeCallbacks(overlayCheck)
        CallOverlay.hide()
        getSystemService(NotificationManager::class.java).cancel(1)
    }
}
