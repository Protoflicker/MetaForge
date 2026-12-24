package com.example.metaforge.core.network

/** The Windows app asks no AI service, so it needs no key. */
actual object ApiConfig {
    actual val geminiApiKey: String = ""
}
