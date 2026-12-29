package com.jujuv.replynote.ime

import android.inputmethodservice.InputMethodService
import android.view.View
import android.view.inputmethod.InputConnection
import android.widget.LinearLayout
import android.widget.TextView

/**
 * [2단계 확장용 · 1단계 빌드 미포함] '뭐라 답하지 키보드' 골격.
 *
 * 설계 원칙
 *  - InputMethodService만 구현합니다. 접근성 서비스·화면 위 오버레이·알림 읽기는 쓰지 않습니다.
 *  - 키보드가 지나가는 모든 키 입력을 수집·저장·전송하지 않습니다.
 *  - 사용자가 직접 선택(드래그)했거나 직접 입력한 초안 1개만 3톤 답장 후보의 재료로 씁니다.
 *  - 2단계에서 공용 :core 모듈의 ReplyEngine(오프라인 3톤)을 연결합니다.
 */
class ReplyKeyboardService : InputMethodService() {

    override fun onCreateInputView(): View {
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        listOf("담백", "부드럽게", "유머").forEach { toneLabel ->
            val chip = TextView(this).apply {
                text = toneLabel
                setOnClickListener { onToneChipClicked(toneLabel) }
            }
            bar.addView(chip)
        }
        return bar
    }

    /**
     * 후보 칩을 눌렀을 때: 현재 입력창에서 사용자가 직접 선택한 문장을 우선 재료로 쓰고,
     * 선택이 없으면 초안 전체를 넘깁니다. (그 밖의 입력 이력은 보관하지 않습니다.)
     * 2단계 연결 예:
     *   val source = selectedText.ifEmpty { draftText }
     *   val replies = replyEngine.suggestWithOptionalAi(rel = "friend", situation = "general", incomingText = source, userConsentedAi = false)
     *   candidate 3개를 후보 줄에 띄우고, 사용자가 누른 후보만 commitText()로 삽입합니다.
     */
    private fun onToneChipClicked(toneLabel: String) {
        val ic: InputConnection = currentInputConnection ?: return
        val selectedText = ic.getSelectedText(0)?.toString()?.trim().orEmpty()
        // TODO(2단계): :core 의 ReplyEngine으로 3톤 후보를 만들어 후보 줄에 표시합니다.
        // 지금은 골격만 두며, 어떤 키 입력도 서버·기기 어디에도 저장하지 않습니다.
        if (selectedText.isNotEmpty()) {
            // 사용자가 직접 선택한 문장이 있을 때만 후보 생성 재료로 사용합니다.
        }
    }

    override fun onEvaluateFullscreenMode(): Boolean = false
}
