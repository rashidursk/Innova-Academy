begin;
create or replace function public.admin_student_overview(p_id uuid) returns jsonb
language plpgsql stable security definer set search_path='' as $$
declare base jsonb; net numeric; paid numeric; exams bigint; marks bigint; full_marks bigint;
begin
 if public.attendance_role() is distinct from 'admin' then raise exception 'Not allowed' using errcode='42501'; end if;
 base := public.admin_student_summary(p_id);
 select coalesce(sum(c.amount-c.discount),0) into net from public.fee_charges c where c.admission_id=p_id;
 select coalesce(sum(p.amount),0) into paid from public.fee_payments p join public.fee_charges c on c.id=p.charge_id where c.admission_id=p_id;
 select count(*),coalesce(sum(m.marks),0),coalesce(sum(e.full_marks),0) into exams,marks,full_marks from public.academy_marks m join public.academy_exams e on e.id=m.exam_id where m.student_id=p_id and e.published;
 return base || jsonb_build_object('net_fee',net,'paid_fee',paid,'due_fee',net-paid,'exam_count',exams,'exam_marks',marks,'exam_full',full_marks);
end $$;
revoke all on function public.admin_student_overview(uuid) from public,anon;
grant execute on function public.admin_student_overview(uuid) to authenticated;
commit;
