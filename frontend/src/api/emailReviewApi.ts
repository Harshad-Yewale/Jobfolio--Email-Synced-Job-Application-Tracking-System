import axiosInstance from './axiosInstance';
import type { LinkableApplication, ResolveReviewPayload, ReviewItem } from '../types/emailReview';

export const getReviewItems = async (): Promise<ReviewItem[]> => {
  const res = await axiosInstance.get('/api/email-ai/review');
  return res.data;
};

export const getReviewCount = async (): Promise<number> => {
  const res = await axiosInstance.get('/api/email-ai/review/count');
  return res.data.count;
};

export const resolveReviewItem = async (id: number, payload: ResolveReviewPayload): Promise<void> => {
  await axiosInstance.post(`/api/email-ai/review/${id}/resolve`, payload);
};

export const getLinkableApplications = async (): Promise<LinkableApplication[]> => {
  const res = await axiosInstance.get('/api/applications');
  return res.data;
};