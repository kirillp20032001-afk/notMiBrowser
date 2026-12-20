package com.glass.browser

import android.webkit.WebResourceResponse
import java.io.ByteArrayInputStream

object AdBlocker {

    private val blockedHosts = setOf(
        "doubleclick.net",
        "googlesyndication.com",
        "googleadservices.com",
        "google-analytics.com",
        "googletagmanager.com",
        "adservice.google.com",
        "an.yandex.ru",
        "mc.yandex.ru",
        "adfox.ru",
        "taboola.com",
        "outbrain.com",
        "criteo.com",
        "criteo.net",
        "pubmatic.com",
        "rubiconproject.com",
        "openx.net",
        "adnxs.com",
        "adsafeprotected.com",
        "moatads.com",
        "amazon-adsystem.com",
        "facebook.net",
        "hotjar.com",
        "popads.net",
        "propellerads.com"
    )

    fun isAdHost(host: String?): Boolean {
        if (host.isNullOrBlank()) return false
        val normalized = host.lowercase()
        return blockedHosts.any { blocked ->
            normalized == blocked || normalized.endsWith(".$blocked")
        }
    }

    fun emptyResponse(): WebResourceResponse =
        WebResourceResponse(
            "text/plain",
            "utf-8",
            ByteArrayInputStream(ByteArray(0))
        )
}
