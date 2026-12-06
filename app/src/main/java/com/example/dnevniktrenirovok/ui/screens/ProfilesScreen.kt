package com.example.dnevniktrenirovok.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.dnevniktrenirovok.data.Athlete
import com.example.dnevniktrenirovok.ui.DiaryViewModel
import com.example.dnevniktrenirovok.ui.components.ConfirmDialog
import com.example.dnevniktrenirovok.ui.components.EmptyHint

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfilesScreen(vm: DiaryViewModel) {
    val athletes by vm.athletes.collectAsStateWithLifecycle()
    val activeId by vm.activeAthleteId.collectAsStateWithLifecycle()
    var creating by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Athlete?>(null) }
    var deleting by remember { mutableStateOf<Athlete?>(null) }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                title = { Text("Профили и подопечные") },
                navigationIcon = {
                    IconButton(onClick = { vm.back() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { creating = true }) {
                Icon(Icons.Default.Add, contentDescription = "Добавить подопечного")
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            EmptyHint(
                "Дневник можно вести для себя и для подопечных. Выберите профиль в шапке календаря, " +
                    "а затем отправьте тренировки таблицей из экрана дня.",
            )
            athletes.forEach { athlete ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (athlete.id == activeId) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                    ),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (athlete.isSelf) "${athlete.name} (я)" else athlete.name,
                                style = MaterialTheme.typography.titleSmall,
                            )
                            val note = athlete.note
                            if (!note.isNullOrBlank()) {
                                Text(
                                    text = note,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (athlete.id == activeId) {
                                Text(
                                    text = "Текущий профиль",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                        if (athlete.id != activeId) {
                            TextButton(onClick = { vm.selectAthlete(athlete.id) }) { Text("Выбрать") }
                        }
                        IconButton(onClick = { editing = athlete }) {
                            Icon(Icons.Default.Edit, contentDescription = "Изменить профиль")
                        }
                        if (!athlete.isSelf) {
                            IconButton(onClick = { deleting = athlete }) {
                                Icon(Icons.Default.Delete, contentDescription = "Удалить профиль")
                            }
                        }
                    }
                }
            }
        }
    }

    if (creating || editing != null) {
        ProfileDialog(
            initial = editing,
            onDismiss = {
                creating = false
                editing = null
            },
            onSave = { name, note ->
                val target = editing
                if (target == null) {
                    vm.createAthlete(name, note)
                } else {
                    vm.renameAthlete(target.id, name, note)
                }
                creating = false
                editing = null
            },
        )
    }

    deleting?.let { athlete ->
        ConfirmDialog(
            title = "Удалить профиль?",
            text = "Профиль «${athlete.name}» будет удалён вместе со всеми тренировками, питанием и замерами.",
            onConfirm = { vm.deleteAthlete(athlete.id) },
            onDismiss = { deleting = null },
        )
    }
}

@Composable
private fun ProfileDialog(
    initial: Athlete?,
    onDismiss: () -> Unit,
    onSave: (name: String, note: String?) -> Unit,
) {
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var note by remember { mutableStateOf(initial?.note.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Новый профиль" else "Профиль") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Имя") },
                    singleLine = true,
                    isError = name.isBlank(),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Заметка (необязательно)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(name, note) },
                enabled = name.isNotBlank(),
            ) {
                Text("Сохранить")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена") }
        },
    )
}
