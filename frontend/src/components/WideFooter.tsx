import React from 'react';
import { Share2, Sun, Moon, ExternalLink } from 'lucide-react';
import { TargetRole } from '../data/mockProfiles';
import { PageId } from './Sidebar';

export interface WideFooterProps {
  targetRole?: TargetRole;
  targetRoles?: TargetRole[];
  onSelectTargetRole?: (role: TargetRole) => void;
  onOpenCardModal?: () => void;
  onRefreshSync?: () => void;
  isSyncing?: boolean;
  theme?: 'dark' | 'light';
  onToggleTheme?: () => void;
  isSharpenerActive?: boolean;
  onToggleSharpener?: () => void;
  activePage?: PageId;
  onNavigate?: (page: PageId) => void;
  className?: string;
  progressFillRef?: React.RefObject<HTMLDivElement | null>;
  onSeek?: (ratio: number) => void;
  showScrubBar?: boolean;
}

export const WideFooter: React.FC<WideFooterProps> = ({
  onOpenCardModal,
  theme = 'dark',
  onToggleTheme,
  onNavigate,
  className = '',
  progressFillRef,
  onSeek,
  showScrubBar = false,
}) => {
  const isLightMode = theme === 'light';

  return (
    <footer
      className={`w-full select-none transition-all duration-300 relative ${className}`}
      style={{
        backgroundColor: isLightMode ? '#F8FAFC' : '#050505',
        borderTop: isLightMode ? '1px solid #E2E8F0' : '1px solid rgba(255, 255, 255, 0.1)',
      }}
    >
      {showScrubBar && (
        <div
          className="w-full h-1 bg-[#111111] cursor-pointer group relative overflow-hidden transition-all hover:h-1.5"
          onClick={(e) => {
            if (!onSeek) return;
            const rect = e.currentTarget.getBoundingClientRect();
            const ratio = Math.max(0, Math.min(1, (e.clientX - rect.left) / rect.width));
            onSeek(ratio);
          }}
          title="Click along timeline to orbit camera flythrough"
        >
          <div
            ref={progressFillRef}
            className="h-full bg-gradient-to-r from-[#0284C7] via-[#38BDF8] to-[#60A5FA] transition-all"
            style={{ width: '0%' }}
          />
        </div>
      )}

      <div className="h-[3.75rem] px-5 flex items-center justify-between gap-4 text-xs font-sans">
        <div className="flex items-center gap-3 flex-shrink-0">
          <div className="w-6 h-6 rounded-lg bg-[#38BDF8] flex items-center justify-center shadow-md shadow-[#38BDF8]/25">
            <svg className="w-3.5 h-3.5 text-black" viewBox="0 0 24 24" fill="currentColor">
              <path d="M12 2L2 7l10 5 10-5-10-5zM2 17l10 5 10-5M2 12l10 5 10-5" />
            </svg>
          </div>
          <span className={`font-bold text-sm tracking-tight ${isLightMode ? 'text-slate-900' : 'text-[#F8FAFC]'}`}>
            SkillLoop AI
          </span>
          <span className="hidden lg:inline text-[11px] text-[#64748B] font-mono">
            Evidence-Verified Skill Intelligence · Group B3 (DSATM)
          </span>
        </div>

        <div className="hidden md:flex items-center gap-2 text-xs text-[#94A3B8]">
          {onNavigate && (
            <>
              <button type="button" onClick={() => onNavigate('resume-checker')} className="px-2 py-1 rounded-lg hover:text-[#F8FAFC] cursor-pointer">
                Resume &amp; JD Scan
              </button>
              <button type="button" onClick={() => onNavigate('jd-matcher')} className="px-2 py-1 rounded-lg hover:text-[#F8FAFC] cursor-pointer">
                JD Matcher
              </button>
              <button type="button" onClick={() => onNavigate('claims-hub')} className="px-2 py-1 rounded-lg hover:text-[#F8FAFC] cursor-pointer">
                Claims &amp; Defense
              </button>
            </>
          )}
          <a
            href="/swagger-ui.html"
            target="_blank"
            rel="noreferrer"
            className="px-2 py-1 rounded-lg hover:text-[#38BDF8] flex items-center gap-1 transition-colors"
          >
            <span>OpenAPI Docs</span>
            <ExternalLink className="w-3 h-3" />
          </a>
        </div>

        <div className="flex items-center gap-2 flex-shrink-0">
          {onToggleTheme && (
            <button
              type="button"
              onClick={onToggleTheme}
              className="flex items-center gap-1.5 px-2.5 py-1.5 rounded-xl text-xs bg-[#121212] hover:bg-[#181818] border border-white/10 text-[#CBD5E1] hover:text-[#F8FAFC] transition-colors shadow-sm cursor-pointer"
            >
              {isLightMode ? (
                <>
                  <Sun className="w-3.5 h-3.5 text-[#38BDF8]" />
                  <span className="hidden sm:inline font-mono text-[11px]">Daylight</span>
                </>
              ) : (
                <>
                  <Moon className="w-3.5 h-3.5 text-[#38BDF8]" />
                  <span className="hidden sm:inline font-mono text-[11px]">Nocturnal</span>
                </>
              )}
            </button>
          )}

          {onOpenCardModal && (
            <button
              type="button"
              onClick={onOpenCardModal}
              className="flex items-center gap-1.5 px-3 py-1.5 rounded-xl text-xs font-semibold bg-[#38BDF8] hover:bg-[#0284C7] text-black transition-colors shadow-md shadow-[#38BDF8]/20 cursor-pointer"
            >
              <Share2 className="w-3.5 h-3.5" />
              <span className="hidden sm:inline">Share Card</span>
            </button>
          )}
        </div>
      </div>
    </footer>
  );
};