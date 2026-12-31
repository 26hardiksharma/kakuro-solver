import { useEffect, useMemo, useRef, useState } from 'react';
import type { CellState, Coord } from '../types';

interface KakuroGridProps {
  grid: CellState[][];
  selected: Coord | null;
  mode: 'play' | 'design';
  onSelect: (coord: Coord) => void;
  onToggleBlack: (coord: Coord) => void;
  onSetDigit: (coord: Coord, value: number) => void;
}

function findRunCells(grid: CellState[][], coord: Coord): { h: Coord[]; v: Coord[] } {
  const rows = grid.length;
  const cols = grid[0].length;
  const h: Coord[] = [];
  const v: Coord[] = [];
  if (grid[coord.row][coord.col].isBlack) return { h, v };

  let c0 = coord.col;
  while (c0 > 0 && !grid[coord.row][c0 - 1].isBlack) c0--;
  for (let c = c0; c < cols && !grid[coord.row][c].isBlack; c++) {
    h.push({ row: coord.row, col: c });
  }

  let r0 = coord.row;
  while (r0 > 0 && !grid[r0 - 1][coord.col].isBlack) r0--;
  for (let r = r0; r < rows && !grid[r][coord.col].isBlack; r++) {
    v.push({ row: r, col: coord.col });
  }

  return { h, v };
}

export function KakuroGrid({
  grid,
  selected,
  mode,
  onSelect,
  onToggleBlack,
  onSetDigit,
}: KakuroGridProps) {
  const rows = grid.length;
  const cols = grid[0].length;
  const hostRef = useRef<HTMLDivElement | null>(null);
  const [cellSize, setCellSize] = useState<number>(52);

  useEffect(() => {
    const el = hostRef.current;
    if (!el) return;

    const recalc = () => {
      const w = el.clientWidth;
      const h = el.clientHeight;
      if (w <= 0 || h <= 0) return;
      const gapX = (cols - 1) * 2 + 8;
      const gapY = (rows - 1) * 2 + 8;
      const fitW = (w - gapX) / cols;
      const fitH = (h - gapY) / rows;
      const next = Math.max(24, Math.min(96, Math.floor(Math.min(fitW, fitH))));
      setCellSize(next);
    };

    recalc();
    const ro = new ResizeObserver(recalc);
    ro.observe(el);
    return () => ro.disconnect();
  }, [rows, cols]);

  const digitFontSize = Math.round(cellSize * 0.48);
  const clueFontSize = Math.max(8, Math.round(cellSize * 0.24));

  const runHighlight = useMemo(() => {
    const set = new Set<string>();
    if (!selected || grid[selected.row]?.[selected.col]?.isBlack) return set;
    const { h, v } = findRunCells(grid, selected);
    for (const c of h) set.add(`${c.row},${c.col}`);
    for (const c of v) set.add(`${c.row},${c.col}`);
    return set;
  }, [grid, selected]);

  const conflicts = useMemo(() => {
    const bad = new Set<string>();
    // Horizontal runs
    for (let r = 0; r < rows; r++) {
      let c = 0;
      while (c < cols) {
        if (grid[r][c].isBlack) {
          c++;
          continue;
        }
        const seen = new Map<number, Coord[]>();
        while (c < cols && !grid[r][c].isBlack) {
          const val = grid[r][c].value;
          if (val > 0) {
            const list = seen.get(val) ?? [];
            list.push({ row: r, col: c });
            seen.set(val, list);
          }
          c++;
        }
        for (const list of seen.values()) {
          if (list.length > 1) list.forEach((p) => bad.add(`${p.row},${p.col}`));
        }
      }
    }
    // Vertical runs
    for (let c = 0; c < cols; c++) {
      let r = 0;
      while (r < rows) {
        if (grid[r][c].isBlack) {
          r++;
          continue;
        }
        const seen = new Map<number, Coord[]>();
        while (r < rows && !grid[r][c].isBlack) {
          const val = grid[r][c].value;
          if (val > 0) {
            const list = seen.get(val) ?? [];
            list.push({ row: r, col: c });
            seen.set(val, list);
          }
          r++;
        }
        for (const list of seen.values()) {
          if (list.length > 1) list.forEach((p) => bad.add(`${p.row},${p.col}`));
        }
      }
    }
    return bad;
  }, [grid, rows, cols]);

  function handleKeyDown(e: React.KeyboardEvent<HTMLDivElement>) {
    if (!selected) return;
    const { row, col } = selected;

    if (e.key === 'ArrowUp' && row > 0) {
      e.preventDefault();
      onSelect({ row: row - 1, col });
    } else if (e.key === 'ArrowDown' && row < rows - 1) {
      e.preventDefault();
      onSelect({ row: row + 1, col });
    } else if (e.key === 'ArrowLeft' && col > 0) {
      e.preventDefault();
      onSelect({ row, col: col - 1 });
    } else if (e.key === 'ArrowRight' && col < cols - 1) {
      e.preventDefault();
      onSelect({ row, col: col + 1 });
    } else if (mode === 'play' && !grid[row][col].isBlack) {
      if (e.key >= '1' && e.key <= '9') {
        e.preventDefault();
        onSetDigit(selected, Number(e.key));
      } else if (e.key === 'Backspace' || e.key === 'Delete' || e.key === '0') {
        e.preventDefault();
        onSetDigit(selected, 0);
      }
    } else if (mode === 'design' && (e.key === ' ' || e.key === 'Enter')) {
      e.preventDefault();
      onToggleBlack(selected);
    }
  }

  return (
    <div ref={hostRef} className="kakuro-grid-host">
      <div
        className="kakuro-grid"
        tabIndex={0}
        onKeyDown={handleKeyDown}
        role="grid"
        aria-label={`Kakuro grid ${rows} by ${cols}`}
        style={{
          gridTemplateColumns: `repeat(${cols}, ${cellSize}px)`,
          gridTemplateRows: `repeat(${rows}, ${cellSize}px)`,
        }}
      >
        {grid.map((rowCells, r) =>
          rowCells.map((cell, c) => {
            const isSelected = selected?.row === r && selected?.col === c;
            const key = `${r},${c}`;

            if (cell.isBlack) {
              const hasClue = cell.acrossSum > 0 || cell.downSum > 0;
              return (
                <button
                  key={key}
                  type="button"
                  role="gridcell"
                  aria-label={`Clue cell row ${r + 1} column ${c + 1}${
                    cell.acrossSum ? `, across ${cell.acrossSum}` : ''
                  }${cell.downSum ? `, down ${cell.downSum}` : ''}`}
                  className={`k-cell k-cell-clue${isSelected ? ' selected' : ''}`}
                  onClick={() => {
                    if (mode === 'design' && isSelected) {
                      onToggleBlack({ row: r, col: c });
                    } else {
                      onSelect({ row: r, col: c });
                    }
                  }}
                  onDoubleClick={() => {
                    if (mode === 'design') onToggleBlack({ row: r, col: c });
                  }}
                  style={{ width: cellSize, height: cellSize }}
                >
                  {hasClue && (
                    <svg className="clue-slash" viewBox="0 0 100 100" preserveAspectRatio="none">
                      <line
                        x1="0"
                        y1="0"
                        x2="100"
                        y2="100"
                        stroke="rgba(242,231,211,0.22)"
                        strokeWidth="2"
                      />
                    </svg>
                  )}
                  {cell.acrossSum > 0 && (
                    <span className="clue-across" style={{ fontSize: clueFontSize }}>
                      {cell.acrossSum}
                    </span>
                  )}
                  {cell.downSum > 0 && (
                    <span className="clue-down" style={{ fontSize: clueFontSize }}>
                      {cell.downSum}
                    </span>
                  )}
                </button>
              );
            }

            const inRun = runHighlight.has(key);
            const isConflict = conflicts.has(key);
            const classes = [
              'k-cell',
              'k-cell-white',
              inRun ? 'in-run' : '',
              isSelected ? 'selected' : '',
              cell.source === 'solved' ? 'solved-digit' : '',
              isConflict ? 'conflict' : '',
            ]
              .filter(Boolean)
              .join(' ');

            return (
              <button
                key={key}
                type="button"
                role="gridcell"
                aria-label={`White cell row ${r + 1} column ${c + 1}${
                  cell.value ? `, value ${cell.value}` : ', empty'
                }`}
                className={classes}
                onClick={() => {
                  if (mode === 'design') {
                    onToggleBlack({ row: r, col: c });
                  } else {
                    onSelect({ row: r, col: c });
                  }
                }}
                style={{
                  width: cellSize,
                  height: cellSize,
                  fontSize: digitFontSize,
                  animationDelay:
                    cell.source === 'solved' ? `${Math.min(r * 18 + c * 14, 240)}ms` : undefined,
                }}
              >
                {cell.value > 0 ? cell.value : ''}
              </button>
            );
          })
        )}
      </div>
    </div>
  );
}
