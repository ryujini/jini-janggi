package com.ryujini.jinijanggi.engine

import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.File
import java.io.IOException
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

/**
 * Fairy-Stockfish (janggi 변형) 와 UCI 로 이야기하는 아주 작은 클라이언트.
 *
 * APK 안에는 엔진이 `lib/libjanggi.so` 라는 이름의 실행 파일로 들어갑니다.
 * (안드로이드는 lib*.so 만 설치 때 풀어 주기 때문에 이름만 라이브러리입니다.)
 */
class UciEngine(private val binary: File, private val workDir: File? = null) {

    private var process: Process? = null
    private var stdin: BufferedWriter? = null
    private var stdout: BufferedReader? = null
    private var reader: Thread? = null
    private val lines = LinkedBlockingQueue<String>()

    @Volatile
    var engineName: String = ""
        private set

    val isRunning: Boolean
        get() {
            val p = process ?: return false
            return try {
                p.isAlive
            } catch (e: Exception) {
                false
            }
        }

    /** 엔진을 띄우고 UCI 핸드셰이크까지 마칩니다. 실패하면 false. */
    fun start(timeoutMs: Long = 20000): Boolean {
        if (!binary.isFile) return false
        return try {
            val pb = if (workDir != null) ProcessBuilder(binary.absolutePath).directory(workDir)
            else ProcessBuilder(binary.absolutePath)
            pb.redirectErrorStream(true)
            val p = pb.start()
            process = p
            stdin = BufferedWriter(OutputStreamWriter(p.outputStream, Charsets.UTF_8))
            stdout = BufferedReader(InputStreamReader(p.inputStream, Charsets.UTF_8))
            val t = Thread {
                try {
                    while (true) {
                        val line = stdout?.readLine() ?: break
                        lines.offer(line)
                    }
                } catch (e: Exception) {
                    // 엔진이 끝나면 조용히 멈춥니다.
                }
            }
            t.isDaemon = true
            t.start()
            reader = t

            send("uci")
            val idLine = waitFor({ it.startsWith("id name") }, timeoutMs)
            engineName = idLine?.removePrefix("id name")?.trim() ?: "Fairy-Stockfish"
            if (waitFor({ it == "uciok" }, timeoutMs) == null) {
                close()
                return false
            }
            setOption("UCI_Variant", "janggi")
            setOption("Threads", "1")
            setOption("Hash", "32")
            isReady(timeoutMs)
        } catch (e: Exception) {
            close()
            false
        }
    }

    fun setOption(name: String, value: String) {
        send("setoption name $name value $value")
    }

    fun isReady(timeoutMs: Long = 10000): Boolean {
        send("isready")
        return waitFor({ it == "readyok" }, timeoutMs) != null
    }

    fun newGame() {
        send("ucinewgame")
        isReady(5000)
    }

    /** 한 수를 둡니다. bestmove 문자열(예: a1a3, 제자리 e2e2) 또는 null. */
    fun bestMove(
        fen: String,
        movetimeMs: Int,
        skill: Int? = null,
        limitStrength: Boolean? = null,
        elo: Int? = null,
        extraMoves: String? = null
    ): String? {
        if (skill != null) setOption("Skill Level", skill.toString())
        if (limitStrength != null) setOption("UCI_LimitStrength", if (limitStrength) "true" else "false")
        if (elo != null) setOption("UCI_Elo", elo.toString())
        move(fen, movetimeMs)
        val line = waitFor({ it.startsWith("bestmove") }, (movetimeMs + 25000).toLong())
        if (line == null) return null
        val parts = line.split(" ")
        return if (parts.size >= 2) parts[1] else null
    }

    /* 마지막으로 보낸 position 을 스스로 기억합니다. go 는 그 판을 둡니다. */
    private var lastPosition = "position startpos"

    fun move(fen: String, movetimeMs: Int) {
        val moves = if (fen.isBlank()) "" else " fen $fen"
        lastPosition = "position$moves"
        send(lastPosition)
        send("go movetime $movetimeMs")
    }

    /** 같은 판에서 탐색을 다시 시킵니다. */
    fun goAgain(movetimeMs: Int) {
        send("go movetime $movetimeMs")
    }

    fun perft(fen: String, depth: Int): Map<String, Long> {
        val out = LinkedHashMap<String, Long>()
        send("position fen $fen")
        send("go perft $depth")
        val deadline = System.currentTimeMillis() + 120000
        var nodes = -1L
        while (System.currentTimeMillis() < deadline) {
            val line = lines.poll(500, TimeUnit.MILLISECONDS) ?: continue
            if (line.startsWith("Nodes searched")) {
                nodes = line.substringAfter(":").trim().toLongOrNull() ?: -1L
                break
            }
            val idx = line.lastIndexOf(": ")
            if (idx > 0) {
                val mv = line.substring(0, idx).trim()
                val cnt = line.substring(idx + 2).trim().toLongOrNull()
                if (cnt != null && mv.length in 4..5) out[mv] = cnt
            }
        }
        if (nodes >= 0) out["_nodes"] = nodes
        return out
    }

    fun stop() {
        try {
            send("stop")
            waitFor({ it.startsWith("bestmove") }, 4000)
        } catch (e: Exception) {
            // 무시
        }
    }

    fun close() {
        try {
            send("quit")
        } catch (e: Exception) {
            // 무시
        }
        try {
            stdin?.close()
        } catch (e: Exception) {
            // 무시
        }
        try {
            process?.destroy()
        } catch (e: Exception) {
            // 무시
        }
        reader?.interrupt()
        process = null
        stdin = null
        stdout = null
        reader = null
        lines.clear()
    }

    private fun send(cmd: String) {
        val w = stdin ?: throw IOException("engine is not running")
        w.write(cmd)
        w.write("\n")
        w.flush()
    }

    private fun waitFor(predicate: (String) -> Boolean, timeoutMs: Long): String? {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (true) {
            val left = deadline - System.currentTimeMillis()
            if (left <= 0) return null
            val line = try {
                lines.poll(minOf(left, 500), TimeUnit.MILLISECONDS)
            } catch (e: InterruptedException) {
                return null
            } ?: continue
            if (predicate(line)) return line
        }
    }
}
