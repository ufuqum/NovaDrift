# Nova Drift v2.0

Modern, karanlık neon temalı, dikey (portrait) modda tek elle oynanabilen derin bir Android uzay aksiyon / refleks arcade oyunu. **Kotlin**, **Jetpack Compose Canvas** ve **gerçek zamanlı prosedürel ses/müzik motoru** ile geliştirilmiştir.

## v2.0 Yenilikler

- **Hangar & Kalıcı Yükseltmeler:** Her oyunda düşmanlardan düşen **Nova Kredilerini (◆)** topla (mıknatıs etkisiyle gemine çekilir) ve Hangar'da 6 kalıcı yükseltmeye harca:
  - **Plazma Gücü** (lazer hasarı ve kalınlığı)
  - **Atış Hızı** (daha seri otomatik atış)
  - **Gövde Zırhı** (başlangıç canı)
  - **Güdümlü Füze** (hedef takip eden eğrisel roketler)
  - **Orbital Drone** (yanda uçan ve ateş eden 1–2 destek drone)
  - **Kredi Mıknatısı** (kredileri çok daha uzaktan toplar)
- **3 Oynanabilir Gemi:** `NOVA-X` (dengeli avcı), `VALKYRIE` (hızlı çift plazma), `AEGIS` (kalkanlı ağır zırhlı kruvazör) — her biri kendine özgü neon siluete sahip.
- **3 Oyun Modu:**
  - **SEKTÖR:** 4 farklı görsel temalı sektör (*Neon Kuşağı*, *Plazma Fırtınası*, *Zümrüt Vakum*, *Olay Ufku*), Mini-Boss (3. dalga) ve çok fazlı Ana Boss (5. dalga).
  - **SONSUZ:** Sınırsız yükselen dalgalarla rekor avı.
  - **BOSS HÜCUMU:** Doğrudan dev boss savaşları ve yüksek kredi ödülü.
- **Yeni Düşmanlar & Tehlikeler:** `Chaser` (üzerine yönelen avcı), `Sniper` (uyarı çizgili lazer ışını!), `Splitter` (patlayınca 2 küçük düşmana bölünür), `Mini-Boss`, ve **Faz 2 Öfke** modlu çok fazlı `Boss`.
- **Slow-Mo Overdrive & EMP:** Sağ alttaki **EMP** düğmesi (veya çift dokunuş) tüm düşman mermilerini ve lazerleri siler; sol alttaki **SLOW (Overdrive)** düşman zamanını yavaşlatıp ateş hızını artırır.
- **Dinamik Synthwave Müzik & Güçlendirilmiş SFX:** `AudioTrack` ile gerçek zamanlı üretilen 124 BPM synthwave beat + arpej müziği (Boss ve Overdrive'da dinamik değişir). Menüden `MÜZİK`, `SFX` ve `TİTR` ayrı ayrı kapatılabilir.

## Derleme ve Test
```bash
gradle testDebugUnitTest assembleRelease
```
Küçültülmüş (R8) ve imzalı APK çıktısı: `releases/NovaDrift-v2.0.0.apk`
