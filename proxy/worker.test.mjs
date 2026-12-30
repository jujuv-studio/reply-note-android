// 로컬 검산용: node proxy/worker.test.mjs   (또는 node --test proxy/worker.test.mjs)
// Gemini API 호출(fetch)은 가짜 응답으로 바꿔 워커의 라우팅·검증·정규화·언어·재시도 로직만 확인합니다.
import worker, { normalizeLang, backoffDelay, SUPPORTED_LANGS, DEFAULT_MODEL, DEFAULT_FALLBACK_MODEL } from './worker.js';

let callLog = [];
let responder = null;
let nextModelText = JSON.stringify({ plain: '담백 답장', soft: '부드러운 답장', humor: '유머 답장', reading: '분위기 해석', temperature: 73 });

globalThis.fetch = async (url, init) => {
  const call = { url: String(url), init, time: performance.now() };
  callLog.push(call);
  const idx = callLog.length - 1;
  let spec = responder ? responder(idx, call) : null;
  if (!spec) spec = { status: 200 };
  if (spec.throw) throw new Error('network down');
  const text = spec.text !== undefined ? spec.text : (spec.status === 200 || spec.status === undefined ? nextModelText : '{}');
  return new Response(
    JSON.stringify({ candidates: [{ content: { parts: [{ text }] } }] }),
    { status: spec.status || 200, headers: { 'content-type': 'application/json' } }
  );
};

const env = { GEMINI_API_KEY: 'test-key-not-real', GEMINI_MODEL: 'gemini-2.5-flash-lite' };
const defaultEnv = { GEMINI_API_KEY: 'test-key-not-real' };
const base = 'https://reply-note-proxy.example.workers.dev';
let pass = 0;
let fail = 0;

function ok(cond, msg) {
  if (cond) { pass++; console.log('  [PASS]', msg); } else { fail++; console.log('  [FAIL]', msg); }
}

async function call(path, method, body, e = env) {
  const req = new Request(base + path, {
    method,
    headers: { 'content-type': 'application/json', 'cf-connecting-ip': '203.0.113.' + Math.floor(Math.random() * 200) },
    body: body === undefined ? undefined : (typeof body === 'string' ? body : JSON.stringify(body))
  });
  const res = await worker.fetch(req, e);
  const json = await res.json().catch(() => null);
  return { status: res.status, json, headers: res.headers };
}

function promptOf(callIndex = 0) {
  return JSON.parse(callLog[callIndex].init.body).contents[0].parts.map((p) => p.text || '').join('\n');
}

function modelOf(callIndex = 0) {
  const m = callLog[callIndex].url.match(/\/models\/([^:]+):generateContent/);
  return m ? decodeURIComponent(m[1]) : '';
}

function reset() {
  callLog = [];
  responder = null;
  nextModelText = JSON.stringify({ plain: '담백 답장', soft: '부드러운 답장', humor: '유머 답장', reading: '분위기 해석', temperature: 73 });
}

console.log('── 1) 기본 라우팅·검증·정규화 (기존 동작 유지) ──');
let r = await call('/analyze', 'GET');
ok(r.status === 405, 'GET /analyze → 405 method_not_allowed');
r = await call('/nope', 'POST', {});
ok(r.status === 404, 'POST /nope → 404 not_found');

r = await call('/analyze', 'POST', { mode: 'text', text: '안녕' }, {});
ok(r.status === 500 && r.json.error === 'server_not_configured', 'GEMINI_API_KEY 없음 → 500 server_not_configured');

reset();
r = await call('/analyze', 'POST', { mode: 'text', text: '오늘 바빠서 못 갈 것 같아요' });
ok(r.status === 200 && r.json.plain === '담백 답장' && r.json.soft === '부드러운 답장' && r.json.humor === '유머 답장', '/analyze(text) → 3톤 + 정규화');
ok(r.json.reading === '분위기 해석' && r.json.temperature === 73 && r.json.source === 'ai', '/analyze → reading·temperature·source');
ok(r.headers.get('cache-control') === 'no-store', '응답 cache-control: no-store (내용 미보관)');
ok(callLog[0].url.includes('/models/gemini-2.5-flash-lite:generateContent'), 'env.GEMINI_MODEL 지정 시 그 모델 사용 (gemini-2.5-flash-lite)');
ok(callLog[0].init.headers['x-goog-api-key'] === 'test-key-not-real', '키는 서버→Gemini 헤더로만 전달');
ok(!JSON.stringify(callLog[0].init.headers).includes('base64'), '요청 헤더에 이미지 없음');
ok(promptOf().includes('오늘 바빠서 못 갈 것 같아요'), '프롬프트(parts)에 상대 메시지 포함');
ok(promptOf().includes('한국어') && promptOf().includes('출력 언어'), 'lang 생략(기본 ko) → 프롬프트에 한국어 출력 지시');

reset();
r = await call('/analyze', 'POST', { mode: 'image', mimeType: 'image/jpeg', imageBase64: 'aGVsbG8=' });
const parts = JSON.parse(callLog[0].init.body).contents[0].parts;
ok(r.status === 200 && parts.length === 2 && parts[1].inline_data.mime_type === 'image/jpeg' && parts[1].inline_data.data === 'aGVsbG8=', '/analyze(image) → inline_data Base64 전달');

nextModelText = JSON.stringify({ plain: '', soft: '', humor: '', reading: '대화 내용을 읽을 수 없어요', temperature: null });
r = await call('/analyze', 'POST', { mode: 'image', mimeType: 'image/jpeg', imageBase64: 'aGVsbG8=' });
ok(r.status === 422 && r.json.error === 'unreadable_or_incomplete', '읽을 수 없는 이미지(빈 3톤) → 422');

r = await call('/analyze', 'POST', { mode: 'image', imageBase64: 'A'.repeat(8_000_001) });
ok(r.status === 413 && r.json.error === 'image_too_large', '이미지 Base64 8MB 초과 → 413');

reset();
nextModelText = JSON.stringify({ plain: 'p', soft: 's', humor: 'h' });
r = await call('/reply', 'POST', { relation: 'friend', situation: 'late_reply', incomingText: '미안 늦었지' });
ok(r.status === 200 && r.json.plain === 'p' && r.json.humor === 'h' && !('temperature' in r.json), '/reply → 3톤만 반환');

r = await call('/analyze', 'POST', { mode: 'text', text: '' });
ok(r.status === 400 && r.json.error === 'empty_input', '빈 입력 → 400 empty_input');
r = await call('/analyze', 'POST', '{not json');
ok(r.status === 400 && r.json.error === 'bad_json', '잘못된 JSON → 400');
nextModelText = '```json\n' + JSON.stringify({ plain: 'p', soft: 's', humor: 'h', reading: 'r', temperature: 105 }) + '\n```';
r = await call('/analyze', 'POST', { mode: 'text', text: '안녕' });
ok(r.status === 200 && r.json.temperature === 100, '```json 펜스 제거 + temperature 0~100 클램프');

console.log('\n── 2) lang 정규화 (12개국어) ──');
ok(JSON.stringify(SUPPORTED_LANGS) === JSON.stringify(['ko', 'en', 'ja', 'zh-CN', 'zh-TW', 'vi', 'th', 'id', 'es', 'fr', 'de', 'pt']), '지원 언어 12개 코드 순서 일치');
ok(normalizeLang(undefined) === 'ko' && normalizeLang(null) === 'ko' && normalizeLang('') === 'ko' && normalizeLang('   ') === 'ko', 'lang 없음/빈 값 → 기본 ko');
ok(SUPPORTED_LANGS.every((c) => normalizeLang(c) === c), '지원 12개국어 코드는 그대로 수용');
ok(normalizeLang('EN') === 'en' && normalizeLang('zh-cn') === 'zh-CN' && normalizeLang('ZH-tw') === 'zh-TW' && normalizeLang('Pt') === 'pt', '대소문자 섞여도 정규 코드로 수용');
ok(normalizeLang('en-US') === 'en' && normalizeLang('pt-BR') === 'pt' && normalizeLang('vi_VN') === 'vi' && normalizeLang('ja-JP') === 'ja', '로케일 태그(en-US·pt-BR·vi_VN·ja-JP) → 해당 언어');
ok(normalizeLang('zh-Hans') === 'zh-CN' && normalizeLang('zh_hk') === 'zh-TW' && normalizeLang('zh-Hant') === 'zh-TW', 'zh 변형 → 번체(TW/HK/Hant)는 zh-TW, 그 외 zh-CN');
ok(normalizeLang('in-ID') === 'id' && normalizeLang('id') === 'id', '인도네시아(in/id) → id');
ok(normalizeLang('ru') === 'en' && normalizeLang('xx-YY') === 'en' && normalizeLang('klingon') === 'en', '지원 목록 밖 값 → en 폴백');

console.log('\n── 3) 프롬프트 언어 지시 반영 ──');
reset();
r = await call('/analyze', 'POST', { mode: 'text', text: 'Can we meet tomorrow?', lang: 'en' });
ok(r.status === 200, '/analyze lang=en → 200');
ok(promptOf().includes('English') && promptOf().includes('출력 언어'), 'lang=en → 시스템 프롬프트에 English 출력 지시');
ok(promptOf().includes('"Couldn\'t read the conversation"'), 'lang=en → 읽을 수 없을 때 reading 문구도 영어');
ok(!promptOf().includes('한국어(Korean)'), 'lang=en → 한국어 출력 지시는 들어가지 않음');

reset();
r = await call('/analyze', 'POST', { mode: 'text', text: '明日会えますか？', lang: 'ja' });
ok(promptOf().includes('日本語(Japanese)') && promptOf().includes('출력 언어'), 'lang=ja → 日本語 출력 지시');
ok(promptOf().includes('会話の内容を読み取れませんでした'), 'lang=ja → 읽을 수 없을 때 문구도 일본어');

reset();
r = await call('/analyze', 'POST', { mode: 'image', mimeType: 'image/jpeg', imageBase64: 'aGVsbG8=', lang: 'zh-TW' });
ok(promptOf().includes('繁體中文(Traditional Chinese)') && promptOf().includes('無法讀取對話內容'), 'lang=zh-TW(이미지) → 繁體中文 지시·문구');
ok(promptOf().includes('요약') && promptOf().includes('추천 이유'), '프롬프트가 요약·추천 이유까지 해당 언어로 쓰라고 지시');

reset();
r = await call('/analyze', 'POST', { mode: 'text', text: 'Hola', lang: 'pt-BR' });
ok(promptOf().includes('Português(Portuguese)'), 'lang=pt-BR → pt 정규화 후 Português 지시');

reset();
r = await call('/analyze', 'POST', { mode: 'text', text: 'Привет', lang: 'ru' });
ok(promptOf().includes('English') && !promptOf().includes('한국어(Korean)'), '지원 밖 lang=ru → en 폴백 지시');

reset();
r = await call('/reply', 'POST', { relation: 'friend', situation: 'general', incomingText: 'hi', lang: 'de' });
ok(promptOf().includes('Deutsch(German)'), '/reply 에도 lang 지시 반영 (de)');

console.log('\n── 4) 기본 모델·폴백 모델 ──');
ok(DEFAULT_MODEL === 'gemini-3.5-flash-lite' && DEFAULT_FALLBACK_MODEL === 'gemini-3.1-flash-lite', '기본 모델 상수 = gemini-3.5-flash-lite / 폴백 = gemini-3.1-flash-lite');
reset();
r = await call('/analyze', 'POST', { mode: 'text', text: '안녕' }, defaultEnv);
ok(r.status === 200 && modelOf(0) === 'gemini-3.5-flash-lite', 'env.GEMINI_MODEL 없으면 기본 gemini-3.5-flash-lite 호출');

reset();
responder = (i) => (i < 2 ? { status: 503 } : { status: 200 });
r = await call('/analyze', 'POST', { mode: 'text', text: '안녕' }, defaultEnv);
ok(r.status === 200 && callLog.length === 3, '503 → 재시도 1회 + 폴백 1회 (총 3회 호출)');
ok(modelOf(0) === 'gemini-3.5-flash-lite' && modelOf(1) === 'gemini-3.5-flash-lite' && modelOf(2) === 'gemini-3.1-flash-lite', '503 → 같은 모델 1회 재시도 후 env.GEMINI_FALLBACK_MODEL 기본값 gemini-3.1-flash-lite 로 전환');

reset();
responder = (i) => (i < 2 ? { status: 503 } : { status: 200 });
r = await call('/analyze', 'POST', { mode: 'text', text: '안녕' }, { GEMINI_API_KEY: 'k', GEMINI_FALLBACK_MODEL: 'gemini-custom-fallback' });
ok(modelOf(2) === 'gemini-custom-fallback', 'env.GEMINI_FALLBACK_MODEL 지정 시 그 모델로 폴백');

reset();
responder = (i) => (i < 2 ? { status: 503 } : { status: 200 });
r = await call('/analyze', 'POST', { mode: 'text', text: '안녕' }, { GEMINI_API_KEY: 'k', GEMINI_MODEL: 'primary-x', GEMINI_FALLBACK_MODEL: 'fallback-y' });
ok(modelOf(0) === 'primary-x' && modelOf(1) === 'primary-x' && modelOf(2) === 'fallback-y', 'GEMINI_MODEL(primary-x) → GEMINI_FALLBACK_MODEL(fallback-y) 순서');

console.log('\n── 5) 503 백오프 재시도 ──');
ok(backoffDelay(() => 0) === 800 && backoffDelay(() => 0.999999) < 1500 && backoffDelay(() => 0.999999) >= 800, 'backoffDelay(rand) 범위 0.8~1.5초');
ok(Array.from({ length: 200 }, () => backoffDelay()).every((d) => d >= 800 && d < 1500), '무작위 200회 모두 800ms 이상 1500ms 미만');

reset();
responder = (i) => (i === 0 ? { status: 503 } : { status: 200, text: JSON.stringify({ plain: 'a', soft: 'b', humor: 'c', reading: 'r', temperature: 60 }) });
r = await call('/analyze', 'POST', { mode: 'text', text: '안녕' });
const gap = callLog[1].time - callLog[0].time;
ok(r.status === 200 && callLog.length === 2, '503 → 같은 모델 1회 재시도로 200 성공 (폴백 호출 없음)');
ok(gap >= 780 && gap < 1600, `503 재시도 간격 ${Math.round(gap)}ms → 0.8~1.5초 백오프`);
ok(r.json.reading === 'r' && r.json.temperature === 60, '재시도 성공 응답도 정규화·검증 통과');

reset();
responder = () => ({ status: 503 });
r = await call('/analyze', 'POST', { mode: 'text', text: '안녕' });
ok(r.status === 502 && r.json.error === 'gemini_error' && r.json.status === 503, '503 지속 → 재시도·폴백 후 502 gemini_error(status 503)');
ok(callLog.length === 3, '503 지속 시 호출 횟수는 정확히 3회(기본·재시도·폴백) — 그 이상 반복 없음');

reset();
responder = (i) => (i < 2 ? { status: 503 } : { status: 200 });
r = await call('/analyze', 'POST', { mode: 'text', text: '안녕' }, { GEMINI_API_KEY: 'k', GEMINI_MODEL: 'same-model', GEMINI_FALLBACK_MODEL: 'same-model' });
ok(r.status === 502 && callLog.length === 2, '기본·폴백 모델이 같으면 503 재시도 뒤 폴백 중복 호출 없음');

console.log('\n── 6) 429 반복 재시도 금지 ──');
reset();
responder = (i) => (i === 0 ? { status: 429 } : { status: 200 });
const t0 = performance.now();
r = await call('/analyze', 'POST', { mode: 'text', text: '안녕' });
const elapsed429 = performance.now() - t0;
ok(r.status === 200, '429 → 즉시 폴백 모델로 200 전환');
ok(callLog.length === 2 && modelOf(0) === 'gemini-2.5-flash-lite' && modelOf(1) === 'gemini-3.1-flash-lite', '429 → 같은 모델 재시도 없이 기본 모델 1회 + 폴백 1회');
ok(elapsed429 < 500, `429 경로는 백오프 대기 없음 (${Math.round(elapsed429)}ms)`);

reset();
responder = (i) => (i === 0 ? { status: 429 } : { status: 429 });
r = await call('/analyze', 'POST', { mode: 'text', text: '안녕' });
ok(r.status === 502 && r.json.error === 'gemini_error' && r.json.status === 429, '429 지속 → 502 gemini_error(status 429)');
ok(callLog.length === 2, '429 지속 시에도 총 2회(기본 1 + 폴백 1) — 반복 재시도 없음');

reset();
responder = () => ({ status: 429 });
r = await call('/analyze', 'POST', { mode: 'text', text: '안녕' }, { GEMINI_API_KEY: 'k', GEMINI_MODEL: 'same-model', GEMINI_FALLBACK_MODEL: 'same-model' });
ok(r.status === 502 && callLog.length === 1, '429 + 폴백 모델 동일 → 기본 모델 1회 호출 후 바로 오류(재시도 0)');

console.log('\n── 7) 기타 업스트림 오류 ──');
reset();
responder = () => ({ status: 500 });
r = await call('/analyze', 'POST', { mode: 'text', text: '안녕' });
ok(r.status === 502 && r.json.error === 'gemini_error' && r.json.status === 500 && callLog.length === 1, '500 → 재시도·폴백 없이 502 반환');

reset();
responder = () => ({ throw: true });
r = await call('/analyze', 'POST', { mode: 'text', text: '안녕' });
ok(r.status === 502 && r.json.error === 'upstream_unreachable', '업스트림 네트워크 오류 → 502 upstream_unreachable');

console.log('\n── 8) 503 재시도 중 네트워크 오류 → 폴백 ──');
reset();
responder = (i) => {
  if (i === 0) return { status: 503 };
  if (i === 1) return { throw: true };
  return { status: 200 };
};
r = await call('/analyze', 'POST', { mode: 'text', text: '안녕' });
ok(r.status === 200 && callLog.length === 3 && modelOf(2) === 'gemini-3.1-flash-lite', '503 재시도가 네트워크 오류여도 폴백 모델로 넘어감');

console.log('\n── 9) v2.5.1 refinement (AI 대화창 피드백 재요청) ──');
reset();
r = await call('/analyze', 'POST', { mode: 'text', text: '오늘 바빠서 못 갈 것 같아요', refinement: '더 짧게 · 이번 주는 어렵다고 돌려 말해 줘' });
ok(r.status === 200, 'refinement 포함 /analyze → 200');
ok(promptOf().includes('[사용자 수정 요청]') && promptOf().includes('이번 주는 어렵다고 돌려 말해 줘'), 'refinement 필드 → 프롬프트 [사용자 수정 요청] 블록에 반영');
ok(promptOf().includes('7)') && promptOf().includes('반드시 반영'), 'refinement 반영 지시(7번) 포함');
ok(r.headers.get('cache-control') === 'no-store', 'refinement 요청도 응답 cache-control: no-store (미보관)');

reset();
r = await call('/analyze', 'POST', { mode: 'text', text: '오늘 바빠서 못 갈 것 같아요\n\n[사용자 수정 요청]\n더 부드럽게 해 줘' });
ok(r.status === 200 && promptOf().includes('[사용자 수정 요청]') && promptOf().includes('더 부드럽게 해 줘'), '하위 호환: text 끝 보조 문구도 refinement 로 분리해 반영');
const msgPart = promptOf().slice(promptOf().indexOf('[상대 메시지]'));
ok(msgPart.includes('오늘 바빠서 못 갈 것 같아요') && !msgPart.includes('더 부드럽게 해 줘'), '보조 문구는 [상대 메시지]에서 분리되어 메시지 오염 없음');

reset();
const longNote = '가'.repeat(900);
r = await call('/analyze', 'POST', { mode: 'text', text: '안녕', refinement: longNote });
ok(r.status === 200 && promptOf().includes('가'.repeat(600)) && !promptOf().includes('가'.repeat(601)), 'refinement 상한 600자로 잘림');

reset();
r = await call('/analyze', 'POST', { mode: 'image', mimeType: 'image/jpeg', imageBase64: 'aGVsbG8=', refinement: '더 단호하게' });
ok(r.status === 200 && promptOf().includes('[사용자 수정 요청]') && promptOf().includes('더 단호하게'), '이미지 캡처 + refinement → 프롬프트에 수정 요청 포함 (이미지 그대로 전송)');
ok(JSON.parse(callLog[0].init.body).contents[0].parts.some((p) => p.inline_data && p.inline_data.data === 'aGVsbG8='), '이미지 모드 refinement 요청에도 inline_data 유지');

reset();
r = await call('/analyze', 'POST', { mode: 'text', text: '안녕' });
ok(r.status === 200 && !promptOf().includes('[사용자 수정 요청]'), 'refinement 없으면 기존 프롬프트 그대로 (변화 0)');

console.log(`\n결과: ${pass} PASS / ${fail} FAIL`);
process.exit(fail ? 1 : 0);
