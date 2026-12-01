package com.ryujini.jinijanggi.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ryujini.jinijanggi.BuildConfig
import com.ryujini.jinijanggi.engine.AiEngineKind
import com.ryujini.jinijanggi.model.ModelShare
import com.ryujini.jinijanggi.model.ModelStore
import com.ryujini.jinijanggi.game.GameController
import com.ryujini.jinijanggi.game.Kind
import com.ryujini.jinijanggi.game.Side
import com.ryujini.jinijanggi.update.ReleaseInfo
import com.ryujini.jinijanggi.update.UpdateChecker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * 대국 중에 여는 설정.
 * 화면 테마(다크·일반·클래식), 장기판·장기알 테마, 착수음 종류, 소리·배경음악을
 * 그 자리에서 바꿉니다. 고른 값은 모두 저장되어 앱을 껐다 켜도 그대로입니다.
 *
 * v1.0.6 에서 두 가지가 더 붙었습니다.
 *  - AI 엔진: 무료 온디바이스 · 온디바이스 Gemma 4(다른 지니 앱과 모델 공유) · Google Gemini(내 키 입력칸)
 *  - 업데이트: GitHub 최신 릴리스 확인 → APK 내려받기 → 설치 화면
 */
@Composable
fun SettingsDialog(
    game: GameController,
    onClose: () -> Unit,
    onOpenInfo: () -> Unit,
    onReset: () -> Unit = {}
) {
    var askReset by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onClose,
        containerColor = Ink.card,
        titleContentColor = Ink.cream,
        title = {
            Text(
                "설정",
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Label("화면 테마")
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AppThemeMode.entries.forEach { mode ->
                        ThemeModeCard(
                            mode = mode,
                            selected = game.theme == mode,
                            modifier = Modifier.weight(1f)
                        ) { game.selectTheme(mode) }
                    }
                }

                Spacer(Modifier.height(14.dp))
                Label("장기판 테마")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BoardStyle.entries.forEach { style ->
                        BoardThemeCard(
                            style = style,
                            selected = game.boardStyle == style,
                            modifier = Modifier.weight(1f)
                        ) { game.selectBoardStyle(style) }
                    }
                }

                Spacer(Modifier.height(14.dp))
                Label("장기알 테마")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PieceStyle.entries.forEach { style ->
                        PieceThemeCard(
                            style = style,
                            selected = game.pieceStyle == style,
                            modifier = Modifier.weight(1f)
                        ) { game.selectPieceStyle(style) }
                    }
                }

                Spacer(Modifier.height(14.dp))
                Label("착수음")
                Text(
                    "알을 놓을 때 나는 소리 · 눌러서 미리 들어보세요",
                    color = Ink.muted,
                    fontSize = 11.sp
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PieceSound.entries.forEach { style ->
                        SoundCard(
                            style = style,
                            selected = game.pieceSound == style,
                            modifier = Modifier.weight(1f)
                        ) {
                            game.selectPieceSound(style)
                            SoundFx.preview(style)
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                Label("소리")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("착수 효과음 · 장군 · 초읽기", color = Ink.cream, fontSize = 13.sp)
                        Text(
                            "끄면 대국 소리만 조용해집니다",
                            color = Ink.muted,
                            fontSize = 11.sp
                        )
                    }
                    Switch(
                        checked = game.soundOn,
                        onCheckedChange = { game.setSoundEnabled(it) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Ink.onAccent,
                            checkedTrackColor = Ink.gold,
                            uncheckedThumbColor = Ink.muted,
                            uncheckedTrackColor = Ink.nightSoft
                        )
                    )
                }

                Spacer(Modifier.height(10.dp))
                Label("배경음악")
                Text(
                    "퍼블릭 도메인 클래식 · 기본값은 없음",
                    color = Ink.muted,
                    fontSize = 11.sp
                )
                Spacer(Modifier.height(6.dp))
                val tracks = MusicPlayer.Track.entries.toList()
                tracks.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pair.forEach { track ->
                            BgmCard(
                                track = track,
                                selected = game.bgm == track,
                                modifier = Modifier.weight(1f)
                            ) { game.selectBgm(track) }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(6.dp))
                }

                Spacer(Modifier.height(10.dp))
                Label("크리스마스")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("🎄 크리스마스 캐롤 (12/24~25)", color = Ink.cream, fontSize = 13.sp)
                        Text(
                            "크리스마스 이브·크리스마스에는 배경음악 대신 캐럴이 흐릅니다",
                            color = Ink.muted,
                            fontSize = 11.sp,
                            lineHeight = 15.sp
                        )
                    }
                    Switch(
                        modifier = Modifier.testTag("christmasSwitch"),
                        checked = game.christmasCarol,
                        onCheckedChange = { game.setChristmasCarolEnabled(it) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Ink.onAccent,
                            checkedTrackColor = Ink.gold,
                            uncheckedThumbColor = Ink.muted,
                            uncheckedTrackColor = Ink.nightSoft
                        )
                    )
                }

                Spacer(Modifier.height(6.dp))
                AiEngineSection(game)

                Spacer(Modifier.height(14.dp))
                UpdateSection()

                Spacer(Modifier.height(4.dp))
                TextButton(onClick = onOpenInfo) {
                    Text("규칙 · 정보 · 라이선스", color = Ink.gold, fontSize = 12.sp)
                }

                Spacer(Modifier.height(10.dp))
                Label("초기화")
                Text(
                    "자동 급수 잠금·대국 이력·진행 중인 대국·보상 진행도까지, 저장된 모든 기록과 메모를 지웁니다.",
                    color = Ink.muted,
                    fontSize = 11.sp,
                    lineHeight = 15.sp
                )
                Spacer(Modifier.height(4.dp))
                TextButton(
                    onClick = { askReset = true },
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
                ) {
                    Text("전체 초기화", color = Color(0xFFE38C8A), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onClose) { Text("닫기", color = Ink.gold) }
        }
    )

    if (askReset) {
        AlertDialog(
            onDismissRequest = { askReset = false },
            containerColor = Ink.card,
            titleContentColor = Ink.cream,
            title = {
                Text(
                    "전체 초기화할까요?",
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    "자동 급수 잠금과 승패, 대국 이력(기보), 진행 중인 대국, 5승 보상 진행도가 모두 지워집니다.\n" +
                        "지운 기록은 되돌릴 수 없습니다.",
                    color = Ink.muted,
                    fontSize = 12.sp,
                    lineHeight = 18.sp
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    askReset = false
                    game.resetAll()
                    onReset()
                }) {
                    Text("초기화", color = Color(0xFFE38C8A), fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { askReset = false }) { Text("취소", color = Ink.muted) }
            }
        )
    }
}

/* ------------------------------------------------------------ AI 엔진 */

@Composable
private fun AiEngineSection(game: GameController) {
    Label("AI 엔진")
    Text(
        "상대를 두는 AI — 폰 안에서 두거나, Google Gemini 를 씁니다",
        color = Ink.muted,
        fontSize = 11.sp
    )
    Spacer(Modifier.height(6.dp))
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        AiEngineKind.entries.forEach { kind ->
            EngineCard(
                kind = kind,
                selected = game.aiEngine == kind
            ) { game.selectAiEngine(kind) }
        }
    }

    when (game.aiEngine) {
        AiEngineKind.ON_DEVICE_FREE -> {
            Spacer(Modifier.height(6.dp))
            Text(
                "Fairy-Stockfish 가 폰 안에서 바로 둡니다 · 인터넷 필요 없음",
                color = Ink.muted,
                fontSize = 11.sp
            )
        }

        AiEngineKind.ON_DEVICE_GEMMA -> {
            Spacer(Modifier.height(6.dp))
            GemmaModelPanel(game)
        }

        AiEngineKind.GEMINI -> {
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = game.geminiKey,
                onValueChange = { game.updateGeminiKey(it) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("Gemini API 키 (선택)", fontSize = 11.sp) },
                placeholder = {
                    Text(
                        if (game.hasBuiltInGeminiKey) "비워 두면 내장 키를 씁니다" else "내장 키가 없어 직접 넣어야 합니다",
                        fontSize = 11.sp
                    )
                },
                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 11.sp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Ink.cream,
                    unfocusedTextColor = Ink.cream,
                    focusedBorderColor = Ink.gold,
                    unfocusedBorderColor = Ink.chipBorder,
                    focusedLabelColor = Ink.gold,
                    unfocusedLabelColor = Ink.muted,
                    cursorColor = Ink.gold
                )
            )
            Spacer(Modifier.height(4.dp))
            Text(
                when {
                    game.geminiKey.isNotBlank() -> "내 키를 씁니다 (${game.geminiKey.trim().take(4)}…) · 인터넷 필요"
                    game.hasBuiltInGeminiKey -> "내장 키를 씁니다 · 인터넷 필요"
                    else -> "내장 키가 비어 있습니다 · 내 키를 넣어 주세요"
                },
                color = Ink.muted,
                fontSize = 10.sp
            )
            Text(
                "Gemini 응답이 없거나 잘못되면 무료 엔진으로 자동으로 넘어갑니다.",
                color = Ink.muted.copy(alpha = 0.8f),
                fontSize = 10.sp
            )
        }
    }

    if (game.engineNotice.isNotEmpty()) {
        Spacer(Modifier.height(4.dp))
        Text(
            game.engineNotice,
            color = Ink.gold.copy(alpha = 0.9f),
            fontSize = 10.sp
        )
    }
}

/** 엔진 하나를 고르는 카드 — 이름과 설명이 함께 보입니다. */
@Composable
private fun EngineCard(kind: AiEngineKind, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (selected) Ink.selectedFill else Ink.chipFill)
            .border(
                BorderStroke(if (selected) 1.4.dp else 1.dp, if (selected) Ink.gold else Ink.chipBorder),
                shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 7.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                kind.label,
                color = if (selected) Ink.cream else Ink.muted,
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
            )
            Spacer(Modifier.width(6.dp))
            Text(
                kind.note,
                color = if (selected) Ink.gold else Ink.muted.copy(alpha = 0.65f),
                fontSize = 9.sp
            )
            if (selected) {
                Spacer(Modifier.weight(1f))
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(Ink.gold)
                )
            }
        }
        Text(
            kind.detail,
            color = Ink.muted.copy(alpha = if (selected) 0.95f else 0.7f),
            fontSize = 9.sp,
            lineHeight = 12.sp
        )
    }
}


/* ------------------------------------------------------------ 온디바이스 Gemma 4 모델 */

/**
 * 온디바이스 Gemma 4 모델 관리.
 *
 * 한 번만 내려받으면(`filesDir/models/gemma4.task`) 같은 서명 키의 다른 지니 앱과 나눠 씁니다.
 * 다른 앱이 먼저 받아 뒀다면 그쪽에서 그대로 복사해 오고, 기기에 받아 둔 파일을 직접 불러올 수도 있습니다.
 */
@Composable
private fun GemmaModelPanel(game: GameController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember { ModelStore(context) }
    var busy by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf(0L to -1L) }
    var message by remember { mutableStateOf("") }
    var url by remember { mutableStateOf(ModelStore.DEFAULT_URL) }

    fun refresh() = game.refreshGemmaStatus()

    fun runJob(label: String, block: () -> java.io.File) {
        if (busy) return
        busy = true
        progress = 0L to -1L
        message = ""
        scope.launch {
            val result = runCatching { withContext(Dispatchers.IO) { block() } }
            busy = false
            message = if (result.isSuccess) {
                "$label 완료 · ${store.status().sizeLabel}"
            } else {
                "$label 실패 · ${result.exceptionOrNull()?.message ?: "알 수 없는 오류"}"
            }
            refresh()
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runJob("기기 파일에서 불러오기") {
            val input = context.contentResolver.openInputStream(uri)
                ?: throw java.io.IOException("파일을 열지 못했습니다")
            store.importFrom(input) { done, total -> progress = done to total }
        }
    }

    // 모델 상태
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            "모델: ${game.gemmaStatus.summary}",
            modifier = Modifier.weight(1f),
            color = if (game.gemmaStatus.ready) Color(0xFF6FE0C0) else Ink.muted,
            fontSize = 11.sp
        )
        TextButton(onClick = { refresh() }) {
            Text("다시 확인", color = Ink.gold, fontSize = 11.sp)
        }
    }

    if (busy) {
        val (done, total) = progress
        val percent = if (total > 0) (done * 100 / total) else null
        Text(
            when {
                percent != null -> "받는 중… $percent% (${done / 1_048_576}MB / ${total / 1_048_576}MB)"
                done > 0 -> "받는 중… ${done / 1_048_576}MB"
                else -> "준비 중…"
            },
            color = Ink.gold,
            fontSize = 11.sp
        )
        Spacer(Modifier.height(3.dp))
        if (total > 0) {
            LinearProgressIndicator(
                progress = { (done.toFloat() / total).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth(),
                color = Ink.gold,
                trackColor = Ink.chipBorder
            )
        } else {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth(),
                color = Ink.gold,
                trackColor = Ink.chipBorder
            )
        }
    }

    if (message.isNotEmpty()) {
        Spacer(Modifier.height(3.dp))
        Text(message, color = Ink.muted, fontSize = 10.sp)
    }

    if (!game.gemmaStatus.ready) {
        val shared = game.sharedStatus
        if (shared != null && shared.ready) {
            Spacer(Modifier.height(4.dp))
            Text(
                "다른 지니 앱이 나눠 줄 모델이 있습니다 (${shared.sizeLabel})",
                color = Color(0xFF6FE0C0),
                fontSize = 10.sp
            )
            TextButton(
                onClick = {
                    runJob("다른 지니 앱에서 가져오기") {
                        val authority = game.sharedFrom.ifEmpty {
                            ModelShare.findShared(context, "com.ryujini.jinijanggi.modelshare")?.first
                                ?: throw java.io.IOException("나눠 줄 앱을 찾지 못했습니다")
                        }
                        ModelShare.import(context, authority, store) { done, total -> progress = done to total }
                    }
                },
                contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
            ) {
                Text("지금 가져오기", color = Ink.gold, fontSize = 11.sp)
            }
        }

        Spacer(Modifier.height(4.dp))
        Text(
            "처음 한 번만 내려받으면(약 555MB) 같은 서명 키의 다른 지니 앱과 함께 씁니다.",
            color = Ink.muted.copy(alpha = 0.85f),
            fontSize = 10.sp
        )
        OutlinedTextField(
            value = url,
            onValueChange = { url = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text("모델 주소", fontSize = 10.sp) },
            textStyle = androidx.compose.ui.text.TextStyle(fontSize = 10.sp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Ink.cream,
                unfocusedTextColor = Ink.muted,
                focusedBorderColor = Ink.gold,
                unfocusedBorderColor = Ink.chipBorder,
                focusedLabelColor = Ink.gold,
                unfocusedLabelColor = Ink.muted,
                cursorColor = Ink.gold
            )
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(
                onClick = {
                    runJob("모델 내려받기") { store.download(url.trim()) { done, total -> progress = done to total } }
                },
                contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
            ) {
                Text("내려받기", color = Ink.gold, fontSize = 11.sp)
            }
            Spacer(Modifier.width(8.dp))
            TextButton(
                onClick = { picker.launch(arrayOf("*/*")) },
                contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
            ) {
                Text("기기에 받은 파일 불러오기", color = Ink.muted, fontSize = 11.sp)
            }
        }
    } else {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "다른 지니 앱(브라우저·자막·포토)도 이 모델을 함께 씁니다.",
                modifier = Modifier.weight(1f),
                color = Ink.muted.copy(alpha = 0.85f),
                fontSize = 10.sp
            )
            TextButton(
                onClick = { store.delete(); message = "모델을 지웠습니다"; refresh() },
                contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
            ) {
                Text("삭제", color = Color(0xFFE38C8A), fontSize = 11.sp)
            }
        }
    }

    Spacer(Modifier.height(2.dp))
    Text(
        "Gemma 4 가 응답하지 않거나 모델이 맞지 않으면 대국은 무료 엔진으로 안전하게 이어집니다.",
        color = Ink.muted.copy(alpha = 0.8f),
        fontSize = 10.sp
    )
}

/* ------------------------------------------------------------ 업데이트 */

/** 업데이트 확인 단계. */
private sealed interface UpdatePhase {
    data object Idle : UpdatePhase
    data object Checking : UpdatePhase
    data class Latest(val version: String) : UpdatePhase
    data class Available(val release: ReleaseInfo) : UpdatePhase
    data class Downloading(val done: Long, val total: Long) : UpdatePhase
    data class Ready(val version: String, val file: File) : UpdatePhase
    data class NeedPermission(val version: String, val file: File) : UpdatePhase
    data class Failed(val message: String) : UpdatePhase
}

@Composable
private fun UpdateSection() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var phase by remember { mutableStateOf<UpdatePhase>(UpdatePhase.Idle) }

    fun install(file: File, version: String) {
        if (!UpdateChecker.canInstall(context)) {
            phase = UpdatePhase.NeedPermission(version, file)
            runCatching { context.startActivity(UpdateChecker.installSettingsIntent(context)) }
            return
        }
        val opened = runCatching { context.startActivity(UpdateChecker.installIntent(context, file)) }.isSuccess
        phase = if (opened) UpdatePhase.Ready(version, file)
        else UpdatePhase.Failed("설치 화면을 열지 못했습니다 · releases 페이지에서 직접 받아 주세요")
    }

    fun download(release: ReleaseInfo) {
        phase = UpdatePhase.Downloading(0L, -1L)
        scope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    UpdateChecker.download(context, release) { done, total ->
                        phase = UpdatePhase.Downloading(done, total)
                    }
                }
            }
            val file = result.getOrNull()
            if (file == null) {
                phase = UpdatePhase.Failed("내려받지 못했습니다 · 인터넷 연결을 확인해 주세요")
            } else {
                install(file, release.version)
            }
        }
    }

    fun check() {
        phase = UpdatePhase.Checking
        scope.launch {
            val result = runCatching { withContext(Dispatchers.IO) { UpdateChecker.fetchLatest() } }
            val release = result.getOrNull()
            phase = when {
                release == null -> UpdatePhase.Failed("업데이트 정보를 확인하지 못했습니다 · 인터넷 연결을 확인해 주세요")
                !UpdateChecker.isNewer(release.version, BuildConfig.VERSION_NAME) ->
                    UpdatePhase.Latest(BuildConfig.VERSION_NAME)
                release.apkUrl == null -> UpdatePhase.Failed("새 버전 ${release.version} 이 있지만 APK 가 없습니다")
                else -> UpdatePhase.Available(release)
            }
        }
    }

    Label("업데이트")
    Text(
        "지금 버전 v${BuildConfig.VERSION_NAME} (versionCode ${BuildConfig.VERSION_CODE})",
        color = Ink.muted,
        fontSize = 11.sp
    )
    Spacer(Modifier.height(6.dp))

    when (val p = phase) {
        UpdatePhase.Idle -> TextButton(onClick = { check() }, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
            Text("업데이트 확인", color = Ink.gold, fontSize = 12.sp)
        }

        UpdatePhase.Checking -> Text("최신 버전을 확인하는 중…", color = Ink.gold, fontSize = 11.sp)

        is UpdatePhase.Latest -> Row(verticalAlignment = Alignment.CenterVertically) {
            Text("최신 버전입니다 (v${p.version})", color = Color(0xFF6FE0C0), fontSize = 11.sp)
            TextButton(onClick = { check() }) {
                Text("다시 확인", color = Ink.muted, fontSize = 11.sp)
            }
        }

        is UpdatePhase.Available -> Column {
            Text("새 버전 v${p.release.version} 이 있습니다", color = Ink.gold, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Text(
                "내려받아 설치하면 대국 기록·설정은 그대로 남습니다.",
                color = Ink.muted,
                fontSize = 10.sp
            )
            Row {
                TextButton(onClick = { download(p.release) }, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
                    Text("내려받아 설치", color = Ink.gold, fontSize = 12.sp)
                }
                Spacer(Modifier.width(10.dp))
                TextButton(onClick = { phase = UpdatePhase.Idle }) {
                    Text("나중에", color = Ink.muted, fontSize = 11.sp)
                }
            }
        }

        is UpdatePhase.Downloading -> {
            val percent = if (p.total > 0) (p.done * 100 / p.total).toInt() else null
            Text(
                if (percent != null) "내려받는 중… $percent%" else "내려받는 중… ${p.done / 1_000_000}MB",
                color = Ink.gold,
                fontSize = 11.sp
            )
            Spacer(Modifier.height(4.dp))
            if (p.total > 0) {
                LinearProgressIndicator(
                    progress = { (p.done.toFloat() / p.total).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                    color = Ink.gold,
                    trackColor = Ink.chipBorder
                )
            } else {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = Ink.gold,
                    trackColor = Ink.chipBorder
                )
            }
        }

        is UpdatePhase.Ready -> Column {
            Text("설치 화면을 열었습니다 (v${p.version})", color = Color(0xFF6FE0C0), fontSize = 11.sp)
            TextButton(onClick = { install(p.file, p.version) }, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
                Text("설치 화면 다시 열기", color = Ink.gold, fontSize = 11.sp)
            }
        }

        is UpdatePhase.NeedPermission -> Column {
            Text(
                "이 앱의 '출처를 알 수 없는 앱 설치'를 허용해야 설치할 수 있습니다.",
                color = Ink.gold,
                fontSize = 11.sp
            )
            Row {
                TextButton(onClick = {
                    runCatching { context.startActivity(UpdateChecker.installSettingsIntent(context)) }
                }) {
                    Text("설정 열기", color = Ink.gold, fontSize = 11.sp)
                }
                TextButton(onClick = { install(p.file, p.version) }) {
                    Text("허용했어요 · 설치", color = Ink.cream, fontSize = 11.sp)
                }
            }
        }

        is UpdatePhase.Failed -> Column {
            Text(p.message, color = Color(0xFFE38C8A), fontSize = 11.sp)
            TextButton(onClick = { check() }, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
                Text("다시 확인", color = Ink.gold, fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun Label(text: String) {
    Text(
        text,
        color = Ink.gold,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold
    )
    Spacer(Modifier.height(6.dp))
}

/** 카드 하나의 공통 겉모양(고르면 금빛 테). */
@Composable
private fun SelectableCard(
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(10.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(if (selected) Ink.selectedFill else Ink.chipFill)
            .border(
                BorderStroke(if (selected) 1.6.dp else 1.dp, if (selected) Ink.gold else Ink.chipBorder),
                shape
            )
            .clickable(onClick = onClick)
            .padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        content()
    }
}

@Composable
private fun CardTitle(label: String, note: String, selected: Boolean) {
    Spacer(Modifier.height(5.dp))
    Text(
        label,
        color = if (selected) Ink.cream else Ink.muted,
        fontSize = 11.sp,
        textAlign = TextAlign.Center,
        maxLines = 1
    )
    Text(
        note,
        color = if (selected) Ink.gold else Ink.muted.copy(alpha = 0.65f),
        fontSize = 9.sp,
        maxLines = 1
    )
}

/** 화면 테마 미리보기 — 그 테마의 바탕색과 강조색을 작게 보여 줍니다. */
@Composable
private fun ThemeModeCard(
    mode: AppThemeMode,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val p = mode.palette
    SelectableCard(selected = selected, modifier = modifier, onClick = onClick) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Brush.verticalGradient(p.bg))
                .border(1.dp, p.cardLine, RoundedCornerShape(6.dp)),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(14.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(p.gold)
            )
        }
        CardTitle(mode.label, mode.note, selected)
    }
}

@Composable
private fun BoardThemeCard(
    style: BoardStyle,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    SelectableCard(selected = selected, modifier = modifier, onClick = onClick) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Brush.verticalGradient(style.face))
                .border(1.dp, style.heavyLine.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
        )
        CardTitle(style.label, style.note, selected)
    }
}

@Composable
private fun PieceThemeCard(
    style: PieceStyle,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    SelectableCard(selected = selected, modifier = modifier, onClick = onClick) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp),
            contentAlignment = Alignment.Center
        ) {
            PieceToken(side = Side.HAN, kind = Kind.GENERAL, pieceStyle = style, tokenSize = 30.dp)
        }
        CardTitle(style.label, style.note, selected)
    }
}

/** 착수음 카드 — 고르면 그 소리를 바로 들려줍니다. */
@Composable
private fun SoundCard(
    style: PieceSound,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    SelectableCard(selected = selected, modifier = modifier, onClick = onClick) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(30.dp),
            contentAlignment = Alignment.Center
        ) {
            // 소리를 상징하는 작은 표시 — 돌은 또렷한 원, 나무는 둥근 나뭇결.
            val dot = if (style == PieceSound.STONE) Color(0xFF8B9096) else Color(0xFFB98B52)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(dot)
                        .border(1.dp, Ink.chipBorder, RoundedCornerShape(7.dp))
                )
                Spacer(Modifier.width(5.dp))
                Text("♪", color = if (selected) Ink.gold else Ink.muted, fontSize = 13.sp)
            }
        }
        CardTitle(style.label, style.note, selected)
    }
}

@Composable
private fun BgmCard(
    track: MusicPlayer.Track,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(10.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(if (selected) Ink.selectedFill else Ink.chipFill)
            .border(
                BorderStroke(if (selected) 1.4.dp else 1.dp, if (selected) Ink.gold else Ink.chipBorder),
                shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(
                track.label,
                color = if (selected) Ink.cream else Ink.muted,
                fontSize = 12.sp,
                maxLines = 1
            )
            Text(
                track.note,
                color = if (selected) Ink.gold else Ink.muted.copy(alpha = 0.65f),
                fontSize = 9.sp,
                maxLines = 1
            )
        }
        if (selected) {
            Spacer(Modifier.width(4.dp))
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(Ink.gold)
            )
        }
    }
}
