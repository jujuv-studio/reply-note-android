#!/usr/bin/env python3
"""12개국어 글로벌 + 5개국어 오프라인 폴백 정적 검사.

1) I18n.kt: UiStrings 필드(키) 130개를 12개 언어가 빠짐없이 채웠는지(누락 0 · 여분 0),
   printf 자리표시자(%s·%d·%%) 순서/개수가 ko와 같은지, 빈 문구가 없는지
2) Langs.SUPPORTED 와 proxy/worker.js SUPPORTED_LANGS 가 같은 12개 코드인지
3) res/values*/strings.xml 12개 로케일 XML 파싱 + app_name 존재
4) 모든 .kt · .js 파일의 중괄호/괄호 균형(문자열·주석 제외)
5) PLAY_STORE_PACKAGE.md 글로벌 마켓(ko·en·ja·zh-CN·zh-TW·vi·es) 제목 ≤30자 · 짧은 설명 ≤80자 · 핵심 소개 ≤4000자
6) 타사 상표 토큰 0건 · 비밀키/API 키 패턴 0건
7) assets/reply_data_i18n.json: 핵심 5개국어(en·ja·zh-TW·vi·es) × 5카테고리 × 3톤 = 75개
   키·빈 값·중복 검사 + 앱 연동(ReplyRepository/ReplyEngine/FindScreen/HomeScreen/DiagnosisEngine) 확인
"""
import os
import re
import sys
import xml.etree.ElementTree as ET
from collections import Counter

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
I18N_KT = os.path.join(ROOT, "app", "src", "main", "java", "com", "jujuv", "replynote", "i18n", "I18n.kt")
RES_DIR = os.path.join(ROOT, "app", "src", "main", "res")
WORKER_JS = os.path.join(ROOT, "proxy", "worker.js")
PLAY_MD = os.path.join(ROOT, "PLAY_STORE_PACKAGE.md")

LANGS = ["ko", "en", "ja", "zh-CN", "zh-TW", "vi", "th", "id", "es", "fr", "de", "pt"]
RES_DIRS = ["values", "values-en", "values-ja", "values-zh-rCN", "values-zh-rTW", "values-vi",
            "values-th", "values-in", "values-es", "values-fr", "values-de", "values-pt"]
GLOBAL_MARKETS = ["ko", "en", "ja", "zh-CN", "zh-TW", "vi", "es"]
REPLY_I18N_JSON = os.path.join(ROOT, "app", "src", "main", "assets", "reply_data_i18n.json")
REPLY_LANGS = ["en", "ja", "zh-TW", "vi", "es"]
REPLY_CATEGORIES = ["unread_recovery", "soft_decline", "work_thanks", "friend_checkin", "some_flirt"]
REPLY_TONES = ["short", "soft", "witty"]
REPLY_FIELDS = ["id", "lang", "category", "tone", "text", "tip"]
# 5개국어 폴백이 없는 나머지 지원 언어 → en 폴백으로 대체
EN_FALLBACK_LANGS = ["zh-CN", "th", "id", "fr", "de", "pt"]
KOTLIN_SRC = os.path.join(ROOT, "app", "src", "main", "java", "com", "jujuv", "replynote")
PLACEHOLDER_RE = re.compile(r"%%|%[sd]")
FORBIDDEN = ["카톡", "카카오", "인스타", "오픈채팅", "Kakao", "kakao", "Instagram", "WhatsApp", "Telegram", "텔레그램"]
SECRET_PATTERNS = [
    ("google_api_key", re.compile(r"AIza[0-9A-Za-z\-_]{20,}")),
    ("openai_sk", re.compile(r"sk-[A-Za-z0-9]{20,}")),
    ("github_pat", re.compile(r"gh[pousr]_[A-Za-z0-9]{20,}")),
    ("aws_ak", re.compile(r"AKIA[0-9A-Z]{16}")),
    ("private_key", re.compile(r"-----BEGIN [A-Z ]*PRIVATE KEY-----")),
    ("hardcoded_secret", re.compile(r"(?i)(api[_-]?key|secret|password|passwd)\s*[:=]\s*[\"'][^\"']{8,}[\"']")),
]

fails = []
passes = []


def check(cond, ok_msg, fail_msg):
    if cond:
        passes.append(ok_msg)
    else:
        fails.append(fail_msg)


def decode_kotlin_string(tok):
    """따옴표로 감싼 Kotlin 문자열 리터럴 하나를 실제 문자열로."""
    assert tok.startswith('"') and tok.endswith('"')
    out = []
    i = 1
    end = len(tok) - 1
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
    """괄호 밖의 쉼표로만 나눕니다."""
    parts = []
    depth = 0
    in_str = False
    esc = False
    cur = []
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
    src = open(path, encoding="utf-8").read()
    # UiStrings 필드
    m = re.search(r"data class UiStrings\((.*?)\n\)", src, re.S)
    fields = re.findall(r"^\s*val\s+(\w+)\s*:\s*([\w<> ,]+?),?\s*$", m.group(1), re.M) if m else []
    field_names = [f for f, _ in fields]
    field_types = {f: t.strip() for f, t in fields}
    # 언어별 블록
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
            key, val = km.group(1), km.group(2).strip()
            entries[key] = val
        blocks[lang] = entries
    # Langs.SUPPORTED
    sm = re.search(r"val\s+SUPPORTED\s*:\s*List<String>\s*=\s*listOf\((.*?)\)", src)
    supported = [decode_kotlin_string(x) for x in re.findall(r'"(?:[^"\\]|\\.)*"', sm.group(1))] if sm else []
    return field_names, field_types, blocks, supported, src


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


def strip_code(text, lang):
    """주석·문자열 리터럴을 지워 괄호만 남깁니다."""
    out = []
    i = 0
    n = len(text)
    while i < n:
        ch = text[i]
        nxt = text[i + 1] if i + 1 < n else ""
        if ch == "/" and nxt == "/":
            j = text.find("\n", i)
            i = n if j < 0 else j
            continue
        if ch == "/" and nxt == "*":
            j = text.find("*/", i + 2)
            i = n if j < 0 else j + 2
            continue
        if ch == '"' or (lang == "js" and (ch == "`" or ch == "'")):
            quote = ch
            i += 1
            while i < n:
                if text[i] == "\\":
                    i += 2
                    continue
                if text[i] == quote:
                    i += 1
                    break
                i += 1
            continue
        if lang == "js" and ch == "/":
            # 정규식 리터럴(/.../flags)은 문자열이 아니므로 통째로 건너뜁니다.
            prev = next((c for c in reversed(out) if not c.isspace()), "")
            if prev in "" or prev in "(=:,[!&|?{};+-*%<>":
                j = i + 1
                in_class = False
                while j < n:
                    c = text[j]
                    if c == "\\":
                        j += 2
                        continue
                    if c == "[":
                        in_class = True
                    elif c == "]":
                        in_class = False
                    elif c == "/" and not in_class:
                        j += 1
                        break
                    elif c == "\n":
                        break
                    j += 1
                i = j
                continue
        if lang == "kt" and ch == "'":
            i += 1
            while i < n:
                if text[i] == "\\":
                    i += 2
                    continue
                if text[i] == "'":
                    i += 1
                    break
                i += 1
            continue
        out.append(ch)
        i += 1
    return "".join(out)


def brace_check(path, lang):
    code = strip_code(open(path, encoding="utf-8").read(), lang)
    pairs = {")": "(", "]": "[", "}": "{"}
    stack = []
    for ch in code:
        if ch in "([{":
            stack.append(ch)
        elif ch in ")]}":
            if not stack or stack[-1] != pairs[ch]:
                return False, f"불일치 '{ch}'"
            stack.pop()
    if stack:
        return False, f"닫히지 않음 {''.join(stack)}"
    return True, ""


def run_reply_i18n_checks():
    """5개국어 오프라인 폴백(reply_data_i18n.json) 검사."""
    import json as _json
    try:
        with open(REPLY_I18N_JSON, encoding="utf-8") as f:
            doc = _json.load(f)
    except Exception as e:  # noqa
        check(False, "", f"assets/reply_data_i18n.json 파싱 실패: {e}")
        return
    check(True, "assets/reply_data_i18n.json JSON 파싱 성공", "")

    meta = doc.get("meta", {}) if isinstance(doc, dict) else {}
    items = doc.get("items", []) if isinstance(doc, dict) else []

    check(meta.get("langs") == REPLY_LANGS,
          f"reply_data_i18n.json meta.langs = 5개국어 {REPLY_LANGS}",
          f"meta.langs 불일치: {meta.get('langs')}")
    check(meta.get("fallbackLang") == "en",
          "meta.fallbackLang = en (그 외 지원 언어는 en 폴백)",
          f"meta.fallbackLang 이상: {meta.get('fallbackLang')}")
    check(meta.get("tones") == REPLY_TONES,
          "meta.tones = short/soft/witty",
          f"meta.tones 이상: {meta.get('tones')}")
    cats = meta.get("categories", [])
    cat_ids = [c.get("id") for c in cats]
    check(cat_ids == REPLY_CATEGORIES,
          f"meta.categories 5개 {REPLY_CATEGORIES}",
          f"meta.categories 이상: {cat_ids}")
    label_bad = []
    for c in cats:
        labels = c.get("labels", {})
        for lg in REPLY_LANGS:
            if not str(labels.get(lg, "")).strip():
                label_bad.append((c.get("id"), lg))
    check(not label_bad,
          "카테고리 라벨 5카테고리 × 5개국어 빈 값 0",
          f"카테고리 라벨 누락/빈 값: {label_bad[:8]}")
    counts = meta.get("counts", {})
    check(counts == {"perLang": 15, "perCategory": 3, "total": 75} and len(items) == 75,
          f"문구 75개 = 5개국어 × 15개 (counts {counts})",
          f"문구 수/카운트 이상: items={len(items)} counts={counts}")

    # 75개 키: 필수 필드 누락·빈 값
    field_missing = []
    field_empty = []
    for idx, it in enumerate(items):
        if not isinstance(it, dict):
            field_missing.append(idx)
            continue
        for fld in REPLY_FIELDS:
            if fld not in it:
                field_missing.append((it.get("id", idx), fld))
            elif not str(it.get(fld, "")).strip():
                field_empty.append((it.get("id", idx), fld))
    check(not field_missing,
          f"75개 항목 필수 키 {REPLY_FIELDS} 누락 0",
          f"필수 키 누락: {field_missing[:8]}")
    check(not field_empty,
          "75개 항목 빈 값 0 (id·lang·category·tone·text·tip)",
          f"빈 값: {field_empty[:8]}")

    # 언어·카테고리·톤 분포
    per_lang = Counter(it.get("lang") for it in items)
    per_cat = Counter((it.get("lang"), it.get("category")) for it in items)
    per_cell = Counter((it.get("lang"), it.get("category"), it.get("tone")) for it in items)
    check(per_lang == Counter({lg: 15 for lg in REPLY_LANGS}),
          "5개국어별 정확히 15문구씩 (en·ja·zh-TW·vi·es)",
          f"언어별 개수 이상: {dict(per_lang)}")
    want_cells = {(lg, cat): 3 for lg in REPLY_LANGS for cat in REPLY_CATEGORIES}
    check(dict(per_cat) == want_cells,
          "5개국어 × 5카테고리 칸마다 정확히 3문구 (25칸 × 3 = 75)",
          f"카테고리별 개수 이상: {[k for k, v in per_cat.items() if v != 3][:5]}")
    check(all(v == 1 for v in per_cell.values()) and len(per_cell) == 75,
          "카테고리 칸마다 short/soft/witty 3톤이 정확히 하나씩",
          f"톤 중복/누락: {[k for k, v in per_cell.items() if v != 1][:5]}")
    check(all(it.get("tone") in REPLY_TONES and it.get("category") in REPLY_CATEGORIES
              and it.get("lang") in REPLY_LANGS for it in items),
          "모든 항목의 lang·category·tone 값이 허용 목록 안",
          "허용 밖 lang/category/tone 값 존재")

    # id·중복
    ids = [it.get("id", "") for it in items]
    check(len(set(ids)) == len(ids) == 75,
          "문구 id 75개 모두 고유 (중복 0)",
          f"id 중복: {[k for k, v in Counter(ids).items() if v > 1][:5]}")
    id_pattern_bad = [it.get("id") for it in items
                      if it.get("id") != f"{it.get('lang')}_{it.get('category')}_{it.get('tone')}"]
    check(not id_pattern_bad,
          "id 규칙 = {lang}_{category}_{tone} (예: en_unread_recovery_short)",
          f"id 규칙 불일치: {id_pattern_bad[:5]}")
    text_dups = [k for k, v in Counter((it.get("lang"), it.get("text")) for it in items).items() if v > 1]
    check(not text_dups,
          "같은 언어 안 문구(text) 중복 0",
          f"문구 중복: {text_dups[:5]}")
    tip_dups = [k for k, v in Counter((it.get("lang"), it.get("tip")) for it in items).items() if v > 1]
    check(not tip_dups,
          "같은 언어 안 상황 팁(tip) 중복 0",
          f"팁 중복: {tip_dups[:5]}")

    # ko·기타 지원 언어 폴백 규칙(정적)
    check("ko" not in (meta.get("langs") or []) and "en" in (meta.get("langs") or []),
          "ko 는 폴백 파일에 넣지 않아 기존 한국어 120문구(reply_data.json)를 그대로 사용",
          "ko/en 폴백 규칙 이상")
    check(not any(lg in (meta.get("langs") or []) for lg in EN_FALLBACK_LANGS),
          f"나머지 지원 언어 {EN_FALLBACK_LANGS} 는 파일에 없음 → en 폴백으로 대체",
          "나머지 지원 언어가 폴백 파일에 들어 있음")

    # 금지 상표·비밀키 패턴
    raw = open(REPLY_I18N_JSON, encoding="utf-8").read()
    tm_hits = [tok for tok in FORBIDDEN if tok.lower() in raw.lower()]
    check(not tm_hits, "reply_data_i18n.json 타사 상표 0건", f"타사 상표 발견: {tm_hits[:5]}")
    sec_hits = []
    for name, pat in SECRET_PATTERNS:
        for mm in pat.finditer(raw):
            sec_hits.append((name, mm.group(0)[:40]))
    check(not sec_hits, "reply_data_i18n.json 비밀키·API 키 패턴 0건", f"비밀키 패턴: {sec_hits[:5]}")

    # 앱 연동(정적 확인)
    def src_of(rel):
        p = os.path.join(KOTLIN_SRC, rel)
        return open(p, encoding="utf-8").read() if os.path.exists(p) else ""

    repo = src_of(os.path.join("data", "ReplyRepository.kt"))
    models = src_of(os.path.join("data", "Models.kt"))
    engine = src_of(os.path.join("engine", "ReplyEngine.kt"))
    diag = src_of(os.path.join("engine", "DiagnosisEngine.kt"))
    find_ui = src_of(os.path.join("ui", "FindScreen.kt"))
    home_ui = src_of(os.path.join("ui", "HomeScreen.kt"))
    app_ui = src_of(os.path.join("ui", "ReplyNoteApp.kt"))
    saved_ui = src_of(os.path.join("ui", "SavedScreen.kt"))
    main_kt = src_of("MainActivity.kt")

    integration = [
        ('ReplyRepository: I18N_ASSET_NAME = "reply_data_i18n.json"',
         'I18N_ASSET_NAME = "reply_data_i18n.json"' in repo and "I18nReplyData" in repo),
        ("Models.kt: I18nReplyData·I18nReplyItem(id·lang·category·tone·text·tip) 스키마",
         all(x in models for x in ["data class I18nReplyData", "data class I18nReplyItem",
                                    "val category", "val tone", "val tip", "val lang"])),
        ("ReplyEngine: resolvedFallbackLang(ko→ko · 5개국어→원어 · 그 외→en 폴백)",
         "fun resolvedFallbackLang" in engine and "Langs.DEFAULT" in engine
         and "i18n.meta.fallbackLang" in engine and "fun fallbackCategories" in engine
         and "fun fallbackItemsInCategory" in engine and "fun searchFallback" in engine
         and "fun i18nItemById" in engine),
        ("ReplyEngine: 폴백 카테고리 5개 상수(unread_recovery·soft_decline·work_thanks·friend_checkin·some_flirt)",
         all(f'"{c}"' in engine for c in REPLY_CATEGORIES)),
        ("DiagnosisEngine: 오프라인 진단 결과에 fallbackCategory 연결",
         "fallbackCategory" in diag and "ReplyEngine.fallbackCategoryFor" in diag),
        ("FindScreen: 폴백 언어면 카테고리 칩·검색·팁 카드(engine.fallbackCategories·searchFallback)",
         "engine.fallbackCategories(lang)" in find_ui and "engine.searchFallback(lang, query)" in find_ui),
        ("HomeScreen: 오프라인 결과 다음 한 마디 3선을 언어별 폴백으로(replyEngine.fallbackItemsInCategory)",
         "fun HomeScreen" in home_ui and "lang: String" in home_ui
         and "replyEngine: ReplyEngine" in home_ui
         and "replyEngine.fallbackItemsInCategory(lang, fallbackCategory)" in home_ui),
        ("SavedScreen: 폴백 문구 즐겨찾기 표시(replyEngine.i18nItemById)",
         "i18nItemById" in saved_ui),
        ("ReplyNoteApp: HomeScreen 에 lang·replyEngine, FindScreen 에 lang 전달",
         "replyEngine = replyEngine" in app_ui and "lang = lang" in app_ui),
        ("MainActivity: ReplyEngine(repository.data, repository.i18n) 주입",
         "ReplyEngine(repository.data, repository.i18n)" in main_kt),
    ]
    bad_integration = [name for name, ok in integration if not ok]
    check(not bad_integration,
          f"앱 연동 정적 확인 {len(integration)}건 (Repository·Engine·Diagnosis·Find·Home·Saved·App·Main)",
          f"연동 누락: {bad_integration}")


def main():
    # ── 1) I18n.kt ──
    field_names, field_types, blocks, supported, src = parse_i18n(I18N_KT)
    check(len(field_names) > 100, f"UiStrings 필드(키) {len(field_names)}개 파싱", f"UiStrings 필드 파싱 실패({len(field_names)})")

    total_missing = 0
    total_extra = 0
    total_empty = 0
    placeholder_bad = []
    per_lang_counts = {}
    ko_values = {}
    parsed = {}
    for lang in LANGS:
        entries = blocks[lang]
        missing = [k for k in field_names if k not in entries]
        extra = [k for k in entries if k not in field_types]
        total_missing += len(missing)
        total_extra += len(extra)
        vals = {}
        for k in field_names:
            if k not in entries:
                vals[k] = None
                continue
            kind = re.sub(r"\s+", " ", field_types[k]).strip()
            v = parse_value(kind, entries[k])
            vals[k] = v
            if kind == "String":
                if not isinstance(v, str) or not v.strip():
                    total_empty += 1
            elif isinstance(v, list):
                if len(v) != 5 or any(not str(x).strip() for x in v):
                    total_empty += 1
            elif isinstance(v, dict):
                # v2.4: relLabels 8개(opener 추가) · openerSituationLabels 6개(상황 6)
                ok_sizes = (6,) if k == "openerSituationLabels" else (7, 8)
                if len(v) not in ok_sizes or any(not str(x).strip() for x in v.values()):
                    total_empty += 1
        parsed[lang] = vals
        per_lang_counts[lang] = len(entries)

    check(total_missing == 0, f"12개국어 키 누락 0건 (각 언어 {len(field_names)}키 × {len(LANGS)}개 언어)", f"키 누락 {total_missing}건")
    check(total_extra == 0, "12개국어 여분 키 0건", f"여분 키 {total_extra}건")
    check(total_empty == 0, "빈 문구 0건 (문자열·목록·맵 모든 항목 비어 있지 않음)", f"빈 문구 {total_empty}건")

    for k in field_names:
        kv = parsed["ko"][k]
        if not isinstance(kv, str):
            continue
        base = PLACEHOLDER_RE.findall(kv)
        for lang in LANGS:
            lv = parsed[lang][k]
            if isinstance(lv, str) and PLACEHOLDER_RE.findall(lv) != base:
                placeholder_bad.append((lang, k, PLACEHOLDER_RE.findall(lv), base))
    check(not placeholder_bad, "printf 자리표시자(%s·%d·%%) 12개국어 순서·개수 일치", f"자리표시자 불일치: {placeholder_bad[:5]}")
    check(parsed["ko"]["bandLabels"] == [
        "식어 가는 거리감 구간", "숨 고르기가 필요한 구간", "무난한 유지 구간", "편안한 호감 구간", "신뢰가 탄탄한 구간"
    ], "ko 5구간 라벨이 원본 reply_data.json과 동일", "ko 구간 라벨이 원본과 다름")
    check(all(len(parsed[l]["bandLabels"]) == 5 and len(parsed[l]["bandHints"]) == 5 and len(parsed[l]["bandAvoids"]) == 5 for l in LANGS), "모든 언어 5구간 라벨·해석·주의 5개씩", "구간 문구 개수 이상")
    check(all(len(parsed[l]["checklistLabels"]) == 8 for l in LANGS), "모든 언어 체크리스트 8항목 라벨", "체크리스트 라벨 누락")
    check(all(len(parsed[l]["relLabels"]) == 8 and "opener" in parsed[l]["relLabels"] for l in LANGS),
          "모든 언어 관계 라벨 8개(opener 선톡·재연락 포함)", "관계 라벨 누락")
    check(all(len(parsed[l]["openerSituationLabels"]) == 6 for l in LANGS),
          "모든 언어 선톡 상황 라벨 6개", "선톡 상황 라벨 누락")
    check(supported == LANGS, f"Langs.SUPPORTED = 12개국어 코드 {LANGS}", f"Langs.SUPPORTED 불일치: {supported}")
    native_bad = [l for l in LANGS if f'"{l}" -> ' not in src]
    check(not native_bad, "Langs.nativeName 12개 언어 원어 이름 존재", f"nativeName 누락: {native_bad}")

    # ── 2) worker.js SUPPORTED_LANGS ──
    wsrc = open(WORKER_JS, encoding="utf-8").read()
    wm = re.search(r"SUPPORTED_LANGS\s*=\s*\[(.*?)\]", wsrc)
    worker_langs = re.findall(r"'([^']+)'", wm.group(1)) if wm else []
    check(worker_langs == LANGS, "proxy/worker.js SUPPORTED_LANGS = 12개국어 코드 일치", f"worker SUPPORTED_LANGS 불일치: {worker_langs}")
    check("gemini-3.5-flash-lite" in wsrc and "gemini-3.1-flash-lite" in wsrc, "워커 기본/폴백 모델 상수(gemini-3.5-flash-lite → gemini-3.1-flash-lite) 존재", "워커 모델 상수 누락")
    check("GEMINI_FALLBACK_MODEL" in wsrc, "워커 env.GEMINI_FALLBACK_MODEL 사용", "GEMINI_FALLBACK_MODEL 미사용")
    lang_names_bad = [l for l in LANGS if f"{l}:" not in wsrc and f"'{l}':" not in wsrc]
    check(not lang_names_bad, "워커 LANG_NAMES·UNREADABLE_TEXT 에 12개 언어 코드 존재", f"워커 언어 이름 누락: {lang_names_bad}")

    # ── 2-2) 5개국어 오프라인 폴백 reply_data_i18n.json ──
    run_reply_i18n_checks()

    # ── 3) strings.xml 12개 로케일 ──
    res_ok = True
    res_detail = []
    for d in RES_DIRS:
        p = os.path.join(RES_DIR, d, "strings.xml")
        if not os.path.exists(p):
            res_ok = False
            res_detail.append(d + " 없음")
            continue
        try:
            root = ET.parse(p).getroot()
            names = [el.attrib.get("name") for el in root.findall("string")]
            app = root.find("string[@name='app_name']")
            if root.tag != "resources" or app is None or not (app.text or "").strip():
                res_ok = False
                res_detail.append(d + " app_name 없음")
        except Exception as e:  # noqa
            res_ok = False
            res_detail.append(f"{d} XML 오류 {e}")
    check(res_ok, f"strings.xml {len(RES_DIRS)}개 로케일 XML 파싱 성공 + app_name 12개국어", f"strings.xml 문제: {res_detail}")
    app_names = {}
    for d in RES_DIRS:
        p = os.path.join(RES_DIR, d, "strings.xml")
        if os.path.exists(p):
            root = ET.parse(p).getroot()
            app = root.find("string[@name='app_name']")
            if app is not None and app.text:
                app_names[d] = app.text.strip()
    check(len(set(app_names.values())) == 12, "런처 이름 app_name 12개 로케일 모두 서로 다른 번역", f"app_name 중복: {app_names}")

    # ── 4) 괄호 균형 (.kt · .js) ──
    kt_files = []
    for dp, dn, fn in os.walk(os.path.join(ROOT, "app", "src")):
        for f in fn:
            if f.endswith(".kt"):
                kt_files.append(os.path.join(dp, f))
    for f in ("worker.js", "worker.test.mjs"):
        p = os.path.join(ROOT, "proxy", f)
        if os.path.exists(p):
            kt_files.append(p)
    bad_balance = []
    for p in sorted(kt_files):
        ok, why = brace_check(p, "js" if p.endswith(".js") or p.endswith(".mjs") else "kt")
        if not ok:
            bad_balance.append((os.path.relpath(p, ROOT), why))
    check(not bad_balance, f"Kotlin·JS {len(kt_files)}개 파일 중괄호·괄호 균형", f"괄호 불일치: {bad_balance}")
    check(len(kt_files) >= 18, f"소스 파일 수 확인 ({len(kt_files)}개)", f"소스 파일 수 부족({len(kt_files)})")

    # ── 5) PLAY_STORE_PACKAGE.md 글자 수 상한 ──
    md = open(PLAY_MD, encoding="utf-8").read()
    store_bad = []
    parsed_markets = {}
    for code in GLOBAL_MARKETS:
        bm = re.search(r"<!-- market:" + re.escape(code) + r" -->(.*?)<!-- /market:" + re.escape(code) + r" -->", md, re.S)
        if not bm:
            store_bad.append(f"{code}: 블록 없음")
            continue
        body = bm.group(1)
        tm = re.search(r"^- 앱 이름 \(≤30자\): (.+)$", body, re.M)
        sm = re.search(r"^- 짧은 설명 \(≤80자\): (.+)$", body, re.M)
        im = re.search(r"^- 핵심 소개 \(≤4000자\): (.+)$", body, re.M)
        if not (tm and sm and im):
            store_bad.append(f"{code}: 항목 누락")
            continue
        title, short, intro = tm.group(1).strip(), sm.group(1).strip(), im.group(1).strip()
        parsed_markets[code] = (title, short, intro)
        if len(title) > 30:
            store_bad.append(f"{code} 제목 {len(title)}자 > 30")
        if len(short) > 80:
            store_bad.append(f"{code} 짧은 설명 {len(short)}자 > 80")
        if len(intro) > 4000 or not intro:
            store_bad.append(f"{code} 핵심 소개 길이 {len(intro)}")
    check(not store_bad, f"PLAY_STORE_PACKAGE.md 글로벌 {len(GLOBAL_MARKETS)}개 마켓: 제목 ≤30자 · 짧은 설명 ≤80자 · 핵심 소개 ≤4000자",
          f"스토어 글자 수/항목 문제: {store_bad}")
    # 표의 글자 수 표기와 실제 길이 일치
    table_bad = []
    for code, (title, short, _i) in parsed_markets.items():
        if f"| **{len(title)} / 30** |" not in md or f"| **{len(short)} / 80** |" not in md:
            table_bad.append(code)
    check(not table_bad, "스토어 표의 글자 수 표기가 실제 길이와 일치", f"표 글자 수 불일치: {table_bad}")
    check(len(parsed_markets.get("ko", ("", "", ""))[2]) > 0 and "12개국어" in parsed_markets.get("ko", ("", "", ""))[2], "ko 핵심 소개에 12개국어 지원 안내 포함", "ko 핵심 소개 확인 필요")
    full_m = re.search(r"### 2-3\. 자세한 설명 \(≤4,000자\)\n```text\n(.*?)\n```", md, re.S)
    check(full_m is not None and len(full_m.group(1)) <= 4000, f"기존 자세한 설명(ko) {len(full_m.group(1)) if full_m else 0}자 ≤ 4,000자", "자세한 설명 길이 초과")

    # ── 6) 금지 상표·비밀키 패턴 ──
    scan_files = [I18N_KT, PLAY_MD, WORKER_JS]
    for d in RES_DIRS:
        p = os.path.join(RES_DIR, d, "strings.xml")
        if os.path.exists(p):
            scan_files.append(p)
    trademark_hits = []
    secret_hits = []
    for p in scan_files:
        text = open(p, encoding="utf-8").read()
        if p == PLAY_MD:
            # 원문 안내 문구("타사 상표는 쓰지 않았습니다")는 제외하고, 글로벌 마켓 문구 섹션만 검사
            s = text.find("## 2-4.")
            e = text.find("## 3. Data Safety")
            text = text[s:e] if s >= 0 and e > s else ""
        for tok in FORBIDDEN:
            if tok in text:
                trademark_hits.append((os.path.relpath(p, ROOT), tok))
        for name, pat in SECRET_PATTERNS:
            for mm in pat.finditer(text):
                secret_hits.append((os.path.relpath(p, ROOT), name, mm.group(0)[:40]))
    # 앱 소스 전체(문서 제외)에서도 비밀키 패턴 검사
    for dp, dn, fn in os.walk(os.path.join(ROOT, "app")):
        for f in fn:
            if f.endswith((".kt", ".xml", ".kts", ".json", ".md", ".pro")):
                p = os.path.join(dp, f)
                text = open(p, encoding="utf-8", errors="ignore").read()
                for name, pat in SECRET_PATTERNS:
                    for mm in pat.finditer(text):
                        secret_hits.append((os.path.relpath(p, ROOT), name, mm.group(0)[:40]))
    check(not trademark_hits, "12개국어 문구·스토어 문구에 타사 상표 0건", f"타사 상표 발견: {trademark_hits[:5]}")
    check(not secret_hits, "비밀키·API 키 하드코딩 패턴 0건 (app/·i18n·스토어 문서)", f"비밀키 패턴 발견: {secret_hits[:5]}")

    print("=== validate_i18n.py ===")
    for p in passes:
        print("  [PASS]", p)
    for f_ in fails:
        print("  [FAIL]", f_)
    print(f"결과: {len(passes)} PASS / {len(fails)} FAIL")
    sys.exit(1 if fails else 0)


if __name__ == "__main__":
    main()
