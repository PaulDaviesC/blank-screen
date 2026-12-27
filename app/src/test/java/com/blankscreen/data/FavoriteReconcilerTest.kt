package com.blankscreen.data

import org.junit.Assert.assertEquals
import org.junit.Test

class FavoriteReconcilerTest {

    private val phone = "com.phone/.Dial"
    private val camera = "com.camera/.Cam"
    private val maps = "com.maps/.Maps"

    @Test
    fun uninstallPrunesOnlyThatPackage() {
        val pruned = FavoriteReconciler.pruneUninstalledPackage(
            favorites = listOf(phone, camera, maps),
            uninstalledPackage = "com.camera",
        )
        assertEquals(listOf(phone, maps), pruned)
    }

    @Test
    fun temporaryUnavailabilityKeepsStoredFavoriteAndHidesItFromUi() {
        val stored = listOf(phone, camera)
        val available = listOf(AppEntry(phone, "com.phone", "Phone"))
        assertEquals(stored, FavoriteReconciler.pruneConfirmedUninstalled(stored) { false })
        assertEquals(
            listOf("Phone"),
            FavoriteReconciler.visibleFavorites(stored, available).map { it.label },
        )
    }

    @Test
    fun startupReconciliationDropsConfirmedUninstallsOnly() {
        val stored = listOf(phone, camera, maps)
        val pruned = FavoriteReconciler.pruneConfirmedUninstalled(stored) { packageName ->
            packageName == "com.maps"
        }
        assertEquals(listOf(phone, camera), pruned)
    }

    @Test
    fun moveVisibleSkipsHiddenFavourites() {
        val hidden = "com.hidden/.Hidden"
        val moved = FavoriteReconciler.moveVisibleFavorite(
            favorites = listOf(phone, hidden, camera),
            componentName = phone,
            delta = 1,
            visibleComponents = setOf(phone, camera),
        )
        assertEquals(listOf(camera, hidden, phone), moved)
    }

    @Test
    fun selfPackageIsFilteredFromCatalog() {
        val apps = listOf(
            AppEntry("com.blankscreen/.MainActivity", "com.blankscreen", "Blank Screen"),
            AppEntry(phone, "com.phone", "Phone"),
        )
        assertEquals(
            listOf("Phone"),
            AppCatalog.withoutSelf(apps, "com.blankscreen").map { it.label },
        )
    }
}
