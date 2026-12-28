# Nova Drift v3.1

Modern, karanlık neon temalı, dikey (portrait) modda tek elle oynanabilen derin bir Android uzay aksiyon / refleks arcade oyunu. **Kotlin**, **Jetpack Compose Canvas** ve **gerçek zamanlı prosedürel ses/müzik motoru** ile geliştirilmiştir.

## v3.1 Yenilikler — "GÜNLÜK PROTOKOL"

- **GÜNLÜK GÖREV modu:** Her takvim günü için **tarihe göre kilitlenen tohum (seed)** ile üretilen, herkes için aynı olan 3 modifiyeörlü koşu (ör. *Hızlı Düşmanlar • Çift Kredi • Dar Kombo Penceresi*). Günlüğe özel rekor takibi. Oynanış ve görsel RNG akışları ayrıdır; tohum her cihazda aynı düşman dizisini üretir.
- **4. Gemi SERAPH:** "Yıkım Meleği" — kanatlı, altın gövdeli cam topu (2 can, +%60 hasar, +%30 atış hızı, +%22 hız). Kilidi ◆ 1.000.
- **Yeni Düşmanlar:**
  - **WEAVER (Dokumacı):** Geniş sinüs dalgalı hızlı dart; hedefe 3'lü yelpaze ateş açar (dalga 4+).
  - **MINELAYER (Mayıncı):** Yavaş taşıyıcı gemi, şeride yakınlık tetiklemeli **MAYIN** döker (dalga 5+). Mayınlar 0.9 sn sonra silahlanır, yaklaşınca 8 yönlü mermi saçar.
- **Yeni Güçlendirmeler:** **ÇİFT PUAN x2** (10 sn boyunca tüm puanlar iki katı) ve **MIKNATIS DARBESİ** (ekrandaki tüm kredi orblarını anında çeker).
- **Başarımlar (12):** İlk Kan'dan Nova Efsanesi'ne kadar kariyer boyunca açılan başarımlar; oyun içi bildirim + fanfar, KARİYER ekranında ilerleme.
- **Kariyer İstatistikleri:** Toplam imha, boss imha, görev sayısı, uçuş süresi, en iyi kombo, kazanılan kredi.
- **Dengeleme:** SONSUZ modu artık tamamen bossesiz saf dalga hayatta kalma; geç dalgalar için yumuşak düşman limiti; kombo kilometre taşı bildirimleri (x6/x9/x12); son canda kırmızı nabız vinyeti.
- **CI/CD:** GitHub Actions ile her push'ta birim testleri; `v*` etiketi itildiğinde otomatik APK derlemesi + GitHub Release.

## v2.0–v3.0

- **Hangar & Kalıcı Yükseltmeler:** Düşmanlardan düşen **Nova Kredilerini (◆)** topla ve 6 kalıcı yükseltmeye harca; 3 oynanabilir gemi (NOVA-X, VALKYRIE, AEGIS); 3 oyun modu (SEKTÖR, SONSUZ, BOSS HÜCUMU); 4 görsel sektör, mini-boss ve çok fazlı Ana Boss; Sniper lazer ışınları, Splitter, Chaser; Slow-Mo Overdrive & EMP; gerçek zamanlı synthwave müzik + SFX.

## Derleme ve Test

```bash
gradle testDebugUnitTest assembleRelease
```

CI'da etiket itildiğinde otomatik imzalı APK üretilir: `.github/workflows/release.yml`

Küçültülmüş (R8) APK çıktısı: `app/build/outputs/apk/release/app-release.apk`
