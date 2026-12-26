# Publishing to Google Play

The app ID is `com.dragoniac.roselens`. Listing text and form answers are in
[play-store/listing.md](play-store/listing.md).

## 1. Create the upload key (once)

Run this yourself. It asks for a password and your name, and writes the key outside the repository:

```bash
mkdir -p ~/keys && keytool -genkeypair -keystore ~/keys/roselens-upload.jks -alias upload -keyalg RSA -keysize 4096 -validity 10000
```

Keep the password in a password manager and back up the `.jks` file. With Play App Signing, Google
holds the key that signs what users install, so a lost upload key can be reset through Play Console,
but that takes time.

Then create `keystore.properties` in the repository root. Git ignores it.

```
storeFile=/Users/you/keys/roselens-upload.jks
storePassword=your password
keyAlias=upload
```

Use a full path; `~` is not expanded.

## 2. Publish the privacy policy

Upload [play-store/roselens-privacy.html](play-store/roselens-privacy.html) to
`https://www.dragoniac.com/roselens-privacy.html`, the address given in Play Console.

The build copies the same file into the app, where *About & privacy* shows it without needing a
connection. After editing it, update its effective date, upload it again, and release an app update
so the two match.

## 3. Build the bundle

```bash
./gradlew :core:test :app:bundleRelease
```

The result is `app/build/outputs/bundle/release/app-release.aab`. Check that it is signed with your key:

```bash
keytool -printcert -jarfile app/build/outputs/bundle/release/app-release.aab
```

It should show the name you entered. "Not a signed jar file" means `keystore.properties` was not found.

## 4. Submit

In Play Console, create the app, fill in the listing and the *App content* forms, then upload the
bundle. Start with the *Internal testing* track: it lets you install the store-signed app on your
own phone before anyone else sees it. Uninstall any copy installed over USB first, because its
signature differs.

For every later upload, increase `versionCode` in `app/build.gradle.kts`.
