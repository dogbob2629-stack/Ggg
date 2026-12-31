-- Username-only sign-in shared by Lite and Full.
-- Apply after 001_shared_accounts.sql.
alter table public.player_profiles add column if not exists username text;
update public.player_profiles
set username = 'player_' || substr(replace(user_id::text, '-', ''), 1, 12)
where username is null or btrim(username) = '';
alter table public.player_profiles alter column username set not null;
alter table public.player_profiles drop constraint if exists player_profiles_username_format;
alter table public.player_profiles add constraint player_profiles_username_format
    check (username ~ '^[a-z0-9_]{3,20}$');
create unique index if not exists player_profiles_username_lower_idx
    on public.player_profiles (lower(username));

create or replace function public.create_litestrike_profile()
returns trigger language plpgsql security definer set search_path = ''
as $$
declare chosen_username text; chosen_name text;
begin
    chosen_username := lower(coalesce(
        nullif(trim(new.raw_user_meta_data ->> 'username'), ''),
        'player_' || substr(replace(new.id::text, '-', ''), 1, 12)
    ));
    if chosen_username !~ '^[a-z0-9_]{3,20}$' then
        chosen_username := 'player_' || substr(replace(new.id::text, '-', ''), 1, 12);
    end if;
    chosen_name := left(coalesce(nullif(trim(new.raw_user_meta_data ->> 'display_name'), ''),
        chosen_username), 20);
    insert into public.player_profiles (user_id, username, display_name)
    values (new.id, chosen_username, chosen_name)
    on conflict (user_id) do update set username = excluded.username;
    return new;
end;
$$;
revoke all on function public.create_litestrike_profile() from public;
