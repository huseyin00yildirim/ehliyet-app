#!/usr/bin/env python3
"""Yerel LLM (Ollama) ile ehliyet sorusu üretir — ÜCRETSİZ, çevrimdışı.

Kamu müfredatına (Karayolları Trafik mevzuatı + MEB MTSK) dayalı ÖZGÜN sorular
yazdırır; kategori = "ai". Çıktı JSON şeması uygulamanınkiyle birebir aynıdır.

ÖNEMLİ: Üretilen sorular YAYINA GİRMEDEN önce insan tarafından gözden geçirilmeli
(ehliyet bilgisi kritik). Bu betik yalnız taslak üretir.

Kullanım:
    python3 tools/generate_questions.py --per-section 5 --out tools/ai_draft.json
Ortam:
    OLLAMA_MODELS=/media/z1r0/Yeni Birim/ZIRO/models  (model deposu)
    Model: gemma3:12b (Türkçe için en temiz)
"""
import argparse
import json
import os
import re
import sys
import urllib.request

OLLAMA = "http://127.0.0.1:11434/api/generate"
MODEL = "gemma3:12b"

SECTIONS = {
    "trafik_ve_cevre": "Trafik ve Çevre Bilgisi (hız limitleri, geçiş hakkı, trafik işaretleri, çevre)",
    "ilk_yardim": "İlk Yardım (temel yaşam desteği, kanama, kırık, bilinç, pozisyonlar)",
    "arac_teknigi": "Araç Tekniği (motor, fren, akü, lastik, bakım, güvenlik sistemleri)",
    "trafik_adabi": "Trafik Adabı (saygı, öfke kontrolü, yayalar, öncelikli araçlar, nezaket)",
}

PROMPT = """Sen Türkiye ehliyet (sürücü belgesi) sınavı için soru yazarısın.
Karayolları Trafik Kanunu ve MEB MTSK müfredatına dayalı, TEK DOĞRU cevaplı,
{n} adet çoktan seçmeli soru üret. Konu: {topic}.

Kurallar:
- Her sorunun 4 şıkkı (A,B,C,D) olacak.
- Doğru cevap net ve tartışmasız olacak.
- Bilgi güncel ve doğru olacak (yanlış bilgi YASAK).
- SADECE geçerli JSON dizisi döndür, başka metin yazma.

JSON şeması (aynen):
[
  {{
    "stem": "soru metni",
    "options": ["A) ...","B) ...","C) ...","D) ..."],
    "correctIndex": 0,
    "explanation": "tek cümle açıklama"
  }}
]
"""


def gen(section, topic, n):
    body = json.dumps({
        "model": MODEL, "stream": False,
        "options": {"temperature": 0.3, "num_predict": 1600},
        "prompt": PROMPT.format(n=n, topic=topic),
    }).encode()
    req = urllib.request.Request(OLLAMA, data=body, headers={"Content-Type": "application/json"})
    with urllib.request.urlopen(req, timeout=600) as r:
        resp = json.loads(r.read()).get("response", "")
    m = re.search(r"\[.*\]", resp, re.S)
    if not m:
        print(f"  ! {section}: JSON bulunamadı", file=sys.stderr)
        return []
    try:
        raw = json.loads(m.group(0))
    except json.JSONDecodeError as e:
        print(f"  ! {section}: JSON parse hatası: {e}", file=sys.stderr)
        return []
    out = []
    for i, q in enumerate(raw):
        opts = q.get("options") or []
        ci = q.get("correctIndex")
        if len(opts) != 4 or not isinstance(ci, int) or not (0 <= ci <= 3) or not q.get("stem"):
            continue  # bozuk soruyu atla
        out.append({
            "id": f"ai-{section}-{i+1:03d}",
            "section": section,
            "stem": q["stem"].strip(),
            "options": [str(o).strip() for o in opts],
            "correctIndex": ci,
            "explanation": (q.get("explanation") or "").strip(),
            "category": "ai",
        })
    return out


def _norm(s):
    """Tekrar (dedup) için sade normalize: küçük harf, noktalama/boşluk sadeleştir."""
    return re.sub(r"[^a-zçğıöşü0-9]+", "", s.lower())


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--per-section", type=int, default=22)
    ap.add_argument("--batch", type=int, default=8)
    ap.add_argument("--max-attempts", type=int, default=6)
    ap.add_argument("--out", default="tools/ai_draft.json")
    args = ap.parse_args()

    # Kaldığı yerden devam: var olan çıktıyı yükle.
    all_q = []
    if os.path.exists(args.out):
        try:
            with open(args.out, encoding="utf-8") as f:
                all_q = json.load(f)
            print(f"↻ Mevcut {len(all_q)} soru yüklendi ({args.out}) — tamamlanan bölümler atlanacak.",
                  flush=True)
        except Exception:
            all_q = []

    def save():
        tmp = args.out + ".tmp"
        with open(tmp, "w", encoding="utf-8") as f:
            json.dump(all_q, f, ensure_ascii=False, indent=2)
        os.replace(tmp, args.out)   # atomik yazım

    for section, topic in SECTIONS.items():
        have = sum(1 for q in all_q if q.get("section") == section)
        if have >= args.per_section:
            print(f"  ⏭ {section}: zaten {have} soru var, atlandı")
            continue
        seen = {_norm(q["stem"]) for q in all_q if q.get("section") == section}
        picked = [q for q in all_q if q.get("section") == section]
        attempt = 0
        while len(picked) < args.per_section and attempt < args.max_attempts:
            attempt += 1
            want = min(args.batch, args.per_section - len(picked) + 2)
            print(f"▶ {section}: parti {attempt} ({want} soru iste, {len(picked)}/{args.per_section})…",
                  flush=True)
            for q in gen(section, topic, want):
                key = _norm(q["stem"])
                if key and key not in seen:
                    seen.add(key)
                    q["id"] = f"ai-{section}-{len(picked)+1:03d}"
                    picked.append(q)
        print(f"  ✓ {section}: {len(picked)} benzersiz soru")
        all_q = [q for q in all_q if q.get("section") != section] + picked
        save()   # her bölüm bitince diske yaz

    save()
    print(f"\nToplam {len(all_q)} AI soru → {args.out}")
    print("⚠ Yayına almadan önce insan gözden geçirmesi gerekir (ehliyet bilgisi kritik).")


if __name__ == "__main__":
    main()
