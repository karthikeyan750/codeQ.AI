# ⚡ CodeQ.AI — Code Quality Intelligence Platform

AI-powered static code analysis with live JVM health monitoring.

---

## 🚀 What's New in This Version

| Feature | Details |
|---|---|
| 🤖 **Real AI Suggestions** | Google Gemini 1.5 Flash reviews your code and gives specific, file-level suggestions |
| 📊 **Live JVM Stats** | Heap used/free/max, CPU cores, uptime, JVM version — pulled live from the running JVM |
| 💀 **Better Dead Code Detection** | Skips constructors, `main()`, `@Override`, Spring hooks — far fewer false positives |
| ♻️ **Better Duplicate Detection** | Near-duplicate detection (≥90% similarity), string/number normalization, ignores trivial methods |
| ✅ **Rebranded** | Package `com.codeqai.analyzer`, artifact `codeqai-analyzer`, new UI |

---

## ⚙️ Setup Instructions

### 1. Get a Free Gemini API Key

1. Go to → https://aistudio.google.com/app/apikey
2. Sign in with your Google account
3. Click **"Create API key"**
4. Copy the key

### 2. Configure application.properties

Open `src/main/resources/application.properties` and fill in:

```properties
# Your Gemini key (FREE)
gemini.api.key=YOUR_GEMINI_API_KEY_HERE

# Your MySQL password
spring.datasource.password=YOUR_DB_PASSWORD
```

### 3. Create the Database

```sql
CREATE DATABASE codeqaidb;
```

### 4. Build & Run

```bash
mvn clean install
mvn spring-boot:run
```

Then open: **http://localhost:9090**

---

## 📁 Project Structure

```
com.codeqai.analyzer
├── CodeQAIApplication.java          ← Main entry point
├── controller/
│   └── FileController.java          ← REST endpoints
├── service/
│   ├── FileAnalysisService.java     ← Core analysis engine
│   ├── GeminiService.java           ← Gemini AI integration ✨ NEW
│   └── JvmStatsService.java         ← Live JVM stats ✨ NEW
├── dto/
│   └── FileReportDTO.java           ← Response object (includes JVM fields)
├── entity/
│   └── FileReport.java              ← DB entity
├── repository/
│   └── FileReportRepository.java
└── exception/
    └── GlobalExceptionHandler.java
```

---

## 🔌 API Endpoints

| Method | Endpoint | Description |
|---|---|---|
| `POST` | `/api/upload` | Upload ZIP → full analysis |
| `GET` | `/api/reanalyze` | Re-run analysis on current project |
| `POST` | `/api/delete` | Delete selected files |
| `GET` | `/api/file-content?path=...` | Get file source code |
| `GET` | `/api/jvm-stats` | Live JVM memory stats only |
| `GET` | `/api/hello` | Health check |
| `GET` | `/actuator/health` | Spring Boot health |
| `GET` | `/actuator/metrics` | Full JVM metrics |

---

## 🧠 How the AI Works

`GeminiService` sends each Java file (up to 5 largest files) to Gemini 1.5 Flash with a structured prompt asking for 3–5 specific code review points. It also sends a project-level summary for architecture suggestions.

Gemini API is **free** for personal/student use under Google AI Studio limits.
