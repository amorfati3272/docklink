package com.example.core.webhub

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import java.io.ByteArrayOutputStream

/**
 * Modular container for DockLink Web Hub HTML/PWA assets, theme CSS injection,
 * and lazily cached PNG launcher icons. Kept free of Compose UI code.
 */
object WebHubTemplates {
    const val FILE_LIMIT = 4 * 1024 * 1024

    // Obsidian + Duckling default CSS variables before DockLinkTheme pushes live MaterialTheme tokens
    const val DEFAULT_THEME_CSS =
        "color-scheme:dark;" +
            "--bg:#111214;--surface:#18191d;--surface2:#202227;--border:#383b45;" +
            "--primary:#ffe46b;--on-primary:#1a1612;--selected:#352f1a;--on-selected:#fff5c2;" +
            "--secondary:#6ee0b8;--on-secondary:#1a1612;--tertiary:#f6ae65;--error:#f47b8a;" +
            "--text:#f7f6f2;--muted:#a5a7b0;"

    const val MANIFEST = """
      {"name":"DockLink Web Hub","short_name":"DockLink","start_url":"/","scope":"/",
       "display":"standalone","background_color":"#18191d","theme_color":"#18191d",
       "icons":[{"src":"/hub-192.png","sizes":"192x192","type":"image/png"},
                {"src":"/hub-512.png","sizes":"512x512","type":"image/png"}]}
    """

    // Never persist credentials, telemetry, files or screen frames in a service worker.
    const val WORKER = """
      self.addEventListener('fetch', event => {
        if (event.request.mode === 'navigate') {
          event.respondWith(fetch(event.request).catch(() => new Response(
            'DockLink is offline. Reconnect to the dock and reload.', {headers:{'Content-Type':'text/plain'}})));
        }
      });
    """

    private val icon192Bytes: ByteArray by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        renderHubIconPng(192)
    }

    private val icon512Bytes: ByteArray by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        renderHubIconPng(512)
    }

    fun getHubIconPng(size: Int): ByteArray = when (size) {
        192 -> icon192Bytes
        else -> icon512Bytes
    }

    private fun renderHubIconPng(size: Int): ByteArray {
        val icon = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        return try {
            val canvas = Canvas(icon)
            canvas.drawColor(0xff18191d.toInt())
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xffffe46b.toInt()
                textSize = size * 0.54f
                textAlign = Paint.Align.CENTER
                isFakeBoldText = true
            }
            canvas.drawText("DL", size / 2f, size / 2f - (paint.ascent() + paint.descent()) / 2f, paint)
            val out = ByteArrayOutputStream()
            icon.compress(Bitmap.CompressFormat.PNG, 100, out)
            out.toByteArray()
        } finally {
            icon.recycle()
        }
    }

    fun themedPage(watch: Boolean, themeCss: String): String {
        val template = if (watch) WATCH_WEB_HTML else WEB_HUB_HTML
        return template.replace("__DOCKLINK_THEME__", themeCss.ifBlank { DEFAULT_THEME_CSS })
    }

    // Strictly uses textContent / safe DOM creation (zero innerHTML) and in-memory PIN token auth
    val WEB_HUB_HTML = """
<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="utf-8"/>
<meta name="viewport" content="width=device-width,initial-scale=1"/>
<link rel="manifest" href="/manifest.webmanifest">
<title>DockLink // Web Hub &amp; Home PC</title>
<style id="dockTheme">:root{__DOCKLINK_THEME__}</style>
<style>
  *{box-sizing:border-box;font-family:system-ui,-apple-system,Segoe UI,Roboto,sans-serif}
  body{margin:0;background:radial-gradient(circle at top,var(--bg) 0%,var(--bg) 52%);color:var(--text);padding:16px;max-width:1180px;margin-inline:auto}
  header{position:sticky;top:8px;z-index:10;background:var(--surface);backdrop-filter:blur(10px);border:1px solid var(--border);border-radius:16px;padding:12px 16px;display:flex;justify-content:space-between;align-items:center;gap:12px;flex-wrap:wrap;margin-bottom:14px}
  .brand-wrap{display:flex;flex-direction:column;gap:2px}
  .brand{font-weight:800;font-size:1.05rem;letter-spacing:.08em;color:var(--primary)}
  .sub{font-size:.76rem;color:var(--muted)}
  .pills{display:flex;gap:8px;align-items:center;flex-wrap:wrap}
  .pill{font-size:.74rem;padding:5px 10px;border-radius:99px;background:var(--surface2);border:1px solid var(--border);color:var(--muted);font-weight:600}
  .pill.ok{color:var(--secondary);border-color:var(--secondary)}
  .pill.warn{color:var(--tertiary);border-color:var(--tertiary)}
  .tabs{display:flex;gap:6px;flex-wrap:wrap;margin-bottom:14px}
  .tab{background:var(--surface);border:1px solid var(--border);color:var(--muted);border-radius:99px;padding:8px 14px;font-size:.82rem;font-weight:600;cursor:pointer}
  .tab.active{background:var(--selected);border-color:var(--primary);color:var(--on-selected)}
  .grid{display:grid;grid-template-columns:repeat(auto-fit,minmax(min(100%,330px),1fr));gap:14px}
  .card{background:var(--surface);border:1px solid var(--border);border-radius:16px;padding:16px;box-shadow:0 8px 24px rgba(0,0,0,.25)}
  .card.wide{grid-column:1 / -1}
  h2{margin:0 0 10px;font-size:.78rem;text-transform:uppercase;letter-spacing:.09em;color:var(--muted);display:flex;justify-content:space-between;align-items:center;gap:8px}
  .stat-row{display:flex;justify-content:space-between;padding:7px 0;border-bottom:1px solid var(--border);font-size:.86rem;gap:8px}
  .mono{font-family:ui-monospace,SFMono-Regular,Menlo,monospace;color:var(--primary);text-align:right;overflow-wrap:anywhere}
  .kpi-grid{display:grid;grid-template-columns:repeat(auto-fit,minmax(120px,1fr));gap:8px;margin-top:8px}
  .kpi{background:var(--surface2);border:1px solid var(--border);border-radius:12px;padding:9px 10px}
  .kpi .k{font-size:.7rem;text-transform:uppercase;color:var(--muted);letter-spacing:.06em}
  .kpi .v{font-family:ui-monospace,monospace;font-size:.95rem;font-weight:700;margin-top:2px;color:var(--text)}
  .svc-grid{display:grid;grid-template-columns:repeat(auto-fill,minmax(155px,1fr));gap:8px;margin-top:10px}
  .svc{background:var(--surface2);border:1px solid var(--border);border-radius:12px;padding:10px;cursor:pointer;text-align:left;display:flex;flex-direction:column;gap:4px;min-height:auto}
  .svc:hover{border-color:var(--primary)}
  .svc-top{display:flex;justify-content:space-between;align-items:center;gap:6px;width:100%}
  .svc-name{font-size:.85rem;font-weight:700;color:var(--text)}
  .svc-sub{font-size:.74rem;color:var(--muted)}
  .dot{width:8px;height:8px;border-radius:50%;background:var(--muted);flex-shrink:0}
  .dot.live{background:var(--secondary)}
  .dot.local{background:var(--tertiary)}
  .peer-row{display:flex;justify-content:space-between;align-items:center;gap:8px;padding:8px 10px;background:var(--surface2);border:1px solid var(--border);border-radius:10px;margin-top:6px}
  .btn-row{display:flex;flex-wrap:wrap;gap:8px;margin-top:10px}
  button{background:var(--surface2);color:var(--text);border:1px solid var(--border);border-radius:11px;padding:9px 13px;font-weight:600;cursor:pointer;min-height:42px;font-size:.84rem}
  button:hover{border-color:var(--primary);color:var(--primary)}
  button:disabled{opacity:.45;cursor:not-allowed}
  button.primary{background:var(--primary);color:var(--on-primary);border-color:var(--primary)}
  button.good{background:var(--secondary);color:var(--on-secondary);border-color:var(--secondary)}
  button.warn{border-color:var(--tertiary);color:var(--tertiary)}
  button.active{border-color:var(--primary);background:var(--selected);color:var(--on-selected)}
  input{width:100%;padding:10px 12px;border-radius:11px;border:1px solid var(--border);background:var(--bg);color:var(--text);font-size:.9rem}
  .bar{width:100%;height:7px;border-radius:99px;background:var(--bg);border:1px solid var(--border);overflow:hidden;margin-top:6px}
  .bar-fill{height:100%;background:linear-gradient(90deg,var(--primary),var(--secondary));width:0%;transition:width .3s}
  #pad{width:100%;height:190px;border-radius:12px;background:radial-gradient(circle at center,var(--surface2),var(--bg));border:1px dashed var(--primary);display:flex;align-items:center;justify-content:center;color:var(--muted);touch-action:none;user-select:none;cursor:crosshair;text-align:center;padding:12px;font-size:.84rem}
  #logs,#shellOut{font-family:ui-monospace,monospace;font-size:.76rem;background:var(--bg);border:1px solid var(--border);border-radius:10px;padding:10px;height:140px;overflow:auto;white-space:pre-wrap;color:var(--text);margin-top:8px}
  .hidden{display:none!important}
  a.watch-link{color:var(--tertiary);font-size:.78rem;text-decoration:none;border:1px solid var(--tertiary);padding:5px 11px;border-radius:99px;font-weight:600}
  #hubMain{display:grid;grid-template-columns:158px minmax(0,1fr);gap:18px}
  .tabs{position:sticky;top:96px;align-self:start;flex-direction:column}
  .tab{text-align:left;border-radius:12px}
  #foldNav{display:none}
  @media(min-width:801px){
    #foldNav{display:block}
    #hubMain.folded{grid-template-columns:64px minmax(0,1fr)}
    #hubMain.folded .tab{font-size:0;text-align:center}
    #hubMain.folded .tab:after{content:attr(data-short);font-size:13px}
  }
  .grid{align-content:start;min-width:0;align-items:start}
  .card,.kpi,.svc{min-width:0;overflow-wrap:anywhere}
  h3{font-size:.95rem;margin:20px 0 10px}
  .btn-row{align-items:center}
  select{padding:11px;border-radius:10px;background:var(--surface2);border:1px solid var(--border);color:var(--text);max-width:100%}
  #prefs label{display:block;margin:12px 0}
  input[type=checkbox]{width:auto}
  #frame{width:100%;max-height:60vh;object-fit:contain;margin-top:12px;border-radius:10px;border:1px solid var(--border)}
  #notice{position:fixed;bottom:84px;left:50%;transform:translateX(-50%);z-index:30;background:var(--primary);color:var(--on-primary);border-radius:12px;padding:12px 18px}
  .compact .grid,.compact .kpi-grid{gap:7px}
  .compact .card{padding:10px}
  canvas{width:100%;height:46px;display:block}
  #profiles .svc{cursor:default}
  #profiles button{font-size:.77rem;padding:7px}
  :focus-visible{outline:2px solid var(--primary);outline-offset:2px}
  @media(max-width:800px){
    body{padding:10px 10px 96px}
    #hubMain{display:block}
    .tabs{position:fixed;inset:auto 0 0;display:grid;grid-template-columns:repeat(3,1fr);margin:0;padding:5px 6px calc(5px + env(safe-area-inset-bottom));background:var(--surface);border-top:1px solid var(--border);z-index:20;gap:3px}
    .tab{text-align:center;font-size:.76rem;padding:6px;min-height:40px}
    header{position:static}
    h2{flex-wrap:wrap}
    .grid{grid-template-columns:minmax(0,1fr)}
    .svc-grid{grid-template-columns:repeat(auto-fit,minmax(min(145px,100%),1fr))}
    body{padding-bottom:calc(106px + env(safe-area-inset-bottom))}
  }
</style>
<style id="localTheme"></style>
</head>
<body>
<header>
  <div class="brand-wrap">
    <div class="brand">DOCKLINK // WEB HUB</div>
    <div id="heroSub" class="sub">Unified Home PC, Remote Control &amp; Dock Telemetry</div>
  </div>
  <div class="pills"><button id="lock" class="hidden">Lock</button>
    <span id="pcPill" class="pill">Home PC: —</span>
    <span id="adbPill" class="pill">ADB: —</span>
    <a class="watch-link" href="/watch">Watch UI</a>
    <span id="connBadge" class="pill warn">Locked</span>
  </div>
</header>

<section id="authCard" class="card" style="max-width:420px;margin:40px auto">
  <h2>Unlock Web Hub</h2>
  <p style="color:var(--muted);font-size:.86rem;margin-top:0">Enter the 6-digit Access PIN shown in DockLink &rarr; Hub (Home PC &amp; Web).</p>
  <input id="pinInput" type="password" inputmode="numeric" placeholder="6-digit Access PIN"/>
  <div class="btn-row">
    <button class="primary" id="unlockBtn" style="width:100%">Unlock Hub</button>
  </div>
  <p id="authErr" style="color:var(--error);font-size:.85rem;margin-bottom:0"></p>
</section>

<main id="hubMain" class="hidden">
  <nav class="tabs" aria-label="Workspace">
      <button class="tab" data-view="Overview">Overview</button>
      <button class="tab" data-view="Remote">Remote</button>
      <button class="tab" data-view="Streaming">Streaming</button>
      <button class="tab" data-view="Servers">Servers</button>
      <button class="tab" data-view="Tools">Tools</button>
      <button class="tab" data-view="Settings">Settings</button>
      <button id="foldNav" aria-label="Toggle sidebar" aria-expanded="true">Collapse</button>
  </nav>
  <div id="notice" role="status" class="hidden"></div>
  <div class="grid">
    <section id="summary" class="card wide">
      <h2>Overview <span id="updated"></span></h2>
      <div id="metrics" class="kpi-grid"></div>
      <div id="trends" class="kpi-grid"></div>
      <h3>Quick actions</h3>
      <div class="btn-row"><button class="primary" data-go="Remote">Use trackpad</button><button data-go="Servers">Manage servers</button><button data-go="Streaming">Stream controls</button><button data-go="Tools">Transfer files</button></div>
      <h3>Favorites</h3><div id="favorites" class="svc-grid"></div>
    </section>
    <section id="profiles" class="card wide">
      <h2>My servers <span class="sub">Saved in this browser</span></h2>
      <div class="btn-row"><select id="server" aria-label="Selected server"></select><button id="addServer">Add server</button><button id="editServer">Edit</button><button id="removeServer">Remove</button></div>
      <div class="btn-row"><button class="primary" id="openServer">Open server</button><button id="checkServer">Check connection</button><span id="serverResult" role="status"></span></div>
      <p class="sub">Checks use this browser. A response shows reachability, not login or application health. Browser policies can block checks.</p>
      <div id="services" class="svc-grid"></div>
      <div class="btn-row"><select id="templates" aria-label="Service template"></select><button id="addService">Add service</button></div>
      <p class="sub">Device controls and telemetry below always refer to DockLink’s configured Home PC.</p>
    </section>
    <section id="keys" class="card"><h2>Navigation</h2>
      <div class="btn-row">
        <button data-key="4">Back</button>
        <button data-key="3">Home</button>
        <button data-key="187">Recents</button>
        <button data-key="26">Power</button>
      </div>
      <h2 style="margin-top:14px">Clipboard &amp; Text</h2>
      <div style="display:flex;gap:8px">
        <input id="textInput" type="text" placeholder="Type text or sync clipboard..."/>
        <button class="primary" id="sendTextBtn">Type</button>
      </div>
      <div class="btn-row">
        <button id="pullClipBtn" style="flex:1">Pull Phone Clipboard</button>
        <button id="pushClipBtn" style="flex:1">Push to Phone</button>
      </div>
      <p id="clipStatus" class="sub" style="margin:6px 0 0"></p>
      <div class="btn-row"><button id="fullscreen">Toggle fullscreen</button></div>
    </section>
    <section id="previewCard" class="card">
      <h2>DockLink window</h2><p class="sub">On Android, enable window sharing. Preview refreshes once per second while this tab is visible.</p>
      <button id="previewBtn" disabled>Waiting for Android</button>
      <img id="frame" class="hidden" alt="Shared DockLink window">
    </section>
    <section id="files" class="card wide">
      <h2>File transfer · 4 MiB maximum</h2>
      <p class="sub">Enable one upload or choose a file in DockLink on Android. The recipient decides where to save it.</p>
      <input type="file" id="filePick" aria-label="File to send">
      <div class="btn-row"><button id="sendFile" disabled>Waiting for Android</button><button id="download" disabled>No file shared</button></div>
      <p id="fileStatus" role="status"></p>
    </section>
    <section id="prefs" class="card wide">
      <h2>Preferences</h2>
      <label>Start page <select id="startPage"></select></label>
      <label>Appearance <select id="appearance"><option>DockLink</option><option>Light</option><option>Dark</option><option>AMOLED</option></select></label>
      <label><input type="checkbox" id="compact"> Compact spacing</label>
      <h3>Install DockLink</h3><button id="install" class="hidden">Install app</button><p id="installHelp" class="sub">Use your browser’s Install or Add to Home Screen menu over HTTPS or localhost. Live controls need a connection.</p>
    </section>
    <section id="cardHomePc" class="card wide">
      <h2>
        <span id="pcTitle">Home PC Command</span>
        <span id="pcHostText" class="mono">Not configured</span>
      </h2>
      <div class="btn-row" style="margin-top:0">
        <button id="pcRefreshBtn" class="primary">Refresh Home PC</button>
        <button id="pcWakeBtn" class="good">Wake PC (WoL)</button>
        <button id="pcOpenWebBtn">Open Home PC Web</button>
        <button id="pcCopyHostBtn">Copy PC Host</button>
      </div>
      <p id="pcStatusMsg" class="sub" style="margin:8px 0 0"></p>
      <div class="kpi-grid">
        <div class="kpi"><div class="k">Tailscale</div><div id="pcTsState" class="v">—</div></div>
        <div class="kpi"><div class="k">Uptime</div><div id="pcUptime" class="v">—</div></div>
        <div class="kpi"><div class="k">CPU</div><div id="pcCpu" class="v">—</div></div>
        <div class="kpi"><div class="k">GPU</div><div id="pcGpu" class="v">—</div></div>
        <div class="kpi"><div class="k">RAM</div><div id="pcRam" class="v">—</div></div>
        <div class="kpi"><div class="k">Net ↓ / ↑</div><div id="pcNet" class="v">—</div></div>
      </div>
      <div id="vramWrap" class="hidden" style="margin-top:10px">
        <div style="display:flex;justify-content:space-between;font-size:.76rem;color:var(--muted)">
          <span>GPU VRAM</span>
          <span id="pcVramText" class="mono"></span>
        </div>
        <div class="bar"><div id="pcVramFill" class="bar-fill"></div></div>
      </div>
      <div id="pcAppsRow" class="kpi-grid"></div>
      <div id="pcServicesGrid" class="svc-grid"></div>
      <div id="pcPeersBox" style="margin-top:10px"></div>
    </section>

    <section id="cardPad" class="card">
      <h2>Live Trackpad &amp; Media</h2>
      <div class="btn-row" style="margin-top:0;margin-bottom:10px">
        <button id="modeHidBtn" class="active" style="flex:1">BT HID Mouse</button>
        <button id="modeAdbBtn" style="flex:1">ADB Touch</button>
      </div>
      <div id="pad">Drag = Move • Tap = Left-Click • Scroll Wheel</div>
      <div class="btn-row">
        <button id="leftClickBtn" style="flex:1">Left Click</button>
        <button id="rightClickBtn" style="flex:1">Right Click</button>
      </div>
      <div class="btn-row">
        <button data-media="182" data-adb="88">Prev</button>
        <button data-media="205" data-adb="85" class="primary">Play/Pause</button>
        <button data-media="181" data-adb="87">Next</button>
        <button data-media="234" data-adb="25">Vol -</button>
        <button data-media="226" data-adb="164">Mute</button>
        <button data-media="233" data-adb="24">Vol +</button>
      </div>
    </section>

    <section id="cardStream" class="card">
      <h2>Stream, Modes &amp; Shortcuts</h2>
      <div class="btn-row" style="margin-top:0">
        <button id="toggleStreamBtn" class="good" style="flex:1">Start / Stop Stream</button>
        <button id="resetDisplayBtn" class="warn">Reset Display</button>
      </div>
      <div class="btn-row" id="modeBtnsRow">
        <button data-mode="virtual_display">Dock</button>
        <button data-mode="mirror">Mirror</button>
        <button data-mode="game_mode">Game</button>
        <button data-mode="mic_audio">Audio</button>
        <button data-mode="remote_cam">Camera</button>
        <button data-mode="moonlight">Moonlight</button>
        <button data-mode="rdp">RDP</button>
      </div>
      <h2 style="margin-top:14px">Launcher Shortcuts</h2>
      <div id="shortcutsRow" class="btn-row">
        <button data-shortcut="moonlight">Moonlight</button>
        <button data-shortcut="sunshine">Sunshine</button>
        <button data-shortcut="tailscale">Tailscale</button>
        <button data-shortcut="wake_pc" class="warn">Wake PC</button>
      </div>
    </section>

    <section id="cardMonitor" class="card">
      <h2>Live Dock &amp; Stream Monitor</h2>
      <div class="stat-row"><span>ADB Target</span><span id="mTarget" class="mono">-</span></div>
      <div class="stat-row"><span>Target Device</span><span id="mModel" class="mono">-</span></div>
      <div class="stat-row"><span>Active Mode</span><span id="mMode" class="mono">-</span></div>
      <div class="stat-row"><span>Transport</span><span id="mTransport" class="mono">-</span></div>
      <div class="stat-row"><span>FPS / Decode</span><span id="mPerf" class="mono">-</span></div>
      <div class="stat-row"><span>Dock Battery</span><span id="mDockBatt" class="mono">-</span></div>
      <div class="stat-row"><span>Dock Tailscale</span><span id="mTailscale" class="mono">-</span></div>
      <details><summary>Event log</summary><div id="logs">Waiting for events...</div></details>
    </section>

    <section id="cardShell" class="card">
      <h2>Remote ADB Shell</h2>
      <div style="display:flex;gap:8px">
        <input id="shellInput" type="text" placeholder="e.g. dumpsys battery or wm size"/>
        <button class="primary" id="runShellBtn">Run</button>
      </div>
      <div class="btn-row">
        <button data-shell="getprop ro.product.model">Model</button>
        <button data-shell="getprop ro.product.cpu.abi">CPU ABI</button>
        <button data-shell="wm size">Screen Size</button>
        <button data-shell="dumpsys battery | head -n 12">Battery</button>
      </div>
      <div id="shellOut">Ready for ADB shell command...</div>
    </section>
  </div>
</main>

<script>
(function(){
  let authToken = '';
  let sse = null;
  let padMode = 'hid';
  let currentPcUrl = '';
  let currentPcHost = '';
  const authCard = document.getElementById('authCard');
  const hubMain = document.getElementById('hubMain');
  const badge = document.getElementById('connBadge');
  const authErr = document.getElementById('authErr');

  const SERVICES = [
    { key: '8096', name: 'Jellyfin', sub: 'Media library', scheme: 'http', port: 8096 },
    { key: 'qbit', name: 'qBittorrent', sub: 'Downloads', scheme: 'http', port: 8080 },
    { key: '47990', name: 'Vibepollo', sub: 'Streaming host', scheme: 'https', port: 47990 },
    { key: '3000', name: 'Open WebUI', sub: 'Local AI', scheme: 'http', port: 3000 },
    { key: '9696', name: 'Prowlarr', sub: 'Indexers', scheme: 'http', port: 9696 },
    { key: '11434', name: 'Ollama API', sub: 'Models', scheme: 'http', port: 11434 },
    { key: '5252', name: 'Tailscale WebUI', sub: 'Device settings', scheme: 'http', port: 5252 },
    { key: 'torbox', name: 'TorBox', sub: 'Cloud downloads', fixed: 'https://torbox.app/dashboard' },
    { key: 'ts_admin', name: 'Tailscale Admin', sub: 'Machines', fixed: 'https://login.tailscale.com/admin/machines' },
    { key: 'stremio', name: 'Stremio Web', sub: 'Web player', fixed: 'https://web.stremio.com/' }
  ];

  async function api(path, body) {
    const res = await fetch(path, {
      method: body ? 'POST' : 'GET',
      headers: {
        'Authorization': 'Bearer ' + authToken,
        'Content-Type': 'application/json'
      },
      body: body ? JSON.stringify(body) : undefined
    });
    if (!res.ok) { if (path !== '/api/auth/session') tell('Request failed · HTTP '+res.status); throw new Error('HTTP ' + res.status); }
    return res.json();
  }

  function safeOpenUrl(u) {
    if (u && (u.startsWith('http://') || u.startsWith('https://'))) {
      window.open(u, '_blank', 'noopener');
    }
  }

  function fmtUptime(s) {
    if (s == null || !isFinite(s)) return '—';
    const d = Math.floor(s / 86400), h = Math.floor((s % 86400) / 3600), m = Math.floor((s % 3600) / 60);
    if (d > 0) return d + 'd ' + h + 'h';
    if (h > 0) return h + 'h ' + m + 'm';
    return m + 'm';
  }

  function renderHomePc(pc) {
    pc = pc || {};
    currentPcUrl = pc.configuredUrl || '';
    currentPcHost = pc.resolvedHost || pc.tailscaleIp || '';
    document.getElementById('pcTitle').textContent = pc.deviceName ? ('Home PC · ' + pc.deviceName) : 'Home PC Command';
    document.getElementById('pcHostText').textContent = currentPcHost || currentPcUrl || 'Set URL in DockLink Hub';
    document.getElementById('pcWakeBtn').disabled = !pc.macConfigured;
    document.getElementById('pcOpenWebBtn').disabled = !currentPcUrl;
    document.getElementById('pcCopyHostBtn').disabled = !(currentPcHost || currentPcUrl);
    document.getElementById('pcStatusMsg').textContent = pc.error || (pc.isRefreshing ? 'Refreshing Home PC telemetry...' : (currentPcUrl ? ('Linked: ' + currentPcUrl) : 'Configure Home PC URL in DockLink to mirror live PC stats & services here.'));

    const pcPill = document.getElementById('pcPill');
    if (!currentPcUrl && !currentPcHost) {
      pcPill.textContent = 'Home PC: Setup';
      pcPill.className = 'pill';
    } else if (pc.error) {
      pcPill.textContent = 'Home PC: Offline';
      pcPill.className = 'pill warn';
    } else {
      pcPill.textContent = 'Home PC: ' + (pc.deviceName || currentPcHost);
      pcPill.className = 'pill ok';
    }

    document.getElementById('pcTsState').textContent = pc.tailscaleState || '—';
    document.getElementById('pcUptime').textContent = fmtUptime(pc.uptimeSeconds);
    document.getElementById('pcCpu').textContent = pc.cpuPercent != null ? (Math.round(pc.cpuPercent) + '%') : '—';
    document.getElementById('pcGpu').textContent = pc.gpuPercent != null
      ? (Math.round(pc.gpuPercent) + '%' + (pc.gpuTempC != null ? (' · ' + Math.round(pc.gpuTempC) + '°C') : ''))
      : '—';
    document.getElementById('pcRam').textContent = pc.ramPercent != null
      ? (Math.round(pc.ramPercent) + '%' + (pc.ramUsedGiB != null ? (' (' + Number(pc.ramUsedGiB).toFixed(1) + 'G)') : ''))
      : '—';
    document.getElementById('pcNet').textContent = pc.rxMbps != null
      ? (Number(pc.rxMbps).toFixed(1) + ' / ' + Number(pc.txMbps || 0).toFixed(1) + 'M')
      : '—';

    const vramWrap = document.getElementById('vramWrap');
    if (pc.vramUsedMiB != null && pc.vramTotalMiB > 0) {
      vramWrap.classList.remove('hidden');
      const pct = Math.max(0, Math.min(100, (pc.vramUsedMiB / pc.vramTotalMiB) * 100));
      document.getElementById('pcVramText').textContent = (pc.vramUsedMiB / 1024).toFixed(1) + ' / ' + (pc.vramTotalMiB / 1024).toFixed(1) + ' GiB';
      document.getElementById('pcVramFill').style.width = pct.toFixed(0) + '%';
    } else {
      vramWrap.classList.add('hidden');
    }

    const appsRow = document.getElementById('pcAppsRow');
    appsRow.textContent = '';
    (pc.apps || []).forEach(a => {
      const box = document.createElement('div');
      box.className = 'kpi';
      const k = document.createElement('div');
      k.className = 'k';
      k.textContent = a.title;
      const v = document.createElement('div');
      v.className = 'v';
      v.textContent = a.headline;
      const sub = document.createElement('div');
      sub.className = 'sub';
      sub.textContent = a.detail;
      box.appendChild(k); box.appendChild(v); box.appendChild(sub);
      appsRow.appendChild(box);
    });

    const svcGrid = document.getElementById('pcServicesGrid');
    svcGrid.textContent = '';
    const ports = pc.ports || {};
    SERVICES.forEach(s => {
      const portNum = s.key === 'qbit' ? (pc.qbitPort || s.port) : s.port;
      const url = s.fixed || (currentPcHost && portNum ? (s.scheme + '://' + currentPcHost + ':' + portNum) : '');
      const st = portNum ? ports[String(portNum)] : null;
      const card = document.createElement('button');
      card.className = 'svc';
      card.disabled = !url;
      card.addEventListener('click', () => safeOpenUrl(url));
      const top = document.createElement('div');
      top.className = 'svc-top';
      const nm = document.createElement('span');
      nm.className = 'svc-name';
      nm.textContent = s.name;
      const dot = document.createElement('span');
      dot.className = 'dot' + (st === 'listening' ? ' live' : (st === 'loopback' ? ' local' : ''));
      top.appendChild(nm); top.appendChild(dot);
      const sb = document.createElement('div');
      sb.className = 'svc-sub';
      sb.textContent = st || (portNum ? (':' + portNum + ' · ' + s.sub) : s.sub);
      card.appendChild(top); card.appendChild(sb);
      svcGrid.appendChild(card);
    });

    const peersBox = document.getElementById('pcPeersBox');
    peersBox.textContent = '';
    (pc.peers || []).slice(0, 8).forEach(peer => {
      const row = document.createElement('div');
      row.className = 'peer-row';
      const left = document.createElement('div');
      const title = document.createElement('div');
      title.className = 'svc-name';
      title.textContent = peer.name + (peer.online === true ? ' · Online' : (peer.online === false ? ' · Offline' : ''));
      const meta = document.createElement('div');
      meta.className = 'svc-sub';
      meta.textContent = [peer.os, peer.ip, peer.path].filter(Boolean).join(' · ');
      left.appendChild(title); left.appendChild(meta);
      const pingBtn = document.createElement('button');
      pingBtn.textContent = 'Ping';
      pingBtn.disabled = !peer.ip;
      pingBtn.addEventListener('click', async () => {
        pingBtn.textContent = '...';
        try { await api('/api/home/ping', { ip: peer.ip, name: peer.name }); } catch (_) {}
        pingBtn.textContent = 'Ping';
      });
      row.appendChild(left); row.appendChild(pingBtn);
      peersBox.appendChild(row);
    });
  }

  function renderShortcuts(customShortcuts) {
    const row = document.getElementById('shortcutsRow');
    row.querySelectorAll('[data-custom-shortcut]').forEach(el => el.remove());
    (customShortcuts || []).forEach(sc => {
      const btn = document.createElement('button');
      btn.setAttribute('data-custom-shortcut', sc.slug);
      btn.textContent = sc.title;
      btn.addEventListener('click', () => api('/api/shortcut/launch', { id: sc.slug }));
      row.appendChild(btn);
    });
  }

  function renderStatus(d) {
    const theme = document.getElementById('dockTheme');
    if (d.themeCss && theme) {
      const rule = ':root{' + d.themeCss + '}';
      if (theme.textContent !== rule) theme.textContent = rule;
    }
    document.getElementById('mTarget').textContent = d.adb.state + ' (' + d.adb.endpoint + ')';
    document.getElementById('mModel').textContent = d.adb.model + ' • ' + d.adb.batteryPct + '%';
    document.getElementById('mMode').textContent = d.stream.modeTitle;
    document.getElementById('mTransport').textContent = d.stream.transport;
    document.getElementById('mPerf').textContent = d.stream.fps + ' fps / ' + d.stream.latencyMs + ' ms';
    document.getElementById('mDockBatt').textContent = d.dock.batteryPct + '% • ' + d.dock.tempC + '°C';
    document.getElementById('mTailscale').textContent = d.dock.tailscaleActive ? d.dock.tailscaleIp : 'Inactive';
    document.getElementById('toggleStreamBtn').textContent = d.stream.active ? 'Stop Stream' : 'Start Stream';
    document.getElementById('logs').textContent = (d.logs || []).join('\n');

    const adbPill = document.getElementById('adbPill');
    adbPill.textContent = 'ADB: ' + d.adb.state;
    adbPill.className = 'pill ' + (d.adb.state === 'CONNECTED' ? 'ok' : '');

    document.querySelectorAll('[data-mode]').forEach(btn => {
      btn.classList.toggle('active', btn.dataset.mode === d.stream.mode);
    });
    renderHomePc(d.homePc);
    updateDashboard(d);
    if (d.shortcuts) renderShortcuts(d.shortcuts);
  }

  async function unlockWithPin(pin) {
    authErr.textContent = '';
    authToken = (pin || '').trim();
    if (!authToken) return;
    try {
      await api('/api/auth/session', {});
      const status = await api('/api/status');
      renderStatus(status);
      authCard.classList.add('hidden');
      hubMain.classList.remove('hidden');
      el('lock').classList.remove('hidden');
      badge.textContent = 'Live';
      badge.className = 'pill ok';
      if (sse) sse.close();
      sse = new EventSource('/api/events');
      sse.onmessage = (e) => { try { renderStatus(JSON.parse(e.data)); } catch(_) {} };
      sse.onerror = () => { badge.textContent = 'Reconnecting...'; badge.className = 'pill warn'; };
    } catch (e) {
      authErr.textContent = (e && String(e.message).includes('429'))
        ? 'Too many failed PIN attempts. Wait 60 seconds and try again.'
        : 'Invalid Access PIN. Check DockLink on your phone.';
    }
  }

  const el = id => document.getElementById(id);
  const pages = {
    Overview:['summary'], Remote:['cardPad','keys'], Streaming:['cardStream','previewCard'],
    Servers:['profiles','cardHomePc'], Tools:['files','cardMonitor','cardShell'], Settings:['prefs']
  };
  const node = (tag, label, style) => {
    const n = document.createElement(tag);
    if (label != null) n.textContent = label;
    if (style) n.className = style;
    return n;
  };
  function button(label, click) {
    const b = node('button', label);
    b.onclick = click;
    return b;
  }
  let noticeTimer;
  function tell(msg) {
    el('notice').textContent = msg;
    el('notice').classList.remove('hidden');
    clearTimeout(noticeTimer);
    noticeTimer = setTimeout(() => el('notice').classList.add('hidden'),3200);
  }
  const storageKey = 'docklink.hub.v2';
  const prefs = {start:'Overview', appearance:'DockLink', compact:false, servers:[], index:0};
  try { Object.assign(prefs, JSON.parse(localStorage.getItem(storageKey) || '{}')); } catch (_) {}
  function savePrefs() {
    try { localStorage.setItem(storageKey, JSON.stringify(prefs)); }
    catch (_) { tell('Browser storage unavailable. Changes are temporary.'); }
  }
  let page, statusData, watching = false, pendingFrame = false, frameUrl;
  function navigate(view) {
    page = Object.prototype.hasOwnProperty.call(pages,view) ? view : 'Overview';
    if (page !== 'Streaming') stopPreview();
    document.querySelectorAll('.tab[data-view]').forEach(t => {
      t.classList.toggle('active', t.dataset.view === page);
      t.setAttribute('aria-pressed', String(t.dataset.view === page));
    });
    Object.values(pages).flat().forEach(id => el(id).classList.toggle('hidden',
      !pages[page].includes(id) || (id === 'cardShell' && !statusData?.shellAllowed)));
    window.scrollTo(0,0);
  }
  document.querySelectorAll('[data-view],[data-go]').forEach(b => b.onclick = () => navigate(b.dataset.view || b.dataset.go));
  document.querySelectorAll('.tab[data-view]').forEach(t => {
    t.dataset.short = t.dataset.view.slice(0,2);
    t.title = t.dataset.view;
    t.setAttribute('aria-label',t.dataset.view);
  });
  el('foldNav').onclick = () => {
    const folded = hubMain.classList.toggle('folded');
    el('foldNav').textContent = folded ? '»' : 'Collapse';
    el('foldNav').setAttribute('aria-expanded',String(!folded));
  };
  Object.keys(pages).forEach(p => el('startPage').add(new Option(p,p)));
  el('startPage').value = prefs.start;
  el('appearance').value = prefs.appearance;
  el('compact').checked = prefs.compact;
  function appearance() {
    const light = prefs.appearance === 'Light';
    const palette = light ?
      'color-scheme:light;--bg:#faf9f6;--surface:#fff;--surface2:#f2f1ec;--border:#cccac0;--text:#201f1b;--muted:#59574e;--primary:#735a00;--on-primary:white;--selected:#fff2b2;--on-selected:#362900;--secondary:#006849;--on-secondary:white;--tertiary:#924600;--error:#a32238' :
      'color-scheme:dark;--bg:#111214;--surface:#18191d;--surface2:#202227;--border:#383b45;--text:#f7f6f2;--muted:#a5a7b0;--primary:#ffe46b;--on-primary:#1a1612;--selected:#352f1a;--on-selected:#fff5c2;--secondary:#6ee0b8;--on-secondary:#1a1612;--tertiary:#f6ae65;--error:#f47b8a';
    el('localTheme').textContent = prefs.appearance === 'DockLink' ? '' : ':root{' + palette +
      (prefs.appearance === 'AMOLED' ? ';--bg:black;--surface:#070709;--surface2:#111215' : '') + '}';
    document.body.classList.toggle('compact', prefs.compact);
  }
  appearance();
  el('prefs').onchange = () => {
    prefs.start = el('startPage').value;
    prefs.appearance = el('appearance').value;
    prefs.compact = el('compact').checked;
    savePrefs(); appearance();
  };
  el('lock').onclick = () => {
    if (sse) sse.close();
    stopPreview(); authToken = ''; el('pinInput').value = '';
    hubMain.classList.add('hidden');
    el('lock').classList.add('hidden');
    authCard.classList.remove('hidden');
    location.replace('/');
  };
  el('fullscreen').onclick = async () => {
    try { if (document.fullscreenElement) await document.exitFullscreen(); else await document.documentElement.requestFullscreen(); }
    catch (_) { tell('Fullscreen unavailable in this browser'); }
  };
  let installPrompt;
  if (window.isSecureContext && 'serviceWorker' in navigator)
    navigator.serviceWorker.register('/hub-worker.js').catch(() => el('installHelp').textContent = 'Installation unavailable in this browser.');
  window.addEventListener('beforeinstallprompt', e => {
    e.preventDefault(); installPrompt = e; el('install').classList.remove('hidden');
  });
  el('install').onclick = async () => {
    if (installPrompt) await installPrompt.prompt();
    installPrompt = null; el('install').classList.add('hidden');
  };

  function validUrl(raw) {
    try {
      const u = new URL(raw);
      if (['http:','https:'].includes(u.protocol) && !u.username && !u.password) return u.href;
    } catch (_) {}
    return '';
  }
  function editEntry(old, base) {
    const name = prompt('Display name', old?.name || '')?.trim();
    if (!name) return null;
    const raw = prompt('HTTP or HTTPS address. Do not include secrets.', old?.url || base);
    if (raw == null) return null;
    const url = validUrl(raw);
    if (!url) { tell('Use a complete HTTP or HTTPS URL without credentials'); return null; }
    return {...old, name:name.slice(0,64), url};
  }
  async function probe(url, output) {
    const target = validUrl(url);
    if (!target) return;
    const ac = new AbortController();
    const timeout = setTimeout(() => ac.abort(), 5000);
    output.textContent = 'Checking…';
    try {
      const res = await fetch(target, {method:'HEAD', mode:'no-cors',credentials:'omit',
        cache:'no-store',redirect:'manual',referrerPolicy:'no-referrer',signal:ac.signal});
      output.textContent = res.status ? 'HTTP ' + res.status : 'Responded';
    } catch (_) { output.textContent = ac.signal.aborted ? 'Timed out' : 'Blocked or unreachable'; }
    finally { clearTimeout(timeout); }
  }
  const templates = [{name:'Custom URL'}, ...SERVICES,
    {name:'Home Assistant',port:8123},{name:'Immich',port:2283},{name:'Syncthing',port:8384},
    {name:'Portainer',port:9443,scheme:'https'},{name:'Proxmox',port:8006,scheme:'https'},
    {name:'Grafana',port:3000},{name:'Sunshine',port:47990,scheme:'https'}];
  templates.forEach((t,i) => el('templates').add(new Option(t.name,String(i))));
  const selected = () => prefs.servers[prefs.index];
  function changed() { savePrefs(); renderProfiles(); }
  el('server').onchange = e => { prefs.index = Number(e.target.value); changed(); };
  el('addServer').onclick = () => {
    const entry = editEntry(null, currentPcUrl || 'https://');
    if (!entry) return;
    prefs.index = prefs.servers.push({...entry, services:[]}) - 1; changed();
  };
  el('editServer').onclick = () => {
    const entry = editEntry(selected());
    if (entry) { prefs.servers[prefs.index] = entry; changed(); }
  };
  el('removeServer').onclick = () => {
    if (confirm('Remove this browser profile and its saved services?')) {
      prefs.servers.splice(prefs.index,1); prefs.index = 0; changed();
    }
  };
  el('checkServer').onclick = () => {
    const output = node('span','Checking…');
    el('serverResult').replaceChildren(output);
    probe(selected().url,output);
  };
  el('openServer').onclick = () => safeOpenUrl(validUrl(selected().url));
  el('addService').onclick = () => {
    const host = new URL(selected().url);
    const t = templates[Number(el('templates').value)];
    const url = t.fixed || (t.port ? (t.scheme || 'http') + '://' + host.hostname + ':' + t.port : host.href);
    const entry = editEntry({name:t.port || t.fixed ? t.name : '',url});
    if (entry) { selected().services.push(entry); changed(); }
  };
  function renderProfiles() {
    const profile = selected();
    el('server').replaceChildren();
    prefs.servers.forEach((p,i) => el('server').add(new Option(p.name,String(i))));
    el('server').value = String(prefs.index);
    ['server','editServer','removeServer','openServer','checkServer','templates','addService'].forEach(id => el(id).disabled = !profile);
    el('serverResult').style.overflowWrap = 'anywhere';
    el('serverResult').textContent = profile?.url || 'Add your first server to save service links.';
    el('services').replaceChildren();
    el('favorites').replaceChildren();
    prefs.servers.forEach(p => p.services.forEach((item,i) => {
      const open = () => safeOpenUrl(validUrl(item.url));
      if (item.favorite) el('favorites').append(button(p.name + ' · ' + item.name,open));
      if (p !== profile) return;
      const box = node('div',null,'svc');
      const result = node('span',item.url,'svc-sub');
      const row = node('div',null,'btn-row');
      row.append(button('Check',()=>probe(item.url,result)),
        button(item.favorite ? 'Unpin' : 'Pin',()=>{item.favorite = !item.favorite; changed();}),
        button('Edit',()=>{const edit = editEntry(item); if(edit){p.services[i]=edit;changed();}}),
        button('Remove',()=>{if(confirm('Remove '+item.name+'?')){p.services.splice(i,1);changed();}}));
      box.append(button(item.name,open),result,row);
      el('services').append(box);
    }));
    if (!el('favorites').childElementCount) el('favorites').append(node('span','Pin a service in Servers to show it here.','sub'));
  }
  renderProfiles();

  const historyData = new Map();
  let lastTick = 0;
  function updateDashboard(d) {
    statusData = d;
    el('cardShell').classList.toggle('hidden',page !== 'Tools' || !d.shellAllowed);
    el('sendFile').disabled = !d.uploadReady;
    el('sendFile').textContent = d.uploadReady ? 'Send to Android' : 'Waiting for Android';
    el('download').disabled = !d.downloadName;
    el('download').textContent = d.downloadName ? 'Save '+d.downloadName : 'No file shared';
    if (!d.previewReady) stopPreview();
    el('previewBtn').disabled = !d.previewReady;
    el('previewBtn').textContent = !d.previewReady ? 'Waiting for Android' : watching ? 'Hide preview' : 'Show preview';
    const now = Date.now();
    if (now - lastTick < 950) return;
    lastTick = now;
    el('updated').textContent = new Date().toLocaleTimeString();
    const pc = d.homePc || {};
    el('metrics').replaceChildren(); el('trends').replaceChildren();
    for (const [k,v] of [['Dock battery',d.dock.batteryPct+'%'],['Stream',d.stream.modeTitle],['Tailscale',d.dock.tailscaleActive ? d.dock.tailscaleIp : 'Inactive'],['Home PC',pc.deviceName || 'Not configured']]) {
      const box = node('div',null,'kpi');
      box.append(node('div',k,'k'),node('div',v,'v')); el('metrics').append(box);
    }
    for (const [k,rawV,unit] of [['CPU',pc.cpuPercent,'%'],['GPU',pc.gpuPercent,'%'],['RAM',pc.ramPercent,'%'],['Download',pc.rxMbps,' Mbps'],['Upload',pc.txMbps,' Mbps'],['Latency',d.stream.latencyMs,' ms']]) {
      const v = rawV == null ? NaN : Number(rawV);
      const values = historyData.get(k) || [];
      values.push(Number.isFinite(v) ? v : null);
      if (values.length > 60) values.shift();
      historyData.set(k,values);
      const box = node('div',null,'kpi');
      const graph = node('canvas'); graph.width = 240; graph.height = 92;
      box.append(node('div',k,'k'),node('div',Number.isFinite(v) ? Math.round(v*10)/10+unit : '—','v'),graph);
      el('trends').append(box);
      const ctx = graph.getContext('2d');
      const peak = unit === '%' ? 100 : Math.max(1,...values.filter(n => n != null));
      ctx.strokeStyle = getComputedStyle(document.documentElement).getPropertyValue('--primary').trim();
      ctx.lineWidth = 4; ctx.beginPath();
      values.forEach((n,i) => {
        if (n == null) return;
        const x = 238 - (values.length-1-i)*4, y = 88 - 82*n/peak;
        if (values[i-1] == null) ctx.moveTo(x-2,y);
        ctx.lineTo(x,y);
      });
      ctx.stroke();
    }
  }
  async function binary(path,opts={}) {
    const res = await fetch('/api/'+path,{...opts,cache:'no-store',redirect:'error',headers:{...opts.headers,Authorization:'Bearer '+authToken}});
    if (!res.ok) throw new Error('HTTP '+res.status);
    return res;
  }
  el('sendFile').onclick = async () => {
    const file = el('filePick').files[0];
    const label = el('fileStatus');
    if (!file || file.size <= 0 || file.size > 4194304) { label.textContent = 'Choose a non-empty file up to 4 MiB.'; return; }
    label.textContent = 'Sending…';
    try {
      await binary('files/upload',{method:'POST',body:file,headers:{'X-File-Name':encodeURIComponent(file.name)}});
      label.textContent = 'Delivered. Save the file on Android.'; el('filePick').value = '';
    } catch (e) { label.textContent = 'Transfer failed: '+e.message; }
  };
  el('download').onclick = async () => {
    try {
      const name = statusData.downloadName || 'download.bin';
      const url = URL.createObjectURL(await (await binary('files/download')).blob());
      const link = node('a'); link.href = url; link.download = name; link.click();
      setTimeout(()=>URL.revokeObjectURL(url),30000);
    } catch (e) { tell('Download failed: '+e.message); }
  };
  function stopPreview() {
    watching = false;
    if (frameUrl) URL.revokeObjectURL(frameUrl);
    frameUrl = null; el('frame').removeAttribute('src'); el('frame').classList.add('hidden');
    el('previewBtn').textContent = statusData?.previewReady ? 'Show preview' : 'Waiting for Android';
  }
  async function refreshFrame() {
    if (!watching || pendingFrame || document.hidden) return;
    pendingFrame = true;
    try {
      const blob = await (await binary('preview')).blob();
      if (!watching) return;
      if (frameUrl) URL.revokeObjectURL(frameUrl);
      frameUrl = URL.createObjectURL(blob);
      el('frame').src = frameUrl; el('frame').classList.remove('hidden');
    } catch (_) { stopPreview(); tell('Preview ended'); }
    finally { pendingFrame = false; }
  }
  el('previewBtn').onclick = () => {
    if (watching) return stopPreview();
    watching = true; el('previewBtn').textContent = 'Hide preview'; refreshFrame();
  };
  setInterval(refreshFrame,1000);
  document.addEventListener('visibilitychange',()=>{ if(document.hidden && watching) stopPreview(); });
  navigate(prefs.start);
  document.getElementById('unlockBtn').addEventListener('click', () => {
    unlockWithPin(document.getElementById('pinInput').value);
  });

  const urlPin = new URLSearchParams(window.location.search).get('pin');
  if (urlPin) {
    document.getElementById('pinInput').value = urlPin;
    try { window.history.replaceState(null, '', window.location.pathname); } catch (_) {}
    unlockWithPin(urlPin);
  }

  document.getElementById('pcRefreshBtn').addEventListener('click', async () => {
    document.getElementById('pcStatusMsg').textContent = 'Refreshing Home PC...';
    try { await api('/api/home/refresh', {}); } catch (_) {}
  });
  document.getElementById('pcWakeBtn').addEventListener('click', async () => {
    try {
      await api('/api/home/wake', {});
      document.getElementById('pcStatusMsg').textContent = 'Wake-on-LAN magic packet dispatched.';
    } catch (e) {
      document.getElementById('pcStatusMsg').textContent = 'WoL failed: ' + e.message;
    }
  });
  document.getElementById('pcOpenWebBtn').addEventListener('click', () => safeOpenUrl(currentPcUrl));
  document.getElementById('pcCopyHostBtn').addEventListener('click', async () => {
    const val = currentPcHost || currentPcUrl;
    if (val && navigator.clipboard) {
      try {
        await navigator.clipboard.writeText(val);
        document.getElementById('pcStatusMsg').textContent = 'Copied ' + val;
      } catch (_) {}
    }
  });

  document.getElementById('modeHidBtn').addEventListener('click', () => {
    padMode = 'hid';
    document.getElementById('modeHidBtn').classList.add('active');
    document.getElementById('modeAdbBtn').classList.remove('active');
  });
  document.getElementById('modeAdbBtn').addEventListener('click', () => {
    padMode = 'adb';
    document.getElementById('modeAdbBtn').classList.add('active');
    document.getElementById('modeHidBtn').classList.remove('active');
  });

  document.getElementById('leftClickBtn').addEventListener('click', () => api('/api/input/mouse', { dx: 0, dy: 0, wheel: 0, click: 1 }));
  document.getElementById('rightClickBtn').addEventListener('click', () => api('/api/input/mouse', { dx: 0, dy: 0, wheel: 0, click: 2 }));
  document.getElementById('toggleStreamBtn').addEventListener('click', () => api('/api/stream/toggle', {}));
  document.getElementById('resetDisplayBtn').addEventListener('click', () => api('/api/display/reset', {}));

  document.querySelectorAll('[data-key]').forEach(btn => {
    btn.addEventListener('click', () => api('/api/input/key', { keyCode: Number(btn.dataset.key) }));
  });
  document.querySelectorAll('[data-media]').forEach(btn => {
    btn.addEventListener('click', () => api('/api/input/media', { consumer: Number(btn.dataset.media), adbKey: Number(btn.dataset.adb) }));
  });
  document.querySelectorAll('[data-mode]').forEach(btn => {
    btn.addEventListener('click', () => api('/api/mode', { mode: btn.dataset.mode }));
  });
  document.querySelectorAll('[data-shortcut]').forEach(btn => {
    btn.addEventListener('click', () => api('/api/shortcut/launch', { id: btn.dataset.shortcut }));
  });
  document.getElementById('sendTextBtn').addEventListener('click', () => {
    const inp = document.getElementById('textInput');
    if (!inp.value.trim()) return;
    api('/api/input/text', { text: inp.value });
    inp.value = '';
  });
  document.getElementById('pullClipBtn').addEventListener('click', async () => {
    const status = document.getElementById('clipStatus');
    try {
      const res = await api('/api/clipboard');
      const txt = res.text || '';
      document.getElementById('textInput').value = txt;
      if (navigator.clipboard && txt) {
        try { await navigator.clipboard.writeText(txt); } catch (_) {}
      }
      status.textContent = txt ? ('Pulled ' + txt.length + ' chars from phone.') : 'Phone clipboard is empty.';
    } catch (e) {
      status.textContent = 'Clipboard pull failed: ' + e.message;
    }
  });
  document.getElementById('pushClipBtn').addEventListener('click', async () => {
    const status = document.getElementById('clipStatus');
    const inp = document.getElementById('textInput');
    let txt = inp.value;
    if (!txt && navigator.clipboard) {
      try { txt = await navigator.clipboard.readText(); inp.value = txt; } catch (_) {}
    }
    if (!txt) { status.textContent = 'Enter or paste text first.'; return; }
    try {
      await api('/api/clipboard', { text: txt });
      status.textContent = 'Sent ' + txt.length + ' chars to phone clipboard.';
    } catch (e) {
      status.textContent = 'Clipboard push failed: ' + e.message;
    }
  });

  async function runShell(cmd) {
    const outEl = document.getElementById('shellOut');
    outEl.textContent = '$ ' + cmd + '\nRunning...';
    try {
      const res = await api('/api/adb/shell', { command: cmd });
      outEl.textContent = '$ ' + cmd + '\n' + (res.output || '(no output)');
    } catch (e) {
      outEl.textContent = 'Error: ' + e.message;
    }
  }
  document.getElementById('runShellBtn').addEventListener('click', () => {
    const inp = document.getElementById('shellInput');
    if (!inp.value.trim()) return;
    runShell(inp.value.trim());
  });
  document.querySelectorAll('[data-shell]').forEach(btn => {
    btn.addEventListener('click', () => runShell(btn.dataset.shell));
  });

  const pad = document.getElementById('pad');
  let startPos = null, lastX = 0, lastY = 0, moved = 0, pendingDx = 0, pendingDy = 0, flushTimer = null;
  function norm(e) {
    const r = pad.getBoundingClientRect();
    return {
      x: Math.max(0, Math.min(1, (e.clientX - r.left) / r.width)),
      y: Math.max(0, Math.min(1, (e.clientY - r.top) / r.height))
    };
  }
  function flushMouse() {
    flushTimer = null;
    if (pendingDx === 0 && pendingDy === 0) return;
    const dx = Math.max(-127, Math.min(127, Math.round(pendingDx * 1.5)));
    const dy = Math.max(-127, Math.min(127, Math.round(pendingDy * 1.5)));
    pendingDx = 0; pendingDy = 0;
    if (dx !== 0 || dy !== 0) api('/api/input/mouse', { dx, dy, wheel: 0, click: 0 });
  }
  pad.addEventListener('pointerdown', (e) => {
    pad.setPointerCapture(e.pointerId);
    startPos = norm(e);
    lastX = e.clientX; lastY = e.clientY; moved = 0;
  });
  pad.addEventListener('pointermove', (e) => {
    if (!startPos || padMode !== 'hid') return;
    const dx = e.clientX - lastX, dy = e.clientY - lastY;
    lastX = e.clientX; lastY = e.clientY;
    moved += Math.hypot(dx, dy);
    pendingDx += dx; pendingDy += dy;
    if (!flushTimer) flushTimer = setTimeout(flushMouse, 24);
  });
  pad.addEventListener('pointerup', (e) => {
    if (!startPos) return;
    if (padMode === 'hid') {
      flushMouse();
      if (moved < 8) api('/api/input/mouse', { dx: 0, dy: 0, wheel: 0, click: e.button === 2 ? 2 : 1 });
    } else {
      const end = norm(e);
      if (Math.hypot(end.x - startPos.x, end.y - startPos.y) < 0.04) api('/api/input/tap', end);
      else api('/api/input/swipe', { x1: startPos.x, y1: startPos.y, x2: end.x, y2: end.y });
    }
    startPos = null;
  });
  pad.addEventListener('wheel', (e) => {
    e.preventDefault();
    const wheel = e.deltaY > 0 ? -2 : 2;
    api('/api/input/mouse', { dx: 0, dy: 0, wheel, click: 0 });
  }, { passive: false });
})();
</script>
</body>
</html>
""".trimIndent()

    // Ultra-compact themed Wear OS browser remote served at /watch (zero APK install needed)
    val WATCH_WEB_HTML = """
<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="utf-8"/>
<meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no"/>
<title>DockLink Watch</title>
<style id="dockTheme">:root{__DOCKLINK_THEME__}</style>
<style>
  *{box-sizing:border-box;font-family:system-ui,sans-serif}
  body{margin:0;background:var(--bg);color:var(--text);padding:10px;text-align:center}
  h3{margin:2px 0 8px;font-size:.82rem;color:var(--primary);letter-spacing:.08em}
  input{width:100%;padding:8px;border-radius:12px;border:1px solid var(--border);background:var(--surface2);color:var(--text);text-align:center;font-size:1rem}
  button{background:var(--surface2);color:var(--text);border:1px solid var(--border);border-radius:99px;padding:10px 8px;font-weight:700;font-size:.78rem;min-height:42px;width:100%}
  button.cy{background:var(--primary);color:var(--on-primary);border-color:var(--primary)}
  .row{display:grid;grid-template-columns:1fr 1fr;gap:6px;margin-top:6px}
  #wpad{width:100%;height:120px;border-radius:18px;background:var(--bg);border:1px solid var(--primary);display:flex;align-items:center;justify-content:center;color:var(--muted);font-size:.75rem;touch-action:none;user-select:none;margin-top:6px}
  .hidden{display:none}
</style>
</head>
<body>
<h3>DOCKLINK WATCH</h3>
<div id="wAuth">
  <input id="wPin" type="password" inputmode="numeric" placeholder="6-digit PIN"/>
  <div style="margin-top:8px"><button class="cy" id="wGo">Connect</button></div>
  <div id="wErr" style="color:var(--error);font-size:.74rem;margin-top:6px"></div>
</div>
<div id="wUi" class="hidden">
  <div id="wpad">Drag = Move • Tap = Click</div>
  <div class="row">
    <button id="wL">L Click</button>
    <button id="wR">R Click</button>
  </div>
  <div class="row">
    <button id="wPlay" class="cy">Play/Pause</button>
    <button id="wStream">Stream</button>
  </div>
  <div class="row">
    <button id="wVolDn">Vol -</button>
    <button id="wVolUp">Vol +</button>
  </div>
  <div class="row">
    <button id="wBack">Back</button>
    <button id="wHome">Home</button>
  </div>
</div>
<script>
(function(){
  let tok = '';
  async function call(p, b) {
    const r = await fetch(p, {
      method: b ? 'POST' : 'GET',
      headers: { 'Authorization': 'Bearer ' + tok, 'Content-Type': 'application/json' },
      body: b ? JSON.stringify(b) : undefined
    });
    if (!r.ok) throw new Error('HTTP ' + r.status);
    return r.json();
  }
  async function unlockWatch(pin) {
    tok = (pin || '').trim();
    if (!tok) return;
    try {
      await call('/api/status');
      document.getElementById('wAuth').classList.add('hidden');
      document.getElementById('wUi').classList.remove('hidden');
    } catch (_) {
      document.getElementById('wErr').textContent = 'Wrong PIN';
    }
  }
  document.getElementById('wGo').onclick = () => unlockWatch(document.getElementById('wPin').value);
  const watchPin = new URLSearchParams(window.location.search).get('pin');
  if (watchPin) {
    document.getElementById('wPin').value = watchPin;
    try { window.history.replaceState(null, '', window.location.pathname); } catch (_) {}
    unlockWatch(watchPin);
  }
  document.getElementById('wL').onclick = () => call('/api/input/mouse', { dx:0, dy:0, wheel:0, click:1 });
  document.getElementById('wR').onclick = () => call('/api/input/mouse', { dx:0, dy:0, wheel:0, click:2 });
  document.getElementById('wPlay').onclick = () => call('/api/input/media', { consumer:205, adbKey:85 });
  document.getElementById('wStream').onclick = () => call('/api/stream/toggle', {});
  document.getElementById('wVolDn').onclick = () => call('/api/input/media', { consumer:234, adbKey:25 });
  document.getElementById('wVolUp').onclick = () => call('/api/input/media', { consumer:233, adbKey:24 });
  document.getElementById('wBack').onclick = () => call('/api/input/key', { keyCode:4 });
  document.getElementById('wHome').onclick = () => call('/api/input/key', { keyCode:3 });

  const p = document.getElementById('wpad');
  let down = false, lx = 0, ly = 0, mv = 0, pdx = 0, pdy = 0, tm = null;
  function fl() {
    tm = null;
    const dx = Math.max(-127, Math.min(127, Math.round(pdx * 1.8)));
    const dy = Math.max(-127, Math.min(127, Math.round(pdy * 1.8)));
    pdx = 0; pdy = 0;
    if (dx || dy) call('/api/input/mouse', { dx, dy, wheel:0, click:0 });
  }
  p.addEventListener('pointerdown', (e) => { p.setPointerCapture(e.pointerId); down = true; lx = e.clientX; ly = e.clientY; mv = 0; });
  p.addEventListener('pointermove', (e) => {
    if (!down) return;
    const dx = e.clientX - lx, dy = e.clientY - ly;
    lx = e.clientX; ly = e.clientY; mv += Math.hypot(dx, dy);
    pdx += dx; pdy += dy;
    if (!tm) tm = setTimeout(fl, 28);
  });
  p.addEventListener('pointerup', () => {
    if (!down) return;
    down = false; fl();
    if (mv < 10) call('/api/input/mouse', { dx:0, dy:0, wheel:0, click:1 });
  });
})();
</script>
</body>
</html>
""".trimIndent()
}
