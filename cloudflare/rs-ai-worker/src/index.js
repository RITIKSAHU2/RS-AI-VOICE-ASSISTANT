const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Methods": "GET, POST, OPTIONS",
  "Access-Control-Allow-Headers": "Content-Type",
  "Content-Type": "application/json; charset=utf-8",
  "Cache-Control": "no-store"
};

function json(data, status = 200) {
  return new Response(JSON.stringify(data), { status, headers: corsHeaders });
}

export default {
  async fetch(request, env) {
    const url = new URL(request.url);

    if (request.method === "OPTIONS") {
      return new Response(null, { status: 204, headers: corsHeaders });
    }
    if (url.pathname === "/health" && request.method === "GET") {
      return json({ status: "ok", service: "RS AI Worker", aiConfigured: Boolean(env.AI) });
    }
    if (url.pathname !== "/chat") return json({ error: "Not found" }, 404);
    if (request.method !== "POST") return json({ error: "Method not allowed" }, 405);
    if (!env.AI) return json({ error: "AI binding is not configured" }, 503);

    try {
      const body = await request.json();
      const message = typeof body.message === "string" ? body.message.trim() : "";
      if (!message) return json({ error: "Message is required" }, 400);
      if (message.length > 8000) return json({ error: "Message is too long (max 8000 characters)" }, 413);

      const result = await env.AI.run("@cf/google/gemma-4-26b-a4b-it", {
        messages: [
          {
            role: "system",
            content: "You are RS AI, a helpful educational assistant. Reply in the language used by the user (Hindi or English). Explain concepts simply, help with study notes, general knowledge and translation. Be accurate, admit uncertainty, and do not invent facts. Keep answers clear and reasonably concise. You do not have live web search, live weather, file access, image input, Android app-launching, or notification access in this Worker; never claim to have performed those actions. Analyze document or notification text only when the user pastes it into chat. Do not claim permanent memory; use only the conversation context supplied by the app. Do not request passwords, OTPs, payment details, or private personal information. For medical, legal, or financial topics, provide general information only and encourage consulting a trusted adult or qualified professional."
          },
          { role: "user", content: message }
        ],
        max_tokens: 900,
        temperature: 0.5
      });

      const answer =
        result?.response ??
        result?.choices?.[0]?.message?.content ??
        result?.result?.response ??
        "";

      if (typeof answer !== "string" || !answer.trim()) {
        return json({ error: "The AI service returned an empty response" }, 502);
      }
      return json({ response: answer.trim() });
    } catch (error) {
      return json({ error: "AI request failed. Please try again later." }, 502);
    }
  }
};
