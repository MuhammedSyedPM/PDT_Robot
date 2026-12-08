package com.technowave.trolley_robo.presentation.rfid

import android.app.Activity
import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.technowave.trolley_robo.BuildConfig
import com.technowave.trolley_robo.domain.model.BarcodeEvent
import com.technowave.trolley_robo.domain.model.ReaderStatus
import com.technowave.trolley_robo.domain.model.TagReadEvent
import com.technowave.trolley_robo.domain.model.TracedTagInfo
import com.technowave.trolley_robo.domain.repository.RfidRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import com.technowave.trolley_robo.domain.model.DepartmentProgress
import com.technowave.trolley_robo.domain.model.ProductProgress
import kotlinx.coroutines.flow.combine
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.first
import javax.inject.Inject

import com.technowave.trolley_robo.data.repository.SyncRepository
import com.technowave.trolley_robo.data.model.StockTakeResponse
import com.technowave.trolley_robo.data.local.PreferenceManager
import com.technowave.trolley_robo.util.Beeper

data class UploadProgress(
    val uploaded: Int = 0,
    val total: Int = 0
) {
    val percent: Int
        get() = if (total > 0) ((uploaded * 100L) / total).toInt().coerceIn(0, 100) else 0

    val fraction: Float
        get() = if (total > 0) (uploaded.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
}

@HiltViewModel
class RfidViewModel @Inject constructor(
    private val rfidRepository: RfidRepository,
    private val impinjRepo: com.technowave.trolley_robo.data.repository.ImpinjRfidRepositoryImpl,
    private val scannedTagDao: com.technowave.trolley_robo.data.local.db.ScannedTagDao,
    private val expectedItemDao: com.technowave.trolley_robo.data.local.db.ExpectedItemDao,
    private val syncRepository: SyncRepository,
    private val preferenceManager: PreferenceManager,
    private val beeper: Beeper
) : ViewModel() {

    private val _isUploading = MutableStateFlow(false)
    val isUploading: StateFlow<Boolean> = _isUploading.asStateFlow()

    private val _uploadProgress = MutableStateFlow(UploadProgress())
    val uploadProgress: StateFlow<UploadProgress> = _uploadProgress.asStateFlow()

    private val saveStateLock = Any()
    private var activeSaveCount = 0
    private val _isSavingTags = MutableStateFlow(false)
    val isSavingTags: StateFlow<Boolean> = _isSavingTags.asStateFlow()

    private val _isClearing = MutableStateFlow(false)
    val isClearing: StateFlow<Boolean> = _isClearing.asStateFlow()

    private val _uploadResult = MutableStateFlow<Result<StockTakeResponse>?>(null)
    val uploadResult: StateFlow<Result<StockTakeResponse>?> = _uploadResult.asStateFlow()

    val readerStatus: StateFlow<ReaderStatus> = rfidRepository.readerStatus
    val scannerSpec: StateFlow<String> = MutableStateFlow(rfidRepository.getSavedScannerSpec()).asStateFlow()

    private val sessionTagLock = Any()
    private val sessionTagsMap = LinkedHashMap<String, TagReadEvent>()
    private val tagFlushSignal = Channel<Unit>(Channel.CONFLATED)

    private val _tagReads = MutableStateFlow<List<TagReadEvent>>(emptyList())
    val tagReads: StateFlow<List<TagReadEvent>> = _tagReads.asStateFlow()

    private val _sessionScannedEpcs = MutableStateFlow<Set<String>>(emptySet())

    private val _barcodeScans = MutableStateFlow<List<BarcodeEvent>>(emptyList())
    val barcodeScans: StateFlow<List<BarcodeEvent>> = _barcodeScans.asStateFlow()

    val totalScannedCount: StateFlow<Int> = scannedTagDao.getTagCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val existingTagEpcs: StateFlow<Set<String>> = scannedTagDao.getAllTags()
        .map { tags -> tags.mapTo(HashSet(tags.size)) { it.epc } }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val configuredDeviceName: StateFlow<String> = preferenceManager.deviceName
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "Select Device")

    val newSessionTagsCount: StateFlow<Int> = combine(
        existingTagEpcs,
        _sessionScannedEpcs
    ) { existing, sessionEpcs ->
        var count = 0
        for (epc in sessionEpcs) {
            if (epc !in existing) count++
        }
        count
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    private val groupedExpectedItems = expectedItemDao.getAllExpectedItems()
        .map { allItems ->
            allItems.groupBy { it.department }.map { (dept, itemsInDept) ->
                val productEpcs = itemsInDept.groupBy { it.description }.map { (desc, items) ->
                    desc to items.map { it.epc }
                }
                dept to productEpcs
            }
        }
        .flowOn(Dispatchers.Default)

    val departmentProgress: StateFlow<List<DepartmentProgress>> = combine(
        existingTagEpcs,
        _sessionScannedEpcs,
        groupedExpectedItems
    ) { existing, sessionEpcs, grouped ->
        grouped.map { (dept, productEpcs) ->
            val products = productEpcs.map { (desc, epcs) ->
                val expectedCount = epcs.size
                var scannedCount = 0
                for (epc in epcs) {
                    if (epc in existing || epc in sessionEpcs) {
                        scannedCount++
                    }
                }
                ProductProgress(desc, expectedCount, scannedCount)
            }

            DepartmentProgress(dept, products)
        }
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch(Dispatchers.Default) {
            for (unit in tagFlushSignal) {
                publishSessionTags()
                delay(120)
            }
        }

        viewModelScope.launch(Dispatchers.Default) {
            rfidRepository.tagReadEvents
                .catch { }
                .collect { event ->
                    val added = synchronized(sessionTagLock) {
                        if (!sessionTagsMap.containsKey(event.epc)) {
                            sessionTagsMap[event.epc] = event
                            true
                        } else {
                            false
                        }
                    }
                    if (added) {
                        tagFlushSignal.trySend(Unit)
                    }
                    // beeper.playReadSound() // Disabled as per user request
                }
        }

        rfidRepository.barcodeEvents
            .onEach { event ->
                _barcodeScans.update { list -> list + event }
            }
            .catch { }
            .launchIn(viewModelScope)

        viewModelScope.launch {
            preferenceManager.epcFilter.collect { filter ->
                rfidRepository.setEpcFilter(filter)
            }
        }
        
        var wasConnected = false
        rfidRepository.readerStatus
            .onEach { status ->
                if (status.isConnected && !wasConnected) {
                    beeper.playConnectionSound()
                }
                wasConnected = status.isConnected
            }
            .launchIn(viewModelScope)
    }

    override fun onCleared() {
        super.onCleared()
        beeper.release()
    }

    fun connect(scannerSpec: String) {
        rfidRepository.connectToReader(scannerSpec)
    }

    fun connectLastSaved() {
        val spec = rfidRepository.getSavedScannerSpec()
        Log.d("MSD", "Last saved scanner spec: $spec")
        if (spec.isNotEmpty()) rfidRepository.connectToReader(spec)
    }

    fun disconnect() = rfidRepository.disconnectReader()
    fun startReader() {
        if (_isSavingTags.value || _isClearing.value) return
        rfidRepository.startReader()
    }
    fun stopReader() = rfidRepository.stopReader()
    fun setReadingEnabled(enabled: Boolean) = rfidRepository.setReadingEnabled(enabled)
    private fun publishSessionTags() {
        synchronized(sessionTagLock) {
            _tagReads.value = sessionTagsMap.values.toList()
            _sessionScannedEpcs.value = HashSet(sessionTagsMap.keys)
        }
    }

    fun clearTagReads() {
        synchronized(sessionTagLock) {
            sessionTagsMap.clear()
            _tagReads.value = emptyList()
            _sessionScannedEpcs.value = emptySet()
        }
    }
    fun clearBarcodeScans() { _barcodeScans.value = emptyList() }
    fun launchDeviceList(activity: Activity) = rfidRepository.launchDeviceList(activity)

    fun startTagTracing(epc: String) = rfidRepository.startTagTracing(epc)
    fun stopTrace() = rfidRepository.stopTrace()
    fun getTraceData(): Flow<TracedTagInfo> = rfidRepository.getTraceData()
    fun isTracingTag(): Boolean = rfidRepository.isTracingTag()

    fun switchHardware(type: String) = rfidRepository.switchHardware(type)
    fun getCurrentHardwareType(): String = rfidRepository.getCurrentType()
    fun saveCurrentTags(clearAfterSave: Boolean = false): Job {
        if (_isClearing.value) return Job().apply { complete() }
        val currentTags = synchronized(sessionTagLock) {
            sessionTagsMap.values.toList() // Capture immediately to avoid race condition
        }
        synchronized(saveStateLock) {
            activeSaveCount++
            _isSavingTags.value = true
        }
        return viewModelScope.launch(Dispatchers.IO) {
            try {
                val schedulerId = preferenceManager.schedulerId.first().ifEmpty { "1" }
                val tagsToSave = currentTags
                    .map { com.technowave.trolley_robo.data.local.db.ScannedTag(epc = it.epc, schedulerId = schedulerId) }
                
                if (tagsToSave.isNotEmpty()) {
                    val insertStartMs = if (BuildConfig.DEBUG) SystemClock.elapsedRealtime() else 0L
                    scannedTagDao.insertTags(tagsToSave)
                    if (BuildConfig.DEBUG) {
                        val insertDurationMs = SystemClock.elapsedRealtime() - insertStartMs
                        Log.d("RfidViewModel", "Saved ${tagsToSave.size} tags with scheduler $schedulerId in ${insertDurationMs}ms")
                    } else {
                        Log.d("RfidViewModel", "Saved ${tagsToSave.size} tags with scheduler $schedulerId")
                    }
                }
            } finally {
                if (clearAfterSave) {
                    clearTagReads()
                }
                synchronized(saveStateLock) {
                    activeSaveCount = (activeSaveCount - 1).coerceAtLeast(0)
                    _isSavingTags.value = activeSaveCount > 0
                }
            }
        }
    }

    fun clearAllTags() {
        if (_isClearing.value || _isUploading.value || _isSavingTags.value) return
        _isClearing.value = true
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val clearStartMs = if (BuildConfig.DEBUG) SystemClock.elapsedRealtime() else 0L
                scannedTagDao.clearAll()
                if (BuildConfig.DEBUG) {
                    val clearDurationMs = SystemClock.elapsedRealtime() - clearStartMs
                    Log.d("RfidViewModel", "Cleared all tags from database in ${clearDurationMs}ms")
                } else {
                    Log.d("RfidViewModel", "Cleared all tags from database")
                }
            } catch (e: Exception) {
                Log.e("RfidViewModel", "Failed to clear tags from database", e)
            } finally {
                _isClearing.value = false
            }
        }
    }

    fun uploadTags() {
        if (_isUploading.value || _isClearing.value) return
        viewModelScope.launch {
            _isUploading.value = true
            _uploadProgress.value = UploadProgress()
            _uploadResult.value = null
            try {
                val result = syncRepository.uploadInventory(
                    onProgress = { uploaded, total ->
                        _uploadProgress.value = UploadProgress(uploaded = uploaded, total = total)
                    }
                )
                _uploadResult.value = result
            } finally {
                _isUploading.value = false
                _uploadProgress.value = UploadProgress()
            }
        }
    }

    fun resetUploadResult() {
        _uploadResult.value = null
    }

    fun getImpinjConfig(): com.technowave.trolley_robo.data.repository.ImpinjConfig? {
        return impinjRepo.currentConfig
    }

    fun saveImpinjConfig(config: com.technowave.trolley_robo.data.repository.ImpinjConfig) {
        impinjRepo.saveConfig(config)
    }

    fun launchPowerSettings(activity: Activity) {
        rfidRepository.launchPowerSettings(activity)
    }

    fun setPowerLevel(level: Int) {
        rfidRepository.setPowerLevel(level)
    }

    fun getPowerLevel(): Int {
        return rfidRepository.getPowerLevel()
    }

    fun dispose() = rfidRepository.dispose()
}
