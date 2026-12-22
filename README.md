# Nova Drift

Modern, karanlık neon temalı, dikey (portrait) modda tek elle oynanabilen bir Android arcade / uzay refleks oyunu. **Kotlin**, **Jetpack Compose Canvas** ve **prosedürel `SoundPool` ses motoru** ile sıfır harici görsel/ses bağımlılığıyla geliştirilmiştir.

## Özellikler

- **Tek elle akıcı kontrol:** Ekranın herhangi bir yerinde parmağını kaydırarak gemiyi yönlendir (gemi parmağının altında kaybolmaz).
- **Otomatik ateş & güçlendirmeler:**
  - `3X` — Üçlü lazer atışı
  - `R+` — Hızlı ateş modu
  - `S` — Bir vuruşu engelleyen kalkan
  - `+` — +1 can (can doluysa +500 bonus)
  - `E` — +%35 EMP şarjı
- **EMP Şok Dalgası:** Enerji %100 olduğunda sağ alttaki **EMP** düğmesine dokun veya ekrana **çift dokun**; tüm düşman mermilerini yok eder ve ekrandaki düşmanlara ağır hasar verir.
- **Dalga & Boss Sistemi:** Her 5. dalgada **Boss Çekirdeği** ortaya çıkar; düşmanlar dalga ilerledikçe hızlanır ve farklı saldırı düzenleri kullanır.
- **Kombo Çarpanı:** Hızlı hedefler yok ederek `x10`'a kadar çarpan kazan.
- **Prosedürel Ses & Titreşim:** Oyun açılışında bellek içi üretilen retro-neon synth ses efektleri (`SoundPool`) ve dokunsal titreşim desteği.
- **Kalıcı Kayıt:** En iyi skor, en iyi dalga, ses ve titreşim tercihleri `SharedPreferences` ile saklanır.

## Proje Yapısı

```text
NovaDrift/
├── app/src/main/java/com/novadrift/game/
│   ├── MainActivity.kt          # Edge-to-edge dikey aktivite ve yaşam döngüsü
│   ├── audio/SoundEngine.kt     # Prosedürel WAV synth & SoundPool ses motoru
│   ├── data/GamePreferences.kt  # Skor ve ayar kalıcılığı
│   ├── engine/
│   │   ├── GameModels.kt        # Veri modelleri, enumlar ve sabitler
│   │   └── GameEngine.kt        # Saf Kotlin oyun simülasyon motoru
│   └── ui/
│       ├── GameTheme.kt         # Neon renk paleti
│       ├── GameCanvas.kt        # Jetpack Compose Canvas çizim katmanı
│       └── GameScreen.kt        # Oyun döngüsü, dokunmatik kontrol, HUD ve menüler
└── app/src/test/java/com/novadrift/game/
    └── GameEngineTest.kt        # Oyun motoru birim testleri (JUnit)
```

## Derleme ve Çalıştırma

### Android Studio
1. **File > Open** ile `/home/antigravity/NovaDrift` klasörünü açın.
2. Gradle senkronizasyonu tamamlandıktan sonra bir Android cihaz veya emülatör seçip **Run** (`▶`) butonuna basın.

### Komut Satırı
```bash
gradle testDebugUnitTest assembleDebug
```
Debug APK çıktısı: `app/build/outputs/apk/debug/app-debug.apk`

Cihaza doğrudan yüklemek için:
```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```
