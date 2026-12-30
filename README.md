# Nova Drift v3.1

Modern, karanlık neon temalı, dikey (portrait) modda tek elle oynanabilen derin bir Android uzay aksiyon / refleks arcade oyunu. **Kotlin**, **Jetpack Compose Canvas** ve **gerçek zamanlı prosedürel ses/müzik motoru** ile geliştirilmiştir.

## v3.1 Yenilikler — "CEPHANELİK PROTOKOLÜ"

- **Kalıcı Ana Silahlar (SİLAH CEPHANELİĞİ):** Hangar'da krediyle açılan ve **her koşuda seninle kalan** 3 ana silah (koşu içi TRIPLE/RAPID güçlendirmelerinden farklı olarak kalıcı):
  - **PLAZMA** — dengeli ikiz atış (ücretsiz).
  - **DAĞILIM TOPU (◆ 240)** — geniş açılı 5'li saçma; sürülere karşı güçlü, mermi başına hasar düşük.
  - **RAYLI TOP (◆ 520)** — yavaş ama ağır, **düşmanları delip geçen** tek atış; PLAZMA GÜCÜ seviyesiyle delme sayısı artar.
- **ZAMANA KARŞI modu:** 150 saniyede en yüksek skoru yap; kalan süre HUD'da sayar, son 20 saniyede kırmızıya döner.
- **5 Gemi Filosu:** Yeni **PHANTOM** (◆ 950) — cam topu avcı: 2 can, +%55 hasar, +%30 atış hızı; mor hayalet görünümü ve **SERAPH** (◆ 1.200) — ışık hızındaki kanatlı altın gövde. Filo seçimi artık iki satırlık ızgarada.
- **7 Gemi Filosu:** Yeni **VIPER** (◆ 480) — yılan hızında mermi yağmuru (yavaş vuruş, seri atış) ve **TITAN** (◆ 1.600) — ağır topçu dretnotu: kalın ikiz ağır toplar, yüksek PLAZMA GÜCÜ ile üçüncü namlu.
- **11 Sistem Yükseltmesi:** Yeni **KRİTİK SİSTEM** (%20'ye kadar çift hasar şansı), **REJENERASYON** (kayıp canı zamanla geri kazan), **EMP REAKTÖRÜ** (EMP hasarını büyüt), **KREDİ USTASI** (kredi kazancını %75'e kadar artır).
- **Yeni Düşmanlar:**
  - **WEAVER (Dokumacı):** Geniş sinüs dalgalı hızlı dart; hedefe 3'lü yelpaze ateş açar (dalga 4+).
  - **BOMBER (Bombardıman):** Geniş, yavaş gövdeli bomba taşıyıcı; hedefi takip eden yüksek mermi yağdırır (dalga 4+).
  - **MINELAYER (Mayıncı):** Yavaş taşıyıcı gemi, şeride yakınlık tetiklemeli **MAYIN** döker (dalga 5+). Mayınlar 0.9 sn sonra silahlanır, yaklaşınca 8 yönlü mermi saçar.
  - **SHIELDER (Kalkancı):** Dönen kalkan halkası açıkken sıradan hasarı tamamen emen beşgen destek gemisi (dalga 5+); kalkanı yalnızca **EMP patlaması** aşar.
- **Yeni Yükseltme — ENERJİ ÇEKİRDEĞİ:** EMP ve Overdrive şarj hızını seviye başına +%12 artırır (5 seviye).
- **GÜNLÜK GÖREV modu:** Her takvim günü için **tarihe göre kilitlenen tohum (seed)** ile üretilen, herkes için aynı olan 3 modifiyeörlü koşu (ör. *Hızlı Düşmanlar • Çift Kredi • Dar Kombo Penceresi*). Günlüğe özel rekor takibi. Oynanış ve görsel RNG akışları ayrıdır; tohum her cihazda aynı düşman dizisini üretir.
- **Yeni Güçlendirmeler:** **ÇİFT PUAN x2** (10 sn boyunca tüm puanlar iki katı) ve **MIKNATIS DARBESİ** (ekrandaki tüm kredi orblarını anında çeker).
- **Başarımlar (12):** İlk Kan'dan Nova Efsanesi'ne kadar kariyer boyunca açılan başarımlar; oyun içi bildirim + fanfar, KARİYER ekranında ilerleme.
- **Kariyer İstatistikleri:** Toplam imha, boss imha, görev sayısı, uçuş süresi, en iyi kombo, kazanılan kredi.
- **Dengeleme:** SONSUZ modu artık tamamen bossesiz saf dalga hayatta kalma; geç dalgalar için yumuşak düşman limiti; kombo kilometre taşı bildirimleri (x6/x9/x12); son canda kırmızı nabız vinyeti.
- **CI/CD:** GitHub Actions ile her push'ta birim testleri; `v*` etiketi itildiğinde otomatik APK derlemesi + GitHub Release.

## v2.0–v3.0

- **Hangar & Kalıcı Yükseltmeler:** Düşmanlardan düşen **Nova Kredilerini (◆)** topla ve 11 kalıcı yükseltmeye harca; 7 oynanabilir gemi (NOVA-X, VALKYRIE, VIPER, AEGIS, PHANTOM, SERAPH, TITAN); 5 oyun modu (SEKTÖR, SONSUZ, BOSS HÜCUMU, ZAMANA KARŞI, GÜNLÜK); 4 görsel sektör, mini-boss ve çok fazlı Ana Boss; Sniper lazer ışınları, Splitter, Chaser; Slow-Mo Overdrive & EMP; gerçek zamanlı synthwave müzik + SFX.

## Derleme ve Test

```bash
gradle testDebugUnitTest assembleRelease
```

CI'da etiket itildiğinde otomatik imzalı APK üretilir: `.github/workflows/release.yml`

Küçültülmüş (R8) APK çıktısı: `app/build/outputs/apk/release/app-release.apk`
