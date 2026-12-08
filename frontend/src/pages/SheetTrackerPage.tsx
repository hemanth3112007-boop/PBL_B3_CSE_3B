import React, { useState } from 'react';
import { ArrowUpRight, Check, Filter } from 'lucide-react';
import { SheetTopic, TargetRole } from '../data/mockProfiles';

interface SheetTrackerPageProps {
  topics: SheetTopic[];
  completedTaskIds: Set<string>;
  onToggleTask: (taskId: string) => void;
  targetRole: TargetRole;
  readinessPercentage: number;
}

export const SheetTrackerPage: React.FC<SheetTrackerPageProps> = ({ topics, completedTaskIds, onToggleTask }) => {
  const [topicId, setTopicId] = useState('ALL');
  const [difficulty, setDifficulty] = useState('ALL');
  const allTasks = topics.flatMap((topic) => topic.tasks);
  const completed = allTasks.filter((task) => completedTaskIds.has(task.id)).length;
  const visible = topics.filter((topic) => topicId === 'ALL' || topic.id === topicId);
  return <div className="min-h-screen bg-[var(--bg-primary)] px-6 py-7 text-[#F8FAFC] sm:px-9 space-y-6">
    <div className="rounded-2xl border border-white/10 bg-[#0A0A0A] p-6">
      <p className="text-xs font-mono uppercase tracking-widest text-[#2cbb5d]">Learning & practice</p>
      <h1 className="mt-1 text-2xl font-bold">Practice sheet</h1>
      <p className="mt-2 text-sm text-neutral-400">Curated practice tasks. Your completion choices are saved to your account; completing a task is self reported.</p>
      <div className="mt-5 flex flex-wrap items-center gap-4"><span className="font-mono text-2xl font-semibold text-[#2cbb5d]">{completed}/{allTasks.length}</span><span className="text-sm text-neutral-400">tasks completed</span><div className="h-2 w-48 overflow-hidden rounded-full bg-white/10"><div className="h-full bg-[#2cbb5d]" style={{ width: `${allTasks.length ? completed / allTasks.length * 100 : 0}%` }} /></div></div>
    </div>
    <div className="flex flex-wrap items-center gap-3 rounded-2xl border border-white/10 bg-[#0A0A0A] p-4">
      <Filter size={16} className="text-[#38BDF8]" />
      <label className="text-xs text-neutral-400">Topic <select value={topicId} onChange={(event) => setTopicId(event.target.value)} className="ml-2 rounded-lg border border-white/10 bg-[#141414] px-3 py-2 text-white"><option value="ALL">All topics</option>{topics.map((topic) => <option value={topic.id} key={topic.id}>{topic.title}</option>)}</select></label>
      <label className="text-xs text-neutral-400">Difficulty <select value={difficulty} onChange={(event) => setDifficulty(event.target.value)} className="ml-2 rounded-lg border border-white/10 bg-[#141414] px-3 py-2 text-white"><option value="ALL">All levels</option><option>Easy</option><option>Medium</option><option>Hard</option></select></label>
    </div>
    <div className="space-y-4">{visible.map((topic) => {
      const tasks = topic.tasks.filter((task) => difficulty === 'ALL' || task.difficulty === difficulty);
      if (!tasks.length) return null;
      return <section key={topic.id} className="overflow-hidden rounded-2xl border border-white/10 bg-[#0A0A0A]">
        <div className="border-b border-white/10 bg-[#101010] px-5 py-3"><h2 className="text-sm font-semibold">{topic.title}</h2></div>
        <div className="divide-y divide-white/5">{tasks.map((task) => <div key={task.id} className="flex items-center gap-4 px-5 py-3 hover:bg-white/[.03]">
          <button type="button" onClick={() => onToggleTask(task.id)} aria-label={`${completedTaskIds.has(task.id) ? 'Mark incomplete' : 'Mark complete'}: ${task.title}`} className={`flex h-6 w-6 shrink-0 items-center justify-center rounded-md border ${completedTaskIds.has(task.id) ? 'border-[#2cbb5d] bg-[#2cbb5d] text-black' : 'border-white/25'}`}>{completedTaskIds.has(task.id) && <Check size={15} />}</button>
          <div className="min-w-0 flex-1"><p className={`text-sm ${completedTaskIds.has(task.id) ? 'text-neutral-500 line-through' : 'text-white'}`}>{task.title}</p><p className="mt-1 text-xs text-neutral-500">{task.targetSkill} · {task.difficulty} · {task.platform}</p></div>
          <a href={task.url} target="_blank" rel="noreferrer" aria-label={`Open ${task.title}`} className="rounded-lg border border-white/10 p-2 text-[#38BDF8] hover:bg-white/10"><ArrowUpRight size={16} /></a>
        </div>)}</div>
      </section>;
    })}</div>
  </div>;
};
