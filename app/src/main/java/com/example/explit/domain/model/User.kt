package com.example.explit.domain.model

import com.google.firebase.Timestamp

enum class AuthProvider(val value: String) {
    PASSWORD("PASSWORD"),
    GOOGLE("GOOGLE");

    companion object {
        fun fromValue(raw: String?): AuthProvider =
            entries.firstOrNull { it.value == raw } ?: PASSWORD
    }
}

data class User(
    val userId: String = "",
    val fullName: String = "",
    val email: String = "",
    val profilePhotoUrl: String? = null,
    val authProvider: String = AuthProvider.PASSWORD.value,
    val registrationDate: Timestamp? = null
)