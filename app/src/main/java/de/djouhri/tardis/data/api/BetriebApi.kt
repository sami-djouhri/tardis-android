package de.djouhri.tardis.data.api

import de.djouhri.tardis.data.model.tardis.HausbusAus
import de.djouhri.tardis.data.model.tardis.HeilErgebnis
import de.djouhri.tardis.data.model.tardis.HeilungAus
import de.djouhri.tardis.data.model.tardis.KapazitaetAus
import de.djouhri.tardis.data.model.tardis.LeitstandAus
import de.djouhri.tardis.data.model.tardis.SichernErgebnis
import de.djouhri.tardis.data.model.tardis.SicherheitAus
import de.djouhri.tardis.data.model.tardis.SicherungenAus
import de.djouhri.tardis.di.LANGE_FRIST_HEADER
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.POST
import retrofit2.http.Path

/** Betrieb (Tardis eins 4): was bisher nur das Web hatte, nativ in der App. */
interface BetriebApi {
    @GET("v1/betrieb/sicherheit")
    suspend fun sicherheit(): SicherheitAus

    @GET("v1/betrieb/heilung")
    suspend fun heilung(): HeilungAus

    /** Startet oder startet neu; die docker-api wartet den Container ab. */
    @Headers("$LANGE_FRIST_HEADER: 60")
    @POST("v1/betrieb/heilung/{id}/ausfuehren")
    suspend fun heilen(@Path("id") id: String): HeilErgebnis

    @GET("v1/betrieb/hausbus")
    suspend fun hausbus(): HausbusAus

    @GET("v1/betrieb/sicherungen")
    suspend fun sicherungen(): SicherungenAus

    @Headers("$LANGE_FRIST_HEADER: 60")
    @POST("v1/betrieb/sicherungen/{id}/sichern")
    suspend fun sichern(@Path("id") id: Int): SichernErgebnis

    @GET("v1/betrieb/kapazitaet")
    suspend fun kapazitaet(): KapazitaetAus

    @GET("v1/betrieb/leitstand")
    suspend fun leitstand(): LeitstandAus
}
