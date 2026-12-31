package app.budget.et

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.hardware.biometrics.BiometricManager.Authenticators
import android.hardware.biometrics.BiometricPrompt
import android.os.CancellationSignal
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/**
 * Whether the screens are locked. It protects the screens only: the database key does not need a
 * fingerprint, or no message could be saved while the phone is locked.
 *
 * Times are from a clock that keeps running during sleep and that nobody can set.
 */
class Lock {
    /** A newly started app is locked until [onReturn] or [open] says otherwise. */
    var isLocked by mutableStateOf(true)
        private set
    private var leftAt: Long? = null

    fun onLeave(now: Long) {
        leftAt = now
    }

    fun onReturn(isOn: Boolean, now: Long) {
        val left = leftAt
        leftAt = null
        if (!isOn) isLocked = false else if (left != null && now - left > MAY_BE_AWAY) isLocked = true
    }

    fun open() {
        isLocked = false
    }

    companion object {
        /** Long enough to look something up in another app. */
        const val MAY_BE_AWAY = 60_000L

        /** For the whole app, so turning the phone does not lock it. */
        val app = Lock()
    }
}

/** Without a screen lock on the phone, there is nothing to unlock with. */
fun canLock(context: Context): Boolean = context.getSystemService(KeyguardManager::class.java).isDeviceSecure

/** Asks for a fingerprint, or the PIN, pattern or password of the phone. */
fun Activity.confirmOwner(title: String, onProblem: (String) -> Unit = {}, onConfirmed: () -> Unit) {
    val answer = object : BiometricPrompt.AuthenticationCallback() {
        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onConfirmed()

        override fun onAuthenticationError(code: Int, message: CharSequence) {
            val wasClosed = code == BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED || code == BiometricPrompt.BIOMETRIC_ERROR_CANCELED
            if (!wasClosed) onProblem(message.toString())
        }
    }
    BiometricPrompt.Builder(this)
        .setTitle(title)
        .setAllowedAuthenticators(Authenticators.BIOMETRIC_STRONG or Authenticators.DEVICE_CREDENTIAL)
        .setConfirmationRequired(false)
        .build()
        .authenticate(CancellationSignal(), mainExecutor, answer)
}

@Composable
fun LockScreen(problem: String?, onUnlock: () -> Unit) = BudgetTheme {
    SystemBars()
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier.padding(32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(painterResource(R.drawable.ic_lock), null, Modifier.size(56.dp), tint = MaterialTheme.colorScheme.primary)
            Text("Budget is locked", Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineLarge, textAlign = TextAlign.Center)
            Text(problem ?: "Use your fingerprint or the phone's PIN.", textAlign = TextAlign.Center)
            Button(onUnlock) { Text("Unlock") }
        }
    }
}
