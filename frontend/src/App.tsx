import { useEffect, useMemo, useState } from 'react';
import {
  AlertCircle,
  CheckCircle2,
  Dices,
  Eraser,
  Loader2,
  PenTool,
  Play,
  RotateCcw,
  Sparkles,
} from 'lucide-react';
import { checkHealth, checkUniqueness, generatePuzzle, solvePuzzle } from './api';
import { HearthSketch } from './components/HearthSketch';
import { KakuroGrid } from './components/KakuroGrid';
import { PRESET_PUZZLES, createBlankGrid, gridFromPreset } from './presets';
import type { CellState, Coord, Difficulty, SolveRequest } from './types';

type BackendStatus = 'waking' | 'online' | 'offline';
type Notice = { kind: 'info' | 'success' | 'error'; text: string };

const SIZE_OPTIONS = [4, 5, 6, 7, 8, 9, 10, 12, 16];
const GEN_SIZE_OPTIONS = [4, 5, 6, 7, 8, 9, 10, 12];
const DIFFICULTY_DEFAULT_SIZE: Record<Difficulty, number> = {
  easy: 5,
  medium: 7,
  hard: 9,
};

function toSolveRequest(grid: CellState[][]): SolveRequest {
  const rows = grid.length;
  const cols = grid[0].length;
  const blackCells = [];
  const prefilled = [];

  for (let r = 0; r < rows; r++) {
    for (let c = 0; c < cols; c++) {
      const cell = grid[r][c];
      if (cell.isBlack) {
        blackCells.push({
          row: r,
          col: c,
          acrossSum: cell.acrossSum,
          downSum: cell.downSum,
        });
      } else if (cell.source === 'user' && cell.value >= 1 && cell.value <= 9) {
        prefilled.push({ row: r, col: c, value: cell.value });
      }
    }
  }

  return { rows, cols, blackCells, prefilled };
}

function getActiveRunSummary(grid: CellState[][], selected: Coord | null): string {
  if (!selected) return '—';
  const { row, col } = selected;
  const cell = grid[row]?.[col];
  if (!cell) return '—';
  if (cell.isBlack) {
    const parts = [];
    if (cell.acrossSum > 0) parts.push(`→ ${cell.acrossSum}`);
    if (cell.downSum > 0) parts.push(`↓ ${cell.downSum}`);
    return parts.length ? parts.join('  ') : 'Wall';
  }

  let hStart = col;
  while (hStart > 0 && !grid[row][hStart - 1].isBlack) hStart--;
  const hTarget = hStart > 0 ? grid[row][hStart - 1].acrossSum : 0;

  let vStart = row;
  while (vStart > 0 && !grid[vStart - 1][col].isBlack) vStart--;
  const vTarget = vStart > 0 ? grid[vStart - 1][col].downSum : 0;

  const parts = [];
  if (hTarget > 0) parts.push(`→ ${hTarget}`);
  if (vTarget > 0) parts.push(`↓ ${vTarget}`);
  return parts.length ? parts.join('  ') : '—';
}

export default function App() {
  const initialPreset = PRESET_PUZZLES[2]; // Night Folio 7x7
  const [activePresetId, setActivePresetId] = useState<string | null>(initialPreset.id);
  const [grid, setGrid] = useState<CellState[][]>(() => gridFromPreset(initialPreset));
  const [selected, setSelected] = useState<Coord | null>({ row: 1, col: 1 });
  const [mode, setMode] = useState<'play' | 'design'>('play');
  const [customSize, setCustomSize] = useState<number>(initialPreset.rows);
  const [genDifficulty, setGenDifficulty] = useState<Difficulty>('medium');
  const [genSize, setGenSize] = useState<number>(7);

  const [backendStatus, setBackendStatus] = useState<BackendStatus>('waking');
  const [busy, setBusy] = useState<'solve' | 'unique' | 'generate' | null>(null);
  const [statusLabel, setStatusLabel] = useState<string>('Ready');
  const [attempts, setAttempts] = useState<number | null>(null);
  const [elapsedMs, setElapsedMs] = useState<number | null>(null);
  const [notice, setNotice] = useState<Notice | null>(null);

  useEffect(() => {
    const controller = new AbortController();
    checkHealth(controller.signal).then((ok) => {
      setBackendStatus(ok ? 'online' : 'offline');
    });
    return () => controller.abort();
  }, []);

  const selectedCell = selected ? grid[selected.row]?.[selected.col] ?? null : null;
  const activeRunText = useMemo(() => getActiveRunSummary(grid, selected), [grid, selected]);

  function loadPreset(id: string) {
    const preset = PRESET_PUZZLES.find((p) => p.id === id);
    if (!preset) return;
    setActivePresetId(preset.id);
    setGrid(gridFromPreset(preset));
    setCustomSize(preset.rows);
    setSelected({ row: 1, col: 1 });
    setStatusLabel('Ready');
    setAttempts(null);
    setElapsedMs(null);
    setNotice(null);
  }

  function applyBlankSize(size: number) {
    setCustomSize(size);
    setActivePresetId(null);
    setGrid(createBlankGrid(size, size));
    setSelected({ row: 0, col: 1 });
    setMode('design');
    setStatusLabel('Drafting');
    setAttempts(null);
    setElapsedMs(null);
    setNotice({
      kind: 'info',
      text: 'Click cells to carve clue walls, then set across and down sums on the left.',
    });
  }

  function handleSetDigit(coord: Coord, value: number) {
    setGrid((prev) =>
      prev.map((row, r) =>
        r === coord.row
          ? row.map((cell, c) =>
              c === coord.col
                ? { ...cell, value, source: value === 0 ? 'empty' : 'user' }
                : cell
            )
          : row
      )
    );
    setStatusLabel('Editing');
  }

  function handleToggleBlack(coord: Coord) {
    setGrid((prev) =>
      prev.map((row, r) =>
        r === coord.row
          ? row.map((cell, c) =>
              c === coord.col
                ? {
                    ...cell,
                    isBlack: !cell.isBlack,
                    acrossSum: 0,
                    downSum: 0,
                    value: 0,
                    source: 'empty',
                  }
                : cell
            )
          : row
      )
    );
    setSelected(coord);
    setActivePresetId(null);
  }

  function handleUpdateClue(field: 'acrossSum' | 'downSum', raw: string) {
    if (!selected || !selectedCell?.isBlack) return;
    const parsed = raw === '' ? 0 : Math.max(0, Math.min(45, parseInt(raw, 10) || 0));
    setGrid((prev) =>
      prev.map((row, r) =>
        r === selected.row
          ? row.map((cell, c) =>
              c === selected.col ? { ...cell, [field]: parsed } : cell
            )
          : row
      )
    );
    setActivePresetId(null);
  }

  function handleClearDigits() {
    setGrid((prev) =>
      prev.map((row) =>
        row.map((cell) =>
          cell.isBlack ? cell : { ...cell, value: 0, source: 'empty' }
        )
      )
    );
    setStatusLabel('Cleared');
    setAttempts(null);
    setElapsedMs(null);
    setNotice(null);
  }

  async function handleSolve() {
    setBusy('solve');
    setNotice(null);
    try {
      const res = await solvePuzzle(toSolveRequest(grid));
      setBackendStatus('online');
      setAttempts(res.attempts);
      setElapsedMs(res.elapsedMs);

      if (res.solved && res.grid) {
        const solvedGrid = res.grid;
        setGrid((prev) =>
          prev.map((row, r) =>
            row.map((cell, c) => {
              if (cell.isBlack) return cell;
              const nextVal = solvedGrid[r][c];
              if (cell.source === 'user' && cell.value === nextVal) return cell;
              return { ...cell, value: nextVal, source: 'solved' };
            })
          )
        );
        setStatusLabel('Solved');
        setNotice({
          kind: 'success',
          text: `Solved in ${res.elapsedMs.toFixed(1)} ms across ${res.attempts.toLocaleString()} branch attempts.`,
        });
      } else if (res.aborted) {
        setStatusLabel('Limit hit');
        setNotice({
          kind: 'error',
          text: res.message ?? 'Search stopped at the attempt limit.',
        });
      } else {
        setStatusLabel('Unsolvable');
        setNotice({
          kind: 'error',
          text: res.message ?? 'No valid solution exists for these clues.',
        });
      }
    } catch (err) {
      const message = err instanceof Error ? err.message : 'Unable to reach solver API.';
      if (message.toLowerCase().includes('fetch')) setBackendStatus('offline');
      setStatusLabel('Error');
      setNotice({ kind: 'error', text: message });
    } finally {
      setBusy(null);
    }
  }

  async function handleCheckUnique() {
    setBusy('unique');
    setNotice(null);
    try {
      const res = await checkUniqueness(toSolveRequest(grid));
      setBackendStatus('online');
      setAttempts(res.attempts);
      setElapsedMs(res.elapsedMs);

      if (res.solutionsFound === 0) {
        setStatusLabel('Unsolvable');
        setNotice({ kind: 'error', text: 'Zero solutions satisfy these clues.' });
      } else if (res.unique) {
        setStatusLabel('Unique');
        setNotice({
          kind: 'success',
          text: `Confirmed unique solution (${res.elapsedMs.toFixed(1)} ms).`,
        });
      } else {
        setStatusLabel('Multiple');
        setNotice({
          kind: 'info',
          text: `Found at least ${res.solutionsFound} distinct solutions (${res.elapsedMs.toFixed(1)} ms).`,
        });
      }
    } catch (err) {
      const message = err instanceof Error ? err.message : 'Unable to reach solver API.';
      setStatusLabel('Error');
      setNotice({ kind: 'error', text: message });
    } finally {
      setBusy(null);
    }
  }

  function handleSelectDifficulty(next: Difficulty) {
    setGenDifficulty(next);
    setGenSize(DIFFICULTY_DEFAULT_SIZE[next]);
  }

  async function handleGenerate() {
    setBusy('generate');
    setNotice(null);
    try {
      const res = await generatePuzzle({
        rows: genSize,
        cols: genSize,
        difficulty: genDifficulty,
      });
      setBackendStatus('online');
      const generatedGrid: CellState[][] = Array.from({ length: res.rows }, () =>
        Array.from({ length: res.cols }, () => ({
          isBlack: false,
          acrossSum: 0,
          downSum: 0,
          value: 0,
          source: 'empty' as const,
        }))
      );
      for (const b of res.blackCells) {
        generatedGrid[b.row][b.col] = {
          isBlack: true,
          acrossSum: b.acrossSum,
          downSum: b.downSum,
          value: 0,
          source: 'empty',
        };
      }
      setActivePresetId(null);
      setGrid(generatedGrid);
      setCustomSize(res.rows);
      setMode('play');
      setSelected({ row: 1, col: 1 });
      setStatusLabel(res.unique ? 'Unique' : 'Generated');
      setAttempts(null);
      setElapsedMs(res.elapsedMs);
      setNotice({
        kind: 'success',
        text: `Generated a ${res.rows}×${res.cols} ${res.difficulty} board${
          res.unique ? ' (unique solution)' : ''
        } in ${res.elapsedMs.toFixed(0)} ms.`,
      });
    } catch (err) {
      const message = err instanceof Error ? err.message : 'Unable to reach solver API.';
      if (message.toLowerCase().includes('fetch')) setBackendStatus('offline');
      setStatusLabel('Error');
      setNotice({ kind: 'error', text: message });
    } finally {
      setBusy(null);
    }
  }

  return (
    <div className="page-shell">
      <header className="hero">
        <div>
          <span className="eyebrow-pill">
            <span className={`status-dot ${backendStatus}`} />
            {backendStatus === 'online'
              ? 'Java 21 solver connected'
              : backendStatus === 'waking'
                ? 'Checking solver backend…'
                : 'Backend offline — start Spring Boot on :8081'}
          </span>
          <h1 className="hero-title">Cross-Sums</h1>
          <p className="hero-subtitle">
            A quiet desk for Kakuro puzzles, backed by a bitmask constraint solver and exact run propagation.
          </p>
          <div className="hero-actions">
            <button
              type="button"
              className="btn btn-primary"
              onClick={handleSolve}
              disabled={busy !== null}
            >
              {busy === 'solve' ? <Loader2 size={16} className="spin" /> : <Sparkles size={16} />}
              {busy === 'solve' ? 'Solving…' : 'Solve puzzle'}
            </button>
            <a href="#desk" className="btn btn-ghost">
              Jump to grid
            </a>
          </div>
        </div>
        <div className="hero-sketch-wrap">
          <HearthSketch />
        </div>
      </header>

      <main id="desk" className="workspace">
        <aside className="rail">
          <section className="rail-section">
            <h2 className="section-label">Mode</h2>
            <div className="mode-switch">
              <button
                type="button"
                className={`mode-btn${mode === 'play' ? ' active' : ''}`}
                onClick={() => setMode('play')}
              >
                <Play size={14} /> Fill
              </button>
              <button
                type="button"
                className={`mode-btn${mode === 'design' ? ' active' : ''}`}
                onClick={() => setMode('design')}
              >
                <PenTool size={14} /> Clues
              </button>
            </div>
            <p className="mode-hint">
              {mode === 'play'
                ? 'Select any open square and type 1–9 to add fixed hints before solving.'
                : 'Click open squares to toggle clue walls, or select a wall to edit its sums.'}
            </p>
          </section>

          {mode === 'design' && selectedCell?.isBlack && (
            <section className="rail-section">
              <h2 className="section-label">
                Clue · ({selected!.row + 1}, {selected!.col + 1})
              </h2>
              <div className="clue-editor">
                <div className="clue-field">
                  <label htmlFor="across-input">Across →</label>
                  <input
                    id="across-input"
                    type="number"
                    min={0}
                    max={45}
                    value={selectedCell.acrossSum || ''}
                    placeholder="0"
                    onChange={(e) => handleUpdateClue('acrossSum', e.target.value)}
                  />
                </div>
                <div className="clue-field">
                  <label htmlFor="down-input">Down ↓</label>
                  <input
                    id="down-input"
                    type="number"
                    min={0}
                    max={45}
                    value={selectedCell.downSum || ''}
                    placeholder="0"
                    onChange={(e) => handleUpdateClue('downSum', e.target.value)}
                  />
                </div>
              </div>
            </section>
          )}

          <section className="rail-section">
            <h2 className="section-label">Generate</h2>
            <div className="difficulty-switch">
              {(['easy', 'medium', 'hard'] as Difficulty[]).map((level) => (
                <button
                  key={level}
                  type="button"
                  className={`mode-btn${genDifficulty === level ? ' active' : ''}`}
                  onClick={() => handleSelectDifficulty(level)}
                >
                  {level.charAt(0).toUpperCase() + level.slice(1)}
                </button>
              ))}
            </div>
            <div className="size-row" style={{ marginTop: '0.6rem' }}>
              <select
                className="size-select"
                value={genSize}
                onChange={(e) => setGenSize(Number(e.target.value))}
                aria-label="Generated grid size"
              >
                {GEN_SIZE_OPTIONS.map((n) => (
                  <option key={n} value={n}>
                    {n} × {n}
                  </option>
                ))}
              </select>
              <button
                type="button"
                className="btn"
                onClick={handleGenerate}
                disabled={busy !== null}
              >
                {busy === 'generate' ? <Loader2 size={14} className="spin" /> : <Dices size={14} />}
                {busy === 'generate' ? 'Making…' : 'New'}
              </button>
            </div>
          </section>

          <section className="rail-section">
            <h2 className="section-label">Studies</h2>
            <div className="preset-list">
              {PRESET_PUZZLES.map((preset) => (
                <button
                  key={preset.id}
                  type="button"
                  className={`preset-item${activePresetId === preset.id ? ' active' : ''}`}
                  onClick={() => loadPreset(preset.id)}
                >
                  <span className="preset-name">{preset.name}</span>
                  <span className="preset-meta">{preset.subtitle}</span>
                </button>
              ))}
            </div>
          </section>

          <section className="rail-section">
            <h2 className="section-label">Blank Grid</h2>
            <div className="size-row">
              <select
                className="size-select"
                value={customSize}
                onChange={(e) => setCustomSize(Number(e.target.value))}
                aria-label="Grid size"
              >
                {SIZE_OPTIONS.map((n) => (
                  <option key={n} value={n}>
                    {n} × {n}
                  </option>
                ))}
              </select>
              <button
                type="button"
                className="btn"
                onClick={() => applyBlankSize(customSize)}
              >
                New
              </button>
            </div>
          </section>

          <section className="rail-section">
            <h2 className="section-label">Actions</h2>
            <div className="rail-actions">
              <button
                type="button"
                className="btn btn-primary"
                onClick={handleSolve}
                disabled={busy !== null}
              >
                {busy === 'solve' ? <Loader2 size={15} className="spin" /> : <Sparkles size={15} />}
                {busy === 'solve' ? 'Solving…' : 'Solve'}
              </button>
              <button
                type="button"
                className="btn"
                onClick={handleCheckUnique}
                disabled={busy !== null}
              >
                {busy === 'unique' ? <Loader2 size={15} className="spin" /> : <CheckCircle2 size={15} />}
                Check uniqueness
              </button>
              <div className="rail-actions-pair">
                <button type="button" className="btn" onClick={handleClearDigits}>
                  <Eraser size={14} /> Clear
                </button>
                <button
                  type="button"
                  className="btn"
                  onClick={() => applyBlankSize(grid.length)}
                >
                  <RotateCcw size={14} /> Reset
                </button>
              </div>
            </div>
          </section>
        </aside>

        <section className="stage">
          <div className="telemetry-strip">
            <div className="telemetry-group">
              <div className="metric">
                <span className="metric-label">Status</span>
                <span
                  className={`metric-value${
                    statusLabel === 'Solved' || statusLabel === 'Unique'
                      ? ' sage'
                      : statusLabel === 'Unsolvable' || statusLabel === 'Error' || statusLabel === 'Limit hit'
                        ? ' danger'
                        : ''
                  }`}
                >
                  {statusLabel}
                </span>
              </div>
              <div className="metric">
                <span className="metric-label">Attempts</span>
                <span className="metric-value">
                  {attempts !== null ? attempts.toLocaleString() : '—'}
                </span>
              </div>
              <div className="metric">
                <span className="metric-label">Time</span>
                <span className="metric-value">
                  {elapsedMs !== null ? `${elapsedMs.toFixed(1)} ms` : '—'}
                </span>
              </div>
            </div>
            <div className="metric">
              <span className="metric-label">Selected Run</span>
              <span className="metric-value accent">{activeRunText}</span>
            </div>
          </div>

          {notice && (
            <div className={`notice-banner ${notice.kind}`} role="status">
              {notice.kind === 'error' ? (
                <AlertCircle size={16} />
              ) : notice.kind === 'success' ? (
                <CheckCircle2 size={16} />
              ) : (
                <Sparkles size={16} />
              )}
              <span>{notice.text}</span>
            </div>
          )}

          <div className="board-frame">
            <KakuroGrid
              grid={grid}
              selected={selected}
              mode={mode}
              onSelect={setSelected}
              onToggleBlack={handleToggleBlack}
              onSetDigit={handleSetDigit}
            />
          </div>

          <div className="stage-footnote">
            <span>
              Navigate with <span className="kbd">↑</span> <span className="kbd">↓</span>{' '}
              <span className="kbd">←</span> <span className="kbd">→</span> · Type{' '}
              <span className="kbd">1–9</span> to enter · <span className="kbd">Backspace</span> to clear
            </span>
            <span>
              {grid.length}×{grid[0].length} board · Cream = your input, Gold = solved
            </span>
          </div>
        </section>
      </main>

      <footer className="footer">
        <span>Cross-Sums · Bitmask MRV Kakuro Engine</span>
        <span>Spring Boot on Render · Vite + React on Vercel</span>
      </footer>
    </div>
  );
}
