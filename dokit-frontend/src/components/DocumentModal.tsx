import React, { useEffect, useState } from 'react';
import {
  X,
  FileDown,
  RotateCw,
  Clock,
  FileText,
  BookOpen,
  Hash,
  BarChart3,
  AlignLeft,
  CheckCircle2,
  AlertCircle,
  Loader2,
} from 'lucide-react';
import { documentApi } from '../services/api';
import type { DocumentHistory, DocumentMetadata } from '../types/api';

interface DocumentModalProps {
  doc: DocumentMetadata;
  onClose: () => void;
  onRetry: (id: string) => void;
  onDownload: (doc: DocumentMetadata) => void;
}

export const DocumentModal: React.FC<DocumentModalProps> = ({ doc, onClose, onRetry, onDownload }) => {
  const [tab, setTab] = useState<'insights' | 'text' | 'history'>('insights');
  const [extractedText, setExtractedText] = useState<string>('');
  const [textLoading, setTextLoading] = useState(false);
  const [history, setHistory] = useState<DocumentHistory[]>([]);
  const [historyLoading, setHistoryLoading] = useState(false);

  useEffect(() => {
    setHistoryLoading(true);
    documentApi
      .history(doc.id)
      .then(setHistory)
      .catch(() => setHistory([]))
      .finally(() => setHistoryLoading(false));

    if (doc.status === 'COMPLETED') {
      setTextLoading(true);
      documentApi
        .extractedText(doc.id)
        .then(setExtractedText)
        .catch(() => setExtractedText('Extracted text preview is unavailable.'))
        .finally(() => setTextLoading(false));
    }
  }, [doc.id, doc.status]);

  const keywords = (doc.topKeywords || '')
    .split(',')
    .map((k) => k.trim())
    .filter(Boolean);

  return (
    <div className="modal-backdrop" onClick={onClose}>
      <div className="modal-card" onClick={(e) => e.stopPropagation()}>
        <div className="modal-header">
          <div className="modal-title-group">
            <FileText size={22} className="accent-icon" />
            <div>
              <h3>{doc.fileName}</h3>
              <span className="muted-sm">
                ID: {doc.id} • {(doc.fileSize / 1024).toFixed(1)} KB
              </span>
            </div>
          </div>
          <button className="icon-btn" onClick={onClose} aria-label="Close">
            <X size={20} />
          </button>
        </div>

        <div className="modal-tabs">
          <button className={tab === 'insights' ? 'active' : ''} onClick={() => setTab('insights')}>
            <BarChart3 size={15} /> Analytics &amp; Summary
          </button>
          <button className={tab === 'text' ? 'active' : ''} onClick={() => setTab('text')}>
            <BookOpen size={15} /> Extracted Text
          </button>
          <button className={tab === 'history' ? 'active' : ''} onClick={() => setTab('history')}>
            <Clock size={15} /> Audit History ({history.length})
          </button>
        </div>

        <div className="modal-body">
          {tab === 'insights' && (
            <div className="insights-panel">
              {doc.status === 'FAILED' && doc.errorMessage && (
                <div className="alert-error">
                  <AlertCircle size={17} />
                  <span>{doc.errorMessage}</span>
                </div>
              )}

              <div className="stats-mini-grid">
                <div className="mini-stat">
                  <span>Pages</span>
                  <strong>{doc.pageCount}</strong>
                </div>
                <div className="mini-stat">
                  <span>Words</span>
                  <strong>{doc.wordCount.toLocaleString()}</strong>
                </div>
                <div className="mini-stat">
                  <span>Characters</span>
                  <strong>{doc.characterCount.toLocaleString()}</strong>
                </div>
                <div className="mini-stat">
                  <span>Lines</span>
                  <strong>{doc.lineCount.toLocaleString()}</strong>
                </div>
                <div className="mini-stat">
                  <span>Paragraphs</span>
                  <strong>{doc.paragraphCount.toLocaleString()}</strong>
                </div>
                <div className="mini-stat">
                  <span>Read Time</span>
                  <strong>{doc.readingTimeMinutes} min</strong>
                </div>
              </div>

              <div className="insight-block">
                <h4>
                  <Hash size={15} /> Top Keywords
                </h4>
                {keywords.length > 0 ? (
                  <div className="keyword-chips">
                    {keywords.map((kw) => (
                      <span key={kw} className="keyword-chip">
                        {kw}
                      </span>
                    ))}
                  </div>
                ) : (
                  <p className="muted-sm">Keywords will appear once processing completes.</p>
                )}
              </div>

              <div className="insight-block">
                <h4>
                  <AlignLeft size={15} /> Extractive Summary
                </h4>
                <p className="summary-text">
                  {doc.summary || 'Summary is not yet available for this document.'}
                </p>
              </div>
            </div>
          )}

          {tab === 'text' && (
            <div className="text-preview-box">
              {textLoading ? (
                <div className="center-state">
                  <Loader2 size={22} className="spin" /> Loading extracted text...
                </div>
              ) : doc.status !== 'COMPLETED' ? (
                <div className="center-state">Document processing has not completed yet.</div>
              ) : (
                <pre className="extracted-pre">{extractedText}</pre>
              )}
            </div>
          )}

          {tab === 'history' && (
            <div className="timeline">
              {historyLoading ? (
                <div className="center-state">Loading history...</div>
              ) : history.length === 0 ? (
                <div className="center-state">No history entries recorded.</div>
              ) : (
                history.map((item) => (
                  <div key={item.id} className="timeline-item">
                    <div className={`timeline-dot ${item.status.toLowerCase()}`}>
                      {item.status === 'COMPLETED' ? (
                        <CheckCircle2 size={14} />
                      ) : item.status === 'FAILED' ? (
                        <AlertCircle size={14} />
                      ) : (
                        <Clock size={14} />
                      )}
                    </div>
                    <div className="timeline-content">
                      <div className="timeline-top">
                        <strong>{item.status}</strong>
                        <span>{new Date(item.createdAt).toLocaleString()}</span>
                      </div>
                      <p>{item.message}</p>
                    </div>
                  </div>
                ))
              )}
            </div>
          )}
        </div>

        <div className="modal-footer">
          <button className="btn-secondary" onClick={() => onRetry(doc.id)}>
            <RotateCw size={15} /> Reprocess / Retry
          </button>
          {doc.status === 'COMPLETED' && (
            <button className="btn-primary" onClick={() => onDownload(doc)}>
              <FileDown size={15} /> Download PDF Report
            </button>
          )}
        </div>
      </div>
    </div>
  );
};
