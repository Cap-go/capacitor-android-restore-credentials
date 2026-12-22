package app.capgo.androidrestorecredentials;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Arrays;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Pure-Java validation, JSON builders, response parsers, and RFC 4648 unpadded Base64URL codec
 * for Android Restore Credentials.
 *
 * <p>Avoids {@code java.util.Base64} (API 26+) so the same implementation works on Capacitor 8
 * ({@code minSdk 24}) as well as Capacitor 9 and plain JVM unit tests.
 */
public final class RestoreCredentialsCodec {

    public static final int MAX_LARGE_BLOB_BYTES = 16 * 1024;
    public static final int MIN_USER_ID_BYTES = 1;
    public static final int MAX_USER_ID_BYTES = 64;
    public static final int CHALLENGE_BYTES = 32;
    public static final long MIN_GMS_VERSION_CODE = 242200000L;
    public static final long MIN_LARGE_BLOB_GMS_VERSION_CODE = 264300000L;

    private static final char[] BASE64URL_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_".toCharArray();
    private static final int[] BASE64URL_DECODE = buildDecodeTable();
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    public static final class LargeBlobTooLargeException extends IllegalArgumentException {

        public LargeBlobTooLargeException(String message) {
            super(message);
        }
    }

    private RestoreCredentialsCodec() {}

    private static int[] buildDecodeTable() {
        int[] table = new int[128];
        Arrays.fill(table, -1);
        for (int i = 0; i < BASE64URL_ALPHABET.length; i++) {
            table[BASE64URL_ALPHABET[i]] = i;
        }
        return table;
    }

    public static boolean isGmsVersionSupported(long versionCode) {
        return versionCode >= MIN_GMS_VERSION_CODE;
    }

    public static boolean isLargeBlobGmsVersionSupported(long versionCode) {
        return versionCode >= MIN_LARGE_BLOB_GMS_VERSION_CODE;
    }

    public static String encodeBase64Url(byte[] input) {
        if (input == null) {
            throw new IllegalArgumentException("Input bytes must not be null");
        }
        int len = input.length;
        if (len == 0) {
            return "";
        }
        int outLen = ((len * 4) + 2) / 3;
        char[] out = new char[outLen];
        int inPos = 0;
        int outPos = 0;
        while (inPos < len) {
            int b0 = input[inPos++] & 0xff;
            int remaining = len - inPos;
            int b1 = remaining >= 1 ? input[inPos++] & 0xff : 0;
            int b2 = remaining >= 2 ? input[inPos++] & 0xff : 0;

            out[outPos++] = BASE64URL_ALPHABET[b0 >>> 2];
            out[outPos++] = BASE64URL_ALPHABET[((b0 & 0x03) << 4) | (b1 >>> 4)];
            if (remaining >= 1) {
                out[outPos++] = BASE64URL_ALPHABET[((b1 & 0x0f) << 2) | (b2 >>> 6)];
            }
            if (remaining >= 2) {
                out[outPos++] = BASE64URL_ALPHABET[b2 & 0x3f];
            }
        }
        return new String(out);
    }

    public static byte[] decodeBase64Url(String input) {
        if (input == null) {
            throw new IllegalArgumentException("Base64URL string must not be null");
        }
        int len = input.length();
        if (len == 0) {
            return new byte[0];
        }
        if (len % 4 == 1) {
            throw new IllegalArgumentException("Invalid unpadded Base64URL length");
        }
        int[] vals = new int[len];
        for (int i = 0; i < len; i++) {
            char c = input.charAt(i);
            if (c >= 128 || BASE64URL_DECODE[c] < 0) {
                throw new IllegalArgumentException("Invalid Base64URL character");
            }
            vals[i] = BASE64URL_DECODE[c];
        }
        int outLen = (len * 3) / 4;
        byte[] out = new byte[outLen];
        int inPos = 0;
        int outPos = 0;
        while (inPos + 4 <= len) {
            int v0 = vals[inPos++];
            int v1 = vals[inPos++];
            int v2 = vals[inPos++];
            int v3 = vals[inPos++];
            out[outPos++] = (byte) ((v0 << 2) | (v1 >>> 4));
            out[outPos++] = (byte) (((v1 & 0x0f) << 4) | (v2 >>> 2));
            out[outPos++] = (byte) (((v2 & 0x03) << 6) | v3);
        }
        int rem = len - inPos;
        if (rem == 2) {
            int v0 = vals[inPos++];
            int v1 = vals[inPos];
            out[outPos] = (byte) ((v0 << 2) | (v1 >>> 4));
        } else if (rem == 3) {
            int v0 = vals[inPos++];
            int v1 = vals[inPos++];
            int v2 = vals[inPos];
            out[outPos++] = (byte) ((v0 << 2) | (v1 >>> 4));
            out[outPos] = (byte) (((v1 & 0x0f) << 4) | (v2 >>> 2));
        }
        return out;
    }

    public static String generateChallenge() {
        byte[] challenge = new byte[CHALLENGE_BYTES];
        SECURE_RANDOM.nextBytes(challenge);
        return encodeBase64Url(challenge);
    }

    public static String sanitizeDefaultRpId(String packageName) {
        if (packageName == null || packageName.trim().isEmpty()) {
            throw new IllegalArgumentException("Package name is required to derive default rpId");
        }
        String sanitized = packageName.trim().replace('_', '-');
        validateRpId(sanitized);
        return sanitized;
    }

    public static void validateRpId(String rpId) {
        if (rpId == null || rpId.trim().isEmpty()) {
            throw new IllegalArgumentException("rpId is required");
        }
        String trimmed = rpId.trim();
        if (!trimmed.equals(rpId)) {
            throw new IllegalArgumentException("rpId must not contain leading or trailing whitespace");
        }
        if (trimmed.contains("://") || trimmed.contains(":") || trimmed.contains("/")) {
            throw new IllegalArgumentException("rpId must be a domain or package identifier without scheme, port, or path");
        }
        for (int i = 0; i < trimmed.length(); i++) {
            if (Character.isWhitespace(trimmed.charAt(i))) {
                throw new IllegalArgumentException("rpId must not contain whitespace");
            }
        }
    }

    public static JSONObject parseJsonObject(String rawJson, String fieldName) {
        if (rawJson == null || rawJson.trim().isEmpty()) {
            throw new IllegalArgumentException(fieldName + " is required");
        }
        try {
            return new JSONObject(rawJson);
        } catch (JSONException e) {
            throw new IllegalArgumentException(fieldName + " must be valid JSON", e);
        }
    }

    public static JSONObject validateCreateRequestJson(String requestJson) {
        JSONObject root = parseJsonObject(requestJson, "requestJson");
        String challenge = root.optString("challenge", "");
        if (challenge.isEmpty()) {
            throw new IllegalArgumentException("requestJson must include non-empty challenge");
        }
        JSONObject rp = root.optJSONObject("rp");
        if (rp == null) {
            throw new IllegalArgumentException("requestJson must include rp object");
        }
        String rpId = rp.optString("id", "");
        if (rpId.isEmpty()) {
            throw new IllegalArgumentException("requestJson must include rp.id");
        }
        validateRpId(rpId);
        JSONObject user = root.optJSONObject("user");
        if (user == null) {
            throw new IllegalArgumentException("requestJson must include user object");
        }
        String userId = user.optString("id", "");
        if (userId.isEmpty()) {
            throw new IllegalArgumentException("requestJson must include user.id");
        }
        byte[] decodedUserId = decodeBase64Url(userId);
        validateUserIdBytes(decodedUserId);
        return root;
    }

    public static void validateUserIdBytes(byte[] userIdBytes) {
        if (userIdBytes == null || userIdBytes.length < MIN_USER_ID_BYTES || userIdBytes.length > MAX_USER_ID_BYTES) {
            throw new IllegalArgumentException(
                "user.id must decode to between " + MIN_USER_ID_BYTES + " and " + MAX_USER_ID_BYTES + " bytes"
            );
        }
    }

    public static void validateLargeBlobBytes(byte[] payloadBytes) {
        if (payloadBytes == null) {
            throw new IllegalArgumentException("largeBlob payload must not be null");
        }
        if (payloadBytes.length > MAX_LARGE_BLOB_BYTES) {
            throw new LargeBlobTooLargeException(
                "largeBlob payload (" + payloadBytes.length + " bytes) exceeds maximum of " + MAX_LARGE_BLOB_BYTES + " bytes"
            );
        }
    }

    public static JSONObject validateGetRequestJson(String requestJson) {
        JSONObject root = parseJsonObject(requestJson, "requestJson");
        String challenge = root.optString("challenge", "");
        if (challenge.isEmpty()) {
            throw new IllegalArgumentException("requestJson must include non-empty challenge");
        }
        JSONObject extensions = root.optJSONObject("extensions");
        if (extensions != null) {
            JSONObject largeBlob = extensions.optJSONObject("largeBlob");
            if (largeBlob != null) {
                boolean hasRead = largeBlob.has("read") && !largeBlob.isNull("read") && largeBlob.optBoolean("read", false);
                boolean hasWrite = largeBlob.has("write") && !largeBlob.isNull("write");
                if (hasRead && hasWrite) {
                    throw new IllegalArgumentException("extensions.largeBlob cannot specify both read and write in the same request");
                }
            }
        }
        return root;
    }

    public static String injectLargeBlobSupport(String requestJson) {
        JSONObject root = validateCreateRequestJson(requestJson);
        try {
            JSONObject extensions = root.optJSONObject("extensions");
            if (extensions == null) {
                extensions = new JSONObject();
                root.put("extensions", extensions);
            }
            if (!extensions.has("largeBlob") || extensions.isNull("largeBlob")) {
                extensions.put("largeBlob", new JSONObject().put("support", "preferred"));
            }
            return root.toString();
        } catch (JSONException e) {
            throw new IllegalArgumentException("Failed to inject largeBlob support into requestJson", e);
        }
    }

    public static String injectLargeBlobRead(String requestJson) {
        JSONObject root = validateGetRequestJson(requestJson);
        try {
            JSONObject extensions = root.optJSONObject("extensions");
            if (extensions != null) {
                JSONObject existing = extensions.optJSONObject("largeBlob");
                if (existing != null) {
                    if (existing.has("write") && !existing.isNull("write")) {
                        throw new IllegalArgumentException("Cannot combine readLargeBlob with extensions.largeBlob.write");
                    }
                    return root.toString();
                }
            } else {
                extensions = new JSONObject();
                root.put("extensions", extensions);
            }
            extensions.put("largeBlob", new JSONObject().put("read", true));
            return root.toString();
        } catch (JSONException e) {
            throw new IllegalArgumentException("Failed to inject largeBlob read into requestJson", e);
        }
    }

    public static String buildLocalCreationOptionsJson(
        String rpId,
        String rpName,
        byte[] userIdBytes,
        String userName,
        String userDisplayName
    ) {
        validateRpId(rpId);
        if (rpName == null || rpName.trim().isEmpty()) {
            throw new IllegalArgumentException("rpName is required");
        }
        validateUserIdBytes(userIdBytes);
        if (userName == null || userName.trim().isEmpty()) {
            throw new IllegalArgumentException("userName is required");
        }
        String effectiveDisplayName = (userDisplayName == null || userDisplayName.trim().isEmpty()) ? userName : userDisplayName;
        try {
            return new JSONObject()
                .put("challenge", generateChallenge())
                .put("rp", new JSONObject().put("id", rpId).put("name", rpName))
                .put(
                    "user",
                    new JSONObject().put("id", encodeBase64Url(userIdBytes)).put("name", userName).put("displayName", effectiveDisplayName)
                )
                .put("pubKeyCredParams", new JSONArray().put(new JSONObject().put("type", "public-key").put("alg", -7)))
                .put("attestation", "none")
                .put(
                    "authenticatorSelection",
                    new JSONObject().put("requireResidentKey", true).put("residentKey", "required").put("userVerification", "discouraged")
                )
                .put("extensions", new JSONObject().put("largeBlob", new JSONObject().put("support", "preferred")))
                .toString();
        } catch (JSONException e) {
            throw new IllegalArgumentException("Failed to build local creation options JSON", e);
        }
    }

    public static String buildLargeBlobWriteRequestJson(String rpId, byte[] payloadBytes) {
        validateRpId(rpId);
        validateLargeBlobBytes(payloadBytes);
        try {
            return new JSONObject()
                .put("challenge", generateChallenge())
                .put("rpId", rpId)
                .put("extensions", new JSONObject().put("largeBlob", new JSONObject().put("write", encodeBase64Url(payloadBytes))))
                .toString();
        } catch (JSONException e) {
            throw new IllegalArgumentException("Failed to build largeBlob write request JSON", e);
        }
    }

    public static String buildLargeBlobReadRequestJson(String rpId) {
        validateRpId(rpId);
        try {
            return new JSONObject()
                .put("challenge", generateChallenge())
                .put("rpId", rpId)
                .put("extensions", new JSONObject().put("largeBlob", new JSONObject().put("read", true)))
                .toString();
        } catch (JSONException e) {
            throw new IllegalArgumentException("Failed to build largeBlob read request JSON", e);
        }
    }

    public static boolean parseLargeBlobSupported(String responseJson) {
        JSONObject largeBlob = extractLargeBlobExtensionObject(responseJson);
        return largeBlob != null && largeBlob.optBoolean("supported", false);
    }

    public static boolean parseLargeBlobWritten(String responseJson) {
        JSONObject largeBlob = extractLargeBlobExtensionObject(responseJson);
        return largeBlob != null && largeBlob.optBoolean("written", false);
    }

    public static String extractLargeBlobBase64Url(String responseJson) {
        JSONObject largeBlob = extractLargeBlobExtensionObject(responseJson);
        if (largeBlob == null || !largeBlob.has("blob") || largeBlob.isNull("blob")) {
            return null;
        }
        String blob = largeBlob.optString("blob", "");
        return blob.isEmpty() ? null : blob;
    }

    public static String decodeLargeBlobText(String blobBase64Url) {
        if (blobBase64Url == null || blobBase64Url.isEmpty()) {
            return null;
        }
        byte[] bytes = decodeBase64Url(blobBase64Url);
        return new String(bytes, StandardCharsets.UTF_8);
    }

    private static JSONObject extractLargeBlobExtensionObject(String responseJson) {
        if (responseJson == null || responseJson.trim().isEmpty()) {
            return null;
        }
        try {
            JSONObject root = new JSONObject(responseJson);
            JSONObject ext = root.optJSONObject("clientExtensionResults");
            if (ext == null) {
                return null;
            }
            return ext.optJSONObject("largeBlob");
        } catch (JSONException e) {
            return null;
        }
    }
}
