package com.example.dnevniktrenirovok

/** Экраны приложения. Своя навигация вместо navigation-compose: экранов немного. */
sealed interface Screen {

    data object Calendar : Screen

    data class Day(val date: String) : Screen

    /** [workoutId] = 0 означает новую тренировку. */
    data class Editor(val workoutId: Long, val date: String) : Screen

    data class Meals(val date: String) : Screen

    /** [date] — день, который открыт в дневнике: новый замер по умолчанию встаёт на него. */
    data class Measurements(val date: String) : Screen

    data object Profiles : Screen

    data class Export(val date: String) : Screen

    /** Полноэкранное рисование от руки: полотно занимает весь экран, форма не перегружена. */
    data object Drawing : Screen

    /** Просмотр фото или видео упражнения: [fileName] — файл в `filesDir/media`. */
    data class Media(val fileName: String, val kind: String) : Screen
}
