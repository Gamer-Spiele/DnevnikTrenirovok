package com.example.dnevniktrenirovok.data

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Версия 2: отдых переехал из секунд в минуты (`restSec: Int` -> `restMin: REAL`).
 *
 * `ALTER TABLE ... RENAME COLUMN` появился только в SQLite 3.25, а на API 26 стоит 3.18,
 * поэтому таблицы пересобираются вручную. Данные сначала уводятся в копии без ограничений,
 * затем все три таблицы удаляются (в этот момент внешних ключей уже нет, каскад не грозит),
 * создаются заново и наполняются с делением секунд на 60.
 */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        // 1. Снимки данных без ограничений и внешних ключей.
        db.execSQL("CREATE TABLE `_bak_workouts` AS SELECT * FROM `workouts`")
        db.execSQL("CREATE TABLE `_bak_exercises` AS SELECT * FROM `exercises`")
        db.execSQL("CREATE TABLE `_bak_exercise_sets` AS SELECT * FROM `exercise_sets`")

        // 2. Удаление в порядке «сначала потомки»: внешних ключей между таблицами уже нет.
        db.execSQL("DROP TABLE `exercise_sets`")
        db.execSQL("DROP TABLE `exercises`")
        db.execSQL("DROP TABLE `workouts`")

        // 3. Таблицы новой версии — ровно в том виде, в каком их ждёт Room.
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `workouts` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`athleteId` INTEGER NOT NULL, " +
                "`date` TEXT NOT NULL, " +
                "`startTime` TEXT, " +
                "`title` TEXT, " +
                "`status` TEXT, " +
                "`durationMin` INTEGER, " +
                "`restMin` REAL, " +
                "`note` TEXT, " +
                "`createdAt` INTEGER NOT NULL, " +
                "FOREIGN KEY(`athleteId`) REFERENCES `athletes`(`id`) " +
                "ON UPDATE NO ACTION ON DELETE CASCADE )",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `exercises` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`workoutId` INTEGER NOT NULL, " +
                "`name` TEXT, " +
                "`kind` TEXT, " +
                "`restMin` REAL, " +
                "`note` TEXT, " +
                "`position` INTEGER NOT NULL, " +
                "FOREIGN KEY(`workoutId`) REFERENCES `workouts`(`id`) " +
                "ON UPDATE NO ACTION ON DELETE CASCADE )",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `exercise_sets` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`exerciseId` INTEGER NOT NULL, " +
                "`position` INTEGER NOT NULL, " +
                "`reps` INTEGER, " +
                "`weightKg` REAL, " +
                "`distanceM` REAL, " +
                "`timeSec` INTEGER, " +
                "`restMin` REAL, " +
                "FOREIGN KEY(`exerciseId`) REFERENCES `exercises`(`id`) " +
                "ON UPDATE NO ACTION ON DELETE CASCADE )",
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_workouts_athleteId` ON `workouts` (`athleteId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_workouts_date` ON `workouts` (`date`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_exercises_workoutId` ON `exercises` (`workoutId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_exercise_sets_exerciseId` ON `exercise_sets` (`exerciseId`)")

        // 4. Перенос данных: секунды превращаются в минуты, пустые значения остаются пустыми.
        db.execSQL(
            "INSERT INTO `workouts` (`id`, `athleteId`, `date`, `startTime`, `title`, `status`, " +
                "`durationMin`, `restMin`, `note`, `createdAt`) " +
                "SELECT `id`, `athleteId`, `date`, `startTime`, `title`, `status`, " +
                "`durationMin`, `restSec` / 60.0, `note`, `createdAt` FROM `_bak_workouts`",
        )
        db.execSQL(
            "INSERT INTO `exercises` (`id`, `workoutId`, `name`, `kind`, `restMin`, `note`, `position`) " +
                "SELECT `id`, `workoutId`, `name`, `kind`, `restSec` / 60.0, `note`, `position` " +
                "FROM `_bak_exercises`",
        )
        db.execSQL(
            "INSERT INTO `exercise_sets` (`id`, `exerciseId`, `position`, `reps`, `weightKg`, " +
                "`distanceM`, `timeSec`, `restMin`) " +
                "SELECT `id`, `exerciseId`, `position`, `reps`, `weightKg`, `distanceM`, " +
                "`timeSec`, `restSec` / 60.0 FROM `_bak_exercise_sets`",
        )

        // 5. Снимки больше не нужны.
        db.execSQL("DROP TABLE `_bak_exercise_sets`")
        db.execSQL("DROP TABLE `_bak_exercises`")
        db.execSQL("DROP TABLE `_bak_workouts`")
    }
}

/**
 * Версия 3: время стало минутным для всех длительностей.
 * `exercise_sets.timeSec` -> `timeMin`, `workouts.durationMin` из целого стало REAL.
 *
 * Таблицы пересобираются по той же причине, что и в [MIGRATION_1_2]: на API 26
 * нет `RENAME COLUMN`, а тип колонки менять на месте SQLite не умеет.
 */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE `_bak_workouts` AS SELECT * FROM `workouts`")
        db.execSQL("CREATE TABLE `_bak_exercise_sets` AS SELECT * FROM `exercise_sets`")

        db.execSQL("DROP TABLE `exercise_sets`")
        db.execSQL("DROP TABLE `workouts`")

        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `workouts` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`athleteId` INTEGER NOT NULL, " +
                "`date` TEXT NOT NULL, " +
                "`startTime` TEXT, " +
                "`title` TEXT, " +
                "`status` TEXT, " +
                "`durationMin` REAL, " +
                "`restMin` REAL, " +
                "`note` TEXT, " +
                "`createdAt` INTEGER NOT NULL, " +
                "FOREIGN KEY(`athleteId`) REFERENCES `athletes`(`id`) " +
                "ON UPDATE NO ACTION ON DELETE CASCADE )",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `exercise_sets` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`exerciseId` INTEGER NOT NULL, " +
                "`position` INTEGER NOT NULL, " +
                "`reps` INTEGER, " +
                "`weightKg` REAL, " +
                "`distanceM` REAL, " +
                "`timeMin` REAL, " +
                "`restMin` REAL, " +
                "FOREIGN KEY(`exerciseId`) REFERENCES `exercises`(`id`) " +
                "ON UPDATE NO ACTION ON DELETE CASCADE )",
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_workouts_athleteId` ON `workouts` (`athleteId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_workouts_date` ON `workouts` (`date`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_exercise_sets_exerciseId` ON `exercise_sets` (`exerciseId`)")

        db.execSQL(
            "INSERT INTO `workouts` (`id`, `athleteId`, `date`, `startTime`, `title`, `status`, " +
                "`durationMin`, `restMin`, `note`, `createdAt`) " +
                "SELECT `id`, `athleteId`, `date`, `startTime`, `title`, `status`, " +
                "`durationMin`, `restMin`, `note`, `createdAt` FROM `_bak_workouts`",
        )
        db.execSQL(
            "INSERT INTO `exercise_sets` (`id`, `exerciseId`, `position`, `reps`, `weightKg`, " +
                "`distanceM`, `timeMin`, `restMin`) " +
                "SELECT `id`, `exerciseId`, `position`, `reps`, `weightKg`, `distanceM`, " +
                "`timeSec` / 60.0, `restMin` FROM `_bak_exercise_sets`",
        )

        db.execSQL("DROP TABLE `_bak_exercise_sets`")
        db.execSQL("DROP TABLE `_bak_workouts`")
    }
}

/**
 * Версия 4: рисунок от руки у тренировки и медиа у упражнений.
 *
 * Здесь достаточно новых таблиц: существующие колонки не меняются, поэтому пересборка
 * таблиц из [MIGRATION_1_2] не нужна. Обе таблицы ссылаются на родителей каскадом,
 * так что удаление тренировки само уносит рисунок, медиа и их строки.
 */
val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `workout_drawings` (" +
                "`workoutId` INTEGER NOT NULL, " +
                "`strokes` TEXT NOT NULL, " +
                "`updatedAt` INTEGER NOT NULL, " +
                "PRIMARY KEY(`workoutId`), " +
                "FOREIGN KEY(`workoutId`) REFERENCES `workouts`(`id`) " +
                "ON UPDATE NO ACTION ON DELETE CASCADE )",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `exercise_media` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`exerciseId` INTEGER NOT NULL, " +
                "`kind` TEXT NOT NULL, " +
                "`fileName` TEXT NOT NULL, " +
                "`mime` TEXT, " +
                "`widthPx` INTEGER, " +
                "`heightPx` INTEGER, " +
                "`durationMs` INTEGER, " +
                "`position` INTEGER NOT NULL, " +
                "`createdAt` INTEGER NOT NULL, " +
                "FOREIGN KEY(`exerciseId`) REFERENCES `exercises`(`id`) " +
                "ON UPDATE NO ACTION ON DELETE CASCADE )",
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_exercise_media_exerciseId` " +
                "ON `exercise_media` (`exerciseId`)",
        )
    }
}

/**
 * Версия 5: разминочные подходы, серии одинаковых подходов и комментарий к отчёту.
 *
 * Обе новые колонки добавляются через `ALTER TABLE ... ADD COLUMN`: тип существующих
 * колонок не меняется, поэтому пересобирать таблицу подходов не нужно. Серия имеет
 * значение по умолчанию 1 — старые подходы остаются одиночными и рабочими.
 *
 * Серия отменена следующей миграцией [MIGRATION_5_6]: шаг 4 → 5 остаётся как есть,
 * чтобы база версии 4 проходила через ту же схему, что была в версии 5.
 */
val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `exercise_sets` ADD COLUMN `kind` TEXT")
        db.execSQL("ALTER TABLE `exercise_sets` ADD COLUMN `series` INTEGER NOT NULL DEFAULT 1")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `report_notes` (" +
                "`athleteId` INTEGER NOT NULL, " +
                "`fromDate` TEXT NOT NULL, " +
                "`toDate` TEXT NOT NULL, " +
                "`text` TEXT NOT NULL, " +
                "`updatedAt` INTEGER NOT NULL, " +
                "PRIMARY KEY(`athleteId`, `fromDate`, `toDate`), " +
                "FOREIGN KEY(`athleteId`) REFERENCES `athletes`(`id`) " +
                "ON UPDATE NO ACTION ON DELETE CASCADE )",
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_report_notes_athleteId` " +
                "ON `report_notes` (`athleteId`)",
        )
    }
}

/**
 * Версия 6: серия подходов убрана — она не использовалась.
 *
 * Колонку нельзя удалить на месте: `ALTER TABLE ... DROP COLUMN` появился только
 * в SQLite 3.35, а на API 26 доступна 3.18. Поэтому таблица пересобирается тем же
 * способом, что и в [MIGRATION_2_3]: данные уводятся в копию без ограничений,
 * таблица создаётся заново и наполняется уже без `series`.
 *
 * Подходы с серией больше единицы не разворачиваются: каждая строка остаётся одним
 * подходом, потому что сериями не пользовались.
 */
val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE `_bak_exercise_sets` AS SELECT * FROM `exercise_sets`")
        db.execSQL("DROP TABLE `exercise_sets`")

        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `exercise_sets` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`exerciseId` INTEGER NOT NULL, " +
                "`position` INTEGER NOT NULL, " +
                "`reps` INTEGER, " +
                "`weightKg` REAL, " +
                "`distanceM` REAL, " +
                "`timeMin` REAL, " +
                "`restMin` REAL, " +
                "`kind` TEXT, " +
                "FOREIGN KEY(`exerciseId`) REFERENCES `exercises`(`id`) " +
                "ON UPDATE NO ACTION ON DELETE CASCADE )",
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_exercise_sets_exerciseId` " +
                "ON `exercise_sets` (`exerciseId`)",
        )

        db.execSQL(
            "INSERT INTO `exercise_sets` (`id`, `exerciseId`, `position`, `reps`, `weightKg`, " +
                "`distanceM`, `timeMin`, `restMin`, `kind`) " +
                "SELECT `id`, `exerciseId`, `position`, `reps`, `weightKg`, " +
                "`distanceM`, `timeMin`, `restMin`, `kind` FROM `_bak_exercise_sets`",
        )

        db.execSQL("DROP TABLE `_bak_exercise_sets`")
    }
}

/**
 * Версия 7: отметки выполнения.
 *
 * Подход и упражнение получают флаг `done`: во время тренировки видно, что уже сделано.
 * Оба флага добавляются через `ALTER TABLE ... ADD COLUMN` со значением `0`, поэтому
 * существующие записи остаются неотмеченными, а таблицы не пересобираются.
 */
val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `exercise_sets` ADD COLUMN `done` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `exercises` ADD COLUMN `done` INTEGER NOT NULL DEFAULT 0")
    }
}

/**
 * Версия 8: кол-во повторов подхода.
 *
 * Строка подхода может закрывать несколько одинаковых подходов: двенадцать повторов
 * по 70 кг трижды вводятся один раз с кол-вом 3. Колонка добавляется через
 * `ALTER TABLE ... ADD COLUMN` со значением `1`, поэтому старые подходы остаются
 * одиночными и таблица не пересобирается.
 */
val MIGRATION_7_8 = object : Migration(7, 8) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "ALTER TABLE `exercise_sets` ADD COLUMN `repeatCount` INTEGER NOT NULL DEFAULT 1",
        )
    }
}
