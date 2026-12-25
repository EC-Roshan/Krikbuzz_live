export type Role = 'FAN' | 'ADMIN';

export interface UserDto {
  id: string;
  email: string;
  name: string;
  role: Role;
}

export interface AuthResponse {
  token: string;
  user: UserDto;
}

export interface TeamDto {
  id: string;
  name: string;
  shortName: string;
  color: string;
}

export interface ScoreAfterSnapshot {
  runs: number;
  wickets: number;
  legalBalls: number;
  overs: string;
  runRate: number;
  target: number | null;
  requiredRunRate: number | null;
}

export interface NextPredictionDto {
  innings: number;
  over: number;
  status: 'OPEN' | 'LOCKED' | 'RESOLVED' | 'VOID';
}

export interface MatchSummaryDto {
  id: string;
  title: string;
  status: string;
  cycleId: string;
  cycleNumber: number;
  innings: number;
  homeTeam: TeamDto;
  awayTeam: TeamDto;
  battingTeam: TeamDto;
  bowlingTeam: TeamDto;
  score: ScoreAfterSnapshot;
  lastSeq: number;
  nextPrediction: NextPredictionDto | null;
}

export interface BallDto {
  type: 'ball';
  matchId: string;
  seq: number;
  cycleId: string;
  innings: number;
  over: number;
  deliveryNo: number;
  legal: boolean;
  batRuns: number;
  extras: number;
  extraType: 'NONE' | 'WIDE' | 'NO_BALL';
  wicket: boolean;
  dismissalType: string | null;
  batterId: string;
  bowlerId: string;
  score: ScoreAfterSnapshot;
  committedAt: string;
}

export interface BatterStatDto {
  playerId: string;
  name: string;
  battingOrder: number;
  runs: number;
  balls: number;
  fours: number;
  sixes: number;
  strikeRate: number;
  dismissal: string | null;
  onStrike: boolean;
  nonStrike: boolean;
}

export interface BowlerStatDto {
  playerId: string;
  name: string;
  overs: string;
  runs: number;
  wickets: number;
  economy: number;
  currentBowler: boolean;
}

export interface InningsScorecardDto {
  inningsNo: number;
  status: string;
  battingTeam: TeamDto;
  bowlingTeam: TeamDto;
  score: ScoreAfterSnapshot;
  strikerId: string;
  nonStrikerId: string;
  bowlerId: string;
  freeHit: boolean;
  batters: BatterStatDto[];
  bowlers: BowlerStatDto[];
}

export interface ScorecardResponse {
  matchId: string;
  cycleId: string;
  cycleNumber: number;
  lastSeq: number;
  innings: InningsScorecardDto[];
}

export interface CommentaryDto {
  ballId: string;
  ballSeq: number;
  text: string;
  source: 'AI' | 'CACHE' | 'FALLBACK';
  model: string;
  generatedAt: string;
}

export type PredictionBucketCode = '0-5' | '6-10' | '11+';

export interface PredictionResponse {
  id: string;
  cycleId: string;
  innings: number;
  over: number;
  bucket: PredictionBucketCode;
  status: 'PENDING' | 'RESOLVED' | 'VOID';
  points: number | null;
}

export interface LeaderboardEntryDto {
  rank: number;
  userId: string;
  name: string;
  points: number;
}

export interface LeaderboardResponse {
  cycleId: string | null;
  entries: LeaderboardEntryDto[];
}

export interface ChatMessageDto {
  id: string;
  name: string;
  text: string;
  createdAt: string;
}

export interface ChatHistoryResponse {
  messages: ChatMessageDto[];
  nextCursor: string | null;
}

export interface AskResponse {
  answer: string;
}

export interface CommentaryWsEvent {
  type: 'commentary';
  eventId: string;
  matchId: string;
  cycleId: string;
  ballSeq: number;
  text: string;
  source: 'AI' | 'CACHE' | 'FALLBACK';
}

export interface LeaderboardWsEvent {
  type: 'leaderboard';
  eventId: string;
  matchId: string;
  cycleId: string;
  entries: LeaderboardEntryDto[];
}

export interface ChatWsEvent {
  type: 'chat';
  eventId: string;
  matchId: string;
  message: ChatMessageDto;
}

export interface InningsSummaryWsEvent {
  type: 'innings_summary';
  eventId: string;
  matchId: string;
  cycleId: string;
  inningsId: string;
  inningsNo: number;
  highlights: string[];
  source: 'AI' | 'FALLBACK';
}

export type MatchWsEvent =
  | BallDto
  | CommentaryWsEvent
  | LeaderboardWsEvent
  | ChatWsEvent
  | InningsSummaryWsEvent;
