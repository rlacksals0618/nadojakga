package com.nadojakga.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nadojakga.app.data.School
import com.nadojakga.app.data.SchoolSearch
import kotlinx.coroutines.launch

/**
 * 학교 고르기: 지역 + 학교 이름으로 나이스(교육부 학교 정보)에서 검색한 뒤, 목록에서 눌러서 고른다.
 * 직접 입력한 글자를 그대로 저장하지 않으므로, 띄어쓰기나 오타로 다른 학교가 되는 일이 없다.
 */
@Composable
fun SchoolPicker(
    selected: School?,
    onSelect: (School?) -> Unit,
    /** 고를 수 있는 시도교육청을 제한할 때 (교사: 인증한 메일의 교육청만) */
    onlyOffices: List<String>? = null,
) {
    if (selected != null) {
        SelectedSchool(selected, onChange = { onSelect(null) })
        return
    }

    // 지역 목록: (교육청 코드 또는 null=전국, 표시 이름)
    val offices: List<Pair<String?, String>> =
        if (onlyOffices.isNullOrEmpty()) listOf<Pair<String?, String>>(null to "전국") + SchoolSearch.offices
        else SchoolSearch.offices.filter { it.first in onlyOffices }
    var officeIndex by remember(onlyOffices) { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }
    val results = remember { mutableStateListOf<School>() }
    var total by remember { mutableIntStateOf(-1) } // -1 = 아직 검색 안 함
    var page by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(false) }
    var loadingMore by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    val officeOptions = offices.map { it.second }
    val officeCode = offices.getOrNull(officeIndex)?.first

    fun load(next: Boolean) {
        val q = SchoolSearch.normalize(query)
        if (q.length < 2) {
            error = "학교 이름을 두 글자 이상 입력해 주세요."
            return
        }
        if (loading) return
        error = null
        loading = true
        loadingMore = next
        val p = if (next) page + 1 else 1
        scope.launch {
            try {
                val r = SchoolSearch.search(q, officeCode, p)
                if (!next) results.clear()
                results.addAll(r.schools.filter { s -> results.none { it.code == s.code } })
                total = r.total
                page = p
            } catch (e: Exception) {
                error = "학교 정보를 불러오지 못했습니다. 인터넷 연결을 확인해 주세요."
            } finally {
                loading = false
            }
        }
    }

    Column {
        FilterBox(
            "지역", officeOptions[officeIndex], officeOptions,
            { officeIndex = it; total = -1; results.clear() },
            Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppTextField(
                query, { query = it }, "학교 이름",
                Modifier.weight(1f),
                placeholder = "예) 가락중",
                maxLength = 30,
            )
            Spacer(Modifier.width(8.dp))
            PrimaryButton("검색", onClick = { load(next = false) }, loading = loading && !loadingMore)
        }
        Text(
            "띄어쓰기는 무시하고 검색합니다. 이름 일부만 넣어도 됩니다. 검색 결과에서 우리 학교를 눌러 고르세요.",
            style = MaterialTheme.typography.bodySmall,
            color = Palette.TextSub,
            modifier = Modifier.padding(top = 6.dp),
        )
        ErrorText(error)

        if (total == 0) {
            Text(
                "검색 결과가 없습니다. 지역과 학교 이름을 확인해 주세요.",
                style = MaterialTheme.typography.bodySmall,
                color = Palette.Red,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        if (results.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                results.forEach { s -> SchoolRow(s) { onSelect(s) } }
            }
            if (page * SchoolSearch.pageSize < total) {
                Spacer(Modifier.height(6.dp))
                TextButton(onClick = { load(next = true) }, enabled = !loading, modifier = Modifier.fillMaxWidth()) {
                    Text(if (loadingMore) "불러오는 중..." else "결과 더 보기", color = Palette.Blue)
                }
            }
        }
    }
}

@Composable
private fun SchoolRow(school: School, onClick: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Palette.White, SquareShape)
            .border(1.dp, Palette.BlueLine, SquareShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Text(school.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
        Text(
            school.address.ifBlank { school.officeName },
            style = MaterialTheme.typography.bodySmall,
            color = Palette.TextSub,
        )
    }
}

@Composable
private fun SelectedSchool(school: School, onChange: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(Palette.BlueLight, SquareShape)
            .border(1.dp, Palette.Blue, SquareShape)
            .padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("선택한 학교", style = MaterialTheme.typography.bodySmall, color = Palette.TextSub)
            Text(school.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, color = Palette.BlueDark)
            Text(
                school.address.ifBlank { school.officeName },
                style = MaterialTheme.typography.bodySmall,
                color = Palette.TextSub,
            )
        }
        TextButton(onClick = onChange) { Text("다시 고르기", color = Palette.Blue) }
    }
}
