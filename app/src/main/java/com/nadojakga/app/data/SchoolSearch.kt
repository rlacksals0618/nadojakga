package com.nadojakga.app.data

import com.nadojakga.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * 나이스 교육정보 개방포털(open.neis.go.kr)의 "학교기본정보"로 실제 중학교를 검색한다.
 *
 * - 띄어쓰기는 모두 지우고 검색한다. ("가락 중학교" -> "가락중학교")
 * - 학교 이름 일부만 넣어도 된다. ("가락" -> 가락중학교, 신가락중학교 ...)
 * - 인증키가 없으면 한 번에 5곳씩, 인증키가 있으면 30곳씩 받아 온다.
 *   인증키는 local.properties 의 neis.apiKey 에 넣으면 앱에 포함된다. (없어도 동작함)
 */
object SchoolSearch {

    /** 시도교육청 (나이스 코드, 화면에 보일 이름) */
    val offices: List<Pair<String, String>> = listOf(
        "B10" to "서울", "C10" to "부산", "D10" to "대구", "E10" to "인천",
        "F10" to "광주", "G10" to "대전", "H10" to "울산", "I10" to "세종",
        "J10" to "경기", "K10" to "강원", "M10" to "충북", "N10" to "충남",
        "P10" to "전북", "Q10" to "전남", "R10" to "경북", "S10" to "경남",
        "T10" to "제주",
    )

    private const val ENDPOINT = "https://open.neis.go.kr/hub/schoolInfo"
    private val apiKey: String get() = BuildConfig.NEIS_API_KEY
    val pageSize: Int get() = if (apiKey.isBlank()) 5 else 30

    class Page(val schools: List<School>, val total: Int)

    /** 검색어 정리: 공백(띄어쓰기, 줄바꿈 등)을 모두 없앤다 */
    fun normalize(query: String): String = query.replace(Regex("\\s+"), "")

    /**
     * @param officeCode 시도교육청 코드. null 이면 전국
     * @param page 1부터 시작
     */
    suspend fun search(query: String, officeCode: String?, page: Int): Page = withContext(Dispatchers.IO) {
        val params = buildList {
            add("Type" to "json")
            add("pIndex" to page.toString())
            add("pSize" to pageSize.toString())
            add("SCHUL_KND_SC_NM" to "중학교")
            add("SCHUL_NM" to normalize(query))
            if (officeCode != null) add("ATPT_OFCDC_SC_CODE" to officeCode)
            if (apiKey.isNotBlank()) add("KEY" to apiKey)
        }.joinToString("&") { (k, v) -> "$k=" + URLEncoder.encode(v, "UTF-8") }

        val conn = URL("$ENDPOINT?$params").openConnection() as HttpURLConnection
        val body = try {
            conn.connectTimeout = 10_000
            conn.readTimeout = 15_000
            if (conn.responseCode != 200) error("학교 정보 서버 응답 오류 (${conn.responseCode})")
            conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
        parse(body)
    }

    internal fun parse(body: String): Page {
        val root = JSONObject(body)
        // 결과가 없거나 오류이면 {"RESULT":{"CODE":"INFO-200", ...}} 형태로 온다
        root.optJSONObject("RESULT")?.let { r ->
            if (r.optString("CODE") == "INFO-200") return Page(emptyList(), 0)
            error("학교 검색 오류: ${r.optString("MESSAGE")}")
        }
        val arr = root.getJSONArray("schoolInfo")
        val head = arr.getJSONObject(0).getJSONArray("head")
        val total = head.getJSONObject(0).optInt("list_total_count")
        val rows = arr.getJSONObject(1).getJSONArray("row")
        val schools = (0 until rows.length()).mapNotNull { i ->
            val r = rows.getJSONObject(i)
            val code = r.str("SD_SCHUL_CODE")
            // 아직 문을 열지 않은 "(가칭)" 학교는 학교 코드가 비어 있다 -> 제외
            if (code.isEmpty()) return@mapNotNull null
            School(
                code = code,
                name = r.str("SCHUL_NM"),
                officeCode = r.str("ATPT_OFCDC_SC_CODE"),
                officeName = r.str("LCTN_SC_NM"),
                address = r.str("ORG_RDNMA"),
            )
        }
        return Page(schools, total)
    }

    /** JSON 의 null 은 optString 으로 읽으면 "null" 글자가 되므로 따로 처리 */
    private fun JSONObject.str(key: String): String = if (isNull(key)) "" else optString(key).trim()
}

/**
 * 교사 인증용 교육청 업무 메일 주소.
 * 교사는 학교가 속한 시도교육청의 메일로 인증해야 가입할 수 있다.
 * (서버 보안 규칙 firestore.rules 의 teacherMailPattern() 과 내용이 같아야 한다)
 */
object TeacherMail {
    /** 시도교육청 코드 -> 인정하는 메일 주소(@ 뒤) */
    val domains: Map<String, List<String>> = mapOf(
        "B10" to listOf("sen.go.kr"),                          // 서울
        "C10" to listOf("pen.go.kr"),                          // 부산
        "D10" to listOf("dge.go.kr"),                          // 대구
        "E10" to listOf("ice.go.kr"),                          // 인천
        "F10" to listOf("gen.go.kr", "jne.go.kr", "jge.go.kr"), // 광주 (전남광주 통합)
        "G10" to listOf("dje.go.kr"),                          // 대전
        "H10" to listOf("use.go.kr"),                          // 울산
        "I10" to listOf("sje.go.kr"),                          // 세종
        "J10" to listOf("goe.go.kr"),                          // 경기
        "K10" to listOf("gwe.go.kr"),                          // 강원
        "M10" to listOf("cbe.go.kr"),                          // 충북
        "N10" to listOf("cne.go.kr"),                          // 충남
        "P10" to listOf("jbe.go.kr"),                          // 전북
        "Q10" to listOf("gen.go.kr", "jne.go.kr", "jge.go.kr"), // 전남 (전남광주 통합)
        "R10" to listOf("gbe.kr", "gbe.go.kr"),                // 경북
        "S10" to listOf("gne.go.kr"),                          // 경남
        "T10" to listOf("jje.go.kr"),                          // 제주
    )

    private fun host(email: String) = email.trim().lowercase().substringAfter('@', "")

    private fun matches(host: String, domain: String) = host == domain || host.endsWith(".$domain")

    /** 이 메일로 인증할 수 있는 시도교육청 코드들 (교육청 메일이 아니면 빈 목록) */
    fun officesFor(email: String): List<String> {
        val h = host(email)
        if (h.isEmpty()) return emptyList()
        return domains.filterValues { list -> list.any { matches(h, it) } }.keys.toList()
    }

    fun isEducationMail(email: String) = officesFor(email).isNotEmpty()

    /** 안내 문구용: "sen.go.kr" 등 */
    fun domainsText(officeCode: String): String =
        domains[officeCode].orEmpty().joinToString(", ") { "@$it" }
}
