export type ReviewDecision = 'LINK_EXISTING' | 'CREATE_APPLICATION' | 'IGNORE';

export type ReviewStatusValue =
  | 'APPLIED' | 'RECEIVED' | 'ASSESSMENT' | 'INTERVIEW'
  | 'OFFER' | 'ACCEPTED' | 'REJECTED';

export interface ReviewItem {
  id: number;
  emailSubject: string | null;
  detectedEventType: string | null;
  detectedCompany: string | null;
  detectedJobTitle: string | null;
  detectedStatus: ReviewStatusValue | null;
  confidence: number | null;
  processedAt: string;
}

export interface ResolveReviewPayload {
  decision: ReviewDecision;
  applicationId?: number;
  company?: string;
  jobTitle?: string;
  status?: ReviewStatusValue;
  location?: string;
  source?: string;
}

export interface LinkableApplication {
  id: number;
  company: string;
  jobTitle: string;
  status: string;
}