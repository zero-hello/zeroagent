package me.rerere.zeroagent.ui.components.richtext

import org.junit.Assert.*
import org.junit.Test

class ShellRiskTest {
    @Test fun queries() {
        for (input in listOf("getprop ro.product.cpu.abi", "adb shell dumpsys battery", "adb -s emu shell ls /sdcard", "pwd", "cat a | grep x", "uname -a", "ps", "df")) {
            assertEquals(input, ShellRisk.READ, ShellCommands.detect(input))
        }
        assertNull(ShellCommands.detect("val x = 42", "kotlin"))
    }
    @Test fun edits() {
        for (input in listOf("./ls", "/tmp/cat file", "logcat -fmylog", "touch test", "echo hi > test", "mv a b", "am start -a test", "chmod 644 file", "adb shell dumpsys battery reset", "tar -xf sample")) {
            assertEquals(input, ShellRisk.WRITE, ShellCommands.detect(input))
        }
    }
    @Test fun destructiveOrPrivilegedSubcommands() {
        for (input in listOf("rm -rf folder", "dd if=a of=b", "mkfs.ext4 disk", "mount -o rw /", "su", "ls && reboot", "adb shell pm uninstall pkg", "settings put secure key 1", "echo a > /system/file", "pwd\nrm file")) {
            assertEquals(input, ShellRisk.DANGER, ShellCommands.detect(input))
        }
    }
}
