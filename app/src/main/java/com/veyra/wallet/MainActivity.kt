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
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.UserProfileChangeRequest
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

private val Ink=Color(0xFF10231F)
private val Teal=Color(0xFF16B8A6)
private val Pale=Color(0xFFF3F7F5)
private val Muted=Color(0xFF71817C)

class MainActivity:ComponentActivity(){
 override fun onCreate(savedInstanceState:Bundle?){
  super.onCreate(savedInstanceState)
  val pinStore=SecureTokenStore(this)
  setContent { VeyraApp(pinStore) }
 }
}

private enum class Screen { LOGIN, REGISTER, VERIFY_EMAIL, FORGOT, CREATE_PIN, CONFIRM_PIN, UNLOCK, HOME }

@Composable
private fun VeyraApp(pinStore:SecureTokenStore){
 val auth=remember { FirebaseAuth.getInstance() }
 var screen by remember { mutableStateOf(Screen.LOGIN) }
 var name by remember { mutableStateOf("") }
 var email by remember { mutableStateOf("") }
 var password by remember { mutableStateOf("") }
 var pin by remember { mutableStateOf("") }
 var confirmPin by remember { mutableStateOf("") }
 var message by remember { mutableStateOf("") }
 var busy by remember { mutableStateOf(false) }
 var displayName by remember { mutableStateOf("") }
 val scope=rememberCoroutineScope()

 LaunchedEffect(Unit) {
  val current=auth.currentUser
  if(current!=null){
   try { current.reload().await() } catch(_:Exception) {}
   if(current.isEmailVerified) {
    displayName=current.displayName.orEmpty()
    screen=if(pinStore.read()?.startsWith("PIN:")==true) Screen.UNLOCK else Screen.CREATE_PIN
   } else { email=current.email.orEmpty(); screen=Screen.VERIFY_EMAIL }
  }
 }
 fun start(block:suspend()->Unit){
  scope.launch {
   busy=true; message=""
   try { block() }
   catch(e:Exception) { message=e.localizedMessage?.substringAfter(": ")?.take(180) ?: "কাজটি সম্পন্ন হয়নি। আবার চেষ্টা করো।" }
   finally { busy=false }
  }
 }
 MaterialTheme(colorScheme=lightColorScheme(primary=Teal,background=Pale,surface=Color.White)){
  Surface(Modifier.fillMaxSize(),color=Pale){
   if(screen==Screen.HOME){
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(22.dp),verticalArrangement=Arrangement.spacedBy(16.dp)){
     Text("VEYRA",color=Ink,fontSize=15.sp,fontWeight=FontWeight.ExtraBold,letterSpacing=4.sp)
     Text("Welcome"+if(displayName.isBlank())"" else ", $displayName",color=Ink,fontSize=27.sp,fontWeight=FontWeight.Bold)
     Card(colors=CardDefaults.cardColors(containerColor=Ink),shape=RoundedCornerShape(24.dp)){
      Column(Modifier.fillMaxWidth().padding(22.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
       Text("Your account is ready",color=Color.White,fontSize=20.sp,fontWeight=FontWeight.Bold)
       Text("Email verification is complete. Wallet activation and money services are not enabled.",color=Color(0xFFD4E2DE),fontSize=13.sp)
      }
     }
     InfoCard("Account",auth.currentUser?.email.orEmpty(),"Email verified")
     InfoCard("Wallet status","Not activated","No real balance or transactions are displayed.")
     Text("Real-money services require regulated partners and approvals.",color=Muted,fontSize=12.sp)
     OutlinedButton(onClick={auth.signOut();pinStore.clear();screen=Screen.LOGIN;password="";pin="";message=""},modifier=Modifier.fillMaxWidth()){Text("Sign out")}
    }
   }else{
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=24.dp,vertical=28.dp),horizontalAlignment=Alignment.Start,verticalArrangement=Arrangement.spacedBy(13.dp)){
     Spacer(Modifier.height(8.dp))
     Text("VEYRA",color=Ink,fontSize=16.sp,fontWeight=FontWeight.ExtraBold,letterSpacing=4.sp)
     Text(when(screen){
      Screen.REGISTER->"Create your account"
      Screen.VERIFY_EMAIL->"Verify your email"
      Screen.FORGOT->"Reset password"
      Screen.CREATE_PIN->"Create a 5-digit PIN"
      Screen.CONFIRM_PIN->"Confirm your PIN"
      Screen.UNLOCK->"Enter your PIN"
      else->"Welcome back"
     },color=Ink,fontSize=28.sp,fontWeight=FontWeight.Bold)
     Text(when(screen){
      Screen.VERIFY_EMAIL->"We sent a verification link to $email. Open it, then return here."
      Screen.CREATE_PIN,Screen.CONFIRM_PIN,Screen.UNLOCK->"Your PIN protects access to this app on this device."
      else->"Secure VEYRA account registration"
     },color=Muted,fontSize=14.sp)
     when(screen){
      Screen.REGISTER->{
       Field(name,{name=it},"Full name")
       Field(email,{email=it},"Email address")
       Field(password,{password=it},"Password (minimum 8 characters)",true)
       PrimaryButton("Create account and send verification",busy||name.trim().length<2||!email.contains("@")||password.length<8){
        start {
         val result=auth.createUserWithEmailAndPassword(email.trim(),password).await()
         result.user?.updateProfile(UserProfileChangeRequest.Builder().setDisplayName(name.trim()).build())?.await()
         result.user?.sendEmailVerification()?.await()
         message="Verification email sent. Check Inbox and Spam."
         screen=Screen.VERIFY_EMAIL
        }
       }
       TextButton(onClick={screen=Screen.LOGIN}){Text("Already registered? Sign in")}
      }
      Screen.VERIFY_EMAIL->{
       PrimaryButton("I have verified my email",busy){
        start {
         auth.currentUser?.reload()?.await()
         if(auth.currentUser?.isEmailVerified==true){
          displayName=auth.currentUser?.displayName.orEmpty()
          screen=if(pinStore.read()?.startsWith("PIN:")==true)Screen.UNLOCK else Screen.CREATE_PIN
         } else message="Email verification is not detected yet. Open the link in your email first."
        }
       }
       TextButton(onClick={busy;auth.currentUser?.sendEmailVerification()?.addOnSuccessListener{message="A new verification email was sent."}?.addOnFailureListener{message=it.localizedMessage?: "Could not resend email."}}){Text("Resend verification email")}
       TextButton(onClick={auth.signOut();screen=Screen.LOGIN}){Text("Back to sign in")}
      }
      Screen.FORGOT->{
       Field(email,{email=it},"Email address")
       PrimaryButton("Send password reset email",busy||!email.contains("@")){
        start { auth.sendPasswordResetEmail(email.trim()).await();message="If the account exists, a password reset email has been sent." }
       }
       TextButton(onClick={screen=Screen.LOGIN}){Text("Back to sign in")}
      }
      Screen.CREATE_PIN->{
       Field(pin,{pin=it.filter(Char::isDigit).take(5)},"5-digit PIN",true)
       PrimaryButton("Continue",busy||pin.length!=5){screen=Screen.CONFIRM_PIN;message=""}
       TextButton(onClick={auth.signOut();screen=Screen.LOGIN}){Text("Sign out")}
      }
      Screen.CONFIRM_PIN->{
       Field(confirmPin,{confirmPin=it.filter(Char::isDigit).take(5)},"Confirm 5-digit PIN",true)
       PrimaryButton("Save PIN and continue",busy||confirmPin.length!=5){
        if(pin==confirmPin){pinStore.save("PIN:$pin");screen=Screen.HOME;message=""}else message="PIN মিলছে না। আবার দাও।"
       }
       TextButton(onClick={screen=Screen.CREATE_PIN}){Text("Back")}
      }
      Screen.UNLOCK->{
       Field(pin,{pin=it.filter(Char::isDigit).take(5)},"5-digit PIN",true)
       PrimaryButton("Unlock",busy||pin.length!=5){
        if(pinStore.read()=="PIN:$pin"){displayName=auth.currentUser?.displayName.orEmpty();screen=Screen.HOME;message=""}else message="ভুল PIN। আবার চেষ্টা করো।"
       }
       TextButton(onClick={auth.signOut();pinStore.clear();screen=Screen.LOGIN;pin=""}){Text("Sign out")}
      }
      else->{
       Field(email,{email=it},"Email address")
       Field(password,{password=it},"Password",true)
       PrimaryButton("Sign in",busy||!email.contains("@")||password.isBlank()){
        start {
         val result=auth.signInWithEmailAndPassword(email.trim(),password).await()
         result.user?.reload()?.await()
         if(result.user?.isEmailVerified!=true){email=result.user?.email.orEmpty();screen=Screen.VERIFY_EMAIL;message="Please verify your email first."}
         else {displayName=result.user?.displayName.orEmpty();screen=if(pinStore.read()?.startsWith("PIN:")==true)Screen.UNLOCK else Screen.CREATE_PIN}
        }
       }
       Row(verticalAlignment=Alignment.CenterVertically){TextButton(onClick={screen=Screen.FORGOT}){Text("Forgot password?")};Spacer(Modifier.weight(1f));TextButton(onClick={screen=Screen.REGISTER}){Text("Create account")}}
      }
     }
     if(message.isNotBlank())Text(message,color=if(message.contains("sent",true))Teal else Color(0xFFB3261E),fontSize=13.sp)
     Text("VEYRA account registration only. No money transfer or stored wallet balance.",color=Muted,fontSize=11.sp)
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
