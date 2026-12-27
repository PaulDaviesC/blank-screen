package com.blankscreen.data

object AppCatalog {
    fun withoutSelf(apps: List<AppEntry>, selfPackage: String): List<AppEntry> =
        apps.filter { it.packageName != selfPackage }
}
