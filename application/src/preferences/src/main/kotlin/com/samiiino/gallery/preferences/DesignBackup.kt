package com.samiiino.gallery.preferences

import arrow.core.Either
import org.json.JSONException
import org.json.JSONObject

/**
 * The look of the app as a JSON file. Anything that guards media or changes how it is removed
 * (app lock, screenshots, delete behaviour) stays out, so opening someone else's file is harmless.
 */
object DesignBackup {
    const val MAX_CHARS = 64 * 1024
    private const val FORMAT = "gallery-design"
    private val skippedToggles = setOf(AppToggle.LOCK_HIDE_PREVIEW, AppToggle.BLOCK_SCREENSHOTS, AppToggle.DELETE_WAIT)
    private val skippedChoices = setOf(AppChoice.APP_LOCK, AppChoice.DELETE_MODE)

    fun encode(preferences: AppPreferences): String {
        val toggles = JSONObject()
        AppToggle.entries.filterNot { it in skippedToggles }.forEach { toggles.put(it.key, preferences.isOn(it)) }
        val choices = JSONObject()
        AppChoice.entries.filterNot { it in skippedChoices }.forEach { choices.put(it.key, preferences.choice(it).name) }
        val grids = JSONObject()
        TimelineGridProfile.entries.forEach { profile ->
            grids.put("timeline_" + profile.name, preferences.timelineGridColumns(profile).name)
            MediaGridSurface.entries.forEach { surface ->
                grids.put(surface.name + "_" + profile.name, preferences.mediaGridDensity(surface, profile).name)
            }
        }
        return JSONObject()
            .put("format", FORMAT)
            .put("version", 1)
            .put("theme", preferences.theme.name)
            .put("palette", preferences.palette.name)
            .put("accent", preferences.accent)
            .put("tab_order", preferences.tabOrder)
            .put("selection_buttons", preferences.selectionButtons)
            .put("viewer_menu", preferences.viewerMenu)
            .put("navigation_animations", preferences.navigationAnimations)
            .put("albums_layout", preferences.albumsLayout.name)
            .put("folders_layout", preferences.foldersLayout.name)
            .put("grids", grids)
            .put("toggles", toggles)
            .put("choices", choices)
            .toString(2)
    }

    /** Null when the text is not a design file. Unknown or invalid entries are skipped on apply. */
    fun decode(text: String): JSONObject? {
        if (text.length > MAX_CHARS) return null
        return try {
            JSONObject(text).takeIf { it.optString("format") == FORMAT }
        } catch (_: JSONException) {
            null
        }
    }

    suspend fun apply(design: JSONObject, store: PreferenceStore): Either<PreferenceUpdateFailure, Unit> {
        val writes = mutableListOf<suspend () -> Either<PreferenceUpdateFailure, Unit>>()
        design.named<AppTheme>("theme")?.let { writes += { store.updateTheme(it) } }
        design.named<AppPalette>("palette")?.let { writes += { store.updatePalette(it) } }
        // Written after the palette, which clears it.
        (design.opt("accent") as? Int)?.let { writes += { store.updateAccent(it) } }
        AppList.entries.forEach { list ->
            (design.opt(list.key) as? String)?.takeIf { it.length < 200 }?.let { writes += { store.updateList(list, it) } }
        }
        (design.opt("navigation_animations") as? Boolean)?.let { writes += { store.updateNavigationAnimations(it) } }
        design.named<CollectionLayout>("albums_layout")?.let { writes += { store.updateAlbumsLayout(it) } }
        design.named<CollectionLayout>("folders_layout")?.let { writes += { store.updateFoldersLayout(it) } }
        design.optJSONObject("grids")?.let { grids ->
            TimelineGridProfile.entries.forEach { profile ->
                grids.named<TimelineGridColumnChoice>("timeline_" + profile.name)
                    ?.takeIf { it.isValidFor(profile) }
                    ?.let { writes += { store.updateTimelineGridColumns(profile, it) } }
                MediaGridSurface.entries.forEach { surface ->
                    grids.named<MediaGridDensity>(surface.name + "_" + profile.name)
                        ?.let { writes += { store.updateMediaGridDensity(surface, profile, it) } }
                }
            }
        }
        design.optJSONObject("toggles")?.let { toggles ->
            AppToggle.entries.filterNot { it in skippedToggles }.forEach { toggle ->
                (toggles.opt(toggle.key) as? Boolean)?.let { writes += { store.updateToggle(toggle, it) } }
            }
        }
        design.optJSONObject("choices")?.let { choices ->
            AppChoice.entries.filterNot { it in skippedChoices }.forEach { choice ->
                choice.options.firstOrNull { it.name == choices.optString(choice.key) }
                    ?.let { writes += { store.updateChoice(choice, it) } }
            }
        }
        for (write in writes) {
            val result = write()
            if (result is Either.Left) return result
        }
        return Either.Right(Unit)
    }

    private inline fun <reified T : Enum<T>> JSONObject.named(key: String): T? =
        enumValues<T>().firstOrNull { it.name == optString(key) }
}
