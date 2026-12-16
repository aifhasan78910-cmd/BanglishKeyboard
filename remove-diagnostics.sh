#!/data/data/com.termux/files/usr/bin/bash
set -e

cd ~/BanglishKeyboard

python - <<'PY'
from pathlib import Path
import re

html = Path("app/src/main/assets/keyboard/index.html")
js = Path("app/src/main/assets/keyboard/diagnostics.js")
kotlin = Path("app/src/main/java/com/banglish/keyboard/KeyboardService.kt")

if html.exists():
    s = html.read_text(encoding="utf-8")
    s = re.sub(
        r'<script\s+src=["\']diagnostics\.js["\']\s*>\s*</script>\s*',
        '',
        s,
        flags=re.IGNORECASE
    )
    html.write_text(s, encoding="utf-8")

js.unlink(missing_ok=True)

if kotlin.exists():
    s = kotlin.read_text(encoding="utf-8")
    s = re.sub(
        r'\s*// ANDROID_VIEW_TEST: সাময়িক Native View পরীক্ষা.*?'
        r'(?=\s*// Android IME Window-এর উচ্চতা নির্ধারণ)',
        '\n',
        s,
        flags=re.DOTALL
    )
    s = s.replace("import android.widget.TextView\n", "")
    kotlin.write_text(s, encoding="utf-8")

print("Diagnostic System সরানো হয়েছে।")
print("মূল Keyboard Engine ও Images সরানো হয়নি।")
PY
