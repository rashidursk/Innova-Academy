-- Read-only owner audit. Review results; no automatic permission changes.
select c.relname as table_name,c.relrowsecurity as rls_enabled from pg_class c join pg_namespace n on n.oid=c.relnamespace where n.nspname='public' and c.relkind in ('r','p') order by 1;
select tablename,policyname,roles,cmd,qual,with_check from pg_policies where schemaname='public' order by tablename,policyname;
select p.oid::regprocedure as function_name,p.prosecdef as security_definer,has_function_privilege('anon',p.oid,'EXECUTE') as anon_execute,has_function_privilege('authenticated',p.oid,'EXECUTE') as authenticated_execute,p.proconfig from pg_proc p join pg_namespace n on n.oid=p.pronamespace where n.nspname='public' and p.prosecdef order by 1;

-- Storage and account isolation checks (read only).
select id,public,file_size_limit,allowed_mime_types from storage.buckets where id in ('study-materials','homework-files');
select policyname,roles,cmd,qual,with_check from pg_policies where schemaname='storage' and tablename='objects' order by policyname;
select p.oid::regprocedure as function_name,has_function_privilege('authenticated',p.oid,'EXECUTE') as authenticated_execute,has_function_privilege('anon',p.oid,'EXECUTE') as anon_execute from pg_proc p join pg_namespace n on n.oid=p.pronamespace where n.nspname='public' and p.proname in ('attendance_role','classroom_read','exam_staff','commit_invited_account','homework_file_allowed');

-- v2.4.6: additional read-only checks. Rows are review candidates, not proof of exposure.
select c.relname as table_without_rls from pg_class c join pg_namespace n on n.oid=c.relnamespace where n.nspname='public' and c.relkind in ('r','p') and not c.relrowsecurity;
select table_name,grantee,privilege_type from information_schema.role_table_grants where table_schema='public' and grantee in ('anon','authenticated','PUBLIC') order by table_name,grantee,privilege_type;
select p.oid::regprocedure as anon_callable_definer,p.proconfig from pg_proc p join pg_namespace n on n.oid=p.pronamespace where n.nspname='public' and p.prosecdef and has_function_privilege('anon',p.oid,'EXECUTE');
select p.oid::regprocedure as service_rpc,has_function_privilege('service_role',p.oid,'EXECUTE') as service_execute,has_function_privilege('authenticated',p.oid,'EXECUTE') as authenticated_execute,has_function_privilege('anon',p.oid,'EXECUTE') as anon_execute from pg_proc p join pg_namespace n on n.oid=p.pronamespace where n.nspname='public' and p.proname='commit_invited_account';
select expected.id, b.id is not null as exists_in_storage,b.public,b.file_size_limit from (values ('study-materials'),('homework-files')) as expected(id) left join storage.buckets b on b.id=expected.id;
select role,active,count(*) as account_count from public.profiles group by role,active order by role,active;
