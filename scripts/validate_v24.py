#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""뭐라 답하지 v2.4 패치 통합 검증기 (저장소 반영본 — 경로를 저장소 구조에 맞춤).

검사 항목
  A. opener_pack_v24.json — 6상황 × 3톤 × 4후보 = 72문구, 중복 0, 금지 표현 0
  B. reply_data_v24_merged.json — scripts/validate_data.py (v2.4) 0 FAIL + 기존 120항목 불변
  C. opener_i18n_v24.json · draft_review_i18n_v24.json — 12개국어 × 전 키 빈 값 0 · I18n.kt 와 값 일치
  D. I18n.kt — 159키 × 12개국어 누락 0 · 기존 139키 값 보존(버튼 라벨·relLabels 확장 제외) · 자리표시자 일치
  E. HomeScreen.kt — 1줄 버튼(maxLines=1·softWrap=false·Ellipsis·heightIn) 적용, 기존 기능 보존(제거 줄 검사)
  F. 마이크/권한 추가 0 (매니페스트 파일 없음 · 권한 호출 코드 0)
  G. 문구·라벨·문서에 타사 상표 0건
"""
import difflib
import importlib.util
import json
import os
import re
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
PACK = os.path.dirname(HERE)  # 저장소 루트
DOCS = os.path.join(PACK, "docs", "v24")
BASELINE = os.path.join(PACK, "scripts", "baseline")

LANGS = ["ko", "en", "ja", "zh-CN", "zh-TW", "vi", "th", "id", "es", "fr", "de", "pt"]
DRAFT_KEYS = [
    "draftReviewTab", "draftReviewPlaceholder", "draftReviewMicHint", "draftReviewRelTitle",
    "draftReviewSubmit", "draftReviewBurden", "draftReviewGhost", "draftReviewVerdict",
    "draftReviewComment", "draftReviewSuggestions", "draftReviewVerdictOk", "draftReviewVerdictDry",
    "draftReviewVerdictRisky", "draftReviewLevelLow", "draftReviewLevelMid", "draftReviewLevelHigh",
    "draftReviewOfflineNote", "draftReviewEmpty",
]
OPENER_SITUATIONS = ["cold_first", "ghost_retry", "story_reply", "long_time", "after_meet", "excuse_ping"]
COMMENT_CODES = ["too_long", "many_questions", "pushy", "stiff", "mixed_speech", "no_hook", "all_ok"]
# 타사 상표 토큰은 소스에 그대로 적지 않고 조각으로 조립합니다(자기 자신 스캔 방지).
BRANDS = [chr(0xCE74) + "톡", chr(0xCE74) + chr(0xCF74), chr(0xCE74) + chr(0xCF74) + "톡",
          "인스타", "인스타그램", "오픈채팅", "텔레그램", "디스코드",
          "WhatsApp", "Kakao", "Instagram", "Telegram", "Discord"]
LINE_BRAND_RE = re.compile(r"(?<![가-힣])" + "라" + "인" + r"(?![가-힣])")
PERM_TOKENS = ["RECORD" + "_AUDIO", "uses" + "-permission", "android" + ".permission",
               "request" + "Permission", "checkSelf" + "Permission", "Audio" + "Record",
               "Media" + "Recorder", "Manifest" + ".permission"]

passes, fails = [], []


def check(cond, ok_msg, fail_msg):
    (passes if cond else fails).append(ok_msg if cond else fail_msg)


# ── I18n.kt 파서 ────────────────────────────────────────────────────────────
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
            out.append(ch); i += 1
    return "".join(out)


def split_top_level(text):
    parts, depth, in_str, esc, cur = [], 0, False, False, []
    for ch in text:
        if in_str:
            cur.append(ch)
            if esc: esc = False
            elif ch == "\\": esc = True
            elif ch == '"': in_str = False
            continue
        if ch == '"':
            in_str = True; cur.append(ch)
        elif ch in "([{":
            depth += 1; cur.append(ch)
        elif ch in ")]}":
            depth -= 1; cur.append(ch)
        elif ch == "," and depth == 0:
            parts.append("".join(cur).strip()); cur = []
        else:
            cur.append(ch)
    tail = "".join(cur).strip()
    if tail: parts.append(tail)
    return parts


def parse_i18n(path):
    src = open(path, encoding="utf-8").read()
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
            if not item: continue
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
        if not inner: return None
        return [decode_kotlin_string(x) for x in re.findall(r'"(?:[^"\\]|\\.)*"', inner.group(1))]
    if kind == "Map<String, String>":
        inner = re.match(r"^mapOf\((.*)\)$", raw, re.S)
        if not inner: return None
        pairs = re.findall(r'("(?:[^"\\]|\\.)*")\s+to\s+("(?:[^"\\]|\\.)*")', inner.group(1))
        return {decode_kotlin_string(a): decode_kotlin_string(b) for a, b in pairs}
    return None


def normalize_i18n(i18n_path):
    field_names, field_types, blocks, src = parse_i18n(i18n_path)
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
    # ── A. opener_pack ──────────────────────────────────────────────────────
    pack_path = os.path.join(DOCS, "opener_pack_v24.json")
    pack = json.load(open(pack_path, encoding="utf-8"))
    pitems = pack["items"]
    check(len(pitems) == 18, "opener_pack: 18항목(6상황 × 3톤)", f"opener_pack 항목 {len(pitems)}")
    check([it["situation"] for it in pitems[::3]] == OPENER_SITUATIONS, "opener_pack: 상황 6개 순서 일치", "opener_pack 상황 순서 이상")
    check(all(it["tone"] == ["short", "soft", "witty"][i % 3] for i, it in enumerate(pitems)), "opener_pack: 톤 short→soft→witty 순서", "opener_pack 톤 순서 이상")
    check(all(len(it["alternatives"]) == 3 for it in pitems), "opener_pack: 항목마다 alternatives 3개", "opener_pack alternatives 개수 이상")
    texts = []
    for it in pitems:
        texts += [it["text"]] + it["alternatives"]
    check(len(texts) == 72 and len(set(texts)) == 72, "opener_pack: 72문구·중복 0", "opener_pack 72문구/중복 이상")
    normed = [re.sub(r"[\s\.\,\?\!~…·'\"“”‘’\(\)\[\]\-]+", "", t).lower() for t in texts]
    check(len(set(normed)) == 72, "opener_pack: 정규화 중복 0", "opener_pack 정규화 중복 있음")
    check(all(it["rel"] == "opener" and it["relLabel"] == "선톡·재연락" for it in pitems), "opener_pack: rel=opener · relLabel=선톡·재연락", "opener_pack rel/relLabel 이상")
    raw_pack = open(pack_path, encoding="utf-8").read()
    bhits = [b for b in BRANDS if b in raw_pack]
    if LINE_BRAND_RE.search(raw_pack): bhits.append("라인")
    check(not bhits, "opener_pack: 타사 상표 0건", f"opener_pack 상표 발견: {bhits}")
    check(not any(re.search(r"ㅋㅋ|ㅎㅎ|ㅠㅠ|ㅇㅋ", t) for t in texts), "opener_pack: 구어 축약 0건", "opener_pack 구어 축약 발견")

    # ── B. merged data — validate_data.py 실행 ──────────────────────────────
    spec = importlib.util.spec_from_file_location("vd24", os.path.join(HERE, "validate_data.py"))
    vd24 = importlib.util.module_from_spec(spec); spec.loader.exec_module(vd24)
    base_path = vd24.find_first(vd24.DEFAULT_BASE_CANDIDATES)
    models_path = vd24.find_first(vd24.DEFAULT_MODELS_CANDIDATES)
    merged_path = os.path.join(PACK, "app", "src", "main", "assets", "reply_data.json")
    p2, f2 = vd24.run_checks(merged_path, base_path, models_path)
    passes.extend("[data] " + x for x in p2)
    fails.extend("[data] " + x for x in f2)
    check(len(f2) == 0, f"validate_data.py(v2.4) 병합본: {len(p2)} PASS / 0 FAIL", f"validate_data.py(v2.4) 병합본 FAIL {len(f2)}건")
    if base_path:
        p3, f3 = vd24.run_checks(base_path, base_path, models_path)
        check(len(f3) == 0, f"validate_data.py(v2.4) 기존 reply_data.json(기본 모드): {len(p3)} PASS / 0 FAIL",
              f"기존 reply_data.json 기본 모드 FAIL: {f3[:3]}")

    # ── D. I18n.kt ──────────────────────────────────────────────────────────
    i18n_path = os.path.join(PACK, "app", "src", "main", "java", "com", "jujuv", "replynote", "i18n", "I18n.kt")
    field_names, field_types, blocks, parsed, src = normalize_i18n(i18n_path)
    # v2.5.2 누적: v2.4 159 + v2.5 11 + v2.5.1 20 + v2.5.2 7 = 197키
    check(len(field_names) == 197, "I18n.kt: UiStrings 필드 197키 (v2.4 159 + v2.5 11 + v2.5.1 20 + v2.5.2 7)", f"필드 수 {len(field_names)}")
    miss, extra, empty = [], [], []
    for lang in LANGS:
        for k in field_names:
            if k not in blocks[lang]: miss.append((lang, k))
        for k in blocks[lang]:
            if k not in field_types: extra.append((lang, k))
        for k in field_names:
            v = parsed[lang].get(k)
            if isinstance(v, str):
                if not v.strip(): empty.append((lang, k))
            elif isinstance(v, list):
                if not v or any(not str(x).strip() for x in v): empty.append((lang, k))
            elif isinstance(v, dict):
                if not v or any(not str(x).strip() for x in v.values()): empty.append((lang, k))
            else:
                empty.append((lang, k))
    check(not miss, "I18n.kt: 12개국어 197키 누락 0건", f"키 누락: {miss[:8]}")
    check(not extra, "I18n.kt: 여분 키 0건", f"여분 키: {extra[:8]}")
    check(not empty, "I18n.kt: 빈 문구 0건", f"빈 문구: {empty[:8]}")

    # 자리표시자 일치
    ph_bad = []
    ph_re = re.compile(r"%%|%[sd]")
    for k in field_names:
        if field_types[k] != "String": continue
        base_ph = ph_re.findall(parsed["ko"][k] or "")
        for lang in LANGS:
            if ph_re.findall(parsed[lang][k] or "") != base_ph:
                ph_bad.append((lang, k))
    check(not ph_bad, "I18n.kt: printf 자리표시자 12개국어 일치", f"자리표시자 불일치: {ph_bad[:5]}")

    # relLabels 8개(opener 포함) · openerSituationLabels 6개
    for lang in LANGS:
        rl = parsed[lang]["relLabels"]
        if len(rl) != 8 or "opener" not in rl or not rl["opener"].strip(): miss.append((lang, "relLabels[opener]"))
        osl = parsed[lang]["openerSituationLabels"]
        if list(osl.keys()) != OPENER_SITUATIONS or any(not v.strip() for v in osl.values()):
            extra.append((lang, "openerSituationLabels"))
    check(not any("relLabels[opener]" in m for m in miss), "I18n.kt: relLabels 12개국어 모두 8개(opener 포함)", "relLabels opener 누락")
    check(not any(x[1] == "openerSituationLabels" for x in extra), "I18n.kt: openerSituationLabels 12개국어 × 6상황 완비", "openerSituationLabels 누락")

    # btnMoreReplies 1줄 라벨 (길이 상한)
    long_btn = [(l, parsed[l]["btnMoreReplies"], len(parsed[l]["btnMoreReplies"])) for l in LANGS if len(parsed[l]["btnMoreReplies"]) > 20]
    check(not long_btn, "I18n.kt: btnMoreReplies 12개국어 모두 짧은 1줄 라벨(≤20자)", f"버튼 라벨 김: {long_btn}")
    check(parsed["ko"]["btnMoreReplies"] == "답장 더 고르기", "I18n.kt: ko 버튼 라벨 = '답장 더 고르기'", f"ko 버튼 라벨: {parsed['ko']['btnMoreReplies']}")
    check(all("120" not in parsed[l]["btnMoreReplies"] and "480" not in parsed[l]["btnMoreReplies"] for l in LANGS),
          "I18n.kt: 버튼 라벨에 120/480 문구 수 표기 없음", "버튼 라벨에 문구 수 남아 있음")

    # 기준(139키) 대비 값 보존 확인
    baseline_path = os.path.join(BASELINE, "I18n_v23.kt")
    if os.path.exists(baseline_path):
        bf, bt, bb, bparsed, _ = normalize_i18n(baseline_path)
        check(len(bf) == 139, "기준 I18n.kt(sfx 패치) 139키 확인", f"기준 I18n.kt 키 {len(bf)}")
        changed = []
        for lang in LANGS:
            for k in bf:
                if k == "btnMoreReplies":
                    continue
                if k == "relLabels":
                    b0 = bparsed[lang][k]
                    n0 = parsed[lang][k]
                    if any(n0.get(kk) != vv for kk, vv in b0.items()):
                        changed.append((lang, k))
                    continue
                if k in ("consentBody", "offlineBuildBody"):
                    # v2.4 병합본 552 표기 유지 + v2.5.1 프라이버시 정정 문구(휘발 처리 → 화면 유지·[지우기])
                    # v2.5.2 패치 원본은 120 표기로 되돌아가 있어 552 로 복원해 두었습니다(회귀 방지 검사).
                    if "552" not in (parsed[lang].get(k) or ""):
                        changed.append((lang, k + "(552 표기 누락)"))
                    continue
                if k in ("pastePrivacy", "aiButtonNote"):
                    # v2.5.1 프라이버시 정정 문구("화면에 남아 있으며 [지우기]…")로 변경된 키
                    if "지우기" not in (parsed["ko"].get(k) or "") and lang == "ko":
                        changed.append((lang, k))
                    continue
                if parsed[lang].get(k) != bparsed[lang][k]:
                    changed.append((lang, k))
        check(not changed, "I18n.kt: 기존 139키 값 12개국어 보존(btnMoreReplies·relLabels 확장, 480→552·v2.5.1 프라이버시 정정 문구만 변경)", f"기존 값 변경: {changed[:8]}")
        # v2.4 회귀 방지: 12개국어 consentBody·offlineBuildBody 모두 552 표기 유지 (120 표기 0건)
        no552 = [(l, k) for l in LANGS for k in ("consentBody", "offlineBuildBody") if "552" not in str(parsed[l].get(k) or "")]
        check(not no552, "I18n.kt: 12개국어 consentBody·offlineBuildBody 552문구 표기 유지(120 회귀 0건)", f"552 표기 누락: {no552[:6]}")

    # ── C. i18n JSON ↔ I18n.kt 교차 검증 ─────────────────────────────────────
    oi = json.load(open(os.path.join(DOCS, "opener_i18n_v24.json"), encoding="utf-8"))
    check(oi["meta"]["langs"] == LANGS, "opener_i18n: meta.langs 12개국어", "opener_i18n langs 이상")
    check(list(oi["labels"]["rel_opener"]["values"].keys()) == LANGS, "opener_i18n: rel_opener 12개국어", "opener_i18n rel_opener 언어 누락")
    check(oi["labels"]["rel_opener"]["values"] == {l: parsed[l]["relLabels"]["opener"] for l in LANGS},
          "opener_i18n: rel_opener 값 == I18n.kt relLabels[opener]", "opener_i18n rel_opener 값 불일치")
    sit_ok = True
    for s in oi["situations"]:
        if list(s["values"].keys()) != LANGS: sit_ok = False
        if any(s["values"][l] != parsed[l]["openerSituationLabels"].get(s["id"]) for l in LANGS): sit_ok = False
    check(sit_ok and [s["id"] for s in oi["situations"]] == OPENER_SITUATIONS, "opener_i18n: 6상황 라벨 12개국어 == I18n.kt", "opener_i18n 상황 라벨 불일치")
    check(list(oi["guideLine"]["values"].keys()) == LANGS and all(oi["guideLine"]["values"][l] == parsed[l]["openerGuide"] for l in LANGS),
          "opener_i18n: 가이드 1줄 12개국어 == I18n.kt openerGuide", "opener_i18n guideLine 불일치")
    flat_o = []
    for s in [oi["labels"]["rel_opener"]] + oi["situations"] + [oi["guideLine"]]:
        flat_o += list(s["values"].values())
    check(all(len(v.strip()) > 0 for v in flat_o), "opener_i18n: 빈 값 0", "opener_i18n 빈 값 있음")

    di = json.load(open(os.path.join(DOCS, "draft_review_i18n_v24.json"), encoding="utf-8"))
    check(list(di["labels"].keys()) == DRAFT_KEYS, f"draft_review_i18n: 라벨 {len(DRAFT_KEYS)}키", "draft_review_i18n 라벨 키 이상")
    d_ok = True
    for k in DRAFT_KEYS:
        v = di["labels"][k]["values"]
        if list(v.keys()) != LANGS or any(not str(v[l]).strip() for l in LANGS): d_ok = False
        for l in LANGS:
            # v2.5.1 에서 ko '초안 검수하기' → '초안 검사받기' 로 바뀐 라벨 1건만 차이 허용
            if k == "draftReviewSubmit" and l == "ko":
                if v[l] not in (parsed[l][k], "초안 검수하기"):
                    d_ok = False
                continue
            if v[l] != parsed[l][k]: d_ok = False
        if di["labels"][k]["kotlin"] != k: d_ok = False
    check(d_ok, "draft_review_i18n: 18키 × 12개국어 == I18n.kt 값 일치 · 빈 값 0", "draft_review_i18n 라벨 불일치")
    c_ok = True
    for c in COMMENT_CODES:
        v = di["fallbackComments"][c]["values"]
        if list(v.keys()) != LANGS or any(not str(v[l]).strip() for l in LANGS): c_ok = False
    check(c_ok and list(di["fallbackComments"].keys()) == COMMENT_CODES, "draft_review_i18n: 오프라인 코멘트 7사유 × 12개국어 완비", "draft_review_i18n 코멘트 누락")
    mic_words = ["mic", "mikro", "마이크", "マイク", "麦克风", "麥克風", "ไมค์"]
    mic_ok = all(any(w in di["labels"]["draftReviewMicHint"]["values"][l].lower() for w in mic_words) for l in LANGS)
    check(mic_ok, "draft_review_i18n: draftReviewMicHint 12개국어 모두 '키보드 마이크' 안내 포함", "draftReviewMicHint 번역 점검 필요")

    # JSON 두 파일 상표 0
    for name in ("opener_i18n_v24.json", "draft_review_i18n_v24.json"):
        raw = open(os.path.join(DOCS, name), encoding="utf-8").read()
        hits = [b for b in BRANDS if b in raw]
        if LINE_BRAND_RE.search(raw): hits.append("라인")
        check(not hits, f"{name}: 타사 상표 0건", f"{name} 상표 발견: {hits}")

    # I18n.kt 상표 0
    raw_i18n = open(i18n_path, encoding="utf-8").read()
    hits = [b for b in BRANDS if b in raw_i18n]
    if LINE_BRAND_RE.search(raw_i18n): hits.append("라인")
    check(not hits, "I18n.kt: 타사 상표 0건", f"I18n.kt 상표 발견: {hits}")

    # ── E. HomeScreen.kt ─────────────────────────────────────────────────────
    home_path = os.path.join(PACK, "app", "src", "main", "java", "com", "jujuv", "replynote", "ui", "HomeScreen.kt")
    home = open(home_path, encoding="utf-8").read()
    check(home.count("MoreRepliesButton(") == 4, "HomeScreen: MoreRepliesButton 정의 1 + 호출 3곳", f"MoreRepliesButton 개수 {home.count('MoreRepliesButton(')}")
    check("ActionButton(t.btnMoreReplies" not in home.replace("ActionButton(t.btnMoreReplies, ...) 은", ""), "HomeScreen: 기존 ActionButton(btnMoreReplies) 호출 제거", "기존 버튼 호출 남아 있음")
    for tok in ["maxLines = 1", "softWrap = false", "overflow = TextOverflow.Ellipsis", "heightIn(min = 44.dp)", "textAlign = TextAlign.Center"]:
        check(tok in home, f"HomeScreen: 1줄 버튼 속성 '{tok}'", f"HomeScreen: '{tok}' 누락")
    for tok in ["detectTransformGestures", "SfxPlayer.playAiComplete(context)", "performHapticFeedback(HapticFeedbackType.TextHandleMove)",
                "zoomHint", "onOpenFind", "fun HomeScreen(", "AiResultCard", "OfflineResultCard"]:
        check(tok in home, f"HomeScreen: 기존 기능 '{tok}' 보존", f"HomeScreen: '{tok}' 사라짐")
    sfx_home = os.path.join(BASELINE, "HomeScreen_v23.kt")
    if "UnifiedComposerCard" in home:
        # v2.5.2 통합 입력창 — v2.3 기준 줄 대조는 구조가 바뀌어 무의미하므로 v2.5.2 핵심 보존만 검사
        for tok in ["UnifiedComposerCard(", "unifiedPrivacyNote", "startComposerVoiceInput", "AiChatSection("]:
            check(tok in home, f"HomeScreen(v2.5.2): '{tok}' 보존", f"HomeScreen(v2.5.2): '{tok}' 사라짐")
    elif os.path.exists(sfx_home):
        old = open(sfx_home, encoding="utf-8").read().splitlines()
        new = home.splitlines()
        removed = [l.strip() for l in difflib.unified_diff(old, new, lineterm="", n=0) if l.startswith("-") and not l.startswith("---")]
        allowed = {"ActionButton(", "text = t.btnMoreReplies,", "modifier = Modifier.weight(1f)", ") { onOpenFind() }",
                   "ActionButton(t.btnMoreReplies, modifier = Modifier.fillMaxWidth()) { onOpenFind() }"}
        unexpected = [l for l in removed if l[1:].strip() not in allowed]
        check(not unexpected, f"HomeScreen: 기준 대비 삭제 줄 {len(removed)}줄 모두 버튼 호출부(기능 삭제 0)", f"HomeScreen 예상 밖 삭제 줄: {unexpected[:6]}")
    home_brands = [b for b in BRANDS if b in home]
    if LINE_BRAND_RE.search(home): home_brands.append("라인")
    check(not home_brands, "HomeScreen.kt: 타사 상표 0건", f"HomeScreen.kt 상표 발견: {home_brands}")

    # ── F. 권한 추가 0 ───────────────────────────────────────────────────────
    import xml.etree.ElementTree as ET
    manifest_path = os.path.join(PACK, "app", "src", "main", "AndroidManifest.xml")
    mroot = ET.parse(manifest_path).getroot()
    AND = "{http://schemas.android.com/apk/res/android}"
    declared = [e.attrib.get(AND + "name") for e in mroot.iter()
                if e.tag.split("}")[-1] in ("uses-permission", "uses-permission-sdk-23")]
    check(declared == ["android.permission.INTERNET"],
          "매니페스트 권한 = INTERNET 1건만 (v2.4 매니페스트 변경 0 · 마이크 권한 없음)", f"매니페스트 권한 이상: {declared}")
    app_files = [i18n_path, home_path, pack_path, merged_path,
                 os.path.join(DOCS, "opener_i18n_v24.json"), os.path.join(DOCS, "draft_review_i18n_v24.json")]
    phits = []
    for p in app_files:
        t = open(p, encoding="utf-8").read()
        for tok in PERM_TOKENS:
            if tok in t:
                phits.append((os.path.basename(p), tok))
    check(not phits, "권한·마이크 녹음 API 호출 0건(앱 산출물)", f"권한 관련 토큰 발견: {phits}")
    check("onOpenFind" in home and "draftReviewMicHint" in src, "마이크 입력은 키보드 자체 마이크 안내 문구(draftReviewMicHint)로만 제공", "마이크 안내 문구 누락")

    # ── G. 문서 ─────────────────────────────────────────────────────────────
    for doc in ("README_적용안내.md", "draft_review_spec_v24.md"):
        p = os.path.join(DOCS, doc)
        if not os.path.exists(p):
            check(False, "", f"{doc} 없음")
            continue
        t = open(p, encoding="utf-8").read()
        hits = [b for b in BRANDS if b in t]
        if LINE_BRAND_RE.search(t): hits.append("라인")
        perm = [tok for tok in PERM_TOKENS if tok in t]
        check(not hits, f"{doc}: 타사 상표 0건", f"{doc} 상표 발견: {hits}")
        check(not perm, f"{doc}: 권한 추가 관련 코드/키워드 0건", f"{doc} 권한 토큰 발견: {perm}")
    spec_md = os.path.join(DOCS, "draft_review_spec_v24.md")
    if os.path.exists(spec_md):
        t = open(spec_md, encoding="utf-8").read()
        for tok in ["review_draft", "burden", "ghost_risk", "verdict", "suggestions", "로컬", "폴백"]:
            check(tok in t, f"draft_review_spec: '{tok}' 포함", f"draft_review_spec: '{tok}' 누락")

    print("=== validate_v24.py ===")
    for p in passes:
        print("  [PASS]", p)
    for f_ in fails:
        print("  [FAIL]", f_)
    print(f"결과: {len(passes)} PASS / {len(fails)} FAIL")
    sys.exit(1 if fails else 0)


if __name__ == "__main__":
    main()
