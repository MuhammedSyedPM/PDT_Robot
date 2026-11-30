package com.technowave.trolley_robo.data.model

import com.google.gson.annotations.SerializedName

data class StockBotDeviceListResponse(
    @SerializedName("dataSet") val dataSet: StockBotDeviceDataSet? = null,
    @SerializedName("status") val status: Boolean = false,
    @SerializedName("errorDescription") val errorDescription: String? = null,
    @SerializedName("totalCount") val totalCount: Int? = 0
)

data class StockBotDeviceDataSet(
    @SerializedName("data") val data: List<StockBotDevice> = emptyList()
)

data class StockBotDevice(
    @SerializedName("id") val id: Int,
    @SerializedName("stockbotDeviceName") val stockbotDeviceName: String,
    @SerializedName("locationID") val locationID: Int? = null,
    @SerializedName("locationName") val locationName: String? = null,
    @SerializedName("locationCode") val locationCode: String? = null,
    @SerializedName("status") val status: Int? = null,
    @SerializedName("statusText") val statusText: String? = null,
    @SerializedName("createdBy") val createdBy: String? = null,
    @SerializedName("createdDate") val createdDate: String? = null,
    @SerializedName("modifiedBy") val modifiedBy: String? = null,
    @SerializedName("modifiedDate") val modifiedDate: String? = null
)

data class DeviceListResponse(
    @SerializedName("dataSet") val dataSet: DeviceDataSet,
    @SerializedName("status") val status: Boolean,
    @SerializedName("errorDescription") val errorDescription: String
)

data class DeviceDataSet(
    @SerializedName("data") val data: List<Device>
)

data class Device(
    @SerializedName("id") val id: Int,
    @SerializedName("deviceName") val deviceName: String,
    @SerializedName("location") val location: String,
    @SerializedName("status") val status: String
)
