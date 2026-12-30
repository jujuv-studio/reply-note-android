#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""뭐라 답하지 v2.4 — reply_data.json 호환 검증기 (원본 validate_data.py 상위 호환)

원본 scripts/validate_data.py 의 모든 검사 규칙을 그대로 포함하고, v2.4 에서 추가된
`opener` 관계(선톡·재연락 18항목 = 72문구)가 병합된 데이터(138항목·552문구)도 검사합니다.

  · 기본 모드(관계 7개·120항목)  : 원본과 같은 기대값 (total 120 · expanded 480)
  · 병합 모드(opener 포함·138항목): 기존 120항목 그대로 + opener 18항목, total 138 · expanded 552
  · 두 모드 모두: 최상위 키 8개, 3톤, (관계·상황·톤) 칸마다 3톤 완비, id 고유,
    JSON 키 전수 ↔ Models.kt 매핑, 금지 표현 0건.

사용법:
  python3 scripts/validate_data.py                      # app/src/main/assets/reply_data.json 검사(기준 scripts/baseline)
  python3 scripts/validate_data.py <json경로> [--base 기존reply_data.json] [--models Models.kt]
  python3 scripts/validate_data.py --base-only          # 기존 reply_data.json 단독(기본 모드) 검사
"""
import json
import os
import re
import sys
from collections import Counter

HERE = os.path.dirname(os.path.abspath(__file__))
PACK = os.path.dirname(HERE)

# v2.4 저장소 반영본: 기본 대상은 앱 assets, 기준은 v2.3 스냅샷(scripts/baseline), 모델은 앱 Models.kt
DEFAULT_TARGET = os.path.join(PACK, "app", "src", "main", "assets", "reply_data.json")
DEFAULT_BASE_CANDIDATES = [
    os.path.join(PACK, "scripts", "baseline", "reply_data_v23.json"),
    os.path.join(PACK, "baseline_reply_data_v23.json"),
    "/workspace/downloads/reply_note_find_multi_patch/reply_data.json",
]
DEFAULT_MODELS_CANDIDATES = [
    os.path.join(PACK, "app", "src", "main", "java", "com", "jujuv", "replynote", "data", "Models.kt"),
    os.path.join(PACK, "Models.kt"),
    "/workspace/downloads/reply_note_find_multi_patch/Models.kt",
]

EXPECTED_TOP = ["meta", "rels", "tones", "items", "channels", "temperature", "principles", "readTips"]
BASE_RELS = ["work", "some", "love", "friend", "family", "group", "season"]
BASE_REL_COUNTS = {"work": 18, "some": 18, "love": 18, "friend": 18, "family": 18, "group": 18, "season": 12}
OPENER_SITUATIONS = ["cold_first", "ghost_retry", "story_reply", "long_time", "after_meet", "excuse_ping"]
OPENER_TONE_IDS = ["short", "soft", "witty"]
BRAND_TOKENS = ["카톡", "카카오", "카카오톡", "인스타", "인스타그램", "오픈채팅", "텔레그램", "디스코드",
                "WhatsApp", "Kakao", "Instagram", "Telegram", "Discord"]
BRAND_LINE_RE = re.compile(r"(?<![가-힣])라인(?![가-힣])")
OTHER_BANNED = ["내년"]


def find_first(paths):
    for p in paths:
        if p and os.path.exists(p):
            return p
    return None


def norm_text(s: str) -> str:
    """중복 검사용 정규화 — 공백·문장부호·기호 제거, 소문자."""
    return re.sub(r"[\s\.\,\?\!~…·'\"“”‘’\(\)\[\]\-]+", "", s).lower()


def run_checks(target_path, base_path, models_path):
    passes, fails = [], []

    def check(cond, ok_msg, fail_msg):
        (passes if cond else fails).append(ok_msg if cond else fail_msg)

    with open(target_path, encoding="utf-8") as f:
        data = json.load(f)
    models = open(models_path, encoding="utf-8").read() if models_path and os.path.exists(models_path) else ""

    # 1) 최상위 키
    check(list(data.keys()) == EXPECTED_TOP, f"최상위 키 8개 일치: {EXPECTED_TOP}", f"최상위 키 불일치: {list(data.keys())}")

    rel_ids = [r.get("id") for r in data.get("rels", [])]
    merged = "opener" in rel_ids
    items = data["items"]

    # 2) 카운트
    if merged:
        check(rel_ids == BASE_RELS + ["opener"], "rels 8개(기존 7 + opener) 순서 일치", f"rels 목록 불일치: {rel_ids}")
        check(len(items) == 138, "병합 문구 138항목 (기존 120 + opener 18)", f"문구 개수 {len(items)} != 138")
        check(data["meta"]["counts"]["total"] == 138, "meta.counts.total == 138", "meta.counts.total != 138")
        check(data["meta"]["counts"].get("expanded") == 552 and data["meta"]["counts"].get("alternativesPerTone") == 3,
              "meta.counts expanded 552 · alternativesPerTone 3 (138 × 4)", f"meta.counts 이상: {data['meta']['counts']}")
        tones = Counter(it["tone"] for it in items)
        check(tones == Counter({"short": 46, "soft": 46, "witty": 46}), f"3톤 46/46/46: {dict(tones)}", f"톤 분포 이상: {dict(tones)}")
        rels = Counter(it["rel"] for it in items)
        want = dict(BASE_REL_COUNTS, opener=18)
        check(rels == Counter(want), f"관계별 개수 {want}", f"관계별 개수 이상: {dict(rels)}")
    else:
        check(len(items) == 120, "문구 120개(기본 모드)", f"문구 개수 {len(items)} != 120")
        check(data["meta"]["counts"]["total"] == len(items), "meta.counts.total == 문구 수", "meta.counts.total 불일치")
        tones = Counter(it["tone"] for it in items)
        check(tones == Counter({"short": 40, "soft": 40, "witty": 40}), f"3톤 40/40/40: {dict(tones)}", f"톤 분포 이상: {dict(tones)}")
        rels = Counter(it["rel"] for it in items)
        check(rels == Counter(BASE_REL_COUNTS), f"관계별 개수 {BASE_REL_COUNTS}", f"관계별 개수 이상: {dict(rels)}")
        check(rel_ids == BASE_RELS, "rels 7개(id 순서)", f"rels 목록 불일치: {rel_ids}")

    check([t["id"] for t in data["tones"]] == ["short", "soft", "witty"], "tones = short/soft/witty", "tones 불일치")

    # 3) (관계, 상황, 톤) 칸마다 정확히 하나 · 3톤 완비
    cell = Counter((it["rel"], it["situation"], it["tone"]) for it in items)
    dup = [k for k, v in cell.items() if v != 1]
    check(not dup, " (관계·상황·톤) 중복 0", f"중복 셀: {dup[:5]}")
    cells = {}
    for it in items:
        cells.setdefault((it["rel"], it["situation"]), set()).add(it["tone"])
    bad_cells = [k for k, v in cells.items() if v != {"short", "soft", "witty"}]
    check(not bad_cells, f"(관계·상황) 칸 {len(cells)}개 모두 3톤 완비", f"3톤 누락 칸: {bad_cells[:5]}")
    check(len({it["id"] for it in items}) == len(items), "문구 id 중복 0", "문구 id 중복 있음")
    check(all(str(it["text"]).strip() for it in items), "모든 문구 text 비어 있지 않음", "빈 문구 있음")

    # 4) 온도 진단 규칙 (기존 그대로)
    temp = data["temperature"]
    check(len(temp.get("checklist", [])) == 8, "체크리스트 8항목", f"체크리스트 {len(temp.get('checklist', []))}개")
    check(temp.get("base_score") == 50 and temp.get("score_clamp") == [0, 100], "base_score 50 · clamp [0,100]", "base_score/clamp 불일치")
    weights = [c["weight"] for c in temp.get("checklist", [])]
    check(weights == [18, 14, 10, 8, -12, -18, -10, -14], f"체크 가중치 {weights}", f"체크 가중치 이상: {weights}")
    bands = temp.get("bands", [])
    check(len(bands) == 5, "온도 구간 5개", f"구간 {len(bands)}개")
    check(all(re.fullmatch(r"\d+-\d+", b["range"]) for b in bands), "구간 range 형식 'a-b'", "구간 range 형식 오류")
    check(all(b.get("next_reply", {}).get(k) for b in bands for k in ("formal", "casual", "warm")),
          "5구간 모두 다음 한 마디 3톤 존재", "next_reply 누락")
    metric_ids = [m["id"] for m in temp.get("text_rules", {}).get("metrics", [])]
    check(metric_ids == ["avg_len", "short_reply_ratio", "question_ratio", "url_ratio", "positive_kw", "cold_kw", "no_greeting_with_url"],
          "텍스트 규칙 7개 id 일치", f"텍스트 규칙 id 이상: {metric_ids}")
    extra = temp.get("extra_pack", {})
    check(all(extra.get("cancel_reply", {}).get(k) for k in ("formal", "casual", "warm"))
          and len(extra.get("link_bridge", [])) == 3 and len(extra.get("unread_rules", [])) == 4,
          "extra_pack(cancel_reply 3톤·link_bridge 3·unread_rules 4)", "extra_pack 구성 이상")

    # 5) 채널·원칙·읽씹 팁
    check(len(data.get("channels", [])) == 4, "채널 팁 4개", "채널 팁 4개 아님")
    check(all(set(c.keys()) == {"id", "label", "length", "tone", "avoid", "sample"} for c in data.get("channels", [])),
          "채널 키 6개 일치", "채널 키 불일치")
    check(len(data.get("principles", [])) == 6, "6원칙", "6원칙 아님")
    rt = data.get("readTips", {})
    check(set(rt.keys()) == {"reschedule", "link", "timing"} and len(rt["reschedule"]["replies"]) == 3
          and len(rt["link"]["bridge"]) == 3 and len(rt["timing"]) == 2, "readTips 구성 확인", "readTips 구성 이상")

    # 6) JSON 키 전수 ↔ Models.kt 매핑
    if models:
        keys = set()

        def walk(obj):
            if isinstance(obj, dict):
                for k, v in obj.items():
                    keys.add(k)
                    walk(v)
            elif isinstance(obj, list):
                for v in obj:
                    walk(v)

        walk(data)
        missing = []
        for k in sorted(keys):
            if f'@SerialName("{k}")' in models:
                continue
            if re.search(r"val\s+" + re.escape(k) + r"\s*:", models):
                continue
            missing.append(k)
        check(not missing, f"JSON 키 {len(keys)}개 전부 Models.kt 프로퍼티/@SerialName에 매핑", f"Models.kt에 없는 JSON 키: {missing}")

    # 7) 금지 표현(타사 상표·'내년') 0건
    raw = json.dumps(data, ensure_ascii=False)
    hits = {w: raw.count(w) for w in BRAND_TOKENS + OTHER_BANNED if raw.count(w) > 0}
    if BRAND_LINE_RE.search(raw):
        hits["라인(독립 토큰)"] = len(BRAND_LINE_RE.findall(raw))
    check(not hits, "데이터 내 타사 상표·'내년' 표현 0건", f"금지 표현 발견: {hits}")

    # 8) opener 병합 모드 전용: 72문구 전수·기존 120항목 불변·중복 0
    if merged:
        open_items = [it for it in items if it["rel"] == "opener"]
        check(len(open_items) == 18, "opener 항목 18개(상황 6 × 톤 3)", f"opener 항목 수 {len(open_items)}")
        check([it["situation"] for it in open_items[::3]] == OPENER_SITUATIONS,
              f"opener 상황 6개 순서 {OPENER_SITUATIONS}", f"opener 상황 순서 이상: {[it['situation'] for it in open_items[::3]]}")
        check(all(it["relLabel"] == "선톡·재연락" for it in open_items), "opener relLabel = 선톡·재연락", "opener relLabel 불일치")
        check(all(it["label"].strip() for it in open_items), "opener 상황 라벨 비어 있지 않음", "opener 상황 라벨 빈 값")
        bad_alt = [it["id"] for it in open_items if not isinstance(it.get("alternatives"), list) or len(it["alternatives"]) != 3 or any(not str(a).strip() for a in it["alternatives"])]
        check(not bad_alt, "opener 항목마다 alternatives 3개(빈 값 0)", f"alternatives 이상: {bad_alt[:5]}")
        phrases = []
        for it in open_items:
            phrases.append(it["text"])
            phrases.extend(it["alternatives"])
        check(len(phrases) == 72, f"opener 문구 6상황 × 3톤 × 4후보 = {len(phrases)}문구", f"opener 문구 수 {len(phrases)} != 72")
        check(len(set(phrases)) == 72, "opener 72문구 원문 중복 0", "opener 원문 중복 있음")
        normed = [norm_text(p) for p in phrases]
        check(len(set(normed)) == 72, "opener 72문구 정규화 중복 0(공백·문장부호 제외)", "opener 정규화 중복 있음")
        check(all(8 <= len(p) <= 140 for p in phrases), "opener 문구 길이 8~140자 범위",
              f"opener 길이 이상: {[(len(p), p[:20]) for p in phrases if not (8 <= len(p) <= 140)][:5]}")
        check(not any(re.search(r"ㅋㅋ|ㅎㅎ|ㅠㅠ|ㅇㅋ|ㅉㅉ", p) for p in phrases), "opener 구어 축약(ㅋㅋ·ㅎㅎ·ㅠㅠ·ㅇㅋ) 0건", "opener 구어 축약 발견")
        check(not any(re.search(r"https?://|www\.", p) for p in phrases), "opener URL 0건", "opener URL 발견")
        check(all("[" not in p and "]" not in p for p in phrases), "opener 빈칸([○○○]) 없음 — 그대로 복사 가능", "opener 빈칸 발견")
        all_norm = [norm_text(it["text"]) for it in items] + [norm_text(a) for it in items for a in it.get("alternatives", [])]
        check(len(set(all_norm)) == len(all_norm), f"병합 전체 {len(all_norm)}문구 정규화 중복 0(기존 480문구와 충돌 0)",
              "병합 전체 문구 중복 있음")
        # 기존 120항목/관계 7개가 기준 파일과 완전 동일한지
        if base_path and os.path.exists(base_path):
            base = json.load(open(base_path, encoding="utf-8"))
            check(items[:120] == base["items"], "기존 reply_data.json 120항목(480문구) 1글자도 변경 없음(딥 이퀄)",
                  "기존 120항목이 기준 파일과 다름")
            check(data["rels"][:7] == base["rels"], "기존 rels 7개 완전 동일", "기존 rels가 기준 파일과 다름")
            check(data["channels"] == base["channels"] and data["temperature"] == base["temperature"]
                  and data["principles"] == base["principles"] and data["readTips"] == base["readTips"],
                  "channels·temperature·principles·readTips 기존과 완전 동일", "기존 보조 섹션이 기준 파일과 다름")
            check(data["meta"]["appName"] == base["meta"]["appName"] and data["meta"]["title"] == base["meta"]["title"]
                  and data["meta"]["subtitle"] == base["meta"]["subtitle"], "meta appName/title/subtitle 기존과 동일", "meta 기본값 변경됨")
        else:
            check(False, "", "기준 reply_data.json 경로를 찾지 못해 기존 120항목 불변 비교를 건너뜀")
        # opener Pack 자체(파일 분리본)과 병합 결과가 같은지
        pack_path = os.path.join(PACK, "opener_pack_v24.json")
        if not os.path.exists(pack_path):
            pack_path = os.path.join(PACK, "docs", "v24", "opener_pack_v24.json")
        if os.path.exists(pack_path):
            pack = json.load(open(pack_path, encoding="utf-8"))
            check(pack["items"] == open_items, "opener_pack_v24.json items == 병합본 opener 18항목", "opener_pack_v24.json 과 병합본이 다름")
            check(pack["meta"]["counts"] == {"master": 0, "group": 0, "season": 0, "total": 18, "alternativesPerTone": 3, "expanded": 72},
                  "opener_pack counts = 18항목·72문구", f"opener_pack counts 이상: {pack['meta']['counts']}")

    return passes, fails


def main():
    args = sys.argv[1:]
    base_only = "--base-only" in args
    args = [a for a in args if a != "--base-only"]
    base_path = None
    models_path = None
    target_path = None
    i = 0
    while i < len(args):
        a = args[i]
        if a == "--base" and i + 1 < len(args):
            base_path = args[i + 1]; i += 2
        elif a == "--models" and i + 1 < len(args):
            models_path = args[i + 1]; i += 2
        else:
            target_path = a; i += 1
    base_path = base_path or find_first(DEFAULT_BASE_CANDIDATES)
    models_path = models_path or find_first(DEFAULT_MODELS_CANDIDATES)
    if target_path is None:
        target_path = base_path if (base_only and base_path) else DEFAULT_TARGET
    if not os.path.exists(target_path):
        print(f"[FAIL] 대상 JSON 없음: {target_path}")
        sys.exit(1)
    if not models_path:
        print("[WARN] Models.kt 를 찾지 못해 JSON 키 매핑 검사는 생략합니다.")
    passes, fails = run_checks(target_path, base_path, models_path)
    print("=== validate_data.py (v2.4) ===")
    print(f"대상: {target_path}")
    if base_path:
        print(f"기준: {base_path}")
    for p in passes:
        print("  [PASS]", p)
    for f_ in fails:
        print("  [FAIL]", f_)
    print(f"결과: {len(passes)} PASS / {len(fails)} FAIL")
    sys.exit(1 if fails else 0)


if __name__ == "__main__":
    main()
