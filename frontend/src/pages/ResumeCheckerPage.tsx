import React, { useState, useEffect, useRef } from 'react';
import {
  UploadCloud,
  FileText,
  CheckCircle2,
  XCircle,
  AlertTriangle,
  Sparkles,
  RefreshCw,
  Briefcase,
  ShieldCheck,
  Trash2,
  ClipboardPaste,
} from 'lucide-react';
import { PrivateExplorationService, SkillsService } from '../services/modules';
import {
  ActiveRoleGapContext,
  MatchLevel,
  JobRequirement,
  ResumeCheckResponse,
  SavedResumeRecord,
  CompanyRoleIntelResult,
  ApiRequestError,
} from '../types/api';
import { SAMPLE_JOB_DESCRIPTIONS } from '../data/mockProfiles';

interface ResumeCheckerPageProps {
  savedResume?: SavedResumeRecord | null;
  onResumeUpdated?: (preserveGap?: boolean) => void;
  onGapAnalyzed?: (context: ActiveRoleGapContext) => void;
}

const SAMPLE_RESUME_TEXT = `AARAV SHARMA
Bengaluru, India | aarav.sharma@email.com | +91 98765 43210 | github.com/aaravsharma

SUMMARY
Computer Science graduate trained in Java, Spring Boot, Python, SQL, and REST API development with hands-on project experience in PostgreSQL, Docker, and React.

TECHNICAL SKILLS
Languages: Java, Python, JavaScript, TypeScript, SQL
Frameworks & Tools: Spring Boot, React, Tailwind CSS, Git, GitHub, Docker, REST API
Data & Analytics: PostgreSQL, MySQL, Excel, Power BI, Data Cleaning

PROJECTS
1. SkillLoop AI — Employment Outcomes & Skill-Gap Platform
   - Built modular REST APIs with Java 21, Spring Boot, PostgreSQL, and JWT authentication.
   - Designed interactive React + TypeScript analytics dashboards.
2. Sales Telemetry Pipeline
   - Automated ETL Pipelines using Python, Pandas, and SQL, visualized in Power BI.

EDUCATION
B.E. in Computer Science & Engineering, DSATM Bengaluru (2023 - 2027)

EXPERIENCE
Software Engineering Intern — CloudWorks India (3 Months)
- Developed backend microservices, wrote unit tests, and collaborated in Agile Scrum sprints.`;

export const ResumeCheckerPage: React.FC<ResumeCheckerPageProps> = ({
  savedResume,
  onResumeUpdated,
  onGapAnalyzed,
}) => {
  const fileInputRef = useRef<HTMLInputElement | null>(null);
  const userChoseTargetRef = useRef(false);
  const [selectedFile, setSelectedFile] = useState<File | null>(null);
  const [resumeText, setResumeText] = useState<string>('');
  const [jobs, setJobs] = useState<JobRequirement[]>([]);
  const [selectedJobId, setSelectedJobId] = useState<string>('custom');
  const [jobDescription, setJobDescription] = useState<string>(SAMPLE_JOB_DESCRIPTIONS[0].text);
  const [isDragging, setIsDragging] = useState(false);
  const [isChecking, setIsChecking] = useState(false);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [result, setResult] = useState<ResumeCheckResponse | null>(null);

  // Live Company + Role Web Fetcher
  const [companyInput, setCompanyInput] = useState('');
  const [roleInput, setRoleInput] = useState('');
  const [isFetchingRole, setIsFetchingRole] = useState(false);
  const [companyIntel, setCompanyIntel] = useState<CompanyRoleIntelResult | null>(null);

  // Editable corrections for saved resume (all 8 backend-supported fields)
  const [editableName, setEditableName] = useState(savedResume?.candidateName || '');
  const [editableEmail, setEditableEmail] = useState(savedResume?.candidateEmail || '');
  const [editablePhone, setEditablePhone] = useState(savedResume?.candidatePhone || '');
  const [editableSkills, setEditableSkills] = useState(savedResume?.extractedSkillsCsv || '');
  const [editableEducation, setEditableEducation] = useState(savedResume?.educationSummary || '');
  const [editableExperience, setEditableExperience] = useState(savedResume?.experienceSummary || '');
  const [editableProjects, setEditableProjects] = useState(savedResume?.projectsSummary || '');
  const [editableCertifications, setEditableCertifications] = useState(savedResume?.certificationsSummary || '');
  const [isSavingCorrections, setIsSavingCorrections] = useState(false);
  const [savedNotice, setSavedNotice] = useState<string | null>(null);

  useEffect(() => {
    if (savedResume) {
      setEditableName(savedResume.candidateName || '');
      setEditableEmail(savedResume.candidateEmail || '');
      setEditablePhone(savedResume.candidatePhone || '');
      setEditableSkills(savedResume.extractedSkillsCsv || '');
      setEditableEducation(savedResume.educationSummary || '');
      setEditableExperience(savedResume.experienceSummary || '');
      setEditableProjects(savedResume.projectsSummary || '');
      setEditableCertifications(savedResume.certificationsSummary || '');
    }
  }, [savedResume]);

  useEffect(() => {
    SkillsService.getJobs()
      .then((list) => {
        if (Array.isArray(list) && list.length > 0) {
          setJobs(list);
          if (!userChoseTargetRef.current) {
            setSelectedJobId(String(list[0].id));
            setJobDescription(list[0].rawJobDescription || '');
          }
        }
      })
      .catch(() => {
        // Fallback to local preset JD if offline
      });
  }, []);

  const handleFileChange = (file: File | null) => {
    if (!file) return;
    setSelectedFile(file);
    setErrorMsg(null);
  };

  const handleDrop = (e: React.DragEvent<HTMLDivElement>) => {
    e.preventDefault();
    setIsDragging(false);
    if (e.dataTransfer.files && e.dataTransfer.files.length > 0) {
      handleFileChange(e.dataTransfer.files[0]);
    }
  };

  const handleJobSelect = (value: string) => {
    userChoseTargetRef.current = true;
    setSelectedJobId(value);
    if (value === 'company-intel' && companyIntel) {
      setJobDescription(companyIntel.jobDescriptionText || companyIntel.requiredSkills.join(', '));
      return;
    }
    if (value === 'custom') return;
    const found = jobs.find((j) => String(j.id) === value);
    if (found) {
      setCompanyIntel(null);
      setJobDescription(found.rawJobDescription || '');
      setResult(null);
    }
  };

  const handleLoadSample = () => {
    setSelectedFile(null);
    setResumeText(SAMPLE_RESUME_TEXT);
    setErrorMsg(null);
  };

  const handleRunCheck = async () => {
    const effectiveResumeText = resumeText.trim()
      ? resumeText
      : !selectedFile && savedResume?.extractedSkillsCsv
      ? `${savedResume.candidateName || ''}\n${savedResume.candidateEmail || ''}\n${savedResume.candidatePhone || ''}\nSkills: ${savedResume.extractedSkillsCsv}\nEducation: ${savedResume.educationSummary || ''}\nExperience: ${savedResume.experienceSummary || ''}\nProjects: ${savedResume.projectsSummary || ''}`
      : '';

    if (!selectedFile && !effectiveResumeText.trim()) {
      setErrorMsg('Please upload a resume file (.pdf, .docx, .txt, .md) or paste your resume text first.');
      return;
    }

    setErrorMsg(null);
    setIsChecking(true);
    try {
      const res = await SkillsService.extractResume(selectedFile, effectiveResumeText, jobDescription);
      setResult(res);
      setEditableSkills(res.extractedSkills.join(', '));

      const selectedJob = jobs.find((j) => String(j.id) === selectedJobId);
      const targetCompany =
        selectedJobId === 'company-intel' && companyIntel
          ? companyIntel.company
          : selectedJob?.company || companyInput.trim() || 'Custom Employer';
      const targetRole =
        selectedJobId === 'company-intel' && companyIntel
          ? companyIntel.role
          : selectedJob?.jobTitle || roleInput.trim() || 'Target Role';
      const requiredSkills =
        selectedJobId === 'company-intel' && companyIntel?.requiredSkills?.length
          ? companyIntel.requiredSkills
          : [...res.matchedSkills, ...res.missingSkills];

      if (requiredSkills.length > 0) {
        try {
          const savedTarget = await PrivateExplorationService.createTargetRole({
            companyName: targetCompany,
            roleTitle: targetRole,
            jobDescriptionText: jobDescription,
            requiredSkills,
            sourceUrl: companyIntel?.sourceUrl,
          });
          await PrivateExplorationService.analyzeRole(savedTarget.id);
        } catch {
          // Non-trainee sessions skip private exploration persistence
        }

        onGapAnalyzed?.({
          company: targetCompany,
          roleTitle: targetRole,
          sourceType: companyIntel?.sourceType || 'RESUME_JD_SCAN',
          sourceUrl: companyIntel?.sourceUrl,
          requiredSkills,
          result: {
            matchPercentage: res.matchPercentage,
            matchedSkills: res.matchedSkills,
            missingSkills: res.missingSkills,
            matchLevel: (['HIGH_MATCH', 'MODERATE_MATCH', 'CRITICAL_GAP'].includes(res.matchLevel) ? res.matchLevel : res.matchPercentage >= 80 ? 'HIGH_MATCH' : res.matchPercentage >= 50 ? 'MODERATE_MATCH' : 'CRITICAL_GAP') as MatchLevel,
            aiExplanation: res.aiSummary,
            analyzedAt: new Date().toISOString(),
          },
        });
      }

      if (onResumeUpdated) {
        onResumeUpdated(requiredSkills.length > 0);
      }
    } catch (err: unknown) {
      if (err instanceof ApiRequestError) {
        setErrorMsg(err.message);
      } else {
        setErrorMsg('Failed to parse and check resume. Please verify the file format.');
      }
    } finally {
      setIsChecking(false);
    }
  };

  const handleFetchCompanyRole = async () => {
    if (!companyInput.trim() || !roleInput.trim()) {
      setErrorMsg('Enter both Company Name (e.g., Stripe, TCS, Google) and Job Role (e.g., Software Engineer, Data Analyst).');
      return;
    }
    setErrorMsg(null);
    setIsFetchingRole(true);
    try {
      const intel = await SkillsService.fetchCompanyRoleIntel(companyInput.trim(), roleInput.trim());
      userChoseTargetRef.current = true;
      setCompanyIntel(intel);
      setSelectedJobId('company-intel');
      const jdText = intel.jobDescriptionText?.trim()
        ? intel.jobDescriptionText
        : `${intel.role} at ${intel.company}. Required skills: ${intel.requiredSkills.join(', ')}`;
      setJobDescription(jdText);
      setResult(null);
    } catch (err: unknown) {
      setErrorMsg(err instanceof ApiRequestError ? err.message : 'Failed to fetch live company & role requirements.');
    } finally {
      setIsFetchingRole(false);
    }
  };

  const handleSaveCorrections = async () => {
    setIsSavingCorrections(true);
    setErrorMsg(null);
    try {
      await SkillsService.updateMyResume({
        candidateName: editableName,
        candidateEmail: editableEmail,
        candidatePhone: editablePhone,
        extractedSkillsCsv: editableSkills,
        educationSummary: editableEducation,
        experienceSummary: editableExperience,
        projectsSummary: editableProjects,
        certificationsSummary: editableCertifications,
      });
      setSavedNotice('Extracted resume details saved to your profile!');
      if (onResumeUpdated) onResumeUpdated();
      setTimeout(() => setSavedNotice(null), 3000);
    } catch (err: unknown) {
      setErrorMsg(err instanceof ApiRequestError ? err.message : 'Failed to save resume corrections.');
    } finally {
      setIsSavingCorrections(false);
    }
  };

  const qualityItems = result
    ? [
        { label: 'Contact Email Detected', ok: result.qualityChecks.hasEmail },
        { label: 'Phone Number Detected', ok: result.qualityChecks.hasPhone },
        { label: 'Education Section', ok: result.qualityChecks.hasEducation },
        { label: 'Experience / Internship', ok: result.qualityChecks.hasExperience },
        { label: 'Projects / GitHub', ok: result.qualityChecks.hasProjects },
        { label: 'Skills Section', ok: result.qualityChecks.hasSkillsSection },
      ]
    : [];

  const qualityScore = result
    ? Math.round((qualityItems.filter((q) => q.ok).length / qualityItems.length) * 100)
    : 0;

  return (
    <div className="p-6 max-w-7xl mx-auto space-y-6">
      {/* Page Header */}
      <div className="flex flex-col md:flex-row md:items-center justify-between gap-4 bg-[#111111] border border-white/10 rounded-2xl p-6">
        <div>
          <div className="flex items-center gap-2 text-xs font-mono text-sky-400 uppercase tracking-wider mb-1">
            <Sparkles className="w-3.5 h-3.5" />
            <span>02 // AI Resume Upload & ATS Completeness Checker</span>
          </div>
          <h1 className="text-2xl font-bold text-white tracking-tight">
            Resume Upload, Skill Extraction & JD Alignment
          </h1>
          <p className="text-sm text-neutral-400 mt-1">
            Upload a PDF or text resume to extract verified skills, audit resume completeness, and check readiness against live employer requirements.
          </p>
        </div>
        <button
          onClick={handleLoadSample}
          className="px-4 py-2 rounded-xl bg-white/5 hover:bg-white/10 border border-white/10 text-xs font-medium text-sky-300 flex items-center gap-2 transition-colors self-start"
        >
          <ClipboardPaste className="w-4 h-4" />
          <span>Load Sample Resume</span>
        </button>
      </div>

      {/* Input Grid */}
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        {/* Left: Resume Upload / Paste */}
        <div className="bg-[#111111] border border-white/10 rounded-2xl p-5 space-y-4">
          <div className="flex items-center justify-between">
            <h2 className="text-sm font-semibold text-white flex items-center gap-2">
              <UploadCloud className="w-4 h-4 text-sky-400" />
              <span>Step 1: Upload Resume (.pdf, .docx, .txt, .md)</span>
            </h2>
            {(selectedFile || resumeText) && (
              <button
                onClick={() => {
                  setSelectedFile(null);
                  setResumeText('');
                  setResult(null);
                  if (fileInputRef.current) fileInputRef.current.value = '';
                }}
                className="text-xs text-neutral-400 hover:text-red-400 flex items-center gap-1"
              >
                <Trash2 className="w-3.5 h-3.5" />
                <span>Clear</span>
              </button>
            )}
          </div>

          <div
            onDragOver={(e) => {
              e.preventDefault();
              setIsDragging(true);
            }}
            onDragLeave={() => setIsDragging(false)}
            onDrop={handleDrop}
            onClick={() => fileInputRef.current?.click()}
            className={`border-2 border-dashed rounded-xl p-6 text-center cursor-pointer transition-all ${
              isDragging
                ? 'border-sky-400 bg-sky-500/10'
                : 'border-white/15 hover:border-sky-500/50 bg-[#0A0A0A]'
            }`}
          >
            <input
              ref={fileInputRef}
              type="file"
              accept=".pdf,.docx,.txt,.md"
              className="hidden"
              onChange={(e) => handleFileChange(e.target.files?.[0] || null)}
            />
            <UploadCloud className="w-8 h-8 text-sky-400 mx-auto mb-2" />
            {selectedFile ? (
              <div>
                <p className="text-sm font-semibold text-emerald-400">{selectedFile.name}</p>
                <p className="text-xs text-neutral-400 mt-0.5">
                  {(selectedFile.size / 1024).toFixed(1)} KB — Ready for server-side PDF/DOCX/text extraction
                </p>
              </div>
            ) : (
              <div>
                <p className="text-sm font-medium text-neutral-200">
                  Drag & drop your resume here, or <span className="text-sky-400 underline">browse file</span>
                </p>
                <p className="text-xs text-neutral-500 mt-1">Supports PDF (.pdf), Word (.docx), Plain Text (.txt), Markdown (.md)</p>
              </div>
            )}
          </div>

          <div>
            <label className="block text-xs font-mono text-neutral-400 mb-1.5 uppercase">
              Or Paste Resume Text Directly
            </label>
            <textarea
              rows={7}
              value={resumeText}
              onChange={(e) => setResumeText(e.target.value)}
              placeholder="Paste resume content here (or upload a PDF above)..."
              className="w-full bg-[#0A0A0A] border border-white/10 rounded-xl p-3 text-xs text-neutral-200 placeholder-neutral-600 focus:outline-none focus:border-sky-500/50 font-mono"
            />
          </div>
        </div>

        {/* Right: Target Job Description */}
        <div className="bg-[#111111] border border-white/10 rounded-2xl p-5 space-y-4 flex flex-col justify-between">
          <div className="space-y-4">
            <div className="flex items-center justify-between gap-2">
              <h2 className="text-sm font-semibold text-white flex items-center gap-2">
                <Briefcase className="w-4 h-4 text-emerald-400" />
                <span>Step 2: Fetch Live Company & Role Requirements</span>
              </h2>
            </div>

            {/* Live Company + Role Web Fetcher */}
            <div className="p-3.5 rounded-xl bg-[#0A0A0A] border border-sky-500/25 space-y-2.5">
              <div className="text-[11px] font-mono text-sky-400 uppercase">
                Live Web / Career Board Role Lookup
              </div>
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-2">
                <input
                  type="text"
                  value={companyInput}
                  onChange={(e) => setCompanyInput(e.target.value)}
                  placeholder="Company (e.g. Stripe, Google, TCS)"
                  className="bg-[#111111] border border-white/10 rounded-lg px-3 py-2 text-xs text-white focus:outline-none focus:border-sky-500/60"
                />
                <input
                  type="text"
                  value={roleInput}
                  onChange={(e) => setRoleInput(e.target.value)}
                  placeholder="Role (e.g. Software Engineer, Data Analyst)"
                  className="bg-[#111111] border border-white/10 rounded-lg px-3 py-2 text-xs text-white focus:outline-none focus:border-sky-500/60"
                />
              </div>
              <button
                type="button"
                onClick={handleFetchCompanyRole}
                disabled={isFetchingRole}
                className="w-full py-2 rounded-lg bg-sky-500/15 hover:bg-sky-500/25 border border-sky-500/30 text-sky-300 text-xs font-semibold flex items-center justify-center gap-2"
              >
                {isFetchingRole ? (
                  <>
                    <RefreshCw className="w-3.5 h-3.5 animate-spin" />
                    <span>Fetching Live Role Requirements from Web...</span>
                  </>
                ) : (
                  <>
                    <Sparkles className="w-3.5 h-3.5" />
                    <span>Fetch Live Company & Role Requirements</span>
                  </>
                )}
              </button>
              {companyIntel && (
                <div className="p-2.5 rounded-lg bg-emerald-500/10 border border-emerald-500/25 text-[11px] space-y-1">
                  <div className="flex justify-between font-mono text-emerald-300">
                    <span>Source: {companyIntel.sourceType}</span>
                    {companyIntel.sourceUrl && companyIntel.sourceUrl.startsWith('http') && (
                      <a
                        href={companyIntel.sourceUrl}
                        target="_blank"
                        rel="noreferrer"
                        className="underline text-sky-300"
                      >
                        View Source
                      </a>
                    )}
                  </div>
                  <p className="text-neutral-200">{companyIntel.fetchedSummary}</p>
                  <div className="text-neutral-300">
                    Required: <span className="font-mono text-white">{companyIntel.requiredSkills.join(', ')}</span>
                  </div>
                </div>
              )}
            </div>

            <div>
              <label className="block text-xs font-mono text-neutral-400 mb-1.5 uppercase">
                Select Employer Role (Live Backend Jobs)
              </label>
              <select
                value={selectedJobId}
                onChange={(e) => handleJobSelect(e.target.value)}
                className="w-full bg-[#0A0A0A] border border-white/10 rounded-xl px-3 py-2.5 text-sm text-white focus:outline-none focus:border-sky-500/50"
              >
                {companyIntel && (
                  <option value="company-intel">
                    Live Lookup: {companyIntel.role} — {companyIntel.company}
                  </option>
                )}
                {jobs.map((job) => (
                  <option key={job.id} value={String(job.id)}>
                    {job.jobTitle} — {job.company} ({job.location || 'India'})
                  </option>
                ))}
                <option value="custom">Custom Job Description</option>
              </select>
            </div>

            <div>
              <label className="block text-xs font-mono text-neutral-400 mb-1.5 uppercase">
                Job Description to Check Against
              </label>
              <textarea
                rows={9}
                value={jobDescription}
                onChange={(e) => {
                  userChoseTargetRef.current = true;
                  setSelectedJobId('custom');
                  setJobDescription(e.target.value);
                }}
                placeholder="Paste target job description here to check skill match..."
                className="w-full bg-[#0A0A0A] border border-white/10 rounded-xl p-3 text-xs text-neutral-200 placeholder-neutral-600 focus:outline-none focus:border-emerald-500/50 font-mono"
              />
            </div>
          </div>

          {errorMsg && (
            <div className="p-3 rounded-xl bg-red-500/10 border border-red-500/30 text-red-400 text-xs flex items-center gap-2">
              <AlertTriangle className="w-4 h-4 flex-shrink-0" />
              <span>{errorMsg}</span>
            </div>
          )}

          <button
            onClick={handleRunCheck}
            disabled={isChecking}
            className="w-full py-3 rounded-xl font-semibold text-sm bg-sky-500 hover:bg-sky-400 text-black transition-all flex items-center justify-center gap-2 disabled:opacity-50 shadow-lg shadow-sky-500/20"
          >
            {isChecking ? (
              <>
                <RefreshCw className="w-4 h-4 animate-spin" />
                <span>Analyzing Resume & Checking Skill Gaps...</span>
              </>
            ) : (
              <>
                <ShieldCheck className="w-4 h-4" />
                <span>Check Resume & Run Skill-Gap Scan</span>
              </>
            )}
          </button>
        </div>
      </div>

      {/* Results Dashboard */}
      {result && (
        <div className="space-y-6">
          {/* Top Metrics Row */}
          <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
            <div className="bg-[#111111] border border-white/10 rounded-2xl p-5">
              <div className="text-xs font-mono text-neutral-400 uppercase">ATS / JD Skill Match</div>
              <div className="flex items-baseline gap-3 mt-2">
                <span
                  className={`text-4xl font-bold ${
                    result.matchPercentage >= 80
                      ? 'text-emerald-400'
                      : result.matchPercentage >= 50
                      ? 'text-amber-400'
                      : 'text-red-400'
                  }`}
                >
                  {result.matchPercentage}%
                </span>
                <span className="text-xs font-mono px-2 py-0.5 rounded bg-white/5 border border-white/10 text-neutral-300">
                  {result.matchLevel}
                </span>
              </div>
              <div className="w-full h-2 bg-white/5 rounded-full overflow-hidden mt-3">
                <div
                  className={`h-full transition-all duration-500 ${
                    result.matchPercentage >= 80
                      ? 'bg-emerald-400'
                      : result.matchPercentage >= 50
                      ? 'bg-amber-400'
                      : 'bg-red-400'
                  }`}
                  style={{ width: `${Math.min(100, result.matchPercentage)}%` }}
                />
              </div>
            </div>

            <div className="bg-[#111111] border border-white/10 rounded-2xl p-5">
              <div className="text-xs font-mono text-neutral-400 uppercase">Resume Completeness</div>
              <div className="flex items-baseline gap-3 mt-2">
                <span className="text-4xl font-bold text-sky-400">{qualityScore}%</span>
                <span className="text-xs text-neutral-400">{result.wordCount} words parsed</span>
              </div>
              <p className="text-xs text-neutral-400 mt-2 truncate">Source: {result.fileName}</p>
            </div>

            <div className="bg-[#111111] border border-white/10 rounded-2xl p-5">
              <div className="text-xs font-mono text-neutral-400 uppercase">Skills Extracted</div>
              <div className="flex items-baseline gap-3 mt-2">
                <span className="text-4xl font-bold text-purple-400">{result.extractedSkills.length}</span>
                <span className="text-xs text-neutral-400">
                  {result.matchedSkills.length} matched · {result.missingSkills.length} missing
                </span>
              </div>
              <p className="text-xs text-neutral-400 mt-2">Verified via Java Skill Taxonomy</p>
            </div>
          </div>

          {/* AI Diagnosis Banner */}
          <div className="bg-sky-500/10 border border-sky-500/30 rounded-2xl p-4 flex items-start gap-3">
            <Sparkles className="w-5 h-5 text-sky-400 flex-shrink-0 mt-0.5" />
            <div>
              <div className="text-xs font-mono uppercase text-sky-300 font-semibold">AI Skill-Gap Diagnosis</div>
              <p className="text-sm text-neutral-200 mt-1">{result.aiSummary}</p>
            </div>
          </div>

          {/* Detailed Breakdown */}
          <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
            {/* Matched & Missing Skills */}
            <div className="lg:col-span-2 bg-[#111111] border border-white/10 rounded-2xl p-5 space-y-5">
              <div>
                <h3 className="text-sm font-semibold text-emerald-400 flex items-center gap-2 mb-3">
                  <CheckCircle2 className="w-4 h-4" />
                  <span>Matched Job Skills ({result.matchedSkills.length})</span>
                </h3>
                {result.matchedSkills.length > 0 ? (
                  <div className="flex flex-wrap gap-2">
                    {result.matchedSkills.map((skill) => (
                      <span
                        key={skill}
                        className="px-3 py-1 rounded-lg bg-emerald-500/15 border border-emerald-500/30 text-emerald-300 text-xs font-medium"
                      >
                        ✓ {skill}
                      </span>
                    ))}
                  </div>
                ) : (
                  <p className="text-xs text-neutral-500">No direct JD skill matches found yet.</p>
                )}
              </div>

              <div className="pt-4 border-t border-white/10">
                <h3 className="text-sm font-semibold text-red-400 flex items-center gap-2 mb-3">
                  <XCircle className="w-4 h-4" />
                  <span>Missing / Gap Skills ({result.missingSkills.length})</span>
                </h3>
                {result.missingSkills.length > 0 ? (
                  <div className="flex flex-wrap gap-2">
                    {result.missingSkills.map((skill) => (
                      <span
                        key={skill}
                        className="px-3 py-1 rounded-lg bg-red-500/15 border border-red-500/30 text-red-300 text-xs font-medium"
                      >
                        + {skill}
                      </span>
                    ))}
                  </div>
                ) : (
                  <p className="text-xs text-emerald-400">Zero skill gaps! Your resume covers all required skills.</p>
                )}
              </div>

              <div className="pt-4 border-t border-white/10">
                <h3 className="text-sm font-semibold text-white flex items-center gap-2 mb-3">
                  <FileText className="w-4 h-4 text-sky-400" />
                  <span>All Extracted Resume Skills ({result.extractedSkills.length})</span>
                </h3>
                <div className="flex flex-wrap gap-2">
                  {result.extractedSkills.map((skill) => (
                    <span
                      key={skill}
                      className="px-2.5 py-1 rounded-lg bg-white/5 border border-white/10 text-neutral-200 text-xs"
                    >
                      {skill}{' '}
                      <span className="text-[10px] text-neutral-500 font-mono">
                        [{result.skillCategories[skill] || 'SKILL'}]
                      </span>
                    </span>
                  ))}
                </div>
              </div>
            </div>

            {/* Resume Quality Checklist */}
            <div className="bg-[#111111] border border-white/10 rounded-2xl p-5 space-y-4">
              <h3 className="text-sm font-semibold text-white">Resume Structure & ATS Checks</h3>
              <div className="space-y-2.5">
                {qualityItems.map((item) => (
                  <div
                    key={item.label}
                    className="flex items-center justify-between p-2.5 rounded-xl bg-[#0A0A0A] border border-white/5 text-xs"
                  >
                    <span className="text-neutral-300">{item.label}</span>
                    {item.ok ? (
                      <span className="text-emerald-400 font-mono flex items-center gap-1">
                        <CheckCircle2 className="w-3.5 h-3.5" /> PASS
                      </span>
                    ) : (
                      <span className="text-amber-400 font-mono flex items-center gap-1">
                        <AlertTriangle className="w-3.5 h-3.5" /> MISSING
                      </span>
                    )}
                  </div>
                ))}
              </div>

              <div className="pt-3 border-t border-white/10">
                <div className="text-[11px] font-mono text-neutral-500 uppercase mb-1.5">Extracted Text Preview</div>
                <pre className="text-[11px] text-neutral-400 bg-[#0A0A0A] p-3 rounded-xl border border-white/5 max-h-40 overflow-y-auto whitespace-pre-wrap font-mono">
                  {result.extractedTextPreview}
                </pre>
              </div>
            </div>
          </div>
        </div>
      )}

      {/* Persistent Saved Resume Review & Corrections Card */}
      {savedResume && (
        <div className="bg-[#111111] border border-white/10 rounded-2xl p-6 space-y-4">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div>
              <div className="text-xs font-mono text-sky-400 uppercase tracking-wider">Saved Resume Profile</div>
              <h2 className="text-lg font-bold text-white mt-0.5">
                {savedResume.fileName} · ATS Completeness {savedResume.qualityScore ?? 0}%
              </h2>
            </div>
            <button
              type="button"
              onClick={handleSaveCorrections}
              disabled={isSavingCorrections}
              className="px-4 py-2 rounded-xl bg-emerald-500 hover:bg-emerald-400 disabled:opacity-50 text-black text-xs font-semibold"
            >
              {isSavingCorrections ? 'Saving…' : 'Save Corrections to My Profile'}
            </button>
          </div>
          {savedNotice && <p className="text-xs text-emerald-400">{savedNotice}</p>}
          <div className="grid grid-cols-1 md:grid-cols-3 gap-3 text-xs">
            <label className="space-y-1 text-neutral-400">
              <span>Candidate Name</span>
              <input
                type="text"
                value={editableName}
                onChange={(e) => setEditableName(e.target.value)}
                className="w-full bg-[#0A0A0A] border border-white/10 rounded-lg px-3 py-2 text-white"
              />
            </label>
            <label className="space-y-1 text-neutral-400">
              <span>Email</span>
              <input
                type="text"
                value={editableEmail}
                onChange={(e) => setEditableEmail(e.target.value)}
                className="w-full bg-[#0A0A0A] border border-white/10 rounded-lg px-3 py-2 text-white"
              />
            </label>
            <label className="space-y-1 text-neutral-400">
              <span>Phone</span>
              <input
                type="text"
                value={editablePhone}
                onChange={(e) => setEditablePhone(e.target.value)}
                className="w-full bg-[#0A0A0A] border border-white/10 rounded-lg px-3 py-2 text-white"
              />
            </label>
          </div>
          <label className="block space-y-1 text-xs text-neutral-400">
            <span>Extracted Skills (comma-separated)</span>
            <input
              type="text"
              value={editableSkills}
              onChange={(e) => setEditableSkills(e.target.value)}
              className="w-full bg-[#0A0A0A] border border-white/10 rounded-lg px-3 py-2 text-white font-mono"
            />
          </label>
          <div className="grid grid-cols-1 md:grid-cols-2 gap-3 text-xs">
            <label className="space-y-1 text-neutral-400">
              <span>Education Summary</span>
              <textarea
                rows={2}
                value={editableEducation}
                onChange={(e) => setEditableEducation(e.target.value)}
                className="w-full bg-[#0A0A0A] border border-white/10 rounded-lg px-3 py-2 text-white"
              />
            </label>
            <label className="space-y-1 text-neutral-400">
              <span>Experience / Internship Summary</span>
              <textarea
                rows={2}
                value={editableExperience}
                onChange={(e) => setEditableExperience(e.target.value)}
                className="w-full bg-[#0A0A0A] border border-white/10 rounded-lg px-3 py-2 text-white"
              />
            </label>
            <label className="space-y-1 text-neutral-400">
              <span>Projects Summary</span>
              <textarea
                rows={2}
                value={editableProjects}
                onChange={(e) => setEditableProjects(e.target.value)}
                className="w-full bg-[#0A0A0A] border border-white/10 rounded-lg px-3 py-2 text-white"
              />
            </label>
            <label className="space-y-1 text-neutral-400">
              <span>Certifications Summary</span>
              <textarea
                rows={2}
                value={editableCertifications}
                onChange={(e) => setEditableCertifications(e.target.value)}
                className="w-full bg-[#0A0A0A] border border-white/10 rounded-lg px-3 py-2 text-white"
              />
            </label>
          </div>
        </div>
      )}
    </div>
  );
};
