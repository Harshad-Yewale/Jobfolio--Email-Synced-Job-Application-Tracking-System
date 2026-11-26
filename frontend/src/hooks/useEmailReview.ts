import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  getLinkableApplications,
  getReviewCount,
  getReviewItems,
  resolveReviewItem,
} from '../api/emailReviewApi';
import type { ResolveReviewPayload } from '../types/emailReview';

export const useReviewItems = () =>
  useQuery({ queryKey: ['email-review', 'list'], queryFn: getReviewItems });

export const useReviewCount = () =>
  useQuery({ queryKey: ['email-review', 'count'], queryFn: getReviewCount, refetchInterval: 60_000 });

export const useLinkableApplications = () =>
  useQuery({ queryKey: ['applications', 'for-review-linking'], queryFn: getLinkableApplications });

export const useResolveReview = () => {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: ({ id, payload }: { id: number; payload: ResolveReviewPayload }) =>
      resolveReviewItem(id, payload),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['email-review'] });
      queryClient.invalidateQueries({ queryKey: ['applications'] });
      queryClient.invalidateQueries({ queryKey: ['dashboard'] });
    },
  });
};