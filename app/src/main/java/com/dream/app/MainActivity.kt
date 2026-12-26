package com.dream.app

import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

class MainActivity : FragmentActivity() {

    private var unlocked by mutableStateOf(false)
    private var lockMessage by mutableStateOf("")
    private var pinMode by mutableStateOf(false)
    private var privacy by mutableStateOf(false)
    private var authenticating = false
    private var stoppedAt = 0L

    private val openTree = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri == null) return@registerForActivityResult
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        try {
            contentResolver.takePersistableUriPermission(uri, flags)
            Store.updateDownloadTree(uri.toString())
        } catch (_: Exception) {
            Store.updateDownloadTree("")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Td.start(applicationContext)
        Locks.refresh(applicationContext)
        Downloads.launchPicker = { openTree.launch(null) }
        unlocked = !(Locks.pinOn || Locks.bioOn)
        setContent {
            TalegramTheme {
                Box(Modifier.fillMaxSize()) {
                    if (unlocked) {
                        DreamRoot()
                    } else {
                        LockScreen(
                            message = lockMessage,
                            pinMode = pinMode,
                            onUnlock = { onUnlockTapped() },
                            onPin = { submitPin(it) },
                            onCancelPin = { pinMode = false; lockMessage = "" },
                            onForgot = { recoverPin() }
                        )
                    }
                    if (privacy) PrivacyCover()
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        AppUpdates.maybeAutoCheck()
        Locks.refresh(applicationContext)
        if (unlocked && (Locks.pinOn || Locks.bioOn) && stoppedAt > 0 &&
            SystemClock.elapsedRealtime() - stoppedAt > 30_000
        ) {
            unlocked = false
            pinMode = false
            lockMessage = ""
        }
    }

    override fun onResume() {
        super.onResume()
        window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        privacy = false
    }

    override fun onPause() {
        if (Store.backgroundSecurity) {
            privacy = true
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        super.onPause()
    }

    override fun onStop() {
        super.onStop()
        if (!authenticating) stoppedAt = SystemClock.elapsedRealtime()
    }

    private fun onUnlockTapped() {
        Locks.refresh(this)
        when {
            Locks.bioOn -> startBiometric()
            Locks.pinOn -> { pinMode = true; lockMessage = "" }
            else -> grant()
        }
    }

    private fun submitPin(pin: String) {
        val until = Secure.pinFailures(this).second
        if (until > System.currentTimeMillis()) {
            lockMessage = "Too many attempts. Wait a moment."
            return
        }
        if (Secure.checkPin(this, pin)) {
            Secure.notePinSuccess(this)
            grant()
        } else {
            val lockedUntil = Secure.notePinFailure(this)
            lockMessage = if (lockedUntil > 0) "Too many attempts. Wait a moment." else "Wrong PIN"
        }
    }

    private fun grant() {
        authenticating = false
        pinMode = false
        lockMessage = ""
        stoppedAt = 0L
        unlocked = true
    }

    private fun startBiometric() {
        if (authenticating) return
        val can = BiometricManager.from(this).canAuthenticate(BIOMETRIC_WEAK)
        if (can != BiometricManager.BIOMETRIC_SUCCESS) {
            if (Locks.pinOn) {
                pinMode = true
                lockMessage = bioUnavailable(can)
            } else if (can == BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED ||
                can == BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE
            ) {
                Secure.setBiometric(this, false)
                Locks.refresh(this)
                lockMessage = "Biometrics are not available, so biometric lock was turned off."
                grant()
            } else {
                lockMessage = bioUnavailable(can)
            }
            return
        }
        authenticating = true
        val prompt = BiometricPrompt(
            this,
            ContextCompat.getMainExecutor(this),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    grant()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    authenticating = false
                    when (errorCode) {
                        BiometricPrompt.ERROR_NEGATIVE_BUTTON, BiometricPrompt.ERROR_USER_CANCELED -> {
                            if (Locks.pinOn) {
                                pinMode = true
                                lockMessage = ""
                            } else lockMessage = "Locked"
                        }
                        BiometricPrompt.ERROR_NO_BIOMETRICS, BiometricPrompt.ERROR_HW_NOT_PRESENT -> {
                            if (Locks.pinOn) {
                                pinMode = true
                                lockMessage = errString.toString()
                            } else {
                                Secure.setBiometric(this@MainActivity, false)
                                Locks.refresh(this@MainActivity)
                                lockMessage = "Biometrics are not available, so biometric lock was turned off."
                                grant()
                            }
                        }
                        else -> lockMessage = errString.toString()
                    }
                }
            }
        )
        val builder = BiometricPrompt.PromptInfo.Builder()
            .setTitle(APP_NAME)
            .setSubtitle("Unlock to continue")
            .setAllowedAuthenticators(BIOMETRIC_WEAK)
        if (Locks.pinOn) builder.setNegativeButtonText("Use PIN") else builder.setNegativeButtonText("Cancel")
        prompt.authenticate(builder.build())
    }

    private fun recoverPin() {
        if (BiometricManager.from(this).canAuthenticate(DEVICE_CREDENTIAL) != BiometricManager.BIOMETRIC_SUCCESS) {
            lockMessage = "Set a screen lock in phone settings to reset the PIN. The PIN cannot be shown."
            return
        }
        authenticating = true
        val prompt = BiometricPrompt(
            this,
            ContextCompat.getMainExecutor(this),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    Secure.clearPin(this@MainActivity)
                    Locks.refresh(this@MainActivity)
                    lockMessage = "PIN removed. You can set a new one in Settings."
                    grant()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    authenticating = false
                    lockMessage = errString.toString()
                }
            }
        )
        prompt.authenticate(
            BiometricPrompt.PromptInfo.Builder()
                .setTitle(APP_NAME)
                .setSubtitle("Confirm your phone screen lock to reset the app PIN")
                .setAllowedAuthenticators(DEVICE_CREDENTIAL)
                .build()
        )
    }

    private fun bioUnavailable(code: Int): String = when (code) {
        BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> "No fingerprint or face is enrolled in phone settings."
        BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE -> "This phone has no biometric hardware."
        BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE -> "Biometric hardware is unavailable right now."
        else -> "Biometric unlock is not available on this phone."
    }
}

@androidx.compose.runtime.Composable
private fun PrivacyCover() {
    val pal = LocalPalette.current
    Box(Modifier.fillMaxSize().background(pal.background), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Mark()
            Text(APP_NAME, color = pal.text)
            Text("Content hidden", color = pal.secondary)
        }
    }
}
