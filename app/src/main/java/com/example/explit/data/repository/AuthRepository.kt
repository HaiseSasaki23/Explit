package com.example.explit.data.repository

import com.example.explit.data.firebase.FirestoreCollections
import com.example.explit.domain.model.AuthProvider
import com.example.explit.domain.model.User
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.userProfileChangeRequest
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class AuthRepository(
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore
) {
    private val usersCollection = firestore.collection(FirestoreCollections.USERS)

    /**
     * Emits the currently signed-in [FirebaseUser] (or null when logged out) in real time.
     */
    val authStateFlow: Flow<FirebaseUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            trySend(firebaseAuth.currentUser)
        }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    val currentUser: FirebaseUser?
        get() = auth.currentUser

    /**
     * Streams the logged-in user's Firestore profile document in real time.
     */
    fun observeUserProfile(userId: String): Flow<User?> = callbackFlow {
        val registration = usersCollection.document(userId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(null)
                    return@addSnapshotListener
                }
                val user = snapshot?.toObject(User::class.java)
                trySend(user)
            }
        awaitClose { registration.remove() }
    }

    suspend fun registerWithEmail(
        fullName: String,
        email: String,
        password: String
    ): Result<User> {
        return try {
            val cleanName = fullName.trim()
            val cleanEmail = email.trim().lowercase()

            val authResult = auth.createUserWithEmailAndPassword(cleanEmail, password).await()
            val firebaseUser = authResult.user
                ?: return Result.failure(IllegalStateException("Account created, but user session was null."))

            // Update Firebase Auth display name
            val profileUpdates = userProfileChangeRequest {
                displayName = cleanName
            }
            firebaseUser.updateProfile(profileUpdates).await()

            // Create Firestore profile (never store passwords!)
            val user = ensureUserProfileExists(
                firebaseUser = firebaseUser,
                overrideName = cleanName,
                provider = AuthProvider.PASSWORD
            )
            Result.success(user)
        } catch (e: Exception) {
            Result.failure(Exception(mapFirebaseAuthError(e), e))
        }
    }

    suspend fun loginWithEmail(email: String, password: String): Result<User> {
        return try {
            val cleanEmail = email.trim().lowercase()
            val authResult = auth.signInWithEmailAndPassword(cleanEmail, password).await()
            val firebaseUser = authResult.user
                ?: return Result.failure(IllegalStateException("Sign-in succeeded, but user session was null."))

            val user = ensureUserProfileExists(
                firebaseUser = firebaseUser,
                overrideName = null,
                provider = AuthProvider.PASSWORD
            )
            Result.success(user)
        } catch (e: Exception) {
            Result.failure(Exception(mapFirebaseAuthError(e), e))
        }
    }

    suspend fun signInWithGoogleIdToken(idToken: String): Result<User> {
        return try {
            val credential = GoogleAuthProvider.getCredential(idToken, null)
            val authResult = auth.signInWithCredential(credential).await()
            val firebaseUser = authResult.user
                ?: return Result.failure(IllegalStateException("Google sign-in failed to return a user."))

            val user = ensureUserProfileExists(
                firebaseUser = firebaseUser,
                overrideName = null,
                provider = AuthProvider.GOOGLE
            )
            Result.success(user)
        } catch (e: Exception) {
            Result.failure(Exception(mapFirebaseAuthError(e), e))
        }
    }

    suspend fun sendPasswordResetEmail(email: String): Result<Unit> {
        return try {
            auth.sendPasswordResetEmail(email.trim().lowercase()).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(Exception(mapFirebaseAuthError(e), e))
        }
    }

    fun logout() {
        auth.signOut()
    }

    /**
     * Creates a user document in `users/{uid}` only if one does not already exist.
     * Prevents duplicate profiles on repeated sign-ins.
     */
    private suspend fun ensureUserProfileExists(
        firebaseUser: FirebaseUser,
        overrideName: String?,
        provider: AuthProvider
    ): User {
        val docRef = usersCollection.document(firebaseUser.uid)
        val existingSnapshot = docRef.get().await()

        if (existingSnapshot.exists()) {
            val existingUser = existingSnapshot.toObject(User::class.java)
            if (existingUser != null) {
                // Backfill profile photo if user previously had none and Google provides one
                val googlePhoto = firebaseUser.photoUrl?.toString()
                if (existingUser.profilePhotoUrl.isNullOrBlank() && !googlePhoto.isNullOrBlank()) {
                    docRef.update("profilePhotoUrl", googlePhoto).await()
                    return existingUser.copy(profilePhotoUrl = googlePhoto)
                }
                return existingUser
            }
        }

        val resolvedName = overrideName?.takeIf { it.isNotBlank() }
            ?: firebaseUser.displayName?.takeIf { it.isNotBlank() }
            ?: firebaseUser.email?.substringBefore("@")
            ?: "Explit Student"

        val resolvedEmail = firebaseUser.email?.lowercase().orEmpty()
        val photoUrl = firebaseUser.photoUrl?.toString()

        val payload = hashMapOf(
            "userId" to firebaseUser.uid,
            "fullName" to resolvedName,
            "email" to resolvedEmail,
            "profilePhotoUrl" to photoUrl,
            "authProvider" to provider.value,
            "registrationDate" to FieldValue.serverTimestamp()
        )

        docRef.set(payload).await()

        return User(
            userId = firebaseUser.uid,
            fullName = resolvedName,
            email = resolvedEmail,
            profilePhotoUrl = photoUrl,
            authProvider = provider.value
        )
    }

    private fun mapFirebaseAuthError(e: Exception): String {
        return when (e) {
            is FirebaseAuthWeakPasswordException ->
                "Password is too weak. Please use at least 6 characters."
            is FirebaseAuthInvalidCredentialsException ->
                "Invalid email address or password. Please check and try again."
            is FirebaseAuthInvalidUserException ->
                "No account found with that email address."
            is FirebaseAuthUserCollisionException ->
                "An account already exists with this email using a different sign-in method."
            else -> e.localizedMessage ?: "Authentication failed. Please check your connection and try again."
        }
    }
}