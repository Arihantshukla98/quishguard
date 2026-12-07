# QR Safe (QuishGuard Sentinel) — Setup, File List & Run Guide

## 1. Software to Install

On a new machine, install the following before running the project:

1. **Java Development Kit (JDK) 17 or newer** (tested with JDK 21)
2. **Apache Maven 3.9+** (required to build the backend JAR from source)
3. **Node.js 18+ & npm** (tested with Node.js v22.19.0)
4. **PostgreSQL** (running on `localhost:5432`)

---

## 2. Project File List (What to Send vs. What to Exclude)

### Include these files and folders when sending the project:
- `pom.xml` — Parent Maven configuration
- `README.md` — This setup & run guide
- `.gitignore` — Git ignore rules
- `models/url_classifier.model` — Pre-trained Smile Random Forest URL classifier model
- `backend/pom.xml` — Backend Maven dependencies & build config
- `backend/src/main/resources/application.yml` — Spring Boot config (port `8080`, DB, JWT, API keys, model path)
- `backend/src/main/resources/db/migration/V1__create_users.sql` through `V9__create_quishdb_dataset.sql` — Flyway database migrations (auto-applied on startup)
- `backend/src/main/java/com/quishguard/sentinel/` — Backend Java source (`QuishguardSentinelApplication`, `analysis/`, `config/`, `controller/`, `dto/`, `entity/`, `exception/`, `pipeline/`, `repository/`, `service/`, `util/`)
- `frontend/package.json` & `frontend/package-lock.json` — Frontend dependencies & scripts
- `frontend/index.html` — Frontend HTML entry
- `frontend/vite.config.js`, `frontend/tailwind.config.js`, `frontend/postcss.config.js`, `frontend/eslint.config.js` — Frontend tooling configs
- `frontend/src/` — React source (`App.jsx`, `main.jsx`, `index.css`, `api/axiosInstance.js`, `components/`, `pages/`, `store/`)

### Exclude these generated folders when zipping/sending (to keep size small):
- `frontend/node_modules/` — Reinstalled via `npm install`
- `backend/target/` — Rebuilt via `mvn package -DskipTests`

### Environment secrets (`.env.local`):
- Do **not** commit `.env.local` to public repositories. If sharing privately with a teammate, provide a `.env.local` file in the project root (or have them create one) with:
  ```env
  JWT_SECRET=<your-base64-or-long-random-secret>
  GOOGLE_SAFE_BROWSING_API_KEY=<your-google-safe-browsing-key>
  VIRUSTOTAL_API_KEY=<your-virustotal-key>
  ```

---

## 3. One-Time Setup on the New Machine

### Step 1: Create the PostgreSQL database
Create a database named `quishguard` in PostgreSQL (default host/port in `backend/src/main/resources/application.yml` is `localhost:5432`, username `postgres`):

```sql
CREATE DATABASE quishguard;
```

*(Flyway automatically creates all 9 tables on the first backend startup.)*

### Step 2: Install frontend dependencies
From the project root:

```powershell
cd frontend
npm install
cd ..
```

### Step 3: Build the backend JAR
From the project root:

```powershell
mvn clean package -DskipTests
```

This creates the runnable JAR at `backend/target/quishguard-backend-1.0.jar`.

---

## 4. How to Run the Project

> **Important:** Always launch the backend from the **project root directory** (`quishguard-sentinel/`), because `application.yml` resolves `model.path: models/url_classifier.model` relative to the working directory. Also note that Spring Boot does not auto-load `.env.local`, so load `.env.local` and `SPRING_DATASOURCE_PASSWORD` into the shell before starting the JAR.

### Terminal 1 — Start Backend (Port `8080`)

**Windows PowerShell:**
```powershell
# Load .env.local variables into the current shell session
Get-Content .env.local | ForEach-Object {
  if ($_ -match '^([^#=]+)=(.*)$') {
    [Environment]::SetEnvironmentVariable($matches[1].Trim(), $matches[2].Trim(), 'Process')
  }
}

# Set your PostgreSQL password for user "postgres" (if different from "postgres")
$env:SPRING_DATASOURCE_PASSWORD = "<YOUR_POSTGRES_PASSWORD>"

# Run the backend
java -jar backend\target\quishguard-backend-1.0.jar
```

**macOS / Linux (bash/zsh):**
```bash
set -a
source .env.local
set +a
export SPRING_DATASOURCE_PASSWORD="<YOUR_POSTGRES_PASSWORD>"
java -jar backend/target/quishguard-backend-1.0.jar
```

### Terminal 2 — Start Frontend (Port `5173`)

```powershell
cd frontend
npm run dev
```

*(Optional: If the backend runs on a non-default host/port, set `VITE_API_BASE_URL` in `frontend/.env.local`; otherwise `frontend/src/api/axiosInstance.js` defaults to `http://localhost:8080`.)*

---

## 5. Verify Everything Works

- **Web App:** Open `http://localhost:5173/` in your browser.
- **Backend Health Check:** Open or curl `http://localhost:8080/actuator/health` → should return `{"status":"UP"}`.

---

## 6. Push to GitHub & Deploy (Render)

### Push to GitHub
1. Create a new empty repository on GitHub (do **not** add README/gitignore).
2. Add the remote and push from the project root:
   ```powershell
   git remote add origin https://github.com/<YOUR_USERNAME>/<YOUR_REPO>.git
   git push -u origin main
   ```
   *(`.env.local` is ignored via `.gitignore` and will not be pushed.)*

### Deploy with Render (Blueprint — 1-Click)
1. Go to [Render Dashboard](https://dashboard.render.com/) → **New +** → **Blueprint**.
2. Connect your GitHub repository (`render.yaml` is detected automatically and provisions `quishguard-db`, `quishguard-backend`, and `quishguard-frontend`).
3. When prompted for unsynced secrets on `quishguard-backend`, paste:
   - `GOOGLE_SAFE_BROWSING_API_KEY`
   - `VIRUSTOTAL_API_KEY`
4. Click **Apply** and wait for all 3 services to finish deploying.

