package com.example.system

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.provider.ContactsContract
import android.provider.MediaStore
import android.provider.Settings
import androidx.core.content.ContextCompat
import java.text.Normalizer

data class InstalledAppInfo(
    val packageName: String,
    val label: String
)

data class ContactMatch(
    val displayName: String,
    val phoneNumber: String
)

sealed interface PhoneActionResult {
    data class Launched(val messageTr: String) : PhoneActionResult
    data class AppNotInstalled(val appName: String, val messageTr: String) : PhoneActionResult
    data class NeedsPermission(val permission: String, val messageTr: String) : PhoneActionResult
    data class Failed(val messageTr: String) : PhoneActionResult
}

class AndroidActionExecutor(private val context: Context) {

    fun isNetworkConnected(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun getInstalledLaunchableApps(): List<InstalledAppInfo> {
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = pm.queryIntentActivities(mainIntent, 0)
        return resolveInfos
            .mapNotNull { info ->
                val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                val label = info.loadLabel(pm)?.toString()?.trim().orEmpty()
                if (label.isBlank() || pkg == context.packageName) null
                else InstalledAppInfo(pkg, label)
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }

    fun isPackageInstalled(packageName: String): Boolean {
        return try {
            context.packageManager.getPackageInfo(packageName, 0)
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }

    fun openApp(requestedName: String): PhoneActionResult {
        val normalizedReq = normalizeTr(requestedName)
        if (normalizedReq.isBlank()) {
            return PhoneActionResult.Failed("Hangi uygulamayı açmamı istediğinizi anlayamadım.")
        }

        // Known package aliases for fast, reliable native resolution
        val knownAliases = listOf(
            listOf("youtube", "yutub", "yt") to ("YouTube" to "com.google.android.youtube"),
            listOf("spotify", "spotifay") to ("Spotify" to "com.spotify.music"),
            listOf("whatsapp", "vatsap", "wp") to ("WhatsApp" to "com.whatsapp"),
            listOf("harita", "maps", "google maps", "haritalar") to ("Google Maps" to "com.google.android.apps.maps"),
            listOf("chrome", "krom", "tarayici") to ("Chrome" to "com.android.chrome"),
            listOf("instagram", "insta") to ("Instagram" to "com.instagram.android"),
            listOf("gmail", "eposta", "mail") to ("Gmail" to "com.google.android.gm"),
            listOf("takvim", "calendar") to ("Takvim" to "com.google.android.calendar"),
            listOf("saat", "alarm", "clock") to ("Saat" to "com.google.android.deskclock")
        )

        for ((aliases, target) in knownAliases) {
            if (aliases.any { normalizedReq.contains(it) }) {
                val (displayName, pkg) = target
                val resolvedPkg = if (pkg == "com.whatsapp" && !isPackageInstalled(pkg) && isPackageInstalled("com.whatsapp.w4b")) {
                    "com.whatsapp.w4b"
                } else pkg
                return launchPackage(resolvedPkg, displayName)
            }
        }

        if (normalizedReq.contains("kamera") || normalizedReq.contains("camera")) {
            return openCamera()
        }
        if (normalizedReq.contains("ayar") || normalizedReq.contains("settings")) {
            return openSettings("general")
        }

        // Fuzzy match against all installed launchable apps
        val apps = getInstalledLaunchableApps()
        val exact = apps.firstOrNull { normalizeTr(it.label) == normalizedReq }
        val startsWith = apps.firstOrNull { normalizeTr(it.label).startsWith(normalizedReq) }
        val contains = apps.firstOrNull {
            val normLabel = normalizeTr(it.label)
            normLabel.contains(normalizedReq) || normalizedReq.contains(normLabel)
        }
        val matched = exact ?: startsWith ?: contains

        return if (matched != null) {
            launchPackage(matched.packageName, matched.label)
        } else {
            PhoneActionResult.AppNotInstalled(
                requestedName,
                "$requestedName uygulaması cihazınızda yüklü görünmüyor."
            )
        }
    }

    private fun launchPackage(packageName: String, displayName: String): PhoneActionResult {
        if (!isPackageInstalled(packageName)) {
            return PhoneActionResult.AppNotInstalled(
                displayName,
                "$displayName uygulaması cihazınızda yüklü değil."
            )
        }
        val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
            ?: return PhoneActionResult.Failed("$displayName uygulaması başlatılamadı.")
        return startIntentSafely(launchIntent, "$displayName başlatılıyor.")
    }

    fun searchYouTube(query: String): PhoneActionResult {
        val ytPkg = "com.google.android.youtube"
        if (!isPackageInstalled(ytPkg)) {
            return PhoneActionResult.AppNotInstalled(
                "YouTube",
                "YouTube uygulaması cihazınızda yüklü görünmüyor. Tarayıcı yerine yerel YouTube uygulaması bulunamadı."
            )
        }
        val searchIntent = Intent(Intent.ACTION_SEARCH).apply {
            setPackage(ytPkg)
            putExtra("query", query)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return if (searchIntent.resolveActivity(context.packageManager) != null) {
            startIntentSafely(searchIntent, "YouTube'da \"$query\" için arama yapılıyor.")
        } else {
            val fallbackUri = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://www.youtube.com/results?search_query=${Uri.encode(query)}")
            ).apply {
                setPackage(ytPkg)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startIntentSafely(fallbackUri, "YouTube'da \"$query\" için arama yapılıyor.")
        }
    }

    fun openYouTubeChannel(channelName: String): PhoneActionResult {
        val ytPkg = "com.google.android.youtube"
        if (!isPackageInstalled(ytPkg)) {
            return PhoneActionResult.AppNotInstalled(
                "YouTube",
                "YouTube uygulaması cihazınızda yüklü görünmüyor."
            )
        }
        val cleanHandle = channelName.trim().replace(" ", "").removePrefix("@")
        val handleIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://www.youtube.com/@$cleanHandle")
        ).apply {
            setPackage(ytPkg)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return if (handleIntent.resolveActivity(context.packageManager) != null) {
            startIntentSafely(handleIntent, "YouTube'da $channelName kanalı açılıyor.")
        } else {
            searchYouTube(channelName)
        }
    }

    fun searchSpotify(query: String): PhoneActionResult {
        val spotifyPkg = "com.spotify.music"
        if (!isPackageInstalled(spotifyPkg)) {
            return PhoneActionResult.AppNotInstalled(
                "Spotify",
                "Spotify uygulaması cihazınızda yüklü görünmüyor."
            )
        }
        val uriIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("spotify:search:${Uri.encode(query)}")
        ).apply {
            setPackage(spotifyPkg)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return if (uriIntent.resolveActivity(context.packageManager) != null) {
            startIntentSafely(uriIntent, "Spotify'da \"$query\" aranıyor.")
        } else {
            val playSearchIntent = Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).apply {
                setPackage(spotifyPkg)
                putExtra(MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/*")
                putExtra("query", query)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startIntentSafely(playSearchIntent, "Spotify'da \"$query\" aranıyor.")
        }
    }

    fun hasContactsPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun findContactPhone(recipientName: String): ContactMatch? {
        if (!hasContactsPermission() || recipientName.isBlank()) return null
        val targetNorm = normalizeTr(recipientName)
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        )
        val matches = mutableListOf<ContactMatch>()
        context.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            projection,
            null,
            null,
            null
        )?.use { cursor ->
            val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
            val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
            while (cursor.moveToNext()) {
                val name = cursor.getString(nameIdx)?.trim().orEmpty()
                val num = cursor.getString(numIdx)?.trim().orEmpty()
                if (name.isNotBlank() && num.isNotBlank()) {
                    val normName = normalizeTr(name)
                    if (normName == targetNorm || normName.contains(targetNorm) || targetNorm.contains(normName)) {
                        matches.add(ContactMatch(name, num))
                    }
                }
            }
        }
        return matches.firstOrNull { normalizeTr(it.displayName) == targetNorm } ?: matches.firstOrNull()
    }

    fun openWhatsAppWithPreparedMessage(phoneNumber: String?, message: String): PhoneActionResult {
        val waPkg = when {
            isPackageInstalled("com.whatsapp") -> "com.whatsapp"
            isPackageInstalled("com.whatsapp.w4b") -> "com.whatsapp.w4b"
            else -> return PhoneActionResult.AppNotInstalled(
                "WhatsApp",
                "WhatsApp cihazınızda yüklü görünmüyor."
            )
        }

        val cleanDigits = phoneNumber?.filter { it.isDigit() || it == '+' }.orEmpty()
        if (cleanDigits.isNotBlank()) {
            val formattedDigits = when {
                cleanDigits.startsWith("+") -> cleanDigits.drop(1)
                cleanDigits.startsWith("0") && cleanDigits.length == 11 -> "9$cleanDigits"
                cleanDigits.length == 10 && cleanDigits.startsWith("5") -> "90$cleanDigits"
                else -> cleanDigits
            }
            val waUrl = "https://api.whatsapp.com/send?phone=$formattedDigits&text=${Uri.encode(message)}"
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(waUrl)).apply {
                setPackage(waPkg)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (intent.resolveActivity(context.packageManager) != null) {
                return startIntentSafely(
                    intent,
                    "WhatsApp sohbeti hazırlanan mesajla açıldı. Gönderimi onaylamak için WhatsApp içindeki gönder düğmesine dokunun."
                )
            }
        }

        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            setPackage(waPkg)
            putExtra(Intent.EXTRA_TEXT, message)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return startIntentSafely(
            sendIntent,
            "WhatsApp mesaj paylaşım ekranı metinle açıldı. Alıcıyı seçip gönderimi tamamlayabilirsiniz."
        )
    }

    fun openCamera(): PhoneActionResult {
        val intent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return startIntentSafely(intent, "Kamera uygulaması açılıyor.")
    }

    fun searchMaps(query: String): PhoneActionResult {
        val mapsPkg = "com.google.android.apps.maps"
        val geoUri = Uri.parse("geo:0,0?q=${Uri.encode(query)}")
        val intent = Intent(Intent.ACTION_VIEW, geoUri).apply {
            if (isPackageInstalled(mapsPkg)) {
                setPackage(mapsPkg)
            }
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return startIntentSafely(intent, "Google Maps'te \"$query\" aranıyor.")
    }

    fun openSettings(section: String): PhoneActionResult {
        val action = when (normalizeTr(section)) {
            "wifi", "wi-fi", "internet", "ag" -> Settings.ACTION_WIFI_SETTINGS
            "bluetooth", "bt" -> Settings.ACTION_BLUETOOTH_SETTINGS
            "sound", "ses" -> Settings.ACTION_SOUND_SETTINGS
            "display", "ekran", "parlaklik" -> Settings.ACTION_DISPLAY_SETTINGS
            "app", "uygulama", "izin", "permissions" -> Settings.ACTION_APPLICATION_DETAILS_SETTINGS
            else -> Settings.ACTION_SETTINGS
        }
        val intent = if (action == Settings.ACTION_APPLICATION_DETAILS_SETTINGS) {
            Intent(action, Uri.fromParts("package", context.packageName, null))
        } else {
            Intent(action)
        }.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return startIntentSafely(intent, "Android sistem ayarları açılıyor.")
    }

    private fun startIntentSafely(intent: Intent, successMessage: String): PhoneActionResult {
        return try {
            if (intent.resolveActivity(context.packageManager) != null) {
                context.startActivity(intent)
                PhoneActionResult.Launched(successMessage)
            } else {
                PhoneActionResult.Failed("Bu işlemi gerçekleştirecek uygun bir uygulama veya ekran bulunamadı.")
            }
        } catch (e: Exception) {
            PhoneActionResult.Failed("İşlem başlatılırken hata oluştu: ${e.localizedMessage ?: "Bilinmeyen hata"}")
        }
    }

    private fun normalizeTr(input: String): String {
        val mapped = input
            .replace('ı', 'i')
            .replace('İ', 'i')
            .replace('ğ', 'g')
            .replace('Ğ', 'g')
            .replace('ü', 'u')
            .replace('Ü', 'u')
            .replace('ş', 's')
            .replace('Ş', 's')
            .replace('ö', 'o')
            .replace('Ö', 'o')
            .replace('ç', 'c')
            .replace('Ç', 'c')
        val decomposed = Normalizer.normalize(mapped, Normalizer.Form.NFD)
        return decomposed.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "").lowercase().trim()
    }
}
