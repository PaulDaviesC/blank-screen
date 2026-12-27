package com.blankscreen.data

object FavoriteReconciler {
    fun packageNameOf(componentName: String): String? {
        val slash = componentName.indexOf('/')
        if (slash <= 0) return null
        return componentName.substring(0, slash)
    }

    fun pruneUninstalledPackage(
        favorites: List<String>,
        uninstalledPackage: String,
    ): List<String> = favorites.filter { packageNameOf(it) != uninstalledPackage }.distinct()

    fun pruneConfirmedUninstalled(
        favorites: List<String>,
        isConfirmedUninstalled: (packageName: String) -> Boolean,
    ): List<String> = favorites.filter { component ->
        val packageName = packageNameOf(component) ?: return@filter false
        !isConfirmedUninstalled(packageName)
    }.distinct()

    fun visibleFavorites(
        favorites: List<String>,
        availableApps: List<AppEntry>,
    ): List<AppEntry> {
        val byComponent = availableApps.associateBy { it.componentName }
        return favorites.distinct().mapNotNull { byComponent[it] }
    }

    fun moveVisibleFavorite(
        favorites: List<String>,
        componentName: String,
        delta: Int,
        visibleComponents: Set<String>,
    ): List<String> {
        val visible = favorites.filter { it in visibleComponents }
        val visibleIndex = visible.indexOf(componentName)
        if (visibleIndex < 0) return favorites
        val targetVisible = (visibleIndex + delta).coerceIn(0, visible.lastIndex)
        if (targetVisible == visibleIndex) return favorites
        val swapWith = visible[targetVisible]
        val mutable = favorites.toMutableList()
        val from = mutable.indexOf(componentName)
        val to = mutable.indexOf(swapWith)
        if (from < 0 || to < 0) return favorites
        mutable[from] = swapWith
        mutable[to] = componentName
        return mutable
    }
}
