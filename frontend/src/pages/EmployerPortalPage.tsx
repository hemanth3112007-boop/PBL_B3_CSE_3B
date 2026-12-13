import React, { useEffect, useMemo, useState } from 'react';
import {
  Briefcase, CheckCircle2, ClipboardCheck, GraduationCap, Plus, Users,
  AlertCircle, History, Gauge, Lock, Unlock, Clock, RefreshCw, Upload, Bell,
} from 'lucide-react';
import { BenchService, StaffingService } from '../services/modules';
import {
  AlertDispatchResultView, AssignedTrainingView, AssignmentView, AuditEventView,
  BenchOverviewView, BenchStatus, CapacitySyncResultView, ProjectView, StaffingComparisonView,
} from '../types/api';

interface EmployerPortalPageProps {
  onShowToast?: (msg: string) => void;
}

const FRICTION_LABELS: Record<string, { label: string; badge: string }> = {
  ACTIVE_UPSKILLING: { label: 'Productive Bench (Active Upskilling)', badge: 'bg-sky-500/15 text-sky-300 border-sky-500/30' },
  BLOCKED_BY_SOFT_HOLD: { label: 'Blocked by Manager Soft-Hold', badge: 'bg-amber-500/15 text-amber-300 border-amber-500/30' },
  ROLLING_OFF_UNMATCHED: { label: 'Rolling Off <=30d (Needs Next Role)', badge: 'bg-purple-500/15 text-purple-300 border-purple-500/30' },
  IDLE_NEEDS_ASSIGNMENT: { label: 'Unassigned / Ready for Staffing', badge: 'bg-emerald-500/15 text-emerald-300 border-emerald-500/30' },
  FULLY_ALLOCATED: { label: 'Fully Allocated (>30d Horizon)', badge: 'bg-white/10 text-slate-300 border-white/15' },
};

export const EmployerPortalPage: React.FC<EmployerPortalPageProps> = ({ onShowToast }) => {
  const [activeTab, setActiveTab] = useState<'bench' | 'staffing' | 'integrations'>('bench');
  const [syncSource, setSyncSource] = useState<string>('RUNN_CSV');
  const [csvContent, setCsvContent] = useState<string>('');
  const [syncResult, setSyncResult] = useState<CapacitySyncResultView | null>(null);
  const [alertChannel, setAlertChannel] = useState<'SLACK' | 'TEAMS' | 'WEBHOOK'>('SLACK');
  const [alertWebhookUrl, setAlertWebhookUrl] = useState<string>('');
  const [alertDryRun, setAlertDryRun] = useState<boolean>(true);
  const [alertWindowHours, setAlertWindowHours] = useState<number>(48);
  const [alertHorizonDays, setAlertHorizonDays] = useState<number>(30);
  const [alertResult, setAlertResult] = useState<AlertDispatchResultView | null>(null);
  const [projects, setProjects] = useState<ProjectView[]>([]);
  const [trainings, setTrainings] = useState<AssignedTrainingView[]>([]);
  const [assignments, setAssignments] = useState<AssignmentView[]>([]);
  const [auditEvents, setAuditEvents] = useState<AuditEventView[]>([]);
  const [benchOverview, setBenchOverview] = useState<BenchOverviewView | null>(null);
  const [comparison, setComparison] = useState<StaffingComparisonView | null>(null);
  const [error, setError] = useState<string | null>(null);

  const [benchFilter, setBenchFilter] = useState<'ALL' | BenchStatus>('ALL');
  const [softLockEmpId, setSoftLockEmpId] = useState<number | null>(null);
  const [softLockRoleId, setSoftLockRoleId] = useState<string>('');
  const [softLockPct, setSoftLockPct] = useState<number>(50);
  const [softLockDays, setSoftLockDays] = useState<number>(14);
  const [softLockReason, setSoftLockReason] = useState<string>('Pending client SOW confirmation');

  const [rollOffSlot, setRollOffSlot] = useState<{ assignmentId: number; employeeName: string; projectName: string; roleTitle: string } | null>(null);
  const [rollOffSkills, setRollOffSkills] = useState<string>('');
  const [rollOffSummary, setRollOffSummary] = useState<string>('');
  const [rollOffUrl, setRollOffUrl] = useState<string>('');

  const [projName, setProjName] = useState('');
  const [projDesc, setProjDesc] = useState('');
  const [projStartDate, setProjStartDate] = useState('');
  const [projEndDate, setProjEndDate] = useState('');
  const [projTeamSize, setProjTeamSize] = useState(3);
  const [roleProjectId, setRoleProjectId] = useState<number | null>(null);
  const [roleTitle, setRoleTitle] = useState('');
  const [roleSkills, setRoleSkills] = useState('Java, SQL, Docker');
  const [roleMinAvail, setRoleMinAvail] = useState(50);

  const DEFAULT_RATIONALE = 'Verified required skills and availability match project timeline.';
  const [rationaleByEmployee, setRationaleByEmployee] = useState<Record<number, string>>({});
  const [decisionByEmployee, setDecisionByEmployee] = useState<Record<number, 'ASSIGNED' | 'PROPOSED' | 'REJECTED' | 'COMPLETED'>>({});
  const [allocPctByEmployee, setAllocPctByEmployee] = useState<Record<number, number>>({});

  const allRoles = useMemo(
    () => projects.flatMap((p) => p.roles.map((r) => ({ id: r.id, label: `${p.name} - ${r.title}` }))),
    [projects]
  );

  const loadAll = async () => {
    setError(null);
    try {
      const [p, t, a, aud, bench] = await Promise.all([
        StaffingService.listProjects(),
        StaffingService.getAllTrainings(),
        StaffingService.listAssignments(),
        StaffingService.getAuditEvents(),
        BenchService.getOverview(),
      ]);
      setProjects(p || []);
      setTrainings(t || []);
      setAssignments(a || []);
      setAuditEvents(aud || []);
      setBenchOverview(bench);
    } catch (e: any) {
      setError(e?.message || 'Failed to load employer staffing data');
    }
  };

  useEffect(() => { loadAll(); }, []);

  const handleCreateProject = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!projName.trim()) return;
    try {
      await StaffingService.createProject({
        name: projName.trim(),
        description: projDesc.trim(),
        startDate: projStartDate || undefined,
        endDate: projEndDate || undefined,
        teamSizeNeeded: Math.max(1, Number(projTeamSize) || 1),
      });
      setProjName(''); setProjDesc(''); setProjStartDate(''); setProjEndDate(''); setProjTeamSize(3);
      onShowToast?.('Project created');
      loadAll();
    } catch (err: any) { onShowToast?.(err?.message || 'Failed to create project'); }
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
      setRoleProjectId(null); setRoleTitle('');
      onShowToast?.('Project role added');
      loadAll();
    } catch (err: any) { onShowToast?.(err?.message || 'Failed to add role'); }
  };

  const handleCompare = async (roleId: number) => {
    try {
      const res = await StaffingService.compareCandidates(roleId);
      setComparison(res);
      onShowToast?.(`Compared ${res.candidates.length} candidates using employer-visible claims`);
    } catch (err: any) { onShowToast?.(err?.message || 'Comparison failed'); }
  };

  const handleAssignTraining = async (employeeId: number, projectRoleId: number, skillName: string) => {
    try {
      await StaffingService.assignTraining({
        employeeId, projectRoleId, targetSkillName: skillName,
        rationale: `Bridge missing requirement (${skillName}) before project assignment`,
      });
      onShowToast?.(`Assigned training for ${skillName}`);
      await loadAll();
      if (comparison?.projectRoleId) StaffingService.compareCandidates(comparison.projectRoleId).then(setComparison).catch(() => {});
    } catch (err: any) { onShowToast?.(err?.message || 'Failed to assign training'); }
  };

  const handleReviewTraining = async (trainingId: number, approved: boolean) => {
    try {
      await StaffingService.reviewTrainingEvidence(trainingId, {
        approved, notes: approved ? 'Evidence verified by manager' : 'Please provide clearer completion proof',
      });
      onShowToast?.(approved ? 'Training approved - candidate eligibility updated' : 'Revision requested');
      await loadAll();
      if (comparison?.projectRoleId) StaffingService.compareCandidates(comparison.projectRoleId).then(setComparison).catch(() => {});
    } catch (err: any) { onShowToast?.(err?.message || 'Review failed'); }
  };

  const handleConfirmAssignment = async (projectRoleId: number, employeeId: number) => {
    const rationale = (rationaleByEmployee[employeeId] ?? DEFAULT_RATIONALE).trim();
    if (!rationale) { onShowToast?.('Please provide a rationale for this staffing decision'); return; }
    const decision = decisionByEmployee[employeeId] ?? 'ASSIGNED';
    const allocationPercent = allocPctByEmployee[employeeId] ?? 100;
    try {
      await StaffingService.decideAssignment({ projectRoleId, employeeId, decision, rationale, allocationPercent });
      onShowToast?.(`Decision (${decision}, ${allocationPercent}%) logged to audit trail`);
      loadAll();
    } catch (err: any) { onShowToast?.(err?.message || 'Assignment failed'); }
  };

  const handleCreateSoftLock = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!softLockEmpId || !softLockRoleId) { onShowToast?.('Select a target project role first'); return; }
    try {
      await BenchService.createSoftLock({
        employeeId: softLockEmpId, projectRoleId: Number(softLockRoleId),
        allocationPercent: Number(softLockPct), durationDays: Number(softLockDays),
        holdReason: softLockReason.trim() || 'Tentative staffing hold',
      });
      setSoftLockEmpId(null);
      onShowToast?.(`Soft-lock placed (${softLockPct}%, auto-expires in ${softLockDays}d)`);
      loadAll();
    } catch (err: any) { onShowToast?.(err?.message || 'Failed to place soft-lock'); }
  };

  const handleConvertSoftLock = async (assignmentId: number) => {
    try {
      await BenchService.convertSoftLock(assignmentId);
      onShowToast?.('Soft-lock converted into confirmed ASSIGNED allocation');
      loadAll();
    } catch (err: any) { onShowToast?.(err?.message || 'Conversion failed'); }
  };

  const handleReleaseAllocation = async (assignmentId: number) => {
    try {
      await BenchService.releaseAllocation(assignmentId, { reason: 'Released by manager via Bench Ledger' });
      onShowToast?.('Allocation released - capacity restored to bench');
      loadAll();
    } catch (err: any) { onShowToast?.(err?.message || 'Release failed'); }
  };

  const handleConfirmRollOffCapture = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!rollOffSlot) return;
    const deliveredSkills = rollOffSkills.split(',').map((s) => s.trim()).filter(Boolean);
    try {
      await BenchService.releaseAllocation(rollOffSlot.assignmentId, {
        reason: 'Completed project roll-off with capability capture',
        deliveredSkills,
        deliverableSummary: rollOffSummary.trim() || undefined,
        artifactUrl: rollOffUrl.trim() || undefined,
      });
      setRollOffSlot(null);
      setRollOffSkills('');
      setRollOffSummary('');
      setRollOffUrl('');
      onShowToast?.(
        deliveredSkills.length > 0
          ? `Rolled off & refreshed ${deliveredSkills.length} skill(s) to PROJECT_DELIVERED (HOT)`
          : 'Allocation rolled off - capacity restored'
      );
      loadAll();
    } catch (err: any) { onShowToast?.(err?.message || 'Roll-off capture failed'); }
  };

  const handleSweepExpired = async () => {
    try {
      const res = await BenchService.sweepExpiredSoftLocks();
      onShowToast?.(`Swept ${res.sweptCount} expired soft-lock(s)`);
      loadAll();
    } catch (err: any) { onShowToast?.(err?.message || 'Sweep failed'); }
  };

  const handleLoadSampleCsv = () => {
    const sampleEmail = benchOverview?.roster?.[0]?.employeeEmail || 'employee@company.com';
    const today = new Date().toISOString().slice(0, 10);
    const in14d = new Date(Date.now() + 14 * 86400000).toISOString().slice(0, 10);
    setCsvContent(
      `employeeEmail,projectName,roleTitle,decision,allocationPercent,startDate,endDate,softLockDays,holdReason\n` +
      `${sampleEmail},Cloud Core Modernization,Backend Engineer,ASSIGNED,60,${today},${in14d},,Synced from Runn planner\n` +
      `${sampleEmail},Pre-Sales FinTech PoC,API Reviewer,PROPOSED,20,${today},${in14d},1,Awaiting client sign-off`
    );
  };

  const handleCsvFileUpload = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    const text = await file.text();
    setCsvContent(text);
    onShowToast?.(`Loaded ${file.name} into sync buffer`);
  };

  const handleRunCsvSync = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!csvContent.trim()) { onShowToast?.('Paste or upload CSV rows first'); return; }
    try {
      const res = await BenchService.syncCsv({ sourceSystem: syncSource, csvContent });
      setSyncResult(res);
      onShowToast?.(`Synced ${res.syncedCount}/${res.processedCount} rows (${res.rejectedCount} rejected)`);
      loadAll();
    } catch (err: any) { onShowToast?.(err?.message || 'Capacity sync failed'); }
  };

  const handleDispatchAlerts = async (e: React.FormEvent) => {
    e.preventDefault();
    try {
      const res = await BenchService.dispatchAlerts({
        channel: alertChannel,
        webhookUrl: alertWebhookUrl.trim() || undefined,
        dryRun: alertDryRun,
        holdExpiryWindowHours: Number(alertWindowHours) || 48,
        rollOffHorizonDays: Number(alertHorizonDays) || 30,
      });
      setAlertResult(res);
      onShowToast?.(
        res.dryRun
          ? `Dry-run generated ${res.totalAlerts} ${res.channel} alert(s)`
          : res.delivered
          ? `Delivered ${res.totalAlerts} alert(s) to ${res.channel}`
          : `Dispatch returned HTTP ${res.httpStatus}`
      );
    } catch (err: any) { onShowToast?.(err?.message || 'Alert dispatch failed'); }
  };

  const filteredRoster = useMemo(() => {
    if (!benchOverview) return [];
    return benchFilter === 'ALL' ? benchOverview.roster : benchOverview.roster.filter((r) => r.benchStatus === benchFilter);
  }, [benchOverview, benchFilter]);

  return (
    <div className="space-y-6">
      <div className="rounded-2xl border border-white/10 bg-slate-900/60 p-6 flex flex-col md:flex-row md:items-center justify-between gap-4">
        <div>
          <h1 className="text-xl font-bold text-white">Employer Staffing, Bench & Capacity Portal</h1>
          <p className="mt-1 text-sm text-slate-400">
            Track live spare capacity, rolling 30-day roll-off horizons, and 14-day expiring soft-locks strictly on{' '}
            <span className="text-emerald-300 font-medium">employer-visible</span> claims.
          </p>
        </div>
        <div className="flex gap-2">
          <button type="button" onClick={() => setActiveTab('bench')}
            className={`inline-flex items-center gap-1.5 rounded-xl px-4 py-2 text-xs font-semibold ${activeTab === 'bench' ? 'bg-sky-500 text-slate-950' : 'border border-white/10 bg-slate-950 text-slate-300 hover:bg-white/10'}`}>
            <Gauge className="h-4 w-4" /> Bench & Capacity Ledger
          </button>
          <button type="button" onClick={() => setActiveTab('staffing')}
            className={`inline-flex items-center gap-1.5 rounded-xl px-4 py-2 text-xs font-semibold ${activeTab === 'staffing' ? 'bg-sky-500 text-slate-950' : 'border border-white/10 bg-slate-950 text-slate-300 hover:bg-white/10'}`}>
            <Briefcase className="h-4 w-4" /> Projects, Staffing & Training
          </button>
          <button type="button" onClick={() => setActiveTab('integrations')}
            className={`inline-flex items-center gap-1.5 rounded-xl px-4 py-2 text-xs font-semibold ${activeTab === 'integrations' ? 'bg-emerald-500 text-slate-950' : 'border border-white/10 bg-slate-950 text-slate-300 hover:bg-white/10'}`}>
            <Bell className="h-4 w-4" /> Sync & Alerts
          </button>
        </div>
      </div>

      {error && (
        <div className="flex items-center gap-2 rounded-xl border border-rose-500/30 bg-rose-500/10 p-4 text-sm text-rose-300">
          <AlertCircle className="h-4 w-4 shrink-0" /><span>{error}</span>
        </div>
      )}

      {activeTab === 'bench' && benchOverview && (
        <div className="space-y-6">
          <div className="grid grid-cols-1 lg:grid-cols-2 gap-3 md:grid-cols-6">
            <div className="rounded-2xl border border-white/10 bg-slate-900/60 p-4">
              <div className="text-[11px] font-mono uppercase text-slate-400">Org Workforce</div>
              <div className="mt-1 text-2xl font-bold text-white">{benchOverview.totalOrgEmployees}</div>
            </div>
            <div className="rounded-2xl border border-white/10 bg-slate-900/60 p-4">
              <div className="text-[11px] font-mono uppercase text-slate-400">Full Bench (100%)</div>
              <div className="mt-1 text-2xl font-bold text-emerald-400">{benchOverview.fullyBenchedCount}</div>
            </div>
            <div className="rounded-2xl border border-white/10 bg-slate-900/60 p-4">
              <div className="text-[11px] font-mono uppercase text-slate-400">Partial Spare Cap</div>
              <div className="mt-1 text-2xl font-bold text-sky-400">{benchOverview.partialCapacityCount}</div>
            </div>
            <div className="rounded-2xl border border-white/10 bg-slate-900/60 p-4">
              <div className="text-[11px] font-mono uppercase text-slate-400">Rolling Off &lt;=30d</div>
              <div className="mt-1 text-2xl font-bold text-purple-400">{benchOverview.rollingOffSoonCount}</div>
            </div>
            <div className="rounded-2xl border border-white/10 bg-slate-900/60 p-4">
              <div className="text-[11px] font-mono uppercase text-slate-400">Active Soft-Locks</div>
              <div className="mt-1 text-2xl font-bold text-amber-400">{benchOverview.activeSoftLocksCount}</div>
            </div>
            <div className="rounded-2xl border border-white/10 bg-slate-900/60 p-4">
              <div className="text-[11px] font-mono uppercase text-slate-400">Hold-Drag Days</div>
              <div className="mt-1 text-2xl font-bold text-rose-400">{benchOverview.totalHoldDragDays}d</div>
              <div className="text-[10px] text-slate-400">
                {benchOverview.expiredSoftLocksCount} expired | {benchOverview.totalDormantSkillsCount} dormant skills
              </div>
            </div>
          </div>

          <div className="rounded-2xl border border-white/10 bg-slate-900/60 p-5 space-y-3">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <div>
                <h2 className="text-sm font-semibold text-white">Systemic Bench Friction Accounting</h2>
                <p className="text-xs text-slate-400">Separates productive upskilling and manager soft-hold drag from genuinely idle capacity.</p>
              </div>
              <button type="button" onClick={handleSweepExpired}
                className="inline-flex items-center gap-1.5 rounded-lg border border-white/10 bg-slate-950 px-3 py-1.5 text-xs text-slate-300 hover:bg-white/10">
                <RefreshCw className="h-3.5 w-3.5" /> Sweep Expired Holds
              </button>
            </div>
            <div className="flex flex-wrap gap-2">
              {Object.entries(benchOverview.frictionBreakdown).map(([key, count]) => {
                const meta = FRICTION_LABELS[key] || { label: key, badge: 'bg-white/10 text-slate-300 border-white/15' };
                return (
                  <div key={key} className={`rounded-xl border px-3 py-2 text-xs font-medium ${meta.badge}`}>
                    {meta.label}: <span className="font-mono font-bold">{count}</span>
                  </div>
                );
              })}
            </div>
          </div>

          {softLockEmpId !== null && (
            <form onSubmit={handleCreateSoftLock} className="rounded-2xl border border-amber-500/40 bg-slate-900/80 p-5 space-y-3">
              <div className="flex items-center justify-between">
                <div className="flex items-center gap-2 text-sm font-semibold text-amber-300">
                  <Lock className="h-4 w-4" /> Place Expiring Soft-Lock (Max 14 Days Anti-Hoarding Policy)
                </div>
                <button type="button" onClick={() => setSoftLockEmpId(null)} className="text-xs text-slate-400 hover:text-white">Cancel</button>
              </div>
              <div className="grid grid-cols-1 gap-3 md:grid-cols-5">
                <select value={softLockRoleId} onChange={(e) => setSoftLockRoleId(e.target.value)}
                  className="rounded-lg border border-white/10 bg-slate-950 px-3 py-2 text-xs text-white md:col-span-2" required>
                  <option value="">Select Project Role...</option>
                  {allRoles.map((r) => <option key={r.id} value={String(r.id)}>{r.label}</option>)}
                </select>
                <input type="number" min={10} max={100} step={10} value={softLockPct} onChange={(e) => setSoftLockPct(Number(e.target.value))}
                  className="rounded-lg border border-white/10 bg-slate-950 px-3 py-2 text-xs text-white" />
                <input type="number" min={1} max={14} value={softLockDays} onChange={(e) => setSoftLockDays(Number(e.target.value))}
                  className="rounded-lg border border-white/10 bg-slate-950 px-3 py-2 text-xs text-white" />
                <button type="submit" className="rounded-lg bg-amber-500 px-3 py-2 text-xs font-semibold text-slate-950 hover:bg-amber-400">Lock Capacity</button>
              </div>
              <input value={softLockReason} onChange={(e) => setSoftLockReason(e.target.value)} placeholder="Reason for soft-hold"
                className="w-full rounded-lg border border-white/10 bg-slate-950 px-3 py-2 text-xs text-white" required />
            </form>
          )}

          {rollOffSlot && (
            <form onSubmit={handleConfirmRollOffCapture} className="rounded-2xl border border-emerald-500/40 bg-slate-900/85 p-5 space-y-3">
              <div className="flex items-center justify-between">
                <div className="text-sm font-semibold text-emerald-300">
                  3-Minute Roll-Off Capability Capture: {rollOffSlot.employeeName} ({rollOffSlot.projectName} - {rollOffSlot.roleTitle})
                </div>
                <button type="button" onClick={() => setRollOffSlot(null)} className="text-xs text-slate-400 hover:text-white">Cancel</button>
              </div>
              <p className="text-xs text-slate-400">
                Record up to 5 skills actually delivered on this project. Each skill is immediately refreshed to PROJECT_DELIVERED (HOT) with an inspectable artifact.
              </p>
              <div className="grid grid-cols-1 gap-3 md:grid-cols-3">
                <input value={rollOffSkills} onChange={(e) => setRollOffSkills(e.target.value)}
                  placeholder="Delivered skills (e.g. PostgreSQL, Spring Boot, Docker)"
                  className="rounded-lg border border-white/10 bg-slate-950 px-3 py-2 text-xs text-white" />
                <input value={rollOffSummary} onChange={(e) => setRollOffSummary(e.target.value)}
                  placeholder="Deliverable summary (PR, module, ADR, or milestone)"
                  className="rounded-lg border border-white/10 bg-slate-950 px-3 py-2 text-xs text-white" />
                <input value={rollOffUrl} onChange={(e) => setRollOffUrl(e.target.value)}
                  placeholder="Optional artifact link (https://github.com/...)"
                  className="rounded-lg border border-white/10 bg-slate-950 px-3 py-2 text-xs text-white" />
              </div>
              <div className="flex gap-2">
                <button type="submit" className="rounded-lg bg-emerald-500 px-4 py-2 text-xs font-semibold text-slate-950 hover:bg-emerald-400">
                  Confirm Roll-Off & Refresh Half-Life
                </button>
                <button type="button" onClick={() => setRollOffSlot(null)} className="rounded-lg bg-white/10 px-4 py-2 text-xs text-slate-300">
                  Cancel
                </button>
              </div>
            </form>
          )}

          <div className="rounded-2xl border border-white/10 bg-slate-900/60 p-5 space-y-4">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <h2 className="text-base font-semibold text-white">Live Capacity Roster ({filteredRoster.length})</h2>
              <div className="flex flex-wrap gap-1.5 text-xs">
                {(['ALL', 'ON_BENCH', 'PARTIAL_CAPACITY', 'SOFT_LOCKED', 'ROLLING_OFF_SOON', 'ALLOCATED'] as const).map((st) => (
                  <button key={st} type="button" onClick={() => setBenchFilter(st)}
                    className={`rounded-lg px-2.5 py-1 font-mono text-[11px] ${benchFilter === st ? 'bg-sky-500 text-slate-950 font-semibold' : 'border border-white/10 bg-slate-950 text-slate-300 hover:bg-white/10'}`}>
                    {st.replaceAll('_', ' ')}
                  </button>
                ))}
              </div>
            </div>

            <div className="space-y-3">
              {filteredRoster.map((emp) => (
                <div key={emp.employeeId} className="rounded-xl border border-white/10 bg-slate-950/60 p-4 space-y-2.5">
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <div>
                      <span className="font-semibold text-white">{emp.employeeName}</span>
                      <span className="ml-2 text-xs text-slate-400">{emp.currentRole || 'Employee'} {emp.department ? `| ${emp.department}` : ''}</span>
                    </div>
                    <div className="flex flex-wrap items-center gap-2 text-xs">
                      <span className="rounded-lg border border-emerald-500/30 bg-emerald-500/15 px-2.5 py-1 font-mono font-semibold text-emerald-300">
                        {emp.freeCapacityPercent}% Free
                      </span>
                      {emp.softLockedPercent > 0 && (
                        <span className="rounded-lg border border-amber-500/30 bg-amber-500/15 px-2.5 py-1 font-mono text-amber-300">
                          {emp.softLockedPercent}% Soft-Locked
                        </span>
                      )}
                      {emp.daysUntilRollOff !== undefined && emp.daysUntilRollOff !== null && (
                        <span className="inline-flex items-center gap-1 rounded-lg border border-purple-500/30 bg-purple-500/15 px-2.5 py-1 font-mono text-purple-300">
                          <Clock className="h-3 w-3" /> Roll-off in {emp.daysUntilRollOff}d
                        </span>
                      )}
                      {emp.freeCapacityPercent >= 10 && (
                        <button type="button" onClick={() => {
                          setSoftLockEmpId(emp.employeeId);
                          setSoftLockPct(Math.min(50, emp.freeCapacityPercent));
                          if (!softLockRoleId && allRoles.length > 0) setSoftLockRoleId(String(allRoles[0].id));
                        }} className="inline-flex items-center gap-1 rounded-lg bg-amber-500/20 px-2.5 py-1 text-amber-300 hover:bg-amber-500/30">
                          <Lock className="h-3 w-3" /> 14d Soft-Lock
                        </button>
                      )}
                    </div>
                  </div>

                  <div className="h-2 w-full overflow-hidden rounded-full bg-white/10 flex">
                    <div className="h-full bg-sky-500" style={{ width: `${emp.activeAssignedPercent}%` }} />
                    <div className="h-full bg-amber-400" style={{ width: `${emp.softLockedPercent}%` }} />
                  </div>

                  <div className="flex flex-wrap items-center justify-between gap-2 text-[11px] text-slate-400">
                    <div>
                      Bucket: <span className="font-mono text-slate-200">{emp.frictionBucket}</span>
                      {emp.activeTrainingCount > 0 && ` | ${emp.activeTrainingCount} active upskilling task(s)`}
                      {emp.daysOnBench > 0 && ` | ${emp.daysOnBench}d since last roll-off`}
                    </div>
                    <div className="flex flex-wrap gap-1">
                      {(emp.skillFreshness || []).slice(0, 6).map((sf) => (
                        <span key={sf.skillName} title={`${sf.verificationDepth} | ${sf.daysSinceVerified}d old`}
                          className={`rounded border px-2 py-0.5 text-[10px] font-mono ${
                            sf.freshnessBand === 'HOT'
                              ? 'border-emerald-500/30 bg-emerald-500/10 text-emerald-300'
                              : sf.freshnessBand === 'COOLING'
                              ? 'border-amber-500/30 bg-amber-500/10 text-amber-300'
                              : 'border-rose-500/30 bg-rose-500/10 text-rose-300'
                          }`}>
                          {sf.skillName} [{sf.freshnessBand}]
                        </span>
                      ))}
                    </div>
                  </div>

                  {emp.activeAllocations.length > 0 && (
                    <div className="pt-2 border-t border-white/10 space-y-1.5">
                      {emp.activeAllocations.map((slot) => (
                        <div key={slot.assignmentId} className="flex flex-wrap items-center justify-between gap-2 text-xs">
                          <div className="text-slate-300">
                            <span className="font-medium text-white">{slot.projectName}</span> - {slot.roleTitle} ({slot.allocationPercent}% |{' '}
                            {slot.softLock ? `Soft-Lock, ${slot.daysRemaining ?? 0}d left` : 'Assigned'}
                            {slot.endDate ? ` | ends ${slot.endDate}` : ''})
                          </div>
                          <div className="flex gap-2">
                            {slot.softLock && (
                              <button type="button" onClick={() => handleConvertSoftLock(slot.assignmentId)}
                                className="rounded bg-emerald-500 px-2 py-0.5 text-[11px] font-semibold text-slate-950">Confirm Assigned</button>
                            )}
                            <button type="button" onClick={() => {
                              if (slot.softLock) {
                                handleReleaseAllocation(slot.assignmentId);
                              } else {
                                setRollOffSlot({
                                  assignmentId: slot.assignmentId,
                                  employeeName: emp.employeeName,
                                  projectName: slot.projectName,
                                  roleTitle: slot.roleTitle,
                                });
                                setRollOffSkills(emp.employerVisibleSkills.slice(0, 3).join(', '));
                                setRollOffSummary('');
                                setRollOffUrl('');
                              }
                            }}
                              className="inline-flex items-center gap-1 rounded border border-rose-500/30 bg-rose-500/15 px-2 py-0.5 text-[11px] text-rose-300">
                              <Unlock className="h-3 w-3" /> {slot.softLock ? 'Release Hold' : 'Roll Off & Capture'}
                            </button>
                          </div>
                        </div>
                      ))}
                    </div>
                  )}
                </div>
              ))}
            </div>
          </div>

          {benchOverview.softLocks.length > 0 && (
            <div className="rounded-2xl border border-white/10 bg-slate-900/60 p-5 space-y-3">
              <h2 className="text-sm font-semibold text-white">Expiring Soft-Locks & Manager Hold-Drag Log</h2>
              <div className="space-y-2">
                {benchOverview.softLocks.map((sl) => (
                  <div key={sl.assignmentId} className="flex flex-wrap items-center justify-between gap-2 rounded-xl border border-white/10 bg-slate-950/60 p-3 text-xs">
                    <div>
                      <div className="font-semibold text-white">{sl.employeeName} -&gt; {sl.projectName} ({sl.roleTitle}, {sl.allocationPercent}%)</div>
                      <div className="text-slate-400">
                        By {sl.managerUsername} | {sl.holdReason} | {sl.expired ? `EXPIRED (${sl.holdDragDays}d hold drag)` : `Expires in ${sl.daysRemaining}d`}
                      </div>
                    </div>
                    {!sl.expired && !sl.releasedAt && (
                      <div className="flex gap-2">
                        <button type="button" onClick={() => handleConvertSoftLock(sl.assignmentId)}
                          className="rounded bg-emerald-500 px-2.5 py-1 font-semibold text-slate-950">Convert to Assigned</button>
                        <button type="button" onClick={() => handleReleaseAllocation(sl.assignmentId)}
                          className="rounded bg-rose-500/20 px-2.5 py-1 text-rose-300">Release</button>
                      </div>
                    )}
                  </div>
                ))}
              </div>
            </div>
          )}
        </div>
      )}

      {activeTab === 'integrations' && (
        <div className="space-y-6">
          {/* External Capacity Sync (Runn / Jira / HRIS CSV) */}
          <form onSubmit={handleRunCsvSync} className="rounded-2xl border border-white/10 bg-slate-900/60 p-5 space-y-3">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <div className="flex items-center gap-2 text-sm font-semibold text-white">
                <Upload className="h-4 w-4 text-sky-400" />
                External Planner Capacity Sync (Runn / Jira / HRIS CSV & Webhook)
              </div>
              <div className="flex items-center gap-2">
                <button type="button" onClick={handleLoadSampleCsv}
                  className="rounded-lg border border-sky-500/30 bg-sky-500/15 px-3 py-1 text-xs text-sky-300 hover:bg-sky-500/25">
                  Load Sample Runn/Jira CSV
                </button>
                <label className="cursor-pointer rounded-lg border border-white/10 bg-slate-950 px-3 py-1 text-xs text-slate-300 hover:bg-white/10">
                  Upload .csv
                  <input type="file" accept=".csv,text/csv" onChange={handleCsvFileUpload} className="hidden" />
                </label>
              </div>
            </div>
            <p className="text-xs text-slate-400">
              Ingests allocations and roll-off dates directly into the live bench ledger. Enforces organization isolation, overbooking guards, and the 14-day anti-hoarding cap. JSON webhook endpoint: <span className="font-mono text-slate-300">POST /api/staffing/bench/sync/webhook</span>.
            </p>
            <div className="flex flex-wrap items-center gap-3">
              <select value={syncSource} onChange={(e) => setSyncSource(e.target.value)}
                className="rounded-lg border border-white/10 bg-slate-950 px-3 py-2 text-xs text-white">
                <option value="RUNN_CSV">Runn Resource Planner (CSV)</option>
                <option value="JIRA_PLANNER">Jira / Tempo Capacity Export</option>
                <option value="WORKDAY_HRIS">Workday / HRIS Feed</option>
              </select>
              <button type="submit" className="rounded-lg bg-sky-500 px-4 py-2 text-xs font-semibold text-slate-950 hover:bg-sky-400">
                Run Capacity Sync
              </button>
            </div>
            <textarea rows={5} value={csvContent} onChange={(e) => setCsvContent(e.target.value)}
              placeholder="employeeEmail,projectName,roleTitle,decision,allocationPercent,startDate,endDate,softLockDays,holdReason"
              className="w-full rounded-lg border border-white/10 bg-slate-950 px-3 py-2 text-xs font-mono text-white" />
            {syncResult && (
              <div className="rounded-xl border border-white/10 bg-slate-950/70 p-3 space-y-2 text-xs">
                <div className="font-semibold text-white">
                  Result ({syncResult.sourceSystem}): <span className="text-emerald-300">{syncResult.syncedCount} synced</span>,{' '}
                  <span className="text-rose-300">{syncResult.rejectedCount} rejected</span>
                </div>
                <div className="space-y-1 max-h-40 overflow-y-auto">
                  {syncResult.outcomes.map((o) => (
                    <div key={o.rowNumber} className="flex items-center justify-between gap-2 text-[11px]">
                      <span className="text-slate-300">Row #{o.rowNumber} ({o.employeeEmail || 'blank'}) - {o.message}</span>
                      <span className={`font-mono font-semibold ${o.status === 'SYNCED' ? 'text-emerald-300' : 'text-rose-300'}`}>{o.status}</span>
                    </div>
                  ))}
                </div>
              </div>
            )}
          </form>

          {/* Slack / Teams Hold-Expiry & Roll-Off Alerts */}
          <form onSubmit={handleDispatchAlerts} className="rounded-2xl border border-white/10 bg-slate-900/60 p-5 space-y-3">
            <div className="flex items-center gap-2 text-sm font-semibold text-white">
              <Bell className="h-4 w-4 text-amber-400" />
              Slack / Teams Hold-Expiry & Roll-Off Alert Dispatcher
            </div>
            <p className="text-xs text-slate-400">
              Scans active soft-locks expiring soon, expired hold-drag locks, and upcoming project roll-offs. Live dispatch enforces HTTPS-only SSRF protection.
            </p>
            <div className="grid grid-cols-1 gap-3 md:grid-cols-5">
              <select value={alertChannel} onChange={(e) => setAlertChannel(e.target.value as any)}
                className="rounded-lg border border-white/10 bg-slate-950 px-3 py-2 text-xs text-white">
                <option value="SLACK">Slack Block Kit</option>
                <option value="TEAMS">Microsoft Teams Card</option>
                <option value="WEBHOOK">Generic JSON Webhook</option>
              </select>
              <input type="number" min={1} max={336} value={alertWindowHours} onChange={(e) => setAlertWindowHours(Number(e.target.value))}
                title="Soft-lock expiry window (hours)" placeholder="Expiry window (hrs)"
                className="rounded-lg border border-white/10 bg-slate-950 px-3 py-2 text-xs text-white" />
              <input type="number" min={1} max={90} value={alertHorizonDays} onChange={(e) => setAlertHorizonDays(Number(e.target.value))}
                title="Roll-off horizon (days)" placeholder="Roll-off horizon (days)"
                className="rounded-lg border border-white/10 bg-slate-950 px-3 py-2 text-xs text-white" />
              <input value={alertWebhookUrl} onChange={(e) => setAlertWebhookUrl(e.target.value)}
                placeholder="Optional https://hooks.slack.com/..."
                className="rounded-lg border border-white/10 bg-slate-950 px-3 py-2 text-xs text-white md:col-span-2" />
            </div>
            <div className="flex flex-wrap items-center justify-between gap-3">
              <label className="flex items-center gap-2 text-xs text-slate-300">
                <input type="checkbox" checked={alertDryRun} onChange={(e) => setAlertDryRun(e.target.checked)} />
                <span>Dry-run preview (generate formatted Slack/Teams payload without sending outbound HTTP)</span>
              </label>
              <button type="submit" className="rounded-lg bg-amber-500 px-4 py-2 text-xs font-semibold text-slate-950 hover:bg-amber-400">
                {alertDryRun ? 'Preview Alert Payload' : 'Dispatch Live Webhook'}
              </button>
            </div>
            {alertResult && (
              <div className="space-y-3 rounded-xl border border-white/10 bg-slate-950/70 p-4 text-xs">
                <div className="font-semibold text-white">
                  {alertResult.channel} ({alertResult.dryRun ? 'Dry-Run' : `HTTP ${alertResult.httpStatus}`}) - {alertResult.totalAlerts} alert(s)
                </div>
                {alertResult.alerts.length > 0 && (
                  <div className="space-y-1.5">
                    {alertResult.alerts.map((al, idx) => (
                      <div key={idx} className="rounded border border-white/10 bg-slate-900/70 p-2 text-[11px]">
                        <span className={`font-mono font-semibold ${al.severity === 'HIGH' ? 'text-rose-300' : 'text-amber-300'}`}>[{al.severity}] {al.alertType}</span>{' '}
                        - <span className="text-white">{al.employeeName}</span> ({al.projectName} / {al.roleTitle}): {al.detail}
                      </div>
                    ))}
                  </div>
                )}
                <pre className="max-h-56 overflow-auto rounded-lg border border-white/10 bg-black/60 p-3 text-[11px] font-mono text-emerald-300">
                  {alertResult.formattedPayload}
                </pre>
              </div>
            )}
          </form>
        </div>
      )}

      {activeTab === 'staffing' && (
        <div className="space-y-6">
          <form onSubmit={handleCreateProject} className="rounded-2xl border border-white/10 bg-slate-900/60 p-5 space-y-3">
            <div className="flex items-center gap-2 text-sm font-semibold text-white">
              <Briefcase className="h-4 w-4 text-sky-400" /> Create New Project (with Rolling Capacity Horizon Dates)
            </div>
            <div className="grid grid-cols-1 gap-3 md:grid-cols-6">
              <input value={projName} onChange={(e) => setProjName(e.target.value)} placeholder="Project Name"
                className="rounded-lg border border-white/10 bg-slate-950 px-3 py-2 text-sm text-white md:col-span-2" required />
              <input value={projDesc} onChange={(e) => setProjDesc(e.target.value)} placeholder="Short description..."
                className="rounded-lg border border-white/10 bg-slate-950 px-3 py-2 text-sm text-white" />
              <input type="date" value={projStartDate} onChange={(e) => setProjStartDate(e.target.value)} title="Start Date"
                className="rounded-lg border border-white/10 bg-slate-950 px-3 py-2 text-xs text-white" />
              <input type="date" value={projEndDate} onChange={(e) => setProjEndDate(e.target.value)} title="Roll-Off Date"
                className="rounded-lg border border-white/10 bg-slate-950 px-3 py-2 text-xs text-white" />
              <button type="submit" className="rounded-lg bg-sky-500 px-4 py-2 text-sm font-semibold text-slate-950 hover:bg-sky-400">Create Project</button>
            </div>
          </form>

          <div className="rounded-2xl border border-white/10 bg-slate-900/60 p-5 space-y-4">
            <h2 className="text-base font-semibold text-white">Projects & Role Requirements ({projects.length})</h2>
            {projects.map((p) => (
              <div key={p.id} className="rounded-xl border border-white/10 bg-slate-950/60 p-4 space-y-3">
                <div className="flex items-center justify-between">
                  <div>
                    <div className="font-semibold text-white">{p.name}</div>
                    <div className="text-xs text-slate-400">{p.description || 'Active project'}{p.endDate ? ` | Roll-off: ${p.endDate}` : ''}</div>
                  </div>
                  <button onClick={() => setRoleProjectId(p.id)}
                    className="inline-flex items-center gap-1 rounded-lg bg-white/10 px-3 py-1.5 text-xs text-white hover:bg-white/20">
                    <Plus className="h-3.5 w-3.5" /> Add Role
                  </button>
                </div>

                {roleProjectId === p.id && (
                  <form onSubmit={handleAddRole} className="grid grid-cols-1 gap-2 rounded-lg border border-sky-500/30 bg-slate-900 p-3 md:grid-cols-4">
                    <input value={roleTitle} onChange={(e) => setRoleTitle(e.target.value)} placeholder="Role Title"
                      className="rounded border border-white/10 bg-slate-950 px-2.5 py-1.5 text-xs text-white" required />
                    <input value={roleSkills} onChange={(e) => setRoleSkills(e.target.value)} placeholder="Required skills"
                      className="rounded border border-white/10 bg-slate-950 px-2.5 py-1.5 text-xs text-white" />
                    <input type="number" min={0} max={100} value={roleMinAvail} onChange={(e) => setRoleMinAvail(Number(e.target.value))}
                      className="rounded border border-white/10 bg-slate-950 px-2.5 py-1.5 text-xs text-white" />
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
                      <button onClick={() => handleCompare(r.id)}
                        className="inline-flex items-center gap-1.5 rounded-lg bg-emerald-500/20 px-3 py-1.5 text-xs font-medium text-emerald-300 hover:bg-emerald-500/30">
                        <Users className="h-3.5 w-3.5" /> Compare Candidates
                      </button>
                    </div>
                  ))}
                </div>
              </div>
            ))}
          </div>

          {comparison && (
            <div className="rounded-2xl border border-emerald-500/30 bg-slate-900/80 p-5 space-y-4">
              <div>
                <h2 className="text-base font-semibold text-white">Staffing Comparison: {comparison.projectRoleTitle}</h2>
                <p className="text-xs text-slate-400">Last run: {new Date(comparison.lastRunAt).toLocaleString()}</p>
              </div>
              <div className="space-y-3">
                {comparison.candidates.map((c) => (
                  <div key={c.employeeId} className="rounded-xl border border-white/10 bg-slate-950/70 p-4 space-y-2">
                    <div className="flex flex-wrap items-center justify-between gap-2">
                      <div>
                        <span className="font-semibold text-white">{c.employeeName}</span>
                        <span className="ml-2 text-xs text-slate-400">{c.currentRole || 'Employee'} | {c.availabilityPercent}% available</span>
                      </div>
                      <span className="rounded bg-sky-500/20 px-2.5 py-1 text-xs font-semibold text-sky-300">{c.readinessPercentage}% Readiness</span>
                    </div>
                    <div className="text-[11px] font-mono text-slate-400">Formula: {c.readinessFormula}</div>
                    <div className="grid grid-cols-1 gap-2 text-xs md:grid-cols-3">
                      <div>
                        <div className="font-medium text-emerald-300">Matched ({c.matchedRequirements.length})</div>
                        {c.matchedRequirements.map((m) => (
                          <div key={m.skillName} className="text-slate-300">
                            - {m.skillName} ({m.verificationDepth || m.verificationStatus}{m.freshnessBand ? ` | ${m.freshnessBand}` : ''})
                          </div>
                        ))}
                      </div>
                      <div>
                        <div className="font-medium text-rose-300">Missing ({c.missingRequirements.length})</div>
                        {c.missingRequirements.map((m) => (
                          <div key={m} className="flex items-center gap-2 text-slate-300">
                            <span>- {m}</span>
                            <button onClick={() => handleAssignTraining(c.employeeId, comparison.projectRoleId, m)}
                              className="text-[11px] text-amber-300 underline hover:text-amber-200">Assign Training</button>
                          </div>
                        ))}
                      </div>
                      <div>
                        <div className="font-medium text-amber-300">Uncertain ({c.uncertainRequirements.length})</div>
                        {c.uncertainRequirements.map((u) => (
                          <div key={u.skillName} className="text-slate-300">
                            - {u.skillName} ({u.freshnessBand === 'DORMANT' ? `DORMANT ${u.daysSinceVerified}d` : u.verificationStatus})
                          </div>
                        ))}
                      </div>
                    </div>
                    <div className="pt-2 flex flex-wrap items-center gap-2">
                      <select value={decisionByEmployee[c.employeeId] ?? 'ASSIGNED'}
                        onChange={(e) => setDecisionByEmployee((prev) => ({ ...prev, [c.employeeId]: e.target.value as any }))}
                        className="rounded border border-white/10 bg-slate-900 px-2 py-1 text-xs text-white">
                        <option value="ASSIGNED">ASSIGNED</option>
                        <option value="PROPOSED">PROPOSED (14d Soft-Lock)</option>
                        <option value="REJECTED">REJECTED</option>
                        <option value="COMPLETED">COMPLETED</option>
                      </select>
                      <input type="number" min={10} max={100} step={10} value={allocPctByEmployee[c.employeeId] ?? 100}
                        onChange={(e) => setAllocPctByEmployee((prev) => ({ ...prev, [c.employeeId]: Number(e.target.value) }))}
                        className="w-20 rounded border border-white/10 bg-slate-900 px-2 py-1 text-xs text-white" />
                      <input value={rationaleByEmployee[c.employeeId] ?? DEFAULT_RATIONALE}
                        onChange={(e) => setRationaleByEmployee((prev) => ({ ...prev, [c.employeeId]: e.target.value }))}
                        className="flex-1 min-w-[200px] rounded border border-white/10 bg-slate-900 px-2.5 py-1 text-xs text-white" />
                      <button onClick={() => handleConfirmAssignment(comparison.projectRoleId, c.employeeId)}
                        className="inline-flex items-center gap-1 rounded-lg bg-emerald-500 px-3 py-1.5 text-xs font-semibold text-slate-950">
                        <ClipboardCheck className="h-3.5 w-3.5" /> Record Decision
                      </button>
                    </div>
                  </div>
                ))}
              </div>
            </div>
          )}

          <div className="rounded-2xl border border-white/10 bg-slate-900/60 p-5 space-y-3">
            <div className="flex items-center gap-2 text-base font-semibold text-white">
              <GraduationCap className="h-5 w-5 text-amber-400" /> Assigned Training & Submitted Evidence ({trainings.length})
            </div>
            {trainings.map((t) => (
              <div key={t.id} className="rounded-xl border border-white/10 bg-slate-950/60 p-3 text-xs flex flex-wrap items-center justify-between gap-2">
                <div>
                  <div className="font-semibold text-white">{t.employeeName} - {t.targetSkillName} ({t.projectRoleTitle})</div>
                  <div className="text-slate-400">Status: {t.status} {t.submittedEvidenceTitle ? `| Evidence: ${t.submittedEvidenceTitle}` : ''}</div>
                </div>
                {t.status === 'EVIDENCE_SUBMITTED' && (
                  <div className="flex gap-2">
                    <button onClick={() => handleReviewTraining(t.id, true)} className="rounded bg-emerald-500 px-2.5 py-1 font-semibold text-slate-950">Approve</button>
                    <button onClick={() => handleReviewTraining(t.id, false)} className="rounded bg-rose-500/20 px-2.5 py-1 text-rose-300">Needs Revision</button>
                  </div>
                )}
              </div>
            ))}
          </div>

          <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
            <div className="rounded-2xl border border-white/10 bg-slate-900/60 p-5 space-y-2">
              <div className="flex items-center gap-2 text-sm font-semibold text-white">
                <CheckCircle2 className="h-4 w-4 text-emerald-400" /> Confirmed Assignments ({assignments.length})
              </div>
              {assignments.map((a) => (
                <div key={a.id} className="rounded-lg border border-white/5 bg-slate-950/60 p-2.5 text-xs">
                  <div className="font-medium text-white">{a.employeeName} -&gt; {a.projectRoleTitle} ({a.decision} | {a.allocationPercent ?? 100}%)</div>
                  <div className="text-slate-400">By {a.decidedByUsername}: {a.rationale}</div>
                </div>
              ))}
            </div>
            <div className="rounded-2xl border border-white/10 bg-slate-900/60 p-5 space-y-2">
              <div className="flex items-center gap-2 text-sm font-semibold text-white">
                <History className="h-4 w-4 text-sky-400" /> Recent Audit Events ({auditEvents.length})
              </div>
              <div className="max-h-56 overflow-y-auto space-y-1.5">
                {auditEvents.slice(0, 15).map((ev) => (
                  <div key={ev.id} className="rounded-lg border border-white/5 bg-slate-950/60 p-2 text-[11px]">
                    <span className="font-semibold text-sky-300">{ev.action}</span> | {ev.actorUsername} ({ev.actorRole}) - {ev.details}
                  </div>
                ))}
              </div>
            </div>
          </div>
        </div>
      )}
    </div>
  );
};