package app.capgo.androidrestorecredentials;

import android.content.Context;
import java.io.File;
import java.io.IOException;

/**
 * Manages non-backed-up marker files inside Android {@link Context#getNoBackupFilesDir()}.
 *
 * <p>Files stored here are automatically excluded from Android Auto Backup so a synced flag from
 * the previous device never prevents a new device from rotating its own restore credential.
 */
final class RestoreCredentialsStorage {

    static final String SYNCED_MARKER_NAME = "capgo_restore_credentials_synced";
    static final String PENDING_CLEAR_MARKER_NAME = "capgo_restore_credentials_pending_clear";

    private final File noBackupDir;

    RestoreCredentialsStorage(File noBackupDir) {
        this.noBackupDir = noBackupDir;
    }

    static RestoreCredentialsStorage fromContext(Context context) {
        Context appContext = context.getApplicationContext();
        Context target = appContext != null ? appContext : context;
        return new RestoreCredentialsStorage(target.getNoBackupFilesDir());
    }

    boolean isSynced() {
        return markerFile(SYNCED_MARKER_NAME).exists();
    }

    void setSynced(boolean synced) throws IOException {
        setMarker(SYNCED_MARKER_NAME, synced);
    }

    boolean isPendingClear() {
        return markerFile(PENDING_CLEAR_MARKER_NAME).exists();
    }

    void setPendingClear(boolean pendingClear) throws IOException {
        setMarker(PENDING_CLEAR_MARKER_NAME, pendingClear);
    }

    private File markerFile(String name) {
        return new File(noBackupDir, name);
    }

    private void setMarker(String name, boolean present) throws IOException {
        File file = markerFile(name);
        if (present) {
            if (!noBackupDir.exists() && !noBackupDir.mkdirs()) {
                throw new IOException("Could not create noBackupFilesDir: " + noBackupDir.getAbsolutePath());
            }
            if (!file.exists() && !file.createNewFile()) {
                throw new IOException("Could not create marker file: " + file.getAbsolutePath());
            }
        } else if (file.exists() && !file.delete()) {
            throw new IOException("Could not delete marker file: " + file.getAbsolutePath());
        }
    }
}
