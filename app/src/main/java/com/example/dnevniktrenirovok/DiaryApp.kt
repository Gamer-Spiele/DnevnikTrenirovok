package com.example.dnevniktrenirovok

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.dnevniktrenirovok.ui.DiaryViewModel
import com.example.dnevniktrenirovok.ui.components.DiaryBackground
import com.example.dnevniktrenirovok.ui.screens.CalendarScreen
import com.example.dnevniktrenirovok.ui.screens.DayScreen
import com.example.dnevniktrenirovok.ui.screens.DrawingScreen
import com.example.dnevniktrenirovok.ui.screens.ExportScreen
import com.example.dnevniktrenirovok.ui.screens.MediaScreen
import com.example.dnevniktrenirovok.ui.screens.MealsScreen
import com.example.dnevniktrenirovok.ui.screens.MeasurementsScreen
import com.example.dnevniktrenirovok.ui.screens.ProfilesScreen
import com.example.dnevniktrenirovok.ui.screens.WorkoutEditorScreen
import com.example.dnevniktrenirovok.ui.theme.DiaryTheme

@Composable
fun DiaryApp() {
    DiaryTheme {
        val vm: DiaryViewModel = viewModel()
        val stack by vm.stack.collectAsStateWithLifecycle()
        val message by vm.message.collectAsStateWithLifecycle()
        val snackbarHostState = remember { SnackbarHostState() }

        LaunchedEffect(message) {
            val text = message ?: return@LaunchedEffect
            snackbarHostState.showSnackbar(text)
            vm.consumeMessage()
        }

        val current = stack.lastOrNull() ?: Screen.Calendar

        // В редакторе кнопка «назад» сохраняет: ничего не теряется, ничего не обязательно.
        // С экрана рисования — выходит без изменений: рисунок прикрепляется только по «галочке».
        BackHandler(enabled = stack.size > 1) {
            when (current) {
                is Screen.Editor -> vm.saveDraft()
                is Screen.Drawing -> vm.discardDrawing()
                else -> vm.back()
            }
        }

        Box(modifier = Modifier.fillMaxSize()) {
            DiaryBackground {
                when (current) {
                    is Screen.Calendar -> CalendarScreen(vm)
                    is Screen.Day -> DayScreen(vm, current.date)
                    is Screen.Editor -> WorkoutEditorScreen(vm)
                    is Screen.Meals -> MealsScreen(vm, current.date)
                    is Screen.Measurements -> MeasurementsScreen(vm, current.date)
                    is Screen.Profiles -> ProfilesScreen(vm)
                    is Screen.Export -> ExportScreen(vm, current.date)
                    is Screen.Drawing -> DrawingScreen(vm)
                    is Screen.Media -> MediaScreen(vm, current.fileName, current.kind)
                }
            }
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}
