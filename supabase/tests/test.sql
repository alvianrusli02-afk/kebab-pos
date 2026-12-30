\set ON_ERROR_STOP on
\pset footer off
insert into auth.users values ('00000000-0000-0000-0000-000000000001'), ('00000000-0000-0000-0000-000000000002');
insert into members values ('00000000-0000-0000-0000-000000000001','device');

create schema t;
create function t.sale(id text, code text, total int, cash int) returns jsonb language sql as $$
 select jsonb_build_object('id',id,'order_code',code,'device_code','A','queue_no',1,
  'created_at','2026-12-29T18:30:00+00:00','cashier_name','Test','payment_method','cash',
  'subtotal',total,'total',total,'cash_received',cash,'change_given',cash-total,
  'lines',jsonb_build_array(jsonb_build_object('id',gen_random_uuid(),'line_no',1,'product_name','Kebab',
  'category_name','Kebab','variation_name','Kecil','unit_price',18000,'quantity',1,'line_total',18000))) $$;
create function t.expect_fail(q text, label text) returns text language plpgsql as $$
begin execute q; return 'FAIL ' || label; exception when others then return 'PASS ' || label; end $$;
grant usage on schema t to authenticated, anon;

set role authenticated;
set test.uid = '00000000-0000-0000-0000-000000000001';
insert into categories(id,name) values ('10000000-0000-0000-0000-000000000001','Kebab');
insert into products(id,category_id,name) values ('20000000-0000-0000-0000-000000000001','10000000-0000-0000-0000-000000000001','Kebab');

select case when upload_order(t.sale('30000000-0000-0000-0000-000000000001','A-1',18000,20000))='saved' then 'PASS first upload saves' else 'FAIL' end;
select case when upload_order(t.sale('30000000-0000-0000-0000-000000000001','A-1',18000,20000))='duplicate' then 'PASS retry adds nothing' else 'FAIL' end;
select case when count(*)=1 then 'PASS one order, one sheet row' else 'FAIL' end from sheet_rows;
select case when business_date='2026-12-30' then 'PASS late evening UTC is next day in WIB' else 'FAIL' end from orders;
select t.expect_fail($q$select upload_order(t.sale('30000000-0000-0000-0000-000000000002','A-2',99000,99000))$q$,'wrong total rejected');
select t.expect_fail($q$select upload_order(t.sale('30000000-0000-0000-0000-000000000003','A-3',18000,10000))$q$,'short cash rejected');
select case when count(*)=1 then 'PASS rejected sales left nothing behind' else 'FAIL' end from orders;
update products set name='Kebab Baru' where true;
select case when product_name='Kebab' then 'PASS old sale keeps its name after menu change' else 'FAIL' end from order_lines;
select t.expect_fail($q$update orders set total=1$q$,'device cannot edit a sale');
select t.expect_fail($q$delete from orders$q$,'device cannot delete a sale');
select t.expect_fail($q$delete from products$q$,'menu cannot be deleted');
select upload_event(jsonb_build_object('id','40000000-0000-0000-0000-000000000001','order_id','30000000-0000-0000-0000-000000000001','type','void','reason','salah input','approved_by','Owner','created_at','2026-12-29T18:40:00+00:00'));
select upload_event(jsonb_build_object('id','40000000-0000-0000-0000-000000000001','order_id','30000000-0000-0000-0000-000000000001','type','void','reason','salah input','approved_by','Owner','created_at','2026-12-29T18:40:00+00:00'));
select case when count(*)=2 and sum(line_total)=0 and max(row_no)=3 then 'PASS void adds one negative row, no gaps' else 'FAIL' end from sheet_feed;
set test.uid = '00000000-0000-0000-0000-000000000002';
select case when count(*)=0 then 'PASS stranger sees no sales' else 'FAIL' end from orders;
select t.expect_fail($q$select upload_order(t.sale('30000000-0000-0000-0000-000000000004','A-4',18000,20000))$q$,'stranger cannot upload');
set role anon;
select t.expect_fail($q$select * from orders$q$,'anonymous cannot read');
reset role;
select t.expect_fail($q$delete from orders$q$,'even the database admin is blocked by the freeze trigger');
