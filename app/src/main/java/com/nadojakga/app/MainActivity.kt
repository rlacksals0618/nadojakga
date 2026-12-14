package com.nadojakga.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nadojakga.app.ui.EditorScreen
import com.nadojakga.app.ui.LoadingBox
import com.nadojakga.app.ui.LoginScreen
import com.nadojakga.app.ui.MyInfoScreen
import com.nadojakga.app.ui.NadoJakgaTheme
import com.nadojakga.app.ui.Palette
import com.nadojakga.app.ui.ProfileSetupScreen
import com.nadojakga.app.ui.SchoolSetupScreen
import com.nadojakga.app.ui.TeacherSetupScreen
import com.nadojakga.app.ui.LegacyTeacherScreen
import com.nadojakga.app.data.Repository
import com.nadojakga.app.ui.SignupScreen
import com.nadojakga.app.ui.StartupErrorScreen
import com.nadojakga.app.ui.StudentHome
import com.nadojakga.app.ui.TeacherHome
import com.nadojakga.app.ui.TutorialPrefs
import com.nadojakga.app.ui.TutorialScreen
import com.nadojakga.app.ui.ViewerScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 상단 바가 파란색이므로 상태 표시줄 아이콘은 흰색, 하단 내비게이션 바는 흰 바탕
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.WHITE, Color.WHITE),
        )
        setContent {
            NadoJakgaTheme {
                Box(Modifier.fillMaxSize().background(Palette.Page)) {
                    AppRoot(viewModel())
                }
            }
        }
    }
}

@Composable
private fun AppRoot(vm: MainViewModel) {
    // 앱 사용 안내: 이 기기에서 본 적이 없으면 실행하자마자 보여 준다. 이후에는 메뉴에서 다시 열 수 있다.
    val context = LocalContext.current
    var showTutorial by rememberSaveable { mutableStateOf(!TutorialPrefs.seen(context)) }
    if (showTutorial) {
        TutorialScreen(onFinish = {
            TutorialPrefs.markSeen(context)
            showTutorial = false
        })
        return
    }
    val openTutorial = { showTutorial = true }

    when (val s = vm.session) {
        Session.Loading -> LoadingBox()

        Session.LoggedOut -> {
            if (vm.showSignup) {
                BackHandler { vm.showSignup = false }
                SignupScreen(
                    onDone = { vm.showSignup = false; vm.refresh() },
                    onBack = { vm.showSignup = false },
                )
            } else {
                LoginScreen(onLoggedIn = vm::refresh, onGoSignup = { vm.showSignup = true }, onOpenGuide = openTutorial)
            }
        }

        Session.NeedsProfile ->
            if (Repository.isMailAccount) TeacherSetupScreen(onDone = vm::refresh, onSignOut = vm::signOut)
            else ProfileSetupScreen(onDone = vm::refresh, onSignOut = vm::signOut)

        is Session.NeedsSchool -> SchoolSetupScreen(s.profile, onDone = vm::refresh, onSignOut = vm::signOut)

        is Session.LegacyTeacher -> LegacyTeacherScreen(s.profile, onSignOut = vm::signOut)

        is Session.Failed -> StartupErrorScreen(s.message, onRetry = vm::refresh, onSignOut = vm::signOut)

        is Session.Ready -> {
            val profile = s.profile
            BackHandler(enabled = vm.stack.size > 1) { vm.back() }
            when (val screen = vm.stack.last()) {
                Screen.Home ->
                    if (profile.isTeacher) {
                        TeacherHome(
                            profile,
                            onOpenViewer = { vm.navigate(Screen.Viewer(it)) },
                            onMyInfo = { vm.navigate(Screen.MyInfo) },
                            onOpenEditor = { vm.navigate(Screen.Editor(it)) },
                        )
                    } else {
                        StudentHome(
                            profile,
                            onOpenEditor = { vm.navigate(Screen.Editor(it)) },
                            onOpenViewer = { vm.navigate(Screen.Viewer(it)) },
                            onMyInfo = { vm.navigate(Screen.MyInfo) },
                        )
                    }

                is Screen.Editor -> EditorScreen(profile, screen.workId, onClose = { vm.back() })

                is Screen.Viewer -> ViewerScreen(profile, screen.workId, onClose = { vm.back() })

                Screen.MyInfo -> MyInfoScreen(
                    profile,
                    onBack = { vm.back() },
                    onProfileChanged = vm::updateProfileLocally,
                    onSignOut = vm::signOut,
                    onOpenGuide = openTutorial,
                )
            }
        }
    }
}
