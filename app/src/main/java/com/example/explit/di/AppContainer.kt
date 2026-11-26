package com.example.explit.di

import com.example.explit.data.repository.AuthRepository
import com.example.explit.data.repository.ExpenseRepository
import com.example.explit.data.repository.GroupRepository
import com.example.explit.data.repository.NotificationRepository
import com.example.explit.data.repository.SettlementRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.firestore.firestoreSettings

class AppContainer {

    val firebaseAuth: FirebaseAuth by lazy {
        FirebaseAuth.getInstance()
    }

    val firestore: FirebaseFirestore by lazy {
        FirebaseFirestore.getInstance().apply {
            firestoreSettings = firestoreSettings {
                setLocalCacheSettings(PersistentCacheSettings.newBuilder().build())
            }
        }
    }

    val notificationRepository: NotificationRepository by lazy {
        NotificationRepository(firestore = firestore)
    }

    val authRepository: AuthRepository by lazy {
        AuthRepository(auth = firebaseAuth, firestore = firestore)
    }

    val groupRepository: GroupRepository by lazy {
        GroupRepository(
            firestore = firestore,
            notificationRepository = notificationRepository
        )
    }

    val expenseRepository: ExpenseRepository by lazy {
        ExpenseRepository(
            firestore = firestore,
            notificationRepository = notificationRepository
        )
    }

    val settlementRepository: SettlementRepository by lazy {
        SettlementRepository(
            firestore = firestore,
            notificationRepository = notificationRepository
        )
    }
}