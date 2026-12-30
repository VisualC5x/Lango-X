# Lango X

Private browser for Android (arm64). Releases are built by GitHub Actions.

To release a new version, change `VERSION`, add a `CHANGELOG.md` section and push to `main`.

Signing: set the repository secrets `KEYSTORE_B64`, `KEYSTORE_PASSWORD` and `KEY_ALIAS`.
Without them each build uses a temporary key, so updates cannot be installed over older builds.

Lango X is not Tor Browser. It does not provide the same fingerprinting protection.
