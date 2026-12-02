import React, { useMemo, useRef, useState } from 'react';
import { ClipboardPaste, Eraser, Music, Play, Sparkles } from 'lucide-react';
import {
  AudioBitrate,
  AudioFormat,
  BatchQueueItem,
  PlatformType,
  UserSettings
} from '../types/media';
import { detectPlatform, normalizeUrl, PLATFORM_GUIDES, SHOWCASE_PLATFORMS } from '../services/platformDetector';
import { formatBytes } from '../utils/formatters';

interface DashboardViewProps {
  urlInput: string;
  onUrlChange: (val: string) => void;
  onAnalyzeSingle: () => void;
  analyzing: boolean;
  errorMsg: string | null;
  batchText: string;
  onBatchTextChange: (val: string) => void;
  batchItems: BatchQueueItem[];
  onAnalyzeBatch: () => void;
  totalDownloads: number;
  totalStorageBytes: number;
  avgQuality: string;
  settings: UserSettings;
  onExtractLocalAudio: (file: File, format: AudioFormat, bitrate: AudioBitrate) => Promise<void>;
  onSelectPlatformGuide: (platform: PlatformType) => void;
}

export const DashboardView: React.FC<DashboardViewProps> = ({
  urlInput,
  onUrlChange,
  onAnalyzeSingle,
  analyzing,
  errorMsg,
  batchText,
  onBatchTextChange,
  batchItems,
  onAnalyzeBatch,
  totalDownloads,
  totalStorageBytes,
  avgQuality,
  settings,
  onExtractLocalAudio,
  onSelectPlatformGuide
}) => {
  const [mode, setMode] = useState<'single' | 'multiple'>('single');
  const [extractFormat, setExtractFormat] = useState<AudioFormat>(settings.defaultAudioFormat);
  const [extractBitrate, setExtractBitrate] = useState<AudioBitrate>(settings.defaultAudioBitrate);
  const [extracting, setExtracting] = useState(false);
  const fileInputRef = useRef<HTMLInputElement | null>(null);

  const detectedPlatform = useMemo(() => {
    const norm = normalizeUrl(urlInput);
    return norm ? detectPlatform(norm) : null;
  }, [urlInput]);

  const detectedBatchCount = useMemo(
    () => batchText.split('\n').filter((line) => Boolean(normalizeUrl(line))).length,
    [batchText]
  );

  return (
    <div className="view-stack">
      <div className="hero-header">
        <h1>Welcome to Media Vault</h1>
        <p className="muted-text">Download and manage your favorite media with ease</p>
      </div>

      {/* Glowing Purple Main Card matching Screenshot 1 */}
      <section className="glass-card purple-glow-card">
        <h2>Download a Video</h2>
        <p className="muted-text">Paste video, audio, or image URLs from YouTube, Vimeo, Reddit, or direct links</p>

        <div className="segmented-toggle" role="tablist">
          <button
            className={`seg-btn ${mode === 'single' ? 'active' : ''}`}
            onClick={() => setMode('single')}
          >
            Single URL
          </button>
          <button
            className={`seg-btn ${mode === 'multiple' ? 'active' : ''}`}
            onClick={() => setMode('multiple')}
          >
            Multiple URLs
          </button>
        </div>

        {mode === 'single' ? (
          <>
            <div className="input-shell">
              <input
                type="url"
                className="vault-input"
                placeholder="Paste your video or image link here…"
                value={urlInput}
                onChange={(e) => onUrlChange(e.target.value)}
                onKeyDown={(e) => e.key === 'Enter' && onAnalyzeSingle()}
              />
              <div className="input-actions">
                <button
                  className="icon-btn"
                  title="Paste from clipboard"
                  onClick={async () => {
                    try {
                      const text = await navigator.clipboard.readText();
                      if (text) onUrlChange(text.trim());
                    } catch {
                      // Clipboard permission denied
                    }
                  }}
                >
                  <ClipboardPaste size={17} />
                </button>
                {urlInput && (
                  <button className="icon-btn" title="Clear" onClick={() => onUrlChange('')}>
                    <Eraser size={17} />
                  </button>
                )}
              </div>
            </div>

            <div className="card-footer-row">
              <div>
                {detectedPlatform ? (
                  <span className="platform-badge">{PLATFORM_GUIDES[detectedPlatform].displayName}</span>
                ) : (
                  <span className="muted-text">{urlInput.trim() ? 'Check URL format' : 'No URL entered'}</span>
                )}
              </div>
              <button className="purple-cta-btn" disabled={analyzing} onClick={onAnalyzeSingle}>
                <Play size={16} />
                <span>{analyzing ? 'Analyzing…' : 'Analyze URL'}</span>
              </button>
            </div>
          </>
        ) : (
          <>
            <textarea
              className="vault-textarea"
              placeholder="Paste multiple video URLs here, one per line..."
              rows={4}
              value={batchText}
              onChange={(e) => onBatchTextChange(e.target.value)}
            />
            <div className="card-footer-row">
              <span className="muted-text">
                {detectedBatchCount === 0 ? 'No URLs found' : `${detectedBatchCount} URLs detected`}
              </span>
              <button className="purple-cta-btn" onClick={onAnalyzeBatch}>
                <Play size={16} />
                <span>Analyze URLs</span>
              </button>
            </div>
          </>
        )}
      </section>

      {errorMsg && <div className="error-banner">{errorMsg}</div>}

      {/* 3 Stat Cards Row matching Screenshot 1 */}
      <div className="stats-grid">
        <div className="stat-card">
          <span className="stat-label">Total Downloads</span>
          <strong className="stat-value">{totalDownloads}</strong>
        </div>
        <div className="stat-card">
          <span className="stat-label">Storage Used</span>
          <strong className="stat-value">{totalStorageBytes === 0 ? '0 GB' : formatBytes(totalStorageBytes)}</strong>
        </div>
        <div className="stat-card">
          <span className="stat-label">Avg. Quality</span>
          <strong className="stat-value">{avgQuality}</strong>
        </div>
      </div>

      {batchItems.length > 0 && (
        <section className="glass-card">
          <h3>Batch Queue ({batchItems.length})</h3>
          <div className="batch-list">
            {batchItems.map((item) => (
              <div key={item.id} className="batch-item">
                <div className="batch-item-head">
                  <span className="batch-title">{item.title || item.rawUrl}</span>
                  <span className="platform-badge">{item.platformName}</span>
                </div>
                {(item.status === 'downloading' || item.status === 'inspecting') && (
                  <div className="progress-track">
                    <div className="progress-fill" style={{ width: `${Math.round(item.progress * 100)}%` }} />
                  </div>
                )}
                <small className={item.status === 'error' ? 'error-text' : 'muted-text'}>{item.detail}</small>
              </div>
            ))}
          </div>
        </section>
      )}

      {/* Browser-side FFmpeg.wasm Local Audio Extractor */}
      <section className="glass-card">
        <div className="section-icon-head">
          <Music size={18} className="purple-text" />
          <div>
            <h3>Audio Extraction (FFmpeg.wasm)</h3>
            <p className="muted-text">Extract MP3, M4A, or WAV from your own local video files inside the browser.</p>
          </div>
        </div>

        <div className="chip-row">
          {(['mp3', 'm4a', 'wav', 'original'] as AudioFormat[]).map((fmt) => (
            <button
              key={fmt}
              className={`pill-chip ${extractFormat === fmt ? 'active-purple' : ''}`}
              onClick={() => setExtractFormat(fmt)}
            >
              {fmt.toUpperCase()}
            </button>
          ))}
        </div>

        {(extractFormat === 'mp3' || extractFormat === 'm4a') && (
          <div className="chip-row">
            {([128, 192, 256, 320] as AudioBitrate[]).map((kbps) => (
              <button
                key={kbps}
                className={`pill-chip ${extractBitrate === kbps ? 'active-gold' : ''}`}
                onClick={() => setExtractBitrate(kbps)}
              >
                {kbps} kbps
              </button>
            ))}
          </div>
        )}

        <input
          ref={fileInputRef}
          type="file"
          accept="video/*,audio/*"
          hidden
          onChange={async (e) => {
            const file = e.target.files?.[0];
            if (!file) return;
            setExtracting(true);
            try {
              await onExtractLocalAudio(file, extractFormat, extractBitrate);
            } finally {
              setExtracting(false);
              e.target.value = '';
            }
          }}
        />
        <button
          className="secondary-btn"
          disabled={extracting}
          onClick={() => fileInputRef.current?.click()}
        >
          <Sparkles size={16} />
          <span>{extracting ? 'Extracting Audio with FFmpeg.wasm…' : 'Select Local Video to Extract Audio'}</span>
        </button>
      </section>

      {/* Supported Platforms Grid */}
      <section className="glass-card">
        <h3>Supported Platforms</h3>
        <div className="chip-row">
          {SHOWCASE_PLATFORMS.map((p) => (
            <button key={p} className="pill-chip" onClick={() => onSelectPlatformGuide(p)}>
              {PLATFORM_GUIDES[p].displayName}
            </button>
          ))}
        </div>
      </section>
    </div>
  );
};
