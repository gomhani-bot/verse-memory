"use strict";

const sounds = [1, 2, 3, 4, 5].map(number => new Audio("audio/" + number + ".mp3"));
function playSound(number, next) {
    const audio = sounds[number - 1];
    audio.currentTime = 0;
    audio.onended = next || null;
    audio.play().catch(() => { if (next) next(); });
}

const toolsMarkup = `<div class="voice-tools">
    <button class="btn ghost" data-read-verse>본문 듣기</button>
    <button class="btn" data-speak-verse>말로 암송하기</button>
</div><div id="voice-result" class="voice-result" aria-live="polite"></div>`;

const baseAddView = viewAdd;
viewAdd = () => baseAddView().replace('<button class="btn full" data-save>', toolsMarkup + '<button class="btn full" data-save>');
const baseStudyView = viewStudy;
viewStudy = () => {
    const html = baseStudyView();
    return S.cur ? html.replace('<div class="levels"', toolsMarkup + '<div class="levels"') : html;
};
render();

const gradedChar = char => /[\p{L}\p{N}]/u.test(char);
const normalChars = input => Array.from(input.normalize("NFC").toLowerCase()).filter(gradedChar);

function gradeSpeech(reference, transcript) {
    const expected = normalChars(reference);
    const actual = normalChars(transcript);
    const width = actual.length + 1;
    const distance = Array.from({length: expected.length + 1}, () => new Uint16Array(width));
    for (let j = 0; j < width; j++) distance[0][j] = j;
    for (let i = 1; i <= expected.length; i++) {
        distance[i][0] = i;
        for (let j = 1; j < width; j++) {
            const different = expected[i - 1] === actual[j - 1] ? 0 : 1;
            distance[i][j] = Math.min(distance[i - 1][j] + 1,
                distance[i][j - 1] + 1, distance[i - 1][j - 1] + different);
        }
    }
    const correctness = new Array(actual.length).fill(false);
    const missing = [];
    let i = expected.length, j = actual.length;
    while (i || j) {
        const match = i > 0 && j > 0 && expected[i - 1] === actual[j - 1];
        if (i && j && distance[i][j] === distance[i - 1][j - 1] + (match ? 0 : 1)) {
            correctness[--j] = match;
            i--;
        } else if (i && distance[i][j] === distance[i - 1][j] + 1) {
            missing.push(expected[--i]);
        } else {
            j--;
        }
    }
    const pct = Math.max(0, Math.floor(100 * (1 - distance[expected.length][actual.length]
        / Math.max(expected.length, actual.length, 1)) + 1e-9));
    let index = 0;
    const colored = Array.from(transcript.normalize("NFC"), char => gradedChar(char)
        ? `<span class="${correctness[index++] ? "ok" : "no"}">${esc(char)}</span>`
        : esc(char)).join("");
    return {pct, colored, missing: missing.reverse().join("")};
}

let pendingSpeech = null;
const renderBeforeSpeech = render;
render = function () {
    if (pendingSpeech) {
        pendingSpeech = null;
        window.VerseVoice?.cancelListening();
    }
    renderBeforeSpeech();
};
window.showVerseSpeech = function (text) {
    const request = pendingSpeech;
    if (!request?.result.isConnected || request.finishing) return;
    request.button.disabled = false;
    request.result.textContent = text ? "듣는 중 · " + text : "듣는 중이에요. 구절을 말해 주세요.";
};
window.finishVerseSpeech = function () {
    const request = pendingSpeech;
    if (!request?.result.isConnected) return;
    request.finishing = true;
    request.button.disabled = true;
    request.result.textContent = "음성을 채점하고 있어요.";
};
window.receiveVerseSpeech = function (transcript, error) {
    const request = pendingSpeech;
    pendingSpeech = null;
    if (!request || !request.result.isConnected) return;
    const {result, reference, button} = request;
    button.disabled = false;
    button.textContent = "말로 암송하기";
    if (error || !transcript) {
        result.textContent = error || "음성 입력을 다시 시도해 주세요.";
        return;
    }
    if (normalChars(transcript).length > 2000) {
        playSound(1);
        result.textContent = "인식한 문장이 너무 길어요. 구절을 나눠서 말해 주세요.";
        return;
    }
    const {pct, colored, missing} = gradeSpeech(reference, transcript);
    recordScore(pct);
    result.innerHTML = `<section class="card"><div class="score">${pct}점</div><strong>${pct >= 80 ? "통과" : "다시 도전"}</strong>
        <div class="meta">인식한 문장</div><div class="verse">${colored}</div>
        ${missing ? `<div class="meta">빠진 글자</div><div class="no">${esc(missing)}</div>` : ""}
        </section>`;
    playSound(1, pct === 100 ? () => playSound(3) : pct >= 80 ? () => playSound(4) : null);
};

document.addEventListener("click", event => {
    const button = event.target.closest("button");
    if (!button || button.disabled || button.closest(".armor-reveal")) return;
    if (pendingSpeech?.button === button) {
        window.finishVerseSpeech();
        VerseVoice.stopListening();
        return;
    }
    if (pendingSpeech && button.matches("[data-read-verse]")) return;
    if (!button.matches("[data-speak-verse]")) playSound(button.matches("[data-edit]") || button.textContent.trim() === "본문 입력" ? 2 : 5);
    if (!button.matches("[data-read-verse], [data-speak-verse]")) return;
    const verse = S.verses.find(item => item.id === S.cur);
    const daily = button.hasAttribute("data-read-daily") ? dailyEntry() : null;
    const ref = daily?.ref ?? $("#ref")?.value.trim() ?? verse?.ref;
    const reference = (daily
        ? (S.verses.find(item => item.ref === ref)?.text || catalogConfig.dailyText[ref] || "")
        : ($("#txt")?.value ?? verse?.text ?? "")).trim();
    if (!normalChars(reference).length) {
        toast("먼저 본문을 입력해 주세요.");
        return;
    }
    if (!window.VerseVoice) {
        toast("음성 기능은 갤럭시 앱에서 사용할 수 있어요.");
        return;
    }
    if (button.matches("[data-read-verse]")) {
        const normalizeText = text => text?.normalize("NFC").replace(/\s+/g, " ").trim();
        const filename = normalizeText(catalogConfig.dailyText[ref]) === normalizeText(reference)
            ? catalogConfig.narration[ref] || "" : "";
        VerseVoice.read(reference, filename);
        return;
    }
    if (normalChars(reference).length > 2000) {
        toast("본문을 나눠서 암송해 주세요.");
        return;
    }
    if (pendingSpeech?.result.isConnected) return;
    const result = $("#voice-result");
    result.textContent = "마이크를 준비하고 있어요.";
    button.textContent = "듣기 끝내기";
    button.disabled = true;
    pendingSpeech = {reference, result, button, finishing: false};
    VerseVoice.listen();
}, true);
