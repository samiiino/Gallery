package com.samiiino.gallery.integration

import com.samiiino.gallery.domain.navigation.RootDestination
import com.samiiino.gallery.navigation.AppNavKey
import com.samiiino.gallery.navigation.FavoritesKey
import com.samiiino.gallery.navigation.RootKey

internal fun favoritesStack(shown: List<AppNavKey>): List<AppNavKey> = when {
    shown.lastOrNull() == FavoritesKey -> shown
    runCatching { NavigationRequest(shown + FavoritesKey) }.isSuccess -> shown + FavoritesKey
    else -> listOf(RootKey(RootDestination.MEMORIES), FavoritesKey)
}

internal fun NavigationTransitionOwner.openFavorites() {
    val shown = state.shown
    val stack = favoritesStack(shown)
    if (stack == shown + FavoritesKey) push(FavoritesKey) else replace(stack)
}
