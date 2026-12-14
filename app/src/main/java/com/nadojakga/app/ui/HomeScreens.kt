package com.nadojakga.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nadojakga.app.data.Profile
import com.nadojakga.app.data.QuestionBook
import com.nadojakga.app.data.Repository
import com.nadojakga.app.data.ShareTarget
import com.nadojakga.app.data.Visibility
import com.nadojakga.app.data.Work
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

/** 흰 바탕 탭. 선택된 탭은 파란 글씨 + 파란 밑줄 */
@Composable
fun TabBar(titles: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().background(Palette.White)) {
        titles.forEachIndexed { i, t ->
            val on = i == selected
            Column(
                Modifier.weight(1f).clickable { onSelect(i) },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    t,
                    modifier = Modifier.padding(vertical = 14.dp),
                    color = if (on) Palette.Blue else Palette.TextSub,
                    fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
                    style = MaterialTheme.typography.labelLarge,
                )
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(if (on) Palette.Blue else Palette.White)
                )
            }
        }
    }
    HorizontalDivider(color = Palette.BlueLine)
}

/** 작품 목록에 들어가는 한 칸 */
@Composable
fun WorkCard(work: Work, showAuthor: Boolean, general: Boolean = false, reportCount: Int = 0, onClick: () -> Unit) {
    BoxCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                work.title.ifBlank { "제목 없음" },
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.padding(start = 8.dp))
            if (reportCount > 0) {
                ReportTag(reportCount)
                Spacer(Modifier.padding(start = 4.dp))
            }
            when {
                general -> Tag("나만 보기", filled = false)
                !work.isSubmitted -> Tag("작성 중", filled = false)
                work.visibility == Visibility.PRIVATE -> Tag("제출 · 비공개", filled = false)
                else -> Tag("제출 · 공개", filled = true)
            }
        }
        if (showAuthor) {
            Text(
                work.authorLabel,
                style = MaterialTheme.typography.bodySmall,
                color = Palette.Blue,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        if (work.isTeacherWork && work.isSubmitted && work.isPublic && work.targets.isNotEmpty()) {
            Text(
                "공유한 반: ${ShareTarget.summary(work.targets)}",
                style = MaterialTheme.typography.bodySmall,
                color = Palette.TextSub,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        Spacer(Modifier.height(10.dp))
        ProgressLine(work.answeredCount, QuestionBook.totalCount)
        Text(
            if (work.isSubmitted && !general) "제출 ${formatDate(work.submittedAt)}  |  수정 ${formatDate(work.updatedAt)}"
            else "최근 수정 ${formatDate(work.updatedAt)}",
            style = MaterialTheme.typography.bodySmall,
            color = Palette.TextHint,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}

@Composable
private fun WorkList(
    result: Result<List<Work>>?,
    emptyText: String,
    showAuthor: Boolean,
    modifier: Modifier = Modifier,
    header: (@Composable () -> Unit)? = null,
    groupHeader: ((Work) -> String)? = null,
    general: Boolean = false,
    reportCounts: Map<String, Int> = emptyMap(),
    onClick: (Work) -> Unit,
) {
    when {
        result == null -> LoadingBox(modifier)
        result.isFailure -> CenterMessage(
            "목록을 불러오지 못했습니다.\n" + Repository.friendlyError(result.exceptionOrNull()!!),
            modifier,
        )
        else -> {
            val list = result.getOrThrow()
            LazyColumn(
                modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (header != null) item { header() }
                if (list.isEmpty()) {
                    item {
                        Text(
                            emptyText,
                            color = Palette.TextSub,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        )
                    }
                }
                var lastGroup: String? = null
                list.forEach { w ->
                    val g = groupHeader?.invoke(w)
                    if (g != null && g != lastGroup) {
                        lastGroup = g
                        item(key = "h_$g") {
                            SectionLabel(g, Modifier.padding(top = 8.dp))
                        }
                    }
                    item(key = w.id) { WorkCard(w, showAuthor, general, reportCounts[w.id] ?: 0) { onClick(w) } }
                }
            }
        }
    }
}

// ======================= 학생 홈 =======================

@Composable
fun StudentHome(
    profile: Profile,
    onOpenEditor: (String) -> Unit,
    onOpenViewer: (String) -> Unit,
    onMyInfo: () -> Unit,
    /** 화면 미리보기용 목록 (주어지면 서버 대신 사용) */
    previewMine: List<Work>? = null,
    previewClass: List<Work>? = null,
    initialTab: Int = 0,
) {
    var tab by rememberSaveable { mutableStateOf(initialTab) }
    var showNew by remember { mutableStateOf(false) }

    val mine by remember(profile.uid) {
        previewMine?.let { flowOf(Result.success(it)) } ?: Repository.myWorks(profile.uid)
    }.collectAsState(initial = null)
    val general = profile.isGeneral
    // 같은 반 친구들의 공개 작품 + 선생님이 우리 반에 공유한 작품
    val classmates by remember(profile.schoolCode, profile.grade, profile.classNum) {
        if (general) flowOf(Result.success(emptyList()))
        else previewClass?.let { flowOf(Result.success(it)) }
            ?: combine(
                Repository.classWorks(profile.schoolCode, profile.grade, profile.classNum),
                Repository.teacherWorksForClass(profile.schoolCode, profile.grade, profile.classNum),
            ) { students, teachers ->
                if (students.isFailure) students
                else Result.success(students.getOrThrow() + teachers.getOrDefault(emptyList()))
            }
    }.collectAsState(initial = null)

    // 내가 신고하거나 숨긴 작품 (신고한 작품, '이 친구의 다른 작품도 보지 않기'를 고른 친구의 작품)
    val myReports by remember(profile.uid) {
        if (general || previewClass != null) flowOf(Result.success(emptyList()))
        else Repository.myReports(profile.uid)
    }.collectAsState(initial = null)
    val hiddenWorkIds = myReports?.getOrNull()?.map { it.workId }?.toSet() ?: emptySet()
    val blockedAuthors = myReports?.getOrNull()?.filter { it.blockAuthor }?.map { it.authorUid }?.toSet() ?: emptySet()
    var confirmUnhide by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    // 공개 설정이 생기기 전에 제출한 작품은 그때 기준(제출 = 공개)대로 "공개"로 한 번 기록한다.
    LaunchedEffect(mine) {
        if (general || previewMine != null) return@LaunchedEffect
        mine?.getOrNull()
            ?.filter { it.isSubmitted && it.visibility.isBlank() }
            ?.forEach { runCatching { Repository.setVisibility(profile, it.id, Visibility.PUBLIC) } }
    }

    Column(Modifier.fillMaxSize().background(Palette.Page)) {
        AppTopBar(APP_TITLE, subtitle = profile.headline) {
            TopBarTextButton("내 정보", onMyInfo)
        }
        if (!general) {
            TabBar(listOf("내 작품", "${profile.grade}학년 ${profile.classNum}반 작품"), tab) { tab = it }
        } else {
            Text(
                "일반 회원은 작성한 내용을 나만 볼 수 있습니다. 작품을 열어 [공유]로 PDF 파일을 만들어 보낼 수 있습니다.",
                style = MaterialTheme.typography.bodySmall,
                color = Palette.TextSub,
                modifier = Modifier.fillMaxWidth().background(Palette.White).padding(horizontal = 16.dp, vertical = 10.dp),
            )
            HorizontalDivider(color = Palette.BlueLine)
        }

        if (tab == 0 || general) {
            WorkList(
                result = mine?.map { l -> l.sortedByDescending { it.updatedAt?.time ?: Long.MAX_VALUE } },
                emptyText = "아직 작품이 없습니다.\n아래 '새 작품 만들기' 를 눌러 시작해 보세요.",
                showAuthor = false,
                modifier = Modifier.weight(1f),
                general = general,
                onClick = { onOpenEditor(it.id) },
            )
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(Palette.White)
                    .border(1.dp, Palette.BlueLine)
                    .navigationBarsPadding()
                    .padding(16.dp)
            ) {
                PrimaryButton("새 작품 만들기", onClick = { showNew = true }, modifier = Modifier.fillMaxWidth())
            }
        } else {
            val all = classmates?.getOrNull()
            val hiddenCount = all?.count { it.id in hiddenWorkIds || it.uid in blockedAuthors } ?: 0
            WorkList(
                result = classmates?.map { l ->
                    l.filterNot { it.id in hiddenWorkIds || it.uid in blockedAuthors }
                        .sortedWith(compareBy({ if (it.isTeacherWork) 0 else 1 }, { it.group }, { it.authorName }, { it.title }))
                },
                emptyText = "아직 제출된 작품이 없습니다.",
                showAuthor = true,
                modifier = Modifier.weight(1f).navigationBarsPadding(),
                header = {
                    Column {
                        Text(
                            "${profile.schoolName} ${profile.grade}학년 ${profile.classNum}반 친구들이 공개로 제출한 작품을 읽을 수 있습니다. " +
                                "규칙에 어긋나는 작품은 작품을 열어 오른쪽 위 [신고]를 누르세요.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Palette.TextSub,
                        )
                        if (hiddenCount > 0) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "신고하거나 숨긴 작품 ${hiddenCount}편은 보이지 않습니다.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Palette.TextHint,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = { confirmUnhide = true }) {
                                    Text("숨김 풀기", color = Palette.Blue, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                },
                groupHeader = { if (it.isTeacherWork) "선생님 작품" else "${it.group}조" },
                onClick = { onOpenViewer(it.id) },
            )
        }
    }

    if (confirmUnhide) {
        ConfirmDialog(
            title = "숨김 풀기",
            message = "신고하거나 숨긴 작품이 모두 다시 보입니다. 내가 한 신고도 함께 취소됩니다. 계속할까요?",
            confirmText = "숨김 풀기",
            onConfirm = {
                confirmUnhide = false
                scope.launch { runCatching { Repository.withdrawMyReports(profile.uid) } }
            },
            onDismiss = { confirmUnhide = false },
        )
    }

    if (showNew) {
        NewWorkDialog(
            onDismiss = { showNew = false },
            onCreate = { newWorkId ->
                showNew = false
                onOpenEditor(newWorkId)
            },
            profile = profile,
        )
    }
}

/** 새 작품 제목 입력. 만들고 나면 onCreate(새 작품 id) */
@Composable
private fun NewWorkDialog(profile: Profile, onDismiss: () -> Unit, onCreate: (String) -> Unit) {
    var title by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var creating by remember { mutableStateOf(false) } // 두 번 눌러 작품이 두 개 생기지 않도록
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = { if (!creating) onDismiss() },
        shape = SquareShape,
        containerColor = Palette.White,
        title = { Text("새 작품 만들기", style = MaterialTheme.typography.titleMedium) },
        text = {
            Column {
                AppTextField(
                    title, { title = it }, "작품 제목",
                    placeholder = "가제도 괜찮아요", maxLength = Repository.MAX_TITLE_LENGTH,
                )
                Text(
                    "제목은 나중에 바꿀 수 있습니다.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.TextSub,
                    modifier = Modifier.padding(top = 6.dp),
                )
                ErrorText(error)
            }
        },
        confirmButton = {
            TextButton(enabled = !creating, onClick = {
                if (title.isBlank()) {
                    error = "제목을 입력해 주세요."
                    return@TextButton
                }
                creating = true
                error = null
                scope.launch {
                    try {
                        onCreate(Repository.createWork(profile, title))
                    } catch (e: Exception) {
                        error = Repository.friendlyError(e)
                        creating = false
                    }
                }
            }) {
                Text(
                    if (creating) "만드는 중..." else "만들기",
                    color = if (creating) Palette.TextSub else Palette.Blue,
                    fontWeight = FontWeight.Bold,
                )
            }
        },
        dismissButton = {
            TextButton(enabled = !creating, onClick = onDismiss) { Text("취소", color = Palette.TextSub) }
        },
    )
}

// ======================= 교사 홈 =======================

@Composable
fun FilterBox(label: String, value: String, options: List<String>, onSelect: (Int) -> Unit, modifier: Modifier) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        Row(
            Modifier
                .fillMaxWidth()
                .background(Palette.White, SquareShape)
                .border(1.dp, Palette.BlueLine, SquareShape)
                .clickable { open = true }
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = Palette.TextSub)
            Spacer(Modifier.weight(1f))
            Text(value, style = MaterialTheme.typography.labelLarge, color = Palette.Blue)
            Text("  ▾", color = Palette.Blue)
        }
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            shape = SquareShape,
            containerColor = Palette.White,
        ) {
            options.forEachIndexed { i, o ->
                DropdownMenuItem(text = { Text(o) }, onClick = { open = false; onSelect(i) })
            }
        }
    }
}

@Composable
fun TeacherHome(
    profile: Profile,
    onOpenViewer: (String) -> Unit,
    onMyInfo: () -> Unit,
    onOpenEditor: (String) -> Unit = {},
    /** 화면 미리보기용 목록 (주어지면 서버 대신 사용) */
    previewAll: List<Work>? = null,
) {
    var tab by rememberSaveable { mutableStateOf(0) }
    var showNew by remember { mutableStateOf(false) }
    val mine by remember(profile.uid) {
        if (previewAll != null) flowOf(Result.success(emptyList())) else Repository.myWorks(profile.uid)
    }.collectAsState(initial = null)

    // null = 전체
    var grade by rememberSaveable { mutableStateOf<Int?>(null) }
    var classNum by rememberSaveable { mutableStateOf<Int?>(null) }

    val works by remember(profile.schoolCode, grade, classNum) {
        previewAll?.let { flowOf(Result.success(it)) } ?: Repository.allSubmitted(profile.schoolCode, grade, classNum)
    }.collectAsState(initial = null)

    val schoolReports by remember(profile.schoolCode) {
        if (previewAll != null) flowOf(Result.success(emptyList()))
        else Repository.schoolReports(profile.schoolCode)
    }.collectAsState(initial = null)
    val reportCounts = schoolReports?.getOrNull()?.groupingBy { it.workId }?.eachCount() ?: emptyMap()
    var onlyReported by rememberSaveable { mutableStateOf(false) }

    val gradeOptions = listOf("전체") + (1..3).map { "${it}학년" }
    val classOptions = listOf("전체") + (1..15).map { "${it}반" }

    Column(Modifier.fillMaxSize().background(Palette.Page)) {
        AppTopBar(APP_TITLE, subtitle = profile.headline) {
            TopBarTextButton("내 정보", onMyInfo)
        }
        TabBar(listOf("우리 학교 작품", "내 작품"), tab) { tab = it }

        if (tab == 1) {
            WorkList(
                result = mine?.map { l -> l.sortedByDescending { it.updatedAt?.time ?: Long.MAX_VALUE } },
                emptyText = "아직 작품이 없습니다.\n아래 '새 작품 만들기' 를 눌러 시작해 보세요.",
                showAuthor = false,
                modifier = Modifier.weight(1f),
                header = {
                    Text(
                        "선생님도 질문에 답하며 이야기를 구상할 수 있습니다. 제출할 때 공유할 반을 고르면 그 반 학생들이 읽을 수 있습니다.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Palette.TextSub,
                    )
                },
                onClick = { onOpenEditor(it.id) },
            )
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(Palette.White)
                    .border(1.dp, Palette.BlueLine)
                    .navigationBarsPadding()
                    .padding(16.dp)
            ) {
                PrimaryButton("새 작품 만들기", onClick = { showNew = true }, modifier = Modifier.fillMaxWidth())
            }
        } else {
        Row(
            Modifier
                .fillMaxWidth()
                .background(Palette.BlueLight)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterBox("학년", grade?.let { "${it}학년" } ?: "전체", gradeOptions,
                { grade = if (it == 0) null else it }, Modifier.weight(1f))
            FilterBox("반", classNum?.let { "${it}반" } ?: "전체", classOptions,
                { classNum = if (it == 0) null else it }, Modifier.weight(1f))
        }
        HorizontalDivider(color = Palette.BlueLine)

        val reportedInList = works?.getOrNull()?.count { (reportCounts[it.id] ?: 0) > 0 } ?: 0
        val sorted = works?.map { l ->
            l.filter { !onlyReported || (reportCounts[it.id] ?: 0) > 0 }
                .sortedWith(compareBy({ it.grade }, { it.classNum }, { it.group }, { it.authorName }))
        }
        WorkList(
            result = sorted,
            emptyText = if (onlyReported) "신고된 작품이 없습니다." else "제출된 작품이 없습니다.",
            showAuthor = true,
            modifier = Modifier.weight(1f).navigationBarsPadding(),
            reportCounts = reportCounts,
            header = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (reportedInList > 0 || onlyReported) {
                        RedNotice("학생이 신고한 작품이 ${reportedInList}편 있습니다. 작품을 열어 신고 내용을 확인해 주세요.") {
                            SecondaryButton(
                                if (onlyReported) "전체 작품 보기" else "신고된 작품만 보기",
                                { onlyReported = !onlyReported },
                                Modifier.fillMaxWidth(),
                                color = Palette.Red,
                            )
                        }
                    }
                    val n = sorted?.getOrNull()?.size ?: 0
                    Text("공개 제출 작품 ${n}편  (학생이 비공개로 둔 작품은 보이지 않습니다)",
                        style = MaterialTheme.typography.bodySmall, color = Palette.TextSub)
                }
            },
            groupHeader = { if (it.isTeacherWork) "선생님 작품" else "${it.grade}학년 ${it.classNum}반" },
            onClick = { onOpenViewer(it.id) },
        )
        }
    }

    if (showNew) {
        NewWorkDialog(
            onDismiss = { showNew = false },
            onCreate = { newWorkId ->
                showNew = false
                onOpenEditor(newWorkId)
            },
            profile = profile,
        )
    }
}
