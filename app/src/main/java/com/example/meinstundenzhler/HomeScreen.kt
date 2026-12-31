@file:OptIn(ExperimentalMaterial3Api::class)

package com.example.meinstundenzhler

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.meinstundenzhler.ui.detail.components.HomeTopBar

@Composable
fun HomeScreen(
    onStartClick: () -> Unit,
    onListsClick: () -> Unit,
    onAddNoteClick: () -> Unit,
    onMyNotesClick: () -> Unit,
    onSettingsClick: () -> Unit = {},
    onTipsClick: () -> Unit = {},
    listsCount: Int = 0,
    notesCount: Int = 0,
    pinnedNotesCount: Int = 0
) {
    Scaffold(
        topBar = {
            HomeTopBar(
                onSettingsClick = onSettingsClick,
                onTipsClick = onTipsClick
            )
        }
    ) { inner ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(inner)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Compact quick overview row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OverviewStatCard(
                    label = stringResource(R.string.home_overview_lists),
                    value = listsCount.toString(),
                    icon = Icons.AutoMirrored.Outlined.ViewList,
                    onClick = onListsClick,
                    modifier = Modifier.weight(1f)
                )
                OverviewStatCard(
                    label = stringResource(R.string.home_overview_notes),
                    value = notesCount.toString(),
                    icon = Icons.Filled.Description,
                    onClick = onMyNotesClick,
                    modifier = Modifier.weight(1f)
                )
                OverviewStatCard(
                    label = stringResource(R.string.home_overview_pinned),
                    value = pinnedNotesCount.toString(),
                    icon = Icons.Filled.PushPin,
                    onClick = onMyNotesClick,
                    modifier = Modifier.weight(1f)
                )
            }

            // Hero-Card
            ElevatedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.extraLarge
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        stringResource(R.string.home_title),
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        stringResource(R.string.home_description),
                        style = MaterialTheme.typography.bodyMedium
                    )

                    // Primäre Aktionen nebeneinander
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Button(
                            onClick = onStartClick,
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp),
                            shape = MaterialTheme.shapes.large
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.home_create_list))
                        }
                        OutlinedButton(
                            onClick = onListsClick,
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp),
                            shape = MaterialTheme.shapes.large
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.ViewList, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.home_my_lists))
                        }
                    }
                }
            }

            // Notizen erstellen
            ElevatedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.extraLarge
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        stringResource(R.string.home_create_notes),
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        stringResource(R.string.home_create_notes_description),
                        style = MaterialTheme.typography.bodyMedium
                    )

                    // Primäre Aktionen nebeneinander
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Button(
                            onClick = onAddNoteClick,
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp),
                            shape = MaterialTheme.shapes.large
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.home_create_notes))
                        }
                        OutlinedButton(
                            onClick = onMyNotesClick,
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp),
                            shape = MaterialTheme.shapes.large
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.ViewList, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.home_my_notes))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OverviewStatCard(
    label: String,
    value: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    ElevatedCard(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
