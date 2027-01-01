package com.jkos.app.icons

import android.content.Context
import android.content.pm.PackageManager
import androidx.annotation.DrawableRes
import com.jkos.app.R
import com.jkos.app.data.DoomPrefs

/**
 * Complete jkOS Icon Pack catalog (113 entries organized by privacy-safe folders).
 * Supports automatic installed-app detection, HyperOS multi-package resolution,
 * and optional user-chosen package bindings stored in [DoomPrefs].
 */
data class DoomIconEntry(
    val id: String,
    val displayName: String,
    val folder: String,
    val category: String,
    val packageCandidates: List<String>,
    @DrawableRes val drawableRes: Int
)

object IconRegistry {

    val entries: List<DoomIconEntry> = listOf(
        DoomIconEntry("dock_01", "Téléphone", "Dock", "Communication", listOf("com.google.android.dialer", "com.android.contacts", "com.android.dialer"), R.drawable.ic_doom_phone),
        DoomIconEntry("dock_02", "WhatsApp", "Dock", "Communication", listOf("com.whatsapp"), R.drawable.ic_doom_whatsapp),
        DoomIconEntry("dock_03", "Discord", "Dock", "Communication", listOf("com.discord"), R.drawable.ic_doom_discord),
        DoomIconEntry("dock_04", "Appareil photo", "Dock", "Média", listOf("com.android.camera", "com.google.android.GoogleCamera"), R.drawable.ic_doom_camera),
        DoomIconEntry("p2_01", "Google Play Store", "Page 2", "Boutique", listOf("com.android.vending"), R.drawable.ic_doom_play_store),
        DoomIconEntry("p2_02", "Sécurité (Xiaomi)", "Page 2", "Système", listOf("com.miui.securitycenter"), R.drawable.ic_doom_security),
        DoomIconEntry("p2_03", "Galerie (Xiaomi)", "Page 2", "Média", listOf("com.miui.gallery", "com.google.android.apps.photos"), R.drawable.ic_doom_gallery),
        DoomIconEntry("p2_04", "Messages (Google)", "Page 2", "Communication", listOf("com.google.android.apps.messaging", "com.android.mms"), R.drawable.ic_doom_messages),
        DoomIconEntry("p3_01", "Assistant Google", "Page 3", "IA", listOf("com.google.android.apps.googleassistant"), R.drawable.ic_doom_assistant),
        DoomIconEntry("p3_02", "Gestionnaire de fichiers", "Page 3", "Système", listOf("com.mi.android.globalFileexplorer"), R.drawable.ic_doom_file_manager),
        DoomIconEntry("p3_03", "Paramètres", "Page 3", "Système", listOf("com.android.settings"), R.drawable.ic_doom_settings),
        DoomIconEntry("p3_04", "Musique (Xiaomi)", "Page 3", "Média", listOf("com.miui.player"), R.drawable.ic_doom_music),
        DoomIconEntry("p3_05", "France Identité", "Page 3", "Administratif", listOf("fr.gouv.franceidentite"), R.drawable.ic_doom_france_identite),
        DoomIconEntry("p3_06", "Notes (Xiaomi)", "Page 3", "Productivité", listOf("com.miui.notes"), R.drawable.ic_doom_notes),
        DoomIconEntry("jeux_01", "Clash Royale", "Jeux", "Jeux", listOf("com.supercell.clashroyale"), R.drawable.ic_doom_clash_royale),
        DoomIconEntry("jeux_02", "Roblox", "Jeux", "Jeux", listOf("com.roblox.client"), R.drawable.ic_doom_roblox),
        DoomIconEntry("jeux_03", "Random Dice", "Jeux", "Jeux", listOf("com.percent.royaldice"), R.drawable.ic_doom_random_dice),
        DoomIconEntry("jeux_04", "Mo.co", "Jeux", "Jeux", listOf("com.supercell.moco"), R.drawable.ic_doom_moco),
        DoomIconEntry("jeux_05", "Brawl Stars", "Jeux", "Jeux", listOf("com.supercell.brawlstars"), R.drawable.ic_doom_brawl_stars),
        DoomIconEntry("jeux_06", "Clash of Clans", "Jeux", "Jeux", listOf("com.supercell.clashofclans"), R.drawable.ic_doom_clash_of_clans),
        DoomIconEntry("jeux_07", "Pokémon TCG Pocket", "Jeux", "Jeux", listOf("jp.pokemon.pokemontcgp"), R.drawable.ic_doom_pokemon_tcgp),
        DoomIconEntry("jeux_08", "Pocket City 2", "Jeux", "Jeux", listOf("com.codebrewgames.pocketcity2"), R.drawable.ic_doom_pocket_city_2),
        DoomIconEntry("jeux_09", "Zombie Catchers", "Jeux", "Jeux", listOf("fi.twomenandadog.zombiecatchers"), R.drawable.ic_doom_zombie_catchers),
        DoomIconEntry("pro_01", "Microsoft Teams", "Études & Pro", "Pro", listOf("com.microsoft.teams"), R.drawable.ic_doom_teams),
        DoomIconEntry("pro_02", "NetYpareo / Ypareo", "Études & Pro", "Études", listOf("com.ymag.ypareo"), R.drawable.ic_doom_ypareo),
        DoomIconEntry("pro_03", "Microsoft Outlook", "Études & Pro", "Pro", listOf("com.microsoft.office.outlook"), R.drawable.ic_doom_outlook),
        DoomIconEntry("pro_04", "Portail / Authenticator", "Études & Pro", "Sécurité", emptyList(), R.drawable.ic_doom_authenticator),
        DoomIconEntry("soc_01", "Facebook", "Réseaux sociaux", "Réseaux sociaux", listOf("com.facebook.katana"), R.drawable.ic_doom_facebook),
        DoomIconEntry("soc_02", "Instagram", "Réseaux sociaux", "Réseaux sociaux", listOf("com.instagram.android"), R.drawable.ic_doom_instagram),
        DoomIconEntry("soc_03", "Snapchat", "Réseaux sociaux", "Réseaux sociaux", listOf("com.snapchat.android"), R.drawable.ic_doom_snapchat),
        DoomIconEntry("soc_04", "X", "Réseaux sociaux", "Réseaux sociaux", listOf("com.twitter.android"), R.drawable.ic_doom_x),
        DoomIconEntry("cnt_01", "YouTube", "Contenu", "Vidéo", listOf("com.google.android.youtube"), R.drawable.ic_doom_youtube),
        DoomIconEntry("cnt_02", "TikTok", "Contenu", "Vidéo", listOf("com.zhiliaoapp.musically"), R.drawable.ic_doom_tiktok),
        DoomIconEntry("cnt_03", "Netflix", "Contenu", "Vidéo", listOf("com.netflix.mediaclient"), R.drawable.ic_doom_netflix),
        DoomIconEntry("cnt_04", "Twitch", "Contenu", "Vidéo", listOf("tv.twitch.android.app"), R.drawable.ic_doom_twitch),
        DoomIconEntry("cnt_05", "Opera Browser", "Contenu", "Web", listOf("com.opera.browser"), R.drawable.ic_doom_opera),
        DoomIconEntry("cnt_06", "Prime Video", "Contenu", "Vidéo", listOf("com.amazon.avod.thirdpartyclient"), R.drawable.ic_doom_prime_video),
        DoomIconEntry("cnt_07", "Amazon Music", "Contenu", "Audio", listOf("com.amazon.mp3"), R.drawable.ic_doom_amazon_music),
        DoomIconEntry("cnt_08", "Spotify", "Contenu", "Audio", listOf("com.spotify.music"), R.drawable.ic_doom_spotify),
        DoomIconEntry("cnt_09", "Plex", "Contenu", "Vidéo", listOf("com.plexapp.android"), R.drawable.ic_doom_plex),
        DoomIconEntry("goo_01", "Google", "Google", "Google", listOf("com.google.android.googlequicksearchbox"), R.drawable.ic_doom_google),
        DoomIconEntry("goo_02", "Gmail", "Google", "Communication", listOf("com.google.android.gm"), R.drawable.ic_doom_gmail),
        DoomIconEntry("goo_03", "Google Maps", "Google", "Navigation", listOf("com.google.android.apps.maps"), R.drawable.ic_doom_google_maps),
        DoomIconEntry("goo_04", "Google Drive", "Google", "Cloud", listOf("com.google.android.apps.docs"), R.drawable.ic_doom_google_drive),
        DoomIconEntry("goo_05", "Google Docs", "Google", "Bureautique", listOf("com.google.android.apps.docs.editors.docs"), R.drawable.ic_doom_google_docs),
        DoomIconEntry("goo_06", "Google Traduction", "Google", "Langues", listOf("com.google.android.apps.translate"), R.drawable.ic_doom_google_translate),
        DoomIconEntry("goo_07", "Google Agenda", "Google", "Productivité", listOf("com.google.android.calendar"), R.drawable.ic_doom_google_calendar),
        DoomIconEntry("goo_08", "Google Gemini", "Google", "IA", listOf("com.google.android.apps.bard", "com.google.android.googlequicksearchbox"), R.drawable.ic_doom_gemini),
        DoomIconEntry("goo_09", "Google Home", "Google", "Domotique", listOf("com.google.android.apps.chromecast.app"), R.drawable.ic_doom_google_home),
        DoomIconEntry("goo_10", "Google Chrome", "Google", "Web", listOf("com.android.chrome", "com.mi.globalbrowser", "org.mozilla.firefox", "com.brave.browser"), R.drawable.ic_doom_chrome),
        DoomIconEntry("goo_11", "Contacts", "Google", "Communication", listOf("com.google.android.contacts"), R.drawable.ic_doom_contacts),
        DoomIconEntry("goo_12", "Google Photos", "Google", "Média", listOf("com.google.android.apps.photos"), R.drawable.ic_doom_google_photos),
        DoomIconEntry("goo_13", "App Google en arche A", "Google", "Google", emptyList(), R.drawable.ic_doom_google_arch_a),
        DoomIconEntry("goo_14", "YouTube Music", "Google", "Audio", listOf("com.google.android.apps.youtube.music"), R.drawable.ic_doom_youtube_music),
        DoomIconEntry("goo_15", "Google One", "Google", "Cloud", listOf("com.google.android.apps.subscriptions.red"), R.drawable.ic_doom_google_one),
        DoomIconEntry("goo_16", "Google Sheets", "Google", "Bureautique", listOf("com.google.android.apps.docs.editors.sheets"), R.drawable.ic_doom_google_sheets),
        DoomIconEntry("goo_17", "Google Slides", "Google", "Bureautique", listOf("com.google.android.apps.docs.editors.slides"), R.drawable.ic_doom_google_slides),
        DoomIconEntry("goo_18", "App Google 3 arcs", "Google", "Google", emptyList(), R.drawable.ic_doom_google_arcs),
        DoomIconEntry("goo_19", "Google TV", "Google", "Vidéo", listOf("com.google.android.videos"), R.drawable.ic_doom_google_tv),
        DoomIconEntry("goo_20", "Google Meet", "Google", "Communication", listOf("com.google.android.apps.tachyon"), R.drawable.ic_doom_google_meet),
        DoomIconEntry("goo_21", "Files by Google", "Google", "Fichiers", listOf("com.google.android.apps.nbu.files"), R.drawable.ic_doom_files_google),
        DoomIconEntry("goo_22", "App Google cible", "Google", "Sécurité", listOf("com.google.android.apps.adm"), R.drawable.ic_doom_google_target),
        DoomIconEntry("goo_23", "Gestionnaire de mots de passe", "Google", "Sécurité", listOf("com.google.android.gms"), R.drawable.ic_doom_password_manager),
        DoomIconEntry("out_01", "ChatGPT", "Outils", "IA", listOf("com.openai.chatgpt"), R.drawable.ic_doom_chatgpt),
        DoomIconEntry("out_02", "Horloge (Xiaomi)", "Outils", "Outils", listOf("com.android.deskclock", "com.google.android.deskclock"), R.drawable.ic_doom_clock),
        DoomIconEntry("out_03", "Calculatrice (Xiaomi)", "Outils", "Outils", listOf("com.miui.calculator", "com.google.android.calculator"), R.drawable.ic_doom_calculator),
        DoomIconEntry("out_04", "Scanner (Xiaomi)", "Outils", "Outils", listOf("com.xiaomi.scanner"), R.drawable.ic_doom_scanner),
        DoomIconEntry("out_05", "Nothing X", "Outils", "Audio", listOf("com.nothing.smartcenter"), R.drawable.ic_doom_nothing_x),
        DoomIconEntry("out_06", "App montagne/route", "Outils", "Loisirs", emptyList(), R.drawable.ic_doom_mountain_route),
        DoomIconEntry("out_07", "NordVPN", "Outils", "Sécurité", listOf("com.nordvpn.android"), R.drawable.ic_doom_nordvpn),
        DoomIconEntry("out_08", "Enregistreur (Xiaomi)", "Outils", "Audio", listOf("com.android.soundrecorder"), R.drawable.ic_doom_recorder),
        DoomIconEntry("out_09", "Boussole (Xiaomi)", "Outils", "Outils", listOf("com.miui.compass"), R.drawable.ic_doom_compass),
        DoomIconEntry("out_10", "Télécommande Mi", "Outils", "Outils", listOf("com.duokan.phone.remotecontroller"), R.drawable.ic_doom_mi_remote),
        DoomIconEntry("fin_01", "Google Wallet", "Finance", "Finance", listOf("com.google.android.apps.walletnfcrel"), R.drawable.ic_doom_wallet),
        DoomIconEntry("fin_02", "Revolut", "Finance", "Finance", listOf("com.revolut.revolut"), R.drawable.ic_doom_revolut),
        DoomIconEntry("fin_03", "App finance double vague", "Finance", "Finance", emptyList(), R.drawable.ic_doom_finance_wave),
        DoomIconEntry("fin_04", "Caisse d'Épargne (Banxo)", "Finance", "Finance", listOf("com.caisseepargne.android.mobilebanking"), R.drawable.ic_doom_banxo),
        DoomIconEntry("fin_05", "Finary", "Finance", "Finance", listOf("com.finary.app"), R.drawable.ic_doom_finary),
        DoomIconEntry("mi_01", "Mi Home", "Mi", "Domotique", listOf("com.xiaomi.smarthome"), R.drawable.ic_doom_mi_home),
        DoomIconEntry("mi_02", "Mi Store", "Mi", "Boutique", listOf("com.mi.global.shop"), R.drawable.ic_doom_mi_store),
        DoomIconEntry("mi_03", "Téléchargements", "Mi", "Système", listOf("com.android.providers.downloads.ui"), R.drawable.ic_doom_downloads),
        DoomIconEntry("mi_04", "Services et commentaires", "Mi", "Support", listOf("com.miui.miservice"), R.drawable.ic_doom_mi_service),
        DoomIconEntry("mi_05", "ShareMe", "Mi", "Transfert", listOf("com.xiaomi.midrop"), R.drawable.ic_doom_shareme),
        DoomIconEntry("mi_06", "Thèmes (Xiaomi)", "Mi", "Personnalisation", listOf("com.android.thememanager"), R.drawable.ic_doom_themes),
        DoomIconEntry("mi_07", "GetApps", "Mi", "Boutique", listOf("com.xiaomi.mipicks"), R.drawable.ic_doom_getapps),
        DoomIconEntry("mi_08", "Navigateur Mi", "Mi", "Web", listOf("com.mi.globalbrowser"), R.drawable.ic_doom_mi_browser),
        DoomIconEntry("mi_09", "Messages (Xiaomi)", "Mi", "Communication", listOf("com.android.mms", "com.google.android.apps.messaging"), R.drawable.ic_doom_mi_messages),
        DoomIconEntry("mi_10", "New Home", "Mi", "Système", emptyList(), R.drawable.ic_doom_new_home),
        DoomIconEntry("plus_01", "Amazon Shopping", "Plus d'applications", "Shopping", listOf("com.amazon.mShop.android.shopping"), R.drawable.ic_doom_amazon),
        DoomIconEntry("plus_02", "App étoile violette", "Plus d'applications", "Divers", emptyList(), R.drawable.ic_doom_star_app),
        DoomIconEntry("plus_03", "App M rouge", "Plus d'applications", "Divers", emptyList(), R.drawable.ic_doom_m_app),
        DoomIconEntry("plus_04", "WordReference", "Plus d'applications", "Langues", listOf("com.wordreference"), R.drawable.ic_doom_wordreference),
        DoomIconEntry("plus_05", "App engrenage bleu", "Plus d'applications", "Outils", emptyList(), R.drawable.ic_doom_gear_app),
        DoomIconEntry("plus_06", "App astérisque", "Plus d'applications", "Services", emptyList(), R.drawable.ic_doom_asterisk_app),
        DoomIconEntry("plus_07", "La Poste", "Plus d'applications", "Services", listOf("fr.laposte.laposte"), R.drawable.ic_doom_la_poste),
        DoomIconEntry("plus_08", "App électroménager", "Plus d'applications", "Domotique", emptyList(), R.drawable.ic_doom_appliance),
        DoomIconEntry("plus_09", "WPS Office", "Plus d'applications", "Bureautique", listOf("cn.wps.moffice_eng"), R.drawable.ic_doom_wps_office),
        DoomIconEntry("plus_10", "HP Smart", "Plus d'applications", "Imprimante", listOf("com.hp.printercontrol"), R.drawable.ic_doom_hp_smart),
        DoomIconEntry("plus_11", "App caméra IP", "Plus d'applications", "Sécurité", emptyList(), R.drawable.ic_doom_ip_camera),
        DoomIconEntry("plus_12", "Game Turbo", "Plus d'applications", "Jeux", listOf("com.xiaomi.gamecenter.sdk.service"), R.drawable.ic_doom_game_turbo),
        DoomIconEntry("dep_01", "Uber", "Déplacement", "Déplacement", listOf("com.ubercab"), R.drawable.ic_doom_uber),
        DoomIconEntry("dep_02", "Dott", "Déplacement", "Déplacement", listOf("com.ridedott.rider"), R.drawable.ic_doom_dott),
        DoomIconEntry("dep_03", "App ailes trottinette", "Déplacement", "Déplacement", emptyList(), R.drawable.ic_doom_scooter_wings),
        DoomIconEntry("dep_04", "Lime", "Déplacement", "Déplacement", listOf("com.limebike"), R.drawable.ic_doom_lime),
        DoomIconEntry("dep_05", "Île-de-France Mobilités", "Déplacement", "Déplacement", listOf("com.applidium.vianavigo"), R.drawable.ic_doom_idfm),
        DoomIconEntry("dep_06", "App compteur trottinette", "Déplacement", "Déplacement", emptyList(), R.drawable.ic_doom_scooter_meter),
        DoomIconEntry("dep_07", "Tickets ÎDFM (raccourci)", "Déplacement", "Déplacement", listOf("com.applidium.vianavigo"), R.drawable.ic_doom_idfm_tickets),
        DoomIconEntry("ali_01", "Uber Eats", "Alimentation", "Alimentation", listOf("com.ubercab.eats"), R.drawable.ic_doom_uber_eats),
        DoomIconEntry("ali_02", "Izly", "Alimentation", "Alimentation", listOf("com.s_money.izly"), R.drawable.ic_doom_izly),
        DoomIconEntry("ali_03", "Wolt", "Alimentation", "Alimentation", listOf("com.wolt.android"), R.drawable.ic_doom_wolt),
        DoomIconEntry("ali_04", "McDonald's France", "Alimentation", "Alimentation", listOf("com.mcdonalds.mobileapp"), R.drawable.ic_doom_mcdonalds),
        DoomIconEntry("ali_05", "App vache violette", "Alimentation", "Alimentation", emptyList(), R.drawable.ic_doom_food_mascot),
        DoomIconEntry("ali_06", "App p pois colorés", "Alimentation", "Alimentation", emptyList(), R.drawable.ic_doom_food_p)
    )

    val folders: List<String> = entries.map { it.folder }.distinct()

    /**
     * Resolves user-bound package override first, then first installed candidate package.
     */
    fun resolveInstalledPackage(context: Context, entry: DoomIconEntry): String? {
        val pm = context.packageManager
        val overridePkg = DoomPrefs.getCustomIconPackage(context, entry.id)
        if (!overridePkg.isNullOrBlank() && pm.getLaunchIntentForPackage(overridePkg) != null) {
            return overridePkg
        }
        return resolveInstalledPackage(pm, entry)
    }

    fun resolveInstalledPackage(pm: PackageManager, entry: DoomIconEntry): String? {
        for (pkg in entry.packageCandidates) {
            if (pm.getLaunchIntentForPackage(pkg) != null) {
                return pkg
            }
        }
        return null
    }

    /**
     * Filters icons by installed-only toggle, instant accent-tolerant search query
     * (across all folders when non-blank), or selected folder when query is blank.
     */
    fun filterEntries(
        query: String,
        selectedFolder: String?,
        installedOnly: Boolean = false,
        installedIds: Set<String> = emptySet()
    ): List<DoomIconEntry> {
        val base = if (installedOnly) {
            entries.filter { it.id in installedIds }
        } else {
            entries
        }
        val trimmed = normalizeForSearch(query)
        if (trimmed.isNotEmpty()) {
            return base.filter { entry ->
                normalizeForSearch(entry.displayName).contains(trimmed) ||
                    normalizeForSearch(entry.folder).contains(trimmed) ||
                    normalizeForSearch(entry.category).contains(trimmed)
            }
        }
        return if (selectedFolder == null) {
            base
        } else {
            base.filter { it.folder == selectedFolder }
        }
    }

    private fun normalizeForSearch(raw: String): String {
        val decomposed = java.text.Normalizer.normalize(raw.trim().lowercase(java.util.Locale.FRANCE), java.text.Normalizer.Form.NFD)
        return decomposed.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
    }
}
