package com.nadojakga.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.text.font.FontWeight
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.nadojakga.app.data.Profile
import com.nadojakga.app.data.Repository
import kotlinx.coroutines.launch

@Composable
fun MyInfoScreen(
    profile: Profile,
    onBack: () -> Unit,
    onProfileChanged: (Profile) -> Unit,
    onSignOut: () -> Unit,
    onOpenGuide: () -> Unit,
) {
    var group by remember { mutableStateOf(profile.group.toString()) }
    var name by remember { mutableStateOf(profile.name) }
    var message by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var confirmSignOut by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val version = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: ""
    }

    Column(Modifier.fillMaxSize().background(Palette.Page)) {
        AppTopBar("내 정보", onBack = onBack)
        Column(
            Modifier
                .weight(1f)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            BoxCard {
                InfoRow("아이디", profile.loginId)
                InfoRow("구분", when {
                    profile.isGeneral -> "일반인"
                    profile.isTeacher -> "교사"
                    else -> "학생"
                })
                if (!profile.isGeneral) InfoRow("학교", profile.schoolName)
                if (!profile.isTeacher && !profile.isGeneral) InfoRow("학년 / 반", "${profile.grade}학년 ${profile.classNum}반")
            }
            Spacer(Modifier.height(12.dp))
            if (!profile.isGeneral) BoxCard {
                SectionLabel("정보 수정")
                Spacer(Modifier.height(10.dp))
                if (!profile.isTeacher) {
                    AppTextField(group, { group = it.filter(Char::isDigit) }, "조",
                        keyboardType = KeyboardType.Number, maxLength = 2)
                    Spacer(Modifier.height(10.dp))
                }
                AppTextField(name, { name = it }, "이름", maxLength = 20)
                if (!profile.isTeacher) {
                    Text(
                        "학교, 학년, 반은 다른 반 작품을 볼 수 없도록 고정되어 있습니다. 잘못 입력했다면 아래 '회원 탈퇴' 후 같은 아이디로 다시 가입하세요.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Palette.TextSub,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                ErrorText(error)
                if (message != null) {
                    Text(message!!, color = Palette.Green, style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 4.dp))
                }
                Spacer(Modifier.height(12.dp))
                PrimaryButton("저장", loading = saving, modifier = Modifier.fillMaxWidth(), onClick = {
                    val g = if (profile.isTeacher) 0 else group.toIntOrNull()
                    error = when {
                        name.isBlank() -> "이름을 입력해 주세요."
                        g == null || (!profile.isTeacher && g !in 1..20) -> "조는 1~20 사이의 숫자로 입력해 주세요."
                        else -> null
                    }
                    message = null
                    if (error != null) return@PrimaryButton
                    saving = true
                    scope.launch {
                        try {
                            Repository.updateProfile(g!!, name)
                            onProfileChanged(profile.copy(group = g, name = name.trim()))
                            message = "저장되었습니다. 이후 저장하는 작품부터 새 정보로 표시됩니다."
                        } catch (e: Exception) {
                            error = Repository.friendlyError(e)
                        } finally {
                            saving = false
                        }
                    }
                })
            }
            Spacer(Modifier.height(12.dp))
            SecondaryButton("앱 사용 안내 다시 보기", onOpenGuide, Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            SecondaryButton("로그아웃", { confirmSignOut = true }, Modifier.fillMaxWidth(), color = Palette.Red)
            Spacer(Modifier.height(28.dp))
            BoxCard {
                SectionLabel("회원 탈퇴")
                Text(
                    "계정과 지금까지 쓴 작품이 모두 삭제됩니다. 삭제한 뒤에는 같은 아이디로 다시 가입할 수 있습니다." +
                        if (profile.isGeneral) "" else " 학교, 학년, 반을 잘못 입력했을 때 사용하세요.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.TextSub,
                    modifier = Modifier.padding(top = 6.dp, bottom = 12.dp),
                )
                SecondaryButton("회원 탈퇴", { showDelete = true }, Modifier.fillMaxWidth(), color = Palette.Red)
            }
            Spacer(Modifier.height(20.dp))
            Text(
                "나도작가  버전 $version",
                style = MaterialTheme.typography.bodySmall,
                color = Palette.TextHint,
                modifier = Modifier.navigationBarsPadding(),
            )
        }
    }

    if (confirmSignOut) {
        ConfirmDialog(
            title = "로그아웃",
            message = "로그아웃할까요?",
            confirmText = "로그아웃",
            danger = true,
            onConfirm = { confirmSignOut = false; onSignOut() },
            onDismiss = { confirmSignOut = false },
        )
    }

    if (showDelete) {
        DeleteAccountDialog(
            loginId = profile.loginId,
            onDeleted = { showDelete = false; onSignOut() },
            onDismiss = { showDelete = false },
        )
    }
}

/** 회원 탈퇴 확인 창. 실수로 지우지 않도록 비밀번호를 다시 입력받는다. */
@Composable
fun DeleteAccountDialog(loginId: String, onDeleted: () -> Unit, onDismiss: () -> Unit) {
    var password by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var deleting by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = { if (!deleting) onDismiss() },
        shape = SquareShape,
        containerColor = Palette.White,
        title = { Text("회원 탈퇴", style = MaterialTheme.typography.titleMedium) },
        text = {
            Column {
                Text(
                    "아이디 '$loginId' 와 지금까지 쓴 작품이 모두 삭제되며, 되돌릴 수 없습니다.\n\n" +
                        "확인을 위해 비밀번호를 입력하세요.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(12.dp))
                AppTextField(password, { password = it }, "비밀번호", password = true, maxLength = 40)
                ErrorText(error)
            }
        },
        confirmButton = {
            TextButton(
                enabled = !deleting,
                onClick = {
                    if (password.isBlank()) {
                        error = "비밀번호를 입력해 주세요."
                        return@TextButton
                    }
                    error = null
                    deleting = true
                    scope.launch {
                        try {
                            Repository.deleteAccount(password)
                            onDeleted()
                        } catch (e: Exception) {
                            error = if (e is FirebaseAuthInvalidCredentialsException) "비밀번호가 맞지 않습니다."
                            else Repository.friendlyError(e)
                        } finally {
                            deleting = false
                        }
                    }
                },
            ) {
                Text(if (deleting) "삭제 중..." else "탈퇴", color = Palette.Red, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(enabled = !deleting, onClick = onDismiss) { Text("취소", color = Palette.TextSub) }
        },
    )
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(Modifier.padding(vertical = 6.dp)) {
        Text(label, color = Palette.TextSub, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(90.dp))
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}
