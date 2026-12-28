package com.novadrift.game.engine

/**
 * Persistent achievements. Definitions + evaluation are pure Kotlin so they can
 * be unit-tested; persistence & toasts are handled by the UI layer.
 */
enum class AchievementId(
    val displayName: String,
    val description: String,
    val colorArgb: Long,
    val glyph: String
) {
    FIRST_BLOOD("İLK KAN", "İlk düşmanı yok et", GameConstants.COLOR_MAGENTA, "✦"),
    WAVE_5("DALGA KAŞİFİ", "5. dalgaya ulaş", GameConstants.COLOR_CYAN, "05"),
    WAVE_10("DERİN UZAY", "10. dalgaya ulaş", GameConstants.COLOR_VIOLET, "10"),
    BOSS_SLAYER("BOSS AVCISI", "Bir boss'u yok et", GameConstants.COLOR_RED, "☠"),
    BOSS_LEGEND("BOSS İMPARATORU", "Kariyerinde 10 boss yok et", GameConstants.COLOR_AMBER, "♛"),
    COMBO_8("SERİ KATİL", "x8 kombo zinciri yap", GameConstants.COLOR_MAGENTA, "x8"),
    COMBO_12("KOMBO USTASI", "x12 kombo zinciri yap", GameConstants.COLOR_ORANGE, "12"),
    SCORE_10K("YILDIZ TOZU", "Tek koşuda 10.000 puan", GameConstants.COLOR_CYAN, "★"),
    SCORE_50K("NOVA EFSANESİ", "Tek koşuda 50.000 puan", GameConstants.COLOR_AMBER, "✷"),
    FLEET_ADMIRAL("FİLO AMİRALİ", "Tüm gemilerin kilidini aç", GameConstants.COLOR_EMERALD, "✈"),
    CREDIT_HOARDER("SERVET", "Toplam ◆ 10.000 kredi topla", GameConstants.COLOR_AMBER, "◆"),
    SURVIVOR("HAYATTA KALAN", "Tek koşuda 5 dakika hayatta kal", GameConstants.COLOR_EMERALD, "∞")
}

/**
 * Snapshot of everything achievements can react to. Run values come from the
 * live engine; career values are lifetime totals banked at game over.
 */
data class AchievementContext(
    val runActive: Boolean = false,
    val wave: Int = 1,
    val score: Int = 0,
    val maxCombo: Int = 1,
    val runSeconds: Float = 0f,
    val destroyedCount: Int = 0,
    val bossKillsThisRun: Int = 0,
    val careerBossKills: Int = 0,
    val careerCreditsEarned: Int = 0,
    val unlockedShips: Int = 0,
    val totalShips: Int = 0
)

object Achievements {

    fun evaluate(ctx: AchievementContext, alreadyUnlocked: Set<AchievementId>): List<AchievementId> {
        val newly = ArrayList<AchievementId>(4)
        fun check(id: AchievementId, condition: Boolean) {
            if (condition && id !in alreadyUnlocked) newly.add(id)
        }

        check(AchievementId.FIRST_BLOOD, ctx.destroyedCount >= 1)
        check(AchievementId.WAVE_5, ctx.wave >= 5)
        check(AchievementId.WAVE_10, ctx.wave >= 10)
        // Boss kills count career + current run so the toast can fire mid-run too.
        check(AchievementId.BOSS_SLAYER, ctx.careerBossKills + ctx.bossKillsThisRun >= 1)
        check(AchievementId.BOSS_LEGEND, ctx.careerBossKills + ctx.bossKillsThisRun >= 10)
        check(AchievementId.COMBO_8, ctx.maxCombo >= 8)
        check(AchievementId.COMBO_12, ctx.maxCombo >= 12)
        check(AchievementId.SCORE_10K, ctx.score >= 10_000)
        check(AchievementId.SCORE_50K, ctx.score >= 50_000)
        check(
            AchievementId.FLEET_ADMIRAL,
            ctx.totalShips > 0 && ctx.unlockedShips >= ctx.totalShips
        )
        check(AchievementId.CREDIT_HOARDER, ctx.careerCreditsEarned >= 10_000)
        check(AchievementId.SURVIVOR, ctx.runSeconds >= 300f)

        return newly
    }
}
