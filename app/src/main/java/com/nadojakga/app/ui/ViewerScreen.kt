package com.nadojakga.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nadojakga.app.data.Profile
import com.nadojakga.app.data.Question
import com.nadojakga.app.data.QuestionBook
import com.nadojakga.app.data.Report
import com.nadojakga.app.data.Repository
import com.nadojakga.app.data.Work
import kotlinx.coroutines.launch

/** 제출된 작품 읽기 화면 (읽기 전용) */
@Composable
fun ViewerScreen(
    profile: Profile,
    workId: String,
    onClose: () -> Unit,
    /** 화면 미리보기용: 주어지면 서버에서 불러오지 않고 이 내용을 쓴다 */
    previewWork: Work? = null,
) {
    var work by remember { mutableStateOf<Work?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    var showReport by remember { mutableStateOf(false) }
    var reportDone by remember { mutableStateOf(false) }
    // 교사: 이 작품에 들어온 신고
    var reports by remember { mutableStateOf<List<Report>>(emptyList()) }
    var reportBusy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(workId) {
        try {
            work = previewWork ?: Repository.getWork(workId) ?: run { error = "작품을 찾을 수 없습니다."; null }
        } catch (e: Exception) {
            error = Repository.friendlyError(e)
        }
    }
    LaunchedEffect(workId, profile.isTeacher) {
        if (profile.isTeacher && previewWork == null) {
            reports = runCatching { Repository.reportsForWork(profile.schoolCode, workId) }.getOrDefault(emptyList())
        }
    }

    val w = work
    // 본인 작품, 또는 교사가 학생 작품을 지울 수 있다 (다른 교사의 작품은 지울 수 없다)
    val canDelete = w != null && (w.uid == profile.uid || (profile.isTeacher && !w.isTeacherWork))
    // 학생은 같은 반 친구의 작품을 신고할 수 있다 (선생님 작품은 신고/숨기기 없음)
    val canReport = w != null && !profile.isTeacher && !profile.isGeneral && w.uid != profile.uid && !w.isTeacherWork

    Column(Modifier.fillMaxSize().background(Palette.Page)) {
        AppTopBar(
            w?.title?.ifBlank { "제목 없음" } ?: "작품 읽기",
            subtitle = w?.authorLabel,
            onBack = onClose,
        ) {
            if (canReport) TopBarTextButton("신고") { showReport = true }
            if (canDelete) TopBarTextButton("삭제") { confirmDelete = true }
        }
        when {
            error != null -> CenterMessage(error!!)
            w == null -> LoadingBox()
            else -> LazyColumn(
                Modifier.weight(1f).navigationBarsPadding(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (profile.isTeacher && reports.isNotEmpty()) {
                    item(key = "reports") {
                        TeacherReportPanel(
                            reports = reports,
                            busy = reportBusy,
                            onClear = {
                                reportBusy = true
                                scope.launch {
                                    try {
                                        Repository.clearReports(profile.schoolCode, workId)
                                        reports = emptyList()
                                    } catch (e: Exception) {
                                        error = Repository.friendlyError(e)
                                    } finally {
                                        reportBusy = false
                                    }
                                }
                            },
                            onDelete = { confirmDelete = true },
                        )
                    }
                }
                item {
                    BoxCard {
                        Text(w.title.ifBlank { "제목 없음" }, style = MaterialTheme.typography.titleLarge)
                        Text(
                            w.authorLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Palette.Blue,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                        Spacer(Modifier.height(10.dp))
                        ProgressLine(w.answeredCount, QuestionBook.totalCount)
                        Text(
                            if (w.isSubmitted) "제출 ${formatDate(w.submittedAt)}  |  수정 ${formatDate(w.updatedAt)}"
                            else "작성 중  |  수정 ${formatDate(w.updatedAt)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Palette.TextHint,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                }
                QuestionBook.sections.forEachIndexed { si, section ->
                    item(key = "s$si") {
                        SectionLabel("${si + 1}단계. ${section.title}", Modifier.padding(top = 12.dp))
                    }
                    section.questions.forEach { q ->
                        item(key = q.id) { AnswerCard(q, w.answers) }
                    }
                }
            }
        }
    }

    if (confirmDelete) {
        ConfirmDialog(
            title = "작품 삭제",
            message = "이 작품을 삭제하면 되돌릴 수 없습니다. 삭제할까요?",
            confirmText = "삭제",
            danger = true,
            onConfirm = {
                confirmDelete = false
                scope.launch {
                    try {
                        Repository.deleteWork(workId)
                        // 교사가 지운 작품의 신고 기록도 정리한다
                        if (profile.isTeacher) runCatching { Repository.clearReports(profile.schoolCode, workId) }
                        onClose()
                    } catch (e: Exception) {
                        error = Repository.friendlyError(e)
                    }
                }
            },
            onDismiss = { confirmDelete = false },
        )
    }

    if (showReport && w != null) {
        ReportDialog(
            profile = profile,
            work = w,
            onDone = { showReport = false; reportDone = true },
            onDismiss = { showReport = false },
        )
    }

    if (reportDone) {
        AlertDialog(
            onDismissRequest = { reportDone = false; onClose() },
            shape = SquareShape,
            containerColor = Palette.White,
            title = { Text("신고했습니다", style = MaterialTheme.typography.titleMedium) },
            text = {
                Text(
                    "선생님이 내용을 확인합니다. 이 작품은 이제 내 목록에 보이지 않습니다.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                TextButton(onClick = { reportDone = false; onClose() }) {
                    Text("확인", color = Palette.Blue, fontWeight = FontWeight.Bold)
                }
            },
        )
    }
}

@Composable
private fun AnswerCard(q: Question, answers: Map<String, String>) {
    BoxCard {
        Row(verticalAlignment = Alignment.Top) {
            Box(Modifier.size(26.dp).background(Palette.Blue, SquareShape), contentAlignment = Alignment.Center) {
                Text("${q.number}", color = Palette.White, style = MaterialTheme.typography.labelMedium)
            }
            Spacer(Modifier.width(10.dp))
            Text(q.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f).padding(top = 2.dp))
        }
        Spacer(Modifier.height(10.dp))
        when {
            q.choices.isNotEmpty() -> {
                AnswerLine("선택", q.pickedText(answers[q.choiceKey]))
                if (q.choiceDetailLabel != null) AnswerLine(q.choiceDetailLabel, answers[q.detailKey])
            }
            q.fields.isEmpty() -> AnswerText(answers[q.id])
            q.fields.all { !it.multiline } -> {
                // 이름, 나이 같은 짧은 항목은 표처럼 보여 준다
                q.fields.forEachIndexed { i, f ->
                    if (i > 0) HorizontalDivider(color = Palette.BlueLight)
                    Row(Modifier.padding(vertical = 6.dp)) {
                        Text(
                            f.label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Palette.TextSub,
                            modifier = Modifier.width(110.dp),
                        )
                        AnswerText(answers[f.key], Modifier.weight(1f))
                    }
                }
            }
            else -> q.fields.forEach { f -> AnswerLine(f.label, answers[f.key]) }
        }
    }
}

@Composable
private fun AnswerLine(label: String, value: String?) {
    Column(Modifier.padding(vertical = 6.dp)) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = Palette.Blue, fontWeight = FontWeight.SemiBold)
        AnswerText(value, Modifier.padding(top = 2.dp))
    }
}

@Composable
private fun AnswerText(value: String?, modifier: Modifier = Modifier) {
    if (value.isNullOrBlank()) {
        Text("(작성하지 않음)", style = MaterialTheme.typography.bodyMedium, color = Palette.TextHint, modifier = modifier)
    } else {
        Text(value, style = MaterialTheme.typography.bodyMedium, color = Palette.Text, modifier = modifier)
    }
}
