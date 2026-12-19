sqlplus -s -L /nolog <<SQL
whenever sqlerror exit failure
connect xfc_reader/"$READER_PASSWORD"@//localhost:1521/FREEPDB1
select 1 from xfc_data.fx_spot where rownum=1;
exit
SQL
