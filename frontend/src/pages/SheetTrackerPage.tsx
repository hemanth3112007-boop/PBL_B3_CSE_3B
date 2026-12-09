import React, { useMemo, useState } from 'react';
import { ArrowUpRight, CheckCircle2, Clock3, Circle, Filter, Sparkles } from 'lucide-react';
import { SheetTopic } from '../data/mockProfiles';
import { ProgressStatus } from '../types/api';

interface SheetTrackerPageProps {
  topics: SheetTopic[];
  taskProgress: Record<string, ProgressStatus>;
  onSetTaskStatus: (taskId: string, status: ProgressStatus) => void;
  missingSkills: string[];
  targetRoleLabel?: string;
  readinessPercentage: number;
  onNavigateToJdMatcher: () => void;
}

const STATUS_ORDER: ProgressStatus[] = ['NOT_STARTED', 'IN_PROGRESS', 'COMPLETED'];

const STATUS_BADGE: Record<ProgressStatus, { label: string; cls: string }> = {
  NOT_STARTED: {
    label: 'Not Started',
    cls: 'border-white/15 bg-white/5 text-neutral-300 hover:bg-white/10',
  },
  IN_PROGRESS: {
    label: 'In Progress',
    cls: 'border-amber-500/40 bg-amber-500/15 text-amber-300 hover:bg-amber-500/25',
  },
  COMPLETED: {
    label: 'Completed',
    cls: 'border-[#2cbb5d]/50 bg-[#2cbb5d]/20 text-[#2cbb5d] hover:bg-[#2cbb5d]/30',
  },
};

export const SheetTrackerPage: React.FC<SheetTrackerPageProps> = ({
  topics,
  taskProgress,
  onSetTaskStatus,
  missingSkills,
  targetRoleLabel,
  onNavigateToJdMatcher,
}) => {
  const [statusFilter, setStatusFilter] = useState<'ALL' | ProgressStatus>('ALL');
  const [showPracticeSheet, setShowPracticeSheet] = useState(missingSkills.length === 0);

  const gapTasks = useMemo(() => {
    return missingSkills.flatMap((skill) => {
      const slug = skill.toLowerCase().replace(/[^a-z0-9]+/g, '-').replace(/^-|-$/g, '');
      return [
        {
          id: `gap-${slug}-fundamentals`,
          skill,
          title: `Learn core concepts & documentation for ${skill}`,
          kind: 'Fundamentals',
          url: `https://www.google.com/search?q=${encodeURIComponent(skill + ' tutorial documentation')}`,
        },
        {
          id: `gap-${slug}-project`,
          skill,
          title: `Build a hands-on exercise or mini-project with ${skill}`,
          kind: 'Applied Practice',
          url: `https://github.com/search?q=${encodeURIComponent(skill + ' starter project')}`,
        },
      ];
    });
  }, [missingSkills]);

  const practiceTasks = useMemo(() => topics.flatMap((t) => t.tasks), [topics]);

  const activeTasks = showPracticeSheet
    ? [...gapTasks.map((g) => g.id), ...practiceTasks.map((p) => p.id)]
    : gapTasks.map((g) => g.id);

  const completedCount = activeTasks.filter((id) => taskProgress[id] === 'COMPLETED').length;
  const inProgressCount = activeTasks.filter((id) => taskProgress[id] === 'IN_PROGRESS').length;
  const totalCount = activeTasks.length;

  const getStatus = (id: string): ProgressStatus => taskProgress[id] || 'NOT_STARTED';

  const cycleStatus = (id: string) => {
    const current = getStatus(id);
    const next = STATUS_ORDER[(STATUS_ORDER.indexOf(current) + 1) % STATUS_ORDER.length];
    onSetTaskStatus(id, next);
  };

  const renderStatusControl = (taskId: string) => {
    const current = getStatus(taskId);
    return (
      <div className="flex items-center gap-1 shrink-0">
        {STATUS_ORDER.map((status) => {
          const active = current === status;
          const badge = STATUS_BADGE[status];
          return (
            <button
              key={status}
              type="button"
              onClick={() => onSetTaskStatus(taskId, status)}
              className={`px-2.5 py-1 rounded-lg border text-[11px] font-medium transition-colors ${
                active ? badge.cls : 'border-white/5 bg-transparent text-neutral-500 hover:text-neutral-300'
              }`}
            >
              {badge.label}
            </button>
          );
        })}
      </div>
    );
  };

  return (
    <div className="min-h-screen bg-[var(--bg-primary)] px-6 py-7 text-[#F8FAFC] sm:px-9 space-y-6">
      <div className="rounded-2xl border border-white/10 bg-[#0A0A0A] p-6">
        <p className="text-xs font-mono uppercase tracking-widest text-[#2cbb5d]">
          05 // Bridge Roadmap
        </p>
        <h1 className="mt-1 text-2xl font-bold">
          Skill-Gap Closure Roadmap{targetRoleLabel ? ` · ${targetRoleLabel}` : ''}
        </h1>
        <p className="mt-2 text-sm text-neutral-400">
          Track learning and practice tasks (<span className="text-neutral-200">Not Started → In Progress → Completed</span>) to close your identified skill gaps. Progress is saved to your account.
        </p>

        <div className="mt-5 flex flex-wrap items-center gap-5">
          <div className="flex items-center gap-2">
            <CheckCircle2 className="w-4 h-4 text-[#2cbb5d]" />
            <span className="font-mono text-lg font-semibold text-[#2cbb5d]">{completedCount}</span>
            <span className="text-xs text-neutral-400">Completed</span>
          </div>
          <div className="flex items-center gap-2">
            <Clock3 className="w-4 h-4 text-amber-400" />
            <span className="font-mono text-lg font-semibold text-amber-400">{inProgressCount}</span>
            <span className="text-xs text-neutral-400">In Progress</span>
          </div>
          <div className="flex items-center gap-2">
            <Circle className="w-4 h-4 text-neutral-500" />
            <span className="font-mono text-lg font-semibold text-neutral-300">
              {Math.max(0, totalCount - completedCount - inProgressCount)}
            </span>
            <span className="text-xs text-neutral-400">Not Started</span>
          </div>
          <div className="h-2 w-48 overflow-hidden rounded-full bg-white/10">
            <div
              className="h-full bg-[#2cbb5d] transition-all"
              style={{ width: `${totalCount ? (completedCount / totalCount) * 100 : 0}%` }}
            />
          </div>
        </div>
      </div>

      <div className="flex flex-wrap items-center justify-between gap-3 rounded-2xl border border-white/10 bg-[#0A0A0A] p-4">
        <div className="flex flex-wrap items-center gap-3">
          <Filter size={16} className="text-[#38BDF8]" />
          <label className="text-xs text-neutral-400">
            Status
            <select
              value={statusFilter}
              onChange={(e) => setStatusFilter(e.target.value as 'ALL' | ProgressStatus)}
              className="ml-2 rounded-lg border border-white/10 bg-[#141414] px-3 py-1.5 text-white"
            >
              <option value="ALL">All statuses</option>
              <option value="NOT_STARTED">Not Started</option>
              <option value="IN_PROGRESS">In Progress</option>
              <option value="COMPLETED">Completed</option>
            </select>
          </label>
        </div>

        <button
          type="button"
          onClick={() => setShowPracticeSheet((prev) => !prev)}
          className="px-3 py-1.5 rounded-lg border border-white/10 bg-[#141414] text-xs text-neutral-300 hover:text-white"
        >
          {showPracticeSheet ? 'Hide Foundational Practice Sheet' : 'Show Foundational Practice Sheet'}
        </button>
      </div>

      {/* Personalized Missing-Skill Tasks */}
      <section className="overflow-hidden rounded-2xl border border-sky-500/25 bg-[#0A0A0A]">
        <div className="border-b border-white/10 bg-[#101010] px-5 py-3 flex items-center justify-between">
          <h2 className="text-sm font-semibold flex items-center gap-2 text-sky-300">
            <Sparkles className="w-4 h-4" />
            <span>Personalized Gap-Closure Tasks ({gapTasks.length})</span>
          </h2>
          {missingSkills.length === 0 && (
            <button
              type="button"
              onClick={onNavigateToJdMatcher}
              className="text-xs text-sky-400 hover:underline"
            >
              Run Job Role Matching to populate missing skills
            </button>
          )}
        </div>

        {gapTasks.length === 0 ? (
          <div className="p-5 text-sm text-neutral-400">
            No missing-skill tasks yet. Run <button type="button" onClick={onNavigateToJdMatcher} className="text-sky-400 underline">Job Role Matching</button> or <span className="text-neutral-200">Skill-Gap Report</span> to generate tasks for your target role.
          </div>
        ) : (
          <div className="divide-y divide-white/5">
            {gapTasks
              .filter((t) => statusFilter === 'ALL' || getStatus(t.id) === statusFilter)
              .map((task) => {
                const st = getStatus(task.id);
                return (
                  <div key={task.id} className="flex flex-wrap items-center gap-4 px-5 py-3.5 hover:bg-white/[.03]">
                    <button
                      type="button"
                      onClick={() => cycleStatus(task.id)}
                      className="min-w-0 flex-1 text-left"
                    >
                      <p className={`text-sm font-medium ${st === 'COMPLETED' ? 'text-neutral-500 line-through' : 'text-white'}`}>
                        {task.title}
                      </p>
                      <p className="mt-1 text-xs text-neutral-400">
                        Missing Skill: <span className="text-amber-300">{task.skill}</span> · {task.kind}
                      </p>
                    </button>
                    {renderStatusControl(task.id)}
                    <a
                      href={task.url}
                      target="_blank"
                      rel="noreferrer"
                      aria-label={`Open resources for ${task.skill}`}
                      className="rounded-lg border border-white/10 p-2 text-[#38BDF8] hover:bg-white/10"
                    >
                      <ArrowUpRight size={16} />
                    </a>
                  </div>
                );
              })}
          </div>
        )}
      </section>

      {/* Optional Foundational Practice Sheet */}
      {showPracticeSheet && (
        <div className="space-y-4">
          {topics.map((topic) => {
            const tasks = topic.tasks.filter(
              (task) => statusFilter === 'ALL' || getStatus(task.id) === statusFilter
            );
            if (!tasks.length) return null;
            return (
              <section key={topic.id} className="overflow-hidden rounded-2xl border border-white/10 bg-[#0A0A0A]">
                <div className="border-b border-white/10 bg-[#101010] px-5 py-3">
                  <h2 className="text-sm font-semibold">{topic.title}</h2>
                </div>
                <div className="divide-y divide-white/5">
                  {tasks.map((task) => {
                    const st = getStatus(task.id);
                    return (
                      <div key={task.id} className="flex flex-wrap items-center gap-4 px-5 py-3 hover:bg-white/[.03]">
                        <div className="min-w-0 flex-1">
                          <p className={`text-sm ${st === 'COMPLETED' ? 'text-neutral-500 line-through' : 'text-white'}`}>
                            {task.title}
                          </p>
                          <p className="mt-1 text-xs text-neutral-500">
                            {task.targetSkill} · {task.difficulty} · {task.platform}
                          </p>
                        </div>
                        {renderStatusControl(task.id)}
                        <a
                          href={task.url}
                          target="_blank"
                          rel="noreferrer"
                          aria-label={`Open ${task.title}`}
                          className="rounded-lg border border-white/10 p-2 text-[#38BDF8] hover:bg-white/10"
                        >
                          <ArrowUpRight size={16} />
                        </a>
                      </div>
                    );
                  })}
                </div>
              </section>
            );
          })}
        </div>
      )}
    </div>
  );
};
