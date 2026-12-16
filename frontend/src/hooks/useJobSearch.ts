import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { isAxiosError } from 'axios';
import toast from 'react-hot-toast';
import * as jobsApi from '../api/jobsApi';

const ACCESS_KEY = ['job-search-access'];

export const useJobSearch = () => {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: jobsApi.searchJobs,
    onError: (error) => {
      // The server says this user is locked: refresh access so the unlock panel appears
      if (isAxiosError(error) && error.response?.status === 403) {
        queryClient.invalidateQueries({ queryKey: ACCESS_KEY });
      }
    },
  });
};

export const useJobSearchAccess = () =>
  useQuery({ queryKey: ACCESS_KEY, queryFn: jobsApi.getJobSearchAccess, retry: false });

export const useUnlockJobSearch = () => {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: jobsApi.unlockJobSearch,
    onSuccess: () => {
      // The toast lives here, not in the panel: the panel unmounts as soon as access refreshes
      toast.success('Job search unlocked');
      return queryClient.invalidateQueries({ queryKey: ACCESS_KEY });
    },
  });
};