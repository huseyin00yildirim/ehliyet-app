#!/usr/bin/env python3
"""Çıkmış ehliyet sorularını (soru+şık+doğru cevap+tarih) çeker. Watu quiz yapısı."""
import re, html, json, time, sys, urllib.request, urllib.parse

UA = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (compatible; quiz-content-bot)"
AJAX = "https://www.mebehliyetsinavsorulari.com/wp-admin/admin-ajax.php"

def get(url):
    req = urllib.request.Request(url, headers={"User-Agent": UA})
    return urllib.request.urlopen(req, timeout=30).read().decode("utf-8", "replace")

def clean(s):
    s = re.sub(r"<[^>]+>", "", s)
    s = html.unescape(s).replace("\xa0", " ")
    return re.sub(r"\s+", " ", s).strip()

def norm(s):
    return re.sub(r"[^a-z0-9ğüşiöç]", "", clean(s).lower())

def img_src(html_fragment):
    """Gerçek resim URL'i (src). data:/placeholder'ları yok sayar; yoksa ''."""
    for m in re.findall(r'<img[^>]+>', html_fragment):
        s = re.search(r'\bsrc=["\']([^"\']+\.(?:png|jpe?g|gif|webp))["\']', m, re.I)
        if s and not s.group(1).startswith("data:"):
            return html.unescape(s.group(1))
    return ""

def opt_sig(text, img):
    """Şık imzası: metin varsa normalize metin, yoksa resim dosya adı (eşleme için)."""
    return norm(text) if (text or "").strip() else ("img:" + img.split("/")[-1].lower() if img else "")

TR_MONTH = dict(ocak="Ocak", subat="Şubat", mart="Mart", nisan="Nisan", mayis="Mayıs",
                haziran="Haziran", temmuz="Temmuz", agustos="Ağustos", eylul="Eylül",
                ekim="Ekim", kasim="Kasım", aralik="Aralık")

def date_label(url):
    slug = url.rstrip("/").split("/")[-1].replace(".html", "")
    m = re.match(r"(\d+)-([a-z]+)-(20\d{2})", slug)
    if m:
        return f"{int(m.group(1))} {TR_MONTH.get(m.group(2), m.group(2))} {m.group(3)}"
    m = re.match(r"([a-z]+)-(20\d{2})", slug)
    if m:
        return f"{TR_MONTH.get(m.group(1), m.group(1))} {m.group(2)}"
    return slug

KW = {
    "ilk_yardim": ["kanama", "yara", "kazazede", "solunum", "kalp masaj", "bilinç", "ilk yardım",
                   "şok", "kırık", "yanık", "turnike", "suni solunum", "nabız", "atardamar",
                   "temel yaşam", "boğulma", "zehirlenme", "burkulma", "koma", "oksijen", "yaralı",
                   "kazazed", "damar", "kalp", "bayıl", "sedye", "sargı", "omurga"],
    "arac_teknigi": ["motor", "yağ", "fren", "akü", "lastik", "radyatör", "debriyaj", "şanzıman",
                     "far ", "buji", "soğutma", "marş", "devir", "supap", "amortisör", "balata",
                     "antifriz", "hidrolik", "egzoz", "vites", "rot ", "silecek", "enjeksiyon",
                     "yakıt", "kayış", "bujiler", "endüksiyon", "triger"],
    "trafik_adabi": ["öfke", "nezaket", "saygı", "hoşgör", "trafik adab", "teşekkür", "sabır",
                     "empati", "agresif", "stres", "paylaşma", "değer vermek", "hoşgörü",
                     "kızgın", "bencil"],
}

def section_of(stem):
    s = clean(stem).lower()
    for sec, kws in KW.items():
        if any(k in s for k in kws):
            return sec
    return "trafik_ve_cevre"

def parse_page(h):
    """(quiz_id, question_ids, answer_ids, [(stem, [opts])]) — soru sırayla."""
    quiz = re.search(r"id=['\"]quiz-(\d+)", h)
    quiz = quiz.group(1) if quiz else None
    qids = re.search(r"question_ids\s*=\s*['\"]([0-9,]+)", h)
    qids = qids.group(1).split(",") if qids else []
    aids = re.findall(r"watu-answer-ids' value='(\d+)'", h)
    items = []
    for block in re.split(r"watu-question", h)[1:]:
        # tüm question-content (önerme + <b>soru</b>); gizli input'lar clean ile atılır
        mb = re.search(r"question-content'>(.*?)</div>", block, re.S)
        if not mb:
            continue
        opt_html = re.findall(r"class='cevabim'[^>]*>(.*?)</label>", block, re.S)
        image = img_src(mb.group(1))          # soru görseli (varsa)
        stem = clean(mb.group(1))
        opt_texts, opt_imgs = [], []
        for o in opt_html:                    # her şık: metin veya resim
            im = img_src(o)
            opt_imgs.append(im)
            opt_texts.append("" if im else clean(o))
        if (stem or image) and len(opt_html) >= 2:
            items.append((stem, opt_texts, opt_imgs, image))
        else:
            items.append(None)
    return quiz, qids, aids, items

def fetch_correct(quiz, qids, aids):
    """POST → doğru şık İMZALARI (metin veya resim), SORU SIRASINDA (sayfayla birebir)."""
    data = [("action", "watu_submit"), ("do", "show_exam_result"), ("quiz_id", quiz or "")]
    data += [("question_id[]", q) for q in qids]
    data += [("answer_ids[]", a) for a in aids]
    req = urllib.request.Request(AJAX, data=urllib.parse.urlencode(data).encode(),
        headers={"User-Agent": UA, "X-Requested-With": "XMLHttpRequest"})
    res = urllib.request.urlopen(req, timeout=30).read().decode("utf-8", "replace")
    sigs = []
    for li in re.findall(r"class='answer correct-answer'>(.*?)</li>", res, re.S):
        sigs.append(opt_sig(clean(li), img_src(li)))
    return sigs

def parse_mtq(h):
    """Yeni 'mtq' plugin'i: soru+şık+doğru(correct_marker)+açıklama STATİK. [(stem,opts,ci,expl)]."""
    rows = []
    for p in re.split(r"class='mtq_question_text'>", h)[1:]:
        ms = re.match(r"(.*?)</div>", p, re.S)
        if not ms:
            continue
        stem_html = ms.group(1)
        choices = re.findall(
            r"mtq_marker (mtq_correct_marker|mtq_wrong_marker).*?mtq_answer_text[^>]*>(.*?)</div>",
            p, re.S)
        if len(choices) < 2:
            continue
        ci = next((i for i, c in enumerate(choices) if c[0] == "mtq_correct_marker"), -1)
        if ci < 0:
            continue
        image = img_src(stem_html)           # soru görseli (varsa)
        stem = clean(stem_html)
        opt_texts, opt_imgs = [], []
        for _, inner in choices:             # her şık: metin veya resim
            im = img_src(inner)
            opt_imgs.append(im)
            opt_texts.append("" if im else clean(inner))
        me = re.search(r"class='mtq_explanation-text'>(.*?)</div>", p, re.S)
        expl = clean(me.group(1)) if me else ""
        if (stem or image) and all(opt_texts[i] or opt_imgs[i] for i in range(len(choices))):
            rows.append((stem, opt_texts, opt_imgs, ci, expl, image))
    return rows

def scrape(url):
    h = get(url)
    if "mtq_question_text" in h:                 # yeni format (statik)
        date = date_label(url)
        out = []
        for stem, opts, opt_imgs, ci, expl, image in parse_mtq(h):
            out.append({"section": section_of(stem), "stem": stem, "options": opts,
                        "optionImages": opt_imgs, "correctIndex": ci, "category": "cikmis",
                        "examDate": date, "explanation": expl, "image": image})
        return out
    quiz, qids, aids, items = parse_page(h)
    if not items or not quiz:
        return []
    corrects = fetch_correct(quiz, qids, aids)
    if len(corrects) != len(items):   # hizalama bozuksa bu sayfayı atla (güvenlik)
        print(f"   ! hizalama uyuşmadı ({len(items)} soru / {len(corrects)} cevap) — atlandı")
        return []
    date = date_label(url)
    rows = []
    for item, csig in zip(items, corrects):
        if item is None:
            continue
        stem, opt_texts, opt_imgs, image = item
        ci = next((i for i in range(len(opt_texts))
                   if opt_sig(opt_texts[i], opt_imgs[i]) == csig), -1)
        if ci < 0:
            continue
        rows.append({"section": section_of(stem), "stem": stem, "options": opt_texts,
                     "optionImages": opt_imgs,
                     "correctIndex": ci, "category": "cikmis", "examDate": date,
                     "explanation": "", "image": image})
    return rows

if __name__ == "__main__":
    urls = [u.strip() for u in open(sys.argv[1]) if u.strip()][: int(sys.argv[3])]
    grouped = []   # [{date, questions:[...]}]  — sayfa bazlı, ÇAPRAZ DEDUP YOK
    for i, u in enumerate(urls):
        try:
            rows = scrape(u)
            if rows:
                grouped.append({"date": date_label(u), "questions": rows})
            print(f"[{i+1}/{len(urls)}] {date_label(u)}: {len(rows)} soru", flush=True)
        except Exception as e:
            print(f"[{i+1}] HATA {u}: {e}", flush=True)
        time.sleep(1.2)  # saygılı gecikme
    json.dump(grouped, open(sys.argv[2], "w", encoding="utf-8"), ensure_ascii=False, indent=2)
    tot = sum(len(g["questions"]) for g in grouped)
    print("SINAV", len(grouped), "· toplam soru (dedupsuz)", tot)
