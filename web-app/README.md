# Media Vault (Local Household Web App & PWA)

A private, local-only personal media management workspace built with **React**, **TypeScript**, **Vite**, **IndexedDB**, **FFmpeg.wasm**, and an optional local Express adapter server.

## Run Locally (Mac & Windows)

1. Install dependencies:
   ```bash
   cd web-app
   npm install
   ```
2. Start the local household backend adapter (terminal 1):
   ```bash
   npm run server
   ```
   This runs strictly on `http://127.0.0.1:8787` for oEmbed metadata, public Reddit JSON resolution, and CORS-safe direct media streaming.
3. Start the web app (terminal 2):
   ```bash
   npm run dev -- --host
   ```
4. Open `http://localhost:5173` on your computer (or the LAN IP printed by Vite on your iPhone).

## Install as an iPhone Home Screen App (PWA)

1. Connect your iPhone to the same Wi-Fi network as your computer.
2. Open the Vite LAN URL (e.g. `http://192.168.1.x:5173`) in **Safari on iPhone**.
3. Tap the **Share** button in Safari and choose **Add to Home Screen**.
4. Open **Media Vault** from your Home Screen — it launches standalone with no browser bars.
5. **Saving to iPhone Files App:** Because iOS PWAs store files in IndexedDB inside the standalone container, tap **Save** on any file in **Media Library** or **Save to Device / iPhone Files** in the preview modal to open the native iOS Share Sheet and choose **Save to Files**.
