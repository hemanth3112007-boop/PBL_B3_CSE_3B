import React, { useEffect, useState } from 'react';
import {
  Award,
  BriefcaseBusiness,
  CheckSquare,
  FileText,
  RefreshCw,
  ShieldCheck,
  Target,
  UploadCloud,
} from 'lucide-react';
import { EmploymentService, SkillsService, TrainingService } from '../services/modules';
import {
  ActiveRoleGapContext,
  Certification,
  EmploymentOutcome,
  Enrollment,
  ProgressStatus,
  SavedResumeRecord,
  UserSummary,
} from '../types/api';

interface PortfolioPageProps {
  currentUser: UserSummary | null;
  savedResume: SavedResumeRecord | null;
  activeRoleGap: ActiveRoleGapContext | null;
  taskProgress: Record<string, ProgressStatus>;
  readinessPercentage: number;
  onOpenCardModal: () => void;
  onNavigateToGapEngine?: () => void;
  onNavigateToResume?: () => void;
}

export const PortfolioPage: React.FC<PortfolioPageProps> = ({
  currentUser,
  savedResume,
  activeRoleGap,
  taskProgress,
  readinessPercentage,
  onNavigateToGapEngine,
  onNavigateToResume,
}) => {
  const [resume, setResume] = useState<SavedResumeRecord | null>(savedResume);
  const [enrollments, setEnrollments] = useState<Enrollment[]>([]);
  const [certifications, setCertifications] = useState<Certification[]>([]);
  const [outcomes, setOutcomes] = useState<EmploymentOutcome[]>([]);
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    setResume(savedResume);
  }, [savedResume]);

  const load = async () => {
    if (!currentUser) {
      setLoading(false);
      return;
    }
    setLoading(true);
    setError('');
    const isTrainee = currentUser.role === 'TRAINEE';
    const results = await Promise.allSettled([
      SkillsService.getMyResume(),
      isTrainee ? TrainingService.getMyEnrollments() : Promise.resolve([] as Enrollment[]),
      isTrainee ? TrainingService.getCertifications() : Promise.resolve([] as Certification[]),
      EmploymentService.getMyOutcomes(),
    ]);
    if (results[0].status === 'fulfilled') setResume(results[0].value);
    if (results[1].status === 'fulfilled') setEnrollments(results[1].value);
    if (results[2].status === 'fulfilled') setCertifications(results[2].value);
    if (results[3].status === 'fulfilled') setOutcomes(results[3].value);
    const failed = results.filter((result) => result.status === 'rejected');
    if (failed.length) {
      setError(`Could not load ${failed.length} portfolio section${failed.length > 1 ? 's' : ''}. Please retry.`);
    }
    setLoading(false);
  };

  useEffect(() => {
    void load();
  }, [currentUser]);

  const displayName = resume?.candidateName || currentUser?.fullName || currentUser?.username || 'Trainee';
  const initials = displayName
    .split(/\s+/)
    .filter(Boolean)
    .slice(0, 2)
    .map((p) => p[0]?.toUpperCase() || '')
    .join('');

  const skills = (resume?.extractedSkillsCsv || '')
    .split(',')
    .map((s) => s.trim())
    .filter(Boolean);

  const progressEntries = Object.values(taskProgress);
  const completedTasks = progressEntries.filter((s) => s === 'COMPLETED').length;
  const inProgressTasks = progressEntries.filter((s) => s === 'IN_PROGRESS').length;

  const card = 'rounded-2xl border border-white/10 bg-[#0A0A0A] p-5';
  const list = 'rounded-xl border border-white/10 bg-[#141414] p-3 text-sm';

  return (
    <div className="min-h-screen bg-[var(--bg-primary)] px-6 py-7 text-[#F8FAFC] sm:px-9 space-y-6">
      <div className={`${card} flex flex-wrap items-center justify-between gap-4`}>
        <div className="flex items-center gap-4">
          <div className="h-14 w-14 rounded-full bg-sky-500/15 border border-[#2cbb5d] flex items-center justify-center font-bold text-lg text-[#2cbb5d]">
            {initials || 'SL'}
          </div>
          <div>
            <p className="text-xs font-mono uppercase tracking-widest text-[#2cbb5d]">06 // My Skill Portfolio</p>
            <h1 className="text-2xl font-bold">{displayName}</h1>
            <p className="text-sm text-neutral-400">
              {resume?.candidateEmail || currentUser?.email || 'Consolidated resume, training progress & outcomes'}
            </p>
          </div>
        </div>
        <div className="flex flex-wrap items-center gap-3">
          <div className="px-3.5 py-2 rounded-xl bg-[#141414] border border-white/10 text-xs">
            <span className="text-neutral-400">Role Readiness: </span>
            <span className="font-bold text-sky-400">{readinessPercentage}%</span>
            {activeRoleGap && (
              <span className="text-neutral-500 ml-1">
                ({activeRoleGap.company} · {activeRoleGap.roleTitle})
              </span>
            )}
          </div>
          <button
            onClick={load}
            disabled={loading}
            className="flex items-center gap-2 rounded-xl border border-white/15 px-3 py-2 text-xs hover:bg-white/10 disabled:opacity-50"
          >
            <RefreshCw size={14} className={loading ? 'animate-spin' : ''} />
            {loading ? 'Loading' : 'Refresh'}
          </button>
        </div>
      </div>

      {error && (
        <div role="alert" className="rounded-xl border border-amber-400/30 bg-amber-400/10 p-3 text-sm text-amber-200">
          {error}
        </div>
      )}

      <div className="grid gap-5 lg:grid-cols-2">
        {/* Resume Profile & Extracted Details */}
        <section className={`${card} space-y-3`}>
          <div className="flex items-center justify-between">
            <h2 className="flex items-center gap-2 font-semibold">
              <FileText size={17} className="text-[#38BDF8]" />
              <span>Resume Profile</span>
            </h2>
            {resume && (
              <span className="text-xs font-mono text-emerald-400">
                ATS {resume.qualityScore ?? 0}%
              </span>
            )}
          </div>
          {resume ? (
            <div className="space-y-3">
              <div className="text-xs text-neutral-400">
                {resume.fileName} · {resume.candidatePhone || 'No phone'}
              </div>
              <div className="flex flex-wrap gap-1.5">
                {skills.length ? (
                  skills.map((skill) => (
                    <span
                      key={skill}
                      className="rounded-lg border border-[#38BDF8]/20 bg-[#38BDF8]/10 px-2 py-1 text-xs text-[#38BDF8]"
                    >
                      {skill}
                    </span>
                  ))
                ) : (
                  <p className="text-sm text-neutral-500">No skills extracted yet.</p>
                )}
              </div>
              {resume.educationSummary && (
                <div className={list}>
                  <div className="text-[11px] font-mono uppercase text-neutral-400">Education</div>
                  <p className="mt-1 text-xs text-neutral-200">{resume.educationSummary}</p>
                </div>
              )}
              {resume.experienceSummary && (
                <div className={list}>
                  <div className="text-[11px] font-mono uppercase text-neutral-400">Experience</div>
                  <p className="mt-1 text-xs text-neutral-200">{resume.experienceSummary}</p>
                </div>
              )}
              {resume.projectsSummary && (
                <div className={list}>
                  <div className="text-[11px] font-mono uppercase text-neutral-400">Projects</div>
                  <p className="mt-1 text-xs text-neutral-200">{resume.projectsSummary}</p>
                </div>
              )}
              {resume.certificationsSummary && (
                <div className={list}>
                  <div className="text-[11px] font-mono uppercase text-neutral-400">Resume Certifications</div>
                  <p className="mt-1 text-xs text-neutral-200">{resume.certificationsSummary}</p>
                </div>
              )}
            </div>
          ) : (
            <div className="space-y-3">
              <p className="text-sm text-neutral-400">Upload a resume to build your skill profile.</p>
              {onNavigateToResume && (
                <button
                  type="button"
                  onClick={onNavigateToResume}
                  className="inline-flex items-center gap-2 rounded-xl bg-sky-500 px-3 py-2 text-xs font-semibold text-black"
                >
                  <UploadCloud size={14} /> Upload Resume
                </button>
              )}
            </div>
          )}
        </section>

        {/* Training & Bridge Roadmap Progress */}
        <section className={`${card} space-y-4`}>
          <h2 className="flex items-center gap-2 font-semibold">
            <BriefcaseBusiness size={17} className="text-[#2cbb5d]" />
            <span>Training &amp; Bridge Progress</span>
          </h2>
          <div className={`${list} flex items-center justify-between`}>
            <div className="flex items-center gap-2">
              <CheckSquare size={15} className="text-sky-400" />
              <span className="text-xs text-neutral-300">Bridge Roadmap Tasks</span>
            </div>
            <span className="text-xs font-mono text-neutral-200">
              <span className="text-[#2cbb5d]">{completedTasks} completed</span>
              {' · '}
              <span className="text-amber-400">{inProgressTasks} in progress</span>
            </span>
          </div>
          <div className="space-y-2">
            {enrollments.map((enrollment) => (
              <div className={list} key={enrollment.id}>
                <p className="font-medium">{enrollment.batch?.course?.title || 'Training course'}</p>
                <p className="mt-1 text-xs text-neutral-400">
                  {enrollment.status} · Attendance {enrollment.attendancePercentage ?? 0}%
                </p>
              </div>
            ))}
            {!enrollments.length && <p className="text-sm text-neutral-400">No course enrollments recorded.</p>}
          </div>
        </section>

        {/* Certificates */}
        <section className={card}>
          <h2 className="mb-4 flex items-center gap-2 font-semibold">
            <Award size={17} className="text-amber-400" />
            <span>Institutional Certificates</span>
          </h2>
          <div className="space-y-2">
            {certifications.map((cert) => (
              <div className={list} key={cert.id}>
                <p className="font-mono">{cert.certificateNumber}</p>
                <p className="mt-1 text-xs text-neutral-400">
                  {cert.status} · Issued {cert.issueDate}
                </p>
              </div>
            ))}
            {!certifications.length && <p className="text-sm text-neutral-400">No certificates issued.</p>}
          </div>
        </section>

        {/* Employment Outcomes */}
        <section className={card}>
          <h2 className="mb-4 flex items-center gap-2 font-semibold">
            <ShieldCheck size={17} className="text-purple-400" />
            <span>Employment Outcomes</span>
          </h2>
          <div className="space-y-2">
            {outcomes.map((outcome) => (
              <div className={list} key={outcome.id}>
                <p className="font-medium">{outcome.status.replaceAll('_', ' ')}</p>
                <p className="mt-1 text-xs text-neutral-400">
                  {[outcome.role, outcome.organization].filter(Boolean).join(' · ') || 'No role details provided'} ·{' '}
                  {outcome.verificationStatus || 'Not verified'}
                </p>
              </div>
            ))}
            {!outcomes.length && <p className="text-sm text-neutral-400">No outcomes reported.</p>}
          </div>
        </section>
      </div>

      {onNavigateToGapEngine && (
        <button
          onClick={onNavigateToGapEngine}
          className="flex items-center gap-2 rounded-xl bg-[#2cbb5d] px-4 py-2 text-sm font-semibold text-black hover:bg-[#22a450]"
        >
          <Target size={16} />
          Compare Skills with a Target Role
        </button>
      )}
    </div>
  );
};
