# Project status

Updated: 2026-12-25.

| Item | State |
|---|---|
| App name | Talegram Stream |
| Package | `com.dream.app` (unchanged) |
| Version | 1.0.0 / versionCode 3 |
| TDLib pin | `ba53e6aefe05047ca11c476bfad519c5d580e7d5` via CI variables |
| Kotlin / UI rewrite | In source. Not compiled (no Android SDK in this environment) |
| APK | Not built |
| GitHub push | Not done |
| GitLab backup | Left in place. Not deleted or disabled |
| Source ZIP | Produced by `ci/scripts/package-source.sh` after this status file. Checksum is beside the ZIP |
| Local CI mock suite | See `TEST_REPORT.md` |
| Live preview | A web layout review with sample channels. Not Telegram |

## Baseline

The prompt named `Dream-Android-Master-224362f.zip` with SHA-256 `6ca28e4086298e6d6606360fbeff47cbe6291b6e3fb3f9e37b726914259db576`.

The file actually attached was `Dream-Android-Latest-Source.zip`. Its SHA-256 is `f526544430f4c7882f02de2cb287db860067fedac665306952207b96157a11f2`. Those hashes do not match. The attached ZIP was used. It was not overwritten.

## Not claimed

- No hosted GitHub Actions run.
- No TDLib native compile.
- No device or emulator install.
- No real Telegram login in the web preview.
- The launcher icon is not an official Talegram logo.
