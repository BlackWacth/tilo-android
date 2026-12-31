package vip.sowhat.tilo.buildlogic

import java.io.File

/** 从仓库根 VERSION 读取 SemVer，并派生 versionCode。规则：major*10000 + minor*100 + patch。 */
internal object Versioning {
    data class AppVersion(val name: String, val code: Int)

    private val SEMVER = Regex("""^\d+\.\d+\.\d+([-+].*)?$""")

    fun read(rootDir: File): AppVersion {
        val raw = File(rootDir, "VERSION").readText().trim()
        require(SEMVER.matches(raw)) { "VERSION 必须是 SemVer（如 0.1.0），实际：$raw" }
        val parts = raw.substringBefore('-').substringBefore('+').split('.').map { it.toInt() }
        val code = parts[0] * 10000 + parts[1] * 100 + parts[2]
        return AppVersion(raw, code)
    }
}
