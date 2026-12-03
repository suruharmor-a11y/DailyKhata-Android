# DailyKhata release signing (Windows)

## Why this is required

The retained CI APKs were built with the Android debug certificate. A debug APK is not a production release, and its signing identity is not a persistent release identity. The repository has no recoverable JKS in its current tree or the inspected source/build artifacts. A newly generated release key therefore becomes the permanent identity for future production updates.

**Do not uninstall an existing DailyKhata installation until you have exported an encrypted in-app backup and verified the backup passphrase.** A new release key cannot update an app signed with a different certificate. If the old installation was a CI/debug build, Android will reject an in-place update; uninstalling can erase its local database. Restore the encrypted backup after installing the new signed APK.

## One-time owner action

1. Install JDK 17 and GitHub CLI on the Windows PC.
2. Open PowerShell in the repository checkout on branch `main`.
3. Authenticate GitHub CLI as a repository administrator with both repository and workflow scopes: `gh auth login -s repo -s workflow`.
4. Run:

   ```powershell
   .\scripts\setup-release-signing.ps1
   ```

5. Confirm `CREATE NEW KEY`, then enter two strong passwords when prompted. Password input is hidden.
6. The script creates `%USERPROFILE%\DailyKhataSigning\DailyKhata-release.jks`, verifies the key certificate, and writes these four Actions Secrets directly through GitHub CLI standard input:
   - `DAILYKHATA_RELEASE_KEYSTORE_BASE64`
   - `DAILYKHATA_RELEASE_STORE_PASSWORD`
   - `DAILYKHATA_RELEASE_KEY_ALIAS`
   - `DAILYKHATA_RELEASE_KEY_PASSWORD`

The script does not print secret values, does not place the JKS in the repository, and queues the GitHub Actions verification workflow. It refuses to overwrite an existing JKS.

## Keystore custody

- Keep at least two secure offline backups of the JKS (for example, encrypted removable storage in separate secure locations).
- Do not email it, upload it to the public repository, or put it in the source ZIP.
- Store the passwords in a password manager.
- Never regenerate or replace this JKS for an update. Losing it means losing the ability to sign compatible updates under this app identity.

## Release gate

The GitHub workflow must pass Kotlin compilation, unit tests, emulator instrumentation, release APK signature verification, and emulator install/launch before publishing. The workflow will not publish a debug-signed APK as a production release.
