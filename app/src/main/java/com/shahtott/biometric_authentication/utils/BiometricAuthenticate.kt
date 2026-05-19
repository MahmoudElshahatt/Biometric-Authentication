package com.shahtott.biometric_authentication.utils

import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.View
import android.widget.Toast
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity


fun FragmentActivity.authenticate(
    onSuccess: ((BiometricPrompt.AuthenticationResult) -> Unit)? = null,
) {
    val biometricManager = BiometricManager.from(this)
    when (biometricManager.canAuthenticate(BIOMETRIC_STRONG)) {
        BiometricManager.BIOMETRIC_SUCCESS -> {
            // Authenticate using biometrics
            val prompt = createBiometricPrompt(onSuccess)
            prompt.authenticate(createStrongPromptInfo())
        }

        BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE -> {
            Toast.makeText(this, "Biometric hardware is missing", Toast.LENGTH_SHORT).show()
        }

        BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE -> {
            Toast.makeText(this, "Biometric is currently unavailable", Toast.LENGTH_SHORT)
                .show()
        }

        BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> {
            Toast.makeText(
                this,
                "Enrolling in biometrics that your app accepts",
                Toast.LENGTH_SHORT,
            ).show()
            // Prompt user to enroll
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val enrollIntent = Intent(Settings.ACTION_BIOMETRIC_ENROLL).apply {
                    putExtra(
                        Settings.EXTRA_BIOMETRIC_AUTHENTICATORS_ALLOWED,
                        BIOMETRIC_STRONG or DEVICE_CREDENTIAL
                    )
                }
                this.startActivityForResult(enrollIntent, 1333)
            }
        }
    }
}

private fun FragmentActivity.createBiometricPrompt(
    onSuccess: ((BiometricPrompt.AuthenticationResult) -> Unit)?,
): BiometricPrompt {
    val callback = object : BiometricPrompt.AuthenticationCallback() {
        override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
            super.onAuthenticationError(errorCode, errString)
            if (errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON) {
                window.decorView.post {
                    authenticateWithDeviceCredential(onSuccess)
                }
            }
        }

        override fun onAuthenticationFailed() {
            super.onAuthenticationFailed()
            Toast.makeText(
                this@createBiometricPrompt,
                "Unknown authentication error",
                Toast.LENGTH_SHORT
            ).show()
        }

        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
            super.onAuthenticationSucceeded(result)
            window.decorView.successHaptic()
            onSuccess?.invoke(result)
        }
    }

    val executor = ContextCompat.getMainExecutor(this)
    return BiometricPrompt(this@createBiometricPrompt, executor, callback)
}

private fun View.successHaptic() {
    val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        HapticFeedbackConstants.CONFIRM
    } else {
        HapticFeedbackConstants.VIRTUAL_KEY
    }
    performHapticFeedback(constant)
}

private fun createStrongPromptInfo(): BiometricPrompt.PromptInfo =
    BiometricPrompt.PromptInfo.Builder()
        .setTitle("Authenticate with biometrics")
        .setAllowedAuthenticators(BIOMETRIC_STRONG)
        .setConfirmationRequired(false)
        .setNegativeButtonText("Use pattern / PIN")
        .build()

private fun FragmentActivity.authenticateWithDeviceCredential(
    onSuccess: ((BiometricPrompt.AuthenticationResult) -> Unit)?,
) {
    // DEVICE_CREDENTIAL as the sole authenticator is supported on API 30+.
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
        Toast.makeText(this, "Pattern fallback requires Android 11+", Toast.LENGTH_SHORT).show()
        return
    }
    val info = BiometricPrompt.PromptInfo.Builder()
        .setTitle("Authenticate with pattern / PIN")
        .setAllowedAuthenticators(DEVICE_CREDENTIAL)
        .setConfirmationRequired(false)
        .build()
    createBiometricPrompt(onSuccess).authenticate(info)
}