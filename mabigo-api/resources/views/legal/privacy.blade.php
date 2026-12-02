<x-legal.layout title="Privacy Policy" updated="November 2026">
    <p>MabiGo is the habal-habal and pedicab booking service of the Municipality of Mabinay, Negros Oriental (the "LGU"). The LGU is the <strong>personal information controller</strong> under the Data Privacy Act of 2012 (Republic Act No. 10173). EAJ Web Development Services built the system and may act as a <strong>personal information processor</strong> for maintenance, under a written agreement with the LGU.</p>

    <h2>What we collect</h2>
    <p><strong>Passengers (no account):</strong></p>
    <ul>
        <li>Your name and mobile number, so your driver can call you.</li>
        <li>A random device ID created by the app (not your phone's IMEI).</li>
        <li>Pickup and drop-off locations, landmarks, notes, number of passengers, ratings, reports and SOS alerts for each ride.</li>
        <li>A notification token, if you allow notifications.</li>
        <li>Your Google name and email, only if you choose “Continue with Google” (optional).</li>
    </ul>
    <p><strong>Drivers:</strong></p>
    <ul>
        <li>Full name, mobile number, birthdate, home barangay, address and emergency contact.</li>
        <li>Driver's license number, expiry and restriction codes; photos of the license (front and back), a selfie holding the license, the vehicle with its plate, the OR/CR and, if required, the LGU permit; a profile photo.</li>
        <li><strong>Live location while you are online</strong> (about every 15 seconds when waiting, every 3–4 seconds during a trip). Location is <strong>not</strong> collected while you are offline.</li>
    </ul>

    <h2>Why we use it</h2>
    <ul>
        <li>To match passengers with the nearest approved driver and show each other's position during a ride.</li>
        <li>To verify that drivers are licensed and approved by the LGU, and to warn them before their license expires.</li>
        <li>For safety: SOS alerts, trip sharing with family, investigating complaints and no-shows.</li>
        <li>To keep the service fair: blocking abusive phone numbers or devices.</li>
    </ul>

    <h2>Who can see it</h2>
    <ul>
        <li>Your driver sees your name, number and pickup point. You see your driver's name, photo, plate, rating and live position.</li>
        <li>Authorized LGU staff see driver documents, the live map and ride records. Driver documents are stored privately and are never published.</li>
        <li>Anyone you send a trip-share link to sees the driver, plate and position <strong>until the ride ends</strong>.</li>
        <li>SMS and push notifications are sent through an SMS provider and Google Firebase Cloud Messaging.</li>
        <li>We do not sell personal data.</li>
    </ul>

    <h2>How long we keep it</h2>
    <ul>
        <li>Driver location while online (idle tracking): <strong>30 days</strong>, then deleted automatically.</li>
        <li>Trip routes (breadcrumbs): <strong>90 days</strong>, then deleted automatically.</li>
        <li>Ride records, ratings and reports: as long as needed for safety and audit, as set by the LGU.</li>
        <li>Driver documents: while the driver is registered, and as required by LGU record rules after that.</li>
    </ul>

    <h2>Your rights</h2>
    <p>Under RA 10173 you may ask to be informed, to access, correct or erase your data, to object, and to file a complaint with the National Privacy Commission. Passengers can edit their name and number or clear app data in the app. For other requests contact the LGU of Mabinay Data Protection Officer.</p>

    <h2>Contact</h2>
    <p>Municipality of Mabinay, Negros Oriental · Data Protection Officer: {{ ($dpo = \App\Support\Settings::string('dpo_contact')) === 'TODO' ? '(to be provided by the LGU)' : $dpo }} · Hotline: {{ ($h = \App\Support\Settings::string('lgu_hotline')) === 'TODO' ? '(to be provided by the LGU)' : $h }}</p>
</x-legal.layout>
