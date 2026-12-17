package com.example.system

import android.app.ActivityManager
import android.app.NotificationManager
import android.app.admin.DevicePolicyManager
import android.bluetooth.BluetoothManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.location.LocationManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.net.wifi.WifiManager
import android.nfc.NfcAdapter
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.os.StatFs
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.MediaStore
import android.provider.Settings
import android.view.KeyEvent
import androidx.compose.runtime.Immutable
import com.example.grammar.CameraActionFacet
import com.example.grammar.ConnectivityFacet
import com.example.grammar.MediaActionFacet
import com.example.grammar.VolumeActionFacet
import com.example.grammar.VolumeChannelFacet
import com.example.grammar.WebKindFacet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.Locale

@Immutable
data class DeviceTelemetry(
    val batteryPercent: Int,
    val isCharging: Boolean,
    val batteryTempC: Float,
    val freeStorageGb: Double,
    val totalStorageGb: Double,
    val availRamGb: Double,
    val totalRamGb: Double,
    val networkLabel: String,
    val mediaVolumePercent: Int,
    val ringerLabel: String,
    val isTorchOn: Boolean
) {
    fun toSummaryText(): String {
        val charge = if (isCharging) "Şarjda" else "Pilde"
        return buildString {
            appendLine("Pil: %$batteryPercent ($charge, ${String.format(Locale.US, "%.1f", batteryTempC)}°C)")
            appendLine("Depolama: ${String.format(Locale.US, "%.1f", freeStorageGb)} / ${String.format(Locale.US, "%.1f", totalStorageGb)} GB boş")
            appendLine("RAM: ${String.format(Locale.US, "%.1f", availRamGb)} / ${String.format(Locale.US, "%.1f", totalRamGb)} GB uygun")
            appendLine("Ağ: $networkLabel · Ses: %$mediaVolumePercent ($ringerLabel)")
        }.trim()
    }
}

class HardwareSystemBridge(private val context: Context) {

    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val clipboardManager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager

    @Volatile
    private var torchEnabled: Boolean = false

    @Volatile
    private var cachedTelemetry: DeviceTelemetry? = null

    @Volatile
    private var cachedTelemetryAtMs: Long = 0L

    private val telemetryTtlMs = 15_000L

    private val backTorchCameraId: String? by lazy {
        runCatching {
            cameraManager?.cameraIdList?.firstOrNull { id ->
                val chars = cameraManager.getCameraCharacteristics(id)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val facing = chars.get(CameraCharacteristics.LENS_FACING)
                hasFlash && facing == CameraCharacteristics.LENS_FACING_BACK
            } ?: cameraManager?.cameraIdList?.firstOrNull { id ->
                cameraManager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        }.getOrNull()
    }

    fun isTorchOn(): Boolean = torchEnabled

    fun setTorch(enable: Boolean): Result<Boolean> {
        val camId = backTorchCameraId ?: return Result.failure(IllegalStateException("Bu cihazda flaş donanımı bulunamadı"))
        return runCatching {
            cameraManager?.setTorchMode(camId, enable)
            torchEnabled = enable
            enable
        }
    }

    fun toggleTorch(): Result<Boolean> = setTorch(!torchEnabled)

    fun isLockAdminActive(): Boolean = runCatching {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
        dpm?.isAdminActive(ZarDeviceAdminReceiver.componentName(context)) == true
    }.getOrDefault(false)

    fun lockScreenNow(): Result<Unit> {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
            ?: return Result.failure(IllegalStateException("Cihaz yöneticisi servisi erişilemiyor"))
        if (!dpm.isAdminActive(ZarDeviceAdminReceiver.componentName(context))) {
            return Result.failure(SecurityException("Ekran kilidi yetkisi etkin değil"))
        }
        return runCatching { dpm.lockNow() }
    }

    /**
     * Expands the Android system Notification Shade via StatusBarManager (backed by EXPAND_STATUS_BAR).
     * Falls back gracefully to Android's Notification History settings if OEM blocks reflection.
     */
    @Suppress("PrivateApi", "DiscouragedPrivateApi", "WrongConstant")
    fun expandNotificationShade(): Result<Boolean> {
        val reflected = runCatching {
            val service = context.getSystemService("statusbar")
                ?: error("StatusBar servisi bulunamadı")
            val clazz = Class.forName("android.app.StatusBarManager")
            val method = clazz.getMethod("expandNotificationsPanel")
            method.invoke(service)
            true
        }
        if (reflected.isSuccess) return reflected
        return runCatching {
            val fallback = Intent("android.settings.NOTIFICATION_HISTORY").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(fallback)
            false
        }
    }

    /**
     * Expands the Android Quick Settings panel via StatusBarManager (backed by EXPAND_STATUS_BAR).
     */
    @Suppress("PrivateApi", "DiscouragedPrivateApi", "WrongConstant")
    fun expandQuickSettingsPanel(): Result<Boolean> {
        val reflected = runCatching {
            val service = context.getSystemService("statusbar")
                ?: error("StatusBar servisi bulunamadı")
            val clazz = Class.forName("android.app.StatusBarManager")
            val method = clazz.getMethod("expandSettingsPanel")
            method.invoke(service)
            true
        }
        if (reflected.isSuccess) return reflected
        return runCatching {
            val fallback = Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(fallback)
            false
        }
    }

    fun isWifiEnabled(): Boolean = runCatching {
        val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        wm?.isWifiEnabled == true
    }.getOrDefault(false)

    fun isBluetoothEnabled(): Boolean = runCatching {
        val bm = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        bm?.adapter?.isEnabled == true
    }.getOrDefault(false)

    fun isLocationEnabled(): Boolean = runCatching {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            lm.isLocationEnabled
        } else {
            @Suppress("DEPRECATION")
            Settings.Secure.getInt(context.contentResolver, Settings.Secure.LOCATION_MODE, 0) !=
                Settings.Secure.LOCATION_MODE_OFF
        }
    }.getOrDefault(false)

    fun isNfcEnabled(): Boolean = runCatching {
        NfcAdapter.getDefaultAdapter(context)?.isEnabled == true
    }.getOrDefault(false)

    fun isAirplaneModeEnabled(): Boolean = runCatching {
        Settings.Global.getInt(context.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) != 0
    }.getOrDefault(false)

    fun isBatterySaverEnabled(): Boolean = runCatching {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        pm?.isPowerSaveMode == true
    }.getOrDefault(false)

    fun isDndEnabled(): Boolean = runCatching {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        val filter = nm?.currentInterruptionFilter ?: NotificationManager.INTERRUPTION_FILTER_ALL
        filter != NotificationManager.INTERRUPTION_FILTER_ALL && filter != NotificationManager.INTERRUPTION_FILTER_UNKNOWN
    }.getOrDefault(false)

    fun setDndEnabled(enable: Boolean): Result<Boolean> {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return Result.failure(IllegalStateException("Bildirim yöneticisi erişilemiyor"))
        if (!nm.isNotificationPolicyAccessGranted) {
            return Result.failure(SecurityException("Rahatsız Etme izni gerekli"))
        }
        return runCatching {
            nm.setInterruptionFilter(
                if (enable) NotificationManager.INTERRUPTION_FILTER_PRIORITY
                else NotificationManager.INTERRUPTION_FILTER_ALL
            )
            enable
        }
    }

    fun isRingerMutedOrVibrate(): Boolean {
        val mode = audioManager?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL
        return mode != AudioManager.RINGER_MODE_NORMAL
    }

    fun setRingerMutedOrVibrate(mute: Boolean): Result<String> {
        val am = audioManager ?: return Result.failure(IllegalStateException("Ses yöneticisi erişilemiyor"))
        return runCatching {
            if (mute) {
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                if (nm?.isNotificationPolicyAccessGranted == true) {
                    am.ringerMode = AudioManager.RINGER_MODE_SILENT
                    "Zil sesi sessize alındı"
                } else {
                    am.ringerMode = AudioManager.RINGER_MODE_VIBRATE
                    "Zil sesi titreşime alındı"
                }
            } else {
                am.ringerMode = AudioManager.RINGER_MODE_NORMAL
                "Zil sesi normal moda alındı"
            }
        }
    }

    fun isMediaMuted(): Boolean {
        val am = audioManager ?: return false
        return am.isStreamMute(AudioManager.STREAM_MUSIC) || getStreamPercent(AudioManager.STREAM_MUSIC) == 0
    }

    fun setMediaMuted(mute: Boolean): Result<Boolean> {
        val am = audioManager ?: return Result.failure(IllegalStateException("Ses yöneticisi erişilemiyor"))
        return runCatching {
            if (mute) {
                am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_MUTE, AudioManager.FLAG_SHOW_UI)
                true
            } else {
                am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_UNMUTE, AudioManager.FLAG_SHOW_UI)
                if (getStreamPercent(AudioManager.STREAM_MUSIC) == 0) {
                    val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                    am.setStreamVolume(AudioManager.STREAM_MUSIC, (max * 0.4).toInt().coerceAtLeast(1), AudioManager.FLAG_SHOW_UI)
                }
                false
            }
        }
    }

    fun isAutoRotateEnabled(): Boolean = runCatching {
        Settings.System.getInt(context.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0) == 1
    }.getOrDefault(false)

    fun setAutoRotateEnabled(enable: Boolean): Result<Boolean> {
        if (!Settings.System.canWrite(context)) {
            return Result.failure(SecurityException("Sistem ayarlarını değiştirme izni gerekli"))
        }
        return runCatching {
            Settings.System.putInt(
                context.contentResolver,
                Settings.System.ACCELEROMETER_ROTATION,
                if (enable) 1 else 0
            )
            enable
        }
    }

    fun isAutoBrightnessEnabled(): Boolean = runCatching {
        Settings.System.getInt(
            context.contentResolver,
            Settings.System.SCREEN_BRIGHTNESS_MODE,
            Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
        ) == Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
    }.getOrDefault(false)

    fun setAutoBrightnessEnabled(enable: Boolean): Result<Boolean> {
        if (!Settings.System.canWrite(context)) {
            return Result.failure(SecurityException("Sistem ayarlarını değiştirme izni gerekli"))
        }
        return runCatching {
            Settings.System.putInt(
                context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                if (enable) Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
                else Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
            )
            enable
        }
    }

    fun readHardwareToggleStates(
        darkThemeOn: Boolean,
        doubleTapLockEnabled: Boolean
    ): Map<HardwareToggleId, Boolean> = mapOf(
        HardwareToggleId.TORCH to torchEnabled,
        HardwareToggleId.WIFI to isWifiEnabled(),
        HardwareToggleId.BLUETOOTH to isBluetoothEnabled(),
        HardwareToggleId.LOCATION to isLocationEnabled(),
        HardwareToggleId.NFC to isNfcEnabled(),
        HardwareToggleId.AIRPLANE to isAirplaneModeEnabled(),
        HardwareToggleId.BATTERY_SAVER to isBatterySaverEnabled(),
        HardwareToggleId.DND to isDndEnabled(),
        HardwareToggleId.RINGER_SILENT to isRingerMutedOrVibrate(),
        HardwareToggleId.MEDIA_MUTE to isMediaMuted(),
        HardwareToggleId.AUTO_ROTATE to isAutoRotateEnabled(),
        HardwareToggleId.AUTO_BRIGHTNESS to isAutoBrightnessEnabled(),
        HardwareToggleId.DARK_THEME to darkThemeOn,
        HardwareToggleId.DOUBLE_TAP_LOCK to (doubleTapLockEnabled && isLockAdminActive())
    )

    fun buildHardwareToggleCatalog(
        states: Map<HardwareToggleId, Boolean>,
        hasWriteSettings: Boolean,
        hasDndPolicy: Boolean,
        hasLockAdmin: Boolean
    ): List<HardwareToggleItem> {
        fun onOff(id: HardwareToggleId): Boolean = states[id] == true
        return listOf(
            HardwareToggleItem(
                id = HardwareToggleId.TORCH,
                title = "El Feneri",
                subtitle = if (onOff(HardwareToggleId.TORCH)) "Açık · Anında kapat" else "Kapalı · Anında aç",
                commandHint = ".fl",
                isOn = onOff(HardwareToggleId.TORCH),
                canToggleDirectly = true,
                statusLabel = if (onOff(HardwareToggleId.TORCH)) "Açık" else "Kapalı",
                keywords = "fener el feneri flas flash torch light isik"
            ),
            HardwareToggleItem(
                id = HardwareToggleId.WIFI,
                title = "Wi-Fi",
                subtitle = if (onOff(HardwareToggleId.WIFI)) "Açık · Paneli aç" else "Kapalı · Paneli aç",
                commandHint = ".b.wifi",
                isOn = onOff(HardwareToggleId.WIFI),
                canToggleDirectly = false,
                statusLabel = if (onOff(HardwareToggleId.WIFI)) "Açık" else "Kapalı",
                keywords = "wifi wi-fi kablosuz internet ag"
            ),
            HardwareToggleItem(
                id = HardwareToggleId.BLUETOOTH,
                title = "Bluetooth",
                subtitle = if (onOff(HardwareToggleId.BLUETOOTH)) "Açık · Ayarlara git" else "Kapalı · Ayarlara git",
                commandHint = ".b.bt",
                isOn = onOff(HardwareToggleId.BLUETOOTH),
                canToggleDirectly = false,
                statusLabel = if (onOff(HardwareToggleId.BLUETOOTH)) "Açık" else "Kapalı",
                keywords = "bluetooth bt kulaklik kablosuz"
            ),
            HardwareToggleItem(
                id = HardwareToggleId.DND,
                title = "Rahatsız Etme (DND)",
                subtitle = if (hasDndPolicy) {
                    if (onOff(HardwareToggleId.DND)) "Aktif · Anında kapat" else "Kapalı · Anında aç"
                } else "İzin verip anında aç/kapat",
                commandHint = ".b.dnd",
                isOn = onOff(HardwareToggleId.DND),
                canToggleDirectly = hasDndPolicy,
                statusLabel = if (onOff(HardwareToggleId.DND)) "Açık" else "Kapalı",
                keywords = "dnd rahatsiz etme sessiz odak"
            ),
            HardwareToggleItem(
                id = HardwareToggleId.RINGER_SILENT,
                title = "Sessiz / Titreşim",
                subtitle = if (onOff(HardwareToggleId.RINGER_SILENT)) "Sessiz/Titreşimde · Normale al" else "Normal · Sessize/titreşime al",
                commandHint = ".s.zil.sessiz",
                isOn = onOff(HardwareToggleId.RINGER_SILENT),
                canToggleDirectly = true,
                statusLabel = if (onOff(HardwareToggleId.RINGER_SILENT)) "Sessiz" else "Normal",
                keywords = "sessiz titresim zil sesi mute silent vibrate"
            ),
            HardwareToggleItem(
                id = HardwareToggleId.MEDIA_MUTE,
                title = "Medya Sesi Kapat",
                subtitle = if (onOff(HardwareToggleId.MEDIA_MUTE)) "Medya kapalı · Sesi aç" else "Medya açık (%${getStreamPercent(AudioManager.STREAM_MUSIC)}) · Sustur",
                commandHint = ".s.medya.0",
                isOn = onOff(HardwareToggleId.MEDIA_MUTE),
                canToggleDirectly = true,
                statusLabel = if (onOff(HardwareToggleId.MEDIA_MUTE)) "Kapalı" else "Açık",
                keywords = "medya sesi sustur mute ses kapat volume"
            ),
            HardwareToggleItem(
                id = HardwareToggleId.AUTO_ROTATE,
                title = "Otomatik Döndürme",
                subtitle = if (hasWriteSettings) {
                    if (onOff(HardwareToggleId.AUTO_ROTATE)) "Açık · Anında kilitle" else "Kilitli · Anında aç"
                } else "Sistem ayarı izniyle anında aç/kapat",
                commandHint = ".b.ekran",
                isOn = onOff(HardwareToggleId.AUTO_ROTATE),
                canToggleDirectly = hasWriteSettings,
                statusLabel = if (onOff(HardwareToggleId.AUTO_ROTATE)) "Açık" else "Kilitli",
                keywords = "otomatik dondurme ekran dondur rotate rotation"
            ),
            HardwareToggleItem(
                id = HardwareToggleId.AUTO_BRIGHTNESS,
                title = "Otomatik Parlaklık",
                subtitle = if (hasWriteSettings) {
                    if (onOff(HardwareToggleId.AUTO_BRIGHTNESS)) "Otomatik · Manuele al" else "Manuel · Otomatiğe al"
                } else "Sistem ayarı izniyle anında aç/kapat",
                commandHint = ".b.ekran",
                isOn = onOff(HardwareToggleId.AUTO_BRIGHTNESS),
                canToggleDirectly = hasWriteSettings,
                statusLabel = if (onOff(HardwareToggleId.AUTO_BRIGHTNESS)) "Otomatik" else "Manuel",
                keywords = "otomatik parlaklik isik ekran brightness adaptive"
            ),
            HardwareToggleItem(
                id = HardwareToggleId.LOCATION,
                title = "Konum (GPS)",
                subtitle = if (onOff(HardwareToggleId.LOCATION)) "Açık · Ayarlara git" else "Kapalı · Ayarlara git",
                commandHint = ".b.konum",
                isOn = onOff(HardwareToggleId.LOCATION),
                canToggleDirectly = false,
                statusLabel = if (onOff(HardwareToggleId.LOCATION)) "Açık" else "Kapalı",
                keywords = "konum gps location yer"
            ),
            HardwareToggleItem(
                id = HardwareToggleId.NFC,
                title = "NFC",
                subtitle = if (onOff(HardwareToggleId.NFC)) "Açık · Paneli aç" else "Kapalı · Paneli aç",
                commandHint = ".b.nfc",
                isOn = onOff(HardwareToggleId.NFC),
                canToggleDirectly = false,
                statusLabel = if (onOff(HardwareToggleId.NFC)) "Açık" else "Kapalı",
                keywords = "nfc temassiz odeme"
            ),
            HardwareToggleItem(
                id = HardwareToggleId.AIRPLANE,
                title = "Uçak Modu",
                subtitle = if (onOff(HardwareToggleId.AIRPLANE)) "Açık · Ayarlara git" else "Kapalı · Ayarlara git",
                commandHint = ".b.uçak",
                isOn = onOff(HardwareToggleId.AIRPLANE),
                canToggleDirectly = false,
                statusLabel = if (onOff(HardwareToggleId.AIRPLANE)) "Açık" else "Kapalı",
                keywords = "ucak modu airplane flight"
            ),
            HardwareToggleItem(
                id = HardwareToggleId.BATTERY_SAVER,
                title = "Pil Tasarrufu",
                subtitle = if (onOff(HardwareToggleId.BATTERY_SAVER)) "Açık · Ayarlara git" else "Kapalı · Ayarlara git",
                commandHint = ".b.tasarruf",
                isOn = onOff(HardwareToggleId.BATTERY_SAVER),
                canToggleDirectly = false,
                statusLabel = if (onOff(HardwareToggleId.BATTERY_SAVER)) "Açık" else "Kapalı",
                keywords = "pil tasarrufu battery saver guc"
            ),
            HardwareToggleItem(
                id = HardwareToggleId.DARK_THEME,
                title = "Koyu Tema",
                subtitle = if (onOff(HardwareToggleId.DARK_THEME)) "Koyu mod aktif · Aydınlığa geç" else "Aydınlık mod · Koyu moda geç",
                commandHint = ".k.koyu",
                isOn = onOff(HardwareToggleId.DARK_THEME),
                canToggleDirectly = true,
                statusLabel = if (onOff(HardwareToggleId.DARK_THEME)) "Koyu" else "Aydınlık",
                keywords = "koyu tema dark mode gece aydinlik"
            ),
            HardwareToggleItem(
                id = HardwareToggleId.DOUBLE_TAP_LOCK,
                title = "Çift Dokunuşla Ekran Kilidi",
                subtitle = if (hasLockAdmin) {
                    if (onOff(HardwareToggleId.DOUBLE_TAP_LOCK)) "Aktif · Boş alana çift dokun" else "Kapalı · Etkinleştir"
                } else "Cihaz yöneticisi izniyle aktif et",
                commandHint = ".kilit",
                isOn = onOff(HardwareToggleId.DOUBLE_TAP_LOCK),
                canToggleDirectly = hasLockAdmin,
                statusLabel = if (onOff(HardwareToggleId.DOUBLE_TAP_LOCK)) "Aktif" else "Kapalı",
                keywords = "kilit ekran kilidi lock lockscreen cift dokunus double tap"
            )
        )
    }

    fun setVolume(
        channel: VolumeChannelFacet?,
        levelPercent: Int?,
        action: VolumeActionFacet?
    ): Result<String> {
        if (action == VolumeActionFacet.PANEL) {
            val panelIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                Intent(Settings.Panel.ACTION_VOLUME)
            } else {
                Intent(Settings.ACTION_SOUND_SETTINGS)
            }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            return runCatching {
                context.startActivity(panelIntent)
                "Ses paneli açıldı"
            }
        }

        val am = audioManager ?: return Result.failure(IllegalStateException("Ses yöneticisi erişilemiyor"))
        val resolvedChannel = channel ?: VolumeChannelFacet.MEDIA
        val stream = when (resolvedChannel) {
            VolumeChannelFacet.MEDIA -> AudioManager.STREAM_MUSIC
            VolumeChannelFacet.RING -> AudioManager.STREAM_RING
            VolumeChannelFacet.ALARM -> AudioManager.STREAM_ALARM
            VolumeChannelFacet.CALL -> AudioManager.STREAM_VOICE_CALL
            VolumeChannelFacet.NOTIFICATION -> AudioManager.STREAM_NOTIFICATION
            VolumeChannelFacet.SYSTEM -> AudioManager.STREAM_SYSTEM
        }

        return runCatching {
            val effectivePercent = when (action) {
                VolumeActionFacet.MAX -> 100
                VolumeActionFacet.MIN -> 15
                VolumeActionFacet.HALF -> 50
                else -> levelPercent
            }

            when {
                action == VolumeActionFacet.SILENT -> {
                    if (resolvedChannel == VolumeChannelFacet.MEDIA) {
                        am.setStreamVolume(stream, 0, AudioManager.FLAG_SHOW_UI)
                        "Medya sesi kapatıldı (%0)"
                    } else {
                        runCatching {
                            am.ringerMode = AudioManager.RINGER_MODE_SILENT
                            "Zil profili sessize alındı"
                        }.getOrElse {
                            am.setStreamVolume(stream, 0, AudioManager.FLAG_SHOW_UI)
                            "${resolvedChannel.label} sesi kısıldı"
                        }
                    }
                }
                action == VolumeActionFacet.VIBRATE -> {
                    am.ringerMode = AudioManager.RINGER_MODE_VIBRATE
                    "Zil profili titreşime alındı"
                }
                action == VolumeActionFacet.NORMAL -> {
                    am.ringerMode = AudioManager.RINGER_MODE_NORMAL
                    "Zil profili normal moda alındı"
                }
                action == VolumeActionFacet.UP -> {
                    am.adjustStreamVolume(stream, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
                    "${resolvedChannel.label} sesi artırıldı (%${getStreamPercent(stream)})"
                }
                action == VolumeActionFacet.DOWN -> {
                    am.adjustStreamVolume(stream, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
                    "${resolvedChannel.label} sesi azaltıldı (%${getStreamPercent(stream)})"
                }
                effectivePercent != null -> {
                    val clamped = effectivePercent.coerceIn(0, 100)
                    val max = am.getStreamMaxVolume(stream).coerceAtLeast(1)
                    val target = ((clamped / 100.0) * max).toInt()
                    am.setStreamVolume(stream, target, AudioManager.FLAG_SHOW_UI)
                    "${resolvedChannel.label} sesi %$clamped olarak ayarlandı"
                }
                else -> {
                    "${resolvedChannel.label} sesi şu an %${getStreamPercent(stream)}"
                }
            }
        }
    }

    fun getStreamPercent(stream: Int = AudioManager.STREAM_MUSIC): Int {
        val am = audioManager ?: return 0
        val max = am.getStreamMaxVolume(stream).coerceAtLeast(1)
        val cur = am.getStreamVolume(stream)
        return ((cur.toDouble() / max) * 100).toInt()
    }

    fun dispatchMedia(action: MediaActionFacet): Boolean {
        val am = audioManager ?: return false
        val keyCode = when (action) {
            MediaActionFacet.PLAY -> KeyEvent.KEYCODE_MEDIA_PLAY
            MediaActionFacet.PAUSE -> KeyEvent.KEYCODE_MEDIA_PAUSE
            MediaActionFacet.TOGGLE -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
            MediaActionFacet.NEXT -> KeyEvent.KEYCODE_MEDIA_NEXT
            MediaActionFacet.PREV -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
            MediaActionFacet.STOP -> KeyEvent.KEYCODE_MEDIA_STOP
            MediaActionFacet.FAST_FORWARD -> KeyEvent.KEYCODE_MEDIA_FAST_FORWARD
            MediaActionFacet.REWIND -> KeyEvent.KEYCODE_MEDIA_REWIND
        }
        return runCatching {
            am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
            am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
            true
        }.getOrDefault(false)
    }

    fun launchCamera(action: CameraActionFacet?): Result<String> {
        val intent = when (action) {
            CameraActionFacet.VIDEO -> Intent(MediaStore.INTENT_ACTION_VIDEO_CAMERA)
            CameraActionFacet.SELFIE -> Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).apply {
                putExtra("android.intent.extras.CAMERA_FACING", 1)
                putExtra("android.intent.extras.LENS_FACING_FRONT", 1)
                putExtra("android.intent.extra.USE_FRONT_CAMERA", true)
            }
            CameraActionFacet.VOICE -> Intent(MediaStore.Audio.Media.RECORD_SOUND_ACTION)
            CameraActionFacet.PHOTO, null -> Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
        }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        return runCatching {
            context.startActivity(intent)
            "${(action ?: CameraActionFacet.PHOTO).label} açıldı"
        }
    }

    fun buildConnectivityIntent(target: ConnectivityFacet): Intent {
        return when (target) {
            ConnectivityFacet.WIFI -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                Intent(Settings.Panel.ACTION_WIFI)
            } else Intent(Settings.ACTION_WIFI_SETTINGS)
            ConnectivityFacet.INTERNET -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)
            } else Intent(Settings.ACTION_WIRELESS_SETTINGS)
            ConnectivityFacet.BLUETOOTH -> Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
            ConnectivityFacet.AIRPLANE -> Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS)
            ConnectivityFacet.LOCATION -> Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
            ConnectivityFacet.HOTSPOT -> Intent(Settings.ACTION_WIRELESS_SETTINGS)
            ConnectivityFacet.NFC -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                Intent(Settings.Panel.ACTION_NFC)
            } else Intent(Settings.ACTION_NFC_SETTINGS)
            ConnectivityFacet.VPN -> Intent(Settings.ACTION_VPN_SETTINGS)
            ConnectivityFacet.MOBILE_DATA -> Intent(Settings.ACTION_DATA_ROAMING_SETTINGS)
            ConnectivityFacet.SIM -> Intent(Settings.ACTION_NETWORK_OPERATOR_SETTINGS)
            ConnectivityFacet.DISPLAY -> Intent(Settings.ACTION_DISPLAY_SETTINGS)
            ConnectivityFacet.SOUND -> Intent(Settings.ACTION_SOUND_SETTINGS)
            ConnectivityFacet.BATTERY -> Intent(Intent.ACTION_POWER_USAGE_SUMMARY)
            ConnectivityFacet.BATTERY_SAVER -> Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS)
            ConnectivityFacet.STORAGE -> Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS)
            ConnectivityFacet.NOTIFICATIONS -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Intent(Settings.ACTION_ALL_APPS_NOTIFICATION_SETTINGS)
            } else Intent(Settings.ACTION_SETTINGS)
            ConnectivityFacet.NOTIFICATION_HISTORY -> Intent("android.settings.NOTIFICATION_HISTORY")
            ConnectivityFacet.DND -> Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
            ConnectivityFacet.SECURITY -> Intent(Settings.ACTION_SECURITY_SETTINGS)
            ConnectivityFacet.PRIVACY -> Intent(Settings.ACTION_PRIVACY_SETTINGS)
            ConnectivityFacet.LANGUAGE -> Intent(Settings.ACTION_LOCALE_SETTINGS)
            ConnectivityFacet.DATE_TIME -> Intent(Settings.ACTION_DATE_SETTINGS)
            ConnectivityFacet.APPS_MANAGE -> Intent(Settings.ACTION_MANAGE_ALL_APPLICATIONS_SETTINGS)
            ConnectivityFacet.DEFAULT_APPS -> Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)
            ConnectivityFacet.KEYBOARD -> Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)
            ConnectivityFacet.DEVELOPER -> Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
            ConnectivityFacet.ABOUT_DEVICE -> Intent(Settings.ACTION_DEVICE_INFO_SETTINGS)
            ConnectivityFacet.ACCESSIBILITY -> Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            ConnectivityFacet.CAST -> Intent(Settings.ACTION_CAST_SETTINGS)
            ConnectivityFacet.ACCOUNTS -> Intent(Settings.ACTION_SYNC_SETTINGS)
            ConnectivityFacet.PRINT -> Intent(Settings.ACTION_PRINT_SETTINGS)
            ConnectivityFacet.GENERAL_SETTINGS -> Intent(Settings.ACTION_SETTINGS)
        }.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
    }

    fun openConnectivity(target: ConnectivityFacet): Boolean {
        val intent = buildConnectivityIntent(target)
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrElse {
            val fallback = if (target == ConnectivityFacet.NOTIFICATION_HISTORY && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Intent(Settings.ACTION_ALL_APPS_NOTIFICATION_SETTINGS)
            } else {
                Intent(Settings.ACTION_SETTINGS)
            }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching {
                context.startActivity(fallback)
                true
            }.getOrDefault(false)
        }
    }

    fun openDefaultSmsApp(): Boolean {
        return runCatching {
            val intent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_APP_MESSAGING)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrElse {
            runCatching {
                val fallback = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(fallback)
                true
            }.getOrDefault(false)
        }
    }

    fun openDefaultLauncherSettings(): Boolean {
        return runCatching {
            context.startActivity(Intent(Settings.ACTION_HOME_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        }.getOrElse {
            runCatching {
                context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                true
            }.getOrDefault(false)
        }
    }

    fun setAlarm(hour: Int, minute: Int, label: String): Boolean = runCatching {
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hour.coerceIn(0, 23))
            putExtra(AlarmClock.EXTRA_MINUTES, minute.coerceIn(0, 59))
            if (label.isNotBlank()) putExtra(AlarmClock.EXTRA_MESSAGE, label)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        true
    }.getOrDefault(false)

    fun showAlarms(): Boolean = runCatching {
        context.startActivity(Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    }.getOrDefault(false)

    fun setTimer(seconds: Int, label: String): Boolean = runCatching {
        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, seconds.coerceAtLeast(1))
            if (label.isNotBlank()) putExtra(AlarmClock.EXTRA_MESSAGE, label)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        true
    }.getOrDefault(false)

    fun showTimers(): Boolean = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startActivity(Intent(AlarmClock.ACTION_SHOW_TIMERS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } else {
            context.startActivity(Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        true
    }.getOrDefault(false)

    fun createCalendarEvent(title: String, tomorrow: Boolean, hour: Int? = null, minute: Int? = null): Boolean = runCatching {
        val cal = Calendar.getInstance()
        if (tomorrow) cal.add(Calendar.DAY_OF_YEAR, 1)
        if (hour != null) {
            cal.set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            cal.set(Calendar.MINUTE, (minute ?: 0).coerceIn(0, 59))
        }
        val intent = Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI).apply {
            putExtra(CalendarContract.Events.TITLE, title.ifBlank { "Yeni Etkinlik" })
            putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, cal.timeInMillis)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        true
    }.getOrDefault(false)

    fun openCalendarAgenda(): Boolean = runCatching {
        val builder = CalendarContract.CONTENT_URI.buildUpon().appendPath("time")
        ContentUris.appendId(builder, System.currentTimeMillis())
        context.startActivity(Intent(Intent.ACTION_VIEW, builder.build()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    }.getOrDefault(false)

    fun openWeb(kind: WebKindFacet?, query: String): Boolean = runCatching {
        val trimmed = query.trim()
        val enc = Uri.encode(trimmed)
        val uri = when (kind) {
            WebKindFacet.MAP -> Uri.parse("geo:0,0?q=$enc")
            WebKindFacet.NAVIGATE -> Uri.parse("google.navigation:q=$enc")
            WebKindFacet.YOUTUBE -> Uri.parse("https://www.youtube.com/results?search_query=$enc")
            WebKindFacet.TRANSLATE -> Uri.parse("https://translate.google.com/?sl=auto&tl=tr&text=$enc")
            WebKindFacet.TRANSLATE_EN -> Uri.parse("https://translate.google.com/?sl=auto&tl=en&text=$enc")
            WebKindFacet.WIKI -> Uri.parse("https://tr.wikipedia.org/wiki/Special:Search?search=$enc")
            WebKindFacet.DDG -> Uri.parse("https://duckduckgo.com/?q=$enc")
            WebKindFacet.GITHUB -> Uri.parse("https://github.com/search?q=$enc")
            WebKindFacet.REDDIT -> Uri.parse("https://www.reddit.com/search/?q=$enc")
            WebKindFacet.SPOTIFY -> Uri.parse("https://open.spotify.com/search/$enc")
            WebKindFacet.PLAY_STORE -> Uri.parse("https://play.google.com/store/search?q=$enc&c=apps")
            WebKindFacet.IMDB -> Uri.parse("https://www.imdb.com/find/?q=$enc")
            WebKindFacet.DICTIONARY -> Uri.parse("https://sozluk.gov.tr/?kelime=$enc")
            WebKindFacet.NEWS -> Uri.parse("https://news.google.com/search?q=$enc")
            WebKindFacet.IMAGES -> Uri.parse("https://www.google.com/search?tbm=isch&q=$enc")
            WebKindFacet.DIRECT_URL -> {
                val url = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) trimmed else "https://$trimmed"
                Uri.parse(url)
            }
            WebKindFacet.SEARCH, null -> {
                if (trimmed.contains('.') && !trimmed.contains(' ') && trimmed.length >= 4) {
                    val url = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) trimmed else "https://$trimmed"
                    Uri.parse(url)
                } else {
                    Uri.parse("https://www.google.com/search?q=$enc")
                }
            }
        }
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        true
    }.getOrDefault(false)

    fun shareText(text: String, title: String = "Paylaş"): Boolean = runCatching {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        val chooser = Intent.createChooser(sendIntent, title).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
        true
    }.getOrDefault(false)

    fun copyToClipboard(label: String, text: String) {
        clipboardManager?.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    fun readClipboard(): String? {
        val clip = clipboardManager?.primaryClip ?: return null
        if (clip.itemCount == 0) return null
        return clip.getItemAt(0)?.coerceToText(context)?.toString()?.takeIf { it.isNotBlank() }
    }

    suspend fun readTelemetryAsync(forceRefresh: Boolean = false): DeviceTelemetry {
        val now = System.currentTimeMillis()
        val cached = cachedTelemetry
        if (!forceRefresh && cached != null && (now - cachedTelemetryAtMs) < telemetryTtlMs) {
            return cached.copy(isTorchOn = torchEnabled)
        }
        return withContext(Dispatchers.IO) {
            readTelemetry()
        }
    }

    fun readTelemetry(): DeviceTelemetry {
        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val percent = if (level >= 0 && scale > 0) (level * 100) / scale else 0
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        val tempTenths = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        val tempC = tempTenths / 10f

        val statFs = StatFs(Environment.getDataDirectory().path)
        val freeGb = statFs.availableBytes / (1024.0 * 1024.0 * 1024.0)
        val totalGb = statFs.totalBytes / (1024.0 * 1024.0 * 1024.0)

        val actMgr = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        actMgr?.getMemoryInfo(memInfo)
        val availRamGb = memInfo.availMem / (1024.0 * 1024.0 * 1024.0)
        val totalRamGb = memInfo.totalMem / (1024.0 * 1024.0 * 1024.0)

        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val netLabel = runCatching {
            val caps = cm?.getNetworkCapabilities(cm.activeNetwork)
            when {
                caps == null -> "Çevrimdışı"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobil Veri"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
                else -> "Bağlı"
            }
        }.getOrDefault("Bilinmiyor")

        val ringerLabel = when (audioManager?.ringerMode) {
            AudioManager.RINGER_MODE_SILENT -> "Sessiz"
            AudioManager.RINGER_MODE_VIBRATE -> "Titreşim"
            else -> "Normal"
        }

        return DeviceTelemetry(
            batteryPercent = percent,
            isCharging = isCharging,
            batteryTempC = tempC,
            freeStorageGb = freeGb,
            totalStorageGb = totalGb,
            availRamGb = availRamGb,
            totalRamGb = totalRamGb,
            networkLabel = netLabel,
            mediaVolumePercent = getStreamPercent(AudioManager.STREAM_MUSIC),
            ringerLabel = ringerLabel,
            isTorchOn = torchEnabled
        ).also {
            cachedTelemetry = it
            cachedTelemetryAtMs = System.currentTimeMillis()
        }
    }
}
