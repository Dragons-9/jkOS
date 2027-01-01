# jkOS — Multi-Theme AMOLED & Liquid Glass Suite for Android / HyperOS

**jkOS** est une application Android native (Kotlin, **100 % gratuite, sans pub, sans clé API, respectueuse de la vie privée**) conçue pour personnaliser ton écran d'accueil Android / Xiaomi HyperOS **sans remplacer le lanceur d'origine** (gestes natifs et dossiers préservés).

> **EN:** *jkOS is a 100% free, privacy-first, multi-theme native Kotlin Android app bringing a Liquid Glass AMOLED interface, battery-safe live wallpaper, smart installed-app shortcut pinning, and 5 native widget families—while keeping your stock launcher and gestures intact.*

---

## Téléchargement / Download

- **APK Release signé (v1.0.0)** : [`releases/jkOS-v1.0.0.apk`](releases/jkOS-v1.0.0.apk)
- **Compatibilité** : Android 8.0+ (`minSdk = 26`, `targetSdk = 35`), optimisé Xiaomi HyperOS (écrans AMOLED 20:9).

---

## Fonctionnalités clés / Key Features

- **Moteur Multi-Thème (1-tap)** — Change instantanément l'interface Liquid Glass, les aurores animées, le fond d'écran animé et les widgets :
  1. **Dr. Doom — Emerald** *(défaut)* : Noir AMOLED `#050806`, vert émeraude `#00C853` / `#10E068`, runes de Latvérie & braises émeraude.
  2. **Flammes Violettes** *(Phantom Violet)* : Aubergine obsidienne `#0C0512`, verre dépoli `#1E0B2B`, violet électrique `#A855F7` / `#9C27FF` et lueur magenta néon `#E040FB` / `#F062FF`.
  - Envie d'un 3e thème ? Voir [`THEMES.md`](THEMES.md).
- **Détection intelligente des apps installées (Vie privée d'abord)** :
  - L'onglet **Icônes** filtre par défaut sur **`Installées`** via `PackageManager` (`<queries>`, sans `QUERY_ALL_PACKAGES`) afin que chaque utilisateur ne voie que ses propres apps présentes sur l'appareil, avec un bouton 1-tap pour explorer **`Toutes`** (113 icônes organisées par dossiers : `Dock`, `Études & Pro`, `Jeux`, `Réseaux sociaux`, `Contenu`, `Google`, `Outils`, `Finance`, `Mi`, `Déplacement`, `Alimentation`…).
- **5 familles de widgets natifs (7 tailles)** :
  - **Horloge** (`4×2` & `2×2`, `TextClock` natif 0 % batterie)
  - **Météo Open-Meteo gratuit** (`4×2`, sans clé API, actualisation auto au réveil 30 min en mode Normal / 60 min en mode Éco avec plancher 5 min + 1 tap avec cooldown 60 s)
  - **Cadre Photo** (`2×2` & `4×2`, photos perso via Android Photo Picker sans permission stockage + 4 visuels intégrés)
  - **Réacteur Batterie** (`2×2` / `2×1`, événementiel, zéro service permanent)
  - **Raccourci Gemini & Quotas** (`2×1`, optionnel, compteur manuel local `+1 / ↺`)
- **Sécurité durcie (Release signé)** :
  - `android:debuggable="false"`, `android:allowBackup="false"`, `android:usesCleartextTraffic="false"` + `network_security_config.xml`, R8 + `shrinkResources`, actions widgets isolées dans un `WidgetActionReceiver` non exporté (`android:exported="false"`), réponses HTTP Open-Meteo plafonnées à 256 Ko sans redirection, import photos validé MIME + EXIF/GPS supprimés, uniquement 3 permissions normales (`INTERNET`, `ACCESS_NETWORK_STATE`, `SET_WALLPAPER`).

---

## Guide d'installation rapide (5 étapes, < 10 min)

![Plan 3 pages recommandé](docs/doom_layout_guide.jpg)

1. **Installer l'APK** : Télécharge et installe [`releases/jkOS-v1.0.0.apk`](releases/jkOS-v1.0.0.apk).
2. **Choisir ton thème** : Ouvre **jkOS → Accueil**, sélectionne **Dr. Doom — Emerald** ou **Flammes Violettes**, puis appuie sur **Appliquer le fond d'écran**.
3. **Épingler tes icônes** : Va dans **Icônes** (tes apps installées apparaissent automatiquement) → appuie sur **+ Épingler** et glisse-les dans tes dossiers.
4. **Ajouter tes widgets** : Pince l'écran d'accueil → **Widgets** → **jkOS** et place Horloge, Météo, Photo et Batterie.
5. **Astuces HyperOS (optionnel)** :
   - Si une icône épinglée n'apparaît pas : *Paramètres → Applications → jkOS → Autres autorisations → Raccourcis sur l'écran d'accueil*.
   - Pour une météo toujours à jour : *Paramètres → Applications → jkOS → Économiseur de batterie → Pas de restriction*.

---

## Compilation depuis les sources / Build from Source

```bash
cd android
./gradlew testDebugUnitTest assembleRelease
```

> Les variables d'environnement `DOOM_KEYSTORE_PATH`, `DOOM_KEYSTORE_PASSWORD`, `DOOM_KEY_ALIAS` et `DOOM_KEY_PASSWORD` (ou un fichier local `android/keystore.properties` ignoré par Git) sont utilisées pour signer le build release.

## Crédits visuels / Artwork Credits

Voir [`assets/SOURCES.md`](assets/SOURCES.md) pour les crédits des visuels non-IA utilisés dans le thème optionnel `doom_emerald`. Le thème `phantom_violet` est 100 % vectoriel original.
