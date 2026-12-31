const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, apikey, content-type, x-client-info",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
};
const jsonHeaders = { ...corsHeaders, "Content-Type": "application/json" };
function response(status: number, body: Record<string, unknown>) {
  return new Response(JSON.stringify(body), { status, headers: jsonHeaders });
}
function normalizedUsername(value: unknown): string | null {
  if (typeof value !== "string") return null;
  const username = value.trim().toLowerCase();
  return /^[a-z0-9_]{3,20}$/.test(username) ? username : null;
}
Deno.serve(async (request: Request) => {
  if (request.method === "OPTIONS") return new Response("ok", { headers: corsHeaders });
  if (request.method !== "POST") return response(405, { error: "Метод не поддерживается." });
  let payload: { action?: unknown; username?: unknown; password?: unknown };
  try { payload = await request.json(); }
  catch { return response(400, { error: "Некорректный запрос." }); }
  const username = normalizedUsername(payload.username);
  const password = typeof payload.password === "string" ? payload.password : "";
  const action = payload.action;
  if (!username) return response(400, { error: "Имя: 3–20 символов, латинские буквы, цифры и _." });
  if (password.length < 8 || password.length > 128)
    return response(400, { error: "Пароль должен содержать от 8 до 128 символов." });
  if (action !== "register" && action !== "login")
    return response(400, { error: "Неизвестное действие." });

  const projectUrl = Deno.env.get("SUPABASE_URL");
  const anonKey = Deno.env.get("SUPABASE_ANON_KEY");
  const serviceKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
  if (!projectUrl || !anonKey || !serviceKey)
    return response(503, { error: "Сервер аккаунтов не настроен." });

  // Internal alias is not displayed to players and never receives email.
  const internalEmail = username + "@accounts.litestrike.invalid";
  if (action === "register") {
    const created = await fetch(projectUrl + "/auth/v1/admin/users", {
      method: "POST",
      headers: { "apikey": serviceKey, "Authorization": "Bearer " + serviceKey, "Content-Type": "application/json" },
      body: JSON.stringify({
        email: internalEmail, password, email_confirm: true,
        user_metadata: { username, display_name: username },
      }),
    });
    if (!created.ok)
      return response(409, { error: "Не удалось создать аккаунт. Возможно, имя уже занято." });
  }

  const loggedIn = await fetch(projectUrl + "/auth/v1/token?grant_type=password", {
    method: "POST",
    headers: { "apikey": anonKey, "Content-Type": "application/json" },
    body: JSON.stringify({ email: internalEmail, password }),
  });
  if (!loggedIn.ok) return response(401, {
    error: action === "login" ? "Неверное имя пользователя или пароль."
      : "Аккаунт создан, но вход не удался. Попробуй войти ещё раз.",
  });
  return response(200, await loggedIn.json());
});
