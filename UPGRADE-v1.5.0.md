# v1.5.0 Advanced Fees Management
- Fee-month, student-name, fee-type and payment-status filters; scoped totals from loaded charges (not payment-date collections).
- Review payment, full balance shortcut, client-side overpayment validation, same-ID retry retained while panel remains open. Existing server RPCs enforce admin and ledger constraints.
- Existing receipt export and schema retained. No new migration or signing secret.
- Test full and partial payments, discount, duplicate retry, role isolation, filters, refresh failure after successful payment. Pending request is not persisted across process death or other navigation. Verify ledger before retrying after leaving panel.
- Android compilation and live tests not performed in this environment.
