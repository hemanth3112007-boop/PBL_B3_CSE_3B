/**
 * Spring Boot / JPA Backend API Envelope and Domain Types
 */

// 1. Envelope & Error Types
export interface ApiResponse<T> {
  success: boolean;
  message: string;
  data: T;
  timestamp: string;
}

export type ValidationErrors = Record<string, string>;

export class ApiRequestError extends Error {
  public status: number;
  public validationErrors?: ValidationErrors;
  public timestamp?: string;

  constructor(
    status: number,
    message: string,
    validationErrors?: ValidationErrors,
    timestamp?: string
  ) {
    super(message);
    this.name = 'ApiRequestError';
    this.status = status;
    this.validationErrors = validationErrors;
    this.timestamp = timestamp;
  }
}

// 2. Auth Types
export type UserRole = 'ADMIN' | 'INSTITUTE_STAFF' | 'TRAINEE' | 'EMPLOYER' | 'MANAGER';

export interface MembershipInfo {
  id: number;
  organizationId: number;
  organizationCode: string;
  organizationName: string;
  organizationType: 'INSTITUTE' | 'COMPANY';
  role: UserRole;
  startDate?: string;
  endDate?: string;
  active: boolean;
}

export interface AuthLoginData {
  token: string;
  tokenType: 'Bearer';
  id: number;
  username: string;
  email: string;
  fullName: string;
  role: UserRole;
  demoData?: boolean;
  memberships?: MembershipInfo[];
}

export interface UserSummary {
  id: number;
  username: string;
  email: string;
  fullName: string;
  role: UserRole;
  active: boolean;
  demoData?: boolean;
  memberships?: MembershipInfo[];
}

// 3. Training Core Types
export interface Course {
  id?: number;
  code: string;
  title: string;
  sector: string;
  durationInWeeks: number;
  provider: string;
  district: string;
  active: boolean;
}

export interface Batch {
  id?: number;
  code: string;
  course: Course;
  startDate: string;
  endDate: string;
  trainer: string;
  maxCapacity: number;
  active: boolean;
}

export interface Trainee {
  id?: number;
  code: string;
  name: string;
  email: string;
  phone: string;
  district: string;
  dateOfBirth: string;
  gender: string;
  educationLevel: string;
  consent: boolean;
  active: boolean;
}

export type EnrollmentStatus = 'ENROLLED' | 'COMPLETED' | 'DROPPED_OUT';

export interface Enrollment {
  id?: number;
  trainee?: Trainee;
  batch?: Batch;
  status: EnrollmentStatus;
  attendancePercentage: number;
  averageAssessmentScore: number;
  certificationIssued: boolean;
  certifiedAt?: string;
}

export interface Assessment {
  id?: number;
  name: string;
  score: number;
  maxScore: number;
  passed: boolean;
  date: string;
}

export type CertificationStatus = 'ACTIVE' | 'REVOKED';

export interface Certification {
  id?: number;
  certificateNumber: string;
  issueDate: string;
  status: CertificationStatus;
  revocationReason?: string;
  revokedAt?: string;
  revokedBy?: string;
}

export interface PublicCertificateVerification {
  certificateNumber: string;
  valid: boolean;
  status: string;
  courseTitle: string;
  verifyingAuthority: string;
  issueDate: string;
  recipientName: string;
  revokedAt?: string;
  message?: string;
}

// 4. Employment Intelligence Types
export type EmploymentStatus = 
  | 'EMPLOYED' 
  | 'UNEMPLOYED' 
  | 'SELF_EMPLOYED' 
  | 'APPRENTICESHIP' 
  | 'FURTHER_EDUCATION' 
  | 'OUTCOME_UNKNOWN';

export type SalaryBand = 
  | 'BELOW_15K' 
  | 'RANGE_15K_25K' 
  | 'RANGE_25K_40K' 
  | 'ABOVE_40K' 
  | 'UNDISCLOSED';

export interface EmploymentOutcome {
  id?: number;
  status: EmploymentStatus;
  role: string;
  organization: string;
  sector: string;
  employmentType: string;
  salaryBand: SalaryBand;
  exactSalary?: number;
  joiningDate: string;
  retentionStatus: string;
  jobRelevance: string;
  verificationSource: string;
  verificationStatus: string;
  dataQualityLabel: string;
}

export interface FollowUpRecord {
  id?: number;
  milestone: 3 | 6 | 12;
  scheduledDate: string;
  contactDate: string;
  channel: 'WhatsApp' | 'SMS' | 'Web' | 'Phone';
  responseStatus: 'RESPONDED' | 'NO_RESPONSE' | 'PENDING';
  reportedStatus: EmploymentStatus;
  currentRole?: string;
  organization?: string;
  salaryBand?: SalaryBand;
}

export interface EmploymentVerification {
  id?: number;
  status: string;
  evidenceType: string;
  documentUrl?: string;
  employerContact?: string;
  conflict: boolean;
  conflictDetails?: string;
  confidenceScore: number;
  dataQualityLabel: string;
}

// 5. Skills & Gaps Types
export interface SkillExtractionResponse {
  extractedSkills: string[];
  aiSummary: string;
}

export type MatchLevel = 'HIGH_MATCH' | 'MODERATE_MATCH' | 'CRITICAL_GAP';

export interface SkillGapResultRaw {
  matchPercentage: number;
  matchedSkills: string; // comma-separated
  missingSkills: string; // comma-separated
  matchLevel: MatchLevel;
  aiExplanation: string;
  analyzedAt: string;
}

export interface SkillGapResult {
  matchPercentage: number;
  matchedSkills: string[];
  missingSkills: string[];
  matchLevel: MatchLevel;
  aiExplanation: string;
  analyzedAt: string;
}

export type CurriculumActionType = 
  | 'CURRICULUM_UPDATE' 
  | 'PRACTICAL_PROJECT' 
  | 'INDUSTRY_PARTNERSHIP' 
  | 'PEDAGOGY_ENHANCEMENT';

export type CurriculumStatus = 
  | 'PROPOSED' 
  | 'UNDER_REVIEW' 
  | 'APPROVED' 
  | 'REJECTED' 
  | 'IMPLEMENTED';

export interface CurriculumRecommendation {
  id?: number;
  title: string;
  actionType: CurriculumActionType;
  justification: string;
  suggestedTopics: string;
  targetCohort: string;
  status: CurriculumStatus;
  hypothesisNote: string;
  measuredOutcome?: string;
}

// 6. Analytics DTOs
export interface AnalyticsOverviewDTO {
  totalTrainees: number;
  completed: number;
  employed: number;
  selfEmployed: number;
  apprenticeship: number;
  furtherEducation: number;
  unemployed: number;
  unknown: number;
  positiveOutcomeRate: number;
  rawPlacementRate: number;
  verificationRate: number;
  activeCoursesCount: number;
  activeJobOpeningsCount: number;
  recommendationsCount: number;
}

export interface LongitudinalRowDTO {
  milestone: number;
  totalFollowedUp: number;
  stillEmployed: number;
  promoted: number;
  changedJob: number;
  leftJob: number;
  outcomeUnknown: number;
  retentionRate: number;
}

export interface SalaryBandDistributionDTO {
  band: SalaryBand;
  label: string;
  count: number;
  percentage: number;
}

export type PerformanceTier = 'EXCELLENT' | 'STABLE' | 'NEEDS_CURRICULUM_IMPROVEMENT';

export interface CoursePerformanceDTO {
  courseCode: string;
  courseTitle: string;
  enrolledCount: number;
  completedCount: number;
  employedCount: number;
  employmentRate: number;
  retentionRate: number;
  trainingRelevanceRate: number;
  averageSkillMatch: number;
  performanceTier: PerformanceTier;
}

export interface SkillGapSummaryDTO {
  skillName: string;
  category: string;
  demandCount: number;
  coveragePercentageInCourses: number;
  isCurriculumGap: boolean;
}

export interface DistrictPerformanceDTO {
  district: string;
  totalTrainees: number;
  employedCount: number;
  employmentRate: number;
}

// 7. Resume Upload & Checking DTOs
export interface ResumeQualityChecks {
  hasEmail: boolean;
  hasPhone: boolean;
  hasEducation: boolean;
  hasExperience: boolean;
  hasProjects: boolean;
  hasSkillsSection: boolean;
}

export interface ResumeCheckResponse {
  fileName: string;
  wordCount: number;
  extractedTextPreview: string;
  extractedSkills: string[];
  skillCategories: Record<string, string>;
  qualityChecks: ResumeQualityChecks;
  matchPercentage: number;
  matchedSkills: string[];
  missingSkills: string[];
  matchLevel: string;
  aiSummary: string;
}

export interface JobRequirement {
  id: number;
  jobTitle: string;
  company: string;
  industrySector?: string;
  location?: string;
  salaryBand?: string;
  rawJobDescription: string;
  requiredSkills?: { id: number; name: string; category: string }[];
}

export interface SavedResumeRecord {
  id?: number;
  userId?: number;
  fileName: string;
  wordCount: number;
  extractedTextPreview: string;
  extractedSkillsCsv: string;
  candidateName: string;
  candidateEmail: string;
  candidatePhone: string;
  educationSummary: string;
  experienceSummary: string;
  projectsSummary: string;
  certificationsSummary: string;
  qualityScore: number;
  updatedAt?: string;
}

export interface ParsedJdResponse {
  fileName: string;
  text: string;
  extractedSkills: string[];
  summary: string;
}

export interface CompanyRoleIntelResult {
  company: string;
  role: string;
  sourceType: string;
  sourceUrl: string;
  fetchedSummary: string;
  requiredSkills: string[];
  jobDescriptionText: string;
}

export type ProgressStatus = 'NOT_STARTED' | 'IN_PROGRESS' | 'COMPLETED';

export interface LearningProgressItem {
  taskId: string;
  completed: boolean;
  status: ProgressStatus;
}

export interface ActiveRoleGapContext {
  company: string;
  roleTitle: string;
  sourceType?: string;
  sourceUrl?: string;
  jobDescriptionText?: string;
  requiredSkills: string[];
  result: SkillGapResult;
}

// 9. Claims, Evidence & Verification Types (Phase 2)
export type ClaimSource = 'SELF_REPORTED' | 'RESUME_EXTRACTED' | 'COURSE_COMPLETION' | 'PROJECT_OUTCOME';
export type VisibilityState = 'PRIVATE' | 'SUBMITTED' | 'EMPLOYER_VISIBLE' | 'WITHDRAWN';
export type ClaimVerificationStatus =
  | 'UNVERIFIED'
  | 'PENDING'
  | 'DELIVERED'
  | 'EMPLOYER_CONFIRMED'
  | 'INDEPENDENTLY_CORROBORATED'
  | 'REJECTED'
  | 'DISPUTED'
  | 'EXPIRED'
  | 'APPEALED';
export type ContactProvenance = 'CLAIMANT_SUPPLIED' | 'ISSUER_DOMAIN_VERIFIED' | 'INSTITUTE_REGISTRY';
export type EvidenceType = 'CERTIFICATE' | 'ASSESSMENT' | 'WORK_SAMPLE' | 'PROJECT_DELIVERABLE' | 'RESUME_QUOTE' | 'OTHER';
export type VerificationDepth = 'SELF_CLAIMED' | 'PEER_REVIEWED' | 'TRAINING_VERIFIED' | 'PROJECT_DELIVERED';
export type FreshnessBand = 'HOT' | 'COOLING' | 'DORMANT';

export interface EvidenceView {
  id: number;
  skillClaimId?: number;
  evidenceType: EvidenceType;
  title: string;
  urlOrReference?: string;
  visibility: VisibilityState;
  createdAt: string;
}

export interface SkillClaimView {
  id: number;
  skillId: number;
  skillName: string;
  normalizedKey: string;
  source: ClaimSource;
  proficiency: 'BEGINNER' | 'INTERMEDIATE' | 'ADVANCED';
  extractionConfidence?: number;
  evidenceQuote?: string;
  visibility: VisibilityState;
  verificationStatus: ClaimVerificationStatus;
  modelName?: string;
  promptVersion?: string;
  extractedAt?: string;
  correctedByEmployee: boolean;
  citedInCompletedAssignment: boolean;
  evidences: EvidenceView[];
  verificationDepth?: VerificationDepth;
  freshnessBand?: FreshnessBand;
  lastVerifiedAt?: string;
  daysSinceVerified?: number;
  lastArtifactSummary?: string;
}

export interface VerificationStatusHistoryItem {
  id: number;
  fromStatus?: ClaimVerificationStatus;
  toStatus: ClaimVerificationStatus;
  changedBy: string;
  reason?: string;
  changedAt: string;
}

export interface VerificationRequestView {
  id: number;
  employeeId: number;
  employeeName: string;
  subjectType: 'SKILL_CLAIM' | 'CERTIFICATION' | 'EMPLOYMENT_OUTCOME' | 'PROJECT_RESULT';
  subjectId: number;
  issuerName: string;
  issuerContactEmail?: string;
  contactProvenance: ContactProvenance;
  certificateOrRefId?: string;
  consentGiven: boolean;
  visibilityChoice: VisibilityState;
  status: ClaimVerificationStatus;
  reviewerNotes?: string;
  conflictFlag: boolean;
  conflictDetails?: string;
  appealReason?: string;
  reviewedBy?: string;
  reviewedAt?: string;
  createdAt: string;
  history: VerificationStatusHistoryItem[];
}

// 10. Private Exploration Types (Phase 3)
export interface TargetRoleView {
  id: number;
  companyName: string;
  roleTitle: string;
  jobDescriptionText?: string;
  requiredSkills: string[];
  preferredSkills: string[];
  sourceUrl?: string;
  retrievedAt?: string;
  sourceStale: boolean;
  createdAt: string;
}

export interface PrivateExplorationView {
  id: number;
  targetRoleId: number;
  companyName: string;
  roleTitle: string;
  matchedSkills: string[];
  missingSkills: string[];
  uncertainSkills: string[];
  readinessPercentage: number;
  readinessFormula: string;
  explanation: string;
  stale: boolean;
  lastRunAt: string;
}

// 11. Employer Staffing & Projects Types (Phase 4)
export interface ProjectRoleView {
  id: number;
  projectId: number;
  title: string;
  requiredSkills: string[];
  preferredSkills: string[];
  proficiencyLevel: string;
  minExperienceYears: number;
  minAvailabilityPercent: number;
  constraints?: string;
}

export interface ProjectView {
  id: number;
  name: string;
  description?: string;
  status: 'PLANNING' | 'ACTIVE' | 'STAFFED' | 'COMPLETED';
  startDate?: string;
  endDate?: string;
  teamSizeNeeded: number;
  owningManagerName?: string;
  demoData: boolean;
  roles: ProjectRoleView[];
}

export interface RequirementEvidence {
  skillName: string;
  verificationStatus: ClaimVerificationStatus;
  source: ClaimSource;
  evidenceQuote: string;
  verificationDepth?: VerificationDepth;
  freshnessBand?: FreshnessBand;
  daysSinceVerified?: number;
}

export interface CandidateComparisonRow {
  employeeId: number;
  employeeName: string;
  department?: string;
  currentRole?: string;
  availabilityStatus?: string;
  availabilityPercent: number;
  availabilityOk: boolean;
  matchedRequirements: RequirementEvidence[];
  missingRequirements: string[];
  uncertainRequirements: RequirementEvidence[];
  readinessPercentage: number;
  readinessFormula: string;
}

export interface StaffingComparisonView {
  projectRoleId: number;
  projectRoleTitle: string;
  lastRunAt: string;
  stale: boolean;
  candidates: CandidateComparisonRow[];
}

export interface AssignedTrainingView {
  id: number;
  employeeId: number;
  employeeName: string;
  projectRoleId: number;
  projectRoleTitle: string;
  projectName: string;
  targetSkillName: string;
  rationale: string;
  deadline?: string;
  milestones?: string;
  requiredEvidenceType: EvidenceType;
  status: 'ASSIGNED' | 'IN_PROGRESS' | 'EVIDENCE_SUBMITTED' | 'MANAGER_APPROVED' | 'NEEDS_REVISION';
  submittedEvidenceTitle?: string;
  submittedEvidenceUrl?: string;
  managerReviewNotes?: string;
  reviewedAt?: string;
  createdAt: string;
}

export interface AssignmentView {
  id: number;
  projectRoleId: number;
  projectRoleTitle: string;
  projectName: string;
  employeeId: number;
  employeeName: string;
  decidedByUsername: string;
  decision: 'PROPOSED' | 'ASSIGNED' | 'REJECTED' | 'COMPLETED';
  rationale: string;
  decidedAt: string;
  allocationPercent?: number;
  startDate?: string;
  endDate?: string;
  softLockExpiresAt?: string;
  releasedAt?: string;
  holdReason?: string;
  expired?: boolean;
}

export type BenchStatus = 'ON_BENCH' | 'PARTIAL_CAPACITY' | 'SOFT_LOCKED' | 'ROLLING_OFF_SOON' | 'ALLOCATED';
export type BenchFrictionBucket =
  | 'ACTIVE_UPSKILLING'
  | 'BLOCKED_BY_SOFT_HOLD'
  | 'ROLLING_OFF_UNMATCHED'
  | 'IDLE_NEEDS_ASSIGNMENT'
  | 'FULLY_ALLOCATED';

export interface ActiveAllocationSlot {
  assignmentId: number;
  projectRoleId: number;
  projectName: string;
  roleTitle: string;
  decision: 'PROPOSED' | 'ASSIGNED' | 'REJECTED' | 'COMPLETED';
  allocationPercent: number;
  startDate?: string;
  endDate?: string;
  softLockExpiresAt?: string;
  holdReason?: string;
  softLock: boolean;
  daysRemaining?: number;
}

export interface SkillFreshnessBadge {
  skillName: string;
  verificationDepth: VerificationDepth;
  freshnessBand: FreshnessBand;
  daysSinceVerified: number;
  lastArtifactSummary?: string;
}

export interface BenchEmployeeRow {
  employeeId: number;
  employeeName: string;
  employeeEmail?: string;
  department?: string;
  currentRole?: string;
  activeAssignedPercent: number;
  softLockedPercent: number;
  remainingCapacityPercent: number;
  freeCapacityPercent: number;
  benchStatus: BenchStatus;
  frictionBucket: BenchFrictionBucket;
  daysOnBench: number;
  nextRollOffDate?: string;
  daysUntilRollOff?: number;
  activeTrainingCount: number;
  dormantSkillsCount: number;
  employerVisibleSkills: string[];
  skillFreshness: SkillFreshnessBadge[];
  activeAllocations: ActiveAllocationSlot[];
}

export interface SoftLockView {
  assignmentId: number;
  projectRoleId: number;
  projectName: string;
  roleTitle: string;
  employeeId: number;
  employeeName: string;
  managerUsername: string;
  allocationPercent: number;
  holdReason: string;
  createdAt: string;
  expiresAt?: string;
  releasedAt?: string;
  expired: boolean;
  daysRemaining: number;
  holdDragDays: number;
}

export interface BenchOverviewView {
  totalOrgEmployees: number;
  fullyBenchedCount: number;
  partialCapacityCount: number;
  rollingOffSoonCount: number;
  activeSoftLocksCount: number;
  expiredSoftLocksCount: number;
  totalHoldDragDays: number;
  totalDormantSkillsCount: number;
  frictionBreakdown: Record<string, number>;
  roster: BenchEmployeeRow[];
  softLocks: SoftLockView[];
}

export interface AuditEventView {
  id: number;
  actorUserId?: number;
  actorUsername: string;
  actorRole: string;
  subjectEmployeeId?: number;
  resourceType: string;
  resourceId?: number;
  action: string;
  details: string;
  timestamp: string;
}

export type DefenseStatus = 'IN_PROGRESS' | 'NEEDS_STUDY' | 'PASSED' | 'PROMOTED';

export interface DefenseQuestion {
  id: string;
  category: string;
  injectedFault: string;
  prompt: string;
  expectedSignals: string[];
}

export interface DefenseAnswerItem {
  questionId: string;
  answer: string;
}

export interface DefenseQuestionFeedback {
  questionId: string;
  score: number;
  passed: boolean;
  feedback: string;
}

export interface DefenseSessionView {
  id: number;
  skillClaimId?: number;
  skillName: string;
  workTitle: string;
  artifactSnippet: string;
  artifactUrl?: string;
  aiAssistedDisclosure: boolean;
  status: DefenseStatus;
  questions: DefenseQuestion[];
  answers: DefenseAnswerItem[];
  questionFeedback: DefenseQuestionFeedback[];
  comprehensionScore?: number;
  socraticFeedback?: string;
  evaluatorProvider?: string;
  promotedEvidenceId?: number;
  employerVisible: boolean;
  createdAt: string;
  evaluatedAt?: string;
  promotedAt?: string;
}

export interface SyncRowOutcome {
  rowNumber: number;
  employeeEmail: string;
  status: 'SYNCED' | 'REJECTED';
  message: string;
  assignmentId?: number;
}

export interface CapacitySyncResultView {
  sourceSystem: string;
  processedCount: number;
  syncedCount: number;
  rejectedCount: number;
  syncedAt: string;
  outcomes: SyncRowOutcome[];
}

export interface BenchAlertItemView {
  alertType: 'SOFT_LOCK_EXPIRING_SOON' | 'SOFT_LOCK_EXPIRED' | 'ROLLING_OFF_SOON';
  severity: 'HIGH' | 'MEDIUM';
  assignmentId?: number;
  employeeId: number;
  employeeName: string;
  projectName: string;
  roleTitle: string;
  managerUsername: string;
  detail: string;
}

export interface AlertDispatchResultView {
  channel: string;
  dryRun: boolean;
  delivered: boolean;
  httpStatus: number;
  totalAlerts: number;
  formattedPayload: string;
  alerts: BenchAlertItemView[];
  generatedAt: string;
}

export interface LiveJobListing {
  id: string;
  company: string;
  title: string;
  location: string;
  department: string;
  source: string;
  url: string;
  descriptionText: string;
  extractedSkills: string[];
}

export interface LiveJobSearchResponse {
  found: boolean;
  company: string;
  roleQuery: string;
  source: string;
  message: string;
  totalOpeningsScanned: number;
  listings: LiveJobListing[];
}