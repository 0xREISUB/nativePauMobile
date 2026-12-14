package com.kampus.pau.notify

import android.app.DownloadManager
import android.content.Context
import android.os.Environment
import android.webkit.URLUtil
import androidx.core.net.toUri
import com.kampus.pau.data.EdsClient

object Downloads {
    /** Dosyayı İndirilenler/Kampüs klasörüne indirir; bitince sistem bildirimi açmayı sağlar. */
    fun enqueue(ctx: Context, url: String, name: String?, cookie: String?, mime: String? = null): String {
        val file = (name?.takeIf { it.contains('.') } ?: URLUtil.guessFileName(url, null, mime))
            .replace(Regex("""[\\/:*?"<>|]"""), "_")
        val req = DownloadManager.Request(url.toUri())
            .setTitle(file)
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "Kampüs/$file")
            .addRequestHeader("User-Agent", EdsClient.UA)
        cookie?.let { req.addRequestHeader("Cookie", it) }
        mime?.let { req.setMimeType(it) }
        (ctx.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).enqueue(req)
        return file
    }
}
