import { initializeApp, getApps } from "https://www.gstatic.com/firebasejs/13.4.0/firebase-app.js";
import {
  getAuth,
  setPersistence,
  browserLocalPersistence,
  GoogleAuthProvider,
  EmailAuthProvider,
  signInWithPopup,
  signInWithEmailAndPassword,
  createUserWithEmailAndPassword,
  reauthenticateWithCredential,
  updatePassword,
  linkWithCredential,
  signOut,
  deleteUser
} from "https://www.gstatic.com/firebasejs/13.4.0/firebase-auth.js";
import {
  getFirestore,
  collection,
  doc,
  getDoc,
  getDocs,
  setDoc,
  deleteDoc,
  query,
  where,
  writeBatch
} from "https://www.gstatic.com/firebasejs/13.4.0/firebase-firestore.js";
import {
  getAI,
  GoogleAIBackend,
  getGenerativeModel,
  Schema
} from "https://www.gstatic.com/firebasejs/13.4.0/firebase-ai.js";

const cfg = window.__KLASS_FIREBASE_CONFIG__ || {};
const hasConfig = Boolean(cfg.apiKey && cfg.projectId);

let firebaseApp = null;
let auth = null;
let aiService = null;
const firestoreInstances = []; // [{ label: string, db: Firestore }]
let lastWorkingDbIndex = 0;

function initFirebase() {
  if (!hasConfig) {
    console.warn("[KlassWebFirebase] Missing __KLASS_FIREBASE_CONFIG__");
    return;
  }
  try {
    firebaseApp = getApps().length > 0 ? getApps()[0] : initializeApp({
      apiKey: cfg.apiKey,
      authDomain: cfg.authDomain || `${cfg.projectId}.firebaseapp.com`,
      projectId: cfg.projectId,
      storageBucket: cfg.storageBucket || `${cfg.projectId}.firebasestorage.app`,
      messagingSenderId: cfg.messagingSenderId || "",
      appId: cfg.appId || "1:000000000000:web:klass"
    });

    auth = getAuth(firebaseApp);
    setPersistence(auth, browserLocalPersistence).catch(() => {});

    const dbId = (cfg.databaseId || "").trim();
    if (dbId && dbId !== "(default)") {
      try {
        firestoreInstances.push({
          label: dbId,
          db: getFirestore(firebaseApp, dbId)
        });
      } catch (e) {
        console.warn("[KlassWebFirebase] Failed named Firestore init:", dbId, e);
      }
    }
    try {
      firestoreInstances.push({
        label: "(default)",
        db: getFirestore(firebaseApp)
      });
    } catch (e) {
      console.warn("[KlassWebFirebase] Failed default Firestore init:", e);
    }

    try {
      aiService = getAI(firebaseApp, { backend: new GoogleAIBackend() });
    } catch (e) {
      console.warn("[KlassWebFirebase] Failed Firebase AI init:", e);
    }
  } catch (e) {
    console.error("[KlassWebFirebase] Initialization error:", e);
  }
}

initFirebase();

function getOrderedDbs() {
  if (firestoreInstances.length <= 1 || lastWorkingDbIndex <= 0 || lastWorkingDbIndex >= firestoreInstances.length) {
    return firestoreInstances.map((item, idx) => ({ ...item, idx }));
  }
  const ordered = [{ ...firestoreInstances[lastWorkingDbIndex], idx: lastWorkingDbIndex }];
  for (let i = 0; i < firestoreInstances.length; i++) {
    if (i !== lastWorkingDbIndex) {
      ordered.push({ ...firestoreInstances[i], idx: i });
    }
  }
  return ordered;
}

function sanitizeFirestoreValue(val) {
  if (val === null || val === undefined) return null;
  if (typeof val === "object") {
    if (typeof val.toMillis === "function") {
      return val.toMillis();
    }
    if (Array.isArray(val)) {
      return val.map(sanitizeFirestoreValue);
    }
    const out = {};
    for (const [k, v] of Object.entries(val)) {
      if (v !== undefined) {
        out[k] = sanitizeFirestoreValue(v);
      }
    }
    return out;
  }
  return val;
}

async function ensureAuthReady() {
  if (!auth) return null;
  try {
    if (typeof auth.authStateReady === "function") {
      await Promise.race([
        auth.authStateReady(),
        new Promise((resolve) => setTimeout(resolve, 2500))
      ]);
    }
  } catch (_) {}
  return auth.currentUser || null;
}

function mapAuthError(err) {
  const code = (err && err.code) || "";
  const msg = (err && err.message) || String(err || "Unknown error");
  if (code === "auth/popup-closed-by-user" || code === "auth/cancelled-popup-request") {
    return "সাইন-ইন বাতিল করা হয়েছে";
  }
  if (code === "auth/popup-blocked") {
    return "ব্রাউজার পপ-আপ ব্লক করেছে। পপ-আপ অনুমতি দিয়ে আবার চেষ্টা করুন।";
  }
  if (code === "auth/unauthorized-domain") {
    return `এই ডোমেইন (${window.location.hostname}) Firebase Authentication Authorized Domains-এ যুক্ত করা নেই। Firebase Console > Authentication > Settings > Authorized domains-এ যুক্ত করুন।`;
  }
  if (code === "auth/network-request-failed") {
    return "NO_INTERNET";
  }
  if (code === "auth/operation-not-allowed") {
    return "ERROR_OPERATION_NOT_ALLOWED";
  }
  if (code === "auth/email-already-in-use") {
    return "ERROR_EMAIL_ALREADY_IN_USE";
  }
  if (code === "auth/invalid-credential" || code === "auth/wrong-password" || code === "auth/user-not-found") {
    return "ERROR_INVALID_CREDENTIAL";
  }
  return msg;
}

let toastTimer = null;
function showWebToast(message) {
  try {
    if (!message) return;
    let el = document.getElementById("klass-web-toast");
    if (!el) {
      el = document.createElement("div");
      el.id = "klass-web-toast";
      el.style.cssText = [
        "position:fixed",
        "left:50%",
        "bottom:28px",
        "transform:translateX(-50%)",
        "z-index:99999",
        "max-width:86vw",
        "padding:10px 18px",
        "border-radius:999px",
        "background:rgba(15,23,42,0.92)",
        "color:#F8FAFC",
        "font-family:system-ui,-apple-system,sans-serif",
        "font-size:13px",
        "font-weight:500",
        "box-shadow:0 8px 24px rgba(15,23,42,0.28)",
        "pointer-events:none",
        "transition:opacity 0.2s ease",
        "opacity:0",
        "text-align:center"
      ].join(";");
      document.body.appendChild(el);
    }
    el.textContent = String(message);
    el.style.opacity = "1";
    if (toastTimer) clearTimeout(toastTimer);
    toastTimer = setTimeout(() => {
      el.style.opacity = "0";
    }, 2800);
  } catch (e) {
    console.log(message);
  }
}

window.__klassFirebase = {
  isConfigured() {
    return Boolean(hasConfig && firestoreInstances.length > 0);
  },

  showToast(message) {
    showWebToast(message);
  },

  randomSaltHex() {
    const arr = new Uint8Array(16);
    if (window.crypto && typeof window.crypto.getRandomValues === "function") {
      window.crypto.getRandomValues(arr);
    } else {
      for (let i = 0; i < arr.length; i++) arr[i] = Math.floor(Math.random() * 256);
    }
    return Array.from(arr, (b) => b.toString(16).padStart(2, "0")).join("");
  },

  async pbkdf2Hash(saltHex, password, onDone) {
    try {
      const cleanHex = String(saltHex || "").trim();
      const saltBytes = new Uint8Array(cleanHex.length / 2);
      for (let i = 0; i < saltBytes.length; i++) {
        saltBytes[i] = parseInt(cleanHex.substring(i * 2, i * 2 + 2), 16) || 0;
      }
      const enc = new TextEncoder();
      const keyMaterial = await window.crypto.subtle.importKey(
        "raw",
        enc.encode(password),
        "PBKDF2",
        false,
        ["deriveBits"]
      );
      const bits = await window.crypto.subtle.deriveBits(
        {
          name: "PBKDF2",
          salt: saltBytes,
          iterations: 120000,
          hash: "SHA-256"
        },
        keyMaterial,
        256
      );
      const hex = Array.from(new Uint8Array(bits), (b) => b.toString(16).padStart(2, "0")).join("");
      onDone(JSON.stringify({ ok: true, hash: hex }));
    } catch (e) {
      onDone(JSON.stringify({ ok: false, error: String(e) }));
    }
  },

  async authStatus(onDone) {
    try {
      const user = await ensureAuthReady();
      if (!user) {
        onDone(JSON.stringify({ signedIn: false }));
        return;
      }
      const providers = Array.isArray(user.providerData) ? user.providerData.map((p) => p.providerId) : [];
      onDone(JSON.stringify({
        signedIn: true,
        uid: user.uid || "",
        email: (user.email || "").trim().toLowerCase(),
        displayName: user.displayName || "",
        photoUrl: user.photoURL || "",
        providers
      }));
    } catch (e) {
      onDone(JSON.stringify({ signedIn: false, error: String(e) }));
    }
  },

  async signInWithGoogle(onDone) {
    if (!hasConfig || !auth) {
      onDone(JSON.stringify({ ok: false, error: "WEB_FIREBASE_CONFIG_MISSING" }));
      return;
    }
    try {
      const provider = new GoogleAuthProvider();
      provider.setCustomParameters({ prompt: "select_account" });
      const res = await signInWithPopup(auth, provider);
      const user = res.user;
      if (!user || !user.email) {
        onDone(JSON.stringify({ ok: false, error: "Google account email পাওয়া যায়নি" }));
        return;
      }
      onDone(JSON.stringify({
        ok: true,
        uid: user.uid || "",
        email: user.email.trim().toLowerCase(),
        name: user.displayName || user.email.split("@")[0],
        photoUrl: user.photoURL || ""
      }));
    } catch (e) {
      onDone(JSON.stringify({ ok: false, error: mapAuthError(e) }));
    }
  },

  async signOutGoogle(onDone) {
    try {
      if (auth) await signOut(auth);
      onDone(JSON.stringify({ ok: true }));
    } catch (e) {
      onDone(JSON.stringify({ ok: false, error: String(e) }));
    }
  },

  async signInWithEmail(email, password, onDone) {
    if (!hasConfig || !auth) {
      onDone(JSON.stringify({ ok: false, errorCode: "WEB_FIREBASE_CONFIG_MISSING", error: "WEB_FIREBASE_CONFIG_MISSING" }));
      return;
    }
    try {
      const res = await signInWithEmailAndPassword(auth, email.trim().toLowerCase(), password);
      const user = res.user;
      onDone(JSON.stringify({
        ok: true,
        uid: user ? user.uid : "",
        email: user && user.email ? user.email.trim().toLowerCase() : email.trim().toLowerCase(),
        name: (user && user.displayName) || ""
      }));
    } catch (e) {
      const mapped = mapAuthError(e);
      onDone(JSON.stringify({ ok: false, errorCode: (e && e.code) || "", error: mapped }));
    }
  },

  async createUserWithEmail(email, password, onDone) {
    if (!hasConfig || !auth) {
      onDone(JSON.stringify({ ok: false, error: "WEB_FIREBASE_CONFIG_MISSING" }));
      return;
    }
    try {
      const res = await createUserWithEmailAndPassword(auth, email.trim().toLowerCase(), password);
      const user = res.user;
      onDone(JSON.stringify({
        ok: true,
        uid: user ? user.uid : "",
        email: user && user.email ? user.email.trim().toLowerCase() : email.trim().toLowerCase()
      }));
    } catch (e) {
      onDone(JSON.stringify({ ok: false, errorCode: (e && e.code) || "", error: mapAuthError(e) }));
    }
  },

  async setOrUpdateAuthPassword(email, newPassword, currentPassword, hasCurrent, onDone) {
    if (!hasConfig || !auth) {
      onDone(JSON.stringify({ ok: false, error: "WEB_FIREBASE_CONFIG_MISSING" }));
      return;
    }
    try {
      const user = await ensureAuthReady();
      if (!user || (user.email || "").trim().toLowerCase() !== email.trim().toLowerCase()) {
        onDone(JSON.stringify({ ok: false, error: "NO_ACTIVE_USER" }));
        return;
      }
      const hasPasswordProvider = Array.isArray(user.providerData) &&
        user.providerData.some((p) => p.providerId === EmailAuthProvider.PROVIDER_ID);

      if (hasPasswordProvider) {
        if (hasCurrent && currentPassword) {
          try {
            const cred = EmailAuthProvider.credential(email.trim().toLowerCase(), currentPassword);
            await reauthenticateWithCredential(user, cred);
          } catch (reErr) {
            onDone(JSON.stringify({ ok: false, reauthFailed: true, error: mapAuthError(reErr) }));
            return;
          }
        }
        await updatePassword(user, newPassword);
      } else {
        const cred = EmailAuthProvider.credential(email.trim().toLowerCase(), newPassword);
        await linkWithCredential(user, cred);
      }
      onDone(JSON.stringify({ ok: true }));
    } catch (e) {
      onDone(JSON.stringify({ ok: false, error: mapAuthError(e) }));
    }
  },

  async deleteCurrentAuthUser(onDone) {
    try {
      const user = await ensureAuthReady();
      if (user) await deleteUser(user);
      onDone(JSON.stringify({ ok: true }));
    } catch (e) {
      onDone(JSON.stringify({ ok: false, error: mapAuthError(e) }));
    }
  },

  async getDoc(collectionName, docId, tryAllDbs, onDone) {
    if (firestoreInstances.length === 0) {
      onDone(JSON.stringify({ ok: false, error: "WEB_FIREBASE_CONFIG_MISSING" }));
      return;
    }
    await ensureAuthReady();
    let lastErr = null;
    for (const { db, idx } of getOrderedDbs()) {
      try {
        const snap = await getDoc(doc(db, collectionName, docId));
        lastWorkingDbIndex = idx;
        if (snap.exists()) {
          onDone(JSON.stringify({
            ok: true,
            exists: true,
            id: snap.id,
            data: sanitizeFirestoreValue(snap.data())
          }));
          return;
        }
        if (!tryAllDbs) {
          onDone(JSON.stringify({ ok: true, exists: false, id: docId }));
          return;
        }
      } catch (e) {
        lastErr = e;
      }
    }
    if (lastErr) {
      onDone(JSON.stringify({ ok: false, exists: false, error: String(lastErr.message || lastErr) }));
    } else {
      onDone(JSON.stringify({ ok: true, exists: false, id: docId }));
    }
  },

  async getCollection(collectionName, mergeAllDbs, onDone) {
    if (firestoreInstances.length === 0) {
      onDone(JSON.stringify({ ok: false, docs: [], error: "WEB_FIREBASE_CONFIG_MISSING" }));
      return;
    }
    await ensureAuthReady();
    const docMap = new Map();
    let anySuccess = false;
    let lastErr = null;
    for (const { db, idx } of getOrderedDbs()) {
      try {
        const snap = await getDocs(collection(db, collectionName));
        anySuccess = true;
        lastWorkingDbIndex = idx;
        snap.forEach((d) => {
          if (!docMap.has(d.id)) {
            docMap.set(d.id, { id: d.id, data: sanitizeFirestoreValue(d.data()) });
          } else if (mergeAllDbs) {
            const incoming = sanitizeFirestoreValue(d.data());
            const existing = docMap.get(d.id);
            const inTs = Number(incoming.updated_at || incoming.generated_at || incoming.resolved_at || 0);
            const exTs = Number((existing.data && (existing.data.updated_at || existing.data.generated_at || existing.data.resolved_at)) || 0);
            if (inTs >= exTs) {
              docMap.set(d.id, { id: d.id, data: incoming });
            }
          }
        });
        if (!mergeAllDbs && docMap.size > 0) break;
      } catch (e) {
        lastErr = e;
      }
    }
    if (anySuccess) {
      onDone(JSON.stringify({ ok: true, docs: Array.from(docMap.values()) }));
    } else {
      onDone(JSON.stringify({ ok: false, docs: [], error: String((lastErr && lastErr.message) || lastErr || "Query failed") }));
    }
  },

  async queryEquals(collectionName, field, value, mergeAllDbs, onDone) {
    if (firestoreInstances.length === 0) {
      onDone(JSON.stringify({ ok: false, docs: [], error: "WEB_FIREBASE_CONFIG_MISSING" }));
      return;
    }
    await ensureAuthReady();
    const docMap = new Map();
    let anySuccess = false;
    let lastErr = null;
    for (const { db, idx } of getOrderedDbs()) {
      try {
        const q = query(collection(db, collectionName), where(field, "==", value));
        const snap = await getDocs(q);
        anySuccess = true;
        lastWorkingDbIndex = idx;
        snap.forEach((d) => {
          if (!docMap.has(d.id)) {
            docMap.set(d.id, { id: d.id, data: sanitizeFirestoreValue(d.data()) });
          }
        });
        if (!mergeAllDbs && docMap.size > 0) break;
      } catch (e) {
        lastErr = e;
      }
    }
    if (anySuccess) {
      onDone(JSON.stringify({ ok: true, docs: Array.from(docMap.values()) }));
    } else {
      onDone(JSON.stringify({ ok: false, docs: [], error: String((lastErr && lastErr.message) || lastErr || "Query failed") }));
    }
  },

  async setDoc(collectionName, docId, dataJson, merge, writeAllDbs, onDone) {
    if (firestoreInstances.length === 0) {
      onDone(JSON.stringify({ ok: false, error: "WEB_FIREBASE_CONFIG_MISSING" }));
      return;
    }
    await ensureAuthReady();
    let parsed = {};
    try {
      parsed = JSON.parse(dataJson);
    } catch (e) {
      onDone(JSON.stringify({ ok: false, error: "Invalid JSON payload" }));
      return;
    }
    let okCount = 0;
    let lastErr = null;
    for (const { db, idx } of getOrderedDbs()) {
      try {
        await setDoc(doc(db, collectionName, docId), parsed, merge ? { merge: true } : {});
        lastWorkingDbIndex = idx;
        okCount++;
        if (!writeAllDbs) break;
      } catch (e) {
        lastErr = e;
      }
    }
    if (okCount > 0) {
      onDone(JSON.stringify({ ok: true }));
    } else {
      onDone(JSON.stringify({ ok: false, error: String((lastErr && lastErr.message) || lastErr || "Firestore write failed") }));
    }
  },

  async deleteDoc(collectionName, docId, writeAllDbs, onDone) {
    if (firestoreInstances.length === 0) {
      onDone(JSON.stringify({ ok: false, error: "WEB_FIREBASE_CONFIG_MISSING" }));
      return;
    }
    await ensureAuthReady();
    let okCount = 0;
    let lastErr = null;
    for (const { db, idx } of getOrderedDbs()) {
      try {
        await deleteDoc(doc(db, collectionName, docId));
        lastWorkingDbIndex = idx;
        okCount++;
        if (!writeAllDbs) break;
      } catch (e) {
        lastErr = e;
      }
    }
    if (okCount > 0) {
      onDone(JSON.stringify({ ok: true }));
    } else {
      onDone(JSON.stringify({ ok: false, error: String((lastErr && lastErr.message) || lastErr || "Firestore delete failed") }));
    }
  },

  async deleteCollection(collectionName, writeAllDbs, onDone) {
    if (firestoreInstances.length === 0) {
      onDone(JSON.stringify({ ok: false, error: "WEB_FIREBASE_CONFIG_MISSING" }));
      return;
    }
    await ensureAuthReady();
    let okCount = 0;
    let lastErr = null;
    for (const { db, idx } of getOrderedDbs()) {
      try {
        const snap = await getDocs(collection(db, collectionName));
        const docs = snap.docs || [];
        for (let i = 0; i < docs.length; i += 450) {
          const chunk = docs.slice(i, i + 450);
          const batch = writeBatch(db);
          chunk.forEach((d) => batch.delete(d.ref));
          await batch.commit();
        }
        lastWorkingDbIndex = idx;
        okCount++;
        if (!writeAllDbs) break;
      } catch (e) {
        lastErr = e;
      }
    }
    if (okCount > 0) {
      onDone(JSON.stringify({ ok: true }));
    } else {
      onDone(JSON.stringify({ ok: false, error: String((lastErr && lastErr.message) || lastErr || "Failed deleting collection") }));
    }
  },

  async batchSetDocs(collectionName, docsArrayJson, merge, writeAllDbs, onDone) {
    if (firestoreInstances.length === 0) {
      onDone(JSON.stringify({ ok: false, error: "WEB_FIREBASE_CONFIG_MISSING" }));
      return;
    }
    await ensureAuthReady();
    let items = [];
    try {
      items = JSON.parse(docsArrayJson);
    } catch (e) {
      onDone(JSON.stringify({ ok: false, error: "Invalid batch JSON" }));
      return;
    }
    let okCount = 0;
    let lastErr = null;
    for (const { db, idx } of getOrderedDbs()) {
      try {
        for (let i = 0; i < items.length; i += 450) {
          const chunk = items.slice(i, i + 450);
          const batch = writeBatch(db);
          for (const item of chunk) {
            const ref = doc(db, collectionName, item.id);
            if (merge) {
              batch.set(ref, item.data, { merge: true });
            } else {
              batch.set(ref, item.data);
            }
          }
          await batch.commit();
        }
        lastWorkingDbIndex = idx;
        okCount++;
        if (!writeAllDbs) break;
      } catch (e) {
        lastErr = e;
      }
    }
    if (okCount > 0) {
      onDone(JSON.stringify({ ok: true, count: items.length }));
    } else {
      onDone(JSON.stringify({ ok: false, error: String((lastErr && lastErr.message) || lastErr || "Batch write failed") }));
    }
  },

  pickImageDataUri(onDone) {
    try {
      const input = document.createElement("input");
      input.type = "file";
      input.accept = "image/*";
      input.style.display = "none";
      input.onchange = () => {
        const file = input.files && input.files[0];
        if (!file) {
          input.remove();
          onDone("");
          return;
        }
        const reader = new FileReader();
        reader.onload = () => {
          const img = new Image();
          img.onload = () => {
            const maxDim = 360;
            const scale = Math.min(maxDim / img.width, maxDim / img.height, 1);
            const w = Math.max(1, Math.round(img.width * scale));
            const h = Math.max(1, Math.round(img.height * scale));
            const canvas = document.createElement("canvas");
            canvas.width = w;
            canvas.height = h;
            const ctx = canvas.getContext("2d");
            ctx.drawImage(img, 0, 0, w, h);
            const dataUri = canvas.toDataURL("image/jpeg", 0.78);
            input.remove();
            onDone(dataUri);
          };
          img.onerror = () => {
            input.remove();
            onDone("");
          };
          img.src = String(reader.result || "");
        };
        reader.readAsDataURL(file);
      };
      document.body.appendChild(input);
      input.click();
    } catch (e) {
      onDone("");
    }
  },

  async translateText(text, sourceLang, targetLang, onDone) {
    try {
      const url = `https://translate.googleapis.com/translate_a/single?client=gtx&sl=${encodeURIComponent(sourceLang)}&tl=${encodeURIComponent(targetLang)}&dt=t&q=${encodeURIComponent(text)}`;
      const res = await fetch(url);
      if (!res.ok) {
        onDone("");
        return;
      }
      const data = await res.json();
      const segs = Array.isArray(data && data[0]) ? data[0] : [];
      const out = segs.map((s) => (Array.isArray(s) && s[0]) || "").join("");
      onDone(out);
    } catch (_) {
      onDone("");
    }
  },

  downloadHtmlRoutine(filename, title, htmlBody) {
    try {
      const docHtml = `<!DOCTYPE html><html lang="en"><head><meta charset="UTF-8"><title>${title}</title><style>body{font-family:system-ui,-apple-system,sans-serif;padding:24px;color:#0f172a;}table{width:100%;border-collapse:collapse;margin-top:16px;}th,td{border:1px solid #cbd5e1;padding:8px 10px;text-align:left;font-size:13px;}th{background:#eff6ff;color:#1e3a8a;}</style></head><body>${htmlBody}</body></html>`;
      const blob = new Blob([docHtml], { type: "text/html;charset=utf-8" });
      const url = URL.createObjectURL(blob);
      const a = document.createElement("a");
      a.href = url;
      a.download = filename;
      document.body.appendChild(a);
      a.click();
      a.remove();
      setTimeout(() => URL.revokeObjectURL(url), 4000);
      return true;
    } catch (_) {
      return false;
    }
  },

  async askZedAi(payloadJson, onChunk, onDone) {
    if (!hasConfig || !firebaseApp) {
      onDone(JSON.stringify({ ok: false, error: "WEB_FIREBASE_CONFIG_MISSING" }));
      return;
    }
    let req;
    try {
      req = JSON.parse(payloadJson);
    } catch (e) {
      onDone(JSON.stringify({ ok: false, error: "Invalid AI request payload" }));
      return;
    }

    const message = String(req.message || "");
    const systemPrompt = String(req.systemPrompt || "");
    const campusQuery = Boolean(req.campusQuery);
    const history = Array.isArray(req.history) ? req.history : [];

    const buildResponseSchema = () => Schema.object({
      properties: {
        answerText: Schema.string({ description: "Primary helpful answer text" }),
        sourceBadge: Schema.string({ description: "Short topic badge label" }),
        isSupportedDomain: Schema.boolean({ description: "True for supported campus or general queries" }),
        blocks: Schema.array({
          description: "A2UI display & action blocks",
          items: Schema.object({
            properties: {
              blockType: Schema.enumString({
                enum: ["HEADER_BANNER", "STAT_ROW", "KEY_VALUE_CARD", "ENTITY_LIST", "SCHEDULE_LIST", "CALLOUT", "ACTION_ROW"],
                description: "A2UI card block type"
              }),
              title: Schema.string({ description: "Card, banner, or action row title" }),
              subtitle: Schema.string({ description: "Banner subtitle or list context" }),
              domain: Schema.enumString({
                enum: ["BOOKS", "BLOOD", "TEACHERS", "CLASSROOMS", "ROUTINE", "GENERAL"],
                description: "Campus or general domain"
              }),
              message: Schema.string({ description: "Callout card message" }),
              isWarning: Schema.boolean({ description: "Whether the callout is a warning" }),
              items: Schema.array({
                description: "Ordered list of items",
                items: Schema.object({
                  properties: {
                    primary: Schema.string(),
                    secondary: Schema.string(),
                    badge: Schema.string(),
                    isPractical: Schema.boolean(),
                    actionType: Schema.enumString({
                      enum: ["OPEN_BOOKS", "OPEN_BLOOD", "OPEN_TEACHERS", "OPEN_CLASSROOMS", "OPEN_ROUTINE", "OPEN_NOTIFICATIONS", "COPY_TEXT", "ASK_FOLLOWUP"]
                    }),
                    dept: Schema.string(),
                    semester: Schema.string(),
                    bloodGroup: Schema.string(),
                    query: Schema.string()
                  },
                  optionalProperties: ["secondary", "badge", "isPractical", "actionType", "dept", "semester", "bloodGroup", "query"]
                })
              })
            },
            optionalProperties: ["title", "subtitle", "message", "isWarning", "items"]
          })
        }),
        learnedFact: Schema.object({
          properties: {
            topic: Schema.string(),
            fact: Schema.string(),
            domain: Schema.enumString({
              enum: ["BOOKS", "BLOOD", "TEACHERS", "CLASSROOMS", "ROUTINE", "GENERAL"]
            }),
            isVerifiedFactual: Schema.boolean()
          }
        })
      },
      optionalProperties: ["sourceBadge", "isSupportedDomain", "blocks", "learnedFact"]
    });

    const isFatalAiError = (err) => {
      const m = String((err && (err.message || err.code)) || err || "").toLowerCase();
      return m.includes("safety") || m.includes("blocked") || m.includes("appcheck") || m.includes("app-check") || m.includes("403");
    };

    const runModel = async (modelId, structured, streamUpdates) => {
      if (!aiService) {
        aiService = getAI(firebaseApp, { backend: new GoogleAIBackend() });
      }
      const generationConfig = structured
        ? { temperature: 0.4, responseMimeType: "application/json", responseSchema: buildResponseSchema() }
        : { temperature: 0.5 };
      const model = getGenerativeModel(aiService, {
        model: modelId,
        generationConfig,
        systemInstruction: systemPrompt
      });
      const formattedHistory = history.map((h) => ({
        role: h.role === "model" ? "model" : "user",
        parts: [{ text: String(h.text || "") }]
      }));
      if (streamUpdates) {
        const resStream = formattedHistory.length === 0
          ? await model.generateContentStream(message)
          : await model.startChat({ history: formattedHistory }).sendMessageStream(message);
        let fullText = "";
        for await (const chunk of resStream.stream) {
          const piece = typeof chunk.text === "function" ? chunk.text() : "";
          if (piece) {
            fullText += piece;
            if (typeof onChunk === "function") onChunk(fullText);
          }
        }
        return fullText.trim();
      } else {
        const res = formattedHistory.length === 0
          ? await model.generateContent(message)
          : await model.startChat({ history: formattedHistory }).sendMessage(message);
        const text = res && res.response && typeof res.response.text === "function"
          ? res.response.text()
          : "";
        return String(text || "").trim();
      }
    };

    const models = ["gemini-3.8-flash", "gemini-3.5-flash-lite"];
    let lastErr = null;

    if (campusQuery) {
      for (const m of models) {
        try {
          const out = await runModel(m, true, false);
          if (out) {
            onDone(JSON.stringify({ ok: true, text: out }));
            return;
          }
        } catch (err) {
          lastErr = err;
          console.warn(`[KlassWebFirebase] Structured ${m} failed:`, err);
          if (isFatalAiError(err)) break;
        }
      }
    }

    if (!lastErr || !isFatalAiError(lastErr)) {
      for (const m of models) {
        try {
          const out = await runModel(m, false, true);
          if (out) {
            onDone(JSON.stringify({ ok: true, text: out }));
            return;
          }
        } catch (err) {
          lastErr = err;
          console.warn(`[KlassWebFirebase] Stream ${m} failed:`, err);
          if (isFatalAiError(err)) break;
        }
        try {
          const out = await runModel(m, false, false);
          if (out) {
            onDone(JSON.stringify({ ok: true, text: out }));
            return;
          }
        } catch (err) {
          lastErr = err;
          console.warn(`[KlassWebFirebase] Unary ${m} failed:`, err);
          if (isFatalAiError(err)) break;
        }
      }
    }

    const explicitKey = String(cfg.geminiApiKey || "").trim();
    if (explicitKey && (!lastErr || !String(lastErr.message || "").toLowerCase().includes("safety"))) {
      for (const m of models) {
        try {
          const contents = history.map((h) => ({
            role: h.role === "model" ? "model" : "user",
            parts: [{ text: String(h.text || "") }]
          }));
          contents.push({ role: "user", parts: [{ text: message }] });
          const restRes = await fetch(
            `https://generativelanguage.googleapis.com/v1beta/models/${m}:generateContent?key=${encodeURIComponent(explicitKey)}`,
            {
              method: "POST",
              headers: { "Content-Type": "application/json" },
              body: JSON.stringify({
                systemInstruction: { parts: [{ text: systemPrompt }] },
                contents,
                generationConfig: campusQuery
                  ? { temperature: 0.4, responseMimeType: "application/json" }
                  : { temperature: 0.5 }
              })
            }
          );
          const data = await restRes.json();
          if (restRes.ok) {
            const parts = data && data.candidates && data.candidates[0] && data.candidates[0].content && data.candidates[0].content.parts;
            const text = Array.isArray(parts) ? parts.map((p) => p.text || "").join("\n").trim() : "";
            if (text) {
              onDone(JSON.stringify({ ok: true, text }));
              return;
            }
          } else {
            lastErr = new Error((data && data.error && data.error.message) || `HTTP ${restRes.status}`);
          }
        } catch (err) {
          lastErr = err;
        }
      }
    }

    const errMsg = (lastErr && (lastErr.message || lastErr.code)) || String(lastErr || "Gemini request failed");
    console.error("[KlassWebFirebase] askZedAi final failure:", errMsg, lastErr);
    onDone(JSON.stringify({ ok: false, error: errMsg }));
  },

  async extractZedFact(payloadJson, onDone) {
    if (!hasConfig || !firebaseApp) {
      onDone(JSON.stringify({ ok: false, error: "WEB_FIREBASE_CONFIG_MISSING" }));
      return;
    }
    let req;
    try {
      req = JSON.parse(payloadJson);
    } catch (e) {
      onDone(JSON.stringify({ ok: false, error: "Invalid fact extraction payload" }));
      return;
    }

    const message = String(req.message || "");
    const systemPrompt = String(req.systemPrompt || "");
    const schema = Schema.object({
      properties: {
        shouldLearn: Schema.boolean({ description: "True ONLY if a reusable, verified non-PII fact or study preference was shared" }),
        topic: Schema.string({ description: "Short topic heading (2-5 words, no @)" }),
        fact: Schema.string({ description: "Concise self-contained verified factual statement or preference (no PII, no @)" }),
        domain: Schema.enumString({ enum: ["BOOKS", "BLOOD", "TEACHERS", "CLASSROOMS", "ROUTINE", "GENERAL"] }),
        isVerifiedFactual: Schema.boolean({ description: "True ONLY if accurate, truthful, non-profane, and zero PII" })
      },
      optionalProperties: ["topic", "fact", "domain"]
    });

    try {
      if (!aiService) {
        aiService = getAI(firebaseApp, { backend: new GoogleAIBackend() });
      }
      const model = getGenerativeModel(aiService, {
        model: "gemini-3.5-flash-lite",
        generationConfig: {
          temperature: 0.15,
          responseMimeType: "application/json",
          responseSchema: schema
        },
        systemInstruction: systemPrompt
      });
      const res = await model.generateContent(message);
      const text = res && res.response && typeof res.response.text === "function"
        ? res.response.text()
        : "";
      if (text) {
        onDone(JSON.stringify({ ok: true, text: String(text).trim() }));
        return;
      }
    } catch (err) {
      console.warn("[KlassWebFirebase] extractZedFact failed:", err);
    }

    const explicitKey = String(cfg.geminiApiKey || "").trim();
    if (explicitKey) {
      try {
        const restRes = await fetch(
          `https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent?key=${encodeURIComponent(explicitKey)}`,
          {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({
              systemInstruction: { parts: [{ text: systemPrompt }] },
              contents: [{ role: "user", parts: [{ text: message }] }],
              generationConfig: { temperature: 0.15, responseMimeType: "application/json" }
            })
          }
        );
        const data = await restRes.json();
        if (restRes.ok) {
          const parts = data && data.candidates && data.candidates[0] && data.candidates[0].content && data.candidates[0].content.parts;
          const text = Array.isArray(parts) ? parts.map((p) => p.text || "").join("").trim() : "";
          if (text) {
            onDone(JSON.stringify({ ok: true, text }));
            return;
          }
        }
      } catch (err) {
        console.warn("[KlassWebFirebase] REST extractZedFact failed:", err);
      }
    }

    onDone(JSON.stringify({ ok: false, error: "Fact extraction skipped" }));
  }
};

