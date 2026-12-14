# RashX Usage — Android

A separate Android WebView app for the existing website:

https://usage.rashx.online/

## Included
- Optional Lite Mode to reduce background video, CSS animations, transitions and backdrop filters for smoother scrolling.
- Lite Mode is enabled by default and can be switched off in the app toolbar.
- HTML video auto-play requires a user gesture while Lite Mode is enabled.
- Dedicated Android application ID, app label and launcher icon.
- Loads the existing website inside an Android WebView.
- JavaScript, DOM storage and persistent website cookies.
- Back navigation, reload button and loading progress.
- Website file-upload picker support.
- Download support through Android Download Manager.
- HTTPS redirects, external app links and TLS certificate validation.
- Offline / website-unavailable screen with Retry.
- HTTP 429 detection with a wait notice and no automatic retry.

## Build
Open the repository's **Actions** tab and select **Build RashX Usage APK**, or push a change to the `rashx-usage-app` branch. Download the `rashx-usage-apk` artifact from the successful workflow run and install `app-debug.apk`.

This is a debug APK for personal device testing, not a Play Store release-signed build.

## Testing note
The target website could not be opened from the build environment during initial setup. The app is a general-purpose WebView shell. Confirm the website's sign-in, usage lookup, upload/download and any CAPTCHA flow on an Android phone. The app does not change the website or bypass its access controls.
