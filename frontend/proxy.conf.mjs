// Dev-server proxy: forwards API and OAuth paths to the backend named in frontend/.env.
// The Host header is kept (changeOrigin: false) so OAuth redirect URIs point back at this dev server.
import { readFileSync, existsSync } from 'node:fs';

const env = {};
if (existsSync('.env')) {
  for (const line of readFileSync('.env', 'utf8').split('\n')) {
    const m = line.match(/^\s*([A-Z0-9_]+)\s*=\s*(.*)\s*$/);
    if (m) env[m[1]] = m[2];
  }
}
const target = process.env.BACKEND_URL || env.BACKEND_URL || 'http://localhost:9030';

export default {
  '/api': { target, changeOrigin: false, secure: false },
  '/oauth2': { target, changeOrigin: false, secure: false },
  '/login/oauth2': { target, changeOrigin: false, secure: false },
};
