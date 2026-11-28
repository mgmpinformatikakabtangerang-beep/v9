# EndangScannerOBDII (v1.4 / v5 - Refined)

Perbaikan peta in-app pada paket ZIP ini:
- Memuat skrip/CSS Leaflet secara dinamis dengan fallback grid peta & kontrol zoom (`+`, `-`, `GPS`) agar layar tidak kosong/putih meskipun CDN `unpkg.com` lambat atau diblokir.
- Memicu `mapsReloadNonce` saat tab **Google Maps** dipilih serta menyimpan `tag = reloadKey` pada `WebView` agar `loadDataWithBaseURL` berjalan konsisten.
