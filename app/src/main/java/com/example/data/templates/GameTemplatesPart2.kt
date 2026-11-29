package com.example.data.templates

object GameTemplatesPart2 {

    fun adventureGame(appName: String, pkg: String, pkgPath: String): Map<String, String> = mapOf(
        "app/src/main/java/$pkgPath/MainActivity.kt" to hostKt(pkg),
        "app/src/main/res/layout/activity_main.xml" to layoutXml(appName),
        "app/src/main/assets/index.html" to """
            <!DOCTYPE html>
            <html>
            <head>
              <meta name="viewport" content="width=device-width, initial-scale=1.0, user-scalable=no">
              <style>
                * { margin: 0; padding: 0; user-select: none; font-family: monospace; }
                body { background: #0d1410; color: #f0f6fc; display: flex; flex-direction: column; height: 100vh; }
                canvas { flex: 1; width: 100%; display: block; }
                .pad { display: flex; justify-content: center; gap: 10px; padding: 10px; background: #161b22; }
                button { background: #1f2630; color: #38bdf8; border: 1px solid #30363d; padding: 12px 18px; border-radius: 10px; font-weight: 700; }
              </style>
            </head>
            <body>
              <canvas id="c" width="360" height="420"></canvas>
              <div class="pad">
                <button onclick="move(-1,0)">LEFT</button>
                <button onclick="move(0,-1)">UP</button>
                <button onclick="move(0,1)">DOWN</button>
                <button onclick="move(1,0)">RIGHT</button>
              </div>
              <script>
                const cv = document.getElementById('c'), ctx = cv.getContext('2d');
                let hero = { x: 1, y: 1 }, gems = [{ x: 6, y: 2 }, { x: 3, y: 7 }, { x: 7, y: 8 }], msg = 'Collect all 3 Relic Gems!';
                function move(dx, dy) {
                  hero.x = Math.max(0, Math.min(8, hero.x + dx));
                  hero.y = Math.max(0, Math.min(9, hero.y + dy));
                  gems = gems.filter(g => !(g.x === hero.x && g.y === hero.y));
                  msg = gems.length === 0 ? 'Quest Complete! All Relics Found!' : 'Gems remaining: ' + gems.length;
                }
                function draw() {
                  ctx.fillStyle = '#0d1410'; ctx.fillRect(0, 0, cv.width, cv.height);
                  for (let y = 0; y < 10; y++) for (let x = 0; x < 9; x++) {
                    ctx.strokeStyle = '#1b2b20'; ctx.strokeRect(x * 40, 36 + y * 38, 38, 36);
                  }
                  gems.forEach(g => { ctx.fillStyle = '#bc8cff'; ctx.fillRect(g.x * 40 + 10, 46 + g.y * 38, 18, 18); });
                  ctx.fillStyle = '#3fb950'; ctx.fillRect(hero.x * 40 + 7, 43 + hero.y * 38, 24, 24);
                  ctx.fillStyle = '#f0f6fc'; ctx.font = 'bold 13px monospace'; ctx.fillText('$appName • ' + msg, 10, 22);
                  requestAnimationFrame(draw);
                }
                draw();
              </script>
            </body>
            </html>
        """.trimIndent()
    )

    fun platformerGame(appName: String, pkg: String, pkgPath: String): Map<String, String> = mapOf(
        "app/src/main/java/$pkgPath/MainActivity.kt" to hostKt(pkg),
        "app/src/main/res/layout/activity_main.xml" to layoutXml(appName),
        "app/src/main/assets/index.html" to """
            <!DOCTYPE html>
            <html>
            <head>
              <meta name="viewport" content="width=device-width, initial-scale=1.0, user-scalable=no">
              <style>
                * { margin: 0; padding: 0; user-select: none; }
                body { background: #0d1117; overflow: hidden; font-family: monospace; }
                canvas { display: block; width: 100vw; height: 100vh; touch-action: none; }
              </style>
            </head>
            <body>
              <canvas id="c"></canvas>
              <script>
                const cv = document.getElementById('c'), ctx = cv.getContext('2d');
                function resize() { cv.width = window.innerWidth; cv.height = window.innerHeight; }
                resize(); window.addEventListener('resize', resize);
                let py = 200, vy = 0, obs = [], score = 0, alive = true, t = 0;
                cv.addEventListener('pointerdown', () => {
                  if (!alive) { alive = true; obs = []; score = 0; vy = 0; py = 200; return; }
                  if (py >= cv.height - 112) vy = -13.5;
                });
                function loop() {
                  t++; const ground = cv.height - 80;
                  if (alive) {
                    vy += 0.65; py = Math.min(ground - 32, py + vy);
                    if (t % 75 === 0) obs.push({ x: cv.width + 20, w: 24, h: 36 + Math.random() * 24 });
                    score++;
                  }
                  ctx.fillStyle = '#0d1117'; ctx.fillRect(0, 0, cv.width, cv.height);
                  ctx.fillStyle = '#1f2630'; ctx.fillRect(0, ground, cv.width, 80);
                  ctx.fillStyle = '#38bdf8'; ctx.fillRect(58, py, 32, 32);
                  obs.forEach(o => {
                    if (alive) o.x -= 5.2;
                    ctx.fillStyle = '#d29922'; ctx.fillRect(o.x, ground - o.h, o.w, o.h);
                    if (o.x < 90 && o.x + o.w > 58 && py + 32 > ground - o.h) alive = false;
                  });
                  obs = obs.filter(o => o.x > -40);
                  ctx.fillStyle = '#f0f6fc'; ctx.font = 'bold 15px monospace';
                  ctx.fillText('$appName • SCORE: ' + score + ' (Tap to Jump)', 14, 28);
                  if (!alive) { ctx.fillStyle = '#f85149'; ctx.font = 'bold 22px monospace'; ctx.fillText('FELL! TAP TO RESTART', 24, cv.height / 2); }
                  requestAnimationFrame(loop);
                }
                loop();
              </script>
            </body>
            </html>
        """.trimIndent()
    )

    fun simulationGame(appName: String, pkg: String, pkgPath: String): Map<String, String> = mapOf(
        "app/src/main/java/$pkgPath/MainActivity.kt" to hostKt(pkg),
        "app/src/main/res/layout/activity_main.xml" to layoutXml(appName),
        "app/src/main/assets/index.html" to """
            <!DOCTYPE html>
            <html>
            <head>
              <meta name="viewport" content="width=device-width, initial-scale=1.0">
              <style>
                * { box-sizing: border-box; margin: 0; padding: 0; font-family: system-ui, sans-serif; }
                body { background: #0d1117; color: #f0f6fc; padding: 16px; }
                .stats { display: grid; grid-template-columns: repeat(3, 1fr); gap: 8px; margin: 12px 0; }
                .stat { background: #161b22; border: 1px solid #30363d; border-radius: 10px; padding: 10px; text-align: center; }
                .grid { display: grid; grid-template-columns: repeat(4, 1fr); gap: 8px; margin-bottom: 12px; }
                .cell { aspect-ratio: 1; background: #161b22; border: 1px solid #30363d; border-radius: 10px; display: flex; align-items: center; justify-content: center; font-size: 12px; font-weight: 700; }
                button.act { background: #38bdf8; color: #0d1117; border: none; padding: 10px 14px; border-radius: 10px; font-weight: 700; margin-right: 6px; }
              </style>
            </head>
            <body>
              <h3>$appName</h3>
              <div class="stats">
                <div class="stat"><div style="font-size:11px;color:#8b949e">CREDITS</div><div id="cr" style="color:#3fb950;font-weight:700">120</div></div>
                <div class="stat"><div style="font-size:11px;color:#8b949e">ENERGY</div><div id="en" style="color:#38bdf8;font-weight:700">10</div></div>
                <div class="stat"><div style="font-size:11px;color:#8b949e">POP</div><div id="pop" style="color:#bc8cff;font-weight:700">5</div></div>
              </div>
              <div id="grid" class="grid"></div>
              <button class="act" onclick="tool='SOLAR'">Solar (+En)</button>
              <button class="act" onclick="tool='HAB'">Habitat (+Pop)</button>
              <script>
                let credits = 120, energy = 10, pop = 5, tool = 'SOLAR';
                const cells = Array(12).fill('');
                function build(i) {
                  if (cells[i] || credits < 30) return;
                  credits -= 30; cells[i] = tool;
                  if (tool === 'SOLAR') energy += 6; else pop += 8;
                  render();
                }
                setInterval(() => { credits += Math.min(energy, pop) * 2; render(); }, 1500);
                function render() {
                  document.getElementById('cr').textContent = credits;
                  document.getElementById('en').textContent = energy;
                  document.getElementById('pop').textContent = pop;
                  document.getElementById('grid').innerHTML = cells.map((c, i) =>
                    '<div class="cell" onclick="build(' + i + ')" style="border-color:' + (c ? '#3fb950' : '#30363d') + '">' + (c || '+') + '</div>'
                  ).join('');
                }
                render();
              </script>
            </body>
            </html>
        """.trimIndent()
    )

    fun customGame(appName: String, pkg: String, pkgPath: String): Map<String, String> = mapOf(
        "app/src/main/java/$pkgPath/MainActivity.kt" to hostKt(pkg),
        "app/src/main/res/layout/activity_main.xml" to layoutXml(appName),
        "app/src/main/assets/index.html" to """
            <!DOCTYPE html>
            <html>
            <head>
              <meta name="viewport" content="width=device-width, initial-scale=1.0, user-scalable=no">
              <style>
                * { margin: 0; padding: 0; }
                body { background: #0d1117; overflow: hidden; font-family: monospace; }
                canvas { display: block; width: 100vw; height: 100vh; touch-action: none; }
              </style>
            </head>
            <body>
              <canvas id="c"></canvas>
              <script>
                const cv = document.getElementById('c'), ctx = cv.getContext('2d');
                function resize() { cv.width = window.innerWidth; cv.height = window.innerHeight; }
                resize(); window.addEventListener('resize', resize);
                let x = 150, y = 240, vx = 3.2, vy = 2.6;
                cv.addEventListener('pointerdown', e => { x = e.clientX; y = e.clientY; });
                function update() {
                  x += vx; y += vy;
                  if (x < 24 || x > cv.width - 24) vx *= -1;
                  if (y < 24 || y > cv.height - 24) vy *= -1;
                  ctx.fillStyle = '#0d1117'; ctx.fillRect(0, 0, cv.width, cv.height);
                  ctx.fillStyle = '#38bdf8'; ctx.beginPath(); ctx.arc(x, y, 22, 0, Math.PI * 2); ctx.fill();
                  ctx.fillStyle = '#f0f6fc'; ctx.font = 'bold 14px monospace';
                  ctx.fillText('$appName • Custom Game Loop (Tap to Warp)', 14, 28);
                  requestAnimationFrame(update);
                }
                update();
              </script>
            </body>
            </html>
        """.trimIndent()
    )

    private fun hostKt(pkg: String): String = """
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
    """.trimIndent()

    private fun layoutXml(appName: String): String = """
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
                android:textColor="#3FB950" />
        </FrameLayout>
    """.trimIndent()
}
