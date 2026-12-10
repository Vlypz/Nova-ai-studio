package com.vlypz.nova

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri

object DeviceActions {
    fun execute(context: Context, command: String): String? {
        val normalized = command.trim()
        val lower = normalized.lowercase()
        if (lower == "buka chrome" || lower == "open chrome") {
            return launchPackage(context, "com.android.chrome", "Chrome", "https://www.google.com")
        }
        if (lower == "buka gmail" || lower == "open gmail") {
            val intent = context.packageManager.getLaunchIntentForPackage("com.google.android.gm")
            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                return "Gmail berhasil dibuka."
            }
            return try {
                context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                "Aplikasi email yang tersedia berhasil dibuka."
            } catch (_: ActivityNotFoundException) {
                "Tidak ada aplikasi email yang tersedia."
            }
        }
        val url = when {
            lower.startsWith("buka https://") -> normalized.substringAfter("buka ")
            lower.startsWith("buka http://") -> normalized.substringAfter("buka ")
            lower.startsWith("open https://") -> normalized.substringAfter("open ")
            lower.startsWith("open http://") -> normalized.substringAfter("open ")
            else -> null
        }
        if (url != null) {
            return try {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                "Permintaan membuka website dikirim ke browser."
            } catch (_: ActivityNotFoundException) {
                "Tidak ada browser yang dapat membuka alamat tersebut."
            }
        }
        return null
    }

    private fun launchPackage(context: Context, packageName: String, label: String, fallbackUrl: String?): String {
        val intent = context.packageManager.getLaunchIntentForPackage(packageName)
        if (intent != null) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            return label + " berhasil dibuka."
        }
        if (fallbackUrl != null) {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(fallbackUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return label + " tidak ditemukan; browser dibuka sebagai alternatif."
        }
        return "Aplikasi " + label + " tidak ditemukan di HP ini."
    }
}
