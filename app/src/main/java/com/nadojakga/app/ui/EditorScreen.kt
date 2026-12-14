package com.nadojakga.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nadojakga.app.data.Profile
import com.nadojakga.app.data.Question
import com.nadojakga.app.data.QuestionBook
import com.nadojakga.app.data.Repository
import com.nadojakga.app.data.ShareTarget
import com.nadojakga.app.data.Visibility
import com.nadojakga.app.data.Work
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class SaveState { SAVED, DIRTY, SAVING, FAILED }

/** 질문지 작성 화면 */
@Composable
fun EditorScreen(
    profile: Profile,
    workId: String,
    onClose: () -> Unit,
    /** 화면 미리보기용: 주어지면 서버에서 불러오지 않고 이 내용을 쓴다 */
    previewWork: Work? = null,
) {
    var work by remember { mutableStateOf<Work?>(null) }
    var loadError by remember { mutableStateOf<String?>(null) }

    var title by remember { mutableStateOf("") }
    val answers = remember { mutableStateMapOf<String, String>() }
    var submitted by remember { mutableStateOf(false) }
    var sectionIndex by rememberSaveable { mutableIntStateOf(0) }

    var saveState by remember { mutableStateOf(SaveState.SAVED) }
    var saveError by remember { mutableStateOf<String?>(null) }
    var changeVersion by remember { mutableIntStateOf(0) }
    var savedVersion by remember { mutableIntStateOf(0) }

    var confirmSubmit by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var submitting by remember { mutableStateOf(false) }
    var submitDone by remember { mutableStateOf(false) }
    var showShare by remember { mutableStateOf(false) }

    // 공개 설정 (학생이 제출한 작품만 의미가 있다)
    var visibility by remember { mutableStateOf("") }
    var changingVisibility by remember { mutableStateOf(false) }
    val general = profile.isGeneral
    // 교사: 제출할 때 공유할 반을 고른다
    val teacher = profile.isTeacher
    var targets by remember { mutableStateOf<List<String>>(emptyList()) }
    var editShare by remember { mutableStateOf(false) }

    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    LaunchedEffect(workId) {
        try {
            val w = previewWork ?: Repository.getWork(workId)
            if (w == null) {
                loadError = "작품을 찾을 수 없습니다."
            } else {
                work = w
                title = w.title
                answers.clear()
                answers.putAll(w.answers)
                submitted = w.isSubmitted
                visibility = w.visibility
                targets = w.targets
            }
        } catch (e: Exception) {
            loadError = Repository.friendlyError(e)
        }
    }

    /** submitVisibility 가 주어지면 그 공개 설정으로 제출한다 (교사는 submitTargets 반에 공유) */
    suspend fun save(submitVisibility: String? = null, submitTargets: List<String>? = null) {
        val versionAtStart = changeVersion
        saveState = SaveState.SAVING
        try {
            Repository.saveWork(profile, workId, title, answers.toMap(), submitVisibility, submitTargets)
            if (submitVisibility != null) {
                submitted = true
                visibility = submitVisibility
                if (teacher) targets = submitTargets.orEmpty()
            }
            // 저장하는 동안 더 입력했다면 아직 저장되지 않은 상태로 둔다 (자동 저장이 다시 처리)
            savedVersion = maxOf(savedVersion, versionAtStart)
            saveState = if (savedVersion >= changeVersion) SaveState.SAVED else SaveState.DIRTY
            saveError = null
        } catch (e: Exception) {
            saveState = SaveState.FAILED
            saveError = Repository.friendlyError(e)
            throw e
        }
    }

    // 입력이 멈추고 4초 뒤 자동 저장 (무료 사용량 안에서 쓰기 횟수를 아끼기 위해 너무 자주 저장하지 않는다)
    LaunchedEffect(changeVersion) {
        if (changeVersion == 0) return@LaunchedEffect
        delay(4000)
        if (saveState == SaveState.DIRTY) runCatching { save() }
    }

    fun onChange(key: String, value: String) {
        answers[key] = value
        saveState = SaveState.DIRTY
        changeVersion++
    }

    fun close() {
        if (saveState == SaveState.DIRTY && work != null) {
            // 화면을 닫기 전에 남은 내용을 저장 요청한다. (요청은 즉시 기기에 기록된다)
            scope.launch(start = CoroutineStart.UNDISPATCHED) { runCatching { save() } }
        }
        onClose()
    }

    fun changeVisibility(to: String) {
        if (changingVisibility) return
        changingVisibility = true
        scope.launch {
            try {
                Repository.setVisibility(profile, workId, to)
                visibility = to
            } catch (e: Exception) {
                saveState = SaveState.FAILED
                saveError = Repository.friendlyError(e)
            } finally {
                changingVisibility = false
            }
        }
    }

    BackHandler { close() }

    val sections = QuestionBook.sections
    val section = sections[sectionIndex]

    // 단계를 옮기면 맨 위로 올리고, 저장하지 않은 내용이 있으면 바로 저장한다.
    LaunchedEffect(sectionIndex) {
        listState.scrollToItem(0)
        if (saveState == SaveState.DIRTY) runCatching { save() }
    }

    Column(Modifier.fillMaxSize().background(Palette.Page)) {
        val statusText = when (saveState) {
            SaveState.SAVED -> when {
                general -> "나만 보기  |  저장됨"
                submitted -> "제출 완료  |  수정 내용은 자동 저장됩니다"
                else -> "작성 중  |  저장됨"
            }
            SaveState.DIRTY -> "입력 중..."
            SaveState.SAVING -> "저장 중..."
            SaveState.FAILED -> "저장 실패: ${saveError ?: ""}"
        }
        AppTopBar(title.ifBlank { "제목 없음" }, subtitle = statusText, onBack = { close() }) {
            if (work != null) {
                TopBarTextButton("공유") { showShare = true }
                if (!general && !submitted) TopBarTextButton("제출") { confirmSubmit = true }
            }
        }

        when {
            loadError != null -> CenterMessage(loadError!!)
            work == null -> LoadingBox()
            else -> {
                // 단계(섹션) 선택 줄
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(Palette.White)
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    sections.forEachIndexed { i, s ->
                        val on = i == sectionIndex
                        val done = QuestionBook.sectionAnswered(s, answers)
                        Column(
                            Modifier
                                .background(if (on) Palette.Blue else Palette.White, SquareShape)
                                .border(1.dp, if (on) Palette.Blue else Palette.BlueLine, SquareShape)
                                .clickable { sectionIndex = i }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Text(
                                "${i + 1}. ${s.title}",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (on) Palette.White else Palette.Text,
                            )
                            Text(
                                "$done / ${s.questions.size}",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (on) Palette.White.copy(alpha = 0.85f) else Palette.TextHint,
                            )
                        }
                    }
                }
                HorizontalDivider(color = Palette.BlueLine)

                when {
                    // 일반인: 작품은 본인만 본다
                    general -> NoticeBand("작성한 내용은 나만 볼 수 있습니다. 오른쪽 위 [공유]로 PDF 파일을 만들어 카카오톡, Gmail로 보낼 수 있습니다.")
                    // 제출 전에는 항상 보이는 안내 문구
                    !submitted -> NoticeBand("모든 질문에 답하지 않아도 제출할 수 있습니다!")
                    // 교사 제출 후: 공유한 반과 바꾸기 버튼
                    teacher -> TeacherShareBand(
                        isPublic = visibility == Visibility.PUBLIC,
                        targets = targets,
                        busy = changingVisibility,
                        onEdit = { editShare = true },
                    )
                    // 제출 후: 공개 / 비공개 상태와 바꾸기 버튼
                    else -> VisibilityBand(
                        isPublic = visibility != Visibility.PRIVATE,
                        busy = changingVisibility,
                        onToggle = {
                            changeVisibility(if (visibility == Visibility.PRIVATE) Visibility.PUBLIC else Visibility.PRIVATE)
                        },
                    )
                }

                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f).imePadding(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (sectionIndex == 0) {
                        item(key = "title") {
                            BoxCard {
                                SectionLabel("작품 제목")
                                Spacer(Modifier.height(8.dp))
                                AppTextField(
                                    title,
                                    { title = it; saveState = SaveState.DIRTY; changeVersion++ },
                                    "제목",
                                    maxLength = Repository.MAX_TITLE_LENGTH,
                                )
                            }
                        }
                    }
                    item(key = "section_head_$sectionIndex") {
                        Column(Modifier.padding(top = 4.dp)) {
                            Text(
                                "${sectionIndex + 1}단계. ${section.title}",
                                style = MaterialTheme.typography.titleLarge,
                                color = Palette.Text,
                            )
                            Text(
                                section.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Palette.TextSub,
                                modifier = Modifier.padding(top = 4.dp),
                            )
                        }
                    }
                    items(section.questions, key = { it.id }) { q ->
                        QuestionCard(q, answers, ::onChange)
                    }
                    item(key = "nav") {
                        Row(
                            Modifier.fillMaxWidth().padding(top = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (sectionIndex > 0) {
                                SecondaryButton("이전 단계", { sectionIndex-- }, Modifier.weight(1f))
                            }
                            if (sectionIndex < sections.lastIndex) {
                                PrimaryButton("다음 단계", { sectionIndex++ }, Modifier.weight(1f))
                            } else if (general) {
                                PrimaryButton("PDF로 공유하기", { showShare = true }, Modifier.weight(1f))
                            } else if (!submitted) {
                                PrimaryButton("제출하기", { confirmSubmit = true }, Modifier.weight(1f))
                            } else {
                                PrimaryButton("목록으로", { close() }, Modifier.weight(1f))
                            }
                        }
                    }
                    item(key = "delete") {
                        Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(top = 24.dp), contentAlignment = Alignment.Center) {
                            Text(
                                "이 작품 삭제",
                                color = Palette.Red,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.clickable { confirmDelete = true }.padding(8.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    if (confirmSubmit && teacher) {
        TeacherShareDialog(
            submit = true,
            unanswered = QuestionBook.totalCount - QuestionBook.answeredCount(answers),
            initialPublic = true,
            initialTargets = targets,
            busy = submitting,
            onConfirm = { vis, tg ->
                if (title.isBlank()) {
                    confirmSubmit = false
                    sectionIndex = 0
                    saveError = "제목을 입력해 주세요."
                    saveState = SaveState.FAILED
                    return@TeacherShareDialog
                }
                if (submitting) return@TeacherShareDialog
                submitting = true
                scope.launch {
                    try {
                        save(submitVisibility = vis, submitTargets = tg)
                        confirmSubmit = false
                        submitDone = true
                    } catch (_: Exception) {
                        confirmSubmit = false
                    } finally {
                        submitting = false
                    }
                }
            },
            onDismiss = { if (!submitting) confirmSubmit = false },
        )
    }

    if (editShare) {
        TeacherShareDialog(
            submit = false,
            unanswered = 0,
            initialPublic = visibility == Visibility.PUBLIC,
            initialTargets = targets,
            busy = changingVisibility,
            onConfirm = { vis, tg ->
                changingVisibility = true
                scope.launch {
                    try {
                        Repository.setTeacherShare(profile, workId, vis, tg)
                        visibility = vis
                        targets = tg
                        editShare = false
                    } catch (e: Exception) {
                        saveState = SaveState.FAILED
                        saveError = Repository.friendlyError(e)
                        editShare = false
                    } finally {
                        changingVisibility = false
                    }
                }
            },
            onDismiss = { if (!changingVisibility) editShare = false },
        )
    }

    if (confirmSubmit && !teacher) {
        SubmitDialog(
            unanswered = QuestionBook.totalCount - QuestionBook.answeredCount(answers),
            submitting = submitting,
            onSubmit = { chosen ->
                if (title.isBlank()) {
                    confirmSubmit = false
                    sectionIndex = 0
                    saveError = "제목을 입력해 주세요."
                    saveState = SaveState.FAILED
                    return@SubmitDialog
                }
                if (submitting) return@SubmitDialog
                submitting = true
                scope.launch {
                    try {
                        save(submitVisibility = chosen)
                        confirmSubmit = false
                        submitDone = true
                    } catch (_: Exception) {
                        confirmSubmit = false
                    } finally {
                        submitting = false
                    }
                }
            },
            onDismiss = { if (!submitting) confirmSubmit = false },
        )
    }

    if (showShare) {
        ShareDialog(
            title = title,
            author = if (general) null else "${profile.schoolName} ${profile.label}",
            answers = answers.toMap(),
            onDismiss = { showShare = false },
        )
    }

    if (submitDone) {
        ConfirmDialog(
            title = "제출 완료",
            message = when {
                visibility == Visibility.PRIVATE ->
                    "비공개로 제출했습니다. 이 작품은 나만 볼 수 있습니다.\n공개 여부는 이 화면 위쪽에서 언제든 바꿀 수 있습니다."
                teacher ->
                    "${ShareTarget.summary(targets)}에 공유했습니다. 그 반 학생들과 우리 학교 선생님들이 읽을 수 있습니다.\n공유할 반은 이 화면 위쪽에서 언제든 바꿀 수 있습니다."
                else -> "공개로 제출했습니다. 같은 반 친구들과 선생님이 읽을 수 있습니다.\n친구들의 작품도 읽어 보세요."
            },
            confirmText = "목록으로",
            dismissText = "계속 고치기",
            onConfirm = { submitDone = false; onClose() },
            onDismiss = { submitDone = false },
        )
    }

    if (confirmDelete) {
        ConfirmDialog(
            title = "작품 삭제",
            message = "이 작품을 삭제하면 되돌릴 수 없습니다. 삭제할까요?",
            confirmText = "삭제",
            danger = true,
            onConfirm = {
                confirmDelete = false
                saveState = SaveState.SAVED // 삭제 후 자동 저장되지 않도록
                scope.launch(start = CoroutineStart.UNDISPATCHED) {
                    runCatching { Repository.deleteWork(workId) }
                }
                onClose()
            },
            onDismiss = { confirmDelete = false },
        )
    }
}

/** 질문 목록 위의 파란 안내 띠 */
@Composable
private fun NoticeBand(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.SemiBold,
        color = Palette.BlueDark,
        modifier = Modifier
            .fillMaxWidth()
            .background(Palette.BlueLight)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    )
    HorizontalDivider(color = Palette.BlueLine)
}

/** 제출한 작품의 공개 상태 + 바꾸기 버튼 */
@Composable
private fun VisibilityBand(isPublic: Boolean, busy: Boolean, onToggle: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (isPublic) Palette.BlueLight else Palette.White)
            .padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                if (isPublic) "공개" else "비공개",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (isPublic) Palette.BlueDark else Palette.Text,
            )
            Text(
                if (isPublic) "같은 반 친구들과 선생님이 볼 수 있습니다."
                else "나만 볼 수 있습니다. 친구들과 선생님에게 보이지 않습니다.",
                style = MaterialTheme.typography.bodySmall,
                color = Palette.TextSub,
            )
        }
        TextButton(onClick = onToggle, enabled = !busy) {
            Text(
                if (busy) "바꾸는 중..." else if (isPublic) "비공개로 바꾸기" else "공개로 바꾸기",
                color = Palette.Blue,
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
    HorizontalDivider(color = Palette.BlueLine)
}

/** 교사 작품: 제출한 뒤 공유한 반 + 바꾸기 버튼 */
@Composable
private fun TeacherShareBand(isPublic: Boolean, targets: List<String>, busy: Boolean, onEdit: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (isPublic) Palette.BlueLight else Palette.White)
            .padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                if (isPublic) "공유 중" else "비공개",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (isPublic) Palette.BlueDark else Palette.Text,
            )
            Text(
                if (isPublic) "${ShareTarget.summary(targets)} 학생들과 우리 학교 선생님들이 볼 수 있습니다."
                else "나만 볼 수 있습니다.",
                style = MaterialTheme.typography.bodySmall,
                color = Palette.TextSub,
            )
        }
        TextButton(onClick = onEdit, enabled = !busy) {
            Text(if (busy) "바꾸는 중..." else "공유할 반 바꾸기", color = Palette.Blue, style = MaterialTheme.typography.labelLarge)
        }
    }
    HorizontalDivider(color = Palette.BlueLine)
}

/**
 * 교사 작품 제출(또는 공유 바꾸기) 창.
 * '공유'를 고르면 학년별로 반을 여러 개 체크할 수 있다. '비공개'면 나만 본다.
 */
@Composable
private fun TeacherShareDialog(
    submit: Boolean,
    unanswered: Int,
    initialPublic: Boolean,
    initialTargets: List<String>,
    busy: Boolean,
    onConfirm: (String, List<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    var share by remember { mutableStateOf(initialPublic) }
    val picked = remember { mutableStateMapOf<String, Boolean>().apply { initialTargets.forEach { put(it, true) } } }
    var grade by remember {
        mutableIntStateOf(initialTargets.firstOrNull()?.substringBefore('-')?.toIntOrNull() ?: 1)
    }
    var error by remember { mutableStateOf<String?>(null) }
    val chosen = picked.filterValues { it }.keys

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        shape = SquareShape,
        containerColor = Palette.White,
        title = { Text(if (submit) "제출할까요?" else "공유할 반 바꾸기", style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (submit && unanswered > 0) {
                    Text("아직 답하지 않은 문항이 ${unanswered}개 있습니다.", style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(10.dp))
                }
                ChoiceRow("공유 - 고른 반 학생들과 우리 학교 선생님들이 읽을 수 있어요", share) { share = true; error = null }
                Spacer(Modifier.height(6.dp))
                ChoiceRow("비공개 - 나만 볼 수 있어요", !share) { share = false; error = null }

                if (share) {
                    Spacer(Modifier.height(14.dp))
                    Text("공유할 반 (여러 개 고를 수 있어요)", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(8.dp))
                    SegmentedChoice(ShareTarget.GRADES.map { g ->
                        val n = chosen.count { it.startsWith("$g-") }
                        if (n > 0) "${g}학년 ($n)" else "${g}학년"
                    }, grade - 1, { grade = it + 1 })
                    Spacer(Modifier.height(8.dp))
                    ShareTarget.CLASSES.chunked(5).forEach { row ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            row.forEach { c ->
                                val key = ShareTarget.key(grade, c)
                                val on = picked[key] == true
                                Box(
                                    Modifier
                                        .weight(1f)
                                        .background(if (on) Palette.Blue else Palette.White, SquareShape)
                                        .border(1.dp, if (on) Palette.Blue else Palette.BlueLine, SquareShape)
                                        .clickable { picked[key] = !on; error = null }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text("${c}반", style = MaterialTheme.typography.labelMedium,
                                        color = if (on) Palette.White else Palette.Text)
                                }
                            }
                        }
                    }
                    val allOn = ShareTarget.CLASSES.all { picked[ShareTarget.key(grade, it)] == true }
                    TextButton(onClick = {
                        ShareTarget.CLASSES.forEach { picked[ShareTarget.key(grade, it)] = !allOn }
                        error = null
                    }) {
                        Text(if (allOn) "${grade}학년 모두 해제" else "${grade}학년 모든 반 선택", color = Palette.Blue)
                    }
                    Text(
                        if (chosen.isEmpty()) "아직 고른 반이 없습니다." else "고른 반: ${ShareTarget.summary(chosen)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (chosen.isEmpty()) Palette.TextHint else Palette.BlueDark,
                    )
                }
                Text(
                    "제출한 뒤에도 내용을 고칠 수 있고, 공유할 반도 언제든 바꿀 수 있습니다.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.TextSub,
                    modifier = Modifier.padding(top = 8.dp),
                )
                ErrorText(error)
            }
        },
        confirmButton = {
            TextButton(enabled = !busy, onClick = {
                when {
                    !share -> onConfirm(Visibility.PRIVATE, chosen.toList())
                    chosen.isEmpty() -> error = "공유할 반을 1개 이상 골라 주세요."
                    else -> onConfirm(Visibility.PUBLIC, chosen.toList())
                }
            }) {
                Text(
                    if (busy) "저장 중..." else if (submit) "제출" else "저장",
                    color = Palette.Blue, fontWeight = FontWeight.Bold,
                )
            }
        },
        dismissButton = {
            TextButton(enabled = !busy, onClick = onDismiss) { Text("취소", color = Palette.TextSub) }
        },
    )
}

/** 제출 확인: 공개 / 비공개를 반드시 고르게 한다 */
@Composable
private fun SubmitDialog(
    unanswered: Int,
    submitting: Boolean,
    onSubmit: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var chosen by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = SquareShape,
        containerColor = Palette.White,
        title = { Text("제출할까요?", style = MaterialTheme.typography.titleMedium) },
        text = {
            Column {
                if (unanswered > 0) {
                    Text("아직 답하지 않은 문항이 ${unanswered}개 있습니다.", style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(10.dp))
                }
                Text("이 작품을 공개할까요?", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                ChoiceRow("공개 - 같은 반 친구들과 선생님이 읽을 수 있어요", chosen == Visibility.PUBLIC) {
                    chosen = Visibility.PUBLIC; error = null
                }
                Spacer(Modifier.height(6.dp))
                ChoiceRow("비공개 - 나만 볼 수 있어요 (선생님도 볼 수 없음)", chosen == Visibility.PRIVATE) {
                    chosen = Visibility.PRIVATE; error = null
                }
                Text(
                    "제출한 뒤에도 내용을 고칠 수 있고, 공개 여부도 언제든 바꿀 수 있습니다.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.TextSub,
                    modifier = Modifier.padding(top = 8.dp),
                )
                ErrorText(error)
            }
        },
        confirmButton = {
            TextButton(enabled = !submitting, onClick = {
                val c = chosen
                if (c == null) error = "공개 또는 비공개를 골라 주세요." else onSubmit(c)
            }) {
                Text(if (submitting) "제출 중..." else "제출", color = Palette.Blue, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(enabled = !submitting, onClick = onDismiss) { Text("취소", color = Palette.TextSub) }
        },
    )
}

/** 질문 하나를 그리는 상자 */
@Composable
private fun QuestionCard(q: Question, answers: Map<String, String>, onChange: (String, String) -> Unit) {
    BoxCard {
        Row(verticalAlignment = Alignment.Top) {
            Box(
                Modifier
                    .size(28.dp)
                    .background(Palette.Blue, SquareShape),
                contentAlignment = Alignment.Center,
            ) {
                Text("${q.number}", color = Palette.White, style = MaterialTheme.typography.labelMedium)
            }
            Spacer(Modifier.width(10.dp))
            Text(q.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f).padding(top = 2.dp))
        }
        if (q.guide != null) {
            Text(
                q.guide,
                style = MaterialTheme.typography.bodySmall,
                color = Palette.TextSub,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        Spacer(Modifier.height(12.dp))

        when {
            q.choices.isNotEmpty() -> {
                val raw = answers[q.choiceKey]
                val picked = q.picked(raw)
                q.choices.forEach { c ->
                    ChoiceRow(c.title, c.title in picked, description = c.description, multi = q.multiChoice) {
                        onChange(q.choiceKey, q.toggle(raw, c.title))
                    }
                    Spacer(Modifier.height(6.dp))
                }
                if (q.choiceDetailLabel != null) {
                    Spacer(Modifier.height(6.dp))
                    FieldLabel(q.choiceDetailLabel)
                    AppTextField(
                        answers[q.detailKey] ?: "", { onChange(q.detailKey, it) }, "",
                        singleLine = false, minLines = 3, maxLength = Repository.MAX_ANSWER_LENGTH,
                    )
                }
            }
            q.fields.isEmpty() -> {
                AppTextField(
                    answers[q.id] ?: "", { onChange(q.id, it) }, "",
                    singleLine = false, minLines = 4, placeholder = "여기에 생각을 적어 보세요.",
                    maxLength = Repository.MAX_ANSWER_LENGTH,
                )
            }
            else -> {
                q.fields.forEachIndexed { i, f ->
                    if (i > 0) Spacer(Modifier.height(10.dp))
                    if (f.multiline) {
                        FieldLabel(f.label)
                        AppTextField(
                            answers[f.key] ?: "", { onChange(f.key, it) }, "",
                            singleLine = false, minLines = 2, maxLength = Repository.MAX_ANSWER_LENGTH,
                        )
                    } else {
                        AppTextField(
                            answers[f.key] ?: "", { onChange(f.key, it) }, f.label,
                            singleLine = false, maxLength = Repository.MAX_ANSWER_LENGTH,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FieldLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.Medium,
        color = Palette.Text,
        modifier = Modifier.padding(bottom = 6.dp),
    )
}

/**
 * 네모 선택 버튼 + 보기 문구.
 * description 이 있으면 제목을 굵게, 설명을 그 아래에 작게 보여 준다.
 * multi 면 여러 개를 고를 수 있는 체크 상자(✓)로 보여 준다.
 */
@Composable
private fun ChoiceRow(
    text: String,
    selected: Boolean,
    description: String? = null,
    multi: Boolean = false,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (selected) Palette.BlueLight else Palette.White, SquareShape)
            .border(1.dp, if (selected) Palette.Blue else Palette.BlueLine, SquareShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = if (description != null) Alignment.Top else Alignment.CenterVertically,
    ) {
        if (multi) {
            Box(
                Modifier
                    .padding(top = if (description != null) 1.dp else 0.dp)
                    .size(20.dp)
                    .background(if (selected) Palette.Blue else Palette.White, SquareShape)
                    .border(2.dp, Palette.Blue, SquareShape),
                contentAlignment = Alignment.Center,
            ) {
                if (selected) Icon(Icons.Filled.Check, contentDescription = null, tint = Palette.White, modifier = Modifier.size(16.dp))
            }
        } else {
            Box(
                Modifier
                    .padding(top = if (description != null) 2.dp else 0.dp)
                    .size(18.dp)
                    .border(2.dp, Palette.Blue, SquareShape)
                    .padding(4.dp)
                    .background(if (selected) Palette.Blue else Palette.White)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text,
                style = MaterialTheme.typography.bodyMedium,
                color = if (selected) Palette.BlueDark else Palette.Text,
                fontWeight = if (selected || description != null) FontWeight.SemiBold else FontWeight.Normal,
            )
            if (description != null) {
                Text(
                    description,
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.TextSub,
                    modifier = Modifier.padding(top = 3.dp),
                )
            }
        }
    }
}
