import { DEFAULT_CENTER, STARTER_DISPLAYS } from "./displays.js";
import { FIREBASE_WEB_CONFIG, FIRESTORE_DATABASE_ID } from "./firebase-config.js";

const APP_PUBLIC_URL = "https://twinklemap.app";
// Admin email allowlist (add a second admin email on a new line here and in firestore.rules)
const ADMIN_EMAIL_ALLOWLIST = [
  "gracemaxinejackson@gmail.com",
];

const STORAGE_KEYS = {
  userDisplays: "twinkle_web_user_displays_v1",
  favorites: "twinkle_web_favorites_v1",
  blocked: "twinkle_web_blocked_v1",
  cheers: "twinkle_web_cheers_v1",
  carolersOverrides: "twinkle_web_carolers_v1",
  photos: "twinkle_web_photos_v1",
  nightMap: "twinkle_web_night_map_v1",
  satelliteMap: "twinkle_web_satellite_map_v1",
  localUserId: "twinkle_web_local_uid_v1",
  tipLinks: "twinkle_web_tip_links_v1",
  reports: "twinkle_web_reports_v1",
  activeDrive: "twinkle_web_active_drive_v1",
  savedDrives: "twinkle_web_saved_drives_v1",
  checkIns: "twinkle_web_checkins_v1",
  worthVotes: "twinkle_web_worth_votes_v1",
  worthLocalDeltas: "twinkle_web_worth_deltas_v1",
  visited: "twinkle_web_visited_v1",
};

const FILTER_OPTIONS = [
  { id: "ALL", label: "All" },
  { id: "WORTH_DRIVE", label: "⭐ Top Rated (3+)" },
  { id: "EVENTS", label: "🎄 Events & Shows" },
  { id: "DRIVE_BY_CHEERS", label: "Drive-By Cheers" },
  { id: "HOMES", label: "Homes" },
  { id: "BIG", label: "Big Displays" },
  { id: "TICKETED", label: "Ticketed" },
  { id: "SANTA", label: "Santa" },
  { id: "OPEN_TONIGHT", label: "Open Tonight" },
  { id: "MUSIC_SYNC", label: "Music Sync" },
];

const TAG_LABELS = {
  EXTRA_WELCOME_DRIVE_BY: "Extra welcome for drive-bys",
  PANTRY_STOCKED: "Pantry box stocked",
  LITTLE_FREE_LIBRARY: "Little free library",
  CAROLERS_WELCOME: "Carolers welcome",
  LOCAL_GOODS: "Local goods (cottage business)",
  HALLOWEEN_ON_CHRISTMAS: "Halloween on Christmas",
};

const APPROACH_LABELS = {
  VIEW_FROM_CAR: "View from the car",
  PARK_AND_WALK: "Park and walk the display",
  ACCEPTING_CAROLERS: "Accepting carolers (Groups with an adult, please.)",
};

// Grace's Mandarin Route Knowledge — named cruises ordered along each road corridor
const NAMED_CRUISES = [
  {
    id: "scott_mill",
    label: "Scott Mill Cruise",
    keywords: ["scott mill", "beauclerc", "rathbone"],
    radiusMiles: 1.4,
    waypoints: [
      [30.2185, -81.631],
      [30.195, -81.637],
      [30.172, -81.644],
      [30.1635, -81.627],
    ],
  },
  {
    id: "loretto",
    label: "Loretto Cruise",
    keywords: ["loretto", "gwynford"],
    radiusMiles: 0.95,
    waypoints: [
      [30.163, -81.659],
      [30.1635, -81.638],
      [30.1635, -81.627],
      [30.163, -81.595],
    ],
  },
  {
    id: "losco_shad",
    label: "Losco to Shad Cruise",
    keywords: ["losco", "shad", "arbor glade", "rue"],
    radiusMiles: 1.25,
    waypoints: [
      [30.168, -81.588],
      [30.156, -81.584],
      [30.1523, -81.5821],
      [30.1415, -81.5789],
    ],
  },
  {
    id: "mandarin_rd",
    label: "Mandarin Rd Cruise",
    keywords: ["mandarin rd", "rivergate", "mandarin community"],
    radiusMiles: 1.1,
    waypoints: [
      [30.169, -81.646],
      [30.1609, -81.6588],
      [30.1502, -81.6645],
      [30.144, -81.649],
    ],
  },
  {
    id: "county_dock",
    label: "County Dock Cruise",
    keywords: ["county dock", "mandarin community"],
    radiusMiles: 1.15,
    waypoints: [
      [30.166, -81.642],
      [30.165, -81.656],
      [30.164, -81.668],
    ],
  },
];

const NEAR_DISPLAY_RADIUS_METERS = 805; // 0.5 mile
const NEAR_TOAST_COOLDOWN_MS = 20000;
const EXACT_LOCATION_RADIUS_METERS = 75;

function getOrCreateLocalUid() {
  let uid = localStorage.getItem(STORAGE_KEYS.localUserId);
  if (!uid) {
    uid = "local_" + Math.random().toString(36).slice(2, 10);
    localStorage.setItem(STORAGE_KEYS.localUserId, uid);
  }
  return uid;
}

function readJson(key, fallback) {
  try {
    const raw = localStorage.getItem(key);
    return raw ? JSON.parse(raw) : fallback;
  } catch {
    return fallback;
  }
}

function writeJson(key, value) {
  try {
    localStorage.setItem(key, JSON.stringify(value));
  } catch {
    // Ignore storage quota limits
  }
}

function escapeHtml(str) {
  return String(str ?? "")
    .replaceAll("&", "&amp;")
    .replaceAll("<", "&lt;")
    .replaceAll(">", "&gt;")
    .replaceAll('"', "&quot;")
    .replaceAll("'", "&#39;");
}

function haversineMiles(lat1, lng1, lat2, lng2) {
  const toRad = (d) => (d * Math.PI) / 180;
  const R = 3958.8;
  const dLat = toRad(lat2 - lat1);
  const dLng = toRad(lng2 - lng1);
  const a =
    Math.sin(dLat / 2) ** 2 +
    Math.cos(toRad(lat1)) * Math.cos(toRad(lat2)) * Math.sin(dLng / 2) ** 2;
  return 2 * R * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
}

function distanceMeters(lat1, lng1, lat2, lng2) {
  return haversineMiles(lat1, lng1, lat2, lng2) * 1609.344;
}

function isWithinExactLocation(userLoc, targetLat, targetLng, maxMeters = EXACT_LOCATION_RADIUS_METERS) {
  if (!userLoc || typeof userLoc.lat !== "number" || typeof userLoc.lng !== "number") return false;
  return distanceMeters(userLoc.lat, userLoc.lng, targetLat, targetLng) <= maxMeters;
}

function isLocationPublic(display, viewerId) {
  return Boolean(display.showcaseSeed || display.showLocationPublicly || (viewerId && display.ownerId === viewerId));
}

function isHomeOwner(display, viewerId) {
  return !display.showcaseSeed && Boolean(viewerId) && display.ownerId === viewerId && display.listingCategory !== "DRIVE_BY_CHEER";
}

function canToggleCarolers(display, viewerId, userLoc) {
  return isHomeOwner(display, viewerId) || isWithinExactLocation(userLoc, display.latitude, display.longitude);
}

function categoryBadge(cat) {
  switch (cat) {
    case "DRIVE_BY_CHEER": return { text: "Drive-By Cheer", cls: "badge-sky" };
    case "BIG_DISPLAY": return { text: "Big Display", cls: "badge-gold" };
    case "TICKETED_ATTRACTION": return { text: "Ticketed", cls: "badge-muted" };
    case "SANTA_ACTIVITY": return { text: "Santa & Activity", cls: "badge-green" };
    default: return { text: "Home Display", cls: "badge-gold" };
  }
}

function safeDisplayWebsiteUrl(d) {
  const raw = String(d?.eventUrl || d?.bookingUrl || "").trim();
  return /^https?:\/\/.+/i.test(raw) ? raw : "";
}

function formatWebsiteDomain(url) {
  if (!url) return "";
  try {
    return new URL(url).hostname.replace(/^www\./i, "");
  } catch {
    return "";
  }
}

function isPaidTicketListing(d) {
  return d?.admissionType === "PAID" || d?.listingCategory === "TICKETED_ATTRACTION" || d?.isFree === false;
}

// Application state
const state = {
  cloudEnabled: false,
  user: null,
  localUserId: getOrCreateLocalUid(),
  cloudShowcaseDisplays: [],
  cloudDisplays: [],
  userLocalDisplays: readJson(STORAGE_KEYS.userDisplays, []),
  favorites: new Set(readJson(STORAGE_KEYS.favorites, [])),
  blockedIds: new Set(readJson(STORAGE_KEYS.blocked, [])),
  visitedIds: new Set(readJson(STORAGE_KEYS.visited, [])),
  cheeredMap: readJson(STORAGE_KEYS.cheers, {}),
  carolersOverrides: readJson(STORAGE_KEYS.carolersOverrides, {}),
  localPhotosByDisplay: readJson(STORAGE_KEYS.photos, {}),
  cloudPhotosByDisplay: {},
  cloudPhotoUnsubs: new Map(),
  searchQuery: "",
  activeFilter: "ALL",
  dayFilter: "ALL",
  selectedTags: new Set(),
  selectedStopIds: [],
  activeNamedCruiseId: null,
  multiSelectMode: false,
  autoOptimize: true,
  roundTrip: false,
  startAtCurrentLocation: false,
  dwellMinutes: 10,
  nightMap: localStorage.getItem(STORAGE_KEYS.nightMap) !== "false",
  satelliteMap: localStorage.getItem(STORAGE_KEYS.satelliteMap) === "true",
  currentLocation: null,
  followMyDot: false,
  userMapBrowsingUntil: 0,
  gpsWatchId: null,
  nearToastedIds: new Set(),
  lastNearToastAt: 0,
  cruiseTrailActive: Boolean(readJson(STORAGE_KEYS.activeDrive, {})?.active),
  cruiseTrail: Array.isArray(readJson(STORAGE_KEYS.activeDrive, {})?.trail)
    ? readJson(STORAGE_KEYS.activeDrive, {}).trail
    : [],
  driveStopIds: Array.isArray(readJson(STORAGE_KEYS.activeDrive, {})?.stopIds)
    ? readJson(STORAGE_KEYS.activeDrive, {}).stopIds
    : [],
  savedDrives: readJson(STORAGE_KEYS.savedDrives, []),
  easyDropActive: false,
  easyLatLng: null,
  easyAddress: "",
  easyNeighborhood: "",
  easySuggestedTitle: "",
  easyPhotoBase64: null,
  easyMedia: null,
  easyDisplaySize: "MEDIUM",
  editingDisplayId: null,
  formLatLng: null,
  pendingFormPhotoBase64: null,
  pendingFormMedia: null,
  activeDetailId: null,
  activeLightboxPhoto: null,
  activeLightboxBlobUrl: null,
  mediaPickerTarget: null,
  liveCamStream: null,
  liveCamRecorder: null,
  liveCamChunks: [],
  enteredApp: false,
  manualWelcomeView: false,
  firebaseApi: null,
  pendingCloudCheers: {},
  pendingCloudWorth: {},
  pendingCloudCheckIns: {},
  checkInsMap: readJson(STORAGE_KEYS.checkIns, {}),
  worthVotesMap: readJson(STORAGE_KEYS.worthVotes, {}),
  worthLocalDeltas: readJson(STORAGE_KEYS.worthLocalDeltas, {}),
  livePulseIds: new Set(),
  pendingReports: readJson(STORAGE_KEYS.reports, []),
  bugFixMode: "LOCATION",
  bugTargetDisplayId: null,
  bugSelectedReason: "Wrong pin spot",
  bugSuggestedLatLng: null,
  bugPickOnMapActive: false,
  mapMenuHidden: false,
  sidebarCollapsed: false,
  pendingSafetyCallback: null,
  easyStreetOnly: true,
  easyFullAddress: "",
  easyStreetAddress: "",
  justUploadedDisplayId: null,
  movePinContext: null,
  navActive: false,
  navStops: [],
  navStopIdx: 0,
  navSteps: [],
  navStepIdx: 0,
  navPolylineCoords: [],
  navVoiceEnabled: true,
  navLastSpokenStep: -1,
  navArrivedStopIdx: -1,
  navMinDistToTarget: Infinity,
  navLastRerouteAt: 0,
  navRerouting: false,
};

function photoDataUrlFromBase64(b64) {
  if (!b64) return "";
  return String(b64).startsWith("data:") ? b64 : `data:image/jpeg;base64,${b64}`;
}

function isVideoMedia(item) {
  if (!item) return false;
  if (item.mediaType === "video") return true;
  return String(item.imageBase64 || "").startsWith("data:video/");
}

function isAudioMedia(item) {
  if (!item) return false;
  if (item.mediaType === "audio") return true;
  return String(item.imageBase64 || "").startsWith("data:audio/");
}

function getThumbnailSrcForMedia(item, fallbackAsset = "./assets/house-classic.jpg") {
  if (!item) return fallbackAsset;
  if (item.posterBase64) return photoDataUrlFromBase64(item.posterBase64);
  const raw = String(item.imageBase64 || "");
  if (raw && !raw.startsWith("data:video/") && !raw.startsWith("data:audio/")) {
    return photoDataUrlFromBase64(raw);
  }
  return fallbackAsset;
}

function getFallbackAssetForDisplay(d) {
  if (d?.photoPreset === "MUSIC") return "./assets/house-music.jpg";
  if (d?.photoPreset === "WONDERLAND") return "./assets/house-wonderland.jpg";
  return "./assets/house-classic.jpg";
}

function getPhotosForDisplay(displayId) {
  const local = Array.isArray(state.localPhotosByDisplay[displayId]) ? state.localPhotosByDisplay[displayId] : [];
  const cloud = Array.isArray(state.cloudPhotosByDisplay[displayId]) ? state.cloudPhotosByDisplay[displayId] : [];
  const byId = new Map();
  [...cloud, ...local].forEach((p) => {
    if (p && p.id && (p.imageBase64 || p.posterBase64 || p.localMediaId)) byId.set(p.id, p);
  });
  return Array.from(byId.values()).sort((a, b) => (Number(b.createdAtMs) || 0) - (Number(a.createdAtMs) || 0));
}

function getPrimaryPhotoSrc(d) {
  if (!d) return "./assets/house-classic.jpg";
  const fallback = getFallbackAssetForDisplay(d);
  const uploaded = getPhotosForDisplay(d.id);
  if (uploaded.length) {
    const imgCandidate = uploaded.find((p) => !isVideoMedia(p) && !isAudioMedia(p)) || uploaded[0];
    return getThumbnailSrcForMedia(imgCandidate, d.photoUrl || fallback);
  }
  if (d.photoUrl && /^https?:\/\//i.test(d.photoUrl)) return d.photoUrl;
  return fallback;
}

// IndexedDB for full-quality videos & media blobs on device
function openMediaDb() {
  if (typeof indexedDB === "undefined") return Promise.reject(new Error("IndexedDB unavailable"));
  return new Promise((resolve, reject) => {
    const req = indexedDB.open("twinkle_media_db_v1", 1);
    req.onupgradeneeded = () => {
      const db = req.result;
      if (!db.objectStoreNames.contains("media")) {
        db.createObjectStore("media");
      }
    };
    req.onsuccess = () => resolve(req.result);
    req.onerror = () => reject(req.error || new Error("Could not open media DB"));
  });
}

async function saveMediaBlobToIdb(id, blob) {
  try {
    const db = await openMediaDb();
    await new Promise((resolve, reject) => {
      const tx = db.transaction("media", "readwrite");
      tx.objectStore("media").put(blob, id);
      tx.oncomplete = () => resolve();
      tx.onerror = () => reject(tx.error);
    });
  } catch {
    // Fallback gracefully
  }
}

async function getMediaBlobFromIdb(id) {
  if (!id) return null;
  try {
    const db = await openMediaDb();
    return await new Promise((resolve) => {
      const tx = db.transaction("media", "readonly");
      const req = tx.objectStore("media").get(id);
      req.onsuccess = () => resolve(req.result || null);
      req.onerror = () => resolve(null);
    });
  } catch {
    return null;
  }
}

async function deleteMediaBlobFromIdb(id) {
  if (!id) return;
  try {
    const db = await openMediaDb();
    await new Promise((resolve) => {
      const tx = db.transaction("media", "readwrite");
      tx.objectStore("media").delete(id);
      tx.oncomplete = () => resolve();
      tx.onerror = () => resolve();
    });
  } catch {
    // Ignore
  }
}

function readFileAsDataUrl(file) {
  return new Promise((resolve, reject) => {
    const reader = new FileReader();
    reader.onload = () => resolve(String(reader.result || ""));
    reader.onerror = () => reject(new Error("Could not read selected media."));
    reader.readAsDataURL(file);
  });
}

function createMediaCardPosterBase64(badgeText, subText) {
  const canvas = document.createElement("canvas");
  canvas.width = 640;
  canvas.height = 400;
  const ctx = canvas.getContext("2d");
  const grad = ctx.createLinearGradient(0, 0, 640, 400);
  grad.addColorStop(0, "#0b1e33");
  grad.addColorStop(1, "#163859");
  ctx.fillStyle = grad;
  ctx.fillRect(0, 0, 640, 400);
  ctx.fillStyle = "#facc15";
  ctx.font = "bold 42px sans-serif";
  ctx.textAlign = "center";
  ctx.fillText(badgeText, 320, 185);
  ctx.fillStyle = "#dbeafe";
  ctx.font = "22px sans-serif";
  ctx.fillText(String(subText || "TwinkleMap Media").slice(0, 36), 320, 235);
  const out = canvas.toDataURL("image/jpeg", 0.8);
  const commaIdx = out.indexOf(",");
  return commaIdx >= 0 ? out.slice(commaIdx + 1) : out;
}

async function extractVideoPosterBase64(file) {
  const blobUrl = URL.createObjectURL(file);
  try {
    const base64 = await new Promise((resolve) => {
      const video = document.createElement("video");
      let settled = false;
      const finish = (val) => {
        if (settled) return;
        settled = true;
        clearTimeout(timer);
        resolve(val);
      };
      const timer = setTimeout(() => finish(null), 3500);
      video.muted = true;
      video.playsInline = true;
      video.preload = "auto";
      video.onloadeddata = () => {
        try {
          if (Number.isFinite(video.duration) && video.duration > 0.4) {
            video.currentTime = Math.min(0.4, video.duration / 2);
            return;
          }
        } catch {
          // Capture immediately below
        }
        captureFrame();
      };
      const captureFrame = () => {
        try {
          const vw = video.videoWidth || 640;
          const vh = video.videoHeight || 360;
          const scale = Math.min(1, 720 / Math.max(vw, vh));
          const canvas = document.createElement("canvas");
          canvas.width = Math.max(1, Math.round(vw * scale));
          canvas.height = Math.max(1, Math.round(vh * scale));
          canvas.getContext("2d").drawImage(video, 0, 0, canvas.width, canvas.height);
          const out = canvas.toDataURL("image/jpeg", 0.78);
          const commaIdx = out.indexOf(",");
          finish(commaIdx >= 0 ? out.slice(commaIdx + 1) : out);
        } catch {
          finish(null);
        }
      };
      video.onseeked = captureFrame;
      video.onerror = () => finish(null);
      video.src = blobUrl;
    });
    return base64 || createMediaCardPosterBase64("▶ Holiday Lights Video", file.name || "Video Clip");
  } finally {
    URL.revokeObjectURL(blobUrl);
  }
}

async function compressImageFileToBase64(file) {
  const dataUrl = await readFileAsDataUrl(file);
  const img = await new Promise((resolve, reject) => {
    const el = new Image();
    el.onload = () => resolve(el);
    el.onerror = () => reject(new Error("Unsupported image format."));
    el.src = dataUrl;
  });
  const maxDim = 960;
  let w = img.naturalWidth || img.width || 800;
  let h = img.naturalHeight || img.height || 600;
  if (w > maxDim || h > maxDim) {
    if (w >= h) {
      h = Math.max(1, Math.round((h * maxDim) / w));
      w = maxDim;
    } else {
      w = Math.max(1, Math.round((w * maxDim) / h));
      h = maxDim;
    }
  }
  const canvas = document.createElement("canvas");
  canvas.width = w;
  canvas.height = h;
  const ctx = canvas.getContext("2d");
  ctx.drawImage(img, 0, 0, w, h);

  let rawBase64 = "";
  for (const quality of [0.82, 0.68, 0.52, 0.38]) {
    const out = canvas.toDataURL("image/jpeg", quality);
    const commaIdx = out.indexOf(",");
    rawBase64 = commaIdx >= 0 ? out.slice(commaIdx + 1) : out;
    if (rawBase64.length <= 280000) break;
  }
  if (!rawBase64 || rawBase64.length < 64 || rawBase64.length > 345000) {
    throw new Error("Photo is too large to store cleanly. Please try a smaller photo.");
  }
  return rawBase64;
}

async function processMediaFile(file) {
  if (!file) throw new Error("No media file selected.");
  const type = String(file.type || "").toLowerCase();
  const name = String(file.name || "Media");
  const isVideo = type.startsWith("video/") || /\.(mp4|mov|webm|m4v|3gp|avi|mkv)$/i.test(name);
  const isAudio = type.startsWith("audio/") || /\.(mp3|m4a|wav|ogg|aac)$/i.test(name);

  if (isVideo) {
    const posterBase64 = await extractVideoPosterBase64(file);
    const localMediaId = "med_" + Date.now().toString(36) + "_" + Math.random().toString(36).slice(2, 7);
    await saveMediaBlobToIdb(localMediaId, file);
    let inlineVideoDataUrl = null;
    if (file.size <= 240000) {
      try {
        const durl = await readFileAsDataUrl(file);
        if (durl.length <= 345000) inlineVideoDataUrl = durl;
      } catch {
        // Keep poster fallback for cloud sync
      }
    }
    return {
      mediaType: "video",
      fileName: name,
      localMediaId,
      posterBase64,
      imageBase64: inlineVideoDataUrl || posterBase64,
      previewUrl: URL.createObjectURL(file),
    };
  }

  if (isAudio) {
    const posterBase64 = createMediaCardPosterBase64("🎵 Holiday Audio", name);
    const localMediaId = "med_" + Date.now().toString(36) + "_" + Math.random().toString(36).slice(2, 7);
    await saveMediaBlobToIdb(localMediaId, file);
    let inlineAudioDataUrl = null;
    if (file.size <= 240000) {
      try {
        const durl = await readFileAsDataUrl(file);
        if (durl.length <= 345000) inlineAudioDataUrl = durl;
      } catch {
        // Keep poster fallback
      }
    }
    return {
      mediaType: "audio",
      fileName: name,
      localMediaId,
      posterBase64,
      imageBase64: inlineAudioDataUrl || posterBase64,
      previewUrl: URL.createObjectURL(file),
    };
  }

  // Animated GIF or standard image
  if (type === "image/gif" && file.size <= 240000) {
    const durl = await readFileAsDataUrl(file);
    if (durl.length <= 345000) {
      return {
        mediaType: "image",
        fileName: name,
        posterBase64: durl,
        imageBase64: durl,
        previewUrl: durl,
      };
    }
  }

  try {
    const rawBase64 = await compressImageFileToBase64(file);
    const dataUrl = photoDataUrlFromBase64(rawBase64);
    return {
      mediaType: "image",
      fileName: name,
      posterBase64: rawBase64,
      imageBase64: rawBase64,
      previewUrl: dataUrl,
    };
  } catch (err) {
    if (type.startsWith("image/") || isVideo || isAudio) throw err;
    throw new Error("Unsupported file type. Please choose an image or video file.");
  }
}

function enterApp() {
  state.enteredApp = true;
  state.manualWelcomeView = false;
  document.getElementById("entryPage")?.classList.add("hidden");
  document.getElementById("app")?.classList.remove("hidden");
  if (map) {
    setTimeout(() => map.invalidateSize(), 60);
  }
  startLiveBlueDotWatch();
}

function showEntryPage() {
  state.enteredApp = false;
  document.getElementById("app")?.classList.add("hidden");
  document.getElementById("entryPage")?.classList.remove("hidden");
}

const CHEER_THRESHOLDS = {
  WARM: 5,
  RADIANT: 15,
  STAR: 30,
  AREA_WARM: 25,
  AREA_STAR: 60,
};

const HOST_OPT_IN_ONLY_TAGS = new Set([
  "PANTRY_STOCKED",
  "CAROLERS_WELCOME",
  "LITTLE_FREE_LIBRARY",
]);

function isHostOptInOnlyTag(tag) {
  const upper = String(tag || "").trim().toUpperCase();
  return HOST_OPT_IN_ONLY_TAGS.has(upper) || upper.startsWith("EXTRA_WELCOME");
}

function isHostClaimedWithOptIn(display) {
  return Boolean(display && display.hostClaimed === true && display.hostOptIn === true);
}

function isCuratedDisplayRecord(display) {
  if (!display) return false;
  return Boolean(
    display.showcaseSeed ||
      display.ownerId === "community_showcase" ||
      String(display.id || "").startsWith("showcase_")
  );
}

function sanitizeCuratedDisplayTags(display) {
  if (!display || typeof display !== "object") return display;
  if (!isCuratedDisplayRecord(display) || isHostClaimedWithOptIn(display)) return display;
  const rawTags = Array.isArray(display.communityTags) ? display.communityTags : [];
  const filteredTags = rawTags.filter((t) => !isHostOptInOnlyTag(t));
  const rawApproaches = Array.isArray(display.approachOptions) ? display.approachOptions : [];
  const filteredApproaches = rawApproaches.filter((a) => a !== "ACCEPTING_CAROLERS");
  const changed =
    filteredTags.length !== rawTags.length ||
    filteredApproaches.length !== rawApproaches.length ||
    display.carolersOverride === true;
  if (!changed) return display;
  const next = {
    ...display,
    communityTags: filteredTags,
    approachOptions: filteredApproaches,
  };
  if (next.carolersOverride === true) delete next.carolersOverride;
  return next;
}

const liveChannel = typeof BroadcastChannel !== "undefined" ? new BroadcastChannel("twinklemap_live_v1") : null;

function effectiveCarolersOverride(d) {
  if (!d) return null;
  if (typeof d.carolersOverride === "boolean") return d.carolersOverride;
  if (typeof state.carolersOverrides[d.id] === "boolean") return state.carolersOverrides[d.id];
  return null;
}

function effectiveApproachOptions(d) {
  const raw = Array.isArray(d.approachOptions) ? d.approachOptions : [];
  const base =
    isCuratedDisplayRecord(d) && !isHostClaimedWithOptIn(d)
      ? raw.filter((a) => a !== "ACCEPTING_CAROLERS")
      : [...raw];
  const ov = effectiveCarolersOverride(d);
  if (ov === true && !base.includes("ACCEPTING_CAROLERS")) base.push("ACCEPTING_CAROLERS");
  if (ov === false) return base.filter((x) => x !== "ACCEPTING_CAROLERS");
  return base;
}

function effectiveCommunityTags(d) {
  const raw = Array.isArray(d.communityTags) ? d.communityTags : [];
  const base =
    isCuratedDisplayRecord(d) && !isHostClaimedWithOptIn(d)
      ? raw.filter((t) => !isHostOptInOnlyTag(t))
      : [...raw];
  const ov = effectiveCarolersOverride(d);
  if (ov === false) return base.filter((x) => x !== "CAROLERS_WELCOME");
  return base;
}

function acceptsCarolers(d) {
  const ov = effectiveCarolersOverride(d);
  if (ov !== null) return ov;
  if (isCuratedDisplayRecord(d) && !isHostClaimedWithOptIn(d)) return false;
  return effectiveApproachOptions(d).includes("ACCEPTING_CAROLERS") || effectiveCommunityTags(d).includes("CAROLERS_WELCOME");
}

function isPublicWalkThroughForCarolers(d) {
  if (!d) return false;
  if (d.listingCategory === "DRIVE_BY_CHEER" || d.listingCategory === "TICKETED_ATTRACTION") return false;
  if (d.admissionType === "PAID" || d.isFree === false) return false;
  const allowsWalkThrough = Boolean(d.walkThrough) || effectiveApproachOptions(d).includes("PARK_AND_WALK");
  return allowsWalkThrough && (d.listingCategory === "BIG_DISPLAY" || d.listingCategory === "NEIGHBORHOOD_HOME");
}

function showsCarolersBadge(d, uid = viewerUid()) {
  if (!isLocationPublic(d, uid)) return false;
  if (d.listingCategory === "DRIVE_BY_CHEER") return false;
  if (effectiveCarolersOverride(d) === false) return false;
  return acceptsCarolers(d);
}

function showsPinBell(d, uid = viewerUid()) {
  if (!isLocationPublic(d, uid)) return false;
  if (d.listingCategory === "DRIVE_BY_CHEER") return false;
  const ov = effectiveCarolersOverride(d);
  if (ov !== null) return ov;
  return effectiveApproachOptions(d).includes("ACCEPTING_CAROLERS");
}

function effectiveCheers(d) {
  if (!d) return 0;
  const isCloudDoc = !d.showcaseSeed && !String(d.id || "").startsWith("local_") && state.cloudEnabled;
  if (isCloudDoc) {
    return (Number(d.cheerCount) || 0) + (Number(state.pendingCloudCheers[d.id]) || 0);
  }
  const raw = state.cheeredMap[d.id];
  const extra = raw === true ? 1 : (Number(raw) || 0);
  return (Number(d.cheerCount) || 0) + extra;
}

function getCheerTier(cheers) {
  if (cheers >= CHEER_THRESHOLDS.STAR) {
    return { id: "STAR", label: "★ Twinkle Star", color: "#facc15", badgeCls: "badge-star", isStar: true };
  }
  if (cheers >= CHEER_THRESHOLDS.RADIANT) {
    return { id: "RADIANT", label: "Crowd Favorite", color: "#f59e0b", badgeCls: "badge-radiant", isStar: false };
  }
  if (cheers >= CHEER_THRESHOLDS.WARM) {
    return { id: "WARM", label: "Warm Glow", color: "#f97316", badgeCls: "badge-warm", isStar: false };
  }
  return { id: "BASE", label: "New Spark", color: "#22c55e", badgeCls: "badge-muted", isStar: false };
}

function cheerProgressLabel(cheers) {
  const tier = getCheerTier(cheers);
  if (tier.isStar) return `★ Twinkle Star (${cheers} cheers)`;
  if (tier.id === "RADIANT") return `Crowd Favorite • ${CHEER_THRESHOLDS.STAR - cheers} to ★ Star`;
  if (tier.id === "WARM") return `Warm Glow • ${CHEER_THRESHOLDS.RADIANT - cheers} to Favorite`;
  return `${CHEER_THRESHOLDS.WARM - cheers} more cheers to Warm Glow`;
}

function computeAreaCheerZones(list, radiusMiles = 3.8) {
  const active = list.filter((d) => d.activeTonight !== false);
  if (active.length < 2) return [];
  const remaining = active.slice().sort((a, b) => effectiveCheers(b) - effectiveCheers(a));
  const zones = [];
  while (remaining.length) {
    const seed = remaining.shift();
    const members = [seed];
    for (let i = remaining.length - 1; i >= 0; i--) {
      if (haversineMiles(seed.latitude, seed.longitude, remaining[i].latitude, remaining[i].longitude) <= radiusMiles) {
        members.push(remaining.splice(i, 1)[0]);
      }
    }
    if (members.length >= 2) {
      const totalCheers = members.reduce((sum, m) => sum + effectiveCheers(m), 0);
      if (totalCheers >= CHEER_THRESHOLDS.AREA_WARM) {
        const lat = members.reduce((s, m) => s + m.latitude, 0) / members.length;
        const lng = members.reduce((s, m) => s + m.longitude, 0) / members.length;
        const maxDist = Math.max(...members.map((m) => haversineMiles(lat, lng, m.latitude, m.longitude)), 0.5);
        const radiusMeters = Math.min(5200, Math.max(900, (maxDist + 0.45) * 1609.34));
        const primaryLabel = (seed.neighborhood || "Holiday Area").split("/")[0].trim() || "Holiday Area";
        zones.push({
          name: `${primaryLabel} Area`,
          lat,
          lng,
          displayCount: members.length,
          totalCheers,
          isStarArea: totalCheers >= CHEER_THRESHOLDS.AREA_STAR,
          radiusMeters,
        });
      }
    }
  }
  return zones.sort((a, b) => b.totalCheers - a.totalCheers);
}

let map = null;
let baseTileLayer = null;
let refTileLayer = null;
let markersLayer = null;
let routeLayer = null;
let navRouteLayer = null;
let cruiseLayer = null;
let easyDraftMarker = null;
let movePinDraftMarker = null;
let bugFixDraftMarker = null;
let userLocMarker = null;
let toastTimer = null;
let livePulseTimer = null;
let unsubscribePublicStream = null;
let unsubscribeShowcaseStream = null;

function isAdminUser(email = state.user?.email) {
  const norm = String(email || "").trim().toLowerCase();
  return Boolean(norm && ADMIN_EMAIL_ALLOWLIST.includes(norm));
}

function pulseDisplays(ids) {
  if (!ids || !ids.length) return;
  ids.forEach((id) => state.livePulseIds.add(id));
  clearTimeout(livePulseTimer);
  livePulseTimer = setTimeout(() => {
    state.livePulseIds.clear();
    renderMapOverlays();
  }, 4500);
}

function broadcastLocalSync(reason) {
  if (!liveChannel) return;
  try {
    liveChannel.postMessage({ reason, at: Date.now() });
  } catch {
    // Ignore channel errors
  }
}

function viewerUid() {
  return state.user?.uid || state.localUserId;
}

function todayYmd(dateObj = new Date()) {
  const y = dateObj.getFullYear();
  const m = String(dateObj.getMonth() + 1).padStart(2, "0");
  const d = String(dateObj.getDate()).padStart(2, "0");
  return `${y}-${m}-${d}`;
}

function defaultSeasonDates() {
  const now = new Date();
  const y = now.getMonth() <= 1 ? now.getFullYear() - 1 : now.getFullYear();
  return { startDate: `${y}-11-22`, endDate: `${y + 1}-01-05` };
}

function formatEventDateLabel(ymd) {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(String(ymd || ""))) return "";
  const [y, m, d] = ymd.split("-").map(Number);
  const dt = new Date(y, m - 1, d);
  return dt.toLocaleDateString(undefined, { month: "short", day: "numeric" });
}

function formatRelativeTime(msAgo) {
  const mins = Math.max(0, Math.floor(msAgo / 60000));
  if (mins < 1) return "just now";
  if (mins === 1) return "1 min ago";
  if (mins < 60) return `${mins} mins ago`;
  const hrs = Math.floor(mins / 60);
  return hrs === 1 ? "1 hr ago" : `${hrs} hrs ago`;
}

function effectiveListingType(d) {
  if (!d) return "residential";
  if (d.listingType === "event" || d.listingType === "residential") return d.listingType;
  if (["BIG_DISPLAY", "TICKETED_ATTRACTION", "SANTA_ACTIVITY"].includes(d.listingCategory)) {
    return "event";
  }
  return "residential";
}

function isEventExpired(d, today = todayYmd()) {
  if (effectiveListingType(d) !== "event") return false;
  const endDate = String(d?.endDate || "").trim();
  if (!/^\d{4}-\d{2}-\d{2}$/.test(endDate)) return false;
  return endDate < today;
}

function effectiveWorthCount(d) {
  if (!d) return 0;
  const base = Number(d.worthTheDriveCount) || 0;
  const isCloudDoc = !d.showcaseSeed && !String(d.id || "").startsWith("local_") && state.cloudEnabled;
  if (isCloudDoc) {
    return Math.max(0, base + (Number(state.pendingCloudWorth[d.id]) || 0));
  }
  return Math.max(0, base + (Number(state.worthLocalDeltas[d.id]) || 0));
}

function hasUserWorthVoted(id) {
  return Boolean(state.worthVotesMap[id]);
}

function hasUserCheckInToday(id, status) {
  try {
    return localStorage.getItem(`voted_${status}_${id}_${todayYmd()}`) === "1";
  } catch {
    return false;
  }
}

function getLiveCheckInStatus(d, nowMs = Date.now()) {
  if (!d) {
    return { status: "unverified", badgeCls: "badge-unverified", text: "Status unverified tonight", shortText: "Unverified", atMs: 0 };
  }
  const now = new Date(nowMs);
  const today6am = new Date(now.getFullYear(), now.getMonth(), now.getDate(), 6, 0, 0, 0).getTime();
  const last6amMs = nowMs >= today6am ? today6am : today6am - 86400000;
  const maxAgeMs = 6 * 60 * 60 * 1000; // Auto-expires after 6 hours or daily 6:00 AM reset

  const localEntry = state.checkInsMap[d.id] || {};
  const pendingEntry = state.pendingCloudCheckIns[d.id] || {};
  const litMs = Math.max(
    Number(d.lastLitAtMs) || 0,
    Number(pendingEntry.lastLitAtMs) || 0,
    Number(localEntry.lastLitAtMs) || 0
  );
  const unlitMs = Math.max(
    Number(d.lastUnlitAtMs) || 0,
    Number(pendingEntry.lastUnlitAtMs) || 0,
    Number(localEntry.lastUnlitAtMs) || 0
  );

  const litValid = litMs > 0 && litMs >= last6amMs && (nowMs - litMs) <= maxAgeMs;
  const unlitValid = unlitMs > 0 && unlitMs >= last6amMs && (nowMs - unlitMs) <= maxAgeMs;

  if (litValid && (!unlitValid || litMs >= unlitMs)) {
    const rel = formatRelativeTime(nowMs - litMs);
    return {
      status: "lit",
      badgeCls: "badge-lit-verified",
      text: `Verified lit ${rel}`,
      shortText: `Lit ${rel}`,
      atMs: litMs,
    };
  }
  if (unlitValid && (!litValid || unlitMs > litMs)) {
    const rel = formatRelativeTime(nowMs - unlitMs);
    return {
      status: "unlit",
      badgeCls: "badge-unlit-alert",
      text: `Reported lights off ${rel}`,
      shortText: "Lights off",
      atMs: unlitMs,
    };
  }
  return {
    status: "unverified",
    badgeCls: "badge-unverified",
    text: "Status unverified tonight",
    shortText: "Unverified",
    atMs: 0,
  };
}

function displaySizeBadge(size) {
  if (size === "GRISWOLD") return { text: "⚡ Griswold-Level", cls: "badge-gold" };
  if (size === "SMALL") return { text: "💡 Small Display", cls: "badge-muted" };
  if (size === "MEDIUM") return { text: "✨ Medium Display", cls: "badge-sky" };
  return null;
}

function allDisplays() {
  const today = todayYmd();
  const byId = new Map();
  // 1. Bundled STARTER_DISPLAYS as offline / first-load fallback
  STARTER_DISPLAYS.forEach((d) => byId.set(d.id, sanitizeCuratedDisplayTags(d)));
  // 2. Local unsynced user/host pins (preserved untouched)
  state.userLocalDisplays.forEach((d) => byId.set(d.id, d));
  // 3. Firestore showcase_displays (curated, live-editable; wins over bundled STARTER_DISPLAYS)
  state.cloudShowcaseDisplays.forEach((d) => byId.set(d.id, sanitizeCuratedDisplayTags(d)));
  // 4. Firestore user/host displays (wins over local pins; never strips real user pins)
  state.cloudDisplays.forEach((d) => byId.set(d.id, isCuratedDisplayRecord(d) ? sanitizeCuratedDisplayTags(d) : d));
  return Array.from(byId.values()).filter((d) => {
    if (state.blockedIds.has(d.id)) return false;
    if (d.visibility === "PRIVATE" && d.ownerId !== viewerUid()) return false;
    if (isEventExpired(d, today)) return false;
    return true;
  });
}

const SEARCH_SUFFIX_MAP = {
  road: "rd",
  street: "st",
  avenue: "ave",
  drive: "dr",
  lane: "ln",
  boulevard: "blvd",
  court: "ct",
  circle: "cir",
  place: "pl",
  parkway: "pkwy",
  highway: "hwy",
  terrace: "ter",
  trail: "trl",
  way: "wy",
  north: "n",
  south: "s",
  east: "e",
  west: "w",
};

function normalizeSearchText(str) {
  return String(str || "")
    .toLowerCase()
    .replace(/[^a-z0-9\s]/g, " ")
    .split(/\s+/)
    .filter(Boolean)
    .map((w) => SEARCH_SUFFIX_MAP[w] || w)
    .join(" ");
}

function displayMatchesQuery(d, rawQ, normQ, uid) {
  if (!rawQ) return true;
  const addrPart = isLocationPublic(d, uid) ? d.addressLabel : "";
  const rawHay = `${d.title} ${d.neighborhood} ${addrPart} ${d.description} ${d.hostNote || ""}`.toLowerCase();
  if (rawHay.includes(rawQ)) return true;
  if (!normQ) return false;
  return normalizeSearchText(rawHay).includes(normQ);
}

function filteredDisplays() {
  const q = state.searchQuery.trim().toLowerCase();
  const normQ = normalizeSearchText(q);
  const uid = viewerUid();
  const nowHour = new Date().getHours();
  return allDisplays().filter((d) => {
    if (q && !displayMatchesQuery(d, q, normQ, uid)) return false;
    switch (state.activeFilter) {
      case "WORTH_DRIVE":
        if (effectiveWorthCount(d) < 3) return false;
        break;
      case "EVENTS":
        if (effectiveListingType(d) !== "event") return false;
        break;
      case "DRIVE_BY_CHEERS":
        if (d.listingCategory !== "DRIVE_BY_CHEER") return false;
        break;
      case "HOMES":
        if (d.listingCategory !== "NEIGHBORHOOD_HOME") return false;
        break;
      case "BIG":
        if (d.listingCategory !== "BIG_DISPLAY") return false;
        break;
      case "TICKETED":
        if (d.admissionType !== "PAID" && d.listingCategory !== "TICKETED_ATTRACTION") return false;
        break;
      case "SANTA":
        if (d.listingCategory !== "SANTA_ACTIVITY") return false;
        break;
      case "OPEN_TONIGHT": {
        if (!d.activeTonight) return false;
        const start = Number(d.startHour24 ?? 17);
        const end = Number(d.endHour24 ?? 22);
        const openNow = end >= start ? (nowHour >= start && nowHour < end) : (nowHour >= start || nowHour < end);
        if (!openNow && nowHour >= 16) return false;
        break;
      }
      case "MUSIC_SYNC":
        if (d.styleTag !== "MUSIC_SYNC") return false;
        break;
    }
    if (state.dayFilter === "EVE" && !d.openChristmasEve) return false;
    if (state.dayFilter === "DAY" && !d.openChristmasDay) return false;
    if (state.selectedTags.size > 0) {
      const tags = new Set(effectiveCommunityTags(d));
      for (const reqTag of state.selectedTags) {
        if (!tags.has(reqTag)) return false;
      }
    }
    return true;
  });
}

function showToast(msg) {
  const el = document.getElementById("toast");
  if (!el) return;
  el.textContent = msg;
  el.classList.remove("hidden");
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => el.classList.add("hidden"), 3600);
}

// Geometric point-to-polyline helper for Named Cruises in road order
function projectPointToPolyline(lat, lng, waypoints) {
  const cosLat = Math.cos((30.16 * Math.PI) / 180);
  const scaleX = 69.0 * cosLat;
  const scaleY = 69.0;
  let bestDist = Infinity;
  let bestProgress = 0;
  const totalSegs = Math.max(1, waypoints.length - 1);

  for (let i = 0; i < totalSegs; i++) {
    const [ay, ax] = waypoints[i];
    const [by, bx] = waypoints[i + 1] || waypoints[i];
    const dx = (bx - ax) * scaleX;
    const dy = (by - ay) * scaleY;
    const lenSq = dx * dx + dy * dy;
    let t = 0;
    if (lenSq > 0) {
      const px = (lng - ax) * scaleX;
      const py = (lat - ay) * scaleY;
      t = Math.max(0, Math.min(1, (px * dx + py * dy) / lenSq));
    }
    const cx = ax + ((bx - ax) * t);
    const cy = ay + ((by - ay) * t);
    const dist = haversineMiles(lat, lng, cy, cx);
    if (dist < bestDist) {
      bestDist = dist;
      bestProgress = (i + t) / totalSegs;
    }
  }
  return { distMiles: bestDist, progress: bestProgress };
}

function getDisplaysForNamedCruise(cruise, displays = allDisplays()) {
  const hits = [];
  displays.forEach((d) => {
    const hay = `${d.title} ${d.addressLabel} ${d.neighborhood}`.toLowerCase();
    const proj = projectPointToPolyline(d.latitude, d.longitude, cruise.waypoints);
    if (proj.distMiles > 8.0) return;
    const keywordMatch = cruise.keywords.some((kw) => hay.includes(kw));
    if (keywordMatch || proj.distMiles <= cruise.radiusMiles) {
      hits.push({ display: d, progress: proj.progress });
    }
  });
  hits.sort((a, b) => a.progress - b.progress);
  return hits.map((h) => h.display);
}

// Route Optimization (nearest-neighbor + closed-loop 2-opt when Loop Back to Start is active)
function totalTourMiles(ordered, origin, roundTrip) {
  if (!ordered.length) return 0;
  let miles = 0;
  if (origin) {
    miles += haversineMiles(origin.lat, origin.lng, ordered[0].latitude, ordered[0].longitude);
  }
  for (let i = 0; i < ordered.length - 1; i++) {
    miles += haversineMiles(ordered[i].latitude, ordered[i].longitude, ordered[i + 1].latitude, ordered[i + 1].longitude);
  }
  if (roundTrip) {
    const startPt = origin || { lat: ordered[0].latitude, lng: ordered[0].longitude };
    const last = ordered[ordered.length - 1];
    miles += haversineMiles(last.latitude, last.longitude, startPt.lat, startPt.lng);
  }
  return miles;
}

function computeRoute() {
  const byId = new Map(allDisplays().map((d) => [d.id, d]));
  const selected = state.selectedStopIds.map((id) => byId.get(id)).filter(Boolean);
  if (!selected.length) return null;

  let ordered = [...selected];
  const origin = state.startAtCurrentLocation && state.currentLocation ? state.currentLocation : null;

  if (state.autoOptimize && ordered.length >= 2) {
    const remaining = [...ordered];
    ordered = [];
    let currLat = origin ? origin.lat : remaining[0].latitude;
    let currLng = origin ? origin.lng : remaining[0].longitude;
    if (!origin) {
      ordered.push(remaining.shift());
      currLat = ordered[0].latitude;
      currLng = ordered[0].longitude;
    }
    while (remaining.length) {
      let bestIdx = 0;
      let bestScore = Infinity;
      const startAnchor = origin || ordered[0];
      for (let i = 0; i < remaining.length; i++) {
        let dist = haversineMiles(currLat, currLng, remaining[i].latitude, remaining[i].longitude);
        if (state.roundTrip && remaining.length === 1) {
          dist += haversineMiles(remaining[i].latitude, remaining[i].longitude, startAnchor.lat ?? startAnchor.latitude, startAnchor.lng ?? startAnchor.longitude);
        }
        if (dist < bestScore) {
          bestScore = dist;
          bestIdx = i;
        }
      }
      const next = remaining.splice(bestIdx, 1)[0];
      ordered.push(next);
      currLat = next.latitude;
      currLng = next.longitude;
    }

    // 2-opt pass accounting for the return leg when Loop Back to Start is active
    if (ordered.length >= 3) {
      const fixedStart = origin ? 0 : 1;
      let improved = true;
      let passes = 0;
      while (improved && passes < 40) {
        improved = false;
        passes++;
        let bestMiles = totalTourMiles(ordered, origin, state.roundTrip);
        for (let i = fixedStart; i < ordered.length - 1; i++) {
          for (let j = i + 1; j < ordered.length; j++) {
            const candidate = ordered.slice();
            let l = i;
            let r = j;
            while (l < r) {
              const tmp = candidate[l];
              candidate[l] = candidate[r];
              candidate[r] = tmp;
              l++;
              r--;
            }
            const m = totalTourMiles(candidate, origin, state.roundTrip);
            if (m + 0.01 < bestMiles) {
              ordered = candidate;
              bestMiles = m;
              improved = true;
            }
          }
        }
      }
    }
  }

  const totalMiles = totalTourMiles(ordered, origin, state.roundTrip);
  let returnLegMiles = 0;
  let finishLabel = null;
  if (state.roundTrip && ordered.length >= 1) {
    const startPt = origin || { lat: ordered[0].latitude, lng: ordered[0].longitude };
    const last = ordered[ordered.length - 1];
    returnLegMiles = Number(haversineMiles(last.latitude, last.longitude, startPt.lat, startPt.lng).toFixed(1));
    finishLabel = origin ? "Your starting GPS spot" : ordered[0].title;
  }

  const driveMinutes = Math.max(2, Math.round((totalMiles / 24) * 60));
  const totalMinutes = driveMinutes + ordered.length * state.dwellMinutes;

  return {
    ordered,
    totalMiles: Number(totalMiles.toFixed(1)),
    returnLegMiles,
    finishLabel,
    driveMinutes,
    totalMinutes,
    origin,
  };
}

// Live Blue Dot + Near-Display Alert
let programmaticMapMoveDepth = 0;

function runProgrammaticMapMove(fn) {
  if (!map) return;
  programmaticMapMoveDepth++;
  try {
    fn();
  } finally {
    setTimeout(() => {
      programmaticMapMoveDepth = Math.max(0, programmaticMapMoveDepth - 1);
    }, 450);
  }
}

function pauseFollowMyDot() {
  state.userMapBrowsingUntil = Date.now() + 1200;
  if (state.followMyDot) {
    state.followMyDot = false;
    updateMyDotButton();
  }
  try {
    map?.stop?.();
  } catch {
    // Ignore stop errors
  }
}

function updateMyDotButton() {
  const btn = document.getElementById("locateMeBtn");
  if (!btn) return;
  btn.classList.toggle("active-dot", state.followMyDot);
  btn.textContent = state.followMyDot
    ? "📍 Following"
    : state.navActive
      ? "📍 Recenter"
      : "📍 My dot";
}

function updateUserDotMarker() {
  if (!map || !state.currentLocation) return;
  const pos = [state.currentLocation.lat, state.currentLocation.lng];
  if (!userLocMarker) {
    userLocMarker = L.circleMarker(pos, {
      radius: 8,
      color: "#ffffff",
      weight: 2.5,
      fillColor: "#0ea5e9",
      fillOpacity: 1,
    }).addTo(map);
    userLocMarker.bindTooltip("You are here", {
      permanent: true,
      direction: "top",
      offset: [0, -10],
      className: "you-are-here-pill",
    });
  } else {
    userLocMarker.setLatLng(pos);
  }
}

function checkNearDisplayAlert(pt) {
  if (!state.enteredApp || !pt) return;
  const now = Date.now();
  if (now - state.lastNearToastAt < NEAR_TOAST_COOLDOWN_MS) return;

  let nearest = null;
  let nearestMeters = Infinity;
  allDisplays().forEach((d) => {
    if (d.activeTonight === false) return;
    if (state.nearToastedIds.has(d.id)) return;
    const dist = distanceMeters(pt.lat, pt.lng, d.latitude, d.longitude);
    if (dist <= NEAR_DISPLAY_RADIUS_METERS && dist < nearestMeters) {
      nearest = d;
      nearestMeters = dist;
    }
  });

  if (nearest) {
    state.nearToastedIds.add(nearest.id);
    state.lastNearToastAt = now;
    showToast(`✨ You're near ${nearest.title}!`);
  }
}

function computeTrailMiles(pts) {
  if (!Array.isArray(pts) || pts.length < 2) return 0;
  let total = 0;
  for (let i = 1; i < pts.length; i++) {
    total += haversineMiles(pts[i - 1].lat, pts[i - 1].lng, pts[i].lat, pts[i].lng);
  }
  return Number(total.toFixed(1));
}

function persistActiveDrive() {
  writeJson(STORAGE_KEYS.activeDrive, {
    active: Boolean(state.cruiseTrailActive),
    trail: state.cruiseTrail.slice(-500),
    stopIds: state.driveStopIds.slice(0, 40),
  });
}

function handleGpsUpdate(lat, lng, centerIfFollowing = true) {
  const pt = { lat, lng };
  state.currentLocation = pt;
  if (state.cruiseTrailActive) {
    const last = state.cruiseTrail[state.cruiseTrail.length - 1];
    if (!last || haversineMiles(last.lat, last.lng, pt.lat, pt.lng) >= 0.008) {
      state.cruiseTrail = [...state.cruiseTrail, pt].slice(-500);
      persistActiveDrive();
      renderFloatingBars();
      renderMapOverlays();
    }
  }
  updateUserDotMarker();
  if (
    centerIfFollowing &&
    state.followMyDot &&
    map &&
    Date.now() > (state.userMapBrowsingUntil || 0)
  ) {
    runProgrammaticMapMove(() => {
      map.panTo([pt.lat, pt.lng], { animate: true, duration: 0.4 });
    });
  }
  if (state.navActive) {
    updateNavProgress(pt);
  }
  checkNearDisplayAlert(pt);
}

function startLiveBlueDotWatch() {
  if (!navigator.geolocation || state.gpsWatchId !== null) return;
  state.gpsWatchId = navigator.geolocation.watchPosition(
    (pos) => handleGpsUpdate(pos.coords.latitude, pos.coords.longitude, true),
    () => {},
    { enableHighAccuracy: true, maximumAge: 3000, timeout: 12000 }
  );
}

// Map Initialization & Satellite / Night / Light Layers
function initMap() {
  if (!window.L) {
    showToast("Map library could not load offline.");
    return;
  }
  map = L.map("map", { zoomControl: true }).setView([DEFAULT_CENTER.lat, DEFAULT_CENTER.lng], 10);
  markersLayer = L.layerGroup().addTo(map);
  routeLayer = L.layerGroup().addTo(map);
  navRouteLayer = L.layerGroup().addTo(map);
  cruiseLayer = L.layerGroup().addTo(map);

  const mapEl = map.getContainer();
  if (mapEl) {
    const onUserMapTouch = () => pauseFollowMyDot();
    mapEl.addEventListener("pointerdown", onUserMapTouch, { capture: true, passive: true });
    mapEl.addEventListener("touchstart", onUserMapTouch, { capture: true, passive: true });
    mapEl.addEventListener("wheel", onUserMapTouch, { capture: true, passive: true });
  }

  map.on("dragstart", () => {
    pauseFollowMyDot();
    if (!state.easyDropActive && !state.bugPickOnMapActive && !state.movePinContext && !state.navActive && !state.mapMenuHidden) {
      setMapMenuHidden(true);
    }
  });
  map.on("zoomstart", () => {
    if (programmaticMapMoveDepth === 0) {
      pauseFollowMyDot();
    }
  });
  map.on("click", (e) => {
    if (state.movePinContext && e?.latlng) {
      placeMovePinDraftMarker(e.latlng.lat, e.latlng.lng);
      return;
    }
    if (state.easyDropActive && e?.latlng && easyDraftMarker) {
      state.easyLatLng = { lat: e.latlng.lat, lng: e.latlng.lng };
      easyDraftMarker.setLatLng([e.latlng.lat, e.latlng.lng]);
      refreshEasyPinGeocode(e.latlng.lat, e.latlng.lng);
      return;
    }
    if (!state.bugPickOnMapActive || !e?.latlng) return;
    placeBugFixDraftMarker(e.latlng.lat, e.latlng.lng);
  });
  applyMapTiles();
}

function applyMapTiles() {
  if (!map) return;
  if (baseTileLayer) map.removeLayer(baseTileLayer);
  if (refTileLayer) map.removeLayer(refTileLayer);

  if (state.satelliteMap) {
    baseTileLayer = L.tileLayer(
      "https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/{z}/{y}/{x}",
      { maxZoom: 19, attribution: "Imagery &copy; Esri" }
    ).addTo(map);
    refTileLayer = L.tileLayer(
      "https://services.arcgisonline.com/ArcGIS/rest/services/Reference/World_Transportation/MapServer/tile/{z}/{y}/{x}",
      { maxZoom: 19, opacity: 0.85 }
    ).addTo(map);
  } else {
    const baseUrl = state.nightMap
      ? "https://services.arcgisonline.com/ArcGIS/rest/services/Canvas/World_Dark_Gray_Base/MapServer/tile/{z}/{y}/{x}"
      : "https://services.arcgisonline.com/ArcGIS/rest/services/Canvas/World_Light_Gray_Base/MapServer/tile/{z}/{y}/{x}";
    const refUrl = state.nightMap
      ? "https://services.arcgisonline.com/ArcGIS/rest/services/Canvas/World_Dark_Gray_Reference/MapServer/tile/{z}/{y}/{x}"
      : "https://services.arcgisonline.com/ArcGIS/rest/services/Canvas/World_Light_Gray_Reference/MapServer/tile/{z}/{y}/{x}";
    baseTileLayer = L.tileLayer(baseUrl, { maxZoom: 19, attribution: "Tiles &copy; Esri" }).addTo(map);
    refTileLayer = L.tileLayer(refUrl, { maxZoom: 19, opacity: 0.9 }).addTo(map);
  }

  document.getElementById("mapStyleLabel").textContent = state.nightMap ? "Light Map" : "Night Map";
  document.getElementById("satelliteBtn")?.classList.toggle("active-sat", state.satelliteMap);
  document.getElementById("mapSatBtn")?.classList.toggle("active-sat", state.satelliteMap);
  document.getElementById("easySatToggleBtn")?.classList.toggle("active-sat", state.satelliteMap);
  document.getElementById("bugPickSatBtn")?.classList.toggle("active-sat", state.satelliteMap);
  document.getElementById("movePinSatBtn")?.classList.toggle("active-sat", state.satelliteMap);
  const satLabel = state.satelliteMap ? "🛰️ Street" : "🛰️ Satellite";
  const topSatEl = document.getElementById("satelliteBtnLabel");
  if (topSatEl) topSatEl.textContent = satLabel;
  const mapSatEl = document.getElementById("mapSatBtn");
  if (mapSatEl) mapSatEl.textContent = satLabel;
  const easySatEl = document.getElementById("easySatToggleBtn");
  if (easySatEl) easySatEl.textContent = satLabel;
  const bugPickSatEl = document.getElementById("bugPickSatBtn");
  if (bugPickSatEl) bugPickSatEl.textContent = satLabel;
  const movePinSatEl = document.getElementById("movePinSatBtn");
  if (movePinSatEl) movePinSatEl.textContent = satLabel;
}

function toggleSatelliteMode() {
  state.satelliteMap = !state.satelliteMap;
  localStorage.setItem(STORAGE_KEYS.satelliteMap, String(state.satelliteMap));
  applyMapTiles();
}

function renderMapOverlays() {
  if (!map || !markersLayer) return;
  markersLayer.clearLayers();
  routeLayer.clearLayers();
  cruiseLayer.clearLayers();

  const route = computeRoute();
  const stopIdxMap = new Map();
  if (route) {
    route.ordered.forEach((d, idx) => stopIdxMap.set(d.id, idx + 1));
    const latLngs = [];
    if (route.origin) latLngs.push([route.origin.lat, route.origin.lng]);
    route.ordered.forEach((d) => latLngs.push([d.latitude, d.longitude]));
    if (state.roundTrip && latLngs.length >= 2) latLngs.push(latLngs[0]);
    if (latLngs.length >= 2) {
      L.polyline(latLngs, { color: "#0e291f", weight: 8, opacity: 0.9 }).addTo(routeLayer);
      L.polyline(latLngs, { color: "#f6c453", weight: 4.5, opacity: 0.95 }).addTo(routeLayer);
    }
  }

  const uid = viewerUid();
  const visibleList = filteredDisplays();
  const areaZones = computeAreaCheerZones(visibleList);

  areaZones.forEach((zone) => {
    L.circle([zone.lat, zone.lng], {
      radius: zone.radiusMeters,
      color: zone.isStarArea ? "#facc15" : "#f97316",
      weight: zone.isStarArea ? 2.5 : 1.5,
      opacity: zone.isStarArea ? 0.75 : 0.45,
      fillColor: zone.isStarArea ? "#facc15" : "#f97316",
      fillOpacity: zone.isStarArea ? 0.14 : 0.08,
      interactive: false,
    }).addTo(markersLayer);

    if (zone.isStarArea) {
      const areaIcon = L.divIcon({
        className: "",
        html: `<div class="twinkle-area-star" title="${escapeHtml(zone.name)}">
          <svg width="34" height="34" viewBox="0 0 24 24" aria-hidden="true">
            <polygon points="12,2 15.1,8.3 22,9.3 17,14.1 18.2,21 12,17.7 5.8,21 7,14.1 2,9.3 8.9,8.3" fill="#facc15" stroke="#92400e" stroke-width="1.6"/>
          </svg>
          <span class="area-star-pill">&#9733; ${escapeHtml(zone.name)} (${zone.totalCheers})</span>
        </div>`,
        iconSize: [120, 48],
        iconAnchor: [60, 20],
      });
      const areaMarker = L.marker([zone.lat, zone.lng], { icon: areaIcon, zIndexOffset: 250 }).addTo(markersLayer);
      areaMarker.on("click", () => {
        pauseFollowMyDot();
        runProgrammaticMapMove(() => {
          map?.setView([zone.lat, zone.lng], Math.max(map.getZoom(), 12), { animate: true });
        });
        showToast(`★ Star Neighborhood: ${zone.name} (${zone.totalCheers} cheers across ${zone.displayCount} spots!)`);
      });
    }
  });

  visibleList.forEach((d) => {
    const stopNum = stopIdxMap.get(d.id);
    const carolerBell = showsPinBell(d, uid);
    const cheers = effectiveCheers(d);
    const tier = getCheerTier(cheers);
    const worthCount = effectiveWorthCount(d);
    const isStarSpot = worthCount >= 5 || tier.isStar;
    const isEvent = effectiveListingType(d) === "event";
    const isFreeEvent = d.isFree !== undefined ? Boolean(d.isFree) : d.admissionType !== "PAID";
    const litInfo = getLiveCheckInStatus(d);
    const isReportedUnlit = litInfo.status === "unlit";
    const isLitDot = litInfo.status === "lit" ? `<span class="twinkle-pin-lit-dot" title="${escapeHtml(litInfo.text)}"></span>` : "";
    const isVisitedPin = state.visitedIds.has(d.id);
    const visitedBadge = isVisitedPin ? `<span class="twinkle-pin-visited-check" title="Already visited">&#10003;</span>` : "";
    const unlitCls = isReportedUnlit ? "twinkle-pin-unlit" : "";
    const isPulsing = state.livePulseIds.has(d.id);

    let bg = "#dc2626";
    if (d.activeTonight === false || isReportedUnlit) bg = "#6b7280";
    else if (stopNum) bg = "#f6c453";
    else if (isEvent) bg = isFreeEvent ? "#0f766e" : "#7c3aed";
    else if (isStarSpot) bg = "#facc15";
    else if (tier.id === "RADIANT") bg = "#f59e0b";
    else if (tier.id === "WARM") bg = "#f97316";
    else if (d.listingCategory === "DRIVE_BY_CHEER") bg = "#0284c7";

    let icon;
    if (isEvent && !stopNum) {
      const evSz = isStarSpot ? 30 : 27;
      const evSymbol = isFreeEvent ? "&#127876;" : "&#127903;";
      icon = L.divIcon({
        className: "",
        html: `<div class="twinkle-event-pin ${isStarSpot ? "twinkle-event-star" : ""} ${unlitCls} ${isPulsing ? "live-pulse" : ""}" style="background:${bg};width:${evSz}px;height:${evSz}px;">${evSymbol}${isLitDot}${visitedBadge}</div>`,
        iconSize: [evSz, evSz],
        iconAnchor: [evSz / 2, evSz / 2],
      });
    } else if (d.activeTonight !== false && !isReportedUnlit && isStarSpot) {
      const starSz = stopNum ? 36 : 32;
      const innerText = stopNum ? String(stopNum) : carolerBell ? "&#128276;" : "";
      icon = L.divIcon({
        className: "",
        html: `<div class="twinkle-star-pin ${isPulsing ? "live-pulse" : ""}" style="width:${starSz}px;height:${starSz}px;">
          <svg width="${starSz}" height="${starSz}" viewBox="0 0 24 24" aria-hidden="true">
            <polygon points="12,1.8 15.2,8.3 22.4,9.3 17.2,14.4 18.4,21.5 12,18.1 5.6,21.5 6.8,14.4 1.6,9.3 8.8,8.3" fill="${stopNum ? "#f6c453" : "#facc15"}" stroke="#ffffff" stroke-width="1.6"/>
          </svg>
          ${innerText ? `<span class="twinkle-star-label">${innerText}</span>` : ""}
          ${isLitDot}
          ${visitedBadge}
        </div>`,
        iconSize: [starSz, starSz],
        iconAnchor: [starSz / 2, starSz / 2],
      });
    } else {
      const label = stopNum ? String(stopNum) : carolerBell ? "&#128276;" : (d.listingCategory === "DRIVE_BY_CHEER" ? "C" : "&#10022;");
      const sz = stopNum ? 30 : 24;
      const textCol = stopNum ? "#1e1400" : "#ffffff";
      icon = L.divIcon({
        className: "",
        html: `<div class="twinkle-pin ${unlitCls} ${isPulsing ? "live-pulse" : ""}" style="background:${bg};color:${textCol};width:${sz}px;height:${sz}px;position:relative;">${label}${isLitDot}${visitedBadge}</div>`,
        iconSize: [sz, sz],
        iconAnchor: [sz / 2, sz / 2],
      });
    }

    const marker = L.marker([d.latitude, d.longitude], { icon, zIndexOffset: isStarSpot ? 180 : isEvent ? 100 : 0 }).addTo(markersLayer);
    marker.on("click", () => {
      if (state.multiSelectMode) {
        toggleStopInRoute(d.id);
      } else {
        openDetailModal(d.id);
      }
    });
  });

  if (state.cruiseTrail.length >= 2) {
    const trailPts = state.cruiseTrail.map((p) => [p.lat, p.lng]);
    L.polyline(trailPts, { color: "#0c4a6e", weight: 7, opacity: 0.9 }).addTo(cruiseLayer);
    L.polyline(trailPts, { color: "#38bdf8", weight: 3.5, opacity: 0.95 }).addTo(cruiseLayer);
  }

  updateUserDotMarker();
}

// 3-Tap Easy Pin Drop Flow
function setEasyMediaPreview(mediaObj) {
  state.easyMedia = mediaObj || null;
  state.easyPhotoBase64 = mediaObj?.imageBase64 || null;
  const wrap = document.getElementById("easyPhotoPreviewWrap");
  const img = document.getElementById("easyPhotoPreview");
  const vid = document.getElementById("easyVideoPreview");
  const lbl = document.getElementById("easyMediaFileLabel");
  if (!mediaObj) {
    if (img) img.src = "";
    if (vid) {
      vid.pause?.();
      vid.removeAttribute("src");
    }
    img?.classList.remove("hidden");
    vid?.classList.add("hidden");
    lbl?.classList.add("hidden");
    wrap?.classList.add("hidden");
    return;
  }
  wrap?.classList.remove("hidden");
  if (mediaObj.mediaType === "video") {
    img?.classList.add("hidden");
    lbl?.classList.add("hidden");
    if (vid) {
      vid.src = mediaObj.previewUrl || photoDataUrlFromBase64(mediaObj.imageBase64);
      vid.classList.remove("hidden");
    }
  } else if (mediaObj.mediaType === "audio") {
    img?.classList.remove("hidden");
    vid?.classList.add("hidden");
    if (img) img.src = photoDataUrlFromBase64(mediaObj.posterBase64);
    if (lbl) {
      lbl.textContent = `🎵 ${mediaObj.fileName || "Audio"}`;
      lbl.classList.remove("hidden");
    }
  } else {
    vid?.classList.add("hidden");
    lbl?.classList.add("hidden");
    if (img) {
      img.src = mediaObj.previewUrl || photoDataUrlFromBase64(mediaObj.imageBase64);
      img.classList.remove("hidden");
    }
  }
}

function clearEasyPinPhoto() {
  setEasyMediaPreview(null);
}

function removeEasyDraftMarker() {
  if (easyDraftMarker && map) {
    map.removeLayer(easyDraftMarker);
  }
  easyDraftMarker = null;
}

async function reverseGeocodeOsm(lat, lng) {
  try {
    const res = await fetch(
      `https://nominatim.openstreetmap.org/reverse?format=jsonv2&lat=${encodeURIComponent(lat)}&lon=${encodeURIComponent(lng)}`
    );
    if (!res.ok) return null;
    const data = await res.json();
    const addr = data.address || {};
    const road = addr.road || addr.pedestrian || addr.residential || addr.hamlet || "";
    const streetLine = [addr.house_number, road].filter(Boolean).join(" ") || data.display_name?.split(",")[0] || "";
    const neighborhood = addr.suburb || addr.neighbourhood || addr.city || addr.town || "Neighborhood";
    const cityState = [addr.city || addr.town || addr.village, addr.state].filter(Boolean).join(", ");
    const formatted = [streetLine, cityState].filter(Boolean).join(", ") || data.display_name || "";
    const streetOnlyRaw = road
      ? [`Near ${road}`, cityState].filter(Boolean).join(", ")
      : [neighborhood, cityState].filter(Boolean).join(", ") || "Public Street Spot";
    return {
      road,
      streetLine,
      neighborhood,
      formatted: formatted.slice(0, 160),
      streetOnly: streetOnlyRaw.slice(0, 160),
    };
  } catch {
    return null;
  }
}

async function geocodeOsm(query) {
  try {
    const res = await fetch(
      `https://nominatim.openstreetmap.org/search?format=jsonv2&limit=1&q=${encodeURIComponent(query)}`
    );
    if (!res.ok) return null;
    const arr = await res.json();
    if (!arr.length) return null;
    return { lat: parseFloat(arr[0].lat), lng: parseFloat(arr[0].lon), label: arr[0].display_name };
  } catch {
    return null;
  }
}

function updateEasyDisplayedAddress() {
  const statusEl = document.getElementById("easyPinAddrStatus");
  const full = state.easyFullAddress || (state.easyLatLng ? `${state.easyLatLng.lat.toFixed(5)}, ${state.easyLatLng.lng.toFixed(5)}` : "");
  const street = state.easyStreetAddress || full;
  state.easyAddress = state.easyStreetOnly ? street : full;
  if (statusEl && state.easyLatLng) {
    statusEl.textContent = state.easyStreetOnly
      ? `📍 ${state.easyAddress} (GPS exact • house # hidden)`
      : `📍 ${state.easyAddress}`;
  }
}

async function refreshEasyPinGeocode(lat, lng) {
  const statusEl = document.getElementById("easyPinAddrStatus");
  const nameInput = document.getElementById("easyPinNameInput");
  if (statusEl) statusEl.textContent = `Pinned at ${lat.toFixed(5)}, ${lng.toFixed(5)} • Looking up street...`;
  const rev = await reverseGeocodeOsm(lat, lng);
  if (!state.easyDropActive) return;
  if (rev) {
    state.easyFullAddress = rev.formatted || `${lat.toFixed(5)}, ${lng.toFixed(5)}`;
    state.easyStreetAddress = rev.streetOnly || (rev.road ? `Near ${rev.road}` : state.easyFullAddress);
    state.easyNeighborhood = rev.neighborhood || "Neighborhood";
    const streetShort = (rev.road || rev.streetLine || "Nearby Street").trim();
    const suggested = `Lights on ${streetShort}`.slice(0, 80);
    const prevSuggested = state.easySuggestedTitle;
    state.easySuggestedTitle = suggested;
    updateEasyDisplayedAddress();
    if (nameInput && (!nameInput.value.trim() || nameInput.value.trim() === prevSuggested)) {
      nameInput.value = suggested;
    }
  } else {
    state.easyFullAddress = `${lat.toFixed(5)}, ${lng.toFixed(5)}`;
    state.easyStreetAddress = `Public Street (${lat.toFixed(4)}, ${lng.toFixed(4)})`;
    state.easyNeighborhood = "Neighborhood";
    state.easySuggestedTitle = "Lights on Nearby Street";
    updateEasyDisplayedAddress();
  }
}

function hasDriveBySafetyAck() {
  try {
    return sessionStorage.getItem("twinkle_safety_ack") === "1" || localStorage.getItem(`twinkle_safety_ack_${todayYmd()}`) === "1";
  } catch {
    return false;
  }
}

function requireDriveBySafetyCheck(onProceed) {
  if (hasDriveBySafetyAck()) {
    onProceed();
    return;
  }
  state.pendingSafetyCallback = onProceed;
  document.getElementById("driveBySafetyModal")?.classList.remove("hidden");
}

async function startEasyPinDrop() {
  switchTab("explore");
  // Obtain live GPS first (or immediate cached fix)
  let pt = state.currentLocation;
  if (!pt && navigator.geolocation) {
    showToast("Finding your GPS spot...");
    pt = await new Promise((resolve) => {
      navigator.geolocation.getCurrentPosition(
        (pos) => resolve({ lat: pos.coords.latitude, lng: pos.coords.longitude }),
        () => resolve(null),
        { enableHighAccuracy: true, timeout: 7000 }
      );
    });
  }
  if (!pt && map) {
    const center = map.getCenter();
    pt = { lat: center.lat, lng: center.lng };
    showToast("GPS unavailable — pin dropped at map center. Drag it onto the house!");
  } else if (pt) {
    handleGpsUpdate(pt.lat, pt.lng, false);
  }
  if (!pt) pt = { lat: DEFAULT_CENTER.lat, lng: DEFAULT_CENTER.lng };

  state.easyDropActive = true;
  state.easyLatLng = { lat: pt.lat, lng: pt.lng };
  state.easySuggestedTitle = "";
  state.easyDisplaySize = "MEDIUM";
  state.easyStreetOnly = true;
  state.easyFullAddress = "";
  state.easyStreetAddress = "";
  const streetCb = document.getElementById("easyStreetOnlyCb");
  if (streetCb) streetCb.checked = true;
  document.querySelectorAll("[data-easy-size]").forEach((btn) => {
    btn.classList.toggle("active", btn.dataset.easySize === "MEDIUM");
  });
  clearEasyPinPhoto();
  const nameInput = document.getElementById("easyPinNameInput");
  if (nameInput) nameInput.value = "";

  removeEasyDraftMarker();
  if (map) {
    const icon = L.divIcon({
      className: "",
      html: `<div class="twinkle-draft-pin" title="Drag me onto the house">&#128205;</div>`,
      iconSize: [38, 38],
      iconAnchor: [19, 19],
    });
    easyDraftMarker = L.marker([pt.lat, pt.lng], { icon, draggable: true, zIndexOffset: 900 }).addTo(map);
    easyDraftMarker.on("dragend", () => {
      const pos = easyDraftMarker.getLatLng();
      state.easyLatLng = { lat: pos.lat, lng: pos.lng };
      refreshEasyPinGeocode(pos.lat, pos.lng);
    });
    // Offset map center slightly below center so the pin sits cleanly above the bottom sheet
    map.setView([pt.lat, pt.lng], 18, { animate: true });
    setTimeout(() => map.panBy([0, 95], { animate: true }), 180);
  }

  const driveBanner = document.getElementById("easyDriveBanner");
  if (driveBanner) {
    driveBanner.textContent = `🚗 House #${state.driveStopIds.length + 1} in live drive`;
    driveBanner.classList.toggle("hidden", !state.cruiseTrailActive);
  }
  document.getElementById("easyDropPinBtn")?.classList.add("hidden");
  document.getElementById("easyPinSheet")?.classList.remove("hidden");
  refreshEasyPinGeocode(pt.lat, pt.lng);
}

function closeEasyPinDrop() {
  state.easyDropActive = false;
  state.easyLatLng = null;
  clearEasyPinPhoto();
  removeEasyDraftMarker();
  document.getElementById("easyPinSheet")?.classList.add("hidden");
  if (!state.movePinContext && !state.bugPickOnMapActive) {
    document.getElementById("easyDropPinBtn")?.classList.remove("hidden");
  }
}

async function saveEasyPinHouse() {
  if (!state.easyLatLng) return;
  const typedTitle = document.getElementById("easyPinNameInput")?.value.trim() || "";
  const rawTitle = typedTitle || state.easySuggestedTitle || "Holiday Light Display";
  const title = (rawTitle.length >= 3 ? rawTitle : "Holiday Light Display").slice(0, 80);
  const rawAddr = (state.easyAddress || `${state.easyLatLng.lat.toFixed(5)}, ${state.easyLatLng.lng.toFixed(5)}`).trim();
  const addressLabel = (rawAddr.length >= 3 ? rawAddr : `${state.easyLatLng.lat.toFixed(5)}, ${state.easyLatLng.lng.toFixed(5)}`).slice(0, 160);
  const neighborhood = (state.easyNeighborhood || "Neighborhood").trim();
  const safeNeighborhood = (neighborhood.length >= 2 ? neighborhood : "Neighborhood").slice(0, 60);
  const size = state.easyDisplaySize || "MEDIUM";
  const litNowMs = Date.now();

  const model = {
    ownerId: viewerUid(),
    visibility: "PUBLIC",
    listingCategory: "DRIVE_BY_CHEER",
    listingType: "residential",
    displaySize: size,
    worthTheDriveCount: 0,
    lastLitAtMs: litNowMs,
    title,
    addressLabel,
    neighborhood: safeNeighborhood,
    latitude: state.easyLatLng.lat,
    longitude: state.easyLatLng.lng,
    viewingHours: "5:30 PM – 10:00 PM",
    startHour24: 17,
    endHour24: 22,
    styleTag: size === "GRISWOLD" ? "WONDERLAND" : "CLASSIC_WARM",
    description: size === "GRISWOLD"
      ? "Griswold-level drive-by holiday light spectacle spotted on TwinkleMap."
      : "Drive-by holiday light display spotted on TwinkleMap.",
    approachOptions: ["VIEW_FROM_CAR"],
    openChristmasEve: false,
    openChristmasDay: false,
    communityTags: [],
    showLocationPublicly: true,
    carolersOverride: false, // Always OFF unless homeowner turns it on
    admissionType: "FREE",
    isFree: true,
    activeTonight: true,
    kidFriendly: true,
    walkThrough: false,
    photoPreset: "CLASSIC",
    cheerCount: 0,
  };

  const mediaPayload = state.easyMedia || state.easyPhotoBase64;
  const savedLat = model.latitude;
  const savedLng = model.longitude;
  const savedId = await saveDisplayModel(model);
  if (savedId) {
    state.checkInsMap[savedId] = { ...(state.checkInsMap[savedId] || {}), lastLitAtMs: litNowMs };
    writeJson(STORAGE_KEYS.checkIns, state.checkInsMap);
  }
  if (mediaPayload && savedId) {
    await uploadPhotoForDisplay(savedId, mediaPayload, title);
  }
  closeEasyPinDrop();

  if (state.cruiseTrailActive && savedId) {
    if (!state.driveStopIds.includes(savedId)) {
      state.driveStopIds = [...state.driveStopIds, savedId];
    }
    if (!state.selectedStopIds.includes(savedId) && state.selectedStopIds.length < 15) {
      state.selectedStopIds = [...state.selectedStopIds, savedId];
    }
    persistActiveDrive();
    renderAll();
    map?.panTo([savedLat, savedLng], { animate: true });
    showToast(`Saved #${state.driveStopIds.length}: "${title}" (Lit tonight)! Tap 📍 Drop a pin for the next house.`);
    return;
  }

  renderAll();
  map?.setView([savedLat, savedLng], 16, { animate: true });
  openDetailModal(savedId);

  if (!state.user) {
    if (state.cloudEnabled) {
      showToast("Saved & marked lit on your device! Sign in with Google to share live.");
    } else {
      showToast("Saved & marked lit on your device! Cloud sync shares pins live once connected.");
    }
  }
}

// Rendering UI Panels
function renderChips() {
  const filterContainer = document.getElementById("filterChips");
  filterContainer.innerHTML = FILTER_OPTIONS.map(
    (f) =>
      `<button class="chip ${state.activeFilter === f.id ? "active" : ""}" data-filter="${f.id}">${escapeHtml(f.label)}</button>`
  ).join("");
  filterContainer.querySelectorAll("[data-filter]").forEach((btn) => {
    btn.addEventListener("click", () => {
      state.activeFilter = btn.dataset.filter;
      renderAll();
    });
  });

  const dayTagEl = document.getElementById("dayAndTagChips");
  const dayBtns = [
    { id: "EVE", label: "&#127769; Christmas Eve" },
    { id: "DAY", label: "&#127876; Christmas Day" },
  ]
    .map(
      (d) =>
        `<button class="chip ${state.dayFilter === d.id ? "active" : ""}" data-day="${d.id}">${d.label}</button>`
    )
    .join("");
  const tagBtns = Object.entries(TAG_LABELS)
    .map(
      ([k, label]) =>
        `<button class="chip ${state.selectedTags.has(k) ? "active" : ""}" data-tag="${k}">${escapeHtml(label)}</button>`
    )
    .join("");
  dayTagEl.innerHTML = dayBtns + tagBtns;

  dayTagEl.querySelectorAll("[data-day]").forEach((btn) => {
    btn.addEventListener("click", () => {
      state.dayFilter = state.dayFilter === btn.dataset.day ? "ALL" : btn.dataset.day;
      renderAll();
    });
  });
  dayTagEl.querySelectorAll("[data-tag]").forEach((btn) => {
    btn.addEventListener("click", () => {
      const t = btn.dataset.tag;
      if (state.selectedTags.has(t)) state.selectedTags.delete(t);
      else state.selectedTags.add(t);
      renderAll();
    });
  });

  const topRatedChip = document.getElementById("topRatedChip");
  const isWorthFilter = state.activeFilter === "WORTH_DRIVE";
  if (topRatedChip) {
    topRatedChip.classList.toggle("active-worth", isWorthFilter);
  }
  const mapWorthBtn = document.getElementById("mapWorthFilterBtn");
  if (mapWorthBtn) {
    mapWorthBtn.classList.toggle("active-worth", isWorthFilter);
  }

  const cruiseChip = document.getElementById("cruiseChip");
  cruiseChip.classList.toggle("on", state.cruiseTrailActive);
  cruiseChip.textContent = state.cruiseTrailActive
    ? `🔴 Saving Drive (${state.driveStopIds.length})`
    : "🚗 Save My Drive";

  const multiChip = document.getElementById("multiSelectChip");
  multiChip.classList.toggle("active", state.multiSelectMode);
  multiChip.textContent = state.multiSelectMode
    ? `Picking Stops (${state.selectedStopIds.length})`
    : "Select Route Stops";

  const activeFilterCount =
    (state.activeFilter !== "ALL" ? 1 : 0) +
    (state.dayFilter !== "ALL" ? 1 : 0) +
    state.selectedTags.size;
  const filterLabelEl = document.getElementById("filterToggleLabel");
  if (filterLabelEl) {
    filterLabelEl.textContent = activeFilterCount > 0 ? `Filters (${activeFilterCount})` : "Filters";
  }
  const menuDriveBtn = document.getElementById("menuSaveDriveBtn");
  if (menuDriveBtn) {
    menuDriveBtn.textContent = state.cruiseTrailActive
      ? `🔴 Saving Drive (${state.driveStopIds.length}) — Pause`
      : "🚗 Start Save My Drive";
  }
}

function renderDisplaysList() {
  const list = filteredDisplays();
  const uid = viewerUid();
  document.getElementById("resultsCountLabel").textContent = `${list.length} display${list.length === 1 ? "" : "s"}`;
  document.getElementById("mobileListCount").textContent = String(list.length);

  const container = document.getElementById("displayCardsList");
  if (!list.length) {
    container.innerHTML = `<div class="card"><p class="muted">No displays match these filters. Try clearing your search or tags.</p></div>`;
    return;
  }

  container.innerHTML = list
    .map((d) => {
      const cat = categoryBadge(d.listingCategory);
      const isPublic = isLocationPublic(d, uid);
      const inRoute = state.selectedStopIds.includes(d.id);
      const isFav = state.favorites.has(d.id);
      const eveDay = `${d.openChristmasEve ? "&#127769;" : ""}${d.openChristmasDay ? "&#127876;" : ""}`;
      const cheers = effectiveCheers(d);
      const tier = getCheerTier(cheers);
      const worthCount = effectiveWorthCount(d);
      const worthVoted = hasUserWorthVoted(d.id);
      const litInfo = getLiveCheckInStatus(d);
      const isEvent = effectiveListingType(d) === "event";
      const sizeInfo = d.displaySize === "GRISWOLD" ? displaySizeBadge(d.displaySize) : null;
      const cardPhoto = getPrimaryPhotoSrc(d);
      const fallbackPhoto = getFallbackAssetForDisplay(d);
      const siteUrl = safeDisplayWebsiteUrl(d);
      const siteDomain = formatWebsiteDomain(siteUrl);
      const isPaidSite = isPaidTicketListing(d);

      return `
        <article class="display-card" data-id="${escapeHtml(d.id)}">
          <img class="card-photo" loading="lazy" src="${escapeHtml(cardPhoto)}" data-fallback="${escapeHtml(fallbackPhoto)}" alt="${escapeHtml(d.title)}" />
          <div class="card-header">
            <div>
              <div class="badges-row">
                <span class="badge ${cat.cls}">${escapeHtml(cat.text)}</span>
                ${state.visitedIds.has(d.id) ? `<span class="badge badge-green">&#10003; Visited</span>` : ""}
                ${isEvent ? `<span class="badge badge-green">&#128197; Event</span>` : ""}
                ${litInfo.status !== "unverified" ? `<span class="badge ${litInfo.badgeCls}">${litInfo.status === "lit" ? "&#128161;" : "&#127761;"} ${escapeHtml(litInfo.shortText)}</span>` : ""}
                ${worthCount >= 5 ? `<span class="badge badge-star">&#9733; Top Pick</span>` : tier.id !== "BASE" ? `<span class="badge ${tier.badgeCls}">${escapeHtml(tier.label)}</span>` : ""}
                ${sizeInfo ? `<span class="badge ${sizeInfo.cls}">${escapeHtml(sizeInfo.text)}</span>` : ""}
                ${eveDay ? `<span class="badge badge-muted">${eveDay}</span>` : ""}
                ${d.radioFrequency ? `<span class="badge badge-gold">${escapeHtml(d.radioFrequency)}</span>` : ""}
                ${showsCarolersBadge(d, uid) ? `<span class="badge badge-green">${acceptsCarolers(d) ? "&#128276; Accepting Carolers" : "&#128694; Walk-Through"}</span>` : ""}
              </div>
              <h3 class="card-title">${escapeHtml(d.title)}</h3>
              <p class="muted">${escapeHtml(d.neighborhood)} &bull; ${isPublic ? escapeHtml(d.addressLabel) : "Address hidden by host"}</p>
            </div>
          </div>
          <p class="muted">${escapeHtml(d.description)}</p>
          <div class="card-actions">
            <button class="btn-sm btn-worth ${worthVoted ? "active-worth" : ""}" data-action="worth" data-id="${escapeHtml(d.id)}">
              &#128663; Worth (${worthCount})
            </button>
            <button class="btn-sm ${inRoute ? "btn-primary" : "btn-secondary"}" data-action="route" data-id="${escapeHtml(d.id)}">
              ${inRoute ? "In Route" : "+ Route"}
            </button>
            <button class="btn-sm btn-secondary" data-action="fav" data-id="${escapeHtml(d.id)}">
              ${isFav ? "Saved" : "Save"}
            </button>
            <button class="btn-sm btn-secondary" data-action="cheer" data-id="${escapeHtml(d.id)}" style="${tier.id !== "BASE" ? `border-color:${tier.color};` : ""}">
              ${tier.isStar ? `&#9733; ${cheers}` : `Cheer (${cheers})`}
            </button>
            ${
              siteUrl
                ? `<a class="btn-sm btn-secondary link-btn card-website-link" href="${escapeHtml(siteUrl)}" target="_blank" rel="noopener noreferrer" title="Visit ${escapeHtml(siteDomain || "website")}">
                    ${isPaidSite ? "&#127903; Tickets / Site" : "&#127760; Website"}
                  </a>`
                : ""
            }
          </div>
        </article>`;
    })
    .join("");

  container.querySelectorAll(".card-photo").forEach((img) => {
    img.addEventListener("error", () => {
      const fb = img.dataset.fallback;
      if (fb && !img.dataset.fallbackApplied) {
        img.dataset.fallbackApplied = "1";
        img.src = fb;
      }
    });
  });

  container.querySelectorAll(".display-card").forEach((card) => {
    card.addEventListener("click", (e) => {
      if (e.target.closest("a.card-website-link")) {
        e.stopPropagation();
        return;
      }
      const btn = e.target.closest("button");
      const id = card.dataset.id;
      if (btn) {
        e.stopPropagation();
        const act = btn.dataset.action;
        if (act === "worth") toggleWorthTheDrive(id);
        else if (act === "route") toggleStopInRoute(id);
        else if (act === "fav") toggleFavorite(id);
        else if (act === "cheer") toggleCheer(id);
        return;
      }
      const disp = allDisplays().find((x) => x.id === id);
      if (disp && map) {
        pauseFollowMyDot();
        runProgrammaticMapMove(() => {
          map.setView([disp.latitude, disp.longitude], 14, { animate: true });
        });
      }
      openDetailModal(id);
    });
  });
}

function renderFloatingBars() {
  const cruiseBar = document.getElementById("cruiseFloatingBar");
  const routeBar = document.getElementById("routeFloatingBar");
  const easyFab = document.getElementById("easyDropPinBtn");
  const hasRoute = state.selectedStopIds.length > 0;
  const hasPausedDriveProgress = !state.cruiseTrailActive && (state.driveStopIds.length > 0 || state.cruiseTrail.length >= 2);
  const showDriveBar = state.cruiseTrailActive || hasPausedDriveProgress;

  const hideBarsForPick = Boolean(state.movePinContext) || state.bugPickOnMapActive;
  cruiseBar.classList.toggle("hidden", !showDriveBar || hideBarsForPick);
  cruiseBar.classList.toggle("stacked", showDriveBar && hasRoute && !state.navActive);
  document.getElementById("clearTrailBtn").classList.toggle("hidden", state.cruiseTrail.length < 2 && state.driveStopIds.length === 0);
  const trailMiles = computeTrailMiles(state.cruiseTrail);
  const stopCount = state.driveStopIds.length;
  const titleEl = document.getElementById("cruiseStatusTitle");
  const subEl = document.getElementById("cruiseStatusSub");
  const stopBtnEl = document.getElementById("stopCruiseBtn");
  if (titleEl) {
    titleEl.textContent = state.cruiseTrailActive
      ? `🔴 Saving Drive • ${stopCount} ${stopCount === 1 ? "house" : "houses"}`
      : `🚗 Drive Paused • ${stopCount} ${stopCount === 1 ? "house" : "houses"}`;
  }
  if (subEl) {
    subEl.textContent = stopCount > 0 || trailMiles > 0
      ? `${trailMiles} mi recorded • Tap 📍 Drop a pin for the next house`
      : "Tap 📍 Drop a pin to add houses in a row";
  }
  if (stopBtnEl) {
    stopBtnEl.textContent = state.cruiseTrailActive ? "Pause" : "Resume";
  }

  routeBar.classList.toggle("hidden", !hasRoute || state.navActive || hideBarsForPick);
  if (easyFab) {
    easyFab.classList.toggle("hidden", state.easyDropActive || hideBarsForPick);
    easyFab.classList.toggle("stacked", (hasRoute && !state.navActive) || showDriveBar);
  }
  document.getElementById("routeCountBadge").textContent = String(state.selectedStopIds.length);
  const mobileBadge = document.getElementById("routeCountBadgeMobile");
  if (mobileBadge) mobileBadge.textContent = String(state.selectedStopIds.length);
  const route = computeRoute();
  if (route) {
    document.getElementById("floatingRouteTitle").textContent =
      `${route.ordered.length} stop${route.ordered.length === 1 ? "" : "s"}${state.roundTrip ? " (Loop)" : ""}`;
    document.getElementById("floatingRouteSub").textContent =
      route.ordered.length >= 2 || state.roundTrip
        ? `${route.totalMiles} mi • ${route.driveMinutes} min drive (${route.totalMinutes} min total)`
        : "Add 1 more stop to optimize";
  }
}

function renderNamedCruises() {
  const chipsEl = document.getElementById("namedCruisesChips");
  if (!chipsEl) return;
  const displays = allDisplays();
  chipsEl.innerHTML = NAMED_CRUISES.map((c) => {
    const count = getDisplaysForNamedCruise(c, displays).length;
    const isActive = state.activeNamedCruiseId === c.id;
    return `<button type="button" class="chip ${isActive ? "active" : ""}" data-named-cruise="${c.id}">
      ${escapeHtml(c.label)} (${count})
    </button>`;
  }).join("");

  chipsEl.querySelectorAll("[data-named-cruise]").forEach((btn) => {
    btn.addEventListener("click", () => {
      const cruise = NAMED_CRUISES.find((c) => c.id === btn.dataset.namedCruise);
      if (!cruise) return;
      const picks = getDisplaysForNamedCruise(cruise);
      if (!picks.length) {
        showToast(`No pins along ${cruise.label} yet — tap 📍 Drop a pin when you spot one!`);
        return;
      }
      state.activeNamedCruiseId = cruise.id;
      state.selectedStopIds = picks.slice(0, 15).map((d) => d.id);
      renderAll();
      showToast(`Loaded ${cruise.label} (${picks.length} ${picks.length === 1 ? "pin" : "pins"} in road order)!`);
      if (map && picks.length) {
        pauseFollowMyDot();
        runProgrammaticMapMove(() => {
          map.fitBounds(picks.map((d) => [d.latitude, d.longitude]), { padding: [48, 48], maxZoom: 15 });
        });
      }
    });
  });
}

function renderSavedDrivesCard() {
  const card = document.getElementById("savedDrivesCard");
  const listEl = document.getElementById("savedDrivesList");
  if (!card || !listEl) return;
  const drives = state.savedDrives || [];
  card.classList.toggle("hidden", drives.length === 0);
  if (!drives.length) return;
  listEl.innerHTML = drives
    .map(
      (drv) => `
      <div class="card card-header">
        <div>
          <strong>${escapeHtml(drv.name)}</strong>
          <p class="muted">${drv.stopIds.length} ${drv.stopIds.length === 1 ? "house" : "houses"} &bull; ${Number(drv.miles || 0).toFixed(1)} mi${drv.synced ? " &bull; Cloud synced" : ""}</p>
        </div>
        <div class="btn-group">
          <button type="button" class="btn-sm btn-gold" data-nav-drive="${escapeHtml(drv.id)}">&#129517; Navigate</button>
          <button type="button" class="btn-sm btn-primary" data-load-drive="${escapeHtml(drv.id)}">Load</button>
          <button type="button" class="btn-sm btn-danger-outline" data-del-drive="${escapeHtml(drv.id)}">Delete</button>
        </div>
      </div>`
    )
    .join("");

  listEl.querySelectorAll("[data-nav-drive]").forEach((btn) => {
    btn.addEventListener("click", () => {
      const drv = state.savedDrives.find((x) => x.id === btn.dataset.navDrive);
      if (!drv) return;
      state.activeNamedCruiseId = null;
      state.selectedStopIds = drv.stopIds.slice(0, 15);
      const stops = state.selectedStopIds
        .map((id) => allDisplays().find((d) => d.id === id))
        .filter(Boolean);
      if (!stops.length) {
        showToast("No stops left in this saved drive.");
        return;
      }
      startInAppNavigation(stops, { roundTrip: state.roundTrip });
    });
  });

  listEl.querySelectorAll("[data-load-drive]").forEach((btn) => {
    btn.addEventListener("click", () => {
      const drv = state.savedDrives.find((x) => x.id === btn.dataset.loadDrive);
      if (!drv) return;
      state.activeNamedCruiseId = null;
      state.selectedStopIds = drv.stopIds.slice(0, 15);
      if (Array.isArray(drv.trail) && drv.trail.length >= 2) {
        state.cruiseTrail = drv.trail;
      }
      renderAll();
      showToast(`Loaded "${drv.name}"!`);
      const stops = state.selectedStopIds
        .map((id) => allDisplays().find((d) => d.id === id))
        .filter(Boolean);
      if (map && stops.length) {
        switchTab("explore");
        map.fitBounds(stops.map((s) => [s.latitude, s.longitude]), { padding: [48, 48], maxZoom: 15 });
      }
    });
  });

  listEl.querySelectorAll("[data-del-drive]").forEach((btn) => {
    btn.addEventListener("click", () => {
      state.savedDrives = state.savedDrives.filter((x) => x.id !== btn.dataset.delDrive);
      writeJson(STORAGE_KEYS.savedDrives, state.savedDrives);
      renderSavedDrivesCard();
      showToast("Saved drive removed.");
    });
  });
}

function renderRoutePlanner() {
  renderNamedCruises();
  renderSavedDrivesCard();
  const route = computeRoute();
  const summaryBox = document.getElementById("routeSummaryBox");
  const stopsList = document.getElementById("routeStopsList");
  const exportRow = document.getElementById("routeExportRow");

  if (!route) {
    summaryBox.classList.add("hidden");
    exportRow.classList.add("hidden");
    stopsList.innerHTML = `<div class="card"><p class="muted">No stops selected yet. Tap a <strong>Mandarin Cruise</strong> above, <strong>+ Route</strong> on any light display, or <strong>Quick Nearby Tour</strong>.</p></div>`;
    return;
  }

  summaryBox.classList.remove("hidden");
  summaryBox.innerHTML = `
    <strong>${state.roundTrip ? "Evening Loop Summary" : "Optimized Tour Summary"}</strong>
    <p class="muted">${route.ordered.length} stop${route.ordered.length === 1 ? "" : "s"}${state.roundTrip ? " + return leg" : ""} &bull; ~${route.totalMiles} miles &bull; ~${route.driveMinutes} min driving &bull; ~${route.totalMinutes} min total (with ${state.dwellMinutes} min/stop)</p>`;

  const stopCards = route.ordered
    .map(
      (d, idx) => `
      <div class="card card-header">
        <div>
          <span class="badge badge-gold">Stop ${idx + 1}</span>
          <h3 class="card-title">${escapeHtml(d.title)}</h3>
          <p class="muted">${isLocationPublic(d, viewerUid()) ? escapeHtml(d.addressLabel) : "Address hidden by host"}</p>
        </div>
        <button class="btn-sm btn-danger-outline" data-remove-stop="${escapeHtml(d.id)}">Remove</button>
      </div>`
    )
    .join("");

  const finishCard = state.roundTrip
    ? `
      <div class="card finish-stop-card card-header">
        <div>
          <span class="badge badge-green">Finish &bull; Loop Back to Start</span>
          <h3 class="card-title">${escapeHtml(route.finishLabel)}</h3>
          <p class="muted">Return leg: ~${route.returnLegMiles} mi back to where you started</p>
        </div>
      </div>`
    : "";

  stopsList.innerHTML = stopCards + finishCard;

  stopsList.querySelectorAll("[data-remove-stop]").forEach((btn) => {
    btn.addEventListener("click", () => toggleStopInRoute(btn.dataset.removeStop));
  });

  if (route.ordered.length >= 1) {
    exportRow.classList.remove("hidden");
    const coords = route.ordered.map((d) => `${d.latitude},${d.longitude}`);
    const originParam = route.origin ? `${route.origin.lat},${route.origin.lng}` : coords[0];
    let dest;
    let waypointsArr;
    if (state.roundTrip) {
      dest = originParam;
      waypointsArr = route.origin ? coords : coords.slice(1);
    } else {
      dest = coords[coords.length - 1];
      waypointsArr = route.origin ? coords.slice(0, -1) : coords.slice(1, -1);
    }
    const waypoints = waypointsArr.join("|");
    const gUrl = `https://www.google.com/maps/dir/?api=1&origin=${encodeURIComponent(originParam)}&destination=${encodeURIComponent(dest)}${waypoints ? `&waypoints=${encodeURIComponent(waypoints)}` : ""}&travelmode=driving`;
    const aUrl = `https://maps.apple.com/?daddr=${encodeURIComponent(dest)}`;
    document.getElementById("googleMapsLink").href = gUrl;
    document.getElementById("appleMapsLink").href = aUrl;
  }
}

function renderSavedTab() {
  const uid = viewerUid();
  const mine = allDisplays().filter((d) => !d.showcaseSeed && d.ownerId === uid);
  const unsynced = state.userLocalDisplays.filter((d) => String(d.id || "").startsWith("local_"));
  const unsyncedCard = document.getElementById("unsyncedCloudCard");
  if (unsyncedCard) {
    unsyncedCard.classList.toggle("hidden", unsynced.length === 0);
    const titleEl = document.getElementById("unsyncedCloudTitle");
    if (titleEl) {
      titleEl.textContent = `${unsynced.length} ${unsynced.length === 1 ? "pin" : "pins"} saved on this device`;
    }
  }

  const myEl = document.getElementById("myListingsContainer");
  myEl.innerHTML = mine.length
    ? mine
        .map(
          (d) => `
        <div class="card card-header">
          <div>
            <strong>${escapeHtml(d.title)}</strong>
            <p class="muted">${escapeHtml(d.addressLabel)} &bull; ${d.showLocationPublicly ? "Public location" : "Location hidden"}</p>
          </div>
          <div class="btn-group">
            <button class="btn-sm btn-secondary" data-edit-id="${escapeHtml(d.id)}">Edit</button>
            <button class="btn-sm btn-danger-outline" data-del-id="${escapeHtml(d.id)}">Delete</button>
          </div>
        </div>`
        )
        .join("")
    : `<p class="muted">You haven't dropped or added any houses yet. Tap <strong>&#128205; Drop a pin</strong> on the map!</p>`;

  myEl.querySelectorAll("[data-edit-id]").forEach((b) =>
    b.addEventListener("click", () => startEditingDisplay(b.dataset.editId))
  );
  myEl.querySelectorAll("[data-del-id]").forEach((b) =>
    b.addEventListener("click", () => deleteDisplay(b.dataset.delId))
  );

  const favList = allDisplays().filter((d) => state.favorites.has(d.id));
  const favEl = document.getElementById("favoritesContainer");
  favEl.innerHTML = favList.length
    ? favList
        .map(
          (d) => `
        <div class="card card-header">
          <div><strong>${escapeHtml(d.title)}</strong><p class="muted">${escapeHtml(d.neighborhood)}</p></div>
          <button class="btn-sm btn-secondary" data-view-fav="${escapeHtml(d.id)}">View</button>
        </div>`
        )
        .join("")
    : `<p class="muted">No saved favorites yet.</p>`;
  favEl.querySelectorAll("[data-view-fav]").forEach((b) =>
    b.addEventListener("click", () => openDetailModal(b.dataset.viewFav))
  );

  const blockedEl = document.getElementById("blockedContainer");
  const blockedArr = Array.from(state.blockedIds);
  blockedEl.innerHTML = blockedArr.length
    ? blockedArr
        .map(
          (id) => {
            const match = allDisplays().find((x) => x.id === id);
            return `
        <div class="card card-header">
          <span>${escapeHtml(match?.title || `Hidden spot (${id})`)}</span>
          <button class="btn-sm btn-secondary" data-unblock="${escapeHtml(id)}">Show on map</button>
        </div>`;
          }
        )
        .join("")
    : `<p class="muted">No hidden spots.</p>`;
  blockedEl.querySelectorAll("[data-unblock]").forEach((b) =>
    b.addEventListener("click", () => {
      state.blockedIds.delete(b.dataset.unblock);
      writeJson(STORAGE_KEYS.blocked, Array.from(state.blockedIds));
      renderAll();
      showToast("Spot restored to your map.");
    })
  );
}

// Modals & Real Photos
function ensureCloudPhotoSubscription(displayId) {
  if (!displayId || String(displayId).startsWith("local_") || state.cloudPhotoUnsubs.has(displayId)) return;
  if (state.cloudEnabled && state.firebaseApi?.subscribePhotos) {
    const unsub = state.firebaseApi.subscribePhotos(displayId, (photos) => {
      state.cloudPhotosByDisplay[displayId] = photos;
      renderDisplaysList();
      if (state.activeDetailId === displayId && !document.getElementById("detailModal").classList.contains("hidden")) {
        openDetailModal(displayId);
      }
    });
    if (unsub) state.cloudPhotoUnsubs.set(displayId, unsub);
  }
}

async function uploadPhotoForDisplay(displayId, rawOrMedia, caption = "") {
  const uid = viewerUid();
  const displayName = (state.user?.displayName || "Twinkle Explorer").trim().slice(0, 60) || "Twinkle Explorer";
  const mediaObj =
    rawOrMedia && typeof rawOrMedia === "object"
      ? rawOrMedia
      : { mediaType: "image", imageBase64: rawOrMedia, posterBase64: rawOrMedia };
  const isVid = mediaObj.mediaType === "video";
  const isAud = mediaObj.mediaType === "audio";
  const cleanCaption = String(
    isVid ? `🎥 ${caption || "Video"}` : isAud ? `🎵 ${caption || "Audio"}` : caption || ""
  )
    .trim()
    .slice(0, 120);
  const cloudPayloadBase64 = mediaObj.imageBase64 || mediaObj.posterBase64;

  let uploadedCloudOk = false;
  if (
    state.cloudEnabled &&
    state.user &&
    state.firebaseApi?.uploadPhoto &&
    !String(displayId).startsWith("local_") &&
    cloudPayloadBase64
  ) {
    try {
      await state.firebaseApi.uploadPhoto(displayId, displayName, cleanCaption, cloudPayloadBase64);
      uploadedCloudOk = true;
      pulseDisplays([displayId]);
      if (!isVid && !isAud) {
        showToast("Real display photo uploaded & shared!");
        return;
      }
    } catch (err) {
      console.warn("Cloud media upload fallback:", err);
    }
  }

  // Keep full video/audio locally in localPhotosByDisplay + IndexedDB if large or local-only
  const entry = {
    id: "photo_" + Math.random().toString(36).slice(2, 11),
    displayId,
    uploaderId: uid,
    uploaderName: displayName,
    caption: cleanCaption,
    mediaType: mediaObj.mediaType || "image",
    localMediaId: mediaObj.localMediaId || null,
    posterBase64: mediaObj.posterBase64 || null,
    imageBase64: cloudPayloadBase64,
    createdAtMs: Date.now(),
  };
  const existing = Array.isArray(state.localPhotosByDisplay[displayId]) ? state.localPhotosByDisplay[displayId] : [];
  state.localPhotosByDisplay[displayId] = [entry, ...existing].slice(0, 12);
  writeJson(STORAGE_KEYS.photos, state.localPhotosByDisplay);
  broadcastLocalSync("photo_added");
  pulseDisplays([displayId]);
  showToast(uploadedCloudOk ? "Video/media saved & shared!" : "Photo/video saved on device!");
}

async function removePhotoFromDisplay(displayId, photoId) {
  const existing = Array.isArray(state.localPhotosByDisplay[displayId]) ? state.localPhotosByDisplay[displayId] : [];
  const target = existing.find((p) => p.id === photoId);
  if (target?.localMediaId) {
    await deleteMediaBlobFromIdb(target.localMediaId);
  }
  if (state.cloudEnabled && state.user && state.firebaseApi?.deletePhoto) {
    try {
      await state.firebaseApi.deletePhoto(displayId, photoId);
    } catch {
      // Also clear local mirror below
    }
  }
  state.localPhotosByDisplay[displayId] = existing.filter((p) => p.id !== photoId);
  writeJson(STORAGE_KEYS.photos, state.localPhotosByDisplay);
  if (Array.isArray(state.cloudPhotosByDisplay[displayId])) {
    state.cloudPhotosByDisplay[displayId] = state.cloudPhotosByDisplay[displayId].filter((p) => p.id !== photoId);
  }
  broadcastLocalSync("photo_deleted");
  renderDisplaysList();
  if (state.activeDetailId === displayId) openDetailModal(displayId);
  showToast("Media removed.");
}

async function openPhotoLightbox(display, photo) {
  state.activeLightboxPhoto = { display, photo };
  if (state.activeLightboxBlobUrl) {
    URL.revokeObjectURL(state.activeLightboxBlobUrl);
    state.activeLightboxBlobUrl = null;
  }
  const img = document.getElementById("lightboxImg");
  const vid = document.getElementById("lightboxVideo");
  const aud = document.getElementById("lightboxAudio");
  const head = document.getElementById("lightboxHeading");

  img?.classList.add("hidden");
  vid?.classList.add("hidden");
  aud?.classList.add("hidden");
  vid?.pause?.();
  aud?.pause?.();

  let blobUrl = null;
  if (photo.localMediaId) {
    const blob = await getMediaBlobFromIdb(photo.localMediaId);
    if (blob) {
      blobUrl = URL.createObjectURL(blob);
      state.activeLightboxBlobUrl = blobUrl;
    }
  }

  const raw = String(photo.imageBase64 || "");
  if (isVideoMedia(photo) && (blobUrl || raw.startsWith("data:video/"))) {
    if (head) head.textContent = "Location Video";
    if (vid) {
      vid.src = blobUrl || raw;
      vid.classList.remove("hidden");
    }
  } else if (isAudioMedia(photo) && (blobUrl || raw.startsWith("data:audio/"))) {
    if (head) head.textContent = "Location Audio";
    if (img && photo.posterBase64) {
      img.src = photoDataUrlFromBase64(photo.posterBase64);
      img.classList.remove("hidden");
    }
    if (aud) {
      aud.src = blobUrl || raw;
      aud.classList.remove("hidden");
    }
  } else {
    if (head) head.textContent = "Location Photo";
    if (img) {
      img.src = getThumbnailSrcForMedia(photo);
      img.alt = photo.caption || display.title;
      img.classList.remove("hidden");
    }
  }

  const capEl = document.getElementById("lightboxCaption");
  if (photo.caption) {
    capEl.textContent = photo.caption;
    capEl.classList.remove("hidden");
  } else {
    capEl.classList.add("hidden");
  }
  document.getElementById("lightboxMeta").textContent = `Shared by ${photo.uploaderName || "Community"}`;
  const uid = viewerUid();
  const canDelete = isAdminUser() || photo.uploaderId === uid || display.ownerId === uid;
  document.getElementById("lightboxDeleteBtn").classList.toggle("hidden", !canDelete);
  document.getElementById("photoLightboxModal").classList.remove("hidden");
}

function closePhotoLightbox() {
  state.activeLightboxPhoto = null;
  const vid = document.getElementById("lightboxVideo");
  const aud = document.getElementById("lightboxAudio");
  if (vid) {
    vid.pause?.();
    vid.removeAttribute("src");
  }
  if (aud) {
    aud.pause?.();
    aud.removeAttribute("src");
  }
  if (state.activeLightboxBlobUrl) {
    URL.revokeObjectURL(state.activeLightboxBlobUrl);
    state.activeLightboxBlobUrl = null;
  }
  document.getElementById("photoLightboxModal").classList.add("hidden");
}

function stopLiveCameraInPicker() {
  if (state.liveCamRecorder) {
    try {
      state.liveCamRecorder.onstop = null;
      if (state.liveCamRecorder.state === "recording") {
        state.liveCamRecorder.stop();
      }
    } catch {
      // Ignore stop error
    }
    state.liveCamRecorder = null;
  }
  state.liveCamChunks = [];
  if (state.liveCamStream) {
    state.liveCamStream.getTracks().forEach((track) => track.stop());
    state.liveCamStream = null;
  }
  const camVid = document.getElementById("liveCameraVideo");
  if (camVid) camVid.srcObject = null;
  document.getElementById("liveCameraPanel")?.classList.add("hidden");
  const recBtn = document.getElementById("liveRecordVideoBtn");
  if (recBtn) recBtn.textContent = "🎥 Start Video";
  const statusEl = document.getElementById("liveCamStatus");
  if (statusEl) statusEl.textContent = "Point camera at the lights, then snap or record.";
}

function openMediaPicker(target) {
  state.mediaPickerTarget = target || { type: "easy" };
  stopLiveCameraInPicker();
  const titleEl = document.getElementById("mediaPickerHeading");
  if (titleEl) {
    titleEl.textContent = target?.title ? `Add Media for ${target.title}` : "Add Photo or Video";
  }
  document.getElementById("mediaPickerModal")?.classList.remove("hidden");
}

function closeMediaPicker() {
  stopLiveCameraInPicker();
  state.mediaPickerTarget = null;
  document.getElementById("mediaPickerModal")?.classList.add("hidden");
}

async function deliverPickedMediaFile(file) {
  if (!file) return;
  const target = state.mediaPickerTarget || { type: "easy" };
  try {
    const mediaObj = await processMediaFile(file);
    if (target.type === "form") {
      setFormMediaPreview(mediaObj);
      closeMediaPicker();
      return;
    }
    if (target.type === "display" && target.displayId) {
      closeMediaPicker();
      await uploadPhotoForDisplay(target.displayId, mediaObj, target.title || "");
      state.justUploadedDisplayId = target.displayId;
      renderDisplaysList();
      if (
        state.activeDetailId === target.displayId &&
        !document.getElementById("detailModal")?.classList.contains("hidden")
      ) {
        openDetailModal(target.displayId);
      }
      return;
    }
    setEasyMediaPreview(mediaObj);
    closeMediaPicker();
    showToast("Media attached!");
  } catch (err) {
    showToast(err?.message || "Could not process selected photo or video.");
  }
}

async function startLiveCameraInPicker() {
  if (!navigator.mediaDevices?.getUserMedia) {
    showToast("Live camera unavailable here — tap Choose from Gallery below.");
    return;
  }
  if (state.liveCamStream) {
    document.getElementById("liveCameraPanel")?.classList.remove("hidden");
    return;
  }
  try {
    let stream;
    try {
      stream = await navigator.mediaDevices.getUserMedia({
        video: { facingMode: { ideal: "environment" } },
        audio: true,
      });
    } catch {
      try {
        stream = await navigator.mediaDevices.getUserMedia({
          video: { facingMode: { ideal: "environment" } },
          audio: false,
        });
      } catch {
        stream = await navigator.mediaDevices.getUserMedia({ video: true, audio: false });
      }
    }
    state.liveCamStream = stream;
    const camVid = document.getElementById("liveCameraVideo");
    if (camVid) {
      camVid.srcObject = stream;
      camVid.play?.().catch(() => {});
    }
    document.getElementById("liveCameraPanel")?.classList.remove("hidden");
  } catch {
    showToast("Camera permission needed — or tap Choose from Gallery below.");
  }
}

async function snapLiveCameraPhoto() {
  const camVid = document.getElementById("liveCameraVideo");
  if (!camVid || !camVid.videoWidth || !camVid.videoHeight) {
    showToast("Camera is warming up — try again in a second.");
    return;
  }
  const canvas = document.createElement("canvas");
  canvas.width = camVid.videoWidth;
  canvas.height = camVid.videoHeight;
  canvas.getContext("2d").drawImage(camVid, 0, 0, canvas.width, canvas.height);
  const blob = await new Promise((resolve) => canvas.toBlob(resolve, "image/jpeg", 0.9));
  if (!blob) {
    showToast("Could not snap photo from live camera.");
    return;
  }
  const file = new File([blob], `twinkle-photo-${Date.now()}.jpg`, { type: "image/jpeg" });
  await deliverPickedMediaFile(file);
}

function toggleLiveCameraRecording() {
  const recBtn = document.getElementById("liveRecordVideoBtn");
  const statusEl = document.getElementById("liveCamStatus");
  if (state.liveCamRecorder && state.liveCamRecorder.state === "recording") {
    if (recBtn) recBtn.textContent = "🎥 Start Video";
    if (statusEl) statusEl.textContent = "Saving video...";
    state.liveCamRecorder.stop();
    return;
  }
  if (!state.liveCamStream || typeof MediaRecorder === "undefined") {
    showToast("Video recording unavailable in this browser — tap Choose from Gallery below.");
    return;
  }
  const candidates = [
    "video/webm;codecs=vp9,opus",
    "video/webm;codecs=vp8,opus",
    "video/webm",
    "video/mp4",
  ];
  const mimeType = candidates.find((m) => MediaRecorder.isTypeSupported?.(m)) || "";
  state.liveCamChunks = [];
  let recorder;
  try {
    recorder = new MediaRecorder(state.liveCamStream, mimeType ? { mimeType } : undefined);
  } catch {
    recorder = new MediaRecorder(state.liveCamStream);
  }
  state.liveCamRecorder = recorder;
  recorder.ondataavailable = (ev) => {
    if (ev.data && ev.data.size > 0) state.liveCamChunks.push(ev.data);
  };
  recorder.onstop = async () => {
    const chunks = state.liveCamChunks;
    const blobType = recorder.mimeType || mimeType || "video/webm";
    const ext = blobType.includes("mp4") ? "mp4" : "webm";
    state.liveCamRecorder = null;
    state.liveCamChunks = [];
    if (!chunks.length) return;
    const blob = new Blob(chunks, { type: blobType });
    const file = new File([blob], `twinkle-video-${Date.now()}.${ext}`, { type: blobType });
    await deliverPickedMediaFile(file);
  };
  recorder.start(250);
  if (recBtn) recBtn.textContent = "⏹ Stop Video";
  if (statusEl) statusEl.textContent = "Recording... tap Stop Video when finished.";
}

function openDetailModal(id) {
  const d = allDisplays().find((x) => x.id === id);
  if (!d) return;
  state.activeDetailId = id;
  ensureCloudPhotoSubscription(id);
  const uid = viewerUid();
  const isPublic = isLocationPublic(d, uid);
  const cat = categoryBadge(d.listingCategory);

  document.getElementById("detailCategoryBadge").className = `badge ${cat.cls}`;
  document.getElementById("detailCategoryBadge").textContent = cat.text;
  document.getElementById("detailTitle").textContent = d.title;
  const addressLineEl = document.getElementById("detailAddressLine");
  if (addressLineEl) {
    addressLineEl.textContent = `${d.neighborhood ? `${d.neighborhood} • ` : ""}${isPublic ? d.addressLabel : "Address hidden by host"}`;
  }

  const imgEl = document.getElementById("detailHeroImg");
  const fallbackSrc = getFallbackAssetForDisplay(d);
  imgEl.onerror = () => {
    if (imgEl.dataset.fallbackApplied !== "1") {
      imgEl.dataset.fallbackApplied = "1";
      imgEl.src = fallbackSrc;
    }
  };
  imgEl.dataset.fallbackApplied = "0";
  imgEl.src = getPrimaryPhotoSrc(d);
  imgEl.alt = `${d.title} holiday display photo`;

  const approaches = effectiveApproachOptions(d).map((a) => APPROACH_LABELS[a] || a);
  const rawTags = effectiveCommunityTags(d);
  const tags = rawTags.map((t) => TAG_LABELS[t] || t);
  const ownerFlag = isHomeOwner(d, uid);
  const onSiteFlag = isWithinExactLocation(state.currentLocation, d.latitude, d.longitude);
  const canToggleCarol = ownerFlag || onSiteFlag;
  const carolingNow = acceptsCarolers(d);
  const photos = getPhotosForDisplay(d.id);

  const inRoute = state.selectedStopIds.includes(d.id);
  const cheers = effectiveCheers(d);
  const tier = getCheerTier(cheers);
  const worthCount = effectiveWorthCount(d);
  const worthVoted = hasUserWorthVoted(d.id);
  const isVisited = state.visitedIds.has(d.id);
  const litInfo = getLiveCheckInStatus(d);
  const votedLitToday = hasUserCheckInToday(d.id, "lit");
  const votedUnlitToday = hasUserCheckInToday(d.id, "unlit");
  const isEvent = effectiveListingType(d) === "event";
  const isFreeEvent = d.isFree !== undefined ? Boolean(d.isFree) : d.admissionType !== "PAID";
  const safeEventLink = safeDisplayWebsiteUrl(d);
  const siteDomain = formatWebsiteDomain(safeEventLink);
  const siteLinkLabel = isPaidTicketListing(d)
    ? `&#127903; Tickets &amp; Website${siteDomain ? ` (${escapeHtml(siteDomain)})` : ""}`
    : `&#127760; Visit Official Website${siteDomain ? ` (${escapeHtml(siteDomain)})` : ""}`;
  const dateRangeText =
    d.startDate && d.endDate
      ? `${formatEventDateLabel(d.startDate)} – ${formatEventDateLabel(d.endDate)}`
      : d.endDate
        ? `Through ${formatEventDateLabel(d.endDate)}`
        : "Nightly Holiday Season";
  const sizeBadge = displaySizeBadge(d.displaySize);
  const streetViewUrl = `https://www.google.com/maps/@?api=1&map_action=pano&viewpoint=${encodeURIComponent(d.latitude + "," + d.longitude)}`;
  const shareDisplayUrl = `${APP_PUBLIC_URL}/?display=${encodeURIComponent(d.id)}`;

  const topWorthWrapEl = document.getElementById("detailTopWorthWrap");
  if (topWorthWrapEl) {
    topWorthWrapEl.innerHTML = `
      <button type="button" class="btn-worth detail-worth-top-btn ${worthVoted ? "active-worth" : ""}" id="modalWorthBtn">
        &#128663; Worth the Drive (${worthCount})
      </button>`;
  }

  document.getElementById("detailBody").innerHTML = `
    <div class="detail-primary-actions-row">
      ${
        isPublic
          ? `<button type="button" class="btn-gold" id="modalNavigateBtn">&#129517; Navigate</button>`
          : `<button type="button" class="btn-secondary" id="modalNavigateBtn" disabled title="Address hidden by host">&#129517; Navigate</button>`
      }
      <button type="button" class="btn-primary" id="modalToggleRouteBtn">${inRoute ? "Remove from Route" : "+ Add to Route"}</button>
    </div>

    ${
      isEvent || d.startDate || d.endDate
        ? `<div class="event-schedule-box">
            <div class="checkin-header">
              <strong>&#128197; Schedule &amp; Info</strong>
              <span class="badge ${isFreeEvent ? "badge-green" : "badge-gold"}">${escapeHtml(d.ticketPriceLabel || (isFreeEvent ? "Free Admission" : "Paid / Ticketed"))}</span>
            </div>
            <div class="event-schedule-grid">
              <div><strong>Dates:</strong> ${escapeHtml(dateRangeText)}</div>
              <div><strong>Hours:</strong> ${escapeHtml(d.hoursText || d.viewingHours || "5:30 PM – 10:00 PM")}</div>
            </div>
            ${
              safeEventLink
                ? `<a class="btn-secondary link-btn" target="_blank" rel="noopener noreferrer" href="${escapeHtml(safeEventLink)}">${siteLinkLabel}</a>`
                : ""
            }
          </div>`
        : safeEventLink
          ? `<div style="margin:8px 0 4px;">
              <a class="btn-secondary link-btn" style="width:100%;" target="_blank" rel="noopener noreferrer" href="${escapeHtml(safeEventLink)}">${siteLinkLabel}</a>
            </div>`
          : ""
    }

    ${d.listingCategory === "DRIVE_BY_CHEER" ? `<p class="info-callout"><strong>Drive-By Cheer Spot:</strong> Admire from the public street and respect neighbors' private property.</p>` : ""}
    <div class="badges-row">
      <span class="badge ${tier.badgeCls}">${escapeHtml(cheerProgressLabel(cheers))}</span>
      ${worthCount >= 5 ? `<span class="badge badge-star">&#9733; Top Rated (${worthCount} Worth the Drive)</span>` : ""}
      ${sizeBadge ? `<span class="badge ${sizeBadge.cls}">${escapeHtml(sizeBadge.text)}</span>` : ""}
      ${photos.length ? `<span class="badge badge-green">${photos.length} Real Photo${photos.length === 1 ? "" : "s"}</span>` : d.photoUrl ? `<span class="badge badge-muted">Official / Landmark Photo</span>` : ""}
    </div>
    <p><strong>Area:</strong> ${escapeHtml(d.neighborhood)} &bull; <strong>Hours:</strong> ${escapeHtml(d.hoursText || d.viewingHours || "5:30 PM – 10:00 PM")}</p>
    <p><strong>Address:</strong> ${isPublic ? escapeHtml(d.addressLabel) : "Address hidden by host"}</p>
    <p><strong>Approach:</strong> ${isPublic ? (approaches.length ? escapeHtml(approaches.join(" • ")) : "View from the car") : "Hidden by host"}</p>
    ${d.radioFrequency ? `<p><strong>FM Radio:</strong> ${escapeHtml(d.radioFrequency)}</p>` : ""}
    <p>${escapeHtml(d.description)}</p>
    ${d.parkingTip ? `<p class="muted"><strong>Parking &amp; Tips:</strong> ${escapeHtml(d.parkingTip)}</p>` : ""}
    ${d.hostNote ? `<div class="card subtle-card"><strong>Note:</strong> ${escapeHtml(d.hostNote)}</div>` : ""}

    <div class="photo-gallery-section">
      <div class="photo-gallery-header">
        <div>
          <strong>Real Location Photos &amp; Videos</strong>
          <div class="muted">Take a photo/video or upload from files. No photos of children.</div>
        </div>
        <button type="button" class="btn-sm btn-secondary" id="modalAddMediaBtn">
          &#128248; Add Photo / Video
        </button>
      </div>
      ${
        photos.length
          ? `<div class="photo-gallery-strip">${photos
              .map((p, idx) => {
                const thumbSrc = getThumbnailSrcForMedia(p, getFallbackAssetForDisplay(d));
                const badge = isVideoMedia(p) ? `<span class="photo-thumb-video-badge">&#9654; Video</span>` : isAudioMedia(p) ? `<span class="photo-thumb-video-badge">&#127925;</span>` : "";
                return `
              <button type="button" class="photo-thumb-btn" data-photo-idx="${idx}" aria-label="View uploaded media ${idx + 1}">
                <img src="${escapeHtml(thumbSrc)}" alt="${escapeHtml(p.caption || d.title)}" />
                ${badge}
              </button>`;
              })
              .join("")}</div>`
          : `<p class="muted">${
              d.photoUrl
                ? "Showing official landmark photo above. Tap Add Photo / Video to share your lights!"
                : "No real photos or videos uploaded yet. Tap Add Photo / Video!"
            }</p>`
      }
    </div>

    ${
      canToggleCarol && d.listingCategory !== "DRIVE_BY_CHEER"
        ? `<div class="caroler-toggle-card">
            <div class="caroler-toggle-row">
              <div>
                <strong>&#128276; Accepting Carolers</strong>
                <div class="muted">${carolingNow ? "Park &amp; walk welcome (or holiday treats!) • Groups with an adult, please." : "Off — toggle on if park &amp; walk or treats are welcome"}</div>
              </div>
              <label class="toggle-row">
                <input type="checkbox" id="modalCarolersToggle" ${carolingNow ? "checked" : ""} />
                <span>${carolingNow ? "On" : "Off"}</span>
              </label>
            </div>
            <small class="muted">${
              ownerFlag
                ? "You're the homeowner — toggle accepting carolers anytime."
                : "Verified via live GPS at this exact location."
            }</small>
          </div>`
        : showsCarolersBadge(d, uid)
          ? `<div class="caroler-toggle-card">
              <div class="caroler-toggle-row">
                <div>
                  <strong>&#128276; Accepting Carolers</strong>
                  <div class="muted">Host opted in • Park &amp; walk friendly (groups with an adult, please).</div>
                </div>
              </div>
            </div>`
          : ""
    }

    ${tags.length ? `<div class="badges-row">${tags.map((t) => `<span class="badge badge-green">${escapeHtml(t)}</span>`).join("")}</div>` : ""}

    <div class="checkin-box">
      <div class="checkin-header">
        <strong>Tonight's Live Status</strong>
        <span class="badge ${litInfo.badgeCls}">${litInfo.status === "lit" ? "&#128161;" : litInfo.status === "unlit" ? "&#127761;" : "&#8987;"} ${escapeHtml(litInfo.text)}</span>
      </div>
      <div class="checkin-actions-row">
        <button type="button" class="checkin-btn ${votedLitToday ? "active-lit" : ""}" id="modalLitBtn">
          &#128161; Lit Tonight
        </button>
        <button type="button" class="checkin-btn ${votedUnlitToday ? "active-unlit" : ""}" id="modalUnlitBtn">
          &#127761; Lights Off
        </button>
      </div>
    </div>

    <div class="btn-group">
      <button class="btn-secondary" id="modalCheerBtn" style="${tier.id !== "BASE" ? `border-color:${tier.color};` : ""}">${tier.isStar ? `&#9733; Cheer (${cheers})` : `Cheer (${cheers})`}</button>
      ${isPublic ? `<a class="btn-secondary link-btn" target="_blank" rel="noopener" href="${streetViewUrl}">Street View</a>` : ""}
      <button class="btn-secondary" id="modalShareStopBtn">Share Link</button>
      <button class="btn-secondary" id="modalReportBtn">&#128736; Fix / Feedback</button>
      <button class="btn-secondary ${isVisited ? "btn-visited-active" : ""}" id="modalVisitedBtn" aria-pressed="${isVisited ? "true" : "false"}">${isVisited ? "&#10003; Visited" : "&#10003; Already Visited"}</button>
      <button class="btn-close-red" id="modalBottomCloseBtn">Close</button>
    </div>`;

  document.getElementById("modalLitBtn")?.addEventListener("click", () => submitLiveCheckIn(d.id, "lit"));
  document.getElementById("modalUnlitBtn")?.addEventListener("click", () => submitLiveCheckIn(d.id, "unlit"));
  document.getElementById("modalWorthBtn")?.addEventListener("click", () => toggleWorthTheDrive(d.id));
  document.getElementById("modalNavigateBtn")?.addEventListener("click", () => {
    closeDetailModal();
    startInAppNavigation([d]);
  });
  document.getElementById("modalAddMediaBtn")?.addEventListener("click", () => {
    openMediaPicker({ type: "display", displayId: d.id, title: d.title });
  });

  document.querySelectorAll("[data-photo-idx]").forEach((btn) => {
    btn.addEventListener("click", () => {
      const idx = Number(btn.dataset.photoIdx);
      const p = photos[idx];
      if (p) openPhotoLightbox(d, p);
    });
  });
  document.getElementById("modalCarolersToggle")?.addEventListener("change", (ev) => {
    toggleAcceptingCarolers(d.id, ev.target.checked);
  });
  document.getElementById("modalCheerBtn").addEventListener("click", () => toggleCheer(d.id));
  document.getElementById("modalToggleRouteBtn").addEventListener("click", () => {
    toggleStopInRoute(d.id);
    openDetailModal(d.id);
  });
  document.getElementById("modalShareStopBtn").addEventListener("click", async () => {
    if (navigator.share) {
      try {
        await navigator.share({ title: d.title, text: `Check out ${d.title} on TwinkleMap!`, url: shareDisplayUrl });
        return;
      } catch {
        // Fallback copy
      }
    }
    await navigator.clipboard?.writeText(shareDisplayUrl);
    showToast(`Copied ${shareDisplayUrl}`);
  });
  document.getElementById("modalReportBtn").addEventListener("click", () => reportDisplay(d));
  document.getElementById("modalVisitedBtn")?.addEventListener("click", () => {
    if (state.visitedIds.has(d.id)) {
      state.visitedIds.delete(d.id);
      showToast(`Cleared visited checkmark on "${d.title}".`);
    } else {
      state.visitedIds.add(d.id);
      showToast(`✓ Marked "${d.title}" as visited!`);
    }
    writeJson(STORAGE_KEYS.visited, Array.from(state.visitedIds));
    renderAll();
    openDetailModal(d.id);
  });
  document.getElementById("modalBottomCloseBtn").addEventListener("click", closeDetailModal);

  document.getElementById("detailModal").classList.remove("hidden");
}

function closeDetailModal() {
  state.activeDetailId = null;
  state.justUploadedDisplayId = null;
  document.getElementById("detailModal").classList.add("hidden");
}

// Mutations & Actions
function toggleStopInRoute(id) {
  state.activeNamedCruiseId = null;
  if (state.selectedStopIds.includes(id)) {
    state.selectedStopIds = state.selectedStopIds.filter((x) => x !== id);
  } else {
    if (state.selectedStopIds.length >= 15) {
      showToast("Up to 15 stops supported per evening route.");
      return;
    }
    state.selectedStopIds = [...state.selectedStopIds, id];
  }
  renderAll();
}

function toggleFavorite(id) {
  if (state.favorites.has(id)) state.favorites.delete(id);
  else state.favorites.add(id);
  writeJson(STORAGE_KEYS.favorites, Array.from(state.favorites));
  renderAll();
}

async function toggleCheer(id) {
  const disp = allDisplays().find((x) => x.id === id);
  if (!disp) return;
  const prevCheers = effectiveCheers(disp);
  const nextCheers = prevCheers + 1;
  const justStarred = !getCheerTier(prevCheers).isStar && getCheerTier(nextCheers).isStar;
  pulseDisplays([id]);

  const isCloudDoc = !disp.showcaseSeed && !String(id).startsWith("local_") && state.cloudEnabled && state.user && state.firebaseApi;
  if (isCloudDoc) {
    state.pendingCloudCheers[id] = (state.pendingCloudCheers[id] || 0) + 1;
    renderAll();
    if (justStarred) showToast(`★ ${disp.title} reached ${CHEER_THRESHOLDS.STAR} cheers & turned into a Star!`);
    else showToast(`Sent holiday cheer to ${disp.title}!`);
    try {
      await state.firebaseApi.cheerDisplay(id);
    } catch {
      state.pendingCloudCheers[id] = Math.max(0, (state.pendingCloudCheers[id] || 1) - 1);
      renderAll();
      showToast("Could not sync cheer right now.");
    }
    return;
  }

  const raw = state.cheeredMap[id];
  const current = raw === true ? 1 : (Number(raw) || 0);
  state.cheeredMap[id] = current + 1;
  writeJson(STORAGE_KEYS.cheers, state.cheeredMap);
  broadcastLocalSync("cheer");
  renderAll();
  if (justStarred) {
    showToast(`★ ${disp.title} reached ${CHEER_THRESHOLDS.STAR} cheers & turned into a Star!`);
  } else {
    showToast(`Sent holiday cheer to ${disp.title}!`);
  }
}

async function submitLiveCheckIn(id, status) {
  const disp = allDisplays().find((x) => x.id === id);
  if (!disp) return;
  const today = todayYmd();
  if (hasUserCheckInToday(id, status)) {
    showToast(status === "lit" ? "You already verified lights on tonight!" : "You already reported lights off tonight!");
    return;
  }

  try {
    localStorage.setItem(`voted_${status}_${id}_${today}`, "1");
    localStorage.removeItem(`voted_${status === "lit" ? "unlit" : "lit"}_${id}_${today}`);
  } catch {
    // Ignore quota error
  }

  const nowMs = Date.now();
  const fieldKey = status === "lit" ? "lastLitAtMs" : "lastUnlitAtMs";
  state.checkInsMap[id] = { ...(state.checkInsMap[id] || {}), [fieldKey]: nowMs };
  writeJson(STORAGE_KEYS.checkIns, state.checkInsMap);
  pulseDisplays([id]);

  const isCloudDoc = !disp.showcaseSeed && !String(id).startsWith("local_") && state.cloudEnabled && state.user && state.firebaseApi?.checkInDisplay;
  if (isCloudDoc) {
    state.pendingCloudCheckIns[id] = { ...(state.pendingCloudCheckIns[id] || {}), [fieldKey]: nowMs };
    renderAll();
    try {
      await state.firebaseApi.checkInDisplay(id, status);
    } catch {
      // Local check-in remains active on this browser
    }
  } else {
    broadcastLocalSync("checkin");
    renderAll();
  }

  showToast(
    status === "lit"
      ? `💡 Verified "${disp.title}" is lit tonight! Thanks for updating drivers.`
      : `🌑 Marked "${disp.title}" lights off for tonight.`
  );
}

async function toggleWorthTheDrive(id) {
  const disp = allDisplays().find((x) => x.id === id);
  if (!disp) return;
  const prevCount = effectiveWorthCount(disp);
  const alreadyVoted = hasUserWorthVoted(id);
  const delta = alreadyVoted ? -1 : 1;
  if (delta < 0 && prevCount <= 0) return;

  if (alreadyVoted) delete state.worthVotesMap[id];
  else state.worthVotesMap[id] = true;
  writeJson(STORAGE_KEYS.worthVotes, state.worthVotesMap);

  const nextCount = Math.max(0, prevCount + delta);
  const earnedStar = prevCount < 5 && nextCount >= 5;
  pulseDisplays([id]);

  const isCloudDoc = !disp.showcaseSeed && !String(id).startsWith("local_") && state.cloudEnabled && state.user && state.firebaseApi?.voteWorthTheDrive;
  if (isCloudDoc) {
    state.pendingCloudWorth[id] = (state.pendingCloudWorth[id] || 0) + delta;
    renderAll();
    try {
      await state.firebaseApi.voteWorthTheDrive(id, delta);
    } catch {
      state.pendingCloudWorth[id] = (state.pendingCloudWorth[id] || 0) - delta;
      if (alreadyVoted) state.worthVotesMap[id] = true;
      else delete state.worthVotesMap[id];
      writeJson(STORAGE_KEYS.worthVotes, state.worthVotesMap);
      renderAll();
      showToast("Could not sync rating right now.");
      return;
    }
  } else {
    state.worthLocalDeltas[id] = (Number(state.worthLocalDeltas[id]) || 0) + delta;
    writeJson(STORAGE_KEYS.worthLocalDeltas, state.worthLocalDeltas);
    broadcastLocalSync("worth");
    renderAll();
  }

  if (earnedStar) {
    showToast(`★ "${disp.title}" hit 5+ Worth the Drive votes and earned a Gold Star pin!`);
  } else if (delta > 0) {
    showToast(`🚗 Rated "${disp.title}" Worth the Drive!`);
  } else {
    showToast(`Removed Worth the Drive vote for "${disp.title}".`);
  }
}

async function toggleAcceptingCarolers(id, accepting) {
  const disp = allDisplays().find((x) => x.id === id);
  if (!disp) return;
  const uid = viewerUid();
  if (!canToggleCarolers(disp, uid, state.currentLocation)) {
    showToast("Homes are opt-in only by the homeowner or verified on-site.");
    openDetailModal(id);
    return;
  }
  pulseDisplays([id]);
  const msg = accepting ? `Accepting carolers enabled for ${disp.title}!` : `Accepting carolers turned off for ${disp.title}.`;

  const isCloudDoc = !disp.showcaseSeed && !String(id).startsWith("local_") && state.cloudEnabled && state.user && state.firebaseApi;
  if (isCloudDoc) {
    try {
      await state.firebaseApi.updateCarolers(disp, accepting);
      showToast(msg);
    } catch {
      showToast("Could not update caroler status.");
      openDetailModal(id);
    }
    return;
  }

  if (String(id).startsWith("local_")) {
    state.userLocalDisplays = state.userLocalDisplays.map((item) => {
      if (item.id !== id) return item;
      const nextApproaches = new Set(item.approachOptions || []);
      const nextTags = new Set(item.communityTags || []);
      if (accepting) nextApproaches.add("ACCEPTING_CAROLERS");
      else {
        nextApproaches.delete("ACCEPTING_CAROLERS");
        nextTags.delete("CAROLERS_WELCOME");
      }
      return {
        ...item,
        carolersOverride: accepting,
        approachOptions: Array.from(nextApproaches),
        communityTags: Array.from(nextTags),
      };
    });
    writeJson(STORAGE_KEYS.userDisplays, state.userLocalDisplays);
  } else {
    state.carolersOverrides[id] = accepting;
    writeJson(STORAGE_KEYS.carolersOverrides, state.carolersOverrides);
  }
  broadcastLocalSync("carolers");
  renderAll();
  showToast(msg);
}

async function reportDisplay(d) {
  closeDetailModal();
  openBugFixModal({ mode: "LOCATION", display: d });
}

// Form & Publishing
function canIncludeCarolersInForm() {
  const cat = document.getElementById("formCategory").value;
  if (cat === "DRIVE_BY_CHEER") return false; // Homes are opt-in only; Drive-By Cheers never list carolers
  return true;
}

function updateCarolerFormLockState() {
  const unlocked = canIncludeCarolersInForm();
  const appCb = document.getElementById("acceptingCarolersCb");
  const appLabel = document.getElementById("acceptingCarolersLabel");
  const tagCb = document.getElementById("carolersWelcomeCb");
  const tagLabel = document.getElementById("carolersWelcomeLabel");
  if (appCb) {
    appCb.disabled = !unlocked;
    if (!unlocked) appCb.checked = false;
  }
  appLabel?.classList.toggle("hidden", !unlocked);
  if (tagCb) {
    tagCb.disabled = !unlocked;
    if (!unlocked) tagCb.checked = false;
  }
  tagLabel?.classList.toggle("hidden", !unlocked);
  document.getElementById("carolerFormLockHint")?.classList.add("hidden");
  document.getElementById("carolerTagLockHint")?.classList.add("hidden");
}

function isEventCategoryValue(cat) {
  return ["BIG_DISPLAY", "TICKETED_ATTRACTION", "SANTA_ACTIVITY"].includes(cat);
}

function updateEventScheduleFieldsVisibility({ categoryChanged = false } = {}) {
  const cat = document.getElementById("formCategory")?.value || "NEIGHBORHOOD_HOME";
  const isEvent = isEventCategoryValue(cat);
  const box = document.getElementById("eventScheduleFields");
  if (box) box.classList.toggle("hidden", !isEvent);
  if (isEvent) {
    const startEl = document.getElementById("formStartDate");
    const endEl = document.getElementById("formEndDate");
    const def = defaultSeasonDates();
    if (startEl && !startEl.value) startEl.value = def.startDate;
    if (endEl && !endEl.value) endEl.value = def.endDate;
    if (categoryChanged) {
      const freeEl = document.getElementById("formIsFree");
      if (freeEl) freeEl.checked = cat !== "TICKETED_ATTRACTION";
    }
  }
}

function setFormRole(role) {
  const isCheer = role === "DRIVE_BY_CHEER";
  document.getElementById("roleHostBtn").classList.toggle("active", !isCheer);
  document.getElementById("roleCheerBtn").classList.toggle("active", isCheer);
  document.getElementById("driveByHelperNotice").classList.toggle("hidden", !isCheer);
  document.getElementById("formCategory").value = isCheer ? "DRIVE_BY_CHEER" : "NEIGHBORHOOD_HOME";
  document.getElementById("privacyHelperText").textContent = isCheer
    ? "Keep checked to drop a public street-only GPS pin (no house # needed)."
    : "Uncheck if you want your address hidden until you're ready to share.";
  const addrInput = document.getElementById("formAddress");
  const addrLabel = document.getElementById("formAddressLabel");
  if (addrInput) {
    addrInput.required = !isCheer;
    addrInput.placeholder = isCheer
      ? "Optional — tap 📍 My dot or Move Pin (street only, no house # needed)"
      : "e.g., 12447 Mandarin Rd, Jacksonville, FL";
  }
  if (addrLabel) {
    addrLabel.textContent = isCheer
      ? "Street / Cross Streets (optional if GPS pin set — no house # needed)"
      : "Street Address or Cross Streets *";
  }
  updateCarolerFormLockState();
  updateEventScheduleFieldsVisibility();
}

async function saveDisplayModel(model) {
  if (state.cloudEnabled && state.user && state.firebaseApi) {
    try {
      const savedId = await state.firebaseApi.saveDisplay(model);
      showToast("Saved & live on twinklemap.app!");
      return savedId;
    } catch (err) {
      showToast(err?.message || "Saved on this device; cloud sync paused.");
    }
  }
  const id = model.id || "local_disp_" + Math.random().toString(36).slice(2, 10);
  const full = { ...model, id };
  const idx = state.userLocalDisplays.findIndex((x) => x.id === id);
  if (idx >= 0) state.userLocalDisplays[idx] = full;
  else state.userLocalDisplays.push(full);
  writeJson(STORAGE_KEYS.userDisplays, state.userLocalDisplays);
  pulseDisplays([id]);
  broadcastLocalSync("display_saved");
  if (state.user || !state.cloudEnabled) {
    showToast("Saved & live on TwinkleMap!");
  }
  return id;
}

async function syncPendingLocalDisplays() {
  if (!state.cloudEnabled || !state.user || !state.firebaseApi) return;
  const pending = state.userLocalDisplays.filter((d) => String(d.id || "").startsWith("local_"));
  if (!pending.length) return;
  let syncedCount = 0;
  for (const localItem of [...pending]) {
    try {
      const localId = localItem.id;
      const copy = { ...localItem, ownerId: state.user.uid };
      delete copy.id;
      const newCloudId = await state.firebaseApi.saveDisplay(copy);
      const localPhotos = Array.isArray(state.localPhotosByDisplay[localId]) ? state.localPhotosByDisplay[localId] : [];
      for (const p of localPhotos) {
        try {
          await state.firebaseApi.uploadPhoto(
            newCloudId,
            (state.user.displayName || "Twinkle Explorer").trim().slice(0, 60),
            (p.caption || "").slice(0, 120),
            p.imageBase64 || p.posterBase64
          );
        } catch {
          // Keep going
        }
      }
      state.userLocalDisplays = state.userLocalDisplays.filter((x) => x.id !== localId);
      delete state.localPhotosByDisplay[localId];
      // Remap local ID to synced cloud ID inside active & saved drives
      state.driveStopIds = state.driveStopIds.map((id) => (id === localId ? newCloudId : id));
      state.selectedStopIds = state.selectedStopIds.map((id) => (id === localId ? newCloudId : id));
      state.savedDrives = state.savedDrives.map((drv) => ({
        ...drv,
        stopIds: (drv.stopIds || []).map((id) => (id === localId ? newCloudId : id)),
      }));
      syncedCount++;
    } catch (err) {
      console.warn("Pending display sync error:", err);
    }
  }
  if (syncedCount > 0) {
    writeJson(STORAGE_KEYS.userDisplays, state.userLocalDisplays);
    writeJson(STORAGE_KEYS.photos, state.localPhotosByDisplay);
    writeJson(STORAGE_KEYS.savedDrives, state.savedDrives);
    persistActiveDrive();
    renderAll();
    showToast(`Shared ${syncedCount} saved ${syncedCount === 1 ? "pin" : "pins"} live to TwinkleMap!`);
  }
}

async function deleteDisplay(id) {
  if (state.cloudEnabled && state.user && state.firebaseApi) {
    try {
      await state.firebaseApi.deleteDisplay(id);
    } catch {
      // Remove local mirror too
    }
  }
  state.userLocalDisplays = state.userLocalDisplays.filter((d) => d.id !== id);
  writeJson(STORAGE_KEYS.userDisplays, state.userLocalDisplays);
  broadcastLocalSync("display_deleted");
  renderAll();
  showToast("Listing deleted.");
}

function startEditingDisplay(id) {
  const d = allDisplays().find((x) => x.id === id);
  if (!d) return;
  state.editingDisplayId = d.id;
  state.formLatLng = { lat: d.latitude, lng: d.longitude };
  setFormRole(d.listingCategory === "DRIVE_BY_CHEER" ? "DRIVE_BY_CHEER" : "NEIGHBORHOOD_HOME");
  document.getElementById("formHeading").textContent = "Edit Listing";
  document.getElementById("cancelEditBtn").classList.remove("hidden");
  document.getElementById("formCategory").value = d.listingCategory;
  const sizeEl = document.getElementById("formDisplaySize");
  if (sizeEl) sizeEl.value = d.displaySize || "MEDIUM";
  const startEl = document.getElementById("formStartDate");
  if (startEl) startEl.value = d.startDate || "";
  const endEl = document.getElementById("formEndDate");
  if (endEl) endEl.value = d.endDate || "";
  const urlEl = document.getElementById("formEventUrl");
  if (urlEl) urlEl.value = d.eventUrl || d.bookingUrl || "";
  const freeEl = document.getElementById("formIsFree");
  if (freeEl) freeEl.checked = d.isFree !== undefined ? Boolean(d.isFree) : d.admissionType !== "PAID";
  document.getElementById("formTitle").value = d.title;
  document.getElementById("formAddress").value = d.addressLabel;
  document.getElementById("formNeighborhood").value = d.neighborhood || "";
  document.getElementById("formHours").value = d.hoursText || d.viewingHours || "5:30 PM – 10:00 PM";
  document.getElementById("formStyle").value = d.styleTag || "CLASSIC_WARM";
  document.getElementById("formRadio").value = d.radioFrequency || "";
  document.getElementById("formDescription").value = d.description || "";
  document.getElementById("formHostNote").value = d.hostNote || "";
  document.getElementById("noteCharCounter").textContent = `${(d.hostNote || "").length}/140`;
  document.getElementById("formOpenEve").checked = Boolean(d.openChristmasEve);
  document.getElementById("formOpenDay").checked = Boolean(d.openChristmasDay);
  document.getElementById("formShowPublicly").checked = Boolean(d.showLocationPublicly);
  const effApp = effectiveApproachOptions(d);
  const effTag = effectiveCommunityTags(d);
  document.querySelectorAll(".approach-cb").forEach((cb) => {
    cb.checked = effApp.includes(cb.value);
  });
  document.querySelectorAll(".tag-cb").forEach((cb) => {
    cb.checked = effTag.includes(cb.value);
  });
  updateCarolerFormLockState();
  updateEventScheduleFieldsVisibility();
  document.getElementById("formCoordStatus").textContent = `Pinned at ${d.latitude.toFixed(5)}, ${d.longitude.toFixed(5)}`;
  switchTab("add");
}

function setFormMediaPreview(mediaObj) {
  state.pendingFormMedia = mediaObj || null;
  state.pendingFormPhotoBase64 = mediaObj?.imageBase64 || null;
  const wrap = document.getElementById("formPhotoPreviewWrap");
  const img = document.getElementById("formPhotoPreview");
  const vid = document.getElementById("formVideoPreview");
  const lbl = document.getElementById("formMediaFileLabel");
  if (!mediaObj) {
    if (img) img.src = "";
    if (vid) {
      vid.pause?.();
      vid.removeAttribute("src");
    }
    img?.classList.remove("hidden");
    vid?.classList.add("hidden");
    lbl?.classList.add("hidden");
    wrap?.classList.add("hidden");
    return;
  }
  wrap?.classList.remove("hidden");
  if (mediaObj.mediaType === "video") {
    img?.classList.add("hidden");
    lbl?.classList.add("hidden");
    if (vid) {
      vid.src = mediaObj.previewUrl || photoDataUrlFromBase64(mediaObj.imageBase64);
      vid.classList.remove("hidden");
    }
  } else if (mediaObj.mediaType === "audio") {
    img?.classList.remove("hidden");
    vid?.classList.add("hidden");
    if (img) img.src = photoDataUrlFromBase64(mediaObj.posterBase64);
    if (lbl) {
      lbl.textContent = `🎵 ${mediaObj.fileName || "Audio"}`;
      lbl.classList.remove("hidden");
    }
  } else {
    vid?.classList.add("hidden");
    lbl?.classList.add("hidden");
    if (img) {
      img.src = mediaObj.previewUrl || photoDataUrlFromBase64(mediaObj.imageBase64);
      img.classList.remove("hidden");
    }
  }
}

function clearFormPhoto() {
  setFormMediaPreview(null);
}

function resetForm() {
  state.editingDisplayId = null;
  state.formLatLng = null;
  document.getElementById("formHeading").textContent = "Full Host & Display Form";
  document.getElementById("cancelEditBtn").classList.add("hidden");
  document.getElementById("displayForm").reset();
  const sizeEl = document.getElementById("formDisplaySize");
  if (sizeEl) sizeEl.value = "MEDIUM";
  const startEl = document.getElementById("formStartDate");
  if (startEl) startEl.value = "";
  const endEl = document.getElementById("formEndDate");
  if (endEl) endEl.value = "";
  const urlEl = document.getElementById("formEventUrl");
  if (urlEl) urlEl.value = "";
  const freeEl = document.getElementById("formIsFree");
  if (freeEl) freeEl.checked = true;
  clearFormPhoto();
  document.getElementById("noteCharCounter").textContent = "0/140";
  document.getElementById("formCoordStatus").textContent = "Enter address and click Locate, or tap My dot.";
  setFormRole("NEIGHBORHOOD_HOME");
}

function setMapMenuHidden(hidden) {
  state.mapMenuHidden = Boolean(hidden);
  const appEl = document.getElementById("app");
  appEl?.classList.toggle("map-menu-hidden", state.mapMenuHidden);
  const restoreBtn = document.getElementById("mapMenuRestoreBtn");
  restoreBtn?.classList.toggle("hidden", !state.mapMenuHidden);
  if (state.mapMenuHidden) {
    document.getElementById("lineMenuPopover")?.classList.add("hidden");
    document.getElementById("moreMenuPopover")?.classList.add("hidden");
    document.getElementById("lineMenuBtn")?.setAttribute("aria-expanded", "false");
    document.getElementById("moreMenuBtn")?.setAttribute("aria-expanded", "false");
  }
  if (map) {
    setTimeout(() => map.invalidateSize(), 260);
  }
}

function setSidebarCollapsed(collapsed) {
  state.sidebarCollapsed = Boolean(collapsed);
  const layout = document.querySelector(".explore-layout");
  layout?.classList.toggle("sidebar-collapsed", state.sidebarCollapsed);
  const btn = document.getElementById("desktopSidebarToggleBtn");
  if (btn) {
    btn.textContent = state.sidebarCollapsed ? "▶ List" : "◀ List";
  }
  if (map) {
    setTimeout(() => map.invalidateSize(), 260);
  }
}

function switchTab(tabName) {
  if (tabName !== "explore") {
    setMapMenuHidden(false);
  }
  document.querySelectorAll(".nav-btn").forEach((b) => b.classList.toggle("active", b.dataset.tab === tabName));
  document.getElementById("viewExplore").classList.toggle("active", tabName === "explore");
  document.getElementById("viewRoute").classList.toggle("active", tabName === "route");
  document.getElementById("viewAdd").classList.toggle("active", tabName === "add");
  document.getElementById("viewSaved").classList.toggle("active", tabName === "saved");
  if (tabName === "explore" && map) setTimeout(() => map.invalidateSize(), 60);
  if (tabName === "route") renderRoutePlanner();
  if (tabName === "saved") renderSavedTab();
}

function syncSearchUi() {
  const q = state.searchQuery || "";
  const sideInput = document.getElementById("searchInput");
  if (sideInput && sideInput.value !== q) sideInput.value = q;
  const mapInput = document.getElementById("mapSearchInput");
  if (mapInput && mapInput.value !== q) mapInput.value = q;
  document.getElementById("mapSearchClearBtn")?.classList.toggle("hidden", !q.trim());
  document.getElementById("mapSearchToggleBtn")?.classList.toggle("active-search", Boolean(q.trim()));
}

function renderMapSearchResults() {
  const overlay = document.getElementById("mapSearchOverlay");
  const resultsEl = document.getElementById("mapSearchResults");
  if (!overlay || !resultsEl || overlay.classList.contains("hidden")) return;
  const rawQ = state.searchQuery.trim();
  const totalCount = allDisplays().length;
  if (!rawQ) {
    resultsEl.innerHTML = `<p class="muted" style="margin:2px 4px;">Type a street, address, city, or display name across ${totalCount} displays.</p>`;
    return;
  }
  const matches = filteredDisplays();
  if (!matches.length) {
    resultsEl.innerHTML = `
      <div class="map-search-empty">
        <p class="muted" style="margin:0;">No displays on TwinkleMap match <strong>${escapeHtml(rawQ)}</strong> yet.</p>
        <button type="button" class="btn-sm btn-gold" id="mapSearchGeocodeBtn">&#128269; Jump map to &ldquo;${escapeHtml(rawQ)}&rdquo;</button>
      </div>`;
    document.getElementById("mapSearchGeocodeBtn")?.addEventListener("click", async () => {
      const btn = document.getElementById("mapSearchGeocodeBtn");
      if (btn) {
        btn.disabled = true;
        btn.textContent = "Looking up address...";
      }
      const hit = await geocodeOsm(rawQ);
      if (hit && map) {
        closeMapSearch();
        pauseFollowMyDot();
        state.searchQuery = "";
        syncSearchUi();
        renderAll();
        runProgrammaticMapMove(() => {
          map.setView([hit.lat, hit.lng], 16, { animate: true });
        });
        showToast(`Centered map on ${rawQ} — tap 📍 Drop a pin to add lights here!`);
      } else {
        if (btn) {
          btn.disabled = false;
          btn.textContent = `🔍 Jump map to "${rawQ}"`;
        }
        showToast("Address not found — try adding city & state.");
      }
    });
    return;
  }

  const uid = viewerUid();
  resultsEl.innerHTML = matches
    .slice(0, 6)
    .map((d) => {
      const addr = isLocationPublic(d, uid) ? d.addressLabel : "Address hidden by host";
      return `
        <button type="button" class="map-search-result-item" data-search-pick="${escapeHtml(d.id)}">
          <span class="map-search-result-meta">
            <span class="map-search-result-title">${escapeHtml(d.title)}</span>
            <span class="map-search-result-sub">${escapeHtml(d.neighborhood)} &bull; ${escapeHtml(addr)}</span>
          </span>
          <span class="badge badge-gold">View &rarr;</span>
        </button>`;
    })
    .join("");

  resultsEl.querySelectorAll("[data-search-pick]").forEach((btn) => {
    btn.addEventListener("click", () => {
      const disp = allDisplays().find((x) => x.id === btn.dataset.searchPick);
      if (!disp) return;
      closeMapSearch();
      if (map) {
        pauseFollowMyDot();
        runProgrammaticMapMove(() => {
          map.setView([disp.latitude, disp.longitude], 16, { animate: true });
        });
      }
      openDetailModal(disp.id);
    });
  });
}

function openMapSearch() {
  switchTab("explore");
  document.querySelector(".explore-layout")?.classList.remove("show-list");
  setMapMenuHidden(false);
  const overlay = document.getElementById("mapSearchOverlay");
  const panel = document.getElementById("mapPanel");
  const toggleBtn = document.getElementById("mapSearchToggleBtn");
  if (!overlay) return;
  overlay.classList.remove("hidden");
  panel?.classList.add("search-open");
  toggleBtn?.setAttribute("aria-expanded", "true");
  syncSearchUi();
  renderMapSearchResults();
  setTimeout(() => {
    document.getElementById("mapSearchInput")?.focus();
  }, 40);
}

function closeMapSearch() {
  document.getElementById("mapSearchOverlay")?.classList.add("hidden");
  document.getElementById("mapPanel")?.classList.remove("search-open");
  document.getElementById("mapSearchToggleBtn")?.setAttribute("aria-expanded", "false");
}

function renderAll() {
  syncSearchUi();
  renderChips();
  renderDisplaysList();
  renderFloatingBars();
  renderMapOverlays();
  renderMapSearchResults();
  if (state.activeDetailId && !document.getElementById("detailModal").classList.contains("hidden")) {
    const exists = allDisplays().some((d) => d.id === state.activeDetailId);
    if (exists) openDetailModal(state.activeDetailId);
  }
  if (document.getElementById("viewRoute").classList.contains("active")) renderRoutePlanner();
  if (document.getElementById("viewSaved").classList.contains("active")) renderSavedTab();
  updateHelpStatsAndAdminUi();
}

function attachShowcaseSnapshotStream(db, fsMod) {
  if (unsubscribeShowcaseStream) {
    unsubscribeShowcaseStream();
    unsubscribeShowcaseStream = null;
  }
  const q = fsMod.collection(db, "showcase_displays");
  let initialized = false;
  let prevById = new Map();

  unsubscribeShowcaseStream = fsMod.onSnapshot(
    q,
    (snap) => {
      const docs = snap.docs.map((docSnap) => {
        const data = docSnap.data();
        return sanitizeCuratedDisplayTags({
          ...data,
          id: docSnap.id,
          showcaseSeed: data.showcaseSeed !== false,
        });
      });
      const changedIds = [];
      let addedTitle = null;

      docs.forEach((docItem) => {
        ensureCloudPhotoSubscription(docItem.id);
        if (initialized) {
          const prev = prevById.get(docItem.id);
          if (!prev) {
            changedIds.push(docItem.id);
            if (!addedTitle) addedTitle = docItem.title;
          } else if (
            prev.title !== docItem.title ||
            prev.latitude !== docItem.latitude ||
            prev.longitude !== docItem.longitude ||
            prev.activeTonight !== docItem.activeTonight
          ) {
            changedIds.push(docItem.id);
          }
        }
      });

      state.cloudShowcaseDisplays = docs;
      prevById = new Map(docs.map((x) => [x.id, x]));
      if (initialized && changedIds.length) {
        pulseDisplays(changedIds);
        if (addedTitle) showToast(`✨ Live curated pin: "${addedTitle}" updated on TwinkleMap!`);
      }
      initialized = true;
      renderAll();
    },
    (err) => {
      console.warn("Showcase displays stream using bundled fallback:", err?.code || err?.message);
    }
  );
}

function attachPublicSnapshotStream(db, fsMod) {
  if (unsubscribePublicStream) {
    unsubscribePublicStream();
    unsubscribePublicStream = null;
  }
  const q = fsMod.query(fsMod.collection(db, "displays"), fsMod.where("visibility", "==", "PUBLIC"));
  let initialized = false;
  let prevById = new Map();

  unsubscribePublicStream = fsMod.onSnapshot(
    q,
    (snap) => {
      const docs = snap.docs.map((docSnap) => {
        const data = docSnap.data();
        return {
          id: docSnap.id,
          ...data,
          lastLitAtMs: data.lastLitAt?.toMillis ? data.lastLitAt.toMillis() : Number(data.lastLitAtMs) || 0,
          lastUnlitAtMs: data.lastUnlitAt?.toMillis ? data.lastUnlitAt.toMillis() : Number(data.lastUnlitAtMs) || 0,
        };
      });
      const changedIds = [];
      let addedTitle = null;
      let starredTitle = null;

      docs.forEach((docItem) => {
        ensureCloudPhotoSubscription(docItem.id);
        if (state.pendingCloudCheers[docItem.id]) {
          delete state.pendingCloudCheers[docItem.id];
        }
        if (state.pendingCloudWorth[docItem.id]) {
          delete state.pendingCloudWorth[docItem.id];
        }
        if (state.pendingCloudCheckIns[docItem.id]) {
          delete state.pendingCloudCheckIns[docItem.id];
        }
        if (initialized) {
          const prev = prevById.get(docItem.id);
          if (!prev) {
            changedIds.push(docItem.id);
            if (!addedTitle) addedTitle = docItem.title;
          } else {
            const wasStar = getCheerTier(Number(prev.cheerCount) || 0).isStar || (Number(prev.worthTheDriveCount) || 0) >= 5;
            const nowStar = getCheerTier(Number(docItem.cheerCount) || 0).isStar || (Number(docItem.worthTheDriveCount) || 0) >= 5;
            if (
              (Number(docItem.cheerCount) || 0) > (Number(prev.cheerCount) || 0) ||
              (Number(docItem.worthTheDriveCount) || 0) !== (Number(prev.worthTheDriveCount) || 0) ||
              (Number(docItem.lastLitAtMs) || 0) !== (Number(prev.lastLitAtMs) || 0) ||
              (Number(docItem.lastUnlitAtMs) || 0) !== (Number(prev.lastUnlitAtMs) || 0) ||
              prev.carolersOverride !== docItem.carolersOverride
            ) {
              changedIds.push(docItem.id);
              if (!wasStar && nowStar && !starredTitle) starredTitle = docItem.title;
            }
          }
        }
      });

      state.cloudDisplays = docs;
      prevById = new Map(docs.map((x) => [x.id, x]));
      if (initialized && changedIds.length) {
        pulseDisplays(changedIds);
        if (addedTitle) showToast(`✨ Live update: "${addedTitle}" added to TwinkleMap!`);
        else if (starredTitle) showToast(`★ "${starredTitle}" just turned into a Twinkle Star!`);
      }
      initialized = true;
      document.getElementById("modeStatusBadge").innerHTML = `<span class="live-dot"></span>Live Cloud Sync`;
      renderAll();
    },
    (err) => {
      console.warn("Firestore live stream awaiting sign-in:", err?.code || err?.message);
    }
  );
}

function buildFirestoreSafePayload(model, uid, fsMod, isUpdate) {
  const safeHours = String(model.hoursText || model.viewingHours || "5:30 PM – 10:00 PM").trim();
  const payload = {
    ownerId: uid,
    visibility: model.visibility || "PUBLIC",
    title: String(model.title || "Holiday Light Display").trim().slice(0, 80),
    addressLabel: String(model.addressLabel || "Public Street").trim().slice(0, 160),
    neighborhood: String(model.neighborhood || "Neighborhood").trim().slice(0, 60),
    latitude: Number(model.latitude),
    longitude: Number(model.longitude),
    description: String(model.description || "Community holiday light display.").trim().slice(0, 400),
    styleTag: model.styleTag || "CLASSIC_WARM",
    listingCategory: model.listingCategory || "DRIVE_BY_CHEER",
    listingType: effectiveListingType(model),
    displaySize: ["SMALL", "MEDIUM", "GRISWOLD"].includes(model.displaySize) ? model.displaySize : "MEDIUM",
    admissionType: model.admissionType || "FREE",
    isFree: model.isFree !== undefined ? Boolean(model.isFree) : model.admissionType !== "PAID",
    showLocationPublicly: Boolean(model.showLocationPublicly),
    approachOptions: Array.isArray(model.approachOptions) ? model.approachOptions.slice(0, 5) : ["VIEW_FROM_CAR"],
    openChristmasEve: Boolean(model.openChristmasEve),
    openChristmasDay: Boolean(model.openChristmasDay),
    communityTags: Array.isArray(model.communityTags) ? model.communityTags.slice(0, 8) : [],
    carolersOverride: Boolean(model.carolersOverride),
    viewingHours: (safeHours.length >= 3 ? safeHours : "5:30 PM – 10:00 PM").slice(0, 50),
    hoursText: (safeHours.length >= 1 ? safeHours : "5:30 PM – 10:00 PM").slice(0, 60),
    startHour24: Number.isFinite(model.startHour24) ? model.startHour24 : 17,
    endHour24: Number.isFinite(model.endHour24) ? model.endHour24 : 22,
    kidFriendly: model.kidFriendly !== false,
    walkThrough: Boolean(model.walkThrough),
    activeTonight: model.activeTonight !== false,
    photoPreset: model.photoPreset || "CLASSIC",
    updatedAt: fsMod.serverTimestamp(),
  };
  if (/^\d{4}-\d{2}-\d{2}$/.test(String(model.startDate || "").trim())) {
    payload.startDate = String(model.startDate).trim();
  }
  if (/^\d{4}-\d{2}-\d{2}$/.test(String(model.endDate || "").trim())) {
    payload.endDate = String(model.endDate).trim();
  }
  const cleanUrl = String(model.eventUrl || "").trim();
  if (/^https:\/\/.+/i.test(cleanUrl)) {
    payload.eventUrl = cleanUrl.slice(0, 200);
  }
  if (model.radioFrequency && String(model.radioFrequency).trim()) {
    payload.radioFrequency = String(model.radioFrequency).trim().slice(0, 20);
  }
  if (model.hostNote && String(model.hostNote).trim()) {
    payload.hostNote = String(model.hostNote).trim().slice(0, 140);
  }
  if (model.ticketPriceLabel && String(model.ticketPriceLabel).trim()) {
    payload.ticketPriceLabel = String(model.ticketPriceLabel).trim().slice(0, 40);
  }
  if (model.whatToExpect && String(model.whatToExpect).trim()) {
    payload.whatToExpect = String(model.whatToExpect).trim().slice(0, 260);
  }
  if (model.parkingTip && String(model.parkingTip).trim()) {
    payload.parkingTip = String(model.parkingTip).trim().slice(0, 160);
  }
  if (!isUpdate) {
    payload.cheerCount = 0;
    payload.worthTheDriveCount = 0;
    if (model.lastLitAtMs) {
      payload.lastLitAt = fsMod.serverTimestamp();
    }
    payload.createdAt = fsMod.serverTimestamp();
  } else {
    delete payload.ownerId;
  }
  return payload;
}

// Optional Firebase Web SDK loader
async function initOptionalFirebase() {
  if (!FIREBASE_WEB_CONFIG || !FIREBASE_WEB_CONFIG.apiKey) {
    document.getElementById("modeStatusBadge").innerHTML = `<span class="live-dot"></span>Live Tab Sync`;
    document.getElementById("authBtnLabel").textContent = "Guest Mode";
    return;
  }
  try {
    const { initializeApp } = await import("https://www.gstatic.com/firebasejs/11.0.1/firebase-app.js");
    const authMod = await import("https://www.gstatic.com/firebasejs/11.0.1/firebase-auth.js");
    const fsMod = await import("https://www.gstatic.com/firebasejs/11.0.1/firebase-firestore.js");

    const fbApp = initializeApp(FIREBASE_WEB_CONFIG);
    const auth = authMod.getAuth(fbApp);
    const db = fsMod.getFirestore(fbApp, FIRESTORE_DATABASE_ID);
    state.cloudEnabled = true;

    document.getElementById("modeStatusBadge").innerHTML = `<span class="live-dot"></span>Cloud Sync Ready`;
    const provider = new authMod.GoogleAuthProvider();

    state.firebaseApi = {
      signIn: () => authMod.signInWithPopup(auth, provider),
      signOut: () => authMod.signOut(auth),
      saveDisplay: async (model) => {
        const uid = auth.currentUser?.uid;
        if (!uid) throw new Error("Sign in with Google first.");
        const isExistingCloudDoc = Boolean(model.id && !String(model.id).startsWith("local_"));
        if (isExistingCloudDoc) {
          const payload = buildFirestoreSafePayload(model, uid, fsMod, true);
          await fsMod.updateDoc(fsMod.doc(db, "displays", model.id), payload);
          return model.id;
        }
        const payload = buildFirestoreSafePayload(model, uid, fsMod, false);
        const ref = await fsMod.addDoc(fsMod.collection(db, "displays"), payload);
        return ref.id;
      },
      movePinLocation: (id, lat, lng, addressLabel, neighborhood) =>
        fsMod.updateDoc(fsMod.doc(db, "displays", id), {
          latitude: Number(lat),
          longitude: Number(lng),
          addressLabel: String(addressLabel || "Public Street Spot").slice(0, 160),
          neighborhood: String(neighborhood || "Neighborhood").slice(0, 60),
          updatedAt: fsMod.serverTimestamp(),
        }),
      cheerDisplay: (id) =>
        fsMod.updateDoc(fsMod.doc(db, "displays", id), {
          cheerCount: fsMod.increment(1),
          updatedAt: fsMod.serverTimestamp(),
        }),
      checkInDisplay: (id, status) =>
        fsMod.updateDoc(fsMod.doc(db, "displays", id), {
          [status === "lit" ? "lastLitAt" : "lastUnlitAt"]: fsMod.serverTimestamp(),
          updatedAt: fsMod.serverTimestamp(),
        }),
      voteWorthTheDrive: (id, delta) =>
        fsMod.updateDoc(fsMod.doc(db, "displays", id), {
          worthTheDriveCount: fsMod.increment(delta >= 0 ? 1 : -1),
          updatedAt: fsMod.serverTimestamp(),
        }),
      updateCarolers: (disp, accepting) => {
        const uid = auth.currentUser?.uid;
        if (!uid) throw new Error("Sign in with Google first.");
        const updates = {
          carolersOverride: accepting,
          updatedAt: fsMod.serverTimestamp(),
        };
        if (disp.ownerId === uid) {
          const nextApp = effectiveApproachOptions(disp).filter((x) => x !== "ACCEPTING_CAROLERS");
          if (accepting) nextApp.push("ACCEPTING_CAROLERS");
          const nextTags = accepting
            ? effectiveCommunityTags(disp)
            : effectiveCommunityTags(disp).filter((x) => x !== "CAROLERS_WELCOME");
          updates.approachOptions = nextApp;
          updates.communityTags = nextTags;
        }
        return fsMod.updateDoc(fsMod.doc(db, "displays", disp.id), updates);
      },
      deleteDisplay: (id) => fsMod.deleteDoc(fsMod.doc(db, "displays", id)),
      subscribePhotos: (displayId, onUpdate) => {
        const col = fsMod.collection(db, "displays", displayId, "photos");
        const qPhotos = fsMod.query(col, fsMod.orderBy("createdAt", "desc"));
        return fsMod.onSnapshot(
          qPhotos,
          (snap) => {
            const list = snap.docs.map((docSnap) => {
              const data = docSnap.data();
              const ms = data.createdAt?.toMillis ? data.createdAt.toMillis() : 0;
              return { id: docSnap.id, ...data, createdAtMs: ms };
            });
            onUpdate(list);
          },
          () => {}
        );
      },
      uploadPhoto: async (displayId, uploaderName, caption, imageBase64) => {
        const uid = auth.currentUser?.uid;
        if (!uid) throw new Error("Sign in with Google first.");
        return fsMod.addDoc(fsMod.collection(db, "displays", displayId, "photos"), {
          displayId,
          uploaderId: uid,
          uploaderName,
          caption,
          imageBase64,
          createdAt: fsMod.serverTimestamp(),
        });
      },
      deletePhoto: (displayId, photoId) =>
        fsMod.deleteDoc(fsMod.doc(db, "displays", displayId, "photos", photoId)),
      addReport: (displayId, reason, details = "") => {
        const safeId = /^[a-zA-Z0-9_\-]+$/.test(String(displayId || "")) ? String(displayId).slice(0, 128) : "service_app";
        const safeReason = String(reason || "Feedback").trim().slice(0, 80);
        const finalReason = safeReason.length >= 3 ? safeReason : "Feedback";
        return fsMod.addDoc(fsMod.collection(db, "reports"), {
          displayId: safeId,
          reporterId: auth.currentUser.uid,
          reason: finalReason,
          details: String(details || "").trim().slice(0, 300),
          createdAt: fsMod.serverTimestamp(),
        });
      },
      saveRoute: (routeObj) => {
        const uid = auth.currentUser?.uid;
        if (!uid) throw new Error("Sign in with Google first.");
        return fsMod.addDoc(fsMod.collection(db, "users", uid, "saved_routes"), {
          userId: uid,
          name: String(routeObj.name || "Evening Light Drive").trim().slice(0, 80),
          stopIds: routeObj.stopIds.slice(0, 20),
          stopTitles: routeObj.stopTitles.slice(0, 20),
          roundTrip: Boolean(routeObj.roundTrip),
          totalDistanceMiles: Math.max(0, Math.min(500, Number(routeObj.totalDistanceMiles) || 0)),
          totalDriveMinutes: Math.max(0, Math.min(600, Math.round(Number(routeObj.totalDriveMinutes) || 0))),
          dwellMinutesPerStop: Math.max(0, Math.min(60, Math.round(Number(routeObj.dwellMinutesPerStop) || 10))),
          createdAt: fsMod.serverTimestamp(),
          updatedAt: fsMod.serverTimestamp(),
        });
      },
      seedShowcaseDisplays: async (items) => {
        if (!auth.currentUser || !isAdminUser(auth.currentUser.email)) {
          throw new Error("Admin sign-in required to import curated displays.");
        }
        if (!Array.isArray(items) || !items.length) {
          throw new Error("Provide a non-empty JSON array [...] of displays.");
        }
        const SHOWCASE_ALLOWED_KEYS = [
          "id", "ownerId", "visibility", "title", "addressLabel", "neighborhood",
          "latitude", "longitude", "description", "whatToExpect", "parkingTip",
          "styleTag", "listingCategory", "admissionType", "ticketPriceLabel",
          "bookingUrl", "radioFrequency", "viewingHours", "startHour24", "endHour24",
          "kidFriendly", "walkThrough", "activeTonight", "photoPreset", "photoUrl",
          "cheerCount", "worthTheDriveCount", "listingType", "displaySize",
          "startDate", "endDate", "hoursText", "isFree", "eventUrl",
          "showLocationPublicly", "approachOptions", "openChristmasEve",
          "openChristmasDay", "communityTags", "hostNote", "carolersOverride",
          "hostClaimed", "hostOptIn", "showcaseSeed"
        ];
        const VALID_STYLES = new Set(["MUSIC_SYNC", "CLASSIC_WARM", "WONDERLAND", "INFLATABLES", "INTERACTIVE"]);
        const VALID_CATS = new Set(["NEIGHBORHOOD_HOME", "DRIVE_BY_CHEER", "BIG_DISPLAY", "TICKETED_ATTRACTION", "SANTA_ACTIVITY"]);
        const VALID_ADM = new Set(["FREE", "PAID", "DONATION"]);
        const VALID_PRESETS = new Set(["MUSIC", "CLASSIC", "WONDERLAND", "NONE"]);
        const validationErrors = [];
        const dedupedMap = new Map();

        items.forEach((raw, idx) => {
          const rowPrefix = `Item #${idx + 1}`;
          if (!raw || typeof raw !== "object" || Array.isArray(raw)) {
            validationErrors.push(`${rowPrefix}: expected a JSON object.`);
            return;
          }
          const itemErrors = [];
          const id = typeof raw.id === "string" ? raw.id.trim() : "";
          const label = id ? `${rowPrefix} (${id})` : rowPrefix;
          if (!/^[a-zA-Z0-9_-]{1,128}$/.test(id)) {
            itemErrors.push(`invalid or missing id (letters, numbers, _ or - only)`);
          }
          const title = typeof raw.title === "string" ? raw.title.trim() : "";
          if (title.length < 3 || title.length > 120) {
            itemErrors.push(`title must be 3–120 characters`);
          }
          const addressLabel = typeof raw.addressLabel === "string" ? raw.addressLabel.trim() : "";
          if (addressLabel.length < 3 || addressLabel.length > 200) {
            itemErrors.push(`addressLabel must be 3–200 characters`);
          }
          if (typeof raw.latitude !== "number" || !Number.isFinite(raw.latitude) || raw.latitude < -90 || raw.latitude > 90) {
            itemErrors.push(`latitude must be a finite number between -90 and 90`);
          }
          if (typeof raw.longitude !== "number" || !Number.isFinite(raw.longitude) || raw.longitude < -180 || raw.longitude > 180) {
            itemErrors.push(`longitude must be a finite number between -180 and 180`);
          }
          if ("styleTag" in raw && raw.styleTag != null && !VALID_STYLES.has(raw.styleTag)) {
            itemErrors.push(`invalid styleTag "${raw.styleTag}"`);
          }
          if ("listingCategory" in raw && raw.listingCategory != null && !VALID_CATS.has(raw.listingCategory)) {
            itemErrors.push(`invalid listingCategory "${raw.listingCategory}"`);
          }
          if ("admissionType" in raw && raw.admissionType != null && !VALID_ADM.has(raw.admissionType)) {
            itemErrors.push(`invalid admissionType "${raw.admissionType}"`);
          }
          if ("photoPreset" in raw && raw.photoPreset != null && !VALID_PRESETS.has(raw.photoPreset)) {
            itemErrors.push(`invalid photoPreset "${raw.photoPreset}"`);
          }
          if ("startHour24" in raw && raw.startHour24 != null && (!Number.isInteger(raw.startHour24) || raw.startHour24 < 0 || raw.startHour24 > 23)) {
            itemErrors.push(`startHour24 must be an integer 0–23`);
          }
          if ("endHour24" in raw && raw.endHour24 != null && (!Number.isInteger(raw.endHour24) || raw.endHour24 < 0 || raw.endHour24 > 24)) {
            itemErrors.push(`endHour24 must be an integer 0–24`);
          }

          if (itemErrors.length) {
            validationErrors.push(`${label}: ${itemErrors.join("; ")}.`);
            return;
          }

          const clean = { id };
          for (const key of SHOWCASE_ALLOWED_KEYS) {
            if (key !== "id" && key in raw && raw[key] !== undefined) {
              clean[key] = raw[key];
            }
          }
          clean.ownerId = typeof clean.ownerId === "string" && clean.ownerId.trim() ? clean.ownerId.trim().slice(0, 128) : "community_showcase";
          clean.visibility = clean.visibility === "PRIVATE" ? "PRIVATE" : "PUBLIC";
          clean.title = title;
          clean.addressLabel = addressLabel;
          clean.neighborhood = (typeof clean.neighborhood === "string" && clean.neighborhood.trim().length >= 2)
            ? clean.neighborhood.trim().slice(0, 80)
            : (typeof raw.city === "string" && raw.city.trim().length >= 2 ? raw.city.trim().slice(0, 80) : "Neighborhood");
          clean.description = typeof clean.description === "string" ? clean.description.slice(0, 800) : "";
          clean.styleTag = clean.styleTag || "CLASSIC_WARM";
          clean.listingCategory = clean.listingCategory || "BIG_DISPLAY";
          clean.admissionType = clean.admissionType || "FREE";
          clean.viewingHours = (typeof clean.viewingHours === "string" && clean.viewingHours.trim().length >= 3)
            ? clean.viewingHours.trim().slice(0, 80)
            : "5:30 PM – 10:00 PM";
          clean.startHour24 = Number.isInteger(clean.startHour24) ? clean.startHour24 : 17;
          clean.endHour24 = Number.isInteger(clean.endHour24) ? clean.endHour24 : 22;
          clean.kidFriendly = typeof clean.kidFriendly === "boolean" ? clean.kidFriendly : true;
          clean.walkThrough = typeof clean.walkThrough === "boolean" ? clean.walkThrough : false;
          clean.activeTonight = typeof clean.activeTonight === "boolean" ? clean.activeTonight : true;
          clean.photoPreset = clean.photoPreset || "CLASSIC";
          clean.cheerCount = Number.isInteger(clean.cheerCount) && clean.cheerCount >= 0 ? clean.cheerCount : 0;
          clean.showLocationPublicly = typeof clean.showLocationPublicly === "boolean" ? clean.showLocationPublicly : true;
          clean.approachOptions = Array.isArray(clean.approachOptions) ? clean.approachOptions.slice(0, 5) : ["VIEW_FROM_CAR"];
          clean.openChristmasEve = Boolean(clean.openChristmasEve);
          clean.openChristmasDay = Boolean(clean.openChristmasDay);
          clean.communityTags = Array.isArray(clean.communityTags) ? clean.communityTags.slice(0, 8) : [];
          clean.showcaseSeed = typeof clean.showcaseSeed === "boolean" ? clean.showcaseSeed : true;

          if (clean.carolersOverride !== true && clean.carolersOverride !== false) {
            delete clean.carolersOverride;
          }
          const explicitlyHostOptedIn = clean.hostClaimed === true && clean.hostOptIn === true;
          if (!explicitlyHostOptedIn) {
            clean.communityTags = clean.communityTags.filter((t) => !isHostOptInOnlyTag(t));
            clean.approachOptions = clean.approachOptions.filter((a) => a !== "ACCEPTING_CAROLERS");
            if (clean.carolersOverride === true) {
              delete clean.carolersOverride;
            }
          }
          dedupedMap.set(id, clean);
        });

        if (validationErrors.length) {
          const batchErr = new Error(
            `Batch rejected (${validationErrors.length} error${validationErrors.length === 1 ? "" : "s"}). No pins were imported.`
          );
          batchErr.validationErrors = validationErrors;
          throw batchErr;
        }

        const deduped = Array.from(dedupedMap.values());
        if (!deduped.length) {
          throw new Error("No valid displays found to import.");
        }
        const existingSnap = await fsMod.getDocs(fsMod.collection(db, "showcase_displays"));
        const existingIds = new Set(existingSnap.docs.map((d) => d.id));
        const chunkSize = 400;
        for (let i = 0; i < deduped.length; i += chunkSize) {
          const slice = deduped.slice(i, i + chunkSize);
          const batch = fsMod.writeBatch(db);
          for (const item of slice) {
            const ref = fsMod.doc(db, "showcase_displays", item.id);
            const payload = {
              ...item,
              updatedAt: fsMod.serverTimestamp(),
              updatedBy: auth.currentUser.uid,
            };
            if (!existingIds.has(item.id)) {
              payload.createdAt = fsMod.serverTimestamp();
            }
            batch.set(ref, payload, { merge: true });
          }
          await batch.commit();
        }
        const afterSnap = await fsMod.getDocs(fsMod.collection(db, "showcase_displays"));
        return { imported: deduped.length, liveTotal: afterSnap.size };
      },
    };

    // Start live curated showcase stream + community public stream immediately
    attachShowcaseSnapshotStream(db, fsMod);
    attachPublicSnapshotStream(db, fsMod);

    authMod.onAuthStateChanged(auth, (user) => {
      state.user = user || null;
      document.getElementById("authBtnLabel").textContent = user ? (user.displayName?.split(" ")[0] || "Account") : "Google Sign-In";
      if (user) {
        if (!state.enteredApp && !state.manualWelcomeView) {
          enterApp();
        }
        attachShowcaseSnapshotStream(db, fsMod);
        attachPublicSnapshotStream(db, fsMod);
        syncPendingLocalDisplays();
        syncPendingReports();
      }
      renderAll();
    });
  } catch (err) {
    console.warn("Firebase web setup skipped:", err);
  }
}

// Tip Jar (PayPal + OnePay side-by-side)
function handleTipJarClick(provider) {
  const saved = readJson(STORAGE_KEYS.tipLinks, {});
  const customUrl = provider === "paypal" ? saved.paypalUrl : saved.onepayUrl;
  if (customUrl && /^https?:\/\//i.test(customUrl)) {
    window.open(customUrl, "_blank", "noopener");
    return;
  }
  const label = provider === "paypal" ? "PayPal (e.g. https://paypal.me/yourname)" : "OnePay link (e.g. https://onepay.com/...)";
  const entered = window.prompt(`Enter your ${label} to open and save it for this browser, or cancel:`, "");
  if (entered && /^https?:\/\//i.test(entered.trim())) {
    const clean = entered.trim();
    if (provider === "paypal") saved.paypalUrl = clean;
    else saved.onepayUrl = clean;
    writeJson(STORAGE_KEYS.tipLinks, saved);
    window.open(clean, "_blank", "noopener");
    showToast(`${provider === "paypal" ? "PayPal" : "OnePay"} tip link saved!`);
  } else if (entered !== null) {
    showToast("Thank you for wanting to tip TwinkleMap! Add your PayPal or OnePay link in config to go live.");
  }
}

function updateHelpStatsAndAdminUi() {
  const countEl = document.getElementById("helpLiveCountText");
  if (countEl) {
    const total = allDisplays().length;
    const curatedLive = state.cloudShowcaseDisplays.length;
    const communityLive = state.cloudDisplays.length;
    if (curatedLive > 0) {
      countEl.textContent = `${total} total displays live • ${curatedLive} curated in Firebase + ${communityLive} community spots.`;
    } else {
      countEl.textContent = `${total} total displays live • ${STARTER_DISPLAYS.length} bundled fallback spots + ${communityLive} community spots.`;
    }
  }
  const adminCard = document.getElementById("adminShowcaseSyncCard");
  if (adminCard) {
    adminCard.classList.toggle("hidden", !isAdminUser());
  }
  const statusEl = document.getElementById("adminShowcaseStatusText");
  if (statusEl && isAdminUser()) {
    statusEl.textContent = state.cloudShowcaseDisplays.length
      ? `${state.cloudShowcaseDisplays.length} curated pins currently live in Firestore showcase_displays. Re-running updates existing doc IDs without duplicating.`
      : `Ready to import ${STARTER_DISPLAYS.length} bundled curated pins into Firestore showcase_displays (same doc IDs overwrite cleanly).`;
  }
}

function renderAdminImportErrors(errors = []) {
  const box = document.getElementById("adminImportErrorBox");
  if (!box) return;
  if (!errors.length) {
    box.innerHTML = "";
    box.classList.add("hidden");
    return;
  }
  const itemsHtml = errors.slice(0, 12).map((e) => `<li>${escapeHtml(e)}</li>`).join("");
  const extra = errors.length > 12 ? `<li>...and ${errors.length - 12} more error(s).</li>` : "";
  box.innerHTML = `<strong>Batch rejected (${errors.length} error${errors.length === 1 ? "" : "s"}) — 0 pins imported:</strong><ul>${itemsHtml}${extra}</ul>`;
  box.classList.remove("hidden");
}

async function importStarterDisplaysToShowcase() {
  if (!isAdminUser()) {
    showToast("Sign in with the admin Google account first.");
    return;
  }
  if (!state.cloudEnabled || !state.firebaseApi?.seedShowcaseDisplays) {
    showToast("Firebase connection not ready yet.");
    return;
  }
  renderAdminImportErrors([]);
  const btn = document.getElementById("adminSeedShowcaseBtn");
  if (btn) {
    btn.disabled = true;
    btn.textContent = `Seeding ${STARTER_DISPLAYS.length} curated pins...`;
  }
  try {
    const { imported, liveTotal } = await state.firebaseApi.seedShowcaseDisplays(STARTER_DISPLAYS);
    updateHelpStatsAndAdminUi();
    const statusEl = document.getElementById("adminShowcaseStatusText");
    const msg = `Seeded ${imported}. Live showcase total: ${liveTotal}`;
    if (statusEl) statusEl.textContent = msg;
    showToast(msg);
  } catch (err) {
    showToast(err?.message || "Could not seed showcase_displays.");
  } finally {
    if (btn) {
      btn.disabled = false;
      btn.textContent = "Seed showcase_displays from bundled displays";
    }
  }
}

async function importJsonBatchToShowcase() {
  if (!isAdminUser()) {
    showToast("Sign in with the admin Google account first.");
    return;
  }
  if (!state.cloudEnabled || !state.firebaseApi?.seedShowcaseDisplays) {
    showToast("Firebase connection not ready yet.");
    return;
  }
  renderAdminImportErrors([]);
  const inputEl = document.getElementById("adminImportJsonInput");
  const rawText = (inputEl?.value || "").trim();
  if (!rawText) {
    renderAdminImportErrors(["Paste a JSON array [...] of curated pins first."]);
    showToast("Paste a JSON array of curated pins first.");
    return;
  }
  let parsed;
  try {
    parsed = JSON.parse(rawText);
  } catch (parseErr) {
    renderAdminImportErrors([`Invalid JSON syntax: ${parseErr?.message || "could not parse JSON"}`]);
    showToast("Invalid JSON. Fix syntax errors and retry.");
    return;
  }
  if (!Array.isArray(parsed) || !parsed.length) {
    renderAdminImportErrors(["JSON root must be a non-empty array [...] of display objects."]);
    showToast("JSON must be a non-empty array [...] of display objects.");
    return;
  }
  const btn = document.getElementById("adminImportJsonBtn");
  if (btn) {
    btn.disabled = true;
    btn.textContent = `Validating & importing ${parsed.length} pins...`;
  }
  try {
    const { imported, liveTotal } = await state.firebaseApi.seedShowcaseDisplays(parsed);
    if (inputEl) inputEl.value = "";
    renderAdminImportErrors([]);
    updateHelpStatsAndAdminUi();
    const statusEl = document.getElementById("adminShowcaseStatusText");
    const msg = `Imported ${imported} pins. Live total: ${liveTotal}`;
    if (statusEl) {
      statusEl.textContent = msg;
    }
    showToast(msg);
  } catch (err) {
    const errList = Array.isArray(err?.validationErrors) && err.validationErrors.length
      ? err.validationErrors
      : [err?.message || "Could not import JSON batch to Firebase."];
    renderAdminImportErrors(errList);
    showToast(err?.message || "Could not import JSON batch to Firebase.");
  } finally {
    if (btn) {
      btn.disabled = false;
      btn.textContent = "Upsert JSON Batch to Firebase";
    }
  }
}

function openHelpModal() {
  updateHelpStatsAndAdminUi();
  document.getElementById("helpModal")?.classList.remove("hidden");
}

function closeHelpModal() {
  document.getElementById("helpModal")?.classList.add("hidden");
}

// Community Feedback & Location Fix Form
const BUG_FIX_REASONS = {
  LOCATION: [
    "Wrong pin spot",
    "Lights dark / gone",
    "Wrong hours / info",
    "Photo / safety issue",
  ],
  SERVICE: [
    "GPS / blue dot issue",
    "Map / satellite view",
    "Route / cruise bug",
    "Camera / photo upload",
    "Suggestion / other",
  ],
};

function removeBugFixDraftMarker() {
  if (bugFixDraftMarker && map) {
    map.removeLayer(bugFixDraftMarker);
  }
  bugFixDraftMarker = null;
}

function placeBugFixDraftMarker(lat, lng) {
  state.bugSuggestedLatLng = { lat, lng };
  const hint = document.getElementById("bugPickCoordHint");
  if (hint) hint.textContent = `Spot set: ${lat.toFixed(5)}, ${lng.toFixed(5)} (drag to refine)`;
  if (!map || !window.L) return;
  if (!bugFixDraftMarker) {
    const icon = L.divIcon({
      className: "",
      html: `<div class="twinkle-fix-pin" title="Drag onto the house">&#128205;</div>`,
      iconSize: [38, 38],
      iconAnchor: [19, 19],
    });
    bugFixDraftMarker = L.marker([lat, lng], { icon, draggable: true, zIndexOffset: 920 }).addTo(map);
    bugFixDraftMarker.on("dragend", () => {
      const pos = bugFixDraftMarker.getLatLng();
      state.bugSuggestedLatLng = { lat: pos.lat, lng: pos.lng };
      const h = document.getElementById("bugPickCoordHint");
      if (h) h.textContent = `Spot set: ${pos.lat.toFixed(5)}, ${pos.lng.toFixed(5)}`;
    });
  } else {
    bugFixDraftMarker.setLatLng([lat, lng]);
  }
}

function updateBugFixCoordSummary() {
  const txt = document.getElementById("bugSuggestedCoordText");
  const clr = document.getElementById("bugClearCoordBtn");
  if (state.bugSuggestedLatLng) {
    if (txt) {
      txt.textContent = `Suggested spot attached: ${state.bugSuggestedLatLng.lat.toFixed(5)}, ${state.bugSuggestedLatLng.lng.toFixed(5)}`;
    }
    clr?.classList.remove("hidden");
  } else {
    if (txt) {
      txt.textContent = "Optional: capture a better pin spot so we can move it off the road or water.";
    }
    clr?.classList.add("hidden");
  }
}

function renderBugReasonChips() {
  const wrap = document.getElementById("bugReasonChips");
  if (!wrap) return;
  const list = BUG_FIX_REASONS[state.bugFixMode] || BUG_FIX_REASONS.LOCATION;
  if (!list.includes(state.bugSelectedReason)) {
    state.bugSelectedReason = list[0];
  }
  wrap.innerHTML = list
    .map(
      (r) =>
        `<button type="button" class="chip ${state.bugSelectedReason === r ? "active" : ""}" data-bug-reason="${escapeHtml(r)}">${escapeHtml(r)}</button>`
    )
    .join("");
  wrap.querySelectorAll("[data-bug-reason]").forEach((btn) => {
    btn.addEventListener("click", () => {
      state.bugSelectedReason = btn.dataset.bugReason;
      renderBugReasonChips();
    });
  });
}

function renderBugTargetSelect() {
  const sel = document.getElementById("bugTargetSelect");
  if (!sel) return;
  const list = allDisplays().slice().sort((a, b) => a.title.localeCompare(b.title));
  sel.innerHTML = list
    .map((d) => `<option value="${escapeHtml(d.id)}">${escapeHtml(d.title)} — ${escapeHtml(d.neighborhood)}</option>`)
    .join("");
  if (state.bugTargetDisplayId && list.some((d) => d.id === state.bugTargetDisplayId)) {
    sel.value = state.bugTargetDisplayId;
  } else if (list.length) {
    state.bugTargetDisplayId = list[0].id;
    sel.value = list[0].id;
  }
}

function serviceDiagnosticTag() {
  const mapMode = state.satelliteMap ? "Satellite" : state.nightMap ? "NightMap" : "LightMap";
  const gps = state.currentLocation ? "GPS ok" : "No GPS";
  return `${mapMode}, ${gps}`;
}

function renderRecentFixes() {
  const wrap = document.getElementById("recentFixesWrap");
  const listEl = document.getElementById("recentFixesList");
  if (!wrap || !listEl) return;
  const items = state.pendingReports.slice(0, 5);
  wrap.classList.toggle("hidden", items.length === 0);
  if (!items.length) return;
  listEl.innerHTML = items
    .map(
      (r) => `
      <div class="fix-history-item">
        <div>
          <strong>${escapeHtml(r.reason)}</strong>
          <div class="muted">${escapeHtml(r.targetTitle || "TwinkleMap Service")}${r.details ? ` — ${escapeHtml(r.details)}` : ""}</div>
        </div>
        <span class="badge ${r.synced ? "badge-green" : "badge-gold"}">${r.synced ? "Sent ✓" : "Saved"}</span>
      </div>`
    )
    .join("");
}

function setBugFixMode(mode) {
  state.bugFixMode = mode === "SERVICE" ? "SERVICE" : "LOCATION";
  const isService = state.bugFixMode === "SERVICE";
  document.getElementById("bugModeLocationBtn")?.classList.toggle("active", !isService);
  document.getElementById("bugModeServiceBtn")?.classList.toggle("active", isService);
  document.getElementById("bugLocationTargetBox")?.classList.toggle("hidden", isService);
  document.getElementById("bugPinNudgeBox")?.classList.toggle("hidden", isService);
  document.getElementById("hideSpotFromFixBtn")?.classList.toggle("hidden", isService);
  const ctxEl = document.getElementById("bugContextPreview");
  if (ctxEl) {
    ctxEl.textContent = `App context attached: ${serviceDiagnosticTag()}`;
    ctxEl.classList.toggle("hidden", !isService);
  }
  renderBugReasonChips();
}

function openBugFixModal({ mode = "LOCATION", display = null } = {}) {
  state.bugFixMode = mode === "SERVICE" ? "SERVICE" : "LOCATION";
  state.bugTargetDisplayId = display?.id || state.bugTargetDisplayId;
  state.bugSuggestedLatLng = null;
  const detailsEl = document.getElementById("bugDetailsInput");
  if (detailsEl) detailsEl.value = "";
  renderBugTargetSelect();
  setBugFixMode(state.bugFixMode);
  updateBugFixCoordSummary();
  renderRecentFixes();
  document.getElementById("bugFixModal")?.classList.remove("hidden");
}

function closeBugFixModal() {
  document.getElementById("bugFixModal")?.classList.add("hidden");
}

function startBugMapPick() {
  const target = allDisplays().find((x) => x.id === state.bugTargetDisplayId);
  const startLat = state.bugSuggestedLatLng?.lat ?? target?.latitude ?? state.currentLocation?.lat ?? DEFAULT_CENTER.lat;
  const startLng = state.bugSuggestedLatLng?.lng ?? target?.longitude ?? state.currentLocation?.lng ?? DEFAULT_CENTER.lng;
  state.bugPickOnMapActive = true;
  closeBugFixModal();
  switchTab("explore");
  document.getElementById("bugMapPickBar")?.classList.remove("hidden");
  document.getElementById("easyDropPinBtn")?.classList.add("hidden");
  placeBugFixDraftMarker(startLat, startLng);
  map?.setView([startLat, startLng], 18, { animate: true });
}

function stopBugMapPick(keepCoords) {
  state.bugPickOnMapActive = false;
  if (!keepCoords) state.bugSuggestedLatLng = null;
  removeBugFixDraftMarker();
  document.getElementById("bugMapPickBar")?.classList.add("hidden");
  if (!state.easyDropActive) {
    document.getElementById("easyDropPinBtn")?.classList.remove("hidden");
  }
  updateBugFixCoordSummary();
  document.getElementById("bugFixModal")?.classList.remove("hidden");
}

async function syncPendingReports() {
  if (!state.cloudEnabled || !state.user || !state.firebaseApi) return;
  const unsynced = state.pendingReports.filter((r) => !r.synced);
  if (!unsynced.length) return;
  let count = 0;
  for (const item of unsynced) {
    try {
      await state.firebaseApi.addReport(item.displayId, item.reason, item.details);
      item.synced = true;
      count++;
    } catch {
      // Keep queued
    }
  }
  if (count > 0) {
    writeJson(STORAGE_KEYS.reports, state.pendingReports);
    renderRecentFixes();
    showToast(`Synced ${count} saved feedback item${count === 1 ? "" : "s"}!`);
  }
}

async function submitBugFixFeedback() {
  const isService = state.bugFixMode === "SERVICE";
  const targetId = isService
    ? "service_app"
    : document.getElementById("bugTargetSelect")?.value || state.bugTargetDisplayId || "service_app";
  const targetDisplay = isService ? null : allDisplays().find((x) => x.id === targetId);
  const targetTitle = isService ? "TwinkleMap Service" : targetDisplay?.title || "Light Display";
  const rawNote = (document.getElementById("bugDetailsInput")?.value || "").trim();
  const reasonPrefix = isService ? "Service Feedback" : "Location Fix";
  const fullReason = `${reasonPrefix}: ${state.bugSelectedReason}`.slice(0, 80);

  const parts = [];
  if (state.bugSuggestedLatLng && !isService) {
    parts.push(`[Pin fix: ${state.bugSuggestedLatLng.lat.toFixed(5)},${state.bugSuggestedLatLng.lng.toFixed(5)}]`);
  }
  if (!isService && targetDisplay) {
    parts.push(`[${targetTitle.slice(0, 48)}]`);
  }
  if (rawNote) parts.push(rawNote);
  if (isService) parts.push(`[${serviceDiagnosticTag()}]`);
  const fullDetails = parts.join(" ").trim().slice(0, 300);

  let synced = false;
  if (state.cloudEnabled && state.user && state.firebaseApi) {
    try {
      await state.firebaseApi.addReport(targetId, fullReason, fullDetails);
      synced = true;
    } catch {
      synced = false;
    }
  }

  state.pendingReports = [
    {
      id: "rep_" + Date.now().toString(36),
      displayId: targetId,
      targetTitle,
      reason: fullReason,
      details: fullDetails,
      synced,
      createdAtMs: Date.now(),
    },
    ...state.pendingReports,
  ].slice(0, 20);
  writeJson(STORAGE_KEYS.reports, state.pendingReports);

  const detailsEl = document.getElementById("bugDetailsInput");
  if (detailsEl) detailsEl.value = "";
  state.bugSuggestedLatLng = null;
  updateBugFixCoordSummary();
  renderRecentFixes();

  if (synced) {
    showToast("Thanks! Sent straight to TwinkleMap crew ✨");
  } else if (state.cloudEnabled) {
    showToast("Feedback saved on this device! Sign in with Google to sync straight to Firebase.");
  } else {
    showToast("Feedback saved on this device!");
  }
}

// Move Pin Mode (Easy Drop, Full Form, and Post-Upload Pin Adjustment)
function removeMovePinDraftMarker() {
  if (movePinDraftMarker && map) {
    map.removeLayer(movePinDraftMarker);
  }
  movePinDraftMarker = null;
}

function updateMovePinCoordHint(lat, lng) {
  const hintEl = document.getElementById("movePinCoordHint");
  if (!hintEl) return;
  hintEl.textContent = `Spot: ${lat.toFixed(5)}, ${lng.toFixed(5)} • Drag pin or tap map, then Save Spot`;
}

function placeMovePinDraftMarker(lat, lng) {
  if (!state.movePinContext) return;
  state.movePinContext.lat = lat;
  state.movePinContext.lng = lng;
  updateMovePinCoordHint(lat, lng);
  if (!map || !window.L) return;
  removeMovePinDraftMarker();
  const icon = L.divIcon({
    className: "",
    html: `<div class="twinkle-draft-pin" title="Drag pin onto the lights">&#128205;</div>`,
    iconSize: [38, 38],
    iconAnchor: [19, 19],
  });
  movePinDraftMarker = L.marker([lat, lng], { icon, draggable: true, zIndexOffset: 960 }).addTo(map);
  movePinDraftMarker.on("dragend", () => {
    const pos = movePinDraftMarker.getLatLng();
    if (state.movePinContext) {
      state.movePinContext.lat = pos.lat;
      state.movePinContext.lng = pos.lng;
      updateMovePinCoordHint(pos.lat, pos.lng);
    }
  });
}

function restoreEasyDraftMarkerAt(lat, lng) {
  if (!map || !window.L) return;
  removeEasyDraftMarker();
  const icon = L.divIcon({
    className: "",
    html: `<div class="twinkle-draft-pin" title="Drag me onto the house">&#128205;</div>`,
    iconSize: [38, 38],
    iconAnchor: [19, 19],
  });
  easyDraftMarker = L.marker([lat, lng], { icon, draggable: true, zIndexOffset: 900 }).addTo(map);
  easyDraftMarker.on("dragend", () => {
    const pos = easyDraftMarker.getLatLng();
    state.easyLatLng = { lat: pos.lat, lng: pos.lng };
    refreshEasyPinGeocode(pos.lat, pos.lng);
  });
}

function startMovePinMode(ctx) {
  if (state.bugPickOnMapActive) {
    state.bugPickOnMapActive = false;
    removeBugFixDraftMarker();
    document.getElementById("bugMapPickBar")?.classList.add("hidden");
  }
  const startLat = ctx.lat ?? state.currentLocation?.lat ?? DEFAULT_CENTER.lat;
  const startLng = ctx.lng ?? state.currentLocation?.lng ?? DEFAULT_CENTER.lng;
  state.movePinContext = { ...ctx, lat: startLat, lng: startLng };

  if (ctx.type === "easy") {
    document.getElementById("easyPinSheet")?.classList.add("hidden");
    removeEasyDraftMarker();
  }
  switchTab("explore");
  document.querySelector(".explore-layout")?.classList.remove("show-list");
  const titleEl = document.getElementById("movePinBarTitle");
  if (titleEl) {
    titleEl.textContent =
      ctx.type === "display" && !ctx.canDirectSave
        ? "📍 Tap map or drag pin to suggest the exact spot"
        : "📍 Tap map or drag pin onto the exact lights";
  }
  document.getElementById("movePinMapBar")?.classList.remove("hidden");
  renderFloatingBars();
  placeMovePinDraftMarker(startLat, startLng);
  map?.setView([startLat, startLng], Math.max(map.getZoom(), 18), { animate: true });
  showToast("Tap the exact house/lights on the map or drag the gold pin, then tap Save Spot ✓");
}

function cancelMovePinMode() {
  const ctx = state.movePinContext;
  state.movePinContext = null;
  removeMovePinDraftMarker();
  document.getElementById("movePinMapBar")?.classList.add("hidden");
  renderFloatingBars();
  if (!ctx) return;
  if (ctx.type === "easy" && state.easyDropActive) {
    document.getElementById("easyPinSheet")?.classList.remove("hidden");
    if (state.easyLatLng) {
      restoreEasyDraftMarkerAt(state.easyLatLng.lat, state.easyLatLng.lng);
    }
  } else if (ctx.type === "form") {
    switchTab("add");
  } else if (ctx.type === "display" && ctx.displayId) {
    openDetailModal(ctx.displayId);
  }
}

async function confirmMovePinSpot() {
  const ctx = state.movePinContext;
  if (!ctx) return;
  const lat = ctx.lat;
  const lng = ctx.lng;
  state.movePinContext = null;
  removeMovePinDraftMarker();
  document.getElementById("movePinMapBar")?.classList.add("hidden");
  renderFloatingBars();

  if (ctx.type === "easy") {
    state.easyLatLng = { lat, lng };
    document.getElementById("easyPinSheet")?.classList.remove("hidden");
    restoreEasyDraftMarkerAt(lat, lng);
    if (map) {
      map.setView([lat, lng], Math.max(map.getZoom(), 18), { animate: true });
      setTimeout(() => map.panBy([0, 95], { animate: true }), 180);
    }
    refreshEasyPinGeocode(lat, lng);
    showToast("Pin moved! Tap Save this house ✨ when ready.");
    return;
  }

  if (ctx.type === "form") {
    state.formLatLng = { lat, lng };
    switchTab("add");
    document.getElementById("formCoordStatus").textContent = `Pinned on map: ${lat.toFixed(5)}, ${lng.toFixed(5)}`;
    updateCarolerFormLockState();
    const isCheer = ctx.streetOnly || document.getElementById("formCategory")?.value === "DRIVE_BY_CHEER";
    const rev = await reverseGeocodeOsm(lat, lng);
    if (rev) {
      const addrEl = document.getElementById("formAddress");
      const nbEl = document.getElementById("formNeighborhood");
      const titleEl = document.getElementById("formTitle");
      if (addrEl) addrEl.value = isCheer ? rev.streetOnly : rev.formatted;
      if (nbEl && !nbEl.value.trim()) nbEl.value = rev.neighborhood;
      if (titleEl && !titleEl.value.trim() && rev.road) {
        titleEl.value = `Lights on ${rev.road}`.slice(0, 80);
      }
    }
    showToast("📍 Pin moved on map!");
    return;
  }

  if (ctx.type === "display" && ctx.displayId) {
    const disp = allDisplays().find((x) => x.id === ctx.displayId);
    if (!disp) return;
    if (ctx.canDirectSave) {
      const rev = await reverseGeocodeOsm(lat, lng);
      const rawAddr = ctx.streetOnly
        ? rev?.streetOnly || disp.addressLabel || "Public Street Spot"
        : rev?.formatted || disp.addressLabel || `${lat.toFixed(5)}, ${lng.toFixed(5)}`;
      const safeAddr = (rawAddr.length >= 3 ? rawAddr : "Public Street Spot").slice(0, 160);
      const rawNb = rev?.neighborhood || disp.neighborhood || "Neighborhood";
      const safeNb = (rawNb.length >= 2 ? rawNb : "Neighborhood").slice(0, 60);

      const localIdx = state.userLocalDisplays.findIndex((x) => x.id === disp.id);
      if (localIdx >= 0) {
        state.userLocalDisplays[localIdx] = {
          ...state.userLocalDisplays[localIdx],
          latitude: lat,
          longitude: lng,
          addressLabel: safeAddr,
          neighborhood: safeNb,
        };
        writeJson(STORAGE_KEYS.userDisplays, state.userLocalDisplays);
      }

      const isCloud = !String(disp.id).startsWith("local_") && state.cloudEnabled && state.user && state.firebaseApi?.movePinLocation;
      if (isCloud) {
        try {
          await state.firebaseApi.movePinLocation(disp.id, lat, lng, safeAddr, safeNb);
          const cIdx = state.cloudDisplays.findIndex((x) => x.id === disp.id);
          if (cIdx >= 0) {
            state.cloudDisplays[cIdx] = {
              ...state.cloudDisplays[cIdx],
              latitude: lat,
              longitude: lng,
              addressLabel: safeAddr,
              neighborhood: safeNb,
            };
          }
        } catch {
          showToast("Saved spot locally; cloud update paused.");
        }
      }
      state.justUploadedDisplayId = null;
      broadcastLocalSync("pin_moved");
      renderAll();
      map?.setView([lat, lng], Math.max(map.getZoom(), 17), { animate: true });
      openDetailModal(disp.id);
      showToast("📍 Pin moved to the exact spot!");
      return;
    }

    // Non-owner community pin: submit exact Location Fix suggestion
    const fullReason = "Location Fix: Pin location inaccurate";
    const fullDetails = `[Pin fix: ${lat.toFixed(5)},${lng.toFixed(5)}] [${disp.title.slice(0, 48)}]`;
    let synced = false;
    if (state.cloudEnabled && state.user && state.firebaseApi) {
      try {
        await state.firebaseApi.addReport(disp.id, fullReason, fullDetails);
        synced = true;
      } catch {
        synced = false;
      }
    }
    state.pendingReports = [
      {
        id: "rep_" + Date.now().toString(36),
        displayId: disp.id,
        targetTitle: disp.title,
        reason: fullReason,
        details: fullDetails,
        synced,
        createdAtMs: Date.now(),
      },
      ...state.pendingReports,
    ].slice(0, 20);
    writeJson(STORAGE_KEYS.reports, state.pendingReports);
    renderRecentFixes();
    state.justUploadedDisplayId = null;
    openDetailModal(disp.id);
    showToast(synced ? "📍 Suggested pin move sent for review!" : "📍 Suggested pin move saved locally!");
  }
}

// In-Website Turn-by-Turn Navigation Engine (OSRM + Compass Fallback + Voice Cues)
function bearingCompass(lat1, lng1, lat2, lng2) {
  const toRad = (deg) => (deg * Math.PI) / 180;
  const y = Math.sin(toRad(lng2 - lng1)) * Math.cos(toRad(lat2));
  const x =
    Math.cos(toRad(lat1)) * Math.sin(toRad(lat2)) -
    Math.sin(toRad(lat1)) * Math.cos(toRad(lat2)) * Math.cos(toRad(lng2 - lng1));
  const deg = ((Math.atan2(y, x) * 180) / Math.PI + 360) % 360;
  const dirs = [
    { label: "north", icon: "⬆️" },
    { label: "northeast", icon: "↗️" },
    { label: "east", icon: "➡️" },
    { label: "southeast", icon: "↘️" },
    { label: "south", icon: "⬇️" },
    { label: "southwest", icon: "↙️" },
    { label: "west", icon: "⬅️" },
    { label: "northwest", icon: "↖️" },
  ];
  return dirs[Math.round(deg / 45) % 8];
}

function formatNavDistance(meters) {
  const m = Math.max(0, Number(meters) || 0);
  if (m < 55) return "Here";
  const feet = Math.round((m * 3.28084) / 50) * 50;
  if (feet < 1000) return `In ${Math.max(50, feet)} ft`;
  return `In ${(m / 1609.344).toFixed(1)} mi`;
}

function formatOsrmStep(step, stopTitle) {
  const m = step.maneuver || {};
  const t = m.type || "";
  const mod = m.modifier || "";
  const street = step.name ? ` onto ${step.name}` : "";
  let icon = "⬆️";
  let instruction = `Continue${step.name ? ` on ${step.name}` : ""}`;

  if (t === "arrive") {
    icon = "🏁";
    instruction = `Arrive at ${stopTitle}`;
  } else if (t === "depart") {
    icon = "⬆️";
    instruction = `Head ${mod || "forward"}${step.name ? ` on ${step.name}` : ""}`;
  } else if (t === "roundabout" || t === "rotary") {
    icon = "🔄";
    instruction = `Take roundabout${m.exit ? ` (exit ${m.exit})` : ""}${street}`;
  } else if (mod === "uturn") {
    icon = "↩️";
    instruction = `Make a U-turn${street}`;
  } else if (mod.includes("sharp left") || mod === "left") {
    icon = "⬅️";
    instruction = `Turn left${street}`;
  } else if (mod.includes("slight left")) {
    icon = "↖️";
    instruction = `Bear left${street}`;
  } else if (mod.includes("sharp right") || mod === "right") {
    icon = "➡️";
    instruction = `Turn right${street}`;
  } else if (mod.includes("slight right")) {
    icon = "↗️";
    instruction = `Bear right${street}`;
  } else if (t === "merge") {
    icon = "↗️";
    instruction = `Merge${street}`;
  }

  const loc = Array.isArray(m.location) && m.location.length >= 2 ? m.location : [0, 0];
  return {
    icon,
    instruction,
    lng: loc[0],
    lat: loc[1],
    meters: step.distance || 0,
  };
}

function speakNavCue(text) {
  if (!state.navVoiceEnabled || !text || typeof window.speechSynthesis === "undefined") return;
  try {
    window.speechSynthesis.cancel();
    const utter = new SpeechSynthesisUtterance(text);
    utter.rate = 1.0;
    utter.pitch = 1.0;
    window.speechSynthesis.speak(utter);
  } catch {
    // Ignore blocked TTS audio
  }
}

async function fetchOsrmRoute(originPt, destPt, stopTitle) {
  const ctrl = new AbortController();
  const timer = setTimeout(() => ctrl.abort(), 6500);
  try {
    const coords = `${originPt.lng},${originPt.lat};${destPt.lng},${destPt.lat}`;
    const url = `https://router.project-osrm.org/route/v1/driving/${coords}?overview=full&geometries=geojson&steps=true`;
    const res = await fetch(url, { signal: ctrl.signal });
    if (!res.ok) return null;
    const data = await res.json();
    const route = data?.routes?.[0];
    if (!route?.geometry?.coordinates?.length) return null;
    const polyline = route.geometry.coordinates.map(([lng, lat]) => [lat, lng]);
    const rawSteps = route.legs?.[0]?.steps || [];
    const steps = rawSteps.map((s) => formatOsrmStep(s, stopTitle));
    return {
      polyline,
      steps,
      distanceMeters: route.distance || 0,
      durationSec: route.duration || 0,
    };
  } catch {
    return null;
  } finally {
    clearTimeout(timer);
  }
}

function minDistanceToPolylineMeters(pt, coords) {
  if (!pt || !Array.isArray(coords) || !coords.length) return Infinity;
  if (coords.length === 1) return distanceMeters(pt.lat, pt.lng, coords[0][0], coords[0][1]);
  const cosLat = Math.cos((pt.lat * Math.PI) / 180) || 1;
  const metersPerDegLat = 111320;
  const metersPerDegLng = 111320 * cosLat;
  const px = pt.lng * metersPerDegLng;
  const py = pt.lat * metersPerDegLat;
  let minDistSq = Infinity;
  for (let i = 0; i < coords.length - 1; i++) {
    const ax = coords[i][1] * metersPerDegLng;
    const ay = coords[i][0] * metersPerDegLat;
    const bx = coords[i + 1][1] * metersPerDegLng;
    const by = coords[i + 1][0] * metersPerDegLat;
    const dx = bx - ax;
    const dy = by - ay;
    const lenSq = dx * dx + dy * dy;
    let t = lenSq > 0 ? ((px - ax) * dx + (py - ay) * dy) / lenSq : 0;
    if (t < 0) t = 0;
    else if (t > 1) t = 1;
    const projX = ax + t * dx;
    const projY = ay + t * dy;
    const dSq = (px - projX) ** 2 + (py - projY) ** 2;
    if (dSq < minDistSq) minDistSq = dSq;
  }
  return Math.sqrt(minDistSq);
}

function initialNavStepIndex(steps, originPt) {
  if (!Array.isArray(steps) || !steps.length) return 0;
  let idx = steps.length > 1 ? 1 : 0;
  if (originPt) {
    while (idx < steps.length - 1) {
      const s = steps[idx];
      if (s && s.lat && s.lng && distanceMeters(originPt.lat, originPt.lng, s.lat, s.lng) <= 25) {
        idx++;
      } else {
        break;
      }
    }
  }
  return idx;
}

function renderNavPolyline() {
  if (!navRouteLayer || !window.L) return;
  navRouteLayer.clearLayers();
  if (!state.navActive || state.navPolylineCoords.length < 2) return;
  L.polyline(state.navPolylineCoords, { color: "#082f49", weight: 9, opacity: 0.9 }).addTo(navRouteLayer);
  L.polyline(state.navPolylineCoords, { color: "#38bdf8", weight: 5, opacity: 0.96 }).addTo(navRouteLayer);
}

function updateNavHud(posPt = state.currentLocation) {
  const hud = document.getElementById("navHudBanner");
  if (!hud) return;
  if (!state.navActive) {
    hud.classList.add("hidden");
    return;
  }
  hud.classList.remove("hidden");
  const stop = state.navStops[state.navStopIdx];
  if (!stop) return;

  const arrived = state.navArrivedStopIdx === state.navStopIdx;
  const distToStopMeters = posPt
    ? haversineMiles(posPt.lat, posPt.lng, stop.latitude, stop.longitude) * 1609.344
    : null;
  const step = state.navSteps[state.navStepIdx];
  const distToStepMeters =
    posPt && step && step.lat && step.lng
      ? haversineMiles(posPt.lat, posPt.lng, step.lat, step.lng) * 1609.344
      : step?.meters ?? distToStopMeters;

  const iconEl = document.getElementById("navManeuverIcon");
  const distEl = document.getElementById("navTurnDistText");
  const instEl = document.getElementById("navInstructionText");
  const metaEl = document.getElementById("navMetaText");
  const nextBtn = document.getElementById("navNextStopBtn");
  const voiceBtn = document.getElementById("navVoiceToggleBtn");

  if (arrived) {
    if (iconEl) iconEl.textContent = "✨";
    if (distEl) distEl.textContent = "Arrived!";
    if (instEl) instEl.textContent = stop.title;
  } else if (step) {
    if (iconEl) iconEl.textContent = step.icon;
    if (distEl) distEl.textContent = distToStepMeters !== null ? formatNavDistance(distToStepMeters) : "Follow route";
    if (instEl) instEl.textContent = step.instruction;
  } else {
    if (iconEl) iconEl.textContent = "🧭";
    if (distEl) distEl.textContent = distToStopMeters !== null ? formatNavDistance(distToStopMeters) : "Ready";
    if (instEl) instEl.textContent = `Drive to ${stop.title}`;
  }

  const distMi = distToStopMeters !== null ? `${(distToStopMeters / 1609.344).toFixed(1)} mi away` : "";
  const radioBit = stop.radioFrequency ? ` • 📻 ${stop.radioFrequency}` : "";
  const addrBit = isLocationPublic(stop, viewerUid()) && stop.addressLabel ? ` • ${stop.addressLabel}` : "";
  if (metaEl) {
    metaEl.textContent = `Stop ${state.navStopIdx + 1}/${state.navStops.length}${distMi ? ` • ${distMi}` : ""}${radioBit}${addrBit}`;
  }
  if (nextBtn) {
    nextBtn.textContent = state.navStopIdx + 1 < state.navStops.length ? "Next Stop →" : "Finish Tour ✓";
  }
  if (voiceBtn) {
    voiceBtn.textContent = state.navVoiceEnabled ? "🔊 Voice On" : "🔇 Voice Off";
    voiceBtn.setAttribute("aria-pressed", String(state.navVoiceEnabled));
  }
}

async function rerouteCurrentNavLegFrom(pt) {
  const stop = state.navStops[state.navStopIdx];
  if (!state.navActive || !stop || !pt || state.navRerouting) return;
  state.navRerouting = true;
  state.navLastRerouteAt = Date.now();
  try {
    const destPt = { lat: stop.latitude, lng: stop.longitude };
    const osrm = await fetchOsrmRoute(pt, destPt, stop.title);
    if (!state.navActive || state.navStops[state.navStopIdx]?.id !== stop.id || !osrm) return;
    state.navPolylineCoords = osrm.polyline;
    state.navSteps = osrm.steps;
    state.navStepIdx = initialNavStepIndex(osrm.steps, pt);
    const activeStep = state.navSteps[state.navStepIdx];
    state.navMinDistToTarget =
      activeStep && activeStep.lat && activeStep.lng
        ? distanceMeters(pt.lat, pt.lng, activeStep.lat, activeStep.lng)
        : Infinity;
    state.navLastSpokenStep = state.navStepIdx;
    renderNavPolyline();
    updateNavHud(pt);
    if (activeStep) speakNavCue(activeStep.instruction);
  } finally {
    state.navRerouting = false;
  }
}

async function routeCurrentNavLeg() {
  const stop = state.navStops[state.navStopIdx];
  if (!stop) {
    stopInAppNavigation();
    return;
  }
  state.navSteps = [];
  state.navStepIdx = 0;
  state.navPolylineCoords = [];
  state.navLastSpokenStep = -1;
  state.navArrivedStopIdx = -1;
  state.navMinDistToTarget = Infinity;
  state.navLastRerouteAt = 0;
  state.navRerouting = false;
  renderNavPolyline();
  updateNavHud();

  const originPt = state.currentLocation || (map ? { lat: map.getCenter().lat, lng: map.getCenter().lng } : null);
  const destPt = { lat: stop.latitude, lng: stop.longitude };
  let hadOsrmSteps = false;

  if (originPt) {
    const osrm = await fetchOsrmRoute(originPt, destPt, stop.title);
    if (!state.navActive || state.navStops[state.navStopIdx]?.id !== stop.id) return;
    if (osrm) {
      hadOsrmSteps = true;
      state.navPolylineCoords = osrm.polyline;
      state.navSteps = osrm.steps;
      state.navStepIdx = initialNavStepIndex(osrm.steps, originPt);
    } else {
      const dir = bearingCompass(originPt.lat, originPt.lng, destPt.lat, destPt.lng);
      state.navPolylineCoords = [
        [originPt.lat, originPt.lng],
        [destPt.lat, destPt.lng],
      ];
      state.navSteps = [
        {
          icon: dir.icon,
          instruction: `Head ${dir.label} toward ${stop.title}`,
          lat: destPt.lat,
          lng: destPt.lng,
          meters: distanceMeters(originPt.lat, originPt.lng, destPt.lat, destPt.lng),
        },
      ];
      state.navStepIdx = 0;
    }
    const targetStep = state.navSteps[state.navStepIdx];
    if (targetStep && targetStep.lat && targetStep.lng) {
      state.navMinDistToTarget = distanceMeters(originPt.lat, originPt.lng, targetStep.lat, targetStep.lng);
    }
    renderNavPolyline();
    if (map && state.followMyDot && Date.now() > (state.userMapBrowsingUntil || 0)) {
      if (state.currentLocation) {
        runProgrammaticMapMove(() => {
          map.setView([state.currentLocation.lat, state.currentLocation.lng], 16, { animate: true });
        });
      } else if (state.navPolylineCoords.length >= 2) {
        runProgrammaticMapMove(() => {
          map.fitBounds(state.navPolylineCoords, { padding: [70, 70], maxZoom: 16 });
        });
      }
    }
  } else if (map && state.followMyDot && Date.now() > (state.userMapBrowsingUntil || 0)) {
    runProgrammaticMapMove(() => {
      map.setView([destPt.lat, destPt.lng], 16, { animate: true });
    });
  }

  updateNavHud();
  const activeStep = state.navSteps[state.navStepIdx];
  if (activeStep) {
    state.navLastSpokenStep = state.navStepIdx;
    if (hadOsrmSteps && state.navStepIdx === 1 && state.navSteps[0] && originPt) {
      const dMeters = distanceMeters(originPt.lat, originPt.lng, activeStep.lat, activeStep.lng);
      const distCue = dMeters >= 55 ? `, then ${formatNavDistance(dMeters).toLowerCase()}, ` : ", then ";
      speakNavCue(`${state.navSteps[0].instruction}${distCue}${activeStep.instruction}`);
    } else {
      speakNavCue(activeStep.instruction);
    }
  }
}

async function startInAppNavigation(rawStops, opts = {}) {
  const stops = (rawStops || []).filter(Boolean).slice(0, 15);
  if (!stops.length) {
    showToast("Select at least 1 stop to navigate.");
    return;
  }
  closeDetailModal();
  switchTab("explore");
  document.querySelector(".explore-layout")?.classList.remove("show-list");

  state.navActive = true;
  state.navStops = stops;
  state.navStopIdx = 0;
  state.navArrivedStopIdx = -1;
  state.userMapBrowsingUntil = 0;
  state.followMyDot = true;
  updateMyDotButton();
  startLiveBlueDotWatch();
  renderFloatingBars();

  if (!state.currentLocation && navigator.geolocation) {
    const gpsFix = await new Promise((resolve) => {
      const t = setTimeout(() => resolve(null), 2600);
      navigator.geolocation.getCurrentPosition(
        (pos) => {
          clearTimeout(t);
          resolve({ lat: pos.coords.latitude, lng: pos.coords.longitude });
        },
        () => {
          clearTimeout(t);
          resolve(null);
        },
        { enableHighAccuracy: true, timeout: 2500 }
      );
    });
    if (gpsFix) handleGpsUpdate(gpsFix.lat, gpsFix.lng, false);
  }

  await routeCurrentNavLeg();
  if (opts.roundTrip && stops.length > 1) {
    showToast(`🧭 Guiding ${stops.length} stops right inside TwinkleMap!`);
  } else {
    showToast(`🧭 Navigating to ${stops[0].title}`);
  }
}

function updateNavProgress(pt) {
  if (!state.navActive || !pt) return;
  const stop = state.navStops[state.navStopIdx];
  if (!stop) return;

  const distToStopMeters = distanceMeters(pt.lat, pt.lng, stop.latitude, stop.longitude);
  if (distToStopMeters <= 55 && state.navArrivedStopIdx !== state.navStopIdx) {
    state.navArrivedStopIdx = state.navStopIdx;
    const radioSpeech = stop.radioFrequency ? `. Tune radio to ${stop.radioFrequency}` : "";
    speakNavCue(`Arrived at ${stop.title}${radioSpeech}`);
    showToast(`✨ Arrived at ${stop.title}!`);
    updateNavHud(pt);
    return;
  }

  if (state.navSteps.length > 1 && state.navStepIdx < state.navSteps.length - 1) {
    while (state.navStepIdx < state.navSteps.length - 1) {
      const targetStep = state.navSteps[state.navStepIdx];
      const nextStep = state.navSteps[state.navStepIdx + 1];
      if (!targetStep || !targetStep.lat || !targetStep.lng) {
        state.navStepIdx++;
        state.navMinDistToTarget = Infinity;
        continue;
      }
      const distToTarget = distanceMeters(pt.lat, pt.lng, targetStep.lat, targetStep.lng);
      state.navMinDistToTarget = Math.min(state.navMinDistToTarget, distToTarget);
      const passedTarget =
        distToTarget <= 40 ||
        (state.navMinDistToTarget <= 95 && distToTarget > state.navMinDistToTarget + 35) ||
        (nextStep && nextStep.lat && nextStep.lng && distanceMeters(pt.lat, pt.lng, nextStep.lat, nextStep.lng) <= 45);
      if (passedTarget) {
        state.navStepIdx++;
        const nextTarget = state.navSteps[state.navStepIdx];
        state.navMinDistToTarget =
          nextTarget && nextTarget.lat && nextTarget.lng
            ? distanceMeters(pt.lat, pt.lng, nextTarget.lat, nextTarget.lng)
            : Infinity;
      } else {
        break;
      }
    }
  }

  if (state.navStepIdx !== state.navLastSpokenStep && state.navSteps[state.navStepIdx]) {
    state.navLastSpokenStep = state.navStepIdx;
    speakNavCue(state.navSteps[state.navStepIdx].instruction);
  }

  if (
    state.navPolylineCoords.length >= 2 &&
    !state.navRerouting &&
    Date.now() - state.navLastRerouteAt > 15000 &&
    minDistanceToPolylineMeters(pt, state.navPolylineCoords) > 160
  ) {
    rerouteCurrentNavLegFrom(pt);
  }

  updateNavHud(pt);
}

function advanceNavStop() {
  if (!state.navActive) return;
  if (state.navStopIdx + 1 >= state.navStops.length) {
    showToast("🎉 Holiday light tour complete!");
    stopInAppNavigation();
    return;
  }
  state.navStopIdx++;
  routeCurrentNavLeg();
}

function stopInAppNavigation() {
  state.navActive = false;
  state.navStops = [];
  state.navStopIdx = 0;
  state.navSteps = [];
  state.navStepIdx = 0;
  state.navPolylineCoords = [];
  state.navLastSpokenStep = -1;
  state.navArrivedStopIdx = -1;
  state.navMinDistToTarget = Infinity;
  state.navLastRerouteAt = 0;
  state.navRerouting = false;
  navRouteLayer?.clearLayers();
  try {
    window.speechSynthesis?.cancel();
  } catch {
    // Ignore
  }
  updateNavHud();
  updateMyDotButton();
  renderFloatingBars();
}

// Event Bindings & Boot
function wireEvents() {
  document.getElementById("entryEnterBtn")?.addEventListener("click", () => {
    enterApp();
  });

  document.getElementById("entrySignInBtn")?.addEventListener("click", async () => {
    const noticeEl = document.getElementById("entryAuthNotice");
    if (!state.cloudEnabled || !state.firebaseApi) {
      if (noticeEl) {
        noticeEl.textContent = "Google Sign-In activates once Firebase Web config is added. Tap \"Use as Guest (Browse Map Only)\" below to explore & drop pins right away!";
        noticeEl.classList.remove("hidden");
      }
      return;
    }
    try {
      await state.firebaseApi.signIn();
      enterApp();
    } catch (err) {
      if (noticeEl) {
        noticeEl.textContent = err?.message || "Google Sign-In was cancelled.";
        noticeEl.classList.remove("hidden");
      }
    }
  });

  // Twinkle icon morphs into ? for info/help modal
  document.getElementById("brandHomeBtn")?.addEventListener("click", openHelpModal);
  document.getElementById("closeHelpModalBtn")?.addEventListener("click", closeHelpModal);
  document.getElementById("helpModal")?.addEventListener("click", (e) => {
    if (e.target.id === "helpModal") closeHelpModal();
  });
  document.getElementById("helpShowWelcomeBtn")?.addEventListener("click", () => {
    closeHelpModal();
    state.manualWelcomeView = true;
    showEntryPage();
  });
  document.getElementById("helpShareLinkBtn")?.addEventListener("click", async () => {
    await navigator.clipboard?.writeText(APP_PUBLIC_URL);
    showToast(`Copied ${APP_PUBLIC_URL}!`);
  });
  document.getElementById("helpReportBugBtn")?.addEventListener("click", () => {
    closeHelpModal();
    openBugFixModal({ mode: "SERVICE" });
  });
  document.getElementById("savedFeedbackBtn")?.addEventListener("click", () => {
    openBugFixModal({ mode: "SERVICE" });
  });

  // Feedback & Location Fix Modal events
  document.getElementById("closeBugFixModalBtn")?.addEventListener("click", closeBugFixModal);
  document.getElementById("bugFixModal")?.addEventListener("click", (e) => {
    if (e.target.id === "bugFixModal") closeBugFixModal();
  });
  document.getElementById("bugModeLocationBtn")?.addEventListener("click", () => setBugFixMode("LOCATION"));
  document.getElementById("bugModeServiceBtn")?.addEventListener("click", () => setBugFixMode("SERVICE"));
  document.getElementById("bugTargetSelect")?.addEventListener("change", (e) => {
    state.bugTargetDisplayId = e.target.value;
    state.bugSuggestedLatLng = null;
    updateBugFixCoordSummary();
  });
  document.getElementById("bugPickOnMapBtn")?.addEventListener("click", startBugMapPick);
  document.getElementById("bugPickSatBtn")?.addEventListener("click", toggleSatelliteMode);
  document.getElementById("confirmBugPickBtn")?.addEventListener("click", () => stopBugMapPick(true));
  document.getElementById("cancelBugPickBtn")?.addEventListener("click", () => stopBugMapPick(false));
  document.getElementById("bugUseGpsBtn")?.addEventListener("click", () => {
    if (state.currentLocation) {
      state.bugSuggestedLatLng = { ...state.currentLocation };
      updateBugFixCoordSummary();
      showToast("Attached your current GPS spot!");
      return;
    }
    if (!navigator.geolocation) return showToast("GPS unavailable in this browser.");
    navigator.geolocation.getCurrentPosition(
      (pos) => {
        handleGpsUpdate(pos.coords.latitude, pos.coords.longitude, false);
        state.bugSuggestedLatLng = { lat: pos.coords.latitude, lng: pos.coords.longitude };
        updateBugFixCoordSummary();
        showToast("Attached your current GPS spot!");
      },
      () => showToast("Allow GPS access or use Tap Map to Nudge Pin.")
    );
  });
  document.getElementById("bugClearCoordBtn")?.addEventListener("click", () => {
    state.bugSuggestedLatLng = null;
    updateBugFixCoordSummary();
  });
  document.getElementById("submitBugFixBtn")?.addEventListener("click", submitBugFixFeedback);
  document.getElementById("hideSpotFromFixBtn")?.addEventListener("click", () => {
    const targetId = document.getElementById("bugTargetSelect")?.value || state.bugTargetDisplayId;
    const disp = allDisplays().find((x) => x.id === targetId);
    if (!disp) return;
    state.blockedIds.add(disp.id);
    writeJson(STORAGE_KEYS.blocked, Array.from(state.blockedIds));
    state.selectedStopIds = state.selectedStopIds.filter((x) => x !== disp.id);
    closeBugFixModal();
    renderAll();
    showToast(`Hid "${disp.title}" from your map. Show again anytime in My Lights.`);
  });
  document.getElementById("adminSeedShowcaseBtn")?.addEventListener("click", importStarterDisplaysToShowcase);
  document.getElementById("adminImportJsonBtn")?.addEventListener("click", importJsonBatchToShowcase);

  // Three-line (☰) & Three-dot (⋮) Topbar Menus + Collapsible Filters Drawer
  const closeTopMenus = () => {
    document.getElementById("lineMenuPopover")?.classList.add("hidden");
    document.getElementById("moreMenuPopover")?.classList.add("hidden");
    document.getElementById("lineMenuBtn")?.setAttribute("aria-expanded", "false");
    document.getElementById("moreMenuBtn")?.setAttribute("aria-expanded", "false");
  };

  const toggleTopMenu = (btnId, popId) => {
    const pop = document.getElementById(popId);
    const btn = document.getElementById(btnId);
    if (!pop || !btn) return;
    const willOpen = pop.classList.contains("hidden");
    closeTopMenus();
    if (willOpen) {
      pop.classList.remove("hidden");
      btn.setAttribute("aria-expanded", "true");
    }
  };

  document.getElementById("lineMenuBtn")?.addEventListener("click", (e) => {
    e.stopPropagation();
    toggleTopMenu("lineMenuBtn", "lineMenuPopover");
  });
  document.getElementById("moreMenuBtn")?.addEventListener("click", (e) => {
    e.stopPropagation();
    toggleTopMenu("moreMenuBtn", "moreMenuPopover");
  });
  document.addEventListener("click", (e) => {
    if (!e.target.closest?.(".menu-anchor")) closeTopMenus();
  });

  document.querySelectorAll("[data-menu-tab]").forEach((btn) => {
    btn.addEventListener("click", () => {
      closeTopMenus();
      switchTab(btn.dataset.menuTab);
    });
  });

  const toggleExtraFilters = () => {
    const drawer = document.getElementById("extraFiltersDrawer");
    const btn = document.getElementById("filterMenuToggleBtn");
    if (!drawer) return;
    const willOpen = drawer.classList.contains("hidden");
    drawer.classList.toggle("hidden", !willOpen);
    btn?.classList.toggle("active", willOpen);
    btn?.setAttribute("aria-expanded", willOpen ? "true" : "false");
  };
  document.getElementById("filterMenuToggleBtn")?.addEventListener("click", toggleExtraFilters);
  document.getElementById("menuToggleFiltersBtn")?.addEventListener("click", () => {
    closeTopMenus();
    switchTab("explore");
    document.querySelector(".explore-layout")?.classList.add("show-list");
    const drawer = document.getElementById("extraFiltersDrawer");
    if (drawer?.classList.contains("hidden")) toggleExtraFilters();
  });
  document.getElementById("menuSaveDriveBtn")?.addEventListener("click", () => {
    closeTopMenus();
    switchTab("explore");
    document.getElementById("cruiseChip")?.click();
  });
  document.getElementById("menuFeedbackBtn")?.addEventListener("click", () => {
    closeTopMenus();
    openBugFixModal({ mode: "SERVICE" });
  });
  document.getElementById("menuHelpBtn")?.addEventListener("click", () => {
    closeTopMenus();
    openHelpModal();
  });

  document.querySelectorAll(".nav-btn").forEach((btn) =>
    btn.addEventListener("click", () => {
      closeTopMenus();
      switchTab(btn.dataset.tab);
    })
  );

  const handleSearchInput = (val) => {
    state.searchQuery = val;
    syncSearchUi();
    renderDisplaysList();
    renderMapOverlays();
    renderMapSearchResults();
  };

  document.getElementById("searchInput")?.addEventListener("input", (e) => {
    handleSearchInput(e.target.value);
  });
  document.getElementById("mapSearchInput")?.addEventListener("input", (e) => {
    handleSearchInput(e.target.value);
  });
  document.getElementById("mapSearchInput")?.addEventListener("keydown", (e) => {
    if (e.key === "Escape") closeMapSearch();
  });
  document.getElementById("mapSearchToggleBtn")?.addEventListener("click", (e) => {
    e.stopPropagation();
    closeTopMenus();
    const overlay = document.getElementById("mapSearchOverlay");
    const onExplore = document.getElementById("viewExplore")?.classList.contains("active");
    const showingList = document.querySelector(".explore-layout")?.classList.contains("show-list");
    if (overlay && !overlay.classList.contains("hidden") && onExplore && !showingList) {
      closeMapSearch();
    } else {
      openMapSearch();
    }
  });
  document.getElementById("mapSearchClearBtn")?.addEventListener("click", () => {
    handleSearchInput("");
    document.getElementById("mapSearchInput")?.focus();
  });
  document.getElementById("mapSearchCloseBtn")?.addEventListener("click", closeMapSearch);

  document.getElementById("mapStyleBtn").addEventListener("click", () => {
    closeTopMenus();
    state.satelliteMap = false;
    state.nightMap = !state.nightMap;
    localStorage.setItem(STORAGE_KEYS.satelliteMap, "false");
    localStorage.setItem(STORAGE_KEYS.nightMap, String(state.nightMap));
    applyMapTiles();
  });

  document.getElementById("satelliteBtn")?.addEventListener("click", () => {
    closeTopMenus();
    toggleSatelliteMode();
  });
  document.getElementById("mapSatBtn")?.addEventListener("click", toggleSatelliteMode);
  document.getElementById("easySatToggleBtn")?.addEventListener("click", toggleSatelliteMode);

  document.getElementById("shareAppBtn").addEventListener("click", async () => {
    closeTopMenus();
    if (navigator.share) {
      try {
        await navigator.share({ title: "TwinkleMap", text: "Explore holiday lights near us on TwinkleMap!", url: APP_PUBLIC_URL });
        return;
      } catch {
        // Fallback to clipboard copy
      }
    }
    await navigator.clipboard?.writeText(APP_PUBLIC_URL);
    showToast(`Copied ${APP_PUBLIC_URL}!`);
  });

  document.getElementById("authBtn").addEventListener("click", async () => {
    closeTopMenus();
    if (!state.cloudEnabled || !state.firebaseApi) {
      showToast("Running in Local Mode (add firebase-config.js to sync Google Sign-In & Firestore).");
      return;
    }
    if (state.user) await state.firebaseApi.signOut();
    else await state.firebaseApi.signIn();
  });

  document.getElementById("syncPendingBtn")?.addEventListener("click", async () => {
    if (!state.cloudEnabled || !state.firebaseApi) {
      showToast("Add your Firebase Web config in firebase-config.js to sync pins across visitors.");
      return;
    }
    if (!state.user) {
      try {
        await state.firebaseApi.signIn();
      } catch {
        return;
      }
    }
    await syncPendingLocalDisplays();
  });

  // Mobile map/list toggle + Swipe-away menu & collapsible sidebar gestures
  const exploreLayout = document.querySelector(".explore-layout");
  document.getElementById("mobileShowListBtn").addEventListener("click", () => {
    setMapMenuHidden(false);
    exploreLayout.classList.add("show-list");
  });
  document.getElementById("mobileToggleMapBtn").addEventListener("click", () => {
    exploreLayout.classList.remove("show-list");
    if (map) setTimeout(() => map.invalidateSize(), 60);
  });

  document.getElementById("desktopSidebarToggleBtn")?.addEventListener("click", () => {
    setSidebarCollapsed(!state.sidebarCollapsed);
  });

  const restoreBtn = document.getElementById("mapMenuRestoreBtn");
  restoreBtn?.addEventListener("click", () => setMapMenuHidden(false));
  let restoreTouchY = null;
  restoreBtn?.addEventListener("touchstart", (e) => {
    restoreTouchY = e.touches?.[0]?.clientY ?? null;
  }, { passive: true });
  restoreBtn?.addEventListener("touchend", (e) => {
    const endY = e.changedTouches?.[0]?.clientY ?? null;
    if (restoreTouchY !== null && endY !== null && endY - restoreTouchY > 18) {
      setMapMenuHidden(false);
    }
    restoreTouchY = null;
  }, { passive: true });

  // Swipe up on the top bar to tuck the menu away while exploring the map
  const topbarEl = document.getElementById("appTopbar");
  let topbarTouchStart = null;
  topbarEl?.addEventListener("touchstart", (e) => {
    const t = e.touches?.[0];
    topbarTouchStart = t ? { x: t.clientX, y: t.clientY } : null;
  }, { passive: true });
  topbarEl?.addEventListener("touchend", (e) => {
    const t = e.changedTouches?.[0];
    if (!topbarTouchStart || !t) return;
    const dy = t.clientY - topbarTouchStart.y;
    const dx = Math.abs(t.clientX - topbarTouchStart.x);
    topbarTouchStart = null;
    if (dy < -26 && dy < -dx && document.getElementById("viewExplore")?.classList.contains("active")) {
      setMapMenuHidden(true);
    }
  }, { passive: true });

  // Swipe down near the top edge of the map to pull the menu back down
  const mapPanelEl = document.getElementById("mapPanel");
  let mapEdgeTouchY = null;
  mapPanelEl?.addEventListener("touchstart", (e) => {
    if (!state.mapMenuHidden) {
      mapEdgeTouchY = null;
      return;
    }
    const t = e.touches?.[0];
    const rect = mapPanelEl.getBoundingClientRect();
    mapEdgeTouchY = t && t.clientY - rect.top <= 64 ? t.clientY : null;
  }, { passive: true });
  mapPanelEl?.addEventListener("touchend", (e) => {
    if (mapEdgeTouchY === null) return;
    const t = e.changedTouches?.[0];
    const dy = t ? t.clientY - mapEdgeTouchY : 0;
    mapEdgeTouchY = null;
    if (dy > 28) setMapMenuHidden(false);
  }, { passive: true });

  // Swipe left on the sidebar list to return to full-screen map
  const sidebarEl = document.getElementById("sidebarPanel");
  let sideTouchStart = null;
  sidebarEl?.addEventListener("touchstart", (e) => {
    const t = e.touches?.[0];
    sideTouchStart = t ? { x: t.clientX, y: t.clientY } : null;
  }, { passive: true });
  sidebarEl?.addEventListener("touchend", (e) => {
    const t = e.changedTouches?.[0];
    if (!sideTouchStart || !t) return;
    const dx = t.clientX - sideTouchStart.x;
    const dy = Math.abs(t.clientY - sideTouchStart.y);
    sideTouchStart = null;
    if (dx < -55 && Math.abs(dx) > dy * 1.4) {
      if (window.innerWidth <= 860) {
        exploreLayout.classList.remove("show-list");
        if (map) setTimeout(() => map.invalidateSize(), 60);
      } else {
        setSidebarCollapsed(true);
      }
    }
  }, { passive: true });

  // Live Save My Drive toggle, save, pause/resume & clear
  const toggleLiveDrive = () => {
    state.cruiseTrailActive = !state.cruiseTrailActive;
    if (state.cruiseTrailActive) {
      startLiveBlueDotWatch();
      if (navigator.geolocation) {
        navigator.geolocation.getCurrentPosition(
          (pos) => handleGpsUpdate(pos.coords.latitude, pos.coords.longitude, false),
          () => {},
          { enableHighAccuracy: true, timeout: 6000 }
        );
      }
      showToast("🔴 Live Drive started! Tap 📍 Drop a pin to add houses in a row.");
    } else {
      showToast("Drive paused. Tap Save Drive ✨ to keep it!");
    }
    persistActiveDrive();
    renderAll();
  };

  document.getElementById("cruiseChip").addEventListener("click", toggleLiveDrive);
  document.getElementById("stopCruiseBtn").addEventListener("click", toggleLiveDrive);
  document.getElementById("clearTrailBtn").addEventListener("click", () => {
    state.cruiseTrail = [];
    state.driveStopIds = [];
    state.cruiseTrailActive = false;
    persistActiveDrive();
    renderAll();
    showToast("Cleared current drive.");
  });
  document.getElementById("saveDriveBtn")?.addEventListener("click", async () => {
    const stops = state.driveStopIds
      .map((id) => allDisplays().find((d) => d.id === id))
      .filter(Boolean);
    const trailMiles = computeTrailMiles(state.cruiseTrail);
    if (!stops.length && state.cruiseTrail.length < 2) {
      showToast("Drop at least 1 house or drive a bit first to save your drive!");
      return;
    }
    const defaultName = `Light Drive (${stops.length} ${stops.length === 1 ? "house" : "houses"})`;
    const entered = window.prompt("Name this drive:", defaultName);
    if (entered === null) return;
    const driveName = (entered.trim() || defaultName).slice(0, 80);

    // Downsample trail to keep storage compact
    const compactTrail = state.cruiseTrail.filter((_, idx, arr) => idx === 0 || idx === arr.length - 1 || idx % 2 === 0).slice(-120);
    let synced = false;
    if (state.cloudEnabled && state.user && state.firebaseApi && stops.length >= 2) {
      try {
        await state.firebaseApi.saveRoute({
          name: driveName,
          stopIds: stops.map((d) => d.id),
          stopTitles: stops.map((d) => d.title),
          roundTrip: state.roundTrip,
          totalDistanceMiles: trailMiles || 1.0,
          totalDriveMinutes: Math.max(5, Math.round((trailMiles || 1.0) * 3.5)),
          dwellMinutesPerStop: state.dwellMinutes,
        });
        synced = true;
      } catch {
        synced = false;
      }
    }

    const driveRecord = {
      id: "drv_" + Date.now().toString(36),
      name: driveName,
      stopIds: stops.map((d) => d.id),
      trail: compactTrail,
      miles: trailMiles,
      synced,
      createdAtMs: Date.now(),
    };
    state.savedDrives = [driveRecord, ...state.savedDrives].slice(0, 20);
    writeJson(STORAGE_KEYS.savedDrives, state.savedDrives);

    if (stops.length) {
      state.activeNamedCruiseId = null;
      state.selectedStopIds = stops.slice(0, 15).map((d) => d.id);
    }
    state.cruiseTrailActive = false;
    state.driveStopIds = [];
    persistActiveDrive();
    renderAll();
    showToast(`Saved "${driveName}"! View or export it anytime in Route.`);
  });
  document.getElementById("multiSelectChip").addEventListener("click", () => {
    state.multiSelectMode = !state.multiSelectMode;
    renderAll();
  });

  // "📍 My dot" / "📍 Recenter" button — engages follow & recenters; touching/dragging/zooming pauses follow
  document.getElementById("locateMeBtn").addEventListener("click", () => {
    if (!navigator.geolocation) return showToast("GPS unavailable in this browser.");
    state.userMapBrowsingUntil = 0;
    state.followMyDot = true;
    updateMyDotButton();
    startLiveBlueDotWatch();
    if (state.currentLocation && map) {
      runProgrammaticMapMove(() => {
        map.setView([state.currentLocation.lat, state.currentLocation.lng], Math.max(map.getZoom(), 16), { animate: true });
      });
    }
    navigator.geolocation.getCurrentPosition(
      (pos) => handleGpsUpdate(pos.coords.latitude, pos.coords.longitude, true),
      () => showToast("Allow location access to see your live blue dot."),
      { enableHighAccuracy: true, timeout: 8000 }
    );
  });

  const toggleWorthFilter = () => {
    state.activeFilter = state.activeFilter === "WORTH_DRIVE" ? "ALL" : "WORTH_DRIVE";
    renderAll();
    if (state.activeFilter === "WORTH_DRIVE") {
      showToast("⭐ Showing Top Rated (3+ Worth the Drive) spots!");
    }
  };
  document.getElementById("topRatedChip")?.addEventListener("click", toggleWorthFilter);
  document.getElementById("mapWorthFilterBtn")?.addEventListener("click", toggleWorthFilter);

  // Drive-By Cheer Safety & Privacy Modal + 3-Tap Easy Pin Drop Events
  const closeSafetyModal = () => {
    state.pendingSafetyCallback = null;
    document.getElementById("driveBySafetyModal")?.classList.add("hidden");
  };
  document.getElementById("safetyCancelBtn")?.addEventListener("click", closeSafetyModal);
  document.getElementById("driveBySafetyModal")?.addEventListener("click", (e) => {
    if (e.target.id === "driveBySafetyModal") closeSafetyModal();
  });
  document.getElementById("safetyConfirmBtn")?.addEventListener("click", () => {
    try {
      sessionStorage.setItem("twinkle_safety_ack", "1");
      if (document.getElementById("safetySkipTonightCb")?.checked) {
        localStorage.setItem(`twinkle_safety_ack_${todayYmd()}`, "1");
      }
    } catch {
      // Ignore storage limits
    }
    const cb = state.pendingSafetyCallback;
    closeSafetyModal();
    if (typeof cb === "function") cb();
  });

  document.getElementById("easyDropPinBtn")?.addEventListener("click", () => {
    requireDriveBySafetyCheck(startEasyPinDrop);
  });
  document.getElementById("easyPinCancelBtn")?.addEventListener("click", closeEasyPinDrop);
  document.getElementById("easyStreetOnlyCb")?.addEventListener("change", (e) => {
    state.easyStreetOnly = Boolean(e.target.checked);
    updateEasyDisplayedAddress();
  });
  document.getElementById("easyAddMediaBtn")?.addEventListener("click", () => openMediaPicker({ type: "easy" }));
  document.getElementById("easyChangeMediaBtn")?.addEventListener("click", () => openMediaPicker({ type: "easy" }));
  document.getElementById("easyRemovePhotoBtn")?.addEventListener("click", clearEasyPinPhoto);
  const triggerEasyMovePin = () => {
    startMovePinMode({
      type: "easy",
      lat: state.easyLatLng?.lat,
      lng: state.easyLatLng?.lng,
      streetOnly: state.easyStreetOnly,
    });
  };
  document.getElementById("easyMovePinBtn")?.addEventListener("click", triggerEasyMovePin);

  document.getElementById("movePinSatBtn")?.addEventListener("click", toggleSatelliteMode);
  document.getElementById("confirmMovePinBtn")?.addEventListener("click", confirmMovePinSpot);
  document.getElementById("cancelMovePinBtn")?.addEventListener("click", cancelMovePinMode);

  // In-Website Turn-by-Turn Navigation Events
  const startActiveRouteNavigation = () => {
    const route = computeRoute();
    if (!route?.ordered?.length) {
      showToast("Pick at least 1 stop to navigate.");
      return;
    }
    startInAppNavigation(route.ordered, { roundTrip: state.roundTrip });
  };
  document.getElementById("floatingNavRouteBtn")?.addEventListener("click", startActiveRouteNavigation);
  document.getElementById("startInAppNavBtn")?.addEventListener("click", startActiveRouteNavigation);
  document.getElementById("navVoiceToggleBtn")?.addEventListener("click", () => {
    state.navVoiceEnabled = !state.navVoiceEnabled;
    if (!state.navVoiceEnabled) {
      try {
        window.speechSynthesis?.cancel();
      } catch {
        // Ignore
      }
    } else if (state.navSteps[state.navStepIdx]) {
      speakNavCue(state.navSteps[state.navStepIdx].instruction);
    }
    updateNavHud();
  });
  document.getElementById("navOpenSpotBtn")?.addEventListener("click", () => {
    const stop = state.navStops[state.navStopIdx];
    if (stop) openDetailModal(stop.id);
  });
  document.getElementById("navNextStopBtn")?.addEventListener("click", advanceNavStop);
  document.getElementById("navStopBtn")?.addEventListener("click", stopInAppNavigation);

  document.querySelectorAll("[data-easy-size]").forEach((btn) => {
    btn.addEventListener("click", () => {
      state.easyDisplaySize = btn.dataset.easySize || "MEDIUM";
      document.querySelectorAll("[data-easy-size]").forEach((el) => {
        el.classList.toggle("active", el.dataset.easySize === state.easyDisplaySize);
      });
    });
  });
  document.getElementById("easyPinSaveBtn")?.addEventListener("click", saveEasyPinHouse);
  document.getElementById("easyToFullFormBtn")?.addEventListener("click", () => {
    const latLng = state.easyLatLng;
    const addr = state.easyAddress;
    const nb = state.easyNeighborhood;
    const carriedSize = state.easyDisplaySize || "MEDIUM";
    const typedName = document.getElementById("easyPinNameInput")?.value.trim() || state.easySuggestedTitle;
    const carriedMedia = state.easyMedia || (state.easyPhotoBase64 ? { mediaType: "image", imageBase64: state.easyPhotoBase64, posterBase64: state.easyPhotoBase64 } : null);
    closeEasyPinDrop();
    resetForm();
    setFormRole("DRIVE_BY_CHEER");
    const sizeEl = document.getElementById("formDisplaySize");
    if (sizeEl) sizeEl.value = carriedSize;
    if (latLng) {
      state.formLatLng = { ...latLng };
      document.getElementById("formCoordStatus").textContent = `Pinned at ${latLng.lat.toFixed(5)}, ${latLng.lng.toFixed(5)}`;
    }
    if (addr) document.getElementById("formAddress").value = addr;
    if (nb) document.getElementById("formNeighborhood").value = nb;
    if (typedName) document.getElementById("formTitle").value = typedName;
    if (carriedMedia) setFormMediaPreview(carriedMedia);
    switchTab("add");
  });

  document.getElementById("openRouteTabBtn").addEventListener("click", () => switchTab("route"));

  // Route Planner controls
  document.getElementById("optAutoOptimize").addEventListener("change", (e) => {
    state.autoOptimize = e.target.checked;
    renderAll();
  });
  document.getElementById("optRoundTrip").addEventListener("change", (e) => {
    state.roundTrip = e.target.checked;
    renderAll();
  });
  document.getElementById("optStartMyLocation").addEventListener("change", (e) => {
    state.startAtCurrentLocation = e.target.checked;
    if (e.target.checked && !state.currentLocation && navigator.geolocation) {
      navigator.geolocation.getCurrentPosition((pos) => {
        handleGpsUpdate(pos.coords.latitude, pos.coords.longitude, false);
        renderAll();
      });
    } else {
      renderAll();
    }
  });
  document.getElementById("dwellSlider").addEventListener("input", (e) => {
    state.dwellMinutes = Number(e.target.value);
    document.getElementById("dwellValueLabel").textContent = `${state.dwellMinutes} min`;
    renderAll();
  });
  document.getElementById("quickTourBtn").addEventListener("click", () => {
    state.activeNamedCruiseId = null;
    const anchor = state.currentLocation || DEFAULT_CENTER;
    const picks = allDisplays()
      .slice()
      .sort((a, b) => haversineMiles(anchor.lat, anchor.lng, a.latitude, a.longitude) - haversineMiles(anchor.lat, anchor.lng, b.latitude, b.longitude))
      .slice(0, 4)
      .map((d) => d.id);
    state.selectedStopIds = picks;
    renderAll();
    showToast(`Added ${picks.length} nearest stops!`);
  });
  document.getElementById("clearRouteBtn").addEventListener("click", () => {
    state.activeNamedCruiseId = null;
    state.selectedStopIds = [];
    renderAll();
  });

  // Full Form listeners
  document.getElementById("roleHostBtn").addEventListener("click", () => setFormRole("NEIGHBORHOOD_HOME"));
  document.getElementById("roleCheerBtn").addEventListener("click", () => {
    requireDriveBySafetyCheck(() => setFormRole("DRIVE_BY_CHEER"));
  });
  document.getElementById("formCategory").addEventListener("change", (e) => {
    if (e.target.value === "DRIVE_BY_CHEER" && !state.editingDisplayId && !hasDriveBySafetyAck()) {
      e.target.value = "NEIGHBORHOOD_HOME";
      requireDriveBySafetyCheck(() => setFormRole("DRIVE_BY_CHEER"));
      return;
    }
    if (e.target.value === "DRIVE_BY_CHEER") {
      setFormRole("DRIVE_BY_CHEER");
    } else {
      updateCarolerFormLockState();
      updateEventScheduleFieldsVisibility({ categoryChanged: true });
    }
  });
  document.getElementById("cancelEditBtn").addEventListener("click", resetForm);
  document.getElementById("formHostNote").addEventListener("input", (e) => {
    document.getElementById("noteCharCounter").textContent = `${e.target.value.length}/140`;
  });
  document.getElementById("geocodeAddressBtn").addEventListener("click", async () => {
    const addr = document.getElementById("formAddress").value.trim();
    if (!addr) return showToast("Enter an address first.");
    const hit = await geocodeOsm(addr);
    if (!hit) return showToast("Address not found — try adding city/state.");
    state.formLatLng = { lat: hit.lat, lng: hit.lng };
    document.getElementById("formCoordStatus").textContent = `Located: ${hit.lat.toFixed(5)}, ${hit.lng.toFixed(5)}`;
    if (!document.getElementById("formTitle").value.trim()) {
      document.getElementById("formTitle").value = `Lights on ${addr.split(",")[0]}`.slice(0, 80);
    }
    updateCarolerFormLockState();
  });
  document.getElementById("useMyGpsFormBtn").addEventListener("click", () => {
    if (!navigator.geolocation) return showToast("GPS unavailable.");
    navigator.geolocation.getCurrentPosition(async (pos) => {
      const pt = { lat: pos.coords.latitude, lng: pos.coords.longitude };
      handleGpsUpdate(pt.lat, pt.lng, false);
      state.formLatLng = pt;
      document.getElementById("formCoordStatus").textContent = `GPS pinned: ${pt.lat.toFixed(5)}, ${pt.lng.toFixed(5)}`;
      updateCarolerFormLockState();
      const isCheer = document.getElementById("formCategory")?.value === "DRIVE_BY_CHEER";
      const rev = await reverseGeocodeOsm(pt.lat, pt.lng);
      if (rev) {
        if (!document.getElementById("formAddress").value.trim()) {
          document.getElementById("formAddress").value = isCheer ? rev.streetOnly : rev.formatted;
        }
        if (!document.getElementById("formNeighborhood").value.trim()) document.getElementById("formNeighborhood").value = rev.neighborhood;
        if (!document.getElementById("formTitle").value.trim() && rev.road) {
          document.getElementById("formTitle").value = `Lights on ${rev.road}`.slice(0, 80);
        }
      }
    });
  });

  const triggerFormMovePin = () => {
    const startLat = state.formLatLng?.lat ?? state.currentLocation?.lat ?? DEFAULT_CENTER.lat;
    const startLng = state.formLatLng?.lng ?? state.currentLocation?.lng ?? DEFAULT_CENTER.lng;
    startMovePinMode({
      type: "form",
      lat: startLat,
      lng: startLng,
      streetOnly: document.getElementById("formCategory")?.value === "DRIVE_BY_CHEER",
    });
  };
  document.getElementById("formPickOnMapBtn")?.addEventListener("click", triggerFormMovePin);

  document.getElementById("formAddMediaBtn")?.addEventListener("click", () => openMediaPicker({ type: "form" }));
  document.getElementById("formChangeMediaBtn")?.addEventListener("click", () => openMediaPicker({ type: "form" }));
  document.getElementById("formRemovePhotoBtn")?.addEventListener("click", clearFormPhoto);

  document.getElementById("displayForm").addEventListener("submit", async (e) => {
    e.preventDefault();
    const cat = document.getElementById("formCategory").value;
    const isCheer = cat === "DRIVE_BY_CHEER";
    let address = document.getElementById("formAddress").value.trim();
    if (!state.formLatLng) {
      if (!address) {
        return showToast("Tap 📍 My dot or 🗺 Move Pin (or enter an address) to place the pin.");
      }
      const hit = await geocodeOsm(address);
      if (!hit) return showToast("Please click Locate, My dot, or Move Pin so we can place the pin.");
      state.formLatLng = { lat: hit.lat, lng: hit.lng };
    }
    let revLookup = null;
    if (!address && state.formLatLng) {
      revLookup = await reverseGeocodeOsm(state.formLatLng.lat, state.formLatLng.lng);
      address = isCheer
        ? revLookup?.streetOnly || "Public Street Spot"
        : revLookup?.formatted || `${state.formLatLng.lat.toFixed(5)}, ${state.formLatLng.lng.toFixed(5)}`;
    }
    const allowCarolers = canIncludeCarolersInForm();
    const approaches = Array.from(document.querySelectorAll(".approach-cb:checked"))
      .map((c) => c.value)
      .filter((v) => allowCarolers || v !== "ACCEPTING_CAROLERS");
    const tags = Array.from(document.querySelectorAll(".tag-cb:checked"))
      .map((c) => c.value)
      .filter((v) => allowCarolers || v !== "CAROLERS_WELCOME");
    const explicitCarolers = allowCarolers
      ? approaches.includes("ACCEPTING_CAROLERS") || tags.includes("CAROLERS_WELCOME")
      : false;
    const rawTitle =
      document.getElementById("formTitle").value.trim() ||
      (revLookup?.road ? `Lights on ${revLookup.road}` : `Lights on ${address.split(",")[0] || "Nearby Street"}`);
    const safeTitle = (rawTitle.length >= 3 ? rawTitle : "Holiday Light Display").slice(0, 80);
    const safeAddr = (address.length >= 3 ? address : `${state.formLatLng.lat.toFixed(5)}, ${state.formLatLng.lng.toFixed(5)}`).slice(0, 160);
    const rawNb = document.getElementById("formNeighborhood").value.trim() || revLookup?.neighborhood || "Neighborhood";
    const safeNb = (rawNb.length >= 2 ? rawNb : "Neighborhood").slice(0, 60);
    const isEvent = isEventCategoryValue(cat);
    const displaySize = document.getElementById("formDisplaySize")?.value || "MEDIUM";
    const hours = document.getElementById("formHours").value.trim() || "5:30 PM – 10:00 PM";
    const isFree = isEvent ? Boolean(document.getElementById("formIsFree")?.checked) : true;
    const startDate = isEvent ? (document.getElementById("formStartDate")?.value || "").trim() : "";
    const endDate = isEvent ? (document.getElementById("formEndDate")?.value || "").trim() : "";
    const rawEventUrl = (document.getElementById("formEventUrl")?.value || "").trim();
    const existing = state.editingDisplayId ? allDisplays().find((x) => x.id === state.editingDisplayId) : null;
    const litNowMs = !state.editingDisplayId ? Date.now() : Number(existing?.lastLitAtMs) || 0;

    const model = {
      id: state.editingDisplayId,
      ownerId: viewerUid(),
      visibility: "PUBLIC",
      listingCategory: cat,
      listingType: isEvent ? "event" : "residential",
      displaySize,
      startDate: /^\d{4}-\d{2}-\d{2}$/.test(startDate) ? startDate : null,
      endDate: /^\d{4}-\d{2}-\d{2}$/.test(endDate) ? endDate : null,
      eventUrl: /^https:\/\/.+/i.test(rawEventUrl) ? rawEventUrl.slice(0, 200) : null,
      title: safeTitle,
      addressLabel: safeAddr,
      neighborhood: safeNb,
      latitude: state.formLatLng.lat,
      longitude: state.formLatLng.lng,
      viewingHours: hours,
      hoursText: hours,
      startHour24: 17,
      endHour24: 22,
      styleTag: document.getElementById("formStyle").value,
      radioFrequency: document.getElementById("formRadio").value.trim() || null,
      description: document.getElementById("formDescription").value.trim() || "Community holiday light display.",
      hostNote: document.getElementById("formHostNote").value.trim().slice(0, 140) || null,
      approachOptions: approaches,
      openChristmasEve: document.getElementById("formOpenEve").checked,
      openChristmasDay: document.getElementById("formOpenDay").checked,
      communityTags: tags,
      showLocationPublicly: document.getElementById("formShowPublicly").checked,
      carolersOverride: explicitCarolers,
      admissionType: isFree ? "FREE" : "PAID",
      isFree,
      activeTonight: true,
      kidFriendly: true,
      walkThrough: approaches.includes("PARK_AND_WALK"),
      photoPreset: document.getElementById("formStyle").value === "MUSIC_SYNC" ? "MUSIC" : "CLASSIC",
      cheerCount: existing ? (existing.cheerCount ?? 0) : 0,
      worthTheDriveCount: existing ? (existing.worthTheDriveCount ?? 0) : 0,
      lastLitAtMs: litNowMs,
    };
    const pendingMedia = state.pendingFormMedia || state.pendingFormPhotoBase64;
    const savedId = await saveDisplayModel(model);
    if (!state.editingDisplayId && savedId) {
      state.checkInsMap[savedId] = { ...(state.checkInsMap[savedId] || {}), lastLitAtMs: litNowMs };
      writeJson(STORAGE_KEYS.checkIns, state.checkInsMap);
    }
    if (pendingMedia && savedId) {
      await uploadPhotoForDisplay(savedId, pendingMedia, model.title);
    }
    if (state.cruiseTrailActive && savedId && !state.driveStopIds.includes(savedId)) {
      state.driveStopIds = [...state.driveStopIds, savedId];
      persistActiveDrive();
    }
    resetForm();
    renderAll();
    switchTab("explore");
    map?.setView([model.latitude, model.longitude], 16, { animate: true });
    openDetailModal(savedId);
  });

  // Modals
  document.getElementById("closeDetailModalBtn").addEventListener("click", closeDetailModal);
  document.getElementById("detailModal").addEventListener("click", (e) => {
    if (e.target.id === "detailModal") closeDetailModal();
  });
  document.getElementById("closeLightboxBtn")?.addEventListener("click", closePhotoLightbox);
  document.getElementById("photoLightboxModal")?.addEventListener("click", (e) => {
    if (e.target.id === "photoLightboxModal") closePhotoLightbox();
  });
  document.getElementById("lightboxReportBtn")?.addEventListener("click", () => {
    const active = state.activeLightboxPhoto;
    closePhotoLightbox();
    if (!active?.display) return;
    state.bugSelectedReason = "Photo / safety issue";
    openBugFixModal({ mode: "LOCATION", display: active.display });
  });
  document.getElementById("lightboxDeleteBtn")?.addEventListener("click", async () => {
    const active = state.activeLightboxPhoto;
    if (!active) return;
    closePhotoLightbox();
    await removePhotoFromDisplay(active.display.id, active.photo.id);
  });

  // Unified Camera / Files / Video Media Chooser + Live In-App Camera
  document.getElementById("closeMediaPickerBtn")?.addEventListener("click", closeMediaPicker);
  document.getElementById("mediaPickerModal")?.addEventListener("click", (e) => {
    if (e.target.id === "mediaPickerModal") closeMediaPicker();
  });
  const onPickedInputMedia = async (ev) => {
    const file = ev.target.files?.[0];
    ev.target.value = "";
    if (!file) return;
    await deliverPickedMediaFile(file);
  };
  document.getElementById("mediaPickerFilesInput")?.addEventListener("change", onPickedInputMedia);
  document.getElementById("mediaLiveCamToggleBtn")?.addEventListener("click", startLiveCameraInPicker);
  document.getElementById("liveCloseCamBtn")?.addEventListener("click", stopLiveCameraInPicker);
  document.getElementById("liveSnapPhotoBtn")?.addEventListener("click", snapLiveCameraPhoto);
  document.getElementById("liveRecordVideoBtn")?.addEventListener("click", toggleLiveCameraRecording);

  // PayPal & OnePay Tip Jar buttons side-by-side
  document.getElementById("paypalTipBtn")?.addEventListener("click", () => handleTipJarClick("paypal"));
  document.getElementById("onepayTipBtn")?.addEventListener("click", () => handleTipJarClick("onepay"));
  document.getElementById("helpPaypalBtn")?.addEventListener("click", () => handleTipJarClick("paypal"));
  document.getElementById("helpOnepayBtn")?.addEventListener("click", () => handleTipJarClick("onepay"));

  const handleExternalLocalSync = () => {
    state.userLocalDisplays = readJson(STORAGE_KEYS.userDisplays, []);
    state.cheeredMap = readJson(STORAGE_KEYS.cheers, {});
    state.carolersOverrides = readJson(STORAGE_KEYS.carolersOverrides, {});
    state.localPhotosByDisplay = readJson(STORAGE_KEYS.photos, {});
    state.checkInsMap = readJson(STORAGE_KEYS.checkIns, {});
    state.worthVotesMap = readJson(STORAGE_KEYS.worthVotes, {});
    state.worthLocalDeltas = readJson(STORAGE_KEYS.worthLocalDeltas, {});
    renderAll();
  };
  if (liveChannel) {
    liveChannel.onmessage = () => handleExternalLocalSync();
  }
  window.addEventListener("storage", (ev) => {
    if (
      ev.key === STORAGE_KEYS.userDisplays ||
      ev.key === STORAGE_KEYS.cheers ||
      ev.key === STORAGE_KEYS.carolersOverrides ||
      ev.key === STORAGE_KEYS.photos ||
      ev.key === STORAGE_KEYS.checkIns ||
      ev.key === STORAGE_KEYS.worthVotes ||
      ev.key === STORAGE_KEYS.worthLocalDeltas
    ) {
      handleExternalLocalSync();
    }
  });

  if ("serviceWorker" in navigator) {
    navigator.serviceWorker.register("./sw.js").catch(() => {});
  }
}

initMap();
wireEvents();
updateMyDotButton();
renderAll();
const deepLinkId = new URLSearchParams(window.location.search).get("display")?.trim();
if (deepLinkId) {
  enterApp();
  openDetailModal(deepLinkId);
}
initOptionalFirebase();
