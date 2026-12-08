import React, { useEffect, useState } from 'react';
import { ArrowRight, CheckCircle2, AlertTriangle, RefreshCw, Target } from 'lucide-react';
import { SkillsService } from '../services/modules';
import { JobRequirement, SavedResumeRecord, SkillGapResult } from '../types/api';

interface Props {
  onNavigateToSheet: () => void;
  onNavigateToResume: () => void;
}

export const SkillGapPage: React.FC<Props> = ({ onNavigateToSheet, onNavigateToResume }) => {
  const [jobs, setJobs] = useState<JobRequirement[]>([]);
  const [resume, setResume] = useState<SavedResumeRecord | null>(null);
  const [jobId, setJobId] = useState<number | null>(null);
  const [result, setResult] = useState<SkillGapResult | null>(null);
  const [loading, setLoading] = useState(true);
  const [analyzing, setAnalyzing] = useState(false);
  const [error, setError] = useState('');

  useEffect(() => {
    let active = true;
    Promise.all([SkillsService.getJobs(), SkillsService.getMyResume()])
      .then(([availableJobs, savedResume]) => {
        if (!active) return;
        setJobs(availableJobs);
        setResume(savedResume);
        setJobId(availableJobs[0]?.id ?? null);
      })
      .catch(err => { if (active) setError(err.message || 'Could not load your skills and jobs.'); })
      .finally(() => { if (active) setLoading(false); });
    return () => { active = false; };
  }, []);

  const analyze = async () => {
    if (!resume || !jobId) return;
    const job = jobs.find(item => item.id === jobId);
    if (!job) return;
    setAnalyzing(true);
    setError('');
    setResult(null);
    try {
      const traineeSkills = resume.extractedSkillsCsv.split(',').map(item => item.trim()).filter(Boolean);
      const requiredSkills = job.requiredSkills?.length
        ? job.requiredSkills.map(item => item.name)
        : (await SkillsService.extractSkills(job.rawJobDescription)).extractedSkills;
      if (!traineeSkills.length || !requiredSkills.length) {
        throw new Error('This comparison needs skills in both your resume and the job requirement.');
      }
      setResult(await SkillsService.analyzeGap(traineeSkills, requiredSkills));
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Could not analyze this job.');
    } finally {
      setAnalyzing(false);
    }
  };

  return (
    <div className="w-full min-h-[calc(100vh-3.5rem)] bg-[var(--bg-primary)] text-[var(--text-primary)] px-5 sm:px-8 py-6 space-y-6">
      <div className="bg-[#0A0A0A] border border-white/10 rounded-2xl p-6">
        <div className="flex items-center gap-2 text-xs font-mono text-[#38BDF8] uppercase tracking-wider"><Target className="w-4 h-4" /> Personal skill gap</div>
        <h1 className="text-2xl font-bold text-[#F8FAFC] mt-2">Compare your resume with a real job requirement</h1>
        <p className="text-sm text-[#94A3B8] mt-2">The score uses skills extracted from your saved resume and the selected employer job record.</p>
      </div>

      {loading ? <div className="text-sm text-[#94A3B8]">Loading your profile and jobs…</div> : !resume ? (
        <div className="bg-[#0A0A0A] border border-[#38BDF8]/30 rounded-2xl p-6 space-y-4">
          <h2 className="font-semibold text-[#F8FAFC]">Start with your resume</h2>
          <p className="text-sm text-[#94A3B8]">Upload and review your resume before calculating a skill match.</p>
          <button onClick={onNavigateToResume} className="px-4 py-2 rounded-xl bg-[#38BDF8] text-black text-sm font-semibold">Upload resume</button>
        </div>
      ) : (
        <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
          <div className="lg:col-span-1 bg-[#0A0A0A] border border-white/10 rounded-2xl p-6 space-y-4">
            <div><div className="text-[11px] font-mono uppercase text-[#94A3B8]">Your evidence</div><div className="text-sm text-white mt-1">{resume.fileName}</div><div className="text-xs text-[#94A3B8] mt-1">{resume.extractedSkillsCsv.split(',').filter(Boolean).length} saved skills</div></div>
            <label htmlFor="gap-job" className="block text-[11px] font-mono uppercase text-[#94A3B8]">Employer role</label>
            <select id="gap-job" value={jobId ?? ''} onChange={e => { setJobId(Number(e.target.value)); setResult(null); }} className="w-full bg-[#121212] border border-white/10 rounded-xl p-3 text-sm text-white">
              {jobs.map(job => <option key={job.id} value={job.id}>{job.company} · {job.jobTitle}</option>)}
            </select>
            <button onClick={analyze} disabled={analyzing || !jobId} className="w-full flex items-center justify-center gap-2 px-4 py-3 rounded-xl bg-[#38BDF8] text-black text-sm font-semibold disabled:opacity-50">
              <RefreshCw className={`w-4 h-4 ${analyzing ? 'animate-spin' : ''}`} />{analyzing ? 'Analyzing…' : 'Analyze match'}
            </button>
            <button onClick={onNavigateToResume} className="text-xs text-[#38BDF8]">Review saved resume <ArrowRight className="w-3 h-3 inline" /></button>
          </div>
          <div className="lg:col-span-2 bg-[#0A0A0A] border border-white/10 rounded-2xl p-6">
            {error && <div role="alert" className="mb-4 p-3 border border-rose-500/30 bg-rose-500/10 rounded-xl text-sm text-rose-300">{error}</div>}
            {!result ? <p className="text-sm text-[#94A3B8]">Choose a role and run the comparison to see matched and missing skills.</p> : <>
              <div className="text-[11px] font-mono uppercase text-[#94A3B8]">Requirement match</div>
              <div className="text-5xl font-bold text-[#38BDF8] mt-2">{result.matchPercentage}%</div>
              <p className="text-sm text-[#94A3B8] mt-2">{result.aiExplanation}</p>
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-5 mt-6">
                <div><h2 className="flex items-center gap-2 text-sm font-semibold text-emerald-400"><CheckCircle2 className="w-4 h-4" /> Matched ({result.matchedSkills.length})</h2><div className="flex flex-wrap gap-2 mt-3">{result.matchedSkills.map(skill => <span key={skill} className="px-2.5 py-1 text-xs rounded-lg bg-emerald-500/10 border border-emerald-500/20">{skill}</span>)}</div></div>
                <div><h2 className="flex items-center gap-2 text-sm font-semibold text-amber-400"><AlertTriangle className="w-4 h-4" /> To learn ({result.missingSkills.length})</h2><div className="flex flex-wrap gap-2 mt-3">{result.missingSkills.map(skill => <span key={skill} className="px-2.5 py-1 text-xs rounded-lg bg-amber-500/10 border border-amber-500/20">{skill}</span>)}</div></div>
              </div>
              <button onClick={onNavigateToSheet} className="mt-7 text-sm text-[#38BDF8]">Open learning tracker <ArrowRight className="w-4 h-4 inline" /></button>
            </>}
          </div>
        </div>
      )}
    </div>
  );
};
