package com.nadojakga.app.ui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.annotation.RequiresApi
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.nadojakga.app.data.WorkExport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File

private const val PKG_KAKAO = "com.kakao.talk"
private const val PKG_GMAIL = "com.google.android.gm"
private const val SAVE_FOLDER = "나도작가"

/**
 * 내 작품을 PDF 로 정리해 공유한다.
 * 1) "PDF 파일을 만들어 내 폴더에 저장해도 될까요?" 확인
 * 2) 휴대폰 [다운로드/나도작가] 폴더에 저장
 * 3) 저장한 PDF 를 카카오톡 / Gmail / 다른 앱으로 보내기
 * answers 는 화면에 지금 보이는 내용 그대로 (아직 저장 전인 내용 포함)
 */
@Composable
fun ShareDialog(
    title: String,
    author: String?,
    answers: Map<String, String>,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val fileName = remember(title) { WorkExport.fileName(title, "pdf") }
    val blocks = remember(title, author, answers) { WorkExport.blocks(title, author, answers) }

    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    /** 저장을 마친 뒤: 보내기에 쓸 PDF (앱 임시 폴더) 와 저장 위치 안내 */
    var shareFile by remember { mutableStateOf<File?>(null) }
    var savedWhere by remember { mutableStateOf<String?>(null) }

    /** PDF 를 만들어 공유용 임시 파일로 두고, 바이트를 돌려준다 */
    suspend fun buildPdf(): ByteArray = withContext(Dispatchers.IO) {
        val bytes = ByteArrayOutputStream().also { WorkExport.writePdf(blocks, it) }.toByteArray()
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val f = File(dir, fileName)
        f.writeBytes(bytes)
        shareFile = f
        bytes
    }

    // 안드로이드 9 이하: 저장 위치를 사용자가 직접 고른다
    val saveAs = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri: Uri? ->
        val f = shareFile
        if (uri == null || f == null) {
            busy = false
            if (uri == null) shareFile = null // 취소하면 처음 확인 화면으로
            return@rememberLauncherForActivityResult
        }
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(f.readBytes()) }
                        ?: throw IllegalStateException("파일을 열 수 없습니다.")
                }
                savedWhere = "고른 폴더에 저장했습니다.\n$fileName"
            } catch (e: Exception) {
                error = "저장하지 못했습니다. (${e.message ?: "알 수 없는 오류"})"
                shareFile = null
            } finally {
                busy = false
            }
        }
    }

    fun makeAndSave() {
        busy = true; error = null
        scope.launch {
            try {
                val bytes = buildPdf()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    withContext(Dispatchers.IO) { saveToDownloads(context, fileName, bytes) }
                    savedWhere = "휴대폰 [다운로드 > $SAVE_FOLDER] 폴더에 저장했습니다.\n$fileName"
                    busy = false
                } else {
                    saveAs.launch(fileName) // 결과는 위 saveAs 에서 처리
                }
            } catch (e: Exception) {
                error = "PDF 를 만들지 못했습니다. (${e.message ?: "알 수 없는 오류"})"
                shareFile = null
                busy = false
            }
        }
    }

    fun send(pkg: String?, appName: String?) {
        val f = shareFile ?: return
        error = null
        try {
            val uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", f)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_SUBJECT, "[나도작가] " + title.ifBlank { "제목 없음" })
                putExtra(Intent.EXTRA_STREAM, uri)
                clipData = ClipData.newRawUri(f.name, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                if (pkg == PKG_GMAIL) putExtra(Intent.EXTRA_TEXT, "나도작가에서 작성한 이야기 구상을 보냅니다.")
            }
            if (pkg != null) {
                intent.setPackage(pkg)
                try {
                    context.startActivity(intent)
                } catch (_: ActivityNotFoundException) {
                    error = "$appName 앱이 이 휴대폰에 설치되어 있지 않습니다. [다른 앱으로 보내기]를 이용해 주세요."
                }
            } else {
                context.startActivity(Intent.createChooser(intent, "보낼 앱 고르기"))
            }
        } catch (e: Exception) {
            error = "보내지 못했습니다. (${e.message ?: "알 수 없는 오류"})"
        }
    }

    val saved = savedWhere != null

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        shape = SquareShape,
        containerColor = Palette.White,
        title = {
            Text(if (saved) "PDF 보내기" else "PDF 파일 만들기", style = MaterialTheme.typography.titleMedium)
        },
        text = {
            Column {
                if (!saved) {
                    // 1단계: 저장해도 되는지 묻기
                    Text(
                        "이 작품을 PDF 파일로 정리해서 내 휴대폰 폴더에 저장해도 될까요?",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
                            "저장 위치: 다운로드 > $SAVE_FOLDER\n파일 이름: $fileName"
                        else "다음 화면에서 저장할 폴더를 고릅니다.\n파일 이름: $fileName",
                        style = MaterialTheme.typography.bodySmall,
                        color = Palette.TextSub,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                    Text(
                        "저장한 뒤 카카오톡이나 Gmail로 보낼 수 있습니다.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Palette.TextSub,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                    if (busy) {
                        Text("PDF 를 만드는 중...", style = MaterialTheme.typography.bodySmall, color = Palette.Blue,
                            modifier = Modifier.padding(top = 10.dp))
                    }
                } else {
                    // 2단계: 저장 완료 + 보내기
                    Text(savedWhere!!, style = MaterialTheme.typography.bodySmall, color = Palette.Green)
                    Spacer(Modifier.height(14.dp))
                    PrimaryButton("카카오톡으로 보내기", { send(PKG_KAKAO, "카카오톡") }, Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    PrimaryButton("Gmail로 보내기", { send(PKG_GMAIL, "Gmail") }, Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    SecondaryButton("다른 앱으로 보내기", { send(null, null) }, Modifier.fillMaxWidth())
                }
                ErrorText(error)
            }
        },
        confirmButton = {
            if (!saved) {
                TextButton(enabled = !busy, onClick = { makeAndSave() }) {
                    Text("저장하기", color = Palette.Blue, fontWeight = FontWeight.Bold)
                }
            } else {
                TextButton(onClick = onDismiss) { Text("닫기", color = Palette.TextSub) }
            }
        },
        dismissButton = {
            if (!saved) {
                TextButton(enabled = !busy, onClick = onDismiss) { Text("취소", color = Palette.TextSub) }
            }
        },
    )
}

/** 안드로이드 10 이상: [다운로드/나도작가] 폴더에 저장 (권한 요청 없이 가능). 같은 이름이 있으면 자동으로 (1) 등이 붙는다 */
@RequiresApi(Build.VERSION_CODES.Q)
private fun saveToDownloads(context: Context, fileName: String, bytes: ByteArray) {
    val resolver = context.contentResolver
    val values = ContentValues().apply {
        put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
        put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf")
        put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/" + SAVE_FOLDER)
        put(MediaStore.MediaColumns.IS_PENDING, 1)
    }
    val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
        ?: throw IllegalStateException("다운로드 폴더에 파일을 만들 수 없습니다.")
    try {
        resolver.openOutputStream(uri)?.use { it.write(bytes) }
            ?: throw IllegalStateException("파일을 열 수 없습니다.")
        values.clear()
        values.put(MediaStore.MediaColumns.IS_PENDING, 0)
        resolver.update(uri, values, null, null)
    } catch (e: Exception) {
        runCatching { resolver.delete(uri, null, null) }
        throw e
    }
}
