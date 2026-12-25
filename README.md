# Airlinks (Android app)

Staff app for Airlinks Network billing: customers, payments, renewals, ONU signal, router status and notifications.
It uses the billing system's own `api.php`, so the app and the web panel always show the same data.

**Download:** https://github.com/mnasaim7/livetv/releases/download/airlinks/Airlinks.apk

- Kotlin and Jetpack Compose, Android 7.0 and newer, phones and tablets
- Every push to this branch (`airlinks-app`) builds the app, walks through all screens on an emulator at several sizes, and then updates the release
- The signing key in `signing/` is locked. The secret `AIRLINKS_SIGN_KEY` opens it (Settings > Secrets and variables > Actions)
- `ci/mock.py` is a test server with invented customers
