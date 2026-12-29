package com.veyra.wallet

import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.PATCH
import retrofit2.http.POST

data class RegisterBody(val full_name:String,val email:String,val password:String)
data class EmailBody(val email:String)
data class VerifyBody(val email:String,val code:String)
data class LoginBody(val email:String,val password:String)
data class ResetBody(val email:String,val code:String,val new_password:String)
data class ProfileBody(val full_name:String)
data class UserDto(val id:Int,val full_name:String,val email:String,val email_verified:Boolean,val phone:String?,val phone_verified:Boolean,val kyc_status:String,val wallet_status:String)
data class AuthResponse(val access_token:String,val token_type:String,val user:UserDto)
data class MessageResponse(val message:String,val expires_in_seconds:Int?=null)

interface VeyraApi {
 @POST("v1/auth/register/request-otp") suspend fun requestRegistrationOtp(@Body body:RegisterBody):MessageResponse
 @POST("v1/auth/register/verify-otp") suspend fun verifyRegistrationOtp(@Body body:VerifyBody):AuthResponse
 @POST("v1/auth/login") suspend fun login(@Body body:LoginBody):AuthResponse
 @POST("v1/auth/password/request-otp") suspend fun requestPasswordOtp(@Body body:EmailBody):MessageResponse
 @POST("v1/auth/password/reset") suspend fun resetPassword(@Body body:ResetBody):MessageResponse
 @GET("v1/me") suspend fun me(@Header("Authorization") token:String):UserDto
 @PATCH("v1/me") suspend fun updateProfile(@Header("Authorization") token:String,@Body body:ProfileBody):UserDto
}
object ApiClient {
 val configured:Boolean get()=BuildConfig.VEYRA_API_BASE_URL.startsWith("https://") && !BuildConfig.VEYRA_API_BASE_URL.contains(".invalid")
 val api:VeyraApi by lazy { Retrofit.Builder().baseUrl(BuildConfig.VEYRA_API_BASE_URL).addConverterFactory(GsonConverterFactory.create()).build().create(VeyraApi::class.java) }
}
