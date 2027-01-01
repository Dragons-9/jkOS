# Sources des Fonds d'Écran & Visuels — jkOS v2.0.0 (`doom_emerald`)

Toutes les images ci-dessous du thème **`doom_emerald`** ont été sélectionnées pour leur **haute résolution**, l'**absence de filigrane** et leur **origine non-IA** (affiches officielles *Avengers: Doomsday*, illustrations humaines créditées sur AlphaCoders / Wallpaper Abyss et 6 graphismes vectoriels originaux). Le thème **`phantom_violet`** est 100 % vectoriel original (`phantom_wallpaper_main.xml`).

---

## Visual Cleanliness Rule

> **For all current and future themes, keep great artwork and cleanly edit/inpaint out movie release dates, promo taglines, credits, or unnecessary text overlays; keep photo widgets free of overlay text.**

### Images nettoyées (zéro texte promo / crédits de facturation)
Toutes les dimensions natives ont été conservées afin de préserver les ancres d'écran d'accueil :
- **`doom_user_custom.jpg`** (`1080 × 1920`) : micro-ligne de crédits en bas (`y ≈ 1907–1919`) et signature floutée en bas à droite supprimées par inpainting de patchs exemplaires (roche/débris). Le lettrage iconique **`DOOM`** est conservé intact.
- **`doom_doomsday_mcu.jpg`** (`1086 × 1610`) : logo `MARVEL STUDIOS`, tagline `12.18.26 IS DOOMSDAY` + `A` Avengers et mention `© 2026 MARVEL` supprimés par inpainting harmonique.
- **`doomsday_alt_01.jpg`** (`1145 × 1527`) : logo `MARVEL STUDIOS`, date et mention `©` supprimés, cadrage élargi 3:4 sur fond noir pur AMOLED `#000000`.
- **`doomsday_alt_02.jpg`** (`1080 × 1350`) : logo `MARVEL STUDIOS`, date et mention `©` supprimés par inpainting préservant les lignes géométriques or/vert du sol.
- **`widget_photo_ironman_split.jpg`** (`1145 × 1527`) : cadrage élargi 3:4 de la moitié gauche du casque d'Iron Man (bord droit affleurant) pensé pour se jumeler côte à côte avec `doomsday_alt_01.jpg` ; sans texte ni filigrane.
- **Déjà propres (aucune retouche requise)** : `doom_wallpaper_main.jpg`, `doom_photo_01.jpg`, `doom_photo_02.jpg`, `doom_photo_03.png`, `doom_photo_04.jpg`.

---

## 1. Fond principal & Couche profondeur (`doom_user_custom`)

### `doom_user_custom.jpg` *(Fond par défaut du thème `doom_emerald`)*
- **Rôle** : Fond d'écran animé par défaut dans **jkOS v2.0.0** (`DoomLiveWallpaperService` + aperçu Accueil), avec cape animée au vent (`16×24` mesh), respiration rigide subtile, lueur des yeux du casque d'Iron Man et horloge profondeur derrière la capuche.
- **Résolution** : `1080 × 1920` (JPEG RGB, 9:16 portrait AMOLED, nettoyé).

### `doom_user_custom_fg.png` *(Masque premier plan Horloge Profondeur)*
- **Rôle** : Découpe premier plan (capuche de Doom, épaules, bras levé et casque d'Iron Man) permettant d'afficher l'horloge Liquid Glass **derrière** Docteur Doom dans `DoomLiveWallpaperService` (0 % de batterie supplémentaire : horloge mise en cache et recalculée uniquement 1 fois/minute).
- **Spécifications** : `1080 × 1920` RGBA PNG (`469 Ko`), alignement 1:1 avec `doom_user_custom.jpg`, bords anti-aliasés sans halo vert.

---

## 2. Fonds officiels MCU *Avengers: Doomsday* & Classiques 4K–5K

| Fichier | Rôle / Sujet | Résolution | Ratio | Source / Crédit | Propreté |
|---|---|---|---|---|---|
| `doom_doomsday_mcu.jpg` | Affiche teaser #3 *Avengers: Doomsday* — capuche & masque | `1086 × 1610` | `2:3` | Marvel Studios (SDCC 2026) via [Disneyphile](https://www.disneyphile.fr/affiches-officelles-avengers-doomsday-rassemblees/) | Nettoyé (0 texte promo) |
| `doomsday_alt_01.jpg` | Affiche teaser finale — gros plan masque riveté & œil émeraude (zoom arrière 3:4) | `1145 × 1527` | `3:4` | Marvel Studios (nov. 2026) | Nettoyé (0 texte promo) |
| `doomsday_alt_02.jpg` | Affiche #5 — Docteur Doom sous les vitraux émeraude & or | `1080 × 1350` | `4:5` | Marvel Studios via [IMP Awards](http://www.impawards.com/2026/avengers_doomsday_ver5.html) | Nettoyé (0 texte promo) |
| `widget_photo_ironman_split.jpg` | Demi-casque Iron Man (pendant gauche de `doomsday_alt_01.jpg`, zoom arrière 3:4) | `1145 × 1527` | `3:4` | [WallpaperAccess](https://wallpaperaccess.com/full/13545325.jpg) | Propre, 0 texte |
| `doom_wallpaper_main.jpg` | Fond classique 5K — Dr. Doom métal sombre & émeraude | `5120 × 2880` | `16:9` | [AlphaCoders #1269174](https://wall.alphacoders.com/big.php?i=1269174) (2022) | Propre, 0 texte |
| `doom_photo_01.jpg` | Portrait rapproché masque métallique & vert émeraude | `3840 × 2400` | `16:10` | **theKomixBro** via [AlphaCoders #1416974](https://wall.alphacoders.com/big.php?i=1416974) | Propre, 0 texte |
| `doom_photo_02.jpg` | Cape verte & tempête (*Doom Ascendant*) | `3840 × 2160` | `16:9` | [AlphaCoders #1417254](https://wall.alphacoders.com/big.php?i=1417254) | Propre, 0 texte |
| `doom_photo_03.png` | Portrait comics minimaliste géométrique | `4445 × 2480` | `16:9` | **BossLogic** via [AlphaCoders #935093](https://wall.alphacoders.com/big.php?i=935093) (2018) | Propre, 0 texte |
| `doom_photo_04.jpg` | Illustration comics classique sur noir AMOLED | `5333 × 3000` | `16:9` | [AlphaCoders #480571](https://wall.alphacoders.com/big.php?i=480571) (2014) | Propre, 0 texte |

---

## 3. Collection MCU Widgets Photo (`widget_photo_01` à `widget_photo_08`)

| Fichier | Sujet / Description | Résolution | Ratio | Source | Propreté |
|---|---|---|---|---|---|
| `widget_photo_01.jpg` | **Loki** entouré d'éclats vert émeraude sur noir obsidienne | `1600 × 1200` | `4:3` | [AlphaCoders #505417](https://wall.alphacoders.com/big.php?i=505417) | Propre, 0 texte |
| `widget_photo_02.jpg` | **Doctor Doom** invoquant des flammes émeraude (*Avengers: Doomsday*) | `1920 × 1080` | `16:9` | [AlphaCoders #1417710](https://wall.alphacoders.com/big.php?i=1417710) | Propre, 0 texte |
| `widget_photo_03.jpg` | **Doctor Doom** devant le vitrail Avengers `A` émeraude (*Avengers: Doomsday*) | `1920 × 1080` | `16:9` | [AlphaCoders #1412873](https://wall.alphacoders.com/big.php?i=1412873) | Propre, 0 texte |
| `widget_photo_04.jpg` | **Hulk** — visage dramatique émeraude sur obsidienne texturée | `1920 × 1200` | `16:10` | [AlphaCoders #417627](https://wall.alphacoders.com/big.php?i=417627) | Propre, 0 texte |
| `widget_photo_05.jpg` | **Ensemble officiel *Avengers: Doomsday*** (version sans texte) | `1920 × 1080` | `16:9` | [AlphaCoders #1418264](https://wall.alphacoders.com/big.php?i=1418264) | Propre, 0 texte |
| `widget_photo_06.jpg` | **Doctor Doom** tenant son masque devant les torches (affiche #2) | `1012 × 1500` | `2:3` | [IMP Awards ver2](http://www.impawards.com/2026/avengers_doomsday_ver2.html) | Nettoyé (0 texte promo) |
| `widget_photo_07.jpg` | **Doctor Doom** sur un Sentinelle abattu (affiche #19) | `1012 × 1500` | `2:3` | [IMP Awards ver19](http://www.impawards.com/2026/avengers_doomsday_ver19.html) | Nettoyé (0 texte promo) |
| `widget_photo_08.jpg` | **Magneto & Shuri** dans la tempête émeraude (affiche #21) | `1012 × 1350` | `3:4` | [IMP Awards ver21](http://www.impawards.com/2026/avengers_doomsday_ver21.html) | Nettoyé (0 texte promo) |

---

## 4. Graphismes vectoriels originaux (`widget_vec_*`)

Série de **6 illustrations vectorielles minimalistes originales** (rendu programmatique supersamplé `2×`, palette obsidienne `#040806` / émeraude `#00E676` / argent brossé / or antique, **0 texte**, **0 filigrane**) :

| Fichier | Sujet / Description | Résolution | Ratio | Origine |
|---|---|---|---|---|
| `widget_vec_doom_mask.png` | Masque riveté & capuche de **Dr. Doom** + halo émeraude | `1200 × 1200` | `1:1` | Graphisme vectoriel original |
| `widget_vec_iron_helmet.png` | Casque d'**Iron Man** fissuré + fentes oculaires émeraude | `1200 × 1200` | `1:1` | Graphisme vectoriel original |
| `widget_vec_shield_broken.png` | Bouclier étoilé de **Captain America** brisé + éclats émeraude | `1200 × 1200` | `1:1` | Graphisme vectoriel original |
| `widget_vec_avengers_a.png` | Emblème métallique **Avengers `A`** sur dégradé émeraude | `1600 × 900` | `16:9` | Graphisme vectoriel original |
| `widget_vec_loki_horns.png` | Couronne cornue de **Loki** en or antique + aura émeraude | `1200 × 1200` | `1:1` | Graphisme vectoriel original |
| `widget_vec_doom_cloak.png` | Silhouette encapuchonnée de **Dr. Doom** + faisceaux émeraude | `1600 × 900` | `16:9` | Graphisme vectoriel original |

*Total : **24 visuels sélectionnés** (18 MCU/classiques + 6 vectoriels originaux) + 1 masque de profondeur (`doom_user_custom_fg.png`) + 113 icônes `ic_doom_*.png`.*

> *Les droits d'auteur des œuvres tierces restent la propriété de leurs titulaires respectifs (Marvel Studios / artistes crédités).*
