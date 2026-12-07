import React, { useState, useCallback } from 'react';
import { useNavigate, Link } from 'react-router-dom';
import { Upload, FileImage, FileText, ArrowRight, Scan, ScanLine, ShieldCheck, FileBarChart2 } from 'lucide-react';
import { useDropzone } from 'react-dropzone';
import axiosInstance from '../api/axiosInstance';
import { useAuthStore } from '../store/authStore';

export default function HomePage() {
  const [uploading, setUploading] = useState(false);
  const [error, setError]         = useState(null);
  const [progress, setProgress]   = useState(0);
  const navigate = useNavigate();
  const { isAuthenticated } = useAuthStore();

  const onDrop = useCallback(async (acceptedFiles) => {
    if (!acceptedFiles.length) return;
    const file = acceptedFiles[0];
    setUploading(true); setError(null); setProgress(0);
    const formData = new FormData();
    formData.append('file', file);
    try {
      const res = await axiosInstance.post('/api/scan/upload', formData, {
        headers: { 'Content-Type': 'multipart/form-data' },
        onUploadProgress: (e) => setProgress(Math.round((e.loaded * 100) / e.total)),
      });
      navigate(`/scan/${res.data.sessionId}`);
    } catch (e) {
      setError(e.response?.data?.message || 'Upload failed. Please try again.');
    } finally { setUploading(false); setProgress(0); }
  }, [navigate]);

  const { getRootProps, getInputProps, isDragActive } = useDropzone({
    onDrop,
    accept: {
      'image/*': ['.jpg', '.jpeg', '.png', '.webp', '.bmp', '.tiff'],
      ...(isAuthenticated ? { 'application/pdf': ['.pdf'] } : {}),
    },
    maxFiles: 1,
    disabled: uploading,
  });

  const steps = [
    {
      icon: Upload,
      step: '01',
      title: 'Upload your file',
      body: 'Drag & drop any image or PDF. We instantly isolate and extract embedded QR codes with pinpoint accuracy.',
      color: 'rgba(34, 211, 238, 0.1)', // Cyan accent
      iconColor: '#22D3EE'
    },
    {
      icon: ScanLine,
      step: '02',
      title: 'Deep Threat Analysis',
      body: 'Our ML models analyze heuristic patterns while simultaneously querying Google Safe Browsing and VirusTotal.',
      color: 'rgba(139, 92, 246, 0.1)', // Purple accent
      iconColor: '#A78BFA'
    },
    {
      icon: FileBarChart2,
      step: '03',
      title: 'Actionable Verdicts',
      body: 'Receive a definitive threat score and a professional, downloadable PDF report within seconds.',
      color: 'rgba(16, 185, 129, 0.1)', // Emerald accent
      iconColor: '#34D399'
    },
  ];

  return (
    <div className="min-h-screen mesh-bg relative flex flex-col items-center">
      
      {/* ── Hero Section ── */}
      <div className="relative z-10 w-full max-w-5xl px-6 pt-32 pb-20 text-center animate-slide-up opacity-0">
        
        {/* Premium Badge */}
        <div className="inline-flex items-center gap-2 mb-8 px-5 py-2 rounded-full border border-white/10 bg-white/5 backdrop-blur-md shadow-lg shadow-black/20">
          <ShieldCheck className="w-4 h-4 text-emerald-400" />
          <span className="text-xs font-semibold tracking-wide text-slate-300 uppercase">Enterprise-Grade QR Security</span>
        </div>

        {/* Hero Headline */}
        <h1 className="font-extrabold tracking-tight leading-[1.05] mb-8 text-transparent bg-clip-text bg-gradient-to-br from-white via-slate-200 to-slate-500"
            style={{ fontSize: 'clamp(3rem, 8vw, 5.5rem)' }}>
          Is that QR code <br /> actually safe?
        </h1>

        <p className="mx-auto max-w-2xl text-lg md:text-xl text-slate-400 font-medium leading-relaxed mb-16">
          Instantly detect phishing attempts and malicious payloads hidden in QR codes. Built for professionals who demand certainty.
        </p>

        {/* ── Upload Dropzone ── */}
        <div className="w-full max-w-2xl mx-auto animate-slide-up stagger-1 opacity-0">
          <div
            {...getRootProps()}
            id="upload-dropzone"
            className="group relative rounded-3xl p-1 transition-all duration-500 hover:scale-[1.02]"
            style={{
              background: isDragActive ? 'linear-gradient(135deg, #22D3EE, #8B5CF6)' : 'transparent',
              opacity: uploading ? 0.6 : 1,
              cursor: uploading ? 'not-allowed' : 'pointer',
            }}
          >
            {/* Inner Glass Box */}
            <div className="relative bg-[#0A0F1C]/90 backdrop-blur-2xl border border-white/10 rounded-[22px] p-12 overflow-hidden shadow-2xl transition-all duration-300 group-hover:border-white/20">
              
              <input {...getInputProps()} />

              {uploading ? (
                <div className="flex flex-col items-center gap-6 animate-pulse">
                  <div className="relative flex items-center justify-center w-20 h-20 rounded-2xl bg-white/5 border border-white/10 shadow-[0_0_30px_rgba(34,211,238,0.2)]">
                    <Scan className="w-8 h-8 text-cyan-400" />
                  </div>
                  <div className="text-center">
                    <h3 className="text-lg font-bold text-white mb-1">Analyzing Document</h3>
                    <p className="text-sm text-slate-400">Extracting and scoring payloads...</p>
                  </div>
                  {/* Progress Bar */}
                  <div className="w-full max-w-[240px] h-1.5 rounded-full bg-white/10 overflow-hidden">
                    <div className="h-full bg-gradient-to-r from-cyan-400 to-blue-500 transition-all duration-300" style={{ width: `${progress}%` }} />
                  </div>
                </div>
              ) : (
                <div className="flex flex-col items-center gap-6">
                  <div className="w-20 h-20 rounded-2xl flex items-center justify-center bg-white/5 border border-white/10 transition-transform duration-500 group-hover:-translate-y-2 group-hover:shadow-[0_10px_30px_rgba(255,255,255,0.05)]">
                    <Upload className={`w-8 h-8 transition-colors duration-300 ${isDragActive ? 'text-cyan-400' : 'text-slate-300'}`} />
                  </div>
                  
                  <div className="text-center">
                    <p className="text-xl font-bold text-white mb-2">
                      {isDragActive ? 'Drop to scan instantly' : 'Drag & Drop to scan'}
                    </p>
                    <p className="text-sm text-slate-400">or click to browse files</p>
                  </div>

                  <div className="flex flex-wrap justify-center gap-3 mt-2">
                    {[
                      { icon: FileImage, label: 'Images (JPG, PNG, WebP)' },
                      { icon: FileText, label: isAuthenticated ? 'PDF Documents' : 'PDF (Requires Login)', muted: !isAuthenticated },
                    ].map(({ icon: Icon, label, muted }) => (
                      <span key={label} className={`flex items-center gap-2 text-xs font-medium px-4 py-2 rounded-xl border transition-colors ${muted ? 'bg-white/5 border-white/5 text-slate-500' : 'bg-white/10 border-white/10 text-slate-300'}`}>
                        <Icon className="w-4 h-4" /> {label}
                      </span>
                    ))}
                  </div>
                </div>
              )}
            </div>
          </div>

          {/* Error Message */}
          {error && (
            <div className="mt-6 p-4 rounded-2xl bg-rose-500/10 border border-rose-500/20 text-rose-400 text-sm font-medium flex items-center justify-center animate-slide-up">
              {error}
            </div>
          )}
        </div>
      </div>

      {/* ── Features Grid ── */}
      <div className="relative z-10 w-full max-w-6xl mx-auto px-6 pb-32 animate-slide-up stagger-2 opacity-0">
        <div className="grid grid-cols-1 md:grid-cols-3 gap-6 lg:gap-8">
          {steps.map(({ icon: Icon, step, title, body, color, iconColor }, idx) => (
            <div key={step} className="card group relative overflow-hidden text-left flex flex-col h-full hover:shadow-2xl hover:shadow-black/50 transition-all duration-500">
              
              {/* Background Glow */}
              <div className="absolute -top-24 -right-24 w-48 h-48 rounded-full blur-3xl opacity-20 transition-opacity duration-500 group-hover:opacity-40" style={{ background: iconColor }} />
              
              {/* Top Row: Icon & Step */}
              <div className="flex justify-between items-start mb-8 relative z-10">
                <div className="w-14 h-14 rounded-2xl flex items-center justify-center border border-white/10 transition-transform duration-500 group-hover:scale-110" style={{ background: color }}>
                  <Icon className="w-6 h-6" style={{ color: iconColor }} />
                </div>
                <span className="text-4xl font-black text-white/5 tracking-tighter select-none">{step}</span>
              </div>
              
              <h3 className="text-xl font-bold text-white mb-3 relative z-10">{title}</h3>
              <p className="text-slate-400 text-sm leading-relaxed font-medium relative z-10">
                {body}
              </p>
            </div>
          ))}
        </div>
      </div>

    </div>
  );
}
