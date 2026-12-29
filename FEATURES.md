# Talegram Stream — feature summary

Package `com.dream.app`. Version 1.0.0 (versionCode 3). TDLib `applicationVersion` 1.0.0.

This list is what the Kotlin source does. It is not a device test report. See `TEST_REPORT.md`.

## Kept from the original app

- Telegram login through TDLib (phone, code, password, encrypted api_id / api_hash).
- Joined public and private channels via `GetChats` / `GetChat` / `GetSupergroup.isChannel`.
- Channel media pages (video filter and photo filter) and caption search.
- Open Link resolution for `@name`, `t.me/name`, and invite links. Non-members are not joined.
- Streaming through `TdDataSource` (only the requested byte range) and a 1 MB prefetch cap.
- Playback position memory, speed, double-tap ±10 seconds, play/pause, seek.
- Rotation cycles landscape, portrait, then sensor.
- Photos stay on a horizontal pager with zoom.
- Cache cap and clear-cache that does not log out.
- Logout still calls TDLib log-out and does not wipe theme or customize preferences.
- Hide / unhide is local only. The app never leaves a Telegram channel.

## Branding

- Launcher and in-app name: Talegram Stream.
- Unlock credit only: “Develop By Syotyojit Dev Nath Ovi”. The help line and GitHub link are not on the lock screen.
- App info credit: “Developed By Syotyojit Dev Nath Ovi”, then “With help from Grok AI, ChatGPT & Claude”, then github.com/syotyojitdevnath-droid.
- Static adaptive icon: a mint stream that opens to the right, with a gold play. The unlock mark draws itself in; that animation is not a delay and is skipped when motion is reduced. Not an MP4. Not an official logo — the master ZIP had none.

## Shell

- Startup has no fixed delay. If PIN and biometric are both off, Unlock enters the app immediately.
- Bottom navigation: My Channels | Open Link | Settings.
- Open Link content is only the title, a rounded field, and Search.
- My Channels: list or grid, local filter. Press and hold a channel for Open, Channel info, Copy link when it is public, and Hide. Hide stays local.

## Settings

- Account details come from `GetMe` only. Missing fields are omitted, not invented.
- Storage: cache cap and confirmed clear.
- Hidden channels, stored per account id.
- PIN: 4–8 digits, confirm, change, disable. Stored as PBKDF2-HMAC-SHA256 (120k) with salt. Five failures, then a 30 second cooldown. Device-credential reset. No plaintext PIN.
- Biometric only if hardware and enrollment exist, with PIN fallback. Enabling it does not turn PIN on.
- Background Security, default off. While the app is paused it shows a cover and sets `FLAG_SECURE` so the recents snapshot is not the content. Flags are cleared on resume. Playback and downloads are not stopped. This does not enable PIN.
- Re-lock after 30 seconds in the background only if a lock is enabled.
- Appearance: dark, light, system. Persisted.
- Customize: primary, secondary, accent, background, surface, text, icon, button, selected nav, search. A swatch sheet plus a hex field, so a colour can be picked without the system colour dialog. Tag size, preview size, crop, list/grid. Contrast is clamped. Reset to default.
- Updates: Settings reads public GitHub releases for github.com/syotyojitdevnath-droid. A new release shows up on its own. Talegram Stream releases are listed first when that repository exists.
- Downloads: folder via Storage Access Framework, persisted URI. Fallback MediaStore `Movies` / `Pictures` / `TalegramStream` on API 29+, otherwise the app-specific directory. Progress, cancel, retry, unique names, empty file is a failure. No broad storage permission. A file that is still downloading is not dropped from the TDLib cache.
- App info and confirmed logout.

## Video swipe

The player uses `TextureView`. `SurfaceView` was punching a hole through the Compose layer and eating swipes. Swipe up is the next item and swipe down is the previous item in the current list order. Horizontal drag still seeks. Autoplay still advances.

## Known product limits

- “Liquid glass” is translucent surfaces, borders, and a light blur where the platform has it. API 26–30 does not get a reliable full-screen backdrop blur. Readability is preferred over the effect.
- Background Security cannot blur the Android recents thumbnail on every version. The reliable method used here is a cover plus `FLAG_SECURE` only while paused. The live foreground UI is not blurred, and screenshots work while the app is open.
- Reduced motion follows the system animator duration scale.
- arm64-v8a only. minSdk 26, compile/target 34.
