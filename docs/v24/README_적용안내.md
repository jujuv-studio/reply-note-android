# 💬 뭐라 답하지 v2.4 — 앱 패치 3종 적용 안내

기준: 누적 최신본 = `reply_note_android_global_v2` + `top5_fix` + `sfx_patch`(효과음·햅틱, I18n 139키) + `find_multi_patch`(reply_data 480문구·Models/FindScreen/ReplyEngine).
대상: `jujuv-studio/reply-note-android` **v2.4 (5차 APK/AAB 빌드)**.

이 패치는 **앱 쪽 3가지만** 다룹니다.
1. **`opener` 카테고리 `선톡·재연락`** — 상황 6 × 톤 3 × 후보 4 = **72문구** (+ 12개국어 라벨)
2. **`draft_review` 선톡 초안 검수** — Worker 프롬프트·응답 스키마·오프라인 폴백 **설계 명세** + 12개국어 라벨 18키
3. **HomeScreen 결과 화면 하단 버튼 2줄 잘림 수정** — `답장 더 고르기` 1줄 고정 버튼

> Cloudflare Worker(`worker_global_v2.txt`)는 이미 배포·검수 완료된 것을 전제로 **JS 전체를 다시 쓰지 않았습니다.** `draft_review_spec_v24.md`의 프롬프트·정규화 조각만 Worker에 끼워 넣으면 됩니다.
> 기존 `reply_data.json`의 120대표(480확장) 문구는 **1글자도 변경하지 않았습니다**(딥 이퀄 검증 PASS).
> 신규 권한 **0개** — 매니페스트 변경 없음, 마이크 녹음 권한·API 없음. 마이크 입력은 **키보드 자체 마이크 버튼 안내 한 줄**만 UI 라벨로 넣었습니다.

---

## 1. 파일별 적용 위치

| 이 폴더의 파일 | 저장소 적용 위치 | 구분 |
|---|---|---|
| `reply_data_v24_merged.json` | `app/src/main/assets/reply_data.json` (**파일명을 `reply_data.json`으로 바꿔 덮어쓰기**) | **교체** — 기존 480문구 그대로 + opener 18항목(72문구) 병합. Kotlin 코드 수정 0으로 `답장 찾기`에 8번째 관계 칩 `선톡·재연락`이 자동으로 붙습니다 |
| `opener_pack_v24.json` | (선택) `app/src/main/assets/opener_pack_v24.json` | **분리 패치 원본·감사용** — 기존 스키마와 100% 호환되는 `ReplyData` 모양(18항목·72문구). 앱에 꼭 넣을 필요는 없고, 병합 원본으로 보관하거나 코드로 따로 읽을 때 씁니다 |
| `HomeScreen.kt` | `app/src/main/java/com/jujuv/replynote/ui/HomeScreen.kt` | **교체** |
| `I18n.kt` | `app/src/main/java/com/jujuv/replynote/i18n/I18n.kt` | **교체** (139키 → **159키**, 12개국어) |
| `opener_i18n_v24.json` | (참고) 이미 `I18n.kt` 에 반영됨 | 12개국어 opener 라벨 묶음(카테고리명·상황 6·가이드 1줄) |
| `draft_review_i18n_v24.json` | (참고) 이미 `I18n.kt` 에 반영됨 | 12개국어 초안 검수 라벨 18키 + 오프라인 코멘트 7사유 × 12개국어 |
| `draft_review_spec_v24.md` | (문서) Worker 담당 전달 | `mode:"review_draft"` 요청·응답 스키마, 프롬프트 템플릿, `normalizeReviewDraft`, 로컬 폴백 알고리즘 |
| `optional/DraftReviewFallback.kt` | (선택) `…/engine/DraftReviewFallback.kt` | 오프라인 폴백 **참조 구현**(순수 Kotlin, 화면 미배선). 화면을 붙일 때만 추가 |
| `scripts/validate_data.py` | `scripts/validate_data.py` (v2.4 상위 호환) | 데이터 검증기 — 원본 규칙 + opener 병합 모드(138항목·552문구) |
| `scripts/validate_v24.py` | (패치 폴더에서 실행) | v2.4 통합 검증기(데이터·i18n·Kotlin·권한·문서) |

**수정하지 않은 파일**: `Models.kt` · `FindScreen.kt` · `ReplyEngine.kt` · `Components.kt` · `ReplyNoteApp.kt` · `SfxPlayer.kt` · `ReplyRepository.kt` · `MainActivity.kt` · `build.gradle.kts` · `AndroidManifest.xml` · `reply_data_i18n.json` · `res/*` · `proxy/worker.js`.
→ 기존 `FindScreen`/`ReplyEngine` 이 `data.rels` 와 `data.items` 를 그대로 순회하므로 데이터만 교체해도 opener 카테고리가 동작합니다. `I18n.kt` 의 `relLabels` 에 `opener` 를 더해 12개국어 라벨이 나오고, `t.openerSituationLabel(id)` 로 상황 라벨을 화면 언어로 쓸 수 있습니다.

---

## 2. 변경 요약

### 2-1. `opener_pack_v24.json` · `reply_data_v24_merged.json` — 선톡·재연락 72문구

- 새 관계 id **`opener`** · 라벨 **`선톡·재연락`** — 기존 7개(`work` `some` `love` `friend` `family` `group` `season`)와 충돌 없음.
- **6상황 × 3톤 × 4후보 = 72문구** (18항목, 항목마다 `text` 1 + `alternatives` 3).
  - 톤 id 는 기존 `reply_data.json` 과 똑같이 **`short`(담백) / `soft`(부드럽게) / `witty`(유머)** 를 씁니다. (기획서의 `plain`/`soft`/`humor` 는 각각 담백/부드럽게/유머에 해당 — 기존 `Models.kt`·`ReplyEngine`·`validate_data.py` 와의 스키마 호환이 우선이라 앱 데이터의 톤 id 를 그대로 유지했습니다.)
- 상황 id·라벨:

| 상황 id | 라벨 | 내용 |
|---|---|---|
| `cold_first` | 첫 연락 | 번호·모임 직후 완전 첫 연락 |
| `ghost_retry` | 읽씹 후 재연락 | 답이 없는 3~7일 뒤 가볍게 다시 말 걸기 |
| `story_reply` | 스토리 보고 선톡 | 스토리·프로필 사진·상태메시지를 보고 먼저 말 걸기 |
| `long_time` | 오랜만 안부 | 몇 달~1년 만의 안부 |
| `after_meet` | 만남 다음 날 | 어색하게 끝난 만남·소개팅 다음 날 선톡 |
| `excuse_ping` | 핑계 대고 말 걸기 | 맛집·날씨·짤·일정을 핑계로 |

- 문구 특징: 전부 **그대로 복사해 바로 보낼 수 있는 한국어**(빈칸 `[○○○]` 없음 · URL 없음 · `ㅋㅋ/ㅎㅎ/ㅠㅠ/ㅇㅋ` 없음 · 특정 메신저 상표명 0건). 담백=짧게 핵심 / 부드럽게=인사·배려 2문장 / 유머=가볍게 웃기는 한 마디. 72문구 원문·정규화 중복 0, 기존 480문구와 합친 552문구 전체 정규화 중복 0.
- 병합본 `meta.counts`: `total` 120 → **138**, `expanded` 480 → **552**, `alternativesPerTone` 3 유지. 그 밖의 `meta`·`rels` 앞 7개·`channels`·`temperature`·`principles`·`readTips` 는 기존과 완전 동일.
- 12개국어 라벨은 `I18n.kt` 의 `relLabels["opener"]`(카테고리명) · `openerSituationLabels`(상황 6) · `openerGuide`(빈 화면/가이드 1줄)에 들어 있습니다.

### 2-2. `draft_review_spec_v24.md` · `draft_review_i18n_v24.json` — 선톡 초안 검수

- 기존 `POST /analyze` 에 **`mode:"review_draft"`** 분기 하나만 추가하는 하위 호환 제안(기존 `text`/`image` 모드·`/reply` 경로 변경 0). 대안으로 `task:"review_draft"` 도 허용.
- 입력: `draft`(내가 보내려는 초안, 1~500자) + `relation`(work/some/love/friend/family/group/opener) + `lang`.
- 출력: `verdict`(ok/dry/risky) · `burden`(1~5) · `burden_level`(low/mid/high) · `ghost_risk`(low/mid/high) · `ghost_score`(0~100) · `comment`(한 줄) · `suggestions{plain,soft,humor}` · `reasons[]` · `source:"ai"`.
- 문서에 **Worker 프롬프트 템플릿 전체**·few-shot 2예시·`normalizeReviewDraft()` 정규화 코드 조각·오류 코드·**로컬 규칙 기반 폴백 알고리즘**(특징 추출 표, 가중치, 점수식, 배지 변환, 3톤 재작성 규칙, 실측 테스트 6건)을 담았습니다.
- `draft_review_i18n_v24.json`: 라벨 **18키 × 12개국어**(탭/칩 `초안 검수`, 입력 힌트, **`draftReviewMicHint` = "키보드 마이크를 눌러 말로 입력해 보세요"**, 결과 라벨 `부담도`·`읽씹 위험`·`판정`·`한 줄 코멘트`·`수정 제안`·`✅ 그대로 보내도 OK`·`⚠️ 조금 딱딱·건조`·`❗ 오해·부담 소지`·`낮음/보통/높음`·오프라인 표시·빈 입력 안내) + 오프라인 코멘트 7사유 × 12개국어. 모두 `I18n.kt` 의 같은 이름 필드와 값이 1:1 일치합니다.
- `optional/DraftReviewFallback.kt`: 위 폴백 알고리즘의 순수 Kotlin 참조 구현. 컴파일·6예시 실측 통과(§4).

### 2-3. `HomeScreen.kt` — 결과 화면 하단 오른쪽 버튼 1줄 고정

- 원인: `ActionButton(t.btnMoreReplies, …)` 가 `maxLines = 2` 라 긴 라벨(`답장 120문구에서 더 고르기`)이 작은 화면에서 2줄로 줄바꿈되며 세로가 잘렸습니다.
- 수정: HomeScreen 전용 `MoreRepliesButton` 을 추가해 결과 화면 3곳(AI 카드의 `다시 뽑기` 옆 오른쪽 버튼, AI 카드 오프라인/재생성 없음 분기, 오프라인 결과 카드 하단)을 이 버튼으로 교체.
  - `maxLines = 1` · `softWrap = false` · `overflow = TextOverflow.Ellipsis` · `textAlign = TextAlign.Center`
  - `heightIn(min = 44.dp)` + `padding(horizontal = 12.dp, vertical = 12.dp)` — 최소 터치 영역 44dp 보장
  - 색·테두리·모서리는 기존 `ActionButton` 보조 버튼과 동일(`Gold` 글자 · `LineSoft` 1dp 테두리 · `RoundedCornerShape(12.dp)`)
- 라벨: `btnMoreReplies` 를 12개국어 모두 짧은 1줄 라벨로 교체 — ko **`답장 더 고르기`**, en `More replies`, ja `返信をもっと見る`, zh-CN `更多回复`, zh-TW `更多回覆`, vi `Thêm câu trả lời`, th `คำตอบเพิ่มเติม`, id `Balasan lain`, es `Más respuestas`, fr `Plus de réponses`, de `Mehr Antworten`, pt `Mais respostas`. (120/480 숫자 표기 제거)
- 기존 기능 보존: 핀치 확대(`detectTransformGestures`) · 효과음(`SfxPlayer.playAiComplete`) · 햅틱(`performHapticFeedback`) · `AppHeader`/효과음 토글 · 시즌/진단 흐름 등 **기능 삭제 0줄**. 기준 `sfx_patch/HomeScreen.kt` 대비 diff 는 import 3줄 추가 · 버튼 호출 3곳 교체 · `MoreRepliesButton` 블록 추가뿐입니다.

---

## 3. `I18n.kt` 추가 스니펫 (그대로 복사 가능)

통째로 교체하지 않고 기존 `I18n.kt` 에 부분 반영할 때 쓰는 스니펫입니다. **동봉 `I18n.kt` 에는 이미 모두 들어가 있습니다.**

### 3-1. `data class UiStrings` 끝에 필드 20개 추가 (`val sfxUnmuteDesc: String,` 뒤)

```kotlin
    val sfxUnmuteDesc: String,
    // v2.4 — 초안 검수(draft_review) UI 라벨 18키
    val draftReviewTab: String,
    val draftReviewPlaceholder: String,
    val draftReviewMicHint: String,
    val draftReviewRelTitle: String,
    val draftReviewSubmit: String,
    val draftReviewBurden: String,
    val draftReviewGhost: String,
    val draftReviewVerdict: String,
    val draftReviewComment: String,
    val draftReviewSuggestions: String,
    val draftReviewVerdictOk: String,
    val draftReviewVerdictDry: String,
    val draftReviewVerdictRisky: String,
    val draftReviewLevelLow: String,
    val draftReviewLevelMid: String,
    val draftReviewLevelHigh: String,
    val draftReviewOfflineNote: String,
    val draftReviewEmpty: String,
    // v2.4 — 선톡(opener) 상황 라벨 6개 + 가이드 1줄 (카테고리명은 relLabels["opener"])
    val openerSituationLabels: Map<String, String>,
    val openerGuide: String
```

및 `UiStrings` 안 helper 추가(`relLabel` 아래):

```kotlin
    /** 선톡(opener) 상황 id → 화면 언어 라벨. */
    fun openerSituationLabel(id: String): String = openerSituationLabels[id] ?: id
```

### 3-2. 12개국어 블록 각각 `sfxUnmuteDesc = "..."` 뒤에 붙는 20줄

```kotlin
    // ── ko ──
        draftReviewTab = "초안 검수",
        draftReviewPlaceholder = "보내려는 문장을 적어 보세요",
        draftReviewMicHint = "키보드 마이크를 눌러 말로 입력해 보세요",
        draftReviewRelTitle = "보내는 상대",
        draftReviewSubmit = "초안 검수하기",
        draftReviewBurden = "부담도",
        draftReviewGhost = "읽씹 위험",
        draftReviewVerdict = "판정",
        draftReviewComment = "한 줄 코멘트",
        draftReviewSuggestions = "수정 제안",
        draftReviewVerdictOk = "✅ 그대로 보내도 OK",
        draftReviewVerdictDry = "⚠️ 조금 딱딱·건조",
        draftReviewVerdictRisky = "❗ 오해·부담 소지",
        draftReviewLevelLow = "낮음",
        draftReviewLevelMid = "보통",
        draftReviewLevelHigh = "높음",
        draftReviewOfflineNote = "오프라인 간이 검수 결과예요",
        draftReviewEmpty = "검수할 문장을 먼저 적어 주세요",
        openerSituationLabels = mapOf("cold_first" to "첫 연락", "ghost_retry" to "읽씹 후 재연락", "story_reply" to "스토리 보고 선톡", "long_time" to "오랜만 안부", "after_meet" to "만남 다음 날", "excuse_ping" to "핑계 대고 말 걸기"),
        openerGuide = "상황과 톤을 고르면 바로 보낼 수 있는 선톡 문구 4개를 보여 드려요."
    // ── en ──
        draftReviewTab = "Review draft",
        draftReviewPlaceholder = "Type the message you're about to send",
        draftReviewMicHint = "Tap the keyboard mic and say it out loud",
        draftReviewRelTitle = "Who it's for",
        draftReviewSubmit = "Review my draft",
        draftReviewBurden = "Pressure",
        draftReviewGhost = "Risk of no reply",
        draftReviewVerdict = "Verdict",
        draftReviewComment = "One-line note",
        draftReviewSuggestions = "Suggested rewrites",
        draftReviewVerdictOk = "✅ OK to send as is",
        draftReviewVerdictDry = "⚠️ A bit stiff or dry",
        draftReviewVerdictRisky = "❗ May feel pushy or be misread",
        draftReviewLevelLow = "Low",
        draftReviewLevelMid = "Medium",
        draftReviewLevelHigh = "High",
        draftReviewOfflineNote = "Quick offline check result",
        draftReviewEmpty = "Type a draft to review first",
        openerSituationLabels = mapOf("cold_first" to "First contact", "ghost_retry" to "After no reply", "story_reply" to "Replying to a story", "long_time" to "After a long time", "after_meet" to "The day after meeting", "excuse_ping" to "A light excuse to chat"),
        openerGuide = "Pick a situation and tone to see four ready-to-send first messages."
    // ── ja ──
        draftReviewTab = "下書きチェック",
        draftReviewPlaceholder = "送ろうとしている文を書いてみてください",
        draftReviewMicHint = "キーボードのマイクを押して音声で入力してみてください",
        draftReviewRelTitle = "送る相手",
        draftReviewSubmit = "下書きをチェック",
        draftReviewBurden = "負担度",
        draftReviewGhost = "既読スルーリスク",
        draftReviewVerdict = "判定",
        draftReviewComment = "ひとことコメント",
        draftReviewSuggestions = "修正案",
        draftReviewVerdictOk = "✅ そのまま送ってOK",
        draftReviewVerdictDry = "⚠️ 少し硬い・そっけない",
        draftReviewVerdictRisky = "❗ 誤解・負担の恐れ",
        draftReviewLevelLow = "低い",
        draftReviewLevelMid = "ふつう",
        draftReviewLevelHigh = "高い",
        draftReviewOfflineNote = "オフラインの簡易チェック結果です",
        draftReviewEmpty = "先にチェックする文を入力してください",
        openerSituationLabels = mapOf("cold_first" to "初めての連絡", "ghost_retry" to "既読スルー後に再連絡", "story_reply" to "ストーリーを見て連絡", "long_time" to "久しぶりの近況", "after_meet" to "出会った翌日", "excuse_ping" to "口実を作って連絡"),
        openerGuide = "状況とトーンを選ぶと、そのまま送れる先連絡の文例が4つ出ます。"
    // ── zh-CN ──
        draftReviewTab = "检查草稿",
        draftReviewPlaceholder = "写下你准备发送的话",
        draftReviewMicHint = "点按键盘上的麦克风，用语音输入试试",
        draftReviewRelTitle = "发送对象",
        draftReviewSubmit = "检查草稿",
        draftReviewBurden = "负担感",
        draftReviewGhost = "已读不回风险",
        draftReviewVerdict = "判定",
        draftReviewComment = "一句话点评",
        draftReviewSuggestions = "修改建议",
        draftReviewVerdictOk = "✅ 可以直接发送",
        draftReviewVerdictDry = "⚠️ 有点生硬·干巴",
        draftReviewVerdictRisky = "❗ 可能被误解或造成负担",
        draftReviewLevelLow = "低",
        draftReviewLevelMid = "中",
        draftReviewLevelHigh = "高",
        draftReviewOfflineNote = "离线简易检查结果",
        draftReviewEmpty = "请先输入要检查的句子",
        openerSituationLabels = mapOf("cold_first" to "初次联系", "ghost_retry" to "已读不回后再联系", "story_reply" to "看到动态后打招呼", "long_time" to "好久不见问候", "after_meet" to "见面第二天", "excuse_ping" to "找个由头搭话"),
        openerGuide = "选好情况和语气，就会出现4条可以直接发送的打招呼例句。"
    // ── zh-TW ──
        draftReviewTab = "檢查草稿",
        draftReviewPlaceholder = "寫下你準備傳送的話",
        draftReviewMicHint = "點按鍵盤上的麥克風，用語音輸入試試",
        draftReviewRelTitle = "傳送對象",
        draftReviewSubmit = "檢查草稿",
        draftReviewBurden = "負擔感",
        draftReviewGhost = "已讀不回風險",
        draftReviewVerdict = "判定",
        draftReviewComment = "一句話點評",
        draftReviewSuggestions = "修改建議",
        draftReviewVerdictOk = "✅ 可以直接傳送",
        draftReviewVerdictDry = "⚠️ 有點生硬·乾澀",
        draftReviewVerdictRisky = "❗ 可能被誤解或造成負擔",
        draftReviewLevelLow = "低",
        draftReviewLevelMid = "中",
        draftReviewLevelHigh = "高",
        draftReviewOfflineNote = "離線簡易檢查結果",
        draftReviewEmpty = "請先輸入要檢查的句子",
        openerSituationLabels = mapOf("cold_first" to "初次聯絡", "ghost_retry" to "已讀不回後再聯絡", "story_reply" to "看到動態後打招呼", "long_time" to "好久不見問候", "after_meet" to "見面隔天", "excuse_ping" to "找個理由搭話"),
        openerGuide = "選好情況和語氣，就會出現4句可以直接傳送的打招呼例句。"
    // ── vi ──
        draftReviewTab = "Kiểm tra nháp",
        draftReviewPlaceholder = "Nhập câu bạn định gửi",
        draftReviewMicHint = "Nhấn mic trên bàn phím để nhập bằng giọng nói",
        draftReviewRelTitle = "Gửi cho ai",
        draftReviewSubmit = "Kiểm tra bản nháp",
        draftReviewBurden = "Mức áp lực",
        draftReviewGhost = "Nguy cơ bị bỏ qua",
        draftReviewVerdict = "Đánh giá",
        draftReviewComment = "Nhận xét một dòng",
        draftReviewSuggestions = "Gợi ý sửa lại",
        draftReviewVerdictOk = "✅ Gửi luôn cũng ổn",
        draftReviewVerdictDry = "⚠️ Hơi cứng·khô",
        draftReviewVerdictRisky = "❗ Dễ hiểu lầm·gây áp lực",
        draftReviewLevelLow = "Thấp",
        draftReviewLevelMid = "Vừa",
        draftReviewLevelHigh = "Cao",
        draftReviewOfflineNote = "Kết quả kiểm tra nhanh ngoại tuyến",
        draftReviewEmpty = "Hãy nhập câu cần kiểm tra trước",
        openerSituationLabels = mapOf("cold_first" to "Lần đầu liên lạc", "ghost_retry" to "Nhắn lại sau khi bị bỏ qua", "story_reply" to "Xem story rồi nhắn", "long_time" to "Hỏi thăm sau thời gian dài", "after_meet" to "Ngày sau buổi gặp", "excuse_ping" to "Mượn cớ để bắt chuyện"),
        openerGuide = "Chọn tình huống và giọng điệu để xem 4 câu mở lời có thể gửi ngay."
    // ── th ──
        draftReviewTab = "ตรวจร่างข้อความ",
        draftReviewPlaceholder = "พิมพ์ข้อความที่กำลังจะส่ง",
        draftReviewMicHint = "แตะไมค์บนแป้นพิมพ์เพื่อพูดพิมพ์แทน",
        draftReviewRelTitle = "ส่งถึงใคร",
        draftReviewSubmit = "ตรวจร่าง",
        draftReviewBurden = "ระดับความกดดัน",
        draftReviewGhost = "เสี่ยงถูกอ่านไม่ตอบ",
        draftReviewVerdict = "ผลตัดสิน",
        draftReviewComment = "คอมเมนต์สั้น ๆ",
        draftReviewSuggestions = "ข้อเสนอแก้ไข",
        draftReviewVerdictOk = "✅ ส่งแบบนี้ได้เลย",
        draftReviewVerdictDry = "⚠️ ค่อนข้างแข็ง·แห้ง",
        draftReviewVerdictRisky = "❗ อาจเข้าใจผิด·รู้สึกหนักใจ",
        draftReviewLevelLow = "ต่ำ",
        draftReviewLevelMid = "ปานกลาง",
        draftReviewLevelHigh = "สูง",
        draftReviewOfflineNote = "ผลตรวจแบบออฟไลน์อย่างรวดเร็ว",
        draftReviewEmpty = "พิมพ์ข้อความที่จะตรวจก่อนนะ",
        openerSituationLabels = mapOf("cold_first" to "ติดต่อครั้งแรก", "ghost_retry" to "ทักอีกครั้งหลังถูกอ่านไม่ตอบ", "story_reply" to "ทักหลังเห็นสตอรี่", "long_time" to "ทักทายหลังห่างกันนาน", "after_meet" to "วันถัดจากที่พบกัน", "excuse_ping" to "หาข้ออ้างทัก"),
        openerGuide = "เลือกสถานการณ์และโทนเสียง แล้วจะเห็นข้อความทักพร้อมส่ง 4 แบบ"
    // ── id ──
        draftReviewTab = "Cek draf",
        draftReviewPlaceholder = "Tulis pesan yang mau kamu kirim",
        draftReviewMicHint = "Ketuk mikrofon di keyboard untuk mengetik dengan suara",
        draftReviewRelTitle = "Untuk siapa",
        draftReviewSubmit = "Cek draf",
        draftReviewBurden = "Tingkat beban",
        draftReviewGhost = "Risiko tidak dibalas",
        draftReviewVerdict = "Putusan",
        draftReviewComment = "Komentar singkat",
        draftReviewSuggestions = "Saran perbaikan",
        draftReviewVerdictOk = "✅ Aman dikirim apa adanya",
        draftReviewVerdictDry = "⚠️ Agak kaku·kering",
        draftReviewVerdictRisky = "❗ Bisa disalahpahami·memberatkan",
        draftReviewLevelLow = "Rendah",
        draftReviewLevelMid = "Sedang",
        draftReviewLevelHigh = "Tinggi",
        draftReviewOfflineNote = "Hasil cek cepat offline",
        draftReviewEmpty = "Tulis dulu draf yang mau dicek",
        openerSituationLabels = mapOf("cold_first" to "Kontak pertama", "ghost_retry" to "Sambung lagi setelah tak dibalas", "story_reply" to "Setelah lihat story", "long_time" to "Sapa setelah lama", "after_meet" to "Sehari setelah bertemu", "excuse_ping" to "Cari alasan menyapa"),
        openerGuide = "Pilih situasi dan nada untuk melihat 4 pesan pembuka yang siap dikirim."
    // ── es ──
        draftReviewTab = "Revisar borrador",
        draftReviewPlaceholder = "Escribe el mensaje que vas a enviar",
        draftReviewMicHint = "Toca el micrófono del teclado y dicta tu mensaje",
        draftReviewRelTitle = "Para quién es",
        draftReviewSubmit = "Revisar borrador",
        draftReviewBurden = "Carga",
        draftReviewGhost = "Riesgo de dejarlo en visto",
        draftReviewVerdict = "Veredicto",
        draftReviewComment = "Comentario en una línea",
        draftReviewSuggestions = "Sugerencias de edición",
        draftReviewVerdictOk = "✅ Se puede enviar tal cual",
        draftReviewVerdictDry = "⚠️ Algo seco o rígido",
        draftReviewVerdictRisky = "❗ Puede sonar mal o agobiar",
        draftReviewLevelLow = "Baja",
        draftReviewLevelMid = "Media",
        draftReviewLevelHigh = "Alta",
        draftReviewOfflineNote = "Resultado de revisión rápida sin conexión",
        draftReviewEmpty = "Escribe primero el borrador",
        openerSituationLabels = mapOf("cold_first" to "Primer contacto", "ghost_retry" to "Escribir tras dejarlo en visto", "story_reply" to "Tras ver una historia", "long_time" to "Saludo tras mucho tiempo", "after_meet" to "Día después del encuentro", "excuse_ping" to "Un pretexto para escribir"),
        openerGuide = "Elige situación y tono para ver cuatro mensajes listos para enviar."
    // ── fr ──
        draftReviewTab = "Vérifier le brouillon",
        draftReviewPlaceholder = "Écrivez le message que vous voulez envoyer",
        draftReviewMicHint = "Touchez le micro du clavier pour dicter votre message",
        draftReviewRelTitle = "Destinataire",
        draftReviewSubmit = "Vérifier le brouillon",
        draftReviewBurden = "Poids ressenti",
        draftReviewGhost = "Risque de vue sans réponse",
        draftReviewVerdict = "Verdict",
        draftReviewComment = "Commentaire en une ligne",
        draftReviewSuggestions = "Suggestions de réécriture",
        draftReviewVerdictOk = "✅ Envoyable tel quel",
        draftReviewVerdictDry = "⚠️ Un peu rigide·sec",
        draftReviewVerdictRisky = "❗ Risque de malentendu·de peser",
        draftReviewLevelLow = "Faible",
        draftReviewLevelMid = "Moyen",
        draftReviewLevelHigh = "Élevé",
        draftReviewOfflineNote = "Résultat de vérification rapide hors ligne",
        draftReviewEmpty = "Écrivez d'abord le brouillon",
        openerSituationLabels = mapOf("cold_first" to "Premier contact", "ghost_retry" to "Relancer après un vu", "story_reply" to "Après une story", "long_time" to "Bonjour après longtemps", "after_meet" to "Lendemain de rencontre", "excuse_ping" to "Un prétexte pour écrire"),
        openerGuide = "Choisissez une situation et un ton pour voir quatre messages prêts à envoyer."
    // ── de ──
        draftReviewTab = "Entwurf prüfen",
        draftReviewPlaceholder = "Schreibe die Nachricht, die du senden willst",
        draftReviewMicHint = "Tippe auf das Mikrofon der Tastatur, um per Sprache einzugeben",
        draftReviewRelTitle = "Für wen",
        draftReviewSubmit = "Entwurf prüfen",
        draftReviewBurden = "Belastung",
        draftReviewGhost = "Risiko einer Nichtantwort",
        draftReviewVerdict = "Urteil",
        draftReviewComment = "Einzeiliger Kommentar",
        draftReviewSuggestions = "Verbesserungsvorschläge",
        draftReviewVerdictOk = "✅ Kann so raus",
        draftReviewVerdictDry = "⚠️ Etwas steif·trocken",
        draftReviewVerdictRisky = "❗ Missverständnis·Belastung möglich",
        draftReviewLevelLow = "Niedrig",
        draftReviewLevelMid = "Mittel",
        draftReviewLevelHigh = "Hoch",
        draftReviewOfflineNote = "Schnelles Offline-Prüfungsergebnis",
        draftReviewEmpty = "Schreibe zuerst den Entwurf",
        openerSituationLabels = mapOf("cold_first" to "Erster Kontakt", "ghost_retry" to "Nach Funkstille wieder schreiben", "story_reply" to "Nach Story gemeldet", "long_time" to "Nach langer Zeit", "after_meet" to "Tag nach dem Treffen", "excuse_ping" to "Mit einem Vorwand schreiben"),
        openerGuide = "Wähle eine Situation und einen Ton, um vier sofort sendbare Nachrichten zu sehen."
    // ── pt ──
        draftReviewTab = "Revisar rascunho",
        draftReviewPlaceholder = "Escreva a mensagem que pretende enviar",
        draftReviewMicHint = "Toque no microfone do teclado para ditar sua mensagem",
        draftReviewRelTitle = "Para quem",
        draftReviewSubmit = "Revisar rascunho",
        draftReviewBurden = "Peso da mensagem",
        draftReviewGhost = "Risco de ficar sem resposta",
        draftReviewVerdict = "Veredito",
        draftReviewComment = "Comentário em uma linha",
        draftReviewSuggestions = "Sugestões de reescrita",
        draftReviewVerdictOk = "✅ Pode enviar assim",
        draftReviewVerdictDry = "⚠️ Um pouco rígido·seco",
        draftReviewVerdictRisky = "❗ Pode gerar mal-entendido·peso",
        draftReviewLevelLow = "Baixo",
        draftReviewLevelMid = "Médio",
        draftReviewLevelHigh = "Alto",
        draftReviewOfflineNote = "Resultado de verificação rápida off-line",
        draftReviewEmpty = "Escreva o rascunho primeiro",
        openerSituationLabels = mapOf("cold_first" to "Primeiro contato", "ghost_retry" to "Falar de novo após sem resposta", "story_reply" to "Depois do story", "long_time" to "Depois de muito tempo", "after_meet" to "Dia seguinte ao encontro", "excuse_ping" to "Um pretexto para puxar assunto"),
        openerGuide = "Escolha a situação e o tom para ver quatro mensagens prontas para enviar."
```

### 3-3. 12개국어 `relLabels` · `btnMoreReplies` 한 줄씩

- `relLabels = mapOf(...)` 끝에 `, "opener" to "<아래 값>"` 을 추가하고, `btnMoreReplies` 값을 아래로 바꿉니다.

```kotlin
        // ko: relLabels 끝에 , "opener" to "선톡·재연락" 추가 · btnMoreReplies = "답장 더 고르기"
        // en: relLabels 끝에 , "opener" to "First text · Reconnect" 추가 · btnMoreReplies = "More replies"
        // ja: relLabels 끝에 , "opener" to "先に連絡・再連絡" 추가 · btnMoreReplies = "返信をもっと見る"
        // zh-CN: relLabels 끝에 , "opener" to "先发消息·重新联系" 추가 · btnMoreReplies = "更多回复"
        // zh-TW: relLabels 끝에 , "opener" to "先傳訊息·重新聯繫" 추가 · btnMoreReplies = "更多回覆"
        // vi: relLabels 끝에 , "opener" to "Nhắn trước · Nối lại" 추가 · btnMoreReplies = "Thêm câu trả lời"
        // th: relLabels 끝에 , "opener" to "ทักก่อน·กลับมาคุย" 추가 · btnMoreReplies = "คำตอบเพิ่มเติม"
        // id: relLabels 끝에 , "opener" to "Chat duluan · Sambung lagi" 추가 · btnMoreReplies = "Balasan lain"
        // es: relLabels 끝에 , "opener" to "Escribir primero · Reconectar" 추가 · btnMoreReplies = "Más respuestas"
        // fr: relLabels 끝에 , "opener" to "Premier message · Renouer" 추가 · btnMoreReplies = "Plus de réponses"
        // de: relLabels 끝에 , "opener" to "Zuerst schreiben · Wieder anknüpfen" 추가 · btnMoreReplies = "Mehr Antworten"
        // pt: relLabels 끝에 , "opener" to "Mandar primeiro · Reconectar" 추가 · btnMoreReplies = "Mais respostas"
```

---

## 4. 검증 결과

| # | 검증 | 결과 |
|---|---|---|
| 1 | `python3 scripts/validate_data.py` — **병합본 138항목·552문구** (기존 120항목 딥 이퀄 불변 포함) | **45 PASS / 0 FAIL** |
| 1b | `python3 scripts/validate_data.py --base-only` — 기존 `reply_data.json` 기본 모드 | **25 PASS / 0 FAIL** |
| 1c | 원본 `validate_data.py`(global_v2) 를 기존 `reply_data.json` 에 그대로 | **25 PASS / 0 FAIL** (회귀 0) |
| 2 | `python3 scripts/validate_v24.py` — opener 72문구 / i18n 12개국어 / I18n.kt 159키 / HomeScreen / 권한 / 상표 | **112 PASS / 0 FAIL** |
| 3 | Kotlin 2.0.21 + Compose 컴파일러 2.0.21 + Compose 1.7.6 / Material3 1.3.1 (오프라인, `-jvm-target 17`) 전체 앱 소스 컴파일 | **에러 0 · 경고 0** (컴파일 로그 0바이트) |
| 4 | JVM 데이터 테스트(`V24DataTest`) — 병합 ReplyData 로드 138/8, 기존 120항목 동일, opener 18칸 × 후보 4 = 72, `#alt3` id 해석, 검색, 12개국어 라벨 | **13 PASS / 0 FAIL** |
| 5 | 오프라인 폴백 참조 구현 실측 6예시(§6-5 표) | 표와 일치 · 컴파일 0경고 |
| 6 | 권한: 패치 폴더에 매니페스트 없음 · 앱 산출물에 권한/녹음 API 토큰 0 | **PASS** |
| 7 | 타사 상표(문구·라벨·Kotlin·문서): 0건 | **PASS** |
| 8 | zip `testzip()` OK · SHA-256 | 최종 보고 참조 (`reply_note_v24_patch_20261230.zip`) |

### 검증기가 본 파일 크기·SHA-256

| 파일 | 크기 | SHA-256 |
|---|---|---|
| `opener_pack_v24.json` | 17,165 B | `ca467290440baed95ebf5b26263e7882a13f33509120b4f632f9ffed27d17ce2` |
| `reply_data_v24_merged.json` | 127,848 B | `98b8b22096cb0fa81d06e41aeee61616b344a96f849a4851b8595e9b55428630` |
| `opener_i18n_v24.json` | 6,149 B | `4cbf00b3769d8fea7768273a97b85936766db142793a5bc581f36ca2ea920bc3` |
| `draft_review_i18n_v24.json` | 20,480 B | `d3ea7ef657929217951dd4a2addbd11b6fb693326d0d53f4c4b4a015bea57a5c` |
| `draft_review_spec_v24.md` | 22,717 B | `9247194e3b751e3696086e14d720af6142b45e55284898a751c597984a923f33` |
| `HomeScreen.kt` | 41,745 B | `7d80747d1c75babd8b1c8cd2b49f4ab686851b2898d2e92a54a5937955b56d9a` |
| `I18n.kt` | 169,850 B | `acd1b369bdc870d441fecf4fb673e32db389294621a8865482af0288f0d916bd` |
| `scripts/validate_data.py` | 15,635 B | `383ca24057557549a0ffb6daae4081c4297ebfa67a61b6fb5cfc6d5dcdc33029` |
| `scripts/validate_v24.py` | 21,964 B | `3b1d07b14fc40e5ef8d36328e48d451f5da236f1b3e0639d834a60dfa5c21bc5` |
| `optional/DraftReviewFallback.kt` | 10,158 B | `209000dc9ea815d6141dfdffb481310ebc051b806c9d335170fb9e8031a7221d` |

### 솔직히 남기는 미검증·주의

- **실제 Gradle(AGP) APK/AAB 빌드는 이 작업 환경에 Android SDK 가 없어 실행하지 못했습니다.** 대신 캐시된 Kotlin 2.0.21 + Compose 컴파일러 플러그인 2.0.21 + Compose 1.7.6/Material3 1.3.1 jar + Android 스텁으로 **전체 앱 소스(AI provider·SfxPlayer 포함)를 컴파일**해 에러 0·경고 0을 확인했습니다. 최종 APK/AAB 는 GitHub Actions `build-apk.yml` 또는 Android Studio 로 한 번 빌드해 주세요.
- **Worker JS 는 재작성·배포하지 않았습니다**(지시대로 프롬프트/스키마/정규화 조각 문서만 제공). `draft_review` 를 실제로 켜려면 Worker `buildRequest`/`normalize` 에 문서 §5 조각을 반영·재배포해야 하며, 그 전까지 앱의 초안 검수는 로컬 폴백만으로 동작합니다.
- **`draft_review` 화면(탭·입력·결과 카드) 배선은 이 패치에 포함되지 않았습니다** — 라벨(`I18n.kt`·JSON)·스펙·폴백 참조 구현까지입니다. 화면 추가 시 `MoreRepliesButton` 과 같은 방식으로 `UiStrings` 필드를 쓰면 됩니다.
- 원본 `scripts/validate_data.py` 는 120항목·7관계가 **상수로 박혀 있어** 병합본(138항목·8관계)에 그대로 돌리면 카운트 4건만 FAIL 합니다. 원본 규칙을 전부 포함하면서 두 모드를 모두 통과시키는 `scripts/validate_data.py`(v2.4)를 동봉했습니다(기존 데이터 단독은 원본·v2.4 둘 다 0 FAIL).
- 원본 `scripts/validate_i18n.py` 는 "관계 라벨 7개"·"맵 크기 7/8" 고정 검사가 있어 v2.4 `I18n.kt`(159키·relLabels 8개·openerSituationLabels 6개)에서는 그 검사만 FAIL 합니다. v2.4 는 `scripts/validate_v24.py` 로 검증했습니다.
- opener 72문구는 기존 `reply_data.json` 과 같은 정책상 **한국어 문구만** 제공합니다(외국어 화면은 라벨만 12개국어, 문구는 기존 `reply_data_i18n.json` 75문구 폴백 그대로).
- 배지 문자열의 ✅⚠️❗ 이모지는 UI 라벨용이며 문구 데이터(`opener_pack`)에는 이모지가 없습니다.
