package ai.cosmic.toolkit.permissions

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

data class AndroidPermissionSnapshot(
    val notificationsGranted: Boolean,
    val notificationRequiresRuntimePrompt: Boolean,
    val persistedWorkspaceFolderUri: String?,
    val legacyReadStorageGranted: Boolean,
    val sdkInt: Int
) {
    val fileAccessReady: Boolean
        get() = persistedWorkspaceFolderUri != null || legacyReadStorageGranted
}

/**
 * Inspects real Android OS permission and Storage Access Framework state.
 * Never simulates or caches fake permission grants.
 */
object PermissionInspector {

    fun inspect(context: Context): AndroidPermissionSnapshot {
        val sdk = Build.VERSION.SDK_INT
        val notificationsGranted = if (sdk >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }

        val persistedFolder = runCatching {
            context.contentResolver.persistedUriPermissions
                .firstOrNull { it.isReadPermission }
                ?.uri
                ?.toString()
        }.getOrNull()

        val legacyStorageGranted = if (sdk < Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            false
        }

        return AndroidPermissionSnapshot(
            notificationsGranted = notificationsGranted,
            notificationRequiresRuntimePrompt = sdk >= Build.VERSION_CODES.TIRAMISU,
            persistedWorkspaceFolderUri = persistedFolder,
            legacyReadStorageGranted = legacyStorageGranted,
            sdkInt = sdk
        )
    }

    fun persistTreeAccess(context: Context, uri: Uri) {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        runCatching {
            context.contentResolver.takePersistableUriPermission(uri, flags)
        }.onFailure {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
        }
    }

    fun openAppSettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null)
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }
}
