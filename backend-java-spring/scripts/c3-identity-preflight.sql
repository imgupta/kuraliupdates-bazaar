-- Read-only C3 identity preflight. Run in an explicitly selected isolated schema.
-- No contact values or account identifiers are emitted. Any nonzero count blocks
-- removal of compatibility paths until reviewed remediation and rehearsal.
set pagesize 100
set linesize 160
set heading on
set feedback on
whenever sqlerror exit failure rollback

select 'SELLERS' as profile_table,
       count(*) as total_profiles,
       sum(case when user_id is null or trim(user_id) is null then 1 else 0 end) as unlinked_profiles,
       sum(case when user_id is not null and not exists
           (select 1 from users u where u.user_id = s.user_id) then 1 else 0 end) as orphan_profiles
from sellers s
union all
select 'DELIVERY_AGENTS', count(*),
       sum(case when user_id is null or trim(user_id) is null then 1 else 0 end),
       sum(case when user_id is not null and not exists
           (select 1 from users u where u.user_id = d.user_id) then 1 else 0 end)
from delivery_agents d
union all
select 'DAILY_HELP_PROFESSIONALS', count(*),
       sum(case when user_id is null or trim(user_id) is null then 1 else 0 end),
       sum(case when user_id is not null and not exists
           (select 1 from users u where u.user_id = p.user_id) then 1 else 0 end)
from daily_help_professionals p;

select 'SELLERS' as profile_table, count(*) as duplicate_user_ids
from (select user_id from sellers where user_id is not null group by user_id having count(*) > 1)
union all
select 'DELIVERY_AGENTS', count(*)
from (select user_id from delivery_agents where user_id is not null group by user_id having count(*) > 1)
union all
select 'DAILY_HELP_PROFESSIONALS', count(*)
from (select user_id from daily_help_professionals where user_id is not null group by user_id having count(*) > 1);

select version, description, success
from flyway_schema_history
order by installed_rank;
exit success
