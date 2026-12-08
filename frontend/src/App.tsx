import React, { useState, useMemo, useEffect } from 'react';
import { 
  PRIMARY_PROFILE, 
  TARGET_ROLES, 
  INITIAL_BRIDGE_TOPICS, 
  DeveloperProfile, 
  TargetRole,
  SheetTopic 
} from './data/mockProfiles';
import { evaluateProfileGap } from './engine/gapAnalyzer';
import { Sidebar, PageId, PortalMode } from './components/Sidebar';
import { WideFooter } from './components/WideFooter';
import { SkylineHomePage } from './pages/SkylineHomePage';
import { PortfolioPage } from './pages/PortfolioPage';
import { SkillGapPage } from './pages/SkillGapPage';
import { SheetTrackerPage } from './pages/SheetTrackerPage';
import { JdMatcherPage } from './pages/JdMatcherPage';
import { ResumeCheckerPage } from './pages/ResumeCheckerPage';
import { OutcomesTrackerPage } from './pages/OutcomesTrackerPage';
import { AnalyticsHubPage } from './pages/AnalyticsHubPage';
import { TraineePortalPage } from './pages/TraineePortalPage';
import { AdminPortalPage } from './pages/AdminPortalPage';
import { RecruiterCardModal } from './components/RecruiterCardModal';
import { LoginModal } from './components/LoginModal';
import { TopHeader } from './components/TopHeader';
import { AuthService, SkillsService, LearningProgressService } from './services/modules';
import { UserSummary, SavedResumeRecord } from './types/api';
import { CheckCircle2, Zap } from 'lucide-react';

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

  // Default landing view is Trainee Dashboard, or match direct URL route
  const [activePage, setActivePage] = useState<PageId>('skyline');
  const [profile, setProfile] = useState<DeveloperProfile>(PRIMARY_PROFILE);
  const [targetRole, setTargetRole] = useState<TargetRole>(TARGET_ROLES[0]);
  const [sheetTopics, setSheetTopics] = useState<SheetTopic[]>(INITIAL_BRIDGE_TOPICS);

  // Set of completed task IDs across the sheet tracker
  const [completedTaskIds, setCompletedTaskIds] = useState<Set<string>>(new Set());

  const [isSyncing, setIsSyncing] = useState<boolean>(false);
  const [isCardModalOpen, setIsCardModalOpen] = useState<boolean>(false);
  const [isLoginModalOpen, setIsLoginModalOpen] = useState<boolean>(false);
  const [currentUser, setCurrentUser] = useState<UserSummary | null>(null);
  const [savedResume, setSavedResume] = useState<SavedResumeRecord | null>(null);
  const [toastMessage, setToastMessage] = useState<string | null>(null);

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
            const staff = profileData.role === 'ADMIN' || profileData.role === 'INSTITUTE_STAFF';
            setPortalMode(staff ? 'admin' : 'trainee');
            setActivePage(staff ? 'analytics-hub' : 'trainee-hub');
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

    let resume: SavedResumeRecord | null = null;
    try {
      resume = await SkillsService.getMyResume();
    } catch {
      resume = null;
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
    if (!currentUser) {
      setCompletedTaskIds(new Set());
      return;
    }
    let active = true;
    LearningProgressService.getMine()
      .then(items => { if (active) setCompletedTaskIds(new Set(items.filter(item => item.completed).map(item => item.taskId))); })
      .catch(err => showToast(err.message || 'Could not load learning progress'));
    return () => { active = false; };
  }, [currentUser]);

  const handleLoginSuccess = (user: UserSummary) => {
    setCurrentUser(user);
    setIsLoginModalOpen(false);
    if (user.role === 'ADMIN' || user.role === 'INSTITUTE_STAFF') {
      setPortalMode('admin');
      setActivePage('analytics-hub');
    } else {
      setPortalMode('trainee');
      setActivePage('trainee-hub');
    }
    showToast(`Signed in as ${user.fullName} (${user.role})`);
  };

  const handleSwitchPortal = (mode: PortalMode) => {
    if (!currentUser || (mode === 'admin' && currentUser.role !== 'ADMIN' && currentUser.role !== 'INSTITUTE_STAFF')) {
      setIsLoginModalOpen(true);
      return;
    }
    setPortalMode(mode);
    setActivePage(mode === 'admin' ? 'analytics-hub' : 'trainee-hub');
    showToast(`Switched to ${mode === 'admin' ? 'Administrator Portal' : 'Trainee Portal'}`);
  };

  const handleLogout = () => {
    AuthService.logout();
    setCurrentUser(null);
    setPortalMode('trainee');
    setActivePage('skyline');
    showToast('Signed out of session');
  };

  const showToast = (msg: string) => {
    setToastMessage(msg);
    setTimeout(() => {
      setToastMessage(null);
    }, 2800);
  };

  // Gap analysis calculation dynamically updated when tasks are checked or role is switched
  const gapAnalysis = useMemo(() => {
    return evaluateProfileGap(profile, targetRole, completedTaskIds, sheetTopics);
  }, [profile, targetRole, completedTaskIds, sheetTopics]);

  // Handle task toggling
  const handleToggleTask = async (taskId: string) => {
    if (!currentUser) { setIsLoginModalOpen(true); return; }
    const completed = !completedTaskIds.has(taskId);
    setCompletedTaskIds(prev => {
      const next = new Set(prev);
      if (completed) next.add(taskId); else next.delete(taskId);
      return next;
    });
    try {
      await LearningProgressService.setCompleted(taskId, completed);
      showToast(completed ? 'Learning task saved' : 'Learning task reopened');
    } catch (err: any) {
      setCompletedTaskIds(prev => {
        const next = new Set(prev);
        if (completed) next.delete(taskId); else next.add(taskId);
        return next;
      });
      showToast(err?.message || 'Could not save learning task');
    }
  };

  // Handle simulated platform sync
  const handleRefreshSync = () => {
    setIsSyncing(true);
    Promise.all([AuthService.getProfile(), LearningProgressService.getMine()])
      .then(([, items]) => {
        setCompletedTaskIds(new Set(items.filter(item => item.completed).map(item => item.taskId)));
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
      {activePage !== 'skyline' && <Sidebar
        activePage={activePage}
        onNavigate={(page) => {
          if (page === 'skyline') setActivePage(page);
          else if (!currentUser) setIsLoginModalOpen(true);
          else setActivePage(page);
        }}
        readinessPercentage={gapAnalysis.readinessPercentage}
        theme={theme}
        onToggleTheme={handleToggleTheme}
        portalMode={portalMode}
        onSwitchPortal={currentUser?.role === 'ADMIN' || currentUser?.role === 'INSTITUTE_STAFF' ? handleSwitchPortal : undefined}
      />}

      {/* 2. Main Content Area */}
      <div className="flex-1 flex flex-col min-w-0 min-h-screen relative">
        {activePage !== 'skyline' && (
          <TopHeader
            activePage={activePage}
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
            onOpenLoginModal={() => setIsLoginModalOpen(true)}
          />
        )}

        {/* Dynamic Multi-Page Router Views */}
        <main
          className={`flex-1 overflow-y-auto flex flex-col transition-colors duration-300 ${
            theme === 'light' ? 'bg-[#F8FAFC]' : 'bg-black'
          }`}
        >
          <div className="flex-1">
            {activePage === 'skyline' && (
              <SkylineHomePage
                theme={theme}
                onToggleTheme={handleToggleTheme}
                onEnterWorkspace={(roleId) => {
                  if (roleId) handleSelectRoleById(roleId);
                  if (!currentUser) setIsLoginModalOpen(true);
                  else setActivePage(currentUser.role === 'ADMIN' || currentUser.role === 'INSTITUTE_STAFF' ? 'analytics-hub' : 'trainee-hub');
                }}
                onSelectRole={handleSelectRoleById}
                readinessPercentage={currentUser ? 0 : gapAnalysis.readinessPercentage}
                profile={profile}
                targetRole={targetRole}
              />
            )}

            {activePage === 'portfolio' && (
              <PortfolioPage
                profile={profile}
                targetRole={targetRole}
                readinessPercentage={gapAnalysis.readinessPercentage}
                onOpenCardModal={() => setIsCardModalOpen(true)}
                onNavigateToGapEngine={() => setActivePage('gap-engine')}
              />
            )}

            {activePage === 'gap-engine' && (
              <SkillGapPage
                onNavigateToSheet={() => setActivePage('sheet-tracker')}
                onNavigateToResume={() => setActivePage('resume-checker')}
              />
            )}

            {activePage === 'sheet-tracker' && (
              <SheetTrackerPage
                topics={sheetTopics}
                completedTaskIds={completedTaskIds}
                onToggleTask={handleToggleTask}
                targetRole={targetRole}
                readinessPercentage={gapAnalysis.readinessPercentage}
              />
            )}

            {activePage === 'jd-matcher' && (
              <JdMatcherPage
                profile={profile}
                targetRole={targetRole}
                readinessPercentage={gapAnalysis.readinessPercentage}
                onOpenCardModal={() => setIsCardModalOpen(true)}
              />
            )}

            {activePage === 'trainee-hub' && (
              <TraineePortalPage
                currentUser={currentUser}
                savedResume={savedResume}
                readinessPercentage={currentUser && !savedResume ? 0 : gapAnalysis.readinessPercentage}
                onNavigateToResume={() => setActivePage('resume-checker')}
                onNavigateToGap={() => setActivePage('gap-engine')}
                onNavigateToJdMatcher={() => setActivePage('jd-matcher')}
                onOpenLogin={() => setIsLoginModalOpen(true)}
              />
            )}

            {activePage === 'admin-hub' && (
              <AdminPortalPage
                currentUser={currentUser}
                onOpenLogin={() => setIsLoginModalOpen(true)}
              />
            )}

            {activePage === 'resume-checker' && (
              <ResumeCheckerPage
                savedResume={savedResume}
                onResumeUpdated={() => refreshUserResumeAndProfile(currentUser)}
              />
            )}

            {activePage === 'outcomes-tracker' && (
              <OutcomesTrackerPage
                currentUser={currentUser}
                onOpenLogin={() => setIsLoginModalOpen(true)}
              />
            )}

            {activePage === 'analytics-hub' && (
              <AnalyticsHubPage
                currentUser={currentUser}
                onOpenLogin={() => setIsLoginModalOpen(true)}
              />
            )}
          </div>

          {/* Really Wide Modrinth-Style Footer on Other Pages */}
          {activePage !== 'skyline' && (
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
        readinessPercentage={gapAnalysis.readinessPercentage}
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
