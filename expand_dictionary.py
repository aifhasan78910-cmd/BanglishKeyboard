import json
import re
import shutil
from pathlib import Path
from datetime import datetime

source_file = Path("shobdo-source.json")
dictionary_file = Path("app/src/main/assets/dictionary.js")

if not source_file.exists() or not dictionary_file.exists():
    raise SystemExit("Source বা dictionary.js ফাইল পাওয়া যায়নি।")

# পুরোনো ডেটা পড়া
with dictionary_file.open(encoding="utf-8") as f:
    old = json.load(f)

with source_file.open(encoding="utf-8") as f:
    source = json.load(f)

# নিরাপদ ব্যাকআপ
backup = Path("backups") / (
    "dictionary-" + datetime.now().strftime("%Y%m%d-%H%M%S") + ".json"
)
shutil.copy2(dictionary_file, backup)

# বাংলা অক্ষরের রোমান রূপ
letters = {
    "অ":"o","আ":"a","ই":"i","ঈ":"i","উ":"u","ঊ":"u",
    "ঋ":"ri","এ":"e","ঐ":"oi","ও":"o","ঔ":"ou",
    "ক":"k","খ":"kh","গ":"g","ঘ":"gh","ঙ":"ng",
    "চ":"ch","ছ":"chh","জ":"j","ঝ":"jh","ঞ":"ny",
    "ট":"t","ঠ":"th","ড":"d","ঢ":"dh","ণ":"n",
    "ত":"t","থ":"th","দ":"d","ধ":"dh","ন":"n",
    "প":"p","ফ":"ph","ব":"b","ভ":"bh","ম":"m",
    "য":"j","র":"r","ল":"l","শ":"sh","ষ":"sh",
    "স":"s","হ":"h","ড়":"r","ঢ়":"rh","য়":"y",
    "ৎ":"t","ং":"ng","ঃ":"h","ঁ":"n",
    "া":"a","ি":"i","ী":"i","ু":"u","ূ":"u",
    "ৃ":"ri","ে":"e","ৈ":"oi","ো":"o","ৌ":"ou"
}

vowel_signs = set("ািীুূৃেৈোৌ")
consonants = set(
    "কখগঘঙচছজঝঞটঠডঢণতথদধনপফবভমযরলশষসহড়ঢ়য়"
)

def romanize(word):
    result = []
    i = 0

    while i < len(word):
        ch = word[i]

        if ch == "্":
            if result and result[-1] == "o":
                result.pop()
            i += 1
            continue

        if ch in consonants:
            result.append(letters.get(ch, ""))
            if i + 1 < len(word) and word[i + 1] == "্":
                pass
            elif i + 1 < len(word) and word[i + 1] in vowel_signs:
                pass
            else:
                result.append("o")
        else:
            result.append(letters.get(ch, ch))

        i += 1

    text = "".join(result)
    if text.endswith("o"):
        text = text[:-1]
    return text.lower()

# আগের সব শব্দ ও বানান অক্ষত রাখা
merged = {}
for bangla, spellings in old.items():
    merged[bangla] = list(dict.fromkeys(spellings))

old_count = len(merged)
added = 0
skipped = 0

for item in source:
    word = str(item.get("word", "")).strip()

    if not word or not re.search(r"[\u0980-\u09FF]", word):
        skipped += 1
        continue

    spelling = romanize(word)
    if not spelling:
        skipped += 1
        continue

    if word not in merged:
        merged[word] = [spelling]
        added += 1
    else:
        skipped += 1

# JSON হিসেবে সংরক্ষণ
with dictionary_file.open("w", encoding="utf-8") as f:
    json.dump(merged, f, ensure_ascii=False, indent=2)

print("পুরোনো শব্দ:", old_count)
print("নতুন যোগ হয়েছে:", added)
print("বাদ গেছে/আগে ছিল:", skipped)
print("এখন মোট শব্দ:", len(merged))
print("ব্যাকআপ:", backup)
print("Dictionary তৈরি হয়েছে!")
