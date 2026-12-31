-- Atomic server-side pairing for the shared Lite/Full queue.
-- Apply after 003_matchmaking_queue.sql. Only a trusted service-role worker may call the claim RPC.

create table if not exists public.matchmaking_matches (
    id uuid primary key default gen_random_uuid(),
    mode text not null check (mode in ('casual', 'ranked')),
    team_size integer not null check (team_size between 1 and 5),
    status text not null default 'created'
        check (status in ('created', 'in_progress', 'completed', 'cancelled')),
    created_at timestamptz not null default now()
);

alter table public.matchmaking_queue_tickets
    add column if not exists team_number integer
    check (team_number is null or team_number in (1, 2));

alter table public.matchmaking_matches enable row level security;
revoke all on public.matchmaking_matches from public, anon, authenticated;
revoke all on public.matchmaking_queue_tickets from public, anon, authenticated;

-- One call creates one complete 1v1..5v5 match or changes nothing.
-- SKIP LOCKED lets multiple trusted workers poll concurrently without double-claiming.
create or replace function public.claim_matchmaking_match(
    p_mode text,
    p_team_size integer
)
returns jsonb
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_needed integer;
    v_ticket_ids uuid[];
    v_match_id uuid;
    v_players jsonb;
begin
    if coalesce(auth.role(), '') <> 'service_role' then
        raise exception using errcode = '42501', message = 'Trusted matchmaking worker required.';
    end if;
    if p_mode is null or p_mode not in ('casual', 'ranked') then
        raise exception using errcode = '22023', message = 'Unsupported queue mode.';
    end if;
    if p_team_size is null or p_team_size < 1 or p_team_size > 5 then
        raise exception using errcode = '22023', message = 'Team size must be from 1 to 5.';
    end if;

    v_needed := p_team_size * 2;

    select pg_catalog.array_agg(candidate.id)
    into v_ticket_ids
    from (
        select q.id
        from public.matchmaking_queue_tickets q
        where q.mode = p_mode and q.team_size = p_team_size and q.status = 'waiting'
        order by q.created_at, q.id
        for update skip locked
        limit v_needed
    ) candidate;

    if coalesce(pg_catalog.cardinality(v_ticket_ids), 0) < v_needed then
        return pg_catalog.jsonb_build_object(
            'status', 'waiting_for_players',
            'required_players', v_needed,
            'available_players', coalesce(pg_catalog.cardinality(v_ticket_ids), 0)
        );
    end if;

    insert into public.matchmaking_matches (mode, team_size)
    values (p_mode, p_team_size)
    returning id into v_match_id;

    with chosen as (
        select q.id,
               pg_catalog.row_number() over (order by q.created_at, q.id) as position
        from public.matchmaking_queue_tickets q
        where q.id = any(v_ticket_ids)
    )
    update public.matchmaking_queue_tickets q
    set status = 'matched',
        match_id = v_match_id,
        team_number = case when chosen.position <= p_team_size then 1 else 2 end,
        updated_at = pg_catalog.now()
    from chosen
    where q.id = chosen.id;

    select pg_catalog.jsonb_agg(
        pg_catalog.jsonb_build_object(
            'ticket_id', q.id,
            'user_id', q.user_id,
            'team', q.team_number
        ) order by q.team_number, q.created_at, q.id
    )
    into v_players
    from public.matchmaking_queue_tickets q
    where q.match_id = v_match_id;

    return pg_catalog.jsonb_build_object(
        'status', 'match_created',
        'match_id', v_match_id,
        'mode', p_mode,
        'team_size', p_team_size,
        'players', coalesce(v_players, '[]'::jsonb)
    );
end;
$$;

revoke all on function public.claim_matchmaking_match(text, integer) from public, anon, authenticated;
grant execute on function public.claim_matchmaking_match(text, integer) to service_role;
