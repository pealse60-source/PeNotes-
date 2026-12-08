package com.penotes.app.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class AuthRepository private constructor() {

    private val auth: FirebaseAuth = FirebaseAuth.getInstance()

    private val firestore: FirebaseFirestore by lazy { FirebaseFirestore.getInstance() }

    /** Currently signed-in Firebase user id, available synchronously once restored. */
    val currentUserId: String?
        get() = auth.currentUser?.uid

    /** Emits the current user every time the authentication state changes. */
    val authState: Flow<FirebaseUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            trySend(firebaseAuth.currentUser)
        }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    suspend fun signIn(email: String, password: String) {
        val result = auth.signInWithEmailAndPassword(email, password).await()
        // A failed profile sync must not turn a successful sign-in into an error;
        // the auth-state listener retries it on the next session.
        result.user?.let { runCatching { ensureUserProfile(it) } }
    }

    suspend fun signUp(email: String, password: String, name: String) {
        val result = auth.createUserWithEmailAndPassword(email, password).await()
        val user = result.user ?: return
        val displayName = name.trim().ifEmpty { email.trim().substringBefore('@') }

        runCatching {
            user.updateProfile(
                UserProfileChangeRequest.Builder()
                    .setDisplayName(displayName)
                    .build()
            ).await()
        }
        runCatching { saveUserProfile(user.uid, email, displayName) }
    }

    fun signOut() {
        auth.signOut()
    }

    /**
     * Makes sure a `users/{uid}` document exists. Called on every sign-in so
     * accounts created before sharing was introduced also become searchable.
     */
    suspend fun ensureUserProfile(user: FirebaseUser) {
        val email = user.email ?: return
        val document = firestore.collection(COLLECTION_USERS)
            .document(user.uid)
            .get()
            .await()
        if (document.exists()) return

        val displayName = user.displayName
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: email.substringBefore('@')
        saveUserProfile(user.uid, email, displayName)
    }

    /** Finds the uid of a registered user by email, or null when absent. */
    suspend fun findUserUidByEmail(email: String): String? {
        val normalized = normalizeEmail(email)
        if (normalized.isEmpty()) return null

        val snapshot = firestore.collection(COLLECTION_USERS)
            .whereEqualTo(FIELD_EMAIL, normalized)
            .limit(1)
            .get()
            .await()
        return snapshot.documents.firstOrNull()?.id
    }

    private suspend fun saveUserProfile(uid: String, email: String, name: String) {
        val data = mapOf(
            FIELD_UID to uid,
            FIELD_EMAIL to normalizeEmail(email),
            FIELD_NAME to name.trim()
        )
        firestore.collection(COLLECTION_USERS).document(uid).set(data).await()
    }

    private fun normalizeEmail(email: String): String = email.trim().lowercase()

    companion object {
        private const val COLLECTION_USERS = "users"
        private const val FIELD_UID = "uid"
        private const val FIELD_EMAIL = "email"
        private const val FIELD_NAME = "name"

        @Volatile
        private var instance: AuthRepository? = null

        fun getInstance(): AuthRepository =
            instance ?: synchronized(this) {
                instance ?: AuthRepository().also { instance = it }
            }
    }
}
