package com.example.metaforge.domain.model

data class DraftState(
    val allySlots: List<Hero?> = List(5) { null },
    val enemySlots: List<Hero?> = List(5) { null },
    val allyBans: List<Hero?> = List(5) { null },
    val enemyBans: List<Hero?> = List(5) { null },
    val isUserFirstPick: Boolean = true,
    // Bans per side, derived from target tier: Epic=3, Legend=4, Mythic=5.
    // Internal ban lists stay sized 5 for stable indexing; only the first
    // [banCountPerSide] entries count toward [isBanPhaseComplete] / are bannable.
    val banCountPerSide: Int = 5,
    // Players let bans run out, so the picks can begin although some bans are open.
    val bansClosed: Boolean = false
) {
    // Ban phase: free selection within the first [banCountPerSide] slots per side.
    val totalAllyBans = allyBans.take(banCountPerSide).count { it != null }
    val totalEnemyBans = enemyBans.take(banCountPerSide).count { it != null }
    val areBansFull = totalAllyBans >= banCountPerSide && totalEnemyBans >= banCountPerSide
    val isBanPhaseComplete = areBansFull || bansClosed

    val allyCount = allySlots.count { it != null }
    val enemyCount = enemySlots.count { it != null }
    val isComplete = isBanPhaseComplete && allyCount >= 5 && enemyCount >= 5
    val isReadyToAnalyze = allySlots.any { it != null } && enemySlots.any { it != null }
    val isEmpty = allyCount == 0 && enemyCount == 0 && totalAllyBans == 0 && totalEnemyBans == 0

    companion object {
        // Snake pick waves: 1-2-2-2-2-1, (isAlly, slotIndex)
        fun pickWaves(isUserFirstPick: Boolean): List<List<Pair<Boolean, Int>>> =
            if (isUserFirstPick) listOf(
                listOf(true to 0),
                listOf(false to 0, false to 1),
                listOf(true to 1, true to 2),
                listOf(false to 2, false to 3),
                listOf(true to 3, true to 4),
                listOf(false to 4)
            ) else listOf(
                listOf(false to 0),
                listOf(true to 0, true to 1),
                listOf(false to 1, false to 2),
                listOf(true to 2, true to 3),
                listOf(false to 3, false to 4),
                listOf(true to 4)
            )
    }

    // First incomplete wave index, -1 if ban not done, waves.size if all done
    fun currentPickWave(): Int {
        if (!isBanPhaseComplete) return -1
        val waves = pickWaves(isUserFirstPick)
        waves.forEachIndexed { idx, wave ->
            val complete = wave.all { (isAlly, slot) ->
                if (isAlly) allySlots.getOrNull(slot) != null
                else enemySlots.getOrNull(slot) != null
            }
            if (!complete) return idx
        }
        return waves.size
    }

    fun activePickSlots(): List<Pair<Boolean, Int>> {
        val waves = pickWaves(isUserFirstPick)
        val wave = currentPickWave()
        return if (wave in waves.indices) waves[wave] else emptyList()
    }

    /** The slots of the current wave that still wait for a hero. */
    fun openPickSlots(): List<Pair<Boolean, Int>> =
        activePickSlots().filter { (isAlly, i) -> (if (isAlly) allySlots else enemySlots)[i] == null }

    fun isCurrentPickSlot(index: Int, isAlly: Boolean): Boolean =
        activePickSlots().any { (a, s) -> a == isAlly && s == index }

    fun isAllyPickWave(): Boolean = activePickSlots().any { (isAlly, _) -> isAlly }

    fun canBan(index: Int, isAlly: Boolean): Boolean {
        if (index < 0 || index >= banCountPerSide) return false
        return if (isAlly) allyBans.getOrNull(index) == null
        else enemyBans.getOrNull(index) == null
    }

    fun getAllPickedAndBannedHeroes(): List<Hero> =
        (allySlots + enemySlots +
                allyBans.take(banCountPerSide) + enemyBans.take(banCountPerSide))
            .filterNotNull()

    fun getAllPickedHeroes(): List<Hero> = (allySlots + enemySlots).filterNotNull()

    fun pickAlly(index: Int, hero: Hero) = copy(allySlots = allySlots.replace(index, hero))
    fun pickEnemy(index: Int, hero: Hero) = copy(enemySlots = enemySlots.replace(index, hero))
    fun removeAlly(index: Int) = copy(allySlots = allySlots.replace(index, null))
    fun removeEnemy(index: Int) = copy(enemySlots = enemySlots.replace(index, null))

    fun banAlly(index: Int, hero: Hero) = copy(allyBans = allyBans.replace(index, hero))
    fun banEnemy(index: Int, hero: Hero) = copy(enemyBans = enemyBans.replace(index, hero))
    fun removeAllyBan(index: Int) = copy(allyBans = allyBans.replace(index, null))
    fun removeEnemyBan(index: Int) = copy(enemyBans = enemyBans.replace(index, null))

    fun resetAll() = DraftState(
        isUserFirstPick = isUserFirstPick,
        banCountPerSide = banCountPerSide
    )

    /** Place of a slot in the order of all ten picks, 1..10. */
    fun pickOrder(index: Int, isAlly: Boolean): Int =
        pickWaves(isUserFirstPick).flatten().indexOf(isAlly to index) + 1

    fun getTurnMessage(): String = when {
        isComplete -> "Draft complete"
        !isBanPhaseComplete -> if (totalAllyBans < banCountPerSide) "Your team bans" else "Enemy bans"
        else -> {
            val open = openPickSlots().size
            val team = if (isAllyPickWave()) "Your team" else "Enemy"
            if (open == 1) "$team picks" else "$team picks two"
        }
    }

    private fun <T> List<T>.replace(index: Int, value: T): List<T> =
        toMutableList().also { if (index in indices) it[index] = value }
}
