package com.nadojakga.app.data

/** 하나의 입력칸. key 는 Firestore answers 맵에 저장되는 키. */
data class Field(
    val key: String,
    val label: String,
    val multiline: Boolean = false,
)

/**
 * 고르기 문항의 보기 하나.
 * title 은 화면에 굵게 보이고 답으로 저장되는 값, description 은 그 아래 보이는 설명.
 * legacy 는 예전 버전에서 같은 보기를 저장하던 문구 (이미 고른 답을 새 보기로 이어 준다).
 */
data class Choice(
    val title: String,
    val description: String? = null,
    val legacy: List<String> = emptyList(),
)

/** 하나의 질문. 하위 항목(fields)도 보기(choices)도 없으면 질문 자체가 하나의 입력칸이다. */
data class Question(
    val id: String,
    val number: Int,
    val title: String,
    val guide: String? = null,
    val fields: List<Field> = emptyList(),
    /** 고르기 문항일 때의 보기. 선택 결과는 "${id}_choice" 키에 저장된다. */
    val choices: List<Choice> = emptyList(),
    /** true 면 보기를 여러 개 고를 수 있다. 고른 보기들은 한 줄에 하나씩 저장된다. */
    val multiChoice: Boolean = false,
    /** 고르기 문항에 덧붙이는 서술 칸의 제목. 내용은 "${id}_detail" 키에 저장된다. */
    val choiceDetailLabel: String? = null,
) {
    val choiceKey get() = "${id}_choice"
    val detailKey get() = "${id}_detail"

    /** 저장된 값에서 고른 보기의 제목들 (보기 순서대로) */
    fun picked(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        val parts = raw.split('\n').map { it.trim() }.filter { it.isNotEmpty() }
        return choices.filter { c -> parts.any { it == c.title || it in c.legacy } }.map { it.title }
    }

    /** 보기 하나를 눌렀을 때 새로 저장할 값 */
    fun toggle(raw: String?, title: String): String {
        val now = picked(raw)
        val next = when {
            title in now -> now - title
            multiChoice -> choices.map { it.title }.filter { it in now || it == title }
            else -> listOf(title)
        }
        return next.joinToString("\n")
    }

    /** 읽기 화면, PDF 에 보여 줄 선택 결과 (예전 문구로 저장된 답도 새 보기 이름으로) */
    fun pickedText(raw: String?): String? {
        val list = picked(raw)
        return when {
            list.isEmpty() -> raw?.takeIf { it.isNotBlank() }
            list.size == 1 -> list[0]
            else -> list.joinToString("\n") { "- $it" }
        }
    }

    /** 이 질문이 사용하는 모든 저장 키 */
    val keys: List<String>
        get() = buildList {
            if (choices.isNotEmpty()) {
                add(choiceKey)
                if (choiceDetailLabel != null) add(detailKey)
            }
            if (fields.isEmpty() && choices.isEmpty()) add(id)
            fields.forEach { add(it.key) }
        }
}

data class Section(
    val title: String,
    val description: String,
    val questions: List<Question>,
)

/** '나도작가를 위한 질문 리스트.hwpx' 의 질문을 옮긴 것. */
object QuestionBook {

    /** 여러 줄로 답하는 하위 항목들 */
    private fun long(id: String, vararg labels: String): List<Field> =
        labels.mapIndexed { i, label -> Field("${id}_${i + 1}", label, multiline = true) }

    /** 짧게 답하는 하위 항목들 (이름, 나이 등) */
    private fun plainChoices(vararg titles: String): List<Choice> = titles.map { Choice(it) }

    private fun short(id: String, vararg labels: String): List<Field> =
        labels.mapIndexed { i, label -> Field("${id}_${i + 1}", label, multiline = false) }

    /**
     * 지운 항목을 걸러 낸다.
     * 저장 키가 항목의 순서로 정해지므로, 항목을 지울 때 목록에서 바로 빼면 뒤 항목들의 키가 한 칸씩 밀려
     * 이미 쓴 답이 엉뚱한 칸에 나타난다. 그래서 목록에는 남겨 두고 여기서 숨긴다.
     */
    private fun List<Field>.removed(vararg labels: String): List<Field> = filterNot { it.label in labels }

    val sections: List<Section> = listOf(
        Section(
            title = "주제와 장르",
            description = "이야기 창작을 위해 생각을 모으자. 토론하며 답하세요.",
            questions = listOf(
                Question("q1", 1, "결과적으로 어떤 주제를 전하고 싶은가요?"),
                Question("q2", 2, "이야기의 장르는?"),
            ),
        ),
        Section(
            title = "시점과 배경",
            description = "누가 이야기를 들려주는지, 언제 어디서 벌어지는지 정해 봅시다.",
            questions = listOf(
                Question(
                    "q10", 3, "소설의 시점은?",
                    choices = plainChoices(
                        "1인칭 주인공 시점",
                        "1인칭 관찰자 시점",
                        "3인칭 관찰자 시점",
                        "전지적 작가 시점",
                    ),
                    choiceDetailLabel = "이 시점을 고른 이유",
                ),
                Question(
                    "q11", 4, "이야기의 시대적 배경과 공간적 배경은?",
                    fields = long("q11", "시대적 배경", "공간적 배경"),
                ),
            ),
        ),
        Section(
            title = "등장인물",
            description = "주인공, 반동인물, 조력자의 모습을 정해 봅시다.",
            questions = listOf(
                Question(
                    "q3", 5, "주인공은 어떤 사람?",
                    fields = short(
                        "q3", "이름", "나이", "학력", "직업", "가족", "성격", "특별한 능력치",
                        "키", "체형", "피부톤", "눈", "코/입술", "머리 스타일",
                    ).removed("피부톤"),
                ),
                Question(
                    "q4", 6, "주인공과 갈등하는 반동인물은 어떤 사람?",
                    fields = short(
                        "q4", "이름", "나이", "직업", "주인공과의 관계", "성격", "외모", "역할",
                        "특별한 능력치",
                    ).removed("역할"),
                ),
                Question(
                    "q5", 7, "주인공을 도와주는 조력자는 누구?",
                    fields = short(
                        "q5", "이름", "나이", "직업", "주인공과의 관계", "성격", "외모", "역할",
                    ).removed("역할"),
                ),
            ),
        ),
        Section(
            title = "주인공 깊이 보기",
            description = "주인공의 마음속을 들여다봅시다.",
            questions = listOf(
                Question(
                    "q6", 8, "주인공의 욕망과 목표",
                    fields = long(
                        "q6",
                        "그가 겉으로 간절히 원하는 것은(돈, 복수, 합격 등)?",
                        "그에게 진짜로 필요한 것은(인정, 용서, 소속감 등)?",
                        "목숨을 걸고서라도 지키고 싶은 단 한 가지는(신념 혹은 사람)?",
                        "가장 두려워하는 것은(죽음, 혼자가 되는 것, 어두운 공간 등)?",
                    ),
                ),
                Question(
                    "q7", 9, "주인공의 결핍과 모순",
                    fields = long(
                        "q7",
                        "능력이나 성격에서 치명적인 약점은(오만함, 우유부단, 의심 등)?",
                        "말과 행동이 어긋나는 지점은(냉혈인데 고양이 좋아함 등)?",
                        "약점을 숨기기 위한 거짓말은?",
                    ),
                ),
                Question(
                    "q8", 10, "주인공의 과거",
                    fields = long(
                        "q8",
                        "지금의 가치관을 갖게 된 과거의 결정적 사건?",
                        "가족, 친구, 적은 그를 한 단어로 뭐라 하나?",
                        "절대 들키고 싶지 않은 과거의 실수는?",
                    ),
                ),
                Question(
                    "q9", 11, "주인공의 행동과 선택",
                    fields = long(
                        "q9",
                        "극한의 위기에서 가장 먼저 하는 행동은(도망, 정면돌파, 남 탓, 침묵 등)?",
                        "목적을 달성하기 위해 어디까지 선을 넘을 수 있나?",
                        "이야기가 끝날 때, 무엇을 깨닫고 어떻게 변하나?",
                    ),
                ),
            ),
        ),
        Section(
            title = "사건 설계",
            description = "이야기에 긴장감을 부여하면서 사건을 전개할 방법을 생각해 봅시다.",
            questions = listOf(
                Question(
                    "q12", 12, "사건 전개 방법 선택(다수 선택 가능)",
                    multiChoice = true,
                    choices = listOf(
                        Choice(
                            "수수께끼와 추리형",
                            "숨겨진 사실이나 비밀을 조금씩 밝혀나가는 방식.",
                            legacy = listOf("해리 포터 같은 수수께끼형", "수수께끼형"),
                        ),
                        Choice(
                            "반전과 예측 불가형",
                            "독자의 예상과 다른 사건이나 결과를 제시하는 방식.",
                            legacy = listOf("응답하라 1988처럼 예상을 깨뜨리고 단서 찾기형", "반전과 단서 찾기형"),
                        ),
                        Choice(
                            "위기 극복형",
                            "주인공이 예상하지 못한 위기나 어려움에 직면하고, 이를 해결해 나가는 방식.",
                            legacy = listOf("좀비 영화 같은 해결책 찾기형", "해결책 찾기형"),
                        ),
                    ),
                    choiceDetailLabel = "우리 이야기에서는 어떻게 활용할까?",
                ),
                Question(
                    "q13", 13, "이야기에서 중요한 3~5개의 사건을 구상해보자.",
                    guide = "소설의 사건은 인과관계 속에서 연쇄적으로 연결되어 있다.",
                    fields = long("q13", "사건 1", "사건 2", "사건 3", "사건 4 (선택)", "사건 5 (선택)"),
                ),
                Question("q14", 14, "13번 질문에서 어떤 사건을 제일 먼저 보여주고 싶나요? 가장 먼저 보여주고 싶을 정도로 인상적인 사건은 무엇인가요?"),
            ),
        ),
        Section(
            title = "사건 구체화",
            description = "사건 하나하나를 자세하게 그려 봅시다.",
            questions = listOf(
                Question(
                    "q15", 15, "1번 사건 구체화",
                    fields = long(
                        "q15",
                        "시간과 장소는?",
                        "최초로 생겨난 갈등은?",
                        "어떻게 결론 나고 다음 어떤 사건으로 발전하나?",
                        "주인공이 깨달은 것과 성격 변화는?",
                    ),
                ),
                Question(
                    "q16", 16, "2번 사건 구체화",
                    fields = long(
                        "q16",
                        "시간과 장소는?",
                        "더욱 깊어진 갈등의 내용은?",
                        "어떻게 결론 나고 다음 어떤 사건으로 고조되나?",
                        "주인공이 깨달은 것과 성격 변화는?",
                    ),
                ),
                Question(
                    "q17", 17, "3번 사건 구체화",
                    fields = long(
                        "q17",
                        "시간과 장소는?",
                        "최고조에 달한 갈등의 양상은?",
                        "이후 숨은 반전은?",
                        "주인공의 최종 성격 변화는 어떤 모습인가?",
                        "어떻게 결론이 나나요?",
                    ),
                ),
            ),
        ),
        Section(
            title = "마지막 장면",
            description = "독자의 기억에 남을 마지막 장면을 그려 봅시다.",
            questions = listOf(
                Question("q18", 18, "임팩트 있는 마지막 장면은?"),
            ),
        ),
    )

    /** 18개 질문 전체 */
    val allQuestions: List<Question> = sections.flatMap { it.questions }

    val totalCount: Int get() = allQuestions.size

    /** 질문 하나에 한 칸이라도 답했으면 답한 것으로 센다. */
    fun answeredCount(answers: Map<String, String>): Int =
        allQuestions.count { q -> q.keys.any { !answers[it].isNullOrBlank() } }

    fun sectionAnswered(section: Section, answers: Map<String, String>): Int =
        section.questions.count { q -> q.keys.any { !answers[it].isNullOrBlank() } }
}
