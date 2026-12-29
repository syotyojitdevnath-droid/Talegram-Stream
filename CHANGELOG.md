# Changelog

## 1.0.5 (versionCode 8)

- Update APKs are downloaded only from this GitHub repository. The backup server can report a new version, but it cannot choose the file address.
- The published build is a release APK, so it is not a debuggable debug build.
- The signing key is new and is not stored in the repository. A phone with 1.0.4 has to uninstall that copy once, then install 1.0.5. Later updates install on top.

## 1.0.4 (versionCode 7)

- API key and phone login screens use a card layout, the app mark, and a pinned credit line: Develop By Syotyojit Dev Nath Ovi.
- Update checks try GitHub first, then a second server when GitHub returns 403 or does not answer.
- APK download retries once with a browser user agent if the first download is refused.

## 1.0.0 (versionCode 3)

Rebrand of the original Android baseline to Talegram Stream. Package name unchanged.

- Original static launcher icon: mint stream arc and gold play. Unlock screen draws the same mark. Not an official logo and not an MP4.
- Search fields (Open Link, channel filter, caption search) have a leading search icon and stay fully rounded.
- Default lock is off. No artificial startup delay. `FLAG_SECURE` is no longer always on.
- Background Security setting (default off) covers recents only while paused.
- Bottom navigation: My Channels, Open Link, Settings. Open Link is title, rounded field, and Search only.
- Settings: account (`GetMe`), storage, hidden channels, PIN, biometric, background security, theme, customize, downloads, app info, logout.
- PIN is hashed (PBKDF2). Hidden channels are a local per-account list and do not leave Telegram.
- Downloads from the grid (long-press), photo viewer, and player. SAF folder, MediaStore fallback, or app directory. Progress, cancel, retry.
- Video player switched to TextureView so swipe up/down can change videos without fighting the surface.
- Theme, colors, tag size, preview size, crop, and list/grid persist. Contrast is protected. Reset exists.
- TDLib application version string set to 1.0.0. Prefetch cap 1 MB.
- GitHub workflow uploads the debug APK and a source ZIP. TDLib pin `ba53e6aefe05047ca11c476bfad519c5d580e7d5` is in the workflow and GitLab variable, not as a bare line in `ci/tdlib-commit.txt`.
- CI mock fixtures now include the same NDK / STL / API / OpenSSL default lines the pinned upstream scripts use, so `td.sh` can resolve them. Native checks expect `JNI_OnLoad`. The SDK directory is always a symlink outside the project.

## 0.2.0

Original baseline shipped in the master ZIP: TDLib login, channel grid, link resolve, streaming, always-on secure flag, biometric gate.
