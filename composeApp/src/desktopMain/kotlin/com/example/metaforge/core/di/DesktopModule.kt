package com.example.metaforge.core.di

import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import com.example.metaforge.core.connectivity.ConnectivityObserver
import com.example.metaforge.core.connectivity.DesktopConnectivityObserver
import com.example.metaforge.core.util.DatabaseDriverFactory
import okio.Path.Companion.toOkioPath
import org.koin.dsl.module
import java.io.File

/** @param folder where the settings, the drafts and the hero list are kept */
fun desktopModule(folder: File) = module {
    single { DatabaseDriverFactory(File(folder, "metaforge.db")) }

    single<DataStore<Preferences>> {
        PreferenceDataStoreFactory.createWithPath(
            // A computer that was switched off while it wrote leaves half a file. The app has to start all the same.
            corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
            produceFile = { File(folder, "metaforge.preferences_pb").toOkioPath() }
        )
    }

    single<ConnectivityObserver> { DesktopConnectivityObserver() }
}
