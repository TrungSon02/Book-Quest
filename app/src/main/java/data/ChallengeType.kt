package data

// The four daily challenges. The ids are fixed: they must match the ids
// seeded in the daily_challenges table.
enum class ChallengeType(val id: Long) {
    ANSWER_QUESTIONS(1),   // answer 3 questions correctly
    CONTINUE_READING(2),   // open a book you already started
    LONG_SESSION(3),       // one reading session of at least 15 minutes (900 seconds)
    READ_WORDS(4);         // read at least 500 words

    companion object {
        fun fromId(id: Long): ChallengeType? {
            return entries.firstOrNull { type -> type.id == id }
        }
    }
}