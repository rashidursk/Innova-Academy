-- Additive RPC only; no existing data or policies modified.
begin;
create or replace function public.admin_student_summary(p_id uuid) returns jsonb
language plpgsql stable security definer set search_path='' as $$
declare result jsonb;
begin
 if public.attendance_role() is distinct from 'admin' then raise exception 'Not allowed' using errcode='42501'; end if;
 if not exists(select 1 from public.admissions where id=p_id) then raise exception 'Student not found'; end if;
 select jsonb_build_object('present',count(*) filter(where status='Present'),'absent',count(*) filter(where status='Absent'),'late',count(*) filter(where status='Late'),'leave',count(*) filter(where status='Leave'), 'account_status',coalesce((select case when p.active then 'Linked / Active' else 'Linked / Inactive' end from public.attendance_accounts a join public.profiles p on p.id=a.profile_id where a.admission_id=p_id),'Not Linked')) into result from public.attendance where admission_id=p_id;
 return result;
end $$;
revoke all on function public.admin_student_summary(uuid) from public,anon;
grant execute on function public.admin_student_summary(uuid) to authenticated;
commit;
