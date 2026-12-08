# Hosting TwinkleMap on Nginx

The `/web/` directory is a complete, zero-build static website ready for any nginx server.

## 1. Upload the files
Copy everything inside `/web/` (not the Android files outside it) to your friend's server, for example:
```bash
sudo mkdir -p /var/www/twinklemap
sudo cp -r web/* /var/www/twinklemap/
```

## 2. Configure nginx + HTTPS
See `nginx.conf.example` in this folder.
- **HTTPS is important:** Modern mobile browsers require `https://` for GPS (**Cruise & Drop Pins** / **My GPS**) and **Add to Home Screen** service workers.

## 3. Usage & Cost Notes
- **Zero AI Studio or server compute cost:** Static files served by nginx consume almost no RAM/CPU and zero AI Studio usage.
- **Standalone / Zero Cloud Quota Mode (Default):** Out of the box, all 49 curated cities/displays, search/filters, Route Planner, and Cruise & Drop Pins work immediately with zero Firebase quota usage (user-added spots and Cruise pins save in each visitor's browser).
- **Optional Shared Cloud Sync:** When you want website visitors to share public listings and Google Sign-In with the Android app:
  1. In Firebase Console for project `gen-lang-client-0898261763`, click **Add app -> Web** (`</>`).
  2. Copy the `firebaseConfig` object into `web/firebase-config.js`.
  3. Add your website domain under **Firebase Authentication -> Settings -> Authorized domains**.
