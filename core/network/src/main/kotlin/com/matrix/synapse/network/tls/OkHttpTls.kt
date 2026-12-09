package com.matrix.synapse.network.tls

import android.os.Build
import okhttp3.OkHttpClient
import java.security.KeyStore
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManagerFactory
import javax.net.ssl.X509TrustManager

/**
 * Wires [NamedGroupsSslSocketFactory] into OkHttp when the runtime API level supports
 * [javax.net.ssl.SSLParameters.setNamedGroups]. Below API 37 the builder is returned
 * unchanged so the platform TLS defaults stay intact.
 */
internal fun OkHttpClient.Builder.preferPostQuantumTls(
    sdkInt: Int = Build.VERSION.SDK_INT,
): OkHttpClient.Builder {
    if (!PostQuantumTls.shouldConfigureNamedGroups(sdkInt)) {
        return this
    }
    val trustManager = systemDefaultTrustManager()
    val sslContext = SSLContext.getInstance("TLS").apply {
        init(null, arrayOf(trustManager), null)
    }
    val socketFactory = NamedGroupsSslSocketFactory(
        delegate = sslContext.socketFactory,
        sdkIntProvider = { sdkInt },
    )
    return sslSocketFactory(socketFactory, trustManager)
}

private fun systemDefaultTrustManager(): X509TrustManager {
    val factory = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm())
    factory.init(null as KeyStore?)
    val managers = factory.trustManagers
    require(managers.size == 1 && managers[0] is X509TrustManager) {
        "Unexpected default trust managers: ${managers.contentToString()}"
    }
    return managers[0] as X509TrustManager
}
