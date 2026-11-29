package com.example.data.templates

object GameTemplatesPart1 {

    fun game2D(appName: String, pkg: String, pkgPath: String): Map<String, String> = mapOf(
        "app/src/main/java/$pkgPath/MainActivity.kt" to gameHostKt(pkg, "Game2DView"),
        "app/src/main/res/layout/activity_main.xml" to gameLayoutXml(appName),
        "app/src/main/assets/index.html" to """
            <!DOCTYPE html>
            <html>
            <head>
              <meta name="viewport" content="width=device-width, initial-scale=1.0, user-scalable=no">
              <style>
                * { margin: 0; padding: 0; box-sizing: border-box; user-select: none; }
                body { background: #070b12; overflow: hidden; font-family: monospace; color: #f0f6fc; }
                canvas { display: block; width: 100vw; height: 100vh; touch-action: none; }
              </style>
            </head>
            <body>
              <canvas id="c"></canvas>
              <script>
                const cv = document.getElementById('c'), ctx = cv.getContext('2d');
                function resize() { cv.width = window.innerWidth; cv.height = window.innerHeight; }
                resize(); window.addEventListener('resize', resize);
                let px = cv.width / 2, score = 0, hp = 3, bullets = [], foes = [], tick = 0;
                cv.addEventListener('pointermove', e => { px = e.clientX; });
                cv.addEventListener('pointerdown', e => { px = e.clientX; bullets.push({ x: px, y: cv.height - 70 }); });
                function loop() {
                  tick++;
                  if (tick % 16 === 0) bullets.push({ x: px, y: cv.height - 70 });
                  if (tick % 32 === 0) foes.push({ x: 24 + Math.random() * (cv.width - 48), y: -20, vy: 2.4 + Math.min(4, score * 0.05) });
                  ctx.fillStyle = '#070b12'; ctx.fillRect(0, 0, cv.width, cv.height);
                  ctx.fillStyle = '#38bdf8';
                  ctx.beginPath(); ctx.moveTo(px, cv.height - 65); ctx.lineTo(px - 18, cv.height - 32); ctx.lineTo(px + 18, cv.height - 32); ctx.fill();
                  bullets = bullets.filter(b => b.y > -10);
                  bullets.forEach(b => { b.y -= 9; ctx.fillStyle = '#3fb950'; ctx.fillRect(b.x - 3, b.y, 6, 14); });
                  for (let i = foes.length - 1; i >= 0; i--) {
                    const f = foes[i]; f.y += f.vy;
                    ctx.fillStyle = '#f85149'; ctx.beginPath(); ctx.arc(f.x, f.y, 15, 0, Math.PI * 2); ctx.fill();
                    for (let j = bullets.length - 1; j >= 0; j--) {
                      if (Math.hypot(bullets[j].x - f.x, bullets[j].y - f.y) < 18) {
                        foes.splice(i, 1); bullets.splice(j, 1); score += 10; break;
                      }
                    }
                    if (f && f.y > cv.height) { foes.splice(i, 1); if (hp > 0) hp--; }
                  }
                  ctx.fillStyle = '#f0f6fc'; ctx.font = 'bold 15px monospace';
                  ctx.fillText('$appName  SCORE: ' + score + '  HP: ' + hp, 14, 28);
                  if (hp <= 0) {
                    ctx.fillStyle = 'rgba(0,0,0,0.65)'; ctx.fillRect(0, 0, cv.width, cv.height);
                    ctx.fillStyle = '#f85149'; ctx.font = 'bold 26px monospace';
                    ctx.fillText('GAME OVER - TAP TO RETRY', 24, cv.height / 2);
                  }
                  requestAnimationFrame(loop);
                }
                cv.addEventListener('click', () => { if (hp <= 0) { hp = 3; score = 0; foes = []; bullets = []; } });
                loop();
              </script>
            </body>
            </html>
        """.trimIndent()
    )

    fun game3D(appName: String, pkg: String, pkgPath: String): Map<String, String> = mapOf(
        "app/src/main/java/$pkgPath/MainActivity.kt" to gameHostKt(pkg, "GLSurfaceView"),
        "app/src/main/res/layout/activity_main.xml" to gameLayoutXml(appName),
        "app/src/main/assets/index.html" to """
            <!DOCTYPE html>
            <html>
            <head>
              <meta name="viewport" content="width=device-width, initial-scale=1.0, user-scalable=no">
              <style>
                * { margin: 0; padding: 0; }
                body { background: #090d14; overflow: hidden; font-family: monospace; color: #38bdf8; }
                canvas { display: block; width: 100vw; height: 100vh; touch-action: none; }
              </style>
            </head>
            <body>
              <canvas id="c"></canvas>
              <script>
                const cv = document.getElementById('c'), ctx = cv.getContext('2d');
                function resize() { cv.width = window.innerWidth; cv.height = window.innerHeight; }
                resize(); window.addEventListener('resize', resize);
                const verts = [[-1,-1,-1],[1,-1,-1],[1,1,-1],[-1,1,-1],[-1,-1,1],[1,-1,1],[1,1,1],[-1,1,1]];
                const edges = [[0,1],[1,2],[2,3],[3,0],[4,5],[5,6],[6,7],[7,4],[0,4],[1,5],[2,6],[3,7]];
                let ax = 0.4, ay = 0.6, drag = false, lx = 0, ly = 0;
                cv.addEventListener('pointerdown', e => { drag = true; lx = e.clientX; ly = e.clientY; });
                cv.addEventListener('pointerup', () => drag = false);
                cv.addEventListener('pointermove', e => { if (!drag) return; ay += (e.clientX - lx) * 0.01; ax += (e.clientY - ly) * 0.01; lx = e.clientX; ly = e.clientY; });
                function proj([x, y, z]) {
                  const cy = Math.cos(ay), sy = Math.sin(ay), cx = Math.cos(ax), sx = Math.sin(ax);
                  const x1 = x * cy - z * sy, z1 = x * sy + z * cy;
                  const y2 = y * cx - z1 * sx, z2 = y * sx + z1 * cx + 4.2;
                  const s = Math.min(cv.width, cv.height) * 0.55 / z2;
                  return [cv.width / 2 + x1 * s, cv.height / 2 + y2 * s];
                }
                function loop() {
                  if (!drag) { ay += 0.015; ax += 0.008; }
                  ctx.fillStyle = '#090d14'; ctx.fillRect(0, 0, cv.width, cv.height);
                  const pts = verts.map(proj);
                  ctx.strokeStyle = '#38bdf8'; ctx.lineWidth = 2.5;
                  edges.forEach(([a, b]) => { ctx.beginPath(); ctx.moveTo(pts[a][0], pts[a][1]); ctx.lineTo(pts[b][0], pts[b][1]); ctx.stroke(); });
                  pts.forEach(([px, py]) => { ctx.fillStyle = '#3fb950'; ctx.beginPath(); ctx.arc(px, py, 5, 0, Math.PI * 2); ctx.fill(); });
                  ctx.fillStyle = '#f0f6fc'; ctx.font = 'bold 14px monospace';
                  ctx.fillText('$appName • 3D Projection (Drag to Orbit)', 14, 28);
                  requestAnimationFrame(loop);
                }
                loop();
              </script>
            </body>
            </html>
        """.trimIndent()
    )

    fun racingGame(appName: String, pkg: String, pkgPath: String): Map<String, String> = mapOf(
        "app/src/main/java/$pkgPath/MainActivity.kt" to gameHostKt(pkg, "RacingSurfaceView"),
        "app/src/main/res/layout/activity_main.xml" to gameLayoutXml(appName),
        "app/src/main/assets/index.html" to """
            <!DOCTYPE html>
            <html>
            <head>
              <meta name="viewport" content="width=device-width, initial-scale=1.0, user-scalable=no">
              <style>
                * { margin: 0; padding: 0; user-select: none; }
                body { background: #111822; overflow: hidden; font-family: monospace; }
                canvas { display: block; width: 100vw; height: 100vh; touch-action: none; }
              </style>
            </head>
            <body>
              <canvas id="c"></canvas>
              <script>
                const cv = document.getElementById('c'), ctx = cv.getContext('2d');
                function resize() { cv.width = window.innerWidth; cv.height = window.innerHeight; }
                resize(); window.addEventListener('resize', resize);
                let lane = 1, speed = 6, dist = 0, rivals = [], alive = true, offset = 0;
                cv.addEventListener('pointerdown', e => {
                  if (!alive) { alive = true; dist = 0; rivals = []; speed = 6; return; }
                  lane = e.clientX < cv.width / 2 ? Math.max(0, lane - 1) : Math.min(2, lane + 1);
                });
                function loop() {
                  const roadW = Math.min(300, cv.width * 0.78), roadX = (cv.width - roadW) / 2, lw = roadW / 3;
                  if (alive) {
                    dist += speed * 0.2; offset = (offset + speed) % 60; speed = Math.min(14, 6 + dist * 0.004);
                    if (Math.random() < 0.03) rivals.push({ lane: Math.floor(Math.random() * 3), y: -70 });
                  }
                  ctx.fillStyle = '#0d1117'; ctx.fillRect(0, 0, cv.width, cv.height);
                  ctx.fillStyle = '#1f2630'; ctx.fillRect(roadX, 0, roadW, cv.height);
                  ctx.strokeStyle = '#d29922'; ctx.setLineDash([28, 32]); ctx.lineDashOffset = -offset; ctx.lineWidth = 3;
                  for (let i = 1; i < 3; i++) { ctx.beginPath(); ctx.moveTo(roadX + lw * i, 0); ctx.lineTo(roadX + lw * i, cv.height); ctx.stroke(); }
                  ctx.setLineDash([]);
                  const py = cv.height - 110, px = roadX + lane * lw + lw / 2 - 20;
                  ctx.fillStyle = '#38bdf8'; ctx.fillRect(px, py, 40, 72);
                  rivals.forEach((r, idx) => {
                    if (alive) r.y += speed * 0.85;
                    const rx = roadX + r.lane * lw + lw / 2 - 20;
                    ctx.fillStyle = '#f85149'; ctx.fillRect(rx, r.y, 40, 72);
                    if (r.lane === lane && Math.abs(r.y - py) < 66) alive = false;
                  });
                  rivals = rivals.filter(r => r.y < cv.height + 80);
                  ctx.fillStyle = '#f0f6fc'; ctx.font = 'bold 15px monospace';
                  ctx.fillText('$appName • ' + Math.floor(dist) + 'm  (Tap Left/Right)', 14, 28);
                  if (!alive) { ctx.fillStyle = '#f85149'; ctx.font = 'bold 24px monospace'; ctx.fillText('CRASH! TAP TO RACE', 28, cv.height / 2); }
                  requestAnimationFrame(loop);
                }
                loop();
              </script>
            </body>
            </html>
        """.trimIndent()
    )

    fun carDriftGame(appName: String, pkg: String, pkgPath: String): Map<String, String> = mapOf(
        "app/src/main/java/$pkgPath/MainActivity.kt" to gameHostKt(pkg, "CarPhysicsView"),
        "app/src/main/res/layout/activity_main.xml" to gameLayoutXml(appName),
        "app/src/main/assets/index.html" to """
            <!DOCTYPE html>
            <html>
            <head>
              <meta name="viewport" content="width=device-width, initial-scale=1.0, user-scalable=no">
              <style>
                * { margin: 0; padding: 0; user-select: none; }
                body { background: #141a22; overflow: hidden; font-family: monospace; }
                canvas { display: block; width: 100vw; height: 100vh; touch-action: none; }
              </style>
            </head>
            <body>
              <canvas id="c"></canvas>
              <script>
                const cv = document.getElementById('c'), ctx = cv.getContext('2d');
                function resize() { cv.width = window.innerWidth; cv.height = window.innerHeight; }
                resize(); window.addEventListener('resize', resize);
                let car = { x: 180, y: 300, angle: -Math.PI / 2, speed: 3.4 }, steer = 0, skids = [];
                cv.addEventListener('pointerdown', e => { steer = e.clientX < cv.width / 2 ? -0.06 : 0.06; });
                cv.addEventListener('pointerup', () => { steer = 0; });
                function loop() {
                  car.angle += steer;
                  car.x = (car.x + Math.cos(car.angle) * car.speed + cv.width) % cv.width;
                  car.y = (car.y + Math.sin(car.angle) * car.speed + cv.height) % cv.height;
                  if (steer !== 0) skids.push({ x: car.x, y: car.y });
                  if (skids.length > 90) skids.shift();
                  ctx.fillStyle = '#141a22'; ctx.fillRect(0, 0, cv.width, cv.height);
                  ctx.strokeStyle = '#30363d'; ctx.lineWidth = 28;
                  ctx.strokeRect(40, 70, cv.width - 80, cv.height - 140);
                  skids.forEach(s => { ctx.fillStyle = 'rgba(0,0,0,0.45)'; ctx.fillRect(s.x - 4, s.y - 4, 8, 8); });
                  ctx.save(); ctx.translate(car.x, car.y); ctx.rotate(car.angle);
                  ctx.fillStyle = '#3fb950'; ctx.fillRect(-20, -11, 40, 22);
                  ctx.fillStyle = '#0d1117'; ctx.fillRect(4, -8, 9, 16);
                  ctx.restore();
                  ctx.fillStyle = '#f0f6fc'; ctx.font = 'bold 14px monospace';
                  ctx.fillText('$appName • Hold Left/Right to Drift', 14, 28);
                  requestAnimationFrame(loop);
                }
                loop();
              </script>
            </body>
            </html>
        """.trimIndent()
    )

    private fun gameHostKt(pkg: String, viewName: String): String = """
        package $pkg

        import android.os.Bundle
        import android.webkit.WebView
        import androidx.appcompat.app.AppCompatActivity

        // Host Activity for $viewName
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

    private fun gameLayoutXml(appName: String): String = """
        <?xml version="1.0" encoding="utf-8"?>
        <FrameLayout xmlns:android="http://schemas.android.com/apk/res/android"
            android:layout_width="match_parent"
            android:layout_height="match_parent"
            android:background="#090D14">
            <TextView
                android:layout_width="wrap_content"
                android:layout_height="wrap_content"
                android:layout_gravity="center"
                android:text="$appName"
                android:textColor="#38BDF8" />
        </FrameLayout>
    """.trimIndent()
}
