package com.technowave.trolley_robo.data.repository

import com.technowave.trolley_robo.data.local.PreferenceManager
import com.technowave.trolley_robo.data.model.LocationItem
import com.technowave.trolley_robo.data.model.LoginRequest
import com.technowave.trolley_robo.data.model.LoginResponse
import com.technowave.trolley_robo.data.model.StockBotDevice
import com.technowave.trolley_robo.data.remote.ApiService
import com.technowave.trolley_robo.data.remote.AuthInterceptor
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton
import com.technowave.trolley_robo.util.getErrorMessage

@Singleton
class AuthRepository @Inject constructor(
    private val apiService: ApiService,
    private val preferenceManager: PreferenceManager,
    private val authInterceptor: AuthInterceptor
) {
    private fun buildUrl(baseUrl: String, endpoint: String): String {
        val cleanBase = baseUrl.trimEnd('/')
        val cleanEndpoint = endpoint.trimStart('/')
        return if (cleanBase.endsWith("/api")) {
            "$cleanBase/$cleanEndpoint"
        } else {
            "$cleanBase/api/$cleanEndpoint"
        }
    }

    suspend fun login(request: LoginRequest): Result<LoginResponse> {
        return try {
            val baseUrl = preferenceManager.baseUrl.first()
            val fullUrl = buildUrl(baseUrl, "Auth/login")
            
            val response = apiService.login(fullUrl, request)
            if (response.isSuccessful && response.body() != null) {
                val body = response.body()!!
                if (body.status == false) {
                    Result.failure(Exception(body.errorDescription ?: "Login failed"))
                } else {
                    body.token?.let { token ->
                        authInterceptor.setToken(token)
                        preferenceManager.saveAuthToken(token)
                    }
                    val loggedInUserId = body.userID ?: request.userID
                    if (loggedInUserId.isNotEmpty()) {
                        preferenceManager.saveUserId(loggedInUserId)
                    }
                    // Store scheduler ID for later use in upload
                    body.maxSchedulerID?.let {
                        preferenceManager.saveSchedulerId(it.toString())
                    }
                    Result.success(body)
                }
            } else {
                Result.failure(Exception(response.getErrorMessage()))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getLocations(): Result<List<LocationItem>> {
        return try {
            val baseUrl = preferenceManager.baseUrl.first()
            val custId = preferenceManager.customerId.first().ifEmpty { "00" }
            val userId = preferenceManager.userId.first().ifEmpty { "admin" }
            val fullUrl = buildUrl(baseUrl, "Location/GetLocationsListLoc")
            val response = apiService.getLocationsList(
                url = fullUrl,
                flag = true,
                custId = custId,
                userId = userId
            )
            if (response.isSuccessful && response.body() != null) {
                val body = response.body()!!
                if (body.status) {
                    Result.success(body.dataSet?.data ?: emptyList())
                } else {
                    Result.failure(Exception(body.errorDescription ?: "Failed to fetch locations"))
                }
            } else {
                Result.failure(Exception(response.getErrorMessage()))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getStockBotDevices(locationId: Int): Result<List<StockBotDevice>> {
        return try {
            val baseUrl = preferenceManager.baseUrl.first()
            val custId = preferenceManager.customerId.first().ifEmpty { "00" }
            val fullUrl = buildUrl(baseUrl, "StockBotDevice/GetStockBotDeviceList")
            val response = apiService.getStockBotDeviceList(
                url = fullUrl,
                custId = custId,
                locationId = locationId
            )
            if (response.isSuccessful && response.body() != null) {
                val body = response.body()!!
                if (body.status) {
                    Result.success(body.dataSet?.data ?: emptyList())
                } else {
                    Result.failure(Exception(body.errorDescription ?: "Failed to fetch devices"))
                }
            } else {
                Result.failure(Exception(response.getErrorMessage()))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getDevices(): Result<com.technowave.trolley_robo.data.model.DeviceListResponse> {
        return try {
            val baseUrl = preferenceManager.baseUrl.first()
            val fullUrl = buildUrl(baseUrl, "Device/GetDeviceList")
            val response = apiService.getDeviceList(fullUrl)
            if (response.isSuccessful && response.body() != null) {
                Result.success(response.body()!!)
            } else {
                Result.failure(Exception(response.getErrorMessage()))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun saveLocation(id: String, name: String) {
        preferenceManager.saveLocation(id, name)
    }

    suspend fun clearDevice() {
        preferenceManager.clearDevice()
    }

    fun getLocationId() = preferenceManager.locationId
    fun getLocationName() = preferenceManager.locationName
    fun getUserId() = preferenceManager.userId

    suspend fun saveDevice(id: String, name: String) {
        preferenceManager.saveDevice(id, name)
    }

    fun getDeviceId() = preferenceManager.deviceId
    fun getDeviceName() = preferenceManager.deviceName

    suspend fun saveBaseUrl(url: String) {
        preferenceManager.saveBaseUrl(url)
    }

    fun getBaseUrl() = preferenceManager.baseUrl

    suspend fun saveCustomerId(customerId: String) {
        preferenceManager.saveCustomerId(customerId)
    }

    fun getCustomerId() = preferenceManager.customerId

    suspend fun saveEpcFilter(filter: String) {
        preferenceManager.saveEpcFilter(filter)
    }

    fun getEpcFilter() = preferenceManager.epcFilter
}
