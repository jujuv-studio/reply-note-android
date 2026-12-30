#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""뭐라 답하지 v2.5.2 패치 검증기 — 통합 입력창(UnifiedComposerCard: [ + ] · 글 · 🎙️ · 분석하기) + v2.5.1 기능 100% 보존.

검사 항목
  A. 산출물 파일 존재 (v2.5.2 전체 패키지 · v2.5.1 누적 포함)
  B. I18n.kt — v2.5 170키 보존 + v2.5.1 190키 값 100% 보존 + v2.5.2 신규 7키 × 12개국어 = 197키
       · unifiedComposerPlaceholder("캡처를 올리거나 말을 적어 주세요 (둘 다 OK)") · unifiedAddPhoto("사진 추가") 등
       · 프라이버시 3키(consentBody·pastePrivacy·aiButtonNote) v2.5.1 정정 문구 유지 · unifiedPrivacyNote 신규
  C. HomeScreen.kt — v2.5.1 코드 줄 보존(통합 입력창 교체 39줄만 허용)
       · 분리된 큰 [대화 캡처 올리기] 버튼 + [말 붙여넣기] 접이식 카드 제거 · UnifiedComposerCard 교체
       · 첨부 영역(사진 있을 때만 · 썸네일 탭 확대 · 작은 × 해제 · 결과 나와도 유지)
       · 멀티라인 입력창(placeholder · 원문 유지) · 하단 1줄 액션 바 [ + ] · [ 🎙️ ] · [ 분석하기 ]
       · [ + ] → 기존 Photo Picker(onPickImage) · [ 🎙️ ] → RecognizerIntent(앱 녹음 권한 0) 이어 붙임
       · [ 분석하기 ] → 동의 팝업 → runAi() (사진만 · 글만 · 둘 다) · 프라이버시 1줄 안내
       · AI 대화창(AiChatSection)·다시 뽑기·MoreRepliesButton 1줄 고정·DraftReviewScreen 100% 보존
  D. ReplyNoteApp.kt — v2.5.1 과 바이트 동일 (변경 0)
  E. GeminiReplyProvider.kt — v2.5.1 과 바이트 동일 (변경 0)
  F. proxy/worker.js — v2.5.1 과 바이트 동일 (변경 0) · 저장 API 0
  G. 권한·마이크 녹음 API 0건 · 타사 상표 0건
  H. 테스트/Docs — DraftReviewFallbackTest · worker 테스트 출력 · README 필수 항목(v2.5.2 포함)
  I. v2.5 기능(팔레트·스위치·초안 검수·음성 입력·폰트/OFL·MoreRepliesButton 1줄) 보존
  J. 최소 범위 — HomeScreen.kt·I18n.kt 외 보존 파일 12종 v2.5.1 과 바이트 동일
  K. 증빙 diff — diff_v251_to_v252.patch (큰 버튼 제거(-) · UnifiedComposerCard 추가(+))
"""
import json
import os
import re
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
PACK = os.path.dirname(HERE)
V25 = "/workspace/downloads/reply_note_v25_draft_review"
V251 = "/workspace/downloads/reply_note_v25_1_draft_review"
V24 = "/workspace/downloads/reply_note_v24_patch"

LANGS = ["ko", "en", "ja", "zh-CN", "zh-TW", "vi", "th", "id", "es", "fr", "de", "pt"]
NEW_KEYS_25 = [
    "draftReviewTitle", "draftReviewIntro", "draftReviewEditAgain", "draftReviewResubmit",
    "draftReviewLimitToast", "draftReviewAiNote", "draftReviewVoiceBtn", "draftReviewVoicePrompt",
    "draftReviewNoVoice", "draftReviewBusy", "draftReviewFallbackComments"
]
NEW_KEYS_251 = [
    "aiChatTitle", "aiRefineTitle", "aiRefineHint", "aiChatIntro",
    "aiRefineChipShorter", "aiRefineChipSofter", "aiRefineChipFirmer", "aiRefineChipWittier", "aiRefineChipTone",
    "aiRefinePlaceholder", "aiRefineVoiceBtn", "aiRefineVoicePrompt", "aiRefineSubmit", "aiChatSend",
    "aiRefineBusy", "aiRefineNeedInput", "aiRefineDone", "aiRefineFailed", "aiRefineMemoryNote",
    "btnNewAnalysis",
]
NEW_KEYS_252 = [
    "unifiedComposerPlaceholder", "unifiedAddPhoto", "unifiedVoiceBtn", "unifiedVoicePrompt",
    "unifiedAnalyzeBtn", "unifiedAnalyzeBusy", "unifiedPrivacyNote",
]
PRIVACY_KEYS = ["consentBody", "pastePrivacy", "aiButtonNote"]
COMMENT_CODES = ["too_long", "many_questions", "pushy", "stiff", "mixed_speech", "no_hook", "all_ok"]
# 타사 상표 토큰은 소스에 그대로 적지 않고 조각(유니코드 이스케이프·연결)으로 조립합니다.
BRANDS = [
    "\uce74" + "\ud1a1", "\uce74" + "\uc624", "\uce74" + "\uc624" + "\ud1a1",
    "\uc778\uc2a4\ud0c0", "\uc778\uc2a4\ud0c0\uadf8\ub7a8", "\uc624\ud508\ucc44\ud305",
    "\ud154\ub808\uadf8\ub7a8", "\ub514\uc2a4\ucf54\ub4dc",
    "Whats" + "App", "Kak" + "ao", "Insta" + "gram", "Tele" + "gram", "Disco" + "rd"
]
LINE_NAME = "\ub77c" + "\uc778"
LINE_BRAND_RE = re.compile(r"(?<![\uac00-\ud7a3])" + "\ub77c" + "\uc778" + r"(?![\uac00-\ud7a3])")
PERM_TOKENS = ["RECORD" + "_AUDIO", "uses" + "-permission", "android" + ".permission",
               "request" + "Permission", "checkSelf" + "Permission", "Audio" + "Record",
               "Media" + "Recorder", "Manifest" + ".permission"]

# v2.5 HomeScreen.kt 에서 v2.5.1 편집으로 바뀐/사라진 줄 — 이 목록 밖의 v2.5 줄이 사라지면 FAIL.
ALLOW_MISSING_V25_HOME = {
    "* 새 캡처·문장은 보낸 직후 화면에서 즉시 지웁니다(휘발 처리).",
    "// 계산 직후 원문 즉시 폐기(기기에도 남기지 않음)",
    "// 전송 직후 캡처·문장을 화면에서도 즉시 비웁니다(휘발 처리)",
    "ActionButton(t.btnClear, modifier = Modifier.weight(1f)) { onInputChange(\"\") }",
    "MiniCopy(t.previewClear) { onClearImage() }",
    "draftReviewState: DraftReviewState",
    "if (!isRetry) {",
    "if (consentForRegenerate) {",
    "if (input.isNotBlank()) onInputChange(\"\")",
    "if (request == null && usedImage != null) {",
    "if (usedText.isNotBlank()) onInputChange(\"\")",
    "lastRequest = LastAiRequest(text = usedText, imageBase64 = base64)",
    "onOpenFind = onOpenFind,",
    "onRegenerate: (() -> Unit)?",
    "onToggleSave = onToggleAiSaved,",
    "onToggleSave: (String, String) -> Unit,",
    "text = usedText.ifBlank { null }",
    "val imageBase64: String?",
    "var base64: String? = request?.imageBase64",
    "}) else null",
}
ALLOW_MISSING_V25_APP = {"draftReviewState = draftReviewState"}

# v2.5.1 HomeScreen.kt 에서 v2.5.2 편집으로 바뀐/사라진 줄 — 이 목록 밖의 v2.5.1 줄이 사라지면 FAIL.
# (모두 분리된 큰 버튼 2개 + 말 붙여넣기 접이식 카드 + 미리보기 카드 + AI 버튼 블록에 속한 줄입니다)
ALLOW_MISSING_V251_HOME = {
    "* 최상단에 큰 [대화 캡처 올리기] 버튼, 그 아래 [말 붙여넣기] 보조 버튼만 둡니다. (관계 칩·상황 칩 같은 메뉴 벽 없음)",
    "*  1) 캡처 이미지 선택(권한 없는 Photo Picker) 또는 공유(ACTION_SEND image/… MIME) → 미리보기(탭하면 전체화면 확대·핀치 줌)",
    "*  2) [AI로 분석하기] → 동의 팝업 → 기기에서 보내기 좋게 최적화한 이미지/문장을 안전한 분석 서버로 전송 → 3톤 답장 + 대화 온도",
    "var pasteOpen by remember { mutableStateOf(false) }",
    "// v2.5.1 — 붙여넣은 원문이 비어 있지 않으면 '말 붙여넣기' 카드를 펼쳐 원문이 화면에 그대로 보이게 합니다.",
    "LaunchedEffect(input.isNotBlank()) {",
    "if (input.isNotBlank()) pasteOpen = true",
    "// ── 1) 첫 화면 최상단: 큰 캡처 버튼 + 말 붙여넣기 보조 버튼 ──",
    "// 골드 CTA 1개 원칙: 아직 아무것도 없을 때만 '대화 캡처 올리기'가 골드입니다.",
    "BigActionButton(",
    "title = t.bigCaptureTitle,",
    "subtitle = t.bigCaptureSub,",
    "primary = !hasInput,",
    "icon = AppIcon.Camera",
    ") { onPickImage() }",
    "title = t.bigPasteTitle,",
    "subtitle = if (pasteOpen) t.bigPasteSubCollapse else t.bigPasteSub,",
    "primary = false,",
    "icon = AppIcon.Chat",
    ") { pasteOpen = !pasteOpen }",
    "if (pasteOpen) {",
    "placeholder = { Text(t.pastePlaceholder, fontSize = 13.sp) },",
    "t.pastePrivacy,",
    "ActionButton(t.btnClipboard, modifier = Modifier.weight(1f)) {",
    "val clip = onReadClipboard()",
    "if (clip.isBlank()) {",
    "Toast.makeText(context, t.clipboardEmptyToast, Toast.LENGTH_SHORT).show()",
    "onInputChange(clip)",
    "// v2.5.1 — [지우기]는 캡처·원문·결과·AI 대화 기록을 함께 지웁니다.",
    "Text(t.previewTitle, color = Cream, fontSize = 13.sp, fontWeight = FontWeight.Bold)",
    "t.previewNote,",
    "MiniCopy(t.previewClear) { clearCaptureOnly() }",
    "// ── 2) 분석 버튼 ──",
    "// 골드 CTA 1개 원칙: 캡처/문장이 들어온 뒤(분석 전)에는 'AI로 분석하기'만 골드입니다.",
    "text = if (aiBusy) t.aiButtonBusy else t.aiButton,",
    "primary = hasInput,",
    "enabled = !aiBusy,",
    "icon = AppIcon.Sparkle",
    "t.aiButtonNote,",
}

passes, fails = [], []


def check(cond, ok_msg, fail_msg):
    (passes if cond else fails).append(ok_msg if cond else fail_msg)


def read(path):
    return open(path, encoding="utf-8").read()


def body_between(text, start_tok, end_tok):
    i = text.index(start_tok)
    j = text.index(end_tok, i + len(start_tok))
    return text[i:j]


# ── I18n.kt 파서 (v2.5 validate_v25.py 와 동일 규칙) ──────────────────────────
def decode_kotlin_string(tok):
    assert tok.startswith('"') and tok.endswith('"')
    out, i, end = [], 1, len(tok) - 1
    while i < end:
        ch = tok[i]
        if ch == "\\" and i + 1 < end:
            nxt = tok[i + 1]
            out.append({"n": "\n", "t": "\t", "r": "\r", '"': '"', "\\": "\\", "$": "$"}.get(nxt, nxt))
            i += 2
        else:
            out.append(ch)
            i += 1
    return "".join(out)


def split_top_level(text):
    parts, depth, in_str, esc, cur = [], 0, False, False, []
    for ch in text:
        if in_str:
            cur.append(ch)
            if esc:
                esc = False
            elif ch == "\\":
                esc = True
            elif ch == '"':
                in_str = False
            continue
        if ch == '"':
            in_str = True
            cur.append(ch)
        elif ch in "([{":
            depth += 1
            cur.append(ch)
        elif ch in ")]}":
            depth -= 1
            cur.append(ch)
        elif ch == "," and depth == 0:
            parts.append("".join(cur).strip())
            cur = []
        else:
            cur.append(ch)
    tail = "".join(cur).strip()
    if tail:
        parts.append(tail)
    return parts


def parse_i18n(path):
    src = read(path)
    m = re.search(r"data class UiStrings\((.*?)\n\)", src, re.S)
    fields = re.findall(r"^\s*val\s+(\w+)\s*:\s*([\w<> ,]+?),?\s*$", m.group(1), re.M) if m else []
    field_names = [f for f, _ in fields]
    field_types = {f: t.strip() for f, t in fields}
    blocks = {}
    for lang in LANGS:
        var = "L_" + lang.replace("-", "_")
        mm = re.search(r"val\s+" + re.escape(var) + r"\s*:\s*UiStrings\s*=\s*UiStrings\((.*?)\n\s{4}\)", src, re.S)
        assert mm, f"{var} 블록을 찾지 못함"
        entries = {}
        for item in split_top_level(mm.group(1)):
            if not item:
                continue
            km = re.match(r"^(\w+)\s*=\s*(.*)$", item, re.S)
            assert km, f"{lang}: 항목 파싱 실패: {item[:60]}"
            entries[km.group(1)] = km.group(2).strip()
        blocks[lang] = entries
    return field_names, field_types, blocks, src


def parse_value(kind, raw):
    if kind == "String":
        return decode_kotlin_string(raw)
    if kind == "List<String>":
        inner = re.match(r"^listOf\((.*)\)$", raw, re.S)
        if not inner:
            return None
        return [decode_kotlin_string(x) for x in re.findall(r'"(?:[^"\\]|\\.)*"', inner.group(1))]
    if kind == "Map<String, String>":
        inner = re.match(r"^mapOf\((.*)\)$", raw, re.S)
        if not inner:
            return None
        pairs = re.findall(r'("(?:[^"\\]|\\.)*")\s+to\s+("(?:[^"\\]|\\.)*")', inner.group(1))
        return {decode_kotlin_string(a): decode_kotlin_string(b) for a, b in pairs}
    return None


def parse_all(path):
    field_names, field_types, blocks, src = parse_i18n(path)
    parsed = {}
    for lang in LANGS:
        vals = {}
        for k in field_names:
            kind = re.sub(r"\s+", " ", field_types[k]).strip()
            raw = blocks[lang].get(k)
            vals[k] = parse_value(kind, raw) if raw is not None else None
        parsed[lang] = vals
    return field_names, field_types, blocks, parsed, src


def main():
    # ── A. 파일 ─────────────────────────────────────────────────────────────
    required = [
        "DraftReviewScreen.kt", "DraftReviewFallback.kt", "DraftReviewOnline.kt",
        "HomeScreen.kt", "ReplyNoteApp.kt", "GeminiReplyProvider.kt", "Components.kt", "Theme.kt", "I18n.kt",
        "README_적용안내.md", "res/font/yeon_sung.ttf", "licenses/YeonSung_OFL.txt",
        "proxy/worker.js", "proxy/worker.test.mjs",
        "test/DraftReviewFallbackTest.kt", "test/DraftReviewFallbackTest_output.txt", "test/worker_test_output.txt",
        "scripts/validate_v25.py", "diff_v251_to_v252.patch",
    ]
    for f in required:
        check(os.path.isfile(os.path.join(PACK, f)), f"파일 있음: {f}", f"파일 없음: {f}")

    # ── B. I18n.kt ──────────────────────────────────────────────────────────
    i18n_path = os.path.join(PACK, "I18n.kt")
    field_names, field_types, blocks, parsed, i18n_src = parse_all(i18n_path)
    check(len(field_names) == 197, "I18n.kt: UiStrings 필드 197키 (v2.5 170 + v2.5.1 20 + v2.5.2 7)",
          f"필드 수 {len(field_names)}")
    check(all(k in field_names for k in NEW_KEYS_25), "I18n.kt: v2.5 키 11개 모두 존재",
          f"v2.5 키 누락: {[k for k in NEW_KEYS_25 if k not in field_names]}")
    check(all(k in field_names for k in NEW_KEYS_251), "I18n.kt: v2.5.1 신규 키 20개 모두 존재",
          f"v2.5.1 키 누락: {[k for k in NEW_KEYS_251 if k not in field_names]}")
    check(all(k in field_names for k in NEW_KEYS_252), "I18n.kt: v2.5.2 신규 키 7개 모두 존재",
          f"v2.5.2 키 누락: {[k for k in NEW_KEYS_252 if k not in field_names]}")
    miss, extra, empty = [], [], []
    for lang in LANGS:
        for k in field_names:
            if k not in blocks[lang]:
                miss.append((lang, k))
        for k in blocks[lang]:
            if k not in field_types:
                extra.append((lang, k))
        for k in field_names:
            v = parsed[lang].get(k)
            if isinstance(v, str):
                if not v.strip():
                    empty.append((lang, k))
            elif isinstance(v, list):
                if not v or any(not str(x).strip() for x in v):
                    empty.append((lang, k))
            elif isinstance(v, dict):
                if not v or any(not str(x).strip() for x in v.values()):
                    empty.append((lang, k))
            else:
                empty.append((lang, k))
    check(not miss, "I18n.kt: 12개국어 197키 누락 0건", f"키 누락: {miss[:8]}")
    check(not extra, "I18n.kt: 여분 키 0건", f"여분 키: {extra[:8]}")
    check(not empty, "I18n.kt: 빈 문구 0건", f"빈 문구: {empty[:8]}")

    # 자리표시자 일치
    ph_bad = []
    ph_re = re.compile(r"%%|%[sd]")
    for k in field_names:
        if field_types[k] != "String":
            continue
        base_ph = ph_re.findall(parsed["ko"][k] or "")
        for lang in LANGS:
            if ph_re.findall(parsed[lang][k] or "") != base_ph:
                ph_bad.append((lang, k))
    check(not ph_bad, "I18n.kt: printf 자리표시자 12개국어 일치", f"자리표시자 불일치: {ph_bad[:5]}")

    # v2.5 170키 보존 — 프라이버시 3키만 12개국어 정정
    v25_path = os.path.join(V25, "I18n.kt")
    if os.path.exists(v25_path):
        f25, t25, b25, p25, _ = parse_all(v25_path)
        check(len(f25) == 170, "기준 I18n.kt(v2.5) 170키 확인", f"기준 I18n.kt 키 {len(f25)}")
        changed_bad = []
        updated_privacy = {k: 0 for k in PRIVACY_KEYS}
        for lang in LANGS:
            for k in f25:
                if k in PRIVACY_KEYS:
                    if parsed[lang].get(k) != p25[lang].get(k):
                        updated_privacy[k] += 1
                    continue
                if parsed[lang].get(k) != p25[lang].get(k):
                    changed_bad.append((lang, k))
        check(not changed_bad, "I18n.kt: v2.5 170키 중 프라이버시 3키 외 값 변경 0건(기능 문구 100% 보존)",
              f"기존 값 변경: {changed_bad[:8]}")
        check(all(v == 12 for v in updated_privacy.values()),
              "I18n.kt: 프라이버시 3키(consentBody·pastePrivacy·aiButtonNote) 12개국어 모두 새 문구로 정정",
              f"프라이버시 문구 정정 수: {updated_privacy}")

    # 프라이버시 문구 — 실제 동작(서버 미저장·즉시 삭제 / 화면에 남은 캡처·원문은 [지우기]·앱 종료 시)과 일치
    ko_cb = parsed["ko"]["consentBody"]
    ko_pp = parsed["ko"]["pastePrivacy"]
    ko_an = parsed["ko"]["aiButtonNote"]
    check("서버엔 저장되지 않고 즉시 삭제돼요" in ko_cb and "[지우기]" in ko_cb and "앱을 닫으면 사라져요" in ko_cb,
          "I18n.kt: ko consentBody = 서버 미저장·즉시 삭제 + 화면에 남은 캡처·원문은 [지우기]/앱 종료 시 사라짐",
          f"ko consentBody 점검: {ko_cb[:80]}")
    check("붙여넣은 원문은 화면에 남아" in ko_pp and "[지우기]" in ko_pp and "서버엔 저장 안 됨" in ko_pp,
          "I18n.kt: ko pastePrivacy = 붙여넣은 원문 화면 유지 + [지우기]/앱 종료 시 사라짐 + 서버 미저장",
          f"ko pastePrivacy 점검: {ko_pp[:80]}")
    check("서버엔 저장되지 않고 즉시 삭제돼요" in ko_an and "[지우기]" in ko_an and "앱을 닫으면 사라져요" in ko_an,
          "I18n.kt: ko aiButtonNote = 서버 미저장·즉시 삭제 + 화면에 남은 캡처·원문은 [지우기]/앱 종료 시 사라짐",
          f"ko aiButtonNote 점검: {ko_an[:80]}")
    check("전송 직후 앱에서도 바로 지워져요" not in ko_an and "계산 후 바로 지워져요" not in ko_pp
          and "전송 직후 앱 화면에서도 캡처·문장을 바로 지우고" not in ko_cb,
          "I18n.kt: '전송 직후 앱에서도 바로 지워져요' 등 오해 소지 문구 0건", "옛 오해 문구 잔존")
    nl_bad = [l for l in LANGS if parsed[l]["consentBody"].count("\n") < 3 or "\\n" in parsed[l]["consentBody"]]
    check(not nl_bad, "I18n.kt: consentBody 12개국어 줄바꿈이 실제 개행(\\n 이스케이프 정상화, 글자 '\\n' 0건)",
          f"consentBody 줄바꿈 이상: {nl_bad}")
    en_ok = all("[Clear]" in parsed["en"][k] for k in PRIVACY_KEYS)
    check(en_ok, "I18n.kt: en 프라이버시 3키 모두 [Clear] 로 지우는 시점 안내", "en 프라이버시 문구 점검")

    # fallbackComments == JSON (기준 JSON 이 있는 환경에서만 비교 — 없으면 skip)
    json24 = os.path.join(V24, "draft_review_i18n_v24.json")
    if os.path.exists(json24):
        di = json.load(open(json24, encoding="utf-8"))
        c_ok, c_bad = True, []
        for lang in LANGS:
            m = parsed[lang]["draftReviewFallbackComments"]
            if list(m.keys()) != COMMENT_CODES:
                c_ok = False
                c_bad.append((lang, "keys"))
            for c in COMMENT_CODES:
                if m.get(c) != di["fallbackComments"][c]["values"][lang]:
                    c_ok = False
                    c_bad.append((lang, c))
        check(c_ok, "I18n.kt: draftReviewFallbackComments 7사유 × 12개국어 == draft_review_i18n_v24.json",
              f"오프라인 코멘트 불일치: {c_bad[:5]}")
    else:
        check(all(list(parsed[l]["draftReviewFallbackComments"].keys()) == COMMENT_CODES for l in LANGS),
              "I18n.kt: draftReviewFallbackComments 7사유 키 12개국어 유지", "draftReviewFallbackComments 키 점검")

    # 탭 라벨 짧이(한 줄) — 뭐라 답하지(appName) / 뭐라 보내지?(draftReviewTitle)
    long_tabs = []
    for lang in LANGS:
        for k in ("appName", "draftReviewTitle"):
            v = parsed[lang][k]
            if len(v) > 20:
                long_tabs.append((lang, k, len(v), v))
    check(not long_tabs, "I18n.kt: 상단 스위치 탭 라벨 2키(appName·draftReviewTitle) 12개국어 모두 ≤20자",
          f"탭 라벨 김: {long_tabs}")
    check(parsed["ko"]["appName"] == "뭐라 답하지" and parsed["ko"]["draftReviewTitle"] == "뭐라 보내지?",
          "I18n.kt: ko 스위치 라벨 = '뭐라 답하지' | '뭐라 보내지?'",
          f"ko 탭 라벨: {parsed['ko']['appName']} / {parsed['ko']['draftReviewTitle']}")
    check(parsed["ko"]["draftReviewSubmit"] == "초안 검사받기",
          "I18n.kt: ko 초안 검사 버튼 = '초안 검사받기'", f"ko 버튼: {parsed['ko']['draftReviewSubmit']}")
    check(parsed["ko"]["draftReviewEditAgain"] == "수정해서 다시 검사",
          "I18n.kt: ko 인라인 수정 버튼 = '수정해서 다시 검사'", "수정 버튼 라벨 불일치")
    check("3초" in parsed["ko"]["draftReviewIntro"] and "말" in parsed["ko"]["draftReviewIntro"],
          "I18n.kt: ko 안내 한 줄 = '먼저 보낼 문장을 적거나 말하고, 부담도·말투를 3초 검사해요'",
          f"ko 안내: {parsed['ko']['draftReviewIntro']}")
    check(parsed["ko"]["draftReviewVoiceBtn"] == "말로 입력",
          "I18n.kt: ko 음성 입력 버튼 = '말로 입력'", "음성 버튼 라벨 불일치")
    mic_words = ["mic", "mikro", "마이크", "マイク", "麦克风", "麥克風", "ไมค์"]
    mic_ok = all(any(w in parsed[l]["draftReviewMicHint"].lower() for w in mic_words) for l in LANGS)
    check(mic_ok, "I18n.kt: draftReviewMicHint 12개국어 모두 마이크 안내 포함", "draftReviewMicHint 번역 점검 필요")
    nov_ok = all(any(w in parsed[l]["draftReviewNoVoice"].lower() for w in ["mic", "mikro", "마이크", "マイク", "麦克风", "麥克風", "ไมค์"]) for l in LANGS)
    check(nov_ok, "I18n.kt: draftReviewNoVoice 12개국어 모두 키보드 마이크 대안 안내 포함", "draftReviewNoVoice 번역 점검 필요")

    # v2.5.1 신규 라벨 (ko 정확 값)
    chips_ko = [parsed["ko"][k] for k in ("aiRefineChipShorter", "aiRefineChipSofter", "aiRefineChipFirmer", "aiRefineChipWittier", "aiRefineChipTone")]
    check(chips_ko == ["더 짧게", "더 부드럽게", "더 단호하게", "더 센스있게", "말투 바꾸기"],
          "I18n.kt: ko 빠른 수정 칩 5종 = 더 짧게·더 부드럽게·더 단호하게·더 센스있게·말투 바꾸기",
          f"ko 칩 라벨: {chips_ko}")
    check(parsed["ko"]["aiChatSend"] == "전송", "I18n.kt: ko 대화창 전송 버튼 = '전송'", f"ko 전송: {parsed['ko']['aiChatSend']}")
    check(parsed["ko"]["btnNewAnalysis"] == "새로 분석", "I18n.kt: ko 새로 분석 버튼 = '새로 분석'", f"ko 새로 분석: {parsed['ko']['btnNewAnalysis']}")
    check(parsed["ko"]["aiRefineSubmit"] == "이 조건으로 다시 답장받기",
          "I18n.kt: ko 재요청 버튼(접근성 설명) = '이 조건으로 다시 답장받기'", f"ko 재요청: {parsed['ko']['aiRefineSubmit']}")
    check(parsed["ko"]["aiRefineVoiceBtn"] == "말로 입력", "I18n.kt: ko 대화창 음성 버튼 = '말로 입력'", "대화창 음성 라벨 불일치")
    check("이거 아닌 것 같아" in parsed["ko"]["aiRefineTitle"], "I18n.kt: ko 대화창 제목 = '이거 아닌 것 같아 · 다시 받기'",
          f"ko 제목: {parsed['ko']['aiRefineTitle']}")
    check("[지우기]" in parsed["ko"]["aiRefineMemoryNote"] and "앱을 닫으면" in parsed["ko"]["aiRefineMemoryNote"],
          "I18n.kt: ko 대화창 메모리 안내 = [지우기]/앱 종료 시 캡처·원문과 함께 사라짐", "대화창 메모리 안내 점검")
    check(parsed["ko"]["aiChatTitle"] == "AI 대화창", "I18n.kt: ko 대화창 제목 = 'AI 대화창'", f"ko 대화창 제목: {parsed['ko']['aiChatTitle']}")
    check(parsed["ko"]["aiRefineDone"] == "새 답장 3개를 받았어요", "I18n.kt: ko 완료 말풍선 = '새 답장 3개를 받았어요'", "완료 말풍선 점검")
    check(parsed["ko"]["aiRefineBusy"] == "다시 답장을 만드는 중…", "I18n.kt: ko 진행 말풍선 = '다시 답장을 만드는 중…'", "진행 말풍선 점검")
    check("바꿀 점" in parsed["ko"]["aiRefineNeedInput"], "I18n.kt: ko 빈 전송 안내 = '바꿀 점을 하나 고르거나 한 줄로 적어 주세요'", "빈 전송 안내 점검")

    # v2.5.1 190키 값 100% 보존 (v2.5.2 는 7키만 추가)
    v251_i18n = os.path.join(V251, "I18n.kt")
    if os.path.exists(v251_i18n):
        f251, t251, b251, p251, _ = parse_all(v251_i18n)
        check(len(f251) == 190, "기준 I18n.kt(v2.5.1) 190키 확인", f"기준 I18n.kt(v2.5.1) 키 {len(f251)}")
        changed_252 = []
        for lang in LANGS:
            for k in f251:
                if parsed[lang].get(k) != p251[lang].get(k):
                    changed_252.append((lang, k))
        check(not changed_252, "I18n.kt: v2.5.1 190키 값 100% 보존 (변경 0 · 7키만 추가)",
              f"v2.5.1 값 변경: {changed_252[:8]}")

    # v2.5.2 신규 라벨 (ko 정확 값)
    check(parsed["ko"]["unifiedComposerPlaceholder"] == "캡처를 올리거나 말을 적어 주세요 (둘 다 OK)",
          "I18n.kt: ko 통합 입력창 placeholder = '캡처를 올리거나 말을 적어 주세요 (둘 다 OK)'",
          f"ko placeholder: {parsed['ko']['unifiedComposerPlaceholder']}")
    check(parsed["ko"]["unifiedAddPhoto"] == "사진 추가",
          "I18n.kt: ko [ + ] 사진 버튼 = '사진 추가'", f"ko 사진 추가: {parsed['ko']['unifiedAddPhoto']}")
    check(parsed["ko"]["unifiedVoiceBtn"] == "말로 입력",
          "I18n.kt: ko [ 🎙️ ] 버튼 = '말로 입력'", f"ko 말로 입력: {parsed['ko']['unifiedVoiceBtn']}")
    check(parsed["ko"]["unifiedVoicePrompt"] == "말로 입력해 보세요",
          "I18n.kt: ko 음성 인식 프롬프트 = '말로 입력해 보세요'", f"ko 음성 프롬프트: {parsed['ko']['unifiedVoicePrompt']}")
    check(parsed["ko"]["unifiedAnalyzeBtn"] == "분석하기",
          "I18n.kt: ko Primary 버튼 = '분석하기'", f"ko 분석하기: {parsed['ko']['unifiedAnalyzeBtn']}")
    check(parsed["ko"]["unifiedAnalyzeBusy"] == "분석 중…",
          "I18n.kt: ko 진행 라벨 = '분석 중…'", f"ko 분석 중: {parsed['ko']['unifiedAnalyzeBusy']}")
    ko_up = parsed["ko"]["unifiedPrivacyNote"]
    check("서버엔 저장되지 않" in ko_up and "[지우기]" in ko_up and "앱을 닫으면" in ko_up,
          "I18n.kt: ko 프라이버시 1줄 안내 = 서버 미저장 + [지우기]/앱 종료 시 사라짐", f"ko 프라이버시 1줄: {ko_up}")
    check(all(len(parsed[l]["unifiedAnalyzeBtn"]) <= 14 for l in LANGS),
          "I18n.kt: unifiedAnalyzeBtn 12개국어 모두 짧은 라벨(≤14자) — 1줄 액션 바",
          f"긴 라벨: {[(l, parsed[l]['unifiedAnalyzeBtn']) for l in LANGS if len(parsed[l]['unifiedAnalyzeBtn']) > 14]}")
    check(all(len(parsed[l]["unifiedAnalyzeBusy"]) <= 18 for l in LANGS),
          "I18n.kt: unifiedAnalyzeBusy 12개국어 모두 짧은 라벨(≤18자)",
          f"긴 라벨: {[(l, parsed[l]['unifiedAnalyzeBusy']) for l in LANGS if len(parsed[l]['unifiedAnalyzeBusy']) > 18]}")
    # 신규 키 7개는 다른 언어에서도 한국어 원문이 그대로 남지 않았는지(비-ko) 확인
    hangul_re = re.compile(r"[\uac00-\ud7a3]")
    ko_leak = [(l, k) for l in LANGS if l != "ko" for k in NEW_KEYS_252 if hangul_re.search(parsed[l][k])]
    check(not ko_leak, "I18n.kt: v2.5.2 신규 7키 11개 언어 모두 번역 완료(한글 잔존 0)", f"한글 잔존: {ko_leak[:5]}")

    # ── C. HomeScreen.kt ────────────────────────────────────────────────────
    home = read(os.path.join(PACK, "HomeScreen.kt"))
    for tok, msg in [
        ("HomeModeSwitch(", "HomeScreen: 상단 2칸 스위치 HomeModeSwitch"),
        ("replyLabel = t.appName", "HomeScreen: 왼쪽 탭 = t.appName (뭐라 답하지)"),
        ("sendLabel = t.draftReviewTitle", "HomeScreen: 오른쪽 탭 = t.draftReviewTitle (뭐라 보내지?)"),
        ("sendSelected = homeMode == 1", "HomeScreen: 홈 모드 스위치 상태 바인딩"),
        ("heightIn(min = 48.dp)", "HomeScreen: 스위치 탭 최소 높이 48dp"),
        ("background(SegmentTrack)", "HomeScreen: 세그먼트 스위치 트랙 #EEE9E0"),
        ("background(if (selected) Ink else Color.Transparent)", "HomeScreen: 활성 탭 먹색(#221E1B) 채움 / 비활성 투명"),
        ("color = if (selected) WarmCard else Taupe", "HomeScreen: 활성 탭 #FDFBF7 글씨 / 비활성 #786E63 글씨"),
        ("fontFamily = YeonSungDisplay", "HomeScreen: 간판 탭 라벨 연성체(YeonSung)"),
        ("maxLines = 1", "HomeScreen: 탭 라벨 한 줄 고정"),
        ("softWrap = false", "HomeScreen: 탭 라벨 줄바꿈 금지"),
        ("DraftReviewScreen(", "HomeScreen: '뭐라 보내지?' 탭에서 DraftReviewScreen 콘텐츠 표시"),
        ("onScrollToTop = {", "HomeScreen: 결과 시 맨 위 스크롤 콜백 연결"),
        ("scrollState.animateScrollTo(0)", "HomeScreen: 결과 도착 시 스크롤 맨 위로 이동"),
        ("LaunchedEffect(homeMode)", "HomeScreen: 탭 전환 시 스크롤 초기화"),
        ("weight(1f)", "HomeScreen: 내용 영역 weight(1f) — 헤더·스위치 상단 고정"),
    ]:
        check(tok in home, msg, f"HomeScreen 누락: {tok}")
    check("DraftReviewEntryCard" not in home and "onOpenDraftReview" not in home,
          "HomeScreen: 중복 큰 진입 카드 없음(스위치가 유일 진입점)",
          "HomeScreen: 중복 진입 카드/파라미터 남아 있음")

    # v2.5.1 HomeScreen 줄 보존 (v2.5.2 통합 입력창 교체로 사라진 39줄만 허용)
    if os.path.exists(os.path.join(V251, "HomeScreen.kt")):
        old_lines = [l.strip() for l in read(os.path.join(V251, "HomeScreen.kt")).splitlines() if l.strip()]
        new_set = set(l.strip() for l in home.splitlines() if l.strip())
        missing_lines = [l for l in old_lines if l not in new_set and l not in ALLOW_MISSING_V251_HOME]
        check(not missing_lines, "HomeScreen: v2.5.1 모든 코드 줄 보존(통합 입력창 교체 39줄 외 기능 삭제 0)",
              f"HomeScreen 삭제 줄: {missing_lines[:6]}")
        # 이번에 사라진 v2.5.1 줄은 정확히 허용 목록(=통합 입력창 교체분) 안에만 있어야 합니다.
        extra_gone = sorted((set(l.strip() for l in read(os.path.join(V251, "HomeScreen.kt")).splitlines() if l.strip())
                             - new_set) - ALLOW_MISSING_V251_HOME)
        check(not extra_gone, "HomeScreen: v2.5.1 에서 사라진 줄 = 허용 목록 39줄 뿐(추가 삭제 0)", f"허용 밖 삭제: {extra_gone[:6]}")

    # ★ v2.5.1 핵심 — AI 성공 콜백에서 캡처·원문 자동 삭제 코드 제거
    for gone, msg in [
        ("if (usedText.isNotBlank()) onInputChange(\"\")", "HomeScreen: AI 성공 콜백의 원문 자동 지우기(if (usedText.isNotBlank()) onInputChange(\"\")) 제거됨"),
        ("// 전송 직후 캡처·문장을 화면에서도 즉시 비웁니다(휘발 처리)", "HomeScreen: '전송 직후 즉시 비웁니다' 주석/로직 제거됨"),
        ("// 계산 직후 원문 즉시 폐기(기기에도 남기지 않음)", "HomeScreen: 오프라인 '계산 직후 원문 즉시 폐기' 제거됨"),
        ("if (input.isNotBlank()) onInputChange(\"\")", "HomeScreen: runOffline 원문 자동 지우기 제거됨"),
    ]:
        check(gone not in home, msg, f"자동 삭제 코드 잔존: {gone}")

    off_body = body_between(home, "fun runOffline() {", "fun markTurn(")
    check("onInputChange(\"\")" not in off_body and "onCheckedChange(emptySet())" not in off_body,
          "HomeScreen: runOffline 성공 후 원문·체크리스트 자동 비움 없음",
          "HomeScreen: runOffline 에 자동 비움 코드 남아 있음")

    perf_body = body_between(home, "fun performAiAnalysis(", "fun runAi(")
    check("onInputChange(\"\")" not in perf_body and "onClearImage()" not in perf_body,
          "HomeScreen: performAiAnalysis 성공 경로에서 onInputChange(\"\")·onClearImage() 호출 0 (캡처·원문 유지)",
          "HomeScreen: performAiAnalysis 성공 경로에 자동 삭제 호출 잔존")
    for tok, msg in [
        ("onAiResult(res)", "HomeScreen: AI 결과 설정(onAiResult(res)) 유지"),
        ("refinementNote = refinementNote", "HomeScreen: analyzeCapture 에 refinementNote 전달"),
        ("if (generationAtStart != sessionGeneration)", "HomeScreen: 도중 [지우기]/[새로 분석] 시 세대 가드(응답 폐기)"),
        ("markTurn(", "HomeScreen: AI 대화창 기록 상태 갱신"),
        ("isRetry", "HomeScreen: '다시 뽑기'는 직전 요청 재전송(유지)"),
        ("lastRequest = LastAiRequest(text = usedText, imageBase64 = base64, refinement = refinementNote)",
         "HomeScreen: 직전 요청에 refinement 함께 기억(다시 뽑기 일관성)"),
    ]:
        check(tok in perf_body or tok in home, msg, f"HomeScreen 누락: {tok}")
    check("onAiResult(res)" in perf_body and "onOfflineResult(null)" in perf_body,
          "HomeScreen: 결과 도착 시 기존 결과 교체(onOfflineResult(null)·onAiResult(res)) 유지", "결과 교체 흐름 점검")

    # 지워지는 시점 — [지우기] / [새로 분석] / [처음부터] · 교체(ReplyNoteApp) · 앱 종료
    clear_body = body_between(home, "fun clearAllRetained(scrollTop: Boolean) {", "fun clearCaptureOnly() {")
    for tok, msg in [
        ("sessionGeneration += 1", "HomeScreen: clearAllRetained — 진행 중 응답 무효화(세대 증가)"),
        ("onInputChange(\"\")", "HomeScreen: clearAllRetained — 붙여넣은 원문 지움"),
        ("onCheckedChange(emptySet())", "HomeScreen: clearAllRetained — 체크리스트 지움"),
        ("onClearImage()", "HomeScreen: clearAllRetained — 캡처 지움"),
        ("onOfflineResult(null)", "HomeScreen: clearAllRetained — 오프라인 결과 지움"),
        ("onAiResult(null)", "HomeScreen: clearAllRetained — AI 결과 지움"),
        ("aiError = \"\"", "HomeScreen: clearAllRetained — 오류 메시지 지움"),
        ("lastRequest = null", "HomeScreen: clearAllRetained — 직전 요청 지움"),
        ("refineChips = emptySet()", "HomeScreen: clearAllRetained — 선택 칩 지움"),
        ("refineText = \"\"", "HomeScreen: clearAllRetained — 한 줄 피드백 지움"),
        ("refinementHistory.clear()", "HomeScreen: clearAllRetained — AI 대화 기록(reﬁnementHistory) 지움"),
        ("onIncomingNoteClear()", "HomeScreen: clearAllRetained — 안내 배너 초기화"),
        ("scrollState.animateScrollTo(0)", "HomeScreen: clearAllRetained(scrollTop=true) — 새로 분석은 맨 위로"),
    ]:
        check(tok in clear_body, msg, f"clearAllRetained 누락: {tok}")
    check(home.count("clearAllRetained(scrollTop = false)") >= 3,
          "HomeScreen: [지우기]·[처음부터] 등에서 clearAllRetained(scrollTop=false) 호출(3곳 이상)",
          f"clearAllRetained(false) 호출 수: {home.count('clearAllRetained(scrollTop = false)')}")
    check("clearAllRetained(scrollTop = true)" in home and "t.btnNewAnalysis" in home,
          "HomeScreen: [새로 분석] 버튼(t.btnNewAnalysis) → clearAllRetained(scrollTop=true)",
          "HomeScreen: [새로 분석] 버튼 누락")
    check("ActionButton(t.btnClear, modifier = Modifier.weight(1f)) { clearAllRetained(scrollTop = false) }" in home,
          "HomeScreen: 결과 아래 [지우기] 버튼 → 캡처·원문·대화 기록 함께 정리", "HomeScreen: 결과 아래 [지우기] 버튼 점검")
    check("onClearImage = { clearCaptureOnly() }" in home and "contentDescription = t.previewClear" in home
          and "onClearImage()" in home,
          "HomeScreen: 첨부 영역 작은 × 해제 버튼 → clearCaptureOnly() (캡처·파생 결과·기록만 정리 · 원문 유지)",
          "HomeScreen: 캡처 × 해제 버튼 점검")
    # ── v2.5.2 통합 입력창(UnifiedComposerCard) — 분리된 큰 버튼 2개 + 말 붙여넣기 카드를 대체 ──
    check("BigActionButton(" not in home and "t.bigCaptureTitle" not in home and "t.bigPasteTitle" not in home
          and "pasteOpen" not in home.replace("'말 붙여넣기' 펼침 상태(pasteOpen)는 없어졌습니다", ""),
          "HomeScreen: 분리된 [대화 캡처 올리기]·[말 붙여넣기] 큰 버튼 카드 제거(UnifiedComposerCard 로 교체)",
          "HomeScreen: 옛 큰 버튼 카드 잔존")
    for tok, msg in [
        ("UnifiedComposerCard(", "HomeScreen: 통합 입력 카드 UnifiedComposerCard 호출"),
        ("private fun UnifiedComposerCard(", "HomeScreen: UnifiedComposerCard 정의"),
        ("t.unifiedComposerPlaceholder", "HomeScreen: 입력창 placeholder(캡처를 올리거나 말을 적어 주세요 (둘 다 OK))"),
        ("t.unifiedAddPhoto", "HomeScreen: [ + ] 사진 추가 버튼 설명(unifiedAddPhoto)"),
        ("t.unifiedVoiceBtn", "HomeScreen: [ 🎙️ ] 말로 입력 버튼 설명(unifiedVoiceBtn)"),
        ("t.unifiedVoicePrompt", "HomeScreen: 음성 인식 프롬프트(unifiedVoicePrompt)"),
        ("t.unifiedAnalyzeBtn", "HomeScreen: [ 분석하기 ] 버튼(unifiedAnalyzeBtn)"),
        ("t.unifiedAnalyzeBusy", "HomeScreen: 분석 중 라벨(unifiedAnalyzeBusy)"),
        ("t.unifiedPrivacyNote", "HomeScreen: 프라이버시 1줄 안내(unifiedPrivacyNote)"),
        ("onPickImage = onPickImage", "HomeScreen: [ + ] → 기존 사진 선택기(onPickImage) 연결"),
        ("onVoice = { startComposerVoiceInput() }", "HomeScreen: [ 🎙️ ] → 통합 입력창 음성 입력 연결"),
        ("onClearImage = { clearCaptureOnly() }", "HomeScreen: 캡처 × 해제 → clearCaptureOnly()"),
        ("onClearAll = { clearAllRetained(scrollTop = false) }", "HomeScreen: 입력창 글 지우기 × → clearAllRetained(false)"),
        ("startComposerVoiceInput()", "HomeScreen: 통합 입력창 음성 입력 함수"),
        ("composerVoiceLauncher", "HomeScreen: 통합 입력창 음성 런처(StartActivityForResult)"),
        ('input.trimEnd() + " " + spoken', "HomeScreen: 인식된 말을 입력창에 이어 붙임"),
        ("onInputChange(merged)", "HomeScreen: 음성 인식 결과를 원문(input)에 반영"),
        ("t.draftReviewNoVoice", "HomeScreen: 음성 인식 앱 없음 안내(기존 문구 재사용)"),
        ("onReadClipboard: () -> String,", "HomeScreen: onReadClipboard 파라미터 유지(ReplyNoteApp 호환 · 변경 0)"),
    ]:
        check(tok in home, msg, f"HomeScreen 누락: {tok}")

    comp_body = body_between(home, "private fun UnifiedComposerCard(", "/** 통합 입력창 [ + ] 버튼의 플러스 글리프")
    for tok, msg in [
        ("CardBox {", "UnifiedComposerCard: 웜 크림 CardBox(#FDFBF7 + #E2DACD 테두리)"),
        ("if (incomingImage != null) {", "UnifiedComposerCard: 첨부 영역은 사진이 있을 때만 상단 표시"),
        ("SharedImagePreview(incomingImage, t)", "UnifiedComposerCard: 캡처 썸네일(탭 → 전체화면 핀치 줌·더블탭)"),
        ("contentDescription = t.previewClear", "UnifiedComposerCard: 작은 × 해제 버튼"),
        (".clickable { onClearImage() }", "UnifiedComposerCard: × → 캡처 해제(원문 유지)"),
        ("OutlinedTextField(", "UnifiedComposerCard: 멀티라인 텍스트 입력"),
        ("minLines = 3", "UnifiedComposerCard: 멀티라인 minLines 3"),
        ("maxLines = 6", "UnifiedComposerCard: 멀티라인 maxLines 6"),
        ("t.unifiedComposerPlaceholder", "UnifiedComposerCard: placeholder"),
        ("trailingIcon = clearTrailing", "UnifiedComposerCard: 글 있을 때만 작은 지우기 ×"),
        ("PlusGlyph(", "UnifiedComposerCard: [ + ] 플러스 글리프"),
        ("contentDescription = t.unifiedAddPhoto", "UnifiedComposerCard: [ + ] 사진 추가 설명"),
        (".clickable(enabled = !busy) { onPickImage() }", "UnifiedComposerCard: [ + ] → Photo Picker 실행"),
        ('"🎙️"', "UnifiedComposerCard: [ 🎙️ ] 마이크 아이콘"),
        ("contentDescription = t.unifiedVoiceBtn", "UnifiedComposerCard: [ 🎙️ ] 말로 입력 설명"),
        (".clickable(enabled = !busy) { onVoice() }", "UnifiedComposerCard: [ 🎙️ ] → 시스템 음성 인식"),
        ("if (aiReady) {", "UnifiedComposerCard: AI 빌드일 때 [ 분석하기 ] 표시"),
        ("if (busy) t.unifiedAnalyzeBusy else t.unifiedAnalyzeBtn", "UnifiedComposerCard: [ 분석하기 ] 라벨/진행 라벨"),
        (".background(if (active) Gold else GoldDim)", "UnifiedComposerCard: [ 분석하기 ] 테라코타 Primary(#C05C3E)"),
        (".clickable(enabled = !busy) { onAnalyze() }", "UnifiedComposerCard: [ 분석하기 ] → onAnalyze"),
        ("Row(", "UnifiedComposerCard: 하단 1줄 액션 바"),
    ]:
        check(tok in comp_body, msg, f"UnifiedComposerCard 누락: {tok}")
    check("Arrangement.spacedBy(6.dp)" in comp_body and "Spacer(Modifier.weight(1f))" in comp_body,
          "UnifiedComposerCard: [+ · 🎙️] 왼쪽 / [분석하기] 오른쪽 1줄 액션 바", "UnifiedComposerCard: 액션 바 정렬 점검")
    check("기존 사진 선택기(Photo Picker · 권한 없음)" in comp_body and "앱 자체 녹음·권한 0개" in comp_body,
          "UnifiedComposerCard: 권한 0(Photo Picker · 시스템 음성 인식) 안내 주석", "UnifiedComposerCard: 권한 0 주석 누락")
    check("// ── 1) 첨부 영역" in comp_body and "// ── 2) 멀티라인 입력창" in comp_body and "// ── 3) 하단 1줄 액션 바" in comp_body,
          "UnifiedComposerCard: 구성 1) 첨부 영역 → 2) 입력창 → 3) 1줄 액션 바 순서", "UnifiedComposerCard: 구성 순서 점검")

    analyze_call = body_between(
        home,
        "UnifiedComposerCard(\n                t = t,",
        "Spacer(Modifier.height(6.dp))\n            // 프라이버시 1줄 안내",
    )
    for tok, msg in [
        ("consentForRegenerate = false", "통합 입력창 [분석하기]: 동의 팝업 재요청 모드 초기화"),
        ("consentRefineNote = null", "통합 입력창 [분석하기]: 대화창 피드백 재요청 모드 초기화"),
        ("showConsent = true", "통합 입력창 [분석하기]: 동의 팝업 표시(동의 후 runAi() → 사진·글 함께 전송)"),
        ("Toast.makeText(context, t.toastNeedContent, Toast.LENGTH_SHORT).show()", "통합 입력창 [분석하기]: 빈 입력 안내"),
    ]:
        check(tok in analyze_call, msg, f"통합 입력창 분석 흐름 누락: {tok}")

    # [분석하기] → 사진만 / 글만 / 둘 다 동시에: runAi() 는 incomingImage 와 input 을 함께 performAiAnalysis 로 넘깁니다.
    runai_body = body_between(home, "fun runAi(request: LastAiRequest? = null) {", "/** AI 대화창 입력칸의 칩")
    check("val usedText = request?.text ?: input" in runai_body and "val usedImage = if (request == null) incomingImage else null" in runai_body
          and "if (request == null && incomingImage == null && input.isBlank())" in runai_body,
          "HomeScreen: [분석하기] runAi() — 사진만 · 글만 · 둘 다(usedText + usedImage 동시 전달) 지원",
          "HomeScreen: runAi() 사진+글 동시 전달 점검")
    check("onAnalyze = {" in analyze_call or "onAnalyze = {" in home,
          "HomeScreen: 통합 입력창 [분석하기] 콜백 연결", "HomeScreen: onAnalyze 연결 누락")

    # v2.5.1 AI 대화창 (말풍선 스레드 + 칩 5 + 1줄 입력바 + 🎙️ + 전송)
    chat_body = body_between(home, "private fun AiChatSection(", "@Composable\nprivate fun UserChatBubble(")
    for tok, msg in [
        ("CardBox {", "AiChatSection: 웜 크림 CardBox"),
        ("Text(t.aiChatTitle", "AiChatSection: 제목 'AI 대화창'"),
        ("t.aiRefineTitle", "AiChatSection: '이거 아닌 것 같아 · 다시 받기'"),
        ("t.aiChatIntro", "AiChatSection: 첫 AI 소개 말풍선(aiChatIntro)"),
        ("UserChatBubble(turn.feedback)", "AiChatSection: 내 말풍선(오른쪽) 표시"),
        ("AiChatBubble(main = t.aiRefineBusy, detail = \"\")", "AiChatSection: 진행 중 AI 말풍선"),
        ("t.aiRefineDone", "AiChatSection: 완료 요약 말풍선(aiRefineDone)"),
        ("turn.summary", "AiChatSection: AI 응답 요약(reading) 표시"),
        ("t.aiRefineFailed", "AiChatSection: 실패 AI 말풍선"),
        ("turn.temperature", "AiChatSection: 완료 말풍선에 대화 온도 표시"),
        ("t.aiRefineHint", "AiChatSection: 입력 힌트 한 줄"),
        ("FlowRow(", "AiChatSection: 빠른 칩 FlowRow"),
        ("REFINE_CHIPS.forEach { id ->", "AiChatSection: 빠른 칩 5종 렌더"),
        ("RefineChip(", "AiChatSection: 작은 칩 컴포저블"),
        ("OutlinedTextField(", "AiChatSection: 1줄 채팅 입력바"),
        ("singleLine = true", "AiChatSection: 입력바 한 줄 고정"),
        ("t.aiRefinePlaceholder", "AiChatSection: 입력 placeholder"),
        ("t.aiRefineVoiceBtn", "AiChatSection: 🎙️ 마이크 버튼(contentDescription)"),
        ("\"🎙️\"", "AiChatSection: 🎙️ 마이크 아이콘"),
        ("t.aiChatSend", "AiChatSection: [전송] 버튼 라벨"),
        ("t.aiRefineSubmit", "AiChatSection: [전송] 버튼 설명('이 조건으로 다시 답장받기')"),
        ("t.aiRefineMemoryNote", "AiChatSection: 대화 기록 RAM 안내([지우기]/앱 종료 시 삭제)"),
        ("onRegenerate != null", "AiChatSection: 보조 [다시 뽑기] 유지"),
        ("MoreRepliesButton(", "AiChatSection: 보조 [답장 더 고르기](1줄 고정) 유지"),
        ("onOpenFind", "AiChatSection: 답장 더 고르기 콜백 연결"),
    ]:
        check(tok in chat_body, msg, f"AiChatSection 누락: {tok}")
    check("Arrangement.End" in chat_body and "Arrangement.Start" in chat_body,
          "AiChatSection: 내 말풍선 오른쪽(End) · AI 말풍선 왼쪽(Start)", "말풍선 정렬 점검")
    check("widthIn(max = 270.dp)" in home and "TerracottaTint" in home and "NavyDeep" in home,
          "AiChatSection: 말풍선(최대 270dp · 테라코타 틴트/웜 화이트 안쪽 면)", "말풍선 스타일 점검")
    check("RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 16.dp, bottomEnd = 4.dp)" in home
          and "RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 4.dp, bottomEnd = 16.dp)" in home,
          "AiChatSection: 말풍선 꼬리 모양(비대칭 라운드)", "말풍선 꼬리 모양 점검")

    for tok, msg in [
        ("data class RefinementTurn(", "HomeScreen: RefinementTurn (AI 대화창 한 차례 기록)"),
        ("val STATUS_SENDING = \"sending\"", "HomeScreen: 대화 기록 상태 sending"),
        ("val STATUS_DONE = \"done\"", "HomeScreen: 대화 기록 상태 done"),
        ("val STATUS_FAILED = \"failed\"", "HomeScreen: 대화 기록 상태 failed"),
        ("private val REFINE_CHIPS = listOf(\"shorter\", \"softer\", \"firmer\", \"wittier\", \"tone\")",
         "HomeScreen: 빠른 수정 칩 5종 키(shorter·softer·firmer·wittier·tone)"),
        ("t.aiRefineChipShorter", "HomeScreen: 칩 라벨 — 더 짧게"),
        ("t.aiRefineChipSofter", "HomeScreen: 칩 라벨 — 더 부드럽게"),
        ("t.aiRefineChipFirmer", "HomeScreen: 칩 라벨 — 더 단호하게"),
        ("t.aiRefineChipWittier", "HomeScreen: 칩 라벨 — 더 센스있게"),
        ("t.aiRefineChipTone", "HomeScreen: 칩 라벨 — 말투 바꾸기"),
        ("private const val MAX_REFINE_CHARS = 200", "HomeScreen: 한 줄 피드백 최대 200자"),
        ("fun buildRefineNote(): String", "HomeScreen: 칩+피드백을 하나의 수정 요청으로 합침(buildRefineNote)"),
        ("parts.joinToString(\" · \")", "HomeScreen: 말풍선에 보일 '칩 · 한 줄' 결합"),
        (".take(300)", "HomeScreen: refinementNote 300자 상한"),
        ("fun runRefine(note: String)", "HomeScreen: 피드백 재요청(runRefine)"),
        ("refinementHistory.add(RefinementTurn(id = turnId, feedback = note, status = RefinementTurn.STATUS_SENDING))",
         "HomeScreen: 보낸 피드백을 refinementHistory RAM 리스트에 추가"),
        ("refinementNote = note", "HomeScreen: runRefine → analyzeCapture refinementNote 전달"),
        ("fun submitRefine()", "HomeScreen: [전송] 처리(submitRefine)"),
        ("t.aiRefineNeedInput", "HomeScreen: 빈 전송 안내(aiRefineNeedInput)"),
        ("consentRefineNote = note", "HomeScreen: 전송 전 동의 팝업 연결(consentRefineNote)"),
        ("runRefine(note)", "HomeScreen: 동의 확인 후 runRefine 실행"),
        ("t.previewZoomHint", "HomeScreen: 캡처 미리보기 '탭해서 크게 보기' 유지"),
        ("detectTransformGestures", "HomeScreen: 핀치 확대(1~4배) 유지"),
        ("onDoubleTap", "HomeScreen: 더블탭 확대 유지"),
        ("SfxPlayer.playAiComplete(context)", "HomeScreen: AI 완료 효과음 유지"),
        ("performHapticFeedback(HapticFeedbackType.TextHandleMove)", "HomeScreen: 햅틱 유지"),
        ("zoomHint", "HomeScreen: 전체화면 확대 힌트 유지"),
        ("onOpenFind", "HomeScreen: 답장 더 고르기 연결 유지"),
        ("fun HomeScreen(", "HomeScreen: 진입 Composable 유지"),
        ("AiResultCard", "HomeScreen: AI 결과 카드 유지"),
        ("OfflineResultCard", "HomeScreen: 오프라인 결과 카드 유지"),
        ("heightIn(min = 44.dp)", "HomeScreen: MoreRepliesButton 최소 높이 44dp 유지"),
        ("overflow = TextOverflow.Ellipsis", "HomeScreen: MoreRepliesButton 말줄임 유지"),
        ("textAlign = TextAlign.Center", "HomeScreen: 버튼 글자 가운데 유지"),
    ]:
        check(tok in home, msg, f"HomeScreen 누락: {tok}")
    check("MutableList<RefinementTurn>" in home and "onIncomingNoteClear: () -> Unit" in home,
          "HomeScreen: refinementHistory·onIncomingNoteClear 파라미터", "HomeScreen: v2.5.1 파라미터 누락")
    check("rememberLauncherForActivityResult(" in home and "ActivityResultContracts.StartActivityForResult()" in home,
          "HomeScreen: 🎙️ 말로 입력 런처(StartActivityForResult)", "HomeScreen: 음성 런처 누락")
    for tok, msg in [
        ("RecognizerIntent.ACTION_RECOGNIZE_SPEECH", "HomeScreen: 표준 시스템 음성 인식 인텐트"),
        ("RecognizerIntent.EXTRA_RESULTS", "HomeScreen: 음성 인식 결과 텍스트(EXTRA_RESULTS) 받기"),
        ("RecognizerIntent.EXTRA_LANGUAGE", "HomeScreen: 앱 언어 → 음성 인식 Locale"),
        ("RecognizerIntent.EXTRA_PROMPT", "HomeScreen: 음성 인식 프롬프트(t.aiRefineVoicePrompt)"),
        ("feedbackRecognizerTag(lang)", "HomeScreen: 12개국어 음성 Locale 매핑"),
        ("catch (e: ActivityNotFoundException)", "HomeScreen: 음성 인식 앱 없음 크래시 방지"),
        ("t.draftReviewNoVoice", "HomeScreen: 음성 인식 앱 없음 안내(기존 문구 재사용)"),
        ("t.aiRefineVoicePrompt", "HomeScreen: 음성 인식 프롬프트 라벨"),
    ]:
        check(tok in home, msg, f"HomeScreen 음성 입력 누락: {tok}")
    check("onFeedbackChange = { v ->" in home and "MAX_REFINE_CHARS" in home,
          "HomeScreen: 한 줄 피드백 입력 상태 연결", "HomeScreen: 피드백 입력 연결 누락")
    check("onToggleChip = { id ->" in home and "refineChips + id" in home and "refineChips - id" in home,
          "HomeScreen: 빠른 칩 다중 선택 토글", "HomeScreen: 칩 토글 점검")
    check("refinementHistory.clear()" in home and home.count("refinementHistory.clear()") >= 3,
          "HomeScreen: [지우기]·[선택 해제]·새 분석 시 대화 기록 정리(3곳 이상)",
          f"refinementHistory.clear() 수: {home.count('refinementHistory.clear()')}")
    check("Media" + "Recorder" not in home and "Audio" + "Record" not in home and "setAudioSource" not in home,
          "HomeScreen: 앱 자체 녹음 API 0건 (RecognizerIntent 만 사용)", "HomeScreen: 녹음 API 발견")
    check(home.count("MoreRepliesButton(") == 4, "HomeScreen: MoreRepliesButton 정의 1 + 호출 3곳 보존(1줄 고정)",
          f"MoreRepliesButton 개수 {home.count('MoreRepliesButton(')}")
    check("ActionButton(\n                text = t.btnRegenerate" in home or "text = t.btnRegenerate" in home,
          "HomeScreen: 보조 [다시 뽑기] 버튼 유지", "HomeScreen: [다시 뽑기] 누락")
    check("consentForRegenerate = true" in home and "showConsent = true" in home,
          "HomeScreen: AI 전송 동의 팝업 흐름 유지", "HomeScreen: 동의 팝업 흐름 점검")
    check("if (aiReady && lastRequest != null)" in home,
          "HomeScreen: [다시 뽑기]는 직전 요청이 있을 때만 노출", "HomeScreen: 다시 뽑기 조건 점검")
    # v2.5.1 순서: 결과 카드 → AI 대화창 → 보조 줄 → 지우기/새로 분석
    i_res = home.index("AiResultCard(")
    i_chat_call = home.index("AiChatSection(")
    i_newbtn = home.index("t.btnNewAnalysis")
    check(i_res < i_chat_call < i_newbtn, "HomeScreen: 결과 카드 → AI 대화창 → [지우기]/[새로 분석] 순서",
          "HomeScreen: 결과/대화창/버튼 순서 점검")

    # ── D. ReplyNoteApp.kt ─────────────────────────────────────────────────
    app = read(os.path.join(PACK, "ReplyNoteApp.kt"))
    for tok, msg in [
        ("import androidx.activity.compose.BackHandler", "ReplyNoteApp: 시스템 뒤로가기 처리 import"),
        ("var homeMode by rememberSaveable", "ReplyNoteApp: 홈 모드 상태(뭐라 답하지/뭐라 보내지?)"),
        ("BackHandler(enabled = homeMode == 1) { homeMode = 0 }", "ReplyNoteApp: '뭐라 보내지?'에서 뒤로가기 → 홈 탭"),
        ("homeMode = 0", "ReplyNoteApp: 공유 수신·탭 이동 시 홈 모드 초기화"),
        ("homeMode = homeMode", "ReplyNoteApp: HomeScreen 에 홈 모드 전달"),
        ("onHomeModeChange = { homeMode = it }", "ReplyNoteApp: 홈 모드 변경 콜백"),
        ("draftOnlineSource = draftOnlineSource", "ReplyNoteApp: 온라인 훅을 HomeScreen 으로 전달"),
        ("OnlineDraftReviewSource()", "ReplyNoteApp: AI 주소 있을 때만 온라인 훅 생성"),
        ("import androidx.compose.runtime.mutableStateListOf", "ReplyNoteApp: refinementHistory 리스트 import"),
        ("val refinementHistory = remember { mutableStateListOf<RefinementTurn>() }",
         "ReplyNoteApp: AI 대화 기록 — 현재 세션 RAM 리스트(refinementHistory)"),
        ("refinementHistory = refinementHistory", "ReplyNoteApp: refinementHistory 를 HomeScreen 에 전달"),
        ("onIncomingNoteClear = { incomingNote = \"\" }", "ReplyNoteApp: onIncomingNoteClear 전달"),
    ]:
        check(tok in app, msg, f"ReplyNoteApp 누락: {tok}")
    tick_body = body_between(app, "LaunchedEffect(incomingTick) {", "val copyAndToast")
    check(tick_body.count("refinementHistory.clear()") >= 2 and tick_body.count("aiResult = null") >= 2
          and tick_body.count("offlineResult = null") >= 2,
          "ReplyNoteApp: 다른 캡처/새 텍스트로 교체(incomingTick) 시 이전 결과·대화 기록 정리",
          "ReplyNoteApp: 교체 시 정리 누락")
    check("rememberSaveable" not in body_between(app, "val refinementHistory", "val picker"),
          "ReplyNoteApp: refinementHistory 는 remember(RAM) — 디스크/저장 상태 없음", "refinementHistory 저장 점검")
    if os.path.exists(os.path.join(V25, "ReplyNoteApp.kt")):
        old_app = [l.strip() for l in read(os.path.join(V25, "ReplyNoteApp.kt")).splitlines() if l.strip()]
        new_app_set = set(l.strip() for l in app.splitlines() if l.strip())
        miss_app = [l for l in old_app if l not in new_app_set and l not in ALLOW_MISSING_V25_APP]
        check(not miss_app, "ReplyNoteApp: v2.5 모든 코드 줄 보존(기능 삭제 0)", f"ReplyNoteApp 삭제 줄: {miss_app[:6]}")

    # ── E. GeminiReplyProvider.kt ──────────────────────────────────────────
    gp = read(os.path.join(PACK, "GeminiReplyProvider.kt"))
    for tok, msg in [
        ("override suspend fun analyzeCapture(", "GeminiReplyProvider: 기존 인터페이스 override 유지"),
        ("suspend fun analyzeCapture(\n        imageBase64: String?,\n        mimeType: String?,\n        text: String?,\n        refinementNote: String?\n    ): AiAnalysis?",
         "GeminiReplyProvider: analyzeCapture(refinementNote) 오버로드"),
        ("val note = refinementNote?.trim().orEmpty().take(300)", "GeminiReplyProvider: refinementNote 300자 상한"),
        ("put(\"refinement\", note)", "GeminiReplyProvider: 요청 본문 refinement 1필드"),
        ("[사용자 수정 요청]", "GeminiReplyProvider: 하위 호환 text 보조 문구([사용자 수정 요청])"),
        ("postJson(\"/analyze\", payload)", "GeminiReplyProvider: 기존 /analyze 계약 유지(postJson)"),
        ("timeout", None),
    ]:
        if msg is None:
            continue
        check(tok in gp, msg, f"GeminiReplyProvider 누락: {tok}")
    check("connectTimeout = 10_000" in gp and "readTimeout = 30_000" in gp,
          "GeminiReplyProvider: 기존 타임아웃 계약 유지", "GeminiReplyProvider: 타임아웃 변경됨")
    check("note.isBlank() -> baseText" in gp and "baseText.isBlank() -> \"[사용자 수정 요청]\\n$note\"" in gp,
          "GeminiReplyProvider: note 없으면 기존 요청과 동일(text/refinement 미변경)", "GeminiReplyProvider: 기존 요청 호환 점검")
    check("JSONObject().apply {" in gp and "put(\"lang\", langProvider())" in gp,
          "GeminiReplyProvider: lang·기존 필드 유지", "GeminiReplyProvider: 기존 필드 점검")

    # ── F. proxy/worker.js ─────────────────────────────────────────────────
    wk = read(os.path.join(PACK, "proxy", "worker.js"))
    for tok, msg in [
        ("export const MAX_REFINEMENT_CHARS = 600;", "worker.js: refinement 상한 600자"),
        ("str(body.refinement)", "worker.js: body.refinement 읽기"),
        ("REFINEMENT_MARKER", "worker.js: 하위 호환 마커 상수"),
        ("[사용자 수정 요청]", "worker.js: 프롬프트 [사용자 수정 요청] 블록"),
        ("이 요청을 반드시 반영하고 요청하지 않은 부분은 유지하라", "worker.js: refinement 반영 지시"),
        ("cache-control': 'no-store'", "worker.js: 응답 no-store(내용 미보관) 유지"),
        ("path !== '/analyze' && path !== '/reply'", "worker.js: 엔드포인트 계약 유지(/analyze·/reply)"),
        ("normalizeLang(body.lang)", "worker.js: 12개국어 lang 정규화 유지"),
    ]:
        check(tok in wk, msg, f"worker.js 누락: {tok}")
    check("localStorage" not in wk and "caches.default" not in wk and "env.DB" not in wk and "env.KV" not in wk,
          "worker.js: 디스크/스토리지 저장 API 0건", "worker.js: 저장 API 발견")
    check("refinement" in wk and "MAX_TEXT_CHARS" in wk and "sanitizeMime" in wk,
          "worker.js: 기존 검증·정규화 로직 보존", "worker.js: 기존 로직 점검")

    # ── G. v2.5 기능(팔레트·초안 검수·폰트·스위치) 보존 ────────────────────
    scr = read(os.path.join(PACK, "DraftReviewScreen.kt"))
    for tok, msg in [
        ("fun DraftReviewScreen(", "DraftReviewScreen: 진입 Composable"),
        ('"opener", "friend", "some", "love", "work", "family", "group", "season"', "DraftReviewScreen: 관계 칩 8종"),
        ("t.relLabel(id)", "DraftReviewScreen: 관계 칩 12개국어 라벨"),
        ("OutlinedTextField(", "DraftReviewScreen: 큰 초안 입력창"),
        ("MiniCopy(t.btnClear)", "DraftReviewScreen: 지우기 버튼"),
        ("t.draftReviewSubmit", "DraftReviewScreen: '초안 검사받기' 버튼"),
        ("t.draftReviewVerdictOk", "DraftReviewScreen: 판정 배지 OK"),
        ("for (i in 1..5)", "DraftReviewScreen: 부담도 1~5 게이지"),
        ("t.draftReviewGhost", "DraftReviewScreen: 읽씹 위험"),
        ("t.tonePlain", "DraftReviewScreen: 담백 카드"),
        ("t.toneSoft", "DraftReviewScreen: 부드럽게 카드"),
        ("t.toneHumor", "DraftReviewScreen: 유머 카드"),
        ("t.draftReviewEditAgain", "DraftReviewScreen: [수정해서 다시 검사]"),
        ("t.draftReviewResubmit", "DraftReviewScreen: [이 문장으로 다시 검사]"),
        ("t.draftReviewOfflineNote", "DraftReviewScreen: 오프라인 폴백 안내"),
        ("t.draftReviewAiNote", "DraftReviewScreen: AI 검수 안내"),
        ("onScrollToTop", "DraftReviewScreen: 결과 시 맨 위 스크롤"),
        ("ActivityResultContracts.StartActivityForResult()", "DraftReviewScreen: 시스템 음성 인식 결과 수신"),
        ("RecognizerIntent.ACTION_RECOGNIZE_SPEECH", "DraftReviewScreen: 표준 시스템 음성 인식 인텐트"),
        ("catch (e: ActivityNotFoundException)", "DraftReviewScreen: 음성 인식 앱 없음 처리"),
        ("DraftReviewFallback.review(", "DraftReviewScreen: 오프라인 폴백 실연동"),
        ("onlineSource.review(text, rel, langCode)", "DraftReviewScreen: 온라인 Worker 훅 호출"),
    ]:
        check(tok in scr, msg, f"DraftReviewScreen 누락: {tok}")

    theme = read(os.path.join(PACK, "Theme.kt"))
    for hexv, nm in [
        ("0xFFF5F1EA", "배경 #F5F1EA"), ("0xFFFDFBF7", "카드 #FDFBF7"), ("0xFFE2DACD", "테두리 #E2DACD"),
        ("0xFF221E1B", "본문 잉크 #221E1B"), ("0xFF786E63", "보조 텍스트 #786E63"), ("0xFFC05C3E", "테라코타 #C05C3E"),
        ("0xFF52796F", "세이지 그린 #52796F"), ("0xFFEEE9E0", "스위치 트랙 #EEE9E0"), ("0xFFEFEAE1", "칩 배경 #EFEAE1"),
        ("0xFF5C5248", "칩 텍스트 #5C5248"), ("0xFFE3ECE9", "세이지 옅은 배경"), ("0xFFE7DFD2", "게이지 트랙"),
    ]:
        check(hexv in theme, f"Theme.kt: {nm} ({hexv})", f"Theme.kt: {hexv} ({nm}) 누락")
    check("lightColorScheme(" in theme and "val YeonSungDisplay: FontFamily" in theme and "R.font.yeon_sung" in theme,
          "Theme.kt: C. 에디토리얼 웜 크림 + 연성체(YeonSung) 유지", "Theme.kt: 팔레트/폰트 점검")
    check("val Navy = WarmBg" in theme and "val Gold = Terracotta" in theme,
          "Theme.kt: 기존 색 이름 호환 별칭 유지", "Theme.kt: 호환 별칭 누락")
    old_dark = ["0xFF070D1A", "0xFF101A2E", "0xFF18243C", "0xFF2A2414", "0xFFD9B978", "0xFFF4DFA8", "0xFF6FD3B0"]
    check(not any(o in theme for o in old_dark) and "F8C248" not in theme.upper(),
          "Theme.kt: 옛 남색·노랑 팔레트 0건", "Theme.kt: 옛 색상 잔존")
    comp = read(os.path.join(PACK, "Components.kt"))
    for tok, msg in [
        ("fontFamily = YeonSungDisplay", "Components.kt: AppHeader 간판 제목 연성체"),
        ("Pill(t.pillOnDevice, bg = SageTint, fg = Mint)", "Components.kt: '서버 미저장' 배지 세이지 틴트"),
        ("fun AppHeader(", "Components.kt: AppHeader 보존"),
        ("fun BigActionButton(", "Components.kt: BigActionButton 보존"),
    ]:
        check(tok in comp, msg, f"Components.kt 누락: {tok}")
    check("0xFF13261F" not in comp and "0xFF3A2E12" not in comp and "0xFF070D1A" not in comp,
          "Components.kt: 옛 어두운 하드코딩 색 0건", "Components.kt: 옛 하드코딩 색 잔존")
    old_hex = ["070D1A", "101A2E", "18243C", "13261F", "1B2942", "3A2E12"]
    hex_hits = []
    for name, txt in [("HomeScreen.kt", home), ("DraftReviewScreen.kt", scr)]:
        for h in old_hex:
            if h in txt:
                hex_hits.append((name, h))
    check(not hex_hits, "HomeScreen·DraftReviewScreen: 옛 남색/노랑 하드코딩 색 0건", f"옛 색상 잔존: {hex_hits}")
    check("SageTint" in home and "TrackWarm" in home and "TerracottaTint" in home and "ChipText" in home
          and "SageTint" in scr and "TrackWarm" in scr,
          "HomeScreen·DraftReviewScreen: 웜 크림 색 토큰 사용(세이지·테라코타 틴트 포함)", "웜 크림 색 토큰 사용 누락")

    font_path = os.path.join(PACK, "res", "font", "yeon_sung.ttf")
    if os.path.exists(font_path):
        fb_bytes = open(font_path, "rb").read(4)
        check(fb_bytes == b"\x00\x01\x00\x00" or fb_bytes[:4] == b"OTTO" or fb_bytes == b"true",
              "res/font/yeon_sung.ttf: TrueType 폰트 파일", "res/font/yeon_sung.ttf: 폰트 시그니처 이상")
        check(os.path.getsize(font_path) > 1_000_000, f"res/font/yeon_sung.ttf: {os.path.getsize(font_path):,} 바이트",
              "res/font/yeon_sung.ttf: 크기 비정상")
    lic_path = os.path.join(PACK, "licenses", "YeonSung_OFL.txt")
    if os.path.exists(lic_path):
        lic = read(lic_path)
        check("Yeon Sung Project Authors" in lic and "SIL Open Font License, Version 1.1" in lic,
              "licenses/YeonSung_OFL.txt: 저작권 + SIL OFL 1.1 라이선스 표기", "OFL 라이선스 표기 누락")

    # DraftReviewFallback / DraftReviewOnline (v2.5 파일 그대로)
    fb = read(os.path.join(PACK, "DraftReviewFallback.kt"))
    check(fb.startswith("package com.jujuv.replynote.engine") and "const val MAX_DRAFT_CHARS: Int = 500" in fb,
          "DraftReviewFallback: engine 패키지 · 500자 유지", "DraftReviewFallback 점검")
    onl = read(os.path.join(PACK, "DraftReviewOnline.kt"))
    check("class OnlineDraftReviewSource" in onl and 'put("mode", "review_draft")' in onl,
          "DraftReviewOnline: review_draft 훅 유지", "DraftReviewOnline 점검")

    # ── H. 권한 · 상표 ─────────────────────────────────────────────────────
    check(not any(f.lower().endswith("androidmanifest.xml") for _, _, fs in os.walk(PACK) for f in fs),
          "패치 폴더에 AndroidManifest 없음(매니페스트 변경 0)", "패치 폴더에 AndroidManifest 파일 존재")
    kt_files = [os.path.join(PACK, f) for f in os.listdir(PACK) if f.endswith(".kt")]
    kt_files += [os.path.join(PACK, "test", f) for f in os.listdir(os.path.join(PACK, "test")) if f.endswith(".kt")]
    phits = []
    for p in kt_files:
        t = read(p)
        for tok in PERM_TOKENS:
            if tok in t:
                phits.append((os.path.basename(p), tok))
    check(not phits, "권한·마이크 녹음 API 호출 0건(Kotlin 산출물 전체)", f"권한 관련 토큰 발견: {phits}")
    check("RecognizerIntent.ACTION_RECOGNIZE_SPEECH" in scr and "setAudioSource" not in scr
          and ("Audio" + "Record") not in scr and ("Audio" + "Record") not in home,
          "음성 입력: 시스템 인텐트(RecognizerIntent)만 사용 · 앱 자체 녹음 0 (초안 검수 + AI 대화창)",
          "음성 입력 구현 점검 필요")

    brand_hits = []
    check_files = kt_files + [os.path.join(PACK, "README_적용안내.md"), os.path.join(PACK, "proxy", "worker.js")]
    for p in check_files:
        t = read(p)
        hits = [b for b in BRANDS if b in t]
        if LINE_BRAND_RE.search(t):
            hits.append(LINE_NAME)
        if hits:
            brand_hits.append((os.path.basename(p), hits))
    check(not brand_hits, "타사 상표 0건(Kotlin·README·worker 전체)", f"타사 상표 발견: {brand_hits}")

    readme_path = os.path.join(PACK, "README_적용안내.md")
    if os.path.exists(readme_path):
        rm = read(readme_path)
        rperm = [tok for tok in PERM_TOKENS if tok in rm]
        check(not rperm, "README: 권한 관련 코드/키워드 토큰 0건", f"README 권한 토큰 발견: {rperm}")
        for kw in ["뭐라 보내지?", "뭐라 답하지", "HomeModeSwitch", "DraftReviewScreen", "DraftReviewFallback",
                   "DraftReviewOnline", "RecognizerIntent", "말로 입력", "초안 검사받기", "수정해서 다시 검사",
                   "오프라인", "권한", "I18n.kt", "testzip",
                   "에디토리얼 웜 크림", "#F5F1EA", "#FDFBF7", "#221E1B", "#C05C3E", "#52796F", "#EEE9E0",
                   "Theme.kt", "Components.kt", "YeonSung", "res/font/yeon_sung.ttf", "SIL OFL 1.1", "OFL",
                   # v2.5.1 필수 항목
                   "v2.5.1", "AI 대화창", "refinement", "refinementNote", "refinementHistory",
                   "더 짧게", "더 부드럽게", "더 단호하게", "더 센스있게", "말투 바꾸기",
                   "전송", "지우기", "새로 분석", "GeminiReplyProvider.kt", "worker.js", "proxy",
                   "onInputChange", "onClearImage", "usedText.isNotBlank", "자동 삭제", "diff_v251_to_v252.patch",
                   "[지우기]", "RAM",
                   # v2.5.2 필수 항목
                   "v2.5.2", "UnifiedComposerCard", "unifiedComposerPlaceholder", "unifiedAddPhoto",
                   "unifiedVoiceBtn", "unifiedVoicePrompt", "unifiedAnalyzeBtn", "unifiedAnalyzeBusy",
                   "unifiedPrivacyNote", "통합 입력창", "둘 다 OK", "사진 추가", "분석하기",
                   "197키", "1줄 액션 바", "Photo Picker", "AI 대화창", "스크롤"]:
            check(kw in rm, f"README: '{kw}' 항목 포함", f"README: '{kw}' 누락")

    # ── I. 테스트 ───────────────────────────────────────────────────────────
    tp = os.path.join(PACK, "test", "DraftReviewFallbackTest.kt")
    if os.path.exists(tp):
        tt = read(tp)
        n_cases = len(re.findall(r"\bCase\(", tt)) - 1
        check(n_cases >= 6, f"DraftReviewFallbackTest: 실전 예시 {n_cases}개 (6개 이상)",
              f"테스트 예시 {n_cases}개 — 6개 이상 필요")
        check("fun main()" in tt and "DraftReviewFallback.review(" in tt, "DraftReviewFallbackTest: JVM main 실행부",
              "테스트 main 누락")
    out1 = os.path.join(PACK, "test", "DraftReviewFallbackTest_output.txt")
    if os.path.exists(out1):
        o1 = read(out1)
        check("0 FAIL" in o1 and "[FAIL]" not in o1, "DraftReviewFallbackTest_output: FAIL 0건",
              "DraftReviewFallbackTest_output: FAIL 있음")
    out2 = os.path.join(PACK, "test", "worker_test_output.txt")
    if os.path.exists(out2):
        o2 = read(out2)
        check("70 PASS / 0 FAIL" in o2 and "[FAIL]" not in o2, "worker_test_output: 70 PASS / 0 FAIL (refinement 10건 포함)",
              "worker_test_output 점검")

    diffp = os.path.join(PACK, "diff_v251_to_v252.patch")
    if os.path.exists(diffp):
        df = read(diffp)
        check("-            BigActionButton(" in df or "-                title = t.bigCaptureTitle," in df,
              "diff 파일: 분리된 큰 버튼 카드 [대화 캡처 올리기] 제거(-) 확인", "diff 파일: 큰 버튼 카드 제거 증명 누락")
        check("+            UnifiedComposerCard(" in df and "+private fun UnifiedComposerCard(" in df,
              "diff 파일: UnifiedComposerCard 추가(+) 확인", "diff 파일: UnifiedComposerCard 추가 누락")
        check("unifiedComposerPlaceholder" in df and "unifiedAddPhoto" in df and "unifiedAnalyzeBtn" in df,
              "diff 파일: v2.5.2 신규 I18n 7키 추가 확인", "diff 파일: 신규 키 누락")
        check("startComposerVoiceInput" in df and "composerVoiceLauncher" in df,
              "diff 파일: 통합 입력창 🎙️ RecognizerIntent 런처 추가 확인", "diff 파일: 음성 런처 누락")
        check("I18n.kt" in df and "HomeScreen.kt" in df, "diff 파일: 변경 파일 범위(HomeScreen.kt · I18n.kt) 확인", "diff 파일 범위 점검")

    # ── J. v2.5.2 최소 범위 — HomeScreen.kt·I18n.kt 외 보존 파일 12종 바이트 동일 ──
    if os.path.isdir(V251):
        import hashlib

        def sha(p):
            return hashlib.sha256(open(p, "rb").read()).hexdigest()

        same_targets = [
            "ReplyNoteApp.kt", "GeminiReplyProvider.kt", "Theme.kt", "Components.kt",
            "DraftReviewScreen.kt", "DraftReviewFallback.kt", "DraftReviewOnline.kt",
            "proxy/worker.js", "proxy/worker.test.mjs",
            "res/font/yeon_sung.ttf", "licenses/YeonSung_OFL.txt",
            "test/DraftReviewFallbackTest.kt",
        ]
        changed_same = []
        for rel in same_targets:
            a, b = os.path.join(PACK, rel), os.path.join(V251, rel)
            if not (os.path.isfile(b) and os.path.isfile(a) and sha(a) == sha(b)):
                changed_same.append(rel)
        check(not changed_same, "최소 범위: HomeScreen.kt·I18n.kt 외 보존 파일 12종 v2.5.1 과 바이트 동일(변경 0)",
              f"보존해야 할 파일 변경: {changed_same}")
        check(sha(os.path.join(PACK, "HomeScreen.kt")) != sha(os.path.join(V251, "HomeScreen.kt"))
              and sha(os.path.join(PACK, "I18n.kt")) != sha(os.path.join(V251, "I18n.kt")),
              "최소 범위: 변경 파일은 HomeScreen.kt · I18n.kt (2개) 뿐", "변경 파일 점검")

    print("=== validate_v25.py (v2.5.2) ===")
    for p in passes:
        print("  [PASS]", p)
    for f_ in fails:
        print("  [FAIL]", f_)
    print(f"결과: {len(passes)} PASS / {len(fails)} FAIL")
    sys.exit(1 if fails else 0)


if __name__ == "__main__":
    main()
