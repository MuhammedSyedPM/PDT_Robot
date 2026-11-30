package com.technowave.trolley_robo.ui.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.technowave.trolley_robo.data.model.LocationItem
import com.technowave.trolley_robo.data.model.LoginRequest
import com.technowave.trolley_robo.data.model.LoginResponse
import com.technowave.trolley_robo.data.model.StockBotDevice
import com.technowave.trolley_robo.data.repository.AuthRepository
import com.technowave.trolley_robo.domain.repository.RfidRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class LoginViewModel @Inject constructor(
    private val repository: AuthRepository,
    private val rfidRepository: RfidRepository
) : ViewModel() {
    
    private val _hardwareType = MutableStateFlow(rfidRepository.getCurrentType())
    val hardwareType: StateFlow<String> = _hardwareType.asStateFlow()

    private val _username = MutableStateFlow("admin")
    val username: StateFlow<String> = _username.asStateFlow()

    private val _password = MutableStateFlow("admin")
    val password: StateFlow<String> = _password.asStateFlow()

    private val _baseUrl = MutableStateFlow("")
    val baseUrl: StateFlow<String> = _baseUrl.asStateFlow()

    private val _customerId = MutableStateFlow("00")
    val customerId: StateFlow<String> = _customerId.asStateFlow()

    private val _locations = MutableStateFlow<List<LocationItem>>(emptyList())
    val locations: StateFlow<List<LocationItem>> = _locations.asStateFlow()

    private val _selectedLocationName = MutableStateFlow("Select Location")
    val selectedLocationName: StateFlow<String> = _selectedLocationName.asStateFlow()

    private val _selectedLocationId = MutableStateFlow("")
    val selectedLocationId: StateFlow<String> = _selectedLocationId.asStateFlow()

    private val _stockBotDevices = MutableStateFlow<List<StockBotDevice>>(emptyList())
    val stockBotDevices: StateFlow<List<StockBotDevice>> = _stockBotDevices.asStateFlow()

    private val _devices = MutableStateFlow<List<com.technowave.trolley_robo.data.model.Device>>(emptyList())
    val devices: StateFlow<List<com.technowave.trolley_robo.data.model.Device>> = _devices.asStateFlow()

    private val _selectedDeviceName = MutableStateFlow("Select Device")
    val selectedDeviceName: StateFlow<String> = _selectedDeviceName.asStateFlow()

    private val _selectedDeviceId = MutableStateFlow("")
    val selectedDeviceId: StateFlow<String> = _selectedDeviceId.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _isLoadingLocations = MutableStateFlow(false)
    val isLoadingLocations: StateFlow<Boolean> = _isLoadingLocations.asStateFlow()

    private val _isLoadingDevices = MutableStateFlow(false)
    val isLoadingDevices: StateFlow<Boolean> = _isLoadingDevices.asStateFlow()

    private val _loginResult = MutableStateFlow<Result<LoginResponse>?>(null)
    val loginResult: StateFlow<Result<LoginResponse>?> = _loginResult.asStateFlow()

    private val _epcFilter = MutableStateFlow("")
    val epcFilter: StateFlow<String> = _epcFilter.asStateFlow()

    init {
        viewModelScope.launch {
            repository.getBaseUrl().collectLatest {
                _baseUrl.value = it
            }
        }
        viewModelScope.launch {
            repository.getCustomerId().collectLatest {
                _customerId.value = it
            }
        }
        viewModelScope.launch {
            repository.getLocationName().collectLatest {
                if (it.isNotEmpty()) _selectedLocationName.value = it
            }
        }
        viewModelScope.launch {
            repository.getLocationId().collectLatest {
                _selectedLocationId.value = it
            }
        }
        viewModelScope.launch {
            repository.getDeviceName().collectLatest {
                _selectedDeviceName.value = if (it.isNotEmpty()) it else "Select Device"
            }
        }
        viewModelScope.launch {
            repository.getDeviceId().collectLatest {
                _selectedDeviceId.value = it
            }
        }
        viewModelScope.launch {
            repository.getEpcFilter().collectLatest {
                _epcFilter.value = it
            }
        }
    }

    fun saveEpcFilter(filter: String) {
        viewModelScope.launch {
            repository.saveEpcFilter(filter)
        }
    }

    fun onUsernameChange(value: String) {
        _username.value = value
    }

    fun onPasswordChange(value: String) {
        _password.value = value
    }

    fun onBaseUrlChange(value: String) {
        _baseUrl.value = value
    }

    fun onCustomerIdChange(value: String) {
        _customerId.value = value
    }

    fun saveBaseUrl() {
        viewModelScope.launch {
            repository.saveBaseUrl(_baseUrl.value)
            repository.saveCustomerId(_customerId.value.ifEmpty { "00" })
        }
    }

    fun fetchLocations() {
        viewModelScope.launch {
            _isLoadingLocations.value = true
            val result = repository.getLocations()
            result.onSuccess { list ->
                _locations.value = list
                val currentLocId = _selectedLocationId.value.toIntOrNull()
                if (currentLocId != null && currentLocId > 0) {
                    fetchDevicesForLocation(currentLocId)
                }
            }.onFailure {
                // Handle location fetch error if needed
            }
            _isLoadingLocations.value = false
        }
    }

    fun fetchDevicesForLocation(locationId: Int) {
        viewModelScope.launch {
            _isLoadingDevices.value = true
            val result = repository.getStockBotDevices(locationId)
            result.onSuccess { list ->
                _stockBotDevices.value = list
            }.onFailure {
                _stockBotDevices.value = emptyList()
            }
            _isLoadingDevices.value = false
        }
    }

    fun onLocationSelect(location: LocationItem) {
        _selectedLocationName.value = location.locName
        _selectedLocationId.value = location.id.toString()
        _selectedDeviceName.value = "Select Device"
        _selectedDeviceId.value = ""
        _stockBotDevices.value = emptyList()

        viewModelScope.launch {
            repository.saveLocation(location.id.toString(), location.locName)
            repository.clearDevice()
            fetchDevicesForLocation(location.id)
        }
    }

    fun onStockBotDeviceSelect(device: StockBotDevice) {
        _selectedDeviceName.value = device.stockbotDeviceName
        _selectedDeviceId.value = device.id.toString()
        viewModelScope.launch {
            repository.saveDevice(device.id.toString(), device.stockbotDeviceName)
        }
    }

    fun fetchDevices() {
        viewModelScope.launch {
            _isLoading.value = true
            val result = repository.getDevices()
            result.onSuccess {
                _devices.value = it.dataSet.data
            }.onFailure {
                // Handle error if needed
            }
            _isLoading.value = false
        }
    }

    fun onDeviceSelect(device: com.technowave.trolley_robo.data.model.Device) {
        _selectedDeviceName.value = device.deviceName
        _selectedDeviceId.value = device.id.toString()
        viewModelScope.launch {
            repository.saveDevice(device.id.toString(), device.deviceName)
        }
    }

    fun onHardwareTypeSelect(type: String) {
        _hardwareType.value = type
        rfidRepository.switchHardware(type)
    }

    fun login() {
        viewModelScope.launch {
            _isLoading.value = true
            val request = LoginRequest(
                custID = _customerId.value.ifEmpty { "00" },
                userID = _username.value,
                password = _password.value,
                regToken = "string",
                deviceMACID = "string",
                locationID = 0
            )
            android.util.Log.d("login_msd", "Login Request: $request")
            val result = repository.login(request)
            android.util.Log.d("login_msd", "Login Response: $result")
            _loginResult.value = result
            _isLoading.value = false
        }
    }
    
    fun resetLoginResult() {
        _loginResult.value = null
    }
}
