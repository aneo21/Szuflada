/*
 * Szuflada - an MP3 player for local files and OneDrive.
 * Copyright (C) 2026 aneo21
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 *
 * Additional permission under GNU GPL version 3 section 7
 *
 * If you modify this Program, or any covered work, by linking or combining it
 * with the Google Play services libraries (com.google.android.gms and
 * com.google.android.libraries.identity.googleid) or the Microsoft Display Mask
 * library (com.microsoft.device.display:display-mask), as used by the Microsoft
 * Authentication Library (MSAL), or with modified versions of those libraries,
 * containing parts covered by the terms of their respective licenses, the
 * licensors of this Program grant you additional permission to convey the
 * resulting work.
 */
package io.github.aneo21.szuflada.onedrive

import android.app.Activity
import android.content.Context
import com.microsoft.identity.client.AcquireTokenSilentParameters
import com.microsoft.identity.client.AuthenticationCallback
import com.microsoft.identity.client.IAccount
import com.microsoft.identity.client.IAuthenticationResult
import com.microsoft.identity.client.IPublicClientApplication
import com.microsoft.identity.client.ISingleAccountPublicClientApplication
import com.microsoft.identity.client.PublicClientApplication
import com.microsoft.identity.client.SignInParameters
import com.microsoft.identity.client.exception.MsalException
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

sealed interface OneDriveAccount {
    /** Not known yet, the sign-in library is still starting. */
    data object Unknown : OneDriveAccount

    data object SignedOut : OneDriveAccount

    data class SignedIn(val username: String) : OneDriveAccount
}

/** Signs in a personal Microsoft account and hands out access tokens for Microsoft Graph. */
@Singleton
class OneDriveAuth @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val mutex = Mutex()
    private var app: ISingleAccountPublicClientApplication? = null

    private val _account = MutableStateFlow<OneDriveAccount>(OneDriveAccount.Unknown)
    val account: StateFlow<OneDriveAccount> = _account.asStateFlow()

    /** Creates the MSAL client once and loads the signed-in account, if any. */
    suspend fun initialize() {
        mutex.withLock {
            if (app != null) return
            val created = suspendCancellableCoroutine { continuation ->
                PublicClientApplication.createSingleAccountPublicClientApplication(
                    context,
                    writeMsalConfig(context),
                    object : IPublicClientApplication.ISingleAccountApplicationCreatedListener {
                        override fun onCreated(application: ISingleAccountPublicClientApplication) {
                            continuation.resume(application)
                        }

                        override fun onError(exception: MsalException) {
                            continuation.resumeWithException(exception)
                        }
                    },
                )
            }
            app = created
            _account.value = currentAccount(created)
        }
    }

    private suspend fun currentAccount(application: ISingleAccountPublicClientApplication): OneDriveAccount =
        suspendCancellableCoroutine { continuation ->
            application.getCurrentAccountAsync(
                object : ISingleAccountPublicClientApplication.CurrentAccountCallback {
                    override fun onAccountLoaded(activeAccount: IAccount?) {
                        continuation.resume(
                            activeAccount?.let { OneDriveAccount.SignedIn(it.username) } ?: OneDriveAccount.SignedOut,
                        )
                    }

                    override fun onAccountChanged(priorAccount: IAccount?, currentAccount: IAccount?) {
                        _account.value =
                            currentAccount?.let { OneDriveAccount.SignedIn(it.username) } ?: OneDriveAccount.SignedOut
                    }

                    override fun onError(exception: MsalException) {
                        continuation.resumeWithException(exception)
                    }
                },
            )
        }

    /** Opens the Microsoft sign-in page. Throws [MsalException] on failure and on cancel. */
    suspend fun signIn(activity: Activity) {
        initialize()
        val application = checkNotNull(app)
        val result = suspendCancellableCoroutine<IAuthenticationResult> { continuation ->
            application.signIn(
                SignInParameters.builder()
                    .withActivity(activity)
                    .withScopes(SCOPES)
                    .withCallback(
                        object : AuthenticationCallback {
                            override fun onSuccess(authenticationResult: IAuthenticationResult) {
                                continuation.resume(authenticationResult)
                            }

                            override fun onError(exception: MsalException) {
                                continuation.resumeWithException(exception)
                            }

                            override fun onCancel() {
                                continuation.resumeWithException(SignInCancelled())
                            }
                        },
                    )
                    .build(),
            )
        }
        _account.value = OneDriveAccount.SignedIn(result.account.username)
    }

    suspend fun signOut() {
        initialize()
        val application = checkNotNull(app)
        suspendCancellableCoroutine { continuation ->
            application.signOut(
                object : ISingleAccountPublicClientApplication.SignOutCallback {
                    override fun onSignOut() {
                        continuation.resume(Unit)
                    }

                    override fun onError(exception: MsalException) {
                        continuation.resumeWithException(exception)
                    }
                },
            )
        }
        _account.value = OneDriveAccount.SignedOut
    }

    /** A valid access token, refreshed silently when needed. Call off the main thread is not required. */
    suspend fun accessToken(): String {
        initialize()
        val application = checkNotNull(app)
        return withContext(Dispatchers.IO) {
            val account = checkNotNull(application.currentAccount?.currentAccount) { "Not signed in" }
            val parameters = AcquireTokenSilentParameters.Builder()
                .forAccount(account)
                .fromAuthority(account.authority)
                .withScopes(SCOPES)
                .build()
            application.acquireTokenSilent(parameters).accessToken
        }
    }

    class SignInCancelled : Exception("Sign-in cancelled")

    private companion object {
        val SCOPES = listOf("Files.Read")
    }
}