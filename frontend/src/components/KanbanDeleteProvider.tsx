import { useCallback, useMemo, useState } from 'react';
import type { ReactNode } from 'react';
import toast from 'react-hot-toast';
import { KanbanDeleteContext, useKanbanDelete } from '../hooks/useKanbanDelete';
import type { DeletableApplication } from '../hooks/useKanbanDelete';
import { useDeleteApplication } from '../hooks/useApplication';
import ConfirmDeleteDialog from './ConfirmDeleteDialog';

interface KanbanDeleteProviderProps {
  locked: boolean;
  children: ReactNode;
}

export function KanbanDeleteProvider({ locked, children }: KanbanDeleteProviderProps) {
  const [deleteMode, setDeleteMode] = useState(false);
  const [pending, setPending] = useState<DeletableApplication | null>(null);
  const [wasLocked, setWasLocked] = useState(locked);
  const deleteApplication = useDeleteApplication();

  // Locking the board switches delete mode off and closes any open confirmation,
  // so unlocking later never brings the crosses back on its own.
  // State is adjusted during render here, which is React's documented way to
  // respond to a changed prop without an effect.
  if (locked !== wasLocked) {
    setWasLocked(locked);
    if (locked) {
      setDeleteMode(false);
      setPending(null);
    }
  }

  const toggleDeleteMode = useCallback(() => {
    if (locked) {
      toast('Board is locked — unlock it first to delete applications.');
      return;
    }
    setDeleteMode((on) => !on);
  }, [locked]);

  const requestDelete = useCallback(
    (application: DeletableApplication) => {
      if (!locked) setPending(application);
    },
    [locked],
  );

  const closeDialog = useCallback(() => setPending(null), []);

  const confirmDelete = () => {
    if (!pending) return;

    deleteApplication.mutate(pending.id, {
      onSuccess: () => {
        toast.success('Application deleted');
        setPending(null);
      },
      // The dialog stays open so you can retry or cancel
      onError: () => toast.error('Could not delete the application. Try again.'),
    });
  };

  const value = useMemo(
    () => ({ deleteMode, toggleDeleteMode, requestDelete }),
    [deleteMode, toggleDeleteMode, requestDelete],
  );

  return (
    <KanbanDeleteContext.Provider value={value}>
      {children}
      {pending && (
        <ConfirmDeleteDialog
          title={`${pending.jobTitle} at ${pending.company}`}
          isDeleting={deleteApplication.isPending}
          onConfirm={confirmDelete}
          onCancel={closeDialog}
        />
      )}
    </KanbanDeleteContext.Provider>
  );
}

export function DeleteModeButton({ locked }: { locked: boolean }) {
  const { deleteMode, toggleDeleteMode } = useKanbanDelete();

  return (
    <button
      type="button"
      onClick={toggleDeleteMode}
      aria-pressed={deleteMode}
      // aria-disabled instead of disabled, so a click on a locked board still shows the toast
      aria-disabled={locked}
      title={locked ? 'Unlock the board to delete applications' : undefined}
      style={{
        padding: '10px 16px',
        borderRadius: 8,
        fontSize: 14,
        whiteSpace: 'nowrap',
        cursor: locked ? 'not-allowed' : 'pointer',
        opacity: locked ? 0.6 : 1,
        border: deleteMode ? 'none' : '1px solid var(--line)',
        background: deleteMode ? 'var(--st-rejected)' : 'var(--panel)',
        color: deleteMode ? '#fff' : locked ? 'var(--ink-soft)' : 'var(--ink)',
      }}
    >
      {deleteMode ? 'Done' : 'Delete'}
    </button>
  );
}