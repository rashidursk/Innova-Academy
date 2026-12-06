-- Read-only verification; does not replace role-based runtime tests.
select id, public, file_size_limit, allowed_mime_types from storage.buckets where id in ('profile-photos','profile-documents');
select tablename, policyname, permissive, roles, cmd, qual, with_check from pg_policies where schemaname='storage' and tablename='objects' and policyname like 'innova_profile_%' order by policyname;
select c.relname, c.relrowsecurity, has_table_privilege('anon',c.oid,'SELECT') as anon_read, has_table_privilege('authenticated',c.oid,'SELECT') as authenticated_read from pg_class c join pg_namespace n on n.oid=c.relnamespace where n.nspname='public' and c.relname in ('student_personal_details','teacher_personal_details');
select has_function_privilege('anon','public.admin_personal_details(text,uuid,jsonb)','EXECUTE') as anon_rpc, has_function_privilege('authenticated','public.admin_personal_details(text,uuid,jsonb)','EXECUTE') as authenticated_rpc;
