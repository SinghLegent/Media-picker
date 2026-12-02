import {
  AudioBitrate,
  DownloadFormatOption,
  MediaCategory,
  MediaInspectionResult
} from '../types/media';
import { detectPlatform, normalizeUrl, PLATFORM_GUIDES } from './platformDetector';

function categoryFromContentType(ct: string, ext: string): MediaCategory | null {
  const lower = ct.toLowerCase();
  if (lower.startsWith('video/') || ['mp4', 'm4v', 'mov', 'webm', 'mkv'].includes(ext)) return 'video';
  if (lower.startsWith('audio/') || ['mp3', 'm4a', 'wav', 'aac', 'ogg', 'flac'].includes(ext)) return 'audio';
  if (lower.startsWith('image/') || ['jpg', 'jpeg', 'png', 'webp', 'gif'].includes(ext)) return 'image';
  return null;
}

function buildDirectFormats(
  url: string,
  category: MediaCategory,
  ext: string,
  sizeBytes?: number,
  resolutionLabel?: string
): DownloadFormatOption[] {
  if (category === 'video') {
    const bitrates: AudioBitrate[] = [320, 256, 192, 128];
    return [
      {
        id: 'video_original',
        label: `${resolutionLabel || 'Original'} (${ext.toUpperCase()})`,
        ext,
        category: 'video',
        resolutionLabel: resolutionLabel || 'Original',
        fileSizeBytes: sizeBytes,
        downloadUrl: url
      },
      ...bitrates.map((kbps) => ({
        id: `audio_mp3_${kbps}`,
        label: `Extract MP3 • ${kbps} kbps`,
        ext: 'mp3',
        category: 'audio' as MediaCategory,
        bitrateKbps: kbps,
        downloadUrl: url,
        requiresAudioExtraction: true,
        targetAudioFormat: 'mp3' as const
      })),
      {
        id: 'audio_m4a_256',
        label: 'Extract M4A • 256 kbps',
        ext: 'm4a',
        category: 'audio',
        bitrateKbps: 256,
        downloadUrl: url,
        requiresAudioExtraction: true,
        targetAudioFormat: 'm4a'
      },
      {
        id: 'audio_wav',
        label: 'Extract WAV (Lossless PCM)',
        ext: 'wav',
        category: 'audio',
        downloadUrl: url,
        requiresAudioExtraction: true,
        targetAudioFormat: 'wav'
      }
    ];
  }
  if (category === 'audio') {
    return [
      {
        id: 'audio_original',
        label: `Original Audio (${ext.toUpperCase()})`,
        ext,
        category: 'audio',
        fileSizeBytes: sizeBytes,
        downloadUrl: url
      },
      {
        id: 'audio_to_wav',
        label: 'Convert to WAV',
        ext: 'wav',
        category: 'audio',
        downloadUrl: url,
        requiresAudioExtraction: true,
        targetAudioFormat: 'wav'
      }
    ];
  }
  return [
    {
      id: 'img_original',
      label: `Original Resolution (${ext.toUpperCase()})`,
      ext,
      category: 'image',
      resolutionLabel: 'Original',
      fileSizeBytes: sizeBytes,
      downloadUrl: url,
      imageQuality: 'original'
    },
    {
      id: 'img_high',
      label: 'High Quality (92% JPG)',
      ext: 'jpg',
      category: 'image',
      resolutionLabel: 'High',
      downloadUrl: url,
      imageQuality: 'high'
    },
    {
      id: 'img_std',
      label: 'Standard Quality (75% JPG)',
      ext: 'jpg',
      category: 'image',
      resolutionLabel: 'Standard',
      downloadUrl: url,
      imageQuality: 'standard'
    }
  ];
}

export async function inspectMediaUrl(
  rawUrl: string,
  localAdapterUrl: string
): Promise<MediaInspectionResult> {
  const normalizedUrl = normalizeUrl(rawUrl);
  if (!normalizedUrl) {
    throw new Error('Invalid URL. Please enter a valid http:// or https:// media link.');
  }

  const platform = detectPlatform(normalizedUrl);
  if (platform === 'unsupported') {
    throw new Error('Unsupported platform or malformed link.');
  }

  const guide = PLATFORM_GUIDES[platform];
  const adapterBase = localAdapterUrl.trim().replace(/\/$/, '');

  // Query local household adapter when running locally
  if (adapterBase) {
    try {
      const resp = await fetch(`${adapterBase}/api/inspect`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ url: normalizedUrl })
      });
      if (resp.status === 401 || resp.status === 403) {
        throw new Error('Private or protected content: access denied by source.');
      }
      if (resp.status === 404 || resp.status === 410) {
        throw new Error('Expired or removed link (404/410).');
      }
      if (resp.ok) {
        const data = await resp.json();
        if (data.kind === 'oembed') {
          return {
            inputUrl: rawUrl,
            normalizedUrl,
            platform,
            platformName: guide.displayName,
            title: data.title || `${guide.displayName} Media`,
            author: data.author,
            thumbnailUrl: data.thumbnailUrl,
            durationSec: data.durationSec || undefined,
            resolutionLabel: data.width && data.height ? `${Math.min(data.width, data.height)}p` : undefined,
            category: 'video',
            directDownloadAvailable: false,
            availableFormats: [],
            officialGuide: guide
          };
        }
        if (data.kind === 'direct' && data.directUrl) {
          const ext = data.directUrl.split('?')[0].split('.').pop()?.toLowerCase() || 'mp4';
          const cat = categoryFromContentType('', ext) || 'video';
          const proxied = `${adapterBase}/api/proxy?url=${encodeURIComponent(data.directUrl)}`;
          return {
            inputUrl: rawUrl,
            normalizedUrl,
            platform,
            platformName: guide.displayName,
            title: data.title || 'Reddit Media',
            author: data.author,
            thumbnailUrl: data.thumbnailUrl || (cat === 'image' ? proxied : undefined),
            category: cat,
            directDownloadAvailable: true,
            availableFormats: buildDirectFormats(proxied, cat, ext),
            previewUrl: proxied
          };
        }
        if (data.kind === 'head') {
          const finalUrl = data.finalUrl || normalizedUrl;
          const ext = finalUrl.split('?')[0].split('.').pop()?.toLowerCase() || 'mp4';
          const cat = categoryFromContentType(data.contentType || '', ext);
          if (!cat) {
            throw new Error(`Unsupported media format (${data.contentType || 'HTML webpage'}).`);
          }
          const proxied = `${adapterBase}/api/proxy?url=${encodeURIComponent(finalUrl)}`;
          const fileName = finalUrl.split('?')[0].split('/').pop() || `media.${ext}`;
          return {
            inputUrl: rawUrl,
            normalizedUrl: finalUrl,
            platform,
            platformName: guide.displayName,
            title: fileName,
            thumbnailUrl: cat === 'image' ? proxied : undefined,
            fileSizeBytes: data.contentLength || undefined,
            category: cat,
            directDownloadAvailable: true,
            availableFormats: buildDirectFormats(proxied, cat, ext, data.contentLength || undefined),
            previewUrl: proxied
          };
        }
      }
    } catch (err) {
      if (err instanceof Error && (err.message.includes('Private') || err.message.includes('Expired') || err.message.includes('Unsupported'))) {
        throw err;
      }
      // Fall through to pure browser inspection if local adapter server isn't started
    }
  }

  if (platform === 'direct_media') {
    const ext = normalizedUrl.split('?')[0].split('.').pop()?.toLowerCase() || '';
    const cat = categoryFromContentType('', ext);
    if (!cat) {
      throw new Error('Could not verify direct media file type. Start the local adapter server (`npm run server`) for CORS-safe header inspection.');
    }
    const fileName = normalizedUrl.split('?')[0].split('/').pop() || `media.${ext}`;
    return {
      inputUrl: rawUrl,
      normalizedUrl,
      platform,
      platformName: guide.displayName,
      title: fileName,
      thumbnailUrl: cat === 'image' ? normalizedUrl : undefined,
      category: cat,
      directDownloadAvailable: true,
      availableFormats: buildDirectFormats(normalizedUrl, cat, ext),
      previewUrl: normalizedUrl
    };
  }

  // Protected / official export platform fallback
  return {
    inputUrl: rawUrl,
    normalizedUrl,
    platform,
    platformName: guide.displayName,
    title: `${guide.displayName} Link`,
    category: 'video',
    directDownloadAvailable: false,
    availableFormats: [],
    officialGuide: guide
  };
}
