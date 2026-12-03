package com.yiqiu.shirohaquiz.importer.parser

/** RFC-style comma records. Quoted newlines remain in the field, including CRLF. */
internal object CsvRecords {
    data class Record(val line: Int, val cells: List<String>)

    fun read(source: String): List<Record> {
        val records = mutableListOf<Record>()
        val fields = mutableListOf<String>()
        val field = StringBuilder()
        var firstLine = 1
        var line = 1
        var i = 0
        var inQuotes = false
        var afterQuote = false
        fun finishField() {
            fields += field.toString()
            field.clear()
            afterQuote = false
        }
        fun finishRecord() {
            finishField()
            records += Record(firstLine, fields.toList())
            fields.clear()
        }
        while (i < source.length) {
            val ch = source[i++]
            when {
                ch == '"' && inQuotes -> {
                    if (source.getOrNull(i) == '"') {
                        field.append('"')
                        i++
                    } else {
                        inQuotes = false
                        afterQuote = true
                    }
                }
                ch == '\n' || ch == '\r' -> {
                    val crlf = ch == '\r' && source.getOrNull(i) == '\n'
                    if (inQuotes) {
                        field.append(ch)
                        if (crlf) field.append('\n')
                    } else finishRecord()
                    if (crlf) i++
                    line++
                    if (!inQuotes) firstLine = line
                }
                inQuotes -> field.append(ch)
                ch == ',' -> finishField()
                ch == '"' && field.isEmpty() && !afterQuote -> inQuotes = true
                else -> {
                    require(!afterQuote && ch != '"') { "CSV 第 ${line} 行引号或分隔符错误，请修正原文件。" }
                    field.append(ch)
                }
            }
        }
        require(!inQuotes) { "CSV 从第 ${firstLine} 行起引号未闭合，无法确定后续记录边界。" }
        if (fields.isNotEmpty() || field.isNotEmpty() || afterQuote) finishRecord()
        return records
    }
}
