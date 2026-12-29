# proxy/ — AI 프록시 (Cloudflare Workers 무료 티어) · 12개국어 글로벌 버전

앱(APK/AAB)에는 **API 키가 절대 들어가지 않습니다.** 앱은 이 워커 주소만 알고, 워커가 `GEMINI_API_KEY` 시크릿으로 Google Gemini API를 대신 호출합니다.
- 기본 모델: **`gemini-3.5-flash-lite`** (`env.GEMINI_MODEL`로 변경 가능)
- 폴백 모델: **`gemini-3.1-flash-lite`** (`env.GEMINI_FALLBACK_MODEL`로 변경 가능)

## 배포 순서 (5분)
```bash
npm i -g wrangler
wrangler login
cd proxy
wrangler secret put GEMINI_API_KEY      # Gemini API 키를 시크릿으로만 저장 (코드·깃허브에 넣지 않음)
wrangler deploy                         # 예: https://reply-note-proxy.<계정>.workers.dev
```
- Gemini API 키 발급: Google AI Studio → API 키 생성. (무료 사용 한도가 있으니 대시보드에서 사용량 확인)
- 모델을 바꾸고 싶으면 `wrangler.toml`의 `[vars]`에서 `GEMINI_MODEL` / `GEMINI_FALLBACK_MODEL`을 주석 해제해 수정하거나 Cloudflare 대시보드 → Variables에 추가하세요.
- `GEMINI_API_KEY`는 `[vars]`가 아니라 **시크릿**으로만 넣습니다.
- 공개 전 Cloudflare 대시보드 → Security → Rate limiting 규칙으로 요청 수 제한을 하나 걸어 두는 것을 권장합니다(워커 코드는 인스턴스별 메모리 제한만 수행).

## 모델·재시도 정책
| 상황 | 동작 |
|---|---|
| 정상 | `GEMINI_MODEL`(기본 `gemini-3.5-flash-lite`) 호출 |
| 업스트림 `503` | **0.8~1.5초 백오프로 1회 재시도**(같은 모델) → 그래도 실패하면 `GEMINI_FALLBACK_MODEL`(기본 `gemini-3.1-flash-lite`)로 1회 전환 |
| 업스트림 `429` | **같은 모델 반복 재시도 금지** — 곧바로 폴백 모델 1회 전환, 폴백도 429면 오류 반환 |
| 그 밖의 오류(500·400 등) | 재시도 없이 `502 gemini_error` 반환 |
| 기본·폴백 모델이 같은 이름 | 폴백 중복 호출 없음(재시도만) |

## 12개국어 `lang` 파라미터
`/analyze`·`/reply` 요청 본문에 `lang`을 넣으면 워커가 Gemini 프롬프트에 출력 언어 지시를 넣습니다(답장 3안·`reading` 요약·추천 이유 모두 해당 언어, JSON 키는 영문 유지).

- 지원: `ko`(기본) · `en` · `ja` · `zh-CN` · `zh-TW` · `vi` · `th` · `id` · `es` · `fr` · `de` · `pt`
- `lang`이 없거나 비면 → `ko` (기존 한국어 앱과 그대로 호환)
- 지원 목록 밖의 값(예: `ru`) → `en` 폴백
- `en-US`·`zh-tw`·`pt-BR`·`in-ID` 같은 로케일 태그는 해당 언어 코드로 정규화(번체 지역은 `zh-TW`, 나머지 중국어는 `zh-CN`)

## 앱 빌드에 주소 연결
- **GitHub Actions:** 저장소 Settings → Secrets and variables → Actions → **Variables** 에 `AI_PROXY_BASE_URL` = `https://reply-note-proxy.<계정>.workers.dev` 추가 → 다음 빌드부터 앱 첫 화면의 `✨ AI로 분석하기` 버튼이 켜집니다.
- **로컬:** `AI_PROXY_BASE_URL=https://... ./gradlew :app:assembleDebug` (또는 Android Studio 실행 환경변수)
- 값이 비어 있으면 앱은 오프라인 모드(답장 120문구 + 대화 온도 진단)로만 동작하고 네트워크 호출을 전혀 하지 않습니다.

## 엔드포인트
| 경로 | 요청 | 응답 |
|---|---|---|
| `POST /analyze` | `{ "mode": "image"\|"text", "mimeType": "image/jpeg", "imageBase64": "...", "text": "...", "lang": "en" }` | `{ "plain", "soft", "humor", "reading", "temperature", "source": "ai" }` |
| `POST /reply` | `{ "relation", "situation", "incomingText", "lang": "ko" }` | `{ "plain", "soft", "humor", "source": "ai" }` |
| 오류 | — | `{ "error": "...", "status"?: 업스트림 코드 }` (400/405/413/422/429/500/502) |

- `/analyze`는 `mode:"image"`면서 `text`도 같이 오면 **둘 다** Gemini에 보냅니다 — 이미지 파트 뒤에 `[사용자 추가 상황/메시지]` 라벨로 텍스트를 붙입니다. 텍스트만 있으면 `[상대 메시지]` 라벨로 보냅니다. 이미지·텍스트 둘 다 비면 `400 empty_input`.

## 개인정보 원칙
- 요청 본문(캡처 이미지·대화 문장)은 메모리에서만 처리하며 **로그·저장하지 않습니다(휘발 처리).**
- 응답에는 `cache-control: no-store`를 붙입니다.
- CORS 헤더를 열지 않아 브라우저 웹페이지가 이 프록시를 마음대로 부를 수 없습니다(Android 앱 전용).
- 앱은 캡처를 기기에서 최대 1600px JPEG로 줄여 보내고, 결과가 오면 화면 상태(캡처·문장)도 즉시 비웁니다.

## 로컬 검산
```bash
node proxy/worker.test.mjs        # 또는 node --test proxy/worker.test.mjs
node --check proxy/worker.js
```
`worker.test.mjs`는 Gemini 호출(fetch)을 가짜 응답으로 바꿔 라우팅·검증·정규화·`lang` 정규화/프롬프트 반영·503 재시도+폴백·429 반복 금지를 확인합니다.
