# Prompt 11: Field pilot in Mabinay

This phase is mostly people, not code. Use the AI agent to fix what the pilot finds.

## Before the pilot
1. Get from the LGU: official barangay list + center coordinates, fare matrix + ordinance number, max passengers per vehicle type, LGU hotline number, the office that approves drivers.
2. Replace the placeholder seeders with the official data.
3. Create admin accounts for LGU staff and train them on Driver Approvals and Live Map (1 hour).

## Pilot (2 weeks suggested)
4. Register **10–20 real drivers** (mix of habal-habal and pedicab, at least 3 on Android 6–8 phones). Admin approves them using their real licenses.
5. 10+ residents book real rides, including routes from Poblacion to upland barangays.
6. Record per barangay: mobile data signal (none / weak / good), GPS accuracy, whether Google Maps shows the roads. Keep the log in `docs/pilot/coverage-log.csv`.
7. Collect feedback from drivers, passengers and LGU staff (short form).

## After the pilot
8. Give the AI agent the pilot log + feedback and ask it to: tune update intervals, search radius and timeouts; fix bugs; improve any confusing screens.
9. For barangays with weak data: promote the "Call driver" button and pickup details on screen.

## Commit
`fix: field pilot findings and official LGU data` → tag `v0.11-pilot`
