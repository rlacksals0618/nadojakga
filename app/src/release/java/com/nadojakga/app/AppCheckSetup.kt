package com.nadojakga.app

import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory

/**
 * 배포(release) 빌드용 App Check.
 * Google Play 무결성 검사를 통과한 정품 앱만 서버(Firestore)에 접근할 수 있다.
 */
object AppCheckSetup {
    fun install() {
        FirebaseAppCheck.getInstance()
            .installAppCheckProviderFactory(PlayIntegrityAppCheckProviderFactory.getInstance())
    }
}
