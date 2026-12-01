package com.ryujini.jinijanggi

import android.content.Context
import android.database.MatrixCursor
import androidx.test.core.app.ApplicationProvider
import com.ryujini.jinijanggi.engine.GemmaRunner
import com.ryujini.jinijanggi.game.Charim
import com.ryujini.jinijanggi.game.Board
import com.ryujini.jinijanggi.game.Fen
import com.ryujini.jinijanggi.game.Rules
import com.ryujini.jinijanggi.game.Side
import com.ryujini.jinijanggi.model.JiniModelShareProvider
import com.ryujini.jinijanggi.model.ModelShare
import com.ryujini.jinijanggi.model.ModelStatus
import com.ryujini.jinijanggi.model.ModelStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.IOException

/**
 * 온디바이스 Gemma 4 모델 — 이 앱에 두는 파일, 다른 지니 앱과 나눠 주는 provider,
 * 그리고 Gemma 에 보내는 물음.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class GemmaModelTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun store(): ModelStore {
        val s = ModelStore(context)
        s.delete()
        return s
    }

    /* ---------------- 모델 파일 ---------------- */

    @Test
    fun noModelMeansNotReady() {
        val s = store()
        val st = s.status()
        assertFalse(st.ready)
        assertEquals(0L, st.sizeBytes)
        assertTrue(st.summary.contains("모델 없음"))
    }

    @Test
    fun savedModelIsReadyAndReportsItsSize() {
        val s = store()
        s.dir.mkdirs()
        s.file.writeBytes(ByteArray(4096))
        assertTrue("정해 둔 크기보다 크면 준비 완료", s.status(minBytes = 1024).ready)
        assertFalse("아직 작으면(내려받는 중) 준비 완료가 아닙니다", s.status(minBytes = 1_000_000).ready)
        assertEquals(4096L, s.status().sizeBytes)
        s.delete()
        assertFalse(s.status(minBytes = 1024).ready)
    }

    @Test
    fun importFromStreamWritesTheModelFile() {
        val s = store()
        val payload = ByteArray(4096) { it.toByte() }
        s.importFrom(payload.inputStream(), payload.size.toLong(), minBytes = 1024L)
        assertTrue(s.file.isFile)
        assertEquals(payload.size.toLong(), s.file.length())
        s.delete()
    }

    @Test
    fun importRejectsFileThatIsTooSmall() {
        val s = store()
        val small = ByteArray(1024)
        val error = runCatching { s.importFrom(small.inputStream(), small.size.toLong()) }.exceptionOrNull()
        assertTrue("받다 만 파일은 거부해야 합니다", error is IOException)
        s.delete()
    }

    /* ---------------- 다른 앱과 나누기 ---------------- */

    @Test
    fun statusRowIsReadBackFromCursor() {
        val c = MatrixCursor(JiniModelShareProvider.COLUMNS)
        c.addRow(arrayOf<Any>("gemma-4-liteRT", "gemma4.task", 555_000_000L, 1, "1"))
        assertTrue(c.moveToFirst())
        val st = ModelShare.fromCursor(c) { name -> c.getColumnIndex(name) }
        assertTrue(st.ready)
        assertEquals("555MB", st.sizeLabel)
        assertEquals(ModelStatus.MODEL_ID, st.modelId)
        assertEquals("1", st.version)
    }

    @Test
    fun providerServesStatusAndModelFile() {
        val s = ModelStore(context)
        s.delete()
        val provider = Robolectric.buildContentProvider(JiniModelShareProvider::class.java).create().get()

        // 모델이 없을 때: ready=0, 파일은 열리지 않습니다.
        val empty = provider.query(ModelShare.statusUri(JiniModelShareProvider.AUTHORITY_SELF), null, null, null, null)!!
        assertTrue(empty.moveToFirst())
        assertEquals(0, empty.getInt(empty.getColumnIndex("ready")))
        empty.close()
        val notFound = runCatching {
            provider.openFile(ModelShare.modelUri(JiniModelShareProvider.AUTHORITY_SELF), "r")
        }.exceptionOrNull()
        assertTrue("모델이 없으면 열리지 않아야 합니다", notFound is java.io.FileNotFoundException)

        // 모델 파일을 두면 그대로 읽을 수 있고 크기도 알려 줍니다.
        s.dir.mkdirs()
        s.file.writeBytes(ByteArray(8192))
        val withModel = provider.query(ModelShare.statusUri(JiniModelShareProvider.AUTHORITY_SELF), null, null, null, null)!!
        assertTrue(withModel.moveToFirst())
        assertEquals(8192L, withModel.getLong(withModel.getColumnIndex("size_bytes")))
        withModel.close()
        // (모델이 있을 때의 openFile 은 실기기에서 ParcelFileDescriptor.open 으로 열립니다.
        //  Robolectric 은 java.io.FileDescriptor 내부 필드 접근을 막아 여기서는 검증하지 않습니다.)
        s.delete()
    }

    @Test
    fun thisAppDoesNotShareWithItself() {
        val shared = ModelShare.findShared(context, selfAuthority = JiniModelShareProvider.AUTHORITY_SELF)
        assertNull("자기 자신은 공유 대상에서 뺍니다", shared)
        assertTrue(
            "지니 앱 네 개의 공유 주소를 알고 있어야 합니다",
            ModelShare.AUTHORITIES.containsAll(
                listOf(
                    "com.ryujini.cleanshieldbrowser.modelshare",
                    "com.ryujini.jinijanggi.modelshare",
                    "com.ryujini.jakolivesubtitle.modelshare",
                    "com.ryujini.jiniphoto.modelshare"
                )
            )
        )
    }

    /* ---------------- Gemma 에 보내는 물음 ---------------- */

    @Test
    fun gemmaPromptCarriesPositionAndLegalMoves() {
        val board: Board = Board.initial(Charim.MA_SANG_SANG_MA, Charim.MA_SANG_SANG_MA)
        val legal = Rules.legalMoves(board, Side.CHO)
        val prompt = GemmaRunner.prompt(Fen.of(board, Side.CHO), Side.CHO, legal)
        assertTrue(prompt.contains(Fen.of(board, Side.CHO)))
        assertTrue(prompt.contains(legal.first().uci()))
        assertTrue("한 수만 답하라고 해야 합니다", prompt.contains("move only"))
        assertTrue(prompt.trim().endsWith("Answer:"))
    }

    @Test
    fun gemmaReplyIsReadAsALegalMove() {
        val board: Board = Board.initial(Charim.MA_SANG_SANG_MA, Charim.MA_SANG_SANG_MA)
        val legal = Rules.legalMoves(board, Side.CHO)
        val expected = legal.last().uci()
        val promptLike = "정답은 $expected 입니다"
        val picked = com.ryujini.jinijanggi.engine.MoveReply.chooseMove(promptLike, legal)
        assertEquals(expected, picked?.uci())
    }

    @Test
    fun modelFileForGemmaMustExist() {
        val missing = File(context.filesDir, "models/없는모델.task")
        val result = GemmaRunner.chooseMove(
            context,
            missing,
            "9/9/9/9/9/9/9/9/9 w - - 0 1",
            Side.CHO,
            emptyList()
        )
        assertNull("모델이 없으면 수를 고르지 않습니다", result)
    }
}
