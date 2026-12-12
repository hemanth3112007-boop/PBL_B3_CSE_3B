import React, { useEffect, useState } from 'react';
import {
  Briefcase,
  CheckCircle2,
  ClipboardCheck,
  GraduationCap,
  Plus,
  Users,
  AlertCircle,
  History,
} from 'lucide-react';
import { StaffingService } from '../services/modules';
import {
  AssignedTrainingView,
  AssignmentView,
  AuditEventView,
  ProjectView,
  StaffingComparisonView,
} from '../types/api';

interface EmployerPortalPageProps {
  onShowToast?: (msg: string) => void;
}

export const EmployerPortalPage: React.FC<EmployerPortalPageProps> = ({ onShowToast }) => {
  const [projects, setProjects] = useState<ProjectView[]>([]);
  const [trainings, setTrainings] = useState<AssignedTrainingView[]>([]);
  const [assignments, setAssignments] = useState<AssignmentView[]>([]);
  const [auditEvents, setAuditEvents] = useState<AuditEventView[]>([]);
  const [comparison, setComparison] = useState<StaffingComparisonView | null>(null);
  const [error, setError] = useState<string | null>(null);

  const [projName, setProjName] = useState('');
  const [projDesc, setProjDesc] = useState('');
  const [projTeamSize, setProjTeamSize] = useState(3);
  const [roleProjectId, setRoleProjectId] = useState<number | null>(null);
  const [roleTitle, setRoleTitle] = useState('');
  const [roleSkills, setRoleSkills] = useState('Java, SQL, Docker');
  const [roleMinAvail, setRoleMinAvail] = useState(50);

  const DEFAULT_RATIONALE = 'Verified required skills and availability match project timeline.';
  const [rationaleByEmployee, setRationaleByEmployee] = useState<Record<number, string>>({});
  const [decisionByEmployee, setDecisionByEmployee] = useState<Record<number, 'ASSIGNED' | 'PROPOSED' | 'REJECTED' | 'COMPLETED'>>({});

  const loadAll = async () => {
    setError(null);
    try {
      const [p, t, a, aud] = await Promise.all([
        StaffingService.listProjects(),
        StaffingService.getAllTrainings(),
        StaffingService.listAssignments(),
        StaffingService.getAuditEvents(),
      ]);
      setProjects(p || []);
      setTrainings(t || []);
      setAssignments(a || []);
      setAuditEvents(aud || []);
    } catch (e: any) {
      setError(e?.message || 'Failed to load employer staffing data');
    }
  };

  useEffect(() => {
    loadAll();
  }, []);

  const handleCreateProject = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!projName.trim()) return;
    try {
      await StaffingService.createProject({
        name: projName.trim(),
        description: projDesc.trim(),
        teamSizeNeeded: Math.max(1, Number(projTeamSize) || 1),
      });
      setProjName('');
      setProjDesc('');
      setProjTeamSize(3);
      onShowToast?.('Project created');
      loadAll();
    } catch (err: any) {
      onShowToast?.(err?.message || 'Failed to create project');
    }
  };

  const handleAddRole = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!roleProjectId || !roleTitle.trim()) return;
    try {
      const skills = roleSkills.split(',').map((s) => s.trim()).filter(Boolean);
      await StaffingService.addProjectRole(roleProjectId, {
        title: roleTitle.trim(),
        requiredSkills: skills,
        minAvailabilityPercent: Math.max(0, Math.min(100, Number(roleMinAvail) || 50)),
      });
      setRoleProjectId(null);
      setRoleTitle('');
      onShowToast?.('Project role added');
      loadAll();
    } catch (err: any) {
      onShowToast?.(err?.message || 'Failed to add role');
    }
  };

  const handleCompare = async (roleId: number) => {
    try {
      const res = await StaffingService.compareCandidates(roleId);
      setComparison(res);
      onShowToast?.(`Compared ${res.candidates.length} candidates using employer-visible claims`);
    } catch (err: any) {
      onShowToast?.(err?.message || 'Comparison failed');
    }
  };

  const handleAssignTraining = async (employeeId: number, projectRoleId: number, skillName: string) => {
    try {
      await StaffingService.assignTraining({
        employeeId,
        projectRoleId,
        targetSkillName: skillName,
        rationale: `Bridge missing requirement (${skillName}) before project assignment`,
      });
      onShowToast?.(`Assigned training for ${skillName}`);
      await loadAll();
      if (comparison?.projectRoleId) {
        StaffingService.compareCandidates(comparison.projectRoleId).then(setComparison).catch(() => {});
      }
    } catch (err: any) {
      onShowToast?.(err?.message || 'Failed to assign training');
    }
  };

  const handleReviewTraining = async (trainingId: number, approved: boolean) => {
    try {
      await StaffingService.reviewTrainingEvidence(trainingId, {
        approved,
        notes: approved ? 'Evidence verified by manager' : 'Please provide clearer completion proof',
      });
      onShowToast?.(approved ? 'Training approved — candidate eligibility updated' : 'Revision requested');
      await loadAll();
      if (comparison?.projectRoleId) {
        StaffingService.compareCandidates(comparison.projectRoleId).then(setComparison).catch(() => {});
      }
    } catch (err: any) {
      onShowToast?.(err?.message || 'Review failed');
    }
  };

  const handleConfirmAssignment = async (projectRoleId: number, employeeId: number) => {
    const rationale = (rationaleByEmployee[employeeId] ?? DEFAULT_RATIONALE).trim();
    if (!rationale) {
      onShowToast?.('Please provide a rationale for this staffing decision');
      return;
    }
    const decision = decisionByEmployee[employeeId] ?? 'ASSIGNED';
    try {
      await StaffingService.decideAssignment({
        projectRoleId,
        employeeId,
        decision,
        rationale,
      });
      onShowToast?.(`Decision (${decision}) logged to audit trail`);
      loadAll();
    } catch (err: any) {
      onShowToast?.(err?.message || 'Assignment failed');
    }
  };

  return (
    <div className="space-y-6">
      <div className="rounded-2xl border border-white/10 bg-slate-900/60 p-6">
        <h1 className="text-xl font-bold text-white">Employer Staffing & Projects Portal</h1>
        <p className="mt-1 text-sm text-slate-400">
          Compare candidates strictly on <span className="text-emerald-300 font-medium">employer-visible</span> claims and evidence. Private career explorations are never visible here.
        </p>
      </div>

      {error && (
        <div className="flex items-center gap-2 rounded-xl border border-rose-500/30 bg-rose-500/10 p-4 text-sm text-rose-300">
          <AlertCircle className="h-4 w-4 shrink-0" />
          <span>{error}</span>
        </div>
      )}

      {/* Create Project */}
      <form onSubmit={handleCreateProject} className="rounded-2xl border border-white/10 bg-slate-900/60 p-5 space-y-3">
        <div className="flex items-center gap-2 text-sm font-semibold text-white">
          <Briefcase className="h-4 w-4 text-sky-400" />
          Create New Project
        </div>
        <div className="grid grid-cols-1 gap-3 md:grid-cols-4">
          <input
            value={projName}
            onChange={(e) => setProjName(e.target.value)}
            placeholder="Project Name (e.g. Cloud Ledger Modernization)"
            className="rounded-lg border border-white/10 bg-slate-950 px-3 py-2 text-sm text-white"
            required
          />
          <input
            value={projDesc}
            onChange={(e) => setProjDesc(e.target.value)}
            placeholder="Short description..."
            className="rounded-lg border border-white/10 bg-slate-950 px-3 py-2 text-sm text-white"
          />
          <input
            type="number"
            min={1}
            max={100}
            value={projTeamSize}
            onChange={(e) => setProjTeamSize(Number(e.target.value))}
            placeholder="Team size"
            className="rounded-lg border border-white/10 bg-slate-950 px-3 py-2 text-sm text-white"
          />
          <button type="submit" className="rounded-lg bg-sky-500 px-4 py-2 text-sm font-semibold text-slate-950 hover:bg-sky-400">
            Create Project
          </button>
        </div>
      </form>

      {/* Projects & Roles */}
      <div className="rounded-2xl border border-white/10 bg-slate-900/60 p-5 space-y-4">
        <h2 className="text-base font-semibold text-white">Projects & Role Requirements ({projects.length})</h2>
        {projects.map((p) => (
          <div key={p.id} className="rounded-xl border border-white/10 bg-slate-950/60 p-4 space-y-3">
            <div className="flex items-center justify-between">
              <div>
                <div className="font-semibold text-white">{p.name}</div>
                {p.description && <div className="text-xs text-slate-400">{p.description}</div>}
              </div>
              <button
                onClick={() => setRoleProjectId(p.id)}
                className="inline-flex items-center gap-1 rounded-lg bg-white/10 px-3 py-1.5 text-xs text-white hover:bg-white/20"
              >
                <Plus className="h-3.5 w-3.5" /> Add Role
              </button>
            </div>

            {roleProjectId === p.id && (
              <form onSubmit={handleAddRole} className="grid grid-cols-1 gap-2 rounded-lg border border-sky-500/30 bg-slate-900 p-3 md:grid-cols-4">
                <input
                  value={roleTitle}
                  onChange={(e) => setRoleTitle(e.target.value)}
                  placeholder="Role Title (e.g. Backend Engineer)"
                  className="rounded border border-white/10 bg-slate-950 px-2.5 py-1.5 text-xs text-white"
                  required
                />
                <input
                  value={roleSkills}
                  onChange={(e) => setRoleSkills(e.target.value)}
                  placeholder="Required skills (comma-separated)"
                  className="rounded border border-white/10 bg-slate-950 px-2.5 py-1.5 text-xs text-white"
                />
                <input
                  type="number"
                  min={0}
                  max={100}
                  value={roleMinAvail}
                  onChange={(e) => setRoleMinAvail(Number(e.target.value))}
                  placeholder="Min availability %"
                  className="rounded border border-white/10 bg-slate-950 px-2.5 py-1.5 text-xs text-white"
                />
                <div className="flex gap-2">
                  <button type="submit" className="rounded bg-sky-500 px-3 py-1.5 text-xs font-semibold text-slate-950">Save Role</button>
                  <button type="button" onClick={() => setRoleProjectId(null)} className="rounded bg-white/10 px-3 py-1.5 text-xs text-slate-300">Cancel</button>
                </div>
              </form>
            )}

            <div className="space-y-2">
              {p.roles.map((r) => (
                <div key={r.id} className="flex flex-wrap items-center justify-between gap-2 rounded-lg border border-white/5 bg-slate-900/70 p-3">
                  <div>
                    <div className="text-sm font-medium text-white">{r.title}</div>
                    <div className="text-xs text-slate-400">Required: {r.requiredSkills.join(', ') || 'None'}</div>
                  </div>
                  <button
                    onClick={() => handleCompare(r.id)}
                    className="inline-flex items-center gap-1.5 rounded-lg bg-emerald-500/20 px-3 py-1.5 text-xs font-medium text-emerald-300 hover:bg-emerald-500/30"
                  >
                    <Users className="h-3.5 w-3.5" /> Compare Candidates
                  </button>
                </div>
              ))}
            </div>
          </div>
        ))}
      </div>

      {/* Decomposed Candidate Comparison */}
      {comparison && (
        <div className="rounded-2xl border border-emerald-500/30 bg-slate-900/80 p-5 space-y-4">
          <div className="flex items-center justify-between">
            <div>
              <h2 className="text-base font-semibold text-white">Staffing Comparison: {comparison.projectRoleTitle}</h2>
              <p className="text-xs text-slate-400">Last run: {new Date(comparison.lastRunAt).toLocaleString()}</p>
            </div>
          </div>

          <div className="space-y-3">
            {comparison.candidates.map((c) => (
              <div key={c.employeeId} className="rounded-xl border border-white/10 bg-slate-950/70 p-4 space-y-2">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <div>
                    <span className="font-semibold text-white">{c.employeeName}</span>
                    <span className="ml-2 text-xs text-slate-400">{c.currentRole || 'Employee'} · {c.availabilityPercent}% available</span>
                  </div>
                  <div className="text-right">
                    <span className="rounded bg-sky-500/20 px-2.5 py-1 text-xs font-semibold text-sky-300">
                      {c.readinessPercentage}% Readiness
                    </span>
                  </div>
                </div>
                <div className="text-[11px] font-mono text-slate-400">Formula: {c.readinessFormula}</div>
                <div className="grid grid-cols-1 gap-2 text-xs md:grid-cols-3">
                  <div>
                    <div className="font-medium text-emerald-300">Matched ({c.matchedRequirements.length})</div>
                    {c.matchedRequirements.map((m) => (
                      <div key={m.skillName} className="text-slate-300">• {m.skillName} ({m.verificationStatus})</div>
                    ))}
                  </div>
                  <div>
                    <div className="font-medium text-rose-300">Missing ({c.missingRequirements.length})</div>
                    {c.missingRequirements.map((m) => (
                      <div key={m} className="flex items-center gap-2 text-slate-300">
                        <span>• {m}</span>
                        <button
                          onClick={() => handleAssignTraining(c.employeeId, comparison.projectRoleId, m)}
                          className="text-[11px] text-amber-300 underline hover:text-amber-200"
                        >
                          Assign Training
                        </button>
                      </div>
                    ))}
                  </div>
                  <div>
                    <div className="font-medium text-amber-300">Uncertain ({c.uncertainRequirements.length})</div>
                    {c.uncertainRequirements.map((u) => (
                      <div key={u.skillName} className="text-slate-300">• {u.skillName} ({u.verificationStatus})</div>
                    ))}
                  </div>
                </div>
                <div className="pt-2 flex flex-wrap items-center gap-2">
                  <select
                    value={decisionByEmployee[c.employeeId] ?? 'ASSIGNED'}
                    onChange={(e) =>
                      setDecisionByEmployee((prev) => ({ ...prev, [c.employeeId]: e.target.value as any }))
                    }
                    className="rounded border border-white/10 bg-slate-900 px-2 py-1 text-xs text-white"
                  >
                    <option value="ASSIGNED">ASSIGNED</option>
                    <option value="PROPOSED">PROPOSED</option>
                    <option value="REJECTED">REJECTED</option>
                    <option value="COMPLETED">COMPLETED</option>
                  </select>
                  <input
                    value={rationaleByEmployee[c.employeeId] ?? DEFAULT_RATIONALE}
                    onChange={(e) =>
                      setRationaleByEmployee((prev) => ({ ...prev, [c.employeeId]: e.target.value }))
                    }
                    className="flex-1 min-w-[200px] rounded border border-white/10 bg-slate-900 px-2.5 py-1 text-xs text-white"
                  />
                  <button
                    onClick={() => handleConfirmAssignment(comparison.projectRoleId, c.employeeId)}
                    className="inline-flex items-center gap-1 rounded-lg bg-emerald-500 px-3 py-1.5 text-xs font-semibold text-slate-950"
                  >
                    <ClipboardCheck className="h-3.5 w-3.5" /> Record Decision
                  </button>
                </div>
              </div>
            ))}
          </div>
        </div>
      )}

      {/* Assigned Trainings Review Queue */}
      <div className="rounded-2xl border border-white/10 bg-slate-900/60 p-5 space-y-3">
        <div className="flex items-center gap-2 text-base font-semibold text-white">
          <GraduationCap className="h-5 w-5 text-amber-400" />
          Assigned Training & Submitted Evidence ({trainings.length})
        </div>
        {trainings.map((t) => (
          <div key={t.id} className="rounded-xl border border-white/10 bg-slate-950/60 p-3 text-xs flex flex-wrap items-center justify-between gap-2">
            <div>
              <div className="font-semibold text-white">{t.employeeName} — {t.targetSkillName} ({t.projectRoleTitle})</div>
              <div className="text-slate-400">Status: {t.status} {t.submittedEvidenceTitle ? `· Evidence: ${t.submittedEvidenceTitle}` : ''}</div>
            </div>
            {t.status === 'EVIDENCE_SUBMITTED' && (
              <div className="flex gap-2">
                <button onClick={() => handleReviewTraining(t.id, true)} className="rounded bg-emerald-500 px-2.5 py-1 font-semibold text-slate-950">
                  Approve
                </button>
                <button onClick={() => handleReviewTraining(t.id, false)} className="rounded bg-rose-500/20 px-2.5 py-1 text-rose-300">
                  Needs Revision
                </button>
              </div>
            )}
          </div>
        ))}
      </div>

      {/* Confirmed Assignments & Audit Trail */}
      <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
        <div className="rounded-2xl border border-white/10 bg-slate-900/60 p-5 space-y-2">
          <div className="flex items-center gap-2 text-sm font-semibold text-white">
            <CheckCircle2 className="h-4 w-4 text-emerald-400" />
            Confirmed Assignments ({assignments.length})
          </div>
          {assignments.map((a) => (
            <div key={a.id} className="rounded-lg border border-white/5 bg-slate-950/60 p-2.5 text-xs">
              <div className="font-medium text-white">{a.employeeName} → {a.projectRoleTitle} ({a.decision})</div>
              <div className="text-slate-400">By {a.decidedByUsername}: {a.rationale}</div>
            </div>
          ))}
        </div>

        <div className="rounded-2xl border border-white/10 bg-slate-900/60 p-5 space-y-2">
          <div className="flex items-center gap-2 text-sm font-semibold text-white">
            <History className="h-4 w-4 text-sky-400" />
            Recent Audit Events ({auditEvents.length})
          </div>
          <div className="max-h-56 overflow-y-auto space-y-1.5">
            {auditEvents.slice(0, 15).map((ev) => (
              <div key={ev.id} className="rounded-lg border border-white/5 bg-slate-950/60 p-2 text-[11px]">
                <span className="font-semibold text-sky-300">{ev.action}</span> · {ev.actorUsername} ({ev.actorRole}) — {ev.details}
              </div>
            ))}
          </div>
        </div>
      </div>
    </div>
  );
};
