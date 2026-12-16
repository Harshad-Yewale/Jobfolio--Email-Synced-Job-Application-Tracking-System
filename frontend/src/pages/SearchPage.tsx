import { useState } from 'react';
import { useJobSearch, useJobSearchAccess } from '../hooks/useJobSearch';
import JobCard from '../components/JobCard';
import EmptyState from '../components/EmptyState';
import JobSearchUnlockPanel from '../components/JobSearchUnlockPanel';
import { getApiErrorMessage } from '../utils/apiError'; 
import type { JobProvider } from '../types/job';

const SOURCE_LABELS: Record<string, string> = {
  jobspy: 'LinkedIn and Indeed',
  freehire: 'FreeHire',
};

const fieldStyle = { padding: 10, borderRadius: 8, border: '1px solid var(--line)' };

function SearchPage() {
  const [searchTerm, setSearchTerm] = useState('');
  const [location, setLocation] = useState('India');
  const [hoursOld, setHoursOld] = useState(168);
  const [provider, setProvider] = useState<JobProvider>('ALL');
  const jobSearch = useJobSearch();
  const access = useJobSearchAccess();

  const isLocked = !!access.data && access.data.gateEnabled && !access.data.unlocked;
  const failedSources = jobSearch.data?.failedSources ?? [];

  const handleSearch = (e: React.FormEvent) => {
    e.preventDefault();
    if (!searchTerm.trim()) return;
    jobSearch.mutate({ search_term: searchTerm, location, hours_old: hoursOld, provider });
  };

  return (
    <div>
      <div style={{ marginBottom: 20 }}>
        <h1 style={{ fontSize: 22 }}>Search</h1>
        <p style={{ color: 'var(--ink-soft)', margin: '4px 0 0' }}>
          Search live job postings from LinkedIn, Indeed and FreeHire.
        </p>
      </div>

      {access.isLoading && <p style={{ color: 'var(--ink-soft)' }}>Loading...</p>}

      {isLocked && <JobSearchUnlockPanel />}

      {!access.isLoading && !isLocked && (
        <>
          <form onSubmit={handleSearch} style={{ display: 'flex', gap: 10, marginBottom: 24, flexWrap: 'wrap' }}>
            <input
              value={searchTerm}
              onChange={(e) => setSearchTerm(e.target.value)}
              placeholder="Job title or keyword (e.g. Java developer)"
              required
              style={{ ...fieldStyle, flex: 2, minWidth: 220 }}
            />
            <input
              value={location}
              onChange={(e) => setLocation(e.target.value)}
              placeholder="Location"
              style={{ ...fieldStyle, flex: 1, minWidth: 140 }}
            />
            <select
              value={hoursOld}
              onChange={(e) => setHoursOld(Number(e.target.value))}
              style={fieldStyle}
            >
              <option value={24}>Past 24 hours</option>
              <option value={72}>Past 3 days</option>
              <option value={168}>Past week</option>
              <option value={720}>Past month</option>
            </select>
            <select
              value={provider}
              onChange={(e) => setProvider(e.target.value as JobProvider)}
              style={fieldStyle}
              aria-label="Job source"
            >
              <option value="ALL">All sources</option>
              <option value="JOBSPY">LinkedIn and Indeed</option>
              <option value="FREEHIRE">FreeHire</option>
            </select>
            <button
              type="submit"
              disabled={jobSearch.isPending}
              style={{ padding: '10px 20px', background: 'var(--accent)', color: '#fff', border: 'none', borderRadius: 8, fontSize: 14 }}
            >
              {jobSearch.isPending ? 'Searching...' : 'Search'}
            </button>
          </form>

          {jobSearch.isPending && (
            <div style={{ display: 'flex', alignItems: 'center', gap: 10, color: 'var(--ink-soft)', padding: '40px 0', justifyContent: 'center' }}>
              <div
                style={{
                  width: 16, height: 16, border: '2px solid var(--line)', borderTopColor: 'var(--accent)',
                  borderRadius: '50%', animation: 'spin 0.8s linear infinite',
                }}
              />
              <span>
                {provider === 'FREEHIRE'
                  ? 'Searching...'
                  : 'Searching job sites — this can take up to a minute...'}
              </span>
            </div>
          )}

          {jobSearch.isError && (
            <p style={{ color: 'var(--st-rejected)' }}>
              {getApiErrorMessage(jobSearch.error, 'Search failed. Try again.')}
            </p>
          )}

          {jobSearch.isSuccess && (
            jobSearch.data.count === 0 ? (
              <EmptyState
                icon="🔍"
                title="No jobs found"
                description="Try a broader keyword, a different location, or extend the date range."
              />
            ) : (
              <>
                <p style={{ fontSize: 13, color: 'var(--ink-soft)', marginBottom: 12 }}>
                  {jobSearch.data.count} result{jobSearch.data.count !== 1 ? 's' : ''}
                </p>

                {failedSources.length > 0 && (
                  <p style={{ fontSize: 13, color: 'var(--st-assessment)', marginBottom: 12 }}>
                    Couldn't get results from {failedSources.map((s) => SOURCE_LABELS[s] ?? s).join(' and ')}.
                    Showing what the other source found.
                  </p>
                )}

                <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(320px, 1fr))', gap: 12 }}>
                  {jobSearch.data.jobs.map((job, i) => (
                    <JobCard key={`${job.job_url ?? job.title}-${i}`} job={job} />
                  ))}
                </div>
              </>
            )
          )}
        </>
      )}
    </div>
  );
}

export default SearchPage;