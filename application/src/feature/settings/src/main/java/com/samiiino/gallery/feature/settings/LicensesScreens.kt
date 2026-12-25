package com.samiiino.gallery.feature.settings

import android.text.BidiFormatter
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDirection
import com.samiiino.gallery.design.GalleryErrorState
import com.samiiino.gallery.design.GalleryGroupPosition
import com.samiiino.gallery.design.GalleryGroupRowGap
import com.samiiino.gallery.design.GalleryLoadingState
import com.samiiino.gallery.design.GallerySpacing
import com.samiiino.gallery.design.galleryGroupPosition

@Composable
fun OpenSourceLicensesScreen(
    state: LicensesState,
    callbacks: LicensesCallbacks,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        SettingsHeader(stringResource(R.string.settings_open_source_licenses), callbacks.onBack)
        when (val content = state.content) {
            LicensesContent.Loading -> GalleryLoadingState(
                status = stringResource(R.string.settings_loading_licenses),
                modifier = Modifier.fillMaxSize(),
                title = null,
            )
            is LicensesContent.Error -> GalleryErrorState(
                message = stringResource(R.string.settings_license_inventory_unavailable),
                onRetry = callbacks.onRetry,
                modifier = Modifier.fillMaxSize(),
            )
            is LicensesContent.Ready -> LazyColumn(
                contentPadding = SettingsPagePadding,
                verticalArrangement = Arrangement.spacedBy(GalleryGroupRowGap),
            ) {
                itemsIndexed(content.projects, key = { _, project -> project.stableId }) { index, project ->
                    SettingsRow(
                        position = galleryGroupPosition(index, content.projects.size),
                        interaction = Modifier.clickable(role = Role.Button) {
                            callbacks.onOpenLicense(project.stableId)
                        },
                        trailing = { SettingsChevron() },
                    ) {
                        SettingsRowTitle(isolate(projectName(project)))
                        SettingsRowSupporting(
                            listOfNotNull(partsSummary(project), isolate(project.licenseNames.joinToString(", ")))
                                .joinToString(" · "),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun projectName(project: LicenseProject): String = project.nameRes?.let { stringResource(it) } ?: project.name

@Composable
private fun partsSummary(project: LicenseProject): String? {
    val single = project.parts.singleOrNull()
        ?: return pluralStringResource(R.plurals.settings_license_parts_count, project.parts.size, project.parts.size)
    return single.exactVersionOrRevision.takeUnless(REVISION::matches)?.let(::isolate)
}

@Composable
fun OpenSourceLicenseDetailsScreen(
    project: LicenseProject,
    callbacks: LicenseDetailsCallbacks,
    modifier: Modifier = Modifier,
    sourceFailure: LicenseSourceFailure? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val facts = buildList {
        project.versions.singleOrNull()?.let { add(R.string.settings_license_version to it) }
        add(R.string.settings_license_copyright to project.copyrightNotices.joinToString("\n"))
        add(R.string.settings_license to project.licenseNames.joinToString(", "))
    }
    val factRows = facts.size + project.sourceUrls.size
    val multipleLicenses = project.licenseNames.size > 1
    Column(modifier = modifier.fillMaxSize()) {
        SettingsHeader(isolate(projectName(project)), callbacks.onBack)
        LazyColumn(contentPadding = SettingsPagePadding, verticalArrangement = Arrangement.spacedBy(GalleryGroupRowGap)) {
            sourceFailure?.let { failure ->
                item {
                    SettingsPanel(
                        modifier = Modifier.padding(bottom = GallerySpacing.sm),
                        container = scheme.errorContainer,
                    ) {
                        Text(
                            text = stringResource(
                                when (failure) {
                                    LicenseSourceFailure.NO_HANDLER -> R.string.settings_license_source_no_handler
                                    LicenseSourceFailure.SECURITY_REJECTED -> R.string.settings_license_source_rejected
                                },
                            ),
                            color = scheme.onErrorContainer,
                        )
                    }
                }
            }
            itemsIndexed(facts) { index, (label, value) ->
                LabeledValueRow(stringResource(label), value, galleryGroupPosition(index, factRows))
            }
            itemsIndexed(project.sourceUrls) { index, source ->
                SettingsRow(
                    position = galleryGroupPosition(facts.size + index, factRows),
                    interaction = Modifier.clickable(role = Role.Button) { callbacks.onOpenSource(source) },
                    trailing = {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = null,
                            tint = scheme.primary,
                        )
                    },
                ) {
                    ValueLabel(stringResource(R.string.settings_license_source))
                    Text(
                        text = isolate(source),
                        style = MaterialTheme.typography.bodyLargeEmphasized,
                        color = scheme.primary,
                    )
                }
            }
            if (project.parts.size > 1) {
                item { SettingsSectionTitle(stringResource(R.string.settings_license_parts)) }
                if (project.versions.size == 1 && !multipleLicenses) {
                    item {
                        SettingsPanel {
                            Text(
                                text = project.parts.joinToString("\n") { isolate(partName(it)) },
                                style = MaterialTheme.typography.bodyMedium,
                                color = scheme.onSurface,
                            )
                        }
                    }
                } else {
                    itemsIndexed(project.parts, key = { _, part -> part.stableId }) { index, part ->
                        SettingsRow(position = galleryGroupPosition(index, project.parts.size)) {
                            SettingsRowTitle(isolate(partName(part)))
                            SettingsRowSupporting(isolate(part.exactVersionOrRevision))
                            if (multipleLicenses) {
                                Text(
                                    text = isolate(part.licenseName),
                                    style = MaterialTheme.typography.labelMediumEmphasized,
                                    color = scheme.primary,
                                )
                            }
                        }
                    }
                }
            }
            items(project.licenseTexts) { (name, text) ->
                SettingsPanel(modifier = Modifier.padding(top = GallerySpacing.sm)) {
                    if (multipleLicenses) ValueLabel(name)
                    SelectionContainer {
                        Text(
                            text,
                            style = MaterialTheme.typography.bodySmall.copy(textDirection = TextDirection.ContentOrLtr),
                            color = scheme.onSurface,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun OpenSourceLicenseDetailsRouteScreen(
    state: LicenseDetailsState,
    callbacks: LicenseDetailsCallbacks,
    modifier: Modifier = Modifier,
) {
    when (val content = state.content) {
        LicenseDetailsContent.Loading -> Column(modifier.fillMaxSize()) {
            SettingsHeader(stringResource(R.string.settings_open_source_licenses), callbacks.onBack)
            GalleryLoadingState(
                status = stringResource(R.string.settings_loading_licenses),
                modifier = Modifier.fillMaxSize(),
                title = null,
            )
        }
        LicenseDetailsContent.Error -> Column(modifier.fillMaxSize()) {
            SettingsHeader(stringResource(R.string.settings_open_source_licenses), callbacks.onBack)
            GalleryErrorState(
                message = stringResource(R.string.settings_license_inventory_unavailable),
                onRetry = callbacks.onRetry,
                modifier = Modifier.fillMaxSize(),
            )
        }
        is LicenseDetailsContent.Ready -> OpenSourceLicenseDetailsScreen(
            project = content.project,
            callbacks = callbacks,
            modifier = modifier,
            sourceFailure = content.sourceFailure,
        )
    }
}

@Composable
private fun LabeledValueRow(label: String, value: String, position: GalleryGroupPosition) {
    SettingsRow(position = position) {
        ValueLabel(label)
        Text(
            text = isolate(value),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun ValueLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

private fun partName(part: LicenseEntry): String = part.componentName.substringAfter(':')

private val REVISION = Regex("[0-9a-f]{40}")

private fun isolate(value: String): String = BidiFormatter.getInstance().unicodeWrap(value)
