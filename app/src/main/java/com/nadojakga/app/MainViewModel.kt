package com.nadojakga.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nadojakga.app.data.Profile
import com.nadojakga.app.data.Repository
import kotlinx.coroutines.launch

sealed interface Session {
    data object Loading : Session
    data object LoggedOut : Session
    /** 로그인은 되었지만 학년/반/조/이름 등록이 끝나지 않은 상태 */
    data object NeedsProfile : Session
    /** 학교 기준이 생기기 전에 가입해 학교 정보가 없는 계정 */
    data class NeedsSchool(val profile: Profile) : Session
    /** 교사 인증 코드로 가입했던 예전 교사 계정: 교육청 메일 인증 방식으로 다시 가입해야 한다 */
    data class LegacyTeacher(val profile: Profile) : Session
    data class Ready(val profile: Profile) : Session
    data class Failed(val message: String) : Session
}

sealed interface Screen {
    data object Home : Screen
    data class Editor(val workId: String) : Screen
    data class Viewer(val workId: String) : Screen
    data object MyInfo : Screen
}

class MainViewModel : ViewModel() {

    var session by mutableStateOf<Session>(Session.Loading)
        private set

    /** 화면 이동 기록 (마지막 것이 현재 화면) */
    val stack = mutableStateListOf<Screen>(Screen.Home)

    /** 로그인 화면에서 회원가입 화면을 보고 있는지 */
    var showSignup by mutableStateOf(false)

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            if (Repository.currentUid == null) {
                session = Session.LoggedOut
                return@launch
            }
            session = Session.Loading
            session = try {
                val p = Repository.loadProfile()
                when {
                    p == null -> Session.NeedsProfile
                    p.isTeacher && !Repository.isVerifiedMailAccount -> Session.LegacyTeacher(p)
                    !p.isGeneral && !p.hasSchool -> Session.NeedsSchool(p)
                    else -> Session.Ready(p)
                }
            } catch (e: Exception) {
                Session.Failed(Repository.friendlyError(e))
            }
        }
    }

    fun updateProfileLocally(p: Profile) {
        session = Session.Ready(p)
    }

    fun navigate(screen: Screen) {
        stack.add(screen)
    }

    /** @return 뒤로 갈 화면이 있었으면 true */
    fun back(): Boolean {
        if (stack.size > 1) {
            stack.removeAt(stack.lastIndex)
            return true
        }
        return false
    }

    /** 현재 화면을 다른 화면으로 바꾼다 (예: 새 작품 만들기 직후 편집 화면) */
    fun replace(screen: Screen) {
        stack[stack.lastIndex] = screen
    }

    fun signOut() {
        Repository.signOut()
        stack.clear()
        stack.add(Screen.Home)
        showSignup = false
        session = Session.LoggedOut
    }
}
