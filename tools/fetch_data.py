import json, os, urllib.request

def get(url):
    req = urllib.request.Request(url, headers={"User-Agent": "AyatHarian"})
    return urllib.request.urlopen(req, timeout=180).read()

A = "https://api.alquran.cloud/v1/quran/"
ar, tr, jl = (json.loads(get(A + e))["data"]["surahs"]
                  for e in ("quran-uthmani", "id.indonesian", "id.jalalayn"))
km = json.loads(get("https://raw.githubusercontent.com/gadingnst/quran-api/main/data/quran.json"))
km = km["data"] if isinstance(km, dict) else km
d = "app/src/main/assets/"
os.makedirs(d + "s", exist_ok=True)
meta = []
for i in range(114):
    rows = []
    for x, y, j, k in zip(ar[i]["ayahs"], tr[i]["ayahs"], jl[i]["ayahs"], km[i]["verses"]):
        t = k["tafsir"]["id"]
        rows.append([x["text"].strip("\ufeff\n "), y["text"], t["short"], t["long"], j["text"]])
    assert len(rows) == len(ar[i]["ayahs"]) == len(km[i]["verses"]), "Data tidak lengkap"
    meta.append([ar[i]["englishName"], len(rows)])
    with open(d + f"s/{i}.json", "w", encoding="utf-8") as f:
        json.dump(rows, f, ensure_ascii=False)
assert sum(n for _, n in meta) == 6236
with open(d + "meta.json", "w") as f:
    json.dump(meta, f)
with open(d + "uthmani.ttf", "wb") as f:
    f.write(get("https://raw.githubusercontent.com/google/fonts/main/ofl/amiriquran/AmiriQuran-Regular.ttf"))
with open(d + "jakarta.ttf", "wb") as f:
    f.write(get("https://raw.githubusercontent.com/google/fonts/main/ofl/plusjakartasans/PlusJakartaSans%5Bwght%5D.ttf"))
