package com.example.data.templates

object AppTemplatesPart2 {

    fun socialMedia(appName: String, pkg: String, pkgPath: String): Map<String, String> = mapOf(
        "app/src/main/java/$pkgPath/MainActivity.kt" to """
            package $pkg

            import android.os.Bundle
            import android.webkit.WebView
            import androidx.appcompat.app.AppCompatActivity

            class MainActivity : AppCompatActivity() {
                override fun onCreate(savedInstanceState: Bundle?) {
                    super.onCreate(savedInstanceState)
                    val webView = WebView(this).apply {
                        settings.javaScriptEnabled = true
                        loadUrl("file:///android_asset/index.html")
                    }
                    setContentView(webView)
                }
            }
        """.trimIndent(),
        "app/src/main/res/layout/activity_main.xml" to """
            <?xml version="1.0" encoding="utf-8"?>
            <LinearLayout xmlns:android="http://schemas.android.com/apk/res/android"
                android:layout_width="match_parent"
                android:layout_height="match_parent"
                android:orientation="vertical"
                android:background="#0D1117"
                android:padding="16dp">
                <TextView
                    android:layout_width="wrap_content"
                    android:layout_height="wrap_content"
                    android:text="$appName Feed"
                    android:textColor="#F0F6FC"
                    android:textSize="20sp" />
            </LinearLayout>
        """.trimIndent(),
        "app/src/main/assets/index.html" to """
            <!DOCTYPE html>
            <html>
            <head>
              <meta name="viewport" content="width=device-width, initial-scale=1.0">
              <style>
                * { box-sizing: border-box; margin: 0; padding: 0; font-family: system-ui, sans-serif; }
                body { background: #0d1117; color: #f0f6fc; padding: 14px; }
                .top { display: flex; justify-content: space-between; align-items: center; margin-bottom: 12px; }
                .composer { background: #161b22; border: 1px solid #30363d; border-radius: 14px; padding: 12px; margin-bottom: 14px; }
                textarea { width: 100%; background: #0d1117; color: #f0f6fc; border: 1px solid #30363d; border-radius: 10px; padding: 8px; resize: none; }
                .postBtn { margin-top: 8px; background: #38bdf8; color: #0d1117; border: none; padding: 8px 16px; border-radius: 8px; font-weight: 700; }
                .card { background: #161b22; border: 1px solid #30363d; border-radius: 14px; padding: 14px; margin-bottom: 10px; }
                .author { font-weight: 700; color: #38bdf8; margin-bottom: 6px; }
                .like { margin-top: 10px; background: #1f2630; color: #f0f6fc; border: 1px solid #30363d; padding: 6px 12px; border-radius: 99px; }
              </style>
            </head>
            <body>
              <div class="top"><h3>$appName</h3><span style="color:#3fb950;font-size:12px;">LIVE FEED</span></div>
              <div class="composer">
                <textarea id="input" rows="2" placeholder="Share an update with the community..."></textarea>
                <button class="postBtn" onclick="addPost()">Publish Post</button>
              </div>
              <div id="feed"></div>
              <script>
                const posts = [
                  { author: "@dev_maya", text: "Shipping my first mobile game compiled straight from my phone!", likes: 18 },
                  { author: "@alex_kt", text: "Clean Kotlin + Canvas2D runs silky smooth at 60 FPS.", likes: 11 }
                ];
                function render() {
                  document.getElementById('feed').innerHTML = posts.map((p, i) =>
                    '<div class="card"><div class="author">' + p.author + '</div><div>' + p.text +
                    '</div><button class="like" onclick="posts[' + i + '].likes++;render()">Like (' + p.likes + ')</button></div>'
                  ).join('');
                }
                function addPost() {
                  const el = document.getElementById('input');
                  if (!el.value.trim()) return;
                  posts.unshift({ author: "@you", text: el.value.trim(), likes: 0 });
                  el.value = ""; render();
                }
                render();
              </script>
            </body>
            </html>
        """.trimIndent()
    )

    fun educational(appName: String, pkg: String, pkgPath: String): Map<String, String> = mapOf(
        "app/src/main/java/$pkgPath/MainActivity.kt" to """
            package $pkg

            import android.os.Bundle
            import android.webkit.WebView
            import androidx.appcompat.app.AppCompatActivity

            class MainActivity : AppCompatActivity() {
                override fun onCreate(savedInstanceState: Bundle?) {
                    super.onCreate(savedInstanceState)
                    val webView = WebView(this).apply {
                        settings.javaScriptEnabled = true
                        loadUrl("file:///android_asset/index.html")
                    }
                    setContentView(webView)
                }
            }
        """.trimIndent(),
        "app/src/main/res/layout/activity_main.xml" to """
            <?xml version="1.0" encoding="utf-8"?>
            <LinearLayout xmlns:android="http://schemas.android.com/apk/res/android"
                android:layout_width="match_parent"
                android:layout_height="match_parent"
                android:orientation="vertical"
                android:background="#0D1117"
                android:padding="16dp">
                <TextView
                    android:layout_width="wrap_content"
                    android:layout_height="wrap_content"
                    android:text="$appName Quiz"
                    android:textColor="#3FB950"
                    android:textSize="22sp" />
            </LinearLayout>
        """.trimIndent(),
        "app/src/main/assets/index.html" to """
            <!DOCTYPE html>
            <html>
            <head>
              <meta name="viewport" content="width=device-width, initial-scale=1.0">
              <style>
                * { box-sizing: border-box; margin: 0; padding: 0; font-family: system-ui, sans-serif; }
                body { background: #0d1117; color: #f0f6fc; padding: 18px; }
                .badge { display: inline-block; background: #0c354a; color: #38bdf8; padding: 4px 10px; border-radius: 99px; font-size: 12px; margin-bottom: 12px; }
                .card { background: #161b22; border: 1px solid #30363d; border-radius: 16px; padding: 16px; }
                .q { font-size: 18px; font-weight: 700; margin-bottom: 14px; }
                .opt { display: block; width: 100%; text-align: left; padding: 12px; margin-bottom: 8px; background: #1f2630; color: #f0f6fc; border: 1px solid #30363d; border-radius: 10px; font-size: 15px; }
                .status { margin-top: 12px; font-weight: 700; color: #3fb950; }
              </style>
            </head>
            <body>
              <div class="badge">$appName • Score: <span id="score">0</span></div>
              <div class="card">
                <div id="q" class="q"></div>
                <div id="opts"></div>
                <div id="status" class="status"></div>
              </div>
              <script>
                const quiz = [
                  { q: "Which file declares an Android app's components and permissions?", opts: ["AndroidManifest.xml", "strings.xml", "colors.xml"], ans: 0 },
                  { q: "Which bytecode format runs on Android Runtime (ART)?", opts: ["DEX", "ELF-x86", "WASM"], ans: 0 },
                  { q: "Which keyword defines an immutable variable in Kotlin?", opts: ["var", "val", "let"], ans: 1 }
                ];
                let i = 0, score = 0;
                function show() {
                  const item = quiz[i % quiz.length];
                  document.getElementById('q').textContent = (i + 1) + ". " + item.q;
                  document.getElementById('opts').innerHTML = item.opts.map((o, idx) =>
                    '<button class="opt" onclick="pick(' + idx + ')">' + o + '</button>'
                  ).join('');
                }
                function pick(idx) {
                  const item = quiz[i % quiz.length];
                  if (idx === item.ans) { score += 10; document.getElementById('status').textContent = "Correct! +10 pts"; }
                  else { document.getElementById('status').textContent = "Answer: " + item.opts[item.ans]; }
                  document.getElementById('score').textContent = score;
                  i++; setTimeout(show, 700);
                }
                show();
              </script>
            </body>
            </html>
        """.trimIndent()
    )

    fun utility(appName: String, pkg: String, pkgPath: String): Map<String, String> = mapOf(
        "app/src/main/java/$pkgPath/MainActivity.kt" to """
            package $pkg

            import android.os.Bundle
            import android.webkit.WebView
            import androidx.appcompat.app.AppCompatActivity

            class MainActivity : AppCompatActivity() {
                override fun onCreate(savedInstanceState: Bundle?) {
                    super.onCreate(savedInstanceState)
                    val webView = WebView(this).apply {
                        settings.javaScriptEnabled = true
                        loadUrl("file:///android_asset/index.html")
                    }
                    setContentView(webView)
                }
            }
        """.trimIndent(),
        "app/src/main/res/layout/activity_main.xml" to """
            <?xml version="1.0" encoding="utf-8"?>
            <LinearLayout xmlns:android="http://schemas.android.com/apk/res/android"
                android:layout_width="match_parent"
                android:layout_height="match_parent"
                android:orientation="vertical"
                android:background="#0D1117"
                android:padding="16dp">
                <TextView
                    android:layout_width="wrap_content"
                    android:layout_height="wrap_content"
                    android:text="$appName Toolkit"
                    android:textColor="#38BDF8"
                    android:textSize="22sp" />
            </LinearLayout>
        """.trimIndent(),
        "app/src/main/assets/index.html" to """
            <!DOCTYPE html>
            <html>
            <head>
              <meta name="viewport" content="width=device-width, initial-scale=1.0">
              <style>
                * { box-sizing: border-box; margin: 0; padding: 0; font-family: system-ui, sans-serif; }
                body { background: #0d1117; color: #f0f6fc; padding: 16px; display: flex; flex-direction: column; gap: 12px; }
                .card { background: #161b22; border: 1px solid #30363d; border-radius: 14px; padding: 14px; }
                .time { font-size: 36px; font-family: monospace; color: #38bdf8; margin: 8px 0; }
                button { background: #38bdf8; color: #0d1117; border: none; border-radius: 8px; padding: 8px 14px; font-weight: 700; margin-right: 6px; }
                input { width: 100%; background: #0d1117; color: #f0f6fc; border: 1px solid #30363d; border-radius: 8px; padding: 8px; margin-top: 8px; }
              </style>
            </head>
            <body>
              <h3>$appName</h3>
              <div class="card">
                <div style="font-size:12px;color:#8b949e;">PRECISION STOPWATCH</div>
                <div id="sw" class="time">00:00.0</div>
                <button onclick="toggleSw()">Start / Stop</button>
                <button style="background:#1f2630;color:#f0f6fc;" onclick="ms=0;renderSw()">Reset</button>
              </div>
              <div class="card">
                <div style="font-size:12px;color:#8b949e;">UNIT CONVERTER (KM -> MILES)</div>
                <input id="km" type="number" value="10" oninput="conv()">
                <div id="mi" style="margin-top:8px;color:#3fb950;font-weight:700;">10 km = 6.2137 mi</div>
              </div>
              <script>
                let ms = 0, run = false;
                setInterval(() => { if (run) { ms += 100; renderSw(); } }, 100);
                function toggleSw() { run = !run; }
                function renderSw() {
                  const s = (ms / 1000).toFixed(1);
                  document.getElementById('sw').textContent = s.padStart(5, '0') + ' s';
                }
                function conv() {
                  const v = parseFloat(document.getElementById('km').value || '0');
                  document.getElementById('mi').textContent = v + ' km = ' + (v * 0.621371).toFixed(4) + ' mi';
                }
              </script>
            </body>
            </html>
        """.trimIndent()
    )

    fun customApp(appName: String, pkg: String, pkgPath: String): Map<String, String> = mapOf(
        "app/src/main/java/$pkgPath/MainActivity.kt" to """
            package $pkg

            import android.os.Bundle
            import android.widget.TextView
            import androidx.appcompat.app.AppCompatActivity

            class MainActivity : AppCompatActivity() {
                override fun onCreate(savedInstanceState: Bundle?) {
                    super.onCreate(savedInstanceState)
                    setContentView(R.layout.activity_main)
                    val title = findViewById<TextView>(R.id.tvTitle)
                    title.text = "$appName"
                }
            }
        """.trimIndent(),
        "app/src/main/res/layout/activity_main.xml" to """
            <?xml version="1.0" encoding="utf-8"?>
            <LinearLayout xmlns:android="http://schemas.android.com/apk/res/android"
                android:layout_width="match_parent"
                android:layout_height="match_parent"
                android:orientation="vertical"
                android:gravity="center"
                android:padding="24dp"
                android:background="#0D1117">

                <TextView
                    android:id="@+id/tvTitle"
                    android:layout_width="wrap_content"
                    android:layout_height="wrap_content"
                    android:text="@string/app_name"
                    android:textColor="#38BDF8"
                    android:textSize="26sp" />

                <TextView
                    android:id="@+id/tvSubtitle"
                    android:layout_width="wrap_content"
                    android:layout_height="wrap_content"
                    android:layout_marginTop="12dp"
                    android:text="Edit activity_main.xml or assets/index.html to customize"
                    android:textColor="#9EA7B3"
                    android:textSize="14sp" />

                <Button
                    android:id="@+id/btnAction"
                    android:layout_width="wrap_content"
                    android:layout_height="wrap_content"
                    android:layout_marginTop="24dp"
                    android:text="Run Action"
                    android:background="#3FB950"
                    android:textColor="#0D1117" />
            </LinearLayout>
        """.trimIndent(),
        "scripts/helper.py" to """
            # Python helper script - runnable directly in ForgeIDE Console & Preview
            def fibonacci(n):
                seq = [0, 1]
                for i in range(2, n):
                    seq.append(seq[i - 1] + seq[i - 2])
                return seq

            print("ForgeIDE Python Runtime Ready")
            print(fibonacci(8))
        """.trimIndent()
    )
}
