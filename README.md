# @capgo/capacitor-android-restore-credentials

<a href="https://capgo.app/?ref=plugin_android_restore_credentials"><img src="https://capgo.app/readme-banner.svg?repo=Cap-go/capacitor-android-restore-credentials" alt="Capgo - Build Capacitor apps with AI, ship updates instantly" /></a>

<div align="center">
  <p><b>Capgo</b>: push fixes to your Capacitor users in minutes, build signed iOS and Android apps without a Mac, and roll back in one click.</p>
  <h2><a href="https://capgo.app/register/?ref=plugin_android_restore_credentials">➡️ Get started for free</a></h2>
  <p>14-day free trial</p>
</div>

> 🤖 **Building with an AI coding agent?** Install [Capgo skills](https://capgo.app/skills/?ref=plugin_android_restore_credentials) so Claude Code, Codex, Cursor, Copilot, or Gemini CLI know how to install and use `@capgo/capacitor-android-restore-credentials` in your Capacitor app: `npx skills add Cap-go/capgo-skills`. Then ask your agent: *"Add @capgo/capacitor-android-restore-credentials to my Capacitor app and wire it up."* [Agent setup guides](https://capgo.app/agents/?ref=plugin_android_restore_credentials) · [Hosted MCP](https://capgo.app/docs/ai/mcp/?ref=plugin_android_restore_credentials)

Capacitor plugin for **Android Restore Credentials** (Google Play's April 2027 **Zero-Tap Sign-In** restoration requirement). Works alongside any login method — email/password, OTP, OAuth, SSO, passkeys, or custom JWT — with no Social Login SDK, no Google OAuth Web Client ID, and no `assetlinks.json` required.

## Documentation

- **Plugin documentation:** https://capgo.app/docs/plugins/android-restore-credentials/
- **Plugin page & tutorial:** https://capgo.app/plugins/capacitor-android-restore-credentials/
- **All Capgo plugins:** https://capgo.app/plugins/

## Built and maintained with AI

We build, improve and fix our plugins with heavy use of AI, so issues usually get fixed in under a day and pull requests get feedback the same day. A human still reviews, tests and merges 50+ pull requests daily.

- Most plugin issues get a fix pull request the same day, often within a couple of hours, and are usually resolved in one to two days.
- Every pull request goes through our AI review system, usually within minutes.
- Our AI pre-checks tests, code review, conventions and security, then a human reviews, tests and merges.
- A human, Martin, reviews, tests and merges 50+ pull requests every day.
- In the last 90 days, 95% of plugin issues were resolved.

[Learn more about how we build with AI](https://capgo.app/docs/plugins/ai-engineering/)

## Compatibility

| Plugin version | Capacitor compatibility | Maintained | npm dist-tag |
| -------------- | ----------------------- | ---------- | ------------ |
| v9.\*.\*       | v9.\*.\*                | ✅          | `latest`     |
| v8.\*.\*       | v8.\*.\*                | ✅          | `lts-v8`     |

Install the major matching your Capacitor version:

```bash
# Capacitor 9
bun add @capgo/capacitor-android-restore-credentials
# or: npm install @capgo/capacitor-android-restore-credentials

# Capacitor 8
bun add @capgo/capacitor-android-restore-credentials@^8.0.0
# or: npm install @capgo/capacitor-android-restore-credentials@^8.0.0

bunx cap sync
```

## Requirements & Scope

Google Play requires mobile and tablet apps with optional or mandatory sign-in to automatically restore signed-in sessions on new Android devices starting **April 2027**.

- **Android version:** Android 9 (API level 28) or higher.
- **Google Play services (WebAuthn restore key):** `242200000` (v24.22) or higher.
- **Google Play services (`largeBlob` extension):** `264300000` (v26.43) or higher.
- **Library dependency:** `androidx.credentials:credentials:1.6.0` and `androidx.credentials:credentials-play-services-auth:1.6.0` (bundled by this plugin).
- **Digital Asset Links:** **Not required.** Restore keys are bound to your app package name and signing-certificate SHA-256 hash automatically.
- **iOS:** Apple offers no equivalent Restore Credentials API or App Store mandate. `isSupported()` resolves with `{ supported: false, largeBlobSupported: false, platform: 'ios' }`, and Android-only methods reject with code `UNSUPPORTED`. Cross-platform apps typically rely on iCloud Keychain (`kSecAttrSynchronizable`) or synced passkeys on iOS.
- **Scope note:** Restore Credentials migrates sessions to a **new device** via E2EE cloud backup or direct device-to-device (D2D) transfer. Uninstalling the app deletes the local restore key on that device (for same-device reinstall persistence, see `@capgo/capacitor-persistent-account`).
- **One key per app package:** Google Play services stores one active restore key per app package per device. Creating a new key overwrites the previous one on that device.

## Install

You can use our AI-Assisted Setup to install the plugin:

```bash
npx skills add https://github.com/cap-go/capacitor-skills --skill capacitor-plugins
```

Or install manually:

```bash
# Capacitor 9
npm install @capgo/capacitor-android-restore-credentials

# Capacitor 8
npm install @capgo/capacitor-android-restore-credentials@^8.0.0

npx cap sync
```

## Choosing an Integration Path

| Path | Best for | Server work | Min GMS |
| ---- | -------- | ----------- | ------- |
| **1. Standard WebAuthn verification (recommended)** | Apps with or adding WebAuthn/passkeys, highest security | Dedicated challenge & verify endpoints | `242200000` (v24.22) |
| **2. `largeBlob` token/metadata restore** | OAuth/SSO/JWT apps without a WebAuthn server | Reuse existing token-refresh endpoint | `264300000` (v26.43) |

### Path 1: Standard WebAuthn Server Verification (Recommended)

```ts
import { AndroidRestoreCredentials } from '@capgo/capacitor-android-restore-credentials';

// 1. After sign-in / sign-up (or on launch if already signed in and !synced)
async function registerRestoreKey() {
  const { supported } = await AndroidRestoreCredentials.isSupported();
  if (!supported) return;

  const { synced } = await AndroidRestoreCredentials.getSyncMarker();
  if (synced) return;

  const creationOptionsJson = await fetchCreationOptionsFromServer();
  const created = await AndroidRestoreCredentials.createRestoreCredential({
    requestJson: creationOptionsJson,
    isCloudBackupEnabled: true, // automatically falls back to false on E2eeUnavailableException
  });

  await verifyAndStoreRestoreKeyOnServer(created.responseJson);
  await AndroidRestoreCredentials.setSyncMarker({ synced: true });
}

// 2. Tier 2 foreground fallback on new device launch (when no local session exists)
async function tryRestoreSession() {
  const { supported } = await AndroidRestoreCredentials.isSupported();
  if (!supported) return false;

  const requestOptionsJson = await fetchUnauthenticatedRequestOptionsFromServer();
  const result = await AndroidRestoreCredentials.getRestoreCredential({
    requestJson: requestOptionsJson,
  });

  if (!result.hasCredential || !result.responseJson) {
    return false;
  }

  const verifyResponse = await verifyRestoreAssertionOnServer(result.responseJson);
  if (verifyResponse.status === 401) {
    // Permanent revocation: clear the stale local key so future launches don't retry it.
    await AndroidRestoreCredentials.clearRestoreCredential();
    return false;
  }

  if (verifyResponse.ok) {
    // Leave synced marker unset on the new device so it creates its own fresh restore key
    // (decoupled from the old device's credId and re-enabling cloud backup).
    return true;
  }

  // Transient error (offline / 5xx): keep the restore key intact for retry.
  return false;
}

// 3. Sign-out or remote session invalidation (dual clear + write-ahead pending-clear marker)
async function signOut() {
  await AndroidRestoreCredentials.clearRestoreCredential({
    clearActiveCredentialState: true,
    clearSyncMarker: true,
  });
}
```

### Path 2: `largeBlob` Session/Token Restore (No WebAuthn Server Required)

Requires Google Play services `264300000` (v26.43) or higher. Older Play services versions degrade gracefully without failing credential creation (`largeBlobSupported: false`).

```ts
import { AndroidRestoreCredentials } from '@capgo/capacitor-android-restore-credentials';

// After sign-in / token refresh on the old device:
async function saveSessionForDeviceMigration(userId: string, userName: string, refreshToken: string) {
  const support = await AndroidRestoreCredentials.isSupported();
  if (!support.largeBlobSupported) return;

  const created = await AndroidRestoreCredentials.createLocalRestoreCredential({
    rpName: 'My App',
    userId,
    userName,
  });

  if (created.largeBlobSupported) {
    const written = await AndroidRestoreCredentials.writeLargeBlob({
      data: JSON.stringify({ refreshToken }),
    });
    if (written.written) {
      await AndroidRestoreCredentials.setSyncMarker({ synced: true });
    }
  }
}

// On the new device when no local session exists:
async function restoreSessionFromLargeBlob() {
  const support = await AndroidRestoreCredentials.isSupported();
  if (!support.supported) return false;

  const result = await AndroidRestoreCredentials.readLargeBlob();
  if (!result.hasCredential || !result.data) {
    // Do NOT delete the restore key if data is null — GMS may still be updating past 26.43.
    return false;
  }

  const { refreshToken } = JSON.parse(result.data);
  const ok = await exchangeRefreshTokenWithBackend(refreshToken);
  if (!ok) {
    await AndroidRestoreCredentials.clearRestoreCredential();
    return false;
  }
  return true;
}
```

> **Security note for `largeBlob`:** Because Restore Credentials runs silently (`uv = false`) and token-only apps skip WebAuthn signature verification, check `isSupported().isDeviceSecure` before displaying sensitive data, rotate refresh tokens on exchange, overwrite `largeBlob` whenever tokens rotate, and always call `clearRestoreCredential()` on sign-out.

## Tier 1 Background Restoration (`BackupAgent.onRestoreFinished`)

This plugin does **not** modify `android:allowBackup` in your manifest. If your host app has `android:allowBackup="true"` (the Android default), you can restore sessions in the background during new-device setup so push notifications and sync resume before the user opens the app.

1. Add a `BackupAgent` subclass in your Android app module calling `RestoreCredentialsBackupHelper`:

```java
package com.example.app;

import android.app.backup.BackupAgent;
import android.app.backup.BackupDataInput;
import android.app.backup.BackupDataOutput;
import android.os.ParcelFileDescriptor;
import androidx.annotation.NonNull;
import app.capgo.androidrestorecredentials.RestoreCredentialsBackupHelper;

public class AppBackupAgent extends BackupAgent {
    @Override
    public void onBackup(ParcelFileDescriptor oldState, BackupDataOutput data, ParcelFileDescriptor newState) {}

    @Override
    public void onRestore(BackupDataInput data, int appVersionCode, ParcelFileDescriptor newState) {}

    @Override
    public void onRestoreFinished() {
        super.onRestoreFinished();
        String requestOptionsJson = fetchUnauthenticatedRequestOptionsFromServer();
        RestoreCredentialsBackupHelper.onRestoreFinished(
            this,
            requestOptionsJson,
            RestoreCredentialsBackupHelper.DEFAULT_TIMEOUT_MS, // 15s (under Android's 30s limit)
            new RestoreCredentialsBackupHelper.Callback() {
                @Override
                public void onSuccess(@NonNull String responseJson) {
                    verifyAndPersistSessionOnServer(responseJson);
                    // Refresh and upload FCM token here if your app uses push notifications.
                }

                @Override
                public void onNoCredential() {}

                @Override
                public void onError(@NonNull String code, @NonNull String message) {
                    // Leave the restore key intact so Tier 2 foreground launch can retry.
                }
            }
        );
    }
}
```

For `largeBlob`-only apps without a WebAuthn server, use `RestoreCredentialsBackupHelper.onRestoreFinishedReadLargeBlob(this, null, RestoreCredentialsBackupHelper.DEFAULT_TIMEOUT_MS, callback)` instead.

2. Register the `BackupAgent` in `android/app/src/main/AndroidManifest.xml`:

```xml
<application
    android:allowBackup="true"
    android:backupAgent=".AppBackupAgent"
    android:fullBackupOnly="true">
    <property
        android:name="android.app.backup.PROPERTY_USE_RESTRICTED_BACKUP_MODE"
        android:value="false" />
</application>
```

- Do **not** add `android:fullBackupOnly="true"` if your app already uses a legacy key-value `BackupAgent`.
- Exclude raw auth tokens and hardware-bound `AndroidKeyStore` ciphertext from backup in `data_extraction_rules.xml` (both `<cloud-backup>` and `<device-transfer>`). The plugin's `synced` and `pendingClear` markers are already stored in `Context.getNoBackupFilesDir()`.
- Push notification tokens (FCM) are **not** restored automatically — fetch and send a fresh token to your backend after session restoration.

## Backend Guidelines (WebAuthn Path)

When using standard WebAuthn server verification, follow Google's five backend rules:

1. **Separate restore keys from passkeys:** Store restore keys with a dedicated credential type so they never appear in user-facing passkey management UIs. Restore keys return `up = true`, `uv = false`, `signCount = 0`, `BE = true`, and `BS = false`. Restrict `uv = false` registration to a dedicated authenticated restore-key endpoint and accept `uv = false` only on dedicated restore-key assertion endpoints.
2. **Validate `clientDataJSON.origin`:** Google Play services emits `android:apk-key-hash:<unpadded-base64url-sha256>` of your app signing certificate. Allow only your Play App Signing release certificate origin in production.
3. **Support `1:N` multidevice mapping:** A user may hold multiple active restore keys (one per device). Transferring to a new device rewraps the same `credId` under the destination device's `AndroidKeyStore`.
4. **Transition TTL vs immediate revocation:** Single-device sign-out before a transfer completes shares the same `credId`. Keep `credId` valid for a transition TTL if single-device sign-out should not break in-flight migrations, or revoke immediately if your security policy requires immediate single-device revocation.
5. **Authoritative server revocation:** On password reset, global sign-out, or lost/stolen device reports, deactivate the affected `credId`(s) on your server immediately (returning HTTP `401 Unauthorized`).

<!-- capgo-related-plugins:start -->
## Related Capgo Plugins

### Need more features? Full-suite Capgo plugins

This plugin is a focused, lightweight package. If you need a broader authentication suite in one plugin:

- [`@capgo/capacitor-social-login`](https://github.com/Cap-go/capacitor-social-login) ([docs](https://capgo.app/docs/plugins/social-login/)) — Full-suite Google, Apple, Facebook, Twitter/X, Telegram, LinkedIn, TikTok, and OAuth2 login. Includes basic `google#*RestoreCredential` calls when you already use Google Social Login.

### Complementary Capgo plugins

- [`@capgo/capacitor-passkey`](https://github.com/Cap-go/capacitor-passkey) ([docs](https://capgo.app/docs/plugins/passkey/)) — Cross-platform WebAuthn passkeys with a `navigator.credentials` shim on iOS and Android (reuses the same WebAuthn server verification stack).
- [`@capgo/capacitor-oauth`](https://github.com/Cap-go/capacitor-oauth) ([docs](https://capgo.app/docs/plugins/oauth/)) — Lightweight generic OAuth 2.0 & OpenID Connect (PKCE S256) login for Okta, Auth0, Entra ID, Keycloak, and Cognito.
- [`@capgo/capacitor-autofill-save-password`](https://github.com/Cap-go/capacitor-autofill-save-password) ([docs](https://capgo.app/docs/plugins/autofill-save-password/)) — Native Credential Manager and Keychain username/password autofill prompts.
- [`@capgo/capacitor-secure-storage`](https://github.com/Cap-go/capacitor-secure-storage) ([docs](https://capgo.app/docs/plugins/secure-storage/)) — Encrypted local key-value storage backed by iOS Keychain and Android Keystore.
- [`@capgo/capacitor-native-biometric`](https://github.com/Cap-go/capacitor-native-biometric) ([docs](https://capgo.app/docs/plugins/native-biometric/)) — Face ID, Touch ID, fingerprint, and device-PIN biometric step-up verification (recommended on sensitive screens after silent `uv = false` restore).
- [`@capgo/capacitor-persistent-account`](https://github.com/Cap-go/capacitor-persistent-account) ([docs](https://capgo.app/docs/plugins/persistent-account/)) — Same-device reinstall account persistence (Android `AccountManager` / iOS Keychain), complementing new-device-only Restore Credentials.
- [`@capgo/capacitor-icloud-kv`](https://github.com/Cap-go/capacitor-icloud-kv) — Cross-device non-secret state sync via iCloud KVS on iOS and Android Backup.
- [`@capgo/capacitor-android-age-signals`](https://github.com/Cap-go/capacitor-android-age-signals) ([docs](https://capgo.app/docs/plugins/age-signals/)) — Google Play Age Signals API compliance plugin for Android.
- [`@capgo/capacitor-updater`](https://github.com/Cap-go/capacitor-updater) ([docs](https://capgo.app/docs/plugins/updater/)) — Instant OTA live updates for Capacitor apps without app store review delays.

Browse every Capgo Capacitor plugin in the [Capgo plugin directory](https://capgo.app/plugins/) and [plugin documentation](https://capgo.app/docs/plugins/), or view all repositories on [github.com/Cap-go](https://github.com/Cap-go).
<!-- capgo-related-plugins:end -->

## API

<docgen-index>

* [`isSupported()`](#issupported)
* [`createRestoreCredential(...)`](#createrestorecredential)
* [`createLocalRestoreCredential(...)`](#createlocalrestorecredential)
* [`getRestoreCredential(...)`](#getrestorecredential)
* [`writeLargeBlob(...)`](#writelargeblob)
* [`readLargeBlob(...)`](#readlargeblob)
* [`clearRestoreCredential(...)`](#clearrestorecredential)
* [`getSyncMarker()`](#getsyncmarker)
* [`setSyncMarker(...)`](#setsyncmarker)
* [`getPluginVersion()`](#getpluginversion)
* [Interfaces](#interfaces)

</docgen-index>

<docgen-api>
<!--Update the source file JSDoc comments and rerun docgen to update the docs below-->

Capacitor plugin for Android Restore Credentials (Google Play Zero-Tap Sign-In restoration).

Works alongside any authentication method (email/password, OTP, OAuth, SSO, passkeys, JWT)
without requiring Social Login or Digital Asset Links (`assetlinks.json`).

On iOS and Web, `isSupported()` resolves with `supported: false` and Android-only methods reject
with code `UNSUPPORTED`.

### isSupported()

```typescript
isSupported() => Promise<RestoreCredentialsSupportResult>
```

Check whether Android Restore Credentials and the `largeBlob` extension are supported
on the current runtime and device.

**Returns:** <code>Promise&lt;<a href="#restorecredentialssupportresult">RestoreCredentialsSupportResult</a>&gt;</code>

**Since:** 8.0.0

--------------------


### createRestoreCredential(...)

```typescript
createRestoreCredential(options: CreateRestoreCredentialOptions) => Promise<CreateRestoreCredentialResult>
```

Create a restore key using server-supplied WebAuthn `PublicKeyCredentialCreationOptionsJSON`.

Automatically retries with `isCloudBackupEnabled: false` if `E2eeUnavailableException` is thrown
and `fallbackToDeviceToDevice` is `true` (default). If a write-ahead pending clear marker exists,
the stale restore key is cleared before creating the new key.

| Param         | Type                                                                                      |
| ------------- | ----------------------------------------------------------------------------------------- |
| **`options`** | <code><a href="#createrestorecredentialoptions">CreateRestoreCredentialOptions</a></code> |

**Returns:** <code>Promise&lt;<a href="#createrestorecredentialresult">CreateRestoreCredentialResult</a>&gt;</code>

**Since:** 8.0.0

--------------------


### createLocalRestoreCredential(...)

```typescript
createLocalRestoreCredential(options: CreateLocalRestoreCredentialOptions) => Promise<CreateRestoreCredentialResult>
```

Create a restore key locally with `largeBlob` support negotiated (`support: "preferred"`),
intended for apps without a WebAuthn server (requires Google Play services 26.43+).

Check `result.largeBlobSupported` before calling `writeLargeBlob()`.

| Param         | Type                                                                                                |
| ------------- | --------------------------------------------------------------------------------------------------- |
| **`options`** | <code><a href="#createlocalrestorecredentialoptions">CreateLocalRestoreCredentialOptions</a></code> |

**Returns:** <code>Promise&lt;<a href="#createrestorecredentialresult">CreateRestoreCredentialResult</a>&gt;</code>

**Since:** 8.0.0

--------------------


### getRestoreCredential(...)

```typescript
getRestoreCredential(options: GetRestoreCredentialOptions) => Promise<GetRestoreCredentialResult>
```

Silently retrieve the restore key using server-supplied WebAuthn `PublicKeyCredentialRequestOptionsJSON`.

Resolves with `{ hasCredential: false, responseJson: null }` when no restore key exists
(`NoCredentialException`) or when a write-ahead pending clear marker is active.

| Param         | Type                                                                                |
| ------------- | ----------------------------------------------------------------------------------- |
| **`options`** | <code><a href="#getrestorecredentialoptions">GetRestoreCredentialOptions</a></code> |

**Returns:** <code>Promise&lt;<a href="#getrestorecredentialresult">GetRestoreCredentialResult</a>&gt;</code>

**Since:** 8.0.0

--------------------


### writeLargeBlob(...)

```typescript
writeLargeBlob(options: WriteLargeBlobOptions) => Promise<WriteLargeBlobResult>
```

Write up to 16 KiB of data (such as a refresh token or routing metadata) into the restore key's
`largeBlob` extension using a locally generated challenge.

Requires Google Play services 26.43+ and a restore key created with `largeBlob` support.

| Param         | Type                                                                    |
| ------------- | ----------------------------------------------------------------------- |
| **`options`** | <code><a href="#writelargebloboptions">WriteLargeBlobOptions</a></code> |

**Returns:** <code>Promise&lt;<a href="#writelargeblobresult">WriteLargeBlobResult</a>&gt;</code>

**Since:** 8.0.0

--------------------


### readLargeBlob(...)

```typescript
readLargeBlob(options?: ReadLargeBlobOptions | undefined) => Promise<ReadLargeBlobResult>
```

Read the restore key's `largeBlob` payload using a locally generated challenge.

Never deletes the restore key when `data` is `null` (the new device may still be running
Google Play services older than 26.43 during initial setup).

| Param         | Type                                                                  |
| ------------- | --------------------------------------------------------------------- |
| **`options`** | <code><a href="#readlargebloboptions">ReadLargeBlobOptions</a></code> |

**Returns:** <code>Promise&lt;<a href="#readlargeblobresult">ReadLargeBlobResult</a>&gt;</code>

**Since:** 8.0.0

--------------------


### clearRestoreCredential(...)

```typescript
clearRestoreCredential(options?: ClearRestoreCredentialOptions | undefined) => Promise<ClearRestoreCredentialResult>
```

Delete the stored restore key (and optionally active Credential Manager session state)
using a write-ahead pending clear marker in `noBackupFilesDir`.

Call this unconditionally on sign-out and on permanent server revocation (for example HTTP 401).

| Param         | Type                                                                                    |
| ------------- | --------------------------------------------------------------------------------------- |
| **`options`** | <code><a href="#clearrestorecredentialoptions">ClearRestoreCredentialOptions</a></code> |

**Returns:** <code>Promise&lt;<a href="#clearrestorecredentialresult">ClearRestoreCredentialResult</a>&gt;</code>

**Since:** 8.0.0

--------------------


### getSyncMarker()

```typescript
getSyncMarker() => Promise<SyncMarkerResult>
```

Read the local `synced` and `pendingClear` marker state from Android `Context.getNoBackupFilesDir()`.

On iOS and Web, resolves with `{ synced: false, pendingClear: false }`.

**Returns:** <code>Promise&lt;<a href="#syncmarkerresult">SyncMarkerResult</a>&gt;</code>

**Since:** 8.0.0

--------------------


### setSyncMarker(...)

```typescript
setSyncMarker(options: SetSyncMarkerOptions) => Promise<void>
```

Set or clear the local `synced` marker in Android `Context.getNoBackupFilesDir()`.

Call `setSyncMarker({ synced: true })` only after your server confirms registration
(or after `writeLargeBlob` succeeds for token-only apps).

| Param         | Type                                                                  |
| ------------- | --------------------------------------------------------------------- |
| **`options`** | <code><a href="#setsyncmarkeroptions">SetSyncMarkerOptions</a></code> |

**Since:** 8.0.0

--------------------


### getPluginVersion()

```typescript
getPluginVersion() => Promise<PluginVersionResult>
```

Returns the platform implementation version marker.

**Returns:** <code>Promise&lt;<a href="#pluginversionresult">PluginVersionResult</a>&gt;</code>

**Since:** 8.0.0

--------------------


### Interfaces


#### RestoreCredentialsSupportResult

Capability and environment status for Android Restore Credentials.

| Prop                     | Type                                     | Description                                                                                                                                                                                                                         |
| ------------------------ | ---------------------------------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **`supported`**          | <code>boolean</code>                     | Whether Android Restore Credentials is supported on the current device. Requires Android 9 (API level 28)+ and Google Play services `242200000` (v24.22)+.                                                                          |
| **`largeBlobSupported`** | <code>boolean</code>                     | Whether the WebAuthn `largeBlob` extension is supported for storing session tokens or account metadata (up to 16 KiB) without a WebAuthn server. Requires Android 9 (API level 28)+ and Google Play services `264300000` (v26.43)+. |
| **`platform`**           | <code>'android' \| 'ios' \| 'web'</code> | Current runtime platform.                                                                                                                                                                                                           |
| **`androidApiLevel`**    | <code>number</code>                      | Android SDK API level, when running on Android.                                                                                                                                                                                     |
| **`gmsVersionCode`**     | <code>number</code>                      | Installed Google Play services version code (`com.google.android.gms`), when available on Android.                                                                                                                                  |
| **`isDeviceSecure`**     | <code>boolean</code>                     | Whether the device has a lock screen set (`KeyguardManager.isDeviceSecure()`), when running on Android.                                                                                                                             |
| **`reason`**             | <code>string</code>                      | Human-readable explanation when Restore Credentials is unsupported.                                                                                                                                                                 |


#### CreateRestoreCredentialResult

Result returned after creating a restore credential.

| Prop                     | Type                 | Description                                                                                                                                                                                                         |
| ------------------------ | -------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **`responseJson`**       | <code>string</code>  | WebAuthn `AuthenticatorAttestationResponse` JSON string returned by Credential Manager. Send this to your relying party server to verify and register the restore key, then call `setSyncMarker({ synced: true })`. |
| **`cloudBackupEnabled`** | <code>boolean</code> | Whether the created restore key was stored with cloud backup enabled. Will be `false` if `isCloudBackupEnabled` was `false` or if it fell back to D2D after `E2eeUnavailableException`.                             |
| **`largeBlobSupported`** | <code>boolean</code> | Whether Google Play services confirmed `largeBlob` support (`clientExtensionResults.largeBlob.supported === true`). Always `false` on Google Play services older than `264300000` (v26.43).                         |


#### CreateRestoreCredentialOptions

Options for creating a restore credential using server-issued WebAuthn creation options.

| Prop                           | Type                 | Description                                                                                                                                                                                                                                                    | Default            |
| ------------------------------ | -------------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ------------------ |
| **`requestJson`**              | <code>string</code>  | WebAuthn `PublicKeyCredentialCreationOptionsJSON` string from your server. Must include `challenge`, `rp.id`, and an unpadded Base64URL `user.id` decoding to 1–64 bytes. Set `authenticatorSelection.userVerification` to `"discouraged"` (or `"preferred"`). |                    |
| **`isCloudBackupEnabled`**     | <code>boolean</code> | Enables end-to-end encrypted cloud backup of the restore key when the device has Android Backup and a knowledge-factor screen lock (PIN, pattern, or password) enabled.                                                                                        | <code>true</code>  |
| **`fallbackToDeviceToDevice`** | <code>boolean</code> | When `true` and cloud backup creation fails with `E2eeUnavailableException`, automatically retry with `isCloudBackupEnabled: false` so local device-to-device (D2D) transfers remain supported.                                                                | <code>true</code>  |
| **`requestLargeBlobSupport`**  | <code>boolean</code> | When `true`, injects `extensions.largeBlob = { support: "preferred" }` into the request JSON if `extensions.largeBlob` is not already specified.                                                                                                               | <code>false</code> |


#### CreateLocalRestoreCredentialOptions

Options for creating a local restore credential configured for the WebAuthn `largeBlob`
extension (no WebAuthn server required; requires Google Play services 26.43+).

Provide either `userId` (UTF-8 string encoding to 1–64 bytes) or `userIdBase64Url`
(unpadded Base64URL decoding to 1–64 bytes), not both.

| Prop                           | Type                 | Description                                                                                                                                                                    | Default           |
| ------------------------------ | -------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ | ----------------- |
| **`rpId`**                     | <code>string</code>  | Relying party ID (domain name without scheme/port, or package name with `_` replaced by `-`). Defaults to the app's Android package name with underscores replaced by hyphens. |                   |
| **`rpName`**                   | <code>string</code>  | Human-readable relying party name (for example your app name).                                                                                                                 |                   |
| **`userId`**                   | <code>string</code>  | UTF-8 user identifier whose UTF-8 encoding is between 1 and 64 bytes. Mutually exclusive with `userIdBase64Url`.                                                               |                   |
| **`userIdBase64Url`**          | <code>string</code>  | Unpadded RFC 4648 Base64URL user identifier decoding to between 1 and 64 bytes. Mutually exclusive with `userId`.                                                              |                   |
| **`userName`**                 | <code>string</code>  | Account username passed to the WebAuthn user entity.                                                                                                                           |                   |
| **`userDisplayName`**          | <code>string</code>  | Optional human-readable display name. Defaults to `userName`.                                                                                                                  |                   |
| **`isCloudBackupEnabled`**     | <code>boolean</code> | Enables end-to-end encrypted cloud backup of the restore key.                                                                                                                  | <code>true</code> |
| **`fallbackToDeviceToDevice`** | <code>boolean</code> | When `true` and cloud backup creation fails with `E2eeUnavailableException`, automatically retry with `isCloudBackupEnabled: false` for local D2D transfer.                    | <code>true</code> |


#### GetRestoreCredentialResult

Result returned when attempting to retrieve a restore credential.

| Prop                     | Type                        | Description                                                                                                                                                        |
| ------------------------ | --------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| **`hasCredential`**      | <code>boolean</code>        | `true` when a restore credential was retrieved; `false` when no restore key exists (`NoCredentialException`) or retrieval is suppressed by a pending clear marker. |
| **`responseJson`**       | <code>string \| null</code> | WebAuthn `AuthenticatorAssertionResponse` JSON string when `hasCredential` is `true`, otherwise `null`.                                                            |
| **`largeBlobBase64Url`** | <code>string \| null</code> | Unpadded Base64URL `largeBlob` bytes from `clientExtensionResults.largeBlob.blob`, when present.                                                                   |
| **`largeBlobText`**      | <code>string \| null</code> | UTF-8 decoded `largeBlob` payload when present and valid UTF-8.                                                                                                    |


#### GetRestoreCredentialOptions

Options for silently retrieving a restore credential.

| Prop                | Type                 | Description                                                                                                                                                                                                  | Default            |
| ------------------- | -------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ | ------------------ |
| **`requestJson`**   | <code>string</code>  | WebAuthn `PublicKeyCredentialRequestOptionsJSON` string from your server. Must include `challenge` and should include the same `rpId` used during creation with `allowCredentials: []` (or omitted).         |                    |
| **`readLargeBlob`** | <code>boolean</code> | When `true`, injects `extensions.largeBlob = { read: true }` if `extensions.largeBlob` is not already present. Fails with `INVALID_REQUEST` if `extensions.largeBlob.write` is already set in `requestJson`. | <code>false</code> |


#### WriteLargeBlobResult

Result returned after writing a `largeBlob` payload.

| Prop               | Type                 | Description                                                                                 |
| ------------------ | -------------------- | ------------------------------------------------------------------------------------------- |
| **`written`**      | <code>boolean</code> | Whether Google Play services confirmed `clientExtensionResults.largeBlob.written === true`. |
| **`responseJson`** | <code>string</code>  | Raw WebAuthn assertion response JSON returned by Credential Manager.                        |


#### WriteLargeBlobOptions

Options for writing up to 16 KiB of data into the restore credential's `largeBlob` extension.

Provide either `data` (UTF-8 string) or `dataBase64Url` (unpadded Base64URL), not both.

| Prop                | Type                | Description                                                                                                                                |
| ------------------- | ------------------- | ------------------------------------------------------------------------------------------------------------------------------------------ |
| **`rpId`**          | <code>string</code> | Relying party ID matching the created restore credential. Defaults to the app's Android package name with underscores replaced by hyphens. |
| **`data`**          | <code>string</code> | UTF-8 text payload (maximum 16,384 UTF-8 bytes). Mutually exclusive with `dataBase64Url`.                                                  |
| **`dataBase64Url`** | <code>string</code> | Unpadded RFC 4648 Base64URL payload (maximum 16,384 decoded bytes). Mutually exclusive with `data`.                                        |


#### ReadLargeBlobResult

Result returned after reading a `largeBlob` payload from the restore credential.

| Prop                | Type                        | Description                                                                                                                              |
| ------------------- | --------------------------- | ---------------------------------------------------------------------------------------------------------------------------------------- |
| **`hasCredential`** | <code>boolean</code>        | `true` when a restore credential was retrieved; `false` when no restore key exists or retrieval is suppressed by a pending clear marker. |
| **`data`**          | <code>string \| null</code> | UTF-8 decoded `largeBlob` string when a blob was stored and Google Play services supports `largeBlob`, otherwise `null`.                 |
| **`dataBase64Url`** | <code>string \| null</code> | Unpadded Base64URL `largeBlob` string when present, otherwise `null`.                                                                    |
| **`responseJson`**  | <code>string \| null</code> | Raw WebAuthn assertion response JSON when `hasCredential` is `true`, otherwise `null`.                                                   |


#### ReadLargeBlobOptions

Options for reading the `largeBlob` payload using a locally generated challenge.

| Prop       | Type                | Description                                                                                                                                |
| ---------- | ------------------- | ------------------------------------------------------------------------------------------------------------------------------------------ |
| **`rpId`** | <code>string</code> | Relying party ID matching the created restore credential. Defaults to the app's Android package name with underscores replaced by hyphens. |


#### ClearRestoreCredentialResult

Result returned after clearing the restore credential.

| Prop                               | Type                 | Description                                                                                                                                             |
| ---------------------------------- | -------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **`cleared`**                      | <code>boolean</code> | Whether `TYPE_CLEAR_RESTORE_CREDENTIAL` succeeded.                                                                                                      |
| **`activeCredentialStateCleared`** | <code>boolean</code> | Whether the default non-restore `ClearCredentialStateRequest()` succeeded (`false` when skipped or when no active credential provider session existed). |


#### ClearRestoreCredentialOptions

Options for clearing the restore credential on sign-out or session revocation.

| Prop                             | Type                 | Description                                                                                                                                                                                                                                           | Default           |
| -------------------------------- | -------------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ----------------- |
| **`clearActiveCredentialState`** | <code>boolean</code> | When `true`, also calls `clearCredentialState(new ClearCredentialStateRequest())` before clearing `TYPE_CLEAR_RESTORE_CREDENTIAL`, matching Google's dual-clear guidance. A failure on the non-restore clear does not block clearing the restore key. | <code>true</code> |
| **`clearSyncMarker`**            | <code>boolean</code> | When `true`, removes the local `synced` marker in `noBackupFilesDir` after clearing succeeds.                                                                                                                                                         | <code>true</code> |


#### SyncMarkerResult

State of the local non-backed-up marker files stored in Android `Context.getNoBackupFilesDir()`.

| Prop               | Type                 | Description                                                                                                                                                            |
| ------------------ | -------------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **`synced`**       | <code>boolean</code> | Whether a restore credential has been marked as synced on this specific device. Stored in `noBackupFilesDir` so Android Auto Backup never copies it onto a new device. |
| **`pendingClear`** | <code>boolean</code> | Whether a write-ahead pending clear marker exists (meaning a previous clear failed or was interrupted). Retrieval is suppressed while `pendingClear` is `true`.        |


#### SetSyncMarkerOptions

Options for updating the local non-backed-up sync marker.

| Prop         | Type                 | Description                                                                                                                                                                      |
| ------------ | -------------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **`synced`** | <code>boolean</code> | `true` after your server confirms restore credential registration (or after local `largeBlob` setup completes); `false` to remove the marker so creation retries on next launch. |


#### PluginVersionResult

Plugin version payload.

| Prop          | Type                | Description                                                 |
| ------------- | ------------------- | ----------------------------------------------------------- |
| **`version`** | <code>string</code> | Version identifier returned by the platform implementation. |

</docgen-api>
