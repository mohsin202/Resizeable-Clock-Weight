# Resizeable Clock Weight – Android home-screen widgets

Two resizable, glass-style clock widgets:

| Widget | Shows |
|---|---|
| **Single line** | `02:15` |
| **Double line** | `02` on top, `15` below |

* Min SDK **22** (Android 5.1) · Target / compile SDK **37** (Android 17)
* Resize by long-pressing the widget – digits scale uniformly, they are never stretched.
* Follows the phone's 12 / 24-hour setting. Tapping opens the alarm / clock app.

## Get the APK without Android Studio

1. Create a new repository on GitHub and upload everything in this folder
   (keep the `.github/workflows/build.yml` path exactly).
2. Open the **Actions** tab → **Build APK** → wait for the green tick
   (it also starts by itself on every push; or use **Run workflow**).
3. Open the finished run → **Artifacts** → download **ResizeableClockWeight-apk** → unzip → `ResizeableClockWeight.apk`.
4. Install it on the phone (allow "install unknown apps"), then
   long-press the home screen → **Widgets** → **Resizeable Clock Weight**.

To publish it as a GitHub Release, push a tag such as `v1.0`; the APK is attached automatically.

## Build locally (optional)

JDK 17+, Android SDK with platform 37, Gradle 9.6+: `gradle assembleDebug`
→ `app/build/outputs/apk/debug/app-debug.apk`

## Notes
* The APK is signed with the fixed key `app/glassclock.jks`, so new builds install over the old app (version code = Actions run number). Keep the repo private if you do not want the key public.
* Android widgets cannot blur the wallpaper; the "glass" is a translucent gradient with a light rim.
