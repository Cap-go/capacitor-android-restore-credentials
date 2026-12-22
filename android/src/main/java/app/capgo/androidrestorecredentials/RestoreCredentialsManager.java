package app.capgo.androidrestorecredentials;

import android.app.KeyguardManager;
import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import androidx.annotation.NonNull;
import androidx.core.content.pm.PackageInfoCompat;
import androidx.credentials.ClearCredentialStateRequest;
import androidx.credentials.CreateCredentialResponse;
import androidx.credentials.CreateRestoreCredentialRequest;
import androidx.credentials.CreateRestoreCredentialResponse;
import androidx.credentials.Credential;
import androidx.credentials.CredentialManager;
import androidx.credentials.CredentialManagerCallback;
import androidx.credentials.CustomCredential;
import androidx.credentials.GetCredentialRequest;
import androidx.credentials.GetCredentialResponse;
import androidx.credentials.GetRestoreCredentialOption;
import androidx.credentials.RestoreCredential;
import androidx.credentials.exceptions.ClearCredentialException;
import androidx.credentials.exceptions.CreateCredentialCancellationException;
import androidx.credentials.exceptions.CreateCredentialException;
import androidx.credentials.exceptions.CreateCredentialProviderConfigurationException;
import androidx.credentials.exceptions.GetCredentialCancellationException;
import androidx.credentials.exceptions.GetCredentialException;
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException;
import androidx.credentials.exceptions.NoCredentialException;
import androidx.credentials.exceptions.restorecredential.CreateRestoreCredentialDomException;
import androidx.credentials.exceptions.restorecredential.E2eeUnavailableException;
import java.io.IOException;
import java.util.Collections;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Android Credential Manager wrapper implementing Restore Credentials create, get, largeBlob
 * read/write, dual clear, pending-clear write-ahead protection, and support probing.
 */
final class RestoreCredentialsManager {

    static final String CODE_UNSUPPORTED = "UNSUPPORTED";
    static final String CODE_INVALID_REQUEST = "INVALID_REQUEST";
    static final String CODE_E2EE_UNAVAILABLE = "E2EE_UNAVAILABLE";
    static final String CODE_LARGE_BLOB_TOO_LARGE = "LARGE_BLOB_TOO_LARGE";
    static final String CODE_CLEAR_FAILED = "CLEAR_FAILED";
    static final String CODE_CANCELLED = "CANCELLED";
    static final String CODE_UNKNOWN = "UNKNOWN";

    static final long DEFAULT_SYNC_TIMEOUT_MS = 15_000L;
    private static final String GMS_PACKAGE_NAME = "com.google.android.gms";
    private static final String BUNDLE_KEY_GET_RESTORE_CREDENTIAL_RESPONSE =
        "androidx.credentials.BUNDLE_KEY_GET_RESTORE_CREDENTIAL_RESPONSE";

    static final class SupportStatus {

        final boolean supported;
        final boolean largeBlobSupported;
        final int androidApiLevel;
        final Long gmsVersionCode;
        final boolean isDeviceSecure;
        final String reason;

        SupportStatus(
            boolean supported,
            boolean largeBlobSupported,
            int androidApiLevel,
            Long gmsVersionCode,
            boolean isDeviceSecure,
            String reason
        ) {
            this.supported = supported;
            this.largeBlobSupported = largeBlobSupported;
            this.androidApiLevel = androidApiLevel;
            this.gmsVersionCode = gmsVersionCode;
            this.isDeviceSecure = isDeviceSecure;
            this.reason = reason;
        }
    }

    static final class CreateResult {

        final String responseJson;
        final boolean cloudBackupEnabled;
        final boolean largeBlobSupported;

        CreateResult(String responseJson, boolean cloudBackupEnabled, boolean largeBlobSupported) {
            this.responseJson = responseJson;
            this.cloudBackupEnabled = cloudBackupEnabled;
            this.largeBlobSupported = largeBlobSupported;
        }
    }

    static final class GetResult {

        final boolean hasCredential;
        final String responseJson;
        final String largeBlobBase64Url;
        final String largeBlobText;

        GetResult(boolean hasCredential, String responseJson, String largeBlobBase64Url, String largeBlobText) {
            this.hasCredential = hasCredential;
            this.responseJson = responseJson;
            this.largeBlobBase64Url = largeBlobBase64Url;
            this.largeBlobText = largeBlobText;
        }

        static GetResult none() {
            return new GetResult(false, null, null, null);
        }
    }

    static final class WriteBlobResult {

        final boolean written;
        final String responseJson;

        WriteBlobResult(boolean written, String responseJson) {
            this.written = written;
            this.responseJson = responseJson;
        }
    }

    static final class ClearResult {

        final boolean cleared;
        final boolean activeCredentialStateCleared;

        ClearResult(boolean cleared, boolean activeCredentialStateCleared) {
            this.cleared = cleared;
            this.activeCredentialStateCleared = activeCredentialStateCleared;
        }
    }

    interface ResultCallback<T> {
        void onSuccess(T result);

        void onError(String code, String message, Throwable cause);
    }

    private RestoreCredentialsManager() {}

    static Context appContext(Context context) {
        Context app = context.getApplicationContext();
        return app != null ? app : context;
    }

    static SupportStatus getSupportStatus(Context context) {
        Context target = appContext(context);
        int apiLevel = Build.VERSION.SDK_INT;
        boolean deviceSecure = isDeviceSecure(target);
        Long gmsVersion = getGmsVersionCode(target);

        if (apiLevel < Build.VERSION_CODES.P) {
            return new SupportStatus(
                false,
                false,
                apiLevel,
                gmsVersion,
                deviceSecure,
                "Android Restore Credentials requires Android 9 (API level 28) or higher."
            );
        }

        if (gmsVersion == null) {
            return new SupportStatus(
                false,
                false,
                apiLevel,
                null,
                deviceSecure,
                "Google Play services (com.google.android.gms) is not installed on this device."
            );
        }

        if (!RestoreCredentialsCodec.isGmsVersionSupported(gmsVersion)) {
            return new SupportStatus(
                false,
                false,
                apiLevel,
                gmsVersion,
                deviceSecure,
                "Google Play services version " +
                    gmsVersion +
                    " is below the required minimum (" +
                    RestoreCredentialsCodec.MIN_GMS_VERSION_CODE +
                    ")."
            );
        }

        try {
            CredentialManager.create(target);
        } catch (Exception e) {
            return new SupportStatus(
                false,
                false,
                apiLevel,
                gmsVersion,
                deviceSecure,
                "Credential Manager could not be initialized: " + messageOf(e, e.getClass().getSimpleName())
            );
        }

        boolean largeBlobSupported = RestoreCredentialsCodec.isLargeBlobGmsVersionSupported(gmsVersion);
        return new SupportStatus(true, largeBlobSupported, apiLevel, gmsVersion, deviceSecure, null);
    }

    static boolean isDeviceSecure(Context context) {
        KeyguardManager keyguardManager = (KeyguardManager) context.getSystemService(Context.KEYGUARD_SERVICE);
        return keyguardManager != null && keyguardManager.isDeviceSecure();
    }

    static Long getGmsVersionCode(Context context) {
        try {
            PackageManager pm = context.getPackageManager();
            PackageInfo info = getPackageInfoCompat(pm, GMS_PACKAGE_NAME);
            return PackageInfoCompat.getLongVersionCode(info);
        } catch (Exception e) {
            return null;
        }
    }

    @SuppressWarnings("deprecation")
    private static PackageInfo getPackageInfoCompat(PackageManager pm, String packageName) throws PackageManager.NameNotFoundException {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0));
        }
        return pm.getPackageInfo(packageName, 0);
    }

    private static CredentialManager createCredentialManagerOrError(Context context, ResultCallback<?> callback) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            callback.onError(CODE_UNSUPPORTED, "Android Restore Credentials requires Android 9 (API level 28) or higher.", null);
            return null;
        }
        try {
            return CredentialManager.create(appContext(context));
        } catch (Exception e) {
            callback.onError(CODE_UNSUPPORTED, "Credential Manager is not available: " + messageOf(e, "Unavailable"), e);
            return null;
        }
    }

    static void createRestoreCredential(
        Context context,
        String requestJson,
        boolean isCloudBackupEnabled,
        boolean fallbackToDeviceToDevice,
        boolean requestLargeBlobSupport,
        ResultCallback<CreateResult> callback
    ) {
        Context target = appContext(context);
        final String effectiveJson;
        try {
            effectiveJson = requestLargeBlobSupport
                ? RestoreCredentialsCodec.injectLargeBlobSupport(requestJson)
                : RestoreCredentialsCodec.validateCreateRequestJson(requestJson).toString();
        } catch (IllegalArgumentException e) {
            callback.onError(mapValidationCode(e), e.getMessage(), e);
            return;
        }

        CredentialManager credentialManager = createCredentialManagerOrError(target, callback);
        if (credentialManager == null) {
            return;
        }

        RestoreCredentialsStorage storage = RestoreCredentialsStorage.fromContext(target);
        if (storage.isPendingClear()) {
            clearRestoreKeyOnly(
                credentialManager,
                storage,
                false,
                new ResultCallback<ClearResult>() {
                    @Override
                    public void onSuccess(ClearResult result) {
                        executeCreate(credentialManager, target, effectiveJson, isCloudBackupEnabled, fallbackToDeviceToDevice, callback);
                    }

                    @Override
                    public void onError(String code, String message, Throwable cause) {
                        callback.onError(
                            CODE_CLEAR_FAILED,
                            "Failed to complete pending restore credential clear before create: " + message,
                            cause
                        );
                    }
                }
            );
            return;
        }

        executeCreate(credentialManager, target, effectiveJson, isCloudBackupEnabled, fallbackToDeviceToDevice, callback);
    }

    private static void executeCreate(
        CredentialManager credentialManager,
        Context context,
        String requestJson,
        boolean isCloudBackupEnabled,
        boolean fallbackToDeviceToDevice,
        ResultCallback<CreateResult> callback
    ) {
        CreateRestoreCredentialRequest request;
        try {
            request = new CreateRestoreCredentialRequest(requestJson, isCloudBackupEnabled);
        } catch (Exception e) {
            callback.onError(mapCreateExceptionCode(e), messageOf(e, "Invalid restore credential creation request."), e);
            return;
        }

        ExecutorService executor = Executors.newSingleThreadExecutor();
        try {
            credentialManager.createCredentialAsync(
                context,
                request,
                null,
                executor,
                new CredentialManagerCallback<CreateCredentialResponse, CreateCredentialException>() {
                    @Override
                    public void onResult(CreateCredentialResponse response) {
                        executor.shutdown();
                        try {
                            String responseJson = extractCreateResponseJson(response);
                            if (responseJson == null || responseJson.isEmpty()) {
                                callback.onError(CODE_UNKNOWN, "Restore credential creation returned an empty response.", null);
                                return;
                            }
                            boolean largeBlobSupported = RestoreCredentialsCodec.parseLargeBlobSupported(responseJson);
                            callback.onSuccess(new CreateResult(responseJson, isCloudBackupEnabled, largeBlobSupported));
                        } catch (Exception e) {
                            callback.onError(
                                CODE_UNKNOWN,
                                "Unexpected restore credential creation response: " + messageOf(e, "Unknown"),
                                e
                            );
                        }
                    }

                    @Override
                    public void onError(@NonNull CreateCredentialException e) {
                        executor.shutdown();
                        if (isCloudBackupEnabled && fallbackToDeviceToDevice && e instanceof E2eeUnavailableException) {
                            executeCreate(credentialManager, context, requestJson, false, false, callback);
                            return;
                        }
                        callback.onError(mapCreateExceptionCode(e), messageOf(e, "Failed to create restore credential."), e);
                    }
                }
            );
        } catch (Exception e) {
            executor.shutdown();
            callback.onError(mapCreateExceptionCode(e), messageOf(e, "Failed to start restore credential creation."), e);
        }
    }

    static void getRestoreCredential(Context context, String requestJson, boolean readLargeBlob, ResultCallback<GetResult> callback) {
        Context target = appContext(context);
        final String effectiveJson;
        try {
            effectiveJson = readLargeBlob
                ? RestoreCredentialsCodec.injectLargeBlobRead(requestJson)
                : RestoreCredentialsCodec.validateGetRequestJson(requestJson).toString();
        } catch (IllegalArgumentException e) {
            callback.onError(mapValidationCode(e), e.getMessage(), e);
            return;
        }

        CredentialManager credentialManager = createCredentialManagerOrError(target, callback);
        if (credentialManager == null) {
            return;
        }

        RestoreCredentialsStorage storage = RestoreCredentialsStorage.fromContext(target);
        if (storage.isPendingClear()) {
            // Best-effort retry of the interrupted clear, and always suppress retrieval while pendingClear is set.
            clearRestoreKeyOnly(
                credentialManager,
                storage,
                false,
                new ResultCallback<ClearResult>() {
                    @Override
                    public void onSuccess(ClearResult result) {}

                    @Override
                    public void onError(String code, String message, Throwable cause) {}
                }
            );
            callback.onSuccess(GetResult.none());
            return;
        }

        executeGet(credentialManager, target, effectiveJson, callback);
    }

    private static void executeGet(
        CredentialManager credentialManager,
        Context context,
        String requestJson,
        ResultCallback<GetResult> callback
    ) {
        GetCredentialRequest request;
        try {
            // Never chain GetRestoreCredentialOption with any other CredentialOption.
            GetRestoreCredentialOption option = new GetRestoreCredentialOption(requestJson);
            request = new GetCredentialRequest(Collections.singletonList(option));
        } catch (Exception e) {
            callback.onError(mapGetExceptionCode(e), messageOf(e, "Invalid restore credential request."), e);
            return;
        }

        ExecutorService executor = Executors.newSingleThreadExecutor();
        try {
            credentialManager.getCredentialAsync(
                context,
                request,
                null,
                executor,
                new CredentialManagerCallback<GetCredentialResponse, GetCredentialException>() {
                    @Override
                    public void onResult(GetCredentialResponse response) {
                        executor.shutdown();
                        try {
                            String responseJson = extractGetResponseJson(response);
                            if (responseJson == null || responseJson.isEmpty()) {
                                callback.onError(CODE_UNKNOWN, "Restore credential response JSON is empty.", null);
                                return;
                            }
                            String blobBase64Url = RestoreCredentialsCodec.extractLargeBlobBase64Url(responseJson);
                            String blobText = null;
                            if (blobBase64Url != null) {
                                try {
                                    blobText = RestoreCredentialsCodec.decodeLargeBlobText(blobBase64Url);
                                } catch (IllegalArgumentException ignored) {
                                    blobText = null;
                                }
                            }
                            callback.onSuccess(new GetResult(true, responseJson, blobBase64Url, blobText));
                        } catch (Exception e) {
                            callback.onError(CODE_UNKNOWN, "Failed to parse restore credential response: " + messageOf(e, "Unknown"), e);
                        }
                    }

                    @Override
                    public void onError(@NonNull GetCredentialException e) {
                        executor.shutdown();
                        if (e instanceof NoCredentialException) {
                            callback.onSuccess(GetResult.none());
                            return;
                        }
                        callback.onError(mapGetExceptionCode(e), messageOf(e, "Failed to retrieve restore credential."), e);
                    }
                }
            );
        } catch (Exception e) {
            executor.shutdown();
            callback.onError(mapGetExceptionCode(e), messageOf(e, "Failed to start restore credential retrieval."), e);
        }
    }

    static void getRestoreCredentialSynchronously(
        Context context,
        String requestJson,
        boolean readLargeBlob,
        long timeoutMs,
        ResultCallback<GetResult> callback
    ) {
        long effectiveTimeout = timeoutMs > 0 ? timeoutMs : DEFAULT_SYNC_TIMEOUT_MS;
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<GetResult> resultRef = new AtomicReference<>();
        AtomicReference<String> errorCodeRef = new AtomicReference<>();
        AtomicReference<String> errorMessageRef = new AtomicReference<>();
        AtomicReference<Throwable> errorCauseRef = new AtomicReference<>();

        getRestoreCredential(
            context,
            requestJson,
            readLargeBlob,
            new ResultCallback<GetResult>() {
                @Override
                public void onSuccess(GetResult result) {
                    resultRef.set(result);
                    latch.countDown();
                }

                @Override
                public void onError(String code, String message, Throwable cause) {
                    errorCodeRef.set(code);
                    errorMessageRef.set(message);
                    errorCauseRef.set(cause);
                    latch.countDown();
                }
            }
        );

        try {
            boolean completed = latch.await(effectiveTimeout, TimeUnit.MILLISECONDS);
            if (!completed) {
                callback.onError(CODE_UNKNOWN, "Timed out after " + effectiveTimeout + "ms waiting for restore credential.", null);
                return;
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            callback.onError(CODE_UNKNOWN, "Interrupted while waiting for restore credential.", e);
            return;
        }

        String errorCode = errorCodeRef.get();
        if (errorCode != null) {
            callback.onError(errorCode, errorMessageRef.get(), errorCauseRef.get());
        } else {
            GetResult result = resultRef.get();
            callback.onSuccess(result != null ? result : GetResult.none());
        }
    }

    static void writeLargeBlob(Context context, String rpId, byte[] payloadBytes, ResultCallback<WriteBlobResult> callback) {
        Context target = appContext(context);
        final String effectiveJson;
        try {
            effectiveJson = RestoreCredentialsCodec.buildLargeBlobWriteRequestJson(rpId, payloadBytes);
        } catch (IllegalArgumentException e) {
            callback.onError(mapValidationCode(e), e.getMessage(), e);
            return;
        }

        CredentialManager credentialManager = createCredentialManagerOrError(target, callback);
        if (credentialManager == null) {
            return;
        }

        RestoreCredentialsStorage storage = RestoreCredentialsStorage.fromContext(target);
        if (storage.isPendingClear()) {
            callback.onError(CODE_CLEAR_FAILED, "Cannot write largeBlob while a previous restore credential clear is still pending.", null);
            return;
        }

        executeGet(
            credentialManager,
            target,
            effectiveJson,
            new ResultCallback<GetResult>() {
                @Override
                public void onSuccess(GetResult result) {
                    if (!result.hasCredential || result.responseJson == null) {
                        callback.onError(
                            CODE_INVALID_REQUEST,
                            "No restore credential exists on this device. Create a restore credential with largeBlob support first.",
                            null
                        );
                        return;
                    }
                    boolean written = RestoreCredentialsCodec.parseLargeBlobWritten(result.responseJson);
                    callback.onSuccess(new WriteBlobResult(written, result.responseJson));
                }

                @Override
                public void onError(String code, String message, Throwable cause) {
                    callback.onError(code, message, cause);
                }
            }
        );
    }

    static void readLargeBlob(Context context, String rpId, ResultCallback<GetResult> callback) {
        final String readJson;
        try {
            readJson = RestoreCredentialsCodec.buildLargeBlobReadRequestJson(rpId);
        } catch (IllegalArgumentException e) {
            callback.onError(mapValidationCode(e), e.getMessage(), e);
            return;
        }
        getRestoreCredential(context, readJson, false, callback);
    }

    static void clearRestoreCredential(
        Context context,
        boolean clearActiveCredentialState,
        boolean clearSyncMarker,
        ResultCallback<ClearResult> callback
    ) {
        Context target = appContext(context);
        CredentialManager credentialManager = createCredentialManagerOrError(target, callback);
        if (credentialManager == null) {
            return;
        }

        RestoreCredentialsStorage storage = RestoreCredentialsStorage.fromContext(target);
        try {
            // Write-ahead marker ensures retrieval stays suppressed if clearing fails or the process dies.
            storage.setPendingClear(true);
        } catch (IOException e) {
            callback.onError(CODE_CLEAR_FAILED, "Failed to write pending clear marker: " + messageOf(e, "IO error"), e);
            return;
        }

        if (!clearActiveCredentialState) {
            clearRestoreKeyOnly(credentialManager, storage, clearSyncMarker, callback);
            return;
        }

        ExecutorService executor = Executors.newSingleThreadExecutor();
        try {
            credentialManager.clearCredentialStateAsync(
                new ClearCredentialStateRequest(),
                null,
                executor,
                new CredentialManagerCallback<Void, ClearCredentialException>() {
                    @Override
                    public void onResult(Void unused) {
                        executor.shutdown();
                        clearRestoreKeyOnlyWithStateFlag(credentialManager, storage, clearSyncMarker, true, callback);
                    }

                    @Override
                    public void onError(@NonNull ClearCredentialException e) {
                        executor.shutdown();
                        // Continue clearing the restore key even if no non-restore credential provider is active.
                        clearRestoreKeyOnlyWithStateFlag(credentialManager, storage, clearSyncMarker, false, callback);
                    }
                }
            );
        } catch (Exception e) {
            executor.shutdown();
            clearRestoreKeyOnlyWithStateFlag(credentialManager, storage, clearSyncMarker, false, callback);
        }
    }

    private static void clearRestoreKeyOnly(
        CredentialManager credentialManager,
        RestoreCredentialsStorage storage,
        boolean clearSyncMarker,
        ResultCallback<ClearResult> callback
    ) {
        clearRestoreKeyOnlyWithStateFlag(credentialManager, storage, clearSyncMarker, false, callback);
    }

    private static void clearRestoreKeyOnlyWithStateFlag(
        CredentialManager credentialManager,
        RestoreCredentialsStorage storage,
        boolean clearSyncMarker,
        boolean activeCredentialStateCleared,
        ResultCallback<ClearResult> callback
    ) {
        ClearCredentialStateRequest request = new ClearCredentialStateRequest(ClearCredentialStateRequest.TYPE_CLEAR_RESTORE_CREDENTIAL);
        ExecutorService executor = Executors.newSingleThreadExecutor();
        try {
            credentialManager.clearCredentialStateAsync(
                request,
                null,
                executor,
                new CredentialManagerCallback<Void, ClearCredentialException>() {
                    @Override
                    public void onResult(Void unused) {
                        executor.shutdown();
                        try {
                            storage.setPendingClear(false);
                            if (clearSyncMarker) {
                                storage.setSynced(false);
                            }
                            callback.onSuccess(new ClearResult(true, activeCredentialStateCleared));
                        } catch (IOException e) {
                            callback.onError(
                                CODE_CLEAR_FAILED,
                                "Restore key cleared but failed to update local markers: " + e.getMessage(),
                                e
                            );
                        }
                    }

                    @Override
                    public void onError(@NonNull ClearCredentialException e) {
                        executor.shutdown();
                        callback.onError(CODE_CLEAR_FAILED, messageOf(e, "Failed to clear restore credential."), e);
                    }
                }
            );
        } catch (Exception e) {
            executor.shutdown();
            callback.onError(CODE_CLEAR_FAILED, messageOf(e, "Failed to start restore credential clear."), e);
        }
    }

    private static String extractCreateResponseJson(CreateCredentialResponse response) {
        if (response instanceof CreateRestoreCredentialResponse) {
            return ((CreateRestoreCredentialResponse) response).getResponseJson();
        }
        CreateRestoreCredentialResponse converted = CreateRestoreCredentialResponse.createFrom(response.getData());
        return converted.getResponseJson();
    }

    private static String extractGetResponseJson(GetCredentialResponse response) {
        Credential credential = response.getCredential();
        if (credential instanceof RestoreCredential) {
            return ((RestoreCredential) credential).getAuthenticationResponseJson();
        }
        if (credential instanceof CustomCredential && RestoreCredential.TYPE_RESTORE_CREDENTIAL.equals(credential.getType())) {
            Bundle data = credential.getData();
            return data.getString(BUNDLE_KEY_GET_RESTORE_CREDENTIAL_RESPONSE);
        }
        return null;
    }

    private static String mapValidationCode(IllegalArgumentException e) {
        if (e instanceof RestoreCredentialsCodec.LargeBlobTooLargeException) {
            return CODE_LARGE_BLOB_TOO_LARGE;
        }
        return CODE_INVALID_REQUEST;
    }

    private static String mapCreateExceptionCode(Throwable e) {
        if (e instanceof CreateCredentialProviderConfigurationException) {
            return CODE_UNSUPPORTED;
        }
        if (e instanceof CreateRestoreCredentialDomException || e instanceof IllegalArgumentException) {
            return CODE_INVALID_REQUEST;
        }
        if (e instanceof E2eeUnavailableException) {
            return CODE_E2EE_UNAVAILABLE;
        }
        if (e instanceof CreateCredentialCancellationException) {
            return CODE_CANCELLED;
        }
        return CODE_UNKNOWN;
    }

    private static String mapGetExceptionCode(Throwable e) {
        if (e instanceof GetCredentialProviderConfigurationException) {
            return CODE_UNSUPPORTED;
        }
        if (e instanceof IllegalArgumentException) {
            return CODE_INVALID_REQUEST;
        }
        if (e instanceof GetCredentialCancellationException) {
            return CODE_CANCELLED;
        }
        return CODE_UNKNOWN;
    }

    private static String messageOf(Throwable e, String fallback) {
        if (e instanceof CreateCredentialException) {
            CharSequence err = ((CreateCredentialException) e).getErrorMessage();
            if (err != null && err.length() > 0) {
                return err.toString();
            }
        } else if (e instanceof GetCredentialException) {
            CharSequence err = ((GetCredentialException) e).getErrorMessage();
            if (err != null && err.length() > 0) {
                return err.toString();
            }
        } else if (e instanceof ClearCredentialException) {
            CharSequence err = ((ClearCredentialException) e).getErrorMessage();
            if (err != null && err.length() > 0) {
                return err.toString();
            }
        }
        String msg = e.getMessage();
        return (msg != null && !msg.isEmpty()) ? msg : fallback;
    }
}
