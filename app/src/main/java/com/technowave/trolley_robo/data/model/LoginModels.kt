package com.technowave.trolley_robo.data.model

import com.google.gson.annotations.SerializedName

data class LoginRequest(
    @SerializedName("custID") val custID: String,
    @SerializedName("userID") val userID: String,
    @SerializedName("password") val password: String,
    @SerializedName("regToken") val regToken: String = "string",
    @SerializedName("deviceMACID") val deviceMACID: String = "string",
    @SerializedName("locationID") val locationID: Int = 0
)

data class LoginResponse(
    @SerializedName("status") val status: Boolean? = null,
    @SerializedName("token") val token: String? = null,
    @SerializedName("tokenType") val tokenType: String? = null,
    @SerializedName("userID") val userID: String? = null,
    @SerializedName("userName") val userName: String? = null,
    @SerializedName("storeID") val storeID: Int? = null,
    @SerializedName("storeCode") val storeCode: String? = null,
    @SerializedName("storeName") val storeName: String? = null,
    @SerializedName("expirationMinutes") val expirationMinutes: Int? = null,
    @SerializedName("settings") val settings: LoginSettings? = null,
    @SerializedName("roleID") val roleID: Int? = null,
    @SerializedName("deptID") val deptID: Int? = null,
    @SerializedName("userType") val userType: Int? = null,
    @SerializedName("regToken") val regToken: String? = null,
    @SerializedName("isAdmin") val isAdmin: Int? = null,
    @SerializedName("isStoreView") val isStoreView: Int? = null,
    @SerializedName("isApplicationType") val isApplicationType: Int? = null,
    @SerializedName("maxSchedulerID") val maxSchedulerID: Int? = null,
    @SerializedName("retValue") val retValue: Int? = null,
    @SerializedName("errorDescription") val errorDescription: String? = null
)

data class LoginSettings(
    @SerializedName("custID") val custID: String? = null,
    @SerializedName("id") val id: String? = null,
    @SerializedName("ftpServer") val ftpServer: String? = null,
    @SerializedName("ftpUserId") val ftpUserId: String? = null,
    @SerializedName("ftpPassword") val ftpPassword: String? = null,
    @SerializedName("codeGenerationType") val codeGenerationType: String? = null,
    @SerializedName("productCodeLength") val productCodeLength: Int? = null,
    @SerializedName("fromSerialNo") val fromSerialNo: String? = null,
    @SerializedName("gS1Compact") val gS1Compact: Int? = null,
    @SerializedName("cateWiseSearch") val cateWiseSearch: String? = null
)
