# QR Safe — QuishGuard Sentinel

![Java](https://img.shields.io/badge/Java-17%20%2F%2021-orange?style=flat-square&logo=openjdk)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.2.0-brightgreen?style=flat-square&logo=springboot)
![React](https://img.shields.io/badge/React-19-61DAFB?style=flat-square&logo=react)
![Vite](https://img.shields.io/badge/Vite-8-646CFF?style=flat-square&logo=vite)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-15%2B-336791?style=flat-square&logo=postgresql)
![Docker](https://img.shields.io/badge/Docker-Ready-2496ED?style=flat-square&logo=docker)

**QR Safe (QuishGuard Sentinel)** is a full-stack, real-time QR code phishing (*quishing*) interception and threat-analysis platform. Users can upload QR images or multi-page PDF documents to extract embedded URLs and evaluate them through a multi-layer detection pipeline combining static lexical heuristics, a Smile Random Forest ML classifier, and parallel threat-intelligence lookups.

---

## Key Features

- **Multi-Format QR Extraction**
  - **Images (`PNG`, `JPG`, etc.):** Pure-Java multi-scale (`0.75×`, `1.0×`, `1.5×`, `2.0×`) and multi-rotation (`0°`, `90°`, `180°`, `270°`) preprocessing with separable Gaussian adaptive thresholding and CLAHE contrast normalization, decoded via **ZXing `GenericMultipleBarcodeReader`**.
  - **PDF Documents:** Page-by-page rendering at `300 DPI` using **Apache PDFBox 3.0** (up to 50 pages, with PDF OpenAction JavaScript disabled for safety).
- **Two-Layer URL Threat Engine**
  - **Layer 1 (Synchronous):** Static lexical & SSL checks (`50%` weight) + **Smile 3.0.1 Random Forest** trained on 13 URL lexical features (`30%` weight).
  - **Layer 2 (Parallel via `CompletableFuture`):** **Google Safe Browsing**, **VirusTotal**, and **RDAP** domain-age lookups (`20%` weight).
  - **Verdict Scoring (`0–100`):**
    - `0–33`: `SAFE`
    - `34–65`: `SUSPICIOUS`
    - `66–100`: `DANGEROUS`
- **Security, Reporting & History**
  - Stateless **JWT** authentication (`access` + `refresh` tokens) with BCrypt password hashing.
  - **Bucket4j** IP/user rate limiting and **Apache Tika** MIME validation.
  - Downloadable **iText 7** PDF threat analysis reports (`/api/scan/{sessionId}/report`) and scan history tracking.
  - **Flyway** versioned PostgreSQL schema (`V1`–`V9` migrations applied automatically on startup).

---

## Architecture Overview

```text
┌─────────────────────┐        HTTPS / REST        ┌───────────────────────────────────────────┐
│   React + Vite UI   │ ─────────────────────────▶ │       Spring Boot 3.2 REST API (:8080)    │
│   Tailwind + Axios  │                            │                                           │
└─────────────────────┘                            │  1. FileValidation (Tika + size/MIME)     │
                                                   │  2. ImagePreprocessor (Gaussian + CLAHE)  │
                                                   │  3. QrDecoderService (ZXing multi-QR)     │
                                                   │  4. UrlAnalysisOrchestrator:              │
                                                   │     ├─ Layer 1: Static + Smile RF Model   │
                                                   │     └─ Layer 2: GSB + VirusTotal + RDAP   │
                                                   │  5. ReportService (iText 7 PDF)           │
                                                   └─────────────────────┬─────────────────────┘
                                                                         │ JDBC + Flyway
                                                                         ▼
                                                   ┌───────────────────────────────────────────┐
                                                   │        PostgreSQL Database (quishguard)   │
                                                   └───────────────────────────────────────────┘
```

---

## Tech Stack

| Layer | Technologies |
| :--- | :--- |
| **Backend** | Java 17+, Spring Boot 3.2.0 (Web, Security, Data JPA, Validation, WebFlux, Actuator), Flyway, JJWT 0.12.3, Bucket4j |
| **QR & Document Processing** | ZXing 3.5.3, Apache PDFBox 3.0.1, Apache Tika 2.9.1, imgscalr 4.2, iText 7.2.5 |
| **Machine Learning** | Smile Core 3.0.1 (`RandomForest` on 13 URL lexical features) |
| **Frontend** | React 19, Vite 8, Tailwind CSS 3, React Router 7, Zustand 5, Axios, Lucide Icons, React Dropzone |
| **Database** | PostgreSQL (`quishguard`) |
| **Deployment** | Multi-stage Docker (`maven:3.9.9-eclipse-temurin-21` → `eclipse-temurin:21-jre`), Render Blueprint (`render.yaml`) |

---

## Project Structure

```text
quishguard-sentinel/
├── pom.xml                                  # Parent Maven POM
├── Dockerfile                               # Multi-stage Docker build for backend
├── docker-entrypoint.sh                     # Parses DATABASE_URL and launches Spring Boot
├── render.yaml                              # 1-click Render Blueprint (DB + Backend + Frontend)
├── models/
│   └── url_classifier.model                 # Pre-trained Smile Random Forest model
├── backend/
│   ├── pom.xml                              # Backend Maven module
│   └── src/main/
│       ├── java/com/quishguard/sentinel/    # Controllers, services, ML/QR pipeline, security
│       └── resources/
│           ├── application.yml              # Server, datasource, JWT, API keys, CORS config
│           └── db/migration/V1..V9*.sql     # Flyway PostgreSQL migrations
└── frontend/
    ├── package.json
    ├── vite.config.js
    ├── tailwind.config.js
    └── src/
        ├── api/axiosInstance.js             # Axios client + JWT refresh interceptor
        ├── components/                      # Navbar, ProtectedRoute
        ├── pages/                           # HomePage, ScanResultPage, HistoryPage, LoginPage, RegisterPage
        └── store/authStore.js               # Zustand auth state
```

---

## Local Development Setup

### Prerequisites
Install the following tools on your machine:
- **JDK 17+** (tested with JDK 21)
- **Apache Maven 3.9+**
- **Node.js 18+** & **npm**
- **PostgreSQL** running on `localhost:5432`

### 1. Create the Database
```sql
CREATE DATABASE quishguard;
```
*(Flyway runs migrations `V1`–`V9` automatically when the backend starts.)*

### 2. Configure Secrets (`.env.local`)
Create a `.env.local` file in the repository root (ignored by `.gitignore`, never commit it):
```env
JWT_SECRET=your-long-random-base64-secret
GOOGLE_SAFE_BROWSING_API_KEY=your-google-safe-browsing-key
VIRUSTOTAL_API_KEY=your-virustotal-key
```

### 3. Build & Run the Backend (Port `8080`)
> **Note:** Always start the backend from the **project root directory** so `models/url_classifier.model` resolves correctly.

```powershell
# Build backend JAR
mvn clean package -DskipTests
```

**Windows PowerShell:**
```powershell
Get-Content .env.local | ForEach-Object {
  if ($_ -match '^([^#=]+)=(.*)$') {
    [Environment]::SetEnvironmentVariable($matches[1].Trim(), $matches[2].Trim(), 'Process')
  }
}
$env:SPRING_DATASOURCE_PASSWORD = "<YOUR_POSTGRES_PASSWORD>"
java -jar backend\target\quishguard-backend-1.0.jar
```

**macOS / Linux (`bash` / `zsh`):**
```bash
set -a; source .env.local; set +a
export SPRING_DATASOURCE_PASSWORD="<YOUR_POSTGRES_PASSWORD>"
java -jar backend/target/quishguard-backend-1.0.jar
```

### 4. Install & Run the Frontend (Port `5173`)
```powershell
cd frontend
npm install
npm run dev
```

Open **`http://localhost:5173/`** in your browser and verify backend health at **`http://localhost:8080/actuator/health`** (`{"status":"UP"}`).

---

## Environment Variables

| Variable | Default | Description |
| :--- | :--- | :--- |
| `PORT` | `8080` | Backend HTTP port |
| `SPRING_DATASOURCE_URL` | `jdbc:postgresql://localhost:5432/quishguard` | PostgreSQL JDBC URL |
| `SPRING_DATASOURCE_USERNAME` | `postgres` | PostgreSQL username |
| `SPRING_DATASOURCE_PASSWORD` | `postgres` | PostgreSQL password |
| `DATABASE_URL` | — | Optional `postgres://` or `postgresql://` URI (auto-converted by `docker-entrypoint.sh`) |
| `JWT_SECRET` | `CHANGE_ME_IN_LOCAL_ENV` | Secret used to sign JWT access/refresh tokens |
| `GOOGLE_SAFE_BROWSING_API_KEY` | `NOT_SET` | Google Safe Browsing Lookup API key |
| `VIRUSTOTAL_API_KEY` | `NOT_SET` | VirusTotal API v3 key |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:5173,http://localhost:3000` | Comma-separated allowed CORS origins |
| `CORS_ALLOWED_ORIGIN_PATTERNS` | *(empty)* | Comma-separated wildcard CORS origin patterns (e.g., `https://*.onrender.com`) |
| `VITE_API_BASE_URL` | `http://localhost:8080` | Frontend build-time backend URL |

---

## Key API Endpoints

| Method | Endpoint | Auth | Description |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/auth/register` | Public | Register a new user account |
| `POST` | `/api/auth/login` | Public | Authenticate and receive JWT tokens |
| `POST` | `/api/auth/refresh` | Public | Refresh expired access token |
| `POST` | `/api/scan/upload` | Public / JWT | Upload an image (or PDF when authenticated) for QR threat scanning |
| `POST` | `/api/scan/desktop` | Public | Direct URL threat analysis |
| `GET` | `/api/scan/{sessionId}` | Public | Retrieve scan session details |
| `GET` | `/api/scan/{sessionId}/report` | Public | Download iText 7 PDF analysis report |
| `GET` | `/api/scan/history` | Public / JWT | Fetch recent scan history |
| `GET` | `/actuator/health` | Public | Service health check |

---

## Cloud Deployment (Render Blueprint)

This repository includes `render.yaml` and `Dockerfile` for 1-click deployment on Render:

1. Push the repository to GitHub (`.env.local`, `backend/target/`, and `frontend/node_modules/` are excluded by `.gitignore`).
2. In the **Render Dashboard**, select **New + → Blueprint** and connect your GitHub repo.
3. Render automatically provisions:
   - `quishguard-db` (PostgreSQL)
   - `quishguard-backend` (Docker Web Service)
   - `quishguard-frontend` (Static Site with SPA rewrite `/* → /index.html`)
4. Enter your `GOOGLE_SAFE_BROWSING_API_KEY` and `VIRUSTOTAL_API_KEY` values when prompted and click **Deploy Blueprint**.

---

## Sharing the Project Manually

If sending the project folder directly (instead of via Git):
- **Exclude:** `frontend/node_modules/`, `frontend/dist/`, and `backend/target/` (rebuilt via `npm install` and `mvn clean package -DskipTests`).
- **Include:** Everything else listed in **Project Structure**, plus a `.env.local` if sharing credentials privately.
