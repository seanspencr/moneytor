package com.diggeysoft.moneytor.platform

import android.app.Activity
import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.diggeysoft.moneytor.domain.gateway.AuthGateway
import com.diggeysoft.moneytor.domain.model.AuthUser
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import java.lang.ref.WeakReference

class AndroidAuthGateway(
    private val appContext: Context,
) : AuthGateway {
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
    private var activityRef: WeakReference<Activity>? = null

    private val _currentUser = MutableStateFlow(auth.currentUser?.toAuthUser())
    override val currentUser: StateFlow<AuthUser?> = _currentUser.asStateFlow()

    private val _isAuthReady = MutableStateFlow(false)
    override val isAuthReady: StateFlow<Boolean> = _isAuthReady.asStateFlow()

    override val supportsGoogleSignIn: Boolean = true

    private val authStateListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        _currentUser.value = firebaseAuth.currentUser?.toAuthUser()
        _isAuthReady.value = true
    }

    init {
        auth.addAuthStateListener(authStateListener)
    }

    fun attachActivity(activity: Activity?) {
        activityRef = activity?.let { WeakReference(it) }
    }

    override suspend fun signInWithEmail(email: String, password: String): Result<AuthUser> =
        runCatching {
            val result = auth.signInWithEmailAndPassword(email, password).await()
            val user = result.user?.toAuthUser()
                ?: error("Akun Firebase tidak ditemukan setelah login.")
            _currentUser.value = user
            user
        }

    override suspend fun registerWithEmail(
        displayName: String,
        email: String,
        password: String,
    ): Result<AuthUser> = runCatching {
        val result = auth.createUserWithEmailAndPassword(email, password).await()
        val firebaseUser = result.user ?: error("Gagal membuat akun Firebase.")
        if (displayName.isNotBlank()) {
            val profileUpdates = UserProfileChangeRequest.Builder()
                .setDisplayName(displayName)
                .build()
            firebaseUser.updateProfile(profileUpdates).await()
        }
        val user = AuthUser(
            uid = firebaseUser.uid,
            email = firebaseUser.email.orEmpty(),
            displayName = displayName.ifBlank { firebaseUser.displayName.orEmpty() },
        )
        _currentUser.value = user
        user
    }

    override suspend fun signInWithGoogle(): Result<AuthUser> = runCatching {
        val activity = activityRef?.get()
            ?: error("Activity tidak tersedia untuk Google Sign-In.")
        val webClientId = resolveDefaultWebClientId()
            ?: error(
                "Google Sign-In belum dikonfigurasi di google-services.json. " +
                    "Aktifkan Google Sign-In + tambahkan SHA-1 debug di Firebase Console lalu perbarui google-services.json.",
            )

        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(false)
            .setServerClientId(webClientId)
            .setAutoSelectEnabled(false)
            .build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        val credentialManager = CredentialManager.create(activity)
        val response = try {
            credentialManager.getCredential(activity, request)
        } catch (_: GetCredentialCancellationException) {
            error("Login Google dibatalkan.")
        }

        val credential = response.credential
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
            val firebaseCredential =
                GoogleAuthProvider.getCredential(googleIdTokenCredential.idToken, null)
            val authResult = auth.signInWithCredential(firebaseCredential).await()
            val user = authResult.user?.toAuthUser()
                ?: error("Gagal masuk dengan akun Google.")
            _currentUser.value = user
            user
        } else {
            error("Tipe kredensial Google tidak dikenali.")
        }
    }

    override suspend fun signOut() {
        auth.signOut()
        _currentUser.value = null
    }

    private fun resolveDefaultWebClientId(): String? {
        val resId = appContext.resources.getIdentifier(
            "default_web_client_id",
            "string",
            appContext.packageName,
        )
        if (resId == 0) return null
        return runCatching { appContext.getString(resId) }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }
    }

    private fun FirebaseUser.toAuthUser(): AuthUser = AuthUser(
        uid = uid,
        email = email.orEmpty(),
        displayName = displayName.orEmpty(),
    )
}
