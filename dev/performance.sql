-- Optional SQL*Plus script. Run as SYS in FREEPDB1 with @performance.sql 1 or 10.
-- Add a separate table without changing baseline results.
whenever sqlerror exit failure
declare
  millions number := &1;
begin
  if millions not in (1,10) then raise_application_error(-20001,'Use 1 or 10'); end if;
end;
/
create table xfc_data.fx_scale as
select level id, mod(level,1000) instrument_id, date '2000-01-01'+floor((level-1)/1000) business_day,
  1+mod(level*7919+42,100000)/1000000 spot from dual connect by level<=&1*1000000;
grant select on xfc_data.fx_scale to xfc_reader;
