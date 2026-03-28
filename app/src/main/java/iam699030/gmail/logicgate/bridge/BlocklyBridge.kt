package iam699030.gmail.logicgate.bridge

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.webkit.JavascriptInterface
import android.widget.Toast
import androidx.annotation.Keep
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import iam699030.gmail.logicgate.R
import iam699030.gmail.logicgate.util.LogicLogger
import org.json.JSONObject
import kotlin.math.roundToInt
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets

/**
 * Secure, minimal surface for Blockly JavaScript: only structured JSON payloads and bounded strings.
 * All entry points validate size and run heavy work off the WebView thread pool where appropriate.
 */
@Keep
class BlocklyBridge(
    context: Context,
    private val notificationChannelId: String = NOTIFICATION_CHANNEL_ACTIONS
) {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())

    companion object {
        private const val MAX_JSON_CHARS = 32_768
        private const val MAX_URL_LENGTH = 2_048
        private const val HTTP_TIMEOUT_MS = 15_000
        const val NOTIFICATION_CHANNEL_ACTIONS = "logicgate_actions"
    }

    private fun sanitizeJson(raw: String?): Pair<JSONObject?, String> {
        if (raw.isNullOrBlank()) return null to "empty_payload"
        if (raw.length > MAX_JSON_CHARS) return null to "payload_too_large"
        return try {
            JSONObject(raw) to "ok"
        } catch (_: Exception) {
            null to "invalid_json"
        }
    }

    /** Generic trace from the web workspace (debug). */
    @JavascriptInterface
    fun logFromBlockly(jsonPayload: String): String {
        val (obj, err) = sanitizeJson(jsonPayload)
        if (obj == null) {
            LogicLogger.w(
                appContext,
                appContext.getString(R.string.log_tag_bridge),
                appContext.getString(R.string.log_bridge_editor_log_rejected, err)
            )
            return resultJson(ok = false, error = err)
        }
        val msg = obj.optString("message", "").take(2_048)
        LogicLogger.i(appContext, appContext.getString(R.string.log_tag_editor), msg)
        return resultJson(ok = true)
    }

    // --- Triggers (MVP: record intent; wire to real schedulers later) ---

    @JavascriptInterface
    fun triggerChargerConnected(jsonPayload: String): String {
        val (obj, err) = sanitizeJson(jsonPayload)
        if (obj == null) return resultJson(ok = false, error = err)
        LogicLogger.i(
            appContext,
            appContext.getString(R.string.log_tag_trigger),
            appContext.getString(R.string.log_bridge_trigger_charger_noted, obj.toString().take(500))
        )
        return resultJson(ok = true, extra = mapOf("trigger" to "charger_connected"))
    }

    @JavascriptInterface
    fun triggerTimeReached(jsonPayload: String): String {
        val (obj, err) = sanitizeJson(jsonPayload)
        if (obj == null) return resultJson(ok = false, error = err)
        LogicLogger.i(
            appContext,
            appContext.getString(R.string.log_tag_trigger),
            appContext.getString(R.string.log_bridge_trigger_time_noted, obj.toString().take(500))
        )
        return resultJson(ok = true, extra = mapOf("trigger" to "time_reached"))
    }

    @JavascriptInterface
    fun triggerSmsReceived(jsonPayload: String): String {
        val (obj, err) = sanitizeJson(jsonPayload)
        if (obj == null) return resultJson(ok = false, error = err)
        LogicLogger.i(
            appContext,
            appContext.getString(R.string.log_tag_trigger),
            appContext.getString(R.string.log_bridge_trigger_sms_noted, obj.toString().take(500))
        )
        return resultJson(ok = true, extra = mapOf("trigger" to "sms_received"))
    }

    // --- Actions ---

    /**
     * Blockly-friendly: show a notification with [message] as body (no JSON wrapper).
     * Requires POST_NOTIFICATIONS on API 33+ (already declared in manifest).
     */
    @JavascriptInterface
    fun showNotification(message: String): String {
        val body = message.take(512)
        mainHandler.post {
            try {
                val notification = NotificationCompat.Builder(appContext, notificationChannelId)
                    .setSmallIcon(R.drawable.ic_stat_logicgate)
                    .setContentTitle(appContext.getString(R.string.app_name))
                    .setContentText(body)
                    .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                    .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                    .build()
                NotificationManagerCompat.from(appContext).notify(
                    (System.currentTimeMillis() and 0x7FFF_FFFF).toInt(),
                    notification
                )
                LogicLogger.i(
                    appContext,
                    appContext.getString(R.string.log_tag_action),
                    appContext.getString(R.string.log_logicgate_show_notification_ok)
                )
            } catch (e: SecurityException) {
                LogicLogger.e(
                    appContext,
                    appContext.getString(R.string.log_tag_action),
                    appContext.getString(R.string.log_action_notification_blocked),
                    e
                )
            }
        }
        return resultJson(ok = true, extra = mapOf("action" to "show_notification"))
    }

    /** Vibrate for [msMillis] milliseconds (clamped 1..60_000). Requires [android.Manifest.permission.VIBRATE]. */
    @JavascriptInterface
    fun vibrateDevice(msMillis: Double): String {
        val durationMs = msMillis.toLong().coerceIn(1L, 60_000L)
        mainHandler.post { runVibration(durationMs) }
        return resultJson(ok = true, extra = mapOf("action" to "vibrate", "ms" to durationMs.toString()))
    }

    /** Current battery charge 0–100 (best effort; synchronous for WebView). */
    @JavascriptInterface
    fun getBatteryLevel(): Int {
        return try {
            readBatteryPercent()
        } catch (_: Exception) {
            0
        }
    }

    /** Short on-screen message (main thread). */
    @JavascriptInterface
    fun showToast(message: String): String {
        val text = message.take(512)
        mainHandler.post {
            Toast.makeText(appContext, text, Toast.LENGTH_SHORT).show()
            LogicLogger.i(
                appContext,
                appContext.getString(R.string.log_tag_action),
                appContext.getString(R.string.log_logicgate_show_toast_ok)
            )
        }
        return resultJson(ok = true, extra = mapOf("action" to "show_toast"))
    }

    /** Camera LED torch; no-op if no flash or access denied. */
    @JavascriptInterface
    fun setFlashlight(isTurnedOn: Boolean): String {
        mainHandler.post { applyTorchMode(isTurnedOn) }
        return resultJson(
            ok = true,
            extra = mapOf("action" to "set_flashlight", "on" to isTurnedOn.toString())
        )
    }

    /** Media / music stream volume as 0–100% of [AudioManager.getStreamMaxVolume]. */
    @JavascriptInterface
    fun setMediaVolume(percent: Double): String {
        val p = percent.roundToInt().coerceIn(0, 100)
        mainHandler.post { applyMediaVolumePercent(p) }
        return resultJson(
            ok = true,
            extra = mapOf("action" to "set_media_volume", "percent" to p.toString())
        )
    }

    /** True when the active network uses Wi‑Fi transport. */
    @JavascriptInterface
    fun isWifiConnected(): Boolean {
        return try {
            val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
        } catch (_: Exception) {
            false
        }
    }

    @JavascriptInterface
    fun actionShowNotification(jsonPayload: String): String {
        val (obj, err) = sanitizeJson(jsonPayload)
        if (obj == null) return resultJson(ok = false, error = err)
        val rawTitle = obj.optString("title", "").trim()
        val title = (if (rawTitle.isNotEmpty()) rawTitle else appContext.getString(R.string.app_name)).take(120)
        val body = obj.optString("body", "").take(512)
        mainHandler.post {
            val notification = NotificationCompat.Builder(appContext, notificationChannelId)
                .setSmallIcon(R.drawable.ic_stat_logicgate)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .build()
            try {
                NotificationManagerCompat.from(appContext).notify(
                    (System.currentTimeMillis() and 0x7FFF_FFFF).toInt(),
                    notification
                )
                LogicLogger.i(
                    appContext,
                    appContext.getString(R.string.log_tag_action),
                    appContext.getString(R.string.log_action_notification_shown, title)
                )
            } catch (e: SecurityException) {
                LogicLogger.e(
                    appContext,
                    appContext.getString(R.string.log_tag_action),
                    appContext.getString(R.string.log_action_notification_blocked),
                    e
                )
            }
        }
        return resultJson(ok = true, extra = mapOf("action" to "show_notification"))
    }

    @JavascriptInterface
    fun actionPlaySound(jsonPayload: String): String {
        val (obj, err) = sanitizeJson(jsonPayload)
        if (obj == null) return resultJson(ok = false, error = err)
        val uriString = obj.optString("uri", "").take(MAX_URL_LENGTH)
        mainHandler.post {
            try {
                val player: MediaPlayer? = if (uriString.isNotBlank()) {
                    MediaPlayer().apply {
                        setAudioAttributes(
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                                .build()
                        )
                        setDataSource(appContext, Uri.parse(uriString))
                        prepare()
                        setOnCompletionListener { it.release() }
                    }
                } else {
                    val defaultUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                    MediaPlayer.create(appContext, defaultUri)?.apply {
                        setOnCompletionListener { it.release() }
                    }
                }
                player?.start()
                LogicLogger.i(
                    appContext,
                    appContext.getString(R.string.log_tag_action),
                    appContext.getString(R.string.log_action_play_sound_requested)
                )
            } catch (e: Exception) {
                LogicLogger.e(
                    appContext,
                    appContext.getString(R.string.log_tag_action),
                    appContext.getString(R.string.log_action_play_sound_failed),
                    e
                )
            }
        }
        return resultJson(ok = true, extra = mapOf("action" to "play_sound"))
    }

    @JavascriptInterface
    fun actionSetBrightness(jsonPayload: String): String {
        val (obj, err) = sanitizeJson(jsonPayload)
        if (obj == null) return resultJson(ok = false, error = err)
        val level = obj.optInt("level", -1)
        if (level !in 0..255) return resultJson(ok = false, error = "brightness_out_of_range")
        mainHandler.post {
            try {
                if (Settings.System.canWrite(appContext)) {
                    Settings.System.putInt(
                        appContext.contentResolver,
                        Settings.System.SCREEN_BRIGHTNESS,
                        level
                    )
                    LogicLogger.i(
                        appContext,
                        appContext.getString(R.string.log_tag_action),
                        appContext.getString(R.string.log_action_brightness_set, level)
                    )
                } else {
                    LogicLogger.w(
                        appContext,
                        appContext.getString(R.string.log_tag_action),
                        appContext.getString(R.string.log_action_brightness_write_settings_missing)
                    )
                }
            } catch (e: Exception) {
                LogicLogger.e(
                    appContext,
                    appContext.getString(R.string.log_tag_action),
                    appContext.getString(R.string.log_action_brightness_failed),
                    e
                )
            }
        }
        return resultJson(ok = true, extra = mapOf("action" to "set_brightness"))
    }

    /**
     * Synchronous HTTP GET for simple requests. Only https URLs; optional host allow-list via [JsonPayload.allowedHost].
     */
    @JavascriptInterface
    fun actionHttpGet(jsonPayload: String): String {
        val (obj, err) = sanitizeJson(jsonPayload)
        if (obj == null) return resultJson(ok = false, error = err)
        val urlRaw = obj.optString("url", "").trim().take(MAX_URL_LENGTH)
        val allowedHost = obj.optString("allowedHost", "").trim()

        val urlParsed = try {
            URL(urlRaw)
        } catch (_: Exception) {
            return resultJson(ok = false, error = "invalid_url")
        }
        if (urlParsed.protocol != "https") {
            return resultJson(ok = false, error = "https_only")
        }
        if (allowedHost.isNotEmpty() && urlParsed.host != allowedHost) {
            return resultJson(ok = false, error = "host_not_allowed")
        }

        return try {
            val response = fetchHttps(urlParsed.toString())
            resultJson(
                ok = true,
                extra = mapOf(
                    "action" to "http_get",
                    "statusCode" to response.first.toString(),
                    "bodyPreview" to response.second.take(4_096)
                )
            )
        } catch (e: Exception) {
            LogicLogger.e(
                appContext,
                appContext.getString(R.string.log_tag_action),
                appContext.getString(R.string.log_action_http_get_failed),
                e
            )
            resultJson(ok = false, error = "http_error")
        }
    }

    private fun fetchHttps(url: String): Pair<Int, String> {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = HTTP_TIMEOUT_MS
            readTimeout = HTTP_TIMEOUT_MS
            requestMethod = "GET"
            setRequestProperty("Accept", "application/json, text/plain, */*")
        }
        conn.connect()
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val text = stream?.use { s ->
            BufferedReader(InputStreamReader(s, StandardCharsets.UTF_8)).readText()
        }.orEmpty()
        conn.disconnect()
        return code to text
    }

    private fun runVibration(durationMs: Long) {
        try {
            when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                    val vm = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                    vm?.defaultVibrator?.vibrate(
                        VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE)
                    )
                }
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.O -> {
                    val v = appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                    v?.vibrate(
                        VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE)
                    )
                }
                else -> {
                    @Suppress("DEPRECATION")
                    val v = appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                    @Suppress("DEPRECATION")
                    v?.vibrate(durationMs)
                }
            }
            LogicLogger.i(
                appContext,
                appContext.getString(R.string.log_tag_action),
                appContext.getString(R.string.log_logicgate_vibrate_ok, durationMs)
            )
        } catch (e: Exception) {
            LogicLogger.e(
                appContext,
                appContext.getString(R.string.log_tag_action),
                appContext.getString(R.string.log_logicgate_vibrate_failed),
                e
            )
        }
    }

    private fun applyTorchMode(enabled: Boolean) {
        try {
            val cm = appContext.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val cameraId = cm.cameraIdList.firstOrNull { id ->
                cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
            if (cameraId == null) {
                LogicLogger.w(
                    appContext,
                    appContext.getString(R.string.log_tag_action),
                    appContext.getString(R.string.log_logicgate_flashlight_no_hardware)
                )
                return
            }
            cm.setTorchMode(cameraId, enabled)
            val msg = if (enabled) {
                appContext.getString(R.string.log_logicgate_flashlight_on)
            } else {
                appContext.getString(R.string.log_logicgate_flashlight_off)
            }
            LogicLogger.i(
                appContext,
                appContext.getString(R.string.log_tag_action),
                msg
            )
        } catch (e: CameraAccessException) {
            LogicLogger.e(
                appContext,
                appContext.getString(R.string.log_tag_action),
                appContext.getString(R.string.log_logicgate_flashlight_failed),
                e
            )
        } catch (e: SecurityException) {
            LogicLogger.e(
                appContext,
                appContext.getString(R.string.log_tag_action),
                appContext.getString(R.string.log_logicgate_flashlight_failed),
                e
            )
        } catch (e: Exception) {
            LogicLogger.e(
                appContext,
                appContext.getString(R.string.log_tag_action),
                appContext.getString(R.string.log_logicgate_flashlight_failed),
                e
            )
        }
    }

    private fun applyMediaVolumePercent(percent: Int) {
        try {
            val am = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            if (max <= 0) return
            val index = (max * (percent / 100f)).roundToInt().coerceIn(0, max)
            am.setStreamVolume(AudioManager.STREAM_MUSIC, index, 0)
            LogicLogger.i(
                appContext,
                appContext.getString(R.string.log_tag_action),
                appContext.getString(R.string.log_logicgate_media_volume_ok, percent)
            )
        } catch (e: Exception) {
            LogicLogger.e(
                appContext,
                appContext.getString(R.string.log_tag_action),
                appContext.getString(R.string.log_logicgate_media_volume_failed),
                e
            )
        }
    }

    private fun readBatteryPercent(): Int {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val bm = appContext.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
            if (bm != null) {
                val cap = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
                if (cap in 0..100) return cap
            }
        }
        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        val status = appContext.registerReceiver(null, filter)
        val level = status?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = status?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        return if (level >= 0 && scale > 0) {
            (level * 100f / scale).roundToInt().coerceIn(0, 100)
        } else {
            0
        }
    }

    private fun resultJson(ok: Boolean, error: String? = null, extra: Map<String, String>? = null): String {
        val o = JSONObject()
        o.put("ok", ok)
        error?.let { o.put("error", it) }
        extra?.forEach { (k, v) -> o.put(k, v) }
        return o.toString()
    }
}
