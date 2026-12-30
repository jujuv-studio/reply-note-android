#!/usr/bin/env python3
"""매니페스트의 민감 권한 0건, intent-filter 오타 0건, 금지 토큰 0건을 검사합니다."""
import os
import re
import sys
import xml.etree.ElementTree as ET

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
APP_MANIFEST = os.path.join(ROOT, "app", "src", "main", "AndroidManifest.xml")
IME_MANIFEST = os.path.join(ROOT, "ime", "src", "main", "AndroidManifest.xml")
ANDROID = "{http://schemas.android.com/apk/res/android}"

FORBIDDEN_TOKENS = [
    "AccessibilityService",
    "BIND_ACCESSIBILITY_SERVICE",
    "SYSTEM_ALERT_WINDOW",
    "NotificationListenerService",
    "BIND_NOTIFICATION_LISTENER_SERVICE",
    "READ_EXTERNAL_STORAGE",
    "WRITE_EXTERNAL_STORAGE",
    "MANAGE_EXTERNAL_STORAGE",
    "READ_MEDIA_IMAGES",
    "READ_MEDIA_VIDEO",
    "READ_CONTACTS",
    "RECORD_AUDIO",
    "QUERY_ALL_PACKAGES",
    "REQUEST_INSTALL_PACKAGES",
    "BIND_DEVICE_ADMIN",
    "PROCESS_OUTGOING_CALLS",
    "READ_SMS",
    "READ_CALL_LOG",
]

fails = []
passes = []


def check(cond, ok_msg, fail_msg):
    if cond:
        passes.append(ok_msg)
    else:
        fails.append(fail_msg)


def local(tag):
    return tag.split("}")[-1]


def scan_tokens():
    hits = []
    for sub in ("app/src", "ime/src"):
        base = os.path.join(ROOT, sub)
        for dirpath, _, files in os.walk(base):
            for name in files:
                if not name.endswith((".xml", ".kt", ".kts", ".pro", ".java")):
                    continue
                path = os.path.join(dirpath, name)
                text = open(path, encoding="utf-8", errors="ignore").read()
                for tok in FORBIDDEN_TOKENS:
                    if tok.lower() in text.lower():
                        hits.append((os.path.relpath(path, ROOT), tok))
    return hits


def main():
    # --- app 매니페스트 ---
    tree = ET.parse(APP_MANIFEST)
    root = tree.getroot()
    check(local(root.tag) == "manifest", "app 매니페스트 XML 파싱 성공", "app 매니페스트 파싱 실패")

    perms = [e for e in root.iter() if local(e.tag) in ("uses-permission", "uses-permission-sdk-23", "uses-feature")]
    perm_names = [e.attrib.get(ANDROID + "name") for e in perms]
    check(len(perms) == 1 and perm_names == ["android.permission.INTERNET"],
          "app <uses-permission> 은 일반 권한 INTERNET 1건뿐 (런타임·민감 권한 0개)",
          f"권한/특성 선언 이상: {perm_names} / {[local(e.tag) for e in perms]}")
    dangerous = [n for n in perm_names if n and not n.endswith("permission.INTERNET")]
    check(not dangerous, "INTERNET 외 권한 0건", f"허용되지 않은 권한: {dangerous}")

    services = [e for e in root.iter() if local(e.tag) == "service"]
    receivers = [e for e in root.iter() if local(e.tag) in ("receiver", "activity-alias")]
    # v2.3: 시즌 인사말 카드 이미지 공유용 FileProvider 1건만 허용 (exported=false · grantUriPermissions=true · 권한 추가 0)
    providers = [e for e in root.iter() if local(e.tag) == "provider"]
    fp_ok = (len(providers) == 1
             and providers[0].attrib.get(ANDROID + "name") == "androidx.core.content.FileProvider"
             and providers[0].attrib.get(ANDROID + "authorities") == "${applicationId}.fileprovider"
             and providers[0].attrib.get(ANDROID + "exported") == "false"
             and providers[0].attrib.get(ANDROID + "grantUriPermissions") == "true")
    check(len(services) == 0 and len(receivers) == 0 and (not providers or fp_ok),
          "app 서비스·리시버·activity-alias 0건 · FileProvider 1건만 허용 (IME는 1단계 미등록)",
          f"컴포넌트 발견: service={len(services)}, other={len(receivers)}, provider={len(providers)}")

    bad_attr = []
    for e in root.iter():
        for attr in e.attrib:
            if local(attr) == "category":
                bad_attr.append(e.tag)
    check(not bad_attr, "android:category 속성 오타 0건 (모두 android:name 사용)", f"android:category 속성 발견: {bad_attr}")

    activities = [e for e in root.iter() if local(e.tag) == "activity"]
    check(len(activities) == 1 and activities[0].attrib.get(ANDROID + "name") == ".MainActivity", "activity 는 MainActivity 1개", "activity 구성 이상")
    exported = activities[0].attrib.get(ANDROID + "exported")
    check(exported == "true", "MainActivity exported=true (런처·공유 수신)", f"exported={exported}")

    # intent-filter: MAIN/LAUNCHER 1 + SEND text/plain 1 + SEND image/* 1
    filters = []
    for f in activities[0].findall("intent-filter"):
        actions = [a.attrib.get(ANDROID + "name") for a in f.findall("action")]
        cats = [c.attrib.get(ANDROID + "name") for c in f.findall("category")]
        data = [d.attrib.get(ANDROID + "mimeType") for d in f.findall("data")]
        filters.append((actions, cats, data))
    want = [
        (["android.intent.action.MAIN"], ["android.intent.category.LAUNCHER"], []),
        (["android.intent.action.SEND"], ["android.intent.category.DEFAULT"], ["image/*"]),
        (["android.intent.action.SEND"], ["android.intent.category.DEFAULT"], ["text/plain"]),
    ]
    check(filters == want, "intent-filter 3개(LAUNCHER · SEND image/* · SEND text/plain) 모두 category android:name 사용", f"intent-filter 구성 이상: {filters}")

    app_el = root.find("application")
    check(app_el is not None and app_el.attrib.get(ANDROID + "allowBackup") == "false", "application allowBackup=false", "allowBackup 미설정")
    check("package" not in root.attrib, "매니페스트 package 속성 없음 (namespace 사용)", "매니페스트에 package 속성 있음")

    # --- ime 매니페스트 (1단계 빌드 제외 모듈) ---
    if os.path.exists(IME_MANIFEST):
        itree = ET.parse(IME_MANIFEST)
        iroot = itree.getroot()
        iperms = [e for e in iroot.iter() if local(e.tag) in ("uses-permission", "uses-permission-sdk-23")]
        isvc = [e for e in iroot.iter() if local(e.tag) == "service"]
        check(len(iperms) == 0 and len(isvc) == 1, "ime 매니페스트: 권한 0개 · InputMethod 서비스 1개(BIND_INPUT_METHOD만)", "ime 매니페스트 구성 이상")
        if isvc:
            check(isvc[0].attrib.get(ANDROID + "permission") == "android.permission.BIND_INPUT_METHOD", "ime 서비스 권한 = BIND_INPUT_METHOD", "ime 서비스 권한 불일치")

    # --- settings.gradle.kts: 1단계는 :app 만 활성 ---
    settings = open(os.path.join(ROOT, "settings.gradle.kts"), encoding="utf-8").read()
    active_includes = []
    for line in settings.splitlines():
        s = line.strip()
        if s.startswith("//"):
            continue
        m = re.match(r'include\("([^"]+)"\)', s)
        if m:
            active_includes.append(m.group(1))
    check(active_includes == [":app"], f"settings.gradle.kts 활성 include = {active_includes}", f"활성 include 이상: {active_includes}")

    # --- 소스·매니페스트 금지 토큰 0건 ---
    hits = scan_tokens()
    check(not hits, f"app/·ime/ 코드·매니페스트에서 금지 토큰 {len(FORBIDDEN_TOKENS)}종 0건", f"금지 토큰 발견: {hits}")

    # --- GitHub Actions 워크플로 ---
    wf = os.path.join(ROOT, ".github", "workflows", "build-apk.yml")
    wf_text = open(wf, encoding="utf-8").read() if os.path.exists(wf) else ""
    check("assembleDebug" in wf_text and "bundleRelease" in wf_text and "upload-artifact" in wf_text, "GitHub Actions 워크플로: assembleDebug · bundleRelease · upload-artifact 포함", "워크플로 내용 누락")

    # --- assets 동봉 확인 ---
    asset = os.path.join(ROOT, "app", "src", "main", "assets", "reply_data.json")
    check(os.path.exists(asset) and os.path.getsize(asset) > 10000, "assets/reply_data.json 동봉", "assets/reply_data.json 없음")
    asset_i18n = os.path.join(ROOT, "app", "src", "main", "assets", "reply_data_i18n.json")
    check(os.path.exists(asset_i18n) and os.path.getsize(asset_i18n) > 10000, "assets/reply_data_i18n.json 동봉 (5개국어 오프라인 폴백)", "assets/reply_data_i18n.json 없음")

    print("=== audit_permissions.py ===")
    for p in passes:
        print("  [PASS]", p)
    for f_ in fails:
        print("  [FAIL]", f_)
    print(f"결과: {len(passes)} PASS / {len(fails)} FAIL")
    sys.exit(1 if fails else 0)


if __name__ == "__main__":
    main()
