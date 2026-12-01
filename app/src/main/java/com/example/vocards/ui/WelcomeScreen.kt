package com.example.vocards.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.vocards.R
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun WelcomeScreen(onContinue: (String) -> Unit) {
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    
    // Safely get Firebase Instance
    val auth: FirebaseAuth? = remember {
        try {
            FirebaseAuth.getInstance()
        } catch (e: Exception) {
            null
        }
    }

    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var step by remember { mutableIntStateOf(0) } // 0: Intro, 1: Auth, 2: Verification Wait
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var infoMessage by remember { mutableStateOf<String?>(null) }
    var resendCooldown by remember { mutableIntStateOf(0) }
    LaunchedEffect(resendCooldown) {
        if (resendCooldown > 0) {
            delay(1000)
            resendCooldown -= 1
        }
    }
    var isRegister by remember { mutableStateOf(false) }
    val context = LocalContext.current

    val scope = rememberCoroutineScope()
    val webClientId = stringResource(R.string.default_web_client_id)

    fun signInWithGoogle() {
        isLoading = true
        errorMessage = null
        scope.launch {
            when (val result = GoogleSignInHelper.signIn(context, webClientId)) {
                is GoogleSignInResult.Success -> {
                    val credential = GoogleAuthProvider.getCredential(result.idToken, null)
                    val firebaseAuth = auth
                    if (firebaseAuth == null) {
                        onContinue(result.email ?: "User")
                    } else {
                        firebaseAuth.signInWithCredential(credential).addOnCompleteListener { authTask ->
                            if (authTask.isSuccessful) {
                                onContinue(result.email ?: firebaseAuth.currentUser?.email ?: "User")
                            } else {
                                errorMessage = authTask.exception?.message
                                isLoading = false
                            }
                        }
                    }
                }
                is GoogleSignInResult.Cancelled -> isLoading = false
                is GoogleSignInResult.Failure -> {
                    errorMessage = result.message
                    isLoading = false
                }
            }
        }
    }

    fun signInWithBrowser() {
        val activity = context as? android.app.Activity
        val firebaseAuth = auth
        if (activity == null || firebaseAuth == null) {
            errorMessage = "Browser sign-in is unavailable right now."
            return
        }
        isLoading = true
        errorMessage = null
        val provider = com.google.firebase.auth.OAuthProvider.newBuilder("google.com").build()
        firebaseAuth.startActivityForSignInWithProvider(activity, provider)
            .addOnSuccessListener { result ->
                onContinue(result.user?.email ?: "User")
            }
            .addOnFailureListener { e ->
                errorMessage = e.message
                isLoading = false
            }
    }

    fun submitEmail() {
        val firebaseAuth = auth
        val mail = email.trim()
        if (firebaseAuth == null) {
            errorMessage = "Sign-in is unavailable right now. Please try again later."
            return
        }
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(mail).matches()) {
            errorMessage = "Enter a valid email address."
            return
        }
        email = mail
        isLoading = true
        errorMessage = null
        infoMessage = null
        if (isRegister) {
            firebaseAuth.createUserWithEmailAndPassword(mail, password).addOnCompleteListener { task ->
                isLoading = false
                if (task.isSuccessful) {
                    task.result.user?.sendEmailVerification()
                    step = 2
                } else {
                    errorMessage = authErrorMessage(task.exception)
                }
            }
        } else {
            firebaseAuth.signInWithEmailAndPassword(mail, password).addOnCompleteListener { task ->
                isLoading = false
                if (task.isSuccessful) {
                    if (firebaseAuth.currentUser?.isEmailVerified == true) onContinue(mail) else step = 2
                } else {
                    errorMessage = authErrorMessage(task.exception)
                }
            }
        }
    }

    fun sendReset() {
        val mail = email.trim()
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(mail).matches()) {
            errorMessage = "Enter your email above first."
            return
        }
        errorMessage = null
        auth?.sendPasswordResetEmail(mail)?.addOnCompleteListener { task ->
            if (task.isSuccessful) infoMessage = "If an account exists for $mail, a reset link was sent."
            else errorMessage = authErrorMessage(task.exception)
        }
    }

    fun resendVerification() {
        if (resendCooldown > 0) return
        errorMessage = null
        infoMessage = null
        resendCooldown = 60
        auth?.currentUser?.sendEmailVerification()?.addOnCompleteListener { task ->
            if (task.isSuccessful) {
                infoMessage = "Verification email sent again. Check your spam folder too."
            } else {
                errorMessage = authErrorMessage(task.exception)
                if (isRateLimited(task.exception)) resendCooldown = 300
            }
        }
    }

    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(colors = listOf(Color(0xFF1FC8A5), Color(0xFF0A4F9E))))
            .systemBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(24.dp).verticalScroll(rememberScrollState())
        ) {
            when (step) {
                0 -> {
                    Spacer(Modifier.height(12.dp))
                    Box(
                        modifier = Modifier.size(130.dp).scale(pulseScale).clip(RoundedCornerShape(40.dp)).background(Color.White),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(R.drawable.ic_quizee_mark),
                            contentDescription = "Quizee logo",
                            modifier = Modifier.size(80.dp)
                        )
                    }
                    Spacer(Modifier.height(48.dp))
                    Text("Quizee", fontSize = 60.sp, fontWeight = FontWeight.Black, color = Color.White)
                    Text("Your Smart Learning Companion", fontSize = 18.sp, color = Color.White.copy(alpha = 0.9f), textAlign = TextAlign.Center)
                    Spacer(Modifier.height(48.dp))
                    Card(colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.2f)), shape = RoundedCornerShape(24.dp)) {
                        Column(Modifier.padding(20.dp)) {
                            Text("Fast & Effective", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                            Spacer(Modifier.height(8.dp))
                            Text("Mastering new topics quickly is key to success. Quizee uses AI to make learning 10x more effective.", color = Color.White.copy(alpha = 0.9f))
                        }
                    }
                    Spacer(Modifier.height(60.dp))
                    Button(
                        onClick = { step = 1 },
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF2563EB)),
                        modifier = Modifier.fillMaxWidth().height(64.dp),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Text("Start Your Journey", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }
                }
                1 -> {
                    Text("Welcome aboard!", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold, color = Color.White)
                    Text("Sign in to continue your mission.", color = Color.White.copy(alpha = 0.8f))
                    Spacer(Modifier.height(48.dp))

                    if (isLoading) {
                        CircularProgressIndicator(color = Color.White)
                    } else {
                        Button(
                            onClick = { signInWithGoogle() },
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                            modifier = Modifier.fillMaxWidth().height(56.dp),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Text("Sign in with Google", fontWeight = FontWeight.Bold)
                        }
                        TextButton(onClick = { signInWithBrowser() }) {
                            Text("Continue in browser", color = Color.White)
                        }

                        Spacer(Modifier.height(16.dp))
                        Text("OR", color = Color.White.copy(alpha = 0.5f), fontSize = 12.sp)
                        Spacer(Modifier.height(16.dp))

                        OutlinedTextField(
                            value = email, onValueChange = { email = it },
                            label = { Text("Email Address", color = Color.White) },
                            modifier = Modifier.fillMaxWidth(),
                            leadingIcon = { Icon(Icons.Default.Email, null, tint = Color.White) },
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedBorderColor = Color.White, unfocusedBorderColor = Color.White.copy(alpha = 0.5f)),
                            singleLine = true
                        )
                        Spacer(Modifier.height(16.dp))
                        OutlinedTextField(
                            value = password, onValueChange = { password = it },
                            label = { Text("Password", color = Color.White) },
                            modifier = Modifier.fillMaxWidth(),
                            leadingIcon = { Icon(Icons.Default.Lock, null, tint = Color.White) },
                            trailingIcon = {
                                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                    Icon(imageVector = if (passwordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff, contentDescription = null, tint = Color.White)
                                }
                            },
                            shape = RoundedCornerShape(16.dp),
                            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedBorderColor = Color.White, unfocusedBorderColor = Color.White.copy(alpha = 0.5f)),
                            singleLine = true
                        )
                        if (errorMessage != null) {
                            Text(text = errorMessage!!, color = Color(0xFFFFE0E0), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp))
                        }
                        if (infoMessage != null) {
                            Text(text = infoMessage!!, color = Color.White, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp))
                        }
                        Spacer(Modifier.height(24.dp))
                        Button(
                            onClick = { submitEmail() },
                            enabled = email.isNotBlank() && password.length >= 6,
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF0A4F9E)),
                            modifier = Modifier.fillMaxWidth().height(60.dp),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Text(if (isRegister) "Create account" else "Sign in", fontWeight = FontWeight.Bold)
                        }
                        TextButton(onClick = { isRegister = !isRegister; errorMessage = null; infoMessage = null }) {
                            Text(
                                if (isRegister) "Already have an account? Sign in" else "New here? Create an account",
                                color = Color.White
                            )
                        }
                        if (!isRegister) {
                            TextButton(onClick = { sendReset() }) { Text("Forgot password?", color = Color.White.copy(alpha = 0.8f)) }
                        }
                    }
                }
                2 -> {
                    Icon(imageVector = Icons.Default.MarkEmailRead, contentDescription = null, modifier = Modifier.size(100.dp), tint = Color.White)
                    Spacer(Modifier.height(24.dp))
                    Text("Verify your Email", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = Color.White)
                    Text("We sent a link to:\n$email", color = Color.White.copy(alpha = 0.8f), textAlign = TextAlign.Center)
                    Spacer(Modifier.height(48.dp))
                    Button(
                        onClick = {
                            isLoading = true
                            errorMessage = null
                            auth?.currentUser?.reload()?.addOnCompleteListener {
                                isLoading = false
                                if (auth.currentUser?.isEmailVerified == true) onContinue(email)
                                else errorMessage = "Not verified yet. Check your inbox and spam folder."
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF0A4F9E)),
                        modifier = Modifier.fillMaxWidth().height(56.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text("I've Verified", fontWeight = FontWeight.Bold)
                    }
                    TextButton(onClick = { resendVerification() }, enabled = resendCooldown == 0) {
                        Text(
                            if (resendCooldown > 0) "Resend email in ${resendCooldown}s" else "Resend email",
                            color = Color.White.copy(alpha = if (resendCooldown > 0) 0.6f else 1f)
                        )
                    }
                    TextButton(onClick = { step = 1; errorMessage = null; infoMessage = null; auth?.signOut() }) {
                        Text("Use a different email", color = Color.White.copy(alpha = 0.8f))
                    }
                    if (errorMessage != null) Text(text = errorMessage!!, color = Color(0xFFFFE0E0), modifier = Modifier.padding(top = 8.dp))
                    if (infoMessage != null) Text(text = infoMessage!!, color = Color.White, modifier = Modifier.padding(top = 8.dp))
                }
            }
        }
    }
}
