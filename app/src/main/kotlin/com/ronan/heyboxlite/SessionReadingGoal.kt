package com.ronan.heyboxlite

import android.content.Context

internal val readingGoalOptions = listOf(0, 5, 10, 15, 20, 30, 45, 60, 90, 120)
private const val READING_GOAL = "reading_goal_minutes"

private fun SessionStore.readingPreferences() =
    appContext().getSharedPreferences(SecureStrings.preferencesName(), Context.MODE_PRIVATE)

internal fun SessionStore.readingGoalMinutes(): Int = readingPreferences().getInt(READING_GOAL, 30)

internal fun SessionStore.setReadingGoalMinutes(minutes: Int) {
    require(minutes in readingGoalOptions)
    readingPreferences().edit().putInt(READING_GOAL, minutes).apply()
}
