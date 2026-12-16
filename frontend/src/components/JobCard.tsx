import toast from 'react-hot-toast';
import type { Job } from '../types/job';
import { useCreateApplication } from '../hooks/useApplication';
import { useSaveJob } from '../hooks/useSavedJobs';

interface JobCardProps {
  job: Job;
}

const MAX_LOCATION_PARTS = 2;
const MAX_LOCATION_CHARS = 60;

// Display only: saving and applying still use the full job.location.
// FreeHire joins every city a posting covers with ";", while commas stay inside one place.
function formatLocation(location: string): string {
  const parts = location.split(';').map((part) => part.trim()).filter(Boolean);
  const shown = parts.slice(0, MAX_LOCATION_PARTS).join('; ');
  const hidden = parts.length - MAX_LOCATION_PARTS;
  const clipped = shown.length > MAX_LOCATION_CHARS ? `${shown.slice(0, MAX_LOCATION_CHARS - 1)}…` : shown;
  return hidden > 0 ? `${clipped} +${hidden} more` : clipped;
}

function JobCard({ job }: JobCardProps) {
  const createApplication = useCreateApplication();
  const saveJob = useSaveJob();

  const applied = job.alreadyApplied || createApplication.isSuccess;
  const locationText = job.location ? formatLocation(job.location) : '';

  const handleMarkApplied = () => {
    createApplication.mutate(
      {
        jobTitle: job.title,
        company: job.company,
        jobUrl: job.job_url ?? undefined,
        location: job.location ?? undefined,
        source: job.site ?? undefined,
      },
      {
        onSuccess: () => toast.success('Marked as applied'),
        onError: () => toast.error('Could not create application. It may already exist.'),
      },
    );
  };

  const handleSave = () => {
    saveJob.mutate(
      {
        jobTitle: job.title,
        company: job.company,
        jobUrl: job.job_url ?? undefined,
        location: job.location ?? undefined,
        source: job.site ?? undefined,
      },
      {
        onSuccess: () => toast.success('Saved'),
        onError: () => toast.error('Could not save job.'),
      },
    );
  };

  return (
    <div style={{ background: 'var(--panel)', border: '1px solid var(--line)', borderRadius: 12, padding: 16, display: 'flex', flexDirection: 'column', gap: 8 }}>
      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start' }}>
        <div>
          <div style={{ fontSize: 15, fontWeight: 600 }}>{job.title}</div>
          <div style={{ fontSize: 13, color: 'var(--ink-soft)' }}>{job.company}</div>
        </div>
        <button
          onClick={handleSave}
          disabled={saveJob.isPending}
          title="Save for later"
          style={{ background: 'transparent', border: 'none', fontSize: 18, cursor: 'pointer', lineHeight: 1, padding: 4 }}
        >
          {saveJob.isSuccess ? '★' : '☆'}
        </button>
      </div>

      <div style={{ display: 'flex', gap: 10, flexWrap: 'wrap', fontSize: 12, color: 'var(--ink-soft)' }}>
        {locationText && <span title={job.location ?? undefined}>{locationText}</span>}
        {job.site === 'freehire' ? (
          <span>
            via{' '}
            <a href="https://freehire.me" target="_blank" rel="noopener noreferrer" style={{ color: 'inherit' }}>
              freehire.me
            </a>
          </span>
        ) : (
          job.site && <span className="mono">{job.site}</span>
        )}
        {job.date_posted && <span>{job.date_posted}</span>}
      </div>

      <div style={{ display: 'flex', gap: 8, marginTop: 4 }}>
        {job.job_url ? (
          <a
            href={job.job_url}
            target="_blank"
            rel="noopener noreferrer"
            style={{
              flex: 1,
              padding: '8px 14px',
              borderRadius: 8,
              fontSize: 13,
              border: '1px solid var(--line)',
              background: 'var(--panel)',
              color: 'var(--ink)',
              textAlign: 'center',
              textDecoration: 'none',
            }}
          >
            Apply on {job.site ?? 'site'} ↗
          </a>
        ) : (
          <span style={{ flex: 1, fontSize: 12, color: 'var(--ink-soft)', display: 'flex', alignItems: 'center' }}>
            No link available
          </span>
        )}

        <button
          onClick={handleMarkApplied}
          disabled={applied || createApplication.isPending}
          style={{
            flex: 1,
            padding: '8px 14px',
            borderRadius: 8,
            fontSize: 13,
            border: applied ? '1px solid var(--line)' : 'none',
            background: applied ? 'var(--bg)' : 'var(--accent)',
            color: applied ? 'var(--ink-soft)' : '#fff',
            cursor: applied ? 'default' : 'pointer',
          }}
        >
          {applied ? '✓ Applied' : createApplication.isPending ? 'Adding...' : 'Mark Applied'}
        </button>
      </div>
    </div>
  );
}

export default JobCard;