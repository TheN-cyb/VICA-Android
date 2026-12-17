# VICA Android — Çevrimdışı Müzik Çalar ve YouTube MP3 İndirici

Android 8.0+ (API 26+) cihazlar için **yt-dlp + FFmpeg** tabanlı gerçek MP3 indirme destekli, 8D ses ve 10 bant ekolayzerli, pil ve internet dostu müzik çalar.

## Özellikler
- **Gerçek MP3 ve M4A İndirme (`yt-dlp` + `FFmpeg`):** Dahili YouTube / YouTube Music tarayıcısı, tek tuşla veya **Oto İndir** ile gerçek `.mp3` (128k / 192k / 320k) ya da `.m4a` ses indirme, kapak ve etiket gömme, uygulama içinden `yt-dlp` motorunu tek tuşla güncelleme.
- **Az İnternet Harcayan Tasarım:** Veri Tasarrufu / Dengeli / Yüksek kalite profilleri, Sadece Wi-Fi'de İndir koruması ve YouTube'da otomatik video oynatmayı engelleyen Veri Tasarrufu Modu.
- **Otomatik Yerel Müzik Tarama:** Cihazdaki tüm MP3, M4A, FLAC, WAV, OGG, Opus dosyalarını klasörleriyle birlikte otomatik tarar; ayrıca dosya seçici ve doğrudan ses linki / toplu indirme destekler.
- **Her Cihazda Çalışan Özel Ses Motoru (`Media3` DSP):**
  - 10 Bant Parametrik Ekolayzer + Ön Yükseltme + 14 hazır profil
  - 360° **8D Ses Efekti** (Yavaş / Normal / Hızlı)
  - Gerçek **Reverb** (Oda / Konser Salonu / Katedral / Stüdyo) + **Slowed+Reverb** ve **Nightcore**
  - Kulaklık Sol/Sağ Stereo Denge, A-B Bölüm Tekrarı, yumuşak kısmalı (Fade-Out) uyku zamanlayıcısı
- **Arka Plan & Kulaklık Desteği:** Ekran kapalıyken kesintisiz çalma, bildirim/kilit ekranı/Bluetooth kulaklık kontrolleri, kulaklık çıkınca otomatik duraklatma.
- **Senkron + Manuel Şarkı Sözleri:** `lrclib.net` otomatik söz indirme + uygulama içinden `.lrc` veya düz metin şarkı sözü ekleme.

## GitHub Actions ile `.apk` Derleme
1. Bu klasördeki dosyaları (`app`, `gradle`, `build.gradle.kts`, `settings.gradle.kts`, `gradle.properties`, `README.md`) yeni bir GitHub reposuna yükle.
2. GitHub'da **Add file → Create new file** diyerek `.github/workflows/build-apk.yml` dosyasını oluştur ve içeriğini yapıştır (veya PowerShell ile `git push` yap).
3. **Actions** sekmesinde **Build VICA Android APK** otomatik başlar (~2–4 dk sürer).
4. İşlem yeşil tik olunca alttaki **Artifacts → VICA-Android-APK** arşivini indir:
   - Modern telefonlar için **`app-arm64-v8a-release.apk`** dosyasını telefonuna atıp doğrudan kur.
   - Eski 32-bit telefonlar için **`app-universal-release.apk`** dosyasını kullan.
