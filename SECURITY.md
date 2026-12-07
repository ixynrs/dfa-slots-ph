# Security Policy

## Supported versions

| Version | Supported |
| ------- | --------- |
| 1.0.x   | Yes       |

Only the latest release (or the `main` branch, if you build from source) receives security fixes.
Please make sure the issue still reproduces on the latest code before reporting.

## Reporting a vulnerability

**Please do not report security problems in a public issue, pull request, or discussion.**

Report privately through GitHub: on the repository page go to **Security > Advisories > Report a
vulnerability** (GitHub Private Vulnerability Reporting). If that is unavailable, contact a
maintainer privately through the contact options on their GitHub profile.

<!-- Maintainers: enable Settings > Code security > Private vulnerability reporting, and add a
     dedicated security address here if you want an email fallback. -->

Please include:

- the app version (`versionName`/`versionCode`) and where you obtained it,
- the Android version and device/emulator,
- a description of the issue and its impact (what an attacker could do or learn),
- reproduction steps or a proof-of-concept, and
- any logs or screenshots that do not contain other people's personal data.

You can expect an acknowledgement as soon as the maintainers are available, an assessment of the
report, and credit in the release notes if you wish. As an unfunded, volunteer-run project we cannot
promise a fixed response time, but we will not ignore a report.

## Scope

In scope (this repository's code):

- the Direct / WebView / Demo engines in `app/src/main/java/ph/dfaslots/app/data/engine/`,
- parsing of slot data and any crash or denial-of-service caused by malformed responses,
- notification handling and the `dfaslots://` deep link,
- background monitoring and scheduling,
- local data handling (settings, cached state, exported components) and
- build/release configuration (leaked secrets, insecure defaults, dependency issues).

Out of scope:

- **passport.gov.ph itself** - report vulnerabilities there to the Department of Foreign Affairs,
  not to this project,
- issues that require a rooted device, a compromised OS, or physical access,
- social engineering, denial of service against the DFA website, or any testing that books, holds,
  or disrupts real appointment slots,
- reports that merely describe missing hardening without a demonstrated impact.

## Safe testing rules

- Use **Demo mode** or your own account/session for testing; do not touch other applicants' data.
- Do not run automated volume against `passport.gov.ph`; the project exists to observe availability,
  not to load-test a government service.
- Never attempt to obtain or use another person's appointment, and never test booking flows on
  behalf of third parties.

## Dependencies

Dependency updates are kept current through Dependabot (see
[.github/dependabot.yml](.github/dependabot.yml)). If you spot a vulnerable transitive dependency,
report it as above or open a regular issue if the impact is only a version bump.
