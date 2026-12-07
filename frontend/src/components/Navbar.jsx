import React, { useState } from 'react';
import { Link, useNavigate, useLocation } from 'react-router-dom';
import { Shield, LogOut, Menu, X } from 'lucide-react';
import { useAuthStore } from '../store/authStore';
import axiosInstance from '../api/axiosInstance';

export default function Navbar() {
  const { isAuthenticated, user, clearAuth } = useAuthStore();
  const [menuOpen, setMenuOpen] = useState(false);
  const navigate = useNavigate();
  const location = useLocation();

  const handleLogout = async () => {
    try { await axiosInstance.post('/api/auth/logout'); } catch (e) {}
    clearAuth();
    navigate('/login');
  };

  const navLinks = [
    { to: '/', label: 'Scan' },
    ...(isAuthenticated ? [
      { to: '/history', label: 'History' },
    ] : []),
  ];

  return (
    <nav style={{ background: 'rgba(8,8,15,0.75)', borderBottom: '1px solid rgba(255,255,255,0.06)' }}
      className="sticky top-0 z-50 backdrop-blur-2xl">
      <div className="max-w-6xl mx-auto px-5 sm:px-8">
        <div className="flex items-center justify-between h-[60px]">

          {/* Logo */}
          <Link to="/" className="flex items-center gap-2.5">
            <div className="w-7 h-7 rounded-lg flex items-center justify-center"
              style={{ background: 'rgba(255,255,255,0.1)', border: '1px solid rgba(255,255,255,0.12)' }}>
              <Shield className="w-3.5 h-3.5 text-white" />
            </div>
            <span className="font-bold text-white text-sm tracking-tight">QR Safe</span>
          </Link>

          {/* Desktop Nav */}
          <div className="hidden md:flex items-center gap-0.5">
            {navLinks.map(({ to, label }) => (
              <Link
                key={to}
                to={to}
                className="px-4 py-2 rounded-lg text-sm transition-all duration-200"
                style={{
                  color: location.pathname === to ? '#FFFFFF' : 'rgba(255,255,255,0.45)',
                  background: location.pathname === to ? 'rgba(255,255,255,0.08)' : 'transparent',
                  fontWeight: location.pathname === to ? '600' : '400',
                }}
                onMouseEnter={e => {
                  if (location.pathname !== to) e.currentTarget.style.color = 'rgba(255,255,255,0.8)';
                }}
                onMouseLeave={e => {
                  if (location.pathname !== to) e.currentTarget.style.color = 'rgba(255,255,255,0.45)';
                }}
              >
                {label}
              </Link>
            ))}
          </div>

          {/* Auth */}
          <div className="hidden md:flex items-center gap-3">
            {isAuthenticated ? (
              <>
                <span className="text-sm" style={{ color: 'rgba(255,255,255,0.35)' }}>
                  {user?.email}
                </span>
                <button onClick={handleLogout}
                  className="flex items-center gap-1.5 text-sm px-3 py-1.5 rounded-lg transition-all"
                  style={{ color: 'rgba(255,255,255,0.45)', border: '1px solid rgba(255,255,255,0.08)' }}
                  onMouseEnter={e => {
                    e.currentTarget.style.color = '#fff';
                    e.currentTarget.style.background = 'rgba(255,255,255,0.05)';
                  }}
                  onMouseLeave={e => {
                    e.currentTarget.style.color = 'rgba(255,255,255,0.45)';
                    e.currentTarget.style.background = 'transparent';
                  }}>
                  <LogOut className="w-3.5 h-3.5" />
                  Logout
                </button>
              </>
            ) : (
              <>
                <Link to="/login"
                  className="text-sm px-4 py-2 rounded-lg transition-all"
                  style={{ color: 'rgba(255,255,255,0.5)' }}
                  onMouseEnter={e => e.currentTarget.style.color = '#fff'}
                  onMouseLeave={e => e.currentTarget.style.color = 'rgba(255,255,255,0.5)'}>
                  Sign in
                </Link>
                <Link to="/register" className="btn-primary text-xs px-5 py-2">
                  Get started
                </Link>
              </>
            )}
          </div>

          {/* Mobile toggle */}
          <button className="md:hidden" style={{ color: 'rgba(255,255,255,0.5)' }}
            onClick={() => setMenuOpen(!menuOpen)}>
            {menuOpen ? <X className="w-5 h-5" /> : <Menu className="w-5 h-5" />}
          </button>
        </div>

        {/* Mobile Menu */}
        {menuOpen && (
          <div className="md:hidden pb-4 pt-3 space-y-0.5"
            style={{ borderTop: '1px solid rgba(255,255,255,0.05)' }}>
            {navLinks.map(({ to, label }) => (
              <Link key={to} to={to} onClick={() => setMenuOpen(false)}
                className="block px-3 py-2.5 text-sm rounded-lg transition-all"
                style={{ color: location.pathname === to ? '#fff' : 'rgba(255,255,255,0.5)' }}>
                {label}
              </Link>
            ))}
            <div className="pt-2">
              {isAuthenticated
                ? <button onClick={handleLogout}
                    className="flex items-center gap-2 px-3 py-2.5 text-sm rounded-lg w-full"
                    style={{ color: '#FF4D6A' }}>
                    <LogOut className="w-3.5 h-3.5" /> Logout
                  </button>
                : <Link to="/login" onClick={() => setMenuOpen(false)}
                    className="btn-primary block text-center text-sm mt-2">
                    Sign in
                  </Link>
              }
            </div>
          </div>
        )}
      </div>
    </nav>
  );
}
