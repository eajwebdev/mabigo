# MOA checklist: LGU of Mabinay × EAJ Web Development Services

Points to settle in the Memorandum of Agreement before production (Prompt 12, item 16). Not legal advice; the
LGU's legal office drafts the MOA.

- [ ] **EAJ credit stays** in every placement of brief section 7 (app splash, footers, About screens, admin footer
      and login, share-trip page, privacy/terms pages, Play Store descriptions), linking to facebook.com/eajwebdev.
- [ ] **Source code ownership and license**: who owns `mabigo-api` and `mabigo-android`; whether the LGU may modify
      or hand them to another developer; whether EAJ may reuse the code for other LGUs.
- [ ] **Hosting**: who pays for the VPS, domain and TLS certificate (Android-6-trusted CA); who holds the
      server and DNS credentials.
- [ ] **SMS**: who pays the SMS gateway (OTP, approval notices, SOS); registered sender name.
- [ ] **Google Play**: whose developer account publishes both apps; who holds the upload keystore.
- [ ] **Firebase / Google Maps**: whose Google Cloud project; billing alerts.
- [ ] **Maintenance**: response times for outages and bugs, Android/Play policy updates, yearly
      `targetSdk` updates, security updates, cost (if any) after the free build.
- [ ] **Data privacy (RA 10173)**: LGU as personal information controller; EAJ as processor only when maintaining
      the system; DPO named; NPC registration if required; breach notification steps; retention
      (30 days idle tracking, 90 days trip breadcrumbs, documents while registered).
- [ ] **Backups**: off-server storage owned by the LGU; restore test schedule.
- [ ] **Handover**: admin manual, driver guide, poster, training session, all credentials transferred.
