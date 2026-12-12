import React, { useEffect, useRef, useState } from 'react';
import {
  CheckCircle2,
  AlertCircle,
  Search,
  Globe,
  ArrowRight,
  UploadCloud,
  Sparkles,
} from 'lucide-react';
import { PrivateExplorationService, SkillsService } from '../services/modules';
import {
  ActiveRoleGapContext,
  CompanyRoleIntelResult,
  JobRequirement,
  PrivateExplorationView,
  SavedResumeRecord,
  SkillGapResult,
} from '../types/api';

interface JdMatcherPageProps {
  savedResume: SavedResumeRecord | null;
  activeRoleGap: ActiveRoleGapContext | null;
  onGapAnalyzed: (ctx: ActiveRoleGapContext) => void;
  onNavigateToGap: () => void;
  onNavigateToResume: () => void;
}

export const JdMatcherPage: React.FC<JdMatcherPageProps> = ({
  savedResume,
  activeRoleGap,
  onGapAnalyzed,
  onNavigateToGap,
  onNavigateToResume,
}) => {
  const [companyInput, setCompanyInput] = useState(activeRoleGap?.company || '');
  const [roleInput, setRoleInput] = useState(activeRoleGap?.roleTitle || '');
  const [jdText, setJdText] = useState(activeRoleGap?.jobDescriptionText || '');
  const [companyIntel, setCompanyIntel] = useState<CompanyRoleIntelResult | null>(null);
  const [jobs, setJobs] = useState<JobRequirement[]>([]);
  const [selectedJobId, setSelectedJobId] = useState<string>('custom');

  const [result, setResult] = useState<SkillGapResult | null>(activeRoleGap?.result || null);
  const [privateExploration, setPrivateExploration] = useState<PrivateExplorationView | null>(null);
  const [extracted, setExtracted] = useState<string[]>(activeRoleGap?.requiredSkills || []);
  const [fetchingRole, setFetchingRole] = useState(false);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const lastSavedRoleRef = useRef<{ key: string; targetRoleId: number } | null>(null);

  const traineeSkills = (savedResume?.extractedSkillsCsv || '')
    .split(',')
    .map((s) => s.trim())
    .filter(Boolean);

  useEffect(() => {
    SkillsService.getJobs()
      .then((list) => {
        if (Array.isArray(list)) setJobs(list);
      })
      .catch(() => {});
  }, []);

  const runComparison = async (
    requiredSkills: string[],
    meta: { company: string; roleTitle: string; sourceType?: string; sourceUrl?: string; jobDescriptionText?: string }
  ) => {
    if (!traineeSkills.length) {
      setError('Upload your resume first so your extracted skills can be compared.');
      return;
    }
    if (!requiredSkills.length) {
      setError('No required skills could be extracted for this role. Try adding more detail to the job description.');
      return;
    }
    const gap = await SkillsService.analyzeGap(traineeSkills, requiredSkills);
    setExtracted(requiredSkills);
    setResult(gap);
    try {
      const normalizedKey = [
        (meta.company || 'Target Company').trim().toLowerCase(),
        (meta.roleTitle || 'Target Role').trim().toLowerCase(),
        [...requiredSkills].map((s) => s.trim().toLowerCase()).sort().join(','),
      ].join('|');

      let targetRoleId = lastSavedRoleRef.current?.key === normalizedKey
        ? lastSavedRoleRef.current.targetRoleId
        : null;

      if (!targetRoleId) {
        const target = await PrivateExplorationService.createTargetRole({
          companyName: meta.company || 'Target Company',
          roleTitle: meta.roleTitle || 'Target Role',
          jobDescriptionText: meta.jobDescriptionText,
          requiredSkills,
          sourceUrl: meta.sourceUrl,
        });
        targetRoleId = target.id;
        lastSavedRoleRef.current = { key: normalizedKey, targetRoleId };
      }

      const exp = await PrivateExplorationService.analyzeRole(targetRoleId);
      setPrivateExploration(exp);
    } catch {
      // Non-employee roles or unauthenticated sessions skip private exploration persistence
    }
    onGapAnalyzed({
      company: meta.company,
      roleTitle: meta.roleTitle,
      sourceType: meta.sourceType,
      sourceUrl: meta.sourceUrl,
      jobDescriptionText: meta.jobDescriptionText,
      requiredSkills,
      result: gap,
    });
  };

  const handleFetchCompanyRole = async () => {
    if (!companyInput.trim() || !roleInput.trim()) {
      setError('Enter both a Company (e.g., Stripe, TCS, Google) and a Target Role (e.g., Software Engineer).');
      return;
    }
    setError('');
    setFetchingRole(true);
    try {
      const intel = await SkillsService.fetchCompanyRoleIntel(companyInput.trim(), roleInput.trim());
      setCompanyIntel(intel);
      setSelectedJobId('custom');
      const description = intel.jobDescriptionText || intel.requiredSkills.join(', ');
      setJdText(description);
      const reqSkills = intel.requiredSkills?.length
        ? intel.requiredSkills
        : (await SkillsService.extractSkills(description)).extractedSkills;
      if (traineeSkills.length && reqSkills.length) {
        await runComparison(reqSkills, {
          company: intel.company || companyInput.trim(),
          roleTitle: intel.role || roleInput.trim(),
          sourceType: intel.sourceType,
          sourceUrl: intel.sourceUrl,
          jobDescriptionText: description,
        });
      } else {
        setExtracted(reqSkills);
      }
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : 'Failed to fetch company & role requirements.');
    } finally {
      setFetchingRole(false);
    }
  };

  const handleSelectSeededJob = (idStr: string) => {
    setSelectedJobId(idStr);
    if (idStr === 'custom') return;
    const found = jobs.find((j) => String(j.id) === idStr);
    if (found) {
      setCompanyInput(found.company);
      setRoleInput(found.jobTitle);
      setJdText(found.rawJobDescription || '');
      setCompanyIntel(null);
      setResult(null);
      setPrivateExploration(null);
    }
  };

  const analyze = async () => {
    setResult(null);
    setError('');
    if (!traineeSkills.length) {
      setError('Upload your resume first so your extracted skills can be compared.');
      return;
    }
    if (jdText.trim().length < 20) {
      setError('Enter a job description of at least 20 characters or fetch a company role above.');
      return;
    }
    setLoading(true);
    try {
      const extraction = await SkillsService.extractSkills(jdText);
      await runComparison(extraction.extractedSkills, {
        company: companyInput.trim() || 'Target Employer',
        roleTitle: roleInput.trim() || 'Custom Job Description',
        sourceType: companyIntel?.sourceType || 'JOB_DESCRIPTION',
        sourceUrl: companyIntel?.sourceUrl,
        jobDescriptionText: jdText,
      });
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : 'Could not analyze the job description.');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="min-h-screen bg-[var(--bg-primary)] px-6 py-7 text-[#F8FAFC] sm:px-9 space-y-6">
      <div className="rounded-2xl border border-white/10 bg-[#0A0A0A] p-6 flex flex-col md:flex-row md:items-center justify-between gap-4">
        <div>
          <p className="text-xs font-mono uppercase tracking-widest text-[#38BDF8]">
            03 // Job Role Matching
          </p>
          <h1 className="mt-1 text-2xl font-bold">
            Fetch Company Role or Compare a Job Description
          </h1>
          <p className="mt-2 text-sm text-neutral-400">
            Enter any company &amp; target role (e.g., Stripe, TCS, Google) or paste a job description to compare against your {traineeSkills.length} saved resume skills.
          </p>
        </div>
        {!savedResume && (
          <button
            onClick={onNavigateToResume}
            className="px-4 py-2.5 rounded-xl bg-sky-500 hover:bg-sky-400 text-black text-xs font-semibold flex items-center gap-2 shrink-0"
          >
            <UploadCloud className="w-4 h-4" />
            <span>Upload Resume First</span>
          </button>
        )}
      </div>

      {/* Live Company + Role Fetcher */}
      <section className="rounded-2xl border border-sky-500/25 bg-[#0A0A0A] p-5 space-y-4">
        <div className="flex items-center gap-2 text-xs font-mono uppercase tracking-wider text-sky-400">
          <Globe className="w-4 h-4" />
          <span>Fetch Live Company &amp; Role Requirements</span>
        </div>
        <div className="grid grid-cols-1 md:grid-cols-3 gap-3">
          <input
            type="text"
            value={companyInput}
            onChange={(e) => setCompanyInput(e.target.value)}
            placeholder="Company (e.g., Stripe, TCS, Google)"
            className="rounded-xl border border-white/10 bg-[#141414] px-3.5 py-2.5 text-sm text-white placeholder:text-neutral-500 focus:border-[#38BDF8] focus:outline-none"
          />
          <input
            type="text"
            value={roleInput}
            onChange={(e) => setRoleInput(e.target.value)}
            placeholder="Target Role (e.g., Software Engineer, Data Analyst)"
            className="rounded-xl border border-white/10 bg-[#141414] px-3.5 py-2.5 text-sm text-white placeholder:text-neutral-500 focus:border-[#38BDF8] focus:outline-none"
          />
          <button
            type="button"
            onClick={handleFetchCompanyRole}
            disabled={fetchingRole}
            className="flex items-center justify-center gap-2 rounded-xl bg-sky-500 hover:bg-sky-400 disabled:opacity-50 px-4 py-2.5 text-sm font-semibold text-black"
          >
            <Sparkles className="w-4 h-4" />
            <span>{fetchingRole ? 'Fetching Role…' : 'Fetch & Compare Role'}</span>
          </button>
        </div>
        {companyIntel && (
          <div className="rounded-xl border border-emerald-500/20 bg-emerald-500/5 p-3 text-xs text-neutral-300 space-y-1">
            <div className="font-semibold text-emerald-400">
              {companyIntel.company} · {companyIntel.role} ({companyIntel.sourceType})
            </div>
            <p>{companyIntel.fetchedSummary}</p>
          </div>
        )}
      </section>

      <div className="grid gap-5 lg:grid-cols-2">
        <section className="rounded-2xl border border-white/10 bg-[#0A0A0A] p-5 space-y-4">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <label htmlFor="jd-text" className="block text-sm font-semibold">
              Or Paste / Select Job Description
            </label>
            {jobs.length > 0 && (
              <select
                value={selectedJobId}
                onChange={(e) => handleSelectSeededJob(e.target.value)}
                className="rounded-lg border border-white/10 bg-[#141414] px-2.5 py-1.5 text-xs text-neutral-200"
              >
                <option value="custom">Custom / Fetched JD</option>
                {jobs.map((job) => (
                  <option key={job.id} value={String(job.id)}>
                    {job.company} · {job.jobTitle}
                  </option>
                ))}
              </select>
            )}
          </div>
          <textarea
            id="jd-text"
            value={jdText}
            onChange={(event) => {
              setJdText(event.target.value);
              setResult(null);
              setPrivateExploration(null);
            }}
            placeholder="Paste the role requirements here, or use the Company & Role fetcher above..."
            className="h-64 w-full resize-y rounded-xl border border-white/10 bg-[#141414] p-4 text-sm text-white placeholder:text-neutral-500 focus:border-[#38BDF8] focus:outline-none"
          />
          <button
            onClick={analyze}
            disabled={loading}
            className="flex items-center gap-2 rounded-xl bg-[#38BDF8] px-4 py-2.5 text-sm font-semibold text-black hover:bg-sky-300 disabled:opacity-50"
          >
            <Search size={16} />
            {loading ? 'Analyzing…' : 'Analyze Match'}
          </button>
          {error && (
            <p role="alert" className="rounded-xl border border-rose-400/30 bg-rose-400/10 p-3 text-sm text-rose-300">
              {error}
            </p>
          )}
        </section>

        <section className="rounded-2xl border border-white/10 bg-[#0A0A0A] p-5 flex flex-col justify-between">
          <div>
            <h2 className="text-sm font-semibold">Role Match Analysis</h2>
            {!result ? (
              <p className="mt-4 text-sm text-neutral-400">
                Fetch a company role or paste a job description to compare it against your resume skills.
              </p>
            ) : (
              <div className="mt-5 space-y-5">
                <div>
                  <span className="text-4xl font-bold text-[#2cbb5d]">{result.matchPercentage}%</span>
                  <p className="mt-1 text-xs text-neutral-400">
                    of extracted requirements matched your resume skills ({extracted.length} required skills)
                  </p>
                </div>
                <div>
                  <h3 className="flex items-center gap-2 text-sm font-semibold text-emerald-400">
                    <CheckCircle2 size={16} /> Matched Skills ({result.matchedSkills.length})
                  </h3>
                  <div className="flex flex-wrap gap-1.5 mt-2">
                    {result.matchedSkills.length ? (
                      result.matchedSkills.map((skill) => (
                        <span
                          key={skill}
                          className="px-2.5 py-1 rounded-lg bg-emerald-500/10 border border-emerald-500/20 text-xs text-emerald-300"
                        >
                          {skill}
                        </span>
                      ))
                    ) : (
                      <span className="text-sm text-neutral-400">None identified</span>
                    )}
                  </div>
                </div>
                <div>
                  <h3 className="flex items-center gap-2 text-sm font-semibold text-amber-400">
                    <AlertCircle size={16} /> Missing Skills ({result.missingSkills.length})
                  </h3>
                  <div className="flex flex-wrap gap-1.5 mt-2">
                    {result.missingSkills.length ? (
                      result.missingSkills.map((skill) => (
                        <span
                          key={skill}
                          className="px-2.5 py-1 rounded-lg bg-amber-500/10 border border-amber-500/20 text-xs text-amber-300"
                        >
                          {skill}
                        </span>
                      ))
                    ) : (
                      <span className="text-sm text-emerald-400">None — all required skills matched!</span>
                    )}
                  </div>
                </div>
              </div>
            )}

            {privateExploration && (
              <div className="mt-4 rounded-xl border border-sky-500/20 bg-sky-500/5 p-3 text-xs space-y-1">
                <div className="flex items-center justify-between text-sky-300 font-semibold">
                  <span>Private Career Exploration (Saved Claims Readiness · Invisible to Employers)</span>
                  {privateExploration.stale && <span className="text-amber-300">Stale — re-run recommended</span>}
                </div>
                <div className="font-mono text-neutral-300">Formula: {privateExploration.readinessFormula}</div>
                {privateExploration.uncertainSkills?.length > 0 && (
                  <div className="text-amber-300">
                    Unverified / Self-Reported: {privateExploration.uncertainSkills.join(', ')}
                  </div>
                )}
              </div>
            )}
          </div>

          {result && (
            <div className="pt-5 mt-5 border-t border-white/10">
              <button
                type="button"
                onClick={onNavigateToGap}
                className="flex items-center gap-2 text-sm font-semibold text-[#38BDF8] hover:text-sky-300"
              >
                <span>Open Skill-Gap Report &amp; Bridge Roadmap</span>
                <ArrowRight className="w-4 h-4" />
              </button>
            </div>
          )}
        </section>
      </div>
    </div>
  );
};
