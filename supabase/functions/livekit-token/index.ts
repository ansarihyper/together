// MZS Phase 7: Supabase Edge Function — LiveKit Access Token Minting
// Secrets required (set via `supabase secrets set`):
//   LIVEKIT_API_KEY
//   LIVEKIT_API_SECRET
//   LIVEKIT_URL
//
// Never place LIVEKIT_API_SECRET in the Android app or commit it to Git.

import { createClient } from "npm:@supabase/supabase-js@2";
import { AccessToken } from "npm:livekit-server-sdk@2";

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
};

const UUID_REGEX = /^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$/;

function jsonResponse(body: Record<string, unknown>, status: number): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { ...corsHeaders, "Content-Type": "application/json" },
  });
}

Deno.serve(async (req: Request) => {
  if (req.method === "OPTIONS") {
    return new Response("ok", { headers: corsHeaders });
  }

  if (req.method !== "POST") {
    return jsonResponse({ error: "Method not allowed" }, 405);
  }

  try {
    const authHeader = req.headers.get("Authorization");
    if (!authHeader || !authHeader.startsWith("Bearer ")) {
      return jsonResponse({ error: "Missing or invalid Authorization header" }, 401);
    }

    const supabaseUrl = Deno.env.get("SUPABASE_URL");
    const supabaseAnonKey = Deno.env.get("SUPABASE_ANON_KEY");
    const livekitApiKey = Deno.env.get("LIVEKIT_API_KEY");
    const livekitApiSecret = Deno.env.get("LIVEKIT_API_SECRET");
    const livekitUrl = Deno.env.get("LIVEKIT_URL");

    if (!supabaseUrl || !supabaseAnonKey) {
      return jsonResponse({ error: "Supabase environment is not configured" }, 500);
    }
    if (!livekitApiKey || !livekitApiSecret || !livekitUrl) {
      return jsonResponse(
        { error: "LiveKit secrets are not configured on this Edge Function" },
        500,
      );
    }

    // Create a caller-scoped client so RLS verifies the user JWT and room membership.
    const supabase = createClient(supabaseUrl, supabaseAnonKey, {
      global: { headers: { Authorization: authHeader } },
      auth: { persistSession: false, autoRefreshToken: false },
    });

    const jwt = authHeader.replace(/^Bearer\s+/i, "").trim();
    const { data: userData, error: userError } = await supabase.auth.getUser(jwt);
    if (userError || !userData?.user) {
      return jsonResponse({ error: "Unauthorized: invalid session token" }, 401);
    }
    const user = userData.user;

    const payload = await req.json().catch(() => ({}));
    const roomId = typeof payload?.roomId === "string" ? payload.roomId.trim() : "";
    if (!UUID_REGEX.test(roomId)) {
      return jsonResponse({ error: "Invalid or missing roomId" }, 400);
    }

    // Verify caller belongs to this room (either owner_id or partner_id).
    const { data: room, error: roomError } = await supabase
      .from("rooms")
      .select("id, owner_id, partner_id")
      .eq("id", roomId)
      .maybeSingle();

    if (roomError) {
      return jsonResponse({ error: "Failed checking room membership" }, 500);
    }
    if (!room || (room.owner_id !== user.id && room.partner_id !== user.id)) {
      return jsonResponse({ error: "Forbidden: not a member of this room" }, 403);
    }

    // Fetch display name for nicer participant labeling.
    const { data: profile } = await supabase
      .from("profiles")
      .select("display_name")
      .eq("id", user.id)
      .maybeSingle();

    const displayName =
      typeof profile?.display_name === "string" && profile.display_name.trim().length > 0
        ? profile.display_name.trim()
        : "MZS Member";

    const accessToken = new AccessToken(livekitApiKey, livekitApiSecret, {
      identity: user.id,
      name: displayName,
      ttl: "2h",
    });
    accessToken.addGrant({
      roomJoin: true,
      room: roomId,
      canPublish: true,
      canSubscribe: true,
      canPublishData: true,
    });

    const token = await accessToken.toJwt();

    return jsonResponse(
      {
        token,
        url: livekitUrl,
        roomName: roomId,
      },
      200,
    );
  } catch (err) {
    const message = err instanceof Error ? err.message : "Unexpected server error";
    return jsonResponse({ error: message }, 500);
  }
});
