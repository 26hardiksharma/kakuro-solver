import type { BlackCellInput, CellState, PresetPuzzle } from './types';

/** Builds black clue cells automatically from a pattern ('#' = black, '.' = white) and a valid solution grid. */
function buildFromPattern(pattern: string[], solution: number[][]): BlackCellInput[] {
  const rows = pattern.length;
  const cols = pattern[0].length;
  const blackCells: BlackCellInput[] = [];

  for (let r = 0; r < rows; r++) {
    for (let c = 0; c < cols; c++) {
      if (pattern[r][c] !== '#') continue;
      let acrossSum = 0;
      let downSum = 0;
      for (let j = c + 1; j < cols && pattern[r][j] === '.'; j++) acrossSum += solution[r][j];
      for (let i = r + 1; i < rows && pattern[i][c] === '.'; i++) downSum += solution[i][c];
      blackCells.push({ row: r, col: c, acrossSum, downSum });
    }
  }
  return blackCells;
}

function buildLarge16(): PresetPuzzle {
  const inner = [
    '....#...#....##',
    '...#.#..#......',
    '....#.##.......',
    '#.....#.......#',
    '...#.#......#..',
    '......#.#......',
    '.#....#.....#.#',
    '##.#.....#..##.',
    '#.#.#.....##...',
    '#....#.......##',
    '.......#....#..',
    '.....#.#.#.....',
    '..#.#........#.',
    '........#......',
    '.#.......#..#..',
  ];
  const n = 16;
  const pattern: string[] = Array.from({ length: n }, (_, r) =>
    r === 0 ? '#'.repeat(n) : `#${inner[r - 1]}`
  );
  const solution: number[][] = Array.from({ length: n }, (_, r) =>
    Array.from({ length: n }, (_, c) =>
      pattern[r][c] === '.' ? ((r + c - 2) % 9) + 1 : 0
    )
  );

  return {
    id: 'grand-16',
    name: 'Grand Study',
    subtitle: '16×16',
    rows: n,
    cols: n,
    blackCells: buildFromPattern(pattern, solution),
  };
}

export interface StudySpec {
  id: string;
  name: string;
  subtitle: string;
  rows: number;
  cols: number;
  difficulty: 'easy' | 'medium' | 'hard';
}

export const STUDY_SPECS: StudySpec[] = [
  { id: 'parlor-4', name: 'Parlor Study', subtitle: '4×4 · Easy', rows: 4, cols: 4, difficulty: 'easy' },
  { id: 'candle-5', name: 'Candlelight', subtitle: '5×5 · Easy', rows: 5, cols: 5, difficulty: 'easy' },
  { id: 'studio-7', name: 'Night Folio', subtitle: '7×7 · Med', rows: 7, cols: 7, difficulty: 'medium' },
  { id: 'open-9', name: 'Open Ledger', subtitle: '9×9 · Hard', rows: 9, cols: 9, difficulty: 'hard' },
  { id: 'grand-12', name: 'Grand Study', subtitle: '12×12 · Hard', rows: 12, cols: 12, difficulty: 'hard' },
];

export const PRESET_PUZZLES: PresetPuzzle[] = [
  {
    id: 'parlor-4',
    name: 'Parlor Study',
    subtitle: '4×4',
    rows: 4,
    cols: 4,
    blackCells: buildFromPattern(
      ['####', '#...', '#.#.', '#...'],
      [
        [0, 0, 0, 0],
        [0, 1, 2, 4],
        [0, 3, 0, 1],
        [0, 2, 5, 3],
      ]
    ),
  },
  {
    id: 'candle-5',
    name: 'Candlelight',
    subtitle: '5×5',
    rows: 5,
    cols: 5,
    blackCells: buildFromPattern(
      ['#####', '#..##', '#....', '##...', '#..##'],
      [
        [0, 0, 0, 0, 0],
        [0, 1, 3, 0, 0],
        [0, 2, 4, 8, 9],
        [0, 0, 1, 7, 6],
        [0, 5, 2, 0, 0],
      ]
    ),
  },
  {
    id: 'studio-7',
    name: 'Night Folio',
    subtitle: '7×7',
    rows: 7,
    cols: 7,
    blackCells: buildFromPattern(
      ['#######', '#...#..', '#.#....', '#....#.', '##.....', '#..#...', '#......'],
      [
        [0, 0, 0, 0, 0, 0, 0],
        [0, 1, 2, 3, 0, 4, 5],
        [0, 2, 0, 1, 3, 6, 7],
        [0, 3, 4, 5, 6, 0, 1],
        [0, 0, 5, 6, 1, 2, 3],
        [0, 4, 3, 0, 2, 5, 6],
        [0, 5, 6, 4, 7, 1, 2],
      ]
    ),
  },
  {
    id: 'latin-7',
    name: 'Open Ledger',
    subtitle: '7×7',
    rows: 7,
    cols: 7,
    blackCells: [
      { row: 0, col: 0, acrossSum: 0, downSum: 0 },
      ...Array.from({ length: 6 }, (_, j) => ({ row: 0, col: j + 1, acrossSum: 0, downSum: 21 })),
      ...Array.from({ length: 6 }, (_, i) => ({ row: i + 1, col: 0, acrossSum: 21, downSum: 0 })),
    ],
  },
  buildLarge16(),
];

export function createBlankGrid(rows: number, cols: number): CellState[][] {
  return Array.from({ length: rows }, (_, r) =>
    Array.from({ length: cols }, (_, c) => ({
      isBlack: r === 0 || c === 0,
      acrossSum: 0,
      downSum: 0,
      value: 0,
      source: 'empty' as const,
    }))
  );
}

export function gridFromPreset(preset: PresetPuzzle): CellState[][] {
  const grid: CellState[][] = Array.from({ length: preset.rows }, () =>
    Array.from({ length: preset.cols }, () => ({
      isBlack: false,
      acrossSum: 0,
      downSum: 0,
      value: 0,
      source: 'empty' as const,
    }))
  );
  for (const b of preset.blackCells) {
    if (b.row >= 0 && b.row < preset.rows && b.col >= 0 && b.col < preset.cols) {
      grid[b.row][b.col] = {
        isBlack: true,
        acrossSum: b.acrossSum,
        downSum: b.downSum,
        value: 0,
        source: 'empty',
      };
    }
  }
  return grid;
}
