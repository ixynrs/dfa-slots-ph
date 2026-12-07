# Contributing to DFA Slots PH

Thanks for helping improve DFA Slots PH, an unofficial Android dashboard for Philippine passport
appointment slot availability. Every contribution - bug reports, fixes, documentation, translations
of the UI copy, or testing on a new device - is welcome.

By participating in this project you agree to follow our [Code of Conduct](CODE_OF_CONDUCT.md).

## Ways to contribute

- **Report a bug** using the [bug report template](.github/ISSUE_TEMPLATE/bug_report.yml).
  Include the app version, Android version, device, and steps to reproduce.
- **Request a feature** using the [feature request template](.github/ISSUE_TEMPLATE/feature_request.yml).
- **Send a pull request** for fixes and improvements (see below).
- **Test** the app on devices, Android versions, and locales you own and report what you find.

Please do **not** open public issues for security problems - see [SECURITY.md](SECURITY.md) instead.

## What this project is (and is not)

The app is a **read-only monitor**. Booking always happens on <https://www.passport.gov.ph>, and
passport appointments are free. To keep the project useful and within its stated purpose, pull
requests will not be accepted if they:

- automate or assist booking, slot grabs, or queue jumping,
- add paid, resale, or "fixer" services,
- try to defeat or defeat-in-depth bypass anti-bot / Cloudflare protections beyond the existing
  in-app browser-session flow,
- add trackers, analytics, ads, or telemetry,
- scrape or store other people's personal data.

When in doubt, open an issue first so we can agree on the scope.

## Development setup

Requirements:

- JDK 17 (Android Studio's bundled JDK works)
- Android SDK Platform 35 and Build-Tools 35.0.0 (installed automatically by Android Studio, or via
  `sdkmanager`)
- Gradle **is not** required globally - use the committed wrapper (`./gradlew`)

Android Studio: **File > Open** this folder, let Gradle sync, then Run.

Command line:

```bash
# Linux / macOS
./gradlew assembleDebug     # APK: app/build/outputs/apk/debug/app-debug.apk

# Windows
.\gradlew.bat assembleDebug
```

Useful tasks:

```bash
./gradlew testDebugUnitTest    # unit tests (when present)
./gradlew lintDebug            # Android lint
```

iOS (the sibling `DfaSlotsIOS` project, if you are working in the combined repository) requires
Xcode 14+ and macOS; see its README.

## Code guidelines

- Kotlin in the official [Kotlin coding style](https://kotlinlang.org/docs/coding-conventions.html)
  (4-space indent, trailing commas, expression bodies where it improves clarity). Android Studio's
  default formatter is close enough; run **Code > Reformat Code** before committing.
- Jetpack Compose + Material 3 for UI. Prefer state hoisting and stateless composables; keep
  `SlotsViewModel` as the single source of UI state.
- Data access stays behind the `DfaEngine` interface so the Direct / WebView / Demo engines remain
  interchangeable. New network work must be cancellable and must not run on the main thread.
- Never commit secrets, keystores, signing configs, `local.properties`, or captured DFA data.
- Keep user-facing strings in `res/values/strings.xml` when practical, and respect dark/light
  schemes and haptics/accessibility semantics.
- New functionality should keep working in Demo mode (offline and without hitting passport.gov.ph).

Tests are not required for every change, but bug fixes should ideally come with a test that fails
before the fix. Unit-testable logic belongs under `app/src/test/`.

## Pull request process

1. Fork the repository and create a branch from `main`:
   `git switch -c fix/short-description`.
2. Keep the change focused. Small PRs are reviewed faster; split unrelated changes.
3. Make sure the project builds: `./gradlew assembleDebug` (CI also builds every PR).
4. If you touched UI, include a screenshot or short screen recording in the PR description.
5. Describe **what** changed and **why**, and reference any related issue (`Closes #123`).
6. Update documentation (README, comments) when behaviour or setup changes.
7. For dependency updates, explain the upgrade and mention any API breakage.

Commits: clear, imperative subject lines ("Fix slot notification crash on Android 8") with a short
body when the reason is not obvious. Squash fixup commits before merging if you can.

The maintainers may ask for changes and will merge when the change is ready. CI must be green.

## Licensing of contributions

This project is licensed under the [Apache License, Version 2.0](LICENSE). Unless you explicitly
state otherwise, any contribution you intentionally submit for inclusion is provided under the same
license, as described in section 5 of the license. By contributing you confirm you have the right to
submit the code and that it carries no incompatible license obligations.

## Questions

Open a GitHub issue or start a discussion. For anything that affects user safety or the law, read
the [Disclaimers](README.md#disclaimers) and [SECURITY.md](SECURITY.md) first.
