package data

// Coin amounts from BR-003. No database or Android code, so it can be unit tested.
object CoinRules {

    // Coins for each correctly answered comprehension question
    const val QUESTION_REWARD = 15
    const val STREAK_SAVER_PRICE = 100
    // Coins for claiming the streak on a day, based on the streak length that day.
    // Streaks shorter than 3 days earn nothing.
    fun streakReward(streakDays: Int): Int {
        return when {
            streakDays >= 15 -> 60
            streakDays >= 8 -> 40
            streakDays >= 3 -> 20
            else -> 0
        }
    }
}