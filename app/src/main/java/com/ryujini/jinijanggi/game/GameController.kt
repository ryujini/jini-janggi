package com.ryujini.jinijanggi.game

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ryujini.jinijanggi.engine.FallbackAi
import com.ryujini.jinijanggi.engine.UciEngine
import com.ryujini.jinijanggi.ui.BoardStyle
import com.ryujini.jinijanggi.ui.MusicPlayer
import com.ryujini.jinijanggi.ui.PieceStyle
import com.ryujini.jinijanggi.ui.SoundFx
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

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
    var level by mutableStateOf(Level.ALL[6])
        private set
    var soundOn by mutableStateOf(true)
        private set

    /* ---------- 보기 설정(테마·배경음악) ---------- */

    var boardStyle by mutableStateOf(BoardStyle.PINE)
        private set
    var pieceStyle by mutableStateOf(PieceStyle.CLASSIC)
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

    fun setSoundEnabled(on: Boolean) {
        soundOn = on
        save()
    }

    fun selectBoardStyle(s: BoardStyle) {
        boardStyle = s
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

    /** 진영별로 잡은 기물(잡힌 순서). 화면에서는 내 것/상대 것으로 나눠 보여 줍니다. */
    var choCaptured by mutableStateOf<List<Kind>>(emptyList())
        private set
    var hanCaptured by mutableStateOf<List<Kind>>(emptyList())
        private set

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

    private val history = ArrayList<StoredSnapshot>()
    private val moves = ArrayList<Move>()
    private var engine: UciEngine? = null
    private val engineLock = Mutex()
    private var engineAttempted = false
    private var generation = 0
    /** 힌트를 찾는 도중에 버튼을 다시 눌러 끄면, 늦게 도착한 결과를 버리기 위한 표. */
    private var hintToken = 0

    init {
        load()
        board = Board.initial(myCharim, aiCharim)
        hasSaved = GameStore.decode(prefs.getString(KEY_SAVED, null)) != null
    }

    val canPass: Boolean
        get() = inGame && !status.over && !thinking && turn == mySide && !Rules.inCheck(board, turn)

    val canUndo: Boolean
        get() = inGame && !thinking && history.any { it.turn == mySide }

    val canHint: Boolean
        get() = inGame && !status.over && !thinking && turn == mySide

    val hintShowing: Boolean get() = hint != null

    /* ---------- 새 대국 ---------- */

    fun startGame() {
        generation++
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
        choCaptured = emptyList()
        hanCaptured = emptyList()
        anim = null
        // 지난 대국의 저장은 지웁니다(새 판이 시작됐으므로).
        clearSaved()
        // 엔진은 미리 띄워 둡니다(첫 수가 늦지 않게).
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
        // 저장된 대국은 지우지 않습니다. 홈에서 '이어하기'로 돌아올 수 있습니다.
    }

    /** 저장해 둔 대국을 이어서 둡니다. 성공하면 true. */
    fun resumeGame(): Boolean {
        val g = GameStore.decode(prefs.getString(KEY_SAVED, null)) ?: return false
        generation++
        mySide = g.mySide
        myCharim = g.myCharim
        aiCharim = g.aiCharim
        level = Level.byGrade(g.levelGrade)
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
        selected = null
        legalTargets = emptyList()
        hint = null
        status = GameStatus.PLAYING
        notice = ""
        thinking = false
        checkSide = null
        anim = null
        inGame = true
        save()
        updateCheck()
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
            SoundFx.pick(soundOn)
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
        notice = "무르기 했습니다"
        updateCheck()
        persistGame()
    }

    fun resign() {
        if (!inGame || status.over) return
        generation++
        thinking = false
        status = GameStatus(
            EndKind.RESIGN,
            mySide.other,
            "${mySide.other.korean} 승",
            "${mySide.korean} 기권"
        )
        updateCheck()
        clearSaved()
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
        lastMove = m
        passStreak = 0
        selected = null
        legalTargets = emptyList()
        hint = null
        notice = ""
        turn = side.other
        // 알이 미끄러져 도착한 뒤에 소리가 나도록 살짝 늦춥니다.
        animSeq += 1
        anim = ActiveAnimation(animSeq, m, mover ?: Piece(side, Kind.CHARIOT), victim)
        val sound = soundOn
        val hit = victim != null
        scope.launch {
            delay(ANIM_MS)
            SoundFx.move(sound, hit)
            haptic?.invoke()
        }
        updateCheck()
        val over = finishIfOver()
        if (over) {
            clearSaved()
        } else {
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
        lastMove = mv
        passStreak += 1
        selected = null
        legalTargets = emptyList()
        hint = null
        turn = side.other
        SoundFx.pick(soundOn)
        haptic?.invoke()
        updateCheck()
        if (passStreak >= 2) {
            scoreResult()
            clearSaved()
            return
        }
        notice = "${side.korean} 한수쉼"
        if (!finishIfOver()) {
            persistGame()
            aiTurn()
        } else {
            clearSaved()
        }
    }

    private fun scoreResult() {
        val cho = Rules.score(board, Side.CHO)
        val han = Rules.score(board, Side.HAN)
        val diff = han - cho
        val detail = "초 %.1f점 · 한 %.1f점 (한 덤 1.5 포함)".format(cho, han)
        status = when {
            diff > 0.0 -> GameStatus(EndKind.SCORE, Side.HAN, "한 승", detail)
            diff < 0.0 -> GameStatus(EndKind.SCORE, Side.CHO, "초 승", detail)
            else -> GameStatus(EndKind.SCORE, null, "무승부", detail)
        }
        thinking = false
    }

    private fun finishIfOver(): Boolean {
        if (Rules.isBikjang(board)) {
            status = GameStatus(EndKind.BIKJANG, null, "빅장 무승부", "두 궁이 마주 보고 있어 무승부입니다.")
            thinking = false
            return true
        }
        val inCheck = Rules.inCheck(board, turn)
        if (inCheck && !Rules.hasLegalMove(board, turn)) {
            status = GameStatus(
                EndKind.CHECKMATE,
                turn.other,
                "${turn.other.korean} 승",
                "외통수입니다."
            )
            thinking = false
            return true
        }
        return false
    }

    private fun updateCheck() {
        checkSide = if (status.over) null else if (Rules.inCheck(board, turn)) turn else null
    }

    /* ---------- AI ---------- */

    private fun aiTurn() {
        if (!inGame || status.over || turn == mySide) return
        val gen = generation
        val snapshot = board
        val side = turn
        thinking = true
        notice = ""
        scope.launch {
            val e = getEngine()
            var move: Move? = null
            if (e != null) {
                val fen = Fen.of(snapshot, side)
                val best = withContext(Dispatchers.IO) {
                    engineLock.withLock {
                        e.bestMove(fen, level.movetimeMs, level.skill, level.limitStrength, level.elo)
                    }
                }
                val parsed = best?.let { parseEngineMove(it) }
                if (parsed != null && (parsed.isPass || isLegal(snapshot, side, parsed))) move = parsed
            }
            if (gen != generation) return@launch
            var chosen = move
            if (chosen == null) {
                chosen = withContext(Dispatchers.Default) { FallbackAi.choose(snapshot, side, level) }
            }
            if (gen != generation) return@launch
            thinking = false
            val mv = chosen
            if (mv == null) {
                notice = "상대가 둘 수를 찾지 못했습니다"
                return@launch
            }
            if (mv.isPass) doPass(side) else playMove(mv, side)
        }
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

    fun close() {
        generation++
        engine?.close()
        engine = null
        inGame = false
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
            moves = moves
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
            .putString("boardStyle", boardStyle.name)
            .putString("pieceStyle", pieceStyle.name)
            .putString("bgm", bgm.name)
            .apply()
    }

    private fun load() {
        mySide = runCatching { Side.valueOf(prefs.getString("mySide", Side.CHO.name)!!) }
            .getOrDefault(Side.CHO)
        myCharim = runCatching { Charim.valueOf(prefs.getString("myCharim", Charim.MA_SANG_SANG_MA.name)!!) }
            .getOrDefault(Charim.MA_SANG_SANG_MA)
        aiCharim = runCatching { Charim.valueOf(prefs.getString("aiCharim", Charim.MA_SANG_SANG_MA.name)!!) }
            .getOrDefault(Charim.MA_SANG_SANG_MA)
        level = Level.byGrade(prefs.getString("level", Level.ALL[6].grade)!!)
        soundOn = prefs.getBoolean("sound", true)
        boardStyle = runCatching { BoardStyle.valueOf(prefs.getString("boardStyle", BoardStyle.PINE.name)!!) }
            .getOrDefault(BoardStyle.PINE)
        pieceStyle = runCatching { PieceStyle.valueOf(prefs.getString("pieceStyle", PieceStyle.CLASSIC.name)!!) }
            .getOrDefault(PieceStyle.CLASSIC)
        bgm = MusicPlayer.Track.byName(prefs.getString("bgm", MusicPlayer.Track.NONE.name))
    }

    companion object {
        private const val KEY_SAVED = "savedGame"

        /** 알이 출발 칸에서 도착 칸으로 미끄러지는 시간(ms). */
        const val ANIM_MS = 200L
    }
}
