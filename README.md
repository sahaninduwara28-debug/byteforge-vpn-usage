# ByteForge VPN Usage — Android

Native Android WebView app for the existing ByteForge VPN usage checker.

## Features
- Opens the original website: https://vpndatausage.electrohub.lk/usage
- Keeps the website's own VPN-link input and usage-check workflow.
- Includes a Saved Links manager: save a label and a VLESS or Trojan subscription link, apply a saved link to the website field, or delete it.
- Saved links are encrypted locally with AES-256-GCM using an Android Keystore key. No app backend or cloud sync is used for saved links.
- Android backup is disabled to avoid copying the encrypted vault into device backups.

## Build APK with GitHub Actions
1. Open the repository's Actions tab.
2. Choose Build Android APK.
3. Select Run workflow on the main branch.
4. Open the completed run and download the byteforge-vpn-usage-debug-apk artifact.
5. Extract the artifact ZIP and install app-debug.apk on Android.

This is a debug APK for device testing, not a Play Store release-signed APK.

## Security and use
- VLESS/Trojan links contain credentials. Keep them private; never add real links to source files, GitHub issues, or screenshots.
- The saved-link vault is local to this Android installation. Clearing app data or uninstalling the app can remove the saved links; there is no cloud recovery.
- USE LINK attempts to insert the selected link into the website's VPN input. It does not submit the form; review the field and tap CHECK MY USAGE yourself.
- If the website input cannot be found, the app copies the link to the clipboard for manual pasting.
