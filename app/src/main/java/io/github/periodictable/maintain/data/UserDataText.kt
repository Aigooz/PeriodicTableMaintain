package io.github.periodictable.maintain.data

internal object UserDataText {
    fun utf8ByteCount(value: CharSequence, location: String): Long {
        var count = 0L
        var index = 0
        while (index < value.length) {
            val first = value[index]
            when {
                first.code < 0x80 -> count += 1
                first.code < 0x800 -> count += 2
                first.isHighSurrogate() -> {
                    require(index + 1 < value.length && value[index + 1].isLowSurrogate()) {
                        "$location 包含未配对的 UTF-16 代理字符"
                    }
                    count += 4
                    index++
                }
                first.isLowSurrogate() ->
                    throw IllegalArgumentException("$location 包含未配对的 UTF-16 代理字符")

                else -> count += 3
            }
            index++
        }
        return count
    }

    fun requireWellFormedUtf16(value: String, location: String) {
        utf8ByteCount(value, location)
    }
}
