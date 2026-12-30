import com.jujuv.replynote.engine.DraftReviewFallback
import com.jujuv.replynote.engine.DraftReviewResult

private var pass = 0
private var fail = 0

private fun ok(cond: Boolean, msg: String) {
    if (cond) {
        pass++
        println("  [PASS] $msg")
    } else {
        fail++
        println("  [FAIL] $msg")
    }
}

private data class Case(
    val name: String,
    val draft: String,
    val relation: String,
    val verdict: String,
    val burden: Int,
    val ghostRisk: String,
    val ghostScore: Int,
    val reasons: List<String>
)

private fun checkSmooth(c: Case, r: DraftReviewResult) {
    // 3톤 모두 비어 있지 않고 서로 달라야 합니다.
    ok(r.plain.isNotBlank() && r.soft.isNotBlank() && r.humor.isNotBlank(), "${c.name}: 3톤 모두 비어 있지 않음")
    ok(r.plain != r.soft && r.soft != r.humor && r.plain != r.humor, "${c.name}: 3톤이 서로 다름")
    // 고쳐 쓴 문장에는 반복 문장부호(??, !!)가 남지 않아야 합니다.
    val all = listOf(r.plain, r.soft, r.humor)
    ok(all.none { it.contains("??") || it.contains("!!") }, "${c.name}: 수정안에 ??/!! 없음")
    // 압박 표현이 수정안에 남지 않아야 합니다. (초안에 있던 경우에도 치환)
    val pushy = Regex("빨리|당장|왜\\s*답|언제\\s*답|답장\\s*좀|답\\s*좀|전화해")
    ok(all.none { pushy.containsMatchIn(it) }, "${c.name}: 수정안에 재촉 표현 없음")
    // 공백 정리(앞뒤 공백·연속 공백·문장부호 앞 공백 없음)
    ok(all.none { it != it.trim() || it.contains("  ") || Regex("\\s+[?.!,]").containsMatchIn(it) }, "${c.name}: 공백·문장부호 정리")
    // comment 가 비어 있지 않음
    ok(r.comment.isNotBlank(), "${c.name}: 한 줄 코멘트 있음")
    // source = offline, mode = review_draft
    ok(r.source == "offline" && r.mode == "review_draft", "${c.name}: source=offline · mode=review_draft")
}

fun main() {
    println("=== v2.5 DraftReviewFallback 실전 예시 검증 ===")
    val koComments = mapOf(
        "too_long" to "조금 길어서 부담을 줄 수 있어요. 핵심만 남기고 짧게 줄여 보세요.",
        "many_questions" to "물음표가 많으면 답장하기 벅차게 느껴질 수 있어요. 질문은 하나로 줄여 보세요.",
        "pushy" to "재촉하는 듯한 표현이 있어요. 상대가 편할 때 답할 수 있게 여지를 남겨 주세요.",
        "stiff" to "어미가 다소 딱딱해요. '해요'체로 부드럽게 바꿔 보세요.",
        "mixed_speech" to "존댓말과 반말이 섞여 있어요. 한 가지 말투로 맞춰 보세요.",
        "no_hook" to "답하기 쉬운 여지가 적어요. 가벼운 질문이나 선택지를 하나 얹어 보세요.",
        "all_ok" to "부담 없이 읽히는 초안이에요. 그대로 보내도 괜찮아요."
    )

    val cases = listOf(
        // ── v2.4 명세 §6-5 실측 6예시 (점수·판정 회귀 0 확인) ──
        Case("명세1 내일 시간 돼?", "내일 시간 돼?", "opener", "ok", 2, "low", 32, listOf("all_ok")),
        Case("명세2 왜 답장 안 해? 바빠?", "왜 답장 안 해? 바빠?", "friend", "risky", 3, "high", 62, listOf("pushy")),
        Case(
            "명세3 긴 격식 초안",
            "안녕하세요. 어제 모임 관련해서 연락드립니다. 혹시 이번 주 금요일 저녁에 시간 괜찮으실까요? 가능하시면 알려주세요.",
            "opener", "dry", 2, "mid", 41, listOf("too_long")
        ),
        Case("명세4 안녕하세요! 나 내일 갈게", "안녕하세요! 나 내일 갈게", "friend", "dry", 2, "low", 33, listOf("mixed_speech", "no_hook")),
        Case(
            "명세5 배려 있는 선톡",
            "안녕하세요! 혹시 이번 주말에 시간 괜찮으세요? 편하실 때 답 주세요.",
            "opener", "ok", 1, "low", 21, listOf("all_ok")
        ),
        Case("명세6 그냥 연락해봐", "그냥 연락해봐", "friend", "dry", 2, "low", 30, listOf("no_hook")),
        // ── v2.5 자연스러운 한국어 실전 예시 ──
        Case("친구 약속", "내일 저녁에 시간 돼? 같이 밥 먹자!", "friend", "ok", 2, "low", -1, listOf("all_ok")),
        Case(
            "직장 자료 확인",
            "사장님, 어제 보내드린 자료 확인하셨나요? 혹시 수정할 부분 있으시면 언제든 말씀해 주세요. 빠른 회신 부탁드립니다.",
            "work", "dry", 2, "low", -1, listOf("stiff")
        ),
        Case("친구 재촉", "야 이거 진짜 웃기다 ㅋㅋ 너 무슨 일 있어? 답장 좀 해", "friend", "risky", 3, "mid", -1, listOf("pushy")),
        Case(
            "가족 생신 축하",
            "어머니 생신 축하드려요! 건강하게 오래오래 사세요. 다음 주말에 뵈러 갈게요.",
            "family", "dry", 2, "low", -1, listOf("no_hook")
        ),
        Case(
            "선배님 조언 부탁",
            "선배님 안녕하세요! 저 이번에 이직 준비 중인데 혹시 시간 되실 때 조언 좀 부탁드려도 될까요?",
            "some", "ok", 1, "low", -1, listOf("all_ok")
        ),
        Case("연인 압박", "지금 당장 전화해!! 왜 답장 안 해??", "love", "risky", 5, "high", -1, listOf("pushy")),
        Case("친구 주말", "이번 주말에 뭐 해? 시간 있으면 같이 놀자!", "friend", "ok", 2, "low", -1, listOf("all_ok")),
        Case(
            "연말 약속(season)",
            "연말 모임 때 뵙고 싶어요. 혹시 12월 30일 저녁에 시간 괜찮으실까요?",
            "season", "ok", 1, "low", -1, listOf("all_ok")
        )
    )

    cases.forEach { c ->
        val r = DraftReviewFallback.review(c.draft, c.relation, "ko", koComments)
        println("\n[${c.name}] relation=${c.relation}")
        println("  초안 : ${c.draft}")
        println("  판정 : ${r.verdict} | burden=${r.burden}(${r.burdenLevel}) | ghost=${r.ghostRisk}(${r.ghostScore}) | reasons=${r.reasons} | code=${r.commentCode}")
        println("  코멘트: ${r.comment}")
        println("  담백 : ${r.plain}")
        println("  부드 : ${r.soft}")
        println("  유머 : ${r.humor}")
        ok(r.verdict == c.verdict, "${c.name}: verdict=${c.verdict}")
        ok(r.burden == c.burden, "${c.name}: burden=${c.burden}")
        ok(r.burdenLevel == when {
            c.burden <= 2 -> "low"; c.burden == 3 -> "mid"; else -> "high"
        }, "${c.name}: burdenLevel 일치")
        ok(r.ghostRisk == c.ghostRisk, "${c.name}: ghostRisk=${c.ghostRisk}")
        if (c.ghostScore >= 0) ok(r.ghostScore == c.ghostScore, "${c.name}: ghostScore=${c.ghostScore}") else ok(r.ghostScore in 0..100, "${c.name}: ghostScore 범위(0~100)=${r.ghostScore}")
        ok(r.reasons == c.reasons, "${c.name}: reasons=${c.reasons}")
        checkSmooth(c, r)
    }

    // ── 개별 리라이트 품질 확인 ──
    println("\n=== 리라이트 품질 세부 확인 ===")
    val r2 = DraftReviewFallback.review("왜 답장 안 해? 바빠?", "friend", "ko", koComments)
    ok(r2.plain == "바쁜가 봐?", "친구 재촉 초안 → 담백 '바쁜가 봐?'")
    ok(r2.soft.contains("안녕") && r2.soft.contains("시간 될 때 답 주면 돼."), "친구 재촉 초안 → 부드럽게에 인사·여유 마무리")

    val r4 = DraftReviewFallback.review("안녕하세요! 나 내일 갈게", "friend", "ko", koComments)
    ok(!r4.soft.contains("안녕하세요") && r4.soft.contains("안녕"), "혼용 말투(친구) → 부드럽게가 반말 인사로 통일")
    ok(r4.soft.contains("갈게"), "혼용 말투(친구) → 반말 어미 유지")

    val r8 = DraftReviewFallback.review(
        "사장님, 어제 보내드린 자료 확인하셨나요? 혹시 수정할 부분 있으시면 언제든 말씀해 주세요. 빠른 회신 부탁드립니다.",
        "work", "ko", koComments
    )
    ok(!r8.plain.contains("빠른 회신") && !r8.soft.contains("빠른 회신"), "직장 초안 → '빠른 회신 부탁드립니다'가 부드러운 표현으로 치환")
    ok(r8.soft.contains("말씀해 주세요") || r8.soft.contains("편하실 때 말씀 주세요.") || r8.soft.contains("말씀 주시면"), "직장 초안 → 부드럽게에 격식 있는 말씀 마무리")
    ok(r8.soft.startsWith("안녕하세요") || r8.soft.contains("안녕하세요"), "직장 초안 → 부드럽게에 존댓말 인사")

    val r9 = DraftReviewFallback.review("야 이거 진짜 웃기다 ㅋㅋ 너 무슨 일 있어? 답장 좀 해", "friend", "ko", koComments)
    ok(!r9.plain.contains("답장 좀") && r9.plain.contains("시간 될 때 답 주면 좋아"), "친구 재촉 초안 → '답장 좀 해'가 '시간 될 때 답 주면 좋아'로 치환")

    val r12 = DraftReviewFallback.review("지금 당장 전화해!! 왜 답장 안 해??", "love", "ko", koComments)
    ok(r12.plain == "통화 가능해? 바쁜가 봐?", "연인 압박 초안 → 담백 '통화 가능해? 바쁜가 봐?'")
    ok(r12.soft.startsWith("안녕, "), "연인(반말) 초안 → 부드럽게가 반말 인사로 시작")

    val r14 = DraftReviewFallback.review(
        "연말 모임 때 뵙고 싶어요. 혹시 12월 30일 저녁에 시간 괜찮으실까요?", "season", "ko", koComments
    )
    ok(r14.soft.contains("안녕하세요!"), "season(연말·신정) → 격식(존댓말) 묶음으로 리라이트")
    ok(DraftReviewFallback.normalizeRelation("season") == "season", "normalizeRelation: season 유지")
    ok(DraftReviewFallback.normalizeRelation("unknown") == "friend", "normalizeRelation: 목록 밖은 friend")

    // comment 언어별 맵 전달 확인 (영어)
    val en = mapOf("all_ok" to "This draft reads comfortably. It's fine to send as is.")
    val rEn = DraftReviewFallback.review("내일 시간 돼?", "opener", "en", en)
    ok(rEn.comment == "This draft reads comfortably. It's fine to send as is.", "comments 맵(언어별 코멘트)을 화면 언어 문장으로 사용")

    // 빈 맵이면 한국어 기본 코멘트로 안전 폴백
    val rDef = DraftReviewFallback.review("내일 시간 돼?", "opener", "en", emptyMap())
    ok(rDef.comment == "부담 없이 읽히는 초안이에요. 그대로 보내도 괜찮아요.", "comments 맵이 비면 한국어 기본 코멘트로 폴백")

    println("\n결과: $pass PASS / $fail FAIL")
    if (fail > 0) kotlin.system.exitProcess(1)
}
