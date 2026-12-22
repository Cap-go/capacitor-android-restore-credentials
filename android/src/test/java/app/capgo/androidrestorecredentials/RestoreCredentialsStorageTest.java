package app.capgo.androidrestorecredentials;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class RestoreCredentialsStorageTest {

    @Rule
    public TemporaryFolder temporaryFolder = new TemporaryFolder();

    @Test
    public void managesSyncedAndPendingClearMarkersInNoBackupDir() throws Exception {
        File dir = new File(temporaryFolder.getRoot(), "no_backup");
        RestoreCredentialsStorage storage = new RestoreCredentialsStorage(dir);

        assertFalse(storage.isSynced());
        assertFalse(storage.isPendingClear());

        storage.setSynced(true);
        assertTrue(storage.isSynced());
        assertFalse(storage.isPendingClear());
        assertTrue(new File(dir, RestoreCredentialsStorage.SYNCED_MARKER_NAME).exists());

        storage.setPendingClear(true);
        assertTrue(storage.isPendingClear());
        assertTrue(new File(dir, RestoreCredentialsStorage.PENDING_CLEAR_MARKER_NAME).exists());

        // Setting true twice or false twice should be idempotent.
        storage.setSynced(true);
        storage.setPendingClear(true);
        storage.setPendingClear(false);
        storage.setPendingClear(false);
        storage.setSynced(false);
        storage.setSynced(false);

        assertFalse(storage.isSynced());
        assertFalse(storage.isPendingClear());
    }
}
