# ime/ — 2단계 확장용 AI 키보드 IME 모듈 (1단계 빌드 미포함)

> **1단계(민감 권한 0개 MVP)에는 포함되지 않습니다.** `settings.gradle.kts`의 `// include(":ime")`가 주석 상태라
> 지금 GitHub Actions에서 만드는 `.apk`/`.aab`에는 이 모듈의 코드·권한·서비스가 전혀 들어가지 않습니다.

## 2단계에서 붙이는 순서
1. `app` 모듈의 `engine/`·`data/` 패키지를 공용 `:core` 라이브러리 모듈로 옮기고, `:app`과 `:ime`이 함께 의존하게 합니다.
2. `settings.gradle.kts`에서 `include(":ime")` 주석을 해제하고, `:ime`의 의존성에 `implementation(project(":core"))`를 추가합니다.
3. `app/src/main/AndroidManifest.xml` 안의 주석 처리된 `<service ... ReplyKeyboardService ...>` 블록을 활성화하고, `@xml/ime_method` 리소스를 `app` 리소스와 병합합니다.
4. 사용자가 키보드 설정에서 직접 '뭐라 답하지 키보드'를 켜야만 동작합니다(기본 꺼짐).

## 절대 원칙 (2단계에서도 유지)
- `InputMethodService`만 사용하며, **접근성 서비스는 2단계에서도 쓰지 않습니다.**
- 사용자가 직접 선택·복사한 문장이나 직접 입력한 초안 **1개**만 `ReplyEngine`으로 넘겨 3톤 후보를 띄웁니다.
- 키보드가 오가는 **모든 키 입력을 수집·저장·전송하지 않습니다.** 이 문장은 키보드 설정 화면과 Data Safety에도 그대로 적습니다.
- 선택형 AI는 사용자가 명시적으로 켠 경우에만, 전송 직전 동의 안내를 띄운 뒤 호출합니다.
