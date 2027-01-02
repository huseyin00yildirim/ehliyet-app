/**
 * Ehliyet app — soru hata bildirimi alıcısı (Google Apps Script, ÜCRETSİZ, Firebase'siz).
 *
 * NE YAPAR:
 *   - App'ten gelen her raporu bir Google E-Tablosuna (Sheet) satır olarak yazar.
 *   - Sana her raporda e-posta (Gmail) gönderir.
 *   - Aynı soru TOPLAM 3 rapora ulaşınca "⚠️ 3 rapor" uyarı e-postası atar.
 *
 * KURULUM (2 dakika):
 *   1. https://script.google.com → Yeni proje.
 *   2. Bu dosyanın tamamını yapıştır. BILDIRIM_EPOSTA'yı kendi gmail'inle değiştir.
 *   3. Dağıt (Deploy) → Yeni dağıtım → Tür: Web uygulaması.
 *        - Yürüten: Ben
 *        - Erişim: Herkes (Anyone)
 *      Dağıt → çıkan .../exec URL'sini kopyala.
 *   4. Uygulamada Reports.kt → ENDPOINT = "o URL". Projeyi yeniden derle/yükle.
 *   (İstersen ENDPOINT yerine Reports.kt'de REPORT_EMAIL doldurursan app doğrudan
 *    e-posta uygulamasını açar; Apps Script'e gerek kalmaz ama 3-rapor sayacı olmaz.)
 */

var BILDIRIM_EPOSTA = "BURAYA_KENDI_GMAIL@gmail.com"; // TODO: değiştir
var ESIK = 3; // kaç raporda uyarı gelsin

function doPost(e) {
  var d = {};
  try { d = JSON.parse(e.postData.contents); } catch (err) {}

  var sheet = SpreadsheetApp.getActiveSpreadsheet().getSheetByName("raporlar")
           || SpreadsheetApp.getActiveSpreadsheet().insertSheet("raporlar");
  if (sheet.getLastRow() === 0) {
    sheet.appendRow(["tarih", "id", "sebep", "not", "soru", "dogru", "sinavTarihi", "konu"]);
  }
  sheet.appendRow([
    new Date(), d.id || "", d.reason || "", d.note || "",
    d.stem || "", d.correct || "", d.examDate || "", d.section || ""
  ]);

  // her rapor için bilgilendirme e-postası
  MailApp.sendEmail(BILDIRIM_EPOSTA,
    "Ehliyet app — yeni rapor: " + (d.id || ""),
    "Sebep: " + (d.reason || "") + "\nNot: " + (d.note || "") +
    "\n\nSoru: " + (d.stem || "") + "\nDoğru (app): " + (d.correct || "") +
    "\nTarih: " + (d.examDate || "") + "\nKonu: " + (d.section || "") +
    "\nid: " + (d.id || ""));

  // aynı soru ESIK'e ulaştıysa uyarı
  var ids = sheet.getRange(2, 2, Math.max(sheet.getLastRow() - 1, 0), 1).getValues();
  var say = 0;
  for (var i = 0; i < ids.length; i++) if (ids[i][0] === d.id) say++;
  if (say === ESIK) {
    MailApp.sendEmail(BILDIRIM_EPOSTA,
      "⚠️ " + ESIK + " rapor — DÜZELT: " + (d.id || ""),
      (d.id || "") + " sorusu " + ESIK + " rapor aldı. Lütfen içeriği/doğru cevabı kontrol et.\n\n" +
      "Soru: " + (d.stem || "") + "\nDoğru (app): " + (d.correct || ""));
  }

  return ContentService.createTextOutput(
    JSON.stringify({ ok: true, count: say })).setMimeType(ContentService.MimeType.JSON);
}
