begin;
create or replace function public.admin_month_report(p_month date) returns jsonb language plpgsql stable security definer set search_path='' as $$
declare result jsonb; next_month date;
begin
 if public.attendance_role() is distinct from 'admin' then raise exception 'Admin required'; end if;
 if p_month is null or extract(day from p_month)<>1 then raise exception 'Invalid month'; end if;
 next_month := (p_month + interval '1 month')::date;
 select jsonb_build_object('students',(select count(*) from public.admissions where active),'teachers',(select count(*) from public.teachers where active),'batches',(select count(*) from public.academic_batches where active),'present',(select count(*) from public.attendance where day>=p_month and day<next_month and status='Present'),'late',(select count(*) from public.attendance where day>=p_month and day<next_month and status='Late'),'absent',(select count(*) from public.attendance where day>=p_month and day<next_month and status='Absent'),'leave',(select count(*) from public.attendance where day>=p_month and day<next_month and status='Leave'),'charged',coalesce(sum(c.amount),0),'discount',coalesce(sum(c.discount),0),'paid',coalesce(sum(p.total),0),'due',coalesce(sum(c.amount-c.discount-coalesce(p.total,0)),0),'exams',(select count(*) from public.academy_exams where exam_day>=p_month and exam_day<next_month),'published',(select count(*) from public.academy_exams where exam_day>=p_month and exam_day<next_month and published)) into result from public.fee_charges c left join lateral (select sum(f.amount) total from public.fee_payments f where f.charge_id=c.id) p on true where c.period=p_month;
 return result;
end $$;
revoke all on function public.admin_month_report(date) from public,anon;
grant execute on function public.admin_month_report(date) to authenticated;
commit;
