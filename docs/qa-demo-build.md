# The demo build, for QA against the Firebase emulators

`demo` is a build type of the app for the proxy running in the Firebase
emulators under the project `demo-tieryourlife` (Proxy `CONTRACT.md`,
"End-to-end tests"). It never reaches Play or a real Firebase project:

- its id is `com.artiuillab.tieryourlife.demo`, which no Play listing or
  Firebase project knows, and `bundleDemo` stops the build;
- its own `app/src/demo/google-services.json` names `demo-tieryourlife` with
  placeholder values, not keys;
- Auth and Storage go to the emulators, and the proxy to
  `http://10.0.2.2:5001/demo-tieryourlife/europe-west1/`. Plain HTTP is
  allowed to `10.0.2.2` only, in this build only;
- it installs no App Check provider: the proxy there asks for none. Debug,
  fast and release are unchanged;
- Crashlytics collection is off, and usage statistics are not sent (not a Play install).

It runs on an Android emulator on the same computer as the Firebase emulators
(`10.0.2.2` is that computer, seen from the Android emulator).

## Build

```powershell
./gradlew.bat :app:assembleDemo --max-workers=2 --console=plain
```

The APK is `app/build/outputs/apk/demo/app-demo.apk`. Build it on its own, not
in the same Gradle run as another variant: the proxy address is chosen for the
whole run.

## Run

1. In the Proxy repository: `npm --prefix functions run emulators:e2e`
   (Java on PATH), then once `npm --prefix functions run seed:e2e` for the
   sections, a topic and the owner.
2. `adb install -r app-demo.apk` on an Android emulator.
3. Google sign-in cannot reach the Auth emulator. To be signed in, push a file
   with an e-mail, a password and, for a new account, a name, one per line, and
   start the app. It signs in, or makes the account, and deletes the file:

   ```powershell
   adb shell mkdir -p /sdcard/Android/data/com.artiuillab.tieryourlife.demo/files
   adb push demo-account.txt /sdcard/Android/data/com.artiuillab.tieryourlife.demo/files/
   ```

   The seeded owner (a moderator) is `owner@e2e.test` with the password in the
   Proxy's `functions/scripts/seed-e2e.ts`. Any other `@e2e.test` address makes a
   fresh account. Without the file the app runs as a guest.

## What the emulators do not do

As the contract lists: picture search finds nothing, pictures from other sites
become a one-pixel copy, TMDB answers empty, and generation fails. Pictures of
published lists point at `firebasestorage.googleapis.com`, so the app shows
them blank. Sign-out and the account choice after Google sign-in cannot be
tried here.
