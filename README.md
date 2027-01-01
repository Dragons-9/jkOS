# jkOS v2.2.1 — Multi-Theme AMOLED & Liquid Glass Suite for Android / HyperOS

**jkOS** est une application Android native (Kotlin, **100 % gratuite, sans pub**) conçue pour personnaliser ton écran d'accueil Android / Xiaomi HyperOS **sans remplacer le lanceur d'origine** (gestes natifs et dossiers préservés).

> **EN:** *jkOS v2.2.1 is a 100% free, multi-theme native Kotlin Android app featuring a GPU AMOLED live wallpaper with seamless DST_OUT Lock-Screen Depth Clock (refined French date, auto-detected launcher page count, smart HyperOS fallback), responsive 3D tilt + scroll parallax, HyperOS-proof dark emerald-obsidian glass icons with smart installed-app detection & batch pinning, 24 curated MCU + vector visuals with 1-tap Gallery export, and 4 sculpted Liquid Glass widget families—while keeping your stock launcher and gestures intact.*

---

## Téléchargement / Download

- **APK Release signé (v2.2.1)** : [`releases/jkOS-v2.2.1.apk`](releases/jkOS-v2.2.1.apk)
- **Versions précédentes** : [`v2.2.0`](releases/jkOS-v2.2.0.apk) · [`v2.1.0`](releases/jkOS-v2.1.0.apk) · [`v2.0.0`](releases/jkOS-v2.0.0.apk) · [`v1.2.0`](releases/jkOS-v1.2.0.apk) · [`v1.1.0`](releases/jkOS-v1.1.0.apk) · [`v1.0.0`](releases/jkOS-v1.0.0.apk)
- **Compatibilité** : Android 8.0+ (`minSdk = 26`, `targetSdk = 35`), optimisé Xiaomi HyperOS (écrans AMOLED 20:9).

---

## Nouveautés & Fonctionnalités clés (`v2.2.1`)

- **Moteur Multi-Thème (1-tap)** — Change instantanément l'interface Liquid Glass, les aurores animées, le fond d'écran animé, les icônes verre sombre et tous les widgets :
  1. **Dr. Doom — Emerald** *(défaut)* : Noir AMOLED `#050806`, vert émeraude `#00C853` / `#10E068`, cape animée `16×24` au vent, respiration subtile, lueur oculaire du casque d'Iron Man, **horloge profondeur avec date FR affinée derrière la capuche** (masquage `DST_OUT` sans couture, détection automatique du nombre de pages, repli intelligent HyperOS et mise en cache 1×/min) et 24 visuels MCU + vectoriels nettoyés.
  2. **Flammes Violettes** *(Phantom Violet)* : Aubergine obsidienne `#0C0512`, verre dépoli `#1E0B2B`, violet électrique `#A855F7` / `#9C27FF`, lueur magenta néon `#E040FB` / `#F062FF`, halos ambiants et braises néon.
  - Envie d'un 3e thème ? Voir [`THEMES.md`](THEMES.md).
- **Fond d'écran, Parallaxe 3D & Cadrage en temps réel (Accueil)** :
  - Sélecteur horizontal de fonds intégrés + **`Ma photo`** (Android Photo Picker, zéro permission stockage), aperçu portrait `20:9` en direct, **Position horizontale** (`0–100 %` + `Centrer 50 %`), **Zoom** (`100–135 %`), **Parallaxe 3D** (inclinaison du téléphone via capteur gravité/accéléromètre actif uniquement à l'écran + défilement des pages), toggle **Horloge profondeur** + **Hauteur horloge** (`13–28 %`) + sélecteur dynamique **Page de l'horloge** (`Page 1..N`, `Toutes`), rendu GPU `lockHardwareCanvas()` avec cadence batterie adaptative (`40 / 66 / 100 ms`).
- **Icônes verre sombre HyperOS + Détection auto + Épinglage en lot (`Icônes`)** :
  - Mode **`Fidèles (Auto)`** *(défaut)* qui transforme les vraies icônes d'apps en cartes verre sombre obsidienne-émeraude plein bord (`#0B2116` → `#040B07`, opaque anti-voile gris HyperOS, logo officiel lumineux émeraude-menthe ou violet/magenta, liseré net) + mode **`Classiques (Doom)`**.
  - Filtre **`Installées`** actif par défaut via `<queries>` (sans `QUERY_ALL_PACKAGES`) + bascule 1-tap vers **`Toutes`** (113 icônes organisées par dossiers : `Dock`, `Études & Pro`, `Jeux`, `Réseaux sociaux`, `Contenu`, `Google`, `Outils`, `Finance`, `Mi`, `Déplacement`, `Alimentation`…).
  - Barre **« Tout épingler »** (`Épingler ce dossier` / `Tout épingler`) avec panneau de progression (`Suivante →`, `Passer`, `Arrêter`) — **100 % réversible**, les apps d'origine restent intactes.
- **4 familles de widgets natifs Liquid Glass (6 tailles, adaptatifs au thème)** :
  - **Horloge Liquid Glass** (`4×2` & `2×2` redimensionnables, supersampling `2×`, contour extérieur pur sans trait interne)
  - **Météo Open-Meteo gratuit** (`3×1` compacte et redimensionnable en mode étendu, sans clé API, actualisation auto au réveil + 1 tap avec cooldown 60 s)
  - **Photo** (`2×2` & `4×2` sans bordure coins arrondis `24dp`, **gestion indépendante par widget** + mode **`Image fixe`**, 24 visuels MCU & vectoriels + photos perso) + **Export Galerie 1-tap** vers `Pictures/jkOS/` (zéro permission supplémentaire)
  - **Batterie Rune** (`1×1` rune seule sans `%`, `2×1`, `2×2`, redimensionnable dès `48dp`, supersampling `2×`, événementiel)
- **Sécurité durcie (Release signé RSA-4096)** :
  - `android:debuggable="false"`, `android:allowBackup="false"`, `android:usesCleartextTraffic="false"` + `network_security_config.xml`, R8 + `shrinkResources`, actions widgets isolées dans un `WidgetActionReceiver` non exporté (`android:exported="false"`), réponses HTTP Open-Meteo plafonnées à 256 Ko sans redirection, import photos validé MIME + EXIF/GPS supprimés, uniquement 3 permissions normales (`INTERNET`, `ACCESS_NETWORK_STATE`, `SET_WALLPAPER`).

---

## Guide d'installation rapide (4 étapes)

![Plan 3 pages recommandé](docs/doom_layout_guide.jpg)

1. **Installer l'APK** : Télécharge et installe [`releases/jkOS-v2.2.1.apk`](releases/jkOS-v2.2.1.apk).
2. **Choisir ton thème & cadrage** : Ouvre **jkOS → Accueil**, sélectionne **Dr. Doom — Emerald** ou **Flammes Violettes**, ajuste le cadrage si besoin, puis appuie sur **Appliquer le fond d'écran**.
3. **Épingler tes icônes** : Va dans **Icônes** (tes apps installées apparaissent automatiquement) → épingle 1 par 1 ou utilise **Épingler ce dossier / Tout épingler** et glisse-les dans tes dossiers.
4. **Ajouter tes widgets** : Pince l'écran d'accueil → **Widgets** → **jkOS** et place Horloge, Météo, Photo et Batterie.

---

## Compilation depuis les sources / Build from Source

```bash
cd android
./gradlew testDebugUnitTest assembleRelease
```

> Les variables d'environnement `DOOM_KEYSTORE_PATH`, `DOOM_KEYSTORE_PASSWORD`, `DOOM_KEY_ALIAS` et `DOOM_KEY_PASSWORD` (ou un fichier local `android/keystore.properties` ignoré par Git) sont utilisées pour signer le build release.

## Crédits visuels / Artwork Credits

Voir [`assets/SOURCES.md`](assets/SOURCES.md) pour la *Visual Cleanliness Rule* et les crédits des 24 visuels non-IA + masque de profondeur utilisés dans le thème `doom_emerald`. Le thème `phantom_violet` est 100 % vectoriel original.
