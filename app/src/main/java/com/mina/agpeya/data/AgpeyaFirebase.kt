package com.mina.agpeya.data

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.mina.agpeya.R

data class FirebaseClientConfig(val projectId: String, val applicationId: String, val apiKey: String)

object AgpeyaFirebase {
    // Keep this name: Firebase Auth persists the anonymous event host per app name.
    private const val APP_NAME = "prayer-events"

    fun config(context: Context): FirebaseClientConfig? {
        val project = context.getString(R.string.events_firebase_project_id)
        val application = context.getString(R.string.events_firebase_application_id)
        val apiKey = context.getString(R.string.events_firebase_api_key)
        return if (listOf(project, application, apiKey).any(String::isBlank)) null
        else FirebaseClientConfig(project, application, apiKey)
    }

    fun app(context: Context): FirebaseApp? {
        val config = config(context) ?: return null
        return synchronized(AgpeyaFirebase::class.java) {
            FirebaseApp.getApps(context).firstOrNull { it.name == APP_NAME }
                ?: FirebaseApp.initializeApp(
                    context.applicationContext,
                    FirebaseOptions.Builder().setProjectId(config.projectId)
                        .setApplicationId(config.applicationId).setApiKey(config.apiKey).build(),
                    APP_NAME,
                )
        }
    }
}
