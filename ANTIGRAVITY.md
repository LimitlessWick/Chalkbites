# Brief for the Antigravity agent: build Chalkbites into an APK

You are working in the Chalkbites Android project (Kotlin, Jetpack Compose, Gradle Kotlin DSL). It was
written without access to an Android SDK, so it has **never been compiled**. Expect a round of compile
errors. Your job: set up the toolchain, make it compile, apply the redesign, and produce an APK the owner
can install on their own phone.

Read `README.md` (features and file map) and `docs/REDESIGN.md` (the approved new layout) before starting.

## Ground rules

- Keep the features, look (chalkboard theme, fonts, colors) and data model. Fix what's broken; don't
  rewrite what works.
- Keep library versions unless a version is truly incompatible. If you must change one, change only that
  one, and note it in `CHANGELOG.md` with the reason.
- Room schema: the database is at version 3, with migrations 1→2 and 2→3. Don't add destructive migration
  fallbacks; if you change an entity, add a proper migration.
- Health Connect is pinned to `androidx.health.connect:connect-client:1.1.0-alpha12`, which uses
  `Metadata.manualEntry(...)`. If you move to another version, check its API for `Metadata` and
  `NutritionRecord`.
- Never put the Claude API key, keystore passwords or `keystore.properties` in source or git. The app reads
  the key from its own Settings at runtime.
- After each phase, run the build, and keep a short log of what you changed in `CHANGELOG.md`.

## Phase 1: toolchain

1. A **JDK 17** (Temurin is fine). Check with `java -version`.
2. The **Android SDK** command-line tools. Install the platform-tools, `platforms;android-35` and
   `build-tools;35.0.0` packages, and accept the licenses (`sdkmanager --licenses`).
3. Create `local.properties` at the project root with `sdk.dir=<absolute path to the SDK>` (it's
   gitignored), or set `ANDROID_HOME`.
4. Make sure `./gradlew` is executable (`chmod +x gradlew`). The wrapper pins Gradle 8.11.1, and the build
   uses AGP 8.7.3, Kotlin 2.1.0 and KSP 2.1.0-1.0.29.

## Phase 2: make it compile, unchanged

1. `./gradlew assembleDebug --stacktrace`
2. Fix errors one at a time, smallest change each time. The likely spots:
   - Compose API details in `ui/HomeScreen.kt` (`SwipeToDismissBox`, `ModalBottomSheet`),
     `ui/LogMealScreen.kt`, `ui/Adaptive.kt`.
   - Glance widget imports in `widget/ChalkbitesWidget.kt`.
   - Health Connect API names in `data/HealthSync.kt`.
   - Kotlin type inference in `MacroViewModel.kt`.
3. When it builds, install it on a device or emulator (`adb install -r app/build/outputs/apk/debug/app-debug.apk`),
   open it, and check that the first-run setup, logging a meal by hand, Trends and Settings all open
   without crashing. Fix any crash.
4. Commit this as the "compiles" point before you start the redesign.

## Phase 3: apply the redesign

Implement `docs/REDESIGN.md` exactly; the prototype link in it shows the intended look and flow. The
end state is three tabs, one + button with an Add sheet, a simplified Review screen and the Me list,
with every existing feature still reachable. Build and run after each screen. Test:
- A phone in portrait.
- A foldable emulator (Pixel Fold, or the 7.6" Fold-in), unfolded and in tabletop posture.

## Phase 4: release APK for the owner's phone

1. If there's no release keystore yet, create one **outside the repo or in the project root (it's
   gitignored)**:
   `keytool -genkeypair -v -keystore chalkbites-release.jks -alias chalkbites -keyalg RSA -keysize 2048 -validity 10000`
   Ask the owner to type the passwords themselves when keytool prompts. Don't choose or store them for them.
2. Copy `keystore.properties.example` to `keystore.properties` and have the owner fill in the passwords.
3. `./gradlew assembleRelease`. The signed APK is `app/build/outputs/apk/release/app-release.apk`.
4. Install it: `adb install -r app/build/outputs/apk/release/app-release.apk`, or copy the file to the
   phone and open it (allow "install unknown apps" for the file manager once).
5. Tell the owner to back up `chalkbites-release.jks` and its passwords somewhere safe: updates must be
   signed with the same key, or Android won't install them over the old version.
   - A debug-signed build and a release-signed build can't replace each other. Uninstall one before
     installing the other, and back up first (in the app: Me › Backup).

## Phase 5: hand-off

Report to the owner: the APK path, what you changed (from `CHANGELOG.md`), anything that doesn't work yet,
and how to install updates. In the app, first-run setup asks for the Claude API key (from
console.anthropic.com › API Keys).
