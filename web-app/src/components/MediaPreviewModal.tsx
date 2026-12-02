import React, { useEffect, useState } from 'react';
import { Download, X } from 'lucide-react';
import { MediaCategory } from '../types/media';
import { saveBlobToDeviceOrIosFiles } from '../utils/formatters';

interface MediaPreviewModalProps {
  title: string;
  category: MediaCategory;
  srcUrl?: string;
  blob?: Blob;
  fileName: string;
  onClose: () => void;
  onNotice?: (msg: string) => void;
}

export const MediaPreviewModal: React.FC<MediaPreviewModalProps> = ({
  title,
  category,
  srcUrl,
  blob,
  fileName,
  onClose,
  onNotice
}) => {
  const [objectUrl, setObjectUrl] = useState<string | null>(null);

  useEffect(() => {
    if (blob) {
      const url = URL.createObjectURL(blob);
      setObjectUrl(url);
      return () => URL.revokeObjectURL(url);
    }
    setObjectUrl(null);
  }, [blob]);

  const mediaSrc = objectUrl || srcUrl || '';

  return (
    <div className="sheet-backdrop" onClick={onClose}>
      <div className="preview-modal" onClick={(e) => e.stopPropagation()}>
        <div className="sheet-header">
          <div className="preview-title-wrap">
            <h3>{title}</h3>
            <span className="muted-text">{fileName}</span>
          </div>
          <button className="icon-btn" onClick={onClose} aria-label="Close preview">
            <X size={18} />
          </button>
        </div>

        <div className="preview-stage">
          {category === 'video' && <video src={mediaSrc} controls playsInline autoPlay className="preview-video" />}
          {category === 'image' && <img src={mediaSrc} alt={title} className="preview-image" />}
          {category === 'audio' && (
            <div className="preview-audio-box">
              <div className="audio-orb">♪</div>
              <audio src={mediaSrc} controls autoPlay style={{ width: '100%' }} />
            </div>
          )}
        </div>

        {blob && (
          <button
            className="primary-pill-btn full-width"
            onClick={async () => {
              const msg = await saveBlobToDeviceOrIosFiles(blob, fileName);
              onNotice?.(msg);
            }}
          >
            <Download size={18} />
            <span>Save to Device / iPhone Files</span>
          </button>
        )}
      </div>
    </div>
  );
};
