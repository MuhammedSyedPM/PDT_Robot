package com.technowave.trolley_robo.data.model

import com.google.gson.annotations.SerializedName

data class LocationListResponse(
    @SerializedName("dataSet") val dataSet: LocationDataSet? = null,
    @SerializedName("status") val status: Boolean = false,
    @SerializedName("errorDescription") val errorDescription: String? = null,
    @SerializedName("totalCount") val totalCount: Int? = 0
)

data class LocationDataSet(
    @SerializedName("data") val data: List<LocationItem> = emptyList()
)

data class LocationItem(
    @SerializedName("id") val id: Int,
    @SerializedName("locName") val locName: String,
    @SerializedName("locCode") val locCode: String? = null,
    @SerializedName("status") val status: Int? = null,
    @SerializedName("storageLocation") val storageLocation: String? = null,
    @SerializedName("defaultFloorID") val defaultFloorID: Int? = null,
    @SerializedName("country") val country: Int? = null,
    @SerializedName("city") val city: Int? = null,
    @SerializedName("state") val state: Int? = null,
    @SerializedName("longitude") val longitude: String? = null,
    @SerializedName("latitude") val latitude: String? = null,
    @SerializedName("currencySymbol") val currencySymbol: String? = null
)

data class LocationTagListResponse(
    @SerializedName("dataSet") val dataSet: LocationTagDataSet? = null,
    @SerializedName("status") val status: Boolean = false,
    @SerializedName("errorDescription") val errorDescription: String? = null,
    @SerializedName("totalCount") val totalCount: Int? = 0
)

data class LocationTagDataSet(
    @SerializedName("data") val data: List<LocationTagItem> = emptyList()
)

data class LocationTagItem(
    @SerializedName("id") val id: Int,
    @SerializedName("locationID") val locationID: Int? = null,
    @SerializedName("locationName") val locationName: String? = null,
    @SerializedName("locationCode") val locationCode: String? = null,
    @SerializedName("locationAreaName") val locationAreaName: String = "",
    @SerializedName("department") val department: String = "",
    @SerializedName("locationAreaRFIDTag") val locationAreaRFIDTag: String = "",
    @SerializedName("status") val status: Int? = null,
    @SerializedName("statusText") val statusText: String? = null,
    @SerializedName("createdBy") val createdBy: String? = null,
    @SerializedName("createdOn") val createdOn: String? = null,
    @SerializedName("updatedBy") val updatedBy: String? = null,
    @SerializedName("updatedOn") val updatedOn: String? = null
)
