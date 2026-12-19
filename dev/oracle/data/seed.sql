create table counterparty (id number primary key, label varchar2(40) not null);
insert into counterparty select level, 'Synthetic CP '||level from dual connect by level<=20;
create table agreement (id number primary key, cp_id number references counterparty,
  effective_from date, effective_until date, mpor_days number);
insert into agreement select level,mod(level-1,20)+1,date '2025-01-01'+level,
  case when mod(level,7)=0 then date '2025-12-31' end,
  case mod(level,3) when 0 then 10 when 1 then 15 else 5 end
  from dual connect by level<=50;
create table collateral (id number primary key, agreement_id number references agreement,
  currency char(3), amount number(18,2));
insert into collateral select level,mod(level-1,50)+1,
  case when level<=50 then 'USD' when level<=100 then 'EUR' else 'JPY' end,
  1000+mod(level*7919+42,100000) from dual connect by level<=150;

create table fx_raw (id number primary key, pair char(6), business_day date,
  revision number, spot number(14,6));
insert into fx_raw
with calendar as (select date '2026-01-01'+level d from dual connect by level<=100),
days as (select d,row_number() over(order by d) n from calendar
  where d-trunc(d,'IW')<5 and d<>date '2026-01-19'),
pairs as (select 1 k,'EURUSD' pair,1.0800 base_rate from dual union all
  select 2,'GBPUSD',1.2600 from dual union all select 3,'USDJPY',148 from dual)
select k*100+n,pair,d,1,
  base_rate+(n+mod(n*17+42,13))*case when k=3 then .01 else .0001 end
from days cross join pairs where n<=60;
insert into fx_raw select 401,pair,business_day,2,spot+.0002 from fx_raw where id=110;
insert into fx_raw select 402,pair,business_day,1,spot from fx_raw where id=220;
insert into fx_raw select 403,pair,business_day,2,null from fx_raw where id=330;
create index fx_lookup on fx_raw(pair,business_day,revision);
create view fx_spot as
select pair,business_day,spot,revision from (
  select f.*, row_number() over(partition by pair,business_day order by revision desc,id desc) rn
  from fx_raw f where spot is not null
) where rn=1;
commit;
