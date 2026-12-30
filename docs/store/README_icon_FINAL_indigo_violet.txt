뭐라 답하지 / 뭐라 보내지? — 최종 앱 아이콘 패키지 (인디고 홀로그램 × 바이올렛 오로라)
================================================================
확정 원본: jujuv_icon_FINAL_mashup_indigo_violet.png (1024x1024 RGB)
생성일: 2026-12-31 (Asia/Seoul)

★ 이 패키지가 기존 jujuv_reply_note_icon_B_accent_pack_20261231.zip (B안 + 눈 포인트 액센트)을
  최종 대체합니다. 이후 Play Console·앱 프로젝트에는 이 zip과 play_512 파일을 쓰세요.

1. 들어 있는 파일
----------------------------------------------------------------
playstore-512.png                                 512x512  RGBA(불투명)  Google Play 스토어 등록 아이콘
res/mipmap-mdpi/ic_launcher.png                    48x48   RGBA(불투명)  레거시 런처 아이콘(정사각)
res/mipmap-hdpi/ic_launcher.png                    72x72   RGBA(불투명)
res/mipmap-xhdpi/ic_launcher.png                   96x96   RGBA(불투명)
res/mipmap-xxhdpi/ic_launcher.png                 144x144  RGBA(불투명)
res/mipmap-xxxhdpi/ic_launcher.png                192x192  RGBA(불투명)
res/mipmap-mdpi/ic_launcher_round.png              48x48   RGBA(원형 알파 마스크)
res/mipmap-hdpi/ic_launcher_round.png              72x72   RGBA(원형 알파 마스크)
res/mipmap-xhdpi/ic_launcher_round.png             96x96   RGBA(원형 알파 마스크)
res/mipmap-xxhdpi/ic_launcher_round.png           144x144  RGBA(원형 알파 마스크)
res/mipmap-xxxhdpi/ic_launcher_round.png          192x192  RGBA(원형 알파 마스크)
res/drawable-xxxhdpi/ic_launcher_foreground.png   432x432  RGBA(불투명, 풀 블리드)  적응형 아이콘 포그라운드
README.txt
(모든 리샘플링: Pillow LANCZOS. ic_launcher_round.png의 원형 마스크는 8배 슈퍼샘플링 안티에일리어싱.)

2. 색 코드 (원본 실측 평균)
----------------------------------------------------------------
왼쪽 위 인디고        rgb(29,40,111) #1D286F  (진한 남보라)
왼쪽 중간 인디고      rgb(24,33,97) #182161
위쪽 블루             rgb(41,61,168) #293DA8
오른쪽 위 밝은 블루   rgb(61,88,228) #3D58E4
오른쪽 중간 바이올렛  rgb(165,28,238) #A51CEE
오른쪽 아래 마젠타    rgb(216,26,242) #D81AF2
청록(홀로그램) 말풍선 rgb(56,146,150) #389296
흰 말풍선(밝은 면)    rgb(252,250,246) #FCFAF6
체크 마젠타           rgb(207,72,226) #CF48E2
대각선 경계: x + y ≈ 1023 (좌하단 (0,1024) ↔ 우상단 (1024,0), 45도). 중앙부에 밝은 보랏빛 발광선.

3. 원형 크롭 시 말풍선 잘림 주의 체크 결과  [잘림 없음]
----------------------------------------------------------------
- 원형 마스크: 아이콘 정사각형에 내접하는 원(반지름 = 한 변의 1/2).
- 두 말풍선(꼬리·눈·윙크·체크·볼터치 포함) 전체의 중심(512,512) 기준 최대 반경:
    1024px 원본 기준 482.74px  = 원 반지름(512px)의 94.3%
    (가장 바깥 지점: 흰 말풍선 꼬리 끝 (x=868, y=837))
  말풍선 경계 상자: x 143~880, y 186~840
- 주변 별·보케 점(스파크)까지 포함한 최대 반경: 495.81px
    (가장 바깥 점 (x=870, y=854) — 작은 보케 점)
- 원 가장자리까지 남는 여유: 말풍선 기준 원본 29.26px / 스파크 포함 16.19px
    mdpi 48px: 1.37px / hdpi 72px: 2.06px /
    xhdpi 96px: 2.74px / xxhdpi 144px: 4.11px /
    xxxhdpi 192px: 5.49px
- 각 밀도별 원형 아이콘에서 원 밖으로 잘려나가는 말풍선 픽셀 수: 전 밀도 0 픽셀.
  (스파크 포함 0 픽셀: mdpi:0, hdpi:0, xhdpi:0, xxhdpi:0, xxxhdpi:0)
  → 홀로그램 왼쪽 말풍선과 윙크+체크 흰 말풍선 모두 원 안에 온전히 들어옴. 잘림 없음.
- 미리보기: /workspace/work/icon_FINAL_preview.png
  (원형 크롭 360px 확대, 밀도별 48/72/96/144/192 실물 크기, 적응형 포그라운드 안전영역 오버레이,
   적응형 원/스쿼클/라운드스퀘어 마스크 시뮬레이션 및 1.33배 확대)

4. 적응형 아이콘 (Android 8.0+)
----------------------------------------------------------------
ic_launcher_foreground.png는 108dp x 4배 = 432x432px 캔버스입니다.
- 원화 전체(대각선 인디고×바이올렛 배경 + 두 말풍선 + 글로우 + 별·스파크)를 중심 기준
  268/1024 = 0.26172배 (268x268px)로 줄여 캔버스 중앙(x 82~349)에 그대로 배치했습니다.
  → 말풍선·꼬리·스파크·글로우·대각선 발광선이 원본 그대로, 안전영역 안에 자연스럽게 들어옵니다.
- 풀 블리드: 268px 사각형 바깥(사방 82px 링)은 같은 원화의 가장자리 픽셀을 중심에서 바깥으로 방사형 연장
  (edge clamp)해 이어 붙였습니다. 대각선 배경(x+y≈431.7 → 캔버스 대각선 x+y=432)이
  432px 캔버스 네 모서리까지 그대로 이어지고, 캔버스 전면이 불투명(alpha=255)이라 어떤 마스크 모양
  (원/스쿼클/라운드스퀘어/티어드롭)에서도 투명 틈이나 이음새가 보이지 않습니다.
  (사각형 테두리 4곳 이음부의 평균 색 점프: 좌 0.884 / 우 1.028 /
   상 1.086 / 하 0.61 (0~255 스케일, 최대 67.0) — 일반 이웃 화소 변화와 같은 수준)
- 66dp 안전영역(지름 264px, 반지름 132px): 실측 말풍선 최대 반경 126.70px <= 132px (여유 5.30px).
  (가장 바깥 지점: 흰 말풍선 꼬리 끝, 캔버스 좌표 (x=309, y=301))
  별·보케 점까지 포함한 최대 반경 129.43px <= 132px (여유 2.57px).
- 72dp 가시 뷰포트(지름 288px, 반지름 144px) 안에도 여유 14.57px.
  안전영역 밖 말풍선 픽셀 0 / 가시 뷰포트 밖 말풍선 픽셀 0 /
  스쿼클(n=4) 뷰포트 밖 말풍선 픽셀 0 / 안전영역 밖 아트워크(스파크 포함) 픽셀 0 /
  가시 뷰포트 밖 아트워크 픽셀 0.
- 배경 레이어: 포그라운드가 불투명 풀 블리드라 실제로는 보이지 않음. 아무 색이나 지정 가능(권장 #1D286F).

  res/mipmap-anydpi-v26/ic_launcher.xml
  ------------------------------------------------------------
  <?xml version="1.0" encoding="utf-8"?>
  <adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
      <background android:drawable="@color/ic_launcher_background"/>
      <foreground android:drawable="@drawable/ic_launcher_foreground"/>
  </adaptive-icon>

  res/mipmap-anydpi-v26/ic_launcher_round.xml  (내용 동일)
  ------------------------------------------------------------
  <?xml version="1.0" encoding="utf-8"?>
  <adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
      <background android:drawable="@color/ic_launcher_background"/>
      <foreground android:drawable="@drawable/ic_launcher_foreground"/>
  </adaptive-icon>

  res/values/colors.xml
  ------------------------------------------------------------
  <resources>
      <color name="ic_launcher_background">#1D286F</color>
  </resources>

5. 적용 방법
----------------------------------------------------------------
- Google Play Console 스토어 등록정보: playstore-512.png 업로드 (512x512, 불투명 PNG).
- Android Studio 프로젝트: zip 안의 res/ 폴더를 app/src/main/res/ 에 병합하고 위 XML 3개를 추가.
- 레거시(Android 7 이하) 아이콘은 ic_launcher.png / ic_launcher_round.png 가 그대로 쓰입니다.
- 원본 1024px: /workspace/downloads/jujuv_icon_FINAL_mashup_indigo_violet.png
- 최종 대체: 이 패키지가 jujuv_reply_note_icon_B_accent_pack_20261231.zip 을(를) 대체합니다.
