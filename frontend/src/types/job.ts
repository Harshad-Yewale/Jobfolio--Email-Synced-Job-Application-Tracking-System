export interface Job {
  title: string;
  company: string;
  location: string | null;
  job_url: string | null;
  site: string | null;
  date_posted: string | null;
  description: string | null;
  alreadyApplied: boolean;
}

export type JobProvider = 'ALL' | 'JOBSPY' | 'FREEHIRE';

export interface JobSearchPayload {
  search_term: string;
  location?: string;
  results_wanted?: number;
  site_names?: string[];
  hours_old?: number;
  provider?: JobProvider;
}

export interface JobSearchResponse {
  count: number;
  jobs: Job[];
  failedSources?: string[];
}

export interface JobSearchAccess {
  unlocked: boolean;
  gateEnabled: boolean;
}