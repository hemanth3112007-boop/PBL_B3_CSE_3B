import React from 'react';
import {
  Share2,
  RefreshCw,
  Sun,
  Moon,
  User as UserIcon,
  ShieldCheck,
} from 'lucide-react';
import { PageId, PortalMode, WorkspaceEdition } from './Sidebar';
import { TargetRole } from '../data/mockProfiles';
import { UserSummary } from '../types/api';

interface TopHeaderProps {
  activePage: PageId;
  portalMode?: PortalMode;
  targetRole?: TargetRole;
  targetRoles?: TargetRole[];
  onSelectTargetRole?: (role: TargetRole) => void;
  onOpenCardModal: () => void;
  onRefreshSync: () => void;
  isSyncing: boolean;
  theme: 'dark' | 'light';
  onToggleTheme: () => void;
  currentUser: UserSummary | null;
  onOpenLoginModal: () => void;
  workspaceEdition?: WorkspaceEdition;
  onToggleWorkspaceEdition?: () => void;
}

export const TopHeader: React.FC<TopHeaderProps> = ({
  portalMode = 'trainee',
  onOpenCardModal,
  onRefreshSync,
  isSyncing,
  theme,
  onToggleTheme,
  currentUser,
  onOpenLoginModal,
  workspaceEdition = 'full',
  onToggleWorkspaceEdition,
}) => {
  return (
    <header
      className={`h-14 border-b px-6 flex items-center justify-between sticky top-0 z-20 shadow-sm transition-colors duration-300 ${
        theme === 'light' ? 'bg-white border-slate-200' : 'bg-[#0A0A0A] border-white/10'
      }`}
    >
      <div className="flex items-center gap-2">
        {onToggleWorkspaceEdition && (
          <button
            type="button"
            onClick={onToggleWorkspaceEdition}
            className={`px-2.5 py-1 rounded-lg border text-[11px] font-mono font-semibold transition-colors cursor-pointer ${
              workspaceEdition === 'corporate'
                ? 'border-emerald-500/40 bg-emerald-500/15 text-emerald-300'
                : 'border-white/10 bg-[#141414] text-neutral-300 hover:text-white'
            }`}
          >
            {workspaceEdition === 'corporate' ? 'B2B Corporate Mode' : 'Full PBL Mode'}
          </button>
        )}
      </div>

      <div className="flex items-center gap-2.5">
        <button
          onClick={onRefreshSync}
          disabled={isSyncing}
          className="flex items-center gap-1.5 px-3 py-1.5 rounded-xl text-xs bg-[#141414] hover:bg-[#1E1E1E] border border-white/10 text-neutral-300 hover:text-[#F8FAFC] transition-colors cursor-pointer"
          title="Refresh SkillLoop data"
        >
          <RefreshCw className={`w-3.5 h-3.5 text-[#38BDF8] ${isSyncing ? 'animate-spin' : ''}`} />
          <span className="hidden md:inline font-mono text-[11px]">{isSyncing ? 'Refreshing...' : 'Refresh Data'}</span>
        </button>

        <button
          type="button"
          onClick={onToggleTheme}
          className="flex items-center gap-1.5 px-3 py-1.5 rounded-xl text-xs bg-[#141414] hover:bg-[#1E1E1E] border border-white/10 text-neutral-300 hover:text-[#F8FAFC] transition-colors shadow-sm cursor-pointer group"
          title={`Switch to ${theme === 'dark' ? 'Light' : 'Dark'} Mode`}
          aria-label={`Toggle to ${theme === 'dark' ? 'light' : 'dark'} mode`}
        >
          {theme === 'dark' ? (
            <>
              <Sun className="w-3.5 h-3.5 text-[#38BDF8] transition-transform group-hover:rotate-45" />
              <span className="hidden sm:inline font-mono text-[11px]">Light Mode</span>
            </>
          ) : (
            <>
              <Moon className="w-3.5 h-3.5 text-[#0284C7] transition-transform group-hover:-rotate-12" />
              <span className="hidden sm:inline font-mono text-[11px]">Dark Mode</span>
            </>
          )}
        </button>

        <button
          onClick={onOpenLoginModal}
          className={`flex items-center gap-1.5 px-3 py-1.5 rounded-xl text-xs font-medium border transition-colors cursor-pointer ${
            currentUser
              ? 'bg-sky-500/15 border-sky-500/40 text-sky-300 hover:bg-sky-500/25'
              : 'bg-[#141414] hover:bg-[#1E1E1E] border-white/10 text-neutral-300 hover:text-white'
          }`}
          title={currentUser ? `Logged in as ${currentUser.fullName} (${currentUser.role})` : 'Sign in to your SkillLoop account'}
        >
          {currentUser ? (
            <>
              <ShieldCheck className="w-3.5 h-3.5 text-sky-400" />
              <span className="font-medium text-white max-w-[120px] truncate">{currentUser.fullName}</span>
              <span className="text-[10px] px-1.5 py-0.2 rounded bg-sky-500/20 text-sky-300 border border-sky-500/30">
                {currentUser.role}
              </span>
            </>
          ) : (
            <>
              <UserIcon className="w-3.5 h-3.5 text-[#38BDF8]" />
              <span>Sign In</span>
            </>
          )}
        </button>

        {portalMode === 'trainee' && (
          <button
            onClick={onOpenCardModal}
            className="flex items-center gap-1.5 px-3.5 py-1.5 rounded-xl text-xs font-semibold bg-[#2cbb5d] hover:bg-[#22a450] text-[#050505] transition-colors shadow-sm shadow-[#2cbb5d]/20 cursor-pointer"
          >
            <Share2 className="w-3.5 h-3.5" />
            <span className="hidden sm:inline">Share Card</span>
          </button>
        )}
      </div>
    </header>
  );
};