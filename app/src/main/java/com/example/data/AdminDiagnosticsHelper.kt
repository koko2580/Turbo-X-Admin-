package com.example.data

import com.example.validation.AdminValidators
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

enum class DiagnosticProbeStatus {
    OK,
    MISSING,
    PERMISSION_DENIED,
    ERROR,
}

data class CollectionProbeResult(
    val path: String,
    val status: DiagnosticProbeStatus,
    val detail: String,
)

data class AdminDiagnosticReport(
    val email: String,
    val emailVerified: Boolean,
    val uid: String,
    val databaseId: String,
    val probes: List<CollectionProbeResult>,
) {
    val hasPermissionDenied: Boolean
        get() = probes.any { it.status == DiagnosticProbeStatus.PERMISSION_DENIED }
}

object AdminDiagnosticsHelper {

    suspend fun runDiagnostics(
        db: FirebaseFirestore,
        user: FirebaseUser,
        databaseId: String,
        forceTokenRefresh: Boolean = false,
    ): AdminDiagnosticReport {
        if (forceTokenRefresh) {
            try {
                user.getIdToken(true).await()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        }

        val probes = listOf(
            probeDocument(db, "admins/${user.uid}") {
                db.collection("admins").document(user.uid).get().await()
            },
            probeDocument(db, "app_config/global") {
                db.collection("app_config").document("global").get().await()
            },
            probeQuery(db, "device_gifts") {
                db.collection("device_gifts").limit(1).get().await()
            },
            probeQuery(db, "gift_codes") {
                db.collection("gift_codes").limit(1).get().await()
            },
            probeQuery(db, "users") {
                db.collection("users").limit(1).get().await()
            },
            probeQuery(db, "feedback") {
                db.collection("feedback").limit(1).get().await()
            },
        )

        return AdminDiagnosticReport(
            email = user.email.orEmpty(),
            emailVerified = user.isEmailVerified,
            uid = user.uid,
            databaseId = databaseId,
            probes = probes,
        )
    }

    suspend fun tryBootstrapPrimaryAdmin(
        db: FirebaseFirestore,
        user: FirebaseUser,
    ): Result<Unit> {
        return try {
            val email = user.email.orEmpty()
            require(email.equals(AdminValidators.PRIMARY_ADMIN_EMAIL, ignoreCase = true) && user.isEmailVerified) {
                "Only verified ${AdminValidators.PRIMARY_ADMIN_EMAIL} can self-bootstrap /admins/${user.uid}."
            }
            val payload = mapOf(
                "uid" to user.uid,
                "email" to email,
                "role" to "OWNER",
                "addedAt" to FieldValue.serverTimestamp(),
            )
            db.collection("admins").document(user.uid).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun probeDocument(
        db: FirebaseFirestore,
        path: String,
        block: suspend () -> com.google.firebase.firestore.DocumentSnapshot,
    ): CollectionProbeResult = try {
        val snap = block()
        if (snap.exists()) {
            CollectionProbeResult(path, DiagnosticProbeStatus.OK, "Readable (doc exists)")
        } else {
            CollectionProbeResult(path, DiagnosticProbeStatus.MISSING, "Readable (doc missing)")
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        classifyProbeException(path, e)
    }

    private suspend fun probeQuery(
        db: FirebaseFirestore,
        path: String,
        block: suspend () -> com.google.firebase.firestore.QuerySnapshot,
    ): CollectionProbeResult = try {
        val snap = block()
        CollectionProbeResult(path, DiagnosticProbeStatus.OK, "Readable (${snap.size()} sample)")
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        classifyProbeException(path, e)
    }

    private fun classifyProbeException(path: String, e: Exception): CollectionProbeResult {
        val ffe = generateSequence(e as Throwable) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        val isPermDenied = ffe?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED ||
            (e.message?.contains("PERMISSION_DENIED", ignoreCase = true) == true)
        return if (isPermDenied) {
            CollectionProbeResult(path, DiagnosticProbeStatus.PERMISSION_DENIED, "PERMISSION_DENIED")
        } else {
            CollectionProbeResult(path, DiagnosticProbeStatus.ERROR, e.localizedMessage ?: "Error")
        }
    }

    const val ADMIN_RULES_SNIPPET: String = """rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {
    function isSignedIn() {
      return request.auth != null;
    }

    function isAdmin() {
      return isSignedIn() && (
        (request.auth.token.email == 'chink9646@gmail.com' &&
         request.auth.token.email_verified == true) ||
        exists(/databases/$(database)/documents/admins/$(request.auth.uid))
      );
    }

    match /app_config/global {
      allow read: if isSignedIn();
      allow write: if isAdmin();
    }

    match /device_gifts/{deviceId} {
      allow read: if isSignedIn();
      allow write: if isAdmin() &&
        deviceId.matches('^TX-[A-F0-9]{4}-[A-F0-9]{4}$') &&
        request.resource.data.deviceId == deviceId;
    }

    match /gift_codes/{code} {
      allow read: if isSignedIn();
      allow write: if isAdmin() &&
        code.matches('^[A-Z0-9_-]{3,32}$') &&
        request.resource.data.code == code;
    }

    match /users/{userId} {
      allow read: if isAdmin() || (isSignedIn() && request.auth.uid == userId);
      allow create, update: if isAdmin() || (isSignedIn() && request.auth.uid == userId);
      allow delete: if isAdmin();
    }

    match /feedback/{feedbackId} {
      allow create: if isSignedIn();
      allow read: if isAdmin() || (isSignedIn() && resource.data.uid == request.auth.uid);
      allow update, delete: if isAdmin();
    }

    match /admins/{adminUid} {
      allow read, write: if isAdmin();
    }
  }
}"""
}
