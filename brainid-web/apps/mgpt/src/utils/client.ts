import type { BrainIdSession } from '@brainid/authentication';
import { createManagementAuthenticationClient } from '@brainid/authentication';
import { createJsonStorage } from '@brainid/share-utils';

const SESSION_KEY = 'brainid.mgpt.session';
const sessionStorageJson = createJsonStorage(sessionStorage);

export const authClient = createManagementAuthenticationClient({
  storage: {
    read: () => sessionStorageJson.get<BrainIdSession>(SESSION_KEY),
    write: (session) => sessionStorageJson.set(SESSION_KEY, session),
    clear: () => sessionStorageJson.remove(SESSION_KEY)
  }
});
