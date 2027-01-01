# Ajouter un nouveau thème à jkOS / Adding a New Theme

L'architecture multi-thème de **jkOS** est centralisée dans [`ThemePack.kt`](android/app/src/main/java/com/jkos/app/theme/ThemePack.kt) et [`ThemeEngine.kt`](android/app/src/main/java/com/jkos/app/theme/ThemeEngine.kt).

## Thèmes intégrés (v2.0.0)

| ID | Nom affiché | Palette AMOLED & Accents | Effets Live Wallpaper |
| --- | --- | --- | --- |
| `doom_emerald` *(défaut)* | **Dr. Doom — Emerald** | `#050806` • Émeraude `#00C853` / `#10E068` | Cape animée `16×24`, horloge profondeur derrière la capuche, brume & étincelles émeraude |
| `phantom_violet` | **Flammes Violettes** *(Phantom Violet)* | `#0C0512` • Verre `#1E0B2B` • Violet `#A855F7` / `#9C27FF` • Magenta `#E040FB` / `#F062FF` | Halos électriques violet-magenta + braises néon |

---

## Comment ajouter un 3e thème en quelques minutes

1. **Ajouter les ressources graphiques** dans `android/app/src/main/res/` :
   - Un fond d'écran haute résolution (PNG/JPG dans `drawable-nodpi/` ou `VectorDrawable` dans `drawable/`), ex. `cyber_cyan_wallpaper.jpg`.
   - Des drawables Liquid Glass assortis (`bg_cyan_cta.xml`, `bg_cyan_cta_aura.xml`, `bg_cyan_nav_indicator.xml`, `bg_cyan_pill_outline.xml`, `bg_widget_liquid_glass_cyan.xml`).
2. **Déclarer un `ThemePack`** dans [`ThemeEngine.kt`](android/app/src/main/java/com/jkos/app/theme/ThemeEngine.kt) :
   ```kotlin
   val cyberCyan = ThemePack(
       id = "cyber_cyan",
       displayName = "Cyber Cyan",
       subtitle = "Néon Glace • AMOLED",
       heroKicker = "THÈME ACTIF • CYBER CYAN",
       heroTitle = "Cyber Cyan",
       widgetBrandTag = "jkOS • CYBER CYAN",
       bgColorHex = "#030A0F",
       glassFillHex = "#0B1D29",
       accentPrimaryHex = "#00E5FF",
       accentVividHex = "#18FFFF",
       textPrimaryHex = "#ECFAFF",
       textSecondaryHex = "#9AD3E0",
       onAccentHex = "#021218",
       orb1Rgb = Triple(0, 229, 255),
       orb2Rgb = Triple(24, 255, 255),
       orb3Rgb = Triple(0, 145, 234),
       wallpaperDrawableRes = R.drawable.cyber_cyan_wallpaper,
       wallpaperFocusBias = 0.50f,
       ctaBgRes = R.drawable.bg_cyan_cta,
       ctaAuraRes = R.drawable.bg_cyan_cta_aura,
       pillOutlineRes = R.drawable.bg_cyan_pill_outline,
       navIndicatorRes = R.drawable.bg_cyan_nav_indicator,
       widgetFrameRes = R.drawable.bg_widget_liquid_glass_cyan,
       liveEffectStyle = LiveEffectStyle.PHANTOM_VIOLET_FLAMES
   )
   ```
3. **L'enregistrer dans `ThemeEngine.themes`** :
   ```kotlin
   val themes: List<ThemePack> = listOf(doomEmerald, phantomViolet, cyberCyan)
   ```
4. **Ajouter la carte de sélection** dans `tab_home.xml` et son clic dans `MainActivity.setupHomeTab()`, puis lancer :
   ```bash
   cd android && ./gradlew testDebugUnitTest assembleRelease
   ```
   `LiquidBackdropView`, le Live Wallpaper (`DoomLiveWallpaperService`), les icônes verre clair et les 4 familles de widgets s'adaptent automatiquement au nouveau `ThemePack`.
