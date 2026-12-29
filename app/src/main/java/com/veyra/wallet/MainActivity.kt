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

private val Ink = Color(0xFF10231F)
private val Teal = Color(0xFF16B8A6)
private val Pale = Color(0xFFF3F7F5)
private val Muted = Color(0xFF71817C)
private val ErrorRed = Color(0xFFB3261E)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { VeyraApp(SecureTokenStore(this)) }
    }
}

private enum class Screen { LOGIN, REGISTER, VERIFY_EMAIL, FORGOT, CREATE_PIN, CONFIRM_PIN, UNLOCK, HOME, SERVICES, ACTIVITY, PROFILE, CHANGE_PIN, HELP }

@Composable
private fun VeyraApp(pinStore: SecureTokenStore) {
    val auth = remember { FirebaseAuth.getInstance() }
    var screen by remember { mutableStateOf(Screen.LOGIN) }
    var fullName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var oldPin by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var newPinConfirm by remember { mutableStateOf("") }
    var profileName by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var displayName by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        val current = auth.currentUser
        if (current != null) {
            try { current.reload().await() } catch (_: Exception) { }
            if (current.isEmailVerified) {
                displayName = current.displayName.orEmpty()
                screen = if (pinStore.read()?.startsWith("PIN:") == true) Screen.UNLOCK else Screen.CREATE_PIN
            } else {
                email = current.email.orEmpty()
                screen = Screen.VERIFY_EMAIL
            }
        }
    }

    fun runTask(block: suspend () -> Unit) {
        scope.launch {
            busy = true
            message = ""
            try { block() }
            catch (e: Exception) { message = e.localizedMessage?.substringAfter(": ")?.take(180) ?: "কাজটি সম্পন্ন হয়নি। আবার চেষ্টা করো।" }
            finally { busy = false }
        }
    }

    fun signOut() {
        auth.signOut()
        pinStore.clear()
        screen = Screen.LOGIN
        password = ""; pin = ""; confirmPin = ""; message = ""
    }

    MaterialTheme(colorScheme = lightColorScheme(primary = Teal, background = Pale, surface = Color.White)) {
        Surface(Modifier.fillMaxSize(), color = Pale) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp, vertical = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text("V E Y R A", color = Ink, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 3.sp)
                Text(
                    when (screen) {
                        Screen.REGISTER -> "Create your account"
                        Screen.VERIFY_EMAIL -> "Verify your email"
                        Screen.FORGOT -> "Reset password"
                        Screen.CREATE_PIN -> "Create a 5-digit PIN"
                        Screen.CONFIRM_PIN -> "Confirm your PIN"
                        Screen.UNLOCK -> "Unlock VEYRA"
                        Screen.HOME -> "Welcome" + if (displayName.isBlank()) "" else ", $displayName"
                        Screen.SERVICES -> "Services"
                        Screen.ACTIVITY -> "Activity"
                        Screen.PROFILE -> "Account settings"
                        Screen.CHANGE_PIN -> "Change app PIN"
                        Screen.HELP -> "Help & support"
                        else -> "Welcome back"
                    },
                    color = Ink, fontSize = 29.sp, fontWeight = FontWeight.Bold
                )
                when (screen) {
                    Screen.REGISTER -> {
                        Text("Create a secure VEYRA account.", color = Muted)
                        Field(fullName, { fullName = it }, "Full name")
                        Field(email, { email = it }, "Email address")
                        Field(password, { password = it }, "Password (minimum 8 characters)", true)
                        PrimaryButton("Create account and send verification", busy || fullName.trim().length < 2 || !email.contains("@") || password.length < 8) {
                            runTask {
                                val result = auth.createUserWithEmailAndPassword(email.trim(), password).await()
                                result.user?.updateProfile(UserProfileChangeRequest.Builder().setDisplayName(fullName.trim()).build())?.await()
                                result.user?.sendEmailVerification()?.await()
                                displayName = fullName.trim()
                                screen = Screen.VERIFY_EMAIL
                                message = "Verification email sent. Check Inbox and Spam."
                            }
                        }
                        TextButton(onClick = { screen = Screen.LOGIN; message = "" }) { Text("Already registered? Sign in") }
                    }
                    Screen.VERIFY_EMAIL -> {
                        Text("We sent a verification link to $email. Open the link in your email, then return here.", color = Muted)
                        PrimaryButton("I have verified my email", busy) {
                            runTask {
                                auth.currentUser?.reload()?.await()
                                if (auth.currentUser?.isEmailVerified == true) {
                                    displayName = auth.currentUser?.displayName.orEmpty()
                                    screen = if (pinStore.read()?.startsWith("PIN:") == true) Screen.UNLOCK else Screen.CREATE_PIN
                                } else message = "Verification is not detected yet. Open the link in your email first."
                            }
                        }
                        TextButton(onClick = { runTask { auth.currentUser?.sendEmailVerification()?.await(); message = "A new verification email was sent." } }) { Text("Resend verification email") }
                        TextButton(onClick = { signOut() }) { Text("Back to sign in") }
                    }
                    Screen.FORGOT -> {
                        Text("We will send a password reset link to your email address.", color = Muted)
                        Field(email, { email = it }, "Email address")
                        PrimaryButton("Send password reset email", busy || !email.contains("@")) {
                            runTask { auth.sendPasswordResetEmail(email.trim()).await(); message = "Password reset email sent. Check Inbox and Spam." }
                        }
                        TextButton(onClick = { screen = Screen.LOGIN; message = "" }) { Text("Back to sign in") }
                    }
                    Screen.CREATE_PIN -> {
                        Text("This five-digit PIN unlocks this app on this device. It is not your account password.", color = Muted)
                        Field(pin, { pin = it.filter(Char::isDigit).take(5) }, "5-digit PIN", true)
                        PrimaryButton("Continue", busy || pin.length != 5) { screen = Screen.CONFIRM_PIN; message = "" }
                        TextButton(onClick = { signOut() }) { Text("Sign out") }
                    }
                    Screen.CONFIRM_PIN -> {
                        Field(confirmPin, { confirmPin = it.filter(Char::isDigit).take(5) }, "Confirm 5-digit PIN", true)
                        PrimaryButton("Save PIN and continue", busy || confirmPin.length != 5) {
                            if (pin == confirmPin) { pinStore.save("PIN:$pin"); screen = Screen.HOME; message = "" }
                            else message = "PIN মিলছে না। আবার দাও।"
                        }
                        TextButton(onClick = { screen = Screen.CREATE_PIN }) { Text("Back") }
                    }
                    Screen.UNLOCK -> {
                        Field(pin, { pin = it.filter(Char::isDigit).take(5) }, "5-digit PIN", true)
                        PrimaryButton("Unlock", busy || pin.length != 5) {
                            if (pinStore.read() == "PIN:$pin") { displayName = auth.currentUser?.displayName.orEmpty(); screen = Screen.HOME; message = "" }
                            else message = "ভুল PIN। আবার চেষ্টা করো।"
                        }
                        TextButton(onClick = { signOut() }) { Text("Sign out") }
                    }
                    Screen.HOME -> {
                        DarkCard("Your VEYRA account", "Your email is verified. Your account sign-in is active.")
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            SmallStatCard("ACCOUNT", "Verified", Modifier.weight(1f))
                            SmallStatCard("WALLET", "Not active", Modifier.weight(1f))
                        }
                        Text("Explore VEYRA", color = Ink, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                        Text("Choose a section to manage your account or view available services.", color = Muted, fontSize = 13.sp)
                        PrimaryButton("All services", false) { screen = Screen.SERVICES; message = "" }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(onClick = { screen = Screen.ACTIVITY; message = "" }, modifier = Modifier.weight(1f)) { Text("Activity") }
                            OutlinedButton(onClick = { profileName = displayName; screen = Screen.PROFILE; message = "" }, modifier = Modifier.weight(1f)) { Text("My profile") }
                        }
                        InfoCard("Signed-in account", auth.currentUser?.email.orEmpty(), "Verified email address")
                        DarkCard("Wallet activation", "A real wallet balance will appear only after a regulated financial partner has activated the service. VEYRA does not show a sample balance.")
                        OutlinedButton(onClick = { screen = Screen.HELP; message = "" }, modifier = Modifier.fillMaxWidth()) { Text("Help & service information") }
                        TextButton(onClick = { signOut() }) { Text("Sign out") }
                    }
                    Screen.SERVICES -> {
                        Text("Financial services are listed transparently. No simulated payments or balances are shown.", color = Muted, fontSize = 13.sp)
                        ServiceCard("Cash in", "Add money through an authorized provider", false)
                        ServiceCard("Cash out", "Withdraw through an authorized provider", false)
                        ServiceCard("Mobile recharge", "Operator integration is not connected", false)
                        ServiceCard("Utility bills", "Bill-payment provider is not connected", false)
                        ServiceCard("Bank services", "Banking partner integration is not connected", false)
                        DarkCard("Not available yet", "These services cannot process real transactions until VEYRA has contracted providers, completed security checks and obtained applicable approvals. This app does not accept or hold customer funds.")
                        OutlinedButton(onClick = { screen = Screen.HOME; message = "" }, modifier = Modifier.fillMaxWidth()) { Text("Back to home") }
                    }
                    Screen.HELP -> {
                        DarkCard("VEYRA support", "Your account is active for sign-in. Financial services are not yet enabled.")
                        InfoCard("Account access", "Available", "Registration, email verification, sign-in and password reset use Firebase Authentication.")
                        InfoCard("App security", "5-digit PIN", "Your app unlock PIN is encrypted on this device. It is separate from your account password.")
                        InfoCard("Payments", "Not enabled", "Do not send money to VEYRA or treat this app as a live wallet.")
                        Text("For account access problems, use Forgot password on the sign-in screen. For a lost device, sign out of your Google/Firebase account where possible and contact the project owner before using the app on another device.", color = Muted, fontSize = 13.sp)
                        OutlinedButton(onClick = { screen = Screen.HOME }, modifier = Modifier.fillMaxWidth()) { Text("Back to home") }
                    }
                    Screen.ACTIVITY -> {
                        DarkCard("No transactions yet", "VEYRA does not currently send, receive, or store money.")
                        InfoCard("Transaction history", "Empty", "There are no real transactions to display.")
                        Text("This page will show verified transactions only after a regulated payment partner is integrated.", color = Muted, fontSize = 13.sp)
                        OutlinedButton(onClick = { screen = Screen.HOME }, modifier = Modifier.fillMaxWidth()) { Text("Back to dashboard") }
                    }
                    Screen.PROFILE -> {
                        InfoCard("Registered email", auth.currentUser?.email.orEmpty(), "Email address cannot be changed here.")
                        Field(profileName, { profileName = it }, "Display name")
                        PrimaryButton("Save profile", busy || profileName.trim().length < 2) {
                            runTask {
                                auth.currentUser?.updateProfile(UserProfileChangeRequest.Builder().setDisplayName(profileName.trim()).build())?.await()
                                displayName = profileName.trim()
                                message = "Profile updated."
                            }
                        }
                        OutlinedButton(onClick = { screen = Screen.CHANGE_PIN; oldPin = ""; newPin = ""; newPinConfirm = ""; message = "" }, modifier = Modifier.fillMaxWidth()) { Text("Change 5-digit app PIN") }
                        OutlinedButton(onClick = { runTask { auth.sendPasswordResetEmail(auth.currentUser?.email.orEmpty()).await(); message = "Password reset email sent." } }, modifier = Modifier.fillMaxWidth()) { Text("Reset account password by email") }
                        OutlinedButton(onClick = { screen = Screen.HOME; message = "" }, modifier = Modifier.fillMaxWidth()) { Text("Back to dashboard") }
                        TextButton(onClick = { signOut() }) { Text("Sign out") }
                    }
                    Screen.CHANGE_PIN -> {
                        Text("Enter your current PIN, then choose a new five-digit PIN.", color = Muted)
                        Field(oldPin, { oldPin = it.filter(Char::isDigit).take(5) }, "Current PIN", true)
                        Field(newPin, { newPin = it.filter(Char::isDigit).take(5) }, "New 5-digit PIN", true)
                        Field(newPinConfirm, { newPinConfirm = it.filter(Char::isDigit).take(5) }, "Confirm new PIN", true)
                        PrimaryButton("Update PIN", busy || oldPin.length != 5 || newPin.length != 5 || newPinConfirm.length != 5) {
                            if (pinStore.read() != "PIN:$oldPin") message = "Current PIN is incorrect."
                            else if (newPin != newPinConfirm) message = "New PIN entries do not match."
                            else if (newPin == oldPin) message = "Choose a different PIN."
                            else { pinStore.save("PIN:$newPin"); screen = Screen.PROFILE; message = "App PIN updated successfully." }
                        }
                        TextButton(onClick = { screen = Screen.PROFILE; message = "" }) { Text("Cancel") }
                    }
                    Screen.LOGIN -> {
                        Text("Sign in to your VEYRA account.", color = Muted)
                        Field(email, { email = it }, "Email address")
                        Field(password, { password = it }, "Password", true)
                        PrimaryButton("Sign in", busy || !email.contains("@") || password.isBlank()) {
                            runTask {
                                val result = auth.signInWithEmailAndPassword(email.trim(), password).await()
                                result.user?.reload()?.await()
                                if (result.user?.isEmailVerified != true) { email = result.user?.email.orEmpty(); screen = Screen.VERIFY_EMAIL; message = "Please verify your email first." }
                                else { displayName = result.user?.displayName.orEmpty(); screen = if (pinStore.read()?.startsWith("PIN:") == true) Screen.UNLOCK else Screen.CREATE_PIN }
                            }
                        }
                        TextButton(onClick = { screen = Screen.FORGOT; message = "" }) { Text("Forgot password?") }
                        TextButton(onClick = { screen = Screen.REGISTER; message = "" }) { Text("Create a new account") }
                    }
                }
                if (message.isNotBlank()) Text(message, color = if (message.contains("sent", true) || message.contains("updated", true)) Teal else ErrorRed, fontSize = 13.sp)
                if (screen == Screen.HOME || screen == Screen.SERVICES || screen == Screen.ACTIVITY || screen == Screen.PROFILE || screen == Screen.HELP) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        TextButton(onClick = { screen = Screen.HOME; message = "" }) { Text("Home") }
                        TextButton(onClick = { screen = Screen.SERVICES; message = "" }) { Text("Services") }
                        TextButton(onClick = { screen = Screen.ACTIVITY; message = "" }) { Text("Activity") }
                        TextButton(onClick = { profileName = displayName; screen = Screen.PROFILE; message = "" }) { Text("Profile") }
                    }
                }
                Text("VEYRA is currently an account app only. No money transfer, stored wallet balance, or payment service is available.", color = Muted, fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun SmallStatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier = modifier, colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(label, color = Muted, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp)
            Text(value, color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun ServiceCard(title: String, detail: String, enabled: Boolean) {
    Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(16.dp)) {
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(title, color = Ink, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Text(detail, color = Muted, fontSize = 12.sp)
            }
            Text(if (enabled) "Available" else "Coming later", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun Field(value: String, onChange: (String) -> Unit, label: String, password: Boolean = false) {
    OutlinedTextField(value = value, onValueChange = onChange, label = { Text(label) }, modifier = Modifier.fillMaxWidth(), singleLine = true,
        visualTransformation = if (password) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None)
}

@Composable
private fun PrimaryButton(label: String, disabled: Boolean, onClick: () -> Unit) {
    Button(onClick = onClick, enabled = !disabled, modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(14.dp)) {
        Text(label, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun DarkCard(title: String, detail: String) {
    Card(colors = CardDefaults.cardColors(containerColor = Ink), shape = RoundedCornerShape(24.dp)) {
        Column(Modifier.fillMaxWidth().padding(22.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Text(title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text(detail, color = Color(0xFFD4E2DE), fontSize = 13.sp)
        }
    }
}

@Composable
private fun InfoCard(title: String, value: String, detail: String) {
    Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.fillMaxWidth().padding(17.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(title, color = Muted, fontSize = 12.sp)
            Text(value, color = Ink, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Text(detail, color = Muted, fontSize = 11.sp)
        }
    }
}
