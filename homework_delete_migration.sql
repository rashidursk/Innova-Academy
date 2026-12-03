begin;
drop policy if exists homework_file_delete on storage.objects;
create policy homework_file_delete on storage.objects for delete to authenticated using(bucket_id='homework-files' and public.homework_file_allowed(name,true));
commit;
