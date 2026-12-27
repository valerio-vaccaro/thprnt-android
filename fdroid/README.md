# Publishing on F-Droid

F-Droid builds the app from the public source code and signs it with its own key. You submit a small
recipe once; after that it picks up new versions from your git tags.

| File | Purpose |
|---|---|
| `fdroid/io.github.valerio_vaccaro.thprnt.yml` | the recipe to submit |
| `fastlane/metadata/android/en-US/` | store texts, icon, screenshots and changelogs, read from this repository |
| `LICENSE` | MIT |

## First release

1. Create the public repository `valerio-vaccaro/thprnt-android` on GitHub and push:

   ```sh
   git init -b main
   git add .
   git commit -m "thprnt 0.0.1"
   git remote add origin git@github.com:valerio-vaccaro/thprnt-android.git
   git push -u origin main
   ```

2. Check that the GitHub build passes and test the APK on a real printer. Then tag the release:

   ```sh
   git tag v0.0.1
   git push origin v0.0.1
   git rev-parse v0.0.1^{commit}   # the hash needed in the next step
   ```

3. Fork <https://gitlab.com/fdroid/fdroiddata> on GitLab. In a new branch named after the app ID, add the
   recipe as `metadata/io.github.valerio_vaccaro.thprnt.yml` and replace `REPLACE_WITH_COMMIT_HASH` with
   the full hash.

4. Optional, with [fdroidserver](https://f-droid.org/docs/Installing_the_Server_and_Repo_Tools/) installed,
   check it in the fdroiddata folder:

   ```sh
   fdroid lint io.github.valerio_vaccaro.thprnt
   fdroid build io.github.valerio_vaccaro.thprnt:3
   ```

5. Open a merge request with the title `New App: io.github.valerio_vaccaro.thprnt`, choose the app inclusion
   template and fill in its checklist. Answer the reviewers there. The app appears some days after the merge.

### Text for the merge request

> thprnt prints from any Android app on portable ESC/POS thermal printers over Bluetooth, USB or the
> network. It offers a share target, a system print service and a documented intent for other apps.
>
> - I am the author. License: MIT.
> - Only dependency: ZXing core 3.3.3 (Apache-2.0) from Maven Central. No ads, tracking or proprietary parts.
> - `INTERNET` is used only to reach network printers at the address the user enters.
> - The print receiver and service are exported on purpose, so other apps can print. The user can turn
>   background printing off.
> - minSdk 9 is intentional, to support old devices.

## Later releases

1. In `app/build.gradle`, raise `versionCode` by one and set `versionName`.
2. Add `fastlane/metadata/android/en-US/changelogs/<versionCode>.txt`, at most 500 characters.
3. Commit, tag as `v<versionName>` and push both. F-Droid finds the tag by itself.

## Good to know

- **The app ID can never change** after the first release.
- F-Droid and GitHub APKs have different signatures. Users must uninstall one to switch to the other.
- Release builds must stay unsigned without the `THPRNT_*` variables, so run plain `./gradlew assembleRelease`
  to see what F-Droid sees. `./build.sh` adds a debug signature for local installs.
