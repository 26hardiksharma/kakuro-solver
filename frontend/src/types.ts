export interface CellState {
  isBlack: boolean;
  acrossSum: number;
  downSum: number;
  value: number; // 0 = empty
  source: 'empty' | 'user' | 'solved';
  notes?: number; // bitmask bits 1..9 for pencil marks
}

export interface Coord {
  row: number;
  col: number;
}

export interface BlackCellInput {
  row: number;
  col: number;
  acrossSum: number;
  downSum: number;
}

export interface PrefilledCellInput {
  row: number;
  col: number;
  value: number;
}

export interface SolveRequest {
  rows: number;
  cols: number;
  blackCells: BlackCellInput[];
  prefilled?: PrefilledCellInput[];
  maxAttempts?: number;
}

export interface SolveResponse {
  solved: boolean;
  aborted: boolean;
  grid: number[][] | null;
  attempts: number;
  elapsedMs: number;
  message: string | null;
}

export interface UniqueCheckResponse {
  solutionsFound: number;
  unique: boolean;
  attempts: number;
  elapsedMs: number;
}

export interface PresetPuzzle {
  id: string;
  name: string;
  subtitle: string;
  rows: number;
  cols: number;
  blackCells: BlackCellInput[];
}

export type Difficulty = 'easy' | 'medium' | 'hard';

export interface GenerateRequest {
  rows: number;
  cols: number;
  difficulty: Difficulty;
}

export interface GenerateResponse {
  rows: number;
  cols: number;
  difficulty: Difficulty;
  unique: boolean;
  blackCells: BlackCellInput[];
  elapsedMs: number;
}
