package com.example.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType {
    CREATE,
    UPDATE,
    DELETE,
    LIST,
    GET,
    WRITE,
}

fun handleFirestoreError(
    error: Throwable,
    operationType: OperationType,
    path: String?,
): Throwable {
    val auth = Firebase.auth
    val user = auth.currentUser

    val providerArray = JSONArray().apply {
        user?.providerData?.forEach { info ->
            put(
                JSONObject().apply {
                    put("providerId", info.providerId)
                    put("displayName", info.displayName)
                    put("email", info.email)
                    put("photoUrl", info.photoUrl?.toString())
                },
            )
        }
    }

    val errorJson = JSONObject().apply {
        put("error", error.message ?: error.toString())
        put("code", (error as? FirebaseFirestoreException)?.code?.name ?: "UNKNOWN")
        put("operationType", operationType.name.lowercase())
        put("path", path ?: JSONObject.NULL)
        put(
            "authInfo",
            JSONObject().apply {
                put("userId", user?.uid ?: JSONObject.NULL)
                put("email", user?.email ?: JSONObject.NULL)
                put("emailVerified", user?.isEmailVerified ?: false)
                put("isAnonymous", user?.isAnonymous ?: false)
                put("providerInfo", providerArray)
            },
        )
    }.toString()

    Log.e("FirestoreError", errorJson, error)
    return IllegalStateException(
        when ((error as? FirebaseFirestoreException)?.code) {
            FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                "Cloud sync permission denied. Please check your sign-in and try again."
            FirebaseFirestoreException.Code.UNAVAILABLE ->
                "Cloud database temporarily unavailable. Check your connection."
            else -> error.localizedMessage ?: "Cloud sync failed."
        },
        error,
    )
}
