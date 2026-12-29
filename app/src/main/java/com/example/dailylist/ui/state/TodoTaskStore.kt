package com.example.dailylist.ui.state

import com.example.dailylist.ui.model.DueBucket
import com.example.dailylist.ui.model.SubTask
import com.example.dailylist.ui.model.TodoCategory
import com.example.dailylist.ui.model.TodoItem
import com.example.dailylist.ui.model.TodoPriority
import java.io.File

interface TodoTaskStore {
    fun loadTasks(): List<TodoItem>
    fun saveTasks(tasks: List<TodoItem>)
}

class InMemoryTodoTaskStore(
    initialTasks: List<TodoItem> = emptyList()
) : TodoTaskStore {
    private var tasks: List<TodoItem> = initialTasks

    override fun loadTasks(): List<TodoItem> = tasks

    override fun saveTasks(tasks: List<TodoItem>) {
        this.tasks = tasks
    }
}

class FileTodoTaskStore(
    private val file: File
) : TodoTaskStore {
    override fun loadTasks(): List<TodoItem> {
        if (!file.exists()) return emptyList()
        return runCatching {
            TodoJsonCodec.decodeTasks(file.readText(Charsets.UTF_8))
        }.getOrDefault(emptyList())
    }

    override fun saveTasks(tasks: List<TodoItem>) {
        runCatching {
            val parent = file.parentFile
            if (parent != null && !parent.exists()) {
                parent.mkdirs()
            }
            val encoded = TodoJsonCodec.encodeTasks(tasks)
            val tempFile = File(file.parentFile, "${file.name}.tmp")
            tempFile.writeText(encoded, Charsets.UTF_8)
            if (!tempFile.renameTo(file)) {
                file.writeText(encoded, Charsets.UTF_8)
                tempFile.delete()
            }
        }
    }

    companion object {
        const val FILE_NAME = "tasks.json"
    }
}

internal object TodoJsonCodec {

    fun encodeTasks(tasks: List<TodoItem>): String = buildString {
        append('[')
        tasks.forEachIndexed { index, task ->
            if (index > 0) append(',')
            append('{')
            appendStringField("id", task.id).append(',')
            appendStringField("title", task.title).append(',')
            appendStringField("notes", task.notes).append(',')
            append("\"isCompleted\":").append(task.isCompleted).append(',')
            appendStringField("priority", task.priority.name).append(',')
            appendStringField("category", task.category.name).append(',')
            appendStringField("dueBucket", task.dueBucket.name).append(',')
            if (task.dueTime != null) {
                appendStringField("dueTime", task.dueTime).append(',')
            } else {
                append("\"dueTime\":null,")
            }
            append("\"alarmEnabled\":").append(task.alarmEnabled).append(',')
            append("\"isPinned\":").append(task.isPinned).append(',')
            append("\"completedAtMillis\":").append(task.completedAtMillis ?: "null").append(',')
            append("\"subtasks\":[")
            task.subtasks.forEachIndexed { subIndex, sub ->
                if (subIndex > 0) append(',')
                append('{')
                appendStringField("id", sub.id).append(',')
                appendStringField("title", sub.title).append(',')
                append("\"isDone\":").append(sub.isDone)
                append('}')
            }
            append("]}")
        }
        append(']')
    }

    fun decodeTasks(json: String): List<TodoItem> {
        val trimmed = json.trim()
        if (trimmed.isEmpty()) return emptyList()
        val parsed = MiniJsonParser(trimmed).parseValue() as? List<*> ?: return emptyList()
        return parsed.mapNotNull { entry ->
            val obj = entry as? Map<*, *> ?: return@mapNotNull null
            val title = obj["title"] as? String ?: return@mapNotNull null
            val id = (obj["id"] as? String).takeUnless { it.isNullOrBlank() } ?: return@mapNotNull null
            val notes = obj["notes"] as? String ?: ""
            val isCompleted = obj["isCompleted"] as? Boolean ?: false
            val priority = TodoPriority.entries.firstOrNull { it.name == obj["priority"] as? String }
                ?: TodoPriority.NONE
            val category = TodoCategory.entries.firstOrNull { it.name == obj["category"] as? String }
                ?: TodoCategory.PERSONAL
            val dueBucket = DueBucket.entries.firstOrNull { it.name == obj["dueBucket"] as? String }
                ?: DueBucket.TODAY
            val dueTime = obj["dueTime"] as? String
            val alarmEnabled = obj["alarmEnabled"] as? Boolean ?: true
            val isPinned = obj["isPinned"] as? Boolean ?: false
            val completedAtMillis = (obj["completedAtMillis"] as? Number)?.toLong()
            val subtasksRaw = obj["subtasks"] as? List<*> ?: emptyList<Any>()
            val subtasks = subtasksRaw.mapNotNull { subEntry ->
                val subObj = subEntry as? Map<*, *> ?: return@mapNotNull null
                val subTitle = subObj["title"] as? String ?: return@mapNotNull null
                val subId = (subObj["id"] as? String).takeUnless { it.isNullOrBlank() }
                    ?: return@mapNotNull null
                SubTask(
                    id = subId,
                    title = subTitle,
                    isDone = subObj["isDone"] as? Boolean ?: false
                )
            }
            TodoItem(
                id = id,
                title = title,
                notes = notes,
                isCompleted = isCompleted,
                priority = priority,
                category = category,
                dueBucket = dueBucket,
                dueTime = dueTime,
                alarmEnabled = alarmEnabled,
                isPinned = isPinned,
                completedAtMillis = completedAtMillis,
                subtasks = subtasks
            )
        }
    }

    private fun StringBuilder.appendStringField(key: String, value: String): StringBuilder {
        append('"').append(escape(key)).append("\":\"").append(escape(value)).append('"')
        return this
    }

    private fun escape(value: String): String = buildString(value.length) {
        for (ch in value) {
            when (ch) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\b' -> append("\\b")
                '\u000C' -> append("\\f")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> {
                    if (ch.code < 0x20) {
                        append("\\u").append(ch.code.toString(16).padStart(4, '0'))
                    } else {
                        append(ch)
                    }
                }
            }
        }
    }
}

private class MiniJsonParser(private val input: String) {
    private var index = 0

    fun parseValue(): Any? {
        skipWhitespace()
        if (index >= input.length) throw IllegalArgumentException("Unexpected end of JSON")
        return when (input[index]) {
            '{' -> parseObject()
            '[' -> parseArray()
            '"' -> parseString()
            't' -> parseLiteral("true", true)
            'f' -> parseLiteral("false", false)
            'n' -> parseLiteral("null", null)
            '-', in '0'..'9' -> parseLong()
            else -> throw IllegalArgumentException("Unexpected character '${input[index]}' at index $index")
        }
    }

    private fun parseLong(): Long {
        val start = index
        if (peek('-')) index++
        while (index < input.length && input[index].isDigit()) {
            index++
        }
        return input.substring(start, index).toLong()
    }

    private fun parseObject(): Map<String, Any?> {
        expect('{')
        val map = LinkedHashMap<String, Any?>()
        skipWhitespace()
        if (peek('}')) {
            index++
            return map
        }
        while (true) {
            skipWhitespace()
            val key = parseString()
            skipWhitespace()
            expect(':')
            val value = parseValue()
            map[key] = value
            skipWhitespace()
            when {
                peek(',') -> index++
                peek('}') -> {
                    index++
                    return map
                }
                else -> throw IllegalArgumentException("Expected ',' or '}' at index $index")
            }
        }
    }

    private fun parseArray(): List<Any?> {
        expect('[')
        val list = ArrayList<Any?>()
        skipWhitespace()
        if (peek(']')) {
            index++
            return list
        }
        while (true) {
            list.add(parseValue())
            skipWhitespace()
            when {
                peek(',') -> index++
                peek(']') -> {
                    index++
                    return list
                }
                else -> throw IllegalArgumentException("Expected ',' or ']' at index $index")
            }
        }
    }

    private fun parseString(): String {
        expect('"')
        val sb = StringBuilder()
        while (index < input.length) {
            val ch = input[index++]
            when (ch) {
                '"' -> return sb.toString()
                '\\' -> {
                    if (index >= input.length) throw IllegalArgumentException("Unterminated escape")
                    when (val esc = input[index++]) {
                        '"', '\\', '/' -> sb.append(esc)
                        'b' -> sb.append('\b')
                        'f' -> sb.append('\u000C')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'u' -> {
                            if (index + 4 > input.length) throw IllegalArgumentException("Invalid unicode escape")
                            val hex = input.substring(index, index + 4)
                            index += 4
                            sb.append(hex.toInt(16).toChar())
                        }
                        else -> throw IllegalArgumentException("Unknown escape '\\$esc'")
                    }
                }
                else -> sb.append(ch)
            }
        }
        throw IllegalArgumentException("Unterminated string")
    }

    private fun parseLiteral(literal: String, value: Any?): Any? {
        if (!input.startsWith(literal, index)) {
            throw IllegalArgumentException("Expected '$literal' at index $index")
        }
        index += literal.length
        return value
    }

    private fun skipWhitespace() {
        while (index < input.length && input[index].isWhitespace()) {
            index++
        }
    }

    private fun peek(expected: Char): Boolean = index < input.length && input[index] == expected

    private fun expect(expected: Char) {
        if (!peek(expected)) {
            throw IllegalArgumentException("Expected '$expected' at index $index")
        }
        index++
    }
}
