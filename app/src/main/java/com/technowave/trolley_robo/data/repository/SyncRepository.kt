package com.technowave.trolley_robo.data.repository

import com.technowave.trolley_robo.data.local.PreferenceManager
import com.technowave.trolley_robo.data.local.db.ScannedTagDao
import com.technowave.trolley_robo.data.model.StockTakeInfo
import com.technowave.trolley_robo.data.model.StockTakeRequest
import com.technowave.trolley_robo.data.model.StockTakeResponse
import com.technowave.trolley_robo.data.remote.ApiService
import com.technowave.trolley_robo.util.getErrorMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.*
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SyncRepository @Inject constructor(
    private val apiService: ApiService,
    private val scannedTagDao: ScannedTagDao,
    private val preferenceManager: PreferenceManager
) {
    companion object {
        const val UPLOAD_BATCH_SIZE = 2_500
    }

    suspend fun uploadInventory(
        batchSize: Int = UPLOAD_BATCH_SIZE,
        onProgress: (uploaded: Int, total: Int) -> Unit = { _, _ -> }
    ): Result<StockTakeResponse> = withContext(Dispatchers.IO) {
        var uploadedCount = 0
        var totalCount = 0
        try {
            totalCount = scannedTagDao.getTagCountOnce()
            if (totalCount == 0) {
                return@withContext Result.failure(Exception("No tags to upload"))
            }

            onProgress(0, totalCount)

            val baseUrl = preferenceManager.baseUrl.first()
            val deviceId = preferenceManager.deviceId.first().ifEmpty { "1" }

            val fullUrl = if (baseUrl.endsWith("/")) {
                "${baseUrl}StockTake/StockTakeSave"
            } else {
                "${baseUrl}/StockTake/StockTakeSave"
            }

            val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
            val effectiveBatchSize = batchSize.coerceAtLeast(1)
            val schedulerIds = scannedTagDao.getDistinctSchedulerIds()

            for (sId in schedulerIds) {
                while (true) {
                    val batch = scannedTagDao.getTagsBatchByScheduler(sId, effectiveBatchSize)
                    if (batch.isEmpty()) break

                    val stockTakeInfoList = batch.map { tag ->
                        StockTakeInfo(
                            rfid = tag.epc,
                            scanDate = dateFormat.format(Date(tag.timestamp)),
                            location = 0
                        )
                    }

                    val request = StockTakeRequest(
                        custID = "00",
                        schedulerID = sId,
                        deviceID = deviceId,
                        stockTakeInfo = stockTakeInfoList
                    )

                    val response = apiService.uploadStockTake(fullUrl, request)
                    if (response.isSuccessful && response.body()?.status == true) {
                        // Delete each uploaded batch immediately so partial progress is preserved on error
                        scannedTagDao.deleteTags(batch)
                        uploadedCount += batch.size
                        onProgress(uploadedCount.coerceAtMost(totalCount), totalCount)
                    } else {
                        val errorDescription = response.body()?.errorDescription ?: response.getErrorMessage()
                        val message = if (uploadedCount > 0) {
                            "Uploaded $uploadedCount of $totalCount tags before error: $errorDescription"
                        } else {
                            errorDescription
                        }
                        return@withContext Result.failure(Exception(message))
                    }
                }
            }

            onProgress(totalCount, totalCount)
            Result.success(StockTakeResponse(0, true, "Success"))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val message = if (uploadedCount > 0) {
                "Uploaded $uploadedCount of $totalCount tags before error: ${e.message ?: "Upload failed"}"
            } else {
                e.message ?: "Upload failed"
            }
            Result.failure(Exception(message, e))
        }
    }
}
