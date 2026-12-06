package com.example.data

import android.content.Context
import com.example.models.FirebaseConfigStatus

object FirebaseConfigInspector {
    fun inspect(context: Context): FirebaseConfigStatus {
        val resources = context.resources
        val pkg = context.packageName
        val hasGoogleAppId = hasNonEmptyStringResource(resources, "google_app_id", pkg)
        val hasWebClientId = hasNonEmptyStringResource(resources, "default_web_client_id", pkg)
        val hasDbId = hasNonEmptyStringResource(resources, "firestore_database_id", pkg)
        return FirebaseConfigStatus(
            isConfigured = hasGoogleAppId && hasWebClientId,
            hasGoogleAppId = hasGoogleAppId,
            hasWebClientId = hasWebClientId,
            hasFirestoreDatabaseId = hasDbId
        )
    }

    private fun hasNonEmptyStringResource(
        resources: android.content.res.Resources,
        name: String,
        packageName: String
    ): Boolean {
        val resId = resources.getIdentifier(name, "string", packageName)
        if (resId == 0) return false
        return try {
            resources.getString(resId).isNotBlank()
        } catch (_: Exception) {
            false
        }
    }
}
