# 2단계 확장 설계 메모 — AI 키보드 IME (`ime/` 모듈)

> 상태: **설계·골격만 준비, 1단계 빌드에는 미포함.** (앱 본체는 📸 대화 캡처 → AI 자동 분석·답장이 기본 흐름이고, 키보드는 그 엔진(`:core`)을 재사용하는 2단계 확장입니다.) `settings.gradle.kts`의 `// include(":ime")`가 주석이라 지금 만드는 `.apk`/`.aab`에는 이 모듈의 코드·서비스·권한이 들어가지 않습니다.

## 1. 왜 따로 떼어 두는가
- 1단계 MVP는 **민감 권한 0개**로 Play 심사를 통과하는 것이 목표입니다. IME를 같은 빌드에 넣으면 "입력기" 권한 고지·정책 검토가 함께 붙습니다.
- 그래서 1단계는 `공유하기` + `클립보드 1탭 붙여넣기` + `캡처 이미지 선택`만으로 출시하고, IME는 **별도 모듈**로 분리해 나중에 붙입니다.

## 2. 2단계 구조
```text
reply-note-android/
├─ core/   (2단계에서 신설)  ← app/engine·app/data 를 옮김 (ReplyEngine, DiagnosisEngine, Models, ReplyRepository)
├─ app/    (1단계 그대로)  → core 의존 + 공유/클립보드/사진선택 UI
└─ ime/    (2단계 활성)    → core 의존 + InputMethodService
```
1. `engine/`·`data/` 패키지를 `:core` 라이브러리 모듈로 옮기고 `app`이 `implementation(project(":core"))`.
2. `settings.gradle.kts`에서 `include(":ime")` 주석 해제, `ime/build.gradle.kts`에 `implementation(project(":core"))` 추가.
3. `ime/AndroidManifest.xml`의 `ReplyKeyboardService`(`android:permission="android.permission.BIND_INPUT_METHOD"`)가 병합됩니다.
4. `app/src/main/AndroidManifest.xml` 안의 주석 처리된 서비스 블록은 활성화하지 않아도 됩니다(매니페스트 병합으로 `:ime` 서비스가 들어옴). 단, 리소스 `@xml/ime_method`는 `ime/`에 있습니다.

## 3. 동작 흐름 (키보드)
```text
사용자가 답장 입력창에서 문장을 드래그 선택(또는 직접 입력)
        │  후보 칩: [담백] [부드럽게] [유머]
        ▼
ReplyKeyboardService.onToneChipClicked()
  · currentInputConnection.getSelectedText(0)  → 사용자가 직접 고른 문장
  · 선택이 없으면 현재 입력 초안 1개만 사용
        ▼
ReplyEngine.suggestWithOptionalAi(rel, situation, source, userConsentedAi = false)
  · 기본: 오프라인 3톤 (assets/reply_data.json)
  · 선택형: 사용자가 AI 스위치를 켜고 전송 동의 팝업을 눌렀을 때만 서버 프록시(HTTPS) 경유
        ▼
후보 3개 표시 → 사용자가 누른 후보만 currentInputConnection.commitText() 로 삽입
```

## 4. 권한·개인정보 원칙 (2단계에서도 유지)
| 항목 | 원칙 |
|---|---|
| 서비스 종류 | `InputMethodService`만 사용. 접근성 서비스·화면 오버레이·알림 리스너는 2단계에서도 쓰지 않음 |
| 매니페스트 권한 | IME 서비스의 `BIND_INPUT_METHOD` 바인딩 권한만. 일반 `uses-permission` 추가 없음(AI를 켤 때만 `INTERNET`) |
| 키 입력 수집 | **금지.** 키보드가 지나가는 모든 키 입력을 수집·저장·전송하지 않음 → 키보드 설정 화면과 Data Safety에 동일 문구 게시 |
| 기본값 | 키보드는 기본 꺼짐. 사용자가 설정에서 직접 '뭐라 답하지 키보드'를 선택해야 동작 |
| AI 호출 | 기본 꺼짐. 켤 때만 전송 직전 동의 팝업, 전송 후 미보관(휘발) |
| 저장 | 후보 클릭으로 삽입한 문장도 기기에 기록하지 않음(즐겨찾기 ID·최근 진단 요약만 기존대로) |

## 5. 붙일 때 할 일 체크리스트
- [ ] `:core` 모듈 분리 후 `app`·`ime` 동시 빌드 성공 확인
- [ ] 키보드 후보 줄 UI(3칩 + 후보 카드) 구현, `commitText()` 삽입 확인
- [ ] 키보드 설정 안내 화면에 "모든 키 입력 미수집·미전송" 문구 배치
- [ ] Play Console Data Safety 재제출 + 개인정보처리방침 개정(시행일 갱신)
- [ ] 실기기에서 다른 입력기와 전환 테스트, `v1.1.0`(versionCode 2 이상)로 업데이트
