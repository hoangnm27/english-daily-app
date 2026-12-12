# 5. Signed release APK, installed directly

Status: accepted

## Context
Debug builds are slow (no R8, debuggable Compose) and are signed with a per-machine debug key. The app is personal and is not published on Google Play.

## Decision
Release builds use R8 and a private release key. The key and its passwords live outside the repository (`keystore.properties`, ignored by git) and as GitHub Actions secrets for the release workflow. Releases are GitHub Releases on the private repository.

## Consequences
- Faster, smaller app.
- Switching an installed debug build to the release build needs an uninstall once, so progress is exported first and imported after.
- Losing the key means future updates need an uninstall; the key file must be backed up.
