package app.capgo.androidrestorecredentials;

import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

@CapacitorPlugin(name = "AndroidRestoreCredentials")
public class AndroidRestoreCredentialsPlugin extends Plugin {

    private final String pluginVersion = "9.0.0";

    @PluginMethod
    public void isSupported(PluginCall call) {
        RestoreCredentialsManager.SupportStatus status = RestoreCredentialsManager.getSupportStatus(getContext());
        JSObject ret = new JSObject();
        ret.put("supported", status.supported);
        ret.put("largeBlobSupported", status.largeBlobSupported);
        ret.put("platform", "android");
        ret.put("androidApiLevel", status.androidApiLevel);
        if (status.gmsVersionCode != null) {
            ret.put("gmsVersionCode", status.gmsVersionCode);
        }
        ret.put("isDeviceSecure", status.isDeviceSecure);
        if (status.reason != null) {
            ret.put("reason", status.reason);
        }
        call.resolve(ret);
    }

    @PluginMethod
    public void createRestoreCredential(PluginCall call) {
        String requestJson = call.getString("requestJson");
        boolean isCloudBackupEnabled = call.getBoolean("isCloudBackupEnabled", true);
        boolean fallbackToDeviceToDevice = call.getBoolean("fallbackToDeviceToDevice", true);
        boolean requestLargeBlobSupport = call.getBoolean("requestLargeBlobSupport", false);

        RestoreCredentialsManager.createRestoreCredential(
            getContext(),
            requestJson,
            isCloudBackupEnabled,
            fallbackToDeviceToDevice,
            requestLargeBlobSupport,
            new RestoreCredentialsManager.ResultCallback<RestoreCredentialsManager.CreateResult>() {
                @Override
                public void onSuccess(RestoreCredentialsManager.CreateResult result) {
                    JSObject ret = new JSObject();
                    ret.put("responseJson", result.responseJson);
                    ret.put("cloudBackupEnabled", result.cloudBackupEnabled);
                    ret.put("largeBlobSupported", result.largeBlobSupported);
                    call.resolve(ret);
                }

                @Override
                public void onError(String code, String message, Throwable cause) {
                    call.reject(message, code, cause instanceof Exception ? (Exception) cause : null);
                }
            }
        );
    }

    @PluginMethod
    public void createLocalRestoreCredential(PluginCall call) {
        String rpId = resolveRpId(call.getString("rpId"));
        if (rpId == null) {
            call.reject("Could not derive a valid rpId.", RestoreCredentialsManager.CODE_INVALID_REQUEST);
            return;
        }
        String rpName = call.getString("rpName");
        String userName = call.getString("userName");
        String userDisplayName = call.getString("userDisplayName");
        String userId = call.getString("userId");
        String userIdBase64Url = call.getString("userIdBase64Url");
        boolean isCloudBackupEnabled = call.getBoolean("isCloudBackupEnabled", true);
        boolean fallbackToDeviceToDevice = call.getBoolean("fallbackToDeviceToDevice", true);

        boolean hasUserId = userId != null;
        boolean hasUserIdBase64Url = userIdBase64Url != null;
        if (hasUserId == hasUserIdBase64Url) {
            call.reject("Provide exactly one of userId or userIdBase64Url.", RestoreCredentialsManager.CODE_INVALID_REQUEST);
            return;
        }

        final String requestJson;
        try {
            byte[] userIdBytes = hasUserId
                ? userId.getBytes(StandardCharsets.UTF_8)
                : RestoreCredentialsCodec.decodeBase64Url(userIdBase64Url);
            requestJson = RestoreCredentialsCodec.buildLocalCreationOptionsJson(rpId, rpName, userIdBytes, userName, userDisplayName);
        } catch (IllegalArgumentException e) {
            call.reject(e.getMessage(), RestoreCredentialsManager.CODE_INVALID_REQUEST, e);
            return;
        }

        RestoreCredentialsManager.createRestoreCredential(
            getContext(),
            requestJson,
            isCloudBackupEnabled,
            fallbackToDeviceToDevice,
            false,
            new RestoreCredentialsManager.ResultCallback<RestoreCredentialsManager.CreateResult>() {
                @Override
                public void onSuccess(RestoreCredentialsManager.CreateResult result) {
                    JSObject ret = new JSObject();
                    ret.put("responseJson", result.responseJson);
                    ret.put("cloudBackupEnabled", result.cloudBackupEnabled);
                    ret.put("largeBlobSupported", result.largeBlobSupported);
                    call.resolve(ret);
                }

                @Override
                public void onError(String code, String message, Throwable cause) {
                    call.reject(message, code, cause instanceof Exception ? (Exception) cause : null);
                }
            }
        );
    }

    @PluginMethod
    public void getRestoreCredential(PluginCall call) {
        String requestJson = call.getString("requestJson");
        boolean readLargeBlob = call.getBoolean("readLargeBlob", false);

        RestoreCredentialsManager.getRestoreCredential(
            getContext(),
            requestJson,
            readLargeBlob,
            new RestoreCredentialsManager.ResultCallback<RestoreCredentialsManager.GetResult>() {
                @Override
                public void onSuccess(RestoreCredentialsManager.GetResult result) {
                    JSObject ret = new JSObject();
                    ret.put("hasCredential", result.hasCredential);
                    ret.put("responseJson", result.responseJson != null ? result.responseJson : JSObject.NULL);
                    if (result.largeBlobBase64Url != null) {
                        ret.put("largeBlobBase64Url", result.largeBlobBase64Url);
                    } else if (readLargeBlob) {
                        ret.put("largeBlobBase64Url", JSObject.NULL);
                    }
                    if (result.largeBlobText != null) {
                        ret.put("largeBlobText", result.largeBlobText);
                    } else if (readLargeBlob) {
                        ret.put("largeBlobText", JSObject.NULL);
                    }
                    call.resolve(ret);
                }

                @Override
                public void onError(String code, String message, Throwable cause) {
                    call.reject(message, code, cause instanceof Exception ? (Exception) cause : null);
                }
            }
        );
    }

    @PluginMethod
    public void writeLargeBlob(PluginCall call) {
        String rpId = resolveRpId(call.getString("rpId"));
        if (rpId == null) {
            call.reject("Could not derive a valid rpId.", RestoreCredentialsManager.CODE_INVALID_REQUEST);
            return;
        }
        String data = call.getString("data");
        String dataBase64Url = call.getString("dataBase64Url");

        boolean hasData = data != null;
        boolean hasDataBase64Url = dataBase64Url != null;
        if (hasData == hasDataBase64Url) {
            call.reject("Provide exactly one of data or dataBase64Url.", RestoreCredentialsManager.CODE_INVALID_REQUEST);
            return;
        }

        final byte[] payloadBytes;
        try {
            payloadBytes = hasData ? data.getBytes(StandardCharsets.UTF_8) : RestoreCredentialsCodec.decodeBase64Url(dataBase64Url);
        } catch (IllegalArgumentException e) {
            call.reject(e.getMessage(), RestoreCredentialsManager.CODE_INVALID_REQUEST, e);
            return;
        }

        RestoreCredentialsManager.writeLargeBlob(
            getContext(),
            rpId,
            payloadBytes,
            new RestoreCredentialsManager.ResultCallback<RestoreCredentialsManager.WriteBlobResult>() {
                @Override
                public void onSuccess(RestoreCredentialsManager.WriteBlobResult result) {
                    JSObject ret = new JSObject();
                    ret.put("written", result.written);
                    ret.put("responseJson", result.responseJson);
                    call.resolve(ret);
                }

                @Override
                public void onError(String code, String message, Throwable cause) {
                    call.reject(message, code, cause instanceof Exception ? (Exception) cause : null);
                }
            }
        );
    }

    @PluginMethod
    public void readLargeBlob(PluginCall call) {
        String rpId = resolveRpId(call.getString("rpId"));
        if (rpId == null) {
            call.reject("Could not derive a valid rpId.", RestoreCredentialsManager.CODE_INVALID_REQUEST);
            return;
        }

        RestoreCredentialsManager.readLargeBlob(
            getContext(),
            rpId,
            new RestoreCredentialsManager.ResultCallback<RestoreCredentialsManager.GetResult>() {
                @Override
                public void onSuccess(RestoreCredentialsManager.GetResult result) {
                    JSObject ret = new JSObject();
                    ret.put("hasCredential", result.hasCredential);
                    ret.put("data", result.largeBlobText != null ? result.largeBlobText : JSObject.NULL);
                    ret.put("dataBase64Url", result.largeBlobBase64Url != null ? result.largeBlobBase64Url : JSObject.NULL);
                    ret.put("responseJson", result.responseJson != null ? result.responseJson : JSObject.NULL);
                    call.resolve(ret);
                }

                @Override
                public void onError(String code, String message, Throwable cause) {
                    call.reject(message, code, cause instanceof Exception ? (Exception) cause : null);
                }
            }
        );
    }

    @PluginMethod
    public void clearRestoreCredential(PluginCall call) {
        boolean clearActiveCredentialState = call.getBoolean("clearActiveCredentialState", true);
        boolean clearSyncMarker = call.getBoolean("clearSyncMarker", true);

        RestoreCredentialsManager.clearRestoreCredential(
            getContext(),
            clearActiveCredentialState,
            clearSyncMarker,
            new RestoreCredentialsManager.ResultCallback<RestoreCredentialsManager.ClearResult>() {
                @Override
                public void onSuccess(RestoreCredentialsManager.ClearResult result) {
                    JSObject ret = new JSObject();
                    ret.put("cleared", result.cleared);
                    ret.put("activeCredentialStateCleared", result.activeCredentialStateCleared);
                    call.resolve(ret);
                }

                @Override
                public void onError(String code, String message, Throwable cause) {
                    call.reject(message, code, cause instanceof Exception ? (Exception) cause : null);
                }
            }
        );
    }

    @PluginMethod
    public void getSyncMarker(PluginCall call) {
        RestoreCredentialsStorage storage = RestoreCredentialsStorage.fromContext(getContext());
        JSObject ret = new JSObject();
        ret.put("synced", storage.isSynced());
        ret.put("pendingClear", storage.isPendingClear());
        call.resolve(ret);
    }

    @PluginMethod
    public void setSyncMarker(PluginCall call) {
        if (!call.getData().has("synced")) {
            call.reject("synced boolean is required.", RestoreCredentialsManager.CODE_INVALID_REQUEST);
            return;
        }
        boolean synced = call.getBoolean("synced", false);
        RestoreCredentialsStorage storage = RestoreCredentialsStorage.fromContext(getContext());
        try {
            storage.setSynced(synced);
            call.resolve();
        } catch (IOException e) {
            call.reject("Failed to update sync marker: " + e.getMessage(), RestoreCredentialsManager.CODE_UNKNOWN, e);
        }
    }

    @PluginMethod
    public void getPluginVersion(PluginCall call) {
        JSObject ret = new JSObject();
        ret.put("version", pluginVersion);
        call.resolve(ret);
    }

    private String resolveRpId(String providedRpId) {
        if (providedRpId != null && !providedRpId.trim().isEmpty()) {
            return providedRpId;
        }
        try {
            return RestoreCredentialsCodec.sanitizeDefaultRpId(getContext().getPackageName());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
