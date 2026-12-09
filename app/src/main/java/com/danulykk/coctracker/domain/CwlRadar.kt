package com.danulykk.coctracker.domain

import java.time.Instant
import java.time.ZoneOffset
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.ceil

data class CwlWarning(
    val overlaps: Boolean,
    val isHero: Boolean = false,
    val isPet: Boolean = false,
    val hoursToCut: Int = 0,
    val monthStr: String = ""
)

object CwlRadar {
    val KNOWN_HEROES = listOf(
        "Barbarian King",
        "Archer Queen",
        "Grand Warden",
        "Royal Champion",
        "Minion Prince",
        "Dragon Duke"
    )

    val KNOWN_PETS = listOf(
        "L.A.S.S.I",
        "Electro Owl",
        "Mighty Yak",
        "Unicorn",
        "Frosty",
        "Diggy",
        "Poison Lizard",
        "Phoenix",
        "Spirit Fox",
        "Angry Jelly",
        "Sneezy",
        "Greedy Raven"
    )

    fun isHeroUpgrade(name: String?, extraHeroList: List<String> = emptyList()): Boolean {
        if (name.isNullOrBlank()) return false
        val heroes = if (extraHeroList.isNotEmpty()) {
            (extraHeroList + KNOWN_HEROES).distinct()
        } else {
            KNOWN_HEROES
        }
        return heroes.any { name.contains(it, ignoreCase = false) }
    }

    fun getCwlWarning(
        finishTimeMs: Long,
        upgradeName: String,
        category: String = "",
        extraHeroList: List<String> = emptyList()
    ): CwlWarning {
        val zoned = Instant.ofEpochMilli(finishTimeMs).atZone(ZoneOffset.UTC)
        val cwlStartMs = zoned.withDayOfMonth(1).withHour(8).withMinute(0).withSecond(0).withNano(0)
            .toInstant().toEpochMilli()
        val cwlEndMs = zoned.withDayOfMonth(11).withHour(8).withMinute(0).withSecond(0).withNano(0)
            .toInstant().toEpochMilli()

        if (finishTimeMs in cwlStartMs..cwlEndMs) {
            val isHero = isHeroUpgrade(upgradeName, extraHeroList)
            val isPet = category == "pet" || KNOWN_PETS.any { upgradeName.contains(it) }
            if (isHero || isPet) {
                val hoursToCut = ceil((finishTimeMs - cwlStartMs) / 3_600_000.0).toInt()
                val monthStr = zoned.month.getDisplayName(TextStyle.SHORT, Locale.US)
                return CwlWarning(
                    overlaps = true,
                    isHero = isHero,
                    isPet = isPet,
                    hoursToCut = hoursToCut,
                    monthStr = monthStr
                )
            }
        }
        return CwlWarning(overlaps = false)
    }
}
