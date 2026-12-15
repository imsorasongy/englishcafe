package com.englishroad.app.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.englishroad.core.planner.DayStep
import com.englishroad.core.srs.CardType
import com.englishroad.core.srs.ReviewCardState
import com.englishroad.core.stats.DailyStudyRecord

class EnglishRoadDb(context: Context) : SQLiteOpenHelper(context, "english_road.db", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE review_cards (
                card_id TEXT PRIMARY KEY,
                card_type TEXT NOT NULL,
                english TEXT NOT NULL,
                meaning_ko TEXT NOT NULL,
                context_ko TEXT NOT NULL,
                stage INTEGER NOT NULL,
                ease_factor REAL NOT NULL,
                interval_days INTEGER NOT NULL,
                repetitions INTEGER NOT NULL,
                next_review_day INTEGER NOT NULL,
                last_reviewed_day INTEGER NOT NULL,
                lapses INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE day_steps (
                day_id TEXT NOT NULL,
                step_name TEXT NOT NULL,
                completed_day INTEGER NOT NULL,
                PRIMARY KEY (day_id, step_name)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE daily_stats (
                epoch_day INTEGER PRIMARY KEY,
                minutes_studied INTEGER NOT NULL,
                spoken_sentences INTEGER NOT NULL,
                ai_sessions INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // v1 initial schema
    }

    fun getAllReviewCards(): List<ReviewCardState> {
        val result = mutableListOf<ReviewCardState>()
        readableDatabase.rawQuery("SELECT * FROM review_cards", null).use { c ->
            while (c.moveToNext()) {
                val typeStr = c.getString(c.getColumnIndexOrThrow("card_type"))
                val type = runCatching { CardType.valueOf(typeStr) }.getOrDefault(CardType.EXPRESSION)
                result += ReviewCardState(
                    cardId = c.getString(c.getColumnIndexOrThrow("card_id")),
                    cardType = type,
                    english = c.getString(c.getColumnIndexOrThrow("english")),
                    meaningKo = c.getString(c.getColumnIndexOrThrow("meaning_ko")),
                    contextKo = c.getString(c.getColumnIndexOrThrow("context_ko")),
                    stage = c.getInt(c.getColumnIndexOrThrow("stage")),
                    easeFactor = c.getDouble(c.getColumnIndexOrThrow("ease_factor")),
                    intervalDays = c.getInt(c.getColumnIndexOrThrow("interval_days")),
                    repetitions = c.getInt(c.getColumnIndexOrThrow("repetitions")),
                    nextReviewEpochDay = c.getLong(c.getColumnIndexOrThrow("next_review_day")),
                    lastReviewedEpochDay = c.getLong(c.getColumnIndexOrThrow("last_reviewed_day")),
                    lapses = c.getInt(c.getColumnIndexOrThrow("lapses"))
                )
            }
        }
        return result
    }

    fun deleteReviewCards(ids: List<String>) {
        val db = writableDatabase
        ids.forEach { db.delete("review_cards", "card_id = ?", arrayOf(it)) }
    }

    fun upsertReviewCard(card: ReviewCardState) {
        val values = ContentValues().apply {
            put("card_id", card.cardId)
            put("card_type", card.cardType.name)
            put("english", card.english)
            put("meaning_ko", card.meaningKo)
            put("context_ko", card.contextKo)
            put("stage", card.stage)
            put("ease_factor", card.easeFactor)
            put("interval_days", card.intervalDays)
            put("repetitions", card.repetitions)
            put("next_review_day", card.nextReviewEpochDay)
            put("last_reviewed_day", card.lastReviewedEpochDay)
            put("lapses", card.lapses)
        }
        writableDatabase.insertWithOnConflict("review_cards", null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun getAllCompletedSteps(): Map<String, Set<DayStep>> {
        val map = mutableMapOf<String, MutableSet<DayStep>>()
        readableDatabase.rawQuery("SELECT day_id, step_name FROM day_steps", null).use { c ->
            while (c.moveToNext()) {
                val dayId = c.getString(0)
                val stepName = c.getString(1)
                val step = runCatching { DayStep.valueOf(stepName) }.getOrNull() ?: continue
                map.getOrPut(dayId) { mutableSetOf() }.add(step)
            }
        }
        return map
    }

    fun markDayStepCompleted(dayId: String, step: DayStep, epochDay: Long) {
        val values = ContentValues().apply {
            put("day_id", dayId)
            put("step_name", step.name)
            put("completed_day", epochDay)
        }
        writableDatabase.insertWithOnConflict("day_steps", null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun getAllDailyStats(): List<DailyStudyRecord> {
        val result = mutableListOf<DailyStudyRecord>()
        readableDatabase.rawQuery("SELECT * FROM daily_stats ORDER BY epoch_day ASC", null).use { c ->
            while (c.moveToNext()) {
                result += DailyStudyRecord(
                    epochDay = c.getLong(c.getColumnIndexOrThrow("epoch_day")),
                    minutesStudied = c.getInt(c.getColumnIndexOrThrow("minutes_studied")),
                    spokenSentences = c.getInt(c.getColumnIndexOrThrow("spoken_sentences")),
                    aiSessionsCompleted = c.getInt(c.getColumnIndexOrThrow("ai_sessions"))
                )
            }
        }
        return result
    }

    fun addStudyActivity(
        epochDay: Long,
        minutesDelta: Int = 0,
        spokenDelta: Int = 0,
        aiSessionDelta: Int = 0
    ) {
        val existing = readableDatabase.rawQuery(
            "SELECT minutes_studied, spoken_sentences, ai_sessions FROM daily_stats WHERE epoch_day = ?",
            arrayOf(epochDay.toString())
        ).use { c ->
            if (c.moveToFirst()) {
                Triple(c.getInt(0), c.getInt(1), c.getInt(2))
            } else {
                Triple(0, 0, 0)
            }
        }
        val values = ContentValues().apply {
            put("epoch_day", epochDay)
            put("minutes_studied", existing.first + minutesDelta)
            put("spoken_sentences", existing.second + spokenDelta)
            put("ai_sessions", existing.third + aiSessionDelta)
        }
        writableDatabase.insertWithOnConflict("daily_stats", null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun clearAllProgress() {
        writableDatabase.apply {
            delete("review_cards", null, null)
            delete("day_steps", null, null)
            delete("daily_stats", null, null)
        }
    }
}
