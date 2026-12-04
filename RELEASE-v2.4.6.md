# v2.4.6 Security review checkpoint
Version code 141. No database mutation or permission changes. Existing application logic and signing unchanged.

Run security_audit.sql in Supabase SQL Editor as project owner. Review missing RLS, anonymous executable security-definer functions, search_path, direct grants, storage bucket visibility, helper permissions and service-only account commit. Grants alone do not establish exposure when RLS applies. Do not revoke permissions blindly.

If baseline v1.9.0 is installed and the v2.2.0 combined migration has not been applied, back up database and storage and review/apply that migration before testing. Do not rerun blindly.

Runtime checklist: use separate test accounts for admin, teacher, student and guardian. Confirm student A cannot read student B records or files, guardian can see only linked children, teacher can modify only assigned classes, inactive accounts cannot access protected data, non-admin cannot provision accounts, and signed-out accounts cannot access previous cached data. Test expired tokens, password reset, offline/reconnect, private attachments and receipt sharing. Check deployed Edge Function matches reviewed source. Verify public signup configuration. Use test data only. Do not share tokens or secrets in audit output.

Static review only; Android build, live database and role isolation tests pending. Not a stable release certification.
