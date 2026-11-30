package com.focuslock.fl.enforcement

import android.content.Context
import android.content.pm.PackageManager
import com.focuslock.fl.domain.SystemAllowlistEvaluator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku

object ShizukuSuspender {

    private val PACKAGE_NAME_REGEX = Regex("^[a-zA-Z0-9_.]+$")

    fun isBinderAlive(): Boolean {
        return try {
            Shizuku.pingBinder()
        } catch (_: Throwable) {
            false
        }
    }

    fun isReadyAndGranted(): Boolean {
        return try {
            if (!Shizuku.pingBinder()) return false
            if (Shizuku.isPreV11()) return false
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        } catch (_: Throwable) {
            false
        }
    }

    fun requestPermissionIfNeeded(requestCode: Int = 1001) {
        try {
            if (!Shizuku.pingBinder()) return
            if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
                Shizuku.requestPermission(requestCode)
            }
        } catch (_: Throwable) {
        }
    }

    /**
     * Đóng băng toàn bộ ứng dụng ngoài Whitelist ở cấp hệ điều hành thông qua Shizuku (`cmd package suspend`).
     * Trả về tập các gói thực tế đã gửi lệnh đóng băng để khôi phục chính xác khi hết phiên.
     */
    suspend fun suspendNonWhitelistedApps(
        context: Context,
        whitelistedPackages: Set<String>
    ): Set<String> = withContext(Dispatchers.IO) {
        if (!isReadyAndGranted()) return@withContext emptySet()

        val targets = SystemAllowlistEvaluator
            .computeSuspendablePackages(context, whitelistedPackages)
            .filter { PACKAGE_NAME_REGEX.matches(it) }

        if (targets.isEmpty()) return@withContext emptySet()

        val succeeded = mutableSetOf<String>()
        targets.chunked(25).forEach { batch ->
            val command = buildString {
                append("cmd package suspend ")
                append(batch.joinToString(" "))
            }
            if (runShizukuShellCommand(command)) {
                succeeded.addAll(batch)
            }
        }
        succeeded
    }

    /**
     * Gỡ đóng băng toàn bộ gói đã lưu (kèm quét an toàn các ứng dụng khởi chạy còn sót).
     */
    suspend fun unsuspendAllApps(
        context: Context,
        previouslySuspended: Set<String>
    ) = withContext(Dispatchers.IO) {
        if (!isReadyAndGranted()) return@withContext

        val allCandidates = (previouslySuspended +
            SystemAllowlistEvaluator.computeSuspendablePackages(context, emptySet()))
            .filter { PACKAGE_NAME_REGEX.matches(it) }
            .distinct()

        allCandidates.chunked(25).forEach { batch ->
            val command = buildString {
                append("cmd package unsuspend ")
                append(batch.joinToString(" "))
            }
            runShizukuShellCommand(command)
        }
    }

    private fun runShizukuShellCommand(command: String): Boolean {
        return try {
            val newProcessMethod = Shizuku::class.java.getDeclaredMethod(
                "newProcess",
                Array<String>::class.java,
                Array<String>::class.java,
                String::class.java
            ).apply {
                isAccessible = true
            }

            val process = newProcessMethod.invoke(
                null,
                arrayOf("sh", "-c", command),
                null,
                null
            ) as? Process ?: return false

            process.outputStream.close()
            process.inputStream.bufferedReader().use { it.readText() }
            process.errorStream.bufferedReader().use { it.readText() }
            val exitCode = process.waitFor()
            exitCode == 0
        } catch (_: Throwable) {
            false
        }
    }
}
