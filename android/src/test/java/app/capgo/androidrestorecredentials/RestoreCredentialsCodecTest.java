package app.capgo.androidrestorecredentials;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import org.json.JSONObject;
import org.junit.Test;

public class RestoreCredentialsCodecTest {

    @Test
    public void base64UrlRoundTripsUnpadded() {
        byte[][] samples = new byte[][] {
            new byte[0],
            new byte[] {0x01},
            new byte[] {0x01, 0x02},
            new byte[] {(byte) 0xfb, (byte) 0xff, (byte) 0xfe},
            "hello-world-restore-key".getBytes(StandardCharsets.UTF_8)
        };
        for (byte[] sample : samples) {
            String encoded = RestoreCredentialsCodec.encodeBase64Url(sample);
            assertFalse(encoded.contains("="));
            assertFalse(encoded.contains("+"));
            assertFalse(encoded.contains("/"));
            assertArrayEquals(sample, RestoreCredentialsCodec.decodeBase64Url(encoded));
        }
    }

    @Test
    public void decodeBase64UrlRejectsStandardBase64AndPadding() {
        assertThrows(IllegalArgumentException.class, () -> RestoreCredentialsCodec.decodeBase64Url("ab=="));
        assertThrows(IllegalArgumentException.class, () -> RestoreCredentialsCodec.decodeBase64Url("ab+c"));
        assertThrows(IllegalArgumentException.class, () -> RestoreCredentialsCodec.decodeBase64Url("ab/c"));
        assertThrows(IllegalArgumentException.class, () -> RestoreCredentialsCodec.decodeBase64Url("a"));
    }

    @Test
    public void sanitizeDefaultRpIdReplacesUnderscores() {
        assertEquals("com.example.my-app", RestoreCredentialsCodec.sanitizeDefaultRpId("com.example.my_app"));
    }

    @Test
    public void validateRpIdRejectsInvalidValues() {
        RestoreCredentialsCodec.validateRpId("example.com");
        RestoreCredentialsCodec.validateRpId("app.capgo.demo-app");
        assertThrows(IllegalArgumentException.class, () -> RestoreCredentialsCodec.validateRpId("https://example.com"));
        assertThrows(IllegalArgumentException.class, () -> RestoreCredentialsCodec.validateRpId("example.com:8443"));
        assertThrows(IllegalArgumentException.class, () -> RestoreCredentialsCodec.validateRpId("example.com/auth"));
        assertThrows(IllegalArgumentException.class, () -> RestoreCredentialsCodec.validateRpId(""));
    }

    @Test
    public void validateCreateRequestJsonEnforcesFieldsAndUserIdBounds() {
        String validUserId = RestoreCredentialsCodec.encodeBase64Url("user-123".getBytes(StandardCharsets.UTF_8));
        String valid =
            "{\"challenge\":\"abc\",\"rp\":{\"id\":\"example.com\",\"name\":\"Example\"},\"user\":{\"id\":\"" +
            validUserId +
            "\",\"name\":\"ada\"}}";
        RestoreCredentialsCodec.validateCreateRequestJson(valid);

        String tooLongUserId = RestoreCredentialsCodec.encodeBase64Url(new byte[65]);
        String tooLong =
            "{\"challenge\":\"abc\",\"rp\":{\"id\":\"example.com\"},\"user\":{\"id\":\"" + tooLongUserId + "\",\"name\":\"ada\"}}";
        assertThrows(IllegalArgumentException.class, () -> RestoreCredentialsCodec.validateCreateRequestJson(tooLong));
        assertThrows(IllegalArgumentException.class, () -> RestoreCredentialsCodec.validateCreateRequestJson("{}"));
        assertThrows(IllegalArgumentException.class, () ->
            RestoreCredentialsCodec.validateCreateRequestJson("{\"challenge\":\"abc\",\"rp\":{},\"user\":{\"id\":\"aa\"}}")
        );
    }

    @Test
    public void validateGetRequestJsonRejectsReadAndWriteTogether() {
        String valid = "{\"challenge\":\"abc\",\"rpId\":\"example.com\",\"extensions\":{\"largeBlob\":{\"read\":true}}}";
        RestoreCredentialsCodec.validateGetRequestJson(valid);

        String conflict = "{\"challenge\":\"abc\",\"extensions\":{\"largeBlob\":{\"read\":true,\"write\":\"YWJj\"}}}";
        assertThrows(IllegalArgumentException.class, () -> RestoreCredentialsCodec.validateGetRequestJson(conflict));
    }

    @Test
    public void injectLargeBlobSupportAndReadPreserveExistingExtensions() throws Exception {
        String userId = RestoreCredentialsCodec.encodeBase64Url(new byte[] {1, 2, 3});
        String createJson =
            "{\"challenge\":\"abc\",\"rp\":{\"id\":\"example.com\"},\"user\":{\"id\":\"" + userId + "\"},\"extensions\":{\"custom\":true}}";
        JSONObject withSupport = new JSONObject(RestoreCredentialsCodec.injectLargeBlobSupport(createJson));
        assertTrue(withSupport.getJSONObject("extensions").getBoolean("custom"));
        assertEquals("preferred", withSupport.getJSONObject("extensions").getJSONObject("largeBlob").getString("support"));

        String getJson = "{\"challenge\":\"abc\",\"extensions\":{\"custom\":1}}";
        JSONObject withRead = new JSONObject(RestoreCredentialsCodec.injectLargeBlobRead(getJson));
        assertEquals(1, withRead.getJSONObject("extensions").getInt("custom"));
        assertTrue(withRead.getJSONObject("extensions").getJSONObject("largeBlob").getBoolean("read"));

        String writeJson = "{\"challenge\":\"abc\",\"extensions\":{\"largeBlob\":{\"write\":\"YWJj\"}}}";
        assertThrows(IllegalArgumentException.class, () -> RestoreCredentialsCodec.injectLargeBlobRead(writeJson));
    }

    @Test
    public void buildLocalCreationOptionsJsonProducesValidStructure() throws Exception {
        String json = RestoreCredentialsCodec.buildLocalCreationOptionsJson(
            "app.capgo.demo",
            "Demo App",
            "user-42".getBytes(StandardCharsets.UTF_8),
            "ada@example.com",
            null
        );
        JSONObject root = new JSONObject(json);
        assertEquals("app.capgo.demo", root.getJSONObject("rp").getString("id"));
        assertEquals("Demo App", root.getJSONObject("rp").getString("name"));
        assertEquals("ada@example.com", root.getJSONObject("user").getString("displayName"));
        assertEquals(-7, root.getJSONArray("pubKeyCredParams").getJSONObject(0).getInt("alg"));
        assertEquals("discouraged", root.getJSONObject("authenticatorSelection").getString("userVerification"));
        assertEquals("preferred", root.getJSONObject("extensions").getJSONObject("largeBlob").getString("support"));
        assertEquals(32, RestoreCredentialsCodec.decodeBase64Url(root.getString("challenge")).length);
    }

    @Test
    public void largeBlobWriteEnforces16KiBLimit() throws Exception {
        byte[] exactMax = new byte[RestoreCredentialsCodec.MAX_LARGE_BLOB_BYTES];
        Arrays.fill(exactMax, (byte) 'a');
        String writeJson = RestoreCredentialsCodec.buildLargeBlobWriteRequestJson("example.com", exactMax);
        JSONObject root = new JSONObject(writeJson);
        String encoded = root.getJSONObject("extensions").getJSONObject("largeBlob").getString("write");
        assertEquals(RestoreCredentialsCodec.MAX_LARGE_BLOB_BYTES, RestoreCredentialsCodec.decodeBase64Url(encoded).length);

        byte[] overLimit = new byte[RestoreCredentialsCodec.MAX_LARGE_BLOB_BYTES + 1];
        assertThrows(RestoreCredentialsCodec.LargeBlobTooLargeException.class, () ->
            RestoreCredentialsCodec.buildLargeBlobWriteRequestJson("example.com", overLimit)
        );
    }

    @Test
    public void parseLargeBlobResponsesHandlesMissingAndNullValues() {
        assertTrue(RestoreCredentialsCodec.parseLargeBlobSupported("{\"clientExtensionResults\":{\"largeBlob\":{\"supported\":true}}}"));
        assertFalse(RestoreCredentialsCodec.parseLargeBlobSupported("{}"));
        assertTrue(RestoreCredentialsCodec.parseLargeBlobWritten("{\"clientExtensionResults\":{\"largeBlob\":{\"written\":true}}}"));
        assertFalse(RestoreCredentialsCodec.parseLargeBlobWritten("{\"clientExtensionResults\":{\"largeBlob\":{\"written\":false}}}"));

        String encoded = RestoreCredentialsCodec.encodeBase64Url("{\"refreshToken\":\"rt_1\"}".getBytes(StandardCharsets.UTF_8));
        String response = "{\"clientExtensionResults\":{\"largeBlob\":{\"blob\":\"" + encoded + "\"}}}";
        assertEquals(encoded, RestoreCredentialsCodec.extractLargeBlobBase64Url(response));
        assertEquals("{\"refreshToken\":\"rt_1\"}", RestoreCredentialsCodec.decodeLargeBlobText(encoded));
        assertNull(RestoreCredentialsCodec.extractLargeBlobBase64Url("{\"clientExtensionResults\":{\"largeBlob\":{\"blob\":null}}}"));
        assertNull(RestoreCredentialsCodec.extractLargeBlobBase64Url("{}"));
    }

    @Test
    public void gmsVersionThresholdsMatchAndroidDocs() {
        assertFalse(RestoreCredentialsCodec.isGmsVersionSupported(242199999L));
        assertTrue(RestoreCredentialsCodec.isGmsVersionSupported(242200000L));
        assertFalse(RestoreCredentialsCodec.isLargeBlobGmsVersionSupported(264299999L));
        assertTrue(RestoreCredentialsCodec.isLargeBlobGmsVersionSupported(264300000L));
    }
}
