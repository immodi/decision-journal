import { DECISION_SORTS, type CreatedWithin, type DecisionSort } from './decisions';
import type { DecisionStatus } from '../types';

export type StatusFilter = 'all' | DecisionStatus;

export interface HomeFilters {
  tag: string;
  status: StatusFilter;
  sort: DecisionSort;
  createdWithin: CreatedWithin;
}

export const DEFAULT_HOME_FILTERS: HomeFilters = {
  tag: 'all',
  status: 'all',
  sort: 'created-desc',
  createdWithin: 'all',
};

const STATUSES: StatusFilter[] = ['all', 'open', 'reviewed'];
const RANGES: CreatedWithin[] = ['all', 'day', 'week', 'month'];
const SORTS = new Set(DECISION_SORTS.map(([value]) => value));

const keyFor = (uid: string): string => `decision-journal:home-filters:${uid}`;

export function loadHomeFilters(uid: string): HomeFilters {
  try {
    const raw = localStorage.getItem(keyFor(uid));
    if (!raw) return DEFAULT_HOME_FILTERS;
    const parsed = JSON.parse(raw) as Partial<HomeFilters>;
    return {
      tag: typeof parsed.tag === 'string' ? parsed.tag : DEFAULT_HOME_FILTERS.tag,
      status: parsed.status && STATUSES.includes(parsed.status)
        ? parsed.status
        : DEFAULT_HOME_FILTERS.status,
      sort: parsed.sort && SORTS.has(parsed.sort)
        ? parsed.sort
        : DEFAULT_HOME_FILTERS.sort,
      createdWithin: parsed.createdWithin && RANGES.includes(parsed.createdWithin)
        ? parsed.createdWithin
        : DEFAULT_HOME_FILTERS.createdWithin,
    };
  } catch {
    return DEFAULT_HOME_FILTERS;
  }
}

export function saveHomeFilters(uid: string, filters: HomeFilters): void {
  try {
    localStorage.setItem(keyFor(uid), JSON.stringify(filters));
  } catch {
    // Filter persistence is a convenience; ignore storage failures.
  }
}
