package com.example.ps4jbtoolkit

import android.content.Context
import org.json.JSONObject
import java.security.MessageDigest

/** Verifies embedded PPPwn assets before any future runner can be enabled. */
class PppwnBundleManager(private val context: Context) {
    data class Check(val ready: Boolean, val message: String)

    fun inspect(firmware: String): Check {
        val abi = android.os.Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown"
        if (abi != "arm64-v8a") {
            return Check(false, "ARM64 bundle required; detected ABI: $abi")
        }
        val supported = setOf(
            "7.00", "7.01", "7.02", "7.50", "7.51", "7.55", "8.00", "8.01", "8.03",
            "8.50", "8.52", "9.00", "9.03", "9.04", "9.50", "9.51", "9.60",
            "10.00", "10.01", "10.50", "10.70", "10.71", "11.00"
        )
        if (firmware !in supported) return Check(false, "PPPwn has no verified bundle entry for firmware $firmware.")

        val manifestText = try {
            context.assets.open("pppwn/manifest.json").bufferedReader().use { it.readText() }
        } catch (_: Exception) {
            return Check(false, "Missing pppwn/manifest.json. No embedded engine bundle is installed.")
        }
        val manifest = try { JSONObject(manifestText) } catch (_: Exception) {
            return Check(false, "The PPPwn asset manifest is invalid JSON.")
        }
        if (manifest.optString("license").isBlank() || manifest.optString("sourceRevision").isBlank()) {
            return Check(false, "Manifest must identify the upstream source revision and licence.")
        }

        val required = listOf(
            "pppwn/arm64-v8a/pppwn",
            "pppwn/firmware/$firmware/stage1.bin",
            "pppwn/firmware/$firmware/stage2.bin"
        )
        val entries = manifest.optJSONArray("files")
            ?: return Check(false, "Manifest has no files array.")
        val expected = buildMap<String, String> {
            for (i in 0 until entries.length()) {
                val item = entries.optJSONObject(i) ?: continue
                val path = item.optString("path")
                val hash = item.optString("sha256").lowercase()
                if (path.isNotBlank() && hash.matches(Regex("[a-f0-9]{64}"))) put(path, hash)
            }
        }
        for (path in required) {
            val expectedHash = expected[path]
                ?: return Check(false, "Manifest is missing a valid SHA-256 entry for $path")
            val actualHash = try {
                context.assets.open(path).use { input ->
                    val digest = MessageDigest.getInstance("SHA-256")
                    val buffer = ByteArray(8192)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        digest.update(buffer, 0, count)
                    }
                    digest.digest().joinToString("") { "%02x".format(it) }
                }
            } catch (_: Exception) {
                return Check(false, "Missing embedded asset: $path")
            }
            if (actualHash != expectedHash) return Check(false, "SHA-256 mismatch: $path")
        }
        return Check(false, "Assets and hashes match. Execution remains disabled pending licence review and on-device validation.")
    }
}
