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

@Composable
fun TournamentDashboardScreen(
    tournament: Tournament,
    teamCount: Int,
    matchCount: Int,
    onTeams: () -> Unit,
    onMatches: () -> Unit,
    onStandings: () -> Unit,
    onBack: () -> Unit,
    onDeleteTournament: () -> Result<Unit>,
    onRenameTournament: (String) -> Result<Unit>
) {
    var showRenameDialog by rememberSaveable(tournament.id) { mutableStateOf(false) }
    var showDeleteDialog by rememberSaveable(tournament.id) { mutableStateOf(false) }
    var deleteError by rememberSaveable(tournament.id) { mutableStateOf<Int?>(null) }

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
            Text(
                text = stringResource(R.string.match_count, matchCount),
                style = MaterialTheme.typography.bodyLarge
            )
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
                onClick = {
                    deleteError = null
                    showDeleteDialog = true
                },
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
        val dismiss = {
            showDeleteDialog = false
            deleteError = null
        }
        AlertDialog(
            onDismissRequest = dismiss,
            title = { Text(stringResource(R.string.delete_tournament)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.delete_tournament_confirmation, tournament.name))
                    deleteError?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val result = onDeleteTournament()
                        if (result.isSuccess) {
                            dismiss()
                            onBack()
                        } else {
                            deleteError = result.exceptionOrNull().errorText()
                        }
                    }
                ) {
                    Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = dismiss) { Text(stringResource(R.string.cancel)) }
            }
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
