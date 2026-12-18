package com.example.ps4jbtoolkit

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.StrictMode
import java.net.InetSocketAddress
import java.net.Socket
import java.net.HttpURLConnection
import java.net.URL
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("toolkit", MODE_PRIVATE) }
    private val firmwares = listOf("00.00", "5.05", "6.72", "7.00", "7.01", "7.02", "7.50", "7.51", "7.55", "8.00", "8.01", "8.03", "8.50", "8.52", "9.00", "9.03", "9.04", "9.50", "9.51", "9.60", "10.00", "10.01", "10.50", "10.70", "10.71", "11.00", "11.02", "11.50", "12.00", "12.02", "12.50", "12.52", "13.00", "13.02", "13.50", "14.00", "14.01", "14.02", "14.03", "14.04", "Custom")
    private lateinit var root: LinearLayout
    private lateinit var profileSpinner: Spinner
    private lateinit var firmwareSpinner: Spinner
    private lateinit var statusText: TextView
    private val profiles = mutableListOf<JSONObject>()
    private val hosts = mutableListOf<JSONObject>()
    private val pickPayload = 4101
    private lateinit var injectionStatus: TextView
    private lateinit var targetIp: EditText
    private lateinit var targetPort: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        loadProfiles()
        loadHosts()
        buildUi()
    }

    private fun buildUi() {
        root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(22, 24, 22, 24); setBackgroundColor(Color.rgb(16,16,20)) }
        val scroll = ScrollView(this)
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(content)
        root.addView(scroll, ViewGroup.LayoutParams(-1, -1))
        setContentView(root)

        content.addView(label("PS4 JB TOOLKIT", 25, Color.WHITE, true))
        content.addView(label("V4.4  •  Universal firmware and host manager", 13, Color.LTGRAY))
        content.addView(section("CONSOLE PROFILE"))
        profileSpinner = Spinner(this)
        content.addView(profileSpinner)
        firmwareSpinner = Spinner(this)
        firmwareSpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, firmwares)
        content.addView(firmwareSpinner)
        val profileName = EditText(this).apply { hint = "Profile name (e.g. My PS4)"; setHintTextColor(Color.GRAY); setTextColor(Color.WHITE) }
        content.addView(profileName)
        content.addView(actionButton("Save / add profile") {
            val name = profileName.text.toString().trim().ifEmpty { "PS4 ${profiles.size + 1}" }
            val fw = firmwareSpinner.selectedItem?.toString() ?: "00.00"
            val p = JSONObject().put("name", name).put("firmware", fw)
            profiles.add(p); saveProfiles(); refreshProfiles(); profileSpinner.setSelection(profiles.lastIndex)
            toast("Profile saved")
        })
        profileSpinner.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) {}
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: android.view.View?, position: Int, id: Long) {
                if (position in profiles.indices) {
                    val fw = profiles[position].optString("firmware", "00.00")
                    val idx = firmwares.indexOf(fw).coerceAtLeast(0)
                    firmwareSpinner.setSelection(idx)
                }
            }
        }
        content.addView(actionButton("Update selected profile") {
            val i = profileSpinner.selectedItemPosition
            if (i in profiles.indices) { profiles[i].put("firmware", firmwareSpinner.selectedItem.toString()); saveProfiles(); refreshProfiles(); toast("Profile updated") }
        })
        content.addView(actionButton("Delete selected profile") {
            val i = profileSpinner.selectedItemPosition
            if (i in profiles.indices) { profiles.removeAt(i); if (profiles.isEmpty()) profiles.add(JSONObject().put("name", "My PS4").put("firmware", "00.00")); saveProfiles(); refreshProfiles(); toast("Profile deleted") }
        })

        content.addView(section("JAILBREAK DASHBOARD"))
        statusText = label("Selected firmware: 00.00 (not detected)\nJailbreak availability: NOT CHECKED\nExploit status: Select or detect your PS4 firmware", 14, Color.WHITE)
        content.addView(statusText)
        content.addView(actionButton("Check profile information") { updateStatus() })
        content.addView(actionButton("Open official GoldHEN information") { openUrl("https://github.com/GoldHEN/GoldHEN") })
        content.addView(section("EXPLOIT & PAYLOAD LIBRARY"))
        content.addView(label("Import payload or reference files from local storage or a USB OTG drive. Imported files are stored by Android's document picker; this app does not execute unknown payloads.", 13, Color.LTGRAY))
        content.addView(actionButton("Import file / USB OTG") { selectPayload() })
        content.addView(actionButton("View imported file details") { toast("Choose a file with Import first; file execution is intentionally not enabled.") })

        content.addView(section("UNIFIED INJECTION MANAGER"))
        content.addView(label("USB OTG and Wi-Fi tools in one place. This first build supports file selection and network reachability checks; it does not execute exploits or inject code into the console.", 13, Color.LTGRAY))
        content.addView(label("USB OTG", 16, Color.WHITE, true))
        content.addView(actionButton("Select payload / file from USB or phone") { selectPayload() })
        content.addView(actionButton("Show selected file") {
            val name = prefs.getString("last_import_name", null)
            if (name == null) toast("No file selected yet") else dialog("Selected file", name)
        })
        content.addView(label("WI-FI CONNECTION", 16, Color.WHITE, true))
        targetIp = EditText(this).apply { hint = "PS4 IP address (e.g. 192.168.1.50)"; setHintTextColor(Color.GRAY); setTextColor(Color.WHITE); inputType =  android.text.InputType.TYPE_CLASS_TEXT }
        targetPort = EditText(this).apply { hint = "Receiver port (e.g. 9021)"; setHintTextColor(Color.GRAY); setTextColor(Color.WHITE); inputType = android.text.InputType.TYPE_CLASS_NUMBER; setText("9021") }
        content.addView(targetIp)
        content.addView(targetPort)
        content.addView(actionButton("Check Wi-Fi connection") { checkTargetConnection() })
        injectionStatus = label("Transfer status: idle", 13, Color.LTGRAY)
        content.addView(injectionStatus)
        content.addView(actionButton("Injection manager help") {
            dialog("Injection manager", """USB: connect a USB-C OTG adapter and select a file using Android's document picker.

Wi-Fi: enter the PS4's local IP and a port where a compatible receiver is already listening, then run the connection check. A successful check only confirms that the port is reachable; it does not confirm jailbreak compatibility or execute a payload.""")
        })

        content.addView(section("UNIVERSAL EXPLOIT / HOST MANAGER"))
        content.addView(label("Save trusted host URLs, check that a site responds, and open it in the PS4 browser workflow. A reachable website is not proof that it contains a compatible exploit.", 13, Color.LTGRAY))
        val host = EditText(this).apply { hint = "https://host.example"; setHintTextColor(Color.GRAY); setTextColor(Color.WHITE); inputType = 17 }
        val hostName = EditText(this).apply { hint = "Host label (optional)"; setHintTextColor(Color.GRAY); setTextColor(Color.WHITE) }
        content.addView(hostName)
        content.addView(host)
        val hostStatus = label("Host status: no check performed", 13, Color.LTGRAY)
        val hostList = Spinner(this)
        fun updateHostSpinner() { hostList.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, hosts.map { "${it.optString("name")} • ${it.optString("url")}" }) }
        content.addView(hostList)
        content.addView(actionButton("Save host") {
            val value = host.text.toString().trim()
            if (!(value.startsWith("https://") || value.startsWith("http://"))) { toast("Enter a complete http:// or https:// address"); return@actionButton }
            if (hosts.none { it.optString("url") == value }) {
                hosts.add(JSONObject().put("name", hostName.text.toString().trim().ifEmpty { "Host ${hosts.size + 1}" }).put("url", value))
                saveHosts(); updateHostSpinner(); toast("Host saved")
            } else toast("That host is already saved")
        })
        content.addView(actionButton("Check selected host availability") {
            val value = selectedHostUrl(hostList.selectedItemPosition)
            if (value == null) { hostStatus.text = "Host status: add and select a host first"; return@actionButton }
            hostStatus.text = "Checking $value …"
            Thread {
                val result = try {
                    val conn = (URL(value).openConnection() as HttpURLConnection).apply { requestMethod = "GET"; connectTimeout = 5000; readTimeout = 5000; instanceFollowRedirects = true }
                    val code = conn.responseCode
                    conn.disconnect()
                    "Website responded (HTTP $code). Exploit compatibility is not verified."
                } catch (e: Exception) { "Host unavailable: ${e.javaClass.simpleName}" }
                runOnUiThread { hostStatus.text = "Host status: $result" }
            }.start()
        })
        content.addView(hostStatus)
        content.addView(actionButton("Open selected host") { selectedHostUrl(hostList.selectedItemPosition)?.let { openUrl(it) } ?: toast("Add a host first") })
        content.addView(actionButton("Set selected host as default") {
            val i = hostList.selectedItemPosition
            if (i in hosts.indices) { prefs.edit().putString("default_host", hosts[i].optString("url")).apply(); toast("Default host saved") } else toast("Add a host first")
        })
        content.addView(actionButton("Remove selected host") {
            val i = hostList.selectedItemPosition
            if (i in hosts.indices) { hosts.removeAt(i); saveHosts(); updateHostSpinner(); toast("Host removed") }
        })
        updateHostSpinner()
        content.addView(section("UNIVERSAL FIRMWARE ENGINE"))
        content.addView(label("The toolkit uses separate firmware profiles and a compatibility registry. It currently reports status only; it does not contain exploit chains or automatically jailbreak the console.", 13, Color.LTGRAY))
        content.addView(actionButton("Check selected firmware readiness") {
            val fw = profiles.getOrNull(profileSpinner.selectedItemPosition)?.optString("firmware", "00.00") ?: "00.00"
            dialog("Firmware $fw", "Profile recognized. No verified exploit chain is bundled in this build. Check trusted project release notes for exact firmware support before attempting a jailbreak.")
        })
        content.addView(section("V4 EXPLOIT SELECTOR"))
        content.addView(label("Choose automatic compatibility matching or manually select a documented method. Validation is informational only; this screen does not execute exploits.", 13, Color.LTGRAY))
        val selectorFirmware = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, firmwares.filter { it != "Custom" })
            setSelection((firmwares.filter { it != "Custom" }.indexOf("00.00")).coerceAtLeast(0))
        }
        val selectorMode = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, listOf("Automatic", "Manual"))
            setSelection(0)
        }
        val selectorMethod = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, listOf("Automatic", "WebKit / browser", "PPPwn", "BD-JB", "Lua / save-file", "Custom host"))
            setSelection(0)
        }
        content.addView(label("Firmware", 14, Color.WHITE, true))
        content.addView(selectorFirmware)
        content.addView(label("Selection mode", 14, Color.WHITE, true))
        content.addView(selectorMode)
        content.addView(label("Exploit method", 14, Color.WHITE, true))
        content.addView(selectorMethod)
        val selectorStatus = label("Compatibility: not checked", 13, Color.LTGRAY)
        content.addView(actionButton("Validate selection") {
            val fw = selectorFirmware.selectedItem?.toString() ?: "00.00"
            val manual = selectorMode.selectedItemPosition == 1
            val method = selectorMethod.selectedItem?.toString() ?: "Automatic"
            val result = validateExploitSelection(fw, if (manual) method else "Automatic")
            selectorStatus.text = "Firmware: $fw\nMode: ${if (manual) "Manual" else "Automatic"}\nSelected method: ${result.first}\nCompatibility: ${result.second}\n${result.third}"
            if (result.second.startsWith("Listed as supported")) selectorStatus.setTextColor(Color.rgb(110, 220, 140)) else selectorStatus.setTextColor(Color.rgb(255, 190, 90))
        })
        content.addView(selectorStatus)
        selectorMode.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) {}
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: android.view.View?, position: Int, id: Long) {
                selectorMethod.isEnabled = position == 1
                selectorMethod.alpha = if (position == 1) 1f else 0.55f
                if (position == 0) selectorMethod.setSelection(0)
            }
        }

        content.addView(section("UPSTREAM PROJECT LIBRARY"))
        content.addView(label("V4.4 uses established public projects as references. These links open the original project pages; this app does not silently download or execute third-party exploit binaries.", 13, Color.LTGRAY))
        content.addView(label("DroidPPPwn — external Android PPPwn engine. Supports listed PPPwn firmware from 7.00 to 11.00. It requires a rooted Android device, USB OTG, a USB Ethernet adapter and an Ethernet cable.", 13, Color.WHITE))
        content.addView(actionButton("Check Android PPPwn prerequisites") { showPppwnPreflight() })
        content.addView(actionButton("Inspect embedded PPPwn bundle") {
            val fw = selectorFirmware.selectedItem?.toString() ?: "00.00"
            val check = PppwnBundleManager(this).inspect(fw)
            dialog("Embedded PPPwn bundle", "Firmware: $fw\n\n${check.message}\n\nExecution remains disabled until verified upstream assets and checksums are packaged.")
        })
        content.addView(actionButton("Launch installed DroidPPPwn engine (external)") { launchDroidPppwn(selectorFirmware.selectedItem?.toString() ?: "00.00") })
        content.addView(actionButton("Open DroidPPPwn releases") { openUrl("https://github.com/deviato/DroidPPPwn/releases") })
        content.addView(label("PS4HEN — Scene-Collective HEN payload project. Its README lists 5.05–12.02 support. HEN is not, by itself, proof that a compatible exploit entry point is available on every listed firmware.", 13, Color.WHITE))
        content.addView(actionButton("Open Scene-Collective PS4HEN") { openUrl("https://github.com/Scene-Collective/ps4-hen") })
        content.addView(label("GoldHEN — alternative homebrew enabler. Its published compatibility list is narrower than PS4HEN; check the official release notes before choosing it.", 13, Color.WHITE))
        content.addView(actionButton("Open official GoldHEN source") { openUrl("https://github.com/GoldHEN/GoldHEN") })
        content.addView(actionButton("Show integration status") {
            dialog("Execution hand-off status", "This build can hand off to the separately installed DroidPPPwn app when available. The PPPwn engine itself remains an upstream app, not embedded in this APK. PS4HEN is linked as an upstream HEN payload project; a compatible exploit host/entry point is still required. V4 does not claim a jailbreak succeeded unless the external tool reports it.")
        })

        content.addView(section("NETWORK & USB TOOLS"))
        content.addView(actionButton("Open Android Wi-Fi settings") { startActivity(Intent(android.provider.Settings.ACTION_WIFI_SETTINGS)) })
        content.addView(actionButton("USB / OTG help") { dialog("USB OTG", "Connect a compatible USB-C OTG adapter and drive, then use Import file / USB OTG. Android will show the document picker. This app does not exploit the console over USB.") })
        content.addView(section("IMPORTANT"))
        content.addView(label("Execution is delegated only to a compatible upstream tool. PPPwn hand-off requires root and USB Ethernet hardware. PS4HEN firmware support refers to the HEN project; the exploit entry point must also match the exact firmware.", 13, Color.LTGRAY))
        refreshProfiles()
        updateStatus()
    }

    private fun validateExploitSelection(firmware: String, requestedMethod: String): Triple<String, String, String> {
        if (firmware == "00.00") return Triple("None", "Firmware not detected", "00.00 is the unknown placeholder. Select the exact firmware before attempting any external method.")

        // DroidPPPwn 1.4.2 documents PPPwn stages for supported PS4 releases from 7.00 through 11.00.
        // Keep this as an explicit list: not every point release in the numeric interval is supported.
        val pppwnFirmwares = setOf(
            "7.00", "7.01", "7.02", "7.50", "7.51", "7.55",
            "8.00", "8.01", "8.03", "8.50", "8.52", "9.00",
            "9.03", "9.04", "9.50", "9.51", "9.60", "10.00",
            "10.01", "10.50", "10.70", "10.71", "11.00"
        )
        val fwNumber = firmware.toFloatOrNull()
        val pppwn = firmware in pppwnFirmwares
        val hen = fwNumber != null && fwNumber >= 5.05f && fwNumber <= 12.02f

        if (requestedMethod == "PPPwn") {
            return if (pppwn) Triple("DroidPPPwn (external app)", "Listed upstream — hardware/root required", "PPPwn lists this exact firmware. Launching requires the separate DroidPPPwn app, rooted Android, USB OTG, a compatible USB Ethernet adapter and Ethernet cable. This build will hand off to that app; it does not embed the exploit binary.")
            else Triple("PPPwn", "Not supported by current registry", "DroidPPPwn 1.4.2 does not list this exact firmware build. The supported set is explicit; do not assume every version between 7.00 and 11.00 works.")
        }
        if (requestedMethod == "WebKit / browser" || requestedMethod == "Custom host") {
            return if (hen) Triple("PS4HEN payload project (not an entry point)", "Payload firmware listed — exploit host unverified", "Scene-Collective PS4HEN lists payload support from 5.05 through 12.02. This does not establish a compatible browser exploit or host for $firmware. No execution is offered from this selection.")
            else Triple(requestedMethod, "Not verified", "No matching browser/host method is registered for $firmware.")
        }
        if (requestedMethod == "Automatic") {
            return when {
                pppwn -> Triple("DroidPPPwn (external app)", "PPPwn firmware listed — prerequisites required", "PPPwn lists $firmware. The separate DroidPPPwn app requires a rooted Android device, USB OTG, a compatible USB Ethernet adapter and an Ethernet cable. This build does not contain the engine.")
                hen -> Triple("PS4HEN payload reference only", "No verified exploit runner selected", "The PS4HEN payload project lists $firmware, but that does not establish a compatible exploit entry point. V4 cannot execute a jailbreak for this firmware through this reference.")
                else -> Triple("No matched upstream route", "Not verified", "No exact compatible method is configured for $firmware in this build.")
            }
        }
        return Triple(requestedMethod, "Not matched", "The selected method is not verified for $firmware in the current registry.")
    }


    private fun showPppwnPreflight() {
        val rootCheck = try {
            val process = Runtime.getRuntime().exec(arrayOf("su", "-c", "id"))
            val output = process.inputStream.bufferedReader().use { it.readText() }.trim()
            val exit = process.waitFor()
            exit == 0 && output.contains("uid=0")
        } catch (_: Exception) { false }
        val ethernet = try {
            val cm = getSystemService(CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
            cm.allNetworks.any { network ->
                cm.getNetworkCapabilities(network)?.hasTransport(android.net.NetworkCapabilities.TRANSPORT_ETHERNET) == true
            }
        } catch (_: Exception) { false }
        val usbDevices = try {
            val manager = getSystemService(USB_SERVICE) as android.hardware.usb.UsbManager
            manager.deviceList.isNotEmpty()
        } catch (_: Exception) { false }
        val report = "Android root: ${if (rootCheck) "detected" else "not detected / not granted"}\n" +
            "Ethernet network: ${if (ethernet) "detected" else "not detected"}\n" +
            "USB device: ${if (usbDevices) "detected" else "not detected"}\n\n" +
            "This is a basic device check, not proof that the adapter is compatible. PPPwn also needs a compatible USB Ethernet adapter, OTG support, an Ethernet cable and an exactly supported PS4 firmware. The actual PPPwn run still happens in the upstream DroidPPPwn app."
        dialog("PPPwn prerequisites", report)
    }

    private fun launchDroidPppwn(firmware: String) {
        val fw = firmware
        val result = validateExploitSelection(fw, "PPPwn")
        if (!result.second.startsWith("Listed upstream") && !result.second.startsWith("PPPwn firmware listed") || fw == "00.00") {
            dialog("PPPwn not available", "Selected firmware: $fw\n\n${result.third}")
            return
        }
        val launchIntent = packageManager.getLaunchIntentForPackage("it.deviato.droidpppwn")
        if (launchIntent != null) {
            try {
                startActivity(launchIntent)
                toast("Opened DroidPPPwn. Confirm firmware and hardware inside that app.")
            } catch (e: Exception) {
                dialog("Could not launch DroidPPPwn", e.javaClass.simpleName)
            }
        } else {
            AlertDialog.Builder(this)
                .setTitle("DroidPPPwn is not installed")
                .setMessage("This firmware is listed for PPPwn, but This build does not contain the engine. Install the upstream DroidPPPwn app from its official releases page, then return here. Requirements: rooted Android, USB OTG, compatible USB Ethernet adapter and Ethernet cable.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Open official releases") { _, _ -> openUrl("https://github.com/deviato/DroidPPPwn/releases") }
                .show()
        }
    }

    private fun selectPayload() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            type = "*/*"
            addCategory(Intent.CATEGORY_OPENABLE)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        }
        startActivityForResult(intent, pickPayload)
    }

    private fun checkTargetConnection() {
        val host = targetIp.text.toString().trim()
        val port = targetPort.text.toString().trim().toIntOrNull()
        if (host.isBlank() || port == null || port !in 1..65535) {
            toast("Enter a valid IP address and port")
            return
        }
        injectionStatus.text = "Transfer status: checking $host:$port …"
        Thread {
            val result = try {
                Socket().use { socket -> socket.connect(InetSocketAddress(host, port), 2500) }
                "Reachable: $host:$port. This is only a connectivity check."
            } catch (e: Exception) {
                "Not reachable: ${e.javaClass.simpleName}. Confirm the IP, port, Wi-Fi network and receiver."
            }
            runOnUiThread { injectionStatus.text = "Network status: $result" }
        }.start()
    }

    private fun updateStatus() {
        val i = profileSpinner.selectedItemPosition
        val fw = if (i in profiles.indices) profiles[i].optString("firmware", "00.00") else "00.00"
        statusText.text = "Selected firmware: $fw\nJailbreak availability: NOT VERIFIED\nExploit status: Compatibility registry only; no exploit execution\nGoldHEN: Check official release notes for exact compatibility"
    }

    private fun loadProfiles() {
        val raw = prefs.getString("profiles", null)
        if (raw != null) try { val arr = JSONArray(raw); for (i in 0 until arr.length()) profiles.add(arr.getJSONObject(i)) } catch (_: Exception) {}
        if (profiles.isEmpty()) profiles.add(JSONObject().put("name", "My PS4").put("firmware", "00.00"))
    }
    private fun saveProfiles() { val arr = JSONArray(); profiles.forEach { arr.put(it) }; prefs.edit().putString("profiles", arr.toString()).apply() }
    private fun refreshProfiles() {
        if (!::profileSpinner.isInitialized) return
        profileSpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, profiles.map { "${it.optString("name")}  •  ${it.optString("firmware")}" })
    }
    private fun loadHosts() {
        val raw = prefs.getString("hosts", null)
        if (raw != null) try { val arr = JSONArray(raw); for (i in 0 until arr.length()) hosts.add(arr.getJSONObject(i)) } catch (_: Exception) {}
    }
    private fun saveHosts() { val arr = JSONArray(); hosts.forEach { arr.put(it) }; prefs.edit().putString("hosts", arr.toString()).apply() }
    private fun selectedHostUrl(index: Int): String? = hosts.getOrNull(index)?.optString("url")?.takeIf { it.isNotBlank() }

    private fun queryDisplayName(uri: Uri): String? {
        return try {
            contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        } catch (_: Exception) { null }
    }

    private fun openUrl(url: String) { try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } catch (_: Exception) { toast("No browser available") } }
    private fun section(s: String) = label(s, 15, Color.rgb(255,65,85), true).apply { setPadding(0, 26, 0, 8) }
    private fun label(s: String, size: Int, color: Int, bold: Boolean = false) = TextView(this).apply { text = s; textSize = size.toFloat(); setTextColor(color); if (bold) setTypeface(null, android.graphics.Typeface.BOLD); setPadding(0, 7, 0, 7) }
    private fun actionButton(s: String, action: () -> Unit) = Button(this).apply { text = s; setTextColor(Color.WHITE); setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.rgb(150,25,43))); setOnClickListener { action() } }
    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()
    private fun dialog(title: String, message: String) { AlertDialog.Builder(this).setTitle(title).setMessage(message).setPositiveButton("OK", null).show() }

    @Deprecated("Deprecated in Android but retained for compatibility with the minimum SDK")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == pickPayload && resultCode == RESULT_OK) {
            val uri = data?.data ?: return
            val name = queryDisplayName(uri) ?: uri.lastPathSegment ?: "Selected file"
            try { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
            getSharedPreferences("toolkit", MODE_PRIVATE).edit().putString("last_import_uri", uri.toString()).putString("last_import_name", name).apply()
            dialog("File selected", "Selected: $name\nURI access was granted by Android. The file is not executed by this app.")
        }
    }
}
