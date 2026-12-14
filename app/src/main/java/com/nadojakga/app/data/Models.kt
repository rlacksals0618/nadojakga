package com.nadojakga.app.data

import java.util.Date

object Roles {
    /** 일반인: 학교와 관계없이 혼자 쓰는 회원. 작품은 본인만 볼 수 있다 */
    const val GENERAL = "general"
    const val STUDENT = "student"
    const val TEACHER = "teacher"
}

object Status {
    const val DRAFT = "draft"
    const val SUBMITTED = "submitted"
}

/** 제출한 작품을 같은 반 친구와 선생님에게 보여 줄지 */
object Visibility {
    const val PUBLIC = "public"
    const val PRIVATE = "private"
}

/**
 * 교사 작품을 공유할 반. "학년-반" 문자열로 저장한다 (예: "2-3").
 * 서버 보안 규칙의 allTargets() 와 범위가 같아야 한다 (1~3학년, 1~20반).
 */
object ShareTarget {
    val GRADES = 1..3
    val CLASSES = 1..20

    fun key(grade: Int, classNum: Int) = "$grade-$classNum"

    private fun parse(key: String): Pair<Int, Int>? {
        val p = key.split('-')
        val g = p.getOrNull(0)?.toIntOrNull() ?: return null
        val c = p.getOrNull(1)?.toIntOrNull() ?: return null
        return g to c
    }

    /** 예) "2학년 1·3반, 3학년 2반" */
    fun summary(targets: Collection<String>): String =
        targets.mapNotNull { parse(it) }
            .groupBy({ it.first }, { it.second })
            .toSortedMap()
            .entries.joinToString(", ") { (g, cs) -> "${g}학년 ${cs.sorted().joinToString("·")}반" }
}

/** 친구 작품을 신고하는 이유. 키는 서버 보안 규칙의 목록과 같아야 한다 */
object ReportReason {
    val all: List<Pair<String, String>> = listOf(
        "abuse" to "욕설이나 비속어",
        "bullying" to "따돌림이나 괴롭힘",
        "privacy" to "다른 사람의 개인정보 노출",
        "inappropriate" to "선정적이거나 폭력적인 내용",
        "other" to "기타",
    )

    fun label(key: String): String = all.firstOrNull { it.first == key }?.second ?: "기타"
}

/**
 * Firestore reports/{workId_신고한학생uid} : 학생이 같은 반 친구의 공개 작품을 신고한 기록.
 * 신고한 학생에게는 그 작품이 더 이상 보이지 않고 (blockAuthor 면 그 친구의 작품 전체),
 * 같은 학교 교사는 신고 내용을 보고 작품을 삭제하거나 신고를 해제한다.
 */
data class Report(
    val id: String,
    val workId: String,
    val authorUid: String,
    val reporterUid: String,
    val schoolCode: String,
    val reason: String,
    val detail: String,
    val blockAuthor: Boolean,
    val createdAt: Date?,
)

/**
 * 학교 (나이스 교육정보 개방포털의 학교기본정보)
 * code = 표준학교코드(7자리). 학교는 이름이 아니라 이 코드로 구분한다.
 * (이름이 같은 학교가 여러 지역에 있고, 띄어쓰기 차이로 다른 학교가 되는 일을 막기 위함)
 */
data class School(
    val code: String,
    val name: String,
    /** 시도교육청 코드 (예: B10 = 서울). 교사 메일 인증에서 메일 주소와 지역을 맞춰 볼 때 쓴다 */
    val officeCode: String,
    val officeName: String,
    val address: String,
)

/** Firestore users/{uid} */
data class Profile(
    val uid: String,
    val loginId: String,
    val role: String,
    val grade: Int,
    val classNum: Int,
    val group: Int,
    val name: String,
    val schoolCode: String = "",
    val schoolName: String = "",
    val officeCode: String = "",
) {
    val isTeacher: Boolean get() = role == Roles.TEACHER
    val isGeneral: Boolean get() = role == Roles.GENERAL

    /** 학교 기준이 생기기 전에 가입한 계정은 학교 정보가 없다 */
    val hasSchool: Boolean get() = schoolCode.isNotBlank()

    /** 예) 2학년 3반 4조 김철수 */
    val label: String
        get() = when {
            isGeneral -> "일반 회원  $loginId"
            isTeacher -> "$name 선생님"
            else -> authorLabel(grade, classNum, group, name)
        }

    /** 상단에 보이는 소속 + 이름 */
    val headline: String
        get() = if (isGeneral) label else "$schoolName  $label"
}

fun authorLabel(grade: Int, classNum: Int, group: Int, name: String): String =
    if (grade <= 0) "$name 선생님" else "${grade}학년 ${classNum}반 ${group}조 $name"

/** Firestore submissions/{id} : 학생 한 명(또는 한 조)의 작품 = 질문지 답안 */
data class Work(
    val id: String,
    val uid: String,
    val schoolCode: String = "",
    val grade: Int,
    val classNum: Int,
    val group: Int,
    val authorName: String,
    val title: String,
    val answers: Map<String, String>,
    val status: String,
    val createdAt: Date?,
    val updatedAt: Date?,
    val submittedAt: Date?,
    /** "" = 공개 설정이 생기기 전에 제출한 작품 (예전에는 제출 = 공개였음) */
    val visibility: String = "",
    /** 교사 작품을 공유할 반 목록 (예: "2-3" = 2학년 3반). 학생 작품은 비어 있다 */
    val targets: List<String> = emptyList(),
) {
    val isSubmitted: Boolean get() = status == Status.SUBMITTED
    val isPublic: Boolean get() = visibility == Visibility.PUBLIC
    /** 교사가 쓴 작품 (교사 프로필은 학년/반이 0) */
    val isTeacherWork: Boolean get() = grade <= 0
    val authorLabel: String get() = authorLabel(grade, classNum, group, authorName)
    val answeredCount: Int get() = QuestionBook.answeredCount(answers)
}
