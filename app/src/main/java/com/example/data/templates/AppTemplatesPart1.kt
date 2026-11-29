package com.example.data.templates

object AppTemplatesPart1 {

    fun calculator(appName: String, pkg: String, pkgPath: String): Map<String, String> = mapOf(
        "app/src/main/java/$pkgPath/MainActivity.kt" to """
            package $pkg

            import android.os.Bundle
            import android.webkit.WebView
            import androidx.appcompat.app.AppCompatActivity

            class MainActivity : AppCompatActivity() {
                override fun onCreate(savedInstanceState: Bundle?) {
                    super.onCreate(savedInstanceState)
                    val webView = WebView(this)
                    webView.settings.javaScriptEnabled = true
                    webView.loadUrl("file:///android_asset/index.html")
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
                    android:id="@+id/tvExpression"
                    android:layout_width="match_parent"
                    android:layout_height="wrap_content"
                    android:text="0"
                    android:textColor="#F0F6FC"
                    android:textSize="36sp"
                    android:gravity="end" />
            </LinearLayout>
        """.trimIndent(),
        "app/src/main/assets/index.html" to """
            <!DOCTYPE html>
            <html>
            <head>
              <meta name="viewport" content="width=device-width, initial-scale=1.0, user-scalable=no">
              <style>
                * { box-sizing: border-box; margin: 0; padding: 0; font-family: system-ui, sans-serif; }
                body { background: #0d1117; color: #f0f6fc; height: 100vh; display: flex; flex-direction: column; padding: 16px; }
                .header { font-size: 13px; color: #38bdf8; letter-spacing: 1px; text-transform: uppercase; margin-bottom: 8px; }
                .display { flex: 1; display: flex; flex-direction: column; justify-content: flex-end; align-items: flex-end; padding: 16px; background: #161b22; border-radius: 16px; margin-bottom: 14px; border: 1px solid #30363d; }
                .expr { font-size: 18px; color: #8b949e; min-height: 24px; word-break: break-all; }
                .res { font-size: 44px; font-weight: 700; color: #f0f6fc; margin-top: 6px; }
                .grid { display: grid; grid-template-columns: repeat(4, 1fr); gap: 10px; }
                button { height: 60px; border: none; border-radius: 14px; font-size: 20px; font-weight: 600; background: #1f2630; color: #f0f6fc; cursor: pointer; }
                button:active { transform: scale(0.95); opacity: 0.85; }
                .op { background: #0c354a; color: #38bdf8; }
                .eq { background: #3fb950; color: #0d1117; }
                .clr { background: #3f1416; color: #f85149; }
              </style>
            </head>
            <body>
              <div class="header">$appName</div>
              <div class="display">
                <div id="expr" class="expr"></div>
                <div id="res" class="res">0</div>
              </div>
              <div class="grid">
                <button class="clr" onclick="clr()">C</button>
                <button class="op" onclick="add('(')">(</button>
                <button class="op" onclick="add(')')">)</button>
                <button class="op" onclick="add('/')">/</button>
                <button onclick="add('7')">7</button><button onclick="add('8')">8</button><button onclick="add('9')">9</button><button class="op" onclick="add('*')">*</button>
                <button onclick="add('4')">4</button><button onclick="add('5')">5</button><button onclick="add('6')">6</button><button class="op" onclick="add('-')">-</button>
                <button onclick="add('1')">1</button><button onclick="add('2')">2</button><button onclick="add('3')">3</button><button class="op" onclick="add('+')">+</button>
                <button onclick="add('0')">0</button><button onclick="add('.')">.</button><button class="op" onclick="back()">DEL</button><button class="eq" onclick="calc()">=</button>
              </div>
              <script>
                let expr = "";
                const exprEl = document.getElementById('expr');
                const resEl = document.getElementById('res');
                function add(v) { expr += v; exprEl.textContent = expr; }
                function clr() { expr = ""; exprEl.textContent = ""; resEl.textContent = "0"; }
                function back() { expr = expr.slice(0, -1); exprEl.textContent = expr; }
                function calc() {
                  try {
                    if (!/^[0-9+\-*/().\s]+$/.test(expr)) throw new Error("Invalid");
                    const val = Function('"use strict"; return (' + expr + ')')();
                    resEl.textContent = Number.isFinite(val) ? String(Math.round(val * 1e8) / 1e8) : "Error";
                  } catch (e) { resEl.textContent = "Error"; }
                }
              </script>
            </body>
            </html>
        """.trimIndent()
    )

    fun musicPlayer(appName: String, pkg: String, pkgPath: String): Map<String, String> = mapOf(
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
                android:padding="20dp"
                android:background="#0D1117">
                <TextView
                    android:layout_width="wrap_content"
                    android:layout_height="wrap_content"
                    android:text="$appName"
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
                body { background: #0d1117; color: #f0f6fc; padding: 18px; display: flex; flex-direction: column; height: 100vh; }
                .title { font-size: 14px; color: #bc8cff; font-weight: 700; text-transform: uppercase; letter-spacing: 1px; }
                .art { margin: 14px 0; height: 150px; border-radius: 18px; background: linear-gradient(135deg, #0c354a, #1f1438); display: flex; align-items: center; justify-content: center; border: 1px solid #30363d; }
                canvas { width: 100%; height: 100%; border-radius: 18px; }
                .track { font-size: 20px; font-weight: 700; }
                .artist { font-size: 13px; color: #8b949e; margin-bottom: 12px; }
                input[type=range] { width: 100%; accent-color: #38bdf8; margin-bottom: 12px; }
                .controls { display: flex; justify-content: center; gap: 16px; margin-bottom: 16px; }
                .btn { background: #1f2630; color: #f0f6fc; border: 1px solid #30363d; padding: 12px 18px; border-radius: 99px; font-weight: 700; }
                .play { background: #38bdf8; color: #0d1117; border: none; padding: 12px 26px; }
                .queue { flex: 1; overflow-y: auto; display: flex; flex-direction: column; gap: 8px; }
                .item { padding: 10px 12px; background: #161b22; border-radius: 10px; border: 1px solid #30363d; display: flex; justify-content: space-between; }
                .active { border-color: #38bdf8; color: #38bdf8; }
              </style>
            </head>
            <body>
              <div class="title">$appName</div>
              <div class="art"><canvas id="viz" width="320" height="140"></canvas></div>
              <div id="track" class="track">Neon Pulse</div>
              <div id="artist" class="artist">Synth Engine • 120 BPM</div>
              <input id="seek" type="range" min="0" max="100" value="0">
              <div class="controls">
                <button class="btn" onclick="prev()">Prev</button>
                <button id="playBtn" class="btn play" onclick="togglePlay()">Play</button>
                <button class="btn" onclick="next()">Next</button>
              </div>
              <div id="queue" class="queue"></div>
              <script>
                const tracks = [
                  { title: "Neon Pulse", freq: 220, tempo: 180 },
                  { title: "Orbital Drift", freq: 261.6, tempo: 240 },
                  { title: "Midnight Compiler", freq: 196, tempo: 150 }
                ];
                let idx = 0, playing = false, ctx = null, timer = null, step = 0;
                const canvas = document.getElementById('viz'), c = canvas.getContext('2d');
                function renderQueue() {
                  document.getElementById('queue').innerHTML = tracks.map((t, i) =>
                    '<div class="item ' + (i === idx ? 'active' : '') + '" onclick="select(' + i + ')"><span>' + t.title + '</span><span>' + t.freq + ' Hz</span></div>'
                  ).join('');
                  document.getElementById('track').textContent = tracks[idx].title;
                }
                function select(i) { idx = i; step = 0; renderQueue(); if (playing) startAudio(); }
                function prev() { select((idx + tracks.length - 1) % tracks.length); }
                function next() { select((idx + 1) % tracks.length); }
                function startAudio() {
                  clearInterval(timer);
                  if (!ctx) ctx = new (window.AudioContext || window.webkitAudioContext)();
                  const notes = [1, 1.25, 1.5, 1.875];
                  timer = setInterval(() => {
                    const osc = ctx.createOscillator(), gain = ctx.createGain();
                    osc.type = 'triangle';
                    osc.frequency.value = tracks[idx].freq * notes[step % notes.length];
                    gain.gain.setValueAtTime(0.12, ctx.currentTime);
                    gain.gain.exponentialRampToValueAtTime(0.001, ctx.currentTime + 0.16);
                    osc.connect(gain); gain.connect(ctx.destination);
                    osc.start(); osc.stop(ctx.currentTime + 0.17);
                    step++; document.getElementById('seek').value = (step * 4) % 100;
                  }, tracks[idx].tempo);
                }
                function togglePlay() {
                  playing = !playing;
                  document.getElementById('playBtn').textContent = playing ? 'Pause' : 'Play';
                  if (playing) startAudio(); else clearInterval(timer);
                }
                function draw() {
                  c.fillStyle = '#0c1824'; c.fillRect(0, 0, canvas.width, canvas.height);
                  for (let i = 0; i < 24; i++) {
                    const h = playing ? 16 + Math.abs(Math.sin(Date.now() * 0.006 + i)) * 90 : 12;
                    c.fillStyle = i % 2 === 0 ? '#38bdf8' : '#bc8cff';
                    c.fillRect(10 + i * 12.5, canvas.height - h - 10, 8, h);
                  }
                  requestAnimationFrame(draw);
                }
                renderQueue(); draw();
              </script>
            </body>
            </html>
        """.trimIndent()
    )

    fun videoPlayer(appName: String, pkg: String, pkgPath: String): Map<String, String> = mapOf(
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
            <FrameLayout xmlns:android="http://schemas.android.com/apk/res/android"
                android:layout_width="match_parent"
                android:layout_height="match_parent"
                android:background="#0D1117">
                <TextView
                    android:layout_width="wrap_content"
                    android:layout_height="wrap_content"
                    android:layout_gravity="center"
                    android:text="$appName"
                    android:textColor="#F0F6FC" />
            </FrameLayout>
        """.trimIndent(),
        "app/src/main/assets/index.html" to """
            <!DOCTYPE html>
            <html>
            <head>
              <meta name="viewport" content="width=device-width, initial-scale=1.0">
              <style>
                * { box-sizing: border-box; margin: 0; padding: 0; font-family: system-ui, sans-serif; }
                body { background: #0d1117; color: #f0f6fc; padding: 16px; display: flex; flex-direction: column; height: 100vh; }
                .viewport { position: relative; width: 100%; aspect-ratio: 16/9; background: #000; border-radius: 14px; overflow: hidden; border: 1px solid #30363d; }
                canvas { width: 100%; height: 100%; display: block; }
                .hud { display: flex; align-items: center; gap: 10px; margin-top: 12px; background: #161b22; padding: 10px 12px; border-radius: 12px; border: 1px solid #30363d; }
                button { background: #38bdf8; color: #0d1117; border: none; padding: 8px 14px; border-radius: 8px; font-weight: 700; }
                .sec { background: #1f2630; color: #f0f6fc; }
                input[type=range] { flex: 1; accent-color: #38bdf8; }
                .meta { margin-top: 14px; color: #8b949e; font-size: 13px; }
              </style>
            </head>
            <body>
              <h3 style="margin-bottom:10px;color:#38bdf8;">$appName</h3>
              <div class="viewport"><canvas id="screen" width="480" height="270"></canvas></div>
              <div class="hud">
                <button id="toggle" onclick="playing=!playing;this.textContent=playing?'Pause':'Play'">Pause</button>
                <input id="timeline" type="range" min="0" max="600" value="0" oninput="frame=Number(this.value)">
                <button class="sec" onclick="speed=speed===1?2:1;this.textContent=speed+'x'">1x</button>
              </div>
              <div class="meta" id="info">Procedural 60 FPS Video Frame Stream • 00:00 / 00:10</div>
              <script>
                const cv = document.getElementById('screen'), ctx = cv.getContext('2d');
                let playing = true, frame = 0, speed = 1;
                function render() {
                  if (playing) frame = (frame + speed) % 600;
                  document.getElementById('timeline').value = frame;
                  document.getElementById('info').textContent = 'Frame ' + frame + ' / 600 • ' + speed + 'x Playback';
                  const g = ctx.createLinearGradient(0, 0, 480, 270);
                  g.addColorStop(0, '#0c2340'); g.addColorStop(1, '#11351c');
                  ctx.fillStyle = g; ctx.fillRect(0, 0, 480, 270);
                  const t = frame * 0.05;
                  for (let i = 0; i < 6; i++) {
                    ctx.beginPath();
                    ctx.arc(240 + Math.cos(t + i) * 120, 135 + Math.sin(t * 1.4 + i) * 65, 18 + i * 4, 0, Math.PI * 2);
                    ctx.fillStyle = i % 2 === 0 ? 'rgba(56,189,248,0.65)' : 'rgba(63,185,80,0.65)';
                    ctx.fill();
                  }
                  ctx.fillStyle = '#fff'; ctx.font = 'bold 16px monospace';
                  ctx.fillText('STREAMING RENDER #' + frame, 18, 30);
                  requestAnimationFrame(render);
                }
                render();
              </script>
            </body>
            </html>
        """.trimIndent()
    )

    fun browser(appName: String, pkg: String, pkgPath: String): Map<String, String> = mapOf(
        "app/src/main/java/$pkgPath/MainActivity.kt" to """
            package $pkg

            import android.os.Bundle
            import android.webkit.WebView
            import android.webkit.WebViewClient
            import androidx.appcompat.app.AppCompatActivity

            class MainActivity : AppCompatActivity() {
                override fun onCreate(savedInstanceState: Bundle?) {
                    super.onCreate(savedInstanceState)
                    val webView = WebView(this).apply {
                        settings.javaScriptEnabled = true
                        webViewClient = WebViewClient()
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
                android:padding="12dp">
                <EditText
                    android:id="@+id/urlBar"
                    android:layout_width="match_parent"
                    android:layout_height="wrap_content"
                    android:text="https://developer.android.com"
                    android:textColor="#F0F6FC" />
            </LinearLayout>
        """.trimIndent(),
        "app/src/main/assets/index.html" to """
            <!DOCTYPE html>
            <html>
            <head>
              <meta name="viewport" content="width=device-width, initial-scale=1.0">
              <style>
                * { box-sizing: border-box; margin: 0; padding: 0; font-family: system-ui, sans-serif; }
                body { background: #0d1117; color: #f0f6fc; height: 100vh; display: flex; flex-direction: column; }
                .bar { display: flex; gap: 8px; padding: 10px; background: #161b22; border-bottom: 1px solid #30363d; }
                input { flex: 1; background: #0d1117; color: #f0f6fc; border: 1px solid #30363d; border-radius: 10px; padding: 8px 12px; }
                button { background: #38bdf8; color: #0d1117; border: none; border-radius: 10px; padding: 8px 14px; font-weight: 700; }
                .bookmarks { display: flex; gap: 8px; padding: 8px 10px; background: #12171f; overflow-x: auto; }
                .chip { background: #1f2630; color: #9ea7b3; border: 1px solid #30363d; border-radius: 99px; padding: 5px 10px; font-size: 12px; white-space: nowrap; }
                iframe { flex: 1; border: none; background: #fff; }
              </style>
            </head>
            <body>
              <div class="bar">
                <input id="url" value="https://example.org" placeholder="Enter URL...">
                <button onclick="go()">Go</button>
              </div>
              <div class="bookmarks">
                <button class="chip" onclick="load('https://example.org')">Example.org</button>
                <button class="chip" onclick="load('https://developer.android.com')">Android Docs</button>
                <button class="chip" onclick="load('https://kotlinlang.org')">Kotlin</button>
              </div>
              <iframe id="frame" src="https://example.org"></iframe>
              <script>
                function load(u) { document.getElementById('url').value = u; go(); }
                function go() {
                  let u = document.getElementById('url').value.trim();
                  if (!u.startsWith('http')) u = 'https://' + u;
                  document.getElementById('frame').src = u;
                }
              </script>
            </body>
            </html>
        """.trimIndent()
    )
}
