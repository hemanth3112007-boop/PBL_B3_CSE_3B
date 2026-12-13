import React, { useState } from 'react';
import {
  AlertCircle,
  ArrowLeft,
  ArrowRight,
  Lock,
  Mail,
  Moon,
  Shield,
  Sun,
  User,
  UserPlus,
} from 'lucide-react';
import { AuthService } from '../services/modules';
import { ApiRequestError, UserSummary } from '../types/api';

interface SignInPageProps {
  theme: 'dark' | 'light';
  onToggleTheme: () => void;
  onBackToCampus: () => void;
  onSignInSuccess: (user: UserSummary) => void;
}

const DEMO_PROFILES = [
  {
    name: 'Dhanush CS',
    roleLabel: 'Trainee Demo (Pre-seeded)',
    username: 'dhanush',
    password: 'trainee123',
    accent: 'text-amber-400',
  },
  {
    name: 'Hemanth V',
    roleLabel: 'Lead Analyst (Admin)',
    username: 'hemanth',
    password: 'hemanth123',
    accent: 'text-sky-400',
  },
  {
    name: 'Administrator',
    roleLabel: 'System Admin',
    username: 'admin',
    password: 'admin123',
    accent: 'text-emerald-400',
  },
  {
    name: 'TCS Talent',
    roleLabel: 'Employer / Recruiter',
    username: 'tcs_recruiter',
    password: 'employer123',
    accent: 'text-purple-400',
  },
];

export const SignInPage: React.FC<SignInPageProps> = ({
  theme,
  onToggleTheme,
  onBackToCampus,
  onSignInSuccess,
}) => {
  const [mode, setMode] = useState<'login' | 'register'>('login');
  const [fullName, setFullName] = useState('');
  const [email, setEmail] = useState('');
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setErrorMessage(null);
    setIsSubmitting(true);

    try {
      if (mode === 'register') {
        const regRes = await AuthService.register({
          fullName: fullName.trim(),
          email: email.trim(),
          username: username.trim(),
          password,
        });
        if (!regRes?.token) {
          setErrorMessage('Registration failed. Please check your details.');
          return;
        }
      } else {
        const loginRes = await AuthService.login({
          username: username.trim(),
          password,
        });
        if (!loginRes?.token) {
          setErrorMessage('Authentication failed. Please verify your credentials.');
          return;
        }
      }
      const profile = await AuthService.getProfile();
      onSignInSuccess(profile);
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

  const handleQuickFill = (demoUser: string, demoPass: string) => {
    setMode('login');
    setUsername(demoUser);
    setPassword(demoPass);
    setErrorMessage(null);
  };

  return (
    <div className="w-full min-h-screen bg-[var(--bg-primary)] text-[var(--text-primary)] px-6 sm:px-9 py-6 sm:py-10 flex flex-col justify-between transition-colors duration-200">
      {/* Top Bar */}
      <div className="max-w-5xl w-full mx-auto flex items-center justify-between gap-4">
        <button
          type="button"
          onClick={onBackToCampus}
          className="flex items-center gap-2 px-3 py-1.5 rounded-xl text-xs font-mono bg-[#0A0A0A] hover:bg-[#141414] border border-white/10 text-[#CBD5E1] hover:text-[#F8FAFC] transition-colors cursor-pointer"
        >
          <ArrowLeft className="w-3.5 h-3.5 text-[#38BDF8]" />
          <span>Back to 3D Campus</span>
        </button>

        <div className="flex items-center gap-2.5">
          <span className="hidden sm:inline-block font-bold text-sm tracking-tight text-[#F8FAFC]">
            SkillLoop AI
          </span>
          <button
            type="button"
            onClick={onToggleTheme}
            className="flex items-center gap-1.5 px-3 py-1.5 rounded-xl text-xs bg-[#0A0A0A] hover:bg-[#141414] border border-white/10 text-[#CBD5E1] hover:text-[#F8FAFC] transition-colors cursor-pointer"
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
        {/* Left Panel: Platform Overview + 4 Demo Profiles */}
        <div className="lg:col-span-5 bg-[#0A0A0A] border border-white/10 rounded-2xl p-6 flex flex-col justify-between shadow-2xl space-y-6">
          <div>
            <div className="inline-flex items-center gap-2 px-2.5 py-1 rounded-lg bg-sky-500/10 border border-sky-500/25 text-sky-400 text-[11px] font-mono uppercase tracking-wider">
              <Shield className="w-3.5 h-3.5" />
              <span>SkillLoop AI Portal</span>
            </div>
            <h1 className="text-2xl font-bold text-[#F8FAFC] mt-4 tracking-tight">
              Employment Outcomes &amp; Skill-Gap Intelligence
            </h1>
            <p className="text-sm text-neutral-400 mt-2 leading-relaxed">
              Sign in with a demo profile, or create a fresh Trainee account starting at <span className="text-neutral-200 font-medium">0% readiness</span> that builds automatically when you upload your resume.
            </p>
          </div>

          {(import.meta.env.DEV || import.meta.env.VITE_ENABLE_DEMO_LOGIN === 'true') && (
          <div className="pt-4 border-t border-white/10">
            <p className="text-[11px] text-neutral-400 mb-2.5 font-mono uppercase tracking-wider">
              1-Click Demo Profiles
            </p>
            <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-1 gap-2 text-xs">
              {DEMO_PROFILES.map((demo) => (
                <button
                  key={demo.username}
                  type="button"
                  onClick={() => handleQuickFill(demo.username, demo.password)}
                  className="p-2.5 rounded-xl bg-[#141414] hover:bg-[#1C1C1C] border border-white/10 text-left transition-colors flex items-center justify-between cursor-pointer"
                >
                  <div>
                    <div className={`font-semibold ${demo.accent}`}>{demo.name}</div>
                    <div className="text-[11px] text-neutral-400">{demo.roleLabel}</div>
                  </div>
                  <span className="text-[10px] font-mono text-neutral-500">@{demo.username}</span>
                </button>
              ))}
            </div>
          </div>
          )}
        </div>

        {/* Right Panel: Sign In / New User Registration Form */}
        <div className="lg:col-span-7 bg-[#0A0A0A] border border-white/10 rounded-2xl p-6 sm:p-8 flex flex-col justify-center shadow-2xl">
          <div className="grid grid-cols-1 lg:grid-cols-2 gap-1.5 p-1 rounded-xl bg-[#141414] border border-white/10 mb-6 text-xs">
            <button
              type="button"
              onClick={() => {
                setMode('login');
                setErrorMessage(null);
              }}
              className={`py-2 rounded-lg font-semibold transition-colors cursor-pointer ${
                mode === 'login' ? 'bg-sky-500 text-black' : 'text-neutral-400 hover:text-white'
              }`}
            >
              Sign In
            </button>
            <button
              type="button"
              onClick={() => {
                setMode('register');
                setErrorMessage(null);
              }}
              className={`py-2 rounded-lg font-semibold transition-colors flex items-center justify-center gap-1.5 cursor-pointer ${
                mode === 'register' ? 'bg-emerald-500 text-black' : 'text-neutral-400 hover:text-white'
              }`}
            >
              <UserPlus className="w-3.5 h-3.5" />
              <span>New User (Register)</span>
            </button>
          </div>

          <h2 className="text-xl font-bold text-[#F8FAFC]">
            {mode === 'register' ? 'Create Your Fresh Trainee Account' : 'Sign In to Your Workspace'}
          </h2>
          <p className="text-xs text-neutral-400 mt-1 mb-5">
            {mode === 'register'
              ? 'Starts with a clean blank-slate profile until you upload your resume.'
              : 'Trainees open the Trainee Portal; Staff & Admins open the Administrator Portal.'}
          </p>

          {errorMessage && (
            <div className="mb-4 p-3 rounded-xl bg-red-500/10 border border-red-500/30 text-red-300 text-xs flex items-center gap-2">
              <AlertCircle className="w-4 h-4 flex-shrink-0" />
              <span>{errorMessage}</span>
            </div>
          )}

          <form onSubmit={handleSubmit} className="space-y-4">
            {mode === 'register' && (
              <div className="grid grid-cols-1 sm:grid-cols-1 lg:grid-cols-2 gap-4">
                <div>
                  <label className="block text-xs font-medium text-neutral-300 mb-1.5">Full Name</label>
                  <input
                    type="text"
                    required
                    value={fullName}
                    onChange={(e) => setFullName(e.target.value)}
                    placeholder="e.g. Aarav Sharma"
                    className="w-full bg-[#141414] border border-white/10 rounded-xl px-3.5 py-2.5 text-sm text-white placeholder-neutral-500 focus:outline-none focus:border-sky-500/60"
                  />
                </div>
                <div>
                  <label className="block text-xs font-medium text-neutral-300 mb-1.5">Email</label>
                  <div className="relative">
                    <Mail className="w-4 h-4 text-neutral-500 absolute left-3 top-3" />
                    <input
                      type="email"
                      required
                      value={email}
                      onChange={(e) => setEmail(e.target.value)}
                      placeholder="you@example.com"
                      className="w-full bg-[#141414] border border-white/10 rounded-xl pl-9 pr-3 py-2.5 text-sm text-white placeholder-neutral-500 focus:outline-none focus:border-sky-500/60"
                    />
                  </div>
                </div>
              </div>
            )}

            <div>
              <label className="block text-xs font-medium text-neutral-300 mb-1.5">
                {mode === 'register' ? 'Username' : 'Username or Email'}
              </label>
              <div className="relative">
                <User className="w-4 h-4 text-neutral-500 absolute left-3 top-3" />
                <input
                  type="text"
                  required
                  value={username}
                  onChange={(e) => setUsername(e.target.value)}
                  placeholder={mode === 'register' ? 'Choose a username' : 'e.g. dhanush or admin'}
                  className="w-full bg-[#141414] border border-white/10 rounded-xl pl-9 pr-3 py-2.5 text-sm text-white placeholder-neutral-500 focus:outline-none focus:border-sky-500/60"
                />
              </div>
            </div>

            <div>
              <label className="block text-xs font-medium text-neutral-300 mb-1.5">Password</label>
              <div className="relative">
                <Lock className="w-4 h-4 text-neutral-500 absolute left-3 top-3" />
                <input
                  type="password"
                  required
                  minLength={mode === 'register' ? 6 : 1}
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  placeholder={mode === 'register' ? 'Minimum 6 characters' : 'Enter password'}
                  className="w-full bg-[#141414] border border-white/10 rounded-xl pl-9 pr-3 py-2.5 text-sm text-white placeholder-neutral-500 focus:outline-none focus:border-sky-500/60"
                />
              </div>
            </div>

            <button
              type="submit"
              disabled={isSubmitting}
              className="w-full py-3 rounded-xl font-semibold bg-sky-500 hover:bg-sky-400 text-black transition-colors disabled:opacity-50 text-sm flex items-center justify-center gap-2 cursor-pointer"
            >
              <span>
                {isSubmitting
                  ? mode === 'register'
                    ? 'Creating Fresh Profile…'
                    : 'Signing In…'
                  : mode === 'register'
                  ? 'Create Blank Profile & Enter Portal'
                  : 'Sign In & Enter Portal'}
              </span>
              <ArrowRight className="w-4 h-4" />
            </button>
          </form>
        </div>
      </div>

      <div className="max-w-5xl w-full mx-auto text-center text-[11px] font-mono text-neutral-500">
        SkillLoop AI · Group B3 · DSATM Bengaluru
      </div>
    </div>
  );
};
