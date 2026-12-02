import React, { useState } from 'react';
import { Download, ExternalLink, Info, Pencil, PlayCircle, ShieldCheck, X } from 'lucide-react';
import { DownloadFormatOption, MediaInspectionResult } from '../types/media';
import { formatBytes, formatDuration } from '../utils/formatters';

interface QualitySheetProps {
  result: MediaInspectionResult;
  selectedFormatId: string;
  onSelectFormat: (id: string) => void;
  onDownload: (format: DownloadFormatOption, customTitle: string) => void;
  onPreview: (url: string, title: string, category: MediaInspectionResult['category']) => void;
  onClose: () => void;
}

export const QualitySheet: React.FC<QualitySheetProps> = ({
  result,
  selectedFormatId,
  onSelectFormat,
  onDownload,
  onPreview,
  onClose
}) => {
  const [editingTitle, setEditingTitle] = useState(false);
  const [titleDraft, setTitleDraft] = useState(result.title);

  const primaryFormats = result.availableFormats.filter((f) => !f.requiresAudioExtraction);
  const audioFormats = result.availableFormats.filter((f) => f.requiresAudioExtraction);
  const chosenFormat =
    result.availableFormats.find((f) => f.id === selectedFormatId) || result.availableFormats[0];

  return (
    <div className="sheet-backdrop" onClick={onClose}>
      <div className="quality-sheet" onClick={(e) => e.stopPropagation()}>
        <div className="sheet-handle" />
        <div className="sheet-header">
          <h3 className="sheet-title">{result.directDownloadAvailable ? 'Download' : 'Source Info'}</h3>
          <button className="icon-btn" onClick={onClose} aria-label="Close">
            <X size={18} />
          </button>
        </div>

        {/* Media Preview Summary Card matching Screenshot 2 */}
        <div className="sheet-media-card">
          <div
            className="sheet-thumb"
            onClick={() => result.previewUrl && onPreview(result.previewUrl, titleDraft, result.category)}
          >
            {result.thumbnailUrl ? (
              <img src={result.thumbnailUrl} alt={titleDraft} />
            ) : (
              <div className="thumb-placeholder">{result.category.toUpperCase()}</div>
            )}
            {result.previewUrl && (
              <div className="thumb-play-overlay">
                <PlayCircle size={22} />
              </div>
            )}
            {result.durationSec ? (
              <span className="thumb-duration">{formatDuration(result.durationSec)}</span>
            ) : null}
          </div>

          <div className="sheet-media-meta">
            {editingTitle ? (
              <input
                className="inline-title-input"
                value={titleDraft}
                onChange={(e) => setTitleDraft(e.target.value)}
                autoFocus
              />
            ) : (
              <div className="sheet-media-title">{titleDraft}</div>
            )}
            <div className="sheet-media-sub">
              {result.platformName}
              {result.fileSizeBytes ? ` • ${formatBytes(result.fileSizeBytes)}` : ''}
            </div>
          </div>

          <button
            className="icon-btn purple-icon"
            onClick={() => setEditingTitle((v) => !v)}
            title="Rename file"
          >
            <Pencil size={16} />
          </button>
        </div>

        {result.directDownloadAvailable ? (
          <>
            {primaryFormats.length > 0 && (
              <div className="sheet-section">
                <div className="sheet-section-label">
                  {result.category === 'image' ? 'Image Quality' : 'Available Quality'}
                </div>
                <div className="quality-tile-grid">
                  {primaryFormats.map((fmt) => (
                    <button
                      key={fmt.id}
                      className={`quality-tile ${fmt.id === selectedFormatId ? 'selected' : ''}`}
                      onClick={() => onSelectFormat(fmt.id)}
                    >
                      <span className="quality-tile-title">
                        {fmt.resolutionLabel || fmt.ext.toUpperCase()}
                      </span>
                      <span className="quality-tile-sub">
                        {fmt.fileSizeBytes ? formatBytes(fmt.fileSizeBytes) : fmt.ext.toUpperCase()}
                      </span>
                    </button>
                  ))}
                </div>
              </div>
            )}

            {audioFormats.length > 0 && (
              <div className="sheet-section">
                <div className="sheet-section-label">Extract Audio Only (FFmpeg.wasm)</div>
                <div className="quality-tile-grid">
                  {audioFormats.map((fmt) => (
                    <button
                      key={fmt.id}
                      className={`quality-tile ${fmt.id === selectedFormatId ? 'selected' : ''}`}
                      onClick={() => onSelectFormat(fmt.id)}
                    >
                      <span className="quality-tile-title">{fmt.ext.toUpperCase()}</span>
                      <span className="quality-tile-sub">
                        {fmt.bitrateKbps ? `${fmt.bitrateKbps} kbps` : 'Lossless'}
                      </span>
                    </button>
                  ))}
                </div>
              </div>
            )}

            <div className="watermark-note">
              <ShieldCheck size={15} />
              <span>Original watermark-free sources preserved. Third-party watermarks are never altered.</span>
            </div>

            <button
              className="primary-pill-btn full-width"
              onClick={() => chosenFormat && onDownload(chosenFormat, titleDraft)}
            >
              <Download size={18} />
              <span>Download</span>
            </button>
          </>
        ) : (
          result.officialGuide && (
            <div className="official-guide-box">
              <div className="official-guide-head">
                <Info size={18} />
                <strong>{result.officialGuide.officialMethodTitle}</strong>
              </div>
              <p className="muted-text">{result.officialGuide.limitationReason}</p>
              <ol className="official-steps">
                {result.officialGuide.officialSteps.map((step, i) => (
                  <li key={i}>{step}</li>
                ))}
              </ol>
              {result.officialGuide.officialPortalUrl && (
                <a
                  className="secondary-btn"
                  href={result.officialGuide.officialPortalUrl}
                  target="_blank"
                  rel="noreferrer"
                >
                  <ExternalLink size={16} />
                  <span>Open Official Export Portal</span>
                </a>
              )}
            </div>
          )
        )}
      </div>
    </div>
  );
};
