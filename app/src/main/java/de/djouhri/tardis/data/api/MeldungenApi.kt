package de.djouhri.tardis.data.api

import de.djouhri.tardis.data.model.tardis.MeldungenAntwort
import de.djouhri.tardis.data.model.tardis.StummErgebnis
import de.djouhri.tardis.data.model.tardis.StummSetzen
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST

/** Meldungszentrale: Verlauf aus ntfy, Stummschalten ueber brain-bus (das Gateway reicht durch). */
interface MeldungenApi {

    @GET("v1/meldungen")
    suspend fun liste(): MeldungenAntwort

    /** `stunden` 0 hebt auf, sonst 1, 8, 24 oder 168. */
    @POST("v1/meldungen/stumm")
    suspend fun stumm(@Body body: StummSetzen): StummErgebnis
}
