package com.losingsanity.serplay.domain

/** Progress is the number of days in the goal's year that carry the goal's category. */
data class GoalProgress(val done: Int, val target: Int) {
    val reached: Boolean get() = target > 0 && done >= target
    val fraction: Float get() = if (target <= 0) 0f else (done.toFloat() / target).coerceIn(0f, 1f)

    companion object {
        fun of(entries: List<LoggedDay>, categoryId: Long, year: Int, target: Int) = GoalProgress(
            done = entries.filter { it.categoryId == categoryId && it.date.year == year }.distinctBy { it.date }.size,
            target = target,
        )
    }
}
