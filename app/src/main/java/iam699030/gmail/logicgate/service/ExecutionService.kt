package iam699030.gmail.logicgate.service

import android.annotation.SuppressLint
import android.app.Notification
import android.bluetooth.BluetoothDevice
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.UserManager
import android.media.AudioManager
import android.provider.Telephony
import android.util.Base64
import android.view.Gravity
import android.view.WindowManager
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import iam699030.gmail.logicgate.MainActivity
import iam699030.gmail.logicgate.R
import iam699030.gmail.logicgate.bridge.BlocklyBridge
import iam699030.gmail.logicgate.data.LogicGateDatabase
import iam699030.gmail.logicgate.data.ProcessEntity
import iam699030.gmail.logicgate.receiver.TimeAlarmReceiver
import iam699030.gmail.logicgate.trigger.TimeTriggerScheduler
import iam699030.gmail.logicgate.util.DirectBootPrefs
import iam699030.gmail.logicgate.util.LogicLogger
import java.nio.charset.StandardCharsets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

class ExecutionService : Service() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val serviceJob = SupervisorJob()
    private val serviceScope = CoroutineScope(serviceJob + Dispatchers.Default)

    private var engineTriggerReceiver: BroadcastReceiver? = null
    private var systemHatEventReceiver: BroadcastReceiver? = null
    private var smsTriggerReceiver: BroadcastReceiver? = null
    private var userUnlockReceiver: BroadcastReceiver? = null
    private var connectivityManager: ConnectivityManager? = null
    @Suppress("DEPRECATION")
    private var wakeLock: PowerManager.WakeLock? = null
    private var execWebView: WebView? = null
    private var webViewReady = false
    private var webViewInOverlay = false
    private var overlayWindowManager: WindowManager? = null

    /** Room + receivers: only after credential storage is unlocked. */
    private var engineCoreInitialized = false

    /** Waiting for [android.intent.action.USER_UNLOCKED] before opening Room / WebView engine. */
    private var awaitingCredentialUnlock = false

    private var wifiTransportActive = false

    @Volatile
    private var runningSnapshot: List<ProcessEntity> = emptyList()

    @Volatile
    private var foregroundStarted = false

    private var namedTriggerEvalRetryRunnable: Runnable? = null

    private lateinit var database: LogicGateDatabase

    private val resumeTimersKeepAlive = object : Runnable {
        override fun run() {
            execWebView?.resumeTimers()
            if (execWebView != null && foregroundStarted) {
                mainHandler.postDelayed(this, RESUME_TIMERS_INTERVAL_MS)
            }
        }
    }

    private val evalTriggerRunnable = object : Runnable {
        override fun run() {
            if (runningSnapshot.isEmpty()) return
            if (!webViewReady || execWebView == null) {
                mainHandler.postDelayed(this, EVAL_RETRY_MS)
                return
            }
            execWebView?.resumeTimers()
            runCompiledBatch()
        }
    }

    private val wifiNetworkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            val caps = connectivityManager?.getNetworkCapabilities(network) ?: return
            if (!caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) return
            val wasActive = wifiTransportActive
            wifiTransportActive = true
            if (!wasActive) {
                LogicLogger.i(
                    this@ExecutionService,
                    getString(R.string.log_tag_trigger),
                    getString(R.string.log_trigger_wifi_connected)
                )
                dispatchWifiTriggerImmediate()
            }
        }

        override fun onLost(network: Network) {
            if (!anyWifiTransportPresent()) {
                wifiTransportActive = false
            }
        }
    }

    /**
     * Screen, battery, airplane mode, headset, ringer, Bluetooth ACL — each maps to one Blockly hat
     * (`onTriggerScreenOn`, …) and uses the same sandboxed path as power/SMS.
     */
    private inner class SystemHatEventReceiver : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent?) {
            val fn = when (intent?.action) {
                Intent.ACTION_SCREEN_ON -> TRIGGER_FN_SCREEN_ON
                Intent.ACTION_SCREEN_OFF -> TRIGGER_FN_SCREEN_OFF
                Intent.ACTION_BATTERY_LOW -> TRIGGER_FN_BATTERY_LOW
                Intent.ACTION_AIRPLANE_MODE_CHANGED -> TRIGGER_FN_AIRPLANE_MODE
                Intent.ACTION_HEADSET_PLUG -> TRIGGER_FN_HEADSET_PLUG
                AudioManager.RINGER_MODE_CHANGED_ACTION -> TRIGGER_FN_RINGER_MODE
                BluetoothDevice.ACTION_ACL_CONNECTED -> TRIGGER_FN_BLUETOOTH_CONNECT
                else -> null
            } ?: return
            dispatchNamedTriggerForRunningProcesses(fn)
        }
    }

    private inner class EngineTriggerReceiver : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_TIME_TICK -> scheduleBaseCompiledEval()
                Intent.ACTION_POWER_CONNECTED -> {
                    LogicLogger.i(
                        context,
                        context.getString(R.string.log_tag_trigger),
                        context.getString(R.string.log_trigger_charger_connected)
                    )
                    dispatchPowerConnectedTriggerImmediate()
                }
                Intent.ACTION_POWER_DISCONNECTED -> {
                    LogicLogger.i(
                        context,
                        context.getString(R.string.log_tag_trigger),
                        context.getString(R.string.log_trigger_charger_disconnected)
                    )
                }
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    @Suppress("DEPRECATION")
    override fun onCreate() {
        super.onCreate()
        acquireWakeLock()
        awaitingCredentialUnlock = !isUserUnlockedCompat()
        if (awaitingCredentialUnlock) {
            ensureChannel(this)
            return
        }
        initEngineCore()
    }

    private fun isUserUnlockedCompat(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return true
        val um = getSystemService(UserManager::class.java) ?: return true
        return um.isUserUnlocked
    }

    @Suppress("DEPRECATION")
    private fun acquireWakeLock() {
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, WAKE_LOCK_TAG).apply {
            setReferenceCounted(false)
            acquire()
        }
    }

    private fun initEngineCore() {
        if (engineCoreInitialized) return
        engineCoreInitialized = true
        database = LogicGateDatabase.getInstance(this)

        connectivityManager = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        wifiTransportActive = anyWifiTransportPresent()
        val wifiRequest = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .build()
        connectivityManager?.registerNetworkCallback(wifiRequest, wifiNetworkCallback)

        engineTriggerReceiver = EngineTriggerReceiver()
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(engineTriggerReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(engineTriggerReceiver, filter)
        }

        systemHatEventReceiver = SystemHatEventReceiver()
        val hatFilter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_BATTERY_LOW)
            addAction(Intent.ACTION_AIRPLANE_MODE_CHANGED)
            addAction(Intent.ACTION_HEADSET_PLUG)
            addAction(AudioManager.RINGER_MODE_CHANGED_ACTION)
            addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
        }
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(systemHatEventReceiver, hatFilter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                @Suppress("DEPRECATION")
                registerReceiver(systemHatEventReceiver, hatFilter)
            }
        } catch (e: Exception) {
            LogicLogger.w(
                this,
                getString(R.string.log_tag_trigger),
                "System hat receiver not registered: ${e.message}"
            )
        }

        smsTriggerReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent?) {
                if (Telephony.Sms.Intents.SMS_RECEIVED_ACTION != intent?.action) return
                val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
                val preview = messages.joinToString(separator = "|") { it.displayMessageBody ?: "" }
                    .take(200)
                LogicLogger.i(
                    context,
                    context.getString(R.string.log_tag_trigger),
                    context.getString(R.string.log_trigger_sms_preview, preview)
                )
                dispatchSmsTriggerImmediate()
            }
        }
        val smsFilter = IntentFilter(Telephony.Sms.Intents.SMS_RECEIVED_ACTION)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(smsTriggerReceiver, smsFilter, Context.RECEIVER_EXPORTED)
            } else {
                @Suppress("DEPRECATION")
                registerReceiver(smsTriggerReceiver, smsFilter)
            }
        } catch (e: Exception) {
            LogicLogger.w(
                this,
                getString(R.string.log_tag_trigger),
                "SMS trigger receiver not registered: ${e.message}"
            )
        }

        serviceScope.launch {
            database.processDao().observeRunningProcesses().collectLatest { list ->
                runningSnapshot = list
                DirectBootPrefs.setAnyRunning(applicationContext, list.isNotEmpty())
                if (list.isEmpty()) {
                    mainHandler.post {
                        cancelPendingEvalTrigger()
                        destroyExecWebView()
                    }
                    if (foregroundStarted) {
                        mainHandler.post {
                            try {
                                stopForeground(STOP_FOREGROUND_REMOVE)
                            } catch (_: Exception) {
                            }
                            stopSelf()
                        }
                    }
                } else {
                    mainHandler.post {
                        ensureExecutionWebView()
                        if (foregroundStarted) {
                            scheduleBaseCompiledEval()
                        }
                    }
                }
            }
        }
    }

    private fun registerUserUnlockReceiverForEngine() {
        if (userUnlockReceiver != null) return
        userUnlockReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent?) {
                if (Intent.ACTION_USER_UNLOCKED != intent?.action) return
                if (!isUserUnlockedCompat()) return
                mainHandler.post { onCredentialStorageUnlocked() }
            }
        }
        val unlockFilter = IntentFilter(Intent.ACTION_USER_UNLOCKED)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(userUnlockReceiver, unlockFilter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(userUnlockReceiver, unlockFilter)
        }
    }

    private fun unregisterUserUnlockReceiver() {
        userUnlockReceiver?.let {
            try {
                unregisterReceiver(it)
            } catch (_: IllegalArgumentException) {
            }
        }
        userUnlockReceiver = null
    }

    private fun onCredentialStorageUnlocked() {
        if (!awaitingCredentialUnlock) return
        awaitingCredentialUnlock = false
        unregisterUserUnlockReceiver()
        initEngineCore()
        serviceScope.launch(Dispatchers.IO) {
            val count = try {
                database.processDao().countRunning()
            } catch (_: Exception) {
                0
            }
            DirectBootPrefs.setAnyRunning(applicationContext, count > 0)
            mainHandler.post {
                if (count == 0) {
                    try {
                        stopForeground(STOP_FOREGROUND_REMOVE)
                    } catch (_: Exception) {
                    }
                    foregroundStarted = false
                    stopSelf()
                    return@post
                }
                val notification = buildNotification()
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                        startForeground(
                            NOTIFICATION_ID,
                            notification,
                            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                        )
                    } else {
                        startForeground(NOTIFICATION_ID, notification)
                    }
                } catch (_: Exception) {
                }
                foregroundStarted = true
                ensureExecutionWebView()
                scheduleBaseCompiledEval()
            }
        }
    }

    override fun onDestroy() {
        cancelPendingEvalTrigger()
        stopResumeTimersKeepAlive()
        foregroundStarted = false
        mainHandler.post { destroyExecWebView() }
        serviceJob.cancel()
        unregisterUserUnlockReceiver()
        connectivityManager?.let { cm ->
            if (engineCoreInitialized) {
                try {
                    cm.unregisterNetworkCallback(wifiNetworkCallback)
                } catch (_: Exception) {
                }
            }
        }
        connectivityManager = null
        wakeLock?.let { wl ->
            if (wl.isHeld) wl.release()
        }
        wakeLock = null
        engineTriggerReceiver?.let {
            try {
                unregisterReceiver(it)
            } catch (_: IllegalArgumentException) {
            }
        }
        engineTriggerReceiver = null
        systemHatEventReceiver?.let {
            try {
                unregisterReceiver(it)
            } catch (_: IllegalArgumentException) {
            }
        }
        systemHatEventReceiver = null
        smsTriggerReceiver?.let {
            try {
                unregisterReceiver(it)
            } catch (_: IllegalArgumentException) {
            }
        }
        smsTriggerReceiver = null
        super.onDestroy()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                LogicLogger.i(
                    this,
                    getString(R.string.log_tag_execution),
                    getString(R.string.log_execution_stop_requested)
                )
                DirectBootPrefs.setAnyRunning(applicationContext, false)
                awaitingCredentialUnlock = false
                unregisterUserUnlockReceiver()
                if (engineCoreInitialized) {
                    serviceScope.launch(Dispatchers.IO) {
                        database.processDao().clearAllRunning()
                        TimeTriggerScheduler.syncAlarms(applicationContext)
                    }
                }
                mainHandler.post {
                    cancelPendingEvalTrigger()
                    destroyExecWebView()
                    try {
                        stopForeground(STOP_FOREGROUND_REMOVE)
                    } catch (_: Exception) {
                    }
                    stopSelf()
                }
                foregroundStarted = false
                return START_NOT_STICKY
            }
        }

        if (awaitingCredentialUnlock) {
            ensureChannel(this)
            val waiting = buildWaitingForUnlockNotification()
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    startForeground(
                        NOTIFICATION_ID,
                        waiting,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                    )
                } else {
                    startForeground(NOTIFICATION_ID, waiting)
                }
            } catch (_: Exception) {
            }
            registerUserUnlockReceiverForEngine()
            return START_STICKY
        }

        if (!engineCoreInitialized) {
            initEngineCore()
        }

        LogicLogger.i(
            this,
            getString(R.string.log_tag_execution),
            getString(R.string.log_execution_session_started)
        )
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        foregroundStarted = true

        val alarmPid = intent?.getLongExtra(TimeAlarmReceiver.EXTRA_FORWARD_PROCESS_ID, -1L) ?: -1L
        val alarmRepeat = intent?.getBooleanExtra(TimeAlarmReceiver.EXTRA_FORWARD_REPEAT_DAILY, false) ?: false
        if (alarmPid > 0) {
            LogicLogger.i(
                this,
                getString(R.string.log_tag_trigger),
                getString(R.string.log_trigger_time_fired, alarmPid)
            )
            mainHandler.post {
                if (engineCoreInitialized) {
                    dispatchTimeTriggerForSingleProcess(alarmPid)
                }
            }
            if (alarmRepeat) {
                serviceScope.launch(Dispatchers.IO) {
                    TimeTriggerScheduler.rescheduleAfterDailyFire(applicationContext, alarmPid)
                }
            }
        }

        if (runningSnapshot.isNotEmpty()) {
            mainHandler.post {
                ensureExecutionWebView()
                scheduleBaseCompiledEval()
            }
        }

        return START_STICKY
    }

    private fun shouldHostWebViewInOverlay(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.M &&
            android.provider.Settings.canDrawOverlays(this)

    @SuppressLint("SetJavaScriptEnabled")
    private fun ensureExecutionWebView() {
        if (execWebView != null) return
        val wv = WebView(applicationContext)
        wv.settings.javaScriptEnabled = true
        wv.settings.domStorageEnabled = true
        wv.resumeTimers()
        wv.webChromeClient = WebChromeClient()
        wv.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                webViewReady = true
                view?.resumeTimers()
                startResumeTimersKeepAlive()
                if (runningSnapshot.isNotEmpty() && foregroundStarted) {
                    scheduleBaseCompiledEval()
                }
            }
        }
        wv.addJavascriptInterface(
            BlocklyBridge(this, BlocklyBridge.NOTIFICATION_CHANNEL_ACTIONS),
            "LogicGate"
        )
        execWebView = wv
        webViewReady = false

        if (shouldHostWebViewInOverlay()) {
            try {
                attachWebViewOverlay(wv)
                webViewInOverlay = true
            } catch (e: Exception) {
                LogicLogger.w(
                    this,
                    getString(R.string.log_tag_execution),
                    "WebView overlay attach failed: ${e.message}"
                )
                webViewInOverlay = false
            }
        }

        wv.loadUrl("file:///android_asset/execution_runner.html")
    }

    private fun attachWebViewOverlay(wv: WebView) {
        overlayWindowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val sizePx = (resources.displayMetrics.density).toInt().coerceIn(1, 4)
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
        val params = WindowManager.LayoutParams(
            sizePx,
            sizePx,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 0
            y = 0
        }
        overlayWindowManager?.addView(wv, params)
    }

    private fun detachWebViewOverlay(wv: WebView) {
        try {
            overlayWindowManager?.removeView(wv)
        } catch (_: Exception) {
        }
        overlayWindowManager = null
        webViewInOverlay = false
    }

    private fun startResumeTimersKeepAlive() {
        mainHandler.removeCallbacks(resumeTimersKeepAlive)
        mainHandler.post(resumeTimersKeepAlive)
    }

    private fun stopResumeTimersKeepAlive() {
        mainHandler.removeCallbacks(resumeTimersKeepAlive)
    }

    private fun destroyExecWebView() {
        webViewReady = false
        stopResumeTimersKeepAlive()
        execWebView?.apply {
            removeJavascriptInterface("LogicGate")
            if (webViewInOverlay) {
                detachWebViewOverlay(this)
            }
            destroy()
        }
        execWebView = null
    }

    private fun scheduleBaseCompiledEval() {
        if (runningSnapshot.isEmpty()) return
        mainHandler.removeCallbacks(evalTriggerRunnable)
        mainHandler.post(evalTriggerRunnable)
    }

    private fun anyWifiTransportPresent(): Boolean {
        val cm = connectivityManager ?: return false
        for (network in cm.allNetworks) {
            val caps = cm.getNetworkCapabilities(network) ?: continue
            if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) return true
        }
        return false
    }

    private fun dispatchPowerConnectedTriggerImmediate() {
        dispatchNamedTriggerForRunningProcesses(TRIGGER_FN_POWER_CONNECTED)
    }

    private fun dispatchWifiTriggerImmediate() {
        dispatchNamedTriggerForRunningProcesses(TRIGGER_FN_WIFI)
    }

    private fun dispatchNamedTriggerForRunningProcesses(jsFunctionName: String) {
        if (!engineCoreInitialized) return
        serviceScope.launch(Dispatchers.IO) {
            val processes = try {
                database.processDao().getRunningProcessesSync().filter { it.compiledJs.isNotBlank() }
            } catch (_: Exception) {
                emptyList()
            }
            if (processes.isEmpty()) return@launch
            mainHandler.post {
                ensureExecutionWebView()
                runNamedTriggerEvalWhenReady(processes, jsFunctionName)
            }
        }
    }

    private fun dispatchSmsTriggerImmediate() {
        dispatchNamedTriggerForRunningProcesses(TRIGGER_FN_SMS)
    }

    private fun dispatchTimeTriggerForSingleProcess(processId: Long) {
        if (!engineCoreInitialized) return
        serviceScope.launch(Dispatchers.IO) {
            val p = try {
                database.processDao().getById(processId)
            } catch (_: Exception) {
                null
            }
            if (p == null || !p.isRunning || p.compiledJs.isBlank()) return@launch
            mainHandler.post {
                ensureExecutionWebView()
                runNamedTriggerEvalWhenReady(listOf(p), TRIGGER_FN_TIME)
            }
        }
    }

    private fun runNamedTriggerEvalWhenReady(
        processes: List<ProcessEntity>,
        jsFunctionName: String,
        attempt: Int = 0
    ) {
        namedTriggerEvalRetryRunnable?.let { mainHandler.removeCallbacks(it) }
        val wv = execWebView
        if (wv == null || !webViewReady) {
            if (attempt > 80) return
            ensureExecutionWebView()
            val retry = Runnable { runNamedTriggerEvalWhenReady(processes, jsFunctionName, attempt + 1) }
            namedTriggerEvalRetryRunnable = retry
            mainHandler.postDelayed(retry, EVAL_RETRY_MS)
            return
        }
        namedTriggerEvalRetryRunnable = null
        wv.resumeTimers()
        val fnQuoted = JSONObject.quote(jsFunctionName)
        for (p in processes) {
            val b64 = Base64.encodeToString(
                p.compiledJs.toByteArray(StandardCharsets.UTF_8),
                Base64.NO_WRAP
            )
            val b64Quoted = JSONObject.quote(b64)
            wv.evaluateJavascript("__logicGateRunNamedTrigger($b64Quoted, $fnQuoted)", null)
        }
    }

    private fun cancelPendingEvalTrigger() {
        mainHandler.removeCallbacks(evalTriggerRunnable)
        namedTriggerEvalRetryRunnable?.let { mainHandler.removeCallbacks(it) }
        namedTriggerEvalRetryRunnable = null
    }

    private fun runCompiledBatch() {
        val wv = execWebView ?: return
        wv.resumeTimers()
        val list = runningSnapshot.filter { it.compiledJs.isNotBlank() }
        if (list.isEmpty()) return
        val arr = JSONArray()
        for (p in list) {
            val b64 = Base64.encodeToString(
                p.compiledJs.toByteArray(StandardCharsets.UTF_8),
                Base64.NO_WRAP
            )
            arr.put(
                JSONObject()
                    .put("id", p.id)
                    .put("b64", b64)
            )
        }
        val jsArg = JSONObject.quote(arr.toString())
        wv.evaluateJavascript("__logicGateExecBatch($jsArg)") { result ->
            if (result != null && result != "null" && !result.contains("\"ok\":true")) {
                LogicLogger.w(
                    this,
                    getString(R.string.log_tag_execution),
                    getString(R.string.log_execution_script_batch_failed, result.take(400))
                )
            }
        }
    }

    private fun buildWaitingForUnlockNotification(): Notification {
        val open = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.execution_notification_waiting_title))
            .setContentText(getString(R.string.execution_notification_waiting_text))
            .setSmallIcon(R.drawable.ic_stat_logicgate)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(open)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
    }

    private fun buildNotification(): Notification {
        val open = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stop = PendingIntent.getService(
            this,
            1,
            Intent(this, ExecutionService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.execution_notification_title))
            .setContentText(getString(R.string.execution_notification_text))
            .setSmallIcon(R.drawable.ic_stat_logicgate)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(open)
            .addAction(0, getString(R.string.execution_notification_stop), stop)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
    }

    companion object {
        const val CHANNEL_ID = "logicgate_execution"
        private const val NOTIFICATION_ID = 1001
        private const val ACTION_STOP = "iam699030.gmail.logicgate.action.STOP_EXECUTION"
        private const val EVAL_RETRY_MS = 400L
        private const val RESUME_TIMERS_INTERVAL_MS = 15_000L
        private const val WAKE_LOCK_TAG = "LogicGate::EngineLock"

        private const val TRIGGER_FN_SMS = "onTriggerSms"
        private const val TRIGGER_FN_POWER_CONNECTED = "onTriggerPowerConnected"
        private const val TRIGGER_FN_WIFI = "onTriggerWifi"
        /** Must match Blockly `trigger_time_reached` generator. */
        private const val TRIGGER_FN_TIME = "onTriggerTime"

        private const val TRIGGER_FN_SCREEN_ON = "onTriggerScreenOn"
        private const val TRIGGER_FN_SCREEN_OFF = "onTriggerScreenOff"
        private const val TRIGGER_FN_BATTERY_LOW = "onTriggerBatteryLow"
        private const val TRIGGER_FN_AIRPLANE_MODE = "onTriggerAirplaneMode"
        private const val TRIGGER_FN_HEADSET_PLUG = "onTriggerHeadsetPlug"
        private const val TRIGGER_FN_RINGER_MODE = "onTriggerRingerMode"
        private const val TRIGGER_FN_BLUETOOTH_CONNECT = "onTriggerBluetoothConnect"

        fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val mgr = context.getSystemService(NotificationManager::class.java) ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.notification_channel_execution_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = context.getString(R.string.notification_channel_execution_description)
                setShowBadge(false)
            }
            mgr.createNotificationChannel(channel)
        }

        fun start(context: Context) {
            ensureChannel(context)
            ContextCompat.startForegroundService(
                context,
                Intent(context, ExecutionService::class.java)
            )
        }
    }
}
