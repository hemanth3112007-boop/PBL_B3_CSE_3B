import React, { useEffect, useState } from 'react';
import { ArrowRight, CheckCircle2, AlertTriangle, RefreshCw, Target, Search } from 'lucide-react';
import { PrivateExplorationService, SkillsService } from '../services/modules';
import { ActiveRoleGapContext, JobRequirement, SavedResumeRecord } from '../types/api';

interface Props {
  savedResume: SavedResumeRecord | null;
  activeRoleGap: ActiveRoleGapContext | null;
  onGapAnalyzed: (ctx: ActiveRoleGapContext) => void;
  onNavigateToSheet: () => void;
  onNavigateToResume: () => void;
  onNavigateToJdMatcher: () => void;
}

export const SkillGapPage: React.FC<Props> = ({
  savedResume,
  activeRoleGap,
  onGapAnalyzed,
  onNavigateToSheet,
  onNavigateToResume,
  onNavigateToJdMatcher,
}) => {
  const [jobs, setJobs] = useState<JobRequirement[]>([]);
  const [jobId, setJobId] = useState<number | null>(null);
  const [loadingJobs, setLoadingJobs] = useState(true);
  const [analyzing, setAnalyzing] = useState(false);
  const [error, setError] = useState('');

  useEffect(() => {
    let active = true;
    SkillsService.getJobs()
      .then((availableJobs) => {
        if (!active) return;
        setJobs(availableJobs);
        setJobId(availableJobs[0]?.id ?? null);
      })
      .catch((err) => {
        if (active) setError(err.message || 'Could not load employer benchmark roles.');
      })
      .finally(() => {
        if (active) setLoadingJobs(false);
      });
    return () => {
      active = false;
    };
  }, []);

  const analyzeSelectedBenchmark = async () => {
    if (!savedResume || !jobId) return;
    const job = jobs.find((item) => item.id === jobId);
    if (!job) return;
    setAnalyzing(true);
    setError('');
    try {
      const traineeSkills = savedResume.extractedSkillsCsv
        .split(',')
        .map((item) => item.trim())
        .filter(Boolean);
      const requiredSkills = job.requiredSkills?.length
        ? job.requiredSkills.map((item) => item.name)
        : (await SkillsService.extractSkills(job.rawJobDescription)).extractedSkills;

      if (!traineeSkills.length || !requiredSkills.length) {
        throw new Error('This comparison needs skills in both your resume and the job requirement.');
      }
      const gap = await SkillsService.analyzeGap(traineeSkills, requiredSkills);
      try {
        const target = await PrivateExplorationService.createTargetRole({
          companyName: job.company,
          roleTitle: job.jobTitle,
          jobDescriptionText: job.rawJobDescription,
          requiredSkills,
        });
        await PrivateExplorationService.analyzeRole(target.id);
      } catch {
        // Non-trainee sessions skip private exploration persistence
      }
      onGapAnalyzed({
        company: job.company,
        roleTitle: job.jobTitle,
        sourceType: 'EMPLOYER_BENCHMARK',
        jobDescriptionText: job.rawJobDescription,
        requiredSkills,
        result: gap,
      });
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Could not analyze this job.');
    } finally {
      setAnalyzing(false);
    }
  };

  const result = activeRoleGap?.result ?? null;
  const skillCount = savedResume?.extractedSkillsCsv
    ? savedResume.extractedSkillsCsv.split(',').map((s) => s.trim()).filter(Boolean).length
    : 0;

  return (
    <div className="w-full min-h-[calc(100vh-3.5rem)] bg-[var(--bg-primary)] text-[var(--text-primary)] px-5 sm:px-8 py-6 space-y-6">
      <div className="bg-[#0A0A0A] border border-white/10 rounded-2xl p-6 flex flex-col md:flex-row md:items-center justify-between gap-4">
        <div>
          <div className="flex items-center gap-2 text-xs font-mono text-[#38BDF8] uppercase tracking-wider">
            <Target className="w-4 h-4" />
            <span>04 // Skill-Gap Report</span>
          </div>
          <h1 className="text-2xl font-bold text-[#F8FAFC] mt-2">
            Matched vs. Missing Skills &amp; Target Role Readiness
          </h1>
          <p className="text-sm text-[#94A3B8] mt-2">
            Compares your saved resume skills against your selected role benchmark or live company role from Job Role Matching.
          </p>
        </div>
        <button
          onClick={onNavigateToJdMatcher}
          className="px-4 py-2.5 rounded-xl bg-white/5 hover:bg-white/10 border border-white/10 text-xs font-semibold text-sky-300 flex items-center gap-2 shrink-0"
        >
          <Search className="w-4 h-4" />
          <span>Fetch Any Company Role</span>
        </button>
      </div>

      {!savedResume ? (
        <div className="bg-[#0A0A0A] border border-[#38BDF8]/30 rounded-2xl p-6 space-y-4">
          <h2 className="font-semibold text-[#F8FAFC]">Start with your resume</h2>
          <p className="text-sm text-[#94A3B8]">Upload and review your resume before calculating a skill match.</p>
          <button
            onClick={onNavigateToResume}
            className="px-4 py-2 rounded-xl bg-[#38BDF8] text-black text-sm font-semibold"
          >
            Upload resume
          </button>
        </div>
      ) : (
        <div className="grid grid-cols-1 lg:grid-cols-1 md:grid-cols-3 gap-6">
          <div className="lg:col-span-1 bg-[#0A0A0A] border border-white/10 rounded-2xl p-6 space-y-4">
            <div>
              <div className="text-[11px] font-mono uppercase text-[#94A3B8]">Your evidence</div>
              <div className="text-sm text-white mt-1">{savedResume.fileName}</div>
              <div className="text-xs text-[#94A3B8] mt-1">{skillCount} saved skills</div>
            </div>

            <div className="space-y-2">
              <label htmlFor="gap-job" className="block text-[11px] font-mono uppercase text-[#94A3B8]">
                Employer Benchmark Role
              </label>
              {loadingJobs ? (
                <div className="text-xs text-neutral-400">Loading benchmark roles…</div>
              ) : (
                <select
                  id="gap-job"
                  value={jobId ?? ''}
                  onChange={(e) => setJobId(Number(e.target.value))}
                  className="w-full bg-[#121212] border border-white/10 rounded-xl p-3 text-sm text-white"
                >
                  {jobs.map((job) => (
                    <option key={job.id} value={job.id}>
                      {job.company} · {job.jobTitle}
                    </option>
                  ))}
                </select>
              )}
              <button
                onClick={analyzeSelectedBenchmark}
                disabled={analyzing || !jobId}
                className="w-full flex items-center justify-center gap-2 px-4 py-3 rounded-xl bg-[#38BDF8] text-black text-sm font-semibold disabled:opacity-50"
              >
                <RefreshCw className={`w-4 h-4 ${analyzing ? 'animate-spin' : ''}`} />
                {analyzing ? 'Analyzing…' : 'Analyze Benchmark'}
              </button>
            </div>

            <div className="pt-2 border-t border-white/10 flex flex-col gap-2">
              <button onClick={onNavigateToResume} className="text-xs text-left text-[#38BDF8]">
                Review saved resume <ArrowRight className="w-3 h-3 inline" />
              </button>
              <button onClick={onNavigateToJdMatcher} className="text-xs text-left text-emerald-400">
                Or match a live company/JD <ArrowRight className="w-3 h-3 inline" />
              </button>
            </div>
          </div>

          <div className="lg:col-span-2 bg-[#0A0A0A] border border-white/10 rounded-2xl p-6">
            {error && (
              <div role="alert" className="mb-4 p-3 border border-rose-500/30 bg-rose-500/10 rounded-xl text-sm text-rose-300">
                {error}
              </div>
            )}
            {!result || !activeRoleGap ? (
              <p className="text-sm text-[#94A3B8]">
                Choose a benchmark role on the left (or fetch a company role in Job Role Matching) to see matched and missing skills.
              </p>
            ) : (
              <>
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <div>
                    <div className="text-[11px] font-mono uppercase text-[#94A3B8]">
                      Active Target · {activeRoleGap.company} — {activeRoleGap.roleTitle}
                    </div>
                    <div className="text-5xl font-bold text-[#38BDF8] mt-2">{result.matchPercentage}%</div>
                  </div>
                  <span className="px-3 py-1 rounded-full text-xs font-mono border border-sky-500/30 bg-sky-500/10 text-sky-300">
                    {result.matchLevel.replaceAll('_', ' ')}
                  </span>
                </div>
                <p className="text-sm text-[#94A3B8] mt-3">{result.aiExplanation}</p>
                <div className="grid grid-cols-1 sm:grid-cols-1 lg:grid-cols-2 gap-5 mt-6">
                  <div>
                    <h2 className="flex items-center gap-2 text-sm font-semibold text-emerald-400">
                      <CheckCircle2 className="w-4 h-4" /> Matched ({result.matchedSkills.length})
                    </h2>
                    <div className="flex flex-wrap gap-2 mt-3">
                      {result.matchedSkills.length ? (
                        result.matchedSkills.map((skill) => (
                          <span
                            key={skill}
                            className="px-2.5 py-1 text-xs rounded-lg bg-emerald-500/10 border border-emerald-500/20 text-emerald-300"
                          >
                            {skill}
                          </span>
                        ))
                      ) : (
                        <span className="text-xs text-neutral-500">None yet</span>
                      )}
                    </div>
                  </div>
                  <div>
                    <h2 className="flex items-center gap-2 text-sm font-semibold text-amber-400">
                      <AlertTriangle className="w-4 h-4" /> Missing / To Learn ({result.missingSkills.length})
                    </h2>
                    <div className="flex flex-wrap gap-2 mt-3">
                      {result.missingSkills.length ? (
                        result.missingSkills.map((skill) => (
                          <span
                            key={skill}
                            className="px-2.5 py-1 text-xs rounded-lg bg-amber-500/10 border border-amber-500/20 text-amber-300"
                          >
                            {skill}
                          </span>
                        ))
                      ) : (
                        <span className="text-xs text-emerald-400">All target skills covered!</span>
                      )}
                    </div>
                  </div>
                </div>
                <button
                  onClick={onNavigateToSheet}
                  className="mt-7 inline-flex items-center gap-2 px-4 py-2.5 rounded-xl bg-[#2cbb5d] text-black text-sm font-semibold hover:bg-[#22a450]"
                >
                  <span>Open Bridge Roadmap ({result.missingSkills.length} gap skills)</span>
                  <ArrowRight className="w-4 h-4" />
                </button>
              </>
            )}
          </div>
        </div>
      )}
    </div>
  );
};
