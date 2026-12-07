import React, { useEffect, useState } from 'react';
import { useParams, useNavigate } from 'react-router-dom';
import { Shield, AlertTriangle, CheckCircle, Download, ExternalLink, QrCode, Server, Globe, FileText } from 'lucide-react';
import { RadarChart, Radar, PolarGrid, PolarAngleAxis, ResponsiveContainer, Tooltip } from 'recharts';
import axiosInstance from '../api/axiosInstance';
import { useAuthStore } from '../store/authStore';

function VerdictBadge({ verdict, className = '' }) {
  return (
    <span className={`${
      verdict === 'DANGEROUS' ? 'badge-dangerous'
      : verdict === 'SUSPICIOUS' ? 'badge-suspicious'
      : 'badge-safe'
    } ${className}`}>
      {verdict}
    </span>
  );
}

function ThreatScoreGauge({ score }) {
  const color = score >= 70 ? '#F43F5E' : score >= 34 ? '#FBBF24' : '#10B981';
  const glow = score >= 70 ? 'rgba(244,63,94,0.3)' : score >= 34 ? 'rgba(251,191,36,0.3)' : 'rgba(16,185,129,0.3)';
  const pct = score;

  return (
    <div className="relative flex flex-col items-center justify-center p-4">
      {/* Background Glow */}
      <div className="absolute inset-0 rounded-full blur-2xl opacity-40" style={{ background: glow }} />
      
      <svg width="140" height="140" viewBox="0 0 120 120" className="relative z-10 drop-shadow-2xl">
        {/* Background track */}
        <circle cx="60" cy="60" r="50" fill="none" stroke="rgba(255,255,255,0.05)" strokeWidth="10" />
        {/* Score indicator */}
        <circle cx="60" cy="60" r="50" fill="none" stroke={color} strokeWidth="10"
          strokeDasharray={`${pct * 3.14} 314`}
          strokeDashoffset="0"
          strokeLinecap="round"
          transform="rotate(-90 60 60)"
          style={{ transition: 'stroke-dasharray 1.5s ease-out' }}
        />
        {/* Text */}
        <text x="60" y="58" textAnchor="middle" fill="#FFFFFF" fontSize="28" fontWeight="800" style={{ fontFamily: 'system-ui' }}>{score}</text>
        <text x="60" y="78" textAnchor="middle" fill="#94A3B8" fontSize="12" fontWeight="600" letterSpacing="1px">/ 100</text>
      </svg>
      <span className="mt-4 font-bold tracking-widest text-xs uppercase" style={{ color }}>Threat Score</span>
    </div>
  );
}

export default function ScanResultPage() {
  const { id } = useParams();
  const navigate = useNavigate();
  const { isAuthenticated } = useAuthStore();
  const [result, setResult] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [downloading, setDownloading] = useState(false);

  useEffect(() => {
    const load = async () => {
      try {
        const res = await axiosInstance.get(`/api/scan/${id}`);
        setResult(res.data);
      } catch (e) {
        setError(e.response?.data?.message || 'Failed to load scan result');
      } finally {
        setLoading(false);
      }
    };
    load();
  }, [id]);

  const handleDownloadReport = async () => {
    setDownloading(true);
    try {
      const res = await axiosInstance.get(`/api/scan/${id}/report`, { responseType: 'blob' });
      const url = URL.createObjectURL(res.data);
      const a = document.createElement('a');
      a.href = url;
      a.download = `QRSafe-Report-${id}.pdf`;
      a.click();
      URL.revokeObjectURL(url);
    } catch (e) {
      alert('Report generation failed');
    } finally {
      setDownloading(false);
    }
  };

  if (loading) return (
    <div className="flex flex-col items-center justify-center min-h-[60vh] animate-fade-in">
      <div className="relative w-20 h-20 mb-6 flex items-center justify-center">
        <div className="absolute inset-0 border-4 border-cyan-500/20 rounded-full" />
        <div className="absolute inset-0 border-4 border-cyan-400 border-t-transparent rounded-full animate-spin" />
        <Shield className="w-8 h-8 text-cyan-400 animate-pulse" />
      </div>
      <h2 className="text-xl font-bold text-white mb-2">Analyzing Payload</h2>
      <p className="text-slate-400 font-medium">Correlating threat intelligence...</p>
    </div>
  );

  if (error) return (
    <div className="max-w-2xl mx-auto px-6 py-20 text-center animate-slide-up">
      <div className="w-24 h-24 rounded-full bg-rose-500/10 flex items-center justify-center mx-auto mb-6 border border-rose-500/20 shadow-[0_0_40px_rgba(244,63,94,0.15)]">
        <AlertTriangle className="w-10 h-10 text-rose-500" />
      </div>
      <h2 className="text-2xl font-bold text-white mb-3">Analysis Failed</h2>
      <p className="text-slate-400 text-lg">{error}</p>
      <button onClick={() => navigate('/')} className="btn-primary mt-8">Try Another Scan</button>
    </div>
  );

  const { sessionId, filenameOriginal, qrCount, overallVerdict, latencyMs, qrResults } = result;

  const radarData = qrResults?.length ? [
    { subject: 'Heuristics', A: qrResults[0].threatScore * 0.5 },
    { subject: 'GSB', A: qrResults[0].gsbResult === 'MALICIOUS' ? 100 : 0 },
    { subject: 'SSL', A: qrResults[0].sslValid === false ? 80 : 10 },
    { subject: 'Domain Age', A: qrResults[0].domainAgeDays != null && qrResults[0].domainAgeDays < 30 ? 70 : 10 },
    { subject: 'VirusTotal', A: qrResults[0].virustotalSummary && qrResults[0].virustotalSummary !== 'VT_UNAVAILABLE' ? 60 : 0 },
  ] : [];

  return (
    <div className="max-w-6xl mx-auto px-6 py-12 animate-slide-up">
      
      {/* ── Header ── */}
      <div className="flex flex-col md:flex-row md:items-end justify-between gap-6 mb-12 border-b border-white/10 pb-8">
        <div>
          <div className="flex items-center gap-3 mb-2">
            <h1 className="text-3xl font-extrabold text-transparent bg-clip-text bg-gradient-to-r from-white to-slate-400 tracking-tight">Intelligence Report</h1>
            <VerdictBadge verdict={overallVerdict} className="ml-2 scale-110" />
          </div>
          <p className="text-slate-500 font-mono text-sm tracking-wider flex items-center gap-2">
            ID: <span className="text-slate-300">{sessionId}</span>
          </p>
        </div>
        
        <div className="flex items-center gap-4">
          <button onClick={() => navigate('/')} className="btn-ghost text-sm py-2.5">
            New Scan
          </button>
          {isAuthenticated && (
            <button onClick={handleDownloadReport} disabled={downloading}
              className="btn-primary py-2.5 shadow-[0_0_20px_rgba(255,255,255,0.1)]">
              <Download className="w-4 h-4" />
              {downloading ? 'Compiling...' : 'Export PDF'}
            </button>
          )}
        </div>
      </div>

      {/* ── Summary Dashboard ── */}
      <div className="grid grid-cols-2 md:grid-cols-4 gap-5 mb-12 stagger-1">
        {[
          { label: 'Target File', value: filenameOriginal || 'N/A', icon: FileText, color: 'text-cyan-400', bg: 'bg-cyan-400/10' },
          { label: 'Payloads Detected', value: qrCount ?? 0, icon: QrCode, color: 'text-purple-400', bg: 'bg-purple-400/10' },
          { label: 'Processing Time', value: `${latencyMs}ms`, icon: Server, color: 'text-emerald-400', bg: 'bg-emerald-400/10' },
          { label: 'Threat Level', value: overallVerdict, icon: Shield, color: overallVerdict === 'SAFE' ? 'text-emerald-400' : overallVerdict === 'DANGEROUS' ? 'text-rose-400' : 'text-amber-400', bg: overallVerdict === 'SAFE' ? 'bg-emerald-400/10' : overallVerdict === 'DANGEROUS' ? 'bg-rose-400/10' : 'bg-amber-400/10' },
        ].map(({ label, value, icon: Icon, color, bg }) => (
          <div key={label} className="card relative overflow-hidden flex flex-col justify-between">
            <div className="flex items-start justify-between mb-4">
              <span className="text-slate-400 text-xs font-bold uppercase tracking-wider">{label}</span>
              <div className={`p-2 rounded-xl ${bg} border border-white/5`}>
                <Icon className={`w-4 h-4 ${color}`} />
              </div>
            </div>
            <div className="text-2xl font-black text-white tracking-tight truncate" title={String(value)}>
              {value}
            </div>
          </div>
        ))}
      </div>

      {/* ── Detailed Findings ── */}
      <h2 className="text-lg font-bold text-white mb-6 uppercase tracking-widest text-slate-300 stagger-2">Identified Payloads</h2>
      
      {qrResults?.length === 0 ? (
        <div className="card flex flex-col items-center justify-center py-20 text-center border-dashed border-white/20 bg-white/[0.01]">
          <div className="w-16 h-16 rounded-full bg-emerald-500/10 flex items-center justify-center mb-4">
            <CheckCircle className="w-8 h-8 text-emerald-500" />
          </div>
          <h2 className="text-xl font-bold text-white mb-2">No QR Payloads Detected</h2>
          <p className="text-slate-400">The file was thoroughly scanned but no decodable QR patterns were found.</p>
        </div>
      ) : (
        <div className="space-y-8 stagger-3">
          {qrResults?.map((qr, i) => (
            <div key={qr.id || i} className="card relative overflow-hidden group hover:border-white/20 transition-all duration-500">
              
              {/* Status Indicator Line */}
              <div className={`absolute left-0 top-0 bottom-0 w-1 ${
                qr.verdict === 'DANGEROUS' ? 'bg-rose-500 shadow-[0_0_20px_rgba(244,63,94,1)]'
                : qr.verdict === 'SUSPICIOUS' ? 'bg-amber-500 shadow-[0_0_20px_rgba(245,158,11,1)]'
                : 'bg-emerald-500 shadow-[0_0_20px_rgba(16,185,129,1)]'
              }`} />

              <div className="flex flex-col lg:flex-row items-center gap-10 pl-4">
                
                {/* Left: Gauge */}
                <div className="flex-shrink-0 pt-4 lg:pt-0">
                  <ThreatScoreGauge score={qr.threatScore || 0} />
                </div>

                {/* Middle: Data */}
                <div className="flex-1 w-full space-y-6">
                  
                  {/* Header */}
                  <div className="flex flex-wrap items-center justify-between gap-4 border-b border-white/5 pb-4">
                    <div className="flex items-center gap-4">
                      <h3 className="text-white font-extrabold text-xl tracking-tight">Payload #{i + 1}</h3>
                      <VerdictBadge verdict={qr.verdict} />
                      {qr.pageNumber && (
                        <span className="text-xs font-semibold text-slate-400 bg-white/5 border border-white/10 px-2.5 py-1 rounded-md shadow-sm">Page {qr.pageNumber}</span>
                      )}
                    </div>
                  </div>

                  {/* URL Box */}
                  <div>
                    <span className="block text-xs font-bold text-slate-500 uppercase tracking-widest mb-2">Decoded Target</span>
                    <div className="bg-[#050810] border border-white/10 rounded-xl p-4 font-mono text-sm text-cyan-300 break-all shadow-inner flex items-center justify-between group-hover:border-cyan-500/30 transition-colors">
                      {qr.decodedUrl}
                      <a href={qr.decodedUrl} target="_blank" rel="noopener noreferrer"
                        className="flex-shrink-0 ml-4 p-2 rounded-lg bg-white/5 text-slate-400 hover:bg-cyan-500/20 hover:text-cyan-300 transition-all">
                        <ExternalLink className="w-4 h-4" />
                      </a>
                    </div>
                  </div>

                  {/* Metrics Grid */}
                  <div className="grid grid-cols-2 md:grid-cols-4 gap-4">
                    {[
                      { label: 'SSL Validation', value: qr.sslValid ? 'Verified' : 'Invalid/Missing', danger: !qr.sslValid },
                      { label: 'Domain Registration', value: qr.domainAgeDays != null ? `${qr.domainAgeDays} days ago` : 'Unknown', danger: qr.domainAgeDays != null && qr.domainAgeDays < 30 },
                      { label: 'Google Safe Browsing', value: qr.gsbResult || 'Unavailable', danger: qr.gsbResult === 'MALICIOUS' },
                      { label: 'VirusTotal Consensus', value: qr.virustotalSummary || 'Unavailable', danger: qr.virustotalSummary?.includes('/') && parseInt(qr.virustotalSummary) > 0 },
                    ].map((metric) => (
                      <div key={metric.label} className="bg-white/[0.02] border border-white/[0.04] rounded-xl p-3.5 hover:bg-white/[0.04] transition-colors">
                        <div className="text-slate-500 text-[10px] font-bold uppercase tracking-wider mb-1.5">{metric.label}</div>
                        <div className={`font-semibold text-sm ${metric.danger ? 'text-rose-400' : 'text-slate-200'}`}>
                          {metric.value}
                        </div>
                      </div>
                    ))}
                  </div>

                  {/* Flags */}
                  {qr.staticFlags?.length > 0 && (
                    <div className="pt-2 border-t border-white/5">
                      <span className="block text-[10px] font-bold text-slate-500 uppercase tracking-widest mb-2 flex items-center gap-1.5">
                        <AlertTriangle className="w-3 h-3" /> Heuristic Flags Triggered
                      </span>
                      <div className="flex flex-wrap gap-2">
                        {qr.staticFlags.map(flag => (
                          <span key={flag} className="text-xs font-semibold bg-rose-500/10 text-rose-400 border border-rose-500/20 px-3 py-1.5 rounded-lg shadow-sm">
                            {flag}
                          </span>
                        ))}
                      </div>
                    </div>
                  )}
                </div>

                {/* Right: Radar Chart */}
                {i === 0 && radarData.length > 0 && (
                  <div className="w-full lg:w-64 h-64 flex-shrink-0 mt-6 lg:mt-0 opacity-80 group-hover:opacity-100 transition-opacity">
                    <ResponsiveContainer width="100%" height="100%">
                      <RadarChart data={radarData} margin={{ top: 10, right: 10, bottom: 10, left: 10 }}>
                        <PolarGrid stroke="rgba(255,255,255,0.1)" />
                        <PolarAngleAxis dataKey="subject" tick={{ fill: '#94A3B8', fontSize: 11, fontWeight: 600 }} />
                        <Radar name="Threat Vector" dataKey="A" stroke="#22D3EE" strokeWidth={2} fill="url(#cyanGlow)" fillOpacity={0.4} />
                        <defs>
                          <radialGradient id="cyanGlow" cx="50%" cy="50%" r="50%">
                            <stop offset="0%" stopColor="#22D3EE" stopOpacity={0.8} />
                            <stop offset="100%" stopColor="#22D3EE" stopOpacity={0.1} />
                          </radialGradient>
                        </defs>
                        <Tooltip 
                          contentStyle={{ background: 'rgba(15, 23, 42, 0.95)', backdropFilter: 'blur(8px)', border: '1px solid rgba(255,255,255,0.1)', borderRadius: '12px', boxShadow: '0 10px 25px rgba(0,0,0,0.5)' }} 
                          itemStyle={{ color: '#22D3EE', fontWeight: 'bold' }} 
                        />
                      </RadarChart>
                    </ResponsiveContainer>
                  </div>
                )}
              </div>
            </div>
          ))}
        </div>
      )}
    </div>
  );
}
