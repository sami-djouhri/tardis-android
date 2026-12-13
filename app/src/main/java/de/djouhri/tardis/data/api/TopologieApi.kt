package de.djouhri.tardis.data.api

import de.djouhri.tardis.data.model.tardis.TopologieAnsicht
import de.djouhri.tardis.data.model.tardis.TopologieAuswahl
import retrofit2.http.GET
import retrofit2.http.Query

/** Topologie, fertig gerechnet von Tardis; mobile-api reicht unveraendert durch. */
interface TopologieApi {
    @GET("v1/ops/topologie/ansicht")
    suspend fun ansicht(): TopologieAnsicht

    /** Umgebung (1 und 2 Stufen) und „was waere, wenn er ausfaellt“ zu einem Knoten. */
    @GET("v1/ops/topologie/auswahl")
    suspend fun auswahl(@Query("knoten") knoten: String): TopologieAuswahl
}
