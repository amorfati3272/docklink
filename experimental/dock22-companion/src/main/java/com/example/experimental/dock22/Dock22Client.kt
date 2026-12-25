package com.example.experimental.dock22

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import kotlinx.coroutines.*
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.InetAddress
import java.net.Proxy
import java.security.KeyStore
import java.security.MessageDigest
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.net.ssl.SSLContext
import javax.net.ssl.X509TrustManager

private const val PORT = 38766
private const val KEY = "dock22.companion.v1"

private fun isPrivate(ip: String): Boolean {
    val parts = ip.split('.')
    if (parts.size != 4 || parts.any { it.toIntOrNull() !in 0..255 || it.toInt().toString() != it }) return false
    val (a,b) = parts.map(String::toInt)
    return a == 10 || a == 192 && b == 168 || a == 172 && b in 16..31 || a == 100 && b in 64..127
}

private fun JSONObject.hosts(): List<String> {
    val items = getJSONArray("hosts")
    require(items.length() in 1..4)
    return List(items.length()) { items.getString(it).also { ip -> require(isPrivate(ip)) } }.distinct()
}

class Pc(val name: String, val pin: String, val hosts: List<String>, internal val token: String)
data class Endpoint(val id: String, val name: String, val scheme: String, val host: String,
                    val port: Int, val state: String)
data class Report(val pc: Pc, val ip: String, val metrics: JSONObject, val services: List<Endpoint>)

class PcStore(context: Context) {
    private val file = AtomicFile(File(context.noBackupFilesDir, "dock22.bin"))

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(KEY,null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance("AES","AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder(KEY, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        }.generateKey()
    }

    @Synchronized fun save(pc: Pc) {
        val json = JSONObject().put("name",pc.name).put("pin",pc.pin)
            .put("hosts",JSONArray(pc.hosts)).put("token",pc.token)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE,key())
        val data = cipher.iv + cipher.doFinal(json.toString().toByteArray())
        val stream = file.startWrite()
        try { stream.write(data); file.finishWrite(stream) }
        catch (e: Exception) { file.failWrite(stream); throw e }
    }

    @Synchronized fun load(): Pc? {
        if (!file.baseFile.exists()) return null
        val data = file.readFully()
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,data,0,12))
        val j = JSONObject(String(cipher.doFinal(data,12,data.size-12),Charsets.UTF_8))
        return Pc(j.getString("name"),j.getString("pin"),j.hosts(),j.getString("token"))
    }

    @Synchronized fun forget() = file.delete()
}

private fun http(ip: String, pin: String): OkHttpClient {
    require(isPrivate(ip) && pin.matches(Regex("[a-f0-9]{64}")))
    val expected = pin.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
    val trust = object : X509TrustManager {
        override fun getAcceptedIssuers() = emptyArray<X509Certificate>()
        override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String) {
            throw CertificateException()
        }
        override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String) {
            val leaf = chain.firstOrNull() ?: throw CertificateException()
            leaf.checkValidity()
            val actual = MessageDigest.getInstance("SHA-256").digest(leaf.encoded)
            if (!MessageDigest.isEqual(expected,actual)) throw CertificateException("PC identity mismatch")
        }
    }
    val tls = SSLContext.getInstance("TLS").apply { init(null,arrayOf(trust),null) }
    return OkHttpClient.Builder().proxy(Proxy.NO_PROXY).dns(object : Dns {
        override fun lookup(hostname: String): List<InetAddress> {
            require(hostname == "dock22.invalid")
            return listOf(InetAddress.getByName(ip))
        }
    }).sslSocketFactory(tls.socketFactory,trust).followRedirects(false).followSslRedirects(false)
        .retryOnConnectionFailure(false).connectTimeout(3,TimeUnit.SECONDS)
        .readTimeout(5,TimeUnit.SECONDS).build()
}

private class Rejected : IllegalStateException("Access denied. Check approval or pair again.")

class Dock22Client(context: Context) {
    private val app = context.applicationContext
    private var last: String? = null
    private var cached: Triple<String,String,OkHttpClient>? = null

    private fun request(ip: String, pin: String, code: String?, token: String?): JSONObject {
        val client = cached?.takeIf { it.first == ip && it.second == pin }?.third
            ?: http(ip,pin).also { cached = Triple(ip,pin,it) }
        val req = Request.Builder()
        val path = if (code != null) {
            val json = JSONObject().put("code",code).put("name",Build.MODEL)
            req.post(json.toString().toRequestBody("application/json".toMediaType()))
            "pair"
        } else {
            req.header("Authorization","Bearer "+requireNotNull(token))
            "status"
        }
        val transport = if (code == null) client else client.newBuilder().readTimeout(125,TimeUnit.SECONDS).build()
        transport.newCall(req.url("https://dock22.invalid:38766/v1/"+path).build()).execute().use {
            if (it.code == 401 || it.code == 403) throw Rejected()
            if (!it.isSuccessful) throw IOException("HTTP "+it.code)
            return JSONObject(requireNotNull(it.body).string())
        }
    }

    suspend fun pair(raw: String): Pc = withContext(Dispatchers.IO) {
        val qr = JSONObject(raw)
        require(qr.getInt("v") == 1)
        val code = qr.getString("code")
        require(code.matches(Regex("[A-Za-z0-9_-]{43}")))
        val pin = qr.getString("pin")
        val hosts = qr.hosts()
        for (ip in hosts) {
            ensureActive()
            try {
                val reply = request(ip,pin,code,null)
                last = ip
                return@withContext Pc(reply.getString("name"),pin,hosts,reply.getString("token"))
            } catch (_: IOException) { /* Try only other addresses in this QR. */ }
        }
        throw IOException("No approved connection. Check network, PC approval and TCP 38766.")
    }

    suspend fun status(pc: Pc): Report = withContext(Dispatchers.IO) {
        suspend fun fetch(ip: String): Report? {
            currentCoroutineContext().ensureActive()
            val data = try { request(ip,pc.pin,null,pc.token) } catch (_: IOException) { return null }
            require(data.getInt("v") == 1)
            last = ip
            val next = Pc(data.getString("name"),pc.pin,data.hosts(),pc.token)
            val services = data.getJSONArray("services")
            return Report(next,ip,data.getJSONObject("metrics"),List(services.length()) { index ->
                val item = services.getJSONObject(index)
                val port = item.getInt("port")
                require(port in 1..65535)
                Endpoint(item.getString("id"),item.getString("name"),item.getString("scheme"),
                    ip,port,item.getString("state"))
            })
        }
        for (ip in (listOfNotNull(last?.takeIf { it in pc.hosts }) + pc.hosts).distinct()) {
            fetch(ip)?.let { return@withContext it }
        }
        discover(pc.pin)?.let { fetch(it) } ?: throw IOException("PC unreachable. Check VPN, firewall or selected network.")
    }

    @Suppress("DEPRECATION")
    private suspend fun discover(pin: String): String? {
        val nsd = app.getSystemService(NsdManager::class.java) ?: return null
        val result = CompletableDeferred<String?>()
        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(type: String) {}
            override fun onDiscoveryStopped(type: String) {}
            override fun onStartDiscoveryFailed(type: String, error: Int) { result.complete(null) }
            override fun onStopDiscoveryFailed(type: String, error: Int) {}
            override fun onServiceLost(info: NsdServiceInfo) {}
            override fun onServiceFound(info: NsdServiceInfo) {
                if (info.serviceName != "dock22-"+pin.take(12) || result.isCompleted) return
                runCatching { nsd.resolveService(info,object : NsdManager.ResolveListener {
                    override fun onResolveFailed(info: NsdServiceInfo,error: Int) { result.complete(null) }
                    override fun onServiceResolved(info: NsdServiceInfo) {
                        result.complete(info.host?.hostAddress?.takeIf { info.port == PORT && isPrivate(it) })
                    }
                }) }
            }
        }
        try {
            nsd.discoverServices("_dock22._tcp.",NsdManager.PROTOCOL_DNS_SD,listener)
            return withTimeoutOrNull(3500) { result.await() }
        } catch (_: SecurityException) { return null }
        finally { runCatching { nsd.stopServiceDiscovery(listener) } }
    }
}
