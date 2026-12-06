import React, { useCallback, useEffect, useRef, useState } from 'react';
import {
  Bell,
  CheckCheck,
  Eye,
  FileCheck2,
  FileDown,
  FileText,
  FileUp,
  LogOut,
  RefreshCw,
  RotateCw,
  Search,
  BarChart3,
  Trash2,
  AlertTriangle,
  Clock,
  Loader2,
} from 'lucide-react';
import { authApi, documentApi, notificationApi } from '../services/api';
import type {
  DocumentMetadata,
  DocumentSummaryStats,
  NotificationItem,
  UserResponse,
} from '../types/api';
import { DocumentModal } from './DocumentModal';

interface DashboardPageProps {
  user: UserResponse;
  onLogout: () => void;
}

export const DashboardPage: React.FC<DashboardPageProps> = ({ user, onLogout }) => {
  const [documents, setDocuments] = useState<DocumentMetadata[]>([]);
  const [stats, setStats] = useState<DocumentSummaryStats>({
    totalDocuments: 0,
    completedDocuments: 0,
    processingDocuments: 0,
    failedDocuments: 0,
    totalWordsAnalyzed: 0,
  });
  const [notifications, setNotifications] = useState<NotificationItem[]>([]);
  const [unreadCount, setUnreadCount] = useState(0);
  const [showNotifications, setShowNotifications] = useState(false);

  const [statusFilter, setStatusFilter] = useState('ALL');
  const [search, setSearch] = useState('');
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);

  const [loading, setLoading] = useState(true);
  const [uploading, setUploading] = useState(false);
  const [dragActive, setDragActive] = useState(false);
  const [toast, setToast] = useState<{ type: 'success' | 'error'; text: string } | null>(null);
  const [selectedDoc, setSelectedDoc] = useState<DocumentMetadata | null>(null);

  const fileInputRef = useRef<HTMLInputElement>(null);

  const showToast = (type: 'success' | 'error', text: string) => {
    setToast({ type, text });
    setTimeout(() => setToast(null), 4000);
  };

  const loadData = useCallback(async () => {
    try {
      const [docsPage, summary, notifs, unread] = await Promise.all([
        documentApi.list({ status: statusFilter, search, page, size: 10 }),
        documentApi.summary(),
        notificationApi.list(),
        notificationApi.unreadCount(),
      ]);
      setDocuments(docsPage.content);
      setTotalPages(docsPage.totalPages);
      setStats(summary);
      setNotifications(notifs);
      setUnreadCount(unread);
    } catch (err) {
      console.error('Failed to refresh dashboard data', err);
    } finally {
      setLoading(false);
    }
  }, [statusFilter, search, page]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  // Auto-poll every 2.5s when any document is still processing/uploaded
  useEffect(() => {
    const hasPending = documents.some((d) => d.status === 'UPLOADED' || d.status === 'PROCESSING');
    if (!hasPending) return;
    const timer = setInterval(loadData, 2500);
    return () => clearInterval(timer);
  }, [documents, loadData]);

  const handleFileUpload = async (file: File | undefined) => {
    if (!file) return;
    const ext = file.name.split('.').pop()?.toLowerCase() || '';
    if (!['pdf', 'docx', 'txt'].includes(ext)) {
      showToast('error', 'Unsupported format. Please upload PDF, DOCX, or TXT files.');
      return;
    }
    if (file.size > 10 * 1024 * 1024) {
      showToast('error', 'File exceeds the 10 MB size limit.');
      return;
    }

    setUploading(true);
    try {
      await documentApi.upload(file);
      showToast('success', `'${file.name}' uploaded and queued for processing.`);
      await loadData();
    } catch (err) {
      showToast('error', err instanceof Error ? err.message : 'Upload failed');
    } finally {
      setUploading(false);
      if (fileInputRef.current) fileInputRef.current.value = '';
    }
  };

  const handleDelete = async (doc: DocumentMetadata) => {
    if (!window.confirm(`Delete '${doc.fileName}'?`)) return;
    try {
      await documentApi.remove(doc.id);
      showToast('success', `Deleted '${doc.fileName}'.`);
      await loadData();
    } catch (err) {
      showToast('error', err instanceof Error ? err.message : 'Delete failed');
    }
  };

  const handleRetry = async (id: string) => {
    try {
      await documentApi.retry(id);
      showToast('success', 'Document reprocessing started.');
      setSelectedDoc(null);
      await loadData();
    } catch (err) {
      showToast('error', err instanceof Error ? err.message : 'Retry failed');
    }
  };

  const handleDownload = async (doc: DocumentMetadata) => {
    try {
      await documentApi.downloadReport(doc.id, doc.fileName);
    } catch (err) {
      showToast('error', err instanceof Error ? err.message : 'Download failed');
    }
  };

  const handleMarkAllRead = async () => {
    await notificationApi.markAllRead();
    await loadData();
  };

  const handleMarkSingleRead = async (id: string) => {
    await notificationApi.markRead(id);
    await loadData();
  };

  const handleLogoutClick = async () => {
    await authApi.logout();
    onLogout();
  };

  const formatBytes = (bytes: number) => {
    if (bytes < 1024) return `${bytes} B`;
    if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`;
    return `${(bytes / (1024 * 1024)).toFixed(2)} MB`;
  };

  return (
    <div className="dashboard-shell">
      {/* Top Navbar */}
      <header className="topbar">
        <div className="topbar-left">
          <div className="logo-mark sm">
            <FileText size={18} />
          </div>
          <div className="brand-lockup">
            <span className="brand-name">DOKit</span>
            <span className="brand-divider" />
            <span className="brand-tag">Document Workspace</span>
          </div>
        </div>

        <div className="topbar-right">
          <div className="notif-wrapper">
            <button
              className="icon-btn notif-btn"
              onClick={() => setShowNotifications((s) => !s)}
              aria-label="Notifications"
            >
              <Bell size={19} />
              {unreadCount > 0 && <span className="notif-badge">{unreadCount}</span>}
            </button>

            {showNotifications && (
              <div className="notif-dropdown">
                <div className="notif-header">
                  <strong>Notifications</strong>
                  {unreadCount > 0 && (
                    <button className="link-btn" onClick={handleMarkAllRead}>
                      <CheckCheck size={14} /> Mark all read
                    </button>
                  )}
                </div>
                <div className="notif-list">
                  {notifications.length === 0 ? (
                    <div className="muted-center">No notifications yet.</div>
                  ) : (
                    notifications.slice(0, 12).map((n) => (
                      <div
                        key={n.id}
                        className={`notif-item ${n.isRead ? 'read' : 'unread'}`}
                        onClick={() => !n.isRead && handleMarkSingleRead(n.id)}
                      >
                        <div className="notif-item-top">
                          <span className={`dot ${n.type.toLowerCase()}`} />
                          <strong>{n.title}</strong>
                        </div>
                        <p>{n.message}</p>
                        <span className="notif-time">{new Date(n.createdAt).toLocaleString()}</span>
                      </div>
                    ))
                  )}
                </div>
              </div>
            )}
          </div>

          <div className="user-chip">
            <div className="avatar">{user.fullName.charAt(0).toUpperCase()}</div>
            <div className="user-meta">
              <strong>{user.fullName}</strong>
              <span>{user.email}</span>
            </div>
          </div>

          <button className="btn-ghost" onClick={handleLogoutClick}>
            <LogOut size={16} /> Logout
          </button>
        </div>
      </header>

      {toast && (
        <div className={`toast ${toast.type}`}>
          <span>{toast.text}</span>
        </div>
      )}

      <main className="dashboard-main">
        <div className="page-header">
          <div>
            <h1>Documents</h1>
            <p>Upload files, monitor processing status, and export PDF intelligence reports.</p>
          </div>
          <button className="btn-primary" onClick={() => fileInputRef.current?.click()} disabled={uploading}>
            <FileUp size={16} />
            <span>{uploading ? 'Uploading...' : 'Upload Document'}</span>
          </button>
        </div>

        {/* KPI Stat Cards */}
        <section className="kpi-grid">
          <div className="kpi-card">
            <div className="kpi-icon slate">
              <FileText size={18} />
            </div>
            <div>
              <span>Total Documents</span>
              <strong>{stats.totalDocuments}</strong>
            </div>
          </div>
          <div className="kpi-card">
            <div className="kpi-icon emerald">
              <FileCheck2 size={18} />
            </div>
            <div>
              <span>Completed</span>
              <strong>{stats.completedDocuments}</strong>
            </div>
          </div>
          <div className="kpi-card">
            <div className="kpi-icon amber">
              <Clock size={18} />
            </div>
            <div>
              <span>In Progress</span>
              <strong>{stats.processingDocuments}</strong>
            </div>
          </div>
          <div className="kpi-card">
            <div className="kpi-icon rose">
              <AlertTriangle size={18} />
            </div>
            <div>
              <span>Failed</span>
              <strong>{stats.failedDocuments}</strong>
            </div>
          </div>
          <div className="kpi-card">
            <div className="kpi-icon cobalt">
              <BarChart3 size={18} />
            </div>
            <div>
              <span>Words Analyzed</span>
              <strong>{stats.totalWordsAnalyzed.toLocaleString()}</strong>
            </div>
          </div>
        </section>

        {/* Upload Dropzone */}
        <section
          className={`upload-zone ${dragActive ? 'drag-active' : ''}`}
          onDragOver={(e) => {
            e.preventDefault();
            setDragActive(true);
          }}
          onDragLeave={() => setDragActive(false)}
          onDrop={(e) => {
            e.preventDefault();
            setDragActive(false);
            handleFileUpload(e.dataTransfer.files?.[0]);
          }}
          onClick={() => fileInputRef.current?.click()}
        >
          <input
            ref={fileInputRef}
            type="file"
            accept=".pdf,.docx,.txt"
            hidden
            onChange={(e) => handleFileUpload(e.target.files?.[0])}
          />
          <div className="upload-icon-circle">
            {uploading ? <Loader2 size={20} className="spin" /> : <FileUp size={20} />}
          </div>
          <div className="upload-copy">
            <h3>{uploading ? 'Uploading and queuing document...' : 'Drop a file here or click to upload'}</h3>
            <p>Supported formats: PDF, DOCX, TXT (up to 10 MB per file)</p>
          </div>
          <span className="upload-browse-btn">Select File</span>
        </section>

        {/* Document Library */}
        <section className="panel">
          <div className="panel-toolbar">
            <div className="toolbar-title">
              <h2>Document Library</h2>
              <button className="icon-btn" onClick={loadData} title="Refresh">
                <RefreshCw size={16} />
              </button>
            </div>

            <div className="toolbar-controls">
              <div className="search-box">
                <Search size={16} />
                <input
                  type="text"
                  placeholder="Search filenames..."
                  value={search}
                  onChange={(e) => {
                    setSearch(e.target.value);
                    setPage(0);
                  }}
                />
              </div>

              <div className="filter-pills">
                {['ALL', 'COMPLETED', 'PROCESSING', 'FAILED'].map((st) => (
                  <button
                    key={st}
                    className={statusFilter === st ? 'active' : ''}
                    onClick={() => {
                      setStatusFilter(st);
                      setPage(0);
                    }}
                  >
                    {st}
                  </button>
                ))}
              </div>
            </div>
          </div>

          {loading ? (
            <div className="empty-state">
              <Loader2 size={24} className="spin" /> Loading documents...
            </div>
          ) : documents.length === 0 ? (
            <div className="empty-state">
              <FileText size={36} />
              <h3>No documents found</h3>
              <p>Upload your first PDF, DOCX, or TXT document above to get started.</p>
            </div>
          ) : (
            <div className="table-wrap">
              <table className="doc-table">
                <thead>
                  <tr>
                    <th>Document</th>
                    <th>Status</th>
                    <th>Metrics</th>
                    <th>Top Keywords</th>
                    <th>Uploaded</th>
                    <th className="align-right">Actions</th>
                  </tr>
                </thead>
                <tbody>
                  {documents.map((doc) => (
                    <tr key={doc.id}>
                      <td>
                        <div className="doc-name-cell">
                          <FileText size={18} className="accent-icon" />
                          <div>
                            <strong>{doc.fileName}</strong>
                            <span>{formatBytes(doc.fileSize)}</span>
                          </div>
                        </div>
                      </td>
                      <td>
                        <span className={`status-badge ${doc.status.toLowerCase()}`}>
                          {(doc.status === 'PROCESSING' || doc.status === 'UPLOADED') && (
                            <Loader2 size={12} className="spin" />
                          )}
                          {doc.status}
                        </span>
                      </td>
                      <td>
                        {doc.status === 'COMPLETED' ? (
                          <span className="metrics-text">
                            {doc.pageCount} pg • {doc.wordCount.toLocaleString()} words • {doc.readingTimeMinutes} min
                          </span>
                        ) : doc.status === 'FAILED' ? (
                          <span className="error-hint" title={doc.errorMessage}>
                            Retries: {doc.retryCount}
                          </span>
                        ) : (
                          <span className="muted-sm">Analyzing...</span>
                        )}
                      </td>
                      <td>
                        <span className="keywords-preview">{doc.topKeywords || '—'}</span>
                      </td>
                      <td>
                        <span className="muted-sm">{new Date(doc.createdAt).toLocaleString()}</span>
                      </td>
                      <td className="align-right">
                        <div className="action-row">
                          <button
                            className="icon-btn"
                            title="Inspect Intelligence"
                            onClick={() => setSelectedDoc(doc)}
                          >
                            <Eye size={16} />
                          </button>
                          {doc.status === 'COMPLETED' && (
                            <button
                              className="icon-btn primary"
                              title="Download PDF Report"
                              onClick={() => handleDownload(doc)}
                            >
                              <FileDown size={16} />
                            </button>
                          )}
                          <button
                            className="icon-btn"
                            title="Retry / Reprocess"
                            onClick={() => handleRetry(doc.id)}
                          >
                            <RotateCw size={16} />
                          </button>
                          <button
                            className="icon-btn danger"
                            title="Delete"
                            onClick={() => handleDelete(doc)}
                          >
                            <Trash2 size={16} />
                          </button>
                        </div>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}

          {totalPages > 1 && (
            <div className="pagination">
              <button disabled={page === 0} onClick={() => setPage((p) => p - 1)}>
                Previous
              </button>
              <span>
                Page {page + 1} of {totalPages}
              </span>
              <button disabled={page + 1 >= totalPages} onClick={() => setPage((p) => p + 1)}>
                Next
              </button>
            </div>
          )}
        </section>
      </main>

      {selectedDoc && (
        <DocumentModal
          doc={selectedDoc}
          onClose={() => setSelectedDoc(null)}
          onRetry={handleRetry}
          onDownload={handleDownload}
        />
      )}
    </div>
  );
};
