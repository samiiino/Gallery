package com.samiiino.gallery.integration

import androidx.navigation3.runtime.NavKey
import com.samiiino.gallery.domain.navigation.HiddenRouteDescriptor
import com.samiiino.gallery.domain.navigation.RootDestination
import com.samiiino.gallery.domain.navigation.SearchRouteDescriptor
import com.samiiino.gallery.domain.navigation.SecondaryRouteDescriptor
import com.samiiino.gallery.domain.navigation.isValidSecondaryRouteStack
import com.samiiino.gallery.domain.navigation.isValidForRoot
import com.samiiino.gallery.domain.media.FolderId
import com.samiiino.gallery.navigation.AppNavKey
import com.samiiino.gallery.navigation.FolderKey
import com.samiiino.gallery.navigation.RootKey
import com.samiiino.gallery.navigation.SearchKey
import com.samiiino.gallery.navigation.toAppNavKey
import com.samiiino.gallery.navigation.toSecondaryRouteDescriptor
import com.samiiino.gallery.preferences.AppPreferences

internal data class NavigationRequest(val stack: List<AppNavKey>) {
    val secondaryRoutes = stack.drop(1).map { route ->
        requireNotNull(route.toSecondaryRouteDescriptor()) {
            "A secondary navigation key cannot be encoded as a root"
        }
    }

    init {
        require(stack.firstOrNull() is RootKey) {
            "A navigation request must retain one root at index zero"
        }
        require(secondaryRoutes.isValidForRoot((stack.first() as RootKey).destination)) {
            "A navigation request contained an invalid secondary route stack"
        }
    }

    val selectedRoot: RootDestination
        get() = (stack.first() as RootKey).destination

    val savedRoutes: List<SecondaryRouteDescriptor>
        get() = secondaryRoutes.withoutHiddenOrSearch()
}

internal fun List<SecondaryRouteDescriptor>.withoutHiddenOrSearch(): List<SecondaryRouteDescriptor> =
    takeUnless { HiddenRouteDescriptor in it || SearchRouteDescriptor in it }.orEmpty()

internal fun List<AppNavKey>.folderResolutionIndex(folder: FolderId?): Int {
    val ancestor = folder?.let { target -> indexOfFirst { it is FolderKey && it.folder == target } } ?: -1
    return when {
        ancestor >= 0 -> ancestor
        SearchKey in this -> lastIndexOf(SearchKey)
        folder == null -> 0
        (getOrNull(1) as? FolderKey)?.fromShortcut == true -> 0
        else -> -1
    }
}

internal fun AppPreferences.restoredNavigationKeys(): List<NavKey> =
    listOf(RootKey(selectedRoot)) + secondaryRoutes.withoutHiddenOrSearch().map { it.toAppNavKey() }

internal fun AppPreferences.launchNavigationKeys(freshLaunch: Boolean): List<NavKey> =
    startPage.root?.takeIf { freshLaunch }?.let { listOf(RootKey(it)) } ?: restoredNavigationKeys()

internal data class NavigationPersistenceResult(
    val acceptedRequest: NavigationRequest?,
    val latestWriteFailed: Boolean,
)

internal data class NavigationSubmission(
    val request: NavigationRequest,
    val onCompleted: ((Boolean) -> Unit)? = null,
)

internal class LatestNavigationCoordinator(
    private val write: suspend (NavigationRequest) -> Boolean,
) {
    private var active: NavigationSubmission? = null
    private var pending: NavigationSubmission? = null

    fun request(
        request: NavigationRequest,
        onCompleted: ((Boolean) -> Unit)? = null,
    ): NavigationSubmission? {
        val submission = NavigationSubmission(request, onCompleted)
        if (active == null) {
            active = submission
            return submission
        }
        val superseded = pending
        pending = submission
        superseded?.onCompleted?.invoke(false)
        return null
    }

    suspend fun persist(
        first: NavigationSubmission,
        onAccepted: (NavigationRequest) -> Unit = {},
    ): NavigationPersistenceResult {
        check(active === first) { "Only the active navigation persistence request may run" }
        var submission = first
        var lastPersisted: NavigationSubmission? = null
        val superseded = mutableListOf<NavigationSubmission>()
        try {
            while (true) {
                val succeeded = write(submission.request)
                if (succeeded) lastPersisted = submission
                val next = pending
                if (next != null) {
                    check(active === submission) {
                        "Only the active navigation persistence request may complete"
                    }
                    superseded += submission
                    active = next
                    pending = null
                    submission = next
                    continue
                }
                check(active === submission) {
                    "Only the active navigation persistence request may complete"
                }
                active = null
                val accepted = if (succeeded) submission else lastPersisted
                accepted?.request?.let(onAccepted)
                notifyCompletion(superseded, submission, accepted)
                return NavigationPersistenceResult(
                    acceptedRequest = accepted?.request,
                    latestWriteFailed = !succeeded,
                )
            }
        } catch (failure: Throwable) {
            if (active === submission) releaseFailedDrain(superseded, submission, failure)
            throw failure
        }
    }

    private fun releaseFailedDrain(
        superseded: List<NavigationSubmission>,
        current: NavigationSubmission,
        failure: Throwable,
    ) {
        check(active === current) { "Only the active navigation persistence request may fail" }
        val abandoned = superseded + current + listOfNotNull(pending)
        active = null
        pending = null
        abandoned.forEach { submission ->
            try {
                submission.onCompleted?.invoke(false)
            } catch (callbackFailure: Throwable) {
                if (callbackFailure !== failure) failure.addSuppressed(callbackFailure)
            }
        }
    }

    private fun notifyCompletion(
        superseded: List<NavigationSubmission>,
        final: NavigationSubmission,
        accepted: NavigationSubmission?,
    ) {
        superseded.filterNot { it === accepted }.forEach { it.onCompleted?.invoke(false) }
        if (final !== accepted) final.onCompleted?.invoke(false)
        accepted?.onCompleted?.invoke(true)
    }
}

private fun List<NavKey>.navigationRequest(): NavigationRequest =
    NavigationRequest(map { key ->
        key as? AppNavKey ?: error("The restored Navigation stack contained a foreign key")
    })

internal fun sameSavedNavigation(first: List<NavKey>, second: List<NavKey>): Boolean {
    val restored = first.navigationRequest()
    val expected = second.navigationRequest()
    return restored.selectedRoot == expected.selectedRoot && restored.savedRoutes == expected.savedRoutes
}

internal fun reconcileRestoredNavigation(
    backStack: List<NavKey>,
    coldStart: AppPreferences,
): NavigationRequest? {
    val restored = backStack.navigationRequest()
    return restored.takeUnless {
        it.selectedRoot == coldStart.selectedRoot && it.savedRoutes == coldStart.secondaryRoutes
    }
}
