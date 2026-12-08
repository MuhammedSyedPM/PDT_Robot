package com.technowave.trolley_robo.data.remote

import com.technowave.trolley_robo.data.local.PreferenceManager
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.Response
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthInterceptor @Inject constructor(
    private val preferenceManager: PreferenceManager
) : Interceptor {

    @Volatile
    private var cachedToken: String? = null

    fun setToken(token: String?) {
        cachedToken = token
    }

    override fun intercept(chain: Interceptor.Chain): Response {
        val originalRequest = chain.request()

        // If request already provides its own Authorization header, keep it
        if (originalRequest.header("Authorization") != null) {
            return chain.proceed(originalRequest)
        }

        // Use in-memory cached token or fallback to saved token in PreferenceManager
        val token = cachedToken ?: runBlocking {
            try {
                preferenceManager.authToken.first().takeIf { it.isNotEmpty() }
            } catch (e: Exception) {
                null
            }
        }

        return if (!token.isNullOrEmpty()) {
            val authenticatedRequest = originalRequest.newBuilder()
                .header("Authorization", "Bearer $token")
                .build()
            chain.proceed(authenticatedRequest)
        } else {
            chain.proceed(originalRequest)
        }
    }
}
