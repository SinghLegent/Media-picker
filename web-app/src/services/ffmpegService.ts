import { FFmpeg } from '@ffmpeg/ffmpeg';
import { fetchFile } from '@ffmpeg/util';
import { AudioBitrate, AudioFormat } from '../types/media';

let ffmpegInstance: FFmpeg | null = null;
const MAX_BROWSER_BYTES = 500 * 1024 * 1024; // 500 MB safe browser WASM limit

async function getFFmpeg(): Promise<FFmpeg> {
  if (ffmpegInstance && ffmpegInstance.loaded) return ffmpegInstance;
  const ffmpeg = new FFmpeg();
  await ffmpeg.load();
  ffmpegInstance = ffmpeg;
  return ffmpeg;
}

export async function extractAudioWithFFmpeg(
  sourceBlob: Blob,
  sourceName: string,
  targetFormat: AudioFormat,
  bitrateKbps: AudioBitrate,
  onProgress?: (ratio: number) => void
): Promise<{ blob: Blob; ext: string; mime: string }> {
  if (sourceBlob.size > MAX_BROWSER_BYTES) {
    throw new Error('File is too large for browser-side FFmpeg.wasm processing (> 500 MB).');
  }

  const ffmpeg = await getFFmpeg();
  if (onProgress) {
    ffmpeg.on('progress', ({ progress }) => onProgress(Math.min(0.99, Math.max(0, progress))));
  }

  const inExt = sourceName.split('.').pop()?.toLowerCase() || 'mp4';
  const inputName = `input.${inExt}`;
  const outExt = targetFormat === 'original' ? 'm4a' : targetFormat;
  const outputName = `output.${outExt}`;

  await ffmpeg.writeFile(inputName, await fetchFile(sourceBlob));

  const args: string[] = ['-i', inputName, '-vn'];
  if (targetFormat === 'mp3') {
    args.push('-c:a', 'libmp3lame', '-b:a', `${bitrateKbps}k`);
  } else if (targetFormat === 'm4a') {
    args.push('-c:a', 'aac', '-b:a', `${bitrateKbps}k`);
  } else if (targetFormat === 'wav') {
    args.push('-c:a', 'pcm_s16le');
  } else {
    args.push('-c:a', 'copy');
  }
  args.push(outputName);

  await ffmpeg.exec(args);
  const data = await ffmpeg.readFile(outputName);
  await ffmpeg.deleteFile(inputName).catch(() => {});
  await ffmpeg.deleteFile(outputName).catch(() => {});

  const mime =
    outExt === 'mp3'
      ? 'audio/mpeg'
      : outExt === 'wav'
        ? 'audio/wav'
        : 'audio/mp4';

  return {
    blob: new Blob([data], { type: mime }),
    ext: outExt,
    mime
  };
}
