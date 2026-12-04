# Notes for AI agents working on Montjoie

Read [DEVELOPMENT.md](DEVELOPMENT.md) (build, tests, tools, releasing, feature ideas) and
[CONTRIBUTING.md](CONTRIBUTING.md) (what fits the project, commit conventions) first. This file
adds the rules that are easy to miss.

## Privacy comes first
- **Never publish the user's real location.** Every screenshot, GIF or video meant for the repo,
  the store or an issue is taken from a debug build in demo mode (`--ez demo true`); the scripts
  in `tools/` do this. Don't commit or paste coordinates read from the phone outside demo mode.
- The app has no `INTERNET` permission, no analytics and no Google Play Services. Keep it that way.
- Whenever a change affects what is stored, backed up or shared, update the privacy policy
  (`docs/privacy.html`, English and French), the store descriptions and the README so they stay
  exactly true. Example: the saved spot is kept on the phone and excluded from cloud backups
  (`res/xml/data_extraction_rules.xml`, `res/xml/backup_rules.xml`); new stored data needs the
  same decision.
- Demo mode must never reveal user data: it substitutes a fixed position, compass heading, saved
  spot and clock (`location/DemoMode.kt`, `AppClock.kt`).

## Translations and store texts
- Every user-facing string exists in `res/values/` and `res/values-fr/`. Check both files have
  the same keys before building.
- French typography uses a no-break space (U+00A0) before `:` `;` `?` `!` in store texts and
  strings; match the existing files.
- `about_body` must equal `fastlane/metadata/android/<locale>/short_description.txt`
  (`StoreListingTest` enforces it). Store limits: title 30, short description 80, full
  description 4000, release notes 500 characters.

## Working with the phone
- Check the phone is unlocked before driving it with adb
  (`adb shell dumpsys window | grep isKeyguardShowing`); input and screenshots fail silently on
  the lock screen.
- Before any screenshot, confirm demo mode is on: check `uiautomator dump` for a demo value (e.g.
  `45.83262° N`, or a summit around Mont Blanc). `am start --ez demo true` can be delivered to an
  instance that's already running (Android can restart it after `adb install`), which ignores the
  extra and shows the real location; `am force-stop` first, then start again.
- Prefer `uiautomator dump` (element texts and bounds) over screenshots when checking the real
  app outside demo mode, so the user's location is never captured.
- `dumpsys window` prints window flags as hex (`fl=…`), not names; e.g. keep-screen-on is bit
  `0x80`.
- The release build (`app.montjoie`) and debug build (`app.montjoie.debug`) install side by side.
  When done, leave only what the user asks for on the phone.

## Commits and releases
- One logical change per commit, each building and passing `./gradlew testDebugUnitTest
  assembleRelease` on its own (check in a temporary `git worktree`). Imperative subject, wrapped
  body, `Signed-off-by` as the last line.
- Commit only once the user has approved the change, and push or tag only when asked.
- The release keystore and its passwords live outside the repo (`montjoie.release.*` Gradle
  properties); never commit them.
