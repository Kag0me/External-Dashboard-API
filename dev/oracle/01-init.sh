#!/bin/bash
(
  [[ "$READER_PASSWORD" =~ ^[A-Za-z][A-Za-z0-9]{14,29}$ ]] || exit 1
  sqlplus -s / as sysdba <<SQL
whenever sqlerror exit failure
whenever oserror exit failure
alter session set container=FREEPDB1;
create user xfc_data no authentication quota unlimited on users;
create user xfc_reader identified by "$READER_PASSWORD";
grant create session to xfc_reader;
alter session set current_schema=xfc_data;
@/container-entrypoint-initdb.d/data/seed.sql
grant select on xfc_data.counterparty to xfc_reader;
grant select on xfc_data.agreement to xfc_reader;
grant select on xfc_data.collateral to xfc_reader;
grant select on xfc_data.fx_spot to xfc_reader;
exit
SQL
) || exit 1
