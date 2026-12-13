import React, { useState, useEffect } from 'react';
import {
  ShieldCheck,
  Clock,
  CheckCircle2,
  AlertTriangle,
  Search,
  Award,
  Briefcase,
  Lock,
  RefreshCw,
} from 'lucide-react';
import { ClaimsService, EmploymentService, StaffingService, TrainingService } from '../services/modules';
import {
  AssignedTrainingView,
  EmploymentOutcome,
  FollowUpRecord,
  EmploymentVerification,
  PublicCertificateVerification,
  UserSummary,
  VerificationRequestView,
} from '../types/api';

import { PortalMode } from '../components/Sidebar';

interface OutcomesTrackerPageProps {
  currentUser: UserSummary | null;
  portalMode?: PortalMode;
  onOpenLogin: () => void;
}

export const OutcomesTrackerPage: React.FC<OutcomesTrackerPageProps> = ({
  currentUser,
  portalMode,
  onOpenLogin,
}) => {
  const [outcomes, setOutcomes] = useState<EmploymentOutcome[]>([]);
  const [followUps, setFollowUps] = useState<FollowUpRecord[]>([]);
  const [verifications, setVerifications] = useState<EmploymentVerification[]>([]);
  const [claimVerifications, setClaimVerifications] = useState<VerificationRequestView[]>([]);
  const [assignedTrainings, setAssignedTrainings] = useState<AssignedTrainingView[]>([]);
  const [actionError, setActionError] = useState<string | null>(null);
  const [loading, setLoading] = useState(false);

  const isAdminOrStaff = currentUser?.role === 'ADMIN' || currentUser?.role === 'INSTITUTE_STAFF';
  const isEmployerOrManager =
    portalMode === 'employer' ||
    (!portalMode && (currentUser?.role === 'EMPLOYER' || currentUser?.role === 'MANAGER'));

  // Public Certificate Verifier
  const [certNumber, setCertNumber] = useState('');
  const [certResult, setCertResult] = useState<PublicCertificateVerification | null>(null);
  const [certError, setCertError] = useState<string | null>(null);
  const [verifyingCert, setVerifyingCert] = useState(false);

  const loadData = async () => {
    setLoading(true);
    setActionError(null);
    try {
      if (isEmployerOrManager) {
        setOutcomes([]);
        setFollowUps([]);
        setVerifications([]);
        const [tr, cv] = await Promise.all([
          StaffingService.getAllTrainings().catch(() => []),
          ClaimsService.getAllVerifications().catch(() => []),
        ]);
        setAssignedTrainings(Array.isArray(tr) ? tr : []);
        setClaimVerifications(Array.isArray(cv) ? cv : []);
        return;
      }
      if (!isAdminOrStaff) {
        setOutcomes([]);
        setFollowUps([]);
        setVerifications([]);
        setClaimVerifications([]);
        setAssignedTrainings([]);
        return;
      }
      setAssignedTrainings([]);
      const [outRes, folRes, verRes, cvRes] = await Promise.all([
        EmploymentService.getOutcomes().catch(() => []),
        EmploymentService.getFollowUps().catch(() => []),
        EmploymentService.getVerifications().catch(() => []),
        ClaimsService.getAllVerifications().catch(() => []),
      ]);
      setOutcomes(Array.isArray(outRes) ? outRes : []);
      setFollowUps(Array.isArray(folRes) ? folRes : []);
      setVerifications(Array.isArray(verRes) ? verRes : []);
      setClaimVerifications(Array.isArray(cvRes) ? cvRes : []);
    } catch (err) {
      setActionError(err instanceof Error ? err.message : 'Failed to load verification data.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadData();
  }, [currentUser, portalMode]);

  const handleVerifyCert = async (code: string) => {
    if (!code.trim()) return;
    setVerifyingCert(true);
    setCertError(null);
    try {
      const res = await TrainingService.verifyPublicCertificate(code.trim());
      setCertResult(res);
    } catch {
      setCertResult(null);
      setCertError('Certificate not found or invalid credential number.');
    } finally {
      setVerifyingCert(false);
    }
  };

  const handleReviewVerification = async (
    id: number | undefined,
    status: 'VERIFIED' | 'FLAGGED_CONFLICT'
  ) => {
    if (!id) return;
    setActionError(null);
    try {
      await EmploymentService.reviewVerification(
        id,
        status,
        status === 'VERIFIED' ? 'Verified via SkillLoop Admin Console' : 'Flagged for audit review'
      );
      await loadData();
    } catch (err) {
      setActionError(err instanceof Error ? err.message : 'Could not update employment verification.');
    }
  };

  const handleReviewClaimVerification = async (
    requestId: number,
    newStatus: 'EMPLOYER_CONFIRMED' | 'INDEPENDENTLY_CORROBORATED' | 'REJECTED'
  ) => {
    setActionError(null);
    try {
      await ClaimsService.reviewVerification(requestId, {
        newStatus,
        reviewerNotes: `Reviewed as ${newStatus} via Verification Queue`,
      });
      await loadData();
    } catch (err) {
      setActionError(err instanceof Error ? err.message : 'Could not review skill claim verification.');
    }
  };

  const handleReviewTraining = async (trainingId: number, approved: boolean) => {
    setActionError(null);
    try {
      await StaffingService.reviewTrainingEvidence(trainingId, {
        approved,
        notes: approved ? 'Confirmed via Employer Verification Queue' : 'Please submit clearer completion evidence',
      });
      await loadData();
    } catch (err) {
      setActionError(err instanceof Error ? err.message : 'Could not review training evidence.');
    }
  };

  return (
    <div className="p-6 max-w-7xl mx-auto space-y-6">
      {/* Header */}
      <div className="flex flex-col md:flex-row md:items-center justify-between gap-4 bg-[#111111] border border-white/10 rounded-2xl p-6">
        <div>
          <div className="flex items-center gap-2 text-xs font-mono text-emerald-400 uppercase tracking-wider mb-1">
            <ShieldCheck className="w-3.5 h-3.5" />
            <span>07 // Longitudinal Outcome Tracker & Verification Engine</span>
          </div>
          <h1 className="text-2xl font-bold text-white tracking-tight">
            Graduate Follow-Ups (3, 6, 12 Months) & Verification
          </h1>
          <p className="text-sm text-neutral-400 mt-1">
            Tracks employment, self-employment, apprenticeships, and salary progression. Non-responders are marked as{' '}
            <span className="font-mono text-amber-300">OUTCOME_UNKNOWN</span>, never unemployed.
          </p>
        </div>
        <div className="flex items-center gap-3">
          {!currentUser && (
            <button
              onClick={onOpenLogin}
              className="px-4 py-2 rounded-xl bg-sky-500 hover:bg-sky-400 text-black text-xs font-semibold flex items-center gap-2"
            >
              <Lock className="w-3.5 h-3.5" />
              <span>Sign In for Live Admin Data</span>
            </button>
          )}
          <button
            onClick={loadData}
            className="px-3 py-2 rounded-xl bg-white/5 hover:bg-white/10 border border-white/10 text-xs text-neutral-200 flex items-center gap-2"
          >
            <RefreshCw className={`w-3.5 h-3.5 ${loading ? 'animate-spin' : ''}`} />
            <span>Refresh</span>
          </button>
        </div>
      </div>

      {/* Public Credential Verifier */}
      <div className="bg-[#111111] border border-white/10 rounded-2xl p-5">
        <div className="flex flex-col md:flex-row md:items-center justify-between gap-4">
          <div>
            <h2 className="text-sm font-semibold text-white flex items-center gap-2">
              <Award className="w-4 h-4 text-amber-400" />
              <span>Public Credential Verification (Privacy-Preserving)</span>
            </h2>
            <p className="text-xs text-neutral-400 mt-0.5">
              Verify any SkillLoop certificate ID without exposing private trainee PII.
            </p>
          </div>
          <div className="flex items-center gap-2 w-full md:w-auto">
            <input
              type="text"
              value={certNumber}
              onChange={(e) => setCertNumber(e.target.value)}
              placeholder="e.g. CERT-2026-CRS-DA-01-001"
              className="flex-1 md:w-72 bg-[#0A0A0A] border border-white/10 rounded-xl px-3 py-2 text-xs text-white font-mono focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-sky-400/70 focus-visible:border-sky-500/50"
            />
            <button
              onClick={() => handleVerifyCert(certNumber)}
              disabled={verifyingCert}
              className="px-4 py-2 rounded-xl bg-emerald-500 hover:bg-emerald-400 text-black text-xs font-semibold flex items-center gap-1.5"
            >
              <Search className="w-3.5 h-3.5" />
              <span>Verify</span>
            </button>
          </div>
        </div>

        {certResult && (
          <div
            className={`mt-4 p-4 rounded-xl border flex flex-wrap items-center justify-between gap-4 text-xs ${
              certResult.valid
                ? 'bg-emerald-500/10 border-emerald-500/30'
                : 'bg-rose-500/10 border-rose-500/30'
            }`}
          >
            <div className="flex items-center gap-3">
              {certResult.valid ? (
                <CheckCircle2 className="w-5 h-5 text-emerald-400" />
              ) : (
                <AlertTriangle className="w-5 h-5 text-rose-400" />
              )}
              <div>
                <div className="font-semibold text-white">
                  {certResult.courseTitle ? `${certResult.courseTitle} (${certResult.certificateNumber})` : certResult.certificateNumber}
                </div>
                {certResult.status !== 'NOT_FOUND' ? (
                  <div className="text-neutral-300">
                    {certResult.recipientName ? (
                      <>
                        Holder: <span className="font-mono">{certResult.recipientName}</span> ·{' '}
                      </>
                    ) : null}
                    Authority: <span className="font-mono text-emerald-300">{certResult.verifyingAuthority || '—'}</span> · Status:{' '}
                    <span className="font-mono">{certResult.status}</span>
                  </div>
                ) : (
                  <div className="text-rose-300">{certResult.message || 'No matching credential found.'}</div>
                )}
              </div>
            </div>
            <span
              className={`px-2.5 py-1 rounded-lg font-mono ${
                certResult.valid ? 'bg-emerald-500/20 text-emerald-300' : 'bg-rose-500/20 text-rose-300'
              }`}
            >
              {certResult.valid ? 'VALID CREDENTIAL' : certResult.status === 'REVOKED' ? 'REVOKED' : 'NOT FOUND'}
            </span>
          </div>
        )}
        {certError && (
          <div className="mt-3 p-3 rounded-xl bg-red-500/10 border border-red-500/30 text-red-400 text-xs">
            {certError}
          </div>
        )}
      </div>

      {actionError && (
        <div role="alert" className="p-3 rounded-xl bg-red-500/10 border border-red-500/30 text-red-300 text-xs">
          {actionError}
        </div>
      )}

      {/* Skill Claim Verification Requests Queue (Employer & Institute) */}
      {(isEmployerOrManager || isAdminOrStaff) && (
        <div className="bg-[#111111] border border-purple-500/25 rounded-2xl p-5 space-y-4">
          <h2 className="text-sm font-semibold text-white flex items-center gap-2">
            <ShieldCheck className="w-4 h-4 text-purple-400" />
            <span>Skill Claim Verification Requests ({claimVerifications.length})</span>
          </h2>
          {claimVerifications.length === 0 ? (
            <p className="text-xs text-neutral-500">No skill claim verification requests in your scope.</p>
          ) : (
            <div className="space-y-2.5 max-h-80 overflow-y-auto pr-1">
              {claimVerifications.map((req) => (
                <div key={req.id} className="p-3.5 rounded-xl bg-[#0A0A0A] border border-white/10 flex flex-wrap items-center justify-between gap-3 text-xs">
                  <div>
                    <div className="font-semibold text-white">
                      {req.employeeName} · {req.subjectType} #{req.subjectId} ({req.issuerName})
                    </div>
                    <div className="text-neutral-400 mt-0.5">
                      Status: <span className="font-mono text-purple-300">{req.status}</span> · Provenance: <span className="font-mono">{req.contactProvenance}</span>
                    </div>
                  </div>
                  {(req.status === 'PENDING' || req.status === 'APPEALED') && (
                    <div className="flex flex-wrap gap-2">
                      <button
                        type="button"
                        onClick={() => handleReviewClaimVerification(req.id, 'EMPLOYER_CONFIRMED')}
                        className="px-2.5 py-1 rounded-lg bg-emerald-500/20 hover:bg-emerald-500/30 text-emerald-300 font-medium"
                      >
                        Confirm Claim
                      </button>
                      {req.contactProvenance !== 'CLAIMANT_SUPPLIED' && (
                        <button
                          type="button"
                          onClick={() => handleReviewClaimVerification(req.id, 'INDEPENDENTLY_CORROBORATED')}
                          className="px-2.5 py-1 rounded-lg bg-sky-500/20 hover:bg-sky-500/30 text-sky-300 font-medium"
                        >
                          Corroborate
                        </button>
                      )}
                      <button
                        type="button"
                        onClick={() => handleReviewClaimVerification(req.id, 'REJECTED')}
                        className="px-2.5 py-1 rounded-lg bg-rose-500/20 hover:bg-rose-500/30 text-rose-300 font-medium"
                      >
                        Reject
                      </button>
                    </div>
                  )}
                </div>
              ))}
            </div>
          )}
        </div>
      )}

      {isEmployerOrManager && (
        <div className="bg-[#111111] border border-emerald-500/25 rounded-2xl p-5 space-y-4">
          <h2 className="text-sm font-semibold text-white flex items-center gap-2">
            <ShieldCheck className="w-4 h-4 text-emerald-400" />
            <span>Assigned Training Evidence Queue ({assignedTrainings.length})</span>
          </h2>
          {assignedTrainings.length === 0 ? (
            <p className="text-xs text-neutral-500">No training evidence currently awaiting review.</p>
          ) : (
            <div className="space-y-2.5">
              {assignedTrainings.map((t) => (
                <div key={t.id} className="p-3.5 rounded-xl bg-[#0A0A0A] border border-white/10 flex flex-wrap items-center justify-between gap-3 text-xs">
                  <div>
                    <div className="font-semibold text-white">
                      {t.employeeName} — {t.targetSkillName} <span className="text-sky-300">({t.projectName} · {t.projectRoleTitle})</span>
                    </div>
                    <div className="text-neutral-400 mt-0.5">
                      Status: <span className="font-mono text-neutral-200">{t.status}</span>
                      {t.submittedEvidenceTitle ? ` · Evidence: ${t.submittedEvidenceTitle}` : ''}
                    </div>
                  </div>
                  {t.status === 'EVIDENCE_SUBMITTED' && (
                    <div className="flex gap-2">
                      <button type="button" onClick={() => handleReviewTraining(t.id, true)} className="px-3 py-1.5 rounded-lg bg-emerald-500 hover:bg-emerald-400 text-black font-semibold">
                        Approve
                      </button>
                      <button type="button" onClick={() => handleReviewTraining(t.id, false)} className="px-3 py-1.5 rounded-lg bg-rose-500/20 hover:bg-rose-500/30 text-rose-300 font-medium">
                        Request Revision
                      </button>
                    </div>
                  )}
                </div>
              ))}
            </div>
          )}
        </div>
      )}

      {/* Employment Outcomes & Verification Evidence */}
      {!isEmployerOrManager && (<>
      <div className="grid grid-cols-1 lg:grid-cols-1 lg:grid-cols-2 gap-6">
        {/* Employment Outcomes */}
        <div className="bg-[#111111] border border-white/10 rounded-2xl p-5 space-y-4">
          <h2 className="text-sm font-semibold text-white flex items-center gap-2">
            <Briefcase className="w-4 h-4 text-sky-400" />
            <span>Recorded Employment Outcomes ({outcomes.length})</span>
          </h2>
          <div className="space-y-3 max-h-96 overflow-y-auto pr-1">
            {outcomes.length === 0 ? (
              <p className="text-xs text-neutral-500">
                Sign in as Admin or Institute Staff to view trainee employment outcome records.
              </p>
            ) : (
              outcomes.map((o, idx) => (
                <div
                  key={o.id ?? idx}
                  className="p-3.5 rounded-xl bg-[#0A0A0A] border border-white/5 space-y-1.5"
                >
                  <div className="flex items-center justify-between gap-2">
                    <span className="text-sm font-semibold text-white">
                      {o.role || o.status}
                    </span>
                    <span className="text-[11px] font-mono px-2 py-0.5 rounded bg-sky-500/15 text-sky-300 border border-sky-500/30">
                      {o.status}
                    </span>
                  </div>
                  <div className="text-xs text-neutral-400">
                    {o.organization ? `${o.organization} · ` : ''}
                    Salary Band: <span className="text-neutral-200 font-mono">{o.salaryBand}</span> · Relevance:{' '}
                    <span className="text-emerald-400">
                      {o.jobRelevance || 'HIGH'}
                    </span>
                  </div>
                </div>
              ))
            )}
          </div>
        </div>

        {/* Verification Engine */}
        <div className="bg-[#111111] border border-white/10 rounded-2xl p-5 space-y-4">
          <h2 className="text-sm font-semibold text-white flex items-center gap-2">
            <ShieldCheck className="w-4 h-4 text-emerald-400" />
            <span>Outcome Verification & Data Quality ({verifications.length})</span>
          </h2>
          <div className="space-y-3 max-h-96 overflow-y-auto pr-1">
            {verifications.length === 0 ? (
              <p className="text-xs text-neutral-500">
                Sign in as Admin or Institute Staff to inspect source verification evidence.
              </p>
            ) : (
              verifications.map((v, idx) => (
                <div
                  key={v.id ?? idx}
                  className="p-3.5 rounded-xl bg-[#0A0A0A] border border-white/5 space-y-2"
                >
                  <div className="flex items-center justify-between gap-2">
                    <span className="text-xs font-mono text-sky-300">{v.evidenceType || 'EVIDENCE'}</span>
                    <span
                      className={`text-[11px] font-mono px-2 py-0.5 rounded ${
                        v.conflict || v.status === 'CONFLICT_DETECTED'
                          ? 'bg-red-500/15 text-red-300'
                          : v.status === 'VERIFIED'
                          ? 'bg-emerald-500/15 text-emerald-300'
                          : 'bg-amber-500/15 text-amber-300'
                      }`}
                    >
                      {v.conflict || v.status === 'CONFLICT_DETECTED'
                        ? 'CONFLICT FLAGGED'
                        : v.status === 'VERIFIED'
                        ? 'VERIFIED'
                        : (v.status || 'PENDING_REVIEW').replaceAll('_', ' ')}
                    </span>
                  </div>
                  <div className="text-xs text-neutral-400">
                    Confidence: <span className="text-white font-mono">{v.dataQualityLabel} ({Math.round((v.confidenceScore || 0) * 100)}%)</span>
                    {v.employerContact ? ` · Contact: ${v.employerContact}` : ''}
                  </div>
                  {currentUser && (currentUser.role === 'ADMIN' || currentUser.role === 'INSTITUTE_STAFF') && v.id && (
                    <div className="flex gap-2 pt-1">
                      {v.status !== 'VERIFIED' && (
                        <button
                          onClick={() => handleReviewVerification(v.id, 'VERIFIED')}
                          className="px-2.5 py-1 rounded-lg bg-emerald-500/15 hover:bg-emerald-500/25 text-emerald-300 text-[11px] font-medium"
                        >
                          Approve & Verify
                        </button>
                      )}
                      {!v.conflict && v.status !== 'CONFLICT_DETECTED' && (
                        <button
                          onClick={() => handleReviewVerification(v.id, 'FLAGGED_CONFLICT')}
                          className="px-2.5 py-1 rounded-lg bg-amber-500/15 hover:bg-amber-500/25 text-amber-300 text-[11px] font-medium"
                        >
                          Flag Conflict
                        </button>
                      )}
                    </div>
                  )}
                </div>
              ))
            )}
          </div>
        </div>
      </div>

      {/* Longitudinal Follow-Ups Table */}
      <div className="bg-[#111111] border border-white/10 rounded-2xl p-5 space-y-4">
        <h2 className="text-sm font-semibold text-white flex items-center gap-2">
          <Clock className="w-4 h-4 text-purple-400" />
          <span>Longitudinal Follow-Up Schedule (3, 6 & 12 Month Checkpoints)</span>
        </h2>
        <div className="overflow-x-auto">
          <table className="w-full text-left text-xs">
            <thead>
              <tr className="border-b border-white/10 text-neutral-400 font-mono uppercase">
                <th className="py-2.5 px-3">Milestone</th>
                <th className="py-2.5 px-3">Channel</th>
                <th className="py-2.5 px-3">Response Status</th>
                <th className="py-2.5 px-3">Reported Outcome</th>
                <th className="py-2.5 px-3">Role / Organization</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-white/5">
              {followUps.map((f, idx) => (
                <tr key={f.id ?? idx} className="hover:bg-white/[0.02]">
                  <td className="py-2.5 px-3 font-mono text-white">{f.milestone} Months</td>
                  <td className="py-2.5 px-3 text-neutral-300">{f.channel}</td>
                  <td className="py-2.5 px-3">
                    <span
                      className={`px-2 py-0.5 rounded font-mono text-[11px] ${
                        f.responseStatus === 'RESPONDED'
                          ? 'bg-emerald-500/15 text-emerald-300'
                          : f.responseStatus === 'NO_RESPONSE'
                          ? 'bg-amber-500/15 text-amber-300'
                          : 'bg-white/10 text-neutral-300'
                      }`}
                    >
                      {f.responseStatus}
                    </span>
                  </td>
                  <td className="py-2.5 px-3 text-neutral-200 font-mono">{f.reportedStatus}</td>
                  <td className="py-2.5 px-3 text-neutral-400">
                    {f.currentRole ? `${f.currentRole}${f.organization ? ` @ ${f.organization}` : ''}` : '—'}
                  </td>
                </tr>
              ))}
              {followUps.length === 0 && (
                <tr>
                  <td colSpan={5} className="py-6 text-center text-neutral-500">
                    <AlertTriangle className="w-4 h-4 inline mr-1.5" />
                    Sign in as Admin or Staff to view longitudinal follow-up records.
                  </td>
                </tr>
              )}
            </tbody>
          </table>
        </div>
      </div>
      </>)}
    </div>
  );
};
