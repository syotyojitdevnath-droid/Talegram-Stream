# Next steps

These happen after the source ZIP is reviewed. They were not done here, and they need a machine with the Android SDK plus a GitHub push that only you should make.

1. Push this tree to GitHub yourself. Do not delete the GitLab project until an APK from that run has been installed on a phone.
2. Watch the `Build Talegram Stream APK` workflow. It should publish `Talegram-Stream-release-apk` and `Talegram-Stream-source`.
3. If `upstream-check` fails, read `diag/patch-status.md` and `diag/upstream-verification.md`. The pin is `ba53e6aefe05047ca11c476bfad519c5d580e7d5`. Do not loosen the patcher to force a green job.
4. Install the release APK on an arm64 phone (min Android 8). Check login, a private channel, swipe between videos, a download into a chosen folder, PIN, biometric if the phone has it, Background Security in Recents, and logout.
5. After the first green pipeline you may put that same SHA on its own line in `ci/tdlib-commit.txt` if you want the file to pin builds. Leave it commented if you still want local mock tests to track their own HEAD.
6. Linker memory is still unverified. `TD_LTO=off` is the default. Treat the 7.6 GB link story as unsolved until a chunk log shows the peak RSS.
