package de.djouhri.tardis.security

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

object GatewayZiel {

    private const val TUNNEL_HOST = "192.0.2.10"
    private const val KLARTEXT_PORT = 8140
    const val MTLS = "https://192.0.2.10:8443"

    fun datenZiel(gespeichert: String, hatZertifikat: Boolean): String {
        if (!hatZertifikat) return gespeichert
        val url = gespeichert.trim().toHttpUrlOrNull() ?: return gespeichert
        val klartextLane = url.scheme == "http" && url.host == TUNNEL_HOST && url.port == KLARTEXT_PORT
        return if (klartextLane) MTLS else gespeichert
    }
}
