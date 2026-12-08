import React, { useState } from 'react';
import { CheckCircle2, AlertCircle, Search } from 'lucide-react';
import { DeveloperProfile, TargetRole } from '../data/mockProfiles';
import { SkillsService } from '../services/modules';
import { SkillGapResult } from '../types/api';

interface JdMatcherPageProps {
  profile: DeveloperProfile;
  targetRole: TargetRole;
  readinessPercentage: number;
  onOpenCardModal: () => void;
}

export const JdMatcherPage: React.FC<JdMatcherPageProps> = ({ profile }) => {
  const [jdText, setJdText] = useState('');
  const [result, setResult] = useState<SkillGapResult | null>(null);
  const [extracted, setExtracted] = useState<string[]>([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const skills = profile.languages.map(item => item.name);
  const analyze = async () => {
    setResult(null); setError('');
    if (jdText.trim().length < 20) { setError('Enter a job description of at least 20 characters.'); return; }
    if (!skills.length) { setError('Upload your resume first so your skills can be compared.'); return; }
    setLoading(true);
    try {
      const extraction = await SkillsService.extractSkills(jdText);
      setExtracted(extraction.extractedSkills);
      setResult(await SkillsService.analyzeGap(skills, extraction.extractedSkills));
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : 'Could not analyze the description.');
    } finally { setLoading(false); }
  };
  return <div className="min-h-screen bg-[var(--bg-primary)] px-6 py-7 text-[#F8FAFC] sm:px-9 space-y-6">
    <div className="rounded-2xl border border-white/10 bg-[#0A0A0A] p-6">
      <p className="text-xs font-mono uppercase tracking-widest text-[#38BDF8]">Job role matching</p>
      <h1 className="mt-1 text-2xl font-bold">Compare your resume with a job description</h1>
      <p className="mt-2 text-sm text-neutral-400">Skill extraction and matching use the SkillLoop backend. This is a skill comparison, not a hiring prediction.</p>
    </div>
    <div className="grid gap-5 lg:grid-cols-2">
      <section className="rounded-2xl border border-white/10 bg-[#0A0A0A] p-5 space-y-4">
        <label htmlFor="jd-text" className="block text-sm font-semibold">Job description</label>
        <textarea id="jd-text" value={jdText} onChange={(event) => { setJdText(event.target.value); setResult(null); }} placeholder="Paste the role requirements here..." className="h-72 w-full resize-y rounded-xl border border-white/10 bg-[#141414] p-4 text-sm text-white placeholder:text-neutral-500 focus:border-[#38BDF8] focus:outline-none" />
        <button onClick={analyze} disabled={loading} className="flex items-center gap-2 rounded-xl bg-[#38BDF8] px-4 py-2 text-sm font-semibold text-black hover:bg-sky-300 disabled:opacity-50"><Search size={16} />{loading ? 'Analyzing…' : 'Analyze match'}</button>
        {error && <p role="alert" className="rounded-xl border border-rose-400/30 bg-rose-400/10 p-3 text-sm text-rose-300">{error}</p>}
      </section>
      <section className="rounded-2xl border border-white/10 bg-[#0A0A0A] p-5">
        <h2 className="text-sm font-semibold">Analysis</h2>
        {!result ? <p className="mt-4 text-sm text-neutral-400">Enter a description and run the comparison to see the result.</p> : <div className="mt-5 space-y-5">
          <div><span className="text-4xl font-bold text-[#2cbb5d]">{result.matchPercentage}%</span><p className="mt-1 text-xs text-neutral-400">of extracted requirements matched your resume skills</p></div>
          <div><h3 className="flex items-center gap-2 text-sm font-semibold"><CheckCircle2 size={16} className="text-[#2cbb5d]" />Matched skills</h3><p className="mt-2 text-sm text-neutral-300">{result.matchedSkills.join(', ') || 'None identified'}</p></div>
          <div><h3 className="flex items-center gap-2 text-sm font-semibold"><AlertCircle size={16} className="text-amber-400" />Missing skills</h3><p className="mt-2 text-sm text-neutral-300">{result.missingSkills.join(', ') || 'None identified'}</p></div>
          <p className="text-xs text-neutral-500">{extracted.length} skills extracted from the description</p>
        </div>}
      </section>
    </div>
  </div>;
};
