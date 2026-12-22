import { WebPlugin } from '@capacitor/core';

import type {
  AndroidRestoreCredentialsPlugin,
  ClearRestoreCredentialOptions,
  ClearRestoreCredentialResult,
  CreateLocalRestoreCredentialOptions,
  CreateRestoreCredentialOptions,
  CreateRestoreCredentialResult,
  GetRestoreCredentialOptions,
  GetRestoreCredentialResult,
  PluginVersionResult,
  ReadLargeBlobOptions,
  ReadLargeBlobResult,
  RestoreCredentialsSupportResult,
  SetSyncMarkerOptions,
  SyncMarkerResult,
  WriteLargeBlobOptions,
  WriteLargeBlobResult,
} from './definitions';

const UNSUPPORTED_MESSAGE = 'Android Restore Credentials is only supported on Android.';

export class AndroidRestoreCredentialsWeb extends WebPlugin implements AndroidRestoreCredentialsPlugin {
  async isSupported(): Promise<RestoreCredentialsSupportResult> {
    return {
      supported: false,
      largeBlobSupported: false,
      platform: 'web',
      reason: UNSUPPORTED_MESSAGE,
    };
  }

  async createRestoreCredential(_options: CreateRestoreCredentialOptions): Promise<CreateRestoreCredentialResult> {
    void _options;
    throw this.unavailable(UNSUPPORTED_MESSAGE);
  }

  async createLocalRestoreCredential(
    _options: CreateLocalRestoreCredentialOptions,
  ): Promise<CreateRestoreCredentialResult> {
    void _options;
    throw this.unavailable(UNSUPPORTED_MESSAGE);
  }

  async getRestoreCredential(_options: GetRestoreCredentialOptions): Promise<GetRestoreCredentialResult> {
    void _options;
    throw this.unavailable(UNSUPPORTED_MESSAGE);
  }

  async writeLargeBlob(_options: WriteLargeBlobOptions): Promise<WriteLargeBlobResult> {
    void _options;
    throw this.unavailable(UNSUPPORTED_MESSAGE);
  }

  async readLargeBlob(_options?: ReadLargeBlobOptions): Promise<ReadLargeBlobResult> {
    void _options;
    throw this.unavailable(UNSUPPORTED_MESSAGE);
  }

  async clearRestoreCredential(_options?: ClearRestoreCredentialOptions): Promise<ClearRestoreCredentialResult> {
    void _options;
    throw this.unavailable(UNSUPPORTED_MESSAGE);
  }

  async getSyncMarker(): Promise<SyncMarkerResult> {
    return {
      synced: false,
      pendingClear: false,
    };
  }

  async setSyncMarker(_options: SetSyncMarkerOptions): Promise<void> {
    void _options;
    return;
  }

  async getPluginVersion(): Promise<PluginVersionResult> {
    return {
      version: 'web',
    };
  }
}
