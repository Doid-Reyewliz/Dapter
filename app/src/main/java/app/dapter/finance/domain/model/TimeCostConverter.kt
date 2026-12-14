package app.dapter.finance.domain.model

import app.dapter.finance.data.local.UserProfile
import kotlin.math.roundToInt

object TimeCostConverter {

    fun getEffectiveHourlyRate(profile: UserProfile): Double {
        if (profile.hourlyRate > 0.0) return profile.hourlyRate
        if (profile.monthlyIncome > 0.0) {
            val weeklyHours = profile.workingHoursPerWeek.coerceIn(1, 80)
            val monthlyWorkingHours = weeklyHours * 4.33
            return profile.monthlyIncome / monthlyWorkingHours
        }
        return 0.0
    }

    /**
     * Converts an expense amount into hours and minutes of life/work.
     * Returns null if no hourly rate or income has been configured.
     */
    fun calculateLifeHours(amount: Double, profile: UserProfile): Pair<Int, Int>? {
        if (!profile.enableTimeCostLens) return null
        val hourlyRate = getEffectiveHourlyRate(profile)
        if (hourlyRate <= 0.0 || amount <= 0.0) return null

        val totalHours = amount / hourlyRate
        val wholeHours = totalHours.toInt()
        val minutes = ((totalHours - wholeHours) * 60).roundToInt()
        return Pair(wholeHours, minutes)
    }

    fun formatLifeHours(amount: Double, profile: UserProfile): String? {
        val (hours, minutes) = calculateLifeHours(amount, profile) ?: return null
        return when {
            hours > 0 && minutes > 0 -> "${hours}ч ${minutes}м работы"
            hours > 0 -> "${hours}ч работы"
            minutes > 0 -> "${minutes}м работы"
            else -> "< 1м работы"
        }
    }
}
