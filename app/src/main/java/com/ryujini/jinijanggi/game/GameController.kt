package com.ryujini.jinijanggi.game

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ryujini.jinijanggi.BuildConfig
import com.ryujini.jinijanggi.engine.AiEngineKind
import com.ryujini.jinijanggi.engine.FallbackAi
import com.ryujini.jinijanggi.engine.GeminiAi
import com.ryujini.jinijanggi.engine.GemmaRunner
import com.ryujini.jinijanggi.model.ModelShare
import com.ryujini.jinijanggi.model.ModelStatus
import com.ryujini.jinijanggi.model.ModelStore
import com.ryujini.jinijanggi.engine.UciEngine
import com.ryujini.jinijanggi.ui.AppThemeMode
import com.ryujini.jinijanggi.ui.BoardStyle
import com.ryujini.jinijanggi.ui.MusicPlayer
import com.ryujini.jinijanggi.ui.PieceSound
import com.ryujini.jinijanggi.ui.PieceStyle
import com.ryujini.jinijanggi.ui.SoundFx
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.random.Random

/** 화면이 그릴 수 있게 넘겨주는 "지금 움직이는 알". */
data class ActiveAnimation(
    val id: Int,
    val move: Move,
    val piece: Piece,
    val captured: Piece?
)

/**
 * 대국 한 판의 상태와 진행을 모두 들고 있는 곳.
 * 화면(Compose)은 이 객체의 상태만 읽고, 사용자의 입력은 여기의 함수로 들어옵니다.
 */
class GameController(context: Context) {

    private val app: Context = context.applicationContext
    private val prefs: SharedPreferences = app.getSharedPreferences("jini_janggi", Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /* ---------- 새 대국 설정 ---------- */

    var mySide by mutableStateOf(Side.CHO)
        private set
    var myCharim by mutableStateOf(Charim.MA_SANG_SANG_MA)
        private set
    var aiCharim by mutableStateOf(Charim.MA_SANG_SANG_MA)
        private set
    var level by mutableStateOf(Level.DEFAULT)
        private set
    var soundOn by mutableStateOf(true)
        private set
    var timeControl by mutableStateOf(TimeControl.DEFAULT)
        private set

    /* ---------- 보기 설정(테마·착수음·배경음악) ---------- */

    /** 화면 테마 — 다크모드 · 일반모드 · 클래식모드. */
    var theme by mutableStateOf(AppThemeMode.DEFAULT)
        private set
    var boardStyle by mutableStateOf(BoardStyle.PRESSED_WOOD)
        private set
    var pieceStyle by mutableStateOf(PieceStyle.IVORY_3D)
        private set
    /** 착수음 — 돌 소리(기본) · 나무 소리. */
    var pieceSound by mutableStateOf(PieceSound.STONE)
        private set
    var bgm by mutableStateOf(MusicPlayer.Track.NONE)
        private set

    fun selectSide(side: Side) {
        mySide = side
        save()
    }

    fun selectMyCharim(c: Charim) {
        myCharim = c
        save()
    }

    fun selectAiCharim(c: Charim) {
        aiCharim = c
        save()
    }

    fun selectLevel(l: Level) {
        level = l
        save()
    }

    fun selectTimeControl(tc: TimeControl) {
        timeControl = tc
        save()
    }

    fun setSoundEnabled(on: Boolean) {
        soundOn = on
        save()
    }

    fun selectTheme(t: AppThemeMode) {
        theme = t
        save()
    }

    fun selectBoardStyle(s: BoardStyle) {
        boardStyle = s
        save()
    }

    fun selectPieceSound(s: PieceSound) {
        pieceSound = s
        save()
    }

    fun selectPieceStyle(s: PieceStyle) {
        pieceStyle = s
        save()
    }

    fun selectBgm(track: MusicPlayer.Track) {
        bgm = track
        save()
        MusicPlayer.select(track)
    }

    /* ---------- AI 엔진 ---------- */

    /** 어느 AI 와 둘지 — 무료 온디바이스(기본) · 온디바이스 Gemma 4 · Google Gemini. */
    var aiEngine by mutableStateOf(AiEngineKind.DEFAULT)
        private set

    /** 사용자가 넣은 Gemini 키. 비어 있으면 내장 키를 씁니다. */
    var geminiKey by mutableStateOf("")
        private set

    /** 온디바이스 Gemma 4 모델 상태(마지막으로 확인한 값). */
    var gemmaStatus by mutableStateOf(ModelStatus.NONE)
        private set

    /** 같은 서명 키의 다른 지니 앱이 나눠 주는 모델을 찾았을 때 그 주소. */
    var sharedFrom by mutableStateOf("")
        private set

    /** 엔진을 고른 뒤 화면에 띄울 안내(폴백 이유 등). */
    var engineNotice by mutableStateOf("")
        private set

    /** APK 에 심어진 내장 Gemini 키가 있는가. */
    val hasBuiltInGeminiKey: Boolean get() = BuildConfig.GEMINI_API_KEY.isNotBlank()

    /** 실제로 쓸 Gemini 키 — 사용자 키가 있으면 그 키, 없으면 내장 키. */
    val geminiApiKey: String
        get() = geminiKey.trim().ifEmpty { BuildConfig.GEMINI_API_KEY.trim() }

    fun selectAiEngine(kind: AiEngineKind) {
        aiEngine = kind
        engineNotice = ""
        save()
        if (kind == AiEngineKind.ON_DEVICE_GEMMA) refreshGemmaStatus()
    }

    fun updateGeminiKey(key: String) {
        geminiKey = key
        if (engineNotice.startsWith("Gemini 키")) engineNotice = ""
        save()
    }

    /** 이 앱에 모델이 있는지, 없으면 다른 지니 앱이 나눠 줄 모델이 있는지 다시 확인합니다. */
    fun refreshGemmaStatus() {
        scope.launch {
            val found = withContext(Dispatchers.IO) {
                val mine = ModelStore(app).status()
                if (mine.ready) {
                    Triple(mine, "", null)
                } else {
                    val shared = ModelShare.findShared(app, selfAuthority = "com.ryujini.jinijanggi.modelshare")
                    Triple(mine, shared?.first.orEmpty(), shared?.second)
                }
            }
            gemmaStatus = found.first
            sharedFrom = found.second
            sharedStatus = found.third
        }
    }

    /** 다른 앱이 나눠 줄 모델 상태(없으면 null). */
    var sharedStatus by mutableStateOf<ModelStatus?>(null)
        private set

    /** 모델을 받은 뒤 화면이 다시 그리도록 상태만 새로고침합니다. */
    fun onModelInstalled() {
        refreshGemmaStatus()
    }

    /* ---------- 대국 상태 ---------- */

    var board by mutableStateOf(Board.initial(myCharim, aiCharim))
        private set
    var turn by mutableStateOf(Side.CHO)
        private set
    var selected by mutableStateOf<Int?>(null)
        private set
    var legalTargets by mutableStateOf<List<Move>>(emptyList())
        private set
    var lastMove by mutableStateOf<Move?>(null)
        private set
    var status by mutableStateOf(GameStatus.PLAYING)
        private set
    var thinking by mutableStateOf(false)
        private set
    var hint by mutableStateOf<Move?>(null)
        private set
    var notice by mutableStateOf("")
        private set
    var inGame by mutableStateOf(false)
        private set
    var engineName by mutableStateOf("")
        private set
    var engineFallback by mutableStateOf(false)
        private set
    var passStreak by mutableStateOf(0)
        private set
    var checkSide by mutableStateOf<Side?>(null)
        private set

    /** 장군이 선언될 때마다 하나씩 늘어납니다. 화면이 배너·흔들림을 띄우는 신호. */
    var checkSeq by mutableStateOf(0)
        private set

    /** 진영별로 잡은 기물(잡힌 순서). */
    var choCaptured by mutableStateOf<List<Kind>>(emptyList())
        private set
    var hanCaptured by mutableStateOf<List<Kind>>(emptyList())
        private set

    /* ---------- 대국 시간 ---------- */

    var choClock by mutableStateOf(PlayerClock.fresh(TimeControl.DEFAULT))
        private set
    var hanClock by mutableStateOf(PlayerClock.fresh(TimeControl.DEFAULT))
        private set

    private var clockJob: Job? = null
    private var lastTickSecond = mapOf(Side.CHO to -1, Side.HAN to -1)

    /* ---------- 대국이력 ---------- */

    var records by mutableStateOf<List<GameRecord>>(emptyList())
        private set

    fun clockOf(side: Side): PlayerClock = if (side == Side.CHO) choClock else hanClock

    /** 내가 잡은 상대 기물 (내 진영이 아닌 쪽 기물). */
    val myCaptured: List<Kind>
        get() = if (mySide == Side.CHO) choCaptured else hanCaptured

    /** 상대(AI)가 잡아 간 내 기물. */
    val aiCaptured: List<Kind>
        get() = if (mySide == Side.CHO) hanCaptured else choCaptured

    /** 화면에 이어하기가 보여야 하는지 — 저장된 진행 중 대국이 있는가. */
    var hasSaved by mutableStateOf(false)
        private set

    /** 알이 미끄러지는 애니메이션을 화면이 시작할 수 있게 알려 주는 신호. */
    var animSeq by mutableStateOf(0)
        private set
    var anim by mutableStateOf<ActiveAnimation?>(null)
        private set

    /** 화면이 진동을 울릴 수 있게 연결해 주는 자리. */
    var haptic: (() -> Unit)? = null

    /** 지금까지 둔 수(양쪽 모두). 전광판의 `42 / 200수` 가 이 값입니다. */
    var moveCount by mutableStateOf(0)
        private set

    private val history = ArrayList<StoredSnapshot>()
    private val moves = ArrayList<Move>()

    /** 같은 판면의 반복(연속 장군 금지·3회 동수 무승부)을 세는 곳. */
    private val repetition = RepetitionState()
    private var engine: UciEngine? = null
    private val engineLock = Mutex()
    private var engineAttempted = false
    private var generation = 0
    private var hintToken = 0
    private var recordedGeneration = -1

    init {
        load()
        board = Board.initial(myCharim, aiCharim)
        hasSaved = GameStore.decode(prefs.getString(KEY_SAVED, null)) != null
        records = HistoryStore.decode(prefs.getString(KEY_HISTORY, null))
        val tc = timeControl
        choClock = PlayerClock.fresh(tc)
        hanClock = PlayerClock.fresh(tc)
    }

    val canPass: Boolean
        get() = inGame && !status.over && !thinking && turn == mySide && !Rules.inCheck(board, turn)

    val canUndo: Boolean
        get() = inGame && !thinking && history.any { it.turn == mySide }

    val canHint: Boolean
        get() = inGame && !status.over && !thinking && turn == mySide

    val hintShowing: Boolean get() = hint != null

    /** 지금 두어야 하는 쪽의 남은 시간(무제한이면 null). */
    val activeClock: PlayerClock? get() = if (timeControl.unlimited) null else clockOf(turn)

    /* ---------- 새 대국 ---------- */

    fun startGame() {
        generation++
        recordedGeneration = generation
        history.clear()
        moves.clear()
        board = Board.initial(myCharim, aiCharim)
        turn = Side.CHO
        selected = null
        legalTargets = emptyList()
        lastMove = null
        status = GameStatus.PLAYING
        hint = null
        notice = ""
        passStreak = 0
        thinking = false
        inGame = true
        checkSide = null
        checkSeq = 0
        choCaptured = emptyList()
        hanCaptured = emptyList()
        anim = null
        moveCount = 0
        choClock = PlayerClock.fresh(timeControl)
        hanClock = PlayerClock.fresh(timeControl)
        lastTickSecond = mapOf(Side.CHO to -1, Side.HAN to -1)
        repetition.reset(board, turn)
        clearSaved()
        startClock()
        scope.launch { getEngine() }
        if (mySide == Side.HAN) aiTurn()
    }

    fun leaveGame() {
        generation++
        inGame = false
        thinking = false
        hint = null
        selected = null
        legalTargets = emptyList()
        anim = null
        stopClock()
        // 저장된 대국은 지우지 않습니다. 홈에서 '이어하기'로 돌아올 수 있습니다.
    }

    /** 저장해 둔 대국을 이어서 둡니다. 성공하면 true. */
    fun resumeGame(): Boolean {
        val g = GameStore.decode(prefs.getString(KEY_SAVED, null)) ?: return false
        generation++
        recordedGeneration = generation
        mySide = g.mySide
        myCharim = g.myCharim
        aiCharim = g.aiCharim
        level = Level.byGrade(g.levelGrade)
        timeControl = TimeControl.byId(g.timeControlId)
        board = g.board
        turn = g.turn
        lastMove = g.lastMove
        passStreak = g.passStreak
        choCaptured = g.choCaptured
        hanCaptured = g.hanCaptured
        history.clear()
        history.addAll(g.history)
        moves.clear()
        moves.addAll(g.moves)
        moveCount = moves.size
        // 수순을 처음부터 다시 두어 판면 반복 상태를 되살립니다.
        repetition.replay(Board.initial(myCharim, aiCharim), g.moves)
        selected = null
        legalTargets = emptyList()
        hint = null
        status = GameStatus.PLAYING
        notice = ""
        thinking = false
        checkSide = null
        checkSeq = 0
        anim = null
        inGame = true
        choClock = g.choClock ?: PlayerClock.fresh(timeControl)
        hanClock = g.hanClock ?: PlayerClock.fresh(timeControl)
        lastTickSecond = mapOf(Side.CHO to -1, Side.HAN to -1)
        save()
        startClock()
        updateCheck(silent = true)
        scope.launch { getEngine() }
        if (turn != mySide) aiTurn()
        return true
    }

    /* ---------- 사용자 입력 ---------- */

    fun onSquare(index: Int) {
        if (!inGame || status.over || thinking || turn != mySide) return
        val x = Rules.xOf(index)
        val y = Rules.yOf(index)
        val piece = board.at(x, y)

        val chosen = selected
        if (chosen != null) {
            val target = legalTargets.firstOrNull { it.tx == x && it.ty == y }
            if (target != null) {
                // 연속 장군으로 같은 판면을 3회 반복시키는 수는 둘 수 없습니다.
                if (repetition.isForbidden(board, mySide, target)) {
                    selected = null
                    legalTargets = emptyList()
                    notice = FORBID_REPEAT_NOTICE
                    return
                }
                playMove(target, mySide)
                return
            }
        }
        if (piece != null && piece.side == mySide) {
            if (chosen == index) {
                selected = null
                legalTargets = emptyList()
                return
            }
            selected = index
            legalTargets = Rules.legalMoves(board, mySide).filter { it.fx == x && it.fy == y }
            hint = null
            notice = ""
            SoundFx.pick(soundOn, pieceSound)
        } else {
            selected = null
            legalTargets = emptyList()
        }
    }

    /* ---------- 특수 동작 ---------- */

    fun pass() {
        if (!canPass) return
        doPass(mySide)
    }

    fun undo() {
        if (!canUndo) return
        generation++
        recordedGeneration = generation
        val h = ArrayList(history)
        var restored: StoredSnapshot? = null
        while (h.isNotEmpty()) {
            val s = h.removeAt(h.size - 1)
            if (s.turn == mySide) {
                restored = s
                break
            }
        }
        val r = restored ?: return
        history.clear()
        history.addAll(h)
        board = r.board
        turn = r.turn
        lastMove = r.lastMove
        passStreak = r.passStreak
        choCaptured = r.choCaptured
        hanCaptured = r.hanCaptured
        status = GameStatus.PLAYING
        selected = null
        legalTargets = emptyList()
        hint = null
        thinking = false
        anim = null
        // 되돌린 자리 이후의 수를 기록에서도 지웁니다(무르기 여러 번 해도 어긋나지 않게).
        while (moves.size > history.size) moves.removeAt(moves.size - 1)
        moveCount = moves.size
        repetition.trim(moves.size)
        notice = "무르기 했습니다"
        inGame = true
        startClock()
        updateCheck(silent = true)
        persistGame()
    }

    fun resign() {
        if (!inGame || status.over) return
        generation++
        // 기권도 한 판의 결과이므로 이 세대의 대국을 기록에 남깁니다.
        recordedGeneration = generation
        thinking = false
        endGame(
            GameStatus(
                EndKind.RESIGN,
                mySide.other,
                "${mySide.other.korean} 승",
                "${mySide.korean} 기권"
            )
        )
    }

    /** 힌트 버튼: 켜져 있으면 끄고, 꺼져 있으면 찾습니다. */
    fun toggleHint() {
        hintToken += 1
        if (hint != null) {
            hint = null
            if (notice.startsWith("힌트")) notice = ""
            return
        }
        requestHint(hintToken)
    }

    fun requestHint(token: Int = hintToken) {
        if (!canHint) return
        val gen = generation
        val snapshot = board
        val side = mySide
        notice = "힌트를 찾는 중…"
        scope.launch {
            val e = getEngine()
            var found: Move? = null
            if (e != null) {
                val fen = Fen.of(snapshot, side)
                val best = withContext(Dispatchers.IO) {
                    engineLock.withLock { e.bestMove(fen, 900, 20, false, null) }
                }
                val parsed = best?.let { parseEngineMove(it) }
                if (parsed != null && (parsed.isPass || isLegal(snapshot, side, parsed))) found = parsed
            }
            if (found == null) found = FallbackAi.choose(snapshot, side, Level.ALL.last())
            if (gen != generation || token != hintToken) return@launch
            val mv = found
            hint = mv
            notice = if (mv == null) "힌트를 찾지 못했습니다" else "힌트: " + describe(mv, snapshot)
        }
    }

    /* ---------- 수 두기 ---------- */

    private fun playMove(m: Move, side: Side) {
        if (!m.isPass && repetition.isForbidden(board, side, m)) {
            selected = null
            legalTargets = emptyList()
            notice = FORBID_REPEAT_NOTICE
            return
        }
        val victim = board.at(m.tx, m.ty)
        history.add(StoredSnapshot(board, turn, lastMove, passStreak, choCaptured, hanCaptured))
        val mover = board.at(m.fx, m.fy)
        board = board.moved(m)
        if (victim != null) {
            if (side == Side.CHO) {
                choCaptured = choCaptured + victim.kind
            } else {
                hanCaptured = hanCaptured + victim.kind
            }
        }
        moves.add(m)
        moveCount = moves.size
        lastMove = m
        passStreak = 0
        selected = null
        legalTargets = emptyList()
        hint = null
        notice = ""
        turn = side.other
        repetition.record(board, turn, side)
        resetByoyomi(side)
        // 알이 미끄러져 도착한 뒤에 소리가 나도록 살짝 늦춥니다.
        animSeq += 1
        anim = ActiveAnimation(animSeq, m, mover ?: Piece(side, Kind.CHARIOT), victim)
        val sound = soundOn
        val hit = victim != null
        val soundStyle = pieceSound
        scope.launch {
            // 알이 미끄러져 도착한 뒤에 소리가 나도록 맞춥니다.
            delay(ANIM_MS)
            SoundFx.move(sound, hit, soundStyle)
            haptic?.invoke()
        }
        // 외통수로 끝나는 마지막 수에는 '장군!' 연출을 울리지 않습니다.
        // 대국이 끝났는지 먼저 판단하고, 아직 이어지는 판에서만 장군을 알립니다.
        if (finishIfOver()) {
            clearSaved()
        } else {
            updateCheck()
            persistGame()
            aiTurn()
        }
    }

    private fun doPass(side: Side) {
        val king = board.kingSquare(side)
        val kx = if (king >= 0) Rules.xOf(king) else 4
        val ky = if (king >= 0) Rules.yOf(king) else 1
        history.add(StoredSnapshot(board, turn, lastMove, passStreak, choCaptured, hanCaptured))
        val mv = Move.pass(kx, ky)
        moves.add(mv)
        moveCount = moves.size
        lastMove = mv
        passStreak += 1
        selected = null
        legalTargets = emptyList()
        hint = null
        turn = side.other
        repetition.record(board, turn, side)
        resetByoyomi(side)
        SoundFx.pick(soundOn, pieceSound)
        haptic?.invoke()
        notice = "${side.korean} 한수쉼"
        // 양쪽이 잇달아 쉬면 점수로 승부를 냅니다. 끝난 판에서는 장군 연출을 울리지 않습니다.
        if (passStreak >= 2) {
            scoreResult()
            return
        }
        if (finishIfOver()) {
            clearSaved()
        } else {
            updateCheck()
            persistGame()
            aiTurn()
        }
    }

    private fun scoreResult(lead: String = "") {
        val cho = Rules.score(board, Side.CHO)
        val han = Rules.score(board, Side.HAN)
        val diff = han - cho
        val scores = "초 %.1f점 · 한 %.1f점 (한 덤 1.5 포함)".format(cho, han)
        val detail = if (lead.isEmpty()) scores else "$lead · $scores"
        val st = when {
            diff > 0.0 -> GameStatus(EndKind.SCORE, Side.HAN, "한 승", detail)
            diff < 0.0 -> GameStatus(EndKind.SCORE, Side.CHO, "초 승", detail)
            else -> GameStatus(EndKind.SCORE, null, "무승부", detail)
        }
        endGame(st)
    }

    private fun finishIfOver(): Boolean {
        if (Rules.isBikjang(board)) {
            endGame(GameStatus(EndKind.BIKJANG, null, "빅장 무승부", "두 궁이 마주 보고 있어 무승부입니다."))
            return true
        }
        val inCheck = Rules.inCheck(board, turn)
        if (inCheck && !Rules.hasLegalMove(board, turn)) {
            endGame(
                GameStatus(
                    EndKind.CHECKMATE,
                    turn.other,
                    "${turn.other.korean} 승",
                    "외통수입니다."
                )
            )
            return true
        }
        // 정해 둔 수([MOVE_LIMIT])를 다 채웠으면 외통수가 아닌 한 기물 점수로 승패를 냅니다.
        if (moves.size >= MOVE_LIMIT) {
            scoreResult("${MOVE_LIMIT}수 제한") 
            return true
        }
        // 장군이 아닌 3회 동수 반복 — 빅장과 같이 무승부로 대국을 마칩니다.
        if (repetition.isThirdRepetition(board, turn)) {
            val checking = Rules.inCheck(board, turn)
            endGame(
                GameStatus.draw(
                    EndKind.REPETITION,
                    "무승부",
                    if (checking) "같은 판면이 3회 반복되고 장군이 이어져 무승부입니다."
                    else "같은 판면(기물 배치·차례)이 3회 반복되어 무승부입니다."
                )
            )
            return true
        }
        return false
    }

    private fun updateCheck(silent: Boolean = false) {
        val checking = !status.over && Rules.inCheck(board, turn)
        val previous = checkSide
        checkSide = if (checking) turn else null
        if (checking && previous == null) {
            checkSeq += 1
            if (!silent) SoundFx.check(soundOn)
        }
    }

    /* ---------- 대국 종료 ---------- */

    /** 대국을 끝내고 결과를 한 곳에서 처리합니다(기록 저장·시계 정지·저장 삭제). */
    private fun endGame(st: GameStatus) {
        if (status.over) return
        status = st
        thinking = false
        checkSide = null
        stopClock()
        clearSaved()
        if (recordedGeneration == generation) {
            recordGame(st)
            recordedGeneration = -1
        }
    }

    private fun recordGame(st: GameStatus) {
        val now = System.currentTimeMillis()
        val rec = GameRecord(
            id = now,
            timeMs = now,
            mySide = mySide,
            levelLabel = level.label,
            outcome = st.outcome(mySide),
            title = st.title,
            myCharim = myCharim,
            aiCharim = aiCharim,
            moves = moves.toList()
        )
        records = HistoryStore.prepend(rec, records)
        prefs.edit().putString(KEY_HISTORY, HistoryStore.encode(records)).apply()
    }

    /* ---------- 시계 ---------- */

    private fun startClock() {
        stopClock()
        if (timeControl.unlimited) return
        clockJob = scope.launch {
            var last = System.currentTimeMillis()
            while (isActive) {
                delay(CLOCK_TICK_MS)
                val now = System.currentTimeMillis()
                val dt = (now - last).coerceIn(0L, 1_000L)
                last = now
                if (!inGame || status.over) break
                advanceClock(dt)
            }
        }
    }

    private fun stopClock() {
        clockJob?.cancel()
        clockJob = null
    }

    /** 앱이 뒤로 갈 때 시계를 멈추고, 돌아오면 이어 갑니다. */
    fun pauseClock() = stopClock()

    fun resumeClock() {
        if (inGame && !status.over) startClock()
    }

    private fun advanceClock(dt: Long) {
        if (timeControl.unlimited) return
        val side = turn
        val c = clockOf(side)
        var main = c.mainMs
        var inByo = c.inByoyomi
        var byoMs = c.byoyomiMs
        var byoLeft = c.byoyomiLeft

        if (!inByo) {
            main -= dt
            if (main <= 0L) {
                inByo = true
                byoMs = (timeControl.byoyomiMs + main).coerceIn(1L, timeControl.byoyomiMs)
                main = 0L
            }
        } else {
            byoMs -= dt
            if (byoMs <= 0L) {
                byoLeft -= 1
                if (byoLeft <= 0) {
                    setClock(side, PlayerClock(0L, 0, 0L, true))
                    onTimeOut(side)
                    return
                }
                byoMs = timeControl.byoyomiMs
                lastTickSecond = lastTickSecond + (side to -1)
            }
        }
        setClock(side, PlayerClock(main, byoLeft, byoMs, inByo))

        if (inByo) {
            val sec = ((byoMs + 999) / 1000).toInt()
            if (sec in 1..10 && lastTickSecond[side] != sec) {
                lastTickSecond = lastTickSecond + (side to sec)
                SoundFx.tick(soundOn)
            }
        }
    }

    private fun setClock(side: Side, c: PlayerClock) {
        if (side == Side.CHO) choClock = c else hanClock = c
    }

    /** 한 수를 두면 그 진영의 초읽기가 새로 채워집니다. */
    private fun resetByoyomi(side: Side) {
        val c = clockOf(side)
        if (!c.inByoyomi) return
        setClock(side, c.copy(byoyomiMs = timeControl.byoyomiMs))
        lastTickSecond = lastTickSecond + (side to -1)
    }

    private fun onTimeOut(side: Side) {
        endGame(
            GameStatus(
                EndKind.TIMEOUT,
                side.other,
                "${side.other.korean} 승 (시간패)",
                "${side.korean} 진영이 초읽기를 다 써서 시간패했습니다."
            )
        )
    }

    /* ---------- AI ---------- */

    private fun aiTurn() {
        if (!inGame || status.over || turn == mySide) return
        val gen = generation
        val snapshot = board
        val side = turn
        val plyNumber = moves.size
        val started = System.currentTimeMillis()
        thinking = true
        notice = ""
        scope.launch {
            var move: Move? = null

            // 불필요하게 판면을 반복시키는 수는 AI 도 피합니다.
            val avoid: (Move) -> Boolean = { repetition.wouldRepeat(snapshot, side, it) }
            val legal = withContext(Dispatchers.Default) { Rules.legalMoves(snapshot, side) }

            // 1) 고른 엔진이 Gemini·온디바이스 Gemma 4 면 먼저 그쪽에 물어봅니다.
            if (aiEngine != AiEngineKind.ON_DEVICE_FREE) {
                move = askCloudOrHub(snapshot, side, legal, gen)
                if (gen != generation) return@launch
            }

            // 2) 온디바이스 엔진(무료) — 폴백도 여기로 옵니다.
            var candidateCount = if (move != null) 1 else 0
            if (move == null) {
                val e = getEngine()
                if (e != null) {
                    val fen = Fen.of(snapshot, side)
                    val lines = withContext(Dispatchers.IO) {
                        engineLock.withLock {
                            e.search(
                                fen = fen,
                                skill = level.skill,
                                multiPv = level.multiPv,
                                nodes = level.nodes,
                                movetimeMs = level.movetimeMs
                            )
                        }
                    }
                    val candidates = lines.mapNotNull { parseEngineMove(it.move) }
                        .filter { it.isPass || isLegal(snapshot, side, it) }
                        .distinctBy { it.uci() }
                    val usable = candidates.filterNot { avoid(it) }
                    move = level.pick(if (usable.isNotEmpty()) usable else candidates)
                }
                if (gen != generation) return@launch
                var chosen = move
                if (chosen == null) {
                    candidateCount = legal.size
                    chosen = withContext(Dispatchers.Default) {
                        FallbackAi.choose(snapshot, side, level, avoid = avoid)
                    }
                    move = chosen
                }
            }
            if (gen != generation) return@launch

            // 사람이 생각하는 것처럼 잠깐 뜸을 들입니다.
            // 쉬운 자리는 짧게, 어려운 자리는 길게 — 엔진이 곧바로 답해도 바로 튀어나오지 않습니다.
            val target = humanThinkMs(snapshot, side, plyNumber, candidateCount)
            val elapsed = System.currentTimeMillis() - started
            val wait = target - elapsed
            if (wait > 0L) delay(wait)
            if (gen != generation) return@launch

            thinking = false
            val mv = move
            if (mv == null) {
                notice = "상대가 둘 수를 찾지 못했습니다"
                return@launch
            }
            if (mv.isPass) doPass(side) else playMove(mv, side)
        }
    }

    /**
     * 고른 엔진(Gemini · 온디바이스 Gemma 4)에 수를 물어봅니다.
     * 키가 없거나, 모델이 없거나, 모델을 열지 못하거나, 응답이 잘못되면
     * null 을 돌려주고 [engineNotice] 에 이유를 남깁니다. 그러면 부르는 쪽이 무료 엔진으로 둡니다.
     */
    private suspend fun askCloudOrHub(snapshot: Board, side: Side, legal: List<Move>, gen: Int): Move? {
        return when (aiEngine) {
            AiEngineKind.GEMINI -> {
                val key = geminiApiKey
                if (key.isBlank()) {
                    engineNotice = "Gemini 키가 없어 무료 온디바이스 엔진으로 둡니다"
                    null
                } else {
                    val found = runCatching {
                        withContext(Dispatchers.IO) {
                            GeminiAi.requestMove(
                                apiKey = key,
                                fen = Fen.of(snapshot, side),
                                side = side,
                                legalMoves = legal,
                                history = moves.toList()
                            )
                        }
                    }.onFailure {
                        engineNotice = "Gemini 응답을 받지 못해 무료 엔진으로 둡니다"
                    }.getOrNull()
                    val usable = found?.takeIf { it.isPass || isLegal(snapshot, side, it) }
                    if (usable == null && found == null && engineNotice.isEmpty()) {
                        engineNotice = "Gemini 가 둘 수 있는 수를 고르지 못해 무료 엔진으로 둡니다"
                    }
                    if (usable != null) engineNotice = ""
                    usable
                }
            }

            AiEngineKind.ON_DEVICE_GEMMA -> {
                val store = ModelStore(app)
                val mine = withContext(Dispatchers.IO) { store.status() }
                gemmaStatus = mine
                val model = if (mine.ready) {
                    store.file
                } else {
                    // 다른 지니 앱이 이미 받아 둔 모델이 있으면 그걸 그대로 받아 옵니다.
                    val shared = withContext(Dispatchers.IO) {
                        ModelShare.findShared(app, selfAuthority = "com.ryujini.jinijanggi.modelshare")
                    }
                    if (shared == null) {
                        engineNotice = "Gemma 4 모델이 없어 무료 엔진으로 둡니다 · 설정에서 한 번만 받아 두세요"
                        return null
                    }
                    sharedFrom = shared.first
                    sharedStatus = shared.second
                    val copied = runCatching {
                        withContext(Dispatchers.IO) { ModelShare.import(app, shared.first, store) }
                    }.getOrNull()
                    if (copied == null) {
                        engineNotice = "다른 앱의 Gemma 4 모델을 받지 못해 무료 엔진으로 둡니다"
                        return null
                    }
                    gemmaStatus = store.status()
                    copied
                }
                if (gen != generation) return null
                val found = withContext(Dispatchers.IO) {
                    GemmaRunner.chooseMove(app, model, Fen.of(snapshot, side), side, legal)
                }
                if (found != null && (found.isPass || isLegal(snapshot, side, found))) {
                    engineNotice = ""
                    found
                } else {
                    engineNotice = "Gemma 4 가 수를 고르지 못해 무료 엔진으로 둡니다" +
                        GemmaRunner.error().let { if (it.isNotEmpty()) " ($it)" else "" }
                    null
                }
            }

            AiEngineKind.ON_DEVICE_FREE -> null
        }
    }

    /**
     * AI 가 한 수를 두기까지 뜸을 들이는 시간(ms).
     *
     * - 쉬운 자리(포진 초반·둘 수가 하나뿐인 강제 수·바로 되잡는 수) : 550~750ms
     * - 어려운 자리(장군을 당한 자리·기물이 많이 얽힌 중반·접전)                : 950~1500ms
     * - 그 밖의 보통 자리                                                     : 700~1000ms
     *
     * 사용자의 알이 판에 닿는 시간([ANIM_MS])을 더해, 알이 멈춘 뒤에야 상대가 움직이게 합니다.
     */
    private fun humanThinkMs(board: Board, side: Side, ply: Int, candidateCount: Int): Long {
        val inCheck = Rules.inCheck(board, side)
        val diff = Rules.score(board, side) - Rules.score(board, side.other)
        val pieces = board.pieces(side).size + board.pieces(side.other).size
        val captures = runCatching {
            Rules.legalMoves(board, side).count { board.at(it.tx, it.ty) != null }
        }.getOrDefault(0)

        val hard = inCheck ||
            (ply >= 14 && diff in -6.0..6.0) ||
            (ply >= 20 && captures >= 2) ||
            (ply >= 24 && pieces >= 16)
        val easy = !hard && (ply <= 8 || candidateCount == 1 || captures >= 1 && ply <= 12)

        val think = when {
            hard -> 950L + Random.nextLong(0L, 550L)   // 힘든 자리 — 길게 고민
            easy -> 550L + Random.nextLong(0L, 200L)   // 쉬운 자리 — 가볍게
            else -> 700L + Random.nextLong(0L, 300L)   // 보통
        }
        // 알이 도착하는 시간만큼은 더 기다려, 사람이 둔 뒤 알이 멈춘 다음에 상대가 두게 합니다.
        return think + ANIM_MS + Random.nextLong(0L, 90L)
    }

    private suspend fun getEngine(): UciEngine? {
        engine?.let { return it }
        return engineLock.withLock {
            engine?.let { return@withLock it }
            if (engineAttempted) return@withLock null
            engineAttempted = true
            val bin = File(app.applicationInfo.nativeLibraryDir, "libjanggi.so")
            if (!bin.isFile) {
                engineFallback = true
                return@withLock null
            }
            withContext(Dispatchers.IO) {
                val e = UciEngine(bin)
                if (e.start()) {
                    engine = e
                    engineName = e.engineName
                    engineFallback = false
                    e
                } else {
                    engineFallback = true
                    null
                }
            }
        }
    }

    /* ---------- 시험용 자리 ---------- */

    /**
     * 시험에서 특정 판면을 바로 세울 때만 씁니다(앱 화면에서는 부르지 않습니다).
     * 대국이 진행 중인 상태로 맞추고 장군 표시·카운터를 초기화합니다.
     */
    internal fun placeForTest(position: Board, toMove: Side, user: Side = Side.CHO) {
        generation++
        recordedGeneration = generation
        mySide = user
        turn = toMove
        board = position
        history.clear()
        moves.clear()
        selected = null
        legalTargets = emptyList()
        lastMove = null
        hint = null
        notice = ""
        status = GameStatus.PLAYING
        passStreak = 0
        thinking = false
        inGame = true
        checkSide = null
        checkSeq = 0
        choCaptured = emptyList()
        hanCaptured = emptyList()
        anim = null
        moveCount = 0
        repetition.reset(position, toMove)
        choClock = PlayerClock.fresh(timeControl)
        hanClock = PlayerClock.fresh(timeControl)
    }

    /**
     * 시험에서 수를 세는 값만 200수 한계 근처로 옮길 때 씁니다.
     * (앱 화면에서는 부르지 않습니다.)
     */
    internal fun setMoveCountForTest(count: Int) {
        while (moves.size < count) moves.add(Move.pass(4, 1))
        moveCount = count.coerceAtLeast(0)
    }

    /* ---------- 도우미 ---------- */

    private fun isLegal(board: Board, side: Side, m: Move): Boolean {
        if (m.isPass) return !Rules.inCheck(board, side)
        return Rules.legalMoves(board, side).any {
            it.fx == m.fx && it.fy == m.fy && it.tx == m.tx && it.ty == m.ty
        }
    }

    private fun parseEngineMove(text: String): Move? = parseUciMove(text)

    /** "차 a1→a3" 처럼 읽기 좋게. */
    fun describe(m: Move, on: Board): String {
        if (m.isPass) return "한수쉼"
        val piece = on.at(m.fx, m.fy)
        val name = piece?.kind?.korean ?: "기물"
        val from = "" + ('a' + m.fx) + (m.fy + 1)
        val to = "" + ('a' + m.tx) + (m.ty + 1)
        return "$name $from→$to"
    }

    /** 복기 화면에서 쓰는 한 수 설명(그 수를 두기 전 판 기준). */
    fun describeAt(record: GameRecord, index: Int): String {
        if (index < 0 || index >= record.moves.size) return ""
        val frames = HistoryStore.frames(record)
        val frame = frames.getOrNull(index) ?: return ""
        return describe(record.moves[index], frame.board)
    }

    fun close() {
        generation++
        GemmaRunner.release()
        engine?.close()
        engine = null
        inGame = false
        stopClock()
        scope.cancel()
    }

    /* ---------- 저장 ---------- */

    /**
     * 한 수 둘 때마다 지금 판을 저장합니다.
     * 앱을 껐다 켜도 홈 화면의 '이어하기'로 그 자리에서 이어 둘 수 있습니다.
     */
    private fun persistGame() {
        if (!inGame || status.over) return
        val text = GameStore.encode(
            board = board,
            turn = turn,
            mySide = mySide,
            myCharim = myCharim,
            aiCharim = aiCharim,
            levelGrade = level.grade,
            lastMove = lastMove,
            passStreak = passStreak,
            choCaptured = choCaptured,
            hanCaptured = hanCaptured,
            moves = moves,
            timeControlId = timeControl.id,
            choClock = choClock,
            hanClock = hanClock
        )
        prefs.edit().putString(KEY_SAVED, text).apply()
        hasSaved = true
    }

    private fun clearSaved() {
        if (prefs.contains(KEY_SAVED)) prefs.edit().remove(KEY_SAVED).apply()
        hasSaved = false
    }

    private fun save() {
        prefs.edit()
            .putString("mySide", mySide.name)
            .putString("myCharim", myCharim.name)
            .putString("aiCharim", aiCharim.name)
            .putString("level", level.grade)
            .putBoolean("sound", soundOn)
            .putString("timeControl", timeControl.id)
            .putString("boardStyle", boardStyle.name)
            .putString("pieceStyle", pieceStyle.name)
            .putString("pieceSound", pieceSound.name)
            .putString("theme", theme.name)
            .putString("bgm", bgm.name)
            .putString("aiEngine", aiEngine.name)
            .putString("geminiKey", geminiKey)
            .apply()
    }

    private fun load() {
        mySide = runCatching { Side.valueOf(prefs.getString("mySide", Side.CHO.name)!!) }
            .getOrDefault(Side.CHO)
        myCharim = runCatching { Charim.valueOf(prefs.getString("myCharim", Charim.MA_SANG_SANG_MA.name)!!) }
            .getOrDefault(Charim.MA_SANG_SANG_MA)
        aiCharim = runCatching { Charim.valueOf(prefs.getString("aiCharim", Charim.MA_SANG_SANG_MA.name)!!) }
            .getOrDefault(Charim.MA_SANG_SANG_MA)
        level = Level.byGrade(prefs.getString("level", Level.DEFAULT.grade)!!)
        soundOn = prefs.getBoolean("sound", true)
        timeControl = TimeControl.byId(prefs.getString("timeControl", TimeControl.DEFAULT.id))
        boardStyle = runCatching {
            BoardStyle.valueOf(prefs.getString("boardStyle", BoardStyle.PRESSED_WOOD.name)!!)
        }.getOrDefault(BoardStyle.PRESSED_WOOD)
        pieceStyle = runCatching {
            PieceStyle.valueOf(prefs.getString("pieceStyle", PieceStyle.IVORY_3D.name)!!)
        }.getOrDefault(PieceStyle.IVORY_3D)
        pieceSound = PieceSound.byName(prefs.getString("pieceSound", PieceSound.STONE.name))
        theme = AppThemeMode.byName(prefs.getString("theme", AppThemeMode.DEFAULT.name))
        bgm = MusicPlayer.Track.byName(prefs.getString("bgm", MusicPlayer.Track.NONE.name))
        aiEngine = AiEngineKind.byName(prefs.getString("aiEngine", AiEngineKind.DEFAULT.name))
        geminiKey = prefs.getString("geminiKey", "").orEmpty()
    }

    companion object {
        /** 연속 장군으로 판면을 3회 반복시키려 할 때 보여 주는 안내. */
        const val FORBID_REPEAT_NOTICE = "연속 장군 반복은 둘 수 없습니다"

        /** 한 판의 최대 수. 이 수를 채우면 외통수가 아닌 한 기물 점수로 승패를 냅니다. */
        const val MOVE_LIMIT = 200

        private const val KEY_SAVED = "savedGame"
        private const val KEY_HISTORY = "gameHistory"
        private const val CLOCK_TICK_MS = 100L

        /** 알이 출발 칸에서 도착 칸으로 미끄러지는 시간(ms). */
        const val ANIM_MS = 300L
    }
}
