-- LiteStrike shared player profiles.
-- Run once in the SQL Editor of the ONE Supabase project used by both clients.

create table if not exists public.player_profiles (
    user_id uuid primary key references auth.users(id) on delete cascade,
    display_name text not null default 'Player',
    rating integer not null default 1000,
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now(),
    constraint player_profiles_display_name_length check (char_length(display_name) between 2 and 20),
    constraint player_profiles_rating_range check (rating between 0 and 100000)
);

create index if not exists player_profiles_rating_idx
    on public.player_profiles (rating desc, created_at asc);
alter table public.player_profiles enable row level security;
grant select on public.player_profiles to authenticated;
grant update (display_name) on public.player_profiles to authenticated;

drop policy if exists "authenticated can view leaderboard profiles" on public.player_profiles;
create policy "authenticated can view leaderboard profiles"
    on public.player_profiles for select to authenticated using (true);

drop policy if exists "players can update their own display name" on public.player_profiles;
create policy "players can update their own display name"
    on public.player_profiles for update to authenticated
    using ((select auth.uid()) = user_id)
    with check ((select auth.uid()) = user_id);

create or replace function public.create_litestrike_profile()
returns trigger language plpgsql security definer set search_path = ''
as $$
declare chosen_name text;
begin
    chosen_name := coalesce(nullif(trim(new.raw_user_meta_data ->> 'display_name'), ''), 'Player');
    insert into public.player_profiles (user_id, display_name)
    values (new.id, left(chosen_name, 20))
    on conflict (user_id) do nothing;
    return new;
end;
$$;

drop trigger if exists on_litestrike_user_created on auth.users;
create trigger on_litestrike_user_created after insert on auth.users
    for each row execute procedure public.create_litestrike_profile();
revoke all on function public.create_litestrike_profile() from public;
