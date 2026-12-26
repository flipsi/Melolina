package com.melolina.app.ui

import android.app.Activity
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import com.melolina.app.R

/** Asks for biometric authentication (or the device PIN). Without BiometricPrompt (API < 28) it just succeeds. */
class BiometricUnlock(private val activity: Activity) {
    private var authenticating = false

    fun authenticate(onSuccess: () -> Unit, onFailure: (String) -> Unit) {
        if (Build.VERSION.SDK_INT < 28) { // no BiometricPrompt available
            onSuccess()
            return
        }
        if (authenticating) return
        authenticating = true
        val builder = BiometricPrompt.Builder(activity).setTitle(activity.getString(R.string.auth_title))
        if (Build.VERSION.SDK_INT >= 30) {
            builder.setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_WEAK or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
            )
        } else {
            builder.setNegativeButton(activity.getString(R.string.auth_cancel), activity.mainExecutor) { _, _ -> }
        }
        builder.build().authenticate(CancellationSignal(), activity.mainExecutor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    authenticating = false
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    authenticating = false
                    onFailure(errString.toString())
                }
            })
    }
}
