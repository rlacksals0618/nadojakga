package com.nadojakga.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nadojakga.app.data.Profile
import com.nadojakga.app.data.Report
import com.nadojakga.app.data.ReportReason
import com.nadojakga.app.data.Repository
import com.nadojakga.app.data.Work
import kotlinx.coroutines.launch

private val RedLight = Color(0xFFFDECEC)
private val RedLine = Color(0xFFF2B8B8)

/** 학생 이용 규칙. 같은 반 친구들과 작품을 나누기 전에 동의를 받는다 */
val COMMUNITY_RULES = listOf(
    "욕설, 비속어, 다른 사람을 깎아내리는 말을 쓰지 않습니다.",
    "친구를 따돌리거나 놀리는 내용을 쓰지 않습니다.",
    "나와 다른 사람의 실제 개인정보(전화번호, 주소 등)를 쓰지 않습니다.",
    "지나치게 선정적이거나 폭력적인 내용을 쓰지 않습니다.",
    "규칙에 어긋나는 작품은 [신고]할 수 있으며, 선생님이 확인 후 삭제할 수 있습니다.",
)

/** 이용 규칙 상자 + '동의합니다' 체크 */
@Composable
fun CommunityRules(agreed: Boolean, onAgreedChange: (Boolean) -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Palette.BlueLight, SquareShape)
            .padding(14.dp)
    ) {
        Text("이용 규칙", style = MaterialTheme.typography.labelLarge, color = Palette.BlueDark, fontWeight = FontWeight.Bold)
        Text(
            "공개로 제출한 작품은 같은 반 친구들과 선생님이 읽습니다. 모두가 즐겁게 쓰도록 아래 규칙을 지켜 주세요.",
            style = MaterialTheme.typography.bodySmall,
            color = Palette.TextSub,
            modifier = Modifier.padding(top = 4.dp, bottom = 6.dp),
        )
        COMMUNITY_RULES.forEachIndexed { i, rule ->
            Text("${i + 1}. $rule", style = MaterialTheme.typography.bodySmall, color = Palette.Text,
                modifier = Modifier.padding(vertical = 2.dp))
        }
        Spacer(Modifier.height(8.dp))
        CheckLine("위 이용 규칙을 읽었고, 지키는 데 동의합니다.", agreed) { onAgreedChange(!agreed) }
    }
}

/** 체크 상자 + 문구 한 줄 */
@Composable
private fun CheckLine(text: String, checked: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(20.dp)
                .background(if (checked) Palette.Blue else Palette.White, SquareShape)
                .border(2.dp, Palette.Blue, SquareShape),
            contentAlignment = Alignment.Center,
        ) {
            if (checked) Icon(Icons.Filled.Check, contentDescription = null, tint = Palette.White, modifier = Modifier.size(16.dp))
        }
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = Palette.Text)
    }
}

/** 빨간 '신고 N' 표시 (교사 목록) */
@Composable
fun ReportTag(count: Int) {
    Box(
        Modifier
            .background(Palette.Red, SquareShape)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text("신고 $count", color = Palette.White, style = MaterialTheme.typography.labelMedium)
    }
}

/** 빨간 안내 띠 */
@Composable
fun RedNotice(text: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    Column(
        modifier
            .fillMaxWidth()
            .background(RedLight, SquareShape)
            .border(1.dp, RedLine, SquareShape)
            .padding(12.dp)
    ) {
        Text(text, style = MaterialTheme.typography.bodyMedium, color = Palette.Red, fontWeight = FontWeight.SemiBold)
        if (action != null) {
            Spacer(Modifier.height(8.dp))
            action()
        }
    }
}

/**
 * 친구 작품 신고 창.
 * 신고하면 그 작품은 나에게 더 이상 보이지 않고, 같은 학교 선생님이 확인한다.
 */
@Composable
fun ReportDialog(profile: Profile, work: Work, onDone: () -> Unit, onDismiss: () -> Unit) {
    var reason by remember { mutableStateOf<String?>(null) }
    var detail by remember { mutableStateOf("") }
    var blockAuthor by remember { mutableStateOf(false) }
    var sending by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = { if (!sending) onDismiss() },
        shape = SquareShape,
        containerColor = Palette.White,
        title = { Text("작품 신고하기", style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    "신고 이유를 골라 주세요. 신고한 사람은 작품을 쓴 친구에게 알려지지 않으며, 선생님이 내용을 확인합니다.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.TextSub,
                )
                Spacer(Modifier.height(10.dp))
                ReportReason.all.forEach { (key, label) ->
                    val on = reason == key
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                            .background(if (on) Palette.BlueLight else Palette.White, SquareShape)
                            .border(1.dp, if (on) Palette.Blue else Palette.BlueLine, SquareShape)
                            .clickable { reason = key }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier
                                .size(16.dp)
                                .border(2.dp, Palette.Blue, SquareShape)
                                .padding(3.dp)
                                .background(if (on) Palette.Blue else Palette.White)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(label, style = MaterialTheme.typography.bodyMedium,
                            color = if (on) Palette.BlueDark else Palette.Text,
                            fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal)
                    }
                }
                Spacer(Modifier.height(8.dp))
                AppTextField(
                    detail, { detail = it }, "",
                    singleLine = false, minLines = 2,
                    placeholder = "자세한 내용 (선택)",
                    maxLength = Repository.MAX_REPORT_DETAIL,
                )
                Spacer(Modifier.height(4.dp))
                CheckLine("이 친구의 다른 작품도 보지 않기", blockAuthor) { blockAuthor = !blockAuthor }
                ErrorText(error)
            }
        },
        confirmButton = {
            TextButton(enabled = !sending, onClick = {
                val r = reason
                if (r == null) {
                    error = "신고 이유를 골라 주세요."
                    return@TextButton
                }
                error = null
                sending = true
                scope.launch {
                    try {
                        Repository.reportWork(profile, work, r, detail, blockAuthor)
                        onDone()
                    } catch (e: Exception) {
                        error = Repository.friendlyError(e)
                        sending = false
                    }
                }
            }) {
                Text(if (sending) "보내는 중..." else "신고하기", color = Palette.Red, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(enabled = !sending, onClick = onDismiss) { Text("취소", color = Palette.TextSub) }
        },
    )
}

/** 교사용: 작품 읽기 화면 맨 위에 보이는 신고 내용 + [신고 해제] [작품 삭제] */
@Composable
fun TeacherReportPanel(reports: List<Report>, busy: Boolean, onClear: () -> Unit, onDelete: () -> Unit) {
    RedNotice("학생 신고 ${reports.size}건") {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            reports.sortedByDescending { it.createdAt?.time ?: 0L }.forEach { r ->
                Text(
                    "· ${ReportReason.label(r.reason)}" + if (r.detail.isNotBlank()) "  -  ${r.detail}" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.Text,
                )
            }
            Text(
                "신고한 학생은 공개되지 않습니다. 내용을 읽어 보고 문제가 없으면 [신고 해제], 규칙에 어긋나면 [작품 삭제]를 누르세요.",
                style = MaterialTheme.typography.bodySmall,
                color = Palette.TextSub,
                modifier = Modifier.padding(top = 4.dp),
            )
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SecondaryButton("신고 해제", onClear, Modifier.weight(1f), enabled = !busy)
                SecondaryButton("작품 삭제", onDelete, Modifier.weight(1f), enabled = !busy, color = Palette.Red)
            }
        }
    }
}
