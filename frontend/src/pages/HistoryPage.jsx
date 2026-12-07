import React, { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { History, QrCode, Clock, ChevronRight, Search } from 'lucide-react';
import axiosInstance from '../api/axiosInstance';

function VerdictBadge({ v }) {
  return (
    <span className={`${
      v === 'DANGEROUS' ? 'badge-dangerous'
      : v === 'SUSPICIOUS' ? 'badge-suspicious'
      : 'badge-safe'
    }`}>
      {v}
    </span>
  );
}

export default function HistoryPage() {
  const [sessions, setSessions] = useState([]);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    axiosInstance.get('/api/scan/history')
      .then(r => setSessions(r.data))
      .catch(() => {})
      .finally(() => setLoading(false));
  }, []);

  return (
    <div className="max-w-4xl mx-auto px-6 py-12 animate-slide-up">
      
      {/* ── Header ── */}
      <div className="flex items-center justify-between mb-10 pb-6 border-b border-white/10">
        <div className="flex items-center gap-4">
          <div className="w-12 h-12 rounded-2xl bg-cyan-500/10 border border-cyan-500/20 flex items-center justify-center shadow-[0_0_20px_rgba(34,211,238,0.15)]">
            <History className="w-6 h-6 text-cyan-400" />
          </div>
          <div>
            <h1 className="text-2xl font-extrabold text-white tracking-tight">Intelligence Log</h1>
            <span className="text-slate-400 text-sm font-medium">Recent 5 analysis sessions</span>
          </div>
        </div>
      </div>

      {/* ── Content ── */}
      {loading ? (
        <div className="flex justify-center py-20">
          <div className="w-12 h-12 border-4 border-cyan-500/20 border-t-cyan-400 rounded-full animate-spin shadow-[0_0_15px_rgba(34,211,238,0.2)]" />
        </div>
      ) : sessions.length === 0 ? (
        <div className="card flex flex-col items-center text-center py-24 border-dashed border-white/20 bg-white/[0.01]">
          <div className="w-20 h-20 bg-white/5 border border-white/10 rounded-full flex items-center justify-center mb-6">
            <Search className="w-8 h-8 text-slate-500" />
          </div>
          <h2 className="text-xl font-bold text-white mb-2">Log is Empty</h2>
          <p className="text-slate-400 text-sm mb-8 max-w-sm">No threat analysis sessions found. Upload a document or image to begin logging.</p>
          <Link to="/" className="btn-primary">Initiate Scan</Link>
        </div>
      ) : (
        <div className="space-y-3 stagger-1">
          {sessions.map(s => (
            <Link key={s.sessionId} to={`/scan/${s.sessionId}`}
              className="group relative flex flex-col md:flex-row md:items-center justify-between gap-6 p-5 rounded-2xl border border-white/5 bg-white/[0.02] hover:bg-white/[0.04] hover:border-white/15 transition-all duration-300 overflow-hidden shadow-sm hover:shadow-xl hover:shadow-black/20 hover:-translate-y-0.5">
              
              {/* Subtle verdict border left */}
              <div className={`absolute left-0 top-0 bottom-0 w-1 opacity-0 group-hover:opacity-100 transition-opacity ${
                s.overallVerdict === 'DANGEROUS' ? 'bg-rose-500 shadow-[0_0_10px_rgba(244,63,94,0.8)]'
                : s.overallVerdict === 'SUSPICIOUS' ? 'bg-amber-500 shadow-[0_0_10px_rgba(245,158,11,0.8)]'
                : 'bg-emerald-500 shadow-[0_0_10px_rgba(16,185,129,0.8)]'
              }`} />

              <div className="flex items-center gap-5 pl-2 md:pl-4">
                <div className="w-12 h-12 bg-white/5 rounded-xl flex flex-shrink-0 items-center justify-center border border-white/10 group-hover:border-white/20 transition-colors">
                  <QrCode className="w-5 h-5 text-slate-300 group-hover:text-cyan-400 transition-colors" />
                </div>
                <div>
                  <p className="text-white font-bold text-[15px] truncate max-w-[200px] md:max-w-xs mb-1 group-hover:text-cyan-50 transition-colors">
                    {s.filenameOriginal || 'N/A'}
                  </p>
                  <p className="text-slate-500 font-medium text-xs flex items-center gap-1.5">
                    <Clock className="w-3.5 h-3.5" />
                    {s.createdAt ? new Date(s.createdAt).toLocaleString(undefined, {
                      month: 'short', day: 'numeric', hour: '2-digit', minute: '2-digit'
                    }) : 'Unknown Time'}
                  </p>
                </div>
              </div>
              
              <div className="flex items-center gap-6 md:gap-8 ml-17 md:ml-0 pl-2 md:pl-0">
                <div className="flex flex-col items-end">
                  <span className="text-slate-300 font-semibold text-sm">{s.qrCount ?? 0}</span>
                  <span className="text-slate-500 text-[10px] uppercase tracking-wider font-bold">Payloads</span>
                </div>
                <div className="flex flex-col items-end hidden sm:flex">
                  <span className="text-slate-300 font-semibold text-sm">{s.latencyMs}</span>
                  <span className="text-slate-500 text-[10px] uppercase tracking-wider font-bold">ms Latency</span>
                </div>
                <div className="w-28 text-right flex-shrink-0">
                  <VerdictBadge v={s.overallVerdict || 'SAFE'} />
                </div>
                <div className="w-6 flex items-center justify-center">
                  <ChevronRight className="w-5 h-5 text-slate-600 group-hover:text-cyan-400 group-hover:translate-x-1 transition-all" />
                </div>
              </div>
            </Link>
          ))}
        </div>
      )}
    </div>
  );
}
