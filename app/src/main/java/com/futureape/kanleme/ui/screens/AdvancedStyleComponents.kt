package com.futureape.kanleme.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.futureape.kanleme.R

private val AdvancedProfileColors = darkColorScheme(
    primary = ProfileScreenAccent,
    onPrimary = Color(0xFF091224),
    primaryContainer = Color(0xFF203354),
    onPrimaryContainer = Color.White,
    secondary = ProfileScreenAccent,
    onSecondary = Color(0xFF091224),
    secondaryContainer = Color(0xFF233049),
    onSecondaryContainer = ProfileScreenAccent,
    background = Color.Black,
    onBackground = Color.White,
    surface = ProfileScreenSurface,
    onSurface = Color.White,
    onSurfaceVariant = Color.White.copy(alpha = 0.65f),
    surfaceContainer = ProfileScreenSurface,
    surfaceContainerHigh = Color(0xFF1A1D22),
    surfaceContainerHighest = Color(0xFF242830),
    outline = Color.White.copy(alpha = 0.32f),
    outlineVariant = ProfileScreenCardBorder,
)

@Composable
internal fun AdvancedProfileTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = AdvancedProfileColors) {
        CompositionLocalProvider(LocalContentColor provides Color.White, content = content)
    }
}

@Composable
internal fun AdvancedPage(
    title: String,
    onBack: () -> Unit,
    subtitle: String? = null,
    content: @Composable () -> Unit,
) {
    ProfileDarkPage {
        Column(
            Modifier.fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(start = 22.dp, top = 20.dp, end = 22.dp),
        ) {
            ProfilePageHeader(title, subtitle, onBack, maxLines = 2)
            Spacer(Modifier.height(18.dp))
            content()
        }
    }
}

@Composable
internal fun AdvancedSectionHeading(title: String) {
    Text(
        title,
        modifier = Modifier.semantics { heading() },
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AdvancedScopePanel(
    summary: String,
    note: String?,
    scanLabel: String,
    scanEnabled: Boolean,
    onScan: () -> Unit,
    foldersEnabled: Boolean,
    onChooseFolders: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    ProfilePanel {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ProfileIconBadge(Icons.Rounded.Folder, ProfileScreenAccent)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    AdvancedSectionHeading(stringResource(R.string.advanced_scope))
                    Text(summary, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
            }
            if (note != null) {
                Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = onChooseFolders, enabled = foldersEnabled) {
                    Text(stringResource(R.string.advanced_select_folders))
                }
                Button(onClick = onScan, enabled = scanEnabled) {
                    Text(scanLabel)
                }
            }
            content()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AdvancedCatalogTools(
    query: String,
    searchLabel: String,
    onQueryChange: (String) -> Unit,
    activeFilters: Int,
    onFilters: () -> Unit,
    canReset: Boolean,
    onReset: () -> Unit,
) {
    ProfilePanel {
        Column {
            TextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text(searchLabel) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.advanced_search_clear))
                        }
                    }
                },
                singleLine = true,
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = ProfileScreenAccent,
                    unfocusedIndicatorColor = Color.Transparent,
                ),
            )
            HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = ProfileScreenCardBorder)
            FlowRow(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilledTonalButton(onClick = onFilters) {
                    Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(
                        if (activeFilters == 0) stringResource(R.string.advanced_filter)
                        else stringResource(R.string.advanced_filter_count, activeFilters),
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
                TextButton(onClick = onReset, enabled = canReset) {
                    Text(stringResource(R.string.advanced_reset))
                }
            }
        }
    }
}

@Composable
internal fun AdvancedResultsHeader(summary: String, gridView: Boolean, onGridViewChange: (Boolean) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AdvancedSectionHeading(summary)
        ProfileSegmentedControl(
            options = listOf(
                "list" to stringResource(R.string.advanced_view_list),
                "grid" to stringResource(R.string.advanced_view_grid),
            ),
            selectedValue = if (gridView) "grid" else "list",
            onSelected = { onGridViewChange(it == "grid") },
            selectedContentColor = MaterialTheme.colorScheme.onPrimary,
        )
    }
}

@Composable
internal fun AdvancedSubfolderSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit, enabled: Boolean = true) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .heightIn(min = 48.dp)
            .toggleable(checked, enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(R.string.advanced_include_subfolders), Modifier.weight(1f))
        Switch(checked, onCheckedChange = null, enabled = enabled)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AdvancedSheet(
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        sheetMaxWidth = 760.dp,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
        content = content,
    )
}
