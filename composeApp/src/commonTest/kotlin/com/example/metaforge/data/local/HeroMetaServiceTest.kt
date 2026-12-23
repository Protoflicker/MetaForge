package com.example.metaforge.data.local

import com.example.metaforge.domain.model.RankTier
import com.example.metaforge.domain.model.StatsScope
import com.example.metaforge.metaHero
import com.example.metaforge.metaJson
import com.example.metaforge.rates
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotSame
import kotlin.test.assertSame

/** Unit tests for [HeroMetaService]: the list is put together once, until something newer was stored. */
class HeroMetaServiceTest {

    private var builds = 0
    private var hasNews = false
    private val service = HeroMetaService(
        jsonLoader = { builds++; metaJson(metaHero(1, "Miya"), metaHero(2, "Ling")) },
        rankDataLoader = { scope -> if (scope.rank == RankTier.EPIC) mapOf(rates(1, win = 0.6), rates(2, win = 0.4)) else mapOf(rates(1, win = 0.4), rates(2, win = 0.6)) },
        rankDataRefresher = { hasNews }
    )

    @Test
    fun `list is put together once`() = runTest {
        assertSame(service.getAllHeroes(), service.getAllHeroes())
        assertEquals(1, builds)
    }

    @Test
    fun `every rank has its own order`() = runTest {
        assertEquals("Ling", service.getAllHeroes(StatsScope(RankTier.MYTHIC)).first().name)
        assertEquals("Miya", service.getAllHeroes(StatsScope(RankTier.EPIC)).first().name)
        assertEquals("Ling", service.getAllHeroes(StatsScope(RankTier.MYTHIC)).first().name)
        assertEquals(2, builds, "going back to a rank must not build its list again")
    }

    @Test
    fun `newer figures raise the version and the list is read again`() = runTest {
        val before = service.getAllHeroes()
        hasNews = true

        service.refresh(StatsScope())

        assertEquals(1, service.version.value)
        assertNotSame(before, service.getAllHeroes())
    }

    @Test
    fun `no news keeps version and list`() = runTest {
        val before = service.getAllHeroes()
        service.refresh(StatsScope())
        assertEquals(0, service.version.value)
        assertSame(before, service.getAllHeroes())
    }
}
