package com.kabifff.astravoice.features

/** UI-ready state model; must be wired to real microphone and network lifecycle before display. */
data class PrivacyState(
    val microphoneActive: Boolean = false,
    val processingOnDevice: Boolean = false,
    val providerRequestInFlight: String? = null,
    val incognito: Boolean = true,
    val offlineOnly: Boolean = false
)
