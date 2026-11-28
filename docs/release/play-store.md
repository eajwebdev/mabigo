# Google Play release (Prompt 12)

For whoever owns the Google Play developer account (EAJ or the LGU, as agreed in the MOA).

## Listings

| | MabiGo | MabiGo Driver |
| --- | --- | --- |
| Package | `ph.mabinay.mabigo` | `ph.mabinay.mabigo.driver` |
| Icon (512 px) | `assets/mabigo/android/playstore-icon-512.png` | same mark on pink (export from Android Studio Image Asset) |
| Feature graphic (1024×500) | navy `#0A1235` background, `mabigo-logo-horizontal-white.svg`, pink accent | same + "DRIVER" |
| Category | Maps & Navigation | Maps & Navigation |
| Screenshots | from a real phone in Mabinay (no emulator frames) | same |

**Short description (MabiGo):** Book a habal-habal or pedicab in Mabinay. No sign-up needed.

**Full description (MabiGo):**
> MabiGo is the official habal-habal and pedicab booking app of the Municipality of Mabinay, Negros Oriental.
> Type your name and number once, set your pickup and drop-off, and book. Only LGU-verified drivers with a valid
> driver's license can take bookings. See your driver arrive live on the map, call them, share your trip with family,
> and use SOS in an emergency. Fares follow the LGU-approved fare matrix; pay the driver in cash.
>
> Sakay na, Mabinayanon!
>
> Developed by EAJ Web Development Services for the LGU of Mabinay. facebook.com/eajwebdev

**Full description (MabiGo Driver):**
> For habal-habal and pedicab drivers of Mabinay. Register with your mobile number, upload your driver's license,
> vehicle and OR/CR photos, and wait for LGU approval. Once approved, go online to receive bookings near you.
> While online, your location is shared with the LGU and your passenger, as required for passenger safety.
>
> Developed by EAJ Web Development Services for the LGU of Mabinay. facebook.com/eajwebdev

Privacy policy URL (both): `https://admin.example.ph/privacy` · Terms: `/terms`.

## Driver app declarations

- **Foreground service (location):** purpose "Shares the driver's live location with the LGU and the passenger while the
  driver chooses to be online". Video (30–60 s): open the app → Home → tap **Go Online** → show the permanent
  notification "MabiGo: You're online, location shared with the LGU" → tap **Go Offline** → notification disappears.
- **Background location** (only if requested on Android 10+): in-app explanation screen first; same purpose; show the
  explanation screen in the video.
- The passenger app declares **no** background location.

## Data safety form

| Data | Passenger app | Driver app | Purpose | Retention |
| --- | --- | --- | --- | --- |
| Name, phone number | collected | collected | app functionality, safety | while account/device is used |
| Precise location | collected (pickup, during ride) | collected while online | app functionality, safety | 30 days (idle) / 90 days (trips) |
| Photos | — | collected (license, selfie, vehicle, OR/CR, permit) | identity verification by the LGU | while registered |
| Device ID (random app ID) | collected | — | fraud prevention (one booking per device) | while used |
| App interactions (ratings, reports) | collected | collected | safety, service quality | as set by the LGU |

Data is encrypted in transit (HTTPS/WSS), not sold, not used for ads. Users can request deletion via the LGU.

## Release tracks

1. **Internal testing**: EAJ + LGU staff phones (including one Android 6 phone).
2. **Closed testing**: the 10–20 pilot drivers (Prompt 11) and pilot passengers.
3. **Production**: after the pilot fixes; staged rollout 20% → 100%.

Release builds: set the upload keystore in `local.properties`/Gradle signing config (never commit the keystore),
`MABIGO_RELEASE_API_BASE_URL`, `REVERB_RELEASE_HOST`, `REVERB_RELEASE_APP_KEY`, `MAPS_API_KEY` (restricted to the
package + SHA-1), and `google-services.json` in each app module. Upload App Bundles (`bundleRelease`).
