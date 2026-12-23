package com.rosslibrary.catalog

import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Dispatcher
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

/** Richieste in sola lettura, annullabili. Ogni errore è una [IOException]. */
class Http(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .callTimeout(30, TimeUnit.SECONDS)
        // Una foto con molti libri fa molte ricerche: al massimo quattro insieme per servizio.
        .dispatcher(Dispatcher().apply { maxRequestsPerHost = 4 })
        .build(),
) {
    suspend fun get(url: HttpUrl): String = bytes(url).decodeToString()

    suspend fun bytes(url: HttpUrl): ByteArray = suspendCancellableCoroutine { cont ->
        val call = client.newCall(Request.Builder().url(url).header("User-Agent", "RossLibrary").build())
        cont.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (cont.isActive) cont.resumeWithException(e)
            }

            override fun onResponse(call: Call, response: Response) {
                val result = runCatching {
                    response.use {
                        if (!it.isSuccessful) throw IOException("HTTP ${it.code} from ${url.host}")
                        it.body.bytes()
                    }
                }
                if (cont.isActive) result.fold({ cont.resume(it) }, { cont.resumeWithException(it) })
            }
        })
    }
}
