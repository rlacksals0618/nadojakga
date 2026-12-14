package com.nadojakga.app.ui

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

/** 앱 사용 안내를 이 기기에서 본 적이 있는지 기억한다 */
object TutorialPrefs {
    private const val FILE = "nadojakga_prefs"
    private const val KEY_SEEN = "tutorial_seen_v1"

    fun seen(context: Context): Boolean =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getBoolean(KEY_SEEN, false)

    fun markSeen(context: Context) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putBoolean(KEY_SEEN, true).apply()
    }
}

/** 안내 한 쪽: 제목, 화면 그림, 설명, 강조 문구 */
private class TutorialPage(
    val title: String,
    val points: List<String>,
    val highlight: String? = null,
    val mock: (@Composable () -> Unit)? = null,
)

private val pages = listOf(
    TutorialPage(
        title = "이야기를 쓰기 전에,\n먼저 구상해 보세요",
        points = listOf(
            "'나도작가 - 소설 창작 준비단계'는 이야기를 쓰기 전에 등장인물의 캐릭터성과 이야기의 전개, 사건, 배경 등을 구상하는 데 도움을 주는 앱입니다.",
            "질문에 하나씩 답하다 보면 내 이야기의 설계도가 완성됩니다.",
            "옆으로 넘기면서 앱의 주요 화면과 기능을 살펴보세요.",
        ),
        mock = { MockIntro() },
    ),
    TutorialPage(
        title = "회원가입: 나에게 맞는 분류를 고르세요",
        points = listOf(
            "일반인: 아이디와 비밀번호만으로 가입합니다. 작성한 내용은 나만 볼 수 있습니다.",
            "학생: 학교, 학년, 반, 조, 이름을 입력해 가입합니다. 같은 반 친구들과 작품을 나눌 수 있습니다.",
            "교사: 교육청 업무 메일로 인증한 뒤 가입합니다. 우리 학교 학생들이 공개한 작품을 볼 수 있습니다.",
        ),
        mock = { MockSignup() },
    ),
    TutorialPage(
        title = "홈 화면: 내 작품 모아 보기",
        points = listOf(
            "아래 [새 작품 만들기]를 눌러 제목을 정하면 바로 질문에 답하는 화면이 열립니다.",
            "작품은 여러 개 만들 수 있고, 카드마다 몇 문항에 답했는지 보입니다.",
            "학생은 같은 반 친구들이 공개한 작품을 읽을 수 있습니다.",
            "규칙에 어긋나는 친구 작품은 작품을 열어 [신고]할 수 있습니다. 신고한 작품은 더 이상 보이지 않습니다.",
        ),
        mock = { MockHome() },
    ),
    TutorialPage(
        title = "질문에 답하기",
        highlight = "질문에 답하지 않아도 다음 단계로 넘어갈 수 있어요.\n비워 둔 질문은 언제든지 돌아와서 작성할 수 있습니다.",
        points = listOf(
            "질문은 7단계로 나뉘어 있습니다. 위쪽 단계 버튼을 누르면 원하는 단계로 바로 이동합니다.",
            "쓴 내용은 자동으로 저장됩니다.",
            "생각이 잘 나지 않는 질문은 비워 두고, 떠오를 때 돌아와서 채워주세요.",
        ),
        mock = { MockEditor() },
    ),
    TutorialPage(
        title = "제출하고 공개 여부 정하기 (학생)",
        highlight = "모든 질문에 답하지 않아도 제출할 수 있고, 제출한 뒤에도 계속 수정할 수 있습니다.",
        points = listOf(
            "작품 화면 오른쪽 위 [제출]을 누르면 공개 또는 비공개 여부를 정할 수 있습니다.",
            "공개: 같은 반 친구들과 선생님이 읽을 수 있습니다.",
            "비공개: 나만 볼 수 있습니다. 선생님도 볼 수 없습니다.",
            "공개 여부는 제출한 뒤에도 작품 화면 위쪽에서 언제든지 바꿀 수 있습니다.",
        ),
        mock = { MockSubmit() },
    ),
    TutorialPage(
        title = "PDF로 정리해서 공유하기",
        points = listOf(
            "작품 화면 오른쪽 위 [공유]를 누르면 답한 내용을 PDF 파일로 정리합니다.",
            "PDF 파일은 휴대폰의 '다운로드 > 나도작가' 폴더에 저장됩니다.",
            "저장한 PDF는 카카오톡이나 Gmail로 바로 전송할 수 있습니다.",
        ),
        mock = { MockShare() },
    ),
    TutorialPage(
        title = "선생님 화면",
        points = listOf(
            "선생님은 우리 학교 학생들이 공개로 제출한 작품을 학년, 반별로 모아 읽을 수 있습니다.",
            "학생이 비공개로 둔 작품은 선생님에게도 보이지 않습니다.",
            "학생이 신고한 작품에는 '신고' 표시가 붙습니다. 내용을 확인한 뒤 [신고 해제] 또는 [작품 삭제]를 누르세요.",
            "선생님도 [내 작품] 탭에서 작품을 쓸 수 있습니다. 제출할 때 공유할 반을 여러 개 고르면 그 반 학생들이 읽을 수 있습니다.",
        ),
        mock = { MockTeacher() },
    ),
    TutorialPage(
        title = "이제 시작해 볼까요?",
        points = listOf(
            "이 안내는 언제든 다시 볼 수 있습니다.",
            "로그인 화면 아래 [앱 사용 안내 보기], 또는 [내 정보] > [앱 사용 안내 다시 보기]를 누르세요.",
        ),
        highlight = "완벽하게 쓰지 않아도 괜찮아요. 떠오르는 것부터 적어 보세요!",
    ),
)

/** 앱 사용 안내 (처음 실행할 때 자동으로, 이후에는 메뉴에서 다시 볼 수 있다) */
@Composable
fun TutorialScreen(onFinish: () -> Unit) {
    val pagerState = rememberPagerState { pages.size }
    val scope = rememberCoroutineScope()
    val page = pagerState.currentPage
    val last = page == pages.lastIndex

    BackHandler {
        if (page > 0) scope.launch { pagerState.animateScrollToPage(page - 1) } else onFinish()
    }

    Column(Modifier.fillMaxSize().background(Palette.Page)) {
        AppTopBar("앱 사용 안내", subtitle = "${page + 1} / ${pages.size}") {
            if (!last) TopBarTextButton("건너뛰기", onFinish)
        }
        HorizontalPager(state = pagerState, modifier = Modifier.weight(1f)) { i ->
            PageContent(pages[i])
        }
        Column(
            Modifier
                .fillMaxWidth()
                .background(Palette.White)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            // 쪽 표시 점
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                pages.indices.forEach { i ->
                    Box(
                        Modifier
                            .padding(horizontal = 3.dp)
                            .size(if (i == page) 18.dp else 7.dp, 7.dp)
                            .background(if (i == page) Palette.Blue else Palette.BlueLine, SquareShape)
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (page > 0) {
                    SecondaryButton("이전", { scope.launch { pagerState.animateScrollToPage(page - 1) } }, Modifier.weight(1f))
                }
                PrimaryButton(
                    if (last) "시작하기" else "다음",
                    onClick = { if (last) onFinish() else scope.launch { pagerState.animateScrollToPage(page + 1) } },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun PageContent(p: TutorialPage) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 20.dp),
    ) {
        Text(p.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Palette.Text)
        Spacer(Modifier.height(16.dp))
        if (p.mock != null) {
            MockFrame { p.mock.invoke() }
            Spacer(Modifier.height(16.dp))
        }
        if (p.highlight != null) {
            // 꼭 알아야 할 내용: 파란 상자로 크게
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(Palette.Blue, SquareShape)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                Text("꼭 기억하세요", color = Palette.White.copy(alpha = 0.85f), style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.height(4.dp))
                Text(p.highlight, color = Palette.White, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(16.dp))
        }
        p.points.forEach { line ->
            Row(Modifier.padding(bottom = 10.dp)) {
                Box(
                    Modifier
                        .padding(top = 8.dp)
                        .size(6.dp)
                        .background(Palette.Blue, SquareShape)
                )
                Spacer(Modifier.width(10.dp))
                Text(line, style = MaterialTheme.typography.bodyMedium, color = Palette.Text)
            }
        }
    }
}

// ======================= 화면 그림 (실제 화면을 단순하게 그린 것) =======================

/** 휴대폰 화면 모양의 테두리 */
@Composable
private fun MockFrame(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Palette.Page, SquareShape)
            .border(2.dp, Palette.BlueLine, SquareShape)
            .padding(2.dp),
        content = content,
    )
}

@Composable
private fun MiniText(
    text: String,
    color: Color = Palette.Text,
    size: Int = 11,
    bold: Boolean = false,
    modifier: Modifier = Modifier,
    center: Boolean = false,
) {
    Text(
        text,
        color = color,
        fontSize = size.sp,
        lineHeight = (size + 4).sp,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        textAlign = if (center) TextAlign.Center else null,
        modifier = modifier,
    )
}

@Composable
private fun MiniTopBar(title: String, subtitle: String? = null, actions: List<String> = emptyList(), back: Boolean = false) {
    Row(
        Modifier.fillMaxWidth().background(Palette.Blue).padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (back) MiniText("←  ", Palette.White, 12, bold = true)
        Column(Modifier.weight(1f)) {
            MiniText(title, Palette.White, 12, bold = true)
            if (subtitle != null) MiniText(subtitle, Palette.White.copy(alpha = 0.85f), 9)
        }
        actions.forEach { MiniText("  $it", Palette.White, 10, bold = true) }
    }
}

@Composable
private fun MiniButton(text: String, filled: Boolean, modifier: Modifier = Modifier) {
    Box(
        modifier
            .background(if (filled) Palette.Blue else Palette.White, SquareShape)
            .border(1.dp, Palette.Blue, SquareShape)
            .padding(vertical = 7.dp, horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        MiniText(text, if (filled) Palette.White else Palette.Blue, 10, bold = true, center = true)
    }
}

@Composable
private fun MiniTag(text: String, filled: Boolean) {
    Box(
        Modifier
            .background(if (filled) Palette.Blue else Palette.White, SquareShape)
            .border(1.dp, Palette.Blue, SquareShape)
            .padding(horizontal = 5.dp, vertical = 1.dp)
    ) {
        MiniText(text, if (filled) Palette.White else Palette.Blue, 8, bold = true)
    }
}

@Composable
private fun MiniCard(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Palette.White, SquareShape)
            .border(1.dp, Palette.BlueLine, SquareShape)
            .padding(8.dp),
        content = content,
    )
}

@Composable
private fun MiniProgress(fraction: Float, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f).height(4.dp).background(Palette.BlueLight)) {
            Box(Modifier.fillMaxWidth(fraction).height(4.dp).background(Palette.Blue))
        }
        MiniText("  $label", Palette.TextSub, 8)
    }
}

/** 빈 입력칸 */
@Composable
private fun MiniField(label: String? = null, text: String? = null, height: Int = 22) {
    Column {
        if (label != null) MiniText(label, Palette.Text, 9, bold = true, modifier = Modifier.padding(bottom = 3.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(height.dp)
                .background(Palette.White, SquareShape)
                .border(1.dp, Palette.BlueLine, SquareShape)
                .padding(horizontal = 6.dp, vertical = 4.dp)
        ) {
            if (text != null) MiniText(text, Palette.Text, 9)
        }
    }
}

/** 그림 위에 붙이는 설명 표시 (빨간 테두리 + 번호) */
@Composable
private fun Callout(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier
            .background(Color(0xFFFFF4E5), SquareShape)
            .border(1.dp, Color(0xFFE08A00), SquareShape)
            .padding(horizontal = 6.dp, vertical = 3.dp)
    ) {
        MiniText(text, Color(0xFF8A5300), 9, bold = true)
    }
}

@Composable
private fun RowScope.IntroTile(title: String, desc: String) {
    Column(
        Modifier
            .weight(1f)
            .background(Palette.White, SquareShape)
            .border(1.dp, Palette.BlueLine, SquareShape)
            .padding(10.dp),
    ) {
        MiniText(title, Palette.Blue, 13, bold = true)
        Spacer(Modifier.height(2.dp))
        MiniText(desc, Palette.TextSub, 10)
    }
}

@Composable
private fun MockIntro() {
    Column(Modifier.padding(12.dp)) {
        Box(Modifier.background(Palette.Blue, SquareShape).padding(horizontal = 10.dp, vertical = 5.dp)) {
            MiniText("나도작가", Palette.White, 16, bold = true)
        }
        Spacer(Modifier.height(4.dp))
        MiniText("소설 창작 준비단계", Palette.Blue, 12, bold = true)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            IntroTile("등장인물", "성격, 욕망, 약점, 과거")
            IntroTile("전개", "사건을 이어 가는 방법")
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            IntroTile("사건", "중요한 사건과 갈등")
            IntroTile("배경", "시대와 장소, 시점")
        }
    }
}

@Composable
private fun MockSignup() {
    MiniTopBar("회원가입", back = true)
    Column(Modifier.background(Palette.White).padding(10.dp)) {
        MiniText("가입 분류를 고르세요", Palette.TextSub, 9)
        Spacer(Modifier.height(5.dp))
        Row(Modifier.fillMaxWidth().border(1.dp, Palette.Blue, SquareShape)) {
            listOf("일반인", "학생", "교사").forEachIndexed { i, t ->
                Box(
                    Modifier.weight(1f).background(if (i == 1) Palette.Blue else Palette.White).padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) { MiniText(t, if (i == 1) Palette.White else Palette.Blue, 11, bold = true) }
            }
        }
        Spacer(Modifier.height(8.dp))
        MiniField(text = "학교 검색: 가락중학교")
        Spacer(Modifier.height(5.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Box(Modifier.weight(1f)) { MiniField(text = "1학년") }
            Box(Modifier.weight(1f)) { MiniField(text = "3반") }
            Box(Modifier.weight(1f)) { MiniField(text = "2조") }
        }
        Spacer(Modifier.height(6.dp))
        Callout("한 번만 누르면 분류가 정해져요")
    }
}

@Composable
private fun MockHome() {
    MiniTopBar(APP_TITLE, "가락중학교  1학년 3반 2조 홍길동", listOf("내 정보"))
    Row(Modifier.fillMaxWidth().background(Palette.White)) {
        listOf("내 작품", "1학년 3반 작품").forEachIndexed { i, t ->
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                MiniText(t, if (i == 0) Palette.Blue else Palette.TextSub, 10, bold = i == 0, modifier = Modifier.padding(vertical = 6.dp))
                Box(Modifier.fillMaxWidth().height(2.dp).background(if (i == 0) Palette.Blue else Color.Transparent))
            }
        }
    }
    HorizontalDivider(color = Palette.BlueLine)
    Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        MiniCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                MiniText("바다를 건너는 아이", Palette.Text, 11, bold = true, modifier = Modifier.weight(1f))
                MiniTag("작성 중", false)
            }
            Spacer(Modifier.height(5.dp))
            MiniProgress(0.4f, "7 / 18 문항")
        }
        MiniCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                MiniText("시간을 멈춘 교실", Palette.Text, 11, bold = true, modifier = Modifier.weight(1f))
                MiniTag("제출 · 공개", true)
            }
            Spacer(Modifier.height(5.dp))
            MiniProgress(1f, "18 / 18 문항")
        }
    }
    Column(Modifier.fillMaxWidth().background(Palette.White).padding(8.dp)) {
        MiniButton("새 작품 만들기", true, Modifier.fillMaxWidth())
    }
}

@Composable
private fun MockEditor() {
    MiniTopBar("바다를 건너는 아이", "작성 중  |  저장됨", listOf("공유", "제출"), back = true)
    Row(
        Modifier.fillMaxWidth().background(Palette.White).padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        listOf("1. 주제와 장르" to "2 / 2", "2. 시점과 배경" to "0 / 2", "3. 등장인물" to "1 / 3").forEachIndexed { i, (t, n) ->
            val on = i == 1
            Column(
                Modifier
                    .background(if (on) Palette.Blue else Palette.White, SquareShape)
                    .border(1.dp, if (on) Palette.Blue else Palette.BlueLine, SquareShape)
                    .padding(horizontal = 6.dp, vertical = 3.dp)
            ) {
                MiniText(t, if (on) Palette.White else Palette.Text, 9, bold = true)
                MiniText(n, if (on) Palette.White.copy(alpha = 0.85f) else Palette.TextHint, 8)
            }
        }
    }
    HorizontalDivider(color = Palette.BlueLine)
    Box(Modifier.fillMaxWidth().background(Palette.BlueLight).padding(horizontal = 8.dp, vertical = 5.dp)) {
        MiniText("모든 질문에 답하지 않아도 제출할 수 있습니다!", Palette.BlueDark, 9, bold = true)
    }
    Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        MiniCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(16.dp).background(Palette.Blue, SquareShape), contentAlignment = Alignment.Center) {
                    MiniText("3", Palette.White, 9, bold = true)
                }
                MiniText("  소설의 시점은?", Palette.Text, 10, bold = true)
            }
            Spacer(Modifier.height(5.dp))
            MiniField(text = null, height = 16)
            Spacer(Modifier.height(3.dp))
            Callout("비워 두고 넘어가도 괜찮아요")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            MiniButton("이전 단계", false, Modifier.weight(1f))
            MiniButton("다음 단계", true, Modifier.weight(1f))
        }
    }
}

@Composable
private fun MockSubmit() {
    Column(Modifier.padding(10.dp)) {
        Column(
            Modifier
                .fillMaxWidth()
                .background(Palette.White, SquareShape)
                .border(1.dp, Palette.BlueLine, SquareShape)
                .padding(10.dp),
        ) {
            MiniText("제출할까요?", Palette.Text, 12, bold = true)
            Spacer(Modifier.height(4.dp))
            MiniText("이 작품을 공개할까요?", Palette.Text, 9, bold = true)
            Spacer(Modifier.height(6.dp))
            MiniChoice("공개 - 같은 반 친구들과 선생님이 읽을 수 있어요", true)
            Spacer(Modifier.height(4.dp))
            MiniChoice("비공개 - 나만 볼 수 있어요 (선생님도 볼 수 없음)", false)
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                MiniText("취소     ", Palette.TextSub, 10, bold = true)
                MiniText("제출", Palette.Blue, 10, bold = true)
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(
            Modifier.fillMaxWidth().background(Palette.BlueLight).padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MiniText("공개  같은 반 친구들과 선생님이 볼 수 있습니다.", Palette.BlueDark, 9, bold = true, modifier = Modifier.weight(1f))
            MiniButton("비공개로 바꾸기", false)
        }
        Spacer(Modifier.height(4.dp))
        Callout("제출한 뒤에도 공개 여부를 바꿀 수 있어요")
    }
}

@Composable
private fun MiniChoice(text: String, selected: Boolean) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (selected) Palette.BlueLight else Palette.White, SquareShape)
            .border(1.dp, if (selected) Palette.Blue else Palette.BlueLine, SquareShape)
            .padding(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(10.dp)
                .border(1.5.dp, Palette.Blue, SquareShape)
                .padding(2.dp)
                .background(if (selected) Palette.Blue else Palette.White)
        )
        MiniText("  $text", if (selected) Palette.BlueDark else Palette.Text, 9, bold = selected)
    }
}

@Composable
private fun MockShare() {
    Column(Modifier.padding(10.dp)) {
        Column(
            Modifier
                .fillMaxWidth()
                .background(Palette.White, SquareShape)
                .border(1.dp, Palette.BlueLine, SquareShape)
                .padding(10.dp),
        ) {
            MiniText("PDF 파일 만들기", Palette.Text, 12, bold = true)
            Spacer(Modifier.height(4.dp))
            MiniText("이 작품을 PDF 파일로 정리해서 내 휴대폰 폴더에 저장해도 될까요?", Palette.Text, 9)
            Spacer(Modifier.height(3.dp))
            MiniText("저장 위치: 다운로드 > 나도작가", Palette.TextSub, 9)
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                MiniText("취소     ", Palette.TextSub, 10, bold = true)
                MiniText("저장하기", Palette.Blue, 10, bold = true)
            }
        }
        Spacer(Modifier.height(6.dp))
        MiniText("저장한 뒤", Palette.TextSub, 9, center = true, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(6.dp))
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            MiniButton("카카오톡으로 보내기", true, Modifier.fillMaxWidth())
            MiniButton("Gmail로 보내기", true, Modifier.fillMaxWidth())
            MiniButton("다른 앱으로 보내기", false, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun MockTeacher() {
    MiniTopBar(APP_TITLE, "가락중학교  김선생 선생님", listOf("내 정보"))
    Row(
        Modifier.fillMaxWidth().background(Palette.White).padding(8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.weight(1f)) { MiniField(text = "1학년  ▾") }
        Box(Modifier.weight(1f)) { MiniField(text = "3반  ▾") }
    }
    HorizontalDivider(color = Palette.BlueLine)
    Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        MiniText("공개 제출 작품 2편 (학생이 비공개로 둔 작품은 보이지 않습니다)", Palette.TextSub, 8)
        MiniCard {
            MiniText("시간을 멈춘 교실", Palette.Text, 11, bold = true)
            MiniText("1학년 3반 2조 홍길동", Palette.TextSub, 9)
        }
        MiniCard {
            MiniText("별을 줍는 소녀", Palette.Text, 11, bold = true)
            MiniText("1학년 3반 4조 김하늘", Palette.TextSub, 9)
        }
    }
}
