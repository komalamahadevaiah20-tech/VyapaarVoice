import http from "node:http";
import fs from "node:fs";
import path from "node:path";

const PORT = Number(process.env.PORT || 3000);
const ROOT_DIR = process.cwd();
const APK_PATH = process.env.APK_PATH || path.join(ROOT_DIR, "artifacts", "vyapaarvoice-debug.apk");

function readJsonSafe(filePath, fallback) {
  try {
    return JSON.parse(fs.readFileSync(filePath, "utf8"));
  } catch {
    return fallback;
  }
}

const metadata = readJsonSafe(path.join(ROOT_DIR, "metadata.json"), {
  name: "VyapaarVoice",
  description: "Smart Business Assistant for Bharat"
});

const blueprint = readJsonSafe(path.join(ROOT_DIR, "firebase-blueprint.json"), {});

function getApkStats() {
  try {
    const stat = fs.statSync(APK_PATH);
    return { available: stat.isFile(), sizeBytes: stat.size };
  } catch {
    return { available: false, sizeBytes: 0 };
  }
}

const server = http.createServer((req, res) => {
  const url = new URL(req.url || "/", `http://127.0.0.1:${PORT}`);

  if (url.pathname === "/health") {
    const apk = getApkStats();
    res.writeHead(200, { "Content-Type": "application/json; charset=utf-8" });
    res.end(
      JSON.stringify({
        status: "ok",
        app: metadata.name || "VyapaarVoice",
        platform: "Android (Kotlin + Jetpack Compose)",
        backend: "Firebase Authentication + Cloud Firestore",
        port: PORT,
        apkReady: apk.available,
        apkSizeBytes: apk.sizeBytes
      })
    );
    return;
  }

  if (url.pathname === "/api/architecture") {
    res.writeHead(200, { "Content-Type": "application/json; charset=utf-8" });
    res.end(
      JSON.stringify({
        name: metadata.name,
        description: metadata.description,
        frontend: "Android Native (Kotlin, Jetpack Compose, Material Design 3)",
        backend: "Firebase Authentication (Google Credential Manager) & Cloud Firestore",
        voiceLanguages: ["en-IN", "hi-IN", "kn-IN"],
        firestoreEntities: Object.keys(blueprint.entities || {}),
        apk: getApkStats()
      })
    );
    return;
  }

  if (url.pathname === "/download/vyapaarvoice.apk") {
    const apk = getApkStats();
    if (!apk.available) {
      res.writeHead(404, { "Content-Type": "application/json; charset=utf-8" });
      res.end(JSON.stringify({ error: "APK artifact not found in container." }));
      return;
    }
    res.writeHead(200, {
      "Content-Type": "application/vnd.android.package-archive",
      "Content-Disposition": 'attachment; filename="VyapaarVoice-debug.apk"',
      "Content-Length": apk.sizeBytes
    });
    fs.createReadStream(APK_PATH).pipe(res);
    return;
  }

  const apk = getApkStats();
  const sizeMb = apk.available ? (apk.sizeBytes / (1024 * 1024)).toFixed(2) : null;

  res.writeHead(200, { "Content-Type": "text/html; charset=utf-8" });
  res.end(`<!doctype html>
<html lang="en">
<head>
  <meta charset="utf-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1" />
  <title>VyapaarVoice – Build for Bharat Submission</title>
  <style>
    :root { color-scheme: dark; }
    body {
      margin: 0; font-family: system-ui, -apple-system, Segoe UI, Roboto, sans-serif;
      background: linear-gradient(180deg, #070A17 0%, #0E1229 55%, #121536 100%);
      color: #F4F7FF; min-height: 100vh; display: flex; justify-content: center; padding: 32px 16px;
    }
    .wrap { max-width: 820px; width: 100%; }
    .card {
      background: rgba(20, 26, 56, 0.92); border: 1px solid rgba(56, 239, 255, 0.25);
      border-radius: 18px; padding: 24px; margin-bottom: 18px; box-shadow: 0 12px 32px rgba(0,0,0,0.35);
    }
    .badge {
      display: inline-block; padding: 4px 12px; border-radius: 999px; font-size: 12px; font-weight: 600;
      background: rgba(45, 212, 191, 0.16); color: #5EEAD4; border: 1px solid rgba(94, 234, 212, 0.35);
    }
    h1 { margin: 10px 0 6px; font-size: 28px; }
    p { color: #B8C2E0; line-height: 1.55; }
    .grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(220px, 1fr)); gap: 12px; margin-top: 14px; }
    .tile { background: #182046; border: 1px solid #2A346B; border-radius: 12px; padding: 14px; }
    .tile h3 { margin: 0 0 6px; font-size: 14px; color: #38EFFF; }
    .tile div { font-size: 14px; color: #E2E8F8; }
    .btn {
      display: inline-block; margin-top: 14px; padding: 12px 20px; border-radius: 12px; font-weight: 700;
      text-decoration: none; background: #38EFFF; color: #070A17;
    }
    .btn.disabled { background: #2A346B; color: #94A3B8; pointer-events: none; }
    code { background: #0B1024; padding: 2px 6px; border-radius: 6px; color: #5EEAD4; }
  </style>
</head>
<body>
  <main class="wrap">
    <section class="card">
      <span class="badge">Build for Bharat • Round 2 Ready</span>
      <h1>${metadata.name || "VyapaarVoice"}</h1>
      <p>${metadata.description || "Smart Business Assistant for Bharat (Kannada, Hindi & English)"}</p>
      <div class="grid">
        <div class="tile"><h3>Frontend Framework</h3><div>Android Native (Kotlin + Jetpack Compose + Material 3)</div></div>
        <div class="tile"><h3>Backend & Auth</h3><div>Firebase Auth (Google Sign-In) + Cloud Firestore</div></div>
        <div class="tile"><h3>Voice Languages</h3><div>English (<code>en-IN</code>), Hindi (<code>hi-IN</code>), Kannada (<code>kn-IN</code>)</div></div>
      </div>
      ${
        apk.available
          ? `<a class="btn" href="/download/vyapaarvoice.apk">Download Built Android APK (${sizeMb} MB)</a>`
          : `<span class="btn disabled">APK not built in local dev mode (run via Docker build)</span>`
      }
    </section>
    <section class="card">
      <h2 style="margin-top:0;font-size:18px;">Container Endpoints</h2>
      <p>Health check: <a href="/health" style="color:#38EFFF">/health</a> • Architecture JSON: <a href="/api/architecture" style="color:#38EFFF">/api/architecture</a></p>
    </section>
  </main>
</body>
</html>`);
});

server.listen(PORT, "0.0.0.0", () => {
  console.log(`VyapaarVoice container portal listening on http://0.0.0.0:${PORT}`);
});
