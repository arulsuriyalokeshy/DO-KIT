import React, { useState } from 'react';
import {
  FileText,
  Lock,
  Mail,
  User,
  ArrowRight,
  ShieldCheck,
  FileSearch,
  FileCheck2,
} from 'lucide-react';
import { authApi, tokenStorage } from '../services/api';
import type { UserResponse } from '../types/api';

interface AuthPageProps {
  onAuthenticated: (user: UserResponse) => void;
}

export const AuthPage: React.FC<AuthPageProps> = ({ onAuthenticated }) => {
  const [mode, setMode] = useState<'login' | 'register'>('login');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [fullName, setFullName] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    setLoading(true);
    try {
      const auth =
        mode === 'login'
          ? await authApi.login(email, password)
          : await authApi.register(email, password, fullName);
      tokenStorage.saveSession(auth);
      const user = auth.user || (await authApi.me());
      onAuthenticated(user);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Authentication failed');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="auth-shell">
      <div className="auth-hero">
        <div className="auth-brand-row">
          <div className="logo-mark sm">
            <FileText size={18} />
          </div>
          <span className="auth-brand-title">DOKit</span>
          <span className="auth-brand-divider" />
          <span className="auth-brand-sub">Document Operations</span>
        </div>

        <h1>Structured document extraction, analysis, and reporting.</h1>
        <p className="hero-sub">
          Upload PDF, DOCX, and plain-text files into an isolated, auditable processing pipeline.
          Review readability metrics, extract key terms, and export standardized PDF intelligence
          reports.
        </p>

        <div className="capability-list">
          <div className="capability-item">
            <div className="capability-icon">
              <FileSearch size={17} />
            </div>
            <div>
              <strong>Multi-Format Parsing</strong>
              <span>Reliable text extraction for PDF, DOCX, and TXT files via PDFBox and Apache Tika.</span>
            </div>
          </div>

          <div className="capability-item">
            <div className="capability-icon">
              <FileCheck2 size={17} />
            </div>
            <div>
              <strong>Automated Analytics &amp; Reports</strong>
              <span>Word, sentence, and reading-time metrics alongside downloadable A4 PDF summaries.</span>
            </div>
          </div>

          <div className="capability-item">
            <div className="capability-icon">
              <ShieldCheck size={17} />
            </div>
            <div>
              <strong>Gateway Security &amp; Audit Trail</strong>
              <span>JWT-authenticated access, rate limiting, and full status transition history per file.</span>
            </div>
          </div>
        </div>
      </div>

      <div className="auth-card">
        <div className="auth-card-header">
          <div>
            <h2>{mode === 'login' ? 'Sign in to DOKit' : 'Create an account'}</h2>
            <p>
              {mode === 'login'
                ? 'Enter your credentials to access your document workspace.'
                : 'Register a workspace account to start processing documents.'}
            </p>
          </div>
        </div>

        <div className="auth-tabs">
          <button
            type="button"
            className={mode === 'login' ? 'active' : ''}
            onClick={() => {
              setMode('login');
              setError(null);
            }}
          >
            Sign In
          </button>
          <button
            type="button"
            className={mode === 'register' ? 'active' : ''}
            onClick={() => {
              setMode('register');
              setError(null);
            }}
          >
            Register
          </button>
        </div>

        {error && <div className="alert-error">{error}</div>}

        <form onSubmit={handleSubmit} className="auth-form">
          {mode === 'register' && (
            <label className="field">
              <span>Full Name</span>
              <div className="input-wrap">
                <User size={16} />
                <input
                  type="text"
                  required
                  placeholder="Alex Mercer"
                  value={fullName}
                  onChange={(e) => setFullName(e.target.value)}
                />
              </div>
            </label>
          )}

          <label className="field">
            <span>Email Address</span>
            <div className="input-wrap">
              <Mail size={16} />
              <input
                type="email"
                required
                placeholder="name@company.com"
                value={email}
                onChange={(e) => setEmail(e.target.value)}
              />
            </div>
          </label>

          <label className="field">
            <span>Password</span>
            <div className="input-wrap">
              <Lock size={16} />
              <input
                type="password"
                required
                minLength={8}
                placeholder="Minimum 8 characters"
                value={password}
                onChange={(e) => setPassword(e.target.value)}
              />
            </div>
          </label>

          <button type="submit" className="btn-primary btn-full" disabled={loading}>
            <span>{loading ? 'Authenticating...' : mode === 'login' ? 'Sign In' : 'Create Account'}</span>
            <ArrowRight size={16} />
          </button>
        </form>
      </div>
    </div>
  );
};
