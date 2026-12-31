import { useEffect, useMemo, useRef, useState } from 'react';
import {
  AlertCircle,
  CheckCircle2,
  Dices,
  Eraser,
  Lightbulb,
  Loader2,
  PenTool,
  Pencil,
  Play,
  Redo2,
  RotateCcw,
  Sparkles,
  Undo2,
} from 'lucide-react';
import { generatePuzzle, solvePuzzle } from './api';
import { HearthSketch } from './components/HearthSketch';
import { KakuroGrid, type EditorMode } from './components/KakuroGrid';
import {
  cloneGrid,
  getActiveRuns,
  getValidCombinations,
  isBoardSolved,
  type RunSummary,
} from './kakuroUtils';
import { PRESET_PUZZLES, STUDY_SPECS, createBlankGrid, gridFromPreset } from './presets';
import type { CellState, Coord, Difficulty, GenerateResponse, SolveRequest } from './types';

type Notice = { kind: 'info' | 'success' | 'error'; text: string };

const SIZE_OPTIONS = [4, 5, 6, 7, 8, 9, 10, 12, 16];
const GEN_SIZE_OPTIONS = [4, 5, 6, 7, 8, 9, 10, 12];
const MAX_HISTORY = 100;
const DIFFICULTY_DEFAULT_SIZE: Record<Difficulty, number> = {
  easy: 5,
  medium: 7,
  hard: 9,
};

function formatTimer(totalSeconds: number): string {
  const hrs = Math.floor(totalSeconds / 3600);
  const mins = Math.floor((totalSeconds % 3600) / 60);
  const secs = totalSeconds % 60;
  const pad = (n: number) => String(n).padStart(2, '0');
  return hrs > 0 ? `${hrs}:${pad(mins)}:${pad(secs)}` : `${pad(mins)}:${pad(secs)}`;
}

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

function formatRunCombos(run: RunSummary | null): { label: string; text: string } | null {
  if (!run) return null;
  const arrow = run.direction === 'across' ? '→' : '↓';
  const remaining = run.targetSum - run.currentSum;
  if (run.emptyCells === 0) {
    return {
      label: `${arrow} ${run.targetSum}`,
      text: remaining === 0 ? 'complete' : `off by ${remaining > 0 ? `-${remaining}` : `+${-remaining}`}`,
    };
  }
  if (remaining <= 0) {
    return {
      label: `${arrow} ${run.targetSum} (${run.emptyCells} left)`,
      text: 'sum exceeded',
    };
  }
  const { combos, total } = getValidCombinations(remaining, run.emptyCells, run.usedMask, 6);
  if (total === 0) {
    return {
      label: `${arrow} ${remaining} (${run.emptyCells})`,
      text: 'no valid combo',
    };
  }
  const suffix = total > combos.length ? ` +${total - combos.length} more` : '';
  return {
    label: `${arrow} ${remaining} (${run.emptyCells}):`,
    text: `${combos.join(' · ')}${suffix}`,
  };
}

function gridFromGenerated(res: GenerateResponse): CellState[][] {
  const generatedGrid: CellState[][] = Array.from({ length: res.rows }, () =>
    Array.from({ length: res.cols }, () => ({
      isBlack: false,
      acrossSum: 0,
      downSum: 0,
      value: 0,
      source: 'empty' as const,
      notes: 0,
    }))
  );
  for (const b of res.blackCells) {
    generatedGrid[b.row][b.col] = {
      isBlack: true,
      acrossSum: b.acrossSum,
      downSum: b.downSum,
      value: 0,
      source: 'empty',
      notes: 0,
    };
  }
  return generatedGrid;
}

export default function App() {
  const initialPreset = PRESET_PUZZLES[2]; // Night Folio 7x7 fallback while fresh board loads
  const userTouchedRef = useRef(false);
  const [activePresetId, setActivePresetId] = useState<string | null>('studio-7');
  const [loadingStudyId, setLoadingStudyId] = useState<string | null>(null);
  const [grid, setGrid] = useState<CellState[][]>(() => gridFromPreset(initialPreset));
  const [past, setPast] = useState<CellState[][][]>([]);
  const [future, setFuture] = useState<CellState[][][]>([]);
  const [selected, setSelected] = useState<Coord | null>({ row: 1, col: 1 });
  const [mode, setMode] = useState<EditorMode>('play');
  const [customSize, setCustomSize] = useState<number>(initialPreset.rows);
  const [genDifficulty, setGenDifficulty] = useState<Difficulty>('medium');
  const [genSize, setGenSize] = useState<number>(7);

  const [busy, setBusy] = useState<'solve' | 'check' | 'hint' | 'generate' | null>(null);
  const [statusLabel, setStatusLabel] = useState<string>('Ready');
  const [quizAttempts, setQuizAttempts] = useState<number>(0);
  const [secondsElapsed, setSecondsElapsed] = useState<number>(0);
  const [timerRunning, setTimerRunning] = useState<boolean>(true);
  const [notice, setNotice] = useState<Notice | null>(null);

  useEffect(() => {
    if (!timerRunning) return;
    const id = window.setInterval(() => {
      setSecondsElapsed((s) => s + 1);
    }, 1000);
    return () => window.clearInterval(id);
  }, [timerRunning]);

  // Fetch a fresh Night Folio (7x7 medium) board on every page visit.
  useEffect(() => {
    let cancelled = false;
    generatePuzzle({ rows: 7, cols: 7, difficulty: 'medium' })
      .then((res) => {
        if (cancelled || userTouchedRef.current) return;
        setActivePresetId('studio-7');
        setGrid(gridFromGenerated(res));
        clearHistory();
        setCustomSize(res.rows);
        setSelected({ row: 1, col: 1 });
        setMode('play');
        setStatusLabel('Ready');
        resetQuizStats(true);
      })
      .catch(() => {
        // Keep the fallback preset silently if the backend is waking or unreachable.
      });
    return () => {
      cancelled = true;
    };
  }, []);

  // Global Undo / Redo shortcuts (Ctrl+Z, Ctrl+Y, Ctrl+Shift+Z)
  useEffect(() => {
    function onKey(e: KeyboardEvent) {
      if (!(e.ctrlKey || e.metaKey)) return;
      const target = e.target as HTMLElement | null;
      if (target && (target.tagName === 'INPUT' || target.tagName === 'SELECT')) return;

      const key = e.key.toLowerCase();
      if (key === 'z' && !e.shiftKey) {
        e.preventDefault();
        handleUndo();
      } else if (key === 'y' || (key === 'z' && e.shiftKey)) {
        e.preventDefault();
        handleRedo();
      }
    }
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  });

  const selectedCell = selected ? grid[selected.row]?.[selected.col] ?? null : null;
  const activeRuns = useMemo(() => getActiveRuns(grid, selected), [grid, selected]);
  const acrossCombo = useMemo(() => formatRunCombos(activeRuns.across), [activeRuns.across]);
  const downCombo = useMemo(() => formatRunCombos(activeRuns.down), [activeRuns.down]);

  const activeRunText = useMemo(() => {
    if (!selectedCell) return '—';
    if (selectedCell.isBlack) {
      const parts = [];
      if (selectedCell.acrossSum > 0) parts.push(`→ ${selectedCell.acrossSum}`);
      if (selectedCell.downSum > 0) parts.push(`↓ ${selectedCell.downSum}`);
      return parts.length ? parts.join('  ') : 'Wall';
    }
    const parts = [];
    if (activeRuns.across) parts.push(`→ ${activeRuns.across.targetSum}`);
    if (activeRuns.down) parts.push(`↓ ${activeRuns.down.targetSum}`);
    return parts.length ? parts.join('  ') : '—';
  }, [selectedCell, activeRuns]);

  function commitGrid(next: CellState[][]) {
    setPast((p) => [...p.slice(-(MAX_HISTORY - 1)), cloneGrid(grid)]);
    setFuture([]);
    setGrid(next);
  }

  function clearHistory() {
    setPast([]);
    setFuture([]);
  }

  function handleUndo() {
    if (past.length === 0) return;
    const previous = past[past.length - 1];
    setPast((p) => p.slice(0, -1));
    setFuture((f) => [cloneGrid(grid), ...f.slice(0, MAX_HISTORY - 1)]);
    setGrid(previous);
    setStatusLabel('Undone');
  }

  function handleRedo() {
    if (future.length === 0) return;
    const next = future[0];
    setFuture((f) => f.slice(1));
    setPast((p) => [...p.slice(-(MAX_HISTORY - 1)), cloneGrid(grid)]);
    setGrid(next);
    setStatusLabel('Redone');
  }

  function resetQuizStats(running = true) {
    setQuizAttempts(0);
    setSecondsElapsed(0);
    setTimerRunning(running);
  }

  function checkAndCelebrateWin(nextGrid: CellState[][], nextAttempts: number) {
    if (isBoardSolved(nextGrid)) {
      setTimerRunning(false);
      setStatusLabel('Completed');
      setNotice({
        kind: 'success',
        text: `Puzzle complete! Finished in ${formatTimer(secondsElapsed)} with ${nextAttempts} attempts.`,
      });
      return true;
    }
    return false;
  }

  async function loadStudy(id: string) {
    const spec = STUDY_SPECS.find((s) => s.id === id);
    if (!spec) return;
    userTouchedRef.current = true;
    setLoadingStudyId(id);
    setBusy('generate');
    setNotice(null);
    try {
      const res = await generatePuzzle({
        rows: spec.rows,
        cols: spec.cols,
        difficulty: spec.difficulty,
      });
      setActivePresetId(spec.id);
      setGrid(gridFromGenerated(res));
      clearHistory();
      setCustomSize(res.rows);
      setSelected({ row: 1, col: 1 });
      setMode('play');
      setStatusLabel('Ready');
      resetQuizStats(true);
      setNotice({
        kind: 'success',
        text: `Fresh ${spec.name} (${res.rows}×${res.cols} ${res.difficulty}${
          res.unique ? ', unique' : ''
        }).`,
      });
    } catch (err) {
      const fallback = PRESET_PUZZLES.find((p) => p.id === id);
      if (fallback) {
        setActivePresetId(fallback.id);
        setGrid(gridFromPreset(fallback));
        clearHistory();
        setCustomSize(fallback.rows);
        setSelected({ row: 1, col: 1 });
        setMode('play');
        setStatusLabel('Ready');
        resetQuizStats(true);
      } else {
        const message = err instanceof Error ? err.message : 'Unable to generate study.';
        setStatusLabel('Error');
        setNotice({ kind: 'error', text: message });
      }
    } finally {
      setLoadingStudyId(null);
      setBusy(null);
    }
  }

  function applyBlankSize(size: number) {
    userTouchedRef.current = true;
    setCustomSize(size);
    setActivePresetId(null);
    setGrid(createBlankGrid(size, size));
    clearHistory();
    setSelected({ row: 0, col: 1 });
    setMode('design');
    setStatusLabel('Drafting');
    resetQuizStats(false);
    setNotice({
      kind: 'info',
      text: 'Click squares to carve clue walls, then set sums on the right.',
    });
  }

  function handleSetDigit(coord: Coord, value: number) {
    userTouchedRef.current = true;
    const current = grid[coord.row]?.[coord.col]?.value ?? 0;
    const nextGrid = grid.map((row, r) =>
      r === coord.row
        ? row.map((cell, c) =>
            c === coord.col
              ? {
                  ...cell,
                  value,
                  source: value === 0 ? ('empty' as const) : ('user' as const),
                  notes: value === 0 ? cell.notes : 0,
                }
              : cell
          )
        : row
    );
    commitGrid(nextGrid);

    const nextAttempts = value !== 0 && value !== current ? quizAttempts + 1 : quizAttempts;
    if (value !== 0 && value !== current) {
      setQuizAttempts(nextAttempts);
      if (!timerRunning) setTimerRunning(true);
    }

    if (!checkAndCelebrateWin(nextGrid, nextAttempts)) {
      setStatusLabel('In progress');
      if (notice?.kind === 'success') setNotice(null);
    }
  }

  function handleToggleNote(coord: Coord, digit: number) {
    const cell = grid[coord.row]?.[coord.col];
    if (!cell || cell.isBlack || cell.value > 0) return;
    const bit = 1 << digit;
    const nextNotes = (cell.notes ?? 0) ^ bit;
    const nextGrid = grid.map((row, r) =>
      r === coord.row
        ? row.map((c, colIdx) =>
            colIdx === coord.col ? { ...c, notes: nextNotes } : c
          )
        : row
    );
    commitGrid(nextGrid);
  }

  function handleToggleBlack(coord: Coord) {
    const nextGrid = grid.map((row, r) =>
      r === coord.row
        ? row.map((cell, c) =>
            c === coord.col
              ? {
                  ...cell,
                  isBlack: !cell.isBlack,
                  acrossSum: 0,
                  downSum: 0,
                  value: 0,
                  source: 'empty' as const,
                  notes: 0,
                }
              : cell
          )
        : row
    );
    commitGrid(nextGrid);
    setSelected(coord);
    setActivePresetId(null);
  }

  function handleUpdateClue(field: 'acrossSum' | 'downSum', raw: string) {
    if (!selected || !selectedCell?.isBlack) return;
    const parsed = raw === '' ? 0 : Math.max(0, Math.min(45, parseInt(raw, 10) || 0));
    const nextGrid = grid.map((row, r) =>
      r === selected.row
        ? row.map((cell, c) =>
            c === selected.col ? { ...cell, [field]: parsed } : cell
          )
        : row
    );
    commitGrid(nextGrid);
    setActivePresetId(null);
  }

  function handleClearDigits() {
    const nextGrid = grid.map((row) =>
      row.map((cell) =>
        cell.isBlack ? cell : { ...cell, value: 0, source: 'empty' as const, notes: 0 }
      )
    );
    commitGrid(nextGrid);
    setStatusLabel('Cleared');
    resetQuizStats(true);
    setNotice(null);
  }

  async function handleSolve() {
    userTouchedRef.current = true;
    setBusy('solve');
    setNotice(null);
    try {
      const res = await solvePuzzle(toSolveRequest(grid));

      if (res.solved && res.grid) {
        const solvedGrid = res.grid;
        const nextGrid = grid.map((row, r) =>
          row.map((cell, c) => {
            if (cell.isBlack) return cell;
            const nextVal = solvedGrid[r][c];
            if (cell.source === 'user' && cell.value === nextVal) return cell;
            return { ...cell, value: nextVal, source: 'solved' as const, notes: 0 };
          })
        );
        commitGrid(nextGrid);
        setTimerRunning(false);
        setStatusLabel('Solved');
        setNotice({
          kind: 'success',
          text: `Solved in ${res.elapsedMs.toFixed(1)} ms.`,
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
      setStatusLabel('Error');
      setNotice({ kind: 'error', text: message });
    } finally {
      setBusy(null);
    }
  }

  async function handleCheckProgress() {
    setBusy('check');
    setQuizAttempts((n) => n + 1);
    setNotice(null);
    try {
      const res = await solvePuzzle(toSolveRequest(grid));

      if (res.solved) {
        setStatusLabel('Valid path');
        setNotice({
          kind: 'success',
          text: `On track — a valid solution exists with your current digits (${res.elapsedMs.toFixed(1)} ms).`,
        });
      } else if (res.aborted) {
        setStatusLabel('Limit hit');
        setNotice({
          kind: 'error',
          text: res.message ?? 'Could not confirm within the attempt limit.',
        });
      } else {
        setStatusLabel('Dead end');
        setNotice({
          kind: 'error',
          text: 'No valid solution exists with your current digits.',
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

  async function handleHint() {
    setBusy('hint');
    setNotice(null);
    try {
      const res = await solvePuzzle(toSolveRequest(grid));
      if (!res.solved || !res.grid) {
        setStatusLabel(res.aborted ? 'Limit hit' : 'Dead end');
        setNotice({
          kind: 'error',
          text: res.aborted
            ? res.message ?? 'Could not compute a hint within the attempt limit.'
            : 'No hint available — current digits lead to a dead end.',
        });
        return;
      }

      // Prefer selected empty square; otherwise first empty square.
      let target: Coord | null = null;
      if (selected && !grid[selected.row][selected.col].isBlack && grid[selected.row][selected.col].value === 0) {
        target = selected;
      } else {
        outer: for (let r = 0; r < grid.length; r++) {
          for (let c = 0; c < grid[0].length; c++) {
            if (!grid[r][c].isBlack && grid[r][c].value === 0) {
              target = { row: r, col: c };
              break outer;
            }
          }
        }
      }

      if (!target) {
        checkAndCelebrateWin(grid, quizAttempts);
        return;
      }

      const hintVal = res.grid[target.row][target.col];
      const nextGrid = grid.map((row, r) =>
        r === target!.row
          ? row.map((cell, c) =>
              c === target!.col
                ? { ...cell, value: hintVal, source: 'solved' as const, notes: 0 }
                : cell
            )
          : row
      );
      commitGrid(nextGrid);
      setSelected(target);
      const nextAttempts = quizAttempts + 1;
      setQuizAttempts(nextAttempts);

      if (!checkAndCelebrateWin(nextGrid, nextAttempts)) {
        setStatusLabel('Hint used');
        setNotice({
          kind: 'info',
          text: `Hint placed ${hintVal} at (${target.row + 1}, ${target.col + 1}).`,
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
    userTouchedRef.current = true;
    setBusy('generate');
    setNotice(null);
    try {
      const res = await generatePuzzle({
        rows: genSize,
        cols: genSize,
        difficulty: genDifficulty,
      });
      setActivePresetId(null);
      setGrid(gridFromGenerated(res));
      clearHistory();
      setCustomSize(res.rows);
      setMode('play');
      setSelected({ row: 1, col: 1 });
      setStatusLabel('Ready');
      resetQuizStats(true);
      setNotice({
        kind: 'success',
        text: `Generated ${res.rows}×${res.cols} ${res.difficulty} board${
          res.unique ? ' (unique)' : ''
        }.`,
      });
    } catch (err) {
      const message = err instanceof Error ? err.message : 'Unable to reach solver API.';
      setStatusLabel('Error');
      setNotice({ kind: 'error', text: message });
    } finally {
      setBusy(null);
    }
  }

  return (
    <div className="page-shell">
      <header className="topbar">
        <div className="topbar-brand">
          <h1 className="brand-title">Cross-Sums</h1>
          <span className="brand-tagline">A quiet desk for Kakuro</span>
        </div>
        <div className="mini-sketch-wrap" aria-hidden="true">
          <HearthSketch />
        </div>
      </header>

      <main className="workspace">
        <section className="stage">
          <div className="telemetry-strip">
            <div className="telemetry-group">
              <div className="metric">
                <span className="metric-label">Status</span>
                <span
                  className={`metric-value${
                    statusLabel === 'Solved' || statusLabel === 'Valid path' || statusLabel === 'Completed'
                      ? ' sage'
                      : statusLabel === 'Unsolvable' ||
                          statusLabel === 'Dead end' ||
                          statusLabel === 'Error' ||
                          statusLabel === 'Limit hit'
                        ? ' danger'
                        : ''
                  }`}
                >
                  {statusLabel}
                </span>
              </div>
              <div className="metric">
                <span className="metric-label">Time</span>
                <span className="metric-value">{formatTimer(secondsElapsed)}</span>
              </div>
              <div className="metric">
                <span className="metric-label">Attempts</span>
                <span className="metric-value">{quizAttempts}</span>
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
                <AlertCircle size={14} />
              ) : notice.kind === 'success' ? (
                <CheckCircle2 size={14} />
              ) : (
                <Sparkles size={14} />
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
              onToggleNote={handleToggleNote}
            />
          </div>

          <div className="stage-footnote">
            <div className="combos-strip">
              {acrossCombo ? (
                <span className="combo-item">
                  <span className="combo-head">{acrossCombo.label}</span>
                  <span className="combo-list">{acrossCombo.text}</span>
                </span>
              ) : null}
              {downCombo ? (
                <span className="combo-item">
                  <span className="combo-head">{downCombo.label}</span>
                  <span className="combo-list">{downCombo.text}</span>
                </span>
              ) : null}
              {!acrossCombo && !downCombo && (
                <span>
                  <span className="kbd">↑↓←→</span> move · <span className="kbd">1–9</span> fill ·{' '}
                  <span className="kbd">Shift+1–9</span> notes · <span className="kbd">Ctrl+Z</span> undo
                </span>
              )}
            </div>
            <span>
              {grid.length}×{grid[0].length} · Cream = yours, Gold = solver
            </span>
          </div>
        </section>

        <aside className="rail">
          <section className="rail-section">
            <h2 className="section-label">Actions</h2>
            <div className="rail-actions">
              <button
                type="button"
                className="btn btn-primary"
                onClick={handleSolve}
                disabled={busy !== null}
              >
                {busy === 'solve' ? <Loader2 size={14} className="spin" /> : <Sparkles size={14} />}
                {busy === 'solve' ? 'Solving…' : 'Solve'}
              </button>
              <div className="rail-actions-pair">
                <button
                  type="button"
                  className="btn"
                  onClick={handleCheckProgress}
                  disabled={busy !== null}
                >
                  {busy === 'check' ? <Loader2 size={13} className="spin" /> : <CheckCircle2 size={13} />}
                  Check
                </button>
                <button
                  type="button"
                  className="btn"
                  onClick={handleHint}
                  disabled={busy !== null}
                >
                  {busy === 'hint' ? <Loader2 size={13} className="spin" /> : <Lightbulb size={13} />}
                  Hint
                </button>
              </div>
              <div className="rail-actions-pair">
                <button
                  type="button"
                  className="btn"
                  onClick={handleUndo}
                  disabled={past.length === 0}
                  title="Undo (Ctrl+Z)"
                >
                  <Undo2 size={13} /> Undo
                </button>
                <button
                  type="button"
                  className="btn"
                  onClick={handleRedo}
                  disabled={future.length === 0}
                  title="Redo (Ctrl+Y)"
                >
                  <Redo2 size={13} /> Redo
                </button>
              </div>
              <div className="rail-actions-pair">
                <button type="button" className="btn" onClick={handleClearDigits}>
                  <Eraser size={13} /> Clear
                </button>
                <button
                  type="button"
                  className="btn"
                  onClick={() => applyBlankSize(grid.length)}
                >
                  <RotateCcw size={13} /> Reset
                </button>
              </div>
            </div>
          </section>

          <section className="rail-section">
            <h2 className="section-label">Mode</h2>
            <div className="mode-switch">
              <button
                type="button"
                className={`mode-btn${mode === 'play' ? ' active' : ''}`}
                onClick={() => setMode('play')}
              >
                <Play size={11} /> Fill
              </button>
              <button
                type="button"
                className={`mode-btn${mode === 'notes' ? ' active' : ''}`}
                onClick={() => setMode('notes')}
              >
                <Pencil size={11} /> Notes
              </button>
              <button
                type="button"
                className={`mode-btn${mode === 'design' ? ' active' : ''}`}
                onClick={() => setMode('design')}
              >
                <PenTool size={11} /> Clues
              </button>
            </div>
            {mode === 'design' && selectedCell?.isBlack && (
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
            )}
          </section>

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
            <div className="size-row" style={{ marginTop: '0.4rem' }}>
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
                {busy === 'generate' ? <Loader2 size={13} className="spin" /> : <Dices size={13} />}
                {busy === 'generate' ? 'Making…' : 'New'}
              </button>
            </div>
          </section>

          <section className="rail-section">
            <h2 className="section-label">Studies</h2>
            <div className="preset-list">
              {STUDY_SPECS.map((study) => (
                <button
                  key={study.id}
                  type="button"
                  className={`preset-item${activePresetId === study.id ? ' active' : ''}`}
                  onClick={() => loadStudy(study.id)}
                  disabled={busy !== null}
                >
                  <span className="preset-name">{study.name}</span>
                  <span className="preset-meta">
                    {loadingStudyId === study.id ? (
                      <Loader2 size={12} className="spin" />
                    ) : (
                      study.subtitle
                    )}
                  </span>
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
        </aside>
      </main>
    </div>
  );
}
