# GoodReader Android release signing

GoodReader's CI always runs unit tests and creates a debug APK. It creates a **signed release APK** only after all four repository Actions secrets below have been configured.

## 1. Create a permanent upload/release key

Run this on your own computer with a JDK installed. The command prompts for the keystore password and certificate details:

```bash
keytool -genkeypair -v -keystore goodreader-release.jks -keyalg RSA -keysize 4096 -validity 10000 -alias goodreader
```

- Keep `goodreader-release.jks` outside the Git repository.
- Keep at least two secure offline backups of the keystore and its passwords.
- Never send the keystore or passwords in chat, commit them, or upload them to the repository.
- Losing this key can prevent future signed updates from installing over this release.

## 2. Convert the keystore to Base64

PowerShell:

```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes("goodreader-release.jks")) | Set-Clipboard
```

macOS/Linux:

```bash
base64 < goodreader-release.jks | tr -d '\n'
```

## 3. Add four GitHub Actions secrets

Open the repository's **Settings → Secrets and variables → Actions → New repository secret** and add:

| Secret name | Value |
|---|---|
| `ANDROID_KEYSTORE_BASE64` | The Base64 output from step 2 |
| `ANDROID_KEYSTORE_PASSWORD` | The keystore password |
| `ANDROID_KEY_ALIAS` | `goodreader` (unless you chose another alias) |
| `ANDROID_KEY_PASSWORD` | The key password |

Do not put any of these values in source files or workflow YAML.

## 4. Build

Push a commit to `release/android-finalization` or manually run **Build GoodReader APK** from Actions.

- `GoodReader-debug-apk` is always produced for internal testing.
- CI also compiles the release variant on every run. Before permanent secrets are configured, it uses a throwaway key only for build validation and does not upload that APK.
- `GoodReader-release-apk` appears only when all four permanent secrets are present. It contains the signed, non-minified release APK.

## Important: moving from a debug install to the release install

Android does not allow an APK signed with the new permanent release key to update an app signed with the debug key. Before installing the first release APK:

1. In GoodReader, create and copy out a fresh library backup.
2. Keep the original EPUB/PDF/DOCX/TXT files somewhere safe; the app backup contains library metadata and settings, not the source documents.
3. Uninstall the debug app, install the signed release APK, restore the backup, and re-import source documents if prompted.

After that first migration, all future release APKs signed with this same key can update the app normally without uninstalling it.
