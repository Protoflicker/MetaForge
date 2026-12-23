package com.example.metaforge.core.di

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import com.example.metaforge.core.network.HttpClientFactory
import com.example.metaforge.core.util.DatabaseDriverFactory
import com.example.metaforge.data.local.HeroMetaService
import com.example.metaforge.data.local.HeroSnapshotSource
import com.example.metaforge.data.local.MetaForgeDatabaseWrapper
import com.example.metaforge.data.local.datastore.DraftPreferences
import com.example.metaforge.data.local.datastore.ThemePreferences
import com.example.metaforge.data.local.datastore.UserPreferences
import com.example.metaforge.data.remote.HeroMetaFetcher
import com.example.metaforge.data.remote.api.MLBBApiService
import com.example.metaforge.data.repository.DraftRepositoryImpl
import com.example.metaforge.data.repository.HeroStatsRepositoryImpl
import com.example.metaforge.data.repository.HeroSync
import com.example.metaforge.domain.repository.DraftRepository
import com.example.metaforge.domain.repository.HeroStatsRepository
import com.example.metaforge.presentation.screens.counterpick.CounterPickViewModel
import com.example.metaforge.presentation.screens.draft_arena.DraftViewModel
import com.example.metaforge.presentation.screens.draft_setup.DraftSetupViewModel
import com.example.metaforge.presentation.screens.hero_encyclopedia.TierListViewModel
import com.example.metaforge.presentation.screens.hero_select.HeroSelectViewModel
import com.example.metaforge.presentation.screens.heroselect.HeroInfoViewModel
import com.example.metaforge.presentation.screens.home.HomeViewModel
import com.example.metaforge.presentation.screens.settings.SettingsViewModel
import kotlinx.coroutines.Dispatchers
import metaforge.composeapp.generated.resources.Res
import org.jetbrains.compose.resources.ExperimentalResourceApi
import org.koin.core.context.startKoin
import org.koin.core.module.Module
import org.koin.dsl.KoinAppDeclaration
import org.koin.dsl.module

@OptIn(ExperimentalResourceApi::class)
val appModule = module {
    // Network
    single { HttpClientFactory.create() }
    single { MLBBApiService(get()) }

    // Database
    single { MetaForgeDatabaseWrapper(get<DatabaseDriverFactory>().createDriver()) }

    // DataStore preferences
    single { UserPreferences(get<DataStore<Preferences>>()) }
    single { DraftPreferences(get<DataStore<Preferences>>()) }
    single { ThemePreferences(get<DataStore<Preferences>>()) }

    // The figures that came with the app, for a first start without a connection
    single { HeroSnapshotSource { Res.readBytes("files/heroes.json").decodeToString() } }

    // The community hero list from GitHub, kept in DataStore for offline use
    single { HeroMetaFetcher(get(), get<DataStore<Preferences>>(), get()) }

    // Everything measured: rates per rank, match-ups, trends
    single<HeroStatsRepository> { HeroStatsRepositoryImpl(get(), get(), get()) }

    // Hero meta service: puts the stored data together, caches the lists for the session
    single {
        val meta = get<HeroMetaFetcher>()
        val stats = get<HeroStatsRepository>()
        val database = get<MetaForgeDatabaseWrapper>()
        val snapshot = get<HeroSnapshotSource>()
        HeroMetaService(
            jsonLoader = { meta.fetchJson() },
            rankDataLoader = { stats.getRankData(it) },
            rosterLoader = { database.getAllHeroes().ifEmpty { snapshot.load().heroes.map { it.toHero() } } },
            rankDataRefresher = { stats.refresh(it, HeroSync.MAX_AGE_MS) },
            buildOn = Dispatchers.Default
        )
    }

    // Repository (single = stateful draft state)
    single<DraftRepository> {
        DraftRepositoryImpl(
            prefs    = getOrNull<DraftPreferences>(),
            database = get(),
            api      = get(),
            stats    = get(),
            heroMeta = get(),
            snapshot = get()
        )
    }
    single { HeroSync(get(), get(), get()) }

    // ViewModels
    factory { HomeViewModel(get(), get(), get(), get()) }
    factory { DraftSetupViewModel() }
    factory { DraftViewModel(get<DraftRepository>(), get<HeroMetaService>()) }
    factory { HeroSelectViewModel(get<DraftRepository>(), get<HeroMetaService>()) }
    factory { CounterPickViewModel(get<DraftRepository>()) }
    factory { TierListViewModel(get<HeroMetaService>(), get()) }
    factory { HeroInfoViewModel(get<HeroMetaService>(), get(), get(), get()) }
    factory { SettingsViewModel(get(), get(), get(), get()) }
}

fun initKoin(platformModules: List<Module>, appDeclaration: KoinAppDeclaration = {}) {
    startKoin {
        appDeclaration()
        modules(appModule, *platformModules.toTypedArray())
    }
}
