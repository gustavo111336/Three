package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.auth.LocalAccountManager
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CreditsScreen
import com.example.ui.screens.GameOverScreen
import com.example.ui.screens.MainGameUI
import com.example.ui.screens.MainMenuScreen
import com.example.ui.screens.MultiplayerLobbyScreen
import com.example.ui.screens.MultiplayerSetupScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TutorialScreen
import com.example.ui.screens.WinScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.viewmodel.GameViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

private data class ActiveUserSession(
    val uid: String,
    val displayName: String,
    val isGoogleAccount: Boolean
)

private fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth -> trySend(auth.currentUser) }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                val context = LocalContext.current
                val localAccountManager = remember { LocalAccountManager.getInstance(context) }
                val firebaseUser by remember { Firebase.auth.authStateFlow() }
                    .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)
                val localUser by localAccountManager.activeSession.collectAsStateWithLifecycle()

                val session = when {
                    firebaseUser != null -> ActiveUserSession(
                        uid = firebaseUser!!.uid,
                        displayName = firebaseUser!!.displayName ?: firebaseUser!!.email ?: "Sobrevivente",
                        isGoogleAccount = true
                    )
                    localUser != null -> ActiveUserSession(
                        uid = localUser!!.uid,
                        displayName = localUser!!.username,
                        isGoogleAccount = false
                    )
                    else -> null
                }

                if (session == null) {
                    AuthScreen(onAuthSuccess = {})
                } else {
                    key(session.uid) {
                        val gameViewModel: GameViewModel = viewModel(
                            key = session.uid,
                            factory = GameViewModel.factory(
                                userId = session.uid,
                                userName = session.displayName,
                                isGoogleUser = session.isGoogleAccount
                            )
                        )
                        ThreeOClockApp(gameViewModel = gameViewModel)
                    }
                }
            }
        }
    }
}

@Composable
fun ThreeOClockApp(gameViewModel: GameViewModel) {
    val state by gameViewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted && state.currentView == "IN_GAME") {
            gameViewModel.startVoiceDetection(true)
        }
    }

    LaunchedEffect(state.currentView, state.isGameOver, state.hasWon) {
        if (state.currentView == "IN_GAME" && !state.isGameOver && !state.hasWon) {
            val hasMic = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (hasMic) {
                gameViewModel.startVoiceDetection(true)
            } else {
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        } else {
            gameViewModel.stopVoiceDetection()
        }
    }

    BackHandler(enabled = state.currentView != "MAIN_MENU") {
        when (state.currentView) {
            "MULTIPLAYER_LOBBY" -> gameViewModel.navigateTo("MULTIPLAYER_SETUP")
            else -> gameViewModel.navigateTo("MAIN_MENU")
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        when {
            state.isGameOver -> GameOverScreen(state = state, viewModel = gameViewModel)
            state.hasWon -> WinScreen(state = state, viewModel = gameViewModel)
            state.currentView == "MAIN_MENU" -> MainMenuScreen(state = state, viewModel = gameViewModel)
            state.currentView == "SETTINGS" -> SettingsScreen(state = state, viewModel = gameViewModel)
            state.currentView == "CREDITS" -> CreditsScreen(viewModel = gameViewModel)
            state.currentView == "TUTORIAL" -> TutorialScreen(state = state, viewModel = gameViewModel)
            state.currentView == "MULTIPLAYER_SETUP" -> MultiplayerSetupScreen(state = state, viewModel = gameViewModel)
            state.currentView == "MULTIPLAYER_LOBBY" -> MultiplayerLobbyScreen(state = state, viewModel = gameViewModel)
            state.currentView == "IN_GAME" -> MainGameUI(state = state, viewModel = gameViewModel)
            else -> MainMenuScreen(state = state, viewModel = gameViewModel)
        }
    }
}
