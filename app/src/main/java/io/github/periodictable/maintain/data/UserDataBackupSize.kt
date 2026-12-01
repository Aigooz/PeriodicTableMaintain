package io.github.periodictable.maintain.data

internal object UserDataBackupSize {
    fun requireWithinLimit(json: String) {
        val limit = UserDataLimits.MAX_BACKUP_BYTES
        var bytes = 0L
        var index = 0
        while (index < json.length) {
            val first = json[index]
            bytes += when {
                first.code < 0x80 -> 1
                first.code < 0x800 -> 2
                first.isHighSurrogate() -> {
                    require(index + 1 < json.length && json[index + 1].isLowSurrogate()) {
                        "备份 JSON 包含未配对的 UTF-16 代理字符"
                    }
                    index++
                    4
                }
                first.isLowSurrogate() ->
                    throw IllegalArgumentException("备份 JSON 包含未配对的 UTF-16 代理字符")

                else -> 3
            }
            if (bytes > limit) {
                throw IllegalArgumentException("备份内容超过 UTF-8 字节上限")
            }
            index++
        }
    }
}
