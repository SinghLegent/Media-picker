import express from 'express';
import cors from 'cors';

const app = express();
const PORT = Number(process.env.PORT || 8787);

app.use(cors({ origin: true }));
app.use(express.json());

// Restrict to localhost / private household usage only
app.get('/api/health', (_req, res) => {
  res.json({ ok: true, mode: 'local-household-adapter' });
});

app.post('/api/inspect', async (req, res) => {
  const { url } = req.body || {};
  if (!url || typeof url !== 'string') {
    return res.status(400).json({ error: 'Invalid URL' });
  }

  try {
    const parsed = new URL(url);
    if (!['http:', 'https:'].includes(parsed.protocol)) {
      return res.status(400).json({ error: 'Unsupported protocol' });
    }

    // Check official oEmbed endpoints for public metadata
    const host = parsed.hostname.replace(/^www\./, '').toLowerCase();
    let oembedUrl = null;
    if (host.includes('youtube.com') || host === 'youtu.be') {
      oembedUrl = `https://www.youtube.com/oembed?format=json&url=${encodeURIComponent(url)}`;
    } else if (host.includes('vimeo.com')) {
      oembedUrl = `https://vimeo.com/api/oembed.json?url=${encodeURIComponent(url)}`;
    } else if (host.includes('dailymotion.com') || host === 'dai.ly') {
      oembedUrl = `https://www.dailymotion.com/services/oembed?format=json&url=${encodeURIComponent(url)}`;
    } else if (host.includes('tiktok.com')) {
      oembedUrl = `https://www.tiktok.com/oembed?url=${encodeURIComponent(url)}`;
    }

    if (oembedUrl) {
      const resp = await fetch(oembedUrl);
      if (resp.status === 401 || resp.status === 403) {
        return res.status(403).json({ error: 'Private or inaccessible content' });
      }
      if (resp.status === 404 || resp.status === 410) {
        return res.status(404).json({ error: 'Expired or unavailable link' });
      }
      if (resp.ok) {
        const data = await resp.json();
        return res.json({
          kind: 'oembed',
          title: data.title,
          author: data.author_name,
          thumbnailUrl: data.thumbnail_url,
          durationSec: data.duration || null,
          width: data.width || null,
          height: data.height || null
        });
      }
    }

    // Reddit public JSON inspection (no auth/cookies)
    if (host.includes('reddit.com') && !host.startsWith('i.') && !host.startsWith('v.')) {
      const clean = url.split('?')[0].replace(/\/$/, '') + '.json?raw_json=1';
      const resp = await fetch(clean, {
        headers: { 'User-Agent': 'MediaVaultHousehold/1.0' }
      });
      if (resp.ok) {
        const json = await resp.json();
        const post = json?.[0]?.data?.children?.[0]?.data;
        if (post) {
          const fallback = post.secure_media?.reddit_video?.fallback_url || post.media?.reddit_video?.fallback_url;
          const dest = post.url_overridden_by_dest || post.url;
          const directUrl = fallback || (dest && dest.includes('i.redd.it') ? dest : null);
          return res.json({
            kind: directUrl ? 'direct' : 'metadata',
            title: post.title,
            author: post.author ? `u/${post.author}` : null,
            thumbnailUrl: post.thumbnail?.startsWith('http') ? post.thumbnail : null,
            directUrl
          });
        }
      }
    }

    // Direct media HEAD inspection
    const head = await fetch(url, { method: 'HEAD', redirect: 'follow' });
    if (head.status === 401 || head.status === 403) {
      return res.status(403).json({ error: 'Private or restricted resource' });
    }
    if (head.status === 404 || head.status === 410) {
      return res.status(404).json({ error: 'Link expired or not found' });
    }

    const contentType = head.headers.get('content-type') || '';
    const contentLength = Number(head.headers.get('content-length') || 0) || null;
    return res.json({
      kind: 'head',
      finalUrl: head.url || url,
      contentType,
      contentLength
    });
  } catch (err) {
    return res.status(502).json({ error: err?.message || 'Network error inspecting URL' });
  }
});

// Local CORS-safe stream proxy for authorized direct media URLs
app.get('/api/proxy', async (req, res) => {
  const target = req.query.url;
  if (!target || typeof target !== 'string') {
    return res.status(400).send('Missing url query parameter');
  }
  try {
    const parsed = new URL(target);
    if (!['http:', 'https:'].includes(parsed.protocol)) {
      return res.status(400).send('Invalid protocol');
    }
    const upstream = await fetch(target, { redirect: 'follow' });
    if (!upstream.ok) {
      return res.status(upstream.status).send(`Upstream error ${upstream.status}`);
    }
    const ct = upstream.headers.get('content-type');
    const cl = upstream.headers.get('content-length');
    if (ct) res.setHeader('Content-Type', ct);
    if (cl) res.setHeader('Content-Length', cl);

    const reader = upstream.body?.getReader();
    if (!reader) return res.end();
    while (true) {
      const { done, value } = await reader.read();
      if (done) break;
      res.write(Buffer.from(value));
    }
    res.end();
  } catch (err) {
    res.status(502).send(err?.message || 'Proxy error');
  }
});

app.listen(PORT, '127.0.0.1', () => {
  console.log(`Media Vault local household adapter listening on http://127.0.0.1:${PORT}`);
});
