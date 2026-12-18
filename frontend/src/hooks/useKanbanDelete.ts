import { createContext, useContext } from 'react';

export interface DeletableApplication {
  id: number;
  jobTitle: string;
  company: string;
}

interface KanbanDeleteContextValue {
  deleteMode: boolean;
  toggleDeleteMode: () => void;
  requestDelete: (application: DeletableApplication) => void;
}

// Safe defaults: a card rendered outside the provider simply shows no delete button
export const KanbanDeleteContext = createContext<KanbanDeleteContextValue>({
  deleteMode: false,
  toggleDeleteMode: () => {},
  requestDelete: () => {},
});

export const useKanbanDelete = () => useContext(KanbanDeleteContext);