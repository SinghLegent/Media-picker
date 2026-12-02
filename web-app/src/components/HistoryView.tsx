import React from 'react';
import { RefreshCw, Trash2 } from 'lucide-react';
import { HistoryRecord } from '../types/media';
import { formatBytes } from '../utils/formatters';

interface HistoryViewProps {
  entries: HistoryRecord[];
  onRefetch: (url: string) => void;
  onDeleteEntry: (id: string) => void;
  onClearAll: () => void;
}

export const HistoryView: React.FC<HistoryViewProps> = ({
  entries,
  onRefetch,
  onDeleteEntry,
  onClearAll
}) => {
  return (
    <div className="view-stack">
      <div className="row-between">
        <div>
          <h1>Download History</h1>
          <p className="muted-text">Stored strictly in local browser IndexedDB</p>
        </div>
        {entries.length > 0 && (
          <button className="danger-outline-btn" onClick={onClearAll}>
            Clear History
          </button>
        )}
      </div>

      {entries.length === 0 ? (
        <div className="glass-card empty-state">
          <h3>No history recorded yet</h3>
          <p className="muted-text">Analyzed URLs, downloads, and audio extractions appear here.</p>
        </div>
      ) : (
        <div className="history-list">
          {entries.map((entry) => (
            <div key={entry.id} className="glass-card history-card">
              <div className="row-between">
                <div>
                  <strong>{entry.title}</strong>
                  <div className="muted-text">
                    {entry.platformName} • {entry.formatLabel} • {entry.resolutionOrBitrate}
                    {entry.fileSizeBytes ? ` • ${formatBytes(entry.fileSizeBytes)}` : ''}
                  </div>
                  <small className="muted-text">{new Date(entry.createdAt).toLocaleString()}</small>
                </div>
                <span className={`status-pill ${entry.status === 'Completed' ? 'ok' : entry.status === 'Error' ? 'err' : 'info'}`}>
                  {entry.status}
                </span>
              </div>

              {entry.errorMessage && <p className="error-text">{entry.errorMessage}</p>}

              <div className="row-between" style={{ marginTop: 10 }}>
                {!entry.url.startsWith('local://') ? (
                  <button className="secondary-btn" onClick={() => onRefetch(entry.url)}>
                    <RefreshCw size={15} />
                    <span>Download Again</span>
                  </button>
                ) : (
                  <span />
                )}
                <button className="icon-btn" onClick={() => onDeleteEntry(entry.id)} title="Remove">
                  <Trash2 size={16} />
                </button>
              </div>
            </div>
          ))}
        </div>
      )}
    </div>
  );
};
