import React, { useEffect, useState } from 'react';
import { Briefcase, BookOpen, CheckSquare, Clock3, FileText, Target, UploadCloud } from 'lucide-react';
import { EmploymentService, TrainingService } from '../services/modules';
import { ActiveRoleGapContext, EmploymentOutcome, Enrollment, FollowUpRecord, SavedResumeRecord, UserSummary } from '../types/api';

interface Props {
  currentUser: UserSummary | null;
  savedResume?: SavedResumeRecord | null;
  readinessPercentage: number;
  activeRoleGap?: ActiveRoleGapContext | null;
  onNavigateToResume: () => void;
  onNavigateToGap: () => void;
  onNavigateToJdMatcher: () => void;
  onNavigateToSheet?: () => void;
  onOpenLogin: () => void;
}

const LABELS = {
  en: { followUp: 'Follow-up response', status: 'Employment status', save: 'Save update', organization: 'Organization', role: 'Job role' },
  hi: { followUp: 'फ़ॉलो-अप उत्तर', status: 'रोज़गार स्थिति', save: 'अपडेट सहेजें', organization: 'संगठन', role: 'नौकरी की भूमिका' },
  kn: { followUp: 'ಮುಂದಿನ ಪ್ರತಿಕ್ರಿಯೆ', status: 'ಉದ್ಯೋಗ ಸ್ಥಿತಿ', save: 'ನವೀಕರಣ ಉಳಿಸಿ', organization: 'ಸಂಸ್ಥೆ', role: 'ಉದ್ಯೋಗ ಪಾತ್ರ' },
};

export const TraineePortalPage: React.FC<Props> = ({ currentUser, savedResume, readinessPercentage, activeRoleGap, onNavigateToResume, onNavigateToGap, onNavigateToJdMatcher, onNavigateToSheet, onOpenLogin }) => {
  const [enrollments, setEnrollments] = useState<Enrollment[]>([]);
  const [outcomes, setOutcomes] = useState<EmploymentOutcome[]>([]);
  const [followUps, setFollowUps] = useState<FollowUpRecord[]>([]);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const [lang, setLang] = useState<'en' | 'hi' | 'kn'>('en');
  const [courseId, setCourseId] = useState('');
  const [followUpId, setFollowUpId] = useState('');
  const [status, setStatus] = useState('EMPLOYED');
  const [organization, setOrganization] = useState('');
  const [role, setRole] = useState('');
  const [salaryBand, setSalaryBand] = useState('UNDISCLOSED');
  const [retentionStatus, setRetentionStatus] = useState('STILL_EMPLOYED');

  const load = async () => {
    if (!currentUser) {
      setLoading(false);
      return;
    }
    setLoading(true);
    setError('');
    const isTrainee = currentUser.role === 'TRAINEE';
    const results = await Promise.allSettled([
      isTrainee ? TrainingService.getMyEnrollments() : Promise.resolve([] as Enrollment[]),
      EmploymentService.getMyOutcomes(),
      isTrainee ? EmploymentService.getMyFollowUps() : Promise.resolve([] as FollowUpRecord[]),
    ]);
    if (results[0].status === 'fulfilled') {
      setEnrollments(results[0].value);
      const firstCourse = results[0].value[0]?.batch?.course?.id;
      if (firstCourse) setCourseId(String(firstCourse));
    }
    if (results[1].status === 'fulfilled') setOutcomes(results[1].value);
    if (results[2].status === 'fulfilled') setFollowUps(results[2].value);
    const failure = results.find(item => item.status === 'rejected');
    if (failure?.status === 'rejected') setError(failure.reason?.message || 'Could not load all trainee records.');
    setLoading(false);
  };

  useEffect(() => { load(); }, [currentUser]);

  const pending = followUps.filter(item => item.responseStatus === 'PENDING');
  const skills = savedResume?.extractedSkillsCsv.split(',').map(item => item.trim()).filter(Boolean) || [];
  const copy = LABELS[lang];

  const submit = async (event: React.FormEvent) => {
    event.preventDefault();
    if (!currentUser) { onOpenLogin(); return; }
    setSaving(true); setError(''); setNotice('');
    try {
      if (followUpId) {
        await EmploymentService.respondToFollowUp(Number(followUpId), {
          responseStatus: 'RESPONDED', reportedStatus: status,
          currentOrganization: organization, currentJobRole: role, currentSalaryBand: salaryBand,
          retentionStatus,
        });
        setFollowUpId('');
        setNotice('Follow-up response saved.');
      } else {
        if (!courseId) throw new Error('Ask institute staff to enroll you in a course before submitting an outcome.');
        await EmploymentService.recordMyOutcome({ courseId: Number(courseId), status, organization, jobRole: role, salaryBand });
        setNotice('Employment outcome saved. Your 3, 6, and 12-month follow-ups are now scheduled.');
      }
      await load();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Could not save your update.');
    } finally { setSaving(false); }
  };

  return <div className="p-6 max-w-7xl mx-auto space-y-6 text-white">
    <div className="bg-gradient-to-r from-[#111111] via-[#131926] to-[#111111] border border-sky-500/30 rounded-2xl p-6 flex flex-col md:flex-row md:items-center justify-between gap-4">
      <div><div className="text-xs font-mono text-sky-400 uppercase tracking-wider">Trainee Career Intelligence Portal</div><h1 className="text-2xl font-bold mt-2">Welcome, {currentUser?.fullName || 'Trainee'}</h1><p className="text-sm text-neutral-300 mt-2">Track your training, resume skills, employment, and follow-up responses.</p></div>
      <button onClick={onNavigateToResume} className="px-5 py-3 rounded-xl bg-sky-500 hover:bg-sky-400 text-black font-semibold text-sm flex items-center gap-2"><UploadCloud className="w-4 h-4" />{savedResume ? 'Review resume' : 'Upload resume'}</button>
    </div>

    {error && <div role="alert" className="p-3 rounded-xl bg-rose-500/10 border border-rose-500/30 text-rose-300 text-sm">{error}</div>}
    {notice && <div role="status" className="p-3 rounded-xl bg-emerald-500/10 border border-emerald-500/30 text-emerald-300 text-sm">{notice}</div>}
    {loading && <p className="text-sm text-neutral-400">Loading your records…</p>}

    <div className="grid grid-cols-2 md:grid-cols-5 gap-4">
      <div className="bg-[#111111] border border-white/10 rounded-2xl p-4"><div className="text-xs font-mono text-neutral-400 uppercase">Resume quality</div><div className="text-3xl font-bold text-emerald-400 mt-1">{savedResume?.qualityScore ?? 0}%</div><p className="text-[11px] text-neutral-400 mt-1">Structure &amp; ATS checks</p></div>
      <div className="bg-[#111111] border border-white/10 rounded-2xl p-4"><div className="text-xs font-mono text-neutral-400 uppercase">Role readiness</div><div className="text-3xl font-bold text-sky-400 mt-1">{readinessPercentage}%</div><p className="text-[11px] text-neutral-400 mt-1">{activeRoleGap ? `${activeRoleGap.company} · ${activeRoleGap.roleTitle}` : 'Run Job Role Matching'}</p></div>
      <div className="bg-[#111111] border border-white/10 rounded-2xl p-4"><div className="text-xs font-mono text-neutral-400 uppercase">Skills detected</div><div className="text-3xl font-bold text-sky-400 mt-1">{skills.length}</div><p className="text-[11px] text-neutral-400 mt-1">From your saved resume</p></div>
      <div className="bg-[#111111] border border-white/10 rounded-2xl p-4"><div className="text-xs font-mono text-neutral-400 uppercase">Courses</div><div className="text-3xl font-bold text-purple-400 mt-1">{enrollments.length}</div><p className="text-[11px] text-neutral-400 mt-1">Linked enrollments</p></div>
      <div className="bg-[#111111] border border-white/10 rounded-2xl p-4"><div className="text-xs font-mono text-neutral-400 uppercase">Follow-ups due</div><div className="text-3xl font-bold text-amber-400 mt-1">{pending.length}</div><p className="text-[11px] text-neutral-400 mt-1">Awaiting response</p></div>
    </div>

    <div className="grid grid-cols-1 lg:grid-cols-1 lg:grid-cols-2 gap-6">
      <section className="bg-[#111111] border border-white/10 rounded-2xl p-5 space-y-4"><h2 className="font-semibold flex items-center gap-2"><FileText className="w-4 h-4 text-sky-400" /> Saved resume</h2>{savedResume ? <><p className="text-sm text-neutral-300">{savedResume.fileName}</p><div className="flex flex-wrap gap-2">{skills.map(skill => <span key={skill} className="px-2.5 py-1 rounded-lg text-xs bg-sky-500/15 border border-sky-500/30 text-sky-300">{skill}</span>)}</div></> : <p className="text-sm text-neutral-400">No resume uploaded yet.</p>}<div className="flex flex-wrap gap-4 text-xs"><button onClick={onNavigateToJdMatcher} className="text-emerald-400">Match company or JD</button><button onClick={onNavigateToGap} className="text-sky-400">View skill-gap report</button>{onNavigateToSheet && <button onClick={onNavigateToSheet} className="text-purple-400 flex items-center gap-1"><CheckSquare className="w-3.5 h-3.5" />Bridge roadmap</button>}</div></section>
      <section className="bg-[#111111] border border-white/10 rounded-2xl p-5 space-y-4"><h2 className="font-semibold flex items-center gap-2"><BookOpen className="w-4 h-4 text-emerald-400" /> Training history</h2>{enrollments.length ? enrollments.map(item => <div key={item.id} className="p-3 rounded-xl bg-[#0A0A0A] border border-white/5 text-sm"><div className="font-medium">{item.batch?.course?.title || 'Course'}</div><div className="text-xs text-neutral-400 mt-1">{item.batch?.code} · {item.status} · Attendance {item.attendancePercentage ?? 0}%</div></div>) : <p className="text-sm text-neutral-400">No course enrollment yet. Institute staff can assign you to a batch.</p>}</section>
    </div>

    <div className="grid grid-cols-1 lg:grid-cols-1 lg:grid-cols-2 gap-6">
      <section className="bg-[#111111] border border-white/10 rounded-2xl p-5 space-y-4"><h2 className="font-semibold flex items-center gap-2"><Briefcase className="w-4 h-4 text-purple-400" /> Employment history</h2>{outcomes.length ? outcomes.map(item => <div key={item.id} className="p-3 rounded-xl bg-[#0A0A0A] border border-white/5 text-sm"><div className="font-medium">{item.role || item.status}</div><div className="text-xs text-neutral-400 mt-1">{item.organization || 'Organization not supplied'} · {item.status} · {item.verificationStatus}</div></div>) : <p className="text-sm text-neutral-400">No employment update submitted yet.</p>}</section>
      <section className="bg-[#111111] border border-white/10 rounded-2xl p-5 space-y-4"><h2 className="font-semibold flex items-center gap-2"><Clock3 className="w-4 h-4 text-amber-400" /> Scheduled follow-ups</h2>{followUps.length ? followUps.map(item => <div key={item.id} className="p-3 rounded-xl bg-[#0A0A0A] border border-white/5 text-sm flex justify-between gap-3"><span>{item.milestone} months · {item.scheduledDate}</span><span className={item.responseStatus === 'PENDING' ? 'text-amber-400' : 'text-emerald-400'}>{item.responseStatus}</span></div>) : <p className="text-sm text-neutral-400">Follow-ups are scheduled when an employment outcome is recorded.</p>}</section>
    </div>

    <form onSubmit={submit} className="bg-[#111111] border border-white/10 rounded-2xl p-6 space-y-4"><div className="flex items-center justify-between gap-4"><h2 className="font-semibold flex items-center gap-2"><Target className="w-4 h-4 text-sky-400" /> Employment update / {copy.followUp}</h2><div className="flex gap-1">{(['en', 'hi', 'kn'] as const).map(item => <button key={item} type="button" onClick={() => setLang(item)} className={`px-2 py-1 rounded text-xs font-mono ${lang === item ? 'bg-sky-500 text-black' : 'text-neutral-400'}`}>{item.toUpperCase()}</button>)}</div></div><p className="text-xs text-neutral-400">No response is recorded as Outcome Unknown, never as unemployed.</p>
      <div className="grid grid-cols-1 md:grid-cols-1 md:grid-cols-3 gap-4 text-xs"><label>Update type<select value={followUpId} onChange={e => setFollowUpId(e.target.value)} className="block w-full mt-1 bg-[#0A0A0A] border border-white/10 rounded-xl p-2 text-white"><option value="">New employment outcome</option>{pending.map(item => <option key={item.id} value={item.id}>{item.milestone}-month follow-up · {item.scheduledDate}</option>)}</select></label>{!followUpId && <label>Enrolled course<select value={courseId} onChange={e => setCourseId(e.target.value)} className="block w-full mt-1 bg-[#0A0A0A] border border-white/10 rounded-xl p-2 text-white"><option value="">Select course</option>{enrollments.map(item => <option key={item.id} value={item.batch?.course?.id}>{item.batch?.course?.title}</option>)}</select></label>}<label>{copy.status}<select value={status} onChange={e => { const next = e.target.value; setStatus(next); if (next === 'UNEMPLOYED') setRetentionStatus('LEFT_JOB'); else if (next === 'FURTHER_EDUCATION' || next === 'OUTCOME_UNKNOWN') setRetentionStatus('NOT_APPLICABLE'); else setRetentionStatus('STILL_EMPLOYED'); }} className="block w-full mt-1 bg-[#0A0A0A] border border-white/10 rounded-xl p-2 text-white">{['EMPLOYED','SELF_EMPLOYED','APPRENTICESHIP','FURTHER_EDUCATION','UNEMPLOYED','OUTCOME_UNKNOWN'].map(item => <option key={item} value={item}>{item.replaceAll('_',' ')}</option>)}</select></label><label>{copy.organization}<input value={organization} onChange={e => setOrganization(e.target.value)} className="block w-full mt-1 bg-[#0A0A0A] border border-white/10 rounded-xl p-2 text-white" /></label><label>{copy.role}<input value={role} onChange={e => setRole(e.target.value)} className="block w-full mt-1 bg-[#0A0A0A] border border-white/10 rounded-xl p-2 text-white" /></label><label>Salary band<select value={salaryBand} onChange={e => setSalaryBand(e.target.value)} className="block w-full mt-1 bg-[#0A0A0A] border border-white/10 rounded-xl p-2 text-white">{['UNDISCLOSED','BELOW_15K','RANGE_15K_25K','RANGE_25K_40K','ABOVE_40K'].map(item => <option key={item} value={item}>{item.replaceAll('_',' ')}</option>)}</select></label>{followUpId && <label>Retention status<select value={retentionStatus} onChange={e => setRetentionStatus(e.target.value)} className="block w-full mt-1 bg-[#0A0A0A] border border-white/10 rounded-xl p-2 text-white">{['STILL_EMPLOYED','PROMOTED','CHANGED_JOB','LEFT_JOB','NOT_APPLICABLE'].map(item => <option key={item} value={item}>{item.replaceAll('_',' ')}</option>)}</select></label>}</div>
      <button disabled={saving || (!followUpId && !courseId)} className="px-5 py-2.5 rounded-xl bg-emerald-500 hover:bg-emerald-400 disabled:opacity-50 text-black text-sm font-semibold">{saving ? 'Saving…' : copy.save}</button>
    </form>
  </div>;
};
