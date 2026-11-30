package com.ffvpn.client.core

import java.io.InputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.security.SecureRandom
import java.security.cert.X509Certificate
import javax.net.ssl.SNIHostName
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory
import javax.net.ssl.X509TrustManager

/**
 * What a strategy is judged by: a full SOCKS5 CONNECT followed by a TLS
 * handshake to the named host, timed from the first byte to the finished
 * handshake. A filter that blocks by name is exactly what fails here, so a
 * strategy that gets through is the one doing the work.
 *
 * The certificate is not verified on purpose — the question is whether the
 * handshake completes at all, not whether the site is who it says it is.
 */
internal object SocksProbe {
    private val trustAll: SSLSocketFactory by lazy {
        val manager = object : X509TrustManager {
            override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
            override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String) = Unit
            override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String) = Unit
        }
        SSLContext.getInstance("TLS").apply {
            init(null, arrayOf(manager), SecureRandom())
        }.socketFactory
    }

    /** Milliseconds the handshake took, or null when it never finished. */
    fun tlsHandshake(proxyPort: Int, host: String, port: Int, timeoutMs: Int): Long? {
        val startedAt = System.currentTimeMillis()
        return try {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(Prefs.LOOPBACK, proxyPort), HANDSHAKE_TIMEOUT_MS)
                socket.soTimeout = timeoutMs
                val out = socket.getOutputStream()
                val input = socket.getInputStream()

                out.write(byteArrayOf(SOCKS5.toByte(), 1, 0))
                out.flush()
                val greeting = ByteArray(2)
                input.readFully(greeting)
                if (greeting[0] != SOCKS5.toByte() || greeting[1] != 0.toByte()) return null

                val name = host.toByteArray(Charsets.US_ASCII)
                val request = ByteArray(7 + name.size)
                request[0] = SOCKS5.toByte()
                request[1] = CONNECT.toByte()
                request[2] = 0
                request[3] = DOMAIN.toByte()
                request[4] = name.size.toByte()
                name.copyInto(request, 5)
                request[5 + name.size] = ((port shr 8) and 0xFF).toByte()
                request[6 + name.size] = (port and 0xFF).toByte()
                out.write(request)
                out.flush()

                val reply = ByteArray(4)
                input.readFully(reply)
                if (reply[0] != SOCKS5.toByte() || reply[1] != 0.toByte()) return null
                when (reply[3].toInt()) {
                    IPV4 -> input.readFully(ByteArray(4 + 2))
                    IPV6 -> input.readFully(ByteArray(16 + 2))
                    DOMAIN -> {
                        val length = input.read()
                        if (length < 0) return null
                        input.readFully(ByteArray(length + 2))
                    }
                    else -> return null
                }

                val ssl = trustAll.createSocket(socket, host, port, true) as SSLSocket
                ssl.sslParameters = ssl.sslParameters.apply {
                    serverNames = listOf(SNIHostName(host))
                }
                ssl.soTimeout = timeoutMs
                ssl.startHandshake()
                ssl.close()
                System.currentTimeMillis() - startedAt
            }
        } catch (t: Throwable) {
            AppState.log("nulldpi probe $host: ${t.message ?: t.javaClass.simpleName}")
            null
        }
    }

    private fun InputStream.readFully(buffer: ByteArray) {
        var read = 0
        while (read < buffer.size) {
            val count = read(buffer, read, buffer.size - read)
            if (count < 0) throw IllegalStateException("connection closed")
            read += count
        }
    }

    private const val HANDSHAKE_TIMEOUT_MS = 1_500
    private const val SOCKS5 = 5
    private const val CONNECT = 1
    private const val IPV4 = 1
    private const val DOMAIN = 3
    private const val IPV6 = 4
}
