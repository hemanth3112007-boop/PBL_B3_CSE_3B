import React, { useEffect, useState } from 'react';
import { Award, BriefcaseBusiness, FileText, RefreshCw, ShieldCheck, Target } from 'lucide-react';
import { DeveloperProfile, TargetRole } from '../data/mockProfiles';
import { EmploymentService, SkillsService, TrainingService } from '../services/modules';
import { Certification, EmploymentOutcome, Enrollment, SavedResumeRecord } from '../types/api';

interface PortfolioPageProps {
  profile: DeveloperProfile;
  targetRole: TargetRole;
  readinessPercentage: number;
  onOpenCardModal: () => void;
  onNavigateToGapEngine?: () => void;
}

export const PortfolioPage: React.FC<PortfolioPageProps> = ({ profile, onNavigateToGapEngine }) => {
  const [resume, setResume] = useState<SavedResumeRecord | null>(null);
  const [enrollments, setEnrollments] = useState<Enrollment[]>([]);
  const [certifications, setCertifications] = useState<Certification[]>([]);
  const [outcomes, setOutcomes] = useState<EmploymentOutcome[]>([]);
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(true);
  const load = async () => {
    setLoading(true);
    setError('');
    const results = await Promise.allSettled([
      SkillsService.getMyResume(), TrainingService.getMyEnrollments(),
      TrainingService.getCertifications(), EmploymentService.getMyOutcomes(),
    ]);
    if (results[0].status === 'fulfilled') setResume(results[0].value);
    if (results[1].status === 'fulfilled') setEnrollments(results[1].value);
    if (results[2].status === 'fulfilled') setCertifications(results[2].value);
    if (results[3].status === 'fulfilled') setOutcomes(results[3].value);
    const failed = results.filter((result) => result.status === 'rejected');
    if (failed.length) setError(`Could not load ${failed.length} portfolio section${failed.length > 1 ? 's' : ''}. Please retry.`);
    setLoading(false);
  };
  useEffect(() => { void load(); }, []);
  const card = 'rounded-2xl border border-white/10 bg-[#0A0A0A] p-5';
  const list = 'rounded-xl border border-white/10 bg-[#141414] p-3 text-sm';
  return <div className="min-h-screen bg-[var(--bg-primary)] px-6 py-7 text-[#F8FAFC] sm:px-9 space-y-6">
    <div className={`${card} flex flex-wrap items-center justify-between gap-4`}>
      <div className="flex items-center gap-4"><img src={profile.avatarUrl} alt="" className="h-14 w-14 rounded-full object-cover border border-[#2cbb5d]" />
        <div><p className="text-xs font-mono uppercase tracking-widest text-[#2cbb5d]">My portfolio</p><h1 className="text-2xl font-bold">{profile.name}</h1><p className="text-sm text-neutral-400">Your saved resume, training and reported outcomes</p></div></div>
      <button onClick={load} disabled={loading} className="flex items-center gap-2 rounded-xl border border-white/15 px-3 py-2 text-xs hover:bg-white/10 disabled:opacity-50"><RefreshCw size={14} />{loading ? 'Loading' : 'Refresh'}</button>
    </div>
    {error && <div role="alert" className="rounded-xl border border-amber-400/30 bg-amber-400/10 p-3 text-sm text-amber-200">{error}</div>}
    <div className="grid gap-5 lg:grid-cols-2">
      <section className={card}><h2 className="mb-4 flex items-center gap-2 font-semibold"><FileText size={17} className="text-[#38BDF8]" />Resume profile</h2>
        {resume ? <div className="space-y-3"><p className="text-sm text-neutral-300">{resume.candidateName || profile.name}</p><p className="text-xs text-neutral-500">{resume.candidateEmail || 'No email in resume'}</p><div className="flex flex-wrap gap-2">{resume.extractedSkillsCsv.split(',').map((skill) => skill.trim()).filter(Boolean).map((skill) => <span key={skill} className="rounded-lg border border-[#38BDF8]/20 bg-[#38BDF8]/10 px-2 py-1 text-xs text-[#38BDF8]">{skill}</span>)}</div>{!resume.extractedSkillsCsv && <p className="text-sm text-neutral-500">No skills extracted yet.</p>}</div> : <p className="text-sm text-neutral-400">Upload a resume to build your skill profile.</p>}
      </section>
      <section className={card}><h2 className="mb-4 flex items-center gap-2 font-semibold"><BriefcaseBusiness size={17} className="text-[#2cbb5d]" />Training</h2><div className="space-y-2">{enrollments.map((enrollment) => <div className={list} key={enrollment.id}><p className="font-medium">{enrollment.batch?.course?.title || 'Training course'}</p><p className="mt-1 text-xs text-neutral-400">{enrollment.status} · Attendance {enrollment.attendancePercentage ?? 0}%</p></div>)}{!enrollments.length && <p className="text-sm text-neutral-400">No enrollments recorded.</p>}</div></section>
      <section className={card}><h2 className="mb-4 flex items-center gap-2 font-semibold"><Award size={17} className="text-amber-400" />Certificates</h2><div className="space-y-2">{certifications.map((cert) => <div className={list} key={cert.id}><p className="font-mono">{cert.certificateNumber}</p><p className="mt-1 text-xs text-neutral-400">{cert.status} · Issued {cert.issueDate}</p></div>)}{!certifications.length && <p className="text-sm text-neutral-400">No certificates issued.</p>}</div></section>
      <section className={card}><h2 className="mb-4 flex items-center gap-2 font-semibold"><ShieldCheck size={17} className="text-purple-400" />Employment outcomes</h2><div className="space-y-2">{outcomes.map((outcome) => <div className={list} key={outcome.id}><p className="font-medium">{outcome.status.replaceAll('_', ' ')}</p><p className="mt-1 text-xs text-neutral-400">{[outcome.role, outcome.organization].filter(Boolean).join(' · ') || 'No role details provided'} · {outcome.verificationStatus || 'Not verified'}</p></div>)}{!outcomes.length && <p className="text-sm text-neutral-400">No outcomes reported.</p>}</div></section>
    </div>
    <button onClick={onNavigateToGapEngine} className="flex items-center gap-2 rounded-xl bg-[#2cbb5d] px-4 py-2 text-sm font-semibold text-black hover:bg-[#22a450]"><Target size={16} />Compare skills with a role</button>
  </div>;
};
