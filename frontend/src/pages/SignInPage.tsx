import React, { useState } from 'react';
import {
  ArrowLeft,
  ArrowRight,
  Eye,
  EyeOff,
  Lock,
  Mail,
  Moon,
  Sun,
} from 'lucide-react';
import { DeveloperProfile } from '../data/mockProfiles';
import { AuthService } from '../services/modules';
import { ApiRequestError } from '../types/api';

interface SignInPageProps {
  profile: DeveloperProfile;
  theme: 'dark' | 'light';
  onToggleTheme: () => void;
  onBackToCampus: () => void;
  onSignInSuccess: (emailOrHandle: string) => void;
}

export const SignInPage: React.FC<SignInPageProps> = ({
  profile,
  theme,
  onToggleTheme,
  onBackToCampus,
  onSignInSuccess,
}) => {
  const [identifier, setIdentifier] = useState<string>(`${profile.handle}@deltaspec.dev`);
  const [password, setPassword] = useState<string>('DeltaSpec#2026');
  const [showPassword, setShowPassword] = useState<boolean>(false);
  const [rememberSession, setRememberSession] = useState<boolean>(true);
  const [isSubmitting, setIsSubmitting] = useState<boolean>(false);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setErrorMessage(null);

    const trimmedId = identifier.trim();
    if (!trimmedId) {
      setErrorMessage('Please enter your handle or email address.');
      return;
    }
    if (!password.trim() || password.trim().length < 4) {
      setErrorMessage('Please enter a password (at least 4 characters).');
      return;
    }

    setIsSubmitting(true);
    try {
      await AuthService.login({
        username: trimmedId,
        password,
      });
      if (!rememberSession && typeof window !== 'undefined') {
        localStorage.removeItem('auth_token');
      }
      onSignInSuccess(trimmedId);
    } catch (err: unknown) {
      if (err instanceof ApiRequestError) {
        setErrorMessage(err.message);
      } else {
        setErrorMessage('Unable to verify credentials right now. Please try again.');
      }
    } finally {
      setIsSubmitting(false);
    }
  };

  const handleUseDemoAccount = () => {
    setIdentifier(`${profile.handle}@deltaspec.dev`);
    setPassword('DeltaSpec#2026');
    setErrorMessage(null);
  };

  return (
    <div className="w-full min-h-screen bg-[var(--bg-primary)] text-[var(--text-primary)] px-6 sm:px-9 py-6 sm:py-10 flex flex-col justify-between transition-colors duration-200">
      {/* Top Minimal Bar */}
      <div className="max-w-5xl w-full mx-auto flex items-center justify-between gap-4">
        <button
          type="button"
          onClick={onBackToCampus}
          className="flex items-center gap-2 px-3 py-1.5 rounded-xl text-xs font-mono bg-[#0A0A0A] hover:bg-[#141414] border border-white/10 text-[#CBD5E1] hover:text-[#F8FAFC] transition-colors cursor-pointer"
        >
          <ArrowLeft className="w-3.5 h-3.5 text-[#38BDF8]" />
          <span>Back to Tech Park Campus</span>
        </button>

        <div className="flex items-center gap-2.5">
          <span className="hidden sm:inline-block font-bold text-sm tracking-tight text-[#F8FAFC]">
            DeltaSpec
          </span>
          <button
            type="button"
            onClick={onToggleTheme}
            className="flex items-center gap-1.5 px-3 py-1.5 rounded-xl text-xs bg-[#0A0A0A] hover:bg-[#141414] border border-white/10 text-[#CBD5E1] hover:text-[#F8FAFC] transition-colors cursor-pointer"
            title={`Switch to ${theme === 'light' ? 'Nocturnal (Dark)' : 'Daylight (Light)'} Mode`}
          >
            {theme === 'light' ? (
              <>
                <Sun className="w-3.5 h-3.5 text-[#38BDF8]" />
                <span className="font-mono text-[11px] font-semibold">Daylight</span>
              </>
            ) : (
              <>
                <Moon className="w-3.5 h-3.5 text-[#38BDF8]" />
                <span className="font-mono text-[11px] font-semibold">Nocturnal</span>
              </>
            )}
          </button>
        </div>
      </div>

      {/* Centered Auth Workspace Gate */}
      <div className="max-w-5xl w-full mx-auto my-auto py-8 grid grid-cols-1 lg:grid-cols-12 gap-6 items-stretch">
        {/* LEFT PANEL (5 cols): Brand Intro */}
        <div className="lg:col-span-5 bg-[#0A0A0A] border border-white/10 rounded-2xl p-6 flex flex-col justify-center shadow-2xl">
          <div>
            <h1 className="text-xl sm:text-2xl font-bold text-[#F8FAFC] tracking-tight">
              Unlock Your Engineering Telemetry
            </h1>
            <p className="text-xs text-[#94A3B8] mt-1.5 leading-relaxed">
              Sign in to inspect your verified coding heatmap, 6-axis hiring bar audit, bridge sheet roadmap, and recruiter verification card.
            </p>
          </div>
        </div>

        {/* RIGHT PANEL (7 cols): Sign-In Form */}
        <div className="lg:col-span-7 bg-[#0A0A0A] border border-white/10 rounded-2xl p-6 sm:p-8 flex flex-col justify-between shadow-2xl">
          <div className="space-y-6">
            <div className="flex flex-wrap items-start justify-between gap-3 border-b border-white/10 pb-4">
              <div>
                <h2 className="text-lg sm:text-xl font-bold text-[#F8FAFC] tracking-tight">
                  Sign in to Portfolio
                </h2>
                <p className="text-xs text-[#94A3B8] mt-1">
                  Enter your DeltaSpec candidate credentials to continue into the workspace.
                </p>
              </div>

              <button
                type="button"
                onClick={handleUseDemoAccount}
                className="px-2.5 py-1.5 rounded-lg text-[11px] font-mono bg-[#141414] hover:bg-[#1E1E1E] border border-white/10 text-[#38BDF8] transition-colors cursor-pointer"
              >
                Fill Demo Account
              </button>
            </div>

            <form onSubmit={handleSubmit} className="space-y-4">
              {/* Email / Handle Input */}
              <div className="space-y-1.5">
                <label
                  htmlFor="signin-identifier"
                  className="block text-[11px] font-mono uppercase tracking-wider text-[#94A3B8] font-semibold"
                >
                  Email or Developer Handle
                </label>
                <div className="relative">
                  <Mail className="w-4 h-4 text-[#71717A] absolute left-3.5 top-1/2 -translate-y-1/2 pointer-events-none" />
                  <input
                    id="signin-identifier"
                    type="text"
                    value={identifier}
                    onChange={(e) => setIdentifier(e.target.value)}
                    placeholder="arjun_sys@deltaspec.dev"
                    autoComplete="username"
                    className="w-full pl-10 pr-4 py-2.5 rounded-xl bg-[#121212] border border-white/10 text-xs sm:text-sm font-mono text-[#F8FAFC] placeholder:text-[#64748B] focus:outline-none focus:border-[#38BDF8] transition-colors"
                  />
                </div>
              </div>

              {/* Password Input */}
              <div className="space-y-1.5">
                <label
                  htmlFor="signin-password"
                  className="block text-[11px] font-mono uppercase tracking-wider text-[#94A3B8] font-semibold"
                >
                  Workspace Passkey
                </label>
                <div className="relative">
                  <Lock className="w-4 h-4 text-[#71717A] absolute left-3.5 top-1/2 -translate-y-1/2 pointer-events-none" />
                  <input
                    id="signin-password"
                    type={showPassword ? 'text' : 'password'}
                    value={password}
                    onChange={(e) => setPassword(e.target.value)}
                    placeholder="Enter your passkey"
                    autoComplete="current-password"
                    className="w-full pl-10 pr-10 py-2.5 rounded-xl bg-[#121212] border border-white/10 text-xs sm:text-sm font-mono text-[#F8FAFC] placeholder:text-[#64748B] focus:outline-none focus:border-[#38BDF8] transition-colors"
                  />
                  <button
                    type="button"
                    onClick={() => setShowPassword(!showPassword)}
                    className="absolute right-3 top-1/2 -translate-y-1/2 text-[#71717A] hover:text-[#38BDF8] transition-colors cursor-pointer"
                    aria-label={showPassword ? 'Hide passkey' : 'Show passkey'}
                  >
                    {showPassword ? <EyeOff className="w-4 h-4" /> : <Eye className="w-4 h-4" />}
                  </button>
                </div>
              </div>

              {/* Session Option */}
              <div className="flex items-center justify-between pt-1">
                <label className="flex items-center gap-2 text-xs text-[#94A3B8] cursor-pointer select-none">
                  <input
                    type="checkbox"
                    checked={rememberSession}
                    onChange={(e) => setRememberSession(e.target.checked)}
                    className="rounded border-white/20 bg-[#121212] accent-[#38BDF8] cursor-pointer"
                  />
                  <span>Keep session active across campus views</span>
                </label>
              </div>

              {/* Error Alert */}
              {errorMessage && (
                <div className="p-3 rounded-xl bg-[#140D0D] border border-rose-500/30 text-xs font-mono text-rose-400">
                  {errorMessage}
                </div>
              )}

              {/* Submit Button */}
              <div className="pt-2">
                <button
                  type="submit"
                  disabled={isSubmitting}
                  className="w-full py-3 px-4 rounded-xl text-xs sm:text-sm font-semibold bg-[#38BDF8] hover:bg-[#0EA5E9] disabled:opacity-60 text-[#050505] flex items-center justify-center gap-2 transition-colors shadow-lg shadow-[#38BDF8]/20 cursor-pointer"
                >
                  <span>{isSubmitting ? 'Verifying Credentials...' : 'Sign In & Enter Portfolio'}</span>
                  <ArrowRight className="w-4 h-4" />
                </button>
              </div>
            </form>
          </div>

          <div className="mt-6 pt-4 border-t border-white/10 flex flex-wrap items-center justify-end gap-2 text-[11px] font-mono text-[#64748B]">
            <span>Demo credentials pre-filled for instant access</span>
          </div>
        </div>
      </div>

      {/* Subtle Bottom Attribution */}
      <div className="max-w-5xl w-full mx-auto text-center text-[11px] font-mono text-[#64748B]">
        DeltaSpec // Systems Code &amp; Enterprise Campus Telemetry
      </div>
    </div>
  );
};
