import { DEFAULT_CENTER, STARTER_DISPLAYS } from "./displays.js";
import { FIREBASE_WEB_CONFIG, FIRESTORE_DATABASE_ID } from "./firebase-config.js";

const STORAGE_KEYS = {
  userDisplays: "twinkle_web_user_displays_v1",
  cruisePins: "twinkle_web_cruise_pins_v1",
  favorites: "twinkle_web_favorites_v1",
  blocked: "twinkle_web_blocked_v1",
  cheers: "twinkle_web_cheers_v1",
  carolersOverrides: "twinkle_web_carolers_v1",
  photos: "twinkle_web_photos_v1",
  installDismissed: "twinkle_web_install_dismissed_v1",
  nightMap: "twinkle_web_night_map_v1",
  localUserId: "twinkle_web_local_uid_v1",
};

const FILTER_OPTIONS = [
  { id: "ALL", label: "All" },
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
    // Ignore quota limits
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

const EXACT_LOCATION_RADIUS_METERS = 75;

function distanceMeters(lat1, lng1, lat2, lng2) {
  return haversineMiles(lat1, lng1, lat2, lng2) * 1609.344;
}

function formatRouteLegDistance(display) {
  const route = computeRoute();
  if (!route) return "";
  const idx = route.ordered.findIndex((d) => d.id === display.id);
  if (idx < 0) return "";
  if (idx === 0) {
    if (!route.origin) return "Stop 1 in your Evening Route";
    const miles = haversineMiles(route.origin.lat, route.origin.lng, display.latitude, display.longitude);
    return `Stop 1 in your Evening Route — ${miles < 0.1 ? "<0.1" : miles.toFixed(1)} mi from you`;
  }
  const prev = route.ordered[idx - 1];
  const miles = haversineMiles(prev.latitude, prev.longitude, display.latitude, display.longitude);
  return `Stop ${idx + 1} in your Evening Route — ${miles < 0.1 ? "<0.1" : miles.toFixed(1)} mi from previous stop (${prev.title})`;
}

function formatDistanceFromUser(display) {
  const loc = state.currentLocation;
  if (!loc || typeof loc.lat !== "number" || typeof loc.lng !== "number") return "";
  const miles = haversineMiles(loc.lat, loc.lng, display.latitude, display.longitude);
  if (!Number.isFinite(miles)) return "";
  if (miles < 0.1) return "Right here — less than 0.1 mi from you";
  if (miles < 10) return `${miles.toFixed(1)} mi from you`;
  return `${Math.round(miles)} mi from you`;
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

// Application state
const state = {
  cloudEnabled: false,
  user: null, // Firebase user when signed in
  localUserId: getOrCreateLocalUid(),
  cloudDisplays: [],
  userLocalDisplays: readJson(STORAGE_KEYS.userDisplays, []),
  cruisePins: readJson(STORAGE_KEYS.cruisePins, []),
  favorites: new Set(readJson(STORAGE_KEYS.favorites, [])),
  blockedIds: new Set(readJson(STORAGE_KEYS.blocked, [])),
  cheeredMap: readJson(STORAGE_KEYS.cheers, {}),
  carolersOverrides: readJson(STORAGE_KEYS.carolersOverrides, {}),
  searchQuery: "",
  activeFilter: "ALL",
  dayFilter: "ALL", // ALL | EVE | DAY
  selectedTags: new Set(),
  selectedStopIds: [],
  multiSelectMode: false,
  autoOptimize: true,
  roundTrip: false,
  startAtCurrentLocation: false,
  dwellMinutes: 10,
  nightMap: localStorage.getItem(STORAGE_KEYS.nightMap) !== "false",
  currentLocation: null,
  cruiseActive: false,
  cruiseWatchId: null,
  cruiseTrail: [],
  editingDisplayId: null,
  formLatLng: null,
  activeCruisePinId: null,
  activeDetailId: null,
  mobileListOpen: false,
  enteredApp: false,
  firebaseApi: null,
  pendingCloudCheers: {},
  livePulseIds: new Set(),
  localPhotosByDisplay: readJson(STORAGE_KEYS.photos, {}),
  cloudPhotosByDisplay: {},
  pendingFormPhotoBase64: null,
  activeLightboxPhoto: null,
  photoUnsubscribe: null,
  subscribedPhotoDisplayId: null,
};

function photoDataUrlFromBase64(b64) {
  if (!b64) return "";
  return String(b64).startsWith("data:") ? b64 : `data:image/jpeg;base64,${b64}`;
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
    if (p && p.id && p.imageBase64) byId.set(p.id, p);
  });
  return Array.from(byId.values()).sort((a, b) => (Number(b.createdAtMs) || 0) - (Number(a.createdAtMs) || 0));
}

function getPrimaryPhotoSrc(d) {
  if (!d) return "./assets/house-classic.jpg";
  const uploaded = getPhotosForDisplay(d.id);
  if (uploaded.length) return photoDataUrlFromBase64(uploaded[0].imageBase64);
  if (d.photoUrl && /^https?:\/\//i.test(d.photoUrl)) return d.photoUrl;
  return getFallbackAssetForDisplay(d);
}

async function compressImageFileToBase64(file) {
  const dataUrl = await new Promise((resolve, reject) => {
    const reader = new FileReader();
    reader.onload = () => resolve(String(reader.result || ""));
    reader.onerror = () => reject(new Error("Could not read selected image."));
    reader.readAsDataURL(file);
  });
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

function enterApp() {
  state.enteredApp = true;
  document.getElementById("entryPage")?.classList.add("hidden");
  document.getElementById("app")?.classList.remove("hidden");
  if (map) {
    setTimeout(() => map.invalidateSize(), 60);
  }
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

const liveChannel = typeof BroadcastChannel !== "undefined" ? new BroadcastChannel("twinklemap_live_v1") : null;

function effectiveCarolersOverride(d) {
  if (!d) return null;
  if (typeof d.carolersOverride === "boolean") return d.carolersOverride;
  if (typeof state.carolersOverrides[d.id] === "boolean") return state.carolersOverrides[d.id];
  return null;
}

function effectiveApproachOptions(d) {
  const base = [...(d.approachOptions || [])];
  const ov = effectiveCarolersOverride(d);
  if (ov === true && !base.includes("ACCEPTING_CAROLERS")) base.push("ACCEPTING_CAROLERS");
  if (ov === false) return base.filter((x) => x !== "ACCEPTING_CAROLERS");
  return base;
}

function effectiveCommunityTags(d) {
  const base = [...(d.communityTags || [])];
  const ov = effectiveCarolersOverride(d);
  if (ov === false) return base.filter((x) => x !== "CAROLERS_WELCOME");
  return base;
}

function acceptsCarolers(d) {
  const ov = effectiveCarolersOverride(d);
  if (ov !== null) return ov;
  return effectiveApproachOptions(d).includes("ACCEPTING_CAROLERS") || effectiveCommunityTags(d).includes("CAROLERS_WELCOME");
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
let cruiseLayer = null;
let userLocMarker = null;
let userLocCircle = null;
let locationWatchId = null;
let followLocation = false;
let locationErrorShown = false;
let nearDisplayToastedIds = new Set();
let lastNearDisplayToastAt = 0;
let lastNearDisplayCheckAt = 0;
let toastTimer = null;
let livePulseTimer = null;
let unsubscribePublicStream = null;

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

function allDisplays() {
  const byId = new Map();
  STARTER_DISPLAYS.forEach((d) => byId.set(d.id, d));
  state.userLocalDisplays.forEach((d) => byId.set(d.id, d));
  state.cloudDisplays.forEach((d) => byId.set(d.id, d));
  return Array.from(byId.values()).filter((d) => {
    if (state.blockedIds.has(d.id)) return false;
    if (d.visibility === "PRIVATE" && d.ownerId !== viewerUid()) return false;
    return true;
  });
}

function filteredDisplays() {
  const q = state.searchQuery.trim().toLowerCase();
  const nowHour = new Date().getHours();
  return allDisplays().filter((d) => {
    if (q) {
      const hay = `${d.title} ${d.neighborhood} ${d.addressLabel} ${d.description} ${d.hostNote || ""}`.toLowerCase();
      if (!hay.includes(q)) return false;
    }
    switch (state.activeFilter) {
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
  el.textContent = msg;
  el.classList.remove("hidden");
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => el.classList.add("hidden"), 3400);
}

// Loop-aware ordering: nearest-neighbor alone can strand the last stop far
// from the start, making the return leg huge. When "Loop back to start" is
// on, run a 2-opt pass on the closed tour (start -> stops -> start) so the
// ordering accounts for the trip home. The start point stays fixed: the
// user's GPS origin when set, otherwise the first stop.
function improveLoopOrder(ordered, origin) {
  const anchor = origin
    ? { latitude: origin.lat, longitude: origin.lng }
    : ordered[0];
  const stops = origin ? [...ordered] : ordered.slice(1);
  if (stops.length < 2) return ordered;
  const leg = (a, b) => haversineMiles(a.latitude, a.longitude, b.latitude, b.longitude);
  const tourMiles = (list) => {
    let total = leg(anchor, list[0]);
    for (let i = 0; i < list.length - 1; i++) total += leg(list[i], list[i + 1]);
    return total + leg(list[list.length - 1], anchor);
  };
  let best = stops;
  let bestMiles = tourMiles(best);
  let improved = true;
  let guard = 0;
  while (improved && guard++ < 50) {
    improved = false;
    for (let i = 0; i < best.length - 1 && !improved; i++) {
      for (let j = i + 1; j < best.length; j++) {
        const candidate = [
          ...best.slice(0, i),
          ...best.slice(i, j + 1).reverse(),
          ...best.slice(j + 1),
        ];
        const miles = tourMiles(candidate);
        if (miles < bestMiles - 1e-9) {
          best = candidate;
          bestMiles = miles;
          improved = true;
          break;
        }
      }
    }
  }
  return origin ? best : [ordered[0], ...best];
}

// Route Optimization (nearest-neighbor heuristic matching RouteOptimizer.kt)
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
      let bestDist = Infinity;
      for (let i = 0; i < remaining.length; i++) {
        const dist = haversineMiles(currLat, currLng, remaining[i].latitude, remaining[i].longitude);
        if (dist < bestDist) {
          bestDist = dist;
          bestIdx = i;
        }
      }
      const next = remaining.splice(bestIdx, 1)[0];
      ordered.push(next);
      currLat = next.latitude;
      currLng = next.longitude;
    }
  }

  // Loop back to start: finish where the route began (GPS origin when set,
  // otherwise the first stop). Needs at least 1 stop with an origin, or
  // 2 stops without one, for a return leg to exist.
  const isLoop = Boolean(state.roundTrip && ordered.length >= (origin ? 1 : 2));
  if (isLoop && state.autoOptimize) {
    ordered = improveLoopOrder(ordered, origin);
  }
  const startPoint = origin
    ? { lat: origin.lat, lng: origin.lng, label: "your starting point" }
    : { lat: ordered[0].latitude, lng: ordered[0].longitude, label: ordered[0].title };

  let totalMiles = 0;
  if (origin && ordered.length) {
    totalMiles += haversineMiles(origin.lat, origin.lng, ordered[0].latitude, ordered[0].longitude);
  }
  for (let i = 0; i < ordered.length - 1; i++) {
    totalMiles += haversineMiles(ordered[i].latitude, ordered[i].longitude, ordered[i + 1].latitude, ordered[i + 1].longitude);
  }
  let returnMiles = 0;
  if (isLoop) {
    const last = ordered[ordered.length - 1];
    returnMiles = haversineMiles(last.latitude, last.longitude, startPoint.lat, startPoint.lng);
    totalMiles += returnMiles;
  }
  const driveMinutes = Math.max(2, Math.round((totalMiles / 24) * 60));
  const totalMinutes = driveMinutes + ordered.length * state.dwellMinutes;

  return {
    ordered,
    totalMiles: Number(totalMiles.toFixed(1)),
    driveMinutes,
    totalMinutes,
    origin,
    isLoop,
    returnMiles: Number(returnMiles.toFixed(1)),
    startPoint,
  };
}


// Named cruises: preset routes Grace knows are good drives. A cruise picks
// every display whose address is on the road, plus any pin within 0.5 mi of
// the road corridor (polyline of geocoded points along the road), ordered
// by position along the road. Counts are honest: as of Dec 2026 the map has
// 0 pins on Scott Mill, 1 on Loretto, 0 on Losco/Shad, 2 on Mandarin Rd
// (near Loretto), 0 on County Dock (1 within 0.5 mi) — the presets fill in
// automatically as displays are added (starter, cloud, and local pins all
// count via allDisplays()). Grace's local route knowledge is the point:
// pretty drives between spots, even where pins are thin today.
const NAMED_CRUISES = [
  {
    id: "scott-mill",
    name: "Scott Mill Cruise",
    roadLabel: "Scott Mill Rd",
    addressPattern: /\bscott\s*mill\s+(rd|road)\b/i,
    corridor: [
      [30.20044, -81.63534], // 9700 Scott Mill Rd
      [30.18982, -81.6315], // 10200 Scott Mill Rd
      [30.186024, -81.637226], // 10566 Scott Mill Rd
      [30.17508, -81.63861], // 11000 Scott Mill Rd
      [30.166612, -81.640343], // 11403 Scott Mill Rd
    ],
  },
  {
    id: "loretto",
    name: "Loretto Cruise",
    roadLabel: "Loretto Rd",
    addressPattern: /\bloretto\s+(rd|road)\b/i,
    corridor: [
      [30.16074, -81.63141], // 3000 Loretto Rd
      [30.1605, -81.62639], // Loretto Rd & Gwynford Ln
      [30.16016, -81.62476], // 3300 Loretto Rd
      [30.15908, -81.60717], // 3900 Loretto Rd (Loretto Elementary)
      [30.16034, -81.59973], // 4198 Loretto Rd
    ],
  },
  {
    id: "losco-to-shad",
    name: "Losco to Shad Cruise",
    roadLabel: "Losco Rd / Shad Rd",
    addressPattern: /\b(losco|shad)\s+(rd|road)\b/i,
    corridor: [
      [30.17322, -81.60557], // 3900 Losco Rd
      [30.1736, -81.60364], // Losco Rd & Old St Augustine Rd
      [30.17205, -81.5942], // 4600 Losco Rd
      [30.17226, -81.58613], // Losco Rd (street center)
      [30.17228, -81.57401], // 5200 Losco Rd
      [30.19636, -81.56989], // 5598 Shad Rd (connector north, then Shad E->W)
      [30.19357, -81.5765], // Shad Rd (street center)
      [30.19391, -81.5801], // 5209 Shad Rd
    ],
  },
  {
    id: "mandarin-rd",
    name: "Mandarin Rd Cruise",
    roadLabel: "Mandarin Rd",
    addressPattern: /\bmandarin\s+(rd|road)\b/i,
    // The stretch near Loretto: Scott Mill side down past the Loretto Rd
    // intersection to Rivergate / Julington Creek side.
    corridor: [
      [30.16735, -81.63417], // 11500 Mandarin Rd
      [30.16631, -81.64398], // 11850 Mandarin Rd
      [30.16377, -81.64792], // Mandarin Rd & Loretto Rd
      [30.1608, -81.65878], // 12447 Mandarin Rd
      [30.1502, -81.6645], // Rivergate Dr & Mandarin Rd
      [30.14193, -81.66651], // 13500 Mandarin Rd
    ],
  },
  {
    id: "county-dock",
    name: "County Dock Cruise",
    roadLabel: "County Dock Rd",
    addressPattern: /\bcounty\s+dock\s+(rd|road)\b/i,
    corridor: [
      [30.16536, -81.64556], // County Dock Rd & Mandarin Rd
      [30.1654, -81.655], // west toward the river (approx. end of road)
    ],
  },
];

const CRUISE_CORRIDOR_RADIUS_MILES = 0.5;

// Distance from a point to the corridor polyline, plus miles along the
// corridor where the closest point falls (for road order).
function corridorPosition(lat, lng, corridor) {
  const kx = 69.17 * Math.cos((lat * Math.PI) / 180);
  const ky = 69.0;
  const px = lng * kx;
  const py = lat * ky;
  let bestDist = Infinity;
  let bestAlong = 0;
  let acc = 0;
  for (let i = 0; i < corridor.length - 1; i++) {
    const [aLat, aLng] = corridor[i];
    const [bLat, bLng] = corridor[i + 1];
    const segLen = haversineMiles(aLat, aLng, bLat, bLng);
    const ax = aLng * kx;
    const ay = aLat * ky;
    const dx = bLng * kx - ax;
    const dy = bLat * ky - ay;
    const len2 = dx * dx + dy * dy;
    let t = len2 ? ((px - ax) * dx + (py - ay) * dy) / len2 : 0;
    t = Math.max(0, Math.min(1, t));
    const dist = Math.hypot(px - (ax + t * dx), py - (ay + t * dy));
    if (dist < bestDist) {
      bestDist = dist;
      bestAlong = acc + t * segLen;
    }
    acc += segLen;
  }
  return { distMiles: bestDist, alongMiles: bestAlong };
}

function cruiseDisplays(cruise) {
  return allDisplays()
    .filter((d) => typeof d.latitude === "number" && typeof d.longitude === "number")
    .map((d) => ({
      display: d,
      onRoad: cruise.addressPattern.test(d.addressLabel || "") || cruise.addressPattern.test(d.title || ""),
      ...corridorPosition(d.latitude, d.longitude, cruise.corridor),
    }))
    .filter((x) => x.onRoad || x.distMiles <= CRUISE_CORRIDOR_RADIUS_MILES)
    // Road order for corridor pins; address matches whose coords sit far
    // off the corridor (approximate pins) go last instead of clamping to
    // the start of the road.
    .sort((a, b) =>
      (a.distMiles > CRUISE_CORRIDOR_RADIUS_MILES) - (b.distMiles > CRUISE_CORRIDOR_RADIUS_MILES) ||
      a.alongMiles - b.alongMiles ||
      a.distMiles - b.distMiles
    )
    .map((x) => x.display);
}

function applyNamedCruise(cruise) {
  const picks = cruiseDisplays(cruise).slice(0, 15);
  if (!picks.length) {
    // Don't wipe an existing route for an empty preset.
    showToast(`No pins on ${cruise.roadLabel} yet \u2014 cruise it, drop pins, and the ${cruise.name} fills in!`);
    return;
  }
  state.selectedStopIds = picks.map((d) => d.id);
  // Road order is the point of a named cruise; auto-optimize would shuffle it.
  state.autoOptimize = false;
  const opt = document.getElementById("optAutoOptimize");
  if (opt) opt.checked = false;
  renderAll();
  showToast(`\u{1F697} ${cruise.name}: ${picks.length} stop${picks.length === 1 ? "" : "s"} in road order!`);
}

function updateNamedCruiseChips() {
  document.querySelectorAll("[data-named-cruise]").forEach((btn) => {
    const cruise = NAMED_CRUISES.find((c) => c.id === btn.dataset.namedCruise);
    if (!cruise) return;
    const count = cruiseDisplays(cruise).length;
    btn.textContent = `\u{1F697} ${cruise.name} (${count} pin${count === 1 ? "" : "s"}${count ? "" : " yet"})`;
  });
}

// Chips are injected from JS (index.html unchanged), above the route
// options card in the planner.
function injectNamedCruiseChips() {
  if (document.getElementById("namedCruisesCard")) return;
  const anchor = document.getElementById("quickTourBtn")?.closest(".section-header");
  if (!anchor) return;
  const card = document.createElement("div");
  card.id = "namedCruisesCard";
  card.className = "card";
  card.innerHTML = `
    <strong>Named Cruises</strong>
    <p class="muted">Grace's known-good drives, in road order. Pins fill in as displays are added.</p>
    <div class="btn-group">
      ${NAMED_CRUISES.map((c) => `<button class="btn-sm btn-secondary" data-named-cruise="${c.id}"></button>`).join("")}
    </div>`;
  anchor.insertAdjacentElement("afterend", card);
  card.querySelectorAll("[data-named-cruise]").forEach((btn) => {
    btn.addEventListener("click", () => {
      const cruise = NAMED_CRUISES.find((c) => c.id === btn.dataset.namedCruise);
      if (cruise) applyNamedCruise(cruise);
    });
  });
  updateNamedCruiseChips();
}

// Near-display toast: while a location watch is running (My dot or Cruise),
// pop "✨ You're near <name>!" when the user comes within ~400 ft (120 m)
// of a display. Once per display per session; nearest only per check, with
// a cooldown between toasts so a cluster of nearby displays doesn't spam.
// Displays skipped by the cooldown stay eligible and can toast on a later
// fix if the user is still near them. The first fix counts too (nearest
// only), so opening the map already parked by a display still pops it.
const NEAR_DISPLAY_RADIUS_METERS = 120;
const NEAR_DISPLAY_TOAST_COOLDOWN_MS = 10000;
const NEAR_DISPLAY_CHECK_INTERVAL_MS = 2000;

function checkNearDisplays(loc) {
  if (!loc || typeof loc.lat !== "number" || typeof loc.lng !== "number") return;
  // A fix vaguer than the radius itself would toast at random; wait for a
  // tighter fix instead.
  if (typeof loc.accuracy === "number" && loc.accuracy > NEAR_DISPLAY_RADIUS_METERS) return;
  const now = Date.now();
  if (now - lastNearDisplayCheckAt < NEAR_DISPLAY_CHECK_INTERVAL_MS) return;
  lastNearDisplayCheckAt = now;
  if (now - lastNearDisplayToastAt < NEAR_DISPLAY_TOAST_COOLDOWN_MS) return;
  let nearest = null;
  let nearestMeters = Infinity;
  for (const d of allDisplays()) {
    if (!d || nearDisplayToastedIds.has(d.id)) continue;
    if (typeof d.latitude !== "number" || typeof d.longitude !== "number" || !d.title) continue;
    const meters = distanceMeters(loc.lat, loc.lng, d.latitude, d.longitude);
    if (meters <= NEAR_DISPLAY_RADIUS_METERS && meters < nearestMeters) {
      nearest = d;
      nearestMeters = meters;
    }
  }
  if (!nearest) return;
  nearDisplayToastedIds.add(nearest.id);
  lastNearDisplayToastAt = now;
  showToast(`\u2728 You're near ${nearest.title}!`);
}

function drawUserLocation() {
  if (!map || !window.L || !state.currentLocation) return;
  const { lat, lng, accuracy } = state.currentLocation;
  if (accuracy && accuracy > 30) {
    if (userLocCircle) {
      userLocCircle.setLatLng([lat, lng]);
      userLocCircle.setRadius(accuracy);
    } else {
      userLocCircle = L.circle([lat, lng], { radius: accuracy, color: "#2f7bff", weight: 1, opacity: 0.35, fillColor: "#2f7bff", fillOpacity: 0.12, interactive: false }).addTo(map);
    }
  } else if (userLocCircle) {
    userLocCircle.remove();
    userLocCircle = null;
  }
  if (userLocMarker) {
    userLocMarker.setLatLng([lat, lng]);
  } else {
    userLocMarker = L.circleMarker([lat, lng], { radius: 9, color: "#ffffff", weight: 3, fillColor: "#2f7bff", fillOpacity: 1, zIndexOffset: 1000 }).addTo(map);
    // Permanent small label so it's readable at a glance while driving;
    // style injected here so this ships in app.js alone (no styles.css edit).
    if (!document.getElementById("youAreHereLabelStyle")) {
      const style = document.createElement("style");
      style.id = "youAreHereLabelStyle";
      style.textContent =
        ".you-are-here-label{background:rgba(10,25,47,.88);color:#fff;border:none;border-radius:999px;" +
        "box-shadow:0 1px 4px rgba(0,0,0,.45);font-size:11px;font-weight:700;line-height:1;" +
        "padding:4px 8px;pointer-events:none;white-space:nowrap}" +
        ".you-are-here-label::before{display:none}";
      document.head.appendChild(style);
    }
    userLocMarker.bindTooltip("You are here", {
      permanent: true,
      direction: "top",
      offset: [0, -12],
      opacity: 1,
      className: "you-are-here-label",
    });
  }
}

// Live blue dot: watchPosition keeps the dot moving with the user.
// Follow mode (map pans with the dot) turns on when the user taps the
// "My dot" button — including after dragging the map away, which turns
// follow off; tapping the button brings them back to their dot and
// re-engages follow.
function updateLocateButton() {
  const btn = document.getElementById("locateMeBtn");
  if (!btn) return;
  btn.textContent = "\u{1F4CD} My dot";
  btn.title = "Back to my dot (you are here) \u2014 recenter and follow";
  btn.setAttribute("aria-label", "Back to my dot, you are here: recenter the map on my location and follow it");
  btn.setAttribute("aria-pressed", followLocation ? "true" : "false");
  btn.style.outline = followLocation ? "2px solid #f6c453" : "";
  btn.style.outlineOffset = followLocation ? "1px" : "";
}

function locateMe(center = true, follow = center) {
  if (!navigator.geolocation) return showToast("Location isn't available in this browser \u2014 you can still browse the map.");
  followLocation = follow;
  updateLocateButton();
  if (locationWatchId !== null) {
    if (center && state.currentLocation) map?.setView([state.currentLocation.lat, state.currentLocation.lng], Math.max(map.getZoom(), 14));
    return;
  }
  let firstFix = true;
  locationWatchId = navigator.geolocation.watchPosition(
    (pos) => {
      locationErrorShown = false;
      state.currentLocation = { lat: pos.coords.latitude, lng: pos.coords.longitude, accuracy: pos.coords.accuracy };
      drawUserLocation();
      checkNearDisplays(state.currentLocation);
      if (firstFix) {
        firstFix = false;
        if (center) map?.setView([state.currentLocation.lat, state.currentLocation.lng], 14);
        renderMapOverlays();
        drawUserLocation();
      } else if (followLocation) {
        map?.panTo([state.currentLocation.lat, state.currentLocation.lng]);
      }
    },
    (err) => {
      if (err.code === err.PERMISSION_DENIED) {
        navigator.geolocation.clearWatch(locationWatchId);
        locationWatchId = null;
        followLocation = false;
        updateLocateButton();
        showToast("No worries \u2014 allow location access and tap My dot to see your blue dot.");
        locationErrorShown = true;
      } else if (!locationErrorShown) {
        // Transient GPS hiccup: watch stays alive, next fix recovers.
        showToast("Still finding your location\u2026");
        locationErrorShown = true;
      }
    },
    { enableHighAccuracy: true, timeout: 20000, maximumAge: 5000 }
  );
}

// Map Initialization & Updates
function initMap() {
  if (!window.L) {
    showToast("Map library could not load offline.");
    return;
  }
  map = L.map("map", { zoomControl: true }).setView([DEFAULT_CENTER.lat, DEFAULT_CENTER.lng], 10);
  markersLayer = L.layerGroup().addTo(map);
  routeLayer = L.layerGroup().addTo(map);
  cruiseLayer = L.layerGroup().addTo(map);
  map.on("dragstart", () => { followLocation = false; updateLocateButton(); });
  applyMapTiles();
  if (navigator.permissions?.query) {
    navigator.permissions.query({ name: "geolocation" }).then((st) => {
      if (st.state === "granted") locateMe(true, false); // center once on load; follow only after tapping My dot
    }).catch(() => {});
  }
}

function applyMapTiles() {
  if (!map) return;
  if (baseTileLayer) map.removeLayer(baseTileLayer);
  if (refTileLayer) map.removeLayer(refTileLayer);

  const baseUrl = state.nightMap
    ? "https://services.arcgisonline.com/ArcGIS/rest/services/Canvas/World_Dark_Gray_Base/MapServer/tile/{z}/{y}/{x}"
    : "https://services.arcgisonline.com/ArcGIS/rest/services/Canvas/World_Light_Gray_Base/MapServer/tile/{z}/{y}/{x}";
  const refUrl = state.nightMap
    ? "https://services.arcgisonline.com/ArcGIS/rest/services/Canvas/World_Dark_Gray_Reference/MapServer/tile/{z}/{y}/{x}"
    : "https://services.arcgisonline.com/ArcGIS/rest/services/Canvas/World_Light_Gray_Reference/MapServer/tile/{z}/{y}/{x}";

  baseTileLayer = L.tileLayer(baseUrl, { maxZoom: 18, attribution: "Tiles &copy; Esri" }).addTo(map);
  refTileLayer = L.tileLayer(refUrl, { maxZoom: 18, opacity: 0.9 }).addTo(map);
  document.getElementById("mapStyleLabel").textContent = state.nightMap ? "Light Map" : "Night Map";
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
    if (route.isLoop && latLngs.length >= 2) latLngs.push(latLngs[0]);
    if (latLngs.length >= 2) {
      L.polyline(latLngs, { color: "#0e291f", weight: 8, opacity: 0.9 }).addTo(routeLayer);
      L.polyline(latLngs, { color: "#f6c453", weight: 4.5, opacity: 0.95 }).addTo(routeLayer);
    }
  }

  const uid = viewerUid();
  const visibleList = filteredDisplays();
  const areaZones = computeAreaCheerZones(visibleList);

  // Render Glowing Neighborhood / Area Star Zones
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
        map?.setView([zone.lat, zone.lng], Math.max(map.getZoom(), 12), { animate: true });
        showToast(`★ Star Neighborhood: ${zone.name} (${zone.totalCheers} cheers across ${zone.displayCount} spots!)`);
      });
    }
  });

  visibleList.forEach((d) => {
    const stopNum = stopIdxMap.get(d.id);
    const carolerBell = isLocationPublic(d, uid) && (effectiveCarolersOverride(d) ?? effectiveApproachOptions(d).includes("ACCEPTING_CAROLERS"));
    const cheers = effectiveCheers(d);
    const tier = getCheerTier(cheers);
    const isPulsing = state.livePulseIds.has(d.id);

    let bg = "#dc2626";
    if (d.activeTonight === false) bg = "#6b7280";
    else if (stopNum) bg = "#f6c453";
    else if (tier.id === "STAR") bg = "#facc15";
    else if (tier.id === "RADIANT") bg = "#f59e0b";
    else if (tier.id === "WARM") bg = "#f97316";
    else if (d.listingCategory === "DRIVE_BY_CHEER") bg = "#0284c7";
    else if (d.listingCategory === "BIG_DISPLAY") bg = "#16a34a";
    else if (d.listingCategory === "TICKETED_ATTRACTION") bg = "#7c3aed";
    else if (d.listingCategory === "SANTA_ACTIVITY") bg = "#db2777";

    let icon;
    if (d.activeTonight !== false && tier.isStar) {
      const starSz = stopNum ? 36 : 32;
      const innerText = stopNum ? String(stopNum) : carolerBell ? "&#128276;" : "";
      icon = L.divIcon({
        className: "",
        html: `<div class="twinkle-star-pin ${isPulsing ? "live-pulse" : ""}" style="width:${starSz}px;height:${starSz}px;">
          <svg width="${starSz}" height="${starSz}" viewBox="0 0 24 24" aria-hidden="true">
            <polygon points="12,1.8 15.2,8.3 22.4,9.3 17.2,14.4 18.4,21.5 12,18.1 5.6,21.5 6.8,14.4 1.6,9.3 8.8,8.3" fill="${bg}" stroke="#ffffff" stroke-width="1.6"/>
          </svg>
          ${innerText ? `<span class="twinkle-star-label">${innerText}</span>` : ""}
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
        html: `<div class="twinkle-pin ${isPulsing ? "live-pulse" : ""}" style="background:${bg};color:${textCol};width:${sz}px;height:${sz}px;">${label}</div>`,
        iconSize: [sz, sz],
        iconAnchor: [sz / 2, sz / 2],
      });
    }

    const marker = L.marker([d.latitude, d.longitude], { icon, zIndexOffset: tier.isStar ? 180 : 0 }).addTo(markersLayer);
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

  state.cruisePins.forEach((pin, idx) => {
    const bg = pin.publishedDisplayId ? "#0284c7" : "#c026d3";
    const icon = L.divIcon({
      className: "",
      html: `<div class="twinkle-pin" style="background:${bg};width:28px;height:28px;">P${idx + 1}</div>`,
      iconSize: [28, 28],
      iconAnchor: [14, 14],
    });
    const m = L.marker([pin.latitude, pin.longitude], { icon }).addTo(cruiseLayer);
    m.on("click", () => openCruisePinModal(pin.id));
  });

  drawUserLocation();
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

  const cruiseChip = document.getElementById("cruiseChip");
  cruiseChip.classList.toggle("on", state.cruiseActive);
  cruiseChip.textContent = state.cruiseActive
    ? `Cruising (${state.cruisePins.length} pins)`
    : "Cruise & Drop Pins";

  const multiChip = document.getElementById("multiSelectChip");
  multiChip.classList.toggle("active", state.multiSelectMode);
  multiChip.textContent = state.multiSelectMode
    ? `Picking Stops (${state.selectedStopIds.length})`
    : "Select Route Stops";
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
      const cardPhoto = getPrimaryPhotoSrc(d);
      const fallbackPhoto = getFallbackAssetForDisplay(d);

      return `
        <article class="display-card" data-id="${escapeHtml(d.id)}">
          <img class="card-photo" loading="lazy" src="${escapeHtml(cardPhoto)}" data-fallback="${escapeHtml(fallbackPhoto)}" alt="${escapeHtml(d.title)}" />
          <div class="card-header">
            <div>
              <div class="badges-row">
                <span class="badge ${cat.cls}">${escapeHtml(cat.text)}</span>
                ${tier.id !== "BASE" ? `<span class="badge ${tier.badgeCls}">${escapeHtml(tier.label)}</span>` : ""}
                ${eveDay ? `<span class="badge badge-muted">${eveDay}</span>` : ""}
                ${d.radioFrequency ? `<span class="badge badge-gold">${escapeHtml(d.radioFrequency)}</span>` : ""}
              </div>
              <h3 class="card-title">${escapeHtml(d.title)}</h3>
              <p class="muted">${escapeHtml(d.neighborhood)} &bull; ${isPublic ? escapeHtml(d.addressLabel) : "Address hidden by host"}</p>
            </div>
          </div>
          <p class="muted">${escapeHtml(d.description)}</p>
          <div class="card-actions">
            <button class="btn-sm ${inRoute ? "btn-primary" : "btn-secondary"}" data-action="route" data-id="${escapeHtml(d.id)}">
              ${inRoute ? "In Route" : "+ Route"}
            </button>
            <button class="btn-sm btn-secondary" data-action="fav" data-id="${escapeHtml(d.id)}">
              ${isFav ? "Saved" : "Save"}
            </button>
            <button class="btn-sm btn-secondary" data-action="cheer" data-id="${escapeHtml(d.id)}" style="${tier.id !== "BASE" ? `border-color:${tier.color};` : ""}">
              ${tier.isStar ? `&#9733; ${cheers}` : `Cheer (${cheers})`}
            </button>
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
      const btn = e.target.closest("button");
      const id = card.dataset.id;
      if (btn) {
        e.stopPropagation();
        const act = btn.dataset.action;
        if (act === "route") toggleStopInRoute(id);
        else if (act === "fav") toggleFavorite(id);
        else if (act === "cheer") toggleCheer(id);
        return;
      }
      const disp = allDisplays().find((x) => x.id === id);
      if (disp && map) {
        map.setView([disp.latitude, disp.longitude], 14, { animate: true });
      }
      openDetailModal(id);
    });
  });
}

function renderFloatingBars() {
  const cruiseBar = document.getElementById("cruiseFloatingBar");
  const routeBar = document.getElementById("routeFloatingBar");
  const hasRoute = state.selectedStopIds.length > 0;

  cruiseBar.classList.toggle("hidden", !state.cruiseActive);
  cruiseBar.classList.toggle("stacked", state.cruiseActive && hasRoute);
  document.getElementById("cruiseStatusTitle").textContent =
    `Cruising Live • ${state.cruisePins.length} ${state.cruisePins.length === 1 ? "pin" : "pins"}`;
  document.getElementById("clearTrailBtn").classList.toggle("hidden", state.cruiseTrail.length < 2);

  routeBar.classList.toggle("hidden", !hasRoute);
  document.getElementById("routeCountBadge").textContent = String(state.selectedStopIds.length);
  const route = computeRoute();
  if (route) {
    document.getElementById("floatingRouteTitle").textContent =
      `${route.ordered.length} stop${route.ordered.length === 1 ? "" : "s"} in Evening Route`;
    document.getElementById("floatingRouteSub").textContent =
      route.ordered.length >= 2 || route.isLoop
        ? `${route.totalMiles} mi${route.isLoop ? " loop" : ""} • ${route.driveMinutes} min drive (${route.totalMinutes} min total)`
        : "Add 1 more stop to optimize";
  }
}

function renderRoutePlanner() {
  updateNamedCruiseChips();
  const route = computeRoute();
  const summaryBox = document.getElementById("routeSummaryBox");
  const stopsList = document.getElementById("routeStopsList");
  const exportRow = document.getElementById("routeExportRow");

  if (!route) {
    summaryBox.classList.add("hidden");
    exportRow.classList.add("hidden");
    stopsList.innerHTML = `<div class="card"><p class="muted">No stops selected yet. Tap <strong>+ Route</strong> on any display or click <strong>Quick Nearby Tour</strong>.</p></div>`;
    return;
  }

  summaryBox.classList.remove("hidden");
  summaryBox.innerHTML = `
    <strong>Optimized Tour Summary</strong>
    <p class="muted">${route.ordered.length} stops &bull; ~${route.totalMiles} miles${route.isLoop ? ` (loop, incl. ~${route.returnMiles} mi back to start)` : ""} &bull; ~${route.driveMinutes} min driving &bull; ~${route.totalMinutes} min total (with ${state.dwellMinutes} min/stop)</p>`;

  stopsList.innerHTML = route.ordered
    .map((d, idx) => {
      const prev = idx === 0 ? (route.origin ? { latitude: route.origin.lat, longitude: route.origin.lng, title: "you" } : null) : route.ordered[idx - 1];
      const leg = prev ? haversineMiles(prev.latitude, prev.longitude, d.latitude, d.longitude) : null;
      const legText = leg === null ? "" : idx === 0 ? `${leg < 0.1 ? "<0.1" : leg.toFixed(1)} mi from you` : `${leg < 0.1 ? "<0.1" : leg.toFixed(1)} mi from previous stop`;
      return `
      <div class="card card-header">
        <div>
          <span class="badge badge-gold">Stop ${idx + 1}</span>
          <h3 class="card-title">${escapeHtml(d.title)}</h3>
          <p class="muted">${isLocationPublic(d, viewerUid()) ? escapeHtml(d.addressLabel) : "Address hidden by host"}</p>
          ${legText ? `<p class="muted">${escapeHtml(legText)}</p>` : ""}
        </div>
        <button class="btn-sm btn-danger-outline" data-remove-stop="${escapeHtml(d.id)}">Remove</button>
      </div>`;
    })
    .join("") +
    (route.isLoop
      ? `
      <div class="card card-header">
        <div>
          <span class="badge badge-green">Finish</span>
          <h3 class="card-title">Loop back to start</h3>
          <p class="muted">~${route.returnMiles} mi from the last stop back to ${escapeHtml(route.startPoint.label)}</p>
        </div>
      </div>`
      : "");

  stopsList.querySelectorAll("[data-remove-stop]").forEach((btn) => {
    btn.addEventListener("click", () => toggleStopInRoute(btn.dataset.removeStop));
  });

  if (route.ordered.length >= 1) {
    exportRow.classList.remove("hidden");
    const coords = route.ordered.map((d) => `${d.latitude},${d.longitude}`);
    const originParam = route.origin ? `${route.origin.lat},${route.origin.lng}` : coords[0];
    // Loop: destination is the start point again. With a GPS origin every
    // stop is a waypoint; without one, stop 1 is both origin and final
    // destination, so waypoints are stops 2..n. Non-loop waypoints are the
    // stops between origin and final destination (no duplicated origin).
    const dest = route.isLoop ? originParam : coords[coords.length - 1];
    const waypointList = route.isLoop
      ? route.origin
        ? coords
        : coords.slice(1)
      : route.origin
        ? coords.slice(0, -1)
        : coords.slice(1, -1);
    const waypoints = waypointList.join("|");
    const gUrl = `https://www.google.com/maps/dir/?api=1&origin=${encodeURIComponent(originParam)}&destination=${encodeURIComponent(dest)}${waypoints ? `&waypoints=${encodeURIComponent(waypoints)}` : ""}&travelmode=driving`;
    const aUrl = `https://maps.apple.com/?daddr=${encodeURIComponent(coords[0])}`;
    document.getElementById("googleMapsLink").href = gUrl;
    document.getElementById("appleMapsLink").href = aUrl;
  }
}

function renderSavedTab() {
  const uid = viewerUid();
  const mine = allDisplays().filter((d) => !d.showcaseSeed && d.ownerId === uid);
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
    : `<p class="muted">You haven't added any displays or Drive-By Cheers yet.</p>`;

  myEl.querySelectorAll("[data-edit-id]").forEach((b) =>
    b.addEventListener("click", () => startEditingDisplay(b.dataset.editId))
  );
  myEl.querySelectorAll("[data-del-id]").forEach((b) =>
    b.addEventListener("click", () => deleteDisplay(b.dataset.delId))
  );

  const pinsEl = document.getElementById("myCruisePinsContainer");
  pinsEl.innerHTML = state.cruisePins.length
    ? state.cruisePins
        .map(
          (p, i) => `
        <div class="card card-header">
          <div>
            <strong>Pin #${i + 1}: ${escapeHtml(p.title)}</strong>
            <p class="muted">${escapeHtml(p.addressLabel)} ${p.note ? "• " + escapeHtml(p.note) : ""}</p>
          </div>
          <button class="btn-sm btn-secondary" data-open-pin="${escapeHtml(p.id)}">Inspect / Share</button>
        </div>`
        )
        .join("")
    : `<p class="muted">No dropped cruise pins yet. Activate <strong>Cruise & Drop Pins</strong> on the Explore map!</p>`;
  pinsEl.querySelectorAll("[data-open-pin]").forEach((b) =>
    b.addEventListener("click", () => openCruisePinModal(b.dataset.openPin))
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
          (id) => `
        <div class="card card-header">
          <span>Hidden listing (${escapeHtml(id)})</span>
          <button class="btn-sm btn-secondary" data-unblock="${escapeHtml(id)}">Unblock</button>
        </div>`
        )
        .join("")
    : `<p class="muted">No blocked listings.</p>`;
  blockedEl.querySelectorAll("[data-unblock]").forEach((b) =>
    b.addEventListener("click", () => {
      state.blockedIds.delete(b.dataset.unblock);
      writeJson(STORAGE_KEYS.blocked, Array.from(state.blockedIds));
      renderAll();
      showToast("Listing unblocked.");
    })
  );
}

// Modals
function ensureModalPhotoSubscription(displayId) {
  if (state.subscribedPhotoDisplayId === displayId) return;
  if (state.photoUnsubscribe) {
    state.photoUnsubscribe();
    state.photoUnsubscribe = null;
  }
  state.subscribedPhotoDisplayId = displayId;
  if (state.cloudEnabled && state.user && state.firebaseApi?.subscribePhotos) {
    state.photoUnsubscribe = state.firebaseApi.subscribePhotos(displayId, (photos) => {
      state.cloudPhotosByDisplay[displayId] = photos;
      if (state.activeDetailId === displayId && !document.getElementById("detailModal").classList.contains("hidden")) {
        openDetailModal(displayId);
      } else {
        renderDisplaysList();
      }
    });
  }
}

async function uploadPhotoForDisplay(displayId, rawBase64, caption = "") {
  const uid = viewerUid();
  const displayName = (state.user?.displayName || "Twinkle Explorer").trim().slice(0, 60) || "Twinkle Explorer";
  const cleanCaption = String(caption || "").trim().slice(0, 120);

  if (state.cloudEnabled && state.user && state.firebaseApi?.uploadPhoto && !String(displayId).startsWith("local_")) {
    try {
      await state.firebaseApi.uploadPhoto(displayId, displayName, cleanCaption, rawBase64);
      pulseDisplays([displayId]);
      showToast("Real display photo uploaded & shared!");
      return;
    } catch (err) {
      console.warn("Cloud photo upload fallback:", err);
    }
  }

  const entry = {
    id: "photo_" + Math.random().toString(36).slice(2, 11),
    displayId,
    uploaderId: uid,
    uploaderName: displayName,
    caption: cleanCaption,
    imageBase64: rawBase64,
    createdAtMs: Date.now(),
  };
  const existing = Array.isArray(state.localPhotosByDisplay[displayId]) ? state.localPhotosByDisplay[displayId] : [];
  state.localPhotosByDisplay[displayId] = [entry, ...existing].slice(0, 12);
  writeJson(STORAGE_KEYS.photos, state.localPhotosByDisplay);
  broadcastLocalSync("photo_added");
  pulseDisplays([displayId]);
  showToast("Real display photo added!");
}

async function removePhotoFromDisplay(displayId, photoId) {
  if (state.cloudEnabled && state.user && state.firebaseApi?.deletePhoto) {
    try {
      await state.firebaseApi.deletePhoto(displayId, photoId);
    } catch {
      // Also clear local mirror below
    }
  }
  const existing = Array.isArray(state.localPhotosByDisplay[displayId]) ? state.localPhotosByDisplay[displayId] : [];
  state.localPhotosByDisplay[displayId] = existing.filter((p) => p.id !== photoId);
  writeJson(STORAGE_KEYS.photos, state.localPhotosByDisplay);
  if (Array.isArray(state.cloudPhotosByDisplay[displayId])) {
    state.cloudPhotosByDisplay[displayId] = state.cloudPhotosByDisplay[displayId].filter((p) => p.id !== photoId);
  }
  broadcastLocalSync("photo_deleted");
  renderDisplaysList();
  if (state.activeDetailId === displayId) openDetailModal(displayId);
  showToast("Photo removed.");
}

function openPhotoLightbox(display, photo) {
  state.activeLightboxPhoto = { display, photo };
  const img = document.getElementById("lightboxImg");
  img.src = photoDataUrlFromBase64(photo.imageBase64);
  img.alt = photo.caption || display.title;
  const capEl = document.getElementById("lightboxCaption");
  if (photo.caption) {
    capEl.textContent = photo.caption;
    capEl.classList.remove("hidden");
  } else {
    capEl.classList.add("hidden");
  }
  document.getElementById("lightboxMeta").textContent = `Shared by ${photo.uploaderName || "Community"}`;
  const uid = viewerUid();
  const canDelete = photo.uploaderId === uid || display.ownerId === uid;
  const delBtn = document.getElementById("lightboxDeleteBtn");
  delBtn.classList.toggle("hidden", !canDelete);
  document.getElementById("photoLightboxModal").classList.remove("hidden");
}

function closePhotoLightbox() {
  state.activeLightboxPhoto = null;
  document.getElementById("photoLightboxModal").classList.add("hidden");
}

function openDetailModal(id) {
  const d = allDisplays().find((x) => x.id === id);
  if (!d) return;
  state.activeDetailId = id;
  ensureModalPhotoSubscription(id);
  const uid = viewerUid();
  const isPublic = isLocationPublic(d, uid);
  const cat = categoryBadge(d.listingCategory);

  document.getElementById("detailCategoryBadge").className = `badge ${cat.cls}`;
  document.getElementById("detailCategoryBadge").textContent = cat.text;
  document.getElementById("detailTitle").textContent = d.title;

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

  const communityUnlocked = Boolean(!state.cloudEnabled || state.user || d.showcaseSeed);
  const approaches = effectiveApproachOptions(d).map((a) => APPROACH_LABELS[a] || a);
  const rawTags = effectiveCommunityTags(d);
  const tags = rawTags.map((t) => TAG_LABELS[t] || t);
  const hasFreePantry = rawTags.includes("PANTRY_STOCKED") || rawTags.includes("LITTLE_FREE_LIBRARY");
  const ownerFlag = isHomeOwner(d, uid);
  const onSiteFlag = isWithinExactLocation(state.currentLocation, d.latitude, d.longitude);
  const canToggleCarol = ownerFlag || onSiteFlag;
  const carolingNow = acceptsCarolers(d);
  const photos = getPhotosForDisplay(d.id);

  const inRoute = state.selectedStopIds.includes(d.id);
  const cheers = effectiveCheers(d);
  const tier = getCheerTier(cheers);
  const streetViewUrl = `https://www.google.com/maps/@?api=1&map_action=pano&viewpoint=${encodeURIComponent(d.latitude + "," + d.longitude)}`;

  document.getElementById("detailBody").innerHTML = `
    ${d.listingCategory === "DRIVE_BY_CHEER" ? `<p class="info-callout"><strong>Drive-By Cheer Spot:</strong> Pinned by an admiring passerby for curbside street viewing. Please stay in your vehicle or on public sidewalks and respect private property.</p>` : ""}
    <div class="badges-row">
      <span class="badge ${tier.badgeCls}">${escapeHtml(cheerProgressLabel(cheers))}</span>
      ${d.photoUrl && !photos.length ? `<span class="badge badge-muted">Landmark Photo</span>` : ""}
      ${photos.length ? `<span class="badge badge-green">${photos.length} Community Photo${photos.length === 1 ? "" : "s"}</span>` : ""}
    </div>
    <p><strong>Area:</strong> ${escapeHtml(d.neighborhood)} &bull; <strong>Hours:</strong> ${escapeHtml(d.viewingHours || "5:30 PM – 10:00 PM")}</p>
    ${formatDistanceFromUser(d) ? `<p><strong>Distance:</strong> ${escapeHtml(formatDistanceFromUser(d))}</p>` : `<p class="muted">Tap My dot to see how far this is from you.</p>`}
    ${formatRouteLegDistance(d) ? `<p><strong>Route:</strong> ${escapeHtml(formatRouteLegDistance(d))}</p>` : ""}
    <p><strong>Address:</strong> ${isPublic ? escapeHtml(d.addressLabel) : "Address hidden by host (location opt-in unchecked)"}</p>
    <p><strong>Approach:</strong> ${isPublic ? (approaches.length ? escapeHtml(approaches.join(" • ")) : "View from the car") : "Approach status hidden by host"}</p>
    ${d.radioFrequency ? `<p><strong>FM Radio:</strong> ${escapeHtml(d.radioFrequency)}</p>` : ""}
    <p>${escapeHtml(d.description)}</p>
    ${d.parkingTip ? `<p class="muted"><strong>Parking &amp; Tips:</strong> ${escapeHtml(d.parkingTip)}</p>` : ""}
    ${d.hostNote ? `<div class="card subtle-card"><strong>Note:</strong> ${escapeHtml(d.hostNote)}</div>` : ""}

    <div class="photo-gallery-section">
      <div class="photo-gallery-header">
        <div>
          <strong>Real Location Photos</strong>
          <div class="muted">No photos of children. Outdoor light displays only.</div>
        </div>
        <label class="btn-sm btn-secondary photo-upload-label" for="modalPhotoUploadInput">
          + Add Real Photo
          <input type="file" id="modalPhotoUploadInput" accept="image/*" class="hidden" />
        </label>
      </div>
      ${
        photos.length
          ? `<div class="photo-gallery-strip">${photos
              .map(
                (p, idx) => `
              <button type="button" class="photo-thumb-btn" data-photo-idx="${idx}" aria-label="View uploaded photo ${idx + 1}">
                <img src="${escapeHtml(photoDataUrlFromBase64(p.imageBase64))}" alt="${escapeHtml(p.caption || d.title)}" />
              </button>`
              )
              .join("")}</div>`
          : `<p class="muted">${
              d.photoUrl
                ? "Showing verified public landmark photo above. Visitors and hosts can also upload night-time photos here!"
                : "No real photos uploaded for this home yet. Be the first to snap the lights!"
            }</p>`
      }
    </div>

    <div class="caroler-toggle-card">
      <div class="caroler-toggle-row">
        <div>
          <strong>&#128276; Accepting Carolers</strong>
          <div class="muted">${carolingNow ? "Groups with an adult, please." : "Not currently flagged for caroling"}</div>
        </div>
        <label class="toggle-row ${canToggleCarol ? "" : "disabled"}">
          <input type="checkbox" id="modalCarolersToggle" ${carolingNow ? "checked" : ""} ${canToggleCarol ? "" : "disabled"} />
          <span>${carolingNow ? "On" : "Off"}</span>
        </label>
      </div>
      <small class="muted">${
        ownerFlag
          ? "You're the homeowner — toggle accepting carolers anytime."
          : onSiteFlag
            ? "Verified via live GPS at this location — you can toggle accepting carolers."
            : "Locked: only the homeowner or someone verified via live GPS at the exact location (within 75m) can toggle this."
      }</small>
      ${!canToggleCarol ? `<button type="button" class="btn-sm btn-secondary" id="modalVerifyCarolerGpsBtn">Verify GPS at Location</button>` : ""}
    </div>
    ${
      communityUnlocked || hasFreePantry
        ? (tags.length ? `<div class="badges-row">${tags.map((t) => `<span class="badge badge-green">${escapeHtml(t)}</span>`).join("")}</div>` : "")
        : `<p class="info-callout">Sign in with Google to view extra Community Details. Pantry &amp; community library info is always free.</p>`
    }
    <p class="terms-note">Hosts are responsible for following local laws and rules for any food or goods they share or sell.</p>
    <div class="btn-group">
      <button class="btn-secondary" id="modalCheerBtn" style="${tier.id !== "BASE" ? `border-color:${tier.color};` : ""}">${tier.isStar ? `&#9733; Cheer (${cheers})` : `Cheer (${cheers})`}</button>
      <button class="btn-primary" id="modalToggleRouteBtn">${inRoute ? "Remove from Route" : "Add to Evening Route"}</button>
      ${isPublic ? `<a class="btn-secondary link-btn" target="_blank" rel="noopener" href="https://www.google.com/maps/search/?api=1&query=${encodeURIComponent(d.latitude + "," + d.longitude)}">Directions</a>` : ""}
      ${isPublic ? `<a class="btn-secondary link-btn" target="_blank" rel="noopener" href="${streetViewUrl}">Street View</a>` : ""}
      <button class="btn-secondary" id="modalSupportBtn">Support the Map</button>
      <button class="btn-danger-outline" id="modalReportBtn">Report</button>
      <button class="btn-danger-outline" id="modalBlockBtn">Block</button>
      <button class="btn-close-red" id="modalBottomCloseBtn">Close</button>
    </div>`;

  document.getElementById("modalPhotoUploadInput")?.addEventListener("change", async (ev) => {
    const file = ev.target.files?.[0];
    if (!file) return;
    try {
      const b64 = await compressImageFileToBase64(file);
      const caption = window.prompt("Optional caption for this light display photo (max 120 chars):", "") ?? "";
      await uploadPhotoForDisplay(d.id, b64, caption);
      renderDisplaysList();
      openDetailModal(d.id);
    } catch (err) {
      showToast(err?.message || "Could not process selected photo.");
    } finally {
      ev.target.value = "";
    }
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
  document.getElementById("modalVerifyCarolerGpsBtn")?.addEventListener("click", () => {
    if (!navigator.geolocation) return showToast("GPS geolocation is unavailable in this browser.");
    navigator.geolocation.getCurrentPosition(
      (pos) => {
        const pt = { lat: pos.coords.latitude, lng: pos.coords.longitude };
        state.currentLocation = pt;
        renderMapOverlays();
        const dist = distanceMeters(pt.lat, pt.lng, d.latitude, d.longitude);
        if (dist <= EXACT_LOCATION_RADIUS_METERS) {
          showToast("Verified at exact location — Accepting Carolers toggle unlocked!");
        } else {
          showToast(`You are ~${Math.round(dist)}m away. Move within 75m of ${d.title} to toggle carolers.`);
        }
        openDetailModal(d.id);
      },
      () => showToast("Allow browser location permission to verify you're at the exact location."),
      { enableHighAccuracy: true, timeout: 8000 }
    );
  });
  document.getElementById("modalCheerBtn").addEventListener("click", () => toggleCheer(d.id));
  document.getElementById("modalToggleRouteBtn").addEventListener("click", () => {
    toggleStopInRoute(d.id);
    openDetailModal(d.id);
  });
  document.getElementById("modalSupportBtn").addEventListener("click", () => {
    showToast("Support the map slot (structure only — no payment active).");
  });
  document.getElementById("modalReportBtn").addEventListener("click", () => reportDisplay(d));
  document.getElementById("modalBlockBtn").addEventListener("click", () => {
    state.blockedIds.add(d.id);
    writeJson(STORAGE_KEYS.blocked, Array.from(state.blockedIds));
    state.selectedStopIds = state.selectedStopIds.filter((x) => x !== d.id);
    closeDetailModal();
    renderAll();
    showToast(`Blocked "${d.title}". Unblock anytime in My Lights.`);
  });
  document.getElementById("modalBottomCloseBtn").addEventListener("click", closeDetailModal);

  document.getElementById("detailModal").classList.remove("hidden");
}

function closeDetailModal() {
  state.activeDetailId = null;
  if (state.photoUnsubscribe) {
    state.photoUnsubscribe();
    state.photoUnsubscribe = null;
  }
  state.subscribedPhotoDisplayId = null;
  document.getElementById("detailModal").classList.add("hidden");
}

function openCruisePinModal(pinId) {
  const pin = state.cruisePins.find((p) => p.id === pinId);
  if (!pin) return;
  state.activeCruisePinId = pinId;
  document.getElementById("cruisePinMeta").innerHTML = `
    <strong>${escapeHtml(pin.addressLabel || "Captured along cruise")}</strong>
    <p class="muted">${escapeHtml(pin.neighborhood || "Along Cruise")} &bull; ${pin.latitude.toFixed(4)}, ${pin.longitude.toFixed(4)}</p>`;
  document.getElementById("cruisePinTitleInput").value = pin.title || "";
  document.getElementById("cruisePinNoteInput").value = pin.note || "";
  document.getElementById("cruisePinNoteCount").textContent = `${(pin.note || "").length}/140`;
  document.getElementById("cruisePinPublicCheck").checked = false;
  document.getElementById("cruisePinModal").classList.remove("hidden");
}

function closeCruisePinModal() {
  state.activeCruisePinId = null;
  document.getElementById("cruisePinModal").classList.add("hidden");
}

// Mutations & Actions
function toggleStopInRoute(id) {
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

async function toggleAcceptingCarolers(id, accepting) {
  const disp = allDisplays().find((x) => x.id === id);
  if (!disp) return;
  const uid = viewerUid();
  if (!canToggleCarolers(disp, uid, state.currentLocation)) {
    showToast("Only the homeowner or someone verified via live GPS at the exact location (within 75m) can toggle carolers.");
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
  const reason = window.prompt(`Report "${d.title}" — enter a brief reason (e.g., private driveway, expired, unsafe):`, "Needs review");
  if (!reason) return;
  if (state.cloudEnabled && state.user && state.firebaseApi) {
    try {
      await state.firebaseApi.addReport(d.id, reason);
      showToast("Thank you — report submitted for moderator review.");
      return;
    } catch {
      // Fallback toast below
    }
  }
  showToast("Thank you — safety report recorded.");
}

// Cruise Mode (foreground/in-tab only)
function toggleCruiseMode() {
  if (state.cruiseActive) {
    stopCruiseMode();
    return;
  }
  if (!navigator.geolocation) {
    showToast("GPS geolocation is unavailable in this browser.");
    return;
  }
  state.cruiseActive = true;
  let centered = false;
  state.cruiseWatchId = navigator.geolocation.watchPosition(
    (pos) => {
      const pt = { lat: pos.coords.latitude, lng: pos.coords.longitude, accuracy: pos.coords.accuracy };
      state.currentLocation = pt;
      checkNearDisplays(pt);
      const last = state.cruiseTrail[state.cruiseTrail.length - 1];
      if (!last || haversineMiles(last.lat, last.lng, pt.lat, pt.lng) >= 0.008) {
        state.cruiseTrail = [...state.cruiseTrail, pt].slice(-500);
      }
      if (!centered && map) {
        centered = true;
        map.setView([pt.lat, pt.lng], 15);
      }
      renderFloatingBars();
      renderMapOverlays();
    },
    () => showToast("Allow browser location permission to trace your cruise route."),
    { enableHighAccuracy: true, maximumAge: 3000, timeout: 10000 }
  );
  showToast("Cruise tracking started (active in this tab only). Tap Drop Pin when you pass lights!");
  renderAll();
}

function stopCruiseMode() {
  if (state.cruiseWatchId !== null && navigator.geolocation) {
    navigator.geolocation.clearWatch(state.cruiseWatchId);
  }
  state.cruiseWatchId = null;
  state.cruiseActive = false;
  showToast("Cruise tracking stopped. Your dropped pins stay saved.");
  renderAll();
}

async function reverseGeocodeOsm(lat, lng) {
  try {
    const res = await fetch(
      `https://nominatim.openstreetmap.org/reverse?format=jsonv2&lat=${encodeURIComponent(lat)}&lon=${encodeURIComponent(lng)}`
    );
    if (!res.ok) return null;
    const data = await res.json();
    const addr = data.address || {};
    const street = [addr.house_number, addr.road].filter(Boolean).join(" ") || data.display_name?.split(",")[0] || "";
    const neighborhood = addr.suburb || addr.neighbourhood || addr.city || addr.town || "Along Cruise";
    const formatted = [street, addr.city || addr.town, addr.state].filter(Boolean).join(", ") || data.display_name || "";
    return { street, neighborhood, formatted: formatted.slice(0, 160) };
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

async function dropCruisePin() {
  const getPt = () =>
    new Promise((resolve) => {
      if (state.currentLocation) {
        resolve(state.currentLocation);
        return;
      }
      if (!navigator.geolocation) {
        resolve(null);
        return;
      }
      navigator.geolocation.getCurrentPosition(
        (pos) => resolve({ lat: pos.coords.latitude, lng: pos.coords.longitude }),
        () => resolve(null),
        { enableHighAccuracy: true, timeout: 6000 }
      );
    });

  const pt = await getPt();
  if (!pt) {
    showToast("Waiting for GPS fix — make sure browser location is allowed.");
    return;
  }
  state.currentLocation = pt;
  const id = "pin_" + Math.random().toString(36).slice(2, 10);
  const num = state.cruisePins.length + 1;
  const pin = {
    id,
    latitude: pt.lat,
    longitude: pt.lng,
    title: `Pretty Lights #${num}`,
    addressLabel: `${pt.lat.toFixed(4)}, ${pt.lng.toFixed(4)}`,
    neighborhood: "Along Cruise",
    note: "",
    publishedDisplayId: null,
  };
  state.cruisePins = [...state.cruisePins, pin];
  writeJson(STORAGE_KEYS.cruisePins, state.cruisePins);
  renderAll();
  showToast(`Dropped Cruise Pin #${num}! Tap pin on the map to edit or share.`);

  const rev = await reverseGeocodeOsm(pt.lat, pt.lng);
  if (rev) {
    state.cruisePins = state.cruisePins.map((existing) =>
      existing.id === id
        ? {
            ...existing,
            title: rev.street ? `Drive-By Cheer: ${rev.street}`.slice(0, 80) : existing.title,
            addressLabel: rev.formatted || existing.addressLabel,
            neighborhood: rev.neighborhood || existing.neighborhood,
          }
        : existing
    );
    writeJson(STORAGE_KEYS.cruisePins, state.cruisePins);
    renderAll();
  }
}

// Form & Publishing
function canIncludeCarolersInForm() {
  const cat = document.getElementById("formCategory").value;
  if (cat !== "DRIVE_BY_CHEER") return true;
  if (!state.formLatLng) return false;
  return isWithinExactLocation(state.currentLocation, state.formLatLng.lat, state.formLatLng.lng);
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
  appLabel?.classList.toggle("disabled", !unlocked);
  if (tagCb) {
    tagCb.disabled = !unlocked;
    if (!unlocked) tagCb.checked = false;
  }
  tagLabel?.classList.toggle("disabled", !unlocked);
  document.getElementById("carolerFormLockHint")?.classList.toggle("hidden", unlocked);
  document.getElementById("verifyCarolerGpsFormBtn")?.classList.toggle("hidden", unlocked);
  document.getElementById("carolerTagLockHint")?.classList.toggle("hidden", unlocked);
}

function setFormRole(role) {
  const isCheer = role === "DRIVE_BY_CHEER";
  document.getElementById("roleHostBtn").classList.toggle("active", !isCheer);
  document.getElementById("roleCheerBtn").classList.toggle("active", isCheer);
  document.getElementById("driveByHelperNotice").classList.toggle("hidden", !isCheer);
  document.getElementById("formCategory").value = isCheer ? "DRIVE_BY_CHEER" : "NEIGHBORHOOD_HOME";
  document.getElementById("privacyHelperText").textContent = isCheer
    ? "Check to publish street coordinates for public curbside viewing. Address stays hidden otherwise."
    : "Unchecked: address and approach status stay hidden to other visitors until you opt in.";
  updateCarolerFormLockState();
}

async function saveDisplayModel(model) {
  if (state.cloudEnabled && state.user && state.firebaseApi) {
    try {
      const savedId = await state.firebaseApi.saveDisplay(model);
      showToast("Saved & synced to TwinkleMap!");
      return savedId;
    } catch (err) {
      showToast(err?.message || "Could not sync to cloud; saved locally instead.");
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
  if (state.cloudEnabled && !state.user) {
    showToast("Saved on this device. Sign in with Google to sync it to the map for everyone.");
  } else {
    showToast("Saved & live on TwinkleMap!");
  }
  return id;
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
  document.getElementById("formTitle").value = d.title;
  document.getElementById("formAddress").value = d.addressLabel;
  document.getElementById("formNeighborhood").value = d.neighborhood || "";
  document.getElementById("formHours").value = d.viewingHours || "5:30 PM – 10:00 PM";
  document.getElementById("formStyle").value = d.styleTag || "CLASSIC_WARM";
  document.getElementById("formRadio").value = d.radioFrequency || "";
  document.getElementById("formDescription").value = d.description || "";
  document.getElementById("formHostNote").value = d.hostNote || "";
  document.getElementById("noteCharCounter").textContent = `${(d.hostNote || "").length}/140`;
  document.getElementById("formOpenEve").checked = Boolean(d.openChristmasEve);
  document.getElementById("formOpenDay").checked = Boolean(d.openChristmasDay);
  document.getElementById("formShowPublicly").checked = Boolean(d.showLocationPublicly);
  document.getElementById("formFeaturedSlot").checked = Boolean(d.featuredRequested);
  const effApp = effectiveApproachOptions(d);
  const effTag = effectiveCommunityTags(d);
  document.querySelectorAll(".approach-cb").forEach((cb) => {
    cb.checked = effApp.includes(cb.value);
  });
  document.querySelectorAll(".tag-cb").forEach((cb) => {
    cb.checked = effTag.includes(cb.value);
  });
  updateCarolerFormLockState();
  document.getElementById("formCoordStatus").textContent = `Pinned at ${d.latitude.toFixed(4)}, ${d.longitude.toFixed(4)}`;
  switchTab("add");
}

function clearFormPhoto() {
  state.pendingFormPhotoBase64 = null;
  const input = document.getElementById("formPhotoInput");
  if (input) input.value = "";
  const preview = document.getElementById("formPhotoPreview");
  if (preview) preview.src = "";
  document.getElementById("formPhotoPreviewWrap")?.classList.add("hidden");
}

function resetForm() {
  state.editingDisplayId = null;
  state.formLatLng = null;
  document.getElementById("formHeading").textContent = "Add a Light Display or Drive-By Cheer";
  document.getElementById("cancelEditBtn").classList.add("hidden");
  document.getElementById("displayForm").reset();
  clearFormPhoto();
  document.getElementById("noteCharCounter").textContent = "0/140";
  document.getElementById("formCoordStatus").textContent = "Enter address and click Locate, or tap My dot.";
  setFormRole("NEIGHBORHOOD_HOME");
}

function switchTab(tabName) {
  document.querySelectorAll(".nav-btn").forEach((b) => b.classList.toggle("active", b.dataset.tab === tabName));
  document.getElementById("viewExplore").classList.toggle("active", tabName === "explore");
  document.getElementById("viewRoute").classList.toggle("active", tabName === "route");
  document.getElementById("viewAdd").classList.toggle("active", tabName === "add");
  document.getElementById("viewSaved").classList.toggle("active", tabName === "saved");
  if (tabName === "explore" && map) setTimeout(() => map.invalidateSize(), 60);
  if (tabName === "route") renderRoutePlanner();
  if (tabName === "saved") renderSavedTab();
}

function renderAll() {
  renderChips();
  renderDisplaysList();
  renderFloatingBars();
  renderMapOverlays();
  if (state.activeDetailId && !document.getElementById("detailModal").classList.contains("hidden")) {
    const exists = allDisplays().some((d) => d.id === state.activeDetailId);
    if (exists) openDetailModal(state.activeDetailId);
  }
  if (document.getElementById("viewRoute").classList.contains("active")) renderRoutePlanner();
  if (document.getElementById("viewSaved").classList.contains("active")) renderSavedTab();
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
      const docs = snap.docs.map((docSnap) => ({ id: docSnap.id, ...docSnap.data() }));
      const changedIds = [];
      let addedTitle = null;
      let starredTitle = null;

      docs.forEach((docItem) => {
        if (state.pendingCloudCheers[docItem.id]) {
          delete state.pendingCloudCheers[docItem.id];
        }
        if (initialized) {
          const prev = prevById.get(docItem.id);
          if (!prev) {
            changedIds.push(docItem.id);
            if (!addedTitle) addedTitle = docItem.title;
          } else {
            const wasStar = getCheerTier(Number(prev.cheerCount) || 0).isStar;
            const nowStar = getCheerTier(Number(docItem.cheerCount) || 0).isStar;
            if ((Number(docItem.cheerCount) || 0) > (Number(prev.cheerCount) || 0) || prev.carolersOverride !== docItem.carolersOverride) {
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
        if (addedTitle) showToast(`Live update: "${addedTitle}" added to the map!`);
        else if (starredTitle) showToast(`★ "${starredTitle}" just turned into a Twinkle Star!`);
      }
      initialized = true;
      document.getElementById("modeStatusBadge").innerHTML = `<span class="live-dot"></span>Live Cloud Sync`;
      renderAll();
    },
    (err) => {
      console.warn("Firestore live stream paused:", err?.code || err?.message);
    }
  );
}

// Optional Firebase Web SDK loader (no cost unless config provided)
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
        const col = fsMod.collection(db, "displays");
        const payload = { ...model, ownerId: uid, updatedAt: fsMod.serverTimestamp() };
        delete payload.id;
        delete payload.showcaseSeed;
        if (model.id && !model.id.startsWith("local_")) {
          await fsMod.setDoc(fsMod.doc(db, "displays", model.id), payload, { merge: true });
          return model.id;
        }
        payload.createdAt = fsMod.serverTimestamp();
        payload.cheerCount = 0;
        const ref = await fsMod.addDoc(col, payload);
        return ref.id;
      },
      cheerDisplay: (id) =>
        fsMod.updateDoc(fsMod.doc(db, "displays", id), {
          cheerCount: fsMod.increment(1),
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
      addReport: (displayId, reason) =>
        fsMod.addDoc(fsMod.collection(db, "reports"), {
          displayId,
          reporterId: auth.currentUser.uid,
          reason: reason.slice(0, 80),
          createdAt: fsMod.serverTimestamp(),
        }),
    };

    authMod.onAuthStateChanged(auth, (user) => {
      state.user = user || null;
      document.getElementById("authBtnLabel").textContent = user ? (user.displayName?.split(" ")[0] || "Account") : "Google Sign-In";
      if (user) {
        attachPublicSnapshotStream(db, fsMod);
        enterApp();
      } else if (unsubscribePublicStream) {
        unsubscribePublicStream();
        unsubscribePublicStream = null;
      }
      renderAll();
    });
  } catch (err) {
    console.warn("Firebase web setup skipped:", err);
  }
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
        noticeEl.textContent = "Google Sign-In activates once your Firebase Web config is added. Tap \"Enter Map (Use as Guest)\" above to explore, cheer, and pin lights right away!";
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

  document.getElementById("brandHomeBtn")?.addEventListener("click", () => {
    showEntryPage();
  });

  document.querySelectorAll(".nav-btn").forEach((btn) =>
    btn.addEventListener("click", () => switchTab(btn.dataset.tab))
  );

  document.getElementById("searchInput").addEventListener("input", (e) => {
    state.searchQuery = e.target.value;
    renderDisplaysList();
    renderMapOverlays();
  });

  document.getElementById("mapStyleBtn").addEventListener("click", () => {
    state.nightMap = !state.nightMap;
    localStorage.setItem(STORAGE_KEYS.nightMap, String(state.nightMap));
    applyMapTiles();
  });

  document.getElementById("shareAppBtn").addEventListener("click", async () => {
    const shareUrl = window.location.href;
    if (navigator.share) {
      try {
        await navigator.share({ title: "TwinkleMap", text: "Check out holiday lights near us on TwinkleMap!", url: shareUrl });
        return;
      } catch {
        // Fallback to clipboard copy
      }
    }
    await navigator.clipboard?.writeText(shareUrl);
    showToast("TwinkleMap link copied to clipboard!");
  });

  document.getElementById("authBtn").addEventListener("click", async () => {
    if (!state.cloudEnabled || !state.firebaseApi) {
      showToast("Running in free Local Browser Mode (add firebase-config.js to sync Google Sign-In & Firestore).");
      return;
    }
    if (state.user) await state.firebaseApi.signOut();
    else await state.firebaseApi.signIn();
  });

  // Optional first-visit install banner
  const installBannerEl = document.getElementById("installBanner");
  if (installBannerEl && !localStorage.getItem(STORAGE_KEYS.installDismissed)) {
    installBannerEl.classList.remove("hidden");
  }
  document.getElementById("bannerDismissBtn")?.addEventListener("click", () => {
    localStorage.setItem(STORAGE_KEYS.installDismissed, "1");
    installBannerEl?.classList.add("hidden");
  });
  document.getElementById("bannerCopyLinkBtn")?.addEventListener("click", async () => {
    await navigator.clipboard?.writeText(window.location.href);
    showToast("App link copied!");
  });

  // Mobile map/list toggle
  const exploreLayout = document.querySelector(".explore-layout");
  document.getElementById("mobileShowListBtn").addEventListener("click", () => {
    exploreLayout.classList.add("show-list");
  });
  document.getElementById("mobileToggleMapBtn").addEventListener("click", () => {
    exploreLayout.classList.remove("show-list");
    if (map) setTimeout(() => map.invalidateSize(), 60);
  });

  // Cruise & Multi-select
  document.getElementById("cruiseChip").addEventListener("click", toggleCruiseMode);
  document.getElementById("stopCruiseBtn").addEventListener("click", stopCruiseMode);
  document.getElementById("dropPinBtn").addEventListener("click", dropCruisePin);
  document.getElementById("clearTrailBtn").addEventListener("click", () => {
    state.cruiseTrail = [];
    renderAll();
  });
  document.getElementById("multiSelectChip").addEventListener("click", () => {
    state.multiSelectMode = !state.multiSelectMode;
    renderAll();
  });

  updateLocateButton();
  document.getElementById("locateMeBtn").addEventListener("click", () => locateMe(true));

  document.getElementById("openRouteTabBtn").addEventListener("click", () => switchTab("route"));

  // Route Planner controls
  document.getElementById("optAutoOptimize").addEventListener("change", (e) => {
    state.autoOptimize = e.target.checked;
    renderAll();
  });
  // Wording Grace asked for; index.html still says "Round-trip back to
  // start", so relabel here until that file is next uploaded.
  const roundTripLabel = document.querySelector("#optRoundTrip")?.closest("label")?.querySelector("span");
  if (roundTripLabel) roundTripLabel.textContent = "Loop back to start (finish where you started)";
  document.getElementById("optRoundTrip").addEventListener("change", (e) => {
    state.roundTrip = e.target.checked;
    renderAll();
  });
  document.getElementById("optStartMyLocation").addEventListener("change", (e) => {
    state.startAtCurrentLocation = e.target.checked;
    if (e.target.checked && !state.currentLocation && navigator.geolocation) {
      navigator.geolocation.getCurrentPosition((pos) => {
        state.currentLocation = { lat: pos.coords.latitude, lng: pos.coords.longitude };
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
    state.selectedStopIds = [];
    renderAll();
  });
  injectNamedCruiseChips();

  // Form listeners
  document.getElementById("roleHostBtn").addEventListener("click", () => setFormRole("NEIGHBORHOOD_HOME"));
  document.getElementById("roleCheerBtn").addEventListener("click", () => setFormRole("DRIVE_BY_CHEER"));
  document.getElementById("formCategory").addEventListener("change", updateCarolerFormLockState);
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
    document.getElementById("formCoordStatus").textContent = `Located: ${hit.lat.toFixed(4)}, ${hit.lng.toFixed(4)}`;
    updateCarolerFormLockState();
  });
  document.getElementById("useMyGpsFormBtn").addEventListener("click", () => {
    if (!navigator.geolocation) return showToast("GPS unavailable.");
    navigator.geolocation.getCurrentPosition(async (pos) => {
      const pt = { lat: pos.coords.latitude, lng: pos.coords.longitude };
      state.currentLocation = pt;
      state.formLatLng = pt;
      document.getElementById("formCoordStatus").textContent = `GPS pinned: ${pt.lat.toFixed(4)}, ${pt.lng.toFixed(4)}`;
      updateCarolerFormLockState();
      const rev = await reverseGeocodeOsm(pt.lat, pt.lng);
      if (rev) {
        if (!document.getElementById("formAddress").value.trim()) document.getElementById("formAddress").value = rev.formatted;
        if (!document.getElementById("formNeighborhood").value.trim()) document.getElementById("formNeighborhood").value = rev.neighborhood;
      }
    });
  });
  document.getElementById("verifyCarolerGpsFormBtn")?.addEventListener("click", () => {
    if (!navigator.geolocation) return showToast("GPS unavailable.");
    if (!state.formLatLng) return showToast("Pin or locate the street address first.");
    navigator.geolocation.getCurrentPosition(
      (pos) => {
        const pt = { lat: pos.coords.latitude, lng: pos.coords.longitude };
        state.currentLocation = pt;
        updateCarolerFormLockState();
        const dist = distanceMeters(pt.lat, pt.lng, state.formLatLng.lat, state.formLatLng.lng);
        if (dist <= EXACT_LOCATION_RADIUS_METERS) {
          showToast("Verified at exact location — Accepting Carolers unlocked!");
        } else {
          showToast(`You are ~${Math.round(dist)}m away; must be within 75m of the pinned spot.`);
        }
      },
      () => showToast("Allow browser location permission to verify exact location."),
      { enableHighAccuracy: true, timeout: 8000 }
    );
  });

  document.getElementById("formPhotoInput")?.addEventListener("change", async (ev) => {
    const file = ev.target.files?.[0];
    if (!file) return;
    try {
      const b64 = await compressImageFileToBase64(file);
      state.pendingFormPhotoBase64 = b64;
      const preview = document.getElementById("formPhotoPreview");
      if (preview) preview.src = photoDataUrlFromBase64(b64);
      document.getElementById("formPhotoPreviewWrap")?.classList.remove("hidden");
    } catch (err) {
      clearFormPhoto();
      showToast(err?.message || "Could not process selected photo.");
    }
  });
  document.getElementById("formRemovePhotoBtn")?.addEventListener("click", clearFormPhoto);

  document.getElementById("displayForm").addEventListener("submit", async (e) => {
    e.preventDefault();
    const address = document.getElementById("formAddress").value.trim();
    if (!state.formLatLng) {
      const hit = await geocodeOsm(address);
      if (!hit) return showToast("Please click Locate or My dot so we can place the pin.");
      state.formLatLng = { lat: hit.lat, lng: hit.lng };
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
    const model = {
      id: state.editingDisplayId,
      ownerId: viewerUid(),
      visibility: "PUBLIC",
      listingCategory: document.getElementById("formCategory").value,
      title: document.getElementById("formTitle").value.trim().slice(0, 80),
      addressLabel: address.slice(0, 160),
      neighborhood: document.getElementById("formNeighborhood").value.trim().slice(0, 60) || "Neighborhood",
      latitude: state.formLatLng.lat,
      longitude: state.formLatLng.lng,
      viewingHours: document.getElementById("formHours").value.trim() || "5:30 PM – 10:00 PM",
      styleTag: document.getElementById("formStyle").value,
      radioFrequency: document.getElementById("formRadio").value.trim() || null,
      description: document.getElementById("formDescription").value.trim() || "Community holiday light display.",
      hostNote: document.getElementById("formHostNote").value.trim().slice(0, 140) || null,
      approachOptions: approaches,
      openChristmasEve: document.getElementById("formOpenEve").checked,
      openChristmasDay: document.getElementById("formOpenDay").checked,
      communityTags: tags,
      showLocationPublicly: document.getElementById("formShowPublicly").checked,
      featuredRequested: document.getElementById("formFeaturedSlot").checked,
      carolersOverride: explicitCarolers,
      admissionType: "FREE",
      activeTonight: true,
      kidFriendly: true,
      walkThrough: approaches.includes("PARK_AND_WALK"),
      photoPreset: document.getElementById("formStyle").value === "MUSIC_SYNC" ? "MUSIC" : "CLASSIC",
      cheerCount: state.editingDisplayId ? (allDisplays().find((x) => x.id === state.editingDisplayId)?.cheerCount ?? 0) : 0,
    };
    const pendingPhoto = state.pendingFormPhotoBase64;
    const savedId = await saveDisplayModel(model);
    if (pendingPhoto && savedId) {
      await uploadPhotoForDisplay(savedId, pendingPhoto, model.title);
    }
    resetForm();
    renderAll();
    switchTab("explore");
    map?.setView([model.latitude, model.longitude], 15);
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
  document.getElementById("lightboxDeleteBtn")?.addEventListener("click", async () => {
    const active = state.activeLightboxPhoto;
    if (!active) return;
    closePhotoLightbox();
    await removePhotoFromDisplay(active.display.id, active.photo.id);
  });

  document.getElementById("closeCruisePinModalBtn").addEventListener("click", closeCruisePinModal);
  document.getElementById("cruisePinNoteInput").addEventListener("input", (e) => {
    document.getElementById("cruisePinNoteCount").textContent = `${e.target.value.length}/140`;
  });
  document.getElementById("cruisePinSaveNoteBtn").addEventListener("click", () => {
    const id = state.activeCruisePinId;
    const title = document.getElementById("cruisePinTitleInput").value.trim().slice(0, 80);
    const note = document.getElementById("cruisePinNoteInput").value.trim().slice(0, 140);
    state.cruisePins = state.cruisePins.map((p) => (p.id === id ? { ...p, title: title || p.title, note } : p));
    writeJson(STORAGE_KEYS.cruisePins, state.cruisePins);
    closeCruisePinModal();
    renderAll();
    showToast("Cruise pin note saved.");
  });
  document.getElementById("cruisePinDeleteBtn").addEventListener("click", () => {
    state.cruisePins = state.cruisePins.filter((p) => p.id !== state.activeCruisePinId);
    writeJson(STORAGE_KEYS.cruisePins, state.cruisePins);
    closeCruisePinModal();
    renderAll();
    showToast("Cruise pin removed.");
  });
  document.getElementById("publishCruisePinBtn").addEventListener("click", async () => {
    const pin = state.cruisePins.find((p) => p.id === state.activeCruisePinId);
    if (!pin) return;
    if (!document.getElementById("cruisePinPublicCheck").checked) {
      return showToast('Please check "I agree to show this location publicly" first.');
    }
    const title = document.getElementById("cruisePinTitleInput").value.trim().slice(0, 80);
    if (title.length < 3) return showToast("Enter a spot name of at least 3 characters.");
    const note = document.getElementById("cruisePinNoteInput").value.trim().slice(0, 140);

    const newId = await saveDisplayModel({
      ownerId: viewerUid(),
      visibility: "PUBLIC",
      listingCategory: "DRIVE_BY_CHEER",
      title,
      addressLabel: pin.addressLabel,
      neighborhood: pin.neighborhood || "Along Cruise",
      latitude: pin.latitude,
      longitude: pin.longitude,
      description: note || "Community Drive-By Cheer spotted from the street! Enjoy from your car and respect private property.",
      hostNote: note || null,
      showLocationPublicly: true,
      approachOptions: ["VIEW_FROM_CAR"],
      communityTags: ["EXTRA_WELCOME_DRIVE_BY"],
      admissionType: "FREE",
      viewingHours: "5:30 PM – 10:00 PM",
      styleTag: "CLASSIC_WARM",
      photoPreset: "CLASSIC",
      activeTonight: true,
      kidFriendly: true,
      walkThrough: false,
      cheerCount: 1,
    });
    state.cruisePins = state.cruisePins.map((p) => (p.id === pin.id ? { ...p, title, note, publishedDisplayId: newId } : p));
    writeJson(STORAGE_KEYS.cruisePins, state.cruisePins);
    closeCruisePinModal();
    renderAll();
    openDetailModal(newId);
  });
  document.getElementById("cruisePinFullEditorBtn").addEventListener("click", () => {
    const pin = state.cruisePins.find((p) => p.id === state.activeCruisePinId);
    if (!pin) return;
    const title = document.getElementById("cruisePinTitleInput").value.trim().slice(0, 80) || pin.title;
    const note = document.getElementById("cruisePinNoteInput").value.trim().slice(0, 140);
    closeCruisePinModal();
    resetForm();
    setFormRole("DRIVE_BY_CHEER");
    state.formLatLng = { lat: pin.latitude, lng: pin.longitude };
    document.getElementById("formTitle").value = title;
    document.getElementById("formAddress").value = pin.addressLabel || "";
    document.getElementById("formNeighborhood").value = pin.neighborhood || "";
    document.getElementById("formHostNote").value = note;
    document.getElementById("noteCharCounter").textContent = `${note.length}/140`;
    document.getElementById("formShowPublicly").checked = true;
    document.getElementById("formCoordStatus").textContent = `Pinned from cruise: ${pin.latitude.toFixed(4)}, ${pin.longitude.toFixed(4)}`;
    switchTab("add");
  });

  document.getElementById("supportOnePayBtn")?.addEventListener("click", async () => {
    try {
      await navigator.clipboard?.writeText("@grace-jackson-9");
      showToast("OnePay handle copied: @grace-jackson-9 — open OnePay to send a tip. Thank you!");
    } catch {
      showToast("Tip with OnePay: @grace-jackson-9. Thank you!");
    }
  });

  const handleExternalLocalSync = () => {
    state.userLocalDisplays = readJson(STORAGE_KEYS.userDisplays, []);
    state.cheeredMap = readJson(STORAGE_KEYS.cheers, {});
    state.carolersOverrides = readJson(STORAGE_KEYS.carolersOverrides, {});
    state.cruisePins = readJson(STORAGE_KEYS.cruisePins, []);
    state.localPhotosByDisplay = readJson(STORAGE_KEYS.photos, {});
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
      ev.key === STORAGE_KEYS.cruisePins ||
      ev.key === STORAGE_KEYS.photos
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
renderAll();
const deepLinkId = new URLSearchParams(window.location.search).get("display")?.trim();
if (deepLinkId) {
  enterApp();
  openDetailModal(deepLinkId);
}
initOptionalFirebase();
