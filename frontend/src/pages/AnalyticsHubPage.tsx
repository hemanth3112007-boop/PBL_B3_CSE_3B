import React, { useState, useEffect } from 'react';
import {
  BarChart3,
  TrendingUp,
  MapPin,
  Lightbulb,
  CheckCircle2,
  XCircle,
  RefreshCw,
  Lock,
} from 'lucide-react';
import { AnalyticsService, SkillsService, TrainingService } from '../services/modules';
import {
  AnalyticsOverviewDTO,
  LongitudinalRowDTO,
  SalaryBandDistributionDTO,
  CoursePerformanceDTO,
  SkillGapSummaryDTO,
  DistrictPerformanceDTO,
  CurriculumRecommendation,
  CurriculumStatus,
  CurriculumActionType,
  Course,
  UserSummary,
} from '../types/api';

import { PortalMode } from '../components/Sidebar';

interface AnalyticsHubPageProps {
  currentUser: UserSummary | null;
  portalMode?: PortalMode;
  onOpenLogin: () => void;
}

export const AnalyticsHubPage: React.FC<AnalyticsHubPageProps> = ({
  currentUser,
  portalMode,
  onOpenLogin,
}) => {
  const [overview, setOverview] = useState<AnalyticsOverviewDTO | null>(null);
  const [longitudinal, setLongitudinal] = useState<LongitudinalRowDTO[]>([]);
  const [salaryBands, setSalaryBands] = useState<SalaryBandDistributionDTO[]>([]);
  const [courses, setCourses] = useState<CoursePerformanceDTO[]>([]);
  const [skillGaps, setSkillGaps] = useState<SkillGapSummaryDTO[]>([]);
  const [districts, setDistricts] = useState<DistrictPerformanceDTO[]>([]);
  const [recommendations, setRecommendations] = useState<CurriculumRecommendation[]>([]);
  const [loading, setLoading] = useState(false);
  const [loadError, setLoadError] = useState('');
  const [courseOptions, setCourseOptions] = useState<Course[]>([]);
  const [companyMetrics, setCompanyMetrics] = useState<{
    totalProjects: number;
    totalProjectRoles: number;
    unfilledProjectSkills: string[];
    scarceSkillsAcrossTeams: string[];
    assignedTrainingsCount: number;
    approvedTrainingsCount: number;
  } | null>(null);
  const [draft, setDraft] = useState({ courseId: '', title: '', actionType: 'CURRICULUM_UPDATE' as CurriculumActionType, justification: '', suggestedTopics: '', targetCohort: '', hypothesisNote: '' });
  const [cohortResults, setCohortResults] = useState<Record<number, string>>({});

  const isEmployerOrManager =
    portalMode === 'employer' ||
    (!portalMode && (currentUser?.role === 'EMPLOYER' || currentUser?.role === 'MANAGER'));

  const loadAnalytics = async () => {
    setLoading(true);
    setLoadError('');
    try {
      if (isEmployerOrManager) {
        const metrics = await AnalyticsService.getCompanyStaffing();
        setCompanyMetrics(metrics);
        return;
      }
      setCompanyMetrics(null);
      if (!currentUser || (currentUser.role !== 'ADMIN' && currentUser.role !== 'INSTITUTE_STAFF')) {
        setOverview(null);
        setLongitudinal([]);
        setSalaryBands([]);
        setCourses([]);
        setSkillGaps([]);
        setDistricts([]);
        setRecommendations([]);
        return;
      }
      const [ov, lg, sb, cp, sg, dt, rec, availableCourses] = await Promise.all([
        AnalyticsService.getOverview(),
        AnalyticsService.getLongitudinal(),
        AnalyticsService.getSalaryBands(),
        AnalyticsService.getCoursePerformance(),
        AnalyticsService.getSkillGapSummary(),
        AnalyticsService.getDistricts(),
        SkillsService.getRecommendations(),
        TrainingService.getCourses(),
      ]);
      setOverview(ov);
      setLongitudinal(lg);
      setSalaryBands(sb);
      setCourses(cp);
      setSkillGaps(sg);
      setDistricts(dt);
      setRecommendations(rec);
      setCourseOptions(availableCourses);
    } catch (error) {
      setLoadError(error instanceof Error ? error.message : 'Could not load analytics.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadAnalytics();
  }, [currentUser, portalMode]);

  const handleRecommendationStatus = async (id: number | undefined, status: CurriculumStatus) => {
    if (!id) return;
    try {
      await SkillsService.updateRecommendationStatus(id, status, `Updated to ${status} via Analytics Hub`);
      await loadAnalytics();
    } catch (error) {
      setLoadError(error instanceof Error ? error.message : 'Could not update recommendation.');
    }
  };

  const createRecommendation = async (event: React.FormEvent) => {
    event.preventDefault();
    try {
      await SkillsService.createRecommendation({ ...draft, courseId: Number(draft.courseId) });
      setDraft({ courseId: '', title: '', actionType: 'CURRICULUM_UPDATE', justification: '', suggestedTopics: '', targetCohort: '', hypothesisNote: '' });
      await loadAnalytics();
    } catch (error) {
      setLoadError(error instanceof Error ? error.message : 'Could not create recommendation.');
    }
  };

  const saveCohortResult = async (id: number) => {
    try {
      await SkillsService.recordCohortResult(id, cohortResults[id]);
      setCohortResults((prev) => ({ ...prev, [id]: '' }));
      await loadAnalytics();
    } catch (error) {
      setLoadError(error instanceof Error ? error.message : 'Could not save cohort result.');
    }
  };

  if (isEmployerOrManager) {
    return (
      <div className="p-6 max-w-7xl mx-auto space-y-6">
        {loadError && <div role="alert" className="rounded-xl border border-rose-400/30 bg-rose-400/10 p-3 text-sm text-rose-300">{loadError}</div>}
        <div className="flex flex-col md:flex-row md:items-center justify-between gap-4 bg-[#111111] border border-emerald-500/25 rounded-2xl p-6">
          <div>
            <div className="flex items-center gap-2 text-xs font-mono text-emerald-400 uppercase tracking-wider mb-1">
              <BarChart3 className="w-3.5 h-3.5" />
              <span>Company-Scoped Staffing Analytics</span>
            </div>
            <h1 className="text-2xl font-bold text-white tracking-tight">Unfilled Project Skills, Scarcity &amp; Training Impact</h1>
            <p className="text-sm text-neutral-400 mt-1">Derived strictly from your organization&apos;s projects, verified employer-visible claims, and assigned trainings.</p>
          </div>
          <button onClick={loadAnalytics} className="px-3 py-2 rounded-xl bg-white/5 hover:bg-white/10 border border-white/10 text-xs text-neutral-200 flex items-center gap-2 self-start">
            <RefreshCw className={`w-3.5 h-3.5 ${loading ? 'animate-spin' : ''}`} />
            <span>Refresh</span>
          </button>
        </div>

        {companyMetrics && (
          <>
            <div className="grid grid-cols-2 md:grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
              <div className="bg-[#111111] border border-white/10 rounded-2xl p-4">
                <div className="text-xs font-mono text-neutral-400 uppercase">Projects / Roles</div>
                <div className="text-3xl font-bold text-white mt-1">{companyMetrics.totalProjects} / {companyMetrics.totalProjectRoles}</div>
              </div>
              <div className="bg-[#111111] border border-white/10 rounded-2xl p-4">
                <div className="text-xs font-mono text-neutral-400 uppercase">Unfilled Skills</div>
                <div className="text-3xl font-bold text-rose-400 mt-1">{companyMetrics.unfilledProjectSkills.length}</div>
              </div>
              <div className="bg-[#111111] border border-white/10 rounded-2xl p-4">
                <div className="text-xs font-mono text-neutral-400 uppercase">Scarce Skills</div>
                <div className="text-3xl font-bold text-amber-400 mt-1">{companyMetrics.scarceSkillsAcrossTeams.length}</div>
              </div>
              <div className="bg-[#111111] border border-white/10 rounded-2xl p-4">
                <div className="text-xs font-mono text-neutral-400 uppercase">Trainings Approved</div>
                <div className="text-3xl font-bold text-emerald-400 mt-1">{companyMetrics.approvedTrainingsCount} / {companyMetrics.assignedTrainingsCount}</div>
              </div>
            </div>

            <div className="grid grid-cols-1 md:grid-cols-1 lg:grid-cols-2 gap-6">
              <div className="bg-[#111111] border border-white/10 rounded-2xl p-5 space-y-3">
                <h2 className="text-sm font-semibold text-rose-300">Unfilled Project Skills (0 Verified Supply)</h2>
                <div className="flex flex-wrap gap-2">
                  {companyMetrics.unfilledProjectSkills.length ? companyMetrics.unfilledProjectSkills.map((s) => (
                    <span key={s} className="px-2.5 py-1 rounded-lg bg-rose-500/15 border border-rose-500/30 text-xs text-rose-200">{s}</span>
                  )) : <p className="text-xs text-emerald-400">All open project skills have verified internal supply.</p>}
                </div>
              </div>
              <div className="bg-[#111111] border border-white/10 rounded-2xl p-5 space-y-3">
                <h2 className="text-sm font-semibold text-amber-300">Scarce Skills Across Teams</h2>
                <div className="flex flex-wrap gap-2">
                  {companyMetrics.scarceSkillsAcrossTeams.length ? companyMetrics.scarceSkillsAcrossTeams.map((s) => (
                    <span key={s} className="px-2.5 py-1 rounded-lg bg-amber-500/15 border border-amber-500/30 text-xs text-amber-200">{s}</span>
                  )) : <p className="text-xs text-neutral-400">No scarce skills detected.</p>}
                </div>
              </div>
            </div>
          </>
        )}
      </div>
    );
  }

  return (
    <div className="p-6 max-w-7xl mx-auto space-y-6">
      {loadError && <div role="alert" className="rounded-xl border border-rose-400/30 bg-rose-400/10 p-3 text-sm text-rose-300">{loadError}</div>}
      {/* Header */}
      <div className="flex flex-col md:flex-row md:items-center justify-between gap-4 bg-[#111111] border border-white/10 rounded-2xl p-6">
        <div>
          <div className="flex items-center gap-2 text-xs font-mono text-purple-400 uppercase tracking-wider mb-1">
            <BarChart3 className="w-3.5 h-3.5" />
            <span>08 // Employment Intelligence & Training Improvement Hub</span>
          </div>
          <h1 className="text-2xl font-bold text-white tracking-tight">
            Cohort Analytics, Skill Gaps & Curriculum Recommendations
          </h1>
          <p className="text-sm text-neutral-400 mt-1">
            Closed feedback loop: turns verified employment outcomes and employer skill demands into reviewable course improvements.
          </p>
        </div>
        <div className="flex items-center gap-3">
          {!currentUser && (
            <button
              onClick={onOpenLogin}
              className="px-4 py-2 rounded-xl bg-sky-500 hover:bg-sky-400 text-black text-xs font-semibold flex items-center gap-2"
            >
              <Lock className="w-3.5 h-3.5" />
              <span>Sign In for Live Metrics</span>
            </button>
          )}
          <button
            onClick={loadAnalytics}
            className="px-3 py-2 rounded-xl bg-white/5 hover:bg-white/10 border border-white/10 text-xs text-neutral-200 flex items-center gap-2"
          >
            <RefreshCw className={`w-3.5 h-3.5 ${loading ? 'animate-spin' : ''}`} />
            <span>Refresh</span>
          </button>
        </div>
      </div>

      {/* KPI Cards */}
      {overview && (
        <div className="grid grid-cols-2 md:grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
          <div className="bg-[#111111] border border-white/10 rounded-2xl p-4">
            <div className="text-xs font-mono text-neutral-400 uppercase">Total Trainees</div>
            <div className="text-3xl font-bold text-white mt-1">{overview.totalTrainees}</div>
            <div className="text-xs text-neutral-400 mt-1">{overview.completed} completed training</div>
          </div>
          <div className="bg-[#111111] border border-white/10 rounded-2xl p-4">
            <div className="text-xs font-mono text-neutral-400 uppercase">Positive Outcome Rate</div>
            <div className="text-3xl font-bold text-emerald-400 mt-1">
              {overview.positiveOutcomeRate?.toFixed(1)}%
            </div>
            <div className="text-xs text-neutral-400 mt-1">
              {overview.employed} employed · {overview.selfEmployed} self-employed
            </div>
          </div>
          <div className="bg-[#111111] border border-white/10 rounded-2xl p-4">
            <div className="text-xs font-mono text-neutral-400 uppercase">Verification Coverage</div>
            <div className="text-3xl font-bold text-sky-400 mt-1">
              {overview.verificationRate?.toFixed(1)}%
            </div>
            <div className="text-xs text-neutral-400 mt-1">Employer / independently verified</div>
          </div>
          <div className="bg-[#111111] border border-white/10 rounded-2xl p-4">
            <div className="text-xs font-mono text-neutral-400 uppercase">Active Courses & Jobs</div>
            <div className="text-3xl font-bold text-purple-400 mt-1">
              {overview.activeCoursesCount} / {overview.activeJobOpeningsCount}
            </div>
            <div className="text-xs text-neutral-400 mt-1">{overview.recommendationsCount} recommendations</div>
          </div>
        </div>
      )}

      {/* Longitudinal Retention & Salary Bands */}
      <div className="grid grid-cols-1 lg:grid-cols-1 lg:grid-cols-2 gap-6">
        <div className="bg-[#111111] border border-white/10 rounded-2xl p-5 space-y-4">
          <h2 className="text-sm font-semibold text-white flex items-center gap-2">
            <TrendingUp className="w-4 h-4 text-emerald-400" />
            <span>Longitudinal Retention (3, 6, 12 Months)</span>
          </h2>
          <div className="space-y-3">
            {longitudinal.map((row) => (
              <div key={row.milestone} className="p-3 rounded-xl bg-[#0A0A0A] border border-white/5 space-y-2">
                <div className="flex justify-between text-xs">
                  <span className="font-mono text-white font-semibold">{row.milestone}-Month Follow-Up</span>
                  <span className="font-mono text-emerald-400">{row.retentionRate?.toFixed(1)}% Retained</span>
                </div>
                <div className="w-full h-2 bg-white/5 rounded-full overflow-hidden">
                  <div className="h-full bg-emerald-400" style={{ width: `${Math.min(100, row.retentionRate || 0)}%` }} />
                </div>
                <div className="text-[11px] text-neutral-400">
                  Followed Up: {row.totalFollowedUp} · Still Employed: {row.stillEmployed} · Promoted: {row.promoted} · Unknown: {row.outcomeUnknown}
                </div>
              </div>
            ))}
          </div>
        </div>

        <div className="bg-[#111111] border border-white/10 rounded-2xl p-5 space-y-4">
          <h2 className="text-sm font-semibold text-white flex items-center gap-2">
            <BarChart3 className="w-4 h-4 text-sky-400" />
            <span>Salary Band Distribution</span>
          </h2>
          <div className="space-y-3">
            {salaryBands.map((sb) => (
              <div key={sb.band} className="space-y-1">
                <div className="flex justify-between text-xs">
                  <span className="text-neutral-300">{sb.label || sb.band}</span>
                  <span className="font-mono text-sky-300">
                    {sb.count} ({sb.percentage?.toFixed(1)}%)
                  </span>
                </div>
                <div className="w-full h-2 bg-white/5 rounded-full overflow-hidden">
                  <div className="h-full bg-sky-400" style={{ width: `${Math.min(100, sb.percentage || 0)}%` }} />
                </div>
              </div>
            ))}
          </div>

          {districts.length > 0 && (
            <div className="pt-4 border-t border-white/10 space-y-2">
              <h3 className="text-xs font-mono uppercase text-neutral-400 flex items-center gap-1.5">
                <MapPin className="w-3.5 h-3.5 text-amber-400" />
                <span>District Employment Breakdown</span>
              </h3>
              <div className="grid grid-cols-1 lg:grid-cols-2 gap-2">
                {districts.map((d) => (
                  <div key={d.district} className="p-2.5 rounded-xl bg-[#0A0A0A] border border-white/5 text-xs">
                    <div className="font-semibold text-white">{d.district}</div>
                    <div className="text-neutral-400">
                      {d.employedCount}/{d.totalTrainees} ({d.employmentRate?.toFixed(1)}%)
                    </div>
                  </div>
                ))}
              </div>
            </div>
          )}
        </div>
      </div>

      {/* Course Performance Scorecard & Top Skill Gaps */}
      <div className="grid grid-cols-1 lg:grid-cols-1 lg:grid-cols-2 gap-6">
        <div className="bg-[#111111] border border-white/10 rounded-2xl p-5 space-y-4">
          <h2 className="text-sm font-semibold text-white">Course Employment-Quality Scorecard</h2>
          <div className="space-y-3">
            {courses.map((c) => (
              <div key={c.courseCode} className="p-3.5 rounded-xl bg-[#0A0A0A] border border-white/5 space-y-1.5">
                <div className="flex items-center justify-between gap-2">
                  <span className="text-sm font-semibold text-white">{c.courseTitle}</span>
                  <span
                    className={`text-[10px] font-mono px-2 py-0.5 rounded ${
                      c.performanceTier === 'EXCELLENT'
                        ? 'bg-emerald-500/15 text-emerald-300'
                        : c.performanceTier === 'STABLE'
                        ? 'bg-sky-500/15 text-sky-300'
                        : 'bg-red-500/15 text-red-300'
                    }`}
                  >
                    {c.performanceTier}
                  </span>
                </div>
                <div className="text-xs text-neutral-400">
                  Employment: <span className="text-white font-mono">{c.employmentRate?.toFixed(1)}%</span> · Retention:{' '}
                  <span className="text-white font-mono">{c.retentionRate?.toFixed(1)}%</span> · Relevance:{' '}
                  <span className="text-white font-mono">{c.trainingRelevanceRate?.toFixed(1)}%</span>
                </div>
              </div>
            ))}
          </div>
        </div>

        <div className="bg-[#111111] border border-white/10 rounded-2xl p-5 space-y-4">
          <h2 className="text-sm font-semibold text-white">Top Employer Demanded Skills vs Curriculum Coverage</h2>
          <div className="space-y-3 max-h-80 overflow-y-auto pr-1">
            {skillGaps.map((sg) => (
              <div key={sg.skillName} className="p-3 rounded-xl bg-[#0A0A0A] border border-white/5 space-y-1.5">
                <div className="flex items-center justify-between text-xs">
                  <span className="font-semibold text-white">
                    {sg.skillName}{' '}
                    <span className="text-[10px] font-mono text-neutral-500">({sg.category})</span>
                  </span>
                  <span className={sg.isCurriculumGap ? 'text-red-400 font-mono' : 'text-emerald-400 font-mono'}>
                    {sg.isCurriculumGap ? 'CURRICULUM GAP' : 'COVERED'}
                  </span>
                </div>
                <div className="text-[11px] text-neutral-400">
                  Employer Demand: {sg.demandCount} jobs · Course Coverage: {sg.coveragePercentageInCourses?.toFixed(1)}%
                </div>
              </div>
            ))}
          </div>
        </div>
      </div>

      {/* Reviewable Course Improvement Recommendations */}
      <div className="bg-[#111111] border border-white/10 rounded-2xl p-5 space-y-4">
        <h2 className="text-sm font-semibold text-white flex items-center gap-2">
          <Lightbulb className="w-4 h-4 text-amber-400" />
          <span>Reviewable Curriculum Improvement Recommendations ({recommendations.length})</span>
        </h2>
        <form onSubmit={createRecommendation} className="grid gap-2 rounded-xl border border-white/10 bg-[#0A0A0A] p-4 md:grid-cols-2">
          <select required value={draft.courseId} onChange={event => setDraft({ ...draft, courseId: event.target.value })} className="rounded-lg border border-white/10 bg-[#141414] p-2 text-sm text-white"><option value="">Select course</option>{courseOptions.map(course => <option key={course.id} value={course.id}>{course.title}</option>)}</select>
          <select value={draft.actionType} onChange={event => setDraft({ ...draft, actionType: event.target.value as CurriculumActionType })} className="rounded-lg border border-white/10 bg-[#141414] p-2 text-sm text-white"><option value="CURRICULUM_UPDATE">Curriculum update</option><option value="PRACTICAL_PROJECT">Practical project</option><option value="INDUSTRY_PARTNERSHIP">Industry partnership</option><option value="PEDAGOGY_ENHANCEMENT">Pedagogy enhancement</option></select>
          {(['title', 'targetCohort', 'suggestedTopics', 'justification', 'hypothesisNote'] as const).map(field => <input key={field} required={field === 'title'} value={draft[field]} onChange={event => setDraft({ ...draft, [field]: event.target.value })} placeholder={field.replace(/([A-Z])/g, ' $1')} className="rounded-lg border border-white/10 bg-[#141414] p-2 text-sm text-white placeholder:text-neutral-500" />)}
          <button className="rounded-lg bg-[#2cbb5d] px-4 py-2 text-sm font-semibold text-black">Propose recommendation</button>
        </form>
        <div className="grid grid-cols-1 md:grid-cols-1 lg:grid-cols-2 gap-4">
          {recommendations.map((rec, idx) => (
            <div key={rec.id ?? idx} className="p-4 rounded-xl bg-[#0A0A0A] border border-white/10 space-y-2.5">
              <div className="flex items-start justify-between gap-2">
                <div>
                  <div className="text-sm font-semibold text-white">{rec.title}</div>
                  <div className="text-[11px] font-mono text-sky-400">
                    {rec.actionType} · Target Cohort: {rec.targetCohort}
                  </div>
                </div>
                <span className="px-2 py-0.5 rounded text-[10px] font-mono bg-white/10 text-neutral-200">
                  {rec.status}
                </span>
              </div>
              <p className="text-xs text-neutral-300">{rec.justification}</p>
              <div className="text-xs text-neutral-400">
                <span className="text-neutral-200 font-medium">Topics:</span> {rec.suggestedTopics}
              </div>
              {rec.measuredOutcome && (
                <div className="p-2 rounded-lg bg-emerald-500/10 border border-emerald-500/20 text-xs text-emerald-300">
                  Measured Cohort Result: {rec.measuredOutcome}
                </div>
              )}
              {rec.status === 'IMPLEMENTED' && rec.id && <div className="flex gap-2"><input value={cohortResults[rec.id] || ''} onChange={event => setCohortResults({ ...cohortResults, [rec.id!]: event.target.value })} placeholder="Measured next-cohort result" className="min-w-0 flex-1 rounded-lg border border-white/10 bg-[#141414] p-2 text-xs text-white" /><button disabled={!cohortResults[rec.id]?.trim()} onClick={() => saveCohortResult(rec.id!)} className="rounded-lg bg-sky-500 px-3 text-xs text-black disabled:opacity-50">Save result</button></div>}
              {currentUser && (currentUser.role === 'ADMIN' || currentUser.role === 'INSTITUTE_STAFF') && rec.id && (
                <div className="flex gap-2 pt-1">
                  {(rec.status === 'PROPOSED' || rec.status === 'UNDER_REVIEW') && (
                    <button
                      onClick={() => handleRecommendationStatus(rec.id, 'APPROVED')}
                      className="px-2.5 py-1 rounded-lg bg-emerald-500/15 hover:bg-emerald-500/25 text-emerald-300 text-[11px] flex items-center gap-1"
                    >
                      <CheckCircle2 className="w-3 h-3" /> Approve
                    </button>
                  )}
                  {rec.status === 'APPROVED' && (
                    <button
                      onClick={() => handleRecommendationStatus(rec.id, 'IMPLEMENTED')}
                      className="px-2.5 py-1 rounded-lg bg-sky-500/15 hover:bg-sky-500/25 text-sky-300 text-[11px]"
                    >
                      Mark Implemented
                    </button>
                  )}
                  {(rec.status === 'PROPOSED' || rec.status === 'UNDER_REVIEW') && (
                    <button
                      onClick={() => handleRecommendationStatus(rec.id, 'REJECTED')}
                      className="px-2.5 py-1 rounded-lg bg-red-500/15 hover:bg-red-500/25 text-red-300 text-[11px] flex items-center gap-1"
                    >
                      <XCircle className="w-3 h-3" /> Reject
                    </button>
                  )}
                </div>
              )}
            </div>
          ))}
        </div>
      </div>
    </div>
  );
};
