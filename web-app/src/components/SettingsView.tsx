import React from 'react';
import { AudioBitrate, AudioFormat, UserSettings } from '../types/media';

interface SettingsViewProps {
  settings: UserSettings;
  onUpdate: (next: UserSettings) => void;
  onClearHistory: () => void;
  onClearLibrary: () => void;
}

export const SettingsView: React.FC<SettingsViewProps> = ({
  settings,
  onUpdate,
  onClearHistory,
  onClearLibrary
}) => {
  return (
    <div className="view-stack">
      <div>
        <h1>Settings</h1>
        <p className="muted-text">Personal household preferences stored locally in IndexedDB</p>
      </div>

      <section className="glass-card">
        <h3>Appearance</h3>
        <div className="chip-row">
          {(['dark', 'light'] as const).map((t) => (
            <button
              key={t}
              className={`pill-chip ${settings.theme === t ? 'active-purple' : ''}`}
              onClick={() => onUpdate({ ...settings, theme: t })}
            >
              {t === 'dark' ? 'Obsidian Dark' : 'Alabaster Light'}
            </button>
          ))}
        </div>
      </section>

      <section className="glass-card">
        <h3>Default Media Quality</h3>
        <label className="field-label">Default Video Quality</label>
        <select
          className="vault-select"
          value={settings.defaultVideoQuality}
          onChange={(e) => onUpdate({ ...settings, defaultVideoQuality: e.target.value })}
        >
          <option value="highest">Highest Available</option>
          <option value="2160p">2160p 4K</option>
          <option value="1440p">1440p 2K</option>
          <option value="1080p">1080p Full HD</option>
          <option value="720p">720p HD</option>
          <option value="480p">480p</option>
          <option value="360p">360p</option>
        </select>

        <label className="field-label">Default Audio Format</label>
        <div className="chip-row">
          {(['mp3', 'm4a', 'wav', 'original'] as AudioFormat[]).map((fmt) => (
            <button
              key={fmt}
              className={`pill-chip ${settings.defaultAudioFormat === fmt ? 'active-purple' : ''}`}
              onClick={() => onUpdate({ ...settings, defaultAudioFormat: fmt })}
            >
              {fmt.toUpperCase()}
            </button>
          ))}
        </div>

        <label className="field-label">Default Audio Bitrate</label>
        <div className="chip-row">
          {([128, 192, 256, 320] as AudioBitrate[]).map((kbps) => (
            <button
              key={kbps}
              className={`pill-chip ${settings.defaultAudioBitrate === kbps ? 'active-gold' : ''}`}
              onClick={() => onUpdate({ ...settings, defaultAudioBitrate: kbps })}
            >
              {kbps} kbps
            </button>
          ))}
        </div>

        <label className="field-label">Default Download Location</label>
        <input
          className="vault-input standalone-input"
          value={settings.defaultDownloadLocation}
          onChange={(e) => onUpdate({ ...settings, defaultDownloadLocation: e.target.value })}
        />
      </section>

      <section className="glass-card">
        <h3>Local Household Adapter Server</h3>
        <p className="muted-text">
          Run <code>npm run server</code> on your computer to inspect oEmbed, Reddit JSON, and direct media streams without CORS errors.
        </p>
        <input
          className="vault-input standalone-input"
          value={settings.localAdapterUrl}
          placeholder="http://127.0.0.1:8787"
          onChange={(e) => onUpdate({ ...settings, localAdapterUrl: e.target.value })}
        />
      </section>

      <section className="glass-card">
        <h3>Privacy &amp; Data Control</h3>
        <p className="muted-text">
          No public accounts, no search indexing (noindex), no analytics, and no trackers.
        </p>
        <div className="row-gap">
          <button className="danger-outline-btn" onClick={onClearHistory}>
            Clear Download History
          </button>
          <button className="danger-outline-btn" onClick={onClearLibrary}>
            Clear Media Library Files
          </button>
        </div>
      </section>
    </div>
  );
};
