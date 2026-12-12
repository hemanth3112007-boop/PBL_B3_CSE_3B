import React, { useEffect, useState } from 'react';
import { Check, Copy, X } from 'lucide-react';
import { DeveloperProfile, TargetRole } from '../data/mockProfiles';

interface Props {
  isOpen: boolean;
  onClose: () => void;
  profile: DeveloperProfile;
  targetRole: TargetRole;
  readinessPercentage: number;
}

export const RecruiterCardModal: React.FC<Props> = ({ isOpen, onClose, profile }) => {
  const [copied, setCopied] = useState(false);
  useEffect(() => {
    if (!isOpen) setCopied(false);
  }, [isOpen]);
  if (!isOpen) return null;
  const skills = profile.languages.map(item => item.name);
  const copy = async () => {
    try {
      await navigator.clipboard.writeText(`${profile.name}\nResume skills: ${skills.join(', ') || 'No resume skills available'}`);
      setCopied(true);
    } catch {
      setCopied(false);
    }
  };
  return <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/85 p-4">
    <div role="dialog" aria-modal="true" aria-label="Resume summary" className="w-full max-w-lg space-y-5 rounded-2xl border border-white/10 bg-[#0A0A0A] p-6 text-[#F8FAFC]">
      <div className="flex items-center justify-between"><div><p className="text-xs font-mono uppercase text-[#2cbb5d]">Resume summary</p><h2 className="mt-1 text-xl font-bold">{profile.name}</h2></div><button onClick={onClose} aria-label="Close" className="rounded-lg p-2 hover:bg-white/10"><X size={18} /></button></div>
      <p className="text-sm text-neutral-400">Skills extracted from the uploaded resume. This summary is self reported and has not been independently verified.</p>
      <div className="flex flex-wrap gap-2">{skills.map(skill => <span key={skill} className="rounded-lg border border-[#38BDF8]/25 bg-[#38BDF8]/10 px-2 py-1 text-xs text-[#38BDF8]">{skill}</span>)}{!skills.length && <p className="text-sm text-neutral-500">Upload a resume to populate this summary.</p>}</div>
      <button onClick={copy} className="flex items-center gap-2 rounded-xl bg-[#2cbb5d] px-4 py-2 text-sm font-semibold text-black">{copied ? <Check size={16} /> : <Copy size={16} />}{copied ? 'Copied' : 'Copy summary'}</button>
    </div>
  </div>;
};
