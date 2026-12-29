package com.veyra.wallet

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import retrofit2.HttpException

private val Ink=Color(0xFF10231F)
private val Teal=Color(0xFF16B8A6)
private val Pale=Color(0xFFF3F7F5)
private val Muted=Color(0xFF71817C)

class MainActivity:ComponentActivity(){
 override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);val store=SecureTokenStore(this);setContent{VeyraApp(store)}}
}
private enum class Screen{LOGIN,REGISTER,VERIFY_REGISTER,FORGOT,VERIFY_RESET,HOME}

@Composable
fun VeyraApp(tokenStore:SecureTokenStore){
 var screen by remember{mutableStateOf(if(tokenStore.read()!=null && ApiClient.configured) Screen.HOME else Screen.LOGIN)}
 var name by remember{mutableStateOf("")}
 var email by remember{mutableStateOf("")}
 var password by remember{mutableStateOf("")}
 var code by remember{mutableStateOf("")}
 var user by remember{mutableStateOf<UserDto?>(null)}
 var busy by remember{mutableStateOf(false)}
 var message by remember{mutableStateOf("")}
 val scope=rememberCoroutineScope()
 suspend fun runApi(block:suspend()->Unit){
  busy=true;message=""
  try{block()}
  catch(e:HttpException){message=try{e.response()?.errorBody()?.string()?.let{com.google.gson.JsonParser.parseString(it).asJsonObject.get("detail")?.asString}?: "Request failed (${e.code()})."}catch(_:Exception){"Request failed (${e.code()})."}}
  catch(e:Exception){message=e.message?:"Could not connect to VEYRA. Please try again."}
  finally{busy=false}
 }
 LaunchedEffect(screen){
  if(screen==Screen.HOME && ApiClient.configured){
   val saved=tokenStore.read()
   if(saved==null)screen=Screen.LOGIN else runApi{user=ApiClient.api.me("Bearer $saved")}
  }
 }
 MaterialTheme(colorScheme=lightColorScheme(primary=Teal,background=Pale,surface=Color.White)){
  Surface(Modifier.fillMaxSize(),color=Pale){
   if(screen==Screen.HOME){
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(22.dp),verticalArrangement=Arrangement.spacedBy(16.dp)){
     Text("VEYRA",color=Ink,fontSize=14.sp,fontWeight=FontWeight.Bold,letterSpacing=3.sp)
     Text("Welcome"+(user?.full_name?.let{", $it"}?:""),color=Ink,fontSize=27.sp,fontWeight=FontWeight.Bold)
     Card(colors=CardDefaults.cardColors(containerColor=Ink),shape=RoundedCornerShape(24.dp)){
      Column(Modifier.fillMaxWidth().padding(22.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
       Text("Wallet activation pending",color=Color.White,fontSize=20.sp,fontWeight=FontWeight.Bold)
       Text("Your VEYRA app account is active. Wallet services require an approved regulated partner. No money movement is available.",color=Color(0xFFD4E2DE),fontSize=13.sp)
      }
     }
     InfoCard("Account",user?.email?:email,"Email verified")
     InfoCard("Identity verification",user?.kyc_status?:"NOT_STARTED","Not verified")
     InfoCard("Wallet status",user?.wallet_status?:"NOT_ACTIVATED","No balance or transactions are displayed.")
     if(message.isNotBlank())Text(message,color=Color.Red)
     OutlinedButton(onClick={tokenStore::clear;user=null;message="";screen=Screen.LOGIN},modifier=Modifier.fillMaxWidth()){Text("Sign out")}
    }
   }else{
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=24.dp,vertical=30.dp),horizontalAlignment=Alignment.Start,verticalArrangement=Arrangement.spacedBy(13.dp)){
     Spacer(Modifier.height(12.dp))
     Text("VEYRA",color=Ink,fontSize=16.sp,fontWeight=FontWeight.ExtraBold,letterSpacing=4.sp)
     Text(when(screen){Screen.REGISTER->"Create your account";Screen.VERIFY_REGISTER->"Verify your email";Screen.FORGOT->"Reset password";Screen.VERIFY_RESET->"Enter reset code";else->"Welcome back"},color=Ink,fontSize=29.sp,fontWeight=FontWeight.Bold)
     Text(if(screen==Screen.VERIFY_REGISTER||screen==Screen.VERIFY_RESET)"Enter the 6-digit code sent to $email" else "A secure VEYRA app account, separate from a regulated wallet.",color=Muted,fontSize=14.sp)
     if(!ApiClient.configured)Card(colors=CardDefaults.cardColors(containerColor=Color(0xFFFFF4DB))){Text("Account service is not connected yet. Registration will activate after the secure API and email delivery are deployed.",Modifier.padding(14.dp),color=Color(0xFF76551B),fontSize=13.sp)}
     when(screen){
      Screen.REGISTER->{
       Field(name,{name=it},"Full name");Field(email,{email=it},"Email address");Field(password,{password=it},"Password (at least 10 characters)",true)
       PrimaryButton("Send verification code",busy||!ApiClient.configured||name.length<2||password.length<10){scope.launch{runApi{ApiClient.api.requestRegistrationOtp(RegisterBody(name,email,password));screen=Screen.VERIFY_REGISTER}}}
       TextButton(onClick={screen=Screen.LOGIN}){Text("Already have an account? Sign in")}
      }
      Screen.VERIFY_REGISTER->{
       Field(code,{code=it.filter(Char::isDigit).take(6)},"6-digit email code")
       PrimaryButton("Verify and create account",busy||code.length!=6||!ApiClient.configured){scope.launch{runApi{val result=ApiClient.api.verifyRegistrationOtp(VerifyBody(email,code));tokenStore.save(result.access_token);user=result.user;screen=Screen.HOME}}}
       TextButton(onClick={screen=Screen.REGISTER}){Text("Back")}
      }
      Screen.FORGOT->{
       Field(email,{email=it},"Email address")
       PrimaryButton("Send reset code",busy||!ApiClient.configured){scope.launch{runApi{ApiClient.api.requestPasswordOtp(EmailBody(email));screen=Screen.VERIFY_RESET}}}
       TextButton(onClick={screen=Screen.LOGIN}){Text("Back to sign in")}
      }
      Screen.VERIFY_RESET->{
       Field(code,{code=it.filter(Char::isDigit).take(6)},"6-digit reset code");Field(password,{password=it},"New password (at least 10 characters)",true)
       PrimaryButton("Update password",busy||code.length!=6||password.length<10||!ApiClient.configured){scope.launch{runApi{ApiClient.api.resetPassword(ResetBody(email,code,password));message="Password updated. Please sign in.";screen=Screen.LOGIN}}}
       TextButton(onClick={screen=Screen.LOGIN}){Text("Back to sign in")}
      }
      else->{
       Field(email,{email=it},"Email address");Field(password,{password=it},"Password",true)
       PrimaryButton("Sign in",busy||!ApiClient.configured){scope.launch{runApi{val result=ApiClient.api.login(LoginBody(email,password));tokenStore.save(result.access_token);user=result.user;screen=Screen.HOME}}}
       Row(verticalAlignment=Alignment.CenterVertically){TextButton(onClick={screen=Screen.FORGOT}){Text("Forgot password?")};Spacer(Modifier.weight(1f));TextButton(onClick={screen=Screen.REGISTER}){Text("Create account")}}
      }
     }
     if(message.isNotBlank())Text(message,color=Color(0xFFB3261E),fontSize=13.sp)
     Spacer(Modifier.height(10.dp))
     Text("No fake wallet balance, transaction history, or money transfer is shown.",color=Muted,fontSize=11.sp)
    }
   }
  }
 }
}

@Composable private fun Field(value:String,onChange:(String)->Unit,label:String,password:Boolean=false){
 OutlinedTextField(value=value,onValueChange=onChange,label={Text(label)},modifier=Modifier.fillMaxWidth(),singleLine=true,visualTransformation=if(password)PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None)
}
@Composable private fun PrimaryButton(label:String,disabled:Boolean,onClick:()->Unit){
 Button(onClick=onClick,enabled=!disabled,modifier=Modifier.fillMaxWidth().height(52.dp),shape=RoundedCornerShape(14.dp)){Text(label,fontWeight=FontWeight.Bold)}
}
@Composable private fun InfoCard(title:String,value:String,detail:String){
 Card(colors=CardDefaults.cardColors(containerColor=Color.White),shape=RoundedCornerShape(18.dp)){
  Column(Modifier.fillMaxWidth().padding(17.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
   Text(title,color=Muted,fontSize=12.sp);Text(value,color=Ink,fontSize=17.sp,fontWeight=FontWeight.Bold);Text(detail,color=Muted,fontSize=11.sp)
  }
 }
}
