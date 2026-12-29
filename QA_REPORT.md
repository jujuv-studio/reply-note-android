# QA 검증 보고서 — `뭐라 답하지` 안드로이드 · 12개국어 글로벌 + 5개국어 오프라인 폴백(v2)

작성일: 2026-12-29 (v2 오프라인 폴백 추가) · 대상: `reply-note-android/` (앱 1.0.0 · proxy/worker.js · i18n/I18n.kt · assets/reply_data_i18n.json)

## 0. 먼저 밝힐 점 — 실제 APK 컴파일은 하지 않았습니다
이 작업 환경에는 **Android SDK·Gradle이 없어 `assembleDebug`/`bundleRelease`를 실행하지 못했습니다.**
따라서 아래는 전부 **정적 검증 + 워커 로직 실행 검증 + 임시 Kotlin 컴파일러 비UI 코어 컴파일/JVM 실행 검증(§6-3)** 결과이며, 실제 APK 컴파일·설치 동작은 GitHub에 push한 뒤 Actions 첫 빌드에서 확인해야 합니다.
컴파일 오류가 나오면 Actions 로그의 첫 오류 메시지를 그대로 회신해 주시면 바로 고치겠습니다.
(워커 테스트는 Node v22.11.0을 내려받아 실제로 실행했습니다.)

## 1. 데이터 검증 — `python3 scripts/validate_data.py` → **25 PASS / 0 FAIL**
- 최상위 키 8개 일치: `meta, rels, tones, items, channels, temperature, principles, readTips`
- 문구 **120개**(한국어 원본 그대로 보존·변경 없음) · 3톤 `short/soft/witty` **40/40/40** · 관계별 `work/some/love/friend/family/group` 18씩 + `season` 12
- (관계·상황·톤) 중복 0 · (관계·상황) 칸 40개 모두 3톤 완비 · 문구 id 중복 0 · 빈 문구 0
- 온도 진단: 체크리스트 8항목 · 가중치 `[+18,+14,+10,+8,-12,-18,-10,-14]` · `base_score 50` · `clamp [0,100]` · 구간 5개 · 텍스트 규칙 7개 id 일치 · `extra_pack`
- 채널 팁 4개 · 6원칙 · readTips 구성 확인
- **JSON 키 56개 전부 `Models.kt` 프로퍼티 또는 `@SerialName`에 매핑**
- 데이터 내 타사 상표·`내년` 표현 **0건**

## 2. 권한·매니페스트 검증 — `python3 scripts/audit_permissions.py` → **17 PASS / 0 FAIL**
- app 매니페스트 XML 파싱 성공
- **`<uses-permission>` 은 일반 권한 `android.permission.INTERNET` 1건뿐** — 런타임(위험)·민감 권한 0개 유지
- 서비스·리시버·프로바이더 **0건** · `android:category` 오타 0 · intent-filter 3개(LAUNCHER · SEND image/* · SEND text/plain)
- `allowBackup=false` · `package` 속성 없음(namespace 사용) · `settings.gradle.kts` 활성 include `[":app"]`
- app/·ime/ 코드·매니페스트에서 금지 토큰 18종 **0건**
- GitHub Actions 워크플로에 `assembleDebug` · `bundleRelease` · `upload-artifact` 포함 · `assets/reply_data.json` · `assets/reply_data_i18n.json` 동봉

## 3. AI 프록시 워커 검증 — `node proxy/worker.test.mjs` → **60 PASS / 0 FAIL** (Node v22.11.0 · `node --test proxy/worker.test.mjs`도 1/1 pass, `node --check` 문법 통과)
Gemini API 호출(fetch)은 가짜 응답으로 바꿔(모킹) 워커 로직만 실행 검증했습니다.
- **기존 동작 유지(18)**: GET /analyze 405 · POST /nope 404 · 키 미설정 500 · /analyze 텍스트 3톤 정규화·reading·temperature·source · cache-control no-store · 키는 `x-goog-api-key` 헤더로만 · 이미지 inline_data Base64 · 빈 3톤 422 · 8MB 초과 413 · /reply 3톤만 · 빈 입력 400 · 잘못된 JSON 400 · ```json 펜스 제거 + temperature 클램프
- **`lang` 정규화(8)**: 없음/빈 값→`ko` · 지원 12개국어 그대로 · 대소문자 무시 · 로케일 태그(en-US·pt-BR·vi_VN·ja-JP) · zh 변형(번체 지역/Hant→`zh-TW`, 그 외 `zh-CN`) · in/id→`id` · 목록 밖 값(ru, xx-YY) → `en` 폴백
- **시스템 프롬프트 언어 지시(10)**: en → English 지시 + 읽을 수 없을 때 문구 영어 · ja → 日本語(Japanese)+일본어 문구 · zh-TW(이미지) → 繁體中文 · pt-BR → Português · ru → en 폴백 지시 · 프롬프트가 요약·추천 이유까지 해당 언어로 지시 · /reply에도 lang 반영(de) · lang 생략 시 한국어 지시
- **모델 기본값·폴백(6)**: 기본 `gemini-3.5-flash-lite` · `env.GEMINI_MODEL` 지정 우선 · 폴백 기본 `gemini-3.1-flash-lite` · `env.GEMINI_FALLBACK_MODEL` 지정 시 그 모델 · 기본→폴백 순서
- **503(8)**: `backoffDelay` 0.8~1.5초(난수 200회 검증) · 503 → 같은 모델 1회 재시도 성공(실측 간격 1.2초대) · 503 지속 → 재시도 후 폴백 모델로 1회, 총 3회 호출 · 폴백도 503이면 502 `gemini_error`(status 503) · 기본·폴백 모델 동일 시 중복 호출 없음 · 재시도 중 네트워크 오류여도 폴백 전환
- **429(6)**: 429 → 재시도 없이 즉시 폴백 200(대기 0ms) · 기본 1회+폴백 1회 총 2회 · 429 지속 → 502 `gemini_error`(status 429) · 폴백 모델 동일 시 1회 호출 후 오류(반복 재시도 0)
- **기타(2)**: 500 → 재시도·폴백 없이 502 · 업스트림 네트워크 오류 → 502 `upstream_unreachable`

## 4. 12개국어 정적 검사 — `python3 scripts/validate_i18n.py` → **47 PASS / 0 FAIL**
- `i18n/I18n.kt`의 `UiStrings` 필드 **130키**를 12개국어가 빠짐없이 채움 — **키 누락 0 · 여분 키 0 · 빈 문구 0** (문자열 125 + 체크리스트 맵 8 + 5구간 라벨/해석/주의 각 5 + 관계 맵 7 = 언어당 155문구, **총 1,860문구**)
- printf 자리표시자(`%s`·`%d`·`%%`) 12개국어 순서·개수 일치
- `ko` 5구간 라벨이 원본 `reply_data.json`과 동일 · 모든 언어 5구간 문구 5개씩 · 체크리스트 8항목 · 관계 라벨 7개
- `Langs.SUPPORTED` = `proxy/worker.js` `SUPPORTED_LANGS` = `['ko','en','ja','zh-CN','zh-TW','vi','th','id','es','fr','de','pt']`
- 워커 기본/폴백 모델 상수(`gemini-3.5-flash-lite` → `gemini-3.1-flash-lite`) · `env.GEMINI_FALLBACK_MODEL` 사용 · `LANG_NAMES`/`UNREADABLE_TEXT` 12개 언어 코드 존재
- `res/values*/strings.xml` **12개 로케일**(`values`(ko), `values-en`, `values-ja`, `values-zh-rCN`, `values-zh-rTW`, `values-vi`, `values-th`, `values-in`, `values-es`, `values-fr`, `values-de`, `values-pt`) XML 파싱 성공 + `app_name` 12개국어 서로 다른 번역
- **Kotlin·JS 18개 파일 중괄호·괄호 균형** (문자열·주석·정규식 리터럴 제외 후 검사)
- **PLAY_STORE_PACKAGE.md 글로벌 7개 마켓**(`ko`·`en`·`ja`·`zh-CN`·`zh-TW`·`vi`·`es`): 제목 ≤30자 · 짧은 설명 ≤80자 · 핵심 소개 ≤4000자, 표의 글자 수 표기와 실제 길이 일치, 기존 한국어 자세한 설명 1,330자 ≤ 4,000자
  - 앱 이름: ko 21/30 · en 28/30 · ja 18/30 · zh-CN 17/30 · zh-TW 17/30 · vi 27/30 · es 28/30
  - 짧은 설명: ko 49/80 · en 62/80 · ja 33/80 · zh-CN 32/80 · zh-TW 32/80 · vi 65/80 · es 74/80
- 12개국어 문구·스토어 문구에 **타사 상표 0건** · **비밀키/API 키 하드코딩 패턴 0건**
- v2 추가분(2-2절): `reply_data_i18n.json` 5개국어×15=75개 키·빈 값·중복 검사 + 앱 연동 정적 확인 10건 → 상세는 §6-1

## 5. 변경 사항 요약 (12개국어 글로벌 업그레이드)
1. `proxy/worker.js` — `/analyze`·`/reply` 요청의 `lang` 수용(기본 `ko`, 목록 밖 값은 `en` 폴백, 로케일 태그 정규화, 12개국어 그대로 수용). Gemini 프롬프트에 "답장 3안·reading 요약·추천 이유를 모두 해당 언어로, JSON 키는 영문 유지" 지시 + 읽을 수 없을 때 문구도 언어별. 기본 모델 `gemini-3.5-flash-lite`, 폴백 `env.GEMINI_FALLBACK_MODEL || 'gemini-3.1-flash-lite'`. **503 → 0.8~1.5초 백오프 1회 재시도 후 폴백 전환, 429 → 반복 재시도 금지(즉시 폴백 1회 또는 오류)**. (테스트 17 → 60 PASS)
2. `proxy/worker.test.mjs` — lang 정규화(8)·프롬프트 반영(10)·기본/폴백 모델(6)·503 재시도+폴백(8)·429 반복 금지(6)·기타 오류 테스트 추가.
3. `proxy/wrangler.toml` · `proxy/README.md` · `README.md` — 12개국어·`lang` 규칙·`GEMINI_FALLBACK_MODEL`·재시도 정책 문서화, 모델명 갱신(비밀키 하드코딩 금지 유지).
4. `app/.../i18n/I18n.kt` **신규** — `UiStrings`(130키) 12개국어 전체 UI 문구 + `Langs`(코드 정규화·원어 이름·`SUPPORTED`). 화면·엔진의 하드코딩 한국어 UI 문구를 전부 여기로 이동.
5. `app/.../data/Prefs.kt` — `lang()` 첫 실행 시 `Locale.getDefault()` 자동 매핑(한국어→ko·지원 언어→해당 코드·그 외 외국어→en) 후 `lang_code` 저장, `setLang(code)` 수동 변경 저장, `mapLocale(Locale)` 순수 함수.
6. `app/.../ai/GeminiReplyProvider.kt` — `/analyze`·`/reply` 본문에 `lang` 전달(`langProvider`).
7. `app/.../ui/Components.kt` — `AppHeader` 상단 바에 컴팩트 **🌐 언어 버튼**(`LangButton`) + 12개국어 선택 시트(`LanguageDialog`).
8. `app/.../ui/ReplyNoteApp.kt` · `HomeScreen.kt` · `FindScreen.kt` · `TipsScreen.kt` · `SavedScreen.kt` · `MainActivity.kt` — 모든 UI 문구를 `t: UiStrings`로 전환, 언어 상태·다이얼로그 연결. 오프라인 진단 결과는 5구간 이름·해석·주의·체크리스트·배지·면책까지 선택 언어로 표시(한국어 120문구·팁 본문은 원본 그대로, 관계·톤 칩 라벨만 번역).
9. `app/.../engine/DiagnosisEngine.kt` — 관찰 포인트·체크 라벨·면책을 `UiStrings`로 출력(한국어 입력 판별 키워드 규칙은 그대로 보존).
10. `app/src/main/res/values-{en,ja,zh-rCN,zh-rTW,vi,th,in,es,fr,de,pt}/strings.xml` **신규 11개** + `values/strings.xml`(ko) — 런처 이름 `app_name` 12개국어.
11. `PLAY_STORE_PACKAGE.md` — 2-4절 **글로벌 마켓 문구**(ko·en·ja·zh-CN·zh-TW·vi·es 제목 ≤30자·짧은 설명 ≤80자·핵심 소개) 추가, 글자 수 Python 검산.
12. `scripts/validate_i18n.py` **신규** — 위 4장 검사를 재현하는 스크립트. `QA_REPORT.md` 갱신.

## 6. v2 — 5개국어 오프라인 실전 답장 폴백 검증 (추가)
### 6-1. `assets/reply_data_i18n.json` — 5개국어 × 15문구 = 75개
- 대상 언어 `en` · `ja` · `zh-TW` · `vi` · `es` (`meta.langs`), `meta.fallbackLang = "en"`, `meta.tones = ["short","soft","witty"]`
- 카테고리 5개 × 3문구: `unread_recovery`(읽씹 회복) · `soft_decline`(부드러운 거절) · `work_thanks`(직장/예의 감사) · `friend_checkin`(친구/가벼운 안부) · `some_flirt`(썸/호감)
- 항목 필드 `id` · `lang` · `category` · `tone` · `text` · `tip` — 75개 필수 키 누락 0 · 빈 값 0 · id 고유(규칙 `{lang}_{category}_{tone}`) · 같은 언어 안 문구·팁 중복 0
- 카테고리 라벨 5개국어 × 5카테고리 빈 값 0 (예: `unread_recovery` → “Recovering a left-on-read chat” / “既読スルー後の立て直し” / “已讀不回後重新開口” / “Nối lại sau khi bị bỏ đã xem” / “Retomar un chat visto sin respuesta”)
- 타사 상표 0건 · 비밀키/API 키 패턴 0건 · `meta.counts = {perLang:15, perCategory:3, total:75}`
- `scripts/validate_i18n.py` 2-2절에 위 검사 + 앱 연동 정적 확인 10건을 추가(25 → **47 PASS / 0 FAIL**)

### 6-2. 앱 연동
- `data/Models.kt`: `I18nReplyData` · `I18nMeta` · `I18nCounts` · `I18nCategory` · `I18nReplyItem` 스키마 추가 (기존 `reply_data.json` 키 56개 매핑은 변경 없음)
- `data/ReplyRepository.kt`: `fromAssets()` 가 `reply_data.json` + `reply_data_i18n.json` 을 읽음. 폴백 JSON 이 없거나 깨지면 빈 `I18nReplyData` 로 대체(크래시 0)
- `engine/ReplyEngine.kt`: `resolvedFallbackLang(lang)` — `ko` → 기존 한국어 120문구, `en`/`ja`/`zh-TW`/`vi`/`es` → 해당 언어 원어 폴백, `zh-CN`·`th`·`id`·`fr`·`de`·`pt` 및 목록 밖 코드 → **`en` 폴백**. `fallbackCategories()` · `fallbackItemsInCategory()` · `searchFallback()` · `categoryLabel()` · `i18nItemById()` · `fallbackCategoryFor(bandIndex, badge)` 추가. 폴백 데이터가 없으면 `usesFallback=false` → 한국어 120문구 화면 그대로
- `engine/DiagnosisEngine.kt`: `DiagnosisResult.fallbackCategory` 추가 — 배지 `unread` → `unread_recovery`, 구간 0~4 → `soft_decline` → `unread_recovery` → `friend_checkin` → `some_flirt` → `work_thanks`. 점수·가중치·규칙은 변경 없음
- `ui/FindScreen.kt`: 폴백 언어면 카테고리 칩 5개 · 검색 · 문구/팁 카드 · 즐겨찾기 · 복사/공유. `ko`는 기존 120문구 화면 그대로
- `ui/HomeScreen.kt`: 오프라인 진단 '다음 한 마디 3선'을 `replyEngine.fallbackItemsInCategory(lang, fallbackCategory)` 로 선택 언어 폴백 3선(+상황 팁) 표시. `ko`는 기존 구간별 3선 그대로
- `ui/SavedScreen.kt`: 폴백 문구 즐겨찾기도 저장함에 문구·팁과 함께 표시
- `ui/ReplyNoteApp.kt` · `MainActivity.kt`: `lang`·`replyEngine` 전달, `ReplyEngine(repository.data, repository.i18n)` 주입

### 6-3. Kotlin 컴파일·실행 검증 (임시 도구 · JVM)
- Kotlin 2.0.21 컴파일러 + JDK(JRE) 17 + kotlinx-serialization 1.7.3/coroutines 1.9.0 jar 로 **비UI 코어 6파일**(`I18n.kt`·`Models.kt`·`Prefs.kt`·`ReplyRepository.kt`·`ReplyEngine.kt`·`DiagnosisEngine.kt`) + 최소 Android stub **컴파일 성공**
- 그 코어로 JVM 실행 검증 **51 PASS / 0 FAIL**: `ko`→한국어 120문구(useFallback false·기존 find/search 정상) · 5개국어→원어 15문구·5카테고리×3톤·라벨 · `zh-CN`/`th`/`id`/`fr`/`de`/`pt`/`ru`→`en` 15문구 · `ja` 'コーヒー'·`en` 'coffee' 검색 · `i18nItemById` 즐겨찾기 · 카테고리 라벨 폴백 · `DiagnosisEngine` 읽씹→`unread_recovery`·0~100 구간 매핑 · 11개 비한국어 언어 오프라인 진단→폴백 3선 · 폴백 파일 없음/깨짐→크래시 없이 한국어 폴백
- 앱 전체 `.kt` 17파일 kotlinc 구문 검사: **syntax error 0** (남은 오류는 Android/Compose SDK 부재로 인한 unresolved reference 뿐)
- **`.apk`/`.aab` 미컴파일** — Compose UI 파일(FindScreen 등) 정식 컴파일은 GitHub Actions 첫 빌드에서 확인 필요

## 7. 남은 확인 (실기기·CI에서)
- [ ] GitHub Actions 첫 빌드(`assembleDebug`/`bundleRelease`) 성공 여부 — 로컬 컴파일 불가 환경이라 미검증 (특히 신규 `i18n/I18n.kt`·`LanguageDialog`·`t.metricsLine.format(...)` 컴파일 확인)
- [ ] 실기기에서 상단 🌐 언어 전환(12개국어) · 언어 선택 저장(재실행 후 유지) · 첫 실행 로케일 자동 매핑 확인
- [ ] 각 언어에서 AI 응답(reading·3톤)이 그 언어로 오는지, 동의 팝업·레이아웃 줄바꿈(독일어·태국어 등 긴 문구) 확인
- [ ] 워커 배포 후 실제 Gemini 3.5 Flash-Lite / 3.1 Flash-Lite 응답 품질·무료 한도 확인 (모델명이 실제 API에서 제공되는지 콘솔에서 확인)
- [ ] 오프라인 진단 기대값 표(원본 QA 4장)와 실기기 결과 대조 — 점수 로직은 변경 없음
- [ ] 실기기에서 언어별 오프라인 폴백 확인: `en`/`ja`/`zh-TW`/`vi`/`es` 원어 15문구, `zh-CN`·`th`·`id`·`fr`·`de`·`pt`→영어 폴백, `ko`→기존 한국어 120문구 그대로 · 오프라인 진단 3선 카테고리·팀 문구 표시·폴백 즐겨찾기 저장함 확인
