package com.example.dnevniktrenirovok.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Профиль, для которого ведётся дневник: сам пользователь или подопечный.
 * Единственное обязательное поле — имя, оно нужно для списка профилей и подписи таблиц.
 */
@Entity(tableName = "athletes")
data class Athlete(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val isSelf: Boolean = false,
    val note: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
)

/**
 * Тренировка. Обязательна только дата, остальное может остаться пустым —
 * запись без деталей работает как отметка дня в календаре.
 */
@Entity(
    tableName = "workouts",
    foreignKeys = [
        ForeignKey(
            entity = Athlete::class,
            parentColumns = ["id"],
            childColumns = ["athleteId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("athleteId"), Index("date")],
)
data class Workout(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val athleteId: Long,
    /** ISO-дата вида 2026-12-05. */
    val date: String,
    /** Время начала в формате HH:mm. */
    val startTime: String? = null,
    val title: String? = null,
    val status: String? = null,
    /** Длительность тренировки в минутах, допускаются дробные значения. */
    val durationMin: Double? = null,
    /** Отдых по умолчанию между подходами, минуты (допустимы дробные). */
    val restMin: Double? = null,
    val note: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
)

/** Упражнение внутри тренировки. Название и тип необязательны. */
@Entity(
    tableName = "exercises",
    foreignKeys = [
        ForeignKey(
            entity = Workout::class,
            parentColumns = ["id"],
            childColumns = ["workoutId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("workoutId")],
)
data class Exercise(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val workoutId: Long,
    val name: String? = null,
    /** STRENGTH / RUN / CARDIO / OTHER, см. [ExerciseKinds]. */
    val kind: String? = null,
    /** Отдых между подходами упражнения, минуты. */
    val restMin: Double? = null,
    val note: String? = null,
    val position: Int = 0,
    /**
     * Упражнение отмечено выполненным: галочка ставится пользователем, а не выводится
     * из подходов — упражнение без подходов тоже может быть сделано.
     */
    @ColumnInfo(defaultValue = "0")
    val done: Boolean = false,
)

/**
 * Подход. Любой параметр может быть пустым: для зала заполняются повторы и вес,
 * для бега — дистанция и время, для статики — время.
 */
@Entity(
    tableName = "exercise_sets",
    foreignKeys = [
        ForeignKey(
            entity = Exercise::class,
            parentColumns = ["id"],
            childColumns = ["exerciseId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("exerciseId")],
)
data class ExerciseSet(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val exerciseId: Long,
    val position: Int = 0,
    val reps: Int? = null,
    val weightKg: Double? = null,
    val distanceM: Double? = null,
    /** Время выполнения подхода в минутах, допускаются дробные значения. */
    val timeMin: Double? = null,
    /** Отдых после подхода, минуты. */
    val restMin: Double? = null,
    /** WARMUP или пусто (рабочий), см. [SetKinds]. */
    val kind: String? = null,
    /** Подход отмечен выполненным во время тренировки. */
    @ColumnInfo(defaultValue = "0")
    val done: Boolean = false,
    /**
     * Сколько раз подход повторён подряд. Двенадцать повторов по 70 кг трижды —
     * одна строка с кол-вом 3, а не три копии. Пустое поле редактора означает 1.
     */
    @ColumnInfo(defaultValue = "1")
    val repeatCount: Int = 1,
) {
    /**
     * Заполнен ли подход. Отметка выполнения тоже считается: подход, отмеченный
     * без цифр, не должен пропадать из дневника и отчёта.
     */
    val hasAnyValue: Boolean
        get() = reps != null || weightKg != null || distanceM != null ||
            timeMin != null || restMin != null || done

    /** Сколько подходов закрывает строка: кол-во из трёх — это три подхода. */
    val repeats: Int get() = repeatCount.coerceIn(1, SetKinds.MAX_REPEATS)
}

/** Приём пищи. Калории можно не вводить — они считаются из БЖУ. */
@Entity(
    tableName = "meals",
    foreignKeys = [
        ForeignKey(
            entity = Athlete::class,
            parentColumns = ["id"],
            childColumns = ["athleteId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("athleteId"), Index("date")],
)
data class Meal(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val athleteId: Long,
    val date: String,
    val time: String? = null,
    /** BREAKFAST / LUNCH / DINNER / SNACK, см. [MealTypes]. */
    val mealType: String? = null,
    val name: String? = null,
    val grams: Double? = null,
    val kcal: Double? = null,
    val proteinG: Double? = null,
    val fatG: Double? = null,
    val carbsG: Double? = null,
)

/**
 * Рисунок от руки, прикреплённый к тренировке. Штрихи хранятся вектором в JSON:
 * так рисунок остаётся редактируемым и весит килобайты вместо мегабайт растра.
 * Записи нет вовсе, если рисунок не нарисован — отсутствие рисунка ничего не ломает.
 */
@Entity(
    tableName = "workout_drawings",
    foreignKeys = [
        ForeignKey(
            entity = Workout::class,
            parentColumns = ["id"],
            childColumns = ["workoutId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class WorkoutDrawing(
    @PrimaryKey val workoutId: Long,
    /** Сериализованные штрихи, см. `util.DrawingCodec`. */
    val strokes: String,
    val updatedAt: Long = System.currentTimeMillis(),
)

/**
 * Медиа упражнения: фото тренажёра, веса или короткое видео.
 * Сам файл лежит во внутреннем хранилище, здесь только имя, тип и размеры.
 */
@Entity(
    tableName = "exercise_media",
    foreignKeys = [
        ForeignKey(
            entity = Exercise::class,
            parentColumns = ["id"],
            childColumns = ["exerciseId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("exerciseId")],
)
data class ExerciseMedia(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val exerciseId: Long,
    /** IMAGE / VIDEO, см. [MediaKinds]. */
    val kind: String,
    /** Имя файла в `filesDir/media`, без пути: каталог приложения может меняться. */
    val fileName: String,
    val mime: String? = null,
    val widthPx: Int? = null,
    val heightPx: Int? = null,
    val durationMs: Long? = null,
    val position: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
)

/**
 * Антропометрия за дату. Заполняется любое подмножество полей;
 * рост и вес повторяются в каждом замере, чтобы видеть динамику.
 */
@Entity(
    tableName = "measurements",
    foreignKeys = [
        ForeignKey(
            entity = Athlete::class,
            parentColumns = ["id"],
            childColumns = ["athleteId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["athleteId", "date"], unique = true)],
)
data class Measurement(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val athleteId: Long,
    val date: String,
    val heightCm: Double? = null,
    val weightKg: Double? = null,
    val neckCm: Double? = null,
    val chestCm: Double? = null,
    val waistCm: Double? = null,
    val abdomenCm: Double? = null,
    val hipsCm: Double? = null,
    val bicepsRelaxedCm: Double? = null,
    val bicepsFlexedCm: Double? = null,
    val forearmCm: Double? = null,
    val wristCm: Double? = null,
    val thighCm: Double? = null,
    val calfCm: Double? = null,
    val ankleCm: Double? = null,
    val note: String? = null,
) {
    /** Заполнен ли хотя бы один измеримый параметр. */
    val hasAnyValue: Boolean
        get() = listOfNotNull(
            heightCm, weightKg, neckCm, chestCm, waistCm, abdomenCm, hipsCm,
            bicepsRelaxedCm, bicepsFlexedCm, forearmCm, wristCm, thighCm, calfCm, ankleCm,
        ).isNotEmpty()
}

/**
 * Комментарий к отчёту за период: произвольный текст, который попадает в выгрузку
 * под таблицами, а не строкой в них. Ключ — профиль и границы периода, поэтому
 * «день», «неделя» и «месяц» хранят свои комментарии раздельно.
 */
@Entity(
    tableName = "report_notes",
    primaryKeys = ["athleteId", "fromDate", "toDate"],
    foreignKeys = [
        ForeignKey(
            entity = Athlete::class,
            parentColumns = ["id"],
            childColumns = ["athleteId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("athleteId")],
)
data class ReportNote(
    val athleteId: Long,
    /** ISO-дата начала периода. */
    val fromDate: String,
    /** ISO-дата конца периода. */
    val toDate: String,
    val text: String,
    val updatedAt: Long = System.currentTimeMillis(),
)
