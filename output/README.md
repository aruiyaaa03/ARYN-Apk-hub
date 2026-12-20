# ARYN App Store Build Output

## Android APK (Generated)

- **File:** `output/android/aryn-app-store-v1.0.0-debug.apk`
- **Metadata:** `output/android/build-info.json`
- **Application ID:** `com.aistudio.arynappstore.zqyra`
- **Version:** `1.0.0` (build `1`)
- **Build Type:** `debug` (signed with `debug.keystore`)
- **Size:** `33,929,403` bytes (`~32.4 MB`)
- **SHA-256:** `ae8907c650c9a91cec0a6a27ead0bd3dba2b036b502801b848ed1d98a04aa851`

### Producing a Signed Release APK

Release keystore environment variables (`KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD`) are not set in this build container. To generate a signed release APK/AAB, export the project or use the AI Studio settings menu with your upload keystore configured, and run:

```bash
./gradlew :app:assembleRelease
```

## Other Platforms

Windows, macOS, and Linux builds are not produced by this Android build environment.
