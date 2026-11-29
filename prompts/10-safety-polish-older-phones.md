# Prompt 10: Safety, polish and older-phone support

**Before you start:** read `00-PROJECT-BRIEF.md`.

## Safety
1. **SOS** (both apps): hold-to-activate button (2 s) → `POST /rides/{id}/sos` with location → admin panel alarm + SMS to the LGU hotline number in settings + the driver's emergency contact (driver SOS) → in-app screen with LGU hotline and 911 call buttons.
2. **Share trip** link with live map (`/t/{token}`), expires when the ride ends.
3. **Driver verification on pickup**: passenger screen shows the driver photo and plate large; driver app shows the passenger name.
4. **Ratings**: drivers under 3.5 average after 20 rides flagged for admin review.

## Polish
5. Every screen has loading, empty, error, no-internet and GPS-off states.
6. Accessibility: content descriptions, 48 dp touch targets, font scaling up to 1.3× without clipping.
7. Binisaya-ready: every string in `strings.xml`; add `values-ceb/` with the main screens translated (mark the translations for LGU review).
8. Sounds: offer ring (driver), "Driver found" chime (passenger).
9. Privacy policy + Terms pages (web) linked from both apps and the Play listing.

## Older phones (Android 6.0+, 1–2 GB RAM)
10. Test matrix: Android 6 or 7 phone (1–2 GB RAM), Android 10–12, Android 14+.
11. Verify HTTPS + WSS work on Android 6 with the production certificate (see brief: Let's Encrypt is not trusted on Android ≤ 7.0).
12. Performance: Baseline Profiles generated, R8 full mode, images via Coil with size limits, no recomposition loops (Layout Inspector), startup < 3 s on the slow phone in release build.
13. APK size target < 15 MB per app (enable resource shrinking, split by ABI in the App Bundle).

## Acceptance checklist
- [ ] SOS reaches the admin panel within 3 s and sends the SMS
- [ ] Both apps pass the test matrix with release builds
- [ ] Startup under 3 s on the slow phone

## Commit
`feat: sos, share trip, polish, ceb strings, older phone performance` → tag `v0.10-polish`
