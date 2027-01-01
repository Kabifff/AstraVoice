package com.kabifff.astravoice.features

/** What Pip shows, with words for people who can't see the picture. */
enum class PipMood(val description: String) {
    SLEEPING("Pip is asleep. Not listening"),
    PAUSED("Pip is resting. Listening is paused"),
    LISTENING("Pip is listening for a wake phrase"),
    WAKE("Pip heard you. Ask your question"),
    THINKING("Pip is waiting for an answer"),
    SPEAKING("Pip is speaking the reply"),
    HAPPY("Pip got an answer"),
    TROUBLE("Pip ran into a problem"),
    OFFLINE("Pip has no internet connection"),
}
