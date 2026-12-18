import { useEffect, useRef } from 'react';
import { createPortal } from 'react-dom';

interface ConfirmDeleteDialogProps {
  title: string;
  isDeleting: boolean;
  onConfirm: () => void;
  onCancel: () => void;
}

const buttonBase = {
  padding: '8px 14px',
  borderRadius: 8,
  fontSize: 13,
  cursor: 'pointer',
} as const;

function ConfirmDeleteDialog({ title, isDeleting, onConfirm, onCancel }: ConfirmDeleteDialogProps) {
  const cancelRef = useRef<HTMLButtonElement>(null);

  useEffect(() => {
    // Focus starts on Cancel, so pressing Enter by reflex can't delete anything
    cancelRef.current?.focus();
  }, []);

  useEffect(() => {
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape' && !isDeleting) onCancel();
    };
    document.addEventListener('keydown', onKeyDown);
    return () => document.removeEventListener('keydown', onKeyDown);
  }, [isDeleting, onCancel]);

  return createPortal(
    <div
      onClick={() => {
        if (!isDeleting) onCancel();
      }}
      style={{
        position: 'fixed',
        inset: 0,
        background: 'rgba(20, 23, 31, 0.45)',
        display: 'flex',
        alignItems: 'center',
        justifyContent: 'center',
        zIndex: 1000,
        padding: 16,
      }}
    >
      <div
        role="dialog"
        aria-modal="true"
        aria-labelledby="confirm-delete-title"
        onClick={(e) => e.stopPropagation()}
        style={{
          background: 'var(--panel)',
          borderRadius: 12,
          padding: 22,
          width: '100%',
          maxWidth: 400,
          boxShadow: '0 10px 40px rgba(0, 0, 0, 0.25)',
        }}
      >
        <h2 id="confirm-delete-title" style={{ fontSize: 16, margin: '0 0 8px', wordBreak: 'break-word' }}>
          Do you want to delete {title}?
        </h2>
        <p style={{ color: 'var(--ink-soft)', fontSize: 13, margin: '0 0 18px' }}>
          Its status history is deleted too. This can't be undone.
        </p>
        <div style={{ display: 'flex', gap: 8, justifyContent: 'flex-end' }}>
          <button
            ref={cancelRef}
            type="button"
            onClick={onCancel}
            disabled={isDeleting}
            style={{ ...buttonBase, border: '1px solid var(--line)', background: 'var(--panel)', color: 'var(--ink)' }}
          >
            Cancel
          </button>
          <button
            type="button"
            onClick={onConfirm}
            disabled={isDeleting}
            style={{ ...buttonBase, border: 'none', background: 'var(--st-rejected)', color: '#fff' }}
          >
            {isDeleting ? 'Deleting...' : 'Yes, delete'}
          </button>
        </div>
      </div>
    </div>,
    document.body,
  );
}

export default ConfirmDeleteDialog;