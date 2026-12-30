# `draft_review` v2.4 설계 명세 — 선톡 초안 검수 모드

> 대상: `뭐라 답하지` 안드로이드 앱 v2.4 / 기존 Cloudflare Worker(`/analyze`, `/reply`) **하위 호환 확장 제안**.
> 이 문서는 **프롬프트·응답 스키마·오프라인 폴백 알고리즘 명세**입니다. 이미 배포·검수 완료된 Worker JS 전체를 다시 쓰지 않습니다.
> Worker 에는 아래 "§3 프롬프트 템플릿"·"§5 `normalizeReviewDraft`" 두 조각만 끼워 넣으면 됩니다.

---

## 1. 한눈에 보기

| 구분 | 내용 |
|---|---|
| 새 기능 이름 | `선톡 초안 검수` (`draft_review`) |
| 하는 일 | 내가 **먼저 보내려는 초안 문장** + **상대 관계**를 넣으면, ① 부담도 ② 읽씹 위험도 ③ 판정 배지 ④ 한 줄 코멘트 ⑤ 고쳐 쓴 3톤 제안을 돌려준다 |
| AI 경로 | 기존 Worker `POST /analyze` 에 `mode: "review_draft"` 분기 **1개 추가** (기존 `text`/`image` 모드 코드·프롬프트는 변경 없음) |
| 오프라인 | 네트워크 오류·미동의·타임아웃·비정상 응답이면 **로컬 규칙 기반 폴백**(§6)이 즉시 같은 스키마로 결과를 만든다 |
| 전송 내용 | 초안 문장 + 관계 코드(문자열) + lang 뿐. 이미지·캡처·연락처·개인 식별 정보 없음 |
| 권한 | **신규 권한 0개**. 마이크 입력은 앱이 아니라 **키보드 자체 마이크 버튼**을 쓰라는 안내 문구 한 줄(`draftReviewMicHint`)만 표시 |
| 저장 | 서버 무저장(기존 `/analyze` 와 동일, `cache-control: no-store`). 앱도 초안 원문을 디스크에 저장하지 않음 |

---

## 2. 기존 계약(변경 없음)과의 관계

기존 Worker 계약(참고):

```text
POST /analyze { mode: "image"|"text", mimeType?, imageBase64?, text?, lang? }
  → 200 { plain, soft, humor, reading, temperature, source: "ai" }

POST /reply { relation, situation, incomingText, lang? }
  → 200 { plain, soft, humor, source: "ai" }
```

v2.4 는 위 두 경로를 **그대로 둡니다.**

- `mode` 값이 `"image"`/`"text"`(또는 없음)이면 기존 코드 경로가 **한 글자도 달라지지 않습니다.**
- `mode === "review_draft"` 일 때만 새 분기를 탑니다.
- 대안(운영 편의): 프론트가 `mode:"text"` 를 유지해야 하는 환경이라면 `task: "review_draft"` 필드로도 같은 분기를 타게 할 수 있습니다.
  분기 조건 제안: `const isReviewDraft = body.mode === 'review_draft' || body.task === 'review_draft';`

---

## 3. 요청 스키마

```json
POST /analyze
{
  "mode": "review_draft",
  "draft": "내일 시간 돼? 답장 좀 줘",
  "relation": "opener",
  "lang": "ko"
}
```

| 필드 | 필수 | 타입 | 규칙 |
|---|---|---|---|
| `mode` | ✔ | string | `"review_draft"` |
| `draft` | ✔ | string | `trim` 후 1~500자. 비면 `400 empty_draft`, 500자 초과 `413 draft_too_long`. `MAX_DRAFT_CHARS = 500` |
| `relation` | – | string | `work` · `some` · `love` · `friend` · `family` · `group` · `opener` 중 하나. 없거나 목록 밖이면 `friend` 로 정규화 |
| `lang` | – | string | 기존 `normalizeLang()` 그대로 사용(12개국어, 없으면 `ko`, 지원 밖이면 `en`) |

관계 코드는 기존 앱 `reply_data.json` 의 `rels` id 와 100% 같으며, v2.4 에서 `opener`(선톡·재연락)만 추가됩니다.

---

## 4. 응답 스키마 (하위 호환 확장)

```json
{
  "mode": "review_draft",
  "verdict": "risky",
  "burden": 4,
  "burden_level": "high",
  "ghost_risk": "high",
  "ghost_score": 72,
  "comment": "재촉하는 듯한 표현이 있어요. 상대가 편할 때 답할 수 있게 여지를 남겨 주세요.",
  "suggestions": {
    "plain": "내일 시간 되면 연락 주세요.",
    "soft": "안녕하세요! 내일 시간 괜찮으실 때 편하게 답 주세요.",
    "humor": "내일 시간 될 때 답 주셔도 돼요. 저는 느긋하게 기다리는 편이에요."
  },
  "reasons": ["pushy", "many_questions"],
  "source": "ai"
}
```

| 키 | 타입 | 설명 |
|---|---|---|
| `mode` | string | 항상 `"review_draft"` |
| `verdict` | enum | `ok` · `dry` · `risky`. 앱 배지 매핑: `ok`→`draftReviewVerdictOk`(✅ 그대로 보내도 OK), `dry`→`draftReviewVerdictDry`(⚠️ 조금 딱딱·건조), `risky`→`draftReviewVerdictRisky`(❗ 오해·부담 소지) |
| `burden` | int 1~5 | **부담도 점수**. 1 = 아주 가볍다 · 5 = 상대가 부담을 크게 느낄 수 있다 |
| `burden_level` | enum | `low`(1~2) · `mid`(3) · `high`(4~5). 앱 라벨: `draftReviewLevelLow/Mid/High` |
| `ghost_risk` | enum | `low` · `mid` · `high` — 읽씹(무응답) 위험 |
| `ghost_score` | int 0~100 | 보조 지표(게이지용). `ghost_risk` 와 함께 온다 |
| `comment` | string | **한 줄 코멘트**(요청 `lang` 언어, ≤ 200자). 부담도·위험의 이유를 다정하게 1문장 |
| `suggestions` | object | `plain`(담백)·`soft`(부드럽게)·`humor`(유머) 고쳐 쓴 3톤. **세 값 모두 비면 안 됨** |
| `reasons` | string[] | 선택. 기계 판독용 이유 코드(아래 §4-1). 없어도 앱은 동작 |
| `source` | string | `"ai"` (오프라인 폴백은 `"offline"`) |

### 4-1. 이유 코드(`reasons`)

| 코드 | 뜻 |
|---|---|
| `too_long` | 길거나 문장이 많아 읽기 버겁다 |
| `many_questions` | 물음표가 많아 답장 벽이 높다 |
| `pushy` | 재촉·압박 표현이 있다 |
| `stiff` | 어미가 딱딱하거나 공문서 같다 |
| `mixed_speech` | 존댓말·반말이 섞였다 |
| `no_hook` | 답하기 쉬운 여지가 적다 |
| `all_ok` | 특별히 걸리는 부분이 없다 |

### 4-2. 오류 응답(기존 규칙 유지)

| HTTP | `error` | 상황 |
|---|---|---|
| 400 | `bad_json` / `empty_draft` | JSON 파싱 실패 / 초안 비어 있음 |
| 413 | `draft_too_long` | 초안 500자 초과 |
| 429 | `rate_limited` | 기존과 동일 |
| 422 | `unreadable_or_incomplete` | `suggestions.plain/soft/humor` 중 하나라도 빔 |
| 502 | `bad_model_output` / `gemini_error` / `upstream_unreachable` | 기존과 동일 |

> 앱은 위 오류·타임아웃(권장 4초)·오프라인·미동의 시 **§6 로컬 폴백**으로 즉시 결과를 만들어 사용자 흐름을 끊지 않습니다.

---

## 5. Worker 쪽 최소 변경 명세

### 5-1. 분기 위치

`buildRequest(path, body)` 안에서 `path === '/analyze'` 의 **맨 앞**에만 분기를 하나 추가합니다.

```js
// [제안 — worker_global_v2 의 buildRequest() 안, /analyze 분기 맨 앞]
const isReviewDraft = body.mode === 'review_draft' || body.task === 'review_draft';
if (path === '/analyze' && isReviewDraft) {
  const draft = str(body.draft ?? body.text).slice(0, MAX_DRAFT_CHARS); // MAX_DRAFT_CHARS = 500
  if (!draft) return { error: 'empty_draft', status: 400 };
  const relation = normalizeRelation(body.relation); // 7종 밖이면 'friend'
  const prompt = buildReviewDraftPrompt(draft, relation, LANG_NAMES[lang], lang);
  return { payload: geminiPayload(prompt), lang };
}
```

`normalize()` 의 맨 앞에도 같은 분기를 둡니다(기존 `text`/`image` 정규화는 손대지 않음).

```js
if (out && out.mode === 'review_draft') return normalizeReviewDraft(out);
```

### 5-2. `buildReviewDraftPrompt` 프롬프트 템플릿 (그대로 사용)

```js
function buildReviewDraftPrompt(draft, relation, langName, lang) {
  const langRule = `출력 언어: comment 와 suggestions(plain, soft, humor)는 반드시 ${langName}로만 작성하라. JSON 키(mode, verdict, burden, burden_level, ghost_risk, ghost_score, comment, suggestions, reasons, source)는 영문 그대로 유지한다.`;
  return [
    '너는 메시지 초안 검수 코치다. 사용자가 상대에게 "먼저" 보내려는 메시지 초안을 검수한다.',
    `상대와의 관계 코드: ${relation} (work=직장·업무, some=썸, love=연인, friend=친구, family=가족, group=단톡방, opener=선톡·재연락)`,
    '초안을 상대가 받았을 때 느낄 부담을 냉정하되 다정하게 평가하라. 사람을 평가하지 말고 "이 문장"만 평가한다.',
    '',
    '[평가 규칙]',
    '1) burden: 1~5 정수. 1=아주 가볍다, 3=무난하지만 조금 더 다듬으면 좋다, 5=부담·압박이 크다.',
    '   · 길이(80자 초과·4문장 이상), 물음표 3개 이상, 재촉·압박 표현(빨리, 왜 답장 안 해, 언제 답해, 꼭, 전화해 등),',
    '     딱딱한 어미(합니다/하십시오/회신 바랍니다), 존댓말·반말 혼용, 반복 문장부호(??, !!)는 부담을 올린다.',
    '   · 인사(안녕하세요 등)와 여유 표현(혹시, 편하실 때, 바쁘시면)은 부담을 살짝 낮춘다.',
    '2) burden_level: burden 1~2=low, 3=mid, 4~5=high (burden 과 반드시 일치).',
    '3) ghost_risk: low|mid|high — 상대가 읽고도 답장을 미루거나 넘길 위험. 질문이 많거나, 답하기 어렵거나, 부담이 크면 높다.',
    '   ghost_score: 0~100 정수(보조 지표, ghost_risk 와 방향 일치).',
    '4) verdict:',
    '   · risky — 재촉·압박 표현이 있거나 burden>=4 이거나 ghost_risk=high',
    '   · dry   — 위가 아니면서 burden=3 이거나 딱딱한 어미·존반말 혼용·답할 여지 부족이 뚜렷함',
    '   · ok    — 그 밖. 그대로 보내도 괜찮음',
    '5) comment: 부담·위험의 핵심 이유를 1문장(40~80자)으로, 비난 없이 부드럽게. 같은 말 반복 금지, 이모지 금지.',
    '6) suggestions: 초안의 뜻·용건은 유지하고 다시 쓴 3가지.',
    '   · plain: 짧고 담백하게(핵심 1~2문장, 60자 내외)',
    '   · soft: 인사·배려·여유("편하실 때 답 주세요")를 더해 부드럽게(2문장 이내)',
    '   · humor: 가볍고 웃긴 마무리 한 줄을 얹되 무례하지 않게(2문장 이내)',
    '   · 세 문장은 서로 달라야 하며, 관계에 맞는 말투(직장·가족·단톡방·선톡=존댓말, 썸=해요체, 친구·연인=반말)를 지킨다.',
    '   · 특정 서비스·상표 이름을 지어내지 않는다.',
    '7) reasons: 위 [이유 코드] 중 해당하는 것만 배열로. 없으면 ["all_ok"].',
    `8) ${langRule}`,
    '반드시 JSON 객체만 출력: {"mode":"review_draft","verdict":"ok|dry|risky","burden":1,"burden_level":"low|mid|high","ghost_risk":"low|mid|high","ghost_score":0,"comment":"...","suggestions":{"plain":"...","soft":"...","humor":"..."},"reasons":["all_ok"],"source":"ai"}',
    '',
    '[초안]',
    draft
  ].join('\n');
}
```

- 기존 `/analyze` 프롬프트의 `langRule` 문장 구조를 그대로 따릅니다.
- `responseMimeType: 'application/json'`, `temperature: 0.7` 등 기존 `geminiConfig()` 를 그대로 씁니다.

### 5-3. Few-shot (프롬프트에 2예시로 넣거나, 품질 튜닝용 참고)

**예시 A — 그대로 OK**

- 입력: `relation=opener`, `draft="안녕하세요! 지난번 모임에서 인사드렸던 사람이에요. 혹시 이번 주에 시간 괜찮으실까요?"`
- 출력:

```json
{"mode":"review_draft","verdict":"ok","burden":2,"burden_level":"low","ghost_risk":"low","ghost_score":24,
 "comment":"인사와 배려가 있어 부담 없이 읽혀요. 이대로 보내도 괜찮아요.",
 "suggestions":{"plain":"안녕하세요, 지난번 모임에서 뵌 사람이에요. 이번 주에 시간 괜찮으실까요?",
  "soft":"안녕하세요! 지난번 모임에서 인사드렸던 사람이에요. 혹시 이번 주에 편하신 시간 있으실까요? 바쁘시면 천천히 답 주셔도 돼요.",
  "humor":"안녕하세요! 지난번 모임 인사 담당이에요. 이번 주에 커피 한잔하실 시간 있으실까요?"},
 "reasons":["all_ok"],"source":"ai"}
```

**예시 B — 오해·부담 소지**

- 입력: `relation=friend`, `draft="야 왜 답장 안 해? 바빠? 언제 답해줄 거야??"`
- 출력:

```json
{"mode":"review_draft","verdict":"risky","burden":5,"burden_level":"high","ghost_risk":"high","ghost_score":84,
 "comment":"재촉하는 표현이 강해서 상대가 더 답하기 어려워질 수 있어요. 여유를 두고 가볍게 물어보세요.",
 "suggestions":{"plain":"바빠? 시간 될 때 답 주면 돼.",
  "soft":"바쁜가 봐! 시간 될 때 편하게 답 주면 돼.",
  "humor":"바쁘면 나중에 답 줘도 돼. 나는 기다리는 거 잘해."},
 "reasons":["pushy","many_questions"],"source":"ai"}
```

### 5-4. `normalizeReviewDraft(out)` 검증·정규화 (제안 코드)

```js
export function normalizeReviewDraft(out) {
  const plain = str(out?.suggestions?.plain);
  const soft = str(out?.suggestions?.soft);
  const humor = str(out?.suggestions?.humor);
  if (!plain || !soft || !humor) return { error: 'unreadable_or_incomplete' };
  const verdict = ['ok', 'dry', 'risky'].includes(out.verdict) ? out.verdict : 'dry';
  const rawB = Number(out.burden);
  const burden = Number.isFinite(rawB) ? Math.max(1, Math.min(5, Math.round(rawB))) : 3;
  const burden_level = burden <= 2 ? 'low' : burden === 3 ? 'mid' : 'high';
  const ghost_risk = ['low', 'mid', 'high'].includes(out.ghost_risk)
    ? out.ghost_risk : (burden >= 4 ? 'high' : burden === 3 ? 'mid' : 'low');
  const rawG = Number(out.ghost_score);
  const ghost_score = Number.isFinite(rawG) ? Math.max(0, Math.min(100, Math.round(rawG)))
    : (ghost_risk === 'high' ? 75 : ghost_risk === 'mid' ? 50 : 25);
  const reasons = Array.isArray(out.reasons) ? out.reasons.filter((r) => typeof r === 'string').slice(0, 5) : [];
  return {
    mode: 'review_draft',
    verdict, burden, burden_level, ghost_risk, ghost_score,
    comment: str(out.comment).slice(0, 200),
    suggestions: { plain, soft, humor },
    reasons, source: 'ai'
  };
}
```

- 모델이 `burden` 과 `burden_level` 을 불일치하게 줘도 서버가 `burden` 기준으로 다시 계산합니다.
- `suggestions` 3톤이 하나라도 비면 422 → 앱은 로컬 폴백으로 전환합니다.

### 5-5. 요청·응답 예시 (그대로 테스트 가능)

```http
POST /analyze
Content-Type: application/json

{"mode":"review_draft","draft":"내일 시간 돼? 답장 좀 줘","relation":"opener","lang":"ko"}
```

```json
200 OK
{
  "mode": "review_draft",
  "verdict": "risky",
  "burden": 4,
  "burden_level": "high",
  "ghost_risk": "high",
  "ghost_score": 70,
  "comment": "재촉하는 듯한 표현이 있어요. 상대가 편할 때 답할 수 있게 여지를 남겨 주세요.",
  "suggestions": {
    "plain": "내일 시간 되면 답 주세요.",
    "soft": "안녕하세요! 내일 시간 괜찮으실 때 편하게 답 주세요.",
    "humor": "내일 시간 될 때 답 주셔도 돼요. 저는 느긋하게 기다리는 편이에요."
  },
  "reasons": ["pushy"],
  "source": "ai"
}
```

기존 요청은 그대로 동작합니다(회귀 없음):

```json
{"mode":"text","text":"오늘 바빠서 못 갈 것 같아요, 담주에 봐요","lang":"ko"}
→ {"plain":"...","soft":"...","humor":"...","reading":"...","temperature":55,"source":"ai"}
```

---

## 6. 오프라인 · 오류 시 로컬 규칙 기반 폴백 알고리즘

### 6-1. 실행 조건

- 빌드에 AI 주소가 없음(오프라인 빌드) · 사용자 미동의 · 네트워크 단절 · HTTP 4xx/5xx · 응답 JSON 파싱 실패 · **4초 타임아웃**
- 컴파일 참조 구현: `optional/DraftReviewFallback.kt` (순수 Kotlin, Android API 0개, 네트워크 0, 입력 원문 저장 0). 앱에서는 `ReviewResult` 데이터 클래스 하나로 AI/오프라인 결과를 같은 모양으로 받으면 됩니다.
- 응답은 §4 스키마와 동일하며 `source:"offline"` 으로 표시합니다.

### 6-2. 특징(feature) 추출

초안을 공백 정리 후 문장 단위(`.` `?` `!` `~` `\n`)로 나눕니다. `charCount` = 공백 제외 글자 수.

| 코드 | 판정 규칙 | 부담도(가중) | 읽씹 점수(가중) |
|---|---|---|---|
| `too_long` | 글자(공백 제외) > 80 **또는** 문장 수 ≥ 4 | +1.0 | +12 |
| `many_questions` | `?`/`？` 개수 ≥ 3 → +1.0 · 정확히 2개 → +0.5 | +1.0 / +0.5 | +12 × min(개수, 3) |
| `pushy` | 정규식 `(빨리\|당장\|지금\s*당장\|왜\s*답\|왜\s*안\|언제\s*답\|답장\s*좀\|답\s*좀\|봤어\|읽었어\|전화해\|꼭\|반드시\|기다려\|몇\s*번)` 매치 수 | +1.2 × min(매치, 3) | +18 × min(매치, 2) |
| `stiff` | 어미 `(합니다\|습니다\|하십시오\|바랍니다\|요청드립니다\|회신\|귀하\|본인)` 포함 | +0.5 | – |
| `mixed_speech` | 문장 끝이 존댓말 어미(`요·세요·습니다·입니다·까요·어요·아요·해요`)인 문장과 반말 어미(`야·어·아·지·자·냐·니·게·래·거든·잖아`)인 문장이 **둘 다** 존재 | +1.0 | +8 |
| 반복 문장부호 | `??` 또는 `!!` 존재 | +0.8 | +8 |
| `no_hook` | 질문 0개 **이고** 선택지·여유 표현(`혹시·괜찮·어때·볼래·갈래·할래·있어·있으세요·주세요·주면·좋겠`) 없음 | – | +10 |
| 인사 | `안녕` 포함 | −0.4 | −5 |
| 여유 표현 | `혹시·편하실 때·편할 때·바쁘시면·괜찮으면·부담` 중 1개 이상 | −0.4 | −6 |
| 길이(중간) | `charCount > 50` | – | +8 |

### 6-3. 점수 · 배지 변환

```text
burden_raw = 1.5 + Σ(부담 가중치)               # 최소 1.0 로 clamp
burden     = clamp(1, 5, round(burden_raw))
burden_level = low(1~2) | mid(3) | high(4~5)

ghost_score = clamp(0, 100, 20 + Σ(읽씹 가중치))
ghost_risk  = low(<35) | mid(35~59) | high(≥60)

verdict:
  risky ← pushy ≥ 1 이고 burden ≥ 3, 또는 burden ≥ 4, 또는 ghost_risk = high
  dry   ← (위가 아닐 때) burden = 3, 또는 stiff, 또는 mixed_speech, 또는 no_hook, 또는 ghost_risk = mid
  ok    ← 그 밖
reasons  = [pushy, many_questions, mixed_speech, too_long, stiff, no_hook] 중 해당하는 것(우선순위 순)
comment  = draft_review_i18n_v24.json 의 fallbackComments[첫 reason 또는 all_ok][lang]
```

### 6-4. 고쳐 쓴 3톤 제안(결정적 변환)

1. **공통 정리**: 연속 공백 1칸, `??`/`!!` → `?`/`!` 1개, 앞뒤 공백 제거.
2. **압박 표현 치환**(plain 에 적용): `빨리 `·`당장 `·`지금 당장 ` 제거, `답장 좀`→`시간 될 때`, `왜 답장 안 해?`→`바쁜가 봐`, `언제 답해줄 거야`→`시간 될 때 답 주면 좋아` 등. 그 밖의 문장은 그대로 둔 채 **앞 2문장·80자** 로 자릅니다.
3. **soft**: 관계 묶음별 템플릿
   - 격식 묶음(`work`, `family`, `group`, `opener`, `some`): (이미 `안녕`이 없으면) `안녕하세요! ` + 핵심 1문장 + ` ` + 마무리 `바쁘시면 편하실 때 답 주세요.`(`work` 는 `편하실 때 말씀 주세요.`)
   - 반말 묶음(`friend`, `love`): (이미 `안녕`이 없으면) `안녕 ` + 핵심 1문장 + ` ` + 마무리 `시간 될 때 답 주면 돼.`
4. **humor**: 핵심 1문장 + 가벼운 마무리
   - 격식: `답장은 편하실 때 주셔도 돼요. 저는 느긋하게 기다리는 편이에요.`
   - 반말: `시간 될 때 답 주면 돼. 나는 기다리는 거 잘해.`
5. 세 제안이 같아지면(짧은 초안) plain 앞에 `혹시 `, soft 뒤에 `(바쁘시면 나중에요!)` 등을 붙여 **서로 다르게** 만듭니다. 비어 있는 값은 만들지 않습니다.

### 6-5. 폴백 동작 검증 예시 (참조 구현 `optional/DraftReviewFallback.kt` 로 실측)

| 초안 | relation | verdict | burden | ghost_risk (score) | reasons |
|---|---|---|---|---|---|
| `내일 시간 돼?` | opener | `ok` | 2 (low) | low (32) | `all_ok` |
| `왜 답장 안 해? 바빠?` | friend | `risky` | 3 (mid) | high (62) | `pushy` |
| `안녕하세요. 어제 모임 관련해서 연락드립니다. 혹시 이번 주 금요일 저녁에 시간 괜찮으실까요? 가능하시면 알려주세요.` | opener | `dry` | 2 (low) | mid (41) | `too_long` |
| `안녕하세요! 나 내일 갈게` | friend | `dry` | 2 (low) | low (33) | `mixed_speech`, `no_hook` |
| `안녕하세요! 혹시 이번 주말에 시간 괜찮으세요? 편하실 때 답 주세요.` | opener | `ok` | 1 (low) | low (21) | `all_ok` |
| `그냥 연락해봐` | friend | `dry` | 2 (low) | low (30) | `no_hook` |

---

## 7. 앱 UI 연결 지점 (라벨은 `draft_review_i18n_v24.json` · `I18n.kt`)

| UI | UiStrings 키 | ko 예시 |
|---|---|---|
| 탭/칩 이름 | `draftReviewTab` | 초안 검수 |
| 입력 힌트(placeholder) | `draftReviewPlaceholder` | 보내려는 문장을 적어 보세요 |
| **키보드 마이크 안내 한 줄** | `draftReviewMicHint` | 키보드 마이크를 눌러 말로 입력해 보세요 |
| 관계 선택 제목 | `draftReviewRelTitle` | 보내는 상대 |
| 검수 실행 버튼 | `draftReviewSubmit` | 초안 검수하기 |
| 결과 — 부담도 | `draftReviewBurden` | 부담도 |
| 결과 — 읽씹 위험 | `draftReviewGhost` | 읽씹 위험 |
| 결과 — 판정 | `draftReviewVerdict` | 판정 |
| 배지 ok / dry / risky | `draftReviewVerdictOk` / `…Dry` / `…Risky` | ✅ 그대로 보내도 OK / ⚠️ 조금 딱딱·건조 / ❗ 오해·부담 소지 |
| 부담도·위험 수준 | `draftReviewLevelLow` / `Mid` / `High` | 낮음 / 보통 / 높음 |
| 결과 — 한 줄 코멘트 | `draftReviewComment` | 한 줄 코멘트 |
| 결과 — 수정 제안 | `draftReviewSuggestions` | 수정 제안 |
| 오프라인 표시 | `draftReviewOfflineNote` | 오프라인 간이 검수 결과예요 |
| 빈 입력 안내 | `draftReviewEmpty` | 검수할 문장을 먼저 적어 주세요 |

- 관계 선택 칩은 기존 `relLabels` 8종(work·some·love·friend·family·group·season→제외, opener 포함)을 그대로 재사용합니다.
- 수정 제안 3장은 기존 `AiReplyRow`/복사·공유 패턴을 재사용하면 됩니다.
- **마이크**: 앱은 녹음하지 않습니다. `draftReviewMicHint` 문구만 입력칸 아래에 표시합니다(키보드 앱 자체의 마이크 버튼 이용 안내). 권한 추가 0개.

---

## 8. 개인정보 · 안전

- 전송: 초안 텍스트 + 관계 코드 + 언어 코드뿐. 기존 AI 분석 동의 팝업을 그대로 거칩니다.
- 서버: 기존 `/analyze` 와 동일하게 본문을 로그·저장하지 않고 `cache-control: no-store`.
- 금지: 초안을 이유로 개인 식별 정보(이름·회사·번호)를 추측하거나 코멘트에 넣지 않도록 프롬프트에 명시하지 않아도 기존 원칙("사람 이름·회사명 같은 개인 식별 정보는 추측하지 않는다")을 같은 문장으로 추가 권장.
- 문구·예시·코멘트에 특정 메신저 서비스 상표명을 쓰지 않습니다("메신저", "채팅", "스토리" 같은 일반 표현만).
