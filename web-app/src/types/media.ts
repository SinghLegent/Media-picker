export type PlatformType =
  | 'youtube'
  | 'youtube_shorts'
  | 'instagram'
  | 'instagram_reels'
  | 'instagram_stories'
  | 'tiktok'
  | 'snapchat'
  | 'facebook'
  | 'facebook_reels'
  | 'x_twitter'
  | 'reddit'
  | 'pinterest'
  | 'vimeo'
  | 'dailymotion'
  | 'direct_media'
  | 'unsupported';

export type MediaCategory = 'video' | 'audio' | 'image';
export type AudioFormat = 'mp3' | 'm4a' | 'wav' | 'original';
export type AudioBitrate = 128 | 192 | 256 | 320;
export type ThemeMode = 'dark' | 'light';

export interface PlatformGuide {
  platform: PlatformType;
  displayName: string;
  shortCode: string;
  allowsDirectDownload: boolean;
  summary: string;
  limitationReason: string;
  officialMethodTitle: string;
  officialSteps: string[];
  officialPortalUrl: string;
}

export interface DownloadFormatOption {
  id: string;
  label: string;
  ext: string;
  category: MediaCategory;
  resolutionLabel?: string;
  bitrateKbps?: number;
  fileSizeBytes?: number;
  downloadUrl?: string;
  requiresAudioExtraction?: boolean;
  targetAudioFormat?: AudioFormat;
  imageQuality?: 'original' | 'high' | 'standard';
}

export interface MediaInspectionResult {
  inputUrl: string;
  normalizedUrl: string;
  platform: PlatformType;
  platformName: string;
  title: string;
  author?: string;
  thumbnailUrl?: string;
  durationSec?: number;
  fileSizeBytes?: number;
  resolutionLabel?: string;
  category: MediaCategory;
  directDownloadAvailable: boolean;
  availableFormats: DownloadFormatOption[];
  officialGuide?: PlatformGuide;
  previewUrl?: string;
}

export interface VaultFileRecord {
  id: string;
  title: string;
  fileName: string;
  platformName: string;
  category: MediaCategory;
  ext: string;
  resolutionOrBitrate: string;
  fileSizeBytes: number;
  sourceUrl: string;
  thumbnailDataUrl?: string;
  blob: Blob;
  createdAt: number;
}

export interface HistoryRecord {
  id: string;
  url: string;
  title: string;
  platformName: string;
  category: MediaCategory;
  formatLabel: string;
  resolutionOrBitrate: string;
  fileSizeBytes?: number;
  status: 'Completed' | 'Official Export' | 'Error';
  errorMessage?: string;
  createdAt: number;
}

export interface UserSettings {
  defaultVideoQuality: string;
  defaultAudioFormat: AudioFormat;
  defaultAudioBitrate: AudioBitrate;
  defaultDownloadLocation: string;
  theme: ThemeMode;
  localAdapterUrl: string;
}

export interface BatchQueueItem {
  id: string;
  rawUrl: string;
  platformName: string;
  title?: string;
  status: 'queued' | 'inspecting' | 'downloading' | 'completed' | 'official' | 'error';
  progress: number;
  detail: string;
}
