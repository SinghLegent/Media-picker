import React from 'react';
import { ExternalLink, Shield } from 'lucide-react';
import { PLATFORM_GUIDES, SHOWCASE_PLATFORMS } from '../services/platformDetector';

export const HelpView: React.FC = () => {
  return (
    <div className="view-stack">
      <div>
        <h1>Help &amp; Platform Guides</h1>
        <p className="muted-text">Official download &amp; export methods + iPhone / Desktop PWA setup</p>
      </div>

      <section className="glass-card purple-glow-card">
        <div className="section-icon-head">
          <Shield size={18} className="purple-text" />
          <h3>iPhone &amp; Desktop PWA Installation</h3>
        </div>
        <ol className="official-steps">
          <li>Run <code>npm install</code> then <code>npm run dev</code> and <code>npm run server</code> locally on your computer.</li>
          <li>Open the local network URL in <strong>Safari on iPhone</strong> (or Chrome/Edge on Mac &amp; Windows).</li>
          <li>On iPhone Safari, tap <strong>Share → Add to Home Screen</strong> to launch Media Vault full-screen like a native app.</li>
          <li>In Media Library, tap <strong>Save</strong> or preview any item and tap <strong>Save to Device / iPhone Files</strong> to store directly in the iOS Files app.</li>
        </ol>
      </section>

      {SHOWCASE_PLATFORMS.map((key) => {
        const g = PLATFORM_GUIDES[key];
        return (
          <section key={key} className="glass-card">
            <div className="row-between">
              <h3>{g.displayName}</h3>
              <span className="platform-badge">{g.allowsDirectDownload ? 'Direct Supported' : 'Official Export'}</span>
            </div>
            <p className="muted-text">{g.summary}</p>
            <ol className="official-steps">
              {g.officialSteps.map((s, idx) => (
                <li key={idx}>{s}</li>
              ))}
            </ol>
            {g.officialPortalUrl && (
              <a className="secondary-btn" href={g.officialPortalUrl} target="_blank" rel="noreferrer">
                <ExternalLink size={15} />
                <span>Official Portal</span>
              </a>
            )}
          </section>
        );
      })}
    </div>
  );
};
