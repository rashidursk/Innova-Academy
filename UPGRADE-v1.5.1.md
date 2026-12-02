# v1.5.1 — Professional Payment Receipt
- A4 PDF with branded header, original receipt ID, payment details and separate current ledger summary.
- Scrollable in-app receipt details preview; save via Android document picker; optional share of the saved URI.
- Dates parsed as IST when server timestamp is valid. Current ledger is explicitly not a historical balance.
- No SQL, signing, package or fee calculation changes. Existing authorization remains server-side.
- Build and test on device: admin/student/guardian authorized receipt, partial payments, long names, PDF save/cancel, share to trusted recipient. Saved PDFs remain outside app storage and are not deleted on logout.
- Android compilation and PDF rendering not tested in this environment.
