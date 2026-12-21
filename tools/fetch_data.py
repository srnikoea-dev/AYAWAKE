import json, os, urllib.request

def get(url):
    req = urllib.request.Request(url, headers={"User-Agent": "AyatHarian"})
    return urllib.request.urlopen(req, timeout=180).read()

ar, tr, tf = (json.loads(get("https://api.alquran.cloud/v1/quran/" + e))["data"]["surahs"]
              for e in ("quran-uthmani", "id.indonesian", "id.jalalayn"))
out = [{"n": s["englishName"],
        "a": [[x["text"].lstrip("\ufeff"), y["text"], z["text"]]
              for x, y, z in zip(s["ayahs"], t["ayahs"], u["ayahs"])]}
       for s, t, u in zip(ar, tr, tf)]
assert len(out) == 114 and sum(len(s["a"]) for s in out) == 6236, "Data tidak lengkap"
d = "app/src/main/assets/"
os.makedirs(d, exist_ok=True)
with open(d + "quran.json", "w", encoding="utf-8") as f:
    json.dump(out, f, ensure_ascii=False)
with open(d + "uthmani.ttf", "wb") as f:
    f.write(get("https://raw.githubusercontent.com/google/fonts/main/ofl/amiriquran/AmiriQuran-Regular.ttf"))
