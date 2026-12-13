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
  ParsedJdResponse,
  LearningProgressItem,
  ProgressStatus,
  SkillClaimView,
  EvidenceView,
  VerificationRequestView,
  TargetRoleView,
  PrivateExplorationView,
  ProjectView,
  ProjectRoleView,
  StaffingComparisonView,
  AssignedTrainingView,
  AssignmentView,
  AuditEventView,
  BenchOverviewView,
  SoftLockView,
  DefenseSessionView,
  DefenseAnswerItem,
  CapacitySyncResultView,
  AlertDispatchResultView,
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
    retentionStatus?: string;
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
  searchLiveJobs(payload: { company?: string; role?: string; jobUrl?: string }): Promise<import('../types/api').LiveJobSearchResponse> {
    return apiRequest<import('../types/api').LiveJobSearchResponse>('/skills/search-live-jobs', {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },
  extractDocumentText(file: File): Promise<{ fileName: string; text: string; wordCount: number; extractedSkills: string[] }> {
    const formData = new FormData();
    formData.append('file', file);
    return apiRequest<{ fileName: string; text: string; wordCount: number; extractedSkills: string[] }>('/skills/extract-document-text', {
      method: 'POST',
      body: formData,
    });
  },
  async extractSkills(jdText: string): Promise<SkillExtractionResponse> {
    return apiRequest<SkillExtractionResponse>('/skills/extract', {
      method: 'POST',
      body: JSON.stringify({ text: jdText }),
    });
  },

  async extractResume(
    file: File | null,
    resumeText: string,
    jobDescription: string,
    persist = true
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
    formData.append('persist', String(persist));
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

  async getCompanyStaffing(): Promise<{
    scope: string;
    totalProjects: number;
    totalProjectRoles: number;
    unfilledProjectSkills: string[];
    scarceSkillsAcrossTeams: string[];
    assignedTrainingsCount: number;
    approvedTrainingsCount: number;
  }> {
    return apiRequest('/analytics/company-staffing');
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

// 8. Claims, Evidence & Verification Service (Phase 2)
export const ClaimsService = {
  getMyClaims(): Promise<SkillClaimView[]> {
    return apiRequest<SkillClaimView[]>('/claims/me');
  },
  saveClaim(payload: {
    skillName: string;
    proficiency?: string;
    evidenceQuote?: string;
    visibility?: string;
  }): Promise<SkillClaimView> {
    return apiRequest<SkillClaimView>('/claims/me', {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },
  submitToEmployer(claimId: number): Promise<SkillClaimView> {
    return apiRequest<SkillClaimView>(`/claims/me/${claimId}/submit`, { method: 'POST' });
  },
  withdrawVisibility(claimId: number): Promise<SkillClaimView> {
    return apiRequest<SkillClaimView>(`/claims/me/${claimId}/withdraw`, { method: 'POST' });
  },
  addEvidence(payload: {
    skillClaimId?: number;
    evidenceType: string;
    title: string;
    urlOrReference?: string;
    visibility?: string;
  }): Promise<EvidenceView> {
    return apiRequest<EvidenceView>('/claims/me/evidence', {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },
  getMyVerifications(): Promise<VerificationRequestView[]> {
    return apiRequest<VerificationRequestView[]>('/claim-verifications/me');
  },
  createVerification(payload: {
    subjectType: string;
    subjectId: number;
    issuerName: string;
    issuerContactEmail?: string;
    contactProvenance: string;
    certificateOrRefId?: string;
    consentGiven: boolean;
    visibilityChoice: string;
  }): Promise<VerificationRequestView> {
    return apiRequest<VerificationRequestView>('/claim-verifications/me', {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },
  appealVerification(requestId: number, reason: string): Promise<VerificationRequestView> {
    return apiRequest<VerificationRequestView>(`/claim-verifications/me/${requestId}/appeal`, {
      method: 'POST',
      body: JSON.stringify({ reason }),
    });
  },
  getAllVerifications(): Promise<VerificationRequestView[]> {
    return apiRequest<VerificationRequestView[]>('/claim-verifications');
  },
  reviewVerification(
    requestId: number,
    payload: { newStatus: string; reviewerNotes?: string; conflictFlag?: boolean; conflictDetails?: string }
  ): Promise<VerificationRequestView> {
    return apiRequest<VerificationRequestView>(`/claim-verifications/${requestId}/review`, {
      method: 'PUT',
      body: JSON.stringify({ ...payload, initiatedByAi: false }),
    });
  },
};

// 9. Private Employee Exploration Service (Phase 3)
export const PrivateExplorationService = {
  getMyTargetRoles(): Promise<TargetRoleView[]> {
    return apiRequest<TargetRoleView[]>('/private-exploration/target-roles');
  },
  createTargetRole(payload: {
    companyName: string;
    roleTitle: string;
    jobDescriptionText?: string;
    requiredSkills?: string[];
    sourceUrl?: string;
  }): Promise<TargetRoleView> {
    return apiRequest<TargetRoleView>('/private-exploration/target-roles', {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },
  analyzeRole(targetRoleId: number): Promise<PrivateExplorationView> {
    return apiRequest<PrivateExplorationView>(`/private-exploration/analyze/${targetRoleId}`, {
      method: 'POST',
    });
  },
  getMyExplorations(): Promise<PrivateExplorationView[]> {
    return apiRequest<PrivateExplorationView[]>('/private-exploration/analyses');
  },
};

// 10. Employer Staffing, Projects & Assigned Training Service (Phase 4)
export const StaffingService = {
  listProjects(): Promise<ProjectView[]> {
    return apiRequest<ProjectView[]>('/staffing/projects');
  },
  createProject(payload: {
    name: string;
    description?: string;
    startDate?: string;
    endDate?: string;
    teamSizeNeeded?: number;
  }): Promise<ProjectView> {
    return apiRequest<ProjectView>('/staffing/projects', {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },
  addProjectRole(
    projectId: number,
    payload: { title: string; requiredSkills: string[]; minAvailabilityPercent?: number }
  ): Promise<ProjectRoleView> {
    return apiRequest<ProjectRoleView>(`/staffing/projects/${projectId}/roles`, {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },
  compareCandidates(projectRoleId: number): Promise<StaffingComparisonView> {
    return apiRequest<StaffingComparisonView>(`/staffing/roles/${projectRoleId}/compare`);
  },
  assignTraining(payload: {
    employeeId: number;
    projectRoleId: number;
    targetSkillName: string;
    rationale: string;
    deadline?: string;
    milestones?: string;
  }): Promise<AssignedTrainingView> {
    return apiRequest<AssignedTrainingView>('/staffing/training', {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },
  getAllTrainings(): Promise<AssignedTrainingView[]> {
    return apiRequest<AssignedTrainingView[]>('/staffing/training');
  },
  getMyTrainings(): Promise<AssignedTrainingView[]> {
    return apiRequest<AssignedTrainingView[]>('/staffing/training/me');
  },
  submitTrainingEvidence(
    trainingId: number,
    payload: { evidenceTitle: string; evidenceUrl?: string }
  ): Promise<AssignedTrainingView> {
    return apiRequest<AssignedTrainingView>(`/staffing/training/${trainingId}/submit`, {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },
  reviewTrainingEvidence(
    trainingId: number,
    payload: { approved: boolean; notes?: string }
  ): Promise<AssignedTrainingView> {
    return apiRequest<AssignedTrainingView>(`/staffing/training/${trainingId}/review`, {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },
  decideAssignment(payload: {
    projectRoleId: number;
    employeeId: number;
    decision: string;
    rationale: string;
    allocationPercent?: number;
    startDate?: string;
    endDate?: string;
    softLockDays?: number;
    holdReason?: string;
  }): Promise<AssignmentView> {
    return apiRequest<AssignmentView>('/staffing/assignments', {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },
  listAssignments(): Promise<AssignmentView[]> {
    return apiRequest<AssignmentView[]>('/staffing/assignments');
  },
  getAuditEvents(): Promise<AuditEventView[]> {
    return apiRequest<AuditEventView[]>('/audit-events');
  },
};

export const BenchService = {
  getOverview(): Promise<BenchOverviewView> {
    return apiRequest<BenchOverviewView>('/staffing/bench/overview');
  },
  createSoftLock(payload: {
    projectRoleId: number;
    employeeId: number;
    allocationPercent: number;
    durationDays: number;
    holdReason: string;
    startDate?: string;
    endDate?: string;
  }): Promise<SoftLockView> {
    return apiRequest<SoftLockView>('/staffing/bench/soft-lock', {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },
  convertSoftLock(assignmentId: number): Promise<AssignmentView> {
    return apiRequest<AssignmentView>(`/staffing/bench/soft-locks/${assignmentId}/convert`, {
      method: 'POST',
    });
  },
  releaseAllocation(
    assignmentId: number,
    payload?: string | { reason?: string; deliveredSkills?: string[]; deliverableSummary?: string; artifactUrl?: string }
  ): Promise<AssignmentView> {
    const body = typeof payload === 'string' ? { reason: payload } : (payload || {});
    return apiRequest<AssignmentView>(`/staffing/bench/allocations/${assignmentId}/release`, {
      method: 'POST',
      body: JSON.stringify(body),
    });
  },
  sweepExpiredSoftLocks(): Promise<{ sweptCount: number; sweptAt: string }> {
    return apiRequest<{ sweptCount: number; sweptAt: string }>('/staffing/bench/soft-locks/sweep-expired', {
      method: 'POST',
    });
  },
  syncCsv(payload: { sourceSystem: string; csvContent: string }): Promise<CapacitySyncResultView> {
    return apiRequest<CapacitySyncResultView>('/staffing/bench/sync/csv', {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },
  dispatchAlerts(payload: {
    channel: 'SLACK' | 'TEAMS' | 'WEBHOOK';
    webhookUrl?: string;
    dryRun: boolean;
    holdExpiryWindowHours: number;
    rollOffHorizonDays: number;
  }): Promise<AlertDispatchResultView> {
    return apiRequest<AlertDispatchResultView>('/staffing/bench/alerts/dispatch', {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },
};

export const DefenseGateService = {
  listMySessions(): Promise<DefenseSessionView[]> {
    return apiRequest<DefenseSessionView[]>('/private-defense/sessions');
  },
  startSession(payload: {
    skillClaimId?: number;
    skillName: string;
    workTitle: string;
    artifactSnippet: string;
    artifactUrl?: string;
    aiAssistedDisclosure?: boolean;
  }): Promise<DefenseSessionView> {
    return apiRequest<DefenseSessionView>('/private-defense/sessions', {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },
  submitAnswers(sessionId: number, answers: DefenseAnswerItem[]): Promise<DefenseSessionView> {
    return apiRequest<DefenseSessionView>(`/private-defense/sessions/${sessionId}/submit`, {
      method: 'POST',
      body: JSON.stringify({ answers }),
    });
  },
  promoteSession(sessionId: number): Promise<DefenseSessionView> {
    return apiRequest<DefenseSessionView>(`/private-defense/sessions/${sessionId}/promote`, {
      method: 'POST',
    });
  },
};
