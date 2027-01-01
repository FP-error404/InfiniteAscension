package com.infiniteascension.core.domain.hero

/** Combat attributes that grow with levels. Maximum HP lives in [HeroCondition]. */
data class HeroStats(val attack: Int, val defense: Int, val speed: Int) {
    init {
        require(attack >= 0 && defense >= 0 && speed >= 0) { "Hero stats cannot be negative" }
    }

    operator fun plus(other: HeroStats) =
        HeroStats(attack + other.attack, defense + other.defense, speed + other.speed)

    operator fun minus(other: HeroStats) =
        HeroStats(attack - other.attack, defense - other.defense, speed - other.speed)

    companion object {
        val ZERO = HeroStats(0, 0, 0)

        /** The attributes of a Hero that has only ever gained levels. */
        fun baseline(classType: HeroClassType, level: Int): HeroStats = ClassProfile.of(classType).statsAt(level)
    }
}

/** The one place that says how each class starts and grows. */
data class ClassProfile(
    val baseHp: Int,
    val base: HeroStats,
    val hpPerLevel: Int,
    val growth: HeroStats
) {
    fun maxHpAt(level: Int): Int = baseHp + hpPerLevel * (level - 1)

    fun statsAt(level: Int): HeroStats = HeroStats(
        base.attack + growth.attack * (level - 1),
        base.defense + growth.defense * (level - 1),
        base.speed + growth.speed * (level - 1)
    )

    companion object {
        private val PROFILES = mapOf(
            HeroClassType.WARRIOR to ClassProfile(100, HeroStats(15, 10, 8), 14, HeroStats(3, 2, 1)),
            HeroClassType.TANK to ClassProfile(130, HeroStats(11, 14, 5), 18, HeroStats(2, 3, 0)),
            HeroClassType.ASSASSIN to ClassProfile(80, HeroStats(17, 6, 13), 10, HeroStats(4, 1, 2)),
            HeroClassType.ARCHER to ClassProfile(85, HeroStats(16, 7, 11), 11, HeroStats(3, 1, 2)),
            HeroClassType.MAGE to ClassProfile(70, HeroStats(19, 5, 8), 8, HeroStats(4, 1, 1)),
            HeroClassType.HEALER to ClassProfile(90, HeroStats(10, 8, 9), 12, HeroStats(2, 2, 1))
        )

        fun of(classType: HeroClassType): ClassProfile = PROFILES.getValue(classType)
    }
}
