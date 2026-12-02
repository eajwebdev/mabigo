# Sign in with Google (optional)

Both apps show **Continue with Google** as soon as `GOOGLE_CLIENT_ID` is set in `mabigo-api/.env`.
While it is empty the button is hidden and everything works as before.

| Who | What Google does | What stays the same |
| --- | --- | --- |
| Passenger | Fills in the name. On a new phone it also restores the last mobile number. | No account is needed: name + number without Google still works. The driver always gets a mobile number to call. |
| Driver | One-tap log in on later visits, and fills in the name when applying. | The mobile number is verified by SMS once, then documents and LGU approval as always. |

## Set it up (once, about 10 minutes)

1. Open <https://console.cloud.google.com>, create or choose a project.
2. **APIs & Services > OAuth consent screen**: External, app name *MabiGo*, support email, then **Publish app**.
   Only the basic scopes are used (email, profile, openid), so Google does not need to review the app.
3. **Credentials > Create credentials > OAuth client ID**. Create **three or more** clients in the same project:
   - Type **Web application** (no redirect URI needed). Copy its client ID.
   - Type **Android**, package `ph.mabinay.mabigo`, plus the SHA-1 of the signing key.
   - Type **Android**, package `ph.mabinay.mabigo.driver`, plus the same SHA-1.
   - Repeat the two Android clients for every signing key: debug, your release key, and the Play App Signing key.
4. Put the **Web application** client ID in `mabigo-api/.env`:

   ```
   GOOGLE_CLIENT_ID=<web client id>.apps.googleusercontent.com
   ```

   Then run `php artisan config:clear` (production: `config:cache`). The apps read the ID from `GET /api/v1/config`,
   so no app update is needed.

SHA-1 of the keys:

```powershell
cd mabigo-android
./gradlew :app-passenger:signingReport
```

If the sheet opens and closes with "Google sign-in did not work", the Android client (package + SHA-1) is missing
or belongs to another project: check `adb logcat -s GoogleSignIn`.

## API

| Endpoint | Body | Answer |
| --- | --- | --- |
| `POST /guest/google` | `google_id_token` | `{ name, email, phone\|null }` to fill in the form |
| `POST /guest/session` | + `google_id_token` (optional) | links the Google account to the guest |
| `POST /driver/google` | `google_id_token` | `{ linked: true, token, driver }` or `{ linked: false, name, email }` |
| `POST /driver/otp/verify` | + `google_id_token` (optional) | links the Google account to the driver |

The server verifies every token itself: Google's signature, issuer, our client ID, expiry and a verified email
(`App\Services\Google\GoogleIdTokenVerifier`). Error codes: `GOOGLE_NOT_CONFIGURED`, `GOOGLE_TOKEN_INVALID`,
`GOOGLE_IN_USE` (one Google account = one driver), `GOOGLE_UNAVAILABLE`.

Data privacy: the Google account ID and email are stored with the guest or driver. The privacy policy lists them.
