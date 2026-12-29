# 뭐라 답하지 — 안드로이드 · 12개국어 글로벌 + 5개국어 오프라인 폴백 (📸 대화 캡처 → AI 자동 분석·답장 + 오프라인 120문구·온도 진단)

토스 4호 `뭐라 답하지`(초간단 텍스트 0원판)와 자매 앱인 **안드로이드 '진짜 AI 캡처 자동판'**의 **12개국어 글로벌 버전**입니다.
첫 화면 최상단의 큰 **`📸 대화 캡처 올리기`** 버튼 하나로 시작합니다. (관계 칩·상황 칩 같은 메뉴 벽 없음)

| 구분 | 내용 |
|---|---|
| 앱 이름 | 뭐라 답하지 (패키지 `com.jujuv.replynote`, 버전 1.0.0) |
| 지원 언어 | **12개국어** — `ko`(기본) · `en` · `ja` · `zh-CN` · `zh-TW` · `vi` · `th` · `id` · `es` · `fr` · `de` · `pt` (첫 실행 시 기기 언어 자동 매핑, 상단 🌐 버튼으로 언제든 변경) |
| 첫 화면 | `📸 대화 캡처 올리기`(큰 버튼) + `💬 말 붙여넣기`(보조 버튼) |
| AI 캡처 판 | 캡처(Base64, 1600px JPEG) → Cloudflare Worker 프록시 → **Gemini 3.5 Flash-Lite Vision**(폴백 3.1 Flash-Lite) → 담백·부드럽게·유머 답장 3개 + 대화 온도. 응답은 화면 언어로 |
| 오프라인 폴백 | AI 서버 미설정·연결 실패·오프라인에서도 `reply_data.json` 120문구 + `DiagnosisEngine`(온도 진단)이 기기 안에서 즉시 동작. UI·안내·진단 문구는 12개국어. **비한국어 오프라인 답장 폴백 추가(v2)**: `reply_data_i18n.json`에 핵심 5개국어(`en`·`ja`·`zh-TW`·`vi`·`es`) 실전 답장 15문구씩(총 75개 · 5카테고리×3톤). `ko`는 기존 한국어 120문구 그대로, 그 외 지원 언어(`zh-CN`·`th`·`id`·`fr`·`de`·`pt`)는 `en` 폴백으로 자동 대체 |
| 권한 | 런타임(위험) 권한 **0개** · 일반 권한 `INTERNET` 1개만 · 접근성/오버레이/알림/저장소 전체 읽기 없음 |
| AI 동의 | `✨ AI로 분석하기` → **동의 팝업**에서 '동의하고 분석'을 누른 경우에만 전송. 전송 직후 앱 화면에서도 캡처·문장 즉시 삭제(휘발) |
| 빌드 | GitHub Actions 무료 빌드(`.github/workflows/build-apk.yml`) → `.apk` / `.aab` 자동 생성 (Android Studio 불필요) |

## 1. 프로젝트 구조
```text
reply-note-android/
├─ .github/workflows/build-apk.yml   # GitHub에 push하면 APK(debug)·AAB(release) 자동 빌드·업로드
├─ settings.gradle.kts               # include(":app") 만 활성 · include(":ime")는 주석(2단계)
├─ build.gradle.kts / gradle.properties / .gitignore
├─ README.md
├─ PLAY_STORE_PACKAGE.md             # 스토어 문구·글로벌 7개 마켓(ko/en/ja/zh-CN/zh-TW/vi/es) 제목·짧은 설명·핵심 소개·Data Safety 2안·체크리스트
├─ PRIVACY_POLICY.md                 # 공개 URL에 올릴 개인정보처리방침 전문
├─ IME_DESIGN.md                     # 2단계 AI 키보드 IME 설계 메모
├─ QA_REPORT.md                      # 검증 결과(JSON 스키마·권한 0건·워커 테스트·12개국어 검사·미컴파일 고지)
├─ proxy/                            # AI 프록시 (Cloudflare Workers 무료 티어)
│  ├─ worker.js                      #   POST /analyze(이미지·텍스트·lang), POST /reply — API 키 하드코딩 금지
│  │                                 #   기본 gemini-3.5-flash-lite · 503 백오프 1회 재시도 후 폴백 gemini-3.1-flash-lite · 429 반복 재시도 금지
│  ├─ wrangler.toml · package.json · README.md · worker.test.mjs
├─ scripts/
│  ├─ validate_data.py               # reply_data.json ↔ Models.kt 스키마·카운트 검산
│  └─ audit_permissions.py           # 매니페스트 권한·intent-filter 오타·금지 토큰 검사
├─ app/
│  ├─ build.gradle.kts               # compileSdk 35 / targetSdk 35 / minSdk 26 · AI_PROXY_BASE_URL 주입
│  ├─ proguard-rules.pro
│  └─ src/main/
│     ├─ AndroidManifest.xml         # INTERNET 1개 · LAUNCHER + SEND image/* + SEND text/plain
│     ├─ assets/reply_data.json      # 확정 120문구 + 진단 규칙 + 채널 팁 + 6원칙 + 읽씹 팁 (한국어 원본 보존)
│     ├─ assets/reply_data_i18n.json # v2: 5개국어(en·ja·zh-TW·vi·es) 오프라인 실전 답장 폴백 75문구 (5카테고리×3톤)
│     ├─ java/com/jujuv/replynote/
│     │  ├─ MainActivity.kt          # 공유 수신(image/*, text/plain)·Photo Picker URI·클립보드 1탭
│     │  ├─ i18n/I18n.kt             # 12개국어 UI 문구 130키(UiStrings) + Langs(코드 정규화·원어 이름)
│     │  ├─ ui/Theme.kt · Components.kt   # AppHeader·LangButton·LanguageDialog(🌐 언어 선택 시트)
│     │  ├─ ui/ReplyNoteApp.kt       # 하단 4탭: 📸 홈 / 💬 답장 찾기 / 📌 채널·팁 / ★ 저장함 · 언어 상태
│     │  ├─ ui/HomeScreen.kt         # 첫 화면: 📸 캡처 · 💬 붙여넣기 · AI 동의 팝업 · AI/오프라인 결과(언어별 폴백 3선) · 간편 체크
│     │  ├─ ui/FindScreen.kt         # 120문구 관계·상황·3톤·초성 검색·[○○○] 빈칸 / 비한국어는 5개국어 폴백 카테고리·검색·팁 카드
│     │  ├─ ui/TipsScreen.kt         # 4채널 팁·6원칙·읽씹 대처
│     │  ├─ ui/SavedScreen.kt        # 즐겨찾기·최근 진단(최대 12건)
│     │  ├─ engine/ReplyEngine.kt    # 오프라인 3톤·검색·빈칸 + 언어별 폴백(resolvedFallbackLang·fallbackCategories) + OptionalAiReplyProvider 인터페이스
│     │  ├─ engine/DiagnosisEngine.kt# 웹 버전 computeTemp()와 같은 규칙·가중치 이식 (안내 문구는 UiStrings, 결과에 fallbackCategory 연결)
│     │  ├─ ai/GeminiReplyProvider.kt# /analyze·/reply 호출 어댑터 (키 없음, 요청 본문에 lang 전달)
│     │  ├─ data/Models.kt · ReplyRepository.kt · Prefs.kt  # Prefs: 언어 첫 실행 자동 매핑 + 수동 변경 저장
│     │  └─ util/CaptureEncoder.kt   # 캡처 → 최대 1600px JPEG 바이트(휘발)
│     └─ res/                        # strings(기본 ko) + values-{en,ja,zh-rCN,zh-rTW,vi,th,in,es,fr,de,pt} · colors·themes·adaptive icon + mipmap PNG 5종
└─ ime/                              # [2단계 확장용 · 1단계 빌드 미포함] InputMethodService 골격 + README
```

## 2. 12개국어 지원
- **지원 코드:** `ko`(기본) · `en` · `ja` · `zh-CN` · `zh-TW` · `vi` · `th` · `id` · `es` · `fr` · `de` · `pt`
- **첫 실행 자동 매핑(`Prefs.lang()`):** 기기 `Locale.getDefault()` 기준 — 한국어→`ko`, 지원 언어→해당 코드, 그 밖의 외국어→`en`. 결과는 `lang_code`로 저장됩니다.
- **수동 전환:** 모든 화면 상단 바 오른쪽의 컴팩트 **🌐 버튼** → 12개국어 시트(`LanguageDialog`)에서 고르면 `Prefs.setLang()`이 저장하고 즉시 다시 그립니다.
- **AI 응답 언어:** `GeminiReplyProvider`가 `/analyze`·`/reply` 본문에 `lang`을 실어 보내고, 워커가 Gemini 프롬프트에 "답장 3안·`reading` 요약·추천 이유를 모두 이 언어로" 지시를 넣습니다.
- **문구 관리:** `app/src/main/java/com/jujuv/replynote/i18n/I18n.kt`의 `UiStrings`(130키 × 12언어 = 1,860문구). 필드에 기본값이 없어 한 언어라도 빠지면 컴파일이 막히도록 설계했습니다.
- **리소스:** `res/values/strings.xml`(기본 `ko`)와 `values-en`·`values-ja`·`values-zh-rCN`·`values-zh-rTW`·`values-vi`·`values-th`·`values-in`(`id`)·`values-es`·`values-fr`·`values-de`·`values-pt`에 런처 이름(`app_name`)을 12개국어로 둡니다.
- **콘텐츠:** 오프라인 `reply_data.json`의 한국어 120문구·팁 원문은 그대로 보존합니다(변경 없음). UI 라벨·버튼·안내·진단 체크리스트·5구간 이름/해석/주의·면책 문구는 12개국어로 표시됩니다.
- **비한국어 오프라인 답장 폴백(v2):** `reply_data_i18n.json`의 핵심 5개국어(`en`·`ja`·`zh-TW`·`vi`·`es`) 실전 답장 15문구씩(총 75개)으로 표시합니다.
  - 카테고리 5개 × 3문구(톤 `short` 담백 / `soft` 부드럽게 / `witty` 유머): `unread_recovery`(읽씹 회복) · `soft_decline`(부드러운 거절) · `work_thanks`(직장/예의 감사) · `friend_checkin`(친구/가벼운 안부) · `some_flirt`(썸/호감). 각 문구에 `id`·`lang`·`category`·`tone`·`text`·`tip`(짧은 상황 팁).
  - `ko` → 기존 한국어 120문구(`reply_data.json`) 그대로 · `en`/`ja`/`zh-TW`/`vi`/`es` → 해당 언어 원어 폴백 · `zh-CN`·`th`·`id`·`fr`·`de`·`pt`(그 외) → **`en` 폴백** · 폴백 파일이 없거나 깨져도 앱 크래시·빈 화면 없이 한국어 120문구로 안전하게 대체.
  - **답장 찾기:** 폴백 언어면 카테고리 칩 5개 + 검색 + 문구/팁 카드 + 즐겨찾기(저장함). `HomeScreen` 오프라인 진단의 '다음 한 마디 3선'은 `DiagnosisResult.fallbackCategory`(읽씹→읽씹 회복, 구간 0~4→거절·회복·안부·호감·감사)의 3문구를 선택 언어로 보여 줍니다.

## 3. AI 캡처 판 동작
1. **[📸 대화 캡처 올리기]** → Android Photo Picker(권한 없음)로 캡처 1장 선택. 다른 앱에서 캡처를 '공유'하면 `ACTION_SEND image/*`로 첫 화면에 바로 들어옵니다.
2. **[✨ AI로 분석하기]** → **동의 팝업**(무엇을 어디로 보내는지, 휘발 처리 고지) → `CaptureEncoder`가 기기에서 1600px JPEG로 줄여 Base64로 `/analyze` 전송(`lang` 포함).
3. 프록시(`proxy/worker.js`)가 `GEMINI_API_KEY` 시크릿으로 **Gemini 3.5 Flash-Lite**(기본) → 503이면 0.8~1.5초 백오프로 1회 재시도 → 그래도 실패하면 **Gemini 3.1 Flash-Lite**(폴백)를 호출해 `{plain, soft, humor, reading, temperature}` JSON만 돌려줍니다. 429는 같은 모델을 반복 재시도하지 않습니다.
4. 앱은 3톤 답장(복사·공유)과 대화 온도를 표시하고, **캡처·문장 상태를 즉시 비웁니다(휘발)**. 최근 진단에는 점수만 저장합니다.
5. AI 서버 주소가 비었거나 호출 실패 → **오프라인 폴백**: 붙여넣은 문장·간편 체크로 `DiagnosisEngine`이 즉시 온도 진단 + 다음 한 마디 3선을 보여주고, `답장 120문구에서 더 고르기`로 이동합니다.

### AI 프록시 주소·환경변수 (선택)
- 기본 빌드는 `AI_PROXY_BASE_URL=""` → **네트워크 호출 0 · 오프라인 전용**.
- GitHub: 저장소 **Settings → Secrets and variables → Actions → Variables** 에 `AI_PROXY_BASE_URL` = 워커 주소(`https://reply-note-proxy.<계정>.workers.dev`) 등록 → 다음 빌드부터 AI 버튼 활성화.
- 로컬: `AI_PROXY_BASE_URL=https://... gradle :app:assembleDebug`
- 워커 배포는 `proxy/README.md` (5분 · 무료 티어).
- **워커 환경변수(코드 기본값 있음):**
  | 변수 | 기본값 | 설명 |
  |---|---|---|
  | `GEMINI_API_KEY` | — (**시크릿 필수**) | `wrangler secret put GEMINI_API_KEY`로만 저장. 코드·APK·저장소·`[vars]`에 넣지 않습니다. |
  | `GEMINI_MODEL` | `gemini-3.5-flash-lite` | 기본 모델 |
  | `GEMINI_FALLBACK_MODEL` | `gemini-3.1-flash-lite` | 503 재시도 실패 후 / 429 즉시 전환할 폴백 모델 |
- **비밀키 하드코딩 금지:** 저장소 어디에도 실제 키가 없습니다. `worker.test.mjs`의 `test-key-not-real`은 모킹용 가짜 값입니다.

## 4. 빌드 방법 (Android Studio 없이)
1. 이 폴더를 GitHub 저장소에 push (`.github/workflows/build-apk.yml` 포함).
2. **Actions → Build Android APK & AAB** 자동 실행 → 완료 후 **Artifacts**
   - `reply-note-debug-apk` → `app-debug.apk` (폰에 설치해 테스트)
   - `reply-note-release-aab` → `app-release.aab` (Play Console 업로드)
3. (선택) 업로드 키 서명: Actions **Secrets** 에 `RELEASE_KEYSTORE_BASE64`, `RELEASE_KEYSTORE_PASSWORD`, `RELEASE_KEY_ALIAS`, `RELEASE_KEY_PASSWORD`. 없으면 릴리스 AAB는 디버그 키로 서명됩니다.
4. 로컬 Android Studio를 쓸 경우: 저장소 폴더를 열고 Gradle Sync(JDK 17 · Gradle 8.9+). Gradle wrapper 파일은 동봉하지 않았고 CI가 `gradle/actions/setup-gradle@v4`로 Gradle 8.9를 설치합니다.

**버전 조합:** AGP 8.7.3 · Gradle 8.9 · Kotlin 2.0.21(compose·serialization 플러그인 포함) · Compose BOM 2024.12.01 · compileSdk 35 · targetSdk 35 · minSdk 26 · JDK 17.

## 5. 검증
로컬 SDK(Java·Android SDK)가 없는 환경이라 **실제 APK 컴파일은 수행하지 않았습니다.** 대신 정적 검증을 모두 통과했습니다(상세: `QA_REPORT.md`).
```bash
python3 scripts/validate_data.py      # 25 PASS / 0 FAIL  (JSON 120문구·스키마 56키 ↔ Models.kt)
python3 scripts/audit_permissions.py  # 17 PASS / 0 FAIL  (INTERNET 1개 외 권한 0 · intent-filter 오타 0 · 금지 토큰 0 · assets 2종 동봉)
node proxy/worker.test.mjs            # 60 PASS / 0 FAIL  (라우팅·검증·정규화 + lang 12개국어 + 503 재시도/폴백 + 429 반복 금지, Gemini 호출은 모킹)
python3 scripts/validate_i18n.py      # 47 PASS / 0 FAIL  (12개국어 키 누락 0 · reply_data_i18n.json 5개국어×15=75 키·빈 값·중복 0 · 앱 연동 10건 · strings.xml 12개 로케일 · PLAY_STORE 글자 수)
```

## 6. 주의
- 타사 메신저·SNS 상표(카카오톡·인스타그램 등)는 문구·데이터·번역 어디에도 넣지 않았습니다.
- 진단·AI 답장은 참고용이며 관계·상대 속마음을 단정하지 않습니다.
- Play 스토어 문구·글로벌 7개 마켓 문구·Data Safety A/B안·12명×14일 테스터 체크리스트는 `PLAY_STORE_PACKAGE.md`에 있습니다.
