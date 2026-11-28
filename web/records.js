"use strict";

const scoreKey = "vm-daily-scores";
const monthFormat = new Intl.DateTimeFormat("ko-KR", {year: "numeric", month: "long"});
const armor = [
    ["진리의 허리띠", "6:14", "허리띠가 옷을 여며 움직임을 준비시키듯, 하나님의 진리로 생각과 삶을 바로잡고 진실하게 살아가라는 뜻이에요."],
    ["의의 호심경", "6:14", "호심경은 가슴을 지키는 갑옷으로, 흉배라고도 불려요. 하나님 앞에서 의롭게 살며 마음과 행동을 지키라는 비유예요."],
    ["평안의 복음의 신", "6:15", "신발이 발을 딛고 서도록 돕듯, 평화를 주는 복음 위에 굳게 서고 그 소식을 전할 준비를 갖추라는 뜻이에요."],
    ["믿음의 방패", "6:16", "방패가 불붙은 화살을 막듯, 하나님을 믿고 의지하는 믿음으로 악한 자의 공격을 막으라는 뜻이에요."],
    ["구원의 투구", "6:17", "투구가 머리를 지키듯, 하나님이 주시는 구원을 붙들고 그 소망으로 생각과 마음을 지키라는 뜻이에요."],
    ["성령의 검", "6:17", "본문은 이 검을 하나님의 말씀이라고 밝혀요. 말씀을 붙들고 성령의 도움으로 거짓과 유혹에 맞서라는 뜻이에요."]
];
const padDate = number => String(number).padStart(2, "0");
const monthKey = date => date.getFullYear() + "-" + padDate(date.getMonth() + 1);
const dateKey = date => monthKey(date) + "-" + padDate(date.getDate());
let scores = {};
try {
    scores = Object.fromEntries(Object.entries(JSON.parse(localStorage.getItem(scoreKey)) || {})
        .filter(([key, score]) => /^\d{4}-\d\d-\d\d$/.test(key) && Number.isInteger(score) && score >= 0 && score <= 100));
} catch {}
let selectedMonth = new Date();

function recordScore(score) {
    if (!Number.isInteger(score) || score < 0 || score > 100) return;
    const key = dateKey(new Date());
    if (scores[key] !== undefined && scores[key] >= score) return;
    scores[key] = score;
    try {
        localStorage.setItem(scoreKey, JSON.stringify(scores));
    } catch {
        toast("기기에 점수를 저장할 수 없어요.");
    }
}

function monthSummaries() {
    const totals = new Map();
    for (const [date, score] of Object.entries(scores)) {
        const key = date.slice(0, 7);
        const summary = totals.get(key) || {sum: 0, count: 0};
        summary.sum += score;
        summary.count++;
        totals.set(key, summary);
    }
    return totals;
}

function eligibleMonths(totals, currentMonth) {
    return [...totals].filter(([key, {sum, count}]) => key < currentMonth && sum >= 88 * count)
        .map(([key]) => key).sort().slice(0, armor.length);
}

function viewRecords() {
    const now = new Date();
    const current = monthKey(now);
    const key = monthKey(selectedMonth);
    const year = selectedMonth.getFullYear(), month = selectedMonth.getMonth();
    const first = new Date(year, month, 1).getDay();
    const days = new Date(year, month + 1, 0).getDate();
    const totals = monthSummaries();
    const summary = totals.get(key);
    const earned = eligibleMonths(totals, current);
    const earliest = [...totals.keys(), current].sort()[0];
    const daysMarkup = Array.from({length: days}, (_, index) => {
        const day = index + 1;
        const date = key + "-" + padDate(day);
        const score = scores[date];
        return `<div class="record-day" ${date === dateKey(now) ? 'aria-current="date"' : ""}>
            <span>${day}</span><strong>${score === undefined ? "–" : score}</strong></div>`;
    }).join("");
    return `<h1>암송 점수</h1><div class="card">
        <div class="row record-month">
          <button class="btn ghost" data-month-step="-1" aria-label="이전 달" ${key <= earliest ? "disabled" : ""}>‹</button>
          <strong>${monthFormat.format(selectedMonth)}</strong>
          <button class="btn ghost" data-month-step="1" aria-label="다음 달" ${key >= current ? "disabled" : ""}>›</button>
        </div>
        <div class="record-calendar" aria-label="날짜별 최고점">
          ${[..."일월화수목금토"].map(day => `<span class="meta">${day}</span>`).join("")}
          ${"<span aria-hidden='true'></span>".repeat(first)}${daysMarkup}
        </div>
        <p class="meta">${summary ? `월평균 ${(Math.floor(summary.sum * 10 / summary.count) / 10).toFixed(1)}점 · ${summary.count}일 기록` : "이번 달 암송 점수가 아직 없어요."}</p>
        <p class="meta">하루 최고점을 기록하며, 암송한 날만 평균에 반영해요.</p>
      </div>
      <section class="card"><h2>하나님의 전신갑주</h2>
        <p class="meta">달이 끝나면 평균 88점 이상인 달마다 장식 하나를 얻어요. 에베소서 6:10–18에서 바울은 주 안에서 굳게 서도록 권면해요. 아래 여섯 장비에 이어 18절은 늘 성령 안에서 기도하라고 권해요.</p>
        <ul class="armor-grid">${armor.map(([label, verse, description], index) => `<li>
          <img class="armor-art ${earned[index] ? "" : "locked"}" src="armor/${index + 1}.png" alt="">
          <strong>${label}</strong><span class="meta">에베소서 ${verse} · ${earned[index] || "미획득"}</span><p class="meta armor-description">${description}</p></li>`).join("")}</ul>
      </section>`;
}

const originalCheck = check;
check = function () {
    if (!$("#ans").value.trim()) {
        toast("암송한 내용을 먼저 입력해 주세요.");
        return;
    }
    originalCheck();
    recordScore(S.res.pct);
};

document.addEventListener("click", event => {
    const button = event.target.closest("[data-month-step]");
    if (!button || button.disabled) return;
    selectedMonth = new Date(selectedMonth.getFullYear(), selectedMonth.getMonth() + Number(button.dataset.monthStep), 1);
    render();
});

const revealSound = new Audio("audio/6.mp3");
const revealKey = "vm-armor-reveals";
let revealed = [];
try {
    const previous = JSON.parse(localStorage.getItem(revealKey));
    if (Array.isArray(previous)) revealed = previous;
} catch {}

function nextArmorReveal() {
    if (S.tab !== "records" || document.querySelector(".armor-reveal")) return;
    const earned = eligibleMonths(monthSummaries(), monthKey(new Date()));
    const index = earned.findIndex((month, position) => !revealed.includes(month + ":" + position));
    if (index < 0) return;
    const [label, verse, description] = armor[index];
    const dialog = document.createElement("dialog");
    dialog.className = "armor-reveal";
    dialog.setAttribute("aria-labelledby", "armor-reveal-title");
    dialog.innerHTML = `<p class="meta">새 엠블럼 획득</p>
        <img src="armor/${index + 1}.png" alt="">
        <h2 id="armor-reveal-title">${label}</h2>
        <p class="meta">에베소서 ${verse}</p>
        <p>${description}</p><form method="dialog"><button class="btn" autofocus>확인</button></form>`;
    dialog.addEventListener("close", () => {
        revealSound.pause();
        dialog.remove();
        nextArmorReveal();
    }, {once: true});
    document.body.appendChild(dialog);
    dialog.showModal();
    revealed.push(earned[index] + ":" + index);
    try {
        localStorage.setItem(revealKey, JSON.stringify(revealed));
    } catch {}
    revealSound.currentTime = 0;
    revealSound.play().catch(() => {});
}

const renderWithRecords = render;
render = function () {
    renderWithRecords();
    nextArmorReveal();
};
