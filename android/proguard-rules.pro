# Keep Tier 1 BackupAgent helper and callbacks for host app R8/ProGuard builds.
-keep class app.capgo.androidrestorecredentials.RestoreCredentialsBackupHelper { *; }
-keep interface app.capgo.androidrestorecredentials.RestoreCredentialsBackupHelper$Callback { *; }
-keep interface app.capgo.androidrestorecredentials.RestoreCredentialsBackupHelper$LargeBlobCallback { *; }
