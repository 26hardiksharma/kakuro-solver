# Cross-Sums — Kakuro Solver & Generator

A full-stack Kakuro puzzle desk featuring a **Java 21 bitmask constraint solver**, a **randomized symmetric puzzle generator**, a **Spring Boot REST API**, and a **React + Vite + TypeScript** frontend.

**Live site:** [kakuro-solver.vercel.app](https://kakuro-solver.vercel.app)

---

## Features

### Solver Engine (`com.kakuro.engine`)
- **Precomputed bitmask lookup table** (`CombinationGenerator`) mapping `(sum, length)` for `1..45` and `1..9` to primitive `int[]` bitmasks with zero boxing overhead.
- **Constraint propagation** (`Solver.solveMRV`) with a trail-based undo stack:
  - Exact combination-to-cell bipartite matching (`canMatchSkip`) ordered smallest-domain-first with stamp-based memoization
  - Per-cell min/max sum bounds clamping
  - Naked pairs, hidden singles, and naked singles propagation to fixpoint
  - Connected-component decomposition (sorted by remaining empty cells)
  - MRV branching with active-run tie-breaking and configurable `maxAttempts` budget
- **Solution counting / uniqueness check** (`countSolutions(limit)`).
- **Random puzzle generator** (`KakuroGenerator`) producing connected, rotationally symmetric, scattered black-cell layouts (never solid divider walls) across **Easy**, **Medium**, and **Hard** difficulties (`4×4` to `12×12`).

### Web Interface (`frontend/`)
- Single-viewport, responsive desk aesthetic (matte charcoal, antique cream, hearth-gold accents) with auto-sizing grid (`ResizeObserver`).
- **Fill / Notes / Clues** modes (pencil marks via `Notes` mode or `Shift + 1–9`).
- **Valid combinations cheat-sheet** for the selected square's active across and down runs.
- **Undo / Redo** (`Ctrl+Z` / `Ctrl+Y` / `Ctrl+Shift+Z`), **Hint** (reveal one square), and **Check progress** (checks whether your current digits still lead to a valid solution).
- **Fresh Study boards** generated on every visit and click, plus custom blank grids.
- **Live quiz timer**, **attempt counter**, conflict highlighting, and **auto win detection**.

---

## Tech Stack

| Layer | Technology | Hosting |
| --- | --- | --- |
| Solver Engine | Java 21, bitmasks, MRV + constraint propagation | — |
| Backend API | Spring Boot 3.4.3, Maven, JUnit 5, Docker | Render |
| Frontend | React 18, Vite 6, TypeScript, Lucide Icons | Vercel |

---

## Project Structure

```text
.
├── backend/
│   ├── Dockerfile
│   ├── pom.xml
│   └── src/
│       ├── main/java/com/kakuro/
│       │   ├── KakuroApplication.java
│       │   ├── engine/          # Board, Cell, CombinationGenerator, Run, Solver, KakuroGenerator
│       │   └── api/             # KakuroController, KakuroService, CorsConfig, dto/
│       ├── main/resources/
│       │   └── application.properties
│       └── test/java/com/kakuro/
│           ├── engine/KakuroEngineTest.java
│           └── api/KakuroControllerTest.java
└── frontend/
    ├── vercel.json
    ├── vite.config.ts
    └── src/
        ├── App.tsx
        ├── api.ts
        ├── kakuroUtils.ts
        ├── presets.ts
        ├── types.ts
        ├── index.css
        └── components/
            ├── KakuroGrid.tsx
            └── HearthSketch.tsx
```

---

## API Reference

| Method | Endpoint | Description |
| --- | --- | --- |
| `GET` | `/api/health` | Health check (`{"status":"ok"}`) |
| `POST` | `/api/solve` | Solves a board with optional `prefilled` digits and `maxAttempts` |
| `POST` | `/api/check-unique` | Checks whether a board has `0`, `1` (unique), or `2+` solutions |
| `POST` | `/api/generate` | Generates a random Kakuro board (`rows`, `cols`, `difficulty`: `easy`/`medium`/`hard`) |

### Example Request (`POST /api/generate`)

```json
{
  "rows": 7,
  "cols": 7,
  "difficulty": "medium"
}
```

### Example Request (`POST /api/solve`)

```json
{
  "rows": 3,
  "cols": 3,
  "blackCells": [
    { "row": 0, "col": 0, "acrossSum": 0, "downSum": 0 },
    { "row": 0, "col": 1, "acrossSum": 0, "downSum": 3 },
    { "row": 0, "col": 2, "acrossSum": 0, "downSum": 4 },
    { "row": 1, "col": 0, "acrossSum": 4, "downSum": 0 },
    { "row": 2, "col": 0, "acrossSum": 3, "downSum": 0 }
  ],
  "prefilled": []
}
```

---

## Local Development

### Backend
Requires Java 21+ and Maven 3.9+. Runs on port `8081` locally (configurable via `PORT`).

```powershell
cd backend
mvn spring-boot:run
```

### Frontend
Requires Node.js 18+. Runs on `http://localhost:5173` and proxies `/api` to `http://localhost:8081`.

```powershell
cd frontend
npm install
npm run dev
```

---

## Testing & Build

```powershell
# Backend unit & MockMvc API tests (15 tests)
cd backend
mvn test

# Frontend TypeScript check & production build
cd frontend
npm run build
```

---

## Deployment

### Render (`backend/`)
- **Runtime:** Docker (`./Dockerfile`)
- **Root Directory:** `backend`
- **Health Check Path:** `/api/health`
- **Environment Variable:** `ALLOWED_ORIGINS` (defaults to `http://localhost:5173,http://127.0.0.1:5173,https://*.vercel.app`)

### Vercel (`frontend/`)
- **Root Directory:** `frontend`
- **Framework Preset:** Vite (`npm run build` → `dist`)
- **Environment Variable:** `VITE_API_URL` set to your Render backend root URL (no trailing slash or `/api`)
