package com.futureape.kanleme.ui.screens

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.futureape.kanleme.R
import java.math.BigDecimal

@Composable
internal fun AdvancedFilterSheet(
    onDismiss: () -> Unit,
    onReset: () -> Unit,
    onApply: () -> Unit,
    sizeValid: Boolean,
    content: @Composable (MutableIntState) -> Unit,
) {
    val expandedField = rememberSaveable { mutableIntStateOf(0) }
    AdvancedSheet(onDismiss = onDismiss) {
        Column(Modifier.fillMaxWidth().heightIn(max = 680.dp).imePadding().padding(horizontal = 22.dp)) {
            Text(
                stringResource(R.string.advanced_filter),
                modifier = Modifier.padding(bottom = 8.dp).semantics { heading() },
                style = MaterialTheme.typography.titleLarge,
            )
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                content(expandedField)
            }
            HorizontalDivider()
            if (!sizeValid) {
                Text(
                    stringResource(R.string.advanced_size_error),
                    Modifier.padding(top = 8.dp),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Row(
                Modifier.fillMaxWidth().padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                TextButton(onClick = { expandedField.intValue = 0; onReset() }) {
                    Text(stringResource(R.string.advanced_reset))
                }
                Button(onClick = onApply, enabled = sizeValid) {
                    Text(stringResource(R.string.advanced_apply))
                }
            }
        }
    }
}

@Composable
internal fun AdvancedFilterGroup(@StringRes title: Int, content: @Composable () -> Unit) {
    HorizontalDivider(Modifier.padding(vertical = 6.dp))
    Column(Modifier.fillMaxWidth()) {
        Text(
            stringResource(title),
            modifier = Modifier.padding(top = 6.dp, bottom = 4.dp).semantics { heading() },
            color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.labelLarge,
        )
        content()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun <T : Enum<T>> AdvancedFilterChoice(
    @StringRes title: Int,
    values: List<T>,
    selected: T,
    expandedField: MutableIntState,
    label: @Composable (T) -> String,
    @StringRes note: Int? = null,
    onSelect: (T) -> Unit,
) {
    AdvancedFilterField(title, label(selected), expandedField) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            values.forEach { value ->
                FilterChip(
                    selected = value == selected,
                    onClick = { onSelect(value); expandedField.intValue = 0 },
                    label = { Text(label(value)) },
                )
            }
        }
        note?.let {
            Text(stringResource(it), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private val SizePresets = listOf(
    Triple("", "", R.string.advanced_all),
    Triple("", "100", R.string.advanced_size_small),
    Triple("500", "", R.string.advanced_size_large),
    Triple("1024", "", R.string.advanced_size_huge),
)

internal fun sizeInMebibytes(bytes: Long?): String = bytes?.let {
    BigDecimal(it).divide(BigDecimal(1_048_576)).stripTrailingZeros().toPlainString()
}.orEmpty()

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AdvancedFilterSize(
    min: String,
    max: String,
    valid: Boolean,
    expandedField: MutableIntState,
    onChange: (String, String) -> Unit,
) {
    val preset = SizePresets.firstOrNull { it.first == min && it.second == max }
    val summary = when {
        !valid -> stringResource(R.string.advanced_size_custom)
        preset != null -> stringResource(preset.third)
        min.isBlank() -> stringResource(R.string.advanced_size_up_to, max)
        max.isBlank() -> stringResource(R.string.advanced_size_at_least, min)
        else -> stringResource(R.string.advanced_size_between, min, max)
    }
    AdvancedFilterField(R.string.advanced_size, summary, expandedField) {
        var custom by remember { mutableStateOf(preset == null) }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            SizePresets.forEach { (lower, upper, title) ->
                FilterChip(
                    selected = !custom && lower == min && upper == max,
                    onClick = { onChange(lower, upper); expandedField.intValue = 0 },
                    label = { Text(stringResource(title)) },
                )
            }
            FilterChip(
                selected = custom,
                onClick = { custom = true },
                label = { Text(stringResource(R.string.advanced_size_custom)) },
            )
        }
        if (custom) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    min, { onChange(it, max) }, Modifier.weight(1f), singleLine = true,
                    isError = !valid, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    label = { Text(stringResource(R.string.advanced_size_min)) }, shape = RoundedCornerShape(16.dp),
                )
                OutlinedTextField(
                    max, { onChange(min, it) }, Modifier.weight(1f), singleLine = true,
                    isError = !valid, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    label = { Text(stringResource(R.string.advanced_size_max)) }, shape = RoundedCornerShape(16.dp),
                )
            }
            Text(
                stringResource(R.string.advanced_size_hint),
                modifier = Modifier.padding(top = 4.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun AdvancedFilterField(
    @StringRes title: Int,
    value: String,
    expandedField: MutableIntState,
    content: @Composable () -> Unit,
) {
    val expanded = expandedField.intValue == title
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp)
                .clickable(role = Role.Button) { expandedField.intValue = if (expanded) 0 else title }
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(stringResource(title), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            Text(value, Modifier.weight(1f, fill = false), color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium)
            Icon(if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, contentDescription = null)
        }
        if (expanded) {
            val bringIntoView = remember { BringIntoViewRequester() }
            Column(Modifier.bringIntoViewRequester(bringIntoView).padding(bottom = 8.dp)) { content() }
            LaunchedEffect(Unit) { bringIntoView.bringIntoView() }
        }
    }
}
