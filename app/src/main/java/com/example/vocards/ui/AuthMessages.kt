package com.example.vocards.ui

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthException

/** Pure mapping so it can be unit-tested without Firebase. */
fun authErrorMessageFor(code: String?, rawMessage: String?, isNetwork: Boolean): String {
    if (isNetwork) return "No internet connection. Check your network and try again."
    val raw = rawMessage.orEmpty()
    return when (code) {
        "ERROR_INVALID_EMAIL" -> "That email address is not valid."
        "ERROR_WRONG_PASSWORD", "ERROR_INVALID_CREDENTIAL", "ERROR_USER_NOT_FOUND" ->
            "Email or password is incorrect. If you are new, choose Create account."
        "ERROR_EMAIL_ALREADY_IN_USE" -> "This email already has an account. Choose Sign in instead."
        "ERROR_WEAK_PASSWORD" -> "Password is too weak. Use at least 6 characters."
        "ERROR_USER_DISABLED" -> "This account has been disabled."
        "ERROR_TOO_MANY_REQUESTS" -> "Too many attempts. Please wait a few minutes and try again."
        "ERROR_OPERATION_NOT_ALLOWED" -> "Email sign-in is not enabled for this app yet."
        else -> when {
            isRateLimitedText(raw) ->
                "Too many requests from this device. Please wait about 5 minutes before trying again."
            raw.contains("CONFIGURATION_NOT_FOUND") || raw.contains("OPERATION_NOT_ALLOWED") ->
                "Email sign-in is not enabled for this app yet."
            raw.contains("network", ignoreCase = true) -> "No internet connection. Check your network and try again."
            raw.isNotBlank() -> raw
            else -> "Something went wrong. Please try again."
        }
    }
}

fun isRateLimitedText(raw: String?): Boolean {
    val text = raw.orEmpty()
    return text.contains("blocked all requests", ignoreCase = true) ||
        text.contains("unusual activity", ignoreCase = true) ||
        text.contains("TOO_MANY_ATTEMPTS", ignoreCase = true) ||
        text.contains("too many requests", ignoreCase = true)
}

fun isRateLimited(e: Exception?): Boolean =
    (e as? FirebaseAuthException)?.errorCode == "ERROR_TOO_MANY_REQUESTS" || isRateLimitedText(e?.message)

fun authErrorMessage(e: Exception?): String = authErrorMessageFor(
    code = (e as? FirebaseAuthException)?.errorCode,
    rawMessage = e?.message,
    isNetwork = e is FirebaseNetworkException
)
