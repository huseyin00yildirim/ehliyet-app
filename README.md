# Ehliyet Sınav (Android · Kotlin + Jetpack Compose)

Türkiye ehliyet (sürücü belgesi) e-sınavına hazırlık uygulaması. Sorular uzaktan
güncellenir, **çevrimdışı da çalışır** (son indirilen / yerleşik sorulara düşer).

## Özellikler
- **🚗 Gerçek Sınav:** resmi MEB dağılımı — Trafik ve Çevre 23 · İlk Yardım 12 ·
  Araç Tekniği 9 · Trafik Adabı 6 = **50 soru**, **45 dk** geri sayım, geçmek için **35 doğru** (70 puan)
- **Konu çalışması:** Tüm sorular / Çıkmış / Yapay Zeka kategorileri
- **❌ Yanlışlarım:** yanlış yapılan sorular Room'da tutulur, tekrar çözülür
- Anında doğru/yanlış geri bildirimi + açıklama; modern animasyonlu arayüz
- **100 soru** (89 yapay zeka üretimi + gözden geçirilmiş, 11 çıkmış)

## Soru bankası mimarisi (hibrit)
Uygulama açılışta sırayla dener:
1. **Uzak** — `content/questions.json` (GitHub raw) → indirir, yerel önbelleğe yazar
2. **Önbellek** — son başarılı indirme (çevrimdışı)
3. **Yerleşik** — `app/src/main/assets/questions.json` (ilk açılış / internetsiz)

Yeni soru eklemek için `content/questions.json`'ı güncelleyip push etmek yeterlidir;
**uygulama yeniden kurulmadan** güncel soruları çeker.

## Teknoloji
- Kotlin 2.0.21, Jetpack Compose (Material 3), Coroutines
- kotlinx.serialization (JSON), Room 2.6 (ilerleme kaydı, KSP)
- minSdk 26, targetSdk/compileSdk 35, AGP 8.7, Gradle 8.10.2

## Çalıştırma (debug)
1. Android Studio ile bu repoyu aç (Boot JDK: bundled **JBR 21**).
2. Gradle Sync → ▶ Run (emülatör/telefon).
3. Komut satırı:
   ```
   ./gradlew :app:assembleDebug
   ```

## Yayın (imzalı release)
1. Keystore oluştur (bir kez):
   ```
   keytool -genkey -v -keystore ehliyet-release.jks \
           -keyalg RSA -keysize 2048 -validity 10000 -alias ehliyet
   ```
2. `keystore.properties.example` → `keystore.properties` kopyala ve doldur
   (bu dosya ve `.jks` git'e **girmez**).
3. Play Store için imzalı paket:
   ```
   ./gradlew :app:bundleRelease     # AAB → app/build/outputs/bundle/release/
   ./gradlew :app:assembleRelease   # APK → app/build/outputs/apk/release/
   ```
   Release derlemesinde R8 küçültme + kaynak küçültme açıktır.

## Soru üretimi (yerel, ücretsiz)
`tools/generate_questions.py` — yerel Ollama (gemma3:12b) ile Türkçe soru üretir,
her bölümü kademeli kaydeder. **Yayından önce insan gözden geçirmesi şarttır**
(ehliyet bilgisi kritik).

## İçerik kaynağı ve lisans
Sorular; kamuya açık Karayolları Trafik mevzuatı ve MEB MTSK müfredatındaki
**olgulara** dayanılarak özgün biçimde yazılır/üretilir.
