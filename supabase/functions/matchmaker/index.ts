const jsonHeaders = { "Content-Type": "application/json" };
const MODES = ["casual", "ranked"] as const;
const TEAM_SIZES = [1, 2, 3, 4, 5] as const;
const MAX_MATCHES_PER_RUN = 10;

type MatchClaim = {
  status?: string;
  match_id?: string;
  mode?: string;
  team_size?: number;
};

function jsonResponse(status: number, body: Record<string, unknown>) {
  return new Response(JSON.stringify(body), { status, headers: jsonHeaders });
}

function constantTimeEqual(left: string, right: string): boolean {
  const encoder = new TextEncoder();
  const a = encoder.encode(left);
  const b = encoder.encode(right);
  let difference = a.length ^ b.length;
  const length = Math.max(a.length, b.length);
  for (let index = 0; index < length; index++) {
    difference |= (a[index] ?? 0) ^ (b[index] ?? 0);
  }
  return difference === 0;
}

async function claimOne(
  projectUrl: string,
  serviceKey: string,
  mode: string,
  teamSize: number,
): Promise<MatchClaim> {
  const response = await fetch(
    projectUrl.replace(/\/+$/, "") + "/rest/v1/rpc/claim_matchmaking_match",
    {
      method: "POST",
      headers: {
        "apikey": serviceKey,
        "Authorization": "Bearer " + serviceKey,
        "Content-Type": "application/json",
        "Accept": "application/json",
      },
      body: JSON.stringify({ p_mode: mode, p_team_size: teamSize }),
    },
  );

  if (!response.ok) {
    // Do not return upstream response bodies: they may contain implementation details.
    throw new Error("Queue claim RPC failed with HTTP " + response.status + ".");
  }
  return await response.json() as MatchClaim;
}

Deno.serve(async (request: Request) => {
  if (request.method !== "POST") {
    return jsonResponse(405, { error: "POST required." });
  }

  const expectedSecret = Deno.env.get("MATCHMAKER_CRON_SECRET");
  const authorization = request.headers.get("authorization") ?? "";
  if (!expectedSecret) {
    return jsonResponse(503, { error: "Matchmaker secret is not configured." });
  }
  if (!constantTimeEqual(authorization, "Bearer " + expectedSecret)) {
    return jsonResponse(401, { error: "Unauthorized." });
  }

  const projectUrl = Deno.env.get("SUPABASE_URL");
  const serviceKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
  if (!projectUrl || !serviceKey) {
    return jsonResponse(503, { error: "Server database credentials are not configured." });
  }

  const created: Array<{ match_id: string; mode: string; team_size: number }> = [];
  try {
    // Continue scanning while each pass creates matches. This drains a short backlog
    // without allowing one invocation to run indefinitely.
    while (created.length < MAX_MATCHES_PER_RUN) {
      let createdThisPass = false;
      for (const mode of MODES) {
        for (const teamSize of TEAM_SIZES) {
          if (created.length >= MAX_MATCHES_PER_RUN) break;
          const claim = await claimOne(projectUrl, serviceKey, mode, teamSize);
          if (claim.status === "match_created") {
            if (typeof claim.match_id !== "string" || !claim.match_id) {
              throw new Error("Match claim response did not include a match ID.");
            }
            created.push({ match_id: claim.match_id, mode, team_size: teamSize });
            createdThisPass = true;
          } else if (claim.status !== "waiting_for_players") {
            throw new Error("Match claim RPC returned an unsupported status.");
          }
        }
        if (created.length >= MAX_MATCHES_PER_RUN) break;
      }
      if (!createdThisPass) break;
    }
  } catch (error) {
    const message = error instanceof Error ? error.message : "Unknown worker error.";
    return jsonResponse(502, {
      error: "Matchmaking worker could not finish this pass.",
      detail: message,
      matches_created: created.length,
    });
  }

  return jsonResponse(200, {
    status: "ok",
    matches_created: created.length,
    matches: created,
    max_matches_per_run: MAX_MATCHES_PER_RUN,
  });
});
