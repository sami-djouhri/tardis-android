package de.djouhri.tardis.security

import de.djouhri.tardis.BuildConfig
import de.djouhri.tardis.data.local.SettingsStore
import de.djouhri.tardis.di.ApplicationScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SessionState @Inject constructor(
    settingsStore: SettingsStore,
    private val deviceKeystore: DeviceKeystore,
    @ApplicationScope scope: CoroutineScope,
) {
    @Volatile
    var token: String? = null
        private set

    @Volatile
    private var storedGatewayUrl: String? = null

    @Volatile
    var caFingerprint: String? = null
        private set

    @Volatile
    var clientCertPem: String? = null
        private set

    @Volatile
    var caCertPem: String? = null
        private set

    // Waehrend des Pairings gesetzt (aus dem QR), bevor der Wert persistiert ist.
    @Volatile
    private var gatewayOverride: String? = null

    // Taugt der Geraeteschluessel fuer mTLS? Einmal gelesen, neu nach Kopplung.
    @Volatile
    private var schluesselTaugt: Boolean? = null

    private val _sessionExpired = MutableStateFlow(false)

    /** Wird true, sobald das Gateway ein gueltiges Token mit 401 abweist. */
    val sessionExpired: StateFlow<Boolean> = _sessionExpired.asStateFlow()

    init {
        scope.launch { settingsStore.jwtToken.collect { token = it } }
        scope.launch { settingsStore.gatewayUrl.collect { storedGatewayUrl = it } }
        scope.launch { settingsStore.caFingerprint.collect { caFingerprint = it } }
        scope.launch { settingsStore.clientCertPem.collect { clientCertPem = it } }
        scope.launch { settingsStore.caCertPem.collect { caCertPem = it } }
    }

    /**
     * Aktive Gateway-Basis-URL: QR-Override (nur waehrend der Kopplung) >
     * persistiert > eingebauter Platzhalter. Mit Zertifikat wird die
     * Klartext-Lane des Tunnels zur mTLS-Lane ([GatewayZiel]), sofern der
     * Schluessel den Handschlag kann (Kopplungen vor 2.0.46 koennen es nicht).
     */
    fun gatewayBaseUrl(): String = gatewayOverride ?: GatewayZiel.datenZiel(
        storedGatewayUrl ?: BuildConfig.GATEWAY_URL,
        hatZertifikat = clientCertPem != null && caCertPem != null && mtlsSchluessel(),
    )

    /** false: gekoppelt, aber der Schluessel kann kein mTLS, neu koppeln hilft. */
    fun mtlsSchluessel(): Boolean =
        schluesselTaugt ?: deviceKeystore.taugtFuerTls().also { schluesselTaugt = it }

    /** Setzt das Gateway aus dem gescannten QR fuer die Dauer des Pairings. */
    fun overrideGateway(url: String?) {
        gatewayOverride = url?.takeIf { it.isNotBlank() }
    }

    /**
     * Uebernimmt den Auth-Zustand nach erfolgreichem Pairing SOFORT - ohne auf
     * die (asynchronen) DataStore-Flows zu warten. Damit traegt der erste
     * Request nach dem Pairing garantiert schon Token/Gateway und laeuft nicht
     * ins Race (leerer Bearer → 401). Die Flow-Collectoren bestaetigen dieselben
     * Werte danach nur noch.
     */
    fun applyPairing(
        gatewayUrl: String?,
        jwt: String,
        clientCert: String,
        caCert: String,
        fingerprint: String?,
    ) {
        token = jwt
        clientCertPem = clientCert
        caCertPem = caCert
        schluesselTaugt = null
        if (!fingerprint.isNullOrBlank()) caFingerprint = fingerprint
        if (!gatewayUrl.isNullOrBlank()) storedGatewayUrl = gatewayUrl
        gatewayOverride = null
        clearUnauthorized()
    }

    fun clearSession() {
        token = null
        clientCertPem = null
        caCertPem = null
        caFingerprint = null
        schluesselTaugt = null
        storedGatewayUrl = null
        gatewayOverride = null
        clearUnauthorized()
    }

    fun reportUnauthorized() {
        _sessionExpired.value = true
    }

    /** Zuruecksetzen nach erfolgreicher Antwort oder erneutem Pairing. */
    fun clearUnauthorized() {
        if (_sessionExpired.value) _sessionExpired.value = false
    }
}
