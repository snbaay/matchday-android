package com.example.matchday.presentation.ui.tournaments

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import com.example.matchday.R
import com.example.matchday.domain.model.Tournament
import com.example.matchday.presentation.extension.errorText
import com.example.matchday.presentation.ui.components.DeleteConfirmationDialog

@Composable
fun TournamentDashboardScreen(
    tournament: Tournament,
    teamCount: Int,
    matchCount: Int,
    completedMatchCount: Int,
    onTeams: () -> Unit,
    onMatches: () -> Unit,
    onStandings: () -> Unit,
    onBack: () -> Unit,
    onDeleteTournament: () -> Result<Unit>,
    onRenameTournament: (String) -> Result<Unit>
) {
    val progressDenominator = matchCount.coerceAtLeast(1)
    val progress = completedMatchCount.toFloat() / progressDenominator
    val progressPercent = (100L * completedMatchCount / progressDenominator).toInt()
    var showRenameDialog by rememberSaveable(tournament.id) { mutableStateOf(false) }
    var showDeleteDialog by rememberSaveable(tournament.id) { mutableStateOf(false) }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            TextButton(onClick = onBack) {
                Text(stringResource(R.string.back))
            }
            Text(
                text = tournament.name,
                style = MaterialTheme.typography.headlineSmall
            )
            Text(
                text = stringResource(R.string.team_count, teamCount),
                style = MaterialTheme.typography.bodyLarge
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.completed_matches, completedMatchCount, matchCount),
                    style = MaterialTheme.typography.bodyLarge
                )
                Text(
                    text = stringResource(R.string.tournament_progress_percent, progressPercent),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Button(onClick = onTeams, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.teams))
            }
            Button(onClick = onMatches, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.matches))
            }
            Button(onClick = onStandings, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.standings))
            }
            TextButton(
                onClick = { showRenameDialog = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.rename_tournament))
            }
            TextButton(
                onClick = { showDeleteDialog = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stringResource(R.string.delete_tournament),
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }

    if (showRenameDialog) {
        RenameTournamentDialog(
            tournament = tournament,
            onDismiss = { showRenameDialog = false },
            onRenameTournament = onRenameTournament
        )
    }
    if (showDeleteDialog) {
        DeleteConfirmationDialog(
            title = stringResource(R.string.delete_tournament),
            message = stringResource(R.string.delete_tournament_confirmation, tournament.name),
            onDelete = onDeleteTournament,
            onDismiss = { showDeleteDialog = false },
            onDeleted = onBack
        )
    }
}

@Composable
private fun RenameTournamentDialog(
    tournament: Tournament,
    onDismiss: () -> Unit,
    onRenameTournament: (String) -> Result<Unit>
) {
    var name by rememberSaveable(tournament.id) { mutableStateOf(tournament.name) }
    var renameError by rememberSaveable(tournament.id) { mutableStateOf<Int?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.rename_tournament)) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    renameError = null
                },
                label = { Text(stringResource(R.string.tournament_name)) },
                isError = renameError != null,
                supportingText = { renameError?.let { Text(stringResource(it)) } },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val result = onRenameTournament(name)
                    if (result.isSuccess) {
                        onDismiss()
                    } else {
                        renameError = result.exceptionOrNull().errorText()
                    }
                }
            ) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}
