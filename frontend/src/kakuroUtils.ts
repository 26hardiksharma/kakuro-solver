import type { CellState, Coord } from './types';

export interface RunSummary {
  direction: 'across' | 'down';
  targetSum: number;
  currentSum: number;
  totalCells: number;
  emptyCells: number;
  usedMask: number;
}

export function getActiveRuns(grid: CellState[][], coord: Coord | null): {
  across: RunSummary | null;
  down: RunSummary | null;
} {
  if (!coord) return { across: null, down: null };
  const rows = grid.length;
  const cols = grid[0].length;
  const { row, col } = coord;
  if (!grid[row]?.[col] || grid[row][col].isBlack) return { across: null, down: null };

  // Horizontal run
  let c0 = col;
  while (c0 > 0 && !grid[row][c0 - 1].isBlack) c0--;
  let hTarget = c0 > 0 ? grid[row][c0 - 1].acrossSum : 0;
  let hSum = 0;
  let hTotal = 0;
  let hEmpty = 0;
  let hUsed = 0;
  for (let c = c0; c < cols && !grid[row][c].isBlack; c++) {
    const v = grid[row][c].value;
    hTotal++;
    if (v === 0) {
      hEmpty++;
    } else {
      hSum += v;
      hUsed |= 1 << v;
    }
  }

  // Vertical run
  let r0 = row;
  while (r0 > 0 && !grid[r0 - 1][col].isBlack) r0--;
  let vTarget = r0 > 0 ? grid[r0 - 1][col].downSum : 0;
  let vSum = 0;
  let vTotal = 0;
  let vEmpty = 0;
  let vUsed = 0;
  for (let r = r0; r < rows && !grid[r][col].isBlack; r++) {
    const v = grid[r][col].value;
    vTotal++;
    if (v === 0) {
      vEmpty++;
    } else {
      vSum += v;
      vUsed |= 1 << v;
    }
  }

  return {
    across:
      hTarget > 0
        ? {
            direction: 'across',
            targetSum: hTarget,
            currentSum: hSum,
            totalCells: hTotal,
            emptyCells: hEmpty,
            usedMask: hUsed,
          }
        : null,
    down:
      vTarget > 0
        ? {
            direction: 'down',
            targetSum: vTarget,
            currentSum: vSum,
            totalCells: vTotal,
            emptyCells: vEmpty,
            usedMask: vUsed,
          }
        : null,
  };
}

/** Returns distinct-digit combinations of length `count` summing to `target`, excluding `usedMask`. */
export function getValidCombinations(
  target: number,
  count: number,
  usedMask: number,
  maxItems = 8
): { combos: string[]; total: number } {
  if (count <= 0 || target <= 0 || count > 9 || target > 45) {
    return { combos: [], total: 0 };
  }

  const combos: string[] = [];
  let total = 0;
  const pick: number[] = [];

  function dfs(remSum: number, start: number, remCount: number) {
    if (remCount === 0) {
      if (remSum === 0) {
        total++;
        if (combos.length < maxItems) {
          combos.push(pick.join('+'));
        }
      }
      return;
    }
    if (remSum < remCount) return;
    for (let d = start; d <= 9 - remCount + 1; d++) {
      if (d > remSum) break;
      if ((usedMask & (1 << d)) !== 0) continue;
      pick.push(d);
      dfs(remSum - d, d + 1, remCount - 1);
      pick.pop();
    }
  }

  dfs(target, 1, count);
  return { combos, total };
}

/** Checks whether every white cell is filled 1..9 and every clue run is valid with unique digits. */
export function isBoardSolved(grid: CellState[][]): boolean {
  const rows = grid.length;
  const cols = grid[0].length;
  let whiteCount = 0;

  for (let r = 0; r < rows; r++) {
    for (let c = 0; c < cols; c++) {
      const cell = grid[r][c];
      if (cell.isBlack) continue;
      whiteCount++;
      if (cell.value < 1 || cell.value > 9) return false;
    }
  }
  if (whiteCount === 0) return false;

  // Check horizontal runs
  for (let r = 0; r < rows; r++) {
    for (let c = 1; c < cols; c++) {
      if (grid[r][c].isBlack || !grid[r][c - 1].isBlack) continue;
      const target = grid[r][c - 1].acrossSum;
      let sum = 0;
      let mask = 0;
      for (let k = c; k < cols && !grid[r][k].isBlack; k++) {
        const v = grid[r][k].value;
        const bit = 1 << v;
        if ((mask & bit) != 0) return false;
        mask |= bit;
        sum += v;
      }
      if (target > 0 && sum !== target) return false;
    }
  }

  // Check vertical runs
  for (let c = 0; c < cols; c++) {
    for (let r = 1; r < rows; r++) {
      if (grid[r][c].isBlack || !grid[r - 1][c].isBlack) continue;
      const target = grid[r - 1][c].downSum;
      let sum = 0;
      let mask = 0;
      for (let k = r; k < rows && !grid[k][c].isBlack; k++) {
        const v = grid[k][c].value;
        const bit = 1 << v;
        if ((mask & bit) != 0) return false;
        mask |= bit;
        sum += v;
      }
      if (target > 0 && sum !== target) return false;
    }
  }

  return true;
}

export function cloneGrid(grid: CellState[][]): CellState[][] {
  return grid.map((row) => row.map((cell) => ({ ...cell })));
}
