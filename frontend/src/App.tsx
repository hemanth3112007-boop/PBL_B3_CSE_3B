import React, { Suspense, lazy, useState, useEffect, useRef } from 'react';
import {
  PRIMARY_PROFILE,
  TARGET_ROLES,
  INITIAL_BRIDGE_TOPICS,
  DeveloperProfile,
  TargetRole,
  SheetTopic,
} from './data/mockProfiles';
import { Sidebar, PageId, PortalMode, WorkspaceEdition } from './components/Sidebar';
import { WideFooter } from './components/WideFooter';

const SkylineHomePage = lazy(() => import('./pages/SkylineHomePage').then((m) => ({ default: m.SkylineHomePage })));
const PortfolioPage = lazy(() => import('./pages/PortfolioPage').then((m) => ({ default: m.PortfolioPage })));
const SkillGapPage = lazy(() => import('./pages/SkillGapPage').then((m) => ({ default: m.SkillGapPage })));
const SheetTrackerPage = lazy(() => import('./pages/SheetTrackerPage').then((m) => ({ default: m.SheetTrackerPage })));
const JdMatcherPage = lazy(() => import('./pages/JdMatcherPage').then((m) => ({ default: m.JdMatcherPage })));
const ResumeCheckerPage = lazy(() => import('./pages/ResumeCheckerPage').then((m) => ({ default: m.ResumeCheckerPage })));
const OutcomesTrackerPage = lazy(() => import('./pages/OutcomesTrackerPage').then((m) => ({ default: m.OutcomesTrackerPage })));
const AnalyticsHubPage = lazy(() => import('./pages/AnalyticsHubPage').then((m) => ({ default: m.AnalyticsHubPage })));
const TraineePortalPage = lazy(() => import('./pages/TraineePortalPage').then((m) => ({ default: m.TraineePortalPage })));
const AdminPortalPage = lazy(() => import('./pages/AdminPortalPage').then((m) => ({ default: m.AdminPortalPage })));
const AdminResumeIntelligencePage = lazy(() => import('./pages/AdminResumeIntelligencePage').then((m) => ({ default: m.AdminResumeIntelligencePage })));
const SignInPage = lazy(() => import('./pages/SignInPage').then((m) => ({ default: m.SignInPage })));
const ClaimsHubPage = lazy(() => import('./pages/ClaimsHubPage').then((m) => ({ default: m.ClaimsHubPage })));
const EmployerPortalPage = lazy(() => import('./pages/EmployerPortalPage').then((m) => ({ default: m.EmployerPortalPage })));
import { RecruiterCardModal } from './components/RecruiterCardModal';
import { LoginModal } from './components/LoginModal';
import { TopHeader } from './components/TopHeader';
import { AuthService, SkillsService, LearningProgressService, PrivateExplorationService } from './services/modules';
import { UserSummary, SavedResumeRecord, ActiveRoleGapContext, ProgressStatus } from './types/api';
import { CheckCircle2 } from 'lucide-react';

export default function App() {
  // Theme state: dark (default) or light
  const [theme, setTheme] = useState<'dark' | 'light'>(() => {
    if (typeof window !== 'undefined') {
      const saved = localStorage.getItem('deltaspec-theme') as 'dark' | 'light' | null;
      if (saved === 'light' || saved === 'dark') return saved;
    }
    return 'dark';
  });

  // Synchronize HTML root class and data-theme
  useEffect(() => {
    const root = document.documentElement;
    if (theme === 'light') {
      root.classList.remove('dark');
      root.classList.add('light');
      root.setAttribute('data-theme', 'light');
    } else {
      root.classList.remove('light');
      root.classList.add('dark');
      root.setAttribute('data-theme', 'dark');
    }
    localStorage.setItem('deltaspec-theme', theme);
  }, [theme]);

  const handleToggleTheme = () => {
    setTheme((prev) => {
      const next = prev === 'dark' ? 'light' : 'dark';
      showToast(`${next === 'light' ? 'Light' : 'Dark'} mode activated`);
      return next;
    });
  };

  const [portalMode, setPortalMode] = useState<PortalMode>('trainee');
  const [workspaceEdition, setWorkspaceEdition] = useState<WorkspaceEdition>(() => {
    if (typeof window !== 'undefined') {
      const saved = localStorage.getItem('skillloop-workspace-edition');
      if (saved === 'corporate' || saved === 'full') return saved;
    }
    return 'full';
  });

  const handleToggleWorkspaceEdition = () => {
    setWorkspaceEdition((prev) => {
      const next: WorkspaceEdition = prev === 'full' ? 'corporate' : 'full';
      localStorage.setItem('skillloop-workspace-edition', next);
      if (next === 'corporate' && portalMode === 'admin') {
        setPortalMode('employer');
        setActivePage('employer-hub');
      }
      showToast(next === 'corporate' ? 'Corporate B2B Bench Mode enabled (vocational clutter hidden)' : 'Full Platform Mode enabled');
      return next;
    });
  };

  // Default landing view is 3D campus, or /signin if navigated directly
  const [activePage, setActivePage] = useState<PageId>(() => {
    if (typeof window !== 'undefined' && window.location.pathname === '/signin') {
      return 'signin';
    }
    return 'skyline';
  });
  const [profile, setProfile] = useState<DeveloperProfile>(PRIMARY_PROFILE);
  const [targetRole, setTargetRole] = useState<TargetRole>(TARGET_ROLES[0]);
  const [sheetTopics, setSheetTopics] = useState<SheetTopic[]>(INITIAL_BRIDGE_TOPICS);

  // 3-state learning progress map: taskId -> 'NOT_STARTED' | 'IN_PROGRESS' | 'COMPLETED'
  const [taskProgress, setTaskProgress] = useState<Record<string, ProgressStatus>>({});
  const [activeRoleGap, setActiveRoleGap] = useState<ActiveRoleGapContext | null>(null);

  const [isSyncing, setIsSyncing] = useState<boolean>(false);
  const [isCardModalOpen, setIsCardModalOpen] = useState<boolean>(false);
  const [isLoginModalOpen, setIsLoginModalOpen] = useState<boolean>(false);
  const [currentUser, setCurrentUser] = useState<UserSummary | null>(null);
  const [savedResume, setSavedResume] = useState<SavedResumeRecord | null>(null);
  const [toastMessage, setToastMessage] = useState<string | null>(null);
  const toastTimerRef = useRef<number | null>(null);

  // Restore authenticated session from Spring Boot backend on mount
  useEffect(() => {
    let isCancelled = false;
    async function checkAuth() {
      try {
        const token = localStorage.getItem('auth_token') || localStorage.getItem('token');
        if (token) {
          const profileData = await AuthService.getProfile();
          if (!isCancelled && profileData?.username) {
            setCurrentUser(profileData);
            if (profileData.role === 'MANAGER' || profileData.role === 'EMPLOYER') {
              setPortalMode('employer');
              setActivePage('employer-hub');
            } else if (profileData.role === 'ADMIN' || profileData.role === 'INSTITUTE_STAFF') {
              setPortalMode('admin');
              setActivePage('analytics-hub');
            } else {
              setPortalMode('trainee');
              setActivePage('trainee-hub');
            }
          }
        }
      } catch {
        AuthService.logout();
      }
    }
    checkAuth();
    return () => {
      isCancelled = true;
    };
  }, []);

  const refreshUserResumeAndProfile = async (user: UserSummary | null) => {
    if (!user) {
      setSavedResume(null);
      setProfile(PRIMARY_PROFILE);
      return;
    }

    const isEmployerRole = user.role === 'EMPLOYER' || user.role === 'MANAGER';
    let resume: SavedResumeRecord | null = null;
    if (!isEmployerRole) {
      try {
        resume = await SkillsService.getMyResume();
      } catch {
        resume = null;
      }
    }
    setSavedResume(resume);

    const parsedSkills = resume?.extractedSkillsCsv
      ? resume.extractedSkillsCsv.split(',').map((s) => s.trim()).filter(Boolean)
      : [];

    if (!resume) {
      // Brand-new / fresh blank profile until user uploads their resume
      setProfile({
        ...PRIMARY_PROFILE,
        id: String(user.id || user.username),
        name: user.fullName || user.username,
        handle: user.username,
        title:
          user.role === 'ADMIN'
            ? 'Lead Analyst & Administrator @ SkillLoop AI'
            : user.role === 'INSTITUTE_STAFF'
            ? 'Institute Coordinator @ SkillLoop AI'
            : 'New Trainee · Upload your resume to populate skills & readiness',
        subtitle: `${user.email} · Fresh Profile`,
        location: 'Bengaluru, India',
        bio: 'No resume uploaded yet. Upload your PDF or DOCX resume to extract your skills, projects, and career readiness.',
        platforms: [],
        languages: [],
        topicStats: [],
        badges: [],
        stats: {
          totalSolved: 0,
          easySolved: 0,
          mediumSolved: 0,
          hardSolved: 0,
          totalActiveDays: 0,
          maxStreak: 0,
          currentStreak: 0,
          globalPercentile: 0,
          githubStars: 0,
          githubPRs: 0,
          githubCommits: 0,
        },
      });
    } else {
      // Populated directly from their uploaded resume!
      setProfile({
        ...PRIMARY_PROFILE,
        id: String(user.id || user.username),
        name: resume.candidateName || user.fullName || user.username,
        handle: user.username,
        title:
          user.role === 'ADMIN'
            ? 'Lead Analyst & Administrator @ SkillLoop AI'
            : `Resume Profile · ${parsedSkills.length} Skills Detected`,
        subtitle: `${resume.candidateEmail || user.email}${resume.educationSummary ? ` · ${resume.educationSummary.slice(0, 60)}` : ''}`,
        location: 'Bengaluru, India',
        bio: resume.experienceSummary || resume.extractedTextPreview?.slice(0, 180) || 'Resume verified via SkillLoop AI.',
        platforms: [],
        languages: parsedSkills.map((sk) => ({
          name: sk,
          percentage: Math.max(10, Math.round(100 / Math.max(1, parsedSkills.length))),
          color: '#38bdf8',
        })),
        topicStats: [],
        badges: [],
        stats: {
          totalSolved: 0, easySolved: 0, mediumSolved: 0, hardSolved: 0,
          totalActiveDays: 0, maxStreak: 0, currentStreak: 0, globalPercentile: 0,
          githubStars: 0, githubPRs: 0, githubCommits: 0,
        },
      });
    }
  };

  // Synchronize displayed profile with the authenticated user & their saved resume
  useEffect(() => {
    refreshUserResumeAndProfile(currentUser);
  }, [currentUser]);

  useEffect(() => {
    if (!currentUser || currentUser.role === 'EMPLOYER' || currentUser.role === 'MANAGER') {
      setTaskProgress({});
      setActiveRoleGap(null);
      return;
    }
    let active = true;
    LearningProgressService.getMine()
      .then(items => {
        if (!active) return;
        const next: Record<string, ProgressStatus> = {};
        items.forEach(item => {
          next[item.taskId] = item.status || (item.completed ? 'COMPLETED' : 'NOT_STARTED');
        });
        setTaskProgress(next);
      })
      .catch(err => showToast(err.message || 'Could not load learning progress'));

    if (currentUser.role === 'TRAINEE') {
      PrivateExplorationService.getMyExplorations()
        .then((explorations) => {
          if (!active || !explorations?.length) return;
          const latest = explorations[0];
          const pct = latest.readinessPercentage ?? 0;
          setActiveRoleGap((prev) => prev ?? {
            company: latest.companyName,
            roleTitle: latest.roleTitle,
            sourceType: 'SAVED_EXPLORATION',
            requiredSkills: [...(latest.matchedSkills || []), ...(latest.missingSkills || [])],
            result: {
              matchPercentage: pct,
              matchedSkills: latest.matchedSkills || [],
              missingSkills: latest.missingSkills || [],
              matchLevel: pct >= 80 ? 'HIGH_MATCH' : pct >= 50 ? 'MODERATE_MATCH' : 'CRITICAL_GAP',
              aiExplanation: latest.explanation || '',
              analyzedAt: latest.lastRunAt,
            },
          });
        })
        .catch(() => {});
    }
    return () => { active = false; };
  }, [currentUser]);

  const getAllowedPortals = (user: UserSummary | null): PortalMode[] => {
    if (!user) return ['trainee'];
    const set = new Set<PortalMode>();
    if (user.role === 'ADMIN') {
      set.add('admin');
      set.add('employer');
      set.add('trainee');
    } else if (user.role === 'INSTITUTE_STAFF') {
      set.add('admin');
    } else if (user.role === 'MANAGER' || user.role === 'EMPLOYER') {
      set.add('employer');
    } else {
      set.add('trainee');
    }
    (user.memberships || []).forEach((m) => {
      if (m.role === 'MANAGER' || m.role === 'EMPLOYER') set.add('employer');
      if (m.role === 'ADMIN' || m.role === 'INSTITUTE_STAFF') set.add('admin');
      if (m.role === 'TRAINEE') set.add('trainee');
    });
    return Array.from(set);
  };

  const handleLoginSuccess = (user: UserSummary) => {
    setCurrentUser(user);
    setIsLoginModalOpen(false);
    if (user.role === 'MANAGER' || user.role === 'EMPLOYER') {
      setPortalMode('employer');
      setActivePage('employer-hub');
    } else if (user.role === 'ADMIN' || user.role === 'INSTITUTE_STAFF') {
      setPortalMode('admin');
      setActivePage('analytics-hub');
    } else {
      setPortalMode('trainee');
      setActivePage('trainee-hub');
    }
    showToast(`Signed in as ${user.fullName} (${user.role})`);
  };

  const handleSwitchPortal = (mode: PortalMode) => {
    const allowed = getAllowedPortals(currentUser);
    if (!currentUser || !allowed.includes(mode)) {
      setIsLoginModalOpen(true);
      return;
    }
    setPortalMode(mode);
    setActivePage(mode === 'admin' ? 'analytics-hub' : mode === 'employer' ? 'employer-hub' : 'trainee-hub');
    showToast(`Switched to ${mode === 'admin' ? 'Institute Portal' : mode === 'employer' ? 'Employer Portal' : 'Individual Portal'}`);
  };

  const handleLogout = () => {
    AuthService.logout();
    setCurrentUser(null);
    setActiveRoleGap(null);
    setTaskProgress({});
    setPortalMode('trainee');
    setActivePage('skyline');
    showToast('Signed out of session');
  };

  const showToast = (msg: string) => {
    setToastMessage(msg);
    if (toastTimerRef.current !== null) {
      window.clearTimeout(toastTimerRef.current);
    }
    toastTimerRef.current = window.setTimeout(() => {
      setToastMessage(null);
      toastTimerRef.current = null;
    }, 2800);
  };

  // Real readiness percentage from active skill-gap analysis (0% until resume + role analyzed)
  const realReadinessPercentage = activeRoleGap ? Math.round(activeRoleGap.result.matchPercentage) : 0;

  const handleSetTaskStatus = async (taskId: string, status: ProgressStatus) => {
    if (!currentUser) { setIsLoginModalOpen(true); return; }
    const prevStatus = taskProgress[taskId] || 'NOT_STARTED';
    setTaskProgress(prev => ({ ...prev, [taskId]: status }));
    try {
      await LearningProgressService.setStatus(taskId, status);
      const label = status === 'COMPLETED' ? 'Completed' : status === 'IN_PROGRESS' ? 'In Progress' : 'Not Started';
      showToast(`Roadmap task marked: ${label}`);
    } catch (err: any) {
      setTaskProgress(prev => ({ ...prev, [taskId]: prevStatus }));
      showToast(err?.message || 'Could not save learning task');
    }
  };

  // Handle platform sync
  const handleRefreshSync = () => {
    setIsSyncing(true);
    AuthService.getProfile()
      .then(async (profileData) => {
        setCurrentUser(profileData);
        if (profileData.role !== 'EMPLOYER' && profileData.role !== 'MANAGER') {
          const items = await LearningProgressService.getMine();
          const next: Record<string, ProgressStatus> = {};
          items.forEach(item => {
            next[item.taskId] = item.status || (item.completed ? 'COMPLETED' : 'NOT_STARTED');
          });
          setTaskProgress(next);
        }
        showToast('SkillLoop data refreshed');
      })
      .catch((err) => showToast(err.message || 'Refresh failed'))
      .finally(() => setIsSyncing(false));
  };

  const handleSelectRoleById = (roleId: string) => {
    const found = TARGET_ROLES.find(r => r.id === roleId);
    if (found) {
      setTargetRole(found);
      showToast(`Target benchmark switched to ${found.title}`);
    }
  };

  return (
    <div
      className={`min-h-screen flex flex-row font-sans selection:bg-[#38BDF8]/30 transition-colors duration-300 ${
        theme === 'light' ? 'bg-[#F8FAFC] text-[#0F172A]' : 'bg-black text-[#F8FAFC]'
      }`}
    >
      {/* 1. Persistent Left Navigation Sidebar Router */}
      {activePage !== 'skyline' && activePage !== 'signin' && <Sidebar
        activePage={activePage}
        onNavigate={(page) => {
          if (page === 'skyline' || page === 'signin') setActivePage(page);
          else if (!currentUser) setActivePage('signin');
          else setActivePage(page);
        }}
        readinessPercentage={realReadinessPercentage}
        theme={theme}
        onToggleTheme={handleToggleTheme}
        portalMode={portalMode}
        allowedPortals={getAllowedPortals(currentUser)}
        isDemoData={Boolean(currentUser?.demoData)}
        onSwitchPortal={handleSwitchPortal}
        workspaceEdition={workspaceEdition}
        onToggleWorkspaceEdition={handleToggleWorkspaceEdition}
      />}

      {/* 2. Main Content Area */}
      <div className="flex-1 flex flex-col min-w-0 min-h-screen relative">
        {activePage !== 'skyline' && activePage !== 'signin' && (
          <TopHeader
            activePage={activePage}
            portalMode={portalMode}
            targetRole={targetRole}
            targetRoles={TARGET_ROLES}
            onSelectTargetRole={(role) => {
              setTargetRole(role);
              showToast(`Target benchmark switched to ${role.title}`);
            }}
            onOpenCardModal={() => setIsCardModalOpen(true)}
            onRefreshSync={handleRefreshSync}
            isSyncing={isSyncing}
            theme={theme}
            onToggleTheme={handleToggleTheme}
            currentUser={currentUser}
            onOpenLoginModal={() => {
              if (currentUser) setIsLoginModalOpen(true);
              else setActivePage('signin');
            }}
            workspaceEdition={workspaceEdition}
            onToggleWorkspaceEdition={handleToggleWorkspaceEdition}
          />
        )}

        {/* Dynamic Multi-Page Router Views */}
        <main
          className={`flex-1 overflow-y-auto flex flex-col transition-colors duration-300 ${
            theme === 'light' ? 'bg-[#F8FAFC]' : 'bg-black'
          }`}
        >
          <div className="flex-1">
            <Suspense fallback={<div className="p-8 text-center text-xs font-mono text-neutral-400">Loading workspace...</div>}>
            {activePage === 'signin' && (
              <SignInPage
                theme={theme}
                onToggleTheme={handleToggleTheme}
                onBackToCampus={() => setActivePage('skyline')}
                onSignInSuccess={handleLoginSuccess}
              />
            )}

            {activePage === 'skyline' && (
              <SkylineHomePage
                theme={theme}
                onToggleTheme={handleToggleTheme}
                onEnterWorkspace={(roleId) => {
                  if (roleId) handleSelectRoleById(roleId);
                  if (!currentUser) {
                    setActivePage('signin');
                  } else if (currentUser.role === 'EMPLOYER' || currentUser.role === 'MANAGER') {
                    setPortalMode('employer');
                    setActivePage('employer-hub');
                  } else if (currentUser.role === 'ADMIN' || currentUser.role === 'INSTITUTE_STAFF') {
                    setPortalMode('admin');
                    setActivePage('analytics-hub');
                  } else {
                    setPortalMode('trainee');
                    setActivePage('trainee-hub');
                  }
                }}
                onSelectRole={handleSelectRoleById}
                readinessPercentage={realReadinessPercentage}
                profile={profile}
                targetRole={targetRole}
              />
            )}

            {activePage === 'portfolio' && (
              <PortfolioPage
                currentUser={currentUser}
                savedResume={savedResume}
                activeRoleGap={activeRoleGap}
                taskProgress={taskProgress}
                readinessPercentage={realReadinessPercentage}
                onOpenCardModal={() => setIsCardModalOpen(true)}
                onNavigateToGapEngine={() => setActivePage('gap-engine')}
                onNavigateToResume={() => setActivePage('resume-checker')}
              />
            )}

            {activePage === 'gap-engine' && (
              <SkillGapPage
                savedResume={savedResume}
                activeRoleGap={activeRoleGap}
                onGapAnalyzed={(ctx) => setActiveRoleGap(ctx)}
                onNavigateToSheet={() => setActivePage('sheet-tracker')}
                onNavigateToResume={() => setActivePage('resume-checker')}
                onNavigateToJdMatcher={() => setActivePage('jd-matcher')}
              />
            )}

            {activePage === 'sheet-tracker' && (
              <SheetTrackerPage
                topics={sheetTopics}
                taskProgress={taskProgress}
                onSetTaskStatus={handleSetTaskStatus}
                missingSkills={activeRoleGap?.result.missingSkills ?? []}
                targetRoleLabel={activeRoleGap ? `${activeRoleGap.company} · ${activeRoleGap.roleTitle}` : undefined}
                readinessPercentage={realReadinessPercentage}
                onNavigateToJdMatcher={() => setActivePage('jd-matcher')}
              />
            )}

            {activePage === 'jd-matcher' && (
              <JdMatcherPage
                savedResume={savedResume}
                activeRoleGap={activeRoleGap}
                onGapAnalyzed={(ctx) => setActiveRoleGap(ctx)}
                onNavigateToGap={() => setActivePage('gap-engine')}
                onNavigateToResume={() => setActivePage('resume-checker')}
              />
            )}

            {activePage === 'trainee-hub' && (
              <TraineePortalPage
                currentUser={currentUser}
                savedResume={savedResume}
                readinessPercentage={realReadinessPercentage}
                activeRoleGap={activeRoleGap}
                onNavigateToResume={() => setActivePage('resume-checker')}
                onNavigateToGap={() => setActivePage('gap-engine')}
                onNavigateToJdMatcher={() => setActivePage('jd-matcher')}
                onNavigateToSheet={() => setActivePage('sheet-tracker')}
                onOpenLogin={() => setIsLoginModalOpen(true)}
              />
            )}

            {activePage === 'claims-hub' && (
              <div className="p-6 max-w-6xl mx-auto w-full">
                <ClaimsHubPage onShowToast={showToast} />
              </div>
            )}

            {activePage === 'employer-hub' && (
              <div className="p-6 max-w-6xl mx-auto w-full">
                <EmployerPortalPage onShowToast={showToast} />
              </div>
            )}

            {activePage === 'admin-hub' && (
              <AdminPortalPage
                currentUser={currentUser}
                onOpenLogin={() => setActivePage('signin')}
              />
            )}

            {activePage === 'admin-resume-intel' && (
              <AdminResumeIntelligencePage />
            )}

            {activePage === 'resume-checker' && (
              <ResumeCheckerPage
                savedResume={savedResume}
                onResumeUpdated={(preserveGap) => {
                  if (!preserveGap) setActiveRoleGap(null);
                  refreshUserResumeAndProfile(currentUser);
                }}
                onGapAnalyzed={(gap) => setActiveRoleGap(gap)}
              />
            )}

            {activePage === 'outcomes-tracker' && (
              <OutcomesTrackerPage
                currentUser={currentUser}
                portalMode={portalMode}
                onOpenLogin={() => setActivePage('signin')}
              />
            )}

            {activePage === 'analytics-hub' && (
              <AnalyticsHubPage
                currentUser={currentUser}
                portalMode={portalMode}
                onOpenLogin={() => setActivePage('signin')}
              />
            )}
            </Suspense>
          </div>

          {/* Really Wide Modrinth-Style Footer on Other Pages */}
          {activePage !== 'skyline' && activePage !== 'signin' && (
            <WideFooter
              targetRole={targetRole}
              targetRoles={TARGET_ROLES}
              onSelectTargetRole={(role) => {
                setTargetRole(role);
                showToast(`Target benchmark switched to ${role.title}`);
              }}
              onOpenCardModal={() => setIsCardModalOpen(true)}
              onRefreshSync={handleRefreshSync}
              isSyncing={isSyncing}
              theme={theme}
              onToggleTheme={handleToggleTheme}
              activePage={activePage}
              onNavigate={(page) => setActivePage(page)}
            />
          )}
        </main>
      </div>

      {/* Shareable Codolio Recruiter Card Modal */}
      <RecruiterCardModal
        isOpen={isCardModalOpen}
        onClose={() => setIsCardModalOpen(false)}
        profile={profile}
        targetRole={targetRole}
        readinessPercentage={realReadinessPercentage}
      />

      {/* Spring Boot Authentication Modal */}
      <LoginModal
        isOpen={isLoginModalOpen}
        onClose={() => setIsLoginModalOpen(false)}
        currentUser={currentUser}
        onLoginSuccess={handleLoginSuccess}
        onLogout={handleLogout}
      />

      {/* Real-time Toast Notifications */}
      {toastMessage && (
        <div className="fixed bottom-6 right-6 z-50 animate-in fade-in slide-in-from-bottom-2 duration-200 pointer-events-none">
          <div className="bg-[#0F172A] border border-[#38BDF8]/40 shadow-2xl px-4 py-2.5 rounded-xl flex items-center gap-2.5 text-xs font-mono text-[#F8FAFC]">
            <CheckCircle2 className="w-4 h-4 text-[#38BDF8]" />
            <span>{toastMessage}</span>
          </div>
        </div>
      )}
    </div>
  );
}
