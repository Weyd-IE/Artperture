package com.artperture.app.io

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.os.Build

data class GalleryAppOption(
    val packageName: String,
    val label: String,
)

enum class ResolvedPickerStrategy {
    SYSTEM_DEFAULT,
    ALWAYS_ASK_PICK,
    ALWAYS_ASK_GET_CONTENT,
    PACKAGE_PICK,
    PACKAGE_GET_CONTENT,
}

object GalleryAppPreference {
    private const val PREFS_NAME = "artperture_settings"
    private const val KEY_GALLERY_PACKAGE = "gallery_app_package"

    const val ALWAYS_ASK_SENTINEL = "__always_ask__"

    fun getSelectedPackage(context: Context): String? =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_GALLERY_PACKAGE, null)
            ?.takeIf { it.isNotBlank() }

    fun setSelectedPackage(context: Context, packageName: String?) {
        val editor = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
        if (packageName.isNullOrBlank()) {
            editor.remove(KEY_GALLERY_PACKAGE)
        } else {
            editor.putString(KEY_GALLERY_PACKAGE, packageName)
        }
        editor.apply()
    }

    fun getDisplayName(selectedPackage: String?, installedApps: List<GalleryAppOption>): String =
        when (selectedPackage) {
            null -> "System Default"
            ALWAYS_ASK_SENTINEL -> "Always Ask"
            else -> installedApps.firstOrNull { it.packageName == selectedPackage }?.label
                ?: "$selectedPackage (Not installed)"
        }

    fun queryInstalledGalleryApps(context: Context): List<GalleryAppOption> {
        val pm = context.packageManager
        val selfPkg = context.packageName
        val byPackage = LinkedHashMap<String, GalleryAppOption>()

        val intents = listOf(
            Intent(Intent.ACTION_PICK).setType("image/*"),
            defaultGetContentIntent(),
        )

        for (intent in intents) {
            val resolved = queryActivities(pm, intent)
            for (info in resolved) {
                val pkg = info.activityInfo?.packageName ?: continue
                if (pkg == selfPkg || pkg in byPackage) continue
                val label = runCatching { info.loadLabel(pm).toString().trim() }
                    .getOrNull()
                    ?.takeIf { it.isNotEmpty() }
                    ?: pkg
                byPackage[pkg] = GalleryAppOption(packageName = pkg, label = label)
            }
        }

        return byPackage.values.sortedBy { it.label.lowercase() }
    }

    fun buildPickImageIntent(context: Context): Intent {
        val pm = context.packageManager
        val selected = getSelectedPackage(context)
        val hasAnyPick = queryActivities(pm, Intent(Intent.ACTION_PICK).setType("image/*")).isNotEmpty()
        val pkgSupportsPick = selected != null && selected != ALWAYS_ASK_SENTINEL &&
            Intent(Intent.ACTION_PICK).setType("image/*").setPackage(selected).resolveActivity(pm) != null
        val pkgSupportsGetContent = selected != null && selected != ALWAYS_ASK_SENTINEL &&
            defaultGetContentIntent().setPackage(selected).resolveActivity(pm) != null

        return when (
            chooseStrategy(
                selectedPackage = selected,
                hasAnyPickHandler = hasAnyPick,
                packageSupportsPick = pkgSupportsPick,
                packageSupportsGetContent = pkgSupportsGetContent,
            )
        ) {
            ResolvedPickerStrategy.SYSTEM_DEFAULT -> defaultGetContentIntent()
            ResolvedPickerStrategy.ALWAYS_ASK_PICK ->
                Intent.createChooser(Intent(Intent.ACTION_PICK).setType("image/*"), "Choose gallery app")
            ResolvedPickerStrategy.ALWAYS_ASK_GET_CONTENT ->
                Intent.createChooser(defaultGetContentIntent(), "Choose gallery app")
            ResolvedPickerStrategy.PACKAGE_PICK ->
                Intent(Intent.ACTION_PICK).setType("image/*").setPackage(selected)
            ResolvedPickerStrategy.PACKAGE_GET_CONTENT ->
                defaultGetContentIntent().setPackage(selected)
        }
    }

    fun defaultGetContentIntent(): Intent =
        Intent(Intent.ACTION_GET_CONTENT)
            .setType("image/*")
            .addCategory(Intent.CATEGORY_OPENABLE)

    internal fun chooseStrategy(
        selectedPackage: String?,
        hasAnyPickHandler: Boolean,
        packageSupportsPick: Boolean,
        packageSupportsGetContent: Boolean,
    ): ResolvedPickerStrategy = when {
        selectedPackage.isNullOrBlank() -> ResolvedPickerStrategy.SYSTEM_DEFAULT
        selectedPackage == ALWAYS_ASK_SENTINEL ->
            if (hasAnyPickHandler) ResolvedPickerStrategy.ALWAYS_ASK_PICK
            else ResolvedPickerStrategy.ALWAYS_ASK_GET_CONTENT
        packageSupportsPick -> ResolvedPickerStrategy.PACKAGE_PICK
        packageSupportsGetContent -> ResolvedPickerStrategy.PACKAGE_GET_CONTENT
        else -> ResolvedPickerStrategy.SYSTEM_DEFAULT
    }

    private fun queryActivities(pm: PackageManager, intent: Intent): List<ResolveInfo> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(
                intent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()),
            )
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
        }
}
