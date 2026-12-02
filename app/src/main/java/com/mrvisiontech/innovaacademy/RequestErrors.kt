package com.mrvisiontech.innovaacademy

// Never expose raw server bodies, tokens or URLs in user-facing errors.
internal fun safeRequestMessage(error: Exception, fallback: String): String = when(error) {
 is java.net.SocketTimeoutException -> "Connection timed out. Refresh before retrying a write."
 is java.net.UnknownHostException -> "Server unavailable. Check your internet connection."
 is javax.net.ssl.SSLException -> "Secure connection failed. Check your network and device time."
 is HttpFailure -> when(error.status) {
  401 -> "Session expired. Sign in again."
  403 -> "Access denied. Check account permissions."
  413 -> "File is too large."
  429 -> "Too many requests. Wait before retrying."
  in 500..599 -> "Server unavailable. Refresh before retrying a write."
  else -> "Request rejected (HTTP ${error.status}). $fallback"
 }
 else -> fallback
}
