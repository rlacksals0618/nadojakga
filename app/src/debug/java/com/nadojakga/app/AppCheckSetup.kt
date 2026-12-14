package com.nadojakga.app

import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory

/**
 * 테스트(debug) 빌드용 App Check.
 * 처음 실행 시 logcat 에 디버그 토큰이 출력되며, 그 토큰을 Firebase 콘솔에 등록하면
 * App Check 를 "적용(Enforce)" 한 상태에서도 테스트 기기가 서버에 접속할 수 있다.
 */
object AppCheckSetup {
    fun install() {
        FirebaseAppCheck.getInstance()
            .installAppCheckProviderFactory(DebugAppCheckProviderFactory.getInstance())
    }
}
