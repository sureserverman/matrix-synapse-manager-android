package com.matrix.synapse.network.tls

import android.os.Build
import javax.net.ssl.SSLSocket

/**
 * Opt-in hybrid post-quantum TLS key-exchange groups for Android API 37+.
 *
 * Platform Conscrypt does not yet send [X25519MLKEM768] by default on all devices
 * (Google issue 543499043). On API 37+, [javax.net.ssl.SSLParameters.setNamedGroups]
 * is available; we prefer the hybrid group first and keep classical fallbacks.
 * Below API 37 this is a no-op so behaviour matches today's platform defaults.
 */
object PostQuantumTls {

    /** First API level that exposes [javax.net.ssl.SSLParameters.setNamedGroups]. */
    const val MIN_SDK_INT: Int = 37

    /**
     * Prioritized named groups: hybrid PQ first, then classical X25519 and P-256.
     * Never pass an empty array — that disables group negotiation and breaks TLS 1.3.
     */
    val PREFERRED_NAMED_GROUPS: Array<String> = arrayOf(
        "X25519MLKEM768",
        "X25519",
        "P-256",
    )

    fun shouldConfigureNamedGroups(sdkInt: Int = Build.VERSION.SDK_INT): Boolean =
        sdkInt >= MIN_SDK_INT

    /**
     * Applies [PREFERRED_NAMED_GROUPS] when [sdkInt] is API 37+.
     * Silently leaves the socket unchanged on older API levels.
     */
    fun applyPreferredNamedGroups(
        socket: SSLSocket,
        sdkInt: Int = Build.VERSION.SDK_INT,
    ) {
        if (!shouldConfigureNamedGroups(sdkInt)) return
        val params = socket.sslParameters
        params.namedGroups = PREFERRED_NAMED_GROUPS.copyOf()
        socket.sslParameters = params
    }
}
