package app.capgo.androidrestorecredentials;

import android.content.Context;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * Helper for Tier 1 background Restore Credentials retrieval inside
 * {@link android.app.backup.BackupAgent#onRestoreFinished()}.
 *
 * <p>All methods block synchronously until retrieval completes or {@code timeoutMs} elapses
 * (default {@value #DEFAULT_TIMEOUT_MS} ms, well under Android's 30-second {@code onRestoreFinished()}
 * timeout). Do not invoke them from {@code BackupAgent.onRestore()}, which only runs for key-value
 * backups.
 */
public final class RestoreCredentialsBackupHelper {

    public static final long DEFAULT_TIMEOUT_MS = RestoreCredentialsManager.DEFAULT_SYNC_TIMEOUT_MS;

    private RestoreCredentialsBackupHelper() {}

    /**
     * Callback for standard WebAuthn restore credential retrieval.
     */
    public interface Callback {
        /**
         * Restore credential assertion response JSON to send to your server for verification.
         */
        void onSuccess(@NonNull String responseJson);

        /**
         * No restore credential is present on this device or retrieval is suppressed by a pending clear marker.
         */
        void onNoCredential();

        /**
         * Retrieval failed or timed out. Leave the restore key intact so Tier 2 can retry on first launch.
         */
        void onError(@NonNull String code, @NonNull String message);
    }

    /**
     * Callback for restore credential retrieval including optional WebAuthn {@code largeBlob} data.
     */
    public interface LargeBlobCallback {
        /**
         * Restore credential assertion response JSON and optional decoded {@code largeBlob} payload.
         */
        void onSuccess(@NonNull String responseJson, @Nullable String largeBlobBase64Url, @Nullable String largeBlobText);

        /**
         * No restore credential is present on this device or retrieval is suppressed by a pending clear marker.
         */
        void onNoCredential();

        /**
         * Retrieval failed or timed out. Leave the restore key intact so Tier 2 can retry on first launch.
         */
        void onError(@NonNull String code, @NonNull String message);
    }

    /**
     * Retrieve a restore credential synchronously using the default {@value #DEFAULT_TIMEOUT_MS} ms timeout.
     */
    public static void onRestoreFinished(@NonNull Context context, @NonNull String requestJson, @NonNull Callback callback) {
        onRestoreFinished(context, requestJson, DEFAULT_TIMEOUT_MS, callback);
    }

    /**
     * Retrieve a restore credential synchronously with an explicit timeout in milliseconds.
     */
    public static void onRestoreFinished(
        @NonNull Context context,
        @NonNull String requestJson,
        long timeoutMs,
        @NonNull Callback callback
    ) {
        RestoreCredentialsManager.getRestoreCredentialSynchronously(
            context,
            requestJson,
            false,
            timeoutMs,
            new RestoreCredentialsManager.ResultCallback<RestoreCredentialsManager.GetResult>() {
                @Override
                public void onSuccess(RestoreCredentialsManager.GetResult result) {
                    if (result.hasCredential && result.responseJson != null) {
                        callback.onSuccess(result.responseJson);
                    } else {
                        callback.onNoCredential();
                    }
                }

                @Override
                public void onError(String code, String message, Throwable cause) {
                    callback.onError(code, message != null ? message : code);
                }
            }
        );
    }

    /**
     * Retrieve a restore credential synchronously and request its attached {@code largeBlob} payload.
     */
    public static void onRestoreFinishedWithLargeBlob(
        @NonNull Context context,
        @NonNull String requestJson,
        long timeoutMs,
        @NonNull LargeBlobCallback callback
    ) {
        RestoreCredentialsManager.getRestoreCredentialSynchronously(
            context,
            requestJson,
            true,
            timeoutMs,
            new RestoreCredentialsManager.ResultCallback<RestoreCredentialsManager.GetResult>() {
                @Override
                public void onSuccess(RestoreCredentialsManager.GetResult result) {
                    if (result.hasCredential && result.responseJson != null) {
                        callback.onSuccess(result.responseJson, result.largeBlobBase64Url, result.largeBlobText);
                    } else {
                        callback.onNoCredential();
                    }
                }

                @Override
                public void onError(String code, String message, Throwable cause) {
                    callback.onError(code, message != null ? message : code);
                }
            }
        );
    }

    /**
     * Read a {@code largeBlob} payload synchronously using a locally generated challenge (for apps
     * that restore session tokens without a WebAuthn server).
     *
     * @param context Application or BackupAgent context
     * @param rpId Relying party ID matching key creation, or {@code null} to default to the sanitized package name
     * @param timeoutMs Timeout in milliseconds (uses {@value #DEFAULT_TIMEOUT_MS} ms if {@code <= 0})
     * @param callback Result handler
     */
    public static void onRestoreFinishedReadLargeBlob(
        @NonNull Context context,
        @Nullable String rpId,
        long timeoutMs,
        @NonNull LargeBlobCallback callback
    ) {
        final String readJson;
        try {
            String effectiveRpId = (rpId == null || rpId.trim().isEmpty())
                ? RestoreCredentialsCodec.sanitizeDefaultRpId(context.getPackageName())
                : rpId;
            readJson = RestoreCredentialsCodec.buildLargeBlobReadRequestJson(effectiveRpId);
        } catch (IllegalArgumentException e) {
            callback.onError(RestoreCredentialsManager.CODE_INVALID_REQUEST, e.getMessage() != null ? e.getMessage() : "Invalid rpId");
            return;
        }
        onRestoreFinishedWithLargeBlob(context, readJson, timeoutMs, callback);
    }
}
