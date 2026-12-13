import React, { useRef, useState } from 'react';
import {
  AlertTriangle,
  CheckCircle2,
  FileSearch,
  Sparkles,
  Trash2,
  UploadCloud,
} from 'lucide-react';
import { SkillsService } from '../services/modules';
import { ApiRequestError, ResumeCheckResponse } from '../types/api';

const SAMPLE_TEST_RESUME = `KAVYA RAO
Bengaluru, India | kavya.rao@example.com | +91 99001 12233
EDUCATION
B.E. Computer Science, DSATM Bengaluru
TECHNICAL SKILLS
Python, SQL, Power BI, Excel, Pandas, Git, REST API
EXPERIENCE
Data Analyst Intern — FinMetrics (4 Months)
Built SQL dashboards and automated weekly Python reporting pipelines.`;

export const AdminResumeIntelligencePage: React.FC = () => {
  const fileInputRef = useRef<HTMLInputElement | null>(null);
  const [selectedFile, setSelectedFile] = useState<File | null>(null);
  const [resumeText, setResumeText] = useState('');
  const [jobDescription, setJobDescription] = useState('');
  const [isChecking, setIsChecking] = useState(false);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [result, setResult] = useState<ResumeCheckResponse | null>(null);

  const handleRunParser = async () => {
    if (!selectedFile && !resumeText.trim()) {
      setErrorMsg('Upload a .pdf, .docx, .txt, or .md file, or paste resume text to inspect.');
      return;
    }
    setErrorMsg(null);
    setIsChecking(true);
    try {
      const res = await SkillsService.extractResume(selectedFile, resumeText, jobDescription, false);
      setResult(res);
    } catch (err: unknown) {
      setErrorMsg(err instanceof ApiRequestError ? err.message : 'Failed to parse resume.');
    } finally {
      setIsChecking(false);
    }
  };

  return (
    <div className="p-6 max-w-7xl mx-auto space-y-6 text-white">
      <div className="bg-[#111111] border border-purple-500/30 rounded-2xl p-6 flex flex-col md:flex-row md:items-center justify-between gap-4">
        <div>
          <div className="flex items-center gap-2 text-xs font-mono text-purple-400 uppercase tracking-wider">
            <FileSearch className="w-4 h-4" />
            <span>04 // Admin Resume Intelligence</span>
          </div>
          <h1 className="text-2xl font-bold mt-1">PDF / DOCX Skill Parser &amp; ATS Diagnostics</h1>
          <p className="text-sm text-neutral-400 mt-1">
            Test and inspect server-side Apache PDFBox &amp; DOCX XML extraction, skill categorization, and JD alignment.
          </p>
        </div>
        <button
          type="button"
          onClick={() => {
            setSelectedFile(null);
            setResumeText(SAMPLE_TEST_RESUME);
            setErrorMsg(null);
          }}
          className="px-4 py-2 rounded-xl bg-white/5 hover:bg-white/10 border border-white/10 text-xs font-medium text-purple-300 self-start"
        >
          Load Sample Resume
        </button>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-1 lg:grid-cols-2 gap-6">
        <section className="bg-[#111111] border border-white/10 rounded-2xl p-5 space-y-4">
          <div className="flex items-center justify-between">
            <h2 className="text-sm font-semibold flex items-center gap-2">
              <UploadCloud className="w-4 h-4 text-purple-400" />
              <span>Input Resume (.pdf, .docx, .txt, .md)</span>
            </h2>
            {(selectedFile || resumeText) && (
              <button
                type="button"
                onClick={() => {
                  setSelectedFile(null);
                  setResumeText('');
                  setResult(null);
                  if (fileInputRef.current) fileInputRef.current.value = '';
                }}
                className="text-xs text-neutral-400 hover:text-rose-400 flex items-center gap-1"
              >
                <Trash2 className="w-3.5 h-3.5" /> Clear
              </button>
            )}
          </div>

          <div
            onClick={() => fileInputRef.current?.click()}
            className="border-2 border-dashed border-white/15 hover:border-purple-400/50 rounded-xl p-5 text-center cursor-pointer bg-[#0A0A0A]"
          >
            <input
              ref={fileInputRef}
              type="file"
              accept=".pdf,.docx,.txt,.md"
              className="hidden"
              onChange={(e) => setSelectedFile(e.target.files?.[0] || null)}
            />
            <UploadCloud className="w-7 h-7 text-purple-400 mx-auto mb-2" />
            <p className="text-sm font-medium text-neutral-200">
              {selectedFile ? selectedFile.name : 'Click to upload a resume file for parser inspection'}
            </p>
          </div>

          <textarea
            rows={6}
            value={resumeText}
            onChange={(e) => setResumeText(e.target.value)}
            placeholder="Or paste raw resume text here..."
            className="w-full rounded-xl border border-white/10 bg-[#0A0A0A] p-3 text-xs text-white font-mono focus:border-purple-400 focus:outline-none"
          />

          <textarea
            rows={3}
            value={jobDescription}
            onChange={(e) => setJobDescription(e.target.value)}
            placeholder="Optional: Paste a target job description to test ATS gap matching..."
            className="w-full rounded-xl border border-white/10 bg-[#0A0A0A] p-3 text-xs text-white focus:border-purple-400 focus:outline-none"
          />

          <button
            type="button"
            onClick={handleRunParser}
            disabled={isChecking}
            className="w-full py-2.5 rounded-xl bg-purple-500 hover:bg-purple-400 disabled:opacity-50 text-black text-sm font-semibold flex items-center justify-center gap-2"
          >
            <Sparkles className="w-4 h-4" />
            <span>{isChecking ? 'Parsing Resume…' : 'Run Parser Inspection'}</span>
          </button>

          {errorMsg && (
            <div role="alert" className="p-3 rounded-xl bg-rose-500/10 border border-rose-500/30 text-rose-300 text-xs">
              {errorMsg}
            </div>
          )}
        </section>

        <section className="bg-[#111111] border border-white/10 rounded-2xl p-5 space-y-4">
          <h2 className="text-sm font-semibold">Parser Output &amp; Diagnostics</h2>
          {!result ? (
            <p className="text-sm text-neutral-400">
              Run the parser on a sample or uploaded document to inspect extracted skills, categories, and ATS checks.
            </p>
          ) : (
            <div className="space-y-4">
              <div className="grid grid-cols-1 md:grid-cols-3 gap-3 text-center">
                <div className="p-3 rounded-xl bg-[#0A0A0A] border border-white/10">
                  <div className="text-[11px] font-mono text-neutral-400">WORD COUNT</div>
                  <div className="text-xl font-bold text-white mt-1">{result.wordCount}</div>
                </div>
                <div className="p-3 rounded-xl bg-[#0A0A0A] border border-white/10">
                  <div className="text-[11px] font-mono text-neutral-400">SKILLS FOUND</div>
                  <div className="text-xl font-bold text-purple-400 mt-1">{result.extractedSkills.length}</div>
                </div>
                <div className="p-3 rounded-xl bg-[#0A0A0A] border border-white/10">
                  <div className="text-[11px] font-mono text-neutral-400">JD MATCH</div>
                  <div className="text-xl font-bold text-emerald-400 mt-1">{result.matchPercentage}%</div>
                </div>
              </div>

              <div>
                <div className="text-xs font-mono text-neutral-400 uppercase mb-2">Extracted Skills &amp; Categories</div>
                <div className="flex flex-wrap gap-1.5">
                  {result.extractedSkills.map((skill) => (
                    <span
                      key={skill}
                      className="px-2.5 py-1 rounded-lg bg-purple-500/15 border border-purple-500/30 text-xs text-purple-200"
                    >
                      {skill} <span className="text-[10px] text-neutral-400">[{result.skillCategories[skill] || 'SKILL'}]</span>
                    </span>
                  ))}
                </div>
              </div>

              <div className="grid grid-cols-1 lg:grid-cols-2 gap-2 text-xs">
                {[
                  { label: 'Email', ok: result.qualityChecks.hasEmail },
                  { label: 'Phone', ok: result.qualityChecks.hasPhone },
                  { label: 'Education', ok: result.qualityChecks.hasEducation },
                  { label: 'Experience', ok: result.qualityChecks.hasExperience },
                  { label: 'Projects', ok: result.qualityChecks.hasProjects },
                  { label: 'Skills Section', ok: result.qualityChecks.hasSkillsSection },
                ].map((q) => (
                  <div key={q.label} className="flex items-center justify-between p-2 rounded-lg bg-[#0A0A0A] border border-white/5">
                    <span className="text-neutral-300">{q.label}</span>
                    {q.ok ? (
                      <CheckCircle2 className="w-3.5 h-3.5 text-emerald-400" />
                    ) : (
                      <AlertTriangle className="w-3.5 h-3.5 text-amber-400" />
                    )}
                  </div>
                ))}
              </div>

              <div>
                <div className="text-[11px] font-mono text-neutral-500 uppercase mb-1">Text Preview</div>
                <pre className="text-[11px] text-neutral-400 bg-[#0A0A0A] p-3 rounded-xl border border-white/5 max-h-36 overflow-y-auto whitespace-pre-wrap font-mono">
                  {result.extractedTextPreview}
                </pre>
              </div>
            </div>
          )}
        </section>
      </div>
    </div>
  );
};
