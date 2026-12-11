package com.devsaged.lamma.domain.sound

/**
 * Selects which prerecorded Palestinian commentary clip to play for a game event.
 * Pure selection logic (testable); SoundManager handles actual playback.
 *
 * Avoids repeating the most recent clip when a category has other clips,
 * and rate-limits casual commentary.
 */
class CommentaryEngine(
    private val random: (Int) -> Int = { (0 until it).random() },
    private val historySize: Int = 4,
) {
    enum class Category {
        LEADER_PRAISE,      // مدح المتصدر
        BAD_SCORE_TAUNT,    // سخرية من نتيجة سيئة
        BIG_LOSS,           // خسارة كبيرة
        COMEBACK,           // انقلاب النتيجة
        NEAR_WIN,           // الاقتراب من الفوز
        KABOOT,             // الكبوت
        WINNER_ANNOUNCE,    // إعلان الفائز
        RANDOM_BANTER,      // تعليقات عشوائية
        CELEBRATION_SFX,    // مؤثرات الاحتفال
        ROUND_SFX,          // مؤثرات التسجيل
    }

    enum class Intensity { OFF, LIGHT, HEAVY }

    data class Clip(val id: String, val category: Category, val text: String)

    private val history = ArrayDeque<String>()

    /** Picks a clip from [available] for [category], avoiding recent repeats. Null if none. */
    fun pick(category: Category, available: List<Clip>, intensity: Intensity): Clip? {
        if (intensity == Intensity.OFF) return null
        val pool = available.filter { it.category == category && it.id !in history }
        val eligible = if (pool.isNotEmpty()) pool else {
            val matching = available.filter { it.category == category }
            matching.filter { it.id != history.lastOrNull() }.ifEmpty { matching }
        }
        val choice = eligible.takeIf { it.isNotEmpty() }?.let { it[random(it.size)] } ?: return null
        history.addLast(choice.id)
        while (history.size > historySize) history.removeFirst()
        return choice
    }

    /**
     * Classify a round's result into a commentary event, given per-seat deltas and totals.
     * Returns null when nothing worth commenting on happened (most rounds).
     */
    fun classifyRound(
        deltas: List<Int>,
        totals: List<Int>,
        previousLeader: Int?,
        kaboot: Boolean,
        target: Int?,
    ): Category? {
        if (kaboot) return Category.KABOOT
        val worst = deltas.minOrNull() ?: return null
        val newLeader = totals.indices.maxByOrNull { totals[it] } ?: return null
        if (previousLeader != null && previousLeader != newLeader) return Category.COMEBACK
        target?.let {
            val top = totals[newLeader]
            if (top < it && it - top <= 15) return Category.NEAR_WIN
        }
        if (worst <= -75) return Category.BIG_LOSS
        return null
    }

    /** Random banter gate: at most every [minRoundGap] rounds, and never in LIGHT mode more often. */
    fun shouldPlayRandomBanter(roundsSinceLastBanter: Int, intensity: Intensity): Boolean {
        if (intensity == Intensity.OFF) return false
        val gap = if (intensity == Intensity.HEAVY) 2 else 4
        return roundsSinceLastBanter >= gap
    }
}
