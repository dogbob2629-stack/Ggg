-- Shared, edition-neutral matchmaking queue foundation.
-- Apply after 001_shared_accounts.sql and 002_username_accounts.sql.
-- This migration stores authenticated queue tickets only. It does not create rooms
-- or claim that matchmaking is live; a trusted server worker must later assemble matches.

create table if not exists public.matchmaking_queue_tickets (
    id uuid primary key default gen_random_uuid(),
    user_id uuid not null references auth.users(id) on delete cascade,
    mode text not null,
    team_size integer not null,
    request_id text not null,
    status text not null default 'waiting',
    match_id uuid,
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now(),
    constraint matchmaking_queue_mode check (mode in ('casual', 'ranked')),
    constraint matchmaking_queue_team_size check (team_size between 1 and 5),
    constraint matchmaking_queue_request_id check (request_id ~ '^[A-Za-z0-9_-]{1,64}$'),
    constraint matchmaking_queue_status check (status in ('waiting', 'matched', 'cancelled'))
);

create unique index if not exists matchmaking_queue_request_once
    on public.matchmaking_queue_tickets (user_id, request_id);
create unique index if not exists matchmaking_queue_one_waiting_per_user
    on public.matchmaking_queue_tickets (user_id)
    where status = 'waiting';
create index if not exists matchmaking_queue_waiting_lookup
    on public.matchmaking_queue_tickets (mode, team_size, created_at)
    where status = 'waiting';

alter table public.matchmaking_queue_tickets enable row level security;
revoke all on public.matchmaking_queue_tickets from anon, authenticated;

-- The client cannot choose a user_id. Identity always comes from auth.uid().
-- Repeated request IDs are idempotent; a player cannot silently enter two queues.
create or replace function public.join_matchmaking_queue(
    p_mode text,
    p_team_size integer,
    p_request_id text
)
returns jsonb
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_user uuid := auth.uid();
    v_ticket public.matchmaking_queue_tickets%rowtype;
begin
    if v_user is null then
        raise exception using errcode = '28000', message = 'Authentication required.';
    end if;
    if p_mode is null or p_mode not in ('casual', 'ranked') then
        raise exception using errcode = '22023', message = 'Unsupported queue mode.';
    end if;
    if p_team_size is null or p_team_size < 1 or p_team_size > 5 then
        raise exception using errcode = '22023', message = 'Team size must be from 1 to 5.';
    end if;
    if p_request_id is null or p_request_id !~ '^[A-Za-z0-9_-]{1,64}$' then
        raise exception using errcode = '22023', message = 'Invalid request identifier.';
    end if;

    perform pg_catalog.pg_advisory_xact_lock(
        pg_catalog.hashtextextended(v_user::text, 0)
    );

    select * into v_ticket
    from public.matchmaking_queue_tickets
    where user_id = v_user and request_id = p_request_id;

    if found then
        if v_ticket.mode <> p_mode or v_ticket.team_size <> p_team_size then
            raise exception using errcode = '22023', message = 'Request identifier was already used with different queue settings.';
        end if;
        return pg_catalog.jsonb_build_object(
            'ticket_id', v_ticket.id,
            'status', v_ticket.status,
            'mode', v_ticket.mode,
            'team_size', v_ticket.team_size,
            'created_at', v_ticket.created_at
        );
    end if;

    select * into v_ticket
    from public.matchmaking_queue_tickets
    where user_id = v_user and status = 'waiting'
    order by created_at desc
    limit 1;

    if found then
        if v_ticket.mode <> p_mode or v_ticket.team_size <> p_team_size then
            raise exception using errcode = '55000', message = 'Cancel the current queue ticket before joining another queue.';
        end if;
        return pg_catalog.jsonb_build_object(
            'ticket_id', v_ticket.id,
            'status', v_ticket.status,
            'mode', v_ticket.mode,
            'team_size', v_ticket.team_size,
            'created_at', v_ticket.created_at
        );
    end if;

    insert into public.matchmaking_queue_tickets (user_id, mode, team_size, request_id)
    values (v_user, p_mode, p_team_size, p_request_id)
    returning * into v_ticket;

    return pg_catalog.jsonb_build_object(
        'ticket_id', v_ticket.id,
        'status', v_ticket.status,
        'mode', v_ticket.mode,
        'team_size', v_ticket.team_size,
        'created_at', v_ticket.created_at
    );
end;
$$;

create or replace function public.get_matchmaking_queue_status()
returns jsonb
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_user uuid := auth.uid();
    v_ticket public.matchmaking_queue_tickets%rowtype;
begin
    if v_user is null then
        raise exception using errcode = '28000', message = 'Authentication required.';
    end if;

    select * into v_ticket
    from public.matchmaking_queue_tickets
    where user_id = v_user and status in ('waiting', 'matched')
    order by created_at desc
    limit 1;

    if not found then
        return pg_catalog.jsonb_build_object('status', 'not_queued');
    end if;

    return pg_catalog.jsonb_build_object(
        'ticket_id', v_ticket.id,
        'status', v_ticket.status,
        'mode', v_ticket.mode,
        'team_size', v_ticket.team_size,
        'match_id', v_ticket.match_id,
        'created_at', v_ticket.created_at
    );
end;
$$;

create or replace function public.cancel_matchmaking_queue()
returns jsonb
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_user uuid := auth.uid();
    v_ticket public.matchmaking_queue_tickets%rowtype;
begin
    if v_user is null then
        raise exception using errcode = '28000', message = 'Authentication required.';
    end if;

    perform pg_catalog.pg_advisory_xact_lock(
        pg_catalog.hashtextextended(v_user::text, 0)
    );

    update public.matchmaking_queue_tickets
    set status = 'cancelled', updated_at = pg_catalog.now()
    where user_id = v_user and status = 'waiting'
    returning * into v_ticket;

    if not found then
        return pg_catalog.jsonb_build_object('cancelled', false);
    end if;

    return pg_catalog.jsonb_build_object(
        'cancelled', true,
        'ticket_id', v_ticket.id,
        'status', v_ticket.status
    );
end;
$$;

revoke all on function public.join_matchmaking_queue(text, integer, text) from public, anon;
revoke all on function public.get_matchmaking_queue_status() from public, anon;
revoke all on function public.cancel_matchmaking_queue() from public, anon;
grant execute on function public.join_matchmaking_queue(text, integer, text) to authenticated;
grant execute on function public.get_matchmaking_queue_status() to authenticated;
grant execute on function public.cancel_matchmaking_queue() to authenticated;
