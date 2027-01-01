package com.jkos.app

import android.animation.AnimatorSet
import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.View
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
import com.google.android.material.chip.Chip
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.jkos.app.data.DoomPrefs
import com.jkos.app.data.OpenMeteoClient
import com.jkos.app.data.WidgetStateHelper
import com.jkos.app.databinding.ActivityMainBinding
import com.jkos.app.icons.DoomIconEntry
import com.jkos.app.icons.IconGalleryAdapter
import com.jkos.app.icons.IconRegistry
import com.jkos.app.icons.IconUiItem
import com.jkos.app.icons.ShortcutPinner
import com.jkos.app.theme.ThemeEngine
import com.jkos.app.theme.ThemePack
import com.jkos.app.ui.UiMotion
import com.jkos.app.wallpaper.DoomLiveWallpaperService
import com.jkos.app.wallpaper.WallpaperBitmapHelper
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

/**
 * jkOS v1.0.0 — Privacy-First, Multi-Theme Liquid Glass Companion App.
 * - Multi-theme engine (`doom_emerald` + `phantom_violet`) with 1-tap switching across UI, wallpaper, and widgets.
 * - Smart auto-detection of installed apps (`Installées` active by default vs `Toutes`, zero extra permissions).
 * - 4 focused tabs (`Accueil`, `Icônes`, `Widgets`, `Guide`), animated aurora backdrop, zero API keys.
 */
class MainActivity : AppCompatActivity() {

    companion object {
        private const val TAB_HOME = 0
        private const val TAB_ICONS = 1
        private const val TAB_WIDGETS = 2
        private const val TAB_GUIDE = 3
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

    private val photoPickerLauncher = registerForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(10)
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            importPickedPhotos(uris)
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
    }

    override fun onPause() {
        binding.liquidBackdrop.pause()
        ctaAuraAnimator?.cancel()
        ctaAuraAnimator = null
        super.onPause()
    }

    override fun onDestroy() {
        uiScope.cancel()
        super.onDestroy()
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

        val accentVivid = ThemeEngine.parseColorSafe(theme.accentVividHex, ContextCompat.getColor(this, R.color.doom_emerald_vivid))
        val onAccent = ThemeEngine.parseColorSafe(theme.onAccentHex, ContextCompat.getColor(this, R.color.doom_on_emerald))

        // 1. Animated Liquid Glass aurora backdrop
        binding.liquidBackdrop.applyTheme(theme)

        // 2. Floating nav active indicator + active icon tint
        binding.navActiveIndicator.setBackgroundResource(theme.navIndicatorRes)
        updateNavTintColors(activeTab)

        // 3. Accueil theme selector highlight + Hero preview + CTA
        val home = binding.tabHome
        val isDoom = theme.id == ThemeEngine.THEME_DOOM_EMERALD
        home.cardThemeDoom.setBackgroundResource(
            if (isDoom) R.drawable.bg_liquid_nav_indicator else R.drawable.bg_liquid_icon_tile
        )
        home.cardThemeViolet.setBackgroundResource(
            if (!isDoom) R.drawable.bg_violet_nav_indicator else R.drawable.bg_liquid_icon_tile
        )

        home.txtThemeSelectorTitle.setTextColor(accentVivid)
        home.txtHeroKicker.text = theme.heroKicker
        home.txtHeroKicker.setTextColor(accentVivid)
        home.txtHeroTitle.text = theme.heroTitle
        home.txtStepsTitle.setTextColor(accentVivid)

        home.viewCtaAura.setBackgroundResource(theme.ctaAuraRes)
        home.btnApplyLiveWallpaper.setBackgroundResource(theme.ctaBgRes)
        home.btnApplyLiveWallpaper.setTextColor(onAccent)
        home.btnApplyStaticWallpaper.setBackgroundResource(theme.pillOutlineRes)
        home.btnApplyStaticWallpaper.setTextColor(accentVivid)

        // 4. Widgets & Icons primary buttons
        binding.tabWidgets.btnPickPhotos.setBackgroundResource(theme.ctaBgRes)
        binding.tabWidgets.btnPickPhotos.setTextColor(onAccent)
        binding.tabWidgets.btnSaveCity.setBackgroundResource(theme.ctaBgRes)
        binding.tabWidgets.btnSaveCity.setTextColor(onAccent)
        binding.tabIcons.btnSwitchToAllIcons.setBackgroundResource(theme.ctaBgRes)
        binding.tabIcons.btnSwitchToAllIcons.setTextColor(onAccent)

        updateIntensityPills(DoomPrefs.getAnimationIntensity(this))
        updateInstalledModePills()
        if (::iconAdapter.isInitialized) {
            iconAdapter.setActiveTheme(theme)
        }

        // Reload Hero wallpaper preview asynchronously for the active theme
        uiScope.launch {
            val preview = withContext(Dispatchers.IO) {
                WallpaperBitmapHelper.loadCenterCroppedDrawable(
                    context = applicationContext,
                    drawableRes = theme.wallpaperDrawableRes,
                    targetWidth = 760,
                    targetHeight = 500,
                    horizontalFocusBias = theme.wallpaperFocusBias
                )
            }
            home.imgHeroWallpaperPreview.setImageBitmap(preview)
        }

        if (showToast) {
            val toastMsg = if (theme.id == ThemeEngine.THEME_PHANTOM_VIOLET) {
                getString(R.string.theme_switched_violet_hint)
            } else {
                getString(R.string.theme_switched_emerald_hint)
            }
            Toast.makeText(this, toastMsg, Toast.LENGTH_LONG).show()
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
        } else if (tabIndex == TAB_ICONS) {
            refreshIconList()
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

    // --- Tab 1: Accueil (Theme Selector + Wallpaper Hero + Compact Controls + 3-Step Jump) ---

    private fun setupHomeTab() {
        val home = binding.tabHome

        UiMotion.attachSpringPress(home.cardThemeDoom, 0.96f)
        UiMotion.attachSpringPress(home.cardThemeViolet, 0.96f)
        UiMotion.attachSpringPress(home.btnApplyLiveWallpaper, 0.95f)
        UiMotion.attachSpringPress(home.btnApplyStaticWallpaper, 0.94f)
        UiMotion.attachSpringPress(home.btnIntensityEco, 0.94f)
        UiMotion.attachSpringPress(home.btnIntensityNormal, 0.94f)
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

        home.rowStepWallpaper.setOnClickListener { launchLiveWallpaperPicker() }
        home.rowStepIcons.setOnClickListener { selectTab(TAB_ICONS, animate = true) }
        home.rowStepWidgets.setOnClickListener { selectTab(TAB_WIDGETS, animate = true) }
    }

    private fun updateIntensityPills(intensity: String) {
        val home = binding.tabHome
        val isNormal = intensity == DoomPrefs.INTENSITY_NORMAL
        val onAccent = ThemeEngine.parseColorSafe(activeTheme.onAccentHex, ContextCompat.getColor(this, R.color.doom_on_emerald))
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
        val themeSnapshot = activeTheme
        btn.isEnabled = false
        btn.alpha = 0.6f
        uiScope.launch {
            val success = withContext(Dispatchers.IO) {
                try {
                    val metrics = resources.displayMetrics
                    val bmp = WallpaperBitmapHelper.loadCenterCroppedDrawable(
                        context = applicationContext,
                        drawableRes = themeSnapshot.wallpaperDrawableRes,
                        targetWidth = metrics.widthPixels.coerceAtLeast(1080),
                        targetHeight = metrics.heightPixels.coerceAtLeast(2400),
                        horizontalFocusBias = themeSnapshot.wallpaperFocusBias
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

    // --- Tab 2: Icônes (Smart Installed Auto-Detection + Search + Folder Chips) ---

    private fun setupIconsTab() {
        val iconsTab = binding.tabIcons
        iconAdapter = IconGalleryAdapter(emptyList(), activeTheme) { entry ->
            handlePinIcon(entry)
        }
        iconsTab.recyclerIcons.layoutManager = GridLayoutManager(this, 3)
        iconsTab.recyclerIcons.adapter = iconAdapter

        UiMotion.attachSpringPress(iconsTab.btnFilterInstalled, 0.96f)
        UiMotion.attachSpringPress(iconsTab.btnFilterAll, 0.96f)
        UiMotion.attachSpringPress(iconsTab.btnSwitchToAllIcons, 0.95f)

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

        iconsTab.inputIconSearch.doAfterTextChanged { editable ->
            searchQuery = editable?.toString().orEmpty()
            iconsTab.btnClearSearch.visibility = if (searchQuery.isNotEmpty()) View.VISIBLE else View.GONE
            refreshIconList()
        }

        iconsTab.btnClearSearch.setOnClickListener {
            iconsTab.inputIconSearch.setText("")
        }

        rebuildFolderChips()
        updateInstalledModePills()
        refreshIconList()
    }

    private fun rebuildFolderChips() {
        val iconsTab = binding.tabIcons
        val emerald = ContextCompat.getColor(this, R.color.doom_emerald_vivid)
        val glassSurface = ContextCompat.getColor(this, R.color.doom_glass_tile)
        val textPrimary = ContextCompat.getColor(this, R.color.doom_text_primary)
        val onEmerald = ContextCompat.getColor(this, R.color.doom_on_emerald)

        val chipBgStates = ColorStateList(
            arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
            intArrayOf(emerald, glassSurface)
        )
        val chipTextStates = ColorStateList(
            arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
            intArrayOf(onEmerald, textPrimary)
        )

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
                chipBackgroundColor = chipBgStates
                setTextColor(chipTextStates)
                chipStrokeWidth = 2f
                chipStrokeColor = ColorStateList.valueOf(ContextCompat.getColor(context, R.color.doom_glass_rim))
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
    }

    private fun updateInstalledModePills() {
        val iconsTab = binding.tabIcons
        val onAccent = ThemeEngine.parseColorSafe(activeTheme.onAccentHex, ContextCompat.getColor(this, R.color.doom_on_emerald))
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

    private fun refreshIconList() {
        val resolvedById = mutableMapOf<String, String?>()
        val installedIds = mutableSetOf<String>()
        for (entry in IconRegistry.entries) {
            val pkg = IconRegistry.resolveInstalledPackage(this, entry)
            resolvedById[entry.id] = pkg
            if (pkg != null) installedIds += entry.id
        }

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
                installedPackage = resolvedById[entry.id]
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

    // --- Tab 3: Widgets (Visual Cards: Photo Preview + Weather City + Clock/Battery/Gemini) ---

    private fun setupWidgetsTab() {
        val w = binding.tabWidgets

        UiMotion.attachSpringPress(w.btnPickPhotos, 0.95f)
        UiMotion.attachSpringPress(w.btnCyclePhoto, 0.94f)
        UiMotion.attachSpringPress(w.btnClearPhotos, 0.94f)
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
                when (activeSlot) {
                    is WidgetStateHelper.PhotoSlot.CustomFile -> {
                        WallpaperBitmapHelper.loadCenterCroppedFile(
                            applicationContext, activeSlot.path, 260, 260
                        ) ?: WallpaperBitmapHelper.loadCenterCroppedDrawable(
                            applicationContext, R.drawable.doom_photo_01, 260, 260, 0.30f
                        )
                    }
                    is WidgetStateHelper.PhotoSlot.BuiltInResource -> {
                        val bias = if (activeSlot.resourceId == R.drawable.doom_photo_01) 0.30f else 0.5f
                        WallpaperBitmapHelper.loadCenterCroppedDrawable(
                            applicationContext, activeSlot.resourceId, 260, 260, bias
                        )
                    }
                    null -> {
                        WallpaperBitmapHelper.loadCenterCroppedDrawable(
                            applicationContext, R.drawable.doom_photo_01, 260, 260, 0.30f
                        )
                    }
                }
            }
            binding.tabWidgets.imgWidgetPhotoPreview.setImageBitmap(thumb)
        }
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

    // --- Tab 4: Guide (Embedded 3-Page Visual Blueprint + HyperOS Tips) ---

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
