package io.github.periodictable.maintain.data

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.nio.file.Files

class BackupFileWriterTest {
    @Test
    fun successfulWriteIsReadBackBeforeReportingSuccess() {
        val destination = FakeDestination("old")
        val payload = "new-backup".toByteArray()

        BackupFileWriter(destination::openInput, destination::openOutput).write(payload)

        assertArrayEquals(payload, destination.content)
        assertEqualsReadCount(destination, 2)
    }

    @Test
    fun interruptedOverwriteRestoresThePreviousBackup() {
        val destination = FakeDestination("previous-valid-backup")
        destination.failNextWriteAfterBytes = 3

        val error = assertThrows(IOException::class.java) {
            BackupFileWriter(destination::openInput, destination::openOutput)
                .write("replacement-backup".toByteArray())
        }

        assertArrayEquals("previous-valid-backup".toByteArray(), destination.content)
        assertTrue(error.message.orEmpty().contains("恢复"))
    }

    @Test
    fun mismatchedReadBackIsTreatedAsFailure() {
        val destination = FakeDestination("old")
        destination.corruptReadOnCall = 2

        val error = assertThrows(IOException::class.java) {
            BackupFileWriter(destination::openInput, destination::openOutput)
                .write("new".toByteArray())
        }

        assertArrayEquals("old".toByteArray(), destination.content)
        assertTrue(error.message.orEmpty().contains("校验"))
    }

    @Test
    fun utf8WriteIsMeasuredAndReadBackAsUtf8Bytes() {
        val destination = FakeDestination("old")
        val text = "中文备份\n😀"

        BackupFileWriter(destination::openInput, destination::openOutput).writeUtf8(text)

        assertArrayEquals(text.toByteArray(Charsets.UTF_8), destination.content)
    }

    @Test
    fun oversizedUtf8WriteRestoresExistingBackupAndLeavesNoSnapshot() {
        val destination = FakeDestination("previous")
        val temporaryDirectory = Files.createTempDirectory("backup-writer-test").toFile()
        try {
            val error = assertThrows(IOException::class.java) {
                BackupFileWriter(
                    openInput = destination::openInput,
                    openOutput = destination::openOutput,
                    maxBytes = 8,
                    tempDirectory = temporaryDirectory,
                ).writeUtf8("超过八个字节")
            }

            assertArrayEquals("previous".toByteArray(), destination.content)
            assertTrue(error.message.orEmpty().contains("恢复"))
            assertTrue(temporaryDirectory.listFiles().orEmpty().isEmpty())
        } finally {
            temporaryDirectory.deleteRecursively()
        }
    }

    @Test
    fun failedRecoveryKeepsPrivateSnapshotForManualRecovery() {
        val destination = FakeDestination("previous-valid-backup")
        destination.failEveryWriteAfterBytes = 4
        val temporaryDirectory = Files.createTempDirectory("backup-recovery-test").toFile()
        try {
            val error = assertThrows(IOException::class.java) {
                BackupFileWriter(
                    openInput = destination::openInput,
                    openOutput = destination::openOutput,
                    tempDirectory = temporaryDirectory,
                ).writeUtf8("replacement")
            }

            assertTrue(error.message.orEmpty().contains("快照已保留"))
            assertTrue(error.message.orEmpty().none { it == '\\' || it == '/' })
            val snapshots = temporaryDirectory.listFiles().orEmpty()
            assertEquals(1, snapshots.size)
            assertArrayEquals(
                "previous-valid-backup".toByteArray(),
                snapshots.single().readBytes(),
            )
        } finally {
            temporaryDirectory.deleteRecursively()
        }
    }

    private fun assertEqualsReadCount(destination: FakeDestination, expected: Int) {
        assertTrue(
            "expected $expected reads, got ${destination.readCount}",
            destination.readCount == expected,
        )
    }

    private class FakeDestination(initial: String) {
        var content: ByteArray = initial.toByteArray()
        var failNextWriteAfterBytes: Int? = null
        var failEveryWriteAfterBytes: Int? = null
        var corruptReadOnCall: Int? = null
        var readCount = 0

        fun openInput(): InputStream? {
            readCount++
            val snapshot = if (readCount == corruptReadOnCall) {
                byteArrayOf('!'.code.toByte())
            } else {
                content.copyOf()
            }
            return ByteArrayInputStream(snapshot)
        }

        fun openOutput(): OutputStream {
            content = ByteArray(0)
            val failureAt = failNextWriteAfterBytes ?: failEveryWriteAfterBytes
            failNextWriteAfterBytes = null
            return object : ByteArrayOutputStream() {
                override fun write(bytes: ByteArray, offset: Int, length: Int) {
                    val accepted = failureAt?.coerceAtMost(length) ?: length
                    super.write(bytes, offset, accepted)
                    content = toByteArray()
                    if (failureAt != null) {
                        throw IOException("simulated provider interruption")
                    }
                }

                override fun close() {
                    content = toByteArray()
                }
            }
        }
    }
}
