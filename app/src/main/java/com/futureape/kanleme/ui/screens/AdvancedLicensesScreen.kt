package com.futureape.kanleme.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.futureape.kanleme.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun AdvancedLicensesScreen(onBack: () -> Unit) {
    val resources = LocalResources.current
    val uriHandler = LocalUriHandler.current
    val license by produceState("", resources) {
        value = withContext(Dispatchers.IO) {
            resources.openRawResource(R.raw.apache_2_0).bufferedReader().use { it.readText() }
        }
    }
    AdvancedProfileTheme {
        AdvancedPage(title = stringResource(R.string.advanced_licenses), onBack = onBack) {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item {
                    ProfilePanel {
                        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                stringResource(R.string.advanced_license_credit),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            FilledTonalButton(
                                onClick = { runCatching { uriHandler.openUri("https://github.com/androidx/media/tree/1.11.1") } },
                            ) {
                                Text(stringResource(R.string.advanced_source))
                            }
                        }
                    }
                }
                item {
                    AdvancedSectionHeading(stringResource(R.string.advanced_license_text))
                }
                item {
                    ProfilePanel {
                        SelectionContainer {
                            Text(
                                license,
                                modifier = Modifier.padding(18.dp),
                                style = MaterialTheme.typography.bodyMedium,
                                fontFamily = FontFamily.Monospace,
                            )
                        }
                    }
                }
            }
        }
    }
}
