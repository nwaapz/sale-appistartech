package com.salesclient.payamesh

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.salesclient.payamesh.ui.theme.پرتالنمایندگانTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            پرتالنمایندگانTheme {
                SalesClientApp()
            }
        }
    }
}

@Composable
private fun SalesClientApp() {
    val context = LocalContext.current
    val repository = remember { SalesAuthRepository(context) }
    var loggedInUser by remember { mutableStateOf(repository.cachedUser()) }
    var isSyncing by remember { mutableStateOf(false) }
    var syncProgress by remember { mutableStateOf(0f) }
    var syncMessage by remember { mutableStateOf("آماده‌سازی اطلاعات") }
    var syncError by remember { mutableStateOf<String?>(null) }
    var sessionNotice by remember { mutableStateOf<String?>(null) }

    fun onLoggedIn(user: SalesUser) {
        sessionNotice = null
        loggedInUser = user
    }

    androidx.compose.runtime.LaunchedEffect(loggedInUser?.id) {
        val currentUser = loggedInUser
        if (currentUser != null) {
            repository.restoreSession().onSuccess { liveUser ->
                if (liveUser == null || liveUser.id != currentUser.id) {
                    repository.invalidateSession()
                    sessionNotice = "نشست سرور منقضی شده است. لطفاً دوباره وارد شوید؛ سبد خرید شما محفوظ است."
                    loggedInUser = null
                }
            }.onFailure { error ->
                if (error is SalesSessionExpiredException) {
                    repository.invalidateSession()
                    sessionNotice = error.message
                    loggedInUser = null
                }
            }
        }
        if (loggedInUser != null && !repository.hasInitialDataCache()) {
            isSyncing = true
            syncError = null
            val result = repository.syncInitialData { completed, total, message ->
                withContext(Dispatchers.Main.immediate) {
                    syncProgress = if (total == 0) 0f else completed.toFloat() / total.toFloat()
                    syncMessage = message
                }
            }
            result.exceptionOrNull()?.let { syncError = it.message ?: "بارگذاری اطلاعات انجام نشد" }
            isSyncing = false
        }
    }

    Surface(
        modifier = androidx.compose.ui.Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        if (loggedInUser == null) {
            LoginScreen(onLoggedIn = ::onLoggedIn)
        } else {
            SalesHomeScreen(repository, onSessionExpired = {
                repository.invalidateSession()
                sessionNotice = "نشست سرور منقضی شده است. لطفاً دوباره وارد شوید؛ سبد خرید شما محفوظ است."
                loggedInUser = null
            })
        }
    }

    if (isSyncing || syncError != null) {
        AlertDialog(
            onDismissRequest = { if (!isSyncing) syncError = null },
            title = { Text(if (isSyncing) "در حال بارگذاری اطلاعات" else "خطا در بارگذاری") },
            text = {
                Column {
                    if (isSyncing) {
                        LinearProgressIndicator(
                            progress = { syncProgress.coerceIn(0f, 1f) },
                            modifier = androidx.compose.ui.Modifier.fillMaxWidth(),
                        )
                        Spacer(androidx.compose.ui.Modifier.height(12.dp))
                        Text(syncMessage)
                        Spacer(androidx.compose.ui.Modifier.height(8.dp))
                        Text("این بارگذاری فقط یک‌بار انجام می‌شود")
                    } else {
                        Text(syncError.orEmpty())
                    }
                }
            },
            confirmButton = {
                if (!isSyncing) TextButton(onClick = { syncError = null }) { Text("باشه") }
            },
        )
    }
    if (sessionNotice != null) AlertDialog(
        onDismissRequest = { sessionNotice = null },
        title = { Text("ورود دوباره") },
        text = { Text(sessionNotice.orEmpty()) },
        confirmButton = { TextButton(onClick = { sessionNotice = null }) { Text("باشه") } },
    )
}
