package com.nadojakga.app

import android.app.Application
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings

class NadoJakgaApp : Application() {
    override fun onCreate() {
        super.onCreate()
        FirebaseApp.initializeApp(this)
        // 정품 앱(기기)에서 온 요청인지 서버가 확인할 수 있도록 App Check 를 설치한다.
        AppCheckSetup.install()
        // 인터넷이 잠깐 끊겨도 작성 내용이 기기에 남아 있다가 다시 연결되면 전송된다.
        FirebaseFirestore.getInstance().firestoreSettings = FirebaseFirestoreSettings.Builder()
            .setLocalCacheSettings(PersistentCacheSettings.newBuilder().build())
            .build()
    }
}
