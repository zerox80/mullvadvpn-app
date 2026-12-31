package net.mullvad.mullvadvpn.lib.repository

import android.content.Context
import arrow.core.Either
import arrow.core.raise.either
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import net.mullvad.mullvadvpn.lib.common.util.prepareVpnSafe
import net.mullvad.mullvadvpn.lib.grpc.ManagementService
import net.mullvad.mullvadvpn.lib.model.ConnectError
import net.mullvad.mullvadvpn.lib.model.DisconnectReason
import net.mullvad.mullvadvpn.lib.model.GeoIpLocation
import net.mullvad.mullvadvpn.lib.model.TunnelState

@Inject
@SingleIn(AppScope::class)
class ConnectionProxy(
    private val context: Context,
    private val managementService: ManagementService,
    translationRepository: RelayLocationTranslationRepository,
) {
    private val _connectionRequests = MutableStateFlow(0L)

    // Counts connect requests that changed the target state, also when the daemon skips or
    // conflates intermediate tunnel states.
    val connectionRequests: StateFlow<Long> = _connectionRequests.asStateFlow()

    val tunnelState =
        combine(managementService.tunnelState, translationRepository.translations) {
            tunnelState,
            locationTranslations ->
            tunnelState.translateLocations(locationTranslations)
        }

    private fun TunnelState.translateLocations(
        locationTranslations: LocationTranslations,
    ): TunnelState {
        val translations = locationTranslations.translations
        return when (this) {
            is TunnelState.Connecting -> copy(location = location?.translate(translations))
            is TunnelState.Disconnected -> copy(location = location?.translate(translations))
            is TunnelState.Connected -> copy(location = location?.translate(translations))
            is TunnelState.Disconnecting,
            is TunnelState.Error -> this
        }
    }

    private fun GeoIpLocation.translate(translations: Map<String, String>): GeoIpLocation =
        copy(
            city = translations[city] ?: city,
            country = translations[country] ?: country,
            entryCity = translations[entryCity] ?: entryCity,
            entryCountry = translations[entryCountry] ?: entryCountry,
        )

    suspend fun connect(): Either<ConnectError, Boolean> = either {
        context.prepareVpnSafe().mapLeft(ConnectError::NotPrepared).bind()
        connectWithoutPermissionCheck().bind()
    }

    suspend fun connectWithoutPermissionCheck(): Either<ConnectError, Boolean> =
        managementService.connect().onRight { changed ->
            if (changed) {
                _connectionRequests.update { it + 1 }
            }
        }

    suspend fun disconnect(disconnectReason: DisconnectReason) =
        managementService.disconnect(disconnectReason)

    suspend fun reconnect(): Either<ConnectError, Boolean> = managementService.reconnect()
}
