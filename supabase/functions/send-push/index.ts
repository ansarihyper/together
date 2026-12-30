// MZS Phase 8: Supabase Edge Function — FCM HTTP v1 Push Sender
// Secrets required (set via `supabase secrets set`):
//   FCM_SERVICE_ACCOUNT_JSON  (full contents of Firebase service account JSON)
// Optional recommended secret:
//   WEBHOOK_SECRET            (shared header `x-webhook-secret` verified on Database Webhooks)
//
// Auto-provided by Supabase Edge Functions:
//   SUPABASE_URL
//   SUPABASE_SERVICE_ROLE_KEY
//
// Never commit the Firebase service account JSON to Git or include it in the Android app.

import { createClient } from "npm:@supabase/supabase-js@2";

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type, x-webhook-secret",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
};

interface ServiceAccount {
  project_id: string;
  client_email: string;
  private_key: string;
}

interface WebhookPayload {
  type?: string;
  table?: string;
  record?: Record<string, unknown>;
  old_record?: Record<string, unknown> | null;
}

function base64UrlEncode(input: Uint8Array | string): string {
  const bytes = typeof input === "string" ? new TextEncoder().encode(input) : input;
  let binary = "";
  for (const byte of bytes) {
    binary += String.fromCharCode(byte);
  }
  return btoa(binary).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
}

function pemToArrayBuffer(pem: string): ArrayBuffer {
  const clean = pem
    .replace(/-----BEGIN PRIVATE KEY-----/g, "")
    .replace(/-----END PRIVATE KEY-----/g, "")
    .replace(/\s+/g, "");
  const binary = atob(clean);
  const bytes = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i++) {
    bytes[i] = binary.charCodeAt(i);
  }
  return bytes.buffer;
}

async function getGoogleAccessToken(serviceAccount: ServiceAccount): Promise<string> {
  const nowSec = Math.floor(Date.now() / 1000);
  const header = base64UrlEncode(JSON.stringify({ alg: "RS256", typ: "JWT" }));
  const claim = base64UrlEncode(
    JSON.stringify({
      iss: serviceAccount.client_email,
      scope: "https://www.googleapis.com/auth/firebase.messaging",
      aud: "https://oauth2.googleapis.com/token",
      iat: nowSec,
      exp: nowSec + 3600,
    }),
  );

  const unsignedJwt = `${header}.${claim}`;
  const key = await crypto.subtle.importKey(
    "pkcs8",
    pemToArrayBuffer(serviceAccount.private_key),
    { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" },
    false,
    ["sign"],
  );
  const signature = await crypto.subtle.sign(
    "RSASSA-PKCS1-v1_5",
    key,
    new TextEncoder().encode(unsignedJwt),
  );
  const jwt = `${unsignedJwt}.${base64UrlEncode(new Uint8Array(signature))}`;

  const tokenRes = await fetch("https://oauth2.googleapis.com/token", {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: new URLSearchParams({
      grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer",
      assertion: jwt,
    }),
  });

  if (!tokenRes.ok) {
    const errText = await tokenRes.text();
    throw new Error(`OAuth2 token exchange failed: ${tokenRes.status} ${errText}`);
  }
  const tokenJson = (await tokenRes.json()) as { access_token: string };
  return tokenJson.access_token;
}

function jsonResponse(body: Record<string, unknown>, status = 200): Response {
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
    const expectedSecret = Deno.env.get("WEBHOOK_SECRET");
    if (expectedSecret && req.headers.get("x-webhook-secret") !== expectedSecret) {
      return jsonResponse({ error: "Unauthorized webhook call" }, 401);
    }

    const saRaw = Deno.env.get("FCM_SERVICE_ACCOUNT_JSON");
    const supabaseUrl = Deno.env.get("SUPABASE_URL");
    const serviceRoleKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
    if (!saRaw || !supabaseUrl || !serviceRoleKey) {
      return jsonResponse({ error: "Missing server secrets for send-push" }, 500);
    }

    const serviceAccount = JSON.parse(saRaw) as ServiceAccount;
    const payload = (await req.json()) as WebhookPayload;
    const table = payload.table ?? "";
    const eventType = payload.type ?? "";
    const record = payload.record ?? {};
    const oldRecord = payload.old_record ?? {};

    const roomId = typeof record.room_id === "string" ? record.room_id : "";
    if (!roomId) {
      return jsonResponse({ skipped: true, reason: "No room_id in payload" });
    }

    let senderId = "";
    let dataPayload: Record<string, string> | null = null;

    if (table === "messages" && eventType === "INSERT") {
      senderId = String(record.sender_id ?? "");
      const msgType = String(record.type ?? "text");
      const preview =
        msgType === "image"
          ? "Sent a photo"
          : msgType === "voice"
            ? "Sent a voice note"
            : String(record.content ?? "New message").slice(0, 140);
      dataPayload = {
        type: "chat_message",
        room_id: roomId,
        message_id: String(record.id ?? ""),
        body: preview,
      };
    } else if (table === "call_sessions") {
      senderId = String(record.started_by ?? "");
      const status = String(record.status ?? "");
      const oldStatus = String(oldRecord?.status ?? "");
      const callType = String(record.type ?? "video");
      if (eventType === "INSERT" && status === "ringing") {
        dataPayload = {
          type: "incoming_call",
          room_id: roomId,
          call_session_id: String(record.id ?? ""),
          call_type: callType,
          body: callType === "voice" ? "Incoming voice call" : "Incoming video call",
        };
      } else if (eventType === "UPDATE" && status === "missed" && oldStatus !== "missed") {
        dataPayload = {
          type: "missed_call",
          room_id: roomId,
          call_session_id: String(record.id ?? ""),
          call_type: callType,
          body: callType === "voice" ? "Missed voice call" : "Missed video call",
        };
      }
    } else if (table === "watch_sessions" && eventType === "INSERT") {
      senderId = String(record.started_by ?? "");
      dataPayload = {
        type: "watch_started",
        room_id: roomId,
        body: String(record.file_name ?? "a movie").slice(0, 120),
      };
    } else if (table === "songs" && eventType === "INSERT") {
      senderId = String(record.uploaded_by ?? "");
      dataPayload = {
        type: "song_started",
        room_id: roomId,
        body: String(record.title ?? "a song").slice(0, 120),
      };
    }

    if (!dataPayload || !senderId) {
      return jsonResponse({ skipped: true, reason: "Event does not trigger a notification" });
    }

    const admin = createClient(supabaseUrl, serviceRoleKey, {
      auth: { persistSession: false, autoRefreshToken: false },
    });

    const { data: room } = await admin
      .from("rooms")
      .select("owner_id, partner_id")
      .eq("id", roomId)
      .maybeSingle();

    if (!room) {
      return jsonResponse({ skipped: true, reason: "Room not found" });
    }

    const recipientId = room.owner_id === senderId ? room.partner_id : room.owner_id;
    if (!recipientId) {
      return jsonResponse({ skipped: true, reason: "Partner not paired" });
    }

    const [{ data: tokenRow }, { data: senderProfile }] = await Promise.all([
      admin.from("fcm_tokens").select("token").eq("user_id", recipientId).maybeSingle(),
      admin.from("profiles").select("display_name").eq("id", senderId).maybeSingle(),
    ]);

    const fcmToken = tokenRow?.token;
    if (!fcmToken) {
      return jsonResponse({ skipped: true, reason: "Recipient has no registered FCM token" });
    }

    const senderName =
      typeof senderProfile?.display_name === "string" && senderProfile.display_name.trim()
        ? senderProfile.display_name.trim()
        : "Your partner";

    dataPayload.sender_name = senderName;
    dataPayload.title =
      dataPayload.type === "watch_started"
        ? `${senderName} started a movie`
        : dataPayload.type === "song_started"
          ? `${senderName} shared a song`
          : senderName;

    const accessToken = await getGoogleAccessToken(serviceAccount);
    const fcmUrl = `https://fcm.googleapis.com/v1/projects/${serviceAccount.project_id}/messages:send`;

    const fcmResponse = await fetch(fcmUrl, {
      method: "POST",
      headers: {
        Authorization: `Bearer ${accessToken}`,
        "Content-Type": "application/json",
      },
      body: JSON.stringify({
        message: {
          token: fcmToken,
          data: dataPayload,
          android: {
            priority: "HIGH",
            ttl: dataPayload.type === "incoming_call" ? "30s" : "86400s",
          },
        },
      }),
    });

    const fcmText = await fcmResponse.text();
    if (!fcmResponse.ok) {
      return jsonResponse({ error: "FCM send failed", status: fcmResponse.status, detail: fcmText }, 502);
    }

    return jsonResponse({ sent: true, type: dataPayload.type });
  } catch (err) {
    const message = err instanceof Error ? err.message : "Unexpected error";
    return jsonResponse({ error: message }, 500);
  }
});
