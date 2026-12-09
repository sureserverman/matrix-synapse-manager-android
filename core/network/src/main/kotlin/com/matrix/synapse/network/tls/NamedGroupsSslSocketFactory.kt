package com.matrix.synapse.network.tls

import android.os.Build
import java.net.InetAddress
import java.net.Socket
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

/**
 * Delegating [SSLSocketFactory] that applies [PostQuantumTls] named groups to every
 * created [SSLSocket] when the device API level is [PostQuantumTls.MIN_SDK_INT] or higher.
 *
 * OkHttp 4.12 has no named-groups API of its own; wrapping the platform factory is the
 * supported per-client hook (via [okhttp3.OkHttpClient.Builder.sslSocketFactory]).
 *
 * [sdkIntProvider] is injectable so unit tests can exercise both API branches without
 * depending on [Build.VERSION.SDK_INT] on the JVM.
 */
internal class NamedGroupsSslSocketFactory(
    private val delegate: SSLSocketFactory,
    private val sdkIntProvider: () -> Int = { Build.VERSION.SDK_INT },
) : SSLSocketFactory() {

    override fun getDefaultCipherSuites(): Array<String> = delegate.defaultCipherSuites

    override fun getSupportedCipherSuites(): Array<String> = delegate.supportedCipherSuites

    override fun createSocket(): Socket =
        configure(delegate.createSocket())

    override fun createSocket(host: String?, port: Int): Socket =
        configure(delegate.createSocket(host, port))

    override fun createSocket(
        host: String?,
        port: Int,
        localHost: InetAddress?,
        localPort: Int,
    ): Socket = configure(delegate.createSocket(host, port, localHost, localPort))

    override fun createSocket(host: InetAddress?, port: Int): Socket =
        configure(delegate.createSocket(host, port))

    override fun createSocket(
        address: InetAddress?,
        port: Int,
        localAddress: InetAddress?,
        localPort: Int,
    ): Socket = configure(delegate.createSocket(address, port, localAddress, localPort))

    override fun createSocket(
        s: Socket?,
        host: String?,
        port: Int,
        autoClose: Boolean,
    ): Socket = configure(delegate.createSocket(s, host, port, autoClose))

    private fun configure(socket: Socket): Socket {
        if (socket is SSLSocket) {
            PostQuantumTls.applyPreferredNamedGroups(socket, sdkIntProvider())
        }
        return socket
    }
}
