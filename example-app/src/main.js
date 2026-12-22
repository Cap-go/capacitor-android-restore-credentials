import './style.css';

import { Capacitor } from '@capacitor/core';
import { AndroidRestoreCredentials } from '@capgo/capacitor-android-restore-credentials';

// Stand-in until @capgo/capacitor-updater is bundled in the example app; satisfies Capgo CLI notifyAppReady check.
const CapacitorUpdater = {
  notifyAppReady: async () => undefined,
};

if (Capacitor.isNativePlatform()) {
  void CapacitorUpdater.notifyAppReady().catch((error) => {
    console.error('CapacitorUpdater.notifyAppReady failed', error);
  });
}

const output = document.getElementById('plugin-output');
const userIdInput = document.getElementById('user-id');
const userNameInput = document.getElementById('user-name');
const blobDataInput = document.getElementById('blob-data');

const setOutput = (value) => {
  output.textContent = typeof value === 'string' ? value : JSON.stringify(value, null, 2);
};

const runAction = async (fn) => {
  try {
    const result = await fn();
    setOutput(result ?? 'OK');
  } catch (error) {
    setOutput(`Error (${error?.code ?? 'UNKNOWN'}): ${error?.message ?? error}`);
  }
};

document.getElementById('check-supported').addEventListener('click', () => {
  void runAction(() => AndroidRestoreCredentials.isSupported());
});

document.getElementById('get-marker').addEventListener('click', () => {
  void runAction(() => AndroidRestoreCredentials.getSyncMarker());
});

document.getElementById('set-marker-true').addEventListener('click', () => {
  void runAction(async () => {
    await AndroidRestoreCredentials.setSyncMarker({ synced: true });
    return AndroidRestoreCredentials.getSyncMarker();
  });
});

document.getElementById('create-local').addEventListener('click', () => {
  void runAction(() =>
    AndroidRestoreCredentials.createLocalRestoreCredential({
      rpName: '@capgo/capacitor-android-restore-credentials',
      userId: userIdInput.value,
      userName: userNameInput.value,
    }),
  );
});

document.getElementById('write-blob').addEventListener('click', () => {
  void runAction(() =>
    AndroidRestoreCredentials.writeLargeBlob({
      data: blobDataInput.value,
    }),
  );
});

document.getElementById('read-blob').addEventListener('click', () => {
  void runAction(() => AndroidRestoreCredentials.readLargeBlob());
});

document.getElementById('clear-cred').addEventListener('click', () => {
  void runAction(() => AndroidRestoreCredentials.clearRestoreCredential());
});

document.getElementById('get-version').addEventListener('click', () => {
  void runAction(() => AndroidRestoreCredentials.getPluginVersion());
});
