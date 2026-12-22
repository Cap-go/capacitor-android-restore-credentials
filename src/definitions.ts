/**
 * Error codes returned by `@capgo/capacitor-android-restore-credentials`.
 *
 * @since 8.0.0
 */
export type RestoreCredentialsErrorCode =
  | 'UNSUPPORTED'
  | 'INVALID_REQUEST'
  | 'E2EE_UNAVAILABLE'
  | 'LARGE_BLOB_TOO_LARGE'
  | 'LARGE_BLOB_UNSUPPORTED'
  | 'CLEAR_FAILED'
  | 'CANCELLED'
  | 'UNKNOWN';

/**
 * Capability and environment status for Android Restore Credentials.
 *
 * @since 8.0.0
 */
export interface RestoreCredentialsSupportResult {
  /**
   * Whether Android Restore Credentials is supported on the current device.
   * Requires Android 9 (API level 28)+ and Google Play services `242200000` (v24.22)+.
   */
  supported: boolean;

  /**
   * Whether the WebAuthn `largeBlob` extension is supported for storing session tokens
   * or account metadata (up to 16 KiB) without a WebAuthn server.
   * Requires Android 9 (API level 28)+ and Google Play services `264300000` (v26.43)+.
   */
  largeBlobSupported: boolean;

  /**
   * Current runtime platform.
   */
  platform: 'android' | 'ios' | 'web';

  /**
   * Android SDK API level, when running on Android.
   */
  androidApiLevel?: number;

  /**
   * Installed Google Play services version code (`com.google.android.gms`), when available on Android.
   */
  gmsVersionCode?: number;

  /**
   * Whether the device has a lock screen set (`KeyguardManager.isDeviceSecure()`), when running on Android.
   */
  isDeviceSecure?: boolean;

  /**
   * Human-readable explanation when Restore Credentials is unsupported.
   */
  reason?: string;
}

/**
 * Options for creating a restore credential using server-issued WebAuthn creation options.
 *
 * @since 8.0.0
 */
export interface CreateRestoreCredentialOptions {
  /**
   * WebAuthn `PublicKeyCredentialCreationOptionsJSON` string from your server.
   * Must include `challenge`, `rp.id`, and an unpadded Base64URL `user.id` decoding to 1–64 bytes.
   * Set `authenticatorSelection.userVerification` to `"discouraged"` (or `"preferred"`).
   */
  requestJson: string;

  /**
   * Enables end-to-end encrypted cloud backup of the restore key when the device has
   * Android Backup and a knowledge-factor screen lock (PIN, pattern, or password) enabled.
   *
   * @default true
   */
  isCloudBackupEnabled?: boolean;

  /**
   * When `true` and cloud backup creation fails with `E2eeUnavailableException`,
   * automatically retry with `isCloudBackupEnabled: false` so local device-to-device (D2D)
   * transfers remain supported.
   *
   * @default true
   */
  fallbackToDeviceToDevice?: boolean;

  /**
   * When `true`, injects `extensions.largeBlob = { support: "preferred" }` into the
   * request JSON if `extensions.largeBlob` is not already specified.
   *
   * @default false
   */
  requestLargeBlobSupport?: boolean;
}

/**
 * Options for creating a local restore credential configured for the WebAuthn `largeBlob`
 * extension (no WebAuthn server required; requires Google Play services 26.43+).
 *
 * Provide either `userId` (UTF-8 string encoding to 1–64 bytes) or `userIdBase64Url`
 * (unpadded Base64URL decoding to 1–64 bytes), not both.
 *
 * @since 8.0.0
 */
export interface CreateLocalRestoreCredentialOptions {
  /**
   * Relying party ID (domain name without scheme/port, or package name with `_` replaced by `-`).
   * Defaults to the app's Android package name with underscores replaced by hyphens.
   */
  rpId?: string;

  /**
   * Human-readable relying party name (for example your app name).
   */
  rpName: string;

  /**
   * UTF-8 user identifier whose UTF-8 encoding is between 1 and 64 bytes.
   * Mutually exclusive with `userIdBase64Url`.
   */
  userId?: string;

  /**
   * Unpadded RFC 4648 Base64URL user identifier decoding to between 1 and 64 bytes.
   * Mutually exclusive with `userId`.
   */
  userIdBase64Url?: string;

  /**
   * Account username passed to the WebAuthn user entity.
   */
  userName: string;

  /**
   * Optional human-readable display name. Defaults to `userName`.
   */
  userDisplayName?: string;

  /**
   * Enables end-to-end encrypted cloud backup of the restore key.
   *
   * @default true
   */
  isCloudBackupEnabled?: boolean;

  /**
   * When `true` and cloud backup creation fails with `E2eeUnavailableException`,
   * automatically retry with `isCloudBackupEnabled: false` for local D2D transfer.
   *
   * @default true
   */
  fallbackToDeviceToDevice?: boolean;
}

/**
 * Result returned after creating a restore credential.
 *
 * @since 8.0.0
 */
export interface CreateRestoreCredentialResult {
  /**
   * WebAuthn `AuthenticatorAttestationResponse` JSON string returned by Credential Manager.
   * Send this to your relying party server to verify and register the restore key, then call
   * `setSyncMarker({ synced: true })`.
   */
  responseJson: string;

  /**
   * Whether the created restore key was stored with cloud backup enabled.
   * Will be `false` if `isCloudBackupEnabled` was `false` or if it fell back to D2D after
   * `E2eeUnavailableException`.
   */
  cloudBackupEnabled: boolean;

  /**
   * Whether Google Play services confirmed `largeBlob` support (`clientExtensionResults.largeBlob.supported === true`).
   * Always `false` on Google Play services older than `264300000` (v26.43).
   */
  largeBlobSupported: boolean;
}

/**
 * Options for silently retrieving a restore credential.
 *
 * @since 8.0.0
 */
export interface GetRestoreCredentialOptions {
  /**
   * WebAuthn `PublicKeyCredentialRequestOptionsJSON` string from your server.
   * Must include `challenge` and should include the same `rpId` used during creation
   * with `allowCredentials: []` (or omitted).
   */
  requestJson: string;

  /**
   * When `true`, injects `extensions.largeBlob = { read: true }` if `extensions.largeBlob`
   * is not already present. Fails with `INVALID_REQUEST` if `extensions.largeBlob.write`
   * is already set in `requestJson`.
   *
   * @default false
   */
  readLargeBlob?: boolean;
}

/**
 * Result returned when attempting to retrieve a restore credential.
 *
 * @since 8.0.0
 */
export interface GetRestoreCredentialResult {
  /**
   * `true` when a restore credential was retrieved; `false` when no restore key exists
   * (`NoCredentialException`) or retrieval is suppressed by a pending clear marker.
   */
  hasCredential: boolean;

  /**
   * WebAuthn `AuthenticatorAssertionResponse` JSON string when `hasCredential` is `true`,
   * otherwise `null`.
   */
  responseJson: string | null;

  /**
   * Unpadded Base64URL `largeBlob` bytes from `clientExtensionResults.largeBlob.blob`,
   * when present.
   */
  largeBlobBase64Url?: string | null;

  /**
   * UTF-8 decoded `largeBlob` payload when present and valid UTF-8.
   */
  largeBlobText?: string | null;
}

/**
 * Options for writing up to 16 KiB of data into the restore credential's `largeBlob` extension.
 *
 * Provide either `data` (UTF-8 string) or `dataBase64Url` (unpadded Base64URL), not both.
 *
 * @since 8.0.0
 */
export interface WriteLargeBlobOptions {
  /**
   * Relying party ID matching the created restore credential.
   * Defaults to the app's Android package name with underscores replaced by hyphens.
   */
  rpId?: string;

  /**
   * UTF-8 text payload (maximum 16,384 UTF-8 bytes).
   * Mutually exclusive with `dataBase64Url`.
   */
  data?: string;

  /**
   * Unpadded RFC 4648 Base64URL payload (maximum 16,384 decoded bytes).
   * Mutually exclusive with `data`.
   */
  dataBase64Url?: string;
}

/**
 * Result returned after writing a `largeBlob` payload.
 *
 * @since 8.0.0
 */
export interface WriteLargeBlobResult {
  /**
   * Whether Google Play services confirmed `clientExtensionResults.largeBlob.written === true`.
   */
  written: boolean;

  /**
   * Raw WebAuthn assertion response JSON returned by Credential Manager.
   */
  responseJson: string;
}

/**
 * Options for reading the `largeBlob` payload using a locally generated challenge.
 *
 * @since 8.0.0
 */
export interface ReadLargeBlobOptions {
  /**
   * Relying party ID matching the created restore credential.
   * Defaults to the app's Android package name with underscores replaced by hyphens.
   */
  rpId?: string;
}

/**
 * Result returned after reading a `largeBlob` payload from the restore credential.
 *
 * @since 8.0.0
 */
export interface ReadLargeBlobResult {
  /**
   * `true` when a restore credential was retrieved; `false` when no restore key exists
   * or retrieval is suppressed by a pending clear marker.
   */
  hasCredential: boolean;

  /**
   * UTF-8 decoded `largeBlob` string when a blob was stored and Google Play services supports `largeBlob`,
   * otherwise `null`.
   */
  data: string | null;

  /**
   * Unpadded Base64URL `largeBlob` string when present, otherwise `null`.
   */
  dataBase64Url: string | null;

  /**
   * Raw WebAuthn assertion response JSON when `hasCredential` is `true`, otherwise `null`.
   */
  responseJson: string | null;
}

/**
 * Options for clearing the restore credential on sign-out or session revocation.
 *
 * @since 8.0.0
 */
export interface ClearRestoreCredentialOptions {
  /**
   * When `true`, also calls `clearCredentialState(new ClearCredentialStateRequest())`
   * before clearing `TYPE_CLEAR_RESTORE_CREDENTIAL`, matching Google's dual-clear guidance.
   * A failure on the non-restore clear does not block clearing the restore key.
   *
   * @default true
   */
  clearActiveCredentialState?: boolean;

  /**
   * When `true`, removes the local `synced` marker in `noBackupFilesDir` after clearing succeeds.
   *
   * @default true
   */
  clearSyncMarker?: boolean;
}

/**
 * Result returned after clearing the restore credential.
 *
 * @since 8.0.0
 */
export interface ClearRestoreCredentialResult {
  /**
   * Whether `TYPE_CLEAR_RESTORE_CREDENTIAL` succeeded.
   */
  cleared: boolean;

  /**
   * Whether the default non-restore `ClearCredentialStateRequest()` succeeded
   * (`false` when skipped or when no active credential provider session existed).
   */
  activeCredentialStateCleared: boolean;
}

/**
 * State of the local non-backed-up marker files stored in Android `Context.getNoBackupFilesDir()`.
 *
 * @since 8.0.0
 */
export interface SyncMarkerResult {
  /**
   * Whether a restore credential has been marked as synced on this specific device.
   * Stored in `noBackupFilesDir` so Android Auto Backup never copies it onto a new device.
   */
  synced: boolean;

  /**
   * Whether a write-ahead pending clear marker exists (meaning a previous clear failed or
   * was interrupted). Retrieval is suppressed while `pendingClear` is `true`.
   */
  pendingClear: boolean;
}

/**
 * Options for updating the local non-backed-up sync marker.
 *
 * @since 8.0.0
 */
export interface SetSyncMarkerOptions {
  /**
   * `true` after your server confirms restore credential registration (or after local
   * `largeBlob` setup completes); `false` to remove the marker so creation retries on next launch.
   */
  synced: boolean;
}

/**
 * Plugin version payload.
 *
 * @since 8.0.0
 */
export interface PluginVersionResult {
  /**
   * Version identifier returned by the platform implementation.
   */
  version: string;
}

/**
 * Capacitor plugin for Android Restore Credentials (Google Play Zero-Tap Sign-In restoration).
 *
 * Works alongside any authentication method (email/password, OTP, OAuth, SSO, passkeys, JWT)
 * without requiring Social Login or Digital Asset Links (`assetlinks.json`).
 *
 * On iOS and Web, `isSupported()` resolves with `supported: false` and Android-only methods reject
 * with code `UNSUPPORTED`.
 *
 * @since 8.0.0
 */
export interface AndroidRestoreCredentialsPlugin {
  /**
   * Check whether Android Restore Credentials and the `largeBlob` extension are supported
   * on the current runtime and device.
   *
   * @since 8.0.0
   */
  isSupported(): Promise<RestoreCredentialsSupportResult>;

  /**
   * Create a restore key using server-supplied WebAuthn `PublicKeyCredentialCreationOptionsJSON`.
   *
   * Automatically retries with `isCloudBackupEnabled: false` if `E2eeUnavailableException` is thrown
   * and `fallbackToDeviceToDevice` is `true` (default). If a write-ahead pending clear marker exists,
   * the stale restore key is cleared before creating the new key.
   *
   * @since 8.0.0
   */
  createRestoreCredential(options: CreateRestoreCredentialOptions): Promise<CreateRestoreCredentialResult>;

  /**
   * Create a restore key locally with `largeBlob` support negotiated (`support: "preferred"`),
   * intended for apps without a WebAuthn server (requires Google Play services 26.43+).
   *
   * Check `result.largeBlobSupported` before calling `writeLargeBlob()`.
   *
   * @since 8.0.0
   */
  createLocalRestoreCredential(options: CreateLocalRestoreCredentialOptions): Promise<CreateRestoreCredentialResult>;

  /**
   * Silently retrieve the restore key using server-supplied WebAuthn `PublicKeyCredentialRequestOptionsJSON`.
   *
   * Resolves with `{ hasCredential: false, responseJson: null }` when no restore key exists
   * (`NoCredentialException`) or when a write-ahead pending clear marker is active.
   *
   * @since 8.0.0
   */
  getRestoreCredential(options: GetRestoreCredentialOptions): Promise<GetRestoreCredentialResult>;

  /**
   * Write up to 16 KiB of data (such as a refresh token or routing metadata) into the restore key's
   * `largeBlob` extension using a locally generated challenge.
   *
   * Requires Google Play services 26.43+ and a restore key created with `largeBlob` support.
   *
   * @since 8.0.0
   */
  writeLargeBlob(options: WriteLargeBlobOptions): Promise<WriteLargeBlobResult>;

  /**
   * Read the restore key's `largeBlob` payload using a locally generated challenge.
   *
   * Never deletes the restore key when `data` is `null` (the new device may still be running
   * Google Play services older than 26.43 during initial setup).
   *
   * @since 8.0.0
   */
  readLargeBlob(options?: ReadLargeBlobOptions): Promise<ReadLargeBlobResult>;

  /**
   * Delete the stored restore key (and optionally active Credential Manager session state)
   * using a write-ahead pending clear marker in `noBackupFilesDir`.
   *
   * Call this unconditionally on sign-out and on permanent server revocation (for example HTTP 401).
   *
   * @since 8.0.0
   */
  clearRestoreCredential(options?: ClearRestoreCredentialOptions): Promise<ClearRestoreCredentialResult>;

  /**
   * Read the local `synced` and `pendingClear` marker state from Android `Context.getNoBackupFilesDir()`.
   *
   * On iOS and Web, resolves with `{ synced: false, pendingClear: false }`.
   *
   * @since 8.0.0
   */
  getSyncMarker(): Promise<SyncMarkerResult>;

  /**
   * Set or clear the local `synced` marker in Android `Context.getNoBackupFilesDir()`.
   *
   * Call `setSyncMarker({ synced: true })` only after your server confirms registration
   * (or after `writeLargeBlob` succeeds for token-only apps).
   *
   * @since 8.0.0
   */
  setSyncMarker(options: SetSyncMarkerOptions): Promise<void>;

  /**
   * Returns the platform implementation version marker.
   *
   * @since 8.0.0
   */
  getPluginVersion(): Promise<PluginVersionResult>;
}
