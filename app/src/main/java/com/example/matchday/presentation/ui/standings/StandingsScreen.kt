package com.example.matchday.presentation.ui.standings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.matchday.R
import com.example.matchday.domain.model.StandingRow
import com.example.matchday.presentation.ui.theme.MatchdayTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StandingsScreen(
    tournamentName: String,
    rows: List<StandingRow>,
    onBack: () -> Unit,
    showExportConfirmation: Boolean,
    onExportRequest: () -> Unit,
    onExportDismiss: () -> Unit,
    onExportConfirm: () -> Unit,
    isExporting: Boolean = false,
    snackbarHostState: SnackbarHostState? = null
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { snackbarHostState?.let { SnackbarHost(it) } },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = stringResource(R.string.standings),
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = tournamentName,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    TextButton(onClick = onBack) {
                        Text(stringResource(R.string.back))
                    }
                },
                actions = {
                    val exportDescription = stringResource(R.string.standings_export_csv_description)
                    val exportingDescription = stringResource(R.string.standings_export_in_progress)
                    TextButton(
                        onClick = onExportRequest,
                        enabled = rows.isNotEmpty() && !isExporting,
                        modifier = Modifier.semantics {
                            contentDescription = exportDescription
                            if (isExporting) stateDescription = exportingDescription
                        }
                    ) {
                        if (isExporting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                painter = painterResource(R.drawable.ic_download),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.standings_export_csv),
                            modifier = Modifier.clearAndSetSemantics {},
                            maxLines = 1
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                    navigationIconContentColor = MaterialTheme.colorScheme.primary
                )
            )
        }
    ) { innerPadding ->
        if (rows.isEmpty()) {
            StandingsEmptyState(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(16.dp)
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        StandingsHeaderRow()
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(bottom = 4.dp)
                        ) {
                            itemsIndexed(
                                items = rows,
                                key = { _, row -> row.teamId }
                            ) { index, row ->
                                StandingTableRow(
                                    position = index + 1,
                                    row = row,
                                    isLeader = index == 0 && row.played > 0
                                )
                                if (index < rows.lastIndex) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showExportConfirmation) {
        AlertDialog(
            onDismissRequest = onExportDismiss,
            title = { Text(stringResource(R.string.standings_export_csv)) },
            confirmButton = {
                TextButton(onClick = onExportConfirm, enabled = rows.isNotEmpty()) {
                    Text(stringResource(R.string.standings_export_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = onExportDismiss) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

@Composable
private fun StandingsHeaderRow() {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.standings_position_header),
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.width(24.dp)
            )
            Text(
                text = stringResource(R.string.standings_team_header),
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.weight(1f)
            )
            StatCellHeader(stringResource(R.string.standings_played_header), width = 24.dp)
            StatCellHeader(stringResource(R.string.standings_won_header), width = 24.dp)
            StatCellHeader(stringResource(R.string.standings_drawn_header), width = 24.dp)
            StatCellHeader(stringResource(R.string.standings_lost_header), width = 24.dp)
            StatCellHeader(stringResource(R.string.standings_goal_difference_header), width = 34.dp)
            StatCellHeader(stringResource(R.string.standings_points_header), width = 32.dp)
        }
    }
}

@Composable
private fun StandingTableRow(
    position: Int,
    row: StandingRow,
    isLeader: Boolean
) {
    val gdText = if (row.goalDifference > 0) {
        stringResource(R.string.standings_goal_difference_positive, row.goalDifference)
    } else {
        row.goalDifference.toString()
    }

    val rowModifier = if (isLeader) {
        Modifier.background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
    } else {
        Modifier
    }
    Row(
        modifier = rowModifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = position.toString(),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(24.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = row.teamName,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (isLeader) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (isLeader) {
                Text(
                    text = stringResource(R.string.standings_leader),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
        StatCellValue(row.played.toString(), width = 24.dp)
        StatCellValue(row.won.toString(), width = 24.dp)
        StatCellValue(row.drawn.toString(), width = 24.dp)
        StatCellValue(row.lost.toString(), width = 24.dp)
        StatCellValue(gdText, width = 34.dp)
        Text(
            text = row.points.toString(),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.End,
            modifier = Modifier.width(32.dp)
        )
    }
}

@Composable
private fun StatCellHeader(
    label: String,
    width: androidx.compose.ui.unit.Dp
) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        textAlign = TextAlign.End,
        maxLines = 1,
        modifier = Modifier.width(width)
    )
}

@Composable
private fun StatCellValue(
    value: String,
    width: androidx.compose.ui.unit.Dp
) {
    Text(
        text = value,
        style = MaterialTheme.typography.bodyMedium,
        textAlign = TextAlign.End,
        maxLines = 1,
        modifier = Modifier.width(width)
    )
}

@Composable
private fun StandingsEmptyState(
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(R.string.standings_empty),
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = stringResource(R.string.standings_empty_instruction),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 320)
@Composable
private fun StandingsScreenPopulatedPreview() {
    val previewRows = listOf(
        StandingRow(
            teamId = "t1",
            teamName = "Real Madrid",
            played = 1,
            won = 1,
            drawn = 0,
            lost = 0,
            goalsFor = 3,
            goalsAgainst = 1,
            points = 3
        ),
        StandingRow(
            teamId = "t2",
            teamName = "Arsenal",
            played = 0,
            won = 0,
            drawn = 0,
            lost = 0,
            goalsFor = 0,
            goalsAgainst = 0,
            points = 0
        ),
        StandingRow(
            teamId = "t3",
            teamName = "Barcelona",
            played = 1,
            won = 0,
            drawn = 0,
            lost = 1,
            goalsFor = 1,
            goalsAgainst = 3,
            points = 0
        )
    )

    MatchdayTheme {
        StandingsScreen(
            tournamentName = "SDU FIFA Cup Championship Tournament",
            rows = previewRows,
            onBack = {},
            showExportConfirmation = false,
            onExportRequest = {},
            onExportDismiss = {},
            onExportConfirm = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun StandingsScreenEmptyPreview() {
    MatchdayTheme {
        StandingsScreen(
            tournamentName = "SDU FIFA Cup",
            rows = emptyList(),
            onBack = {},
            showExportConfirmation = false,
            onExportRequest = {},
            onExportDismiss = {},
            onExportConfirm = {}
        )
    }
}
