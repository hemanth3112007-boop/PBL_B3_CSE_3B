import { apiRequest } from './apiClient';
import {
  AuthLoginData,
  UserSummary,
  Course,
  Batch,
  Trainee,
  Enrollment,
  Assessment,
  Certification,
  PublicCertificateVerification,
  EmploymentOutcome,
  FollowUpRecord,
  EmploymentVerification,
  SkillExtractionResponse,
  SkillGapResultRaw,
  SkillGapResult,
  CurriculumRecommendation,
  CurriculumActionType,
  CurriculumStatus,
  AnalyticsOverviewDTO,
  LongitudinalRowDTO,
  SalaryBandDistributionDTO,
  CoursePerformanceDTO,
  SkillGapSummaryDTO,
  DistrictPerformanceDTO,
  ResumeCheckResponse,
  JobRequirement,
  SavedResumeRecord,
  CompanyRoleIntelResult,
  LearningProgressItem,
  ProgressStatus,
} from '../types/api';
import {
  normalizeAssessment,
  normalizeBatch,
  normalizeCourse,
  normalizeCoursePerformance,
  normalizeEmploymentOutcome,
  normalizeEnrollment,
  normalizeFollowUp,
  normalizeLongitudinal,
  normalizeOverview,
  normalizeRecommendation,
  normalizeSkillGapResult,
  normalizeTrainee,
  normalizeVerification,
} from '../utils/normalizers';

// 1. Authentication & User Profile Service
export const AuthService = {
  async register(payload: {
    username: string;
    email: string;
    password: string;
    fullName: string;
  }): Promise<AuthLoginData> {
    const data = await apiRequest<AuthLoginData>('/auth/register', {
      method: 'POST',
      body: JSON.stringify(payload),
    });
    if (data?.token && typeof window !== 'undefined') {
      localStorage.setItem('auth_token', data.token);
    }
    return data;
  },

  async login(credentials: { username?: string; usernameOrEmail?: string; password: string }): Promise<AuthLoginData> {
    const userVal = credentials.usernameOrEmail || credentials.username || '';
    const data = await apiRequest<AuthLoginData>('/auth/login', {
      method: 'POST',
      body: JSON.stringify({ usernameOrEmail: userVal, password: credentials.password }),
    });
    if (data?.token && typeof window !== 'undefined') {
      localStorage.setItem('auth_token', data.token);
    }
    return data;
  },

  async getProfile(): Promise<UserSummary> {
    return apiRequest<UserSummary>('/auth/me');
  },

  logout(): void {
    if (typeof window !== 'undefined') {
      localStorage.removeItem('auth_token');
      localStorage.removeItem('token');
    }
  },
};

// 2. Training Core Service (Courses, Batches, Trainees, Certifications)
export const TrainingService = {
  async getCourses(): Promise<Course[]> {
    const rows = await apiRequest<any[]>('/courses');
    return rows.map(normalizeCourse);
  },

  async getBatches(): Promise<Batch[]> {
    const rows = await apiRequest<any[]>('/batches');
    return rows.map(normalizeBatch);
  },

  async getTrainees(): Promise<Trainee[]> {
    const rows = await apiRequest<any[]>('/trainees');
    return rows.map(normalizeTrainee);
  },

  async getMyTrainee(): Promise<Trainee> {
    return normalizeTrainee(await apiRequest<any>('/trainees/me'));
  },

  async getMyEnrollments(): Promise<Enrollment[]> {
    const rows = await apiRequest<any[]>('/enrollments/me');
    return rows.map(normalizeEnrollment);
  },

  async getEnrollments(): Promise<Enrollment[]> {
    const rows = await apiRequest<any[]>('/enrollments');
    return rows.map(normalizeEnrollment);
  },

  async getAssessments(enrollmentId: number): Promise<Assessment[]> {
    const rows = await apiRequest<any[]>(`/assessments/enrollment/${enrollmentId}`);
    return rows.map(normalizeAssessment);
  },

  async createTrainee(payload: {
    traineeCode: string;
    firstName: string;
    lastName: string;
    email: string;
    phone: string;
    district?: string;
    educationLevel?: string;
    consentGiven: boolean;
  }): Promise<Trainee> {
    return normalizeTrainee(await apiRequest<any>('/trainees', { method: 'POST', body: JSON.stringify(payload) }));
  },

  async importTraineesCsv(file: File): Promise<Trainee[]> {
    const formData = new FormData();
    formData.append('file', file);
    const rows = await apiRequest<any[]>('/trainees/import-csv', { method: 'POST', body: formData });
    return rows.map(normalizeTrainee);
  },

  async enrollTrainee(traineeId: number, batchId: number): Promise<Enrollment> {
    return normalizeEnrollment(await apiRequest<any>('/enrollments', {
      method: 'POST',
      body: JSON.stringify({ traineeId, batchId }),
    }));
  },

  async getCertifications(): Promise<Certification[]> {
    return apiRequest<Certification[]>('/certifications/me');
  },

  async verifyPublicCertificate(certNo: string): Promise<PublicCertificateVerification> {
    return apiRequest<PublicCertificateVerification>(`/certifications/verify/${encodeURIComponent(certNo)}`);
  },
};

// 3. Employment Intelligence Service
export const EmploymentService = {
  async getMyFollowUps(): Promise<FollowUpRecord[]> {
    const rows = await apiRequest<any[]>('/follow-ups/me');
    return rows.map(normalizeFollowUp);
  },

  async respondToFollowUp(id: number, payload: {
    responseStatus: 'RESPONDED';
    reportedStatus: string;
    currentJobRole?: string;
    currentOrganization?: string;
    currentSalaryBand?: string;
  }): Promise<FollowUpRecord> {
    return normalizeFollowUp(await apiRequest<any>(`/follow-ups/${id}/respond`, {
      method: 'POST', body: JSON.stringify(payload),
    }));
  },
  async getMyOutcomes(): Promise<EmploymentOutcome[]> {
    const rows = await apiRequest<any[]>('/employment/me');
    return rows.map(normalizeEmploymentOutcome);
  },

  async recordMyOutcome(payload: {
    status: string;
    organization?: string;
    jobRole?: string;
    salaryBand?: string;
    jobRelevance?: string;
    courseId?: number;
  }): Promise<EmploymentOutcome> {
    const row = await apiRequest<any>('/employment/me', {
      method: 'POST',
      body: JSON.stringify(payload),
    });
    return normalizeEmploymentOutcome(row);
  },

  async getOutcomes(): Promise<EmploymentOutcome[]> {
    const rows = await apiRequest<any[]>('/employment');
    return rows.map(normalizeEmploymentOutcome);
  },

  async getFollowUps(): Promise<FollowUpRecord[]> {
    const rows = await apiRequest<any[]>('/follow-ups');
    return rows.map(normalizeFollowUp);
  },

  async getVerifications(): Promise<EmploymentVerification[]> {
    const rows = await apiRequest<any[]>('/verifications');
    return rows.map(normalizeVerification);
  },

  async reviewVerification(
    id: number,
    verificationStatus: 'VERIFIED' | 'FLAGGED_CONFLICT' | 'REJECTED',
    reviewNotes: string
  ): Promise<EmploymentVerification> {
    const row = await apiRequest<any>(`/verifications/${id}/review`, {
      method: 'PUT',
      body: JSON.stringify({
        status: verificationStatus === 'FLAGGED_CONFLICT' ? 'CONFLICT_DETECTED' : verificationStatus,
        conflictFlag: verificationStatus === 'FLAGGED_CONFLICT',
        conflictDetails: verificationStatus === 'FLAGGED_CONFLICT' ? reviewNotes : undefined,
        verificationNotes: reviewNotes,
      }),
    });
    return normalizeVerification(row);
  },
};

// 4. Skills & Gaps Engine Service
export const SkillsService = {
  async extractSkills(jdText: string): Promise<SkillExtractionResponse> {
    return apiRequest<SkillExtractionResponse>('/skills/extract', {
      method: 'POST',
      body: JSON.stringify({ text: jdText }),
    });
  },

  async extractResume(
    file: File | null,
    resumeText: string,
    jobDescription: string
  ): Promise<ResumeCheckResponse> {
    const formData = new FormData();
    if (file) {
      formData.append('file', file);
    }
    if (resumeText.trim()) {
      formData.append('resumeText', resumeText);
    }
    if (jobDescription.trim()) {
      formData.append('jobDescription', jobDescription);
    }
    return apiRequest<ResumeCheckResponse>('/skills/extract-resume', {
      method: 'POST',
      body: formData,
    });
  },

  async getJobs(): Promise<JobRequirement[]> {
    return apiRequest<JobRequirement[]>('/jobs');
  },

  async getMyResume(): Promise<SavedResumeRecord | null> {
    return apiRequest<SavedResumeRecord | null>('/skills/my-resume');
  },

  async updateMyResume(updates: Partial<SavedResumeRecord>): Promise<SavedResumeRecord> {
    return apiRequest<SavedResumeRecord>('/skills/my-resume', {
      method: 'PUT',
      body: JSON.stringify(updates),
    });
  },

  async fetchCompanyRoleIntel(company: string, role: string): Promise<CompanyRoleIntelResult> {
    return apiRequest<CompanyRoleIntelResult>('/skills/fetch-company-role', {
      method: 'POST',
      body: JSON.stringify({ company, role }),
    });
  },

  async analyzeGap(traineeSkills: string[], requiredSkills: string[]): Promise<SkillGapResult> {
    const raw = await apiRequest<SkillGapResultRaw>('/skill-gap/instant', {
      method: 'POST',
      body: JSON.stringify({
        traineeSkills,
        requiredSkills,
      }),
    });
    return normalizeSkillGapResult(raw);
  },

  async getRecommendations(filters?: {
    actionType?: CurriculumActionType;
    status?: CurriculumStatus;
  }): Promise<CurriculumRecommendation[]> {
    const params = new URLSearchParams();
    if (filters?.status) params.append('status', filters.status);
    const query = params.toString() ? `?${params.toString()}` : '';
    const rows = await apiRequest<any[]>(`/recommendations${query}`);
    const normalized = rows.map(normalizeRecommendation);
    return filters?.actionType ? normalized.filter(row => row.actionType === filters.actionType) : normalized;
  },

  async createRecommendation(payload: {
    courseId: number; title: string; actionType: CurriculumActionType;
    justification: string; suggestedTopics: string; targetCohort: string; hypothesisNote: string;
  }): Promise<CurriculumRecommendation> {
    return normalizeRecommendation(await apiRequest<any>('/recommendations', {
      method: 'POST', body: JSON.stringify(payload),
    }));
  },

  async recordCohortResult(id: number, measuredOutcomeResult: string): Promise<CurriculumRecommendation> {
    return normalizeRecommendation(await apiRequest<any>(`/recommendations/${id}/cohort-result`, {
      method: 'PUT', body: JSON.stringify({ measuredOutcomeResult }),
    }));
  },

  async updateRecommendationStatus(
    id: number,
    status: CurriculumStatus,
    reviewNotes: string
  ): Promise<CurriculumRecommendation> {
    const row = await apiRequest<any>(`/recommendations/${id}/status`, {
      method: 'PUT',
      body: JSON.stringify({ status }),
    });
    return normalizeRecommendation(row);
  },
};

// 5. Analytics & Performance Intelligence Service
export const AnalyticsService = {
  async getOverview(): Promise<AnalyticsOverviewDTO> {
    return normalizeOverview(await apiRequest<any>('/analytics/overview'));
  },

  async getLongitudinal(): Promise<LongitudinalRowDTO[]> {
    const rows = await apiRequest<any[]>('/analytics/longitudinal');
    return rows.map(normalizeLongitudinal);
  },

  async getSalaryBands(): Promise<SalaryBandDistributionDTO[]> {
    return apiRequest<SalaryBandDistributionDTO[]>('/analytics/salary-bands');
  },

  async getCoursePerformance(): Promise<CoursePerformanceDTO[]> {
    const rows = await apiRequest<any[]>('/analytics/course-performance');
    return rows.map(normalizeCoursePerformance);
  },

  async getSkillGapSummary(): Promise<SkillGapSummaryDTO[]> {
    return apiRequest<SkillGapSummaryDTO[]>('/analytics/skill-gap-summary');
  },

  async getDistricts(): Promise<DistrictPerformanceDTO[]> {
    return apiRequest<DistrictPerformanceDTO[]>('/analytics/districts');
  },
};

export const LearningProgressService = {
  getMine(): Promise<LearningProgressItem[]> {
    return apiRequest<LearningProgressItem[]>('/learning-progress/me');
  },
  setCompleted(taskId: string, completed: boolean): Promise<LearningProgressItem> {
    return apiRequest<LearningProgressItem>(`/learning-progress/me/${encodeURIComponent(taskId)}`, {
      method: 'PUT',
      body: JSON.stringify({
        completed,
        status: completed ? 'COMPLETED' : 'NOT_STARTED',
      }),
    });
  },
  setStatus(taskId: string, status: ProgressStatus): Promise<LearningProgressItem> {
    return apiRequest<LearningProgressItem>(`/learning-progress/me/${encodeURIComponent(taskId)}`, {
      method: 'PUT',
      body: JSON.stringify({
        completed: status === 'COMPLETED',
        status,
      }),
    });
  },
};
