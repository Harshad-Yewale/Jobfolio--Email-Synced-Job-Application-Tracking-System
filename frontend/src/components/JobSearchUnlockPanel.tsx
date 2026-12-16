import { useState } from 'react';
import { useUnlockJobSearch } from '../hooks/useJobSearch';
import { getApiErrorMessage } from '../utils/apiError';

function JobSearchUnlockPanel() {
  const [code, setCode] = useState('');
  const [message, setMessage] = useState<string | null>(null);
  const unlock = useUnlockJobSearch();

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    if (!code.trim()) return;
    setMessage(null);

    unlock.mutate(code, {
      onError: (error) => {
        setCode('');
        // The server's wording: "2 attempts left", "try again in about 24 hours", etc.
        setMessage(getApiErrorMessage(error, 'Could not unlock job search. Try again.'));
      },
    });
  };

  return (
    <div style={{ background: 'var(--panel)', border: '1px solid var(--line)', borderRadius: 12, padding: 20, maxWidth: 420 }}>
      <h2 style={{ fontSize: 16, margin: '0 0 6px' }}>Job search is locked</h2>
      <p style={{ color: 'var(--ink-soft)', fontSize: 13, margin: '0 0 14px' }}>
        Enter the access code to use job search. Repeated wrong attempts lock it for 24 hours.
      </p>

      <form onSubmit={handleSubmit} style={{ display: 'flex', gap: 8 }}>
        <input
          type="password"
          value={code}
          onChange={(e) => setCode(e.target.value)}
          placeholder="Access code"
          autoComplete="off"
          disabled={unlock.isPending}
          style={{ flex: 1, padding: 10, borderRadius: 8, border: '1px solid var(--line)' }}
        />
        <button
          type="submit"
          disabled={unlock.isPending || !code.trim()}
          style={{ padding: '10px 18px', background: 'var(--accent)', color: '#fff', border: 'none', borderRadius: 8, fontSize: 14 }}
        >
          {unlock.isPending ? 'Checking...' : 'Unlock'}
        </button>
      </form>

      {message && (
        <p role="alert" style={{ color: 'var(--st-rejected)', fontSize: 13, margin: '10px 0 0' }}>
          {message}
        </p>
      )}
    </div>
  );
}

export default JobSearchUnlockPanel;