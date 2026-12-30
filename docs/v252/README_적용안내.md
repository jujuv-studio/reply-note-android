# ✨ 뭐라 답하지 v2.5.2 — 통합 입력창(`[ + ]` · 글 · `[ 🎙️ ]` · `[ 분석하기 ]`), 딱 1개 화면 통합

기준: 누적 최신본 = `reply_note_android_global_v2` + `top5_fix` + `sfx_patch` + `v24_patch` + `v25_draft_review` + **`v25_1_draft_review`**.
대상: `jujuv-studio/reply-note-android` **v2.5.2 패치** — 이번에는 **`뭐라 답하지` 홈 한 화면만** 바뀝니다.

> [사용자 직접 UX 지시]
> "우리 대화창에도 보면 플러스 버튼이 있고 누르면 사진 올리기, 글 적기, 또 마이크 버튼 다 있잖아. 그거 3개 다 있는데 왜 따로따로 해야 돼?"
> "캡처나 말 넣어 주세요, 그러면 되는 거 아니야? 그럼 캡처도 넣고 말도 넣고."

## 0. v2.5.2 에서 바뀐 것 (한눈에)

1. **분리된 큰 버튼 2개 → 통합 입력창(`UnifiedComposerCard`) 하나로 교체** — `뭐라 답하지` 홈(왼쪽 탭) 최상단
   - 기존: 큰 `대화 캡처 올리기` 버튼 카드 + 별도 `말 붙여넣기` 접이식 카드 + 올린 캡처 미리보기 카드 + `AI로 분석하기` 버튼이 따로따로.
   - 지금: **우리 대화창 스타일의 단일 입력 카드 1개** 안에 —
     - **첨부 영역 (사진이 있을 때만 카드 상단):** 캡처 썸네일 미리보기(탭 → 전체화면 핀치 줌·더블탭 확대) + 작은 `×` 해제 버튼. **분석 결과가 나와도 그대로 유지!**
     - **입력창:** *"캡처를 올리거나 말을 적어 주세요 (둘 다 OK)"* 멀티라인 텍스트 입력(`pastedText` 상태 = `input` 그대로 사용 — 분석 후에도 유지!)
     - **하단 1줄 액션 바 (우리 대화창 스타일!):**
       - **`[ + ]` 원형 버튼** — 탭하면 기존 사진 선택기(Photo Picker · 권한 없음) 실행 (`onPickImage`). 글을 적는 중에도 함께 첨부 가능!
       - **`[ 🎙️ ]` 원형 버튼** — 기존 `RecognizerIntent.ACTION_RECOGNIZE_SPEECH` 호출 (**앱 자체 녹음 권한 0개!**) — 인식된 말을 입력창 텍스트 끝에 이어 붙임!
       - **`[ 분석하기 ]` 테라코타 Primary 버튼(`#C05C3E`)** — 사진만 · 글만 · 또는 **둘 다 동시에** `runAi()` 로 전송! (동의 팝업 → 사진+글 함께 전송 → AI 대화창)
2. **아래 보조 영역은 깔끔하게 유지** — 프라이버시 1줄 안내(`unifiedPrivacyNote`) · `오프라인으로 바로 진단하기` · `간편 체크로 직접 진단하기` · 면책 1줄. (AI 주소가 없는 빌드에서는 기존 `offlineBuildTitle` 안내 카드 그대로)
3. **기존 기능 100% 보존** — 결과 아래 **`AiChatSection`**(AI 대화창: 말풍선 스레드 · 빠른 칩 5종 · 1줄 입력바 · `🎙️` · `[전송]` · `[지우기]`/`[새로 분석]`) · `MoreRepliesButton` 1줄 고정 · `DraftReviewScreen`(`뭐라 보내지?`) · `Theme.kt`(`C. 에디토리얼 웜 크림`) · 연성체(`YeonSung`) 폰트 **모두 그대로**.
4. **변경 파일은 딱 2개** — `HomeScreen.kt` · `I18n.kt`(197키 = v2.5.1 190 + 신규 7). 나머지 앱 소스·자원·프록시(`proxy/worker.js` 등)는 **v2.5.1 과 바이트 동일(변경 0)**. `AndroidManifest.xml` 변경 0 · 신규 권한 0 · `worker.js` 재배포 불필요.

---

## 1. 파일별 적용 위치

| 이 폴더의 파일 | 저장소 적용 위치 | 구분 |
|---|---|---|
| `HomeScreen.kt` | `app/src/main/java/com/jujuv/replynote/ui/HomeScreen.kt` | **교체** — `UnifiedComposerCard`(통합 입력창) + `[ 🎙️ ]` RecognizerIntent 런처(`startComposerVoiceInput`) + 보조 영역 정리 |
| `I18n.kt` | `app/src/main/java/com/jujuv/replynote/i18n/I18n.kt` | **교체** — 190키 → **197키**(+7) × 12개국어 (기존 190키 값 변경 0) |
| `ReplyNoteApp.kt` | `app/src/main/java/com/jujuv/replynote/ui/ReplyNoteApp.kt` | **교체(변경 없음 — v2.5.1 과 바이트 동일)** |
| `GeminiReplyProvider.kt` | `app/src/main/java/com/jujuv/replynote/ai/GeminiReplyProvider.kt` | **교체(변경 없음 — v2.5.1 과 바이트 동일)** — 사진+글 동시 전송은 기존 계약(`mode:"image"` + `text`) 그대로 |
| `Theme.kt` | `app/src/main/java/com/jujuv/replynote/ui/Theme.kt` | **교체(변경 없음)** — `C. 에디토리얼 웜 크림` 팔레트 |
| `Components.kt` | `app/src/main/java/com/jujuv/replynote/ui/Components.kt` | **교체(변경 없음)** — `BigActionButton` 정의는 남겨 둠(다른 화면·호환용) |
| `DraftReviewScreen.kt` | `app/src/main/java/com/jujuv/replynote/ui/DraftReviewScreen.kt` | **교체(변경 없음)** — `뭐라 보내지?` 초안 검수 |
| `DraftReviewFallback.kt` | `app/src/main/java/com/jujuv/replynote/engine/DraftReviewFallback.kt` | **교체(변경 없음)** |
| `DraftReviewOnline.kt` | `app/src/main/java/com/jujuv/replynote/engine/DraftReviewOnline.kt` | **교체(변경 없음)** |
| `proxy/worker.js` | `proxy/worker.js` | **교체(변경 없음)** — v2.5.1 `refinement` 지원본 그대로 (재배포 불필요) |
| `proxy/worker.test.mjs` | `proxy/worker.test.mjs` | **교체(검증용 · 변경 없음)** |
| `res/font/yeon_sung.ttf` | `app/src/main/res/font/yeon_sung.ttf` | **신규(변경 없음)** — 연성(Yeon Sung) 정적 TTF |
| `licenses/YeonSung_OFL.txt` | (동봉 라이선스 — 앱 `res/` 밖에 보관) | 연성체 저작권 표기 + **SIL OFL 1.1** 전문 |
| `test/DraftReviewFallbackTest.kt` | (검증용, 앱 소스 아님) | 오프라인 검수 테스트 14예시 (변경 없음 · 197 PASS / 0 FAIL) |
| `test/DraftReviewFallbackTest_output.txt` | (검증용) | v2.5.2 재실행 결과 197 PASS / 0 FAIL |
| `test/worker_test_output.txt` | (검증용) | `node proxy/worker.test.mjs` 재실행 결과 70 PASS / 0 FAIL |
| `scripts/validate_v25.py` | (검증용) | **v2.5.2 통합 검증기** — `python3 scripts/validate_v25.py` |
| `diff_v251_to_v252.patch` | (증빙용) | v2.5.1 → v2.5.2 unified diff (HomeScreen.kt · I18n.kt · README · 검증기) |

**수정하지 않은 파일**: `MainActivity.kt` · `FindScreen.kt` · `TipsScreen.kt` · `SavedScreen.kt` · `Models.kt` · `Prefs.kt` · `ReplyRepository.kt` · `ReplyEngine.kt` · `DiagnosisEngine.kt` · `SfxPlayer.kt` · `CaptureEncoder.kt` · `build.gradle.kts` · `AndroidManifest.xml` · `res/values*` · `assets/*`.
→ **`AndroidManifest.xml` 변경 0 · 신규 권한 0.** (음성 입력은 AI 대화창·초안 검수와 같은 안드로이드 표준 `RecognizerIntent` 만 사용 — 앱 자체 녹음 API 0개)

---

## 2. 통합 입력창(`UnifiedComposerCard`) 화면 구성

```
┌──────────────────────────────────────────────────┐  CardBox: #FDFBF7 · 테두리 #E2DACD · radius 18dp
│ ┌──────────────────────────────────────────────┐ │  ① 첨부 영역 (사진이 있을 때만 카드 상단)
│ │  [ 캡처 썸네일 · 150dp · 탭 → 전체화면 핀치 줌 ] │ │     · 탭 → ZoomablePreviewDialog (핀치 1~4배 · 더블탭 2.5배)
│ │                      [탭해서 크게 보기]     [×] │ │     · 작은 × → clearCaptureOnly() (캡처·파생 결과·대화 기록만 정리 · 원문 유지)
│ └──────────────────────────────────────────────┘ │     · 분석 결과가 나와도 카드에 그대로 남습니다
│ ┌──────────────────────────────────────────────┐ │
│ │ 캡처를 올리거나 말을 적어 주세요 (둘 다 OK)    │ │  ② 멀티라인 입력창 (OutlinedTextField · minLines 3 · maxLines 6)
│ │                                              │ │     · placeholder = unifiedComposerPlaceholder
│ │                                        [×]   │ │     · 글이 있을 때만 작은 × (지우기 → clearAllRetained(scrollTop=false))
│ └──────────────────────────────────────────────┘ │     · 분석 후에도 원문 그대로 유지
│  [ + ]  [ 🎙️ ]                     [ 분석하기 ]   │  ③ 하단 1줄 액션 바 (우리 대화창 스타일!)
└──────────────────────────────────────────────────┘
  캡처·원문은 화면에만 남고 서버엔 저장되지 않아요 · [지우기] 또는 앱을 닫으면 사라져요   ← 프라이버시 1줄 안내(unifiedPrivacyNote)
  [ 오프라인으로 바로 진단하기 (기기 안 계산) ]        ← 보조 영역 그대로
  [ 간편 체크로 직접 진단하기 ]                       ← 보조 영역 그대로 (접기/펼치기)
  참고용 추정이며 …                                   ← 면책 1줄
```

- **`[ + ]` (44dp 원형 · `NavyChip` 배경 · `LineSoft` 테두리 · `PlusGlyph` 단색 벡터 플러스)** — 탭하면 `onPickImage()` → 기존 `ActivityResultContracts.PickVisualMedia`(Photo Picker · 저장소 권한 없음). 글을 적는 중에도 함께 사진을 첨부할 수 있습니다. 설명(`contentDescription`) = `unifiedAddPhoto`(`사진 추가`).
- **`[ 🎙️ ]` (44dp 원형 · `🎙️` · AI 대화창 마이크와 같은 스타일)** — `startComposerVoiceInput()`:
  - `RecognizerIntent.ACTION_RECOGNIZE_SPEECH` + `EXTRA_LANGUAGE_MODEL = FREE_FORM` + `EXTRA_LANGUAGE = feedbackRecognizerTag(lang)`(12개국어 로케일) + `EXTRA_PROMPT = t.unifiedVoicePrompt` + `EXTRA_MAX_RESULTS = 1`.
  - 결과(`EXTRA_RESULTS` 첫 항목)를 `input` 끝에 이어 붙입니다: `if (input.isBlank()) spoken else input.trimEnd() + " " + spoken` → `onInputChange(merged)`.
  - 음성 인식 앱이 없으면(`ActivityNotFoundException`) 기존 `t.draftReviewNoVoice` 안내 토스트. 앱 자체 녹음 API·녹음 권한 **0개**.
  - 설명(`contentDescription`) = `unifiedVoiceBtn`(`말로 입력`).
- **`[ 분석하기 ]` (높이 44dp · pill · 테라코타 Primary `#C05C3E`, 입력이 비면 `TerracottaTint` 톤, 진행 중이면 `unifiedAnalyzeBusy`)** — `onAnalyze`:
  - 입력이 비어 있으면 `t.toastNeedContent` 토스트.
  - 있으면 `consentForRegenerate = false` · `consentRefineNote = null` · `showConsent = true` → 동의 팝업 → `runAi()`.
  - `runAi()` 는 `usedText = input`, `usedImage = incomingImage` 를 **함께** `performAiAnalysis(...)` 에 넘기므로 **사진만 · 글만 · 둘 다** 모두 한 번에 분석됩니다. (`GeminiReplyProvider` 는 이미지가 있으면 `mode:"image"` + `text` 도 함께 전송 — v2.5.1 계약 그대로, `worker.js` 변경 0)
  - AI가 설정되지 않은 빌드(`!aiReady`)에서는 버튼을 숨기고 기존 `offlineBuildTitle`/`offlineBuildBody` 안내 카드를 그대로 보여 줍니다.
- **지워지는 시점** (v2.5.1 그대로 + 통합 입력창 정리):
  - 사진 `×` → `clearCaptureOnly()` — 캡처와 그 캡처로 만든 결과·AI 대화 기록만 정리(입력한 원문은 유지).
  - 글 `×`(입력창 trailing) · 결과 아래 `[지우기]` · 간편 체크 `[처음부터]` → `clearAllRetained(scrollTop = false)` — 캡처·원문·체크리스트·결과·`refinementHistory` 모두 함께 지움.
  - 결과 아래 `[새로 분석]` → `clearAllRetained(scrollTop = true)` — 모두 지우고 맨 위로 스크롤.
  - 다른 캡처/새 텍스트로 교체(공유 수신) → `ReplyNoteApp` 의 `LaunchedEffect(incomingTick)` 이 이전 결과·대화 기록 정리.
  - 앱 프로세스 종료 → 모두 `remember`(RAM) 상태뿐 — 디스크/파일 저장 0건.
- **기존 `[클립보드 붙여넣기]` 버튼 안내** — `말 붙여넣기` 접이식 카드와 함께 사라졌습니다. 입력창이 항상 떠 있으므로 텍스트 입력칸을 길게 눌러 시스템 붙여넣기를 쓰면 됩니다. `onReadClipboard` 파라미터는 `ReplyNoteApp` 호환을 위해 `HomeScreen` 시그니처에 그대로 남겨 두었습니다(변경 0).

---

## 3. 변경 diff 요약 (v2.5.1 → v2.5.2 · HomeScreen.kt)

### 3-1. 제거(−) — 분리된 큰 버튼 2개 + 접이식 카드 + 미리보기 카드 + AI 버튼 블록

```kotlin
// [v2.5.1 — BEFORE] '뭐라 답하지' 홈 최상단
BigActionButton(title = t.bigCaptureTitle, subtitle = t.bigCaptureSub, primary = !hasInput, icon = AppIcon.Camera) { onPickImage() }
BigActionButton(title = t.bigPasteTitle, subtitle = if (pasteOpen) t.bigPasteSubCollapse else t.bigPasteSub, primary = false, icon = AppIcon.Chat) { pasteOpen = !pasteOpen }
if (pasteOpen) { CardBox { OutlinedTextField(input…); Text(t.pastePrivacy); Row(ActionButton(t.btnClipboard), ActionButton(t.btnClear)) } }
if (incomingImage != null) { CardBox { Text(t.previewTitle); SharedImagePreview(incomingImage, t); Row(t.previewNote, MiniCopy(t.previewClear) { clearCaptureOnly() }) } }
if (aiReady) { ActionButton(text = if (aiBusy) t.aiButtonBusy else t.aiButton, primary = hasInput, …) { … } ; Text(t.aiButtonNote) } else { CardBox(offlineBuild…) }
ActionButton(text = t.btnOffline, …) { runOffline() }
```

### 3-2. 추가(+) — `UnifiedComposerCard` 하나 + `[ 🎙️ ]` 런처

```kotlin
// [v2.5.2 — AFTER] '뭐라 답하지' 홈 최상단
UnifiedComposerCard(
    t = t,
    input = input,
    onInputChange = onInputChange,
    incomingImage = incomingImage,
    onPickImage = onPickImage,
    onClearImage = { clearCaptureOnly() },
    onVoice = { startComposerVoiceInput() },
    onClearAll = { clearAllRetained(scrollTop = false) },
    busy = aiBusy,
    aiReady = aiReady,
    onAnalyze = {
        if (!aiBusy) {
            if (!hasInput) {
                Toast.makeText(context, t.toastNeedContent, Toast.LENGTH_SHORT).show()
            } else {
                consentForRegenerate = false
                consentRefineNote = null
                showConsent = true
            }
        }
    }
)
Spacer(Modifier.height(6.dp))
Text(t.unifiedPrivacyNote, color = TextMuted, fontSize = 11.sp, lineHeight = 16.sp)
```

- `UnifiedComposerCard` 내부: `CardBox` → ① `if (incomingImage != null)` 첨부 영역(`SharedImagePreview` + `×` `contentDescription = t.previewClear`) → ② `OutlinedTextField`(`placeholder = t.unifiedComposerPlaceholder`, `trailingIcon` 글 있을 때만 `×`) → ③ `Row` 1줄 액션 바(`[ + ]` · `[ 🎙️ ]` · `Spacer(weight 1f)` · `[ 분석하기 ]`).
- `startComposerVoiceInput()` / `composerVoiceLauncher`: `RecognizerIntent.ACTION_RECOGNIZE_SPEECH` 결과를 `input` 끝에 이어 붙여 `onInputChange(merged)`.
- 제거된 상태·효과: `var pasteOpen`, `LaunchedEffect(input.isNotBlank()) { … pasteOpen = true }` (입력창이 항상 카드 안에 보이므로 불필요).
- **손대지 않은 줄**: `AiChatSection` · `UserChatBubble` · `AiChatBubble` · `RefineChip` · `AiReplyRow` · `OfflineResultCard` · `NextLine` · `SharedImagePreview` · `ZoomablePreviewDialog` · `HomeModeSwitch` · `MoreRepliesButton` · 결과 카드 · 간편 체크 · `runOffline` · `performAiAnalysis` · `runAi` · `runRefine` · `submitRefine` · `clearAllRetained` · `clearCaptureOnly` 전부 v2.5.1 과 같은 줄 그대로. (검증기: v2.5.1 HomeScreen 줄 중 사라진 줄 = 통합 입력창 교체분 39줄 뿐)
- **v2.5.1 의 자동 삭제 제거는 유지**: `performAiAnalysis` 성공 경로에 `usedText.isNotBlank` 자동 삭제(`onInputChange("")` · `onClearImage()`) 없음 — 분석 후에도 사진·원문이 통합 입력창에 그대로 남습니다.

---

## 4. `I18n.kt` 변경 (197키 × 12개국어 = v2.5.1 190키 값 100% 보존 + 신규 7키)

v2.5.1 의 190키 값은 **한 글자도 바꾸지 않았습니다**(검증기: 190키 × 12개국어 변경 0). v2.5.2 신규 **7키** (12개국어 모두 채움 · 누락 0 · 한글 잔존 0):

| 키 | ko | 용도 |
|---|---|---|
| `unifiedComposerPlaceholder` | 캡처를 올리거나 말을 적어 주세요 (둘 다 OK) | 통합 입력창 placeholder |
| `unifiedAddPhoto` | 사진 추가 | `[ + ]` 버튼 접근성 설명 |
| `unifiedVoiceBtn` | 말로 입력 | `[ 🎙️ ]` 버튼 접근성 설명 |
| `unifiedVoicePrompt` | 말로 입력해 보세요 | `RecognizerIntent.EXTRA_PROMPT` |
| `unifiedAnalyzeBtn` | 분석하기 | `[ 분석하기 ]` 테라코타 Primary 라벨 |
| `unifiedAnalyzeBusy` | 분석 중… | 분석 진행 중 버튼 라벨 |
| `unifiedPrivacyNote` | 캡처·원문은 화면에만 남고 서버엔 저장되지 않아요 · [지우기] 또는 앱을 닫으면 사라져요 | 프라이버시 1줄 안내 |

- `en` 예시: `unifiedComposerPlaceholder` — *"Upload a screenshot or type a message (both OK)"*, `unifiedAnalyzeBtn` — *"Analyze"*, `unifiedPrivacyNote` — *"Screenshot and text stay on screen only and are never stored on the server · Gone with [Clear] or when you close the app"*.
- `[ + ]` 버튼은 벡터 플러스 글리프(`PlusGlyph`)라 이모지가 없고, `🎙️` 는 기존 `AiChatSection` 마이크와 같은 이모지입니다.
- 기존 v2.5.1 프라이버시 3키(`consentBody` · `pastePrivacy` · `aiButtonNote`)는 값 그대로 보존(정정 문구 유지). 통합 입력창 아래에는 새 `unifiedPrivacyNote` 1줄이 표시됩니다.
- 타사 상표 0건 · printf 자리표시자 12개국어 일치.

---

## 5. v2.5 / v2.5.1 기능 100% 보존 체크리스트

- [x] `C. 에디토리얼 웜 크림` 팔레트(`#F5F1EA` · `#FDFBF7` · `#E2DACD` · `#221E1B` · `#786E63` · `#C05C3E` · `#52796F` · `#EEE9E0` …) — `Theme.kt` v2.5.1 과 바이트 동일, 옛 남색·노랑 0건
- [x] 상단 2칸 나란히 스위치 `[ 뭐라 답하지 | 뭐라 보내지? ]` (`HomeModeSwitch` · 48dp · 한 줄 · 연성체) — 코드 그대로
- [x] `DraftReviewScreen.kt` · `DraftReviewFallback.kt` · `DraftReviewOnline.kt` — v2.5.1 과 바이트 동일. `초안 검사받기` · `수정해서 다시 검사` · 인라인 `이 문장으로 다시 검사` 그대로
- [x] `🎙️ 말로 입력`(`RecognizerIntent` · 앱 자체 녹음 권한 0개) — 초안 검수 화면 · AI 대화창 + **통합 입력창 `[ 🎙️ ]` 추가**(같은 방식)
- [x] 연성(YeonSung) 폰트 `res/font/yeon_sung.ttf` + `licenses/YeonSung_OFL.txt` (**SIL OFL 1.1**) 그대로
- [x] `MoreRepliesButton` 1줄 고정(정의 1 + 호출 3곳 = 4) — AI 대화창 아래 보조 줄 + 오프라인 결과 카드
- [x] 캡처 미리보기 탭 → 전체화면 핀치 확대(1~4배)·더블탭(2.5배) — `ZoomablePreviewDialog` 그대로 (이제 통합 입력창 카드 상단에 표시)
- [x] AI 결과 아래 `AiChatSection` — 말풍선 스레드 · 빠른 칩 5종(`더 짧게` · `더 부드럽게` · `더 단호하게` · `더 센스있게` · `말투 바꾸기`) · 1줄 입력바 + `🎙️` + `[전송]` · `refinementHistory`(RAM) · `refinementNote` · `[다시 뽑기]` · `[지우기]`/`[새로 분석]` 그대로
- [x] 효과음(`SfxPlayer.playAiComplete` 등) · 햅틱(`TextHandleMove`) — 그대로
- [x] `간편 체크` · `오프라인으로 바로 진단하기` · `처음부터` · `답장 더 고르기` — 그대로
- [x] 결과 카드 → AI 대화창 → `[지우기]/[새로 분석]` 순서, 결과 도착 시 자동 스크롤 — 그대로

---

## 6. 검증 결과

| # | 검증 | 결과 |
|---|---|---|
| 1 | `python3 scripts/validate_v25.py` (v2.5.2) — I18n 197키×12 · v2.5.1 190키 보존 · 통합 입력창 · v2.5.1 줄 보존 · 권한 0 · 상표 0 · 최소 범위(보존 12파일 바이트 동일) | **415 PASS / 0 FAIL** |
| 2 | 오프라인 Kotlin 2.0.21 + Compose 컴파일러 2.0.21 + Compose 1.7.6 / Material3 1.3.1 전체 앱 소스 컴파일(`-jvm-target 17`) | **에러 0 · 경고 0** (컴파일 로그 0바이트) |
| 3 | JVM 테스트 `DraftReviewFallbackTest` (v2.5.2 재컴파일·재실행) | **197 PASS / 0 FAIL** |
| 4 | Worker 테스트 `node proxy/worker.test.mjs` (v2.5.2 재실행) | **70 PASS / 0 FAIL** |
| 5 | v2.5.1 HomeScreen 코드 줄 보존 검사(교체 39줄 외 삭제 0) | PASS — 기능 삭제 0 |
| 6 | 보존 파일 12종 v2.5.1 과 SHA-256 동일 (`ReplyNoteApp.kt` · `GeminiReplyProvider.kt` · `Theme.kt` · `Components.kt` · `DraftReviewScreen.kt` · `DraftReviewFallback.kt` · `DraftReviewOnline.kt` · `proxy/worker.js` · `proxy/worker.test.mjs` · `res/font/yeon_sung.ttf` · `licenses/YeonSung_OFL.txt` · `test/DraftReviewFallbackTest.kt`) | PASS |
| 7 | 권한: 패치 폴더 `AndroidManifest.xml` 없음 · Kotlin 산출물 전체 녹음 권한/API 토큰 0 | PASS |
| 8 | 타사 상표(Kotlin·README·worker): 0건 · 노랑/남색 하드코딩 0건 | PASS |
| 9 | zip `testzip()` OK · 무결성 | 최종 보고 참조 (`reply_note_v25_2_unified_20261230.zip`) |

### 파일 크기·SHA-256 (압축 전 원본)

| 파일 | 크기 | SHA-256 |
|---|---:|---|
| `HomeScreen.kt` | 75,982 B | `aad304f477d7548867336ca0e89ccc1927419e56970a6c62dddb220b43819505` |
| `I18n.kt` | 214,268 B | `6d5911bd8806b3ec2a3dfaccf9357cd7119b5df955f6a3ce68688ea78eb180df` |
| `ReplyNoteApp.kt` | 17,577 B | `0ed58dd39fd7de3dc90d3163b71278d2a3d00326a297a0938105fb6d2931d348` |
| `GeminiReplyProvider.kt` | 6,902 B | `d9d6c93fc52380b210b487924a5aafd3d5105ce2e443312edfadb7e1b4778be1` |
| `Theme.kt` | 4,172 B | `9ae947e238a42086148a5e5502762501451f5b40f0d5105e6f3b37815ccd2517` |
| `Components.kt` | 25,687 B | `eb21ea5bc7d3dcf9b42758cd52a748f456482742536fe1b96fb26b0201392e19` |
| `DraftReviewScreen.kt` | 23,923 B | `057eaef8d634ce4b206383f6263d080224674584e1832de28b51bb7630b2ef0f` |
| `DraftReviewFallback.kt` | 16,916 B | `91fc1467e115bbce6e31a46b2d05f7ffe616c4f1a5c3918a141a7177af35cdcb` |
| `DraftReviewOnline.kt` | 6,052 B | `cc076d5e60970b0589282143fde80cfdf1d5cc5a2948066de1655311802cb60f` |
| `proxy/worker.js` | 16,290 B | `2c43da342481c9b0e03e3d3caf690c5756e31dd078083e867af267f8df05e876` |
| `proxy/worker.test.mjs` | 17,821 B | `128e0aa53c214b1875ceeb8eec1e666957ef31ba54821907d924a3c60ea80d97` |
| `res/font/yeon_sung.ttf` | 2,511,004 B | `49ac2a11009f5f58307d377911eb45d210cf4c1d379d9eca38fb4cdad5491ef6` |
| `licenses/YeonSung_OFL.txt` | 4,662 B | `cf847f88fe348c9a112464ee174225e0c2fdc6d25504729be203b11af812f864` |
| `test/DraftReviewFallbackTest.kt` | 10,495 B | `19596553a181ecb75d22a70226937ac2132598a47a4dbf4a12e400a8d689502b` |
| `test/DraftReviewFallbackTest_output.txt` | 20,510 B | `2a09699081f1c5bb053aa4c210196921edd6734e80ad2677231754508439fc53` |
| `test/worker_test_output.txt` | 4,946 B | `adc3838a805543c54fb8c84c63264ba2be1e5b156ae5f287a0a0dfdeb5d76f39` |
| `scripts/validate_v25.py` | 74,111 B | `4ccc410c2279024d39d6b4f7cc0d8ad500af92e4ad4118f64539af94a765b19c` |
| `diff_v251_to_v252.patch` | 63,461 B | `d054a6b0e3aaf62a5f327ab05df43105c0bb00ffdfa351d250931535d0119f2c` |

- `README_적용안내.md` 와 `reply_note_v25_2_unified_20261230.zip` 크기·SHA-256 은 최종 보고에 적었습니다.

### 솔직히 남기는 미검증·주의

- **실제 Gradle(AGP) APK/AAB 빌드는 이 작업 환경에 Android SDK 가 없어 실행하지 못했습니다.** 캐시된 Kotlin 2.0.21 + Compose 컴파일러 + Compose 1.7.6/Material3 1.3.1 jar + Android 스텁으로 전체 앱 소스를 컴파일해 에러 0·경고 0을 확인했습니다. 최종 APK/AAB 는 GitHub Actions 또는 Android Studio 로 한 번 빌드해 주세요.
- **실기기 화면·음성 인식 화면·연성체 글꼴 렌더링은 이 환경에서 실행해 보지 못했습니다.** `RecognizerIntent` 는 표준 계약 + `ActivityNotFoundException` 처리 + 컴파일 확인까지 했습니다.
- **`OutlinedTextField` 의 `trailingIcon`(글 지우기 ×) 위치·크기는 실기기에서 한 번 눈으로 확인해 주세요.** Material3 1.3.1 기본 배치를 그대로 씁니다.
- **사진 + 글 동시 분석의 실제 응답 품질은 실제 Gemini 호출로 확인하지 못했습니다.** 앱은 v2.5.1 계약 그대로 `mode:"image"` + `imageBase64` + `text` 를 함께 보내고, `worker.js` 도 `text` 를 `[상대 메시지]` 로 프롬프트에 넣습니다.
- 새 12개국어 7키는 한국어 원문 기준 번역입니다. 원어민 감수에서 더 자연스러운 표현이 보이면 해당 값만 바꾸면 됩니다.

---

## 7. 메인 에이전트 다음 단계

- 사용자에게 결과 안내 + zip 경로 전달: `/workspace/downloads/reply_note_v25_2_unified_20261230.zip` (폴더: `/workspace/downloads/reply_note_v25_2_unified/`).
- 적용 위치는 위 §1 표 그대로. v2.5.1 폴더(`reply_note_v25_1_draft_review`)는 기준 보존용으로 그대로 두었습니다.
- `proxy/worker.js`·`AndroidManifest.xml` 변경이 없으므로 **Worker 재배포·매니페스트 수정은 필요 없습니다.** `HomeScreen.kt` · `I18n.kt` 두 파일만 교체하면 됩니다.
- APK 빌드는 GitHub Actions `build-apk.yml` 또는 Android Studio 에서.
