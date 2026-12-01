package app.coon.core.connectivity.domain

import app.coon.R

private const val IPV4_OCTETS = 4
private const val OCTET_BITS = 8
private const val OCTET_MASK = 255

enum class ConnectionStatus { UNKNOWN, OFF, DISCONNECTED, CONNECTED }

fun ConnectionStatus.labelResource(): Int? =
    when (this) {
        ConnectionStatus.OFF -> R.string.connectivity_off
        ConnectionStatus.DISCONNECTED -> R.string.connectivity_disconnected
        ConnectionStatus.UNKNOWN, ConnectionStatus.CONNECTED -> null
    }

data class ConnectionState(
    val status: ConnectionStatus,
    val name: String? = null,
    val ipv4: String? = null,
)

data class ConnectivityState(
    val wifi: ConnectionState = ConnectionState(ConnectionStatus.UNKNOWN),
    val bluetooth: ConnectionState = ConnectionState(ConnectionStatus.UNKNOWN),
)

fun wifiState(
    enabled: Boolean,
    connected: Boolean,
    ssid: String?,
    address: Int,
): ConnectionState =
    when {
        !enabled -> ConnectionState(ConnectionStatus.OFF)
        !connected -> ConnectionState(ConnectionStatus.DISCONNECTED)
        else ->
            ConnectionState(
                ConnectionStatus.CONNECTED,
                ssid?.removeSurrounding("\"")?.takeUnless { it.isBlank() || it == "<unknown ssid>" },
                address.takeUnless { it == 0 }?.let { value ->
                    (0 until IPV4_OCTETS).joinToString(".") {
                        ((value ushr (it * OCTET_BITS)) and OCTET_MASK).toString()
                    }
                },
            )
    }

fun bluetoothState(
    enabled: Boolean,
    connected: Boolean,
    name: String?,
): ConnectionState =
    when {
        !enabled -> ConnectionState(ConnectionStatus.OFF)
        !connected -> ConnectionState(ConnectionStatus.DISCONNECTED)
        else -> ConnectionState(ConnectionStatus.CONNECTED, name?.takeUnless { it.isBlank() })
    }
