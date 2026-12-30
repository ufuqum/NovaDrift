package com.novadrift.game.engine

import kotlin.random.Random

/**
 * Deterministic daily challenge modifiers.
 * All players on the same calendar day get the same seed & modifier set.
 * Pure Kotlin (no clock access) so callers pass the epoch day.
 */
data class DailyModifiers(
    val enemySpeedMult: Float = 1f,
    val enemyFireMult: Float = 1f,
    val creditMult: Int = 1,
    val scoreMult: Float = 1f,
    val startShield: Boolean = false,
    val comboWindowMult: Float = 1f,
    val labels: List<String> = emptyList()
)

object DailyChallenge {

    fun forEpochDay(epochDay: Long): DailyModifiers {
        val rng = Random(epochDay * 1_000_003L + 0x5EEDL)

        data class Mod(val label: String, val apply: (DailyModifiers) -> DailyModifiers)

        val pool = listOf(
            Mod("HIZLI DÜŞMANLAR") { it.copy(enemySpeedMult = 1.30f) },
            Mod("ÖFKELİ ATEŞ") { it.copy(enemyFireMult = 1.35f) },
            Mod("ÇİFT KREDİ") { it.copy(creditMult = 2) },
            Mod("PUAN BONUSU +%50") { it.copy(scoreMult = 1.5f) },
            Mod("BAŞLANGIÇ KALKANI") { it.copy(startShield = true) },
            Mod("DAR KOMBO PENCERESİ") { it.copy(comboWindowMult = 0.55f) }
        )

        val chosen = pool.shuffled(rng).take(3)
        var mods = DailyModifiers()
        val labels = ArrayList<String>(chosen.size)
        for (m in chosen) {
            mods = m.apply(mods)
            labels.add(m.label)
        }
        return mods.copy(labels = labels)
    }
}
