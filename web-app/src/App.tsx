import React, { useEffect, useMemo, useState } from 'react';
import { CloudDownload, Download, HelpCircle, History, Home, Menu, Settings, X } from 'lucide-react';
import {
  AudioBitrate,
  AudioFormat,
  BatchQueueItem,
  DownloadFormatOption,
  HistoryRecord,
  MediaCategory,
  MediaInspectionResult,
  PlatformType,
  UserSettings,
  VaultFileRecord
} from './types/media';
import {
  addHistoryRecord,
  clearAllHistory,
  clearAllVaultFiles,
  DEFAULT_SETTINGS,
  deleteHistoryRecord,
  deleteVaultFile,
  getAllHistory,
  getAllVaultFiles,
  getSettings,
  saveSettings,
  saveVaultFile
} from './services/indexedDb';
import { inspectMediaUrl } from './services/mediaInspector';
import { extractAudioWithFFmpeg } from './services/ffmpegService';
import { detectPlatform, normalizeUrl, PLATFORM_GUIDES } from './services/platformDetector';
import { DashboardView } from './components/DashboardView';
import { LibraryView } from './components/LibraryView';
import { HistoryView } from './components/HistoryView';
import { SettingsView } from './components/SettingsView';
import { HelpView } from './components/HelpView';
import { QualitySheet } from './components/QualitySheet';
import { MediaPreviewModal } from './components/MediaPreviewModal';

type NavTab = 'dashboard' | 'downloads' | 'history' | 'settings' | 'help';

export function App() {
  const [tab, setTab] = useState<NavTab>('dashboard');
  const [drawerOpen, setDrawerOpen] = useState(false);
  const [settings, setSettings] = useState<UserSettings>(DEFAULT_SETTINGS);
  const [files, setFiles] = useState<VaultFileRecord[]>([]);
  const [history, setHistory] = useState<HistoryRecord[]>([]);

  const [urlInput, setUrlInput] = useState('');
  const [analyzing, setAnalyzing] = useState(false);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [inspection, setInspection] = useState<MediaInspectionResult | null>(null);
  const [selectedFormatId, setSelectedFormatId] = useState('');

  const [batchText, setBatchText] = useState('');
  const [batchItems, setBatchItems] = useState<BatchQueueItem[]>([]);

  const [previewState, setPreviewState] = useState<{
    title: string;
    category: MediaCategory;
    srcUrl?: string;
    blob?: Blob;
    fileName: string;
  } | null>(null);

  const [toast, setToast] = useState<string | null>(null);

  useEffect(() => {
    document.documentElement.dataset.theme = settings.theme;
  }, [settings.theme]);

  useEffect(() => {
    Promise.all([getSettings(), getAllVaultFiles(), getAllHistory()]).then(([s, f, h]) => {
      setSettings(s);
      setFiles(f);
      setHistory(h);
    });
  }, []);

  const showNotice = (msg: string) => {
    setToast(msg);
    setTimeout(() => setToast((curr) => (curr === msg ? null : curr)), 3500);
  };

  const totalStorageBytes = useMemo(() => files.reduce((sum, f) => sum + f.fileSizeBytes, 0), [files]);

  const avgQuality = useMemo(() => {
    const heights = files
      .map((f) => f.resolutionOrBitrate.match(/(\d{3,4})p/)?.[1])
      .filter(Boolean)
      .map(Number);
    if (heights.length === 0) return '-';
    const avg = Math.round(heights.reduce((a, b) => a + b, 0) / heights.length);
    return `${avg}p`;
  }, [files]);

  const refreshLibraryAndHistory = async () => {
    const [f, h] = await Promise.all([getAllVaultFiles(), getAllHistory()]);
    setFiles(f);
    setHistory(h);
  };

  const handleAnalyzeSingle = async (overrideUrl?: string) => {
    const target = (overrideUrl ?? urlInput).trim();
    if (overrideUrl) setUrlInput(overrideUrl);
    setErrorMsg(null);
    setAnalyzing(true);
    try {
      const res = await inspectMediaUrl(target, settings.localAdapterUrl);
      setInspection(res);
      setSelectedFormatId(res.availableFormats[0]?.id || '');
      if (!res.directDownloadAvailable) {
        await addHistoryRecord({
          id: crypto.randomUUID(),
          url: res.normalizedUrl,
          title: res.title,
          platformName: res.platformName,
          category: res.category,
          formatLabel: 'Official Export',
          resolutionOrBitrate: res.resolutionLabel || 'Protected',
          status: 'Official Export',
          createdAt: Date.now()
        });
        await refreshLibraryAndHistory();
      }
    } catch (err) {
      const msg = err instanceof Error ? err.message : 'Unable to inspect URL.';
      setErrorMsg(msg);
      await addHistoryRecord({
        id: crypto.randomUUID(),
        url: target,
        title: 'Inspection Failed',
        platformName: PLATFORM_GUIDES[detectPlatform(target)].displayName,
        category: 'video',
        formatLabel: 'Error',
        resolutionOrBitrate: '—',
        status: 'Error',
        errorMessage: msg,
        createdAt: Date.now()
      });
      await refreshLibraryAndHistory();
    } finally {
      setAnalyzing(false);
    }
  };

  const handleDownloadFormat = async (fmt: DownloadFormatOption, customTitle: string) => {
    if (!inspection || !fmt.downloadUrl) return;
    setInspection(null);
    showNotice(`Downloading ${customTitle}…`);
    try {
      const resp = await fetch(fmt.downloadUrl);
      if (!resp.ok) throw new Error(`Remote server returned HTTP ${resp.status}`);
      let blob = await resp.blob();
      let ext = fmt.ext;

      if (fmt.requiresAudioExtraction && fmt.targetAudioFormat) {
        const extracted = await extractAudioWithFFmpeg(
          blob,
          `${customTitle}.${inspection.category === 'video' ? 'mp4' : 'm4a'}`,
          fmt.targetAudioFormat,
          (fmt.bitrateKbps as AudioBitrate) || settings.defaultAudioBitrate
        );
        blob = extracted.blob;
        ext = extracted.ext;
      }

      const safeBase = customTitle.replace(/[^a-zA-Z0-9._-]/g, '_').replace(/\.[^.]+$/, '') || 'media_vault';
      const fileName = `${safeBase}.${ext}`;

      await saveVaultFile({
        id: crypto.randomUUID(),
        title: customTitle,
        fileName,
        platformName: inspection.platformName,
        category: fmt.category,
        ext,
        resolutionOrBitrate: fmt.resolutionLabel || (fmt.bitrateKbps ? `${fmt.bitrateKbps} kbps` : 'Original'),
        fileSizeBytes: blob.size,
        sourceUrl: inspection.normalizedUrl,
        blob,
        createdAt: Date.now()
      });

      await addHistoryRecord({
        id: crypto.randomUUID(),
        url: inspection.normalizedUrl,
        title: customTitle,
        platformName: inspection.platformName,
        category: fmt.category,
        formatLabel: ext.toUpperCase(),
        resolutionOrBitrate: fmt.resolutionLabel || (fmt.bitrateKbps ? `${fmt.bitrateKbps} kbps` : 'Original'),
        fileSizeBytes: blob.size,
        status: 'Completed',
        createdAt: Date.now()
      });

      await refreshLibraryAndHistory();
      showNotice(`Saved ${fileName} to Media Library`);
    } catch (err) {
      const msg = err instanceof Error ? err.message : 'Download failed';
      setErrorMsg(msg);
      showNotice(msg);
    }
  };

  const handleAnalyzeBatch = async () => {
    const lines = Array.from(new Set(batchText.split('\n').map((l) => l.trim()).filter(Boolean)));
    if (lines.length === 0) return;

    const initial: BatchQueueItem[] = lines.map((raw) => {
      const norm = normalizeUrl(raw);
      const p = norm ? detectPlatform(norm) : 'unsupported';
      return {
        id: crypto.randomUUID(),
        rawUrl: raw,
        platformName: PLATFORM_GUIDES[p].displayName,
        status: 'queued',
        progress: 0,
        detail: 'Queued'
      };
    });
    setBatchItems(initial);

    for (const item of initial) {
      setBatchItems((prev) =>
        prev.map((x) => (x.id === item.id ? { ...x, status: 'inspecting', detail: 'Inspecting…' } : x))
      );
      try {
        const res = await inspectMediaUrl(item.rawUrl, settings.localAdapterUrl);
        if (!res.directDownloadAvailable || !res.availableFormats[0]?.downloadUrl) {
          setBatchItems((prev) =>
            prev.map((x) =>
              x.id === item.id
                ? { ...x, title: res.title, status: 'official', detail: 'Official platform export required' }
                : x
            )
          );
          continue;
        }
        const fmt = res.availableFormats[0];
        setBatchItems((prev) =>
          prev.map((x) =>
            x.id === item.id
              ? { ...x, title: res.title, status: 'downloading', progress: 0.4, detail: `Downloading ${fmt.label}…` }
              : x
          )
        );
        const resp = await fetch(fmt.downloadUrl!);
        if (!resp.ok) throw new Error(`HTTP ${resp.status}`);
        const blob = await resp.blob();
        const fileName = `${res.title.replace(/[^a-zA-Z0-9._-]/g, '_')}.${fmt.ext}`;
        await saveVaultFile({
          id: crypto.randomUUID(),
          title: res.title,
          fileName,
          platformName: res.platformName,
          category: fmt.category,
          ext: fmt.ext,
          resolutionOrBitrate: fmt.resolutionLabel || 'Original',
          fileSizeBytes: blob.size,
          sourceUrl: res.normalizedUrl,
          blob,
          createdAt: Date.now()
        });
        await refreshLibraryAndHistory();
        setBatchItems((prev) =>
          prev.map((x) =>
            x.id === item.id ? { ...x, status: 'completed', progress: 1, detail: `Saved ${fileName}` } : x
          )
        );
      } catch (err) {
        setBatchItems((prev) =>
          prev.map((x) =>
            x.id === item.id
              ? { ...x, status: 'error', detail: err instanceof Error ? err.message : 'Failed' }
              : x
          )
        );
      }
    }
  };

  const handleExtractLocalAudio = async (file: File, format: AudioFormat, bitrate: AudioBitrate) => {
    try {
      const res = await extractAudioWithFFmpeg(file, file.name, format, bitrate);
      const base = file.name.replace(/\.[^.]+$/, '');
      const fileName = `${base}.${res.ext}`;
      await saveVaultFile({
        id: crypto.randomUUID(),
        title: `${base} (Audio)`,
        fileName,
        platformName: 'Local FFmpeg.wasm',
        category: 'audio',
        ext: res.ext,
        resolutionOrBitrate: format === 'wav' ? 'PCM Lossless' : `${bitrate} kbps`,
        fileSizeBytes: res.blob.size,
        sourceUrl: `local://${file.name}`,
        blob: res.blob,
        createdAt: Date.now()
      });
      await addHistoryRecord({
        id: crypto.randomUUID(),
        url: `local://${file.name}`,
        title: fileName,
        platformName: 'Local Extractor',
        category: 'audio',
        formatLabel: res.ext.toUpperCase(),
        resolutionOrBitrate: format === 'wav' ? 'Lossless' : `${bitrate} kbps`,
        fileSizeBytes: res.blob.size,
        status: 'Completed',
        createdAt: Date.now()
      });
      await refreshLibraryAndHistory();
      showNotice(`Extracted ${fileName}`);
    } catch (err) {
      showNotice(err instanceof Error ? err.message : 'Audio extraction failed');
    }
  };

  const handleImportLocalFile = async (file: File, category: MediaCategory) => {
    const ext = file.name.split('.').pop()?.toLowerCase() || (category === 'image' ? 'jpg' : category === 'audio' ? 'm4a' : 'mp4');
    await saveVaultFile({
      id: crypto.randomUUID(),
      title: file.name,
      fileName: file.name,
      platformName: 'Local Device',
      category,
      ext,
      resolutionOrBitrate: 'Original',
      fileSizeBytes: file.size,
      sourceUrl: `local://${file.name}`,
      blob: file,
      createdAt: Date.now()
    });
    await refreshLibraryAndHistory();
    showNotice(`Added ${file.name} to Media Library`);
  };

  const navItems: { id: NavTab; label: string; icon: React.ReactNode }[] = [
    { id: 'dashboard', label: 'Dashboard', icon: <Home size={18} /> },
    { id: 'downloads', label: 'Downloads', icon: <Download size={18} /> },
    { id: 'history', label: 'History', icon: <History size={18} /> },
    { id: 'settings', label: 'Settings', icon: <Settings size={18} /> },
    { id: 'help', label: 'Help', icon: <HelpCircle size={18} /> }
  ];

  return (
    <div className="app-shell">
      {/* Desktop Left Sidebar matching Screenshot 1 */}
      <aside className={`sidebar ${drawerOpen ? 'open' : ''}`}>
        <div className="sidebar-brand">
          <div className="brand-icon-box">
            <CloudDownload size={20} />
          </div>
          <span>Media Vault</span>
          <button className="icon-btn mobile-only" onClick={() => setDrawerOpen(false)}>
            <X size={18} />
          </button>
        </div>

        <nav className="sidebar-nav">
          {navItems.map((item) => (
            <button
              key={item.id}
              className={`sidebar-link ${tab === item.id ? 'active' : ''}`}
              onClick={() => {
                setTab(item.id);
                setDrawerOpen(false);
              }}
            >
              {item.icon}
              <span>{item.label}</span>
              {tab === item.id && <span className="active-indicator" />}
            </button>
          ))}
        </nav>
      </aside>

      <main className="main-stage">
        <div className="mobile-topbar mobile-only">
          <button className="icon-btn" onClick={() => setDrawerOpen(true)} aria-label="Menu">
            <Menu size={20} />
          </button>
          <span className="mobile-brand">MEDIA VAULT</span>
          <span style={{ width: 32 }} />
        </div>

        {tab === 'dashboard' && (
          <DashboardView
            urlInput={urlInput}
            onUrlChange={setUrlInput}
            onAnalyzeSingle={() => handleAnalyzeSingle()}
            analyzing={analyzing}
            errorMsg={errorMsg}
            batchText={batchText}
            onBatchTextChange={setBatchText}
            batchItems={batchItems}
            onAnalyzeBatch={handleAnalyzeBatch}
            totalDownloads={files.length}
            totalStorageBytes={totalStorageBytes}
            avgQuality={avgQuality}
            settings={settings}
            onExtractLocalAudio={handleExtractLocalAudio}
            onSelectPlatformGuide={(p: PlatformType) => {
              const guide = PLATFORM_GUIDES[p];
              setInspection({
                inputUrl: '',
                normalizedUrl: '',
                platform: p,
                platformName: guide.displayName,
                title: `${guide.displayName} Guide`,
                category: 'video',
                directDownloadAvailable: false,
                availableFormats: [],
                officialGuide: guide
              });
            }}
          />
        )}

        {tab === 'downloads' && (
          <LibraryView
            files={files}
            onPreviewFile={(f) =>
              setPreviewState({
                title: f.title,
                category: f.category,
                blob: f.blob,
                fileName: f.fileName
              })
            }
            onDeleteFile={async (id) => {
              await deleteVaultFile(id);
              await refreshLibraryAndHistory();
              showNotice('Deleted file');
            }}
            onImportLocalFile={handleImportLocalFile}
            onNotice={showNotice}
          />
        )}

        {tab === 'history' && (
          <HistoryView
            entries={history}
            onRefetch={(url) => {
              setTab('dashboard');
              handleAnalyzeSingle(url);
            }}
            onDeleteEntry={async (id) => {
              await deleteHistoryRecord(id);
              await refreshLibraryAndHistory();
            }}
            onClearAll={async () => {
              await clearAllHistory();
              await refreshLibraryAndHistory();
              showNotice('History cleared');
            }}
          />
        )}

        {tab === 'settings' && (
          <SettingsView
            settings={settings}
            onUpdate={async (next) => {
              setSettings(next);
              await saveSettings(next);
            }}
            onClearHistory={async () => {
              await clearAllHistory();
              await refreshLibraryAndHistory();
              showNotice('Download history cleared');
            }}
            onClearLibrary={async () => {
              await clearAllVaultFiles();
              await refreshLibraryAndHistory();
              showNotice('Media Library cleared');
            }}
          />
        )}

        {tab === 'help' && <HelpView />}
      </main>

      {inspection && (
        <QualitySheet
          result={inspection}
          selectedFormatId={selectedFormatId}
          onSelectFormat={setSelectedFormatId}
          onDownload={handleDownloadFormat}
          onPreview={(srcUrl, title, category) =>
            setPreviewState({ title, category, srcUrl, fileName: `${title}.${category}` })
          }
          onClose={() => setInspection(null)}
        />
      )}

      {previewState && (
        <MediaPreviewModal
          title={previewState.title}
          category={previewState.category}
          srcUrl={previewState.srcUrl}
          blob={previewState.blob}
          fileName={previewState.fileName}
          onClose={() => setPreviewState(null)}
          onNotice={showNotice}
        />
      )}

      {toast && <div className="toast-pill">{toast}</div>}
    </div>
  );
}
