import { useState } from 'react';
import toast from 'react-hot-toast';
import { useLinkableApplications, useResolveReview, useReviewItems } from '../hooks/useEmailReview';
import type { LinkableApplication, ReviewItem, ReviewStatusValue } from '../types/emailReview';

const STATUS_OPTIONS: ReviewStatusValue[] = [
  'APPLIED', 'RECEIVED', 'ASSESSMENT', 'INTERVIEW', 'OFFER', 'ACCEPTED', 'REJECTED',
];

const cardStyle: React.CSSProperties = {
  background: 'var(--panel)',
  border: '1px solid var(--line)',
  borderRadius: 12,
  padding: 18,
  marginBottom: 12,
};

const inputStyle: React.CSSProperties = {
  padding: '8px 10px',
  border: '1px solid var(--line)',
  borderRadius: 7,
  fontSize: 13,
  fontFamily: 'inherit',
  width: '100%',
};

const buttonStyle: React.CSSProperties = {
  padding: '8px 14px',
  borderRadius: 8,
  border: '1px solid var(--line)',
  background: '#fff',
  fontWeight: 600,
  fontSize: 13,
  cursor: 'pointer',
};

const primaryButtonStyle: React.CSSProperties = {
  ...buttonStyle,
  background: 'var(--accent)',
  color: '#fff',
  borderColor: 'var(--accent)',
};

function ReviewCard({ item, applications }: { item: ReviewItem; applications: LinkableApplication[] }) {
  const [mode, setMode] = useState<null | 'create' | 'link'>(null);
  const [company, setCompany] = useState(item.detectedCompany ?? '');
  const [jobTitle, setJobTitle] = useState(item.detectedJobTitle ?? '');
  const [status, setStatus] = useState<ReviewStatusValue | ''>(item.detectedStatus ?? '');
  const [applicationId, setApplicationId] = useState<number | ''>('');
  const resolve = useResolveReview();

  const submit = (payload: Parameters<typeof resolve.mutate>[0]['payload']) => {
    resolve.mutate(
      { id: item.id, payload },
      {
        onSuccess: () => toast.success('Resolved'),
        onError: (err: any) =>
          toast.error(err?.response?.data?.message ?? 'Could not resolve this item'),
      }
    );
  };

  const handleCreate = () => {
    if (!company.trim() || !jobTitle.trim()) {
      toast.error('Company and job title are required');
      return;
    }
    submit({
      decision: 'CREATE_APPLICATION',
      company: company.trim(),
      jobTitle: jobTitle.trim(),
      status: status || undefined,
    });
  };

  const handleLink = () => {
    if (applicationId === '') {
      toast.error('Choose an application to link');
      return;
    }
    submit({
      decision: 'LINK_EXISTING',
      applicationId: Number(applicationId),
      status: status || undefined,
    });
  };

  const activeApplications = applications.filter(
    (a) => a.status !== 'ACCEPTED' && a.status !== 'REJECTED'
  );

  return (
    <div style={cardStyle}>
      <div style={{ display: 'flex', justifyContent: 'space-between', gap: 12 }}>
        <div>
          <div style={{ fontWeight: 700, fontSize: 14 }}>{item.emailSubject ?? '(no subject)'}</div>
          <div style={{ color: 'var(--ink-soft)', fontSize: 12.5, marginTop: 4 }}>
            Detected: {item.detectedEventType ?? 'unknown'}
            {item.detectedCompany ? ` · ${item.detectedCompany}` : ''}
            {item.detectedJobTitle ? ` · ${item.detectedJobTitle}` : ''}
            {item.detectedStatus ? ` · ${item.detectedStatus}` : ''}
          </div>
        </div>
        {item.confidence != null && (
          <div style={{ fontFamily: "'IBM Plex Mono', monospace", fontSize: 12, color: 'var(--ink-soft)' }}>
            {Math.round(item.confidence * 100)}% confident
          </div>
        )}
      </div>

      {mode === null && (
        <div style={{ display: 'flex', gap: 8, marginTop: 14 }}>
          <button style={primaryButtonStyle} onClick={() => setMode('create')}>Create application</button>
          <button style={buttonStyle} onClick={() => setMode('link')}>Link to existing</button>
          <button
            style={buttonStyle}
            disabled={resolve.isPending}
            onClick={() => submit({ decision: 'IGNORE' })}
          >
            Ignore
          </button>
        </div>
      )}

      {mode === 'create' && (
        <div style={{ marginTop: 14, display: 'grid', gap: 8 }}>
          <input style={inputStyle} placeholder="Company" value={company} onChange={(e) => setCompany(e.target.value)} />
          <input style={inputStyle} placeholder="Job title" value={jobTitle} onChange={(e) => setJobTitle(e.target.value)} />
          <select style={inputStyle} value={status} onChange={(e) => setStatus(e.target.value as ReviewStatusValue | '')}>
            <option value="">Status (default: Applied)</option>
            {STATUS_OPTIONS.map((s) => <option key={s} value={s}>{s}</option>)}
          </select>
          <div style={{ display: 'flex', gap: 8 }}>
            <button style={primaryButtonStyle} disabled={resolve.isPending} onClick={handleCreate}>Create</button>
            <button style={buttonStyle} onClick={() => setMode(null)}>Back</button>
          </div>
        </div>
      )}

      {mode === 'link' && (
        <div style={{ marginTop: 14, display: 'grid', gap: 8 }}>
          <select
            style={inputStyle}
            value={applicationId}
            onChange={(e) => setApplicationId(e.target.value === '' ? '' : Number(e.target.value))}
          >
            <option value="">Choose an application</option>
            {activeApplications.map((a) => (
              <option key={a.id} value={a.id}>{a.company} · {a.jobTitle} ({a.status})</option>
            ))}
          </select>
          <select style={inputStyle} value={status} onChange={(e) => setStatus(e.target.value as ReviewStatusValue | '')}>
            <option value="">Don't change status</option>
            {STATUS_OPTIONS.map((s) => <option key={s} value={s}>{s}</option>)}
          </select>
          <div style={{ display: 'flex', gap: 8 }}>
            <button style={primaryButtonStyle} disabled={resolve.isPending} onClick={handleLink}>Link</button>
            <button style={buttonStyle} onClick={() => setMode(null)}>Back</button>
          </div>
        </div>
      )}
    </div>
  );
}

function AiReviewPage() {
  const { data: items, isLoading } = useReviewItems();
  const { data: applications } = useLinkableApplications();

  return (
    <div style={{ padding: 28, maxWidth: 760 }}>
      <h1 style={{ fontFamily: "'Sora', sans-serif", fontSize: 18, marginBottom: 4 }}>Email Review</h1>
      <p style={{ color: 'var(--ink-soft)', fontSize: 12.5, marginBottom: 20 }}>
        Emails the automatic sync wasn't sure about. Decide what to do with each one.
      </p>

      {isLoading && <p>Loading...</p>}

      {!isLoading && (items?.length ?? 0) === 0 && (
        <div style={cardStyle}>Nothing needs review right now.</div>
      )}

      {items?.map((item) => (
        <ReviewCard key={item.id} item={item} applications={applications ?? []} />
      ))}
    </div>
  );
}

export default AiReviewPage;