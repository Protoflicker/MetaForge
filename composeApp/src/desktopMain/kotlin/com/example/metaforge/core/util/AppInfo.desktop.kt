package com.example.metaforge.core.util

/** build.gradle.kts hands the version over when the program starts. */
actual object AppInfo {
    actual val versionName: String = System.getProperty("metaforge.version") ?: "in development"
}
