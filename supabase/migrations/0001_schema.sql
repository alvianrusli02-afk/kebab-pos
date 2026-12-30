-- Kebab cart POS: cloud schema (Supabase / PostgreSQL)
-- Money is whole rupiah. Run once on a new project.

create table members (
  user_id uuid primary key references auth.users(id) on delete cascade,
  role text not null check (role in ('owner','device'))
);

create or replace function is_member() returns boolean
language sql stable security definer set search_path = public as
$$ select exists (select 1 from members where user_id = auth.uid()) $$;

-- Menu (edited on the tablet, copied here) -----------------------------
create table categories (
  id uuid primary key, name text not null, position int not null default 0,
  active boolean not null default true, updated_at timestamptz not null default now());
create table products (
  id uuid primary key, category_id uuid not null references categories(id), name text not null,
  active boolean not null default true, sold_out boolean not null default false,
  updated_at timestamptz not null default now());
create table variations (
  id uuid primary key, product_id uuid not null references products(id), name text not null,
  price bigint not null check (price >= 0), position int not null default 0,
  active boolean not null default true, updated_at timestamptz not null default now());
create table modifier_groups (
  id uuid primary key, name text not null,
  min_select int not null default 0 check (min_select >= 0),
  max_select int not null default 1 check (max_select >= 1),
  active boolean not null default true, updated_at timestamptz not null default now(),
  check (max_select >= min_select));
create table modifiers (
  id uuid primary key, group_id uuid not null references modifier_groups(id), name text not null,
  price bigint not null default 0 check (price >= 0),
  max_quantity int not null default 1 check (max_quantity >= 1),
  active boolean not null default true, updated_at timestamptz not null default now());
create table product_modifier_groups (
  product_id uuid not null references products(id),
  group_id uuid not null references modifier_groups(id),
  active boolean not null default true, updated_at timestamptz not null default now(),
  primary key (product_id, group_id));

-- Sales (add-only) -----------------------------------------------------
-- Lines keep their own copy of names and prices, with no link back to the menu.
create table orders (
  id uuid primary key,
  order_code text not null unique,
  device_code text not null,
  queue_no int not null check (queue_no > 0),
  created_at timestamptz not null,
  business_date date not null,
  cashier_name text not null,
  payment_method text not null,
  subtotal bigint not null check (subtotal >= 0),
  discount bigint not null default 0 check (discount >= 0),
  total bigint not null check (total >= 0),
  cash_received bigint,
  change_given bigint,
  uploaded_at timestamptz not null default now(),
  check (total = subtotal - discount));
create table order_lines (
  id uuid primary key,
  order_id uuid not null references orders(id),
  line_no int not null,
  product_name text not null,
  category_name text not null,
  variation_name text not null default '',
  unit_price bigint not null check (unit_price >= 0),
  addons_text text not null default '',
  addons_total bigint not null default 0 check (addons_total >= 0),
  quantity int not null check (quantity > 0),
  discount bigint not null default 0 check (discount >= 0),
  line_total bigint not null,
  unique (order_id, line_no),
  check (line_total = (unit_price + addons_total) * quantity - discount));
create table order_events (
  id uuid primary key,
  order_id uuid not null references orders(id),
  type text not null check (type in ('void','refund')),
  reason text not null check (length(trim(reason)) > 0),
  approved_by text not null,
  created_at timestamptz not null,
  business_date date not null);
-- v1: a sale can be reversed once, in full.
create unique index one_reversal_per_order on order_events(order_id);

-- Permanent spreadsheet row for every sale line and reversal line --------
create table sheet_counter (id boolean primary key default true check (id), last_row bigint not null);
insert into sheet_counter values (true, 1);   -- row 1 is the header
create table sheet_rows (
  row_no bigint primary key,
  line_id uuid not null references order_lines(id),
  event_id uuid references order_events(id),
  written_at timestamptz);
create unique index sheet_sale_once on sheet_rows(line_id) where event_id is null;
create unique index sheet_reversal_once on sheet_rows(line_id, event_id) where event_id is not null;

create or replace function add_sheet_row(p_line uuid, p_event uuid) returns void
language plpgsql security definer set search_path = public as $$
declare n bigint;
begin
  update sheet_counter set last_row = last_row + 1 returning last_row into n;
  insert into sheet_rows(row_no, line_id, event_id) values (n, p_line, p_event);
end $$;

create or replace function forbid_change() returns trigger language plpgsql as
$$ begin raise exception 'sales records cannot be changed or deleted'; end $$;
create trigger orders_frozen before update or delete on orders for each row execute function forbid_change();
create trigger lines_frozen before update or delete on order_lines for each row execute function forbid_change();
create trigger events_frozen before update or delete on order_events for each row execute function forbid_change();

-- Upload a whole sale in one transaction. Safe to call again. ----------
create or replace function upload_order(p jsonb) returns text
language plpgsql security definer set search_path = public as $$
declare v_id uuid := (p->>'id')::uuid; l jsonb; v_sum bigint; v_count int;
begin
  if not is_member() then raise exception 'not allowed'; end if;

  insert into orders(id, order_code, device_code, queue_no, created_at, business_date,
                     cashier_name, payment_method, subtotal, discount, total, cash_received, change_given)
  values (v_id, p->>'order_code', p->>'device_code', (p->>'queue_no')::int,
          (p->>'created_at')::timestamptz,
          ((p->>'created_at')::timestamptz at time zone 'Asia/Jakarta')::date,
          p->>'cashier_name', p->>'payment_method', (p->>'subtotal')::bigint,
          coalesce((p->>'discount')::bigint, 0), (p->>'total')::bigint,
          (p->>'cash_received')::bigint, (p->>'change_given')::bigint)
  on conflict (id) do nothing;
  if not found then return 'duplicate'; end if;

  for l in select * from jsonb_array_elements(p->'lines') loop
    insert into order_lines(id, order_id, line_no, product_name, category_name, variation_name,
                            unit_price, addons_text, addons_total, quantity, discount, line_total)
    values ((l->>'id')::uuid, v_id, (l->>'line_no')::int, l->>'product_name', l->>'category_name',
            coalesce(l->>'variation_name',''), (l->>'unit_price')::bigint,
            coalesce(l->>'addons_text',''), coalesce((l->>'addons_total')::bigint,0),
            (l->>'quantity')::int, coalesce((l->>'discount')::bigint,0), (l->>'line_total')::bigint);
    perform add_sheet_row((l->>'id')::uuid, null);
  end loop;

  select coalesce(sum(line_total),0), count(*) into v_sum, v_count from order_lines where order_id = v_id;
  if v_count = 0 or v_sum <> (p->>'total')::bigint then
    raise exception 'order total does not match its lines';
  end if;
  if p->>'payment_method' = 'cash'
     and coalesce((p->>'cash_received')::bigint, -1) < (p->>'total')::bigint then
    raise exception 'cash received is less than the total';
  end if;
  return 'saved';
end $$;

create or replace function upload_event(p jsonb) returns text
language plpgsql security definer set search_path = public as $$
declare v_id uuid := (p->>'id')::uuid; r record;
begin
  if not is_member() then raise exception 'not allowed'; end if;
  insert into order_events(id, order_id, type, reason, approved_by, created_at, business_date)
  values (v_id, (p->>'order_id')::uuid, p->>'type', p->>'reason', p->>'approved_by',
          (p->>'created_at')::timestamptz,
          ((p->>'created_at')::timestamptz at time zone 'Asia/Jakarta')::date)
  on conflict (id) do nothing;
  if not found then return 'duplicate'; end if;
  for r in select id from order_lines where order_id = (p->>'order_id')::uuid order by line_no loop
    perform add_sheet_row(r.id, v_id);
  end loop;
  return 'saved';
end $$;

-- What the Google Sheets function will read (Phase 6) ------------------
create view sheet_feed with (security_invoker = true) as
select s.row_no, s.written_at, o.order_code, o.id as order_id,
       coalesce(e.business_date, o.business_date) as business_date,
       (coalesce(e.created_at, o.created_at) at time zone 'Asia/Jakarta')::time(0) as business_time,
       o.cashier_name, l.product_name, l.category_name, l.variation_name, l.addons_text,
       l.quantity * k.sign as quantity, l.unit_price,
       l.addons_total * l.quantity * k.sign as addons_total,
       l.line_total * k.sign as line_total, l.discount * k.sign as discount,
       o.payment_method, o.total * k.sign as order_total,
       coalesce(e.type, 'sale') as status
from sheet_rows s
join order_lines l on l.id = s.line_id
join orders o on o.id = l.order_id
left join order_events e on e.id = s.event_id
cross join lateral (select case when e.id is null then 1 else -1 end as sign) k;

-- Access rules ----------------------------------------------------------
do $$
declare t text;
begin
  foreach t in array array['members','categories','products','variations','modifier_groups','modifiers',
    'product_modifier_groups','orders','order_lines','order_events','sheet_counter','sheet_rows'] loop
    execute format('alter table %I enable row level security', t);
    execute format('revoke all on %I from anon, authenticated', t);
  end loop;
  -- menu: members read and write, nobody deletes
  foreach t in array array['categories','products','variations','modifier_groups','modifiers','product_modifier_groups'] loop
    execute format('grant select, insert, update on %I to authenticated', t);
    execute format('create policy member_all on %I for all to authenticated using (is_member()) with check (is_member())', t);
  end loop;
  -- sales: members read; writing only through the upload functions
  foreach t in array array['orders','order_lines','order_events','sheet_rows'] loop
    execute format('grant select on %I to authenticated', t);
    execute format('create policy member_read on %I for select to authenticated using (is_member())', t);
  end loop;
end $$;
revoke all on sheet_feed from anon, authenticated;
grant select on sheet_feed to authenticated;
revoke execute on function add_sheet_row(uuid,uuid), upload_order(jsonb), upload_event(jsonb), is_member()
  from public, anon, authenticated;
grant execute on function upload_order(jsonb), upload_event(jsonb), is_member() to authenticated;
