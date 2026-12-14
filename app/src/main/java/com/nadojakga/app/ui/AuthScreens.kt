package com.nadojakga.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nadojakga.app.data.Profile
import com.nadojakga.app.data.Repository
import com.nadojakga.app.data.Roles
import com.nadojakga.app.data.School
import com.nadojakga.app.data.TeacherMail
import kotlinx.coroutines.launch

/** 로그인 화면 */
@Composable
fun LoginScreen(onLoggedIn: () -> Unit, onGoSignup: () -> Unit, onOpenGuide: () -> Unit) {
    var loginId by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var info by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Column(Modifier.fillMaxSize().background(Palette.White)) {
    // 상태 표시줄 영역은 파랗게 (흰 아이콘이 보이도록)
    Box(Modifier.fillMaxWidth().background(Palette.Blue).windowInsetsTopHeight(WindowInsets.statusBars))
    Column(
        Modifier
            .weight(1f)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 28.dp),
    ) {
        Spacer(Modifier.height(72.dp))
        // 로고: 파란 네모 안에 앱 이름
        Box(
            Modifier
                .background(Palette.Blue, SquareShape)
                .padding(horizontal = 18.dp, vertical = 10.dp)
        ) {
            Text("나도작가", color = Palette.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(10.dp))
        Text("소설 창작 준비단계", color = Palette.Blue, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        Text(
            "이야기를 쓰기 전에, 질문에 답하며 생각을 모아요.",
            style = MaterialTheme.typography.bodyMedium,
            color = Palette.TextSub,
        )
        Spacer(Modifier.height(48.dp))

        AppTextField(loginId, { loginId = it.trim() }, "아이디 (선생님은 교육청 메일)", maxLength = 80,
            keyboardType = KeyboardType.Email)
        Spacer(Modifier.height(12.dp))
        AppTextField(password, { password = it }, "비밀번호", password = true, maxLength = 40)
        ErrorText(error)
        if (info != null) {
            Text(info!!, color = Palette.Green, style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 4.dp))
        }
        Spacer(Modifier.height(20.dp))
        PrimaryButton(
            "로그인",
            loading = loading,
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                if (loginId.isBlank() || password.isBlank()) {
                    error = "아이디와 비밀번호를 입력해 주세요."
                    return@PrimaryButton
                }
                error = null
                info = null
                loading = true
                scope.launch {
                    try {
                        Repository.signIn(loginId, password)
                        onLoggedIn()
                    } catch (e: Exception) {
                        error = Repository.friendlyError(e)
                    } finally {
                        loading = false
                    }
                }
            },
        )
        Spacer(Modifier.height(10.dp))
        SecondaryButton("처음이에요 (회원가입)", onClick = onGoSignup, modifier = Modifier.fillMaxWidth())
        TextButton(onClick = onOpenGuide, modifier = Modifier.fillMaxWidth()) {
            Text("앱 사용 안내 보기", color = Palette.Blue, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(12.dp))
        Text(
            "학생: 비밀번호를 잊었다면 선생님께 말씀드리세요.",
            style = MaterialTheme.typography.bodySmall,
            color = Palette.TextHint,
        )
        TextButton(
            onClick = {
                info = null
                if (!loginId.contains('@')) {
                    error = "선생님은 위 칸에 교육청 메일 주소를 넣고 다시 눌러 주세요."
                    return@TextButton
                }
                error = null
                scope.launch {
                    try {
                        Repository.sendPasswordReset(loginId)
                        info = "비밀번호 재설정 메일을 보냈습니다. 메일함(스팸함 포함)을 확인해 주세요."
                    } catch (e: Exception) {
                        error = Repository.friendlyError(e)
                    }
                }
            },
        ) {
            Text("선생님: 비밀번호 재설정 메일 받기", color = Palette.Blue, style = MaterialTheme.typography.bodySmall)
        }
    }
    }
}

/** 학생 인적사항: 학교/학년/반/조/이름 */
class StudentFormState {
    var school by mutableStateOf<School?>(null)
    var grade by mutableStateOf("")
    var classNum by mutableStateOf("")
    var group by mutableStateOf("")
    var name by mutableStateOf("")
    /** 이용 규칙에 동의했는지 (같은 반 친구들과 작품을 나누므로 학생은 꼭 동의해야 한다) */
    var agreed by mutableStateOf(false)

    /** 입력값 확인. 문제가 있으면 오류 문구, 없으면 null */
    fun validate(): String? {
        if (school == null) return "학교를 검색한 뒤, 검색 결과에서 우리 학교를 눌러 골라 주세요."
        val g = grade.toIntOrNull()
        val c = classNum.toIntOrNull()
        val z = group.toIntOrNull()
        if (g == null || g !in 1..3) return "학년은 1~3 사이의 숫자로 입력해 주세요."
        if (c == null || c !in 1..20) return "반은 1~20 사이의 숫자로 입력해 주세요."
        if (z == null || z !in 1..20) return "조는 1~20 사이의 숫자로 입력해 주세요."
        if (name.isBlank()) return "이름을 입력해 주세요."
        if (name.trim().length > 20) return "이름은 20자 이내로 입력해 주세요."
        if (!agreed) return "이용 규칙을 읽고 '동의합니다'에 체크해 주세요."
        return null
    }

    suspend fun save() {
        Repository.createProfile(
            role = Roles.STUDENT,
            school = school!!,
            grade = grade.toInt(),
            classNum = classNum.toInt(),
            group = group.toInt(),
            name = name,
        )
    }
}

@Composable
fun StudentFields(state: StudentFormState) {
    FieldLabel("학교")
    SchoolPicker(state.school, { state.school = it })
    Spacer(Modifier.height(16.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AppTextField(state.grade, { state.grade = it.filter(Char::isDigit) }, "학년",
            Modifier.weight(1f), keyboardType = KeyboardType.Number, maxLength = 1)
        AppTextField(state.classNum, { state.classNum = it.filter(Char::isDigit) }, "반",
            Modifier.weight(1f), keyboardType = KeyboardType.Number, maxLength = 2)
        AppTextField(state.group, { state.group = it.filter(Char::isDigit) }, "조",
            Modifier.weight(1f), keyboardType = KeyboardType.Number, maxLength = 2)
    }
    Spacer(Modifier.height(12.dp))
    AppTextField(state.name, { state.name = it }, "이름", placeholder = "예) 김철수", maxLength = 20)
    Text(
        "학교, 학년, 반은 가입한 뒤에 바꿀 수 없습니다. 정확히 입력해 주세요.",
        style = MaterialTheme.typography.bodySmall,
        color = Palette.TextSub,
        modifier = Modifier.padding(top = 6.dp),
    )
    Spacer(Modifier.height(16.dp))
    CommunityRules(state.agreed) { state.agreed = it }
}

@Composable
private fun FieldLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = Palette.TextSub)
    Spacer(Modifier.height(6.dp))
}

/** 가입 분류 (왼쪽 위 목록에 이 순서로 나온다) */
private val SIGNUP_KINDS = listOf("일반인", "학생", "교사")
private const val KIND_NONE = -1
private const val KIND_GENERAL = 0
private const val KIND_STUDENT = 1
private const val KIND_TEACHER = 2

/**
 * 회원가입 화면.
 * - 일반인: 아이디 + 비밀번호만으로 바로 가입
 * - 학생: 아이디 + 비밀번호 + 학교/학년/반/조/이름으로 바로 가입
 * - 교사: 교육청 메일로 계정을 만든 뒤 메일 인증 단계로 넘어간다
 */
@Composable
fun SignupScreen(onDone: () -> Unit, onBack: () -> Unit) {
    var kind by rememberSaveable { mutableIntStateOf(KIND_NONE) }
    var loginId by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var password2 by rememberSaveable { mutableStateOf("") }
    val form = remember { StudentFormState() }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val teacher = kind == KIND_TEACHER
    val general = kind == KIND_GENERAL

    Column(Modifier.fillMaxSize().background(Palette.Page)) {
        AppTopBar("회원가입", onBack = onBack)
        Column(
            Modifier
                .weight(1f)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(20.dp)
        ) {
            // 맨 위: 가입 분류 3칸 (일반인 | 학생 | 교사). 한 번 누르면 바로 선택된다
            SegmentedChoice(SIGNUP_KINDS, kind, { kind = it; error = null })
            Text(
                when (kind) {
                    KIND_GENERAL -> "일반인: 아이디와 비밀번호만으로 가입합니다. 작성한 내용은 나만 볼 수 있습니다."
                    KIND_STUDENT -> "학생: 같은 학교, 같은 반 친구들과 작품을 나눌 수 있습니다."
                    KIND_TEACHER -> "교사: 교육청 업무 메일 인증을 거쳐 가입합니다. 우리 학교 학생들의 공개 작품을 볼 수 있습니다."
                    else -> "먼저 위에서 일반인, 학생, 교사 중 하나를 누르세요."
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (kind == KIND_NONE) Palette.Blue else Palette.TextSub,
                modifier = Modifier.padding(top = 8.dp),
            )
            Spacer(Modifier.height(20.dp))
            if (kind != KIND_NONE) {
            SectionLabel("1. 계정 만들기")
            Spacer(Modifier.height(10.dp))
            if (teacher) {
                AppTextField(email, { email = it.trim().lowercase() }, "교육청 업무 메일",
                    placeholder = "예) hong@sen.go.kr", maxLength = 80, keyboardType = KeyboardType.Email)
                Text(
                    "학교가 속한 시도교육청의 업무 메일로만 가입할 수 있습니다. 이 메일로 인증 메일이 갑니다. " +
                        "로그인할 때도 이 메일 주소를 아이디로 씁니다.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.TextSub,
                    modifier = Modifier.padding(top = 6.dp),
                )
            } else {
                AppTextField(loginId, { loginId = it.trim().lowercase() }, "아이디",
                    placeholder = "영어 소문자, 숫자, _ 로 4~20자", maxLength = 20)
            }
            Spacer(Modifier.height(12.dp))
            AppTextField(password, { password = it }, "비밀번호 (6자 이상)", password = true, maxLength = 40)
            Spacer(Modifier.height(12.dp))
            AppTextField(password2, { password2 = it }, "비밀번호 확인", password = true, maxLength = 40)

            if (kind == KIND_STUDENT) {
                Spacer(Modifier.height(28.dp))
                SectionLabel("2. 인적사항")
                Spacer(Modifier.height(10.dp))
                StudentFields(form)
            } else if (teacher) {
                Spacer(Modifier.height(16.dp))
                Text(
                    "다음 화면에서 메일 인증을 마친 뒤 학교와 이름을 입력합니다.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.TextSub,
                )
            }

            ErrorText(error)
            Spacer(Modifier.height(24.dp))
            PrimaryButton(
                if (teacher) "인증 메일 보내기" else "가입하기",
                loading = loading,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    error = when {
                        teacher && !Repository.EMAIL_REGEX.matches(email) -> "메일 주소를 정확히 입력해 주세요."
                        teacher && !TeacherMail.isEducationMail(email) ->
                            "시도교육청 업무 메일(예: @sen.go.kr, @goe.go.kr)로만 교사 가입을 할 수 있습니다."
                        !teacher && !Repository.LOGIN_ID_REGEX.matches(loginId) -> "아이디는 영어 소문자, 숫자, _ 로 4~20자여야 합니다."
                        password.length < 6 -> "비밀번호는 6자 이상으로 정해 주세요."
                        password != password2 -> "비밀번호 확인이 일치하지 않습니다."
                        kind == KIND_STUDENT -> form.validate()
                        else -> null
                    }
                    if (error != null) return@PrimaryButton
                    loading = true
                    scope.launch {
                        if (teacher) {
                            try {
                                Repository.signUpTeacher(email, password)
                                onDone() // -> 메일 인증 + 학교/이름 입력 화면
                            } catch (e: Exception) {
                                error = Repository.friendlyError(e)
                            } finally {
                                loading = false
                            }
                            return@launch
                        }
                        try {
                            Repository.signUp(loginId, password)
                        } catch (e: Exception) {
                            error = Repository.friendlyError(e)
                            loading = false
                            return@launch
                        }
                        try {
                            if (general) Repository.createGeneralProfile() else form.save()
                            onDone()
                        } catch (e: Exception) {
                            // 프로필 저장 실패 시, 같은 아이디로 다시 가입할 수 있도록 방금 만든 계정을 지운다.
                            Repository.deleteCurrentAuthUser()
                            error = Repository.friendlyError(e)
                        } finally {
                            loading = false
                        }
                    }
                },
            )
            Spacer(Modifier.height(24.dp))
            } // kind != KIND_NONE
        }
    }
}

/** 학생: 로그인은 되었으나 인적사항이 없을 때 (가입 도중 앱이 꺼진 경우 등) */
@Composable
fun ProfileSetupScreen(onDone: () -> Unit, onSignOut: () -> Unit) {
    val form = remember { StudentFormState() }
    var asGeneral by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Column(Modifier.fillMaxSize().background(Palette.Page)) {
        AppTopBar("인적사항 입력", subtitle = "아이디: ${Repository.loginIdOfCurrentUser()}") {
            TopBarTextButton("로그아웃", onSignOut)
        }
        Column(
            Modifier
                .weight(1f)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(20.dp)
        ) {
            SegmentedChoice(listOf("일반인", "학생"), if (asGeneral) 0 else 1, { asGeneral = it == 0; error = null })
            Spacer(Modifier.height(16.dp))
            if (asGeneral) {
                Text("일반인은 추가로 입력할 내용이 없습니다. 작성한 내용은 나만 볼 수 있습니다.",
                    style = MaterialTheme.typography.bodyMedium, color = Palette.TextSub)
            } else {
                StudentFields(form)
            }
            ErrorText(error)
            Spacer(Modifier.height(24.dp))
            PrimaryButton(
                "저장하고 시작하기",
                loading = loading,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    error = if (asGeneral) null else form.validate()
                    if (error != null) return@PrimaryButton
                    loading = true
                    scope.launch {
                        try {
                            if (asGeneral) Repository.createGeneralProfile() else form.save()
                            onDone()
                        } catch (e: Exception) {
                            error = Repository.friendlyError(e)
                        } finally {
                            loading = false
                        }
                    }
                },
            )
        }
    }
}

/**
 * 교사: 메일 인증 확인 -> 학교(메일의 교육청 지역 안에서) + 이름 입력 -> 가입 완료.
 * 앱을 껐다 켜도 이 화면으로 돌아온다.
 */
@Composable
fun TeacherSetupScreen(onDone: () -> Unit, onSignOut: () -> Unit) {
    val email = remember { Repository.currentEmail }
    val offices = remember(email) { TeacherMail.officesFor(email) }
    var verified by remember { mutableStateOf(Repository.isVerifiedMailAccount) }
    var school by remember { mutableStateOf<School?>(null) }
    var name by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var info by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Column(Modifier.fillMaxSize().background(Palette.Page)) {
        AppTopBar("교사 인증", subtitle = email) {
            TopBarTextButton("로그아웃", onSignOut)
        }
        Column(
            Modifier
                .weight(1f)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(20.dp)
        ) {
            if (offices.isEmpty()) {
                // 교육청 메일이 아닌 계정 (정상 흐름에서는 생기지 않음)
                Text(
                    "이 메일($email)은 시도교육청 업무 메일이 아니어서 교사로 가입할 수 없습니다. " +
                        "아래에서 이 계정을 지운 뒤 교육청 메일로 다시 가입해 주세요.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(16.dp))
                SecondaryButton("이 계정 지우기", { showDelete = true }, Modifier.fillMaxWidth(), color = Palette.Red)
            } else if (!verified) {
                SectionLabel("1. 메일 인증")
                Spacer(Modifier.height(8.dp))
                Text(
                    "$email 로 인증 메일을 보냈습니다.\n" +
                        "메일의 링크를 누른 뒤, 이 화면으로 돌아와 아래 [인증을 마쳤어요]를 누르세요.\n" +
                        "메일이 안 보이면 스팸함도 확인해 주세요.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                ErrorText(error)
                if (info != null) {
                    Text(info!!, color = Palette.Green, style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 4.dp))
                }
                Spacer(Modifier.height(20.dp))
                PrimaryButton("인증을 마쳤어요", loading = loading, modifier = Modifier.fillMaxWidth(), onClick = {
                    error = null; info = null; loading = true
                    scope.launch {
                        try {
                            verified = Repository.checkMailVerified()
                            if (!verified) error = "아직 인증되지 않았습니다. 메일의 링크를 먼저 눌러 주세요."
                        } catch (e: Exception) {
                            error = Repository.friendlyError(e)
                        } finally {
                            loading = false
                        }
                    }
                })
                Spacer(Modifier.height(10.dp))
                SecondaryButton("인증 메일 다시 보내기", {
                    error = null; info = null
                    scope.launch {
                        try {
                            Repository.sendVerificationMail()
                            info = "인증 메일을 다시 보냈습니다."
                        } catch (e: Exception) {
                            error = Repository.friendlyError(e)
                        }
                    }
                }, Modifier.fillMaxWidth())
                Spacer(Modifier.height(24.dp))
                TextButton(onClick = { showDelete = true }) {
                    Text("메일 주소를 잘못 입력했어요 (이 계정 지우기)", color = Palette.TextSub,
                        style = MaterialTheme.typography.bodySmall)
                }
            } else {
                Text("메일 인증이 끝났습니다.", color = Palette.Green, fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(16.dp))
                SectionLabel("2. 학교와 이름")
                Spacer(Modifier.height(10.dp))
                FieldLabel("학교")
                SchoolPicker(school, { school = it }, onlyOffices = offices)
                Text(
                    "인증한 메일(${TeacherMail.domainsText(offices.first())})의 교육청 지역 학교만 고를 수 있습니다. " +
                        "고른 학교의 학생과 작품만 볼 수 있으며, 가입 뒤에는 바꿀 수 없습니다.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.TextSub,
                    modifier = Modifier.padding(top = 6.dp),
                )
                Spacer(Modifier.height(16.dp))
                AppTextField(name, { name = it }, "이름", placeholder = "예) 이수진", maxLength = 20)
                ErrorText(error)
                Spacer(Modifier.height(24.dp))
                PrimaryButton("가입 완료", loading = loading, modifier = Modifier.fillMaxWidth(), onClick = {
                    val s = school
                    error = when {
                        s == null -> "학교를 검색한 뒤, 검색 결과에서 학교를 눌러 골라 주세요."
                        s.officeCode !in offices -> "인증한 메일과 다른 지역의 학교입니다."
                        name.isBlank() -> "이름을 입력해 주세요."
                        else -> null
                    }
                    if (error != null) return@PrimaryButton
                    loading = true
                    scope.launch {
                        try {
                            Repository.createProfile(Roles.TEACHER, s!!, 0, 0, 0, name)
                            onDone()
                        } catch (e: Exception) {
                            error = if (Repository.isPermissionDenied(e))
                                "교사 인증을 확인하지 못했습니다. 로그아웃 후 다시 로그인해서 시도해 주세요."
                            else Repository.friendlyError(e)
                        } finally {
                            loading = false
                        }
                    }
                })
            }
        }
    }

    if (showDelete) {
        DeleteAccountDialog(
            loginId = email,
            onDeleted = { showDelete = false; onSignOut() },
            onDismiss = { showDelete = false },
        )
    }
}

/** 교사 인증 코드로 가입했던 예전 교사 계정 */
@Composable
fun LegacyTeacherScreen(profile: Profile, onSignOut: () -> Unit) {
    var showDelete by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().background(Palette.Page)) {
        AppTopBar("교사 인증 필요", subtitle = profile.label) {
            TopBarTextButton("로그아웃", onSignOut)
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp)) {
            Text(
                "교사 가입 방식이 '교사 인증 코드'에서 '교육청 업무 메일 인증'으로 바뀌었습니다.\n\n" +
                    "이 계정은 예전 방식으로 만들어져 더 이상 교사 화면을 쓸 수 없습니다. " +
                    "아래에서 이 계정을 지운 뒤, 회원가입에서 [교사]를 골라 교육청 메일로 다시 가입해 주세요.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(20.dp))
            SecondaryButton("이 계정 지우기", { showDelete = true }, Modifier.fillMaxWidth(), color = Palette.Red)
        }
    }
    if (showDelete) {
        DeleteAccountDialog(
            loginId = profile.loginId,
            onDeleted = { showDelete = false; onSignOut() },
            onDismiss = { showDelete = false },
        )
    }
}

/** 학교 기준이 생기기 전에 가입한 계정: 학교를 한 번 등록해야 계속 쓸 수 있다 */
@Composable
fun SchoolSetupScreen(profile: Profile, onDone: () -> Unit, onSignOut: () -> Unit) {
    var school by remember { mutableStateOf<School?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Column(Modifier.fillMaxSize().background(Palette.Page)) {
        AppTopBar("학교 등록", subtitle = profile.label) {
            TopBarTextButton("로그아웃", onSignOut)
        }
        Column(
            Modifier
                .weight(1f)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(20.dp)
        ) {
            Text(
                "이제 같은 학교, 같은 반끼리만 작품을 볼 수 있습니다. 다니는 학교를 한 번만 등록해 주세요. " +
                    "등록한 학교는 나중에 바꿀 수 없습니다.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(16.dp))
            SchoolPicker(school, { school = it })
            ErrorText(error)
            Spacer(Modifier.height(24.dp))
            PrimaryButton(
                "등록하고 시작하기",
                loading = loading,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    val s = school
                    if (s == null) {
                        error = "학교를 검색한 뒤, 검색 결과에서 우리 학교를 눌러 골라 주세요."
                        return@PrimaryButton
                    }
                    error = null
                    loading = true
                    scope.launch {
                        try {
                            Repository.setSchool(s)
                            onDone()
                        } catch (e: Exception) {
                            error = Repository.friendlyError(e)
                        } finally {
                            loading = false
                        }
                    }
                },
            )
        }
    }
}

/** 시작 중 오류 (서버 연결 실패 등) */
@Composable
fun StartupErrorScreen(message: String, onRetry: () -> Unit, onSignOut: () -> Unit) {
    Column(Modifier.fillMaxSize().background(Palette.White)) {
        AppTopBar(APP_TITLE)
        CenterMessage(message) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                PrimaryButton("다시 시도", onRetry)
                Spacer(Modifier.width(4.dp))
                TextButton(onClick = onSignOut) { Text("로그아웃", color = Palette.TextSub) }
            }
        }
    }
}
