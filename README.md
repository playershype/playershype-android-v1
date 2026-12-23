# PlayersHype Android V1 — Preview

Pipeline: Gradle 8.13, Android Gradle Plugin 8.11.1, Java 17,
compileSdk / targetSdk 36 and AndroidX WebKit 1.14.0.

## Verification and build

Run `python scripts/security_audit.py`, then
`./gradlew testDebugUnitTest testPreviewUnitTest lintPreview --no-daemon`.
GitHub Actions performs these checks before `assemblePreview`.

Preview builds use the permanent certificate pinned in
`security/signing-identity.json`. The build must fail if the approved signing
identity or required credentials are missing or invalid. The private key is
never committed or uploaded as an artifact.

For CI, `scripts/prepare_stable_signing.py` validates the approved identity and
prepares the private runner signing inputs. Never paste signing material into
source files, issues, or logs. For a local build, use the approved signing
identity and verified private environment inputs; do not generate a replacement
key to bypass a failure.

Previously installed APKs signed with discarded temporary keys may require a
planned migration with verified local backups. Do not uninstall an existing
app solely to resolve a signing mismatch without protecting its local data.
Production distribution remains a separate release gate.

## Artifacts

GitHub Actions artifact `PlayersHype-App-V1-Android` contains:
- PlayersHype-App-V1-PREVIEW.apk
- PlayersHype-App-V1-PREVIEW.apk.sha256
- signature-verification.txt
- apk-metadata.txt
- BUILD_COMMIT.txt

Test and lint reports are uploaded as `PlayersHype-verification`.

The WebView renders packaged assets, blocks cleartext/file/content access and
mixed content, has debugging and native JavaScript bridges disabled, cancels
SSL errors and enables Safe Browsing. External HTTPS navigation uses the system
browser. Backup and data extraction remain disabled.

This is a sideload Preview, not a production release. Live product updates and
all device flows still require testing on Android.
