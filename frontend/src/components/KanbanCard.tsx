import { useDraggable } from '@dnd-kit/core';
import type { Application, ApplicationStatus } from '../types/application';
import { useKanbanDelete } from '../hooks/useKanbanDelete';

const TERMINAL_STATUSES: ApplicationStatus[] = ['ACCEPTED', 'REJECTED'];

interface KanbanCardProps {
  application: Application;
  onCardClick: (applicationId: number) => void;
  locked: boolean;
  onLockedDragAttempt: () => void;
}

function KanbanCard({ application, onCardClick, locked, onLockedDragAttempt }: KanbanCardProps) {
  const isTerminal = TERMINAL_STATUSES.includes(application.status);
  const { deleteMode, requestDelete } = useKanbanDelete();

  const { attributes, listeners, setNodeRef, transform, isDragging } = useDraggable({
    id: application.id,
    disabled: isTerminal || locked,
  });

  const style: React.CSSProperties = {
    background: 'var(--panel)',
    border: '1px solid var(--line)',
    borderRadius: 10,
    // Extra room on the right while delete mode is on, so the cross never covers the text
    padding: deleteMode ? '12px 40px 12px 12px' : 12,
    cursor: isTerminal ? 'pointer' : locked ? 'not-allowed' : 'grab',
    opacity: isDragging ? 0.4 : 1,
    transform: transform ? `translate(${transform.x}px, ${transform.y}px)` : undefined,
    zIndex: isDragging ? 10 : 'auto',
    // Always relative (it was 'static' when idle) so the delete cross can be positioned against the card
    position: 'relative',
  };

  const handleMouseDown = () => {
    if (locked && !isTerminal) {
      onLockedDragAttempt();
    }
  };

  return (
    <div
      ref={setNodeRef}
      style={style}
      {...listeners}
      {...attributes}
      onMouseDown={handleMouseDown}
      onClick={() => onCardClick(application.id)}
    >
      <div style={{ fontSize: 14, fontWeight: 600, marginBottom: 2 }}>{application.company}</div>
      <div style={{ fontSize: 13, color: 'var(--ink-soft)', marginBottom: 8 }}>{application.jobTitle}</div>
      <div style={{ fontSize: 11, fontWeight: 600, marginBottom: 2 }}>{application.jobUrl}</div>
      <div style={{ display: 'flex', alignItems: 'center', gap: 6, flexWrap: 'wrap' }}>
        {application.lastStatusSource === 'EMAIL_SYNC' && (
          <span style={{ fontSize: 9, background: 'var(--accent-soft)', color: 'var(--accent)', padding: '2px 6px', borderRadius: 20, fontWeight: 700 }}>
            AUTO-DETECTED
          </span>
        )}
        <span className="mono" style={{ fontSize: 11, color: 'var(--ink-soft)' }}>
          {new Date(application.updatedAt).toLocaleDateString()}
        </span>
      </div>

      {deleteMode && (
        <button
          type="button"
          aria-label={`Delete ${application.jobTitle} at ${application.company}`}
          title="Delete"
          onClick={(e) => {
            e.stopPropagation(); // don't also open the timeline
            requestDelete(application);
          }}
          // A drag, the "board is locked" toast and a keyboard drag all start from
          // these three events, so the cross stops each of them
          onPointerDown={(e) => e.stopPropagation()}
          onMouseDown={(e) => e.stopPropagation()}
          onKeyDown={(e) => e.stopPropagation()}
          style={{
            position: 'absolute',
            top: '50%',
            right: 8,
            transform: 'translateY(-50%)',
            width: 22,
            height: 22,
            padding: 0,
            borderRadius: '50%',
            border: 'none',
            background: 'var(--st-rejected)',
            color: '#fff',
            fontSize: 14,
            lineHeight: 1,
            cursor: 'pointer',
          }}
        >
          ×
        </button>
      )}
    </div>
  );
}

export default KanbanCard;