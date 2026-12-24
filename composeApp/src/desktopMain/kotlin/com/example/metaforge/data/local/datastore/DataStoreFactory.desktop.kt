package com.example.metaforge.data.local.datastore

import java.io.File

/** Desktop implementation of [DataStoreFactory]: the folder it is given. */
actual class DataStoreFactory(private val folder: File) {
    actual fun producePath(): String = folder.path
}
