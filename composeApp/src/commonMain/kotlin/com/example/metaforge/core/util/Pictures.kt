package com.example.metaforge.core.util

import io.ktor.http.encodeURLParameter

private const val PROXY = "https://wsrv.nl/?url="

/**
 * Hero pictures are linked through an image proxy as originals of about 280 KB.
 * Asking that proxy for the size a phone can show brings a portrait down to about 25 KB.
 */
fun sizedPicture(url: String, width: Int = 240): String = when {
    url.isBlank() -> ""
    url.startsWith(PROXY) && "&w=" !in url -> "$url&w=$width&output=webp&q=80"
    url.startsWith("http") && !url.startsWith(PROXY) -> "$PROXY${url.encodeURLParameter()}&w=$width&output=webp&q=80"
    else -> url
}
