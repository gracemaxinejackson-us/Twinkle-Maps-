import { DEFAULT_CENTER, STARTER_DISPLAYS } from "./displays.js";
import { FIREBASE_WEB_CONFIG, FIRESTORE_DATABASE_ID } from "./firebase-config.js";

const STORAGE_KEYS = {
  userDisplays: "twinkle_web_user_displays_v1",
  cruisePins: "twinkle_web_cruise_pins_v1",
  favorites: "twinkle_web_favorites_v1",
  blocked: "twinkle_web_blocked_v1",
  cheers: "twinkle_web_cheers_v1",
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

const PUBLIC_CATEGORIES = ["BIG_DISPLAY", "TICKETED_ATTRACTION", "SANTA_ACTIVITY"];
function effectiveApproachOptions(d) {
  const opts = [...(d.approachOptions || [])];
  if (PUBLIC_CATEGORIES.includes(d.listingCategory) && !opts.includes("ACCEPTING_CAROLERS")) {
    opts.push("ACCEPTING_CAROLERS");
  }
  return opts;
}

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

function isLocationPublic(display, viewerId) {
  return Boolean(display.showcaseSeed || display.showLocationPublicly || (viewerId && display.ownerId === viewerId));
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
  firebaseApi: null,
};

let map = null;
let baseTileLayer = null;
let refTileLayer = null;
let markersLayer = null;
let routeLayer = null;
let cruiseLayer = null;
let userLocMarker = null;
let toastTimer = null;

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
      const tags = new Set(d.communityTags || []);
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

  let totalMiles = 0;
  if (origin && ordered.length) {
    totalMiles += haversineMiles(origin.lat, origin.lng, ordered[0].latitude, ordered[0].longitude);
  }
  for (let i = 0; i < ordered.length - 1; i++) {
    totalMiles += haversineMiles(ordered[i].latitude, ordered[i].longitude, ordered[i + 1].latitude, ordered[i + 1].longitude);
  }
  if (state.roundTrip && ordered.length >= 2) {
    const endPt = origin || { lat: ordered[0].latitude, lng: ordered[0].longitude };
    const last = ordered[ordered.length - 1];
    totalMiles += haversineMiles(last.latitude, last.longitude, endPt.lat, endPt.lng);
  }
  const driveMinutes = Math.max(2, Math.round((totalMiles / 24) * 60));
  const totalMinutes = driveMinutes + ordered.length * state.dwellMinutes;

  return {
    ordered,
    totalMiles: Number(totalMiles.toFixed(1)),
    driveMinutes,
    totalMinutes,
    origin,
  };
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
  applyMapTiles();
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
    if (state.roundTrip && latLngs.length >= 2) latLngs.push(latLngs[0]);
    if (latLngs.length >= 2) {
      L.polyline(latLngs, { color: "#0e291f", weight: 8, opacity: 0.9 }).addTo(routeLayer);
      L.polyline(latLngs, { color: "#f6c453", weight: 4.5, opacity: 0.95 }).addTo(routeLayer);
    }
  }

  const uid = viewerUid();
  filteredDisplays().forEach((d) => {
    const stopNum = stopIdxMap.get(d.id);
    const carolerBell = isLocationPublic(d, uid) && effectiveApproachOptions(d).includes("ACCEPTING_CAROLERS");
    let bg = "#dc2626";
    if (stopNum) bg = "#f59e0b";
    else if (d.listingCategory === "DRIVE_BY_CHEER") bg = "#0284c7";
    else if (d.listingCategory === "BIG_DISPLAY") bg = "#16a34a";
    else if (d.listingCategory === "TICKETED_ATTRACTION") bg = "#7c3aed";
    else if (d.listingCategory === "SANTA_ACTIVITY") bg = "#db2777";

    const label = stopNum ? String(stopNum) : carolerBell ? "&#128276;" : (d.listingCategory === "DRIVE_BY_CHEER" ? "C" : "&#10022;");
    const icon = L.divIcon({
      className: "",
      html: `<div class="twinkle-pin" style="background:${bg};width:${stopNum ? 30 : 24}px;height:${stopNum ? 30 : 24}px;">${label}</div>`,
      iconSize: [stopNum ? 30 : 24, stopNum ? 30 : 24],
      iconAnchor: [stopNum ? 15 : 12, stopNum ? 15 : 12],
    });

    const marker = L.marker([d.latitude, d.longitude], { icon }).addTo(markersLayer);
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

  if (state.currentLocation) {
    if (userLocMarker) map.removeLayer(userLocMarker);
    userLocMarker = L.circleMarker([state.currentLocation.lat, state.currentLocation.lng], {
      radius: 7,
      color: "#fff",
      weight: 2,
      fillColor: "#38bdf8",
      fillOpacity: 1,
    }).addTo(map);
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
      const cheers = (d.cheerCount || 0) + (state.cheeredMap[d.id] ? 1 : 0);

      return `
        <article class="display-card" data-id="${escapeHtml(d.id)}">
          <div class="card-header">
            <div>
              <div class="badges-row">
                <span class="badge ${cat.cls}">${escapeHtml(cat.text)}</span>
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
            <button class="btn-sm btn-secondary" data-action="cheer" data-id="${escapeHtml(d.id)}">
              Cheer (${cheers})
            </button>
          </div>
        </article>`;
    })
    .join("");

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
      route.ordered.length >= 2
        ? `${route.totalMiles} mi • ${route.driveMinutes} min drive (${route.totalMinutes} min total)`
        : "Add 1 more stop to optimize";
  }
}

function renderRoutePlanner() {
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
    <p class="muted">${route.ordered.length} stops &bull; ~${route.totalMiles} miles &bull; ~${route.driveMinutes} min driving &bull; ~${route.totalMinutes} min total (with ${state.dwellMinutes} min/stop)</p>`;

  stopsList.innerHTML = route.ordered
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

  stopsList.querySelectorAll("[data-remove-stop]").forEach((btn) => {
    btn.addEventListener("click", () => toggleStopInRoute(btn.dataset.removeStop));
  });

  if (route.ordered.length >= 1) {
    exportRow.classList.remove("hidden");
    const coords = route.ordered.map((d) => `${d.latitude},${d.longitude}`);
    const originParam = route.origin ? `${route.origin.lat},${route.origin.lng}` : coords[0];
    const dest = state.roundTrip ? originParam : coords[coords.length - 1];
    const waypoints = (state.roundTrip ? coords : coords.slice(0, -1)).join("|");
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
function openDetailModal(id) {
  const d = allDisplays().find((x) => x.id === id);
  if (!d) return;
  state.activeDetailId = id;
  const uid = viewerUid();
  const isPublic = isLocationPublic(d, uid);
  const cat = categoryBadge(d.listingCategory);

  document.getElementById("detailCategoryBadge").className = `badge ${cat.cls}`;
  document.getElementById("detailCategoryBadge").textContent = cat.text;
  document.getElementById("detailTitle").textContent = d.title;

  const imgEl = document.getElementById("detailHeroImg");
  if (d.photoPreset === "MUSIC") imgEl.src = "./assets/house-music.jpg";
  else if (d.photoPreset === "WONDERLAND") imgEl.src = "./assets/house-wonderland.jpg";
  else imgEl.src = "./assets/house-classic.jpg";

  const communityUnlocked = Boolean(!state.cloudEnabled || state.user || d.showcaseSeed);
  const approaches = effectiveApproachOptions(d).map((a) => APPROACH_LABELS[a] || a);
  const tags = (d.communityTags || []).map((t) => TAG_LABELS[t] || t);
  const hasFreePantry = (d.communityTags || []).includes("PANTRY_STOCKED") || (d.communityTags || []).includes("LITTLE_FREE_LIBRARY");

  const inRoute = state.selectedStopIds.includes(d.id);

  document.getElementById("detailBody").innerHTML = `
    ${d.listingCategory === "DRIVE_BY_CHEER" ? `<p class="info-callout"><strong>Drive-By Cheer Spot:</strong> Pinned by an admiring passerby for curbside street viewing. Please stay in your vehicle or on public sidewalks and respect private property.</p>` : ""}
    <p><strong>Area:</strong> ${escapeHtml(d.neighborhood)} &bull; <strong>Hours:</strong> ${escapeHtml(d.viewingHours || "5:30 PM – 10:00 PM")}</p>
    <p><strong>Address:</strong> ${isPublic ? escapeHtml(d.addressLabel) : "Address hidden by host (location opt-in unchecked)"}</p>
    <p><strong>Approach:</strong> ${isPublic ? (approaches.length ? escapeHtml(approaches.join(" • ")) : "View from the car") : "Approach status hidden by host"}</p>
    ${d.radioFrequency ? `<p><strong>FM Radio:</strong> ${escapeHtml(d.radioFrequency)}</p>` : ""}
    <p>${escapeHtml(d.description)}</p>
    ${d.parkingTip ? `<p class="muted"><strong>Parking &amp; Tips:</strong> ${escapeHtml(d.parkingTip)}</p>` : ""}
    ${d.hostNote ? `<div class="card subtle-card"><strong>Note:</strong> ${escapeHtml(d.hostNote)}</div>` : ""}
    ${
      communityUnlocked || hasFreePantry
        ? (tags.length ? `<div class="badges-row">${tags.map((t) => `<span class="badge badge-green">${escapeHtml(t)}</span>`).join("")}</div>` : "")
        : `<p class="info-callout">Sign in with Google to view extra Community Details. Pantry &amp; community library info is always free.</p>`
    }
    <p class="terms-note">Hosts are responsible for following local laws and rules for any food or goods they share or sell.</p>
    <div class="btn-group">
      <button class="btn-primary" id="modalToggleRouteBtn">${inRoute ? "Remove from Route" : "Add to Evening Route"}</button>
      ${isPublic ? `<a class="btn-secondary link-btn" target="_blank" rel="noopener" href="https://www.google.com/maps/search/?api=1&query=${encodeURIComponent(d.latitude + "," + d.longitude)}">Directions</a>` : ""}
      <button class="btn-secondary" id="modalSupportBtn">Support the Map</button>
      <button class="btn-danger-outline" id="modalReportBtn">Report</button>
      <button class="btn-danger-outline" id="modalBlockBtn">Block</button>
    </div>`;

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

  document.getElementById("detailModal").classList.remove("hidden");
}

function closeDetailModal() {
  state.activeDetailId = null;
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

function toggleCheer(id) {
  state.cheeredMap[id] = !state.cheeredMap[id];
  writeJson(STORAGE_KEYS.cheers, state.cheeredMap);
  renderDisplaysList();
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
      const pt = { lat: pos.coords.latitude, lng: pos.coords.longitude };
      state.currentLocation = pt;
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
function setFormRole(role) {
  const isCheer = role === "DRIVE_BY_CHEER";
  document.getElementById("roleHostBtn").classList.toggle("active", !isCheer);
  document.getElementById("roleCheerBtn").classList.toggle("active", isCheer);
  document.getElementById("driveByHelperNotice").classList.toggle("hidden", !isCheer);
  document.getElementById("formCategory").value = isCheer ? "DRIVE_BY_CHEER" : "NEIGHBORHOOD_HOME";
  document.getElementById("privacyHelperText").textContent = isCheer
    ? "Check to publish street coordinates for public curbside viewing. Address stays hidden otherwise."
    : "Unchecked: address and approach status stay hidden to other visitors until you opt in.";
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
  showToast("Saved to TwinkleMap!");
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
  document.querySelectorAll(".approach-cb").forEach((cb) => {
    cb.checked = (d.approachOptions || []).includes(cb.value);
  });
  document.querySelectorAll(".tag-cb").forEach((cb) => {
    cb.checked = (d.communityTags || []).includes(cb.value);
  });
  document.getElementById("formCoordStatus").textContent = `Pinned at ${d.latitude.toFixed(4)}, ${d.longitude.toFixed(4)}`;
  switchTab("add");
}

function resetForm() {
  state.editingDisplayId = null;
  state.formLatLng = null;
  document.getElementById("formHeading").textContent = "Add a Light Display or Drive-By Cheer";
  document.getElementById("cancelEditBtn").classList.add("hidden");
  document.getElementById("displayForm").reset();
  document.getElementById("noteCharCounter").textContent = "0/140";
  document.getElementById("formCoordStatus").textContent = "Enter address and click Locate, or tap My GPS.";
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
  if (document.getElementById("viewRoute").classList.contains("active")) renderRoutePlanner();
  if (document.getElementById("viewSaved").classList.contains("active")) renderSavedTab();
}

// Optional Firebase Web SDK loader (no cost unless config provided)
async function initOptionalFirebase() {
  if (!FIREBASE_WEB_CONFIG || !FIREBASE_WEB_CONFIG.apiKey) {
    document.getElementById("modeStatusBadge").textContent = "Local Browser Mode";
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

    document.getElementById("modeStatusBadge").textContent = "Cloud Sync Ready";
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
        const ref = await fsMod.addDoc(col, payload);
        return ref.id;
      },
      deleteDisplay: (id) => fsMod.deleteDoc(fsMod.doc(db, "displays", id)),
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
        const q = fsMod.query(fsMod.collection(db, "displays"), fsMod.where("visibility", "==", "PUBLIC"));
        fsMod.onSnapshot(q, (snap) => {
          state.cloudDisplays = snap.docs.map((doc) => ({ id: doc.id, ...doc.data() }));
          renderAll();
        });
      }
      renderAll();
    });
  } catch (err) {
    console.warn("Firebase web setup skipped:", err);
  }
}

// Event Bindings & Boot
function wireEvents() {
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
      showToast("You're exploring as a guest — the full map works, and spots you add save on this device.");
      return;
    }
    if (state.user) await state.firebaseApi.signOut();
    else await state.firebaseApi.signIn();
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

  document.getElementById("locateMeBtn").addEventListener("click", () => {
    if (!navigator.geolocation) return showToast("GPS unavailable.");
    navigator.geolocation.getCurrentPosition(
      (pos) => {
        state.currentLocation = { lat: pos.coords.latitude, lng: pos.coords.longitude };
        map?.setView([state.currentLocation.lat, state.currentLocation.lng], 14);
        renderMapOverlays();
      },
      () => showToast("Allow location access to center the map.")
    );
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

  // Form listeners
  document.getElementById("roleHostBtn").addEventListener("click", () => setFormRole("NEIGHBORHOOD_HOME"));
  document.getElementById("roleCheerBtn").addEventListener("click", () => setFormRole("DRIVE_BY_CHEER"));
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
  });
  document.getElementById("useMyGpsFormBtn").addEventListener("click", () => {
    if (!navigator.geolocation) return showToast("GPS unavailable.");
    navigator.geolocation.getCurrentPosition(async (pos) => {
      const pt = { lat: pos.coords.latitude, lng: pos.coords.longitude };
      state.formLatLng = pt;
      document.getElementById("formCoordStatus").textContent = `GPS pinned: ${pt.lat.toFixed(4)}, ${pt.lng.toFixed(4)}`;
      const rev = await reverseGeocodeOsm(pt.lat, pt.lng);
      if (rev) {
        if (!document.getElementById("formAddress").value.trim()) document.getElementById("formAddress").value = rev.formatted;
        if (!document.getElementById("formNeighborhood").value.trim()) document.getElementById("formNeighborhood").value = rev.neighborhood;
      }
    });
  });

  document.getElementById("displayForm").addEventListener("submit", async (e) => {
    e.preventDefault();
    const address = document.getElementById("formAddress").value.trim();
    if (!state.formLatLng) {
      const hit = await geocodeOsm(address);
      if (!hit) return showToast("Please click Locate or My GPS so we can place the pin.");
      state.formLatLng = { lat: hit.lat, lng: hit.lng };
    }
    const approaches = Array.from(document.querySelectorAll(".approach-cb:checked")).map((c) => c.value);
    const tags = Array.from(document.querySelectorAll(".tag-cb:checked")).map((c) => c.value);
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
      admissionType: "FREE",
      activeTonight: true,
      kidFriendly: true,
      walkThrough: approaches.includes("PARK_AND_WALK"),
      photoPreset: document.getElementById("formStyle").value === "MUSIC_SYNC" ? "MUSIC" : "CLASSIC",
      cheerCount: 1,
    };
    const savedId = await saveDisplayModel(model);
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

  document.getElementById("supportMapBtn").addEventListener("click", () => {
    showToast("Support the Map button ready (structure only — no payments active).");
  });

  if ("serviceWorker" in navigator) {
    navigator.serviceWorker.register("./sw.js").catch(() => {});
  }
}

initMap();
wireEvents();
renderAll();
initOptionalFirebase();
/* First-visit welcome overlay + "How TwinkleMap works" panel.
   The install banner is gone; this overlay is the first impression now.
   Dismissal is remembered in localStorage so it only appears once. */
const WELCOME_DISMISSED_KEY = "twinklemap-welcome-dismissed-v1";

function welcomeContentHTML(headingId) {
  return `
    <h2 id="${headingId}">✨ Welcome to TwinkleMap</h2>
    <p class="welcome-sub">Real Christmas lights, mapped by real neighbors.</p>
    <ul class="welcome-bullets">
      <li><span class="bullet-emoji" aria-hidden="true">🎄</span><span>Find displays near you and build your route</span></li>
      <li><span class="bullet-emoji" aria-hidden="true">🔔</span><span>A bell means that house welcomes carolers</span></li>
      <li><span class="bullet-emoji" aria-hidden="true">🏠</span><span>Add your own house — and show it off with a photo</span></li>
    </ul>
    <p class="welcome-note">Free, nothing to download — look around all you want. Adding your house just asks for an email, so we can credit you for it.</p>`;
}

function welcomeDismissed() {
  try {
    return localStorage.getItem(WELCOME_DISMISSED_KEY) === "1";
  } catch (err) {
    return false;
  }
}

function rememberWelcomeDismissed() {
  try {
    localStorage.setItem(WELCOME_DISMISSED_KEY, "1");
  } catch (err) {
    /* Private browsing: the overlay just shows again next visit. */
  }
}

function dismissWelcomeOverlay() {
  rememberWelcomeDismissed();
  document.getElementById("welcomeOverlay")?.classList.add("hidden");
}

function openHowPanel() {
  document.getElementById("howPanel")?.classList.remove("hidden");
  document.getElementById("howPanelClose")?.focus();
}

function closeHowPanel() {
  document.getElementById("howPanel")?.classList.add("hidden");
}

function initWelcomeExperience() {
  const actions = document.querySelector(".topbar-actions");
  if (actions && !document.getElementById("infoBtn")) {
    actions.insertAdjacentHTML(
      "beforeend",
      `<button id="infoBtn" class="info-btn" type="button" aria-label="How TwinkleMap works" title="How TwinkleMap works"><span class="info-sparkle" aria-hidden="true">✦</span><span aria-hidden="true">i</span><span class="info-badge" aria-hidden="true">!</span></button>`
    );
    document.getElementById("infoBtn").addEventListener("click", openHowPanel);
  }

  if (!document.getElementById("welcomeOverlay")) {
    document.body.insertAdjacentHTML(
      "beforeend",
      `<div id="welcomeOverlay" class="welcome-overlay hidden" role="dialog" aria-modal="true" aria-labelledby="welcomeTitle">
        <div class="welcome-card">
          <button class="welcome-close" type="button" aria-label="Close welcome message">×</button>
          ${welcomeContentHTML("welcomeTitle")}
          <button class="welcome-cta" type="button">Show me the lights →</button>
          <button class="welcome-more" type="button">How TwinkleMap works</button>
        </div>
      </div>`
    );
    const overlay = document.getElementById("welcomeOverlay");
    overlay.querySelector(".welcome-cta").addEventListener("click", dismissWelcomeOverlay);
    overlay.querySelector(".welcome-close").addEventListener("click", dismissWelcomeOverlay);
    overlay.querySelector(".welcome-more").addEventListener("click", openHowPanel);
    overlay.addEventListener("click", (event) => {
      if (event.target === overlay) dismissWelcomeOverlay();
    });
  }

  if (!document.getElementById("howPanel")) {
    document.body.insertAdjacentHTML(
      "beforeend",
      `<div id="howPanel" class="welcome-overlay hidden" role="dialog" aria-modal="true" aria-labelledby="howTitle">
        <div class="welcome-card">
          <button class="welcome-close" type="button" aria-label="Close How TwinkleMap works">×</button>
          <h2 id="howTitle">How TwinkleMap works</h2>
          ${welcomeContentHTML("howWelcomeTitle")}
          <div class="welcome-section">
            <h3>🔔 The bell means carolers welcome</h3>
            <p>A bell on a display means that house welcomes carolers. Stop, sing a song, and say hello — they put the bell there because they want you to.</p>
            <h3>🎃 Halloween on Christmas</h3>
            <p>TwinkleMap works a bit like Halloween: hosts can welcome carolers and drive-by visitors, just like a Halloween stop — but for Christmas. Some houses invite you to park and walk up; others are best enjoyed from the car with the windows down. Check the tags on each display to see how its hosts like to be visited.</p>
          </div>
          <button class="welcome-cta" type="button" id="howPanelAddHouse">+ Add your house</button>
          <p class="welcome-tip"><strong>Quiet tip:</strong> you can add TwinkleMap to your home screen so it opens like an app. On iPhone (Safari), tap Share → Add to Home Screen. On Android (Chrome), tap the menu (⋮) → Add to Home Screen.</p>
          <button class="welcome-more" type="button" id="howPanelClose">Got it — back to the lights</button>
        </div>
      </div>`
    );
    const panel = document.getElementById("howPanel");
    panel.querySelector(".welcome-close").addEventListener("click", closeHowPanel);
    panel.querySelector("#howPanelClose").addEventListener("click", closeHowPanel);
    panel.querySelector("#howPanelAddHouse").addEventListener("click", () => {
      closeHowPanel();
      switchTab("add");
    });
    panel.addEventListener("click", (event) => {
      if (event.target === panel) closeHowPanel();
    });
  }

  document.addEventListener("keydown", (event) => {
    if (event.key !== "Escape") return;
    if (!document.getElementById("howPanel")?.classList.contains("hidden")) {
      closeHowPanel();
    } else if (!document.getElementById("welcomeOverlay")?.classList.contains("hidden")) {
      dismissWelcomeOverlay();
    }
  });

  if (!welcomeDismissed()) {
    document.getElementById("welcomeOverlay")?.classList.remove("hidden");
    document.querySelector("#welcomeOverlay .welcome-cta")?.focus();
  }
}

initWelcomeExperience();
/* Focus fix: opening the panel focuses its close (×) button at the top,
   so the panel opens at the top instead of scrolling to the bottom button.
   (Function declarations are hoisted, so this later declaration is the
   one the info button's listener calls.) */
function openHowPanel() {
  document.getElementById("howPanel")?.classList.remove("hidden");
  document.querySelector("#howPanel .welcome-close")?.focus();
}
