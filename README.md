# Ehliyet Sınav (Android · Kotlin + Jetpack Compose)

Türkiye ehliyet (sürücü belgesi) yazılı sınavına hazırlık uygulaması. **Tamamen offline** —
sorular uygulamayla birlikte gelir, dış API yoktur.

## Özellikler (MVP)
- 4 konu: İlk Yardım, Trafik ve Çevre, Araç Tekniği, Trafik Adabı
- Karışık sıralı quiz, anında doğru/yanlış geri bildirimi + kısa açıklama
- %70 baraj ile geç/kal sonucu, yeniden deneme
- Soru bankası: `app/src/main/assets/questions.json`

## Teknoloji
- Kotlin 2.0, Jetpack Compose (Material 3)
- kotlinx.serialization (JSON okuma)
- minSdk 26, targetSdk 35, AGP 8.7, Gradle 8.10.2

## Çalıştırma
1. Android Studio → **Get from VCS** ile bu repoyu klonla (veya aç).
2. Gradle Sync otomatik çalışır (bağımlılıklar iner).
3. ▶ Run ile emülatörde/telefonda çalıştır.

## Yol haritası
- [ ] Soru bankasını yerel LLM ile üret + gözden geçir (yüzlerce soru)
- [ ] Konu seçimli sınav + yanlışların tekrarı
- [ ] İlerleme kaydı (Room)
- [ ] Play Billing (premium) + AdMob (ücretsiz katman)

## İçerik kaynağı ve lisans
Sorular; kamuya açık Karayolları Trafik mevzuatı ve MEB MTSK müfredatındaki
**olgulara** dayanılarak özgün biçimde yazılır/üretilir. Açık kaynak tohum veriler
kendi lisanslarına göre (MIT / CC-BY-4.0) atıfla kullanılır.
