package com.samiiino.gallery.feature.browse

import androidx.compose.material3.FilledTonalButton
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.Icons
import android.Manifest
import android.provider.MediaStore
import android.text.BidiFormatter
import android.text.format.DateUtils
import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.samiiino.gallery.design.GalleryDetail
import com.samiiino.gallery.design.GalleryDetailsSection
import com.samiiino.gallery.design.GalleryDetailsSheet
import com.samiiino.gallery.design.ltrIsolated
import com.samiiino.gallery.design.withoutBidiControls
import com.samiiino.gallery.domain.media.HdrFormat
import com.samiiino.gallery.domain.media.ImageOrientation
import com.samiiino.gallery.domain.media.LocationDetails
import com.samiiino.gallery.domain.media.MediaDetails
import java.text.NumberFormat
import java.time.ZoneId

@Composable
fun MediaDetailsSheet(model: MediaDetailsViewModel) {
    val state by model.state.collectAsStateWithLifecycle()
    val shown = state as? MediaDetailsState.Shown ?: return
    var explain by rememberSaveable { mutableStateOf(false) }
    val access = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission(), model::locationAccessResult)
    GalleryDetailsSheet(stringResource(R.string.browse_details), onDismiss = model::dismiss) {
        if (shown is MediaDetailsState.Loading) {
            val loading = stringResource(R.string.browse_details_loading)
            LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 4.dp)
                .semantics { contentDescription = loading })
        }
        if (shown is MediaDetailsState.Failed) Text(stringResource(R.string.browse_details_unavailable),
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp).semantics { liveRegion = LiveRegionMode.Polite })
        MediaDetailsSections(shown.details, primaryVolume = shown.tile.key.volumeName == MediaStore.VOLUME_EXTERNAL_PRIMARY,
            onAllowLocation = { explain = true })
    }
    if (explain) AlertDialog(onDismissRequest = { explain = false },
        title = { Text(stringResource(R.string.browse_details_location_title)) },
        text = { Text(stringResource(R.string.browse_details_location_message)) },
        confirmButton = { TextButton(onClick = { explain = false; access.launch(Manifest.permission.ACCESS_MEDIA_LOCATION) }) {
            Text(stringResource(R.string.browse_transfer_continue))
        } },
        dismissButton = { TextButton(onClick = { explain = false }) { Text(stringResource(R.string.browse_share_cancel)) } })
}

@Composable
private fun MediaDetailsSections(details: MediaDetails, primaryVolume: Boolean, onAllowLocation: () -> Unit) {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val integers = NumberFormat.getIntegerInstance(locale)
    val zone = ZoneId.systemDefault()
    val dateTimes = rememberDetailsDateTimeFormat()
    val bidi = BidiFormatter.getInstance(locale)
    val file = details.file
    GalleryDetailsSection(stringResource(R.string.browse_details_section_file), icon = Icons.AutoMirrored.Rounded.InsertDriveFile, rows = listOf(
        GalleryDetail(stringResource(R.string.browse_details_name), bidi.unicodeWrap(withoutBidiControls(file.name))),
        GalleryDetail(stringResource(R.string.browse_details_folder), file.relativePath?.let(::folderText), ltr = true),
        GalleryDetail(stringResource(R.string.browse_details_storage), if (primaryVolume) stringResource(R.string.browse_details_storage_internal)
            else file.volume?.let { bidi.unicodeWrap(withoutBidiControls(it)) }),
        GalleryDetail(stringResource(R.string.browse_details_type), file.mimeType, ltr = true),
        GalleryDetail(stringResource(R.string.browse_details_size), file.size?.let {
            stringResource(R.string.browse_details_size_value, Formatter.formatFileSize(context, it),
                pluralStringResource(R.plurals.browse_details_bytes, it.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(), integers.format(it)))
        }),
    ))
    details.image?.let { image ->
        GalleryDetailsSection(stringResource(R.string.browse_details_section_image), icon = Icons.Rounded.Image, rows = listOf(
            GalleryDetail(stringResource(R.string.browse_details_resolution), resolution(image.width, image.height, integers), ltr = true),
            GalleryDetail(stringResource(R.string.browse_details_megapixels), image.width?.let { w -> image.height?.let { h ->
                detailNumber(w.toLong() * h / 1_000_000.0, locale, 1) } }),
            GalleryDetail(stringResource(R.string.browse_details_orientation), image.orientation?.let { orientation(it, integers) }),
        ))
    }
    details.video?.let { video ->
        GalleryDetailsSection(stringResource(R.string.browse_details_section_video), icon = Icons.Rounded.Videocam, rows = listOf(
            GalleryDetail(stringResource(R.string.browse_details_duration), video.durationMillis?.let {
                DateUtils.formatElapsedTime(it / 1_000L) }, ltr = true),
            GalleryDetail(stringResource(R.string.browse_details_resolution), resolution(video.width, video.height, integers), ltr = true),
            GalleryDetail(stringResource(R.string.browse_details_rotation), video.rotationDegrees?.takeIf { it != 0 }?.let {
                stringResource(R.string.browse_details_degrees, integers.format(it)) }),
            GalleryDetail(stringResource(R.string.browse_details_frame_rate), video.frameRate?.let {
                stringResource(R.string.browse_details_frame_rate_value, detailNumber(it, locale, 2)) }),
            GalleryDetail(stringResource(R.string.browse_details_bitrate), video.bitrate?.let {
                if (it >= 1_000_000L) stringResource(R.string.browse_details_bitrate_mbps, detailNumber(it / 1_000_000.0, locale, 1))
                else stringResource(R.string.browse_details_bitrate_kbps, integers.format(it / 1_000L))
            }),
            GalleryDetail(stringResource(R.string.browse_details_video_codec), video.videoCodec, ltr = true),
            GalleryDetail(stringResource(R.string.browse_details_hdr), video.hdr?.let(::hdrName), ltr = true),
            GalleryDetail(stringResource(R.string.browse_details_color), video.colorStandard, ltr = true),
            GalleryDetail(stringResource(R.string.browse_details_audio), video.audioCodecs?.let {
                if (it.isEmpty()) stringResource(R.string.browse_details_audio_none)
                else bidi.unicodeWrap(withoutBidiControls(it.joinToString(", ")))
            }),
            GalleryDetail(stringResource(R.string.browse_details_audio_tracks), video.audioTracks?.takeIf { it > 1 }?.let(integers::format)),
        ))
    }
    val dates = details.dates
    GalleryDetailsSection(stringResource(R.string.browse_details_section_dates), icon = Icons.Rounded.Event, rows = listOf(
        GalleryDetail(stringResource(R.string.browse_details_taken), dates.taken?.let {
            val (time, offset) = takenText(it, dateTimes)
            if (offset == null) time else stringResource(R.string.browse_details_taken_offset, time, ltrIsolated(offset))
        }),
        GalleryDetail(stringResource(R.string.browse_details_added), dates.addedMillis?.let { dateTimeText(it, dateTimes, zone) }),
        GalleryDetail(stringResource(R.string.browse_details_modified), dates.modifiedMillis?.let { dateTimeText(it, dateTimes, zone) }),
    ))
    details.camera?.let { camera ->
        GalleryDetailsSection(stringResource(R.string.browse_details_section_camera), icon = Icons.Rounded.PhotoCamera, rows = listOf(
            GalleryDetail(stringResource(R.string.browse_details_device),
                cameraName(camera.make, camera.model)?.let { bidi.unicodeWrap(withoutBidiControls(it)) }),
            GalleryDetail(stringResource(R.string.browse_details_lens), camera.lens?.let { bidi.unicodeWrap(withoutBidiControls(it)) }),
            GalleryDetail(stringResource(R.string.browse_details_aperture), camera.fNumber?.let {
                stringResource(R.string.browse_details_aperture_value, apertureText(it, locale)) }),
            GalleryDetail(stringResource(R.string.browse_details_exposure), camera.exposureSeconds?.let {
                stringResource(R.string.browse_details_exposure_value, exposureText(it, locale)) }),
            GalleryDetail(stringResource(R.string.browse_details_iso), camera.iso?.let(integers::format)),
            GalleryDetail(stringResource(R.string.browse_details_focal_length), camera.focalLengthMm?.let { focal ->
                val mm = detailNumber(focal, locale, 1)
                camera.focalLength35Mm?.let { stringResource(R.string.browse_details_focal_length_equivalent, mm, integers.format(it)) }
                    ?: stringResource(R.string.browse_details_focal_length_value, mm)
            }),
        ))
    }
    when (val location = details.location) {
        is LocationDetails.Coordinates -> GalleryDetailsSection(stringResource(R.string.browse_details_section_location), icon = Icons.Rounded.Place, rows = listOf(
            GalleryDetail(stringResource(R.string.browse_details_coordinates), coordinatesText(location.latitude, location.longitude, locale), ltr = true),
        ))
        LocationDetails.PermissionNeeded -> GalleryDetailsSection(stringResource(R.string.browse_details_section_location), icon = Icons.Rounded.Place) {
            FilledTonalButton(onClick = onAllowLocation, modifier = Modifier.padding(horizontal = 16.dp)) {
                Text(stringResource(R.string.browse_details_location_allow))
            }
        }
        null -> Unit
    }
}

@Composable
private fun resolution(width: Int?, height: Int?, numbers: NumberFormat): String? = if (width == null || height == null) null
    else stringResource(R.string.browse_details_resolution_value, numbers.format(width), numbers.format(height))

@Composable
private fun orientation(value: ImageOrientation, numbers: NumberFormat): String = when {
    value.mirrored && value.degrees == 0 -> stringResource(R.string.browse_details_orientation_mirrored)
    value.mirrored -> stringResource(R.string.browse_details_orientation_mirrored_rotated, numbers.format(value.degrees))
    value.degrees == 0 -> stringResource(R.string.browse_details_orientation_normal)
    else -> stringResource(R.string.browse_details_orientation_rotated, numbers.format(value.degrees))
}

private fun hdrName(format: HdrFormat): String = when (format) {
    HdrFormat.HDR10 -> "HDR10"
    HdrFormat.HLG -> "HLG"
    HdrFormat.DOLBY_VISION -> "Dolby Vision"
}
