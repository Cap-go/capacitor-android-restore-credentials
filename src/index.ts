import { registerPlugin } from '@capacitor/core';

import type { AndroidRestoreCredentialsPlugin } from './definitions';

const AndroidRestoreCredentials = registerPlugin<AndroidRestoreCredentialsPlugin>('AndroidRestoreCredentials', {
  web: () => import('./web').then((m) => new m.AndroidRestoreCredentialsWeb()),
});

export * from './definitions';
export { AndroidRestoreCredentials };
