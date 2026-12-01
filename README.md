# Fluency

A standalone, fully offline Android app for learning and improving English. No account, no network,
no cloud sync: the dictionary, lessons and progress all live on the phone.

> [!IMPORTANT]
> **This is a self-hosted template, not a hosted service.**
>
> I built Fluency for my own use and publish the source so you can run your own copy.
>
> - There is **no public instance**, no sign-up, and no account you can use.
> - I **do not provide** credentials, API keys, or access to anything of mine.
> - I **do not publish an APK** for general use. You build the app yourself.
> - It is provided **as-is**: no uptime, support, or update guarantee.
>
> Fluency is fully offline, so there is nothing to connect. Build it, install it, use it.

**Status:** personal project. Android only. No network code, no accounts, no analytics.

## What's inside

- **Today** — daily goal, word of the day, week strip and a five-minute daily lesson
- **Practice** — word quiz, grammar, confusing words, idioms, phrasal verbs, listen & spell,
  sentence builder and speaking
- **Words** — offline search over 120,000+ words, senses, pronunciations, example sentences,
  "my words" and saved words
- **Progress** — streaks, XP, weekly and 16-week activity, vocabulary stages, accuracy by skill
- Daily reminder (local alarm + notification), adjustable level/goal/voice, haptics

The 34 MB read-only dictionary (`app/src/main/assets/english.db`) is copied into app-private
storage on first launch. `tools/` holds the offline database generator and its hand-written content;
the upstream WordNet/CMUdict/Tatoeba corpora are downloaded by the script and are **not** checked
in.

## Architecture

```
Android app ──► local SQLite dictionary + progress database
                 └─ platform TTS / speech recognition (on device)
```

- Kotlin, Jetpack Compose.
- No backend, no Firebase, no HTTP client.
- Progress is local; uninstalling the app removes it.

## Requirements

| | Required | Notes |
|---|---|---|
| JDK | 17 | Bundled with Android Studio |
| Android Studio | Latest stable | Or the command-line SDK |
| Android device | 8.0+ (`minSdk` 26) | `targetSdk` 36 |
| Gradle | 9.9.1 | Wrapper included |
| Device storage | ~50 MB | Dictionary plus app |

## Build and install

```bash
git clone https://github.com/muthhukumar/fluency-oss.git
cd fluency-oss

# Recommended: change app/build.gradle.kts
#   applicationId = "com.muthukumar.fluency"
# to something you own.

./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Release build, signed with **your** key — create a git-ignored `keystore.properties`:

```properties
storeFile=your-release.keystore
storePassword=…
keyAlias=…
keyPassword=…
```

then `./gradlew assembleRelease`.

If you keep the original `applicationId` and a build signed with a different key is already
installed, Android refuses the update (`INSTALL_FAILED_UPDATE_INCOMPATIBLE`). Uninstall the old app
or change the `applicationId`.

## Rebuilding the dictionary

Only needed if you change the bundled content:

```bash
cd tools
./build.sh        # see tools/README.md for the corpus downloads
```

## Configuration

There is none. No server URL, no API key, no build-time secret.

App name and icon live in `app/src/main/res/values/strings.xml` and `app/src/main/res/mipmap-*`.
Change them if you distribute your build, so people do not confuse it with mine.

## Data ownership

- **You own your data.** Progress lives only on your device.
- Uninstalling the app deletes it. There is no cloud backup; the app has no export.
- Nothing is sent anywhere. Speech uses the platform recogniser, which may process audio according
  to your device's own settings — Fluency never uploads anything itself.

## Troubleshooting

| Symptom | Cause | Fix |
|---|---|---|
| `INSTALL_FAILED_UPDATE_INCOMPATIBLE` | Same app ID, different signing key | Uninstall the old app or change `applicationId` |
| No sound for "Listen & spell" | Missing TTS voice | Install an English TTS voice in system settings |
| Speech recognition does nothing | No offline recogniser | Install one, or skip the speaking exercise |
| Gradle sync fails | Wrong JDK selected | Android Studio → Settings → Build Tools → Gradle → Gradle JDK → 17 |
| App opens but the dictionary is empty | Corrupt first-launch copy | Clear app data and relaunch |

## License

MIT. See [LICENSE](LICENSE). Bundled third-party assets and their licenses are listed in
[NOTICE](NOTICE).

The license covers the code and the generated content database. Third-party corpora keep their own
licences; see `tools/` before redistributing a rebuilt database.

The license covers the code. If you publish your own build, please use a different app name and
icon so users do not confuse it with mine.

## Security

This is a personal project published as a template. There is no server and no secret to protect.
If you find a security problem in the code, please report it privately with GitHub's
[private vulnerability reporting](../../security/advisories/new) rather than in a public issue.

## Contributing

This is a personal project published as a template. **I am not accepting pull requests or feature
requests**, and issues are not monitored. Fork it and make it your own. That is what it is for.
