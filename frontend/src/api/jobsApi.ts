import axiosInstance from './axiosInstance';
import type { JobSearchAccess, JobSearchPayload, JobSearchResponse } from '../types/job';

export const searchJobs = async (payload: JobSearchPayload): Promise<JobSearchResponse> => {
  const res = await axiosInstance.post('/api/jobs/search', payload);
  return res.data;
};

export const getJobSearchAccess = async (): Promise<JobSearchAccess> => {
  const res = await axiosInstance.get('/api/jobs/access');
  return res.data;
};

export const unlockJobSearch = async (code: string): Promise<JobSearchAccess> => {
  const res = await axiosInstance.post('/api/jobs/unlock', { code });
  return res.data;
};