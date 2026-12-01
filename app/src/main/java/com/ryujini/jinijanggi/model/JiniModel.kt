package com.ryujini.jinijanggi.model

import android.content.Context
import android.net.Uri
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * 온디바이스 Gemma 4 모델 하나를 이 앱 안에서 다루는 곳.
 *
 * 지니 앱들은 각자 같은 모델(수백 MB)을 내려받으면 용량이 네 배가 됩니다. 그래서
 *  · 처음 '온디바이스 Gemma 4'를 고른 앱이 한 번만 내려받아 `filesDir/models/` 에 두고,
 *  · 같은 릴리스 서명 키로 서명된 다른 지니 앱들은 [JiniModelShareProvider] 로 그 파일을
 *    그대로 넘겨받습니다(`content://<패키지>.modelshare/model`).
 *
 * 넘겨받은 앱은 자기 저장소에 한 벌 복사해 두고, 다시 다른 앱에 나눠 줍니다.
 * (MediaPipe 같은 추론 엔진은 파일 경로를 요구해서, 디스크립터를 그대로 쓸 수는 없습니다.)
 */
data class ModelStatus(
    val ready: Boolean,
    val modelId: String = MODEL_ID,
    val fileName: String = FILE_NAME,
    val sizeBytes: Long = 0L,
    val version: String = FORMAT_VERSION,
    val source: String = ""
) {
    val sizeLabel: String
        get() = when {
            sizeBytes <= 0L -> ""
            sizeBytes >= 1_000_000_000L -> "%.1fGB".format(sizeBytes / 1_000_000_000.0)
            else -> "%dMB".format(sizeBytes / 1_000_000L)
        }

    /** 설정 화면에 한 줄로 보여 줄 안내. */
    val summary: String
        get() = when {
            ready && sizeLabel.isNotEmpty() -> "모델 준비됨 · $sizeLabel"
            ready -> "모델 준비됨"
            else -> "모델 없음 · 아직 내려받지 않았습니다"
        }

    companion object {
        /** 모델 형식이 바뀌면 올립니다. 다르면 다시 받도록 안내합니다. */
        const val FORMAT_VERSION = "1"
        const val MODEL_ID = "gemma-4-liteRT"
        const val FILE_NAME = "gemma4.task"

        /** 이보다 작으면 내려받다 만 파일로 봅니다. */
        const val MIN_BYTES = 50L * 1024 * 1024

        val NONE = ModelStatus(ready = false)
    }
}

/** 모델 파일 한 벌을 이 앱 저장소에 두고 관리합니다. */
class ModelStore(private val context: Context) {

    val dir: File get() = File(context.filesDir, "models")
    val file: File get() = File(dir, ModelStatus.FILE_NAME)
    private val partial: File get() = File(dir, ModelStatus.FILE_NAME + ".part")

    fun status(source: String = "local", minBytes: Long = ModelStatus.MIN_BYTES): ModelStatus {
        val f = file
        val ready = f.isFile && f.length() >= minBytes
        return ModelStatus(
            ready = ready,
            sizeBytes = if (f.isFile) f.length() else 0L,
            source = if (ready) source else ""
        )
    }

    fun ready(): Boolean = status().ready

    fun delete() {
        runCatching { file.delete() }
        runCatching { partial.delete() }
    }

    /** URL 에서 내려받아 모델 자리에 놓습니다. 도중에 실패하면 기존 모델은 그대로 둡니다. */
    fun download(url: String, onProgress: (Long, Long) -> Unit = { _, _ -> }): File {
        dir.mkdirs()
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15_000
            readTimeout = 60_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "jini-janggi-android")
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) throw IOException("모델 내려받기 실패(코드 $code)")
            val total = conn.contentLengthLong
            conn.inputStream.use { input ->
                save(input, total, ModelStatus.MIN_BYTES, onProgress)
            }
            return file
        } finally {
            conn.disconnect()
            runCatching { partial.delete() }
        }
    }

    /** 다른 앱(ContentProvider)이나 기기에 있는 파일에서 모델을 복사해 옵니다. */
    fun importFrom(
        input: InputStream,
        totalBytes: Long? = null,
        minBytes: Long = ModelStatus.MIN_BYTES,
        onProgress: (Long, Long) -> Unit = { _, _ -> }
    ): File {
        input.use { save(it, totalBytes ?: -1L, minBytes, onProgress) }
        return file
    }

    private fun save(input: InputStream, total: Long, minBytes: Long, onProgress: (Long, Long) -> Unit) {
        dir.mkdirs()
        var done = 0L
        partial.outputStream().use { out ->
            val buf = ByteArray(256 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                out.write(buf, 0, n)
                done += n
                onProgress(done, total)
            }
        }
        if (done < minBytes) {
            throw IOException("받은 모델이 너무 작습니다(${done / 1024}KB)")
        }
        if (total > 0 && done < total) {
            throw IOException("모델을 끝까지 받지 못했습니다(${done / 1_048_576}MB / ${total / 1_048_576}MB)")
        }
        if (file.exists()) file.delete()
        if (!partial.renameTo(file)) throw IOException("모델 파일을 저장하지 못했습니다")
    }

    companion object {
        /**
         * 처음 내려받을 때 기본으로 쓰는 주소 — LiteRT 용 Gemma 3 1B int4 (555MB).
         * 설정에서 주소를 바꾸거나, 기기에 받아 둔 Gemma 4 파일을 직접 불러올 수 있습니다.
         */
        const val DEFAULT_URL =
            "https://huggingface.co/nikhil2024/gemma3-1b-it-litert-mirror/resolve/main/gemma3-1b-it-int4.task"
    }
}

/**
 * 같은 서명 키로 서명된 다른 지니 앱이 나눠 주는 모델을 찾아 옵니다.
 *
 * 각 앱은 `content://<패키지>.modelshare/status` 와 `/model` 을 열어 두고,
 * `com.ryujini.permission.JINI_MODEL_SHARE`(signature) 권한이 있는 앱에만 응답합니다.
 */
object ModelShare {

    const val AUTHORITY_SUFFIX = ".modelshare"
    const val PERMISSION = "com.ryujini.permission.JINI_MODEL_SHARE"

    /** 지니 앱 네 개의 공유 주소(이 앱 포함). */
    val AUTHORITIES: List<String> = listOf(
        "com.ryujini.cleanshieldbrowser$AUTHORITY_SUFFIX",
        "com.ryujini.jinijanggi$AUTHORITY_SUFFIX",
        "com.ryujini.jakolivesubtitle$AUTHORITY_SUFFIX",
        "com.ryujini.jiniphoto$AUTHORITY_SUFFIX"
    )

    fun statusUri(authority: String): Uri = Uri.parse("content://$authority/status")
    fun modelUri(authority: String): Uri = Uri.parse("content://$authority/model")

    /** 다른 앱이 나눠 줄 모델이 있는지 찾습니다. (이 앱 자신은 뺍니다.) */
    fun findShared(context: Context, selfAuthority: String? = null): Pair<String, ModelStatus>? {
        for (authority in AUTHORITIES) {
            if (authority == selfAuthority) continue
            val st = queryStatus(context, authority) ?: continue
            if (st.ready) return authority to st
        }
        return null
    }

    /** 그 주소의 `/status` 를 읽습니다. 앱이 없거나 권한이 없으면 null. */
    fun queryStatus(context: Context, authority: String): ModelStatus? = try {
        context.contentResolver.query(statusUri(authority), null, null, null, null)?.use { c ->
            if (!c.moveToFirst()) {
                ModelStatus(ready = false, source = authority)
            } else {
                fromCursor(c) { name -> c.getColumnIndex(name) }.copy(source = authority)
            }
        }
    } catch (e: SecurityException) {
        null
    } catch (e: Exception) {
        null
    }

    /** 커서 한 줄을 [ModelStatus] 로. (시험에서도 그대로 씁니다.) */
    fun fromCursor(c: android.database.Cursor, columnIndex: (String) -> Int): ModelStatus {
        fun text(name: String): String {
            val i = columnIndex(name)
            return if (i >= 0 && !c.isNull(i)) c.getString(i).orEmpty() else ""
        }
        val readyText = text("ready")
        return ModelStatus(
            ready = readyText == "1" || readyText.equals("true", ignoreCase = true),
            modelId = text("model_id").ifEmpty { ModelStatus.MODEL_ID },
            fileName = text("file_name").ifEmpty { ModelStatus.FILE_NAME },
            sizeBytes = text("size_bytes").toLongOrNull() ?: 0L,
            version = text("version").ifEmpty { ModelStatus.FORMAT_VERSION }
        )
    }

    /** 다른 앱의 모델 파일을 이 앱 저장소로 복사해 옵니다. */
    fun import(
        context: Context,
        authority: String,
        store: ModelStore,
        onProgress: (Long, Long) -> Unit = { _, _ -> }
    ): File {
        val shared = queryStatus(context, authority) ?: throw IOException("$authority 의 모델 정보를 읽지 못했습니다")
        val fd = context.contentResolver.openFileDescriptor(modelUri(authority), "r")
            ?: throw IOException("$authority 의 모델 파일을 열지 못했습니다")
        return fd.use { pfd ->
            java.io.FileInputStream(pfd.fileDescriptor).use { input ->
                store.importFrom(input, shared.sizeBytes.takeIf { it > 0 }, onProgress = onProgress)
            }
        }
    }
}
