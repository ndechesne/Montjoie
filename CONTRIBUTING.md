# Contributing to Montjoie

Thanks for your interest! Bug reports, ideas, translations and code are all welcome.

## Reporting bugs and suggesting features

Open an [issue](https://github.com/ndechesne/Montjoie/issues). For bugs, the easiest way is from
the app itself: open *Settings → About → Device information* and tap **Report an issue**. It opens
a new GitHub issue in your browser, pre-filled with a short template and your device details (app
version, Android version, phone model, language, permissions, sensors and settings). You can also
tap **Copy** and paste the details into an issue yourself. The device information never includes
your location.

Then describe what happened, what you expected, and how to reproduce it. Please don't post
screenshots that show your real coordinates if you'd rather keep your location private.

## What fits Montjoie

Montjoie is a simple, private, offline tool. Changes should keep it that way:

- **Offline and private**: no `INTERNET` permission, no analytics, ads or tracking, no account.
- **No Google Play Services** or other proprietary dependencies, so it keeps working on
  de-Googled phones and can be distributed on F-Droid.
- **Metric by default**, with imperial options where relevant.
- **Every user-facing string in every language**: if you add text, add it to all
  `res/values*/strings.xml` files (ask for help with a translation if needed).

If you're planning something big, open an issue first to discuss it.

## Sending changes

1. Fork the repository and create a branch.
2. Build and test (see [DEVELOPMENT.md](DEVELOPMENT.md)): `./gradlew testDebugUnitTest assembleDebug`.
3. Keep each commit to **one logical change** that builds and passes the tests on its own.
4. Write commit messages like the existing history: a short summary in the imperative mood
   ("Add knots as a speed unit"), a blank line, then a body explaining what changed and why.
5. **Sign off every commit** (see below).
6. Open a pull request describing the change and how you tested it. Screenshots help for UI
   changes; take them in demo mode (see DEVELOPMENT.md) to avoid showing your location.

## Sign-off (Developer Certificate of Origin)

Each commit must end with a `Signed-off-by` line with your real name and email:

```
Signed-off-by: Jane Doe <jane@example.com>
```

`git commit -s` adds it for you. By signing off, you certify that you wrote the change or have
the right to submit it under the project's license, as described in the
[Developer Certificate of Origin](https://developercertificate.org/).

## License

Montjoie is licensed under the [Apache License, Version 2.0](LICENSE). By contributing, you agree
that your contributions are licensed under the same terms.
