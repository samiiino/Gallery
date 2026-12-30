package com.samiiino.gallery

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoDelete
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import arrow.core.Either
import com.samiiino.gallery.design.GalleryShape
import com.samiiino.gallery.design.asShape
import com.samiiino.gallery.library.MediaAccessKind
import com.samiiino.gallery.library.permissionsForMediaAccessRequest
import com.samiiino.gallery.preferences.AppChoice
import com.samiiino.gallery.preferences.AppPreferences
import com.samiiino.gallery.preferences.AppTheme
import com.samiiino.gallery.preferences.DeleteMode
import com.samiiino.gallery.preferences.DesignBackup
import com.samiiino.gallery.preferences.PreferenceStore
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Remembers that the first-run setup has been seen. Read synchronously so it never flashes. */
internal object SetupFlag {
    private const val FILE = "gallery_setup"
    private const val DONE = "done"

    fun isDone(context: Context): Boolean =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getBoolean(DONE, false)

    fun markDone(context: Context) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putBoolean(DONE, true).apply()
    }
}

private const val PAGES = 4

@Composable
internal fun SetupScreen(
    preferences: AppPreferences,
    store: PreferenceStore,
    onPermissionsChanged: () -> Unit,
    onFinished: () -> Unit,
) {
    var page by rememberSaveable { mutableIntStateOf(0) }
    BackHandler(enabled = page > 0) { page-- }
    val context = LocalContext.current
    var mediaGranted by remember { mutableStateOf(hasMediaAccess(context)) }
    var manageGranted by remember { mutableStateOf(canManage(context)) }
    LifecycleResumeEffect(Unit) {
        mediaGranted = hasMediaAccess(context)
        manageGranted = canManage(context)
        onPauseOrDispose { }
    }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Surface(Modifier.fillMaxSize().testTag("setup-screen")) {
        Column(
            modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            PageDots(page)
            AnimatedContent(
                targetState = page,
                modifier = Modifier.weight(1f).widthIn(max = 480.dp).fillMaxWidth(),
                transitionSpec = {
                    val direction = (if (targetState > initialState) 1 else -1) * (if (rtl) -1 else 1)
                    (slideInHorizontally { direction * it / 4 } + fadeIn()) togetherWith
                        (slideOutHorizontally { -direction * it / 4 } + fadeOut())
                },
                label = "setup-page",
            ) { current ->
                Column(
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    when (current) {
                        0 -> Welcome()
                        1 -> Permissions(mediaGranted, manageGranted) {
                            mediaGranted = hasMediaAccess(context)
                            onPermissionsChanged()
                        }
                        2 -> Choices(preferences, store)
                        else -> Heading(
                            Icons.Rounded.CheckCircle,
                            stringResource(R.string.gallery_setup_done_title),
                            stringResource(R.string.gallery_setup_done_message),
                        )
                    }
                }
            }
            val missing = page == 1 && !(mediaGranted && manageGranted)
            Button(
                onClick = { if (page < PAGES - 1) page++ else onFinished() },
                modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth().heightIn(min = 56.dp).testTag("setup-next"),
            ) {
                Text(
                    stringResource(
                        when {
                            page == 0 -> R.string.gallery_setup_start
                            page == PAGES - 1 -> R.string.gallery_setup_open
                            missing -> R.string.gallery_setup_skip
                            else -> R.string.gallery_setup_continue
                        },
                    ),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            TextButton(onClick = { page-- }, enabled = page > 0) {
                if (page > 0) Text(stringResource(R.string.gallery_setup_back))
            }
        }
    }
}

@Composable
private fun PageDots(page: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        repeat(PAGES) { index ->
            val width by animateDpAsState(if (index == page) 28.dp else 8.dp, label = "setup-dot")
            Box(
                Modifier.height(8.dp).width(width).background(
                    if (index <= page) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.surfaceContainerHighest,
                    CircleShape,
                ),
            )
        }
    }
}

@Composable
private fun Heading(icon: ImageVector, title: String, message: String) {
    Box(Modifier.size(132.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier.size(120.dp)
                .background(MaterialTheme.colorScheme.primaryContainer, GalleryShape.COOKIE9.asShape()),
        )
        Box(
            Modifier.align(Alignment.TopEnd).size(44.dp)
                .background(MaterialTheme.colorScheme.tertiaryContainer, GalleryShape.FLOWER.asShape()),
        )
        Icon(icon, contentDescription = null, modifier = Modifier.size(52.dp),
            tint = MaterialTheme.colorScheme.onPrimaryContainer)
    }
    Text(title, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center,
        modifier = Modifier.semantics { heading() })
    Text(message, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center,
        color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun SetupCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.large) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

@Composable
private fun CardTitle(icon: ImageVector, title: String, message: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(message, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun Welcome() {
    Heading(Icons.Rounded.PhotoLibrary, stringResource(R.string.gallery_setup_welcome_title),
        stringResource(R.string.gallery_setup_welcome_message))
    SetupCard {
        CardTitle(Icons.Rounded.Lock, stringResource(R.string.gallery_setup_offline_title),
            stringResource(R.string.gallery_setup_offline_message))
    }
    SetupCard {
        CardTitle(Icons.Rounded.Tune, stringResource(R.string.gallery_setup_yours_title),
            stringResource(R.string.gallery_setup_yours_message))
    }
}

@Composable
private fun Permissions(mediaGranted: Boolean, manageGranted: Boolean, onResult: () -> Unit) {
    val context = LocalContext.current
    var denied by rememberSaveable { mutableStateOf(false) }
    val mediaLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        denied = !hasMediaAccess(context)
        onResult()
    }
    val manageLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        onResult()
    }
    fun open(action: String) {
        try {
            manageLauncher.launch(Intent(action, Uri.fromParts("package", context.packageName, null)))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, R.string.gallery_setup_settings_unavailable, Toast.LENGTH_LONG).show()
        } catch (_: SecurityException) {
            Toast.makeText(context, R.string.gallery_setup_settings_unavailable, Toast.LENGTH_LONG).show()
        }
    }
    Heading(Icons.Rounded.VerifiedUser, stringResource(R.string.gallery_setup_access_title),
        stringResource(R.string.gallery_setup_access_message))
    SetupCard {
        CardTitle(Icons.Rounded.PhotoLibrary, stringResource(R.string.gallery_setup_media_title),
            stringResource(R.string.gallery_setup_media_message))
        if (mediaGranted) Granted() else {
            FilledTonalButton(
                onClick = {
                    mediaLauncher.launch(permissionsForMediaAccessRequest(Build.VERSION.SDK_INT,
                        setOf(MediaAccessKind.IMAGE, MediaAccessKind.VIDEO)))
                },
                modifier = Modifier.fillMaxWidth().testTag("setup-allow-media"),
            ) { Text(stringResource(R.string.gallery_setup_allow)) }
            if (denied) TextButton(onClick = { open(Settings.ACTION_APPLICATION_DETAILS_SETTINGS) }) {
                Text(stringResource(R.string.gallery_setup_app_settings))
            }
        }
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) SetupCard {
        CardTitle(Icons.Rounded.AutoDelete, stringResource(R.string.gallery_setup_manage_title),
            stringResource(R.string.gallery_setup_manage_message))
        if (manageGranted) Granted() else FilledTonalButton(
            onClick = { open(Settings.ACTION_REQUEST_MANAGE_MEDIA) },
            modifier = Modifier.fillMaxWidth().testTag("setup-allow-manage"),
        ) { Text(stringResource(R.string.gallery_setup_allow)) }
    }
}

@Composable
private fun Granted() {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Text(stringResource(R.string.gallery_setup_allowed), style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun Choices(preferences: AppPreferences, store: PreferenceStore) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val design = readSmallText(context, uri)?.let(DesignBackup::decode)
            val applied = design != null && DesignBackup.apply(design, store) is Either.Right
            Toast.makeText(context.applicationContext,
                if (applied) R.string.gallery_setup_imported else R.string.gallery_setup_import_failed, Toast.LENGTH_SHORT).show()
        }
    }
    Heading(Icons.Rounded.Tune, stringResource(R.string.gallery_setup_choices_title),
        stringResource(R.string.gallery_setup_choices_message))
    SetupCard {
        Text(stringResource(R.string.gallery_setup_theme), style = MaterialTheme.typography.titleMedium)
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            AppTheme.entries.forEachIndexed { index, theme ->
                SegmentedButton(
                    selected = preferences.theme == theme,
                    onClick = { scope.launch { store.updateTheme(theme) } },
                    shape = SegmentedButtonDefaults.itemShape(index, AppTheme.entries.size),
                ) {
                    Text(stringResource(when (theme) {
                        AppTheme.SYSTEM -> R.string.gallery_setup_theme_system
                        AppTheme.LIGHT -> R.string.gallery_setup_theme_light
                        AppTheme.DARK -> R.string.gallery_setup_theme_dark
                    }))
                }
            }
        }
    }
    SetupCard {
        Text(stringResource(R.string.gallery_setup_delete), style = MaterialTheme.typography.titleMedium)
        DeleteMode.entries.forEach { mode ->
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(
                    selected = preferences.deleteMode == mode,
                    role = Role.RadioButton,
                    onClick = { scope.launch { store.updateChoice(AppChoice.DELETE_MODE, mode) } },
                ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                RadioButton(selected = preferences.deleteMode == mode, onClick = null)
                Text(stringResource(when (mode) {
                    DeleteMode.TRASH -> R.string.gallery_setup_delete_trash
                    DeleteMode.ASK -> R.string.gallery_setup_delete_ask
                    DeleteMode.PERMANENT -> R.string.gallery_setup_delete_permanent
                }))
            }
        }
    }
    OutlinedButton(onClick = { importLauncher.launch(arrayOf("*/*")) }, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.gallery_setup_import))
    }
}

private suspend fun readSmallText(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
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

private fun hasMediaAccess(context: Context): Boolean =
    permissionsForMediaAccessRequest(Build.VERSION.SDK_INT, setOf(MediaAccessKind.IMAGE, MediaAccessKind.VIDEO))
        .any { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }

private fun canManage(context: Context): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.S || MediaStore.canManageMedia(context)
