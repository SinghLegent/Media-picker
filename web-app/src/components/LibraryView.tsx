import React, { useMemo, useRef, useState } from 'react';
import { Check, Image as ImageIcon, Music, Play, Plus, Search, Trash2, Video, X } from 'lucide-react';
import { MediaCategory, VaultFileRecord } from '../types/media';
import { formatBytes, saveBlobToDeviceOrIosFiles } from '../utils/formatters';

interface LibraryViewProps {
  files: VaultFileRecord[];
  onPreviewFile: (file: VaultFileRecord) => void;
  onDeleteFile: (id: string) => void;
  onImportLocalFile: (file: File, category: MediaCategory) => void;
  onNotice: (msg: string) => void;
}

export const LibraryView: React.FC<LibraryViewProps> = ({
  files,
  onPreviewFile,
  onDeleteFile,
  onImportLocalFile,
  onNotice
}) => {
  const [query, setQuery] = useState('');
  const [filter, setFilter] = useState<'all' | MediaCategory>('all');
  const [fabOpen, setFabOpen] = useState(false);

  const imgInputRef = useRef<HTMLInputElement | null>(null);
  const vidInputRef = useRef<HTMLInputElement | null>(null);
  const audInputRef = useRef<HTMLInputElement | null>(null);

  const filtered = useMemo(() => {
    return files.filter((f) => {
      const catMatch = filter === 'all' || f.category === filter;
      const qMatch =
        !query.trim() ||
        f.fileName.toLowerCase().includes(query.toLowerCase()) ||
        f.title.toLowerCase().includes(query.toLowerCase());
      return catMatch && qMatch;
    });
  }, [files, filter, query]);

  return (
    <div className="library-container">
      <div className="library-header">
        <div>
          <h1>Media Library</h1>
          <p className="muted-text">Your downloaded &amp; extracted files</p>
        </div>
        <img src="/icon.svg" alt="Vault" className="library-avatar" />
      </div>

      <div className="library-search">
        <Search size={17} className="muted-text" />
        <input
          type="text"
          placeholder="Search files..."
          value={query}
          onChange={(e) => setQuery(e.target.value)}
        />
      </div>

      {/* Emerald Active Pill Filter Bar matching Screenshot 3 */}
      <div className="library-filter-row">
        {(['all', 'image', 'video', 'audio'] as const).map((key) => {
          const active = filter === key;
          const label =
            key === 'all' ? 'All' : key === 'image' ? 'Images' : key === 'video' ? 'Videos' : 'Audio';
          return (
            <button
              key={key}
              className={`lib-filter-pill ${active ? 'active' : ''}`}
              onClick={() => setFilter(key)}
            >
              {active && <Check size={14} />}
              <span>{label}</span>
            </button>
          );
        })}
      </div>

      {filtered.length === 0 ? (
        <div className="glass-card empty-state">
          <h3>Your Media Library is empty</h3>
          <p className="muted-text">Download media from the Dashboard or tap + to add files locally.</p>
        </div>
      ) : (
        <div className="library-grid">
          {filtered.map((file) => (
            <div key={file.id} className="lib-card" onClick={() => onPreviewFile(file)}>
              <div className="lib-thumb">
                <span className={`cat-badge ${file.category}`}>{file.category.toUpperCase()}</span>
                <button
                  className="lib-delete-btn"
                  title="Delete"
                  onClick={(e) => {
                    e.stopPropagation();
                    onDeleteFile(file.id);
                  }}
                >
                  <Trash2 size={14} />
                </button>

                {file.category === 'image' && (
                  <img
                    src={file.thumbnailDataUrl || URL.createObjectURL(file.blob)}
                    alt={file.fileName}
                    className="lib-thumb-img"
                  />
                )}
                {file.category === 'video' && (
                  <>
                    {file.thumbnailDataUrl && (
                      <img src={file.thumbnailDataUrl} alt={file.fileName} className="lib-thumb-img" />
                    )}
                    <div className="lib-play-circle">
                      <Play size={22} fill="white" />
                    </div>
                  </>
                )}
                {file.category === 'audio' && <Music size={34} className="muted-text" />}
              </div>

              <div className="lib-card-body">
                <div className="lib-filename">{file.fileName}</div>
                <div className="lib-card-meta">
                  <span>{formatBytes(file.fileSizeBytes)}</span>
                  <button
                    className="text-link-btn"
                    onClick={async (e) => {
                      e.stopPropagation();
                      const msg = await saveBlobToDeviceOrIosFiles(file.blob, file.fileName);
                      onNotice(msg);
                    }}
                  >
                    Save
                  </button>
                </div>
              </div>
            </div>
          ))}
        </div>
      )}

      {/* Hidden inputs for local file additions */}
      <input
        ref={imgInputRef}
        type="file"
        accept="image/*"
        hidden
        onChange={(e) => {
          const f = e.target.files?.[0];
          if (f) onImportLocalFile(f, 'image');
          e.target.value = '';
        }}
      />
      <input
        ref={vidInputRef}
        type="file"
        accept="video/*"
        hidden
        onChange={(e) => {
          const f = e.target.files?.[0];
          if (f) onImportLocalFile(f, 'video');
          e.target.value = '';
        }}
      />
      <input
        ref={audInputRef}
        type="file"
        accept="audio/*"
        hidden
        onChange={(e) => {
          const f = e.target.files?.[0];
          if (f) onImportLocalFile(f, 'audio');
          e.target.value = '';
        }}
      />

      {/* Expandable Speed-Dial FAB matching Screenshot 3 */}
      <div className="speed-dial">
        {fabOpen && (
          <div className="speed-dial-items">
            <button
              className="speed-dial-item"
              onClick={() => {
                setFabOpen(false);
                imgInputRef.current?.click();
              }}
            >
              <span className="sd-label">Image</span>
              <span className="sd-icon">
                <ImageIcon size={17} />
              </span>
            </button>
            <button
              className="speed-dial-item"
              onClick={() => {
                setFabOpen(false);
                vidInputRef.current?.click();
              }}
            >
              <span className="sd-label">Video</span>
              <span className="sd-icon">
                <Video size={17} />
              </span>
            </button>
            <button
              className="speed-dial-item"
              onClick={() => {
                setFabOpen(false);
                audInputRef.current?.click();
              }}
            >
              <span className="sd-label">Audio</span>
              <span className="sd-icon">
                <Music size={17} />
              </span>
            </button>
          </div>
        )}
        <button className="emerald-fab" onClick={() => setFabOpen((v) => !v)} aria-label="Add local media">
          {fabOpen ? <X size={22} /> : <Plus size={22} />}
        </button>
      </div>
    </div>
  );
};
