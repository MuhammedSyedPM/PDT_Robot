package com.technowave.trolley_robo.ui.download

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.technowave.trolley_robo.data.local.PreferenceManager
import com.technowave.trolley_robo.data.local.db.ExpectedItemDao
import com.technowave.trolley_robo.data.local.db.ExpectedItemEntity
import com.technowave.trolley_robo.data.remote.ApiService
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import com.technowave.trolley_robo.util.getErrorMessage

sealed class DownloadRackUiState {
    object Idle : DownloadRackUiState()
    object Downloading : DownloadRackUiState()
    data class Success(
        val data: List<ExpectedItemEntity>,
        val downloadTime: String
    ) : DownloadRackUiState()
    data class Error(val message: String) : DownloadRackUiState()
}

@HiltViewModel
class DownloadRackViewModel @Inject constructor(
    private val apiService: ApiService,
    private val preferenceManager: PreferenceManager,
    private val expectedItemDao: ExpectedItemDao
) : ViewModel() {

    private val _uiState = MutableStateFlow<DownloadRackUiState>(DownloadRackUiState.Idle)
    val uiState: StateFlow<DownloadRackUiState> = _uiState.asStateFlow()

    val locationName: StateFlow<String> = preferenceManager.locationName
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

    init {
        viewModelScope.launch {
            expectedItemDao.getAllExpectedItems().collect { items ->
                if (_uiState.value !is DownloadRackUiState.Downloading) {
                    val currentTime = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())
                    _uiState.value = DownloadRackUiState.Success(items, currentTime)
                }
            }
        }
    }

    fun downloadData() {
        viewModelScope.launch {
            _uiState.value = DownloadRackUiState.Downloading
            
            try {
                val baseUrl = preferenceManager.baseUrl.first()
                val customerId = preferenceManager.customerId.first().ifEmpty { "00" }
                val locationIdStr = preferenceManager.locationId.first()
                val locationId = locationIdStr.toIntOrNull() ?: 0

                if (locationId <= 0) {
                    _uiState.value = DownloadRackUiState.Error("Please select a Location in Settings first.")
                    return@launch
                }

                val cleanBase = baseUrl.trimEnd('/')
                val fullUrl = if (cleanBase.endsWith("/api")) {
                    "$cleanBase/LocationTagLinking/GetLocationTagList"
                } else {
                    "$cleanBase/api/LocationTagLinking/GetLocationTagList"
                }

                val response = apiService.getLocationTagList(
                    url = fullUrl,
                    custId = customerId,
                    locationId = locationId
                )
                if (response.isSuccessful && response.body() != null) {
                    val body = response.body()!!
                    if (body.status) {
                        val tagItems = body.dataSet?.data ?: emptyList()
                        val entities = tagItems
                            .filter { !it.locationAreaRFIDTag.isNullOrBlank() }
                            .distinctBy { it.locationAreaRFIDTag }
                            .map {
                                ExpectedItemEntity(
                                    epc = it.locationAreaRFIDTag,
                                    description = it.locationAreaName,
                                    department = it.department
                                )
                            }
                        expectedItemDao.replaceAll(entities)
                        
                        val currentTime = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())
                        _uiState.value = DownloadRackUiState.Success(entities, currentTime)
                    } else {
                        _uiState.value = DownloadRackUiState.Error(body.errorDescription ?: "Failed to download racks")
                    }
                } else {
                    _uiState.value = DownloadRackUiState.Error(response.getErrorMessage())
                }
            } catch (e: Exception) {
                _uiState.value = DownloadRackUiState.Error(e.message ?: "Unknown error")
            }
        }
    }

    fun clearError() {
        viewModelScope.launch {
            // Restore success state if data exists, else Idle
            val items = expectedItemDao.getAllExpectedItems().first()
            if (items.isNotEmpty()) {
                val currentTime = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())
                _uiState.value = DownloadRackUiState.Success(items, currentTime)
            } else {
                _uiState.value = DownloadRackUiState.Idle
            }
        }
    }
}
