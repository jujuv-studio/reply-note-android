#!/usr/bin/env python3
"""assets/reply_data.json 이 Models.kt 스키마·카운트·금지 표현과 정확히 맞는지 검산합니다."""
import json
import os
import re
import sys
from collections import Counter

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
DATA_PATH = os.path.join(ROOT, "app", "src", "main", "assets", "reply_data.json")
MODELS_PATH = os.path.join(ROOT, "app", "src", "main", "java", "com", "jujuv", "replynote", "data", "Models.kt")

fails = []
passes = []


def check(cond, ok_msg, fail_msg):
    if cond:
        passes.append(ok_msg)
    else:
        fails.append(fail_msg)


def main():
    with open(DATA_PATH, encoding="utf-8") as f:
        data = json.load(f)
    with open(MODELS_PATH, encoding="utf-8") as f:
        models = f.read()

    # 1) 최상위 키
    expected_top = ["meta", "rels", "tones", "items", "channels", "temperature", "principles", "readTips"]
    check(list(data.keys()) == expected_top, f"최상위 키 8개 일치: {expected_top}", f"최상위 키 불일치: {list(data.keys())}")

    # 2) 카운트
    items = data["items"]
    check(len(items) == 120, "문구 120개", f"문구 개수 {len(items)} != 120")
    check(data["meta"]["counts"]["total"] == len(items), "meta.counts.total == 문구 수", "meta.counts.total 불일치")
    tones = Counter(it["tone"] for it in items)
    check(tones == Counter({"short": 40, "soft": 40, "witty": 40}), f"3톤 40/40/40: {dict(tones)}", f"톤 분포 이상: {dict(tones)}")
    rels = Counter(it["rel"] for it in items)
    want_rels = {"work": 18, "some": 18, "love": 18, "friend": 18, "family": 18, "group": 18, "season": 12}
    check(rels == Counter(want_rels), f"관계별 개수 {dict(rels)}", f"관계별 개수 이상: {dict(rels)}")
    check([r["id"] for r in data["rels"]] == list(want_rels.keys()), "rels 7개(id 순서)", "rels 목록 불일치")
    check([t["id"] for t in data["tones"]] == ["short", "soft", "witty"], "tones = short/soft/witty", "tones 불일치")

    # 3) (관계, 상황) 칸마다 3톤이 정확히 하나씩
    cell = Counter((it["rel"], it["situation"], it["tone"]) for it in items)
    dup = [k for k, v in cell.items() if v != 1]
    check(not dup, " (관계·상황·톤) 중복 0", f"중복 셀: {dup[:5]}")
    cells = {}
    for it in items:
        cells.setdefault((it["rel"], it["situation"]), set()).add(it["tone"])
    bad_cells = [k for k, v in cells.items() if v != {"short", "soft", "witty"}]
    check(not bad_cells, f"(관계·상황) 칸 {len(cells)}개 모두 3톤 완비", f"3톤 누락 칸: {bad_cells[:5]}")
    check(len({it["id"] for it in items}) == len(items), "문구 id 중복 0", "문구 id 중복 있음")
    check(all(it["text"].strip() for it in items), "모든 문구 text 비어 있지 않음", "빈 문구 있음")

    # 4) 온도 진단 규칙
    temp = data["temperature"]
    check(len(temp["checklist"]) == 8, "체크리스트 8항목", f"체크리스트 {len(temp['checklist'])}개")
    check(temp["base_score"] == 50 and temp["score_clamp"] == [0, 100], "base_score 50 · clamp [0,100]", "base_score/clamp 불일치")
    weights = [c["weight"] for c in temp["checklist"]]
    check(weights == [18, 14, 10, 8, -12, -18, -10, -14], f"체크 가중치 {weights}", f"체크 가중치 이상: {weights}")
    bands = temp["bands"]
    check(len(bands) == 5, "온도 구간 5개", f"구간 {len(bands)}개")
    ranges_ok = all(re.fullmatch(r"\d+-\d+", b["range"]) for b in bands)
    check(ranges_ok, "구간 range 형식 'a-b'", "구간 range 형식 오류")
    check(all(b.get("next_reply", {}).get(k) for b in bands for k in ("formal", "casual", "warm")), "5구간 모두 다음 한 마디 3톤 존재", "next_reply 누락")
    metric_ids = [m["id"] for m in temp["text_rules"]["metrics"]]
    want_metrics = ["avg_len", "short_reply_ratio", "question_ratio", "url_ratio", "positive_kw", "cold_kw", "no_greeting_with_url"]
    check(metric_ids == want_metrics, "텍스트 규칙 7개 id 일치", f"텍스트 규칙 id 이상: {metric_ids}")
    extra = temp["extra_pack"]
    check(all(extra["cancel_reply"].get(k) for k in ("formal", "casual", "warm")) and len(extra["link_bridge"]) == 3 and len(extra["unread_rules"]) == 4, "extra_pack(cancel_reply 3톤·link_bridge 3·unread_rules 4)", "extra_pack 구성 이상")

    # 5) 채널·원칙·읽씹 팁
    check(len(data["channels"]) == 4, "채널 팁 4개", "채널 팁 4개 아님")
    check(all(set(c.keys()) == {"id", "label", "length", "tone", "avoid", "sample"} for c in data["channels"]), "채널 키 6개 일치", "채널 키 불일치")
    check(len(data["principles"]) == 6, "6원칙", "6원칙 아님")
    rt = data["readTips"]
    check(set(rt.keys()) == {"reschedule", "link", "timing"} and len(rt["reschedule"]["replies"]) == 3 and len(rt["link"]["bridge"]) == 3 and len(rt["timing"]) == 2, "readTips 구성 확인", "readTips 구성 이상")

    # 6) JSON 키 전수 ↔ Models.kt 매핑 확인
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

    # 7) 금지 표현(타사 상표·내년) 0건
    raw = json.dumps(data, ensure_ascii=False)
    bad_words = ["카톡", "카카오", "인스타", "오픈채팅", "내년"]
    hits = {w: raw.count(w) for w in bad_words if raw.count(w) > 0}
    check(not hits, "데이터 내 타사 상표·'내년' 표현 0건", f"금지 표현 발견: {hits}")

    # 8) 소스 원본과 동일 여부(로컬에 원본이 있을 때만)
    #    v2.3 확장(120→480문구): 기존 120문구의 id·관계·상황·톤·라벨·태그·순서는 그대로 두고
    #    alternatives 3개씩만 붙였는지 확인합니다. 문구 수정은 검수에서 확정한 1건만 허용.
    src = "/workspace/downloads/toss_reply_kit/ait-project/src/reply_data.json"
    if os.path.exists(src):
        with open(src, encoding="utf-8") as f:
            orig = json.load(f)
        allowed_text_fix = {("love_daily_checkin_short", "오늘 하루도 고생 많았어. 밥은 챙겨 먹었어?")}
        preserved = [x["id"] for x in orig["items"]] == [x["id"] for x in data["items"]]
        for ox, nx in zip(orig["items"], data["items"]):
            for fld in ("rel", "situation", "tone", "label", "relLabel", "tags", "season"):
                if ox.get(fld) != nx.get(fld):
                    preserved = False
            if ox["text"] != nx["text"] and (ox["id"], nx["text"]) not in allowed_text_fix:
                preserved = False
        same_rest = all(orig.get(k) == data.get(k) for k in ("rels", "tones", "channels", "temperature", "principles", "readTips"))
        alts_ok = all(len(x.get("alternatives", [])) == 3 and all(str(a).strip() for a in x["alternatives"])
                      for x in data["items"])
        check(preserved and same_rest and alts_ok and data["meta"]["counts"].get("expanded") == 480,
              "확정 원본 120문구 보존 + alternatives 3개씩 확장(480문구) 확인",
              "원본 reply_data.json과 내용이 다름")

    print("=== validate_data.py ===")
    for p in passes:
        print("  [PASS]", p)
    for f_ in fails:
        print("  [FAIL]", f_)
    print(f"결과: {len(passes)} PASS / {len(fails)} FAIL")
    sys.exit(1 if fails else 0)


if __name__ == "__main__":
    main()
