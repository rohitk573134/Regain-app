package com.example.domain

import java.util.concurrent.ConcurrentHashMap
import kotlin.random.Random

enum class FrictionMode(val label: String, val description: String) {
    BREATHE("Breathing Pause", "Calm countdown before navigating away or continuing"),
    TYPE_INTENTION("Intention Typing", "Type a short mindful phrase to unlock a 5-min grace pass"),
    MATH("Mental Math", "Solve a quick arithmetic check to break autopilot")
}

data class MathChallenge(
    val prompt: String,
    val expectedAnswer: Int
)

object FrictionChallengeHelper {

    private val intentionPhrases = listOf(
        "stay mindful",
        "protect my focus",
        "one calm step",
        "intentional time"
    )

    // In-memory 5-minute grace pass map: packageName -> expiry epoch ms
    private val gracePasses = ConcurrentHashMap<String, Long>()

    fun grantGracePass(packageName: String, minutes: Int = 5, nowMs: Long = System.currentTimeMillis()) {
        gracePasses[packageName] = nowMs + minutes * 60_000L
    }

    fun hasActiveGracePass(packageName: String, nowMs: Long = System.currentTimeMillis()): Boolean {
        val until = gracePasses[packageName] ?: return false
        if (until > nowMs) return true
        gracePasses.remove(packageName)
        return false
    }

    fun clearAllGracePasses() {
        gracePasses.clear()
    }

    fun pickIntentionPhrase(seed: Int = Random.nextInt()): String {
        val idx = (seed and Int.MAX_VALUE) % intentionPhrases.size
        return intentionPhrases[idx]
    }

    fun matchesIntention(input: String, expected: String): Boolean {
        return input.trim().equals(expected.trim(), ignoreCase = true)
    }

    fun generateMathChallenge(random: Random = Random.Default): MathChallenge {
        val a = random.nextInt(12, 39)
        val b = random.nextInt(6, 24)
        return MathChallenge(
            prompt = "$a + $b = ?",
            expectedAnswer = a + b
        )
    }

    fun matchesMath(input: String, expected: Int): Boolean {
        return input.trim().toIntOrNull() == expected
    }
}
