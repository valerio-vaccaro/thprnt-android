# Publishing on Google Play

Store texts, icon, screenshots and the feature graphic are the ones in `fastlane/metadata/android/en-US/`,
shared with F-Droid.

## Build the app bundle

Google Play takes a signed `.aab` file. Create an upload key once and keep a backup of it outside this folder:

```sh
keytool -genkeypair -v -keystore ~/thprnt-upload.jks -alias upload -keyalg RSA -keysize 4096 -validity 10000
```

Then build with it:

```sh
export THPRNT_KEYSTORE=~/thprnt-upload.jks THPRNT_KEY_ALIAS=upload
read -rs THPRNT_KEYSTORE_PASSWORD && export THPRNT_KEYSTORE_PASSWORD
./build.sh bundle        # dist/thprnt-android-release.aab
```

GitHub also builds the bundle for `v*` tags when the signing secrets are set.

## First release

1. Push the repository to GitHub, so that the privacy policy has a public address.
2. In the Play Console create the app: name *thprnt - Thermal printer*, type app, free. Accept Play App Signing.
3. Fill in the store listing from the `fastlane` folder: `title.txt`, `short_description.txt`,
   `full_description.txt`, `images/icon.png`, `images/featureGraphic.png`, `images/phoneScreenshots/`.
4. Answer the forms under *App content*:

   | Form | Answer |
   |---|---|
   | Privacy policy | `https://github.com/valerio-vaccaro/thprnt-android/blob/main/PRIVACY.md` |
   | Ads | No |
   | App access | All functions are available without special access |
   | Data safety | No data collected, no data shared |
   | Target audience | 18 and over, or as you prefer; the app is not made for children |
   | Content rating | Utility; answer No to all questions |

5. Upload the bundle to a closed test. Personal developer accounts created after 13 November 2023 must run it
   with at least 12 testers for 14 days in a row before they can apply for production.
6. Mention in the review notes that the app needs an ESC/POS printer, and that the preview works without one.

## Later releases

Raise `versionCode` and `versionName` in `app/build.gradle`, add a changelog as described in
[fdroid/README.md](../fdroid/README.md), build the bundle and upload it.

## Good to know

- New apps and updates must target Android 16 (API 36) since 31 August 2026. This app does. Google raises the
  level every year.
- Google Play, F-Droid and GitHub versions have different signatures. Users must uninstall one to switch.
