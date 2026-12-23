# Development milestones

The published source layout preserves the available snapshots of the original implementation. Milestones are derived from the files in those snapshots and the project records.

## V1.3 — Desktop lending and insight

- Dashboard totals and seven-date lending activity in the Beirut time zone.
- Batch borrowing with a three-active-loan cap per member and rollback of unsuccessful batches.
- History-based book recommendations with popularity-based tie breaking.
- Optional return ratings, rating aggregates and persistent completed-loan rows.
- Late-return fee estimation in Lebanese pounds and finalized fees at return.
- Seven selectable future borrowing periods and XML schema 6.

## V1.2 — Desktop library workspace

- Swing sign-in, catalog, member, loan, report and settings views.
- Search, categories, local book covers, light/dark modes and seeded sample collection.
- Local salted password verification, CSV export and core backend integration.

## V1.1 — Persistence and lending rules

- XML snapshot storage with stable identity restoration and validated loading.
- Borrower ownership, immutable completed loan records, deadlines and overdue detection.
- Guarded editing and deletion; retained historical details.

## V1.0 — Academic console implementation

- `Member`, `Transaction`, `LibraryItem`, `Book`, `Magazine`, `Library` and `Demo`.
- Inheritance, interface-based behavior, private state and subtype polymorphism.
- Fixed-capacity arrays, sequential IDs, search, item availability and console demonstration.
