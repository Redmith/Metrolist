@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.android.ui.menu

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.metrolist.android.playback.AudioCacheManager
import com.metrolist.android.playback.AudioExportMetadata
import com.metrolist.android.playback.downloadFileBaseName
import com.metrolist.android.playback.prepareStoredAudio
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.cancel
import com.metrolist.shared.generated.resources.export_audio_failed
import com.metrolist.shared.generated.resources.export_audio_file
import com.metrolist.shared.generated.resources.export_saved
import com.metrolist.shared.generated.resources.exporting_audio_file
import com.metrolist.shared.generated.resources.save
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.ui.components.AlertDialog
import com.metrolist.shared.ui.components.BasicAlertDialog
import com.metrolist.shared.ui.icons.MetrolistIcons
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import java.io.File

private data class PreparedExport(
    val file: File,
    val mimeType: String,
    val fileName: String,
    val isTempFile: Boolean,
)

private sealed interface ExportState {
    data object Preparing : ExportState

    data class Ready(
        val prepared: PreparedExport,
    ) : ExportState

    data object Failed : ExportState
}

@Composable
fun SongAudioExportDialog(
    song: SongItem,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val database: MusicDatabase = koinInject()
    var state by remember(song.id) { mutableStateOf<ExportState>(ExportState.Preparing) }

    fun save(
        prepared: PreparedExport,
        uri: Uri,
    ) {
        scope.launch {
            val success =
                try {
                    withContext(Dispatchers.IO) {
                        context.contentResolver
                            .openOutputStream(uri)
                            ?.use { output -> prepared.file.inputStream().use { it.copyTo(output) } }
                            ?: error("Could not open export file")
                    }
                    true
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    false
                }
            if (prepared.isTempFile) prepared.file.delete()
            Toast
                .makeText(
                    context,
                    getString(if (success) Res.string.export_saved else Res.string.export_audio_failed),
                    Toast.LENGTH_SHORT,
                ).show()
            onDismiss()
        }
    }

    // One launcher per MIME type: the document MIME type is fixed when the launcher is created.
    val saveLaunchers =
        listOf("audio/mp4", "audio/ogg", "audio/*").associateWith { mimeType ->
            rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(mimeType)) { uri ->
                val prepared = (state as? ExportState.Ready)?.prepared
                if (uri != null && prepared != null) save(prepared, uri)
            }
        }

    LaunchedEffect(song.id) {
        state =
            try {
                withContext(Dispatchers.IO) { prepareExport(context, database, song) }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                ExportState.Failed
            }
    }

    LaunchedEffect(state) {
        if (state is ExportState.Failed) {
            Toast.makeText(context, getString(Res.string.export_audio_failed), Toast.LENGTH_SHORT).show()
            onDismiss()
        }
    }

    val prepared = (state as? ExportState.Ready)?.prepared
    DisposableEffect(prepared) {
        onDispose {
            if (prepared?.isTempFile == true) prepared.file.delete()
        }
    }

    when (val currentState = state) {
        is ExportState.Preparing -> {
            BasicAlertDialog(
                onDismissRequest = {},
                properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
            ) {
                Surface(
                    shape = AlertDialogDefaults.shape,
                    color = AlertDialogDefaults.containerColor,
                    tonalElevation = AlertDialogDefaults.TonalElevation,
                ) {
                    Row(
                        modifier = Modifier.padding(24.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularWavyProgressIndicator()
                        Text(stringResource(Res.string.exporting_audio_file), style = MaterialTheme.typography.titleLarge)
                    }
                }
            }
        }

        is ExportState.Ready -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                icon = { Icon(MetrolistIcons.Outlined.UploadFile, contentDescription = null) },
                title = { Text(stringResource(Res.string.export_audio_file)) },
                text = { Text(currentState.prepared.fileName) },
                confirmButton = {
                    OutlinedButton(
                        onClick = {
                            val launcher =
                                saveLaunchers[currentState.prepared.mimeType]
                                    ?: saveLaunchers.getValue("audio/*")
                            launcher.launch(currentState.prepared.fileName)
                        },
                        shapes = ButtonDefaults.shapes(),
                    ) { Text(stringResource(Res.string.save)) }
                },
                dismissButton = {
                    OutlinedButton(
                        onClick = onDismiss,
                        shapes = ButtonDefaults.shapes(),
                    ) { Text(stringResource(Res.string.cancel)) }
                },
            )
        }

        is ExportState.Failed -> {
            Unit
        }
    }
}

// Resolves the downloaded file for the song and prepares a clean, tagged copy for export.
// Files already in a public location are used directly; internal downloads are copied to a
// temp file and remuxed so the stored download is never modified or deleted.
private suspend fun prepareExport(
    context: Context,
    database: MusicDatabase,
    song: SongItem,
): ExportState {
    val entry = database.dao().cachedAudio(song.id) ?: return ExportState.Failed
    val source = File(entry.filePath)
    if (!source.exists()) return ExportState.Failed
    val metadata =
        AudioExportMetadata(
            title = song.title,
            artist = song.artists.joinToString(", ") { it.name },
            album = song.album?.name,
        )
    return if (
        entry.cacheLocation == AudioCacheManager.LOCATION_SHARED_MEDIA ||
        entry.cacheLocation == AudioCacheManager.LOCATION_CUSTOM
    ) {
        val (mimeType, extension) = exportMimeAndExtension(entry.mimeType, source.extension)
        ExportState.Ready(
            PreparedExport(
                file = source,
                mimeType = mimeType,
                fileName = downloadFileBaseName(song) + extension,
                isTempFile = false,
            ),
        )
    } else {
        val tempDir = File(context.cacheDir, "audio-export").apply { mkdirs() }
        val safeId = song.id.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val tempCopy = File(tempDir, "export-$safeId.${source.extension.ifBlank { "audio" }}")
        source.copyTo(tempCopy, overwrite = true)
        try {
            val (file, mimeType) = prepareStoredAudio(tempCopy, entry.mimeType, publicStorage = true, metadata)
            val (exportMimeType, extension) = exportMimeAndExtension(mimeType, file.extension)
            ExportState.Ready(
                PreparedExport(
                    file = file,
                    mimeType = exportMimeType,
                    fileName = downloadFileBaseName(song) + extension,
                    isTempFile = true,
                ),
            )
        } catch (error: Exception) {
            tempCopy.delete()
            throw error
        }
    }
}

private fun exportMimeAndExtension(
    mimeType: String?,
    fallbackExtension: String,
): Pair<String, String> =
    when (mimeType?.substringBefore(';')?.trim()?.lowercase()) {
        "audio/webm", "audio/ogg", "audio/opus" -> "audio/ogg" to ".opus"
        "audio/mp4", "audio/x-m4a", "audio/aac", "audio/mp4a-latm" -> "audio/mp4" to ".m4a"
        "audio/mpeg", "audio/mp3" -> "audio/mpeg" to ".mp3"
        "audio/flac" -> "audio/flac" to ".flac"
        else -> (mimeType ?: "audio/*") to (fallbackExtension.takeIf { it.isNotBlank() }?.let { ".$it" } ?: ".audio")
    }
