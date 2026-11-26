package com.example.ui.screens

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.LocalCarWash
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.example.ui.components.DaylightCard
import com.example.ui.theme.CobaltContainer
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.CrispBorder
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CrimsonSurface
import com.example.ui.theme.DaylightCanvas
import com.example.ui.theme.DeepCobaltInk
import com.example.ui.theme.DeepNavyInk
import com.example.ui.theme.ElevatedTintSurface
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.EmeraldSurface
import com.example.ui.theme.PureCardSurface
import com.example.ui.theme.SlateSecondaryInk
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import com.google.firebase.auth.userProfileChangeRequest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private const val FIREBASE_AUTH_PROVIDERS_URL =
  "https://console.firebase.google.com/project/gen-lang-client-0207166127/authentication/providers"

@Composable
fun AuthScreen(
  onAuthSuccess: () -> Unit,
) {
  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(DaylightCanvas)
      .safeDrawingPadding()
      .padding(20.dp),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      modifier = Modifier
        .widthIn(max = 520.dp)
        .fillMaxWidth()
        .verticalScroll(rememberScrollState()),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = CobaltPrimary,
        ) {
          Icon(
            imageVector = Icons.Default.LocalCarWash,
            contentDescription = "WashBay logo",
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.padding(10.dp).size(26.dp),
          )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column {
          Text(
            text = "WashBay",
            style = MaterialTheme.typography.headlineMedium,
            color = DeepNavyInk,
          )
          Text(
            text = "Find & Book Carwashes Online",
            style = MaterialTheme.typography.bodyMedium,
            color = SlateSecondaryInk,
          )
        }
      }

      Spacer(modifier = Modifier.height(16.dp))

      Image(
        painter = painterResource(id = R.drawable.img_washbay_hero),
        contentDescription = "Sunlit modern carwash bay illustration",
        modifier = Modifier
          .fillMaxWidth()
          .height(165.dp)
          .clip(RoundedCornerShape(22.dp)),
        contentScale = ContentScale.Crop,
      )

      Spacer(modifier = Modifier.height(16.dp))

      AuthCardContent(
        isTeamAuth = false,
        onAuthSuccess = onAuthSuccess,
      )
    }
  }
}

@Composable
fun AuthCardContent(
  isTeamAuth: Boolean = false,
  subtitleOverride: String? = null,
  onAuthSuccess: () -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }

  var isRegisterMode by remember { mutableStateOf(false) }
  var fullName by remember { mutableStateOf("") }
  var email by remember { mutableStateOf("") }
  var password by remember { mutableStateOf("") }
  var showPassword by remember { mutableStateOf(false) }
  var isLoading by remember { mutableStateOf(false) }
  var isGoogleLoading by remember { mutableStateOf(false) }
  var errorMessage by remember { mutableStateOf<String?>(null) }
  var isProviderDisabledError by remember { mutableStateOf(false) }
  var statusMessage by remember { mutableStateOf<String?>(null) }
  var showResetDialog by remember { mutableStateOf(false) }

  val anyBusy = isLoading || isGoogleLoading

  Column(modifier = Modifier.fillMaxWidth()) {
    if (!isTeamAuth) {
      GoogleSignInButton(
        isLoading = isGoogleLoading,
        enabled = !anyBusy,
        onClick = {
          errorMessage = null
          isProviderDisabledError = false
          statusMessage = null
          isGoogleLoading = true
          onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
              isGoogleLoading = false
              onAuthSuccess()
            },
            onAuthError = { msg ->
              isGoogleLoading = false
              errorMessage = msg
            },
            scope = scope,
            onAuthCancelled = {
              isGoogleLoading = false
            },
          )
        },
      )

      Spacer(modifier = Modifier.height(14.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        HorizontalDivider(modifier = Modifier.weight(1f), color = CrispBorder)
        Text(
          text = "or continue with email",
          style = MaterialTheme.typography.labelMedium,
          color = SlateSecondaryInk,
          modifier = Modifier.padding(horizontal = 12.dp),
        )
        HorizontalDivider(modifier = Modifier.weight(1f), color = CrispBorder)
      }

      Spacer(modifier = Modifier.height(14.dp))
    }

    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
      SegmentedButton(
        selected = !isRegisterMode,
        onClick = {
          isRegisterMode = false
          errorMessage = null
          isProviderDisabledError = false
          statusMessage = null
        },
        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
        modifier = Modifier.testTag("auth_mode_signin"),
      ) {
        Text("Sign In")
      }
      SegmentedButton(
        selected = isRegisterMode,
        onClick = {
          isRegisterMode = true
          errorMessage = null
          isProviderDisabledError = false
          statusMessage = null
        },
        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
        modifier = Modifier.testTag("auth_mode_register"),
      ) {
        Text("Create Account")
      }
    }

    Spacer(modifier = Modifier.height(14.dp))

    DaylightCard {
      Text(
        text = when {
          isTeamAuth && isRegisterMode -> "Create team member account"
          isTeamAuth -> "Team member sign in"
          isRegisterMode -> "Create WashBay email account"
          else -> "Sign in with Email"
        },
        style = MaterialTheme.typography.titleLarge,
        color = DeepNavyInk,
      )
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = subtitleOverride ?: when {
          isTeamAuth && isRegisterMode ->
            "Register a manager or staff email account to set up or join your carwash workspace."
          isTeamAuth ->
            "Enter your manager or staff email and password to unlock shop controls."
          isRegisterMode ->
            "Sign up with your email to reserve bay slots and track your carwash requests."
          else ->
            "Sign in with your email and password to book a wash or view your bookings."
        },
        style = MaterialTheme.typography.bodySmall,
        color = SlateSecondaryInk,
      )
      Spacer(modifier = Modifier.height(14.dp))

      if (isRegisterMode) {
        OutlinedTextField(
          value = fullName,
          onValueChange = { fullName = it; errorMessage = null },
          label = { Text("Full Name *") },
          leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
          singleLine = true,
          keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
          modifier = Modifier.fillMaxWidth().testTag("auth_name_input"),
        )
        Spacer(modifier = Modifier.height(10.dp))
      }

      OutlinedTextField(
        value = email,
        onValueChange = {
          email = it
          errorMessage = null
          isProviderDisabledError = false
        },
        label = { Text("Email Address *") },
        placeholder = { Text("you@example.com") },
        leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
        modifier = Modifier.fillMaxWidth().testTag("auth_email_input"),
      )
      Spacer(modifier = Modifier.height(10.dp))

      OutlinedTextField(
        value = password,
        onValueChange = {
          password = it
          errorMessage = null
          isProviderDisabledError = false
        },
        label = { Text("Password *") },
        leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
        trailingIcon = {
          IconButton(
            onClick = { showPassword = !showPassword },
            modifier = Modifier.size(48.dp),
          ) {
            Icon(
              imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
              contentDescription = if (showPassword) "Hide password" else "Show password",
            )
          }
        },
        singleLine = true,
        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        supportingText = {
          if (isRegisterMode) Text("Minimum 6 characters")
        },
        modifier = Modifier.fillMaxWidth().testTag("auth_password_input"),
      )

      if (!isRegisterMode) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
          TextButton(
            onClick = { showResetDialog = true },
            modifier = Modifier.testTag("forgot_password_button"),
          ) {
            Text("Forgot Password?")
          }
        }
      }

      if (statusMessage != null) {
        Spacer(modifier = Modifier.height(8.dp))
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = EmeraldSurface,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = statusMessage.orEmpty(),
            style = MaterialTheme.typography.bodySmall,
            color = EmeraldGreen,
            modifier = Modifier.padding(12.dp),
          )
        }
      }

      if (isProviderDisabledError) {
        Spacer(modifier = Modifier.height(8.dp))
        FirebaseConsoleEnablementCallout(
          onOpenConsole = {
            openFirebaseConsoleProviders(
              context = context,
              onCopiedFallback = {
                statusMessage = "No browser found. Firebase Console link copied to clipboard."
              },
            )
          },
          onCopyLink = {
            copyConsoleUrlToClipboard(context)
            statusMessage = "Firebase Console link copied to clipboard."
          },
        )
      } else if (errorMessage != null) {
        Spacer(modifier = Modifier.height(8.dp))
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = CrimsonSurface,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = errorMessage.orEmpty(),
            style = MaterialTheme.typography.bodySmall,
            color = CrimsonAlert,
            modifier = Modifier.padding(12.dp),
          )
        }
      }

      Spacer(modifier = Modifier.height(14.dp))

      Button(
        onClick = {
          val cleanEmail = email.trim()
          val cleanName = fullName.trim()
          when {
            isRegisterMode && cleanName.isEmpty() -> errorMessage = "Enter your full name."
            cleanEmail.isEmpty() || !cleanEmail.contains("@") -> errorMessage = "Enter a valid email address."
            password.length < 6 -> errorMessage = "Password must be at least 6 characters."
            else -> {
              errorMessage = null
              isProviderDisabledError = false
              statusMessage = null
              isLoading = true
              scope.launch {
                try {
                  if (isRegisterMode) {
                    val result = Firebase.auth.createUserWithEmailAndPassword(cleanEmail, password).await()
                    val createdUser = result.user
                    if (createdUser != null) {
                      runCatching {
                        createdUser.updateProfile(
                          userProfileChangeRequest { displayName = cleanName.take(80) }
                        ).await()
                      }
                      runCatching { createdUser.sendEmailVerification().await() }
                    }
                  } else {
                    Firebase.auth.signInWithEmailAndPassword(cleanEmail, password).await()
                  }
                  isLoading = false
                  onAuthSuccess()
                } catch (e: Exception) {
                  Log.e("Auth", "Email authentication failed", e)
                  isLoading = false
                  if (isOperationNotAllowedError(e)) {
                    isProviderDisabledError = true
                  } else {
                    errorMessage = friendlyEmailAuthError(e)
                  }
                }
              }
            }
          }
        },
        enabled = !anyBusy,
        modifier = Modifier
          .fillMaxWidth()
          .height(54.dp)
          .testTag("email_auth_submit_button"),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = CobaltPrimary),
      ) {
        if (isLoading) {
          CircularProgressIndicator(
            modifier = Modifier.size(22.dp),
            color = MaterialTheme.colorScheme.onPrimary,
            strokeWidth = 2.5.dp,
          )
          Spacer(modifier = Modifier.width(10.dp))
          Text(if (isRegisterMode) "Creating account..." else "Signing in...")
        } else {
          Text(
            text = if (isRegisterMode) "Create Account" else "Sign In with Email",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
          )
        }
      }
    }
  }

  if (showResetDialog) {
    PasswordResetDialog(
      initialEmail = email.trim(),
      onDismiss = { showResetDialog = false },
      onSent = { targetEmail ->
        showResetDialog = false
        statusMessage = "Password reset link sent to $targetEmail"
      },
    )
  }
}

@Composable
fun GoogleSignInButton(
  isLoading: Boolean,
  enabled: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  OutlinedButton(
    onClick = onClick,
    enabled = enabled,
    shape = RoundedCornerShape(14.dp),
    border = BorderStroke(1.2.dp, CrispBorder),
    colors = ButtonDefaults.outlinedButtonColors(
      containerColor = PureCardSurface,
      contentColor = DeepNavyInk,
    ),
    modifier = modifier
      .fillMaxWidth()
      .height(52.dp)
      .testTag("google_signin_button"),
  ) {
    if (isLoading) {
      CircularProgressIndicator(
        modifier = Modifier.size(20.dp),
        color = CobaltPrimary,
        strokeWidth = 2.5.dp,
      )
      Spacer(modifier = Modifier.width(10.dp))
      Text(
        text = "Connecting Google...",
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
      )
    } else {
      Surface(
        shape = CircleShape,
        color = CobaltContainer,
        modifier = Modifier.size(26.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Text(
            text = "G",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.ExtraBold,
            color = DeepCobaltInk,
          )
        }
      }
      Spacer(modifier = Modifier.width(10.dp))
      Text(
        text = "Sign in with Google",
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = DeepNavyInk,
      )
    }
  }
}

@Composable
private fun FirebaseConsoleEnablementCallout(
  onOpenConsole: () -> Unit,
  onCopyLink: () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = CrimsonSurface,
    border = BorderStroke(1.dp, CrimsonAlert.copy(alpha = 0.25f)),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("firebase_console_callout"),
  ) {
    Column(
      modifier = Modifier.padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Text(
        text = "Enable Email/Password in Firebase Console",
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = CrimsonAlert,
      )
      Text(
        text = "1. Open project gen-lang-client-0207166127\n" +
          "2. Go to Authentication -> Sign-in method\n" +
          "3. Click Email/Password -> Enable -> Save, then retry here.",
        style = MaterialTheme.typography.bodySmall,
        color = DeepNavyInk,
      )
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Button(
          onClick = onOpenConsole,
          shape = RoundedCornerShape(10.dp),
          colors = ButtonDefaults.buttonColors(containerColor = CobaltPrimary),
          modifier = Modifier
            .weight(1f)
            .height(48.dp)
            .testTag("open_firebase_console_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text("Open Console", style = MaterialTheme.typography.labelLarge)
        }
        OutlinedButton(
          onClick = onCopyLink,
          shape = RoundedCornerShape(10.dp),
          colors = ButtonDefaults.outlinedButtonColors(
            containerColor = ElevatedTintSurface,
            contentColor = DeepNavyInk,
          ),
          modifier = Modifier
            .height(48.dp)
            .testTag("copy_console_url_button"),
        ) {
          Icon(
            imageVector = Icons.Default.ContentCopy,
            contentDescription = "Copy Firebase Console link",
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text("Copy", style = MaterialTheme.typography.labelLarge)
        }
      }
    }
  }
}

@Composable
private fun PasswordResetDialog(
  initialEmail: String,
  onDismiss: () -> Unit,
  onSent: (String) -> Unit,
) {
  val scope = rememberCoroutineScope()
  var resetEmail by remember { mutableStateOf(initialEmail) }
  var isSending by remember { mutableStateOf(false) }
  var error by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Reset Password") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "Enter your account email and we will send a password reset link.",
          style = MaterialTheme.typography.bodySmall,
          color = SlateSecondaryInk,
        )
        OutlinedTextField(
          value = resetEmail,
          onValueChange = { resetEmail = it; error = null },
          label = { Text("Email Address") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
          modifier = Modifier.fillMaxWidth().testTag("reset_email_input"),
        )
        if (error != null) {
          Text(error.orEmpty(), color = CrimsonAlert, style = MaterialTheme.typography.bodySmall)
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val clean = resetEmail.trim()
          if (clean.isEmpty() || !clean.contains("@")) {
            error = "Enter a valid email address."
          } else {
            isSending = true
            scope.launch {
              try {
                Firebase.auth.sendPasswordResetEmail(clean).await()
                isSending = false
                onSent(clean)
              } catch (e: Exception) {
                isSending = false
                error = friendlyEmailAuthError(e)
              }
            }
          }
        },
        enabled = !isSending,
        modifier = Modifier.testTag("send_reset_button"),
      ) {
        Text(if (isSending) "Sending..." else "Send Link")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}

fun onGoogleSignInClicked(
  context: Context,
  credentialManager: CredentialManager,
  onAuthSuccess: () -> Unit,
  onAuthError: (String) -> Unit,
  scope: CoroutineScope,
  onAuthCancelled: () -> Unit = {},
) {
  val clientId = try {
    context.getString(R.string.default_web_client_id)
  } catch (_: Exception) {
    onAuthError("Google Sign-In configuration missing: default_web_client_id not found.")
    return
  }
  val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
  val request = GetCredentialRequest.Builder()
    .addCredentialOption(signInOption)
    .build()
  val uiContext: Context = context.findActivity() ?: context

  scope.launch {
    try {
      val cred = credentialManager.getCredential(uiContext, request).credential
      if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
        val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
        Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
        onAuthSuccess()
      } else {
        onAuthError("Unexpected credential type returned by Google Sign-In.")
      }
    } catch (e: GetCredentialCancellationException) {
      Log.w("Auth", "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
      onAuthCancelled()
    } catch (e: NoCredentialException) {
      Log.w("Auth", "No Google credentials available on device: ${e.message}", e)
      onAuthError("No Google account is signed in on this device yet. Add a Google account or use Email/Password.")
    } catch (e: Exception) {
      Log.e("Auth", "Google Sign-In failed", e)
      onAuthError(e.localizedMessage ?: "Google Sign-In failed. Please try again.")
    }
  }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
  is Activity -> this
  is ContextWrapper -> baseContext.findActivity()
  else -> null
}

private fun openFirebaseConsoleProviders(
  context: Context,
  onCopiedFallback: () -> Unit,
) {
  try {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(FIREBASE_AUTH_PROVIDERS_URL)).apply {
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(intent)
  } catch (_: ActivityNotFoundException) {
    copyConsoleUrlToClipboard(context)
    onCopiedFallback()
  }
}

private fun copyConsoleUrlToClipboard(context: Context) {
  val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
  clipboard.setPrimaryClip(ClipData.newPlainText("Firebase Console Auth Providers", FIREBASE_AUTH_PROVIDERS_URL))
}

private fun isOperationNotAllowedError(error: Exception): Boolean {
  val code = (error as? FirebaseAuthException)?.errorCode.orEmpty()
  val msg = error.localizedMessage.orEmpty()
  return code == "ERROR_OPERATION_NOT_ALLOWED" || msg.contains("OPERATION_NOT_ALLOWED", ignoreCase = true)
}

private fun friendlyEmailAuthError(error: Exception): String {
  val code = (error as? FirebaseAuthException)?.errorCode.orEmpty()
  val msg = error.localizedMessage.orEmpty()
  return when {
    isOperationNotAllowedError(error) ->
      "Email/Password login is not enabled in Firebase Console yet. Enable Authentication -> Sign-in method -> Email/Password."
    code == "ERROR_INVALID_EMAIL" -> "Please enter a valid email address."
    code == "ERROR_EMAIL_ALREADY_IN_USE" -> "An account already exists with this email. Switch to Sign In instead."
    code == "ERROR_WEAK_PASSWORD" -> "Password is too weak. Use at least 6 characters."
    code == "ERROR_USER_NOT_FOUND" || code == "ERROR_WRONG_PASSWORD" || code == "ERROR_INVALID_CREDENTIAL" ->
      "Incorrect email or password."
    code == "ERROR_TOO_MANY_REQUESTS" -> "Too many attempts. Please wait a moment and try again."
    else -> msg.ifBlank { "Sign-in failed. Please check your details and try again." }
  }
}

fun signOut(
  credentialManager: CredentialManager? = null,
  scope: CoroutineScope? = null,
  onSignOutComplete: () -> Unit = {},
) {
  if (credentialManager != null && scope != null) {
    scope.launch {
      withContext(NonCancellable) {
        try {
          credentialManager.clearCredentialState(ClearCredentialStateRequest())
        } catch (e: Exception) {
          Log.w("Auth", "Failed to clear credential state: ${e.message}")
        } finally {
          Firebase.auth.signOut()
          onSignOutComplete()
        }
      }
    }
  } else {
    Firebase.auth.signOut()
    onSignOutComplete()
  }
}
