import React, { useEffect, useState } from 'react';
import {
  CheckCircle2,
  Eye,
  EyeOff,
  FilePlus2,
  ShieldAlert,
  ShieldCheck,
  Send,
  GraduationCap,
  AlertCircle,
} from 'lucide-react';
import { ClaimsService, DefenseGateService, StaffingService } from '../services/modules';
import {
  AssignedTrainingView,
  ContactProvenance,
  DefenseSessionView,
  SkillClaimView,
  VerificationRequestView,
} from '../types/api';

interface ClaimsHubPageProps {
  onShowToast?: (msg: string) => void;
}

export const ClaimsHubPage: React.FC<ClaimsHubPageProps> = ({ onShowToast }) => {
  const [activeTab, setActiveTab] = useState<'claims' | 'defense'>('claims');
  const [claims, setClaims] = useState<SkillClaimView[]>([]);
  const [verifications, setVerifications] = useState<VerificationRequestView[]>([]);
  const [trainings, setTrainings] = useState<AssignedTrainingView[]>([]);
  const [defenseSessions, setDefenseSessions] = useState<DefenseSessionView[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const [defClaimId, setDefClaimId] = useState<string>('');
  const [defSkillName, setDefSkillName] = useState('');
  const [defWorkTitle, setDefWorkTitle] = useState('');
  const [defSnippet, setDefSnippet] = useState('');
  const [defUrl, setDefUrl] = useState('');
  const [defAiAssisted, setDefAiAssisted] = useState(true);
  const [defBusy, setDefBusy] = useState(false);
  const [answersBySession, setAnswersBySession] = useState<Record<number, Record<string, string>>>({});

  const [newSkill, setNewSkill] = useState('');
  const [newProficiency, setNewProficiency] = useState<'BEGINNER' | 'INTERMEDIATE' | 'ADVANCED'>('INTERMEDIATE');
  const [newQuote, setNewQuote] = useState('');

  const [verifyClaimId, setVerifyClaimId] = useState<number | null>(null);
  const [issuerName, setIssuerName] = useState('');
  const [issuerEmail, setIssuerEmail] = useState('');
  const [provenance, setProvenance] = useState<ContactProvenance>('CLAIMANT_SUPPLIED');
  const [verifyConsent, setVerifyConsent] = useState(false);
  const [verifyVisibility, setVerifyVisibility] = useState<'EMPLOYER_VISIBLE' | 'PRIVATE'>('EMPLOYER_VISIBLE');

  const [evidenceTitleByTraining, setEvidenceTitleByTraining] = useState<Record<number, string>>({});
  const [appealReasonByRequest, setAppealReasonByRequest] = useState<Record<number, string>>({});
  const [attachClaimId, setAttachClaimId] = useState<number | null>(null);
  const [evType, setEvType] = useState<'CERTIFICATE' | 'WORK_SAMPLE' | 'PROJECT_DELIVERABLE' | 'ASSESSMENT' | 'OTHER'>('WORK_SAMPLE');
  const [evTitle, setEvTitle] = useState('');
  const [evUrl, setEvUrl] = useState('');
  const [evVisibility, setEvVisibility] = useState<'EMPLOYER_VISIBLE' | 'PRIVATE'>('EMPLOYER_VISIBLE');

  const loadAll = async () => {
    setLoading(true);
    setError(null);
    try {
      const [c, v, t, d] = await Promise.all([
        ClaimsService.getMyClaims(),
        ClaimsService.getMyVerifications(),
        StaffingService.getMyTrainings(),
        DefenseGateService.listMySessions().catch(() => []),
      ]);
      setClaims(c || []);
      setVerifications(v || []);
      setTrainings(t || []);
      setDefenseSessions(d || []);
    } catch (e: any) {
      if (e?.status === 404) {
        setClaims([]);
        setVerifications([]);
        setTrainings([]);
        setError('No employee/trainee profile is linked to this account. Sign in as a trainee to manage personal claims.');
      } else {
        setError(e?.message || 'Failed to load claims and assigned trainings');
      }
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadAll();
  }, []);

  const handleAddClaim = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!newSkill.trim()) return;
    try {
      await ClaimsService.saveClaim({
        skillName: newSkill.trim(),
        proficiency: newProficiency,
        evidenceQuote: newQuote.trim() || undefined,
        visibility: 'PRIVATE',
      });
      setNewSkill('');
      setNewQuote('');
      onShowToast?.('Skill claim saved as PRIVATE');
      loadAll();
    } catch (err: any) {
      onShowToast?.(err?.message || 'Failed to save skill claim');
    }
  };

  const handleSubmitVisibility = async (claimId: number) => {
    try {
      await ClaimsService.submitToEmployer(claimId);
      onShowToast?.('Claim submitted to employer-visible profile');
      loadAll();
    } catch (err: any) {
      onShowToast?.(err?.message || 'Could not submit claim');
    }
  };

  const handleWithdrawVisibility = async (claimId: number) => {
    try {
      await ClaimsService.withdrawVisibility(claimId);
      onShowToast?.('Claim visibility withdrawn');
      loadAll();
    } catch (err: any) {
      onShowToast?.(err?.message || 'Cannot withdraw claim');
    }
  };

  const handleRequestVerification = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!verifyClaimId || !issuerName.trim()) return;
    if (!verifyConsent) {
      onShowToast?.('Please confirm explicit consent before submitting a verification request');
      return;
    }
    try {
      await ClaimsService.createVerification({
        subjectType: 'SKILL_CLAIM',
        subjectId: verifyClaimId,
        issuerName: issuerName.trim(),
        issuerContactEmail: issuerEmail.trim() || undefined,
        contactProvenance: provenance,
        consentGiven: verifyConsent,
        visibilityChoice: verifyVisibility,
      });
      setVerifyClaimId(null);
      setIssuerName('');
      setIssuerEmail('');
      setVerifyConsent(false);
      setVerifyVisibility('EMPLOYER_VISIBLE');
      onShowToast?.('Verification request submitted');
      loadAll();
    } catch (err: any) {
      onShowToast?.(err?.message || 'Failed to submit verification');
    }
  };

  const handleAttachEvidence = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!attachClaimId || !evTitle.trim()) return;
    try {
      await ClaimsService.addEvidence({
        skillClaimId: attachClaimId,
        evidenceType: evType,
        title: evTitle.trim(),
        urlOrReference: evUrl.trim() || undefined,
        visibility: evVisibility,
      });
      setAttachClaimId(null);
      setEvTitle('');
      setEvUrl('');
      onShowToast?.('Evidence attached to skill claim');
      loadAll();
    } catch (err: any) {
      onShowToast?.(err?.message || 'Failed to attach evidence');
    }
  };

  const handleAppealVerification = async (requestId: number) => {
    const reason = (appealReasonByRequest[requestId] || '').trim();
    if (!reason) {
      onShowToast?.('Enter an appeal reason before submitting');
      return;
    }
    try {
      await ClaimsService.appealVerification(requestId, reason);
      setAppealReasonByRequest((prev) => ({ ...prev, [requestId]: '' }));
      onShowToast?.('Verification appeal recorded');
      loadAll();
    } catch (err: any) {
      onShowToast?.(err?.message || 'Failed to submit appeal');
    }
  };

  const handleStartDefense = async (e: React.FormEvent) => {
    e.preventDefault();
    const chosenClaim = claims.find((c) => String(c.id) === defClaimId);
    const skillName = chosenClaim ? chosenClaim.skillName : defSkillName.trim();
    if (!skillName || !defWorkTitle.trim() || defSnippet.trim().length < 20) {
      onShowToast?.('Provide a skill, work title, and at least 20 chars of code/PR/architecture context');
      return;
    }
    setDefBusy(true);
    try {
      await DefenseGateService.startSession({
        skillClaimId: chosenClaim ? chosenClaim.id : undefined,
        skillName,
        workTitle: defWorkTitle.trim(),
        artifactSnippet: defSnippet.trim(),
        artifactUrl: defUrl.trim() || undefined,
        aiAssistedDisclosure: defAiAssisted,
      });
      setDefWorkTitle('');
      setDefSnippet('');
      setDefUrl('');
      onShowToast?.('Private fault-injection challenges generated (invisible to employers)');
      await loadAll();
    } catch (err: any) {
      onShowToast?.(err?.message || 'Failed to start defense session');
    } finally {
      setDefBusy(false);
    }
  };

  const handleSubmitDefense = async (session: DefenseSessionView) => {
    const map = answersBySession[session.id] || {};
    const answers = session.questions.map((q) => ({
      questionId: q.id,
      answer: (map[q.id] || '').trim(),
    }));
    if (answers.some((a) => !a.answer)) {
      onShowToast?.('Answer all 3 fault-injection defense questions before submitting');
      return;
    }
    setDefBusy(true);
    try {
      const updated = await DefenseGateService.submitAnswers(session.id, answers);
      onShowToast?.(
        updated.status === 'PASSED'
          ? `Defense PASSED (${updated.comprehensionScore}%) - ready to promote if you choose`
          : `Private feedback ready (${updated.comprehensionScore}%) - remains invisible to employers`
      );
      await loadAll();
    } catch (err: any) {
      onShowToast?.(err?.message || 'Failed to evaluate defense answers');
    } finally {
      setDefBusy(false);
    }
  };

  const handlePromoteDefense = async (sessionId: number) => {
    try {
      await DefenseGateService.promoteSession(sessionId);
      onShowToast?.('Defense proof promoted as employer-visible ASSESSMENT evidence (human review required)');
      await loadAll();
    } catch (err: any) {
      onShowToast?.(err?.message || 'Could not promote defense session');
    }
  };

  const handleSubmitTrainingEvidence = async (trainingId: number) => {
    const title = evidenceTitleByTraining[trainingId]?.trim();
    if (!title) {
      onShowToast?.('Enter an evidence title or certificate reference first');
      return;
    }
    try {
      await StaffingService.submitTrainingEvidence(trainingId, { evidenceTitle: title });
      setEvidenceTitleByTraining((prev) => ({ ...prev, [trainingId]: '' }));
      onShowToast?.('Training completion evidence submitted for manager review');
      loadAll();
    } catch (err: any) {
      onShowToast?.(err?.message || 'Failed to submit evidence');
    }
  };

  return (
    <div className="space-y-6">
      <div className="rounded-2xl border border-white/10 bg-slate-900/60 p-6 flex flex-col md:flex-row md:items-center justify-between gap-4">
        <div>
          <h1 className="text-xl font-bold text-white">Claims, Evidence & Defense-of-Work Gate</h1>
          <p className="mt-1 text-sm text-slate-400">
            Every skill claim and comprehension drill starts <span className="text-amber-300 font-medium">PRIVATE</span>. Failed drills never cross to employers.
          </p>
        </div>
        <div className="flex gap-2">
          <button
            type="button"
            onClick={() => setActiveTab('claims')}
            className={`rounded-xl px-4 py-2 text-xs font-semibold ${
              activeTab === 'claims'
                ? 'bg-sky-500 text-slate-950'
                : 'border border-white/10 bg-slate-950 text-slate-300 hover:bg-white/10'
            }`}
          >
            Claims & Training ({claims.length})
          </button>
          <button
            type="button"
            onClick={() => setActiveTab('defense')}
            className={`rounded-xl px-4 py-2 text-xs font-semibold ${
              activeTab === 'defense'
                ? 'bg-emerald-500 text-slate-950'
                : 'border border-white/10 bg-slate-950 text-slate-300 hover:bg-white/10'
            }`}
          >
            Private Defense-of-Work Gate ({defenseSessions.length})
          </button>
        </div>
      </div>

      {activeTab === 'defense' && (
        <div className="space-y-6">
          <form onSubmit={handleStartDefense} className="rounded-2xl border border-emerald-500/30 bg-slate-900/60 p-5 space-y-3">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <div className="text-sm font-semibold text-white">
                Start Private Fault-Injection Defense (Claude/AI-Assisted Work Welcome)
              </div>
              <span className="rounded bg-amber-500/15 px-2.5 py-0.5 text-[11px] font-mono text-amber-300">
                STRICTLY PRIVATE SANDBOX (403 TO EMPLOYERS)
              </span>
            </div>
            <p className="text-xs text-slate-400">
              Paste a code snippet, PR diff, or architecture summary you built (even using Claude Code). You will face 3 production fault-injection challenges. Failed runs stay private; only a PASSED run you explicitly promote becomes employer-visible evidence.
            </p>
            <div className="grid grid-cols-1 gap-3 md:grid-cols-3">
              <select
                value={defClaimId}
                onChange={(e) => {
                  setDefClaimId(e.target.value);
                  const found = claims.find((c) => String(c.id) === e.target.value);
                  if (found) setDefSkillName(found.skillName);
                }}
                className="rounded-lg border border-white/10 bg-slate-950 px-3 py-2 text-xs text-white"
              >
                <option value="">Link to existing skill claim (optional)...</option>
                {claims.map((c) => (
                  <option key={c.id} value={String(c.id)}>{c.skillName} ({c.freshnessBand || 'HOT'})</option>
                ))}
              </select>
              <input
                value={defSkillName}
                onChange={(e) => setDefSkillName(e.target.value)}
                placeholder="Skill to defend (e.g. PostgreSQL, Spring Boot, React)"
                className="rounded-lg border border-white/10 bg-slate-950 px-3 py-2 text-xs text-white"
                required={!defClaimId}
              />
              <input
                value={defWorkTitle}
                onChange={(e) => setDefWorkTitle(e.target.value)}
                placeholder="Work / PR title (e.g. Payments Ledger PR #42)"
                className="rounded-lg border border-white/10 bg-slate-950 px-3 py-2 text-xs text-white"
                required
              />
            </div>
            <textarea
              rows={4}
              value={defSnippet}
              onChange={(e) => setDefSnippet(e.target.value)}
              placeholder="Paste the code, SQL query, PR diff, or architecture invariants you want to defend..."
              className="w-full rounded-lg border border-white/10 bg-slate-950 px-3 py-2 text-xs font-mono text-white"
              required
            />
            <div className="flex flex-wrap items-center justify-between gap-3">
              <input
                value={defUrl}
                onChange={(e) => setDefUrl(e.target.value)}
                placeholder="Optional PR / repo link (https://github.com/...)"
                className="flex-1 min-w-[220px] rounded-lg border border-white/10 bg-slate-950 px-3 py-2 text-xs text-white"
              />
              <label className="flex items-center gap-2 text-xs text-slate-300">
                <input type="checkbox" checked={defAiAssisted} onChange={(e) => setDefAiAssisted(e.target.checked)} />
                <span>AI coding assistant (e.g. Claude Code) used during authoring</span>
              </label>
              <button
                type="submit"
                disabled={defBusy}
                className="rounded-lg bg-emerald-500 px-4 py-2 text-xs font-semibold text-slate-950 hover:bg-emerald-400 disabled:opacity-50"
              >
                Generate 3 Fault-Injection Challenges
              </button>
            </div>
          </form>

          <div className="space-y-4">
            {defenseSessions.length === 0 ? (
              <div className="rounded-2xl border border-white/10 bg-slate-900/60 p-6 text-sm text-slate-400">
                No private defense sessions yet. Submit a recent code snippet or PR above to test your production debugging readiness safely.
              </div>
            ) : (
              defenseSessions.map((s) => (
                <div key={s.id} className="rounded-2xl border border-white/10 bg-slate-900/60 p-5 space-y-4">
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <div>
                      <div className="font-semibold text-white">
                        {s.workTitle} - <span className="text-sky-300">{s.skillName}</span>
                      </div>
                      <div className="text-[11px] text-slate-400">
                        Provider: {s.evaluatorProvider} | {s.employerVisible ? 'PROMOTED TO EMPLOYER EVIDENCE' : 'PRIVATE (INVISIBLE TO EMPLOYERS)'}
                      </div>
                    </div>
                    <div className="flex items-center gap-2">
                      {s.comprehensionScore !== undefined && s.comprehensionScore !== null && (
                        <span className="rounded bg-white/10 px-2.5 py-1 text-xs font-mono font-semibold text-white">
                          Score: {s.comprehensionScore}%
                        </span>
                      )}
                      <span className={`rounded px-2.5 py-1 text-xs font-mono font-semibold ${
                        s.status === 'PROMOTED' || s.status === 'PASSED'
                          ? 'bg-emerald-500/20 text-emerald-300'
                          : s.status === 'NEEDS_STUDY'
                          ? 'bg-amber-500/20 text-amber-300'
                          : 'bg-sky-500/20 text-sky-300'
                      }`}>
                        {s.status}
                      </span>
                    </div>
                  </div>

                  <div className="space-y-3">
                    {s.questions.map((q) => {
                      const savedAns = s.answers?.find((a) => a.questionId === q.id)?.answer;
                      const fb = s.questionFeedback?.find((f) => f.questionId === q.id);
                      const draftVal = answersBySession[s.id]?.[q.id] ?? savedAns ?? '';
                      return (
                        <div key={q.id} className="rounded-xl border border-white/10 bg-slate-950/60 p-3.5 space-y-2">
                          <div className="flex flex-wrap items-center justify-between gap-2 text-xs">
                            <span className="font-mono font-semibold text-amber-300">{q.id} [{q.category}] - Fault: {q.injectedFault}</span>
                            {fb && (
                              <span className={`font-mono ${fb.passed ? 'text-emerald-300' : 'text-amber-300'}`}>
                                {fb.score}% ({fb.passed ? 'PASS' : 'STUDY'})
                              </span>
                            )}
                          </div>
                          <p className="text-xs text-slate-200">{q.prompt}</p>
                          <textarea
                            rows={2}
                            disabled={s.status === 'PROMOTED'}
                            value={draftVal}
                            onChange={(e) =>
                              setAnswersBySession((prev) => ({
                                ...prev,
                                [s.id]: { ...(prev[s.id] || {}), [q.id]: e.target.value },
                              }))
                            }
                            placeholder="Explain the root cause, blast radius, and concrete fix in your own words..."
                            className="w-full rounded-lg border border-white/10 bg-slate-900 px-3 py-2 text-xs text-white disabled:opacity-60"
                          />
                          {fb && <div className="text-[11px] text-slate-400">{fb.feedback}</div>}
                        </div>
                      );
                    })}
                  </div>

                  {s.socraticFeedback && (
                    <div className="rounded-xl border border-white/10 bg-slate-950/80 p-3 text-xs text-slate-300">
                      {s.socraticFeedback}
                    </div>
                  )}

                  <div className="flex flex-wrap gap-2">
                    {s.status !== 'PROMOTED' && (
                      <button
                        type="button"
                        disabled={defBusy}
                        onClick={() => handleSubmitDefense(s)}
                        className="rounded-lg bg-sky-500 px-4 py-2 text-xs font-semibold text-slate-950 hover:bg-sky-400 disabled:opacity-50"
                      >
                        {s.status === 'IN_PROGRESS' ? 'Submit Defense for Private Grading' : 'Re-submit Improved Defense'}
                      </button>
                    )}
                    {s.status === 'PASSED' && (
                      <button
                        type="button"
                        onClick={() => handlePromoteDefense(s.id)}
                        className="rounded-lg bg-emerald-500 px-4 py-2 text-xs font-semibold text-slate-950 hover:bg-emerald-400"
                      >
                        Promote Proof to Employer-Visible Evidence (Consent Gate)
                      </button>
                    )}
                  </div>
                </div>
              ))
            )}
          </div>
        </div>
      )}

      {activeTab === 'claims' && (
        <div className="space-y-6">

      {error && (
        <div className="flex items-center gap-2 rounded-xl border border-rose-500/30 bg-rose-500/10 p-4 text-sm text-rose-300">
          <AlertCircle className="h-4 w-4 shrink-0" />
          <span>{error}</span>
        </div>
      )}

      {/* Add Claim Form */}
      <form onSubmit={handleAddClaim} className="rounded-2xl border border-white/10 bg-slate-900/60 p-5 space-y-4">
        <div className="flex items-center gap-2 text-sm font-semibold text-white">
          <FilePlus2 className="h-4 w-4 text-sky-400" />
          Add or Correct a Skill Claim
        </div>
        <div className="grid grid-cols-1 gap-3 md:grid-cols-4">
          <input
            value={newSkill}
            onChange={(e) => setNewSkill(e.target.value)}
            placeholder="Skill name (e.g. PostgreSQL, React)"
            className="rounded-lg border border-white/10 bg-slate-950 px-3 py-2 text-sm text-white placeholder-slate-500"
            required
          />
          <select
            value={newProficiency}
            onChange={(e) => setNewProficiency(e.target.value as any)}
            className="rounded-lg border border-white/10 bg-slate-950 px-3 py-2 text-sm text-white"
          >
            <option value="BEGINNER">Beginner</option>
            <option value="INTERMEDIATE">Intermediate</option>
            <option value="ADVANCED">Advanced</option>
          </select>
          <input
            value={newQuote}
            onChange={(e) => setNewQuote(e.target.value)}
            placeholder="Evidence note / resume quote"
            className="rounded-lg border border-white/10 bg-slate-950 px-3 py-2 text-sm text-white placeholder-slate-500"
          />
          <button
            type="submit"
            className="rounded-lg bg-sky-500 px-4 py-2 text-sm font-semibold text-slate-950 hover:bg-sky-400 transition"
          >
            Save Claim (Private)
          </button>
        </div>
      </form>

      {/* Claims List */}
      <div className="rounded-2xl border border-white/10 bg-slate-900/60 p-5 space-y-4">
        <h2 className="text-base font-semibold text-white">My Skill Claims ({claims.length})</h2>
        {loading ? (
          <p className="text-sm text-slate-400">Loading claims...</p>
        ) : claims.length === 0 ? (
          <p className="text-sm text-slate-400">No skill claims yet. Upload a resume or add a claim above.</p>
        ) : (
          <div className="space-y-3">
            {claims.map((c) => (
              <div key={c.id} className="rounded-xl border border-white/10 bg-slate-950/60 p-4 flex flex-col gap-3 md:flex-row md:items-center md:justify-between">
                <div>
                  <div className="flex flex-wrap items-center gap-2">
                    <span className="font-semibold text-white">{c.skillName}</span>
                    <span className="rounded bg-white/10 px-2 py-0.5 text-[11px] text-slate-300">{c.proficiency}</span>
                    <span className="rounded bg-sky-500/15 px-2 py-0.5 text-[11px] text-sky-300">{c.source}</span>
                    <span className={`rounded px-2 py-0.5 text-[11px] font-medium ${
                      c.visibility === 'EMPLOYER_VISIBLE'
                        ? 'bg-emerald-500/15 text-emerald-300'
                        : c.visibility === 'WITHDRAWN'
                        ? 'bg-rose-500/15 text-rose-300'
                        : 'bg-amber-500/15 text-amber-300'
                    }`}>
                      {c.visibility}
                    </span>
                    <span className="rounded bg-purple-500/15 px-2 py-0.5 text-[11px] text-purple-300">
                      {c.verificationStatus}
                    </span>
                    {c.verificationDepth && (
                      <span className="rounded border border-white/10 bg-white/5 px-2 py-0.5 text-[11px] text-slate-300">
                        {c.verificationDepth}
                      </span>
                    )}
                    {c.freshnessBand && (
                      <span className={`rounded px-2 py-0.5 text-[11px] font-mono font-semibold ${
                        c.freshnessBand === 'HOT'
                          ? 'bg-emerald-500/15 text-emerald-300'
                          : c.freshnessBand === 'COOLING'
                          ? 'bg-amber-500/15 text-amber-300'
                          : 'bg-rose-500/15 text-rose-300'
                      }`}>
                        {c.freshnessBand} ({c.daysSinceVerified ?? 0}d)
                      </span>
                    )}
                  </div>
                  {c.evidenceQuote && <p className="mt-1 text-xs text-slate-400">{c.evidenceQuote}</p>}
                  {c.lastArtifactSummary && c.lastArtifactSummary !== c.evidenceQuote && (
                    <p className="mt-0.5 text-[11px] text-emerald-300">Last verified artifact: {c.lastArtifactSummary}</p>
                  )}
                  {c.modelName && (
                    <p className="mt-1 text-[11px] text-slate-500">
                      Extracted by {c.modelName} ({c.promptVersion})
                    </p>
                  )}
                  {c.evidences?.length > 0 && (
                    <div className="mt-2 flex flex-wrap gap-1.5">
                      {c.evidences.map((ev) => (
                        <span
                          key={ev.id}
                          className="rounded border border-white/10 bg-white/5 px-2 py-0.5 text-[10px] text-slate-300"
                        >
                          {ev.evidenceType}: {ev.title} ({ev.visibility})
                        </span>
                      ))}
                    </div>
                  )}
                </div>

                <div className="flex flex-wrap items-center gap-2">
                  {c.visibility !== 'EMPLOYER_VISIBLE' && (
                    <button
                      onClick={() => handleSubmitVisibility(c.id)}
                      className="inline-flex items-center gap-1.5 rounded-lg bg-emerald-500/20 px-3 py-1.5 text-xs font-medium text-emerald-300 hover:bg-emerald-500/30"
                    >
                      <Eye className="h-3.5 w-3.5" /> Submit to Employer
                    </button>
                  )}
                  {c.visibility === 'EMPLOYER_VISIBLE' && !c.citedInCompletedAssignment && (
                    <button
                      onClick={() => handleWithdrawVisibility(c.id)}
                      className="inline-flex items-center gap-1.5 rounded-lg bg-rose-500/15 px-3 py-1.5 text-xs font-medium text-rose-300 hover:bg-rose-500/25"
                    >
                      <EyeOff className="h-3.5 w-3.5" /> Withdraw
                    </button>
                  )}
                  {c.citedInCompletedAssignment && (
                    <span className="inline-flex items-center gap-1 text-[11px] text-slate-400">
                      <ShieldCheck className="h-3.5 w-3.5 text-emerald-400" /> Cited in assignment
                    </span>
                  )}
                  <button
                    disabled={
                      c.visibility === 'WITHDRAWN' ||
                      c.verificationStatus === 'PENDING' ||
                      c.verificationStatus === 'INDEPENDENTLY_CORROBORATED' ||
                      c.verificationStatus === 'EMPLOYER_CONFIRMED'
                    }
                    onClick={() => {
                      setVerifyClaimId(c.id);
                      setIssuerName('');
                      setIssuerEmail('');
                      setProvenance('CLAIMANT_SUPPLIED');
                      setVerifyVisibility('EMPLOYER_VISIBLE');
                      setVerifyConsent(false);
                    }}
                    className="inline-flex items-center gap-1.5 rounded-lg bg-white/10 px-3 py-1.5 text-xs font-medium text-white hover:bg-white/20 disabled:opacity-40 disabled:cursor-not-allowed"
                  >
                    <Send className="h-3.5 w-3.5" /> Request Verification
                  </button>
                  <button
                    type="button"
                    onClick={() => {
                      setDefClaimId(String(c.id));
                      setDefSkillName(c.skillName);
                      setActiveTab('defense');
                    }}
                    className="inline-flex items-center gap-1.5 rounded-lg bg-purple-500/20 px-3 py-1.5 text-xs font-medium text-purple-300 hover:bg-purple-500/30"
                  >
                    <ShieldCheck className="h-3.5 w-3.5" /> Defend Skill
                  </button>
                  <button
                    type="button"
                    onClick={() => {
                      setAttachClaimId(c.id);
                      setEvTitle('');
                      setEvUrl('');
                    }}
                    className="inline-flex items-center gap-1.5 rounded-lg bg-sky-500/15 px-3 py-1.5 text-xs font-medium text-sky-300 hover:bg-sky-500/25"
                  >
                    <FilePlus2 className="h-3.5 w-3.5" /> Attach Evidence
                  </button>
                </div>
              </div>
            ))}
          </div>
        )}
      </div>

      {/* Attach Evidence Inline Panel */}
      {attachClaimId && (
        <form onSubmit={handleAttachEvidence} className="rounded-2xl border border-emerald-500/30 bg-slate-900/90 p-5 space-y-3">
          <div className="text-sm font-semibold text-white">
            Attach Evidence to {claims.find((c) => c.id === attachClaimId)?.skillName || `Claim #${attachClaimId}`}
          </div>
          <div className="grid grid-cols-1 gap-3 md:grid-cols-4">
            <select
              value={evType}
              onChange={(e) => setEvType(e.target.value as any)}
              className="rounded-lg border border-white/10 bg-slate-950 px-3 py-2 text-xs text-white"
            >
              <option value="WORK_SAMPLE">Work Sample</option>
              <option value="PROJECT_DELIVERABLE">Project Deliverable</option>
              <option value="CERTIFICATE">Certificate</option>
              <option value="ASSESSMENT">Assessment</option>
              <option value="OTHER">Other</option>
            </select>
            <input
              value={evTitle}
              onChange={(e) => setEvTitle(e.target.value)}
              placeholder="Evidence title (e.g. GitHub Repo / Cert)"
              className="rounded-lg border border-white/10 bg-slate-950 px-3 py-2 text-xs text-white"
              required
            />
            <input
              value={evUrl}
              onChange={(e) => setEvUrl(e.target.value)}
              placeholder="URL or reference (https://...)"
              className="rounded-lg border border-white/10 bg-slate-950 px-3 py-2 text-xs text-white"
            />
            <select
              value={evVisibility}
              onChange={(e) => setEvVisibility(e.target.value as 'EMPLOYER_VISIBLE' | 'PRIVATE')}
              className="rounded-lg border border-white/10 bg-slate-950 px-3 py-2 text-xs text-white"
            >
              <option value="EMPLOYER_VISIBLE">Employer Visible</option>
              <option value="PRIVATE">Private</option>
            </select>
          </div>
          <div className="flex gap-2">
            <button type="submit" className="rounded-lg bg-emerald-500 px-4 py-2 text-xs font-semibold text-slate-950">
              Save Evidence
            </button>
            <button type="button" onClick={() => setAttachClaimId(null)} className="rounded-lg bg-white/10 px-4 py-2 text-xs text-slate-300">
              Cancel
            </button>
          </div>
        </form>
      )}

      {/* Verification Request Modal / Inline Panel */}
      {verifyClaimId && (
        <form onSubmit={handleRequestVerification} className="rounded-2xl border border-sky-500/30 bg-slate-900/90 p-5 space-y-3">
          <div className="text-sm font-semibold text-white">Submit Verification Request (Claim #{verifyClaimId})</div>
          <div className="grid grid-cols-1 gap-3 md:grid-cols-3">
            <input
              value={issuerName}
              onChange={(e) => setIssuerName(e.target.value)}
              placeholder="Issuer / Organization (e.g. DSATM Skills Academy)"
              className="rounded-lg border border-white/10 bg-slate-950 px-3 py-2 text-sm text-white"
              required
            />
            <input
              value={issuerEmail}
              onChange={(e) => setIssuerEmail(e.target.value)}
              placeholder="Verifier Contact Email"
              className="rounded-lg border border-white/10 bg-slate-950 px-3 py-2 text-sm text-white"
            />
            <select
              value={provenance}
              onChange={(e) => setProvenance(e.target.value as ContactProvenance)}
              className="rounded-lg border border-white/10 bg-slate-950 px-3 py-2 text-sm text-white"
            >
              <option value="CLAIMANT_SUPPLIED">Claimant Supplied</option>
              <option value="ISSUER_DOMAIN_VERIFIED">Issuer Domain Verified</option>
              <option value="INSTITUTE_REGISTRY">Institute Registry</option>
            </select>
          </div>
          <div className="grid grid-cols-1 gap-3 md:grid-cols-2 items-center">
            <select
              value={verifyVisibility}
              onChange={(e) => setVerifyVisibility(e.target.value as 'EMPLOYER_VISIBLE' | 'PRIVATE')}
              className="rounded-lg border border-white/10 bg-slate-950 px-3 py-2 text-xs text-white"
            >
              <option value="EMPLOYER_VISIBLE">Visibility after verification: Employer Visible</option>
              <option value="PRIVATE">Visibility after verification: Keep Private</option>
            </select>
            <label className="flex items-center gap-2 text-xs text-slate-300">
              <input
                type="checkbox"
                checked={verifyConsent}
                onChange={(e) => setVerifyConsent(e.target.checked)}
                required
              />
              <span>I consent to contacting this issuer to verify this claim.</span>
            </label>
          </div>
          <div className="flex gap-2">
            <button
              type="submit"
              disabled={!verifyConsent}
              className="rounded-lg bg-sky-500 px-4 py-2 text-xs font-semibold text-slate-950 disabled:opacity-40"
            >
              Submit Request
            </button>
            <button
              type="button"
              onClick={() => {
                setVerifyClaimId(null);
                setVerifyConsent(false);
              }}
              className="rounded-lg bg-white/10 px-4 py-2 text-xs text-slate-300"
            >
              Cancel
            </button>
          </div>
        </form>
      )}

      {/* Assigned Trainings from Employer */}
      <div className="rounded-2xl border border-white/10 bg-slate-900/60 p-5 space-y-4">
        <div className="flex items-center gap-2 text-base font-semibold text-white">
          <GraduationCap className="h-5 w-5 text-amber-400" />
          Employer-Assigned Training ({trainings.length})
        </div>
        {trainings.length === 0 ? (
          <p className="text-sm text-slate-400">No project-linked training assigned to you.</p>
        ) : (
          <div className="space-y-3">
            {trainings.map((t) => (
              <div key={t.id} className="rounded-xl border border-white/10 bg-slate-950/60 p-4 space-y-2">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <div>
                    <div className="font-semibold text-white">
                      {t.targetSkillName} — <span className="text-sky-300">{t.projectName} ({t.projectRoleTitle})</span>
                    </div>
                    <div className="text-xs text-slate-400">Rationale: {t.rationale}</div>
                    {t.deadline && <div className="text-xs text-amber-300">Deadline: {t.deadline}</div>}
                  </div>
                  <span className="rounded bg-white/10 px-2.5 py-1 text-xs font-medium text-white">{t.status}</span>
                </div>
                {t.status === 'EVIDENCE_SUBMITTED' && (
                  <div className="text-xs text-amber-300">
                    Evidence submitted ({t.submittedEvidenceTitle || 'pending review'}) — awaiting manager decision.
                  </div>
                )}
                {t.status !== 'MANAGER_APPROVED' && t.status !== 'EVIDENCE_SUBMITTED' && (
                  <div className="flex gap-2 pt-2">
                    <input
                      value={evidenceTitleByTraining[t.id] || ''}
                      onChange={(e) => setEvidenceTitleByTraining({ ...evidenceTitleByTraining, [t.id]: e.target.value })}
                      placeholder="Evidence title / certificate ref..."
                      className="flex-1 rounded-lg border border-white/10 bg-slate-900 px-3 py-1.5 text-xs text-white"
                    />
                    <button
                      onClick={() => handleSubmitTrainingEvidence(t.id)}
                      className="rounded-lg bg-emerald-500 px-3 py-1.5 text-xs font-semibold text-slate-950"
                    >
                      Submit Completion Evidence
                    </button>
                  </div>
                )}
                {t.status === 'MANAGER_APPROVED' && (
                  <div className="flex items-center gap-1.5 text-xs text-emerald-300">
                    <CheckCircle2 className="h-4 w-4" /> Approved by manager — skill eligibility updated
                  </div>
                )}
              </div>
            ))}
          </div>
        )}
      </div>

      {/* Verification Status & History */}
      <div className="rounded-2xl border border-white/10 bg-slate-900/60 p-5 space-y-3">
        <div className="flex items-center gap-2 text-base font-semibold text-white">
          <ShieldAlert className="h-5 w-5 text-purple-400" />
          My Verification Requests ({verifications.length})
        </div>
        {verifications.map((v) => (
          <div key={v.id} className="rounded-xl border border-white/10 bg-slate-950/60 p-3 text-xs space-y-1">
            <div className="flex items-center justify-between">
              <span className="font-semibold text-white">
                {v.subjectType === 'SKILL_CLAIM'
                  ? (claims.find((c) => c.id === v.subjectId)?.skillName || `Skill Claim #${v.subjectId}`)
                  : `${v.subjectType} #${v.subjectId}`} · {v.issuerName}
              </span>
              <span className="rounded bg-purple-500/20 px-2 py-0.5 text-purple-300">{v.status}</span>
            </div>
            <div className="text-slate-400">Provenance: {v.contactProvenance}</div>
            {v.history?.length > 0 && (
              <div className="text-slate-500">
                History: {v.history.map((h) => `${h.toStatus} (${h.changedBy})`).join(' → ')}
              </div>
            )}
            {(v.status === 'REJECTED' || v.status === 'DISPUTED' || v.status === 'EXPIRED') && (
              <div className="flex gap-2 pt-1.5">
                <input
                  value={appealReasonByRequest[v.id] || ''}
                  onChange={(e) => setAppealReasonByRequest((prev) => ({ ...prev, [v.id]: e.target.value }))}
                  placeholder="Provide additional context or proof to appeal..."
                  className="flex-1 rounded-lg border border-white/10 bg-slate-900 px-2.5 py-1 text-xs text-white"
                />
                <button
                  type="button"
                  onClick={() => handleAppealVerification(v.id)}
                  className="rounded-lg bg-amber-500/20 hover:bg-amber-500/30 px-3 py-1 text-xs font-medium text-amber-300"
                >
                  Appeal
                </button>
              </div>
            )}
          </div>
        ))}
      </div>
        </div>
      )}
    </div>
  );
};
