package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import com.example.R
import com.example.auth.LocalAccountManager
import com.example.engine.ChineloVectorIcon
import com.example.engine.Horror3DMenuBackdrop
import com.example.engine.TurntableCharacter3D
import com.example.model.NpcType
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoopIndigo
import com.example.ui.theme.HorrorBorder
import com.example.ui.theme.HorrorCard
import com.example.ui.theme.HorrorObsidian
import com.example.ui.theme.HorrorSurface
import com.example.ui.theme.HorrorVoid
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.OswaldFontFamily
import com.example.ui.theme.PhosphorCyan
import com.example.ui.theme.PhosphorGreen
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VhsRed
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun getWebClientId(context: Context): String {
    return try {
        val resId = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
        if (resId != 0) context.getString(resId) else ""
    } catch (_: Exception) {
        ""
    }
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    if (Firebase.auth.currentUser != null || LocalAccountManager.getInstance(context).activeSession.value != null) {
        onAuthSuccess()
        return
    }
    val clientId = getWebClientId(context)
    if (clientId.isBlank() || clientId == "placeholder" || clientId.startsWith("000000000000-")) {
        onUnauthenticated()
        return
    }
    val activity = context.findActivity() ?: run {
        onUnauthenticated()
        return
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()

    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {}
) {
    val clientId = getWebClientId(context)
    if (clientId.isBlank() || clientId == "placeholder" || clientId.startsWith("000000000000-")) {
        onAuthError("Configuração Google Sign-In ausente. Use Criar Conta ou Entrar sem Google acima.")
        return
    }
    val activity = context.findActivity()
    if (activity == null) {
        onAuthError("Não foi possível abrir o seletor Google nesta tela. Use Criar Conta / Login acima.")
        return
    }

    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val primaryRequest = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    scope.launch {
        try {
            val cred = try {
                credentialManager.getCredential(activity, primaryRequest).credential
            } catch (cancel: GetCredentialCancellationException) {
                throw cancel
            } catch (primaryErr: GetCredentialException) {
                Log.w("Auth", "Primary Google Sign-In failed, trying fallback GoogleIdOption: ${primaryErr.message}")
                val fallbackOption = GetGoogleIdOption.Builder()
                    .setFilterByAuthorizedAccounts(false)
                    .setServerClientId(clientId)
                    .setAutoSelectEnabled(false)
                    .build()
                val fallbackRequest = GetCredentialRequest.Builder()
                    .addCredentialOption(fallbackOption)
                    .build()
                credentialManager.getCredential(activity, fallbackRequest).credential
            }

            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                LocalAccountManager.getInstance(context).logout()
                onAuthSuccess()
            } else {
                onAuthError("Tipo de credencial inesperado. Tente Criar Conta / Login local acima.")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "Google Sign-In cancelled or dismissed: ${e.message}", e)
            onAuthCancelled()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In failed", e)
            val raw = e.localizedMessage.orEmpty()
            val friendly = when {
                raw.contains("16:") || raw.contains("Cannot find a matching credential", ignoreCase = true) ||
                    raw.contains("NoCredentialException", ignoreCase = true) ->
                    "Nenhuma conta Google disponível ou autorizada neste celular/emulador. Use Criar Conta / Entrar sem Google acima!"
                raw.contains("10:") || raw.contains("DEVELOPER_ERROR", ignoreCase = true) ->
                    "Assinatura SHA-1 do APK não autorizada no Google Sign-In. Use Criar Conta / Entrar sem Google acima!"
                else ->
                    "Falha no Google ($raw). Você pode entrar normalmente usando Criar Conta ou Entrar sem Google!"
            }
            onAuthError(friendly)
        }
    }
}

fun signOutFromFirebase(
    context: Context,
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    LocalAccountManager.getInstance(context).logout()
    scope.launch {
        withContext(NonCancellable) {
            try {
                if (Firebase.auth.currentUser != null) {
                    credentialManager.clearCredentialState(ClearCredentialStateRequest())
                }
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                if (Firebase.auth.currentUser != null) {
                    Firebase.auth.signOut()
                }
                onSignOutComplete()
            }
        }
    }
}

@Composable
fun AuthScreen(onAuthSuccess: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    val localAccountManager = remember { LocalAccountManager.getInstance(context) }

    var isGoogleLoading by remember { mutableStateOf(false) }
    var isRegisterMode by remember { mutableStateOf(false) }
    var usernameInput by remember { mutableStateOf("") }
    var passwordInput by remember { mutableStateOf("") }
    var confirmPasswordInput by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = onAuthSuccess,
            onUnauthenticated = {},
            scope = scope
        )
    }

    val handleLocalSubmit: () -> Unit = {
        errorMsg = null
        val res = if (isRegisterMode) {
            localAccountManager.registerAccount(
                rawUsername = usernameInput,
                password = passwordInput,
                confirmPassword = confirmPasswordInput
            )
        } else {
            localAccountManager.loginAccount(
                rawUsername = usernameInput,
                password = passwordInput
            )
        }
        res.onSuccess {
            onAuthSuccess()
        }.onFailure { err ->
            errorMsg = err.localizedMessage ?: "Falha na autenticação local."
        }
    }

    val handleGoogleSignIn: () -> Unit = {
        errorMsg = null
        isGoogleLoading = true
        onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                isGoogleLoading = false
                onAuthSuccess()
            },
            onAuthError = { msg ->
                isGoogleLoading = false
                errorMsg = msg
            },
            scope = scope,
            onAuthCancelled = {
                isGoogleLoading = false
            }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(HorrorVoid),
        contentAlignment = Alignment.Center
    ) {
        Horror3DMenuBackdrop(accentColor = VhsRed)

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            val isWide = maxWidth >= 640.dp
            Card(
                colors = CardDefaults.cardColors(containerColor = HorrorObsidian.copy(alpha = 0.92f)),
                border = BorderStroke(1.5.dp, VhsRed.copy(alpha = 0.72f)),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.widthIn(max = 860.dp)
            ) {
                if (isWide) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AuthDioramaCard(modifier = Modifier.weight(0.85f).height(340.dp))
                        Column(
                            modifier = Modifier
                                .weight(1.25f)
                                .verticalScroll(rememberScrollState())
                        ) {
                            AuthTerminalColumn(
                                isGoogleLoading = isGoogleLoading,
                                isRegisterMode = isRegisterMode,
                                usernameInput = usernameInput,
                                passwordInput = passwordInput,
                                confirmPasswordInput = confirmPasswordInput,
                                showPassword = showPassword,
                                errorMsg = errorMsg,
                                onToggleMode = { register ->
                                    isRegisterMode = register
                                    errorMsg = null
                                },
                                onUsernameChange = { usernameInput = it },
                                onPasswordChange = { passwordInput = it },
                                onConfirmPasswordChange = { confirmPasswordInput = it },
                                onToggleShowPassword = { showPassword = !showPassword },
                                onLocalSubmit = handleLocalSubmit,
                                onGoogleSignIn = handleGoogleSignIn,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .padding(18.dp)
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        AuthDioramaCard(modifier = Modifier.fillMaxWidth().height(168.dp))
                        AuthTerminalColumn(
                            isGoogleLoading = isGoogleLoading,
                            isRegisterMode = isRegisterMode,
                            usernameInput = usernameInput,
                            passwordInput = passwordInput,
                            confirmPasswordInput = confirmPasswordInput,
                            showPassword = showPassword,
                            errorMsg = errorMsg,
                            onToggleMode = { register ->
                                isRegisterMode = register
                                errorMsg = null
                            },
                            onUsernameChange = { usernameInput = it },
                            onPasswordChange = { passwordInput = it },
                            onConfirmPasswordChange = { confirmPasswordInput = it },
                            onToggleShowPassword = { showPassword = !showPassword },
                            onLocalSubmit = handleLocalSubmit,
                            onGoogleSignIn = handleGoogleSignIn,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AuthDioramaCard(modifier: Modifier = Modifier) {
    Card(
        colors = CardDefaults.cardColors(containerColor = HorrorSurface.copy(alpha = 0.85f)),
        border = BorderStroke(1.dp, HorrorBorder),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            TurntableCharacter3D(
                type = NpcType.MOM,
                autoSpinSpeed = 0.016f,
                isRunning = true,
                modifier = Modifier.fillMaxSize()
            )
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp)
                    .background(HorrorVoid.copy(alpha = 0.78f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(VhsRed))
                Text(
                    text = "MODELO 3D • MÃE",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = VhsRed
                )
            }
            Text(
                text = "ARRASTE PARA GIRAR 360°",
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 9.sp,
                color = PhosphorCyan,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(8.dp)
                    .background(HorrorVoid.copy(alpha = 0.75f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }
    }
}

@Composable
private fun AuthTerminalColumn(
    isGoogleLoading: Boolean,
    isRegisterMode: Boolean,
    usernameInput: String,
    passwordInput: String,
    confirmPasswordInput: String,
    showPassword: Boolean,
    errorMsg: String?,
    onToggleMode: (Boolean) -> Unit,
    onUsernameChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onConfirmPasswordChange: (String) -> Unit,
    onToggleShowPassword: () -> Unit,
    onLocalSubmit: () -> Unit,
    onGoogleSignIn: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ChineloVectorIcon(size = 34.dp)
            Text(
                text = "TRÊS DA MANHÃ NA MÃE",
                fontFamily = OswaldFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 24.sp,
                color = TextPrimary
            )
        }

        Text(
            text = "ENTRE COM SUA CONTA OU CRIE UM PERFIL SEM GOOGLE",
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 10.sp,
            color = PhosphorCyan,
            textAlign = TextAlign.Center
        )

        // Login / Criar Conta Tabs
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = { onToggleMode(false) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (!isRegisterMode) CoopIndigo else HorrorCard
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("tab_login_button")
            ) {
                Text(
                    text = "ENTRAR (LOGIN)",
                    fontFamily = OswaldFontFamily,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
            }
            Button(
                onClick = { onToggleMode(true) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isRegisterMode) PhosphorGreen.copy(alpha = 0.85f) else HorrorCard
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("tab_register_button")
            ) {
                Text(
                    text = "CRIAR CONTA",
                    fontFamily = OswaldFontFamily,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isRegisterMode) HorrorVoid else TextPrimary
                )
            }
        }

        val fieldColors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = PhosphorCyan,
            unfocusedBorderColor = HorrorBorder,
            focusedTextColor = TextPrimary,
            unfocusedTextColor = TextPrimary,
            focusedLabelColor = PhosphorCyan,
            unfocusedLabelColor = TextSecondary
        )

        OutlinedTextField(
            value = usernameInput,
            onValueChange = onUsernameChange,
            label = { Text("Nome de Usuário") },
            placeholder = { Text("Ex: Sobrevivente03") },
            leadingIcon = { Icon(Icons.Default.Person, contentDescription = null, tint = PhosphorCyan) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            colors = fieldColors,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("local_username_input")
        )

        OutlinedTextField(
            value = passwordInput,
            onValueChange = onPasswordChange,
            label = { Text("Senha") },
            placeholder = { Text("Mínimo 4 caracteres") },
            leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null, tint = PhosphorCyan) },
            trailingIcon = {
                TextButton(
                    onClick = onToggleShowPassword,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text(
                        text = if (showPassword) "OCULTAR" else "VER",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.sp,
                        color = PhosphorCyan
                    )
                }
            },
            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                imeAction = if (isRegisterMode) ImeAction.Next else ImeAction.Done
            ),
            singleLine = true,
            colors = fieldColors,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("local_password_input")
        )

        if (isRegisterMode) {
            OutlinedTextField(
                value = confirmPasswordInput,
                onValueChange = onConfirmPasswordChange,
                label = { Text("Confirmar Senha") },
                leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null, tint = PhosphorGreen) },
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done
                ),
                singleLine = true,
                colors = fieldColors,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("local_confirm_password_input")
            )
        }

        errorMsg?.let { err ->
            Card(
                colors = CardDefaults.cardColors(containerColor = HorrorSurface),
                border = BorderStroke(1.dp, AmberWarning),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = err,
                    color = AmberWarning,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        Button(
            onClick = onLocalSubmit,
            enabled = !isGoogleLoading,
            colors = ButtonDefaults.buttonColors(containerColor = VhsRed),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("local_auth_submit_button")
        ) {
            Icon(
                imageVector = Icons.Default.Person,
                contentDescription = null,
                tint = TextPrimary
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (isRegisterMode) "CRIAR CONTA E JOGAR" else "ENTRAR SEM GOOGLE",
                fontFamily = OswaldFontFamily,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            HorizontalDivider(modifier = Modifier.weight(1f), color = HorrorBorder)
            Text(
                text = "OU NUVEM GOOGLE",
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 10.sp,
                color = TextSecondary
            )
            HorizontalDivider(modifier = Modifier.weight(1f), color = HorrorBorder)
        }

        OutlinedButton(
            onClick = onGoogleSignIn,
            enabled = !isGoogleLoading,
            border = BorderStroke(1.dp, PhosphorCyan.copy(alpha = 0.7f)),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("google_sign_in_button")
        ) {
            if (isGoogleLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = PhosphorCyan,
                    strokeWidth = 2.dp
                )
            } else {
                Icon(
                    imageVector = Icons.Default.AccountCircle,
                    contentDescription = "Entrar com Google",
                    tint = PhosphorCyan
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "ENTRAR COM CONTA GOOGLE",
                    fontFamily = OswaldFontFamily,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = PhosphorCyan
                )
            }
        }

        Text(
            text = "CONTA LOCAL: SOLO + LAN WI-FI • CONTA GOOGLE: SALAS ONLINE NA NUVEM",
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 9.sp,
            color = PhosphorGreen,
            textAlign = TextAlign.Center
        )
    }
}
