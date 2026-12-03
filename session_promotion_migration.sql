begin;
create or replace function public.session_promotion_roster(p_batch uuid) returns table(id uuid,name text) language plpgsql security definer set search_path='' as $$ begin
 if public.attendance_role() is distinct from 'admin' then raise exception 'Admin required'; end if;
 return query select a.id,a.name from public.batch_students s join public.admissions a on a.id=s.admission_id where s.batch_id=p_batch and a.active order by a.name,a.id;
end $$;
create or replace function public.session_promote(p_source uuid,p_target uuid,p_students uuid[]) returns integer language plpgsql security definer set search_path='' as $$
declare src public.academic_batches; dst public.academic_batches; added integer; needed integer;
begin
 if public.attendance_role() is distinct from 'admin' then raise exception 'Admin required'; end if;
 if p_source=p_target or coalesce(cardinality(p_students),0)=0 then raise exception 'Invalid selection'; end if;
 lock table public.batch_students in share row exclusive mode;
 select * into src from public.academic_batches where id=p_source;
 select * into dst from public.academic_batches where id=p_target for update;
 if src.id is null or dst.id is null or not dst.active or src.session=dst.session then raise exception 'Choose an active batch in another session'; end if;
 if exists(select 1 from unnest(p_students) x(id) where not exists(select 1 from public.batch_students s join public.admissions a on a.id=s.admission_id and a.active where s.batch_id=p_source and s.admission_id=x.id)) then raise exception 'Invalid student'; end if;
 select count(distinct x.id) into needed from unnest(p_students) x(id) where not exists(select 1 from public.batch_students s where s.batch_id=p_target and s.admission_id=x.id);
 if needed+(select count(*) from public.batch_students where batch_id=p_target)>dst.capacity then raise exception 'Target capacity exceeded'; end if;
 insert into public.batch_students(batch_id,admission_id) select p_target,x.id from unnest(p_students) x(id) on conflict do nothing;
 get diagnostics added=row_count; return added;
end $$;
revoke all on function public.session_promotion_roster(uuid),public.session_promote(uuid,uuid,uuid[]) from public,anon;
grant execute on function public.session_promotion_roster(uuid),public.session_promote(uuid,uuid,uuid[]) to authenticated;
commit;
