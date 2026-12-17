package com.banglish.keyboard

import android.app.Activity
import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class MainActivity : Activity() {

    private val prefsName = "keyboard_settings"
    private val sizeKey = "keyboard_height"
    private val updatePrefs = "update_settings"
    private val downloadKey = "download_id"

    private val defaultSize = 270
    private val minSize = 200
    private val maxSize = 420

    private val updateUrl =
        "https://raw.githubusercontent.com/aifhasan78910-cmd/BanglishKeyboard/main/update.json"

    private lateinit var updateStatus: TextView
    private lateinit var updateButton: Button

    private var latestApkUrl: String? = null
    private var downloadId = -1L
    private var receiverRegistered = false

    private val mainHandler = Handler(Looper.getMainLooper())

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private fun makeText(
        value: String,
        size: Float,
        color: Int = Color.BLACK
    ) = TextView(this).apply {
        text = value
        textSize = size
        gravity = Gravity.CENTER
        setTextColor(color)
        setPadding(dp(8), dp(8), dp(8), dp(8))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        DictionaryManager.load(this)

        val prefs = getSharedPreferences(
            prefsName,
            Context.MODE_PRIVATE
        )

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(20), dp(20), dp(20), dp(20))
            setBackgroundColor(Color.WHITE)
        }

        content.addView(makeText("Banglish Keyboard", 27f))

        content.addView(
            makeText(
                "বাংলা ও English টাইপ করুন\n\n" +
                    "Convert ON: ami → আমি\n" +
                    "Convert OFF: Normal English typing\n\n" +
                    "Dictionary words: ${DictionaryManager.getWordCount()}",
                16f,
                Color.DKGRAY
            )
        )

        content.addView(makeText("Keyboard Size", 21f))

        val sizeValue = makeText(
            "",
            18f,
            Color.rgb(30, 100, 190)
        )

        val seekBar = SeekBar(this).apply {
            max = maxSize - minSize
            progress = (
                prefs.getInt(sizeKey, defaultSize) - minSize
            ).coerceIn(0, max)
        }

        fun updateSizeText(value: Int) {
            sizeValue.text = "কিবোর্ডের উচ্চতা: $value dp"
        }

        updateSizeText(minSize + seekBar.progress)

        seekBar.setOnSeekBarChangeListener(
            object : SeekBar.OnSeekBarChangeListener {

                override fun onProgressChanged(
                    seekBar: SeekBar?,
                    progress: Int,
                    fromUser: Boolean
                ) {
                    val value = minSize + progress
                    updateSizeText(value)

                    if (fromUser) {
                        prefs.edit()
                            .putInt(sizeKey, value)
                            .apply()
                    }
                }

                override fun onStartTrackingTouch(
                    seekBar: SeekBar?
                ) {}

                override fun onStopTrackingTouch(
                    seekBar: SeekBar?
                ) {}
            }
        )

        val sizeInfo = makeText(
            "ছোট: $minSize dp       বড়: $maxSize dp",
            13f,
            Color.DKGRAY
        )

        val resetButton = Button(this).apply {
            text = "Default Size"

            setOnClickListener {
                seekBar.progress = defaultSize - minSize

                prefs.edit()
                    .putInt(sizeKey, defaultSize)
                    .apply()

                updateSizeText(defaultSize)
            }
        }

        val enableButton = Button(this).apply {
            text = "১. Enable Keyboard"

            setOnClickListener {
                startActivity(
                    Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)
                )
            }
        }

        val selectButton = Button(this).apply {
            text = "২. Select Keyboard"

            setOnClickListener {
                val manager = getSystemService(
                    Context.INPUT_METHOD_SERVICE
                ) as InputMethodManager

                manager.showInputMethodPicker()
            }
        }

        content.addView(sizeValue)
        content.addView(seekBar)
        content.addView(sizeInfo)
        content.addView(resetButton)
        content.addView(enableButton)
        content.addView(selectButton)

        content.addView(makeText("Update Center", 23f))

        updateStatus = makeText(
            "আপডেটের তথ্য পরীক্ষা করা হচ্ছে...",
            15f,
            Color.DKGRAY
        )

        updateButton = Button(this).apply {
            text = "Check for Update"
            isEnabled = true

            setOnClickListener {
                checkForUpdate()
            }
        }

        content.addView(updateStatus)
        content.addView(updateButton)

        val scroll = ScrollView(this).apply {
            setBackgroundColor(Color.WHITE)
            addView(content)
        }

        setContentView(scroll)

        checkForUpdate()
    }

    private fun checkForUpdate() {
        updateButton.isEnabled = false
        updateButton.text = "Checking..."

        Thread {
            var connection: HttpURLConnection? = null

            try {
                connection = URL(updateUrl).openConnection()
                    as HttpURLConnection

                connection.connectTimeout = 15000
                connection.readTimeout = 15000
                connection.requestMethod = "GET"
                connection.instanceFollowRedirects = true
                connection.setRequestProperty(
                    "User-Agent",
                    "BanglishKeyboard-Android"
                )

                val responseCode = connection.responseCode

                if (responseCode != 200) {
                    throw Exception("Server response: $responseCode")
                }

                val jsonText = connection.inputStream
                    .bufferedReader()
                    .use { it.readText() }

                val json = JSONObject(jsonText)

                val remoteCode = json.getInt("versionCode")
                val remoteName = json.getString("versionName")
                val apkUrl = json.getString("apkUrl")
                val changelog = json.optString(
                    "changelog",
                    "নতুন আপডেট"
                )

                if (remoteCode <= 0 || remoteName.isBlank()) {
                    throw Exception("Update information invalid")
                }

                if (!isTrustedApkUrl(apkUrl)) {
                    throw Exception("অবিশ্বস্ত APK URL")
                }

                mainHandler.post {
                    latestApkUrl = apkUrl

                    if (remoteCode > BuildConfig.VERSION_CODE) {
                        updateStatus.text =
                            "নতুন আপডেট পাওয়া গেছে!\n" +
                            "Version: $remoteName\n\n" +
                            "পরিবর্তন:\n$changelog"

                        updateButton.text = "Update Now"
                        updateButton.isEnabled = true

                        updateButton.setOnClickListener {
                            startUpdateDownload()
                        }
                    } else {
                        updateStatus.text =
                            "আপনার অ্যাপ আপডেটেড আছে।\n" +
                            "Installed Version: ${BuildConfig.VERSION_NAME}"

                        updateButton.text = "Check Again"
                        updateButton.isEnabled = true

                        updateButton.setOnClickListener {
                            checkForUpdate()
                        }
                    }
                }

            } catch (error: Exception) {
                mainHandler.post {
                    updateStatus.text =
                        "আপডেট পরীক্ষা করা যায়নি।\n" +
                        "${error.message ?: "Unknown error"}"

                    updateButton.text = "Try Again"
                    updateButton.isEnabled = true

                    updateButton.setOnClickListener {
                        checkForUpdate()
                    }
                }
            } finally {
                connection?.disconnect()
            }
        }.start()
    }

    private fun isTrustedApkUrl(value: String): Boolean {
        return try {
            val uri = Uri.parse(value)

            uri.scheme == "https" &&
                uri.host == "github.com" &&
                uri.userInfo == null &&
                uri.path?.startsWith(
                    "/aifhasan78910-cmd/BanglishKeyboard/releases/download/"
                ) == true
        } catch (_: Exception) {
            false
        }
    }

    private fun startUpdateDownload() {
        val apkUrl = latestApkUrl ?: run {
            updateStatus.text = "আগে Update Check করুন।"
            return
        }

        if (!isTrustedApkUrl(apkUrl)) {
            updateStatus.text = "অবিশ্বস্ত APK URL বাতিল করা হয়েছে।"
            return
        }

        if (
            Build.VERSION.SDK_INT >= 26 &&
            !packageManager.canRequestPackageInstalls()
        ) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:$packageName")
            )

            startActivity(intent)

            updateStatus.text =
                "Install permission দিন। তারপর Update চাপুন।"

            updateButton.text = "Update Now"
            updateButton.isEnabled = true
            return
        }

        try {
            val manager = getSystemService(
                Context.DOWNLOAD_SERVICE
            ) as DownloadManager

            val request = DownloadManager.Request(
                Uri.parse(apkUrl)
            )
                .setTitle("Banglish Keyboard Update")
                .setDescription("নতুন APK ডাউনলোড হচ্ছে")
                .setMimeType("application/vnd.android.package-archive")
                .setNotificationVisibility(
                    DownloadManager.Request
                        .VISIBILITY_VISIBLE_NOTIFY_COMPLETED
                )
                .setAllowedOverMetered(true)
                .setAllowedOverRoaming(false)
                .addRequestHeader(
                    "User-Agent",
                    "BanglishKeyboard-Android"
                )
                .setDestinationInExternalFilesDir(
                    this,
                    Environment.DIRECTORY_DOWNLOADS,
                    "BanglishKeyboard-update.apk"
                )

            downloadId = manager.enqueue(request)

            getSharedPreferences(
                updatePrefs,
                MODE_PRIVATE
            ).edit()
                .putLong(downloadKey, downloadId)
                .apply()

            updateStatus.text =
                "APK ডাউনলোড শুরু হয়েছে..."

            updateButton.isEnabled = false
            updateButton.text = "Downloading..."

        } catch (error: Exception) {
            updateStatus.text =
                "ডাউনলোড শুরু করা যায়নি:\n${error.message}"

            updateButton.isEnabled = true
            updateButton.text = "Try Again"

            updateButton.setOnClickListener {
                startUpdateDownload()
            }
        }
    }

    private val downloadReceiver = object : BroadcastReceiver() {

        override fun onReceive(
            context: Context?,
            intent: Intent?
        ) {
            if (
                intent?.action ==
                DownloadManager.ACTION_DOWNLOAD_COMPLETE
            ) {
                val completedId = intent.getLongExtra(
                    DownloadManager.EXTRA_DOWNLOAD_ID,
                    -1L
                )

                if (completedId == downloadId) {
                    checkPendingDownload()
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()

        if (!receiverRegistered) {
            val filter = IntentFilter(
                DownloadManager.ACTION_DOWNLOAD_COMPLETE
            )

            if (Build.VERSION.SDK_INT >= 33) {
                registerReceiver(
                    downloadReceiver,
                    filter,
                    Context.RECEIVER_NOT_EXPORTED
                )
            } else {
                @Suppress("DEPRECATION")
                registerReceiver(downloadReceiver, filter)
            }

            receiverRegistered = true
        }

        checkPendingDownload()
    }

    override fun onStop() {
        if (receiverRegistered) {
            try {
                unregisterReceiver(downloadReceiver)
            } catch (_: Exception) {
            }

            receiverRegistered = false
        }

        super.onStop()
    }

    private fun checkPendingDownload() {
        val savedId = getSharedPreferences(
            updatePrefs,
            MODE_PRIVATE
        ).getLong(downloadKey, -1L)

        if (savedId == -1L) return

        downloadId = savedId

        try {
            val manager = getSystemService(
                Context.DOWNLOAD_SERVICE
            ) as DownloadManager

            val query = DownloadManager.Query()
                .setFilterById(savedId)

            manager.query(query)?.use { cursor ->

                if (!cursor.moveToFirst()) {
                    showDownloadFailure(
                        "Download record পাওয়া যায়নি।"
                    )
                    return
                }

                val status = cursor.getInt(
                    cursor.getColumnIndexOrThrow(
                        DownloadManager.COLUMN_STATUS
                    )
                )

                val reason = cursor.getInt(
                    cursor.getColumnIndexOrThrow(
                        DownloadManager.COLUMN_REASON
                    )
                )

                when (status) {

                    DownloadManager.STATUS_SUCCESSFUL -> {
                        updateStatus.text =
                            "APK ডাউনলোড সফল হয়েছে। Installer খুলছে..."

                        installDownloadedApk(savedId)
                    }

                    DownloadManager.STATUS_FAILED -> {
                        showDownloadFailure(
                            getDownloadErrorMessage(reason)
                        )
                    }

                    DownloadManager.STATUS_PAUSED -> {
                        updateStatus.text =
                            "ডাউনলোড সাময়িক বন্ধ আছে:\n" +
                            getPausedReasonMessage(reason)

                        updateButton.text = "Checking..."
                        updateButton.isEnabled = true

                        updateButton.setOnClickListener {
                            checkPendingDownload()
                        }
                    }

                    DownloadManager.STATUS_PENDING,
                    DownloadManager.STATUS_RUNNING -> {
                        updateStatus.text =
                            "APK ডাউনলোড হচ্ছে..."

                        updateButton.text = "Downloading..."
                        updateButton.isEnabled = false
                    }

                    else -> {
                        updateStatus.text =
                            "ডাউনলোডের অবস্থা পাওয়া যায়নি।"
                    }
                }
            }

        } catch (error: Exception) {
            updateStatus.text =
                "Download Status Error:\n${error.message}"

            updateButton.isEnabled = true
            updateButton.text = "Try Again"

            updateButton.setOnClickListener {
                checkPendingDownload()
            }
        }
    }

    private fun getDownloadErrorMessage(reason: Int): String {
        return when (reason) {

            DownloadManager.ERROR_CANNOT_RESUME ->
                "ডাউনলোড পুনরায় শুরু করা যায়নি।"

            DownloadManager.ERROR_DEVICE_NOT_FOUND ->
                "ডাউনলোডের Storage পাওয়া যায়নি।"

            DownloadManager.ERROR_FILE_ALREADY_EXISTS ->
                "একই নামে ফাইল আগে থেকেই আছে।"

            DownloadManager.ERROR_FILE_ERROR ->
                "ফাইল সংরক্ষণে সমস্যা হয়েছে।"

            DownloadManager.ERROR_HTTP_DATA_ERROR ->
                "সার্ভার থেকে ডেটা গ্রহণে সমস্যা হয়েছে।"

            DownloadManager.ERROR_INSUFFICIENT_SPACE ->
                "ফোনে পর্যাপ্ত Storage নেই।"

            DownloadManager.ERROR_TOO_MANY_REDIRECTS ->
                "সার্ভারের Redirect সীমা অতিক্রম করেছে।"

            DownloadManager.ERROR_UNHANDLED_HTTP_CODE ->
                "সার্ভার APK ডাউনলোডের অনুরোধ গ্রহণ করেনি।"

            DownloadManager.ERROR_UNKNOWN ->
                "অজানা DownloadManager Error হয়েছে।"

            else ->
                "Download Error Code: $reason"
        }
    }

    private fun getPausedReasonMessage(reason: Int): String {
        return when (reason) {

            DownloadManager.PAUSED_QUEUED_FOR_WIFI ->
                "Wi-Fi সংযোগের জন্য অপেক্ষা করছে।"

            DownloadManager.PAUSED_WAITING_FOR_NETWORK ->
                "ইন্টারনেট সংযোগের জন্য অপেক্ষা করছে।"

            DownloadManager.PAUSED_WAITING_TO_RETRY ->
                "আবার চেষ্টা করার অপেক্ষায় আছে।"

            else ->
                "Pause Reason Code: $reason"
        }
    }

    private fun showDownloadFailure(message: String) {
        getSharedPreferences(
            updatePrefs,
            MODE_PRIVATE
        ).edit()
            .remove(downloadKey)
            .apply()

        downloadId = -1L

        updateStatus.text =
            "APK ডাউনলোড ব্যর্থ হয়েছে।\nকারণ: $message"

        updateButton.text = "Try Download Again"
        updateButton.isEnabled = true

        updateButton.setOnClickListener {
            startUpdateDownload()
        }
    }

    private fun installDownloadedApk(id: Long) {
        try {
            if (
                Build.VERSION.SDK_INT >= 26 &&
                !packageManager.canRequestPackageInstalls()
            ) {
                updateStatus.text =
                    "APK ডাউনলোড হয়েছে। Install permission প্রয়োজন।"

                updateButton.text = "Install Permission"
                updateButton.isEnabled = true

                updateButton.setOnClickListener {
                    startActivity(
                        Intent(
                            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                            Uri.parse("package:$packageName")
                        )
                    )
                }

                return
            }

            val manager = getSystemService(
                Context.DOWNLOAD_SERVICE
            ) as DownloadManager

            val downloadedUri =
                manager.getUriForDownloadedFile(id)
                    ?: throw Exception(
                        "Downloaded APK পাওয়া যায়নি"
                    )

            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(
                    downloadedUri,
                    "application/vnd.android.package-archive"
                )

                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            startActivity(intent)

            getSharedPreferences(
                updatePrefs,
                MODE_PRIVATE
            ).edit()
                .remove(downloadKey)
                .apply()

            downloadId = -1L

            updateStatus.text =
                "Android Installer খুলেছে। Install নিশ্চিত করুন।"

            updateButton.text = "Check Again"
            updateButton.isEnabled = true

            updateButton.setOnClickListener {
                checkForUpdate()
            }

        } catch (error: Exception) {
            updateStatus.text =
                "Installer চালু করা যায়নি:\n${error.message}"

            updateButton.text = "Install Again"
            updateButton.isEnabled = true

            updateButton.setOnClickListener {
                installDownloadedApk(id)
            }
        }
    }
}
