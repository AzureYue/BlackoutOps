# BlackoutOps: Community Crisis & Outage Continuity System

**Track 7 — Community & Social Impact (UN SDG 11 & SDG 9)**
Built strictly for **WIX1002 Fundamentals of Programming (Chapters 1–11)** using 100% vanilla Java SE (zero external JARs, zero Java Collections Framework, zero Streams/lambdas).

---

## 1. How to Run (NetBeans or Command Line)

### Option A — NetBeans IDE
1. Create a standard **Java Application** project named `BlackoutOps` with package `blackoutops`.
2. Place all 14 `.java` files inside `src/blackoutops/`.
3. Place `data/operators.txt`, `data/incidents.txt`, and `web/dashboard.html` in the project root folder.
4. Click **Run Project** (`F6`). Both the interactive `Scanner` CLI and the local offline-safe web desk (`http://localhost:8080`) start automatically.

### Option B — Command Line (VS Code / PowerShell on Windows)
```powershell
javac -d bin (Get-ChildItem src\blackoutops\*.java | ForEach-Object { $_.FullName })
java -cp bin blackoutops.MainApp
```

- **CLI Login Accounts:** `OP01` (DutyResponder), `OP02` (DutyResponder), `CM01` (CrisisCommander).
- **Local Web Desk:** Open `http://localhost:8080` (works with Wi-Fi turned off).

## 2. Optional Online AI Setup (`config.txt`)
1. Copy `config.example.txt` to `config.txt` in the project root (excluded from Git via `.gitignore`).
2. Fill in `API_KEY`, `API_URL`, and `MODEL` (supports ILMU-GLM-5.3 / OpenAI-compatible endpoints).
3. If `config.txt` is omitted or internet is disconnected, `AIHelper.ask()` throws `AIServiceException`, and BlackoutOps switches seamlessly to its verified local offline playbooks.

## 3. Documented `.txt` File Schemas

### `data/operators.txt` (Pipe-Delimited, 5 Columns)
- `RESPONDER|staffId|name|facilityStation|shiftCode`
- `COMMANDER|staffId|name|facilityStation|clearanceLevel`

### `data/incidents.txt` (Pipe-Delimited, 10 Columns)
- `UTILITY|incId|facilityName|timestamp|description|status|baseSeverity|containmentNote|backupPowerMinutes|peopleAffected`
- `CYBER|incId|facilityName|timestamp|description|status|baseSeverity|containmentNote|affectedSystem|suspectedBreach`

### `data/ai_log.txt` & `data/recovery_handover.txt`
- `data/ai_log.txt`: Append-only audit log recording model name, PII-scrubbed prompt, and AI reply for every online advisory shown to an operator.
- `data/recovery_handover.txt`: Commander-authorized shift handover report containing a random reference token, 2D category-by-status summary matrix, containment rate, and urgency-sorted incident log.
