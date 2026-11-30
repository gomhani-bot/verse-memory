"use strict";

const catalogConfig = JSON.parse(document.querySelector("#verse-config").textContent);
const originalSets = TMS.slice();
const cacheKey = "vm-catalog-v2:" + catalogConfig.remote;
let currentCatalog = catalogConfig.catalog;

const validEntry = entry => entry && typeof entry.ref === "string" && entry.ref.trim()
    && typeof entry.topic === "string";
function validCatalog(catalog) {
    return catalog && Array.isArray(catalog.sets) && Array.isArray(catalog.daily)
        && catalog.sets.every(set => set && typeof set.name === "string"
            && Array.isArray(set.verses) && set.verses.every(validEntry))
        && catalog.daily.every(validEntry);
}

function applyCatalog(catalog) {
    if (!validCatalog(catalog)) return;
    currentCatalog = catalog;
    TMS.splice(0, TMS.length, ...originalSets);
    for (const set of catalog.sets) {
        TMS.push([set.name, set.verses.map(({topic, ref}) => [topic, ref])]);
    }
    if (S.tab === "list" || S.tab === "pick") {
        S.keep = true;
        render();
        S.keep = false;
    }
}

function dailyEntry() {
    const now = new Date();
    const day = Math.floor(Date.UTC(now.getFullYear(), now.getMonth(), now.getDate()) / DAY);
    const date = [now.getFullYear(), String(now.getMonth()+1).padStart(2,"0"), String(now.getDate()).padStart(2,"0")].join("-");
    const scheduled = currentCatalog.daily.find(item => item.date === date);
    const items = currentCatalog.daily.filter(item => !item.date);
    return scheduled || items[((day % items.length) + items.length) % items.length];
}

const listView = viewList;
viewList = function () {
    const entry = dailyEntry();
    if (!entry) return listView();
    const saved = S.verses.find(verse => verse.ref === entry.ref);
    const dailyText = catalogConfig.dailyText[entry.ref];
    const action = saved
        ? (saved.text ? `data-study="${esc(saved.id)}"` : `data-edit="${esc(saved.id)}"`)
        : "data-daily-add";
    const todayCard = `<section class="card"><div class="meta">오늘의 말씀</div>
      <div class="ref">${esc(entry.ref)}</div>
      <div class="meta">${esc(entry.topic)}</div>
      ${saved?.text ? `<p class="verse">${esc(saved.text)}</p>` :
        dailyText ? `<p class="verse">${esc(dailyText)}</p><p class="meta">1910년 한국어 성경 · eBible.org</p>` : ""}
      ${saved?.text || dailyText ? `<button class="btn ghost full" data-read-verse data-read-daily>본문 듣기</button>` : ""}
      <button class="btn ghost full" ${action}>${saved?.text || (!saved && dailyText) ? "암송" : "본문 입력"}</button></section>`;
    return listView().replace("</h1>", "</h1>" + todayCard);
};

document.addEventListener("click", event => {
    if (!event.target.closest("[data-daily-add]")) return;
    const card = event.target.closest(".card");
    const ref = card.querySelector(".ref").textContent;
    const entry = dailyEntry();
    if (!entry || entry.ref !== ref) return;
    addPreset(entry.ref, entry.topic);
    const verse = S.verses.find(verse => verse.ref === entry.ref);
    const text = catalogConfig.dailyText[entry.ref];
    if (text) {
        verse.text = text;
        S.cur = verse.id;
        S.level = 1;
        S.res = null;
        S.tab = "study";
    } else {
        S.editId = verse.id;
        S.tab = "add";
    }
    save();
    render();
});

try {
    applyCatalog(JSON.parse(localStorage.getItem(cacheKey)) || currentCatalog);
} catch {
    applyCatalog(currentCatalog);
}

let refreshInProgress = false;
window.refreshVerseCatalog = async function (resumed = false) {
    if (resumed) {
        palette();
        if (S.tab === "list") render();
    }
    if (!catalogConfig.remote || refreshInProgress) return;
    refreshInProgress = true;
    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), 5000);
    try {
        const response = await fetch(catalogConfig.remote, {
            cache: "no-store",
            signal: controller.signal
        });
        if (!response.ok) return;
        const updated = await response.json();
        if (!validCatalog(updated)) return;
        applyCatalog(updated);
        localStorage.setItem(cacheKey, JSON.stringify(updated));
    } catch {
        // Keep the last usable catalog when offline.
    } finally {
        clearTimeout(timer);
        refreshInProgress = false;
    }
};
refreshVerseCatalog();
let renderedDay = new Date().toDateString();
setInterval(() => {
    const day = new Date().toDateString();
    if (day === renderedDay) return;
    renderedDay = day;
    if (S.tab === "list") render();
    refreshVerseCatalog();
}, 30000);
