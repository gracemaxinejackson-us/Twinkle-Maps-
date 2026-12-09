# Hosting TwinkleMap Yourself (Nginx or Free Static Host)

The `/web/` directory is a complete, zero-build static website (HTML + CSS + ES modules). No Node build server or AI Studio runtime is required.

## Option A: Easiest Free Hosting (Recommended)
1. **GitHub Pages:** Put the contents of `/web/` into a GitHub repo (or point Pages to `/web`), enable **Settings -> Pages**, and you get free `https://` automatically.
2. **Netlify Drop / Cloudflare Pages:** Drag-and-drop the `/web/` folder onto Netlify Drop or connect your repo in Cloudflare Pages (`Publish directory: web`). Both include free `https://`.

## Option B: Friend's Nginx Server
1. Copy everything inside `/web/` (not the Android files outside it) to the server:
```bash
sudo mkdir -p /var/www/twinklemap
sudo cp -r web/* /var/www/twinklemap/
```
2. See `nginx.conf.example` in this folder.
- **HTTPS is important:** Modern mobile browsers require `https://` for GPS (**Cruise & Drop Pins** / **My GPS**) and **Add to Home Screen** service workers.

## Live Map Sync & Cloud Setup
- **Zero AI Studio usage cost:** Static files consume zero AI Studio quota.
- **Standalone Mode (Default):** Out of the box, all 70 curated displays, search/filters, Cheer Tiers & Stars, Route Planner, and Cruise & Drop Pins work immediately. Changes and Cheers sync in real time across open browser tabs on the same device.
- **Live Real-Time Sync Across Everyone's Devices (Optional):** To have new listings, Cruise Drive-By Cheers, and Cheers update automatically in real time for all visitors (and sync with the Android app):
  1. In Firebase Console for project `gen-lang-client-0898261763`, click **Add app -> Web** (`</>`).
  2. Paste the `firebaseConfig` object into `web/firebase-config.js`.
  3. Add your website domain (e.g., `yourname.github.io` or your custom domain) under **Firebase Authentication -> Settings -> Authorized domains**.
