-- Read-only owner audit. Review results; no automatic permission changes.
select c.relname as table_name,c.relrowsecurity as rls_enabled from pg_class c join pg_namespace n on n.oid=c.relnamespace where n.nspname='public' and c.relkind in ('r','p') order by 1;
select tablename,policyname,roles,cmd,qual,with_check from pg_policies where schemaname='public' order by tablename,policyname;
select p.oid::regprocedure as function_name,p.prosecdef as security_definer,has_function_privilege('anon',p.oid,'EXECUTE') as anon_execute,has_function_privilege('authenticated',p.oid,'EXECUTE') as authenticated_execute,p.proconfig from pg_proc p join pg_namespace n on n.oid=p.pronamespace where n.nspname='public' and p.prosecdef order by 1;

-- Storage and account isolation checks (read only).
select id,public,file_size_limit,allowed_mime_types from storage.buckets where id in ('study-materials','homework-files');
select policyname,roles,cmd,qual,with_check from pg_policies where schemaname='storage' and tablename='objects' order by policyname;
select p.oid::regprocedure as function_name,has_function_privilege('authenticated',p.oid,'EXECUTE') as authenticated_execute,has_function_privilege('anon',p.oid,'EXECUTE') as anon_execute from pg_proc p join pg_namespace n on n.oid=p.pronamespace where n.nspname='public' and p.proname in ('attendance_role','classroom_read','exam_staff','commit_invited_account','homework_file_allowed');
