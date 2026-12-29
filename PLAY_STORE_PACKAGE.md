# `뭐라 답하지` Google Play 스토어 등록 패키지 (안드로이드 · 📸 AI 캡처 자동판 · 12개국어 글로벌 버전)

- **패키지명(applicationId):** `com.jujuv.replynote`
- **버전:** `1.0.0` (versionCode 1) · `minSdk 26` / `targetSdk 35` / `compileSdk 35`
- **지원 언어(12개국어):** `ko`(기본) · `en` · `ja` · `zh-CN` · `zh-TW` · `vi` · `th` · `id` · `es` · `fr` · `de` · `pt` — 첫 실행 시 기기 언어 자동 매핑, 앱 상단 🌐 버튼으로 수동 전환
- **한 줄 설명:** 📸 대화 캡처 한 장 → AI가 읽고 담백·부드럽게·유머 답장 3개 + 대화 온도. AI가 없거나 연결이 안 되면 120문구 + 온도 진단이 기기 안에서 바로 동작합니다.
- **포지션:** 토스 = 초간단 텍스트 0원판 · **안드로이드 = 진짜 AI 캡처 자동판 (12개국어 글로벌)**
- **권한 원칙:** 런타임(위험) 권한 0개. 일반 권한 `INTERNET` 1개만 선언(AI 프록시 호출용). 접근성 서비스·화면 위 오버레이·알림 읽기·저장소 전체 읽기 없음.
- **작성 기준일:** 2026-12-28 (글로벌 섹션 2026-12-29 추가) · 실제 제출 전 Google Play Console 최신 요건(글자 수·정책 문구·테스터 규정)을 한 번 더 대조해 주세요.
- **글로벌 마켓 문구:** 2-4절에 `ko`·`en`·`ja`·`zh-CN`·`zh-TW`·`vi`·`es` 7개 마켓의 제목(≤30자)·짧은 설명(≤80자)·핵심 소개를 글자 수 검산과 함께 수록했습니다.

---

## 1. 기본 정보 (요약표)

| 항목 | 입력값 | 글자 수 |
|---|---|---|
| 앱 이름 (≤30자) | `뭐라 답하지 - 관계별 답장·대화 온도` | **21 / 30자** |
| 앱 이름 대체안 (AI 캡처 강조) | `뭐라 답하지 - 캡처 한 장, AI 답장` | 22 / 30자 |
| 짧은 설명 (≤80자) | 아래 2-2 코드블록 원문 | **49 / 80자** |
| 자세한 설명 (≤4,000자) | 아래 2-3 코드블록 원문 | **1,330 / 4,000자** |
| 카테고리 | 도구(생활) — 콘솔 선택지에 맞춰 최종 선택 | — |
| 콘텐츠 등급 | 전체 이용가 예상 (IARC 설문 제출, 폭력·성인·도박 요소 없음) | — |
| 문의 이메일 | `zoozoo6767@gmail.com` | — |
| 개인정보처리방침 URL | 공개 호스팅 주소(`PRIVACY_POLICY.md`) · 로그인 없이 열려야 함 | — |
| 타깃 SDK | 35 (Android 15) | — |

---

## 2. 스토어 등록 문구 (복사용)

### 2-1. 앱 이름 (21/30자)
```text
뭐라 답하지 - 관계별 답장·대화 온도
```

### 2-2. 짧은 설명 (≤80자)
```text
대화 캡처 한 장이면 끝. AI가 읽고 담백·부드럽게·유머 답장과 대화 온도를 만들어요.
```

### 2-3. 자세한 설명 (≤4,000자)
```text
대화 캡처 한 장만 올리면, AI가 상대 메시지를 읽고 답장 3개와 대화 온도를 만들어 드립니다.

`뭐라 답하지` 안드로이드 판은 '진짜 AI 캡처 자동판'입니다.
1:1 메신저, 문자, SNS DM, 단톡방 화면을 캡처해서 올리면 끝. 메뉴를 고르거나 상황을 일일이 찾을 필요 없이 첫 화면의 큰 [📸 대화 캡처 올리기] 버튼 하나로 시작합니다.

[주요 기능]
1. 📸 대화 캡처 올리기 → AI 자동 분석
- 캡처 이미지를 올리면 AI가 상대의 마지막 메시지와 분위기를 읽고, 담백 / 부드럽게 / 유머 3가지 톤의 답장과 0~100°C 대화 온도를 제안합니다.
- 1탭으로 복사하거나 다른 앱으로 바로 공유할 수 있습니다.
- 캡처는 기기에서 최대 1600px JPEG로 줄여 보내고, 결과가 나오면 화면에서도 즉시 지워집니다.

2. 💬 말 붙여넣기 · ⚡ 오프라인 즉시 진단
- AI 서버가 연결되지 않았거나 인터넷이 없어도 바로 쓸 수 있습니다.
- 받은 메시지를 붙여넣거나 클립보드에서 1탭으로 붙여넣으면, 기기 안에서 100% 계산하는 대화 온도 진단과 다음 한 마디 3선을 보여 드립니다.
- 관계·상황별 답장 문구 120개(직장·업무, 썸, 연인, 친구, 가족, 단톡방, 연말·신정)를 3톤으로 골라 쓰고, 빈칸([○○○])에는 이름·일정을 넣어 완성할 수 있습니다.

3. 대화 온도 · 관계 진단
- 답장 길이, 질문 빈도, 링크·감사 표현 등을 바탕으로 현재 대화의 온도와 지금 피할 행동을 가볍게 점검합니다.
- 진단 결과는 참고용이며, 실제 관계나 상대방의 속마음을 단정하지 않습니다.

4. 채널·팁 & 저장함
- 4개 채널(1:1 메신저·문자·SNS DM·단톡방) 실전 팁, 썸·대화 6원칙, 안 읽음·읽씹 대처 팁을 담았습니다.
- 즐겨찾기 답장과 최근 진단 점수(최대 12건)는 기기에만 저장됩니다.

[개인정보·권한 안심 원칙]
- AI 분석은 [✨ AI로 분석하기] → '동의하고 분석' 팝업에서 동의한 경우에만, 선택한 캡처·문장만 HTTPS로 전송됩니다. 전송 내용은 저장·로그 기록 없이 처리 후 바로 버립니다.
- 접근성 서비스(AccessibilityService) 미사용 · 다른 앱 위에 그리기(SYSTEM_ALERT_WINDOW) 미사용
- 연락처·통화기록·알림 읽기·저장소 전체 읽기 권한 미사용 (런타임 권한 0개)
- 캡처 이미지는 시스템 사진 선택기(Photo Picker)에서 고른 이미지 1장과 '공유하기'로 받은 이미지만 사용합니다.

※ 특정 메신저·SNS 서비스의 공식 앱이 아니며, 사용자가 직접 올리거나 붙여넣은 내용만 처리합니다. AI 답장은 참고용이니 실제 관계와 상황에 맞게 다듬어 보내 주세요.
```

## 2-4. 글로벌 마켓 문구 (7개 마켓 · 글자 수 Python 검산 완료)

> Play Console의 각 언어(번역) 스토어 등록 화면에 그대로 붙여넣는 문구입니다. 글자 수는 Python `len()` 기준(공백·문장부호 포함)으로 자동 검산했고, `python3 scripts/validate_i18n.py`로 언제든 다시 확인할 수 있습니다.
> - **앱 이름 상한 30자**, **짧은 설명 상한 80자** (Google Play Console 기준).
> - 앱 이름과 문구에 타사 메신저·SNS 서비스 상표는 넣지 않았습니다.

| 마켓 | 코드 | 앱 이름 (≤30자) | 글자 수 | 짧은 설명 (≤80자) | 글자 수 |
|---|---|---|---|---|---|
| 한국어 · 대한민국 | `ko` | 뭐라 답하지 - 관계별 답장·대화 온도 | **21 / 30** | 대화 캡처 한 장이면 끝. AI가 읽고 담백·부드럽게·유머 답장과 대화 온도를 만들어요. | **49 / 80** |
| English · Global | `en` | What Do I Say? - Reply Coach | **28 / 30** | Chat screenshot in, 3 AI replies out + chat temp. Offline too. | **62 / 80** |
| 日本語 · 日本 | `ja` | なんて返す？ - AI返信＆会話温度 | **18 / 30** | 会話スクショを上げるだけ。AIが3つの返信案と会話温度を作ります。 | **33 / 80** |
| 简体中文 · 中国大陆 | `zh-CN` | 该怎么回？ - AI回复与对话温度 | **17 / 30** | 上传一张聊天截图，AI 生成 3 条回复和对话温度。离线也能用。 | **32 / 80** |
| 繁體中文 · 台灣 | `zh-TW` | 該怎麼回？ - AI回覆與對話溫度 | **17 / 30** | 上傳一張聊天截圖，AI 產生 3 則回覆和對話溫度。離線也能用。 | **32 / 80** |
| Tiếng Việt · Việt Nam | `vi` | Trả lời sao đây? - AI gợi ý | **27 / 30** | Ảnh chat vào, AI ra 3 câu trả lời và nhiệt độ. Dùng offline được. | **65 / 80** |
| Español · España · LatAm | `es` | ¿Qué respondo? - Chat con IA | **28 / 30** | Captura del chat: IA crea 3 respuestas y la temperatura. Funciona offline. | **74 / 80** |

### 언어별 복사용 문구

<!-- market:ko -->
#### 한국어 · 대한민국 (`ko`)
- 앱 이름 (≤30자): 뭐라 답하지 - 관계별 답장·대화 온도
- 짧은 설명 (≤80자): 대화 캡처 한 장이면 끝. AI가 읽고 담백·부드럽게·유머 답장과 대화 온도를 만들어요.
- 핵심 소개 (≤4000자): 대화 캡처 한 장만 올리면 AI가 상대 메시지를 읽고 담백·부드럽게·유머 답장 3개와 0~100°C 대화 온도를 화면 언어로 만들어 줍니다. AI 서버 없이도 기기 안에서 120개 답장 문구와 온도 진단이 바로 동작하고, 상단 🌐 버튼으로 12개국어 화면을 바꿀 수 있습니다.

자세한 설명에 붙여넣을 핵심 소개 원문:
```text
대화 캡처 한 장만 올리면 AI가 상대 메시지를 읽고 담백·부드럽게·유머 답장 3개와 0~100°C 대화 온도를 화면 언어로 만들어 줍니다. AI 서버 없이도 기기 안에서 120개 답장 문구와 온도 진단이 바로 동작하고, 상단 🌐 버튼으로 12개국어 화면을 바꿀 수 있습니다.
```
<!-- /market:ko -->

<!-- market:en -->
#### English · Global (`en`)
- 앱 이름 (≤30자): What Do I Say? - Reply Coach
- 짧은 설명 (≤80자): Chat screenshot in, 3 AI replies out + chat temp. Offline too.
- 핵심 소개 (≤4000자): Upload one chat screenshot and AI reads the last message, then suggests three replies (plain, soft, humorous) and a 0–100°C conversation temperature in your language. No AI connection? 120 ready-made replies and an on-device temperature check still work offline. Switch between 12 languages with the 🌐 button.

자세한 설명에 붙여넣을 핵심 소개 원문:
```text
Upload one chat screenshot and AI reads the last message, then suggests three replies (plain, soft, humorous) and a 0–100°C conversation temperature in your language. No AI connection? 120 ready-made replies and an on-device temperature check still work offline. Switch between 12 languages with the 🌐 button.
```
<!-- /market:en -->

<!-- market:ja -->
#### 日本語 · 日本 (`ja`)
- 앱 이름 (≤30자): なんて返す？ - AI返信＆会話温度
- 짧은 설명 (≤80자): 会話スクショを上げるだけ。AIが3つの返信案と会話温度を作ります。
- 핵심 소개 (≤4000자): 会話画面のスクリーンショットを1枚上げるだけ。AIが相手の最後のメッセージを読み取り、素直・やわらか・ユーモアの返信3案と0〜100°Cの会話温度を画面の言語で作ります。AIにつながらなくても、端末内で120例の返信と温度診断がすぐ動きます。🌐ボタンで12言語に切り替え。

자세한 설명에 붙여넣을 핵심 소개 원문:
```text
会話画面のスクリーンショットを1枚上げるだけ。AIが相手の最後のメッセージを読み取り、素直・やわらか・ユーモアの返信3案と0〜100°Cの会話温度を画面の言語で作ります。AIにつながらなくても、端末内で120例の返信と温度診断がすぐ動きます。🌐ボタンで12言語に切り替え。
```
<!-- /market:ja -->

<!-- market:zh-CN -->
#### 简体中文 · 中国大陆 (`zh-CN`)
- 앱 이름 (≤30자): 该怎么回？ - AI回复与对话温度
- 짧은 설명 (≤80자): 上传一张聊天截图，AI 生成 3 条回复和对话温度。离线也能用。
- 핵심 소개 (≤4000자): 上传一张聊天截图，AI 会读出对方最后一条消息，并用你界面的语言给出 3 条回复（直白·柔和·幽默）和 0~100°C 的对话温度。连不上 AI 时，本机也能用 120 条回复语和对话温度诊断；点 🌐 按钮可切换 12 种语言。

자세한 설명에 붙여넣을 핵심 소개 원문:
```text
上传一张聊天截图，AI 会读出对方最后一条消息，并用你界面的语言给出 3 条回复（直白·柔和·幽默）和 0~100°C 的对话温度。连不上 AI 时，本机也能用 120 条回复语和对话温度诊断；点 🌐 按钮可切换 12 种语言。
```
<!-- /market:zh-CN -->

<!-- market:zh-TW -->
#### 繁體中文 · 台灣 (`zh-TW`)
- 앱 이름 (≤30자): 該怎麼回？ - AI回覆與對話溫度
- 짧은 설명 (≤80자): 上傳一張聊天截圖，AI 產生 3 則回覆和對話溫度。離線也能用。
- 핵심 소개 (≤4000자): 上傳一張聊天截圖，AI 會讀出對方最後一則訊息，並用你介面的語言給出 3 則回覆（直白·柔和·幽默）和 0~100°C 的對話溫度。連不上 AI 時，本機也能用 120 則回覆範本和對話溫度診斷；點 🌐 按鈕可切換 12 種語言。

자세한 설명에 붙여넣을 핵심 소개 원문:
```text
上傳一張聊天截圖，AI 會讀出對方最後一則訊息，並用你介面的語言給出 3 則回覆（直白·柔和·幽默）和 0~100°C 的對話溫度。連不上 AI 時，本機也能用 120 則回覆範本和對話溫度診斷；點 🌐 按鈕可切換 12 種語言。
```
<!-- /market:zh-TW -->

<!-- market:vi -->
#### Tiếng Việt · Việt Nam (`vi`)
- 앱 이름 (≤30자): Trả lời sao đây? - AI gợi ý
- 짧은 설명 (≤80자): Ảnh chat vào, AI ra 3 câu trả lời và nhiệt độ. Dùng offline được.
- 핵심 소개 (≤4000자): Chỉ cần tải lên một ảnh chụp cuộc trò chuyện, AI sẽ đọc tin nhắn cuối của đối phương rồi gợi ý 3 câu trả lời (thẳng thắn·nhẹ nhàng·hài hước) và nhiệt độ cuộc trò chuyện 0~100°C bằng ngôn ngữ giao diện của bạn. Không có AI vẫn dùng được 120 câu trả lời và chẩn đoán nhiệt độ ngay trên máy. Nhấn 🌐 để đổi 12 ngôn ngữ.

자세한 설명에 붙여넣을 핵심 소개 원문:
```text
Chỉ cần tải lên một ảnh chụp cuộc trò chuyện, AI sẽ đọc tin nhắn cuối của đối phương rồi gợi ý 3 câu trả lời (thẳng thắn·nhẹ nhàng·hài hước) và nhiệt độ cuộc trò chuyện 0~100°C bằng ngôn ngữ giao diện của bạn. Không có AI vẫn dùng được 120 câu trả lời và chẩn đoán nhiệt độ ngay trên máy. Nhấn 🌐 để đổi 12 ngôn ngữ.
```
<!-- /market:vi -->

<!-- market:es -->
#### Español · España · LatAm (`es`)
- 앱 이름 (≤30자): ¿Qué respondo? - Chat con IA
- 짧은 설명 (≤80자): Captura del chat: IA crea 3 respuestas y la temperatura. Funciona offline.
- 핵심 소개 (≤4000자): Sube una captura de la conversación y la IA lee el último mensaje para proponer 3 respuestas (directa, suave, con humor) y una temperatura del chat de 0~100°C en el idioma de tu interfaz. Aunque no haya conexión con la IA, las 120 frases de respuesta y el diagnóstico de temperatura funcionan en el dispositivo. Pulsa 🌐 para cambiar entre 12 idiomas.

자세한 설명에 붙여넣을 핵심 소개 원문:
```text
Sube una captura de la conversación y la IA lee el último mensaje para proponer 3 respuestas (directa, suave, con humor) y una temperatura del chat de 0~100°C en el idioma de tu interfaz. Aunque no haya conexión con la IA, las 120 frases de respuesta y el diagnóstico de temperatura funcionan en el dispositivo. Pulsa 🌐 para cambiar entre 12 idiomas.
```
<!-- /market:es -->

---

## 3. Data Safety 체크리스트 (2가지 케이스 분리)

> Play Console의 **데이터 보안 설문은 실제 APK/AAB 코드·매니페스트와 100% 일치**해야 합니다.
> 지금 앱은 `AI_PROXY_BASE_URL`(AI 프록시 주소)을 **넣어 빌드하면 B안**, **비어 있으면 A안**입니다.
> GitHub Actions 저장소 변수 `AI_PROXY_BASE_URL`을 넣었다면 **B안(오른쪽 열)** 으로 제출하세요.

| 항목 | A안 · AI 프록시 미연결 빌드 (오프라인 전용) | B안 · AI 프록시 연결 빌드 (기본 배포 권장) |
|---|---|---|
| 데이터 수집 여부 | **수집 안 함** (No) | **수집함** (Yes) — 사용자가 '동의하고 분석'을 누른 경우에만 아래 항목 |
| 수집 항목 | — | **사진/동영상**(대화 캡처 이미지) · **앱 활동 내 기타 사용자 생성 콘텐츠**(붙여넣은 메시지 텍스트) |
| 수집 목적 | — | **앱 기능** (AI 답장·대화 온도 생성) |
| 제3자 처리위탁 | 해당 없음 | Google Gemini API (Cloudflare Workers 프록시 경유) — Play Console 데이터 보안의 "제3자와 공유"에 처리자 명시 |
| 공유 여부(판매) | 없음 | 판매·광고 목적 공유 없음 (처리위탁 전송만) |
| 암호화 전송(HTTPS) | 해당 없음 | **예 (필수)** — 앱→프록시, 프록시→Gemini 모두 HTTPS |
| 이용자 선택·동의 | — | 매 전송마다 **인앱 동의 팝업**("동의하고 분석") — 거절해도 오프라인 기능 전부 사용 가능 |
| 보관·삭제 | 기기 내 즐겨찾기 ID·최근 진단 요약(점수·구간·배지·시각 12건)만 저장, 앱 삭제 시 삭제 | **전송 항목은 서버에 저장하지 않음(휘발 처리·로그 미기록)**, 앱에서도 결과 수신 직후 캡처·문장 즉시 삭제. 기기 내 저장은 왼쪽과 동일 |
| 삭제 요청 방법 | 앱 내 삭제·앱 삭제 | 앱 내 삭제·앱 삭제 (서버 보관분 없음) + 문의 메일 `zoozoo6767@gmail.com` |
| 광고 SDK | 없음 | 없음 (AdMob 등 광고 SDK를 붙이면 광고 ID·기기 정보를 별도 `수집함` 체크) |

- A안·B안 모두 **접근성·오버레이·연락처·알림·저장소 전체 읽기 권한 없음**은 동일합니다.
- B안의 이미지는 **기기에서 최대 1600px JPEG(품질 90)로 축소**해 보냅니다. 원본 캡처 파일은 앱이 저장하지 않습니다.
- 2단계 AI 키보드(IME)를 붙일 때도 "키보드가 지나가는 모든 키 입력을 수집·전송하지 않음"을 Data Safety와 키보드 설정 안내에 동일하게 적습니다.

---

## 4. 개인정보처리방침 초안 (한글 핵심 조항)

> 같은 내용을 `PRIVACY_POLICY.md`로도 동봉했습니다. 시행일·문의처만 확인해 GitHub Pages·노션 등 **로그인 없이 열리는 공개 URL**에 올려 Play Console의 개인정보처리방침 URL에 넣으세요.

```text
[뭐라 답하지] 개인정보처리방침 (초안)

시행일: [출시일 기입: 2026-XX-XX]

1. 수집·처리하는 정보
- 기본(오프라인) 기능 이용 시: 사용자가 공유하거나 붙여넣은 텍스트 및 선택한 이미지는 이용자 기기 내부에서만 처리되며, 개발자 서버로 전송·저장되지 않습니다. 붙여넣은 대화 원문은 진단 계산 직후 앱 화면에서 즉시 삭제됩니다.
- 앱 안에 저장되는 항목: 즐겨찾기 문구 ID, 최근 진단 요약(점수·구간·배지·시각, 최대 12건). 이 기록은 기기 내부에만 보관되며 앱 삭제 시 함께 삭제됩니다.
- AI 분석 기능 이용 시: 이용자가 [AI로 분석하기]를 누르고 동의 팝업에서 '동의하고 분석'을 선택한 경우에만, 선택한 대화 캡처 이미지(기기에서 최대 1600px JPEG로 축소)와 붙여넣은 텍스트가 답장 3개·대화 온도 생성 목적에 한해 HTTPS로 프록시 서버(Cloudflare Workers)를 거쳐 외부 AI API(Google Gemini API)로 전송됩니다. 프록시 서버와 개발자는 요청 내용을 저장·로그 기록하지 않으며(휘발 처리), 전송 직후 앱 화면에서도 해당 캡처·문장을 즉시 삭제합니다.
- 앱 내 광고 SDK(사용 시) 또는 오류 분석 도구를 연동하는 경우, 해당 사업자의 정책에 따라 광고 식별자·앱 오류 로그가 처리될 수 있습니다.

2. 처리 목적
- 관계·상황별 답장 문구 추천 및 대화 온도 참고 진단 제공
- (동의 시) 캡처 이미지·텍스트 기반 AI 답장 및 대화 온도 생성
- 앱 안정성 개선 및 문의 응대

3. 보유 및 파기
- 기기 내 저장된 즐겨찾기·최근 진단 요약은 이용자가 앱 내에서 삭제하거나 앱을 삭제하면 즉시 파기됩니다.
- AI 분석을 위해 전송된 캡처 이미지·텍스트는 서버에 보관하지 않으며, 전송 요청 처리가 끝나면 즉시 파기됩니다(휘발 처리).
- 개발자는 이용자의 대화 원문·캡처 이미지를 별도로 보관하지 않습니다.

4. 제3자 제공 및 처리위탁
- 이용자 동의 없이 개인정보를 제3자에게 판매·제공하지 않습니다.
- AI 분석 기능은 동의한 이용자에 한해 Cloudflare Workers(중계) 및 Google Gemini API(답장 생성)에 처리를 위탁하며, 목적은 답장·대화 온도 생성에 한정됩니다.
- 광고 SDK 등 추가 연동 시 위탁·제공 내역과 보유 기간을 본 방침에 사전 고지합니다.

5. 이용자 권리 및 문의처
- 이용자는 언제든지 AI 분석 전송을 거절하거나 철회할 수 있으며(거절해도 오프라인 기능은 그대로 사용 가능), 기기 내 데이터를 삭제할 수 있습니다.
- 개인정보 보호책임자 / 문의: 김정균 / zoozoo6767@gmail.com
```

---

## 5. Google Play 출시 체크리스트 (신규 개인 계정 · 12명 × 14일)

### 5-1. 계정·AI 프록시 준비
- [ ] Google Play Console 개발자 계정 등록 — 등록비 **US$25(1회)** 결제 + 본인 인증
- [ ] 개인 계정 기준 **Android 기기 인증**(Play Console 모바일 앱) 완료
- [ ] **AI 프록시 배포**(`proxy/README.md`): `wrangler secret put GEMINI_API_KEY` → `wrangler deploy` → 나온 주소를 GitHub 저장소 변수 `AI_PROXY_BASE_URL`에 등록
  - API 키는 절대 코드·APK·저장소에 넣지 않습니다. 워커 시크릿에만 보관합니다.
  - 변수를 비워 두면 오프라인 전용(A안) 빌드가 됩니다.
- [ ] 개발자 이름·연락처 이메일(`zoozoo6767@gmail.com`)·개인정보처리방침 공개 URL 등록

### 5-2. 비공개 테스트 (신규 개인 계정 필수 관문)
- [ ] **최소 12명 이상**이 비공개 테스트 링크에 opt-in한 상태로 **연속 14일** 유지 → 그래야 정식 출시(Production) 신청 버튼이 열립니다.
- [ ] 이탈 대비 **여유 인원 15~20명** 모집 (한 명이라도 빠져 12명 미만이 되면 14일이 다시 계산될 수 있음)
- [ ] 테스터에게 "며칠에 한 번 열어 ① 대화 캡처를 올려 AI 분석을 해 보고 ② 답장을 복사해 쓰고 ③ 오프라인 진단도 써 본 뒤 Play 스토어에 리뷰/피드백을 남겨 달라"고 안내
- [ ] 구글은 설치 수뿐 아니라 **실제 테스트 활동(재방문·업데이트·피드백)** 과 신청서의 "테스트 과정/수정 사항" 답변을 봅니다. **7일 차쯤 마이너 업데이트(v1.0.1, versionCode 2)** 를 한 번 올려 두면 유리합니다.
- [ ] 14일 차에 "테스트 방법·기간·수집한 피드백과 반영 내용"을 신청서에 구체적으로 작성

### 5-3. 스토어 제출 전 필수 확인
- [ ] 개인정보처리방침 공개 URL(로그인 없이 열림) — 4장 문서 게시
- [ ] `512×512` 앱 아이콘(32비트 PNG, 투명 배경 불가) — 프로젝트의 아이콘 디자인(미드나잇 네이비 × 샴페인 골드 말풍선)을 그대로 키워 사용
- [ ] `1024×500` 그래픽 이미지(피처 그래픽)
- [ ] 휴대폰 스크린샷 최소 2장(권장 4~6장) — 홈 첫 화면(📸 버튼), AI 분석 결과(답장 3선), 오프라인 온도 진단, 채널·팁을 실기기에서 촬영
- [ ] 콘텐츠 등급 설문(IARC), 타깃 연령층, 카테고리 선택
- [ ] Data Safety 설문 — 3장의 **A안 또는 B안** 중 실제 빌드와 같은 열로 제출
- [ ] `app/build.gradle.kts` 의 `versionCode`·`versionName` 확인, AAB는 업로드 키로 서명(5-4 참고)

### 5-4. GitHub Actions에서 AAB/APK 받기 (Android Studio 불필요)
1. 이 프로젝트 폴더를 GitHub 저장소(비공개 가능)에 그대로 push합니다.
2. 저장소 **Settings → Secrets and variables → Actions → Variables** 에 `AI_PROXY_BASE_URL`(워커 주소)을 추가합니다. (비워 두면 오프라인 빌드)
3. 저장소 **Actions** 탭 → `Build Android APK & AAB` 워크플로가 자동 실행되고, 완료 후 **Artifacts**에서
   - `reply-note-debug-apk` → `app-debug.apk` (폰에 바로 설치해 테스트)
   - `reply-note-release-aab` → `app-release.aab` (Play Console에 업로드)
4. 업로드 키로 서명하려면 같은 화면의 **Secrets** 에 아래를 넣습니다.
   - `RELEASE_KEYSTORE_BASE64`: 업로드 키스토어(jks)를 base64로 인코딩한 문자열
   - `RELEASE_KEYSTORE_PASSWORD`, `RELEASE_KEY_ALIAS`, `RELEASE_KEY_PASSWORD`
   - 비밀이 없으면 릴리스 AAB는 디버그 키로 서명됩니다(테스트 설치·업로드 절차 확인용, 스토어 첫 업로드 전에는 업로드 키 등록 권장).

---

## 6. 제출 전 주의 사항
- 앱 이름·설명에 타사 메신저·SNS 상표(카카오톡·인스타그램 등)는 사용하지 않았습니다. 스토어 문구를 수정할 때도 넣지 마세요.
- AI 프록시를 연결하지 않은 빌드(A안)로 제출한다면, 자세한 설명의 "AI 자동 분석" 문단은 오프라인 기능 소개로 바꿔서 제출하세요. (Data Safety와 설명이 어긋나면 반려 사유가 됩니다)
- Gemini 무료 사용 한도와 Cloudflare Workers 무료 티어 한도는 시점에 따라 달라질 수 있으니, 테스트 전 각 콘솔에서 확인하세요.
