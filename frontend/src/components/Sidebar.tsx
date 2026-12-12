import React from 'react';
import { 
  Building2,
  User, 
  Target, 
  CheckSquare, 
  FileText,
  UploadCloud,
  ShieldCheck,
  BarChart3,
  LayoutDashboard,
  Users,
  Sun,
  Moon,
  Briefcase,
  Award,
} from 'lucide-react';

export type PortalMode = 'trainee' | 'employer' | 'admin';
export type WorkspaceEdition = 'full' | 'corporate';

export type PageId =
  | 'skyline'
  | 'signin'
  | 'trainee-hub'
  | 'claims-hub'
  | 'employer-hub'
  | 'admin-hub'
  | 'admin-resume-intel'
  | 'portfolio'
  | 'gap-engine'
  | 'sheet-tracker'
  | 'jd-matcher'
  | 'resume-checker'
  | 'outcomes-tracker'
  | 'analytics-hub';

interface SidebarProps {
  activePage: PageId;
  onNavigate: (page: PageId) => void;
  readinessPercentage: number;
  theme?: 'dark' | 'light';
  onToggleTheme?: () => void;
  portalMode?: PortalMode;
  allowedPortals?: PortalMode[];
  isDemoData?: boolean;
  onSwitchPortal?: (mode: PortalMode) => void;
  workspaceEdition?: WorkspaceEdition;
  onToggleWorkspaceEdition?: () => void;
}

export const Sidebar: React.FC<SidebarProps> = ({
  activePage,
  onNavigate,
  readinessPercentage,
  theme = 'dark',
  onToggleTheme,
  portalMode = 'trainee',
  allowedPortals = ['trainee'],
  isDemoData = false,
  onSwitchPortal,
  workspaceEdition = 'full',
  onToggleWorkspaceEdition,
}) => {
  const isCorporate = workspaceEdition === 'corporate';
  const traineeNav = [
    {
      id: 'trainee-hub' as PageId,
      number: '01',
      label: 'Individual Dashboard',
      subtitle: 'Profile, Resume & Follow-ups',
      icon: LayoutDashboard,
      badge: 'Portal',
    },
    {
      id: 'claims-hub' as PageId,
      number: '02',
      label: isCorporate ? 'Claims & Defense Gate' : 'Claims & Training',
      subtitle: 'Visibility, Evidence & Defense',
      icon: Award,
      badge: 'Trust',
    },
    {
      id: 'resume-checker' as PageId,
      number: '03',
      label: 'Resume Upload & Check',
      subtitle: 'PDF, DOCX & Skill Scan',
      icon: UploadCloud,
      badge: 'AI Scan',
    },
    {
      id: 'jd-matcher' as PageId,
      number: '04',
      label: 'Private Role Matching',
      subtitle: 'Private Career Exploration',
      icon: FileText,
    },
    {
      id: 'gap-engine' as PageId,
      number: '05',
      label: 'Skill-Gap Report',
      subtitle: 'Role Benchmarks & Gaps',
      icon: Target,
    },
    {
      id: 'sheet-tracker' as PageId,
      number: '06',
      label: 'Bridge Roadmap',
      subtitle: 'Learning & Practice Sheet',
      icon: CheckSquare,
    },
    {
      id: 'portfolio' as PageId,
      number: '07',
      label: 'My Skill Portfolio',
      subtitle: 'Resume, Training & Outcomes',
      icon: User,
    },
    {
      id: 'skyline' as PageId,
      number: '08',
      label: 'Campus Skyline',
      subtitle: 'Interactive Entry View',
      icon: Building2,
    },
  ];

  const employerNav = [
    {
      id: 'employer-hub' as PageId,
      number: '01',
      label: 'Bench, Staffing & Sync',
      subtitle: 'Capacity, Half-Life & Alerts',
      icon: Briefcase,
      badge: 'Company',
    },
    {
      id: 'outcomes-tracker' as PageId,
      number: '02',
      label: 'Verification Queue',
      subtitle: 'Confirm Claims & Evidence',
      icon: ShieldCheck,
    },
    {
      id: 'analytics-hub' as PageId,
      number: '03',
      label: 'Company Analytics',
      subtitle: 'Unfilled Skills & Readiness',
      icon: BarChart3,
    },
    {
      id: 'skyline' as PageId,
      number: '04',
      label: 'Campus Skyline',
      subtitle: 'Interactive Entry View',
      icon: Building2,
    },
  ];

  const adminNav = [
    {
      id: 'analytics-hub' as PageId,
      number: '01',
      label: 'Admin Intelligence',
      subtitle: 'KPIs, Retention & Gaps',
      icon: BarChart3,
      badge: 'Live DB',
    },
    {
      id: 'admin-hub' as PageId,
      number: '02',
      label: 'Trainees & Cohorts',
      subtitle: 'Trainees, Courses & CSV',
      icon: Users,
      badge: 'Staff',
    },
    {
      id: 'outcomes-tracker' as PageId,
      number: '03',
      label: 'Outcomes & Verification',
      subtitle: 'Follow-Ups & Evidence',
      icon: ShieldCheck,
    },
    {
      id: 'admin-resume-intel' as PageId,
      number: '04',
      label: 'Resume Intelligence',
      subtitle: 'PDF / DOCX Skill Parser',
      icon: UploadCloud,
    },
    {
      id: 'skyline' as PageId,
      number: '05',
      label: 'Campus Skyline',
      subtitle: 'Interactive Entry View',
      icon: Building2,
    },
  ];

  const visiblePortals = isCorporate ? allowedPortals.filter((p) => p !== 'admin') : allowedPortals;
  const rawNav = portalMode === 'admin' && !isCorporate ? adminNav : portalMode === 'employer' ? employerNav : traineeNav;
  const navItems = isCorporate && portalMode === 'trainee'
    ? rawNav.filter((item) => item.id !== 'portfolio')
    : rawNav;

  return (
    <aside
      className={`w-64 border-r flex flex-col justify-between flex-shrink-0 min-h-screen sticky top-0 z-30 select-none shadow-2xl transition-colors duration-300 ${
        theme === 'light' ? 'bg-white border-slate-200' : 'bg-[#080808] border-white/10'
      }`}
    >
      <div>
        {/* Brand Header + Scoped Portal Switcher */}
        <div
          className={`p-4 border-b space-y-3 ${
            theme === 'light' ? 'bg-slate-50/80 border-slate-200' : 'bg-black/80 border-white/10'
          }`}
        >
          <div className="flex items-center justify-between">
            <span className={`font-bold text-base tracking-tight block ${theme === 'light' ? 'text-slate-900' : 'text-[#F8FAFC]'}`}>SkillLoop AI</span>
            {isDemoData && (
              <span className="rounded bg-amber-500/20 border border-amber-500/30 px-1.5 py-0.5 text-[10px] font-mono text-amber-300">
                DEMO DATA
              </span>
            )}
          </div>
          {onSwitchPortal && visiblePortals.length > 1 && (
            <div className={`grid gap-1 p-1 rounded-xl bg-black/50 border border-white/10 text-[10px] font-mono ${visiblePortals.length === 2 ? 'grid-cols-2' : 'grid-cols-3'}`}>
              {visiblePortals.includes('trainee') && (
                <button
                  onClick={() => onSwitchPortal('trainee')}
                  className={`py-1.5 rounded-lg transition-colors ${
                    portalMode === 'trainee'
                      ? 'bg-sky-500 text-black font-semibold'
                      : 'text-neutral-400 hover:text-white'
                  }`}
                >
                  {isCorporate ? 'Employee' : 'Individual'}
                </button>
              )}
              {visiblePortals.includes('employer') && (
                <button
                  onClick={() => onSwitchPortal('employer')}
                  className={`py-1.5 rounded-lg transition-colors ${
                    portalMode === 'employer'
                      ? 'bg-emerald-500 text-black font-semibold'
                      : 'text-neutral-400 hover:text-white'
                  }`}
                >
                  Employer
                </button>
              )}
              {visiblePortals.includes('admin') && (
                <button
                  onClick={() => onSwitchPortal('admin')}
                  className={`py-1.5 rounded-lg transition-colors ${
                    portalMode === 'admin'
                      ? 'bg-purple-500 text-black font-semibold'
                      : 'text-neutral-400 hover:text-white'
                  }`}
                >
                  Institute
                </button>
              )}
            </div>
          )}
          {onToggleWorkspaceEdition && (
            <button
              type="button"
              onClick={onToggleWorkspaceEdition}
              className={`w-full rounded-lg border px-2.5 py-1.5 text-[10px] font-mono font-semibold transition-colors ${
                isCorporate
                  ? 'border-emerald-500/40 bg-emerald-500/15 text-emerald-300'
                  : 'border-white/10 bg-white/5 text-slate-300 hover:bg-white/10'
              }`}
              title="Toggle between focused Corporate B2B Bench Edition and Full PBL Platform"
            >
              {isCorporate ? 'Edition: Corporate B2B Bench' : 'Edition: Full Platform (PBL)'}
            </button>
          )}
        </div>

        {/* Navigation Links */}
        <nav className="p-3 space-y-1">
          {navItems.map((item) => {
            const Icon = item.icon;
            const isActive = activePage === item.id;

            return (
              <button
                key={item.id}
                onClick={() => onNavigate(item.id)}
                className={`w-full text-left p-2.5 rounded-xl transition-all duration-150 flex items-center justify-between group ${
                  isActive
                    ? 'bg-[#141414] text-[#F8FAFC] border border-[#38BDF8]/40 shadow-sm'
                    : 'text-neutral-300 hover:bg-[#111111] hover:text-[#F8FAFC]'
                }`}
              >
                <div className="flex items-center gap-3">
                  <div
                    className={`w-8 h-8 rounded-lg flex items-center justify-center transition-colors ${
                      isActive
                        ? 'bg-[#38BDF8] text-[#070B16]'
                        : 'bg-[#111111] text-[#71717A] group-hover:text-[#38BDF8]'
                    }`}
                  >
                    <Icon className="w-4 h-4" />
                  </div>
                  <div>
                    <div className="flex items-center gap-1.5">
                      <span className="text-xs font-semibold">{item.label}</span>
                    </div>
                    <p className="text-[10px] text-[#71717A]">{item.subtitle}</p>
                  </div>
                </div>
              </button>
            );
          })}
        </nav>
      </div>

      {/* Bottom Profile Quick Summary */}
      <div
        className={`p-4 border-t space-y-3 ${
          theme === 'light' ? 'bg-slate-50 border-slate-200' : 'bg-black border-white/10'
        }`}
      >
        {onToggleTheme && (
          <button
            type="button"
            onClick={onToggleTheme}
            className="w-full px-2.5 py-2 rounded-xl text-xs font-mono flex items-center justify-center gap-1.5 border transition-all shadow-sm bg-[#121212] hover:bg-[#1A1A1A] border-white/10 text-[#F8FAFC] cursor-pointer"
          >
            {theme === 'light' ? (
              <>
                <Sun className="w-3.5 h-3.5 text-[#38BDF8]" />
                <span className="font-semibold text-[11px] whitespace-nowrap">Mode: Daylight</span>
              </>
            ) : (
              <>
                <Moon className="w-3.5 h-3.5 text-[#38BDF8]" />
                <span className="font-semibold text-[11px] whitespace-nowrap">Mode: Nocturnal</span>
              </>
            )}
          </button>
        )}

        {portalMode === 'trainee' && (
          <button onClick={() => onNavigate('gap-engine')} className="w-full rounded-lg border border-sky-500/30 bg-sky-500/10 px-3 py-2 text-left text-xs font-mono text-sky-300 hover:bg-sky-500/20">Compare skills with a role →</button>
        )}
      </div>
    </aside>
  );
};
