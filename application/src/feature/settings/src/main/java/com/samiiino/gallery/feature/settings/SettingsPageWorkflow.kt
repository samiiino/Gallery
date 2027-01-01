package com.samiiino.gallery.feature.settings

import android.text.BidiFormatter
import org.json.JSONObject
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import java.io.IOException
import com.samiiino.gallery.preferences.DesignBackup
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.rememberCoroutineScope
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import android.widget.Toast
import android.net.Uri
import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import arrow.core.Either
import com.samiiino.gallery.design.GalleryErrorState
import com.samiiino.gallery.design.GalleryLoadingState
import com.samiiino.gallery.domain.navigation.SettingTarget
import com.samiiino.gallery.domain.navigation.SettingsPage
import com.samiiino.gallery.preferences.AppChoice
import com.samiiino.gallery.preferences.AppLocale
import com.samiiino.gallery.preferences.AppLocaleAdapter
import com.samiiino.gallery.preferences.AppList
import com.samiiino.gallery.preferences.AppPalette
import com.samiiino.gallery.preferences.AppPreferences
import com.samiiino.gallery.preferences.AppTheme
import com.samiiino.gallery.preferences.AppToggle
import com.samiiino.gallery.preferences.CollectionLayout
import com.samiiino.gallery.preferences.DoubleTapZoom
import com.samiiino.gallery.preferences.PreferenceLoadState
import com.samiiino.gallery.preferences.PreferenceReadFailure
import com.samiiino.gallery.preferences.PreferenceStore
import com.samiiino.gallery.preferences.PreferenceUpdateFailure
import com.samiiino.gallery.preferences.GridSetting
import com.samiiino.gallery.preferences.MediaGridDensity
import com.samiiino.gallery.preferences.MediaGridSurface
import com.samiiino.gallery.preferences.TimelineGridColumnChoice
import com.samiiino.gallery.preferences.TimelineGridProfile
import com.samiiino.gallery.preferences.persistAndApplyLocale
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal sealed interface SettingsPageAction {
    data class Locale(val value: AppLocale) : SettingsPageAction
    data class Theme(val value: AppTheme) : SettingsPageAction
    data class Palette(val value: AppPalette) : SettingsPageAction
    data class Accent(val argb: Int) : SettingsPageAction
    data class Ordered(val list: AppList, val value: String) : SettingsPageAction
    data class Grid(val grid: GridSetting) : SettingsPageAction
    data class NavigationAnimations(val enabled: Boolean) : SettingsPageAction
    data class ConfirmTrash(val enabled: Boolean) : SettingsPageAction
    data object AskHowToShare : SettingsPageAction
    data class CleanSharedVideos(val enabled: Boolean) : SettingsPageAction
    data class Toggle(val toggle: AppToggle, val enabled: Boolean) : SettingsPageAction
    data class Choice(val choice: AppChoice, val value: Enum<*>) : SettingsPageAction
    data class DoubleTap(val steps: Boolean, val zoom: DoubleTapZoom) : SettingsPageAction
}

internal data class SettingsPageWorkflowState(
    val preferences: AppPreferences? = null,
    val loading: Boolean = true,
    val updating: Boolean = false,
    val readFailure: PreferenceReadFailure? = null,
    val updateFailure: PreferenceUpdateFailure? = null,
)

@HiltViewModel
internal class SettingsPageViewModel @Inject constructor(
    private val store: PreferenceStore,
    private val localeAdapter: AppLocaleAdapter,
) : ViewModel() {
    private val mutableState = MutableStateFlow(SettingsPageWorkflowState())
    val state: StateFlow<SettingsPageWorkflowState> = mutableState.asStateFlow()
    private var preferenceJob: Job? = null
    private var updateJob: Job? = null
    private var lastAction: SettingsPageAction? = null

    init {
        observePreferences()
    }

    private fun observePreferences() {
        preferenceJob?.cancel()
        mutableState.update { it.copy(loading = true, readFailure = null) }
        preferenceJob = viewModelScope.launch {
            store.state.collect { loaded ->
                if (loaded != PreferenceLoadState.Loading) lastAction = null
                mutableState.update { current ->
                    when (loaded) {
                        PreferenceLoadState.Loading -> current
                        is PreferenceLoadState.Ready -> current.copy(
                            preferences = loaded.preferences,
                            loading = false,
                            readFailure = null,
                            updateFailure = null,
                        )
                        is PreferenceLoadState.Failed -> current.copy(
                            preferences = null,
                            loading = false,
                            readFailure = loaded.failure,
                            updateFailure = null,
                        )
                    }
                }
            }
        }
    }

    fun selectLocale(value: AppLocale) = admit(SettingsPageAction.Locale(value))

    fun selectTheme(value: AppTheme) = admit(SettingsPageAction.Theme(value))

    fun selectPalette(value: AppPalette) = admit(SettingsPageAction.Palette(value))

    fun setList(list: AppList, value: String) = admit(SettingsPageAction.Ordered(list, value))

    fun selectAccent(argb: Int) = admit(SettingsPageAction.Accent(argb))

    fun setGrid(grid: GridSetting) = admit(SettingsPageAction.Grid(grid))

    fun setNavigationAnimations(enabled: Boolean) = admit(SettingsPageAction.NavigationAnimations(enabled))

    fun setConfirmTrash(enabled: Boolean) = admit(SettingsPageAction.ConfirmTrash(enabled))

    fun setCleanSharedVideos(enabled: Boolean) = admit(SettingsPageAction.CleanSharedVideos(enabled))

    fun setToggle(toggle: AppToggle, enabled: Boolean) = admit(SettingsPageAction.Toggle(toggle, enabled))

    fun selectChoice(choice: AppChoice, value: Enum<*>) = admit(SettingsPageAction.Choice(choice, value))

    fun setDoubleTap(steps: Boolean, zoom: DoubleTapZoom) = admit(SettingsPageAction.DoubleTap(steps, zoom))

    fun setAskHowToShare(enabled: Boolean) {
        if (enabled && mutableState.value.preferences?.shareChoice != null) admit(SettingsPageAction.AskHowToShare)
    }

    fun retry() {
        if (mutableState.value.readFailure != null) {
            observePreferences()
            return
        }
        val action = lastAction ?: return
        admit(action)
    }

    private fun admit(action: SettingsPageAction) {
        if (
            mutableState.value.preferences == null ||
            updateJob?.isActive == true ||
            mutableState.value.updating
        ) return
        lastAction = action
        mutableState.update { it.copy(updating = true, updateFailure = null) }
        updateJob = viewModelScope.launch {
            val result = when (action) {
                is SettingsPageAction.Locale -> persistAndApplyLocale(action.value, store, localeAdapter)
                is SettingsPageAction.Theme -> store.updateTheme(action.value)
                is SettingsPageAction.Palette -> store.updatePalette(action.value)
                is SettingsPageAction.Ordered -> store.updateList(action.list, action.value)
                is SettingsPageAction.Accent -> store.updateAccent(action.argb)
                is SettingsPageAction.Grid -> store.updateGrid(action.grid)
                is SettingsPageAction.NavigationAnimations -> store.updateNavigationAnimations(action.enabled)
                is SettingsPageAction.ConfirmTrash -> store.updateConfirmTrash(action.enabled)
                SettingsPageAction.AskHowToShare -> store.updateShareChoice(null)
                is SettingsPageAction.CleanSharedVideos -> store.updateCleanSharedVideos(action.enabled)
                is SettingsPageAction.Toggle -> store.updateToggle(action.toggle, action.enabled)
                is SettingsPageAction.Choice -> store.updateChoice(action.choice, action.value)
                is SettingsPageAction.DoubleTap -> store.updateDoubleTapZoom(action.steps, action.zoom)
            }
            mutableState.update {
                it.copy(
                    updating = false,
                    updateFailure = when (result) {
                        is Either.Left -> result.value
                        is Either.Right -> null
                    },
                )
            }
        }
    }

    fun designText(): String? = state.value.preferences?.let(DesignBackup::encode)

    fun importDesign(design: JSONObject, onDone: (Boolean) -> Unit) {
        viewModelScope.launch { onDone(DesignBackup.apply(design, store) is Either.Right) }
    }
}

private const val DESIGN_FILE_NAME = "gallery-design.json"

private suspend fun writeDesign(context: Context, uri: Uri, text: String): Boolean = withContext(Dispatchers.IO) {
    try {
        context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(text.toByteArray()) } != null
    } catch (_: IOException) {
        false
    } catch (_: SecurityException) {
        false
    }
}

private suspend fun readDesign(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
    try {
        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { reader ->
            val buffer = CharArray(DesignBackup.MAX_CHARS + 1)
            var length = 0
            while (length < buffer.size) {
                val count = reader.read(buffer, length, buffer.size - length)
                if (count < 0) break
                length += count
            }
            String(buffer, 0, length)
        }
    } catch (_: IOException) {
        null
    } catch (_: SecurityException) {
        null
    }
}

@Composable
fun SettingsPageRoute(
    hiltViewModelFactory: ViewModelProvider.Factory,
    page: SettingsPage,
    target: SettingTarget?,
    onBack: () -> Unit,
) {
    val model: SettingsPageViewModel = viewModel(factory = hiltViewModelFactory)
    val workflow by model.state.collectAsStateWithLifecycle()
    val preferences = workflow.preferences
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    fun announce(message: Int) = Toast.makeText(context.applicationContext, message, Toast.LENGTH_SHORT).show()
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        val text = model.designText()
        if (uri != null && text != null) scope.launch {
            announce(
                if (writeDesign(context, uri, text)) R.string.settings_design_exported
                else R.string.settings_design_failed,
            )
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val design = readDesign(context, uri)?.let(DesignBackup::decode)
            if (design == null) announce(R.string.settings_design_failed)
            else model.importDesign(design) { applied ->
                announce(if (applied) R.string.settings_design_imported else R.string.settings_design_failed)
            }
        }
    }
    if (preferences == null) {
        Column(modifier = androidx.compose.ui.Modifier.fillMaxSize()) {
            SettingsHeader(
                title = stringResource(SettingsCatalog.page(page).titleResource),
                onBack = onBack,
            )
            if (workflow.loading) {
                GalleryLoadingState(
                    status = stringResource(R.string.settings_loading_preferences),
                    modifier = androidx.compose.ui.Modifier.fillMaxSize(),
                    title = null,
                )
            } else {
                GalleryErrorState(
                    message = stringResource(
                        R.string.settings_preference_load_failed,
                        BidiFormatter.getInstance().unicodeWrap(
                            requireNotNull(workflow.readFailure).diagnosticId.value,
                        ),
                    ),
                    onRetry = model::retry,
                    modifier = androidx.compose.ui.Modifier.fillMaxSize(),
                )
            }
        }
        return
    }
    val failureId = workflow.updateFailure?.diagnosticId
    SettingsPageScreen(
        state = SettingsPageState(
            page = page,
            target = target,
            locale = preferences.locale,
            theme = preferences.theme,
            palette = preferences.palette,
            accent = preferences.accent,
            tabOrder = preferences.tabOrder,
            selectionButtons = preferences.selectionButtons,
            viewerMenu = preferences.viewerMenu,
            compactTimelineGridColumns = preferences.compactTimelineGridColumns,
            expandedTimelineGridColumns = preferences.expandedTimelineGridColumns,
            albumContentGridDensity = preferences.albumContentGridDensity,
            expandedAlbumContentGridDensity = preferences.expandedAlbumContentGridDensity,
            folderMediaGridDensity = preferences.folderMediaGridDensity,
            expandedFolderMediaGridDensity = preferences.expandedFolderMediaGridDensity,
            navigationAnimations = preferences.navigationAnimations,
            confirmTrash = preferences.confirmTrash,
            askHowToShare = preferences.shareChoice == null,
            cleanSharedVideos = preferences.cleanSharedVideos,
            albumsLayout = preferences.albumsLayout,
            albumsGridDensity = preferences.albumsGridDensity,
            expandedAlbumsGridDensity = preferences.expandedAlbumsGridDensity,
            toggles = AppToggle.entries.associateWith(preferences::isOn),
            choices = AppChoice.entries.associateWith(preferences::choice),
            loading = workflow.loading,
            updateInProgress = workflow.updating,
            failureMessage = failureId?.let {
                stringResource(
                    R.string.settings_preference_update_failed,
                    BidiFormatter.getInstance().unicodeWrap(it.value),
                )
            },
        ),
        callbacks = SettingsPageCallbacks(
            onBack = onBack,
            onSelectLocale = model::selectLocale,
            onSelectTheme = model::selectTheme,
            onSelectPalette = model::selectPalette,
            onSelectAccent = model::selectAccent,
            onSetList = model::setList,
            onSetGrid = model::setGrid,
            onSetNavigationAnimations = model::setNavigationAnimations,
            onSetConfirmTrash = model::setConfirmTrash,
            onSetAskHowToShare = model::setAskHowToShare,
            onSetCleanSharedVideos = model::setCleanSharedVideos,
            onSetToggle = model::setToggle,
            onSelectChoice = model::selectChoice,
            onSetDoubleTap = model::setDoubleTap,
            onExportDesign = { exportLauncher.launch(DESIGN_FILE_NAME) },
            onImportDesign = { importLauncher.launch(arrayOf("*/*")) },
            onDesignText = model::designText,
            onApplyDesign = { text ->
                DesignBackup.decode(text)?.let { design ->
                    model.importDesign(design) { applied ->
                        announce(if (applied) R.string.settings_design_imported else R.string.settings_design_failed)
                    }
                }
            },
            onRetry = model::retry,
        ),
    )
}
