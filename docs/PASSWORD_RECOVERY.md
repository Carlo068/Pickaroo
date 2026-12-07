# Android password recovery

Android uses the shared PickarooAPI GraphQL mutations `requestPasswordRecovery` and `resetPassword`; it does not create a separate credential or account. The request confirmation is deliberately identical for eligible and unknown email addresses. A successful reset clears this device's stale session and biometric refresh credential because the API revokes all sessions for the account.

The recovery email currently points to `https://pickaroo-web.onrender.com/reset-password#token=…`. The web page remains the fallback. Android accepts only HTTPS links on `pickaroo-web.onrender.com` with the exact `/reset-password` path, reads the token from the URL fragment, and rejects malformed, duplicate, or unrelated tokens without logging them.

## Android App Links deployment requirement

The manifest requests App Link verification for the customer web host. Automatic opening is not verified yet: `https://pickaroo-web.onrender.com/.well-known/assetlinks.json` currently returns the web app shell instead of an association file, and the Android `release` variant has no signing configuration. Before claiming verified links, configure the release signing certificate, publish a valid Digital Asset Links file for package `com.example.pikaroo` with its SHA-256 certificate fingerprint, and verify the domain association on an installed release build. Do not publish the local debug certificate as the production fingerprint. Until then, users can complete recovery in the browser.
