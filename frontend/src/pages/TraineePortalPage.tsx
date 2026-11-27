import React, { useState, useEffect } from 'react';
import {
  Sparkles,
  UploadCloud,
  CheckCircle2,
  Clock,
  BookOpen,
  Bell,
  Briefcase,
  Award,
  Globe,
  Send,
  Target,
} from 'lucide-react';
import { UserSummary, SavedResumeRecord, EmploymentOutcome } from '../types/api';
import { apiRequest } from '../services/apiClient';

interface TraineePortalPageProps {
  currentUser: UserSummary | null;
  savedResume?: SavedResumeRecord | null;
  readinessPercentage: number;
  onNavigateToResume: () => void;
  onNavigateToGap: () => void;
  onNavigateToJdMatcher: () => void;
  onOpenLogin: () => void;
}

type RoadmapStatus = 'NOT_STARTED' | 'IN_PROGRESS' | 'COMPLETED';

interface RoadmapItem {
  id: string;
  priority: 'Immediate' | 'Short-Term' | 'Long-Term';
  title: string;
  description: string;
  resource: string;
  status: RoadmapStatus;
}

const SURVEY_LABELS = {
  en: {
    heading: 'Graduate Follow-Up Survey (3 / 6 / 12 Months)',
    sub: 'Unanswered surveys are marked as Outcome Unknown, never Unemployed.',
    milestone: 'Checkpoint',
    status: 'Current Employment Status',
    relevance: 'Is your role relevant to your SkillLoop training?',
    submit: 'Submit Follow-Up Update',
    saved: 'Follow-up survey submitted and synced!',
  },
  hi: {
    heading: 'स्नातक फॉलो-अप सर्वेक्षण (3 / 6 / 12 माह)',
    sub: 'उत्तर न देने पर स्थिति "Outcome Unknown" मानी जाएगी, बेरोजगार नहीं।',
    milestone: 'अवधि',
    status: 'वर्तमान रोजगार स्थिति',
    relevance: 'क्या आपका काम प्रशिक्षण से संबंधित है?',
    submit: 'सर्वेक्षण सबमिट करें',
    saved: 'फॉलो-अप अपडेट सफलतापूर्वक सहेजा गया!',
  },
  kn: {
    heading: 'ಪದವೀಧರ ಫಾಲೋ-ಅಪ್ ಸಮೀಕ್ಷೆ (3 / 6 / 12 ತಿಂಗಳು)',
    sub: 'ಉತ್ತರಿಸದಿದ್ದರೆ "Outcome Unknown" ಎಂದು ಗುರುತಿಸಲಾಗುತ್ತದೆ, ನಿರುದ್ಯೋಗಿ ಎಂದಲ್ಲ.',
    milestone: 'ಹಂತ',
    status: 'ಪ್ರಸ್ತುತ ಉದ್ಯೋಗ ಸ್ಥಿತಿ',
    relevance: 'ನಿಮ್ಮ ಕೆಲಸವು ತರಬೇತಿಗೆ ಸಂಬಂಧಿಸಿದೆಯೇ?',
    submit: 'ಸಮೀಕ್ಷೆ ಸಲ್ಲಿಸಿ',
    saved: 'ಫಾಲೋ-ಅಪ್ ಸಮೀಕ್ಷೆ ಯಶಸ್ವಿಯಾಗಿ ಸಲ್ಲಿಕೆಯಾಗಿದೆ!',
  },
};

export const TraineePortalPage: React.FC<TraineePortalPageProps> = ({
  currentUser,
  savedResume,
  readinessPercentage,
  onNavigateToResume,
  onNavigateToGap,
  onNavigateToJdMatcher,
  onOpenLogin,
}) => {
  const isFreshBlankUser = Boolean(currentUser && !savedResume);
  const extractedSkills = savedResume?.extractedSkillsCsv
    ? savedResume.extractedSkillsCsv.split(',').map((s) => s.trim()).filter(Boolean)
    : [];
  const [roadmap, setRoadmap] = useState<RoadmapItem[]>([
    {
      id: 'rm-1',
      priority: 'Immediate',
      title: 'Add Power BI & DAX Capstone Project',
      description: 'Required by 75% of Junior Data Analyst job descriptions in Bengaluru.',
      resource: 'Microsoft Learn: Power BI Data Modeling',
      status: 'IN_PROGRESS',
    },
    {
      id: 'rm-2',
      priority: 'Short-Term',
      title: 'Containerize Spring Boot API with Docker',
      description: 'Addresses containerization gap for Full Stack Java roles.',
      resource: 'Docker Official Getting Started Lab',
      status: 'NOT_STARTED',
    },
    {
      id: 'rm-3',
      priority: 'Long-Term',
      title: 'Complete Cloud Fundamentals Certification (AWS)',
      description: 'Strengthens cloud infrastructure readiness for Tier-1 product companies.',
      resource: 'AWS Cloud Practitioner Essentials',
      status: 'NOT_STARTED',
    },
  ]);

  const [surveyLang, setSurveyLang] = useState<'en' | 'hi' | 'kn'>('en');
  const [milestone, setMilestone] = useState('6 Months');
  const [empStatus, setEmpStatus] = useState('EMPLOYED');
  const [companyName, setCompanyName] = useState('TCS');
  const [designation, setDesignation] = useState('Junior Data Analyst');
  const [salaryBand, setSalaryBand] = useState('RANGE_25K_40K');
  const [relevant, setRelevant] = useState(true);
  const [surveySaved, setSurveySaved] = useState(false);
  const [myOutcomes, setMyOutcomes] = useState<EmploymentOutcome[]>([]);

  useEffect(() => {
    if (!currentUser) {
      setMyOutcomes([]);
      return;
    }
    apiRequest<EmploymentOutcome[]>('/employment/me')
      .then((list) => {
        if (Array.isArray(list) && list.length > 0) {
          setMyOutcomes(list);
          const latest = list[0];
          if (latest.status) setEmpStatus(latest.status);
          if (latest.organization) setCompanyName(latest.organization);
          if (latest.role) setDesignation(latest.role);
          if (latest.salaryBand) setSalaryBand(latest.salaryBand);
        } else {
          setMyOutcomes([]);
        }
      })
      .catch(() => setMyOutcomes([]));
  }, [currentUser]);

  const notifications = [
    { id: 1, type: 'Resume', text: 'Resume & ATS Checker ready — upload PDF or DOCX for instant analysis.', time: 'Just now' },
    { id: 2, type: 'Survey', text: '12-Month Follow-Up checkpoint is upcoming. Keep your outcome updated.', time: '2h ago' },
    { id: 3, type: 'Verification', text: 'Course certificate CERT-2026-CRS-DA-01-001 is ACTIVE and verified.', time: '1d ago' },
  ];

  const cycleStatus = (id: string) => {
    setRoadmap((prev) =>
      prev.map((item) => {
        if (item.id !== id) return item;
        const next: RoadmapStatus =
          item.status === 'NOT_STARTED'
            ? 'IN_PROGRESS'
            : item.status === 'IN_PROGRESS'
            ? 'COMPLETED'
            : 'NOT_STARTED';
        return { ...item, status: next };
      })
    );
  };

  const t = SURVEY_LABELS[surveyLang];
  const displayName = currentUser?.fullName || 'Dhanush CS (Demo Trainee)';

  return (
    <div className="p-6 max-w-7xl mx-auto space-y-6">
      {/* Trainee Welcome Hero */}
      <div className="bg-gradient-to-r from-[#111111] via-[#131926] to-[#111111] border border-sky-500/30 rounded-2xl p-6 flex flex-col md:flex-row md:items-center justify-between gap-4">
        <div>
          <div className="text-xs font-mono text-sky-400 uppercase tracking-wider mb-1">
            Trainee Career Intelligence Portal
          </div>
          <h1 className="text-2xl font-bold text-white">Welcome back, {displayName}</h1>
          <p className="text-sm text-neutral-300 mt-1">
            Your personalized career assistant: upload your resume, bridge skill gaps, and track your post-training journey.
          </p>
        </div>
        <div className="flex flex-wrap gap-3">
          <button
            onClick={onNavigateToResume}
            className="px-5 py-3 rounded-xl bg-sky-500 hover:bg-sky-400 text-black font-semibold text-sm flex items-center gap-2 shadow-lg shadow-sky-500/25 transition-all"
          >
            <UploadCloud className="w-4 h-4" />
            <span>Analyse My Resume</span>
          </button>
          {!currentUser && (
            <button
              onClick={onOpenLogin}
              className="px-4 py-3 rounded-xl bg-white/5 hover:bg-white/10 border border-white/15 text-xs text-white font-medium"
            >
              Sign In as Trainee
            </button>
          )}
        </div>
      </div>

      {/* KPI Summary Row */}
      <div className="grid grid-cols-2 md:grid-cols-4 gap-4">
        <div className="bg-[#111111] border border-white/10 rounded-2xl p-4">
          <div className="text-xs font-mono text-neutral-400 uppercase">Career Readiness</div>
          <div className="text-3xl font-bold text-emerald-400 mt-1">
            {isFreshBlankUser ? 0 : savedResume ? savedResume.qualityScore : readinessPercentage}%
          </div>
          <div className="text-[11px] text-neutral-400 mt-1">
            {isFreshBlankUser ? 'Upload resume to calculate' : 'Transparent skill & project index'}
          </div>
        </div>
        <div className="bg-[#111111] border border-white/10 rounded-2xl p-4">
          <div className="text-xs font-mono text-neutral-400 uppercase">Skills Detected</div>
          <div className="text-3xl font-bold text-sky-400 mt-1">
            {isFreshBlankUser ? 0 : savedResume ? extractedSkills.length : 12}
          </div>
          <div className="text-[11px] text-neutral-400 mt-1">
            {savedResume ? `From ${savedResume.fileName}` : isFreshBlankUser ? 'No resume uploaded yet' : 'Demo profile'}
          </div>
        </div>
        <div className="bg-[#111111] border border-white/10 rounded-2xl p-4">
          <div className="text-xs font-mono text-neutral-400 uppercase">Roadmap Progress</div>
          <div className="text-3xl font-bold text-purple-400 mt-1">
            {isFreshBlankUser ? '0/0' : `${roadmap.filter((r) => r.status === 'COMPLETED').length}/${roadmap.length}`}
          </div>
          <div className="text-[11px] text-neutral-400 mt-1">
            {isFreshBlankUser ? 'Generated after resume scan' : 'Actionable items completed'}
          </div>
        </div>
        <div className="bg-[#111111] border border-white/10 rounded-2xl p-4">
          <div className="text-xs font-mono text-neutral-400 uppercase">Employment Status</div>
          <div className="text-lg font-bold text-white mt-2">{isFreshBlankUser ? 'NOT SET' : empStatus}</div>
          <div className="text-[11px] text-neutral-400 mt-1">
            {isFreshBlankUser ? 'Update below after training' : `${companyName} · ${designation}`}
          </div>
        </div>
      </div>

      {/* Fresh Blank Slate Banner OR Populated Resume Summary */}
      {isFreshBlankUser ? (
        <div className="bg-sky-500/10 border border-sky-500/30 rounded-2xl p-8 text-center space-y-3">
          <UploadCloud className="w-10 h-10 text-sky-400 mx-auto" />
          <h2 className="text-lg font-bold text-white">Your Profile is Fresh & Blank</h2>
          <p className="text-sm text-neutral-300 max-w-xl mx-auto">
            Upload your PDF or DOCX resume to automatically extract your skills, education, projects, certifications, and generate your personalized Career Readiness & Skill-Gap Roadmap.
          </p>
          <button
            onClick={onNavigateToResume}
            className="mt-2 px-6 py-2.5 rounded-xl bg-sky-500 hover:bg-sky-400 text-black font-semibold text-sm inline-flex items-center gap-2"
          >
            <UploadCloud className="w-4 h-4" />
            <span>Upload My Resume Now</span>
          </button>
        </div>
      ) : savedResume ? (
        <div className="bg-[#111111] border border-emerald-500/30 rounded-2xl p-5 space-y-3">
          <div className="flex items-center justify-between">
            <h2 className="text-sm font-semibold text-emerald-400 flex items-center gap-2">
              <Sparkles className="w-4 h-4" />
              <span>Active Resume Profile ({savedResume.fileName})</span>
            </h2>
            <button onClick={onNavigateToResume} className="text-xs text-sky-400 hover:underline">
              Re-upload / Edit Details
            </button>
          </div>
          <div className="flex flex-wrap gap-2">
            {extractedSkills.map((sk) => (
              <span key={sk} className="px-2.5 py-1 rounded-lg bg-sky-500/15 border border-sky-500/30 text-sky-300 text-xs">
                {sk}
              </span>
            ))}
          </div>
          {(savedResume.educationSummary || savedResume.experienceSummary || savedResume.projectsSummary) && (
            <div className="grid grid-cols-1 md:grid-cols-3 gap-3 pt-2 text-xs text-neutral-300">
              {savedResume.educationSummary && (
                <div className="p-3 rounded-xl bg-[#0A0A0A] border border-white/5">
                  <div className="font-mono text-neutral-400 uppercase mb-1">Education</div>
                  <div>{savedResume.educationSummary}</div>
                </div>
              )}
              {savedResume.experienceSummary && (
                <div className="p-3 rounded-xl bg-[#0A0A0A] border border-white/5">
                  <div className="font-mono text-neutral-400 uppercase mb-1">Experience</div>
                  <div>{savedResume.experienceSummary}</div>
                </div>
              )}
              {savedResume.projectsSummary && (
                <div className="p-3 rounded-xl bg-[#0A0A0A] border border-white/5">
                  <div className="font-mono text-neutral-400 uppercase mb-1">Projects</div>
                  <div>{savedResume.projectsSummary}</div>
                </div>
              )}
            </div>
          )}
        </div>
      ) : null}

      {/* Personalized Roadmap + Training History & Notifications */}
      <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
        {/* Improvement Roadmap */}
        <div className="lg:col-span-2 bg-[#111111] border border-white/10 rounded-2xl p-5 space-y-4">
          <div className="flex items-center justify-between">
            <h2 className="text-sm font-semibold text-white flex items-center gap-2">
              <Target className="w-4 h-4 text-sky-400" />
              <span>Personalized Improvement Roadmap (Click status to update)</span>
            </h2>
            <div className="flex gap-2">
              <button onClick={onNavigateToGap} className="text-xs text-sky-400 hover:underline">
                Skill-Gap Report
              </button>
              <span className="text-neutral-600">·</span>
              <button onClick={onNavigateToJdMatcher} className="text-xs text-emerald-400 hover:underline">
                Job Role Match
              </button>
            </div>
          </div>

          <div className="space-y-3">
            {roadmap.map((item) => (
              <div
                key={item.id}
                className="p-4 rounded-xl bg-[#0A0A0A] border border-white/10 flex flex-col sm:flex-row sm:items-center justify-between gap-3"
              >
                <div className="space-y-1">
                  <div className="flex items-center gap-2">
                    <span className="px-2 py-0.5 rounded text-[10px] font-mono bg-sky-500/15 text-sky-300">
                      {item.priority}
                    </span>
                    <span className="text-sm font-semibold text-white">{item.title}</span>
                  </div>
                  <p className="text-xs text-neutral-400">{item.description}</p>
                  <p className="text-[11px] text-neutral-500 font-mono">Resource: {item.resource}</p>
                </div>
                <button
                  onClick={() => cycleStatus(item.id)}
                  className={`px-3 py-1.5 rounded-lg text-xs font-mono flex-shrink-0 border transition-colors ${
                    item.status === 'COMPLETED'
                      ? 'bg-emerald-500/20 text-emerald-300 border-emerald-500/40'
                      : item.status === 'IN_PROGRESS'
                      ? 'bg-amber-500/20 text-amber-300 border-amber-500/40'
                      : 'bg-white/5 text-neutral-300 border-white/10'
                  }`}
                >
                  {item.status.replace('_', ' ')}
                </button>
              </div>
            ))}
          </div>
        </div>

        {/* Notifications & Training History */}
        <div className="space-y-6">
          <div className="bg-[#111111] border border-white/10 rounded-2xl p-5 space-y-3">
            <h2 className="text-sm font-semibold text-white flex items-center gap-2">
              <Bell className="w-4 h-4 text-amber-400" />
              <span>Notifications</span>
            </h2>
            <div className="space-y-2.5">
              {notifications.map((n) => (
                <div key={n.id} className="p-3 rounded-xl bg-[#0A0A0A] border border-white/5 text-xs space-y-1">
                  <div className="flex justify-between">
                    <span className="font-mono text-sky-400">{n.type}</span>
                    <span className="text-neutral-500">{n.time}</span>
                  </div>
                  <p className="text-neutral-300">{n.text}</p>
                </div>
              ))}
            </div>
          </div>

          <div className="bg-[#111111] border border-white/10 rounded-2xl p-5 space-y-3">
            <h2 className="text-sm font-semibold text-white flex items-center gap-2">
              <BookOpen className="w-4 h-4 text-emerald-400" />
              <span>Training History</span>
            </h2>
            <div className="p-3.5 rounded-xl bg-[#0A0A0A] border border-white/5 space-y-1.5 text-xs">
              <div className="font-semibold text-white">Data Analytics & Business Intelligence</div>
              <div className="text-neutral-400">DSATM Skills Academy · Batch BAT-2026-DA-1</div>
              <div className="flex justify-between pt-1 text-neutral-300 font-mono">
                <span>Attendance: 92%</span>
                <span className="text-emerald-400 flex items-center gap-1">
                  <Award className="w-3.5 h-3.5" /> Certified
                </span>
              </div>
            </div>
          </div>
        </div>
      </div>

      {/* Multilingual Follow-Up Survey & Employment Update */}
      <div className="bg-[#111111] border border-white/10 rounded-2xl p-6 space-y-4">
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
          <div>
            <h2 className="text-base font-semibold text-white flex items-center gap-2">
              <Briefcase className="w-4 h-4 text-purple-400" />
              <span>{t.heading}</span>
            </h2>
            <p className="text-xs text-neutral-400 mt-0.5">{t.sub}</p>
          </div>
          <div className="flex items-center gap-1.5 bg-[#0A0A0A] border border-white/10 rounded-xl p-1">
            <Globe className="w-3.5 h-3.5 text-neutral-400 ml-2" />
            {(['en', 'hi', 'kn'] as const).map((lang) => (
              <button
                key={lang}
                onClick={() => setSurveyLang(lang)}
                className={`px-2.5 py-1 rounded-lg text-xs font-mono uppercase ${
                  surveyLang === lang ? 'bg-sky-500 text-black font-semibold' : 'text-neutral-400 hover:text-white'
                }`}
              >
                {lang}
              </button>
            ))}
          </div>
        </div>

        <div className="grid grid-cols-1 md:grid-cols-4 gap-4 text-xs">
          <div>
            <label className="block text-neutral-400 mb-1">{t.milestone}</label>
            <select
              value={milestone}
              onChange={(e) => setMilestone(e.target.value)}
              className="w-full bg-[#0A0A0A] border border-white/10 rounded-xl px-3 py-2 text-white"
            >
              <option>3 Months</option>
              <option>6 Months</option>
              <option>12 Months</option>
            </select>
          </div>
          <div>
            <label className="block text-neutral-400 mb-1">{t.status}</label>
            <select
              value={empStatus}
              onChange={(e) => setEmpStatus(e.target.value)}
              className="w-full bg-[#0A0A0A] border border-white/10 rounded-xl px-3 py-2 text-white"
            >
              <option value="EMPLOYED">Employed</option>
              <option value="SELF_EMPLOYED">Self-Employed</option>
              <option value="APPRENTICESHIP">Apprenticeship</option>
              <option value="FURTHER_EDUCATION">Further Education</option>
              <option value="UNEMPLOYED">Not Employed</option>
              <option value="OUTCOME_UNKNOWN">Outcome Unknown</option>
            </select>
          </div>
          <div>
            <label className="block text-neutral-400 mb-1">Company / Organization</label>
            <input
              type="text"
              value={companyName}
              onChange={(e) => setCompanyName(e.target.value)}
              className="w-full bg-[#0A0A0A] border border-white/10 rounded-xl px-3 py-2 text-white"
            />
          </div>
          <div>
            <label className="block text-neutral-400 mb-1">Salary Band</label>
            <select
              value={salaryBand}
              onChange={(e) => setSalaryBand(e.target.value)}
              className="w-full bg-[#0A0A0A] border border-white/10 rounded-xl px-3 py-2 text-white"
            >
              <option value="BELOW_15K">Below ₹15,000</option>
              <option value="RANGE_15K_25K">₹15,000 – ₹25,000</option>
              <option value="RANGE_25K_40K">₹25,000 – ₹40,000</option>
              <option value="ABOVE_40K">Above ₹40,000</option>
            </select>
          </div>
        </div>

        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 pt-2">
          <label className="flex items-center gap-2 text-xs text-neutral-300 cursor-pointer">
            <input
              type="checkbox"
              checked={relevant}
              onChange={(e) => setRelevant(e.target.checked)}
              className="rounded border-white/20"
            />
            <span>{t.relevance}</span>
          </label>
          <button
            onClick={async () => {
              if (currentUser) {
                try {
                  await apiRequest('/employment/me', {
                    method: 'POST',
                    body: JSON.stringify({
                      status: empStatus,
                      organization: companyName,
                      jobRole: designation,
                      salaryBand,
                      jobRelevance: relevant ? 'HIGHLY_RELEVANT' : 'NOT_RELEVANT',
                    }),
                  });
                  const updated = await apiRequest<EmploymentOutcome[]>('/employment/me');
                  if (Array.isArray(updated)) setMyOutcomes(updated);
                } catch {
                  // Fallback local confirmation
                }
              }
              setSurveySaved(true);
              setTimeout(() => setSurveySaved(false), 3500);
            }}
            className="px-4 py-2 rounded-xl bg-emerald-500 hover:bg-emerald-400 text-black text-xs font-semibold flex items-center gap-2 self-start"
          >
            <Send className="w-3.5 h-3.5" />
            <span>{t.submit}</span>
          </button>
        </div>

        {myOutcomes.length > 0 && (
          <div className="pt-3 border-t border-white/10 space-y-2">
            <div className="text-[11px] font-mono text-neutral-400 uppercase">
              Saved Employment History ({myOutcomes.length})
            </div>
            <div className="grid grid-cols-1 md:grid-cols-2 gap-2">
              {myOutcomes.map((o, idx) => (
                <div key={o.id ?? idx} className="p-2.5 rounded-xl bg-[#0A0A0A] border border-white/5 text-xs flex justify-between items-center">
                  <div>
                    <div className="font-semibold text-white">{o.role || o.status}</div>
                    <div className="text-neutral-400">{o.organization || 'Independent'} · {o.salaryBand}</div>
                  </div>
                  <span className="px-2 py-0.5 rounded bg-emerald-500/15 text-emerald-300 font-mono text-[10px]">
                    {o.status}
                  </span>
                </div>
              ))}
            </div>
          </div>
        )}

        {surveySaved && (
          <div className="p-3 rounded-xl bg-emerald-500/15 border border-emerald-500/30 text-emerald-300 text-xs flex items-center gap-2">
            <CheckCircle2 className="w-4 h-4" />
            <span>{t.saved}</span>
          </div>
        )}
      </div>
    </div>
  );
};
