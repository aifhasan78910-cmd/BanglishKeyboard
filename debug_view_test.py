from pathlib import Path
from datetime import datetime

p = Path("app/src/main/java/com/banglish/keyboard/KeyboardService.kt")
s = p.read_text()

# আগে ব্যাকআপ
backup = p.with_name(
    "KeyboardService.kt.before-debug-view-test"
)
if not backup.exists():
    backup.write_text(s)

# প্রয়োজনীয় imports
if "import android.view.Gravity" not in s:
    s = s.replace(
        "import android.view.View\n",
        "import android.view.View\nimport android.view.Gravity\n"
    )

if "import android.widget.TextView" not in s:
    s = s.replace(
        "import android.widget.FrameLayout\n",
        "import android.widget.FrameLayout\nimport android.widget.TextView\n"
    )

# WebView যোগ করার পর দৃশ্যমান পরীক্ষার লেখা বসানো
lines = s.splitlines()
matches = [
    i for i, line in enumerate(lines)
    if "container.addView(browser" in line
]

if len(matches) != 1:
    print("ERROR: browser যোগ করার লাইন একটিমাত্র পাওয়া যায়নি।")
    print("কোনো পরিবর্তন করা হয়নি।")
    raise SystemExit(1)

i = matches[0]
debug_code = [
    "",
    '        val debugLabel = TextView(this).apply {',
    '            text = "BANGLISH KEYBOARD VIEW TEST"',
    '            setTextColor(Color.WHITE)',
    '            textSize = 20f',
    '            gravity = Gravity.CENTER',
    '            setBackgroundColor(Color.DKGRAY)',
    '        }',
    '        container.addView(',
    '            debugLabel,',
    '            FrameLayout.LayoutParams(',
    '                ViewGroup.LayoutParams.MATCH_PARENT,',
    '                ViewGroup.LayoutParams.MATCH_PARENT',
    '            )',
    '        )',
]

if "BANGLISH KEYBOARD VIEW TEST" in s:
    print("Debug test আগেই যোগ করা আছে।")
    raise SystemExit(0)

lines[i+1:i+1] = debug_code
p.write_text("\n".join(lines) + "\n")

print("SUCCESS: Debug view test যোগ হয়েছে।")
print("Backup:", backup)
