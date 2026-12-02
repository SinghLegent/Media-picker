import { PlatformGuide, PlatformType } from '../types/media';

const DIRECT_EXTS = new Set([
  'mp4', 'm4v', 'mov', 'webm', 'mkv', 'mp3', 'm4a', 'wav', 'aac', 'ogg', 'flac',
  'jpg', 'jpeg', 'png', 'webp', 'gif'
]);

export const PLATFORM_GUIDES: Record<PlatformType, PlatformGuide> = {
  youtube: {
    platform: 'youtube',
    displayName: 'YouTube',
    shortCode: 'YT',
    allowsDirectDownload: false,
    summary: 'Public metadata & thumbnail via YouTube oEmbed. Streams are protected by YouTube ToS & DRM.',
    limitationReason: 'YouTube restricts third-party direct stream extraction and protects video streams with encrypted signatures.',
    officialMethodTitle: 'Official YouTube Download & Studio Export',
    officialSteps: [
      'Use the official Download button in the YouTube app (YouTube Premium or eligible videos).',
      'For your own uploads: open YouTube Studio > Content > Menu > Download MP4.',
      'For your personal archive: use Google Takeout (YouTube).'
    ],
    officialPortalUrl: 'https://studio.youtube.com/'
  },
  youtube_shorts: {
    platform: 'youtube_shorts',
    displayName: 'YouTube Shorts',
    shortCode: 'Shorts',
    allowsDirectDownload: false,
    summary: 'Public metadata via oEmbed. Official YouTube Studio or Premium offline download is required.',
    limitationReason: 'YouTube Shorts uses encrypted adaptive streams restricted under YouTube Terms of Service.',
    officialMethodTitle: 'Official YouTube Shorts Export',
    officialSteps: [
      'For your own Shorts: open YouTube Studio > Content > Download MP4.',
      'Or export your channel archive via Google Takeout.'
    ],
    officialPortalUrl: 'https://studio.youtube.com/'
  },
  instagram: {
    platform: 'instagram',
    displayName: 'Instagram',
    shortCode: 'IG',
    allowsDirectDownload: false,
    summary: 'Respects Instagram privacy & authentication controls.',
    limitationReason: 'Instagram requires authenticated sessions and restricts automated media scraping.',
    officialMethodTitle: 'Official Instagram Archive Export',
    officialSteps: [
      'Open Instagram > Accounts Center > Your information and permissions > Download your information.',
      'Once downloaded, import or extract audio locally in Media Vault.'
    ],
    officialPortalUrl: 'https://accountscenter.instagram.com/'
  },
  instagram_reels: {
    platform: 'instagram_reels',
    displayName: 'Instagram Reels',
    shortCode: 'Reels',
    allowsDirectDownload: false,
    summary: 'Supports creator-permitted in-app downloads and official Data Export.',
    limitationReason: 'Reels streams are gated behind authenticated endpoints.',
    officialMethodTitle: 'Official Reels Save & Export',
    officialSteps: [
      'Tap Share > Download inside the Instagram app when enabled by the creator.',
      'For your own Reels: export cleanly from your Archive or Camera Roll.'
    ],
    officialPortalUrl: 'https://accountscenter.instagram.com/'
  },
  instagram_stories: {
    platform: 'instagram_stories',
    displayName: 'Instagram Stories',
    shortCode: 'Stories',
    allowsDirectDownload: false,
    summary: 'Only authorized personal archive exports are supported.',
    limitationReason: 'Stories require personal authentication and are never scraped or bypassed.',
    officialMethodTitle: 'Official Instagram Story Archive',
    officialSteps: [
      'Open your Instagram Profile > Menu > Archive > Stories Archive > Save Photo/Video.'
    ],
    officialPortalUrl: 'https://www.instagram.com/'
  },
  tiktok: {
    platform: 'tiktok',
    displayName: 'TikTok',
    shortCode: 'TT',
    allowsDirectDownload: false,
    summary: 'Public oEmbed preview supported. Official Save Video or TikTok Data Export required.',
    limitationReason: 'TikTok signs media URLs to authenticated sessions and enforces creator download flags.',
    officialMethodTitle: 'Official TikTok Save & Export',
    officialSteps: [
      'Tap Share > Save video inside TikTok when enabled by the creator.',
      'For your own watermark-free drafts: export directly from TikTok Studio before posting.'
    ],
    officialPortalUrl: 'https://www.tiktok.com/setting/download-your-data'
  },
  snapchat: {
    platform: 'snapchat',
    displayName: 'Snapchat',
    shortCode: 'Snap',
    allowsDirectDownload: false,
    summary: 'Snapchat Memories & My Data exports only.',
    limitationReason: 'Snapchat protects ephemeral Snaps and Stories behind authenticated encryption.',
    officialMethodTitle: 'Official Snapchat Memories Export',
    officialSteps: [
      'Press and hold your Snap in Memories > Export > Save to Device/Files.',
      'Or request a ZIP archive at accounts.snapchat.com > My Data.'
    ],
    officialPortalUrl: 'https://accounts.snapchat.com/'
  },
  facebook: {
    platform: 'facebook',
    displayName: 'Facebook',
    shortCode: 'FB',
    allowsDirectDownload: false,
    summary: 'Authorized Creator & Download Your Information exports.',
    limitationReason: 'Facebook restricts unauthenticated media extraction.',
    officialMethodTitle: 'Official Facebook Video Export',
    officialSteps: [
      'For your own uploads: open video menu > Download video or Meta Business Suite.',
      'For full archive: Settings > Accounts Center > Download your information.'
    ],
    officialPortalUrl: 'https://www.facebook.com/dyi/'
  },
  facebook_reels: {
    platform: 'facebook_reels',
    displayName: 'Facebook Reels',
    shortCode: 'FB Reels',
    allowsDirectDownload: false,
    summary: 'Authorized Meta Business Suite & personal archive exports.',
    limitationReason: 'Facebook Reels streams require authenticated session permissions.',
    officialMethodTitle: 'Official Facebook Reels Export',
    officialSteps: [
      'Export your own Reels cleanly from Meta Business Suite or Download Your Information.'
    ],
    officialPortalUrl: 'https://business.facebook.com/'
  },
  x_twitter: {
    platform: 'x_twitter',
    displayName: 'X (Twitter)',
    shortCode: 'X',
    allowsDirectDownload: false,
    summary: 'Respects creator download flags and X Data Archive exports.',
    limitationReason: 'X restricts stream access behind authenticated API tokens.',
    officialMethodTitle: 'Official X Video Download & Archive',
    officialSteps: [
      'Where enabled by the author/X Premium: tap ••• on the video > Download video.',
      'For your own media: Settings > Your Account > Download an archive of your data.'
    ],
    officialPortalUrl: 'https://x.com/settings/download_your_data'
  },
  reddit: {
    platform: 'reddit',
    displayName: 'Reddit',
    shortCode: 'Reddit',
    allowsDirectDownload: true,
    summary: 'Resolves public unauthenticated i.redd.it images & v.redd.it MP4 streams when exposed.',
    limitationReason: 'Private or quarantined communities require login and are not bypassed.',
    officialMethodTitle: 'Official Reddit Save & Data Request',
    officialSteps: [
      'Public i.redd.it and v.redd.it media are inspected via Reddit public JSON when available.',
      'For private history: visit Reddit Settings > Request Data.'
    ],
    officialPortalUrl: 'https://www.reddit.com/settings/data-request'
  },
  pinterest: {
    platform: 'pinterest',
    displayName: 'Pinterest',
    shortCode: 'Pin',
    allowsDirectDownload: false,
    summary: 'Respects Pinterest copyright controls and official Pin image downloads.',
    limitationReason: 'Pinterest serves board streams behind authenticated endpoints.',
    officialMethodTitle: 'Official Pinterest Pin Download',
    officialSteps: [
      'Open the Pin > tap ••• > Download image.'
    ],
    officialPortalUrl: 'https://www.pinterest.com/'
  },
  vimeo: {
    platform: 'vimeo',
    displayName: 'Vimeo',
    shortCode: 'Vimeo',
    allowsDirectDownload: false,
    summary: 'Public metadata via Vimeo oEmbed. Creator-enabled downloads appear on Vimeo.',
    limitationReason: 'Vimeo enforces creator privacy settings and HLS DRM on protected videos.',
    officialMethodTitle: 'Official Vimeo Download',
    officialSteps: [
      'Click the Download button below the video on Vimeo.com when enabled by the creator.',
      'For your own videos: Vimeo Library > Distribution > File download.'
    ],
    officialPortalUrl: 'https://vimeo.com/manage/videos'
  },
  dailymotion: {
    platform: 'dailymotion',
    displayName: 'Dailymotion',
    shortCode: 'DM',
    allowsDirectDownload: false,
    summary: 'Public metadata via Dailymotion oEmbed. Studio exports supported for your channel.',
    limitationReason: 'Dailymotion uses protected adaptive HLS streams.',
    officialMethodTitle: 'Official Dailymotion Studio Export',
    officialSteps: [
      'Open Dailymotion Studio > Media > Export original file for your own uploads.'
    ],
    officialPortalUrl: 'https://www.dailymotion.com/partner'
  },
  direct_media: {
    platform: 'direct_media',
    displayName: 'Direct Media URL',
    shortCode: 'Direct',
    allowsDirectDownload: true,
    summary: 'Full direct download, resolution detection, and FFmpeg.wasm MP3/WAV/M4A audio extraction for authorized MP4, MP3, JPG, PNG, and WebP URLs.',
    limitationReason: 'Remote server must permit CORS or be accessed through your local household adapter.',
    officialMethodTitle: 'Direct Media Verification',
    officialSteps: [
      'Paste any direct .mp4, .mp3, .m4a, .wav, .jpg, or .png link.'
    ],
    officialPortalUrl: ''
  },
  unsupported: {
    platform: 'unsupported',
    displayName: 'Unsupported Source',
    shortCode: 'Other',
    allowsDirectDownload: false,
    summary: 'Unrecognized URL.',
    limitationReason: 'Enter a valid http:// or https:// URL from a supported platform or direct media file.',
    officialMethodTitle: 'Check URL Format',
    officialSteps: ['Verify the URL starts with https:// and points to a valid source.'],
    officialPortalUrl: ''
  }
};

export const SHOWCASE_PLATFORMS: PlatformType[] = [
  'youtube', 'youtube_shorts', 'instagram', 'instagram_reels', 'instagram_stories',
  'tiktok', 'snapchat', 'facebook', 'facebook_reels', 'x_twitter', 'reddit',
  'pinterest', 'vimeo', 'dailymotion', 'direct_media'
];

export function normalizeUrl(raw: string): string | null {
  const trimmed = raw.trim();
  if (!trimmed) return null;
  const candidate = /^https?:\/\//i.test(trimmed)
    ? trimmed
    : trimmed.includes('.') && !trimmed.includes(' ')
      ? `https://${trimmed}`
      : null;
  if (!candidate) return null;
  try {
    const parsed = new URL(candidate);
    if (!['http:', 'https:'].includes(parsed.protocol)) return null;
    if (!parsed.hostname || (!parsed.hostname.includes('.') && parsed.hostname !== 'localhost')) return null;
    return parsed.toString();
  } catch {
    return null;
  }
}

export function detectPlatform(raw: string): PlatformType {
  const normalized = normalizeUrl(raw);
  if (!normalized) return 'unsupported';
  const parsed = new URL(normalized);
  const host = parsed.hostname.toLowerCase().replace(/^www\./, '').replace(/^m\./, '');
  const path = parsed.pathname.toLowerCase();
  const ext = path.split('/').pop()?.split('.').pop() || '';
  if (DIRECT_EXTS.has(ext)) return 'direct_media';

  if (host === 'youtu.be' || host.endsWith('youtube.com')) {
    return path.startsWith('/shorts/') ? 'youtube_shorts' : 'youtube';
  }
  if (host.endsWith('instagram.com') || host === 'instagr.am') {
    if (path.startsWith('/reel/') || path.startsWith('/reels/')) return 'instagram_reels';
    if (path.startsWith('/stories/')) return 'instagram_stories';
    return 'instagram';
  }
  if (host.endsWith('tiktok.com')) return 'tiktok';
  if (host.endsWith('snapchat.com')) return 'snapchat';
  if (host.endsWith('facebook.com') || host === 'fb.watch' || host === 'fb.com') {
    return path.startsWith('/reel/') || path.startsWith('/reels/') ? 'facebook_reels' : 'facebook';
  }
  if (host === 'x.com' || host.endsWith('.x.com') || host === 'twitter.com' || host === 't.co') return 'x_twitter';
  if (host.endsWith('reddit.com') || host === 'redd.it' || host === 'i.redd.it' || host === 'v.redd.it') return 'reddit';
  if (host.endsWith('pinterest.com') || host === 'pin.it') return 'pinterest';
  if (host.endsWith('vimeo.com')) return 'vimeo';
  if (host.endsWith('dailymotion.com') || host === 'dai.ly') return 'dailymotion';
  return 'direct_media';
}
