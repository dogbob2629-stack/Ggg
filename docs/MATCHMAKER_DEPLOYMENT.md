# Deploying the trusted LiteStrike matchmaker

This worker pairs authenticated queue tickets. It is a server-only component: the Supabase service-role key is read from the Edge Function environment and is never shipped in Lite or Full APKs.

## Prerequisites

1. Deploy one Supabase project for both clients.
2. Apply migrations in order: `001_shared_accounts.sql`, `002_username_accounts.sql`, `003_matchmaking_queue.sql`, then `004_matchmaking_match_claim.sql`.
3. Deploy the username-auth function and configure the Android build variables as described in the main README.

## Deploy the worker

Link the Supabase CLI to the project and deploy the function:

```sh
supabase link --project-ref YOUR_PROJECT_REF
supabase functions deploy matchmaker
```

Create a strong private secret and configure it for the Edge Function:

```sh
MATCHMAKER_SECRET="$(openssl rand -hex 32)"
supabase secrets set MATCHMAKER_CRON_SECRET="$MATCHMAKER_SECRET"
```

Supabase supplies `SUPABASE_URL` and `SUPABASE_SERVICE_ROLE_KEY` to the Edge Function runtime. Do not place the service-role key in Android, source control, or GitHub Actions build variables.

## Schedule it

The worker is intentionally not open to ordinary user JWTs. It requires the exact bearer secret configured above. Invoke it on a schedule (for example, once per minute using Supabase Cron, or more frequently using a trusted external scheduler):

```sh
curl -X POST "https://YOUR_PROJECT_REF.supabase.co/functions/v1/matchmaker" \
  -H "Authorization: Bearer $MATCHMAKER_SECRET" \
  -H "Content-Type: application/json" \
  -d '{}'
```

For Supabase Cron, enable the `pg_cron` and `pg_net` extensions. Store the project URL and the same matchmaker secret in Supabase Vault, then schedule a request:

```sql
select vault.create_secret(
  'https://YOUR_PROJECT_REF.supabase.co',
  'litestrike_project_url'
);

-- Paste the value of MATCHMAKER_SECRET from the shell step above.
select vault.create_secret(
  'PASTE_MATCHMAKER_SECRET_HERE',
  'litestrike_matchmaker_secret'
);

select cron.schedule(
  'litestrike-matchmaker',
  '* * * * *',
  $job$
    select net.http_post(
      url := (
        select decrypted_secret
        from vault.decrypted_secrets
        where name = 'litestrike_project_url'
      ) || '/functions/v1/matchmaker',
      headers := jsonb_build_object(
        'Content-Type', 'application/json',
        'Authorization', 'Bearer ' || (
          select decrypted_secret
          from vault.decrypted_secrets
          where name = 'litestrike_matchmaker_secret'
        )
      ),
      body := '{}'::jsonb
    );
  $job$
);
```

Run the Vault statements only once; if a secret name already exists, update that secret in Vault instead of creating a duplicate. The schedule above checks once per minute. A trusted external scheduler can call the same endpoint more frequently if lower queue latency is needed.

## Worker behavior and limits

- Checks casual and ranked queues for team sizes 1v1 through 5v5.
- Calls only the service-role-protected `claim_matchmaking_match` RPC.
- Uses the database's row-locking transaction to avoid assigning the same ticket twice.
- Creates at most 10 matches per invocation so a backlog cannot keep one invocation running indefinitely.
- Returns match IDs and team sizes, not player access tokens or user IDs.
- Returns an error if a queue claim RPC fails; inspect Edge Function logs before retrying.

## What this does not deploy

This worker creates match records and marks queue tickets as matched. It does not provide a room WebSocket, authoritative gameplay simulation, reconnect handling, anti-cheat, or result/rating validation. The Android lobby therefore reports when a match is found but correctly states that entering the actual game room is not implemented yet.
