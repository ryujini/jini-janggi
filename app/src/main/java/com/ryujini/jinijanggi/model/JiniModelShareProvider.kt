package com.ryujini.jinijanggi.model

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import java.io.File
import java.io.FileNotFoundException

/**
 * 이 앱이 내려받아 둔 온디바이스 Gemma 4 모델을 같은 서명 키의 다른 지니 앱에 나눠 주는 provider.
 *
 *   content://com.ryujini.jinijanggi.modelshare/status → model_id, file_name, size_bytes, ready(1/0), version
 *   content://com.ryujini.jinijanggi.modelshare/model  → openFile(uri, "r") 로 읽기 전용 파일
 *
 * `com.ryujini.permission.JINI_MODEL_SHARE` 는 protectionLevel=signature 라서,
 * 같은 릴리스 서명 키로 서명된 지니 앱만 이 provider 를 읽을 수 있습니다.
 * 모델이 없거나 내려받는 중이면 status 가 ready=0 이고 model 은 열리지 않습니다.
 */
class JiniModelShareProvider : ContentProvider() {

    override fun onCreate(): Boolean = true

    private fun store(): ModelStore = ModelStore(requireNotNull(context))

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
    ): Cursor? {
        val path = uri.path?.trim('/') ?: return null
        if (path != "status") return null
        val status: ModelStatus = store().status()
        val cursor = MatrixCursor(COLUMNS)
        cursor.addRow(
            arrayOf<Any>(
                status.modelId,
                status.fileName,
                status.sizeBytes,
                if (status.ready) 1 else 0,
                status.version
            )
        )
        return cursor
    }

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        val path = uri.path?.trim('/')
        if (path != "model" || (mode != "r" && mode != "rt")) {
            throw FileNotFoundException("읽기만 지원합니다: $uri")
        }
        val file: File = store().file
        if (!file.isFile) throw FileNotFoundException("모델이 아직 없습니다")
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun getType(uri: Uri): String? = when (uri.path?.trim('/')) {
        "status" -> "vnd.android.cursor.dir/vnd.ryujini.model"
        "model" -> "application/octet-stream"
        else -> null
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?
    ): Int = 0

    companion object {
        val COLUMNS = arrayOf("model_id", "file_name", "size_bytes", "ready", "version")
        const val AUTHORITY_SELF = "com.ryujini.jinijanggi.modelshare"
    }
}
