package app.pocketagent

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Base64
import android.view.View
import android.webkit.HttpAuthHandler
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.security.SecureRandom
import kotlin.concurrent.thread

/**
 * PocketAgent: a thin window onto a terminal that runs inside Termux.
 *
 * What it does:
 *  1. Asks Termux (via its RUN_COMMAND intent) to start `ttyd`, which serves a
 *     terminal on 127.0.0.1 only, protected by a random password.
 *  2. Shows that terminal in a WebView that refuses to open any other address.
 *  3. Gives you the keys a phone keyboard lacks (Esc, Tab, Ctrl+C, arrows).
 *
 * The terminal runs `tmux`, so your session survives when you leave the app.
 * This app never reads your files, keys or chats. It only talks to 127.0.0.1.
 */
class MainActivity : Activity() {

    private companion object {
        const val TERMUX_PKG = "com.termux"
        const val PERM = "com.termux.permission.RUN_COMMAND"
        const val PREFIX = "/data/data/com.termux/files/usr"
        const val HOME = "/data/data/com.termux/files/home"
        const val HOST = "127.0.0.1"
        const val PORT = 7681
        const val USER = "pocket"
        const val REQ_PERM = 1
    }

    private lateinit var web: WebView
    private lateinit var status: TextView
    private val ui = Handler(Looper.getMainLooper())
    private var token = ""

    @Volatile private var connecting = false
    private var loaded = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        token = loadToken()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.BLACK)
        }

        status = TextView(this).apply {
            setTextColor(Color.WHITE)
            textSize = 15f
            setPadding(32, 48, 32, 32)
        }

        web = WebView(this)
        setupWeb()

        root.addView(
            status,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )
        root.addView(
            web,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
            )
        )
        root.addView(
            buildKeyBar(),
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )
        setContentView(root)
        showStatus("শুরু হচ্ছে…")
    }

    override fun onResume() {
        super.onResume()
        ensureRunning(force = false)
    }

    override fun onDestroy() {
        web.destroy()
        super.onDestroy()
    }

    // ---------- password ----------

    private fun loadToken(): String {
        val prefs = getSharedPreferences("pa", MODE_PRIVATE)
        prefs.getString("t", null)?.let { return it }
        val bytes = ByteArray(24)
        SecureRandom().nextBytes(bytes)
        val t = bytes.joinToString("") { "%02x".format(it) }
        prefs.edit().putString("t", t).apply()
        return t
    }

    // ---------- web view ----------

    @SuppressLint("SetJavaScriptEnabled")
    private fun setupWeb() {
        web.setBackgroundColor(Color.BLACK)
        web.settings.apply {
            javaScriptEnabled = true   // the terminal page needs it
            domStorageEnabled = true
            allowFileAccess = false
            allowContentAccess = false
            setSupportZoom(false)
        }
        web.webViewClient = object : WebViewClient() {
            override fun onReceivedHttpAuthRequest(
                view: WebView?,
                handler: HttpAuthHandler?,
                host: String?,
                realm: String?
            ) {
                if (host == HOST) handler?.proceed(USER, token) else handler?.cancel()
            }

            // Returning true = block. Only our own local terminal may load.
            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean = request?.url?.host != HOST
        }
    }

    private fun showStatus(msg: String) {
        status.text = msg
        status.visibility = View.VISIBLE
        web.visibility = View.GONE
    }

    private fun showTerminal() {
        status.visibility = View.GONE
        web.visibility = View.VISIBLE
        if (!loaded) {
            loaded = true
            web.loadUrl("http://$HOST:$PORT/")
        }
    }

    // ---------- key bar ----------

    private fun buildKeyBar(): View {
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }

        fun btn(label: String, action: () -> Unit) {
            row.addView(Button(this).apply {
                text = label
                isAllCaps = false
                minWidth = 0
                minimumWidth = 0
                setPadding(28, 0, 28, 0)
                setOnClickListener { action() }
            })
        }

        btn("Esc") { sendKeys("\u001b") }
        btn("Tab") { sendKeys("\t") }
        btn("Ctrl+C") { sendKeys("\u0003") }
        btn("Ctrl+D") { sendKeys("\u0004") }
        btn("Ctrl+L") { sendKeys("\u000c") }
        btn("Ctrl+Z") { sendKeys("\u001a") }
        btn("↑") { sendKeys("\u001b[A") }
        btn("↓") { sendKeys("\u001b[B") }
        btn("←") { sendKeys("\u001b[D") }
        btn("→") { sendKeys("\u001b[C") }
        btn("|") { sendKeys("|") }
        btn("/") { sendKeys("/") }
        btn("~") { sendKeys("~") }
        btn("-") { sendKeys("-") }
        btn("Reload") { web.reload() }
        btn("Restart") {
            loaded = false
            ensureRunning(force = true)
        }
        btn("Stop") {
            runInTermux("$PREFIX/bin/pkill", arrayOf("-x", "ttyd"))
            loaded = false
            showStatus("Server বন্ধ। tmux session চালু আছে। আবার শুরু করতে Restart চাপো।")
        }

        return HorizontalScrollView(this).apply {
            setBackgroundColor(0xFF202020.toInt())
            addView(row)
        }
    }

    // Feeds keys into the terminal page. Relies on the page exposing
    // `window.term` (xterm.js). If it does not, the keys do nothing.
    private fun sendKeys(seq: String) {
        val js = "(function(){try{if(window.term){window.term.input(" +
            JSONObject.quote(seq) + ",true);}}catch(e){}})()"
        web.evaluateJavascript(js, null)
    }

    // ---------- start / probe server ----------

    private fun termuxInstalled(): Boolean = try {
        packageManager.getPackageInfo(TERMUX_PKG, 0)
        true
    } catch (e: PackageManager.NameNotFoundException) {
        false
    }

    private fun ensureRunning(force: Boolean) {
        if (connecting) return

        if (!termuxInstalled()) {
            showStatus(
                "Termux নাই। F-Droid বা Termux-এর official GitHub release থেকে ইনস্টল করো। " +
                    "Play Store-এর Termux নিও না (পুরনো)।"
            )
            return
        }
        if (checkSelfPermission(PERM) != PackageManager.PERMISSION_GRANTED) {
            showStatus("Termux-এ command চালানোর অনুমতি দরকার। দেখাচ্ছি…")
            requestPermissions(arrayOf(PERM), REQ_PERM)
            return
        }

        connecting = true
        showStatus("সংযোগ করছি…")
        thread {
            var ok = !force && probe()
            if (!ok) {
                ui.post { showStatus("Terminal server চালু করছি…") }
                if (!startServer()) {
                    connecting = false
                    ui.post {
                        showStatus(
                            "Termux-কে command পাঠানো গেল না। Termux-এ " +
                                "allow-external-apps = true দেওয়া আছে কিনা দেখো (setup.sh এটা করে)।"
                        )
                    }
                    return@thread
                }
                var tries = 0
                while (!ok && tries < 30) {
                    Thread.sleep(1000)
                    ok = probe()
                    tries++
                }
            }
            connecting = false
            ui.post {
                if (ok) {
                    showTerminal()
                } else {
                    showStatus(
                        "Server উঠল না। Termux খুলে `bash setup.sh` চালাও " +
                            "(ttyd আর tmux লাগবে), তারপর Restart চাপো।"
                    )
                }
            }
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != REQ_PERM) return
        if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            ensureRunning(force = false)
        } else {
            showStatus(
                "অনুমতি দেওয়া হয়নি। Android Settings → Apps → PocketAgent → Permissions → " +
                    "Additional permissions → \"Run commands in Termux environment\" চালু করো, " +
                    "তারপর অ্যাপ আবার খোলো।"
            )
        }
    }

    private fun probe(): Boolean = try {
        val c = URL("http://$HOST:$PORT/").openConnection() as HttpURLConnection
        c.connectTimeout = 1500
        c.readTimeout = 1500
        val cred = Base64.encodeToString("$USER:$token".toByteArray(), Base64.NO_WRAP)
        c.setRequestProperty("Authorization", "Basic $cred")
        val code = c.responseCode
        c.disconnect()
        code == 200
    } catch (e: Exception) {
        false
    }

    private fun startServer(): Boolean {
        // token is hex only, so it is safe inside this shell string.
        val cmd = "pkill -x ttyd; sleep 1; exec $PREFIX/bin/ttyd -W -i $HOST -p $PORT " +
            "-c $USER:$token -t fontSize=15 " +
            "$PREFIX/bin/tmux new-session -A -s main"
        return runInTermux("$PREFIX/bin/bash", arrayOf("-c", cmd))
    }

    private fun runInTermux(path: String, args: Array<String>): Boolean = try {
        val i = Intent().apply {
            setClassName(TERMUX_PKG, "com.termux.app.RunCommandService")
            action = "com.termux.RUN_COMMAND"
            putExtra("com.termux.RUN_COMMAND_PATH", path)
            putExtra("com.termux.RUN_COMMAND_ARGUMENTS", args)
            putExtra("com.termux.RUN_COMMAND_WORKDIR", HOME)
            putExtra("com.termux.RUN_COMMAND_BACKGROUND", true)
        }
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(i) else startService(i)
        true
    } catch (e: Exception) {
        false
    }
}
