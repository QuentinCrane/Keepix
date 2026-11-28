package com.futureape.kanleme.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.futureape.kanleme.R
import com.futureape.kanleme.ui.util.advancedVideoInitialFolder
import com.futureape.kanleme.ui.viewmodel.KanlemeViewModel
import com.futureape.kanleme.ui.viewmodel.RandomFolderError
import com.futureape.kanleme.ui.viewmodel.RandomVideoFolderSession

@Composable
fun RandomVideoFolderScreen(viewModel: KanlemeViewModel, onBack: () -> Unit) {
    RandomVideoFolderContent(viewModel.randomVideoFolder, onBack, onPickerError = {
        viewModel.showMessage(R.string.random_video_picker_error)
    })
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
internal fun RandomVideoFolderContent(session: RandomVideoFolderSession, onBack: () -> Unit, onPickerError: () -> Unit) {
    val context = LocalContext.current
    val resolver = remember(context) { context.applicationContext.contentResolver }
    val state by session.state.collectAsStateWithLifecycle()
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { folder ->
        if (folder != null) session.selectFolder(resolver, folder)
    }

    DisposableEffect(session, context) {
        onDispose { if (!context.isRandomVideoConfigurationChange()) session.leave() }
    }
    val chooseFolder: () -> Unit = {
        try {
            folderPicker.launch(advancedVideoInitialFolder())
        } catch (_: Exception) {
            onPickerError()
        }
    }
    val canPlay = state.folder != null && !state.scanning && state.videos.isNotEmpty()
    val chooseLabel = if (state.folder == null) R.string.random_video_choose else R.string.random_video_choose_another

    AdvancedProfileTheme {
        AdvancedPage(title = stringResource(R.string.random_video_title), onBack = onBack) {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    ProfilePanel {
                        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                ProfileIconBadge(Icons.Rounded.Folder, ProfileVideoAccent)
                                if (state.folder != null && state.folderName.isNotBlank()) {
                                    Text(
                                        stringResource(R.string.random_video_folder, state.folderName),
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                } else {
                                    Text(
                                        stringResource(R.string.random_video_intro),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            AdvancedSubfolderSwitch(
                                checked = state.includeSubfolders,
                                onCheckedChange = session::setIncludeSubfolders,
                                enabled = !state.scanning,
                            )
                            Button(
                                onClick = if (canPlay) session::openPlayer else chooseFolder,
                                enabled = !state.scanning,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(stringResource(if (canPlay) R.string.random_video_play_list else chooseLabel))
                            }
                            if (state.folder != null && !state.scanning) {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (canPlay) {
                                        TextButton(onClick = chooseFolder) { Text(stringResource(chooseLabel)) }
                                    }
                                    TextButton(onClick = { session.rescan(resolver) }) {
                                        Text(stringResource(R.string.random_video_rescan))
                                    }
                                }
                            }
                        }
                    }
                }
                if (state.scanning || state.hasScanned || state.error != null) {
                    item {
                        ProfilePanel {
                            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (state.scanning) {
                                    LinearProgressIndicator(Modifier.fillMaxWidth())
                                    Text(stringResource(R.string.random_video_scanning, state.scannedCount))
                                    TextButton(onClick = session::cancelScan) { Text(stringResource(R.string.advanced_cancel)) }
                                } else if (state.hasScanned) {
                                    Text(
                                        if (state.videos.isEmpty()) stringResource(R.string.random_video_empty)
                                        else stringResource(R.string.random_video_found, state.videos.size),
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                }
                                state.error?.let { error ->
                                    val message = when (error) {
                                        RandomFolderError.NOT_LOCAL -> R.string.advanced_local_folder_only
                                        RandomFolderError.NO_ACCESS -> R.string.random_video_no_access
                                        RandomFolderError.READ_FAILED -> R.string.random_video_read_error
                                    }
                                    Text(stringResource(message), color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
        if (state.playerVisible && state.videos.isNotEmpty()) {
            RandomFolderVideoViewer(state.videos, onDismiss = session::closePlayer)
        }
    }
}

private tailrec fun Context.isRandomVideoConfigurationChange(): Boolean = when (this) {
    is Activity -> isChangingConfigurations
    is ContextWrapper -> baseContext.isRandomVideoConfigurationChange()
    else -> false
}
