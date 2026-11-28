package com.endang.scannerobdii.media

import android.content.Context
import android.content.Intent
import android.media.MediaPlayer
import android.net.Uri
import java.net.URLEncoder

class MultimediaController(private val context: Context) {
    private var mediaPlayer: MediaPlayer? = null
    var currentTrackUri: String? = null
        private set
    var currentTrackTitle: String = "Belum ada lagu dipilih"
        private set
    var isPlaying: Boolean = false
        private set

    fun playAudioUri(uriString: String, title: String): Boolean {
        return try {
            stopAudio()
            val mp = MediaPlayer().apply {
                setDataSource(context, Uri.parse(uriString))
                prepare()
                start()
                setOnCompletionListener {
                    this@MultimediaController.isPlaying = false
                }
            }
            mediaPlayer = mp
            currentTrackUri = uriString
            currentTrackTitle = title
            isPlaying = true
            true
        } catch (_: Exception) {
            isPlaying = false
            false
        }
    }

    fun togglePlayPause(): Boolean {
        val mp = mediaPlayer ?: return false
        return try {
            if (mp.isPlaying) {
                mp.pause()
                isPlaying = false
            } else {
                mp.start()
                isPlaying = true
            }
            isPlaying
        } catch (_: Exception) {
            false
        }
    }

    fun stopAudio() {
        try {
            mediaPlayer?.stop()
        } catch (_: Exception) {}
        try {
            mediaPlayer?.release()
        } catch (_: Exception) {}
        mediaPlayer = null
        isPlaying = false
    }

    fun buildYouTubeUrl(queryOrInput: String): String {
        val trimmed = queryOrInput.trim()
        if (trimmed.isEmpty()) return "https://m.youtube.com"
        if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            return trimmed
        }
        val encoded = URLEncoder.encode(trimmed, "UTF-8")
        return "https://m.youtube.com/results?search_query=$encoded"
    }

    fun buildGoogleMapsUrl(destinationOrQuery: String): String {
        val trimmed = destinationOrQuery.trim()
        if (trimmed.isEmpty()) {
            return "https://www.openstreetmap.org/?mlat=-6.1783&mlon=106.6319#map=14/-6.1783/106.6319"
        }
        val encoded = URLEncoder.encode(trimmed, "UTF-8")
        return "https://www.openstreetmap.org/search?query=$encoded"
    }

    fun buildEmbeddedMapHtml(destinationOrQuery: String, reloadNonce: Int): String {
        val safeQuery = destinationOrQuery.trim().ifEmpty { "Tangerang" }
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("'", "\\'")
            .replace("<", "&lt;")

        return """
<!DOCTYPE html>
<html>
<head>
<meta charset="utf-8" />
<meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
<style>
* { box-sizing: border-box; margin: 0; padding: 0; }
html, body {
  width: 100%;
  height: 100%;
  background: #132232;
  color: #ffffff;
  font-family: sans-serif;
  overflow: hidden;
  touch-action: none;
}
#mapCanvas {
  position: absolute;
  top: 0; left: 0;
  width: 100%;
  height: 100%;
  display: block;
  background: #16283b;
}
#topBanner {
  position: absolute;
  top: 8px;
  left: 8px;
  right: 8px;
  background: rgba(9, 18, 29, 0.92);
  border: 1px solid #00e5ff;
  border-radius: 8px;
  padding: 6px 10px;
  font-size: 12px;
  color: #e0f7fa;
  z-index: 10;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
#hudBottom {
  position: absolute;
  left: 8px;
  bottom: 8px;
  background: rgba(9, 18, 29, 0.92);
  border: 1px solid rgba(118, 255, 3, 0.65);
  border-radius: 7px;
  padding: 5px 9px;
  font-size: 11px;
  color: #76ff03;
  z-index: 10;
}
#zoomControls {
  position: absolute;
  right: 8px;
  bottom: 8px;
  display: flex;
  gap: 6px;
  z-index: 10;
}
.mbtn {
  background: #0e2438;
  color: #00e5ff;
  border: 1px solid #00e5ff;
  border-radius: 7px;
  padding: 6px 12px;
  font-size: 14px;
  font-weight: bold;
}
</style>
</head>
<body data-nonce="$reloadNonce">
<canvas id="mapCanvas"></canvas>
<div id="topBanner">Peta In-App: $safeQuery</div>
<div id="hudBottom">Koordinat: -6.1783, 106.6319 | Zoom 14x</div>
<div id="zoomControls">
  <button class="mbtn" id="btnZoomIn">+</button>
  <button class="mbtn" id="btnZoomOut">-</button>
  <button class="mbtn" id="btnCenter">Pusat</button>
</div>
<script>
(function() {
  var canvas = document.getElementById("mapCanvas");
  var ctx = canvas.getContext("2d");
  var banner = document.getElementById("topBanner");
  var hud = document.getElementById("hudBottom");

  var queryLabel = "$safeQuery";
  var lat = -6.1783;
  var lon = 106.6319;
  var zoomLevel = 14;
  var panX = 0;
  var panY = 0;
  var dragging = false;
  var startX = 0;
  var startY = 0;

  var pois = [
    { name: "SPBU Pertamina", type: "SPBU", dx: -110, dy: -65, color: "#ff5252" },
    { name: "Rest Area KM", type: "REST", dx: 125, dy: -50, color: "#ffab40" },
    { name: "Gerbang Tol", type: "TOL", dx: 95, dy: 78, color: "#00e5ff" },
    { name: "Pusat Kota", type: "KOTA", dx: -90, dy: 72, color: "#76ff03" }
  ];

  function sizeCanvas() {
    var parentW = (canvas.parentElement && canvas.parentElement.clientWidth) || window.innerWidth || 480;
    var parentH = (canvas.parentElement && canvas.parentElement.clientHeight) || window.innerHeight || 320;
    canvas.width = Math.max(240, parentW);
    canvas.height = Math.max(180, parentH);
    drawMap();
  }

  function drawMap() {
    var w = canvas.width;
    var h = canvas.height;
    var scale = zoomLevel / 14.0;
    var cx = (w / 2) + panX;
    var cy = (h / 2) + panY;

    // 1. Dasar peta & zona blok kota/alam
    ctx.fillStyle = "#15273a";
    ctx.fillRect(0, 0, w, h);

    var blockSize = Math.max(32, Math.round(68 * scale));
    ctx.fillStyle = "#1b324a";
    var offsetX = ((cx % blockSize) + blockSize) % blockSize;
    var offsetY = ((cy % blockSize) + blockSize) % blockSize;
    for (var bx = offsetX - blockSize; bx < w + blockSize; bx += blockSize * 2) {
      for (var by = offsetY - blockSize; by < h + blockSize; by += blockSize * 2) {
        ctx.fillRect(bx, by, blockSize - 8, blockSize - 8);
      }
    }

    // 2. Grid koordinat peta
    ctx.strokeStyle = "rgba(0, 229, 255, 0.14)";
    ctx.lineWidth = 1;
    var gridStep = Math.max(24, Math.round(44 * scale));
    var gxStart = ((cx % gridStep) + gridStep) % gridStep;
    var gyStart = ((cy % gridStep) + gridStep) % gridStep;
    for (var gx = gxStart; gx < w; gx += gridStep) {
      ctx.beginPath(); ctx.moveTo(gx, 0); ctx.lineTo(gx, h); ctx.stroke();
    }
    for (var gy = gyStart; gy < h; gy += gridStep) {
      ctx.beginPath(); ctx.moveTo(0, gy); ctx.lineTo(w, gy); ctx.stroke();
    }

    // 3. Jalan arteri & jalur rute utama
    ctx.strokeStyle = "#2d4c6b";
    ctx.lineWidth = Math.max(4, Math.round(8 * scale));
    ctx.beginPath();
    ctx.moveTo(0, cy - 35 * scale);
    ctx.lineTo(w, cy + 25 * scale);
    ctx.moveTo(cx - 50 * scale, 0);
    ctx.lineTo(cx + 60 * scale, h);
    ctx.stroke();

    // Jalur rute aktif menuju lokasi tujuan
    ctx.strokeStyle = "#00e5ff";
    ctx.lineWidth = Math.max(3, Math.round(5 * scale));
    ctx.beginPath();
    ctx.moveTo(cx - 140 * scale, cy + 95 * scale);
    ctx.lineTo(cx - 45 * scale, cy + 15 * scale);
    ctx.lineTo(cx + 35 * scale, cy - 25 * scale);
    ctx.lineTo(cx, cy);
    ctx.stroke();

    // 4. Titik POI sekitar lokasi
    ctx.font = "bold " + Math.max(10, Math.round(11 * scale)) + "px sans-serif";
    for (var i = 0; i < pois.length; i++) {
      var p = pois[i];
      var px = cx + p.dx * scale;
      var py = cy + p.dy * scale;
      ctx.fillStyle = p.color;
      ctx.beginPath();
      ctx.arc(px, py, Math.max(5, Math.round(6 * scale)), 0, Math.PI * 2);
      ctx.fill();
      ctx.fillStyle = "#e0f7fa";
      ctx.fillText(p.name, px + 9, py + 4);
    }

    // 5. Penanda utama lokasi/tujuan
    ctx.fillStyle = "rgba(118, 255, 3, 0.22)";
    ctx.beginPath();
    ctx.arc(cx, cy, Math.max(16, Math.round(22 * scale)), 0, Math.PI * 2);
    ctx.fill();

    ctx.fillStyle = "#ff3d00";
    ctx.beginPath();
    ctx.arc(cx, cy, Math.max(7, Math.round(9 * scale)), 0, Math.PI * 2);
    ctx.fill();
    ctx.strokeStyle = "#ffffff";
    ctx.lineWidth = 2.5;
    ctx.stroke();

    ctx.fillStyle = "#ffffff";
    ctx.font = "bold 13px sans-serif";
    ctx.fillText(queryLabel, cx + 14, cy - 10);

    var curLat = lat - panY * 0.00012 / scale;
    var curLon = lon + panX * 0.00012 / scale;
    hud.innerText = "Lokasi: " + curLat.toFixed(4) + ", " + curLon.toFixed(4) + " | Zoom " + zoomLevel + "x";
  }

  canvas.addEventListener("touchstart", function(e) {
    if (e.touches && e.touches.length > 0) {
      dragging = true;
      startX = e.touches[0].clientX;
      startY = e.touches[0].clientY;
    }
  }, { passive: true });

  canvas.addEventListener("touchmove", function(e) {
    if (!dragging || !e.touches || e.touches.length === 0) return;
    var dx = e.touches[0].clientX - startX;
    var dy = e.touches[0].clientY - startY;
    startX = e.touches[0].clientX;
    startY = e.touches[0].clientY;
    panX += dx;
    panY += dy;
    drawMap();
  }, { passive: true });

  canvas.addEventListener("touchend", function() { dragging = false; });

  canvas.addEventListener("mousedown", function(e) {
    dragging = true;
    startX = e.clientX;
    startY = e.clientY;
  });
  window.addEventListener("mousemove", function(e) {
    if (!dragging) return;
    var dx = e.clientX - startX;
    var dy = e.clientY - startY;
    startX = e.clientX;
    startY = e.clientY;
    panX += dx;
    panY += dy;
    drawMap();
  });
  window.addEventListener("mouseup", function() { dragging = false; });

  document.getElementById("btnZoomIn").onclick = function() {
    zoomLevel = Math.min(20, zoomLevel + 1);
    drawMap();
  };
  document.getElementById("btnZoomOut").onclick = function() {
    zoomLevel = Math.max(8, zoomLevel - 1);
    drawMap();
  };
  document.getElementById("btnCenter").onclick = function() {
    panX = 0;
    panY = 0;
    drawMap();
  };

  // Coba sinkronisasi koordinat lokasi tujuan jika internet tersedia
  if (queryLabel && queryLabel.length > 0) {
    fetch("https://nominatim.openstreetmap.org/search?format=json&limit=1&q=" + encodeURIComponent(queryLabel))
      .then(function(r) { return r.json(); })
      .then(function(arr) {
        if (arr && arr.length > 0) {
          lat = parseFloat(arr[0].lat);
          lon = parseFloat(arr[0].lon);
          panX = 0;
          panY = 0;
          banner.innerText = "Peta In-App: " + arr[0].display_name;
          drawMap();
        }
      })
      .catch(function() {});
  }

  window.addEventListener("resize", sizeCanvas);
  sizeCanvas();
  setTimeout(sizeCanvas, 200);
})();
</script>
</body>
</html>
""".trimIndent()
    }

    fun handleSpecialScheme(rawUrl: String): Boolean {
        val lower = rawUrl.lowercase()
        if (lower.startsWith("http://") || lower.startsWith("https://")) {
            return false
        }
        return try {
            if (lower.startsWith("intent://")) {
                val parsed = Intent.parseUri(rawUrl, Intent.URI_INTENT_SCHEME)
                val fallbackUrl = parsed.getStringExtra("browser_fallback_url")
                if (!fallbackUrl.isNullOrBlank()) {
                    val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse(fallbackUrl)).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(webIntent)
                    return true
                }
                parsed.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(parsed)
                true
            } else {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(rawUrl)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                true
            }
        } catch (_: Exception) {
            true
        }
    }

    fun launchExternalMapsNavigation(destinationOrQuery: String): String {
        val trimmed = destinationOrQuery.trim()
        val navUri = if (trimmed.isEmpty()) {
            Uri.parse("https://maps.google.com/?q=Indonesia")
        } else {
            Uri.parse("google.navigation:q=${Uri.encode(trimmed)}")
        }
        val primaryIntent = Intent(Intent.ACTION_VIEW, navUri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(primaryIntent)
            "Membuka aplikasi navigasi untuk: ${if (trimmed.isEmpty()) "Peta" else trimmed}"
        } catch (_: Exception) {
            try {
                val fallbackIntent = Intent(Intent.ACTION_VIEW, Uri.parse(buildGoogleMapsUrl(trimmed))).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(fallbackIntent)
                "Membuka peta di browser untuk: ${if (trimmed.isEmpty()) "Peta" else trimmed}"
            } catch (_: Exception) {
                "Gagal membuka aplikasi peta eksternal. Gunakan peta bawaan di bawah."
            }
        }
    }
}
