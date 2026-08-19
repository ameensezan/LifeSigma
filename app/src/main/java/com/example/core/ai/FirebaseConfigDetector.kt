package com.example.core.ai

import android.content.Context
import com.google.firebase.FirebaseApp

/**
 * Diagnostic detector for Firebase and Google Services configurations.
 * Ensures clean runtime detection of google-services.json absence without throwing unhandled exceptions.
 */
object FirebaseConfigDetector {

    const val MISSING_GOOGLE_SERVICES_MESSAGE = "Firebase is not configured: google-services.json is missing."

    /**
     * Safely checks if Firebase has been initialized in the current runtime.
     */
    fun isFirebaseInitialized(context: Context? = null): Boolean {
        return try {
            if (context != null) {
                FirebaseApp.getApps(context).isNotEmpty()
            } else {
                FirebaseApp.getInstance()
                true
            }
        } catch (e: Throwable) {
            false
        }
    }

    /**
     * Checks if google-services.json string resources were compiled into the application bundle.
     */
    fun isGoogleServicesJsonPresent(context: Context? = null): Boolean {
        return try {
            if (context != null) {
                val resId = context.resources.getIdentifier("google_app_id", "string", context.packageName)
                if (resId != 0 && context.getString(resId).isNotBlank()) {
                    return true
                }
                FirebaseApp.getApps(context).isNotEmpty()
            } else {
                try {
                    FirebaseApp.getInstance()
                    true
                } catch (e: Throwable) {
                    false
                }
            }
        } catch (e: Throwable) {
            false
        }
    }

    /**
     * Evaluates the current runtime AI provider state.
     */
    fun getProviderState(context: Context? = null): AIProviderState {
        return if (!isGoogleServicesJsonPresent(context) && !isFirebaseInitialized(context)) {
            AIProviderState.UNCONFIGURED
        } else if (!isFirebaseInitialized(context)) {
            AIProviderState.INITIALIZING
        } else {
            AIProviderState.CLOUD_READY
        }
    }

    /**
     * Classifies exceptions into structured error categories for cloud diagnostics.
     */
    fun classifyError(throwable: Throwable?): CloudErrorCategory {
        if (throwable == null) return CloudErrorCategory.NONE
        val msg = throwable.message?.lowercase() ?: ""
        val type = throwable.javaClass.simpleName.lowercase()

        return when {
            msg.contains("resource exhausted") || msg.contains("429") || msg.contains("quota") || msg.contains("rate limit") || type.contains("quota") ->
                CloudErrorCategory.RATE_LIMIT
            msg.contains("google-services.json") || msg.contains("not initialized") || msg.contains("unconfigured") ->
                CloudErrorCategory.FIREBASE_UNCONFIGURED
            msg.contains("appcheck") || msg.contains("app-check") || msg.contains("attestation") || type.contains("appcheck") ->
                CloudErrorCategory.APP_CHECK_ERROR
            msg.contains("unauthenticated") || msg.contains("401") || msg.contains("auth") || msg.contains("api key") ->
                CloudErrorCategory.AUTHENTICATION_ERROR
            msg.contains("permission") || msg.contains("403") || msg.contains("denied") ->
                CloudErrorCategory.PERMISSION_ERROR
            msg.contains("not found") || msg.contains("404") || msg.contains("model_not_found") ->
                CloudErrorCategory.MODEL_NOT_FOUND
            msg.contains("timeout") || type.contains("timeout") || type.contains("timeoutexception") ->
                CloudErrorCategory.TIMEOUT
            msg.contains("network") || msg.contains("unknownhost") || msg.contains("connect") || type.contains("ioexception") ->
                CloudErrorCategory.NETWORK_ERROR
            msg.contains("json") || msg.contains("parse") || msg.contains("syntax") ->
                CloudErrorCategory.INVALID_RESPONSE
            else ->
                CloudErrorCategory.UNKNOWN_ERROR
        }
    }
}
