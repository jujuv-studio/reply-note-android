/**
 * 뭐라 답하지 — AI 프록시 (Cloudflare Workers 무료 티어용) · 12개국어 글로벌 버전
 *
 * ┌ API 키는 절대 앱·코드·저장소에 하드코딩하지 않습니다.
 * └ Cloudflare 시크릿으로만 보관:  wrangler secret put GEMINI_API_KEY
 *
 * 앱 엔드포인트 (앱의 GeminiReplyProvider.kt 와 1:1 계약)
 *   POST /analyze  { mode:"image"|"text", mimeType?, imageBase64?, text?, lang?, refinement? }
 *        → 200 { plain, soft, humor, reading, temperature, source:"ai" }
 *   POST /reply    { relation, situation, incomingText, lang? }
 *        → 200 { plain, soft, humor, source:"ai" }
 *
 * refinement (v2.5.1, 선택): 'AI 대화창'에서 보낸 수정 요청 1필드(예: "더 짧게 · 이번 주는 어렵다고 돌려 말해 줘").
 *   · 있으면 같은 캡처/원문으로 답장 3톤을 다시 씁니다. 프롬프트에 [사용자 수정 요청] 블록으로 넣습니다.
 *   · 하위 호환: 앱이 text 끝에 "\n\n[사용자 수정 요청]\n..." 보조 문구로 붙여 보내도 여기서 분리해 refinement 로 다룹니다.
 *   · 서버는 이 값도 저장·로그하지 않고 응답 직후 버립니다(cache-control: no-store).
 *
 * lang (선택): 12개국어 코드 중 하나 — ko(기본) · en · ja · zh-CN · zh-TW · vi · th · id · es · fr · de · pt
 *   · 값이 없거나 비면 ko (기존 한국어 앱과 호환)
 *   · 지원 목록 밖의 값(예: ru)은 en 으로 폴백
 *   · en-US·zh-tw·pt-BR 같은 로케일 태그도 해당 언어로 정규화
 *   · Gemini 프롬프트에 "모든 답장(plain/soft/humor)·reading(요약·추천 이유)을 이 언어로" 지시가 들어갑니다.
 *
 * 모델·재시도 정책
 *   · 기본 모델 env.GEMINI_MODEL || 'gemini-3.5-flash-lite'
 *   · 폴백 모델 env.GEMINI_FALLBACK_MODEL || 'gemini-3.1-flash-lite'
 *   · 업스트림 503 → 0.8~1.5초 백오프 1회 재시도 후 그래도 실패하면 폴백 모델로 전환(1회)
 *   · 업스트림 429 → 같은 모델 반복 재시도 금지. 곧바로 폴백 모델 1회 또는 오류 반환
 *   · 그 밖의 업스트림 오류 → 재시도 없이 오류 반환
 *
 * 원칙
 *  · 요청 본문(캡처 이미지·대화 문장)은 메모리에서만 처리하고 로그로 남기거나 저장하지 않습니다(휘발 처리).
 *  · Gemini 호출은 서버→서버(HTTPS)로만 하고, 응답 중 3톤(plain/soft/humor)이 비면 오류로 돌려줍니다.
 *  · 응답에는 CORS 헤더가 없습니다(Android 네이티브 앱 전용, 브라우저 공개용 아님).
 */

const GEMINI_BASE = 'https://generativelanguage.googleapis.com/v1beta/models';
export const DEFAULT_MODEL = 'gemini-3.5-flash-lite';
export const DEFAULT_FALLBACK_MODEL = 'gemini-3.1-flash-lite';
export const DEFAULT_LANG = 'ko';
export const FALLBACK_LANG = 'en';
export const SUPPORTED_LANGS = ['ko', 'en', 'ja', 'zh-CN', 'zh-TW', 'vi', 'th', 'id', 'es', 'fr', 'de', 'pt'];
const MAX_IMAGE_B64_CHARS = 8_000_000; // 대략 6MB 원본 이하 (앱은 1600px JPEG로 줄여 보냄)
const MAX_TEXT_CHARS = 4_000;
export const MAX_REFINEMENT_CHARS = 600; // v2.5.1 AI 대화창 수정 요청 상한 (앱은 300자 이하로 보냄)
const REFINEMENT_MARKER = '\n\n[사용자 수정 요청]\n'; // 하위 호환: 앱이 text 끝에 붙여 보내는 표식
// 503 재시도 백오프: 0.8~1.5초 (800~1499ms)
const BACKOFF_MIN_MS = 800;
const BACKOFF_MAX_MS = 1500;
// 같은 워커 인스턴스 안에서의 느슨한 속도 제한 (완전한 방어는 Cloudflare 대시보드 Rate limiting 규칙 권장)
const WINDOW_MS = 10 * 60 * 1000;
const MAX_REQS_PER_WINDOW = 30;
const hits = new Map();

// 모델이 출력을 써야 하는 언어 이름 (프롬프트용)
const LANG_NAMES = {
  ko: '한국어(Korean)',
  en: 'English',
  ja: '日本語(Japanese)',
  'zh-CN': '简体中文(Simplified Chinese)',
  'zh-TW': '繁體中文(Traditional Chinese)',
  vi: 'Tiếng Việt(Vietnamese)',
  th: 'ภาษาไทย(Thai)',
  id: 'Bahasa Indonesia',
  es: 'Español(Spanish)',
  fr: 'Français(French)',
  de: 'Deutsch(German)',
  pt: 'Português(Portuguese)'
};

// 이미지에서 글자를 읽을 수 없을 때 reading 에 넣을 문구(해당 언어)
const UNREADABLE_TEXT = {
  ko: '대화 내용을 읽을 수 없어요',
  en: "Couldn't read the conversation",
  ja: '会話の内容を読み取れませんでした',
  'zh-CN': '无法读取对话内容',
  'zh-TW': '無法讀取對話內容',
  vi: 'Không đọc được nội dung cuộc trò chuyện',
  th: 'ไม่สามารถอ่านเนื้อหาบทสนทนาได้',
  id: 'Tidak bisa membaca isi percakapan',
  es: 'No se pudo leer la conversación',
  fr: 'Impossible de lire la conversation',
  de: 'Der Gesprächsinhalt konnte nicht gelesen werden',
  pt: 'Não foi possível ler a conversa'
};

/**
 * lang 정규화.
 *  · 없음/빈 값 → ko (기본)
 *  · 지원 12개국어(대소문자 무시) → 그대로
 *  · 로케일 태그(en-US, zh_tw, pt-BR, in-ID 등) → 해당 언어 코드
 *  · 그 밖의 값(ru, xx …) → en 폴백
 */
export function normalizeLang(value) {
  if (value === undefined || value === null) return DEFAULT_LANG;
  const raw = String(value).trim();
  if (!raw) return DEFAULT_LANG;
  const exact = SUPPORTED_LANGS.find((code) => code.toLowerCase() === raw.toLowerCase());
  if (exact) return exact;
  const lower = raw.replace(/_/g, '-').toLowerCase();
  const base = lower.split('-')[0];
  if (base === 'zh') {
    if (lower.includes('tw') || lower.includes('hk') || lower.includes('mo') || lower.includes('hant')) return 'zh-TW';
    return 'zh-CN';
  }
  if (base === 'in') return 'id';
  const byBase = SUPPORTED_LANGS.find((code) => code.toLowerCase().split('-')[0] === base);
  return byBase || FALLBACK_LANG;
}

/** 503 백오프 지연(ms): 800 이상 1500 미만. rand 는 테스트 주입용(기본 Math.random). */
export function backoffDelay(rand = Math.random) {
  const r = Math.min(0.999999, Math.max(0, Number(rand()) || 0));
  return BACKOFF_MIN_MS + Math.floor(r * (BACKOFF_MAX_MS - BACKOFF_MIN_MS));
}

function sleep(ms) {
  return new Promise((resolve) => setTimeout(resolve, ms));
}

export default {
  async fetch(request, env) {
    if (request.method !== 'POST') return json({ error: 'method_not_allowed' }, 405);
    const url = new URL(request.url);
    const path = url.pathname.replace(/\/+$/, '') || '/';
    if (path !== '/analyze' && path !== '/reply') return json({ error: 'not_found' }, 404);
    if (!env.GEMINI_API_KEY) return json({ error: 'server_not_configured' }, 500);

    const ip = request.headers.get('cf-connecting-ip') || 'unknown';
    if (rateLimited(ip)) return json({ error: 'rate_limited' }, 429);

    let body;
    try {
      body = await request.json();
    } catch (_e) {
      return json({ error: 'bad_json' }, 400);
    }
    if (!body || typeof body !== 'object') return json({ error: 'bad_json' }, 400);

    const built = buildRequest(path, body);
    if (built.error) return json({ error: built.error }, built.status || 400);

    const primaryModel = env.GEMINI_MODEL || DEFAULT_MODEL;
    const fallbackModel = env.GEMINI_FALLBACK_MODEL || DEFAULT_FALLBACK_MODEL;
    const result = await generateWithFallback(env, primaryModel, fallbackModel, built.payload);
    if (result.error) {
      const payload = { error: result.error };
      if (result.status !== undefined) payload.status = result.status;
      return json(payload, result.httpStatus || 502);
    }
    const geminiResp = result.resp;

    let data;
    try {
      data = await geminiResp.json();
    } catch (_e) {
      return json({ error: 'bad_upstream_json' }, 502);
    }
    const raw = data?.candidates?.[0]?.content?.parts?.map((p) => p.text || '').join('') || '';
    let out;
    try {
      out = JSON.parse(stripFence(raw));
    } catch (_e) {
      return json({ error: 'bad_model_output' }, 502);
    }

    const normalized = normalize(path, out);
    if (normalized.error) return json({ error: normalized.error }, 422);

    // 캐시 금지 · 내용 미보관: 응답 직후 어떤 본문도 서버에 남기지 않습니다.
    return json(normalized, 200, { 'cache-control': 'no-store' });
  }
};

/**
 * 모델 호출 오케스트레이션.
 *   primary 실패가 503 → 백오프 1회 재시도(같은 모델) → 실패 시 폴백 모델 1회
 *   primary 실패가 429 → 재시도 없음. 폴백 모델 1회 또는 오류
 *   그 외 실패 → 재시도 없음, 오류 반환
 */
async function generateWithFallback(env, primaryModel, fallbackModel, payload) {
  const sameModel = !fallbackModel || fallbackModel === primaryModel;
  const first = await callGemini(env, primaryModel, payload);
  if (first.networkError) return { error: 'upstream_unreachable', httpStatus: 502 };
  if (first.resp.ok) return { resp: first.resp };

  const firstStatus = first.resp.status;

  if (firstStatus === 503) {
    await sleep(backoffDelay());
    const retry = await callGemini(env, primaryModel, payload);
    if (!retry.networkError && retry.resp.ok) return { resp: retry.resp };
    const lastStatus = retry.networkError ? 503 : retry.resp.status;
    if (sameModel) return { error: 'gemini_error', status: lastStatus, httpStatus: 502 };
    return callFallback(env, fallbackModel, payload);
  }

  if (firstStatus === 429) {
    // 429는 같은 모델을 반복 재시도하지 않습니다. 즉시 폴백(1회) 또는 오류 반환.
    if (sameModel) return { error: 'gemini_error', status: 429, httpStatus: 502 };
    return callFallback(env, fallbackModel, payload);
  }

  return { error: 'gemini_error', status: firstStatus, httpStatus: 502 };
}

async function callFallback(env, fallbackModel, payload) {
  const fb = await callGemini(env, fallbackModel, payload);
  if (fb.networkError) return { error: 'upstream_unreachable', httpStatus: 502 };
  if (fb.resp.ok) return { resp: fb.resp };
  return { error: 'gemini_error', status: fb.resp.status, httpStatus: 502 };
}

async function callGemini(env, model, payload) {
  try {
    const resp = await fetch(`${GEMINI_BASE}/${encodeURIComponent(model)}:generateContent`, {
      method: 'POST',
      headers: {
        'content-type': 'application/json',
        'x-goog-api-key': env.GEMINI_API_KEY
      },
      body: JSON.stringify(payload)
    });
    return { resp };
  } catch (_e) {
    return { networkError: true };
  }
}

function buildRequest(path, body) {
  const lang = normalizeLang(body.lang);
  const langName = LANG_NAMES[lang];
  const langRule = `출력 언어: 반드시 ${langName}로만 작성하라. 요약·해석·추천 이유·설명을 포함한 모든 문장을 ${langName}로 쓰고, JSON 키(plain, soft, humor, reading, temperature)는 영문 그대로 유지한다.`;

  if (path === '/reply') {
    const relation = str(body.relation).slice(0, 40) || 'friend';
    const situation = str(body.situation).slice(0, 40) || 'general';
    const incoming = str(body.incomingText).slice(0, MAX_TEXT_CHARS);
    if (!incoming) return { error: 'empty_text', status: 400 };
    const prompt = [
      '너는 메신저 답장 도우미다.',
      `관계: ${relation} / 상황: ${situation}`,
      '아래 상대 메시지에 대한 답장을 담백(plain)·부드럽게(soft)·유머(humor) 3톤으로 각각 1개씩, 관계에 맞는 말투로 1~2문장으로 써라.',
      langRule,
      '반드시 JSON 객체만 출력: {"plain":"...","soft":"...","humor":"..."}',
      '',
      '[상대 메시지]',
      incoming
    ].join('\n');
    return { payload: geminiPayload(prompt), lang };
  }

  // /analyze
  const mode = body.mode === 'image' ? 'image' : 'text';
  let text = str(body.text);
  let refinement = str(body.refinement).slice(0, MAX_REFINEMENT_CHARS);
  // 하위 호환: 앱이 text 끝에 붙여 보낸 '[사용자 수정 요청]' 보조 문구는 상대 메시지와 분리해 refinement 로 다룹니다.
  const markerAt = text.lastIndexOf(REFINEMENT_MARKER);
  if (markerAt >= 0) {
    const tail = text.slice(markerAt + REFINEMENT_MARKER.length).trim();
    if (!refinement && tail) refinement = tail.slice(0, MAX_REFINEMENT_CHARS);
    text = text.slice(0, markerAt);
  }
  text = text.slice(0, MAX_TEXT_CHARS);
  const parts = [];
  const promptLines = [
    '너는 대화 답장 코치다. 첨부된 대화 캡처 이미지(또는 아래 텍스트)를 읽고 답한다.',
    '1) 이미지 속에서 상대방이 보낸 마지막 메시지(들)를 읽어라. 여러 화자가 보이면 상대(왼쪽 말풍선·상대 이름)의 마지막 메시지를 기준으로 삼는다.',
    '2) 관계(직장·썸·연인·친구·가족·단톡방 등)를 대화 분위기로 추정하되, 사람 이름·회사명 같은 개인 식별 정보는 추측하지 않는다.',
    '3) 답장을 담백(plain)·부드럽게(soft)·유머(humor) 3톤으로 각각 1개씩, 각 1~2문장으로 써라.',
    '4) reading: 대화 분위기와 상대 의도, 그리고 그렇게 본 추천 이유를 1~2문장으로 부드럽게 해석(단정 금지). temperature: 0~100 정수로 대화 온도 추정(애매하면 50).',
    `5) 이미지에서 대화 글자를 읽을 수 없으면 plain/soft/humor를 빈 문자열로 두고 reading에 "${UNREADABLE_TEXT[lang]}"라고만 써라.`,
    `6) ${langRule}`
  ];
  if (refinement) {
    promptLines.push('7) 아래 [사용자 수정 요청]은 사용자가 이전 답장을 보고 남긴 피드백이다. 같은 대화에 대한 답장 3톤을 다시 쓰되, 이 요청을 반드시 반영하고 요청하지 않은 부분은 유지하라.');
    promptLines.push('');
    promptLines.push('[사용자 수정 요청]');
    promptLines.push(refinement);
  }
  promptLines.push('반드시 JSON 객체만 출력: {"plain":"...","soft":"...","humor":"...","reading":"...","temperature":0}');
  const prompt = promptLines.join('\n');
  parts.push({ text: prompt });
  if (mode === 'image' && str(body.imageBase64)) {
    const b64 = str(body.imageBase64).replace(/\s+/g, '');
    if (b64.length > MAX_IMAGE_B64_CHARS) return { error: 'image_too_large', status: 413 };
    parts.push({ inline_data: { mime_type: sanitizeMime(body.mimeType), data: b64 } });
  } else if (text) {
    parts.push({ text: '[상대 메시지]\n' + text });
  } else if (!refinement) {
    return { error: 'empty_input', status: 400 };
  }
  return { payload: { contents: [{ role: 'user', parts }], generationConfig: geminiConfig() }, lang };
}

function geminiPayload(promptText) {
  return {
    contents: [{ role: 'user', parts: [{ text: promptText }] }],
    generationConfig: geminiConfig()
  };
}

function geminiConfig() {
  return { temperature: 0.7, topP: 0.9, maxOutputTokens: 1024, responseMimeType: 'application/json' };
}

function normalize(path, out) {
  const plain = str(out.plain);
  const soft = str(out.soft);
  const humor = str(out.humor);
  if (!plain || !soft || !humor) return { error: 'unreadable_or_incomplete' };
  if (path === '/reply') return { plain, soft, humor, source: 'ai' };
  const rawTemp = Number(out.temperature);
  const temperature = Number.isFinite(rawTemp) ? Math.max(0, Math.min(100, Math.round(rawTemp))) : null;
  return { plain, soft, humor, reading: str(out.reading).slice(0, 400), temperature, source: 'ai' };
}

function sanitizeMime(value) {
  const m = str(value).toLowerCase();
  if (m === 'image/png' || m === 'image/webp' || m === 'image/jpeg' || m === 'image/heic' || m === 'image/heif') return m;
  return 'image/jpeg';
}

function stripFence(text) {
  return String(text || '').replace(/^```(?:json)?\s*/i, '').replace(/```\s*$/i, '').trim();
}

function str(v) {
  return typeof v === 'string' ? v.trim() : '';
}

function rateLimited(ip) {
  const now = Date.now();
  const arr = (hits.get(ip) || []).filter((t) => now - t < WINDOW_MS);
  arr.push(now);
  hits.set(ip, arr);
  if (hits.size > 5000) hits.clear(); // 메모리 상한(근사)
  return arr.length > MAX_REQS_PER_WINDOW;
}

function json(obj, status, extraHeaders) {
  return new Response(JSON.stringify(obj), {
    status,
    headers: Object.assign({ 'content-type': 'application/json; charset=utf-8' }, extraHeaders || {})
  });
}
