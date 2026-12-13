import React, { useState, useEffect } from 'react';
import {
  Users,
  Search,
  Download,
  Building2,
  GitCompare,
  Lock,
  RefreshCw,
  CheckCircle2,
  Briefcase,
  UploadCloud,
  UserPlus,
  Layers3,
} from 'lucide-react';
import { TrainingService, AnalyticsService, SkillsService } from '../services/modules';
import {
  Trainee,
  Course,
  Batch,
  JobRequirement,
  AnalyticsOverviewDTO,
  CoursePerformanceDTO,
  UserSummary,
} from '../types/api';

interface AdminPortalPageProps {
  currentUser: UserSummary | null;
  onOpenLogin: () => void;
}

export const AdminPortalPage: React.FC<AdminPortalPageProps> = ({
  currentUser,
  onOpenLogin,
}) => {
  const [trainees, setTrainees] = useState<Trainee[]>([]);
  const [courses, setCourses] = useState<Course[]>([]);
  const [batches, setBatches] = useState<Batch[]>([]);
  const [jobs, setJobs] = useState<JobRequirement[]>([]);
  const [overview, setOverview] = useState<AnalyticsOverviewDTO | null>(null);
  const [coursePerf, setCoursePerf] = useState<CoursePerformanceDTO[]>([]);
  const [searchTerm, setSearchTerm] = useState('');
  const [districtFilter, setDistrictFilter] = useState('ALL');
  const [loading, setLoading] = useState(false);
  const [actionMessage, setActionMessage] = useState('');
  const [newTrainee, setNewTrainee] = useState({
    firstName: '', lastName: '', email: '', phone: '', district: 'Bangalore Urban', educationLevel: 'Graduate',
  });
  const [consentGiven, setConsentGiven] = useState(false);
  const [enrollment, setEnrollment] = useState({ traineeId: '', batchId: '' });
  const [showAllTrainees, setShowAllTrainees] = useState(false);

  const canManage = currentUser?.role === 'ADMIN' || currentUser?.role === 'INSTITUTE_STAFF';

  const loadAdminData = async () => {
    setLoading(true);
    try {
      if (!canManage) {
        const publicJobs = await SkillsService.getJobs().catch(() => []);
        setTrainees([]);
        setCourses([]);
        setBatches([]);
        setOverview(null);
        setCoursePerf([]);
        setJobs(Array.isArray(publicJobs) ? publicJobs : []);
        return;
      }
      const [tr, cr, bt, jb, ov, cp] = await Promise.all([
        TrainingService.getTrainees().catch(() => []),
        TrainingService.getCourses().catch(() => []),
        TrainingService.getBatches().catch(() => []),
        SkillsService.getJobs().catch(() => []),
        AnalyticsService.getOverview().catch(() => null),
        AnalyticsService.getCoursePerformance().catch(() => []),
      ]);
      setTrainees(Array.isArray(tr) ? tr : []);
      setCourses(Array.isArray(cr) ? cr : []);
      setBatches(Array.isArray(bt) ? bt : []);
      setJobs(Array.isArray(jb) ? jb : []);
      if (ov) setOverview(ov);
      setCoursePerf(Array.isArray(cp) ? cp : []);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadAdminData();
  }, [currentUser]);

  const createTrainee = async (event: React.FormEvent) => {
    event.preventDefault();
    if (!canManage) return onOpenLogin();
    setLoading(true);
    setActionMessage('');
    try {
      await TrainingService.createTrainee({
        ...newTrainee,
        traineeCode: `TRN-${new Date().getFullYear()}-${String(Date.now()).slice(-6)}`,
        consentGiven,
      });
      setNewTrainee({ firstName: '', lastName: '', email: '', phone: '', district: 'Bangalore Urban', educationLevel: 'Graduate' });
      setConsentGiven(false);
      setActionMessage('Trainee added with the selected consent status recorded.');
      await loadAdminData();
    } catch (error) {
      setActionMessage(error instanceof Error ? error.message : 'Unable to add trainee.');
    } finally {
      setLoading(false);
    }
  };

  const importCsv = async (event: React.ChangeEvent<HTMLInputElement>) => {
    const file = event.target.files?.[0];
    event.target.value = '';
    if (!file) return;
    if (!canManage) return onOpenLogin();
    setLoading(true);
    setActionMessage('');
    try {
      const imported = await TrainingService.importTraineesCsv(file);
      setActionMessage(`${imported.length} trainee record${imported.length === 1 ? '' : 's'} imported from CSV.`);
      await loadAdminData();
    } catch (error) {
      setActionMessage(error instanceof Error ? error.message : 'CSV import failed.');
    } finally {
      setLoading(false);
    }
  };

  const assignBatch = async (event: React.FormEvent) => {
    event.preventDefault();
    if (!canManage) return onOpenLogin();
    if (!enrollment.traineeId || !enrollment.batchId) return;
    setLoading(true);
    setActionMessage('');
    try {
      await TrainingService.enrollTrainee(Number(enrollment.traineeId), Number(enrollment.batchId));
      setActionMessage('Trainee assigned to the selected course batch.');
      setEnrollment({ traineeId: '', batchId: '' });
    } catch (error) {
      setActionMessage(error instanceof Error ? error.message : 'Unable to assign batch.');
    } finally {
      setLoading(false);
    }
  };

  const districts = Array.from(new Set(trainees.map((t) => t.district).filter(Boolean)));
  const filteredTrainees = trainees.filter((t) => {
    const q = searchTerm.toLowerCase();
    const matchesSearch =
      !q ||
      (t.name || '').toLowerCase().includes(q) ||
      (t.code || '').toLowerCase().includes(q) ||
      (t.email || '').toLowerCase().includes(q);
    const matchesDist = districtFilter === 'ALL' || t.district === districtFilter;
    return matchesSearch && matchesDist;
  });

  const sanitizeCsvCell = (v: string | number) => {
    const raw = String(v ?? '');
    const safe = /^[=+\-@\t\r]/.test(raw) ? `'${raw}` : raw;
    return `"${safe.replace(/"/g, '""')}"`;
  };

  const downloadCsvReport = (filename: string, headers: string[], rows: (string | number)[][]) => {
    const csv = [headers.map(sanitizeCsvCell).join(','), ...rows.map((r) => r.map(sanitizeCsvCell).join(','))].join('\n');
    const blob = new Blob([csv], { type: 'text/csv;charset=utf-8;' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = filename;
    a.click();
    URL.revokeObjectURL(url);
  };

  return (
    <div className="p-6 max-w-7xl mx-auto space-y-6">
      {/* Header */}
      <div className="flex flex-col md:flex-row md:items-center justify-between gap-4 bg-[#111111] border border-purple-500/30 rounded-2xl p-6">
        <div>
          <div className="flex items-center gap-2 text-xs font-mono text-purple-400 uppercase tracking-wider mb-1">
            <span>Administrator Institutional Intelligence Portal</span>
            {currentUser?.demoData && (
              <span className="px-2 py-0.5 rounded bg-amber-500/15 text-amber-300 border border-amber-500/30">
                Demo Data ({trainees.length} Trainees)
              </span>
            )}
          </div>
          <h1 className="text-2xl font-bold text-white">
            Trainees, Institutes, Cohort Comparisons & Reports
          </h1>
          <p className="text-sm text-neutral-400 mt-1">
            Central administrative console connected to the shared SkillLoop AI database.
          </p>
        </div>
        <div className="flex flex-wrap gap-2">
          {!currentUser && (
            <button
              onClick={onOpenLogin}
              className="px-4 py-2 rounded-xl bg-sky-500 hover:bg-sky-400 text-black text-xs font-semibold flex items-center gap-2"
            >
              <Lock className="w-3.5 h-3.5" />
              <span>Sign In as Admin</span>
            </button>
          )}
          <button
            onClick={loadAdminData}
            className="px-3 py-2 rounded-xl bg-white/5 hover:bg-white/10 border border-white/10 text-xs text-white flex items-center gap-2"
          >
            <RefreshCw className={`w-3.5 h-3.5 ${loading ? 'animate-spin' : ''}`} />
            <span>Refresh</span>
          </button>
        </div>
      </div>

      {/* Core trainee administration actions */}
      <div className="grid grid-cols-1 xl:grid-cols-1 md:grid-cols-3 gap-4">
        <form onSubmit={createTrainee} className="xl:col-span-2 bg-[#111111] border border-white/10 rounded-2xl p-5 space-y-4">
          <div className="flex items-center justify-between gap-3">
            <div>
              <h2 className="text-sm font-semibold text-white flex items-center gap-2">
                <UserPlus className="w-4 h-4 text-sky-400" /> Add Trainee
              </h2>
              <p className="text-xs text-neutral-400 mt-1">Create an individual record or import CSV columns: firstName,lastName,email,phone,district,educationLevel,consentGiven (true/false).</p>
            </div>
            <label className="px-3 py-2 rounded-xl bg-purple-500/15 hover:bg-purple-500/25 border border-purple-500/30 text-purple-200 text-xs font-medium flex items-center gap-2 cursor-pointer">
              <UploadCloud className="w-3.5 h-3.5" /> Import CSV
              <input type="file" accept=".csv,text/csv" className="sr-only" onChange={importCsv} />
            </label>
          </div>
          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-1 md:grid-cols-3 gap-2.5">
            {([
              ['firstName', 'First name'], ['lastName', 'Last name'], ['email', 'Email'],
              ['phone', 'Phone'], ['district', 'District'], ['educationLevel', 'Education level'],
            ] as const).map(([key, label]) => (
              <label key={key} className="text-[11px] text-neutral-400 space-y-1">
                <span>{label}</span>
                <input
                  required={['firstName', 'lastName', 'email', 'phone'].includes(key)}
                  type={key === 'email' ? 'email' : 'text'}
                  value={newTrainee[key]}
                  onChange={(e) => setNewTrainee((value) => ({ ...value, [key]: e.target.value }))}
                  className="w-full bg-[#090909] border border-white/10 rounded-lg px-3 py-2 text-xs text-white focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-sky-400/70 focus-visible:border-sky-500/60"
                />
              </label>
            ))}
          </div>
          <div className="flex items-center justify-between gap-3">
            <label className="flex items-center gap-2 text-[11px] text-neutral-300"><input type="checkbox" checked={consentGiven} onChange={event => setConsentGiven(event.target.checked)} />Trainee consented to outcome tracking</label>
            <button type="submit" disabled={loading} className="px-4 py-2 rounded-xl bg-sky-500 hover:bg-sky-400 disabled:opacity-50 text-black text-xs font-semibold">Add trainee</button>
          </div>
        </form>

        <form onSubmit={assignBatch} className="bg-[#111111] border border-white/10 rounded-2xl p-5 space-y-4">
          <div>
            <h2 className="text-sm font-semibold text-white flex items-center gap-2">
              <Layers3 className="w-4 h-4 text-emerald-400" /> Assign Course & Batch
            </h2>
            <p className="text-xs text-neutral-400 mt-1">Create an enrolment without overwriting prior history.</p>
          </div>
          <select required value={enrollment.traineeId} onChange={(e) => setEnrollment((value) => ({ ...value, traineeId: e.target.value }))} className="w-full bg-[#090909] border border-white/10 rounded-lg px-3 py-2 text-xs text-white">
            <option value="">Select trainee</option>
            {trainees.map((t) => <option key={t.id} value={t.id}>{t.code} · {t.name}</option>)}
          </select>
          <select required value={enrollment.batchId} onChange={(e) => setEnrollment((value) => ({ ...value, batchId: e.target.value }))} className="w-full bg-[#090909] border border-white/10 rounded-lg px-3 py-2 text-xs text-white">
            <option value="">Select batch</option>
            {batches.map((b) => <option key={b.id} value={b.id}>{b.code} · {b.course?.title || 'Unassigned course'}</option>)}
          </select>
          <button type="submit" disabled={loading} className="w-full px-4 py-2 rounded-xl bg-emerald-500 hover:bg-emerald-400 disabled:opacity-50 text-black text-xs font-semibold">Assign batch</button>
          {actionMessage && <p role="status" className="text-xs text-sky-300 border-t border-white/10 pt-3">{actionMessage}</p>}
        </form>
      </div>

      {/* Downloadable Reports Bar */}
      <div className="bg-[#111111] border border-white/10 rounded-2xl p-5 flex flex-col md:flex-row md:items-center justify-between gap-4">
        <div>
          <h2 className="text-sm font-semibold text-white flex items-center gap-2">
            <Download className="w-4 h-4 text-emerald-400" />
            <span>Reports & CSV Exports</span>
          </h2>
          <p className="text-xs text-neutral-400">
            Export live institutional records for policy review and provider accountability.
          </p>
        </div>
        <div className="flex flex-wrap gap-2">
          <button
            onClick={() =>
              downloadCsvReport(
                'skillloop-trainees-report.csv',
                ['Code', 'Name', 'Email', 'District', 'Qualification'],
                filteredTrainees.map((t) => [
                  t.code,
                  t.name,
                  t.email,
                  t.district,
                  t.educationLevel || '',
                ])
              )
            }
            className="px-3 py-2 rounded-xl bg-emerald-500/15 hover:bg-emerald-500/25 border border-emerald-500/30 text-emerald-300 text-xs font-medium flex items-center gap-1.5"
          >
            <Download className="w-3.5 h-3.5" />
            <span>Export Trainees CSV ({filteredTrainees.length})</span>
          </button>
          <button
            onClick={() =>
              downloadCsvReport(
                'skillloop-course-performance.csv',
                ['Course Code', 'Title', 'Enrolled', 'Employed', 'Employment Rate %', 'Retention %', 'Tier'],
                coursePerf.map((c) => [
                  c.courseCode,
                  c.courseTitle,
                  c.enrolledCount,
                  c.employedCount,
                  c.employmentRate?.toFixed(1),
                  c.retentionRate?.toFixed(1),
                  c.performanceTier,
                ])
              )
            }
            className="px-3 py-2 rounded-xl bg-sky-500/15 hover:bg-sky-500/25 border border-sky-500/30 text-sky-300 text-xs font-medium flex items-center gap-1.5"
          >
            <Download className="w-3.5 h-3.5" />
            <span>Export Course Scorecard CSV</span>
          </button>
        </div>
      </div>

      {/* Live Cohort Performance Summary */}
      <div className="bg-[#111111] border border-white/10 rounded-2xl p-5 space-y-4">
        <div className="flex items-center justify-between">
          <h2 className="text-sm font-semibold text-white flex items-center gap-2">
            <GitCompare className="w-4 h-4 text-sky-400" />
            <span>Live Institutional Outcome Summary</span>
          </h2>
          <span className="text-[11px] font-mono text-sky-300">Live Database Metrics</span>
        </div>
        {overview ? (
          <div className="grid grid-cols-1 md:grid-cols-1 lg:grid-cols-2 gap-4">
            <div className="p-4 rounded-xl bg-[#0A0A0A] border border-white/10 space-y-2">
              <div className="text-xs font-mono text-neutral-400 uppercase">Program Scale &amp; Completion</div>
              <div className="text-2xl font-bold text-neutral-100">{overview.totalTrainees} Trainees</div>
              <div className="text-xs text-neutral-400">
                Completed: {overview.completed} · Active Courses: {overview.activeCoursesCount} · Courses Scored: {coursePerf.length}
              </div>
            </div>
            <div className="p-4 rounded-xl bg-emerald-500/10 border border-emerald-500/30 space-y-2">
              <div className="text-xs font-mono text-emerald-300 uppercase flex items-center gap-1.5">
                <CheckCircle2 className="w-3.5 h-3.5" />
                <span>Verified Outcome Rate</span>
              </div>
              <div className="text-2xl font-bold text-emerald-400">
                {overview.positiveOutcomeRate?.toFixed(1)}% Positive Outcomes
              </div>
              <div className="text-xs text-neutral-300">
                Verification Coverage: {overview.verificationRate?.toFixed(1)}% · Employed: {overview.employed} · Self-Employed: {overview.selfEmployed}
              </div>
            </div>
          </div>
        ) : (
          <p className="text-xs text-neutral-500">Sign in as Admin or Institute Staff to view live cohort metrics.</p>
        )}
      </div>

      {/* Trainee Management Table */}
      <div className="bg-[#111111] border border-white/10 rounded-2xl p-5 space-y-4">
        <div className="flex flex-col md:flex-row md:items-center justify-between gap-3">
          <h2 className="text-sm font-semibold text-white flex items-center gap-2">
            <Users className="w-4 h-4 text-sky-400" />
            <span>Trainee Management ({filteredTrainees.length} of {trainees.length} records)</span>
          </h2>
          <div className="flex flex-wrap gap-2">
            <div className="relative">
              <Search className="w-3.5 h-3.5 text-neutral-500 absolute left-3 top-2.5" />
              <input
                type="text"
                value={searchTerm}
                onChange={(e) => setSearchTerm(e.target.value)}
                placeholder="Search name, ID, email..."
                className="bg-[#0A0A0A] border border-white/10 rounded-xl pl-8 pr-3 py-1.5 text-xs text-white focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-sky-400/70 focus-visible:border-sky-500/50"
              />
            </div>
            <select
              value={districtFilter}
              onChange={(e) => setDistrictFilter(e.target.value)}
              className="bg-[#0A0A0A] border border-white/10 rounded-xl px-3 py-1.5 text-xs text-white"
            >
              <option value="ALL">All Districts</option>
              {districts.map((d) => (
                <option key={d} value={d}>
                  {d}
                </option>
              ))}
            </select>
          </div>
        </div>

        <div className="overflow-x-auto max-h-96 overflow-y-auto">
          <table className="w-full text-left text-xs">
            <thead className="sticky top-0 bg-[#111111]">
              <tr className="border-b border-white/10 text-neutral-400 font-mono uppercase">
                <th className="py-2.5 px-3">Trainee ID</th>
                <th className="py-2.5 px-3">Name</th>
                <th className="py-2.5 px-3">District</th>
                <th className="py-2.5 px-3">Qualification</th>
                <th className="py-2.5 px-3">Email</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-white/5">
              {(showAllTrainees ? filteredTrainees : filteredTrainees.slice(0, 50)).map((t) => (
                <tr key={t.id ?? t.code} className="hover:bg-white/[0.02]">
                  <td className="py-2 px-3 font-mono text-sky-400">{t.code}</td>
                  <td className="py-2 px-3 text-white font-medium">{t.name}</td>
                  <td className="py-2 px-3 text-neutral-300">{t.district}</td>
                  <td className="py-2 px-3 text-neutral-300">{t.educationLevel || '—'}</td>
                  <td className="py-2 px-3 text-neutral-400 font-mono">{t.email}</td>
                </tr>
              ))}
              {filteredTrainees.length === 0 && (
                <tr>
                  <td colSpan={5} className="py-6 text-center text-neutral-500">
                    {canManage
                      ? 'No trainees match the current search or district filter.'
                      : 'Sign in as Admin or Staff to view trainee records.'}
                  </td>
                </tr>
              )}
            </tbody>
          </table>
        </div>
        {filteredTrainees.length > 50 && (
          <div className="flex items-center justify-between pt-2 border-t border-white/10 text-xs text-neutral-400">
            <span>
              Showing {showAllTrainees ? filteredTrainees.length : 50} of {filteredTrainees.length} matching trainees
            </span>
            <button
              type="button"
              onClick={() => setShowAllTrainees((prev) => !prev)}
              className="px-3 py-1 rounded-lg bg-white/5 hover:bg-white/10 text-sky-300"
            >
              {showAllTrainees ? 'Show First 50' : `Show All (${filteredTrainees.length})`}
            </button>
          </div>
        )}
      </div>

      {/* Institutes & Courses + Employer Requirements */}
      <div className="grid grid-cols-1 lg:grid-cols-1 lg:grid-cols-2 gap-6">
        <div className="bg-[#111111] border border-white/10 rounded-2xl p-5 space-y-3">
          <h2 className="text-sm font-semibold text-white flex items-center gap-2">
            <Building2 className="w-4 h-4 text-emerald-400" />
            <span>Institutes & Training Programmes ({courses.length})</span>
          </h2>
          <div className="space-y-2.5">
            {courses.map((c) => (
              <div key={c.id ?? c.code} className="p-3 rounded-xl bg-[#0A0A0A] border border-white/5 text-xs space-y-1">
                <div className="flex justify-between">
                  <span className="font-semibold text-white">{c.title}</span>
                  <span className="font-mono text-sky-400">{c.code}</span>
                </div>
                <div className="text-neutral-400">
                  {c.provider} · {c.district} · {c.durationInWeeks} weeks
                </div>
              </div>
            ))}
          </div>
        </div>

        <div className="bg-[#111111] border border-white/10 rounded-2xl p-5 space-y-3">
          <h2 className="text-sm font-semibold text-white flex items-center gap-2">
            <Briefcase className="w-4 h-4 text-amber-400" />
            <span>Employer Job Requirements ({jobs.length})</span>
          </h2>
          <div className="space-y-2.5">
            {jobs.map((j) => (
              <div key={j.id} className="p-3 rounded-xl bg-[#0A0A0A] border border-white/5 text-xs space-y-1">
                <div className="flex justify-between">
                  <span className="font-semibold text-white">
                    {j.jobTitle} — {j.company}
                  </span>
                  <span className="font-mono text-emerald-400">{j.salaryBand || 'Market'}</span>
                </div>
                <p className="text-neutral-400 line-clamp-2">{j.rawJobDescription}</p>
              </div>
            ))}
          </div>
        </div>
      </div>
    </div>
  );
};
