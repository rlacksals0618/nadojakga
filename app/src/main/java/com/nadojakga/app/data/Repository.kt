package com.nadojakga.app.data

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Firebase(로그인 + Firestore 데이터베이스)와 주고받는 모든 일을 담당한다.
 *
 * 학생들은 이메일이 없는 경우가 많으므로, 앱에서는 "아이디"만 입력받고
 * 내부적으로 아이디@nadojakga.app 형태의 주소로 Firebase 계정을 만든다.
 * (이 주소로 메일이 오가지는 않는다.)
 */
object Repository {

    private const val LOGIN_DOMAIN = "nadojakga.app"
    const val MAX_ANSWER_LENGTH = 3000
    const val MAX_TITLE_LENGTH = 40
    const val MAX_REPORT_DETAIL = 200
    private const val CREATE_WAIT_MS = 10_000L

    private val auth: FirebaseAuth get() = FirebaseAuth.getInstance()
    private val db: FirebaseFirestore get() = FirebaseFirestore.getInstance()

    private val users get() = db.collection("users")
    private val submissions get() = db.collection("submissions")
    private val reports get() = db.collection("reports")

    val currentUid: String? get() = auth.currentUser?.uid

    /** 학생은 아이디만 입력하고, 교사는 교육청 메일 주소를 그대로 아이디로 쓴다 */
    private fun emailOf(loginId: String): String {
        val id = loginId.trim().lowercase()
        return if (id.contains('@')) id else "$id@$LOGIN_DOMAIN"
    }

    val LOGIN_ID_REGEX = Regex("^[a-z0-9_]{4,20}$")
    val EMAIL_REGEX = Regex("^[a-z0-9._%+-]+@[a-z0-9.-]+\\.[a-z]{2,}$")

    // ---------------- 계정 ----------------

    suspend fun signIn(loginId: String, password: String) {
        auth.signInWithEmailAndPassword(emailOf(loginId), password).await()
    }

    /** 학생 가입 (아이디 방식) */
    suspend fun signUp(loginId: String, password: String): String {
        val result = auth.createUserWithEmailAndPassword(emailOf(loginId), password).await()
        return result.user!!.uid
    }

    /** 교사 가입: 교육청 메일로 계정을 만들고 인증 메일을 보낸다 */
    suspend fun signUpTeacher(email: String, password: String) {
        auth.createUserWithEmailAndPassword(email.trim().lowercase(), password).await()
        sendVerificationMail()
    }

    suspend fun sendVerificationMail() {
        val user = auth.currentUser ?: error("로그인 상태가 아닙니다.")
        auth.setLanguageCode("ko")
        user.sendEmailVerification().await()
    }

    /** 실제 메일 주소로 만든 계정(= 교사 계정)인지 */
    val isMailAccount: Boolean
        get() = auth.currentUser?.email?.endsWith("@$LOGIN_DOMAIN") == false

    val currentEmail: String get() = auth.currentUser?.email ?: ""

    /** 메일 인증을 마쳤는지 서버에 다시 물어본다. 마쳤다면 보안 규칙이 알 수 있도록 로그인 정보를 새로 받는다 */
    suspend fun checkMailVerified(): Boolean {
        val user = auth.currentUser ?: return false
        user.reload().await()
        val verified = auth.currentUser?.isEmailVerified == true
        if (verified) auth.currentUser?.getIdToken(true)?.await()
        return verified
    }

    /** 교사 권한을 쓸 수 있는 계정인지 (교육청 메일 인증 완료) */
    val isVerifiedMailAccount: Boolean
        get() = isMailAccount && auth.currentUser?.isEmailVerified == true

    /** 교사 비밀번호 재설정 메일 (학생 계정은 실제 메일이 없어 불가) */
    suspend fun sendPasswordReset(email: String) {
        auth.setLanguageCode("ko")
        auth.sendPasswordResetEmail(email.trim().lowercase()).await()
    }

    /** 프로필 저장에 실패한 직후, 방금 만든 로그인 계정을 지운다. (같은 아이디로 다시 가입할 수 있게) */
    suspend fun deleteCurrentAuthUser() {
        runCatching { auth.currentUser?.delete()?.await() }
        auth.signOut()
    }

    fun signOut() = auth.signOut()

    /**
     * 회원 탈퇴: 내 작품 전부, 내 프로필, 로그인 계정(아이디)을 삭제한다.
     * 삭제 후에는 같은 아이디로 다시 가입할 수 있다.
     * 본인 확인을 위해 비밀번호를 다시 확인한다. (Firebase 는 최근 로그인한 경우에만 계정 삭제를 허용함)
     */
    suspend fun deleteAccount(password: String) {
        val user = auth.currentUser ?: error("로그인 상태가 아닙니다.")
        val email = user.email ?: error("계정 정보를 찾을 수 없습니다.")
        user.reauthenticate(EmailAuthProvider.getCredential(email, password)).await()

        val uid = user.uid
        val mine = submissions.whereEqualTo("uid", uid).get(Source.SERVER).await()
        val myReports = reports.whereEqualTo("reporterUid", uid).get(Source.SERVER).await()
        val batch = db.batch()
        mine.documents.forEach { batch.delete(it.reference) }
        myReports.documents.forEach { batch.delete(it.reference) }
        batch.delete(users.document(uid))
        batch.commit().await()

        user.delete().await()
        auth.signOut()
    }

    /** 학생은 아이디, 교사는 메일 주소 전체 */
    fun loginIdOfCurrentUser(): String {
        val email = auth.currentUser?.email ?: return ""
        return if (email.endsWith("@$LOGIN_DOMAIN")) email.substringBefore('@') else email
    }

    /**
     * 프로필 생성. 교사는 서버 보안 규칙이 교육청 메일 인증 여부와
     * 메일 주소의 교육청이 학교의 교육청과 같은지 확인한다. (아니면 PERMISSION_DENIED)
     */
    suspend fun createProfile(
        role: String,
        school: School,
        grade: Int,
        classNum: Int,
        group: Int,
        name: String,
    ) {
        val uid = currentUid ?: error("로그인 상태가 아닙니다.")
        val data = hashMapOf<String, Any>(
            "loginId" to loginIdOfCurrentUser(),
            "role" to role,
            "schoolCode" to school.code,
            "schoolName" to school.name,
            "officeCode" to school.officeCode,
            "grade" to grade,
            "classNum" to classNum,
            "group" to group,
            "name" to name.trim(),
            "createdAt" to FieldValue.serverTimestamp(),
        )
        users.document(uid).set(data).await()
    }

    /** 일반인 프로필: 아이디만 기록한다 (학교, 이름 없음) */
    suspend fun createGeneralProfile() {
        val uid = currentUid ?: error("로그인 상태가 아닙니다.")
        users.document(uid).set(
            hashMapOf<String, Any>(
                "loginId" to loginIdOfCurrentUser(),
                "role" to Roles.GENERAL,
                "createdAt" to FieldValue.serverTimestamp(),
            )
        ).await()
    }

    suspend fun loadProfile(): Profile? {
        val uid = currentUid ?: return null
        val snap = users.document(uid).get().await()
        if (!snap.exists()) return null
        return snap.toProfile()
    }

    suspend fun updateProfile(group: Int, name: String) {
        val uid = currentUid ?: return
        users.document(uid).update(
            mapOf("group" to group, "name" to name.trim(), "updatedAt" to FieldValue.serverTimestamp())
        ).await()
    }

    /** 학교 기준이 생기기 전에 가입한 계정: 학교를 한 번만 등록할 수 있다 */
    suspend fun setSchool(school: School) {
        val uid = currentUid ?: return
        users.document(uid).update(
            mapOf(
                "schoolCode" to school.code,
                "schoolName" to school.name,
                "officeCode" to school.officeCode,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
    }

    // ---------------- 작품(제출물) ----------------

    /** 작품에 함께 기록하는 작성자 정보. 일반인은 아무와도 공유하지 않으므로 uid 만 기록한다 */
    private fun authorFields(p: Profile): Map<String, Any> =
        if (p.isGeneral) mapOf("uid" to p.uid)
        else mapOf(
            "uid" to p.uid,
            "schoolCode" to p.schoolCode,
            "schoolName" to p.schoolName,
            "grade" to p.grade,
            "classNum" to p.classNum,
            "group" to p.group,
            "authorName" to p.name,
        )

    suspend fun createWork(p: Profile, title: String): String {
        val doc = submissions.document()
        val data = HashMap<String, Any>(authorFields(p))
        data["title"] = title.trim().take(MAX_TITLE_LENGTH)
        data["answers"] = emptyMap<String, String>()
        data["status"] = Status.DRAFT
        // 작성 중에는 비공개. 학생은 제출할 때 공개 여부를 고른다
        data["visibility"] = Visibility.PRIVATE
        data["createdAt"] = FieldValue.serverTimestamp()
        data["updatedAt"] = FieldValue.serverTimestamp()
        // 서버에 저장될 때까지 기다린 뒤 편집 화면을 연다.
        // (기다리지 않으면 편집 화면이 아직 서버에 없는 작품을 읽으려다 '권한 없음' 오류가 난다)
        // 인터넷이 끊겨 오래 걸리면 기기에 기록된 상태로 먼저 연다. 서버 전송은 연결되면 이루어진다.
        val task = doc.set(data)
        withTimeoutOrNull(CREATE_WAIT_MS) { task.await() }
        return doc.id
    }

    /**
     * 작성 중인 내용을 저장한다.
     * submitVisibility 가 주어지면 그 공개 설정으로 제출한다. (학생, 교사)
     * 교사는 submitTargets 로 공유할 반을 함께 정한다.
     */
    suspend fun saveWork(
        p: Profile,
        workId: String,
        title: String,
        answers: Map<String, String>,
        submitVisibility: String? = null,
        submitTargets: List<String>? = null,
    ) {
        val cleaned = answers
            .filterValues { it.isNotBlank() }
            .mapValues { it.value.take(MAX_ANSWER_LENGTH) }
        val data = HashMap<String, Any>(authorFields(p))
        data["title"] = title.trim().take(MAX_TITLE_LENGTH)
        data["answers"] = cleaned
        data["updatedAt"] = FieldValue.serverTimestamp()
        if (submitVisibility != null && !p.isGeneral) {
            data["status"] = Status.SUBMITTED
            data["visibility"] = submitVisibility
            data["submittedAt"] = FieldValue.serverTimestamp()
            if (p.isTeacher) data["targets"] = submitTargets.orEmpty().distinct().sorted()
        }
        submissions.document(workId).update(data).await()
    }

    /** 교사: 제출한 작품의 공개 여부와 공유할 반을 바꾼다 */
    suspend fun setTeacherShare(p: Profile, workId: String, visibility: String, targets: List<String>) {
        val data = HashMap<String, Any>(authorFields(p))
        data["visibility"] = visibility
        data["targets"] = targets.distinct().sorted()
        data["updatedAt"] = FieldValue.serverTimestamp()
        submissions.document(workId).update(data).await()
    }

    /** 제출한 작품의 공개/비공개를 바꾼다 */
    suspend fun setVisibility(p: Profile, workId: String, visibility: String) {
        val data = HashMap<String, Any>(authorFields(p))
        data["visibility"] = visibility
        data["updatedAt"] = FieldValue.serverTimestamp()
        submissions.document(workId).update(data).await()
    }

    suspend fun deleteWork(workId: String) {
        submissions.document(workId).delete().await()
    }

    suspend fun getWork(workId: String): Work? {
        val ref = submissions.document(workId)
        val snap = try {
            ref.get().await()
        } catch (e: Exception) {
            // 방금 만든 작품이 아직 서버에 도착하지 않았거나 인터넷이 끊긴 경우: 기기에 기록된 내용으로 연다
            val cached = runCatching { ref.get(Source.CACHE).await() }.getOrNull()
            if (cached != null && cached.exists()) cached else throw e
        }
        return if (snap.exists()) snap.toWork() else null
    }

    /** 내 작품 (작성 중 + 제출 완료) */
    fun myWorks(uid: String): Flow<Result<List<Work>>> =
        listen(submissions.whereEqualTo("uid", uid))

    /** 같은 학교, 같은 반 친구들이 제출한 공개 작품 */
    fun classWorks(schoolCode: String, grade: Int, classNum: Int): Flow<Result<List<Work>>> =
        listen(
            submissions
                .whereEqualTo("status", Status.SUBMITTED)
                .whereEqualTo("visibility", Visibility.PUBLIC)
                .whereEqualTo("schoolCode", schoolCode)
                .whereEqualTo("grade", grade)
                .whereEqualTo("classNum", classNum)
        )

    /** 학생용: 선생님이 우리 반에 공유한 작품 */
    fun teacherWorksForClass(schoolCode: String, grade: Int, classNum: Int): Flow<Result<List<Work>>> =
        listen(
            submissions
                .whereEqualTo("status", Status.SUBMITTED)
                .whereEqualTo("visibility", Visibility.PUBLIC)
                .whereEqualTo("schoolCode", schoolCode)
                .whereArrayContains("targets", ShareTarget.key(grade, classNum))
        )

    /** 교사용: 우리 학교의 공개 제출 작품 (학년/반 필터는 선택). 비공개 작품은 교사도 볼 수 없다 */
    fun allSubmitted(schoolCode: String, grade: Int?, classNum: Int?): Flow<Result<List<Work>>> {
        var q: Query = submissions
            .whereEqualTo("status", Status.SUBMITTED)
            .whereEqualTo("visibility", Visibility.PUBLIC)
            .whereEqualTo("schoolCode", schoolCode)
        if (grade != null) q = q.whereEqualTo("grade", grade)
        if (classNum != null) q = q.whereEqualTo("classNum", classNum)
        return listen(q)
    }

    // ---------------- 신고 ----------------

    /** 한 학생은 한 작품을 한 번만 신고한다 (문서 id 가 작품 id + 신고한 학생 uid) */
    private fun reportId(workId: String, reporterUid: String) = "${workId}_$reporterUid"

    /**
     * 같은 반 친구의 공개 작품을 신고한다. 신고한 작품은 내 목록에서 보이지 않게 되고,
     * blockAuthor 면 그 친구의 작품이 모두 보이지 않는다. 같은 학교 선생님이 신고 내용을 확인한다.
     */
    suspend fun reportWork(p: Profile, work: Work, reason: String, detail: String, blockAuthor: Boolean) {
        reports.document(reportId(work.id, p.uid)).set(
            mapOf(
                "workId" to work.id,
                "authorUid" to work.uid,
                "reporterUid" to p.uid,
                "schoolCode" to p.schoolCode,
                "grade" to p.grade,
                "classNum" to p.classNum,
                "reason" to reason,
                "detail" to detail.trim().take(MAX_REPORT_DETAIL),
                "blockAuthor" to blockAuthor,
                "createdAt" to FieldValue.serverTimestamp(),
            )
        ).await()
    }

    /** 학생: 내가 신고하거나 숨긴 기록 */
    fun myReports(uid: String): Flow<Result<List<Report>>> =
        listenReports(reports.whereEqualTo("reporterUid", uid))

    /** 학생: 숨김을 모두 풀기 (내 신고도 함께 취소된다) */
    suspend fun withdrawMyReports(uid: String) {
        val snap = reports.whereEqualTo("reporterUid", uid).get(Source.SERVER).await()
        val batch = db.batch()
        snap.documents.forEach { batch.delete(it.reference) }
        batch.commit().await()
    }

    /** 교사: 우리 학교 학생들이 한 신고 */
    fun schoolReports(schoolCode: String): Flow<Result<List<Report>>> =
        listenReports(reports.whereEqualTo("schoolCode", schoolCode))

    /** 교사: 작품 하나에 대한 신고 */
    suspend fun reportsForWork(schoolCode: String, workId: String): List<Report> =
        reports.whereEqualTo("schoolCode", schoolCode).whereEqualTo("workId", workId)
            .get(Source.SERVER).await().documents.map { it.toReport() }

    /** 교사: 작품 하나에 대한 신고를 모두 지운다 (신고 해제, 또는 작품을 삭제한 뒤 정리) */
    suspend fun clearReports(schoolCode: String, workId: String) {
        val snap = reports.whereEqualTo("schoolCode", schoolCode).whereEqualTo("workId", workId)
            .get(Source.SERVER).await()
        if (snap.isEmpty) return
        val batch = db.batch()
        snap.documents.forEach { batch.delete(it.reference) }
        batch.commit().await()
    }

    private fun listenReports(query: Query): Flow<Result<List<Report>>> = callbackFlow {
        val reg = query.addSnapshotListener { snap, err ->
            if (err != null) {
                trySend(Result.failure(err))
            } else if (snap != null) {
                trySend(Result.success(snap.documents.map { it.toReport() }))
            }
        }
        awaitClose { reg.remove() }
    }

    private fun listen(query: Query): Flow<Result<List<Work>>> = callbackFlow {
        val reg = query.addSnapshotListener { snap, err ->
            if (err != null) {
                trySend(Result.failure(err))
            } else if (snap != null) {
                trySend(Result.success(snap.documents.map { it.toWork() }))
            }
        }
        awaitClose { reg.remove() }
    }

    // ---------------- 변환 ----------------

    private fun DocumentSnapshot.toProfile() = Profile(
        uid = id,
        loginId = getString("loginId") ?: "",
        role = getString("role") ?: Roles.STUDENT,
        grade = getLong("grade")?.toInt() ?: 0,
        classNum = getLong("classNum")?.toInt() ?: 0,
        group = getLong("group")?.toInt() ?: 0,
        name = getString("name") ?: "",
        schoolCode = getString("schoolCode") ?: "",
        schoolName = getString("schoolName") ?: "",
        officeCode = getString("officeCode") ?: "",
    )

    private fun DocumentSnapshot.toReport() = Report(
        id = id,
        workId = getString("workId") ?: "",
        authorUid = getString("authorUid") ?: "",
        reporterUid = getString("reporterUid") ?: "",
        schoolCode = getString("schoolCode") ?: "",
        reason = getString("reason") ?: "other",
        detail = getString("detail") ?: "",
        blockAuthor = getBoolean("blockAuthor") ?: false,
        createdAt = getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate(),
    )

    private fun DocumentSnapshot.toWork(): Work {
        val behavior = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
        @Suppress("UNCHECKED_CAST")
        val rawAnswers = get("answers") as? Map<String, Any?> ?: emptyMap()
        return Work(
            id = id,
            uid = getString("uid") ?: "",
            schoolCode = getString("schoolCode") ?: "",
            grade = getLong("grade")?.toInt() ?: 0,
            classNum = getLong("classNum")?.toInt() ?: 0,
            group = getLong("group")?.toInt() ?: 0,
            authorName = getString("authorName") ?: "",
            title = getString("title") ?: "",
            answers = rawAnswers.mapNotNull { (k, v) -> (v as? String)?.let { k to it } }.toMap(),
            status = getString("status") ?: Status.DRAFT,
            createdAt = getTimestamp("createdAt", behavior)?.toDate(),
            updatedAt = getTimestamp("updatedAt", behavior)?.toDate(),
            submittedAt = getTimestamp("submittedAt", behavior)?.toDate(),
            visibility = getString("visibility") ?: "",
            targets = (get("targets") as? List<*>)?.filterIsInstance<String>() ?: emptyList(),
        )
    }

    // ---------------- 오류 메시지 ----------------

    fun friendlyError(e: Throwable): String = when (e) {
        is FirebaseAuthUserCollisionException -> "이미 사용 중인 아이디(메일)입니다."
        is FirebaseTooManyRequestsException -> "요청이 너무 많습니다. 잠시 뒤에 다시 시도해 주세요."
        is FirebaseAuthWeakPasswordException -> "비밀번호는 6자 이상으로 정해 주세요."
        is FirebaseAuthInvalidUserException,
        is FirebaseAuthInvalidCredentialsException -> "아이디 또는 비밀번호가 맞지 않습니다."
        is FirebaseNetworkException -> "인터넷 연결을 확인해 주세요."
        is FirebaseFirestoreException -> when (e.code) {
            FirebaseFirestoreException.Code.PERMISSION_DENIED -> "권한이 없습니다. 계정 정보를 확인해 주세요."
            FirebaseFirestoreException.Code.UNAVAILABLE -> "서버에 연결할 수 없습니다. 인터넷 연결을 확인해 주세요."
            else -> "오류가 발생했습니다. (${e.code.name})"
        }
        else -> e.message ?: "알 수 없는 오류가 발생했습니다."
    }

    fun isPermissionDenied(e: Throwable): Boolean =
        e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
}
