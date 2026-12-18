package com.englishroad.app.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.englishroad.core.planner.DayStep
import com.englishroad.core.srs.CardType
import com.englishroad.core.srs.ReviewCardState
import com.englishroad.core.stats.DailyStudyRecord

class EnglishRoadDb(context: Context) : SQLiteOpenHelper(context, "english_road.db", null, 3) {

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
        createV2(db)
        createV3(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) createV2(db)
        if (oldVersion < 3) createV3(db)
    }

    /** 3판: FSRS 안정성·어려움, 틀린 것 다시 보기(다음 날 → 3일 → 일주일). */
    private fun createV3(db: SQLiteDatabase) {
        for (sql in listOf(
            "ALTER TABLE review_cards ADD COLUMN stability REAL DEFAULT 0",
            "ALTER TABLE review_cards ADD COLUMN difficulty REAL DEFAULT 0",
        )) try { db.execSQL(sql) } catch (_: Exception) {}
        db.execSQL("CREATE TABLE IF NOT EXISTS ghost(key TEXT PRIMARY KEY, stage INTEGER, due INTEGER)")
    }

    /** day 이후의 기록(약점 분석용). */
    fun attemptsSince(day: Long): List<com.englishroad.core.diagnose.EnAttemptRow> {
        val out = ArrayList<com.englishroad.core.diagnose.EnAttemptRow>()
        readableDatabase.rawQuery(
            "SELECT day, key, qtype, ok, given, answer, slip, tested, src FROM attempt WHERE day >= ? AND qtype IN ('WORD', 'SPEAK', 'TALK') ORDER BY at",
            arrayOf(day.toString())
        ).use { c ->
            while (c.moveToNext()) out += com.englishroad.core.diagnose.EnAttemptRow(
                c.getLong(0), c.getString(1) ?: "", c.getString(2) ?: "", c.getInt(3) == 1, c.getString(4) ?: "",
                c.getString(5) ?: "", c.getString(6) ?: "", c.getString(7) ?: "", c.getString(8) ?: ""
            )
        }
        return out
    }

    /** 다시 보기: 항목 → (단계, 다음 날짜). */
    fun ghosts(): Map<String, Pair<Int, Long>> {
        val out = HashMap<String, Pair<Int, Long>>()
        readableDatabase.rawQuery("SELECT key, stage, due FROM ghost", null).use { c -> while (c.moveToNext()) out[c.getString(0)] = c.getInt(1) to c.getLong(2) }
        return out
    }

    fun setGhost(key: String, stage: Int, due: Long) {
        writableDatabase.insertWithOnConflict("ghost", null, ContentValues().apply { put("key", key); put("stage", stage); put("due", due) }, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun deleteGhost(key: String) { writableDatabase.delete("ghost", "key = ?", arrayOf(key)) }

    /**
     * 2판: 푼 문제·말한 문장 하나하나의 기록(틀린 까닭을 찾는 데 씀).
     * slip: 틀린 까닭들(쉼표로), tested: 보기에 들어 있던 착각들, ms: 고르는 데 걸린 시간.
     */
    private fun createV2(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS attempt(at INTEGER, day INTEGER, key TEXT, qtype TEXT, ok INTEGER," +
                " given TEXT, answer TEXT, slip TEXT, note TEXT, tested TEXT, score INTEGER, ms INTEGER, src TEXT)"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS attempt_day ON attempt(day)")
    }

    fun addAttempt(at: Long, day: Long, key: String, qtype: String, ok: Boolean, given: String, answer: String,
                   slip: String, note: String, tested: String, score: Int, ms: Long, src: String) {
        writableDatabase.insert("attempt", null, ContentValues().apply {
            put("at", at); put("day", day); put("key", key); put("qtype", qtype); put("ok", if (ok) 1 else 0)
            put("given", given); put("answer", answer); put("slip", slip); put("note", note); put("tested", tested)
            put("score", score); put("ms", ms); put("src", src)
        })
    }

    /** day 이후에 이 까닭으로 틀린 횟수(slip 칸에 쉼표로 여럿 들어갈 수 있음). */
    fun slipCount(slip: String, sinceDay: Long): Int =
        readableDatabase.rawQuery(
            "SELECT COUNT(*) FROM attempt WHERE ok = 0 AND day >= ? AND (',' || slip || ',') LIKE ?",
            arrayOf(sinceDay.toString(), "%,$slip,%")
        ).use { c -> if (c.moveToFirst()) c.getInt(0) else 0 }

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
                    lapses = c.getInt(c.getColumnIndexOrThrow("lapses")),
                    stability = c.getColumnIndex("stability").takeIf { it >= 0 }?.let { c.getDouble(it) } ?: 0.0,
                    difficulty = c.getColumnIndex("difficulty").takeIf { it >= 0 }?.let { c.getDouble(it) } ?: 0.0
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
            put("stability", card.stability)
            put("difficulty", card.difficulty)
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
            delete("ghost", null, null)
            delete("day_steps", null, null)
            delete("daily_stats", null, null)
            delete("attempt", null, null)
        }
    }
}
