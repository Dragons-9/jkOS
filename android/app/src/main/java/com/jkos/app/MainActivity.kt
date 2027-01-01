package com.jkos.app

import android.animation.AnimatorSet
import android.app.PendingIntent
import android.app.WallpaperManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Matrix
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.OvershootInterpolator
import android.view.inputmethod.EditorInfo
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.ImageViewCompat
import androidx.core.widget.doAfterTextChanged
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.chip.Chip
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.jkos.app.data.DoomPrefs
import com.jkos.app.data.GalleryExportSpec
import com.jkos.app.data.GalleryExporter
import com.jkos.app.data.OpenMeteoClient
import com.jkos.app.data.PhotoWidgetState
import com.jkos.app.data.WidgetStateHelper
import com.jkos.app.databinding.ActivityMainBinding
import com.jkos.app.databinding.ItemGalleryExportThumbBinding
import com.jkos.app.databinding.ItemPhotoPickerThumbBinding
import com.jkos.app.databinding.ItemPlacedPhotoWidgetBinding
import com.jkos.app.databinding.ItemWallpaperThumbBinding
import com.jkos.app.icons.BatchPinMode
import com.jkos.app.icons.BatchPinQueue
import com.jkos.app.icons.BatchPinSession
import com.jkos.app.icons.DoomIconEntry
import com.jkos.app.icons.FaithfulIconRenderer
import com.jkos.app.icons.IconGalleryAdapter
import com.jkos.app.icons.IconRegistry
import com.jkos.app.icons.IconUiItem
import com.jkos.app.icons.ShortcutPinner
import com.jkos.app.theme.ThemeEngine
import com.jkos.app.theme.ThemePack
import com.jkos.app.ui.UiMotion
import com.jkos.app.wallpaper.DoomLiveWallpaperService
import com.jkos.app.wallpaper.WallpaperBitmapHelper
import com.jkos.app.wallpaper.WallpaperCatalog
import com.jkos.app.wallpaper.WallpaperFramingMath
import com.jkos.app.widget.BatteryRuneRenderer
import com.jkos.app.widget.ClockWidgetProvider
import com.jkos.app.widget.LiquidGlassClockRenderer
import com.jkos.app.widget.LiquidGlassClockSpec
import com.jkos.app.widget.PhotoWidgetProvider
import com.jkos.app.widget.WeatherWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt

/**
 * jkOS v2.0.0 — Privacy-First, Multi-Theme AMOLED & Liquid Glass Companion App.
 *
 * - Multi-theme engine (`doom_emerald` + `phantom_violet`) with 1-tap switching across UI, live
 *   wallpaper, clear-glass icons, and widgets.
 * - Full Doom v2.0 cape-wind + Lock-Screen Depth Clock + portrait 20:9 framing controls.
 * - Smart auto-detection of installed apps (`Installées` default ON vs `Toutes`), Fidèles/Classiques
 *   clear-glass icon styles, and sequential batch pinning (`Tout épingler`).
 * - Per-widget independent Photo controls with `Image fixe` mode, 24 curated MCU & vector visuals
 *   with 1-tap Gallery Export (`Pictures/jkOS/`), sculpted Liquid Glass Clock, Glowing Rune Battery,
 *   and resizable Open-Meteo Weather pill.
 */
class MainActivity : AppCompatActivity() {

    companion object {
        private const val TAB_HOME = 0
        private const val TAB_ICONS = 1
        private const val TAB_WIDGETS = 2
        private const val TAB_GUIDE = 3

        private const val ID_VIOLET_BUILTIN = "phantom_violet_builtin"

        private const val ACTION_BATCH_PIN_CONFIRMED = "com.jkos.app.internal.BATCH_PIN_CONFIRMED"
        private const val EXTRA_BATCH_ENTRY_ID = "batch_entry_id"
        private const val EXTRA_BATCH_TOKEN = "batch_token"
        private const val BATCH_AUTO_ADVANCE_DELAY_MS = 380L
    }

    private lateinit var binding: ActivityMainBinding
    private lateinit var iconAdapter: IconGalleryAdapter
    private val uiScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private var activeTab = TAB_HOME
    private var activeTheme: ThemePack = ThemeEngine.defaultTheme
    private var showInstalledOnly: Boolean = true
    private var selectedFolder: String? = null
    private var searchQuery: String = ""
    private var ctaAuraAnimator: AnimatorSet? = null

    private var heroPreviewBitmap: Bitmap? = null
    private val heroPreviewMatrix = Matrix()
    private val thumbBindings = LinkedHashMap<String, ItemWallpaperThumbBinding>()

    private var batchSession: BatchPinSession? = null
    private var batchSessionToken: Long = 0L
    private val batchHandler = Handler(Looper.getMainLooper())
    private var pendingAutoAdvanceRunnable: Runnable? = null
    private var batchPinReceiverRegistered = false

    private val batchPinReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != ACTION_BATCH_PIN_CONFIRMED) return
            val token = intent.getLongExtra(EXTRA_BATCH_TOKEN, -1L)
            val entryId = intent.getStringExtra(EXTRA_BATCH_ENTRY_ID) ?: return
            if (token != batchSessionToken) return

            val session = batchSession ?: return
            if (!session.matchesCurrent(entryId)) return

            cancelPendingBatchAdvance()
            val next = session.markPinnedAndAdvance()
            if (next == null) {
                finishBatchPin(stoppedByUser = false)
            } else {
                renderBatchProgressUi(session)
                val runnable = Runnable {
                    if (batchSession === session && session.isActive) {
                        requestCurrentBatchItem(session)
                    }
                }
                pendingAutoAdvanceRunnable = runnable
                batchHandler.postDelayed(runnable, BATCH_AUTO_ADVANCE_DELAY_MS)
            }
        }
    }

    private val photoPickerLauncher = registerForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(10)
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            importPickedPhotos(uris)
        }
    }

    private val customWallpaperPickerLauncher = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            importCustomWallpaper(uri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        activeTheme = ThemeEngine.getActiveTheme(this)

        registerBatchPinReceiver()
        applyEdgeToEdgeInsets()
        setupFloatingBottomNav()
        setupHomeTab()
        setupIconsTab()
        setupWidgetsTab()
        setupGuideTab()
        setupBackNavigation()

        applyThemeToUi(activeTheme, showToast = false)
        selectTab(TAB_HOME, animate = true)
    }

    override fun onResume() {
        super.onResume()
        binding.liquidBackdrop.resume()
        ctaAuraAnimator?.cancel()
        ctaAuraAnimator = UiMotion.startEmeraldAuraPulse(binding.tabHome.viewCtaAura)
        refreshIconList()
        refreshPhotosPreviewAndSummary()
        refreshCurrentWeatherCityLabel()
        rebuildDepthClockPageChips()
        ClockWidgetProvider.refreshIfMinuteChanged(this)
    }

    override fun onPause() {
        binding.liquidBackdrop.pause()
        ctaAuraAnimator?.cancel()
        ctaAuraAnimator = null
        super.onPause()
    }

    override fun onDestroy() {
        cancelPendingBatchAdvance()
        unregisterBatchPinReceiver()
        recycleHeroPreviewBitmap()
        uiScope.cancel()
        super.onDestroy()
    }

    private fun registerBatchPinReceiver() {
        if (batchPinReceiverRegistered) return
        try {
            ContextCompat.registerReceiver(
                this,
                batchPinReceiver,
                IntentFilter(ACTION_BATCH_PIN_CONFIRMED),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            batchPinReceiverRegistered = true
        } catch (_: Exception) {
            batchPinReceiverRegistered = false
        }
    }

    private fun unregisterBatchPinReceiver() {
        if (!batchPinReceiverRegistered) return
        try {
            unregisterReceiver(batchPinReceiver)
        } catch (_: IllegalArgumentException) {
            // Already unregistered
        }
        batchPinReceiverRegistered = false
    }

    // --- Edge-to-Edge Insets ---

    private fun applyEdgeToEdgeInsets() {
        val baseTopPad = binding.topHeader.paddingTop
        val baseNavBottomPad = binding.bottomNavWrapper.paddingBottom

        ViewCompat.setOnApplyWindowInsetsListener(binding.rootContainer) { _, insets ->
            val sysBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            binding.topHeader.setPadding(
                binding.topHeader.paddingLeft,
                baseTopPad + sysBars.top,
                binding.topHeader.paddingRight,
                binding.topHeader.paddingBottom
            )
            binding.bottomNavWrapper.setPadding(
                binding.bottomNavWrapper.paddingLeft,
                binding.bottomNavWrapper.paddingTop,
                binding.bottomNavWrapper.paddingRight,
                baseNavBottomPad + sysBars.bottom
            )
            insets
        }
    }

    private fun setupBackNavigation() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (activeTab != TAB_HOME) {
                    selectTab(TAB_HOME, animate = true)
                } else {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                }
            }
        })
    }

    // --- Multi-Theme Live UI Styling ---

    private fun applyThemeToUi(theme: ThemePack, showToast: Boolean) {
        activeTheme = theme

        val isViolet = ThemeEngine.isVioletTheme(theme)
        val accentVivid = ThemeEngine.parseColorSafe(
            theme.accentVividHex,
            ContextCompat.getColor(this, R.color.doom_emerald_vivid)
        )
        val onAccent = ThemeEngine.parseColorSafe(
            theme.onAccentHex,
            ContextCompat.getColor(this, R.color.doom_on_emerald)
        )
        val trackTint = if (isViolet) Color.parseColor("#2A113B") else ContextCompat.getColor(this, R.color.doom_emerald_dark_tint)
        val accentList = ColorStateList.valueOf(accentVivid)
        val trackList = ColorStateList.valueOf(trackTint)

        // 1. Animated Liquid Glass aurora backdrop
        binding.liquidBackdrop.applyTheme(theme)

        // 2. Floating nav active indicator + active icon tint
        binding.navActiveIndicator.setBackgroundResource(theme.navIndicatorRes)
        updateNavTintColors(activeTab)

        // 3. Accueil theme selector highlight + Hero preview + Framing controls
        val home = binding.tabHome
        home.cardThemeDoom.setBackgroundResource(
            if (!isViolet) R.drawable.bg_liquid_nav_indicator else R.drawable.bg_liquid_icon_tile
        )
        home.cardThemeViolet.setBackgroundResource(
            if (isViolet) R.drawable.bg_violet_nav_indicator else R.drawable.bg_liquid_icon_tile
        )

        home.frameHeroPreviewBorder.setBackgroundResource(
            if (isViolet) R.drawable.bg_wallpaper_thumb_selected_violet else R.drawable.bg_wallpaper_thumb_selected
        )
        home.txtThemeSelectorTitle.setTextColor(accentVivid)
        home.txtHeroKicker.text = theme.heroKicker
        home.txtHeroKicker.setTextColor(accentVivid)
        home.txtHeroTitle.text = theme.heroTitle
        home.txtHeroFramingBadge.setTextColor(accentVivid)
        home.txtWallpaperSectionTitle.setTextColor(accentVivid)
        home.txtPanValue.setTextColor(accentVivid)
        home.txtZoomValue.setTextColor(accentVivid)
        home.txtDepthClockYValue.setTextColor(accentVivid)
        home.txtStepsTitle.setTextColor(accentVivid)

        home.viewCtaAura.setBackgroundResource(theme.ctaAuraRes)
        home.btnApplyLiveWallpaper.setBackgroundResource(theme.ctaBgRes)
        home.btnApplyLiveWallpaper.setTextColor(onAccent)
        home.btnApplyStaticWallpaper.setBackgroundResource(theme.pillOutlineRes)
        home.btnApplyStaticWallpaper.setTextColor(accentVivid)
        home.btnPickCustomWallpaper.setBackgroundResource(theme.pillOutlineRes)
        home.btnPickCustomWallpaper.setTextColor(accentVivid)
        home.btnCenterPan.setBackgroundResource(theme.pillOutlineRes)
        home.btnCenterPan.setTextColor(accentVivid)
        home.btnResetZoom.setBackgroundResource(theme.pillOutlineRes)
        home.btnResetZoom.setTextColor(accentVivid)

        listOf(
            home.switchWallpaperAnimation,
            home.switchWallpaperParallax,
            home.switchDepthClock
        ).forEach { sw ->
            sw.thumbTintList = accentList
            sw.trackTintList = trackList
        }
        listOf(
            home.sliderWallpaperPan,
            home.sliderWallpaperZoom,
            home.sliderDepthClockY
        ).forEach { slider ->
            slider.thumbTintList = accentList
            slider.trackActiveTintList = accentList
            slider.trackInactiveTintList = trackList
        }

        // Depth Clock is specific to Doom's hooded cutout (`doom_user_custom_fg.png`)
        home.containerDepthClockSection.visibility = if (isViolet) View.GONE else View.VISIBLE

        updateIntensityPills(DoomPrefs.getAnimationIntensity(this))
        buildWallpaperThumbnailStrip()
        refreshHeroWallpaperMetadata()
        loadHeroWallpaperPreview()

        // 4. Icons tab theme styling
        val iconsTab = binding.tabIcons
        iconsTab.btnBatchPinFolder.setBackgroundResource(theme.ctaBgRes)
        iconsTab.btnBatchPinFolder.setTextColor(onAccent)
        iconsTab.btnBatchPinAll.setBackgroundResource(theme.pillOutlineRes)
        iconsTab.btnBatchPinAll.setTextColor(accentVivid)
        iconsTab.btnBatchNext.setBackgroundResource(theme.ctaBgRes)
        iconsTab.btnBatchNext.setTextColor(onAccent)
        iconsTab.btnBatchSkip.setBackgroundResource(theme.pillOutlineRes)
        iconsTab.btnBatchSkip.setTextColor(accentVivid)
        iconsTab.txtBatchTitle.setTextColor(accentVivid)
        iconsTab.txtReversibilityTitle.setTextColor(accentVivid)
        iconsTab.btnSwitchToAllIcons.setBackgroundResource(theme.ctaBgRes)
        iconsTab.btnSwitchToAllIcons.setTextColor(onAccent)

        applyThemeToIconChips()
        updateInstalledModePills()
        if (::iconAdapter.isInitialized) {
            iconAdapter.setActiveTheme(theme)
        }
        batchSession?.let { renderBatchProgressUi(it) }

        // 5. Widgets tab theme styling
        val w = binding.tabWidgets
        w.bannerWidgetsPinch.setBackgroundResource(theme.pillOutlineRes)
        w.bannerWidgetsPinch.setTextColor(accentVivid)
        w.txtPhotosSummary.setTextColor(accentVivid)
        w.btnPickPhotos.setBackgroundResource(theme.ctaBgRes)
        w.btnPickPhotos.setTextColor(onAccent)
        w.btnCyclePhoto.setBackgroundResource(theme.pillOutlineRes)
        w.btnCyclePhoto.setTextColor(accentVivid)
        w.switchBuiltinVisuals.thumbTintList = accentList
        w.switchBuiltinVisuals.trackTintList = trackList
        w.btnGallerySaveAll.setBackgroundResource(theme.ctaBgRes)
        w.btnGallerySaveAll.setTextColor(onAccent)
        w.txtGalleryExportStatus.setTextColor(accentVivid)
        w.previewWeatherPill.setBackgroundResource(theme.widgetFrameRes)
        w.txtWeatherCurrentCity.setTextColor(accentVivid)
        w.txtWeatherStatus.setTextColor(accentVivid)
        w.btnSaveCity.setBackgroundResource(theme.ctaBgRes)
        w.btnSaveCity.setTextColor(onAccent)

        refreshClockAndBatteryWidgetPreviews()
        refreshPlacedPhotoWidgets()

        if (showToast) {
            val toastMsg = if (isViolet) {
                getString(R.string.theme_switched_violet_hint)
            } else {
                getString(R.string.theme_switched_emerald_hint)
            }
            Toast.makeText(this, toastMsg, Toast.LENGTH_LONG).show()
        }
    }

    private fun applyThemeToIconChips() {
        val iconsTab = binding.tabIcons
        val accentVivid = ThemeEngine.parseColorSafe(
            activeTheme.accentVividHex,
            ContextCompat.getColor(this, R.color.doom_emerald_vivid)
        )
        val onAccent = ThemeEngine.parseColorSafe(
            activeTheme.onAccentHex,
            ContextCompat.getColor(this, R.color.doom_on_emerald)
        )
        val glassSurface = ContextCompat.getColor(this, R.color.doom_glass_tile)
        val textPrimary = ContextCompat.getColor(this, R.color.doom_text_primary)
        val strokeColor = ColorStateList.valueOf(
            if (ThemeEngine.isVioletTheme(activeTheme)) Color.parseColor("#55A855F7")
            else ContextCompat.getColor(this, R.color.doom_glass_rim)
        )

        val chipBgStates = ColorStateList(
            arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
            intArrayOf(accentVivid, glassSurface)
        )
        val chipTextStates = ColorStateList(
            arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
            intArrayOf(onAccent, textPrimary)
        )

        val home = binding.tabHome
        listOf(
            iconsTab.chipStyleFaithful,
            iconsTab.chipStyleClassic
        ).forEach { chip ->
            chip.chipBackgroundColor = chipBgStates
            chip.setTextColor(chipTextStates)
            chip.chipStrokeWidth = 2f
            chip.chipStrokeColor = strokeColor
            chip.shapeAppearanceModel = chip.shapeAppearanceModel.withCornerSize(48f)
        }
        for (i in 0 until iconsTab.chipGroupFolders.childCount) {
            val child = iconsTab.chipGroupFolders.getChildAt(i) as? Chip ?: continue
            child.chipBackgroundColor = chipBgStates
            child.setTextColor(chipTextStates)
            child.chipStrokeColor = strokeColor
        }
        for (i in 0 until home.chipGroupDepthClockPage.childCount) {
            val child = home.chipGroupDepthClockPage.getChildAt(i) as? Chip ?: continue
            child.chipBackgroundColor = chipBgStates
            child.setTextColor(chipTextStates)
            child.chipStrokeWidth = 2f
            child.chipStrokeColor = strokeColor
            child.shapeAppearanceModel = child.shapeAppearanceModel.withCornerSize(48f)
        }
    }

    // --- Floating Liquid Glass 4-Tab Navigation ---

    private fun setupFloatingBottomNav() {
        val tabs = listOf(
            binding.navTabHome to TAB_HOME,
            binding.navTabIcons to TAB_ICONS,
            binding.navTabWidgets to TAB_WIDGETS,
            binding.navTabGuide to TAB_GUIDE
        )
        tabs.forEach { (tabView, index) ->
            UiMotion.attachSpringPress(tabView, 0.93f)
            tabView.setOnClickListener {
                if (activeTab != index) {
                    selectTab(index, animate = true)
                }
            }
        }

        binding.floatingNavPill.post {
            positionNavIndicator(activeTab, animate = false)
        }
    }

    private fun selectTab(tabIndex: Int, animate: Boolean) {
        activeTab = tabIndex

        val views = listOf(
            binding.tabHome.root,
            binding.tabIcons.root,
            binding.tabWidgets.root,
            binding.tabGuide.root
        )
        views.forEachIndexed { idx, view ->
            if (idx == tabIndex) {
                if (animate) {
                    UiMotion.animateTabEnter(view)
                } else {
                    view.visibility = View.VISIBLE
                    view.alpha = 1f
                    view.translationY = 0f
                }
            } else {
                view.visibility = View.GONE
            }
        }

        updateNavTintColors(tabIndex)
        positionNavIndicator(tabIndex, animate)

        if (tabIndex == TAB_WIDGETS) {
            refreshPhotosPreviewAndSummary()
            refreshCurrentWeatherCityLabel()
            refreshClockAndBatteryWidgetPreviews()
        } else if (tabIndex == TAB_ICONS) {
            refreshIconList()
        } else if (tabIndex == TAB_HOME) {
            binding.tabHome.imgHeroWallpaperPreview.post { applyHeroPreviewMatrix() }
        }
    }

    private fun updateNavTintColors(selectedIdx: Int) {
        val activeColor = ThemeEngine.parseColorSafe(
            activeTheme.accentVividHex,
            ContextCompat.getColor(this, R.color.doom_emerald_vivid)
        )
        val inactiveColor = ContextCompat.getColor(this, R.color.doom_text_secondary)

        val navItems = listOf(
            binding.navIconHome to binding.navLabelHome,
            binding.navIconIcons to binding.navLabelIcons,
            binding.navIconWidgets to binding.navLabelWidgets,
            binding.navIconGuide to binding.navLabelGuide
        )
        navItems.forEachIndexed { idx, (icon, label) ->
            val tint = if (idx == selectedIdx) activeColor else inactiveColor
            ImageViewCompat.setImageTintList(icon, ColorStateList.valueOf(tint))
            label.setTextColor(tint)
        }
    }

    private fun positionNavIndicator(tabIndex: Int, animate: Boolean) {
        val innerWidth = binding.floatingNavPill.width -
            binding.floatingNavPill.paddingLeft -
            binding.floatingNavPill.paddingRight
        if (innerWidth <= 0) return

        val tabWidth = innerWidth / 4f
        val lp = binding.navActiveIndicator.layoutParams
        val targetW = tabWidth.toInt()
        if (lp.width != targetW) {
            lp.width = targetW
            binding.navActiveIndicator.layoutParams = lp
        }

        val targetX = tabIndex * tabWidth
        if (animate) {
            binding.navActiveIndicator.animate()
                .translationX(targetX)
                .setDuration(260L)
                .setInterpolator(OvershootInterpolator(0.85f))
                .start()
        } else {
            binding.navActiveIndicator.translationX = targetX
        }
    }

    // --- Tab 1: Accueil (Theme Selector + Wallpaper Hero + Live Framing Switcher + 3-Step Jump) ---

    private fun setupHomeTab() {
        val home = binding.tabHome

        home.imgHeroWallpaperPreview.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            applyHeroPreviewMatrix()
        }

        UiMotion.attachSpringPress(home.cardThemeDoom, 0.96f)
        UiMotion.attachSpringPress(home.cardThemeViolet, 0.96f)
        UiMotion.attachSpringPress(home.btnApplyLiveWallpaper, 0.95f)
        UiMotion.attachSpringPress(home.btnApplyStaticWallpaper, 0.94f)
        UiMotion.attachSpringPress(home.btnIntensityEco, 0.94f)
        UiMotion.attachSpringPress(home.btnIntensityNormal, 0.94f)
        UiMotion.attachSpringPress(home.btnPickCustomWallpaper, 0.94f)
        UiMotion.attachSpringPress(home.btnCenterPan, 0.93f)
        UiMotion.attachSpringPress(home.btnResetZoom, 0.93f)
        UiMotion.attachSpringPress(home.rowStepWallpaper, 0.97f)
        UiMotion.attachSpringPress(home.rowStepIcons, 0.97f)
        UiMotion.attachSpringPress(home.rowStepWidgets, 0.97f)

        home.cardThemeDoom.setOnClickListener {
            if (activeTheme.id != ThemeEngine.THEME_DOOM_EMERALD) {
                val chosen = ThemeEngine.setActiveTheme(this, ThemeEngine.THEME_DOOM_EMERALD)
                applyThemeToUi(chosen, showToast = true)
            }
        }
        home.cardThemeViolet.setOnClickListener {
            if (activeTheme.id != ThemeEngine.THEME_PHANTOM_VIOLET) {
                val chosen = ThemeEngine.setActiveTheme(this, ThemeEngine.THEME_PHANTOM_VIOLET)
                applyThemeToUi(chosen, showToast = true)
            }
        }

        home.btnApplyLiveWallpaper.setOnClickListener { launchLiveWallpaperPicker() }
        home.btnApplyStaticWallpaper.setOnClickListener { applyStaticWallpaperAsync() }

        home.switchWallpaperAnimation.isChecked = DoomPrefs.isAnimationEnabled(this)
        home.switchWallpaperAnimation.setOnCheckedChangeListener { _, isChecked ->
            DoomPrefs.setAnimationEnabled(this, isChecked)
        }

        updateIntensityPills(DoomPrefs.getAnimationIntensity(this))
        home.btnIntensityEco.setOnClickListener {
            DoomPrefs.setAnimationIntensity(this, DoomPrefs.INTENSITY_ECO)
            updateIntensityPills(DoomPrefs.INTENSITY_ECO)
        }
        home.btnIntensityNormal.setOnClickListener {
            DoomPrefs.setAnimationIntensity(this, DoomPrefs.INTENSITY_NORMAL)
            updateIntensityPills(DoomPrefs.INTENSITY_NORMAL)
        }

        home.btnPickCustomWallpaper.setOnClickListener {
            customWallpaperPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }

        val initialPanPercent = WallpaperFramingMath.panFloatToPercent(DoomPrefs.getWallpaperPanX(this))
        val initialZoomPercent = WallpaperFramingMath.zoomFloatToPercent(DoomPrefs.getWallpaperZoom(this))

        home.sliderWallpaperPan.value = initialPanPercent.toFloat()
        home.sliderWallpaperZoom.value = initialZoomPercent.toFloat()
        home.switchWallpaperParallax.isChecked = DoomPrefs.isWallpaperParallaxEnabled(this)

        updateFramingReadouts(initialPanPercent, initialZoomPercent)

        home.sliderWallpaperPan.addOnChangeListener { _, value, _ ->
            val pct = value.roundToInt().coerceIn(0, 100)
            DoomPrefs.setWallpaperPanX(this, WallpaperFramingMath.panPercentToFloat(pct))
            updateFramingReadouts(pct, home.sliderWallpaperZoom.value.roundToInt())
            applyHeroPreviewMatrix()
        }

        home.btnCenterPan.setOnClickListener {
            home.sliderWallpaperPan.value = 50f
            DoomPrefs.setWallpaperPanX(this, WallpaperFramingMath.DEFAULT_PAN_X)
            updateFramingReadouts(50, home.sliderWallpaperZoom.value.roundToInt())
            applyHeroPreviewMatrix()
        }

        home.sliderWallpaperZoom.addOnChangeListener { _, value, _ ->
            val pct = value.roundToInt().coerceIn(100, 135)
            DoomPrefs.setWallpaperZoom(this, WallpaperFramingMath.zoomPercentToFloat(pct))
            updateFramingReadouts(home.sliderWallpaperPan.value.roundToInt(), pct)
            applyHeroPreviewMatrix()
        }

        home.btnResetZoom.setOnClickListener {
            home.sliderWallpaperZoom.value = 100f
            DoomPrefs.setWallpaperZoom(this, WallpaperFramingMath.DEFAULT_ZOOM)
            updateFramingReadouts(home.sliderWallpaperPan.value.roundToInt(), 100)
            applyHeroPreviewMatrix()
        }

        home.switchWallpaperParallax.setOnCheckedChangeListener { _, isChecked ->
            DoomPrefs.setWallpaperParallaxEnabled(this, isChecked)
        }

        // Lock-Screen Depth Clock controls (ON by default on doom_user_custom)
        val initialDepthClock = DoomPrefs.isDepthClockEnabled(this)
        val initialDepthYPct = LiquidGlassClockSpec.depthClockYToPercent(DoomPrefs.getDepthClockY(this))
        home.switchDepthClock.isChecked = initialDepthClock
        home.containerDepthClockY.visibility = if (initialDepthClock) View.VISIBLE else View.GONE
        home.sliderDepthClockY.value = initialDepthYPct.toFloat()
        home.txtDepthClockYValue.text = getString(R.string.wallpaper_percent_format, initialDepthYPct)

        home.switchDepthClock.setOnCheckedChangeListener { _, isChecked ->
            DoomPrefs.setDepthClockEnabled(this, isChecked)
            home.containerDepthClockY.visibility = if (isChecked) View.VISIBLE else View.GONE
        }
        home.sliderDepthClockY.addOnChangeListener { _, value, _ ->
            val pct = value.roundToInt().coerceIn(13, 28)
            DoomPrefs.setDepthClockY(this, LiquidGlassClockSpec.depthClockPercentToY(pct))
            home.txtDepthClockYValue.text = getString(R.string.wallpaper_percent_format, pct)
        }

        rebuildDepthClockPageChips()

        home.rowStepWallpaper.setOnClickListener { launchLiveWallpaperPicker() }
        home.rowStepIcons.setOnClickListener { selectTab(TAB_ICONS, animate = true) }
        home.rowStepWidgets.setOnClickListener { selectTab(TAB_WIDGETS, animate = true) }
    }

    private fun rebuildDepthClockPageChips() {
        val home = binding.tabHome
        val detected = DoomPrefs.getDetectedPageCount(this)
        val displayCount = if (detected >= 2) {
            detected.coerceIn(2, WallpaperFramingMath.MAX_DETECTED_PAGES)
        } else {
            4
        }
        val selectedIndex = DoomPrefs.getDepthClockPageIndex(this)
        val effectiveSelected = if (selectedIndex >= displayCount) {
            displayCount - 1
        } else {
            selectedIndex
        }

        val options = ArrayList<Pair<Int, String>>(displayCount + 1)
        for (idx in 0 until displayCount) {
            options += idx to getString(R.string.wallpaper_depth_clock_page_item, idx + 1)
        }
        options += DoomPrefs.PAGE_INDEX_ALL to getString(R.string.wallpaper_depth_clock_page_all)

        home.chipGroupDepthClockPage.removeAllViews()
        options.forEach { (pageIdx, label) ->
            val chip = Chip(this).apply {
                id = View.generateViewId()
                text = label
                textSize = 11f
                isCheckable = true
                isChecked = (pageIdx == effectiveSelected)
                setOnClickListener {
                    DoomPrefs.setDepthClockPageIndex(this@MainActivity, pageIdx)
                    updateDepthClockScrollNote()
                }
            }
            home.chipGroupDepthClockPage.addView(chip)
        }
        applyThemeToIconChips()
        updateDepthClockScrollNote()
    }

    private fun updateDepthClockScrollNote() {
        val selectedIndex = DoomPrefs.getDepthClockPageIndex(this)
        val supportsScroll = DoomPrefs.isLauncherSupportsScroll(this)
        binding.tabHome.txtDepthClockScrollNote.visibility =
            if (selectedIndex >= 0 && !supportsScroll) View.VISIBLE else View.GONE
    }

    private fun buildWallpaperThumbnailStrip() {
        val container = binding.tabHome.containerWallpaperThumbs
        container.removeAllViews()
        thumbBindings.clear()
        val inflater = LayoutInflater.from(this)
        val isViolet = ThemeEngine.isVioletTheme(activeTheme)

        if (isViolet) {
            val violetThumb = ItemWallpaperThumbBinding.inflate(inflater, container, false)
            violetThumb.txtWallpaperThumbLabel.text = getString(R.string.wallpaper_violet_label)
            UiMotion.attachSpringPress(violetThumb.thumbRoot, 0.94f)
            violetThumb.thumbRoot.setOnClickListener {
                DoomPrefs.setWallpaperChoice(this, WallpaperCatalog.DEFAULT_WALLPAPER_ID)
                updateSelectedWallpaperHighlight()
                refreshHeroWallpaperMetadata()
                loadHeroWallpaperPreview()
            }
            container.addView(violetThumb.root)
            thumbBindings[ID_VIOLET_BUILTIN] = violetThumb

            uiScope.launch {
                val bmp = withContext(Dispatchers.IO) {
                    WallpaperBitmapHelper.loadFramedDrawable(
                        context = applicationContext,
                        drawableRes = R.drawable.phantom_wallpaper_main,
                        targetWidth = 144,
                        targetHeight = 204
                    )
                }
                if (!isDestroyed && !isFinishing) {
                    violetThumb.imgWallpaperThumb.setImageBitmap(bmp)
                }
            }
        } else {
            WallpaperCatalog.builtInWallpapers.forEach { option ->
                val thumbBinding = ItemWallpaperThumbBinding.inflate(inflater, container, false)
                thumbBinding.txtWallpaperThumbLabel.text = option.label
                UiMotion.attachSpringPress(thumbBinding.thumbRoot, 0.94f)
                thumbBinding.thumbRoot.setOnClickListener {
                    DoomPrefs.setWallpaperChoice(this, option.id)
                    updateSelectedWallpaperHighlight()
                    refreshHeroWallpaperMetadata()
                    loadHeroWallpaperPreview()
                }
                container.addView(thumbBinding.root)
                thumbBindings[option.id] = thumbBinding

                uiScope.launch {
                    val bmp = withContext(Dispatchers.IO) {
                        WallpaperBitmapHelper.loadFramedDrawable(
                            context = applicationContext,
                            drawableRes = option.drawableRes,
                            targetWidth = 144,
                            targetHeight = 204
                        )
                    }
                    if (!isDestroyed && !isFinishing) {
                        thumbBinding.imgWallpaperThumb.setImageBitmap(bmp)
                    }
                }
            }
        }

        // Custom user gallery wallpaper tile
        val customBinding = ItemWallpaperThumbBinding.inflate(inflater, container, false)
        customBinding.txtWallpaperThumbLabel.text = getString(R.string.wallpaper_custom_label)
        UiMotion.attachSpringPress(customBinding.thumbRoot, 0.94f)
        customBinding.thumbRoot.setOnClickListener {
            val customPath = DoomPrefs.getCustomWallpaperPath(this)
            if (customPath != null && File(customPath).isFile) {
                DoomPrefs.setWallpaperChoice(this, WallpaperCatalog.ID_CUSTOM)
                updateSelectedWallpaperHighlight()
                refreshHeroWallpaperMetadata()
                loadHeroWallpaperPreview()
            } else {
                customWallpaperPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            }
        }
        container.addView(customBinding.root)
        thumbBindings[WallpaperCatalog.ID_CUSTOM] = customBinding

        refreshCustomWallpaperThumb()
        updateSelectedWallpaperHighlight()
    }

    private fun refreshCustomWallpaperThumb() {
        val customBinding = thumbBindings[WallpaperCatalog.ID_CUSTOM] ?: return
        val customPath = DoomPrefs.getCustomWallpaperPath(this)
        uiScope.launch {
            val bmp = withContext(Dispatchers.IO) {
                if (!customPath.isNullOrBlank()) {
                    WallpaperBitmapHelper.loadFramedFile(
                        context = applicationContext,
                        path = customPath,
                        targetWidth = 144,
                        targetHeight = 204
                    )
                } else {
                    null
                }
            }
            if (!isDestroyed && !isFinishing) {
                if (bmp != null) {
                    customBinding.imgWallpaperThumb.setImageBitmap(bmp)
                } else {
                    customBinding.imgWallpaperThumb.setImageResource(R.drawable.ic_doom_gallery)
                }
            }
        }
    }

    private fun updateSelectedWallpaperHighlight() {
        val isViolet = ThemeEngine.isVioletTheme(activeTheme)
        val rawChoice = DoomPrefs.getWallpaperChoice(this)
        val activeKey = if (isViolet && rawChoice != WallpaperCatalog.ID_CUSTOM) {
            ID_VIOLET_BUILTIN
        } else {
            rawChoice
        }
        val activeColor = ThemeEngine.parseColorSafe(
            activeTheme.accentVividHex,
            ContextCompat.getColor(this, R.color.doom_emerald_vivid)
        )
        val idleColor = ContextCompat.getColor(this, R.color.doom_text_primary)
        val selectedBg = if (isViolet) {
            R.drawable.bg_wallpaper_thumb_selected_violet
        } else {
            R.drawable.bg_wallpaper_thumb_selected
        }

        thumbBindings.forEach { (id, itemBinding) ->
            val selected = id == activeKey
            itemBinding.thumbRoot.setBackgroundResource(
                if (selected) selectedBg else R.drawable.bg_wallpaper_thumb_idle
            )
            itemBinding.txtWallpaperThumbLabel.setTextColor(if (selected) activeColor else idleColor)
        }
    }

    private fun refreshHeroWallpaperMetadata() {
        val choice = DoomPrefs.getWallpaperChoice(this)
        binding.tabHome.txtHeroSubtitle.text = if (ThemeEngine.isVioletTheme(activeTheme) && choice != WallpaperCatalog.ID_CUSTOM) {
            getString(R.string.wallpaper_violet_subtitle)
        } else {
            WallpaperCatalog.resolveSubtitle(choice)
        }
    }

    private fun updateFramingReadouts(panPercent: Int, zoomPercent: Int) {
        binding.tabHome.txtPanValue.text = getString(R.string.wallpaper_percent_format, panPercent)
        binding.tabHome.txtZoomValue.text = getString(R.string.wallpaper_percent_format, zoomPercent)
        binding.tabHome.txtHeroFramingBadge.text =
            "Cadrage : $panPercent % • Zoom $zoomPercent %"
    }

    private fun loadHeroWallpaperPreview() {
        val choice = DoomPrefs.getWallpaperChoice(this)
        val customPath = DoomPrefs.getCustomWallpaperPath(this)
        val isViolet = ThemeEngine.isVioletTheme(activeTheme)
        val overrideRes = if (isViolet) R.drawable.phantom_wallpaper_main else null

        uiScope.launch {
            val preview = withContext(Dispatchers.IO) {
                WallpaperBitmapHelper.loadPreviewBitmap(
                    context = applicationContext,
                    choiceId = choice,
                    customPath = customPath,
                    maxDim = 1080,
                    overrideBuiltInDrawableRes = overrideRes
                )
            }
            if (isDestroyed || isFinishing) {
                if (!preview.isRecycled) preview.recycle()
                return@launch
            }
            val previous = heroPreviewBitmap
            heroPreviewBitmap = preview
            binding.tabHome.imgHeroWallpaperPreview.setImageBitmap(preview)
            applyHeroPreviewMatrix()
            if (previous != null && previous !== preview && !previous.isRecycled) {
                previous.recycle()
            }
        }
    }

    private fun applyHeroPreviewMatrix() {
        val img = binding.tabHome.imgHeroWallpaperPreview
        val bmp = heroPreviewBitmap ?: return
        if (bmp.isRecycled || img.width <= 0 || img.height <= 0) return

        val transform = WallpaperFramingMath.computeCropTransform(
            sourceWidth = bmp.width,
            sourceHeight = bmp.height,
            targetWidth = img.width,
            targetHeight = img.height,
            zoom = DoomPrefs.getWallpaperZoom(this),
            panX = DoomPrefs.getWallpaperPanX(this)
        )
        heroPreviewMatrix.reset()
        heroPreviewMatrix.setScale(transform.scale, transform.scale)
        heroPreviewMatrix.postTranslate(transform.translateX, transform.translateY)
        img.imageMatrix = heroPreviewMatrix
    }

    private fun recycleHeroPreviewBitmap() {
        heroPreviewBitmap?.let {
            if (!it.isRecycled) it.recycle()
        }
        heroPreviewBitmap = null
    }

    private fun importCustomWallpaper(uri: Uri) {
        uiScope.launch {
            val dest = WallpaperBitmapHelper.customWallpaperFile(applicationContext)
            val saved = withContext(Dispatchers.IO) {
                WallpaperBitmapHelper.importSanitizedPhoto(
                    context = applicationContext,
                    uri = uri,
                    destFile = dest,
                    maxDimension = WallpaperBitmapHelper.MAX_WALLPAPER_IMPORT_DIMENSION
                )
            }
            if (saved) {
                DoomPrefs.setCustomWallpaperPath(this@MainActivity, dest.absolutePath)
                refreshCustomWallpaperThumb()
                updateSelectedWallpaperHighlight()
                refreshHeroWallpaperMetadata()
                loadHeroWallpaperPreview()
                Toast.makeText(this@MainActivity, R.string.wallpaper_custom_saved, Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this@MainActivity, R.string.wallpaper_custom_error, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun updateIntensityPills(intensity: String) {
        val home = binding.tabHome
        val isNormal = intensity == DoomPrefs.INTENSITY_NORMAL
        val onAccent = ThemeEngine.parseColorSafe(
            activeTheme.onAccentHex,
            ContextCompat.getColor(this, R.color.doom_on_emerald)
        )
        val mutedText = ContextCompat.getColor(this, R.color.doom_text_secondary)

        if (isNormal) {
            home.btnIntensityNormal.setBackgroundResource(activeTheme.ctaBgRes)
            home.btnIntensityNormal.setTextColor(onAccent)
            home.btnIntensityEco.background = null
            home.btnIntensityEco.setTextColor(mutedText)
        } else {
            home.btnIntensityEco.setBackgroundResource(activeTheme.ctaBgRes)
            home.btnIntensityEco.setTextColor(onAccent)
            home.btnIntensityNormal.background = null
            home.btnIntensityNormal.setTextColor(mutedText)
        }
    }

    private fun launchLiveWallpaperPicker() {
        val directIntent = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).apply {
            putExtra(
                WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
                ComponentName(this@MainActivity, DoomLiveWallpaperService::class.java)
            )
        }
        try {
            startActivity(directIntent)
        } catch (_: Exception) {
            try {
                Toast.makeText(this, R.string.wallpaper_live_fallback, Toast.LENGTH_SHORT).show()
                startActivity(Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER))
            } catch (_: Exception) {
                applyStaticWallpaperAsync()
            }
        }
    }

    private fun applyStaticWallpaperAsync() {
        val btn = binding.tabHome.btnApplyStaticWallpaper
        btn.isEnabled = false
        btn.alpha = 0.6f
        val choice = DoomPrefs.getWallpaperChoice(this)
        val customPath = DoomPrefs.getCustomWallpaperPath(this)
        val zoom = DoomPrefs.getWallpaperZoom(this)
        val panX = DoomPrefs.getWallpaperPanX(this)
        val overrideRes = if (ThemeEngine.isVioletTheme(activeTheme)) R.drawable.phantom_wallpaper_main else null

        uiScope.launch {
            val success = withContext(Dispatchers.IO) {
                try {
                    val metrics = resources.displayMetrics
                    val bmp = WallpaperBitmapHelper.loadFramedWallpaper(
                        context = applicationContext,
                        choiceId = choice,
                        customPath = customPath,
                        targetWidth = metrics.widthPixels.coerceAtLeast(1080),
                        targetHeight = metrics.heightPixels.coerceAtLeast(2400),
                        zoom = zoom,
                        panX = panX,
                        overrideBuiltInDrawableRes = overrideRes
                    )
                    WallpaperManager.getInstance(applicationContext).setBitmap(bmp)
                    if (!bmp.isRecycled) bmp.recycle()
                    true
                } catch (_: Exception) {
                    false
                }
            }
            btn.isEnabled = true
            btn.alpha = 1.0f
            val msgRes = if (success) {
                R.string.wallpaper_static_success
            } else {
                R.string.wallpaper_static_error
            }
            Toast.makeText(this@MainActivity, msgRes, Toast.LENGTH_LONG).show()
        }
    }

    // --- Tab 2: Icônes (Installed Auto-Detection + Style Chips + Batch Pinning + 3-Col Grid) ---

    private fun setupIconsTab() {
        val iconsTab = binding.tabIcons
        val initialFaithful = DoomPrefs.isFaithfulIconStyle(this)
        iconAdapter = IconGalleryAdapter(
            items = emptyList(),
            renderScope = uiScope,
            useFaithfulStyle = initialFaithful,
            activeTheme = activeTheme
        ) { entry ->
            handlePinIcon(entry)
        }
        iconsTab.recyclerIcons.layoutManager = GridLayoutManager(this, 3)
        iconsTab.recyclerIcons.adapter = iconAdapter

        UiMotion.attachSpringPress(iconsTab.btnFilterInstalled, 0.96f)
        UiMotion.attachSpringPress(iconsTab.btnFilterAll, 0.96f)
        UiMotion.attachSpringPress(iconsTab.btnSwitchToAllIcons, 0.95f)
        UiMotion.attachSpringPress(iconsTab.btnBatchPinFolder, 0.95f)
        UiMotion.attachSpringPress(iconsTab.btnBatchPinAll, 0.95f)
        UiMotion.attachSpringPress(iconsTab.btnBatchNext, 0.94f)
        UiMotion.attachSpringPress(iconsTab.btnBatchSkip, 0.94f)
        UiMotion.attachSpringPress(iconsTab.btnBatchStop, 0.94f)

        iconsTab.btnFilterInstalled.setOnClickListener {
            if (!showInstalledOnly) {
                showInstalledOnly = true
                updateInstalledModePills()
                refreshIconList()
            }
        }
        iconsTab.btnFilterAll.setOnClickListener {
            if (showInstalledOnly) {
                showInstalledOnly = false
                updateInstalledModePills()
                refreshIconList()
            }
        }
        iconsTab.btnSwitchToAllIcons.setOnClickListener {
            showInstalledOnly = false
            selectedFolder = null
            if (searchQuery.isNotEmpty()) {
                iconsTab.inputIconSearch.setText("")
            }
            rebuildFolderChips()
            updateInstalledModePills()
            refreshIconList()
        }

        iconsTab.btnBatchPinFolder.setOnClickListener {
            startBatchPin(BatchPinMode.FOLDER)
        }
        iconsTab.btnBatchPinAll.setOnClickListener {
            startBatchPin(BatchPinMode.ALL_INSTALLED)
        }
        iconsTab.btnBatchNext.setOnClickListener {
            advanceBatchManually(skip = false)
        }
        iconsTab.btnBatchSkip.setOnClickListener {
            advanceBatchManually(skip = true)
        }
        iconsTab.btnBatchStop.setOnClickListener {
            finishBatchPin(stoppedByUser = true)
        }

        iconsTab.inputIconSearch.doAfterTextChanged { editable ->
            searchQuery = editable?.toString().orEmpty()
            iconsTab.btnClearSearch.visibility = if (searchQuery.isNotEmpty()) View.VISIBLE else View.GONE
            refreshIconList()
        }
        iconsTab.btnClearSearch.setOnClickListener {
            iconsTab.inputIconSearch.setText("")
        }

        iconsTab.chipStyleFaithful.isChecked = initialFaithful
        iconsTab.chipStyleClassic.isChecked = !initialFaithful
        iconsTab.chipStyleFaithful.setOnClickListener {
            DoomPrefs.setIconStyle(this, DoomPrefs.ICON_STYLE_FAITHFUL)
            iconAdapter.setUseFaithfulStyle(true)
            batchSession?.let { renderBatchProgressUi(it) }
        }
        iconsTab.chipStyleClassic.setOnClickListener {
            DoomPrefs.setIconStyle(this, DoomPrefs.ICON_STYLE_CLASSIC)
            iconAdapter.setUseFaithfulStyle(false)
            batchSession?.let { renderBatchProgressUi(it) }
        }

        rebuildFolderChips()
        updateInstalledModePills()
        refreshIconList()
    }

    private fun rebuildFolderChips() {
        val iconsTab = binding.tabIcons
        val folderOptions: List<Pair<String?, String>> =
            listOf(null to getString(R.string.icon_filter_all, IconRegistry.entries.size)) +
                IconRegistry.folders.map { it to it }

        iconsTab.chipGroupFolders.removeAllViews()
        folderOptions.forEach { (folderKey, label) ->
            val chip = Chip(this).apply {
                id = View.generateViewId()
                text = label
                isCheckable = true
                isChecked = (folderKey == selectedFolder)
                chipStrokeWidth = 2f
                shapeAppearanceModel = shapeAppearanceModel.withCornerSize(48f)
                setOnClickListener {
                    selectedFolder = folderKey
                    if (searchQuery.isNotEmpty()) {
                        iconsTab.inputIconSearch.setText("")
                    } else {
                        refreshIconList()
                    }
                }
            }
            iconsTab.chipGroupFolders.addView(chip)
        }
        applyThemeToIconChips()
    }

    private fun updateInstalledModePills() {
        val iconsTab = binding.tabIcons
        val onAccent = ThemeEngine.parseColorSafe(
            activeTheme.onAccentHex,
            ContextCompat.getColor(this, R.color.doom_on_emerald)
        )
        val mutedText = ContextCompat.getColor(this, R.color.doom_text_secondary)

        if (showInstalledOnly) {
            iconsTab.btnFilterInstalled.setBackgroundResource(activeTheme.ctaBgRes)
            iconsTab.btnFilterInstalled.setTextColor(onAccent)
            iconsTab.btnFilterAll.background = null
            iconsTab.btnFilterAll.setTextColor(mutedText)
        } else {
            iconsTab.btnFilterAll.setBackgroundResource(activeTheme.ctaBgRes)
            iconsTab.btnFilterAll.setTextColor(onAccent)
            iconsTab.btnFilterInstalled.background = null
            iconsTab.btnFilterInstalled.setTextColor(mutedText)
        }
    }

    private fun resolveAllInstalledPackagesMap(): Map<String, String?> {
        val map = LinkedHashMap<String, String?>(IconRegistry.entries.size)
        for (entry in IconRegistry.entries) {
            map[entry.id] = IconRegistry.resolveInstalledPackage(this, entry)
        }
        return map
    }

    private fun refreshIconList() {
        val installedMap = resolveAllInstalledPackagesMap()
        val installedIds = installedMap.filterValues { it != null }.keys

        val iconsTab = binding.tabIcons
        iconsTab.btnFilterInstalled.text = getString(R.string.icons_mode_installed, installedIds.size)
        iconsTab.btnFilterAll.text = getString(R.string.icons_mode_all, IconRegistry.entries.size)

        val filtered = IconRegistry.filterEntries(
            query = searchQuery,
            selectedFolder = selectedFolder,
            installedOnly = showInstalledOnly,
            installedIds = installedIds
        )
        val uiItems = filtered.map { entry ->
            IconUiItem(
                entry = entry,
                installedPackage = installedMap[entry.id]
            )
        }
        iconAdapter.submitList(uiItems)

        if (uiItems.isEmpty()) {
            iconsTab.emptyIconsContainer.visibility = View.VISIBLE
            iconsTab.txtIconsEmpty.text = if (searchQuery.isNotBlank()) {
                getString(R.string.icons_empty_search)
            } else {
                getString(R.string.icons_empty_installed)
            }
            iconsTab.btnSwitchToAllIcons.visibility = if (showInstalledOnly || selectedFolder != null) {
                View.VISIBLE
            } else {
                View.GONE
            }
        } else {
            iconsTab.emptyIconsContainer.visibility = View.GONE
        }

        val folderInstalledCount = BatchPinQueue.buildFolderQueue(
            entries = IconRegistry.entries,
            selectedFolder = selectedFolder,
            installedPackagesByEntryId = installedMap
        ).size
        val allInstalledCount = BatchPinQueue.buildAllInstalledQueue(
            entries = IconRegistry.entries,
            installedPackagesByEntryId = installedMap
        ).size

        iconsTab.btnBatchPinFolder.text =
            getString(R.string.btn_batch_pin_folder, folderInstalledCount)
        iconsTab.btnBatchPinAll.text =
            getString(R.string.btn_batch_pin_all, allInstalledCount)
    }

    private fun startBatchPin(mode: BatchPinMode) {
        cancelPendingBatchAdvance()
        val installedMap = resolveAllInstalledPackagesMap()
        val queue = when (mode) {
            BatchPinMode.FOLDER -> BatchPinQueue.buildFolderQueue(
                entries = IconRegistry.entries,
                selectedFolder = selectedFolder,
                installedPackagesByEntryId = installedMap
            )
            BatchPinMode.ALL_INSTALLED -> BatchPinQueue.buildAllInstalledQueue(
                entries = IconRegistry.entries,
                installedPackagesByEntryId = installedMap
            )
        }

        if (queue.isEmpty()) {
            val emptyRes = if (mode == BatchPinMode.FOLDER) {
                R.string.batch_pin_empty_folder
            } else {
                R.string.batch_pin_empty_all
            }
            Toast.makeText(this, emptyRes, Toast.LENGTH_SHORT).show()
            return
        }

        val scopeLabel = when {
            mode == BatchPinMode.ALL_INSTALLED -> "Toutes (${queue.size})"
            selectedFolder != null -> selectedFolder!!
            else -> "Tous (${queue.size})"
        }
        batchSessionToken = System.nanoTime()
        val session = BatchPinSession(items = queue, mode = mode, scopeLabel = scopeLabel)
        batchSession = session
        binding.tabIcons.cardBatchPinProgress.visibility = View.VISIBLE
        renderBatchProgressUi(session)
        requestCurrentBatchItem(session)
    }

    private fun renderBatchProgressUi(session: BatchPinSession) {
        val iconsTab = binding.tabIcons
        val current = session.currentItem ?: return
        iconsTab.txtBatchTitle.text = getString(R.string.batch_pin_title_format, session.scopeLabel)
        iconsTab.txtBatchCounter.text = getString(
            R.string.batch_pin_counter_format,
            session.currentStepNumber,
            session.totalCount
        )
        iconsTab.progressBatchPin.max = session.totalCount.coerceAtLeast(1)
        iconsTab.progressBatchPin.progress = session.completedSteps.coerceAtMost(session.totalCount)
        val previewBmp = FaithfulIconRenderer.resolveIconBitmap(
            context = this,
            entry = current.entry,
            installedPackage = current.packageName,
            sizePx = 128,
            useFaithfulStyle = DoomPrefs.isFaithfulIconStyle(this),
            isVioletTheme = ThemeEngine.isVioletTheme(activeTheme)
        )
        iconsTab.imgBatchCurrentIcon.setImageBitmap(previewBmp)
        iconsTab.txtBatchCurrentName.text = "${current.entry.displayName} (${current.entry.folder})"
        iconsTab.txtBatchHint.text = getString(R.string.batch_pin_hint, current.entry.displayName)
    }

    private fun requestCurrentBatchItem(session: BatchPinSession) {
        val current = session.currentItem ?: run {
            finishBatchPin(stoppedByUser = false)
            return
        }
        val callbackIntent = Intent(ACTION_BATCH_PIN_CONFIRMED).apply {
            setPackage(packageName)
            putExtra(EXTRA_BATCH_ENTRY_ID, current.entry.id)
            putExtra(EXTRA_BATCH_TOKEN, batchSessionToken)
        }
        val pendingCallback = PendingIntent.getBroadcast(
            this,
            (session.currentIndex + 1000),
            callbackIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        when (val result = ShortcutPinner.pinEntry(this, current.entry, current.packageName, pendingCallback.intentSender)) {
            is ShortcutPinner.PinResult.Requested -> {
                renderBatchProgressUi(session)
            }
            is ShortcutPinner.PinResult.AppNotInstalled -> {
                val next = session.skipAndAdvance()
                if (next == null) {
                    finishBatchPin(stoppedByUser = false)
                } else {
                    renderBatchProgressUi(session)
                    requestCurrentBatchItem(session)
                }
            }
            is ShortcutPinner.PinResult.LauncherUnsupported -> {
                Toast.makeText(this, R.string.icon_launcher_unsupported, Toast.LENGTH_LONG).show()
                finishBatchPin(stoppedByUser = true)
            }
            is ShortcutPinner.PinResult.Error -> {
                Toast.makeText(this, result.message, Toast.LENGTH_SHORT).show()
                finishBatchPin(stoppedByUser = true)
            }
        }
    }

    private fun advanceBatchManually(skip: Boolean) {
        cancelPendingBatchAdvance()
        val session = batchSession ?: return
        val next = if (skip) session.skipAndAdvance() else session.markPinnedAndAdvance()
        if (next == null) {
            finishBatchPin(stoppedByUser = false)
        } else {
            renderBatchProgressUi(session)
            requestCurrentBatchItem(session)
        }
    }

    private fun finishBatchPin(stoppedByUser: Boolean) {
        cancelPendingBatchAdvance()
        val session = batchSession
        session?.stop()
        batchSession = null
        binding.tabIcons.cardBatchPinProgress.visibility = View.GONE
        if (session != null) {
            val msgRes = if (stoppedByUser) {
                R.string.batch_pin_stopped_toast
            } else {
                R.string.batch_pin_done_toast
            }
            Toast.makeText(
                this,
                getString(msgRes, session.pinnedCount, session.skippedCount),
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun cancelPendingBatchAdvance() {
        pendingAutoAdvanceRunnable?.let { batchHandler.removeCallbacks(it) }
        pendingAutoAdvanceRunnable = null
    }

    private fun handlePinIcon(entry: DoomIconEntry, explicitPackage: String? = null) {
        when (val result = ShortcutPinner.pinEntry(this, entry, explicitPackage)) {
            is ShortcutPinner.PinResult.Requested -> {
                Toast.makeText(
                    this,
                    getString(R.string.icon_pin_requested, result.appName),
                    Toast.LENGTH_LONG
                ).show()
            }
            is ShortcutPinner.PinResult.AppNotInstalled -> {
                showInstalledAppPickerDialog(entry)
            }
            is ShortcutPinner.PinResult.LauncherUnsupported -> {
                Toast.makeText(this, R.string.icon_launcher_unsupported, Toast.LENGTH_LONG).show()
            }
            is ShortcutPinner.PinResult.Error -> {
                Toast.makeText(this, result.message, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun showInstalledAppPickerDialog(entry: DoomIconEntry) {
        val pm = packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val launchables = pm.queryIntentActivities(mainIntent, 0)
            .map { resolveInfo ->
                val label = resolveInfo.loadLabel(pm).toString()
                val pkg = resolveInfo.activityInfo.packageName
                label to pkg
            }
            .distinctBy { it.second }
            .sortedBy { it.first.lowercase(Locale.FRANCE) }

        if (launchables.isEmpty()) {
            Toast.makeText(
                this,
                getString(R.string.icon_not_installed, entry.displayName),
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        val labels = launchables.map { "${it.first} (${it.second})" }.toTypedArray()
        MaterialAlertDialogBuilder(this, R.style.Theme_JkOS_Dialog)
            .setTitle(getString(R.string.icon_pick_app_title, entry.displayName))
            .setItems(labels) { _, which ->
                val chosenPkg = launchables[which].second
                DoomPrefs.setCustomIconPackage(this, entry.id, chosenPkg)
                refreshIconList()
                handlePinIcon(entry, explicitPackage = chosenPkg)
            }
            .setNegativeButton(R.string.icon_pick_app_cancel, null)
            .show()
    }

    // --- Tab 3: Widgets (Photo + Mes widgets Photo + Gallery Export + Weather + Clock + Battery) ---

    private fun setupWidgetsTab() {
        val w = binding.tabWidgets

        UiMotion.attachSpringPress(w.btnPickPhotos, 0.95f)
        UiMotion.attachSpringPress(w.btnCyclePhoto, 0.94f)
        UiMotion.attachSpringPress(w.btnClearPhotos, 0.94f)
        UiMotion.attachSpringPress(w.btnGallerySaveAll, 0.94f)
        UiMotion.attachSpringPress(w.btnSaveCity, 0.93f)

        w.switchBuiltinVisuals.isChecked = DoomPrefs.isUseBuiltInVisuals(this)
        w.switchBuiltinVisuals.setOnCheckedChangeListener { _, isChecked ->
            DoomPrefs.setUseBuiltInVisuals(this, isChecked)
            PhotoWidgetProvider.updateAllPhotoWidgets(this)
            refreshPhotosPreviewAndSummary()
        }

        w.btnPickPhotos.setOnClickListener {
            photoPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }

        w.btnCyclePhoto.setOnClickListener {
            PhotoWidgetProvider.cycleNextAndRefresh(this)
            refreshPhotosPreviewAndSummary()
        }

        w.btnClearPhotos.setOnClickListener {
            clearCustomPhotos()
        }

        w.btnGallerySaveAll.setOnClickListener {
            saveAllPhotosToGallery()
        }
        buildGalleryExportStrip()

        val loc = DoomPrefs.getWeatherLocation(this)
        w.inputWeatherCity.setText(loc.cityName)
        refreshCurrentWeatherCityLabel()

        w.btnSaveCity.setOnClickListener {
            saveWeatherCityFromInput()
        }

        w.inputWeatherCity.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH || actionId == EditorInfo.IME_ACTION_DONE) {
                saveWeatherCityFromInput()
                true
            } else {
                false
            }
        }

        refreshPhotosPreviewAndSummary()
        refreshClockAndBatteryWidgetPreviews()
    }

    private fun refreshClockAndBatteryWidgetPreviews() {
        val w = binding.tabWidgets
        val isViolet = ThemeEngine.isVioletTheme(activeTheme)
        uiScope.launch {
            val (clockBmp, batteryBmp) = withContext(Dispatchers.Default) {
                val (timeText, dateText) = LiquidGlassClockRenderer.currentTimeAndDate()
                val clk = LiquidGlassClockRenderer.renderSculptedClockBitmap(
                    timeText = timeText,
                    dateText = dateText,
                    outWidth = 348,
                    outHeight = 204,
                    isDepthHero = false,
                    isVioletTheme = isViolet
                )
                val bat = BatteryRuneRenderer.renderBatteryRuneBitmap(
                    percent = 88,
                    isCharging = true,
                    chargingLabel = "En charge",
                    outWidth = 354,
                    outHeight = 180,
                    showPercent = true,
                    isVioletTheme = isViolet
                )
                clk to bat
            }
            if (!isDestroyed && !isFinishing) {
                w.imgWidgetClockPreview.setImageBitmap(clockBmp)
                w.imgWidgetBatteryPreview.setImageBitmap(batteryBmp)
            }
        }
    }

    private fun buildGalleryExportStrip() {
        val container = binding.tabWidgets.containerGalleryExportStrip
        container.removeAllViews()
        val inflater = LayoutInflater.from(this)

        PhotoWidgetProvider.GALLERY_EXPORT_ITEMS.forEach { item ->
            val card = ItemGalleryExportThumbBinding.inflate(inflater, container, false)
            card.txtGalleryExportLabel.text = item.label
            UiMotion.attachSpringPress(card.btnGallerySaveOne, 0.93f)
            card.btnGallerySaveOne.setOnClickListener {
                saveSinglePhotoToGallery(item, card.btnGallerySaveOne)
            }
            container.addView(card.root)

            uiScope.launch {
                val bmp = withContext(Dispatchers.IO) {
                    val bias = if (item.drawableRes == R.drawable.doom_photo_01) 0.30f else 0.5f
                    WallpaperBitmapHelper.loadCenterCroppedDrawable(
                        context = applicationContext,
                        drawableRes = item.drawableRes,
                        targetWidth = 192,
                        targetHeight = 192,
                        horizontalFocusBias = bias
                    )
                }
                if (!isDestroyed && !isFinishing) {
                    card.imgGalleryExportThumb.setImageBitmap(bmp)
                }
            }
        }
    }

    private fun saveSinglePhotoToGallery(item: GalleryExporter.ExportItem, triggerView: View) {
        triggerView.isEnabled = false
        triggerView.alpha = 0.6f
        uiScope.launch {
            val result = withContext(Dispatchers.IO) {
                GalleryExporter.saveToGallery(applicationContext, item)
            }
            triggerView.isEnabled = true
            triggerView.alpha = 1.0f
            val msg = GalleryExportSpec.formatSingleSaveMessage(
                label = item.label,
                alreadyExists = result.alreadyExists,
                success = result.success
            )
            binding.tabWidgets.txtGalleryExportStatus.visibility = View.VISIBLE
            binding.tabWidgets.txtGalleryExportStatus.text = msg
            Toast.makeText(this@MainActivity, msg, Toast.LENGTH_SHORT).show()
        }
    }

    private fun saveAllPhotosToGallery() {
        val btn = binding.tabWidgets.btnGallerySaveAll
        val status = binding.tabWidgets.txtGalleryExportStatus
        val items = PhotoWidgetProvider.GALLERY_EXPORT_ITEMS
        if (items.isEmpty()) return

        btn.isEnabled = false
        btn.alpha = 0.6f
        status.visibility = View.VISIBLE
        status.text = getString(R.string.gallery_export_saving_format, 0, items.size)

        uiScope.launch {
            val result = withContext(Dispatchers.IO) {
                GalleryExporter.saveAllToGallery(applicationContext, items) { done, total ->
                    runOnUiThread {
                        if (!isDestroyed && !isFinishing) {
                            status.text = getString(R.string.gallery_export_saving_format, done, total)
                        }
                    }
                }
            }
            btn.isEnabled = true
            btn.alpha = 1.0f
            val msg = GalleryExportSpec.formatBatchSaveMessage(
                savedCount = result.savedCount,
                alreadyExistsCount = result.alreadyExistsCount,
                failedCount = result.failedCount
            )
            status.text = msg
            Toast.makeText(this@MainActivity, msg, Toast.LENGTH_LONG).show()
        }
    }

    private fun importPickedPhotos(uris: List<Uri>) {
        uiScope.launch {
            val existing = DoomPrefs.getCustomPhotoPaths(this@MainActivity)
            val remainingSlots = (WallpaperBitmapHelper.MAX_CUSTOM_PHOTOS - existing.size).coerceAtLeast(0)
            if (remainingSlots == 0) {
                Toast.makeText(
                    this@MainActivity,
                    "Limite de ${WallpaperBitmapHelper.MAX_CUSTOM_PHOTOS} photos atteinte.",
                    Toast.LENGTH_SHORT
                ).show()
                return@launch
            }

            val addedPaths = withContext(Dispatchers.IO) {
                val photoDir = File(filesDir, "doom_photos").apply { mkdirs() }
                val saved = mutableListOf<String>()
                uris.take(remainingSlots).forEachIndexed { idx, uri ->
                    val dest = File(photoDir, "user_${System.currentTimeMillis()}_$idx.jpg")
                    if (WallpaperBitmapHelper.importSanitizedPhoto(applicationContext, uri, dest)) {
                        saved += dest.absolutePath
                    }
                }
                saved
            }

            if (addedPaths.isNotEmpty()) {
                val updated = (existing + addedPaths).take(WallpaperBitmapHelper.MAX_CUSTOM_PHOTOS)
                DoomPrefs.setCustomPhotoPaths(this@MainActivity, updated)
                DoomPrefs.setCurrentPhotoIndex(this@MainActivity, 0)
                PhotoWidgetProvider.updateAllPhotoWidgets(this@MainActivity)
                refreshPhotosPreviewAndSummary()
                Toast.makeText(
                    this@MainActivity,
                    getString(R.string.photos_added_toast, addedPaths.size),
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    private fun clearCustomPhotos() {
        val existing = DoomPrefs.getCustomPhotoPaths(this)
        existing.forEach { path ->
            runCatching { File(path).delete() }
        }
        DoomPrefs.setCustomPhotoPaths(this, emptyList())
        DoomPrefs.setCurrentPhotoIndex(this, 0)
        PhotoWidgetProvider.updateAllPhotoWidgets(this)
        refreshPhotosPreviewAndSummary()
        Toast.makeText(this, R.string.photos_cleared_toast, Toast.LENGTH_SHORT).show()
    }

    private fun refreshPhotosPreviewAndSummary() {
        val customCount = DoomPrefs.getCustomPhotoPaths(this).size
        val builtInActive = if (DoomPrefs.isUseBuiltInVisuals(this) || customCount == 0) {
            PhotoWidgetProvider.BUILT_IN_VISUALS.size
        } else {
            0
        }
        binding.tabWidgets.txtPhotosSummary.text = getString(
            R.string.photos_summary_format,
            customCount,
            builtInActive
        )

        val pool = PhotoWidgetProvider.currentPool(this)
        val idx = WidgetStateHelper.safePhotoIndex(DoomPrefs.getCurrentPhotoIndex(this), pool.size)
        val activeSlot = pool.getOrNull(idx)

        uiScope.launch {
            val thumb = withContext(Dispatchers.IO) {
                loadPhotoSlotThumb(activeSlot, 260)
            }
            if (!isDestroyed && !isFinishing) {
                binding.tabWidgets.imgWidgetPhotoPreview.setImageBitmap(thumb)
            }
        }

        refreshPlacedPhotoWidgets()
    }

    private fun refreshPlacedPhotoWidgets() {
        val w = binding.tabWidgets
        val placed = PhotoWidgetProvider.getAllPlacedPhotoWidgets(this)
        w.containerPlacedPhotoWidgets.removeAllViews()

        if (placed.isEmpty()) {
            w.txtPlacedPhotoWidgetsEmpty.visibility = View.VISIBLE
            w.containerPlacedPhotoWidgets.visibility = View.GONE
            return
        }

        w.txtPlacedPhotoWidgetsEmpty.visibility = View.GONE
        w.containerPlacedPhotoWidgets.visibility = View.VISIBLE

        val isViolet = ThemeEngine.isVioletTheme(activeTheme)
        val accentVivid = ThemeEngine.parseColorSafe(
            activeTheme.accentVividHex,
            ContextCompat.getColor(this, R.color.doom_emerald_vivid)
        )
        val onAccent = ThemeEngine.parseColorSafe(
            activeTheme.onAccentHex,
            ContextCompat.getColor(this, R.color.doom_on_emerald)
        )
        val trackTint = if (isViolet) Color.parseColor("#2A113B") else ContextCompat.getColor(this, R.color.doom_emerald_dark_tint)

        val pool = PhotoWidgetProvider.currentPool(this)
        val inflater = LayoutInflater.from(this)

        placed.forEachIndexed { idx, placedWidget ->
            val row = ItemPlacedPhotoWidgetBinding.inflate(inflater, w.containerPlacedPhotoWidgets, false)
            val widgetLabel = PhotoWidgetState.formatWidgetLabel(idx + 1, placedWidget.isWide)
            val photoIndex = DoomPrefs.getWidgetPhotoIndex(this, placedWidget.appWidgetId, pool.size)
            val activeSlot = pool.getOrNull(photoIndex)

            row.txtPlacedWidgetLabel.text = widgetLabel
            row.txtPlacedWidgetPhotoName.text = photoSlotDisplayLabel(activeSlot, photoIndex)
            row.txtPlacedWidgetPhotoName.setTextColor(accentVivid)
            row.btnChooseWidgetPhoto.setBackgroundResource(activeTheme.ctaBgRes)
            row.btnChooseWidgetPhoto.setTextColor(onAccent)

            row.switchWidgetPhotoLocked.thumbTintList = ColorStateList.valueOf(accentVivid)
            row.switchWidgetPhotoLocked.trackTintList = ColorStateList.valueOf(trackTint)
            row.switchWidgetPhotoLocked.setOnCheckedChangeListener(null)
            row.switchWidgetPhotoLocked.isChecked = DoomPrefs.isWidgetPhotoLocked(this, placedWidget.appWidgetId)
            row.switchWidgetPhotoLocked.setOnCheckedChangeListener { _, isChecked ->
                DoomPrefs.setWidgetPhotoLocked(this, placedWidget.appWidgetId, isChecked)
                PhotoWidgetProvider.updateSingleWidget(this, placedWidget.appWidgetId)
            }

            UiMotion.attachSpringPress(row.btnChooseWidgetPhoto, 0.93f)
            val openPicker = View.OnClickListener {
                showPhotoPickerForWidget(placedWidget.appWidgetId, widgetLabel)
            }
            row.btnChooseWidgetPhoto.setOnClickListener(openPicker)
            row.cardPlacedWidgetThumb.setOnClickListener(openPicker)

            w.containerPlacedPhotoWidgets.addView(row.root)

            uiScope.launch {
                val thumb = withContext(Dispatchers.IO) {
                    loadPhotoSlotThumb(activeSlot, 180)
                }
                if (!isDestroyed && !isFinishing) {
                    row.imgPlacedWidgetThumb.setImageBitmap(thumb)
                }
            }
        }
    }

    private fun photoSlotDisplayLabel(slot: WidgetStateHelper.PhotoSlot?, index: Int): String =
        when (slot) {
            is WidgetStateHelper.PhotoSlot.BuiltInResource -> slot.label
            is WidgetStateHelper.PhotoSlot.CustomFile -> getString(R.string.photo_picker_custom_label, index + 1)
            null -> getString(R.string.widget_card_photo_title)
        }

    private fun loadPhotoSlotThumb(slot: WidgetStateHelper.PhotoSlot?, sizePx: Int): Bitmap =
        when (slot) {
            is WidgetStateHelper.PhotoSlot.CustomFile -> {
                WallpaperBitmapHelper.loadCenterCroppedFile(
                    applicationContext, slot.path, sizePx, sizePx
                ) ?: WallpaperBitmapHelper.loadCenterCroppedDrawable(
                    applicationContext, R.drawable.widget_photo_01, sizePx, sizePx, 0.5f
                )
            }
            is WidgetStateHelper.PhotoSlot.BuiltInResource -> {
                val bias = if (slot.resourceId == R.drawable.doom_photo_01) 0.30f else 0.5f
                WallpaperBitmapHelper.loadCenterCroppedDrawable(
                    applicationContext, slot.resourceId, sizePx, sizePx, bias
                )
            }
            null -> {
                WallpaperBitmapHelper.loadCenterCroppedDrawable(
                    applicationContext, R.drawable.widget_photo_01, sizePx, sizePx, 0.5f
                )
            }
        }

    private fun showPhotoPickerForWidget(appWidgetId: Int, widgetLabel: String) {
        val pool = PhotoWidgetProvider.currentPool(this)
        if (pool.isEmpty()) return
        val currentIndex = DoomPrefs.getWidgetPhotoIndex(this, appWidgetId, pool.size)
        val padPx = (12 * resources.displayMetrics.density).roundToInt()

        val recycler = RecyclerView(this).apply {
            layoutManager = GridLayoutManager(this@MainActivity, 3)
            setPadding(padPx, padPx, padPx, padPx)
            clipToPadding = false
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        val dialog = MaterialAlertDialogBuilder(this, R.style.Theme_JkOS_Dialog)
            .setTitle(getString(R.string.photo_picker_dialog_title, widgetLabel))
            .setView(recycler)
            .setNegativeButton(R.string.icon_pick_app_cancel, null)
            .create()

        val isViolet = ThemeEngine.isVioletTheme(activeTheme)
        val activeColor = ThemeEngine.parseColorSafe(
            activeTheme.accentVividHex,
            ContextCompat.getColor(this, R.color.doom_emerald_vivid)
        )
        val idleColor = ContextCompat.getColor(this, R.color.doom_text_primary)
        val selectedBg = if (isViolet) {
            R.drawable.bg_wallpaper_thumb_selected_violet
        } else {
            R.drawable.bg_wallpaper_thumb_selected
        }

        recycler.adapter = object : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
            override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
                val itemBinding = ItemPhotoPickerThumbBinding.inflate(
                    LayoutInflater.from(parent.context),
                    parent,
                    false
                )
                UiMotion.attachSpringPress(itemBinding.pickerThumbRoot, 0.94f)
                return object : RecyclerView.ViewHolder(itemBinding.root) {}
            }

            override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
                val itemBinding = ItemPhotoPickerThumbBinding.bind(holder.itemView)
                val slot = pool[position]
                val selected = position == currentIndex

                itemBinding.txtPickerLabel.text = photoSlotDisplayLabel(slot, position)
                itemBinding.txtPickerLabel.setTextColor(if (selected) activeColor else idleColor)
                itemBinding.pickerThumbRoot.setBackgroundResource(
                    if (selected) selectedBg else R.drawable.bg_wallpaper_thumb_idle
                )

                itemBinding.imgPickerThumb.tag = position
                itemBinding.imgPickerThumb.setImageDrawable(null)
                uiScope.launch {
                    val bmp = withContext(Dispatchers.IO) {
                        loadPhotoSlotThumb(slot, 180)
                    }
                    if (itemBinding.imgPickerThumb.tag == position && !isDestroyed && !isFinishing) {
                        itemBinding.imgPickerThumb.setImageBitmap(bmp)
                    }
                }

                itemBinding.pickerThumbRoot.setOnClickListener {
                    DoomPrefs.setWidgetPhotoIndex(this@MainActivity, appWidgetId, position, pool.size)
                    PhotoWidgetProvider.updateSingleWidget(this@MainActivity, appWidgetId)
                    dialog.dismiss()
                    refreshPlacedPhotoWidgets()
                    Toast.makeText(
                        this@MainActivity,
                        getString(R.string.photo_picker_assigned_toast, widgetLabel),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }

            override fun getItemCount(): Int = pool.size
        }

        dialog.show()
    }

    private fun refreshCurrentWeatherCityLabel() {
        val loc = DoomPrefs.getWeatherLocation(this)
        binding.tabWidgets.txtWeatherCurrentCity.text = String.format(
            Locale.FRANCE,
            getString(R.string.weather_current_city_format),
            loc.cityName,
            loc.latitude,
            loc.longitude
        )
    }

    private fun saveWeatherCityFromInput() {
        val w = binding.tabWidgets
        val raw = OpenMeteoClient.sanitizeQuery(w.inputWeatherCity.text?.toString().orEmpty())
        if (raw.isEmpty()) return

        val coords = WidgetStateHelper.parseCoordinateInput(raw)
        if (coords != null) {
            val (lat, lon) = coords
            val label = String.format(Locale.US, "%.2f, %.2f", lat, lon)
            DoomPrefs.setWeatherLocation(this, label, lat, lon)
            refreshCurrentWeatherCityLabel()
            showWeatherStatus(
                String.format(Locale.FRANCE, getString(R.string.weather_saved_format), label, lat, lon)
            )
            WeatherWidgetProvider.requestImmediateRefresh(this)
            return
        }

        w.btnSaveCity.isEnabled = false
        w.btnSaveCity.alpha = 0.6f
        showWeatherStatus(getString(R.string.weather_searching))

        uiScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { OpenMeteoClient.searchCity(raw) }
            }
            w.btnSaveCity.isEnabled = true
            w.btnSaveCity.alpha = 1.0f

            result.onSuccess { matches ->
                val first = matches.firstOrNull()
                if (first == null) {
                    showWeatherStatus(getString(R.string.weather_not_found, raw))
                } else {
                    val cityLabel = first.displayLabel()
                    DoomPrefs.setWeatherLocation(
                        this@MainActivity,
                        cityLabel,
                        first.latitude,
                        first.longitude
                    )
                    w.inputWeatherCity.setText(cityLabel)
                    refreshCurrentWeatherCityLabel()
                    showWeatherStatus(
                        String.format(
                            Locale.FRANCE,
                            getString(R.string.weather_saved_format),
                            cityLabel,
                            first.latitude,
                            first.longitude
                        )
                    )
                    WeatherWidgetProvider.requestImmediateRefresh(this@MainActivity)
                }
            }.onFailure {
                showWeatherStatus(getString(R.string.weather_network_error))
            }
        }
    }

    private fun showWeatherStatus(message: String) {
        binding.tabWidgets.txtWeatherStatus.visibility = View.VISIBLE
        binding.tabWidgets.txtWeatherStatus.text = message
    }

    // --- Tab 4: Guide (Embedded 3-Page Visual Blueprint + Reversibility + HyperOS Tips) ---

    private fun setupGuideTab() {
        val g = binding.tabGuide
        UiMotion.attachSpringPress(g.cardLayoutBlueprint, 0.97f)
        g.cardLayoutBlueprint.setOnClickListener {
            showBlueprintFullDialog()
        }
    }

    private fun showBlueprintFullDialog() {
        val scroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = true
            setBackgroundColor(ContextCompat.getColor(context, R.color.doom_bg_amoled))
            setPadding(16, 16, 16, 16)
        }
        val image = ImageView(this).apply {
            setImageResource(R.drawable.doom_layout_guide)
            adjustViewBounds = true
            scaleType = ImageView.ScaleType.FIT_CENTER
            minimumWidth = (resources.displayMetrics.widthPixels * 1.45f).toInt()
        }
        scroll.addView(image)

        MaterialAlertDialogBuilder(this, R.style.Theme_JkOS_Dialog)
            .setTitle(R.string.guide_blueprint_title)
            .setView(scroll)
            .setPositiveButton(R.string.guide_dialog_close, null)
            .show()
    }
}
