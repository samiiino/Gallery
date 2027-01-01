package com.samiiino.gallery.integration

import com.samiiino.gallery.preferences.TabShape
import com.samiiino.gallery.preferences.ColorStyle
import com.samiiino.gallery.preferences.CornerStyle
import com.samiiino.gallery.preferences.TextSize
import com.samiiino.gallery.preferences.AppFont
import com.samiiino.gallery.design.GalleryFont
import android.app.Activity
import com.samiiino.gallery.media.PipVideoActivity
import android.app.ActivityManager
import android.app.Application
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
import android.view.WindowManager.LayoutParams.FLAG_SECURE
import android.view.WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_FULL
import android.view.WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
import com.samiiino.gallery.AppLockActivity
import com.samiiino.gallery.DecoyActivity
import com.samiiino.gallery.MemoryStoryActivity
import com.samiiino.gallery.OpenIntentActivity
import com.samiiino.gallery.ViewerActivity
import com.samiiino.gallery.design.GalleryDisplayOptions
import com.samiiino.gallery.design.resolveTabs
import com.samiiino.gallery.preferences.AnimationSpeed
import com.samiiino.gallery.preferences.AppLockTimeout
import com.samiiino.gallery.preferences.AppPreferences
import com.samiiino.gallery.preferences.AppToggle
import com.samiiino.gallery.preferences.PerformanceMode
import com.samiiino.gallery.preferences.PreferenceLoadState
import com.samiiino.gallery.preferences.PreferenceStore
import com.samiiino.gallery.preferences.TransitionStyle
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Collections
import java.util.WeakHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** True once enough time has passed in the background for [this] timeout to ask for an unlock. */
internal fun AppLockTimeout.locksAfter(awayMillis: Long): Boolean =
    this != AppLockTimeout.OFF && awayMillis >= millis

/**
 * The choices that have to be known before the first screen draws. DataStore loads in the background, so a
 * copy is kept in SharedPreferences, which can be read straight away at process start.
 */
internal data class DeviceOptions(
    val lock: AppLockTimeout = AppLockTimeout.OFF,
    val hidePreview: Boolean = true,
    val blockScreenshots: Boolean = false,
    val pureBlack: Boolean = false,
    val highRefresh: Boolean = true,
    val maxBrightness: Boolean = false,
    val keepAwake: Boolean = false,
    val transition: TransitionStyle = TransitionStyle.SMOOTH,
    val speed: AnimationSpeed = AnimationSpeed.NORMAL,
    val performance: PerformanceMode = PerformanceMode.AUTO,
    val font: AppFont = AppFont.RUBIK,
    val textSize: TextSize = TextSize.DEFAULT,
    val corners: CornerStyle = CornerStyle.ROUND,
    val colorStyle: ColorStyle = ColorStyle.NORMAL,
    val navigationLabels: Boolean = true,
    val tabShape: TabShape = TabShape.PILL,
    val accent: Int = 0,
    val tabOrder: String = "",
    val selectionButtons: String = "",
    val dayStyle: String = "SMART",
    val vibration: String = "SYSTEM",
) {
    companion object {
        /** Set while the settings ask for secure windows, so the hidden-items screen does not lift it. */
        @Volatile var keepSecure = false

        fun from(preferences: AppPreferences) = DeviceOptions(
            lock = preferences.appLock,
            hidePreview = preferences.isOn(AppToggle.LOCK_HIDE_PREVIEW),
            blockScreenshots = preferences.isOn(AppToggle.BLOCK_SCREENSHOTS),
            pureBlack = preferences.isOn(AppToggle.PURE_BLACK),
            highRefresh = preferences.isOn(AppToggle.HIGH_REFRESH),
            maxBrightness = preferences.isOn(AppToggle.VIEWER_MAX_BRIGHTNESS),
            keepAwake = preferences.isOn(AppToggle.VIEWER_KEEP_AWAKE),
            transition = preferences.transitionStyle,
            speed = preferences.animationSpeed,
            performance = preferences.performanceMode,
            font = preferences.appFont,
            textSize = preferences.textSize,
            corners = preferences.appCorners,
            colorStyle = preferences.colorStyle,
            navigationLabels = preferences.isOn(AppToggle.NAV_LABELS),
            tabShape = preferences.tabShape,
            accent = preferences.accent,
            tabOrder = preferences.tabOrder,
            selectionButtons = preferences.selectionButtons,
            dayStyle = preferences.dayStyle.name,
            vibration = preferences.vibrationStrength.name,
        )
    }
}

/** Locks the app after it has been left, and applies the window settings to every screen. */
@Singleton
class AppLock @Inject constructor(
    @ApplicationContext private val context: Context,
    private val preferences: PreferenceStore,
) : Application.ActivityLifecycleCallbacks {
    private val stored = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
    private var options = read()
    private val mutableLocked = MutableStateFlow(options.lock != AppLockTimeout.OFF && deviceIsSecure())
    val locked: StateFlow<Boolean> = mutableLocked.asStateFlow()
    private var started = 0
    private var leftAt: Long? = null
    private val privacy = PrivacyStore(context)
    private val shake = ShakeDetector(context, ::closeQuickly)

    private fun closeQuickly() {
        if (options.lock != AppLockTimeout.OFF && deviceIsSecure()) mutableLocked.value = true
        resumed.toList().forEach { it.finishAndRemoveTask() }
    }
    private val covered: MutableSet<Activity> = Collections.newSetFromMap(WeakHashMap())
    private val resumed: MutableSet<Activity> = Collections.newSetFromMap(WeakHashMap())
    private val secured: MutableSet<Activity> = Collections.newSetFromMap(WeakHashMap())

    fun start(scope: CoroutineScope) {
        publish()
        scope.launch {
            preferences.state.collect { state ->
                val loaded = (state as? PreferenceLoadState.Ready)?.preferences ?: return@collect
                withContext(Dispatchers.Main) { update(DeviceOptions.from(loaded)) }
            }
        }
    }

    /** The user just proved who they are, so coming back from the system prompt must not lock again. */
    fun authenticated() {
        leftAt = null
    }

    fun unlock() {
        leftAt = null
        mutableLocked.value = false
        covered.forEach { it.window.decorView.alpha = 1f }
        covered.clear()
    }

    override fun onActivityStarted(activity: Activity) {
        // A floating video must not count as the app being open, or leaving it would never lock.
        if (activity is PipVideoActivity) return
        if (started++ == 0) {
            val left = leftAt
            leftAt = null
            if (left != null && options.lock.locksAfter(SystemClock.elapsedRealtime() - left) && deviceIsSecure()) {
                mutableLocked.value = true
            }
        }
        if (mutableLocked.value && activity !is AppLockActivity && activity !is DecoyActivity) {
            activity.window.decorView.alpha = 0f
            covered.add(activity)
        }
    }

    override fun onActivityResumed(activity: Activity) {
        resumed.add(activity)
        applyWindow(activity)
        if (privacy.shakeToClose) shake.start()
        if (activity is PipVideoActivity) return
        if (mutableLocked.value && activity !is AppLockActivity && activity !is DecoyActivity && !activity.isFinishing) {
            activity.startActivity(Intent(activity, AppLockActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT))
        }
    }

    override fun onActivityPaused(activity: Activity) {
        resumed.remove(activity)
        if (resumed.isEmpty()) shake.stop()
    }

    override fun onActivityStopped(activity: Activity) {
        if (activity is PipVideoActivity) return
        if (--started == 0 && !activity.isChangingConfigurations) leftAt = SystemClock.elapsedRealtime()
    }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
    override fun onActivityDestroyed(activity: Activity) = Unit

    private fun update(next: DeviceOptions) {
        if (next == options) return
        options = next
        write(next)
        publish()
        if (next.lock == AppLockTimeout.OFF && mutableLocked.value) unlock()
        resumed.toList().forEach(::applyWindow)
    }

    private fun publish() {
        val saving = savesPower()
        DeviceOptions.keepSecure = options.blockScreenshots
        GalleryDisplayOptions.pureBlack = options.pureBlack
        GalleryDisplayOptions.font = GalleryFont.valueOf(options.font.name)
        GalleryDisplayOptions.textScale = options.textSize.scale
        GalleryDisplayOptions.cornerScale = options.corners.scale
        GalleryDisplayOptions.saturation = options.colorStyle.saturation
        GalleryDisplayOptions.accent = options.accent
        GalleryDisplayOptions.tabs = resolveTabs(options.tabOrder)
        GalleryDisplayOptions.selectionButtons = options.selectionButtons.split(',').filter { it.isNotEmpty() }
        GalleryDisplayOptions.navigationLabels = options.navigationLabels
        GalleryDisplayOptions.dayStyle = options.dayStyle
        GalleryDisplayOptions.vibration = options.vibration
        GalleryDisplayOptions.tabCornerPercent = options.tabShape.percent
        RouteMotionTuning.style =
            if (saving && (options.transition == TransitionStyle.SMOOTH || options.transition == TransitionStyle.SLIDE)) {
                TransitionStyle.SUBTLE
            } else options.transition
        RouteMotionTuning.durationScale = options.speed.durationScale * if (saving) 0.8f else 1f
    }

    private fun savesPower(): Boolean = when (options.performance) {
        PerformanceMode.BATTERY_SAVER -> true
        PerformanceMode.FULL_QUALITY -> false
        PerformanceMode.AUTO -> context.getSystemService(ActivityManager::class.java)?.isLowRamDevice == true
    }

    private fun applyWindow(activity: Activity) {
        val window = activity.window
        val locking = options.lock != AppLockTimeout.OFF && options.hidePreview
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) activity.setRecentsScreenshotEnabled(!locking)
        val secure = options.blockScreenshots || (locking && Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU)
        if (secure) {
            window.addFlags(FLAG_SECURE)
            secured.add(activity)
        } else if (secured.remove(activity)) {
            window.clearFlags(FLAG_SECURE)
        }
        val attributes = window.attributes
        attributes.preferredRefreshRate = if (options.highRefresh && !savesPower()) {
            activity.display?.supportedModes?.maxOfOrNull { it.refreshRate } ?: 0f
        } else {
            0f
        }
        val viewing = activity is ViewerActivity || activity is OpenIntentActivity || activity is MemoryStoryActivity
        if (viewing) {
            attributes.screenBrightness = if (options.maxBrightness) BRIGHTNESS_OVERRIDE_FULL else BRIGHTNESS_OVERRIDE_NONE
        }
        window.attributes = attributes
        if (viewing && options.keepAwake) window.addFlags(FLAG_KEEP_SCREEN_ON)
    }

    private fun deviceIsSecure(): Boolean =
        context.getSystemService(KeyguardManager::class.java)?.isDeviceSecure == true

    private fun read(): DeviceOptions {
        val fallback = DeviceOptions()
        return DeviceOptions(
            lock = named("app_lock", fallback.lock),
            hidePreview = stored.getBoolean("hide_preview", fallback.hidePreview),
            blockScreenshots = stored.getBoolean("block_screenshots", fallback.blockScreenshots),
            pureBlack = stored.getBoolean("pure_black", fallback.pureBlack),
            highRefresh = stored.getBoolean("high_refresh", fallback.highRefresh),
            maxBrightness = stored.getBoolean("max_brightness", fallback.maxBrightness),
            keepAwake = stored.getBoolean("keep_awake", fallback.keepAwake),
            transition = named("transition_style", fallback.transition),
            speed = named("animation_speed", fallback.speed),
            performance = named("performance_mode", fallback.performance),
            font = named("app_font", fallback.font),
            textSize = named("text_size", fallback.textSize),
            corners = named("app_corners", fallback.corners),
            colorStyle = named("color_style", fallback.colorStyle),
            navigationLabels = stored.getBoolean("nav_labels", fallback.navigationLabels),
            tabShape = named("tab_shape", fallback.tabShape),
            accent = stored.getInt("accent_color", fallback.accent),
            tabOrder = stored.getString("tab_order", null).orEmpty(),
            selectionButtons = stored.getString("selection_buttons", null).orEmpty(),
            dayStyle = stored.getString("day_style", null) ?: fallback.dayStyle,
            vibration = stored.getString("vibration", null) ?: fallback.vibration,
        )
    }

    private inline fun <reified T : Enum<T>> named(key: String, fallback: T): T {
        val name = stored.getString(key, null)
        return enumValues<T>().firstOrNull { it.name == name } ?: fallback
    }

    private fun write(next: DeviceOptions) {
        stored.edit()
            .putString("app_lock", next.lock.name)
            .putBoolean("hide_preview", next.hidePreview)
            .putBoolean("block_screenshots", next.blockScreenshots)
            .putBoolean("pure_black", next.pureBlack)
            .putBoolean("high_refresh", next.highRefresh)
            .putBoolean("max_brightness", next.maxBrightness)
            .putBoolean("keep_awake", next.keepAwake)
            .putString("transition_style", next.transition.name)
            .putString("animation_speed", next.speed.name)
            .putString("performance_mode", next.performance.name)
            .putString("app_font", next.font.name)
            .putString("text_size", next.textSize.name)
            .putString("app_corners", next.corners.name)
            .putString("color_style", next.colorStyle.name)
            .putBoolean("nav_labels", next.navigationLabels)
            .putString("tab_shape", next.tabShape.name)
            .putInt("accent_color", next.accent)
            .putString("tab_order", next.tabOrder)
            .putString("selection_buttons", next.selectionButtons)
            .putString("day_style", next.dayStyle)
            .putString("vibration", next.vibration)
            .apply()
    }

    private companion object {
        const val FILE = "gallery_device_options"
    }
}
