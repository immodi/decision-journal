import { Timestamp } from 'firebase/firestore';
import type {
  Decision,
  DecisionState,
  PredictionResult,
  ReasoningRating,
} from '../types';

export const STATES: DecisionState[] = [
  'calm',
  'tired',
  'stressed',
  'rushed',
  'anxious',
  'excited',
  'other',
];

export const SUGGESTED_TAGS: string[] = ['work', 'money', 'relationships', 'health'];

export const PREDICTION_RESULTS: Array<readonly [PredictionResult, string]> = [
  ['yes', 'Yes'],
  ['partly', 'Partly'],
  ['no', 'No'],
];

export const REASONING_RATINGS: Array<readonly [ReasoningRating, string]> = [
  ['sound', 'Sound'],
  ['flawed', 'Flawed'],
  ['unsure', 'Unsure'],
];

export const QUICK_DAYS: Array<readonly [number, string]> = [
  [7, 'One week'],
  [30, 'One month'],
  [90, 'Three months'],
];

const DAY_MS = 24 * 60 * 60 * 1000;

export function toDate(value: Timestamp | Date | null | undefined): Date | null {
  if (!value) return null;
  return value instanceof Date ? value : value.toDate();
}

export function inDays(days: number): Timestamp {
  return Timestamp.fromDate(new Date(Date.now() + days * DAY_MS));
}

export function formatDate(value: Timestamp | Date | null | undefined): string {
  const date = toDate(value);
  if (!date) return '—';
  return date.toLocaleDateString(undefined, { day: 'numeric', month: 'short', year: 'numeric' });
}

export function isOverdue(decision: Decision): boolean {
  if (decision.status !== 'open') return false;
  const reviewDate = toDate(decision.reviewDate);
  return reviewDate !== null && reviewDate.getTime() <= Date.now();
}

export function dateInputValue(value: Timestamp | Date | null | undefined): string {
  const date = toDate(value);
  if (!date) return '';
  const pad = (number: number) => String(number).padStart(2, '0');
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`;
}

export function dateFromInput(value: string): Timestamp | null {
  if (!value) return null;
  return Timestamp.fromDate(new Date(`${value}T12:00:00`));
}

export function sortByReviewDate(list: Decision[]): Decision[] {
  return [...list].sort(
    (a, b) => (toDate(a.reviewDate)?.getTime() ?? 0) - (toDate(b.reviewDate)?.getTime() ?? 0),
  );
}

export type DecisionSort =
  | 'created-desc'
  | 'created-asc'
  | 'review-asc'
  | 'review-desc'
  | 'confidence-desc'
  | 'confidence-asc'
  | 'title-asc';

export const DECISION_SORTS: Array<readonly [DecisionSort, string]> = [
  ['created-desc', 'Newest first'],
  ['created-asc', 'Oldest first'],
  ['review-asc', 'Review date · earliest'],
  ['review-desc', 'Review date · latest'],
  ['confidence-desc', 'Confidence · high to low'],
  ['confidence-asc', 'Confidence · low to high'],
  ['title-asc', 'Title · A to Z'],
];

export type CreatedWithin = 'all' | 'day' | 'week' | 'month';

export const CREATED_WITHIN: Array<readonly [CreatedWithin, string]> = [
  ['all', 'Any time'],
  ['day', 'Past day'],
  ['week', 'Past week'],
  ['month', 'Past month'],
];

const RANGE_MS: Record<Exclude<CreatedWithin, 'all'>, number> = {
  day: 24 * 60 * 60 * 1000,
  week: 7 * 24 * 60 * 60 * 1000,
  month: 30 * 24 * 60 * 60 * 1000,
};

export function matchesCreatedWithin(
  decision: Decision,
  range: CreatedWithin,
  now = Date.now(),
): boolean {
  if (range === 'all') return true;
  const created = toDate(decision.createdAt);
  return created !== null && created.getTime() >= now - RANGE_MS[range];
}

function timeOf(value: Timestamp | null | undefined): number | null {
  return toDate(value)?.getTime() ?? null;
}

/** Sorts a copy of the list, keeping entries without a date at the end. */
export function sortDecisions(list: Decision[], sort: DecisionSort): Decision[] {
  const sorted = [...list];

  switch (sort) {
    case 'created-desc':
      return sorted.sort((a, b) => (timeOf(b.createdAt) ?? 0) - (timeOf(a.createdAt) ?? 0));
    case 'created-asc':
      return sorted.sort((a, b) => {
        const first = timeOf(a.createdAt);
        const second = timeOf(b.createdAt);
        if (first === null) return second === null ? 0 : 1;
        if (second === null) return -1;
        return first - second;
      });
    case 'review-asc':
    case 'review-desc': {
      const direction = sort === 'review-asc' ? 1 : -1;
      return sorted.sort((a, b) => {
        const first = timeOf(a.reviewDate);
        const second = timeOf(b.reviewDate);
        if (first === null) return second === null ? 0 : 1;
        if (second === null) return -1;
        return (first - second) * direction;
      });
    }
    case 'confidence-desc':
      return sorted.sort((a, b) => b.confidence - a.confidence);
    case 'confidence-asc':
      return sorted.sort((a, b) => a.confidence - b.confidence);
    case 'title-asc':
      return sorted.sort((a, b) => a.title.localeCompare(b.title, undefined, { sensitivity: 'base' }));
  }
}
