-- ---------------------------------------------------------------------------
-- Apex — Supabase policies for community packs
-- ---------------------------------------------------------------------------
-- Apply this in the Supabase SQL editor for project npmiqctcikoillngapdr.
-- The app authenticates with the *publishable* (anon) key, which is embedded in
-- the APK and must therefore be treated as public. Without these policies any
-- of the tens of thousands of installed clients — or anyone who pulls the key
-- out of the APK — can insert, update or delete every row in the table.
--
-- What this file gives you:
--   * reads stay public (anyone can browse packs, that is the point)
--   * inserts are allowed, but the row must pass basic content checks
--   * updates and deletes are NOT possible from the app at all
--   * a holding table for abuse reports
--
-- Re-run the whole file after editing; every statement is idempotent.
-- ---------------------------------------------------------------------------

-- ---------------------------------------------------------------------------
-- 1. community_packs
-- ---------------------------------------------------------------------------
alter table public.community_packs enable row level security;

-- Drop the permissive policies if an earlier setup created them.
drop policy if exists "community_packs_select" on public.community_packs;
drop policy if exists "community_packs_insert" on public.community_packs;
drop policy if exists "community_packs_update" on public.community_packs;
drop policy if exists "community_packs_delete" on public.community_packs;

-- Public read: the sheet lists packs for everyone, signed in or not.
create policy "community_packs_select"
    on public.community_packs
    for select
    to anon, authenticated
    using (true);

-- Insert only, with content guard rails. There is deliberately no UPDATE or
-- DELETE policy: once a pack is published it cannot be rewritten or removed by
-- the client. Removal is a moderator action (service role / dashboard).
create policy "community_packs_insert"
    on public.community_packs
    for insert
    to anon, authenticated
    with check (
            length(trim(name)) between 3 and 60
        and length(trim(description)) <= 300
        and jsonb_typeof(sites) = 'array'
        and jsonb_array_length(sites) between 1 and 12
        and length(coalesce(author, '')) <= 40
    );

-- Basic rate limiting without a backend: refuse duplicate ids and cap rows per
-- author per hour. A determined attacker can work around this; it stops the
-- cheap flood, which is what actually happens in practice.
create or replace function public.community_packs_rate_limit()
returns trigger
language plpgsql
security definer
as $$
declare
    recent int;
begin
    select count(*) into recent
    from public.community_packs
    where author = new.author
      and created_at > now() - interval '1 hour';

    if recent >= 5 then
        raise exception 'rate limit: at most 5 packs per author per hour';
    end if;

    return new;
end;
$$;

drop trigger if exists community_packs_rate_limit on public.community_packs;
create trigger community_packs_rate_limit
    before insert on public.community_packs
    for each row execute function public.community_packs_rate_limit();

-- Helpful index for the rate-limit check and for the "newest first" listing.
create index if not exists community_packs_author_created_idx
    on public.community_packs (author, created_at desc);
create index if not exists community_packs_created_idx
    on public.community_packs (created_at desc);

-- ---------------------------------------------------------------------------
-- 2. community_pack_reports — where user reports land
-- ---------------------------------------------------------------------------
create table if not exists public.community_pack_reports (
    id          bigint generated always as identity primary key,
    pack_id     text        not null,
    reason      text        not null check (length(trim(reason)) between 3 and 500),
    reporter    text        check (length(coalesce(reporter, '')) <= 40),
    created_at  timestamptz not null default now(),
    handled     boolean     not null default false
);

alter table public.community_pack_reports enable row level security;

drop policy if exists "reports_insert" on public.community_pack_reports;
drop policy if exists "reports_select" on public.community_pack_reports;

-- Write only. Nobody can read the report list with the public key.
create policy "reports_insert"
    on public.community_pack_reports
    for insert
    to anon, authenticated
    with check (true);

-- ---------------------------------------------------------------------------
-- 3. Moderation checklist (run by a human, on a schedule)
-- ---------------------------------------------------------------------------
-- select id, name, author, created_at, sites
-- from public.community_packs
-- where created_at > now() - interval '7 days'
-- order by created_at desc;
--
-- Reject a pack when it:
--   * links to an unlicensed film / series / anime / live sport source
--     (the app already blocks the known domains, see PackSafety.BLOCKED_DOMAINS,
--      but new mirrors appear constantly);
--   * impersonates another brand or author;
--   * contains adult content, malware, phishing or shortened/redirect links;
--   * is a duplicate of an existing pack (same id or same site set).
--
-- To remove one:
--   delete from public.community_packs where id = '<pack id>';
