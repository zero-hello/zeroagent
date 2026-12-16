package me.rerere.zeroagent.ui.components.richtext

/** Presentation only. A lower risk label never grants a tool execution permission. */
internal enum class ShellRisk(val label: String, val description: String) {
    READ("唯讀查詢", "這些指令通常只讀取資訊。分享輸出前請檢查個人資料。"),
    WRITE("變更檔案或狀態", "可能寫入資料、啟動應用程式或改變權限，請確認對象與路徑。"),
    DANGER("高危險", "警告：可能刪除資料、變更系統或取得更高權限。執行前請逐項確認。"),
}

internal object ShellCommands {
    private val languages = setOf("bash", "sh", "shell", "shellscript", "adb", "linux", "zsh", "fish", "console", "shell-session", "ksh")
    private val read = setOf("ls", "cat", "pwd", "ps", "df", "du", "uname", "id", "getprop", "whoami", "date", "uptime", "free", "wc", "head", "tail", "stat", "which", "grep", "printenv", "logcat", "dumpsys", "echo", "getconf", "hostname", "readlink", "pidof")
    private val other = setOf("mkdir", "cp", "mv", "touch", "chmod", "tar", "am", "pm", "cmd", "input", "settings", "adb", "rm", "dd", "mkfs", "su", "sudo", "mount", "umount", "reboot", "rmdir", "sh", "bash", "setprop", "tee", "chown", "find", "sed", "kill", "fastboot", "curl", "wget", "install", "unzip", "zip", "service", "wm", "dmesg", "cd", "git", "vi", "nano", "env")
    private val dangerous = Regex("""(?i)(?:^|[\s;|&(/])(?:rm|dd|mkfs(?:\.\w+)?|su|sudo|rmdir|reboot|poweroff|shutdown|wipe|format|fastboot|setprop|umount|insmod|rmmod|truncate|shred|eval|exec|xargs|busybox|toybox|adb\s+(?:root|remount|uninstall|reboot)|(?:pm|cmd\s+package)\s+(?:uninstall|clear|disable(?:-user)?)|settings\s+(?:--user\s+\S+\s+)?(?:put|delete|reset)\s+(?:global|secure)|mount\b[^;\n]*\b(?:rw|remount)\b|find\b[^;\n]*-delete|(?:ba|z|k)?sh\s+-c)\b|(?:>+|\btee\s+)\s*/(?:system|dev|proc|sys|vendor|data/system)/|\|\s*(?:ba)?sh\b|\$\(|\x60""")
    private val segment = Regex("""[\n;|&]+""")
    private val adbPrefix = Regex("""^adb(?:\s+-(?:s\s+\S+|d|e))*\s+shell\s+""")
    private val spaces = Regex("""\s+""")
    private val control = Regex("""[<>\x60$(){}\\]""")
    private fun command(raw: String) = raw.trim().removePrefix("$ ").removePrefix("# ").trimStart()
    private fun verb(line: String) = line.substringBefore(' ').substringBefore('\t').substringAfterLast('/')

    fun detect(text: String, language: String = ""): ShellRisk? {
        if (text.isBlank()) return null
        val lang = language.lowercase().trim().substringBefore(' ')
        if (lang !in languages) {
            if (lang !in setOf("", "plaintext", "text", "txt")) return null
            val initial = command(text.lineSequence().firstOrNull { it.isNotBlank() }.orEmpty())
            val first = verb(initial)
            if (first !in read && first !in other && !first.startsWith("mkfs.")) return null
        }
        return classify(text)
    }

    fun classify(text: String): ShellRisk {
        val unquoted = text.replace("'", "").replace("\"", "").replace("\\", "")
        if (dangerous.containsMatchIn(unquoted)) return ShellRisk.DANGER
        if (control.containsMatchIn(text)) return ShellRisk.WRITE
        val lines = segment.split(text).map { command(it).replaceFirst(adbPrefix, "") }.filter { it.isNotBlank() }
        val queryOnly = lines.isNotEmpty() && lines.all { line ->
            val args = line.split(spaces)
            val cmd = verb(line)
            val commandPath = args.first()
            if ('/' in commandPath && commandPath !in setOf("/system/bin/$cmd", "/bin/$cmd", "/usr/bin/$cmd")) return@all false
            when (cmd) {
                "dumpsys" -> args.none { it.startsWith("--") || it in setOf("reset", "set", "enable", "disable", "unplug", "-c") }
                "date", "hostname" -> args.size == 1
                "logcat" -> args.none { it.startsWith("--") || it.startsWith("-G") || it.startsWith("-P") || it.startsWith("-f") || it == "-c" }
                "settings" -> args.getOrNull(1) in setOf("get", "list")
                "pm" -> args.getOrNull(1) in setOf("list", "path", "get-app-links")
                "adb" -> args.getOrNull(1) in setOf("devices", "version", "get-state", "get-serialno")
                else -> cmd in read
            }
        }
        return if (queryOnly) ShellRisk.READ else ShellRisk.WRITE
    }
}
