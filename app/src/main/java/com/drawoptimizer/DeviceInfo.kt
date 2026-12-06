package com.drawoptimizer

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.util.DisplayMetrics
import android.view.WindowManager
import java.io.File
import kotlin.math.sqrt

/**
 * Informações do aparelho com valores reais e diretos:
 * processador exato (ex.: Snapdragon 778G, nunca só "qcom"),
 * GPU exata, ecrã, Android/API, RAM total/livre e armazenamento.
 * O nome do processador vem de ro.soc.model / ro.board.platform /
 * ro.hardware / /proc/cpuinfo, com tabela de códigos conhecidos.
 */
object DeviceInfo {

    data class Info(
        val model: String,
        val cpu: String,
        val gpu: String,
        val refreshHz: String,
        val androidVersion: String,
        val ram: String,
        val ramFree: String,
        val storage: String,
    )

    fun get(context: Context): Info {
        val model = "${Build.BRAND} ${Build.MODEL}".trim()
        val cpu = socName()
        val gpu = gpuName(cpu)
        val hz = refreshRate(context)
        val android = "Android ${Build.VERSION.RELEASE} · API ${Build.VERSION.SDK_INT}"
        val (ramTotal, ramFree) = ramInfo(context)
        return Info(model, cpu, gpu, hz, android, ramTotal, ramFree, storageInfo())
    }

    /** Nome comercial do processador a partir do código do chipset. */
    fun socName(): String {
        val candidates = listOf(
            systemProp("ro.soc.model"),
            systemProp("ro.board.platform"),
            systemProp("ro.hardware"),
            cpuinfoHardware(),
            Build.HARDWARE,
            Build.BOARD,
        ).map { it.trim() }.filter { it.isNotEmpty() }
        for (raw in candidates) {
            val key = raw.lowercase()
            SOC_MAP[key]?.let { return it }
            if (key.startsWith("universal")) {
                val num = key.removePrefix("universal")
                if (num.all { it.isDigit() }) return "Exynos $num"
            }
            if (key.startsWith("kirin")) return "Kirin ${key.removePrefix("kirin")}"
            if (key.startsWith("hi36")) {
                when (key) {
                    "hi3660" -> return "Kirin 960"
                    "hi3670" -> return "Kirin 970"
                    "hi3680" -> return "Kirin 980"
                    "hi3690" -> return "Kirin 990"
                }
            }
            if (key.startsWith("gs")) {
                when (key) {
                    "gs101" -> return "Google Tensor"
                    "gs201" -> return "Google Tensor G2"
                    "gs301" -> return "Google Tensor G3"
                    "gs401" -> return "Google Tensor G4"
                }
            }
        }
        // Desconhecido: mostra o código limpo (ex.: SM7325), nunca "qcom".
        val fallback = candidates.firstOrNull { !it.equals("qcom", ignoreCase = true) }
            ?: candidates.firstOrNull()
            ?: return "—"
        return fallback.uppercase().replace("_", " ")
    }

    /** GPU exata: tabela SoC -> GPU; senão o hardware limpo.
     *  Chaves mais compridas primeiro, para "Dimensity 8200" não
     *  ser confundido com "820". */
    fun gpuName(cpu: String): String {
        for ((code, gpu) in GPU_MAP.entries.sortedByDescending { it.key.length }) {
            if (cpu.contains(code, ignoreCase = true)) return gpu
        }
        val hw = Build.HARDWARE.trim()
        if (hw.isNotEmpty() && !hw.equals("qcom", ignoreCase = true)) return hw
        return if (cpu.contains("snapdragon", ignoreCase = true)) "Adreno" else "—"
    }

    fun refreshRate(context: Context): String = try {
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        @Suppress("DEPRECATION")
        "${wm.defaultDisplay.refreshRate.toInt()} Hz"
    } catch (e: Exception) {
        "—"
    }

    /** Resolução, tamanho em polegadas, densidade e Hz do ecrã. */
    fun displayInfo(context: Context): Triple<String, String, String> {
        return try {
            val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            @Suppress("DEPRECATION")
            val display = wm.defaultDisplay
            val metrics = DisplayMetrics()
            @Suppress("DEPRECATION")
            display.getRealMetrics(metrics)
            val res = "${metrics.widthPixels} x ${metrics.heightPixels}"
            val wIn = metrics.widthPixels / metrics.xdpi
            val hIn = metrics.heightPixels / metrics.ydpi
            val size = "%.1f\"".format(sqrt((wIn * wIn + hIn * hIn).toDouble()))
            val dpi = "${metrics.densityDpi} DPI"
            Triple(res, size, dpi)
        } catch (e: Exception) {
            Triple("—", "—", "—")
        }
    }

    fun kernelVersion(): String = try {
        File("/proc/version").readText().trim().split(" ").take(3).joinToString(" ")
    } catch (e: Exception) {
        "—"
    }

    fun cpuModelLine(): String = try {
        File("/proc/cpuinfo").readLines()
            .firstOrNull { it.startsWith("model name") || it.startsWith("Hardware") }
            ?.substringAfter(":")?.trim() ?: "—"
    } catch (e: Exception) {
        "—"
    }

    fun cpuCores(): Int = Runtime.getRuntime().availableProcessors()

    private fun ramInfo(context: Context): Pair<String, String> {
        return try {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val info = ActivityManager.MemoryInfo()
            am.getMemoryInfo(info)
            formatBytes(info.totalMem) + " RAM" to formatBytes(info.availMem)
        } catch (e: Exception) {
            "—" to "—"
        }
    }

    fun storageInfo(): String {
        return try {
            val stat = StatFs(Environment.getDataDirectory().absolutePath)
            val total = stat.totalBytes
            val free = stat.availableBytes
            "${formatBytes(total)} · ${formatBytes(free)} livres"
        } catch (e: Exception) {
            "—"
        }
    }

    fun formatBytes(bytes: Long): String {
        if (bytes < 0) return "?"
        val gb = bytes / (1024.0 * 1024.0 * 1024.0)
        return if (gb >= 1) "%.1f GB".format(gb) else "${bytes / (1024 * 1024)} MB"
    }

    fun systemProp(key: String): String = try {
        val clazz = Class.forName("android.os.SystemProperties")
        val method = clazz.getMethod("get", String::class.java, String::class.java)
        (method.invoke(null, key, "") as? String) ?: ""
    } catch (e: Exception) {
        ""
    }

    private fun cpuinfoHardware(): String = try {
        File("/proc/cpuinfo").readLines()
            .firstOrNull { it.startsWith("Hardware") }
            ?.substringAfter(":")?.trim() ?: ""
    } catch (e: Exception) {
        ""
    }

    private val SOC_MAP = mapOf(
        // Qualcomm Snapdragon
        "sm7325" to "Snapdragon 778G", "sm7325ae" to "Snapdragon 778G",
        "sm7350" to "Snapdragon 778G+", "sm7450" to "Snapdragon 7 Gen 1",
        "sm7475" to "Snapdragon 7+ Gen 2", "sm7435" to "Snapdragon 7s Gen 2",
        "sm7550" to "Snapdragon 7 Gen 3", "sm7635" to "Snapdragon 7s Gen 3",
        "sm7675" to "Snapdragon 7+ Gen 3", "sm8350" to "Snapdragon 888",
        "sm8450" to "Snapdragon 8 Gen 1", "sm8475" to "Snapdragon 8+ Gen 1",
        "sm8550" to "Snapdragon 8 Gen 2", "sm8550ab" to "Snapdragon 8 Gen 2",
        "sm8650" to "Snapdragon 8 Gen 3", "sm8750" to "Snapdragon 8 Elite",
        "sm8850" to "Snapdragon 8 Elite Gen 5", "sm6375" to "Snapdragon 695",
        "sm6225" to "Snapdragon 680", "sm6115" to "Snapdragon 662",
        "sm6150" to "Snapdragon 675", "sm7150" to "Snapdragon 730",
        "sm7150aa" to "Snapdragon 730G", "sm7250" to "Snapdragon 765G",
        "sm7250ab" to "Snapdragon 765G", "sm7225" to "Snapdragon 750G",
        "sm8250" to "Snapdragon 865", "sm8250ab" to "Snapdragon 865+",
        "sm8150" to "Snapdragon 855", "sm8150p" to "Snapdragon 855+",
        "sm7125" to "Snapdragon 720G", "sm6125" to "Snapdragon 665",
        "sm6250" to "Snapdragon 460", "sm4250" to "Snapdragon 460",
        "sm4350" to "Snapdragon 480", "sm4450" to "Snapdragon 4 Gen 1",
        "sm4635" to "Snapdragon 4 Gen 2", "msm8953" to "Snapdragon 625",
        "msm8998" to "Snapdragon 835", "msm8996" to "Snapdragon 820",
        "sdm845" to "Snapdragon 845", "sdm710" to "Snapdragon 710",
        "sdm660" to "Snapdragon 660", "sdm636" to "Snapdragon 636",
        "sdm632" to "Snapdragon 632",
        // Samsung Exynos
        "exynos9820" to "Exynos 9820", "exynos9825" to "Exynos 9825",
        "exynos990" to "Exynos 990", "exynos2100" to "Exynos 2100",
        "exynos2200" to "Exynos 2200", "exynos1280" to "Exynos 1280",
        "exynos1330" to "Exynos 1330", "exynos1380" to "Exynos 1380",
        "exynos1480" to "Exynos 1480", "exynos1580" to "Exynos 1580",
        "exynos2400" to "Exynos 2400", "exynos9611" to "Exynos 9611",
        "exynos9610" to "Exynos 9610", "exynos850" to "Exynos 850",
        "exynos7885" to "Exynos 7885", "exynos8895" to "Exynos 8895",
        "exynos8890" to "Exynos 8890", "exynos9810" to "Exynos 9810",
        // MediaTek Helio / Dimensity
        "mt6768" to "Helio G80", "mt6769" to "Helio G80", "mt6769t" to "Helio G85",
        "mt6781" to "Helio G96", "mt6785" to "Helio G90T",
        "mt6789" to "Helio G99", "mt6833" to "Dimensity 700",
        "mt6833p" to "Dimensity 810", "mt6877" to "Dimensity 900",
        "mt6877v" to "Dimensity 920", "mt6893" to "Dimensity 1200",
        "mt6895" to "Dimensity 8100", "mt6983" to "Dimensity 9000",
        "mt6985" to "Dimensity 9200", "mt6989" to "Dimensity 8200",
        "mt6991" to "Dimensity 9300", "mt6991z" to "Dimensity 9400",
        "mt6765" to "Helio P35", "mt6762" to "Helio P22",
        "mt6761" to "Helio A22", "mt6763" to "Helio P23",
        "mt6771" to "Helio P60", "mt6779" to "Helio P90",
        "mt6799" to "Helio X30", "mt6853" to "Dimensity 720",
        "mt6883" to "Dimensity 800", "mt6889" to "Dimensity 1000+",
        "mt6891" to "Dimensity 1100",
        // Unisoc
        "ums512" to "Unisoc T618", "ums512t" to "Unisoc T618",
        "ums9230" to "Unisoc T606", "ums9230t" to "Unisoc T606",
        "ums9230e" to "Unisoc T603",
        // HiSilicon Kirin
        "kirin980" to "Kirin 980", "kirin990" to "Kirin 990",
        "kirin9000" to "Kirin 9000", "kirin710" to "Kirin 710",
        "kirin810" to "Kirin 810", "kirin820" to "Kirin 820",
        "kirin970" to "Kirin 970", "kirin659" to "Kirin 659",
    )

    private val GPU_MAP = mapOf(
        "778G" to "Adreno 642L", "7 Gen 1" to "Adreno 644",
        "7+ Gen 2" to "Adreno 725", "7s Gen 2" to "Adreno 710",
        "7 Gen 3" to "Adreno 720", "7+ Gen 3" to "Adreno 732",
        "888" to "Adreno 660", "8 Gen 1" to "Adreno 730",
        "8+ Gen 1" to "Adreno 730", "8 Gen 2" to "Adreno 740",
        "8 Gen 3" to "Adreno 750", "8 Elite" to "Adreno 830",
        "695" to "Adreno 619", "680" to "Adreno 610",
        "662" to "Adreno 610", "675" to "Adreno 612",
        "730" to "Adreno 618", "730G" to "Adreno 618",
        "765G" to "Adreno 620", "750G" to "Adreno 619",
        "865" to "Adreno 650", "855" to "Adreno 640",
        "720G" to "Adreno 618", "665" to "Adreno 610",
        "460" to "Adreno 610", "480" to "Adreno 619",
        "625" to "Adreno 506", "835" to "Adreno 540",
        "820" to "Adreno 530", "845" to "Adreno 630",
        "710" to "Adreno 616", "660" to "Adreno 512",
        "636" to "Adreno 509", "Exynos 2100" to "Mali-G78",
        "Exynos 2200" to "Xclipse 920", "Exynos 2400" to "Xclipse 940",
        "Exynos 1380" to "Mali-G68", "Exynos 1480" to "Xclipse 530",
        "Exynos 1280" to "Mali-G68", "Exynos 9820" to "Mali-G76",
        "Exynos 990" to "Mali-G77", "Dimensity 9000" to "Mali-G710",
        "Dimensity 9200" to "Mali-G715", "Dimensity 9300" to "Mali-G720",
        "Dimensity 9400" to "Mali-G925", "Dimensity 8200" to "Mali-G610",
        "Dimensity 8100" to "Mali-G610", "Dimensity 1200" to "Mali-G77",
        "Dimensity 1100" to "Mali-G77", "Dimensity 900" to "Mali-G68",
        "Dimensity 700" to "Mali-G57", "Dimensity 720" to "Mali-G57",
        "Dimensity 800" to "Mali-G57", "Helio G99" to "Mali-G57",
        "Helio G96" to "Mali-G57", "Helio G90T" to "Mali-G76",
        "Helio G80" to "Mali-G52", "Helio G85" to "Mali-G52",
        "Helio P35" to "PowerVR GE8320", "Kirin 980" to "Mali-G76",
        "Kirin 990" to "Mali-G76", "Kirin 9000" to "Mali-G78",
        "Tensor G4" to "Mali-G715", "Tensor G3" to "Mali-G715",
        "Tensor G2" to "Mali-G710", "Tensor" to "Mali-G78",
    )
}
