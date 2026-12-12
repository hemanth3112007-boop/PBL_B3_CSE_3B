import {
  AnalyticsOverviewDTO,
  Assessment,
  Batch,
  Course,
  CoursePerformanceDTO,
  CurriculumRecommendation,
  EmploymentOutcome,
  EmploymentVerification,
  Enrollment,
  FollowUpRecord,
  LongitudinalRowDTO,
  SkillGapResultRaw,
  SkillGapResult,
  Trainee,
} from '../types/api';

type JsonRecord = Record<string, any>;

/**
 * Splits comma-separated skills like "Java, Spring Boot, SQL" into a clean string array.
 * Trims whitespace, eliminates duplicates, and removes empty tokens.
 */
export function parseCommaSeparatedSkills(raw: string | undefined | null): string[] {
  if (!raw || typeof raw !== 'string') return [];
  const items = raw
    .split(',')
    .map((s) => s.trim())
    .filter((s) => s.length > 0);
  return Array.from(new Set(items));
}

/**
 * Normalizes a raw skill gap response from the Spring Boot API,
 * converting comma-delimited strings to string arrays.
 */
export function normalizeSkillGapResult(raw: SkillGapResultRaw): SkillGapResult {
  return {
    matchPercentage: typeof raw.matchPercentage === 'number' ? raw.matchPercentage : 0,
    matchedSkills: parseCommaSeparatedSkills(raw.matchedSkills),
    missingSkills: parseCommaSeparatedSkills(raw.missingSkills),
    matchLevel: raw.matchLevel || 'MODERATE_MATCH',
    aiExplanation: raw.aiExplanation || '',
    analyzedAt: raw.analyzedAt || new Date().toISOString(),
  };
}

export function normalizeCourse(raw: JsonRecord): Course {
  return {
    id: raw.id,
    code: raw.code ?? raw.courseCode ?? '',
    title: raw.title ?? '',
    sector: raw.sector ?? raw.domainSector ?? '',
    durationInWeeks: raw.durationInWeeks ?? raw.durationWeeks ?? 0,
    provider: raw.provider ?? raw.providerName ?? '',
    district: raw.district ?? '',
    active: raw.active ?? true,
  };
}

export function normalizeBatch(raw: JsonRecord): Batch {
  return {
    id: raw.id,
    code: raw.code ?? raw.batchCode ?? '',
    course: normalizeCourse(raw.course ?? {}),
    startDate: raw.startDate ?? '',
    endDate: raw.endDate ?? '',
    trainer: raw.trainer ?? raw.trainerName ?? '',
    maxCapacity: raw.maxCapacity ?? 0,
    active: raw.active ?? true,
  };
}

export function normalizeTrainee(raw: JsonRecord): Trainee {
  const joinedName = [raw.firstName, raw.lastName].filter(Boolean).join(' ').trim();
  return {
    id: raw.id,
    code: raw.code ?? raw.traineeCode ?? '',
    name: raw.name ?? joinedName,
    email: raw.email ?? '',
    phone: raw.phone ?? '',
    district: raw.district ?? '',
    dateOfBirth: raw.dateOfBirth ?? '',
    gender: raw.gender ?? '',
    educationLevel: raw.educationLevel ?? '',
    consent: raw.consent ?? raw.consentGiven ?? false,
    active: raw.active ?? true,
  };
}

export function normalizeEnrollment(raw: JsonRecord): Enrollment {
  return {
    id: raw.id,
    trainee: raw.trainee ? normalizeTrainee(raw.trainee) : undefined,
    batch: raw.batch ? normalizeBatch(raw.batch) : undefined,
    status: raw.status ?? 'ENROLLED',
    attendancePercentage: raw.attendancePercentage ?? 0,
    averageAssessmentScore: raw.averageAssessmentScore ?? raw.assessmentScore ?? 0,
    certificationIssued: raw.certificationIssued ?? false,
    certifiedAt: raw.certifiedAt,
  };
}

export function normalizeAssessment(raw: JsonRecord): Assessment {
  return {
    id: raw.id,
    name: raw.name ?? raw.assessmentName ?? '',
    score: raw.score ?? 0,
    maxScore: raw.maxScore ?? 0,
    passed: raw.passed ?? (Number(raw.score ?? 0) >= Number(raw.maxScore ?? 0) * 0.5),
    date: raw.date ?? raw.assessmentDate ?? '',
  };
}

export function normalizeEmploymentOutcome(raw: JsonRecord): EmploymentOutcome {
  return {
    id: raw.id,
    status: raw.status ?? 'OUTCOME_UNKNOWN',
    role: raw.role ?? raw.jobRole ?? '',
    organization: raw.organization ?? '',
    sector: raw.sector ?? raw.industrySector ?? '',
    employmentType: raw.employmentType ?? '',
    salaryBand: raw.salaryBand ?? 'UNDISCLOSED',
    exactSalary: raw.exactSalary ?? raw.exactMonthlySalary,
    joiningDate: raw.joiningDate ?? '',
    retentionStatus: raw.retentionStatus ?? 'NOT_APPLICABLE',
    jobRelevance: raw.jobRelevance ?? 'UNKNOWN',
    verificationSource: raw.verificationSource ?? 'SELF_REPORTED',
    verificationStatus: raw.verificationStatus ?? 'UNVERIFIED',
    dataQualityLabel: raw.dataQualityLabel ?? 'LOW_CONFIDENCE',
  };
}

export function normalizeFollowUp(raw: JsonRecord): FollowUpRecord {
  const milestoneText = String(raw.milestone ?? '');
  const milestone = milestoneText.includes('12') ? 12 : milestoneText.includes('6') ? 6 : 3;
  const channel = String(raw.channel ?? 'WEB').toLowerCase();
  const channelLabel = channel === 'whatsapp' ? 'WhatsApp' : channel === 'sms' ? 'SMS' : (channel === 'phone' || channel === 'staff_call') ? 'Phone' : 'Web';
  return {
    id: raw.id,
    milestone,
    scheduledDate: raw.scheduledDate ?? '',
    contactDate: raw.contactDate ?? '',
    channel: channelLabel,
    responseStatus: raw.responseStatus ?? 'PENDING',
    reportedStatus: raw.reportedStatus ?? 'OUTCOME_UNKNOWN',
    currentRole: raw.currentRole ?? raw.currentJobRole,
    organization: raw.organization ?? raw.currentOrganization,
    salaryBand: raw.salaryBand ?? raw.currentSalaryBand,
  };
}

export function normalizeVerification(raw: JsonRecord): EmploymentVerification {
  return {
    id: raw.id,
    status: raw.status ?? (raw.conflictFlag ? 'CONFLICT_DETECTED' : 'PENDING_REVIEW'),
    evidenceType: raw.evidenceType ?? '',
    documentUrl: raw.documentUrl ?? raw.evidenceDocumentUrl,
    employerContact: raw.employerContact ?? raw.employerContactPerson ?? raw.employerContactEmail,
    conflict: raw.conflict ?? raw.conflictFlag ?? false,
    conflictDetails: raw.conflictDetails,
    confidenceScore: raw.confidenceScore ?? 0,
    dataQualityLabel: raw.dataQualityLabel ?? 'LOW_CONFIDENCE',
  };
}

export function normalizeOverview(raw: JsonRecord): AnalyticsOverviewDTO {
  return {
    totalTrainees: raw.totalTrainees ?? 0,
    completed: raw.completed ?? raw.totalCompleted ?? 0,
    employed: raw.employed ?? raw.totalEmployed ?? 0,
    selfEmployed: raw.selfEmployed ?? raw.totalSelfEmployed ?? 0,
    apprenticeship: raw.apprenticeship ?? raw.totalApprenticeship ?? 0,
    furtherEducation: raw.furtherEducation ?? raw.totalFurtherEducation ?? 0,
    unemployed: raw.unemployed ?? raw.totalUnemployed ?? 0,
    unknown: raw.unknown ?? raw.totalOutcomeUnknown ?? 0,
    positiveOutcomeRate: raw.positiveOutcomeRate ?? 0,
    rawPlacementRate: raw.rawPlacementRate ?? 0,
    verificationRate: raw.verificationRate ?? 0,
    activeCoursesCount: raw.activeCoursesCount ?? 0,
    activeJobOpeningsCount: raw.activeJobOpeningsCount ?? 0,
    recommendationsCount: raw.recommendationsCount ?? raw.totalRecommendationsCount ?? 0,
  };
}

export function normalizeLongitudinal(raw: JsonRecord): LongitudinalRowDTO {
  const text = String(raw.milestone ?? '');
  return {
    milestone: text.includes('12') ? 12 : text.includes('6') ? 6 : 3,
    totalFollowedUp: raw.totalFollowedUp ?? 0,
    stillEmployed: raw.stillEmployed ?? 0,
    promoted: raw.promoted ?? 0,
    changedJob: raw.changedJob ?? 0,
    leftJob: raw.leftJob ?? 0,
    outcomeUnknown: raw.outcomeUnknown ?? 0,
    retentionRate: raw.retentionRate ?? 0,
  };
}

export function normalizeCoursePerformance(raw: JsonRecord): CoursePerformanceDTO {
  return {
    courseCode: raw.courseCode ?? '',
    courseTitle: raw.courseTitle ?? raw.title ?? '',
    enrolledCount: raw.enrolledCount ?? 0,
    completedCount: raw.completedCount ?? 0,
    employedCount: raw.employedCount ?? 0,
    employmentRate: raw.employmentRate ?? 0,
    retentionRate: raw.retentionRate ?? 0,
    trainingRelevanceRate: raw.trainingRelevanceRate ?? 0,
    averageSkillMatch: raw.averageSkillMatch ?? raw.avgSkillMatchPercentage ?? 0,
    performanceTier: raw.performanceTier ?? 'NEEDS_CURRICULUM_IMPROVEMENT',
  };
}

export function normalizeRecommendation(raw: JsonRecord): CurriculumRecommendation {
  return {
    id: raw.id,
    title: raw.title ?? '',
    actionType: raw.actionType ?? 'CURRICULUM_UPDATE',
    justification: raw.justification ?? '',
    suggestedTopics: raw.suggestedTopics ?? '',
    targetCohort: raw.targetCohort ?? '',
    status: raw.status ?? 'PROPOSED',
    hypothesisNote: raw.hypothesisNote ?? '',
    measuredOutcome: raw.measuredOutcome ?? raw.measuredOutcomeResult,
  };
}
