
(function () {
    "use strict";

    if (window.__BanglishDiagnosticsLoaded) return;
    window.__BanglishDiagnosticsLoaded = true;

    const panel = document.createElement("div");
    panel.id = "banglishDiagnosticPanel";

    panel.style.cssText = [
        "position:fixed",
        "top:5px",
        "left:5px",
        "right:5px",
        "max-height:48%",
        "overflow:auto",
        "z-index:2147483647",
        "background:#151515",
        "color:white",
        "border:2px solid #00d68f",
        "border-radius:9px",
        "padding:10px",
        "font:12px monospace",
        "white-space:pre-wrap",
        "box-sizing:border-box"
    ].join(";");

    panel.innerHTML =
        '<div style="font-weight:bold;color:#00e89b;font-size:15px">' +
        'BANGLISH KEYBOARD DIAGNOSTICS</div>' +
        '<div id="bd-results">পরীক্ষা চলছে...</div>' +
        '<div id="bd-errors" style="color:#ff7777"></div>';

    function start() {
        if (!document.body) {
            setTimeout(start, 100);
            return;
        }

        document.body.appendChild(panel);

        const results = document.getElementById("bd-results");
        const errors = document.getElementById("bd-errors");
        const checks = [];

        function add(name, status, detail) {
            checks.push({
                name: name,
                status: status,
                detail: detail || ""
            });
            render();
        }

        function render() {
            results.textContent = checks.map(function (item) {
                return "[" + item.status + "] " +
                    item.name + " — " + item.detail;
            }).join("\n");

            const ok = checks.filter(x => x.status === "OK").length;
            const bad = checks.filter(x => x.status === "ERROR").length;
            const waiting = checks.filter(x => x.status === "WAITING").length;

            panel.querySelector("div").textContent =
                "BANGLISH DIAGNOSTICS | OK: " + ok +
                " | ERROR: " + bad +
                " | WAITING: " + waiting;
        }

        window.addEventListener("error", function (event) {
            errors.textContent +=
                "\nJS ERROR: " + event.message +
                " | LINE: " + event.lineno +
                " | FILE: " + event.filename;
        });

        window.addEventListener("unhandledrejection", function (event) {
            errors.textContent +=
                "\nPROMISE ERROR: " + String(event.reason);
        });

        add("HTML Document", document.documentElement ? "OK" : "ERROR",
            "HTML document পাওয়া গেছে");

        add("JavaScript", "OK", "Diagnostic JavaScript চালু");

        add("Keyboard Element",
            document.getElementById("keyboard") ? "OK" : "ERROR",
            "#keyboard পরীক্ষা");

        setTimeout(function () {
            const keyboard = document.getElementById("keyboard");
            const keys = document.querySelectorAll(".key");

            add("Keyboard Layout",
                keyboard ? "OK" : "ERROR",
                keyboard ? "Keyboard element পাওয়া গেছে" : "Keyboard element নেই");

            add("Key Generation",
                keys.length > 0 ? "OK" : "ERROR",
                "মোট Key: " + keys.length);

            if (keyboard) {
                const style = getComputedStyle(keyboard);
                add("Keyboard Visibility",
                    style.display !== "none" && style.visibility !== "hidden"
                        ? "OK" : "ERROR",
                    "Display: " + style.display +
                    ", Visibility: " + style.visibility);
            }

            const images = document.querySelectorAll("#keyboard img");
            let broken = 0;

            images.forEach(function (img) {
                if (!img.complete || img.naturalWidth === 0) broken++;
            });

            add("Key Images",
                images.length > 0 && broken === 0 ? "OK" :
                broken > 0 ? "ERROR" : "WAITING",
                "Images: " + images.length + ", Broken: " + broken);

            const bridge = typeof window.AndroidImeBridge !== "undefined";
let dictionaryTest = null;

            add("Android Bridge",
                bridge ? "OK" : "ERROR",
                bridge ? "Native Bridge পাওয়া গেছে" : "Bridge পাওয়া যায়নি");

            if (bridge) {
                const b = window.AndroidImeBridge;

                add("Typing Bridge",
                    typeof b.typeText === "function" ? "OK" : "ERROR",
                    "typeText পরীক্ষা");

                add("Translation Bridge",
                    typeof b.translate === "function" ? "OK" : "ERROR",
                    "translate পরীক্ষা");

                add("Voice Bridge",
                    typeof b.startVoiceRecognition === "function" ? "OK" : "ERROR",
                    "Voice method পরীক্ষা");

                add("Auto Translation Bridge",
                    typeof b.toggleAutoTranslation === "function" ? "OK" : "ERROR",
                    "Auto Translation method পরীক্ষা");

                try {
                    dictionaryTest = JSON.parse(b.getDictionaryDiagnostics());

                    const dictionaryOK =
                        dictionaryTest.loaded === true &&
                        dictionaryTest.wordCount > 0 &&
                        dictionaryTest.banglishToBangla === "আমি" &&
                        typeof dictionaryTest.banglaToBanglish === "string" &&
                        dictionaryTest.banglaToBanglish.length > 0;

                    add("Dictionary Engine",
                        dictionaryOK ? "OK" : "ERROR",
                        "Loaded: " + dictionaryTest.loaded +
                        ", Words: " + dictionaryTest.wordCount +
                        ", ami → " + dictionaryTest.banglishToBangla +
                        ", আমি → " + dictionaryTest.banglaToBanglish);
                } catch (error) {
                    add("Dictionary Engine", "ERROR", String(error));
                }
            } else {
                add("Typing Bridge", "ERROR", "Android Bridge নেই");
                add("Translation Bridge", "ERROR", "Android Bridge নেই");
                add("Voice Bridge", "ERROR", "Android Bridge নেই");
                add("Auto Translation Bridge", "ERROR", "Android Bridge নেই");
                add("Dictionary Engine", "WAITING", "Native পরীক্ষা প্রয়োজন");
            }

            add("Translation Button",
                document.getElementById("translateButton") ? "OK" : "ERROR",
                "translateButton পরীক্ষা");

            add("Voice Button",
                document.getElementById("voiceButton") ? "OK" : "ERROR",
                "voiceButton পরীক্ষা");

            const suggestionsFunctionOK =
                typeof window.refreshNativeSuggestions === "function";

            const suggestionsDataOK =
                dictionaryTest !== null &&
                dictionaryTest.banglaSuggestions &&
                dictionaryTest.banglaSuggestions.length > 0 &&
                dictionaryTest.banglishSuggestions &&
                dictionaryTest.banglishSuggestions.length > 0;

            add("Suggestions Function",
                suggestionsFunctionOK && suggestionsDataOK ? "OK" : "ERROR",
                "Function: " + suggestionsFunctionOK +
                ", Bangla suggestions: " +
                (dictionaryTest?.banglaSuggestions?.length || 0) +
                ", Banglish suggestions: " +
                (dictionaryTest?.banglishSuggestions?.length || 0));

            add("Translation Engine",
                "WAITING",
                "ইঞ্জিনের প্রকৃত ফলাফল পরীক্ষা করা হয়নি");

            add("Voice Recognition",
                "WAITING",
                "Native Voice চালিয়ে পরীক্ষা করতে হবে");

        }, 1500);
    }

    if (document.readyState === "loading") {
        document.addEventListener("DOMContentLoaded", start);
    } else {
        start();
    }
})();
