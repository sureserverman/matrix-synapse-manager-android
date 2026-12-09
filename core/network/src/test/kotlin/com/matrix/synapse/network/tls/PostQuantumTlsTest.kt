package com.matrix.synapse.network.tls

import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import okhttp3.OkHttpClient
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import javax.net.ssl.SSLParameters
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

/**
 * Named-group apply tests use the host JVM's [SSLParameters], whose
 * [SSLParameters.setNamedGroups]/[SSLParameters.getNamedGroups] APIs need Java 20+.
 * CI's lint-and-unit-tests job therefore runs on JDK 21.
 */
class PostQuantumTlsTest {

    @Test
    fun preferred_groups_are_hybrid_then_classical() {
        assertArrayEquals(
            arrayOf("X25519MLKEM768", "X25519", "P-256"),
            PostQuantumTls.PREFERRED_NAMED_GROUPS,
        )
    }

    @Test
    fun should_configure_only_on_api_37_and_above() {
        assertFalse(PostQuantumTls.shouldConfigureNamedGroups(36))
        assertFalse(PostQuantumTls.shouldConfigureNamedGroups(26))
        assertTrue(PostQuantumTls.shouldConfigureNamedGroups(37))
        assertTrue(PostQuantumTls.shouldConfigureNamedGroups(38))
    }

    @Test
    fun apply_sets_named_groups_on_api_37() {
        val socket = mockk<SSLSocket>(relaxed = true)
        val params = SSLParameters()
        every { socket.sslParameters } returns params

        PostQuantumTls.applyPreferredNamedGroups(socket, sdkInt = 37)

        val captured = slot<SSLParameters>()
        verify(exactly = 1) { socket.sslParameters = capture(captured) }
        assertArrayEquals(
            PostQuantumTls.PREFERRED_NAMED_GROUPS,
            captured.captured.namedGroups,
        )
    }

    @Test
    fun apply_is_noop_below_api_37() {
        val socket = mockk<SSLSocket>(relaxed = true)

        PostQuantumTls.applyPreferredNamedGroups(socket, sdkInt = 36)

        verify(exactly = 0) { socket.sslParameters }
        verify(exactly = 0) { socket.sslParameters = any() }
    }

    @Test
    fun socket_factory_applies_groups_when_sdk_is_37() {
        val delegate = mockk<SSLSocketFactory>()
        val rawSocket = mockk<SSLSocket>(relaxed = true)
        val params = SSLParameters()
        every { rawSocket.sslParameters } returns params
        every { delegate.createSocket() } returns rawSocket
        every { delegate.defaultCipherSuites } returns emptyArray()
        every { delegate.supportedCipherSuites } returns emptyArray()

        val factory = NamedGroupsSslSocketFactory(delegate) { 37 }
        factory.createSocket()

        val captured = slot<SSLParameters>()
        verify { rawSocket.sslParameters = capture(captured) }
        assertArrayEquals(
            PostQuantumTls.PREFERRED_NAMED_GROUPS,
            captured.captured.namedGroups,
        )
    }

    @Test
    fun socket_factory_leaves_socket_alone_below_api_37() {
        val delegate = mockk<SSLSocketFactory>()
        val rawSocket = mockk<SSLSocket>(relaxed = true)
        every { delegate.createSocket() } returns rawSocket
        every { delegate.defaultCipherSuites } returns emptyArray()
        every { delegate.supportedCipherSuites } returns emptyArray()

        val factory = NamedGroupsSslSocketFactory(delegate) { 36 }
        factory.createSocket()

        verify(exactly = 0) { rawSocket.sslParameters }
        verify(exactly = 0) { rawSocket.sslParameters = any() }
    }

    @Test
    fun okhttp_builder_installs_custom_factory_only_on_api_37() {
        val below = OkHttpClient.Builder()
        val belowResult = below.preferPostQuantumTls(sdkInt = 36)
        assertSame(below, belowResult)
        // Default OkHttp client still uses the platform factory; we did not replace it.
        val defaultFactory = OkHttpClient().sslSocketFactory
        assertSame(defaultFactory.javaClass, belowResult.build().sslSocketFactory.javaClass)

        val above = OkHttpClient.Builder().preferPostQuantumTls(sdkInt = 37).build()
        assertTrue(above.sslSocketFactory is NamedGroupsSslSocketFactory)
        assertNotSame(defaultFactory, above.sslSocketFactory)
    }
}
