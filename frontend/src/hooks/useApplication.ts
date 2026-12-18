import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import * as applicationsApi from '../api/applicationsApi';
import type { ApplicationStatus } from '../types/application';

export const useApplications = () =>
  useQuery({ queryKey: ['applications'], queryFn: applicationsApi.getApplications });

export const useTimeline = (id: number | null) =>
  useQuery({
    queryKey: ['applications', id, 'timeline'],
    queryFn: () => applicationsApi.getTimeline(id as number),
    enabled: id !== null,
  });

export const useUpdateApplicationStatus = () => {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ id, status }: { id: number; status: ApplicationStatus }) =>
      applicationsApi.updateApplicationStatus(id, status),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['applications'] });
    },
  });
};

export const useDeleteApplication = () => {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: applicationsApi.deleteApplication,
    // onSettled, not onSuccess: after a failed delete the board refreshes too,
    // which helps if the card was already deleted elsewhere
    onSettled: () => {
      queryClient.invalidateQueries({ queryKey: ['applications'] });
      queryClient.invalidateQueries({ queryKey: ['dashboard'] });
    },
  });
};

export const useCreateApplication = () => {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: applicationsApi.createApplication,
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['applications'] });
    },
  });
};